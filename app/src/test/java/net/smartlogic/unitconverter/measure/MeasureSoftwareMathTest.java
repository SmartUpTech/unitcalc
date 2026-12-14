package net.smartlogic.unitconverter.measure;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import net.smartlogic.unitconverter.measure.common.ExactMath;
import net.smartlogic.unitconverter.measure.fraction.FractionMath;
import net.smartlogic.unitconverter.measure.measurecalc.MeasureExpression;
import net.smartlogic.unitconverter.measure.pythagoras.PythagorasMath;
import net.smartlogic.unitconverter.measure.ruler.RulerMath;
import net.smartlogic.unitconverter.measure.shapes.ShapesMath;
import net.smartlogic.unitconverter.measure.volume.VolumeMath;

import org.junit.Test;

import java.math.BigDecimal;

public class MeasureSoftwareMathTest {
    private static BigDecimal d(String value) {
        return new BigDecimal(value);
    }

    private static void assertRounded(String expected, BigDecimal actual, int places) {
        assertEquals(expected, ExactMath.round(actual, places).toPlainString());
    }

    @Test public void pythagorasWorkedExamples() {
        PythagorasMath.Triangle t = PythagorasMath.solve(PythagorasMath.Find.C, d("3"), d("4"));
        assertRounded("5", t.c(), 4);
        assertRounded("36.87", t.alpha(), 2);
        assertRounded("53.13", t.beta(), 2);
        assertRounded("6", t.area(), 4);
        assertRounded("12", t.perimeter(), 4);
        assertRounded("12", PythagorasMath.solve(PythagorasMath.Find.B, d("5"), d("13")).b(), 4);
        assertRounded("12", PythagorasMath.solve(PythagorasMath.Find.A, d("5"), d("13")).a(), 4);
    }

    @Test public void pythagorasRejectsShortHypotenuseAndNonPositive() {
        assertThrows(PythagorasMath.HypotenuseException.class,
                () -> PythagorasMath.solve(PythagorasMath.Find.B, d("5"), d("5")));
        assertThrows(IllegalArgumentException.class,
                () -> PythagorasMath.solve(PythagorasMath.Find.C, d("0"), d("4")));
    }

    @Test public void shapesWorkedExamples() {
        ShapesMath.Circle circle = ShapesMath.circle(ShapesMath.CircleInput.RADIUS, d("2"));
        assertRounded("12.5664", circle.area(), 4);
        assertRounded("12.5664", circle.circumference(), 4);
        assertRounded("2", ShapesMath.circle(ShapesMath.CircleInput.DIAMETER, d("4")).radius(), 4);
        ShapesMath.Triangle t = ShapesMath.triangle(d("3"), d("4"), d("5"));
        assertRounded("6", t.area(), 4);
        assertRounded("36.87", t.angleA(), 2);
        assertRounded("53.13", t.angleB(), 2);
        assertRounded("90", t.angleC(), 2);
        assertRounded("10", ShapesMath.baseHeightArea(d("5"), d("4")), 4);
    }

    @Test public void shapesRejectImpossibleTriangle() {
        assertThrows(ShapesMath.InequalityException.class, () -> ShapesMath.triangle(d("1"), d("2"), d("3")));
        assertThrows(IllegalArgumentException.class, () -> ShapesMath.triangle(d("-1"), d("2"), d("2")));
    }

    @Test public void volumeWorkedExamples() {
        BigDecimal box = VolumeMath.volume(VolumeMath.Shape.BOX, d("4"), d("3"), d("2.5"));
        assertRounded("30", box, 4);
        assertRounded("30000", VolumeMath.litres(box), 2);
        assertRounded("1.5708", VolumeMath.volume(VolumeMath.Shape.CYLINDER, d("0.5"), d("2")), 4);
        assertRounded("4.1888", VolumeMath.volume(VolumeMath.Shape.SPHERE, d("1")), 4);
        assertRounded("1.0472", VolumeMath.volume(VolumeMath.Shape.CONE, d("1"), d("1")), 4);
        assertRounded("46.8", VolumeMath.wallArea(d("5.2"), d("3.8"), d("2.6")), 2);
        assertThrows(IllegalArgumentException.class,
                () -> VolumeMath.volume(VolumeMath.Shape.SPHERE, d("0")));
    }

    @Test public void fractionWorkedExamples() {
        FractionMath.Rational exact = FractionMath.round(d("3.3125"), 16);
        assertEquals("3 5/16", exact.toString());
        assertEquals(0, FractionMath.error(exact, d("3.3125")).signum());
        FractionMath.Rational rounded = FractionMath.round(d("3.3"), 16);
        assertEquals("3 5/16", rounded.toString());
        assertEquals(0, FractionMath.error(rounded, d("3.3")).compareTo(d("0.0125")));
        assertRounded("3.3125", FractionMath.parse("3 5/16").toDecimal(), 6);
        assertEquals("-1/2", FractionMath.parse("-2/4").toString());
    }

    @Test public void fractionRejectsBadInput() {
        assertThrows(ArithmeticException.class, () -> FractionMath.parse("1/0"));
        assertThrows(IllegalArgumentException.class, () -> FractionMath.parse("3 5/"));
    }

    @Test public void measureCalculatorWorkedExamples() {
        assertEquals("8′ 4 1/4″", sum("5′ 6 1/2″ + 2′ 9 3/4″"));
        // The MS-17 mockup shows 8′ 11 1/4″ for this sum; 67.5 in + 40.75 in is 9′ 1/4″.
        assertEquals("9′ 1/4″", sum("5′ 7 1/2″ + 3′ 4 3/4″"));
        assertEquals("−1″", sum("1″ − 2″"));
        assertEquals("3′ 0″", sum("1′ × 3"));
        assertEquals("1′ 0″", sum("6″ + 2″ × 3"));
        assertEquals(2, MeasureExpression.evaluate("2′ × 3′").dimension());
        assertEquals(0, MeasureExpression.evaluate("4′ ÷ 2′").dimension());
        assertRounded("2.7242", MeasureExpression.evaluate("8′ 11 1/4″").metres(), 4);
    }

    private static String sum(String expression) {
        return MeasureExpression.feetInches(MeasureExpression.evaluate(expression), 16);
    }

    @Test public void measureCalculatorProblems() {
        assertEquals(MeasureExpression.Problem.UNITS, problem("5′ + 2"));
        assertEquals(MeasureExpression.Problem.ZERO, problem("5′ ÷ 0"));
        assertEquals(MeasureExpression.Problem.ZERO, problem("1/0″"));
        assertEquals(MeasureExpression.Problem.DIMENSION, problem("1′ × 1′ × 1′"));
        assertEquals(MeasureExpression.Problem.INCOMPLETE, problem("5′ + "));
    }

    private static MeasureExpression.Problem problem(String expression) {
        return assertThrows(MeasureExpression.ExpressionException.class,
                () -> MeasureExpression.evaluate(expression)).problem;
    }

    @Test public void rulerConversions() {
        BigDecimal pitch = RulerMath.pitchFromCard(1070);
        assertRounded("85.6", RulerMath.millimetres(1070, pitch), 2);
        assertRounded("1", RulerMath.inches(d("25.4")), 6);
        assertRounded("5", RulerMath.realMetres(d("100"), 50), 4);
        assertTrue(RulerMath.plausiblePitch(d("0.063"), d("0.064")));
        assertFalse(RulerMath.plausiblePitch(d("0.2"), d("0.064")));
    }
}
