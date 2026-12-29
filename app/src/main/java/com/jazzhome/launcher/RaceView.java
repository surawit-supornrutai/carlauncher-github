package com.jazzhome.launcher;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Typeface;
import android.view.View;
import java.util.Locale;

/** A race car style display measured by GPS, with engine figures when an OBD2 reader is connected. Nothing is made up. */
final class RaceView extends View {
    private static final int LINE = 0xFF2A313D, TEXT = 0xFFF5F7FA, DIM = 0xFF98A2B3, GREEN = 0xFF35D07F, YELLOW = 0xFFFFD23F, RED = 0xFFFF3B45;
    private static final int LIGHTS = 32;
    private static final float FULL = 160, SPAN_MS = 60_000f;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path graph = new Path();
    private final Typeface digits = Typeface.create("sans-serif-condensed", Typeface.BOLD_ITALIC), words = Typeface.create("sans-serif-medium", Typeface.NORMAL);
    private final int color;
    private float bar, revs, dotX, dotY;
    private String note = "";

    RaceView(Context c, int color) { super(c); this.color = color; setKeepScreenOn(true); }

    void show(String note) { this.note = note; invalidate(); }

    @Override protected void onDraw(Canvas c) {
        // Drawn on a 1920x1080 sheet, stretched sideways only by moving the parts.
        float u = Math.min(getWidth() / 1920f, getHeight() / 1080f), w = getWidth() / u, h = getHeight() / u;
        c.drawColor(0xFF050608);
        c.save();
        c.scale(u, u);
        RaceMeter r = Drive.race;
        boolean live = Drive.fresh() && Drive.last.hasSpeed();
        float kmh = live ? TripMeter.shownKmh(Drive.last.getSpeed()) : 0;
        Float rpm = Obd.rpm(), water = Obd.water(), volt = Obd.volt();
        boolean moving = ease(kmh, rpm == null ? 0 : rpm, live ? r.sideG : 0, live ? r.forwardG : 0);

        lights(c, w, rpm != null);
        float mid = w / 2;
        say(c, live ? String.valueOf((int) kmh) : "--", mid - 10, 560, 370, TEXT, digits, Paint.Align.CENTER);
        say(c, live ? "km/h" : note, mid, 640, 46, DIM, words, Paint.Align.CENTER);

        if (rpm != null) say(c, String.format(Locale.US, "%,.0f rpm", rpm), mid, 712, 60, rpm >= Obd.REDLINE ? RED : TEXT, digits, Paint.Align.CENTER);

        gMeter(c, 300, 445, 215, r, live);

        float x = w - 520;
        tile(c, x, 220, 460, 138, "0-100 km/h", r.lastRun == 0 ? "--" : sec(r.lastRun), color);
        tile(c, x, 374, 222, 138, "ดีที่สุด", r.bestRun == 0 ? "--" : sec(r.bestRun), TEXT);
        tile(c, x + 238, 374, 222, 138, "TOP", String.valueOf(Math.round(r.topMps * 3.6f)), TEXT);
        if (water != null) tile(c, x, 528, 222, 138, "น้ำหล่อเย็น", Math.round(water) + "°C", Obd.hot() ? RED : TEXT);
        else tile(c, x, 528, 222, 138, "ความสูง", live && Drive.last.hasAltitude() ? Math.round(Drive.last.getAltitude()) + " m" : "--", TEXT);
        if (volt != null) tile(c, x + 238, 528, 222, 138, "แบตเตอรี่", String.format(Locale.US, "%.1f V", volt), TEXT);
        else tile(c, x + 238, 528, 222, 138, "ทิศ", live && kmh > 5 && Drive.last.hasBearing() ? compass(Drive.last.getBearing()) : "--", TEXT);

        graph(c, 60, 740, w - 120, h - 740 - 50, r);
        c.restore();
        if (moving) postInvalidateDelayed(40);
    }

    /** Moves the needle parts smoothly. The digits always show the measured value itself. */
    private boolean ease(float kmh, float rpm, float side, float forward) {
        float e = rpm - revs, a = kmh - bar, b = side - dotX, d = forward - dotY;
        revs += e * .4f; bar += a * .3f; dotX += b * .3f; dotY += d * .3f;
        return Math.abs(a) > .5f || Math.abs(e) > 20 || Math.abs(b) > .01f || Math.abs(d) > .01f;
    }

    /** Rev lights when the engine speed is known, else road speed. */
    private void lights(Canvas c, float w, boolean engine) {
        float left = 60, room = w - 120 - 340, one = room / LIGHTS; // the buttons are on the right
        float full = engine ? 8000 : FULL, now = engine ? revs : bar, green = engine ? 4500 : 80, yellow = engine ? Obd.REDLINE - 1 : 120;
        for (int i = 0; i < LIGHTS; i++) {
            float v = full * (i + 1) / LIGHTS;
            boolean on = now >= v - full / LIGHTS / 2;
            p.setStyle(Paint.Style.FILL);
            p.setColor(!on ? 0xFF161B23 : v <= green ? GREEN : v <= yellow ? YELLOW : RED);
            c.drawRoundRect(left + i * one, 50, left + (i + 1) * one - 8, 122, 10, 10, p);
            if ((i + 1) % 4 == 0) say(c, String.valueOf(Math.round(engine ? v / 1000 : v)), left + (i + 1) * one - 4, 160, 28, DIM, words, Paint.Align.RIGHT);
        }
        if (engine) say(c, "x1000 rpm", left, 160, 28, DIM, words, Paint.Align.LEFT);
    }

    private void gMeter(Canvas c, float x, float y, float r, RaceMeter m, boolean live) {
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(4);
        p.setColor(LINE);
        for (int i = 1; i <= 2; i++) c.drawCircle(x, y, r * i / 2, p); // 0.5 G and 1 G
        c.drawLine(x - r, y, x + r, y, p);
        c.drawLine(x, y - r, x, y + r, p);
        say(c, "0.5", x + 8, y - r / 2 - 8, 24, DIM, words, Paint.Align.LEFT);
        say(c, "1G", x + 8, y - r + 32, 24, DIM, words, Paint.Align.LEFT);
        // Like the feeling in the seat: braking throws the dot forward, a right turn throws it left.
        float dx = -dotX, dy = dotY, far = (float) Math.hypot(dx, dy);
        if (far > 1) { dx /= far; dy /= far; }
        p.setStyle(Paint.Style.FILL);
        p.setColor(live ? color : LINE);
        c.drawCircle(x + dx * r, y + dy * r, 24, p);
        String[] names = { "เร่ง", "เบรก", "ข้าง" };
        float[] tops = { m.topForward, m.topBrake, m.topSide };
        for (int i = 0; i < 3; i++) {
            float at = x + (i - 1) * 165;
            say(c, names[i], at - 8, y + r + 46, 28, DIM, words, Paint.Align.RIGHT);
            say(c, String.format(Locale.US, "%.2f", tops[i]), at, y + r + 46, 40, TEXT, digits, Paint.Align.LEFT);
        }
    }

    private void tile(Canvas c, float x, float y, float w, float h, String name, String value, int tint) {
        p.setStyle(Paint.Style.FILL);
        p.setColor(0xFF11151C);
        c.drawRoundRect(x, y, x + w, y + h, 18, 18, p);
        p.setColor(tint);
        c.drawRect(x, y + 26, x + 7, y + h - 26, p);
        say(c, name, x + 28, y + 44, 28, DIM, words, Paint.Align.LEFT);
        say(c, value, x + 28, y + 114, 66, TEXT, digits, Paint.Align.LEFT);
    }

    private void graph(Canvas c, float x, float y, float w, float h, RaceMeter r) {
        float top = Math.max(100, (float) Math.ceil(r.topMps * 3.6f / 50) * 50);
        p.setStyle(Paint.Style.FILL);
        p.setColor(0xFF0C1016);
        c.drawRect(x, y, x + w, y + h, p);
        p.setStrokeWidth(2);
        for (int v = 0; v <= top; v += 50) {
            float at = y + h - h * v / top;
            p.setColor(LINE);
            c.drawLine(x, at, x + w, at, p);
            if (v > 0) say(c, String.valueOf(v), x + 10, at + 30, 24, DIM, words, Paint.Align.LEFT);
        }
        say(c, "ความเร็ว 60 วินาทีล่าสุด", x + w - 12, y + 34, 26, DIM, words, Paint.Align.RIGHT);
        if (r.count < 2) return;
        long now = r.times[r.count - 1];
        graph.rewind();
        boolean pen = false;
        for (int i = 0; i < r.count; i++) {
            long ago = now - r.times[i];
            if (ago > SPAN_MS) continue;
            float px = x + w - w * ago / SPAN_MS, py = y + h - h * Math.min(top, r.speeds[i] * 3.6f) / top;
            if (pen && r.times[i] - r.times[i - 1] < 5_000) graph.lineTo(px, py); else graph.moveTo(px, py); // a gap stays a gap
            pen = true;
        }
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeJoin(Paint.Join.ROUND);
        p.setStrokeWidth(6);
        p.setColor(color);
        c.drawPath(graph, p);
    }

    private void say(Canvas c, String s, float x, float y, float size, int tint, Typeface face, Paint.Align side) {
        p.setStyle(Paint.Style.FILL);
        p.setColor(tint);
        p.setTypeface(face);
        p.setTextSize(size);
        p.setTextAlign(side);
        c.drawText(s, x, y, p);
    }

    private static String sec(float s) { return String.format(Locale.US, "%.1f s", s); }
    static String compass(float deg) { return new String[] { "N", "NE", "E", "SE", "S", "SW", "W", "NW" }[Math.round(deg / 45) % 8]; }
}
