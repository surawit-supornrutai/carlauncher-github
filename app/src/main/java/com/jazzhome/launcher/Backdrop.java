package com.jazzhome.launcher;

import android.graphics.Bitmap;
import android.graphics.BlurMaskFilter;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import java.util.Random;

/** Paints the scene of each template once into a picture. Everything is in units of a 640x360 sheet. */
final class Backdrop {
    private final Canvas c;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.DITHER_FLAG);
    private final Path path = new Path();

    private Backdrop(Canvas c) { this.c = c; }

    static Bitmap paint(int template, int w, int h) {
        Bitmap b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        c.scale(w / 640f, h / 360f);
        Backdrop d = new Backdrop(c);
        switch (template) {
            case 1: d.studio(); break;
            case 2: d.sunset(); break;
            case 3: d.highway(true); break;
            case 4: d.twoTone(); break;
            case 5: case 12: d.city(); break;
            case 6: d.sport(); break;
            case 7: case ThemedHome.MINE: d.hills(); break;
            case 8: d.sea(465); break;
            case 11: d.sea(405); break;
            case 9: d.tunnel(); break;
            case 10: d.highway(false); break;
            case ThemedHome.CARDS: d.fill(0xFF000000); break;
            default: d.fill(0xFF0B0E13);
        }
        return b;
    }

    private void studio() {
        fill(0xFF14161B);
        glow(215, 120, 260, 0xFF2B2E36, 0);
        oval(215, 250, 212, 46, 0xFF1C1E24);
        p.setMaskFilter(new BlurMaskFilter(5, BlurMaskFilter.Blur.NORMAL));
        ring(215, 250, 212, 46, 5, 0xFFE5392F, 5, 175);
        p.setMaskFilter(null);
        ring(215, 250, 212, 46, 1.2f, 0xFFFF7A66, 0, 360);
        ring(215, 248, 190, 39, .8f, 0x55FFFFFF, 0, 360);
        for (int i = 0; i < 36; i++) {
            double a = Math.PI * 2 * i / 36;
            line(215 + 196 * (float) Math.cos(a), 248 + 41 * (float) Math.sin(a), 206 * (float) Math.cos(a) + 215, 248 + 44 * (float) Math.sin(a), .8f, 0x44FFFFFF);
        }
        gradient(0, 290, 640, 360, 0x0014161B, 0xFF0D0F13);
    }

    private void sunset() {
        gradient(0, 0, 640, 200, 0xFF46305F, 0xFFF0905E);
        clouds(3, 0xFFFFB27A, 0xFF7A4468);
        glow(470, 176, 120, 0xCCFFD9A0, 0);
        ridge(176, 14, 60, 0xFF6B4363, 4);
        ridge(186, 8, 40, 0xFF3F2C4A, 9);
        gradient(0, 190, 640, 360, 0xFF3D2F4C, 0xFF191524);
        quad(-60, 250, 700, 205, 700, 209, -60, 257, 0x66FFE2BF);
        quad(120, 360, 420, 196, 424, 196, 150, 360, 0x33FFFFFF);
    }

    private void highway(boolean signs) {
        gradient(0, 0, 640, 170, 0xFF3A2459, 0xFFF58A5B);
        glow(320, 150, 130, 0xFFFFE08A, 0);
        circle(320, 148, 27, 0xFFFFD873);
        ridge(165, 10, 50, 0xFF5E355F, 5);
        gradient(0, 164, 640, 360, 0xFF7A4B4C, 0xFF2A1D2E);
        for (int i = 0; i < 12; i++) line(0, 168 + i * i * 1.5f, 640, 168 + i * i * 1.5f, .8f, 0x22000000);
        quad(302, 164, 338, 164, 620, 360, 20, 360, 0xFF2B2631);
        quad(304, 164, 306, 164, 62, 360, 48, 360, 0xFFF4EDE4);
        quad(334, 164, 336, 164, 592, 360, 578, 360, 0xFFF4EDE4);
        float[] left = { 6, 200, 222, 238 }, tall = { 150, 60, 44, 30 };
        for (int i = 0; i < 4; i++) { palm(left[i], 178 + tall[i] * .22f, tall[i]); palm(640 - left[i], 178 + tall[i] * .22f, tall[i]); }
        if (signs) for (float x : new float[] { 46, 160, 468, 592 }) quad(x - 3, 235, x + 3, 235, x + 3, 299, x - 3, 299, 0xFFA9AEB6);
        else for (int i = 0; i < 7; i++) { // dashes in the middle and tail lights ahead
            float y = 172 + i * i * 4.6f, t = (y - 164) / 196;
            quad(320 - 1 - 3 * t, y, 320 + 1 + 3 * t, y, 320 + 1.5f + 4 * t, y + 3 + 16 * t, 320 - 1.5f - 4 * t, y + 3 + 16 * t, 0xAAF4EDE4);
            if (i < 4) { circle(311 - i * 5, 170 + i * 3, 1 + i * .4f, 0xFFFF4A3D); circle(316 - i * 4, 170 + i * 3, 1 + i * .4f, 0xFFFF4A3D); }
        }
    }

    private void twoTone() {
        fill(0xFF1A1B1E);
        rect(0, 0, 320, 225, 0xFFFDC91F);
        rect(320, 0, 640, 225, 0xFFE3E7EC);
        gradient(0, 205, 320, 225, 0x00D79F00, 0x66B98700);
        gradient(320, 205, 640, 225, 0x00A0A8B4, 0x668A93A0);
    }

    private void city() {
        gradient(0, 0, 640, 215, 0xFF0B2A30, 0xFF1C5458);
        Random r = new Random(7);
        for (int i = 0; i < 26; i++) {
            float x = i * 26 - 10, t = 90 + r.nextInt(80);
            rect(x, t, x + 14 + r.nextInt(22), 214, i % 2 == 0 ? 0xFF103338 : 0xFF0D2A30);
        }
        gradient(0, 212, 640, 360, 0xFF12383C, 0xFF071418);
        int[] lamps = { 0xFFFFB45C, 0xFFFF8A4C, 0xFFFFE0A0, 0xFF58E0D0, 0xFFFF6B5A };
        for (int i = 0; i < 120; i++) {
            float x = r.nextInt(640), y = 112 + r.nextInt(98), s = 1.5f + r.nextFloat() * 5;
            int k = lamps[r.nextInt(lamps.length)];
            circle(x, y, s, k & 0xFFFFFF | (60 + r.nextInt(90)) << 24);
            if (i % 3 == 0) gradient(x - s * .7f, 214, x + s * .7f, 250 + r.nextInt(70), k & 0xFFFFFF | 0x50000000, k & 0xFFFFFF);
        }
        gradient(0, 0, 640, 110, 0xCC08191D, 0x0008191D);
    }

    private void sport() {
        fill(0xFFF4F2EC);
        quad(338, 0, 446, 0, 300, 300, 216, 300, 0xFFE3242F);
        quad(452, 0, 480, 0, 334, 300, 306, 300, 0xFFFF7D1E);
        quad(486, 0, 498, 0, 352, 300, 340, 300, 0xFF15171B);
        rect(0, 296, 640, 360, 0xFF15171B);
    }

    private void hills() {
        gradient(0, 0, 640, 230, 0xFF4A3A6B, 0xFFF2A08A);
        clouds(11, 0xFFFFC3A8, 0xFF8A5F8C);
        ridge(150, 34, 120, 0xFF9C7199, 2);
        ridge(178, 30, 100, 0xFF73557F, 6);
        ridge(206, 24, 90, 0xFF4E3D63, 8);
        gradient(0, 226, 640, 360, 0xFF3A2F4E, 0xFF17131F);
        ridge(236, 10, 150, 0xFF33294A, 12);
        gradient(0, 252, 640, 360, 0xFF2A2338, 0xFF15111D);
    }

    private void sea(float moon) {
        gradient(0, 0, 640, 170, 0xFF060D22, 0xFF234777);
        Random r = new Random(5);
        for (int i = 0; i < 70; i++) circle(r.nextInt(640), r.nextInt(130), .4f + r.nextFloat() * .7f, 0xAAFFFFFF);
        glow(moon, 75, 90, 0x88BFD4FF, 0);
        circle(moon, 75, 20, 0xFFF5EFD9);
        circle(moon - 6, 70, 4, 0x18000000); circle(moon + 5, 81, 5.5f, 0x14000000);
        gradient(0, 168, 640, 360, 0xFF17365F, 0xFF050B1A);
        for (int i = 0; i < 110; i++) {
            float y = 171 + r.nextFloat() * 120, spread = 10 + (y - 168) * .5f, x = moon + (r.nextFloat() - .5f) * 2 * spread, l = 4 + r.nextFloat() * 14;
            line(x - l, y, x + l, y, .9f, 0x88DCE8FF);
        }
        for (int i = 0; i < 90; i++) { float y = 172 + r.nextFloat() * 130, x = r.nextInt(640), l = 6 + r.nextFloat() * 20; line(x - l, y, x + l, y, .6f, 0x1FFFFFFF); }
        gradient(0, 248, 640, 360, 0x00080C18, 0xFF080C18);
    }

    private void tunnel() {
        fill(0xFF120E1C);
        glow(320, 175, 280, 0xFF3A2440, 0);
        for (int i = 0; i < 7; i++) {
            float s = 46 + i * i * 9.5f, a = 1 - i * .1f;
            p.setMaskFilter(new BlurMaskFilter(4, BlurMaskFilter.Blur.NORMAL));
            ring(320, 215, s * 1.25f, s, 3.5f, 0xFFA45C & 0xFFFFFF | (int) (110 * a) << 24, 180, 180);
            p.setMaskFilter(null);
            ring(320, 215, s * 1.25f, s, 1.3f, 0xFFD0A0 & 0xFFFFFF | (int) (230 * a) << 24, 180, 180);
        }
        quad(262, 215, 378, 215, 660, 372, -20, 372, 0xFF1B1626);
        quad(262, 215, 264, 215, 6, 366, -20, 366, 0xFFE9E2F2);
        quad(376, 215, 378, 215, 660, 366, 634, 366, 0xFFE9E2F2);
        line(262, 160, 70, 40, 1.6f, 0x99C9B8FF); line(378, 160, 570, 40, 1.6f, 0x99C9B8FF);
    }

    // ---- brushes ----

    private void plain(int k) { p.setShader(null); p.setStyle(Paint.Style.FILL); p.setColor(k); }
    private void fill(int k) { rect(0, 0, 640, 360, k); }
    private void rect(float x, float y, float r, float b, int k) { plain(k); c.drawRect(x, y, r, b, p); }
    private void circle(float x, float y, float r, int k) { plain(k); c.drawCircle(x, y, r, p); }
    private void oval(float x, float y, float rx, float ry, int k) { plain(k); c.drawOval(x - rx, y - ry, x + rx, y + ry, p); }
    private void line(float x, float y, float r, float b, float w, int k) { plain(k); p.setStrokeWidth(w); c.drawLine(x, y, r, b, p); }

    private void ring(float x, float y, float rx, float ry, float w, int k, float from, float sweep) {
        plain(k); p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(w);
        c.drawArc(new RectF(x - rx, y - ry, x + rx, y + ry), from, sweep, false, p);
    }

    private void gradient(float x, float y, float r, float b, int from, int to) {
        plain(0xFF000000); p.setShader(new LinearGradient(0, y, 0, b, from, to, Shader.TileMode.CLAMP));
        c.drawRect(x, y, r, b, p); p.setShader(null);
    }

    private void glow(float x, float y, float r, int in, int out) {
        plain(0xFF000000); p.setShader(new RadialGradient(x, y, r, in, in & 0xFFFFFF, Shader.TileMode.CLAMP));
        c.drawCircle(x, y, r, p); p.setShader(null);
    }

    private void quad(float a, float b, float d, float e, float f, float g, float h, float i, int k) {
        plain(k); path.rewind(); path.moveTo(a, b); path.lineTo(d, e); path.lineTo(f, g); path.lineTo(h, i); path.close(); c.drawPath(path, p);
    }

    /** A soft mountain line around height y, filled down to the bottom. */
    private void ridge(float y, float high, float wide, int k, int seed) {
        plain(k); path.rewind(); path.moveTo(0, 360);
        for (int x = 0; x <= 640; x += 4) {
            double a = x / wide * Math.PI + seed;
            path.lineTo(x, y - high * (float) (.55 * Math.sin(a) + .3 * Math.sin(a * 2.3 + seed) + .15 * Math.sin(a * 5.1)));
        }
        path.lineTo(640, 360); path.close(); c.drawPath(path, p);
    }

    private void clouds(int seed, int bright, int dark) {
        Random r = new Random(seed);
        p.setMaskFilter(new BlurMaskFilter(7, BlurMaskFilter.Blur.NORMAL));
        for (int i = 0; i < 34; i++) {
            float y = 12 + r.nextFloat() * 130, x = r.nextInt(700) - 30, w = 40 + r.nextInt(110), h = 2 + r.nextFloat() * 6;
            oval(x, y, w, h, (y > 70 ? bright : dark) & 0xFFFFFF | (50 + r.nextInt(70)) << 24);
        }
        p.setMaskFilter(null);
    }

    private void palm(float x, float foot, float tall) {
        float top = foot - tall, s = tall * .3f;
        quad(x - tall * .012f, top, x + tall * .012f, top, x + tall * .024f, foot, x - tall * .024f, foot, 0xFF1E1526);
        for (int i = 0; i < 9; i++) {
            double a = Math.PI * (.92 + 1.16 * i / 8);
            float ex = x + (float) Math.cos(a) * s, ey = top + (float) Math.sin(a) * s * .7f + s * .28f, mx = x + (float) Math.cos(a) * s * .6f, my = top + (float) Math.sin(a) * s * .9f - s * .12f;
            plain(0xFF1E1526); path.rewind(); path.moveTo(x, top); path.quadTo(mx, my, ex, ey); path.quadTo(mx, my + s * .22f, x, top); c.drawPath(path, p);
        }
    }
}
