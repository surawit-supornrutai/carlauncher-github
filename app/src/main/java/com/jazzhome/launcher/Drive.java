package com.jazzhome.launcher;

import android.content.Context;
import android.content.SharedPreferences;
import android.location.Location;
import android.os.SystemClock;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/** The latest position and the trips, shared by the service that measures and the screen that shows. Main thread only. */
final class Drive {
    static final TripMeter a = new TripMeter(), b = new TripMeter(), day = new TripMeter(), total = new TripMeter();
    static final RaceMeter race = new RaceMeter();
    static Location last;
    /** The last known direction of travel, or NaN before the first drive. Standing still keeps it. */
    static float heading = Float.NaN;
    private static final long SANE = 1_704_067_200_000L; // 2024: some GPS chips report an old date before they have a fix
    private static String dayKey = "";
    private static long lastAt, savedAt;
    private static boolean loaded;

    /** After a backup was put back. */
    static void reload(Context c) { loaded = false; for (TripMeter t : new TripMeter[] { a, b, day, total }) t.reset(); load(c); }

    static void load(Context c) {
        if (loaded) return;
        loaded = true;
        SharedPreferences p = c.getSharedPreferences("trip", Context.MODE_PRIVATE);
        if (p.contains("meters") && !p.contains("a_m")) { // version 1.0 had one trip: it becomes A
            a.meters = p.getFloat("meters", 0);
            a.movingMs = p.getLong("moving", 0);
            a.topMps = p.getFloat("top", 0);
            a.startedAt = p.getLong("last", 0);
        } else read(p, "a_", a);
        read(p, "b_", b);
        read(p, "d_", day);
        read(p, "t_", total);
        dayKey = p.getString("day", "");
    }

    private static void read(SharedPreferences p, String k, TripMeter t) {
        t.meters = Double.longBitsToDouble(p.getLong(k + "m", 0));
        t.movingMs = p.getLong(k + "t", 0);
        t.topMps = p.getFloat(k + "v", 0);
        t.startedAt = p.getLong(k + "s", 0);
    }

    private static void write(SharedPreferences.Editor e, String k, TripMeter t) {
        e.putLong(k + "m", Double.doubleToRawLongBits(t.meters)).putLong(k + "t", t.movingMs).putFloat(k + "v", t.topMps).putLong(k + "s", t.startedAt);
    }

    static void onFix(Context c, Location l) {
        last = l;
        lastAt = SystemClock.elapsedRealtime();
        long at = l.getTime();
        if (at < SANE) return;
        float v = l.hasSpeed() ? l.getSpeed() : 0, accuracy = l.hasAccuracy() ? l.getAccuracy() : 999;
        String today = new SimpleDateFormat("yyyyMMdd", Locale.US).format(new Date(at));
        if (!today.equals(dayKey)) { // the days are kept by themselves; trips A and B run on
            History.add(c, "day", day);
            day.reset();
            dayKey = today;
            save(c);
        }
        a.add(at, v, accuracy);
        b.add(at, v, accuracy);
        day.add(at, v, accuracy);
        total.add(at, v, accuracy);
        if (l.hasBearing() && v > 1.5f) heading = l.getBearing();
        if (l.hasSpeed() && accuracy <= 40f) race.add(at, v, l.hasBearing() ? l.getBearing() : Float.NaN);
        // The unit can lose power at any moment, so keep the trips on disk while driving.
        if (lastAt - savedAt > 10_000) save(c);
    }

    /** Ends trip A or B: it goes to the history and starts again from zero. */
    static void finish(Context c, boolean second) {
        TripMeter t = second ? b : a;
        History.add(c, second ? "b" : "a", t);
        t.reset();
        save(c);
    }

    static void save(Context c) {
        savedAt = SystemClock.elapsedRealtime();
        SharedPreferences.Editor e = c.getSharedPreferences("trip", Context.MODE_PRIVATE).edit();
        write(e, "a_", a); write(e, "b_", b); write(e, "d_", day); write(e, "t_", total);
        e.putString("day", dayKey).apply();
    }

    /** An old speed must never stay on the screen as if it were true. */
    static boolean fresh() { return last != null && SystemClock.elapsedRealtime() - lastAt < 4_000; }
}
