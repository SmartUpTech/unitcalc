package net.smartlogic.unitconverter.model;

import net.smartlogic.unitconverter.R;

import org.junit.Test;

import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

public class CalculatorCatalogTest {

    @Test
    public void drawerSections_groupConvertersUnderSingleCategory() {
        List<CalculatorCatalog.Section> sections = CalculatorCatalog.getSections();

        assertEquals(6, sections.size()); // Measure sits before General.
        assertEquals(R.string.drawer_section_calculators, sections.get(0).titleRes);
        assertEquals(2, sections.get(0).entries.size());
        assertEquals(CalculatorCatalog.ID_BASIC, sections.get(0).entries.get(0).id);
        assertEquals(CalculatorCatalog.ID_PERCENTAGE, sections.get(0).entries.get(1).id);
        assertEquals(CalculatorCatalog.Destination.PERCENTAGE_CALCULATOR,
                sections.get(0).entries.get(1).destination);
        assertEquals(R.string.drawer_section_converter, sections.get(1).titleRes);
        assertEquals(R.string.drawer_section_finance, sections.get(2).titleRes);
        assertEquals(4, sections.get(2).entries.size());
        assertEquals(CalculatorCatalog.ID_FD, sections.get(2).entries.get(1).id);
        assertEquals(CalculatorCatalog.ID_RD, sections.get(2).entries.get(2).id);
        assertEquals(CalculatorCatalog.ID_SIP, sections.get(2).entries.get(3).id);
        for (var entry : sections.get(2).entries) assertTrue(entry.isFavoriteEligible());
        assertEquals(CalculatorCatalog.ID_EMI, sections.get(2).entries.get(0).id);
        assertEquals(R.string.drawer_section_tools, sections.get(3).titleRes);
        assertEquals(CalculatorCatalog.ID_AGE, sections.get(3).entries.get(0).id);
        assertEquals(4, sections.get(3).entries.size());
        assertEquals(CalculatorCatalog.ID_FUEL_EFFICIENCY, sections.get(3).entries.get(2).id);
        assertEquals(CalculatorCatalog.Destination.FUEL_EFFICIENCY_CALCULATOR,
                sections.get(3).entries.get(2).destination);
        assertEquals(CalculatorCatalog.ID_TIMER, sections.get(3).entries.get(3).id);
        assertEquals(CalculatorCatalog.ID_BMI, sections.get(3).entries.get(1).id);
        assertEquals(CalculatorCatalog.Destination.BMI_CALCULATOR, sections.get(3).entries.get(1).destination);
        assertEquals(R.string.drawer_section_measure, sections.get(4).titleRes);
        assertEquals(R.string.drawer_section_general, sections.get(5).titleRes);

        CalculatorCatalog.Section converterSection = sections.get(1);
        assertEquals(2, converterSection.entries.size());
        assertEquals(CalculatorCatalog.ID_UNIT, converterSection.entries.get(0).id);
        assertEquals(R.string.drawer_unit_converter, converterSection.entries.get(0).titleRes);
        assertEquals(CalculatorCatalog.Destination.UNIT_CONVERTER, converterSection.entries.get(0).destination);
        assertEquals(CalculatorCatalog.ID_CURRENCY, converterSection.entries.get(1).id);
        assertEquals(R.string.currency_converter, converterSection.entries.get(1).titleRes);
        assertEquals(CalculatorCatalog.Destination.CURRENCY, converterSection.entries.get(1).destination);
    }

    @Test
    public void unitCategoriesRemainAvailableForExploreAndFavorites() {
        assertNotNull(CalculatorCatalog.getById(CalculatorCatalog.unitId(Conversion.LENGTH)));
        var angle = CalculatorCatalog.getById(CalculatorCatalog.unitId(Conversion.ANGLE));
        assertNotNull(angle);
        assertEquals(CalculatorCatalog.Destination.UNIT_CATEGORY, angle.destination);
        assertEquals(Conversion.ANGLE, angle.unitCategoryId);
        assertTrue(angle.isFavoriteEligible());

        boolean hasUnitCategory = false;
        for (CalculatorCatalog.Entry entry : CalculatorCatalog.getFavoriteEligibleEntries()) {
            if (entry.destination == CalculatorCatalog.Destination.UNIT_CATEGORY) {
                hasUnitCategory = true;
                break;
            }
        }
        assertTrue(hasUnitCategory);
    }

    @Test
    public void timerEntry_isFavoriteEligible() {
        CalculatorCatalog.Entry entry = CalculatorCatalog.getById(CalculatorCatalog.ID_TIMER);
        assertNotNull(entry);
        assertTrue(entry.isFavoriteEligible());
        assertEquals(CalculatorCatalog.Destination.TIMER, entry.destination);
    }

    @Test
    public void drawerUnitConverterEntry_isNotFavoriteEligible() {
        CalculatorCatalog.Entry entry = CalculatorCatalog.getById(CalculatorCatalog.ID_UNIT);
        assertNotNull(entry);
        assertFalse(entry.isFavoriteEligible());
    }

    @Test
    public void everyToolCanStartTheAppAndEveryToolButTheUnitHostCanBeAFavourite() {
        for (CalculatorCatalog.Section section : CalculatorCatalog.getSections()) {
            for (CalculatorCatalog.Entry entry : section.entries) {
                if (!entry.isTool()) continue;
                assertTrue(entry.id, CalculatorCatalog.isStartupId(entry.id));
                if (!CalculatorCatalog.ID_UNIT.equals(entry.id)) assertTrue(entry.id, entry.isFavoriteEligible());
            }
        }
        for (CalculatorCatalog.Entry entry : CalculatorCatalog.getFavoriteEligibleEntries()) {
            assertTrue(entry.id, CalculatorCatalog.isStartupId(entry.id));
        }
    }
}
