package edu.bil372.gamehub.library;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import edu.bil372.gamehub.common.PageParams;
import edu.bil372.gamehub.identity.ApiException;
import java.sql.PreparedStatement;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;

/**
 * TASK-009 on the isolated MySQL schema. Sessions must commit (the race test uses two connections), so each
 * test builds its own committed fixture and deletes it in a finally block. Stale sessions are created by
 * inserting rows with an old started_at; the service itself always uses the database clock.
 */
@SpringBootTest
@EnabledIfEnvironmentVariable(named = "GAMEHUB_DB_URL",
        matches = "jdbc:mysql://[^/]+/gamehub_task001_test([?].*)?")
class LibraryMySqlIntegrationTest {
    private static final long EIGHT_HOURS = 8 * 60 * 60;

    @Autowired JdbcTemplate jdbc;
    @Autowired LibraryService service;

    @BeforeEach
    void assertIsolatedDatabase() {
        assertEquals("gamehub_task001_test", jdbc.queryForObject("SELECT DATABASE()", String.class));
    }

    /** gameA/B owned by player (A bought first), gameC owned by nobody, gameO owned by other. */
    private record Fixture(long player, long other, long publisher, long gameA, long gameB, long gameC, long gameO,
                           long purchaseA, long purchaseB, long purchaseO) {}

    private static String unique(String prefix) {
        return prefix + "_" + UUID.randomUUID().toString().replace("-", "").substring(0, 16);
    }

    private long insertKey(String sql, Object... args) {
        GeneratedKeyHolder keys = new GeneratedKeyHolder();
        jdbc.update(connection -> {
            PreparedStatement statement = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS);
            for (int i = 0; i < args.length; i++) statement.setObject(i + 1, args[i]);
            return statement;
        }, keys);
        return keys.getKey().longValue();
    }

    private long newUser() {
        String name = unique("l9");
        return insertKey("INSERT INTO users (username, email, password_hash) VALUES (?, ?, 'x')", name, name + "@example.test");
    }

    private long game(long publisher, String title) {
        return insertKey("INSERT INTO games (publisher_id, title, price) VALUES (?, ?, 0.00)", publisher, title);
    }

    private long purchase(long user, long game, String purchasedAt) {
        return insertKey("INSERT INTO game_purchases (user_id, game_id, price_paid, commission_rate, commission_amount, "
                + "publisher_payout, purchased_at) VALUES (?, ?, 0.00, 0.00, 0.00, 0.00, ?)", user, game, purchasedAt);
    }

    private Fixture fixture() {
        long player = newUser();
        long other = newUser();
        long publisher = insertKey("INSERT INTO publishers (owner_user_id, name) VALUES (?, ?)", other, unique("pub"));
        long a = game(publisher, unique("A"));
        long b = game(publisher, unique("B"));
        long c = game(publisher, unique("C"));
        long o = game(publisher, unique("O"));
        long pa = purchase(player, a, "2026-01-01 10:00:00");
        long pb = purchase(player, b, "2026-02-01 10:00:00");
        long po = purchase(other, o, "2026-03-01 10:00:00");
        return new Fixture(player, other, publisher, a, b, c, o, pa, pb, po);
    }

    private void cleanup(Fixture f) {
        jdbc.update("DELETE FROM game_sessions WHERE purchase_id IN (?, ?, ?)", f.purchaseA(), f.purchaseB(), f.purchaseO());
        jdbc.update("DELETE FROM game_purchases WHERE purchase_id IN (?, ?, ?)", f.purchaseA(), f.purchaseB(), f.purchaseO());
        jdbc.update("DELETE FROM games WHERE publisher_id = ?", f.publisher());
        jdbc.update("DELETE FROM publishers WHERE publisher_id = ?", f.publisher());
        jdbc.update("DELETE FROM users WHERE user_id IN (?, ?)", f.player(), f.other());
    }

    /** Inserts an open session that started {@code secondsAgo} seconds before the database clock. */
    private long openSessionStartedAgo(long purchaseId, long secondsAgo) {
        return insertKey("INSERT INTO game_sessions (purchase_id, started_at) "
                + "VALUES (?, UTC_TIMESTAMP(6) - INTERVAL ? SECOND)", purchaseId, secondsAgo);
    }

    private int openSessions(Fixture f) {
        return jdbc.queryForObject("SELECT COUNT(*) FROM game_sessions WHERE ended_at IS NULL AND purchase_id IN (?, ?)",
                Integer.class, f.purchaseA(), f.purchaseB());
    }

    private long storedDuration(long sessionId) {
        return jdbc.queryForObject("SELECT TIMESTAMPDIFF(SECOND, started_at, ended_at) FROM game_sessions WHERE session_id = ?",
                Long.class, sessionId);
    }

    private LibraryService.LibraryGame libraryEntry(Fixture f, long gameId) {
        return service.library(f.player(), new PageParams(0, 20)).items().stream()
                .filter(game -> game.gameId().equals(String.valueOf(gameId))).findFirst().orElseThrow();
    }

    private void assertApi(String code, Runnable action) {
        assertEquals(code, assertThrows(ApiException.class, action::run).code());
    }

    @Test
    void libraryListsOnlyOwnGamesNewestFirstWithPaging() {
        Fixture f = fixture();
        try {
            var page = service.library(f.player(), new PageParams(0, 1));
            assertEquals(2, page.totalItems());
            assertEquals(List.of(String.valueOf(f.gameB())), page.items().stream().map(LibraryService.LibraryGame::gameId).toList());
            assertEquals("2026-02-01T10:00:00Z", page.items().get(0).purchasedAt());
            var second = service.library(f.player(), new PageParams(1, 1));
            assertEquals(String.valueOf(f.gameA()), second.items().get(0).gameId());
            assertEquals(0, second.items().get(0).totalPlaySeconds());
        } finally {
            cleanup(f);
        }
    }

    @Test
    void startThenStopRecordsDurationAndLibraryTotal() {
        Fixture f = fixture();
        try {
            var started = service.start(f.player(), f.gameA());
            assertEquals(String.valueOf(f.gameA()), started.gameId());
            assertNull(started.endedAt());
            assertNull(started.durationSeconds());
            assertEquals(1, openSessions(f));
            assertEquals(started.sessionId(), libraryEntry(f, f.gameA()).openSessionId());
            assertNull(libraryEntry(f, f.gameB()).openSessionId());

            var stopped = service.stop(f.player(), Long.parseLong(started.sessionId()));
            assertNull(libraryEntry(f, f.gameA()).openSessionId());
            assertNotNull(stopped.endedAt());
            assertTrue(stopped.durationSeconds() >= 0 && stopped.durationSeconds() < 60, stopped.toString());
            assertEquals(0, openSessions(f));
            assertApi("CONFLICT", () -> service.stop(f.player(), Long.parseLong(started.sessionId())));

            // a finished 90-minute session adds to the total
            long old = openSessionStartedAgo(f.purchaseA(), 5400);
            service.stop(f.player(), old);
            long total = libraryEntry(f, f.gameA()).totalPlaySeconds();
            assertTrue(total >= 5400 && total < 5460, "total " + total);
        } finally {
            cleanup(f);
        }
    }

    @Test
    void onlyOneOpenSessionPerUserAcrossGames() {
        Fixture f = fixture();
        try {
            service.start(f.player(), f.gameA());
            assertApi("SESSION_ALREADY_OPEN", () -> service.start(f.player(), f.gameA()));
            assertApi("SESSION_ALREADY_OPEN", () -> service.start(f.player(), f.gameB()));
            assertEquals(1, openSessions(f));
            // another user is not affected
            service.start(f.other(), f.gameO());
        } finally {
            cleanup(f);
        }
    }

    @Test
    void ownershipIsCheckedOnStartAndStop() {
        Fixture f = fixture();
        try {
            assertApi("NOT_FOUND", () -> service.start(f.player(), f.gameC()));
            assertApi("NOT_FOUND", () -> service.start(f.player(), f.gameO()));
            var othersSession = service.start(f.other(), f.gameO());
            assertApi("NOT_FOUND", () -> service.stop(f.player(), Long.parseLong(othersSession.sessionId())));
            assertApi("NOT_FOUND", () -> service.stop(f.player(), Long.MAX_VALUE));
            assertNull(jdbc.queryForObject("SELECT ended_at FROM game_sessions WHERE session_id = ?", Object.class,
                    Long.parseLong(othersSession.sessionId())));
        } finally {
            cleanup(f);
        }
    }

    @Test
    void stoppingStaleSessionCapsDurationAtEightHours() {
        Fixture f = fixture();
        try {
            long stale = openSessionStartedAgo(f.purchaseA(), 9 * 3600);
            var stopped = service.stop(f.player(), stale);
            assertEquals(EIGHT_HOURS, stopped.durationSeconds());
            assertEquals(EIGHT_HOURS, storedDuration(stale));
        } finally {
            cleanup(f);
        }
    }

    @Test
    void startingRecoversStaleSessionButNotFreshOne() {
        Fixture f = fixture();
        try {
            long fresh = openSessionStartedAgo(f.purchaseA(), 7 * 3600);
            assertApi("SESSION_ALREADY_OPEN", () -> service.start(f.player(), f.gameB()));
            assertNull(jdbc.queryForObject("SELECT ended_at FROM game_sessions WHERE session_id = ?", Object.class, fresh));
            jdbc.update("DELETE FROM game_sessions WHERE session_id = ?", fresh);

            long stale = openSessionStartedAgo(f.purchaseA(), 10 * 3600);
            var started = service.start(f.player(), f.gameB());
            assertEquals(String.valueOf(f.gameB()), started.gameId());
            assertEquals(EIGHT_HOURS, storedDuration(stale));
            assertEquals(1, openSessions(f));
        } finally {
            cleanup(f);
        }
    }

    @Test
    void concurrentStartsOfDifferentGamesOpenExactlyOneSession() throws Exception {
        Fixture f = fixture();
        ExecutorService pool = Executors.newFixedThreadPool(2);
        try {
            CountDownLatch start = new CountDownLatch(1);
            List<Future<String>> results = new ArrayList<>();
            for (long game : List.of(f.gameA(), f.gameB())) {
                results.add(pool.submit(() -> {
                    start.await();
                    try {
                        service.start(f.player(), game);
                        return "OK";
                    } catch (ApiException exception) {
                        return exception.code();
                    }
                }));
            }
            start.countDown();
            List<String> codes = new ArrayList<>();
            for (Future<String> result : results) codes.add(result.get());
            assertEquals(1, codes.stream().filter("OK"::equals).count(), codes.toString());
            assertEquals(1, codes.stream().filter("SESSION_ALREADY_OPEN"::equals).count(), codes.toString());
            assertEquals(1, openSessions(f));
        } finally {
            pool.shutdownNow();
            cleanup(f);
        }
    }
}
