package edu.bil372.gamehub.common;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.time.ZoneOffset;

/** JSON formatting rules from docs/interfaces.md §2: money as 2-decimal strings, UTC instants. */
public final class ApiFormats {
    private ApiFormats() {}

    public static String money(BigDecimal value) {
        return value.setScale(2, RoundingMode.UNNECESSARY).toPlainString();
    }

    /** DATETIME(6) columns are UTC (connection time zone is +00:00); at most 6 fraction digits. */
    public static String instant(LocalDateTime value) {
        return value.toInstant(ZoneOffset.UTC).toString();
    }

    public static String id(long value) {
        return Long.toString(value);
    }
}
