package net.smartlogic.unitconverter.measure.projects;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.annotation.StringRes;

import net.smartlogic.unitconverter.R;
import net.smartlogic.unitconverter.helper.Preferences;
import net.smartlogic.unitconverter.model.CalculatorCatalog;

import java.util.concurrent.TimeUnit;

/** Spec confidence tiers, stored as keys so a report never separates a value from how it was obtained. */
public final class Confidence {
    static final String CALIBRATED = "calibrated", UNCALIBRATED = "uncalibrated", EXACT = "exact", ESTIMATE = "estimate";
    private static final long CALIBRATION_VALID_MS = TimeUnit.DAYS.toMillis(30);

    private Confidence() {
    }

    @NonNull public static String of(@NonNull Context context, @NonNull String toolId) {
        switch (toolId) {
            case CalculatorCatalog.ID_LEVEL, CalculatorCatalog.ID_INCLINOMETER, CalculatorCatalog.ID_PROTRACTOR -> {
                long date = Preferences.getInstance(context).getLevelCalibrationDate();
                return date > 0 && System.currentTimeMillis() - date < CALIBRATION_VALID_MS ? CALIBRATED : UNCALIBRATED;
            }
            case CalculatorCatalog.ID_COMPASS -> {
                return UNCALIBRATED;
            }
            case CalculatorCatalog.ID_SOUND -> {
                return Preferences.getInstance(context).getSoundOffset() != 0 ? CALIBRATED : ESTIMATE;
            }
            case CalculatorCatalog.ID_RULER -> {
                return Preferences.getInstance(context).getRulerMmPerPixel() > 0 ? CALIBRATED : UNCALIBRATED;
            }
            default -> {
                return EXACT;
            }
        }
    }

    @StringRes static int label(String key) {
        if (CALIBRATED.equals(key)) return R.string.project_tier_calibrated;
        if (ESTIMATE.equals(key)) return R.string.project_tier_estimate;
        return EXACT.equals(key) ? R.string.project_tier_exact : R.string.project_tier_uncalibrated;
    }
}
