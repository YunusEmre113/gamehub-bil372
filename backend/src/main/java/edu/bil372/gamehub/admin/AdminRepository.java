package edu.bil372.gamehub.admin;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

/** users (admin view) and platform_settings SQL (TASK-012). Wallet writes go through WalletPosting. */
@Repository
public class AdminRepository {
    public record AdminUserRow(long userId, String username, String email, boolean loginEnabled, boolean admin,
                               LocalDateTime createdAt) {}

    static final String GAME_RATE_KEY = "GAME_COMMISSION_RATE";
    static final String MARKET_RATE_KEY = "MARKET_COMMISSION_RATE";

    private static final String USER_SELECT =
            "SELECT user_id, username, email, login_enabled, is_admin, created_at FROM users ";

    private static final RowMapper<AdminUserRow> USER_MAPPER = (rs, rowNum) -> new AdminUserRow(
            rs.getLong("user_id"), rs.getString("username"), rs.getString("email"), rs.getBoolean("login_enabled"),
            rs.getBoolean("is_admin"), rs.getObject("created_at", LocalDateTime.class));

    private final JdbcTemplate jdbc;

    public AdminRepository(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    private static String filter(String query, List<Object> args) {
        if (query == null) return "";
        String like = "%" + query.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_") + "%";
        args.add(like);
        args.add(like);
        return "WHERE username LIKE ? OR email LIKE ? ";
    }

    public List<AdminUserRow> users(String query, int limit, long offset) {
        List<Object> args = new ArrayList<>();
        String sql = USER_SELECT + filter(query, args) + "ORDER BY user_id LIMIT ? OFFSET ?";
        args.add(limit);
        args.add(offset);
        return jdbc.query(sql, USER_MAPPER, args.toArray());
    }

    public long countUsers(String query) {
        List<Object> args = new ArrayList<>();
        return jdbc.queryForObject("SELECT COUNT(*) FROM users " + filter(query, args), Long.class, args.toArray());
    }

    public Optional<AdminUserRow> findUser(long userId) {
        return jdbc.query(USER_SELECT + "WHERE user_id = ?", USER_MAPPER, userId).stream().findFirst();
    }

    /**
     * Locks every enabled admin row (ascending id) so two concurrent "disable admin" requests cannot both pass
     * the last-admin check. Returns the locked ids.
     */
    public List<Long> lockEnabledAdmins() {
        return jdbc.query("SELECT user_id FROM users WHERE is_admin = TRUE AND login_enabled = TRUE "
                + "ORDER BY user_id FOR UPDATE", (rs, rowNum) -> rs.getLong("user_id"));
    }

    public Optional<AdminUserRow> lockUser(long userId) {
        return jdbc.query(USER_SELECT + "WHERE user_id = ? FOR UPDATE", USER_MAPPER, userId).stream().findFirst();
    }

    public int setLoginEnabled(long userId, boolean enabled) {
        return jdbc.update("UPDATE users SET login_enabled = ? WHERE user_id = ?", enabled, userId);
    }

    public Optional<String> setting(String key) {
        return jdbc.query("SELECT setting_value FROM platform_settings WHERE setting_key = ?",
                (rs, rowNum) -> rs.getString("setting_value"), key).stream().findFirst();
    }

    /** Stored as the canonical two-decimal string (setting_value is VARCHAR). Returns rows changed. */
    public int updateSetting(String key, BigDecimal rate) {
        return jdbc.update("UPDATE platform_settings SET setting_value = ? WHERE setting_key = ?",
                rate.setScale(2).toPlainString(), key);
    }
}
