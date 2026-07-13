package io.matchbook.application;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Converts between the engine's integer tick prices (1 tick = $0.01) and the
 * decimal prices exposed at the API boundary. The matching core itself never
 * sees a floating-point number.
 */
public final class Prices {

    public static final int SCALE = 2;

    private Prices() {
    }

    public static long toTicks(BigDecimal decimal) {
        return decimal.setScale(SCALE, RoundingMode.UNNECESSARY)
                .unscaledValue()
                .longValueExact();
    }

    public static BigDecimal toDecimal(long ticks) {
        return BigDecimal.valueOf(ticks, SCALE);
    }
}
