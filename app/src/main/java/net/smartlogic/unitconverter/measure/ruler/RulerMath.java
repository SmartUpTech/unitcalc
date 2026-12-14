package net.smartlogic.unitconverter.measure.ruler;

import java.math.BigDecimal;
import java.math.MathContext;

/** Ruler conversions. The pixel pitch is millimetres per screen pixel. */
public final class RulerMath {
    /** ISO/IEC 7810 ID-1 card width. */
    public static final BigDecimal CARD_WIDTH_MM = new BigDecimal("85.60");
    private static final BigDecimal MM_PER_INCH = new BigDecimal("25.4");

    private RulerMath() {
    }

    public static BigDecimal millimetres(int pixels, BigDecimal mmPerPixel) {
        return BigDecimal.valueOf(Math.abs((long) pixels)).multiply(mmPerPixel);
    }

    public static BigDecimal inches(BigDecimal millimetres) {
        return millimetres.divide(MM_PER_INCH, MathContext.DECIMAL128);
    }

    /** Real-world metres for a span drawn at 1:ratio. */
    public static BigDecimal realMetres(BigDecimal millimetres, int ratio) {
        return millimetres.multiply(BigDecimal.valueOf(ratio)).movePointLeft(3);
    }

    public static BigDecimal pitchFromCard(int cardPixels) {
        if (cardPixels <= 0) throw new IllegalArgumentException("positive");
        return CARD_WIDTH_MM.divide(BigDecimal.valueOf(cardPixels), MathContext.DECIMAL64);
    }

    /** Rejects a card calibration far from what the screen reports, such as handles left unmoved. */
    public static boolean plausiblePitch(BigDecimal pitch, BigDecimal reported) {
        return pitch.compareTo(reported.multiply(new BigDecimal("0.7"))) >= 0
                && pitch.compareTo(reported.multiply(new BigDecimal("1.3"))) <= 0;
    }
}
