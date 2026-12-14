package net.smartlogic.unitconverter.calculator.finance.common;

import android.content.Context;

import net.smartlogic.unitconverter.R;
import net.smartlogic.unitconverter.helper.NumberFormatSettings;
import net.smartlogic.unitconverter.helper.Preferences;

import java.math.BigDecimal;
import java.math.RoundingMode;

/** Short currency labels for slider captions, quick picks and chart axes. Never used in results. */
public final class FinanceAmounts {
    private FinanceAmounts() { }

    public static String compact(Context context, BigDecimal value, String symbol) {
        BigDecimal magnitude = value.abs();
        // Lakh and crore follow the digit grouping of the user's region, never a currency code.
        boolean indian = NumberFormatSettings.INDIAN.equals(
                Preferences.getInstance(context).getRegionalProfile().numbers.groupingPattern);
        long[] limits = indian ? new long[]{10_000_000L, 100_000L, 1_000L}
                : new long[]{1_000_000_000L, 1_000_000L, 1_000L};
        int[] suffixes = indian
                ? new int[]{R.string.finance_abbrev_crore, R.string.finance_abbrev_lakh, R.string.finance_abbrev_thousand}
                : new int[]{R.string.finance_abbrev_billion, R.string.finance_abbrev_million, R.string.finance_abbrev_thousand};
        String suffix = "";
        for (int i = 0; i < limits.length; i++) {
            if (magnitude.compareTo(BigDecimal.valueOf(limits[i])) >= 0) {
                magnitude = magnitude.divide(BigDecimal.valueOf(limits[i]));
                suffix = context.getString(suffixes[i]);
                break;
            }
        }
        String number = number(context, magnitude.setScale(1, RoundingMode.HALF_UP));
        return context.getString(R.string.finance_compact_money,
                value.signum() < 0 ? "-" + symbol : symbol, number, suffix);
    }

    /** A typed amount carried to another currency keeps its number, rounded only to that currency's minor unit. */
    public static String fit(String raw, String currencyCode) {
        int digits = java.util.Currency.getInstance(currencyCode).getDefaultFractionDigits();
        if (raw == null || !raw.matches("[0-9]*\\.[0-9]+")) return raw;
        BigDecimal value = new BigDecimal(raw);
        return value.scale() <= digits ? raw : value.setScale(digits, RoundingMode.HALF_EVEN).toPlainString();
    }

    /** Trimmed number with the separators and digit grouping chosen in Settings. */
    public static String number(Context context, BigDecimal value) {
        String text = value.signum() == 0 ? "0" : value.stripTrailingZeros().toPlainString();
        return Preferences.getInstance(context).getRegionalProfile().numbers.displayCanonical(text);
    }

    /** Whole-number share of a total, for legend rows. */
    public static String percent(Context context, BigDecimal part, BigDecimal total) {
        BigDecimal share = total.signum() == 0 ? BigDecimal.ZERO
                : part.multiply(new BigDecimal("100")).divide(total, 0, RoundingMode.HALF_UP);
        return context.getString(R.string.emi_percent_value, number(context, share));
    }
}
