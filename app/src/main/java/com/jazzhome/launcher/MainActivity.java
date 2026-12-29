package com.jazzhome.launcher;

import android.Manifest;
import android.app.Activity;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.location.LocationManager;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.FrameLayout;
import android.widget.GridView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;

public class MainActivity extends Activity {
    private static final int BG = 0xFF0B0E13, CARD = 0xFF151A22, KEY = 0xFF232A36, TEXT = 0xFFF5F7FA, DIM = 0xFF98A2B3;
    private static final String[] DAYS = { "อาทิตย์", "จันทร์", "อังคาร", "พุธ", "พฤหัสบดี", "ศุกร์", "เสาร์" };
    private static final String[] MONTHS = { "ม.ค.", "ก.พ.", "มี.ค.", "เม.ย.", "พ.ค.", "มิ.ย.", "ก.ค.", "ส.ค.", "ก.ย.", "ต.ค.", "พ.ย.", "ธ.ค." };

    private final Handler clock = new Handler(Looper.getMainLooper());
    private final Runnable tick = new Runnable() { @Override public void run() { refresh(); clock.postDelayed(this, 500); } };
    private FrameLayout root;
    private float unit = 1;      // one design pixel of a 1920x1080 screen
    private int color;
    private boolean asked;
    private Music music;
    private View sheet;
    private int sheetNumber;
    private Runnable back;       // where Back goes from the open page; null is the home screen
    private final List<Runnable> live = new ArrayList<>(); // numbers on the open page that change while driving
    private GaugeView gauge;
    private TextView time, date, temp, sky, dust, dustNote, song, singer, km, tripTime, average, cost, chipA, chipB;
    private ImageView cover, play;
    private Object coverShown;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        music = new Music(this);
        Drive.load(this);
        root = new FrameLayout(this) {
            @Override protected void onSizeChanged(int w, int h, int ow, int oh) { post(MainActivity.this::build); }
        };
        root.setBackgroundColor(BG);
        root.setFitsSystemWindows(true);
        setContentView(root);
    }

    @Override protected void onResume() {
        super.onResume();
        bars();
        if (located()) startDrive();
        else if (!asked) { asked = true; askLocation(); }
        clock.removeCallbacks(tick);
        clock.post(tick);
    }

    @Override protected void onPause() { clock.removeCallbacks(tick); Drive.save(this); super.onPause(); }
    @Override public void onWindowFocusChanged(boolean has) { super.onWindowFocusChanged(has); if (has) bars(); }
    @Override protected void onNewIntent(Intent i) { super.onNewIntent(i); closeSheet(); } // the Home key
    @Override public void onBackPressed() { if (sheet != null) leave(); else if (!isHome()) moveTaskToBack(true); }

    private void bars() {
        getWindow().getDecorView().setSystemUiVisibility(Prefs.fullScreen(this)
            ? View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY | View.SYSTEM_UI_FLAG_FULLSCREEN | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION : 0);
    }

    // ---- location ----

    private boolean located() { return checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED; }
    private void askLocation() { requestPermissions(new String[] { Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION }, 1); }

    @Override public void onRequestPermissionsResult(int code, String[] names, int[] results) { if (located()) startDrive(); }

    private void startDrive() {
        try { startForegroundService(new Intent(this, DriveService.class)); }
        catch (RuntimeException e) { /* Android says we are not on the screen after all; the next resume tries again */ }
    }

    private void fixLocation() {
        if (!located()) {
            // After two refusals Android no longer shows the question, so go to the page with the switch.
            if (shouldShowRequestPermissionRationale(Manifest.permission.ACCESS_FINE_LOCATION)) askLocation();
            else open(appPage());
        } else if (!gpsOn()) open(new Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS));
    }

    private boolean gpsOn() {
        try { return getSystemService(LocationManager.class).isProviderEnabled(LocationManager.GPS_PROVIDER); }
        catch (RuntimeException e) { return false; }
    }

    // ---- the home screen ----

    private void build() {
        int w = root.getWidth(), h = root.getHeight();
        if (w == 0 || h == 0) return;
        unit = Math.min(w / 1920f, h / 1080f);
        color = Prefs.color(this);
        coverShown = this;
        sheet = null;
        back = null;
        live.clear();
        root.removeAllViews();

        LinearLayout page = column();
        page.setPadding(px(36), px(28), px(36), px(30));
        page.addView(topRow(), new LinearLayout.LayoutParams(-1, px(130)));

        LinearLayout middle = row();
        middle.addView(leftColumn(), new LinearLayout.LayoutParams(px(480), -1));
        CarView car = new CarView(this, color);
        car.setContentDescription("โหมดสนามแข่ง");
        car.setOnClickListener(v -> race());
        middle.addView(car, new LinearLayout.LayoutParams(0, -1, 1));
        middle.addView(rightColumn(), new LinearLayout.LayoutParams(px(480), -1));
        LinearLayout.LayoutParams mid = new LinearLayout.LayoutParams(-1, 0, 1);
        mid.setMargins(0, px(14), 0, px(26));
        page.addView(middle, mid);

        page.addView(dock(), new LinearLayout.LayoutParams(-1, px(166)));
        root.addView(page, new FrameLayout.LayoutParams(-1, -1));
        refresh();
    }

    private View topRow() {
        LinearLayout r = row();
        r.setGravity(Gravity.CENTER_VERTICAL);
        time = text(100, TEXT, true);
        r.addView(time);
        date = text(36, DIM, false);
        date.setPadding(px(30), 0, 0, 0);
        r.addView(date, new LinearLayout.LayoutParams(0, -2, 1));

        LinearLayout air = column();
        air.setGravity(Gravity.END);
        dust = text(38, TEXT, true);
        dustNote = text(26, DIM, false);
        air.addView(dust); air.addView(dustNote);
        r.addView(air);

        LinearLayout weather = column();
        weather.setGravity(Gravity.END);
        weather.setPadding(px(56), 0, px(40), 0);
        temp = text(38, TEXT, true);
        sky = text(26, DIM, false);
        weather.addView(temp); weather.addView(sky);
        r.addView(weather);

        ImageView gear = icon(R.drawable.ic_gear, TEXT, 28);
        gear.setBackground(button(CARD, 30));
        gear.setContentDescription("ตั้งค่า");
        gear.setOnClickListener(v -> settings());
        r.addView(gear, new LinearLayout.LayoutParams(px(104), px(104)));
        return r;
    }

    private View leftColumn() {
        LinearLayout c = column();
        c.setBackground(button(CARD, 40));
        c.setPadding(px(34), px(34), px(34), px(34));
        c.setOnClickListener(v -> musicCard());

        cover = new ImageView(this);
        cover.setScaleType(ImageView.ScaleType.CENTER_CROP);
        cover.setClipToOutline(true);
        cover.setBackground(shape(KEY, 28));
        LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(-1, 0, 1);
        cp.bottomMargin = px(24);
        c.addView(cover, cp);
        song = line(40, TEXT, true);
        singer = line(30, DIM, false);
        c.addView(song); c.addView(singer);

        LinearLayout keys = row();
        keys.addView(key(R.drawable.ic_prev, "เพลงก่อนหน้า", KEY, v -> music.skip(false)), weighted(1, 0));
        play = key(R.drawable.ic_play, "เล่นหรือหยุด", color, v -> music.toggle());
        keys.addView(play, weighted(1.3f, 16));
        keys.addView(key(R.drawable.ic_next, "เพลงถัดไป", KEY, v -> music.skip(true)), weighted(1, 16));
        LinearLayout.LayoutParams kp = new LinearLayout.LayoutParams(-1, px(116));
        kp.topMargin = px(24);
        c.addView(keys, kp);
        return c;
    }

    private void musicCard() {
        if (!music.allowed) {
            toast("เปิดสวิตช์ Jazz Home เพื่อให้แสดงชื่อเพลง");
            open(new Intent("android.settings.ACTION_NOTIFICATION_LISTENER_SETTINGS"));
            return;
        }
        Intent i = music.player == null ? null : getPackageManager().getLaunchIntentForPackage(music.player);
        if (i != null) open(i); else tap(Shortcut.ALL[2]);
    }

    private View rightColumn() {
        LinearLayout c = column();
        gauge = new GaugeView(this, color);
        gauge.setOnClickListener(v -> { if (located() && gpsOn()) race(); else fixLocation(); });
        c.addView(gauge, new LinearLayout.LayoutParams(-1, 0, 1));

        LinearLayout trip = column();
        trip.setBackground(button(CARD, 36));
        trip.setPadding(px(22), px(20), px(22), px(20));
        LinearLayout ab = row();
        chipA = chip("ทริป A", false); chipB = chip("ทริป B", true);
        ab.addView(chipA, new LinearLayout.LayoutParams(0, px(76), 1));
        LinearLayout.LayoutParams right = new LinearLayout.LayoutParams(0, px(76), 1);
        right.leftMargin = px(14);
        ab.addView(chipB, right);
        trip.addView(ab);
        LinearLayout a = row(), b = row();
        a.setPadding(px(10), px(12), 0, 0); b.setPadding(px(10), px(4), 0, 0);
        km = fact(a, "ระยะทาง"); cost = fact(a, "ค่าน้ำมัน");
        tripTime = fact(b, "เวลาขับ"); average = fact(b, "เฉลี่ย");
        trip.addView(a); trip.addView(b);
        trip.setOnClickListener(v -> trips());
        trip.setOnLongClickListener(v -> { restart(showsB()); return true; });
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
        p.topMargin = px(12);
        c.addView(trip, p);
        return c;
    }

    private boolean showsB() { return Prefs.of(this).getBoolean("trip_b", false); }

    private TextView chip(String name, boolean second) {
        TextView t = text(30, TEXT, true);
        t.setText(name);
        t.setGravity(Gravity.CENTER);
        t.setBackground(button(showsB() == second ? color : KEY, 24));
        t.setOnClickListener(v -> {
            Prefs.of(this).edit().putBoolean("trip_b", second).apply();
            chipA.setBackground(button(second ? KEY : color, 24));
            chipB.setBackground(button(second ? color : KEY, 24));
            refresh();
        });
        return t;
    }

    private void restart(boolean second) {
        Drive.finish(this, second);
        refresh();
        toast("เริ่มทริป " + (second ? "B" : "A") + " ใหม่แล้ว ของเดิมอยู่ในประวัติ");
    }

    private static String hours(long ms) {
        long min = ms / 60_000;
        return min < 60 ? min + " นาที" : String.format(Locale.US, "%d:%02d ชม.", min / 60, min % 60);
    }
    private static String far(double km) { return String.format(Locale.US, "%,.1f กม.", km); }
    private static String baht(double v) { return v < 0 ? "ยังไม่ตั้ง" : String.format(Locale.US, "%,.0f บาท", v); }

    private TextView fact(LinearLayout into, String label) {
        LinearLayout c = column();
        TextView l = text(25, DIM, false), v = text(38, TEXT, true);
        l.setText(label);
        c.addView(l); c.addView(v);
        into.addView(c, new LinearLayout.LayoutParams(0, -2, 1));
        return v;
    }

    private View dock() {
        LinearLayout r = row();
        r.addView(dockKey("แอปทั้งหมด", R.drawable.ic_apps, null, v -> apps("แอปทั้งหมด", a -> open(Shortcut.launch(a.component))), null), weighted(1, 0));
        for (Shortcut s : Shortcut.ALL) {
            Drawable own = null;
            String label = s.label;
            ComponentName n = s.picked(this);
            if (n != null) try {
                own = getPackageManager().getActivityIcon(n);
                label = String.valueOf(getPackageManager().getActivityInfo(n, 0).loadLabel(getPackageManager()));
            } catch (PackageManager.NameNotFoundException ignored) { }
            r.addView(dockKey(label, s.icon, own, v -> tap(s), v -> { choose(s); return true; }), weighted(1, 18));
        }
        return r;
    }

    private View dockKey(String label, int icon, Drawable own, View.OnClickListener tap, View.OnLongClickListener hold) {
        LinearLayout c = column();
        c.setGravity(Gravity.CENTER);
        c.setBackground(button(CARD, 34));
        ImageView i = icon(icon, TEXT, 0);
        if (own != null) { i.setImageDrawable(own); i.setImageTintList(null); }
        c.addView(i, new LinearLayout.LayoutParams(px(66), px(66)));
        TextView t = line(28, TEXT, false);
        t.setGravity(Gravity.CENTER);
        t.setPadding(px(8), px(8), px(8), 0);
        t.setText(label);
        c.addView(t, new LinearLayout.LayoutParams(-1, -2));
        c.setOnClickListener(tap);
        if (hold != null) c.setOnLongClickListener(hold);
        return c;
    }

    private void tap(Shortcut s) {
        Intent i = s.intent(this);
        if (i == null) choose(s); else open(i);
    }

    private void choose(Shortcut s) { apps("เลือกแอปสำหรับปุ่ม “" + s.label + "”", a -> { s.pick(this, a.component); build(); }); }

    void refresh() {
        if (time == null) return;
        Calendar now = Calendar.getInstance();
        put(time, String.format(Locale.US, "%d:%02d", now.get(Calendar.HOUR_OF_DAY), now.get(Calendar.MINUTE)));
        put(date, "วัน" + DAYS[now.get(Calendar.DAY_OF_WEEK) - 1] + "ที่ " + now.get(Calendar.DAY_OF_MONTH) + " " + MONTHS[now.get(Calendar.MONTH)]);

        boolean fresh = Drive.fresh() && Drive.last.hasSpeed();
        gauge.show(fresh ? (Integer) TripMeter.shownKmh(Drive.last.getSpeed()) : null, fresh ? "RACE ›" : gpsNote());

        TripMeter t = showsB() ? Drive.b : Drive.a;
        put(km, far(t.km()));
        put(tripTime, hours(t.movingMs));
        put(average, String.valueOf(t.averageKmh()));
        put(cost, baht(Fuel.cost(this, t.km())));
        for (Runnable update : live) update.run();

        Weather.maybeLoad(Drive.last);
        put(temp, Weather.temperature == null ? "" : Weather.temperature + "°");
        put(sky, Weather.code == null ? "" : Weather.words(Weather.code));
        put(dust, Weather.pm25 == null ? "" : "PM2.5  " + Weather.pm25);
        put(dustNote, Weather.pm25 == null ? "" : Weather.dustWords(Weather.pm25));
        if (Weather.pm25 != null) dustNote.setTextColor(Weather.dustColor(Weather.pm25));

        music.refresh();
        put(song, !music.allowed ? "แตะเพื่อแสดงชื่อเพลง" : music.title != null ? music.title : music.playing ? "กำลังเล่น" : "ยังไม่มีเพลง");
        put(singer, !music.allowed ? "ต้องเปิดสิทธิ์ครั้งเดียว" : music.artist != null ? music.artist : "");
        Object want = music.cover == null ? "none" : music.cover.getGenerationId();
        if (!want.equals(coverShown)) {
            coverShown = want;
            if (music.cover != null) { cover.setPadding(0, 0, 0, 0); cover.setImageTintList(null); cover.setScaleType(ImageView.ScaleType.CENTER_CROP); cover.setImageBitmap(music.cover); }
            else { cover.setPadding(px(70), px(50), px(70), px(50)); cover.setScaleType(ImageView.ScaleType.FIT_CENTER); cover.setImageResource(R.drawable.ic_music); cover.setImageTintList(ColorStateList.valueOf(color)); }
        }
        int wantPlay = music.playing ? R.drawable.ic_pause : R.drawable.ic_play;
        if (!Integer.valueOf(wantPlay).equals(play.getTag())) { play.setTag(wantPlay); play.setImageResource(wantPlay); }
    }

    // ---- full-screen pages ----

    private LinearLayout sheet(String title) {
        closeSheet();
        LinearLayout c = column();
        c.setBackgroundColor(BG);
        c.setClickable(true);
        c.setPadding(px(60), px(36), px(60), 0);
        LinearLayout head = row();
        head.setGravity(Gravity.CENTER_VERTICAL);
        TextView t = line(52, TEXT, true);
        t.setText(title);
        head.addView(t, new LinearLayout.LayoutParams(0, -2, 1));
        ImageView x = icon(R.drawable.ic_close, TEXT, 28);
        x.setBackground(button(CARD, 30));
        x.setContentDescription("ปิด");
        x.setOnClickListener(v -> leave());
        head.addView(x, new LinearLayout.LayoutParams(px(108), px(108)));
        c.addView(head);
        root.addView(c, new FrameLayout.LayoutParams(-1, -1));
        sheet = c;
        sheetNumber++;
        return c;
    }

    private void closeSheet() { if (sheet != null) root.removeView(sheet); sheet = null; back = null; live.clear(); }
    private void leave() { Runnable to = back; closeSheet(); if (to != null) to.run(); }

    private LinearLayout scrolling(LinearLayout page) {
        ScrollView scroll = new ScrollView(this);
        LinearLayout list = column();
        list.setPadding(0, px(26), 0, px(40));
        scroll.addView(list);
        page.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));
        return list;
    }

    // ---- race display ----

    private String gpsNote() { return !located() ? "แตะเพื่ออนุญาตตำแหน่ง" : !gpsOn() ? "แตะเพื่อเปิด GPS" : "กำลังหาสัญญาณ GPS"; }

    void race() {
        closeSheet();
        FrameLayout f = new FrameLayout(this);
        f.setClickable(true);
        RaceView view = new RaceView(this, color);
        f.addView(view, new FrameLayout.LayoutParams(-1, -1));
        view.setOnClickListener(v -> { if (!Drive.fresh()) fixLocation(); });
        LinearLayout keys = row();
        TextView zero = text(30, TEXT, true);
        zero.setText("ล้างค่า");
        zero.setGravity(Gravity.CENTER);
        zero.setBackground(button(CARD, 26));
        zero.setOnClickListener(v -> { Drive.race.reset(); view.invalidate(); });
        keys.addView(zero, new LinearLayout.LayoutParams(px(180), px(108)));
        ImageView x = icon(R.drawable.ic_close, TEXT, 28);
        x.setBackground(button(CARD, 26));
        x.setContentDescription("ปิด");
        x.setOnClickListener(v -> leave());
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(px(108), px(108));
        p.leftMargin = px(16);
        keys.addView(x, p);
        FrameLayout.LayoutParams at = new FrameLayout.LayoutParams(-2, -2, Gravity.TOP | Gravity.END);
        at.setMargins(0, px(34), px(60), 0);
        f.addView(keys, at);
        root.addView(f, new FrameLayout.LayoutParams(-1, -1));
        sheet = f;
        sheetNumber++;
        live.add(() -> view.show(gpsNote()));
        refresh();
    }

    // ---- trips, fuel and history ----

    void trips() {
        LinearLayout list = scrolling(sheet("ทริปและค่าน้ำมัน"));
        LinearLayout two = row();
        two.addView(tripBox("ทริป A", Drive.a, false), new LinearLayout.LayoutParams(0, -2, 1));
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, -2, 1);
        p.leftMargin = px(20);
        two.addView(tripBox("ทริป B", Drive.b, true), p);
        list.addView(two);

        float price = Fuel.get(this, Fuel.PRICE), rate = Fuel.get(this, Fuel.RATE);
        option(list, "ราคาน้ำมัน: " + (price > 0 ? number(price) + " บาท/ลิตร" : "ยังไม่ตั้ง"), "แตะเพื่อใส่ราคา",
            v -> keypad("ราคาน้ำมัน (บาท/ลิตร)", Fuel.PRICE, 200));
        option(list, "อัตราสิ้นเปลือง: " + (rate > 0 ? number(rate) + " กม./ลิตร" : "ยังไม่ตั้ง"), "ดูจากหน้าปัดรถ หรือระยะทาง ÷ ลิตรที่เติม",
            v -> keypad("อัตราสิ้นเปลือง (กม./ลิตร)", Fuel.RATE, 100));

        heading(list, "ประวัติรายวัน");
        if (Drive.day.meters >= 100) {
            TextView[] t = record(list, "วันนี้");
            live.add(() -> { put(t[0], summary(Drive.day.km(), Drive.day.movingMs, Drive.day.averageKmh(), Drive.day.topKmh())); put(t[1], baht(Fuel.cost(this, Drive.day.km()))); });
        }
        List<History.Entry> days = History.list(this, true), done = History.list(this, false);
        for (History.Entry e : days) fill(record(list, day(e.start)), e);
        if (days.isEmpty() && Drive.day.meters < 100) empty(list, "ยังไม่มีข้อมูล ขับรถแล้วจะบันทึกให้เองทุกวัน");

        heading(list, "ทริปที่จบแล้ว");
        for (History.Entry e : done) {
            String from = day(e.start), to = day(e.end);
            fill(record(list, "ทริป " + e.kind.toUpperCase(Locale.US) + " · " + (from.equals(to) ? from : from + " – " + to)), e);
        }
        if (done.isEmpty()) empty(list, "ทริปจะมาอยู่ที่นี่เมื่อกดเริ่มใหม่");

        if (!days.isEmpty() || !done.isEmpty()) {
            option(list, "ลบประวัติทั้งหมด", "กดค้างเพื่อลบ ทริป A และ B ที่นับอยู่ไม่หาย", v -> toast("กดค้างเพื่อลบประวัติ"));
            list.getChildAt(list.getChildCount() - 1).setOnLongClickListener(v -> { History.clear(this); trips(); toast("ลบประวัติแล้ว"); return true; });
        }
        refresh();
    }

    private View tripBox(String name, TripMeter t, boolean second) {
        LinearLayout c = column();
        c.setBackground(shape(CARD, 30));
        c.setPadding(px(36), px(26), px(36), px(30));
        LinearLayout head = row();
        head.setGravity(Gravity.CENTER_VERTICAL);
        TextView n = text(40, TEXT, true), again = text(30, TEXT, true);
        n.setText(name);
        head.addView(n, new LinearLayout.LayoutParams(0, -2, 1));
        again.setText("เริ่มใหม่");
        again.setGravity(Gravity.CENTER);
        again.setBackground(button(KEY, 24));
        again.setOnClickListener(v -> { restart(second); trips(); });
        head.addView(again, new LinearLayout.LayoutParams(px(190), px(84)));
        c.addView(head);
        LinearLayout a = row(), b = row();
        a.setPadding(0, px(14), 0, px(8));
        TextView d = fact(a, "ระยะทาง"), h = fact(a, "เวลาขับ"), m = fact(a, "ค่าน้ำมัน");
        TextView v1 = fact(b, "เฉลี่ย"), v2 = fact(b, "สูงสุด"), since = fact(b, "เริ่มเมื่อ");
        c.addView(a); c.addView(b);
        live.add(() -> {
            put(d, far(t.km())); put(h, hours(t.movingMs)); put(m, baht(Fuel.cost(this, t.km())));
            put(v1, String.valueOf(t.averageKmh())); put(v2, String.valueOf(t.topKmh())); put(since, t.startedAt == 0 ? "-" : day(t.startedAt));
        });
        return c;
    }

    private void heading(LinearLayout list, String s) {
        TextView t = text(34, TEXT, true);
        t.setText(s);
        t.setPadding(px(10), px(38), 0, 0);
        list.addView(t);
    }

    private void empty(LinearLayout list, String s) {
        TextView t = text(28, DIM, false);
        t.setText(s);
        t.setPadding(px(10), px(12), 0, 0);
        list.addView(t);
    }

    /** One line of the history: returns the views for the numbers and the money. */
    private TextView[] record(LinearLayout list, String title) {
        LinearLayout c = row(), words = column();
        c.setGravity(Gravity.CENTER_VERTICAL);
        c.setBackground(shape(CARD, 26));
        c.setPadding(px(36), px(18), px(36), px(18));
        TextView t = text(32, TEXT, false), sum = text(28, DIM, false), money = text(36, TEXT, true);
        t.setText(title);
        words.addView(t); words.addView(sum);
        c.addView(words, new LinearLayout.LayoutParams(0, -2, 1));
        c.addView(money);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
        p.topMargin = px(12);
        list.addView(c, p);
        return new TextView[] { sum, money };
    }

    private void fill(TextView[] t, History.Entry e) {
        t[0].setText(summary(e.km, e.movingMs, e.average, e.top));
        t[1].setText(e.cost < 0 ? "" : baht(e.cost));
    }

    private static String summary(double km, long ms, int average, int top) {
        return far(km) + " · " + hours(ms) + " · เฉลี่ย " + average + " · สูงสุด " + top;
    }

    private static String day(long at) {
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(at);
        return c.get(Calendar.DAY_OF_MONTH) + " " + MONTHS[c.get(Calendar.MONTH)];
    }

    private static String number(float v) {
        String s = String.format(Locale.US, "%.2f", v);
        return s.endsWith(".00") ? s.substring(0, s.length() - 3) : s;
    }

    /** Own number keys: the keyboard of many head units covers the whole screen. */
    void keypad(String title, String what, float most) {
        LinearLayout page = sheet(title);
        back = this::trips;
        float now = Fuel.get(this, what);
        StringBuilder typed = new StringBuilder();
        TextView shown = text(110, now > 0 ? DIM : TEXT, true); // grey: the old number, replaced by the first key
        shown.setGravity(Gravity.CENTER);
        shown.setText(now > 0 ? number(now) : "0");
        page.addView(shown, new LinearLayout.LayoutParams(-1, -2));
        String[][] rows = { { "1", "2", "3" }, { "4", "5", "6" }, { "7", "8", "9" }, { ".", "0", "ลบ" } };
        for (String[] line : rows) {
            LinearLayout r = row();
            for (int i = 0; i < 3; i++) {
                String k = line[i];
                r.addView(padKey(k, CARD, v -> {
                    if (k.equals("ลบ")) { if (typed.length() > 0) typed.setLength(typed.length() - 1); }
                    else if (accepts(typed.toString(), k)) typed.append(k);
                    shown.setTextColor(TEXT);
                    shown.setText(typed.length() == 0 ? "0" : typed);
                }), weighted(1, i == 0 ? 0 : 18));
            }
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, 0, 1);
            p.topMargin = px(16);
            page.addView(r, p);
        }
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, px(120));
        p.setMargins(0, px(16), 0, px(36));
        page.addView(padKey("บันทึก", color, v -> {
            if (typed.length() > 0) {
                float n = typed.toString().equals(".") ? 0 : Float.parseFloat(typed.toString());
                if (n <= 0 || n > most) { toast("ใส่ตัวเลขมากกว่า 0 และไม่เกิน " + number(most)); return; }
                Fuel.set(this, what, n);
            }
            leave();
        }), p);
    }

    static boolean accepts(String typed, String key) {
        int dot = typed.indexOf('.');
        if (key.equals(".")) return dot < 0;
        return dot < 0 ? typed.length() < 3 : typed.length() - dot <= 2;
    }

    private TextView padKey(String s, int c, View.OnClickListener tap) {
        TextView t = text(48, TEXT, true);
        t.setText(s);
        t.setGravity(Gravity.CENTER);
        t.setBackground(button(c, 28));
        t.setOnClickListener(tap);
        return t;
    }

    private void apps(String title, Consumer<Shortcut.App> done) {
        LinearLayout c = sheet(title);
        int mine = sheetNumber;
        GridView grid = new GridView(this);
        grid.setNumColumns(6);
        grid.setVerticalSpacing(px(18));
        grid.setHorizontalSpacing(px(18));
        grid.setClipToPadding(false);
        grid.setPadding(0, px(26), 0, px(36));
        c.addView(grid, new LinearLayout.LayoutParams(-1, 0, 1));
        Context app = getApplicationContext();
        new Thread(() -> {
            List<Shortcut.App> found = Shortcut.installed(app);
            clock.post(() -> {
                if (sheet != c || mine != sheetNumber) return;
                grid.setAdapter(new AppGrid(found));
                grid.setOnItemClickListener((p, v, at, id) -> { closeSheet(); done.accept(found.get(at)); });
            });
        }, "apps").start();
    }

    private final class AppGrid extends BaseAdapter {
        private final List<Shortcut.App> list;
        AppGrid(List<Shortcut.App> l) { list = new ArrayList<>(l); }
        @Override public int getCount() { return list.size(); }
        @Override public Object getItem(int i) { return list.get(i); }
        @Override public long getItemId(int i) { return i; }
        @Override public View getView(int i, View old, ViewGroup parent) {
            LinearLayout c = (LinearLayout) old;
            if (c == null) {
                c = column();
                c.setGravity(Gravity.CENTER);
                c.setBackground(shape(CARD, 30));
                c.setLayoutParams(new GridView.LayoutParams(-1, px(210)));
                c.addView(new ImageView(MainActivity.this), new LinearLayout.LayoutParams(px(100), px(100)));
                TextView t = line(28, TEXT, false);
                t.setGravity(Gravity.CENTER);
                t.setPadding(px(12), px(14), px(12), 0);
                c.addView(t, new LinearLayout.LayoutParams(-1, -2));
            }
            ((ImageView) c.getChildAt(0)).setImageDrawable(list.get(i).icon);
            ((TextView) c.getChildAt(1)).setText(list.get(i).name);
            return c;
        }
    }

    void settings() {
        LinearLayout list = scrolling(sheet("ตั้งค่า"));

        LinearLayout colors = row();
        colors.setGravity(Gravity.CENTER_VERTICAL);
        TextView t = text(36, TEXT, false);
        t.setText("สีธีม");
        colors.addView(t, new LinearLayout.LayoutParams(0, -2, 1));
        for (int k : Prefs.COLORS) {
            View dot = new View(this);
            GradientDrawable d = shape(k, 45);
            if (k == color) d.setStroke(px(7), TEXT);
            dot.setBackground(d);
            dot.setContentDescription("สีธีม");
            dot.setOnClickListener(v -> { Prefs.of(this).edit().putInt("color", k).apply(); build(); settings(); });
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(px(90), px(90));
            p.leftMargin = px(24);
            colors.addView(dot, p);
        }
        colors.setPadding(px(36), px(20), px(36), px(20));
        colors.setBackground(shape(CARD, 30));
        list.addView(colors);

        option(list, "โหมดสนามแข่ง", "ความเร็ว แรง G เวลา 0-100 กราฟ (แตะที่รูปรถหรือมาตรวัดก็ได้)", v -> { race(); back = this::settings; });
        option(list, "ทริปและค่าน้ำมัน", "ทริป A/B ประวัติ ราคาน้ำมัน", v -> { trips(); back = this::settings; });
        option(list, isHomeOn() ? "กลับไปใช้หน้าโฮมเดิม" : "ใช้เป็นหน้าโฮม",
            isHomeOn() ? "ปิด Jazz Home จากการเป็นหน้าโฮม" : "แนะนำให้ลองใช้จนมั่นใจก่อน", v -> switchHome());
        option(list, "เต็มจอ: " + (Prefs.fullScreen(this) ? "เปิด" : "ปิด"), "ซ่อนแถบของเครื่อง ปัดจากขอบจอเพื่อเรียกกลับมา", v -> {
            Prefs.of(this).edit().putBoolean("full", !Prefs.fullScreen(this)).apply(); bars(); settings(); });
        option(list, "สิทธิ์แสดงชื่อเพลง: " + (music.allowed ? "เปิดแล้ว" : "ยังไม่เปิด"), "อ่านเฉพาะชื่อเพลง ไม่อ่านข้อความแจ้งเตือน",
            v -> open(new Intent("android.settings.ACTION_NOTIFICATION_LISTENER_SETTINGS")));
        option(list, "สิทธิ์ของแอป", "ตำแหน่ง และ Allow restricted settings (เมนู 3 จุดมุมขวาบน)", v -> open(appPage()));
        option(list, "คืนค่าปุ่มลัด", "ให้ปุ่มด้านล่างกลับไปเป็นแบบแรก", v -> { for (Shortcut s : Shortcut.ALL) s.pick(this, null); build(); toast("คืนค่าแล้ว"); });
        option(list, "ตั้งค่าของเครื่อง", "Wi-Fi, Bluetooth, เสียง", v -> open(new Intent(Settings.ACTION_SETTINGS)));

        TextView about = text(26, DIM, false);
        about.setText("Jazz Home 1.2 · อากาศและฝุ่น: Open-Meteo.com (ค่าจากแบบจำลอง ไม่ใช่สถานีวัด)\nส่งตำแหน่งแบบปัดเศษราว 11 กม. ให้ Open-Meteo เท่านั้น ข้อมูลทริปอยู่ในเครื่อง · ไม่เกี่ยวข้องกับ Honda");
        about.setPadding(px(36), px(30), px(36), 0);
        list.addView(about);
    }

    private void option(LinearLayout list, String title, String note, View.OnClickListener tap) {
        LinearLayout c = column();
        c.setBackground(button(CARD, 30));
        c.setPadding(px(36), px(22), px(36), px(22));
        TextView a = text(36, TEXT, false), b = text(27, DIM, false);
        a.setText(title); b.setText(note);
        c.addView(a); c.addView(b);
        c.setOnClickListener(tap);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
        p.topMargin = px(16);
        list.addView(c, p);
    }

    // ---- being the home screen ----

    private ComponentName alias() { return new ComponentName(getPackageName(), "com.jazzhome.launcher.AsHome"); }
    private boolean isHomeOn() { return getPackageManager().getComponentEnabledSetting(alias()) == PackageManager.COMPONENT_ENABLED_STATE_ENABLED; }

    private boolean isHome() {
        android.content.pm.ResolveInfo r = getPackageManager().resolveActivity(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME), PackageManager.MATCH_DEFAULT_ONLY);
        return r != null && getPackageName().equals(r.activityInfo.packageName);
    }

    private void switchHome() {
        boolean on = !isHomeOn();
        getPackageManager().setComponentEnabledSetting(alias(),
            on ? PackageManager.COMPONENT_ENABLED_STATE_ENABLED : PackageManager.COMPONENT_ENABLED_STATE_DISABLED, PackageManager.DONT_KILL_APP);
        settings();
        if (!on) { toast("กลับไปใช้หน้าโฮมเดิมแล้ว"); return; }
        toast("เลือก Jazz Home แล้วกด “ทุกครั้ง”");
        Intent page = new Intent(Settings.ACTION_HOME_SETTINGS);
        // Units without that page ask by themselves when Home is pressed.
        try { startActivity(page); } catch (RuntimeException e) { open(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)); }
    }

    // ---- small helpers ----

    private Intent appPage() { return new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + getPackageName())); }

    private void open(Intent i) {
        try { startActivity(i); }
        catch (RuntimeException e) { toast("เปิดไม่ได้ในเครื่องนี้"); } // missing, or not open to other apps
    }

    private void toast(String s) { Toast.makeText(this, s, Toast.LENGTH_LONG).show(); }
    private int px(float v) { return Math.round(v * unit); }
    private LinearLayout row() { return new LinearLayout(this); }
    private LinearLayout column() { LinearLayout l = new LinearLayout(this); l.setOrientation(LinearLayout.VERTICAL); return l; }
    private static void put(TextView t, String s) { if (!s.contentEquals(t.getText())) t.setText(s); }

    private TextView text(float size, int c, boolean strong) {
        TextView t = new TextView(this);
        t.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, size * unit);
        t.setTextColor(c);
        if (strong) t.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        return t;
    }

    private TextView line(float size, int c, boolean strong) {
        TextView t = text(size, c, strong);
        t.setSingleLine();
        t.setEllipsize(TextUtils.TruncateAt.END);
        return t;
    }

    private LinearLayout.LayoutParams weighted(float w, float left) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, -1, w);
        p.leftMargin = px(left);
        return p;
    }

    private GradientDrawable shape(int c, float r) { GradientDrawable d = new GradientDrawable(); d.setColor(c); d.setCornerRadius(px(r)); return d; }
    private Drawable button(int c, float r) { return new RippleDrawable(ColorStateList.valueOf(0x33FFFFFF), shape(c, r), shape(Color.WHITE, r)); }

    private ImageView icon(int id, int c, float pad) {
        ImageView i = new ImageView(this);
        i.setImageResource(id);
        i.setImageTintList(ColorStateList.valueOf(c));
        i.setPadding(px(pad), px(pad), px(pad), px(pad));
        return i;
    }

    private ImageView key(int id, String says, int c, View.OnClickListener tap) {
        ImageView i = icon(id, TEXT, 30);
        i.setBackground(button(c, 28));
        i.setContentDescription(says);
        i.setOnClickListener(tap);
        return i;
    }
}
