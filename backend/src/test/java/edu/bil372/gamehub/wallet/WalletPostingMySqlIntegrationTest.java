package edu.bil372.gamehub.wallet;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import edu.bil372.gamehub.common.PageParams;
import edu.bil372.gamehub.identity.ApiException;
import java.math.BigDecimal;
import java.sql.PreparedStatement;
import java.sql.Statement;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * TASK-006 on the isolated MySQL schema. Every test runs in one rolled-back transaction and builds
 * its own users/wallets, so nothing remains afterwards.
 */
@SpringBootTest
@EnabledIfEnvironmentVariable(named = "GAMEHUB_DB_URL",
        matches = "jdbc:mysql://[^/]+/gamehub_task001_test([?].*)?")
class WalletPostingMySqlIntegrationTest {
    @Autowired JdbcTemplate jdbc;
    @Autowired WalletPosting posting;
    @Autowired WalletDirectory directory;
    @Autowired WalletService walletService;
    @Autowired CommissionRates rates;
    @Autowired PlatformTransactionManager transactionManager;

    @BeforeEach
    void assertIsolatedDatabase() {
        assertEquals("gamehub_task001_test", jdbc.queryForObject("SELECT DATABASE()", String.class));
    }

    // ---- fixtures -------------------------------------------------------------------------

    private static BigDecimal bd(String value) { return new BigDecimal(value); }

    private long insertKey(String sql, Object... args) {
        GeneratedKeyHolder keys = new GeneratedKeyHolder();
        jdbc.update(connection -> {
            PreparedStatement statement = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS);
            for (int i = 0; i < args.length; i++) statement.setObject(i + 1, args[i]);
            return statement;
        }, keys);
        return keys.getKey().longValue();
    }

    private static String unique(String prefix) {
        return prefix + "_" + UUID.randomUUID().toString().replace("-", "").substring(0, 16);
    }

    private long newUser() {
        String name = unique("w6");
        long userId = insertKey("INSERT INTO users (username, email, password_hash) VALUES (?, ?, 'x')",
                name, name + "@example.test");
        jdbc.update("INSERT INTO wallets (user_id) VALUES (?)", userId);
        return userId;
    }

    private long newPublisherWallet(long ownerUserId) {
        long publisherId = insertKey("INSERT INTO publishers (owner_user_id, name) VALUES (?, ?)",
                ownerUserId, unique("pub"));
        jdbc.update("INSERT INTO wallets (publisher_id) VALUES (?)", publisherId);
        return directory.publisherWalletId(publisherId);
    }

    private long newGame(long publisherOwnerUserId) {
        long publisherId = insertKey("INSERT INTO publishers (owner_user_id, name) VALUES (?, ?)",
                publisherOwnerUserId, unique("pub"));
        return insertKey("INSERT INTO games (publisher_id, title, price) VALUES (?, ?, 19.99)",
                publisherId, unique("game"));
    }

    private long newPurchase(long buyerId, long gameId) {
        return insertKey("INSERT INTO game_purchases (user_id, game_id, price_paid, commission_rate, "
                + "commission_amount, publisher_payout) VALUES (?, ?, 19.99, 30.00, 6.00, 13.99)",
                buyerId, gameId);
    }

    /** Throwaway stand-in for the SYSTEM wallet so the test never touches seeded accounts. */
    private long systemLikeWallet() {
        return jdbc.queryForObject("SELECT wallet_id FROM wallets WHERE user_id = ?", Long.class, newUser());
    }

    private BigDecimal balance(long walletId) {
        return jdbc.queryForObject("SELECT balance FROM wallets WHERE wallet_id = ?", BigDecimal.class, walletId);
    }

    private BigDecimal ledgerSum(long walletId) {
        return jdbc.queryForObject("SELECT COALESCE(SUM(amount_delta), 0) FROM wallet_entries "
                + "WHERE wallet_id = ?", BigDecimal.class, walletId);
    }

    private void topUp(long walletId, long actorUserId, String amount) {
        posting.lockWallets(List.of(walletId));
        posting.postLocked(PostingSource.demoTopup(actorUserId), List.of(new PostingLeg(walletId, bd(amount))));
    }

    private void assertLedgerMatchesBalance(long... walletIds) {
        for (long walletId : walletIds) {
            assertEquals(0, balance(walletId).compareTo(ledgerSum(walletId)),
                    "wallet " + walletId + " balance must equal its ledger sum");
        }
    }

    // ---- tests ----------------------------------------------------------------------------

    @Test
    @Transactional
    void gamePurchasePostsThreeBalancedEntriesAndKeepsLedgerEqualToBalances() {
        long actor = newUser();
        long buyer = directory.userWalletId(actor);
        long publisherWallet = newPublisherWallet(actor);
        long systemWallet = systemLikeWallet();
        long purchaseId = newPurchase(actor, newGame(actor));
        topUp(buyer, actor, "50.00");

        var locked = posting.lockWallets(List.of(systemWallet, buyer, publisherWallet));
        assertEquals(locked.keySet().stream().sorted().toList(), List.copyOf(locked.keySet()),
                "locks are reported in ascending wallet id order");
        CommissionSnapshot split = CommissionSnapshot.of(bd("19.99"), bd("30.00"));
        posting.postLocked(PostingSource.gamePurchase(purchaseId), List.of(
                new PostingLeg(buyer, split.price().negate()),
                new PostingLeg(publisherWallet, split.payout()),
                new PostingLeg(systemWallet, split.commission())));

        assertEquals(bd("30.01"), balance(buyer));
        assertEquals(bd("13.99"), balance(publisherWallet));
        assertEquals(bd("6.00"), balance(systemWallet));
        assertEquals(3, jdbc.queryForObject(
                "SELECT COUNT(*) FROM wallet_entries WHERE game_purchase_id = ?", Integer.class, purchaseId));
        assertEquals(0, BigDecimal.ZERO.compareTo(jdbc.queryForObject(
                "SELECT SUM(amount_delta) FROM wallet_entries WHERE game_purchase_id = ?",
                BigDecimal.class, purchaseId)));
        assertEquals("GAME_PURCHASE", jdbc.queryForObject(
                "SELECT DISTINCT entry_type FROM wallet_entries WHERE game_purchase_id = ?",
                String.class, purchaseId));
        assertLedgerMatchesBalance(buyer, publisherWallet, systemWallet);
    }

    @Test
    @Transactional
    void insufficientFundsLeavesBalancesAndLedgerUntouched() {
        long actor = newUser();
        long buyer = directory.userWalletId(actor);
        long publisherWallet = newPublisherWallet(actor);
        long systemWallet = systemLikeWallet();
        long purchaseId = newPurchase(actor, newGame(actor));
        topUp(buyer, actor, "10.00");
        int entriesBefore = jdbc.queryForObject("SELECT COUNT(*) FROM wallet_entries", Integer.class);

        posting.lockWallets(List.of(buyer, publisherWallet, systemWallet));
        ApiException error = assertThrows(ApiException.class, () -> posting.postLocked(
                PostingSource.gamePurchase(purchaseId), List.of(
                        new PostingLeg(buyer, bd("-19.99")),
                        new PostingLeg(publisherWallet, bd("13.99")),
                        new PostingLeg(systemWallet, bd("6.00")))));

        assertEquals("INSUFFICIENT_FUNDS", error.code());
        assertEquals(bd("10.00"), balance(buyer));
        assertEquals(bd("0.00"), balance(publisherWallet));
        assertEquals(bd("0.00"), balance(systemWallet));
        assertEquals(entriesBefore, jdbc.queryForObject("SELECT COUNT(*) FROM wallet_entries", Integer.class));
    }

    @Test
    @Transactional
    void failureAfterPostingRollsBackBalancesAndEntries() {
        long actor = newUser();
        long buyer = directory.userWalletId(actor);
        long publisherWallet = newPublisherWallet(actor);
        long systemWallet = systemLikeWallet();
        long purchaseId = newPurchase(actor, newGame(actor));
        topUp(buyer, actor, "50.00");
        int entriesBefore = jdbc.queryForObject("SELECT COUNT(*) FROM wallet_entries", Integer.class);

        // The posting joins the caller's transaction; a later failure there must undo all of it.
        TransactionTemplate nested = new TransactionTemplate(transactionManager);
        nested.setPropagationBehavior(TransactionDefinition.PROPAGATION_NESTED);
        assertThrows(IllegalStateException.class, () -> nested.executeWithoutResult(status -> {
            posting.lockWallets(List.of(buyer, publisherWallet, systemWallet));
            posting.postLocked(PostingSource.gamePurchase(purchaseId), List.of(
                    new PostingLeg(buyer, bd("-19.99")),
                    new PostingLeg(publisherWallet, bd("13.99")),
                    new PostingLeg(systemWallet, bd("6.00"))));
            assertEquals(bd("30.01"), balance(buyer));
            throw new IllegalStateException("simulated failure after posting");
        }));

        assertEquals(bd("50.00"), balance(buyer));
        assertEquals(bd("0.00"), balance(publisherWallet));
        assertEquals(bd("0.00"), balance(systemWallet));
        assertEquals(entriesBefore, jdbc.queryForObject("SELECT COUNT(*) FROM wallet_entries", Integer.class));
        assertLedgerMatchesBalance(buyer, publisherWallet, systemWallet);
    }

    @Test
    @Transactional
    void marketTradePostsThreeEntriesLinkedToTheTrade() {
        long seller = newUser();
        long buyerUser = newUser();
        long buyer = directory.userWalletId(buyerUser);
        long sellerWallet = directory.userWalletId(seller);
        long systemWallet = systemLikeWallet();
        long gameId = newGame(seller);
        long itemTypeId = insertKey("INSERT INTO item_types (game_id, name) VALUES (?, ?)", gameId, unique("it"));
        long itemId = insertKey("INSERT INTO inventory_items (item_type_id, owner_user_id) VALUES (?, ?)",
                itemTypeId, seller);
        long listingId = insertKey("INSERT INTO market_listings (inventory_item_id, seller_id, price, "
                + "commission_rate_locked) VALUES (?, ?, 20.00, 30.00)", itemId, seller);
        long tradeId = insertKey("INSERT INTO market_trades (listing_id, buyer_id, price_paid, commission_rate, "
                + "commission_amount, seller_payout) VALUES (?, ?, 20.00, 30.00, 6.00, 14.00)",
                listingId, buyerUser);
        topUp(buyer, buyerUser, "25.00");

        posting.lockWallets(List.of(buyer, sellerWallet, systemWallet));
        posting.postLocked(PostingSource.marketTrade(tradeId), List.of(
                new PostingLeg(buyer, bd("-20.00")),
                new PostingLeg(sellerWallet, bd("14.00")),
                new PostingLeg(systemWallet, bd("6.00"))));

        assertEquals(bd("5.00"), balance(buyer));
        assertEquals(bd("14.00"), balance(sellerWallet));
        assertEquals(3, jdbc.queryForObject(
                "SELECT COUNT(*) FROM wallet_entries WHERE market_trade_id = ? AND entry_type = 'MARKET_TRADE' "
                        + "AND game_purchase_id IS NULL", Integer.class, tradeId));
        assertLedgerMatchesBalance(buyer, sellerWallet, systemWallet);
    }

    @Test
    @Transactional
    void topUpRecordsTheActorAndRejectsNonPositiveAmounts() {
        long admin = newUser();
        long target = directory.userWalletId(newUser());
        topUp(target, admin, "12.34");
        assertEquals(bd("12.34"), balance(target));
        assertEquals(admin, jdbc.queryForObject(
                "SELECT actor_user_id FROM wallet_entries WHERE wallet_id = ?", Long.class, target));
        posting.lockWallets(List.of(target));
        assertThrows(IllegalArgumentException.class, () -> posting.postLocked(
                PostingSource.demoTopup(admin), List.of(new PostingLeg(target, bd("-1.00")))));
        assertEquals(bd("12.34"), balance(target));
    }

    @Test
    @Transactional
    void lockingAMissingWalletFailsAndPostingToAnUnlockedWalletIsRejected() {
        assertThrows(IllegalStateException.class, () -> posting.lockWallets(List.of(Long.MAX_VALUE)));
        long wallet = directory.userWalletId(newUser());
        assertThrows(IllegalStateException.class, () -> posting.postLocked(
                PostingSource.demoTopup(wallet), List.of(new PostingLeg(wallet, bd("1.00")))));
    }

    @Test
    void postingWithoutACallerTransactionIsRejected() {
        assertThrows(IllegalStateException.class, () -> posting.lockWallets(List.of(1L)));
    }

    @Test
    @Transactional
    void commissionRatesAreReadAndValidatedFromPlatformSettings() {
        BigDecimal game = rates.gameRate();
        BigDecimal market = rates.marketRate();
        assertTrue(game.signum() >= 0 && game.compareTo(bd("100")) <= 0 && game.scale() == 2);
        assertTrue(market.signum() >= 0 && market.compareTo(bd("100")) <= 0 && market.scale() == 2);

        jdbc.update("UPDATE platform_settings SET setting_value = '12.5' WHERE setting_key = 'GAME_COMMISSION_RATE'");
        assertEquals(bd("12.50"), rates.gameRate());
        for (String bad : List.of("abc", "101", "-1", "12.345")) {
            jdbc.update("UPDATE platform_settings SET setting_value = ? WHERE setting_key = 'GAME_COMMISSION_RATE'", bad);
            assertThrows(IllegalStateException.class, rates::gameRate, "setting " + bad);
        }
    }

    @Test
    @Transactional
    void walletViewAndLedgerPagesAreOwnedByTheCallerAndNewestFirst() {
        long admin = newUser();
        long user = newUser();
        long other = newUser();
        long wallet = directory.userWalletId(user);
        topUp(wallet, admin, "1.00");
        topUp(wallet, admin, "2.00");
        topUp(wallet, admin, "3.00");
        topUp(directory.userWalletId(other), admin, "99.00");

        assertEquals("6.00", walletService.view(user).balance());
        var firstPage = walletService.entries(user, new PageParams(0, 2));
        assertEquals(3, firstPage.totalItems());
        assertEquals(List.of("3.00", "2.00"),
                firstPage.items().stream().map(WalletService.WalletEntry::amountDelta).toList());
        var secondPage = walletService.entries(user, new PageParams(1, 2));
        assertEquals(List.of("1.00"),
                secondPage.items().stream().map(WalletService.WalletEntry::amountDelta).toList());
        assertTrue(firstPage.items().stream().allMatch(entry -> entry.entryType().equals("DEMO_TOPUP")));
    }
}
