package net.smartlogic.unitconverter.calculator.finance.investment;

import android.app.Application;
import android.os.Looper;
import android.os.SystemClock;
import android.view.MotionEvent;
import android.view.View;
import android.widget.EditText;
import android.widget.TextView;
import net.smartlogic.unitconverter.R;
import net.smartlogic.unitconverter.widget.FinanceParameterView;
import net.smartlogic.unitconverter.widget.ParameterSlider;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.annotation.LooperMode;
import org.robolectric.util.ReflectionHelpers;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import static org.junit.Assert.*;

/** Slider-first input and the two-tab workspace for FD, RD and SIP. */
@RunWith(RobolectricTestRunner.class)
@Config(application = Application.class, sdk = 34, qualifiers = "mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@LooperMode(LooperMode.Mode.PAUSED)
public class FinanceInteractionTest {
    /** Regional settings outlive a test in the shared JVM. */
    @org.junit.After public void restoreRegion() {
        var preferences = net.smartlogic.unitconverter.helper.Preferences.getInstance(
                org.robolectric.RuntimeEnvironment.getApplication());
        preferences.applyRegion("US");
        preferences.resetRegionDefaults();
        preferences.getPreferences().edit().clear().apply();
    }

    private final InvestmentFragmentTest harness = new InvestmentFragmentTest();

    private InvestmentCalculatorFragment launch(InvestmentFragmentTest.Host host, InvestmentInputs.Kind kind) throws Exception {
        var f = harness.launch(host, kind);
        harness.set(f, R.id.emi_principal, "5000");
        harness.set(f, R.id.emi_rate, "8");
        harness.set(f, R.id.emi_tenure, "5");
        harness.drain(f);
        View page = harness.form(f);
        page.forceLayout();
        page.measure(View.MeasureSpec.makeMeasureSpec(412, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(660, View.MeasureSpec.EXACTLY));
        page.layout(0, 0, 412, 660);
        return f;
    }

    private ParameterSlider slider(InvestmentCalculatorFragment f, int id) {
        return ((FinanceParameterView) harness.form(f).findViewById(id)).slider();
    }

    private String text(InvestmentCalculatorFragment f, int id) {
        return ((TextView) harness.form(f).findViewById(id)).getText().toString();
    }

    private void touch(View view, int action, float x) {
        long now = SystemClock.uptimeMillis();
        MotionEvent event = MotionEvent.obtain(now, now, action, x, view.getHeight() / 3f, 0);
        view.dispatchTouchEvent(event);
        event.recycle();
    }

    @Test public void draggingUpdatesTheResultBeforeTheFingerLifts() throws Exception {
        var host = Robolectric.buildActivity(InvestmentFragmentTest.Host.class).setup().visible();
        try {
            var f = launch(host.get(), InvestmentInputs.Kind.SIP);
            String before = text(f, R.id.emi_value);
            ParameterSlider rate = slider(f, R.id.finance_rate);
            touch(rate, MotionEvent.ACTION_DOWN, rate.getWidth() * 0.75f);
            assertTrue(rate.isTracking());
            // No debounce delay is advanced: the calculation is already queued.
            Future<?> work = ReflectionHelpers.getField(f, "calculation");
            work.get(10, TimeUnit.SECONDS);
            Shadows.shadowOf(Looper.getMainLooper()).idle();
            assertEquals(rate.value().stripTrailingZeros().toPlainString(), text(f, R.id.emi_rate));
            assertNotEquals(before, text(f, R.id.emi_value));
            assertEquals(View.VISIBLE, harness.form(f).findViewById(R.id.emi_value).getVisibility());
            touch(rate, MotionEvent.ACTION_UP, rate.getWidth() * 0.75f);
            assertFalse(rate.isTracking());
        } finally { host.pause().stop().destroy(); }
    }

    @Test public void typedValuesOutsideTheSliderRangeAreKeptExactly() throws Exception {
        var host = Robolectric.buildActivity(InvestmentFragmentTest.Host.class).setup().visible();
        try {
            var f = launch(host.get(), InvestmentInputs.Kind.SIP);
            harness.set(f, R.id.emi_principal, "999999999");
            harness.set(f, R.id.emi_rate, "-12.3456");
            harness.set(f, R.id.emi_tenure, "50");
            harness.drain(f);
            assertEquals("999999999", text(f, R.id.emi_principal));
            assertEquals("-12.3456", text(f, R.id.emi_rate));
            assertEquals("50", text(f, R.id.emi_tenure));
            assertNotNull(ReflectionHelpers.getField(f, "result"));
            ParameterSlider amount = slider(f, R.id.finance_amount);
            assertEquals(amount.scale().size() - 1, amount.scale().indexOf(amount.value()));
            assertEquals(0, slider(f, R.id.finance_rate).scale().indexOf(slider(f, R.id.finance_rate).value()));
        } finally { host.pause().stop().destroy(); }
    }

    @Test public void eachFieldOffersItsOwnQuickPicks() throws Exception {
        var host = Robolectric.buildActivity(InvestmentFragmentTest.Host.class).setup().visible();
        try {
            var f = launch(host.get(), InvestmentInputs.Kind.RD);
            android.widget.LinearLayout chips = harness.form(f).findViewById(R.id.finance_chips);
            assertEquals(View.GONE, chips.getVisibility());
            harness.form(f).findViewById(R.id.emi_principal).performClick();
            assertEquals(View.VISIBLE, chips.getVisibility());
            assertEquals(5, chips.getChildCount());
            assertTrue(chips.getChildAt(1).isSelected());
            chips.getChildAt(2).performClick();
            assertEquals("10000", text(f, R.id.emi_principal));
            harness.form(f).findViewById(R.id.emi_rate).performClick();
            assertEquals("15%", ((TextView) chips.getChildAt(4)).getText().toString());
            chips.getChildAt(0).performClick();
            assertEquals("6", text(f, R.id.emi_rate));
            harness.form(f).findViewById(R.id.equal).performClick();
            assertEquals(View.GONE, chips.getVisibility());
        } finally { host.pause().stop().destroy(); }
    }

    @Test public void recurringTenureSliderStepsBySixMonths() throws Exception {
        var host = Robolectric.buildActivity(InvestmentFragmentTest.Host.class).setup().visible();
        try {
            var f = launch(host.get(), InvestmentInputs.Kind.RD);
            ParameterSlider tenure = slider(f, R.id.finance_tenure);
            tenure.performAccessibilityAction(android.view.accessibility.AccessibilityNodeInfo.ACTION_SCROLL_FORWARD, null);
            assertEquals("5.5", text(f, R.id.emi_tenure));
            harness.choose(f, R.string.emi_months);
            assertEquals("66", text(f, R.id.emi_tenure));
            tenure.performAccessibilityAction(android.view.accessibility.AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD, null);
            assertEquals("60", text(f, R.id.emi_tenure));
        } finally { host.pause().stop().destroy(); }
    }

    @Test public void yearlyDetailsAndTabsPersist() throws Exception {
        var host = Robolectric.buildActivity(InvestmentFragmentTest.Host.class).setup().visible();
        try {
            var f = launch(host.get(), InvestmentInputs.Kind.FD);
            var monthly = f.insightsTable(false);
            var yearly = f.insightsTable(true);
            assertEquals(60, monthly.rows().size());
            assertEquals(5, yearly.rows().size());
            assertEquals(4, yearly.headings().size());
            com.google.android.material.tabs.TabLayout tabs = f.requireView().findViewById(R.id.workspace_tabs);
            assertEquals(2, tabs.getTabCount());
            tabs.getTabAt(1).select();
            Shadows.shadowOf(Looper.getMainLooper()).idle();
            android.os.Bundle saved = new android.os.Bundle();
            f.onSaveInstanceState(saved);
            assertEquals(1, saved.getInt("tab"));
        } finally { host.pause().stop().destroy(); }
    }

    @Test public void shortAmountsFollowTheRegionAndEveryCurrencyKeepsItsSymbol() {
        var context = org.robolectric.RuntimeEnvironment.getApplication();
        var preferences = net.smartlogic.unitconverter.helper.Preferences.getInstance(context);
        var amount = new java.math.BigDecimal("1200000");
        preferences.applyRegion("IN");
        preferences.setPreferredCurrency("USD");
        assertEquals("$12L", net.smartlogic.unitconverter.calculator.finance.common.FinanceAmounts
                .compact(context, amount, "$"));
        preferences.applyRegion("US");
        preferences.setPreferredCurrency("INR");
        assertEquals("\u20b91.2M", net.smartlogic.unitconverter.calculator.finance.common.FinanceAmounts
                .compact(context, amount, "\u20b9"));
        var money = new net.smartlogic.unitconverter.calculator.finance.emi.EmiFormatter(context);
        for (var currency : net.smartlogic.unitconverter.helper.PreferredCurrency.choices(context)) {
            String code = currency.getCurrencyISOCode();
            assertTrue(code, money.money(amount, code).contains(money.symbol(code)));
        }
    }

    @Test public void savedDraftsFollowTheSettingsCurrencyAndKeepTheirNumbers() {
        var loan = new net.smartlogic.unitconverter.calculator.finance.emi.EmiDraft("USD");
        loan.principal = "1200.50";
        loan.rules.add(new net.smartlogic.unitconverter.calculator.finance.emi.PrepaymentRule(
                new java.math.BigDecimal("0.25"), 1, 1, 0));
        assertTrue(loan.useCurrency("JPY"));
        assertEquals("1200", loan.principal);
        assertEquals(new java.math.BigDecimal("1"), loan.rules.get(0).amount());
        assertFalse(loan.useCurrency("JPY"));
        var deposit = new net.smartlogic.unitconverter.calculator.finance.investment.InvestmentDraft(
                net.smartlogic.unitconverter.calculator.finance.investment.InvestmentInputs.Kind.FD, "USD");
        deposit.amount = "500000";
        assertTrue(deposit.useCurrency("INR"));
        assertEquals("500000", deposit.amount);
        assertEquals("INR", deposit.currency);
    }

    @Test public void valuesUseTheSeparatorsAndGroupingFromSettings() throws Exception {
        var host = Robolectric.buildActivity(InvestmentFragmentTest.Host.class).setup().visible();
        try {
            var preferences = net.smartlogic.unitconverter.helper.Preferences.getInstance(host.get());
            preferences.applyRegion("IN");
            preferences.setNumberFormat(new net.smartlogic.unitconverter.helper.NumberFormatSettings(
                    ',', ".", net.smartlogic.unitconverter.helper.NumberFormatSettings.INDIAN, 2));
            assertEquals("12.34.567,5", net.smartlogic.unitconverter.calculator.finance.common.FinanceAmounts
                    .number(host.get(), new java.math.BigDecimal("1234567.5")));
        } finally { host.pause().stop().destroy(); }
    }
    @Test public void chartInksStayApartOnEveryTheme() {
        for (var theme : net.smartlogic.unitconverter.theme.CalculatorThemes.all()) {
            double first = androidx.core.graphics.ColorUtils.calculateLuminance(theme.accentContentColor()) + 0.05;
            double second = androidx.core.graphics.ColorUtils.calculateLuminance(theme.secondSeriesColor()) + 0.05;
            org.junit.Assert.assertTrue(theme.id(), Math.max(first, second) / Math.min(first, second) >= 1.5);
        }
    }
}
