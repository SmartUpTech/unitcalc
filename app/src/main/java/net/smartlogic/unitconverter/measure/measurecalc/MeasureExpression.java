package net.smartlogic.unitconverter.measure.measurecalc;

import net.smartlogic.unitconverter.measure.fraction.FractionMath.Rational;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.math.MathContext;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Feet-inch arithmetic. Every length is an exact rational count of 1/64 inch; nothing is rounded
 * until the result is formatted.
 */
public final class MeasureExpression {
    public static final char PLUS = '+';
    public static final char MINUS = '−';
    public static final char TIMES = '×';
    public static final char DIVIDE = '÷';
    public static final char FEET = '′';
    public static final char INCHES = '″';

    private static final String NUMBER = "(\\d+(?:\\.\\d*)?|\\.\\d+)";
    private static final Pattern TERM = Pattern.compile("(?:" + NUMBER + " *′)? *(?:(?:(\\d+) +)?(\\d+) */ *(\\d+)|"
            + NUMBER + ")? *(″)?");
    private static final BigInteger PER_FOOT = BigInteger.valueOf(768);
    private static final BigInteger PER_INCH = BigInteger.valueOf(64);
    private static final BigDecimal METRES_PER_INCH = new BigDecimal("0.0254");

    public enum Problem { INCOMPLETE, UNITS, ZERO, DIMENSION }

    public static final class ExpressionException extends IllegalArgumentException {
        public final Problem problem;

        ExpressionException(Problem problem) {
            super(problem.name());
            this.problem = problem;
        }
    }

    /** dimension 0 is a plain number, 1 a length in 1/64 in, 2 an area in (1/64 in)². */
    public record Quantity(Rational value, int dimension) {
        /** Exact for lengths that are whole 64ths; otherwise 34 significant digits. */
        public BigDecimal inches() {
            BigDecimal unit = BigDecimal.valueOf(64).pow(dimension);
            return value.toDecimal().divide(unit, MathContext.DECIMAL128);
        }

        public BigDecimal metres() {
            return inches().multiply(METRES_PER_INCH.pow(dimension));
        }
    }

    private MeasureExpression() {
    }

    public static boolean isOperator(char c) {
        return c == PLUS || c == MINUS || c == TIMES || c == DIVIDE;
    }

    public static List<String> terms(String expression) {
        List<String> terms = new ArrayList<>();
        int start = 0;
        for (int i = 0; i < expression.length(); i++) {
            if (isOperator(expression.charAt(i)) && i > 0) {
                terms.add(expression.substring(start, i).trim());
                start = i + 1;
            }
        }
        terms.add(expression.substring(start).trim());
        return terms;
    }

    public static Quantity evaluate(String expression) {
        List<Quantity> values = new ArrayList<>();
        List<Character> pending = new ArrayList<>();
        Quantity current = null;
        char operator = 0;
        int start = 0;
        String text = expression.trim();
        for (int i = 0; i <= text.length(); i++) {
            if (i < text.length() && !(isOperator(text.charAt(i)) && i > start)) continue;
            Quantity term = term(text.substring(start, i).trim());
            if (current == null) current = term;
            else if (operator == TIMES) current = multiply(current, term);
            else if (operator == DIVIDE) current = divide(current, term);
            else {
                values.add(current);
                pending.add(operator);
                current = term;
            }
            if (i < text.length()) operator = text.charAt(i);
            start = i + 1;
        }
        values.add(current);
        Quantity total = values.get(0);
        for (int i = 0; i < pending.size(); i++) total = add(total, values.get(i + 1), pending.get(i) == MINUS);
        return total;
    }

    private static Quantity term(String text) {
        boolean negative = !text.isEmpty() && text.charAt(0) == MINUS;
        if (negative) text = text.substring(1).trim();
        Matcher m = TERM.matcher(text);
        if (text.isEmpty() || !m.matches()) throw new ExpressionException(Problem.INCOMPLETE);
        String feet = m.group(1);
        boolean fraction = m.group(3) != null;
        String inches = m.group(5);
        boolean length = feet != null || m.group(6) != null;
        if (m.group(6) != null && !fraction && inches == null) throw new ExpressionException(Problem.INCOMPLETE);
        Rational inchValue = Rational.of(BigInteger.ZERO, BigInteger.ONE);
        if (fraction) {
            BigInteger denominator = new BigInteger(m.group(4));
            if (denominator.signum() == 0) throw new ExpressionException(Problem.ZERO);
            BigInteger whole = m.group(2) == null ? BigInteger.ZERO : new BigInteger(m.group(2));
            inchValue = Rational.of(whole.multiply(denominator).add(new BigInteger(m.group(3))), denominator);
        } else if (inches != null) {
            inchValue = decimal(inches);
        }
        Rational result = inchValue;
        if (length) {
            result = Rational.of(inchValue.numerator().multiply(PER_INCH), inchValue.denominator());
            if (feet != null) {
                Rational f = decimal(feet);
                result = sum(result, Rational.of(f.numerator().multiply(PER_FOOT), f.denominator()));
            }
        }
        if (negative) result = Rational.of(result.numerator().negate(), result.denominator());
        return new Quantity(result, length ? 1 : 0);
    }

    private static Rational decimal(String text) {
        BigDecimal value = new BigDecimal(text.endsWith(".") ? text + "0" : text);
        int scale = Math.max(0, value.scale());
        return Rational.of(value.movePointRight(scale).toBigIntegerExact(), BigInteger.TEN.pow(scale));
    }

    private static Rational sum(Rational a, Rational b) {
        return Rational.of(a.numerator().multiply(b.denominator()).add(b.numerator().multiply(a.denominator())),
                a.denominator().multiply(b.denominator()));
    }

    private static Quantity add(Quantity a, Quantity b, boolean subtract) {
        if (a.dimension() != b.dimension()) throw new ExpressionException(Problem.UNITS);
        Rational right = subtract
                ? Rational.of(b.value().numerator().negate(), b.value().denominator()) : b.value();
        return new Quantity(sum(a.value(), right), a.dimension());
    }

    private static Quantity multiply(Quantity a, Quantity b) {
        int dimension = a.dimension() + b.dimension();
        if (dimension > 2) throw new ExpressionException(Problem.DIMENSION);
        return new Quantity(Rational.of(a.value().numerator().multiply(b.value().numerator()),
                a.value().denominator().multiply(b.value().denominator())), dimension);
    }

    private static Quantity divide(Quantity a, Quantity b) {
        int dimension = a.dimension() - b.dimension();
        if (dimension < 0) throw new ExpressionException(Problem.DIMENSION);
        if (b.value().numerator().signum() == 0) throw new ExpressionException(Problem.ZERO);
        return new Quantity(Rational.of(a.value().numerator().multiply(b.value().denominator()),
                a.value().denominator().multiply(b.value().numerator())), dimension);
    }

    /** A length rounded to the nearest 1/precision inch, written as {@code 8′ 4 1/4″}. */
    public static String feetInches(Quantity length, int precision) {
        Rational v = length.value();
        BigInteger count = new BigDecimal(v.numerator()).multiply(BigDecimal.valueOf(precision))
                .divide(new BigDecimal(v.denominator().multiply(PER_INCH)), 0, RoundingMode.HALF_UP)
                .toBigIntegerExact();
        BigInteger[] parts = count.abs().divideAndRemainder(BigInteger.valueOf(12L * precision));
        String inches = Rational.of(parts[1], BigInteger.valueOf(precision)).toString() + INCHES;
        String sign = count.signum() < 0 ? String.valueOf(MINUS) : "";
        return sign + (parts[0].signum() == 0 ? inches : parts[0].toString() + FEET + " " + inches);
    }
}
