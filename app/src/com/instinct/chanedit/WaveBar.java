package com.instinct.chanedit;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.view.View;

/** Indeterminate progress drawn as a travelling signal wave instead of a spinner. */
public class WaveBar extends View {

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private long start = 0;
    private int color = 0xFF2FD3B5;

    public WaveBar(Context c) {
        super(c);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(c.getResources().getDisplayMetrics().density * 2.5f);
        paint.setStrokeCap(Paint.Cap.ROUND);
    }

    public void setColor(int c) { color = c; invalidate(); }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        start = System.currentTimeMillis();
        postInvalidateOnAnimation();
    }

    @Override
    protected void onDraw(Canvas c) {
        if (start == 0) start = System.currentTimeMillis();
        float t = (System.currentTimeMillis() - start) / 1000f;
        float w = getWidth(), h = getHeight();
        if (w <= 0) return;
        float amp = h * 0.28f, mid = h / 2f;
        float phase = (t * 1.6f) % 1f;
        paint.setColor(color);
        paint.setAlpha(220);
        path.reset();
        for (int i = 0; i <= 60; i++) {
            float x = w * i / 60f;
            float y = mid + (float) Math.sin((i / 60f * 6.0f) - t * 5.0f) * amp
                    * (0.35f + 0.65f * envelope(i / 60f, phase));
            if (i == 0) path.moveTo(x, y); else path.lineTo(x, y);
        }
        c.drawPath(path, paint);
        postInvalidateOnAnimation();
    }

    /** A soft moving window so the wave looks like a packet travelling along the bar. */
    private static float envelope(float x, float phase) {
        float d = Math.abs(x - phase);
        d = Math.min(d, 1f - d);
        return Math.max(0f, 1f - d * 3.2f);
    }
}
