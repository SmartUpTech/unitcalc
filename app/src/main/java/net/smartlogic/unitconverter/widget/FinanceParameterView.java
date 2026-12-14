package net.smartlogic.unitconverter.widget;

import android.content.Context;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.util.AttributeSet;
import android.util.TypedValue;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.core.graphics.ColorUtils;

import net.smartlogic.unitconverter.R;
import net.smartlogic.unitconverter.theme.CalculatorTheme;
import net.smartlogic.unitconverter.theme.ThemeApplier;
import net.smartlogic.unitconverter.theme.ThemeManager;

/**
 * One input: label, outlined value box and slider, always in that child order. Short windows use the
 * compact arrangement with all three on one line.
 */
public final class FinanceParameterView extends ViewGroup {
    private boolean compact, active;

    public FinanceParameterView(Context context, AttributeSet attributes) {
        super(context, attributes);
        // The slider halo grows past its row while dragging.
        setClipChildren(false);
    }

    public TextView label() { return (TextView) getChildAt(0); }
    public ViewGroup box() { return (ViewGroup) getChildAt(1); }
    public ParameterSlider slider() { return (ParameterSlider) getChildAt(2); }

    public void setCompact(boolean value) {
        if (compact == value) return;
        compact = value;
        requestLayout();
    }

    /** Accent outline for the field being typed into or dragged. */
    public void setActive(boolean value) {
        if (active == value) return;
        active = value;
        refreshTheme();
    }
    public boolean isActive() { return active; }

    public void refreshTheme() {
        CalculatorTheme theme = ThemeManager.get();
        GradientDrawable outline = ThemeApplier.roundedFill(Color.TRANSPARENT,
                getResources().getDimension(R.dimen.converter_selector_radius));
        outline.setStroke(getResources().getDimensionPixelSize(active ? R.dimen.finance_active_outline
                        : R.dimen.converter_divider_height),
                active ? theme.accentContentColor() : ColorUtils.setAlphaComponent(theme.secondaryContentColor(), 0x99));
        ViewGroup box = box();
        int start = box.getPaddingStart(), end = box.getPaddingEnd();
        // The inset keeps neighbouring outlines apart while the box stays a full touch target.
        box.setBackground(new android.graphics.drawable.InsetDrawable(outline, 0,
                getResources().getDimensionPixelSize(R.dimen.converter_compact_row_spacing), 0,
                getResources().getDimensionPixelSize(R.dimen.converter_compact_row_spacing)));
        box.setPaddingRelative(start, 0, end, 0);
        label().setTextColor(theme.primaryContentColor());
        slider().invalidate();
    }

    @Override protected void onFinishInflate() {
        super.onFinishInflate();
        refreshTheme();
    }

    private int boxWidth(int width) { return Math.round(width * (compact ? 0.36f : 0.5f)); }
    private int labelWidth(int width) { return compact ? Math.round(width * 0.24f) : width - boxWidth(width) - gap(); }
    private int gap() { return getResources().getDimensionPixelSize(R.dimen.converter_spacing); }

    @Override protected void onMeasure(int widthSpec, int heightSpec) {
        int width = MeasureSpec.getSize(widthSpec), boxWidth = boxWidth(width), labelWidth = Math.max(0, labelWidth(width));
        int free = MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED);
        label().setTextSize(TypedValue.COMPLEX_UNIT_PX, getResources().getDimension(compact
                ? R.dimen.graphy_label_text_size : R.dimen.graphy_value_text_size));
        box().measure(MeasureSpec.makeMeasureSpec(boxWidth, MeasureSpec.EXACTLY), free);
        label().measure(MeasureSpec.makeMeasureSpec(labelWidth, MeasureSpec.EXACTLY), free);
        int sliderWidth = compact ? Math.max(0, width - boxWidth - labelWidth - gap()) : width;
        slider().measure(MeasureSpec.makeMeasureSpec(sliderWidth, MeasureSpec.EXACTLY), free);
        int row = Math.max(box().getMeasuredHeight(), label().getMeasuredHeight());
        setMeasuredDimension(width, compact ? Math.max(row, slider().getMeasuredHeight())
                : row + slider().getMeasuredHeight());
    }

    @Override protected void onLayout(boolean changed, int left, int top, int right, int bottom) {
        if (compact) {
            // One line per input: label, slider, value box.
            place(label(), 0, (getMeasuredHeight() - label().getMeasuredHeight()) / 2);
            place(slider(), label().getMeasuredWidth(), (getMeasuredHeight() - slider().getMeasuredHeight()) / 2);
            place(box(), getMeasuredWidth() - box().getMeasuredWidth(), (getMeasuredHeight() - box().getMeasuredHeight()) / 2);
            return;
        }
        int row = Math.max(box().getMeasuredHeight(), label().getMeasuredHeight());
        place(label(), 0, (row - label().getMeasuredHeight()) / 2);
        place(box(), getMeasuredWidth() - box().getMeasuredWidth(), (row - box().getMeasuredHeight()) / 2);
        place(slider(), 0, row);
    }

    private void place(View view, int x, int y) {
        if (getLayoutDirection() == LAYOUT_DIRECTION_RTL) x = getMeasuredWidth() - x - view.getMeasuredWidth();
        view.layout(x, y, x + view.getMeasuredWidth(), y + view.getMeasuredHeight());
    }
}
