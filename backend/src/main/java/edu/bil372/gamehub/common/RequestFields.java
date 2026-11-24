package edu.bil372.gamehub.common;

import edu.bil372.gamehub.identity.ApiException;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import org.springframework.http.HttpStatus;

/**
 * Strict JSON body field parsing for docs/interfaces.md §2: ids are decimal strings, money and rates are
 * two-decimal strings. JSON numbers are rejected instead of coerced. Every failure is a 400 VALIDATION_ERROR
 * whose details name the field.
 */
public final class RequestFields {
    private static final Pattern MONEY = Pattern.compile("\\d{1,10}\\.\\d{2}");
    private static final Pattern RATE = Pattern.compile("\\d{1,3}\\.\\d{2}");
    private static final Pattern ID = Pattern.compile("[1-9]\\d{0,18}");
    private static final BigDecimal HUNDRED = new BigDecimal("100.00");

    private RequestFields() {}

    public static ApiException invalid(String field, String message) {
        return new ApiException(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR", "Geçersiz istek.", Map.of(field, message));
    }

    /** Two-decimal money string within [min, 9999999999.99]. */
    public static BigDecimal money(Object raw, String field, BigDecimal min) {
        if (!(raw instanceof String text) || !MONEY.matcher(text).matches()) {
            throw invalid(field, field + " iki ondalıklı metin olmalı (ör. \"19.99\").");
        }
        BigDecimal value = new BigDecimal(text);
        if (value.compareTo(min) < 0) throw invalid(field, field + " en az " + min.toPlainString() + " olmalı.");
        return value;
    }

    /** Percentage rate string 0.00–100.00. */
    public static BigDecimal rate(Object raw, String field) {
        if (!(raw instanceof String text) || !RATE.matcher(text).matches()) {
            throw invalid(field, field + " iki ondalıklı metin olmalı (ör. \"30.00\").");
        }
        BigDecimal value = new BigDecimal(text);
        if (value.compareTo(HUNDRED) > 0) throw invalid(field, field + " 0.00–100.00 arasında olmalı.");
        return value;
    }

    public static long id(Object raw, String field) {
        if (raw instanceof String text && ID.matcher(text).matches()) {
            try {
                return Long.parseLong(text);
            } catch (NumberFormatException ignored) {
                // out of BIGINT range: falls through to the validation error
            }
        }
        throw invalid(field, field + " ondalık kimlik metni olmalı.");
    }

    /** Required trimmed text, 1..maxLength code points. */
    public static String text(Object raw, String field, int maxLength) {
        String value = optionalText(raw, field, maxLength);
        if (value == null) throw invalid(field, field + " boş olamaz.");
        return value;
    }

    /** Optional text: null or blank becomes null; otherwise trimmed and at most maxLength code points. */
    public static String optionalText(Object raw, String field, int maxLength) {
        if (raw == null) return null;
        if (!(raw instanceof String text)) throw invalid(field, field + " metin olmalı.");
        String trimmed = text.strip();
        if (trimmed.isEmpty()) return null;
        if (trimmed.codePointCount(0, trimmed.length()) > maxLength) {
            throw invalid(field, field + " en fazla " + maxLength + " karakter olabilir.");
        }
        return trimmed;
    }

    public static boolean bool(Object raw, String field) {
        if (raw instanceof Boolean value) return value;
        throw invalid(field, field + " true/false olmalı.");
    }

    /** Array of decimal-string ids, duplicates removed, order kept. */
    public static List<Long> ids(Object raw, String field) {
        if (!(raw instanceof List<?> list)) throw invalid(field, field + " kimlik metinleri dizisi olmalı.");
        Set<Long> ids = new LinkedHashSet<>();
        for (Object item : list) ids.add(id(item, field));
        return new ArrayList<>(ids);
    }

    /** Rejects keys outside {@code allowed} so typos are not silently ignored. */
    public static void onlyKeys(Map<String, Object> body, Set<String> allowed) {
        for (String key : body.keySet()) {
            if (!allowed.contains(key)) throw invalid(key, key + " alanı desteklenmiyor.");
        }
    }
}
