package com.jazzhome.launcher;

import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.content.pm.PackageInstaller;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Newer versions from this project's GitHub releases. A release is found by its tag (v1.7) and its file by name (JazzHome-1.7.apk).
 * Looking costs a few hundred bytes. Nothing is downloaded or installed until the owner asks, and Android itself
 * refuses a file that is not signed with the same key as this app. As a receiver it hears how the installation goes.
 */
public final class Update extends BroadcastReceiver {
    enum Phase { IDLE, CHECKING, LATEST, FOUND, LOADING, INSTALLING }

    static final long RETRY_MS = 5 * 60_000L, EVERY_MS = 12 * 60 * 60_000L;
    private static final int MOST = 80 << 20;
    private static final Pattern TAG = Pattern.compile("/releases/tag/v(\\d{1,4}(?:\\.\\d{1,4}){1,2})$");
    static String site = "https://github.com/surawit-supornrutai/carlauncher-github/releases";

    static Phase phase = Phase.IDLE;
    static String newer, trouble;
    static int percent;
    private static long nextAt;

    static String mine(Context c) {
        try { return c.getPackageManager().getPackageInfo(c.getPackageName(), 0).versionName; }
        catch (PackageManager.NameNotFoundException e) { throw new IllegalStateException(e); }
    }

    /** Called all the time; looks once after the start and then twice a day. */
    static void maybeCheck(Context c) {
        if (SystemClock.elapsedRealtime() < nextAt || !Prefs.updates(c)) return;
        if (phase == Phase.IDLE || phase == Phase.LATEST) check(c, true);
    }

    static void check(Context context, boolean quiet) {
        if (busy()) return;
        Context c = context.getApplicationContext();
        nextAt = SystemClock.elapsedRealtime() + RETRY_MS;
        phase = Phase.CHECKING;
        trouble = null;
        String mine = mine(c);
        work(() -> {
            String latest = latest();
            return () -> {
                nextAt = SystemClock.elapsedRealtime() + EVERY_MS;
                newer = latest != null && compare(latest, mine) > 0 ? latest : null;
                phase = newer != null ? Phase.FOUND : Phase.LATEST;
            };
        }, e -> { phase = newer != null ? Phase.FOUND : Phase.IDLE; if (!quiet) trouble = "ตรวจไม่ได้ ลองดูว่าจอต่ออินเทอร์เน็ตอยู่"; });
    }

    static boolean busy() { return phase == Phase.CHECKING || phase == Phase.LOADING; }

    /** The newest release, or null when there is none yet. GitHub answers with the address of its page. */
    static String latest() throws IOException {
        HttpURLConnection h = open(site + "/latest");
        try {
            h.setInstanceFollowRedirects(false);
            h.setRequestMethod("HEAD");
            int code = h.getResponseCode();
            String to = h.getHeaderField("Location");
            if (code < 300 || code > 399 || to == null) throw new IOException("answer " + code);
            Matcher m = TAG.matcher(to);
            if (m.find()) return m.group(1);
            if (to.endsWith("/releases")) return null;
            throw new IOException(to);
        } finally { h.disconnect(); }
    }

    static int compare(String a, String b) {
        String[] x = a.split("\\."), y = b.split("\\.");
        for (int i = 0; i < Math.max(x.length, y.length); i++) {
            int d = (i < x.length ? Integer.parseInt(x[i]) : 0) - (i < y.length ? Integer.parseInt(y[i]) : 0);
            if (d != 0) return d;
        }
        return 0;
    }

    /** Downloads the new version, looks whether it is one, and hands it to Android, which asks the owner. */
    static void install(Context context) {
        if (busy() || newer == null) return;
        Context c = context.getApplicationContext();
        String version = newer;
        phase = Phase.LOADING;
        percent = 0;
        trouble = null;
        work(() -> {
            File f = new File(c.getCacheDir(), "update.apk");
            try {
                load(site + "/download/v" + version + "/JazzHome-" + version + ".apk", f);
                verify(c, f);
                hand(c, f);
            } finally { f.delete(); }
            return () -> phase = Phase.INSTALLING;
        }, e -> { phase = Phase.FOUND; trouble = e instanceof Strange ? "ไฟล์ที่ได้ไม่ใช่ Jazz Home รุ่นใหม่ จึงไม่ติดตั้ง" : "ดาวน์โหลดไม่สำเร็จ ลองใหม่อีกครั้ง"; });
    }

    static final class Strange extends IOException { Strange(String s) { super(s); } }

    static void load(String from, File to) throws IOException {
        HttpURLConnection h = open(from);
        try {
            if (h.getResponseCode() != 200) throw new IOException("answer " + h.getResponseCode());
            long all = h.getContentLengthLong(), done = 0;
            if (all > MOST) throw new Strange("too big");
            try (InputStream in = h.getInputStream(); OutputStream out = new FileOutputStream(to)) {
                byte[] b = new byte[32_768];
                for (int n; (n = in.read(b)) > 0; ) {
                    out.write(b, 0, n);
                    done += n;
                    if (done > MOST) throw new Strange("too big");
                    if (all > 0) percent = (int) (done * 100 / all);
                }
            }
            if (all > 0 && done != all) throw new IOException("cut off");
        } finally { h.disconnect(); }
    }

    @SuppressWarnings("deprecation")
    static void verify(Context c, File f) throws IOException {
        PackageInfo p = c.getPackageManager().getPackageArchiveInfo(f.getPath(), 0);
        if (p == null || !c.getPackageName().equals(p.packageName)) throw new Strange("another app");
        try { if (p.versionCode <= c.getPackageManager().getPackageInfo(c.getPackageName(), 0).versionCode) throw new Strange("not newer"); }
        catch (PackageManager.NameNotFoundException e) { throw new IllegalStateException(e); }
    }

    private static void hand(Context c, File f) throws IOException {
        PackageInstaller all = c.getPackageManager().getPackageInstaller();
        PackageInstaller.SessionParams want = new PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL);
        want.setAppPackageName(c.getPackageName());
        int id = all.createSession(want);
        try (PackageInstaller.Session s = all.openSession(id)) {
            try (InputStream in = new FileInputStream(f); OutputStream out = s.openWrite("app", 0, f.length())) {
                byte[] b = new byte[32_768];
                for (int n; (n = in.read(b)) > 0; ) out.write(b, 0, n);
                s.fsync(out);
            }
            // Android fills in the result, so this one has to be changeable. It names this very class.
            s.commit(PendingIntent.getBroadcast(c, id, new Intent(c, Update.class), PendingIntent.FLAG_UPDATE_CURRENT | (Build.VERSION.SDK_INT >= 31 ? PendingIntent.FLAG_MUTABLE : 0)).getIntentSender());
        } catch (IOException | RuntimeException e) {
            try { all.abandonSession(id); } catch (RuntimeException ignored) { }
            throw e;
        }
    }

    @Override public void onReceive(Context c, Intent i) {
        int status = i.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE);
        if (status == PackageInstaller.STATUS_PENDING_USER_ACTION) {
            Intent ask = i.getParcelableExtra(Intent.EXTRA_INTENT);
            try { c.startActivity(ask.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); return; }
            catch (RuntimeException e) { status = PackageInstaller.STATUS_FAILURE; }
        }
        if (status == PackageInstaller.STATUS_SUCCESS) return;
        phase = newer != null ? Phase.FOUND : Phase.IDLE;
        trouble = status == PackageInstaller.STATUS_FAILURE_ABORTED ? "ยังไม่ได้ติดตั้ง"
            : status == PackageInstaller.STATUS_FAILURE_STORAGE ? "ที่เก็บข้อมูลในจอไม่พอ"
            : status == PackageInstaller.STATUS_FAILURE_CONFLICT ? "ติดตั้งไม่ได้ เพราะไฟล์เซ็นด้วยกุญแจคนละตัวกับรุ่นที่ใช้อยู่"
            : "จอนี้ไม่ยอมให้ติดตั้ง";
    }

    private static HttpURLConnection open(String url) throws IOException {
        HttpURLConnection h = (HttpURLConnection) new URL(url).openConnection();
        h.setConnectTimeout(15_000);
        h.setReadTimeout(20_000);
        h.setUseCaches(false);
        return h;
    }

    private interface Job { Runnable run() throws IOException; }

    /** Runs the job on its own thread and what it returns, or the failure, on the main one. */
    private static void work(Job job, java.util.function.Consumer<Exception> failed) {
        Handler main = new Handler(Looper.getMainLooper());
        new Thread(() -> {
            Runnable then;
            try { then = job.run(); } catch (IOException | RuntimeException e) { then = () -> failed.accept(e); }
            main.post(then);
        }, "update").start();
    }
}
