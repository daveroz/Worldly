package app.currencyexchange.widget;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;
import android.view.View;
import android.widget.ScrollView;

/**
 * The room behind the app's pages: the picture (ground.webp, from tools/ground.py) corner to corner from the top of the
 * screen, down to halfway of the page's seam (its switch, or its main button), where the solid ground rises over it with
 * Nova's one curve. Scrolled, the page goes up over it and the picture drifts after it a fifth as far.
 */
final class StageView extends View {
    private final Bitmap picture;
    private final Paint paint = new Paint(Paint.FILTER_BITMAP_FLAG | Paint.DITHER_FLAG), shade = new Paint(), solid = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF to = new RectF();
    private final int[] at = new int[2], mine = new int[2];
    private ScrollView page;
    private View seam;

    StageView(Context context) {
        super(context);
        BitmapFactory.Options o = new BitmapFactory.Options();
        o.inScaled = false;
        picture = BitmapFactory.decodeResource(getResources(), R.drawable.ground, o);
        solid.setColor(Theme.BG);
    }

    /** The page in front and what its picture ends behind. */
    void follow(ScrollView page, View seam) {
        this.page = page;
        this.seam = seam;
        invalidate();
    }

    /** Kept for the screen's lifecycle. */
    void setRunning(boolean run) { }

    @Override
    protected void onSizeChanged(int w, int h, int ow, int oh) {
        shade.setShader(new LinearGradient(0, 0, w * 0.75f, 0, 0x6B000000, 0, Shader.TileMode.CLAMP));
    }

    @Override
    protected void onDraw(Canvas c) {
        c.drawColor(Theme.BG);
        if (page == null || seam == null || seam.getHeight() == 0) return;
        float px = getResources().getDisplayMetrics().density, r = Theme.R * px;
        android.graphics.Rect b = new android.graphics.Rect();
        seam.getDrawingRect(b);
        page.offsetDescendantRectToMyCoords(seam, b);
        float foot = b.exactCenterY() - page.getScrollY();
        if (foot <= 0) return;
        float up = page.getScrollY() / 5f;
        to.set(0, -up, getWidth(), -up + getWidth() * (float) picture.getHeight() / picture.getWidth());
        c.save();
        c.clipRect(0, 0, getWidth(), foot + r);
        c.drawBitmap(picture, null, to, paint);
        c.drawRect(0, 0, getWidth(), foot + r, shade);
        c.restore();
        c.drawRoundRect(0, foot, getWidth(), foot + 4 * r, r, r, solid);
    }
}
