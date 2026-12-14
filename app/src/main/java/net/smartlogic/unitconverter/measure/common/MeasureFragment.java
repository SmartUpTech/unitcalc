package net.smartlogic.unitconverter.measure.common;

import android.content.Context;
import android.os.Bundle;
import android.view.View;
import android.view.WindowManager;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.StringRes;
import androidx.fragment.app.Fragment;

import net.smartlogic.unitconverter.R;
import net.smartlogic.unitconverter.helper.DatabaseHelper;
import net.smartlogic.unitconverter.helper.Preferences;
import net.smartlogic.unitconverter.model.CalculationHistoryItem;
import net.smartlogic.unitconverter.model.CalculatorCatalog;
import net.smartlogic.unitconverter.theme.ThemeApplier;
import net.smartlogic.unitconverter.theme.ThemeManager;

/**
 * Base of every measure tool. MainActivity handles title, Back, History, Reset, help and restore
 * through this type. Tabs are hidden rather than paused, so sensor work belongs in
 * {@link #onActiveChanged(boolean)}.
 */
public abstract class MeasureFragment extends Fragment {
    private final long openedAt = System.currentTimeMillis();
    private boolean active;
    private CalculationHistoryItem pendingRestore;
    private final ThemeManager.Listener themeListener = theme -> {
        if (getView() == null) return;
        ThemeApplier.apply(getView());
        onThemeChanged();
    };

    /** Stable catalog id, also stored as calculator_id in history. */
    @NonNull public abstract String toolId();

    /** Short how-to text shown by the app bar help action; 0 hides it. */
    @StringRes public abstract int helpRes();

    public void reset() {
    }

    /** Overflow action shared by every tool: stores the newest reading taken in this session. */
    public final void saveToProject() {
        net.smartlogic.unitconverter.measure.projects.SaveToProject.show(requireActivity(), toolId(), openedAt);
    }

    /** Return true when Back was consumed inside the tool. */
    public boolean handleBack() {
        return false;
    }

    /** Override to restore a history row into the tool. */
    protected void onRestore(@NonNull CalculationHistoryItem item) {
    }

    protected void onActiveChanged(boolean active) {
    }

    protected void onThemeChanged() {
    }

    public final void restoreFromHistory(@NonNull CalculationHistoryItem item) {
        if (getView() == null) pendingRestore = item;
        else onRestore(item);
    }

    /** Explicit save used by Hold actions; software tools may use IdleHistoryRecorder instead. */
    protected final void saveHistory(@NonNull String expression, @NonNull String result, @Nullable String payload) {
        Context context = requireContext().getApplicationContext();
        String tool = toolId();
        DatabaseHelper.executeHistoryWork(() -> {
            try (DatabaseHelper database = new DatabaseHelper(context)) {
                database.addHistory(expression, result, tool, payload);
            } catch (RuntimeException error) {
                android.util.Log.e("MeasureFragment", "Unable to save measurement", error);
            }
        });
        Toast.makeText(context, R.string.measure_saved, Toast.LENGTH_SHORT).show();
    }

    @Override public void onViewCreated(@NonNull View view, @Nullable Bundle state) {
        super.onViewCreated(view, state);
        ThemeApplier.apply(view);
        ThemeManager.addListener(themeListener);
        if (pendingRestore != null) {
            CalculationHistoryItem item = pendingRestore;
            pendingRestore = null;
            view.post(() -> { if (getView() != null) onRestore(item); });
        }
    }

    @Override public void onDestroyView() {
        ThemeManager.removeListener(themeListener);
        super.onDestroyView();
    }

    @Override public void onResume() {
        super.onResume();
        updateActive(!isHidden());
    }

    @Override public void onPause() {
        updateActive(false);
        super.onPause();
    }

    @Override public void onHiddenChanged(boolean hidden) {
        super.onHiddenChanged(hidden);
        updateActive(!hidden && isResumed());
    }

    private void updateActive(boolean next) {
        if (next == active) return;
        active = next;
        if (getActivity() != null) {
            android.view.Window window = requireActivity().getWindow();
            if (next && Preferences.getInstance(requireContext()).isMeasureKeepScreenOn()) {
                window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
            } else {
                window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
            }
        }
        onActiveChanged(next);
    }
}
