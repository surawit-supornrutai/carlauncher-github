package com.jazzhome.launcher;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.view.View;

/** Round speedometer. No reading is shown as dashes, never as zero. */
final class GaugeView extends View {
    private static final float START = 145, SWEEP = 250, FULL = 160;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF box = new RectF();
    private final int color;
    private Integer kmh;
    private String note = "";

    GaugeView(Context c, int color) { super(c); this.color = color; }

    void show(Integer kmh, String note) {
        if (java.util.Objects.equals(kmh, this.kmh) && note.equals(this.note)) return;
        this.kmh = kmh;
        this.note = note;
        setContentDescription(kmh == null ? note : kmh + " กม./ชม.");
        invalidate();
    }

    @Override protected void onDraw(Canvas c) {
        float cx = getWidth() / 2f, r = Math.min(getWidth() / 2f, getHeight() / 1.82f) * .93f, cy = getHeight() / 2f + r * .1f;
        float w = r * .085f;
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setStrokeWidth(w);
        box.set(cx - r + w, cy - r + w, cx + r - w, cy + r - w);
        p.setColor(0xFF232A36);
        c.drawArc(box, START, SWEEP, false, p);
        if (kmh != null && kmh > 0) {
            p.setColor(color);
            c.drawArc(box, START, SWEEP * Math.min(kmh, FULL) / FULL, false, p);
        }
        p.setStrokeWidth(r * .012f);
        for (int v = 0; v <= FULL; v += 20) {
            double a = Math.toRadians(START + SWEEP * v / FULL);
            float x = (float) Math.cos(a), y = (float) Math.sin(a);
            p.setColor(0xFF667085);
            c.drawLine(cx + x * r * .80f, cy + y * r * .80f, cx + x * r * .74f, cy + y * r * .74f, p);
        }
        p.setStyle(Paint.Style.FILL);
        p.setTextAlign(Paint.Align.CENTER);
        p.setColor(0xFFF5F7FA);
        p.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        p.setTextSize(r * .68f);
        c.drawText(kmh == null ? "--" : String.valueOf(kmh), cx, cy + r * .2f, p);
        p.setTypeface(Typeface.DEFAULT);
        p.setColor(0xFF98A2B3);
        p.setTextSize(r * .13f);
        c.drawText("กม./ชม.", cx, cy + r * .45f, p);
        p.setTextSize(r * .115f);
        c.drawText(note, cx, cy + r * .72f, p);
    }
}
