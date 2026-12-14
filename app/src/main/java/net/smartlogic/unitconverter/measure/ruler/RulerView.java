package net.smartlogic.unitconverter.measure.ruler;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.View;

import net.smartlogic.unitconverter.R;
import net.smartlogic.unitconverter.theme.CalculatorTheme;
import net.smartlogic.unitconverter.theme.ThemeManager;

/** Inch scale on the left, centimetre scale on the right and two draggable span handles. */
public final class RulerView extends View {
    public interface Listener {
        void onSpanChanged();
    }

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final float handleRadius;
    private float mmPerPixel = .06f;
    private float first = -1;
    private float second = -1;
    private int dragging = -1;
    private boolean locked;
    private String top = "";
    private String bottom = "";
    private Listener listener;

    public RulerView(Context context, AttributeSet attrs) {
        super(context, attrs);
        paint.setTextSize(getResources().getDimension(R.dimen.converter_label_text_size));
        handleRadius = getResources().getDimension(R.dimen.measure_ruler_handle);
        paint.setTypeface(androidx.core.content.res.ResourcesCompat.getFont(context, R.font.app_text));
    }

    public void setListener(Listener listener) { this.listener = listener; }

    public void setPitch(float mmPerPixel) {
        this.mmPerPixel = mmPerPixel;
        invalidate();
    }

    public void setLocked(boolean locked) { this.locked = locked; }

    public void setReadout(String top, String bottom) {
        this.top = top;
        this.bottom = bottom;
        setContentDescription(top + ", " + bottom);
        invalidate();
    }

    /** Positions of the two handles in pixels from the top. */
    public int[] span() {
        return new int[]{Math.round(first), Math.round(second)};
    }

    public void setSpan(int a, int b) {
        first = a;
        second = b;
        invalidate();
        if (listener != null) listener.onSpanChanged();
    }

    public void resetSpan() {
        setSpan(Math.round(getHeight() * .15f), Math.round(getHeight() * .75f));
    }

    @Override protected void onSizeChanged(int w, int h, int oldW, int oldH) {
        super.onSizeChanged(w, h, oldW, oldH);
        if (first < 0 || second > h || first > h) post(this::resetSpan);
    }

    @Override public boolean onTouchEvent(MotionEvent event) {
        if (locked) return false;
        float y = Math.max(0, Math.min(getHeight(), event.getY()));
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                dragging = Math.abs(y - first) <= Math.abs(y - second) ? 0 : 1;
                getParent().requestDisallowInterceptTouchEvent(true);
                // Fall through so a tap moves the nearer handle.
            case MotionEvent.ACTION_MOVE:
                if (dragging == 0) first = y;
                else if (dragging == 1) second = y;
                invalidate();
                if (listener != null) listener.onSpanChanged();
                return true;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                dragging = -1;
                performClick();
                return true;
            default:
                return false;
        }
    }

    @Override public boolean performClick() {
        return super.performClick();
    }

    @Override protected void onDraw(Canvas canvas) {
        CalculatorTheme theme = ThemeManager.get();
        float width = getWidth();
        float unit = getResources().getDisplayMetrics().density;
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(theme.secondaryContentColor());
        paint.setAlpha(0x22);
        canvas.drawRect(0, Math.min(first, second), width, Math.max(first, second), paint);
        paint.setColor(theme.primaryContentColor());
        paint.setStrokeWidth(unit);
        float text = paint.getTextSize();

        float pixelsPerMm = 1f / mmPerPixel;
        paint.setTextAlign(Paint.Align.RIGHT);
        for (int mm = 0; mm * pixelsPerMm <= getHeight(); mm++) {
            float y = mm * pixelsPerMm;
            float length = (mm % 10 == 0 ? 28 : mm % 5 == 0 ? 20 : 12) * unit;
            canvas.drawLine(width - length, y, width, y, paint);
            if (mm % 10 == 0 && mm > 0) canvas.drawText(String.valueOf(mm / 10), width - length - 4 * unit,
                    y + text / 3, paint);
        }
        float pixelsPerSixteenth = 25.4f / 16f * pixelsPerMm;
        paint.setTextAlign(Paint.Align.LEFT);
        for (int i = 0; i * pixelsPerSixteenth <= getHeight(); i++) {
            float y = i * pixelsPerSixteenth;
            float length = (i % 16 == 0 ? 28 : i % 8 == 0 ? 22 : i % 4 == 0 ? 17 : i % 2 == 0 ? 12 : 8) * unit;
            canvas.drawLine(0, y, length, y, paint);
            if (i % 16 == 0 && i > 0) canvas.drawText(String.valueOf(i / 16), length + 4 * unit, y + text / 3, paint);
        }

        paint.setStrokeWidth(2 * unit);
        paint.setColor(theme.accentContentColor());
        for (float y : new float[]{first, second}) {
            canvas.drawLine(0, y, width, y, paint);
            canvas.drawCircle(width / 2, y, handleRadius, paint);
        }
        paint.setColor(theme.primaryContentColor());
        paint.setTextAlign(Paint.Align.CENTER);
        float middle = (first + second) / 2;
        float size = paint.getTextSize();
        paint.setTextSize(size * 1.8f);
        canvas.drawText(top, width / 2, middle - size * .3f, paint);
        canvas.drawText(bottom, width / 2, middle + size * 1.8f, paint);
        paint.setTextSize(size);
    }
}
