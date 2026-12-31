package com.jazzhome.launcher;

import static org.junit.Assert.*;

import android.app.Application;
import android.content.ComponentName;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.ActivityInfo;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.location.Location;
import android.os.SystemClock;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.TextView;
import java.io.File;
import java.io.FileOutputStream;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentSkipListSet;
import java.util.concurrent.TimeUnit;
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
import org.robolectric.shadows.ShadowPackageManager;

/** Uses the real screens by touch: gauges, split screen and CarPlay. */
@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = {26, 33}, qualifiers = "w1280dp-h720dp-land-mdpi")
public class NewIn17Test {
    private static final String ZLINK = "com.zjinnova.zlink", MAPS = "com.google.android.apps.maps", TUBE = "com.google.android.youtube", SONGS = "com.spotify.music";
    private final Application app = RuntimeEnvironment.getApplication();

    @Before @After public void clean() { Obd.stop(); Start.forget(); MainActivity.front = false; Drive.last = null; Drive.heading = Float.NaN; DialsView.forget(); }

    // ---- gauges ----

    @Test public void gaugesWorkWithoutAReader() throws Exception {
        MainActivity a = start();
        drive(72);
        a.dials(false);
        DialsView v = dials(a);
        assertEquals(6, v.shown().size());
        assertFalse(visible(a, "เกจทั้งหมด")); // nothing more to show
        shoot(a, "dials-gps");
        touch(v, 0);
        assertTrue(visible(a, "เปลี่ยน “ความเร็ว” เป็น"));
        assertFalse(visible(a, "รอบเครื่อง"));
        shoot(a, "dials-pick");
        press(a, "ทิศ");
        assertEquals(Dial.HEADING, dials(a).shown().get(0));
        press(a, "ปิด");
        assertNull(find(root(a), DialsView.class));
    }

    @Test public void backGoesWhereTheOwnerCameFrom() {
        MainActivity a = start();
        a.settings();
        press(a, "หน้าเกจ");
        press(a, "สี");
        assertTrue(Prefs.redDials(app));
        touch(dials(a), 2);
        a.onBackPressed();
        assertNotNull(dials(a));
        a.onBackPressed();
        assertTrue(visible(a, "ปรับแต่ง"));
    }

    @Test public void gaugesFitTheSmallScreenToo() throws Exception {
        RuntimeEnvironment.setQualifiers("w1024dp-h600dp-land-mdpi");
        try (Reader r = new Reader(full())) {
            MainActivity a = start();
            drive(60);
            a.dials(false); settle(a); inside(dials(a)); shoot(a, "dials-small-six");
            press(a, "เกจทั้งหมด"); settle(a); inside(dials(a)); shoot(a, "dials-small-all");
        }
    }

    @Test public void engineGaugesComeAndGoWithTheReader() throws Exception {
        MainActivity a = start();
        drive(60);
        a.dials(false);
        try (Reader r = new Reader(full())) {
            pass(600);
            assertEquals(java.util.Arrays.asList(Dial.MIX, Dial.WATER, Dial.INTAKE, Dial.CATALYST, Dial.CVT, Dial.VOLT), dials(a).shown());
            assertTrue(visible(a, "เกจทั้งหมด"));
            waitFor(() -> { for (Dial d : dials(a).shown()) if (d.value() == null) return false; return true; });
            assertEquals(14.6f, Dial.MIX.value(), .05f);
            assertEquals(400f, Dial.CATALYST.value(), .1f);
            assertEquals(46f, Dial.CVT.value(), 0);
            assertEquals(2f, Dial.RPM.value(), 0);
            assertEquals(90f, Dial.WATER.value(), 0);
            assertEquals(14.2f, Dial.VOLT.value(), 0);
            assertEquals(35f, Dial.INTAKE.value(), 0);
            shoot(a, "dials-obd");
            press(a, "เกจทั้งหมด");
            assertEquals(Dial.SMALL, dials(a).shown().size());
            assertFalse(dials(a).shown().contains(Dial.OXYGEN)); // this car has none, so there is no empty gauge
            waitFor(() -> { for (Dial d : dials(a).shown()) if (d.value() == null) return false; return true; });
            assertEquals(15f, Dial.ECONOMY.value(), .01f); // 60 km/h at 4 litres an hour
            shoot(a, "dials-all");
            press(a, "สี");
            shoot(a, "dials-all-red");
            fling(dials(a));
            assertEquals(6, dials(a).shown().size());
            shoot(a, "dials-obd-red");
            press(a, "เกจทั้งหมด");
            Obd.stop();
            pass(600);
            assertEquals(Dial.SPEED, dials(a).shown().get(0));
            touch(dials(a), 0); // still can be changed when the reader has gone
            assertTrue(visible(a, "เปลี่ยน “ความเร็ว” เป็น"));
            for (String q : r.asked) assertTrue(q, q.startsWith("AT") || q.startsWith("01") || q.equals("222301") || q.equals("222201")); // it only ever reads
        }
    }

    @Test public void aCarWithoutExhaustHeatShowsTheRadiator() throws Exception {
        Map<String, String> car = full();
        car.put("0120", "412010000001");
        try (Reader r = new Reader(car)) {
            assertEquals(java.util.Arrays.asList(Dial.MIX, Dial.WATER, Dial.INTAKE, Dial.CVT, Dial.VOLT, Dial.RADIATOR), Dial.big(app));
        }
    }

    @Test public void aCarWithoutAGearboxAnswerHasNoSuchGauge() throws Exception {
        Map<String, String> car = full();
        car.put("222301", "7F2231");
        try (Reader r = new Reader(car)) {
            assertFalse(Dial.all().contains(Dial.CVT));
            assertEquals(6, Dial.big(app).size());
            waitFor(() -> Obd.rpm() != null); // and the rest still works
            assertTrue(r.asked.contains("ATSHDB33F1"));
        }
        car.put("222201", GEARBOX.replace("622301", "622201")); // an older Honda: the gearbox computer tells it
        try (Reader r = new Reader(car)) {
            waitFor(() -> Obd.get(Obd.CVT) != null);
            assertEquals(46f, Obd.get(Obd.CVT), 0);
            assertTrue(r.asked.contains("ATSHDA1DF1"));
        }
        car.put("ATDPN", "A6");
        try (Reader r = new Reader(car)) { waitFor(() -> Obd.rpm() != null); assertFalse(r.asked.contains("222301")); } // not a car with such addresses
    }

    /** The questions a Fit GK of 2018 and 2019 knows, by OBDb/Honda-Fit: water and intake air only in the new way. */
    @Test public void aJazzGkFillsAllSixGauges() throws Exception {
        Map<String, String> car = full();
        car.put("0100", "4100963CA813"); car.put("0120", "4120B07FE011"); car.put("0140", "41407ED08401"); car.put("0160", "416007900000");
        car.remove("0105"); car.remove("010F");
        car.put("0168", "009\r0:416803552E00\r1:00000055555555");
        try (Reader r = new Reader(car)) {
            assertEquals(java.util.Arrays.asList(Dial.MIX, Dial.WATER, Dial.INTAKE, Dial.CATALYST, Dial.CVT, Dial.VOLT), Dial.big(app));
            Obd.want(Obd.MIX, Obd.WATER, Obd.INTAKE, Obd.CATALYST, Obd.CVT, Obd.VOLT);
            for (Dial d : Dial.big(app)) waitFor(() -> d.value() != null);
            assertEquals(82f, Dial.WATER.value(), 0);
            assertEquals(45f, Dial.INTAKE.value(), 0);
            assertEquals(400f, Dial.CATALYST.value(), .1f);
            assertFalse(r.asked.contains("0105"));
        }
    }

    @Test public void asksOnlyWhatIsShownAndTheCarKnows() throws Exception {
        Map<String, String> car = full();
        car.put("0100", "410018180000"); // load, water, rpm, speed
        MainActivity a = start();
        try (Reader r = new Reader(car)) {
            a.dials(false);
            pass(600);
            waitFor(() -> Obd.water() != null && Obd.load() != null);
            for (Dial d : dials(a).shown()) assertTrue(d.name, d.known());
            assertFalse(Dial.all().contains(Dial.INTAKE));
            r.asked.clear();
            Thread.sleep(500);
            assertFalse(r.asked.contains("010F"));
            assertFalse(r.asked.contains("015E"));
            assertTrue(r.asked.contains("010C"));
        }
    }

    // ---- two apps ----

    @Test public void videoAndMapOpenTogether() {
        install(TUBE, "YouTube"); install(MAPS, "Maps");
        MainActivity a = start();
        clear();
        a.setOff();
        Intent second = started(), first = started(); // the newest comes last in the list, so sort by app below
        if (second.getComponent().getPackageName().equals(TUBE)) { Intent x = first; first = second; second = x; }
        assertEquals(TUBE, first.getComponent().getPackageName());
        assertEquals(MAPS, second.getComponent().getPackageName());
        assertTrue((second.getFlags() & Intent.FLAG_ACTIVITY_LAUNCH_ADJACENT) != 0);
        assertEquals(0, first.getFlags() & Intent.FLAG_ACTIVITY_LAUNCH_ADJACENT);
    }

    @Test public void thePairCanBeChosen() throws Exception {
        install(TUBE, "YouTube"); install(MAPS, "Maps"); install(SONGS, "Spotify");
        MainActivity a = start();
        a.split();
        shoot(a, "split");
        Shortcut.LEFT.pick(app, new ComponentName(SONGS, SONGS + ".Main"));
        a.split();
        assertTrue(visible(a, "แอปที่ 1: Spotify"));
        clear();
        press(a, "เปิดคู่กันเลย");
        Set<String> got = new java.util.HashSet<>();
        for (Intent i; (i = started()) != null; ) got.add(i.getComponent().getPackageName());
        assertEquals(new java.util.HashSet<>(java.util.Arrays.asList(SONGS, MAPS)), got);
        a.split();
        press(a, "กลับไปใช้คู่เดิม");
        assertTrue(visible(a, "แอปที่ 1: YouTube"));
    }

    @Test public void theSameAppTwiceIsNotOpened() {
        install(MAPS, "Maps");
        ComponentName m = new ComponentName(MAPS, MAPS + ".Main");
        Shortcut.LEFT.pick(app, m); Shortcut.RIGHT.pick(app, m);
        MainActivity a = start();
        clear();
        a.setOff();
        assertNull(started());
        assertTrue(visible(a, "แบ่ง 2 จอ"));
    }

    @Test public void everyDesignHasTheSplitButton() throws Exception {
        install(ZLINK, "ZLink");
        for (int i = 0; i < ThemedHome.NAMES.length; i++) {
            Prefs.of(app).edit().putInt("template_day", i).putInt("template_night", i).putInt("template", i).commit();
            MainActivity a = start();
            settle(a);
            assertTrue("design " + i, visible(a, "แบ่งจอ") || visible(a, "ออกเดินทาง"));
            if (android.os.Build.VERSION.SDK_INT == 33) shoot(a, "17-home-" + i);
        }
    }

    // ---- CarPlay ----

    @Test public void carPlayHasItsOwnButton() {
        assertEquals("เพิ่มแอป", Shortcut.find("extra1").name(app));
        install(ZLINK, "ZLink");
        assertEquals("CarPlay", Shortcut.find("extra1").name(app));
        assertEquals(ZLINK, Shortcut.find("extra1").intent(app).getComponent().getPackageName());
        assertEquals("เพิ่มแอป", Shortcut.find("extra2").name(app)); // once is enough
        install(MAPS, "Maps");
        Shortcut.find("extra1").pick(app, new ComponentName(MAPS, MAPS + ".Main")); // the owner's choice wins
        assertEquals("Maps", Shortcut.find("extra1").name(app));
        assertEquals("CarPlay", Shortcut.find("extra2").name(app));
        Shortcut.find("phone").pick(app, new ComponentName(ZLINK, ZLINK + ".Main"));
        assertEquals("เพิ่มแอป", Shortcut.find("extra2").name(app));
    }

    @Test public void carPlayOpensAfterTheStart() throws Exception {
        install(ZLINK, "ZLink");
        MainActivity a = start();
        a.starting();
        press(a, "แล้วเปิดต่อ: ไม่เปิด");
        press(a, "แล้วเปิดต่อ: แผนที่");
        assertTrue(visible(a, "แล้วเปิดต่อ: CarPlay"));
        shoot(a, "start-carplay");
        assertEquals("carplay", Prefs.startOpen(app));
        clear();
        MainActivity.front = false;
        new Start().onReceive(app, new Intent("com.fyt.boot.ACCON"));
        pass(8_100);
        assertEquals(ZLINK, started().getComponent().getPackageName());
    }

    @Test public void neverComesOverCarPlay() {
        Prefs.of(app).edit().putBoolean("start_home", true).putString("start_open", "maps").commit();
        zlink("MAIN_PAGE_SHOW");
        new Start().onReceive(app, new Intent("com.fyt.boot.ACCON"));
        pass(20_000);
        assertNull(started());
        zlink("MAIN_PAGE_HIDDEN");
        pass(60_000);
        new Start().onReceive(app, new Intent("com.fyt.boot.ACCON"));
        pass(2_100);
        assertNotNull(started());
        zlink(null); // a message without words
    }

    // ---- helpers ----

    private void zlink(String s) { new Start().onReceive(app, new Intent(ZLINK).putExtra("status", s)); }
    private void clear() { while (started() != null) { } }
    private Intent started() { return Shadows.shadowOf(app).getNextStartedActivity(); }
    private static void pass(long ms) { ShadowLooper.idleMainLooper(ms, TimeUnit.MILLISECONDS); }

    private void install(String p, String name) {
        ShadowPackageManager pm = Shadows.shadowOf(app.getPackageManager());
        ComponentName n = new ComponentName(p, p + ".Main");
        ActivityInfo i = pm.addActivityIfNotPresent(n);
        i.nonLocalizedLabel = name;
        pm.addOrUpdateActivity(i);
        IntentFilter f = new IntentFilter(Intent.ACTION_MAIN);
        f.addCategory(Intent.CATEGORY_LAUNCHER);
        pm.addIntentFilterForActivity(n, f);
    }

    private void drive(float kmh) {
        for (int i = 0; i < 3; i++) {
            Location l = new Location("gps");
            l.setTime(1_790_000_000_000L + i * 1_000); l.setSpeed(kmh / 3.6f); l.setAccuracy(5); l.setBearing(45); l.setAltitude(12);
            Drive.onFix(app, l);
        }
    }

    /** As a real Fit of 2019 answered (OBDb/Honda-Fit), at 46 degrees. */
    private static final String GEARBOX = "027\r0:6223019E7FEF\r1:60000000031F00\r2:0000000B265200\r3:3119247C442B00\r4:645D568D008446\r5:00000000005555";

    /** What a car answers that knows nearly everything, but has no simple oxygen sensor. */
    private static Map<String, String> full() {
        Map<String, String> m = new HashMap<>();
        m.put("0100", "41001E3F8001"); m.put("0120", "412010000011"); m.put("0140", "414010000005"); m.put("0160", "416002000000");
        m.put("0124", "41247F1E6000"); m.put("0167", "4167037A6F"); m.put("013C", "413C1130"); m.put("ATDPN", "A7"); m.put("222301", GEARBOX);
        m.put("010C", "410C1F40"); m.put("0105", "410582"); m.put("0104", "410440"); m.put("010F", "410F4B"); m.put("0111", "411128");
        m.put("010E", "410E98"); m.put("0106", "410683"); m.put("0107", "41077E"); m.put("010B", "410B28"); m.put("0144", "41448000");
        m.put("015E", "415E0050"); m.put("0110", "41100200"); m.put("010D", "410D3C"); m.put("ATRV", "14.2V"); m.put("ATZ", "ELM327 v1.5");
        return m;
    }

    /** A pretend ELM327 on a real socket. */
    private static final class Reader implements AutoCloseable {
        final Set<String> asked = new ConcurrentSkipListSet<>();
        private final ServerSocket server = new ServerSocket(0, 1, InetAddress.getLoopbackAddress());
        Reader(Map<String, String> car) throws Exception {
            Thread t = new Thread(() -> {
                try (Socket s = server.accept()) {
                    StringBuilder b = new StringBuilder();
                    for (int c; (c = s.getInputStream().read()) >= 0; ) {
                        if (c != '\r') { b.append((char) c); continue; }
                        String q = b.toString();
                        b.setLength(0);
                        asked.add(q);
                        String r = car.get(q);
                        s.getOutputStream().write(((r != null ? r : q.startsWith("AT") ? "OK" : "NO DATA") + "\r\r>").getBytes("US-ASCII"));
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
            waitFor(() -> Obd.state == Obd.Phase.READY);
        }
        @Override public void close() throws Exception { Obd.want(); Obd.stop(); server.close(); }
    }

    private interface Check { boolean ok(); }
    private static void waitFor(Check c) throws Exception {
        for (int i = 0; i < 800; i++) { if (c.ok()) return; Thread.sleep(10); }
        fail("waited too long, state " + Obd.state);
    }

    private static MainActivity start() { return Robolectric.buildActivity(MainActivity.class).setup().get(); }
    private static View root(MainActivity a) { return ((FrameLayout) a.findViewById(android.R.id.content)).getChildAt(0); }
    private static DialsView dials(MainActivity a) { DialsView v = find(root(a), DialsView.class); assertNotNull(v); return v; }

    private static <T> T find(View v, Class<T> k) {
        if (k.isInstance(v)) return k.cast(v);
        if (v instanceof ViewGroup) for (int i = ((ViewGroup) v).getChildCount() - 1; i >= 0; i--) { T t = find(((ViewGroup) v).getChildAt(i), k); if (t != null) return t; }
        return null;
    }

    /** The topmost visible view with these words, or null. */
    private static View named(View v, String s) {
        if (v.getVisibility() != View.VISIBLE) return null;
        if (v instanceof ViewGroup) for (int i = ((ViewGroup) v).getChildCount() - 1; i >= 0; i--) { View t = named(((ViewGroup) v).getChildAt(i), s); if (t != null) return t; }
        return v instanceof TextView && s.contentEquals(((TextView) v).getText()) || v.getContentDescription() != null && s.contentEquals(v.getContentDescription()) ? v : null;
    }
    private static boolean visible(MainActivity a, String s) { return named(root(a), s) != null; }

    private static void press(MainActivity a, String s) {
        View v = named(root(a), s);
        assertNotNull("no " + s, v);
        while (!v.hasOnClickListeners() && v.getParent() instanceof View) v = (View) v.getParent();
        assertTrue(s, v.performClick());
        ShadowLooper.idleMainLooper();
    }

    private static void settle(MainActivity a) {
        View v = root(a);
        android.util.DisplayMetrics d = a.getResources().getDisplayMetrics();
        ShadowLooper.idleMainLooper();
        v.measure(View.MeasureSpec.makeMeasureSpec(d.widthPixels, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(d.heightPixels, View.MeasureSpec.EXACTLY));
        v.layout(0, 0, d.widthPixels, d.heightPixels);
    }

    private static void send(View v, int what, long at, long down, float x, float y) { MotionEvent e = MotionEvent.obtain(down, at, what, x, y, 0); v.dispatchTouchEvent(e); e.recycle(); }
    private static void touch(DialsView v, int i) {
        settle((MainActivity) v.getContext());
        float[] p = v.middle(i);
        long t = SystemClock.uptimeMillis();
        send(v, MotionEvent.ACTION_DOWN, t, t, p[0], p[1]);
        send(v, MotionEvent.ACTION_UP, t + 40, t, p[0], p[1]);
        ShadowLooper.idleMainLooper();
    }
    private static void fling(DialsView v) {
        long t = SystemClock.uptimeMillis();
        send(v, MotionEvent.ACTION_DOWN, t, t, 900, 400);
        for (int i = 1; i <= 6; i++) send(v, MotionEvent.ACTION_MOVE, t + i * 10, t, 900 - i * 90, 400);
        send(v, MotionEvent.ACTION_UP, t + 70, t, 340, 400);
        ShadowLooper.idleMainLooper();
    }

    /** Every gauge whole on the screen, and none over another. */
    private static void inside(DialsView v) {
        int n = v.shown().size();
        for (int i = 0; i < n; i++) {
            float[] p = v.middle(i);
            float r = v.radius();
            assertTrue("gauge " + i, p[0] - r >= 0 && p[0] + r <= v.getWidth() && p[1] - r >= 0 && p[1] + r * 1.25f <= v.getHeight());
            for (int j = 0; j < i; j++) { float[] q = v.middle(j); assertTrue(i + " over " + j, Math.hypot(p[0] - q[0], p[1] - q[1]) > 2 * r); }
        }
    }

    private static void shoot(MainActivity a, String name) throws Exception {
        settle(a);
        View v = root(a);
        Bitmap b = Bitmap.createBitmap(v.getWidth(), v.getHeight(), Bitmap.Config.ARGB_8888);
        for (int i = 0; i < 12; i++) { SystemClock.sleep(150); b.eraseColor(0); v.draw(new Canvas(b)); }
        File f = new File("build/shots/" + android.os.Build.VERSION.SDK_INT + "-" + name + ".png");
        f.getParentFile().mkdirs();
        try (FileOutputStream o = new FileOutputStream(f)) { b.compress(Bitmap.CompressFormat.PNG, 100, o); }
    }
}
