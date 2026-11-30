package com.instinct.chanedit;

import android.content.Context;
import android.graphics.*;
import android.view.View;
import java.util.Random;

/** Deep-space background: gradient, stars, glowing moon with craters, ringed planet, orbiting satellite. */
public class SpaceView extends View {
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private float[] sx, sy, sr; private int[] sa;

    public SpaceView(Context c) {
        super(c);
        Random r = new Random(7);
        int n = 140;
        sx = new float[n]; sy = new float[n]; sr = new float[n]; sa = new int[n];
        for (int i = 0; i < n; i++) {
            sx[i] = r.nextFloat(); sy[i] = r.nextFloat();
            sr[i] = 0.6f + r.nextFloat() * 1.6f; sa[i] = 90 + r.nextInt(165);
        }
    }

    @Override protected void onDraw(Canvas c) {
        float w = getWidth(), h = getHeight(), d = getResources().getDisplayMetrics().density;
        p.setShader(new LinearGradient(0, 0, 0, h, new int[]{0xFF02030F, 0xFF0B1240, 0xFF1B1055, 0xFF05081F},
                new float[]{0f, .45f, .75f, 1f}, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, w, h, p);
        // nebula glows
        glow(c, w * .15f, h * .35f, w * .6f, 0x556A2CD8);
        glow(c, w * .95f, h * .7f, w * .7f, 0x4400A3C4);
        p.setShader(null);
        for (int i = 0; i < sx.length; i++) {
            p.setColor(Color.argb(sa[i], 255, 255, 255));
            c.drawCircle(sx[i] * w, sy[i] * h, sr[i] * d * .8f, p);
        }
        // ringed planet (bottom-left)
        float px = w * .12f, py = h * .86f, pr = w * .13f;
        p.setShader(new RadialGradient(px - pr * .3f, py - pr * .3f, pr * 1.3f,
                new int[]{0xFFFFB86B, 0xFFE0592A, 0xFF5A1B4F}, null, Shader.TileMode.CLAMP));
        c.drawCircle(px, py, pr, p);
        p.setShader(null);
        p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(3 * d); p.setColor(0xAAFFD9A0);
        c.save(); c.rotate(-20, px, py);
        c.drawOval(new RectF(px - pr * 1.8f, py - pr * .45f, px + pr * 1.8f, py + pr * .45f), p);
        c.restore(); p.setStyle(Paint.Style.FILL);
        // moon (top-right)
        float mx = w * .24f, my = h * .075f, mr = w * .075f;
        glow(c, mx, my, mr * 2.6f, 0x66BFD4FF);
        p.setShader(new RadialGradient(mx - mr * .35f, my - mr * .35f, mr * 1.5f,
                new int[]{0xFFFFFFFF, 0xFFD5DAE8, 0xFF8890A8}, null, Shader.TileMode.CLAMP));
        c.drawCircle(mx, my, mr, p); p.setShader(null);
        p.setColor(0x33606880);
        c.drawCircle(mx - mr * .35f, my + mr * .2f, mr * .22f, p);
        c.drawCircle(mx + mr * .3f, my - mr * .3f, mr * .15f, p);
        c.drawCircle(mx + mr * .25f, my + mr * .45f, mr * .27f, p);
        // satellite (top-left) with orbit arc
        float sx0 = w * .55f, sy0 = h * .04f;
        p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(1.2f * d); p.setColor(0x558FD3FF);
        p.setPathEffect(new DashPathEffect(new float[]{8 * d, 6 * d}, 0));
        c.drawArc(new RectF(w * .1f, -h * .06f, w * 1.0f, h * .09f), 0, 180, false, p);
        p.setPathEffect(null); p.setStyle(Paint.Style.FILL);
        c.save(); c.translate(sx0, sy0); c.rotate(-25);
        float u = 5 * d;
        p.setColor(0xFF2F6FED);
        c.drawRect(-u * 4.2f, -u * .9f, -u * 1.2f, u * .9f, p);
        c.drawRect(u * 1.2f, -u * .9f, u * 4.2f, u * .9f, p);
        p.setColor(0xFF9CC4FF);
        for (int i = 1; i < 3; i++) {
            c.drawRect(-u * 4.2f + i * u, -u * .9f, -u * 4.2f + i * u + 1.2f, u * .9f, p);
            c.drawRect(u * 1.2f + i * u, -u * .9f, u * 1.2f + i * u + 1.2f, u * .9f, p);
        }
        p.setShader(new LinearGradient(-u, -u, u, u, 0xFFF5D76E, 0xFFB8892B, Shader.TileMode.CLAMP));
        c.drawRoundRect(new RectF(-u * 1.2f, -u * 1.1f, u * 1.2f, u * 1.1f), u * .3f, u * .3f, p);
        p.setShader(null); p.setColor(0xFFDDE6F5);
        c.drawRect(-1, -u * 2.2f, 1, -u * 1.1f, p); c.drawCircle(0, -u * 2.4f, u * .5f, p);
        c.restore();
    }

    private void glow(Canvas c, float x, float y, float r, int color) {
        p.setShader(new RadialGradient(x, y, r, color, color & 0x00FFFFFF, Shader.TileMode.CLAMP));
        c.drawCircle(x, y, r, p); p.setShader(null);
    }
}
