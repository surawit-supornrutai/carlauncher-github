package com.jazzhome.launcher;

import android.graphics.Bitmap;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;
import android.view.View;

/**
 * Liquid glass: the scene behind a view, blurred and a little magnified, with a bright bent rim.
 * It works from one small blurred picture made in advance, so it costs a weak head unit almost nothing.
 */
final class Glass extends Drawable {
    private static final int SMALL = 10;
    private final View host, page;
    private final Bitmap soft;
    private final int tint;
    private final float round, u;
    private final Paint back = new Paint(Paint.FILTER_BITMAP_FLAG | Paint.ANTI_ALIAS_FLAG), rim = new Paint(back), plain = new Paint(Paint.ANTI_ALIAS_FLAG), edge = new Paint(Paint.ANTI_ALIAS_FLAG), sheen = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Matrix m = new Matrix();
    private final RectF box = new RectF();

    /** @param page the view that shows the full scene; host lies somewhere inside it */
    Glass(View host, View page, Bitmap soft, int tint, float round, float u) {
        this.host = host; this.page = page; this.soft = soft; this.tint = tint; this.round = round; this.u = u;
        back.setShader(new BitmapShader(soft, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP));
        rim.setShader(new BitmapShader(soft, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP));
        rim.setStyle(Paint.Style.STROKE);
        edge.setStyle(Paint.Style.STROKE);
    }

    static Bitmap soften(Bitmap scene) {
        int w = Math.max(2, scene.getWidth() / SMALL), h = Math.max(2, scene.getHeight() / SMALL);
        Bitmap half = Bitmap.createScaledBitmap(scene, w * 3, h * 3, true); // in two steps, or thin lights would be skipped
        Bitmap b = Bitmap.createScaledBitmap(half, w, h, true).copy(Bitmap.Config.ARGB_8888, true);
        int[] a = new int[w * h], t = new int[w * h];
        b.getPixels(a, 0, w, 0, 0, w, h);
        for (int pass = 0; pass < 2; pass++) { blur(a, t, w, h, 1, w); blur(t, a, h, w, w, 1); }
        b.setPixels(a, 0, w, 0, 0, w, h);
        return b;
    }

    /** One box blur along lines: step is the distance between neighbours, stride between lines. */
    private static void blur(int[] in, int[] out, int length, int lines, int step, int stride) {
        for (int y = 0; y < lines; y++) for (int x = 0; x < length; x++) {
            int r = 0, g = 0, b = 0;
            for (int d = -2; d <= 2; d++) {
                int k = in[y * stride + Math.max(0, Math.min(length - 1, x + d)) * step];
                r += k >> 16 & 255; g += k >> 8 & 255; b += k & 255;
            }
            out[y * stride + x * step] = 0xFF000000 | r / 5 << 16 | g / 5 << 8 | b / 5;
        }
    }

    @Override protected void onBoundsChange(Rect b) {
        edge.setShader(new LinearGradient(b.left, b.top, b.right, b.bottom, new int[] { 0xD9FFFFFF, 0x40FFFFFF, 0x1FFFFFFF, 0x99FFFFFF }, new float[] { 0, .3f, .65f, 1 }, Shader.TileMode.CLAMP));
        sheen.setShader(new LinearGradient(0, b.top, 0, b.top + b.height() * .55f, 0x33FFFFFF, 0x00FFFFFF, Shader.TileMode.CLAMP));
    }

    @Override public void draw(Canvas c) {
        float x = 0, y = 0;
        for (View v = host; v != null && v != page; v = v.getParent() instanceof View ? (View) v.getParent() : null) { x += v.getLeft(); y += v.getTop(); }
        box.set(getBounds());
        float r = Math.min(round, Math.min(box.width(), box.height()) / 2);
        lens(back, x, y, 1.06f);
        c.drawRoundRect(box, r, r, back);
        plain.setColor(tint);
        c.drawRoundRect(box, r, r, plain);
        c.drawRoundRect(box, r, r, sheen);
        // The rim shows a wider part of the scene, squeezed: that is what makes it look like thick glass.
        float w = 3.2f * u;
        lens(rim, x, y, .72f);
        rim.setStrokeWidth(w);
        rim.setAlpha(170);
        box.inset(w / 2, w / 2);
        c.drawRoundRect(box, r - w / 2, r - w / 2, rim);
        box.inset(.4f * u - w / 2, .4f * u - w / 2);
        edge.setStrokeWidth(Math.max(1, .8f * u));
        c.drawRoundRect(box, r, r, edge);
    }

    private void lens(Paint p, float x, float y, float zoom) {
        m.setScale(page.getWidth() / (float) soft.getWidth(), page.getHeight() / (float) soft.getHeight());
        m.postTranslate(-x, -y);
        m.postScale(zoom, zoom, box.centerX(), box.centerY());
        p.getShader().setLocalMatrix(m);
    }

    @Override public void setAlpha(int a) { }
    @Override public void setColorFilter(ColorFilter f) { }
    @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
}
