package net.smartlogic.unitconverter.graphy.chart;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.DashPathEffect;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import net.smartlogic.unitconverter.R;
import net.smartlogic.unitconverter.theme.AppearanceTypography;
import net.smartlogic.unitconverter.theme.CalculatorTheme;
import java.math.BigDecimal;

/** Shared plotting/legend styles for native UI and white-paper PDF output. */
public final class ValueChartRenderer {
    private ValueChartRenderer() { }
    public static void draw(Context context, Canvas canvas, RectF bounds, ValueChartData data, CalculatorTheme theme, float textSize) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG); p.setTypeface(AppearanceTypography.typeface(context)); p.setTextSize(textSize);
        float gap = textSize, top = bounds.top + gap, bottom = bounds.bottom - gap * 6;
        if (bottom <= top || bounds.width() <= 0) return;
        BigDecimal max = BigDecimal.ZERO;
        if (data.kind() == ValueChartData.Kind.DONUT || data.kind() == ValueChartData.Kind.STACKED_BARS
                || data.kind() == ValueChartData.Kind.AREA) {
            drawFinance(context, canvas, bounds, data, theme, p);
            return;
        }
        for (var s : data.series()) for (var point : s.points()) max = max.max(point.value());
        if (max.signum() <= 0) max = BigDecimal.ONE;
        int index = 0;
        BigDecimal sum = BigDecimal.ZERO;
        for (var s : data.series()) if (!s.points().isEmpty()) sum = sum.add(s.points().get(0).value());
        float plotLeft = bounds.left;
        if (data.kind() == ValueChartData.Kind.LINE) {
            plotLeft += Math.max(p.measureText(data.yMax()), p.measureText(data.yZero())) + gap;
            p.setColor(theme.secondaryContentColor());
            canvas.drawText(data.yMax(), bounds.left, top + textSize, p);
            canvas.drawText(data.yZero(), bounds.left, bottom, p);
            canvas.drawText(data.xStart(), plotLeft, bottom + gap * 1.5f, p);
            canvas.drawText(data.xEnd(), Math.max(plotLeft, bounds.right - p.measureText(data.xEnd())), bottom + gap * 1.5f, p);
        }
        float plotWidth = Math.max(1, bounds.right - plotLeft), x = bounds.left;
        for (var s : data.series()) {
            p.setColor(index == 0 ? theme.primaryContentColor() : theme.secondaryContentColor());
            p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(context.getResources().getDimension(R.dimen.emi_chart_stroke));
            float dash = textSize / 2;
            p.setPathEffect(index == 0 ? null : new DashPathEffect(new float[]{dash, dash}, 0));
            if (data.kind() == ValueChartData.Kind.LINE) {
                Path path = new Path();
                int denominator = Math.max(1, data.series().stream().mapToInt(v -> v.points().size()).max().orElse(1) - 1);
                for (int i = 0; i < s.points().size(); i++) {
                    float px = plotLeft + plotWidth * i / denominator;
                    float py = bottom - (bottom - top) * s.points().get(i).value().divide(max, java.math.MathContext.DECIMAL64).floatValue();
                    if (i == 0) path.moveTo(px, py); else path.lineTo(px, py);
                }
                canvas.drawPath(path, p);
            } else if (!s.points().isEmpty() && sum.signum() > 0) {
                float end = x + bounds.width() * s.points().get(0).value().divide(sum, java.math.MathContext.DECIMAL64).floatValue();
                p.setStyle(index == 0 ? Paint.Style.FILL : Paint.Style.STROKE);
                canvas.drawRect(x, top, end, top + gap * 2, p); x = end;
            }
            p.setPathEffect(null); p.setStyle(Paint.Style.FILL);
            String label = s.label() + (data.kind() == ValueChartData.Kind.PROPORTIONS && !s.points().isEmpty() ? ": " + s.points().get(0).label() : "");
            // Legend text wraps through the same measured native text layout as document text.
            android.text.TextPaint tp = new android.text.TextPaint(p);
            var layout = android.text.StaticLayout.Builder.obtain(label, 0, label.length(), tp, Math.max(1, (int) bounds.width())).build();
            canvas.save(); canvas.translate(bounds.left, bottom + gap * (index + 2)); layout.draw(canvas); canvas.restore();
            index++;
        }
        p.setPathEffect(null); p.setStyle(Paint.Style.STROKE); p.setColor(theme.secondaryContentColor());
        if (data.kind() == ValueChartData.Kind.LINE) canvas.drawLine(plotLeft, bottom, bounds.right, bottom, p);
    }

    /** Donut, stacked bars and area line share a measured legend; only accent and secondary mark the data. */
    private static void drawFinance(Context context, Canvas canvas, RectF bounds, ValueChartData data,
            CalculatorTheme theme, Paint p) {
        float gap = context.getResources().getDimension(R.dimen.finance_chart_axis_gap), textSize = p.getTextSize();
        int width = Math.max(1, (int) bounds.width());
        int[] inks = {theme.accentContentColor(), theme.secondSeriesColor()};
        android.text.TextPaint text = new android.text.TextPaint(p);
        text.setColor(theme.secondaryContentColor());
        java.util.List<android.text.StaticLayout> legend = new java.util.ArrayList<>();
        float key = textSize, legendHeight = 0;
        for (var s : data.series()) {
            String label = data.kind() == ValueChartData.Kind.DONUT && !s.points().isEmpty()
                    ? context.getString(R.string.investment_metric, s.label(), s.points().get(0).label()) : s.label();
            var layout = layout(label, text, Math.max(1, width - (int) (key + gap * 2)));
            legend.add(layout);
            legendHeight += layout.getHeight() + gap;
        }
        android.text.TextPaint noteInk = new android.text.TextPaint(text);
        noteInk.setColor(theme.primaryContentColor());
        var note = data.note().isEmpty() ? null : layout(data.note(), noteInk, width);
        if (note != null) legendHeight += note.getHeight() + gap;
        float top = bounds.top, bottom = bounds.bottom - legendHeight - gap;
        if (bottom - top <= textSize * 2) return;

        if (data.kind() == ValueChartData.Kind.DONUT) {
            float spare = bottom - top - Math.min(bounds.width(),
                    context.getResources().getDimension(R.dimen.finance_donut_max_size));
            if (spare > 0) {
                top += spare / 2;
                bottom -= spare / 2;
            }
        }
        if (data.kind() == ValueChartData.Kind.DONUT) drawDonut(context, canvas, bounds, top, bottom, data, theme, p, inks);
        else drawPlot(context, canvas, bounds, top, bottom, data, theme, p, inks);

        float y = bottom + gap * 2;
        for (int i = 0; i < legend.size(); i++) {
            p.setStyle(Paint.Style.FILL);
            p.setColor(inks[Math.min(i, inks.length - 1)]);
            float row = y + (legend.get(i).getHeight() - key) / 2f;
            boolean rtl = context.getResources().getConfiguration().getLayoutDirection() == android.view.View.LAYOUT_DIRECTION_RTL;
            float keyLeft = rtl ? bounds.right - key : bounds.left;
            canvas.drawRect(keyLeft, row, keyLeft + key, row + key, p);
            canvas.save();
            canvas.translate(rtl ? bounds.left : bounds.left + key + gap * 2, y);
            legend.get(i).draw(canvas);
            canvas.restore();
            y += legend.get(i).getHeight() + gap;
        }
        if (note != null) {
            canvas.save();
            canvas.translate(bounds.left, y);
            note.draw(canvas);
            canvas.restore();
        }
    }

    private static android.text.StaticLayout layout(String value, android.text.TextPaint paint, int width) {
        return android.text.StaticLayout.Builder.obtain(value, 0, value.length(), paint, width).build();
    }

    private static void drawDonut(Context context, Canvas canvas, RectF bounds, float top, float bottom,
            ValueChartData data, CalculatorTheme theme, Paint p, int[] inks) {
        float stroke = context.getResources().getDimension(R.dimen.finance_donut_width);
        float size = Math.min(bounds.width(), bottom - top);
        if (size <= stroke * 3) return;
        RectF ring = new RectF(bounds.centerX() - size / 2 + stroke / 2, (top + bottom) / 2 - size / 2 + stroke / 2,
                bounds.centerX() + size / 2 - stroke / 2, (top + bottom) / 2 + size / 2 - stroke / 2);
        BigDecimal sum = BigDecimal.ZERO;
        for (var s : data.series()) if (!s.points().isEmpty()) sum = sum.add(s.points().get(0).value());
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(stroke);
        float angle = -90;
        for (int i = 0; i < data.series().size() && sum.signum() > 0; i++) {
            var points = data.series().get(i).points();
            if (points.isEmpty()) continue;
            float sweep = 360 * points.get(0).value().divide(sum, java.math.MathContext.DECIMAL64).floatValue();
            p.setColor(inks[Math.min(i, inks.length - 1)]);
            canvas.drawArc(ring, angle, sweep, false, p);
            angle += sweep;
        }
        p.setStyle(Paint.Style.FILL);
        p.setColor(theme.primaryContentColor());
        android.text.TextPaint center = new android.text.TextPaint(p);
        int inner = Math.max(1, (int) (ring.width() - stroke * 1.5f));
        String[] lines = data.center().split("\n");
        for (String line : lines) center.setTextSize(Math.min(center.getTextSize(),
                center.getTextSize() * inner / Math.max(1, center.measureText(line))));
        var total = android.text.StaticLayout.Builder.obtain(data.center(), 0, data.center().length(), center, inner)
                .setAlignment(android.text.Layout.Alignment.ALIGN_CENTER).build();
        canvas.save();
        canvas.translate(ring.centerX() - inner / 2f, ring.centerY() - total.getHeight() / 2f);
        total.draw(canvas);
        canvas.restore();
    }

    private static void drawPlot(Context context, Canvas canvas, RectF bounds, float top, float bottom,
            ValueChartData data, CalculatorTheme theme, Paint p, int[] inks) {
        float gap = context.getResources().getDimension(R.dimen.finance_chart_axis_gap), textSize = p.getTextSize();
        float left = bounds.left + Math.max(p.measureText(data.yMax()), p.measureText(data.yZero())) + gap * 2;
        float plotTop = top + textSize, base = bottom - textSize - gap * 2;
        if (base <= plotTop || bounds.right <= left) return;
        boolean area = data.kind() == ValueChartData.Kind.AREA;
        int count = data.series().stream().mapToInt(s -> s.points().size()).max().orElse(0);
        BigDecimal max = BigDecimal.ZERO;
        for (int i = 0; i < count; i++) {
            BigDecimal total = BigDecimal.ZERO;
            for (var s : data.series()) if (i < s.points().size()) total = total.add(s.points().get(i).value());
            max = max.max(total);
        }
        if (max.signum() <= 0) max = BigDecimal.ONE;
        p.setStyle(Paint.Style.FILL);
        p.setColor(theme.secondaryContentColor());
        canvas.drawText(data.yMax(), bounds.left, plotTop + textSize / 2, p);
        canvas.drawText(data.yZero(), bounds.left, base, p);
        canvas.drawText(data.xStart(), left, bottom - gap, p);
        canvas.drawText(data.xEnd(), Math.max(left, bounds.right - p.measureText(data.xEnd())), bottom - gap, p);
        float plotWidth = bounds.right - left, height = base - plotTop;
        if (area && count > 0) {
            var points = data.series().get(0).points();
            Path line = new Path();
            float step = plotWidth / Math.max(1, count - 1);
            for (int i = 0; i < points.size(); i++) {
                float x = left + step * i;
                float y = base - height * points.get(i).value().divide(max, java.math.MathContext.DECIMAL64).floatValue();
                if (i == 0) line.moveTo(x, y); else line.lineTo(x, y);
            }
            Path fill = new Path(line);
            fill.lineTo(left + step * (points.size() - 1), base);
            fill.lineTo(left, base);
            fill.close();
            p.setColor(inks[0] & 0x00FFFFFF | 0x33000000);
            canvas.drawPath(fill, p);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(context.getResources().getDimension(R.dimen.emi_chart_stroke));
            p.setColor(inks[0]);
            canvas.drawPath(line, p);
            if (data.marker() >= 0 && data.marker() < points.size()) {
                float x = left + step * data.marker();
                float y = base - height * points.get(data.marker()).value()
                        .divide(max, java.math.MathContext.DECIMAL64).floatValue();
                float dash = textSize / 3;
                p.setColor(inks[1]);
                p.setPathEffect(new DashPathEffect(new float[]{dash, dash}, 0));
                canvas.drawLine(x, base, x, y, p);
                p.setPathEffect(null);
                p.setStyle(Paint.Style.FILL);
                canvas.drawCircle(x, y, context.getResources().getDimension(R.dimen.finance_chart_marker_radius), p);
            }
        } else if (count > 0) {
            float slot = plotWidth / count, bar = Math.max(1, slot * 0.7f);
            for (int i = 0; i < count; i++) {
                float x = left + slot * i + (slot - bar) / 2, y = base;
                for (int s = 0; s < data.series().size(); s++) {
                    var points = data.series().get(s).points();
                    if (i >= points.size()) continue;
                    float part = height * points.get(i).value().max(BigDecimal.ZERO)
                            .divide(max, java.math.MathContext.DECIMAL64).floatValue();
                    p.setColor(inks[Math.min(s, inks.length - 1)]);
                    canvas.drawRect(x, y - part, x + bar, y, p);
                    y -= part;
                }
            }
        }
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(context.getResources().getDimension(R.dimen.converter_divider_height));
        p.setColor(theme.secondaryContentColor());
        canvas.drawLine(left, base, bounds.right, base, p);
    }
}
