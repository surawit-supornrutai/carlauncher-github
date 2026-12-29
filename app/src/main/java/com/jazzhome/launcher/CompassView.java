package com.jazzhome.launcher;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.view.View;

/** A strip that slides under a fixed mark. The direction comes from GPS, so it is known only after driving. */
final class CompassView extends View {
    private static final String[] NAMES = { "N", "NE", "E", "SE", "S", "SW", "W", "NW" };
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path mark = new Path();
    private final int text, accent;
    private final boolean below; // mark below the strip, pointing up
    private float degrees = Float.NaN;

    CompassView(Context c, int text, int accent, boolean below) { super(c); this.text = text; this.accent = accent; this.below = below; }

    void show(float d) {
        if (Float.compare(d, degrees) == 0) return;
        degrees = d;
        invalidate();
    }

    @Override protected void onDraw(Canvas c) {
        float w = getWidth(), h = getHeight(), mid = w / 2, one = w / 110; // about 110 degrees fit
        float size = h * .36f, top = below ? h * .42f : 0, bottom = below ? h * .66f : h * .3f;
        p.setTextAlign(Paint.Align.CENTER);
        p.setTextSize(size);
        p.setFakeBoldText(true);
        if (Float.isNaN(degrees)) { p.setColor(text & 0xFFFFFF | 0x99000000); c.drawText("- -", mid, below ? h * .32f : h * .75f, p); }
        else for (int d = (int) Math.ceil((degrees - 55) / 5) * 5; d <= degrees + 55; d += 5) {
            float x = mid + (d - degrees) * one;
            int k = Math.floorMod(d, 360);
            boolean big = k % 45 == 0;
            p.setColor(big ? text : text & 0xFFFFFF | 0xAA000000);
            p.setStrokeWidth(Math.max(1.5f, h * .035f));
            c.drawLine(x, big ? top : top + (below ? (bottom - top) * .4f : 0), x, big ? bottom : below ? bottom : bottom * .6f, p);
            if (big && x > size && x < w - size) c.drawText(NAMES[k / 45], x, below ? h * .32f : h * .75f, p);
        }
        p.setColor(accent);
        float a = h * .13f;
        mark.rewind();
        if (below) { mark.moveTo(mid, h * .7f); mark.lineTo(mid - a, h * .95f); mark.lineTo(mid + a, h * .95f); }
        else { mark.moveTo(mid, h * .34f); mark.lineTo(mid - a, 0); mark.lineTo(mid + a, 0); }
        mark.close();
        c.drawPath(mark, p);
    }
}
