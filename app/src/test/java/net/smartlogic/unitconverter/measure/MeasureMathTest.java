package net.smartlogic.unitconverter.measure;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import net.smartlogic.unitconverter.measure.common.MeasureMath;

import org.junit.Test;

public class MeasureMathTest {
    private static final double G = 9.80665;

    @Test public void flatPhoneHasNoTilt() {
        assertEquals(0, MeasureMath.tiltX(0, 0, G), 1e-9);
        assertEquals(0, MeasureMath.tiltY(0, 0, G), 1e-9);
        assertEquals(0, MeasureMath.screenTilt(0, 0, G), 1e-9);
    }

    @Test public void raisedRightEdgeIsPositiveX() {
        double a = Math.toRadians(1.5);
        assertEquals(1.5, MeasureMath.tiltX(G * Math.sin(a), 0, G * Math.cos(a)), 1e-9);
        assertEquals(1.5, MeasureMath.screenTilt(G * Math.sin(a), 0, G * Math.cos(a)), 1e-6);
        assertEquals(1.5, MeasureMath.combinedTilt(1.5, 0), 1e-9);
    }

    @Test public void slopeConversionsMatchTheWorkedExample() {
        assertEquals(41.4, MeasureMath.percent(22.5), 0.05);
        assertEquals(4.97, MeasureMath.pitchPer12(22.5), 0.005);
        assertEquals(2.41, MeasureMath.run(22.5), 0.005);
        assertEquals(22.62, Math.toDegrees(Math.atan(5.0 / 12)), 0.005);
        assertEquals(5, MeasureMath.pitchPer12(22.62), 0.001);
    }

    @Test public void nearVerticalAndLevelAreUnbounded() {
        assertTrue(Double.isInfinite(MeasureMath.percent(89.9)));
        assertTrue(Double.isInfinite(MeasureMath.pitchPer12(90)));
        assertTrue(Double.isInfinite(MeasureMath.run(0)));
        assertEquals(0, MeasureMath.run(90), 0);
    }

    @Test public void anglesWrapAround() {
        assertEquals(-170, MeasureMath.wrap180(190), 1e-9);
        assertEquals(170, MeasureMath.wrap180(-190), 1e-9);
        assertEquals(180, MeasureMath.wrap180(-180), 1e-9);
        assertEquals(20, MeasureMath.wrap180(-170 - 170), 1e-9);
        assertEquals(350, MeasureMath.wrap360(-10), 1e-9);
    }

    @Test public void clockwiseRotationIsPositive() {
        assertEquals(0, MeasureMath.planeAngle(0, G), 1e-9);
        // Right edge down: the up vector has a negative device X component.
        assertEquals(90, MeasureMath.planeAngle(-G, 0), 1e-9);
        assertEquals(-90, MeasureMath.planeAngle(G, 0), 1e-9);
        assertEquals(10, MeasureMath.edgeAngle(100), 1e-9);
        assertEquals(-10, MeasureMath.edgeAngle(-100), 1e-9);
        assertEquals(3, MeasureMath.edgeAngle(3), 1e-9);
    }

    @Test public void flipTestRecoversSensorOffset() {
        double surface = 0.8, offset = 0.34;
        double first = surface + offset, second = -surface + offset;
        assertEquals(offset, MeasureMath.flipOffset(first, second), 1e-9);
        assertEquals(surface, first - MeasureMath.flipOffset(first, second), 1e-9);
    }

    @Test public void cardinalSectors() {
        assertEquals(0, MeasureMath.cardinal(359));
        assertEquals(0, MeasureMath.cardinal(22));
        assertEquals(1, MeasureMath.cardinal(47));
        assertEquals(7, MeasureMath.cardinal(315));
    }
}
