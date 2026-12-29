package com.jazzhome.launcher;

import static org.junit.Assert.*;

import android.Manifest;
import android.app.Application;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.location.Location;
import android.location.LocationManager;
import android.view.View;
import android.widget.FrameLayout;
import java.io.File;
import java.io.FileOutputStream;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.Shadows;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.shadows.ShadowLooper;

@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = 33)
public class ScreenTest {
    @Test @Config(qualifiers = "w1280dp-h720dp-land-mdpi") public void screen1280() throws Exception { shoot("1280x720", 1280, 720); }
    @Test @Config(qualifiers = "w1024dp-h600dp-land-mdpi") public void screen1024() throws Exception { shoot("1024x600", 1024, 600); }
    @Test @Config(qualifiers = "w2000dp-h1200dp-land-mdpi") public void screen2000() throws Exception { shoot("2000x1200", 2000, 1200); }

    private void shoot(String name, int w, int h) throws Exception {
        Application app = RuntimeEnvironment.getApplication();
        Shadows.shadowOf(app).grantPermissions(Manifest.permission.ACCESS_FINE_LOCATION);
        Prefs.of(app).edit().putInt("template", 0).commit();
        ActivityController<MainActivity> c = Robolectric.buildActivity(MainActivity.class).setup();
        MainActivity a = c.get();
        ShadowLooper.idleMainLooper();
        assertEquals(DriveService.class.getName(), Shadows.shadowOf(app).getNextStartedService().getComponent().getClassName());

        DriveService s = Robolectric.buildService(DriveService.class).create().startCommand(0, 1).get();
        for (TripMeter t : new TripMeter[] { Drive.a, Drive.b, Drive.day }) t.reset();
        History.clear(app);
        Fuel.set(app, Fuel.PRICE, 35.5f); Fuel.set(app, Fuel.RATE, 17);
        long yesterday = System.currentTimeMillis() - 86_400_000L;
        Location l = null;
        for (int i = 0; i < 1400; i++) {
            if (i == 700) Drive.finish(app, false);
            l = new Location(LocationManager.GPS_PROVIDER);
            l.setTime((i < 700 ? yesterday : yesterday + 86_400_000L) + i * 1000L); l.setSpeed(i == 300 ? 27f : 20f); l.setAccuracy(5); l.setLatitude(13.7); l.setLongitude(100.5);
            s.onLocationChanged(l);
        }
        Weather.temperature = 31; Weather.code = 2; Weather.pm25 = 26;
        View root = ((FrameLayout) a.findViewById(android.R.id.content)).getChildAt(0);
        assertEquals(w, root.getWidth());
        a.refresh();
        save(root, name + "-home");
        assertEquals(28, Drive.b.km(), .1);  // B went on
        assertEquals(14, Drive.a.km(), .1);  // A was started again
        assertEquals(1, History.list(app, true).size());
        assertEquals(1, History.list(app, false).size());
        assertEquals(14 / 17.0 * 35.5, History.list(app, false).get(0).cost, .3);
        Fuel.set(app, Fuel.PRICE, 50f);      // a new price leaves the past alone
        assertEquals(14 / 17.0 * 35.5, History.list(app, false).get(0).cost, .3);
        Fuel.set(app, Fuel.PRICE, 35.5f);
        a.race();
        save(root, name + "-race-empty");
        Drive.race.reset();
        long t = l.getTime();
        for (int i = 0; i < 120; i++) {
            l = new Location(LocationManager.GPS_PROVIDER);
            float v = i < 50 ? 12 + 6 * (float) Math.sin(i / 6f) : i < 62 ? 0 : i < 78 ? (i - 61) * 2.1f : 33 - (i - 78) * .25f + 3 * (float) Math.sin(i / 3f);
            l.setTime(t += 1000); l.setSpeed(Math.max(0, v)); l.setAccuracy(5); l.setBearing((i * 6) % 360); l.setAltitude(12); l.setLatitude(13.7); l.setLongitude(100.5);
            s.onLocationChanged(l);
        }
        assertEquals(27.78 / 2.1, Drive.race.lastRun, .3);
        a.race();
        for (int i = 0; i < 15; i++) save(root, name + "-race"); // let the moving parts arrive
        a.trips();
        save(root, name + "-trips");
        a.keypad("ราคาน้ำมัน (บาท/ลิตร)", Fuel.PRICE, 200);
        save(root, name + "-keypad");
        press(root, "3"); press(root, "6"); press(root, "."); press(root, "4"); press(root, "5"); press(root, "9"); press(root, "บันทึก");
        assertEquals(36.45f, Fuel.get(app, Fuel.PRICE), .001f);
        a.care();
        save(root, name + "-care");
        for (int i = 1; i < ThemedHome.NAMES.length; i++) {
            Prefs.of(app).edit().putInt("template", i).commit();
            Weather.rain = 20; Weather.sunset = 1_798_000_000_000L; Weather.next = new int[][] { { 16, 33, 1 }, { 18, 31, 3 }, { 20, 29, 61 } };
            a.build();
            save(root, name + "-t" + i);
        }
        a.templates();
        ShadowLooper.idleMainLooper(2, java.util.concurrent.TimeUnit.SECONDS);
        save(root, name + "-templates");
        a.soundAndLight();
        save(root, name + "-sound");
        a.carInfo();
        save(root, name + "-carinfo");
        a.settings();
        ShadowLooper.idleMainLooper();
        save(root, name + "-settings");
        a.onBackPressed();
        c.pause().stop().destroy();
    }

    private static void press(View root, String label) {
        java.util.ArrayList<View> found = new java.util.ArrayList<>();
        root.findViewsWithText(found, label, View.FIND_VIEWS_WITH_TEXT);
        for (int i = found.size() - 1; i >= 0; i--) // the open page is on top
            if (label.contentEquals(((android.widget.TextView) found.get(i)).getText()) && found.get(i).performClick()) return;
        fail("no key " + label);
    }

    private void save(View v, String name) throws Exception {
        ShadowLooper.idleMainLooper();
        v.measure(View.MeasureSpec.makeMeasureSpec(v.getWidth(), View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(v.getHeight(), View.MeasureSpec.EXACTLY));
        v.layout(0, 0, v.getWidth(), v.getHeight());
        Bitmap b = Bitmap.createBitmap(v.getWidth(), v.getHeight(), Bitmap.Config.ARGB_8888);
        v.draw(new Canvas(b));
        File f = new File("build/shots/" + android.os.Build.VERSION.SDK_INT + "-" + name + ".png");
        f.getParentFile().mkdirs();
        try (FileOutputStream o = new FileOutputStream(f)) { b.compress(Bitmap.CompressFormat.PNG, 100, o); }
    }
}
