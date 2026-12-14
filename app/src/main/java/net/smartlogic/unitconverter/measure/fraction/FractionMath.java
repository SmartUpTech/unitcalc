package net.smartlogic.unitconverter.measure.fraction;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.math.MathContext;
import java.math.RoundingMode;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Rational arithmetic for decimal inches and inch fractions. */
public final class FractionMath {
    private static final Pattern FRACTION = Pattern.compile("(-)?(?:(\\d+) +)?(\\d+) */ *(\\d+)");
    private static final Pattern WHOLE = Pattern.compile("(-)?(\\d+)");

    public record Rational(BigInteger numerator, BigInteger denominator) {
        public static Rational of(BigInteger numerator, BigInteger denominator) {
            if (denominator.signum() == 0) throw new ArithmeticException("zero denominator");
            BigInteger gcd = numerator.gcd(denominator);
            if (denominator.signum() < 0) gcd = gcd.negate();
            return new Rational(numerator.divide(gcd), denominator.divide(gcd));
        }

        public BigDecimal toDecimal() {
            return new BigDecimal(numerator).divide(new BigDecimal(denominator), MathContext.DECIMAL128);
        }

        /** Mixed number such as {@code 3 5/16}. */
        @Override public String toString() {
            BigInteger[] parts = numerator.abs().divideAndRemainder(denominator);
            String sign = numerator.signum() < 0 ? "-" : "";
            if (parts[1].signum() == 0) return sign + parts[0];
            String fraction = parts[1] + "/" + denominator;
            return sign + (parts[0].signum() == 0 ? fraction : parts[0] + " " + fraction);
        }
    }

    private FractionMath() {
    }

    /** Nearest multiple of 1/precision, halves away from zero. */
    public static Rational round(BigDecimal inches, int precision) {
        BigInteger count = inches.multiply(BigDecimal.valueOf(precision))
                .setScale(0, RoundingMode.HALF_UP).toBigIntegerExact();
        return Rational.of(count, BigInteger.valueOf(precision));
    }

    /** Fraction minus input: positive when rounding went up. Exact for power-of-two denominators. */
    public static BigDecimal error(Rational rounded, BigDecimal inches) {
        return rounded.toDecimal().subtract(inches);
    }

    /** Parses "3 5/16", "5/16" or "3". */
    public static Rational parse(String text) {
        String value = text.trim();
        Matcher whole = WHOLE.matcher(value);
        if (whole.matches()) {
            BigInteger number = new BigInteger(whole.group(2));
            return Rational.of(whole.group(1) == null ? number : number.negate(), BigInteger.ONE);
        }
        Matcher match = FRACTION.matcher(value);
        if (!match.matches()) throw new IllegalArgumentException("fraction");
        BigInteger denominator = new BigInteger(match.group(4));
        if (denominator.signum() == 0) throw new ArithmeticException("zero denominator");
        BigInteger integer = match.group(2) == null ? BigInteger.ZERO : new BigInteger(match.group(2));
        BigInteger numerator = integer.multiply(denominator).add(new BigInteger(match.group(3)));
        return Rational.of(match.group(1) == null ? numerator : numerator.negate(), denominator);
    }
}
