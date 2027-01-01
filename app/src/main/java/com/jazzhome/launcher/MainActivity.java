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
import android.media.AudioManager;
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

    static boolean front;        // on the screen now
    private final Handler clock = new Handler(Looper.getMainLooper());
    private final Runnable tick = new Runnable() { @Override public void run() { refresh(); clock.postDelayed(this, 500); } };
    private FrameLayout root;
    private float unit = 1;      // one design pixel of a 1920x1080 screen
    private int color;
    private boolean asked;
    Music music;
    private View sheet;
    private int sheetNumber;
    private Runnable back;       // where Back goes from the open page; null is the home screen
    private final List<Runnable> live = new ArrayList<>(); // numbers on the open page that change while driving
    private GaugeView gauge;
    private CarView jazz;
    private TextView time, date, temp, sky, dust, dustNote, song, singer, km, tripTime, average, cost, chipA, chipB;
    private ImageView cover, play, gear;
    private Object coverShown;
    private ThemedHome themed;   // null while the classic home screen is used
    private float windowLight = -1;
    private CarData car;
    private int shown;           // the template on the screen
    private String found;        // a backup waiting for a yes
    private final Runnable quietObd = Obd::stop;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        music = new Music(this);
        Drive.load(this);
        Start.listen(this);
        car = new CarData(this, () -> { if (time != null || themed != null) refresh(); });
        root = new FrameLayout(this) {
            @Override protected void onSizeChanged(int w, int h, int ow, int oh) { post(MainActivity.this::build); }
        };
        root.setBackgroundColor(BG);
        root.setFitsSystemWindows(true);
        setContentView(root);
    }

    @Override protected void onResume() {
        super.onResume();
        front = true;
        Start.phone = false;
        bars();
        if (located()) startDrive();
        else if (!asked) { asked = true; askLocation(); }
        car.start();
        clock.removeCallbacks(quietObd);
        startObd();
        clock.removeCallbacks(tick);
        clock.post(tick);
    }

    @Override protected void onPause() { front = false; clock.removeCallbacks(tick); car.stop(); Drive.save(this); clock.postDelayed(quietObd, 60_000); super.onPause(); } // then another app may use the reader
    @Override protected void onDestroy() { clock.removeCallbacks(quietObd); if (isFinishing()) Obd.stop(); else clock.postDelayed(quietObd, 60_000); super.onDestroy(); }
    @Override public boolean dispatchTouchEvent(android.view.MotionEvent e) { Start.cancel(); return super.dispatchTouchEvent(e); }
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

    @Override public void onRequestPermissionsResult(int code, String[] names, int[] results) {
        if (located()) startDrive();
        if (code == 4) { Phone.forget(); settings(); }
        if (code == 3) { startObd(); engine(); back = this::settings; }
    }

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

    void build() {
        int w = root.getWidth(), h = root.getHeight();
        if (w == 0 || h == 0) return;
        unit = Math.min(w / 1920f, h / 1080f);
        color = Prefs.color(this);
        coverShown = this;
        themed = null;
        time = null;
        sheet = null;
        back = null;
        live.clear();
        root.removeAllViews();

        int template = shown = Prefs.template(this);
        if (template > 0) {
            themed = new ThemedHome(this, template, w, h);
            root.addView(themed.view(), new FrameLayout.LayoutParams(-1, -1));
            refresh();
            return;
        }
        LinearLayout page = column();
        page.setPadding(px(36), px(28), px(36), px(30));
        page.addView(topRow(), new LinearLayout.LayoutParams(-1, px(130)));

        LinearLayout middle = row();
        middle.addView(leftColumn(), new LinearLayout.LayoutParams(px(480), -1));
        jazz = new CarView(this, color);
        jazz.setContentDescription("โหมดสนามแข่ง");
        jazz.setOnClickListener(v -> race());
        middle.addView(jazz, new LinearLayout.LayoutParams(0, -1, 1));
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

        gear = icon(R.drawable.ic_gear, TEXT, 28);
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

    void musicCard() {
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
    static String far(double km) { return String.format(Locale.US, "%,.1f กม.", km); }
    static String baht(double v) { return v < 0 ? "ยังไม่ตั้ง" : String.format(Locale.US, "%,.0f บาท", v); }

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
            if (s.id.startsWith("extra")) continue;
            Drawable own = null;
            String label = s.label;
            ComponentName n = s.picked(this);
            if (n != null) try {
                own = getPackageManager().getActivityIcon(n);
                label = String.valueOf(getPackageManager().getActivityInfo(n, 0).loadLabel(getPackageManager()));
            } catch (PackageManager.NameNotFoundException ignored) { }
            r.addView(dockKey(label, s.icon, own, v -> tap(s), v -> { choose(s); return true; }), weighted(1, 18));
        }
        if (Shortcut.hasCarPlay(this)) r.addView(dockKey("CarPlay", R.drawable.ic_phone, Shortcut.CARPLAY.pickedIcon(this), v -> open(Shortcut.CARPLAY.intent(this)), null), weighted(1, 18));
        r.addView(dockKey("แบ่งจอ", R.drawable.ic_split, null, v -> setOff(), v -> { split(); return true; }), weighted(1, 18));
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

    void tap(Shortcut s) {
        Intent i = s.intent(this);
        if (i == null) choose(s); else open(i);
    }

    void choose(Shortcut s) { apps("เลือกแอปสำหรับปุ่ม “" + s.label + "”", a -> { s.pick(this, a.component); build(); }); }

    void refresh() {
        if (Prefs.auto(this) && sheet == null && root.getWidth() > 0 && shown != Prefs.template(this)) { build(); return; }
        Weather.listen(getApplicationContext());
        Weather.maybeLoad(Drive.last);
        Update.maybeCheck(this);
        music.refresh();
        if (themed != null) themed.refresh(); else if (time != null) classic();
        for (Runnable update : live) update.run();
    }

    private void classic() {
        Calendar now = Calendar.getInstance();
        put(time, String.format(Locale.US, "%d:%02d", now.get(Calendar.HOUR_OF_DAY), now.get(Calendar.MINUTE)));
        put(date, "วัน" + DAYS[now.get(Calendar.DAY_OF_WEEK) - 1] + "ที่ " + now.get(Calendar.DAY_OF_MONTH) + " " + MONTHS[now.get(Calendar.MONTH)]);

        boolean fresh = Drive.fresh() && Drive.last.hasSpeed();
        jazz.roll(rolling());
        gear.setImageTintList(ColorStateList.valueOf(Update.newer != null ? 0xFFFFB02E : TEXT));
        gauge.show(fresh ? (Integer) TripMeter.shownKmh(Drive.last.getSpeed()) : null, fresh ? "RACE ›" : gpsNote());

        TripMeter t = showsB() ? Drive.b : Drive.a;
        put(km, far(t.km()));
        put(tripTime, hours(t.movingMs));
        put(average, String.valueOf(t.averageKmh()));
        put(cost, baht(Fuel.cost(this, t.km())));

        put(temp, Weather.temperature == null ? "" : Weather.temperature + "°");
        put(sky, Weather.code == null ? "" : Weather.words(Weather.code));
        put(dust, Weather.pm25 == null ? "" : "PM2.5  " + Weather.pm25);
        put(dustNote, Weather.pm25 == null ? "" : Weather.dustWords(Weather.pm25));
        if (Weather.pm25 != null) dustNote.setTextColor(Weather.dustColor(Weather.pm25));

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

    private void closeSheet() { if (sheet != null) root.removeView(sheet); windowLight(windowLight); sheet = null; back = null; live.clear(); }
    private void leave() { Runnable to = back; closeSheet(); if (to != null) to.run(); }

    private LinearLayout scrolling(LinearLayout page) {
        ScrollView scroll = new ScrollView(this);
        LinearLayout list = column();
        list.setPadding(0, px(26), 0, px(40));
        scroll.addView(list);
        page.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));
        return list;
    }

    // ---- what the templates ask for ----

    Integer speed() { return Drive.fresh() && Drive.last.hasSpeed() ? (Integer) TripMeter.shownKmh(Drive.last.getSpeed()) : null; }
    /** The speed for the wheels: they rest behind an open page. */
    float rolling() { Integer v = speed(); return v == null || sheet != null || !Prefs.spin(this) ? 0 : v; }
    void speedTap() { if (located() && gpsOn()) race(); else fixLocation(); }
    /** Back to an app that was open a moment ago. */
    void recent() {
        List<Shortcut.App> l = Recent.list(this);
        LinearLayout c = sheet("แอปล่าสุด");
        if (l.isEmpty()) { empty(c, "เปิดแอปจากหน้า Jazz Home แล้วจะขึ้นที่นี่"); return; }
        GridView grid = new GridView(this);
        grid.setNumColumns(3);
        grid.setVerticalSpacing(px(24));
        grid.setHorizontalSpacing(px(24));
        grid.setPadding(0, px(40), 0, 0);
        grid.setAdapter(new AppGrid(l));
        grid.setOnItemClickListener((p, v, at, id) -> { closeSheet(); open(Shortcut.launch(l.get(at).component)); });
        c.addView(grid, new LinearLayout.LayoutParams(-1, 0, 1));
    }

    void allApps() { apps("แอปทั้งหมด", a -> open(Shortcut.launch(a.component))); }

    String appName(String pkg) {
        try { return String.valueOf(getPackageManager().getApplicationLabel(getPackageManager().getApplicationInfo(pkg, 0))); }
        catch (PackageManager.NameNotFoundException e) { return "กำลังเล่น"; }
    }

    String date(boolean year) {
        Calendar n = Calendar.getInstance();
        String d = DAYS[n.get(Calendar.DAY_OF_WEEK) - 1] + (year ? "ที่ " : " ") + n.get(Calendar.DAY_OF_MONTH) + " " + MONTHS[n.get(Calendar.MONTH)];
        return year ? "วัน" + d + " " + (n.get(Calendar.YEAR) + 543) : d;
    }

    String heading() {
        if (Float.isNaN(Drive.heading)) return "ทิศจะขึ้นเมื่อรถวิ่ง";
        String[] n = { "เหนือ", "ตะวันออกเฉียงเหนือ", "ตะวันออก", "ตะวันออกเฉียงใต้", "ใต้", "ตะวันตกเฉียงใต้", "ตะวันตก", "ตะวันตกเฉียงเหนือ" };
        return n[Math.round(Drive.heading / 45) % 8] + " " + Math.round(Drive.heading) % 360 + "°";
    }

    static String hhmm(long at) {
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(at);
        return String.format(Locale.US, "%d:%02d", c.get(Calendar.HOUR_OF_DAY), c.get(Calendar.MINUTE));
    }

    boolean muted() { AudioManager m = getSystemService(AudioManager.class); return m.isStreamMute(AudioManager.STREAM_MUSIC) || m.getStreamVolume(AudioManager.STREAM_MUSIC) == 0; }
    int loudness() { return getSystemService(AudioManager.class).getStreamVolume(AudioManager.STREAM_MUSIC); }
    void louder(boolean up) { volume(up ? AudioManager.ADJUST_RAISE : AudioManager.ADJUST_LOWER); }
    void toggleMute() {
        if (!muted()) { volume(AudioManager.ADJUST_MUTE); return; }
        volume(AudioManager.ADJUST_UNMUTE);
        if (muted()) volume(AudioManager.ADJUST_RAISE); // it was turned down to nothing, not muted
    }
    private void volume(int how) {
        try { getSystemService(AudioManager.class).adjustStreamVolume(AudioManager.STREAM_MUSIC, how, 0); }
        catch (SecurityException e) { toast("เครื่องไม่ให้ปรับเสียงตอนนี้"); } // Do not disturb
    }

    /** Two apps beside each other. Android decides whether they may share the screen; otherwise the second is in front. */
    void setOff() {
        Shortcut one = left(), two = right();
        Intent a = one.intent(this), b = two.intent(this);
        if (b == null) { choose(two); return; }
        if (a == null) { toast("ยังไม่มีแอปวิดีโอ เปิดอีกแอปให้ก่อน"); open(b); return; }
        if (a.getComponent() != null && a.getComponent().equals(b.getComponent())) { toast("เลือกแอปให้ต่างกันก่อน"); split(); return; }
        a.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        b.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_LAUNCH_ADJACENT);
        try { startActivities(new Intent[] { a, b }); Recent.note(this, a); Recent.note(this, b); } catch (RuntimeException e) { open(b); }
    }

    private Shortcut left() { return Shortcut.LEFT.picked(this) != null ? Shortcut.LEFT : Shortcut.find("video"); }
    private Shortcut right() { return Shortcut.RIGHT.picked(this) != null ? Shortcut.RIGHT : Shortcut.find("maps"); }
    String pair() { return left().name(this) + " คู่กับ" + (right().id.equals("maps") && right().picked(this) == null ? "แผนที่" : " " + right().name(this)); }

    /** Which two apps. */
    void split() {
        LinearLayout list = scrolling(sheet("แบ่ง 2 จอ"));
        option(list, "แอปที่ 1: " + left().name(this), "แตะเพื่อเลือกแอปอื่น", v -> pickPair(Shortcut.LEFT));
        option(list, "แอปที่ 2: " + right().name(this), "แตะเพื่อเลือกแอปอื่น เช่น เพลง", v -> pickPair(Shortcut.RIGHT));
        option(list, "เปิดคู่กันเลย", pair(), v -> setOff());
        if (Shortcut.LEFT.picked(this) != null || Shortcut.RIGHT.picked(this) != null)
            option(list, "กลับไปใช้คู่เดิม", "วิดีโอคู่กับแผนที่", v -> { Runnable from = back; Shortcut.LEFT.pick(this, null); Shortcut.RIGHT.pick(this, null); build(); split(); back = from; });
        empty(list, "ใช้ได้เมื่อทั้งจอและแอปทั้งสองยอมให้แบ่งจอ" + (android.os.Build.VERSION.SDK_INT < 32 ? " จอนี้เป็น Android รุ่นที่มักเปิดได้ทีละแอป ถ้าแบ่งไม่ได้ให้ใช้ปุ่มแบ่งจอของเครื่อง" : ""));
        empty(list, "วิดีโอสำหรับคนนั่งข้าง หรือดูตอนจอด");
    }

    private void pickPair(Shortcut s) {
        Runnable from = back;
        apps("เลือก" + s.label, a -> { s.pick(this, a.component); build(); split(); back = from; });
        back = () -> { split(); back = from; };
    }


    /** Home or work: drive there, or ask where it is the first time. */
    void goTo(String id) {
        String at = Prefs.of(this).getString("place_" + id, null);
        if (at == null) { place(id); return; }
        Intent go = new Intent(Intent.ACTION_VIEW, Uri.parse("google.navigation:q=" + at)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        try { startActivity(go); }
        catch (RuntimeException e) { open(new Intent(Intent.ACTION_VIEW, Uri.parse("geo:" + at + "?q=" + at)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); }
    }

    void place(String id) {
        String name = id.equals("home") ? "บ้าน" : "ที่ทำงาน";
        LinearLayout list = scrolling(sheet("ตำแหน่ง" + name));
        boolean known = Prefs.of(this).contains("place_" + id);
        option(list, "ใช้ตำแหน่งตอนนี้เป็น" + name, "กดเมื่อจอดรถอยู่ที่" + name + " เก็บไว้ในเครื่องเท่านั้น", v -> {
            if (!Drive.fresh()) { toast("ยังไม่มีสัญญาณ GPS ลองใหม่อีกครั้ง"); return; }
            Prefs.of(this).edit().putString("place_" + id, String.format(Locale.US, "%.6f,%.6f", Drive.last.getLatitude(), Drive.last.getLongitude())).apply();
            closeSheet();
            toast("บันทึก" + name + "แล้ว แตะปุ่มเพื่อนำทาง กดค้างเพื่อแก้");
        });
        if (known) option(list, "ลบตำแหน่ง" + name, "ปุ่มจะกลับมาถามใหม่", v -> { Prefs.of(this).edit().remove("place_" + id).apply(); closeSheet(); toast("ลบแล้ว"); });
        option(list, "เปิดแผนที่", "ค้นหาเส้นทางเอง", v -> tap(Shortcut.find("maps")));
    }

    /** Black, because an app may not switch the panel off. */
    void rest() {
        closeSheet();
        FrameLayout f = new FrameLayout(this);
        f.setBackgroundColor(Color.BLACK);
        TextView t = text(120, 0xFF3A3F48, false);
        t.setGravity(Gravity.CENTER);
        f.addView(t, new FrameLayout.LayoutParams(-1, -1));
        f.setOnClickListener(v -> closeSheet());
        root.addView(f, new FrameLayout.LayoutParams(-1, -1));
        sheet = f;
        sheetNumber++;
        live.add(() -> put(t, hhmm(System.currentTimeMillis())));
        android.view.WindowManager.LayoutParams p = getWindow().getAttributes();
        p.screenBrightness = .01f;
        getWindow().setAttributes(p);
        refresh();
    }

    /** -1 follows the unit's own setting. */
    private void windowLight(float v) {
        windowLight = v;
        android.view.WindowManager.LayoutParams p = getWindow().getAttributes();
        if (p.screenBrightness == v) return;
        p.screenBrightness = v;
        getWindow().setAttributes(p);
    }

    private int light() {
        if (windowLight >= 0) return Math.round(windowLight * 100);
        return Math.round(Settings.System.getInt(getContentResolver(), Settings.System.SCREEN_BRIGHTNESS, 128) / 2.55f);
    }

    private void light(int step) {
        int v = Math.max(10, Math.min(100, Math.round((light() + step) / 10f) * 10));
        if (Settings.System.canWrite(this)) {
            windowLight(-1);
            Settings.System.putInt(getContentResolver(), Settings.System.SCREEN_BRIGHTNESS_MODE, Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL);
            Settings.System.putInt(getContentResolver(), Settings.System.SCREEN_BRIGHTNESS, Math.round(v * 2.55f));
        } else windowLight(v / 100f);
    }

    void soundAndLight() {
        LinearLayout list = scrolling(sheet("เสียงและแสงจอ"));
        AudioManager m = getSystemService(AudioManager.class);
        stepper(list, "เสียง", () -> volume(AudioManager.ADJUST_LOWER), () -> volume(AudioManager.ADJUST_RAISE),
            () -> muted() ? "ปิดเสียง" : m.getStreamVolume(AudioManager.STREAM_MUSIC) + " / " + m.getStreamMaxVolume(AudioManager.STREAM_MUSIC));
        stepper(list, "แสงจอ", () -> light(-10), () -> light(10), () -> light() + "%");
        option(list, "อีควอไลเซอร์", "เปิดหน้าปรับเสียงของเครื่อง ถ้ามี", v -> {
            Intent eq = new Intent(android.media.audiofx.AudioEffect.ACTION_DISPLAY_AUDIO_EFFECT_CONTROL_PANEL).putExtra(android.media.audiofx.AudioEffect.EXTRA_AUDIO_SESSION, 0);
            try { startActivityForResult(eq, 2); } catch (RuntimeException e) { open(new Intent(Settings.ACTION_SOUND_SETTINGS)); }
        });
        if (!Settings.System.canWrite(this)) option(list, "ให้ปรับแสงได้ทุกแอป", "ตอนนี้ปรับได้เฉพาะตอนอยู่ใน Jazz Home แตะเพื่อเปิดสิทธิ์",
            v -> open(new Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS, Uri.parse("package:" + getPackageName()))));
        refresh();
    }

    private void stepper(LinearLayout list, String name, Runnable less, Runnable more, java.util.function.Supplier<String> now) {
        LinearLayout r = row();
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setBackground(shape(CARD, 30));
        r.setPadding(px(36), px(22), px(24), px(22));
        TextView n = text(38, TEXT, false), v = text(46, TEXT, true);
        n.setText(name);
        v.setGravity(Gravity.CENTER);
        r.addView(n, new LinearLayout.LayoutParams(0, -2, 1));
        r.addView(padKey("−", KEY, k -> { less.run(); refresh(); }), new LinearLayout.LayoutParams(px(170), px(120)));
        r.addView(v, new LinearLayout.LayoutParams(px(260), -2));
        r.addView(padKey("+", KEY, k -> { more.run(); refresh(); }), new LinearLayout.LayoutParams(px(170), px(120)));
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
        p.topMargin = px(16);
        list.addView(r, p);
        live.add(() -> put(v, now.get()));
    }

    // ---- choosing a template ----

    void templates() { templates(Prefs.auto(this) && Prefs.night()); }

    private void templates(boolean night) {
        Runnable from = back;
        LinearLayout page = sheet("เลือกหน้าตา");
        int mine = sheetNumber;
        LinearLayout list = scrolling(page);
        boolean auto = Prefs.auto(this);
        int chosen = Prefs.chosen(this, auto && night);
        option(list, "สลับกลางวัน/กลางคืนเอง: " + (auto ? "เปิด" : "ปิด"), auto ? "สลับตามเวลาพระอาทิตย์ขึ้นและตกตรงที่รถอยู่" : "ใช้หน้าตาคนละแบบตอนกลางวันกับกลางคืน", v -> {
            Prefs.of(this).edit().putBoolean("auto", !auto).apply(); build(); templates(); back = from; });
        LinearLayout two = row();
        if (auto) for (boolean n : new boolean[] { false, true }) {
            TextView t = text(34, TEXT, true);
            t.setText((n ? "กลางคืน: " : "กลางวัน: ") + ThemedHome.NAMES[Prefs.chosen(this, n)]);
            t.setGravity(Gravity.CENTER);
            t.setBackground(button(n == night ? color : KEY, 26));
            t.setOnClickListener(v -> { templates(n); back = from; });
            two.addView(t, weighted(1, n ? 24 : 0));
        }
        LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(-1, auto ? px(96) : px(8));
        tp.topMargin = tp.bottomMargin = px(16);
        list.addView(two, tp);
        int across = 3, w = (root.getWidth() - px(120) - px(24) * (across - 1)) / across, h = w * root.getHeight() / root.getWidth();
        LinearLayout r = null;
        for (int i = 0; i < ThemedHome.NAMES.length; i++) {
            int k = i;
            if (i % across == 0) { r = row(); list.addView(r); }
            LinearLayout c = column();
            boolean on = i == chosen;
            c.setBackground(button(on ? Prefs.color(this) : CARD, 24));
            c.setPadding(px(8), px(8), px(8), px(4));
            ImageView pic = new ImageView(this);
            pic.setScaleType(ImageView.ScaleType.FIT_XY);
            pic.setBackground(shape(KEY, 18));
            pic.setClipToOutline(true);
            c.addView(pic, new LinearLayout.LayoutParams(-1, h));
            TextView t = line(32, TEXT, on);
            t.setGravity(Gravity.CENTER);
            t.setPadding(0, px(8), 0, px(10));
            t.setText(ThemedHome.NAMES[i] + (on ? " ✓" : ""));
            c.addView(t, new LinearLayout.LayoutParams(-1, -2));
            c.setOnClickListener(v -> {
                Prefs.of(this).edit().putInt(auto && night ? "template_night" : "template", k).apply();
                build();
                if (auto) { templates(night); back = from; } // the other half of the day may be next
            });
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(w, -2);
            p.leftMargin = i % across == 0 ? 0 : px(24);
            p.bottomMargin = px(24);
            r.addView(c, p);
            // One picture at a time, so the page opens at once on a slow unit.
            clock.postDelayed(() -> { if (sheet == page && mine == sheetNumber) pic.setImageBitmap(preview(k, w, h)); }, 30L * (i + 1));
        }
    }

    /** A centred single line is moved into view just before a window is drawn. This picture has no window, so ask for it. */
    private static void settle(View v) {
        if (v instanceof TextView) ((TextView) v).onPreDraw();
        if (v instanceof ViewGroup) for (int i = 0; i < ((ViewGroup) v).getChildCount(); i++) settle(((ViewGroup) v).getChildAt(i));
    }

    /** The real template, drawn small. */
    private android.graphics.Bitmap preview(int k, int w, int h) {
        View v;
        if (k > 0) v = new ThemedHome(this, k, w, h).view();
        else {
            LinearLayout old = row();
            old.setBackgroundColor(BG);
            old.addView(new CarView(this, Prefs.color(this)), new LinearLayout.LayoutParams(0, -1, 2));
            GaugeView g = new GaugeView(this, Prefs.color(this));
            g.show(64, "");
            old.addView(g, new LinearLayout.LayoutParams(0, -1, 1));
            v = old;
        }
        v.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY));
        v.layout(0, 0, w, h);
        settle(v);
        android.graphics.Bitmap b = android.graphics.Bitmap.createBitmap(w, h, android.graphics.Bitmap.Config.ARGB_8888);
        v.draw(new android.graphics.Canvas(b));
        return b;
    }

    // ---- gauges ----

    void dials(boolean all) {
        closeSheet();
        FrameLayout f = new FrameLayout(this);
        f.setClickable(true);
        DialsView view = new DialsView(this, all, i -> pickDial(i), () -> { if (Dial.withEngine()) again(() -> dials(!all)); });
        f.addView(view, new FrameLayout.LayoutParams(-1, -1));
        LinearLayout keys = row();
        TextView other = headKey(all ? "เกจหลัก" : "เกจทั้งหมด", v -> again(() -> dials(!all)));
        keys.addView(other, headSize(210));
        keys.addView(headKey("สี", v -> { Prefs.of(this).edit().putBoolean("dials_red", !Prefs.redDials(this)).apply(); again(() -> dials(all)); }), headSize(100));
        keys.addView(headKey("ล้างค่า", v -> { DialsView.forget(); view.invalidate(); }), headSize(160));
        ImageView x = icon(R.drawable.ic_close, TEXT, 26);
        x.setBackground(button(CARD, 24));
        x.setContentDescription("ปิด");
        x.setOnClickListener(v -> leave());
        keys.addView(x, headSize(96));
        FrameLayout.LayoutParams at = new FrameLayout.LayoutParams(-2, -2, Gravity.TOP | Gravity.END);
        at.setMargins(0, px(18), px(40), 0);
        f.addView(keys, at);
        root.addView(f, new FrameLayout.LayoutParams(-1, -1));
        sheet = f;
        sheetNumber++;
        live.add(() -> {
            boolean engine = Dial.withEngine();
            other.setVisibility(engine ? View.VISIBLE : View.GONE);
            keys.getChildAt(2).setVisibility(engine && all ? View.VISIBLE : View.GONE);
            view.show(engine ? "OBD2 เชื่อมต่อแล้ว" : Prefs.obd(this).isEmpty() ? "วัดจาก GPS" + (Drive.fresh() ? "" : " · " + gpsNote()) : "วัดจาก GPS · รอตัวอ่าน OBD2", hhmm(System.currentTimeMillis()));
        });
        refresh();
    }

    private TextView headKey(String name, View.OnClickListener tap) {
        TextView t = text(28, TEXT, true);
        t.setText(name);
        t.setGravity(Gravity.CENTER);
        t.setBackground(button(CARD, 24));
        t.setOnClickListener(tap);
        return t;
    }

    private LinearLayout.LayoutParams headSize(float w) { LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(px(w), px(96)); p.leftMargin = px(14); return p; }

    void pickDial(int place) {
        Runnable from = back;
        List<Dial> now = Dial.big(this);
        LinearLayout list = scrolling(sheet("เปลี่ยน “" + now.get(place).name + "” เป็น"));
        back = () -> { dials(false); back = from; };
        for (Dial d : Dial.all()) {
            if (d == now.get(place)) continue;
            option(list, d.name, (d.unit.isEmpty() ? "" : d.unit + " · ") + (d.engine() ? "จากเครื่องยนต์" : "จาก GPS") + (now.contains(d) ? " · อยู่บนหน้าแล้ว จะสลับที่กัน" : ""), v -> { Dial.choose(this, place, d); dials(false); back = from; });
        }
        if (!Dial.withEngine()) empty(list, "เสียบตัวอ่าน OBD2 แล้วจะมีค่าเครื่องยนต์ให้เลือกเพิ่ม");
    }

    // ---- the owner's picture ----

    void photo() {
        LinearLayout list = scrolling(sheet("รูปพื้นหลังของฉัน"));
        boolean has = Photo.has(this);
        option(list, has ? "เปลี่ยนรูป" : "เลือกรูป", "รูปแนวนอนสวยที่สุด กลางรูปจะโล่ง ซ้ายขวามีแผงกระจกบัง", v -> {
            try { startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("image/*"), 12); }
            catch (RuntimeException e) {
                try { startActivityForResult(new Intent(Intent.ACTION_GET_CONTENT).addCategory(Intent.CATEGORY_OPENABLE).setType("image/*"), 12); }
                catch (RuntimeException f) { toast("เครื่องนี้ไม่มีหน้าต่างเลือกไฟล์"); }
            }
        });
        if (has) {
            boolean used = Prefs.template(this) == ThemedHome.MINE;
            if (!used) option(list, "ใช้เป็นหน้าหลัก", "หน้าตา “รูปของฉัน”", v -> useMine());
            String[] places = { "บน", "กลาง", "ล่าง" };
            int now = Prefs.photoPlace(this);
            option(list, "ส่วนของรูปที่แสดง: " + places[now], "สำหรับรูปแนวตั้ง แตะเพื่อเลื่อน แล้วปิดหน้านี้เพื่อดูผล", v -> {
                Runnable from = back;
                Prefs.of(this).edit().putInt("photo_place", (now + 1) % 3).apply(); build(); photo(); back = from; });
            option(list, "ลบรูป", "ลบเฉพาะสำเนาในแอป รูปต้นฉบับยังอยู่", v -> { Runnable from = back; Photo.drop(this); build(); photo(); back = from; });
        }
        empty(list, "รูปเก็บอยู่ในจอนี้เท่านั้น ไม่ถูกส่งไปไหน และไม่อยู่ในไฟล์สำรองข้อมูล");
    }

    private void useMine() {
        Prefs.of(this).edit().putInt(Prefs.auto(this) && Prefs.night() ? "template_night" : "template", ThemedHome.MINE).apply();
        build();
    }

    private void keepPhoto(Uri from) {
        toast("กำลังเตรียมรูป");
        Context c = getApplicationContext();
        new Thread(() -> {
            boolean good;
            try { Photo.keep(c, from); good = true; } catch (java.io.IOException | RuntimeException e) { good = false; }
            boolean kept = good;
            clock.post(() -> { if (kept) useMine(); else toast("เปิดรูปนี้ไม่ได้ ลองเลือกรูป JPG หรือ PNG"); });
        }, "photo").start();
    }

    // ---- when the car is started ----

    void starting() {
        LinearLayout list = scrolling(sheet("เมื่อสตาร์ทรถ"));
        boolean home = Prefs.startHome(this), carplay = Shortcut.hasCarPlay(this);
        String then = Prefs.startOpen(this), next = then.isEmpty() ? "maps" : then.equals("maps") && carplay ? "carplay" : "";
        option(list, "กลับมาหน้า Jazz Home เอง: " + (home ? "เปิด" : "ปิด"), "กันแอปเพลงหรือวิทยุของจอเปิดมาบัง", v -> { Prefs.of(this).edit().putBoolean("start_home", !home).apply(); startSwitched(!home); });
        option(list, "แล้วเปิดต่อ: " + (then.isEmpty() ? "ไม่เปิด" : then.equals("maps") ? "แผนที่" : "CarPlay"), "แตะเพื่อเปลี่ยน" + (carplay ? "เป็นแผนที่หรือ CarPlay" : "") + " เปิดหลังจอพร้อมราว 8 วินาที ถ้าแตะหน้า Jazz Home ก่อนจะไม่เปิด",
            v -> { Prefs.of(this).edit().putString("start_open", next).apply(); startSwitched(!next.isEmpty()); });
        if ((home || !then.isEmpty()) && !Start.allowed(this)) option(list, "ต้องให้สิทธิ์ก่อน: แสดงทับแอปอื่น", "Android 10 ขึ้นไปไม่ให้แอปเปิดตัวเองถ้าไม่มีสิทธิ์นี้ แตะแล้วเปิดสวิตช์ Jazz Home", v -> askOverlay());
        List<String> notes = Start.notes(this);
        empty(list, "ลองครั้งแรกตอนจอดอยู่ และดูว่ากล้องถอยหลังยังขึ้นตามปกติ ถ้าถูกบังให้ปิดสวิตช์ข้างบน");
        empty(list, notes.isEmpty() ? "ยังไม่เคยได้รับสัญญาณสตาร์ทจากจอนี้ ถ้าดับแล้วสตาร์ทใหม่ยังไม่ขึ้น แปลว่าจอนี้ใช้สัญญาณแบบอื่น" : "สัญญาณสตาร์ทที่จอนี้ส่งมา");
        for (String n : notes) { int cut = n.indexOf(' '); long at = Long.parseLong(n.substring(0, cut)); empty(list, day(at) + " " + hhmm(at) + "  " + n.substring(cut + 1)); }
        String z = Start.memory(this).getString("zlink", "");
        if (!z.isEmpty()) empty(list, "ZLink แจ้งล่าสุด: " + z);
    }

    private void startSwitched(boolean on) {
        again(this::starting);
        if (on && !Start.allowed(this)) toast("เหลืออีกขั้น: ให้สิทธิ์แสดงทับแอปอื่น");
    }

    private void askOverlay() {
        try { startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:" + getPackageName()))); }
        catch (RuntimeException e) { open(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION)); }
    }

    // ---- new versions ----

    void updates() {
        LinearLayout page = sheet("อัปเดต"), list = scrolling(page);
        Update.Phase then = Update.phase;
        String trouble = Update.trouble;
        TextView now = text(36, TEXT, false);
        now.setPadding(px(10), 0, 0, px(10));
        list.addView(now);
        live.add(() -> {
            put(now, "ใช้อยู่รุ่น " + Update.mine(this) + " · " + (Update.trouble != null ? Update.trouble
                : Update.phase == Update.Phase.CHECKING ? "กำลังตรวจ" : Update.phase == Update.Phase.LATEST ? "เป็นรุ่นล่าสุดแล้ว"
                : Update.phase == Update.Phase.LOADING ? "กำลังดาวน์โหลด " + Update.percent + "%" : Update.phase == Update.Phase.INSTALLING ? "รอกดติดตั้งในหน้าต่างของ Android"
                : Update.newer != null ? "มีรุ่น " + Update.newer : "ยังไม่ได้ตรวจ"));
            if (Update.phase != then || !java.util.Objects.equals(trouble, Update.trouble)) root.post(() -> { if (sheet == page) again(this::updates); });
        });
        if (Update.newer != null && !Update.busy()) option(list, "ดาวน์โหลดและติดตั้งรุ่น " + Update.newer, "ใช้เน็ตไม่ถึง 1 MB โดยประมาณ ข้อมูลและการตั้งค่าเดิมยังอยู่", v -> installUpdate());
        if (!Update.busy()) option(list, "ตรวจตอนนี้", "ดูว่ามีรุ่นใหม่ใน GitHub หรือไม่", v -> { Update.check(this, false); again(this::updates); });
        boolean auto = Prefs.updates(this);
        option(list, "ตรวจเอง: " + (auto ? "เปิด" : "ปิด"), "แค่บอกว่ามีรุ่นใหม่ ไม่ดาวน์โหลดเอง", v -> { Prefs.of(this).edit().putBoolean("updates", !auto).apply(); again(this::updates); });
        for (Runnable r : new ArrayList<>(live)) r.run();
    }

    private void installUpdate() {
        Integer v = speed();
        if (v != null && v > 0) { toast("จอดรถก่อนแล้วค่อยอัปเดต"); return; }
        if (!getPackageManager().canRequestPackageInstalls()) {
            toast("เปิดสวิตช์ให้ Jazz Home ติดตั้งแอปได้ แล้วกลับมากดอีกครั้ง");
            open(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:" + getPackageName())));
            return;
        }
        Update.install(this);
        again(this::updates);
    }

    // ---- backup ----

    void backup() {
        LinearLayout list = scrolling(sheet("สำรองข้อมูล"));
        option(list, "บันทึกเป็นไฟล์", "เลือกที่เก็บ เช่น แฟลชไดรฟ์ หรือโฟลเดอร์ Download", v -> {
            String name = String.format(Locale.US, "JazzHome-%1$tY%1$tm%1$td.json", Calendar.getInstance());
            try { startActivityForResult(new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("application/json").putExtra(Intent.EXTRA_TITLE, name), 10); }
            catch (RuntimeException e) { saveToDownloads(name); } // units without Android's file window
        });
        option(list, "นำข้อมูลกลับมา", "เลือกไฟล์ที่เคยบันทึกไว้ จะถามก่อนแทนที่", v -> {
            try { startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*"), 11); }
            catch (RuntimeException e) {
                try { startActivityForResult(new Intent(Intent.ACTION_GET_CONTENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*"), 11); }
                catch (RuntimeException f) { toast("เครื่องนี้ไม่มีหน้าต่างเลือกไฟล์"); }
            }
        });
        empty(list, "ในไฟล์มีทริป ประวัติ เติมน้ำมัน การเตือน การตั้งค่า และตำแหน่งบ้านกับที่ทำงาน เก็บไว้ให้ดีและอย่าส่งให้คนอื่น");
    }

    private void saveToDownloads(String name) {
        if (android.os.Build.VERSION.SDK_INT < 29) { toast("เครื่องนี้ไม่มีหน้าต่างเลือกที่เก็บไฟล์"); return; }
        android.content.ContentValues v = new android.content.ContentValues();
        v.put(android.provider.MediaStore.MediaColumns.DISPLAY_NAME, name);
        v.put(android.provider.MediaStore.MediaColumns.MIME_TYPE, "application/json");
        try { save(getContentResolver().insert(android.provider.MediaStore.Downloads.EXTERNAL_CONTENT_URI, v)); }
        catch (RuntimeException e) { toast("บันทึกไม่สำเร็จ"); }
    }

    private void save(Uri to) {
        try (java.io.OutputStream out = to == null ? null : getContentResolver().openOutputStream(to, "wt")) {
            if (out == null) throw new java.io.IOException();
            out.write(Backup.write(this).getBytes(java.nio.charset.StandardCharsets.UTF_8));
        } catch (java.io.IOException | RuntimeException e) { toast("บันทึกไม่สำเร็จ ลองเลือกที่เก็บอื่น"); return; }
        toast("บันทึกข้อมูลแล้ว");
    }

    @Override protected void onActivityResult(int code, int result, Intent data) {
        if (result != RESULT_OK || data == null || data.getData() == null) return;
        if (code == 12) { keepPhoto(data.getData()); return; }
        if (code == 10) save(data.getData());
        if (code != 11) return;
        try (java.io.InputStream in = getContentResolver().openInputStream(data.getData())) {
            if (in == null) throw new java.io.IOException();
            String text = Backup.read(in);
            Backup.check(text);
            found = text;
        } catch (java.io.IOException | org.json.JSONException | RuntimeException e) { toast("ไฟล์นี้ไม่ใช่ข้อมูลสำรองของ Jazz Home หรือไฟล์เสีย"); return; }
        if (root.getWidth() > 0) confirmRestore(); else clock.postDelayed(this::confirmRestore, 1_000); // Android had closed us meanwhile
    }

    void confirmRestore() {
        if (found == null) return;
        String text = found;
        LinearLayout list = scrolling(sheet("นำข้อมูลกลับมา"));
        back = this::backup;
        String when = "";
        try { long at = Backup.check(text); when = day(at) + " " + hhmm(at); } catch (org.json.JSONException ignored) { }
        empty(list, "ข้อมูลสำรองเมื่อ " + when);
        option(list, "แทนที่ข้อมูลตอนนี้", "ทริป ประวัติ และการตั้งค่าตอนนี้จะหายไป", v -> {
            found = null;
            try { Backup.restore(this, text); } catch (org.json.JSONException e) { toast("นำกลับมาไม่สำเร็จ"); return; }
            Obd.stop();
            build();
            bars();
            startObd();
            toast("นำข้อมูลกลับมาแล้ว");
        });
        option(list, "ยกเลิก", "ไม่เปลี่ยนอะไร", v -> { found = null; leave(); });
    }

    // ---- engine figures ----

    private boolean mayBluetooth() { return Phone.may(this); }

    private void askBluetooth(int code) {
        if (shouldShowRequestPermissionRationale(Manifest.permission.BLUETOOTH_CONNECT) || !Prefs.of(this).getBoolean("asked_bt", false)) {
            Prefs.of(this).edit().putBoolean("asked_bt", true).apply();
            requestPermissions(new String[] { Manifest.permission.BLUETOOTH_CONNECT }, code);
        } else open(appPage()); // refused twice: Android no longer asks
    }

    private void startObd() {
        String which = Prefs.obd(this);
        if (which.equals("usb")) Obd.start(Usb.door(getApplicationContext()));
        else if (which.equals("wifi")) Obd.start(Obd.wifi(getApplicationContext()));
        else if (!which.isEmpty() && mayBluetooth()) Obd.start(Obd.bluetooth(getApplicationContext(), which));
    }

    /** Shows a page again after a change, with the same way back. */
    private void again(Runnable page) { Runnable from = back; page.run(); back = from; }

    private void pickObd(String which) {
        Prefs.of(this).edit().putString("obd", which).apply();
        Obd.stop();
        startObd();
        again(this::engine);
    }

    void engine() {
        LinearLayout list = scrolling(sheet("ข้อมูลเครื่องยนต์"));
        String now = Prefs.obd(this);
        TextView[] state = record(list, "สถานะ"), values = record(list, "ค่าจากรถ");
        live.add(() -> {
            String s;
            switch (Obd.state) {
                case CONNECTING: s = "กำลังเชื่อมต่อตัวอ่าน"; break;
                case NO_READER: s = "ต่อตัวอ่านไม่ได้ กำลังลองใหม่ เช็กว่าเสียบอยู่และไม่มีแอปอื่นใช้"; break;
                case NO_CAR: s = "ต่อตัวอ่านได้แล้ว แต่รถยังไม่ตอบ ลองสตาร์ตรถ"; break;
                case READY: s = "เชื่อมต่อแล้ว"; break;
                default: s = now.isEmpty() ? "ยังไม่ได้เลือกตัวอ่าน" : "ยังไม่ได้เชื่อมต่อ";
            }
            put(state[0], s);
            Float load = Obd.load();
            String b = Obd.brief();
            put(values[0], b == null ? "--" : b + (load == null ? "" : String.format(Locale.US, " · โหลด %.0f%%", load)));
        });
        heading(list, "เลือกตัวอ่าน OBD2");
        android.bluetooth.BluetoothManager m = getSystemService(android.bluetooth.BluetoothManager.class);
        android.bluetooth.BluetoothAdapter radio = m == null ? null : m.getAdapter();
        if (radio == null) empty(list, "จอนี้ไม่เปิดให้แอปใช้บลูทูธ ต้องใช้ตัวอ่านแบบ Wi-Fi");
        else if (!mayBluetooth()) option(list, "อนุญาตบลูทูธ", "เพื่อดูตัวอ่านที่จับคู่ไว้", v -> askBluetooth(3));
        else try {
            for (android.bluetooth.BluetoothDevice d : radio.getBondedDevices()) {
                String name = d.getName() == null ? d.getAddress() : d.getName();
                option(list, name + (d.getAddress().equals(now) ? " ✓" : ""), "บลูทูธที่จับคู่ไว้", v -> pickObd(d.getAddress()));
            }
            option(list, "จับคู่ตัวอ่านใหม่", "เปิดหน้าบลูทูธของเครื่อง รหัสมักเป็น 1234 หรือ 0000 แล้วกลับมาเลือกที่นี่", v -> open(new Intent(Settings.ACTION_BLUETOOTH_SETTINGS)));
        } catch (SecurityException e) { empty(list, "เครื่องไม่ให้ใช้บลูทูธ"); }
        android.hardware.usb.UsbDevice cable = Usb.find(this);
        option(list, "ตัวอ่านแบบสาย USB" + (now.equals("usb") ? " ✓" : ""), cable == null ? "ยังไม่พบสาย เสียบแล้วเปิดหน้านี้ใหม่ (ชิป FTDI, CH340 หรือ CP2102)" : Usb.allowed(this, cable) ? "พบสายแล้ว" : "พบสายแล้ว แตะเพื่ออนุญาต แล้วติ๊กให้ใช้ทุกครั้ง", v -> {
            if (cable != null && !Usb.allowed(this, cable)) Usb.ask(this, cable);
            pickObd("usb");
        });
        option(list, "ตัวอ่านแบบ Wi-Fi" + (now.equals("wifi") ? " ✓" : ""), "ต่อ Wi-Fi ของตัวอ่านก่อน (192.168.0.10) ระหว่างนั้นจออาจไม่มีเน็ต", v -> pickObd("wifi"));
        if (!now.isEmpty()) option(list, "เลิกใช้ตัวอ่าน", "กลับไปใช้ GPS อย่างเดียว", v -> pickObd(""));
        empty(list, "ใช้ตัวอ่าน ELM327 แบบสาย USB, Wi-Fi หรือ Bluetooth ธรรมดา (Classic) ไม่รองรับแบบ BLE แอปถามค่าอย่างเดียว ไม่ลบโค้ดหรือสั่งงานรถ ถ้าจอดหลายวันควรถอดตัวอ่านออก");
        refresh();
    }

    // ---- what this head unit shares ----

    /** One page to photograph: it says which kind of unit this is and whether car data can be read. */
    void carInfo() {
        LinearLayout list = scrolling(sheet("ตรวจข้อมูลรถ"));
        TextView[] unit = record(list, "จอ");
        unit[0].setText(android.os.Build.MANUFACTURER + " " + android.os.Build.MODEL + " · " + android.os.Build.HARDWARE + " · Android " + android.os.Build.VERSION.RELEASE + " (API " + android.os.Build.VERSION.SDK_INT + ")");
        StringBuilder found = new StringBuilder();
        for (String p : new String[] { CarData.PACKAGE, Unit.PACKAGE, "com.syu.ms", "com.syu.canbus", "com.microntek.canbus", "com.microntek.controlinfo", "com.ts.MainUI", "com.ts.can", "com.tw.carinfoservice", "com.xygala.canbus", "com.zjinnova.zlink" })
            if (installed(p)) found.append(found.length() == 0 ? "" : ", ").append(p);
        record(list, "ระบบข้อมูลรถที่พบ")[0].setText(found.length() == 0 ? "ไม่พบตัวที่รู้จัก" : found);
        if (Unit.here(this)) unitInfo(list);
        else {
            record(list, "รหัสกล่อง CANBUS")[0].setText(CarData.box(this) == 0 ? "ไม่มี" : String.format(Locale.US, "0x%08X%s", CarData.box(this), CarData.known(this) ? " (รองรับ)" : " (ยังไม่รองรับ)"));
            TextView[] state = record(list, "ค่าจากรถ");
            live.add(() -> put(state[0], !CarData.known(this) ? "อ่านไม่ได้ในจอนี้" : !car.connected() ? "กำลังเชื่อมต่อ" : car.trip < 0 && car.average < 0 ? "เชื่อมต่อแล้ว รอค่าจากรถ"
                : "ทริป A " + (car.trip > 0 ? far(car.trip) : "-") + " · เฉลี่ย " + (car.average > 0 ? String.format(Locale.US, "%.1f กม./ลิตร", car.average) : "-")));
        }
        TextView[] gps = record(list, "GPS");
        live.add(() -> put(gps[0], Drive.fresh() ? String.format(Locale.US, "มีสัญญาณ คลาดเคลื่อน ±%.0f เมตร", Drive.last.getAccuracy()) : gpsNote()));
        empty(list, "ถ่ายรูปหน้านี้ส่งมา เพื่อดูว่าจอนี้อ่านค่าอะไรจากรถได้ หน้านี้อ่านอย่างเดียว ไม่ส่งคำสั่งไปที่รถ");
        refresh();
    }

    /** What the unit's own car app passes on, as it comes in: open a door or turn the fan to see it change. */
    private void unitInfo(LinearLayout list) {
        Unit.listen(this);
        boolean listed = Unit.listed(this);
        TextView[] news = record(list, "ข้อมูลจากจอ"), doors = record(list, "ประตู"), air = record(list, "แอร์"), body = record(list, "ตัวรถ"), raw = record(list, "ข้อมูลดิบ");
        live.add(() -> {
            put(news[0], Unit.news() + (listed ? " · ลงชื่อรับแล้ว" : " · ยังไม่ได้ลงชื่อรับ") + (Unit.reverse == null ? "" : Unit.reverse ? " · เกียร์ถอย" : " · ไม่ได้ถอย"));
            put(doors[0], Unit.doors());
            put(air[0], Unit.air());
            put(body[0], Unit.body());
            put(raw[0], Unit.raw());
        });
        if (listed) return;
        if (Unit.mayJoin(this)) option(list, "ลงชื่อรับข้อมูลจากจอ", "เพิ่มแอปนี้ในรายชื่อที่จอส่งข้อมูลรถให้", v -> { if (!Unit.join(this)) toast("จอไม่ยอมให้ลงชื่อ"); again(() -> { carInfo(); back = this::settings; }); });
        else empty(list, "ถ้าเปิดประตูแล้วข้างบนยังเป็น -- ต้องให้สิทธิ์จากคอม 1 ครั้ง ด้วยคำสั่ง\nadb shell pm grant " + getPackageName() + " android.permission.WRITE_SECURE_SETTINGS\nแล้วเปิดหน้านี้ใหม่");
    }

    private boolean installed(String p) {
        try { getPackageManager().getPackageInfo(p, 0); return true; } catch (PackageManager.NameNotFoundException e) { return false; }
    }

    private void licences() {
        LinearLayout list = scrolling(sheet("สัญญาอนุญาต"));
        try (java.util.Scanner in = new java.util.Scanner(getResources().openRawResource(R.raw.licences), "UTF-8").useDelimiter("\\A")) { empty(list, in.hasNext() ? in.next() : ""); }
        back = this::settings;
    }

    // ---- looking after the car ----

    void care() {
        LinearLayout list = scrolling(sheet("ดูแลรถ"));
        option(list, "จดเติมน้ำมัน", "ใส่จำนวนลิตรและจำนวนเงิน ราคาต่อลิตรจะอัปเดตให้เอง", v ->
            keypad("เติมกี่ลิตร", 0, 100, this::care, l ->
                keypad("กี่บาท", 0, 9999, this::care, b -> { Care.fill(this, l, b); care(); toast("บันทึกแล้ว"); })));
        option(list, "ทริปและค่าน้ำมัน", "ทริป A/B ประวัติ ราคาน้ำมัน", v -> { trips(); back = this::care; });

        heading(list, "ตั้งเตือน");
        for (int i = 0; i < Care.IDS.length; i++) {
            int k = i;
            option(list, Care.NAMES[i] + ": " + Care.words(this, i), Care.left(this, i) == null ? "แตะเพื่อตั้ง" : "แตะเพื่อตั้งใหม่ กดค้างเพื่อลบ", v ->
                keypad(Care.NAMES[k] + (Care.byKm(k) ? " อีกกี่ กม." : " อีกกี่วัน"), 0, Care.byKm(k) ? 99999 : 999, this::care, n -> { Care.remind(this, k, n); care(); }));
            list.getChildAt(list.getChildCount() - 1).setOnLongClickListener(v -> { Care.forget(this, k); care(); return true; });
        }
        empty(list, "ระยะทางนับจากที่ Jazz Home วัดได้ ไม่ใช่เลขไมล์ของรถ");

        heading(list, "ประวัติเติมน้ำมัน");
        List<Care.Fill> fills = Care.fills(this);
        for (int i = 0; i < fills.size(); i++) {
            Care.Fill f = fills.get(i);
            double rate = Care.kmPerLitre(fills, i);
            TextView[] t = record(list, day(f.at));
            t[0].setText(String.format(Locale.US, "%.2f ลิตร · %.2f บาท/ลิตร", f.litres, f.baht / f.litres) + (rate > 0 ? String.format(Locale.US, " · %.1f กม./ลิตร ถ้าเติมเต็มถังทั้งสองครั้ง", rate) : ""));
            t[1].setText(baht(f.baht));
        }
        if (fills.isEmpty()) empty(list, "ยังไม่มีรายการ");
    }

    // ---- race display ----

    String gpsNote() { return !located() ? "แตะเพื่ออนุญาตตำแหน่ง" : !gpsOn() ? "แตะเพื่อเปิด GPS" : "กำลังหาสัญญาณ GPS"; }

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
        TextView round = text(30, TEXT, true);
        round.setText("เกจ");
        round.setGravity(Gravity.CENTER);
        round.setBackground(button(CARD, 26));
        round.setOnClickListener(v -> again(() -> dials(false)));
        LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(px(130), px(108));
        rp.rightMargin = px(16);
        keys.addView(round, rp);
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

        if (car.trip > 0 || car.average > 0) {
            TextView[] own = record(list, "จากตัวรถ (ทริป A ของรถ)");
            live.add(() -> put(own[0], (car.trip > 0 ? far(car.trip) : "") + (car.average > 0 ? String.format(Locale.US, "  เฉลี่ย %.1f กม./ลิตร", car.average) : "")));
            if (car.average > 0) option(list, "ใช้อัตราสิ้นเปลืองจากรถ", String.format(Locale.US, "%.1f กม./ลิตร", car.average), v -> { Fuel.set(this, Fuel.RATE, Math.round(car.average * 10) / 10f); trips(); });
        }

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
        keypad(title, Fuel.get(this, what), most, this::trips, n -> { Fuel.set(this, what, n); trips(); });
    }

    private void keypad(String title, float now, float most, Runnable cancel, Consumer<Float> done) {
        LinearLayout page = sheet(title);
        back = cancel;
        int whole = String.valueOf((int) most).length();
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
                    else if (accepts(typed.toString(), k, whole)) typed.append(k);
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
            if (typed.length() == 0) { leave(); return; }
            float n = typed.toString().equals(".") ? 0 : Float.parseFloat(typed.toString());
            if (n <= 0 || n > most) { toast("ใส่ตัวเลขมากกว่า 0 และไม่เกิน " + number(most)); return; }
            done.accept(n);
        }), p);
    }

    static boolean accepts(String typed, String key, int whole) {
        int dot = typed.indexOf('.');
        if (key.equals(".")) return dot < 0;
        return dot < 0 ? typed.length() < whole : typed.length() - dot <= 2;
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
        if (Update.newer != null) option(list, "มีรุ่นใหม่ " + Update.newer, "แตะเพื่อดาวน์โหลดและติดตั้ง", v -> { updates(); back = this::settings; });

        LinearLayout colors = row();
        colors.setGravity(Gravity.CENTER_VERTICAL);
        TextView t = text(36, TEXT, false);
        t.setText("สีธีม (แบบคลาสสิก)");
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

        option(list, "เลือกหน้าตา: " + ThemedHome.NAMES[Prefs.template(this)], "มี " + ThemedHome.NAMES.length + " แบบ ตั้งให้สลับกลางวัน/กลางคืนเองได้", v -> { templates(); back = this::settings; });
        option(list, "รูปพื้นหลังของฉัน", "ใช้รูปรถหรือรูปครอบครัวเป็นหน้าหลัก", v -> { photo(); back = this::settings; });
        option(list, "เมื่อสตาร์ทรถ", "กลับมาหน้า Jazz Home เปิดแผนที่หรือ CarPlay ให้เอง", v -> { starting(); back = this::settings; });
        String[] glass = { "ใส", "กลาง", "ทึบ" };
        int level = Prefs.glass(this);
        option(list, "กระจก: " + glass[level], "ใสสวยตอนกลางคืน ทึบอ่านง่ายตอนแดดจ้า", v -> { Prefs.of(this).edit().putInt("glass", (level + 1) % 3).apply(); build(); settings(); });
        boolean spin = Prefs.spin(this);
        option(list, "ล้อหมุนตามความเร็ว: " + (spin ? "เปิด" : "ปิด"), "ถ้าจอกระตุกให้ปิด", v -> { Prefs.of(this).edit().putBoolean("spin", !spin).apply(); again(this::settings); });
        option(list, "ดูแลรถ", "จดเติมน้ำมัน ตั้งเตือนน้ำมันเครื่อง ภาษี ประกัน", v -> { care(); back = this::settings; });
        option(list, "ข้อมูลเครื่องยนต์ (OBD2)", "รอบเครื่อง อุณหภูมิน้ำ แบตเตอรี่ ต้องมีตัวอ่าน", v -> { engine(); back = this::settings; });
        option(list, "สำรองข้อมูล", "เก็บทริป ประวัติ และการตั้งค่าเป็นไฟล์", v -> { backup(); back = this::settings; });
        if (!mayBluetooth()) option(list, "แสดงชื่อมือถือที่ต่ออยู่", "แตะเพื่ออนุญาตบลูทูธ", v -> askBluetooth(4));
        option(list, "แอปล่าสุด", "กลับไปแอปที่เพิ่งเปิดจากหน้านี้", v -> { recent(); back = this::settings; });
        option(list, "หน้าเกจ", "เข็มวัดจาก GPS และจากเครื่องยนต์เมื่อมีตัวอ่าน OBD2", v -> { dials(false); back = this::settings; });
        option(list, "แบ่ง 2 จอ", pair(), v -> { split(); back = this::settings; });
        option(list, "โหมดสนามแข่ง", "ความเร็ว แรง G เวลา 0-100 กราฟ (แตะที่ความเร็วก็ได้)", v -> { race(); back = this::settings; });
        option(list, "ทริปและค่าน้ำมัน", "ทริป A/B ประวัติ ราคาน้ำมัน", v -> { trips(); back = this::settings; });
        option(list, isHomeOn() ? "กลับไปใช้หน้าโฮมเดิม" : "ใช้เป็นหน้าโฮม",
            isHomeOn() ? "ปิด Jazz Home จากการเป็นหน้าโฮม" : "แนะนำให้ลองใช้จนมั่นใจก่อน", v -> switchHome());
        option(list, "เต็มจอ: " + (Prefs.fullScreen(this) ? "เปิด" : "ปิด"), "ซ่อนแถบของเครื่อง ปัดจากขอบจอเพื่อเรียกกลับมา", v -> {
            Prefs.of(this).edit().putBoolean("full", !Prefs.fullScreen(this)).apply(); bars(); settings(); });
        option(list, "สิทธิ์แสดงชื่อเพลง: " + (music.allowed ? "เปิดแล้ว" : "ยังไม่เปิด"), "อ่านเฉพาะชื่อเพลง ไม่อ่านข้อความแจ้งเตือน",
            v -> open(new Intent("android.settings.ACTION_NOTIFICATION_LISTENER_SETTINGS")));
        option(list, "สิทธิ์ของแอป", "ตำแหน่ง และ Allow restricted settings (เมนู 3 จุดมุมขวาบน)", v -> open(appPage()));
        option(list, "คืนค่าปุ่มลัด", "ให้ปุ่มด้านล่างกลับไปเป็นแบบแรก", v -> { for (Shortcut s : Shortcut.ALL) s.pick(this, null); Shortcut.LEFT.pick(this, null); Shortcut.RIGHT.pick(this, null); build(); toast("คืนค่าแล้ว"); });
        option(list, "ตรวจข้อมูลรถ", "ดูว่าจอนี้อ่านค่าอะไรจากรถได้", v -> { carInfo(); back = this::settings; });
        option(list, "อัปเดต", "ใช้อยู่รุ่น " + Update.mine(this), v -> { updates(); back = this::settings; });
        option(list, "สัญญาอนุญาต", "CarOps และ usb-serial-for-android (MIT)", v -> licences());
        option(list, "ตั้งค่าของเครื่อง", "Wi-Fi, Bluetooth, เสียง", v -> open(new Intent(Settings.ACTION_SETTINGS)));

        TextView about = text(26, DIM, false);
        about.setText("Jazz Home " + Update.mine(this) + " · อากาศและฝุ่น: Open-Meteo.com (ค่าจากแบบจำลอง ไม่ใช่สถานีวัด) · ตำแหน่งค่าน้ำมันเกียร์: OBDb (CC BY-SA 4.0) · วิธีรับข้อมูลจากจอ QF: เรียนรู้จาก Dashwheel\nส่งตำแหน่งแบบปัดเศษราว 11 กม. ให้ Open-Meteo เท่านั้น ข้อมูลทริปอยู่ในเครื่อง · ไม่เกี่ยวข้องกับ Honda");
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

    void open(Intent i) {
        try { startActivity(i); Recent.note(this, i); }
        catch (RuntimeException e) { toast("เปิดไม่ได้ในเครื่องนี้"); } // missing, or not open to other apps
    }

    private void toast(String s) { Toast.makeText(this, s, Toast.LENGTH_LONG).show(); }
    private int px(float v) { return Math.round(v * unit); }
    private LinearLayout row() { return new LinearLayout(this); }
    private LinearLayout column() { LinearLayout l = new LinearLayout(this); l.setOrientation(LinearLayout.VERTICAL); return l; }
    static void put(TextView t, String s) { if (!s.contentEquals(t.getText())) t.setText(s); }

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
