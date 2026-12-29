package com.jazzhome.launcher;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffColorFilter;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.view.View;

/** The Jazz from one of three sides. Its trim follows the theme colour. */
final class CarView extends View {
    static final int FRONT = 0, SIDE = 1, REAR = 2;
    private static final int[][] ART = {
        { R.drawable.jazz_body, R.drawable.jazz_accent }, { R.drawable.jazz_side_body, R.drawable.jazz_side_accent }, { R.drawable.jazz_rear_body, R.drawable.jazz_rear_accent } };
    private static final Bitmap[][] LOADED = new Bitmap[3][2]; // shared: each is a few megabytes

    private final Bitmap body, trim;
    private final Paint pic = new Paint(Paint.FILTER_BITMAP_FLAG | Paint.ANTI_ALIAS_FLAG), tint = new Paint(pic), light = new Paint(), shade = new Paint();
    private final RectF at = new RectF();
    private final int color;
    private final boolean glow;

    CarView(Context c, int color) { this(c, color, FRONT, true); }

    CarView(Context c, int color, int side, boolean glow) {
        super(c);
        this.color = color;
        this.glow = glow;
        for (int i = 0; i < 2; i++) if (LOADED[side][i] == null) LOADED[side][i] = BitmapFactory.decodeResource(getResources(), ART[side][i]);
        body = LOADED[side][0];
        trim = LOADED[side][1];
        tint.setColorFilter(new PorterDuffColorFilter(color, PorterDuff.Mode.SRC_IN));
    }

    @Override protected void onSizeChanged(int w, int h, int ow, int oh) {
        if (w == 0 || h == 0) return;
        float cw = Math.min(w * .98f, h * .92f * body.getWidth() / body.getHeight()), ch = cw * body.getHeight() / body.getWidth();
        at.set((w - cw) / 2, (h - ch) / 2, (w + cw) / 2, (h + ch) / 2);
        light.setShader(new RadialGradient(w / 2f, 0, w * .5f, color & 0xFFFFFF | 0x66000000, color & 0xFFFFFF, Shader.TileMode.CLAMP));
        shade.setShader(new RadialGradient(w / 2f, 0, cw * .52f, new int[] { 0xE6000000, 0xB3000000, 0 }, new float[] { 0, .6f, 1 }, Shader.TileMode.CLAMP));
    }

    @Override protected void onDraw(Canvas c) {
        float floor = at.bottom - at.height() * (glow ? .12f : .05f);
        if (glow) disc(c, floor, .5f, getWidth() / 2f, light);
        disc(c, floor, glow ? .17f : .1f, at.width() * .52f, shade);
        c.drawBitmap(body, null, at, pic);
        c.drawBitmap(trim, null, at, tint);
    }

    private void disc(Canvas c, float y, float squash, float r, Paint p) {
        c.save();
        c.translate(0, y);
        c.scale(1, squash);
        c.drawCircle(getWidth() / 2f, 0, r, p);
        c.restore();
    }
}
