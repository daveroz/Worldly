package app.currencyexchange.widget;

import org.json.JSONObject;

import java.time.LocalDate;
import java.util.Iterator;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;

/**
 * The last month of market rates behind each currency, as {@link Fetcher} keeps it (one point a day). Drawn as a thread of
 * light across each of the widget's rows until 2.01; since 3.7 the Rates page and the converter show it ({@link RateChart}).
 */
final class Trend {
    private Trend() {}

    /** Days of history behind each currency (plus today's live rate as the last point). */
    static final int DAYS = 30;
    /** One sample every STEP days (1 = daily). For a longer DAYS, a bigger step keeps the requests calm. */
    static final int STEP = 1;

    /** The fixed days the history is sampled on, so samples already fetched stay valid as time moves on. */
    static boolean sampleDay(LocalDate d) { return Math.floorMod(d.toEpochDay(), STEP) == 0; }

    /** The month of {@code from}, its days in {@code hist} and the {@code live} rate as {@code today}'s; null with fewer than two points. */
    static Month month(JSONObject hist, String from, double live, LocalDate today) {
        String f = from.trim().toLowerCase(Locale.ROOT);
        TreeMap<LocalDate, Double> days = new TreeMap<>();
        for (Iterator<String> it = hist.keys(); it.hasNext(); ) {
            String day = it.next();
            JSONObject o = hist.optJSONObject(day);
            double v = o == null ? 0 : o.optDouble(f, 0);
            try {
                if (v > 0) days.put(LocalDate.parse(day), v); // 0: the source had no rate that day
            } catch (Exception ignored) { }
        }
        return month(days, live, today);
    }

    static Month month(TreeMap<LocalDate, Double> days, double live, LocalDate today) {
        TreeMap<LocalDate, Double> in = new TreeMap<>(days.subMap(today.minusDays(DAYS), true, today, true));
        if (live > 0 && !Double.isInfinite(live)) in.put(today, live);
        return in.size() < 2 ? null : new Month(in);
    }

    /** A currency's rates over the month, oldest first. */
    static final class Month {
        final LocalDate[] days;
        final double[] rates;
        final double low, high;

        private Month(TreeMap<LocalDate, Double> in) {
            days = new LocalDate[in.size()];
            rates = new double[in.size()];
            double lo = Double.MAX_VALUE, hi = 0;
            int i = 0;
            for (Map.Entry<LocalDate, Double> e : in.entrySet()) {
                days[i] = e.getKey();
                rates[i] = e.getValue();
                lo = Math.min(lo, rates[i]);
                hi = Math.max(hi, rates[i++]);
            }
            low = lo;
            high = hi;
        }

        double last() { return rates[rates.length - 1]; }

        /** How many days it covers. */
        int span() { return (int) (days[days.length - 1].toEpochDay() - days[0].toEpochDay()); }

        /** How much the rate changed over it, in tenths of a percent (-13: 1.3% lower). */
        int tenths() { return (int) Math.round((last() / rates[0] - 1) * 1000); }

        /** "1.3% lower than 30 days ago". */
        String words() {
            int t = tenths();
            String ago = span() == 1 ? Say.s("yesterday") : Say.s("%d days ago", span());
            return t == 0 ? Say.s("The same as %s", ago) : Say.s(t < 0 ? "%s lower than %s" : "%s higher than %s", percent(t), ago);
        }

        /** As {@link #words}, short enough to stand beside a long figure: "1.3% lower". */
        String brief() {
            int t = tenths();
            return t == 0 ? Say.s("The same") : Say.s(t < 0 ? "%s lower" : "%s higher", percent(t));
        }

        /** The rate of day {@code i} beside today's: "0.7% higher than today". */
        String beside(int i) {
            int t = (int) Math.round((rates[i] / last() - 1) * 1000);
            return t == 0 ? Say.s("The same as %s", Say.s("today"))
                    : Say.s(t < 0 ? "%s lower than %s" : "%s higher than %s", percent(t), Say.s("today"));
        }

        /** "\u22121.3%", "+0.6%", "0%". */
        String signed() {
            int t = tenths();
            return t == 0 ? "0%" : (t < 0 ? "\u2212" : "+") + percent(t);
        }

        private static String percent(int tenths) {
            int a = Math.abs(tenths);
            return a % 10 == 0 ? a / 10 + "%" : a / 10 + "." + a % 10 + "%";
        }
    }

    /** Round values for an axis from under {@code low} to over {@code high}: {first, step, last}, two to four lines. */
    static double[] axis(double low, double high) {
        double range = high - low;
        if (!(range > Math.abs(high) * 1e-6)) { // a rate that held: a line across the middle
            range = Math.abs(high) * 0.02;
            low = high - range / 2;
            high += range / 2;
        }
        double raw = range / 2, size = Math.pow(10, Math.floor(Math.log10(raw))), step = size * 10;
        for (int k : new int[]{1, 2, 5}) if (size * k >= raw * 0.9999) { step = size * k; break; }
        double first = Math.floor(low / step + 1e-6) * step, last = Math.ceil(high / step - 1e-6) * step;
        return new double[]{first, step, last};
    }

    /** How many decimals an axis in steps of {@code step} needs. */
    static int decimals(double step) { return Math.max(0, (int) -Math.floor(Math.log10(step) + 1e-9)); }
}
