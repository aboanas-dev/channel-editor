package com.instinct.chanedit;

import android.content.Context;
import android.graphics.*;
import android.view.View;

/** Round glossy social icon drawn in code (no image assets): WhatsApp. */
public class SocialIcon extends View {
    public static final int WHATSAPP = 0;
    private final int kind;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);

    public SocialIcon(Context c, int kind) { super(c); this.kind = kind; }

    @Override protected void onDraw(Canvas c) {
        float w = getWidth(), h = getHeight(), r = Math.min(w, h) / 2f - 3, cx = w / 2, cy = h / 2 - 1;
        float d = getResources().getDisplayMetrics().density;
        int top = 0xFF4EE17A, base = 0xFF1FAF4B, edge = 0xFF0B6B2C;
        p.setStyle(Paint.Style.FILL);
        p.setColor(0x66000000); c.drawCircle(cx, cy + 3 * d, r, p);
        p.setColor(edge); c.drawCircle(cx, cy + 2 * d, r, p);
        p.setShader(new LinearGradient(0, cy - r, 0, cy + r, top, base, Shader.TileMode.CLAMP));
        c.drawCircle(cx, cy, r, p); p.setShader(null);
        p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(d); p.setColor(0x66FFFFFF); c.drawCircle(cx, cy, r, p);
        p.setStyle(Paint.Style.FILL); p.setColor(0x33FFFFFF);
        c.drawOval(new RectF(cx - r * .7f, cy - r * .9f, cx + r * .7f, cy - r * .1f), p);
        p.setColor(Color.WHITE);
        {
            p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(2.2f * d);
            RectF o = new RectF(cx - r * .55f, cy - r * .55f, cx + r * .55f, cy + r * .55f);
            c.drawArc(o, 130, 280, false, p);
            Path t = new Path(); t.moveTo(cx - r * .62f, cy + r * .72f); t.lineTo(cx - r * .4f, cy + r * .3f); t.lineTo(cx - r * .1f, cy + r * .55f); t.close();
            p.setStyle(Paint.Style.FILL); c.drawPath(t, p);
            // handset
            p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(2.6f * d); p.setStrokeCap(Paint.Cap.ROUND);
            Path ph = new Path(); ph.moveTo(cx - r * .22f, cy - r * .2f); ph.quadTo(cx - r * .2f, cy + r * .25f, cx + r * .25f, cy + r * .22f);
            c.drawPath(ph, p);
        }
    }
}
