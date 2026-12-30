package com.jazzhome.launcher;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.view.View;

/** One value as a thin ring with a number in it. */
final class RingView extends View {
    private static final float START = 140, SWEEP = 260;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF box = new RectF();
    private final Typeface thin = Typeface.create("sans-serif-light", Typeface.NORMAL), plain = Typeface.create("sans-serif", Typeface.NORMAL);
    private final int color;
    private Dial dial = Dial.AVERAGE;
    private String text = "";
    private Float value;

    RingView(Context c, int color) { super(c); this.color = color; }

    void show(Dial d) {
        Float v = d.value();
        String t = d.text(v);
        if (d == dial && t.equals(text)) return;
        dial = d; value = v; text = t;
        setContentDescription(d.name + " " + t + " " + d.unit(v));
        invalidate();
    }

    @Override protected void onDraw(Canvas c) {
        float w = getWidth(), h = getHeight(), r = Math.min(w, h * .86f) / 2 * .92f, x = w / 2, y = r * 1.08f, t = r * .085f;
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setStrokeWidth(t);
        box.set(x - r + t, y - r + t, x + r - t, y + r - t);
        p.setColor(0xFF2A2D34);
        c.drawArc(box, START, SWEEP, false, p);
        if (value != null) {
            float part = Math.max(0, Math.min(1, (value - dial.from) / (dial.to - dial.from)));
            p.setColor(dial.bad(value) ? 0xFFFF3B45 : color);
            if (part > .005f) c.drawArc(box, START, SWEEP * part, false, p);
        }
        p.setStyle(Paint.Style.FILL);
        p.setTextAlign(Paint.Align.CENTER);
        p.setColor(0xFFF5F7FA); p.setTypeface(thin); p.setTextSize(r * .62f);
        c.drawText(text, x, y + r * .2f, p);
        p.setColor(0xFF9AA1AD); p.setTypeface(plain); p.setTextSize(r * .21f);
        c.drawText(dial.unit(value), x, y + r * .52f, p);
        p.setTextSize(r * .27f);
        p.setColor(0xFFC9CED7);
        c.drawText(dial.name, x, y + r * 1.2f, p);
    }
}
