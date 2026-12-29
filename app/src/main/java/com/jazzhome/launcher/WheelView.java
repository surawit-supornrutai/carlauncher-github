package com.jazzhome.launcher;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.os.SystemClock;
import android.view.View;

/**
 * One wheel that turns. It lies exactly over the wheel in the car's picture and covers only that, so a slow unit redraws little.
 * From behind the rims cannot be seen: there the tread of the tyre moves instead.
 */
final class WheelView extends View {
    private static final float ROUND = 1.92f; // metres per turn of a 185/55 R16 tyre
    private static final int FRAME = 33, FORGET = 1_500;
    /** The pattern repeats every 72 degrees. Steps near half of that would look like standing still or turning back. */
    private static final float BIGGEST_STEP = 28;

    final float x, y, rx, ry;          // on the sheet of the drawing
    private final float lean;
    private final boolean flat, tread; // flat: the wheel of the side view, whose spokes have a slightly other shape
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG), pic = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final Path path = new Path();
    private Bitmap spokes;
    private float target, kmh, angle;
    private long told, drawn;

    WheelView(Context c, float x, float y, float rx, float ry, float lean, boolean flat, boolean tread) {
        super(c);
        this.x = x; this.y = y; this.rx = rx; this.ry = ry; this.lean = lean; this.flat = flat; this.tread = tread;
    }

    /** To be told again and again while driving; without news the wheel comes to rest by itself. */
    void roll(float speed) {
        target = speed;
        told = SystemClock.uptimeMillis();
        if (speed > 0 && drawn == 0) invalidate(); // else it is turning already
    }

    /** Degrees to turn in this time. True when slow; it levels off when fast, as no screen can show nine turns a second. */
    static float step(float kmh, long ms) {
        double turns = kmh / 3.6 / ROUND, seen = 2.2 * (1 - Math.exp(-turns / 2.2));
        return Math.min(BIGGEST_STEP, (float) (seen * 360 * ms / 1000));
    }

    @Override protected void onSizeChanged(int w, int h, int ow, int oh) {
        spokes = null;
        if (tread || w < 4) return;
        spokes = Bitmap.createBitmap(w, w, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(spokes);
        c.translate(w / 2f, w / 2f);
        float r = w / 2f, first = flat ? -.2f : .12f;
        p.setStyle(Paint.Style.FILL);
        for (int k = 0; k < 5; k++) {
            float a = (float) (2 * Math.PI * k / 5) + first;
            if (flat) {
                blade(c, r, a, a, a + .24f, a + .35f, 0xFFE3E7ED);
                blade(c, r, a + .32f, a + .3f, a + .54f, a + .55f, 0xFFAAB1BE);
            } else {
                blade(c, r, a - .1f, a - .07f, a - .32f, a - .55f, 0xFFE3E7ED);
                blade(c, r, a + .1f, a + .07f, a + .32f, a + .55f, 0xFF8A92A2);
            }
        }
    }

    private void blade(Canvas c, float r, float a, float b, float d, float e, int color) {
        path.rewind();
        path.moveTo(r * .2f * (float) Math.sin(a), -r * .2f * (float) Math.cos(a));
        path.lineTo(r * .95f * (float) Math.sin(b), -r * .95f * (float) Math.cos(b));
        path.lineTo(r * .95f * (float) Math.sin(d), -r * .95f * (float) Math.cos(d));
        path.lineTo(r * .2f * (float) Math.sin(e), -r * .2f * (float) Math.cos(e));
        path.close();
        p.setColor(color);
        c.drawPath(path, p);
    }

    @Override protected void onDraw(Canvas c) {
        long now = SystemClock.uptimeMillis();
        float want = now - told > FORGET ? 0 : target;
        if (drawn != 0) {
            long ms = Math.min(100, now - drawn);
            kmh += (want - kmh) * Math.min(1, ms / 350f);
            if (want == 0 && kmh < 1) kmh = 0;
            angle = (angle + step(kmh, ms)) % 360;
        }
        drawn = now;
        paint(c, angle, kmh);
        if (kmh > 0 || want > 0) postInvalidateDelayed(FRAME); else drawn = 0;
    }

    /** The car looks to the left, so forward is against the clock. */
    void paint(Canvas c, float angle, float kmh) {
        if (tread) { tread(c, angle); return; }
        if (spokes == null) return;
        float w = getWidth(), r = w / 2;
        c.save();
        c.translate(r, r);
        c.rotate(lean);
        c.scale(rx / Math.max(rx, ry), ry / Math.max(rx, ry));
        p.setStyle(Paint.Style.FILL);
        p.setColor(0xFF101116);
        c.drawCircle(0, 0, r * .962f, p);
        float fast = Math.max(0, Math.min(1, (kmh - 15) / 65));
        int copies = fast > 0 ? 5 : 1;
        for (int i = copies - 1; i >= 0; i--) { // the faster, the wider and paler its trail
            pic.setAlpha(Math.round(i == 0 ? 255 * (1 - .62f * fast) : 105 * fast));
            c.save();
            c.rotate(-angle + i * 14.4f * fast);
            c.drawBitmap(spokes, -r, -r, pic);
            c.restore();
        }
        p.setColor(0xFFC9CED8);
        c.drawCircle(0, 0, r * .205f, p);
        p.setColor(0xFF22242B);
        c.drawCircle(0, 0, r * .172f, p);
        c.restore();
    }

    private void tread(Canvas c, float angle) {
        if (angle == 0) return; // the picture has its own lines
        float one = getWidth() / (rx * 2);
        c.save();
        c.scale(one, one);
        path.rewind(); // the part of the tyre below the bumper
        path.moveTo(4, 0); path.lineTo(116, 0); path.lineTo(113, 88); path.quadTo(98, 112, 56, 111); path.quadTo(12, 107, 4, 84); path.close();
        c.clipPath(path);
        p.setStyle(Paint.Style.STROKE);
        p.setColor(0xFF3F4552);
        float move = angle * .18f % 14;
        for (float a = 14 - move; a <= 90; a += 14) {
            float high = 160 * (float) Math.sin(Math.toRadians(a)) - 48;
            p.setStrokeWidth(2 + 6 * (float) Math.cos(Math.toRadians(a)));
            c.drawLine(0, high, rx * 2, high, p);
        }
        c.restore();
    }
}
