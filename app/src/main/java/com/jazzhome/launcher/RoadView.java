package com.jazzhome.launcher;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Shader;
import android.os.SystemClock;
import android.view.View;

/** A dark road seen from behind the car. Its lines come nearer while the car drives. */
final class RoadView extends View {
    private static final int LINES = 5, FRAME = 33, FORGET = 1_500;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private Shader ground, edge;
    private float target, kmh, move;
    private long told, drawn;

    RoadView(Context c) { super(c); }

    /** To be told again and again while driving; without news the road comes to rest by itself. */
    void roll(float speed) {
        target = speed;
        told = SystemClock.uptimeMillis();
        if (speed > 0 && drawn == 0) invalidate();
    }

    /** How many lines pass in this time. It levels off when fast, or the lines would seem to run backwards. */
    static float step(float kmh, long ms) { return Math.min(.35f, (float) (3.2 * (1 - Math.exp(-kmh / 60)) * ms / 1000)); }

    @Override protected void onSizeChanged(int w, int h, int ow, int oh) {
        ground = new LinearGradient(0, 0, 0, h, 0x0020242C, 0xFF20242C, Shader.TileMode.CLAMP);
        edge = new LinearGradient(0, 0, 0, h, 0x00FFFFFF, 0xB0FFFFFF, Shader.TileMode.CLAMP);
    }

    /** 0 is far away, 1 is at the lower edge. */
    private static float near(float t) { return t * t * t; }

    @Override protected void onDraw(Canvas c) {
        long now = SystemClock.uptimeMillis();
        float want = now - told > FORGET ? 0 : target;
        if (drawn != 0) {
            long ms = Math.min(100, now - drawn);
            kmh += (want - kmh) * Math.min(1, ms / 350f);
            if (want == 0 && kmh < 1) kmh = 0;
            move = (move + step(kmh, ms)) % 1;
        }
        drawn = now;
        float w = getWidth(), h = getHeight(), mid = w / 2, far = w * .09f, wide = w * .47f;
        p.setStyle(Paint.Style.FILL);
        p.setColor(0xFFFFFFFF);
        p.setShader(ground);
        band(c, mid - far, mid + far, mid - wide, mid + wide, 0, h);
        p.setShader(edge);
        band(c, mid - far, mid - far * .93f, mid - wide, mid - wide * .965f, 0, h);
        band(c, mid + far * .93f, mid + far, mid + wide * .965f, mid + wide, 0, h);
        for (int side = -1; side <= 1; side += 2) for (int i = 0; i < LINES; i++) { // the car keeps its lane between two rows of lines
            float a = near((i + move) / LINES), b = near((i + move + .45f) / LINES);
            if (b > 1) b = 1;
            float xa = mid + side * (far + (wide - far) * a) * .5f, xb = mid + side * (far + (wide - far) * b) * .5f;
            float ta = w * (.002f + .010f * a), tb = w * (.002f + .010f * b);
            band(c, xa - ta, xa + ta, xb - tb, xb + tb, h * a, h * b);
        }
        p.setShader(null);
        if (kmh > 0 || want > 0) postInvalidateDelayed(FRAME); else drawn = 0;
    }

    private void band(Canvas c, float l1, float r1, float l2, float r2, float top, float bottom) {
        path.rewind();
        path.moveTo(l1, top); path.lineTo(r1, top); path.lineTo(r2, bottom); path.lineTo(l2, bottom); path.close();
        c.drawPath(path, p);
    }
}
