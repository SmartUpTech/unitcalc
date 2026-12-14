package net.smartlogic.unitconverter.calculator.finance.emi;

import android.app.Application;
import android.os.Bundle;
import android.os.Looper;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.TextView;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import net.smartlogic.unitconverter.R;
import net.smartlogic.unitconverter.helper.Preferences;
import net.smartlogic.unitconverter.theme.ThemeManager;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.*;
import org.robolectric.util.ReflectionHelpers;
import java.time.Duration;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(application = Application.class, sdk = 34, qualifiers = "mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@LooperMode(LooperMode.Mode.PAUSED)
public class EmiFragmentTest {
    public static class Host extends AppCompatActivity {
        @Override public void onCreate(Bundle state) {
            setTheme(R.style.AppTheme); super.onCreate(state);
            FrameLayout frame = new FrameLayout(this); frame.setId(12345); setContentView(frame);
        }
    }
    private EmiCalculatorFragment launch(Host activity) throws Exception {
        RuntimeEnvironment.setFontScale(1f);
        ThemeManager.init(activity);
        Preferences.getInstance(activity).getPreferences().edit().remove("emi_workspace_v1").apply();
        EmiCalculatorFragment f = new EmiCalculatorFragment(); activity.getSupportFragmentManager().beginTransaction().add(12345, f).commitNow();
        layout(activity); drain(f);
        set(f, R.id.emi_principal, "1000000"); set(f, R.id.emi_rate, "8.5"); set(f, R.id.emi_tenure, "20"); drain(f); return f;
    }
    private void layout(Host a) {
        View root = a.getWindow().getDecorView();
        root.measure(View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(1920, View.MeasureSpec.EXACTLY));
        root.layout(0, 0, 1080, 1920); org.robolectric.Shadows.shadowOf(Looper.getMainLooper()).idle();
    }
    private void drain(EmiCalculatorFragment f) throws Exception {
        org.robolectric.Shadows.shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(200));
        Future<?> work = ReflectionHelpers.getField(f, "calculation"); if (work != null) work.get(10, TimeUnit.SECONDS);
        org.robolectric.Shadows.shadowOf(Looper.getMainLooper()).idle();
    }
    private View form(EmiCalculatorFragment f) { return ReflectionHelpers.getField(f, "formPage"); }
    private void set(EmiCalculatorFragment f, int id, String value) { ((EditText) form(f).findViewById(id)).setText(value); }
    private void menu(EmiCalculatorFragment f, int index) {
        EmiDialogFragment menu = (EmiDialogFragment) f.getChildFragmentManager().findFragmentByTag(EmiDialogFragment.TAG);
        assertNotNull(menu); AlertDialog dialog = (AlertDialog) menu.requireDialog(); dialog.getListView().performItemClick(null, index, index);
    }
    /** Insights opens the schedule dialog, whose More button holds the loan actions. */
    private void openMore(EmiCalculatorFragment f) {
        form(f).findViewById(R.id.emi_insights).performClick();
        androidx.fragment.app.DialogFragment insights = (androidx.fragment.app.DialogFragment)
                f.getChildFragmentManager().findFragmentByTag("finance_insights");
        assertNotNull(insights); insights.requireDialog().findViewById(R.id.finance_dialog_more).performClick();
        org.robolectric.Shadows.shadowOf(Looper.getMainLooper()).idle();
    }
    private View text(View view, String value) {
        if (view instanceof TextView t && t.getText().toString().equals(value)) return view;
        if (view instanceof ViewGroup group) for (int i = 0; i < group.getChildCount(); i++) { View found = text(group.getChildAt(i), value); if (found != null) return found; }
        return null;
    }
    @Test public void quickPicksFollowTheActiveFieldAndSliderValuesReachTheDraft() throws Exception {
        var controller = Robolectric.buildActivity(Host.class).setup().visible();
        try {
            EmiCalculatorFragment f = launch(controller.get());
            android.widget.LinearLayout chips = form(f).findViewById(R.id.finance_chips);
            form(f).findViewById(R.id.emi_principal).performClick();
            assertEquals(5, chips.getChildCount());
            assertTrue("The matching quick pick is selected", chips.getChildAt(2).isSelected());
            chips.getChildAt(1).performClick(); drain(f);
            assertEquals("500000", ((EditText) form(f).findViewById(R.id.emi_principal)).getText().toString());
            form(f).findViewById(R.id.emi_rate).performClick();
            assertEquals("6%", ((TextView) chips.getChildAt(0)).getText().toString());
            form(f).findViewById(R.id.copy).performClick();
            assertTrue(((TextView) chips.getChildAt(4)).getText().toString().startsWith("20 "));
            chips.getChildAt(2).performClick(); drain(f);
            assertEquals("5", ((EmiDraft) ReflectionHelpers.getField(f, "a")).tenure);
        } finally { controller.pause().stop().destroy(); }
    }
    @Test public void insightsPagesByMonthAndYearAndSurvivesRecreation() throws Exception {
        var controller = Robolectric.buildActivity(Host.class).setup().visible();
        try {
            EmiCalculatorFragment f = launch(controller.get());
            form(f).findViewById(R.id.emi_insights).performClick();
            androidx.fragment.app.DialogFragment dialog = insights(f);
            String monthly = range(dialog);
            assertTrue(monthly, monthly.startsWith("1–") && monthly.endsWith("of 240"));
            press(dialog, R.id.finance_dialog_next);
            assertFalse(range(dialog).startsWith("1–"));
            press(dialog, R.id.finance_dialog_yearly);
            assertTrue(range(dialog), range(dialog).startsWith("1–") && !range(dialog).endsWith("of 240"));
            press(dialog, R.id.finance_dialog_next);
            String page = range(dialog);
            controller.recreate(); layout(controller.get());
            EmiCalculatorFragment restored = (EmiCalculatorFragment) controller.get().getSupportFragmentManager().findFragmentById(12345);
            drain(restored);
            assertEquals(true, ReflectionHelpers.getField(restored, "yearly"));
            assertEquals(page, range(insights(restored)));
        } finally { controller.pause().stop().destroy(); }
    }
    private androidx.fragment.app.DialogFragment insights(EmiCalculatorFragment f) {
        var dialog = (androidx.fragment.app.DialogFragment) f.getChildFragmentManager().findFragmentByTag("finance_insights");
        assertNotNull(dialog); settle(dialog); return dialog;
    }
    private void settle(androidx.fragment.app.DialogFragment dialog) {
        View root = dialog.requireDialog().getWindow().getDecorView();
        for (int pass = 0; pass < 3; pass++) {
            root.forceLayout();
            root.measure(View.MeasureSpec.makeMeasureSpec(388, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(560, View.MeasureSpec.EXACTLY));
            root.layout(0, 0, 388, 560);
            org.robolectric.Shadows.shadowOf(Looper.getMainLooper()).idle();
        }
    }
    private void press(androidx.fragment.app.DialogFragment dialog, int id) {
        dialog.requireDialog().findViewById(id).performClick(); settle(dialog);
    }
    private String range(androidx.fragment.app.DialogFragment dialog) {
        return ((TextView) dialog.requireDialog().findViewById(R.id.finance_dialog_range)).getText().toString();
    }
    @Test public void onlyCalculateAndGraphyTabsRestore() throws Exception {
        var controller = Robolectric.buildActivity(Host.class).setup().visible();
        try {
            EmiCalculatorFragment f = launch(controller.get());
            com.google.android.material.tabs.TabLayout tabs = f.requireView().findViewById(R.id.workspace_tabs);
            assertEquals(2, tabs.getTabCount());
            tabs.getTabAt(1).select(); layout(controller.get()); drain(f);
            controller.recreate(); layout(controller.get());
            EmiCalculatorFragment restored = (EmiCalculatorFragment) controller.get().getSupportFragmentManager().findFragmentById(12345);
            drain(restored); layout(controller.get());
            assertEquals(Integer.valueOf(1), ReflectionHelpers.<Integer>getField(restored, "tab"));
            assertEquals(1, ((com.google.android.material.tabs.TabLayout) restored.requireView().findViewById(R.id.workspace_tabs)).getSelectedTabPosition());
        } finally { controller.pause().stop().destroy(); }
    }
    @Test public void everyThemeAndScaledFontFitsBothCalculatorStates() throws Exception {
        var controller = Robolectric.buildActivity(Host.class).setup().visible();
        try {
            EmiCalculatorFragment f = launch(controller.get());
            for (var theme : net.smartlogic.unitconverter.theme.CalculatorThemes.all()) {
                ReflectionHelpers.setStaticField(ThemeManager.class, "current", theme);
                fits(f, theme.id(), 1f, 412, 660);
            }
            for (var font : net.smartlogic.unitconverter.theme.Appearance.Font.values()) {
                Preferences.getInstance(controller.get()).getPreferences().edit()
                        .putString(net.smartlogic.unitconverter.theme.Appearance.FONT, font.name()).apply();
                for (float scale : new float[]{1f, 1.3f}) {
                    fits(f, font.name(), scale, 412, 660);
                    fits(f, font.name(), scale, 360, 600);
                    fits(f, font.name(), scale, 800, 400);
                    // Smaller phones and larger display sizes.
                    fits(f, font.name(), scale, 360, 528);
                    fits(f, font.name(), scale, 320, 528);
                }
                fits(f, font.name(), 1f, 360, 408);
                fits(f, font.name(), 1f, 320, 408);
            }
        } finally {
            // Preferences and the theme outlive this test in the shared JVM.
            Preferences.getInstance(controller.get()).getPreferences().edit()
                    .remove(net.smartlogic.unitconverter.theme.Appearance.FONT).apply();
            ReflectionHelpers.setStaticField(ThemeManager.class, "current",
                    net.smartlogic.unitconverter.theme.CalculatorThemes.PORCELAIN_WHITE);
            RuntimeEnvironment.setFontScale(1f); controller.pause().stop().destroy();
        }
    }
    private void fits(EmiCalculatorFragment f, String name, float scale, int width, int height) throws Exception {
        RuntimeEnvironment.setFontScale(scale);
        for (boolean keys : new boolean[]{false, true}) {
            net.smartlogic.unitconverter.theme.ThemeApplier.apply(f.requireView());
            if (keys) form(f).findViewById(R.id.emi_principal).performClick(); else f.handleBack();
            View page = form(f);
            for (int pass = 0; pass < 2; pass++) {
                page.forceLayout();
                page.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY));
                page.layout(0, 0, width, height);
            }
            var content = (net.smartlogic.unitconverter.widget.FinanceFormLayout) page.findViewById(R.id.emi_layout);
            String state = name + " " + scale + " " + width + "x" + height + (keys ? " keys" : " idle");
            assertTrue(state + " reclaim=" + content.reclaimLevel(), content.fitsViewport());
            android.graphics.Bitmap bitmap = android.graphics.Bitmap.createBitmap(width, height, android.graphics.Bitmap.Config.ARGB_8888);
            page.draw(new android.graphics.Canvas(bitmap));
            java.io.File file = new java.io.File("build/reports/emi/finance-" + state.replace(' ', '-') + ".png");
            file.getParentFile().mkdirs();
            try (var out = new java.io.FileOutputStream(file)) { bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, out); }
            bitmap.recycle();
        }
        f.handleBack();
    }
    @Test public void liveResultInvalidationPrepaymentsAndNestedExportMenus() throws Exception {
        var controller = Robolectric.buildActivity(Host.class).setup().visible();
        try {
            EmiCalculatorFragment f = launch(controller.get()); assertNotNull(ReflectionHelpers.getField(f, "resultA"));
            ((EditText) form(f).findViewById(R.id.emi_principal)).performClick();
            assertEquals(View.VISIBLE, form(f).findViewById(R.id.emi_keys).getVisibility());
            assertEquals(View.GONE, form(f).findViewById(R.id.emi_summary).getVisibility());
            form(f).findViewById(R.id.equal).performClick();
            assertEquals(View.GONE, form(f).findViewById(R.id.emi_keys).getVisibility());
            assertEquals(View.VISIBLE, form(f).findViewById(R.id.emi_summary).getVisibility());
            EditText rate = form(f).findViewById(R.id.emi_rate);
            rate.getText().replace(0, rate.length(), "101"); assertEquals("8.5", rate.getText().toString());
            rate.getText().replace(0, rate.length(), "8.50001"); assertEquals("8.5", rate.getText().toString());
            EditText principal = form(f).findViewById(R.id.emi_principal);
            principal.getText().replace(0, principal.length(), "1000000000000"); assertEquals("1000000", principal.getText().toString());
            principal.getText().replace(1, 4, "NaN"); assertEquals("1000000", principal.getText().toString());
            set(f, R.id.emi_rate, ""); assertNull(ReflectionHelpers.getField(f, "resultA")); drain(f);
            assertEquals("—", ((TextView) form(f).findViewById(R.id.emi_value)).getText().toString());
            assertEquals(View.GONE, form(f).findViewById(R.id.emi_summary).getVisibility());
            assertFalse(form(f).findViewById(R.id.emi_more).isEnabled());
            set(f, R.id.emi_rate, "8.5"); drain(f);
            principal.performClick(); set(f, R.id.emi_principal, "1"); drain(f);
            View root = f.requireView();
            for (int pass = 0; pass < 3; pass++) {
                root.forceLayout();
                root.measure(View.MeasureSpec.makeMeasureSpec(360, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(528, View.MeasureSpec.EXACTLY));
                root.layout(0, 0, 360, 528); root.getViewTreeObserver().dispatchOnPreDraw();
            }
            assertTrue("Rounding guidance must leave the editor usable: available=" + form(f).getMeasuredHeight()
                    + " fields=" + form(f).findViewById(R.id.finance_parameters).getMeasuredHeight()
                    + " summary=" + form(f).findViewById(R.id.emi_summary).getMeasuredHeight()
                    + " keys=" + form(f).findViewById(R.id.emi_keys).getMeasuredHeight()
                    + " message=" + ((TextView) form(f).findViewById(R.id.emi_message)).getText(),
                    ((net.smartlogic.unitconverter.widget.FinanceFormLayout) form(f).findViewById(R.id.emi_layout)).fitsViewport());
            set(f, R.id.emi_principal, "1000000"); drain(f); f.handleBack();
            openMore(f); menu(f, 0);
            assertEquals("rules", ReflectionHelpers.getField(f, "screen"));
            text(f.requireView().findViewById(R.id.emi_secondary), f.getString(R.string.emi_add_rule)).performClick();
            set(f, R.id.emi_principal, "10000"); set(f, R.id.emi_rate, "12"); form(f).findViewById(R.id.emi_insights).performClick(); drain(f);
            EmiResult result = ReflectionHelpers.getField(f, "resultA"); assertTrue(result.interestSaved().signum() > 0);
            f.handleBack(); openMore(f); menu(f, 2);
            // Selecting Save report opens a second dialog after the first menu is removed.
            EmiDialogFragment export = (EmiDialogFragment) f.getChildFragmentManager().findFragmentByTag(EmiDialogFragment.TAG);
            assertNotNull(export); assertEquals(2, ((AlertDialog) export.requireDialog()).getListView().getAdapter().getCount());
        } finally { controller.pause().stop().destroy(); }
    }
    @Test public void comparisonEditsAndRecreationKeepIndependentScenariosAndSelection() throws Exception {
        var controller = Robolectric.buildActivity(Host.class).setup().visible();
        try {
            EmiCalculatorFragment f = launch(controller.get());
            openMore(f); menu(f, 1); drain(f);
            text(f.requireView().findViewById(R.id.emi_secondary), f.getString(R.string.emi_edit_b)).performClick();
            set(f, R.id.emi_rate, "8"); drain(f); form(f).findViewById(R.id.emi_insights).performClick(); drain(f);
            EmiDraft a = ReflectionHelpers.getField(f, "a"), b = ReflectionHelpers.getField(f, "b"); assertEquals("8.5", a.rate); assertEquals("8", b.rate);
            f.handleBack(); EditText amount = form(f).findViewById(R.id.emi_principal); amount.setSelection(1, 4);
            Bundle saved = new Bundle(); f.onSaveInstanceState(saved); assertEquals(1, saved.getIntArray("caret_a")[0]); assertEquals(4, saved.getIntArray("caret_a")[1]);
            controller.recreate(); layout(controller.get());
            EmiCalculatorFragment restored = (EmiCalculatorFragment) controller.get().getSupportFragmentManager().findFragmentById(12345); drain(restored);
            assertEquals("8.5", ((EmiDraft) ReflectionHelpers.getField(restored, "a")).rate);
            assertEquals("8", ((EmiDraft) ReflectionHelpers.getField(restored, "b")).rate);
            assertEquals(1, ((EditText) form(restored).findViewById(R.id.emi_principal)).getSelectionStart());
        } finally { controller.pause().stop().destroy(); }
    }
}
