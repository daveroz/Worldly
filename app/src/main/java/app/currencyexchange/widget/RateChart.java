package app.currencyexchange.widget;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.ColorMatrix;
import android.graphics.ColorMatrixColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Shader;
import android.os.SystemClock;
import android.util.TypedValue;
import android.view.View;

import java.text.NumberFormat;
import java.util.Locale;

/**
 * A currency's last 30 days as a line (3.7), as Nova's charts: 2 dp, brighter toward today, a soft light of its own colour
 * under it, today a dot. With {@code axes}, two to four round values as hairlines and the days under it; without, the
 * line alone (the converter's head). It starts with Nova's flash, at Nova's speed ({@link #play}).
 */
final class RateChart extends View {
    /** Nova's times for a chart that comes in with its page, with a section just picked (from the touch, start and landing, ms) and scrolled to (from then). */
    static final long[] PAGE = {380, Theme.SETTLED}, SECTION = {160, 900}, SEEN = {0, 700};
    /** The flash: how bright the line comes in, how bright it is once whole ({@link #WHOLE} of the way), and then its own colours. */
    private static final float BRIGHT = 2.05f, STILL_BRIGHT = 1.75f, WHOLE = 0.75f;
    private static final int[] LINE = {0xFF625241, 0xFF7E6C54, 0xFFB5A18A};
    private static final int SOFT = 0x7E6C54, DOT = 0xFFC9B89F;

    private final boolean axes;
    private final float px;
    private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG), under = new Paint(Paint.ANTI_ALIAS_FLAG),
            hair = new Paint(), words = new Paint(Paint.ANTI_ALIAS_FLAG), dot = new Paint(Paint.ANTI_ALIAS_FLAG), lit = new Paint();
    private final Path run = new Path(), area = new Path();
    private Trend.Month month;
    private float x0, x1, top, foot, lastX, lastY;
    private double[] axis;
    private String[] values;
    private float[] valueY;
    /** When the start-up counts from ({@code uptimeMillis}), and its times; null when still. */
    private long from;
    private long[] when;
    /** The start-up to play once at least half of the chart is in sight ({@link #look}), and whether it had to wait for it. */
    private long[] next;
    private boolean waited;
    /** How much of the window's foot something covers (the tab bar), in pixels. */
    java.util.function.IntSupplier covered = () -> 0;
    private final android.view.ViewTreeObserver.OnPreDrawListener look = this::look;

    RateChart(Context c, boolean axes) {
        super(c);
        this.axes = axes;
        px = c.getResources().getDisplayMetrics().density;
        line.setStyle(Paint.Style.STROKE);
        line.setStrokeWidth(2 * px);
        line.setStrokeJoin(Paint.Join.ROUND);
        hair.setStrokeWidth(Math.max(1, Math.round(px)));
        words.setTypeface(Theme.uiBook(c));
        words.setTextSize(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, 10, c.getResources().getDisplayMetrics()));
        words.setFontFeatureSettings("tnum");
    }

    void show(Trend.Month m) {
        month = m;
        setVisibility(m == null ? GONE : VISIBLE);
        shape();
        invalidate();
    }

    /**
     * Draws the line in from the left, bright, then settling to its own colours, at {@code times} ({@link #PAGE} or
     * {@link #SECTION}) after the touch that brought it in; out of sight, it waits and starts when it is scrolled to
     * ({@link #SEEN}). With the phone's animations off it is simply there.
     */
    void play(long[] times) {
        when = next = null;
        if (month == null || !android.animation.ValueAnimator.areAnimatorsEnabled()) return;
        next = times;
        waited = false;
        invalidate();
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        getViewTreeObserver().addOnPreDrawListener(look);
    }

    @Override
    protected void onDetachedFromWindow() {
        getViewTreeObserver().removeOnPreDrawListener(look);
        super.onDetachedFromWindow();
    }

    /** Before each frame, laid out and scrolled: starts what waits once the chart is in sight. */
    private boolean look() {
        if (next == null || getHeight() == 0) return true;
        android.graphics.Rect r = new android.graphics.Rect();
        boolean seen = isShown() && getGlobalVisibleRect(r)
                && Math.min(r.bottom, getRootView().getHeight() - covered.getAsInt()) - r.top >= getHeight() / 2;
        if (seen) {
            when = waited ? SEEN : next;
            long touch = waited ? 0 : touched();
            from = touch == 0 ? SystemClock.uptimeMillis() : touch;
            next = null;
            invalidate();
        } else {
            waited = true;
        }
        return true;
    }

    /** When the touch that started what's happening now began, or 0 when it wasn't a touch in the app. */
    static long touched() {
        long since = SystemClock.uptimeMillis() - Theme.touchedAt;
        return Theme.touchedAt > 0 && since >= 0 && since < 600 ? Theme.touchedAt : 0;
    }

    @Override
    protected void onSizeChanged(int w, int h, int ow, int oh) {
        shape();
    }

    private void shape() {
        int w = getWidth(), h = getHeight();
        if (month == null || w <= 0 || h <= 0) return;
        float text = words.getTextSize();
        double lo = month.low, hi = month.high;
        top = 6 * px;
        foot = h;
        x0 = 0;
        x1 = w - 7 * px; // room for today's dot
        if (axes) {
            foot = h - text - 9 * px;
            axis = Trend.axis(lo, hi);
            lo = axis[0];
            hi = axis[2];
            int n = (int) Math.round((hi - lo) / axis[1]) + 1;
            NumberFormat f = NumberFormat.getNumberInstance(Locale.US);
            f.setMinimumFractionDigits(Trend.decimals(axis[1]));
            f.setMaximumFractionDigits(Trend.decimals(axis[1]));
            values = new String[n];
            valueY = new float[n];
            float wide = 0;
            for (int i = 0; i < n; i++) {
                values[i] = f.format(lo + i * axis[1]);
                valueY[i] = foot - (foot - top) * i / (n - 1);
                wide = Math.max(wide, words.measureText(values[i]));
            }
            x0 = wide + 8 * px;
        } else {
            foot = h - 9 * px; // the line ends above the head's foot; its light goes on down to it
            if (hi - lo < hi * 1e-6) { lo -= hi * 0.01; hi += hi * 0.01; }
        }
        int n = month.rates.length;
        float[] x = new float[n], y = new float[n], m = new float[n];
        long first = month.days[0].toEpochDay(), span = Math.max(1, month.span());
        for (int i = 0; i < n; i++) {
            x[i] = x0 + (x1 - x0) * (month.days[i].toEpochDay() - first) / span;
            y[i] = foot - (float) ((month.rates[i] - lo) / (hi - lo)) * (foot - top);
        }
        for (int i = 0; i < n; i++) {
            int a = Math.max(0, i - 1), b = Math.min(n - 1, i + 1);
            m[i] = (y[b] - y[a]) / (x[b] - x[a]);
        }
        run.rewind();
        run.moveTo(x[0], y[0]);
        for (int i = 1; i < n; i++) {
            float d = (x[i] - x[i - 1]) / 3;
            run.cubicTo(x[i - 1] + d, y[i - 1] + m[i - 1] * d, x[i] - d, y[i] - m[i] * d, x[i], y[i]);
        }
        area.set(run);
        float bottom = axes ? foot : h;
        area.lineTo(x[n - 1], bottom);
        area.lineTo(x[0], bottom);
        area.close();
        lastX = x[n - 1];
        lastY = y[n - 1];
        line.setShader(new LinearGradient(x0, 0, x1, 0, LINE, new float[]{0, 0.45f, 1}, Shader.TileMode.CLAMP));
        under.setShader(new LinearGradient(0, top, 0, bottom, 0x6B000000 | SOFT, SOFT, Shader.TileMode.CLAMP));
    }

    @Override
    protected void onDraw(Canvas c) {
        if (month == null || getWidth() <= 0) return;
        if (axes) scale(c);
        if (next != null) return; // its line comes in once it is in sight
        float k = 1; // how far along the start-up is, eased
        if (when != null) {
            long now = SystemClock.uptimeMillis();
            float t = (now - from - when[0]) / (float) (when[1] - when[0]);
            if (t >= 1) when = null;
            else {
                k = Count.LAND.getInterpolation(Math.max(0, t));
                postInvalidateOnAnimation();
                if (t <= 0) return;
            }
        }
        float drawn = Math.min(1, k / WHOLE);
        int layer = -1;
        if (k < 1) {
            c.save();
            c.clipRect(0, 0, x0 - 2 * px + (x1 - x0 + 4 * px) * drawn, getHeight());
            float bright = k < WHOLE ? BRIGHT + (STILL_BRIGHT - BRIGHT) * drawn : STILL_BRIGHT + (1 - STILL_BRIGHT) * (k - WHOLE) / (1 - WHOLE);
            ColorMatrix by = new ColorMatrix();
            by.setScale(bright, bright, bright, 1);
            lit.setColorFilter(new ColorMatrixColorFilter(by));
            layer = c.saveLayer(0, 0, getWidth(), getHeight(), lit);
        }
        c.drawPath(area, under);
        c.drawPath(run, line);
        if (layer >= 0) {
            c.restoreToCount(layer);
            c.restore();
        }
        float pop = k >= 1 ? 1 : Math.max(0, Math.min(1, (k - WHOLE) / 0.15f)); // today's dot, as the line reaches it
        if (pop > 0) {
            dot.setColor(Theme.CARD);
            c.drawCircle(lastX, lastY, 6.5f * px * pop, dot);
            dot.setColor(DOT);
            c.drawCircle(lastX, lastY, 4.5f * px * pop, dot);
        }
    }

    private static String day(java.time.LocalDate d) { return Say.date(d, "d MMM"); }

    /** The round values as hairlines, the axis, and the first day, the middle one and today under it. */
    private void scale(Canvas c) {
        float w = getWidth(), mid = (words.descent() + words.ascent()) / 2;
        words.setColor(Theme.MUTED);
        for (int i = 0; i < values.length; i++) {
            hair.setColor(i == 0 ? Theme.RING : Theme.DIV);
            float y = Math.round(valueY[i]) + 0.5f;
            c.drawLine(x0, y, w, y, hair);
            words.setTextAlign(Paint.Align.RIGHT);
            c.drawText(values[i], x0 - 8 * px, valueY[i] - mid, words);
        }
        float y = foot + 5 * px - words.ascent();
        words.setTextAlign(Paint.Align.LEFT);
        c.drawText(day(month.days[0]), x0, y, words);
        if (month.span() >= 10) {
            words.setTextAlign(Paint.Align.CENTER);
            int half = month.span() / 2;
            c.drawText(day(month.days[0].plusDays(half)), x0 + (x1 - x0) * half / month.span(), y, words);
        }
        words.setTextAlign(Paint.Align.RIGHT);
        words.setColor(Theme.TEXT);
        c.drawText(Say.s("Today"), w, y, words);
    }
}
