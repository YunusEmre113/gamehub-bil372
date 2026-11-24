package edu.bil372.gamehub.market;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import edu.bil372.gamehub.common.PageParams;
import edu.bil372.gamehub.identity.ApiException;
import java.math.BigDecimal;
import java.sql.PreparedStatement;
import java.sql.Statement;
import java.util.UUID;
import java.util.concurrent.Callable;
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
import org.springframework.transaction.PlatformTransactionManager;

/**
 * TASK-010 on the isolated MySQL schema. Rows are created by each test with unique names and removed in
 * a finally block (the concurrency test needs committed data, so it cannot use a rolled-back transaction).
 */
@SpringBootTest
@EnabledIfEnvironmentVariable(named = "GAMEHUB_DB_URL",
        matches = "jdbc:mysql://[^/]+/gamehub_task001_test([?].*)?")
class MarketListingMySqlIntegrationTest {
    @Autowired JdbcTemplate jdbc;
    @Autowired MarketService service;
    @Autowired PlatformTransactionManager transactionManager;

    @BeforeEach
    void assertIsolatedDatabase() {
        assertEquals("gamehub_task001_test", jdbc.queryForObject("SELECT DATABASE()", String.class));
    }

    private record Fixture(long owner, long other, long item, long itemType, long game, long publisher) {}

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
        String name = unique("m10");
        return insertKey("INSERT INTO users (username, email, password_hash) VALUES (?, ?, 'x')",
                name, name + "@example.test");
    }

    private Fixture fixture() {
        long owner = newUser();
        long other = newUser();
        long publisher = insertKey("INSERT INTO publishers (owner_user_id, name) VALUES (?, ?)", owner, unique("pub"));
        long game = insertKey("INSERT INTO games (publisher_id, title, price) VALUES (?, ?, 1.00)",
                publisher, unique("game"));
        long type = insertKey("INSERT INTO item_types (game_id, name, rarity) VALUES (?, ?, 'RARE')",
                game, unique("item"));
        long item = insertKey("INSERT INTO inventory_items (item_type_id, owner_user_id) VALUES (?, ?)", type, owner);
        return new Fixture(owner, other, item, type, game, publisher);
    }

    private void cleanup(Fixture f) {
        jdbc.update("DELETE FROM market_listings WHERE inventory_item_id = ?", f.item());
        jdbc.update("DELETE FROM inventory_items WHERE item_type_id = ?", f.itemType());
        jdbc.update("DELETE FROM item_types WHERE item_type_id = ?", f.itemType());
        jdbc.update("DELETE FROM games WHERE game_id = ?", f.game());
        jdbc.update("DELETE FROM publishers WHERE publisher_id = ?", f.publisher());
        jdbc.update("DELETE FROM users WHERE user_id IN (?, ?)", f.owner(), f.other());
    }

    private void assertApi(String code, Runnable action) {
        ApiException exception = assertThrows(ApiException.class, action::run);
        assertEquals(code, exception.code());
    }

    @Test
    void createListsOwnItemWithLockedRateAndCancelClosesIt() {
        Fixture f = fixture();
        try {
            var inventory = service.inventory(f.owner(), new PageParams(0, 20));
            assertEquals(1, inventory.totalItems());
            assertEquals(Long.toString(f.item()), inventory.items().get(0).inventoryItemId());
            assertEquals(0, service.inventory(f.other(), new PageParams(0, 20)).totalItems());

            var listing = service.createListing(f.owner(), f.item(), new BigDecimal("12.50"));
            assertEquals("ACTIVE", listing.status());
            assertEquals("12.50", listing.price());
            String expectedRate = jdbc.queryForObject(
                    "SELECT setting_value FROM platform_settings WHERE setting_key = 'MARKET_COMMISSION_RATE'",
                    String.class);
            assertEquals(0, new BigDecimal(expectedRate).compareTo(new BigDecimal(listing.commissionRateLocked())));
            assertTrue(service.activeListings(null, new PageParams(0, 100)).items().stream()
                    .anyMatch(l -> l.listingId().equals(listing.listingId())));
            assertEquals(1, service.activeListings(f.game(), new PageParams(0, 20)).totalItems());

            assertApi("CONFLICT", () -> service.createListing(f.owner(), f.item(), new BigDecimal("1.00")));
            assertApi("FORBIDDEN", () -> service.cancelListing(f.other(), Long.parseLong(listing.listingId())));

            service.cancelListing(f.owner(), Long.parseLong(listing.listingId()));
            assertEquals("CANCELLED", jdbc.queryForObject(
                    "SELECT status FROM market_listings WHERE listing_id = ?", String.class, listing.listingId()));
            assertEquals(0, service.activeListings(f.game(), new PageParams(0, 20)).totalItems());
            assertApi("LISTING_NOT_ACTIVE",
                    () -> service.cancelListing(f.owner(), Long.parseLong(listing.listingId())));

            // after cancellation the same item may be listed again; history keeps both rows
            service.createListing(f.owner(), f.item(), new BigDecimal("3.00"));
            assertEquals(2, jdbc.queryForObject(
                    "SELECT COUNT(*) FROM market_listings WHERE inventory_item_id = ?", Integer.class, f.item()));
        } finally {
            cleanup(f);
        }
    }

    @Test
    void foreignAndMissingItemsAreNotFoundAndNothingIsInserted() {
        Fixture f = fixture();
        try {
            assertApi("NOT_FOUND", () -> service.createListing(f.other(), f.item(), new BigDecimal("1.00")));
            assertApi("NOT_FOUND", () -> service.createListing(f.owner(), Long.MAX_VALUE, new BigDecimal("1.00")));
            assertApi("NOT_FOUND", () -> service.cancelListing(f.owner(), Long.MAX_VALUE));
            assertEquals(0, jdbc.queryForObject(
                    "SELECT COUNT(*) FROM market_listings WHERE inventory_item_id = ?", Integer.class, f.item()));
        } finally {
            cleanup(f);
        }
    }

    @Test
    void priceBoundsMatchTheColumnAndCheckConstraint() {
        Fixture f = fixture();
        try {
            var listing = service.createListing(f.owner(), f.item(), new BigDecimal("9999999999.99"));
            assertEquals("9999999999.99", listing.price());
            service.cancelListing(f.owner(), Long.parseLong(listing.listingId()));
            assertEquals("0.01", service.createListing(f.owner(), f.item(), new BigDecimal("0.01")).price());
        } finally {
            cleanup(f);
        }
    }

    @Test
    void concurrentListingOfTheSameItemCreatesExactlyOneActiveListing() throws Exception {
        Fixture f = fixture();
        int threads = 6;
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        try {
            CountDownLatch start = new CountDownLatch(1);
            java.util.List<Future<String>> results = new java.util.ArrayList<>();
            for (int i = 0; i < threads; i++) {
                Callable<String> task = () -> {
                    start.await();
                    try {
                        service.createListing(f.owner(), f.item(), new BigDecimal("5.00"));
                        return "OK";
                    } catch (ApiException exception) {
                        return exception.code();
                    }
                };
                results.add(pool.submit(task));
            }
            start.countDown();
            int ok = 0;
            int conflicts = 0;
            for (Future<String> result : results) {
                String code = result.get();
                if ("OK".equals(code)) ok++;
                else if ("CONFLICT".equals(code)) conflicts++;
            }
            assertEquals(1, ok);
            assertEquals(threads - 1, conflicts);
            assertEquals(1, jdbc.queryForObject(
                    "SELECT COUNT(*) FROM market_listings WHERE inventory_item_id = ? AND status = 'ACTIVE'",
                    Integer.class, f.item()));
        } finally {
            pool.shutdownNow();
            cleanup(f);
        }
    }
}
