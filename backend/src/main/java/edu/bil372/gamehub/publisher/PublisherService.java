package edu.bil372.gamehub.publisher;

import edu.bil372.gamehub.catalog.CatalogRepository;
import edu.bil372.gamehub.catalog.CatalogService;
import edu.bil372.gamehub.common.ApiFormats;
import edu.bil372.gamehub.common.PageParams;
import edu.bil372.gamehub.common.PageResponse;
import edu.bil372.gamehub.common.RequestFields;
import edu.bil372.gamehub.identity.ApiException;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Publisher owner functions (TASK-012). Ownership is checked by the controller via PublisherOwnership before
 * any call here; a game of another publisher is reported as 404 so ids of foreign games are not confirmed.
 * Price changes never touch past purchases (their price/rate are snapshots in game_purchases).
 */
@Service
public class PublisherService {
    public record PublisherSummary(String publisherId, String name, String status) {}

    public record PublisherList(List<PublisherSummary> items) {}

    public record PublisherStats(String publisherId, long salesCount, String grossRevenue, String netRevenue) {}

    static final int MAX_TITLE = 220;
    static final int MAX_DESCRIPTION = 5000;
    static final int MAX_COVER_URL = 1024;
    private static final Set<String> CREATE_KEYS = Set.of("title", "description", "price", "coverUrl", "genreIds");
    private static final Set<String> PATCH_KEYS = Set.of("title", "description", "price", "coverUrl", "status", "genreIds");

    private final PublisherRepository publishers;
    private final CatalogRepository catalog;
    private final CatalogService catalogService;

    public PublisherService(PublisherRepository publishers, CatalogRepository catalog, CatalogService catalogService) {
        this.publishers = publishers;
        this.catalog = catalog;
        this.catalogService = catalogService;
    }

    public PublisherList mine(long userId) {
        return new PublisherList(publishers.ownedBy(userId).stream()
                .map(row -> new PublisherSummary(ApiFormats.id(row.publisherId()), row.name(), row.status())).toList());
    }

    public PageResponse<CatalogService.GameSummary> games(long publisherId, PageParams page) {
        List<CatalogService.GameSummary> items = publishers.games(publisherId, page.size(), page.offset()).stream()
                .map(CatalogService::summary).toList();
        return new PageResponse<>(items, page.page(), page.size(), publishers.countGames(publisherId));
    }

    @Transactional
    public CatalogService.GameDetail create(long publisherId, Map<String, Object> body) {
        RequestFields.onlyKeys(body, CREATE_KEYS);
        String title = RequestFields.text(body.get("title"), "title", MAX_TITLE);
        String description = RequestFields.optionalText(body.get("description"), "description", MAX_DESCRIPTION);
        BigDecimal price = RequestFields.money(body.get("price"), "price", BigDecimal.ZERO);
        String coverUrl = coverUrl(body.get("coverUrl"));
        if (!body.containsKey("genreIds")) throw RequestFields.invalid("genreIds", "genreIds zorunlu (boş dizi olabilir).");
        List<Long> genreIds = genres(body.get("genreIds"));
        long gameId = publishers.insertGame(publisherId, title, description, price, coverUrl);
        publishers.replaceGenres(gameId, genreIds);
        return catalogService.anyStatusDetail(gameId);
    }

    @Transactional
    public CatalogService.GameDetail update(long publisherId, long gameId, Map<String, Object> body) {
        RequestFields.onlyKeys(body, PATCH_KEYS);
        if (body.isEmpty()) {
            throw RequestFields.invalid("body", "En az bir alan gönderilmeli: " + String.join(", ", PATCH_KEYS));
        }
        // validate every field before locking or writing anything
        String title = body.containsKey("title") ? RequestFields.text(body.get("title"), "title", MAX_TITLE) : null;
        String description = RequestFields.optionalText(body.get("description"), "description", MAX_DESCRIPTION);
        BigDecimal price = body.containsKey("price") ? RequestFields.money(body.get("price"), "price", BigDecimal.ZERO) : null;
        String coverUrl = coverUrl(body.get("coverUrl"));
        String status = body.containsKey("status") ? status(body.get("status")) : null;
        List<Long> genreIds = body.containsKey("genreIds") ? genres(body.get("genreIds")) : null;

        long owner = publishers.lockGamePublisher(gameId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "NOT_FOUND", "Oyun bulunamadı."));
        if (owner != publisherId) throw new ApiException(HttpStatus.NOT_FOUND, "NOT_FOUND", "Oyun bulunamadı.");

        if (title != null) publishers.updateTitle(gameId, title);
        if (body.containsKey("description")) publishers.updateDescription(gameId, description);
        if (price != null) publishers.updatePrice(gameId, price);
        if (body.containsKey("coverUrl")) publishers.updateCoverUrl(gameId, coverUrl);
        if (status != null) publishers.updateStatus(gameId, status);
        if (genreIds != null) publishers.replaceGenres(gameId, genreIds);
        return catalogService.anyStatusDetail(gameId);
    }

    public PublisherStats stats(long publisherId) {
        PublisherRepository.StatsRow row = publishers.stats(publisherId);
        return new PublisherStats(ApiFormats.id(publisherId), row.salesCount(), ApiFormats.money(row.grossRevenue()),
                ApiFormats.money(row.netRevenue()));
    }

    private static String coverUrl(Object raw) {
        String url = RequestFields.optionalText(raw, "coverUrl", MAX_COVER_URL);
        if (url != null && !(url.startsWith("https://") || url.startsWith("http://"))) {
            throw RequestFields.invalid("coverUrl", "coverUrl http(s) adresi olmalı.");
        }
        return url;
    }

    private static String status(Object raw) {
        if ("ACTIVE".equals(raw) || "INACTIVE".equals(raw)) return (String) raw;
        throw RequestFields.invalid("status", "status ACTIVE veya INACTIVE olmalı.");
    }

    private List<Long> genres(Object raw) {
        List<Long> ids = RequestFields.ids(raw, "genreIds");
        if (catalog.countExistingGenres(ids) != ids.size()) {
            throw RequestFields.invalid("genreIds", "Bilinmeyen tür kimliği var.");
        }
        return ids;
    }
}
