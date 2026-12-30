package app.currencyexchange.widget;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffXfermode;
import android.graphics.Shader;
import android.os.SystemClock;
import android.util.TypedValue;
import android.view.View;

import java.text.NumberFormat;
import java.util.Locale;

/**
 * A currency's last 30 days as a line (3.7), as Nova's charts: 2 dp, under it light in its own colour whose grain thins out
 * slowly until only the card is left, brightest at the day read ({@link #spray}, 3.18); today a dot, two to four round values
 * as hairlines and the days under it. It comes in at Nova's speed ({@link #play}). Touch it or drag along it to read any of
 * its days (3.9, {@link #read}), as Budgetwise's salary.
 */
final class RateChart extends View {
    /** Nova's times for a chart that comes in with its page, with a section just picked (from the touch, start and landing, ms) and scrolled to (from then). */
    static final long[] PAGE = {380, Theme.SETTLED}, SECTION = {160, 900}, SEEN = {0, 700};
    /** How far along the start-up the line is whole. */
    private static final float WHOLE = 0.75f;
    private static final int LINE = 0xFFC9794A, YELLOW = 0xFFFFE08E, DOT = Theme.TEXT;
    /** The light: how wide it gathers at the day read (dp), and how quickly it glides to another day (ms). */
    private static final float GATHERS = 60, GLIDES = 70;
    /** How it gathers: from none, {@link #FAR} times its width away, to all at the day and back, each step of the way. */
    private static final float FAR = 2.6f;
    private static final int[] GATHER = new int[27];
    static {
        for (int i = 1; i < 26; i++) GATHER[i] = (int) Math.round(255 * Math.exp(-Math.pow(i / 5.0 - FAR, 2))) << 24;
    }

    private final float px;
    private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG), hair = new Paint(), words = new Paint(Paint.ANTI_ALIAS_FLAG),
            dot = new Paint(Paint.ANTI_ALIAS_FLAG), within = new Paint(), without = new Paint(), and = new Paint();
    /** The light at its quietest and at its brightest, all along; where it gathers now, and when it was last drawn there. */
    private Bitmap quiet, bright;
    private float gathered = -1;
    private long drawnAt;
    /** How far down the line is in each column of the light, whose left is {@link #x0}'s. */
    private float[] lineY = {};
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
    /** Hears which day is being read: its place in the month, or -1 for today. */
    interface Reader { void at(int day); }
    private Reader reader;
    /** The day being read (-1: today's), and where each day's point is. */
    private int day = -1;
    private float[] dayX = {}, dayY = {};
    private float downX, downY;
    private boolean dragging;
    private final int slop;
    private final Runnable held = () -> readAt(downX);
    private boolean waited;
    /** How much of the window's foot something covers (the tab bar), in pixels. */
    java.util.function.IntSupplier covered = () -> 0;
    private final android.view.ViewTreeObserver.OnPreDrawListener look = this::look;

    RateChart(Context c) {
        super(c);
        slop = android.view.ViewConfiguration.get(c).getScaledTouchSlop();
        px = c.getResources().getDisplayMetrics().density;
        line.setStyle(Paint.Style.STROKE);
        line.setStrokeWidth(2 * px);
        line.setStrokeJoin(Paint.Join.ROUND);
        hair.setStrokeWidth(Math.max(1, Math.round(px)));
        within.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.DST_IN));
        without.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.DST_OUT));
        and.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.ADD));
        words.setTypeface(Theme.uiBook(c));
        words.setTextSize(11 * c.getResources().getDisplayMetrics().density * Theme.asDrawn(c));
        words.setFontFeatureSettings("tnum");
    }

    void show(Trend.Month m) {
        month = m;
        day = -1;
        setVisibility(m == null ? GONE : VISIBLE);
        shape();
        invalidate();
    }

    /** From now on a touch reads a day, until another is touched or the chart shows something else. */
    void read(Reader r) {
        reader = r;
    }

    /** A tap, a drag across or a moment's hold reads the day nearest the finger; a drag up or down scrolls the page. */
    @Override
    @android.annotation.SuppressLint("ClickableViewAccessibility") // the month is said in words by the description
    public boolean onTouchEvent(android.view.MotionEvent e) {
        if (reader == null || month == null) return false;
        switch (e.getActionMasked()) {
            case android.view.MotionEvent.ACTION_DOWN:
                downX = e.getX();
                downY = e.getY();
                dragging = false;
                postDelayed(held, 150);
                return true;
            case android.view.MotionEvent.ACTION_MOVE:
                float across = Math.abs(e.getX() - downX);
                if (!dragging && across > slop && across > Math.abs(e.getY() - downY)) {
                    dragging = true;
                    removeCallbacks(held);
                    getParent().requestDisallowInterceptTouchEvent(true);
                }
                if (dragging) readAt(e.getX());
                return true;
            case android.view.MotionEvent.ACTION_UP:
                removeCallbacks(held);
                if (!dragging) readAt(e.getX());
                return true;
            case android.view.MotionEvent.ACTION_CANCEL:
                removeCallbacks(held);
                return true;
            default:
                return true;
        }
    }

    private void readAt(float x) {
        if (month == null || dayX.length == 0) return;
        int near = nearest(dayX, x);
        if (when != null || next != null) when = next = null; // the line is whole at once
        readDay(near == dayX.length - 1 ? -1 : near);
    }

    private void readDay(int d) {
        invalidate();
        if (d == day) return;
        day = d;
        Theme.feel(this, Theme.STEP);
        reader.at(d);
    }

    /** Which of {@code xs} (in order) is nearest {@code x}. */
    static int nearest(float[] xs, float x) {
        int best = 0;
        for (int i = 1; i < xs.length; i++) if (Math.abs(xs[i] - x) < Math.abs(xs[best] - x)) best = i;
        return best;
    }

    /**
     * Draws the line in from the left, with its light, at {@code times} ({@link #PAGE} or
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
        foot = h - text - 9 * px;
        x1 = w - 7 * px; // room for today's dot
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
        x0 = Math.round(wide + 8 * px); // whole, so the grain stays sharp
        n = month.rates.length;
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
        lineY = new float[(int) Math.ceil(x1 - x0)];
        for (int c = 0, i = 1; c < lineY.length; c++) { // the curve above, at each column's middle
            while (i < n - 1 && x[i] < x0 + c + 0.5f) i++;
            float wideOne = x[i] - x[i - 1], t = Math.max(0, Math.min(1, (x0 + c + 0.5f - x[i - 1]) / wideOne)), u = 1 - t;
            float d = wideOne / 3;
            lineY[c] = u * u * u * y[i - 1] + 3 * u * u * t * (y[i - 1] + m[i - 1] * d) + 3 * u * t * t * (y[i] - m[i] * d) + t * t * t * y[i];
        }
        area.set(run);
        area.lineTo(x[n - 1], foot);
        area.lineTo(x[0], foot);
        area.close();
        dayX = x;
        dayY = y;
        lastX = x[n - 1];
        lastY = y[n - 1];
        line.setColor(LINE);
        gathered = -1;
        quiet = spray(0);
        bright = spray(1);
    }

    /**
     * The light under the line, by the figures of Budgetwise's salary (its js/light.js): only its specks grow fewer on the way
     * down to the axis, their colour stays the line's, so it ends in the card itself; its brightest reach soft yellow.
     * It is worked out once for a month: at its quietest ({@code glow} 0) and its brightest (1), specks in the same places.
     */
    private Bitmap spray(float glow) {
        int w = lineY.length, h = Math.round(foot);
        if (w < 1 || h < 1) return null;
        int[] out = new int[w * h];
        float[] fades = new float[257]; // how much is left on its way down
        for (int i = 0; i <= 256; i++) fades[i] = (float) Math.pow(i / 256.0, 2.4 - 0.2 * glow);
        float[] from = eased(lineY, 12 * px); // where it starts to thin out: the line without its small waves, which would leave streaks
        java.util.SplittableRandom chance = new java.util.SplittableRandom(7919); // the same each time
        for (int y = 0; y < h; y++) {
            float bright = 0;
            for (int x = 0; x < w; x++) {
                bright = chance.nextInt(20) == 0 ? (float) chance.nextDouble() : bright * 0.45f;
                double speck = chance.nextDouble();
                if (y < lineY[x] - 2 * px) continue;
                float left = 1 - Math.min(1, Math.max(0, (y - from[x]) / Math.max(1, foot - from[x])));
                float much = (0.62f + 0.75f * glow) * fades[Math.round(left * 256)], glint = (bright * 0.5f + glow * 0.3f * left) * left;
                float there = Math.min(0.95f, much * (0.35f + 0.25f * glow))
                        + (speck < much * 0.8f ? (0.6f - 0.25f * glow) * (0.45f + 0.55f * left) : 0);
                out[y * w + x] = Math.min(255, Math.round(255 * there)) << 24 | mix(16, glint) | mix(8, glint) | mix(0, glint);
            }
        }
        Bitmap b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        b.setPixels(out, 0, w, 0, 0, w, h);
        Canvas c = new Canvas(b); // within the line, its edge smooth
        c.translate(-x0, 0);
        Paint in = new Paint();
        in.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.DST_IN));
        c.saveLayer(null, in);
        c.drawPath(area, dot);
        c.restore();
        return b;
    }

    /** {@code line} without the waves narrower than {@code wide}. */
    static float[] eased(float[] line, float wide) {
        float[] out = new float[line.length];
        int far = Math.round(2.5f * wide);
        float[] much = new float[far + 1];
        for (int d = 0; d <= far; d++) much[d] = (float) Math.exp(-d * d / (2 * wide * wide));
        for (int i = 0; i < line.length; i++) {
            float sum = 0, all = 0;
            for (int j = Math.max(0, i - far); j <= Math.min(line.length - 1, i + far); j++) {
                sum += much[Math.abs(i - j)] * line[j];
                all += much[Math.abs(i - j)];
            }
            out[i] = sum / all;
        }
        return out;
    }

    private static int mix(int at, float glint) {
        int a = LINE >> at & 255, b = YELLOW >> at & 255;
        return Math.round(a + (b - a) * glint) << at;
    }

    @Override
    protected void onDraw(Canvas c) {
        if (month == null || getWidth() <= 0) return;
        scale(c);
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
        if (k < 1) {
            c.save();
            c.clipRect(0, 0, x0 - 2 * px + (x1 - x0 + 4 * px) * drawn, getHeight());
        }
        light(c);
        c.drawPath(run, line);
        if (k < 1) c.restore();
        float pop = k >= 1 ? 1 : Math.max(0, Math.min(1, (k - WHOLE) / 0.15f)); // today's dot, as the line reaches it
        if (pop > 0) {
            boolean read = day >= 0 && day < dayX.length;
            if (read) point(c, lastX, lastY, 2.5f * px); // today steps back while another day is read
            point(c, read ? dayX[day] : lastX, read ? dayY[day] : lastY, 4.5f * px * pop);
        }
    }

    /** The bright light around where it gathers, the quiet one elsewhere, gliding to the day read from wherever it is. */
    private void light(Canvas c) {
        if (quiet == null || bright == null) return;
        float to = day >= 0 && day < dayX.length ? dayX[day] : lastX, wide = FAR * GATHERS * px;
        long now = SystemClock.uptimeMillis();
        if (gathered < 0 || !android.animation.ValueAnimator.areAnimatorsEnabled()) gathered = to;
        if (gathered != to) {
            gathered += (to - gathered) * (1 - (float) Math.exp(-Math.min(32, now - drawnAt) / GLIDES));
            if (Math.abs(to - gathered) < 0.4f * px) gathered = to;
            else postInvalidateOnAnimation();
        }
        drawnAt = now;
        Shader near = new LinearGradient(gathered - wide, 0, gathered + wide, 0, GATHER, null, Shader.TileMode.CLAMP);
        within.setShader(near);
        without.setShader(near);
        float right = x0 + quiet.getWidth(), low = quiet.getHeight();
        c.saveLayer(x0, 0, right, low, null);
        c.drawBitmap(quiet, x0, 0, null);
        c.drawRect(x0, 0, right, low, without);
        c.saveLayer(x0, 0, right, low, and);
        c.drawBitmap(bright, x0, 0, null);
        c.drawRect(x0, 0, right, low, within);
        c.restore();
        c.restore();
    }

    private void point(Canvas c, float x, float y, float r) {
        dot.setColor(Theme.CARD);
        c.drawCircle(x, y, r * 1.45f, dot);
        dot.setColor(DOT);
        c.drawCircle(x, y, r, dot);
    }

    private static String day(java.time.LocalDate d) { return Say.date(d, "d MMM"); }

    /** The round values as hairlines, the axis, and the first day, the middle one and today under it; the day being read in
     *  ecru, in place of those it would touch. */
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
        float from = w, to = w; // where the day being read has its date
        words.setTextAlign(Paint.Align.LEFT);
        if (day >= 0 && day < dayX.length) {
            String said = day(month.days[day]);
            float wide = words.measureText(said);
            from = Math.max(x0, Math.min(w - wide, dayX[day] - wide / 2));
            to = from + wide;
            words.setColor(Theme.TEXT);
            c.drawText(said, from, y, words);
            words.setColor(Theme.MUTED);
        }
        under(c, day(month.days[0]), x0, y, from, to);
        int half = month.span() / 2;
        if (month.span() >= 10) {
            String said = day(month.days[0].plusDays(half));
            under(c, said, x0 + (x1 - x0) * half / month.span() - words.measureText(said) / 2, y, from, to);
        }
        String today = Say.s("Today");
        if (day < 0) words.setColor(Theme.TEXT);
        under(c, today, w - words.measureText(today), y, from, to);
    }

    /** {@code said} under the axis from {@code x}, unless it would touch what's between {@code from} and {@code to}. */
    private void under(Canvas c, String said, float x, float y, float from, float to) {
        float room = 8 * px;
        if (day >= 0 && x < to + room && x + words.measureText(said) > from - room) return;
        c.drawText(said, x, y, words);
    }
}
