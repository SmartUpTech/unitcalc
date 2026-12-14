package net.smartlogic.unitconverter.measure.level;

import androidx.annotation.NonNull;

import net.smartlogic.unitconverter.R;
import net.smartlogic.unitconverter.helper.Preferences;
import net.smartlogic.unitconverter.measure.common.GaugeView;
import net.smartlogic.unitconverter.measure.common.MeasureMath;
import net.smartlogic.unitconverter.measure.common.SensorToolFragment;
import net.smartlogic.unitconverter.model.CalculationHistoryItem;
import net.smartlogic.unitconverter.model.CalculatorCatalog;
import net.smartlogic.unitconverter.theme.CalculatorTheme;

/** Bubble, spirit and plumb level with the two-position (flip) calibration test. */
public final class LevelFragment extends SensorToolFragment {
    private static final int BUBBLE = 0, SPIRIT = 1, PLUMB = 2;
    private static final long RECORD_MS = 3_000L;
    /** Steeper than this the phone is being used on its edge, face on. */
    private static final double UPRIGHT_TILT = 60;
    private static final double FLAT_FOR_CALIBRATION = 15;

    private enum Step { OFF, FIRST, RECORDING_FIRST, SECOND, RECORDING_SECOND, RESULT }

    private Step step = Step.OFF;
    private double rawX, rawY, x, y, total, roll, screen;
    private boolean upright, steady = true, wasLevel;
    private double sumX, sumY, firstX, firstY, offsetX, offsetY, surface;
    private int samples;
    private long recordStart;

    @Override @NonNull public String toolId() {
        return CalculatorCatalog.ID_LEVEL;
    }

    @Override public int helpRes() {
        return R.string.measure_help_level;
    }

    @Override protected void onBind() {
        step = Step.OFF;
        modes(R.string.measure_mode_bubble, R.string.measure_mode_spirit, R.string.measure_mode_plumb);
        liveActions();
    }

    private void liveActions() {
        showModes(true);
        holdAction(this::save);
        action(1, R.string.measure_calibrate, R.drawable.ic_tune, () -> enter(Step.FIRST));
    }

    private void enter(Step next) {
        step = next;
        held = false;
        if (next == Step.OFF) liveActions();
        else {
            showModes(false);
            if (next == Step.RESULT) action(0, R.string.measure_save, R.drawable.ic_theme_check, this::saveCalibration);
            else action(0, R.string.measure_record, R.drawable.ic_timer_play, this::record);
            action(1, R.string.measure_cancel, 0, () -> enter(Step.OFF));
        }
        render();
    }

    private void record() {
        if (step != Step.FIRST && step != Step.SECOND) return;
        restartSampling();
        step = step == Step.FIRST ? Step.RECORDING_FIRST : Step.RECORDING_SECOND;
        render();
    }

    private void restartSampling() {
        sumX = sumY = 0;
        samples = 0;
        recordStart = android.os.SystemClock.elapsedRealtime();
    }

    private void saveCalibration() {
        Preferences.getInstance(requireContext())
                .setLevelCalibration((float) offsetX, (float) offsetY, System.currentTimeMillis());
        enter(Step.OFF);
    }

    @Override public void onGravity(float ax, float ay, float az, boolean still) {
        steady = still;
        if (held) return;
        Preferences preferences = Preferences.getInstance(requireContext());
        rawX = MeasureMath.tiltX(ax, ay, az);
        rawY = MeasureMath.tiltY(ax, ay, az);
        screen = MeasureMath.screenTilt(ax, ay, az);
        upright = screen > UPRIGHT_TILT;
        x = rawX - preferences.getLevelOffsetX();
        y = rawY - preferences.getLevelOffsetY();
        roll = MeasureMath.planeAngle(ax, ay);
        total = upright ? Math.abs(MeasureMath.edgeAngle(roll)) : MeasureMath.combinedTilt(x, y);
        if (step == Step.RECORDING_FIRST || step == Step.RECORDING_SECOND) sample();
        boolean level = total <= 0.1;
        boolean diagonal = mode == SPIRIT && upright && Math.abs(Math.abs(roll) - 45) <= 0.1;
        if (step == Step.OFF && steady && (level && !wasLevel || diagonal)) tick();
        wasLevel = level;
        render();
    }

    private void sample() {
        // Movement or a phone that is not flat restarts the current position.
        if (!steady || screen > FLAT_FOR_CALIBRATION) {
            restartSampling();
            return;
        }
        sumX += rawX;
        sumY += rawY;
        samples++;
        if (android.os.SystemClock.elapsedRealtime() - recordStart < RECORD_MS) return;
        if (step == Step.RECORDING_FIRST) {
            firstX = sumX / samples;
            firstY = sumY / samples;
            step = Step.SECOND;
            tick();
            return;
        }
        double secondX = sumX / samples, secondY = sumY / samples;
        offsetX = MeasureMath.flipOffset(firstX, secondX);
        offsetY = MeasureMath.flipOffset(firstY, secondY);
        surface = MeasureMath.combinedTilt(firstX - offsetX, firstY - offsetY);
        tick();
        enter(Step.RESULT);
    }

    @Override protected void render() {
        if (getView() == null) return;
        if (step != Step.OFF) {
            renderCalibration();
            return;
        }
        if (mode == PLUMB) gauge.set(upright ? GaugeView.Kind.PLUMB : GaugeView.Kind.NONE, roll, 0);
        else if (upright) gauge.set(GaugeView.Kind.VIAL, -MeasureMath.edgeAngle(roll), 0);
        else gauge.set(mode == BUBBLE ? GaugeView.Kind.BUBBLE : GaugeView.Kind.SPIRIT, x, y);

        boolean noPlumb = mode == PLUMB && !upright;
        String sub = getString(!source.hasAccelerometer() ? R.string.measure_no_sensor
                : !steady && !held ? R.string.measure_hold_still
                : noPlumb ? R.string.measure_hold_upright
                : held ? R.string.measure_held
                : !source.hasGyroscope() ? R.string.measure_less_stable
                : R.string.measure_tilt_from_level);
        double shown = mode == PLUMB ? Math.abs(roll) : total;
        readout(noPlumb ? getString(R.string.measure_no_value) : degrees(shown), sub);
        requireView().findViewById(R.id.measure_value).setAlpha(steady || held ? 1f : 0.4f);
        stat(0, R.string.measure_x_axis, upright ? getString(R.string.measure_no_value) : degrees(x));
        stat(1, R.string.measure_y_axis, upright ? getString(R.string.measure_no_value) : degrees(y));
        hideStats(2);
        calibrationBadge();
    }

    private void renderCalibration() {
        boolean recording = step == Step.RECORDING_FIRST || step == Step.RECORDING_SECOND;
        gauge.set(GaugeView.Kind.BUBBLE, rawX, rawY);
        int title = step == Step.RESULT ? R.string.measure_calibration_result
                : step == Step.FIRST || step == Step.RECORDING_FIRST
                ? R.string.measure_calibration_first : R.string.measure_calibration_second;
        int sub = recording ? R.string.measure_calibration_recording
                : step == Step.RESULT ? R.string.measure_calibration_honest
                : step == Step.FIRST ? R.string.measure_calibration_first_hint : R.string.measure_calibration_second_hint;
        readout(getString(title), getString(sub));
        requireView().findViewById(R.id.measure_value).setAlpha(1f);
        if (step == Step.RESULT) {
            stat(0, R.string.measure_x_offset, degrees(offsetX));
            stat(1, R.string.measure_y_offset, degrees(offsetY));
            stat(2, R.string.measure_surface_tilt, degrees(surface));
        } else hideStats(0);
        badge(getString(R.string.measure_calibration), CalculatorTheme.StatusTone.LOW);
    }

    private void save() {
        saveHistory(getString(R.string.measure_level_history, degrees(x), degrees(y)), degrees(total),
                x + ";" + y + ";" + total + ";" + roll + ";" + upright + ";" + mode);
    }

    @Override protected void onRestore(@NonNull CalculationHistoryItem item) {
        String[] parts = item.payload() == null ? new String[0] : item.payload().split(";");
        if (parts.length != 6) return;
        try {
            double nextX = Double.parseDouble(parts[0]), nextY = Double.parseDouble(parts[1]);
            double nextTotal = Double.parseDouble(parts[2]), nextRoll = Double.parseDouble(parts[3]);
            int nextMode = Math.max(BUBBLE, Math.min(PLUMB, Integer.parseInt(parts[5])));
            if (step != Step.OFF) enter(Step.OFF);
            x = nextX;
            y = nextY;
            total = nextTotal;
            roll = nextRoll;
            upright = Boolean.parseBoolean(parts[4]);
            mode = nextMode;
        } catch (NumberFormatException error) {
            return;
        }
        held = false;
        checkMode();
        held = true;
        holdAction(this::save);
        render();
    }

    @Override public void reset() {
        enter(Step.OFF);
    }

    @Override public boolean handleBack() {
        if (step == Step.OFF) return false;
        enter(Step.OFF);
        return true;
    }
}
