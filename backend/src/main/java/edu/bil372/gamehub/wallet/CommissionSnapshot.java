package edu.bil372.gamehub.wallet;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Commission split of one sale (OPEN-02 / D-16): {@code commission = round(price × rate / 100, 2,
 * HALF_UP)} and {@code payout = price − commission}, so the two shares always add up to the price.
 */
public record CommissionSnapshot(BigDecimal price, BigDecimal rate,
                                 BigDecimal commission, BigDecimal payout) {
    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);

    public static CommissionSnapshot of(BigDecimal price, BigDecimal rate) {
        if (price == null || price.signum() < 0 || price.stripTrailingZeros().scale() > 2) {
            throw new IllegalArgumentException("price must be non-negative with at most 2 decimals");
        }
        if (rate == null || rate.signum() < 0 || rate.compareTo(HUNDRED) > 0
                || rate.stripTrailingZeros().scale() > 2) {
            throw new IllegalArgumentException("rate must be 0–100 with at most 2 decimals");
        }
        BigDecimal exactPrice = price.setScale(2, RoundingMode.UNNECESSARY);
        BigDecimal exactRate = rate.setScale(2, RoundingMode.UNNECESSARY);
        BigDecimal commission = exactPrice.multiply(exactRate).divide(HUNDRED, 2, RoundingMode.HALF_UP);
        return new CommissionSnapshot(exactPrice, exactRate, commission, exactPrice.subtract(commission));
    }
}
