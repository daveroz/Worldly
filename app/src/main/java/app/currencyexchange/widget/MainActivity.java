package app.currencyexchange.widget;

import android.Manifest;
import android.app.Activity;
import android.app.Dialog;
import android.appwidget.AppWidgetManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowInsets;
import android.widget.BaseAdapter;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONObject;

import java.text.DateFormat;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Currency;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * The app: four tabs, each an icon over its name along the tab bar, the open one in the accent. A page has no title: it
 * opens right under the status bar with its main card on the app's picture ({@link StageView}), which ends halfway behind
 * the page's leading switch (or, on Status, its main button; on Widgets, the second row of tiles). Sections are medium
 * capitals, 32 dp over and 12 under. Choices are Nova's switch ({@link Segmented}); a button with words is a pill; cities
 * and currencies are picked from lists.
 */
public class MainActivity extends Activity {
    private static final int CLOCKS = 0, RATES = 1, WIDGETS = 2, STATUS = 3;
    private static final String[] TABS = {"Clocks", "Rates", "Widgets", "Status"};
    private static final int[] TAB_GLYPHS = {Glyph.CLOCK, Glyph.RATES, Glyph.WIDGETS, Glyph.STATUS};
    private static final String[] MODES = {"smooth", "second", "minute"};
    /** One thread for redrawing the widgets, so the screen never waits on it (a switch's glint least of all). */
    private static final java.util.concurrent.ExecutorService WIDGET_DRAWS =
            java.util.concurrent.Executors.newSingleThreadExecutor();

    private final ScrollView[] pages = new ScrollView[TABS.length];
    private final LinearLayout[] cols = new LinearLayout[TABS.length];
    private final ImageView[] tabIcon = new ImageView[TABS.length];
    private final TextView[] tabWord = new TextView[TABS.length];
    private int tab = CLOCKS;
    private boolean resumed;

    private FrameLayout room;
    private BackdropFrame behind;
    private GlassBar dock;
    /** The main button on Status, and the discs beside the switches: refresh everything. */
    private TextView refreshWord;
    private TextView lastWhen, lastFrom;
    private View bottomFade;
    private Melt melt;
    private StageView stage;

    // clocks
    private final TextView[] cityName = new TextView[8], cityWhen = new TextView[8], cityTime = new TextView[8];
    /** The clock tiles' grid, built again when the number of clocks changes (2.26). */
    private LinearLayout cityGrid, mainClock;
    // rates
    private LinearLayout ratesList, toList;
    /** The month's card (3.7): which currency it shows, its figure and its chart. */
    private LinearLayout monthCard, monthHead, lowHigh;
    private TextView monthOf, monthFig, monthTo, monthNote, monthWhy, monthLow, monthHigh, ratesIn;
    private RateChart monthChart;
    /** What it shows: the month, the rate now and the currency's name. */
    private Trend.Month month;
    private double monthRate;
    /** The day of it being read (-1: now). */
    private int readDay = -1;
    private String monthName = "";
    /** The currencies' lines ({@link #rateRow}): their ground, the hairline over each, its name and its pencil. */
    private View[] rateLines = {}, rateHairs = {}, ratePencils = {};
    private EditText fee;
    // status
    private LinearLayout accessList, liveList;

    private final Handler ui = new Handler(Looper.getMainLooper());
    private int insetTop, insetBottom;
    private boolean typing;
    private int busy;

    private static final int REQ_ALL = 1;
    /** The room at a page's sides: 5.6% of the screen, from 16 to 24 dp, as in every Nova app. */
    private int side() { return Math.round(Math.max(dp(16), Math.min(dp(24), getResources().getDisplayMetrics().widthPixels * 0.056f))); }
    /** What each page's picture ends behind: its switch, or its main button. */
    private final View[] seams = new View[TABS.length];

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        if (b != null) tab = Math.max(0, Math.min(TABS.length - 1, b.getInt("tab", CLOCKS)));
        edgeToEdge();

        // The room: the stage behind, the pages over it, both in a frame of their own so the tab bar can show them
        // blurred (BackdropFrame, GlassBar)
        room = new FrameLayout(this);
        behind = new BackdropFrame(this);
        room.addView(behind, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        stage = new StageView(this);
        behind.addView(stage, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        for (int i = 0; i < TABS.length; i++) {
            ScrollView sv = new ScrollView(this);
            sv.setBackgroundColor(0);
            sv.setFillViewport(true);
            sv.setVerticalScrollBarEnabled(false);
            LinearLayout col = vbox();
            sv.addView(col, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            sv.setOnScrollChangeListener((v, l, t, ol, ot) -> scrolled((ScrollView) v));
            behind.addView(sv, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
            pages[i] = sv;
            cols[i] = col;
        }

        buildClocks(cols[CLOCKS]);
        buildRates(cols[RATES]);
        buildWidgets(cols[WIDGETS]);
        buildStatus(cols[STATUS]);

        // once the page is scrolled, what goes up under the clock melts into the dark
        View topShade = new View(this);
        room.addView(topShade, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(24), Gravity.TOP));
        melt = new Melt(behind, topShade);
        bottomFade = new View(this);
        bottomFade.setBackground(new GradientDrawable(GradientDrawable.Orientation.BOTTOM_TOP, new int[]{Theme.BG, Theme.BG & 0xFFFFFF}));
        room.addView(bottomFade, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(150), Gravity.BOTTOM));

        // ---- the tab bar, with a light along its top that glides to the chosen tab ----
        dock = new GlassBar(this, behind, 0, true);
        dock.setOrientation(LinearLayout.HORIZONTAL);
        dock.setGravity(Gravity.CENTER_VERTICAL);
        for (int i = 0; i < TABS.length; i++) {
            final int t = i;
            LinearLayout item = vbox();
            item.setGravity(Gravity.CENTER_HORIZONTAL);
            item.setPadding(0, 0, 0, 0);
            ImageView icon = new ImageView(this);
            tabIcon[i] = icon;
            item.addView(icon, new LinearLayout.LayoutParams(dp(22), dp(22)));
            TextView word = text(Say.s(TABS[i]).toUpperCase(Locale.getDefault()), 11 / Theme.FONT_SCALE, Theme.uiMedium(this), Theme.OFF);
            word.setLetterSpacing(0.06f);
            ((Theme.Ruled) word).lines(1.4f); // room for a J's tail: its line is 15, 4 under the icon, as 11 at 6 would stand
            word.setTextSize(11 / Theme.FONT_SCALE);
            word.setPadding(0, dp(4), 0, 0);
            word.setGravity(Gravity.CENTER_HORIZONTAL);
            tabWord[i] = word;
            item.addView(word);
            item.setClickable(true);
            item.setContentDescription(Say.s(TABS[i]));
            item.setOnClickListener(v -> {
                Theme.feel(v, Theme.TAP);
                selectTab(t, true);
            });
            dock.addView(item, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        }
        room.addView(dock, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM));

        room.setOnApplyWindowInsetsListener((v, in) -> {
            int top, bottom, ime = 0;
            if (Build.VERSION.SDK_INT >= 30) {
                android.graphics.Insets bars = in.getInsets(WindowInsets.Type.systemBars());
                top = bars.top;
                bottom = bars.bottom;
                ime = in.getInsets(WindowInsets.Type.ime()).bottom;
            } else {
                top = in.getSystemWindowInsetTop();
                bottom = in.getSystemWindowInsetBottom();
                if (bottom > dp(120)) { // the keyboard (adjustResize puts it in the bottom inset)
                    ime = bottom;
                    bottom = in.getStableInsetBottom();
                }
            }
            applyInsets(top, bottom, ime);
            return in;
        });
        applyInsets(0, 0, 0);

        setContentView(room);
        selectTab(tab, false);
        updatePermissionCards();
        updateStatus();

        Store.forgetLocation(this); // 2.51: the app no longer uses where you are; what it saved goes

        // First launch: ask for everything the widgets need in one go.
        if (!Store.sp(this).getBoolean("permAsked", false)) {
            Store.sp(this).edit().putBoolean("permAsked", true).apply();
            List<String> need = new ArrayList<>();
            if (!CalendarData.allowed(this)) need.add(Manifest.permission.READ_CALENDAR);
            if (!need.isEmpty()) requestPermissions(need.toArray(new String[0]), REQ_ALL);
            else askBackground();
        } else {
            askBackground(); // installs from before this was asked get asked once too
        }
    }

    /** The pages run under the status bar and the tab bar under the navigation bar, as in the references. */
    private void edgeToEdge() {
        Window w = getWindow();
        w.setStatusBarColor(0);
        w.setNavigationBarColor(0);
        if (Build.VERSION.SDK_INT >= 29) {
            w.setStatusBarContrastEnforced(false);
            w.setNavigationBarContrastEnforced(false);
        }
        if (Build.VERSION.SDK_INT >= 30) {
            w.setDecorFitsSystemWindows(false);
        } else {
            w.getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                    | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN);
        }
        w.setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
    }

    /** Room for the status bar ({@code top}), the navigation bar ({@code bottom}) and the keyboard ({@code ime}). */
    private void applyInsets(int top, int bottom, int ime) {
        insetTop = top;
        insetBottom = bottom;
        typing = ime > 0;
        int dockH = dp(72) + bottom; // 72, the icon (22), its word (11) and 6 between them in the middle
        dock.setPadding(0, dp(16.5f), 0, dp(72) - dp(16.5f) - dp(22) - dp(4) - dp(15) + bottom);
        int below = typing ? ime + dp(24) : dockH + dp(40);
        for (LinearLayout col : cols) col.setPadding(side(), top + dp(8), side(), below);
        melt.under(top);
        ViewGroup.LayoutParams fp = bottomFade.getLayoutParams();
        fp.height = dp(40);
        ((FrameLayout.LayoutParams) fp).bottomMargin = dockH;
        bottomFade.setLayoutParams(fp);
        int show = typing ? View.GONE : View.VISIBLE;
        dock.setVisibility(show);
        bottomFade.setVisibility(show);
        if (typing) revealFocus();
    }

    /** With the keyboard up, the field being typed in is scrolled into sight. */
    private void revealFocus() {
        final View f = getCurrentFocus();
        if (f == null) return;
        final ScrollView sv = pages[tab];
        sv.post(() -> {
            android.graphics.Rect r = new android.graphics.Rect();
            f.getDrawingRect(r);
            sv.offsetDescendantRectToMyCoords(f, r);
            int visible = sv.getHeight() - cols[tab].getPaddingBottom();
            if (r.bottom - sv.getScrollY() > visible) sv.smoothScrollTo(0, r.bottom - visible + dp(24));
        });
    }

    /**
     * Opens tab {@code t}: its icon and name turn ink and Bold; when {@code animate}, a light glides along the tab
     * bar's line from the old tab to the new one (900 ms) and the page rises into place (28 dp, 520 ms).
     */
    private void selectTab(int t, boolean animate) {
        boolean same = t == tab && animate;
        if (animate && !same) dock.glide(tab, t, TABS.length);
        tab = t;
        for (int i = 0; i < TABS.length; i++) {
            boolean on = i == t;
            pages[i].setVisibility(on ? View.VISIBLE : View.GONE);
            tabIcon[i].setImageDrawable(new Glyph(TAB_GLYPHS[i], on ? Theme.ON : Theme.OFF, on, on ? 2f : 1.5f));
            tabWord[i].setTextColor(on ? Theme.ON : Theme.OFF);
            tabWord[i].setTypeface(on ? Theme.uiDemi(this) : Theme.uiMedium(this)); // the open tab is Demibold
        }
        stage.follow(pages[t], seams[t]);
        scrolled(pages[t]);
        if (same) {
            pages[t].smoothScrollTo(0, 0); // the open tab tapped again: back to its top
        } else if (animate) {
            pages[t].setAlpha(0f);
            pages[t].setTranslationY(dp(28));
            pages[t].animate().alpha(1f).translationY(0).setDuration(520).setInterpolator(Theme.ease()).start();
        }
        if (t == RATES && !same) fillMonth(RateChart.PAGE);
        if (t == CLOCKS && !same) rollClocks();
    }

    /** The picture follows the page, and the clock keeps its ground once words pass under it. */
    private void scrolled(ScrollView page) {
        stage.invalidate();
        melt.scrolled(page.getScrollY());
    }

    @Override
    public boolean dispatchTouchEvent(android.view.MotionEvent ev) {
        // when the finger touched: every animation it starts has ended 1.2 s after it (Theme.SETTLED)
        if (ev.getActionMasked() == android.view.MotionEvent.ACTION_DOWN) Theme.touchedAt = ev.getEventTime();
        return super.dispatchTouchEvent(ev);
    }

    @Override
    protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        out.putInt("tab", tab);
    }

    @Override
    @SuppressWarnings("deprecation")
    public void onBackPressed() {
        if (tab != CLOCKS) selectTab(CLOCKS, true);
        else super.onBackPressed();
    }

    // ------------------------------------------------------------------ pages

    /** Clocks: how many the widget shows, the cities as tiles, the first on the navy light (tap one to change it), and how their skies move. */
    private void buildClocks(LinearLayout col) {
        mainClock = vbox();
        col.addView(mainClock, matchWrap(0));
        int at = 0;
        String[] counts = new String[ClockView.COUNTS.length];
        for (int k = 0; k < counts.length; k++) {
            counts[k] = String.valueOf(ClockView.COUNTS[k]);
            if (ClockView.COUNTS[k] == Store.clockCount(this)) at = k;
        }
        Segmented count = new Segmented(this, counts, (int[]) null, at, k -> {
            Store.setClockCount(this, ClockView.COUNTS[k]);
            fillClockTiles();
            refreshNow(Say.s("Updating…"));
        });
        seams[CLOCKS] = lead(col, count.named(Say.s("Clocks")));
        cityGrid = vbox();
        col.addView(cityGrid, matchWrap(16));
        fillClockTiles();
        hint(col, Say.s("Tap a city to choose another."));

        section(col, Say.s("Sky motion"));
        Segmented skies = new Segmented(this, new String[]{Say.s("Animated"), Say.s("Still")}, new int[]{Glyph.SPARKLE, Glyph.IMAGE},
                Store.animateSkies(this) ? 0 : 1, i -> {
                    Store.setAnimateSkies(this, i == 0);
                    redrawWidgets(WidgetProvider::updateAll);
                });
        add(col, skies);
        hint(col, Say.s("Animated moves the stars, clouds and trees while the screen is on. It needs a small notification and a little more battery."));
    }

    /** Rates: how many rows the widget shows, the currencies (tap one for its month, {@link #buildMonth}; its pencil changes it), what they convert to, the bank's fee. */
    private void buildRates(LinearLayout col) {
        buildMonth(col);
        Segmented count = new Segmented(this, new String[]{"1", "2", "3", "4", "5", "6"}, (int[]) null, Store.count(this) - 1, i -> {
            Store.setCount(this, i + 1);
            fillRates();
            refreshNow(Say.s("Updating rates…"));
        });
        seams[RATES] = lead(col, count.named(Say.s("Rows")));
        section(col, Say.s("Your currencies"));
        TextView title = (TextView) col.getChildAt(col.getChildCount() - 1);
        col.removeView(title);
        LinearLayout both = hbox(); // the title, and opposite it what the rates are in
        both.addView(title, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        ratesIn = text("", 16 / Theme.FONT_SCALE, Theme.uiBook(this), Theme.TEXT_SOFT); // a state beside its title, as Nova's
        ratesIn.setSingleLine(true);
        ratesIn.setPadding(dp(12), 0, 0, dp(9)); // on the title's own line
        LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rp.gravity = Gravity.BOTTOM;
        both.addView(ratesIn, rp);
        col.addView(both, matchWrap(0));
        ratesList = listCard(col);
        section(col, Say.s("Convert to"));
        toList = listCard(col);
        section(col, Say.s("Visa fee"));
        LinearLayout feeCard = listCard(col);
        LinearLayout row = listRow(feeCard, true);
        LinearLayout words = vbox();
        words.addView(text(Say.s("Your bank's fee"), 16 / Theme.FONT_SCALE, Theme.uiBook(this), Theme.TEXT));
        TextView d = text(Say.s("Added to Visa's rate, as on your statement"), 14 / Theme.FONT_SCALE, Theme.uiBook(this), Theme.TEXT_SOFT);
        d.setPadding(0, dp(4), 0, 0);
        words.addView(d);
        row.addView(words, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        fee = input(Store.feeText(this), InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL, true, "0");
        fee.setGravity(Gravity.END | Gravity.CENTER_VERTICAL);
        fee.setHorizontallyScrolling(false); // a short number, set against the right edge without scrolling
        fee.setMaxLines(1);
        fee.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void afterTextChanged(Editable s) {
                ui.removeCallbacks(saveFee);
                ui.postDelayed(saveFee, 900);
            }
        });
        LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(dp(78), ViewGroup.LayoutParams.WRAP_CONTENT);
        bp.leftMargin = dp(12);
        row.addView(fee, bp);
        TextView pct = text("%", 16 / Theme.FONT_SCALE, Theme.uiBook(this), Theme.MUTED);
        pct.setPadding(dp(8), 0, 0, 0);
        row.addView(pct);
        fillRates();
    }

    /**
     * The month (3.7): the picked currency's rate on the sand light, low (3.9: how it moved is beside it), over its last
     * 30 days as a line, with the lowest and the highest under it. A touch on the line reads that day on top.
     */
    private void buildMonth(LinearLayout col) {
        monthCard = listCard(col);
        monthHead = vbox();
        monthHead.setPadding(dp(16), dp(16), dp(16), 0); // the figure's own line leaves room over and under it
        monthOf = text("", 14 / Theme.FONT_SCALE, Theme.uiBook(this), Theme.MUTED);
        monthOf.setSingleLine(true);
        monthOf.setEllipsize(android.text.TextUtils.TruncateAt.END);
        monthOf.setIncludeFontPadding(false);
        monthHead.addView(monthOf);
        LinearLayout figure = hbox();
        monthFig = chrome("", 22 / Theme.FONT_SCALE);
        monthFig.setMaxLines(1);
        figure.addView(monthFig);
        monthTo = text("", 14 / Theme.FONT_SCALE, Theme.uiBook(this), Theme.TEXT_SOFT);
        monthTo.setPadding(dp(8), 0, dp(12), 0);
        monthTo.setIncludeFontPadding(false);
        figure.addView(monthTo);
        ((Theme.Ruled) monthFig).rolling().after(monthTo);
        monthNote = text("", 14 / Theme.FONT_SCALE, Theme.uiBook(this), Theme.TEXT_SOFT);
        monthNote.setIncludeFontPadding(false);
        monthNote.setSingleLine(true);
        monthNote.setGravity(Gravity.END);
        figure.addView(monthNote, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        monthHead.addView(figure, matchWrap(4));
        monthWhy = text("", 14 / Theme.FONT_SCALE, Theme.uiBook(this), Theme.TEXT_SOFT);
        monthWhy.setPadding(0, 0, 0, dp(5));
        monthHead.addView(monthWhy, matchWrap(0));
        monthHead.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> {
            if (r - l != or - ol) v.post(this::noteMonth);
        });
        monthCard.addView(monthHead, matchWrap(0));

        monthChart = new RateChart(this);
        monthChart.covered = () -> dock.getHeight();
        monthChart.read(this::sayMonth);
        LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(132));
        cp.setMargins(dp(16), dp(12), dp(16), dp(16));
        monthCard.addView(monthChart, cp);

        lowHigh = vbox();
        View line = new View(this);
        line.setBackgroundColor(Theme.hairline());
        lowHigh.addView(line, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Math.max(1, dp(1))));
        LinearLayout two = hbox();
        monthLow = readout(two, Say.s("Lowest"));
        View between = new View(this);
        between.setBackgroundColor(Theme.hairline());
        two.addView(between, new LinearLayout.LayoutParams(Math.max(1, dp(1)), ViewGroup.LayoutParams.MATCH_PARENT));
        monthHigh = readout(two, Say.s("Highest"));
        lowHigh.addView(two, matchWrap(0));
        monthCard.addView(lowHigh, matchWrap(0));
    }

    /** A label over its figure, half a card wide. */
    private TextView readout(LinearLayout two, String label) {
        LinearLayout cell = vbox();
        cell.setPadding(dp(16), dp(12), dp(16), dp(12));
        TextView l = text(label, 14 / Theme.FONT_SCALE, Theme.uiBook(this), Theme.MUTED);
        cell.addView(l);
        TextView v = chrome("", 16 / Theme.FONT_SCALE);
        v.setTypeface(Theme.uiBook(this)); // read, as a row's value: only a main figure (22 and up) is Medium
        cell.addView(v, matchWrap(4));
        two.addView(cell, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        return v;
    }

    /** The month's card for the currency picked; {@code times} ({@link RateChart}) as it comes in, null when it only changes. */
    private void fillMonth(long[] times) {
        String to = Store.to(this).trim().toUpperCase(Locale.ROOT);
        int at = pickedRate();
        String code = Store.from(this, at).trim().toUpperCase(Locale.ROOT);
        double rate = Store.rate(this, code, to);
        Trend.Month m = code.equals(to) ? null
                : Trend.month(Store.hist(this, to), code, rate, java.time.LocalDate.now(java.time.ZoneOffset.UTC));
        if (Double.isNaN(rate) && m != null) rate = m.last();
        String name = currencyName(code);
        month = m;
        monthRate = rate;
        monthName = name.isEmpty() ? code : name;
        monthTo.setText(to);
        monthWhy.setVisibility(m == null ? View.VISIBLE : View.GONE);
        monthWhy.setText(m != null ? "" : code.equals(to) ? Say.s("What your rates convert to")
                : Say.s("Its last 30 days show here after a refresh"));
        String had = monthFig.getText().toString();
        readDay = -1;
        nameMonth();
        rollMonth(monthFig, had, rate, times);
        noteMonth();
        monthChart.show(m);
        lowHigh.setVisibility(m == null ? View.GONE : View.VISIBLE);
        if (m == null) return;
        rollMonth(monthLow, monthLow.getText().toString(), m.low, times);
        rollMonth(monthHigh, monthHigh.getText().toString(), m.high, times);
        monthChart.setContentDescription(Say.s("%s in %s over the last %d days: from %s to %s", code, to, m.span(),
                Util.fmtRate(m.rates[0]), Util.fmtRate(m.last())));
        if (times != null) monthChart.play(times);
    }

    /** A figure of the month's card: in from nothing with the page, else from the one it shows; it lands with the chart. */
    private static void rollMonth(TextView t, String was, double v, long[] times) {
        String to = Util.fmtRate(v);
        boolean page = times == RateChart.PAGE;
        if (page) was = "";
        boolean up = was.isEmpty() || !(v < Util.parseNum(was));
        if (times == null) Count.to(t, to, up);
        else Count.in(t, was, to, up, page ? 300 : 100, times[1]);
    }

    /** Which of your currencies the month is of. */
    private int pickedRate() {
        return Math.max(0, Math.min(Store.count(this) - 1, Store.sp(this).getInt("monthRow", 0)));
    }

    /** The month's head: the rate now, or on day {@code i} of the month while that one is read (-1: now). */
    private void sayMonth(int i) {
        int was = readDay;
        readDay = i;
        nameMonth();
        double v = i < 0 || month == null ? monthRate : month.rates[i];
        // under the finger it's the day's at once; let go, it rolls back to today's
        if (i >= 0 || was < 0 || month == null) Count.set(monthFig, Util.fmtRate(v));
        else Count.to(monthFig, Util.fmtRate(v), v >= month.rates[was]);
        noteMonth();
    }

    /** What the figure is of: the currency, and the day read. */
    private void nameMonth() {
        monthOf.setText("1 " + monthName + (readDay < 0 || month == null ? "" : " \u00B7 " + Say.date(month.days[readDay], "d MMM")));
    }

    /** Beside the figure, how it moved over the month, or how the day read is beside today; in short where it's tight. */
    private void noteMonth() {
        if (month == null) {
            monthNote.setText("");
            return;
        }
        if (readDay >= 0) {
            monthNote.setText(month.beside(readDay));
            return;
        }
        float room = monthHead.getWidth() - dp(32) - monthFig.getPaint().measureText(Util.fmtRate(monthRate))
                - monthTo.getPaint().measureText(monthTo.getText().toString()) - dp(22);
        String all = month.words();
        monthNote.setText(monthHead.getWidth() > 0 && monthNote.getPaint().measureText(all) > room ? month.brief() : all);
        monthNote.setContentDescription(all);
    }

    private static String currencyName(String code) {
        try {
            return Say.cap(Currency.getInstance(code).getDisplayName(Say.names()));
        } catch (Exception e) {
            return "";
        }
    }

    /** The bank's fee, kept a moment after it's typed (the widgets show it from the next refresh). */
    private final Runnable saveFee = () -> {
        String in = Util.cleanNum(fee.getText().toString());
        if (!Double.isNaN(Util.parseNum(in)) && !in.equals(Store.feeText(this))) {
            Store.sp(this).edit().putString("feeTxt", in).apply();
            WidgetProvider.updateAll(getApplicationContext());
        }
    };

    /** The currency rows and the one they convert to, each a line in its card. */
    private void fillRates() {
        ratesList.removeAllViews();
        String to = Store.to(this);
        int n = Store.count(this);
        rateLines = new View[n];
        rateHairs = new View[n];
        ratePencils = new View[n];
        org.json.JSONObject hist = Store.hist(this, to);
        java.time.LocalDate today = java.time.LocalDate.now(java.time.ZoneOffset.UTC);
        for (int i = 0; i < n; i++) {
            final int idx = i;
            String code = Store.from(this, i);
            double market = Store.rate(this, code.trim().toUpperCase(Locale.ROOT), to.trim().toUpperCase(Locale.ROOT));
            Trend.Month m = code.trim().equalsIgnoreCase(to.trim()) ? null : Trend.month(hist, code, market, today);
            rateRow(i, code, Double.isNaN(market) ? "--" : rateText(market), m,
                    v -> pickCurrency(Say.s("Currency %d", idx + 1), c -> {
                        Store.sp(this).edit().putString("fx" + idx, c).apply();
                        fillRates();
                        refreshNow(Say.s("Updating rates…"));
                    }));
        }
        ratesIn.setText(Say.s("in %s", to.trim().toUpperCase(Locale.ROOT)));
        markRates(false);
        toList.removeAllViews();
        currencyRow(toList, true, to, v -> pickCurrency(Say.s("Convert to"), c -> {
            Store.sp(this).edit().putString("to", c).apply();
            fillRates();
            refreshNow(Say.s("Updating rates…"));
        }));
        fillMonth(null);
    }

    /**
     * One of your currencies on one line (3.9): its flag, code and name, what it's worth and how much that changed over
     * the month (down in sage, up in a warm clay, as the widget's arrows). Tap it for its month; the pencil of the one picked
     * ({@code change}) puts another in its place.
     */
    private void rateRow(int i, String code, String value, Trend.Month m, View.OnClickListener change) {
        String c = code == null ? "" : code.trim().toUpperCase(Locale.ROOT);
        View line = new View(this);
        line.setBackgroundColor(Theme.hairline());
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Math.max(1, dp(1)));
        lp.leftMargin = lp.rightMargin = dp(16);
        lp.bottomMargin = -Math.max(1, dp(1)); // over the line's ground, so hiding it moves nothing
        ratesList.addView(line, lp);
        LinearLayout row = hbox();
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setMinimumHeight(dp(56));
        row.setPadding(dp(16), 0, 0, 0);
        row.setBackground(new android.graphics.drawable.ColorDrawable(0));
        ImageView flag = new ImageView(this);
        flag.setImageBitmap(CurrencyView.flagOrLabel(this, Util.countryOfCurrency(c), c));
        LinearLayout.LayoutParams fp = new LinearLayout.LayoutParams(dp(22), dp(22));
        fp.rightMargin = dp(12);
        row.addView(flag, fp);
        TextView of = text(c, 16 / Theme.FONT_SCALE, Theme.uiBook(this), Theme.TEXT);
        of.setMinWidth(dp(36));
        of.setSingleLine(true);
        row.addView(of);
        TextView n = text(currencyName(c), 14 / Theme.FONT_SCALE, Theme.uiBook(this), Theme.TEXT_SOFT);
        n.setSingleLine(true);
        n.setEllipsize(android.text.TextUtils.TruncateAt.END);
        n.setPadding(dp(10), 0, dp(10), 0);
        row.addView(n, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView v = chrome(value, 16 / Theme.FONT_SCALE);
        v.setTypeface(Theme.uiBook(this)); // a row's value is regular, as its name; only a sum is medium
        v.setLetterSpacing(0);
        v.setSingleLine(true);
        row.addView(v);
        int way = m == null ? 0 : Integer.signum(m.tenths());
        TextView moved = text(m == null ? "" : m.signed(), 14 / Theme.FONT_SCALE, Theme.uiBook(this), way < 0 ? Theme.SAGE : way > 0 ? Theme.WARM : Theme.MUTED);
        moved.setGravity(Gravity.END);
        moved.setSingleLine(true);
        moved.setMinWidth(dp(50));
        if (m != null) moved.setContentDescription(m.words());
        row.addView(moved);
        ImageView pencil = new ImageView(this);
        pencil.setImageDrawable(new Glyph(Glyph.PENCIL, Theme.TEXT, false, 1.5f));
        pencil.setPadding(dp(12), dp(20), dp(16), dp(20)); // 16
        pencil.setContentDescription(Say.s("Change %s", c));
        pencil.setOnClickListener(change);
        row.addView(pencil, new LinearLayout.LayoutParams(dp(44), dp(56)));
        row.setOnClickListener(x -> {
            if (i == pickedRate()) return;
            Store.sp(this).edit().putInt("monthRow", i).apply();
            Theme.feel(x, Theme.SWITCH);
            markRates(true);
            fillMonth(RateChart.SECTION);
        });
        ratesList.addView(row, matchWrap(0));
        rateLines[i] = row;
        rateHairs[i] = line;
        ratePencils[i] = pencil;
    }

    /** The picked currency's line on the switch's lighter ground, fading over when it changes; only it has its pencil. */
    private void markRates(boolean fade) {
        int at = pickedRate();
        for (int i = 0; i < rateLines.length; i++) {
            boolean on = i == at;
            rateLines[i].setSelected(on);
            ratePencils[i].setVisibility(on ? View.VISIBLE : View.INVISIBLE);
            rateHairs[i].setVisibility(i == 0 || on || i - 1 == at ? View.INVISIBLE : View.VISIBLE);
            android.graphics.drawable.ColorDrawable g = (android.graphics.drawable.ColorDrawable) rateLines[i].getBackground();
            int to = on ? Segmented.CHOSEN : Segmented.CHOSEN & 0xFFFFFF;
            if (fade) android.animation.ObjectAnimator.ofArgb(g, "color", g.getColor() == 0 ? to & 0xFFFFFF : g.getColor(), to)
                    .setDuration(Segmented.FILL).start();
            else g.setColor(to);
        }
    }

    /** The currency they convert to, as a line: its flag, code and name, and a chevron. */
    private void currencyRow(LinearLayout card, boolean first, String code, View.OnClickListener l) {
        String c = code == null ? "" : code.trim().toUpperCase(Locale.ROOT);
        LinearLayout row = listRow(card, first);
        ImageView flag = new ImageView(this);
        flag.setImageBitmap(CurrencyView.flagOrLabel(this, Util.countryOfCurrency(c), c));
        LinearLayout.LayoutParams fp = new LinearLayout.LayoutParams(dp(22), dp(22));
        fp.rightMargin = dp(12);
        row.addView(flag, fp);
        LinearLayout words = vbox();
        words.addView(text(c, 16 / Theme.FONT_SCALE, Theme.uiBook(this), Theme.TEXT));
        TextView n = text(currencyName(c), 14 / Theme.FONT_SCALE, Theme.uiBook(this), Theme.TEXT_SOFT);
        n.setSingleLine(true);
        n.setEllipsize(android.text.TextUtils.TruncateAt.END);
        n.setPadding(0, dp(4), 0, 0);
        words.addView(n);
        row.addView(words, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        row.addView(chevron(), new LinearLayout.LayoutParams(dp(16), dp(16)));
        row.setClickable(true);
        row.setOnClickListener(l);
    }

    /** Widgets: a tile for each (tap to add it to the home screen), and how the SBB clock moves. */
    private void buildWidgets(LinearLayout col) {
        Object[][] all = {
                {Say.s("Clocks"), Say.s("Your cities' skies"), Glyph.GLOBE, ClockWidgetProvider.class},
                {Say.s("Rates"), Say.s("Market and Visa"), Glyph.RATES, WidgetProvider.class},
                {Say.s("SBB clock"), Say.s("Swiss railway"), Glyph.CLOCK, SbbWidgetProvider.class},
                {Say.s("Calendar"), Say.s("Week and events"), Glyph.CALENDAR, CalendarWidgetProvider.class},
                {Say.s("Sound"), Say.s("Music in lights"), Glyph.LEVELS, SoundWidgetProvider.class},
                {Say.s("Music"), Say.s("Play and skip"), Glyph.NOTE, PlayerWidgetProvider.class}};
        LinearLayout row = null;
        for (int i = 0; i < all.length; i++) {
            final Class<?> provider = (Class<?>) all[i][3];
            if (i % 2 == 0) {
                row = hbox();
                col.addView(row, matchWrap(i == 0 ? 0 : 12));
                if (i == 2) seams[WIDGETS] = row;
            }
            LinearLayout t = tile(false);
            t.setGravity(Gravity.START);
            t.setPadding(dp(16), dp(16), dp(16), dp(16));
            LinearLayout top = hbox();
            FrameLayout disc = new FrameLayout(this);
            disc.setBackground(Theme.disc(this));
            ImageView g = new ImageView(this);
            g.setImageDrawable(new Glyph((Integer) all[i][2], Theme.TEXT, false, 1.5f));
            disc.addView(g, new FrameLayout.LayoutParams(dp(16), dp(16), Gravity.CENTER));
            top.addView(disc, new LinearLayout.LayoutParams(dp(40), dp(40)));
            top.addView(new View(this), new LinearLayout.LayoutParams(0, 1, 1f));
            ImageView plus = new ImageView(this);
            plus.setImageDrawable(new Glyph(Glyph.PLUS, Theme.OFF, false, 1.5f));
            top.addView(plus, new LinearLayout.LayoutParams(dp(16), dp(16)));
            t.addView(top, matchWrap(0));
            t.addView(new View(this), new LinearLayout.LayoutParams(1, dp(12), 1f)); // a short gap; a taller neighbour's room goes here
            TextView name = text((String) all[i][0], 16 / Theme.FONT_SCALE, Theme.uiBook(this), Theme.TEXT);
            t.addView(name);
            TextView d = text((String) all[i][1], 14 / Theme.FONT_SCALE, Theme.uiBook(this), Theme.TEXT_SOFT);
            d.setPadding(0, dp(4), 0, 0);
            t.addView(d);
            t.setClickable(true);
            t.setOnClickListener(v -> {
                Theme.feel(v, Theme.TAP);
                pin(provider);
            });
            // as tall as what's in it (3.2; 150 dp until then), and as tall as the other in its row
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f);
            lp.leftMargin = i % 2 == 0 ? 0 : dp(12);
            row.addView(t, lp);
        }

        section(col, Say.s("SBB clock motion"));
        int mode = 0;
        for (int i = 0; i < 3; i++) if (MODES[i].equals(Store.sbbMode(this))) mode = i;
        Segmented modes = new Segmented(this, new String[]{Say.s("Smooth"), Say.s("Second"), Say.s("Minute")},
                new int[]{Glyph.WAVE, Glyph.STOPWATCH, Glyph.CLOCK}, mode, i -> {
                    Store.sp(this).edit().putString("sbbMode", MODES[i]).apply();
                    redrawWidgets(SbbWidgetProvider::updateAll);
                });
        add(col, modes);
        hint(col, Say.s("Smooth runs like the real clock, Second moves once a second, and Minute once a minute, with no notification."));
    }

    /** Status: what the widgets are allowed to use, and how the live data is doing. */
    private void buildStatus(LinearLayout col) {
        LinearLayout last = listCard(col); // when everything last came in, and the button that asks again
        last.setPadding(dp(16), dp(16), dp(16), dp(16));
        TextView l = text(Say.s("Last refresh"), 14 / Theme.FONT_SCALE, Theme.uiBook(this), Theme.MUTED);
        last.addView(l);
        LinearLayout line = hbox();
        lastWhen = chrome("", 22 / Theme.FONT_SCALE);
        ((Theme.Ruled) lastWhen).lines(1.25f); // words, whose tails need room
        lastWhen.setTextSize(22 / Theme.FONT_SCALE);
        line.addView(lastWhen, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        lastFrom = text("", 14 / Theme.FONT_SCALE, Theme.uiBook(this), Theme.TEXT_SOFT);
        line.addView(lastFrom);
        last.addView(line, matchWrap(4));
        refreshWord = text(Say.s("Refresh now"), 12 / Theme.FONT_SCALE, Theme.uiBold(this), Theme.TEXT);
        refreshWord.setAllCaps(true);
        refreshWord.setLetterSpacing(0.1f);
        refreshWord.setGravity(Gravity.CENTER);
        refreshWord.setBackground(Theme.pressable(Theme.button(this, true, false), Theme.button(this, true, true)));
        refreshWord.setClickable(true);
        refreshWord.setOnClickListener(v -> {
            Theme.feel(v, Theme.TAP);
            save();
        });
        LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(44));
        rp.topMargin = dp(16);
        col.addView(refreshWord, rp);
        seams[STATUS] = refreshWord;
        section(col, Say.s("Access"));
        accessList = listCard(col);
        section(col, Say.s("Live data"));
        liveList = listCard(col);
        hint(col, Say.s("Clocks update every minute, rates and weather about every 30. Moving pictures need a small notification."));
        hint(col, Say.s("Maps © OpenStreetMap contributors, Overture Maps (ODbL). Landmarks: alexwohlbruck/landmarks (CC0). Eiffel Tower after Florian Cassayre (MIT). Boats: Kenney (CC0). Terrain: Mapzen. Helicopter by pranav27, Sketchfab (CC BY 4.0), simplified."));
    }

    // ------------------------------------------------------------------ lifecycle

    /** Once, right after the other permissions: let the clocks run in the background (battery optimisation off). */
    private void askBackground() {
        if (Store.sp(this).getBoolean("batAsked", false)) return;
        android.os.PowerManager pm = (android.os.PowerManager) getSystemService(Context.POWER_SERVICE);
        if (pm == null || pm.isIgnoringBatteryOptimizations(getPackageName())) return;
        Store.sp(this).edit().putBoolean("batAsked", true).apply();
        try {
            startActivity(new android.content.Intent(android.provider.Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                    android.net.Uri.parse("package:" + getPackageName())));
        } catch (Exception ignored) { }
    }

    @Override
    protected void onResume() {
        super.onResume();
        resumed = true;
        updatePermissionCards();
        Context app = getApplicationContext();
        CalendarWidgetProvider.updateAll(app);
        SoundWidgetProvider.refresh(app); // media access may have just been turned on
        SoundWidgetProvider.updateAll(app);
        PlayerWidgetProvider.updateAll(app);
        LiveService.ensure(app); // the app is in front, so Android lets the service start
        WidgetProvider.kick(app); // (re)start the per-minute clock alarms
        statusTicker.run();
        stage.setRunning(true);
    }

    @Override
    protected void onPause() {
        super.onPause();
        resumed = false;
        ui.removeCallbacks(statusTicker);
        stage.setRunning(false);
        if (fee != null) {
            ui.removeCallbacks(saveFee);
            saveFee.run();
        }
    }

    /** Keeps the pages current while the app is open: the clocks' times, the tiles, the live data. */
    private final Runnable statusTicker = new Runnable() {
        @Override
        public void run() {
            ui.removeCallbacks(this);
            updateStatus();
            updateClockTiles();
            ui.postDelayed(this, 5000);
        }
    };

    @Override
    public void onRequestPermissionsResult(int code, String[] perms, int[] results) {
        super.onRequestPermissionsResult(code, perms, results);
        updatePermissionCards();
        askBackground();
        Context app = getApplicationContext();
        CalendarWidgetProvider.updateAll(app);
        LiveService.ensure(app);
    }

    // ------------------------------------------------------------------ actions

    private void save() {
        if (fee != null) {
            SharedPreferences.Editor e = Store.sp(this).edit();
            String feeIn = Util.cleanNum(fee.getText().toString());
            if (!Double.isNaN(Util.parseNum(feeIn))) e.putString("feeTxt", feeIn);
            e.apply();
        }
        refreshNow(Say.s("Refreshing…"));
    }

    /**
     * Repaint every widget from the cache, then fetch fresh data in the background. {@code msg} shows on the pill
     * while it works (null: quietly).
     */
    /**
     * Redraws widgets ({@code which}, given the app's context) on {@link #WIDGET_DRAWS} and makes sure the live service
     * runs, once a switch's glint has played ({@link Theme#whenStill}): drawn on the main thread, the widgets' pictures
     * held the switch's motion up so its glint never showed.
     */
    private void redrawWidgets(java.util.function.Consumer<Context> which) {
        final Context app = getApplicationContext();
        Theme.whenStill(getWindow().getDecorView(), () -> {
            WIDGET_DRAWS.execute(() -> which.accept(app));
            LiveService.ensure(app);
        });
    }

    private void refreshNow(String msg) {
        final Context app = getApplicationContext();
        redrawWidgets(c -> {
            WidgetProvider.updateAll(c);
            SbbWidgetProvider.updateAll(c);
            CalendarWidgetProvider.updateAll(c);
        });
        if (msg != null) {
            busy++;
            if (refreshWord != null) refreshWord.setText(msg);
        }
        final boolean shown = msg != null;
        new Thread(() -> {
            Fetcher.refreshAll(app, true);
            WidgetProvider.updateAll(app);
            runOnUiThread(() -> {
                if (shown && --busy <= 0) {
                    busy = 0;
                    if (refreshWord != null) refreshWord.setText(Say.s("Refresh now"));
                }
                updateStatus();
                fillRates();
            });
            if (Fetcher.refreshHistory(app)) { // the history, after the rates
                WidgetProvider.updateAll(app);
                runOnUiThread(this::fillRates);
            }
        }).start();
    }

    private void updatePermissionCards() {
        accessList.removeAllViews();
        // no Location row since 2.51: nothing the app shows needs where you are (each clock is its own city)
        boolean cal = CalendarData.allowed(this);
        accessRow(true, Glyph.CALENDAR, Say.s("Calendar"), cal ? Say.s("The Calendar widget shows your next events")
                : Say.s("For the Calendar widget. Events never leave your phone"), cal,
                v -> requestPermissions(new String[]{Manifest.permission.READ_CALENDAR}, REQ_ALL));
        android.os.PowerManager pm = (android.os.PowerManager) getSystemService(Context.POWER_SERVICE);
        boolean bat = pm != null && pm.isIgnoringBatteryOptimizations(getPackageName());
        accessRow(false, Glyph.BATTERY, Say.s("Background"), bat ? Say.s("The clocks keep ticking every minute")
                : Say.s("Battery saving may pause the clocks"), bat, v -> {
            try {
                startActivity(new android.content.Intent(android.provider.Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                        android.net.Uri.parse("package:" + getPackageName())));
            } catch (Exception e) {
                startActivity(new android.content.Intent(android.provider.Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS));
            }
        });
        boolean use = ScreenUse.granted(this);
        accessRow(false, Glyph.BATTERY, Say.s("Screen use"), use ? Say.s("Animations stop while another app is in front")
                : Say.s("So the animations use no battery while another app is in front"), use, v -> {
            try {
                startActivity(new android.content.Intent(android.provider.Settings.ACTION_USAGE_ACCESS_SETTINGS,
                        android.net.Uri.parse("package:" + getPackageName())));
            } catch (Exception e) {
                try {
                    startActivity(new android.content.Intent(android.provider.Settings.ACTION_USAGE_ACCESS_SETTINGS));
                } catch (Exception ignored) { }
            }
        });
        boolean media = NowPlaying.hasAccess(this);
        accessRow(false, Glyph.NOTE, Say.s("Media"), media ? Say.s("Sound and Music see what's playing in any app")
                : Say.s("For Sound and Music to see what's playing. No notifications are read"), media, v -> openMediaAccess());
        boolean levels = checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED;
        String heard = Store.sp(this).getString("soundStatus", "");
        String levelsText;
        if (!levels) {
            levelsText = Say.s("So the lights follow the real sound (the phone's own, never the microphone)");
        } else if ("FOLLOWING".equals(heard)) {
            levelsText = Say.s("The lights follow the real sound");
        } else if ("PHONE_SILENT".equals(heard) || "UNAVAILABLE".equals(heard)) {
            levelsText = Say.s("This phone keeps its sound to itself, so the lights move on their own");
        } else {
            levelsText = Say.s("The lights follow the sound once something plays");
        }
        accessRow(false, Glyph.LEVELS, Say.s("Sound levels"), levelsText, levels,
                v -> requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, REQ_ALL));
    }

    /** An access line: its icon, name and what it's for; on the right a check when it's allowed, or an Allow pill on the ground. */
    private void accessRow(boolean first, int glyph, String name, String detail, boolean ok, View.OnClickListener allow) {
        LinearLayout row = listRow(accessList, first);
        ImageView g = new ImageView(this);
        g.setImageDrawable(new Glyph(glyph, ok ? Theme.TEXT_SOFT : Theme.WARM, false, 1.5f));
        LinearLayout.LayoutParams gp = new LinearLayout.LayoutParams(dp(22), dp(22));
        gp.rightMargin = dp(12);
        row.addView(g, gp);
        LinearLayout words = vbox();
        words.addView(text(name, 16 / Theme.FONT_SCALE, Theme.uiBook(this), Theme.TEXT));
        TextView d = text(detail, 14 / Theme.FONT_SCALE, Theme.uiBook(this), Theme.TEXT_SOFT);
        d.setPadding(0, dp(4), 0, 0);
        words.addView(d);
        row.addView(words, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        if (ok) {
            ImageView check = new ImageView(this);
            check.setImageDrawable(new Glyph(Glyph.CHECK, Theme.GREEN, false, 2f));
            LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(dp(18), dp(18));
            cp.leftMargin = dp(12);
            row.addView(check, cp);
        } else {
            TextView b = text(Say.s("ALLOW"), 12 / Theme.FONT_SCALE, Theme.uiBold(this), Theme.TEXT);
            b.setLetterSpacing(0.1f);
            b.setGravity(Gravity.CENTER);
            b.setMinHeight(dp(44));
            b.setPadding(dp(18), 0, dp(18), 0);
            b.setBackground(Theme.pressable(Theme.button(this, false, false), Theme.button(this, false, true)));
            b.setClickable(true);
            b.setOnClickListener(v -> {
                Theme.feel(v, Theme.TAP);
                allow.onClick(v);
            });
            LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT);
            bp.leftMargin = dp(12);
            row.addView(b, bp);
        }
    }

    /** Notification access, which is how Android lets an app see other apps' media. */
    private void openMediaAccess() {
        android.content.Intent i;
        if (Build.VERSION.SDK_INT >= 30) {
            i = new android.content.Intent(android.provider.Settings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS)
                    .putExtra(android.provider.Settings.EXTRA_NOTIFICATION_LISTENER_COMPONENT_NAME,
                            new ComponentName(this, MediaListener.class).flattenToString());
        } else {
            i = new android.content.Intent(android.provider.Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS);
        }
        try {
            startActivity(i);
        } catch (Exception e) {
            startActivity(new android.content.Intent(android.provider.Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS));
        }
    }

    /** The live data lines, and Home's big rate and tiles. */
    private void updateStatus() {
        liveList.removeAllViews();
        long t = Store.lastFetch(this);
        long ago = Math.max(0, System.currentTimeMillis() - t) / 60_000L;
        lastWhen.setText(t == 0 ? Say.s("Not yet") : ago < 1 ? Say.s("Just now") : ago < 60 ? Say.s("%d min ago", ago)
                : DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT).format(new Date(t)));
        lastFrom.setText(Say.s("Rates and weather"));

        String mktErr = Store.sp(this).getString("mktErr", "");
        statusRow(true, Say.s("Market rate"), mktErr.isEmpty() && Store.marketAt(this) > 0,
                Store.marketAt(this) == 0 ? Say.s("Waiting for first update")
                        : mktErr.isEmpty() ? Say.s("Live mid-market rate from Wise") : Say.note(mktErr));

        String visaErr = Store.sp(this).getString("visaErr", "");
        statusRow(false, Say.s("Visa rate"), visaErr.isEmpty(), visaErr.isEmpty() ? Say.s("Live rate from Visa") : Say.note(visaErr));


        SharedPreferences sp = Store.sp(this);
        long ok = sp.getLong("clockOkAt", 0), bad = sp.getLong("clockErrAt", 0);
        java.text.SimpleDateFormat hms = new java.text.SimpleDateFormat("HH:mm:ss", Locale.getDefault());
        if (bad > ok) {
            statusRow(false, Say.s("Clock updates"), false, Say.s("Failed at %s (%s): %s", hms.format(new Date(bad)),
                    Say.note(sp.getString("clockErrWho", "")), sp.getString("clockErrMsg", "")));
        } else {
            long nx = sp.getLong("clockNextAt", 0);
            String next = nx == 0 ? "" : Say.s(" · next %s (%s)", hms.format(new Date(nx)), Say.note(sp.getString("clockNextWho", "")));
            statusRow(false, Say.s("Clock updates"), ok > 0 && System.currentTimeMillis() - ok < 3 * 60_000L,
                    (ok == 0 ? Say.s("No update yet") : Say.s("Last %s (%s)", hms.format(new Date(ok)), Say.note(sp.getString("clockOkWho", ""))))
                            + next);
        }

        String geoErr = Store.sp(this).getString("geoErr", "");
        statusRow(false, Say.s("Cities"), geoErr.isEmpty(), geoErr.isEmpty() ? Say.s("All cities found") : Say.note(geoErr));

    }

    /**
     * The clock tiles, one for each of the widget's clocks (tap one to change its city): the first across the page on the
     * navy light, then two to a row, one left without a neighbour across it too. All as tall, their words the same sizes.
     */
    private void fillClockTiles() {
        cityGrid.removeAllViews();
        mainClock.removeAllViews();
        int n = Store.clockCount(this);
        LinearLayout row = null;
        for (int i = 0; i < n; i++) {
            final int slot = i;
            boolean first = i == 0, starts = first || i % 2 == 1;
            if (starts) {
                row = hbox();
                (first ? mainClock : cityGrid).addView(row, matchWrap(first || i == 1 ? 0 : 12));
            }
            LinearLayout t = tile(false);
            t.setGravity(Gravity.START);
            t.setPadding(dp(16), dp(16), dp(16), dp(16));
            cityName[i] = text("", 14 / Theme.FONT_SCALE, Theme.uiBook(this), Theme.MUTED); // the city, a label over its time, as Nova's tiles
            cityName[i].setSingleLine(true);
            cityName[i].setEllipsize(android.text.TextUtils.TruncateAt.END);
            t.addView(cityName[i]);
            cityTime[i] = chrome("", (first ? 34 : 22) / Theme.FONT_SCALE);
            if (first) cityTime[i].setLetterSpacing(-0.02f); // a card's main figure
            cityWhen[i] = text("", 14 / Theme.FONT_SCALE, Theme.uiBook(this), Theme.TEXT_SOFT);
            if (first) { // the main one has its day opposite, on the same line
                LinearLayout line = hbox();
                line.addView(cityTime[i], new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
                line.addView(cityWhen[i]);
                t.addView(line, matchWrap(4));
            } else {
                t.addView(cityTime[i], matchWrap(12));
                t.addView(new View(this), new LinearLayout.LayoutParams(1, dp(12), 1f)); // a taller neighbour's room goes here
                t.addView(cityWhen[i]);
            }
            t.setClickable(true);
            t.setOnClickListener(v -> {
                Theme.feel(v, Theme.TAP);
                pickCity(slot);
            });
            // as tall as what's in it (3.2; 150 dp until then), and as tall as the other in its row
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f);
            lp.leftMargin = starts ? 0 : dp(12);
            row.addView(t, lp);
        }
        updateClockTiles();
    }

    /** The clock tiles: each city's name, day and offset, and its time now. */
    private void updateClockTiles() {
        if (cityName[0] == null || cityGrid == null) return;
        int n = Math.min(Store.clockCount(this), 1 + cityGrid.getChildCount() * 2); // the first alone, then two a row
        ClockView.Clock[] ks = ClockView.clocks(this, System.currentTimeMillis(), n);
        DateTimeFormatter timeF = DateTimeFormatter.ofPattern("HH:mm", Locale.getDefault());
        for (int i = 0; i < n; i++) {
            if (cityName[i] == null) continue;
            ZonedDateTime now = ZonedDateTime.now(ks[i].zone);
            cityName[i].setText(Say.city(ks[i].city));
            int off = now.getOffset().getTotalSeconds() / 60;
            String utc = "UTC" + (off < 0 ? "−" : "+") + Math.abs(off) / 60 + (Math.abs(off) % 60 == 0 ? ""
                    : String.format(Locale.US, ":%02d", Math.abs(off) % 60));
            cityWhen[i].setText(Say.date(now, "EEEE") + " · " + utc);
            Count.to(cityTime[i], now.format(timeF), true); // a minute gone by rolls
        }
    }

    /** The times roll in as the page opens, all landing together. */
    private void rollClocks() {
        for (TextView t : cityTime) {
            if (t != null && t.getText().length() > 0) Count.in(t, "", t.getText().toString(), true, 300, Theme.SETTLED);
        }
    }

    /** A rate as the widget shows it: whole above 100, with decimals below. */
    private static String rateText(double v) {
        if (Double.isNaN(v) || Double.isInfinite(v)) return "--";
        if (v >= 100) return Util.fmt0(v);
        if (v < 0.01) return Util.fmtRate(v);
        java.text.NumberFormat f = java.text.NumberFormat.getNumberInstance(Locale.US);
        int dec = v >= 10 ? 1 : v >= 1 ? 2 : 4;
        f.setMinimumFractionDigits(dec);
        f.setMaximumFractionDigits(dec);
        return f.format(v);
    }

    // ---- pin widget ----

    private void pin(Class<?> provider) {
        AppWidgetManager awm = getSystemService(AppWidgetManager.class);
        if (awm != null && awm.isRequestPinAppWidgetSupported()) {
            awm.requestPinAppWidget(new ComponentName(this, provider), null, null);
        } else {
            Toast.makeText(this, Say.s("Long-press your home screen > Widgets > Worldly."), Toast.LENGTH_LONG).show();
        }
    }

    // ------------------------------------------------------------------ pickers

    private interface Pick<T> { void on(T value); }

    private static final class Item {
        final String title, sub, hay;
        final Object payload;
        /** {@code also}: its English name, found by a search too. */
        Item(String title, String sub, String also, Object payload) {
            this.title = title;
            this.sub = sub;
            this.payload = payload;
            hay = Say.plain(title + " " + sub + " " + also);
        }
    }

    /** A clock's city: only the list's places with their own 3D scene (2.41; no online search, which found places without one). */
    private void pickCity(final int slot) {
        List<Item> items = new ArrayList<>();
        for (CityData.City c : CityData.all(this)) {
            if (WorldScene.has(this, c.name, c.cc)) items.add(new Item(Say.city(c.name), c.country() + "  ·  " + c.tz, c.name, c));
        }
        if (Say.spanish()) items.sort((a, b) -> Say.plain(a.title).compareTo(Say.plain(b.title)));
        showPicker(Say.s("City %d", slot + 1), items, p -> {
            CityData.City c = (CityData.City) p.payload;
            String name = c.name;
            JSONObject geo = c.toGeo();
            Store.putGeo(this, name, geo);
            Store.sp(this).edit().putString("city" + slot, name).apply();
            updateClockTiles();
            refreshNow(Say.s("Updating…"));
        });
    }

    private void pickCurrency(String title, final Pick<String> done) {
        List<Item> items = new ArrayList<>();
        List<Currency> all = new ArrayList<>(Currency.getAvailableCurrencies());
        java.util.Collections.sort(all, (a, b) -> a.getCurrencyCode().compareTo(b.getCurrencyCode()));
        for (Currency c : all) {
            String code = c.getCurrencyCode();
            if (code.startsWith("X") || code.length() != 3) continue; // metals, test codes, supranational units
            items.add(new Item(code, Say.cap(c.getDisplayName(Say.names())), c.getDisplayName(Locale.ENGLISH), code));
        }
        showPicker(title, items, p -> done.on((String) p.payload));
    }

    /** Searchable list dialog. */
    private void showPicker(String title, final List<Item> base, final Pick<Item> done) {
        final Dialog d = new Dialog(this);
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout root = vbox();
        root.setPadding(dp(16), dp(20), dp(16), dp(16));
        root.setBackground(Theme.card(this, 0, 0xFF000000));
        TextView t = text(title.toUpperCase(Locale.getDefault()), 22 / Theme.FONT_SCALE, Theme.uiDemi(this), Theme.TEXT);
        t.setLetterSpacing(0.04f);
        t.setPadding(0, 0, 0, dp(16));
        root.addView(t);
        final EditText q = input("", InputType.TYPE_CLASS_TEXT, false, Say.s("Search"));
        root.addView(q);
        final ListView lv = new ListView(this);
        lv.setDividerHeight(0);
        lv.setSelector(android.R.color.transparent);
        final List<Item> shown = new ArrayList<>(base);
        final BaseAdapter ad = new BaseAdapter() {
            @Override public int getCount() { return shown.size(); }
            @Override public Object getItem(int i) { return shown.get(i); }
            @Override public long getItemId(int i) { return i; }
            @Override public View getView(int i, View v, ViewGroup parent) {
                LinearLayout r = vbox();
                r.setPadding(dp(16), dp(12), dp(16), dp(12));
                r.setMinimumHeight(dp(56));
                r.setGravity(Gravity.CENTER_VERTICAL);
                Item it = shown.get(i);
                r.addView(text(it.title, 16 / Theme.FONT_SCALE, Theme.uiBook(MainActivity.this), Theme.TEXT));
                if (!it.sub.isEmpty()) r.addView(text(it.sub, 14 / Theme.FONT_SCALE, Theme.uiBook(MainActivity.this), Theme.TEXT_SOFT), matchWrap(4));
                return r;
            }
        };
        lv.setAdapter(ad);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(380));
        lp.topMargin = dp(8);
        root.addView(lv, lp);
        lv.setOnItemClickListener((parent, view, pos, id) -> {
            Theme.feel(view, Theme.TAP);
            d.dismiss();
            done.on(shown.get(pos));
        });

        q.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void afterTextChanged(Editable s) {
                final String f = Say.plain(s.toString().trim());
                shown.clear();
                for (Item it : base) if (f.isEmpty() || it.hay.contains(f)) shown.add(it);
                ad.notifyDataSetChanged();
            }
        });

        d.setContentView(root);
        if (d.getWindow() != null) {
            d.getWindow().setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(0));
            d.getWindow().setDimAmount(0.72f); // Nova's dialog: a card on black dimmed to 72%, no line
            d.getWindow().setLayout(Math.round(getResources().getDisplayMetrics().widthPixels * 0.92f), ViewGroup.LayoutParams.WRAP_CONTENT);
            d.getWindow().setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        }
        d.show();
    }

    // ------------------------------------------------------------------ UI building blocks

    private int dp(float v) { return Math.round(Theme.dp(this, v)); }

    private LinearLayout vbox() {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    private LinearLayout hbox() {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.HORIZONTAL);
        return l;
    }

    private LinearLayout.LayoutParams matchWrap(int topDp) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(topDp);
        return lp;
    }

    private TextView text(String s, float sp, Typeface tf, int color) {
        TextView t = new Theme.FringeText(this); // the subtle fringe all text has
        t.setText(s);
        t.setTextSize(sp);
        t.setTypeface(tf);
        t.setTextColor(color);
        return t;
    }

    /** Dark text on something light (the floating pill): no fringe. */
    private TextView plain(String s, float sp, Typeface tf, int color) {
        TextView t = new Theme.Chrome(this);
        t.setText(s);
        t.setTextSize(sp);
        t.setTypeface(tf);
        t.setTextColor(color);
        return t;
    }

    /** Figures: ink, the medium cut, tabular, a touch tighter (−0.01em), as Nova's ({@link Theme.Chrome}). */
    private TextView chrome(String s, float sp) {
        TextView t = new Theme.Chrome(this);
        t.setText(s);
        t.setTextSize(sp);
        t.setTypeface(Theme.fig(this));
        t.setTextColor(Theme.TEXT);
        t.setLetterSpacing(-0.01f);
        t.setIncludeFontPadding(false);
        return t;
    }

    /**
     * A heading over a group: 12, Demibold capitals, soft, spaced +0.1em, as Nova's sections: 32 dp above it and 12 under it.
     */
    private void section(LinearLayout col, String s) {
        TextView t = text(s.toUpperCase(Locale.getDefault()), 12 / Theme.FONT_SCALE, Theme.uiDemi(this), Theme.TEXT_SOFT);
        t.setLetterSpacing(0.1f);
        t.setPadding(0, dp(32), 0, dp(12));
        col.addView(t);
    }

    /** A switch in a group: full width; its words close up where they don't fit their cells. */
    private void add(LinearLayout col, Segmented s) {
        col.addView(s, matchWrap(0));
        s.post(s::fit);
    }

    /** A note under a group: 13, the label grey, 12 dp under what it explains, as Nova's hint. */
    /** A page's leading switch, on the picture's foot, with the disc that refreshes everything beside it. */
    private View lead(LinearLayout col, Segmented s) {
        LinearLayout line = hbox();
        line.addView(s, new LinearLayout.LayoutParams(0, dp(44), 1f));
        FrameLayout disc = new FrameLayout(this);
        disc.setBackground(Theme.pressable(Theme.disc(this), Theme.pill(this, Theme.CHOSEN, false)));
        ImageView g = new ImageView(this);
        g.setImageDrawable(new Glyph(Glyph.REFRESH, Theme.TEXT, false, 1.5f));
        disc.addView(g, new FrameLayout.LayoutParams(dp(16), dp(16), Gravity.CENTER));
        disc.setContentDescription(Say.s("Refresh"));
        disc.setOnClickListener(v -> {
            Theme.feel(v, Theme.TAP);
            save();
        });
        LinearLayout.LayoutParams dp8 = new LinearLayout.LayoutParams(dp(44), dp(44));
        dp8.leftMargin = dp(8);
        line.addView(disc, dp8);
        col.addView(line, matchWrap(16));
        s.post(s::fit);
        return line;
    }

    /** A note under a group. */
    private void hint(LinearLayout col, String s) {
        TextView t = text(s, 14 / Theme.FONT_SCALE, Theme.uiBook(this), Theme.MUTED);
        ((Theme.Ruled) t).lines(1.5f);
        t.setTextSize(14 / Theme.FONT_SCALE);
        t.setPadding(0, dp(12), 0, 0);
        col.addView(t);
    }

    /** A tile: a flat card; {@code lifted}, the chosen one, a step lighter. Pressed, the ground. */
    private LinearLayout tile(boolean lifted) {
        LinearLayout t = vbox();
        t.setGravity(Gravity.CENTER_HORIZONTAL);
        t.setBackground(Theme.pressable(Theme.tile(this, 0, lifted), Theme.box(this, Theme.PRESS, 0, 0)));
        t.setPadding(dp(10), dp(18), dp(10), dp(16));
        return t;
    }

    /** A card holding lines (currencies, access, live data), hairlines between them. */
    private LinearLayout listCard(LinearLayout col) {
        LinearLayout c = new LinearLayout(this) {
            private final android.graphics.Path shape = new android.graphics.Path();
            @Override protected void onSizeChanged(int w, int h, int ow, int oh) {
                shape.rewind();
                shape.addRoundRect(0, 0, w, h, dp(Theme.R), dp(Theme.R), android.graphics.Path.Direction.CW);
            }
            @Override protected void dispatchDraw(android.graphics.Canvas canvas) {
                canvas.save();
                canvas.clipPath(shape);
                super.dispatchDraw(canvas);
                canvas.restore();
            }
        };
        c.setOrientation(LinearLayout.VERTICAL);
        c.setBackground(Theme.card(this, 0));
        c.setPadding(0, 0, 0, 0);
        col.addView(c, matchWrap(0));
        return c;
    }

    /** A line in a list card, a hairline over it unless it's the {@code first}. */
    private LinearLayout listRow(LinearLayout card, boolean first) {
        if (!first) {
            View line = new View(this);
            line.setBackgroundColor(Theme.hairline());
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Math.max(1, dp(1)));
            lp.leftMargin = lp.rightMargin = dp(16);
            card.addView(line, lp);
        }
        LinearLayout row = hbox();
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setMinimumHeight(dp(56));
        row.setPadding(dp(16), dp(12), dp(16), dp(12));
        card.addView(row, matchWrap(0));
        return row;
    }

    private ImageView chevron() {
        ImageView c = new ImageView(this);
        c.setImageDrawable(new Glyph(Glyph.CHEVRON, Theme.TEXT_SOFT, false, 1.5f));
        return c;
    }

    /** A box to type in, lighter while typing; no frame. */
    private EditText input(String value, int inputType, boolean mono, String hint) {
        final EditText e = new Theme.FringeEdit(this);
        e.setInputType(inputType);
        e.setSingleLine(true);
        e.setText(value);
        e.setHint(hint);
        e.setTextSize(16 / Theme.FONT_SCALE);
        e.setTypeface(mono ? Theme.fig(this) : Theme.uiBook(this)); // a figure, or words
        e.setTextColor(Theme.TEXT);
        e.setHintTextColor(Theme.DIM);
        e.setHighlightColor(Scene.alpha(Theme.accent().key, 0.33f));
        e.setPadding(dp(mono ? 12 : 16), 0, dp(mono ? 12 : 16), 0);
        e.setMinHeight(dp(44)); // as tall as a switch
        e.setBackground(Theme.well(this, Theme.INSIDE, false));
        e.setOnFocusChangeListener((v, focused) -> {
            e.setBackground(Theme.well(this, Theme.INSIDE, focused));
            if (focused && typing) revealFocus();
        });
        return e;
    }

    /** A live data line: a square dot (sage: fine, clay: needs a look), its name and what's happening. */
    private void statusRow(boolean first, String name, boolean ok, String detail) {
        LinearLayout row = listRow(liveList, first);
        View dot = new View(this);
        dot.setBackgroundColor(ok ? Theme.SAGE : Theme.WARM);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(8), dp(8));
        lp.rightMargin = dp(14);
        lp.leftMargin = dp(4);
        row.addView(dot, lp);
        LinearLayout txt = vbox();
        txt.addView(text(name, 16 / Theme.FONT_SCALE, Theme.uiBook(this), Theme.TEXT));
        TextView d = text(detail, 14 / Theme.FONT_SCALE, Theme.uiBook(this), Theme.TEXT_SOFT);
        d.setPadding(0, dp(4), 0, 0);
        txt.addView(d);
        row.addView(txt, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
    }
}
