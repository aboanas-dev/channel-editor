package com.instinct.chanedit;

import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;

/**
 * Our own surface shape: a flat plate with two opposite corners cut at 45 degrees
 * (like a circuit-board edge) instead of soft rounded glass. Optional thick bottom
 * edge gives buttons a physical press, and an optional hairline outline for the
 * secondary style.
 */
public class Chamfer extends Drawable {

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private final RectF rect = new RectF();
    private int fill;
    private int edgeColor;
    private float edgeWidth;
    private float cut;
    private float bottom;
    private float corner;

    public Chamfer(int fill, int edgeColor, float edgeWidthPx, float cutPx, float bottomPx) {
        this.fill = fill;
        this.edgeColor = edgeColor;
        this.edgeWidth = edgeWidthPx;
        this.cut = cutPx;
        this.bottom = bottomPx;
        this.corner = cutPx * 0.35f;
    }

    public Chamfer fill(int c) { fill = c; invalidateSelf(); return this; }
    public Chamfer edge(int c, float w) { edgeColor = c; edgeWidth = w; invalidateSelf(); return this; }
    public Chamfer bottom(float px) { bottom = px; invalidateSelf(); return this; }

    public static int darken(int color, float f) {
        int a = Color.alpha(color);
        int r = (int) (Color.red(color) * f), g = (int) (Color.green(color) * f), b = (int) (Color.blue(color) * f);
        return Color.argb(a, Math.min(255, r), Math.min(255, g), Math.min(255, b));
    }

    public static int mix(int a, int b, float t) {
        return Color.argb(
                (int) (Color.alpha(a) + (Color.alpha(b) - Color.alpha(a)) * t),
                (int) (Color.red(a) + (Color.red(b) - Color.red(a)) * t),
                (int) (Color.green(a) + (Color.green(b) - Color.green(a)) * t),
                (int) (Color.blue(a) + (Color.blue(b) - Color.blue(a)) * t));
    }

    @Override
    public void draw(Canvas c) {
        RectF b = rect;
        b.set(getBounds());
        float inset = edgeWidth / 2f;
        b.inset(inset, inset);
        build(b);
        if (bottom > 0) {
            c.save();
            c.clipPath(path);
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(darken(fill, 0.72f));
            c.drawRect(b.left, b.bottom - bottom, b.right, b.bottom, paint);
            c.restore();
        }
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(fill);
        c.drawPath(path, paint);
        if (edgeWidth > 0) {
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(edgeWidth);
            paint.setColor(edgeColor);
            c.drawPath(path, paint);
        }
    }

    private void build(RectF b) {
        path.reset();
        float k = Math.min(cut, Math.min(b.width(), b.height()) / 2f);
        float r = Math.min(corner, k);
        path.moveTo(b.left + k, b.top);
        path.lineTo(b.right - r, b.top);
        path.quadTo(b.right, b.top, b.right, b.top + r);
        path.lineTo(b.right, b.bottom - k);
        path.lineTo(b.right - k, b.bottom);
        path.lineTo(b.left + r, b.bottom);
        path.quadTo(b.left, b.bottom, b.left, b.bottom - r);
        path.lineTo(b.left, b.top + k);
        path.close();
    }

    @Override public void setAlpha(int alpha) { paint.setAlpha(alpha); }
    @Override public void setColorFilter(android.graphics.ColorFilter cf) { paint.setColorFilter(cf); }
    @Override public int getOpacity() { return android.graphics.PixelFormat.TRANSLUCENT; }
}
