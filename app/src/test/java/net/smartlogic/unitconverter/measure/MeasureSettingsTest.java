package net.smartlogic.unitconverter.measure;

import android.app.Application;

import net.smartlogic.unitconverter.helper.Preferences;
import net.smartlogic.unitconverter.measure.guide.GuideContent;
import net.smartlogic.unitconverter.model.CalculatorCatalog;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import java.util.Locale;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

@RunWith(RobolectricTestRunner.class)
@Config(application = Application.class, sdk = 35)
public class MeasureSettingsTest {
    private final Locale original = Locale.getDefault();
    private Preferences preferences;

    @Before public void clear() {
        preferences = Preferences.getInstance(RuntimeEnvironment.getApplication());
        preferences.getPreferences().edit().clear().commit();
    }

    @After public void restoreLocale() {
        Locale.setDefault(original);
    }

    @Test public void unitsDefaultToImperialOnlyInImperialRegions() {
        for (String region : new String[]{"US", "GB", "LR", "MM"}) {
            Locale.setDefault(new Locale("en", region));
            assertEquals("ft", preferences.getMeasureUnit(Preferences.PREFS_MEASURE_UNIT_LENGTH));
            assertEquals("mi", preferences.getMeasureUnit(Preferences.PREFS_MEASURE_UNIT_DISTANCE));
            assertEquals("ft²", preferences.getMeasureUnit(Preferences.PREFS_MEASURE_UNIT_AREA));
        }
        Locale.setDefault(new Locale("en", "IN"));
        assertEquals("m", preferences.getMeasureUnit(Preferences.PREFS_MEASURE_UNIT_LENGTH));
        assertEquals("m³", preferences.getMeasureUnit(Preferences.PREFS_MEASURE_UNIT_VOLUME));
        assertEquals("°", preferences.getMeasureUnit(Preferences.PREFS_MEASURE_UNIT_ANGLE));
    }

    @Test public void lastUsedOpensTheRecordedToolAndUnknownIdsFallBack() {
        preferences.setStartupScreen(Preferences.STARTUP_LAST_USED);
        assertEquals(CalculatorCatalog.ID_BASIC, preferences.getStartupTarget());
        preferences.setLastUsedTool(CalculatorCatalog.ID_LEVEL);
        assertEquals(CalculatorCatalog.ID_LEVEL, preferences.getStartupTarget());
        preferences.setLastUsedTool("removed_tool");
        assertEquals(CalculatorCatalog.ID_LEVEL, preferences.getStartupTarget());
        preferences.getPreferences().edit().putString("last_used_tool", "removed_tool").commit();
        assertEquals(CalculatorCatalog.ID_BASIC, preferences.getStartupTarget());
    }

    @Test public void everyMeasureToolHasAGuide() {
        for (CalculatorCatalog.Section section : CalculatorCatalog.getSections()) {
            for (CalculatorCatalog.Entry entry : section.entries) {
                if (entry.destination == CalculatorCatalog.Destination.MEASURE_TOOL) {
                    assertTrue(entry.id, GuideContent.indexOf(entry.id) >= 0);
                }
            }
        }
    }
}
