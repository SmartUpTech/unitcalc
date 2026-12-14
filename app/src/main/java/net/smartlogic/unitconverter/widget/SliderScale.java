package net.smartlogic.unitconverter.widget;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Discrete, optionally non-linear stops for {@link ParameterSlider}. A scale only positions the
 * thumb and supplies values the user drags to; it never restricts what can be typed.
 */
public final class SliderScale {
    private final List<BigDecimal> stops;

    private SliderScale(List<BigDecimal> stops) { this.stops = Collections.unmodifiableList(stops); }

    /** The first entry is the minimum; each following "step:upTo" entry adds a linear segment. */
    public static SliderScale parse(String[] spec) {
        List<BigDecimal> stops = new ArrayList<>();
        BigDecimal value = new BigDecimal(spec[0]);
        stops.add(value);
        for (int i = 1; i < spec.length; i++) {
            int separator = spec[i].indexOf(':');
            BigDecimal step = new BigDecimal(spec[i].substring(0, separator));
            BigDecimal end = new BigDecimal(spec[i].substring(separator + 1));
            if (step.signum() <= 0) throw new IllegalArgumentException("step");
            while (value.compareTo(end) < 0) {
                value = value.add(step).min(end);
                stops.add(value);
            }
        }
        return new SliderScale(stops);
    }

    /** The same stops expressed in another unit, for example years shown as months. */
    public SliderScale times(BigDecimal factor) {
        List<BigDecimal> scaled = new ArrayList<>();
        for (BigDecimal stop : stops) scaled.add(stop.multiply(factor));
        return new SliderScale(scaled);
    }

    public int size() { return stops.size(); }
    public BigDecimal value(int index) { return stops.get(clamp(index)); }
    public BigDecimal min() { return stops.get(0); }
    public BigDecimal max() { return stops.get(stops.size() - 1); }

    /** Nearest stop; values outside the range pin to the closer end. */
    public int indexOf(BigDecimal value) {
        if (value == null) return 0;
        int low = 0, high = stops.size() - 1;
        while (low < high) {
            int middle = (low + high) / 2;
            if (stops.get(middle).compareTo(value) < 0) low = middle + 1; else high = middle;
        }
        if (low == 0) return 0;
        BigDecimal above = stops.get(low).subtract(value).abs();
        BigDecimal below = value.subtract(stops.get(low - 1));
        return below.compareTo(above) <= 0 ? low - 1 : low;
    }

    /** Next stop strictly beyond the actual value, so a typed value between stops steps naturally. */
    public BigDecimal step(BigDecimal from, int direction) {
        if (from == null) return min();
        if (direction > 0) {
            for (BigDecimal stop : stops) if (stop.compareTo(from) > 0) return stop;
            return from.max(max());
        }
        for (int i = stops.size() - 1; i >= 0; i--) if (stops.get(i).compareTo(from) < 0) return stops.get(i);
        return from.min(min());
    }

    private int clamp(int index) { return Math.max(0, Math.min(stops.size() - 1, index)); }
}
