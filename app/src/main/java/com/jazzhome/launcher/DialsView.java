package com.jazzhome.launcher;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.os.SystemClock;
import android.view.GestureDetector;
import android.view.MotionEvent;
import android.view.View;
import java.util.List;
import java.util.function.IntConsumer;

/** Round gauges: six big ones, or with an OBD2 reader also a page with all of them. The faces are painted once; only needles and digits move. */
final class DialsView extends View {
    private static final int TEXT = 0xFFF5F7FA, DIM = 0xFF98A2B3, RED = 0xFFFF3B45, BLUE = 0xFF35C2FF;
    private static final float START = 150, SWEEP = 240, HEAD = 84, R = 134;
    private static final long WAVE_MS = 1_100;
    /** Lowest and highest since the page was cleared. They outlive the page, not the app. */
    private static final float[] least = new float[Dial.values().length], most = new float[Dial.values().length];
    static { forget(); }

    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG), pic = new Paint(Paint.FILTER_BITMAP_FLAG);
    private final RectF box = new RectF();
    private final Path path = new Path();
    private final Typeface strong = Typeface.create("sans-serif-medium", Typeface.NORMAL);
    private final float[] needle = new float[Dial.values().length];
    private final GestureDetector touch;
    private final long opened = SystemClock.uptimeMillis();
    private List<Dial> dials;
    private Bitmap faces;
    private boolean all, red;
    private String note = "", time = "";
    private float u = 1, w = 1280, h = 720;

    DialsView(Context c, boolean all, IntConsumer tapped, Runnable turned) {
        super(c);
        this.all = all;
        red = Prefs.redDials(c);
        for (Dial d : Dial.values()) needle[d.ordinal()] = d.from;
        setKeepScreenOn(true);
        touch = new GestureDetector(c, new GestureDetector.SimpleOnGestureListener() {
            @Override public boolean onDown(MotionEvent e) { return true; }
            @Override public boolean onSingleTapUp(MotionEvent e) { int i = at(e.getX(), e.getY()); if (i >= 0 && !many()) tapped.accept(i); return true; }
            @Override public boolean onFling(MotionEvent a, MotionEvent b, float vx, float vy) { if (Math.abs(vx) > Math.abs(vy) * 1.5f) turned.run(); return true; }
        });
        choose();
    }

    static void forget() { java.util.Arrays.fill(least, Float.MAX_VALUE); java.util.Arrays.fill(most, -Float.MAX_VALUE); }

    @Override public boolean onTouchEvent(MotionEvent e) { return touch.onTouchEvent(e); }
    @Override protected void onAttachedToWindow() { super.onAttachedToWindow(); Obd.want(Dial.asks(dials)); }
    @Override protected void onDetachedFromWindow() { Obd.want(); super.onDetachedFromWindow(); }
    @Override protected void onSizeChanged(int a, int b, int c, int d) { u = Math.min(a / 1280f, b / 720f); if (u <= 0) u = 1; w = a / u; h = b / u; faces = null; }

    /** The reader may have come or gone since the last time. */
    private void choose() {
        List<Dial> now = all && Dial.withEngine() ? new java.util.ArrayList<>(Dial.small()) : Dial.big(getContext());
        if (now.equals(dials)) return;
        dials = now;
        faces = null;
        if (isAttachedToWindow()) Obd.want(Dial.asks(dials));
        invalidate();
    }

    void show(String note, String time) { this.note = note; this.time = time; choose(); invalidate(); }
    List<Dial> shown() { return dials; }

    private boolean many() { return all && Dial.withEngine(); }
    private int across() { return many() ? 5 : 3; }
    private float high() { return (h - HEAD) / (many() ? 3 : 2); }
    private float size() { return many() ? Math.min(w / 10 - 14, high() / 2 - 31) : Math.min(w / 6 - 24, high() / 2 - 29); }
    private float x(int i) { return w * (i % across() + .5f) / across(); }
    private float y(int i) { return HEAD + high() * (i / across()) + size() + 4; }

    /** Where a gauge is, in pixels. */
    float[] middle(int i) { return new float[] { x(i) * u, y(i) * u }; }

    float radius() { return size() * u; }

    private int at(float px, float py) {
        for (int i = 0; i < dials.size(); i++) if (Math.hypot(px / u - x(i), py / u - y(i)) < size() + 16) return i;
        return -1;
    }

    @Override protected void onDraw(Canvas c) {
        if (faces == null) paintFaces();
        c.drawBitmap(faces, 0, 0, pic);
        c.save();
        c.scale(u, u);
        say(c, note, 40, 70, 17, DIM, Paint.Align.LEFT);
        say(c, time, 420, 52, 32, TEXT, Paint.Align.CENTER);
        boolean moving = false;
        long age = SystemClock.uptimeMillis() - opened;
        float wave = age >= WAVE_MS ? 0 : (float) Math.sin(Math.PI * age / WAVE_MS); // the needles sweep once when the page opens
        for (int i = 0; i < dials.size(); i++) moving |= value(c, dials.get(i), x(i), y(i), size() / R, wave);
        c.restore();
        // The reader answers faster than the twice-a-second beat of the page.
        if (moving || wave > 0) postInvalidateDelayed(33); else if (Dial.withEngine()) postInvalidateDelayed(120);
    }

    private static float angle(Dial d, float v) { return START + SWEEP * Math.max(0, Math.min(1, (v - d.from) / (d.to - d.from))); }

    /** Needle and digits. The digits always show the measured value itself. */
    private boolean value(Canvas c, Dial d, float x, float y, float s, float wave) {
        Float v = d.value();
        int k = d.bad(v) ? RED : red ? RED : BLUE, n = d.ordinal();
        boolean moving = false;
        if (v != null) {
            least[n] = Math.min(least[n], v);
            most[n] = Math.max(most[n], v);
            float gap = Math.max(d.from, Math.min(d.to, v)) - needle[n];
            moving = Math.abs(gap) > (d.to - d.from) * .002f;
            needle[n] += moving ? gap * .35f : gap;
        } else needle[n] = d.from;
        c.save();
        c.translate(x, y);
        c.scale(s, s);
        if (v != null) {
            float a = angle(d, wave > 0 ? Math.max(needle[n], d.from + (d.to - d.from) * wave) : needle[n]);
            if (!red) { arc(c, R - 13, START, a - START, 17, k & 0xFFFFFF | 0x38000000); arc(c, R - 13, START, a - START, 7, k); }
            c.save();
            c.rotate(a);
            path.rewind(); path.moveTo(-20, -4.5f); path.lineTo(R - 24, -1.3f); path.lineTo(R - 24, 1.3f); path.lineTo(-20, 4.5f); path.close();
            p.setStyle(Paint.Style.FILL); p.setColor(k);
            c.drawPath(path, p);
            c.restore();
        }
        p.setStyle(Paint.Style.FILL); p.setColor(0xFF39424F); c.drawCircle(0, 0, 13, p); p.setColor(0xFF0C1017); c.drawCircle(0, 0, 7, p);
        say(c, d.text(v), 0, 78, many() ? 48 : 42, v != null && (d.bad(v) || red) ? RED : TEXT, Paint.Align.CENTER);
        if (d == Dial.HEADING) say(c, d.unit(v), 0, 101, 17, DIM, Paint.Align.CENTER);
        if (many() && most[n] >= least[n]) say(c, "ต่ำ " + d.text(least[n]) + "  สูง " + d.text(most[n]), 0, R + 53, 22, DIM, Paint.Align.CENTER);
        c.restore();
        return moving;
    }

    private void paintFaces() {
        faces = Bitmap.createBitmap(Math.max(1, getWidth()), Math.max(1, getHeight()), Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(faces);
        c.scale(u, u);
        p.setStyle(Paint.Style.FILL);
        p.setColor(0xFF000000);
        if (!red) p.setShader(new LinearGradient(0, 0, 0, h, 0xFF10141C, 0xFF06080C, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, w, h, p);
        p.setShader(null);
        say(c, many() ? "เกจทั้งหมด" : "เกจ", 40, 44, 30, TEXT, Paint.Align.LEFT);
        for (int i = 0; i < dials.size(); i++) {
            c.save();
            c.translate(x(i), y(i));
            c.scale(size() / R, size() / R);
            face(c, dials.get(i));
            c.restore();
        }
    }

    private void face(Canvas c, Dial d) {
        boolean few = many(); // a small gauge has room for its ends only
        if (!red) {
            p.setStyle(Paint.Style.FILL);
            p.setColor(0xFF000000);
            p.setShader(new RadialGradient(0, -R * .3f, R * 1.25f, 0xFF232B38, 0xFF0C1017, Shader.TileMode.CLAMP));
            c.drawCircle(0, 0, R, p);
            p.setShader(new LinearGradient(0, -R, 0, R, 0xFF6B7688, 0xFF1A202B, Shader.TileMode.CLAMP));
            p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(2.5f);
            c.drawCircle(0, 0, R, p);
            p.setShader(null);
            arc(c, R - 13, START, SWEEP, 7, 0xFF2B3340);
        }
        if (d.high() < d.to) { float a = angle(d, d.high()); arc(c, R - 13, a, START + SWEEP - a, 7, 0xB3FF3B45); }
        if (d.low() > d.from) arc(c, R - 13, START, angle(d, d.low()) - START, 7, 0xB3FF3B45);
        int n = Math.round((d.to - d.from) / d.step);
        for (int i = 0; i <= n * 5; i++) {
            double a = Math.toRadians(START + SWEEP * i / (n * 5));
            float x = (float) Math.cos(a), y = (float) Math.sin(a), v = d.from + d.step * i / 5;
            boolean big = i % 5 == 0;
            float in = R - (big ? 34 : 27), out = R - 21;
            p.setStyle(Paint.Style.STROKE); p.setStrokeCap(Paint.Cap.BUTT); p.setStrokeWidth(big ? 3 : 1.5f);
            p.setColor(d.bad(v) ? RED : big ? TEXT : red ? 0xFFB8BEC8 : 0xFF667184);
            c.drawLine(in * x, in * y, out * x, out * y, p);
            if (big && (!few || i == 0 || i == n * 5)) say(c, d.step < 1 ? String.format(java.util.Locale.US, "%.1f", v) : String.valueOf(Math.round(v)), (R - 50) * x, (R - 50) * y + 6, few ? 24 : 17, 0xFFD5DAE3, Paint.Align.CENTER);
        }
        if (d != Dial.HEADING) say(c, d.unit, 0, few ? 106 : 101, few ? 22 : 17, DIM, Paint.Align.CENTER);
        say(c, d.name, 0, R + (few ? 27 : 26), few ? 27 : 23, TEXT, Paint.Align.CENTER);
    }

    private void arc(Canvas c, float r, float from, float sweep, float wide, int k) {
        p.setStyle(Paint.Style.STROKE); p.setStrokeCap(Paint.Cap.BUTT); p.setStrokeWidth(wide); p.setColor(k);
        box.set(-r, -r, r, r);
        c.drawArc(box, from, sweep, false, p);
    }

    private void say(Canvas c, String s, float x, float y, float size, int k, Paint.Align at) {
        p.setStyle(Paint.Style.FILL); p.setTypeface(strong); p.setTextSize(size); p.setColor(k); p.setTextAlign(at);
        c.drawText(s, x, y, p);
    }
}
