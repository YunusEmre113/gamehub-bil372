package edu.bil372.gamehub.publisher;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import edu.bil372.gamehub.catalog.CatalogService;
import edu.bil372.gamehub.common.PageParams;
import edu.bil372.gamehub.identity.ApiException;
import java.math.BigDecimal;
import java.sql.PreparedStatement;
import java.sql.Statement;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.transaction.annotation.Transactional;

/** TASK-012 publisher functions on the isolated MySQL schema; every test is rolled back. */
@SpringBootTest
@Transactional
@EnabledIfEnvironmentVariable(named = "GAMEHUB_DB_URL",
        matches = "jdbc:mysql://[^/]+/gamehub_task001_test([?].*)?")
class PublisherMySqlIntegrationTest {
    @Autowired JdbcTemplate jdbc;
    @Autowired PublisherService service;
    @Autowired CatalogService catalog;

    private String tag;
    private long owner;
    private long publisher;
    private long otherPublisher;
    private long rpg;
    private long puzzle;

    private long insertKey(String sql, Object... args) {
        GeneratedKeyHolder keys = new GeneratedKeyHolder();
        jdbc.update(connection -> {
            PreparedStatement statement = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS);
            for (int i = 0; i < args.length; i++) statement.setObject(i + 1, args[i]);
            return statement;
        }, keys);
        return keys.getKey().longValue();
    }

    private long user(String suffix) {
        return insertKey("INSERT INTO users (username, email, password_hash) VALUES (?, ?, 'x')",
                tag + suffix, tag + suffix + "@example.test");
    }

    @BeforeEach
    void fixture() {
        assertEquals("gamehub_task001_test", jdbc.queryForObject("SELECT DATABASE()", String.class));
        tag = "u12" + UUID.randomUUID().toString().replace("-", "").substring(0, 12);
        owner = user("o");
        long other = user("x");
        publisher = insertKey("INSERT INTO publishers (owner_user_id, name) VALUES (?, ?)", owner, tag + " Pub");
        otherPublisher = insertKey("INSERT INTO publishers (owner_user_id, name) VALUES (?, ?)", other, tag + " Other");
        rpg = insertKey("INSERT INTO genres (name) VALUES (?)", tag + "-rpg");
        puzzle = insertKey("INSERT INTO genres (name) VALUES (?)", tag + "-puzzle");
    }

    private Map<String, Object> body(Object... pairs) {
        Map<String, Object> map = new HashMap<>();
        for (int i = 0; i < pairs.length; i += 2) map.put((String) pairs[i], pairs[i + 1]);
        return map;
    }

    private void assertApi(String code, Runnable action) {
        assertEquals(code, assertThrows(ApiException.class, action::run).code());
    }

    @Test
    void mineListsOnlyOwnPublishers() {
        var mine = service.mine(owner).items();
        assertEquals(1, mine.size());
        assertEquals(String.valueOf(publisher), mine.get(0).publisherId());
        assertEquals("ACTIVE", mine.get(0).status());
    }

    @Test
    void createdGameIsActiveWithGenresAndPublic() {
        var created = service.create(publisher, body("title", "  " + tag + " Quest ", "description", "d",
                "price", "19.99", "coverUrl", "https://example.test/c.png",
                "genreIds", List.of(String.valueOf(puzzle), String.valueOf(rpg), String.valueOf(rpg))));
        assertEquals(tag + " Quest", created.title());
        assertEquals("ACTIVE", created.status());
        assertEquals("19.99", created.price());
        assertEquals(tag + " Pub", created.publisherName());
        assertEquals(List.of(String.valueOf(rpg), String.valueOf(puzzle)),
                created.genres().stream().map(CatalogService.Genre::genreId).toList());
        assertEquals(1, catalog.activeGames(tag, null, new PageParams(0, 20)).totalItems());
    }

    @Test
    void updateChangesFieldsAndInactiveGameLeavesPublicCatalogOnly() {
        long gameId = Long.parseLong(service.create(publisher, body("title", tag + " Old", "description", "d",
                "price", "5.00", "genreIds", List.of(String.valueOf(rpg)))).gameId());

        var updated = service.update(publisher, gameId, body("title", tag + " New", "price", "7.50",
                "description", null, "status", "INACTIVE", "genreIds", List.of(String.valueOf(puzzle))));
        assertEquals(tag + " New", updated.title());
        assertEquals("7.50", updated.price());
        assertNull(updated.description());
        assertEquals("INACTIVE", updated.status());
        assertEquals(List.of(tag + "-puzzle"), updated.genres().stream().map(CatalogService.Genre::name).toList());

        assertEquals(0, catalog.activeGames(tag, null, new PageParams(0, 20)).totalItems());
        assertApi("NOT_FOUND", () -> catalog.activeGame(String.valueOf(gameId)));
        var own = service.games(publisher, new PageParams(0, 20));
        assertEquals(1, own.totalItems());
        assertEquals("INACTIVE", own.items().get(0).status());

        service.update(publisher, gameId, body("status", "ACTIVE"));
        assertEquals(1, catalog.activeGames(tag, null, new PageParams(0, 20)).totalItems());
    }

    @Test
    void foreignGameAndUnknownGenreAreRejectedWithoutChanges() {
        long foreign = insertKey("INSERT INTO games (publisher_id, title, price) VALUES (?, ?, 3.00)", otherPublisher, tag + " F");
        assertApi("NOT_FOUND", () -> service.update(publisher, foreign, body("price", "0.00")));
        assertEquals(0, new BigDecimal("3.00").compareTo(
                jdbc.queryForObject("SELECT price FROM games WHERE game_id = ?", BigDecimal.class, foreign)));

        assertApi("VALIDATION_ERROR", () -> service.create(publisher, body("title", tag + " Bad", "price", "1.00",
                "genreIds", List.of(String.valueOf(rpg), "999999999999"))));
        assertEquals(0, jdbc.queryForObject("SELECT COUNT(*) FROM games WHERE title = ?", Integer.class, tag + " Bad"));
    }

    @Test
    void statsCountLicencesAndPriceChangeKeepsPurchaseSnapshot() {
        long gameId = Long.parseLong(service.create(publisher, body("title", tag + " S", "price", "10.00",
                "genreIds", List.of())).gameId());
        for (String suffix : List.of("b1", "b2")) {
            long buyer = user(suffix);
            jdbc.update("INSERT INTO game_purchases (user_id, game_id, price_paid, commission_rate, commission_amount, "
                    + "publisher_payout) VALUES (?, ?, 10.00, 30.00, 3.00, 7.00)", buyer, gameId);
        }
        var stats = service.stats(publisher);
        assertEquals(2, stats.salesCount());
        assertEquals("20.00", stats.grossRevenue());
        assertEquals("14.00", stats.netRevenue());

        service.update(publisher, gameId, body("price", "99.00"));
        assertEquals("20.00", service.stats(publisher).grossRevenue());
        assertEquals("0.00", service.stats(otherPublisher).grossRevenue());
    }
}
