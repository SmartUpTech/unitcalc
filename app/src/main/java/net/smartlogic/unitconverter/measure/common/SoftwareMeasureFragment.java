package net.smartlogic.unitconverter.measure.common;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.StringRes;
import androidx.compose.ui.platform.ComposeView;
import androidx.core.widget.TextViewCompat;
import androidx.viewpager2.widget.ViewPager2;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.button.MaterialButtonToggleGroup;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import net.smartlogic.unitconverter.R;
import net.smartlogic.unitconverter.graphy.chart.ValueChartData;
import net.smartlogic.unitconverter.graphy.chart.ValueChartView;
import net.smartlogic.unitconverter.graphy.compose.GraphyPanelController;
import net.smartlogic.unitconverter.graphy.model.GraphyConnection;
import net.smartlogic.unitconverter.graphy.model.GraphyNode;
import net.smartlogic.unitconverter.graphy.model.GraphyNodeType;
import net.smartlogic.unitconverter.graphy.model.GraphyOutput;
import net.smartlogic.unitconverter.graphy.theme.GraphyViewTheme;
import net.smartlogic.unitconverter.helper.IdleHistoryRecorder;
import net.smartlogic.unitconverter.helper.InteractionFeedbackManager;
import net.smartlogic.unitconverter.helper.Preferences;
import net.smartlogic.unitconverter.helper.WorkspacePagerAdapter;
import net.smartlogic.unitconverter.helper.WorkspaceTabController;
import net.smartlogic.unitconverter.model.CalculationHistoryItem;
import net.smartlogic.unitconverter.theme.ThemeApplier;
import net.smartlogic.unitconverter.theme.ThemeManager;
import net.smartlogic.unitconverter.utils.NumberUtils;
import net.smartlogic.unitconverter.widget.AutoSizeEditText;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * One host for the calculation-only measure tools: mode toggles, up to three fields, a result card,
 * the shared keypad, Graphy and idle history. Subclasses only describe fields and calculate.
 */
public abstract class SoftwareMeasureFragment extends MeasureFragment {
    private static final int FIELDS = 3;
    private static final int MAX_CHARACTERS = 14;
    private static final String CHART_TAG = "measure_chart";
    private static final int[] FIELD_IDS = {R.id.measure_field_0, R.id.measure_field_1, R.id.measure_field_2};
    private static final int[] PRIMARY_IDS = {R.id.measure_primary_0, R.id.measure_primary_1,
            R.id.measure_primary_2, R.id.measure_primary_3, R.id.measure_primary_4, R.id.measure_primary_5};
    private static final int[] SECONDARY_IDS = {R.id.measure_secondary_0, R.id.measure_secondary_1,
            R.id.measure_secondary_2, R.id.measure_secondary_3};
    private static final int[] DIGITS = {R.id.zero, R.id.one, R.id.two, R.id.three, R.id.four, R.id.five,
            R.id.six, R.id.seven, R.id.eight, R.id.nine};

    /** Keys a field accepts. */
    public enum Input { LENGTH, DECIMAL, FRACTION }

    public record Field(@StringRes int label, Input input) { }

    public record Detail(String label, String value) { }

    /** Everything one calculation shows. A null value means "nothing to show yet". */
    public static final class Output {
        public Output() { }

        public String caption = "";
        public String value;
        public String message = "";
        public final List<Detail> details = new ArrayList<>();
        public String formula = "";
        public ValueChartData chart;
        /** Field whose text is derived from the edited one, or -1. */
        public int mirrorField = -1;
        public String mirrorText = "";

        public Output detail(String label, String value) {
            details.add(new Detail(label, value));
            return this;
        }
    }

    private int primary;
    private int secondary;
    private int active;
    private int source;
    private final String[] values = {"", "", ""};
    private final String[] units = {"m", "m", "m"};
    private View page;
    private View graphyPage;
    private WorkspaceTabController tabs;
    private GraphyPanelController graphy;
    private IdleHistoryRecorder history;
    private Output output = new Output();
    private int tab;
    private boolean binding;

    protected String[] primaryOptions() { return new String[0]; }
    protected String[] secondaryOptions() { return new String[0]; }
    protected int defaultPrimary() { return 0; }
    protected boolean hasUnits() { return true; }
    protected String fixedUnit() { return ""; }
    @Nullable protected ShapeDiagramView.Kind diagram() { return null; }
    protected String[] diagramLabels() { return new String[0]; }
    protected abstract Field[] fields();
    /** Inputs are read through {@link #number(int)} and {@link #text(int)}. */
    protected abstract Output calculate();

    protected final int primary() { return primary; }
    protected final int secondary() { return secondary; }
    protected final int source() { return source; }
    protected final String unit(int field) { return units[field]; }
    protected final String text(int field) { return values[field].trim(); }

    /** Null while the field is empty or half typed. */
    @Nullable protected final BigDecimal number(int field) {
        String value = text(field);
        if (value.isEmpty() || value.equals("-") || value.equals(".") || value.equals("-.")) return null;
        try {
            return NumberUtils.parseDecimal(value);
        } catch (NumberFormatException | ArithmeticException invalid) {
            return null;
        }
    }

    /** Value of a field converted to the target length unit; null while empty. */
    @Nullable protected final BigDecimal length(int field, String target) {
        BigDecimal value = number(field);
        return value == null ? null : ExactMath.convert(value, units[field], target);
    }

    protected final String format(BigDecimal value, int places) {
        return Preferences.getInstance(requireContext()).getRegionalProfile().numbers
                .format(ExactMath.round(value, places));
    }

    @Override public void onCreate(@Nullable Bundle state) {
        super.onCreate(state);
        String unit = Preferences.getInstance(requireContext())
                .getMeasureUnit(Preferences.PREFS_MEASURE_UNIT_LENGTH);
        for (int i = 0; i < FIELDS; i++) units[i] = unit;
        primary = defaultPrimary();
        if (state != null) {
            applyPayload(state.getString("measure_form"));
            tab = state.getInt("measure_tab");
        }
    }

    @Nullable @Override public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
            @Nullable Bundle state) {
        history = new IdleHistoryRecorder(this, state);
        return inflater.inflate(R.layout.fragment_calculator, container, false);
    }

    @Override public void onViewCreated(@NonNull View view, @Nullable Bundle state) {
        ViewPager2 pager = view.findViewById(R.id.workspace_pager);
        pager.setAdapter(new WorkspacePagerAdapter(
                new int[]{R.layout.pane_measure_software, R.layout.pane_calculator_graphy},
                (position, bound) -> {
                    if (position == 0) {
                        page = bound;
                        bindPage();
                    } else {
                        graphyPage = bound;
                        bound.findViewById(R.id.graphy_context).setVisibility(View.GONE);
                        graphy = new GraphyPanelController((ComposeView) bound.findViewById(R.id.graphy_panel),
                                this, new GraphyViewTheme(requireContext()));
                    }
                    ThemeApplier.apply(bound);
                    render();
                }, getLayoutInflater()));
        tabs = new WorkspaceTabController(pager, view.findViewById(R.id.workspace_tabs),
                new int[]{R.string.tab_calculate, R.string.graphy}, new WorkspaceTabController.Callback() {
                    @Override public void onTabSelected(int position) { tab = position; }

                    @Override public boolean isTabEnabled(int position) {
                        return position == 0 || output.value != null;
                    }
                });
        super.onViewCreated(view, state);
    }

    private void bindPage() {
        MaterialButtonToggleGroup first = page.findViewById(R.id.measure_primary_group);
        MaterialButtonToggleGroup second = page.findViewById(R.id.measure_secondary_group);
        refreshToggles();
        first.addOnButtonCheckedListener((group, id, checked) -> onToggle(PRIMARY_IDS, id, checked, true));
        second.addOnButtonCheckedListener((group, id, checked) -> onToggle(SECONDARY_IDS, id, checked, false));
        for (int i = 0; i < FIELDS; i++) {
            final int index = i;
            View field = page.findViewById(FIELD_IDS[i]);
            View.OnClickListener select = v -> {
                active = index;
                render();
            };
            field.findViewById(R.id.measure_field_box).setOnClickListener(select);
            field.findViewById(R.id.measure_field_input).setOnClickListener(select);
            field.findViewById(R.id.measure_field_unit).setOnClickListener(v -> pickUnit(index));
        }
        for (int id : DIGITS) bindKey(id);
        for (int id : new int[]{R.id.double_zero, R.id.dot, R.id.minus, R.id.ac, R.id.backspace, R.id.copy}) {
            bindKey(id);
        }
    }

    private void refreshToggles() {
        if (page == null) return;
        binding = true;
        bindToggle(page.findViewById(R.id.measure_primary_group), PRIMARY_IDS, primaryOptions(), primary);
        bindToggle(page.findViewById(R.id.measure_secondary_group), SECONDARY_IDS, secondaryOptions(), secondary);
        binding = false;
    }

    private void bindToggle(MaterialButtonToggleGroup group, int[] ids, String[] options, int checked) {
        group.setVisibility(options.length == 0 ? View.GONE : View.VISIBLE);
        for (int i = 0; i < ids.length; i++) {
            MaterialButton button = group.findViewById(ids[i]);
            button.setVisibility(i < options.length ? View.VISIBLE : View.GONE);
            if (i < options.length) button.setText(options[i]);
        }
        if (options.length > 0) group.check(ids[Math.min(checked, options.length - 1)]);
    }

    private void onToggle(int[] ids, int id, boolean checked, boolean isPrimary) {
        if (!checked || binding) return;
        for (int i = 0; i < ids.length; i++) {
            if (ids[i] != id) continue;
            if (isPrimary) {
                primary = i;
                // The secondary choices depend on the primary one.
                secondary = 0;
                refreshToggles();
            } else {
                secondary = i;
            }
        }
        render();
    }

    private void bindKey(int id) {
        View key = page.findViewById(id);
        InteractionFeedbackManager.configure(key);
        key.setOnClickListener(v -> {
            InteractionFeedbackManager.perform(v, InteractionFeedbackManager.Type.INPUT);
            onKey(id);
        });
    }

    private void onKey(int id) {
        if (id == R.id.copy) {
            copyResult();
            return;
        }
        Input input = fields()[active].input();
        // Typing into a derived field replaces the derived text.
        String current = output.mirrorField == active ? "" : values[active];
        String next = current;
        if (id == R.id.ac) {
            for (int i = 0; i < FIELDS; i++) values[i] = "";
            next = "";
        } else if (id == R.id.backspace) {
            if (!current.isEmpty()) next = current.substring(0, current.length() - 1);
        } else {
            if (id == R.id.minus) {
                next = current.startsWith("-") ? current.substring(1) : "-" + current;
            } else if (id == R.id.dot) {
                next = current + (input == Input.FRACTION ? " " : ".");
            } else if (id == R.id.double_zero) {
                next = current + (input == Input.LENGTH ? "00" : "/");
            } else {
                for (int i = 0; i < DIGITS.length; i++) if (DIGITS[i] == id) next = current + i;
            }
            if (!accepts(input, next)) return;
        }
        values[active] = next;
        source = active;
        render();
    }

    private static boolean accepts(Input input, String value) {
        if (value.length() > MAX_CHARACTERS) return false;
        return input == Input.FRACTION
                ? value.matches("-?(\\d+( \\d*)?(/\\d*)?)?")
                : value.matches("-?\\d*(\\.\\d{0,6})?");
    }

    private void copyResult() {
        if (output.value == null) return;
        ClipboardManager clipboard = (ClipboardManager) requireContext().getSystemService(Context.CLIPBOARD_SERVICE);
        clipboard.setPrimaryClip(ClipData.newPlainText(getString(R.string.measure_result), historyResult()));
        Toast.makeText(requireContext(), R.string.measure_copied, Toast.LENGTH_SHORT).show();
    }

    private void pickUnit(int field) {
        active = field;
        if (!hasUnits()) {
            render();
            return;
        }
        int checked = 0;
        for (int i = 0; i < ExactMath.LENGTHS.length; i++) if (ExactMath.LENGTHS[i].equals(units[field])) checked = i;
        androidx.appcompat.app.AlertDialog dialog = new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.measure_unit)
                .setSingleChoiceItems(ExactMath.LENGTHS, checked, (d, which) -> {
                    units[field] = ExactMath.LENGTHS[which];
                    d.dismiss();
                    render();
                })
                .show();
        ThemeApplier.applyDialog(dialog);
    }

    private void render() {
        Field[] fields = fields();
        active = Math.min(active, fields.length - 1);
        source = Math.min(source, fields.length - 1);
        try {
            output = calculate();
        } catch (IllegalArgumentException | ArithmeticException invalid) {
            output = new Output();
            output.message = getString(R.string.measure_invalid);
        }
        if (page == null) return;
        ThemeApplier.apply(page);
        var theme = ThemeManager.get();
        page.setBackgroundColor(theme.background());
        for (int i = 0; i < FIELDS; i++) renderField(i, fields);
        TextView dot = page.findViewById(R.id.dot);
        TextView doubleZero = page.findViewById(R.id.double_zero);
        Input input = fields[active].input();
        boolean fraction = input == Input.FRACTION;
        if (fraction) dot.setText(R.string.measure_space_key);
        dot.setContentDescription(fraction ? getString(R.string.measure_space) : null);
        doubleZero.setText(input == Input.LENGTH ? R.string.double_zero : R.string.measure_slash_key);

        if (diagram() != null) {
            ((ShapeDiagramView) page.findViewById(R.id.measure_diagram)).show(diagram(), diagramLabels());
        }
        TextView message = page.findViewById(R.id.measure_message);
        message.setVisibility(output.message.isEmpty() ? View.GONE : View.VISIBLE);
        message.setText(output.message);
        message.setTextColor(theme.accentContentColor());
        TextView caption = page.findViewById(R.id.measure_caption);
        caption.setText(output.caption);
        caption.setVisibility(output.caption.isEmpty() ? View.GONE : View.VISIBLE);
        TextView value = page.findViewById(R.id.measure_value);
        // An empty value means the details row carries the result.
        value.setVisibility(output.value != null && output.value.isEmpty() ? View.GONE : View.VISIBLE);
        value.setText(output.value == null ? getString(R.string.measure_no_result) : output.value);
        ViewGroup details = page.findViewById(R.id.measure_details);
        for (int i = 0; i < details.getChildCount(); i++) {
            ViewGroup cell = (ViewGroup) details.getChildAt(i);
            boolean shown = i < output.details.size();
            cell.setVisibility(shown ? View.VISIBLE : View.GONE);
            if (!shown) continue;
            ((TextView) cell.getChildAt(0)).setText(output.details.get(i).label());
            ((TextView) cell.getChildAt(1)).setText(output.details.get(i).value());
        }
        page.findViewById(R.id.measure_result_card)
                .setVisibility(output.value != null && output.value.isEmpty() && output.details.isEmpty()
                        ? View.GONE : View.VISIBLE);
        ((MeasureFormLayout) page.findViewById(R.id.measure_form))
                .setContent(diagram() != null, !output.details.isEmpty());
        renderGraphy(fields);
        if (output.value == null) {
            history.invalidate();
            if (tabs != null && tab != 0) tabs.selectTab(0);
        } else {
            history.update(historyExpression(fields), historyResult(), toolId(), payload());
        }
    }

    private void renderField(int index, Field[] fields) {
        ViewGroup field = page.findViewById(FIELD_IDS[index]);
        field.setVisibility(index < fields.length ? View.VISIBLE : View.GONE);
        if (index >= fields.length) return;
        String label = getString(fields[index].label());
        ((TextView) field.findViewById(R.id.measure_field_label)).setText(label);
        AutoSizeEditText input = field.findViewById(R.id.measure_field_input);
        input.setContentDescription(label);
        String shown = output.mirrorField == index ? output.mirrorText : values[index];
        if (!input.getText().toString().equals(shown)) input.setText(shown);
        input.setTextColor(ThemeManager.get().primaryContentColor());
        TextView unit = field.findViewById(R.id.measure_field_unit);
        unit.setText(hasUnits() ? units[index] : fixedUnit());
        unit.setContentDescription(getString(R.string.measure_unit_of, label, unit.getText()));
        unit.setCompoundDrawablesRelativeWithIntrinsicBounds(0, 0, hasUnits() ? R.drawable.ic_chevron_down : 0, 0);
        TextViewCompat.setCompoundDrawableTintList(unit,
                ColorStateList.valueOf(ThemeManager.get().accentContentColor()));
        View box = field.findViewById(R.id.measure_field_box);
        box.setSelected(index == active);
        if (index == active) {
            GradientDrawable outline = new GradientDrawable();
            outline.setCornerRadius(getResources().getDimension(R.dimen.converter_selector_radius));
            outline.setStroke(getResources().getDimensionPixelSize(R.dimen.measure_active_stroke),
                    ThemeManager.get().accentContentColor());
            box.setForeground(outline);
        } else {
            box.setForeground(null);
        }
    }

    private String fieldText(int index) {
        String shown = output.mirrorField == index ? output.mirrorText : text(index);
        return shown + " " + (hasUnits() ? units[index] : fixedUnit());
    }

    private String historyExpression(Field[] fields) {
        StringBuilder expression = new StringBuilder();
        for (int i = 0; i < fields.length; i++) {
            if (output.mirrorField == i) continue;
            if (expression.length() > 0) expression.append(", ");
            expression.append(getString(fields[i].label())).append(' ').append(fieldText(i));
        }
        return expression.toString();
    }

    private String historyResult() {
        if (!output.value.isEmpty()) return output.value;
        StringBuilder result = new StringBuilder();
        for (Detail detail : output.details) {
            if (result.length() > 0) result.append(", ");
            result.append(detail.label()).append(' ').append(detail.value());
        }
        return result.toString();
    }

    private void renderGraphy(Field[] fields) {
        if (graphyPage == null || output.value == null) return;
        LinearLayout pane = (LinearLayout) graphyPage;
        View chart = pane.findViewWithTag(CHART_TAG);
        if (chart != null) pane.removeView(chart);
        View panel = pane.findViewById(R.id.graphy_panel);
        panel.setVisibility(output.chart == null ? View.VISIBLE : View.GONE);
        if (output.chart != null) {
            ValueChartView view = new ValueChartView(requireContext(), output.chart);
            view.setTag(CHART_TAG);
            pane.addView(view, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
            return;
        }
        String result = historyResult();
        String expression = historyExpression(fields);
        List<GraphyNode> nodes = new ArrayList<>();
        List<GraphyConnection> edges = new ArrayList<>();
        for (int i = 0; i < fields.length; i++) {
            if (output.mirrorField == i) continue;
            nodes.add(new GraphyNode("in" + i, GraphyNodeType.INPUT, getString(fields[i].label()),
                    fieldText(i), "input"));
            edges.add(new GraphyConnection("in" + i, "op", null));
        }
        nodes.add(new GraphyNode("op", GraphyNodeType.OPERATION, getString(R.string.measure_formula),
                output.formula, "operation", result, output.formula));
        nodes.add(new GraphyNode("result", GraphyNodeType.RESULT,
                output.caption.isEmpty() ? getString(R.string.measure_result) : output.caption, result,
                "result", null, output.formula));
        edges.add(new GraphyConnection("op", "result", null));
        if (graphy != null) {
            graphy.update(GraphyOutput.create(toolId(), expression, result, nodes, edges, output.formula,
                    Map.of(GraphyOutput.METADATA_CONTEXT, expression)));
        }
    }

    private String payload() {
        try {
            JSONArray text = new JSONArray();
            JSONArray unit = new JSONArray();
            for (int i = 0; i < FIELDS; i++) {
                text.put(values[i]);
                unit.put(units[i]);
            }
            return new JSONObject().put("p", primary).put("s", secondary).put("src", source)
                    .put("v", text).put("u", unit).toString();
        } catch (JSONException impossible) {
            return "";
        }
    }

    private boolean applyPayload(@Nullable String payload) {
        if (payload == null) return false;
        try {
            JSONObject json = new JSONObject(payload);
            JSONArray text = json.getJSONArray("v");
            JSONArray unit = json.getJSONArray("u");
            for (int i = 0; i < FIELDS; i++) {
                values[i] = text.getString(i);
                units[i] = unit.getString(i);
            }
            primary = json.getInt("p");
            secondary = json.getInt("s");
            source = active = json.getInt("src");
            return true;
        } catch (JSONException invalid) {
            return false;
        }
    }

    @Override protected void onRestore(@NonNull CalculationHistoryItem item) {
        if (!applyPayload(item.payload())) return;
        refreshToggles();
        if (tabs != null) tabs.selectTab(0);
        render();
        history.markCurrentAsSaved();
    }

    @Override public void reset() {
        for (int i = 0; i < FIELDS; i++) values[i] = "";
        active = source = secondary = 0;
        primary = defaultPrimary();
        refreshToggles();
        if (tabs != null) tabs.selectTab(0);
        render();
    }

    @Override public boolean handleBack() {
        if (tab == 0 || tabs == null) return false;
        tabs.selectTab(0);
        return true;
    }

    @Override protected void onThemeChanged() { render(); }

    @Override public void onResume() {
        super.onResume();
        history.visibilityChanged();
    }

    @Override public void onHiddenChanged(boolean hidden) {
        super.onHiddenChanged(hidden);
        if (history != null) history.visibilityChanged();
    }

    @Override public void onSaveInstanceState(@NonNull Bundle out) {
        super.onSaveInstanceState(out);
        out.putString("measure_form", payload());
        out.putInt("measure_tab", tab);
        if (history != null) history.saveState(out);
    }

    @Override public void onDestroyView() {
        if (tabs != null) tabs.detach();
        if (history != null) {
            history.invalidate();
            getLifecycle().removeObserver(history);
        }
        tabs = null;
        page = graphyPage = null;
        graphy = null;
        super.onDestroyView();
    }
}
