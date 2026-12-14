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
 * Fixed finance calculator screen: parameters, selector tiles and either the result with actions or
 * quick picks, a one-line preview and the shared keypad. Space is reclaimed in fixed steps (slider
 * captions, spacing, the stat strip, then compact parameter rows); it never scrolls. Short windows
 * also leave out secondary content while the keypad is open: quick picks, then the selector tiles.
 */
public final class FinanceFormLayout extends ViewGroup implements ViewportContent {
    /** Reclaim steps, applied cumulatively. */
    private static final int NO_CAPTIONS = 1, COMPACT = 2, DENSE = 3, COMPACT_ROWS = 4, LAST = 5,
            NO_CHIPS = 6, NO_SELECTORS = 7;

    private boolean fits, wide, editing, showCard;
    private CharSequence reservedGuidance;
    private int level, inset, gap, column;
    private boolean hideChips, hideSelectors, hidePreview, stepFocused;

    public FinanceFormLayout(Context context, AttributeSet attributes) { super(context, attributes); }

    /** The keypad replaces the result card; its status slot then carries the live preview. */
    public void setResultState(boolean showCard, boolean editing, CharSequence completedGuidance) {
        this.editing = editing;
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

    /** Which secondary content fits depends on whether the step-up amount is being typed. */
    @Override public void requestChildFocus(View child, View focused) {
        super.requestChildFocus(child, focused);
        if ((focused.getId() == R.id.investment_step_value) != stepFocused) requestLayout();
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
        // Choose the keypad arrangement first so opening the keypad does not move the inputs.
        int chosen = -1;
        for (int step = 0; step <= NO_SELECTORS && chosen < 0; step++) {
            if (required(width, step, true) <= height) chosen = step;
        }
        fits = !keysOpen || chosen >= 0;
        if (!keysOpen) {
            int idle = -1;
            for (int step = Math.max(0, chosen); step <= NO_SELECTORS && idle < 0; step++) {
                if (required(width, step, false) <= height) idle = step;
            }
            fits = idle >= 0;
            chosen = idle;
        }
        level = chosen < 0 ? NO_SELECTORS : chosen;
        required(width, level, keysOpen);
        // Left-out content must also be untouchable and hidden from accessibility services.
        selectors().setVisibility(hideSelectors ? INVISIBLE : VISIBLE);
        section().setVisibility(hidePreview ? INVISIBLE : VISIBLE);
        if (chips().getVisibility() != GONE) chips().setVisibility(hideChips ? INVISIBLE : VISIBLE);
        setMeasuredDimension(width, height | (fits ? 0 : MEASURED_STATE_TOO_SMALL));
    }

    /** Applies one reclaim step, measures every child and returns the height that state needs. */
    private int required(int width, int step, boolean keypad) {
        boolean dense = step == DENSE || step >= LAST, compact = step >= COMPACT;
        // The step-up amount lives in a selector tile, so while it is typed the preview goes instead.
        View stepAmount = findViewById(R.id.investment_step_value);
        stepFocused = stepAmount != null && stepAmount.isFocused();
        hideChips = keypad && step >= NO_CHIPS;
        hideSelectors = keypad && step >= NO_SELECTORS && !stepFocused;
        hidePreview = keypad && step >= NO_SELECTORS && stepFocused;
        inset = dim(dense ? R.dimen.converter_compact_row_spacing : R.dimen.converter_spacing);
        gap = dim(dense ? R.dimen.converter_compact_row_spacing
                : compact ? R.dimen.converter_small_spacing : R.dimen.converter_spacing);
        int content = Math.min(width - inset * 2, dim(R.dimen.emi_max_content_width) * (wide ? 2 : 1));
        inset = (width - content) / 2;
        column = wide ? (content - gap) / 2 : content;

        LinearLayout parameters = (LinearLayout) parameters();
        for (int i = 0; i < parameters.getChildCount(); i++) {
            FinanceParameterView parameter = (FinanceParameterView) parameters.getChildAt(i);
            parameter.setCompact(step >= COMPACT_ROWS);
            parameter.slider().setCaptionsVisible(step < NO_CAPTIONS);
            parameter.forceLayout();
        }
        parameters.forceLayout();

        // The step-up amount sits under its caption inside one touch-target tall tile.
        TextView caption = findViewById(R.id.investment_step_caption), amount = findViewById(R.id.investment_step_value);
        if (caption != null) {
            amount.setPaddingRelative(amount.getPaddingStart(), caption.getLineHeight(), amount.getPaddingEnd(), 0);
        }

        LinearLayout summary = findViewById(R.id.emi_summary);
        int padding = dim(dense ? R.dimen.converter_compact_row_spacing
                : compact ? R.dimen.converter_spacing : R.dimen.graphy_spacing_md);
        summary.setPadding(padding, padding, padding, padding);
        int rowGap = dim(dense ? R.dimen.converter_compact_row_spacing : R.dimen.converter_spacing);
        for (int i = 1; i < summary.getChildCount(); i++) {
            ((LinearLayout.LayoutParams) summary.getChildAt(i).getLayoutParams()).topMargin = rowGap;
        }
        size(R.id.emi_value, compact ? R.dimen.emi_result_compact_size : R.dimen.emi_result_size);
        for (int id : new int[]{R.id.finance_stat1, R.id.emi_total_interest, R.id.emi_total_payment}) {
            size(id, dense ? R.dimen.tool_result_detail_size : R.dimen.graphy_value_text_size);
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
        parameters.measure(columnSpec, free);
        selectors().measure(columnSpec, free);
        chips().measure(columnSpec, MeasureSpec.makeMeasureSpec(dim(R.dimen.converter_touch_target), MeasureSpec.EXACTLY));
        section().forceLayout();
        section().measure(columnSpec, free);
        actions().measure(columnSpec, free);
        View keys = keys();
        keys.measure(columnSpec, free);
        keys.measure(columnSpec, MeasureSpec.makeMeasureSpec(
                Math.max(dim(R.dimen.converter_touch_target) * 4, keys.getMeasuredHeight()), MeasureSpec.EXACTLY));

        int inputs = parameters.getMeasuredHeight()
                + (hideSelectors ? 0 : gap + selectors().getMeasuredHeight());
        int chipRow = hideChips ? 0 : gap + chips().getMeasuredHeight();
        int resultHeight;
        if (keypad) {
            resultHeight = hidePreview ? 0 : slot;
        } else {
            resultHeight = section().getMeasuredHeight();
            View card = findViewById(R.id.emi_summary);
            if (showCard && card.getVisibility() == GONE) resultHeight += measureCard(card, columnSpec);
        }
        int bottom = keypad ? keys.getMeasuredHeight() : actions().getMeasuredHeight();
        int result = wide
                ? Math.max(inputs + (keypad ? chipRow : 0), resultHeight + gap + bottom)
                : inputs + (keypad ? chipRow : 0) + gap + resultHeight + gap + bottom;
        return result + gap * 2;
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
        y += parameters.getMeasuredHeight() + gap;
        if (hideSelectors) {
            y -= gap;
        } else {
            place(selectors, inset, y);
            y += selectors.getMeasuredHeight();
        }
        if (!hideChips && chips.getVisibility() != GONE) {
            y += gap;
            place(chips, inset, y);
            y += chips.getMeasuredHeight();
        }
        int bottomTop = getMeasuredHeight() - gap - bottom.getMeasuredHeight();
        place(bottom, wide ? inset + column + gap : inset, bottomTop);
        int sectionTop = wide ? gap : y + gap;
        int free = bottomTop - gap - sectionTop - section.getMeasuredHeight();
        if (!hidePreview) place(section, wide ? inset + column + gap : inset, sectionTop + Math.max(0, free / 2));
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
