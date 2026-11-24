package edu.bil372.gamehub.library;

import java.sql.Statement;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.stereotype.Repository;

/**
 * game_purchases (read) and game_sessions SQL for TASK-009. Times come from the database clock
 * ({@code UTC_TIMESTAMP(6)}; the connection time zone is also +00:00), so the 8-hour rule never depends
 * on the application server's clock.
 */
@Repository
public class LibraryRepository {
    /** Recovery cap from docs/interfaces.md §1: an unclosed session counts at most 8 hours. */
    static final int MAX_SESSION_SECONDS = 8 * 60 * 60;

    public record LibraryRow(long gameId, String title, long purchaseId, LocalDateTime purchasedAt,
                             long totalPlaySeconds, Long openSessionId) {}

    public record SessionRow(long sessionId, long userId, long gameId, LocalDateTime startedAt,
                             LocalDateTime endedAt) {}

    private static final String SESSION_SELECT =
            "SELECT s.session_id, gp.user_id, gp.game_id, s.started_at, s.ended_at "
            + "FROM game_sessions s JOIN game_purchases gp ON gp.purchase_id = s.purchase_id ";

    private static final RowMapper<SessionRow> SESSION_MAPPER = (rs, rowNum) -> new SessionRow(
            rs.getLong("session_id"), rs.getLong("user_id"), rs.getLong("game_id"),
            rs.getObject("started_at", LocalDateTime.class), rs.getObject("ended_at", LocalDateTime.class));

    private final JdbcTemplate jdbc;

    public LibraryRepository(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    /** Totals count closed sessions only; an open session is added once it is stopped or recovered. */
    public List<LibraryRow> library(long userId, int limit, long offset) {
        return jdbc.query("SELECT gp.game_id, g.title, gp.purchase_id, gp.purchased_at, "
                + "COALESCE((SELECT SUM(TIMESTAMPDIFF(SECOND, s.started_at, s.ended_at)) FROM game_sessions s "
                + "WHERE s.purchase_id = gp.purchase_id AND s.ended_at IS NOT NULL), 0) AS total_play_seconds, "
                // at most one open session per purchase (open_purchase_id UNIQUE)
                + "(SELECT s.session_id FROM game_sessions s WHERE s.purchase_id = gp.purchase_id "
                + "AND s.ended_at IS NULL) AS open_session_id "
                + "FROM game_purchases gp JOIN games g ON g.game_id = gp.game_id WHERE gp.user_id = ? "
                + "ORDER BY gp.purchased_at DESC, gp.purchase_id DESC LIMIT ? OFFSET ?",
                (rs, rowNum) -> new LibraryRow(rs.getLong("game_id"), rs.getString("title"),
                        rs.getLong("purchase_id"), rs.getObject("purchased_at", LocalDateTime.class),
                        rs.getLong("total_play_seconds"), rs.getObject("open_session_id", Long.class)),
                userId, limit, offset);
    }

    public long countLibrary(long userId) {
        return jdbc.queryForObject("SELECT COUNT(*) FROM game_purchases WHERE user_id = ?", Long.class, userId);
    }

    /** Lock order step 1 (OPEN-01 / D-15): the user row serialises every start/stop of that user. */
    public boolean lockUser(long userId) {
        return !jdbc.query("SELECT user_id FROM users WHERE user_id = ? FOR UPDATE",
                (rs, rowNum) -> rs.getLong("user_id"), userId).isEmpty();
    }

    public Optional<Long> purchaseId(long userId, long gameId) {
        return jdbc.query("SELECT purchase_id FROM game_purchases WHERE user_id = ? AND game_id = ?",
                (rs, rowNum) -> rs.getLong("purchase_id"), userId, gameId).stream().findFirst();
    }

    /** Closes the user's open sessions older than 8 hours at started_at + 8h. Returns how many. */
    public int recoverStaleSessions(long userId) {
        return jdbc.update("UPDATE game_sessions s JOIN game_purchases gp ON gp.purchase_id = s.purchase_id "
                + "SET s.ended_at = s.started_at + INTERVAL " + MAX_SESSION_SECONDS + " SECOND "
                + "WHERE gp.user_id = ? AND s.ended_at IS NULL "
                + "AND s.started_at <= UTC_TIMESTAMP(6) - INTERVAL " + MAX_SESSION_SECONDS + " SECOND", userId);
    }

    public int countOpenSessions(long userId) {
        return jdbc.queryForObject("SELECT COUNT(*) FROM game_sessions s "
                + "JOIN game_purchases gp ON gp.purchase_id = s.purchase_id "
                + "WHERE gp.user_id = ? AND s.ended_at IS NULL", Integer.class, userId);
    }

    public long insertSession(long purchaseId) {
        GeneratedKeyHolder keys = new GeneratedKeyHolder();
        jdbc.update(connection -> {
            var statement = connection.prepareStatement(
                    "INSERT INTO game_sessions (purchase_id, started_at) VALUES (?, UTC_TIMESTAMP(6))",
                    Statement.RETURN_GENERATED_KEYS);
            statement.setLong(1, purchaseId);
            return statement;
        }, keys);
        return keys.getKey().longValue();
    }

    public Optional<SessionRow> findSession(long sessionId) {
        return jdbc.query(SESSION_SELECT + "WHERE s.session_id = ?", SESSION_MAPPER, sessionId).stream().findFirst();
    }

    /** Lock order step 2: the session row itself, after the owner's user row. */
    public Optional<SessionRow> lockSession(long sessionId) {
        return jdbc.query(SESSION_SELECT + "WHERE s.session_id = ? FOR UPDATE", SESSION_MAPPER, sessionId)
                .stream().findFirst();
    }

    /** Manual stop records the real end time, capped at started_at + 8h for a stale session. */
    public int stop(long sessionId) {
        return jdbc.update("UPDATE game_sessions SET ended_at = LEAST(UTC_TIMESTAMP(6), "
                + "started_at + INTERVAL " + MAX_SESSION_SECONDS + " SECOND) "
                + "WHERE session_id = ? AND ended_at IS NULL", sessionId);
    }
}
