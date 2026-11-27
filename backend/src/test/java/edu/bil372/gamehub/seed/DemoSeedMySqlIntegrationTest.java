package edu.bil372.gamehub.seed;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.sql.Connection;
import java.util.LinkedHashMap;
import java.util.Map;
import javax.sql.DataSource;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.io.FileSystemResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceUtils;
import org.springframework.jdbc.datasource.init.ScriptUtils;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.AuthenticationException;
import org.springframework.transaction.annotation.Transactional;

/**
 * TASK-005: runs database/seed/demo_seed.sql twice against the isolated MySQL schema.
 * The whole test runs in one rolled-back transaction, so no seed rows remain.
 */
@SpringBootTest
@EnabledIfEnvironmentVariable(named = "GAMEHUB_DB_URL",
        matches = "jdbc:mysql://[^/]+/gamehub_task001_test([?].*)?")
class DemoSeedMySqlIntegrationTest {
    private static final String DEMO_PASSWORD = "GameHubDemo!2026";
    private static final String[] TABLES = {"users", "wallets", "wallet_entries", "publishers",
            "genres", "games", "game_genres", "item_types", "inventory_items"};

    @Autowired JdbcTemplate jdbc;
    @Autowired DataSource dataSource;
    @Autowired AuthenticationManager authenticationManager;

    @BeforeEach
    void assertIsolatedDatabase() {
        assertEquals("gamehub_task001_test", jdbc.queryForObject("SELECT DATABASE()", String.class));
    }

    private void runSeed() {
        // Inside the test transaction this returns the same connection JdbcTemplate uses.
        Connection connection = DataSourceUtils.getConnection(dataSource);
        try {
            ScriptUtils.executeSqlScript(connection,
                    new FileSystemResource("../database/seed/demo_seed.sql"));
        } finally {
            DataSourceUtils.releaseConnection(connection, dataSource);
        }
    }

    private Map<String, Integer> counts() {
        Map<String, Integer> result = new LinkedHashMap<>();
        for (String table : TABLES) {
            result.put(table, jdbc.queryForObject("SELECT COUNT(*) FROM " + table, Integer.class));
        }
        return result;
    }

    @Test
    @Transactional
    void seedIsIdempotentAndCreatesTheExpectedActors() {
        runSeed();
        Map<String, Integer> afterFirst = counts();
        runSeed();
        assertEquals(afterFirst, counts(), "second seed run must not change any row count");

        // SYSTEM: disabled technical account with a wallet.
        Map<String, Object> system = jdbc.queryForMap(
                "SELECT login_enabled, is_admin FROM users WHERE username = 'SYSTEM'");
        assertEquals(Boolean.FALSE, system.get("login_enabled"));
        assertEquals(Boolean.FALSE, system.get("is_admin"));
        assertEquals(1, jdbc.queryForObject(
                "SELECT COUNT(*) FROM wallets w JOIN users u ON u.user_id = w.user_id "
                        + "WHERE u.username = 'SYSTEM'", Integer.class));

        // Exactly one admin among seeded accounts.
        assertEquals(1, jdbc.queryForObject(
                "SELECT COUNT(*) FROM users WHERE username = 'admin' AND is_admin = TRUE",
                Integer.class));

        // Every seeded user has exactly one wallet; every seeded publisher has exactly one.
        assertEquals(0, jdbc.queryForObject(
                "SELECT COUNT(*) FROM users u WHERE u.email LIKE '%@gamehub.local' AND "
                        + "(SELECT COUNT(*) FROM wallets w WHERE w.user_id = u.user_id) <> 1",
                Integer.class));
        assertEquals(0, jdbc.queryForObject(
                "SELECT COUNT(*) FROM publishers p WHERE p.name IN "
                        + "('Pixel Forge Studios', 'Nebula Games') AND "
                        + "(SELECT COUNT(*) FROM wallets w WHERE w.publisher_id = p.publisher_id) <> 1",
                Integer.class));

        // Ledger conservation: balance == sum of entries for every wallet.
        assertEquals(0, jdbc.queryForObject(
                "SELECT COUNT(*) FROM wallets w WHERE w.balance <> "
                        + "(SELECT COALESCE(SUM(e.amount_delta), 0) FROM wallet_entries e "
                        + "WHERE e.wallet_id = w.wallet_id)", Integer.class));
        assertEquals(0, new BigDecimal("100.00").compareTo(jdbc.queryForObject(
                "SELECT w.balance FROM wallets w JOIN users u ON u.user_id = w.user_id "
                        + "WHERE u.username = 'alice'", BigDecimal.class)));

        // Seed items exist and are owned by real users.
        assertTrue(jdbc.queryForObject("SELECT COUNT(*) FROM inventory_items", Integer.class) >= 12);
        assertEquals(0, jdbc.queryForObject(
                "SELECT COUNT(*) FROM inventory_items i LEFT JOIN users u "
                        + "ON u.user_id = i.owner_user_id WHERE u.user_id IS NULL", Integer.class));
    }

    /** Timestamps are read as UTC by the app, so the seed must write UTC even from a non-UTC client session. */
    @Test
    @Transactional
    void seedWritesUtcTimestampsEvenWhenClientSessionIsNotUtc() {
        jdbc.execute("SET time_zone = '+03:00'");
        try {
            runSeed();
            assertEquals(0, jdbc.queryForObject(
                    "SELECT COUNT(*) FROM wallet_entries e WHERE e.entry_type = 'DEMO_TOPUP' "
                            + "AND ABS(TIMESTAMPDIFF(MINUTE, e.created_at, UTC_TIMESTAMP())) > 5", Integer.class));
        } finally {
            jdbc.execute("SET time_zone = '+00:00'");
        }
    }

    @Test
    @Transactional
    void reseedDoesNotOverwriteLaterOwnershipOrBalances() {
        runSeed();
        jdbc.update("UPDATE inventory_items SET owner_user_id = "
                + "(SELECT user_id FROM users WHERE username = 'erin') "
                + "WHERE owner_user_id = (SELECT user_id FROM users WHERE username = 'alice')");
        Integer erinItems = jdbc.queryForObject("SELECT COUNT(*) FROM inventory_items i JOIN users u "
                + "ON u.user_id = i.owner_user_id WHERE u.username = 'erin'", Integer.class);
        runSeed();
        assertEquals(erinItems, jdbc.queryForObject("SELECT COUNT(*) FROM inventory_items i JOIN users u "
                + "ON u.user_id = i.owner_user_id WHERE u.username = 'erin'", Integer.class));
        assertEquals(0, jdbc.queryForObject("SELECT COUNT(*) FROM inventory_items i JOIN users u "
                + "ON u.user_id = i.owner_user_id WHERE u.username = 'alice'", Integer.class));
    }

    @Test
    @Transactional
    void systemCannotAuthenticateButDemoPlayerCan() {
        runSeed();
        assertThrows(AuthenticationException.class, () -> authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken("SYSTEM", DEMO_PASSWORD)));
        assertThrows(AuthenticationException.class, () -> authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken("SYSTEM", "!SYSTEM-LOGIN-DISABLED")));
        var auth = authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken("alice", DEMO_PASSWORD));
        assertNotNull(auth);
        assertTrue(auth.isAuthenticated());
        assertFalse(jdbc.queryForObject("SELECT password_hash FROM users WHERE username = 'alice'",
                String.class).contains(DEMO_PASSWORD));
    }
}
