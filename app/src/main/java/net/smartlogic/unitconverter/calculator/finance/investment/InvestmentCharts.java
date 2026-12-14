package net.smartlogic.unitconverter.calculator.finance.investment;

import android.content.Context;

import net.smartlogic.unitconverter.R;
import net.smartlogic.unitconverter.calculator.finance.common.FinanceAmounts;
import net.smartlogic.unitconverter.calculator.finance.emi.EmiFormatter;
import net.smartlogic.unitconverter.graphy.chart.ValueChartData;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/** Chart content for FD, RD and SIP from the authoritative schedule; styling belongs to the renderer. */
public final class InvestmentCharts {
    private InvestmentCharts() { }

    private static int deposits(InvestmentResult r) {
        return r.inputs().kind() == InvestmentInputs.Kind.SIP ? R.string.finance_invested
                : r.inputs().kind() == InvestmentInputs.Kind.RD ? R.string.finance_deposits : R.string.finance_deposit;
    }

    private static int earnings(InvestmentResult r) {
        return r.inputs().kind() == InvestmentInputs.Kind.SIP ? R.string.finance_gains : R.string.emi_interest_paid;
    }

    /** Money put in against interest or gains. A loss is shown as zero with its true value labelled. */
    public static ValueChartData donut(Context c, InvestmentResult r) {
        EmiFormatter f = new EmiFormatter(c);
        String code = r.inputs().currency();
        BigDecimal gain = r.interest().max(BigDecimal.ZERO), total = r.invested().add(r.interest());
        BigDecimal whole = r.invested().add(gain);
        return new ValueChartData(ValueChartData.Kind.DONUT, java.util.Arrays.asList(
                new ValueChartData.Series(c.getString(deposits(r)), java.util.Collections.singletonList(new ValueChartData.Point(
                        r.invested(), c.getString(R.string.emi_chart_point, f.money(r.invested(), code),
                        FinanceAmounts.percent(c, r.invested(), whole))))),
                new ValueChartData.Series(c.getString(earnings(r)), java.util.Collections.singletonList(new ValueChartData.Point(
                        gain, c.getString(R.string.emi_chart_point, f.money(r.interest(), code),
                        FinanceAmounts.percent(c, gain, whole)))))),
                "", "", "", "", c.getString(r.inputs().kind() == InvestmentInputs.Kind.SIP ? R.string.investment_future
                        : r.inputs().periodic() ? R.string.investment_receipts : R.string.investment_maturity)
                        + "\n" + f.money(total, code), "", -1);
    }

    /** Running position at each year end (FD yearly growth, SIP growth). */
    public static ValueChartData growth(Context c, InvestmentResult r) {
        List<BigDecimal> first = new ArrayList<>(), second = new ArrayList<>();
        BigDecimal interest = BigDecimal.ZERO;
        for (InvestmentPeriod p : InvestmentCalculatorFragment.periods(r, true)) {
            interest = interest.add(p.interest());
            // A loss shrinks the invested part so the bar height stays the actual value.
            first.add(p.invested().add(interest.min(BigDecimal.ZERO)).max(BigDecimal.ZERO));
            second.add(interest.max(BigDecimal.ZERO));
        }
        return bars(c, r, first, second);
    }

    /** What was added and earned within each year (RD yearly, SIP yearly). */
    public static ValueChartData yearly(Context c, InvestmentResult r) {
        List<BigDecimal> first = new ArrayList<>(), second = new ArrayList<>();
        for (InvestmentPeriod p : InvestmentCalculatorFragment.periods(r, true)) {
            first.add(p.contribution());
            second.add(p.interest());
        }
        return bars(c, r, first, second);
    }

    private static ValueChartData bars(Context c, InvestmentResult r, List<BigDecimal> first, List<BigDecimal> second) {
        EmiFormatter f = new EmiFormatter(c);
        String code = r.inputs().currency(), symbol = f.symbol(code);
        List<ValueChartData.Point> lower = new ArrayList<>(), upper = new ArrayList<>();
        BigDecimal max = BigDecimal.ZERO;
        for (int i = 0; i < first.size(); i++) {
            String year = c.getString(R.string.investment_year, i + 1);
            lower.add(new ValueChartData.Point(first.get(i), c.getString(R.string.emi_chart_point, year, f.money(first.get(i), code))));
            upper.add(new ValueChartData.Point(second.get(i), c.getString(R.string.emi_chart_point, year, f.money(second.get(i), code))));
            max = max.max(first.get(i).add(second.get(i).max(BigDecimal.ZERO)));
        }
        return new ValueChartData(ValueChartData.Kind.STACKED_BARS, java.util.Arrays.asList(
                new ValueChartData.Series(c.getString(deposits(r)), lower),
                new ValueChartData.Series(c.getString(earnings(r)), upper)),
                c.getString(R.string.investment_year, 1), c.getString(R.string.investment_year, first.size()),
                FinanceAmounts.compact(c, max, symbol), FinanceAmounts.compact(c, BigDecimal.ZERO, symbol));
    }

    /** Accumulated value month by month (FD timeline, RD growth), ending at the last scheduled date. */
    public static ValueChartData timeline(Context c, InvestmentResult r) {
        EmiFormatter f = new EmiFormatter(c);
        String code = r.inputs().currency(), symbol = f.symbol(code);
        List<ValueChartData.Point> points = new ArrayList<>();
        BigDecimal interest = BigDecimal.ZERO, max = BigDecimal.ZERO;
        for (InvestmentPeriod p : r.periods()) {
            interest = interest.add(p.interest());
            BigDecimal value = p.invested().add(interest);
            max = max.max(value);
            points.add(new ValueChartData.Point(value, c.getString(R.string.emi_chart_point, f.date(p.date()), f.money(value, code))));
        }
        InvestmentPeriod end = r.periods().get(r.periods().size() - 1);
        // RD rows are dated at the contribution; maturity follows the last month.
        java.time.LocalDate maturity = r.inputs().start().plusMonths(r.inputs().months());
        return new ValueChartData(ValueChartData.Kind.AREA, java.util.Collections.singletonList(
                new ValueChartData.Series(c.getString(R.string.investment_balance), points)),
                f.period(r.inputs().start()), f.period(maturity),
                FinanceAmounts.compact(c, max, symbol), FinanceAmounts.compact(c, BigDecimal.ZERO, symbol),
                "", c.getString(R.string.finance_matures, f.date(maturity), f.money(r.maturity(), code)),
                points.size() - 1);
    }
}
