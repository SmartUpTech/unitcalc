package net.smartlogic.unitconverter.widget;

import org.junit.Test;
import java.math.BigDecimal;
import static org.junit.Assert.*;

public class SliderScaleTest {
    private static final SliderScale AMOUNT = SliderScale.parse(new String[]{"10000", "10000:1000000", "100000:10000000"});

    private static BigDecimal of(String value) { return new BigDecimal(value); }

    @Test public void amountStepsAreRoundAndGrowAfterTenLakh() {
        assertEquals(190, AMOUNT.size());
        assertEquals(of("20000"), AMOUNT.value(1));
        assertEquals(of("1100000"), AMOUNT.step(of("1000000"), 1));
        assertEquals(of("990000"), AMOUNT.step(of("1000000"), -1));
    }

    @Test public void thumbSnapsToTheNearestStopAndPinsOutOfRange() {
        assertEquals(of("20000"), AMOUNT.value(AMOUNT.indexOf(of("24999"))));
        assertEquals(of("30000"), AMOUNT.value(AMOUNT.indexOf(of("25001"))));
        assertEquals(0, AMOUNT.indexOf(of("1")));
        assertEquals(AMOUNT.size() - 1, AMOUNT.indexOf(of("999999999999")));
        assertEquals(0, AMOUNT.indexOf(null));
    }

    @Test public void steppingNeverPullsATypedValueBackIntoRange() {
        assertEquals(of("20000000"), AMOUNT.step(of("20000000"), 1));
        assertEquals(of("5"), AMOUNT.step(of("5"), -1));
        assertEquals(of("10000000"), AMOUNT.step(of("20000000"), -1));
        assertEquals(of("10000"), AMOUNT.step(of("5"), 1));
    }

    @Test public void monthViewOfAHalfYearScaleStepsBySixMonths() {
        SliderScale months = SliderScale.parse(new String[]{"0.5", "0.5:10"}).times(of("12"));
        assertEquals(20, months.size());
        assertEquals(0, months.min().compareTo(of("6")));
        assertEquals(0, months.max().compareTo(of("120")));
        assertEquals(0, months.step(of("60"), 1).compareTo(of("66")));
    }
}
