package edu.bil372.gamehub.purchase;

import java.math.BigDecimal;
import java.sql.Statement;
import java.time.LocalDateTime;
import java.util.Optional;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.stereotype.Repository;

/** games (locking read) and game_purchases SQL for TASK-008. Wallet SQL stays in the wallet module. */
@Repository
public class GamePurchaseRepository {
    public record LockedGame(long gameId, long publisherId, BigDecimal price, String status) {}

    public record PurchaseRow(long purchaseId, long gameId, BigDecimal pricePaid, BigDecimal commissionRate,
                              BigDecimal commissionAmount, BigDecimal publisherPayout, LocalDateTime purchasedAt) {}

    private final JdbcTemplate jdbc;

    public GamePurchaseRepository(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    /** Lock order step 1 (OPEN-03 / D-17): the game row. */
    public Optional<LockedGame> lockGame(long gameId) {
        return jdbc.query("SELECT game_id, publisher_id, price, status FROM games WHERE game_id = ? FOR UPDATE",
                (rs, rowNum) -> new LockedGame(rs.getLong("game_id"), rs.getLong("publisher_id"),
                        rs.getBigDecimal("price"), rs.getString("status")), gameId).stream().findFirst();
    }

    public boolean owns(long userId, long gameId) {
        Integer count = jdbc.queryForObject(
                "SELECT COUNT(*) FROM game_purchases WHERE user_id = ? AND game_id = ?", Integer.class, userId, gameId);
        return count != null && count > 0;
    }

    public long insertPurchase(long userId, long gameId, BigDecimal price, BigDecimal rate,
                               BigDecimal commission, BigDecimal payout) {
        GeneratedKeyHolder keys = new GeneratedKeyHolder();
        jdbc.update(connection -> {
            var statement = connection.prepareStatement(
                    "INSERT INTO game_purchases (user_id, game_id, price_paid, commission_rate, commission_amount, "
                    + "publisher_payout) VALUES (?, ?, ?, ?, ?, ?)", Statement.RETURN_GENERATED_KEYS);
            statement.setLong(1, userId);
            statement.setLong(2, gameId);
            statement.setBigDecimal(3, price);
            statement.setBigDecimal(4, rate);
            statement.setBigDecimal(5, commission);
            statement.setBigDecimal(6, payout);
            return statement;
        }, keys);
        return keys.getKey().longValue();
    }

    public Optional<PurchaseRow> findPurchase(long purchaseId) {
        return jdbc.query("SELECT purchase_id, game_id, price_paid, commission_rate, commission_amount, "
                + "publisher_payout, purchased_at FROM game_purchases WHERE purchase_id = ?",
                (rs, rowNum) -> new PurchaseRow(rs.getLong("purchase_id"), rs.getLong("game_id"),
                        rs.getBigDecimal("price_paid"), rs.getBigDecimal("commission_rate"),
                        rs.getBigDecimal("commission_amount"), rs.getBigDecimal("publisher_payout"),
                        rs.getObject("purchased_at", LocalDateTime.class)), purchaseId).stream().findFirst();
    }
}
