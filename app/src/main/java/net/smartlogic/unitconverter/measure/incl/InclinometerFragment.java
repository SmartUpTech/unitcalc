package net.smartlogic.unitconverter.measure.incl;

import androidx.annotation.NonNull;

import net.smartlogic.unitconverter.R;
import net.smartlogic.unitconverter.helper.Preferences;
import net.smartlogic.unitconverter.measure.common.GaugeView;
import net.smartlogic.unitconverter.measure.common.MeasureMath;
import net.smartlogic.unitconverter.measure.common.SensorToolFragment;
import net.smartlogic.unitconverter.model.CalculationHistoryItem;
import net.smartlogic.unitconverter.model.CalculatorCatalog;

import java.util.Locale;

/** Slope angle, percentage, rise:run and roof pitch from one reading. */
public final class InclinometerFragment extends SensorToolFragment {
    private static final int DEGREES = 0, PERCENT = 1, PITCH = 2;
    /** Screen within about 17° of vertical: measure along the nearest edge instead of the back of the phone. */
    private static final double EDGE_MODE_TILT = 73;

    private double reading, zero;

    @Override @NonNull public String toolId() {
        return CalculatorCatalog.ID_INCLINOMETER;
    }

    @Override public int helpRes() {
        return R.string.measure_help_inclinometer;
    }

    @Override protected void onBind() {
        String unit = Preferences.getInstance(requireContext()).getMeasureUnit(Preferences.PREFS_MEASURE_UNIT_ANGLE);
        mode = "%".equals(unit) ? PERCENT : "rise:run".equals(unit) ? PITCH : DEGREES;
        modes(R.string.measure_mode_degrees, R.string.measure_mode_percent, R.string.measure_mode_pitch);
        holdAction(this::save);
        action(1, R.string.measure_set_zero, R.drawable.ic_bmi_reset, () -> {
            zero = reading;
            held = false;
            holdAction(this::save);
            render();
        });
    }

    private double slope() {
        return Math.abs(reading - zero);
    }

    @Override public void onGravity(float ax, float ay, float az, boolean steady) {
        if (held) return;
        if (MeasureMath.screenTilt(ax, ay, az) > EDGE_MODE_TILT) {
            reading = Math.abs(MeasureMath.edgeAngle(MeasureMath.planeAngle(ax, ay)));
        } else {
            Preferences preferences = Preferences.getInstance(requireContext());
            reading = MeasureMath.combinedTilt(
                    MeasureMath.tiltX(ax, ay, az) - preferences.getLevelOffsetX(),
                    MeasureMath.tiltY(ax, ay, az) - preferences.getLevelOffsetY());
        }
        render();
    }

    private String percentText(double slope) {
        double percent = MeasureMath.percent(slope);
        return Double.isInfinite(percent) ? getString(R.string.measure_infinity)
                : String.format(Locale.getDefault(), "%.1f %%", percent);
    }

    private String runText(double slope) {
        double run = MeasureMath.run(slope);
        return getString(R.string.measure_rise_run_value, Double.isInfinite(run)
                ? getString(R.string.measure_infinity) : String.format(Locale.getDefault(), "%.2f", run));
    }

    private String pitchText(double slope) {
        double pitch = MeasureMath.pitchPer12(slope);
        return getString(R.string.measure_pitch_value, Double.isInfinite(pitch)
                ? getString(R.string.measure_infinity) : String.valueOf(Math.round(pitch)));
    }

    @Override protected void render() {
        if (getView() == null) return;
        double slope = slope();
        gauge.set(GaugeView.Kind.SLOPE, slope, 0);
        String primary = mode == PERCENT ? percentText(slope) : mode == PITCH ? pitchText(slope) : degrees(slope);
        readout(primary, getString(!source.hasAccelerometer() ? R.string.measure_no_sensor
                : held ? R.string.measure_held : zero != 0 ? R.string.measure_relative_slope : R.string.measure_slope_angle));
        if (mode == DEGREES) stat(0, R.string.measure_mode_percent, percentText(slope));
        else stat(0, R.string.measure_mode_degrees, degrees(slope));
        stat(1, R.string.measure_rise_run, runText(slope));
        if (mode == PITCH) stat(2, R.string.measure_mode_percent, percentText(slope));
        else stat(2, R.string.measure_roof_pitch, pitchText(slope));
        calibrationBadge();
    }

    private void save() {
        double slope = slope();
        saveHistory(getString(R.string.measure_incline_history, percentText(slope), pitchText(slope)),
                degrees(slope), Double.toString(slope));
    }

    @Override protected void onRestore(@NonNull CalculationHistoryItem item) {
        try {
            reading = Double.parseDouble(item.payload() == null ? "" : item.payload());
        } catch (NumberFormatException error) {
            return;
        }
        zero = 0;
        held = true;
        holdAction(this::save);
        render();
    }

    @Override public void reset() {
        zero = 0;
        held = false;
        holdAction(this::save);
        render();
    }
}
