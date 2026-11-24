package edu.bil372.gamehub.catalog;

import edu.bil372.gamehub.common.PageParams;
import edu.bil372.gamehub.common.PageResponse;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Public catalog endpoints; SecurityConfig already permits these GETs without login. */
@RestController
public class CatalogController {
    private final CatalogService service;

    public CatalogController(CatalogService service) { this.service = service; }

    @GetMapping("/api/genres")
    public CatalogService.GenreList genres() {
        return service.genres();
    }

    @GetMapping("/api/games")
    public PageResponse<CatalogService.GameSummary> games(
            @RequestParam(name = "page", required = false) String page,
            @RequestParam(name = "size", required = false) String size,
            @RequestParam(name = "q", required = false) String q,
            @RequestParam(name = "genreId", required = false) String genreId) {
        return service.activeGames(q, genreId, PageParams.parse(page, size));
    }

    @GetMapping("/api/games/{gameId}")
    public CatalogService.GameDetail game(@PathVariable("gameId") String gameId) {
        return service.activeGame(gameId);
    }
}
