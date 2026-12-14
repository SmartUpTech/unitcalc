package net.smartlogic.unitconverter.calculator.finance.common;

import android.content.Context;
import android.graphics.drawable.InsetDrawable;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.style.AbsoluteSizeSpan;
import android.text.style.ForegroundColorSpan;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.google.android.material.button.MaterialButton;

import net.smartlogic.unitconverter.R;
import net.smartlogic.unitconverter.helper.InteractionFeedbackManager;
import net.smartlogic.unitconverter.theme.CalculatorTheme;
import net.smartlogic.unitconverter.theme.ThemeApplier;
import net.smartlogic.unitconverter.theme.ThemeManager;
import net.smartlogic.unitconverter.widget.FinanceParameterView;
import net.smartlogic.unitconverter.widget.ParameterSlider;
import net.smartlogic.unitconverter.widget.ProportionBar;
import net.smartlogic.unitconverter.widget.SliderScale;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import java.util.function.IntConsumer;

/**
 * View behavior shared by the four finance calculators: slider and value box sync, quick picks,
 * selector tiles, the stat strip, the live preview and the finance keypad. Holds no calculation state.
 */
public final class FinanceForm {
    /** Presentation of one input. {@code display} labels a value in captions, chips and the bubble. */
    public record Field(CharSequence label, String prefix, String suffix, SliderScale scale, List<BigDecimal> chips,
                        Function<BigDecimal, String> caption, Function<BigDecimal, String> display) { }

    /** A value chosen with a slider or quick pick. */
    public interface Listener {
        void onValue(int index, BigDecimal value);
        default void onTracking(int index, boolean tracking) { }
    }

    private static final int[] PARAMETERS = {R.id.finance_amount, R.id.finance_rate, R.id.finance_tenure};
    private final View page;
    private final EditText[] editors;
    private final Listener listener;
    private final Field[] fields = new Field[4];
    private int focus;
    private boolean keysOpen;

    /** Editors are amount, rate, tenure and optionally a fourth value without a slider. */
    public FinanceForm(View page, EditText[] editors, Listener listener) {
        this.page = page;
        this.editors = editors;
        this.listener = listener;
        for (int i = 0; i < PARAMETERS.length; i++) {
            int index = i;
            FinanceParameterView parameter = parameter(i);
            parameter.box().setOnClickListener(v -> editors[index].performClick());
            parameter.slider().setListener(new ParameterSlider.Listener() {
                @Override public void onValue(BigDecimal value) { listener.onValue(index, value); }
                @Override public void onTracking(boolean tracking) {
                    refreshActive();
                    listener.onTracking(index, tracking);
                }
            });
        }
    }

    public FinanceParameterView parameter(int index) { return page.findViewById(PARAMETERS[index]); }
    public Field field(int index) { return fields[index]; }

    public void configure(int index, Field field) {
        fields[index] = field;
        if (index >= PARAMETERS.length) return;
        FinanceParameterView parameter = parameter(index);
        parameter.label().setText(field.label());
        affix((TextView) parameter.box().getChildAt(0), field.prefix());
        affix((TextView) parameter.box().getChildAt(2), field.suffix());
        ParameterSlider slider = parameter.slider();
        slider.setContentDescription(field.label());
        slider.setScale(field.scale());
        sync(index);
    }

    private void affix(TextView view, String text) {
        view.setText(text);
        view.setVisibility(text.isEmpty() ? View.GONE : View.VISIBLE);
    }

    public static BigDecimal parse(CharSequence text) {
        try { return new BigDecimal(text.toString()); } catch (NumberFormatException incomplete) { return null; }
    }

    /** Value box to slider. Out-of-range values stay as typed; only the thumb pins. */
    public void sync(int index) {
        if (index >= PARAMETERS.length || fields[index] == null) return;
        if (editors[index] instanceof net.smartlogic.unitconverter.widget.AutoSizeEditText) {
            ((net.smartlogic.unitconverter.widget.AutoSizeEditText) editors[index]).setGrouped();
        }
        BigDecimal value = parse(editors[index].getText());
        parameter(index).slider().setValue(value,
                value == null ? page.getResources().getString(R.string.emi_no_result) : fields[index].display().apply(value));
    }

    public boolean isTracking() {
        for (int i = 0; i < PARAMETERS.length; i++) if (parameter(i).slider().isTracking()) return true;
        return false;
    }

    public void showState(boolean keysOpen, int focus) {
        this.keysOpen = keysOpen;
        this.focus = focus;
        refreshActive();
        refreshChips();
        // The active field's slider and the selectors shown depend on focus.
        page.findViewById(R.id.emi_layout).requestLayout();
    }

    private void refreshActive() {
        for (int i = 0; i < PARAMETERS.length; i++) {
            parameter(i).setActive(keysOpen && focus == i || parameter(i).slider().isTracking());
        }
    }

    /** Only the active field's quick picks, as one row of pills. */
    public void refreshChips() {
        LinearLayout row = page.findViewById(R.id.finance_chips);
        Field field = focus >= 0 && focus < fields.length ? fields[focus] : null;
        List<BigDecimal> values = field == null || !keysOpen ? new ArrayList<>() : field.chips();
        CalculatorTheme theme = ThemeManager.get();
        BigDecimal current = field == null ? null : parse(editors[focus].getText());
        while (row.getChildCount() > values.size()) row.removeViewAt(row.getChildCount() - 1);
        while (row.getChildCount() < values.size()) row.addView(chip(row.getContext()));
        int height = page.getResources().getDimensionPixelSize(R.dimen.converter_touch_target);
        int inset = (height - page.getResources().getDimensionPixelSize(R.dimen.finance_chip_height)) / 2;
        for (int i = 0; i < values.size(); i++) {
            TextView chip = (TextView) row.getChildAt(i);
            BigDecimal value = values.get(i);
            boolean selected = current != null && current.compareTo(value) == 0;
            chip.setText(field.caption().apply(value));
            chip.setSelected(selected);
            chip.setContentDescription(field.label() + " " + chip.getText());
            chip.setTextColor(selected ? theme.onAccentColor() : theme.primaryContentColor());
            android.graphics.drawable.GradientDrawable pill = ThemeApplier.roundedFill(
                    selected ? theme.accentContentColor() : android.graphics.Color.TRANSPARENT,
                    page.getResources().getDimension(R.dimen.finance_chip_radius));
            chip.setBackground(new InsetDrawable(pill, 0, inset, 0, inset));
            int index = focus;
            chip.setOnClickListener(v -> {
                InteractionFeedbackManager.perform(v, InteractionFeedbackManager.Type.INPUT);
                listener.onValue(index, value);
            });
        }
    }

    private TextView chip(Context context) {
        TextView chip = (TextView) LayoutInflater.from(context).inflate(R.layout.emi_label, null, false);
        InteractionFeedbackManager.configure(chip);
        chip.setGravity(Gravity.CENTER);
        chip.setMaxLines(1);
        chip.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX,
                context.getResources().getDimension(R.dimen.tool_result_detail_size));
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(0,
                context.getResources().getDimensionPixelSize(R.dimen.converter_touch_target), 1);
        params.setMarginStart(context.getResources().getDimensionPixelSize(R.dimen.converter_compact_row_spacing));
        params.setMarginEnd(context.getResources().getDimensionPixelSize(R.dimen.converter_compact_row_spacing));
        chip.setLayoutParams(params);
        return chip;
    }

    /** A selector: a small caption over its value, with a chevron when it can be changed. */
    public static void tile(MaterialButton tile, CharSequence caption, CharSequence value) {
        CalculatorTheme theme = ThemeManager.get();
        String shown = tile.isClickable() ? value + "  \u203a" : value.toString();
        SpannableString text = new SpannableString(caption + "\n" + shown);
        text.setSpan(new AbsoluteSizeSpan(tile.getResources().getDimensionPixelSize(R.dimen.graphy_label_text_size)),
                0, caption.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        text.setSpan(new ForegroundColorSpan(theme.secondaryContentColor()), 0, caption.length(),
                Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        text.setSpan(new ForegroundColorSpan(theme.primaryContentColor()), caption.length(), text.length(),
                Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        tile.setText(text);
        tile.setContentDescription(caption + ": " + value);
    }

    /** Three-column strip; the first two captions carry the proportion bar's colour keys. */
    public static void stats(View page, String[] captions, String[] values, float fraction, int valueVisibility) {
        CalculatorTheme theme = ThemeManager.get();
        int[] captionIds = {R.id.finance_stat1_label, R.id.finance_stat2_label, R.id.finance_stat3_label};
        int[] valueIds = {R.id.finance_stat1, R.id.emi_total_interest, R.id.emi_total_payment};
        for (int i = 0; i < 3; i++) {
            TextView caption = page.findViewById(captionIds[i]), value = page.findViewById(valueIds[i]);
            if (i < 2) {
                SpannableString dotted = new SpannableString(page.getResources().getString(R.string.finance_dot_label, captions[i]));
                dotted.setSpan(new ForegroundColorSpan(i == 0 ? theme.accentContentColor() : theme.secondaryContentColor()),
                        0, 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                caption.setText(dotted);
                caption.setContentDescription(captions[i]);
            } else caption.setText(captions[i]);
            value.setText(values[i]);
            value.setContentDescription(captions[i] + ": " + values[i]);
            value.setVisibility(valueVisibility);
        }
        ProportionBar bar = page.findViewById(R.id.finance_proportion);
        bar.setFraction(fraction);
        bar.setVisibility(valueVisibility);
    }

    /** Label in 14sp secondary and value in 21sp accent, on one line in the status slot. */
    public static CharSequence preview(Context context, CharSequence label, CharSequence value) {
        CalculatorTheme theme = ThemeManager.get();
        SpannableString text = new SpannableString(label + "  " + value);
        text.setSpan(new AbsoluteSizeSpan(context.getResources().getDimensionPixelSize(R.dimen.tool_result_detail_size)),
                0, label.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        text.setSpan(new ForegroundColorSpan(theme.secondaryContentColor()), 0, label.length(),
                Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        text.setSpan(new AbsoluteSizeSpan(context.getResources().getDimensionPixelSize(R.dimen.finance_value_size)),
                label.length(), text.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        text.setSpan(new ForegroundColorSpan(theme.accentContentColor()), label.length(), text.length(),
                Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        return text;
    }

    /** Leading icons for the two actions under the result and the chart. */
    public static void actions(View page, int insightsLabel, Runnable insights, Runnable share) {
        MaterialButton first = page.findViewById(R.id.emi_insights), second = page.findViewById(R.id.emi_more);
        first.setText(insightsLabel);
        first.setIconResource(R.drawable.ic_finance_chart);
        second.setText(R.string.emi_share);
        second.setIconResource(R.drawable.share);
        InteractionFeedbackManager.configure(first);
        InteractionFeedbackManager.configure(second);
        first.setOnClickListener(v -> insights.run());
        second.setOnClickListener(v -> share.run());
    }

    /** Icon-only actions that sit beside the result; the labels stay as their descriptions. */
    public static void iconActions(View page) {
        page.findViewById(R.id.emi_actions).setTag(R.id.emi_actions, Boolean.TRUE);
        int size = page.getResources().getDimensionPixelSize(R.dimen.converter_touch_target);
        for (int id : new int[]{R.id.emi_insights, R.id.emi_more}) {
            MaterialButton button = page.findViewById(id);
            button.setContentDescription(button.getText());
            button.setText("");
            button.setIconPadding(0);
            button.setIconGravity(MaterialButton.ICON_GRAVITY_TEXT_START);
            button.setInsetTop(0);
            button.setInsetBottom(0);
            button.setMinWidth(0);
            button.setMinimumWidth(0);
            button.setPadding(0, 0, 0, 0);
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(size, size);
            params.setMarginStart(page.getResources().getDimensionPixelSize(R.dimen.converter_spacing));
            button.setLayoutParams(params);
        }
        page.findViewById(R.id.emi_more).setTag("theme_tonal_action");
    }

    /** The shared converter keypad with Done in place of minus and Next in place of copy. */
    public static void keypad(LayoutInflater inflater, View keys, IntConsumer pressed) {
        keys.findViewById(R.id.keypad).setPadding(keys.findViewById(R.id.keypad).getPaddingLeft(), 0,
                keys.findViewById(R.id.keypad).getPaddingRight(), 0);
        View minus = keys.findViewById(R.id.minus);
        if (minus != null) {
            ViewGroup row = (ViewGroup) minus.getParent();
            int position = row.indexOfChild(minus);
            ViewGroup.LayoutParams params = minus.getLayoutParams();
            row.removeView(minus);
            View done = inflater.inflate(R.layout.bmi_keypad_done, row, false);
            done.setContentDescription(keys.getResources().getString(R.string.emi_done));
            row.addView(done, position, params);
        }
        ((ImageView) keys.findViewById(R.id.copy)).setImageResource(R.drawable.ic_arrow_forward);
        keys.findViewById(R.id.copy).setContentDescription(keys.getResources().getString(R.string.emi_next_field));
        for (int id : new int[]{R.id.zero, R.id.one, R.id.two, R.id.three, R.id.four, R.id.five, R.id.six, R.id.seven,
                R.id.eight, R.id.nine, R.id.double_zero, R.id.dot, R.id.ac, R.id.backspace, R.id.copy, R.id.equal}) {
            View key = keys.findViewById(id);
            InteractionFeedbackManager.configure(key);
            key.setOnClickListener(v -> {
                InteractionFeedbackManager.perform(v, InteractionFeedbackManager.Type.INPUT);
                pressed.accept(id);
            });
        }
    }

    public static List<BigDecimal> decimals(String[] values, BigDecimal factor) {
        List<BigDecimal> result = new ArrayList<>();
        for (String value : values) result.add(new BigDecimal(value).multiply(factor));
        return result;
    }
}
