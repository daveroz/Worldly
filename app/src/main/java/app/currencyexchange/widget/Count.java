package app.currencyexchange.widget;

import android.os.SystemClock;
import android.view.animation.PathInterpolator;
import android.widget.TextView;

/** When a figure rolls ({@link Rolling}): in from nothing as its page comes in, and from what it showed when it changes. */
final class Count {
    private Count() {}

    /** Things that arrive together: a quadratic ease-out whose end isn't drawn out (cubic-bezier(0.5, 1, 0.89, 1)). */
    static final PathInterpolator LAND = new PathInterpolator(0.5f, 1f, 0.89f, 1f);
    /** Figures land this much before the chart beside them (ms). */
    private static final long EARLY = 40;

    /** Shows {@code to} at once, stopping any roll. */
    static void set(TextView t, String to) {
        ((Theme.Ruled) t).rolling().end();
        t.setText(to);
    }

    /** {@code to} where it stands: it rolls there from what it shows, if that's something else and it's in view. */
    static void to(TextView t, String to, boolean up) {
        String was = t.getText().toString();
        if (was.equals(to)) return; // and if it's rolling there, it goes on
        if (was.isEmpty() || !t.isShown()) {
            set(t, to);
            return;
        }
        Rolling r = ((Theme.Ruled) t).rolling();
        if (r.comingIn(to)) return;
        r.hold(was, to, up);
        r.start(0, Rolling.CHANGE);
    }

    /** Rolls {@code to} in from {@code was} (nothing: ""), from {@code start} to {@code end} ms after the touch that brought it. */
    static void in(TextView t, String was, String to, boolean up, long start, long end) {
        long touch = RateChart.touched(), gone = touch == 0 ? 0 : SystemClock.uptimeMillis() - touch;
        long wait = Math.max(0, start - gone);
        Rolling r = ((Theme.Ruled) t).rolling();
        r.hold(was, to, up);
        r.start(wait, Math.max(240, end - EARLY - gone - wait));
    }
}
