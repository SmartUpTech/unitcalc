package net.smartlogic.unitconverter.measure.fraction;

import androidx.annotation.NonNull;

import net.smartlogic.unitconverter.R;
import net.smartlogic.unitconverter.measure.common.ExactMath;
import net.smartlogic.unitconverter.measure.common.SoftwareMeasureFragment;
import net.smartlogic.unitconverter.model.CalculatorCatalog;

import java.math.BigDecimal;

public final class FractionFragment extends SoftwareMeasureFragment {
    private static final int[] PRECISIONS = {2, 4, 8, 16, 32, 64};
    private static final BigDecimal MM_PER_INCH = new BigDecimal("25.4");

    @NonNull @Override public String toolId() { return CalculatorCatalog.ID_FRACTIONS; }
    @Override public int helpRes() { return R.string.fraction_help; }
    @Override protected boolean hasUnits() { return false; }
    @Override protected String fixedUnit() { return getString(R.string.fraction_in); }
    @Override protected int defaultPrimary() { return 3; }

    @Override protected String[] primaryOptions() {
        String[] options = new String[PRECISIONS.length];
        for (int i = 0; i < options.length; i++) options[i] = "1/" + PRECISIONS[i];
        return options;
    }

    @Override protected Field[] fields() {
        return new Field[]{new Field(R.string.fraction_decimal, Input.DECIMAL),
                new Field(R.string.fraction_fraction, Input.FRACTION)};
    }

    @Override protected Output calculate() {
        Output out = new Output();
        boolean fromFraction = source() == 1;
        out.mirrorField = fromFraction ? 0 : 1;
        BigDecimal inches;
        if (fromFraction) {
            if (text(1).isEmpty()) return out;
            try {
                inches = FractionMath.parse(text(1)).toDecimal();
            } catch (ArithmeticException zero) {
                out.message = getString(R.string.fraction_zero);
                return out;
            } catch (IllegalArgumentException partial) {
                out.message = getString(R.string.fraction_invalid);
                return out;
            }
            out.mirrorText = inches.signum() == 0 ? "0" : ExactMath.round(inches, 6).toPlainString();
        } else {
            inches = number(0);
            if (inches == null) return out;
            FractionMath.Rational rounded = FractionMath.round(inches, PRECISIONS[primary()]);
            out.mirrorText = rounded.toString();
            BigDecimal error = FractionMath.error(rounded, inches);
            out.message = error.signum() == 0 ? getString(R.string.fraction_exact)
                    : getString(R.string.fraction_error,
                    (error.signum() > 0 ? "+" : "") + error.stripTrailingZeros().toPlainString());
        }
        // The two fields are the result; the card shows the metric equivalents.
        out.value = "";
        BigDecimal millimetres = inches.multiply(MM_PER_INCH);
        out.detail(getString(R.string.fraction_mm),
                getString(R.string.fraction_mm_value, format(millimetres, 5)));
        out.detail(getString(R.string.fraction_cm),
                getString(R.string.fraction_cm_value, format(millimetres.movePointLeft(1), 6)));
        out.formula = getString(R.string.fraction_formula);
        return out;
    }
}
