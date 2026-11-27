package edu.bil372.gamehub.purchase;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.doThrow;

import edu.bil372.gamehub.identity.ApiException;
import edu.bil372.gamehub.wallet.CommissionRates;
import edu.bil372.gamehub.wallet.PostingLeg;
import edu.bil372.gamehub.wallet.PostingSource;
import edu.bil372.gamehub.wallet.WalletDirectory;
import edu.bil372.gamehub.wallet.WalletPosting;
import java.math.BigDecimal;
import java.sql.PreparedStatement;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * TASK-008 on the isolated MySQL schema. Purchases must really commit and the race tests need several
 * connections, so each test builds a committed fixture and deletes it in a finally block. The SYSTEM wallet
 * is replaced by a throwaway user's wallet and the game rate is fixed by a spy, so seeded accounts and
 * platform_settings are never touched.
 */
@SpringBootTest
@EnabledIfEnvironmentVariable(named = "GAMEHUB_DB_URL",
        matches = "jdbc:mysql://[^/]+/gamehub_task001_test([?].*)?")
class GamePurchaseMySqlIntegrationTest {
    @Autowired JdbcTemplate jdbc;
    @Autowired GamePurchaseService service;
    @Autowired WalletPosting posting;
    @Autowired PlatformTransactionManager transactionManager;
    @MockitoSpyBean WalletDirectory directory;
    @MockitoSpyBean CommissionRates rates;
    @MockitoSpyBean GamePurchaseRepository purchases;

    @BeforeEach
    void assertIsolatedDatabase() {
        assertEquals("gamehub_task001_test", jdbc.queryForObject("SELECT DATABASE()", String.class));
    }

    private record Fixture(long owner, long buyer, long buyer2, long system, long publisher, long game) {
        List<Long> users() { return List.of(owner, buyer, buyer2, system); }
    }

    private static BigDecimal bd(String value) { return new BigDecimal(value); }

    private static String unique(String prefix) {
        return prefix + "_" + UUID.randomUUID().toString().replace("-", "").substring(0, 16);
    }

    private long insertKey(String sql, Object... args) {
        GeneratedKeyHolder keys = new GeneratedKeyHolder();
        jdbc.update(connection -> {
            PreparedStatement statement = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS);
            for (int i = 0; i < args.length; i++) statement.setObject(i + 1, args[i]);
            return statement;
        }, keys);
        return keys.getKey().longValue();
    }

    private long newUser() {
        String name = unique("p8");
        long userId = insertKey("INSERT INTO users (username, email, password_hash) VALUES (?, ?, 'x')",
                name, name + "@example.test");
        jdbc.update("INSERT INTO wallets (user_id) VALUES (?)", userId);
        return userId;
    }

    private long userWallet(long userId) {
        return jdbc.queryForObject("SELECT wallet_id FROM wallets WHERE user_id = ?", Long.class, userId);
    }

    private long publisherWallet(Fixture f) {
        return jdbc.queryForObject("SELECT wallet_id FROM wallets WHERE publisher_id = ?", Long.class, f.publisher());
    }

    private Fixture fixture(String price, String status) {
        long owner = newUser();
        long buyer = newUser();
        long buyer2 = newUser();
        long system = newUser();
        long publisher = insertKey("INSERT INTO publishers (owner_user_id, name) VALUES (?, ?)", owner, unique("pub"));
        jdbc.update("INSERT INTO wallets (publisher_id) VALUES (?)", publisher);
        long game = insertKey("INSERT INTO games (publisher_id, title, price, status) VALUES (?, ?, ?, ?)",
                publisher, unique("game"), bd(price), status);
        doReturn(userWallet(system)).when(directory).systemWalletId();
        doReturn(bd("30.00")).when(rates).gameRate();
        return new Fixture(owner, buyer, buyer2, system, publisher, game);
    }

    private void cleanup(Fixture f) {
        List<Long> wallets = new ArrayList<>();
        for (long user : f.users()) wallets.add(userWallet(user));
        wallets.add(publisherWallet(f));
        for (long wallet : wallets) jdbc.update("DELETE FROM wallet_entries WHERE wallet_id = ?", wallet);
        jdbc.update("DELETE FROM game_purchases WHERE game_id = ?", f.game());
        jdbc.update("DELETE FROM games WHERE game_id = ?", f.game());
        jdbc.update("DELETE FROM wallets WHERE publisher_id = ?", f.publisher());
        jdbc.update("DELETE FROM publishers WHERE publisher_id = ?", f.publisher());
        for (long user : f.users()) jdbc.update("DELETE FROM wallets WHERE user_id = ?", user);
        for (long user : f.users()) jdbc.update("DELETE FROM users WHERE user_id = ?", user);
    }

    private void topUp(long userId, String amount) {
        new TransactionTemplate(transactionManager).executeWithoutResult(status -> {
            long wallet = userWallet(userId);
            posting.lockWallets(List.of(wallet));
            posting.postLocked(PostingSource.demoTopup(userId), List.of(new PostingLeg(wallet, bd(amount))));
        });
    }

    private BigDecimal balanceOfWallet(long walletId) {
        return jdbc.queryForObject("SELECT balance FROM wallets WHERE wallet_id = ?", BigDecimal.class, walletId);
    }

    private BigDecimal balance(long userId) { return balanceOfWallet(userWallet(userId)); }

    private void assertMoney(String expected, BigDecimal actual) {
        assertEquals(0, bd(expected).compareTo(actual), "expected " + expected + " but was " + actual);
    }

    private int count(String sql, Object... args) {
        return jdbc.queryForObject(sql, Integer.class, args);
    }

    private int purchaseCount(Fixture f) {
        return count("SELECT COUNT(*) FROM game_purchases WHERE game_id = ?", f.game());
    }

    private int purchaseEntryCount(Fixture f) {
        return count("SELECT COUNT(*) FROM wallet_entries WHERE game_purchase_id IN "
                + "(SELECT purchase_id FROM game_purchases WHERE game_id = ?)", f.game());
    }

    /** Every wallet's balance equals the sum of its ledger rows (FIN conservation). */
    private void assertLedgerEqualsBalances(Fixture f) {
        List<Long> wallets = new ArrayList<>();
        for (long user : f.users()) wallets.add(userWallet(user));
        wallets.add(publisherWallet(f));
        for (long wallet : wallets) {
            BigDecimal ledger = jdbc.queryForObject(
                    "SELECT COALESCE(SUM(amount_delta), 0) FROM wallet_entries WHERE wallet_id = ?",
                    BigDecimal.class, wallet);
            assertEquals(0, balanceOfWallet(wallet).compareTo(ledger), "ledger must equal balance for wallet " + wallet);
        }
    }

    private void assertNothingCharged(Fixture f, String buyerBalance) {
        assertEquals(0, purchaseCount(f));
        assertEquals(0, purchaseEntryCount(f));
        assertMoney(buyerBalance, balance(f.buyer()));
        assertMoney("0.00", balanceOfWallet(publisherWallet(f)));
        assertMoney("0.00", balance(f.system()));
    }

    private void assertApi(String code, Runnable action) {
        assertEquals(code, assertThrows(ApiException.class, action::run).code());
    }

    @Test
    void purchaseGrantsLicenceAndPostsThreeLegsWithRateSnapshot() {
        Fixture f = fixture("19.99", "ACTIVE");
        try {
            topUp(f.buyer(), "50.00");

            var receipt = service.purchase(f.buyer(), f.game());

            // OPEN-02 example: 19.99 × 30% → commission 6.00, payout 13.99
            assertEquals(String.valueOf(f.game()), receipt.gameId());
            assertEquals("19.99", receipt.pricePaid());
            assertEquals("30.00", receipt.commissionRate());
            assertEquals("6.00", receipt.commissionAmount());
            assertEquals("13.99", receipt.publisherPayout());
            assertMoney("30.01", balance(f.buyer()));
            assertMoney("13.99", balanceOfWallet(publisherWallet(f)));
            assertMoney("6.00", balance(f.system()));
            long purchaseId = Long.parseLong(receipt.purchaseId());
            assertEquals(1, purchaseCount(f));
            assertEquals(3, count("SELECT COUNT(*) FROM wallet_entries WHERE game_purchase_id = ? "
                    + "AND entry_type = 'GAME_PURCHASE'", purchaseId));
            assertMoney("0.00", jdbc.queryForObject(
                    "SELECT SUM(amount_delta) FROM wallet_entries WHERE game_purchase_id = ?", BigDecimal.class, purchaseId));
            assertLedgerEqualsBalances(f);

            // a later price change does not rewrite the stored snapshot
            jdbc.update("UPDATE games SET price = 99.00 WHERE game_id = ?", f.game());
            assertMoney("19.99", jdbc.queryForObject(
                    "SELECT price_paid FROM game_purchases WHERE purchase_id = ?", BigDecimal.class, purchaseId));
        } finally {
            cleanup(f);
        }
    }

    /** FIN-10 (game side): a rate change applies to new purchases only; stored snapshots never move. */
    @Test
    void rateChangeAffectsOnlyLaterPurchases() {
        Fixture f = fixture("10.00", "ACTIVE");
        try {
            topUp(f.buyer(), "50.00");
            topUp(f.buyer2(), "50.00");
            var before = service.purchase(f.buyer(), f.game());
            doReturn(bd("10.00")).when(rates).gameRate();
            var after = service.purchase(f.buyer2(), f.game());

            assertEquals("30.00", before.commissionRate());
            assertEquals("3.00", before.commissionAmount());
            assertEquals("10.00", after.commissionRate());
            assertEquals("1.00", after.commissionAmount());
            assertMoney("30.00", jdbc.queryForObject("SELECT commission_rate FROM game_purchases WHERE purchase_id = ?",
                    BigDecimal.class, Long.parseLong(before.purchaseId())));
            assertMoney("4.00", balance(f.system()));
            assertMoney("16.00", balanceOfWallet(publisherWallet(f)));
            assertLedgerEqualsBalances(f);
        } finally {
            cleanup(f);
        }
    }

    @Test
    void secondPurchaseOfSameGameIsRejectedWithoutCharging() {
        Fixture f = fixture("10.00", "ACTIVE");
        try {
            topUp(f.buyer(), "50.00");
            service.purchase(f.buyer(), f.game());
            assertApi("ALREADY_OWNED", () -> service.purchase(f.buyer(), f.game()));
            assertEquals(1, purchaseCount(f));
            assertEquals(3, purchaseEntryCount(f));
            assertMoney("40.00", balance(f.buyer()));
            assertLedgerEqualsBalances(f);
        } finally {
            cleanup(f);
        }
    }

    @Test
    void insufficientFundsRollsBackPurchaseRowAndLedger() {
        Fixture f = fixture("19.99", "ACTIVE");
        try {
            topUp(f.buyer(), "5.00");
            assertApi("INSUFFICIENT_FUNDS", () -> service.purchase(f.buyer(), f.game()));
            assertNothingCharged(f, "5.00");
            assertLedgerEqualsBalances(f);
        } finally {
            cleanup(f);
        }
    }

    @Test
    void failureAfterPostingRollsBackEverything() {
        Fixture f = fixture("19.99", "ACTIVE");
        try {
            topUp(f.buyer(), "50.00");
            doThrow(new IllegalStateException("simulated failure")).when(purchases).findPurchase(anyLong());
            assertThrows(IllegalStateException.class, () -> service.purchase(f.buyer(), f.game()));
            assertNothingCharged(f, "50.00");
            assertLedgerEqualsBalances(f);
        } finally {
            cleanup(f);
        }
    }

    @Test
    void inactiveOrMissingGameIsNotFound() {
        Fixture f = fixture("10.00", "INACTIVE");
        try {
            topUp(f.buyer(), "50.00");
            assertApi("NOT_FOUND", () -> service.purchase(f.buyer(), f.game()));
            assertApi("NOT_FOUND", () -> service.purchase(f.buyer(), Long.MAX_VALUE));
            assertNothingCharged(f, "50.00");
        } finally {
            cleanup(f);
        }
    }

    @Test
    void freeGameStillCreatesLicenceAndThreeZeroLegs() {
        Fixture f = fixture("0.00", "ACTIVE");
        try {
            var receipt = service.purchase(f.buyer(), f.game());
            assertEquals("0.00", receipt.pricePaid());
            assertEquals("0.00", receipt.commissionAmount());
            assertEquals(1, purchaseCount(f));
            assertEquals(3, count("SELECT COUNT(*) FROM wallet_entries WHERE game_purchase_id = ? AND amount_delta = 0",
                    Long.parseLong(receipt.purchaseId())));
            assertMoney("0.00", balance(f.buyer()));
        } finally {
            cleanup(f);
        }
    }

    private List<String> race(List<Long> buyers, long gameId) throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(buyers.size());
        try {
            CountDownLatch start = new CountDownLatch(1);
            List<Future<String>> results = new ArrayList<>();
            for (long buyer : buyers) {
                results.add(pool.submit(() -> {
                    start.await();
                    try {
                        service.purchase(buyer, gameId);
                        return "OK";
                    } catch (ApiException exception) {
                        return exception.code();
                    }
                }));
            }
            start.countDown();
            List<String> codes = new ArrayList<>();
            for (Future<String> result : results) codes.add(result.get());
            return codes;
        } finally {
            pool.shutdownNow();
        }
    }

    @Test
    void sameUserConcurrentPurchasesChargeOnlyOnce() throws Exception {
        Fixture f = fixture("19.99", "ACTIVE");
        try {
            topUp(f.buyer(), "50.00");
            List<String> codes = race(List.of(f.buyer(), f.buyer()), f.game());
            assertEquals(1, codes.stream().filter("OK"::equals).count(), codes.toString());
            assertEquals(1, codes.stream().filter("ALREADY_OWNED"::equals).count(), codes.toString());
            assertEquals(1, purchaseCount(f));
            assertEquals(3, purchaseEntryCount(f));
            assertMoney("30.01", balance(f.buyer()));
            assertLedgerEqualsBalances(f);
        } finally {
            cleanup(f);
        }
    }

    @Test
    void differentUsersConcurrentPurchasesBothSucceedAndCreditsAddUp() throws Exception {
        Fixture f = fixture("19.99", "ACTIVE");
        try {
            topUp(f.buyer(), "50.00");
            topUp(f.buyer2(), "50.00");
            List<String> codes = race(List.of(f.buyer(), f.buyer2()), f.game());
            assertEquals(List.of("OK", "OK"), codes);
            assertEquals(2, purchaseCount(f));
            assertEquals(6, purchaseEntryCount(f));
            assertMoney("27.98", balanceOfWallet(publisherWallet(f)));
            assertMoney("12.00", balance(f.system()));
            assertLedgerEqualsBalances(f);
        } finally {
            cleanup(f);
        }
    }
}
