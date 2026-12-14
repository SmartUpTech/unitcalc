package net.smartlogic.unitconverter.calculator.finance.common;

import android.content.Context;

import net.smartlogic.unitconverter.R;
import net.smartlogic.unitconverter.calculator.finance.emi.EmiFormatter;
import net.smartlogic.unitconverter.widget.SliderScale;

import java.math.BigDecimal;

/** Amount, rate and tenure presentations; ranges and quick picks come from resources. */
public final class FinanceFields {
    private FinanceFields() { }

    public static FinanceForm.Field amount(Context c, int label, int scale, int chips, String currency) {
        EmiFormatter money = new EmiFormatter(c);
        String symbol = money.symbol(currency);
        return new FinanceForm.Field(c.getString(label), symbol, "", slider(c, scale),
                FinanceForm.decimals(c.getResources().getStringArray(chips), BigDecimal.ONE),
                value -> FinanceAmounts.compact(c, value, symbol),
                value -> money.money(value, currency));
    }

    public static FinanceForm.Field rate(Context c, int label, int scale) {
        java.util.function.Function<BigDecimal, String> percent =
                value -> c.getString(R.string.emi_rate_value, FinanceAmounts.number(c, value));
        return new FinanceForm.Field(c.getString(label), "", c.getString(R.string.finance_suffix_rate), slider(c, scale),
                FinanceForm.decimals(c.getResources().getStringArray(R.array.finance_chips_rate), BigDecimal.ONE),
                percent, percent);
    }

    /** Scales and quick picks are declared in years and shown in months when that unit is chosen. */
    public static FinanceForm.Field tenure(Context c, int label, int scale, boolean years) {
        BigDecimal factor = years ? BigDecimal.ONE : new BigDecimal("12");
        String suffix = c.getString(years ? R.string.finance_suffix_years : R.string.finance_suffix_months);
        java.util.function.Function<BigDecimal, String> term =
                value -> c.getString(R.string.emi_term_value, FinanceAmounts.number(c, value), suffix);
        return new FinanceForm.Field(c.getString(label), "", suffix, slider(c, scale).times(factor),
                FinanceForm.decimals(c.getResources().getStringArray(R.array.finance_chips_years), factor),
                term, term);
    }

    private static SliderScale slider(Context c, int array) {
        return SliderScale.parse(c.getResources().getStringArray(array));
    }
}
