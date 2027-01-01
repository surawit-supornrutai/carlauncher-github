package com.jazzhome.launcher;

import static org.junit.Assert.*;

import android.Manifest;
import android.app.Application;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.hardware.usb.UsbDevice;
import android.hardware.usb.UsbManager;
import android.provider.Settings;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.LinkedBlockingQueue;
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
import org.robolectric.shadow.api.Shadow;
import org.robolectric.shadows.ShadowLooper;
import org.robolectric.util.ReflectionHelpers;

/** A reader on a USB cable, and the car data of a QF head unit. */
@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = {26, 33}, qualifiers = "w1280dp-h720dp-land-mdpi")
public class NewIn18Test {
    private final Application app = RuntimeEnvironment.getApplication();

    @Before @After public void clean() { Obd.stop(); Unit.forget(app); Drive.last = null; }

    // ---- the cable ----

    /** A pretend chip with an ELM327 behind it that runs at one speed; at any other it talks rubbish. */
    private static final class Cable implements Usb.Wire {
        final Usb.Chip chip;
        final int right;
        final List<String> told = new ArrayList<>();
        final LinkedBlockingQueue<byte[]> out = new LinkedBlockingQueue<>();
        volatile boolean closed, pulled;
        private int step, count, speed;
        private final StringBuilder line = new StringBuilder();
        Cable(Usb.Chip c, int speed) { chip = c; right = speed; }

        @Override public synchronized boolean tell(int type, int request, int value, int index, byte[] data) {
            told.add(type + "/" + request);
            if (chip == Usb.Chip.FTDI && request == 3) speed = value == 0x4E + 0xC000 && index == 0 ? 38_400 : value == 26 && index == 0 ? 115_200 : value == 312 + 0x4000 && index == 0 ? 9_600 : value == 6 ? 500_000 : -1;
            if (chip == Usb.Chip.CH340 && request == 0x9A && value == 0x1312) { count = index & 0xFF00; step = index & 7; assertTrue((index & 0x80) != 0); }
            if (chip == Usb.Chip.CH340 && request == 0x9A && value == 0x0F2C) speed = (int) Math.round(1_532_620_800.0 / (0x10000 - count - index) / Math.pow(8, 3 - step));
            if (chip == Usb.Chip.CP210 && request == 0x1E) speed = data[0] & 255 | (data[1] & 255) << 8 | (data[2] & 255) << 16;
            return true;
        }
        @Override public int read(byte[] into) {
            try {
                byte[] b = out.poll(20, TimeUnit.MILLISECONDS);
                if (b == null) { if (chip != Usb.Chip.FTDI) return -1; into[0] = 1; into[1] = 0x60; return 2; }
                System.arraycopy(b, 0, into, 0, b.length);
                return b.length;
            } catch (InterruptedException e) { return -1; }
        }
        @Override public synchronized boolean write(byte[] b) {
            if (pulled) return false;
            for (byte c : b) {
                if (c != '\r') { line.append((char) c); continue; }
                String q = line.toString();
                line.setLength(0);
                boolean good = Math.abs(speed - right) < right * .03;
                String a = !good ? "\u00fe\u0003>" : q.startsWith("AT") ? q.equals("ATRV") ? "14.2V" : "ELM327 v1.5" : q.equals("0100") ? "410000000000" : q.equals("010C") ? "410C1F40" : "NO DATA";
                packets(a + (good ? "\r\r>" : ""));
            }
            return true;
        }
        private void packets(String s) {
            int head = chip == Usb.Chip.FTDI ? 2 : 0;
            for (int i = 0; i < s.length(); i += 64 - head) {
                ByteArrayOutputStream o = new ByteArrayOutputStream();
                if (head > 0) { o.write(1); o.write(0x60); }
                for (int k = i; k < Math.min(s.length(), i + 64 - head); k++) o.write(s.charAt(k));
                out.add(o.toByteArray());
            }
        }
        @Override public int packet() { return 64; }
        @Override public void close() { closed = true; }
    }

    private static Obd.Door door(Cable c) { return w -> { Usb.Serial s = new Usb.Serial(c, c.chip); w.hold(s); return s.open(); }; }

    @Test public void everyChipCarriesTheReader() throws Exception {
        for (Usb.Chip c : Usb.Chip.values()) for (int speed : new int[] { 38_400, 9_600 }) {
            Cable cable = new Cable(c, speed);
            Obd.start(door(cable));
            waitFor(() -> Obd.rpm() != null && Obd.volt() != null);
            assertEquals(2000f, Obd.rpm(), 0);
            assertEquals(14.2f, Obd.volt(), 0);
            Obd.stop();
            waitFor(() -> cable.closed);
        }
    }

    @Test public void aPulledCableShowsNoOldNumbers() throws Exception {
        Cable cable = new Cable(Usb.Chip.CH340, 38_400);
        Obd.start(door(cable));
        waitFor(() -> Obd.rpm() != null);
        cable.pulled = true;
        waitFor(() -> Obd.state == Obd.Phase.NO_READER && cable.closed);
        ShadowLooper.idleMainLooper(4, TimeUnit.SECONDS); // the clock of a test stands still by itself
        assertNull(Obd.rpm());
    }

    @Test public void anotherThingOnTheSameChipIsNoReader() throws Exception {
        Cable cable = new Cable(Usb.Chip.CP210, 1_234);
        Obd.start(door(cable));
        waitFor(() -> Obd.state == Obd.Phase.NO_READER);
        waitFor(() -> cable.closed);
    }

    @Test public void knowsTheChips() {
        assertEquals(Usb.Chip.FTDI, Usb.chip(0x0403, 0x6001));
        assertEquals(Usb.Chip.CH340, Usb.chip(0x1A86, 0x7523));
        assertEquals(Usb.Chip.CP210, Usb.chip(0x10C4, 0xEA60));
        assertNull(Usb.chip(0x0781, 0x5567)); // a memory stick
        assertTrue(Usb.Serial.reader("ATI\rELM327 v1.5\r\r>"));
        assertFalse(Usb.Serial.reader("\u00fe\u0003>"));
        assertFalse(Usb.Serial.reader(""));
    }

    @Test public void theCableIsPickedOnTheEnginePage() {
        MainActivity a = start();
        a.engine();
        assertTrue(visible(a, "ยังไม่พบสาย"));
        UsbDevice d = Shadow.newInstanceOf(UsbDevice.class);
        ReflectionHelpers.setField(d, "mName", "/dev/bus/usb/001/002");
        ReflectionHelpers.setField(d, "mVendorId", 0x1A86);
        ReflectionHelpers.setField(d, "mProductId", 0x7523);
        UsbManager m = (UsbManager) app.getSystemService(Context.USB_SERVICE);
        Shadows.shadowOf(m).addOrUpdateUsbDevice(d, false);
        a.engine();
        assertTrue(visible(a, "แตะเพื่ออนุญาต"));
        shoot(a, "engine-usb");
        press(a, "ตัวอ่านแบบสาย USB");
        assertEquals("usb", Prefs.obd(app));
        assertTrue(visible(a, "ตัวอ่านแบบสาย USB ✓"));
        press(a, "เลิกใช้ตัวอ่าน");
        assertEquals("", Prefs.obd(app));
    }

    @Test public void plugStartsNothingVisible() {
        assertTrue(Robolectric.buildActivity(Plugged.class).create().get().isFinishing());
    }

    // ---- the head unit ----

    private static byte[] bytes(String hex) {
        hex = hex.replace(" ", "");
        byte[] b = new byte[hex.length() / 2];
        for (int i = 0; i < b.length; i++) b[i] = (byte) Integer.parseInt(hex.substring(i * 2, i * 2 + 2), 16);
        return b;
    }
    private void send(String hex) { app.sendBroadcast(new Intent(Unit.SHARE).putExtra(Unit.EXTRA, bytes(hex))); ShadowLooper.idleMainLooper(600, TimeUnit.MILLISECONDS); }
    private void qf() { PackageInfo p = new PackageInfo(); p.packageName = Unit.PACKAGE; Shadows.shadowOf(app.getPackageManager()).installPackage(p); }

    @Test public void showsWhatTheUnitHearsFromTheCar() {
        qf();
        MainActivity a = start();
        a.carInfo();
        assertTrue(visible(a, "ยังไม่มีข้อมูลเข้ามา"));
        assertTrue(visible(a, "adb shell pm grant com.jazzhome.launcher"));
        assertFalse(visible(a, "รหัสกล่อง CANBUS"));
        send("2E 03 40");
        assertTrue(visible(a, "เปิด: หน้าขวา"));
        send("2E 03 00");
        assertTrue(visible(a, "ปิดหมด"));
        send("2E 01 C0 00 46 00 00 32 32 00 00");
        assertTrue(visible(a, "25.0°C · พัดลม 6 · A/C เปิด"));
        send("2E 02 00 00 00 00 80 003C 07D0 00E1 FFFF 0A2C2A 0DAC 0000");
        assertTrue(visible(a, "ความเร็ว 60 · รอบ 2000 · น้ำมัน 22.5 · ไปได้อีก 350.0 · เลขไมล์ 66666.6"));
        app.sendBroadcast(new Intent(Unit.REVERSE)); ShadowLooper.idleMainLooper(600, TimeUnit.MILLISECONDS);
        assertTrue(visible(a, "เกียร์ถอย"));
        shoot(a, "unit-data");
        send("2E 02 00 00 00 00 00 0000 0000 0000 FFFF 000000 FFFF 0000");
        assertTrue(visible(a, "ค่าว่าง"));
    }

    @Test public void oddMessagesDoNoHarm() {
        qf();
        MainActivity a = start();
        a.carInfo();
        for (String s : new String[] { "", "2E", "2E 03", "00 03 40", "2E 7F 00", "2E FF 00", "2E 01 80", "2E 02 01" }) send(s);
        app.sendBroadcast(new Intent(Unit.SHARE)); ShadowLooper.idleMainLooper(600, TimeUnit.MILLISECONDS);
        assertEquals("--", Unit.doors());
        assertEquals("--", Unit.air());
        assertNull(Dial.RPM.value()); // it stays on that page until a real car has shown the numbers are right
    }

    @Test public void joinsTheListAndLeavesTheOthersOnIt() {
        qf();
        Settings.Global.putString(app.getContentResolver(), "KeyAllPackages", "com.a.b,com.c.d");
        Shadows.shadowOf(app).grantPermissions(Manifest.permission.WRITE_SECURE_SETTINGS);
        MainActivity a = start();
        a.carInfo();
        assertFalse(Unit.listed(app));
        press(a, "ลงชื่อรับข้อมูลจากจอ");
        assertEquals("com.a.b,com.c.d,com.jazzhome.launcher", Settings.Global.getString(app.getContentResolver(), "KeyAllPackages"));
        assertTrue("" + Settings.Global.getString(app.getContentResolver(), "com.jazzhome.launcherKeyShareAcState"), Unit.listed(app));
        assertTrue(text(root(a), "ได้ลงชื่อ") + "", visible(a, "ลงชื่อรับแล้ว"));
        assertEquals("com.a.b,com.c.d,com.jazzhome.launcher", Settings.Global.getString(app.getContentResolver(), "KeyAllPackages"));
        assertTrue(Unit.join(app)); // twice is no harm
        assertEquals("com.a.b,com.c.d,com.jazzhome.launcher", Settings.Global.getString(app.getContentResolver(), "KeyAllPackages"));
    }

    @Test public void otherUnitsSeeThePageAsBefore() {
        MainActivity a = start();
        a.carInfo();
        assertTrue(visible(a, "รหัสกล่อง CANBUS"));
        assertFalse(visible(a, "ข้อมูลดิบ"));
    }

    // ---- help ----

    private interface Check { boolean ok(); }
    private static void waitFor(Check c) throws Exception {
        for (int i = 0; i < 1_500; i++) { if (c.ok()) return; Thread.sleep(10); }
        fail("waited too long, state " + Obd.state);
    }
    private MainActivity start() {
        Prefs.of(app).edit().clear().commit();
        return Robolectric.buildActivity(MainActivity.class).setup().get();
    }
    private static View root(MainActivity a) { return a.getWindow().getDecorView(); }
    private static TextView text(View v, String s) {
        if (v.getVisibility() != View.VISIBLE) return null;
        if (v instanceof TextView && ((TextView) v).getText().toString().contains(s)) return (TextView) v;
        if (v instanceof ViewGroup) for (int i = 0; i < ((ViewGroup) v).getChildCount(); i++) { TextView t = text(((ViewGroup) v).getChildAt(i), s); if (t != null) return t; }
        return null;
    }
    private static boolean visible(MainActivity a, String s) { return text(root(a), s) != null; }
    private static void press(MainActivity a, String s) {
        for (View v = text(root(a), s); v != null; v = v.getParent() instanceof View ? (View) v.getParent() : null) if (v.performClick()) return;
        fail("no key " + s);
    }
    private static void shoot(MainActivity a, String name) {
        View v = root(a);
        v.measure(View.MeasureSpec.makeMeasureSpec(1280, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(720, View.MeasureSpec.EXACTLY));
        v.layout(0, 0, 1280, 720);
        Bitmap b = Bitmap.createBitmap(1280, 720, Bitmap.Config.ARGB_8888);
        v.draw(new Canvas(b));
        File f = new File("build/shots/" + android.os.Build.VERSION.SDK_INT + "-" + name + ".png");
        f.getParentFile().mkdirs();
        try (FileOutputStream o = new FileOutputStream(f)) { b.compress(Bitmap.CompressFormat.PNG, 100, o); } catch (java.io.IOException e) { throw new AssertionError(e); }
    }
}
