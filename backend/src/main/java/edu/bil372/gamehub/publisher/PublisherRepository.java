package edu.bil372.gamehub.publisher;

import edu.bil372.gamehub.catalog.CatalogRepository;
import java.math.BigDecimal;
import java.sql.Statement;
import java.sql.Types;
import java.util.List;
import java.util.Optional;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.stereotype.Repository;

/** publishers / games / game_genres writes and publisher statistics (TASK-012). */
@Repository
public class PublisherRepository {
    public record PublisherRow(long publisherId, String name, String status) {}

    public record StatsRow(long salesCount, BigDecimal grossRevenue, BigDecimal netRevenue) {}

    private final JdbcTemplate jdbc;

    public PublisherRepository(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    public List<PublisherRow> ownedBy(long userId) {
        return jdbc.query("SELECT publisher_id, name, status FROM publishers WHERE owner_user_id = ? ORDER BY publisher_id",
                (rs, rowNum) -> new PublisherRow(rs.getLong("publisher_id"), rs.getString("name"), rs.getString("status")),
                userId);
    }

    public List<CatalogRepository.GameRow> games(long publisherId, int limit, long offset) {
        return jdbc.query("SELECT g.game_id, g.title, g.price, p.name AS publisher_name, g.cover_url, g.status, "
                + "g.description FROM games g JOIN publishers p ON p.publisher_id = g.publisher_id "
                + "WHERE g.publisher_id = ? ORDER BY g.game_id LIMIT ? OFFSET ?",
                (rs, rowNum) -> new CatalogRepository.GameRow(rs.getLong("game_id"), rs.getString("title"),
                        rs.getBigDecimal("price"), rs.getString("publisher_name"), rs.getString("cover_url"),
                        rs.getString("status"), rs.getString("description")), publisherId, limit, offset);
    }

    public long countGames(long publisherId) {
        return jdbc.queryForObject("SELECT COUNT(*) FROM games WHERE publisher_id = ?", Long.class, publisherId);
    }

    public long insertGame(long publisherId, String title, String description, BigDecimal price, String coverUrl) {
        GeneratedKeyHolder keys = new GeneratedKeyHolder();
        jdbc.update(connection -> {
            var statement = connection.prepareStatement("INSERT INTO games (publisher_id, title, description, price, "
                    + "cover_url, status) VALUES (?, ?, ?, ?, ?, 'ACTIVE')", Statement.RETURN_GENERATED_KEYS);
            statement.setLong(1, publisherId);
            statement.setString(2, title);
            statement.setString(3, description);
            statement.setBigDecimal(4, price);
            statement.setString(5, coverUrl);
            return statement;
        }, keys);
        return keys.getKey().longValue();
    }

    /** Lock order: the game row first, as in game purchase (D-17). Returns its publisher. */
    public Optional<Long> lockGamePublisher(long gameId) {
        return jdbc.query("SELECT publisher_id FROM games WHERE game_id = ? FOR UPDATE",
                (rs, rowNum) -> rs.getLong("publisher_id"), gameId).stream().findFirst();
    }

    public void updateTitle(long gameId, String title) {
        jdbc.update("UPDATE games SET title = ? WHERE game_id = ?", title, gameId);
    }

    public void updateDescription(long gameId, String description) {
        jdbc.update("UPDATE games SET description = ? WHERE game_id = ?",
                ps -> { ps.setObject(1, description, Types.LONGVARCHAR); ps.setLong(2, gameId); });
    }

    public void updatePrice(long gameId, BigDecimal price) {
        jdbc.update("UPDATE games SET price = ? WHERE game_id = ?", price, gameId);
    }

    public void updateCoverUrl(long gameId, String coverUrl) {
        jdbc.update("UPDATE games SET cover_url = ? WHERE game_id = ?",
                ps -> { ps.setObject(1, coverUrl, Types.VARCHAR); ps.setLong(2, gameId); });
    }

    public void updateStatus(long gameId, String status) {
        jdbc.update("UPDATE games SET status = ? WHERE game_id = ?", status, gameId);
    }

    public void replaceGenres(long gameId, List<Long> genreIds) {
        jdbc.update("DELETE FROM game_genres WHERE game_id = ?", gameId);
        for (long genreId : genreIds) {
            jdbc.update("INSERT INTO game_genres (game_id, genre_id) VALUES (?, ?)", gameId, genreId);
        }
    }

    /** Sales are counted once per licence from game_purchases (ledger rows are not used). */
    public StatsRow stats(long publisherId) {
        return jdbc.queryForObject("SELECT COUNT(gp.purchase_id) AS sales, COALESCE(SUM(gp.price_paid), 0) AS gross, "
                + "COALESCE(SUM(gp.publisher_payout), 0) AS net FROM games g "
                + "LEFT JOIN game_purchases gp ON gp.game_id = g.game_id WHERE g.publisher_id = ?",
                (rs, rowNum) -> new StatsRow(rs.getLong("sales"), rs.getBigDecimal("gross"), rs.getBigDecimal("net")),
                publisherId);
    }
}
