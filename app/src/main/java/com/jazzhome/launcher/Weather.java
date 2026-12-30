package com.jazzhome.launcher;

import android.location.Location;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.Locale;
import org.json.JSONException;
import org.json.JSONObject;

/** Temperature and PM2.5 from Open-Meteo. The position is rounded to about 11 km before it leaves the car. */
final class Weather {
    static final long EVERY_MS = 20 * 60_000L, RETRY_MS = 60_000L, OLD_MS = 2 * 60 * 60_000L;
    static Integer temperature, code, pm25, rain;
    static Long sunset;
    /** Three later moments today: hour, degrees, weather code. */
    static int[][] next;

    static final class Report { int temperature, code; Integer rain; Long sunset; int[][] next; }

    private static long nextAt, weatherAt, dustAt;
    private static boolean busy;

    private static boolean listening;

    /** The car often starts before its internet does. */
    static void listen(android.content.Context c) {
        if (listening) return;
        listening = true;
        try {
            c.getSystemService(android.net.ConnectivityManager.class).registerDefaultNetworkCallback(new android.net.ConnectivityManager.NetworkCallback() {
                private boolean good;
                @Override public void onAvailable(android.net.Network n) { good = false; }
                @Override public void onLost(android.net.Network n) { good = false; }
                @Override public void onCapabilitiesChanged(android.net.Network n, android.net.NetworkCapabilities k) {
                    boolean now = k.hasCapability(android.net.NetworkCapabilities.NET_CAPABILITY_VALIDATED);
                    if (now && !good) new Handler(Looper.getMainLooper()).post(Weather::online);
                    good = now;
                }
            });
        } catch (RuntimeException e) { listening = false; } // it still tries again every minute
    }

    /** Do not wait for the next try, unless the figures are new enough. */
    static void online() {
        long now = SystemClock.elapsedRealtime();
        if (temperature == null || pm25 == null || now - Math.min(weatherAt, dustAt) > EVERY_MS) nextAt = 0;
    }
    static boolean due() { return !busy && SystemClock.elapsedRealtime() >= nextAt; }
    static void later(long ms) { nextAt = SystemClock.elapsedRealtime() + ms; }

    static void maybeLoad(Location l) {
        long now = SystemClock.elapsedRealtime();
        if (now - weatherAt > OLD_MS) { temperature = code = rain = null; sunset = null; next = null; }
        if (now - dustAt > OLD_MS) pm25 = null;
        if (l == null || busy || now < nextAt) return;
        busy = true;
        String at = String.format(Locale.US, "latitude=%.1f&longitude=%.1f", l.getLatitude(), l.getLongitude());
        new Thread(() -> {
            Report w = null;
            Integer d = null;
            try { w = parseWeather(get("https://api.open-meteo.com/v1/forecast?" + at + "&current=temperature_2m,weather_code&hourly=temperature_2m,weather_code,precipitation_probability&daily=sunset&forecast_days=2&timezone=auto&timeformat=unixtime")); }
            catch (IOException | JSONException ignored) { }
            try { d = parseDust(get("https://air-quality-api.open-meteo.com/v1/air-quality?" + at + "&current=pm2_5")); }
            catch (IOException | JSONException ignored) { }
            Report weather = w;
            Integer dust = d;
            new Handler(Looper.getMainLooper()).post(() -> {
                long t = SystemClock.elapsedRealtime();
                busy = false;
                if (weather != null) { temperature = weather.temperature; code = weather.code; rain = weather.rain; sunset = weather.sunset; next = weather.next; weatherAt = t; }
                if (dust != null) { pm25 = dust; dustAt = t; }
                nextAt = t + (weather != null && dust != null ? EVERY_MS : RETRY_MS);
            });
        }, "weather").start();
    }

    static Report parseWeather(String json) throws JSONException {
        JSONObject all = new JSONObject(json), c = all.getJSONObject("current"), h = all.optJSONObject("hourly"), d = all.optJSONObject("daily");
        Report r = new Report();
        r.temperature = (int) Math.round(c.getDouble("temperature_2m"));
        r.code = c.getInt("weather_code");
        long now = c.optLong("time");
        if (d != null && d.optJSONArray("sunset") != null) {
            for (int i = 0; i < d.getJSONArray("sunset").length() && r.sunset == null; i++)
                if (d.getJSONArray("sunset").getLong(i) > now) r.sunset = d.getJSONArray("sunset").getLong(i) * 1000;
        }
        if (h == null) return r;
        org.json.JSONArray at = h.getJSONArray("time"), t = h.getJSONArray("temperature_2m"), k = h.getJSONArray("weather_code"), p = h.getJSONArray("precipitation_probability");
        int first = 0;
        while (first + 1 < at.length() && at.getLong(first + 1) <= now) first++;
        if (!p.isNull(first)) r.rain = p.getInt(first);
        if (first + 6 >= at.length()) return r;
        int[][] n = new int[3][];
        java.util.Calendar cal = java.util.Calendar.getInstance();
        for (int i = 0; i < 3; i++) {
            int x = first + (i + 1) * 2;
            if (t.isNull(x) || k.isNull(x)) return r;
            cal.setTimeInMillis(at.getLong(x) * 1000);
            n[i] = new int[] { cal.get(java.util.Calendar.HOUR_OF_DAY), (int) Math.round(t.getDouble(x)), k.getInt(x) };
        }
        r.next = n;
        return r;
    }

    static int icon(int code) {
        return code <= 1 ? R.drawable.ic_sun : code <= 48 ? R.drawable.ic_cloud : code >= 95 ? R.drawable.ic_storm : R.drawable.ic_rain;
    }

    static int parseDust(String json) throws JSONException {
        return (int) Math.round(new JSONObject(json).getJSONObject("current").getDouble("pm2_5"));
    }

    private static String get(String url) throws IOException {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        c.setConnectTimeout(10_000);
        c.setReadTimeout(10_000);
        try (InputStream in = c.getInputStream()) {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[4096];
            for (int n; (n = in.read(buf)) > 0; ) out.write(buf, 0, n);
            return out.toString("UTF-8");
        } finally { c.disconnect(); }
    }

    /** WMO weather codes. */
    static String words(int code) {
        if (code == 0) return "ฟ้าโปร่ง";
        if (code <= 2) return "มีเมฆบางส่วน";
        if (code == 3) return "เมฆมาก";
        if (code <= 48) return "หมอก";
        if (code <= 57) return "ฝนปรอย";
        if (code <= 67 || code >= 80 && code <= 82) return "ฝนตก";
        if (code >= 95) return "พายุฝนฟ้าคะนอง";
        return "หิมะ";
    }

    /** Thai Pollution Control Department 24-hour PM2.5 bands, used here as a rough guide for the current value. */
    static int dustColor(int v) { return v <= 15 ? 0xFF4FB3FF : v <= 25 ? 0xFF4CD07D : v <= 37 ? 0xFFFFD23F : v <= 75 ? 0xFFFF9838 : 0xFFFF4D4D; }
    static String dustWords(int v) { return v <= 15 ? "ดีมาก" : v <= 25 ? "ดี" : v <= 37 ? "ปานกลาง" : v <= 75 ? "เริ่มมีผล" : "มีผลต่อสุขภาพ"; }
}
