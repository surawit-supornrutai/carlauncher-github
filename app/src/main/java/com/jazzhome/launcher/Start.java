package com.jazzhome.launcher;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.provider.Settings;
import java.util.ArrayList;
import java.util.List;

/**
 * What happens when the car is started: this app comes to the front, and the map or CarPlay if wanted.
 * A unit either boots, or wakes from sleep. Waking is told by the screen going on, and by some makers with a message of their own.
 */
public final class Start extends BroadcastReceiver {
    /** Sent by some units when the ignition is switched on. Which unit sends which is known only from trying. */
    private static final String[] MAKERS = { "com.fyt.boot.ACCON", "com.glsx.boot.ACCON", "com.cayboy.action.ACC_ON", "com.carboy.action.ACC_ON",
        "com.nwd.ACTION_OS_WAKE_UP", "android.intent.action.ACTION_BOOT_IPO", "autochips.intent.action.QB_POWERON" };
    /** ZLink is said to tell with this when CarPlay appears and goes. Not proven on a real unit, so the last word is shown on the settings page. */
    private static final String ZLINK = "com.zjinnova.zlink";
    static final long SLEPT_MS = 60_000, FIRST_MS = 2_000, SECOND_MS = 8_000;

    private static final Handler later = new Handler(Looper.getMainLooper());
    private static boolean listening;
    /** CarPlay is on the screen, as far as is known. */
    static boolean phone;
    private static Runnable finish;
    private static long offAt = -1, wokeAt = -1;

    /** Waking is only heard by a running app; the trip counter keeps this one running. */
    static void listen(Context context) {
        if (listening) return;
        listening = true;
        IntentFilter f = new IntentFilter(Intent.ACTION_SCREEN_ON);
        f.addAction(Intent.ACTION_SCREEN_OFF);
        for (String m : MAKERS) f.addAction(m);
        f.addAction(ZLINK);
        context.getApplicationContext().registerReceiver(new Start(), f);
    }

    static SharedPreferences memory(Context c) { return c.getSharedPreferences("start", Context.MODE_PRIVATE); }

    /** From Android 10 on, only an app that may lie over others can come to the front by itself. */
    static boolean allowed(Context c) { return Build.VERSION.SDK_INT < 29 || Settings.canDrawOverlays(c); }

    @Override public void onReceive(Context c, Intent i) {
        String what = i.getAction();
        if (what == null) return;
        long now = SystemClock.elapsedRealtime();
        if (what.equals(Intent.ACTION_SCREEN_OFF)) { offAt = now; phone = false; cancel(); return; }
        if (what.equals(ZLINK)) { zlink(c, i.getStringExtra("status")); return; }
        if (what.equals(Intent.ACTION_SCREEN_ON)) {
            boolean slept = offAt >= 0 && now - offAt >= SLEPT_MS; // shorter: somebody only rested the screen
            offAt = -1;
            if (!slept) return;
        }
        boolean boot = what.equals(Intent.ACTION_BOOT_COMPLETED) || what.endsWith("QUICKBOOT_POWERON");
        PendingResult hold = boot ? goAsync() : null; // keeps the app alive until both steps are done
        woke(c.getApplicationContext(), what.substring(what.lastIndexOf('.') + 1), hold == null ? () -> { } : hold::finish);
    }

    static void woke(Context c, String why, Runnable done) {
        long now = SystemClock.elapsedRealtime();
        if (wokeAt >= 0 && now - wokeAt < SLEPT_MS) { done.run(); return; } // the same start, told twice
        wokeAt = now;
        note(c, why);
        boolean home = Prefs.startHome(c);
        String open = Prefs.startOpen(c);
        if (!home && open.isEmpty()) { done.run(); return; }
        cancel();
        finish = done;
        if (home) later.postDelayed(() -> front(c), FIRST_MS);
        // Later once more: the unit's own radio or music often opens a few seconds after the start.
        later.postDelayed(() -> { if (open.isEmpty()) front(c); else open(c, open); cancel(); }, SECOND_MS);
    }

    /** Somebody is using the screen: do not take it away. */
    static void cancel() { later.removeCallbacksAndMessages(null); Runnable f = finish; finish = null; if (f != null) f.run(); }

    private static void front(Context c) {
        if (MainActivity.front || phone) return; // never over CarPlay
        go(c, new Intent(c, MainActivity.class));
    }

    private static void zlink(Context c, String status) {
        if (status == null) return;
        if (status.equals("MAIN_PAGE_SHOW")) phone = true;
        if (status.equals("MAIN_PAGE_HIDDEN") || status.startsWith("DISCONNECT") || status.startsWith("EXIT")) phone = false;
        memory(c).edit().putString("zlink", status.substring(0, Math.min(30, status.length()))).apply();
    }

    private static void open(Context c, String what) {
        if (phone) return;
        Intent i = what.equals("carplay") ? Shortcut.CARPLAY.intent(c) : Shortcut.find("maps").intent(c);
        if (i != null) go(c, i);
    }

    private static void go(Context c, Intent i) {
        try { c.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); } catch (RuntimeException ignored) { } // not there, or not allowed
    }

    /** The last starts, to see on a real unit what it tells. */
    private static void note(Context c, String why) {
        List<String> l = notes(c);
        l.add(0, System.currentTimeMillis() + " " + why);
        memory(c).edit().putString("log", String.join("\n", l.subList(0, Math.min(5, l.size())))).apply();
    }

    static List<String> notes(Context c) {
        String s = memory(c).getString("log", "");
        return s.isEmpty() ? new ArrayList<>() : new ArrayList<>(java.util.Arrays.asList(s.split("\n")));
    }

    static void forget() { cancel(); phone = false; offAt = wokeAt = -1; }
}
