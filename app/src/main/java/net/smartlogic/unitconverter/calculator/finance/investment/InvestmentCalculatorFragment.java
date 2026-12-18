package net.smartlogic.unitconverter.calculator.finance.investment;

import android.os.Bundle;
import android.content.Context;
import android.content.Intent;
import android.content.ActivityNotFoundException;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.InputFilter;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.*;
import androidx.activity.OnBackPressedCallback;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.viewpager2.widget.ViewPager2;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.tabs.TabLayout;
import net.smartlogic.unitconverter.R;
import net.smartlogic.unitconverter.calculator.tools.age.AgeDialogFragment;
import net.smartlogic.unitconverter.calculator.finance.common.FinanceAmounts;
import net.smartlogic.unitconverter.calculator.finance.common.FinanceChartPanel;
import net.smartlogic.unitconverter.calculator.finance.common.FinanceFields;
import net.smartlogic.unitconverter.calculator.finance.common.FinanceForm;
import net.smartlogic.unitconverter.calculator.finance.common.FinanceInsightsDialog;
import net.smartlogic.unitconverter.calculator.finance.emi.EmiDialogFragment;
import net.smartlogic.unitconverter.calculator.finance.emi.EmiFormatter;
import net.smartlogic.unitconverter.graphy.chart.ValueChartData;
import net.smartlogic.unitconverter.helper.*;
import net.smartlogic.unitconverter.model.CalculatorCatalog;
import net.smartlogic.unitconverter.theme.ThemeApplier;
import net.smartlogic.unitconverter.theme.ThemeManager;
import net.smartlogic.unitconverter.widget.FinanceFormLayout;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.*;

/** Three independent destinations sharing one fixed-screen investment workspace. */
public final class InvestmentCalculatorFragment extends Fragment implements FinanceInsightsDialog.Source {
    private static final ExecutorService WORK = new ThreadPoolExecutor(1, 1, 0L, TimeUnit.MILLISECONDS,
            new ArrayBlockingQueue<>(3), new ThreadPoolExecutor.DiscardOldestPolicy());
    private final Handler main = new Handler(Looper.getMainLooper());
    private EmiFormatter display;
    private InvestmentDraft draft;
    private InvestmentResult result;
    private InvestmentResult displayedResult;
    private Future<?> calculation;
    private int revision, epoch, focus, tab, pageStart;
    private int[] carets = {-1,-1,-1,-1,-1,-1,-1,-1};
    private boolean binding, keysOpen, yearly, restoring;
    private boolean resumeGraphy;
    private String error;
    private View form, graphPage;
    private EditText[] editors;
    private FinanceForm controls;
    private final FinanceChartPanel charts = new FinanceChartPanel(this);
    private InvestmentResult chartedResult;
    private WorkspaceTabController tabs;
    private IdleHistoryRecorder history;
    private final Runnable calculateLater = this::calculate;
    private final ThemeManager.Listener themeListener = theme -> {
        if (getView() != null) refreshAppearance();
    };
    private final OnBackPressedCallback back = new OnBackPressedCallback(false) {
        @Override public void handleOnBackPressed() { handleBack(); }
    };

    public static InvestmentCalculatorFragment create(InvestmentInputs.Kind kind) {
        InvestmentCalculatorFragment f = new InvestmentCalculatorFragment();
        Bundle args = new Bundle(); args.putString("kind", kind.name()); f.setArguments(args); return f;
    }
    public InvestmentInputs.Kind kind() { return InvestmentInputs.Kind.valueOf(requireArguments().getString("kind")); }
    public static String toolId(InvestmentInputs.Kind kind) {
        return kind == InvestmentInputs.Kind.FD ? CalculatorCatalog.ID_FD : kind == InvestmentInputs.Kind.RD ? CalculatorCatalog.ID_RD : CalculatorCatalog.ID_SIP;
    }
    public static int title(InvestmentInputs.Kind kind) {
        return kind == InvestmentInputs.Kind.FD ? R.string.fd_calculator : kind == InvestmentInputs.Kind.RD ? R.string.rd_calculator : R.string.sip_calculator;
    }
    public static int amountLabel(InvestmentInputs.Kind kind) {
        return kind == InvestmentInputs.Kind.FD ? R.string.emi_principal : kind == InvestmentInputs.Kind.RD ? R.string.investment_deposit : R.string.investment_monthly;
    }
    public static int frequencyLabel(int months) {
        return months == 1 ? R.string.investment_monthly_frequency : months == 3 ? R.string.investment_quarterly
                : months == 6 ? R.string.investment_half_yearly : R.string.investment_yearly;
    }
    private String storage() { return toolId(kind()) + "_workspace_v1"; }
    @Override public void onCreate(@Nullable Bundle saved) {
        super.onCreate(saved);
        draft = fresh();
        String raw = saved == null ? Preferences.getInstance(requireContext()).getPreferences().getString(storage(), null) : saved.getString("draft");
        if (raw != null) {
            try { draft = read(raw); } catch (RuntimeException invalid) { error = "state"; }
        }
        if (saved != null) {
            keysOpen = saved.getBoolean("keys"); focus = saved.getInt("focus"); tab = saved.getInt("tab");
            pageStart = saved.getInt("page"); yearly = saved.getBoolean("yearly");
            charts.select(saved.getInt("chart")); charts.restore(saved);
            int[] restored = saved.getIntArray("carets"); if (restored != null && restored.length == 8) carets = restored;
        }
    }
    private InvestmentDraft fresh() { return new InvestmentDraft(kind(), Preferences.getInstance(requireContext()).getPreferredCurrency()); }
    private InvestmentDraft read(String raw) {
        InvestmentDraft restored = InvestmentDraft.read(raw, kind());
        PreferredCurrency.find(requireContext(), restored.currency);
        restored.useCurrency(Preferences.getInstance(requireContext()).getPreferredCurrency()); return restored;
    }
    @Nullable @Override public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup parent, @Nullable Bundle saved) {
        return inflater.inflate(R.layout.fragment_investment_calculator, parent, false);
    }
    @Override public void onViewCreated(@NonNull View root, @Nullable Bundle saved) {
        epoch++; history = new IdleHistoryRecorder(this, saved);
        requireActivity().getOnBackPressedDispatcher().addCallback(getViewLifecycleOwner(), back);
        getChildFragmentManager().setFragmentResultListener(EmiDialogFragment.RESULT, getViewLifecycleOwner(), (key, data) -> choice(data.getInt("action")));
        getChildFragmentManager().setFragmentResultListener(AgeDialogFragment.RESULT, getViewLifecycleOwner(), (key, data) -> {
            if ("investment_date".equals(data.getString("mode"))) {
                LocalDate date = LocalDate.parse(data.getString("date"));
                if (date.getYear() >= 1900 && date.getYear() <= 2100) { draft.start = date; bindOptions(); changed(); }
            }
        });
        ViewPager2 pager = root.findViewById(R.id.workspace_pager); pager.setOffscreenPageLimit(1);
        pager.setAdapter(new WorkspacePagerAdapter(new int[]{R.layout.pane_finance_calculate, R.layout.pane_finance_graphy}, (position, page) -> {
            if (position == 0) { form = page; bindForm(); }
            else { graphPage = page; bindCharts(); }
            ThemeApplier.apply(page);
        }));
        tab = Math.max(0, Math.min(1, tab));
        int restoredTab = tab;
        // Graphy stays disabled until a result exists, so a restored Graphy tab is reselected then.
        resumeGraphy = restoredTab == 1;
        tabs = new WorkspaceTabController(pager, root.findViewById(R.id.workspace_tabs), new int[]{R.string.tab_calculate, R.string.graphy}, new WorkspaceTabController.Callback() {
            @Override public void onTabSelected(int position) { if (position != 0) setKeys(false); tab = position; updateBack(); }
            @Override public boolean isTabEnabled(int position) { return position == 0 || displayedResult != null; }
        });
        tab = restoredTab;
        ThemeManager.addListener(themeListener); ThemeApplier.apply(root); changed();
    }
    private void bindForm() {
        binding = true;
        boolean sip = kind() == InvestmentInputs.Kind.SIP, fd = kind() == InvestmentInputs.Kind.FD;
        boolean rd = kind() == InvestmentInputs.Kind.RD;
        show(R.id.emi_units, false);
        show(R.id.emi_date, rd);
        show(R.id.investment_payout_mode, fd);
        show(R.id.investment_step_tile, sip);
        show(R.id.investment_frequency, !sip);
        show(R.id.investment_step_frequency, sip);
        editors = new EditText[]{form.findViewById(R.id.emi_principal), form.findViewById(R.id.emi_rate), form.findViewById(R.id.emi_tenure), form.findViewById(R.id.investment_step_value)};
        controls = new FinanceForm(form, editors, new FinanceForm.Listener() {
            @Override public void onValue(int index, BigDecimal value) { applyValue(index, value); }
            @Override public void onTracking(int index, boolean tracking) {
                if (tracking && keysOpen) { focus = index; editors[index].requestFocus(); }
                else if (!tracking) render();
            }
        });
        String[] values = {draft.amount, draft.rate, draft.tenure, draft.stepText()};
        int[] labels = {amountLabel(kind()), sip ? R.string.investment_return : R.string.emi_annual_rate, R.string.emi_tenure, R.string.investment_step};
        for (int n = 0; n < editors.length; n++) {
            int index = n; EditText field = editors[n]; field.setText(values[n]); field.setShowSoftInputOnFocus(false); net.smartlogic.unitconverter.widget.AutoSizeEditText.useCanonicalInput(field);
            field.setContentDescription(getString(labels[n]));
            field.setSelection(carets[n*2] < 0 ? field.length() : Math.min(field.length(), Math.max(0,carets[n*2])),
                    carets[n*2+1] < 0 ? field.length() : Math.min(field.length(), Math.max(0,carets[n*2+1])));
            field.setFilters(new InputFilter[]{(source, start, end, dest, dstart, dend) -> {
                if (binding) return null;
                String next = dest.subSequence(0,dstart).toString() + source.subSequence(start,end) + dest.subSequence(dend,dest.length());
                if (acceptEdit(index, next)) return null;
                toast(R.string.investment_input_rejected); return dest.subSequence(dstart,dend);
            }});
            field.addTextChangedListener(new TextWatcher() {
                public void beforeTextChanged(CharSequence s,int start,int count,int after) { }
                public void onTextChanged(CharSequence s,int start,int before,int count) { }
                public void afterTextChanged(Editable value) {
                    if (binding) return;
                    store(index, value.toString());
                    controls.sync(index);
                    changed();
                }
            });
            field.setOnFocusChangeListener((v, has) -> { if (has) { focus = index; controls.showState(keysOpen, focus); updateSignKey(); } });
            field.setOnClickListener(v -> { focus = index; setKeys(true); });
            field.setOnTouchListener((v, event) -> {
                if (event.getActionMasked() == android.view.MotionEvent.ACTION_UP) {
                    v.post(() -> {
                        if (getView() != null) { focus = index; field.requestFocus(); setKeys(true); }
                    });
                }
                return false;
            });
        }
        // The unit printed in the tenure box doubles as its Years/Months selector.
        TextView unit = (TextView) controls.parameter(2).box().getChildAt(2);
        unit.setMinWidth(getResources().getDimensionPixelSize(R.dimen.converter_touch_target));
        unit.setMinHeight(getResources().getDimensionPixelSize(R.dimen.converter_touch_target));
        unit.setGravity(android.view.Gravity.CENTER_VERTICAL | android.view.Gravity.START);
        unit.setOnClickListener(v -> show(EmiDialogFragment.choices(R.string.emi_tenure, R.string.emi_years, R.string.emi_months)));
        form.findViewById(R.id.emi_date).setOnClickListener(v -> chooseStart());
        form.findViewById(R.id.investment_step_frequency).setOnClickListener(v -> show(EmiDialogFragment.choices(R.string.investment_step_frequency,
                R.string.investment_three_months, R.string.investment_six_months, R.string.investment_twelve_months)));
        com.google.android.material.materialswitch.MaterialSwitch stepUp = form.findViewById(R.id.investment_step_switch);
        stepUp.setOnCheckedChangeListener((button, checked) -> {
            if (binding || checked == draft.stepEnabled) return;
            choice(!checked ? R.string.finance_off
                    : draft.percent ? R.string.finance_step_percent : R.string.finance_step_amount);
        });
        form.findViewById(R.id.investment_step_tile).setOnClickListener(v -> {
            if (draft.stepEnabled) editors[3].performClick(); else stepUp.toggle();
        });
        form.findViewById(R.id.investment_step_unit).setOnClickListener(v -> choice(
                draft.percent ? R.string.finance_step_amount : R.string.finance_step_percent));
        form.findViewById(R.id.investment_payout_mode).setOnClickListener(v -> show(EmiDialogFragment.choices(R.string.investment_payout_mode, R.string.investment_cumulative, R.string.investment_periodic)));
        // Recurring deposits always compound quarterly, so their tile only states it.
        View frequency = form.findViewById(R.id.investment_frequency);
        if (rd) frequency.setClickable(false);
        else frequency.setOnClickListener(v -> show(EmiDialogFragment.choices(draft.periodic ? R.string.investment_payout_frequency : R.string.investment_compounding,
                R.string.investment_monthly_frequency, R.string.investment_quarterly, R.string.investment_half_yearly, R.string.investment_yearly)));
        FinanceForm.actions(form, R.string.investment_details, this::openInsights, this::shareText);
        FinanceForm.iconActions(form);
        FinanceForm.keypad(getLayoutInflater(), form.findViewById(R.id.emi_keys), this::keypad);
        binding = false; bindOptions(); setKeys(keysOpen); render(); ThemeApplier.apply(form);
    }
    private void show(int id, boolean visible) { form.findViewById(id).setVisibility(visible ? View.VISIBLE : View.GONE); }
    private void chooseStart() {
        if (!getChildFragmentManager().isStateSaved() && getChildFragmentManager().findFragmentByTag(AgeDialogFragment.TAG) == null)
            AgeDialogFragment.forDate("investment_date", draft.start, R.string.investment_start).show(getChildFragmentManager(), AgeDialogFragment.TAG);
    }
    private void store(int index, String value) {
        switch (index) {
            case 0 -> draft.amount = value; case 1 -> draft.rate = value; case 2 -> draft.tenure = value;
            default -> { if (draft.percent) draft.stepPercent = value; else draft.stepAmount = value; }
        }
    }
    /** A slider or quick-pick value; typed text goes through the editor filters instead. */
    private void applyValue(int index, BigDecimal value) {
        if (editors == null) return;
        String next = value.stripTrailingZeros().toPlainString();
        if (keysOpen && focus != index) { focus = index; editors[index].requestFocus(); }
        EditText field = editors[index];
        if (next.contentEquals(field.getText())) return;
        binding = true; field.setText(next); field.setSelection(field.length()); binding = false;
        store(index, next);
        controls.sync(index);
        changed();
    }
    private boolean acceptEdit(int index, String next) {
        int scale = index == 1 || index == 3 && draft.percent ? 4 : index == 2 ? 6 : java.util.Currency.getInstance(draft.currency).getDefaultFractionDigits();
        boolean signed = index == 1 && kind() == InvestmentInputs.Kind.SIP;
        if (next.length() > 20 || !next.matches((signed ? "-?" : "") + "[0-9]{0,12}" + (scale > 0 ? "(?:\\.[0-9]{0,"+scale+"})?" : ""))) return false;
        if (next.isEmpty() || next.equals("-") || next.equals(".") || next.equals("-.")) return true;
        BigDecimal value;
        try { value = new BigDecimal(next); } catch (NumberFormatException invalid) { return false; }
        if (index == 1) return value.compareTo(new BigDecimal("100")) <= 0 && value.compareTo(new BigDecimal(signed ? "-99.99" : "0")) >= 0;
        if (index == 2) return value.multiply(BigDecimal.valueOf(draft.years ? 12 : 1)).compareTo(BigDecimal.valueOf(600)) <= 0;
        if (index == 3 && draft.percent) return value.compareTo(new BigDecimal("100")) <= 0;
        return value.compareTo(InvestmentCalculator.MAX_AMOUNT) < 0;
    }
    private void bindOptions() {
        if (form == null || controls == null) return; boolean previous = binding; binding = true;
        boolean sip = kind() == InvestmentInputs.Kind.SIP, fd = kind() == InvestmentInputs.Kind.FD;
        boolean rd = kind() == InvestmentInputs.Kind.RD;
        controls.configure(0, FinanceFields.amount(requireContext(), amountLabel(kind()),
                fd ? R.array.finance_scale_principal : R.array.finance_scale_monthly,
                fd ? R.array.finance_chips_principal : R.array.finance_chips_monthly, draft.currency));
        controls.configure(1, FinanceFields.rate(requireContext(),
                sip ? R.string.finance_expected_return : R.string.finance_interest_rate,
                sip ? R.array.finance_scale_sip_rate : R.array.finance_scale_deposit_rate));
        controls.configure(2, FinanceFields.tenure(requireContext(), sip ? R.string.finance_duration : R.string.emi_tenure,
                fd ? R.array.finance_scale_fd_years : rd ? R.array.finance_scale_rd_years : R.array.finance_scale_sip_years, draft.years));
        controls.parameter(2).box().getChildAt(2).setContentDescription(getString(R.string.finance_tenure_unit) + ": "
                + getString(draft.years ? R.string.emi_years : R.string.emi_months));
        String mark = draft.percent ? getString(R.string.investment_percent) : formatter().symbol(draft.currency);
        controls.configure(3, draft.percent
                ? new FinanceForm.Field(getString(R.string.investment_step), "", mark, null,
                        FinanceForm.decimals(getResources().getStringArray(R.array.finance_chips_step_percent), BigDecimal.ONE),
                        value -> getString(R.string.emi_rate_value, FinanceAmounts.number(requireContext(), value)),
                        value -> getString(R.string.emi_rate_value, FinanceAmounts.number(requireContext(), value)))
                : new FinanceForm.Field(getString(R.string.investment_step), mark, "", null,
                        FinanceForm.decimals(getResources().getStringArray(R.array.finance_chips_monthly), BigDecimal.ONE),
                        value -> FinanceAmounts.compact(requireContext(), value, mark), value -> formatter().money(value, draft.currency)));
        FinanceForm.tile(form.findViewById(R.id.emi_date), getString(R.string.investment_start), formatter().date(draft.start));
        FinanceForm.tile(form.findViewById(R.id.investment_payout_mode), getString(R.string.emi_interest_paid),
                getString(draft.periodic ? R.string.investment_periodic : R.string.investment_cumulative));
        FinanceForm.tile(form.findViewById(R.id.investment_frequency),
                getString(!rd && draft.periodic ? R.string.finance_payout_every : R.string.finance_compounding),
                getString(rd ? R.string.investment_quarterly : frequencyLabel(draft.frequency)));
        MaterialButton every = form.findViewById(R.id.investment_step_frequency);
        FinanceForm.tile(every, getString(R.string.finance_step_every), getString(draft.stepMonths == 3 ? R.string.investment_three_months
                : draft.stepMonths == 6 ? R.string.investment_six_months : R.string.investment_twelve_months));
        every.setEnabled(draft.stepEnabled);
        editors[3].setEnabled(draft.stepEnabled);
        // Kept in the layout when off so the tile keeps its height.
        editors[3].setVisibility(draft.stepEnabled ? View.VISIBLE : View.INVISIBLE);
        ((net.smartlogic.unitconverter.widget.AutoSizeEditText) editors[3]).setGrouped();
        ((com.google.android.material.materialswitch.MaterialSwitch) form.findViewById(R.id.investment_step_switch))
                .setChecked(draft.stepEnabled);
        TextView kindOfStep = form.findViewById(R.id.investment_step_unit);
        show(R.id.investment_step_unit, draft.stepEnabled);
        kindOfStep.setText(getString(R.string.finance_choice_mark, mark));
        kindOfStep.setContentDescription(getString(R.string.finance_annual_step_up) + ": "
                + getString(draft.percent ? R.string.finance_step_percent : R.string.finance_step_amount));
        binding = previous;
    }
    private void choice(int action) {
        if (action == R.string.emi_reset) {
            show(EmiDialogFragment.confirm(R.string.investment_reset, getString(R.string.investment_reset_confirm), R.string.investment_reset)); return;
        }
        if (action == R.string.finance_assumptions) { assumptions(); return; }
        if (action == R.string.investment_start) { chooseStart(); return; }
        if (action == R.string.finance_chart_pdf || action == R.string.finance_chart_png) { charts.export(action == R.string.finance_chart_pdf); return; }
        if (action == R.string.finance_off) {
            draft.stepEnabled = false; if (focus == 3) { focus = 0; editors[0].requestFocus(); }
        } else if (action == R.string.finance_step_percent || action == R.string.finance_step_amount) {
            saveCarets(); draft.stepEnabled = true; draft.percent = action == R.string.finance_step_percent;
            if (editors != null) { binding = true; editors[3].setText(draft.stepText()); editors[3].setSelection(editors[3].length()); binding = false; }
        } else if (action == R.string.investment_reset) { draft = fresh(); pageStart = tab = focus = 0; yearly = false; carets = new int[]{-1,-1,-1,-1,-1,-1,-1,-1};
            if (form != null) { binding = true; String[] values={draft.amount,draft.rate,draft.tenure,draft.stepText()}; for (int n=0;n<4;n++) editors[n].setText(values[n]); binding = false; }
            if (tabs != null) tabs.selectTab(0); setKeys(false);
        } else if (action == R.string.emi_years || action == R.string.emi_months) {
            boolean years = action == R.string.emi_years;
            if (years != draft.years) {
                try {
                    String converted = "";
                    if (!draft.tenure.isEmpty()) {
                        int months = new BigDecimal(draft.tenure).multiply(BigDecimal.valueOf(draft.years ? 12 : 1)).intValueExact();
                        if (months < 1 || months > 600) throw new ArithmeticException();
                        converted = years ? new BigDecimal(months).divide(new BigDecimal("12")).stripTrailingZeros().toPlainString() : Integer.toString(months);
                    }
                    draft.years = years; draft.tenure = converted; binding = true; editors[2].setText(converted); binding = false;
                } catch (ArithmeticException invalid) { toast(R.string.emi_switch_units_error); return; }
            }
        } else if (action == R.string.investment_three_months) draft.stepMonths=3;
        else if (action == R.string.investment_six_months) draft.stepMonths=6;
        else if (action == R.string.investment_twelve_months) draft.stepMonths=12;
        else if (action == R.string.investment_monthly_frequency) draft.frequency=1;
        else if (action == R.string.investment_quarterly) draft.frequency=3;
        else if (action == R.string.investment_half_yearly) draft.frequency=6;
        else if (action == R.string.investment_yearly) draft.frequency=12;
        else if (action == R.string.investment_cumulative) draft.periodic=false;
        else if (action == R.string.investment_periodic) draft.periodic=true;
        bindOptions(); changed();
    }
    private void updateSignKey() {
        if (form == null) return;
        TextView key = form.findViewById(R.id.double_zero);
        boolean sign = kind() == InvestmentInputs.Kind.SIP && focus == 1;
        key.setText(sign ? getString(R.string.investment_sign) : getString(R.string.double_zero));
        key.setContentDescription(sign ? getString(R.string.investment_change_sign) : key.getText());
    }
    private void keypad(int id) {
        if (id == R.id.equal) { setKeys(false); return; }
        if (id == R.id.copy) { focus = (focus + 1) % (kind() == InvestmentInputs.Kind.SIP && draft.stepEnabled ? 4 : 3); editors[focus].requestFocus(); return; }
        EditText field = editors[Math.max(0,Math.min(3,focus))]; if (!field.isEnabled()) return;
        int start=Math.max(0,field.getSelectionStart()), end=Math.max(start,field.getSelectionEnd());
        if (id == R.id.ac) { field.getText().clear(); return; }
        if (id == R.id.backspace) { if (start==end && start>0) start--; field.getText().delete(start,end); return; }
        if (id == R.id.double_zero && kind() == InvestmentInputs.Kind.SIP && focus == 1) {
            if (field.getText().toString().startsWith("-")) field.getText().delete(0,1); else field.getText().insert(0,"-"); return;
        }
        String value = id==R.id.dot ? "." : "00";
        int[] ids={R.id.zero,R.id.one,R.id.two,R.id.three,R.id.four,R.id.five,R.id.six,R.id.seven,R.id.eight,R.id.nine};
        for(int n=0;n<ids.length;n++) if(id==ids[n]) value=Integer.toString(n);
        // A new step-up starts at zero; the first digit typed replaces it.
        if (field.getId() == R.id.investment_step_value && !".".equals(value) && "0".contentEquals(field.getText())) {
            start = 0; end = 1;
        }
        field.getText().replace(start,end,value);
    }
    private void setKeys(boolean open) {
        saveCarets(); keysOpen=open;
        if(form!=null) {
            form.findViewById(R.id.emi_keys).setVisibility(open?View.VISIBLE:View.GONE);
            form.findViewById(R.id.emi_actions).setVisibility(open?View.GONE:View.VISIBLE);
            if (open) editors[Math.max(0,Math.min(focus,editors.length-1))].requestFocus(); else for(EditText e:editors) e.clearFocus();
            if (controls != null) controls.showState(open, focus);
            updateSignKey();
            render();
        }
        updateBack();
    }
    private void changed() {
        revision++; if(calculation!=null) calculation.cancel(true);
        result=null; error=null; if(history!=null) history.invalidate();
        main.removeCallbacks(calculateLater);
        // Dragging shows each step immediately; typing is debounced.
        if (controls != null && controls.isTracking()) calculate(); else main.postDelayed(calculateLater,120);
        render(); persist();
    }
    private void calculate() {
        if(getView()==null) return;
        InvestmentInputs input;
        try { input=draft.inputs(); InvestmentCalculator.validate(input); }
        catch(RuntimeException invalid) { error=invalid.getMessage(); render(); return; }
        int request=revision, viewEpoch=epoch; String payload=draft.json();
        calculation=WORK.submit(() -> {
            InvestmentResult computed=null; String failure=null;
            try { computed=InvestmentCalculator.calculate(input); }
            catch(CancellationException cancelled) { return; }
            catch(IllegalArgumentException invalid) { failure=invalid.getMessage(); }
            InvestmentResult value=computed; String invalid=failure;
            main.post(() -> {
                if(getView()==null || viewEpoch!=epoch || revision!=request) return;
                result=value; error=invalid; render(); FinanceInsightsDialog.refresh(this);
                if(result!=null) {
                    history.update(getString(R.string.investment_history, formatter().money(input.amount(),input.currency()), FinanceAmounts.number(requireContext(), input.annualRate()),input.months()),
                            getString(R.string.investment_metric,getString(kind()==InvestmentInputs.Kind.SIP?R.string.investment_future:R.string.investment_maturity),formatter().money(result.maturity(),input.currency())),toolId(kind()),payload);
                    if(restoring) { history.markCurrentAsSaved(); restoring=false; }
                    if(tabs!=null && tab!=0) tabs.selectTab(tab);
                }
            });
        });
    }
    private int errorLabel() {
        return switch (error == null ? "" : error) {
            case "state" -> R.string.investment_restore_error;
            case "amount" -> R.string.investment_amount_error;
            case "rate" -> kind() == InvestmentInputs.Kind.SIP
                    ? R.string.investment_sip_rate_error : R.string.investment_rate_error;
            case "tenure" -> R.string.investment_tenure_error;
            case "step" -> R.string.investment_step_error;
            case "overflow" -> R.string.investment_overflow_error;
            default -> R.string.investment_calculation_error;
        };
    }
    private void render() {
        if(getView()==null) return;
        requireView().setBackgroundColor(ThemeManager.get().background());
        boolean empty=draft.amount.isEmpty() || draft.rate.isEmpty() || draft.tenure.isEmpty();
        boolean pending = result == null && !empty && error == null;
        if (result != null) displayedResult = result; else if (!pending) displayedResult = null;
        if (resumeGraphy && displayedResult != null && tabs != null) {
            resumeGraphy = false;
            main.post(() -> { if (tabs != null) tabs.selectTab(1); });
        }
        if(form!=null && controls!=null) renderForm(empty, pending);
        boolean dragging = controls != null && controls.isTracking();
        if (graphPage != null && chartedResult != result && !dragging) { chartedResult = result; charts.render(); }
        TabLayout bar=requireView().findViewById(R.id.workspace_tabs);
        var item=bar.getTabAt(1);
        if(item!=null) { item.view.setEnabled(displayedResult!=null); item.view.setAlpha(displayedResult==null?.5f:1f); }
        updateBack();
    }
    private void renderForm(boolean empty, boolean pending) {
        InvestmentResult shown = result != null ? result : displayedResult;
        boolean sip = kind()==InvestmentInputs.Kind.SIP, fd = kind()==InvestmentInputs.Kind.FD;
        String label = getString(sip?R.string.investment_future:R.string.investment_maturity);
        String dash = getString(R.string.emi_no_result), value = shown==null?dash:money(shown.maturity());
        text(R.id.emi_value_label,label);
        text(R.id.emi_value,value);
        String[] captions = {getString(sip?R.string.finance_invested:fd?R.string.finance_deposit:R.string.finance_deposits),
                getString(sip?R.string.finance_gains:R.string.emi_interest_paid),
                getString(sip?R.string.finance_growth:R.string.finance_yield)};
        String[] stats = {dash, dash, dash};
        float fraction = 0;
        if (shown != null) {
            stats[0] = money(shown.invested());
            stats[1] = money(shown.interest());
            stats[2] = sip ? getString(R.string.finance_multiple, FinanceAmounts.number(requireContext(),
                    shown.maturity().divide(shown.invested(), 2, java.math.RoundingMode.HALF_EVEN)))
                    : getString(R.string.emi_rate_value, FinanceAmounts.number(requireContext(),
                    shown.annualYield().setScale(2, java.math.RoundingMode.HALF_EVEN)));
            fraction = shown.invested().floatValue() / shown.invested().add(shown.interest().max(BigDecimal.ZERO)).floatValue();
        }
        // While typing, a pending card keeps its geometry without showing outdated numbers.
        int visibility = pending && !controls.isTracking() ? View.INVISIBLE : View.VISIBLE;
        FinanceForm.stats(form, captions, stats, fraction, visibility);
        form.findViewById(R.id.emi_value).setVisibility(visibility);
        String notice = getString(sip?R.string.investment_sip_notice:kind()==InvestmentInputs.Kind.RD?R.string.investment_rd_notice:draft.periodic?R.string.investment_periodic_notice:R.string.investment_estimate);
        if (draft.periodic && fd && shown != null) notice += "\n" + getString(R.string.investment_metric,
                getString(R.string.investment_receipts), money(shown.receipts()));
        String full = result!=null || pending && controls.isTracking() ? notice
                : getString(empty?R.string.investment_empty:error==null?R.string.emi_loading:errorLabel());
        TextView message = form.findViewById(R.id.emi_message);
        if (keysOpen && shown != null && (result != null || pending)) {
            message.setText(FinanceForm.preview(requireContext(), label, value));
            message.setContentDescription(null);
        } else {
            message.setText(keysOpen ? getString(empty ? R.string.investment_complete_short
                    : "overflow".equals(error) ? R.string.investment_overflow_short : R.string.investment_check_short) : full);
            message.setContentDescription(full);
        }
        message.setVisibility(View.VISIBLE);
        ((FinanceFormLayout) form.findViewById(R.id.emi_layout)).setResultState(result != null || pending, keysOpen,
                !keysOpen && (result != null || pending) ? notice : null);
        form.findViewById(R.id.emi_more).setEnabled(result != null);
        // Errors stay associated with their field, without replacing entered text.
        for(int n=0;n<editors.length;n++) {
            String field=new String[]{"amount","rate","tenure","step"}[n];
            editors[n].setError(!empty && field.equals(error)?getString(errorLabel()):null);
        }
        controls.refreshChips();
    }
    private void bindCharts() {
        InvestmentInputs.Kind kind = kind();
        int[] labels = kind == InvestmentInputs.Kind.FD
                ? new int[]{R.string.finance_breakdown, R.string.finance_yearly_growth, R.string.finance_timeline}
                : kind == InvestmentInputs.Kind.RD
                ? new int[]{R.string.finance_breakdown, R.string.finance_yearly, R.string.finance_growth}
                : new int[]{R.string.finance_growth, R.string.finance_breakdown, R.string.finance_yearly};
        charts.bind(graphPage, getString(title(kind)), labels, this::chart, () -> show(EmiDialogFragment.choices(
                R.string.finance_download_chart, R.string.finance_chart_pdf, R.string.finance_chart_png)));
        FinanceForm.actions(graphPage, R.string.investment_details, this::openInsights, this::shareText);
        chartedResult = result; charts.render();
    }
    private ValueChartData chart(int index) {
        if (result == null) return null;
        Context context = requireContext();
        return switch (kind()) {
            case FD -> index == 0 ? InvestmentCharts.donut(context, result)
                    : index == 1 ? InvestmentCharts.growth(context, result) : InvestmentCharts.timeline(context, result);
            case RD -> index == 0 ? InvestmentCharts.donut(context, result)
                    : index == 1 ? InvestmentCharts.yearly(context, result) : InvestmentCharts.timeline(context, result);
            default -> index == 0 ? InvestmentCharts.growth(context, result)
                    : index == 1 ? InvestmentCharts.donut(context, result) : InvestmentCharts.yearly(context, result);
        };
    }
    private void openInsights() { if (result == null) insightsMore(); else FinanceInsightsDialog.show(this); }
    @Override public CharSequence insightsTitle() { return getString(title(kind())); }
    @Override public CharSequence insightsSummary() {
        if (result == null) return "";
        return getString(R.string.finance_pair,
                getString(kind()==InvestmentInputs.Kind.SIP?R.string.investment_future:R.string.investment_maturity), money(result.maturity()),
                getString(kind()==InvestmentInputs.Kind.SIP?R.string.finance_gains:R.string.emi_interest_paid), money(result.interest()));
    }
    @Override public FinanceInsightsDialog.Table insightsTable(boolean byYear) {
        if (result == null) return null;
        boolean sip = kind()==InvestmentInputs.Kind.SIP, payout = result.inputs().periodic() && kind()==InvestmentInputs.Kind.FD;
        List<String> headings = java.util.Arrays.asList(getString(R.string.emi_period),
                getString(sip?R.string.finance_invested:R.string.finance_deposit),
                getString(sip?R.string.finance_gains:R.string.emi_interest_paid),
                getString(sip?R.string.investment_balance:payout?R.string.investment_payout:R.string.emi_balance));
        List<List<String>> cells = new ArrayList<>(); ArrayList<String> labels = new ArrayList<>();
        for (InvestmentPeriod p : periods(result, byYear)) {
            String name = byYear?getString(R.string.investment_year,(p.month()-1)/12+1):formatter().period(p.date());
            labels.add(name);
            cells.add(java.util.Arrays.asList(name, number(sip?p.invested():p.contribution()),
                    number(sip?p.balance().subtract(p.invested()):p.interest()), number(payout?p.payout():p.balance())));
        }
        return new FinanceInsightsDialog.Table(headings, cells, labels);
    }
    private String number(BigDecimal value) { return formatter().number(value, draft.currency); }
    @Override public boolean insightsYearly() { return yearly; }
    @Override public void setInsightsYearly(boolean byYear) { yearly = byYear; }
    @Override public int insightsPage() { return pageStart; }
    @Override public void setInsightsPage(int row) { pageStart = row; }
    @Override public void insightsDetail(int index) {
        if (result == null) return;
        var p = periods(result, yearly).get(index);
        show(EmiDialogFragment.info(R.string.emi_schedule,getString(R.string.investment_period_detail,
                formatter().date(p.date()),money(p.contribution()),money(p.invested()),money(p.interest()),money(p.payout()),money(p.balance()))));
    }
    @Override public void insightsMore() {
        show(kind()==InvestmentInputs.Kind.FD
                ? EmiDialogFragment.choices(R.string.emi_more, R.string.investment_start, R.string.finance_assumptions, R.string.emi_reset)
                : EmiDialogFragment.choices(R.string.emi_more, R.string.finance_assumptions, R.string.emi_reset));
    }
    private void refreshAppearance() {
        display = null; ThemeApplier.apply(requireView()); bindOptions();
        if (controls != null) controls.showState(keysOpen, focus);
        render(); charts.render(); FinanceInsightsDialog.refresh(this);
    }
    static List<InvestmentPeriod> periods(InvestmentResult r,boolean yearly) {
        if(!yearly)return r.periods();List<InvestmentPeriod> rows=new ArrayList<>();
        for(int n=0;n<r.periods().size();n+=12) {
            BigDecimal contribution=BigDecimal.ZERO,interest=BigDecimal.ZERO,payout=BigDecimal.ZERO;
            int end=Math.min(n+12,r.periods().size());
            for(int m=n;m<end;m++){var p=r.periods().get(m);contribution=contribution.add(p.contribution());interest=interest.add(p.interest());payout=payout.add(p.payout());}
            var last=r.periods().get(end-1);rows.add(new InvestmentPeriod(last.month(),last.date(),contribution,last.invested(),interest,payout,last.balance()));
        }
        return rows;
    }
    private void assumptions() {
        String detail=getString(R.string.investment_assumptions)+"\n\n"+getString(kind()==InvestmentInputs.Kind.SIP?R.string.investment_sip_assumptions:kind()==InvestmentInputs.Kind.RD?R.string.investment_rd_assumptions:R.string.investment_fd_assumptions);
        show(EmiDialogFragment.info(title(kind()),detail));
    }
    private void shareText() {
        if (result == null) return;
        StringBuilder summary = new StringBuilder(getString(title(kind())));
        summary.append("\n").append(getString(R.string.investment_history,
                money(result.inputs().amount()), FinanceAmounts.number(requireContext(), result.inputs().annualRate()), result.inputs().months()));
        boolean sip = result.inputs().kind() == InvestmentInputs.Kind.SIP;
        line(summary, sip ? R.string.investment_future : R.string.investment_maturity, money(result.maturity()));
        line(summary, sip ? R.string.investment_invested : R.string.investment_total_deposits, money(result.invested()));
        line(summary, sip ? R.string.investment_gains : R.string.investment_interest, money(result.interest()));
        if (result.inputs().periodic() && result.inputs().kind() == InvestmentInputs.Kind.FD)
            line(summary, R.string.investment_receipts, money(result.receipts()));
        if (!sip) line(summary, result.inputs().periodic() ? R.string.investment_reinvestment_yield : R.string.investment_yield,
                getString(R.string.emi_rate_value, FinanceAmounts.number(requireContext(),
                        result.annualYield().setScale(2, java.math.RoundingMode.HALF_EVEN))));
        summary.append("\n").append(getString(sip ? R.string.investment_sip_notice : result.inputs().kind() == InvestmentInputs.Kind.RD
                ? R.string.investment_rd_notice : result.inputs().periodic() ? R.string.investment_periodic_notice : R.string.investment_estimate));
        try { startActivity(Intent.createChooser(new Intent(Intent.ACTION_SEND).setType("text/plain")
                .putExtra(Intent.EXTRA_TEXT, net.smartlogic.unitconverter.helper.ShareHelper.withAppLink(requireContext(),
                        summary.toString(), net.smartlogic.unitconverter.helper.ShareHelper.SURFACE_INVESTMENT)), getString(R.string.emi_share))); }
        catch (ActivityNotFoundException unavailable) { toast(R.string.emi_share_error); }
    }
    private void line(StringBuilder summary, int label, String value) {
        summary.append("\n").append(getString(R.string.investment_metric, getString(label), value));
    }
    public void restoreFromHistory(String payload) {
        try {
            InvestmentDraft restored=read(payload); InvestmentCalculator.validate(restored.inputs());
            draft=restored; restoring=true;tab=pageStart=focus=0;
            if(form!=null){binding=true;String[] values={draft.amount,draft.rate,draft.tenure,draft.stepText()};for(int n=0;n<4;n++)editors[n].setText(values[n]);binding=false;bindOptions();}
            setKeys(false);if(tabs!=null)tabs.selectTab(0);changed();
        } catch(RuntimeException invalid){toast(R.string.investment_restore_error);}
    }
    public boolean handleBack(){if(keysOpen){setKeys(false);return true;}if(tab!=0&&tabs!=null){tabs.selectTab(0);return true;}return false;}
    private void updateBack(){back.setEnabled(isResumed()&&!isHidden()&&(keysOpen||tab!=0));}
    private void saveCarets(){if(editors!=null)for(int n=0;n<4;n++){carets[n*2]=editors[n].getSelectionStart();carets[n*2+1]=editors[n].getSelectionEnd();}}
    private void persist(){if(draft!=null&&isAdded())Preferences.getInstance(requireContext()).getPreferences().edit().putString(storage(),draft.json()).apply();}
    private void text(int id,String value){((TextView)form.findViewById(id)).setText(value);}
    private EmiFormatter formatter(){if(display==null)display=new EmiFormatter(requireContext());return display;}
    private String money(BigDecimal value){return formatter().money(value,draft.currency);}
    private void toast(int message){if(isAdded())Toast.makeText(requireContext(),message,Toast.LENGTH_SHORT).show();}
    private void show(EmiDialogFragment dialog){if(!getChildFragmentManager().isStateSaved()&&getChildFragmentManager().findFragmentByTag(EmiDialogFragment.TAG)==null)dialog.showNow(getChildFragmentManager(),EmiDialogFragment.TAG);}
    private boolean refreshPreferredCurrency() {
        if (!draft.useCurrency(Preferences.getInstance(requireContext()).getPreferredCurrency())) return false;
        if (editors != null) {
            binding = true; editors[0].setText(draft.amount); editors[3].setText(draft.stepText()); binding = false;
        }
        bindOptions();
        return true;
    }
    @Override public void onResume(){super.onResume();display=null;if(getView()!=null){boolean currencyChanged=refreshPreferredCurrency();ThemeApplier.apply(requireView());if(currencyChanged)changed();else refreshAppearance();}updateBack();}
    @Override public void onPause(){persist();super.onPause();updateBack();}
    @Override public void onHiddenChanged(boolean hidden){super.onHiddenChanged(hidden);if(history!=null)history.visibilityChanged();updateBack();if(!hidden&&getView()!=null){display=null;boolean currencyChanged=refreshPreferredCurrency();ThemeApplier.apply(requireView());if(currencyChanged)changed();else refreshAppearance();}}
    @Override public void onSaveInstanceState(@NonNull Bundle out){saveCarets();super.onSaveInstanceState(out);out.putString("draft",draft.json());out.putBoolean("keys",keysOpen);out.putInt("focus",focus);out.putInt("tab",tab);out.putInt("page",pageStart);out.putBoolean("yearly",yearly);out.putIntArray("carets",carets);out.putInt("chart",charts.selected());charts.save(out);if(history!=null)history.saveState(out);}
    @Override public void onDestroyView(){persist();epoch++;if(calculation!=null)calculation.cancel(true);main.removeCallbacks(calculateLater);if(history!=null)history.invalidate();ThemeManager.removeListener(themeListener);if(tabs!=null)tabs.detach();tabs=null;charts.unbind();chartedResult=null;display=null;displayedResult=null;form=graphPage=null;editors=null;controls=null;back.setEnabled(false);super.onDestroyView();}
}
