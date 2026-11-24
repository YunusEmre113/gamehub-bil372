package edu.bil372.gamehub.publisher;

import edu.bil372.gamehub.catalog.CatalogService;
import edu.bil372.gamehub.common.PageParams;
import edu.bil372.gamehub.common.PageResponse;
import edu.bil372.gamehub.common.RequestFields;
import edu.bil372.gamehub.identity.CurrentActor;
import edu.bil372.gamehub.identity.PublisherOwnership;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Publisher owner endpoints. Every publisher-scoped call checks ownership first (404 for others). */
@RestController
public class PublisherController {
    private final CurrentActor actor;
    private final PublisherOwnership ownership;
    private final PublisherService service;

    public PublisherController(CurrentActor actor, PublisherOwnership ownership, PublisherService service) {
        this.actor = actor;
        this.ownership = ownership;
        this.service = service;
    }

    @GetMapping("/api/publishers/mine")
    public PublisherService.PublisherList mine() {
        return service.mine(actor.requireActive().userId());
    }

    @GetMapping("/api/publishers/{publisherId}/games")
    public PageResponse<CatalogService.GameSummary> games(
            @PathVariable("publisherId") String publisherId,
            @RequestParam(name = "page", required = false) String page,
            @RequestParam(name = "size", required = false) String size) {
        long id = owned(publisherId);
        return service.games(id, PageParams.parse(page, size));
    }

    @PostMapping("/api/publishers/{publisherId}/games")
    public ResponseEntity<CatalogService.GameDetail> create(@PathVariable("publisherId") String publisherId,
                                                            @RequestBody Map<String, Object> body) {
        long id = owned(publisherId);
        return ResponseEntity.status(HttpStatus.CREATED).body(service.create(id, body));
    }

    @PatchMapping("/api/publishers/{publisherId}/games/{gameId}")
    public CatalogService.GameDetail update(@PathVariable("publisherId") String publisherId,
                                            @PathVariable("gameId") String gameId,
                                            @RequestBody Map<String, Object> body) {
        long id = owned(publisherId);
        return service.update(id, RequestFields.id(gameId, "gameId"), body);
    }

    @GetMapping("/api/publishers/{publisherId}/stats")
    public PublisherService.PublisherStats stats(@PathVariable("publisherId") String publisherId) {
        return service.stats(owned(publisherId));
    }

    private long owned(String rawPublisherId) {
        long id = RequestFields.id(rawPublisherId, "publisherId");
        ownership.requireOwner(id);
        return id;
    }
}
