package net.smartlogic.unitconverter.measure;

import androidx.annotation.IdRes;
import androidx.annotation.NonNull;

import net.smartlogic.unitconverter.R;
import net.smartlogic.unitconverter.measure.common.ComingSoonFragment;
import net.smartlogic.unitconverter.measure.compass.CompassFragment;
import net.smartlogic.unitconverter.measure.incl.InclinometerFragment;
import net.smartlogic.unitconverter.measure.level.LevelFragment;
import net.smartlogic.unitconverter.measure.protractor.ProtractorFragment;
import net.smartlogic.unitconverter.measure.common.MeasureFragment;
import net.smartlogic.unitconverter.measure.sound.SoundMeterFragment;
import net.smartlogic.unitconverter.measure.fraction.FractionFragment;
import net.smartlogic.unitconverter.measure.measurecalc.MeasureCalcFragment;
import net.smartlogic.unitconverter.measure.pythagoras.PythagorasFragment;
import net.smartlogic.unitconverter.measure.ruler.RulerFragment;
import net.smartlogic.unitconverter.measure.shapes.ShapesFragment;
import net.smartlogic.unitconverter.measure.volume.VolumeFragment;
import net.smartlogic.unitconverter.model.CalculatorCatalog;

/** Single registry of measure tools: catalog id, host view id and fragment factory. */
public final class MeasureTools {
    private static final String[] IDS = {
            CalculatorCatalog.ID_LEVEL, CalculatorCatalog.ID_INCLINOMETER, CalculatorCatalog.ID_PROTRACTOR,
            CalculatorCatalog.ID_COMPASS, CalculatorCatalog.ID_MEASURE_VOLUME, CalculatorCatalog.ID_PYTHAGORAS,
            CalculatorCatalog.ID_SHAPES, CalculatorCatalog.ID_FRACTIONS, CalculatorCatalog.ID_SOUND,
            CalculatorCatalog.ID_RULER, CalculatorCatalog.ID_MEASURE_CALC};
    private static final int[] VIEW_IDS = {
            R.id.measure_level, R.id.measure_inclinometer, R.id.measure_protractor, R.id.measure_compass,
            R.id.measure_volume, R.id.measure_pythagoras, R.id.measure_shapes, R.id.measure_fractions,
            R.id.measure_sound, R.id.measure_ruler, R.id.measure_calc};

    private MeasureTools() {
    }

    public static int[] viewIds() {
        return VIEW_IDS.clone();
    }

    public static boolean isMeasure(int viewId) {
        return idFor(viewId) != null;
    }

    public static String idFor(int viewId) {
        for (int i = 0; i < VIEW_IDS.length; i++) if (VIEW_IDS[i] == viewId) return IDS[i];
        return null;
    }

    /** Returns 0 when the catalog id is not a measure tool. */
    @IdRes public static int viewIdFor(String catalogId) {
        for (int i = 0; i < IDS.length; i++) if (IDS[i].equals(catalogId)) return VIEW_IDS[i];
        return 0;
    }

    /** Add one case per tool here; MainActivity needs no other change. */
    @NonNull public static MeasureFragment create(int viewId) {
        if (viewId == R.id.measure_level) return new LevelFragment();
        if (viewId == R.id.measure_inclinometer) return new InclinometerFragment();
        if (viewId == R.id.measure_protractor) return new ProtractorFragment();
        if (viewId == R.id.measure_compass) return new CompassFragment();
        if (viewId == R.id.measure_sound) return new SoundMeterFragment();
        if (viewId == R.id.measure_volume) return new VolumeFragment();
        if (viewId == R.id.measure_pythagoras) return new PythagorasFragment();
        if (viewId == R.id.measure_shapes) return new ShapesFragment();
        if (viewId == R.id.measure_fractions) return new FractionFragment();
        if (viewId == R.id.measure_ruler) return new RulerFragment();
        if (viewId == R.id.measure_calc) return new MeasureCalcFragment();
        return ComingSoonFragment.create(idFor(viewId));
    }
}
