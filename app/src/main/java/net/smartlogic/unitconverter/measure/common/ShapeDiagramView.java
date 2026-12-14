package net.smartlogic.unitconverter.measure.common;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.util.AttributeSet;
import android.view.View;

import net.smartlogic.unitconverter.R;
import net.smartlogic.unitconverter.theme.CalculatorTheme;
import net.smartlogic.unitconverter.theme.ThemeManager;

/** Decorative right triangle or circle drawn with theme colours. */
public final class ShapeDiagramView extends View {
    public enum Kind { TRIANGLE, CIRCLE }

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private Kind kind = Kind.CIRCLE;
    private String[] labels = {};

    public ShapeDiagramView(Context context, AttributeSet attrs) {
        super(context, attrs);
        paint.setTextSize(getResources().getDimension(R.dimen.converter_label_text_size));
        paint.setStrokeWidth(getResources().getDimension(R.dimen.measure_diagram_stroke));
        paint.setTextAlign(Paint.Align.CENTER);
        paint.setTypeface(androidx.core.content.res.ResourcesCompat.getFont(context, R.font.app_text));
    }

    /** Triangle labels: a, b, c. Circle labels: r. */
    public void show(Kind kind, String... labels) {
        this.kind = kind;
        this.labels = labels;
        invalidate();
    }

    @Override protected void onMeasure(int widthSpec, int heightSpec) {
        setMeasuredDimension(MeasureSpec.getSize(widthSpec),
                getResources().getDimensionPixelSize(R.dimen.measure_diagram_height));
    }

    @Override protected void onDraw(Canvas canvas) {
        CalculatorTheme theme = ThemeManager.get();
        float text = paint.getTextSize();
        float cx = getWidth() / 2f;
        if (kind == Kind.CIRCLE) {
            float radius = getHeight() / 2f - paint.getStrokeWidth() * 2;
            float cy = getHeight() / 2f;
            outline(theme);
            canvas.drawCircle(cx, cy, radius, paint);
            canvas.drawLine(cx, cy, cx + radius, cy, paint);
            fill(theme);
            canvas.drawCircle(cx, cy, paint.getStrokeWidth() * 2, paint);
            label(canvas, 0, cx + radius / 2, cy - text / 2);
        } else {
            float height = getHeight() - text * 1.5f;
            float base = Math.min(getWidth() * .5f, height * 2f);
            float left = cx - base / 2;
            float top = paint.getStrokeWidth();
            Path path = new Path();
            path.moveTo(left, top);
            path.lineTo(left, height);
            path.lineTo(left + base, height);
            path.close();
            outline(theme);
            canvas.drawPath(path, paint);
            float corner = text * .7f;
            canvas.drawRect(left, height - corner, left + corner, height, paint);
            fill(theme);
            label(canvas, 0, cx, height + text * 1.2f);
            label(canvas, 1, left - text, height / 2 + text / 2);
            label(canvas, 2, cx + text, height / 2 - text / 2);
        }
    }

    private void outline(CalculatorTheme theme) {
        paint.setStyle(Paint.Style.STROKE);
        paint.setColor(theme.secondaryContentColor());
    }

    private void fill(CalculatorTheme theme) {
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(theme.primaryContentColor());
    }

    private void label(Canvas canvas, int index, float x, float y) {
        if (index < labels.length) canvas.drawText(labels[index], x, y, paint);
    }
}
