package com.jazzhome.launcher;

import static org.junit.Assert.*;

import android.app.Application;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import org.robolectric.shadows.ShadowLooper;

@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = {26, 33})
public class AppTest {
    @Test public void tripAddsUp() {
        TripMeter t = new TripMeter();
        for (int s = 0; s <= 60; s++) t.add(1_000_000 + s * 1000L, 20f, 5f); // 72 km/h for a minute
        assertEquals(1.2, t.km(), .001);
        assertEquals(72, t.averageKmh());
        assertEquals(72, t.topKmh());
        t.add(1_000_000 + 600_000, 20f, 5f); // nine minutes in a tunnel add nothing
        assertEquals(1.2, t.km(), .001);
        t.add(1_000_000 + 90 * 3_600_000L, 0f, 5f); // parked for days: the trip goes on
        assertEquals(1.2, t.km(), .001);
        assertEquals(0, TripMeter.shownKmh(.5f));
    }

    @Test public void timesZeroToHundred() {
        RaceMeter r = new RaceMeter();
        long t = 1_798_000_000_123L; // a real date, as the GPS gives it
        for (int i = 0; i < 5; i++) r.add(t += 1000, 0, Float.NaN);
        long go = t + 400; // leaves between two fixes, 2.5 m/s per second: 11.1 s to 100 km/h
        for (int i = 0; i < 14; i++) { t += 1000; r.add(t, 2.5f * (t - go) / 1000f, 0); }
        assertEquals(11.11, r.lastRun, .1);
        assertEquals(.255, r.forwardG, .01);
        float v = 2.5f * (t - go) / 1000f;
        for (int i = 0; i < 6; i++) { t += 1000; r.add(t, v, 350 + i * 5 >= 360 ? i * 5 - 10 : 350 + i * 5); } // right turn through north
        assertEquals(Math.toRadians(5) * v / 9.81, r.sideG, .02);
        assertEquals(11.11, r.bestRun, .1);
        r.add(t += 60_000, 0, Float.NaN); // a tunnel is not hard braking
        assertEquals(0, r.topBrake, .001);
    }

    @Test public void runThatStopsEarlyDoesNotCount() {
        RaceMeter r = new RaceMeter();
        long t = 1_000_000;
        float[] v = { 0, 5, 10, 5, 0, 0 };
        for (float x : v) r.add(t += 1000, x, 0);
        assertEquals(0, r.lastRun, 0);
        for (int i = 0; i < 400; i++) r.add(t += 1000, 10, 0);
        assertEquals(RaceMeter.KEEP, r.count);
    }

    @Test public void readsWeather() throws Exception {
        Weather.Report r = Weather.parseWeather("{\"current\":{\"time\":7300,\"temperature_2m\":30.6,\"weather_code\":3},\"daily\":{\"sunset\":[5000,90000]},"
            + "\"hourly\":{\"time\":[0,3600,7200,10800,14400,18000,21600,25200,28800,32400],\"temperature_2m\":[1,2,3,4,5.6,6,7,8,9,10],"
            + "\"weather_code\":[0,0,0,0,61,0,95,0,3,0],\"precipitation_probability\":[0,0,40,0,0,0,0,0,0,0]}}");
        assertEquals(31, r.temperature);
        assertEquals(3, r.code);
        assertEquals(40, (int) r.rain);
        assertEquals(90_000_000L, (long) r.sunset);
        assertEquals(6, r.next[0][1]);
        assertEquals(61, r.next[0][2]);
        assertEquals(95, r.next[1][2]);
        assertEquals(26, Weather.parseDust("{\"current\":{\"pm2_5\":25.8}}"));
    }

    @Test @Config(sdk = 33) public void showsAndControlsTheSong() {
        Application app = RuntimeEnvironment.getApplication();
        android.content.ComponentName me = new android.content.ComponentName(app, MusicAccess.class);
        android.provider.Settings.Secure.putString(app.getContentResolver(), "enabled_notification_listeners", me.flattenToString());
        android.media.session.MediaController player = new android.media.session.MediaSession(app, "t").getController();
        org.robolectric.shadows.ShadowMediaController p = Shadows.shadowOf(player);
        p.setPackageName("some.player");
        p.setMetadata(new android.media.MediaMetadata.Builder().putString("android.media.metadata.TITLE", "A").build());
        Shadows.shadowOf(app.getSystemService(android.media.session.MediaSessionManager.class)).addController(player);
        Music m = new Music(app);
        m.refresh();
        assertTrue(m.allowed);
        assertEquals("A", m.title);
        android.media.MediaMetadata next = new android.media.MediaMetadata.Builder().putString("android.media.metadata.TITLE", "B").build();
        p.setMetadata(next);
        p.executeOnMetadataChanged(next);
        ShadowLooper.idleMainLooper();
        m.refresh();
        assertEquals("B", m.title);
    }

    @Test public void oldTripBecomesA() throws Exception {
        Application app = RuntimeEnvironment.getApplication();
        app.getSharedPreferences("trip", 0).edit().clear().putFloat("meters", 5000).putLong("moving", 600_000).putFloat("top", 25).putLong("last", 1_790_000_000_000L).commit();
        java.lang.reflect.Field f = Drive.class.getDeclaredField("loaded");
        f.setAccessible(true);
        f.set(null, false);
        Drive.load(app);
        assertEquals(5, Drive.a.km(), .001);
        assertEquals(0, Drive.b.km(), 0);
    }

    @Test public void remindersAndFillUps() {
        Application app = RuntimeEnvironment.getApplication();
        Drive.total.reset();
        assertNull(Care.soon(app));
        Care.remind(app, 0, 1000);
        Care.fill(app, 30, 1050);
        assertNull(Care.soon(app));
        Drive.total.meters = 600_000;
        assertEquals("น้ำมันเครื่อง อีก 400 กม.", Care.soon(app));
        Care.fill(app, 40, 1500);
        assertEquals(15, Care.kmPerLitre(Care.fills(app), 0), .01);
        assertEquals(0, Care.kmPerLitre(Care.fills(app), 1), 0);
        assertEquals(37.5f, Fuel.get(app, Fuel.PRICE), .001f);
        Drive.total.meters = 1_100_000;
        assertEquals("น้ำมันเครื่อง เลยกำหนด 100 กม.", Care.soon(app));
        Drive.total.reset();
    }

    @Test public void carFiguresAreConverted() {
        CarData d = new CarData(RuntimeEnvironment.getApplication(), () -> { });
        android.os.Bundle b = new android.os.Bundle();
        b.putFloat("value", 5); b.putInt("unit", 2); // 5 litres per 100 km
        assertTrue(d.take(100003, b));
        assertEquals(20, d.average, .001);
        b.putFloat("value", 0);
        d.take(100003, b);
        assertEquals(-1, d.average, 0);
        d.start(); // not a known unit: must do nothing
        assertFalse(d.connected());
    }

    @Test public void fuelNeedsBothNumbers() {
        assertEquals(-1, Fuel.cost(100, 0, 17), 0);
        assertEquals(200, Fuel.cost(100, 40, 20), .001);
    }
}
