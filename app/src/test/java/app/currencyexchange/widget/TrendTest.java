package app.currencyexchange.widget;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.time.LocalDate;
import java.util.TreeMap;

/** The month behind a currency (3.7): which days it takes, what it says of the change, and round values for its axis. */
public class TrendTest {
    @org.junit.Before
    public void english() { java.util.Locale.setDefault(java.util.Locale.US); }

    private static final LocalDate TODAY = LocalDate.of(2026, 12, 26);

    private static Trend.Month month(double live, Object... daysAgoAndRate) {
        TreeMap<LocalDate, Double> days = new TreeMap<>();
        for (int i = 0; i < daysAgoAndRate.length; i += 2)
            days.put(TODAY.minusDays((Integer) daysAgoAndRate[i]), (Double) daysAgoAndRate[i + 1]);
        return Trend.month(days, live, TODAY);
    }

    @Test
    public void endsWithTheLiveRateAndLeavesOutOlderDays() {
        Trend.Month m = month(4410, 40, 9000d, 30, 4468d, 12, 4490d, 1, 4405d);
        assertEquals(4, m.rates.length);
        assertEquals(30, m.span());
        assertEquals(4410, m.last(), 0);
        assertEquals(4405, m.low, 0);
        assertEquals(4490, m.high, 0);
        assertEquals("1.3% lower than 30 days ago", m.words());
        assertEquals("\u22121.3%", m.signed());
    }

    @Test
    public void saysTheChangePlainly() {
        assertEquals("2% higher than 5 days ago", month(102, 5, 100d).words());
        assertEquals("+2%", month(102, 5, 100d).signed());
        assertEquals("The same as yesterday", month(100.01, 1, 100d).words());
        assertEquals("0%", month(99.99, 1, 100d).signed());
    }

    @Test
    public void needsTwoPoints() {
        assertNull(month(4410));
        assertNull(month(Double.NaN, 3, 4400d));
        assertEquals(4402, month(Double.NaN, 3, 4400d, 2, 4402d).last(), 0);
    }

    @Test
    public void ratesKeepTheDecimalsTheyMoveIn() {
        assertEquals("4,410", Util.fmtRate(4410.2));
        assertEquals("25.43", Util.fmtRate(25.431));
        assertEquals("1.1785", Util.fmtRate(1.17849));
        assertEquals("0.0002267", Util.fmtRate(0.00022671));
        assertEquals("--", Util.fmtRate(Double.NaN));
    }

    @Test
    public void axisHoldsTheRatesInAFewRoundSteps() {
        assertArrayEquals(new double[]{4400, 50, 4500}, Trend.axis(4405, 4490), 1e-9);
        double[][] ranges = {{4405, 4490}, {25.1, 25.9}, {0.000224, 0.000231}, {1, 1}, {99.9, 100.1}, {0.92, 1.31}, {1e6, 3e6}};
        for (double[] r : ranges) {
            double[] a = Trend.axis(r[0], r[1]);
            long steps = Math.round((a[2] - a[0]) / a[1]);
            assertTrue(r[0] + " to " + r[1] + ": " + steps, steps >= 1 && steps <= 4);
            assertTrue(a[0] <= r[0] * (1 + 1e-5) && a[2] >= r[1] * (1 - 1e-5));
        }
        assertEquals(0, Trend.decimals(50));
        assertEquals(1, Trend.decimals(0.5));
        assertEquals(6, Trend.decimals(0.000005));
    }

    /** Reading a day of the month: the one nearest the finger, said beside today's. */
    @Test
    public void readsADay() {
        Trend.Month m = month(4410, 30, 4468d, 12, 4490d, 1, 4410d);
        assertEquals("1.3% higher than today", m.beside(0));
        assertEquals("1.8% higher than today", m.beside(1));
        assertEquals("The same as today", m.beside(2));
        assertEquals("1.3% lower", m.brief());
        float[] xs = {10, 20, 40};
        assertEquals(0, RateChart.nearest(xs, -5));
        assertEquals(1, RateChart.nearest(xs, 29));
        assertEquals(2, RateChart.nearest(xs, 31));
        assertEquals(2, RateChart.nearest(xs, 900));
    }
}
