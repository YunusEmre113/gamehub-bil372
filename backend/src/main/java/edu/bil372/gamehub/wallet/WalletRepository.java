package edu.bil372.gamehub.wallet;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

/** All wallet / wallet_entries / platform_settings SQL lives here (wallet module only). */
@Repository
public class WalletRepository {
    public record EntryRow(long entryId, String entryType, BigDecimal amountDelta,
                           Long marketTradeId, Long gamePurchaseId, LocalDateTime createdAt) {}

    private static final RowMapper<EntryRow> ENTRY_MAPPER = (rs, rowNum) -> {
        long entryId = rs.getLong("entry_id");
        long tradeId = rs.getLong("market_trade_id");
        Long trade = rs.wasNull() ? null : tradeId;
        long purchaseId = rs.getLong("game_purchase_id");
        Long purchase = rs.wasNull() ? null : purchaseId;
        return new EntryRow(entryId, rs.getString("entry_type"), rs.getBigDecimal("amount_delta"),
                trade, purchase, rs.getObject("created_at", LocalDateTime.class));
    };

    private final JdbcTemplate jdbc;

    public WalletRepository(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    /** Single-PK row lock; callers must take locks in ascending wallet_id order. */
    Optional<BigDecimal> lockBalance(long walletId) {
        return jdbc.query("SELECT balance FROM wallets WHERE wallet_id = ? FOR UPDATE",
                (rs, rowNum) -> rs.getBigDecimal("balance"), walletId).stream().findFirst();
    }

    int updateBalance(long walletId, BigDecimal balance) {
        return jdbc.update("UPDATE wallets SET balance = ? WHERE wallet_id = ?", balance, walletId);
    }

    void insertEntry(long walletId, String entryType, BigDecimal amountDelta,
                     Long marketTradeId, Long gamePurchaseId, Long actorUserId) {
        jdbc.update("INSERT INTO wallet_entries (wallet_id, entry_type, amount_delta, "
                        + "market_trade_id, game_purchase_id, actor_user_id) VALUES (?, ?, ?, ?, ?, ?)",
                walletId, entryType, amountDelta, marketTradeId, gamePurchaseId, actorUserId);
    }

    Optional<Long> lastEntryId(long walletId) {
        return jdbc.query("SELECT MAX(entry_id) AS entry_id FROM wallet_entries WHERE wallet_id = ?",
                (rs, rowNum) -> rs.getObject("entry_id", Long.class), walletId).stream()
                .filter(java.util.Objects::nonNull).findFirst();
    }

    Optional<Long> walletIdForUser(long userId) {
        return jdbc.query("SELECT wallet_id FROM wallets WHERE user_id = ?",
                (rs, rowNum) -> rs.getLong("wallet_id"), userId).stream().findFirst();
    }

    Optional<Long> walletIdForPublisher(long publisherId) {
        return jdbc.query("SELECT wallet_id FROM wallets WHERE publisher_id = ?",
                (rs, rowNum) -> rs.getLong("wallet_id"), publisherId).stream().findFirst();
    }

    /** D-20: the SYSTEM account is the user named 'SYSTEM'; its wallet is the platform wallet. */
    Optional<Long> systemWalletId() {
        return jdbc.query("SELECT w.wallet_id FROM wallets w JOIN users u ON u.user_id = w.user_id "
                + "WHERE u.username = 'SYSTEM'", (rs, rowNum) -> rs.getLong("wallet_id"))
                .stream().findFirst();
    }

    Optional<BigDecimal> balanceForUser(long userId) {
        return jdbc.query("SELECT balance FROM wallets WHERE user_id = ?",
                (rs, rowNum) -> rs.getBigDecimal("balance"), userId).stream().findFirst();
    }

    long countEntriesForUser(long userId) {
        Long count = jdbc.queryForObject("SELECT COUNT(*) FROM wallet_entries e "
                + "JOIN wallets w ON w.wallet_id = e.wallet_id WHERE w.user_id = ?", Long.class, userId);
        return count == null ? 0 : count;
    }

    List<EntryRow> entriesForUser(long userId, int limit, long offset) {
        return jdbc.query("SELECT e.entry_id, e.entry_type, e.amount_delta, e.market_trade_id, "
                + "e.game_purchase_id, e.created_at FROM wallet_entries e "
                + "JOIN wallets w ON w.wallet_id = e.wallet_id WHERE w.user_id = ? "
                + "ORDER BY e.created_at DESC, e.entry_id DESC LIMIT ? OFFSET ?",
                ENTRY_MAPPER, userId, limit, offset);
    }

    Optional<String> setting(String key) {
        return jdbc.query("SELECT setting_value FROM platform_settings WHERE setting_key = ?",
                (rs, rowNum) -> rs.getString("setting_value"), key).stream().findFirst();
    }
}
