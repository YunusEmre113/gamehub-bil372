package edu.bil372.gamehub.market;

import edu.bil372.gamehub.common.ApiFormats;
import edu.bil372.gamehub.common.PageParams;
import edu.bil372.gamehub.common.PageResponse;
import edu.bil372.gamehub.identity.ApiException;
import edu.bil372.gamehub.wallet.CommissionRates;
import java.math.BigDecimal;
import java.util.Map;
import java.util.regex.Pattern;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Inventory view and fixed-price listing create/cancel. Lock order (D-17): item, then listing. */
@Service
public class MarketService {
    public record InventoryItem(String inventoryItemId, String itemTypeId, String gameId, String name,
                                String rarity, String acquiredAt) {}

    public record MarketListing(String listingId, String inventoryItemId, String itemTypeName, String gameId,
                                String sellerId, String price, String commissionRateLocked, String status,
                                String createdAt, String closedAt) {}

    private static final Pattern PRICE = Pattern.compile("\\d{1,10}\\.\\d{2}");
    private static final Pattern ID = Pattern.compile("[1-9]\\d{0,18}");
    private static final BigDecimal MIN_PRICE = new BigDecimal("0.01");

    private final MarketRepository market;
    private final CommissionRates rates;

    public MarketService(MarketRepository market, CommissionRates rates) {
        this.market = market;
        this.rates = rates;
    }

    public PageResponse<InventoryItem> inventory(long userId, PageParams params) {
        var items = market.inventoryForOwner(userId, params.size(), params.offset()).stream()
                .map(row -> new InventoryItem(ApiFormats.id(row.inventoryItemId()), ApiFormats.id(row.itemTypeId()),
                        ApiFormats.id(row.gameId()), row.name(), row.rarity(), ApiFormats.instant(row.acquiredAt())))
                .toList();
        return new PageResponse<>(items, params.page(), params.size(), market.countInventory(userId));
    }

    public PageResponse<MarketListing> activeListings(Long gameId, PageParams params) {
        var items = market.activeListings(gameId, params.size(), params.offset()).stream()
                .map(MarketService::toDto).toList();
        return new PageResponse<>(items, params.page(), params.size(), market.countActiveListings(gameId));
    }

    @Transactional
    public MarketListing createListing(long actorId, long inventoryItemId, BigDecimal price) {
        long owner = market.lockItemOwner(inventoryItemId).orElseThrow(MarketService::itemNotFound);
        if (owner != actorId) throw itemNotFound(); // ownership re-checked under the lock; foreign items stay hidden
        if (market.lockActiveListingId(inventoryItemId).isPresent()) throw activeExists();
        long listingId;
        try {
            listingId = market.insertListing(inventoryItemId, actorId, price, rates.marketRate());
        } catch (DuplicateKeyException exception) {
            throw activeExists();
        }
        return toDto(market.findListing(listingId).orElseThrow());
    }

    @Transactional
    public void cancelListing(long actorId, long listingId) {
        MarketRepository.ListingRow seen = market.findListing(listingId).orElseThrow(MarketService::listingNotFound);
        market.lockItemOwner(seen.inventoryItemId());
        MarketRepository.ListingRow listing = market.lockListing(listingId).orElseThrow(MarketService::listingNotFound);
        if (listing.sellerId() != actorId) {
            throw new ApiException(HttpStatus.FORBIDDEN, "FORBIDDEN", "Bu ilan size ait değil.");
        }
        if (!"ACTIVE".equals(listing.status()) || market.markCancelled(listingId) != 1) {
            throw new ApiException(HttpStatus.CONFLICT, "LISTING_NOT_ACTIVE", "İlan artık aktif değil.");
        }
    }

    /** Strict two-decimal money string, 0.01-9999999999.99 (docs/interfaces.md section 2). */
    public static BigDecimal parsePrice(Object raw) {
        if (!(raw instanceof String text) || !PRICE.matcher(text).matches()) {
            throw invalid("price", "Fiyat iki ondalıklı metin olmalı (ör. \"19.99\").");
        }
        BigDecimal price = new BigDecimal(text);
        if (price.compareTo(MIN_PRICE) < 0) throw invalid("price", "Fiyat en az 0.01 olmalı.");
        return price;
    }

    public static long parseId(Object raw, String field) {
        if (raw instanceof String text && ID.matcher(text).matches()) {
            try {
                return Long.parseLong(text);
            } catch (NumberFormatException ignored) {
                // out of BIGINT range: falls through to the validation error
            }
        }
        throw invalid(field, field + " ondalık kimlik metni olmalı.");
    }

    private static MarketListing toDto(MarketRepository.ListingRow row) {
        return new MarketListing(ApiFormats.id(row.listingId()), ApiFormats.id(row.inventoryItemId()),
                row.itemTypeName(), ApiFormats.id(row.gameId()), ApiFormats.id(row.sellerId()),
                ApiFormats.money(row.price()), ApiFormats.money(row.commissionRateLocked()), row.status(),
                ApiFormats.instant(row.createdAt()),
                row.closedAt() == null ? null : ApiFormats.instant(row.closedAt()));
    }

    private static ApiException invalid(String field, String message) {
        return new ApiException(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR", "Geçersiz istek.", Map.of(field, message));
    }

    private static ApiException itemNotFound() {
        return new ApiException(HttpStatus.NOT_FOUND, "NOT_FOUND", "Envanter eşyası bulunamadı.");
    }

    private static ApiException listingNotFound() {
        return new ApiException(HttpStatus.NOT_FOUND, "NOT_FOUND", "İlan bulunamadı.");
    }

    private static ApiException activeExists() {
        return new ApiException(HttpStatus.CONFLICT, "CONFLICT", "Bu eşya için zaten aktif bir ilan var.");
    }
}
