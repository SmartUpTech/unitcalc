package net.smartlogic.unitconverter.measure.measurecalc;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.compose.ui.platform.ComposeView;
import androidx.viewpager2.widget.ViewPager2;

import net.smartlogic.unitconverter.R;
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
import net.smartlogic.unitconverter.measure.common.ExactMath;
import net.smartlogic.unitconverter.measure.common.MeasureFragment;
import net.smartlogic.unitconverter.model.CalculationHistoryItem;
import net.smartlogic.unitconverter.model.CalculatorCatalog;
import net.smartlogic.unitconverter.theme.ThemeApplier;

import java.math.BigDecimal;
import java.math.MathContext;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public final class MeasureCalcFragment extends MeasureFragment {
    private static final int MAX_LENGTH = 60;
    private static final int[] PRECISIONS = {16, 32, 64, 2, 4, 8};
    private static final int[] UNIT_LABELS = {R.string.measurecalc_unit_ft_in, R.string.measurecalc_unit_in,
            R.string.measurecalc_unit_ft, R.string.measurecalc_unit_m};
    private static final int[] DIGITS = {R.id.zero, R.id.one, R.id.two, R.id.three, R.id.four, R.id.five,
            R.id.six, R.id.seven, R.id.eight, R.id.nine};
    private static final int[] KEYS = {R.id.zero, R.id.one, R.id.two, R.id.three, R.id.four, R.id.five,
            R.id.six, R.id.seven, R.id.eight, R.id.nine, R.id.dot, R.id.ac, R.id.backspace, R.id.equal,
            R.id.plus, R.id.minus, R.id.multiply, R.id.divide, R.id.measure_key_feet, R.id.measure_key_inches,
            R.id.measure_key_space, R.id.measure_key_fraction};

    private String expression = "";
    private int unit;
    private int precision;
    private View page;
    private View graphyPage;
    private WorkspaceTabController tabs;
    private GraphyPanelController graphy;
    private IdleHistoryRecorder history;
    private MeasureExpression.Quantity result;
    private int tab;

    @NonNull @Override public String toolId() { return CalculatorCatalog.ID_MEASURE_CALC; }
    @Override public int helpRes() { return R.string.measurecalc_help; }

    @Override public void onCreate(@Nullable Bundle state) {
        super.onCreate(state);
        if (state != null) {
            applyPayload(state.getString("measure_calc"));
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
                new int[]{R.layout.pane_measure_calc, R.layout.pane_calculator_graphy},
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
                        return position == 0 || result != null;
                    }
                });
        super.onViewCreated(view, state);
    }

    private void bindPage() {
        for (int id : KEYS) {
            View key = page.findViewById(id);
            InteractionFeedbackManager.configure(key);
            key.setOnClickListener(v -> {
                InteractionFeedbackManager.perform(v, InteractionFeedbackManager.Type.INPUT);
                onKey(id);
            });
        }
        page.findViewById(R.id.measure_calc_unit).setOnClickListener(v -> {
            unit = (unit + 1) % UNIT_LABELS.length;
            render();
        });
        page.findViewById(R.id.measure_calc_precision).setOnClickListener(v -> {
            precision = (precision + 1) % PRECISIONS.length;
            render();
        });
    }

    private void onKey(int id) {
        if (id == R.id.ac) expression = "";
        else if (id == R.id.backspace) expression = backspace(expression);
        else if (id == R.id.equal) {
            equals();
            return;
        } else if (id == R.id.plus) operator(MeasureExpression.PLUS);
        else if (id == R.id.minus) operator(MeasureExpression.MINUS);
        else if (id == R.id.multiply) operator(MeasureExpression.TIMES);
        else if (id == R.id.divide) operator(MeasureExpression.DIVIDE);
        else if (id == R.id.dot) append(".");
        else if (id == R.id.measure_key_feet) append("′ ");
        else if (id == R.id.measure_key_inches) append("″");
        else if (id == R.id.measure_key_space) append(" ");
        else if (id == R.id.measure_key_fraction) append("/");
        else {
            for (int i = 0; i < DIGITS.length; i++) if (DIGITS[i] == id) append(Integer.toString(i));
        }
        render();
    }

    private void append(String value) {
        if (expression.length() + value.length() <= MAX_LENGTH) expression += value;
    }

    private void operator(char op) {
        String trimmed = expression.trim();
        if (trimmed.isEmpty()) {
            if (op == MeasureExpression.MINUS) expression = String.valueOf(op);
            return;
        }
        // A second operator replaces the first.
        if (MeasureExpression.isOperator(trimmed.charAt(trimmed.length() - 1))) {
            trimmed = trimmed.substring(0, trimmed.length() - 1).trim();
        }
        expression = trimmed.isEmpty() ? "" : trimmed + " " + op + " ";
    }

    private static String backspace(String value) {
        if (value.isEmpty()) return value;
        if (value.length() >= 3 && value.endsWith(" ")
                && MeasureExpression.isOperator(value.charAt(value.length() - 2))) {
            return value.substring(0, value.length() - 3);
        }
        return value.substring(0, value.endsWith("′ ") ? value.length() - 2 : value.length() - 1);
    }

    private void equals() {
        if (result == null) return;
        history.saveNow();
        // Areas cannot be typed back in, so they stay as an expression.
        if (result.dimension() == 1) expression = MeasureExpression.feetInches(result, PRECISIONS[precision]);
        else if (result.dimension() == 0) expression = number(result.inches(), 6);
        render();
    }

    private String number(BigDecimal value, int places) {
        return ExactMath.round(value, places).toPlainString();
    }

    private String formatted(BigDecimal value, int places) {
        return Preferences.getInstance(requireContext()).getRegionalProfile().numbers
                .format(ExactMath.round(value, places));
    }

    private String format(MeasureExpression.Quantity quantity) {
        if (quantity.dimension() == 0) return formatted(quantity.inches(), 6);
        if (quantity.dimension() == 2) {
            return switch (unit) {
                case 1 -> formatted(quantity.inches(), 4) + " in²";
                case 3 -> formatted(quantity.metres(), 4) + " m²";
                default -> formatted(quantity.inches().divide(BigDecimal.valueOf(144), MathContext.DECIMAL128), 4)
                        + " ft²";
            };
        }
        return switch (unit) {
            case 1 -> formatted(quantity.inches(), 6) + " in";
            case 2 -> formatted(feet(quantity), 6) + " ft";
            case 3 -> formatted(quantity.metres(), 6) + " m";
            default -> MeasureExpression.feetInches(quantity, PRECISIONS[precision]);
        };
    }

    private static BigDecimal feet(MeasureExpression.Quantity quantity) {
        return quantity.inches().divide(BigDecimal.valueOf(12), MathContext.DECIMAL128);
    }

    private void render() {
        String message = "";
        result = null;
        if (!expression.trim().isEmpty()) {
            try {
                result = MeasureExpression.evaluate(expression);
            } catch (MeasureExpression.ExpressionException invalid) {
                message = switch (invalid.problem) {
                    case UNITS -> getString(R.string.measurecalc_units);
                    case ZERO -> getString(R.string.measurecalc_zero);
                    case DIMENSION -> getString(R.string.measurecalc_dimension);
                    case INCOMPLETE -> getString(R.string.measurecalc_incomplete);
                };
            } catch (ArithmeticException tooLarge) {
                message = getString(R.string.measurecalc_incomplete);
            }
        }
        if (page == null) return;
        ThemeApplier.apply(page);
        page.setBackgroundColor(net.smartlogic.unitconverter.theme.ThemeManager.get().background());
        ((TextView) page.findViewById(R.id.measure_calc_expression))
                .setText(expression.isEmpty() ? getString(R.string.zero) : expression);
        ((TextView) page.findViewById(R.id.measure_calc_result))
                .setText(result == null ? getString(R.string.measure_no_result) : format(result));
        String detail = message;
        if (result != null && result.dimension() == 1) {
            detail = getString(R.string.measurecalc_equivalents, formatted(result.inches(), 4),
                    formatted(feet(result), 4), formatted(result.metres(), 4));
        }
        ((TextView) page.findViewById(R.id.measure_calc_detail)).setText(detail);
        ((TextView) page.findViewById(R.id.measure_calc_unit))
                .setText(getString(R.string.measurecalc_result_unit, getString(UNIT_LABELS[unit])));
        ((TextView) page.findViewById(R.id.measure_calc_precision))
                .setText(getString(R.string.measurecalc_fraction, PRECISIONS[precision]));
        renderGraphy();
        // A single typed value is not a calculation worth keeping.
        if (result == null || MeasureExpression.terms(expression).size() < 2) {
            history.invalidate();
            if (result == null && tabs != null && tab != 0) tabs.selectTab(0);
        } else {
            history.update(expression, format(result), toolId(), payload());
        }
    }

    private void renderGraphy() {
        if (graphyPage == null || graphy == null || result == null) return;
        List<GraphyNode> nodes = new ArrayList<>();
        List<GraphyConnection> edges = new ArrayList<>();
        List<String> terms = MeasureExpression.terms(expression);
        for (int i = 0; i < terms.size(); i++) {
            nodes.add(new GraphyNode("in" + i, GraphyNodeType.INPUT,
                    getString(R.string.measurecalc_term, i + 1), terms.get(i), "input"));
            edges.add(new GraphyConnection("in" + i, "op", null));
        }
        String value = format(result);
        nodes.add(new GraphyNode("op", GraphyNodeType.OPERATION, getString(R.string.measure_formula),
                expression, "operation", value, expression));
        nodes.add(new GraphyNode("result", GraphyNodeType.RESULT, getString(R.string.measure_result),
                value, "result", null, expression));
        edges.add(new GraphyConnection("op", "result", null));
        graphy.update(GraphyOutput.create(toolId(), expression, value, nodes, edges, expression,
                Map.of(GraphyOutput.METADATA_CONTEXT, expression)));
    }

    private String payload() {
        return unit + "|" + precision + "|" + expression;
    }

    private boolean applyPayload(@Nullable String payload) {
        if (payload == null) return false;
        String[] parts = payload.split("\\|", 3);
        if (parts.length < 3) return false;
        try {
            unit = Math.floorMod(Integer.parseInt(parts[0]), UNIT_LABELS.length);
            precision = Math.floorMod(Integer.parseInt(parts[1]), PRECISIONS.length);
            expression = parts[2];
            return true;
        } catch (NumberFormatException invalid) {
            return false;
        }
    }

    @Override protected void onRestore(@NonNull CalculationHistoryItem item) {
        if (!applyPayload(item.payload())) return;
        if (tabs != null) tabs.selectTab(0);
        render();
        history.markCurrentAsSaved();
    }

    @Override public void reset() {
        expression = "";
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
        out.putString("measure_calc", payload());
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
