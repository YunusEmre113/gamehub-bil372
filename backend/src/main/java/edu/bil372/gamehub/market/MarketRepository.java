package edu.bil372.gamehub.market;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.stereotype.Repository;

/** All inventory_items / item_types / market_listings SQL (market module). */
@Repository
public class MarketRepository {
    public record InventoryRow(long inventoryItemId, long itemTypeId, long gameId, String name,
                               String rarity, LocalDateTime acquiredAt) {}

    public record ListingRow(long listingId, long inventoryItemId, String itemTypeName, long gameId,
                             long sellerId, BigDecimal price, BigDecimal commissionRateLocked,
                             String status, LocalDateTime createdAt, LocalDateTime closedAt) {}

    private static final String LISTING_SELECT =
            "SELECT l.listing_id, l.inventory_item_id, it.name AS item_name, it.game_id, l.seller_id, "
            + "l.price, l.commission_rate_locked, l.status, l.created_at, l.closed_at "
            + "FROM market_listings l "
            + "JOIN inventory_items ii ON ii.inventory_item_id = l.inventory_item_id "
            + "JOIN item_types it ON it.item_type_id = ii.item_type_id ";

    private static final RowMapper<ListingRow> LISTING_MAPPER = (rs, rowNum) -> new ListingRow(
            rs.getLong("listing_id"), rs.getLong("inventory_item_id"), rs.getString("item_name"),
            rs.getLong("game_id"), rs.getLong("seller_id"), rs.getBigDecimal("price"),
            rs.getBigDecimal("commission_rate_locked"), rs.getString("status"),
            rs.getObject("created_at", LocalDateTime.class), rs.getObject("closed_at", LocalDateTime.class));

    private static final RowMapper<InventoryRow> INVENTORY_MAPPER = (rs, rowNum) -> new InventoryRow(
            rs.getLong("inventory_item_id"), rs.getLong("item_type_id"), rs.getLong("game_id"),
            rs.getString("name"), rs.getString("rarity"), rs.getObject("acquired_at", LocalDateTime.class));

    private final JdbcTemplate jdbc;

    public MarketRepository(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    public List<InventoryRow> inventoryForOwner(long ownerId, int limit, long offset) {
        return jdbc.query("SELECT ii.inventory_item_id, ii.item_type_id, it.game_id, it.name, it.rarity, "
                + "ii.acquired_at FROM inventory_items ii "
                + "JOIN item_types it ON it.item_type_id = ii.item_type_id "
                + "WHERE ii.owner_user_id = ? ORDER BY ii.inventory_item_id LIMIT ? OFFSET ?",
                INVENTORY_MAPPER, ownerId, limit, offset);
    }

    public long countInventory(long ownerId) {
        return jdbc.queryForObject("SELECT COUNT(*) FROM inventory_items WHERE owner_user_id = ?",
                Long.class, ownerId);
    }

    /** Lock order step 1 (D-17): the inventory item row. Returns its owner. */
    public Optional<Long> lockItemOwner(long inventoryItemId) {
        return jdbc.query("SELECT owner_user_id FROM inventory_items WHERE inventory_item_id = ? FOR UPDATE",
                (rs, rowNum) -> rs.getLong("owner_user_id"), inventoryItemId).stream().findFirst();
    }

    /** Lock order step 2: the item's ACTIVE listing, if any. */
    public Optional<Long> lockActiveListingId(long inventoryItemId) {
        return jdbc.query("SELECT listing_id FROM market_listings "
                + "WHERE inventory_item_id = ? AND status = 'ACTIVE' FOR UPDATE",
                (rs, rowNum) -> rs.getLong("listing_id"), inventoryItemId).stream().findFirst();
    }

    public long insertListing(long inventoryItemId, long sellerId, BigDecimal price, BigDecimal rate) {
        GeneratedKeyHolder keys = new GeneratedKeyHolder();
        jdbc.update(connection -> {
            var statement = connection.prepareStatement(
                    "INSERT INTO market_listings (inventory_item_id, seller_id, price, commission_rate_locked) "
                    + "VALUES (?, ?, ?, ?)", java.sql.Statement.RETURN_GENERATED_KEYS);
            statement.setLong(1, inventoryItemId);
            statement.setLong(2, sellerId);
            statement.setBigDecimal(3, price);
            statement.setBigDecimal(4, rate);
            return statement;
        }, keys);
        return keys.getKey().longValue();
    }

    public Optional<ListingRow> findListing(long listingId) {
        return jdbc.query(LISTING_SELECT + "WHERE l.listing_id = ?", LISTING_MAPPER, listingId)
                .stream().findFirst();
    }

    /** Locks the listing row itself, then returns its current state. */
    public Optional<ListingRow> lockListing(long listingId) {
        Optional<Long> locked = jdbc.query("SELECT listing_id FROM market_listings WHERE listing_id = ? FOR UPDATE",
                (rs, rowNum) -> rs.getLong("listing_id"), listingId).stream().findFirst();
        return locked.flatMap(this::findListing);
    }

    public int markCancelled(long listingId) {
        return jdbc.update("UPDATE market_listings SET status = 'CANCELLED', closed_at = CURRENT_TIMESTAMP(6) "
                + "WHERE listing_id = ? AND status = 'ACTIVE'", listingId);
    }

    public List<ListingRow> activeListings(Long gameId, int limit, long offset) {
        if (gameId == null) {
            return jdbc.query(LISTING_SELECT + "WHERE l.status = 'ACTIVE' "
                    + "ORDER BY l.created_at DESC, l.listing_id DESC LIMIT ? OFFSET ?",
                    LISTING_MAPPER, limit, offset);
        }
        return jdbc.query(LISTING_SELECT + "WHERE l.status = 'ACTIVE' AND it.game_id = ? "
                + "ORDER BY l.created_at DESC, l.listing_id DESC LIMIT ? OFFSET ?",
                LISTING_MAPPER, gameId, limit, offset);
    }

    public long countActiveListings(Long gameId) {
        if (gameId == null) {
            return jdbc.queryForObject("SELECT COUNT(*) FROM market_listings WHERE status = 'ACTIVE'", Long.class);
        }
        return jdbc.queryForObject("SELECT COUNT(*) FROM market_listings l "
                + "JOIN inventory_items ii ON ii.inventory_item_id = l.inventory_item_id "
                + "JOIN item_types it ON it.item_type_id = ii.item_type_id "
                + "WHERE l.status = 'ACTIVE' AND it.game_id = ?", Long.class, gameId);
    }
}
