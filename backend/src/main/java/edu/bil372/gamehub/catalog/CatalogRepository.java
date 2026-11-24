package edu.bil372.gamehub.catalog;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

/** Read-only games / genres / game_genres / publishers SQL for the public catalog (TASK-007). */
@Repository
public class CatalogRepository {
    public record GameRow(long gameId, String title, BigDecimal price, String publisherName, String coverUrl,
                          String status, String description) {}

    public record GenreRow(long genreId, String name) {}

    private static final String GAME_SELECT =
            "SELECT g.game_id, g.title, g.price, p.name AS publisher_name, g.cover_url, g.status, g.description "
            + "FROM games g JOIN publishers p ON p.publisher_id = g.publisher_id ";

    private static final RowMapper<GameRow> GAME_MAPPER = (rs, rowNum) -> new GameRow(
            rs.getLong("game_id"), rs.getString("title"), rs.getBigDecimal("price"),
            rs.getString("publisher_name"), rs.getString("cover_url"), rs.getString("status"),
            rs.getString("description"));

    private static final RowMapper<GenreRow> GENRE_MAPPER = (rs, rowNum) -> new GenreRow(
            rs.getLong("genre_id"), rs.getString("name"));

    private final JdbcTemplate jdbc;

    public CatalogRepository(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    /** Shared WHERE for list and count; parameters are appended to {@code args} in order. */
    private static String activeFilter(String titleQuery, Long genreId, List<Object> args) {
        StringBuilder where = new StringBuilder("WHERE g.status = 'ACTIVE'");
        if (titleQuery != null) {
            where.append(" AND g.title LIKE ?");
            args.add("%" + escapeLike(titleQuery) + "%");
        }
        if (genreId != null) {
            where.append(" AND EXISTS (SELECT 1 FROM game_genres gg WHERE gg.game_id = g.game_id AND gg.genre_id = ?)");
            args.add(genreId);
        }
        return where.toString();
    }

    /** MySQL's default LIKE escape character is backslash. */
    static String escapeLike(String text) {
        return text.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }

    public List<GameRow> activeGames(String titleQuery, Long genreId, int limit, long offset) {
        List<Object> args = new ArrayList<>();
        String sql = GAME_SELECT + activeFilter(titleQuery, genreId, args) + " ORDER BY g.game_id LIMIT ? OFFSET ?";
        args.add(limit);
        args.add(offset);
        return jdbc.query(sql, GAME_MAPPER, args.toArray());
    }

    public long countActiveGames(String titleQuery, Long genreId) {
        List<Object> args = new ArrayList<>();
        String sql = "SELECT COUNT(*) FROM games g " + activeFilter(titleQuery, genreId, args);
        return jdbc.queryForObject(sql, Long.class, args.toArray());
    }

    public Optional<GameRow> activeGame(long gameId) {
        return jdbc.query(GAME_SELECT + "WHERE g.game_id = ? AND g.status = 'ACTIVE'", GAME_MAPPER, gameId)
                .stream().findFirst();
    }

    /** Any status; for the owning publisher's views (TASK-012). */
    public Optional<GameRow> game(long gameId) {
        return jdbc.query(GAME_SELECT + "WHERE g.game_id = ?", GAME_MAPPER, gameId).stream().findFirst();
    }

    public int countExistingGenres(List<Long> genreIds) {
        if (genreIds.isEmpty()) return 0;
        String marks = String.join(", ", java.util.Collections.nCopies(genreIds.size(), "?"));
        return jdbc.queryForObject("SELECT COUNT(*) FROM genres WHERE genre_id IN (" + marks + ")",
                Integer.class, genreIds.toArray());
    }

    public List<GenreRow> genresOfGame(long gameId) {
        return jdbc.query("SELECT ge.genre_id, ge.name FROM game_genres gg "
                + "JOIN genres ge ON ge.genre_id = gg.genre_id WHERE gg.game_id = ? ORDER BY ge.genre_id",
                GENRE_MAPPER, gameId);
    }

    public List<GenreRow> allGenres() {
        return jdbc.query("SELECT genre_id, name FROM genres ORDER BY genre_id", GENRE_MAPPER);
    }
}
