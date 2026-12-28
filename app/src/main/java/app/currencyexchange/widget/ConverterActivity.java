package app.currencyexchange.widget;

import android.app.Activity;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/**
 * Converter that opens over the home screen when a currency row of the widget is tapped: type an amount and it
 * shows the market and Visa values, from the same cached rates as the widget, then from the live market rate it
 * fetches as it opens. The swap button converts the other
 * way (from the target currency), the chips switch between the configured currencies. Taps outside close it.
 * It's drawn as the app is: its head on the sand light with the rate's last 30 days along its foot (3.7), the currencies
 * as a switch, the swap as an icon disc, the results as readouts on the ground.
 */
public class ConverterActivity extends Activity {
    static final String EXTRA_ROW = "row";

    /** Opens the converter for widget row {@code row}. */
    static PendingIntent intentFor(Context ctx, int row) {
        Intent i = new Intent(ctx, ConverterActivity.class).putExtra(EXTRA_ROW, row)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        return PendingIntent.getActivity(ctx, 100 + row, i, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
    }

    private int row;
    private boolean reverse; // false: from-currency -> target, true: target -> from-currency
    private Segmented chips;
    private LinearLayout amountBox, head, visa;
    private TextView inCode, asked, result, outCode, visaName, visaLine, rateLine, note;
    private EditText amount;
    private RateChart month;
    /** The result's size, where it fits. */
    private static final float BIG = 34;
    /** The month it draws; the market rate now and when it was read; and what Visa makes the amount. */
    private Trend.Month shown;
    private double market = Double.NaN;
    private String rateWhen = "", visaNow = "";

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        row = Math.max(0, Math.min(Store.count(this) - 1,
                getIntent().getIntExtra(EXTRA_ROW, Store.sp(this).getInt("convRow", 0))));
        reverse = Store.sp(this).getBoolean("convRev", false);
        setContentView(build());
        int w = Math.min(Math.round(getResources().getDisplayMetrics().widthPixels * 0.92f), dp(420));
        getWindow().setLayout(w, ViewGroup.LayoutParams.WRAP_CONTENT);
        refreshPair();
        month.play(RateChart.SECTION);
        amount.requestFocus();
        amount.selectAll();
    }

    /** Each time it opens: the live market rates (at most once a minute), so a conversion is of the rate right now. */
    @Override
    protected void onResume() {
        super.onResume();
        final Context app = getApplicationContext();
        new Thread(() -> {
            if (!Fetcher.refreshMarket(app, false)) return;
            runOnUiThread(() -> {
                if (!isFinishing() && !isDestroyed()) refreshValues();
            });
            WidgetProvider.updateAll(app); // the widget shows the same, newer rate
        }, "converter-rates").start();
    }

    @Override
    protected void onPause() {
        super.onPause();
        Store.sp(this).edit().putString("convAmt", amount.getText().toString())
                .putInt("convRow", row).putBoolean("convRev", reverse).apply();
    }

    // ------------------------------------------------------------------ layout

    private View build() {
        LinearLayout whole = vbox(), card = vbox();
        whole.setBackground(room());
        card.setPadding(dp(18), 0, dp(18), dp(18));

        // its head is the answer (3.10): what the amount is, large, on the app's picture; across from it the rate
        // and what Visa makes it (3.14); and the rate's last 30 days as a line along its foot
        setTitle(Say.s("CONVERTER")); // not drawn: what a screen reader calls it
        head = vbox();
        head.setBackground(new Light(this));
        asked = text("", 12 / Theme.FONT_SCALE, Theme.uiMedium(this), Theme.TEXT_SOFT);
        asked.setLetterSpacing(0.08f);
        asked.setFontFeatureSettings("tnum");
        asked.setIncludeFontPadding(false);
        asked.setSingleLine(true);
        asked.setEllipsize(android.text.TextUtils.TruncateAt.END);
        LinearLayout first = hbox();
        first.addView(asked);
        rateLine = text("", 12 / Theme.FONT_SCALE, Theme.uiBook(this), Theme.TEXT_SOFT);
        rateLine.setFontFeatureSettings("tnum");
        rateLine.setIncludeFontPadding(false);
        rateLine.setSingleLine(true);
        rateLine.setGravity(Gravity.END);
        rateLine.setPadding(dp(12), 0, 0, 0);
        first.addView(rateLine, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        head.addView(first, matchWrap(0));
        LinearLayout answer = hbox();
        result = new Theme.Chrome(this);
        result.setTypeface(Theme.fig(this));
        result.setTextColor(Theme.TEXT);
        result.setLetterSpacing(-0.01f);
        result.setIncludeFontPadding(false);
        result.setSingleLine(true);
        result.setGravity(Gravity.CENTER_VERTICAL);
        fit(result, BIG, 0);
        result.setMinHeight(result.getLineHeight()); // as high whatever its size, and never less than its line (3.10 cut its foot)
        answer.addView(result);
        outCode = text("", 14 / Theme.FONT_SCALE, Theme.uiMedium(this), Theme.TEXT_SOFT);
        outCode.setLetterSpacing(0.08f);
        outCode.setIncludeFontPadding(false);
        outCode.setSingleLine(true);
        outCode.setPadding(dp(8), 0, 0, 0);
        answer.addView(outCode);
        answer.addView(new View(this), new LinearLayout.LayoutParams(0, 1, 1f));
        visa = vbox();
        visaName = text(Say.s("With Visa"), 12 / Theme.FONT_SCALE, Theme.uiBook(this), Theme.TEXT_SOFT);
        visaName.setIncludeFontPadding(false);
        visaName.setSingleLine(true);
        visaName.setGravity(Gravity.END);
        visa.addView(visaName, matchWrap(0));
        visaLine = text("", 14 / Theme.FONT_SCALE, Theme.uiMedium(this), Theme.TEXT);
        visaLine.setFontFeatureSettings("tnum");
        visaLine.setIncludeFontPadding(false);
        visaLine.setSingleLine(true);
        visaLine.setGravity(Gravity.END);
        visa.addView(visaLine, matchWrap(1));
        LinearLayout.LayoutParams vl = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        vl.gravity = Gravity.BOTTOM;
        vl.bottomMargin = dp(5); // its figure stands on the total's line
        answer.addView(visa, vl);
        head.addView(answer, matchWrap(2));
        head.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> {
            if (r - l != or - ol) v.post(() -> say(-1));
        });
        month = new RateChart(this, false);
        month.read(false, this::say); // while the finger is on it
        LinearLayout.LayoutParams ml = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(32));
        ml.topMargin = dp(8);
        head.addView(month, ml);
        whole.addView(head, matchWrap(0));
        whole.addView(card, matchWrap(0));

        // the configured currencies, as the app's segmented control: a flag and a code each, the chosen one raised
        int n = Store.count(this);
        if (n >= 2) {
            String[] codes = new String[n];
            android.graphics.Bitmap[] flags = n <= 4 ? new android.graphics.Bitmap[n] : null; // flags while they fit
            for (int i = 0; i < n; i++) {
                codes[i] = from(i);
                if (flags != null) flags[i] = CurrencyView.flagOrLabel(this, Util.countryOfCurrency(codes[i]), codes[i]);
            }
            chips = new Segmented(this, codes, flags, row, i -> {
                row = i;
                refreshPair();
                month.play(RateChart.SECTION);
            });
            card.addView(chips, matchWrap(18));
            chips.post(chips::fit);
        }

        // amount: the currency picked above, so the box holds the figure alone, its ground lighter while
        // typing. Turned round (or with a single currency, which has no switch) the box says which it is
        amountBox = hbox();
        amountBox.setGravity(Gravity.CENTER_VERTICAL);
        amountBox.setPadding(dp(16), 0, dp(16), 0);
        amountBox.setMinimumHeight(dp(44)); // as tall as the switch above it
        amountBox.setBackground(Theme.well(this, Theme.INSIDE, false));
        amount = new Theme.FringeEdit(this);
        amount.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        // "," must pass: the key listener also filters the text, and the thousands' commas are put in by the watcher
        // below (2.26 left it out, so they were stripped and the cursor was set past the end: the converter closed)
        amount.setKeyListener(android.text.method.DigitsKeyListener.getInstance("0123456789.,"));
        amount.setImeOptions(EditorInfo.IME_ACTION_DONE);
        amount.setSingleLine(true);
        amount.setGravity(Gravity.END | Gravity.CENTER_VERTICAL);
        amount.setTextSize(20 / Theme.FONT_SCALE);
        amount.setTypeface(Theme.fig(this)); // a figure: the figures' cut, tabular, a touch tighter
        amount.setFontFeatureSettings("tnum");
        amount.setLetterSpacing(-0.01f);
        amount.setOnFocusChangeListener((v, focused) -> amountBox.setBackground(Theme.well(this, Theme.INSIDE, focused)));
        amount.setTextColor(Theme.TEXT);
        amount.setHint("0");
        amount.setHintTextColor(Theme.DIM);
        amount.setHighlightColor(Scene.alpha(Theme.accent().key, 0.33f));
        amount.setBackground(null);
        amount.setPadding(0, 0, 0, 0);
        amount.setMinHeight(0);
        amount.setMinimumHeight(0);
        amount.setText(group(Store.sp(this).getString("convAmt", "100")));
        amount.addTextChangedListener(new TextWatcher() {
            /** Where a thousands' comma was just deleted (-1: none): the digit before it goes instead. */
            private int lostComma = -1;
            /** Where a comma was just typed (-1: none): a keyboard's decimal comma, read as the point. */
            private int typedComma = -1;

            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {
                lostComma = !formatting && count == 1 && after == 0 && s.charAt(start) == ',' ? start : -1;
            }

            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                typedComma = !formatting && before == 0 && count == 1 && s.charAt(start) == ',' ? start : -1;
            }

            @Override public void afterTextChanged(Editable s) {
                if (formatting) return;
                String raw = s.toString();
                int cursor = Math.max(0, Math.min(raw.length(), amount.getSelectionEnd()));
                if (lostComma > 0 && lostComma <= raw.length()) { // backspace on a comma: take the digit before it
                    raw = raw.substring(0, lostComma - 1) + raw.substring(lostComma);
                    cursor = lostComma - 1;
                }
                lostComma = -1;
                if (typedComma >= 0 && typedComma < raw.length() && raw.charAt(typedComma) == ',') {
                    // a typed comma is the decimal point (as on many keyboards), unless there's one already
                    boolean point = raw.indexOf('.') >= 0;
                    raw = raw.substring(0, typedComma) + (point ? "" : ".") + raw.substring(typedComma + 1);
                    if (point && cursor > typedComma) cursor--;
                }
                typedComma = -1;
                int kept = 0; // the digits and point before the cursor, which stay before it
                for (int i = 0; i < cursor; i++) if (raw.charAt(i) != ',') kept++;
                String grouped = group(raw);
                if (!grouped.equals(s.toString())) {
                    formatting = true;
                    s.replace(0, s.length(), grouped);
                    formatting = false;
                    int at = 0;
                    for (int seen = 0; at < grouped.length() && seen < kept; at++) if (grouped.charAt(at) != ',') seen++;
                    amount.setSelection(Math.max(0, Math.min(at, s.length()))); // never past the end of what's there
                }
                refreshValues();
            }
        });
        amount.setOnEditorActionListener((v, id, ev) -> {
            if (id == EditorInfo.IME_ACTION_DONE) hideKeyboard();
            return false;
        });
        amountBox.addView(amount, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        inCode = text("", 12 / Theme.FONT_SCALE, Theme.uiMedium(this), Theme.MUTED);
        inCode.setLetterSpacing(0.08f);
        inCode.setPadding(dp(8), 0, 0, 0);
        amountBox.addView(inCode);
        LinearLayout typed = hbox(); // the box, and at its right what turns the conversion round
        typed.setGravity(Gravity.CENTER_VERTICAL);
        typed.addView(amountBox, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        card.addView(typed, matchWrap(16));

        // swap direction: a round button, a disc on the ground, its arrows in ink
        FrameLayout swap = new FrameLayout(this);
        swap.setBackground(Theme.pressable(Theme.iconButton(this, false), Theme.iconButton(this, true)));
        ImageView arrows = new ImageView(this);
        arrows.setImageDrawable(new Glyph(Glyph.SWAP, Theme.TEXT, false, 1.5f));
        swap.addView(arrows, new FrameLayout.LayoutParams(dp(20), dp(20), Gravity.CENTER));
        swap.setContentDescription(Say.s("Swap direction"));
        swap.setClickable(true);
        swap.setOnClickListener(v -> {
            Theme.feel(v, Theme.TAP);
            reverse = !reverse;
            refreshPair();
        });
        LinearLayout.LayoutParams sl = new LinearLayout.LayoutParams(dp(44), dp(44));
        sl.leftMargin = dp(12);
        typed.addView(swap, sl);

        note = text("", 14 / Theme.FONT_SCALE, Theme.uiBook(this), Theme.MUTED);
        note.setPadding(0, dp(10), 0, 0);
        note.setVisibility(View.GONE);
        card.addView(note);
        return whole;
    }

    /**
     * The card floats over the home screen: Nova's dialog, a card nearly opaque so the numbers read over any wallpaper,
     * its corners curved, no line round it.
     */
    private Drawable room() {
        return Theme.card(this, 0, 0xF7000000);
    }

    // ------------------------------------------------------------------ values

    private String from(int i) { return Store.from(this, i).trim().toUpperCase(Locale.ROOT); }
    private String to() { return Store.to(this).trim().toUpperCase(Locale.ROOT); }

    /** New currency pair or direction: chips, flag and codes, then the numbers. */
    private void refreshPair() {
        if (chips != null && chips.selected() != row) chips.select(row, false);
        String in = reverse ? to() : from(row), out = reverse ? from(row) : to();
        inCode.setText(in);
        inCode.setVisibility(reverse || chips == null ? View.VISIBLE : View.GONE);
        outCode.setText(out);
        refreshValues();
    }

    /**
     * What the amount is now, or was on day {@code i} of the month (-1: now) at that day's market rate. Visa's is known only
     * for now, so on another day it isn't shown.
     */
    private void say(int i) {
        boolean now = i < 0;
        double rate = now ? market : shown.rates[i];
        String from = from(row), to = to(), typed = group(amount.getText().toString());
        asked.setText((typed.isEmpty() ? "0" : typed) + " " + (reverse ? to : from)
                + (now ? " =" : " · " + Say.date(shown.days[i], "d MMM").toUpperCase(Locale.getDefault())));
        int room = head.getWidth() - head.getPaddingLeft() - head.getPaddingRight();
        result.setText(Util.fmtMoney(convert(amount(), rate)));
        boolean said = now && !visaNow.isEmpty();
        visa.setVisibility(said ? View.VISIBLE : View.GONE);
        visaLine.setText(said ? visaNow : "");
        float beside = said ? dp(14) + Math.max(wide(visaName), wide(visaLine)) : 0;
        fit(result, BIG, room <= 0 ? 0 : room - beside - outCode.getPaddingLeft() - outCode.getPaint().measureText(outCode.getText().toString()));
        if (Double.isNaN(rate)) {
            rateLine.setText("");
            return;
        }
        String line = "1 " + from + " = " + Util.fmtMoney(rate) + " " + to;
        float left = room - wide(asked) - rateLine.getPaddingLeft() - dp(2);
        android.text.TextPaint p = rateLine.getPaint(); // the hour goes first where it doesn't fit, then the line
        if (now && (room <= 0 || p.measureText(line + rateWhen) <= left)) line += rateWhen;
        rateLine.setText(room <= 0 || p.measureText(line) <= left ? line : "");
    }

    private static float wide(TextView t) { return t.getPaint().measureText(t.getText().toString()); }

    /**
     * {@code t} at {@code sp}, or as much smaller as it takes to be whole in {@code room} pixels. Set in pixels: from Android
     * 14 sp do not grow in step with the phone's text size, so a share of them would not be that share of the width.
     */
    private void fit(TextView t, float sp, float room) {
        float px = android.util.TypedValue.applyDimension(android.util.TypedValue.COMPLEX_UNIT_SP, sp, getResources().getDisplayMetrics());
        t.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, px / Theme.FONT_SCALE);
        float wide = t.getPaint().measureText(t.getText().toString()) + dp(2);
        if (room > 0 && wide > room) t.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, px * room / wide / Theme.FONT_SCALE);
    }

    private double amount() { return Util.parseAmount(amount.getText().toString()); }

    private void refreshValues() {
        String from = from(row), to = to();
        market = Store.rate(this, from, to);
        double visaRate = Util.alignToMarket(Store.visa(this, from, to), market);
        boolean estimate = Double.isNaN(visaRate) && !Double.isNaN(market);
        if (estimate) visaRate = market * (1.0 + Store.fee(this) / 100.0); // Visa did not answer: market + fee, as on the widget
        visaNow = Double.isNaN(visaRate) || Double.isNaN(market) ? "" : (estimate ? "~" : "") + Util.fmtMoney(convert(amount(), visaRate));
        note.setText(estimate ? Say.s("Visa didn't answer: estimated as the market rate plus your bank's fee")
                : Say.s("No rate yet · open Worldly to refresh"));
        note.setVisibility(estimate || Double.isNaN(market) ? View.VISIBLE : View.GONE);
        shown = from.equals(to) ? null : Trend.month(Store.hist(this, to), from, market, java.time.LocalDate.now(java.time.ZoneOffset.UTC));
        month.show(shown);
        head.setPadding(dp(18), dp(18), dp(18), shown == null ? dp(18) : 0); // the line, when there is one, is its foot
        long at = Store.marketAt(this) > 0 ? Store.marketAt(this) : Store.lastFetch(this);
        rateWhen = at <= 0 ? "" : "  ·  " + Instant.ofEpochMilli(at).atZone(ZoneId.systemDefault())
                .format(DateTimeFormatter.ofPattern("HH:mm", Locale.getDefault()));
        say(-1);
    }

    /** While the amount is being regrouped (its own change, not the user's). */
    private boolean formatting;

    @Override
    public boolean dispatchTouchEvent(android.view.MotionEvent ev) {
        // when the finger touched: every animation it starts has ended 1.2 s after it (Theme.SETTLED)
        if (ev.getActionMasked() == android.view.MotionEvent.ACTION_DOWN) Theme.touchedAt = ev.getEventTime();
        return super.dispatchTouchEvent(ev);
    }

    /**
     * The amount with a comma between each group of three digits (2.26), as it's typed: "1250000.5" reads
     * "1,250,000.5". Only digits and one point are kept; leading zeros go.
     */
    static String group(String raw) {
        if (raw == null) return "";
        StringBuilder whole = new StringBuilder(), part = null;
        for (int i = 0; i < raw.length(); i++) {
            char ch = raw.charAt(i);
            if (Character.isDigit(ch)) (part == null ? whole : part).append(ch);
            else if (ch == '.' && part == null) part = new StringBuilder();
        }
        String w = whole.toString().replaceFirst("^0+(?=\\d)", "");
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < w.length(); i++) {
            if (i > 0 && (w.length() - i) % 3 == 0) out.append(',');
            out.append(w.charAt(i));
        }
        if (part != null) {
            if (out.length() == 0) out.append('0');
            out.append('.').append(part);
        }
        return out.toString();
    }

    private double convert(double amt, double rate) {
        if (Double.isNaN(amt) || Double.isNaN(rate) || rate <= 0) return Double.NaN;
        return reverse ? amt / rate : amt * rate;
    }

    private void hideKeyboard() {
        InputMethodManager im = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
        if (im != null) im.hideSoftInputFromWindow(amount.getWindowToken(), 0);
    }

    // ------------------------------------------------------------------ small builders (as in MainActivity)

    private int dp(int v) { return Math.round(Theme.dp(this, v)); }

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
}
