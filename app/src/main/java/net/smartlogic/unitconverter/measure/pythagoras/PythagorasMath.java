package net.smartlogic.unitconverter.measure.pythagoras;

import static net.smartlogic.unitconverter.measure.common.ExactMath.MC;

import net.smartlogic.unitconverter.measure.common.ExactMath;

import java.math.BigDecimal;

public final class PythagorasMath {
    public enum Find { C, A, B }

    /** alpha is opposite a, beta is opposite b, both in degrees. */
    public record Triangle(BigDecimal a, BigDecimal b, BigDecimal c, BigDecimal alpha, BigDecimal beta) {
        public BigDecimal area() { return a.multiply(b, MC).divide(ExactMath.TWO, MC); }
        public BigDecimal perimeter() { return a.add(b).add(c); }
    }

    public static final class HypotenuseException extends IllegalArgumentException { }

    private PythagorasMath() {
    }

    /**
     * Solves the missing side. For {@code Find.C} the arguments are a and b; otherwise they are the
     * known leg and the hypotenuse c. All values must be positive and in one unit.
     */
    public static Triangle solve(Find find, BigDecimal first, BigDecimal second) {
        if (first.signum() <= 0 || second.signum() <= 0) throw new IllegalArgumentException("positive");
        BigDecimal a;
        BigDecimal b;
        BigDecimal c;
        if (find == Find.C) {
            a = first;
            b = second;
            c = ExactMath.sqrt(a.multiply(a).add(b.multiply(b)));
        } else {
            if (second.compareTo(first) <= 0) throw new HypotenuseException();
            c = second;
            BigDecimal other = ExactMath.sqrt(c.multiply(c).subtract(first.multiply(first)));
            a = find == Find.A ? other : first;
            b = find == Find.A ? first : other;
        }
        BigDecimal alpha = ExactMath.atanDegrees(a.divide(b, MC));
        return new Triangle(a, b, c, alpha, BigDecimal.valueOf(90).subtract(alpha));
    }
}
