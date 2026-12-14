package net.smartlogic.unitconverter.measure.shapes;

import androidx.annotation.NonNull;

import net.smartlogic.unitconverter.R;
import net.smartlogic.unitconverter.measure.common.ShapeDiagramView;
import net.smartlogic.unitconverter.measure.common.SoftwareMeasureFragment;
import net.smartlogic.unitconverter.model.CalculatorCatalog;

import java.math.BigDecimal;

public final class ShapesFragment extends SoftwareMeasureFragment {
    @NonNull @Override public String toolId() { return CalculatorCatalog.ID_SHAPES; }
    @Override public int helpRes() { return R.string.shapes_help; }

    private boolean circle() {
        return primary() == 0;
    }

    // One row covers both triangle methods, so three side fields still fit a short screen.
    @Override protected String[] primaryOptions() {
        return new String[]{getString(R.string.shapes_circle), getString(R.string.shapes_three_sides),
                getString(R.string.shapes_base_height)};
    }

    @Override protected String[] secondaryOptions() {
        return circle()
                ? new String[]{getString(R.string.shapes_radius), getString(R.string.shapes_diameter),
                        getString(R.string.shapes_circumference_short)}
                : new String[0];
    }

    @Override protected Field[] fields() {
        if (circle()) {
            int label = secondary() == 0 ? R.string.shapes_radius
                    : secondary() == 1 ? R.string.shapes_diameter : R.string.shapes_circumference;
            return new Field[]{new Field(label, Input.LENGTH)};
        }
        return primary() == 1
                ? new Field[]{new Field(R.string.shapes_side_a, Input.LENGTH),
                        new Field(R.string.shapes_side_b, Input.LENGTH),
                        new Field(R.string.shapes_side_c, Input.LENGTH)}
                : new Field[]{new Field(R.string.shapes_base, Input.LENGTH),
                        new Field(R.string.shapes_height, Input.LENGTH)};
    }

    @Override protected ShapeDiagramView.Kind diagram() {
        return circle() ? ShapeDiagramView.Kind.CIRCLE : null;
    }

    @Override protected String[] diagramLabels() {
        return new String[]{"r"};
    }

    @Override protected Output calculate() {
        Output out = new Output();
        out.caption = getString(R.string.shapes_area);
        String unit = unit(0);
        int count = fields().length;
        BigDecimal[] sides = new BigDecimal[count];
        for (int i = 0; i < count; i++) {
            sides[i] = length(i, unit);
            if (sides[i] == null) return out;
        }
        if (circle()) {
            ShapesMath.Circle result = ShapesMath.circle(ShapesMath.CircleInput.values()[secondary()], sides[0]);
            out.value = format(result.area(), 4) + " " + unit + "²";
            out.detail(getString(R.string.shapes_radius), format(result.radius(), 4) + " " + unit);
            out.detail(getString(R.string.shapes_diameter), format(result.diameter(), 4) + " " + unit);
            out.detail(getString(R.string.shapes_circumference),
                    format(result.circumference(), 4) + " " + unit);
            out.formula = getString(R.string.shapes_formula_circle);
        } else if (count == 2) {
            out.value = format(ShapesMath.baseHeightArea(sides[0], sides[1]), 4) + " " + unit + "²";
            out.formula = getString(R.string.shapes_formula_base);
        } else {
            ShapesMath.Triangle result;
            try {
                result = ShapesMath.triangle(sides[0], sides[1], sides[2]);
            } catch (ShapesMath.InequalityException impossible) {
                out.message = getString(R.string.shapes_inequality);
                return out;
            }
            out.value = format(result.area(), 4) + " " + unit + "²";
            out.detail(getString(R.string.shapes_perimeter), format(result.perimeter(), 4) + " " + unit);
            out.detail(getString(R.string.shapes_angles), getString(R.string.shapes_angles_value,
                    format(result.angleA(), 2), format(result.angleB(), 2), format(result.angleC(), 2)));
            out.formula = getString(R.string.shapes_formula_heron);
        }
        return out;
    }
}
