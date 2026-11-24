package edu.bil372.gamehub.catalog;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import edu.bil372.gamehub.common.PageParams;
import edu.bil372.gamehub.identity.ApiException;
import java.sql.PreparedStatement;
import java.sql.Statement;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.transaction.annotation.Transactional;

/**
 * TASK-007 catalog SQL on the isolated MySQL schema. Read-only feature, so every test runs in a
 * transaction that Spring rolls back; fixture titles share a unique tag so other rows never interfere.
 */
@SpringBootTest
@Transactional
@EnabledIfEnvironmentVariable(named = "GAMEHUB_DB_URL",
        matches = "jdbc:mysql://[^/]+/gamehub_task001_test([?].*)?")
class CatalogMySqlIntegrationTest {
    @Autowired JdbcTemplate jdbc;
    @Autowired CatalogService service;

    private String tag;
    private long publisher;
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

    private long game(String title, String status, String price, long... genreIds) {
        long id = insertKey("INSERT INTO games (publisher_id, title, price, status, description) VALUES (?, ?, ?, ?, 'd')",
                publisher, tag + " " + title, new java.math.BigDecimal(price), status);
        for (long genre : genreIds) jdbc.update("INSERT INTO game_genres (game_id, genre_id) VALUES (?, ?)", id, genre);
        return id;
    }

    @BeforeEach
    void fixture() {
        assertEquals("gamehub_task001_test", jdbc.queryForObject("SELECT DATABASE()", String.class));
        tag = "c7" + UUID.randomUUID().toString().replace("-", "").substring(0, 12);
        long owner = insertKey("INSERT INTO users (username, email, password_hash) VALUES (?, ?, 'x')",
                tag, tag + "@example.test");
        publisher = insertKey("INSERT INTO publishers (owner_user_id, name) VALUES (?, ?)", owner, tag + " Pub");
        rpg = insertKey("INSERT INTO genres (name) VALUES (?)", tag + "-rpg");
        puzzle = insertKey("INSERT INTO genres (name) VALUES (?)", tag + "-puzzle");
    }

    private static List<String> titles(List<CatalogService.GameSummary> items) {
        return items.stream().map(CatalogService.GameSummary::title).toList();
    }

    @Test
    void listShowsOnlyActiveGamesInIdOrderWithPaging() {
        long a = game("Alpha", "ACTIVE", "10.00", rpg);
        game("Hidden", "INACTIVE", "5.00", rpg);
        long c = game("Gamma", "ACTIVE", "0.00");
        long d = game("Delta", "ACTIVE", "1.50", puzzle);

        var first = service.activeGames(tag, null, new PageParams(0, 2));
        assertEquals(3, first.totalItems());
        assertEquals(List.of(tag + " Alpha", tag + " Gamma"), titles(first.items()));
        assertEquals(String.valueOf(a), first.items().get(0).gameId());
        assertEquals("0.00", first.items().get(1).price());
        assertEquals(tag + " Pub", first.items().get(0).publisherName());

        var second = service.activeGames(tag, null, new PageParams(1, 2));
        assertEquals(List.of(tag + " Delta"), titles(second.items()));
        assertEquals(String.valueOf(d), second.items().get(0).gameId());
        assertTrue(a < c && c < d);
    }

    @Test
    void genreAndTitleFiltersCombine() {
        game("Sword Quest", "ACTIVE", "20.00", rpg, puzzle);
        game("Block Puzzle", "ACTIVE", "3.00", puzzle);
        game("Sword Inactive", "INACTIVE", "3.00", rpg);

        var rpgGames = service.activeGames(tag, String.valueOf(rpg), new PageParams(0, 20));
        assertEquals(List.of(tag + " Sword Quest"), titles(rpgGames.items()));
        assertEquals(1, rpgGames.totalItems());

        var puzzleSword = service.activeGames(tag + " sword", String.valueOf(puzzle), new PageParams(0, 20));
        assertEquals(List.of(tag + " Sword Quest"), titles(puzzleSword.items()));
        assertEquals(2, service.activeGames(tag, String.valueOf(puzzle), new PageParams(0, 20)).totalItems());
    }

    @Test
    void likeWildcardsMatchLiterally() {
        game("100% Fun", "ACTIVE", "1.00");
        game("1000 Fun", "ACTIVE", "1.00");
        var hits = service.activeGames(tag + " 100%", null, new PageParams(0, 20));
        assertEquals(List.of(tag + " 100% Fun"), titles(hits.items()));
    }

    @Test
    void detailReturnsGenresAndHidesInactiveGames() {
        long active = game("Detail", "ACTIVE", "7.25", puzzle, rpg);
        long inactive = game("Gone", "INACTIVE", "7.25");

        var detail = service.activeGame(String.valueOf(active));
        assertEquals("7.25", detail.price());
        assertEquals("d", detail.description());
        assertEquals(List.of(String.valueOf(rpg), String.valueOf(puzzle)),
                detail.genres().stream().map(CatalogService.Genre::genreId).toList());

        ApiException hidden = assertThrows(ApiException.class, () -> service.activeGame(String.valueOf(inactive)));
        assertEquals("NOT_FOUND", hidden.code());
    }

    @Test
    void genreListContainsFixtureGenres() {
        var names = service.genres().items().stream().map(CatalogService.Genre::name).toList();
        assertTrue(names.containsAll(List.of(tag + "-rpg", tag + "-puzzle")));
    }
}
