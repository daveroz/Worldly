package app.currencyexchange.widget;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;

/**
 * The light on a page's main card, as Nova's section totals (3.7): one sweep from the top right, the same shape for every
 * colour, drawn from a picture ({@code light_*.png}, from Budgetwise's {@code assets/glow}). The words' side stays near
 * black, so ecru always reads. Navy for the clocks, sand for the rates.
 */
final class Light extends Drawable {
    static final int NAVY = 0, SAND = 1;
    /** Each light's words: labels (its 300, or 200 where that reads better) and details (its 200). */
    private static final int[] LABEL = {0xFFAAB9CD, 0xFFD6C3A5}, SOFT = {0xFFCBD5E3, 0xFFD6C3A5};
    private static final int[] PICTURE = {R.drawable.light_navy, R.drawable.light_sand};
    /** The picture's size in dp; a bigger card stretches it, a smaller one shows its top left. */
    private static final float WIDE = 349, TALL = 220;

    static int label(int light) { return LABEL[light]; }
    static int soft(int light) { return SOFT[light]; }

    private final Bitmap picture;
    private final float px;
    private final boolean low;
    private final Paint paint = new Paint(Paint.FILTER_BITMAP_FLAG | Paint.DITHER_FLAG);
    private final RectF to = new RectF();

    Light(Context c, int light) { this(c, light, false); }

    /** {@code low}: on a card of one or two lines (3.9), its light wider and flatter, so its warm corner stays in sight. */
    Light(Context c, int light, boolean low) {
        this.low = low;
        BitmapFactory.Options o = new BitmapFactory.Options();
        o.inScaled = false;
        picture = BitmapFactory.decodeResource(c.getResources(), PICTURE[light], o);
        px = c.getResources().getDisplayMetrics().density;
    }

    @Override
    public void draw(Canvas canvas) {
        Rect b = getBounds();
        if (b.isEmpty()) return;
        canvas.save();
        canvas.clipRect(b);
        if (low) {
            float up = b.top - 8 * px;
            to.set(b.left, up, b.left + b.width() * 1.25f, Math.max(b.bottom, up + TALL / 2 * px));
        } else {
            to.set(b.left, b.top, b.left + Math.max(b.width(), WIDE * px), b.top + Math.max(b.height(), TALL * px));
        }
        canvas.drawBitmap(picture, null, to, paint);
        canvas.restore();
    }

    @Override public void setAlpha(int alpha) { paint.setAlpha(alpha); }
    @Override public void setColorFilter(ColorFilter cf) { paint.setColorFilter(cf); }
    @Override public int getOpacity() { return PixelFormat.OPAQUE; }
}
