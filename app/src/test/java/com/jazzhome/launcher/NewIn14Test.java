package com.jazzhome.launcher;

import static org.junit.Assert.*;

import android.app.Application;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.location.Location;
import android.location.LocationManager;
import android.net.Uri;
import android.view.View;
import android.widget.FrameLayout;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.Set;
import java.util.concurrent.ConcurrentSkipListSet;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.shadows.ShadowLooper;

@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = {26, 33}, qualifiers = "w1280dp-h720dp-land-mdpi")
public class NewIn14Test {
    private final Application app = RuntimeEnvironment.getApplication();

    @Before @After public void clean() {
        Obd.stop();
        Drive.last = null;
        for (TripMeter t : new TripMeter[] { Drive.a, Drive.b, Drive.day, Drive.total }) t.reset();
    }

    private void fix(float kmh) {
        Location l = new Location(LocationManager.GPS_PROVIDER);
        l.setTime(System.currentTimeMillis()); l.setSpeed(kmh / 3.6f); l.setAccuracy(5); l.setLatitude(13.75); l.setLongitude(100.5);
        Drive.onFix(app, l);
    }

    private static MainActivity start() { return Robolectric.buildActivity(MainActivity.class).setup().get(); }
    private static View root(MainActivity a) { return ((FrameLayout) a.findViewById(android.R.id.content)).getChildAt(0); }

    @Test public void knowsNightInBangkokAndLondon() {
        long day = 1_798_502_400_000L; // 29 December 2026 00:00 UTC
        assertEquals(29, java.time.Instant.ofEpochMilli(day).atZone(java.time.ZoneOffset.UTC).getDayOfMonth());
        assertFalse(Sun.down(13.75, 100.5, day + 5 * 3_600_000L));            // noon
        assertFalse(Sun.down(13.75, 100.5, day + 10 * 3_600_000L + 45 * 60_000L)); // 17:45, the sun sets near 18:00
        assertTrue(Sun.down(13.75, 100.5, day + 11 * 3_600_000L + 15 * 60_000L));  // 18:15
        assertTrue(Sun.down(13.75, 100.5, day - 60 * 60_000L));               // 06:00, sunrise near 06:42
        assertFalse(Sun.down(51.5, 0, day + 15 * 3_600_000L + 30 * 60_000L)); // London sunset near 15:58
        assertTrue(Sun.down(51.5, 0, day + 16 * 3_600_000L + 15 * 60_000L));
    }

    @Test public void backupComesBackExactly() throws Exception {
        Prefs.of(app).edit().putInt("template", 5).putBoolean("auto", true).putString("place_home", "13.700000,100.500000").putFloat("fraction", .1f).commit();
        Drive.a.meters = 12_345.678; Drive.total.meters = 99_999.5;
        Care.fill(app, 30, 1_000);
        String text = Backup.read(new ByteArrayInputStream(Backup.write(app).getBytes("UTF-8")));

        Prefs.of(app).edit().clear().putInt("stray", 1).commit();
        app.getSharedPreferences("care", 0).edit().clear().commit();
        Drive.a.reset(); Drive.total.reset(); Drive.save(app);
        for (String bad : new String[] { "hello", "{}", text.replace("Jazz Home", "Other"), text.replace("\"i5\"", "\"ix\""), text.substring(0, text.length() / 2) }) {
            try { Backup.restore(app, bad); fail("took a bad file"); } catch (org.json.JSONException expected) { }
            assertEquals(1, Prefs.of(app).getInt("stray", 0)); // nothing touched
        }
        Backup.restore(app, text);
        assertEquals(0, Prefs.of(app).getInt("stray", 0));
        assertEquals(5, Prefs.chosen(app, false));
        assertTrue(Prefs.auto(app));
        assertEquals(.1f, Prefs.of(app).getFloat("fraction", 0), 0);
        assertEquals(12_345.678, Drive.a.meters, 0);
        assertEquals(99_999.5, Drive.total.meters, 0);
        assertEquals(1, Care.fills(app).size());
    }

    @Test public void backupThroughTheFileWindow() throws Exception {
        MainActivity a = start();
        Uri file = Uri.parse("content://demo/backup");
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        Shadows.shadowOf(app.getContentResolver()).registerOutputStream(file, out);
        Prefs.of(app).edit().putInt("template", 7).commit();
        a.onActivityResult(10, android.app.Activity.RESULT_OK, new Intent().setData(file));
        Prefs.of(app).edit().putInt("template", 2).commit();
        Shadows.shadowOf(app.getContentResolver()).registerInputStream(file, new ByteArrayInputStream(out.toByteArray()));
        a.onActivityResult(11, android.app.Activity.RESULT_OK, new Intent().setData(file));
        assertEquals(2, Prefs.chosen(app, false)); // it asks first
        press(root(a), "แทนที่ข้อมูลตอนนี้");
        assertEquals(7, Prefs.chosen(app, false));
    }

    private static void press(View root, String label) {
        java.util.ArrayList<View> found = new java.util.ArrayList<>();
        root.findViewsWithText(found, label, View.FIND_VIEWS_WITH_TEXT);
        for (View v : found) for (View p = v; p != null; p = p.getParent() instanceof View ? (View) p.getParent() : null) if (p.performClick()) return;
        fail("no key " + label);
    }

    @Test public void readsAnswersOfReaders() {
        assertEquals(1726f, Obd.number("410C1AF8\r\r", "0C"), 0);
        assertEquals(1726f, Obd.number("SEARCHING...\r41 0C 1A F8 \r\r", "0C"), 0);
        assertEquals(88f, Obd.number("010 5\r410580\r", "05"), 0);
        assertNull(Obd.number("NO DATA\r", "0C"));
        assertNull(Obd.number("410C1A", "0C"));
        assertNull(Obd.number("7F0112", "05"));
        assertEquals(14.1f, Obd.volts("14.1V\r"), 0);
        assertNull(Obd.volts("?"));
    }

    /** A pretend ELM327 on a real socket: first the car is asleep, then its engine runs, then the plug is pulled. */
    @Test public void talksToAReader() throws Exception {
        Set<String> asked = new ConcurrentSkipListSet<>();
        try (ServerSocket server = new ServerSocket(0, 1, InetAddress.getLoopbackAddress())) {
            Thread t = new Thread(() -> {
                try (Socket s = server.accept()) {
                    StringBuilder b = new StringBuilder();
                    int tries = 0;
                    for (int c; (c = s.getInputStream().read()) >= 0; ) {
                        if (c != '\r') { b.append((char) c); continue; }
                        String q = b.toString(), r;
                        b.setLength(0);
                        asked.add(q);
                        switch (q) {
                            case "ATZ": r = "\r\rELM327 v1.5"; break;
                            case "0100": r = tries++ == 0 ? "SEARCHING...\rUNABLE TO CONNECT" : "4100BE3FA813"; break;
                            case "010C": r = "410C1F40"; break; // 2000
                            case "0105": r = "410582"; break;   // 90
                            case "0104": r = "410480"; break;
                            case "ATRV": r = "14.2V"; break;
                            default: r = "OK";
                        }
                        s.getOutputStream().write((r + "\r\r>").getBytes("US-ASCII"));
                    }
                } catch (Exception ignored) { }
            });
            t.setDaemon(true);
            t.start();
            Obd.start(w -> {
                Socket s = new Socket(InetAddress.getLoopbackAddress(), server.getLocalPort());
                w.hold(s);
                return new Obd.Link(s.getInputStream(), s.getOutputStream());
            });
            waitFor(() -> Obd.state == Obd.Phase.NO_CAR);
            assertNull(Obd.rpm());
            waitFor(() -> Obd.rpm() != null && Obd.water() != null && Obd.volt() != null && Obd.load() != null);
            assertEquals(Obd.Phase.READY, Obd.state);
            assertEquals("2,000 รอบ · น้ำ 90° · 14.2 V", Obd.brief());

            MainActivity a = start();
            fix(135);
            a.race();
            for (int i = 0; i < 15; i++) save(root(a), "race-obd");
            a.engine();
            save(root(a), "engine");
            Obd.stop();
            assertNull(Obd.rpm());
            assertEquals(Obd.Phase.OFF, Obd.state);
        }
        for (String q : asked) assertTrue(q, q.startsWith("AT") || q.startsWith("01") || q.startsWith("222")); // it only ever reads
    }

    private interface Check { boolean ok(); }
    private static void waitFor(Check c) throws Exception {
        for (int i = 0; i < 1_000; i++) { if (c.ok()) return; Thread.sleep(10); }
        fail("waited too long, state " + Obd.state);
    }

    @Test public void pages() throws Exception {
        MainActivity a = start();
        fix(128);
        for (int i : new int[] { 0, 1, 3, 4, 6, 10, 12 }) {
            Prefs.of(app).edit().putInt("template", i).commit();
            a.build();
            save(root(a), "home-" + i);
        }
        Prefs.of(app).edit().putBoolean("auto", true).putInt("template", 10).putInt("template_night", 11).commit();
        a.refresh();
        assertEquals(Prefs.night() ? 11 : 10, Prefs.template(app));
        a.templates();
        ShadowLooper.idleMainLooper(2, java.util.concurrent.TimeUnit.SECONDS);
        save(root(a), "auto");
        a.backup();
        save(root(a), "backup");
        a.settings();
        save(root(a), "settings");
    }

    private static void save(View v, String name) throws Exception {
        ShadowLooper.idleMainLooper();
        v.measure(View.MeasureSpec.makeMeasureSpec(1280, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(720, View.MeasureSpec.EXACTLY));
        v.layout(0, 0, 1280, 720);
        Bitmap b = Bitmap.createBitmap(1280, 720, Bitmap.Config.ARGB_8888);
        v.draw(new Canvas(b));
        File f = new File("build/shots/14-" + android.os.Build.VERSION.SDK_INT + "-" + name + ".png");
        f.getParentFile().mkdirs();
        try (FileOutputStream o = new FileOutputStream(f)) { b.compress(Bitmap.CompressFormat.PNG, 100, o); }
    }
}
