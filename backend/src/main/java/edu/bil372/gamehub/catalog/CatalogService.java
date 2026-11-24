package edu.bil372.gamehub.catalog;

import edu.bil372.gamehub.common.ApiFormats;
import edu.bil372.gamehub.common.PageParams;
import edu.bil372.gamehub.common.PageResponse;
import edu.bil372.gamehub.identity.ApiException;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

/** Public catalog: only ACTIVE games are visible (docs/interfaces.md §4). */
@Service
public class CatalogService {
    public record Genre(String genreId, String name) {}

    public record GameSummary(String gameId, String title, String price, String publisherName, String coverUrl,
                              String status) {}

    public record GameDetail(String gameId, String title, String price, String publisherName, String coverUrl,
                             String status, String description, List<Genre> genres) {}

    public record GenreList(List<Genre> items) {}

    static final int MAX_QUERY_LENGTH = 100;
    private static final Pattern ID = Pattern.compile("[1-9]\\d{0,18}");

    private final CatalogRepository catalog;

    public CatalogService(CatalogRepository catalog) { this.catalog = catalog; }

    public PageResponse<GameSummary> activeGames(String rawQuery, String rawGenreId, PageParams page) {
        String query = parseQuery(rawQuery);
        Long genreId = rawGenreId == null || rawGenreId.isEmpty() ? null : parseId(rawGenreId, "genreId");
        List<GameSummary> items = catalog.activeGames(query, genreId, page.size(), page.offset()).stream()
                .map(CatalogService::toSummary).toList();
        return new PageResponse<>(items, page.page(), page.size(), catalog.countActiveGames(query, genreId));
    }

    public GameDetail activeGame(String rawGameId) {
        long gameId = parseId(rawGameId, "gameId");
        CatalogRepository.GameRow row = catalog.activeGame(gameId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "NOT_FOUND", "Oyun bulunamadı."));
        return toDetail(row);
    }

    /** Detail of a game in any status; callers must have checked visibility (publisher owner). */
    public GameDetail anyStatusDetail(long gameId) {
        return toDetail(catalog.game(gameId).orElseThrow(
                () -> new ApiException(HttpStatus.NOT_FOUND, "NOT_FOUND", "Oyun bulunamadı.")));
    }

    public static GameSummary summary(CatalogRepository.GameRow row) {
        return toSummary(row);
    }

    private GameDetail toDetail(CatalogRepository.GameRow row) {
        List<Genre> genres = catalog.genresOfGame(row.gameId()).stream().map(CatalogService::toGenre).toList();
        return new GameDetail(ApiFormats.id(row.gameId()), row.title(), ApiFormats.money(row.price()),
                row.publisherName(), row.coverUrl(), row.status(), row.description(), genres);
    }

    public GenreList genres() {
        return new GenreList(catalog.allGenres().stream().map(CatalogService::toGenre).toList());
    }

    /** Blank search means no filter; longer than 100 characters is a validation error. */
    static String parseQuery(String raw) {
        if (raw == null) return null;
        String trimmed = raw.strip();
        if (trimmed.isEmpty()) return null;
        if (trimmed.codePointCount(0, trimmed.length()) > MAX_QUERY_LENGTH) {
            throw invalid("q", "q en fazla " + MAX_QUERY_LENGTH + " karakter olabilir.");
        }
        return trimmed;
    }

    /** Decimal-string BIGINT id from a path or query parameter (docs/interfaces.md §2). */
    public static long parseId(String raw, String field) {
        if (raw != null && ID.matcher(raw).matches()) {
            try {
                return Long.parseLong(raw);
            } catch (NumberFormatException ignored) {
                // out of BIGINT range: falls through to the validation error
            }
        }
        throw invalid(field, field + " ondalık kimlik metni olmalı.");
    }

    private static ApiException invalid(String field, String message) {
        return new ApiException(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR", "Geçersiz istek.", Map.of(field, message));
    }

    private static Genre toGenre(CatalogRepository.GenreRow row) {
        return new Genre(ApiFormats.id(row.genreId()), row.name());
    }

    private static GameSummary toSummary(CatalogRepository.GameRow row) {
        return new GameSummary(ApiFormats.id(row.gameId()), row.title(), ApiFormats.money(row.price()),
                row.publisherName(), row.coverUrl(), row.status());
    }
}
