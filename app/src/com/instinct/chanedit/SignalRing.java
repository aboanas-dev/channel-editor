package com.instinct.chanedit;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.View;
import android.view.animation.DecelerateInterpolator;

/**
 * "Signal lock" motion: rings spread out from the middle when a file is opened and
 * snap back in when it is saved. Purely decorative, drawn on a transparent overlay so
 * it never blocks a touch.
 */
public class SignalRing extends View {

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private float progress = -1f;
    private boolean inward;
    private int color = 0xFF2FD3B5;
    private Runnable done;
    private ValueAnimator anim;

    public SignalRing(Context c) {
        super(c);
        setClickable(false);
        setFocusable(false);
        paint.setStyle(Paint.Style.STROKE);
    }

    public void setColor(int c) { color = c; }

    /** Fires the animation; runs {@code done} on the UI thread at the end. */
    public void fire(boolean inward, Runnable done) {
        this.inward = inward;
        this.done = done;
        if (anim != null) anim.cancel();
        anim = ValueAnimator.ofFloat(0f, 1f);
        anim.setDuration(inward ? 620 : 900);
        anim.setInterpolator(new DecelerateInterpolator());
        anim.addUpdateListener(a -> { progress = (float) a.getAnimatedValue(); invalidate(); });
        anim.addListener(new android.animation.AnimatorListenerAdapter() {
            @Override public void onAnimationEnd(android.animation.Animator a) {
                progress = -1f;
                invalidate();
                if (SignalRing.this.done != null) {
                    Runnable r = SignalRing.this.done;
                    SignalRing.this.done = null;
                    r.run();
                }
            }
        });
        anim.start();
    }

    @Override
    protected void onDraw(Canvas c) {
        if (progress < 0) return;
        float cx = getWidth() / 2f, cy = getHeight() / 2f;
        float max = (float) Math.hypot(cx, cy) * 0.9f;
        float t = inward ? 1f - progress : progress;
        paint.setStrokeWidth(getResources().getDisplayMetrics().density * 2f);
        for (int i = 0; i < 3; i++) {
            float p = t - i * 0.12f;
            if (p <= 0 || p > 1) continue;
            paint.setColor(color);
            paint.setAlpha((int) (170 * (1f - p)));
            c.drawCircle(cx, cy, max * p, paint);
        }
        // the lock pulse in the middle
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(color);
        paint.setAlpha((int) (90 * (1f - Math.abs(0.5f - t) * 2f)));
        c.drawCircle(cx, cy, max * 0.16f * (inward ? 1.4f - t : t + 0.3f), paint);
        paint.setStyle(Paint.Style.STROKE);
    }
}
