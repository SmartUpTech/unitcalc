package net.smartlogic.unitconverter.measure.sound;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;

import net.smartlogic.unitconverter.R;
import net.smartlogic.unitconverter.helper.Preferences;
import net.smartlogic.unitconverter.measure.common.GaugeView;
import net.smartlogic.unitconverter.measure.common.SensorToolFragment;
import net.smartlogic.unitconverter.model.CalculationHistoryItem;
import net.smartlogic.unitconverter.model.CalculatorCatalog;
import net.smartlogic.unitconverter.theme.CalculatorTheme;

import java.util.Locale;

/** Estimated sound level with A/C/Z weighting. The microphone is used only while this screen is visible. */
public final class SoundMeterFragment extends SensorToolFragment implements SoundSource.Listener {
    /** 60 seconds of 125 ms blocks. */
    private static final int HISTORY = 480;
    private static final int SLOW_BLOCKS = 8;

    private final float[] history = new float[HISTORY];
    private final double[] recent = new double[SLOW_BLOCKS];
    private int count;
    private long blocks;
    private double energySum, min, max, level, average;
    private boolean slow, busy, denied;
    private SoundSource microphone;
    private ActivityResultLauncher<String> permission;

    @Override public void onCreate(@Nullable Bundle state) {
        super.onCreate(state);
        if (state != null) {
            slow = state.getBoolean("slow");
            denied = state.getBoolean("denied");
        }
        permission = registerForActivityResult(new ActivityResultContracts.RequestPermission(), granted -> {
            denied = !granted;
            if (getView() == null) return;
            apply();
        });
    }

    @Override @NonNull public String toolId() {
        return CalculatorCatalog.ID_SOUND;
    }

    @Override public int helpRes() {
        return R.string.measure_help_sound;
    }

    private SoundMath.Weighting weighting() {
        return SoundMath.Weighting.values()[mode];
    }

    @Override protected void onBind() {
        microphone = new SoundSource(requireContext(), this);
        String unit = Preferences.getInstance(requireContext()).getMeasureUnit(Preferences.PREFS_MEASURE_UNIT_SOUND);
        mode = "dB(C)".equals(unit) ? 1 : "dB(Z)".equals(unit) ? 2 : 0;
        modes(R.string.measure_sound_a, R.string.measure_sound_c, R.string.measure_sound_z);
        clear();
    }

    @Override protected void onModeChanged() {
        microphone.setWeighting(weighting());
        clear();
        apply();
    }

    private boolean allowed() {
        return ContextCompat.checkSelfPermission(requireContext(), Manifest.permission.RECORD_AUDIO)
                == PackageManager.PERMISSION_GRANTED;
    }

    /** True once the system will no longer show its own prompt. */
    private boolean blocked() {
        return denied && !shouldShowRequestPermissionRationale(Manifest.permission.RECORD_AUDIO);
    }

    @Override protected void onActiveChanged(boolean active) {
        if (microphone == null || getView() == null) return;
        if (active) {
            busy = false;
            apply();
        } else microphone.stop();
    }

    /** Matches the buttons and the microphone to the permission state. */
    private void apply() {
        if (allowed()) {
            microphone.setWeighting(weighting());
            if (!held && isResumed() && !isHidden()) microphone.start();
            holdAction(() -> {
                if (blocks > 0) save();
            });
            action(1, slow ? R.string.measure_sound_slow : R.string.measure_sound_fast, R.drawable.ic_timer, () -> {
                slow = !slow;
                apply();
            });
        } else {
            microphone.stop();
            if (blocked()) {
                action(0, R.string.measure_open_settings, R.drawable.ic_tune, () -> startActivity(new Intent(
                        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        Uri.fromParts("package", requireContext().getPackageName(), null))));
            } else {
                action(0, R.string.measure_allow_microphone, R.drawable.ic_theme_check,
                        () -> permission.launch(Manifest.permission.RECORD_AUDIO));
            }
            action(1, R.string.measure_not_now, 0,
                    () -> requireActivity().getOnBackPressedDispatcher().onBackPressed());
        }
        render();
    }

    private void clear() {
        count = 0;
        blocks = 0;
        energySum = 0;
        min = max = level = average = 0;
    }

    @Override public void onBlock(double meanSquare) {
        if (held || getView() == null) return;
        busy = false;
        double offset = Preferences.getInstance(requireContext()).getSoundOffset();
        double block = SoundMath.decibels(meanSquare, offset);
        recent[(int) (blocks % SLOW_BLOCKS)] = SoundMath.energy(block);
        blocks++;
        energySum += SoundMath.energy(block);
        int window = (int) Math.min(blocks, SLOW_BLOCKS);
        double sum = 0;
        for (int i = 0; i < window; i++) sum += recent[i];
        level = slow ? SoundMath.leq(sum, window) : block;
        average = SoundMath.leq(energySum, blocks);
        min = blocks == 1 ? level : Math.min(min, level);
        max = blocks == 1 ? level : Math.max(max, level);
        if (count < HISTORY) history[count++] = (float) level;
        else {
            System.arraycopy(history, 1, history, 0, HISTORY - 1);
            history[HISTORY - 1] = (float) level;
        }
        render();
    }

    @Override public void onUnavailable() {
        busy = true;
        render();
    }

    private static String whole(double value) {
        return String.format(Locale.getDefault(), "%.0f", value);
    }

    private String unit() {
        return getString(mode == 1 ? R.string.measure_sound_c
                : mode == 2 ? R.string.measure_sound_z : R.string.measure_sound_a);
    }

    private String description(double value) {
        return getString(value < 40 ? R.string.measure_sound_quiet
                : value < 60 ? R.string.measure_sound_calm
                : value < 75 ? R.string.measure_sound_conversation
                : value < 90 ? R.string.measure_sound_loud : R.string.measure_sound_very_loud);
    }

    @Override protected void render() {
        if (getView() == null || microphone == null) return;
        boolean granted = allowed();
        showModes(granted);
        if (!granted) {
            gauge.set(GaugeView.Kind.NONE, 0, 0);
            readout(getString(R.string.measure_no_value), getString(blocked()
                    ? R.string.measure_microphone_blocked : R.string.measure_microphone_needed));
            hideStats(0);
            badge(getString(R.string.measure_sound_estimate), CalculatorTheme.StatusTone.CAUTION);
            return;
        }
        boolean measured = blocks > 0;
        gauge.setLevels(history, count, measured ? (float) level : 0);
        String none = getString(R.string.measure_no_value);
        readout(measured ? whole(level) : none, busy ? getString(R.string.measure_microphone_busy)
                : !measured ? getString(R.string.measure_listening)
                : getString(R.string.measure_sound_caption, unit(),
                getString(slow ? R.string.measure_sound_slow : R.string.measure_sound_fast),
                held ? getString(R.string.measure_held) : description(level)));
        stat(0, R.string.measure_sound_min, measured ? whole(min) : none);
        stat(1, R.string.measure_sound_average, measured ? whole(average) : none);
        stat(2, R.string.measure_sound_max, measured ? whole(max) : none);
        badge(getString(R.string.measure_sound_estimate), CalculatorTheme.StatusTone.CAUTION);
    }

    @Override protected void holdChanged() {
        if (held) microphone.stop();
        else if (allowed()) microphone.start();
    }

    private void save() {
        saveHistory(getString(R.string.measure_sound_history, unit(), whole(average), whole(max)),
                getString(R.string.measure_sound_result, whole(level), unit()),
                level + ";" + min + ";" + average + ";" + max + ";" + mode);
    }

    @Override protected void onRestore(@NonNull CalculationHistoryItem item) {
        String[] parts = item.payload() == null ? new String[0] : item.payload().split(";");
        if (parts.length != 5 || !allowed()) return;
        try {
            double nextLevel = Double.parseDouble(parts[0]), nextMin = Double.parseDouble(parts[1]);
            double nextAverage = Double.parseDouble(parts[2]), nextMax = Double.parseDouble(parts[3]);
            int nextMode = Math.max(0, Math.min(2, Integer.parseInt(parts[4])));
            mode = nextMode;
            checkMode();
            clear();
            level = nextLevel;
            min = nextMin;
            average = nextAverage;
            max = nextMax;
            blocks = 1;
        } catch (NumberFormatException error) {
            return;
        }
        held = true;
        microphone.stop();
        apply();
    }

    @Override public void reset() {
        held = false;
        clear();
        apply();
    }

    @Override public void onSaveInstanceState(@NonNull Bundle out) {
        super.onSaveInstanceState(out);
        out.putBoolean("slow", slow);
        out.putBoolean("denied", denied);
    }

    @Override public void onDestroyView() {
        microphone.stop();
        microphone = null;
        super.onDestroyView();
    }
}
