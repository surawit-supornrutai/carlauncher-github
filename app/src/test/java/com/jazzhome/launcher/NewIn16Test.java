package com.jazzhome.launcher;

import static org.junit.Assert.*;

import android.app.Application;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.net.Uri;
import android.view.View;
import android.widget.FrameLayout;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.ArrayList;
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
import org.robolectric.shadows.ShadowSettings;

@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = {26, 33}, qualifiers = "w1024dp-h600dp-land-mdpi")
public class NewIn16Test {
    private final Application app = RuntimeEnvironment.getApplication();
    private ServerSocket web;

    @Before @After public void clean() throws IOException {
        Start.forget();
        MainActivity.front = false;
        Update.phase = Update.Phase.IDLE;
        Update.newer = Update.trouble = null;
        if (web != null) web.close();
    }

    // ---- starting the car ----

    private void tell(String action) { new Start().onReceive(app, new Intent(action)); }
    private static void pass(long ms) { ShadowLooper.idleMainLooper(ms, java.util.concurrent.TimeUnit.MILLISECONDS); }
    private String next() { Intent i = Shadows.shadowOf(app).getNextStartedActivity(); return i == null ? null : i.getComponent() != null ? i.getComponent().getShortClassName() : i.getDataString(); }

    @Test public void nothingHappensUntilSwitchedOn() {
        tell("com.fyt.boot.ACCON"); pass(20_000);
        assertNull(next());
        assertEquals(1, Start.notes(app).size()); // but it can be seen
        assertTrue(Start.notes(app).get(0).endsWith(" ACCON"));
    }

    @Test public void comesBackTwiceUnlessItIsInFront() {
        Prefs.of(app).edit().putBoolean("start_home", true).commit();
        tell("com.fyt.boot.ACCON"); tell("com.nwd.ACTION_OS_WAKE_UP");
        pass(1_900); assertNull(next());
        pass(200); assertEquals(".MainActivity", next());
        pass(6_000); assertEquals(".MainActivity", next());
        pass(60_000); assertNull(next());
        tell("com.fyt.boot.ACCON"); // the next start
        pass(2_100); assertEquals(".MainActivity", next());
        MainActivity.front = true;
        pass(10_000); assertNull(next());
    }

    @Test public void homeThenMapAndATouchStopsIt() {
        Prefs.of(app).edit().putBoolean("start_home", true).putBoolean("start_map", true).commit();
        tell("com.fyt.boot.ACCON");
        pass(2_100); assertEquals(".MainActivity", next());
        pass(6_000); assertEquals("geo:0,0", next());
        pass(60_000);
        tell("com.fyt.boot.ACCON");
        pass(2_100); assertEquals(".MainActivity", next());
        Start.cancel();
        pass(20_000); assertNull(next());
    }

    @Test public void aShortRestOfTheScreenIsNoStart() {
        Prefs.of(app).edit().putBoolean("start_map", true).commit();
        tell(Intent.ACTION_SCREEN_ON); pass(10_000); assertNull(next());
        tell(Intent.ACTION_SCREEN_OFF); pass(20_000); tell(Intent.ACTION_SCREEN_ON); pass(10_000); assertNull(next());
        tell(Intent.ACTION_SCREEN_OFF); pass(70_000); tell(Intent.ACTION_SCREEN_ON); pass(10_000); assertEquals("geo:0,0", next());
    }

    @Test public void bootReachesUsThroughAndroid() {
        Prefs.of(app).edit().putBoolean("start_home", true).commit();
        app.sendBroadcast(new Intent(Intent.ACTION_BOOT_COMPLETED).setPackage(app.getPackageName()));
        pass(0); pass(2_100);
        assertEquals(".MainActivity", next());
    }

    @Test public void pageAsksForThePermissionOnlyWhenNeeded() {
        ShadowSettings.setCanDrawOverlays(false);
        Prefs.of(app).edit().putBoolean("start_home", true).commit();
        MainActivity a = start();
        a.starting();
        assertEquals(android.os.Build.VERSION.SDK_INT >= 29, shows(a, "ต้องให้สิทธิ์ก่อน"));
        ShadowSettings.setCanDrawOverlays(true);
        a.starting();
        assertFalse(shows(a, "ต้องให้สิทธิ์ก่อน"));
    }

    // ---- the picture ----

    private Uri picture(Bitmap b) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        b.compress(Bitmap.CompressFormat.JPEG, 92, out);
        return bytes(out.toByteArray());
    }
    private Uri bytes(byte[] b) {
        Uri u = Uri.parse("content://pictures/" + b.length);
        Shadows.shadowOf(app.getContentResolver()).registerInputStreamSupplier(u, () -> new ByteArrayInputStream(b));
        return u;
    }
    private static Bitmap halves(int w, int h, int top, int bottom) {
        Bitmap b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        c.drawColor(bottom);
        Paint p = new Paint(); p.setColor(top);
        c.drawRect(0, 0, w, h / 2f, p);
        return b;
    }

    @Test public void tallPictureCanBeMoved() throws Exception {
        assertNull(Photo.scene(app, 1024, 600));
        Photo.keep(app, picture(halves(3000, 6000, Color.RED, Color.BLUE)));
        BitmapFactory.Options o = new BitmapFactory.Options(); o.inJustDecodeBounds = true;
        BitmapFactory.decodeFile(new File(app.getFilesDir(), "photo.jpg").getPath(), o);
        assertTrue(o.outHeight <= 2560);
        for (int place = 0; place < 3; place++) {
            Prefs.of(app).edit().putInt("photo_place", place).commit();
            Bitmap b = Photo.scene(app, 1024, 600);
            assertEquals(1024, b.getWidth()); assertEquals(600, b.getHeight());
            assertEquals(place < 2, Color.red(b.getPixel(500, 20)) > 200);
            assertEquals(place > 0, Color.blue(b.getPixel(500, 580)) > 200);
        }
        assertThrows(IOException.class, () -> Photo.keep(app, bytes("no picture".getBytes())));
        assertTrue(Photo.has(app)); // the old one is still there
    }

    @Test public void picksAndShows() throws Exception {
        MainActivity a = start();
        a.onActivityResult(12, android.app.Activity.RESULT_OK, new Intent().setData(picture(halves(1600, 900, Color.WHITE, 0xFFEEEEEE))));
        for (int i = 0; i < 100 && Prefs.template(app) != ThemedHome.MINE; i++) { Thread.sleep(50); ShadowLooper.idleMainLooper(); }
        assertEquals(ThemedHome.MINE, Prefs.template(app));
        Prefs.of(app).edit().putInt("glass", 0).commit(); // the clearest glass on the brightest picture
        a.build();
        Bitmap b = shoot(a, "photo-white");
        // Plain glass beside the speed: white letters need a contrast of 4.5 on it.
        double l = light(b.getPixel(Math.round(222 * 1.6f), Math.round(240 * 1.6667f)));
        assertTrue("contrast " + 1.05 / (l + .05), 1.05 / (l + .05) >= 4.5);
        Bitmap road = Bitmap.createBitmap(1600, 900, Bitmap.Config.ARGB_8888);
        new Canvas(road).drawBitmap(Backdrop.paint(2, 1600, 900), 0, 0, null);
        Photo.keep(app, picture(road));
        a.build();
        shoot(a, "photo-dark");
        a.photo(); shoot(a, "photo-page");
        a.starting(); shoot(a, "start-page");
        Photo.drop(app); a.build(); shoot(a, "photo-none");
    }

    private static double light(int k) {
        double[] c = { Color.red(k) / 255., Color.green(k) / 255., Color.blue(k) / 255. };
        for (int i = 0; i < 3; i++) c[i] = c[i] <= .03928 ? c[i] / 12.92 : Math.pow((c[i] + .055) / 1.055, 2.4);
        return .2126 * c[0] + .7152 * c[1] + .0722 * c[2];
    }

    // ---- new versions ----

    private void serve(String location, byte[] file) throws IOException {
        ServerSocket w = web = new ServerSocket(0, 9, InetAddress.getByName("127.0.0.1"));
        String at = Update.site = "http://127.0.0.1:" + w.getLocalPort() + "/me/app/releases";
        new Thread(() -> {
            while (true) try (Socket s = w.accept()) {
                java.io.BufferedReader in = new java.io.BufferedReader(new java.io.InputStreamReader(s.getInputStream()));
                String p = in.readLine().split(" ")[1];
                while (!in.readLine().isEmpty()) { }
                java.io.OutputStream out = s.getOutputStream();
                if (p.endsWith("/releases/latest") && location != null) out.write(("HTTP/1.1 302 Found\r\nLocation: " + at + location + "\r\nContent-Length: 0\r\nConnection: close\r\n\r\n").getBytes());
                else if (p.endsWith("/releases/download/v99.1/JazzHome-99.1.apk")) { out.write(("HTTP/1.1 200 OK\r\nContent-Length: " + file.length + "\r\nConnection: close\r\n\r\n").getBytes()); out.write(file); }
                else out.write("HTTP/1.1 404 Not Found\r\nContent-Length: 0\r\nConnection: close\r\n\r\n".getBytes());
                out.flush();
            } catch (IOException | RuntimeException e) { if (w.isClosed()) return; }
        }).start();
    }
    private static void settle() throws Exception { for (int i = 0; i < 100 && Update.busy(); i++) { Thread.sleep(30); ShadowLooper.idleMainLooper(); } }

    @Test public void comparesVersions() {
        assertTrue(Update.compare("1.10", "1.9") > 0);
        assertTrue(Update.compare("2.0", "1.99") > 0);
        assertEquals(0, Update.compare("1.6", "1.6.0"));
        assertTrue(Update.compare("1.6", "1.6.1") < 0);
    }

    @Test public void findsANewerRelease() throws Exception {
        serve("/tag/v99.1", new byte[0]);
        MainActivity a = start();
        Update.phase = Update.Phase.IDLE;
        a.updates();
        Update.check(app, false); settle();
        assertEquals("99.1", Update.newer);
        a.refresh(); ShadowLooper.idleMainLooper();
        assertTrue(shows(a, "ดาวน์โหลดและติดตั้งรุ่น 99.1"));
        shoot(a, "update-page");
        a.build(); a.refresh();
        assertTrue(shows(a, "มีรุ่นใหม่ 99.1 แตะเพื่ออัปเดต")); // the minimal design, in words
        Prefs.of(app).edit().putInt("template", 10).putInt("template_night", 10).commit();
        a.build(); a.refresh();
        assertTrue(shows(a, "มีรุ่นใหม่"));
        shoot(a, "update-home");
    }

    @Test public void sameNoneAndBroken() throws Exception {
        for (String to : new String[] { "/tag/v" + Update.mine(app), "/tag/v1.0", "" }) {
            serve(to, new byte[0]);
            Update.check(app, false); settle();
            assertEquals(Update.Phase.LATEST, Update.phase); assertNull(Update.newer); assertNull(Update.trouble);
            web.close();
        }
        for (String to : new String[] { null, "/tag/nonsense" }) {
            serve(to, new byte[0]);
            Update.check(app, false); settle();
            assertNull(Update.newer); assertNotNull(Update.trouble);
            web.close();
        }
    }

    @Test public void refusesAStrangeFile() throws Exception {
        serve("/tag/v99.1", "not an app".getBytes());
        Update.newer = "99.1"; Update.phase = Update.Phase.FOUND;
        Update.install(app); settle();
        assertEquals(Update.Phase.FOUND, Update.phase);
        assertTrue(Update.trouble, Update.trouble.contains("ไม่ใช่ Jazz Home"));
        assertFalse(new File(app.getCacheDir(), "update.apk").exists());
        assertTrue(app.getPackageManager().getPackageInstaller().getMySessions().isEmpty());
        web.close();
        serve("/tag/v99.1", new byte[0]);
        Update.newer = "99.2"; Update.install(app); settle();
        assertTrue(Update.trouble, Update.trouble.contains("ดาวน์โหลดไม่สำเร็จ"));
    }

    // ----

    private static MainActivity start() { return Robolectric.buildActivity(MainActivity.class).setup().get(); }
    private static View root(MainActivity a) { return ((FrameLayout) a.findViewById(android.R.id.content)).getChildAt(0); }
    private static boolean shows(MainActivity a, String s) {
        ArrayList<View> l = new ArrayList<>();
        root(a).findViewsWithText(l, s, View.FIND_VIEWS_WITH_TEXT);
        return !l.isEmpty();
    }

    private static Bitmap shoot(MainActivity a, String name) throws Exception {
        ShadowLooper.idleMainLooper();
        View v = root(a);
        v.measure(View.MeasureSpec.makeMeasureSpec(v.getWidth(), View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(v.getHeight(), View.MeasureSpec.EXACTLY));
        v.layout(0, 0, v.getWidth(), v.getHeight());
        settle(v);
        Bitmap b = Bitmap.createBitmap(v.getWidth(), v.getHeight(), Bitmap.Config.ARGB_8888);
        v.draw(new Canvas(b));
        File f = new File("build/shots/n16-" + android.os.Build.VERSION.SDK_INT + "-" + name + ".png");
        f.getParentFile().mkdirs();
        try (FileOutputStream o = new FileOutputStream(f)) { b.compress(Bitmap.CompressFormat.PNG, 100, o); }
        return b;
    }
    private static void settle(View v) {
        if (v instanceof android.widget.TextView) ((android.widget.TextView) v).onPreDraw();
        if (v instanceof android.view.ViewGroup) for (int i = 0; i < ((android.view.ViewGroup) v).getChildCount(); i++) settle(((android.view.ViewGroup) v).getChildAt(i));
    }
}
