package edu.bil372.gamehub.identity;

import java.sql.PreparedStatement;
import java.sql.Statement;
import java.util.List;
import java.util.Optional;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.stereotype.Repository;

@Repository
public class AuthRepository {
    public record UserRow(long userId, String username, String passwordHash,
                          boolean loginEnabled, boolean admin) {}

    private static final RowMapper<UserRow> USER_MAPPER = (rs, rowNum) -> new UserRow(
            rs.getLong("user_id"), rs.getString("username"), rs.getString("password_hash"),
            rs.getBoolean("login_enabled"), rs.getBoolean("is_admin"));

    private final JdbcTemplate jdbc;

    public AuthRepository(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    public Optional<UserRow> findByUsername(String username) {
        return jdbc.query("SELECT user_id, username, password_hash, login_enabled, is_admin "
                + "FROM users WHERE username = ?", USER_MAPPER, username).stream().findFirst();
    }

    public Optional<UserRow> findById(long userId) {
        return jdbc.query("SELECT user_id, username, password_hash, login_enabled, is_admin "
                + "FROM users WHERE user_id = ?", USER_MAPPER, userId).stream().findFirst();
    }

    public long insertUser(String username, String email, String passwordHash) {
        GeneratedKeyHolder keys = new GeneratedKeyHolder();
        jdbc.update(connection -> {
            PreparedStatement statement = connection.prepareStatement(
                    "INSERT INTO users (username, email, password_hash) VALUES (?, ?, ?)",
                    Statement.RETURN_GENERATED_KEYS);
            statement.setString(1, username);
            statement.setString(2, email);
            statement.setString(3, passwordHash);
            return statement;
        }, keys);
        if (keys.getKey() == null) throw new IllegalStateException("User insert returned no key");
        return keys.getKey().longValue();
    }

    public void insertWallet(long userId) {
        jdbc.update("INSERT INTO wallets (user_id) VALUES (?)", userId);
    }

    public List<String> publisherIds(long userId) {
        return jdbc.query("SELECT publisher_id FROM publishers WHERE owner_user_id = ? "
                + "ORDER BY publisher_id", (rs, rowNum) -> Long.toString(rs.getLong(1)), userId);
    }

    public boolean ownsPublisher(long userId, long publisherId) {
        Integer count = jdbc.queryForObject("SELECT COUNT(*) FROM publishers "
                + "WHERE publisher_id = ? AND owner_user_id = ?", Integer.class, publisherId, userId);
        return count != null && count == 1;
    }
}
