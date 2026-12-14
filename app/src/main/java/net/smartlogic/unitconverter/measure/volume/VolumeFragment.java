package net.smartlogic.unitconverter.measure.volume;

import androidx.annotation.NonNull;

import net.smartlogic.unitconverter.R;
import net.smartlogic.unitconverter.graphy.chart.ValueChartData;
import net.smartlogic.unitconverter.helper.Preferences;
import net.smartlogic.unitconverter.measure.common.ExactMath;
import net.smartlogic.unitconverter.measure.common.SoftwareMeasureFragment;
import net.smartlogic.unitconverter.model.CalculatorCatalog;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

public final class VolumeFragment extends SoftwareMeasureFragment {
    private static final int CHART_STEPS = 10;

    @NonNull @Override public String toolId() { return CalculatorCatalog.ID_MEASURE_VOLUME; }
    @Override public int helpRes() { return R.string.volume_help; }

    private VolumeMath.Shape shape() {
        return VolumeMath.Shape.values()[primary()];
    }

    @Override protected String[] primaryOptions() {
        return new String[]{getString(R.string.volume_box), getString(R.string.volume_cylinder),
                getString(R.string.volume_sphere), getString(R.string.volume_cone)};
    }

    @Override protected Field[] fields() {
        Field radius = new Field(R.string.volume_radius, Input.LENGTH);
        Field height = new Field(R.string.volume_height, Input.LENGTH);
        return switch (shape()) {
            case BOX -> new Field[]{new Field(R.string.volume_length, Input.LENGTH),
                    new Field(R.string.volume_width, Input.LENGTH), height};
            case SPHERE -> new Field[]{radius};
            case CYLINDER, CONE -> new Field[]{radius, height};
        };
    }

    @Override protected Output calculate() {
        Output out = new Output();
        out.caption = getString(R.string.volume_caption);
        int count = fields().length;
        BigDecimal[] metres = new BigDecimal[count];
        for (int i = 0; i < count; i++) {
            metres[i] = length(i, "m");
            if (metres[i] == null) return out;
        }
        BigDecimal volume = VolumeMath.volume(shape(), metres);
        boolean imperial = "ft³".equals(Preferences.getInstance(requireContext())
                .getMeasureUnit(Preferences.PREFS_MEASURE_UNIT_VOLUME));
        String cubicMetres = format(volume, 4) + " m³";
        String cubicFeet = format(VolumeMath.cubicFeet(volume), 4) + " ft³";
        out.value = imperial ? cubicFeet : cubicMetres;
        if (shape() == VolumeMath.Shape.BOX) {
            out.detail(getString(R.string.volume_floor_area),
                    area(VolumeMath.floorArea(metres[0], metres[1]), imperial));
            out.detail(getString(R.string.volume_wall_area),
                    area(VolumeMath.wallArea(metres[0], metres[1], metres[2]), imperial));
        }
        out.detail(getString(R.string.volume_litres), format(VolumeMath.litres(volume), 2) + " L");
        if (shape() != VolumeMath.Shape.BOX) {
            out.detail(getString(imperial ? R.string.volume_cubic_metres : R.string.volume_cubic_feet),
                    imperial ? cubicMetres : cubicFeet);
        }
        out.formula = getString(switch (shape()) {
            case BOX -> R.string.volume_formula_box;
            case CYLINDER -> R.string.volume_formula_cylinder;
            case SPHERE -> R.string.volume_formula_sphere;
            case CONE -> R.string.volume_formula_cone;
        });
        out.chart = chart(metres, imperial);
        return out;
    }

    private String area(BigDecimal squareMetres, boolean imperial) {
        if (!imperial) return format(squareMetres, 2) + " m²";
        BigDecimal foot = ExactMath.metres("ft");
        return format(squareMetres.divide(foot.multiply(foot), ExactMath.MC), 2) + " ft²";
    }

    /** Volume against the first dimension, from a fifth of the entered value up to twice it. */
    private ValueChartData chart(BigDecimal[] metres, boolean imperial) {
        List<ValueChartData.Point> points = new ArrayList<>();
        String unit = imperial ? " ft³" : " m³";
        BigDecimal[] dimensions = metres.clone();
        String start = "";
        String end = "";
        String top = "";
        for (int step = 1; step <= CHART_STEPS; step++) {
            dimensions[0] = metres[0].multiply(BigDecimal.valueOf(step))
                    .divide(BigDecimal.valueOf(CHART_STEPS / 2), ExactMath.MC);
            BigDecimal volume = VolumeMath.volume(shape(), dimensions);
            if (imperial) volume = VolumeMath.cubicFeet(volume);
            end = format(ExactMath.convert(dimensions[0], "m", unit(0)), 3) + " " + unit(0);
            if (step == 1) start = end;
            top = format(volume, 4) + unit;
            points.add(new ValueChartData.Point(volume, end + " → " + top));
        }
        return new ValueChartData(ValueChartData.Kind.LINE,
                List.of(new ValueChartData.Series(getString(R.string.volume_caption), points)),
                start, end, top, "0");
    }
}
