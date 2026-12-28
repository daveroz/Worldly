package app.currencyexchange.widget;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;
import android.os.SystemClock;

/**
 * The app's picture ({@link Silk}, as {@link StageView} has it behind the pages) as the ground of the converter's
 * answer: its top, as wide as the card, under a shade so ecru reads all over it, with the card's upper corners.
 * It moves while the card shows.
 */
final class Light extends Drawable {
    private final Silk silk;
    private final float radius;
    private final Paint shade = new Paint();
    private final Runnable frame = this::frame;
    private boolean going;
    private final android.graphics.Path shape = new android.graphics.Path();

    Light(Context c) {
        silk = new Silk(c);
        radius = Theme.dp(c, Theme.R);
    }

    @Override
    protected void onBoundsChange(Rect b) {
        shape.rewind();
        shape.addRoundRect(new RectF(b), new float[]{radius, radius, radius, radius, 0, 0, 0, 0}, android.graphics.Path.Direction.CW);
        shade.setShader(new LinearGradient(b.left, 0, b.right, 0, 0xBF050404, 0xA6050404, Shader.TileMode.CLAMP));
    }

    @Override
    public void draw(Canvas canvas) {
        Rect b = getBounds();
        if (b.isEmpty()) return;
        canvas.save();
        canvas.clipPath(shape);
        canvas.translate(b.left, b.top);
        silk.draw(canvas, b.width(), b.height());
        canvas.translate(-b.left, -b.top);
        canvas.drawRect(b, shade);
        canvas.restore();
        if (!going && isVisible() && silk.alive()) {
            going = true;
            scheduleSelf(frame, SystemClock.uptimeMillis() + Silk.EVERY);
        }
    }

    private void frame() {
        going = false;
        silk.pass(SystemClock.uptimeMillis());
        invalidateSelf(); // drawn, it asks for the next
    }

    @Override public void setAlpha(int alpha) { }
    @Override public void setColorFilter(ColorFilter cf) { }
    @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
}
