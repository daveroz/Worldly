package app.currencyexchange.widget;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.widget.TextView;

/**
 * Worldly's look: Nova, the driver display (see the Nova_Visuals repository). A black page; flat #12110F cards, square,
 * with #2A2824 hairlines between rows; greys from black to ink (#E9E0D0) and one warm accent, clay (#C18B68), for
 * what's chosen and what's live; sage (#AAA58C) for "fine". Labels in spaced capitals and everything you read in
 * sentence case; a switch after a car's mode selector ({@link Segmented}) and a black tab bar with a white light that
 * glides along its top line ({@link GlassBar}). No glass, no frames, and light only on a screen's main card
 * ({@link Light}) and in the chart ({@link RateChart}): what can be tapped sits on a lighter ground ({@link #GROUND}), what's chosen or held on a lighter one still ({@link #CHOSEN}), and a box to type
 * in has a 2 dp bar along its foot ({@link #well}). Buttons with words are pills, a button for an icon a disc. Type
 * is Futura 100: Text Medium for reading and figures, Bold for a page's title and a button's words. Buttons and
 * switches tick ({@link #feel}). The Sound widget's lights keep the playing song's colour ({@link Ambience}).
 * (Nova as of 26 December 2026, from Nova_Visuals' reference/android; until 3.4 the lines and the lit frame.)
 */
final class Theme {
    private Theme() {}

    // the greys, black to ink
    static final int BG = 0xFF000000;        // the page: black, all over
    static final int SUNK = 0xFF0B0A09;      // below a card
    /** A card: flat #12110F, square, no line round it. */
    static final int CARD = 0xFF12110F;
    /** What can be tapped: a switch's cells, a button, a round button's disc, a tag, a result. */
    static final int GROUND = 0xFF1B1A17;
    static final int PRESS = 0xFF1B1A17;     // a card or row while pressed
    /** A box to type in, the chosen tile. */
    static final int RAISED = 0xFF22201D;
    /** A box being typed in. */
    static final int TYPING = 0xFF2B2925;
    /** A button while held, a tag on a card. */
    static final int CHOSEN = 0xFF36332D;
    /** The chosen cell of a switch and today in the calendar, their word in ecru. */
    static final int PICKED = 0xFF4A463E;
    /** Burnt sienna: the main button, the floating pill, play; their words in ecru. Held, darker. */
    static final int FILL = 0xFF8B5333, FILL_DOWN = 0xFF60402E;
    static final int DIV = 0xFF2A2824;       // hairlines between rows
    static final int EDGE = 0xFF3A3731;      // a line round something, where one is needed
    static final int RING = 0xFF5C574E;      // the bar at a typed box's foot
    // text
    static final int TEXT = 0xFFE9E0D0;      // ecru, for words and figures only: titles, values
    static final int TEXT_SOFT = 0xFFBDB6A9; // soft: details
    static final int MUTED = 0xFF9C958A;     // label: kickers, hints
    static final int DIM = 0xFF7F796F;       // tick: the quietest text, axis ticks
    /** Chosen and not chosen in the tab bar: clay and label. */
    static final int ON = Segmented.ON, OFF = Segmented.OFF;
    /** Ink on lit things (the filled button, a lit tile): black. */
    static final int INK = 0xFF000000;
    // the accent and the signals: clay for what's chosen, live or needs a look, sage for "fine"
    static final int CLAY = 0xFFC18B68;
    static final int SAGE = 0xFFAAA58C;
    /** "Needs a look": clay, always with words. */
    static final int AMBER = CLAY;
    /** "Fine": sage, always with words. */
    static final int GREEN = SAGE;
    /** A flag's place while it downloads: a step above a card. */
    static final int SURFACE_HI = 0xFF1B1A17;
    /** The record's deepest black, under its grooves. */
    static final int DEEP = SUNK;

    private static final Scene LIGHT = Scene.idle();

    /** The one accent everything is drawn in: clay. */
    static Scene accent() {
        return LIGHT;
    }

    /** The accent (#C18B68), for what's chosen, live or stands out from fair. */
    static int key() {
        return LIGHT.key;
    }

    /** A hairline between rows: #2A2824. */
    static int hairline() {
        return DIV;
    }

    /** A line in the greys (#BDB6A9), {@code strength} strong (0 to 1). */
    static int line(float strength) {
        return Scene.alpha(LIGHT.line, strength);
    }

    // ---- haptics ----

    /** A button, a row, a tab: a light tick. */
    static final int TAP = 0;
    /** A switch's choice moves (tap or swipe), not when the chosen one is tapped again. */
    static final int SWITCH = 1;
    /** Each repeat of a held stepper. */
    static final int STEP = 2;

    /**
     * A light tick under the finger, as Nova's haptics: {@link #TAP}, {@link #SWITCH} or {@link #STEP}. It follows the
     * phone's own touch-feedback setting, so someone who turned that off feels nothing.
     */
    static void feel(android.view.View v, int kind) {
        if (v == null) return;
        int k;
        if (kind == SWITCH) k = android.os.Build.VERSION.SDK_INT >= 34 ? android.view.HapticFeedbackConstants.SEGMENT_TICK
                : android.view.HapticFeedbackConstants.CONTEXT_CLICK;
        else if (kind == STEP) k = android.os.Build.VERSION.SDK_INT >= 34 ? android.view.HapticFeedbackConstants.SEGMENT_FREQUENT_TICK
                : android.view.HapticFeedbackConstants.CLOCK_TICK;
        else k = android.view.HapticFeedbackConstants.CONTEXT_CLICK;
        v.performHapticFeedback(k);
    }

    /** Every animation a touch starts has ended this long after the finger touched (ms). */
    static final long SETTLED = 1200;
    /** When the finger last touched the screen ({@code SystemClock.uptimeMillis}), set by the activity. */
    static long touchedAt = -1;

    /**
     * When the motion a control started (a switch's frame sliding, its glint) will be through ({@code
     * SystemClock.uptimeMillis}). Animators run on the main thread, so a screen built or redrawn while they run stops
     * them in their tracks: work like that waits for this ({@link #whenStill}).
     */
    static long stillAt;

    /**
     * Runs {@code r} once the motion a control started has played ({@link #stillAt}), at once if nothing is moving. For
     * work that blocks the main thread for a while (a page built afresh, the widgets redrawn), so a switch's glint is
     * seen whole, as it is on the web where it runs off the main thread.
     */
    static void whenStill(android.view.View v, Runnable r) {
        long wait = stillAt - android.os.SystemClock.uptimeMillis();
        if (wait <= 0) r.run();
        else v.postDelayed(r, wait);
    }

    /** Nova's ease: quick out of the gate, landing softly without a long tail (cubic-bezier(0.2, 0.8, 0.2, 1)). */
    static android.animation.TimeInterpolator ease() {
        return new android.view.animation.PathInterpolator(0.2f, 0.8f, 0.2f, 1f);
    }

    private static Typeface uiBook, uiMedium, uiSemi, uiBold, fig, monoMedium, monoSemi, monoBold;

    /**
     * How large text is drawn for a given size. Every size was tuned for Carbon+, the font before Futura, whose capitals
     * are 0.58 of its size; Futura's are 0.754, so sizes are scaled by this to keep the same capital height.
     */
    static final float FONT_SCALE = 0.58f / 0.754f;

    private static synchronized void init(Context c) {
        if (uiMedium != null) return;
        Context app = c.getApplicationContext();
        // Futura 100 in its four cuts, as every Nova app: Text Book (400) for what you read, Text Medium (500) for labels,
        // switches, tabs and headings, Medium (500, the display cut) for figures, Bold (700) for a page's title, a
        // button's words and a widget's one figure. The files are never in the repository: the build unlocks them from
        // .github/futura100.tar.enc with the FUTURA100_KEY secret. Without them, the system's sans.
        Typeface medium = load(app, "fonts/futura100-text-500.otf", Typeface.create("sans-serif-medium", Typeface.NORMAL));
        uiBook = load(app, "fonts/futura100-text-400.otf", Typeface.create("sans-serif", Typeface.NORMAL));
        uiMedium = medium;
        uiSemi = medium;
        uiBold = load(app, "fonts/futura100-700.otf", Typeface.create("sans-serif", Typeface.BOLD));
        fig = load(app, "fonts/futura100-figures-500.otf", medium);
        monoMedium = fig;
        monoSemi = fig;
        monoBold = uiBold;
    }

    private static Typeface load(Context c, String asset, Typeface fallback) {
        try {
            return Typeface.createFromAsset(c.getAssets(), asset);
        } catch (Exception e) {
            return fallback;
        }
    }

    /** Text Book (400): what you read, a row's name and detail, a note. */
    static Typeface uiBook(Context c) { init(c); return uiBook; }
    /** Text Medium (500): labels, switches, tabs, section headings. */
    static Typeface uiMedium(Context c) { init(c); return uiMedium; }
    /** Medium (500, the display cut): figures. */
    static Typeface fig(Context c) { init(c); return fig; }
    static Typeface uiSemi(Context c) { init(c); return uiSemi; }
    static Typeface uiBold(Context c) { init(c); return uiBold; }
    static Typeface monoMedium(Context c) { init(c); return monoMedium; }
    static Typeface monoSemi(Context c) { init(c); return monoSemi; }
    static Typeface monoBold(Context c) { init(c); return monoBold; }

    // ---- drawables ----

    static float dp(Context c, float v) { return v * c.getResources().getDisplayMetrics().density; }

    /** A line's width: 1 dp, never under one pixel. */
    private static int line(Context c) {
        return Math.max(1, Math.round(dp(c, 1)));
    }

    /**
     * A plain box with an optional 1 dp line (stroke = 0 for none). Square, as everything in Nova; only a radius of 50 dp
     * or more (a pill's) is kept.
     */
    static GradientDrawable box(Context c, int fill, int stroke, float radiusDp) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(fill);
        g.setCornerRadius(radiusDp >= 50 ? dp(c, radiusDp) : 0);
        if (stroke != 0) g.setStroke(line(c), stroke);
        return g;
    }

    /** A card: flat #12110F, square, no line round it (the radius is kept for the callers; Nova's corners are square). */
    static Drawable card(Context c, float radiusDp) {
        return new Card(0, dp(c, 1), CARD);
    }

    /**
     * A card floating over anything (the converter, a picker): #12110F as opaque as {@code fill} is, so the numbers read
     * over any wallpaper; no line round it, as Nova's dialogs (the dim behind it sets it off).
     */
    static Drawable card(Context c, float radiusDp, int fill) {
        return new Card(0, dp(c, 1), Scene.alpha(CARD, ((fill >>> 24) & 0xFF) / 255f));
    }

    /** A tile (a city's clock, a widget to add): a card ({@link #card}); {@code lifted}, the chosen one, a step lighter. */
    static Drawable tile(Context c, float radiusDp, boolean lifted) {
        return new Card(0, dp(c, 1), lifted ? RAISED : CARD);
    }

    /** A ring round something round: 1 dp, #5C574E, nothing inside it. */
    static Drawable ring(Context c) {
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.OVAL);
        g.setColor(0);
        g.setStroke(line(c), RING);
        return g;
    }

    /** A round button's face: a disc on the ground (#1B1A17), no ring. */
    static Drawable disc(Context c) {
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.OVAL);
        g.setColor(GROUND);
        return g;
    }

    /** A pill (the floating action): round ends, {@code fill}, and a 1 dp #3A3731 line round it when {@code edged}. */
    static GradientDrawable pill(Context c, int fill, boolean edged) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(fill);
        g.setCornerRadius(dp(c, 100));
        if (edged) g.setStroke(line(c), EDGE);
        return g;
    }

    /** A small tag: round ends on the ground, no line (its words carry {@code colour}). */
    static GradientDrawable tag(Context c, int colour) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(GROUND);
        g.setCornerRadius(dp(c, 100));
        return g;
    }

    /**
     * A box to type in: #22201D with a 2 dp #5C574E bar along its foot, the sign of a box to type in; while typing,
     * #2B2925 with the bar in clay. No frame. Square. A box that is only tapped (a picker) has no bar.
     */
    static Drawable well(Context c, float radiusDp, boolean active) {
        GradientDrawable face = new GradientDrawable(), bar = new GradientDrawable();
        face.setColor(active ? TYPING : RAISED);
        bar.setColor(active ? CLAY : RING);
        android.graphics.drawable.LayerDrawable g = new android.graphics.drawable.LayerDrawable(new Drawable[]{face, bar});
        int h = Math.max(2, Math.round(dp(c, 2)));
        g.setLayerGravity(1, android.view.Gravity.BOTTOM | android.view.Gravity.FILL_HORIZONTAL);
        g.setLayerHeight(1, h);
        return g;
    }

    /** A result (the converter's market and Visa figures): a step above the dialog, no frame, as Nova's {@code .result}. */
    static Drawable result(Context c) {
        return box(c, RAISED, 0, 0);
    }

    /** A card ({@link #card}): a flat fill in its shape, and a line round it when it has one. */
    static final class Card extends Drawable {
        private final float radius;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG), stroke = new Paint();
        private final RectF box = new RectF();

        Card(float radius, float px, int fill) {
            this.radius = radius;
            paint.setColor(fill);
            stroke.setStyle(Paint.Style.STROKE);
            stroke.setColor(0);
        }

        /** A line round it: {@code colour}, {@code width} pixels, inside its edge. */
        void edge(int colour, float width) {
            stroke.setColor(colour);
            stroke.setStrokeWidth(width);
        }

        @Override
        public void draw(Canvas canvas) {
            Rect b = getBounds();
            if (b.width() <= 0 || b.height() <= 0) return;
            box.set(b);
            float r = Math.min(radius, b.height() / 2f);
            if (r <= 0) canvas.drawRect(box, paint);
            else canvas.drawRoundRect(box, r, r, paint);
            if ((stroke.getColor() >>> 24) != 0) {
                float in = stroke.getStrokeWidth() / 2f;
                box.inset(in, in);
                canvas.drawRect(box, stroke);
            }
        }

        @Override
        public void getOutline(android.graphics.Outline outline) {
            outline.setRect(getBounds());
        }

        @Override public void setAlpha(int alpha) { paint.setAlpha(alpha); }
        @Override public void setColorFilter(ColorFilter cf) { paint.setColorFilter(cf); }
        @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
    }

    /**
     * A button with words: a pill, the floating action's shape (its ends half its height round), on the raised ground, which shows on a card, or, for
     * the screen's main action, filled in burnt sienna (#8B5333) with ecru words; held, a step lighter (sienna, darker). Only the shape is the pill's.
     */
    static Drawable button(Context c, boolean lit, boolean pressed) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(lit ? (pressed ? FILL_DOWN : FILL) : (pressed ? CHOSEN : RAISED));
        g.setCornerRadius(dp(c, 22));
        return g;
    }

    /**
     * Something that's on: filled in burnt sienna (#8B5333) with ecru words; pressed, #60402E.
     * Square; a button with words is {@link #button}.
     */
    static Drawable lit(Context c, float radiusDp, boolean pressed) {
        int fill = pressed ? FILL_DOWN : FILL;
        return box(c, fill, fill, 0);
    }

    /** A quiet button's fill: the ground; held, #36332D. */
    static int darkFill() {
        return GROUND;
    }

    /** A quiet button's line: none (kept for the callers). */
    static int darkEdge() {
        return 0;
    }

    /** A round quiet button's fill on a widget (the Sound widget's skips): a disc on the ground, whatever plays. */
    static int darkFill(Scene s) {
        return GROUND;
    }

    /** A round quiet button's ring on a widget: none, as Nova's discs (kept for the callers). */
    static int darkEdge(Scene s) {
        return 0;
    }

    /** A lit button's fill (the Sound widget's play): burnt sienna, whatever plays; the song's colour stays in its lights. */
    static int litFill(Scene s) {
        return FILL;
    }

    /** A lit button's line: its own colour, so it reads as one solid disc. */
    static int litEdge(Scene s) {
        return FILL;
    }

    /** Text or a symbol on something solid in {@code colour}: black on a light one, ink on a dark one. */
    static int onLit(int colour) {
        return Scene.luminance(colour) > 0.3f ? INK : TEXT;
    }

    /**
     * A round button drawn straight onto a canvas (the widgets' buttons): a flat {@code fill} at (cx, cy), radius
     * {@code r}, and a ring {@code stroke} wide in {@code edge} round it (the {@code rim} strengths are kept for the
     * callers: Nova's rings are even all round).
     */
    static void glassCircle(Canvas c, float cx, float cy, float r, float stroke, int fill, int edge, float[] rim) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        if ((fill >>> 24) != 0) {
            p.setColor(fill);
            c.drawCircle(cx, cy, r, p);
        }
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(Math.max(1f, stroke));
        p.setColor(edge);
        c.drawCircle(cx, cy, r - p.getStrokeWidth() / 2f, p);
    }

    /** A button's fill, flat (Nova has no gradients): {@code fill} all over {@code box}. */
    static android.graphics.Shader crystal(RectF box, int fill) {
        return new android.graphics.LinearGradient(box.left, box.top, box.right, box.bottom, fill, fill,
                android.graphics.Shader.TileMode.CLAMP);
    }

    /** Kept for the callers: lines are even all round in Nova, so these only say the line is there. */
    static final float[] DARK_RIM = {1f, 1f, 1f, 1f, 1f, 1f, 1f};
    static final float[] LIT_RIM = DARK_RIM;

    /** A line's colour along its length: in Nova an even 1 px line in {@code colour}, as strong as the strongest of {@code alphas}. */
    static android.graphics.Shader glassEdge(RectF box, int colour, float[] alphas) {
        float a = 0;
        for (float x : alphas) a = Math.max(a, x);
        int c = Scene.alpha(colour, Math.min(1f, a));
        return new android.graphics.LinearGradient(box.left, box.top, box.right, box.bottom, c, c,
                android.graphics.Shader.TileMode.CLAMP);
    }

    /** Something that's off (a switch's cell): on the ground (#1B1A17), no line; held, #36332D. Square; a button with words is {@link #button}. */
    static Drawable dark(Context c, float radiusDp, boolean pressed) {
        return box(c, pressed ? CHOSEN : GROUND, 0, 0);
    }

    /** A round button for an icon alone (44, the converter's swap): a disc on the raised ground, which shows on a card, no ring; held, #36332D. */
    static Drawable iconButton(Context c, boolean pressed) {
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.OVAL);
        g.setColor(pressed ? CHOSEN : RAISED);
        return g;
    }

    /** A TextView in Futura, its size set for it ({@link #FONT_SCALE}). No fringe, no glow. */
    static class FringeText extends TextView {
        /** Sizes as tuned for Carbon+, drawn at the same capital height in Futura ({@link #FONT_SCALE}). */
        @Override
        public void setTextSize(int unit, float size) {
            super.setTextSize(unit, size * FONT_SCALE);
        }

        FringeText(Context c) {
            super(c);
        }

        @Override
        protected void onDraw(Canvas canvas) {
            Lens.text(this, canvas);
            super.onDraw(canvas);
        }
    }

    /** Figures: plain ink, tabular, never letter-spaced (the name is from when they were polished silver). */
    static class Chrome extends TextView {
        Chrome(Context c) {
            super(c);
            setFontFeatureSettings("tnum");
        }

        @Override
        public void setTextSize(int unit, float size) {
            super.setTextSize(unit, size * FONT_SCALE);
        }
    }

    /** An input in Futura, as {@link FringeText}. */
    static class FringeEdit extends android.widget.EditText {
        @Override
        public void setTextSize(int unit, float size) {
            super.setTextSize(unit, size * FONT_SCALE);
        }

        FringeEdit(Context c) {
            super(c);
        }

        @Override
        protected void onDraw(Canvas canvas) {
            Lens.text(this, canvas);
            super.onDraw(canvas);
        }
    }

    /** Small label (a kicker): capitals, 12, spaced +0.08em, as Nova's labels. */
    static void label(Context c, TextView t) {
        t.setAllCaps(true);
        t.setTypeface(uiMedium(c));
        t.setTextSize(12);
        t.setLetterSpacing(0.08f);
    }

    /** A card's title: a section heading, 13, medium (only a page's title is Bold), soft, spaced +0.1em. */
    static void cardTitle(Context c, TextView t) {
        t.setAllCaps(true);
        t.setTypeface(uiMedium(c));
        t.setTextSize(13 / FONT_SCALE);
        t.setLetterSpacing(0.1f);
        t.setTextColor(TEXT_SOFT);
    }

    static StateListDrawable pressable(Drawable normal, Drawable pressed) {
        StateListDrawable s = new StateListDrawable();
        s.addState(new int[]{android.R.attr.state_pressed}, pressed);
        s.addState(new int[]{}, normal);
        return s;
    }

    /**
     * A 1 dp frame that traces itself in, as the display's start-up: the line runs round from the top left, clockwise,
     * in {@code ms}, starting {@code delayMs} after it was made, in {@code colour}, over {@code fill} (0 for none).
     * Square. Made just after a touch, it's squeezed to end by {@link #SETTLED} after that touch, however long the
     * screen took to build.
     */
    static final class Frame extends Drawable {
        private final Paint fill = new Paint(), stroke = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final float width;
        private final long born = android.os.SystemClock.uptimeMillis();
        private final long start, end;
        private final android.animation.TimeInterpolator ease = ease();
        private final Path path = new Path(), part = new Path();
        private final android.graphics.PathMeasure measure = new android.graphics.PathMeasure();

        Frame(Context c, int colour, int fillColour, long delayMs, long ms) {
            width = line(c);
            fill.setColor(fillColour);
            stroke.setStyle(Paint.Style.STROKE);
            stroke.setStrokeWidth(width);
            stroke.setStrokeCap(Paint.Cap.SQUARE);
            stroke.setStrokeJoin(Paint.Join.MITER);
            stroke.setColor(colour);
            long delay = Math.max(0, delayMs), length = Math.max(1, ms);
            long limit = touchedAt + SETTLED - 50, left = limit - born;
            if (touchedAt >= 0 && born - touchedAt < SETTLED && delay + length > left) { // squeeze it into what's left
                float k = Math.max(240f, left) / (delay + length);
                delay = Math.round(delay * k);
                length = Math.max(1, Math.round(length * k));
            }
            start = born + delay;
            end = start + length;
        }

        @Override
        protected void onBoundsChange(Rect b) {
            float in = width / 2f;
            path.rewind();
            path.moveTo(b.left + in, b.top + in);
            path.lineTo(b.right - in, b.top + in);
            path.lineTo(b.right - in, b.bottom - in);
            path.lineTo(b.left + in, b.bottom - in);
            path.close();
            measure.setPath(path, true);
        }

        @Override
        public void draw(Canvas canvas) {
            Rect b = getBounds();
            if (b.width() <= 0 || b.height() <= 0) return;
            if ((fill.getColor() >>> 24) != 0) canvas.drawRect(b, fill);
            float t = (android.os.SystemClock.uptimeMillis() - start) / (float) (end - start);
            if (t >= 1f) {
                canvas.drawPath(path, stroke);
                return;
            }
            if (t > 0f) {
                part.rewind();
                measure.getSegment(0, measure.getLength() * ease.getInterpolation(t), part, true);
                canvas.drawPath(part, stroke);
            }
            invalidateSelf();
        }

        @Override public void setAlpha(int alpha) { stroke.setAlpha(alpha); fill.setAlpha(alpha); }
        @Override public void setColorFilter(ColorFilter cf) { stroke.setColorFilter(cf); }
        @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
    }
}
