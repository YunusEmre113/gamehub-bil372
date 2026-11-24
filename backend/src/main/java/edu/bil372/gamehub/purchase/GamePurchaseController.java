package edu.bil372.gamehub.purchase;

import edu.bil372.gamehub.catalog.CatalogService;
import edu.bil372.gamehub.identity.CurrentActor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class GamePurchaseController {
    private final CurrentActor actor;
    private final GamePurchaseService service;

    public GamePurchaseController(CurrentActor actor, GamePurchaseService service) {
        this.actor = actor;
        this.service = service;
    }

    /** Empty body; the buyer comes from the session and the price from the database. */
    @PostMapping("/api/games/{gameId}/purchase")
    public ResponseEntity<GamePurchaseService.PurchaseReceipt> purchase(@PathVariable("gameId") String gameId) {
        long buyerId = actor.requireActive().userId();
        long id = CatalogService.parseId(gameId, "gameId");
        return ResponseEntity.status(HttpStatus.CREATED).body(service.purchase(buyerId, id));
    }
}
