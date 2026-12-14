package net.smartlogic.unitconverter.model;

import androidx.annotation.DrawableRes;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.StringRes;

import net.smartlogic.unitconverter.R;
import net.smartlogic.unitconverter.graphy.integration.CalculationSnapshot;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Registry of implemented calculators and converters for navigation, explore, and favorites.
 */
public final class CalculatorCatalog {

    public static final String ID_BASIC = CalculationSnapshot.BASIC_CALCULATOR_ID;
    public static final String ID_UNIT = "unit_converter";
    public static final String ID_CURRENCY = "currency";
    public static final String ID_TIMER = "timer";
    public static final String ID_AGE = "age_calculator";
    public static final String ID_EMI = "emi_calculator";
    public static final String ID_FD = "fd_calculator", ID_RD = "rd_calculator", ID_SIP = "sip_calculator";
    public static final String ID_BMI = "bmi_calculator";
    public static final String ID_FUEL_EFFICIENCY = "fuel_efficiency_calculator";
    public static final String ID_PERCENTAGE = "percentage_calculator";
    public static final String ID_LEVEL = "bubble_level";
    public static final String ID_INCLINOMETER = "inclinometer";
    public static final String ID_PROTRACTOR = "protractor";
    public static final String ID_COMPASS = "compass";
    public static final String ID_MEASURE_VOLUME = "measure_volume";
    public static final String ID_PYTHAGORAS = "pythagoras";
    public static final String ID_SHAPES = "shapes";
    public static final String ID_FRACTIONS = "fractions";
    public static final String ID_SOUND = "sound_meter";
    public static final String ID_RULER = "ruler";
    public static final String ID_MEASURE_CALC = "measure-calc";
    private static final String UNIT_PREFIX = "unit:";

    public enum Destination {
        BASIC_CALCULATOR,
        UNIT_CONVERTER,
        UNIT_CATEGORY,
        CURRENCY,
        EXPLORE,
        FAVORITES,
        SETTINGS,
        HISTORY,
        TIMER,
        AGE_CALCULATOR,
        BMI_CALCULATOR,
        FUEL_EFFICIENCY_CALCULATOR,
        PERCENTAGE_CALCULATOR,
        EMI_CALCULATOR,
        FD_CALCULATOR,
        RD_CALCULATOR,
        SIP_CALCULATOR,
        RATE_APP,
        SHARE_APP,
        MEASURE_TOOL,
        MEASURE_PROJECTS
    }

    public static final class Entry {
        public final String id;
        @StringRes public final int titleRes;
        @DrawableRes public final int iconRes;
        public final Destination destination;
        public final int unitCategoryId;
        public final int menuId;

        Entry(String id,
              @StringRes int titleRes,
              @DrawableRes int iconRes,
              Destination destination,
              int unitCategoryId,
              int menuId) {
            this.id = id;
            this.titleRes = titleRes;
            this.iconRes = iconRes;
            this.destination = destination;
            this.unitCategoryId = unitCategoryId;
            this.menuId = menuId;
        }

        /** Every tool can be a favourite; the Unit Converter is covered by its categories. */
        public boolean isFavoriteEligible() {
            return isTool() && destination != Destination.UNIT_CONVERTER;
        }

        public boolean isTool() {
            return switch (destination) {
                case BASIC_CALCULATOR, UNIT_CONVERTER, UNIT_CATEGORY, CURRENCY, TIMER,
                        AGE_CALCULATOR, BMI_CALCULATOR, FUEL_EFFICIENCY_CALCULATOR,
                        PERCENTAGE_CALCULATOR, EMI_CALCULATOR, FD_CALCULATOR,
                        RD_CALCULATOR, SIP_CALCULATOR, MEASURE_TOOL -> true;
                default -> false;
            };
        }
    }

    public static final class Section {
        @StringRes public final int titleRes;
        public final List<Entry> entries;

        Section(@StringRes int titleRes, List<Entry> entries) {
            this.titleRes = titleRes;
            this.entries = entries;
        }
    }

    private static final Map<String, Entry> BY_ID = new LinkedHashMap<>();
    private static final List<Section> SECTIONS = new ArrayList<>();
    private static final List<Entry> FAVORITE_ELIGIBLE = new ArrayList<>();
    private static int nextMenuId = 1;

    static {
        List<Entry> calculators = new ArrayList<>();
        calculators.add(register(entry(ID_BASIC, R.string.calculator, R.drawable.ic_calculator,
                Destination.BASIC_CALCULATOR, -1)));
        SECTIONS.add(new Section(R.string.drawer_section_calculators, calculators));

        register(entry(unitId(Conversion.LENGTH), R.string.length, R.drawable.ic_length,
                Destination.UNIT_CATEGORY, Conversion.LENGTH));
        register(entry(unitId(Conversion.AREA), R.string.area, R.drawable.ic_area,
                Destination.UNIT_CATEGORY, Conversion.AREA));
        register(entry(unitId(Conversion.TIME), R.string.time, R.drawable.ic_time,
                Destination.UNIT_CATEGORY, Conversion.TIME));
        register(entry(unitId(Conversion.TEMPERATURE), R.string.temperature, R.drawable.ic_temperature,
                Destination.UNIT_CATEGORY, Conversion.TEMPERATURE));
        register(entry(unitId(Conversion.MASS), R.string.mass, R.drawable.ic_mass,
                Destination.UNIT_CATEGORY, Conversion.MASS));
        register(entry(unitId(Conversion.STORAGE), R.string.storage, R.drawable.ic_storage,
                Destination.UNIT_CATEGORY, Conversion.STORAGE));
        register(entry(unitId(Conversion.FUEL), R.string.fuel_consumption, R.drawable.ic_fuel,
                Destination.UNIT_CATEGORY, Conversion.FUEL));
        register(entry(unitId(Conversion.COOKING), R.string.cooking, R.drawable.ic_cooking,
                Destination.UNIT_CATEGORY, Conversion.COOKING));
        register(entry(unitId(Conversion.SPEED), R.string.speed, R.drawable.ic_speed,
                Destination.UNIT_CATEGORY, Conversion.SPEED));
        register(entry(unitId(Conversion.VOLUME), R.string.volume, R.drawable.ic_volume,
                Destination.UNIT_CATEGORY, Conversion.VOLUME));
        register(entry(unitId(Conversion.POWER), R.string.power, R.drawable.ic_power,
                Destination.UNIT_CATEGORY, Conversion.POWER));
        register(entry(unitId(Conversion.PRESSURE), R.string.pressure, R.drawable.ic_pressure,
                Destination.UNIT_CATEGORY, Conversion.PRESSURE));
        register(entry(unitId(Conversion.ENERGY), R.string.energy, R.drawable.ic_energy,
                Destination.UNIT_CATEGORY, Conversion.ENERGY));
        register(entry(unitId(Conversion.TORQUE), R.string.torque, R.drawable.ic_torque,
                Destination.UNIT_CATEGORY, Conversion.TORQUE));

        List<Entry> converters = new ArrayList<>();
        converters.add(register(entry(ID_UNIT, R.string.drawer_unit_converter, R.drawable.ic_converter,
                Destination.UNIT_CONVERTER, -1)));
        converters.add(register(entry(ID_CURRENCY, R.string.currency_converter, R.drawable.ic_currency_converter,
                Destination.CURRENCY, -1)));
        SECTIONS.add(new Section(R.string.drawer_section_converter, converters));

        List<Entry> utilities = new ArrayList<>();
        utilities.add(register(entry(ID_TIMER, R.string.timer, R.drawable.ic_timer,
                Destination.TIMER, -1)));
        // Register once here to preserve existing menu IDs and stored favorites.

        List<Entry> general = new ArrayList<>();
        general.add(register(entry("explore", R.string.nav_explore, R.drawable.ic_explore, Destination.EXPLORE, -1)));
        general.add(register(entry("favorites", R.string.nav_favorites, R.drawable.ic_favorite, Destination.FAVORITES, -1)));
        general.add(register(entry("settings", R.string.title_activity_settings, R.drawable.ic_tune,
                Destination.SETTINGS, -1)));
        general.add(register(entry("history", R.string.nav_history, R.drawable.ic_history, Destination.HISTORY, -1)));
        general.add(register(entry("rate", R.string.pref_rate_title, R.drawable.ic_explore, Destination.RATE_APP, -1)));
        general.add(register(entry("share", R.string.pref_share_title, R.drawable.share, Destination.SHARE_APP, -1)));
        SECTIONS.add(new Section(R.string.drawer_section_general, general));
        // Append so existing runtime menu IDs remain stable.
        register(entry(unitId(Conversion.ANGLE), R.string.angle, R.drawable.ic_angle,
                Destination.UNIT_CATEGORY, Conversion.ANGLE));
        List<Entry> tools = new ArrayList<>();
        tools.add(register(entry(ID_AGE, R.string.age_calculator, R.drawable.ic_birthday,
                Destination.AGE_CALCULATOR, -1)));
        tools.add(register(entry(ID_BMI, R.string.bmi_calculator, R.drawable.ic_bmi,
                Destination.BMI_CALCULATOR, -1)));
        tools.add(register(entry(ID_FUEL_EFFICIENCY, R.string.fuel_efficiency_calculator, R.drawable.ic_fuel,
                Destination.FUEL_EFFICIENCY_CALCULATOR, -1)));
        // Append registration to retain every existing catalog/menu identity.
        // Finance registration is appended to preserve existing menu identities.
        List<Entry> finance = new ArrayList<>();
        finance.add(register(entry(ID_EMI, R.string.emi_calculator, R.drawable.ic_emi,
                Destination.EMI_CALCULATOR, -1)));
        finance.add(register(entry(ID_FD, R.string.fd_calculator, R.drawable.ic_fixed_deposit, Destination.FD_CALCULATOR, -1)));
        finance.add(register(entry(ID_RD, R.string.rd_calculator, R.drawable.ic_recurring_deposit, Destination.RD_CALCULATOR, -1)));
        finance.add(register(entry(ID_SIP, R.string.sip_calculator, R.drawable.ic_sip, Destination.SIP_CALCULATOR, -1)));
        tools.add(BY_ID.get(ID_TIMER));
        SECTIONS.add(SECTIONS.size() - 1, new Section(R.string.drawer_section_tools, tools));
        SECTIONS.add(2, new Section(R.string.drawer_section_finance, finance));
        // Append after existing menu IDs so stored favorites remain stable.
        SECTIONS.get(0).entries.add(register(entry(ID_PERCENTAGE, R.string.percentage_calculator,
                R.drawable.ic_percentage, Destination.PERCENTAGE_CALCULATOR, -1)));
        // Measure tools are appended last for the same reason; General stays the final section.
        List<Entry> measure = new ArrayList<>();
        measure.add(register(entry(ID_LEVEL, R.string.measure_tool_level, R.drawable.ic_measure_level,
                Destination.MEASURE_TOOL, -1)));
        measure.add(register(entry(ID_INCLINOMETER, R.string.measure_tool_inclinometer, R.drawable.ic_measure_inclinometer,
                Destination.MEASURE_TOOL, -1)));
        measure.add(register(entry(ID_PROTRACTOR, R.string.measure_tool_protractor, R.drawable.ic_measure_protractor,
                Destination.MEASURE_TOOL, -1)));
        measure.add(register(entry(ID_COMPASS, R.string.measure_tool_compass, R.drawable.ic_measure_compass,
                Destination.MEASURE_TOOL, -1)));
        measure.add(register(entry(ID_MEASURE_VOLUME, R.string.measure_tool_volume, R.drawable.ic_measure_volume,
                Destination.MEASURE_TOOL, -1)));
        measure.add(register(entry(ID_PYTHAGORAS, R.string.measure_tool_pythagoras, R.drawable.ic_measure_pythagoras,
                Destination.MEASURE_TOOL, -1)));
        measure.add(register(entry(ID_SHAPES, R.string.measure_tool_shapes, R.drawable.ic_measure_shapes,
                Destination.MEASURE_TOOL, -1)));
        measure.add(register(entry(ID_FRACTIONS, R.string.measure_tool_fractions, R.drawable.ic_measure_fractions,
                Destination.MEASURE_TOOL, -1)));
        measure.add(register(entry(ID_SOUND, R.string.measure_tool_sound, R.drawable.ic_measure_sound,
                Destination.MEASURE_TOOL, -1)));
        measure.add(register(entry(ID_RULER, R.string.measure_tool_ruler, R.drawable.ic_measure_ruler,
                Destination.MEASURE_TOOL, -1)));
        measure.add(register(entry(ID_MEASURE_CALC, R.string.measure_tool_calc, R.drawable.ic_measure_calc,
                Destination.MEASURE_TOOL, -1)));
        measure.add(register(entry("measure_projects", R.string.projects_title, R.drawable.ic_history,
                Destination.MEASURE_PROJECTS, -1)));
        SECTIONS.add(SECTIONS.size() - 1, new Section(R.string.drawer_section_measure, measure));
    }

    private CalculatorCatalog() {
    }

    private static Entry entry(String id,
                               @StringRes int titleRes,
                               @DrawableRes int iconRes,
                               Destination destination,
                               int unitCategoryId) {
        return new Entry(id, titleRes, iconRes, destination, unitCategoryId, nextMenuId++);
    }

    private static Entry register(@NonNull Entry entry) {
        BY_ID.put(entry.id, entry);
        if (entry.isFavoriteEligible()) {
            FAVORITE_ELIGIBLE.add(entry);
        }
        return entry;
    }

    @NonNull
    public static List<Section> getSections() {
        return Collections.unmodifiableList(SECTIONS);
    }

    /** Main tools in drawer order; category choices remain inside Unit Converter. */
    @NonNull public static List<Entry> getStartupEntries() {
        List<Entry> entries = new ArrayList<>();
        for (Section section : SECTIONS) for (Entry entry : section.entries) {
            if (entry.isTool()) entries.add(entry);
        }
        // Unit categories sit outside the drawer sections.
        for (Entry entry : BY_ID.values()) if (entry.destination == Destination.UNIT_CATEGORY) entries.add(entry);
        return Collections.unmodifiableList(entries);
    }

    public static boolean isStartupId(String id) {
        Entry entry = BY_ID.get(id);
        return entry != null && entry.isTool();
    }

    @NonNull
    public static List<Entry> getFavoriteEligibleEntries() {
        return Collections.unmodifiableList(FAVORITE_ELIGIBLE);
    }

    @Nullable
    public static Entry getById(@NonNull String id) {
        return BY_ID.get(id);
    }

    @Nullable
    public static Entry getByMenuId(int menuId) {
        for (Entry entry : BY_ID.values()) {
            if (entry.menuId == menuId) {
                return entry;
            }
        }
        return null;
    }

    public static boolean isMeasureId(String id) {
        Entry entry = BY_ID.get(id);
        return entry != null && entry.destination == Destination.MEASURE_TOOL;
    }

    /** List title that tells a unit category apart from a tool with the same name, such as Volume. */
    @NonNull
    public static String displayTitle(@NonNull android.content.Context context, @NonNull Entry entry) {
        String title = context.getString(entry.titleRes);
        return entry.destination == Destination.UNIT_CATEGORY
                ? context.getString(R.string.history_metadata, title, context.getString(R.string.drawer_section_converter))
                : title;
    }

    @NonNull
    public static String titleForId(@NonNull android.content.Context context, @NonNull String id) {
        Entry entry = getById(id);
        if (entry != null) {
            return context.getString(entry.titleRes);
        }
        return context.getString(R.string.calculator);
    }

    @NonNull
    public static String unitId(int categoryId) {
        return UNIT_PREFIX + categoryId;
    }
}
