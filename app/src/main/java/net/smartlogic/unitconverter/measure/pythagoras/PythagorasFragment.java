package net.smartlogic.unitconverter.measure.pythagoras;

import androidx.annotation.NonNull;

import net.smartlogic.unitconverter.R;
import net.smartlogic.unitconverter.measure.common.ShapeDiagramView;
import net.smartlogic.unitconverter.measure.common.SoftwareMeasureFragment;
import net.smartlogic.unitconverter.model.CalculatorCatalog;

import java.math.BigDecimal;

public final class PythagorasFragment extends SoftwareMeasureFragment {
    @NonNull @Override public String toolId() { return CalculatorCatalog.ID_PYTHAGORAS; }
    @Override public int helpRes() { return R.string.pythagoras_help; }

    private PythagorasMath.Find find() {
        return PythagorasMath.Find.values()[primary()];
    }

    @Override protected String[] primaryOptions() {
        return new String[]{getString(R.string.pythagoras_find_c), getString(R.string.pythagoras_find_a),
                getString(R.string.pythagoras_find_b)};
    }

    @Override protected Field[] fields() {
        Field a = new Field(R.string.pythagoras_side_a, Input.LENGTH);
        Field b = new Field(R.string.pythagoras_side_b, Input.LENGTH);
        Field c = new Field(R.string.pythagoras_side_c, Input.LENGTH);
        return switch (find()) {
            case C -> new Field[]{a, b};
            case A -> new Field[]{b, c};
            case B -> new Field[]{a, c};
        };
    }

    @Override protected ShapeDiagramView.Kind diagram() {
        return ShapeDiagramView.Kind.TRIANGLE;
    }

    @Override protected String[] diagramLabels() {
        return new String[]{find() == PythagorasMath.Find.A ? "a ?" : "a",
                find() == PythagorasMath.Find.B ? "b ?" : "b",
                find() == PythagorasMath.Find.C ? "c ?" : "c"};
    }

    @Override protected Output calculate() {
        Output out = new Output();
        PythagorasMath.Find find = find();
        out.caption = getString(switch (find) {
            case C -> R.string.pythagoras_side_c;
            case A -> R.string.pythagoras_side_a;
            case B -> R.string.pythagoras_side_b;
        });
        String unit = unit(0);
        BigDecimal first = length(0, unit);
        BigDecimal second = length(1, unit);
        if (first == null || second == null) return out;
        PythagorasMath.Triangle t;
        try {
            t = PythagorasMath.solve(find, first, second);
        } catch (PythagorasMath.HypotenuseException tooShort) {
            out.message = getString(R.string.pythagoras_longest);
            return out;
        }
        BigDecimal solved = find == PythagorasMath.Find.C ? t.c()
                : find == PythagorasMath.Find.A ? t.a() : t.b();
        out.value = format(solved, 4) + " " + unit;
        out.detail(getString(R.string.pythagoras_area), format(t.area(), 4) + " " + unit + "²");
        out.detail(getString(R.string.pythagoras_perimeter), format(t.perimeter(), 4) + " " + unit);
        out.detail(getString(R.string.pythagoras_angles),
                getString(R.string.pythagoras_angles_value, format(t.alpha(), 2), format(t.beta(), 2)));
        out.formula = getString(switch (find) {
            case C -> R.string.pythagoras_formula_c;
            case A -> R.string.pythagoras_formula_a;
            case B -> R.string.pythagoras_formula_b;
        });
        return out;
    }
}
