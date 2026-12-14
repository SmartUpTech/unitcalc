package net.smartlogic.unitconverter.graphy.chart;

import java.math.BigDecimal;
import java.util.List;

/**
 * Content-only shared chart model; all labels are already formatted by the calculation.
 * {@code center} is the donut total, {@code note} a caption under the legend and {@code marker}
 * the highlighted point of an area chart (negative for none).
 */
public record ValueChartData(Kind kind, List<Series> series, String xStart, String xEnd, String yMax, String yZero,
                             String center, String note, int marker) {
    public ValueChartData(Kind kind, List<Series> series) { this(kind, series, "", "", "", ""); }
    public ValueChartData(Kind kind, List<Series> series, String xStart, String xEnd, String yMax, String yZero) {
        this(kind, series, xStart, xEnd, yMax, yZero, "", "", -1);
    }
    /** DONUT: one point per part. STACKED_BARS: one point per period in each series. AREA: one series. */
    public enum Kind { PROPORTIONS, LINE, DONUT, STACKED_BARS, AREA }
    public record Point(BigDecimal value, String label) { }
    public record Series(String label, List<Point> points) { public Series { points = java.util.Collections.unmodifiableList(new java.util.ArrayList<>(points)); } }
    public ValueChartData { series = java.util.Collections.unmodifiableList(new java.util.ArrayList<>(series)); }
    public String description() {
        StringBuilder text = new StringBuilder();
        if (!center.isEmpty()) text.append(center).append('\n');
        for (Series s : series) {
            text.append(s.label()).append('\n');
            if (!s.points().isEmpty()) text.append(s.points().get(0).label()).append('\n');
            if (s.points().size() > 1) text.append(s.points().get(s.points().size() - 1).label()).append('\n');
        }
        if (!note.isEmpty()) text.append(note).append('\n');
        return text.toString();
    }
}
