package edu.bil372.gamehub.common;

import edu.bil372.gamehub.identity.ApiException;
import java.util.Map;
import org.springframework.http.HttpStatus;

/** `page` (0-based, default 0) and `size` (default 20, max 100) query parameters. */
public record PageParams(int page, int size) {
    public static final int DEFAULT_SIZE = 20;
    public static final int MAX_SIZE = 100;

    public static PageParams parse(String page, String size) {
        int parsedPage = parse("page", page, 0);
        int parsedSize = parse("size", size, DEFAULT_SIZE);
        if (parsedPage < 0) throw invalid("page", "page 0 veya büyük olmalı.");
        if (parsedSize < 1 || parsedSize > MAX_SIZE) {
            throw invalid("size", "size 1–" + MAX_SIZE + " arasında olmalı.");
        }
        return new PageParams(parsedPage, parsedSize);
    }

    public long offset() {
        return (long) page * size;
    }

    private static int parse(String name, String value, int fallback) {
        if (value == null || value.isEmpty()) return fallback;
        try {
            return Integer.parseInt(value);
        } catch (NumberFormatException exception) {
            throw invalid(name, name + " tam sayı olmalı.");
        }
    }

    private static ApiException invalid(String field, String message) {
        return new ApiException(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR",
                "Geçersiz sayfalama parametresi.", Map.of(field, message));
    }
}
