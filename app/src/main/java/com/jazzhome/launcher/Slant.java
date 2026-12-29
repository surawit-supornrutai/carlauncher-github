package com.jazzhome.launcher;

import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.CornerPathEffect;
import android.graphics.Rect;
import android.graphics.drawable.Drawable;

/** A button shape that leans forward. */
final class Slant extends Drawable {
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private final float lean;

    Slant(int color, float lean, float round) { this.lean = lean; p.setColor(color); p.setPathEffect(new CornerPathEffect(round)); }

    @Override protected void onBoundsChange(Rect b) {
        path.rewind();
        path.moveTo(b.left + lean, b.top); path.lineTo(b.right, b.top); path.lineTo(b.right - lean, b.bottom); path.lineTo(b.left, b.bottom);
        path.close();
    }
    @Override public void draw(Canvas c) { c.drawPath(path, p); }
    @Override public void setAlpha(int a) { p.setAlpha(a); }
    @Override public void setColorFilter(ColorFilter f) { p.setColorFilter(f); }
    @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
}
