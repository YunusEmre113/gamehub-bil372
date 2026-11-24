package edu.bil372.gamehub.market;

import edu.bil372.gamehub.common.PageParams;
import edu.bil372.gamehub.common.PageResponse;
import edu.bil372.gamehub.identity.CurrentActor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class MarketController {
    /** Fields are Object so JSON numbers are rejected with VALIDATION_ERROR instead of being coerced. */
    public record CreateListingRequest(Object inventoryItemId, Object price) {}

    private final CurrentActor actor;
    private final MarketService service;
    private final MarketTradeService trades;

    public MarketController(CurrentActor actor, MarketService service, MarketTradeService trades) {
        this.actor = actor;
        this.service = service;
        this.trades = trades;
    }

    @PostMapping("/api/market/listings/{listingId}/purchase")
    public ResponseEntity<MarketTradeService.TradeReceipt> purchase(@PathVariable("listingId") String listingId) {
        long userId = actor.requireActive().userId();
        long id = MarketService.parseId(listingId, "listingId");
        return ResponseEntity.status(HttpStatus.CREATED).body(trades.purchase(userId, id));
    }

    @GetMapping("/api/inventory")
    public PageResponse<MarketService.InventoryItem> inventory(
            @RequestParam(name = "page", required = false) String page,
            @RequestParam(name = "size", required = false) String size) {
        long userId = actor.requireActive().userId();
        return service.inventory(userId, PageParams.parse(page, size));
    }

    @GetMapping("/api/market/listings")
    public PageResponse<MarketService.MarketListing> listings(
            @RequestParam(name = "page", required = false) String page,
            @RequestParam(name = "size", required = false) String size,
            @RequestParam(name = "gameId", required = false) String gameId) {
        PageParams params = PageParams.parse(page, size);
        Long game = gameId == null || gameId.isEmpty() ? null : MarketService.parseId(gameId, "gameId");
        return service.activeListings(game, params);
    }

    @PostMapping("/api/market/listings")
    public ResponseEntity<MarketService.MarketListing> create(@RequestBody CreateListingRequest request) {
        long userId = actor.requireActive().userId();
        long itemId = MarketService.parseId(request.inventoryItemId(), "inventoryItemId");
        var price = MarketService.parsePrice(request.price());
        return ResponseEntity.status(HttpStatus.CREATED).body(service.createListing(userId, itemId, price));
    }

    @PostMapping("/api/market/listings/{listingId}/cancel")
    public ResponseEntity<Void> cancel(@PathVariable("listingId") String listingId) {
        long userId = actor.requireActive().userId();
        service.cancelListing(userId, MarketService.parseId(listingId, "listingId"));
        return ResponseEntity.noContent().build();
    }
}
