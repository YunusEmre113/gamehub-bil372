package edu.bil372.gamehub.library;

import edu.bil372.gamehub.common.ApiFormats;
import edu.bil372.gamehub.common.PageParams;
import edu.bil372.gamehub.common.PageResponse;
import edu.bil372.gamehub.identity.ApiException;
import java.time.Duration;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Library and simulated play sessions (TASK-009). At most one open session per user (D-15): start and
 * stop lock the user's row first, then re-check. 8-hour recovery (docs/interfaces.md §1): an open session
 * older than 8 hours is closed at started_at + 8h when the user starts a new session or stops it.
 */
@Service
public class LibraryService {
    /** {@code openSessionId} is null unless this licence has an unclosed session (lets the UI offer Stop). */
    public record LibraryGame(String gameId, String title, String purchaseId, String purchasedAt,
                              long totalPlaySeconds, String openSessionId) {}

    public record PlaySession(String sessionId, String gameId, String startedAt, String endedAt,
                              Long durationSeconds) {}

    private final LibraryRepository library;

    public LibraryService(LibraryRepository library) { this.library = library; }

    public PageResponse<LibraryGame> library(long userId, PageParams page) {
        List<LibraryGame> items = library.library(userId, page.size(), page.offset()).stream()
                .map(row -> new LibraryGame(ApiFormats.id(row.gameId()), row.title(), ApiFormats.id(row.purchaseId()),
                        ApiFormats.instant(row.purchasedAt()), row.totalPlaySeconds(),
                        row.openSessionId() == null ? null : ApiFormats.id(row.openSessionId())))
                .toList();
        return new PageResponse<>(items, page.page(), page.size(), library.countLibrary(userId));
    }

    @Transactional
    public PlaySession start(long userId, long gameId) {
        lockUser(userId);
        long purchaseId = library.purchaseId(userId, gameId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "NOT_FOUND", "Bu oyun kütüphanenizde yok."));
        library.recoverStaleSessions(userId);
        if (library.countOpenSessions(userId) > 0) {
            throw new ApiException(HttpStatus.CONFLICT, "SESSION_ALREADY_OPEN",
                    "Zaten açık bir oyun oturumunuz var; önce onu durdurun.");
        }
        long sessionId = library.insertSession(purchaseId);
        return toDto(library.findSession(sessionId).orElseThrow());
    }

    @Transactional
    public PlaySession stop(long userId, long sessionId) {
        lockUser(userId);
        LibraryRepository.SessionRow session = library.lockSession(sessionId)
                .filter(row -> row.userId() == userId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "NOT_FOUND", "Oturum bulunamadı."));
        if (session.endedAt() != null || library.stop(sessionId) != 1) {
            throw new ApiException(HttpStatus.CONFLICT, "CONFLICT", "Oturum zaten kapalı.");
        }
        return toDto(library.findSession(sessionId).orElseThrow());
    }

    private void lockUser(long userId) {
        if (!library.lockUser(userId)) throw new IllegalStateException("User " + userId + " does not exist");
    }

    private static PlaySession toDto(LibraryRepository.SessionRow row) {
        Long duration = row.endedAt() == null ? null : Duration.between(row.startedAt(), row.endedAt()).toSeconds();
        return new PlaySession(ApiFormats.id(row.sessionId()), ApiFormats.id(row.gameId()),
                ApiFormats.instant(row.startedAt()), row.endedAt() == null ? null : ApiFormats.instant(row.endedAt()),
                duration);
    }
}
