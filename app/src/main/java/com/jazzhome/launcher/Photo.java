package com.jazzhome.launcher;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.RectF;
import android.media.ExifInterface;
import android.net.Uri;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;

/** The owner's own picture behind the panels. A smaller copy is kept inside the app, without the place and time in the original. */
final class Photo {
    private static final int LONGEST = 2560;

    private static File file(Context c) { return new File(c.getFilesDir(), "photo.jpg"); }
    static boolean has(Context c) { return file(c).isFile(); }
    static void drop(Context c) { file(c).delete(); }

    /** Slow: not for the main thread. */
    static void keep(Context c, Uri from) throws IOException {
        BitmapFactory.Options o = new BitmapFactory.Options();
        o.inJustDecodeBounds = true;
        try (InputStream in = open(c, from)) { BitmapFactory.decodeStream(in, null, o); }
        if (o.outWidth <= 0) throw new IOException("not a picture");
        o.inJustDecodeBounds = false;
        o.inSampleSize = 1;
        while (Math.max(o.outWidth, o.outHeight) / o.inSampleSize > LONGEST) o.inSampleSize *= 2;
        int turn = 0;
        try (InputStream in = open(c, from)) {
            int way = new ExifInterface(in).getAttributeInt(ExifInterface.TAG_ORIENTATION, 1);
            turn = way == ExifInterface.ORIENTATION_ROTATE_90 ? 90 : way == ExifInterface.ORIENTATION_ROTATE_180 ? 180 : way == ExifInterface.ORIENTATION_ROTATE_270 ? 270 : 0;
        } catch (IOException ignored) { } // no such notes in this picture
        Bitmap b;
        try (InputStream in = open(c, from)) { b = BitmapFactory.decodeStream(in, null, o); }
        catch (OutOfMemoryError e) { throw new IOException("too big"); }
        if (b == null) throw new IOException("not a picture");
        if (turn != 0) { Matrix m = new Matrix(); m.postRotate(turn); b = Bitmap.createBitmap(b, 0, 0, b.getWidth(), b.getHeight(), m, true); }
        File fresh = new File(c.getFilesDir(), "photo.new");
        try (FileOutputStream out = new FileOutputStream(fresh)) { if (!b.compress(Bitmap.CompressFormat.JPEG, 90, out)) throw new IOException("not written"); }
        if (!fresh.renameTo(file(c))) throw new IOException("not kept");
    }

    private static InputStream open(Context c, Uri u) throws IOException {
        InputStream in;
        try { in = c.getContentResolver().openInputStream(u); } catch (RuntimeException e) { throw new IOException(e); }
        if (in == null) throw new IOException("gone");
        return in;
    }

    /** The picture filling w x h, or null if there is none. */
    static Bitmap scene(Context c, int w, int h) {
        String path = file(c).getPath();
        BitmapFactory.Options o = new BitmapFactory.Options();
        o.inJustDecodeBounds = true;
        BitmapFactory.decodeFile(path, o);
        if (o.outWidth <= 0) return null;
        o.inJustDecodeBounds = false;
        o.inSampleSize = 1;
        while (o.outWidth / (o.inSampleSize * 2) >= w && o.outHeight / (o.inSampleSize * 2) >= h) o.inSampleSize *= 2;
        Bitmap b = BitmapFactory.decodeFile(path, o);
        if (b == null) return null;
        float s = Math.max(w / (float) b.getWidth(), h / (float) b.getHeight()), pw = b.getWidth() * s, ph = b.getHeight() * s;
        float x = (w - pw) / 2, y = (h - ph) * Prefs.photoPlace(c) / 2;
        Bitmap out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas k = new Canvas(out);
        k.drawColor(0xFF101116); // for pictures with holes
        k.drawBitmap(b, null, new RectF(x, y, x + pw, y + ph), new Paint(Paint.FILTER_BITMAP_FLAG));
        b.recycle();
        return out;
    }

    /** How dark the glass must be, 0 to 255, for white letters to stay readable on the brightest parts of this blurred picture. */
    static int shade(Bitmap soft) {
        int w = soft.getWidth(), h = soft.getHeight();
        int[] a = new int[w * h], count = new int[256];
        soft.getPixels(a, 0, w, 0, 0, w, h);
        for (int k : a) count[((k >> 16 & 255) * 54 + (k >> 8 & 255) * 183 + (k & 255) * 19) >> 8]++;
        int bright = 255;
        for (int left = a.length / 20; bright > 0 && (left -= count[bright]) > 0; bright--) { }
        float v = bright / 255f;
        return v <= .34f ? 0 : Math.round(255 * (v - .34f) / (v - .08f));
    }
}
