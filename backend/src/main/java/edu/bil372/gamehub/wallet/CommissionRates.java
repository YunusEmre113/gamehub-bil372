package edu.bil372.gamehub.wallet;

import java.math.BigDecimal;
import org.springframework.stereotype.Service;

/** Current commission rates from platform_settings (VARCHAR → BigDecimal, validated 0–100). */
@Service
public class CommissionRates {
    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);

    private final WalletRepository wallets;

    public CommissionRates(WalletRepository wallets) { this.wallets = wallets; }

    public BigDecimal gameRate() { return read("GAME_COMMISSION_RATE"); }

    public BigDecimal marketRate() { return read("MARKET_COMMISSION_RATE"); }

    private BigDecimal read(String key) {
        String raw = wallets.setting(key).orElseThrow(
                () -> new IllegalStateException("Missing platform setting " + key));
        BigDecimal rate;
        try {
            rate = new BigDecimal(raw.trim());
        } catch (NumberFormatException exception) {
            throw new IllegalStateException("Platform setting " + key + " is not a number");
        }
        if (rate.signum() < 0 || rate.compareTo(HUNDRED) > 0 || rate.stripTrailingZeros().scale() > 2) {
            throw new IllegalStateException("Platform setting " + key + " must be 0–100, 2 decimals");
        }
        return rate.setScale(2);
    }
}
