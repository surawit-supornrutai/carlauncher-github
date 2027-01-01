package com.jazzhome.launcher;

import android.Manifest;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.SystemClock;
import android.provider.Settings;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/**
 * What head units with QF firmware (model K706 among them) hear from the car's CAN box. The unit's own car app tells it to
 * launchers that are on a list in the system settings. This only listens; nothing goes to the car. So far it feeds the
 * car data page alone, to learn what a real Jazz sends.
 *
 * Names and byte positions are facts about the unit, learnt from Dashwheel by Alexandre Leblanc; the code is our own.
 */
final class Unit extends BroadcastReceiver {
    static final String PACKAGE = "com.qf.vehicle";
    static final String SHARE = "com.qf.vehicle.action.DATA_SHARE", EXTRA = "extra_DATA_SHARE";
    static final String REVERSE = "com.qf.action.BACKCAR_START", FORWARD = "com.qf.action.BACKCAR_STOP";
    private static final String LIST = "KeyAllPackages";
    private static final String[] WISHES = { "KeyShareCarbodyState", "KeyShareAcState", "KeyShareDoorWindow" };
    private static final int START = 0x2E, AIR = 1, BODY = 2, DOORS = 3;
    private static final String[] DOOR = { "หน้าซ้าย", "หน้าขวา", "หลังซ้าย", "หลังขวา", "ฝาท้าย", "ฝากระโปรง" };

    private static Unit listener;
    /** The newest message of each kind, as it came. */
    private static final byte[][] last = new byte[5][];
    private static long heard;
    static int count;
    static Boolean reverse;

    private Unit() { }

    static boolean here(Context c) {
        try { c.getPackageManager().getPackageInfo(PACKAGE, 0); return true; } catch (PackageManager.NameNotFoundException e) { return false; }
    }

    static void listen(Context c) {
        if (listener != null || !here(c)) return;
        IntentFilter f = new IntentFilter(SHARE);
        f.addAction(REVERSE);
        f.addAction(FORWARD);
        Unit u = new Unit();
        if (Build.VERSION.SDK_INT >= 33) c.getApplicationContext().registerReceiver(u, f, Context.RECEIVER_EXPORTED);
        else c.getApplicationContext().registerReceiver(u, f);
        listener = u;
    }

    static void forget(Context c) {
        if (listener != null) c.getApplicationContext().unregisterReceiver(listener);
        listener = null;
        Arrays.fill(last, null);
        heard = count = 0;
        reverse = null;
    }

    @Override public void onReceive(Context c, Intent i) {
        String a = i.getAction();
        if (REVERSE.equals(a) || FORWARD.equals(a)) { reverse = REVERSE.equals(a); hear(); }
        else if (SHARE.equals(a)) take(i.getByteArrayExtra(EXTRA));
    }

    static void take(byte[] b) {
        if (b == null || b.length < 3 || b[0] != START || b[1] < 0 || b[1] >= last.length) return;
        last[b[1]] = b;
        hear();
    }
    private static void hear() { count++; heard = SystemClock.elapsedRealtime(); }

    // ---- being on the list ----

    private static String read(Context c, String key) {
        try { return Settings.Global.getString(c.getContentResolver(), key); } catch (RuntimeException e) { return null; }
    }
    static boolean listed(Context c) {
        String all = read(c, LIST);
        if (all == null || !Arrays.asList(all.split("\\s*,\\s*")).contains(c.getPackageName())) return false;
        for (String w : WISHES) if (!"1".equals(read(c, c.getPackageName() + w))) return false;
        return true;
    }
    static boolean mayJoin(Context c) { return c.checkSelfPermission(Manifest.permission.WRITE_SECURE_SETTINGS) == PackageManager.PERMISSION_GRANTED; }

    /** Adds this app to the list and leaves the others on it. */
    static boolean join(Context c) {
        try {
            String all = read(c, LIST), me = c.getPackageName();
            boolean none = all == null || all.trim().isEmpty() || all.equals("null");
            if (none || !Arrays.asList(all.split("\\s*,\\s*")).contains(me)) Settings.Global.putString(c.getContentResolver(), LIST, none ? me : all + "," + me);
            for (String w : WISHES) Settings.Global.putString(c.getContentResolver(), me + w, "1");
        } catch (RuntimeException e) { return false; }
        return listed(c);
    }

    // ---- what it said ----

    private static int at(byte[] b, int i) { return b[i] & 0xFF; }
    /** A number of some bytes, the highest first. All ones, or a message too short, is a value this car does not send. */
    private static Integer number(byte[] b, int i, int bytes) {
        if (b == null || b.length < i + bytes) return null;
        int v = 0;
        for (int k = 0; k < bytes; k++) v = v << 8 | at(b, i + k);
        return v == (1 << 8 * bytes) - 1 ? null : (Integer) v;
    }

    static String news() {
        return count == 0 ? "ยังไม่มีข้อมูลเข้ามา" : "ได้รับ " + count + " ครั้ง ล่าสุด " + (SystemClock.elapsedRealtime() - heard) / 1000 + " วินาทีก่อน";
    }

    static String doors() {
        byte[] b = last[DOORS];
        if (b == null) return "--";
        List<String> open = new ArrayList<>();
        for (int i = 0; i < DOOR.length; i++) if ((at(b, 2) & 0x80 >> i) != 0) open.add(DOOR[i]);
        return open.isEmpty() ? "ปิดหมด" : "เปิด: " + String.join(", ", open);
    }

    static String air() {
        byte[] b = last[AIR];
        if (b == null || b.length < 9) return "--";
        if ((at(b, 2) & 0x80) == 0) return "ปิด";
        int t = at(b, 7);
        return (t == 0 ? "เย็นสุด" : t == 255 ? "ร้อนสุด" : t == 254 ? "--" : String.format(Locale.US, "%.1f°C", t / 2f)) + " · พัดลม " + (at(b, 4) & 15) + ((at(b, 2) & 0x40) != 0 ? " · A/C เปิด" : " · A/C ปิด");
    }

    /** Zero throughout means a CAN box that leaves the values empty, not a car at rest. */
    static String body() {
        byte[] b = last[BODY];
        if (b == null) return "--";
        Integer speed = number(b, 7, 2), turns = number(b, 9, 2), fuel = number(b, 11, 2), total = number(b, 15, 3), range = number(b, 18, 2);
        boolean any = false;
        for (Integer i : new Integer[] { speed, turns, fuel, total, range }) any |= i != null && i != 0;
        if (!any) return "จอส่งมาแต่เป็นค่าว่าง";
        return "ความเร็ว " + say(speed, 1) + " · รอบ " + say(turns, 1) + " · น้ำมัน " + say(fuel, 10) + " · ไปได้อีก " + say(range, 10) + " · เลขไมล์ " + say(total, 10);
    }
    private static String say(Integer v, int part) { return v == null ? "-" : part == 1 ? v.toString() : String.format(Locale.US, "%.1f", v / (float) part); }

    /** The messages themselves, for a unit that numbers things differently. */
    static String raw() {
        StringBuilder s = new StringBuilder();
        for (int k = 0; k < last.length; k++) if (last[k] != null) {
            if (s.length() > 0) s.append('\n');
            s.append(k).append(':');
            for (int i = 2; i < Math.min(last[k].length, 26); i++) s.append(String.format(Locale.US, i % 4 == 2 ? " %02X" : "%02X", last[k][i]));
        }
        return s.length() == 0 ? "--" : s.toString();
    }
}
