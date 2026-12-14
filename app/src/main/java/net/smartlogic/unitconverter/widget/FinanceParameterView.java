package net.smartlogic.unitconverter.widget;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.util.AttributeSet;
import android.util.TypedValue;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.core.graphics.ColorUtils;

import net.smartlogic.unitconverter.R;
import net.smartlogic.unitconverter.theme.CalculatorTheme;
import net.smartlogic.unitconverter.theme.ThemeManager;

/**
 * One input: label, value and slider, always in that child order. The label and value share a line
 * above the slider; short windows put all three on one line.
 */
public final class FinanceParameterView extends ViewGroup {
    private final Paint tint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private boolean compact, active, sliderHidden;
    private int overlap;

    public FinanceParameterView(Context context, AttributeSet attributes) {
        super(context, attributes);
        // The value bubble and pressed knob may reach past the row.
        setClipChildren(false);
        setWillNotDraw(false);
    }

    public TextView label() { return (TextView) getChildAt(0); }
    public ViewGroup box() { return (ViewGroup) getChildAt(1); }
    public ParameterSlider slider() { return (ParameterSlider) getChildAt(2); }

    /** Applied by the form while it measures, so no new layout request is made. */
    void arrange(boolean compact, boolean sliderHidden, int overlap) {
        this.compact = compact;
        this.sliderHidden = sliderHidden;
        this.overlap = overlap;
        slider().setVisibility(sliderHidden ? INVISIBLE : VISIBLE);
        forceLayout();
    }

    /** Tints the line of the field being typed into or dragged. */
    public void setActive(boolean value) {
        if (active == value) return;
        active = value;
        invalidate();
    }
    public boolean isActive() { return active; }

    public void refreshTheme() {
        CalculatorTheme theme = ThemeManager.get();
        label().setTextColor(theme.secondaryContentColor());
        slider().invalidate();
        invalidate();
    }

    @Override protected void onFinishInflate() {
        super.onFinishInflate();
        refreshTheme();
    }

    private int gap() { return dim(R.dimen.converter_spacing); }
    private int dim(int id) { return getResources().getDimensionPixelSize(id); }

    /** The value hugs its text: prefix, digits and suffix. */
    private int boxWidth(int width) {
        // Compact rows keep a fixed column so the sliders stay aligned.
        if (compact) return Math.round(width * 0.36f);
        ViewGroup box = box();
        int free = MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED);
        int wanted = box.getPaddingLeft() + box.getPaddingRight();
        for (int i = 0; i < box.getChildCount(); i++) {
            View child = box.getChildAt(i);
            if (child.getVisibility() == GONE) continue;
            if (child instanceof AutoSizeEditText) wanted += ((AutoSizeEditText) child).preferredWidth();
            else {
                child.measure(free, free);
                wanted += child.getMeasuredWidth();
            }
        }
        return Math.max(dim(R.dimen.converter_touch_target) * 2, Math.min(Math.round(width * 0.64f), wanted));
    }

    @Override protected void onMeasure(int widthSpec, int heightSpec) {
        int width = MeasureSpec.getSize(widthSpec), boxWidth = boxWidth(width);
        int labelWidth = Math.max(0, compact ? Math.round(width * 0.26f) : width - boxWidth - gap());
        int free = MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED);
        label().setTextSize(TypedValue.COMPLEX_UNIT_PX, getResources().getDimension(compact
                ? R.dimen.graphy_label_text_size : R.dimen.graphy_value_text_size));
        box().forceLayout();
        box().measure(MeasureSpec.makeMeasureSpec(boxWidth, MeasureSpec.EXACTLY), free);
        label().measure(MeasureSpec.makeMeasureSpec(labelWidth, MeasureSpec.EXACTLY), free);
        int sliderWidth = compact ? Math.max(0, width - boxWidth - labelWidth) : width;
        slider().measure(MeasureSpec.makeMeasureSpec(sliderWidth, MeasureSpec.EXACTLY), free);
        int row = Math.max(box().getMeasuredHeight(), label().getMeasuredHeight());
        int height = compact ? Math.max(row, slider().getMeasuredHeight())
                : sliderHidden ? row : row + slider().getMeasuredHeight() - overlap;
        setMeasuredDimension(width, height);
    }

    @Override protected void onLayout(boolean changed, int left, int top, int right, int bottom) {
        if (compact) {
            // One line per input: label, slider, value.
            place(label(), 0, (getMeasuredHeight() - label().getMeasuredHeight()) / 2);
            place(slider(), label().getMeasuredWidth(), (getMeasuredHeight() - slider().getMeasuredHeight()) / 2);
            place(box(), getMeasuredWidth() - box().getMeasuredWidth(), (getMeasuredHeight() - box().getMeasuredHeight()) / 2);
            slider().setGrabTop(0);
            return;
        }
        int row = Math.max(box().getMeasuredHeight(), label().getMeasuredHeight());
        place(label(), 0, (row - label().getMeasuredHeight()) / 2);
        place(box(), getMeasuredWidth() - box().getMeasuredWidth(), (row - box().getMeasuredHeight()) / 2);
        place(slider(), 0, sliderHidden ? 0 : row - overlap);
        // The slider overlaps the value line; taps above the track still open the keypad.
        slider().setGrabTop(Math.max(0, overlap - dim(R.dimen.converter_small_spacing)));
    }

    @Override protected void onDraw(@NonNull Canvas canvas) {
        super.onDraw(canvas);
        if (!active) return;
        CalculatorTheme theme = ThemeManager.get();
        tint.setColor(ColorUtils.setAlphaComponent(theme.accentContentColor(), 0x14));
        int row = compact ? getHeight() : Math.max(box().getHeight(), label().getHeight());
        float radius = getResources().getDimension(R.dimen.finance_active_radius);
        canvas.drawRoundRect(0, 0, getWidth(), row, radius, radius, tint);
    }

    private void place(View view, int x, int y) {
        if (getLayoutDirection() == LAYOUT_DIRECTION_RTL) x = getMeasuredWidth() - x - view.getMeasuredWidth();
        view.layout(x, y, x + view.getMeasuredWidth(), y + view.getMeasuredHeight());
    }
}
