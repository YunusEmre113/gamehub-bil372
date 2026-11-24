package edu.bil372.gamehub.admin;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import edu.bil372.gamehub.common.PageParams;
import edu.bil372.gamehub.identity.ApiException;
import edu.bil372.gamehub.wallet.CommissionRates;
import java.math.BigDecimal;
import java.sql.PreparedStatement;
import java.sql.Statement;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.transaction.annotation.Transactional;

/**
 * TASK-012 admin functions on the isolated MySQL schema. Every test runs in one transaction that is rolled back,
 * so platform_settings, balances and account flags are restored automatically.
 */
@SpringBootTest
@Transactional
@EnabledIfEnvironmentVariable(named = "GAMEHUB_DB_URL",
        matches = "jdbc:mysql://[^/]+/gamehub_task001_test([?].*)?")
class AdminMySqlIntegrationTest {
    @Autowired JdbcTemplate jdbc;
    @Autowired AdminService service;
    @Autowired CommissionRates rates;

    private String tag;
    private long admin;
    private long admin2;
    private long player;

    private long insertKey(String sql, Object... args) {
        GeneratedKeyHolder keys = new GeneratedKeyHolder();
        jdbc.update(connection -> {
            PreparedStatement statement = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS);
            for (int i = 0; i < args.length; i++) statement.setObject(i + 1, args[i]);
            return statement;
        }, keys);
        return keys.getKey().longValue();
    }

    private long user(String suffix, boolean isAdmin) {
        long id = insertKey("INSERT INTO users (username, email, password_hash, is_admin) VALUES (?, ?, 'x', ?)",
                tag + suffix, tag + suffix + "@example.test", isAdmin);
        jdbc.update("INSERT INTO wallets (user_id) VALUES (?)", id);
        return id;
    }

    @BeforeEach
    void fixture() {
        assertEquals("gamehub_task001_test", jdbc.queryForObject("SELECT DATABASE()", String.class));
        tag = "a12" + UUID.randomUUID().toString().replace("-", "").substring(0, 12);
        admin = user("adm", true);
        admin2 = user("adm2", true);
        player = user("ply", false);
    }

    private long systemUserId() {
        var existing = jdbc.query("SELECT user_id FROM users WHERE username = 'SYSTEM'", (rs, n) -> rs.getLong(1));
        if (!existing.isEmpty()) return existing.get(0);
        long id = insertKey("INSERT INTO users (username, email, password_hash, login_enabled) "
                + "VALUES ('SYSTEM', ?, 'x', FALSE)", tag + "sys@example.test");
        jdbc.update("INSERT INTO wallets (user_id) VALUES (?)", id);
        return id;
    }

    private void assertConflict(Runnable action) {
        assertEquals("CONFLICT", assertThrows(ApiException.class, action::run).code());
    }

    @Test
    void userSearchIsPagedAndEscaped() {
        var page = service.users(tag, new PageParams(0, 2));
        assertEquals(3, page.totalItems());
        assertEquals(2, page.items().size());
        assertEquals(String.valueOf(admin), page.items().get(0).userId());
        assertTrue(page.items().get(0).isAdmin());
        assertEquals(0, service.users(tag + "%", new PageParams(0, 20)).totalItems());
    }

    @Test
    void adminDisablesAndEnablesAccounts() {
        var disabled = service.setLoginEnabled(admin, player, Map.of("loginEnabled", false));
        assertFalse(disabled.loginEnabled());
        assertFalse(jdbc.queryForObject("SELECT login_enabled FROM users WHERE user_id = ?", Boolean.class, player));
        assertTrue(service.setLoginEnabled(admin, player, Map.of("loginEnabled", true)).loginEnabled());
        // another enabled admin may be disabled while the acting admin stays enabled
        assertFalse(service.setLoginEnabled(admin, admin2, Map.of("loginEnabled", false)).loginEnabled());
    }

    @Test
    void protectedAccountsCannotBeChanged() {
        assertConflict(() -> service.setLoginEnabled(admin, admin, Map.of("loginEnabled", false)));
        long system = systemUserId();
        assertConflict(() -> service.setLoginEnabled(admin, system, Map.of("loginEnabled", true)));
        assertConflict(() -> service.setLoginEnabled(admin, system, Map.of("loginEnabled", false)));
        assertFalse(jdbc.queryForObject("SELECT login_enabled FROM users WHERE user_id = ?", Boolean.class, system));
        assertEquals("NOT_FOUND", assertThrows(ApiException.class,
                () -> service.setLoginEnabled(admin, Long.MAX_VALUE, Map.of("loginEnabled", false))).code());
    }

    @Test
    void topupWritesDemoLedgerEntryAndBalance() {
        var first = service.topup(admin, Map.of("targetUserId", String.valueOf(player), "amount", "25.50"));
        assertEquals("25.50", first.balance());
        var second = service.topup(admin, Map.of("targetUserId", String.valueOf(player), "amount", "10.00"));
        assertEquals("35.50", second.balance());
        assertEquals("10.00", second.amount());

        Map<String, Object> entry = jdbc.queryForMap("SELECT e.entry_type, e.amount_delta, e.actor_user_id, w.user_id "
                + "FROM wallet_entries e JOIN wallets w ON w.wallet_id = e.wallet_id WHERE e.entry_id = ?",
                Long.parseLong(second.entryId()));
        assertEquals("DEMO_TOPUP", entry.get("entry_type"));
        assertEquals(0, new BigDecimal("10.00").compareTo((BigDecimal) entry.get("amount_delta")));
        assertEquals(admin, ((Number) entry.get("actor_user_id")).longValue());
        assertEquals(player, ((Number) entry.get("user_id")).longValue());
        assertEquals(0, new BigDecimal("35.50").compareTo(jdbc.queryForObject(
                "SELECT balance FROM wallets WHERE user_id = ?", BigDecimal.class, player)));
    }

    @Test
    void topupRejectsSystemAndUnknownUsers() {
        long system = systemUserId();
        BigDecimal before = jdbc.queryForObject("SELECT balance FROM wallets WHERE user_id = ?", BigDecimal.class, system);
        assertConflict(() -> service.topup(admin, Map.of("targetUserId", String.valueOf(system), "amount", "5.00")));
        assertEquals(0, before.compareTo(jdbc.queryForObject("SELECT balance FROM wallets WHERE user_id = ?",
                BigDecimal.class, system)));
        assertEquals("NOT_FOUND", assertThrows(ApiException.class,
                () -> service.topup(admin, Map.of("targetUserId", "999999999999", "amount", "5.00"))).code());
    }

    @Test
    void commissionChangeIsStoredAndReadByWalletModule() {
        var updated = service.setCommission("GAME", Map.of("rate", "12.50"));
        assertEquals("12.50", updated.gameRate());
        assertEquals("12.50", jdbc.queryForObject(
                "SELECT setting_value FROM platform_settings WHERE setting_key = 'GAME_COMMISSION_RATE'", String.class));
        assertEquals(0, new BigDecimal("12.50").compareTo(rates.gameRate()));
        assertEquals("0.00", service.setCommission("MARKET", Map.of("rate", "0.00")).marketRate());
    }
}
