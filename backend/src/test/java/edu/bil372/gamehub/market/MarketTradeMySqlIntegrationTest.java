package edu.bil372.gamehub.market;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.doThrow;

import edu.bil372.gamehub.identity.ApiException;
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
 * TASK-011 on the isolated MySQL schema (FIN-05, FIN-06, FIN-08, FIN-10). The trade must commit and the race test
 * needs several connections, so each test builds its own committed fixture and deletes it in a finally block.
 * The SYSTEM wallet is replaced by a throwaway user's wallet so seeded accounts are never touched.
 */
@SpringBootTest
@EnabledIfEnvironmentVariable(named = "GAMEHUB_DB_URL",
        matches = "jdbc:mysql://[^/]+/gamehub_task001_test([?].*)?")
class MarketTradeMySqlIntegrationTest {
    @Autowired JdbcTemplate jdbc;
    @Autowired MarketService listings;
    @Autowired MarketTradeService trades;
    @Autowired WalletPosting posting;
    @Autowired PlatformTransactionManager transactionManager;
    @MockitoSpyBean WalletDirectory directory;
    @MockitoSpyBean MarketRepository market;

    @BeforeEach
    void assertIsolatedDatabase() {
        assertEquals("gamehub_task001_test", jdbc.queryForObject("SELECT DATABASE()", String.class));
    }

    private record Fixture(long seller, long buyer, long buyer2, long system, long item, long itemType,
                           long game, long publisher) {
        List<Long> users() { return List.of(seller, buyer, buyer2, system); }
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
        String name = unique("m11");
        long userId = insertKey("INSERT INTO users (username, email, password_hash) VALUES (?, ?, 'x')",
                name, name + "@example.test");
        jdbc.update("INSERT INTO wallets (user_id) VALUES (?)", userId);
        return userId;
    }

    private long walletOf(long userId) {
        return jdbc.queryForObject("SELECT wallet_id FROM wallets WHERE user_id = ?", Long.class, userId);
    }

    private Fixture fixture() {
        long seller = newUser();
        long buyer = newUser();
        long buyer2 = newUser();
        long system = newUser();
        long publisher = insertKey("INSERT INTO publishers (owner_user_id, name) VALUES (?, ?)", seller, unique("pub"));
        long game = insertKey("INSERT INTO games (publisher_id, title, price) VALUES (?, ?, 1.00)",
                publisher, unique("game"));
        long type = insertKey("INSERT INTO item_types (game_id, name, rarity) VALUES (?, ?, 'RARE')",
                game, unique("item"));
        long item = insertKey("INSERT INTO inventory_items (item_type_id, owner_user_id) VALUES (?, ?)", type, seller);
        doReturn(walletOf(system)).when(directory).systemWalletId();
        return new Fixture(seller, buyer, buyer2, system, item, type, game, publisher);
    }

    private void cleanup(Fixture f) {
        for (long user : f.users()) {
            jdbc.update("DELETE FROM wallet_entries WHERE wallet_id = ?", walletOf(user));
        }
        jdbc.update("DELETE FROM market_trades WHERE listing_id IN "
                + "(SELECT listing_id FROM market_listings WHERE inventory_item_id = ?)", f.item());
        jdbc.update("DELETE FROM market_listings WHERE inventory_item_id = ?", f.item());
        jdbc.update("DELETE FROM inventory_items WHERE item_type_id = ?", f.itemType());
        jdbc.update("DELETE FROM item_types WHERE item_type_id = ?", f.itemType());
        jdbc.update("DELETE FROM games WHERE game_id = ?", f.game());
        jdbc.update("DELETE FROM publishers WHERE publisher_id = ?", f.publisher());
        for (long user : f.users()) jdbc.update("DELETE FROM wallets WHERE user_id = ?", user);
        for (long user : f.users()) jdbc.update("DELETE FROM users WHERE user_id = ?", user);
    }

    private void topUp(long userId, String amount) {
        new TransactionTemplate(transactionManager).executeWithoutResult(status -> {
            long wallet = walletOf(userId);
            posting.lockWallets(List.of(wallet));
            posting.postLocked(PostingSource.demoTopup(userId), List.of(new PostingLeg(wallet, bd(amount))));
        });
    }

    private BigDecimal balance(long userId) {
        return jdbc.queryForObject("SELECT balance FROM wallets WHERE user_id = ?", BigDecimal.class, userId);
    }

    private BigDecimal ledger(long userId) {
        return jdbc.queryForObject("SELECT COALESCE(SUM(amount_delta), 0) FROM wallet_entries WHERE wallet_id = ?",
                BigDecimal.class, walletOf(userId));
    }

    private long owner(Fixture f) {
        return jdbc.queryForObject("SELECT owner_user_id FROM inventory_items WHERE inventory_item_id = ?",
                Long.class, f.item());
    }

    private int count(String sql, Object... args) {
        return jdbc.queryForObject(sql, Integer.class, args);
    }

    private long list(Fixture f, String price) {
        return Long.parseLong(listings.createListing(f.seller(), f.item(), bd(price)).listingId());
    }

    private void assertLedgerEqualsBalances(Fixture f) {
        for (long user : f.users()) {
            assertEquals(0, balance(user).compareTo(ledger(user)), "ledger must equal balance for user " + user);
        }
    }

    private void assertUntouched(Fixture f, long listingId, String buyerBalance) {
        assertEquals("ACTIVE", jdbc.queryForObject("SELECT status FROM market_listings WHERE listing_id = ?",
                String.class, listingId));
        assertEquals(f.seller(), owner(f));
        assertEquals(0, count("SELECT COUNT(*) FROM market_trades WHERE listing_id = ?", listingId));
        assertEquals(0, count("SELECT COUNT(*) FROM wallet_entries WHERE market_trade_id IS NOT NULL AND wallet_id IN "
                + "(?, ?, ?)", walletOf(f.seller()), walletOf(f.buyer()), walletOf(f.system())));
        assertEquals(0, balance(f.buyer()).compareTo(bd(buyerBalance)));
        assertEquals(0, balance(f.seller()).signum());
        assertEquals(0, balance(f.system()).signum());
    }

    private void assertApi(String code, Runnable action) {
        assertEquals(code, assertThrows(ApiException.class, action::run).code());
    }

    @Test
    void purchaseMovesItemMoneyAndLedgerInOneTransactionAndBuyerCanRelist() {
        Fixture f = fixture();
        try {
            topUp(f.buyer(), "50.00");
            long listingId = list(f, "19.99");
            BigDecimal rate = jdbc.queryForObject(
                    "SELECT commission_rate_locked FROM market_listings WHERE listing_id = ?", BigDecimal.class, listingId);

            var receipt = trades.purchase(f.buyer(), listingId);

            assertEquals("19.99", receipt.pricePaid());
            BigDecimal commission = bd("19.99").multiply(rate).divide(bd("100"), 2, java.math.RoundingMode.HALF_UP);
            assertEquals(commission.toPlainString(), receipt.commissionAmount());
            assertEquals(bd("19.99").subtract(commission).toPlainString(), receipt.sellerPayout());
            assertEquals("SOLD", jdbc.queryForObject("SELECT status FROM market_listings WHERE listing_id = ?",
                    String.class, listingId));
            assertEquals(f.buyer(), owner(f));
            assertEquals(1, count("SELECT COUNT(*) FROM market_trades WHERE listing_id = ?", listingId));
            assertEquals(3, count("SELECT COUNT(*) FROM wallet_entries WHERE market_trade_id = ?",
                    Long.parseLong(receipt.tradeId())));
            assertEquals(0, balance(f.buyer()).compareTo(bd("30.01")));
            assertEquals(0, balance(f.seller()).compareTo(bd(receipt.sellerPayout())));
            assertEquals(0, balance(f.system()).compareTo(bd(receipt.commissionAmount())));
            assertLedgerEqualsBalances(f);

            // history stays, the new owner may list the same copy again
            var relist = listings.createListing(f.buyer(), f.item(), bd("25.00"));
            assertEquals("ACTIVE", relist.status());
            assertEquals(f.buyer() + "", relist.sellerId());
        } finally {
            cleanup(f);
        }
    }

    @Test
    void settingChangeAfterListingDoesNotAffectTheLockedRate() {
        Fixture f = fixture();
        String key = "MARKET_COMMISSION_RATE";
        String old = jdbc.queryForObject("SELECT setting_value FROM platform_settings WHERE setting_key = ?",
                String.class, key);
        try {
            topUp(f.buyer(), "50.00");
            long listingId = list(f, "10.00");
            String locked = jdbc.queryForObject(
                    "SELECT commission_rate_locked FROM market_listings WHERE listing_id = ?", String.class, listingId);
            String changed = new BigDecimal(locked).compareTo(bd("50.00")) == 0 ? "20.00" : "50.00";
            jdbc.update("UPDATE platform_settings SET setting_value = ? WHERE setting_key = ?", changed, key);

            var receipt = trades.purchase(f.buyer(), listingId);

            assertEquals(new BigDecimal(locked).setScale(2).toPlainString(), receipt.commissionRate());
            assertTrue(!receipt.commissionRate().equals(changed));
        } finally {
            jdbc.update("UPDATE platform_settings SET setting_value = ? WHERE setting_key = ?", old, key);
            cleanup(f);
        }
    }

    @Test
    void insufficientFundsLeavesEverythingUntouched() {
        Fixture f = fixture();
        try {
            topUp(f.buyer(), "5.00");
            long listingId = list(f, "19.99");
            assertApi("INSUFFICIENT_FUNDS", () -> trades.purchase(f.buyer(), listingId));
            assertUntouched(f, listingId, "5.00");
        } finally {
            cleanup(f);
        }
    }

    @Test
    void failureAfterPostingRollsBackTradeLedgerBalancesAndOwnership() {
        Fixture f = fixture();
        try {
            topUp(f.buyer(), "50.00");
            long listingId = list(f, "19.99");
            doThrow(new IllegalStateException("simulated failure")).when(market).markSold(anyLong());
            assertThrows(IllegalStateException.class, () -> trades.purchase(f.buyer(), listingId));
            assertUntouched(f, listingId, "50.00");
            assertLedgerEqualsBalances(f);
        } finally {
            cleanup(f);
        }
    }

    @Test
    void ruleViolationsAreRejectedWithoutChanges() {
        Fixture f = fixture();
        try {
            topUp(f.buyer(), "50.00");
            long listingId = list(f, "19.99");
            assertApi("CONFLICT", () -> trades.purchase(f.seller(), listingId));
            assertApi("NOT_FOUND", () -> trades.purchase(f.buyer(), Long.MAX_VALUE));
            assertUntouched(f, listingId, "50.00");

            listings.cancelListing(f.seller(), listingId);
            assertApi("LISTING_NOT_ACTIVE", () -> trades.purchase(f.buyer(), listingId));
            assertEquals(f.seller(), owner(f));
        } finally {
            cleanup(f);
        }
    }

    @Test
    void twoConcurrentBuyersProduceExactlyOneTrade() throws Exception {
        Fixture f = fixture();
        ExecutorService pool = Executors.newFixedThreadPool(2);
        try {
            topUp(f.buyer(), "50.00");
            topUp(f.buyer2(), "50.00");
            long listingId = list(f, "19.99");
            CountDownLatch start = new CountDownLatch(1);
            List<Future<String>> results = new ArrayList<>();
            for (long buyer : List.of(f.buyer(), f.buyer2())) {
                results.add(pool.submit(() -> {
                    start.await();
                    try {
                        trades.purchase(buyer, listingId);
                        return "OK";
                    } catch (ApiException exception) {
                        return exception.code();
                    }
                }));
            }
            start.countDown();
            List<String> codes = new ArrayList<>();
            for (Future<String> result : results) codes.add(result.get());

            assertEquals(1, codes.stream().filter("OK"::equals).count(), codes.toString());
            assertEquals(1, codes.stream().filter("LISTING_NOT_ACTIVE"::equals).count(), codes.toString());
            assertEquals(1, count("SELECT COUNT(*) FROM market_trades WHERE listing_id = ?", listingId));
            assertEquals(3, count("SELECT COUNT(*) FROM wallet_entries WHERE market_trade_id IN "
                    + "(SELECT trade_id FROM market_trades WHERE listing_id = ?)", listingId));
            long winner = jdbc.queryForObject("SELECT buyer_id FROM market_trades WHERE listing_id = ?",
                    Long.class, listingId);
            assertEquals(winner, owner(f));
            long loser = winner == f.buyer() ? f.buyer2() : f.buyer();
            assertEquals(0, balance(loser).compareTo(bd("50.00")));
            assertLedgerEqualsBalances(f);
        } finally {
            pool.shutdownNow();
            cleanup(f);
        }
    }

    /**
     * FIN-11: two trades in opposite directions share the same two user wallets and the SYSTEM wallet. Because every
     * trade locks wallets in ascending id order, they must queue instead of deadlocking, never double-debit, and
     * leave the ledger equal to every balance.
     */
    @Test
    void crossedConcurrentTradesOnTheSameWalletsNeitherDeadlockNorDoubleDebit() throws Exception {
        Fixture f = fixture();
        ExecutorService pool = Executors.newFixedThreadPool(2);
        int rounds = 15;
        try {
            topUp(f.seller(), "100.00");
            topUp(f.buyer(), "100.00");
            BigDecimal totalBefore = balance(f.seller()).add(balance(f.buyer())).add(balance(f.system()));
            for (int round = 0; round < rounds; round++) {
                long itemOfSeller = insertKey("INSERT INTO inventory_items (item_type_id, owner_user_id) VALUES (?, ?)",
                        f.itemType(), f.seller());
                long itemOfBuyer = insertKey("INSERT INTO inventory_items (item_type_id, owner_user_id) VALUES (?, ?)",
                        f.itemType(), f.buyer());
                long listingFromSeller = Long.parseLong(
                        listings.createListing(f.seller(), itemOfSeller, bd("7.50")).listingId());
                long listingFromBuyer = Long.parseLong(
                        listings.createListing(f.buyer(), itemOfBuyer, bd("7.50")).listingId());

                CountDownLatch start = new CountDownLatch(1);
                Future<String> buyerBuys = pool.submit(() -> {
                    start.await();
                    trades.purchase(f.buyer(), listingFromSeller);
                    return "OK";
                });
                Future<String> sellerBuys = pool.submit(() -> {
                    start.await();
                    trades.purchase(f.seller(), listingFromBuyer);
                    return "OK";
                });
                start.countDown();
                assertEquals("OK", buyerBuys.get(), "round " + round);
                assertEquals("OK", sellerBuys.get(), "round " + round);

                assertEquals(f.buyer(), jdbc.queryForObject(
                        "SELECT owner_user_id FROM inventory_items WHERE inventory_item_id = ?", Long.class, itemOfSeller));
                assertEquals(f.seller(), jdbc.queryForObject(
                        "SELECT owner_user_id FROM inventory_items WHERE inventory_item_id = ?", Long.class, itemOfBuyer));
            }
            assertEquals(rounds * 2, count("SELECT COUNT(*) FROM market_trades WHERE listing_id IN "
                    + "(SELECT listing_id FROM market_listings WHERE seller_id IN (?, ?))", f.seller(), f.buyer()));
            assertEquals(rounds * 6, count("SELECT COUNT(*) FROM wallet_entries WHERE market_trade_id IS NOT NULL "
                    + "AND wallet_id IN (?, ?, ?)", walletOf(f.seller()), walletOf(f.buyer()), walletOf(f.system())));
            assertEquals(0, totalBefore.compareTo(
                    balance(f.seller()).add(balance(f.buyer())).add(balance(f.system()))), "money is conserved");
            assertLedgerEqualsBalances(f);
        } finally {
            pool.shutdownNow();
            for (long user : f.users()) jdbc.update("DELETE FROM wallet_entries WHERE wallet_id = ?", walletOf(user));
            jdbc.update("DELETE FROM market_trades WHERE listing_id IN (SELECT listing_id FROM market_listings "
                    + "WHERE inventory_item_id IN (SELECT inventory_item_id FROM inventory_items WHERE item_type_id = ?))",
                    f.itemType());
            jdbc.update("DELETE FROM market_listings WHERE inventory_item_id IN "
                    + "(SELECT inventory_item_id FROM inventory_items WHERE item_type_id = ?)", f.itemType());
            cleanup(f);
        }
    }
}
