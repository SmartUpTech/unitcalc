package net.smartlogic.unitconverter.measure.compass;

import android.Manifest;
import android.content.Context;
import android.content.pm.PackageManager;
import android.hardware.SensorManager;
import android.location.Location;
import android.location.LocationManager;
import android.os.Bundle;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;

import net.smartlogic.unitconverter.R;
import net.smartlogic.unitconverter.measure.common.GaugeView;
import net.smartlogic.unitconverter.measure.common.MeasureMath;
import net.smartlogic.unitconverter.measure.common.MotionSensorSource;
import net.smartlogic.unitconverter.measure.common.SensorToolFragment;
import net.smartlogic.unitconverter.model.CalculationHistoryItem;
import net.smartlogic.unitconverter.model.CalculatorCatalog;
import net.smartlogic.unitconverter.theme.CalculatorTheme;

import java.util.Locale;

/** Magnetic or true heading. Coarse location is optional and only used for declination. */
public final class CompassFragment extends SensorToolFragment {
    private static final int MAGNETIC = 0, TRUE_NORTH = 1;
    private static final float FIELD_MIN = 25, FIELD_MAX = 65;

    private float heading, field;
    private int accuracy = SensorManager.SENSOR_STATUS_UNRELIABLE;
    private Float declination;
    private ActivityResultLauncher<String> permission;

    @Override public void onCreate(@Nullable Bundle state) {
        super.onCreate(state);
        permission = registerForActivityResult(new ActivityResultContracts.RequestPermission(), granted -> {
            if (granted) locate();
            else fallBack();
        });
    }

    @Override @NonNull public String toolId() {
        return CalculatorCatalog.ID_COMPASS;
    }

    @Override public int helpRes() {
        return R.string.measure_help_compass;
    }

    @Override protected boolean needsHeading() {
        return true;
    }

    @Override protected void onBind() {
        // Never prompt for location on restore; the user chooses True again.
        mode = MAGNETIC;
        modes(R.string.measure_mode_magnetic, R.string.measure_mode_true);
        holdAction(this::save);
    }

    @Override protected void onModeChanged() {
        holdAction(this::save);
        if (mode != TRUE_NORTH || declination != null) return;
        if (ContextCompat.checkSelfPermission(requireContext(), Manifest.permission.ACCESS_COARSE_LOCATION)
                == PackageManager.PERMISSION_GRANTED) locate();
        else permission.launch(Manifest.permission.ACCESS_COARSE_LOCATION);
    }

    private void locate() {
        if (getContext() == null) return;
        LocationManager manager = (LocationManager) requireContext().getSystemService(Context.LOCATION_SERVICE);
        Location best = null;
        try {
            for (String provider : manager.getProviders(true)) {
                Location location = manager.getLastKnownLocation(provider);
                if (location != null && (best == null || location.getTime() > best.getTime())) best = location;
            }
        } catch (SecurityException ignored) {
            // Coarse-only access rejects some providers; keep any fix already found.
        }
        if (best == null) {
            fallBack();
            return;
        }
        declination = MotionSensorSource.declination(best.getLatitude(), best.getLongitude(),
                best.getAltitude(), System.currentTimeMillis());
        render();
    }

    private void fallBack() {
        mode = MAGNETIC;
        if (getView() == null) return;
        Toast.makeText(requireContext(), R.string.measure_no_location, Toast.LENGTH_LONG).show();
        checkMode();
        render();
    }

    @Override public void onHeading(float degrees) {
        if (held) return;
        heading = degrees;
        render();
    }

    @Override public void onField(float microTesla, int sensorAccuracy) {
        if (held) return;
        field = microTesla;
        accuracy = sensorAccuracy;
    }

    private double shown() {
        boolean useTrue = mode == TRUE_NORTH && declination != null;
        return MeasureMath.wrap360(heading + (useTrue ? declination : 0));
    }

    private String headingText() {
        String[] names = getResources().getStringArray(R.array.measure_cardinals);
        int whole = (int) (Math.round(shown()) % 360);
        return getString(R.string.measure_heading_value, names[MeasureMath.cardinal(whole)], whole);
    }

    private boolean poor() {
        return accuracy <= SensorManager.SENSOR_STATUS_ACCURACY_LOW || field < FIELD_MIN || field > FIELD_MAX;
    }

    @Override protected void render() {
        if (getView() == null) return;
        boolean available = source.hasCompass();
        gauge.set(GaugeView.Kind.COMPASS, available ? shown() : 0, 0);
        boolean warn = available && !held && poor();
        readout(available ? headingText() : getString(R.string.measure_no_value),
                getString(!available ? R.string.measure_no_sensor
                        : warn ? R.string.measure_figure_eight
                        : held ? R.string.measure_held : R.string.measure_heading));
        stat(0, R.string.measure_field, getString(R.string.measure_field_value,
                String.format(Locale.getDefault(), "%.0f", field)));
        stat(1, R.string.measure_accuracy, getString(poor() ? R.string.measure_accuracy_poor
                : accuracy == SensorManager.SENSOR_STATUS_ACCURACY_MEDIUM
                ? R.string.measure_accuracy_medium : R.string.measure_accuracy_high));
        stat(2, R.string.measure_declination, declination == null ? getString(R.string.measure_no_value)
                : String.format(Locale.getDefault(), "%+.1f°", declination));
        badge(warn ? getString(R.string.measure_accuracy_poor_badge) : null, CalculatorTheme.StatusTone.CAUTION);
    }

    private void save() {
        saveHistory(getString(mode == TRUE_NORTH ? R.string.measure_mode_true : R.string.measure_mode_magnetic),
                headingText(), Double.toString(shown()));
    }

    @Override protected void onRestore(@NonNull CalculationHistoryItem item) {
        try {
            heading = Float.parseFloat(item.payload() == null ? "" : item.payload());
        } catch (NumberFormatException error) {
            return;
        }
        mode = MAGNETIC;
        held = false;
        checkMode();
        held = true;
        holdAction(this::save);
        render();
    }

    @Override public void reset() {
        held = false;
        mode = MAGNETIC;
        checkMode();
        holdAction(this::save);
        render();
    }}
