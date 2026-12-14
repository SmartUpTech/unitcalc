package net.smartlogic.unitconverter.widget;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.view.View;

import androidx.annotation.NonNull;

import net.smartlogic.unitconverter.R;
import net.smartlogic.unitconverter.theme.ThemeManager;

/** Slim two-part split: accent versus secondary ink. The stat strip carries the textual values. */
public final class ProportionBar extends View {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private float fraction = 1f;

    public ProportionBar(Context context, AttributeSet attributes) {
        super(context, attributes);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
    }

    /** Share of the whole held by the first (accent) part. */
    public void setFraction(float value) {
        fraction = Float.isNaN(value) ? 1f : Math.max(0, Math.min(1, value));
        invalidate();
    }
    public float fraction() { return fraction; }

    @Override protected void onMeasure(int widthSpec, int heightSpec) {
        setMeasuredDimension(MeasureSpec.getSize(widthSpec),
                resolveSize(getResources().getDimensionPixelSize(R.dimen.finance_proportion_height), heightSpec));
    }

    @Override protected void onDraw(@NonNull Canvas canvas) {
        float width = getWidth(), height = getHeight(), radius = height / 2f;
        float gap = fraction > 0 && fraction < 1 ? getResources().getDimension(R.dimen.converter_compact_row_spacing) : 0;
        float split = (width - gap) * fraction;
        if (getLayoutDirection() == LAYOUT_DIRECTION_RTL) canvas.scale(-1, 1, width / 2f, 0);
        Path rounded = new Path();
        rounded.addRoundRect(new RectF(0, 0, width, height), radius, radius, Path.Direction.CW);
        canvas.clipPath(rounded);
        paint.setColor(ThemeManager.get().accentContentColor());
        canvas.drawRect(0, 0, split, height, paint);
        paint.setColor(ThemeManager.get().secondaryContentColor());
        canvas.drawRect(split + gap, 0, width, height, paint);
    }
}
