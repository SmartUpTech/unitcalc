package net.smartlogic.unitconverter.measure.common;

import net.smartlogic.unitconverter.utils.DecimalMath;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;

/** BigDecimal constants, length units and inverse trigonometry for the software measure tools. */
public final class ExactMath {
    public static final MathContext MC = DecimalMath.CONTEXT;
    public static final BigDecimal PI = new BigDecimal("3.141592653589793238462643383279503");
    public static final BigDecimal TWO = BigDecimal.valueOf(2);

    /** Length symbols with their exact size in metres. */
    public static final String[] LENGTHS = {"m", "cm", "mm", "in", "ft", "yd"};
    private static final BigDecimal[] METRES = {
            BigDecimal.ONE, new BigDecimal("0.01"), new BigDecimal("0.001"),
            new BigDecimal("0.0254"), new BigDecimal("0.3048"), new BigDecimal("0.9144")};

    private ExactMath() {
    }

    public static BigDecimal metres(String unit) {
        for (int i = 0; i < LENGTHS.length; i++) if (LENGTHS[i].equals(unit)) return METRES[i];
        return BigDecimal.ONE;
    }

    public static BigDecimal convert(BigDecimal value, String from, String to) {
        if (from.equals(to)) return value;
        return value.multiply(metres(from)).divide(metres(to), MC);
    }

    public static BigDecimal sqrt(BigDecimal value) {
        return DecimalMath.sqrt(value);
    }

    /** Rounds for display and drops trailing zeros. */
    public static BigDecimal round(BigDecimal value, int places) {
        BigDecimal rounded = value.setScale(places, RoundingMode.HALF_UP).stripTrailingZeros();
        return rounded.scale() < 0 ? rounded.setScale(0) : rounded;
    }

    /** Degrees of atan(x) for x >= 0: the argument is halved four times, then a Taylor series. */
    public static BigDecimal atanDegrees(BigDecimal x) {
        BigDecimal t = x;
        for (int i = 0; i < 4; i++) {
            t = t.divide(BigDecimal.ONE.add(sqrt(BigDecimal.ONE.add(t.multiply(t, MC)))), MC);
        }
        BigDecimal square = t.multiply(t, MC);
        BigDecimal power = t;
        BigDecimal sum = t;
        for (int n = 3; n < 80; n += 2) {
            power = power.multiply(square, MC).negate();
            sum = sum.add(power.divide(BigDecimal.valueOf(n), MC), MC);
        }
        return sum.multiply(BigDecimal.valueOf(16 * 180), MC).divide(PI, MC);
    }

    /** Degrees of acos(c) for -1 < c < 1. */
    public static BigDecimal acosDegrees(BigDecimal c) {
        BigDecimal ratio = BigDecimal.ONE.subtract(c).divide(BigDecimal.ONE.add(c), MC);
        return atanDegrees(sqrt(ratio)).multiply(TWO, MC);
    }
}
