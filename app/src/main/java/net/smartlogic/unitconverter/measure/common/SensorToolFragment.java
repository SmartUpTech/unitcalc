package net.smartlogic.unitconverter.measure.common;

import android.os.Bundle;
import android.view.HapticFeedbackConstants;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.DrawableRes;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.StringRes;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.button.MaterialButtonToggleGroup;

import net.smartlogic.unitconverter.R;
import net.smartlogic.unitconverter.helper.Preferences;
import net.smartlogic.unitconverter.theme.CalculatorTheme;
import net.smartlogic.unitconverter.theme.ThemeManager;

import java.util.Locale;
import java.util.concurrent.TimeUnit;

/** One screen for every sensor tool: modes, readout, gauge, three stats, status and two actions. */
public abstract class SensorToolFragment extends MeasureFragment implements MotionSensorSource.Listener {
    private static final long CALIBRATION_VALID_MS = TimeUnit.DAYS.toMillis(30);
    private static final long TICK_GAP_MS = 800;

    protected MotionSensorSource source;
    protected GaugeView gauge;
    protected int mode;
    protected boolean held;
    private MaterialButtonToggleGroup modes;
    private TextView value, caption, badge;
    private long lastTick;

    private static int[] modeIds() {
        return new int[]{R.id.measure_mode_a, R.id.measure_mode_b, R.id.measure_mode_c};
    }

    private static int actionId(int index) {
        return index == 0 ? R.id.measure_action_a : R.id.measure_action_b;
    }

    protected boolean needsHeading() {
        return false;
    }

    /** Called once the shared views exist. */
    protected abstract void onBind();

    /** Redraw from the latest readings; called after mode, hold or theme changes. */
    protected abstract void render();

    @Nullable @Override public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
            @Nullable Bundle state) {
        return inflater.inflate(R.layout.fragment_measure_sensor, container, false);
    }

    @Override public void onViewCreated(@NonNull View view, @Nullable Bundle state) {
        source = new MotionSensorSource(requireContext(), needsHeading(), this);
        modes = view.findViewById(R.id.measure_modes);
        value = view.findViewById(R.id.measure_value);
        caption = view.findViewById(R.id.measure_caption);
        badge = view.findViewById(R.id.measure_badge);
        gauge = view.findViewById(R.id.measure_gauge);
        if (state != null) mode = state.getInt("mode", mode);
        onBind();
        modes.addOnButtonCheckedListener((group, id, checked) -> {
            if (!checked) return;
            int[] ids = modeIds();
            for (int i = 0; i < ids.length; i++) if (ids[i] == id && mode != i) {
                mode = i;
                held = false;
                onModeChanged();
                render();
            }
        });
        super.onViewCreated(view, state);
        render();
    }

    @Override public void onSaveInstanceState(@NonNull Bundle out) {
        super.onSaveInstanceState(out);
        out.putInt("mode", mode);
    }

    protected void onModeChanged() {
    }

    /** Called after the Hold button toggles. */
    protected void holdChanged() {
    }

    @Override protected void onThemeChanged() {
        gauge.invalidate();
        render();
    }

    @Override protected void onActiveChanged(boolean active) {
        if (source == null) return;
        if (active) {
            source.start();
            render();
        } else source.stop();
    }

    @Override public void onDestroyView() {
        if (source != null) source.stop();
        super.onDestroyView();
    }

    protected final void modes(@StringRes int... labels) {
        modes.setVisibility(View.VISIBLE);
        int[] ids = modeIds();
        for (int i = 0; i < ids.length; i++) {
            MaterialButton button = modes.findViewById(ids[i]);
            button.setVisibility(i < labels.length ? View.VISIBLE : View.GONE);
            if (i < labels.length) button.setText(labels[i]);
        }
        mode = Math.min(mode, labels.length - 1);
        modes.check(ids[mode]);
    }

    protected final void showModes(boolean visible) {
        modes.setVisibility(visible ? View.VISIBLE : View.INVISIBLE);
    }

    protected final void checkMode() {
        modes.check(modeIds()[mode]);
    }

    protected final void action(int index, @StringRes int label, @DrawableRes int icon, Runnable run) {
        MaterialButton button = requireView().findViewById(actionId(index));
        button.setVisibility(View.VISIBLE);
        button.setText(label);
        if (icon == 0) button.setIcon(null);
        else button.setIconResource(icon);
        button.setOnClickListener(v -> run.run());
    }

    /** Standard Hold/Resume button; entering hold runs save. */
    protected final void holdAction(Runnable save) {
        action(0, held ? R.string.measure_resume : R.string.measure_hold,
                held ? R.drawable.ic_timer_play : R.drawable.ic_timer_pause, () -> {
                    held = !held;
                    if (held) save.run();
                    holdChanged();
                    holdAction(save);
                    render();
                });
    }

    protected final void readout(CharSequence text, CharSequence sub) {
        setTextIfChanged(caption, sub);
        if (setTextIfChanged(value, text)) {
            value.setContentDescription(getString(R.string.measure_readout_description, sub, text));
        }
    }

    protected final void stat(int index, @StringRes int label, CharSequence text) {
        View root = requireView();
        View box = root.findViewById(index == 0 ? R.id.measure_stat_a
                : index == 1 ? R.id.measure_stat_b : R.id.measure_stat_c);
        box.setVisibility(View.VISIBLE);
        ((TextView) box.findViewById(index == 0 ? R.id.measure_stat_a_label
                : index == 1 ? R.id.measure_stat_b_label : R.id.measure_stat_c_label)).setText(label);
        setTextIfChanged(box.findViewById(index == 0 ? R.id.measure_stat_a_value
                : index == 1 ? R.id.measure_stat_b_value : R.id.measure_stat_c_value), text);
    }

    /** Sensors report many times a second; avoid relayout when nothing visible changed. */
    private static boolean setTextIfChanged(TextView view, CharSequence text) {
        if (text.toString().contentEquals(view.getText())) return false;
        view.setText(text);
        return true;
    }

    /** Hides stats from the given index on; the remaining ones share the row. */
    protected final void hideStats(int from) {
        int[] ids = {R.id.measure_stat_a, R.id.measure_stat_b, R.id.measure_stat_c};
        for (int i = from; i < ids.length; i++) requireView().findViewById(ids[i]).setVisibility(View.GONE);
    }

    protected final boolean calibrated() {
        long date = Preferences.getInstance(requireContext()).getLevelCalibrationDate();
        return date > 0 && System.currentTimeMillis() - date < CALIBRATION_VALID_MS;
    }

    protected final void calibrationBadge() {
        boolean ok = calibrated();
        badge(getString(ok ? R.string.measure_calibrated : R.string.measure_uncalibrated),
                ok ? CalculatorTheme.StatusTone.POSITIVE : CalculatorTheme.StatusTone.CAUTION);
    }

    protected final void badge(@Nullable CharSequence text, CalculatorTheme.StatusTone tone) {
        badge.setVisibility(text == null ? View.INVISIBLE : View.VISIBLE);
        if (text == null) return;
        badge.setText(text);
        badge.setTextColor(ThemeManager.get().statusContentColor(tone));
    }

    /** Short haptic, rate limited, only when the user keeps vibration on. */
    protected final void tick() {
        long now = android.os.SystemClock.elapsedRealtime();
        if (now - lastTick < TICK_GAP_MS || getView() == null
                || !Preferences.getInstance(requireContext()).isKeyVibrationEnabled()) return;
        lastTick = now;
        getView().performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
    }

    protected static String degrees(double value) {
        // Avoid showing -0.0°.
        double rounded = Math.round(value * 10) / 10.0;
        return String.format(Locale.getDefault(), "%.1f°", rounded == 0 ? 0.0 : rounded);
    }
}
