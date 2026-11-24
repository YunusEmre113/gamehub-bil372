package edu.bil372.gamehub.library;

import edu.bil372.gamehub.catalog.CatalogService;
import edu.bil372.gamehub.common.PageParams;
import edu.bil372.gamehub.common.PageResponse;
import edu.bil372.gamehub.identity.CurrentActor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Player library and Play/Stop. Identity always comes from the session (CurrentActor). */
@RestController
public class LibraryController {
    private final CurrentActor actor;
    private final LibraryService service;

    public LibraryController(CurrentActor actor, LibraryService service) {
        this.actor = actor;
        this.service = service;
    }

    @GetMapping("/api/library")
    public PageResponse<LibraryService.LibraryGame> library(
            @RequestParam(name = "page", required = false) String page,
            @RequestParam(name = "size", required = false) String size) {
        long userId = actor.requireActive().userId();
        return service.library(userId, PageParams.parse(page, size));
    }

    @PostMapping("/api/games/{gameId}/sessions")
    public ResponseEntity<LibraryService.PlaySession> start(@PathVariable("gameId") String gameId) {
        long userId = actor.requireActive().userId();
        long id = CatalogService.parseId(gameId, "gameId");
        return ResponseEntity.status(HttpStatus.CREATED).body(service.start(userId, id));
    }

    @PostMapping("/api/sessions/{sessionId}/stop")
    public LibraryService.PlaySession stop(@PathVariable("sessionId") String sessionId) {
        long userId = actor.requireActive().userId();
        return service.stop(userId, CatalogService.parseId(sessionId, "sessionId"));
    }
}
