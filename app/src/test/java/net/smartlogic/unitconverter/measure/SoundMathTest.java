package net.smartlogic.unitconverter.measure;

import static org.junit.Assert.assertEquals;

import net.smartlogic.unitconverter.measure.sound.SoundMath;

import org.junit.Test;

public class SoundMathTest {
    /** Gain in dB of a settled sine through the weighting filter. */
    private static double gain(SoundMath.Weighting weighting, double hertz) {
        SoundMath.Filter filter = new SoundMath.Filter(weighting);
        double in = 0, out = 0;
        for (int i = 0; i < SoundMath.SAMPLE_RATE * 2; i++) {
            double x = Math.sin(2 * Math.PI * hertz * i / SoundMath.SAMPLE_RATE);
            double y = filter.process(x);
            if (i >= SoundMath.SAMPLE_RATE) {
                in += x * x;
                out += y * y;
            }
        }
        return 10 * Math.log10(out / in);
    }

    @Test public void weightingMatchesTheStandardCurve() {
        assertEquals(0, gain(SoundMath.Weighting.A, 1000), 0.05);
        assertEquals(-19.1, gain(SoundMath.Weighting.A, 100), 0.3);
        assertEquals(-0.3, gain(SoundMath.Weighting.C, 100), 0.2);
        assertEquals(0, gain(SoundMath.Weighting.Z, 100), 0.01);
    }

    @Test public void referenceToneReadsNinetyDecibels() {
        assertEquals(90, SoundMath.decibels(2500.0 * 2500, 0), 1e-9);
        assertEquals(93, SoundMath.decibels(2500.0 * 2500, 3), 1e-9);
    }

    @Test public void leqOfSixtyAndSeventyDecibels() {
        assertEquals(67.4, SoundMath.leq(SoundMath.energy(60) + SoundMath.energy(70), 2), 0.05);
    }
}
