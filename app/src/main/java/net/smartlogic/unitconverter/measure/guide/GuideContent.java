package net.smartlogic.unitconverter.measure.guide;

import androidx.annotation.ArrayRes;

import net.smartlogic.unitconverter.R;
import net.smartlogic.unitconverter.model.CalculatorCatalog;

/** Single source for the (i) page and the Guide pager. Title and icon come from the catalog. */
public final class GuideContent {
    public static final class Entry {
        public final String toolId;
        @ArrayRes public final int steps, tips;

        private Entry(String toolId, int steps, int tips) {
            this.toolId = toolId;
            this.steps = steps;
            this.tips = tips;
        }
    }

    public static final Entry[] ENTRIES = {
            new Entry(CalculatorCatalog.ID_LEVEL, R.array.guide_level_steps, R.array.guide_level_tips),
            new Entry(CalculatorCatalog.ID_INCLINOMETER, R.array.guide_inclinometer_steps, R.array.guide_inclinometer_tips),
            new Entry(CalculatorCatalog.ID_PROTRACTOR, R.array.guide_protractor_steps, R.array.guide_protractor_tips),
            new Entry(CalculatorCatalog.ID_COMPASS, R.array.guide_compass_steps, R.array.guide_compass_tips),
            new Entry(CalculatorCatalog.ID_MEASURE_VOLUME, R.array.guide_volume_steps, R.array.guide_volume_tips),
            new Entry(CalculatorCatalog.ID_PYTHAGORAS, R.array.guide_pythagoras_steps, R.array.guide_pythagoras_tips),
            new Entry(CalculatorCatalog.ID_SHAPES, R.array.guide_shapes_steps, R.array.guide_shapes_tips),
            new Entry(CalculatorCatalog.ID_FRACTIONS, R.array.guide_fractions_steps, R.array.guide_fractions_tips),
            new Entry(CalculatorCatalog.ID_SOUND, R.array.guide_sound_steps, R.array.guide_sound_tips),
            new Entry(CalculatorCatalog.ID_RULER, R.array.guide_ruler_steps, R.array.guide_ruler_tips),
            new Entry(CalculatorCatalog.ID_MEASURE_CALC, R.array.guide_measure_calc_steps, R.array.guide_measure_calc_tips),
    };

    private GuideContent() {
    }

    /** Returns -1 when the tool has no guide page. */
    public static int indexOf(String toolId) {
        for (int i = 0; i < ENTRIES.length; i++) if (ENTRIES[i].toolId.equals(toolId)) return i;
        return -1;
    }
}
