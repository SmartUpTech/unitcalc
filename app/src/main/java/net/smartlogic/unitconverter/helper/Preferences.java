package net.smartlogic.unitconverter.helper;

import android.content.Context;
import android.content.SharedPreferences;

import androidx.preference.PreferenceManager;

import net.smartlogic.unitconverter.R;
import net.smartlogic.unitconverter.theme.CalculatorThemes;
import net.smartlogic.unitconverter.theme.ThemeAccess;
import net.smartlogic.unitconverter.theme.ThemeManager;

import java.util.Map;

public class Preferences {

    public static final String PREFS_STARTUP_SCREEN = "startup_screen";

    /** Start-up choice meaning "reopen the tool used last"; not a catalog id. */
    public static final String STARTUP_LAST_USED = "last_used";
    private static final String PREFS_LAST_USED_TOOL = "last_used_tool";

    public void setLastUsedTool(String id) {
        if (net.smartlogic.unitconverter.model.CalculatorCatalog.isStartupId(id)) {
            mPrefs.edit().putString(PREFS_LAST_USED_TOOL, id).apply();
        }
    }

    /** Catalog id to open on launch: the choice itself, or the last used tool it points to. */
    public String getStartupTarget() {
        String choice = getStartupScreen();
        if (!STARTUP_LAST_USED.equals(choice)) return choice;
        String last = mPrefs.getString(PREFS_LAST_USED_TOOL, null);
        return last != null && net.smartlogic.unitconverter.model.CalculatorCatalog.isStartupId(last)
                ? last : net.smartlogic.unitconverter.model.CalculatorCatalog.ID_BASIC;
    }

    public void setMeasureKeepScreenOn(boolean on) {
        mPrefs.edit().putBoolean(PREFS_MEASURE_KEEP_SCREEN_ON, on).apply();
    }

    public String getStartupScreen() {
        Object value = mPrefs.getAll().get(PREFS_STARTUP_SCREEN);
        if (STARTUP_LAST_USED.equals(value)) return STARTUP_LAST_USED;
        if (value instanceof String && net.smartlogic.unitconverter.model.CalculatorCatalog.isStartupId((String) value)) return (String) value;
        return net.smartlogic.unitconverter.model.CalculatorCatalog.ID_BASIC;
    }

    public void setStartupScreen(String screen) {
        if (STARTUP_LAST_USED.equals(screen) || net.smartlogic.unitconverter.model.CalculatorCatalog.isStartupId(screen)) {
            mPrefs.edit().putString(PREFS_STARTUP_SCREEN, screen).apply();
        }
    }

    public static final String PREFS_MEASURE_UNIT_LENGTH = "measure_unit_length";
    public static final String PREFS_MEASURE_UNIT_DISTANCE = "measure_unit_distance";
    public static final String PREFS_MEASURE_UNIT_AREA = "measure_unit_area";
    public static final String PREFS_MEASURE_UNIT_VOLUME = "measure_unit_volume";
    public static final String PREFS_MEASURE_UNIT_ANGLE = "measure_unit_angle";
    public static final String PREFS_MEASURE_UNIT_SOUND = "measure_unit_sound";
    public static final String PREFS_MEASURE_KEEP_SCREEN_ON = "measure_keep_screen_on";
    private static final String PREFS_CALIB_LEVEL_X = "calib_level_offset_x";
    private static final String PREFS_CALIB_LEVEL_Y = "calib_level_offset_y";
    private static final String PREFS_CALIB_LEVEL_DATE = "calib_level_date";

    /** Stored unit symbol for one of the PREFS_MEASURE_UNIT_* keys; metric unless the region is imperial. */
    public String getMeasureUnit(String key) {
        boolean imperial = java.util.Arrays.asList("US", "GB", "LR", "MM")
                .contains(java.util.Locale.getDefault().getCountry());
        String fallback = switch (key) {
            case PREFS_MEASURE_UNIT_LENGTH -> imperial ? "ft" : "m";
            case PREFS_MEASURE_UNIT_DISTANCE -> imperial ? "mi" : "km";
            case PREFS_MEASURE_UNIT_AREA -> imperial ? "ft²" : "m²";
            case PREFS_MEASURE_UNIT_VOLUME -> imperial ? "ft³" : "m³";
            case PREFS_MEASURE_UNIT_SOUND -> "dB(A)";
            default -> "°";
        };
        return mPrefs.getString(key, fallback);
    }

    public void setMeasureUnit(String key, String unit) {
        mPrefs.edit().putString(key, unit).apply();
    }

    /** Millimetres per screen pixel from the bank-card calibration, or 0 if never calibrated. */
    public float getRulerMmPerPixel() { return mPrefs.getFloat("calib_ruler_mm_per_px", 0f); }

    public int getRulerDensity() { return mPrefs.getInt("calib_ruler_density", 0); }

    public void setRulerCalibration(float mmPerPixel, int densityDpi) {
        mPrefs.edit().putFloat("calib_ruler_mm_per_px", mmPerPixel)
                .putInt("calib_ruler_density", densityDpi).apply();
    }

    public boolean isMeasureKeepScreenOn() {
        return mPrefs.getBoolean(PREFS_MEASURE_KEEP_SCREEN_ON, true);
    }

    /** Correction in dB against a reference meter; 0 until one is stored. */
    public float getSoundOffset() { return mPrefs.getFloat("calib_sound_offset_db", 0f); }

    public float getLevelOffsetX() { return mPrefs.getFloat(PREFS_CALIB_LEVEL_X, 0f); }

    public float getLevelOffsetY() { return mPrefs.getFloat(PREFS_CALIB_LEVEL_Y, 0f); }

    /** Epoch milliseconds of the last saved flip test, or 0 if none. */
    public long getLevelCalibrationDate() { return mPrefs.getLong(PREFS_CALIB_LEVEL_DATE, 0L); }

    public void setLevelCalibration(float offsetX, float offsetY, long date) {
        mPrefs.edit().putFloat(PREFS_CALIB_LEVEL_X, offsetX).putFloat(PREFS_CALIB_LEVEL_Y, offsetY)
                .putLong(PREFS_CALIB_LEVEL_DATE, date).apply();
    }

    public static final String PREFS_SELECTED_THEME = "selected_theme";
    public static final String PREFS_THEME_EXPIRY_PREFIX = "theme_expiry_";
    public static final String PREFS_PENDING_REWARDED_THEME = "pending_rewarded_theme";
    public static final String PREFS_THEME_ACCESS_VERSION = "theme_access_version";
    public static final String PREFS_THEME_NOTICE = "theme_access_notice";
    private static final String REWARD_ATTEMPT_PREFIX = "theme_reward_attempt_";
    public static final String NOTICE_EXPIRED = "expired";
    public static final String NOTICE_MIGRATED = "migrated";
    public static final String PREFS_NUMBER_OF_DECIMALS = "number_decimals";
    public static final String PREFS_DECIMAL_SEPARATOR = "decimal_separator";
    public static final String PREFS_GROUP_SEPARATOR = "group_separator";
    public static final String PREFS_REGION = "regional_region";
    public static final String PREFS_GROUP_PATTERN = "regional_group_pattern";
    public static final String PREFS_REGIONAL_VERSION = "regional_version";
    public static final String PREFS_KEY_SOUNDS = "key_sounds";
    public static final String PREFS_KEY_VIBRATION = "key_vibration";
    private static final String PREFS_LAST_CONVERSION = "last_conversion";
    private static final String PREFS_LAST_FROM_UNIT = "last_from_unit";
    private static final String PREFS_LAST_TO_UNIT = "last_to_unit";

    public static final String PREFS_CURR_LAST_UPDT = "currency_last_update";
    public static final String PREFS_CURR_DATA = "currency_data";
    public static final String PREFS_CURR_FROM_INDEX = "from_currency_index";
    public static final String PREFS_CURR_TO_INDEX = "to_currency_index";

    private static Preferences mInstance;
    private final SharedPreferences mPrefs;
    private final Context mContext;
    private java.util.List<Object> cachedRegionalValues;
    private RegionalProfile cachedRegionalProfile;

    public static synchronized Preferences getInstance(Context context) {
        if (mInstance == null) {
            mInstance = new Preferences(context.getApplicationContext());
        }

        return mInstance;
    }

    private Preferences(Context context) {
        mPrefs = PreferenceManager.getDefaultSharedPreferences(context);
        mContext = context;
    }

    public static final String PREFS_PREFERRED_CURRENCY = "preferred_currency";
    public String getPreferredCurrency() {
        if (Integer.valueOf(1).equals(mPrefs.getAll().get(PREFS_REGIONAL_VERSION)))
            return getRegionalProfile().currency;
        var supported = PreferredCurrency.choices(mContext).stream().map(net.smartlogic.unitconverter.model.Currency::getCurrencyISOCode).collect(java.util.stream.Collectors.toList());
        String value;
        try { value = mPrefs.getString(PREFS_PREFERRED_CURRENCY, null); }
        catch (ClassCastException invalid) { value = null; }
        if (value == null || !supported.contains(value)) {
            value = PreferredCurrency.regionDefault(java.util.Locale.getDefault(), supported);
            mPrefs.edit().putString(PREFS_PREFERRED_CURRENCY, value).apply();
        }
        return value;
    }
    public void setPreferredCurrency(String code) {
        PreferredCurrency.find(mContext, code);
        mPrefs.edit().putString(PREFS_PREFERRED_CURRENCY, code).apply();
    }

    public SharedPreferences getPreferences() {
        return mPrefs;
    }

    /** Called before locale initialization or any read-generated default. */
    public synchronized void migrateRegionalPreferences(boolean existingInstallation) {
        Map<String, ?> values = mPrefs.getAll();
        if (Integer.valueOf(1).equals(values.get(PREFS_REGIONAL_VERSION))) return;
        RegionDefinition us = RegionRegistry.find("US");
        NumberFormatSettings defaults = us.defaults();
        String decimal = existingInstallation ? stringValue(values, PREFS_DECIMAL_SEPARATOR, ".") : ".";
        if (!(decimal.equals(".") || decimal.equals(","))) decimal = ".";
        String group = existingInstallation ? stringValue(values, PREFS_GROUP_SEPARATOR, "") : defaults.groupSeparator;
        if (group.equals("None")) group = "";
        if (group.length() > 1 || group.equals(decimal)) group = "";
        int places = 4;
        if (existingInstallation) {
            try { places = Integer.parseInt(stringValue(values, PREFS_NUMBER_OF_DECIMALS, "4")); }
            catch (NumberFormatException ignored) { }
            if (places < 0 || places > 10) places = 4;
        }
        var supported = PreferredCurrency.choices(mContext).stream()
                .map(net.smartlogic.unitconverter.model.Currency::getCurrencyISOCode)
                .collect(java.util.stream.Collectors.toList());
        String currency = existingInstallation ? stringValue(values, PREFS_PREFERRED_CURRENCY,
                PreferredCurrency.regionDefault(java.util.Locale.getDefault(), supported)) : "USD";
        if (!supported.contains(currency)) currency = "USD";
        mPrefs.edit().putInt(PREFS_REGIONAL_VERSION, 1).putString(PREFS_REGION, "US")
                .putString(PREFS_DECIMAL_SEPARATOR, decimal)
                .putString(PREFS_GROUP_SEPARATOR, group.isEmpty() ? "None" : group)
                .putString(PREFS_GROUP_PATTERN, NumberFormatSettings.INTERNATIONAL)
                .putString(PREFS_NUMBER_OF_DECIMALS, Integer.toString(places))
                .putString(PREFS_PREFERRED_CURRENCY, currency).apply();
    }

    private static String stringValue(Map<String, ?> values, String key, String fallback) {
        Object value = values.get(key);
        return value instanceof String ? (String) value : fallback;
    }

    public synchronized RegionalProfile getRegionalProfile() {
        Map<String, ?> values = mPrefs.getAll();
        java.util.List<Object> effectiveKeys = java.util.Arrays.asList(values.get(PREFS_REGION),
                values.get(PREFS_DECIMAL_SEPARATOR), values.get(PREFS_GROUP_SEPARATOR),
                values.get(PREFS_GROUP_PATTERN), values.get(PREFS_NUMBER_OF_DECIMALS),
                values.get(PREFS_PREFERRED_CURRENCY), values.get(PREFS_REGIONAL_VERSION));
        if (effectiveKeys.equals(cachedRegionalValues)) return cachedRegionalProfile;
        RegionDefinition region;
        try { region = RegionRegistry.find(stringValue(values, PREFS_REGION, "US")); }
        catch (IllegalArgumentException invalid) { region = RegionRegistry.find("US"); }
        NumberFormatSettings defaults = region.defaults();
        String decimal = stringValue(values, PREFS_DECIMAL_SEPARATOR, String.valueOf(defaults.decimalSeparator));
        if (decimal.length() != 1 || !(decimal.equals(".") || decimal.equals(",")
                || decimal.charAt(0) == defaults.decimalSeparator)) decimal = String.valueOf(defaults.decimalSeparator);
        String group = stringValue(values, PREFS_GROUP_SEPARATOR, defaults.groupSeparator);
        if (group.equals("None")) group = "";
        if (group.length() > 1 || group.equals(decimal)) group = "";
        String pattern = stringValue(values, PREFS_GROUP_PATTERN, defaults.groupingPattern);
        if (!NumberFormatSettings.INTERNATIONAL.equals(pattern) && !NumberFormatSettings.INDIAN.equals(pattern))
            pattern = defaults.groupingPattern;
        int places = 4;
        try { places = Integer.parseInt(stringValue(values, PREFS_NUMBER_OF_DECIMALS, "4")); }
        catch (NumberFormatException ignored) { }
        if (places < 0 || places > 10) places = 4;
        String currency = stringValue(values, PREFS_PREFERRED_CURRENCY, region.currency);
        try { PreferredCurrency.find(mContext, currency); }
        catch (IllegalArgumentException invalid) { currency = region.currency; }
        RegionalProfile profile = new RegionalProfile(region,
                new NumberFormatSettings(decimal.charAt(0), group, pattern, places), currency);
        cachedRegionalValues = effectiveKeys;
        cachedRegionalProfile = profile;
        return profile;
    }

    public synchronized void applyRegion(String code) {
        RegionDefinition region = RegionRegistry.find(code);
        if (getRegionalProfile().region.code.equals(code)) {
            mPrefs.edit().remove("regional_pending").apply();
            return;
        }
        writeRegionDefaults(region);
    }

    public synchronized void resetRegionDefaults() {
        writeRegionDefaults(getRegionalProfile().region);
    }

    private void writeRegionDefaults(RegionDefinition region) {
        NumberFormatSettings defaults = region.defaults();
        mPrefs.edit().putString(PREFS_REGION, region.code)
                .putString(PREFS_PREFERRED_CURRENCY, region.currency)
                .putString(PREFS_DECIMAL_SEPARATOR, String.valueOf(defaults.decimalSeparator))
                .putString(PREFS_GROUP_SEPARATOR, defaults.groupSeparator.isEmpty() ? "None" : defaults.groupSeparator)
                .putString(PREFS_GROUP_PATTERN, defaults.groupingPattern)
                .putString(PREFS_NUMBER_OF_DECIMALS, "4").remove("regional_pending").apply();
    }

    public void setNumberFormat(NumberFormatSettings settings) {
        mPrefs.edit().putString(PREFS_DECIMAL_SEPARATOR, String.valueOf(settings.decimalSeparator))
                .putString(PREFS_GROUP_SEPARATOR, settings.groupSeparator.isEmpty() ? "None" : settings.groupSeparator)
                .putString(PREFS_GROUP_PATTERN, settings.groupingPattern)
                .putString(PREFS_NUMBER_OF_DECIMALS, Integer.toString(settings.decimalPlaces)).apply();
    }

    private static final String PREFS_BMI_STATE = "bmi_state_v2";
    private static final String PREFS_BMI_STATE_LEGACY = "bmi_state_v1";
    public String getBmiState() {
        try {
            if (mPrefs.contains(PREFS_BMI_STATE)) return mPrefs.getString(PREFS_BMI_STATE, "");
            return mPrefs.getString(PREFS_BMI_STATE_LEGACY, "");
        } catch (ClassCastException invalid) { return ""; }
    }
    public void setBmiState(String state) { mPrefs.edit().putString(PREFS_BMI_STATE, state).apply(); }

    private static final String PREFS_FUEL_EFFICIENCY_STATE = "fuel_efficiency_state_v1";

    public String getFuelEfficiencyState() {
        try {
            return mPrefs.getString(PREFS_FUEL_EFFICIENCY_STATE, "");
        } catch (ClassCastException invalid) {
            return "";
        }
    }

    public void setFuelEfficiencyState(String state) {
        mPrefs.edit().putString(PREFS_FUEL_EFFICIENCY_STATE, state).apply();
    }

    private static final String PREFS_PERCENTAGE_STATE = "percentage_state_v1";

    public String getPercentageState() {
        try {
            return mPrefs.getString(PREFS_PERCENTAGE_STATE, "");
        } catch (ClassCastException invalid) {
            return "";
        }
    }

    public void setPercentageState(String state) {
        mPrefs.edit().putString(PREFS_PERCENTAGE_STATE, state).apply();
    }

    public boolean isKeySoundsEnabled() {
        return mPrefs.getBoolean(PREFS_KEY_SOUNDS, true);
    }

    public boolean isKeyVibrationEnabled() {
        return mPrefs.getBoolean(PREFS_KEY_VIBRATION, true);
    }

    public void setKeySoundsEnabled(boolean enabled) {
        mPrefs.edit().putBoolean(PREFS_KEY_SOUNDS, enabled).apply();
    }

    public void setKeyVibrationEnabled(boolean enabled) {
        mPrefs.edit().putBoolean(PREFS_KEY_VIBRATION, enabled).apply();
    }

    public String getSelectedThemeId() {
        try {
            return CalculatorThemes.fromId(mPrefs.getString(PREFS_SELECTED_THEME, CalculatorThemes.DEFAULT_ID)).id();
        } catch (ClassCastException invalidType) {
            return CalculatorThemes.DEFAULT_ID;
        }
    }

    public synchronized boolean setSelectedThemeId(String themeId) {
        long now = System.currentTimeMillis();
        reconcileThemeAccess(now, ThemeManager.hasProAccess(),
                !net.smartlogic.unitconverter.theme.ThemeRewardCoordinator.isBusy());
        if (!isThemeAvailable(themeId, now, ThemeManager.hasProAccess())) return false;
        // Clear a stale notice even when explicitly selecting the already-visible theme.
        mPrefs.edit().putString(PREFS_SELECTED_THEME, themeId)
                .remove(PREFS_THEME_NOTICE).remove(PREFS_PENDING_REWARDED_THEME).apply();
        return true;
    }

    public long getThemeExpiry(String themeId) {
        Object value = mPrefs.getAll().get(PREFS_THEME_EXPIRY_PREFIX + themeId);
        return value instanceof Long ? Math.max(0L, (Long) value) : 0L;
    }

    public boolean isThemeAvailable(String themeId, long now, boolean pro) {
        return net.smartlogic.unitconverter.BuildConfig.DEBUG && ThemeAccess.isKnown(themeId)
                || ThemeAccess.isAvailable(themeId, pro, getThemeExpiry(themeId), now);
    }

    /** Startup/foreground reconciliation. No timer mutates the visible theme. */
    public synchronized String reconcileThemeAccess(long now, boolean pro, boolean finishPending) {
        Map<String, ?> values = mPrefs.getAll();
        Object rawSelected = values.get(PREFS_SELECTED_THEME);
        String selected = getSelectedThemeId();
        Object version = values.get(PREFS_THEME_ACCESS_VERSION);
        boolean migration = !(version instanceof Integer) || (Integer) version < ThemeAccess.VERSION;
        SharedPreferences.Editor editor = mPrefs.edit();
        boolean changed = false;
        if (migration) {
            editor.putInt(PREFS_THEME_ACCESS_VERSION, ThemeAccess.VERSION)
                    .remove("theme_usage_days").remove("theme_last_usage_date")
                    .remove("theme_progression_version").remove("theme_grandfathered_id");
            changed = true;
        }
        Object pending = values.get(PREFS_PENDING_REWARDED_THEME);
        // Pending must represent a real, unexpired earned reward, not merely Pro access.
        if (finishPending && pending != null) {
            if (pending instanceof String && ThemeAccess.isKnown((String) pending)
                    && getThemeExpiry((String) pending) > now) {
                selected = (String) pending;
                editor.putString(PREFS_SELECTED_THEME, selected).remove(PREFS_THEME_NOTICE);
            }
            editor.remove(PREFS_PENDING_REWARDED_THEME);
            changed = true;
        }
        if (!isThemeAvailable(selected, now, pro)) {
            selected = CalculatorThemes.DEFAULT_ID;
            editor.putString(PREFS_SELECTED_THEME, selected)
                    .putString(PREFS_THEME_NOTICE, migration ? NOTICE_MIGRATED : NOTICE_EXPIRED);
            changed = true;
        } else if (rawSelected != null && !ThemeAccess.isKnown(rawSelected instanceof String ? (String) rawSelected : null)) {
            editor.putString(PREFS_SELECTED_THEME, selected);
            changed = true;
        }
        if (net.smartlogic.unitconverter.BuildConfig.DEBUG && values.containsKey(PREFS_THEME_NOTICE)) {
            editor.remove(PREFS_THEME_NOTICE);
            changed = true;
        }
        if (changed) editor.apply();
        return selected;
    }

    /** Call on the serialized reward executor. Commit completes before UI recovery. */
    public boolean saveThemeReward(String themeId, String attemptId, long rewardTime) {
        if (!ThemeAccess.isKnown(themeId) || ThemeAccess.isAlwaysFree(themeId)
                || attemptId == null || attemptId.isEmpty() || rewardTime < 0
                || rewardTime > Long.MAX_VALUE - ThemeAccess.REWARD_DURATION_MILLIS) return false;
        Map<String, ?> values = mPrefs.getAll();
        if (attemptId.equals(values.get(REWARD_ATTEMPT_PREFIX + themeId))) return false;
        if (getThemeExpiry(themeId) > rewardTime) return false;
        return mPrefs.edit()
                .putLong(PREFS_THEME_EXPIRY_PREFIX + themeId, rewardTime + ThemeAccess.REWARD_DURATION_MILLIS)
                .putString(REWARD_ATTEMPT_PREFIX + themeId, attemptId)
                .putString(PREFS_PENDING_REWARDED_THEME, themeId).commit();
    }

    public synchronized String consumeThemeNotice() {
        Object notice = mPrefs.getAll().get(PREFS_THEME_NOTICE);
        if (notice != null) mPrefs.edit().remove(PREFS_THEME_NOTICE).apply();
        return notice instanceof String ? (String) notice : null;
    }

    public int getLastConversion() {
        return mPrefs.getInt(PREFS_LAST_CONVERSION, 0);
    }

    public void setLastConversion(int conversionId) {
        mPrefs.edit().putInt(PREFS_LAST_CONVERSION, conversionId).apply();
    }

    public int getLastFromConversion() {
        return mPrefs.getInt(PREFS_LAST_FROM_UNIT, 0);
    }

    public void setLastFromConversion(int conversionId) {
        mPrefs.edit().putInt(PREFS_LAST_FROM_UNIT, conversionId).apply();
    }

    public int getLastToConversion() {
        return mPrefs.getInt(PREFS_LAST_TO_UNIT, 1);
    }

    public void setLastToConversion(int conversionId) {
        mPrefs.edit().putInt(PREFS_LAST_TO_UNIT, conversionId).apply();
    }

    public int getNumberDecimals() {
        if (Integer.valueOf(1).equals(mPrefs.getAll().get(PREFS_REGIONAL_VERSION)))
            return getRegionalProfile().numbers.decimalPlaces;
        try {
            return Integer.parseInt(mPrefs.getString(PREFS_NUMBER_OF_DECIMALS, mContext.getString(R.string.default_number_decimals)));
        } catch (NumberFormatException e) {
            return Integer.parseInt(mContext.getString(R.string.default_number_decimals));
        }
    }

    public String getDecimalSeparator() {
        if (Integer.valueOf(1).equals(mPrefs.getAll().get(PREFS_REGIONAL_VERSION)))
            return String.valueOf(getRegionalProfile().numbers.decimalSeparator);
        return mPrefs.getString(PREFS_DECIMAL_SEPARATOR, mContext.getString(R.string.default_decimal_separator));
    }

    public String getGroupSeparator() {
        if (Integer.valueOf(1).equals(mPrefs.getAll().get(PREFS_REGIONAL_VERSION))) {
            String group = getRegionalProfile().numbers.groupSeparator;
            return group.isEmpty() ? "None" : group;
        }
        return mPrefs.getString(PREFS_GROUP_SEPARATOR, mContext.getString(R.string.default_group_separator));
    }

    public void setCurrencyLastUpdateDate(long timeInMilli) {
        mPrefs.edit().putLong(PREFS_CURR_LAST_UPDT, timeInMilli).apply();
    }

    public long getCurrencyLastUpdateDate() {
        return mPrefs.getLong(PREFS_CURR_LAST_UPDT,0);
    }

    public void setCurrencyResponse(String response) {
        mPrefs.edit().putString(PREFS_CURR_DATA, response).apply();
    }

    public void setCurrencySnapshot(String response, long fetchedAt) {
        mPrefs.edit().putString(PREFS_CURR_DATA, response)
                .putLong(PREFS_CURR_LAST_UPDT, fetchedAt).apply();
    }

    public String getCurrencyResponse() {
        return mPrefs.getString(PREFS_CURR_DATA, "");
    }

    public void setFromCurrencyIndex(int index) {
        mPrefs.edit().putInt(PREFS_CURR_FROM_INDEX, index).apply();
    }

    public int getFromCurrencyIndex() {
        return mPrefs.getInt(PREFS_CURR_FROM_INDEX, 31);
    }

    private static final String PREFS_CURR_ADDITIONAL_INDEX = "additional_currency_index";

    public int getAdditionalCurrencyIndex() {
        return mPrefs.getInt(PREFS_CURR_ADDITIONAL_INDEX, 11);
    }

    public void setAdditionalCurrencyIndex(int index) {
        mPrefs.edit().putInt(PREFS_CURR_ADDITIONAL_INDEX, index).apply();
    }

    public void setToCurrencyIndex(int index) {
        mPrefs.edit().putInt(PREFS_CURR_TO_INDEX, index).apply();
    }

    public int getToCurrencyIndex() {
        return mPrefs.getInt(PREFS_CURR_TO_INDEX, 32);
    }
}
