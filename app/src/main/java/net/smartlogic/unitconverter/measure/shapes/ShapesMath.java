package net.smartlogic.unitconverter.measure.shapes;

import static net.smartlogic.unitconverter.measure.common.ExactMath.MC;
import static net.smartlogic.unitconverter.measure.common.ExactMath.PI;
import static net.smartlogic.unitconverter.measure.common.ExactMath.TWO;

import net.smartlogic.unitconverter.measure.common.ExactMath;

import java.math.BigDecimal;

public final class ShapesMath {
    public enum CircleInput { RADIUS, DIAMETER, CIRCUMFERENCE }

    public record Circle(BigDecimal radius, BigDecimal diameter, BigDecimal circumference, BigDecimal area) { }

    /** Angles are opposite sides a, b and c, in degrees. */
    public record Triangle(BigDecimal area, BigDecimal perimeter, BigDecimal angleA, BigDecimal angleB,
                           BigDecimal angleC) { }

    public static final class InequalityException extends IllegalArgumentException { }

    private ShapesMath() {
    }

    public static Circle circle(CircleInput input, BigDecimal value) {
        requirePositive(value);
        BigDecimal radius = switch (input) {
            case RADIUS -> value;
            case DIAMETER -> value.divide(TWO, MC);
            case CIRCUMFERENCE -> value.divide(TWO.multiply(PI), MC);
        };
        return new Circle(radius, radius.multiply(TWO), TWO.multiply(PI).multiply(radius, MC),
                PI.multiply(radius.multiply(radius), MC));
    }

    public static Triangle triangle(BigDecimal a, BigDecimal b, BigDecimal c) {
        requirePositive(a, b, c);
        if (a.add(b).compareTo(c) <= 0 || a.add(c).compareTo(b) <= 0 || b.add(c).compareTo(a) <= 0) {
            throw new InequalityException();
        }
        // Heron's formula written as sqrt(16 area^2) / 4 so the product stays exact.
        BigDecimal product = a.add(b).add(c).multiply(b.add(c).subtract(a))
                .multiply(a.add(c).subtract(b)).multiply(a.add(b).subtract(c));
        BigDecimal area = ExactMath.sqrt(product).divide(BigDecimal.valueOf(4), MC);
        BigDecimal angleA = angle(b, c, a);
        BigDecimal angleB = angle(a, c, b);
        return new Triangle(area, a.add(b).add(c), angleA, angleB,
                BigDecimal.valueOf(180).subtract(angleA).subtract(angleB));
    }

    public static BigDecimal baseHeightArea(BigDecimal base, BigDecimal height) {
        requirePositive(base, height);
        return base.multiply(height).divide(TWO, MC);
    }

    private static BigDecimal angle(BigDecimal side1, BigDecimal side2, BigDecimal opposite) {
        BigDecimal cos = side1.multiply(side1).add(side2.multiply(side2)).subtract(opposite.multiply(opposite))
                .divide(TWO.multiply(side1).multiply(side2), MC);
        return ExactMath.acosDegrees(cos);
    }

    private static void requirePositive(BigDecimal... values) {
        for (BigDecimal value : values) {
            if (value.signum() <= 0) throw new IllegalArgumentException("positive");
        }
    }
}
