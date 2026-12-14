package net.smartlogic.unitconverter.measure.common;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.view.View;

import androidx.annotation.NonNull;

import net.smartlogic.unitconverter.R;
import net.smartlogic.unitconverter.theme.AppearanceTypography;
import net.smartlogic.unitconverter.theme.CalculatorTheme;
import net.smartlogic.unitconverter.theme.ThemeManager;

/** Vials, plumb line, slope diagram and dials, drawn from theme roles and scaled to the space left. */
public final class GaugeView extends View {
    public enum Kind { NONE, BUBBLE, SPIRIT, VIAL, PLUMB, SLOPE, PROTRACTOR, COMPASS, LEVELS }

    /** Decibel range of the sound scale and graph. */
    private static final float DB_MIN = 30, DB_MAX = 120, DB_CAUTION = 70, DB_DANGER = 90;
    private float[] levels;
    private int levelCount;
    private float level;
    private final String historyLabel;

    /** Vial travel: this tilt puts the bubble at the end of the vial. */
    private static final double FULL_SCALE = 10;

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private final RectF rect = new RectF();
    private final String riseLabel, runLabel;
    private final String[] cardinals;
    private Kind kind = Kind.NONE;
    private double first, second;

    public GaugeView(Context context, AttributeSet attrs) {
        super(context, attrs);
        riseLabel = context.getString(R.string.measure_rise);
        runLabel = context.getString(R.string.measure_run);
        historyLabel = context.getString(R.string.measure_sound_graph);
        cardinals = context.getResources().getStringArray(R.array.measure_cardinals);
    }

    /** first/second: tilts for vials, slope for SLOPE, angle for PLUMB/PROTRACTOR, heading for COMPASS. */
    public void set(Kind kind, double first, double second) {
        // Sensor noise below a twentieth of a degree is not visible; skip the redraw.
        if (kind == this.kind && Math.abs(first - this.first) < 0.05 && Math.abs(second - this.second) < 0.05) return;
        this.kind = kind;
        this.first = first;
        this.second = second;
        invalidate();
    }

    /** Sound level scale above a 60 second trace; values is a live buffer of count entries. */
    public void setLevels(float[] values, int count, float current) {
        kind = Kind.LEVELS;
        levels = values;
        levelCount = count;
        level = current;
        invalidate();
    }

    private float dimen(int id) {
        return getResources().getDimension(id);
    }

    private void stroke(int color, float width) {
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(width);
        paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setColor(color);
    }

    private void fill(int color) {
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(color);
    }

    @Override protected void onDraw(@NonNull Canvas canvas) {
        CalculatorTheme theme = ThemeManager.get();
        int ink = theme.primaryContentColor(), soft = theme.secondaryContentColor();
        int accent = theme.accentContentColor();
        float line = dimen(R.dimen.measure_gauge_line), bold = dimen(R.dimen.measure_gauge_bold);
        float w = getWidth(), h = getHeight(), cx = w / 2, cy = h / 2;
        float radius = Math.min(w, h) / 2 - bold * 2;
        if (radius <= 0) return;
        paint.setTypeface(AppearanceTypography.typeface(getContext()));
        paint.setTextAlign(Paint.Align.CENTER);
        paint.setTextSize(Math.min(dimen(R.dimen.measure_gauge_text), radius * 0.16f));
        switch (kind) {
            case BUBBLE -> {
                stroke(soft, line);
                canvas.drawCircle(cx, cy, radius, paint);
                canvas.drawCircle(cx, cy, radius * 0.66f, paint);
                canvas.drawLine(cx - radius, cy, cx + radius, cy, paint);
                canvas.drawLine(cx, cy - radius, cx, cy + radius, paint);
                float bubble = radius * 0.2f;
                stroke(ink, bold);
                canvas.drawCircle(cx, cy, bubble * 1.4f, paint);
                // The bubble floats to the high side.
                double dx = first / FULL_SCALE, dy = -second / FULL_SCALE;
                double length = Math.hypot(dx, dy);
                if (length > 1) { dx /= length; dy /= length; }
                fill(accent);
                canvas.drawCircle((float) (cx + dx * (radius - bubble)), (float) (cy + dy * (radius - bubble)), bubble, paint);
            }
            case VIAL -> vial(canvas, cx, cy, w * 0.9f, Math.min(h * 0.3f, w * 0.2f), first, false, soft, accent, line);
            case SPIRIT -> {
                float thick = Math.min(h * 0.18f, w * 0.16f);
                vial(canvas, cx, thick, w * 0.9f, thick, first, false, soft, accent, line);
                float top = thick * 2;
                vial(canvas, cx, top + (h - top) / 2, h - top - line * 2, thick, second, true, soft, accent, line);
            }
            case PLUMB -> {
                float top = cy - radius, length = radius * 1.7f;
                double angle = Math.toRadians(first);
                stroke(soft, line);
                canvas.drawLine(cx, top, cx, top + radius * 2, paint);
                float x = (float) (cx + Math.sin(angle) * length), y = (float) (top + Math.cos(angle) * length);
                stroke(ink, bold);
                canvas.drawLine(cx, top, x, y, paint);
                fill(accent);
                canvas.drawCircle(x, y, radius * 0.1f, paint);
                canvas.drawCircle(cx, top, bold, paint);
            }
            case SLOPE -> {
                double angle = Math.toRadians(Math.max(0, Math.min(90, first)));
                float margin = paint.getTextSize() * 3;
                float runMax = w - margin * 2, riseMax = h - margin;
                float length = (float) Math.min(runMax / Math.max(1e-6, Math.cos(angle)),
                        riseMax / Math.max(1e-6, Math.sin(angle)));
                float run = (float) (length * Math.cos(angle)), rise = (float) (length * Math.sin(angle));
                float left = (w - run) / 2, base = h - (h - rise) / 2;
                stroke(soft, line);
                canvas.drawLine(left - margin / 2, base, left + run + margin / 2, base, paint);
                canvas.drawLine(left + run, base, left + run, base - rise, paint);
                stroke(accent, bold * 3);
                canvas.drawLine(left, base, left + run, base - rise, paint);
                fill(soft);
                canvas.drawText(runLabel, left + run / 2, Math.min(h - line, base + paint.getTextSize() * 1.3f), paint);
                canvas.drawText(riseLabel, left + run + margin * 0.6f, base - rise / 2, paint);
            }
            case PROTRACTOR -> {
                stroke(soft, line);
                canvas.drawCircle(cx, cy, radius, paint);
                for (int degrees = 0; degrees < 360; degrees += 5) {
                    tick(canvas, cx, cy, radius, degrees, degrees % 30 == 0 ? 0.12f : 0.05f, soft, line);
                }
                fill(ink);
                for (int degrees = 0; degrees < 360; degrees += 30) {
                    label(canvas, cx, cy, radius * 0.76f, degrees, String.valueOf(degrees));
                }
                stroke(accent, bold * 2);
                canvas.drawLine(cx, cy, (float) (cx + Math.sin(Math.toRadians(first)) * radius * 0.7f),
                        (float) (cy - Math.cos(Math.toRadians(first)) * radius * 0.7f), paint);
                fill(accent);
                canvas.drawCircle(cx, cy, bold * 3, paint);
            }
            case COMPASS -> {
                float marker = radius * 0.08f;
                radius -= marker;
                cy += marker / 2;
                stroke(soft, line);
                canvas.drawCircle(cx, cy, radius, paint);
                for (int degrees = 0; degrees < 360; degrees += 5) {
                    tick(canvas, cx, cy, radius, degrees - first, degrees % 45 == 0 ? 0.12f : 0.05f, soft, line);
                }
                paint.setTextSize(paint.getTextSize() * 1.4f);
                for (int i = 0; i < 4; i++) {
                    fill(i == 0 ? accent : ink);
                    label(canvas, cx, cy, radius * 0.72f, i * 90 - first, cardinals[i * 2]);
                }
                needle(canvas, cx, cy, radius * 0.55f, -1, accent);
                needle(canvas, cx, cy, radius * 0.55f, 1, soft);
                fill(theme.background());
                canvas.drawCircle(cx, cy, bold * 2, paint);
                path.reset();
                path.moveTo(cx, cy - radius + marker / 2);
                path.lineTo(cx - marker, cy - radius - marker);
                path.lineTo(cx + marker, cy - radius - marker);
                path.close();
                fill(ink);
                canvas.drawPath(path, paint);
            }
            case LEVELS -> levels(canvas, theme, w, h, line, bold);
            default -> { }
        }
    }

    private float fraction(float db) {
        return Math.max(0, Math.min(1, (db - DB_MIN) / (DB_MAX - DB_MIN)));
    }

    private void levels(Canvas canvas, CalculatorTheme theme, float w, float h, float line, float bold) {
        int soft = theme.secondaryContentColor();
        float text = paint.getTextSize(), barY = bold * 3, inset = bold * 3;
        float left = inset, width = w - inset * 2;
        stroke(soft, bold * 2);
        paint.setAlpha(0x44);
        canvas.drawLine(left, barY, left + width, barY, paint);
        float[] stops = {DB_MIN, DB_CAUTION, DB_DANGER, DB_MAX};
        CalculatorTheme.StatusTone[] tones = {CalculatorTheme.StatusTone.POSITIVE,
                CalculatorTheme.StatusTone.CAUTION, CalculatorTheme.StatusTone.DANGER};
        for (int i = 0; i < tones.length; i++) {
            if (level <= stops[i]) break;
            stroke(theme.statusContentColor(tones[i]), bold * 2);
            paint.setStrokeCap(Paint.Cap.BUTT);
            canvas.drawLine(left + width * fraction(stops[i]), barY,
                    left + width * fraction(Math.min(level, stops[i + 1])), barY, paint);
        }
        fill(soft);
        paint.setTextAlign(Paint.Align.LEFT);
        float labelY = barY + bold * 2 + text;
        canvas.drawText(String.valueOf((int) DB_MIN), left, labelY, paint);
        paint.setTextAlign(Paint.Align.RIGHT);
        canvas.drawText(String.valueOf((int) DB_MAX), left + width, labelY, paint);
        float top = labelY + text * 1.6f, bottom = h - line;
        if (bottom - top < text * 2) return;
        paint.setTextAlign(Paint.Align.LEFT);
        canvas.drawText(historyLabel, left, top - text * 0.4f, paint);
        stroke(soft, line);
        paint.setAlpha(0x55);
        for (int i = 0; i < 4; i++) {
            float y = top + (bottom - top) * i / 3;
            canvas.drawLine(left, y, left + width, y, paint);
        }
        if (levels == null || levelCount < 2) return;
        path.reset();
        for (int i = 0; i < levelCount; i++) {
            float x = left + width * i / (levels.length - 1);
            float y = bottom - (bottom - top) * fraction(levels[i]);
            if (i == 0) path.moveTo(x, y);
            else path.lineTo(x, y);
        }
        stroke(theme.accentContentColor(), bold);
        canvas.drawPath(path, paint);
    }

    private void vial(Canvas canvas, float cx, float cy, float length, float thick, double tilt, boolean vertical,
            int soft, int accent, float line) {
        if (length <= thick) return;
        float halfW = (vertical ? thick : length) / 2, halfH = (vertical ? length : thick) / 2;
        rect.set(cx - halfW, cy - halfH, cx + halfW, cy + halfH);
        stroke(soft, line);
        canvas.drawRoundRect(rect, thick / 2, thick / 2, paint);
        float bubble = thick * 0.34f, mark = thick * 0.42f;
        if (vertical) {
            canvas.drawLine(rect.left, cy - mark, rect.right, cy - mark, paint);
            canvas.drawLine(rect.left, cy + mark, rect.right, cy + mark, paint);
        } else {
            canvas.drawLine(cx - mark, rect.top, cx - mark, rect.bottom, paint);
            canvas.drawLine(cx + mark, rect.top, cx + mark, rect.bottom, paint);
        }
        float offset = (float) (Math.max(-1, Math.min(1, tilt / FULL_SCALE)) * (length / 2 - thick / 2));
        fill(accent);
        canvas.drawCircle(vertical ? cx : cx + offset, vertical ? cy - offset : cy, bubble, paint);
    }

    private void tick(Canvas canvas, float cx, float cy, float radius, double degrees, float size, int color, float line) {
        double angle = Math.toRadians(degrees);
        float sin = (float) Math.sin(angle), cos = (float) Math.cos(angle);
        stroke(color, line);
        canvas.drawLine(cx + sin * radius, cy - cos * radius,
                cx + sin * radius * (1 - size), cy - cos * radius * (1 - size), paint);
    }

    private void label(Canvas canvas, float cx, float cy, float radius, double degrees, String text) {
        double angle = Math.toRadians(degrees);
        paint.setStyle(Paint.Style.FILL);
        canvas.drawText(text, (float) (cx + Math.sin(angle) * radius),
                (float) (cy - Math.cos(angle) * radius) - (paint.ascent() + paint.descent()) / 2, paint);
    }

    private void needle(Canvas canvas, float cx, float cy, float length, int direction, int color) {
        path.reset();
        path.moveTo(cx, cy + direction * length);
        path.lineTo(cx - length * 0.12f, cy);
        path.lineTo(cx + length * 0.12f, cy);
        path.close();
        fill(color);
        canvas.drawPath(path, paint);
    }
}
