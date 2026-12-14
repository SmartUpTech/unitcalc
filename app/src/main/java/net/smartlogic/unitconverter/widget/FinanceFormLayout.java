package net.smartlogic.unitconverter.widget;

import android.content.Context;
import android.text.Layout;
import android.text.StaticLayout;
import android.text.TextPaint;
import android.util.AttributeSet;
import android.util.TypedValue;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import net.smartlogic.unitconverter.R;

/**
 * Fixed finance calculator screen: parameters, selector rows and either the result with actions or
 * quick picks, a one-line preview and the shared keypad. Space is reclaimed in fixed steps (spacing,
 * smaller stats, then one-line parameters); it never scrolls. While the
 * keypad is open only the field being typed keeps its slider, and short windows then drop the quick
 * picks and that slider.
 */
public final class FinanceFormLayout extends ViewGroup implements ViewportContent {
    /** Reclaim steps, applied cumulatively. */
    private static final int DENSE = 1, SMALL_STATS = 2, COMPACT_ROWS = 3;

    private boolean fits, wide, showCard, measuring;
    private CharSequence reservedGuidance;
    private int level, inset, gap, column, dividerColor;
    private boolean hideChips, hideSelectors, iconActions;

    public FinanceFormLayout(Context context, AttributeSet attributes) {
        super(context, attributes);
        setWillNotDraw(false);
    }

    private final android.graphics.Paint hairline = new android.graphics.Paint();

    /** The keypad replaces the result card; its status slot then carries the live preview. */
    public void setResultState(boolean showCard, boolean editing, CharSequence completedGuidance) {
        this.showCard = showCard;
        reservedGuidance = completedGuidance;
        View card = findViewById(R.id.emi_summary), guidance = findViewById(R.id.emi_message);
        card.setVisibility(showCard && !editing ? VISIBLE : GONE);
        if (editing && guidance.getVisibility() != VISIBLE) {
            guidance.setVisibility(INVISIBLE);
            ((TextView) guidance).setText("");
        }
        findViewById(R.id.finance_chips).setVisibility(editing ? VISIBLE : GONE);
        requestLayout();
    }

    /** Trying the reclaim steps resizes children; those requests must not schedule another pass. */
    @Override public void requestLayout() {
        if (!measuring) super.requestLayout();
    }

    /** Number of reclaim steps in use; exposed for viewport verification. */
    public int reclaimLevel() { return level; }

    @Override public void setViewportHeight(int height) { }
    @Override public boolean fitsViewport() { return fits; }

    private View parameters() { return findViewById(R.id.finance_parameters); }
    private View selectors() { return findViewById(R.id.finance_selectors); }
    private View chips() { return findViewById(R.id.finance_chips); }
    private View section() { return findViewById(R.id.emi_result_section); }
    private View keys() { return findViewById(R.id.emi_keys); }
    private View actions() { return findViewById(R.id.emi_actions); }

    @Override protected void onMeasure(int widthSpec, int heightSpec) {
        int width = MeasureSpec.getSize(widthSpec), height = MeasureSpec.getSize(heightSpec);
        wide = width >= dim(R.dimen.emi_wide_min_width) && width > height;
        boolean keysOpen = keys().getVisibility() != GONE;
        measuring = true;
        int chosen = -1;
        for (int step = 0; step <= COMPACT_ROWS && chosen < 0; step++) {
            if (required(width, step, keysOpen) <= height) chosen = step;
        }
        fits = chosen >= 0;
        level = fits ? chosen : COMPACT_ROWS;
        required(width, level, keysOpen);
        // Left-out content must also be untouchable and hidden from accessibility services.
        selectors().setVisibility(hideSelectors ? INVISIBLE : VISIBLE);
        if (chips().getVisibility() != GONE) chips().setVisibility(hideChips ? INVISIBLE : VISIBLE);
        // Beside the result there is nothing to act on until there is a result.
        if (iconActions && actions().getVisibility() != GONE) actions().setVisibility(showCard ? VISIBLE : INVISIBLE);
        measuring = false;
        setMeasuredDimension(width, height | (fits ? 0 : MEASURED_STATE_TOO_SMALL));
    }

    /** Applies one reclaim step, measures every child and returns the height that state needs. */
    private int required(int width, int step, boolean keypad) {
        boolean dense = step >= DENSE, compact = step >= DENSE;
        // The step-up amount lives in a selector, so the selectors stay while it is typed.
        View stepAmount = findViewById(R.id.investment_step_value);
        hideChips = keypad && step >= SMALL_STATS;
        hideSelectors = keypad && (stepAmount == null || !stepAmount.isFocused());
        inset = dim(R.dimen.finance_side_margin);
        gap = dim(dense ? R.dimen.converter_compact_row_spacing
                : compact ? R.dimen.converter_small_spacing : R.dimen.converter_spacing);
        int content = Math.min(width - inset * 2, dim(R.dimen.emi_max_content_width) * (wide ? 2 : 1));
        inset = (width - content) / 2;
        column = wide ? (content - gap) / 2 : content;

        LinearLayout parameters = (LinearLayout) parameters();
        int overlap = dim(dense ? R.dimen.finance_row_overlap_dense : R.dimen.finance_row_overlap);
        for (int i = 0; i < parameters.getChildCount(); i++) {
            FinanceParameterView parameter = (FinanceParameterView) parameters.getChildAt(i);
            boolean hidden = keypad && (!parameter.isActive() || step >= COMPACT_ROWS);
            parameter.arrange(!keypad && step >= COMPACT_ROWS, hidden, overlap);
        }
        parameters.forceLayout();
        arrangeSelectors();

        LinearLayout summary = findViewById(R.id.emi_summary);
        summary.setPadding(0, 0, 0, 0);
        int rowGap = dim(dense ? R.dimen.converter_spacing : R.dimen.finance_result_gap);
        for (int i = 1; i < summary.getChildCount(); i++) {
            ((LinearLayout.LayoutParams) summary.getChildAt(i).getLayoutParams()).topMargin = rowGap;
        }
        size(R.id.emi_value, compact ? R.dimen.emi_result_compact_size : R.dimen.emi_result_size);
        for (int id : new int[]{R.id.finance_stat1, R.id.emi_total_interest, R.id.emi_total_payment}) {
            size(id, step >= SMALL_STATS ? R.dimen.tool_result_detail_size : R.dimen.graphy_value_text_size);
        }
        TextView guidance = findViewById(R.id.emi_message);
        ((LinearLayout.LayoutParams) guidance.getLayoutParams()).topMargin = keypad ? 0 : rowGap;
        guidance.setTextSize(TypedValue.COMPLEX_UNIT_PX,
                getResources().getDimension(dense ? R.dimen.h3_5 : R.dimen.graphy_value_text_size));
        int textWidth = Math.max(1, column - guidance.getCompoundPaddingLeft() - guidance.getCompoundPaddingRight());
        int slot = 0;
        if (keypad) {
            TextPaint preview = new TextPaint(guidance.getPaint());
            preview.setTextSize(getResources().getDimension(R.dimen.finance_value_size));
            slot = textHeight(guidance, preview, "0", textWidth);
            // Measure every editing status up front, including translated and scaled wraps.
            for (int message : new int[]{R.string.investment_complete_short, R.string.investment_check_short,
                    R.string.investment_overflow_short, R.string.emi_empty, R.string.emi_loading,
                    R.string.emi_check_short, R.string.emi_rounding_short}) {
                slot = Math.max(slot, textHeight(guidance, guidance.getPaint(), getResources().getText(message), textWidth));
            }
        } else if (reservedGuidance != null) {
            slot = textHeight(guidance, guidance.getPaint(), reservedGuidance, textWidth);
        }
        guidance.setMinHeight(slot);

        int free = MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED);
        int columnSpec = MeasureSpec.makeMeasureSpec(Math.max(0, column), MeasureSpec.EXACTLY);
        iconActions = actions().getTag(R.id.emi_actions) != null;
        arrangeHeading(column);
        parameters.measure(columnSpec, free);
        selectors().forceLayout();
        selectors().measure(columnSpec, free);
        chips().measure(columnSpec, MeasureSpec.makeMeasureSpec(dim(R.dimen.converter_touch_target), MeasureSpec.EXACTLY));
        section().forceLayout();
        section().measure(columnSpec, free);
        actions().measure(iconActions ? free : columnSpec, free);
        View keys = keys();
        keys.measure(columnSpec, free);
        keys.measure(columnSpec, MeasureSpec.makeMeasureSpec(
                Math.max(dim(R.dimen.converter_touch_target) * 4, keys.getMeasuredHeight()), MeasureSpec.EXACTLY));

        int inputs = parameters.getMeasuredHeight()
                + (hideSelectors ? 0 : gap + selectors().getMeasuredHeight());
        int chipRow = hideChips ? 0 : gap + chips().getMeasuredHeight();
        int resultHeight;
        if (keypad) {
            resultHeight = slot;
        } else {
            resultHeight = section().getMeasuredHeight();
            View card = findViewById(R.id.emi_summary);
            if (showCard && card.getVisibility() == GONE) resultHeight += measureCard(card, columnSpec);
        }
        int bottom = keypad ? keys.getMeasuredHeight() : iconActions ? 0 : actions().getMeasuredHeight();
        int result = wide
                ? Math.max(inputs + (keypad ? chipRow : 0), resultHeight + gap + bottom)
                : inputs + (keypad ? chipRow : 0) + gap + resultHeight + gap + bottom;
        return result + gap * 2;
    }

    /** Value on the leading side with room for the actions beside it, or centred above the keypad. */
    private void arrangeHeading(int width) {
        LinearLayout heading = findViewById(R.id.emi_result_heading);
        int reserved = 0;
        if (iconActions) {
            int free = MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED);
            actions().measure(free, free);
            reserved = actions().getMeasuredWidth();
        }
        heading.setPaddingRelative(0, 0, reserved, 0);
        for (int i = 0; i < heading.getChildCount(); i++) {
            ((TextView) heading.getChildAt(i)).setGravity(iconActions
                    ? android.view.Gravity.START : android.view.Gravity.CENTER_HORIZONTAL);
            heading.getChildAt(i).forceLayout();
        }
        heading.forceLayout();
        // A long result shrinks to stay on one line beside the actions.
        TextView value = findViewById(R.id.emi_value);
        float size = value.getTextSize(), minimum = getResources().getDimension(R.dimen.finance_value_size);
        float needed = value.getPaint().measureText(String.valueOf(value.getText()));
        if (needed > width - reserved && needed > 0) {
            value.setTextSize(TypedValue.COMPLEX_UNIT_PX, Math.max(minimum, size * (width - reserved) / needed));
        }
    }

    /** Two borderless selectors share one line between hairlines. */
    private void arrangeSelectors() {
        LinearLayout selectors = (LinearLayout) selectors();
        int color = androidx.core.graphics.ColorUtils.setAlphaComponent(
                net.smartlogic.unitconverter.theme.ThemeManager.get().secondaryContentColor(), 0x2E);
        if (dividerColor != color) {
            dividerColor = color;
            hairline.setColor(color);
            android.graphics.drawable.GradientDrawable line = new android.graphics.drawable.GradientDrawable();
            line.setColor(color);
            line.setSize(dim(R.dimen.converter_divider_height), dim(R.dimen.converter_divider_height));
            selectors.setDividerDrawable(line);
            selectors.setDividerPadding(dim(R.dimen.converter_spacing));
            selectors.setShowDividers(LinearLayout.SHOW_DIVIDER_MIDDLE);
        }
        TextView caption = findViewById(R.id.investment_step_caption), amount = findViewById(R.id.investment_step_value);
        if (caption != null && amount != null) {
            // The amount and its unit sit under the caption inside one touch-target tall tile.
            amount.setPaddingRelative(amount.getPaddingStart(),
                    caption.getLineHeight() + caption.getPaddingTop(), amount.getPaddingEnd(), 0);
            amount.forceLayout();
        }
    }

    @Override protected void onDraw(android.graphics.Canvas canvas) {
        super.onDraw(canvas);
        View selectors = selectors();
        if (selectors.getVisibility() != VISIBLE) return;
        float line = dim(R.dimen.converter_divider_height), half = gap / 2f;
        canvas.drawRect(selectors.getLeft(), selectors.getTop() - half, selectors.getRight(), selectors.getTop() - half + line, hairline);
        canvas.drawRect(selectors.getLeft(), selectors.getBottom() + half, selectors.getRight(), selectors.getBottom() + half + line, hairline);
    }

    private int measureCard(View card, int columnSpec) {
        card.measure(columnSpec, MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED));
        return card.getMeasuredHeight();
    }

    private void size(int id, int dimension) {
        ((TextView) findViewById(id)).setTextSize(TypedValue.COMPLEX_UNIT_PX, getResources().getDimension(dimension));
    }

    private int textHeight(TextView view, TextPaint paint, CharSequence text, int width) {
        return StaticLayout.Builder.obtain(text, 0, text.length(), paint, width)
                .setAlignment(Layout.Alignment.ALIGN_CENTER).setIncludePad(view.getIncludeFontPadding())
                .setLineSpacing(view.getLineSpacingExtra(), view.getLineSpacingMultiplier()).build().getHeight()
                + view.getCompoundPaddingTop() + view.getCompoundPaddingBottom();
    }

    @Override protected void onLayout(boolean changed, int left, int top, int right, int bottomEdge) {
        boolean keypad = keys().getVisibility() != GONE;
        View parameters = parameters(), selectors = selectors(), chips = chips(), section = section();
        View bottom = keypad ? keys() : actions();
        int y = gap;
        place(parameters, inset, y);
        y += parameters.getMeasuredHeight();
        // Hidden children are still laid out, so their later layout requests keep reaching this view.
        place(selectors, inset, hideSelectors ? 0 : y + gap);
        if (!hideSelectors) y += gap + selectors.getMeasuredHeight();
        place(chips, inset, hideChips ? 0 : y + gap);
        if (!hideChips && chips.getVisibility() != GONE) y += gap + chips.getMeasuredHeight();
        int bottomTop = getMeasuredHeight() - gap - bottom.getMeasuredHeight();
        if (keypad || !iconActions) place(bottom, wide ? inset + column + gap : inset, bottomTop);
        boolean overlay = iconActions && !keypad;
        int sectionTop = wide ? gap : y + gap;
        int end = overlay ? getMeasuredHeight() - gap : bottomTop - gap;
        int free = end - sectionTop - section.getMeasuredHeight();
        int sectionY = sectionTop + Math.max(0, free / 2);
        int sectionX = wide ? inset + column + gap : inset;
        place(section, sectionX, sectionY);
        if (overlay) {
            View card = findViewById(R.id.emi_summary), heading = findViewById(R.id.emi_result_heading);
            int headingTop = sectionY + card.getTop() + heading.getTop();
            place(bottom, sectionX + column - bottom.getMeasuredWidth(),
                    headingTop + (heading.getMeasuredHeight() - bottom.getMeasuredHeight()) / 2);
        }
    }

    private void place(View view, int x, int y) {
        if (view.getVisibility() == GONE) return;
        if (getLayoutDirection() == LAYOUT_DIRECTION_RTL) x = getMeasuredWidth() - x - view.getMeasuredWidth();
        view.layout(x, y, x + view.getMeasuredWidth(), y + view.getMeasuredHeight());
    }

    private int dim(int id) { return getResources().getDimensionPixelSize(id); }
    @Override protected LayoutParams generateDefaultLayoutParams() { return new LayoutParams(-1, -2); }
    @Override public LayoutParams generateLayoutParams(AttributeSet attributes) { return new LayoutParams(getContext(), attributes); }
}
