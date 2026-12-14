package net.smartlogic.unitconverter.measure.sound;

/** Level maths and A/C/Z frequency weighting for the sound meter. */
public final class SoundMath {
    public static final int SAMPLE_RATE = 44_100;
    /** Android CDD input sensitivity: a 90 dB SPL, 1 kHz tone reads about 2500 RMS in 16-bit samples. */
    private static final double REFERENCE_RMS = 2500;
    private static final double REFERENCE_DB = 90;
    /** IEC 61672 weighting pole frequencies in Hz. */
    private static final double F1 = 20.598997, F2 = 107.65265, F3 = 737.86223, F4 = 12194.217;

    public enum Weighting { A, C, Z }

    private SoundMath() {
    }

    public static double decibels(double meanSquare, double offset) {
        return 10 * Math.log10(Math.max(meanSquare, 1) / (REFERENCE_RMS * REFERENCE_RMS)) + REFERENCE_DB + offset;
    }

    /** Equivalent continuous level of equal-length intervals, from their summed linear energy. */
    public static double leq(double energySum, long count) {
        return 10 * Math.log10(energySum / count);
    }

    public static double energy(double decibels) {
        return Math.pow(10, decibels / 10);
    }

    /** Stateful cascade of first-order bilinear-transform sections. Not thread safe. */
    public static final class Filter {
        private final double[][] sections;
        private final double[] previousIn, previousOut;
        private final double gain;

        public Filter(Weighting weighting) {
            sections = switch (weighting) {
                case A -> new double[][]{highPass(F1), highPass(F1), highPass(F2), highPass(F3), lowPass(F4), lowPass(F4)};
                case C -> new double[][]{highPass(F1), highPass(F1), lowPass(F4), lowPass(F4)};
                case Z -> new double[0][];
            };
            previousIn = new double[sections.length];
            previousOut = new double[sections.length];
            gain = 1 / magnitude(1000);
        }

        public double process(double sample) {
            double value = sample;
            for (int i = 0; i < sections.length; i++) {
                double[] s = sections[i];
                double out = s[0] * value + s[1] * previousIn[i] - s[2] * previousOut[i];
                previousIn[i] = value;
                previousOut[i] = out;
                value = out;
            }
            return value * gain;
        }

        /** Unnormalised response magnitude at a frequency. */
        private double magnitude(double hertz) {
            double w = 2 * Math.PI * hertz / SAMPLE_RATE, cos = Math.cos(w), sin = Math.sin(w), result = 1;
            for (double[] s : sections) {
                result *= Math.hypot(s[0] + s[1] * cos, s[1] * sin) / Math.hypot(1 + s[2] * cos, s[2] * sin);
            }
            return result;
        }

        /** {b0, b1, a1} of s / (s + w). */
        private static double[] highPass(double hertz) {
            double k = 2.0 * SAMPLE_RATE, w = 2 * Math.PI * hertz;
            return new double[]{k / (k + w), -k / (k + w), (w - k) / (k + w)};
        }

        /** {b0, b1, a1} of w / (s + w). */
        private static double[] lowPass(double hertz) {
            double k = 2.0 * SAMPLE_RATE, w = 2 * Math.PI * hertz;
            return new double[]{w / (k + w), w / (k + w), (w - k) / (k + w)};
        }
    }
}
