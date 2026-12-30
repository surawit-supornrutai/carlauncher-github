package com.jazzhome.launcher;

import static org.junit.Assert.*;

import android.app.Application;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Shader;
import android.location.Location;
import android.os.SystemClock;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.TextView;
import java.io.File;
import java.io.FileOutputStream;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.shadows.ShadowLooper;

/** The minimal design. */
@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = {26, 33}, qualifiers = "w1280dp-h720dp-land-mdpi")
public class CardsTest {
    private final Application app = RuntimeEnvironment.getApplication();

    @Before public void choose() { Prefs.of(app).edit().putInt("template", ThemedHome.CARDS).putInt("template_night", ThemedHome.CARDS).commit(); }
    @After public void clean() { Drive.last = null; Weather.temperature = Weather.code = Weather.pm25 = null; Obd.stop(); }

    @Test public void looksRight() throws Exception { show("cards"); }

    @Test @Config(qualifiers = "w1024dp-h600dp-land-mdpi") public void looksRightOnNineInch() throws Exception { show("cards-small"); }

    private void show(String name) throws Exception {
        Fuel.set(app, Fuel.PRICE, 36); Fuel.set(app, Fuel.RATE, 16);
        Weather.temperature = 31; Weather.code = 1;
        MainActivity a = Robolectric.buildActivity(MainActivity.class).setup().get();
        drive(72);
        View root = ((FrameLayout) a.findViewById(android.R.id.content)).getChildAt(0);
        save(a, root, name + "-empty");
        Bitmap b = Bitmap.createBitmap(200, 200, Bitmap.Config.ARGB_8888);
        Paint p = new Paint();
        p.setShader(new LinearGradient(0, 0, 200, 200, 0xFFFF7A45, 0xFF7A1F5C, Shader.TileMode.CLAMP));
        new Canvas(b).drawRect(0, 0, 200, 200, p);
        android.provider.Settings.Secure.putString(app.getContentResolver(), "enabled_notification_listeners", new android.content.ComponentName(app, MusicAccess.class).flattenToString());
        a.music.refresh(); a.music.title = "เพลงตัวอย่าง"; a.music.artist = "ศิลปินตัวอย่าง"; a.music.cover = b; a.music.playing = true;
        save(a, root, name);
        for (View v : all(root)) if (v instanceof TextView && v.isShown() && ((TextView) v).getLayout() != null) {
            TextView t = (TextView) v;
            assertTrue(t.getText() + " is cut", t.getLayout().getHeight() <= t.getHeight() + 1 && t.getLayout().getEllipsisCount(0) == 0);
        }
    }

    @Test public void coverColourKeepsWhiteLettersReadable() {
        for (int k : new int[] { Color.WHITE, Color.YELLOW, Color.CYAN, Color.RED, Color.BLACK, 0xFFFFE0E0 }) {
            Bitmap b = Bitmap.createBitmap(30, 30, Bitmap.Config.ARGB_8888);
            b.eraseColor(k);
            assertTrue(Integer.toHexString(k), 1.05 / (Color.luminance(ThemedHome.deep(b)) + .05) >= 4.5);
        }
    }

    @Test public void roadMovesWithTheCar() {
        assertEquals(0, RoadView.step(0, 33), 0);
        assertTrue(RoadView.step(60, 33) > RoadView.step(20, 33));
        assertTrue(RoadView.step(250, 100) <= .35f); // never so far that it seems to run backwards
    }

    @Test public void ringsNeverRepeatTheSpeed() {
        assertEquals(2, Dial.brief(app).size());
        Dial.choose(app, 1, Dial.HEADING);
        assertEquals(Dial.HEADING, Dial.brief(app).get(0));
        assertFalse(Dial.brief(app).contains(Dial.SPEED));
    }

    private void drive(float kmh) {
        long t = System.currentTimeMillis();
        for (int i = 0; i < 400; i++) {
            Location l = new Location("gps");
            l.setTime(t + i * 1_000); l.setSpeed(kmh / 3.6f); l.setAccuracy(5); l.setBearing(45 + (i > 395 ? (i - 395) * 6 : 0));
            Drive.onFix(app, l);
        }
    }

    private static java.util.List<View> all(View v) {
        java.util.List<View> out = new java.util.ArrayList<>();
        out.add(v);
        if (v instanceof ViewGroup) for (int i = 0; i < ((ViewGroup) v).getChildCount(); i++) out.addAll(all(((ViewGroup) v).getChildAt(i)));
        return out;
    }

    private static void save(MainActivity a, View v, String name) throws Exception {
        android.util.DisplayMetrics d = a.getResources().getDisplayMetrics();
        Bitmap b = Bitmap.createBitmap(d.widthPixels, d.heightPixels, Bitmap.Config.ARGB_8888);
        for (int i = 0; i < 3; i++) {
            ShadowLooper.idleMainLooper(500, java.util.concurrent.TimeUnit.MILLISECONDS);
            v.measure(View.MeasureSpec.makeMeasureSpec(d.widthPixels, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(d.heightPixels, View.MeasureSpec.EXACTLY));
            v.layout(0, 0, d.widthPixels, d.heightPixels);
            b.eraseColor(0);
            v.draw(new Canvas(b));
        }
        File f = new File("build/shots/" + android.os.Build.VERSION.SDK_INT + "-" + name + ".png");
        f.getParentFile().mkdirs();
        try (FileOutputStream o = new FileOutputStream(f)) { b.compress(Bitmap.CompressFormat.PNG, 100, o); }
    }
}
