package net.smartlogic.unitconverter.calculator.finance.emi;

import android.content.Context;
import java.util.ArrayList;
import java.util.List;
import net.smartlogic.unitconverter.R;
import net.smartlogic.unitconverter.calculator.finance.common.FinanceAmounts;
import net.smartlogic.unitconverter.graphy.chart.ValueChartData;

/** Supplies authoritative values and accessible labels, never styling. */
public final class EmiCharts {
    private EmiCharts() { }
    public static ValueChartData breakdown(Context c, EmiResult r) {
        EmiFormatter f = new EmiFormatter(c);
        return new ValueChartData(ValueChartData.Kind.PROPORTIONS, java.util.Arrays.asList(
                new ValueChartData.Series(c.getString(R.string.emi_principal), java.util.Arrays.asList(new ValueChartData.Point(r.inputs().principal(), f.money(r.inputs().principal(), r)))),
                new ValueChartData.Series(c.getString(R.string.emi_interest), java.util.Arrays.asList(new ValueChartData.Point(r.totalInterest(), f.money(r.totalInterest(), r))))));
    }
    public static ValueChartData balance(Context c, EmiResult a, EmiResult b) {
        List<ValueChartData.Series> series = new ArrayList<>();
        series.add(series(c, a, c.getString(b == null ? R.string.emi_balance : R.string.emi_loan_a)));
        if (b != null) series.add(series(c, b, c.getString(R.string.emi_loan_b)));
        EmiFormatter f = new EmiFormatter(c);
        java.math.BigDecimal max = b == null ? a.inputs().principal() : a.inputs().principal().max(b.inputs().principal());
        int months = b == null ? a.installments().size() : Math.max(a.installments().size(), b.installments().size());
        return new ValueChartData(ValueChartData.Kind.LINE, series, "0", c.getString(R.string.emi_term_value, Integer.toString(months), c.getString(R.string.emi_months)),
                f.money(max, a), f.money(java.math.BigDecimal.ZERO, a));
    }
    private static ValueChartData.Series series(Context c, EmiResult r, String label) {
        EmiFormatter f = new EmiFormatter(c);
        List<ValueChartData.Point> points = new ArrayList<>();
        points.add(new ValueChartData.Point(r.inputs().principal(), c.getString(R.string.emi_chart_point, c.getString(R.string.emi_balance_start), f.money(r.inputs().principal(), r))));
        for (EmiInstallment row : r.installments()) points.add(new ValueChartData.Point(row.closing(), c.getString(R.string.emi_chart_point, f.date(row.date()), f.money(row.closing(), r))));
        return new ValueChartData.Series(label, points);
    }

    /** Principal against interest, with the cost of borrowing one currency unit. */
    public static ValueChartData donut(Context c, EmiResult r) {
        EmiFormatter f = new EmiFormatter(c);
        java.math.BigDecimal principal = r.inputs().principal(), interest = r.totalInterest(), total = r.totalPayment();
        java.math.BigDecimal perUnit = total.divide(principal, 2, java.math.RoundingMode.HALF_EVEN);
        String code = r.inputs().currencyCode();
        return new ValueChartData(ValueChartData.Kind.DONUT, java.util.Arrays.asList(
                part(c, R.string.emi_principal, principal, total, f.money(principal, r)),
                part(c, R.string.emi_interest_paid, interest, total, f.money(interest, r))),
                "", "", "", "", c.getString(R.string.emi_total) + "\n" + f.money(total, r),
                c.getString(R.string.finance_repay_insight,
                        f.money(perUnit, code), f.money(java.math.BigDecimal.ONE, code)), -1);
    }

    /** Principal (including prepayments) and interest paid in each calendar year. */
    public static ValueChartData yearly(Context c, EmiResult r) {
        EmiFormatter f = new EmiFormatter(c);
        List<ValueChartData.Point> principal = new ArrayList<>(), interest = new ArrayList<>();
        java.math.BigDecimal max = java.math.BigDecimal.ZERO;
        List<EmiTableRows.Row> rows = EmiTableRows.build(r, true);
        for (EmiTableRows.Row row : rows) {
            java.math.BigDecimal repaid = row.principal().add(row.extra());
            String year = Integer.toString(row.first().getYear());
            principal.add(new ValueChartData.Point(repaid, c.getString(R.string.emi_chart_point, year, f.money(repaid, r))));
            interest.add(new ValueChartData.Point(row.interest(), c.getString(R.string.emi_chart_point, year, f.money(row.interest(), r))));
            max = max.max(repaid.add(row.interest()));
        }
        String code = r.inputs().currencyCode(), symbol = f.symbol(code);
        return new ValueChartData(ValueChartData.Kind.STACKED_BARS, java.util.Arrays.asList(
                new ValueChartData.Series(c.getString(R.string.emi_principal), principal),
                new ValueChartData.Series(c.getString(R.string.emi_interest_paid), interest)),
                Integer.toString(rows.get(0).first().getYear()), Integer.toString(rows.get(rows.size() - 1).first().getYear()),
                FinanceAmounts.compact(c, max, symbol), FinanceAmounts.compact(c, java.math.BigDecimal.ZERO, symbol));
    }

    /** Outstanding balance, marking the month by which half the principal is repaid. */
    public static ValueChartData outstanding(Context c, EmiResult r) {
        EmiFormatter f = new EmiFormatter(c);
        java.math.BigDecimal principal = r.inputs().principal(), half = principal.divide(new java.math.BigDecimal("2"));
        ValueChartData.Series balance = series(c, r, c.getString(R.string.emi_balance));
        int marker = -1;
        for (int i = 0; i < r.installments().size() && marker < 0; i++) {
            if (r.installments().get(i).closing().compareTo(half) <= 0) marker = i + 1;
        }
        String note = c.getString(R.string.finance_paid_off, f.date(r.payoffDate()));
        if (marker > 0) note = c.getString(R.string.finance_half_repaid, f.date(r.installments().get(marker - 1).date())) + "\n" + note;
        if (!r.inputs().prepayments().isEmpty()) note += "\n" + c.getString(R.string.emi_saved_interest) + ": "
                + f.money(r.interestSaved(), r) + " · " + c.getString(R.string.emi_saved_months) + ": " + r.monthsSaved();
        String code = r.inputs().currencyCode(), symbol = f.symbol(code);
        return new ValueChartData(ValueChartData.Kind.AREA, java.util.Collections.singletonList(balance),
                f.period(r.installments().get(0).date()), f.period(r.payoffDate()),
                FinanceAmounts.compact(c, principal, symbol), FinanceAmounts.compact(c, java.math.BigDecimal.ZERO, symbol),
                "", note, marker);
    }

    private static ValueChartData.Series part(Context c, int label, java.math.BigDecimal value,
            java.math.BigDecimal total, String formatted) {
        return new ValueChartData.Series(c.getString(label), java.util.Collections.singletonList(new ValueChartData.Point(value,
                c.getString(R.string.emi_chart_point, formatted, FinanceAmounts.percent(c, value, total)))));
    }
}
