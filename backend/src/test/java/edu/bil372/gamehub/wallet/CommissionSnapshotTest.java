package edu.bil372.gamehub.wallet;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.math.BigDecimal;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class CommissionSnapshotTest {
    private static BigDecimal bd(String value) { return new BigDecimal(value); }

    @Test
    void contractExampleSplitsNineteenNinetyNineAtThirtyPercent() {
        CommissionSnapshot snapshot = CommissionSnapshot.of(bd("19.99"), bd("30.00"));
        assertEquals("6.00", snapshot.commission().toPlainString());
        assertEquals("13.99", snapshot.payout().toPlainString());
        assertEquals("19.99", snapshot.price().toPlainString());
        assertEquals("30.00", snapshot.rate().toPlainString());
    }

    @ParameterizedTest
    @CsvSource({
            "0.05, 10.00, 0.01, 0.04",   // 0.005 rounds HALF_UP to 0.01
            "0.04, 10.00, 0.00, 0.04",   // 0.004 rounds down
            "0.15, 10.00, 0.02, 0.13",   // 0.015 rounds up (HALF_UP, not HALF_EVEN)
            "0.25, 10.00, 0.03, 0.22",   // 0.025 rounds up
            "10.00, 0.00, 0.00, 10.00",
            "10.00, 100.00, 10.00, 0.00",
            "0.00, 30.00, 0.00, 0.00",
            "9999999999.99, 33.33, 3333000000.00, 6666999999.99"
    })
    void roundsHalfUpAndSharesAlwaysAddUpToThePrice(String price, String rate,
                                                    String commission, String payout) {
        CommissionSnapshot snapshot = CommissionSnapshot.of(bd(price), bd(rate));
        assertEquals(commission, snapshot.commission().toPlainString());
        assertEquals(payout, snapshot.payout().toPlainString());
        assertEquals(0, snapshot.price().compareTo(snapshot.commission().add(snapshot.payout())));
    }

    @Test
    void acceptsIntegerLookingInputsAndNormalisesToTwoDecimals() {
        CommissionSnapshot snapshot = CommissionSnapshot.of(bd("10"), bd("25"));
        assertEquals("2.50", snapshot.commission().toPlainString());
        assertEquals("7.50", snapshot.payout().toPlainString());
    }

    @Test
    void rejectsInvalidPriceAndRate() {
        assertThrows(IllegalArgumentException.class, () -> CommissionSnapshot.of(bd("-0.01"), bd("30")));
        assertThrows(IllegalArgumentException.class, () -> CommissionSnapshot.of(bd("1.005"), bd("30")));
        assertThrows(IllegalArgumentException.class, () -> CommissionSnapshot.of(bd("1.00"), bd("-1")));
        assertThrows(IllegalArgumentException.class, () -> CommissionSnapshot.of(bd("1.00"), bd("100.01")));
        assertThrows(IllegalArgumentException.class, () -> CommissionSnapshot.of(bd("1.00"), bd("30.001")));
        assertThrows(IllegalArgumentException.class, () -> CommissionSnapshot.of(null, bd("30")));
        assertThrows(IllegalArgumentException.class, () -> CommissionSnapshot.of(bd("1.00"), null));
    }
}
