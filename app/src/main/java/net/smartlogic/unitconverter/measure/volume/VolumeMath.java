package net.smartlogic.unitconverter.measure.volume;

import static net.smartlogic.unitconverter.measure.common.ExactMath.MC;
import static net.smartlogic.unitconverter.measure.common.ExactMath.PI;
import static net.smartlogic.unitconverter.measure.common.ExactMath.TWO;

import java.math.BigDecimal;

public final class VolumeMath {
    public enum Shape { BOX, CYLINDER, SPHERE, CONE }

    private static final BigDecimal LITRES_PER_M3 = BigDecimal.valueOf(1000);
    private static final BigDecimal M3_PER_FT3 = new BigDecimal("0.3048").pow(3);

    private VolumeMath() {
    }

    /** Dimensions: box l, w, h; cylinder and cone r, h; sphere r. All positive and in one unit. */
    public static BigDecimal volume(Shape shape, BigDecimal... d) {
        for (BigDecimal value : d) {
            if (value.signum() <= 0) throw new IllegalArgumentException("positive");
        }
        return switch (shape) {
            case BOX -> d[0].multiply(d[1]).multiply(d[2]);
            case CYLINDER -> PI.multiply(d[0].pow(2)).multiply(d[1]).round(MC);
            case SPHERE -> PI.multiply(d[0].pow(3)).multiply(BigDecimal.valueOf(4))
                    .divide(BigDecimal.valueOf(3), MC);
            case CONE -> PI.multiply(d[0].pow(2)).multiply(d[1]).divide(BigDecimal.valueOf(3), MC);
        };
    }

    public static BigDecimal floorArea(BigDecimal length, BigDecimal width) {
        return length.multiply(width);
    }

    public static BigDecimal wallArea(BigDecimal length, BigDecimal width, BigDecimal height) {
        return length.add(width).multiply(TWO).multiply(height);
    }

    public static BigDecimal litres(BigDecimal cubicMetres) {
        return cubicMetres.multiply(LITRES_PER_M3);
    }

    public static BigDecimal cubicFeet(BigDecimal cubicMetres) {
        return cubicMetres.divide(M3_PER_FT3, MC);
    }
}
