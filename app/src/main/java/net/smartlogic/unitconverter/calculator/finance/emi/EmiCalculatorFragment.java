package net.smartlogic.unitconverter.calculator.finance.emi;

import android.content.ActivityNotFoundException;
import android.content.ClipData;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.InputFilter;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import androidx.activity.OnBackPressedCallback;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.FileProvider;
import androidx.fragment.app.Fragment;
import androidx.viewpager2.widget.ViewPager2;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.tabs.TabLayout;
import net.smartlogic.unitconverter.R;
import net.smartlogic.unitconverter.widget.FixedTableView;
import net.smartlogic.unitconverter.calculator.tools.age.AgeDialogFragment;
import net.smartlogic.unitconverter.converter.ConverterPickerDialogFragment;
import net.smartlogic.unitconverter.calculator.finance.common.FinanceChartPanel;
import net.smartlogic.unitconverter.calculator.finance.common.FinanceFields;
import net.smartlogic.unitconverter.calculator.finance.common.FinanceForm;
import net.smartlogic.unitconverter.calculator.finance.common.FinanceInsightsDialog;
import net.smartlogic.unitconverter.graphy.chart.ValueChartData;
import net.smartlogic.unitconverter.widget.FinanceFormLayout;
import net.smartlogic.unitconverter.helper.*;
import net.smartlogic.unitconverter.model.CalculatorCatalog;
import net.smartlogic.unitconverter.theme.ThemeApplier;
import net.smartlogic.unitconverter.theme.ThemeManager;
import org.json.JSONObject;
import java.io.File;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

/** Native fixed-screen loan workspace. Arithmetic, formatting, plotting and IO have shared owners. */
public final class EmiCalculatorFragment extends Fragment implements FinanceInsightsDialog.Source {
    private static final String STORAGE = "emi_workspace_v1", EXPORT_DIR = "emi_exports", EXPORT_PREFIX = "emi-";
    private static final ExecutorService CALCULATIONS = new java.util.concurrent.ThreadPoolExecutor(1, 1, 0L,
            java.util.concurrent.TimeUnit.MILLISECONDS, new java.util.concurrent.ArrayBlockingQueue<>(1),
            new java.util.concurrent.ThreadPoolExecutor.DiscardOldestPolicy());
    private static final ExecutorService DOCUMENTS = Executors.newSingleThreadExecutor();
    private final Handler main = new Handler(Looper.getMainLooper());
    private Future<?> calculation;
    private EmiDraft a, b;
    private EmiResult resultA, resultB;
    private String screen = "main", backup, ruleAmount = "", ruleFirst = "1", ruleLast = "1", pendingExport;
    private int[] caretA = {-1,-1,-1,-1,-1,-1}, caretB = {-1,-1,-1,-1,-1,-1}, caretRule = {-1,-1,-1,-1,-1,-1};
    private int errorA, errorB;
    private int tab, focus, pageStart, rulePage, ruleIndex = -1, ruleInterval, revision, epoch;
    private boolean editingB, yearly, keysOpen, binding, restoreHistory, exportBusy;
    private boolean resumeGraphy;
    private View mainPage, formPage, graphPage;
    private FrameLayout secondary;
    private EditText[] editors;
    private ViewPager2 pager;
    private WorkspaceTabController tabs;
    private FinanceForm controls;
    private final FinanceChartPanel charts = new FinanceChartPanel(this);
    private EmiResult shownResult, chartedResult;
    private EmiFormatter display;
    private IdleHistoryRecorder history;
    private boolean restoreSecondary;
    private final OnBackPressedCallback back = new OnBackPressedCallback(false) {
        @Override public void handleOnBackPressed() { handleBack(); }
    };
    private FixedTableView rulesTable;
    private final Runnable calculateLater = this::calculate;
    private final ThemeManager.Listener themeListener = theme -> { if (getView() != null) refreshAppearance(); };
    private final ActivityResultLauncher<Intent> saveDocument = registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), response -> {
        String path = pendingExport; pendingExport = null; exportBusy = false;
        if (path == null) return;
        Context context = requireContext().getApplicationContext();
        var uri = response.getResultCode() == android.app.Activity.RESULT_OK && response.getData() != null ? response.getData().getData() : null;
        DOCUMENTS.execute(() -> {
            try {
                if (uri == null) PreparedDocumentFiles.discard(context, EXPORT_DIR, EXPORT_PREFIX, path);
                else PreparedDocumentFiles.save(context, EXPORT_DIR, EXPORT_PREFIX, path, uri);
                if (uri != null) main.post(() -> toast(R.string.emi_export_saved));
            } catch (Exception failure) { main.post(() -> toast(R.string.emi_export_error)); }
        });
    });

    @Override public void onCreate(@Nullable Bundle saved) {
        super.onCreate(saved);
        a = new EmiDraft(Preferences.getInstance(requireContext()).getPreferredCurrency());
        String state = saved == null ? Preferences.getInstance(requireContext()).getPreferences().getString(STORAGE, null) : saved.getString("workspace");
        if (state != null) readWorkspace(state);
        if (saved != null) {
            if (saved.getIntArray("caret_a") != null) caretA = saved.getIntArray("caret_a");
            if (saved.getIntArray("caret_b") != null) caretB = saved.getIntArray("caret_b");
            if (saved.getIntArray("caret_rule") != null) caretRule = saved.getIntArray("caret_rule");
            keysOpen = saved.getBoolean("keys"); screen = saved.getString("screen", "main"); backup = saved.getString("backup");
            editingB = saved.getBoolean("editing_b"); pendingExport = saved.getString("pending_export"); exportBusy = pendingExport != null;
            ruleAmount = saved.getString("rule_amount", ""); ruleFirst = saved.getString("rule_first", "1"); ruleLast = saved.getString("rule_last", "1");
            ruleIndex = saved.getInt("rule_index", -1); ruleInterval = saved.getInt("rule_interval");
            charts.select(saved.getInt("chart")); charts.restore(saved);
        }
        refreshPreferredCurrency();
        if (screen.equals("insights")) screen = "main";
        if (editingB && b == null) { editingB = false; screen = "main"; }
    }
    @Nullable @Override public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup parent, @Nullable Bundle state) {
        return inflater.inflate(R.layout.fragment_emi_calculator, parent, false);
    }
    @Override public void onViewCreated(@NonNull View root, @Nullable Bundle saved) {
        epoch++; history = new IdleHistoryRecorder(this, saved); secondary = root.findViewById(R.id.emi_secondary);
        requireActivity().getOnBackPressedDispatcher().addCallback(getViewLifecycleOwner(), back);
        getChildFragmentManager().setFragmentResultListener(EmiDialogFragment.RESULT, getViewLifecycleOwner(), this::onChoiceResult);
        getChildFragmentManager().setFragmentResultListener(AgeDialogFragment.RESULT, getViewLifecycleOwner(), (key, value) -> {
            if ("emi_date".equals(value.getString("mode"))) { draft().firstEmi = LocalDate.parse(value.getString("date")); bindOptions(); changed(); }
        });
        pager = root.findViewById(R.id.workspace_pager); pager.setOffscreenPageLimit(1);
        pager.setAdapter(new WorkspacePagerAdapter(new int[]{R.layout.pane_finance_calculate, R.layout.pane_finance_graphy}, this::bindWorkspacePage));
        tab = Math.max(0, Math.min(1, tab));
        int restoredTab = tab;
        // Graphy stays disabled until a result exists, so a restored Graphy tab is reselected then.
        resumeGraphy = restoredTab == 1;
        tabs = new WorkspaceTabController(pager, root.findViewById(R.id.workspace_tabs), new int[]{R.string.tab_calculate, R.string.graphy}, new WorkspaceTabController.Callback() {
            @Override public void onTabSelected(int position) {
                if (position != 0) { saveSelection(); clearEditorFocus(); setKeys(false); }
                tab = position; updateBack();
            }
            @Override public boolean isTabEnabled(int position) { return position == 0 || shownResult != null; }
        });
        tab = restoredTab; ThemeManager.addListener(themeListener); ThemeApplier.apply(root);
        restoreSecondary = !screen.equals("main");
        root.findViewById(R.id.emi_workspace).setVisibility(restoreSecondary ? View.INVISIBLE : View.VISIBLE);
        changed();
    }
    private void onChoiceResult(String key, Bundle value) { choice(value.getInt("action")); }
    private void bindWorkspacePage(int position, View page) {
        if (position == 0) { mainPage = page; if (screen.equals("main")) bindForm(page); }
        else { graphPage = page; bindCharts(); }
        ThemeApplier.apply(page); render();
    }
    private EmiDraft draft() { return editingB && b != null ? b : a; }
    private EmiResult result() { return editingB ? resultB : resultA; }
    private String text(boolean rule, int index) {
        if (rule) return index == 0 ? ruleAmount : index == 1 ? ruleFirst : ruleLast;
        return index == 0 ? draft().principal : index == 1 ? draft().rate : draft().tenure;
    }
    private void store(boolean rule, int index, String value) {
        if (rule) { if (index == 0) ruleAmount = value; else if (index == 1) ruleFirst = value; else ruleLast = value; }
        else { if (index == 0) draft().principal = value; else if (index == 1) draft().rate = value; else draft().tenure = value; }
    }
    private void bindEditors(View page, boolean rule, int[] labels) {
        boolean firstBinding = page.getTag(R.id.emi_layout) == null;
        editors = new EditText[]{page.findViewById(R.id.emi_principal), page.findViewById(R.id.emi_rate), page.findViewById(R.id.emi_tenure)};
        for (int i = 0; i < editors.length; i++) {
            EditText field = editors[i]; int index = i;
            field.setText(text(rule, i)); field.setShowSoftInputOnFocus(false); net.smartlogic.unitconverter.widget.AutoSizeEditText.useCanonicalInput(field);
            int[] caret = rule ? caretRule : editingB ? caretB : caretA;
            int length = field.length();
            field.setSelection(caret[i*2] < 0 ? length : Math.min(length, caret[i*2]), caret[i*2+1] < 0 ? length : Math.min(length, caret[i*2+1]));
            field.setContentDescription(getString(labels[i]));
            if (rule && i == 0 && field instanceof net.smartlogic.unitconverter.widget.AutoSizeEditText) {
                ((net.smartlogic.unitconverter.widget.AutoSizeEditText) field).setGrouped();
            }
            field.setFilters(new InputFilter[]{(source, start, end, dest, dstart, dend) -> {
                if (binding) return null;
                String next = dest.subSequence(0, dstart).toString() + source.subSequence(start, end) + dest.subSequence(dend, dest.length());
                int scale = rule && index > 0 ? 0 : index == 1 && !rule ? 4 : index == 2 && !rule ? 6 : java.util.Currency.getInstance(draft().currency).getDefaultFractionDigits();
                int digits = rule && index > 0 ? 3 : index == 1 && !rule ? 3 : index == 2 && !rule ? 3 : 12;
                boolean accepted = next.matches("[0-9]{0," + digits + "}" + (scale > 0 ? "(?:\\.[0-9]{0," + scale + "})?" : ""));
                if (accepted && !next.isEmpty() && !next.equals(".")) {
                    BigDecimal candidate = new BigDecimal(next);
                    if (!rule && index == 1) accepted = candidate.compareTo(new BigDecimal("100")) <= 0;
                    else if (!rule && index == 2) accepted = candidate.multiply(new BigDecimal(draft().years ? "12" : "1")).compareTo(new BigDecimal(EmiCalculator.MAX_MONTHS)) <= 0;
                    else if (rule && index > 0) {
                        EmiInputs loan = validInputs(draft());
                        accepted = candidate.compareTo(new BigDecimal(loan == null ? EmiCalculator.MAX_MONTHS : loan.months())) <= 0;
                    }
                }
                if (!accepted) { toast(R.string.emi_input_rejected); return dest.subSequence(dstart, dend); }
                return null;
            }});
            if (firstBinding) field.addTextChangedListener(new TextWatcher() {
                @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) { }
                @Override public void onTextChanged(CharSequence s, int start, int before, int count) { }
                @Override public void afterTextChanged(Editable value) {
                    if (binding) return;
                    store(rule, index, value.toString());
                    if (!rule) { if (controls != null) controls.sync(index); changed(); }
                }
            });
            field.setOnFocusChangeListener((v, hasFocus) -> {
                if (hasFocus) { focus = index; if (!rule && controls != null) controls.showState(keysOpen, focus); }
            });
            field.setOnClickListener(v -> { focus = index; setKeys(true); });
            field.setOnTouchListener((v, e) -> { if (e.getActionMasked() == MotionEvent.ACTION_UP) v.post(() -> { if (getView() != null) { focus = index; field.requestFocus(); setKeys(true); } }); return false; });
        }
    }
    /** The loan form used by the calculator and by the comparison loan editor. */
    private void bindForm(View page) {
        formPage = page; binding = true;
        boolean edit = screen.equals("edit");
        bindEditors(page, false, new int[]{R.string.emi_loan_amount, R.string.emi_annual_rate, R.string.emi_tenure});
        controls = new FinanceForm(page, editors, new FinanceForm.Listener() {
            @Override public void onValue(int index, BigDecimal value) { applyValue(index, value); }
            @Override public void onTracking(int index, boolean tracking) {
                if (tracking && keysOpen) { focus = index; editors[index].requestFocus(); }
                else if (!tracking) render();
            }
        });
        for (int id : new int[]{R.id.investment_payout_mode, R.id.investment_step_tile, R.id.investment_frequency, R.id.investment_step_frequency})
            page.findViewById(id).setVisibility(View.GONE);
        page.findViewById(R.id.emi_units).setOnClickListener(v -> show(EmiDialogFragment.choices(R.string.emi_tenure, R.string.emi_years, R.string.emi_months)));
        page.findViewById(R.id.emi_date).setOnClickListener(v -> {
            if (!getChildFragmentManager().isStateSaved() && getChildFragmentManager().findFragmentByTag(AgeDialogFragment.TAG) == null)
                AgeDialogFragment.forDate("emi_date", draft().firstEmi, R.string.emi_first_date).show(getChildFragmentManager(), AgeDialogFragment.TAG);
        });
        FinanceForm.actions(page, R.string.emi_insights, () -> { if (screen.equals("edit")) finishEdit(true); else openInsights(); },
                () -> { if (screen.equals("edit")) show(EmiDialogFragment.choices(R.string.emi_more, R.string.emi_prepayments, R.string.emi_apply, R.string.emi_discard)); else shareText(); });
        if (edit) {
            MaterialButton apply = page.findViewById(R.id.emi_insights), more = page.findViewById(R.id.emi_more);
            apply.setText(R.string.emi_apply); apply.setIcon(null);
            more.setText(R.string.emi_more); more.setIcon(null);
        } else FinanceForm.iconActions(page);
        FinanceForm.keypad(getLayoutInflater(), page.findViewById(R.id.emi_keys), this::keypad);
        page.setTag(R.id.emi_layout, Boolean.TRUE); binding = false; bindOptions(); setKeys(keysOpen); ThemeApplier.apply(page);
    }
    /** The prepayment rule editor keeps its own compact form. */
    private void bindRule(View page) {
        formPage = page; controls = null; binding = true;
        int[] labels = {R.string.emi_rule_amount, R.string.emi_rule_first, R.string.emi_rule_last};
        bindEditors(page, true, labels);
        for (int i = 0; i < 3; i++) text(page, new int[]{R.id.emi_principal_label, R.id.emi_rate_label, R.id.emi_tenure_label}[i], getString(labels[i]));
        text(page, R.id.emi_principal_label, getString(R.string.emi_currency_choice, getString(R.string.emi_rule_amount), formatter().symbol(draft().currency)));
        page.findViewById(R.id.emi_units).setVisibility(View.GONE);
        text(page, R.id.emi_date_label, getString(R.string.emi_rule_frequency));
        page.findViewById(R.id.emi_date).setOnClickListener(v -> show(EmiDialogFragment.choices(R.string.emi_rule_frequency, R.string.emi_once, R.string.emi_every_month, R.string.emi_every_year)));
        page.findViewById(R.id.emi_insights).setOnClickListener(v -> saveRule());
        page.findViewById(R.id.emi_more).setOnClickListener(v -> open("rules"));
        text(page, R.id.emi_insights, getString(R.string.emi_save));
        text(page, R.id.emi_more, getString(R.string.emi_cancel));
        FinanceForm.keypad(getLayoutInflater(), page.findViewById(R.id.emi_keys), this::keypad);
        page.setTag(R.id.emi_layout, Boolean.TRUE); binding = false; bindOptions(); setKeys(keysOpen); ThemeApplier.apply(page);
    }
    /** Currency, unit and date dependent presentation. */
    private void bindOptions() {
        if (formPage == null) return;
        if (screen.equals("rule")) { text(formPage, R.id.emi_date, getString(frequency(ruleInterval))); return; }
        if (controls == null) return;
        controls.configure(0, FinanceFields.amount(requireContext(), R.string.emi_loan_amount,
                R.array.finance_scale_principal, R.array.finance_chips_principal, draft().currency));
        controls.configure(1, FinanceFields.rate(requireContext(), R.string.finance_interest_rate, R.array.finance_scale_emi_rate));
        controls.configure(2, FinanceFields.tenure(requireContext(), R.string.emi_tenure, R.array.finance_scale_emi_years, draft().years));
        FinanceForm.tile(formPage.findViewById(R.id.emi_date), getString(R.string.finance_first_emi_date), formatter().date(draft().firstEmi));
        FinanceForm.tile(formPage.findViewById(R.id.emi_units), getString(R.string.finance_tenure_unit), getString(draft().years ? R.string.emi_years : R.string.emi_months));
    }
    /** A slider or quick-pick value; typed text goes through the editor filters instead. */
    private void applyValue(int index, BigDecimal value) {
        if (editors == null || controls == null) return;
        String next = value.stripTrailingZeros().toPlainString();
        if (keysOpen && focus != index) { focus = index; editors[index].requestFocus(); }
        EditText field = editors[index];
        if (next.contentEquals(field.getText())) return;
        binding = true; field.setText(next); field.setSelection(field.length()); binding = false;
        store(false, index, next);
        controls.sync(index);
        changed();
    }
    private void keypad(int id) {
        if (editors == null) return;
        if (id == R.id.equal) { setKeys(false); return; }
        if (id == R.id.copy) { focus = (focus + 1) % editors.length; editors[focus].requestFocus(); return; }
        EditText field = editors[Math.max(0, Math.min(focus, editors.length - 1))];
        int start = Math.max(0, field.getSelectionStart()), end = Math.max(start, field.getSelectionEnd());
        if (id == R.id.ac) { field.getText().clear(); return; }
        if (id == R.id.backspace) { if (start == end && start > 0) start--; field.getText().delete(start, end); return; }
        String value = id == R.id.dot ? "." : "00";
        int[] digits = {R.id.zero, R.id.one, R.id.two, R.id.three, R.id.four, R.id.five, R.id.six, R.id.seven, R.id.eight, R.id.nine};
        for (int i = 0; i < digits.length; i++) if (id == digits[i]) value = Integer.toString(i);
        field.getText().replace(start, end, value);
    }
    private void setKeys(boolean open) {
        keysOpen = open;
        if (formPage != null) {
            formPage.findViewById(R.id.emi_keys).setVisibility(open ? View.VISIBLE : View.GONE);
            formPage.findViewById(R.id.emi_actions).setVisibility(open ? View.GONE : View.VISIBLE);
            if (open && editors != null) editors[Math.min(focus, editors.length - 1)].requestFocus();
            else if (editors != null) for (EditText field : editors) field.clearFocus();
            if (controls != null) controls.showState(open, focus);
        }
        updateBack();
        renderForm();
    }
    private void changed() {
        revision++; if (calculation != null) calculation.cancel(true);
        resultA = resultB = null; errorA = errorB = 0; if (history != null) history.invalidate();
        main.removeCallbacks(calculateLater);
        // Dragging shows each step immediately; typing is debounced.
        if (controls != null && controls.isTracking()) calculate(); else main.postDelayed(calculateLater, 120);
        render(); persist();
    }
    private static EmiInputs validInputs(EmiDraft d) {
        if (d == null || d.principal.endsWith(".") || d.rate.endsWith(".") || d.tenure.endsWith(".")) return null;
        try { EmiInputs input = d.inputs(); EmiCalculator.validate(input); return input; } catch (RuntimeException invalid) { return null; }
    }
    private void calculate() {
        if (!isAdded() || getView() == null) return;
        EmiInputs inputA = validInputs(a), inputB = validInputs(b); int request = revision, viewEpoch = epoch;
        calculation = CALCULATIONS.submit(() -> {
            EmiResult ra = null, rb = null; int failedA = 0, failedB = 0;
            try { if (inputA != null) ra = EmiCalculator.calculate(inputA); } catch (IllegalArgumentException e) { failedA = "rounding".equals(e.getMessage()) ? R.string.emi_rounding : R.string.emi_check_fields; }
            if (Thread.currentThread().isInterrupted()) return;
            try { if (inputB != null) rb = EmiCalculator.calculate(inputB); } catch (IllegalArgumentException e) { failedB = "rounding".equals(e.getMessage()) ? R.string.emi_rounding : R.string.emi_check_fields; }
            EmiResult finalA = ra, finalB = rb; int finalErrorA = failedA, finalErrorB = failedB;
            main.post(() -> {
                if (getView() == null || request != revision || viewEpoch != epoch) return;
                resultA = finalA; resultB = finalB; errorA = finalErrorA; errorB = finalErrorB; render(); refreshSecondary(); FinanceInsightsDialog.refresh(this);
                if (resultA != null && !screen.equals("edit")) {
                    EmiFormatter f = new EmiFormatter(requireContext());
                    history.update(getString(R.string.emi_history_summary, f.money(a.inputs().principal(), resultA),
                            net.smartlogic.unitconverter.calculator.finance.common.FinanceAmounts.number(requireContext(), resultA.inputs().annualRate()), a.inputs().months()),
                            getString(R.string.emi_monthly) + ": " + f.money(resultA.regularEmi(), resultA), CalculatorCatalog.ID_EMI, a.json().toString());
                    if (restoreHistory) { history.markCurrentAsSaved(); restoreHistory = false; }
                }
                if (tab != 0 && resultA != null && screen.equals("main")) tabs.selectTab(tab);
            });
        });
    }
    private void render() {
        if (!isAdded() || getView() == null) return;
        requireView().setBackgroundColor(ThemeManager.get().background());
        renderForm();
        boolean dragging = controls != null && controls.isTracking();
        if (graphPage != null && chartedResult != resultA && !dragging) { chartedResult = resultA; charts.render(); }
        TabLayout bar = requireView().findViewById(R.id.workspace_tabs);
        var item = bar.getTabAt(1);
        if (item != null) { item.view.setEnabled(shownResult != null); item.view.setAlpha(shownResult == null ? 0.5f : 1f); }
        updateBack();
    }
    private void renderForm() {
        if (!isAdded()) return;
        // The last result stays up while its replacement is calculated.
        boolean pending = result() == null && (editingB ? errorB : errorA) == 0 && validInputs(draft()) != null;
        if (result() != null) shownResult = result(); else if (!pending) shownResult = null;
        if (resumeGraphy && shownResult != null && tabs != null && screen.equals("main")) {
            resumeGraphy = false;
            main.post(() -> { if (tabs != null) tabs.selectTab(1); });
        }
        if (formPage == null) return;
        if (screen.equals("rule")) { renderRuleForm(); return; }
        if (controls == null) return;
        EmiResult r = result(), shown = shownResult; EmiFormatter f = formatter();
        formPage.findViewById(R.id.emi_insights).setEnabled(!screen.equals("edit") || r != null);
        formPage.findViewById(R.id.emi_more).setEnabled(screen.equals("edit") || r != null);
        int failure = editingB ? errorB : errorA;
        boolean changes = !draft().rules.isEmpty() && draft().method == EmiInputs.Method.REDUCE_EMI;
        String label = getString(changes ? R.string.emi_initial_monthly : R.string.emi_monthly);
        String dash = getString(R.string.emi_no_result), value = shown == null ? dash : f.money(shown.regularEmi(), shown);
        text(formPage, R.id.emi_value_label, label);
        text(formPage, R.id.emi_value, value);
        String[] stats = {dash, dash, dash};
        float fraction = 0;
        if (shown != null) {
            stats[0] = f.money(shown.inputs().principal(), shown);
            stats[1] = f.money(shown.totalInterest(), shown);
            stats[2] = f.money(shown.totalPayment(), shown);
            fraction = shown.inputs().principal().floatValue() / shown.totalPayment().floatValue();
        }
        // While typing, a pending card keeps its geometry without showing outdated numbers.
        int visibility = pending && !controls.isTracking() ? View.INVISIBLE : View.VISIBLE;
        FinanceForm.stats(formPage, new String[]{getString(R.string.emi_principal), getString(R.string.emi_interest_paid),
                getString(R.string.finance_total)}, stats, fraction, visibility);
        formPage.findViewById(R.id.emi_value).setVisibility(visibility);
        boolean card = r != null || pending && shown != null;
        String notice = getString(changes ? R.string.emi_changing_payments : R.string.emi_fixed);
        String full = r != null || card && controls.isTracking() ? notice : getString(failure != 0 ? failure : draft().principal.isEmpty() || draft().rate.isEmpty()
                ? R.string.emi_empty : validInputs(draft()) != null ? R.string.emi_loading : R.string.emi_check_fields);
        TextView message = formPage.findViewById(R.id.emi_message);
        if (keysOpen && card) {
            message.setText(FinanceForm.preview(requireContext(), label, value));
            message.setContentDescription(null);
        } else {
            message.setText(full);
            message.setContentDescription(full);
            if (keysOpen && failure == R.string.emi_rounding) message.setText(R.string.emi_rounding_short);
            else if (keysOpen && (failure != 0 || validInputs(draft()) == null && !draft().principal.isEmpty() && !draft().rate.isEmpty())) message.setText(R.string.emi_check_short);
        }
        message.setVisibility(View.VISIBLE);
        ((FinanceFormLayout) formPage.findViewById(R.id.emi_layout)).setResultState(card, keysOpen, !keysOpen && card ? notice : null);
        controls.refreshChips();
    }
    private void renderRuleForm() {
        for (int id : new int[]{R.id.emi_value, R.id.emi_total_interest, R.id.emi_total_payment})
            formPage.findViewById(id).setVisibility(View.GONE);
        formPage.findViewById(R.id.emi_insights).setEnabled(true);
        text(formPage, R.id.emi_value_label, getString(R.string.emi_prepayments)); text(formPage, R.id.emi_value, "");
        text(formPage, R.id.emi_total_interest, ""); text(formPage, R.id.emi_total_payment, ""); text(formPage, R.id.emi_message, getString(R.string.emi_rule_after_payoff));
        formPage.findViewById(R.id.emi_message).setVisibility(View.VISIBLE);
        ((EmiLayout) formPage.findViewById(R.id.emi_layout)).setResultState(false, keysOpen);
    }
    private void bindCharts() {
        charts.bind(graphPage, getString(R.string.emi_calculator), new int[]{R.string.finance_breakdown, R.string.finance_yearly, R.string.emi_balance_chart},
                this::chart, () -> show(EmiDialogFragment.choices(R.string.finance_download_chart, R.string.finance_chart_pdf, R.string.finance_chart_png)));
        FinanceForm.actions(graphPage, R.string.emi_insights, this::openInsights, this::shareText);
        chartedResult = resultA; charts.render();
    }
    private ValueChartData chart(int index) {
        if (resultA == null) return null;
        return index == 0 ? EmiCharts.donut(requireContext(), resultA)
                : index == 1 ? EmiCharts.yearly(requireContext(), resultA) : EmiCharts.outstanding(requireContext(), resultA);
    }
    private void openInsights() { if (resultA == null) insightsMore(); else FinanceInsightsDialog.show(this); }
    @Override public CharSequence insightsTitle() { return getString(R.string.emi_calculator); }
    @Override public CharSequence insightsSummary() {
        if (resultA == null) return "";
        return getString(R.string.finance_pair, getString(R.string.emi_monthly), formatter().money(resultA.regularEmi(), resultA),
                getString(R.string.emi_interest_paid), formatter().money(resultA.totalInterest(), resultA));
    }
    @Override public FinanceInsightsDialog.Table insightsTable(boolean byYear) {
        if (resultA == null) return null;
        String code = resultA.inputs().currencyCode(); EmiFormatter f = formatter();
        List<List<String>> cells = new ArrayList<>(); ArrayList<String> labels = new ArrayList<>();
        for (var item : EmiTableRows.build(resultA, byYear)) {
            String name = item.label(requireContext(), byYear);
            labels.add(name);
            cells.add(java.util.Arrays.asList(name, f.number(item.principal().add(item.extra()), code),
                    f.number(item.interest(), code), f.number(item.closing(), code)));
        }
        return new FinanceInsightsDialog.Table(java.util.Arrays.asList(getString(R.string.emi_period), getString(R.string.emi_principal),
                getString(R.string.emi_interest_paid), getString(R.string.emi_balance)), cells, labels);
    }
    @Override public boolean insightsYearly() { return yearly; }
    @Override public void setInsightsYearly(boolean byYear) { yearly = byYear; persist(); }
    @Override public int insightsPage() { return pageStart; }
    @Override public void setInsightsPage(int row) { pageStart = row; }
    @Override public void insightsDetail(int index) {
        if (resultA == null) return;
        var item = EmiTableRows.build(resultA, yearly).get(index); EmiFormatter f = formatter(); EmiResult r = resultA;
        show(EmiDialogFragment.info(R.string.emi_schedule, getString(R.string.emi_schedule_detail, item.label(requireContext(), yearly), f.money(item.opening(), r), f.money(item.payment(), r), f.money(item.principal(), r), f.money(item.interest(), r), f.money(item.extra(), r), f.money(item.closing(), r), f.money(item.unused(), r))));
    }
    @Override public void insightsMore() { show(EmiDialogFragment.choices(R.string.emi_more, R.string.emi_prepayments, R.string.emi_compare, R.string.emi_report, R.string.emi_share, R.string.emi_reset)); }
    private EmiFormatter formatter() { if (display == null) display = new EmiFormatter(requireContext()); return display; }
    /** Every loan follows the currency chosen in Settings, keeping the typed numbers. */
    private boolean refreshPreferredCurrency() {
        String code = Preferences.getInstance(requireContext()).getPreferredCurrency();
        boolean changed = a.useCurrency(code);
        if (b != null) changed |= b.useCurrency(code);
        if (!changed) return false;
        ruleAmount = net.smartlogic.unitconverter.calculator.finance.common.FinanceAmounts.fit(ruleAmount, code);
        display = null;
        if (editors != null) {
            binding = true; editors[0].setText(screen.equals("rule") ? ruleAmount : draft().principal); binding = false;
        }
        return true;
    }
    private void refreshAppearance() {
        display = null; ThemeApplier.apply(requireView()); bindOptions();
        if (controls != null) controls.showState(keysOpen, focus);
        render(); charts.render(); refreshSecondary(); FinanceInsightsDialog.refresh(this);
    }
    private void choice(int action) {
        if (action == R.string.finance_chart_pdf || action == R.string.finance_chart_png) { charts.export(action == R.string.finance_chart_pdf); return; }
        if (action == R.string.emi_prepayments) {
            try { EmiCalculator.validate(draft().inputs().withoutPrepayments()); open("rules"); }
            catch (RuntimeException invalid) { toast(R.string.emi_invalid); }
        }
        else if (action == R.string.emi_compare) {
            if (resultA == null) { toast(R.string.emi_invalid); return; }
            if (b == null) b = EmiDraft.read(a.json().toString()); editingB = false; open("compare"); changed();
        } else if (action == R.string.emi_report || action == R.string.emi_export_comparison) show(EmiDialogFragment.choices(R.string.emi_choose_export, R.string.emi_pdf, R.string.emi_csv));
        else if (action == R.string.emi_share) show(EmiDialogFragment.choices(R.string.emi_share, R.string.emi_share_text, R.string.emi_share_pdf, R.string.emi_share_csv));
        else if (action == R.string.emi_pdf || action == R.string.emi_csv || action == R.string.emi_share_pdf || action == R.string.emi_share_csv)
            export(action == R.string.emi_pdf || action == R.string.emi_share_pdf, action == R.string.emi_share_pdf || action == R.string.emi_share_csv);
        else if (action == R.string.emi_share_text) shareText();
        else if (action == R.string.emi_reset) show(EmiDialogFragment.confirm(R.string.emi_reset, getString(R.string.emi_reset_question), R.string.emi_clear_field));
        else if (action == R.string.emi_clear_field) { a = new EmiDraft(Preferences.getInstance(requireContext()).getPreferredCurrency()); b = null; editingB = false; tab = 0; pageStart = 0; yearly = false; keysOpen = false; open("main"); changed(); }
        else if (action == R.string.emi_apply) finishEdit(true);
        else if (action == R.string.emi_discard) finishEdit(false);
        else if (action == R.string.emi_years || action == R.string.emi_months) switchUnits(action == R.string.emi_years);
        else if (action == R.string.emi_once || action == R.string.emi_every_month || action == R.string.emi_every_year) { ruleInterval = action == R.string.emi_once ? 0 : action == R.string.emi_every_month ? 1 : 12; bindOptions(); }
        else if (action == R.string.emi_reduce_tenure || action == R.string.emi_reduce_emi) { draft().method = action == R.string.emi_reduce_tenure ? EmiInputs.Method.REDUCE_TENURE : EmiInputs.Method.REDUCE_EMI; changed(); refreshSecondary(); }
        else if (action == R.string.emi_edit_rule) showRule(ruleIndex);
        else if (action == R.string.emi_delete) show(EmiDialogFragment.confirm(R.string.emi_delete, getString(R.string.emi_rule_remove_question), R.string.emi_rule_remove_question));
        else if (action == R.string.emi_rule_remove_question && ruleIndex >= 0 && ruleIndex < draft().rules.size()) { draft().rules.remove(ruleIndex); changed(); refreshSecondary(); }
    }
    private void switchUnits(boolean years) {
        if (draft().years == years) return;
        try {
            BigDecimal value = new BigDecimal(draft().tenure);
            BigDecimal converted = years ? value.divide(new BigDecimal("12")) : value.multiply(new BigDecimal("12"));
            String text = converted.stripTrailingZeros().toPlainString();
            if (text.length() > 10) throw new ArithmeticException();
            draft().years = years; draft().tenure = text; binding = true; editors[2].setText(text); binding = false; bindOptions(); changed();
        } catch (RuntimeException invalid) { toast(R.string.emi_switch_units_error); }
    }
    private void saveSelection() {
        if (editors == null) return;
        int[] caret = screen.equals("rule") ? caretRule : editingB ? caretB : caretA;
        for (int i = 0; i < editors.length; i++) { caret[i*2] = Math.max(0, editors[i].getSelectionStart()); caret[i*2+1] = Math.max(0, editors[i].getSelectionEnd()); }
    }
    private void clearEditorFocus() { if (editors != null) for (EditText editor : editors) editor.clearFocus(); }
    private void open(String destination) {
        saveSelection(); clearEditorFocus(); setKeys(false); screen = destination;
        if (destination.equals("main")) {
            requireView().findViewById(R.id.emi_workspace).setVisibility(View.VISIBLE);
            editingB = false; secondary.removeAllViews(); secondary.setVisibility(View.GONE); formPage = null; editors = null; controls = null;
            if (mainPage != null) bindForm(mainPage);
            if (tabs != null) tabs.selectTab(0);
        } else showSecondary();
        updateBack(); persist();
    }
    private void showSecondary() {
        if (secondary == null) return;
        requireView().findViewById(R.id.emi_workspace).setVisibility(View.INVISIBLE);
        secondary.removeAllViews(); secondary.setVisibility(View.VISIBLE); secondary.setBackgroundColor(ThemeManager.get().background());
        if (screen.equals("edit")) {
            View page = getLayoutInflater().inflate(R.layout.pane_finance_calculate, secondary, false); secondary.addView(page); bindForm(page);
        } else if (screen.equals("rule")) {
            View page = getLayoutInflater().inflate(R.layout.pane_emi_calculate, secondary, false); secondary.addView(page); bindRule(page);
        } else {
            formPage = null; editors = null; controls = null;
            View page = getLayoutInflater().inflate(R.layout.pane_emi_section, secondary, false); secondary.addView(page);
            if (screen.equals("rules")) renderRules(page); else if (screen.equals("compare")) renderComparison(page);
        }
        ThemeApplier.apply(secondary);
    }
    private void refreshSecondary() { if (secondary != null && !screen.equals("main") && !screen.equals("edit") && !screen.equals("rule")) showSecondary(); }
    private LinearLayout header(View page) { return page.findViewById(R.id.emi_header); }
    private LinearLayout footer(View page) { return page.findViewById(R.id.emi_footer); }
    private FrameLayout body(View page) { return page.findViewById(R.id.emi_body); }
    private TextView label(ViewGroup parent, String value) {
        TextView v = (TextView) getLayoutInflater().inflate(R.layout.emi_label, parent, false); v.setText(value); parent.addView(v); return v;
    }
    private MaterialButton button(ViewGroup parent, int label, Runnable action) {
        MaterialButton v = (MaterialButton) getLayoutInflater().inflate(R.layout.emi_action, parent, false); v.setText(label); InteractionFeedbackManager.configure(v); v.setOnClickListener(view -> action.run()); parent.addView(v); return v;
    }
    private LinearLayout row(LinearLayout parent) { LinearLayout row = new LinearLayout(requireContext()); row.setOrientation(LinearLayout.HORIZONTAL); parent.addView(row, new LinearLayout.LayoutParams(-1, -2)); return row; }
    private void equalButtons(LinearLayout row) { for (int i = 0; i < row.getChildCount(); i++) row.getChildAt(i).setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1)); }
    private void renderRules(View page) {
        LinearLayout h = header(page), foot = footer(page); button(h, R.string.emi_back, () -> open(editingB || backup != null ? "edit" : "main"));
        MaterialButton method = button(h, R.string.emi_method, () -> show(EmiDialogFragment.choices(R.string.emi_method, R.string.emi_reduce_tenure, R.string.emi_reduce_emi)));
        method.setText(draft().method == EmiInputs.Method.REDUCE_TENURE ? R.string.emi_reduce_tenure : R.string.emi_reduce_emi);
        List<List<String>> cells = new ArrayList<>(); EmiFormatter f = new EmiFormatter(requireContext());
        for (PrepaymentRule rule : draft().rules) cells.add(java.util.Arrays.asList(getString(R.string.emi_rule_label, f.money(rule.amount(), draft().currency), getString(frequency(rule.interval())), rule.firstMonth(), rule.lastMonth())));
        if (cells.isEmpty()) label(h, getString(R.string.emi_no_rules));
        TextView range = label(foot, ""); FixedTableView table = new FixedTableView(requireContext()); rulesTable = table;
        LinearLayout navigation = row(foot); MaterialButton prev = button(navigation, R.string.emi_previous, table::previous); MaterialButton next = button(navigation, R.string.emi_next, table::next); equalButtons(navigation);
        button(foot, R.string.emi_add_rule, () -> { if (draft().rules.size() >= EmiCalculator.MAX_RULES) toast(R.string.emi_rule_limit); else showRule(-1); });
        table.setData(java.util.Arrays.asList(), cells, rulePage, index -> { ruleIndex = index; show(EmiDialogFragment.choices(R.string.emi_prepayments, R.string.emi_edit_rule, R.string.emi_delete)); },
                () -> { rulePage = table.start(); range.setText(getString(R.string.emi_page_range, cells.isEmpty() ? 0 : table.start() + 1, table.end(), table.count())); prev.setEnabled(table.start() > 0); next.setEnabled(table.end() < table.count()); });
        body(page).addView(table, new FrameLayout.LayoutParams(-1, -1));
    }
    private void showRule(int index) {
        ruleIndex = index; caretRule = new int[]{-1,-1,-1,-1,-1,-1};
        if (index >= 0) { PrepaymentRule r = draft().rules.get(index); ruleAmount = r.amount().toPlainString(); ruleFirst = Integer.toString(r.firstMonth()); ruleLast = Integer.toString(r.lastMonth()); ruleInterval = r.interval(); }
        else { ruleAmount = ""; ruleFirst = "1"; ruleLast = Integer.toString(draft().inputs().months()); ruleInterval = 0; }
        open("rule");
    }
    private void saveRule() {
        try {
            PrepaymentRule rule = new PrepaymentRule(new BigDecimal(ruleAmount), Integer.parseInt(ruleFirst), ruleInterval == 0 ? Integer.parseInt(ruleFirst) : Integer.parseInt(ruleLast), ruleInterval);
            List<PrepaymentRule> prospective = new ArrayList<>(draft().rules);
            if (ruleIndex >= 0) prospective.set(ruleIndex, rule); else prospective.add(rule);
            EmiInputs i = draft().inputs(); if (prospective.size() > EmiCalculator.MAX_RULES) throw new IllegalArgumentException("rules");
            EmiCalculator.validate(new EmiInputs(i.principal(), i.annualRate(), i.months(), i.firstEmi(), i.currencyCode(), i.method(), java.util.Collections.singletonList(rule)));
            draft().rules.clear(); draft().rules.addAll(prospective); open("rules"); changed();
        } catch (RuntimeException invalid) { text(formPage, R.id.emi_message, getString(R.string.emi_rule_error)); }
    }
    private int frequency(int interval) { return interval == 0 ? R.string.emi_once : interval == 1 ? R.string.emi_every_month : R.string.emi_every_year; }
    private void renderComparison(View page) {
        LinearLayout h = header(page), foot = footer(page); button(h, R.string.emi_back, () -> { editingB = false; open("main"); });
        if (resultA == null || resultB == null) { label(h, getString(R.string.emi_missing_comparison)); }
        else {
            EmiFormatter f = new EmiFormatter(requireContext());
            label(h, getString(R.string.emi_loan_a) + " · " + f.money(resultA.regularEmi(), resultA) + "\n" + getString(R.string.emi_loan_b) + " · " + f.money(resultB.regularEmi(), resultB));
            label(h, getString(R.string.emi_interest) + ": " + f.money(resultA.totalInterest(), resultA) + " / " + f.money(resultB.totalInterest(), resultB));
            label(h, getString(R.string.emi_total) + ": " + f.money(resultA.totalPayment(), resultA) + " / " + f.money(resultB.totalPayment(), resultB));
            label(h, getString(R.string.emi_count) + ": " + resultA.installments().size() + " / " + resultB.installments().size());
            label(h, getString(R.string.emi_difference) + ": " + f.money(resultB.totalPayment().subtract(resultA.totalPayment()), resultA) + " · " + (resultB.installments().size() - resultA.installments().size()) + " " + getString(R.string.emi_months));
            LinearLayout dates = new LinearLayout(requireContext()); dates.setOrientation(LinearLayout.VERTICAL);
            label(dates, getString(R.string.emi_payoff) + "\n" + getString(R.string.emi_loan_a) + ": " + f.date(resultA.payoffDate())
                    + "\n" + getString(R.string.emi_loan_b) + ": " + f.date(resultB.payoffDate()));
            body(page).addView(dates, new FrameLayout.LayoutParams(-1, -2));
        }
        LinearLayout edits = row(foot); button(edits, R.string.emi_edit_a, () -> beginEdit(false)); button(edits, R.string.emi_edit_b, () -> beginEdit(true)); equalButtons(edits);
        LinearLayout actions = row(foot); button(actions, R.string.emi_export_comparison, () -> choice(R.string.emi_export_comparison)); button(actions, R.string.emi_share, () -> choice(R.string.emi_share)); equalButtons(actions);
    }
    private void beginEdit(boolean loanB) { editingB = loanB; backup = draft().json().toString(); open("edit"); }
    private void finishEdit(boolean apply) {
        saveSelection();
        if (apply && result() == null) { toast(R.string.emi_invalid); return; }
        if (!apply && backup != null) { if (editingB) b = EmiDraft.read(backup); else a = EmiDraft.read(backup); }
        refreshPreferredCurrency();
        backup = null; editors = null; editingB = false; open("compare"); changed();
    }
    public boolean handleBack() {
        if (keysOpen) { setKeys(false); return true; }
        if (screen.equals("rule")) { open("rules"); return true; }
        if (screen.equals("edit")) { finishEdit(false); return true; }
        if (!screen.equals("main")) { if (screen.equals("rules") && backup != null) open("edit"); else open("main"); return true; }
        if (tab != 0 && tabs != null) { tabs.selectTab(0); return true; }
        return false;
    }
    private void updateBack() { if (back != null) back.setEnabled(isResumed() && !isHidden() && (keysOpen || tab != 0 || !screen.equals("main"))); }
    private void show(EmiDialogFragment dialog) { if (!getChildFragmentManager().isStateSaved() && getChildFragmentManager().findFragmentByTag(EmiDialogFragment.TAG) == null) dialog.showNow(getChildFragmentManager(), EmiDialogFragment.TAG); }
    private void text(View parent, int id, String value) { ((TextView) parent.findViewById(id)).setText(value); }
    private void toast(int message) { if (isAdded()) Toast.makeText(requireContext(), message, Toast.LENGTH_LONG).show(); }
    public void restoreFromHistory(String payload) {
        try { EmiDraft restored = EmiDraft.read(payload); PreferredCurrency.find(requireContext(), restored.currency); if (validInputs(restored) == null) throw new IllegalArgumentException("history"); a = restored; refreshPreferredCurrency(); b = null; editingB = false; backup = null; restoreHistory = true; open("main"); changed(); }
        catch (RuntimeException invalid) { toast(R.string.emi_state_error); }
    }
    private String workspace() {
        try { JSONObject state = new JSONObject().put("a", a.json()).put("tab", tab).put("page", pageStart).put("yearly", yearly).put("focus", focus).put("rule_page", rulePage);
            if (b != null) state.put("b", b.json()); return state.toString();
        } catch (org.json.JSONException impossible) { throw new IllegalStateException(impossible); }
    }
    private void readWorkspace(String text) {
        try { if (text.length() > 70000) return; JSONObject state = new JSONObject(text); EmiDraft restored = EmiDraft.read(state.getJSONObject("a").toString()); PreferredCurrency.find(requireContext(), restored.currency); a = restored;
            if (state.has("b")) { b = EmiDraft.read(state.getJSONObject("b").toString()); if (!b.currency.equals(a.currency)) b = null; }
            tab = Math.max(0, Math.min(1, state.optInt("tab"))); pageStart = Math.max(0, state.optInt("page")); yearly = state.optBoolean("yearly"); focus = Math.max(0, Math.min(2, state.optInt("focus"))); rulePage = Math.max(0, state.optInt("rule_page"));
        } catch (Exception ignored) { /* Keep valid current state; never log loan values. */ }
    }
    private void persist() { if (a != null && isAdded()) Preferences.getInstance(requireContext()).getPreferences().edit().putString(STORAGE, workspace()).apply(); }
    private void shareText() {
        if (resultA == null) { toast(R.string.emi_invalid); return; }
        EmiFormatter f = new EmiFormatter(requireContext()); String text = f.summary(resultA);
        if (screen.equals("compare") && resultB != null) text = getString(R.string.emi_loan_a) + "\n" + text + "\n\n" + getString(R.string.emi_loan_b) + "\n" + f.summary(resultB);
        text = net.smartlogic.unitconverter.helper.ShareHelper.withAppLink(requireContext(), text,
                net.smartlogic.unitconverter.helper.ShareHelper.SURFACE_EMI);
        try { startActivity(Intent.createChooser(new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text), getString(R.string.emi_share))); }
        catch (ActivityNotFoundException e) { toast(R.string.emi_share_error); }
    }
    private void export(boolean pdf, boolean share) {
        if (exportBusy) { toast(R.string.emi_export_busy); return; }
        EmiResult first = resultA, second = screen.equals("compare") ? resultB : null; boolean annual = yearly;
        if (first == null || screen.equals("compare") && second == null) { toast(R.string.emi_invalid); return; }
        exportBusy = true; toast(R.string.emi_export_busy); Context context = requireContext().getApplicationContext(); int viewEpoch = epoch;
        DOCUMENTS.execute(() -> {
            try {
                File prepared = PreparedDocumentFiles.create(context, EXPORT_DIR, EXPORT_PREFIX, pdf ? "pdf" : "csv", out -> {
                    if (pdf) EmiReportRenderer.pdf(context, out, first, second, annual); else EmiReportRenderer.csv(context, out, first, second, annual);
                });
                main.post(() -> {
                    if (!isAdded() || getView() == null || epoch != viewEpoch || isHidden()) { prepared.delete(); exportBusy = false; return; }
                    String mime = pdf ? "application/pdf" : "text/csv";
                    try {
                        if (share) {
                            var uri = FileProvider.getUriForFile(context, context.getPackageName() + ".reports", prepared);
                            Intent intent = new Intent(Intent.ACTION_SEND).setType(mime).putExtra(Intent.EXTRA_STREAM, uri)
                                     .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                            intent.setClipData(ClipData.newRawUri(getString(R.string.emi_report_title), uri));
                            startActivity(Intent.createChooser(intent, getString(R.string.emi_share))); exportBusy = false;
                        } else {
                            pendingExport = prepared.getAbsolutePath();
                            saveDocument.launch(new Intent(Intent.ACTION_CREATE_DOCUMENT).setType(mime).addCategory(Intent.CATEGORY_OPENABLE)
                                    .putExtra(Intent.EXTRA_TITLE, "EMI-" + first.inputs().firstEmi() + (pdf ? ".pdf" : ".csv")));
                        }
                    } catch (RuntimeException failure) { prepared.delete(); pendingExport = null; exportBusy = false; toast(R.string.emi_export_error); }
                });
            } catch (Exception failure) { main.post(() -> { exportBusy = false; toast(R.string.emi_export_error); }); }
        });
    }
    @Override public void onResume() { super.onResume(); if (getView() != null) { if (refreshPreferredCurrency()) changed(); if (restoreSecondary) { restoreSecondary = false; showSecondary(); } refreshAppearance(); } updateBack(); }
    @Override public void onPause() { persist(); super.onPause(); updateBack(); }
    @Override public void onHiddenChanged(boolean hidden) { super.onHiddenChanged(hidden); if (history != null) history.visibilityChanged(); updateBack(); if (!hidden && getView() != null) { if (refreshPreferredCurrency()) changed(); refreshAppearance(); } }
    @Override public void onSaveInstanceState(@NonNull Bundle out) {
        saveSelection(); super.onSaveInstanceState(out); out.putIntArray("caret_a", caretA); out.putIntArray("caret_b", caretB); out.putIntArray("caret_rule", caretRule); out.putString("workspace", workspace()); out.putString("screen", screen); out.putBoolean("keys", keysOpen); out.putString("backup", backup);
        out.putBoolean("editing_b", editingB); out.putString("pending_export", pendingExport); out.putString("rule_amount", ruleAmount); out.putString("rule_first", ruleFirst); out.putString("rule_last", ruleLast); out.putInt("rule_index", ruleIndex); out.putInt("rule_interval", ruleInterval);
        out.putInt("chart", charts.selected()); charts.save(out);
        if (history != null) history.saveState(out);
    }
    @Override public void onDestroyView() {
        persist(); if (history != null) history.invalidate(); epoch++; if (calculation != null) calculation.cancel(true); main.removeCallbacks(calculateLater); ThemeManager.removeListener(themeListener);
        if (tabs != null) tabs.detach(); tabs = null; pager = null; charts.unbind(); chartedResult = shownResult = null; controls = null; display = null; graphPage = null; formPage = null; mainPage = null; secondary = null; editors = null; back.setEnabled(false); rulesTable = null;
        super.onDestroyView();
    }
}
