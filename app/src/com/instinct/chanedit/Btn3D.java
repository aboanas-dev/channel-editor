package com.instinct.chanedit;

import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.*;
import android.widget.Button;

/** Glossy 3D push button: dark base edge, lit gradient face, top gloss; face sinks when pressed. */
public class Btn3D extends Button {
    public Btn3D(Context c, String text, int base) {
        super(c);
        float d = c.getResources().getDisplayMetrics().density;
        setText(text); setAllCaps(false); setTextColor(Color.WHITE); setTextSize(11.5f);
        setTypeface(Typeface.DEFAULT_BOLD); setMaxLines(2);
        setShadowLayer(2 * d, 0, 1.5f * d, 0xAA000000);
        setStateListAnimator(null);
        setBackground(new StateListDrawable() {{
            addState(new int[]{android.R.attr.state_pressed}, make(d, base, true));
            addState(new int[]{}, make(d, base, false));
        }});
        int lr = (int) (3 * d);
        setPadding(lr, (int) (2 * d), lr, (int) (8 * d));
    }

    private static int shade(int c, float f) {
        float[] hsv = new float[3]; Color.colorToHSV(c, hsv);
        hsv[2] = Math.max(0, Math.min(1, hsv[2] * f)); return Color.HSVToColor(hsv);
    }

    private static Drawable make(float d, int base, boolean pressed) {
        float r = 14 * d;
        GradientDrawable shadow = new GradientDrawable();
        shadow.setColor(0x66000000); shadow.setCornerRadius(r);
        GradientDrawable edge = new GradientDrawable();
        edge.setColor(shade(base, .55f)); edge.setCornerRadius(r);
        GradientDrawable face = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{shade(base, 1.25f), base, shade(base, .82f)});
        face.setCornerRadius(r); face.setStroke((int) Math.max(1, d), 0x55FFFFFF);
        GradientDrawable gloss = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{0x66FFFFFF, 0x00FFFFFF});
        gloss.setCornerRadius(r * .8f);
        LayerDrawable ld = new LayerDrawable(new Drawable[]{shadow, edge, face, gloss});
        int dep = (int) (6 * d);          // 3D depth
        int sink = pressed ? dep - (int) (1 * d) : 0;
        ld.setLayerInset(0, (int) (1 * d), (int) (3 * d), (int) (1 * d), 0);
        ld.setLayerInset(1, 0, dep > 0 ? (int) (2 * d) + sink / 2 : 0, 0, 0);
        ld.setLayerInset(2, 0, sink, 0, dep - sink);
        ld.setLayerInset(3, (int) (5 * d), sink + (int) (2 * d), (int) (5 * d), (int) (28 * d) - sink + dep - sink);
        return ld;
    }
}
