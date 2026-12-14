package net.smartlogic.unitconverter.measure.ruler;

import android.os.Bundle;
import android.util.DisplayMetrics;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.button.MaterialButtonToggleGroup;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import net.smartlogic.unitconverter.R;
import net.smartlogic.unitconverter.helper.IdleHistoryRecorder;
import net.smartlogic.unitconverter.helper.Preferences;
import net.smartlogic.unitconverter.measure.common.ExactMath;
import net.smartlogic.unitconverter.measure.common.MeasureFragment;
import net.smartlogic.unitconverter.model.CalculationHistoryItem;
import net.smartlogic.unitconverter.model.CalculatorCatalog;
import net.smartlogic.unitconverter.theme.ThemeApplier;

import java.math.BigDecimal;

public final class RulerFragment extends MeasureFragment {
    private static final int[] RATIOS = {50, 20, 48, 100, 200};
    private RulerView ruler;
    private IdleHistoryRecorder history;
    private BigDecimal pitch;
    private boolean calibrated;
    private boolean calibrating;
    private boolean locked;
    private boolean scaled;
    private int ratio;
    private int[] restoredSpan;

    @NonNull @Override public String toolId() { return CalculatorCatalog.ID_RULER; }
    @Override public int helpRes() { return R.string.ruler_help; }

    @Nullable @Override public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
            @Nullable Bundle state) {
        history = new IdleHistoryRecorder(this, state);
        if (state != null) {
            scaled = state.getBoolean("ruler_scaled");
            ratio = state.getInt("ruler_ratio");
            locked = state.getBoolean("ruler_locked");
            restoredSpan = state.getIntArray("ruler_span");
        }
        return inflater.inflate(R.layout.fragment_ruler, container, false);
    }

    @Override public void onViewCreated(@NonNull View view, @Nullable Bundle state) {
        ruler = view.findViewById(R.id.ruler_view);
        MaterialButtonToggleGroup mode = view.findViewById(R.id.ruler_mode);
        mode.check(scaled ? R.id.ruler_mode_scale : R.id.ruler_mode_actual);
        mode.addOnButtonCheckedListener((group, id, checked) -> {
            if (!checked) return;
            boolean next = id == R.id.ruler_mode_scale;
            if (next) pickScale();
            scaled = next;
            render();
        });
        view.findViewById(R.id.ruler_mode_scale).setOnClickListener(v -> {
            if (scaled) pickScale();
        });
        view.findViewById(R.id.ruler_lock).setOnClickListener(v -> {
            locked = !locked;
            render();
        });
        view.findViewById(R.id.ruler_calibrate).setOnClickListener(v -> calibrate());
        loadPitch();
        ruler.setListener(this::render);
        super.onViewCreated(view, state);
        if (restoredSpan != null) {
            int[] span = restoredSpan;
            ruler.post(() -> { if (ruler != null) ruler.setSpan(span[0], span[1]); });
        }
        render();
    }

    private BigDecimal reportedPitch() {
        DisplayMetrics metrics = getResources().getDisplayMetrics();
        float dpi = metrics.ydpi > 50 ? metrics.ydpi : metrics.densityDpi;
        return new BigDecimal("25.4").divide(BigDecimal.valueOf(dpi), java.math.MathContext.DECIMAL64);
    }

    /** A saved calibration is only valid for the display density it was made at. */
    private void loadPitch() {
        Preferences preferences = Preferences.getInstance(requireContext());
        float saved = preferences.getRulerMmPerPixel();
        calibrated = saved > 0
                && preferences.getRulerDensity() == getResources().getDisplayMetrics().densityDpi;
        pitch = calibrated ? new BigDecimal(Float.toString(saved)) : reportedPitch();
    }

    private void calibrate() {
        if (!calibrating) {
            calibrating = true;
            locked = false;
            render();
            return;
        }
        int[] span = ruler.span();
        int pixels = Math.abs(span[1] - span[0]);
        if (pixels > 0) {
            BigDecimal next = RulerMath.pitchFromCard(pixels);
            if (RulerMath.plausiblePitch(next, reportedPitch())) {
                Preferences.getInstance(requireContext()).setRulerCalibration(next.floatValue(),
                        getResources().getDisplayMetrics().densityDpi);
                calibrating = false;
                loadPitch();
                render();
                return;
            }
        }
        calibrating = false;
        Toast.makeText(requireContext(), R.string.ruler_card_rejected, Toast.LENGTH_LONG).show();
        render();
    }

    private void pickScale() {
        String[] labels = getResources().getStringArray(R.array.ruler_scales);
        androidx.appcompat.app.AlertDialog dialog = new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.ruler_scale)
                .setSingleChoiceItems(labels, ratio, (d, which) -> {
                    ratio = which;
                    d.dismiss();
                    render();
                })
                .show();
        ThemeApplier.applyDialog(dialog);
    }

    private String format(BigDecimal value, int places) {
        return Preferences.getInstance(requireContext()).getRegionalProfile().numbers
                .format(ExactMath.round(value, places));
    }

    private void render() {
        View view = getView();
        if (view == null || ruler == null) return;
        ThemeApplier.apply(view);
        view.setBackgroundColor(net.smartlogic.unitconverter.theme.ThemeManager.get().background());
        String[] labels = getResources().getStringArray(R.array.ruler_scales);
        ((MaterialButton) view.findViewById(R.id.ruler_mode_scale))
                .setText(getString(R.string.ruler_scale_value, labels[ratio]));
        MaterialButton lock = view.findViewById(R.id.ruler_lock);
        lock.setText(locked ? R.string.ruler_unlock : R.string.ruler_lock);
        lock.setEnabled(!calibrating);
        ((MaterialButton) view.findViewById(R.id.ruler_calibrate))
                .setText(calibrating ? R.string.ruler_save_card : R.string.ruler_calibrate);
        TextView badge = view.findViewById(R.id.ruler_badge);
        badge.setText(calibrating ? R.string.ruler_card_steps
                : calibrated ? R.string.ruler_calibrated : R.string.ruler_uncalibrated);
        ruler.setPitch(pitch.floatValue());
        ruler.setLocked(locked);
        int[] span = ruler.span();
        BigDecimal millimetres = RulerMath.millimetres(span[1] - span[0], pitch);
        String approx = calibrated ? "" : "≈ ";
        String top;
        String bottom;
        if (scaled) {
            BigDecimal metres = RulerMath.realMetres(millimetres, RATIOS[ratio]);
            top = approx + getString(R.string.ruler_metres, format(metres, 2));
            bottom = approx + getString(R.string.ruler_feet,
                    format(ExactMath.convert(metres, "m", "ft"), 2));
        } else {
            top = approx + getString(R.string.ruler_inches, format(RulerMath.inches(millimetres), 2));
            bottom = approx + getString(R.string.ruler_cm, format(millimetres.movePointLeft(1), 2));
        }
        if (calibrating) {
            top = "";
            bottom = "";
        }
        ruler.setReadout(top, bottom);
        if (calibrating || millimetres.signum() == 0) {
            history.invalidate();
        } else {
            String label = scaled ? getString(R.string.ruler_scale_value, labels[ratio])
                    : getString(R.string.ruler_actual);
            history.update(label, top + " · " + bottom, toolId(),
                    (scaled ? 1 : 0) + "|" + ratio + "|" + span[0] + "|" + span[1]);
        }
    }

    @Override protected void onRestore(@NonNull CalculationHistoryItem item) {
        String payload = item.payload();
        if (payload == null || ruler == null) return;
        String[] parts = payload.split("\\|");
        if (parts.length != 4) return;
        try {
            scaled = "1".equals(parts[0]);
            ratio = Math.floorMod(Integer.parseInt(parts[1]), RATIOS.length);
            int a = Integer.parseInt(parts[2]);
            int b = Integer.parseInt(parts[3]);
            ((MaterialButtonToggleGroup) requireView().findViewById(R.id.ruler_mode))
                    .check(scaled ? R.id.ruler_mode_scale : R.id.ruler_mode_actual);
            ruler.post(() -> {
                if (ruler == null) return;
                ruler.setSpan(a, b);
                history.markCurrentAsSaved();
            });
        } catch (NumberFormatException invalid) {
            android.util.Log.w("RulerFragment", "Unreadable history row", invalid);
        }
    }

    @Override public void reset() {
        if (ruler == null) return;
        calibrating = false;
        locked = false;
        ruler.resetSpan();
    }

    @Override public boolean handleBack() {
        if (!calibrating) return false;
        calibrating = false;
        render();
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
        out.putBoolean("ruler_scaled", scaled);
        out.putInt("ruler_ratio", ratio);
        out.putBoolean("ruler_locked", locked);
        if (ruler != null) out.putIntArray("ruler_span", ruler.span());
        if (history != null) history.saveState(out);
    }

    @Override public void onDestroyView() {
        if (ruler != null) restoredSpan = ruler.span();
        if (history != null) {
            history.invalidate();
            getLifecycle().removeObserver(history);
        }
        ruler = null;
        super.onDestroyView();
    }
}
