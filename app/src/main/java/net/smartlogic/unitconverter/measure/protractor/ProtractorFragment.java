package net.smartlogic.unitconverter.measure.protractor;

import androidx.annotation.NonNull;

import net.smartlogic.unitconverter.R;
import net.smartlogic.unitconverter.measure.common.GaugeView;
import net.smartlogic.unitconverter.measure.common.MeasureMath;
import net.smartlogic.unitconverter.measure.common.SensorToolFragment;
import net.smartlogic.unitconverter.model.CalculationHistoryItem;
import net.smartlogic.unitconverter.model.CalculatorCatalog;

/** Angle from gravity (absolute) or from a chosen zero (relative). */
public final class ProtractorFragment extends SensorToolFragment {
    private static final int ABSOLUTE = 0, RELATIVE = 1;
    /** Flatter than this, gravity no longer defines a direction in the screen plane. */
    private static final double FLAT_TILT = 20;

    private double angle, zero;
    private boolean flat;
    private int lastMark = -1;

    @Override @NonNull public String toolId() {
        return CalculatorCatalog.ID_PROTRACTOR;
    }

    @Override public int helpRes() {
        return R.string.measure_help_protractor;
    }

    @Override protected void onBind() {
        modes(R.string.measure_mode_absolute, R.string.measure_mode_relative);
        holdAction(this::save);
        action(1, R.string.measure_zero, R.drawable.ic_bmi_reset, () -> {
            zero = angle;
            held = false;
            mode = RELATIVE;
            checkMode();
            holdAction(this::save);
            render();
        });
    }

    private double shown() {
        return mode == RELATIVE ? MeasureMath.wrap180(angle - zero) : angle;
    }

    @Override public void onGravity(float ax, float ay, float az, boolean steady) {
        if (held) return;
        flat = MeasureMath.screenTilt(ax, ay, az) < FLAT_TILT;
        if (!flat) angle = MeasureMath.planeAngle(ax, ay);
        double value = Math.abs(shown());
        int mark = value <= 0.1 ? 0 : Math.abs(value - 45) <= 0.1 ? 45 : Math.abs(value - 90) <= 0.1 ? 90 : -1;
        if (!flat && mark >= 0 && mark != lastMark) tick();
        lastMark = mark;
        render();
    }

    @Override protected void render() {
        if (getView() == null) return;
        gauge.set(GaugeView.Kind.PROTRACTOR, shown(), 0);
        boolean unusable = flat && !held;
        readout(unusable ? getString(R.string.measure_no_value) : degrees(shown()),
                getString(!source.hasAccelerometer() ? R.string.measure_no_sensor
                        : unusable ? R.string.measure_hold_upright
                        : held ? R.string.measure_held
                        : mode == RELATIVE ? R.string.measure_from_zero : R.string.measure_from_gravity));
        hideStats(mode == RELATIVE ? 1 : 0);
        if (mode == RELATIVE) stat(0, R.string.measure_reference, degrees(zero));
        calibrationBadge();
    }

    private void save() {
        if (flat) return;
        saveHistory(getString(mode == RELATIVE ? R.string.measure_mode_relative : R.string.measure_mode_absolute),
                degrees(shown()), angle + ";" + zero + ";" + mode);
    }

    @Override protected void onRestore(@NonNull CalculationHistoryItem item) {
        String[] parts = item.payload() == null ? new String[0] : item.payload().split(";");
        if (parts.length != 3) return;
        try {
            double nextAngle = Double.parseDouble(parts[0]), nextZero = Double.parseDouble(parts[1]);
            mode = Integer.parseInt(parts[2]) == RELATIVE ? RELATIVE : ABSOLUTE;
            angle = nextAngle;
            zero = nextZero;
        } catch (NumberFormatException error) {
            return;
        }
        flat = false;
        held = false;
        checkMode();
        held = true;
        holdAction(this::save);
        render();
    }

    @Override public void reset() {
        zero = 0;
        held = false;
        mode = ABSOLUTE;
        checkMode();
        holdAction(this::save);
        render();
    }
}
