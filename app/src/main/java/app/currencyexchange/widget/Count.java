package app.currencyexchange.widget;

import android.animation.ValueAnimator;
import android.os.SystemClock;
import android.view.animation.PathInterpolator;
import android.widget.TextView;

import java.text.NumberFormat;

/** A figure that counts up beside its chart as it comes in (3.7), landing just before the chart does, as Nova's. */
final class Count {
    private Count() {}

    /** Things that arrive together: a quadratic ease-out whose end isn't drawn out (cubic-bezier(0.5, 1, 0.89, 1)). */
    static final PathInterpolator LAND = new PathInterpolator(0.5f, 1f, 0.89f, 1f);
    /** Figures land this much before the chart beside them (ms). */
    private static final long EARLY = 40;

    /** Shows {@code v} in {@code t} at once, stopping any count. */
    static void set(TextView t, double v) {
        if (t.getTag() instanceof ValueAnimator) ((ValueAnimator) t.getTag()).cancel();
        t.setTag(null);
        t.setText(Util.fmtRate(v));
    }

    /** Counts {@code t} up to {@code v}, from {@code start} to {@code end} ms after the touch that brought it in. */
    static void up(TextView t, double v, long start, long end) {
        set(t, v);
        if (!(v > 0) || Double.isInfinite(v) || !ValueAnimator.areAnimatorsEnabled()) return;
        final NumberFormat f = Util.rateFormat(v); // the decimals it lands with, all the way
        long touch = RateChart.touched(), gone = touch == 0 ? 0 : SystemClock.uptimeMillis() - touch;
        long wait = Math.max(0, start - gone), left = Math.max(1, end - EARLY - gone - wait);
        ValueAnimator a = ValueAnimator.ofFloat(0f, 1f);
        a.setStartDelay(wait);
        a.setDuration(left);
        a.setInterpolator(LAND);
        a.addUpdateListener(x -> {
            float k = x.getAnimatedFraction();
            t.setText(k >= 1 ? Util.fmtRate(v) : f.format(v * k));
        });
        t.setTag(a);
        t.setText(f.format(0));
        a.start();
    }
}
