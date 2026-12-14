package net.smartlogic.unitconverter.calculator.finance.common;

import android.app.Dialog;
import android.graphics.Rect;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.Window;
import android.widget.FrameLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatDialog;
import androidx.core.content.res.ResourcesCompat;
import androidx.core.graphics.ColorUtils;
import androidx.fragment.app.DialogFragment;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentManager;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.button.MaterialButtonToggleGroup;

import net.smartlogic.unitconverter.R;
import net.smartlogic.unitconverter.converter.ConverterPickerDialogFragment;
import net.smartlogic.unitconverter.helper.InteractionFeedbackManager;
import net.smartlogic.unitconverter.theme.CalculatorTheme;
import net.smartlogic.unitconverter.theme.ThemeApplier;
import net.smartlogic.unitconverter.theme.ThemeManager;
import net.smartlogic.unitconverter.widget.FixedTableView;

import java.util.ArrayList;
import java.util.List;

/**
 * The schedule of a finance tool in a centred, paged dialog. It never scrolls: the page size comes
 * from the measured table height. The owning fragment keeps the Monthly/Yearly choice and page, so
 * both survive rotation and theme changes.
 */
public final class FinanceInsightsDialog extends DialogFragment {
    public static final String TAG = "finance_insights";

    /** One view of the schedule; {@code labels} name each row for Jump to period. */
    public record Table(List<String> headings, List<List<String>> rows, ArrayList<String> labels) { }

    /** Implemented by the parent fragment. */
    public interface Source {
        CharSequence insightsTitle();
        CharSequence insightsSummary();
        /** Null while there is no current result. */
        @Nullable Table insightsTable(boolean yearly);
        boolean insightsYearly();
        void setInsightsYearly(boolean yearly);
        int insightsPage();
        void setInsightsPage(int row);
        void insightsDetail(int row);
        void insightsMore();
    }

    private View content;
    private FixedTableView table;

    public static void show(Fragment parent) {
        FragmentManager manager = parent.getChildFragmentManager();
        if (manager.isStateSaved() || manager.findFragmentByTag(TAG) != null) return;
        new FinanceInsightsDialog().showNow(manager, TAG);
    }

    /** Rebinds an open dialog after a recalculation or theme change. */
    public static void refresh(Fragment parent) {
        if (parent.getChildFragmentManager().findFragmentByTag(TAG) instanceof FinanceInsightsDialog dialog) dialog.bind();
    }

    private Source source() { return (Source) requireParentFragment(); }

    @NonNull @Override public Dialog onCreateDialog(@Nullable Bundle state) {
        AppCompatDialog dialog = new AppCompatDialog(requireContext(), R.style.GraphyAlertDialogTheme);
        dialog.supportRequestWindowFeature(Window.FEATURE_NO_TITLE);
        content = LayoutInflater.from(requireContext()).inflate(R.layout.dialog_finance_insights, null);
        dialog.setContentView(content);
        content.findViewById(R.id.finance_dialog_close).setOnClickListener(v -> dismiss());
        ((MaterialButtonToggleGroup) content.findViewById(R.id.finance_dialog_modes))
                .addOnButtonCheckedListener((group, id, checked) -> {
                    boolean yearly = id == R.id.finance_dialog_yearly;
                    if (!checked || yearly == source().insightsYearly()) return;
                    source().setInsightsYearly(yearly);
                    source().setInsightsPage(0);
                    bind();
                });
        click(R.id.finance_dialog_previous, () -> { if (table != null) table.previous(); });
        click(R.id.finance_dialog_next, () -> { if (table != null) table.next(); });
        click(R.id.finance_dialog_jump, () -> {
            Table data = source().insightsTable(source().insightsYearly());
            if (data == null || table == null) return;
            ConverterPickerDialogFragment.forValues(getString(R.string.emi_jump), 1, table.start(),
                    data.labels(), R.string.emi_jump).showFor(this);
        });
        click(R.id.finance_dialog_more, () -> {
            Source source = source();
            dismiss();
            getParentFragmentManager().executePendingTransactions();
            source.insightsMore();
        });
        getChildFragmentManager().setFragmentResultListener(ConverterPickerDialogFragment.RESULT_KEY, this, (key, value) -> {
            if (table != null) table.jump(value.getInt(ConverterPickerDialogFragment.INDEX));
        });
        return dialog;
    }

    private void click(int id, Runnable action) {
        View view = content.findViewById(id);
        InteractionFeedbackManager.configure(view);
        view.setOnClickListener(v -> action.run());
    }

    @Override public void onStart() {
        super.onStart();
        bind();
    }

    @Override public void onDestroyView() {
        content = null;
        table = null;
        super.onDestroyView();
    }

    private void bind() {
        if (content == null || getDialog() == null) return;
        Source source = source();
        boolean yearly = source.insightsYearly();
        ((TextView) content.findViewById(R.id.finance_dialog_title)).setText(source.insightsTitle());
        ((TextView) content.findViewById(R.id.finance_dialog_summary)).setText(source.insightsSummary());
        ((MaterialButtonToggleGroup) content.findViewById(R.id.finance_dialog_modes))
                .check(yearly ? R.id.finance_dialog_yearly : R.id.finance_dialog_monthly);
        FrameLayout body = content.findViewById(R.id.finance_dialog_table);
        body.removeAllViews();
        table = null;
        Table data = source.insightsTable(yearly);
        TextView range = content.findViewById(R.id.finance_dialog_range);
        View previous = content.findViewById(R.id.finance_dialog_previous);
        View next = content.findViewById(R.id.finance_dialog_next);
        content.findViewById(R.id.finance_dialog_jump).setEnabled(data != null);
        if (data == null) {
            range.setText(R.string.emi_loading);
            available(previous, false);
            available(next, false);
        } else {
            FixedTableView current = new FixedTableView(requireContext());
            current.setCompact(true);
            table = current;
            current.setData(data.headings(), data.rows(), source.insightsPage(), source::insightsDetail, () -> {
                if (table != current || !isAdded()) return;
                source.setInsightsPage(current.start());
                range.setText(getString(R.string.emi_page_range, current.start() + 1, current.end(), current.count()));
                available(previous, current.start() > 0);
                available(next, current.end() < current.count());
            });
            body.addView(current, new FrameLayout.LayoutParams(-1, -1));
        }
        applyTheme();
        size();
    }

    /** An icon button has no disabled colour of its own, so it fades. */
    private void available(View arrow, boolean enabled) {
        arrow.setEnabled(enabled);
        arrow.setAlpha(enabled ? 1f : ResourcesCompat.getFloat(getResources(), R.dimen.finance_disabled_alpha));
    }

    private void applyTheme() {
        CalculatorTheme theme = ThemeManager.get();
        ThemeApplier.apply(content);
        GradientDrawable surface = ThemeApplier.roundedFill(theme.background(),
                getResources().getDimension(R.dimen.converter_picker_corner));
        surface.setStroke(getResources().getDimensionPixelSize(R.dimen.theme_outline),
                ColorUtils.setAlphaComponent(theme.secondaryContentColor(), 0x66));
        Window window = requireDialog().getWindow();
        if (window == null) return;
        window.setBackgroundDrawable(new ColorDrawable(android.graphics.Color.TRANSPARENT));
        window.getDecorView().setPadding(0, 0, 0, 0);
        content.setBackground(surface);
    }

    /** As tall as its chrome plus about five rows, within the visible window. */
    private void size() {
        Window window = requireDialog().getWindow();
        if (window == null) return;
        int margin = getResources().getDimensionPixelSize(R.dimen.finance_dialog_margin);
        Rect visible = new Rect();
        requireActivity().getWindow().getDecorView().getWindowVisibleDisplayFrame(visible);
        int width = Math.min(visible.width() - margin * 2,
                getResources().getDimensionPixelSize(R.dimen.finance_dialog_max_width));
        content.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
        View body = content.findViewById(R.id.finance_dialog_table);
        int chrome = content.getMeasuredHeight() - body.getMeasuredHeight();
        int height = Math.min(visible.height() - margin * 2,
                chrome + getResources().getDimensionPixelSize(R.dimen.finance_dialog_table_rows));
        window.setLayout(width, height);
    }
}
