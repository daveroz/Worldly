package app.currencyexchange.widget;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;

/**
 * The app's picture ({@code ground.webp}, as {@link StageView} has it behind the pages) as the ground of the converter's
 * answer: its top, as wide as the card, under a shade so ecru reads all over it, with the card's upper corners.
 */
final class Light extends Drawable {
    private final Bitmap picture;
    private final float radius;
    private final Paint paint = new Paint(Paint.FILTER_BITMAP_FLAG | Paint.DITHER_FLAG), shade = new Paint();
    private final RectF to = new RectF();
    private final android.graphics.Path shape = new android.graphics.Path();

    Light(Context c) {
        BitmapFactory.Options o = new BitmapFactory.Options();
        o.inScaled = false;
        picture = BitmapFactory.decodeResource(c.getResources(), R.drawable.ground, o);
        radius = Theme.dp(c, Theme.R);
    }

    @Override
    protected void onBoundsChange(Rect b) {
        shape.rewind();
        shape.addRoundRect(new RectF(b), new float[]{radius, radius, radius, radius, 0, 0, 0, 0}, android.graphics.Path.Direction.CW);
        to.set(b.left, b.top, b.right, b.top + b.width() * (float) picture.getHeight() / picture.getWidth());
        shade.setShader(new LinearGradient(b.left, 0, b.right, 0, 0xB3020B0B, 0x59020B0B, Shader.TileMode.CLAMP));
    }

    @Override
    public void draw(Canvas canvas) {
        Rect b = getBounds();
        if (b.isEmpty()) return;
        canvas.save();
        canvas.clipPath(shape);
        canvas.drawBitmap(picture, null, to, paint);
        canvas.drawRect(b, shade);
        canvas.restore();
    }

    @Override public void setAlpha(int alpha) { paint.setAlpha(alpha); }
    @Override public void setColorFilter(ColorFilter cf) { paint.setColorFilter(cf); }
    @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
}
