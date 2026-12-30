package com.jazzhome.launcher;

import android.content.Context;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.provider.Settings;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;

/**
 * The picture templates. Each is a list of parts placed on a 640x360 sheet that is stretched to the screen;
 * letters and icons keep their shape.
 */
final class ThemedHome {
    static final String[] NAMES = { "คลาสสิก", "สตูดิโอ", "พระอาทิตย์ตก", "ทางหลวง", "ทูโทน", "แสงเมือง", "สปอร์ต", "ทิวเขา", "จันทร์ทะเล", "อุโมงค์แสง", "กระจก ถนนเย็น", "กระจก จันทร์ทะเล", "กระจก แสงเมือง", "รูปของฉัน", "มินิมอล" };
    static final int MINE = 13, CARDS = 14;
    private static final int L = Gravity.START | Gravity.CENTER_VERTICAL, C = Gravity.CENTER, END = Gravity.END | Gravity.CENTER_VERTICAL;
    private static final int WHITE = 0xFFFFFFFF, INK = 0xFF15171B, GREEN = 0xFF0C7A4B;
    private static final String[] DOCK = { "phone", "music", "radio", "extra1", "extra2", "apps", "mute", "sound", "light", "rest", "tune" };
    private static final String[] LEFT = { "phone", "music", "radio", "extra1", "extra2" }, RIGHT = { "apps", "mute", "sound", "light", "rest", "tune" };

    private final MainActivity a;
    private final List<Runnable> live = new ArrayList<>();
    private final FrameLayout page;
    private final float sx, sy, u;
    private int panel = 0xB3171420, line = 0x33FFFFFF, text = WHITE, accent = WHITE, onAccent = INK;
    private float skew, round = 9;
    private boolean plain; // no boxes behind small keys, and a round play key
    private int dark;    // the least darkness of the glass, 0 to 255
    private final Bitmap soft; // the blurred scene, or null for templates with solid panels

    ThemedHome(MainActivity a, int template, int w, int h) {
        this.a = a;
        sx = w / 640f; sy = h / 360f; u = Math.min(sx, sy);
        page = new FrameLayout(a);
        Bitmap own = template == MINE ? Photo.scene(a, w, h) : null, scene = own != null ? own : Backdrop.paint(template, w, h);
        soft = template == 1 || template == 4 || template == 6 || template == CARDS ? null : Glass.soften(scene);
        if (own != null) dark = Photo.shade(soft);
        page.setBackground(new BitmapDrawable(a.getResources(), scene));
        switch (template) {
            case 1: studio(); break;
            case 2: sunset(); break;
            case 3: highway(); break;
            case 4: twoTone(); break;
            case 5: city(); break;
            case 6: sport(); break;
            case 7: hills(); break;
            case 8: sea(); break;
            case 9: tunnel(); break;
            case 10: glass(false); break;
            case 11: glass(true); break;
            case MINE: mine(own != null); break;
            case CARDS: cards(); break;
            default: glassCity();
        }
        refresh();
    }

    View view() { return page; }
    void refresh() { for (Runnable r : live) r.run(); }

    // ---- the templates ----

    private void studio() {
        look(0xFF1D2026, 0x22FFFFFF, 0xFFE5392F, WHITE);
        car(CarView.FRONT, 58, 84, 316, 176);
        GaugeView g = new GaugeView(a, accent);
        g.setOnClickListener(v -> a.speedTap());
        live.add(() -> g.show(a.speed(), a.speed() == null ? "GPS" : ""));
        put(g, 14, 8, 100, 92);
        compass(238, 12, 180, 40, true);
        TextView way = words(8.5f, 0xFFC5CAD3, C);
        live.add(() -> MainActivity.put(way, a.heading()));
        put(way, 238, 52, 180, 14);
        clock(434, 10, 126, 46, 46, L); date(436, 58, 190, 16, 11, L, true);
        status(574, 18, 52, 18);
        sign(436, 98, 190, 76, true);
        String[] grid = { "music", "radio", "extra1", "extra2", "apps", "rest" };
        for (int i = 0; i < 6; i++) {
            View v = item(grid[i], 16, 8.5f);
            GradientDrawable d = shape(0xFF191C22, 8);
            d.setStroke(Math.max(1, Math.round(u * .8f)), 0x66FFFFFF, 3 * u, 2.5f * u);
            v.setBackground(ripple(d, 8));
            put(v, 436 + i % 3 * 65, 182 + i / 3 * 57, 60, 53);
        }
        care(12, 262, 150, 34);
        String[] small = { "mute", "sound", "light" };
        for (int i = 0; i < 3; i++) {
            ImageView v = glyph(smallIcon(small[i]), text, 6);
            v.setBackground(ripple(shape(0xCC2A2E37, 20), 20));
            v.setContentDescription(label(small[i]));
            act(v, small[i]);
            if (i == 0) live.add(() -> glyphOf(v, a.muted() ? R.drawable.ic_mute : R.drawable.ic_volume));
            put(v, 322 + i * 36, 264, 31, 31);
        }
        View phone = wide("phone", 9.5f);
        phone.setBackground(ripple(shape(panel, 9), 9));
        put(phone, 14, 302, 84, 44);
        weatherChip(102, 302, 100, 44, 9.5f, L, true);
        song(208, 302, 104, 44, false);
        keys(314, 306, 108, 36, 0xFF2A2E37, WHITE, WHITE, INK, 4);
        go(436, 300, 138, 46);
        View tune = item("tune", 17, 0);
        tune.setBackground(ripple(shape(panel, 9), 9));
        put(tune, 580, 300, 46, 46);
    }

    private void sunset() {
        look(0xB02B2036, 0x33FFFFFF, 0xFFFFC06E, INK);
        car(CarView.FRONT, 172, 82, 300, 160);
        clock(18, 8, 170, 52, 46, L); date(18, 66, 170, 18, 11.5f, L, false);
        weatherChip(16, 88, 150, 28, 16, L, false);
        forecast(18, 122, 150, 60);
        compass(236, 0, 168, 28, false);
        status(294, 30, 52, 18);
        speed(480, 6, 142, 78, 74, accent, END); unit(480, 88, 142, 20, END);
        facts(526, 114, 96, 68);
        care(480, 202, 148, 36);
        frame(12, 247, 200, 51); song(18, 247, 86, 51, false); keys(104, 253, 104, 39, 0, text, accent, onAccent, 2);
        go(220, 247, 200, 51);
        trio(428, 247, 200, 51);
        frame(12, 304, 616, 50); strip(DOCK, 12, 304, 616, 50, 8);
    }

    private void highway() {
        look(0xD01C1630, 0x33FFFFFF, 0xFFFFC93C, INK);
        View wideCompass = compass(0, 0, 640, 30, false);
        wideCompass.setBackgroundColor(0x33000000);
        car(CarView.REAR, 226, 136, 188, 160);
        clock(18, 34, 170, 46, 44, L); date(18, 82, 170, 18, 11.5f, L, false);
        speed(230, 32, 180, 72, 72, text, C); unit(220, 104, 200, 18, C);
        status(574, 30, 52, 18); weatherChip(478, 52, 148, 26, 14, END, false);
        View board = new View(a);
        GradientDrawable d = shape(0xFFF6F4EE, 5);
        d.setStroke(Math.round(1.5f * u), 0xFF8D939E);
        board.setBackground(d);
        put(board, 17, 138, 180, 104);
        int keep = text; text = INK;
        song(26, 140, 162, 44, false);
        text = keep;
        keys(21, 188, 172, 50, 0xFFF6F4EE, INK, INK, WHITE, 0);
        sign(444, 138, 178, 104, false);
        care(17, 253, 180, 40);
        frame(12, 302, 220, 51); strip(LEFT, 12, 302, 220, 51, 7.5f);
        go(240, 302, 160, 51);
        frame(408, 302, 220, 51); strip(RIGHT, 408, 302, 220, 51, 7);
    }

    private void twoTone() {
        look(INK, 0, INK, WHITE);
        text = INK;
        car(CarView.SIDE, 152, 88, 346, 146);
        speed(14, 14, 150, 80, 78, text, L); unit(172, 62, 130, 22, L);
        compass(178, 12, 136, 40, true);
        clock(332, 14, 220, 80, 76, L);
        status(574, 14, 52, 18); date(540, 36, 86, 16, 10, END, false); weatherChip(516, 52, 110, 20, 10, END, false);
        song(14, 104, 140, 40, false);
        keys(14, 150, 137, 54, INK, WHITE, INK, WHITE, 4);
        care(14, 209, 137, 34);
        text = WHITE;
        View map = wide("maps", 13); map.setBackground(ripple(shape(INK, 6), 6)); put(map, 500, 112, 126, 46);
        View home = item("home", 16, 9); home.setBackground(ripple(shape(INK, 6), 6)); put(home, 500, 162, 61, 48);
        View work = item("work", 16, 9); work.setBackground(ripple(shape(INK, 6), 6)); put(work, 565, 162, 61, 48);
        text = INK;
        View tube = wide("video", 12); tube.setBackground(ripple(shape(0xFFFDC91F, 7), 7)); put(tube, 14, 248, 234, 50);
        View map2 = wide("maps", 12); map2.setBackground(ripple(shape(WHITE, 7), 7)); put(map2, 392, 248, 234, 50);
        text = WHITE;
        go(240, 252, 160, 42);
        strip(DOCK, 12, 304, 616, 50, 8);
    }

    private void city() {
        look(0xC80D2428, 0x33FFFFFF, 0xFF45E0CF, INK);
        rails();
        car(CarView.FRONT, 176, 112, 288, 160);
        speed(74, 14, 150, 72, 66, text, L); unit(74, 88, 150, 18, L);
        compass(236, 0, 168, 28, false);
        status(264, 34, 48, 18); weatherChip(312, 32, 110, 22, 10.5f, L, false);
        clock(420, 14, 146, 54, 46, END); date(400, 84, 166, 18, 11, END, false);
        care(72, 116, 140, 36);
        frame(70, 286, 158, 64); song(74, 288, 150, 24, true); keys(74, 312, 150, 36, 0, text, WHITE, INK, 6);
        go(236, 286, 168, 64);
        trio(412, 286, 158, 64);
    }

    private void sport() {
        look(INK, 0, 0xFFE3242F, WHITE);
        text = INK; skew = -.2f; round = 3;
        car(CarView.FRONT, 276, 108, 350, 190);
        speed(16, 10, 180, 84, 82, text, L); unit(196, 62, 110, 22, L);
        compass(196, 12, 118, 36, true);
        clock(500, 8, 122, 46, 38, END); status(500, 56, 48, 18); weatherChip(548, 54, 78, 22, 9.5f, END, false); date(500, 76, 124, 16, 9.5f, END, false);
        care(486, 96, 140, 30);
        song(16, 116, 210, 28, true);
        keys(14, 148, 222, 48, INK, WHITE, accent, WHITE, 0);
        text = WHITE;
        String[] n = { "maps", "home", "work" };
        for (int i = 0; i < 3; i++) { View v = item(n[i], 17, 9); v.setBackground(new Slant(INK, 14 * u, 3 * u)); put(v, 14 + i * 70, 208, 82, 62); }
        View go = go(0, 298, 176, 62);
        go.setBackground(new Slant(accent, 14 * u, 1));
        strip(DOCK, 178, 300, 458, 56, 6.6f);
    }

    private void hills() {
        look(0xB52F2A40, 0x26FFFFFF, 0xFFFFC48A, INK);
        car(CarView.FRONT, 276, 132, 312, 172);
        clock(18, 14, 180, 66, 60, L); date(20, 86, 190, 18, 12, L, false);
        compass(236, 0, 168, 28, false);
        status(256, 38, 48, 18); weatherChip(306, 36, 120, 22, 10.5f, L, false);
        speed(480, 14, 142, 72, 64, text, END); unit(460, 88, 162, 18, END);
        care(476, 110, 146, 34);
        frame(18, 114, 215, 64); song(24, 116, 203, 24, true); keys(24, 140, 203, 36, 0, text, WHITE, INK, 10);
        trio(18, 182, 215, 57);
        go(18, 243, 215, 54);
        frame(12, 304, 616, 50); strip(DOCK, 12, 304, 616, 50, 8);
    }

    private void sea() {
        look(0xC00D1730, 0x26FFFFFF, 0xFFE9EDFB, INK);
        frame(521, 3, 116, 354);
        for (int i = 0; i < DOCK.length; i++) put(item(DOCK[i], 16, 8), 522 + i % 2 * 58, 3 + i / 2 * 59, 58, 58);
        car(CarView.SIDE, 80, 136, 330, 152);
        clock(18, 10, 180, 58, 54, L); date(18, 78, 180, 18, 11.5f, L, false);
        status(18, 102, 48, 20); weatherChip(66, 101, 130, 22, 11, L, false);
        compass(200, 0, 168, 28, false);
        speed(204, 30, 160, 58, 56, text, C); unit(204, 88, 160, 18, C);
        care(16, 128, 146, 36);
        frame(14, 292, 158, 60); song(18, 293, 150, 24, true); keys(18, 316, 150, 34, 0, text, WHITE, INK, 8);
        go(179, 292, 168, 60);
        trio(354, 292, 158, 60);
    }

    private void tunnel() {
        look(0xC81D1829, 0x26FFFFFF, 0xFFFFA45C, INK);
        rails();
        car(CarView.REAR, 222, 126, 196, 164);
        clock(72, 20, 170, 54, 48, L); date(72, 78, 170, 18, 11, L, false);
        compass(236, 0, 168, 28, false);
        speed(240, 28, 160, 62, 60, text, C); unit(230, 92, 180, 18, C);
        status(434, 31, 48, 18); weatherChip(478, 29, 94, 22, 10.5f, END, false);
        care(68, 146, 160, 36);
        frame(69, 187, 159, 84); song(75, 190, 147, 26, true); keys(75, 216, 147, 52, 0, text, WHITE, INK, 4);
        trio(412, 187, 158, 84);
        go(200, 290, 240, 60);
    }

    /** Cards of clear glass around the car. Swapped puts the music on the left. */
    private void glass(boolean swapped) {
        look(0xFF14121C, 0, WHITE, INK);
        round = 18;
        car(swapped ? CarView.SIDE : CarView.REAR, swapped ? 200 : 236, swapped ? 160 : 132, swapped ? 240 : 168, swapped ? 122 : 160);
        compass(236, 0, 168, 28, false);
        speed(230, 30, 180, 66, 64, text, C); unit(220, 96, 200, 18, C);
        sides(swapped ? 452 : 14, swapped ? 14 : 452);
    }

    /** The same cards around the owner's picture, whose middle stays free. */
    private void mine(boolean chosen) {
        look(0xFF14121C, 0, WHITE, INK);
        round = 18;
        TextView middle = words(13, text, C);
        middle.setText(chosen ? "" : "แตะตรงนี้เพื่อเลือกรูปของคุณ");
        middle.setContentDescription("รูปพื้นหลังของฉัน");
        if (chosen) middle.setOnLongClickListener(v -> { a.photo(); return true; }); // a stray touch while driving does nothing
        else middle.setOnClickListener(v -> a.photo());
        put(middle, 196, 14, 248, 200);
        frame(200, 222, 240, 72);
        speed(210, 225, 220, 48, 46, text, C); unit(210, 272, 220, 18, C);
        sides(14, 452);
    }

    private void sides(float map, float song) {
        frame(map, 14, 174, 146);
        View go = wide("maps", 17); put(go, map + 6, 18, 162, 66);
        View home = wide("home", 11), work = wide("work", 11);
        chip(home, map + 9, 90, 76, 60); chip(work, map + 89, 90, 76, 60);
        frame(map, 168, 174, 78);
        fact("ทริป A", map + 14, 176, () -> MainActivity.far(Drive.a.km()));
        fact("ค่าน้ำมัน", map + 92, 176, () -> MainActivity.baht(Fuel.cost(a, Drive.a.km())));
        View trip = new View(a);
        trip.setBackground(ripple(shape(0, round), round));
        trip.setContentDescription("ทริป");
        trip.setOnClickListener(v -> a.trips());
        put(trip, map, 168, 174, 78);
        care(map, 254, 174, 40);

        frame(song, 14, 174, 72);
        clock(song, 18, 174, 42, 38, C);
        TextView day = words(10.5f, text, C);
        live.add(() -> MainActivity.put(day, a.date(false) + (Weather.temperature == null ? "" : ", " + Weather.temperature + "°")));
        put(day, song + 6, 62, 162, 18);
        frame(song, 94, 174, 200);
        cover(song + 12, 104, 46, 46);
        titles(song + 64, 104, 102, 46);
        progress(song + 12, 154, 150, 20);
        keys(song + 14, 178, 146, 52, 0, text, WHITE, INK, 8);
        volume(song + 12, 242, 150, 42);
        frame(14, 302, 612, 50);
        strip(new String[] { "phone", "video", "music", "radio", "extra1", "extra2", "apps", "recent", "split", "dials", "light", "rest", "tune" }, 18, 302, 604, 50, 8);
    }

    private void glassCity() {
        look(0xFF0B1A1E, 0, 0xFF7FF0E3, INK);
        round = 20;
        car(CarView.FRONT, 170, 104, 300, 178);
        frame(14, 12, 612, 44);
        clock(28, 14, 110, 40, 31, L); date(136, 14, 120, 40, 11.5f, L, false);
        weatherChip(258, 14, 140, 40, 12, L, false);
        TextView dust = words(11.5f, text, L);
        live.add(() -> MainActivity.put(dust, Weather.pm25 == null ? "" : "PM2.5  " + Weather.pm25));
        put(dust, 440, 14, 110, 40);
        status(566, 24, 48, 20);
        compass(236, 60, 168, 28, false);
        frame(14, 66, 150, 118);
        speed(14, 74, 150, 72, 66, text, C); unit(20, 150, 138, 20, C);
        View home = item("home", 20, 9.5f), work = item("work", 20, 9.5f), map = wide("maps", 14);
        chip(map, 14, 192, 150, 48); chip(home, 14, 247, 72, 47); chip(work, 92, 247, 72, 47);
        frame(476, 66, 150, 180);
        cover(488, 78, 40, 40); titles(532, 76, 88, 44);
        progress(488, 124, 126, 20);
        keys(488, 146, 126, 46, 0, text, WHITE, INK, 6);
        volume(488, 200, 126, 38);
        care(476, 254, 150, 40);
        frame(14, 302, 612, 50);
        strip(new String[] { "phone", "video", "music", "radio", "extra1", "extra2", "apps", "recent", "split", "dials", "light", "rest", "tune" }, 18, 302, 604, 50, 8);
    }

    /** Black, quiet cards with one colour: the car on its road, two rings, the trip, the music. */
    private void cards() {
        look(0xFF14161A, 0, Prefs.color(a), WHITE);
        round = 14;
        plain = true;
        final int dim = 0xFF9AA1AD;

        frame(10, 10, 206, 288);
        RoadView road = new RoadView(a);
        live.add(() -> road.roll(a.rolling()));
        put(road, 14, 108, 198, 188);
        car(CarView.REAR, 48, 168, 130, 112);
        speed(10, 10, 206, 78, 62, text, C);
        light(page.getChildAt(page.getChildCount() - 1));
        text = dim; unit(20, 84, 186, 18, C); text = WHITE;

        frame(224, 10, 198, 92);
        put(wide("maps", 15), 228, 12, 190, 46);
        put(wide("home", 10.5f), 228, 58, 95, 40); put(wide("work", 10.5f), 323, 58, 95, 40);

        frame(224, 110, 198, 110);
        for (int i = 0; i < 2; i++) {
            int n = i;
            RingView ring = new RingView(a, accent);
            live.add(() -> ring.show(Dial.brief(a).get(n)));
            ring.setOnClickListener(v -> a.dials(false));
            put(ring, 230 + i * 95, 117, 91, 98);
        }

        frame(224, 228, 198, 70);
        small("ทริป A", 236, 236, 88, () -> MainActivity.far(Drive.a.km()));
        small("ค่าน้ำมัน", 328, 236, 88, () -> MainActivity.baht(Fuel.cost(a, Drive.a.km())));
        View trip = new View(a);
        trip.setBackground(ripple(shape(0, round), round));
        trip.setContentDescription("ทริป");
        trip.setOnClickListener(v -> a.trips());
        put(trip, 224, 228, 198, 42);
        TextView note = words(9, dim, L);
        boolean[] fresh = { false };
        note.setOnClickListener(v -> { if (fresh[0]) a.updates(); else a.care(); });
        live.add(() -> {
            String soon = Obd.hot() ? "น้ำร้อน " + Math.round(Obd.water()) + "°C จอดพักเครื่อง" : Care.soon(a);
            fresh[0] = soon == null && Update.newer != null;
            MainActivity.put(note, soon != null ? soon : fresh[0] ? "มีรุ่นใหม่ " + Update.newer + " แตะเพื่ออัปเดต" : "ดูแลรถ");
            note.setTextColor(soon != null || fresh[0] ? 0xFFFFC04D : dim);
        });
        put(note, 236, 272, 180, 22);

        frame(430, 10, 200, 92);
        clock(442, 14, 120, 54, 40, L);
        light(page.getChildAt(page.getChildCount() - 1));
        text = dim;
        date(443, 70, 90, 20, 10, L, false);
        weather(540, 70, 78, 20);
        status(580, 20, 40, 17);
        TextView phone = words(9, dim, END);
        live.add(() -> { String n = Phone.name(a); MainActivity.put(phone, n == null ? "" : n); });
        put(phone, 556, 42, 64, 18);
        text = WHITE;

        View tint = new View(a);
        int[] shown = { 0 };
        live.add(() -> {
            Bitmap b = a.music.cover;
            int id = b == null ? -1 : b.getGenerationId();
            if (id == shown[0]) return;
            shown[0] = id;
            int k = b == null ? panel : deep(b);
            GradientDrawable d = new GradientDrawable(GradientDrawable.Orientation.TL_BR, new int[] { k, panel });
            d.setCornerRadius(round * u);
            tint.setBackground(d);
        });
        put(tint, 430, 110, 200, 188);
        cover(442, 122, 64, 64);
        titles(514, 122, 108, 64);
        progress(442, 194, 176, 20);
        keys(456, 228, 148, 48, 0, text, WHITE, INK, 0);

        frame(10, 306, 620, 44);
        List<String> ids = new ArrayList<>(java.util.Arrays.asList("phone", "music", "video", "radio", "extra1", "extra2", "recent", "split", "dials", "light", "rest", "apps", "tune"));
        if (Shortcut.find("extra2").pickedIcon(a) == null) ids.remove("extra2"); // one empty place is enough
        float each = 480f / ids.size();
        for (int i = 0; i < ids.size(); i++) put(item(ids.get(i), 19, 0), 14 + i * each, 308, each, 40);
        volume(502, 312, 120, 32);
    }

    private void weather(float x, float y, float w, float h) {
        LinearLayout r = new LinearLayout(a);
        r.setGravity(END);
        ImageView i = glyph(R.drawable.ic_sun, text, 0);
        TextView t = words(11, text, L);
        r.addView(i, new LinearLayout.LayoutParams(Math.round(14 * u), Math.round(14 * u)));
        t.setPadding(Math.round(4 * u), 0, 0, 0);
        r.addView(t);
        live.add(() -> {
            boolean known = Weather.temperature != null && Weather.code != null;
            r.setVisibility(known ? View.VISIBLE : View.INVISIBLE);
            if (!known) return;
            glyphOf(i, Weather.icon(Weather.code));
            MainActivity.put(t, Weather.temperature + "°");
            r.setContentDescription(Weather.temperature + "° " + Weather.words(Weather.code));
        });
        put(r, x, y, w, h);
    }

    private void light(View v) { ((TextView) v).setTypeface(Typeface.create("sans-serif-light", Typeface.NORMAL)); }

    private void small(String name, float x, float y, float w, java.util.function.Supplier<String> now) {
        TextView n = words(8.5f, 0xFF9AA1AD, L), v = words(13, text, L);
        n.setText(name);
        live.add(() -> MainActivity.put(v, now.get()));
        put(n, x, y, w, 13);
        put(v, x, y + 13, w, 20);
    }

    /** The colour of a cover, dark enough for white letters. */
    static int deep(Bitmap b) {
        Bitmap s = Bitmap.createScaledBitmap(b.getConfig() == Bitmap.Config.HARDWARE ? b.copy(Bitmap.Config.ARGB_8888, false) : b, 8, 8, true);
        float red = 0, green = 0, blue = 0, all = .001f;
        float[] hsv = new float[3];
        for (int y = 0; y < 8; y++) for (int x = 0; x < 8; x++) {
            int k = s.getPixel(x, y);
            Color.colorToHSV(k, hsv);
            float weight = .05f + hsv[1] * hsv[2]; // the colours count, not the grey between them
            red += Color.red(k) * weight; green += Color.green(k) * weight; blue += Color.blue(k) * weight; all += weight;
        }
        Color.colorToHSV(Color.rgb(Math.min(255, Math.round(red / all)), Math.min(255, Math.round(green / all)), Math.min(255, Math.round(blue / all))), hsv);
        hsv[1] = Math.min(.75f, hsv[1]);
        hsv[2] = Math.min(.36f, hsv[2]);
        return Color.HSVToColor(hsv);
    }

    // ---- parts ----

    /** A button with its own small piece of glass. */
    private void chip(View v, float x, float y, float w, float h) {
        v.setBackground(ripple(panel(v, 14), 14));
        put(v, x, y, w, h);
    }

    private void fact(String name, float x, float y, java.util.function.Supplier<String> now) {
        TextView n = words(9.5f, 0xFFDADDE5, L), v = words(14, text, L);
        n.setText(name);
        live.add(() -> MainActivity.put(v, now.get()));
        put(n, x, y + 6, 76, 18);
        put(v, x, y + 28, 78, 28);
    }

    private void cover(float x, float y, float w, float h) {
        ImageView v = new ImageView(a);
        v.setBackground(shape(0x33FFFFFF, 8));
        v.setClipToOutline(true);
        v.setOnClickListener(k -> a.musicCard());
        v.setContentDescription("เปิดแอปเพลง");
        int[] shown = { 0 };
        live.add(() -> {
            Bitmap b = a.music.cover;
            int id = b == null ? -1 : b.getGenerationId();
            if (id == shown[0]) return;
            shown[0] = id;
            int p = b == null ? Math.round(12 * u) : 0;
            v.setPadding(p, p, p, p);
            v.setScaleType(b == null ? ImageView.ScaleType.FIT_CENTER : ImageView.ScaleType.CENTER_CROP);
            v.setImageTintList(b == null ? ColorStateList.valueOf(text) : null);
            if (b == null) v.setImageResource(R.drawable.ic_music); else v.setImageBitmap(b);
        });
        put(v, x, y, w, h);
    }

    private void titles(float x, float y, float w, float h) {
        LinearLayout c = new LinearLayout(a);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setGravity(Gravity.CENTER_VERTICAL);
        TextView top = words(12, text, L), low = words(9.5f, 0xFFDADDE5, L);
        c.addView(top); c.addView(low);
        c.setOnClickListener(v -> a.musicCard());
        live.add(() -> {
            Music m = a.music;
            MainActivity.put(top, !m.allowed ? "แตะเพื่อแสดงเพลง" : m.title != null ? m.title : "ยังไม่มีเพลง");
            MainActivity.put(low, !m.allowed ? "เปิดสิทธิ์ครั้งเดียว" : m.artist != null ? m.artist : m.player != null ? a.appName(m.player) : "");
        });
        put(c, x, y, w, h);
    }

    /** Touch to jump, when the player allows it. */
    private void progress(float x, float y, float w, float h) {
        float[] now = { -1 };
        View v = new View(a) {
            private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
            @Override protected void onDraw(Canvas c) {
                float mid = getHeight() / 2f, t = 2 * u;
                p.setColor(0x55FFFFFF);
                c.drawRoundRect(0, mid - t, getWidth(), mid + t, t, t, p);
                if (now[0] <= 0) return;
                p.setColor(WHITE);
                c.drawRoundRect(0, mid - t, Math.max(2 * t, getWidth() * now[0]), mid + t, t, t, p);
            }
        };
        v.setOnTouchListener((k, e) -> {
            if (e.getAction() == android.view.MotionEvent.ACTION_UP && k.getWidth() > 0) a.music.seek(Math.max(0, Math.min(1, e.getX() / k.getWidth())));
            return true;
        });
        live.add(() -> { float n = a.music.progress(); if (n != now[0]) { now[0] = n; v.invalidate(); } });
        put(v, x, y, w, h);
    }

    private void volume(float x, float y, float w, float h) {
        LinearLayout r = new LinearLayout(a);
        r.setGravity(Gravity.CENTER_VERTICAL);
        ImageView quiet = glyph(R.drawable.ic_volume, text, plain ? 7 : 9);
        quiet.setContentDescription("ปิดหรือเปิดเสียง");
        TextView less = words(20, text, C), now = words(13, text, C), more = words(20, text, C);
        less.setText("−"); more.setText("+");
        less.setContentDescription("ลดเสียง"); more.setContentDescription("เพิ่มเสียง");
        quiet.setOnClickListener(v -> { a.toggleMute(); refresh(); });
        less.setOnClickListener(v -> { a.louder(false); refresh(); });
        more.setOnClickListener(v -> { a.louder(true); refresh(); });
        View[] all = { quiet, less, now, more };
        for (int i = 0; i < 4; i++) {
            if (i != 2) all[i].setBackground(ripple(shape(plain ? 0 : 0x33FFFFFF, 30), 30));
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, -1, i == 2 ? .8f : 1);
            if (i > 0) p.leftMargin = Math.round(5 * u);
            r.addView(all[i], p);
        }
        live.add(() -> { glyphOf(quiet, a.muted() ? R.drawable.ic_mute : R.drawable.ic_volume); MainActivity.put(now, String.valueOf(a.loudness())); });
        put(r, x, y, w, h);
    }

    private void look(int panel, int line, int accent, int onAccent) { this.panel = panel; this.line = line; this.accent = accent; this.onAccent = onAccent; }

    private void put(View v, float x, float y, float w, float h) {
        FrameLayout.LayoutParams p = new FrameLayout.LayoutParams(Math.round(w * sx), Math.round(h * sy));
        p.leftMargin = Math.round(x * sx);
        p.topMargin = Math.round(y * sy);
        page.addView(v, p);
    }

    private void car(int side, float x, float y, float w, float h) {
        CarView v = new CarView(a, accent == INK ? 0xFFE5203B : accent, side, false);
        v.setContentDescription("โหมดสนามแข่ง");
        v.setOnClickListener(k -> a.race());
        live.add(() -> v.roll(a.rolling()));
        put(v, x, y, w, h);
    }

    private TextView words(float size, int color, int gravity) {
        TextView t = new TextView(a);
        t.setTextSize(TypedValue.COMPLEX_UNIT_PX, size * u);
        t.setTextColor(color);
        t.setGravity(gravity);
        t.setSingleLine();
        t.setEllipsize(TextUtils.TruncateAt.END);
        t.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        if (skew != 0) t.getPaint().setTextSkewX(skew);
        return t;
    }

    /** Big digits: no room above them, so they may be as tall as their box. */
    private TextView digits(float size, int color, int gravity) {
        TextView t = words(size, color, gravity);
        t.setIncludeFontPadding(false);
        t.setEllipsize(null);
        boolean heavy = text == INK;
        t.setTypeface(Typeface.create(heavy ? "sans-serif-black" : "sans-serif", Typeface.NORMAL));
        if (skew != 0) t.setPadding(0, 0, Math.round(5 * u), 0);
        return t;
    }

    private void speed(float x, float y, float w, float h, float size, int color, int gravity) {
        TextView t = digits(size, color, gravity);
        live.add(() -> { Integer v = a.speed(); MainActivity.put(t, v == null ? "--" : String.valueOf(v)); });
        t.setOnClickListener(v -> a.speedTap());
        put(t, x, y, w, h);
    }

    private void unit(float x, float y, float w, float h, int gravity) {
        TextView t = words(11, text, gravity);
        live.add(() -> MainActivity.put(t, a.speed() == null ? a.gpsNote() : "กม./ชม."));
        t.setOnClickListener(v -> a.speedTap());
        put(t, x, y, w, h);
    }

    private void clock(float x, float y, float w, float h, float size, int gravity) {
        TextView t = digits(size, text, gravity);
        live.add(() -> { Calendar n = Calendar.getInstance(); MainActivity.put(t, String.format(Locale.US, "%d:%02d", n.get(Calendar.HOUR_OF_DAY), n.get(Calendar.MINUTE))); });
        put(t, x, y, w, h);
    }

    private void date(float x, float y, float w, float h, float size, int gravity, boolean year) {
        TextView t = words(size, text, gravity);
        live.add(() -> MainActivity.put(t, a.date(year)));
        put(t, x, y, w, h);
    }

    private View compass(float x, float y, float w, float h, boolean below) {
        CompassView v = new CompassView(a, text, accent == INK ? 0xFFE5203B : accent, below);
        live.add(() -> v.show(Drive.heading));
        put(v, x, y, w, h);
        return v;
    }

    private void status(float x, float y, float w, float h) {
        LinearLayout r = new LinearLayout(a);
        ImageView wifi = glyph(R.drawable.ic_wifi, text, 1), blue = glyph(R.drawable.ic_bluetooth, text, 1);
        r.addView(wifi, new LinearLayout.LayoutParams(0, -1, 1));
        r.addView(blue, new LinearLayout.LayoutParams(0, -1, 1));
        wifi.setOnClickListener(v -> a.open(new android.content.Intent(Settings.ACTION_WIFI_SETTINGS)));
        blue.setOnClickListener(v -> a.open(new android.content.Intent(Settings.ACTION_BLUETOOTH_SETTINGS)));
        live.add(() -> {
            wifi.setAlpha(wifiOn() ? 1f : .3f);
            blue.setAlpha(Settings.Global.getInt(a.getContentResolver(), Settings.Global.BLUETOOTH_ON, 0) != 0 ? 1f : .3f);
        });
        put(r, x, y, w, h);
    }

    private boolean wifiOn() {
        ConnectivityManager m = a.getSystemService(ConnectivityManager.class);
        Network n = m.getActiveNetwork();
        NetworkCapabilities k = n == null ? null : m.getNetworkCapabilities(n);
        return k != null && k.hasTransport(NetworkCapabilities.TRANSPORT_WIFI);
    }

    private void weatherChip(float x, float y, float w, float h, float size, int gravity, boolean boxed) {
        LinearLayout r = new LinearLayout(a);
        r.setGravity(gravity);
        ImageView i = glyph(R.drawable.ic_sun, text, 0);
        TextView t = words(size, text, L);
        r.addView(i, new LinearLayout.LayoutParams(Math.round(size * 1.35f * u), Math.round(size * 1.35f * u)));
        t.setPadding(Math.round(size * .4f * u), 0, 0, 0);
        r.addView(t);
        if (boxed) { r.setBackground(shape(panel, 9)); r.setPadding(Math.round(9 * u), 0, Math.round(4 * u), 0); }
        live.add(() -> {
            boolean known = Weather.temperature != null && Weather.code != null;
            i.setVisibility(known ? View.VISIBLE : View.GONE);
            if (known) glyphOf(i, Weather.icon(Weather.code));
            MainActivity.put(t, known ? Weather.temperature + "° " + Weather.words(Weather.code) : boxed ? "รออากาศ" : "");
        });
        put(r, x, y, w, h);
    }

    private void forecast(float x, float y, float w, float h) {
        LinearLayout r = new LinearLayout(a);
        r.setBackground(panel(r, 10));
        r.setGravity(Gravity.CENTER);
        TextView wait = words(9.5f, text, C);
        wait.setText("รอพยากรณ์อากาศ");
        r.addView(wait, new LinearLayout.LayoutParams(-1, -1));
        TextView[] top = new TextView[3], low = new TextView[3];
        ImageView[] pic = new ImageView[3];
        View[] cell = new View[3];
        for (int i = 0; i < 3; i++) {
            LinearLayout one = new LinearLayout(a);
            one.setOrientation(LinearLayout.VERTICAL);
            one.setGravity(Gravity.CENTER);
            one.addView(top[i] = words(8.5f, text, C), new LinearLayout.LayoutParams(-1, -2));
            one.addView(pic[i] = glyph(R.drawable.ic_sun, accent, 0), new LinearLayout.LayoutParams(Math.round(19 * u), Math.round(19 * u)));
            one.addView(low[i] = words(11, text, C), new LinearLayout.LayoutParams(-1, -2));
            r.addView(cell[i] = one, new LinearLayout.LayoutParams(0, -1, 1));
        }
        live.add(() -> {
            int[][] n = Weather.next;
            wait.setVisibility(n == null ? View.VISIBLE : View.GONE);
            for (int i = 0; i < 3; i++) {
                cell[i].setVisibility(n == null ? View.GONE : View.VISIBLE);
                if (n == null) continue;
                MainActivity.put(top[i], n[i][0] + ":00");
                glyphOf(pic[i], Weather.icon(n[i][2]));
                MainActivity.put(low[i], n[i][1] + "°");
            }
        });
        put(r, x, y, w, h);
    }

    private void facts(float x, float y, float w, float h) {
        LinearLayout c = new LinearLayout(a);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setBackground(panel(c, 10));
        c.setPadding(Math.round(8 * u), Math.round(3 * u), Math.round(6 * u), Math.round(3 * u));
        String[] names = { "โอกาสฝน", "PM2.5", "ตะวันตก" };
        int[] icons = { R.drawable.ic_drop, R.drawable.ic_wind, R.drawable.ic_sunset };
        TextView[] v = new TextView[3];
        for (int i = 0; i < 3; i++) {
            LinearLayout r = new LinearLayout(a);
            r.setGravity(Gravity.CENTER_VERTICAL);
            TextView n = words(9, text, L);
            n.setText(names[i]);
            r.addView(n, new LinearLayout.LayoutParams(0, -2, 1));
            r.addView(v[i] = words(9.5f, text, END));
            ImageView k = glyph(icons[i], text, 1.5f);
            r.addView(k, new LinearLayout.LayoutParams(Math.round(16 * u), Math.round(14 * u)));
            c.addView(r, new LinearLayout.LayoutParams(-1, 0, 1));
        }
        live.add(() -> {
            MainActivity.put(v[0], Weather.rain == null ? "--" : Weather.rain + "%");
            MainActivity.put(v[1], Weather.pm25 == null ? "--" : String.valueOf(Weather.pm25));
            v[1].setTextColor(Weather.pm25 == null ? text : Weather.dustColor(Weather.pm25));
            MainActivity.put(v[2], Weather.sunset == null ? "--" : MainActivity.hhmm(Weather.sunset));
        });
        put(c, x, y, w, h);
    }

    private void frame(float x, float y, float w, float h) {
        View v = new View(a);
        v.setBackground(panel(v, Math.max(round, soft == null ? 0 : 14)));
        put(v, x, y, w, h);
    }

    /** Which player and which song. */
    private void song(float x, float y, float w, float h, boolean oneLine) {
        int color = text;
        LinearLayout r = new LinearLayout(a);
        r.setGravity(Gravity.CENTER_VERTICAL);
        ImageView i = glyph(R.drawable.ic_music, color, 0);
        float s = oneLine ? 15 : 20;
        LinearLayout.LayoutParams ip = new LinearLayout.LayoutParams(Math.round(s * u), Math.round(s * u));
        ip.leftMargin = ip.rightMargin = Math.round(5 * u);
        r.addView(i, ip);
        LinearLayout c = new LinearLayout(a);
        c.setOrientation(LinearLayout.VERTICAL);
        TextView top = words(oneLine ? 10 : 11, color, L), low = words(8.5f, color, L);
        low.setAlpha(.8f);
        c.addView(top);
        if (!oneLine) c.addView(low);
        r.addView(c, new LinearLayout.LayoutParams(0, -2, 1));
        r.setOnClickListener(v -> a.musicCard());
        String[] shown = { "" };
        live.add(() -> {
            Music m = a.music;
            String title = !m.allowed ? "แตะเพื่อแสดงเพลง" : m.title != null ? m.title : m.player != null ? a.appName(m.player) : "ยังไม่มีเพลง";
            String under = !m.allowed ? "เปิดสิทธิ์ครั้งเดียว" : m.player == null ? "" : m.artist != null ? m.artist : m.playing ? "กำลังเล่น" : "หยุดอยู่";
            MainActivity.put(top, title);
            MainActivity.put(low, under);
            String p = String.valueOf(m.player);
            if (p.equals(shown[0])) return;
            shown[0] = p;
            Drawable d = null;
            if (m.player != null) try { d = a.getPackageManager().getApplicationIcon(m.player); } catch (PackageManager.NameNotFoundException ignored) { }
            i.setImageTintList(d == null ? ColorStateList.valueOf(color) : null);
            if (d == null) i.setImageResource(R.drawable.ic_music); else i.setImageDrawable(d);
            i.setTag(null);
        });
        put(r, x, y, w, h);
    }

    private void keys(float x, float y, float w, float h, int side, int sideInk, int main, int mainInk, float gap) {
        LinearLayout r = new LinearLayout(a);
        ImageView back = glyph(R.drawable.ic_prev, sideInk, 0), play = glyph(R.drawable.ic_play, mainInk, 0), next = glyph(R.drawable.ic_next, sideInk, 0);
        ImageView[] all = { back, play, next };
        String[] say = { "เพลงก่อนหน้า", "เล่นหรือหยุด", "เพลงถัดไป" };
        int inset = Math.round(Math.min(h * sy * .24f, 13 * u));
        for (int i = 0; i < 3; i++) {
            int k = i == 1 ? main : side;
            all[i].setBackground(skew != 0 ? new Slant(k, 14 * u, 3 * u) : ripple(shape(k, plain ? 40 : Math.min(round, 7)), plain ? 40 : Math.min(round, 7)));
            all[i].setPadding(0, inset, 0, inset);
            all[i].setContentDescription(say[i]);
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, -1, i == 1 && !plain ? 1.25f : 1);
            if (i > 0) p.leftMargin = Math.round(skew != 0 ? -8 * u : gap * u);
            r.addView(all[i], p);
        }
        back.setOnClickListener(v -> a.music.skip(false));
        play.setOnClickListener(v -> a.music.toggle());
        next.setOnClickListener(v -> a.music.skip(true));
        live.add(() -> glyphOf(play, a.music.playing ? R.drawable.ic_pause : R.drawable.ic_play));
        put(r, x, y, w, h);
    }

    /** Map, home and work side by side. */
    private void trio(float x, float y, float w, float h) {
        frame(x, y, w, h);
        String[] n = { "maps", "home", "work" };
        for (int i = 0; i < 3; i++) put(item(n[i], 17, 9), x + w / 3 * i, y, w / 3, h);
    }

    /** A Thai road sign: the map, home and work. */
    private void sign(float x, float y, float w, float h, boolean beside) {
        LinearLayout s = new LinearLayout(a), two = new LinearLayout(a);
        s.setOrientation(beside ? LinearLayout.HORIZONTAL : LinearLayout.VERTICAL);
        two.setOrientation(beside ? LinearLayout.VERTICAL : LinearLayout.HORIZONTAL);
        int edge = Math.round(1.4f * u), keep = text;
        GradientDrawable d = shape(GREEN, 6);
        d.setStroke(edge, WHITE);
        s.setBackground(d);
        s.setPadding(edge, edge, edge, edge);
        text = WHITE;
        LinearLayout.LayoutParams big = beside ? new LinearLayout.LayoutParams(0, -1, 1.15f) : new LinearLayout.LayoutParams(-1, 0, 1);
        s.addView(wide("maps", 14), big);
        View bar = new View(a);
        bar.setBackgroundColor(WHITE);
        s.addView(bar, beside ? new LinearLayout.LayoutParams(edge, -1) : new LinearLayout.LayoutParams(-1, edge));
        s.addView(two, beside ? new LinearLayout.LayoutParams(0, -1, 1) : new LinearLayout.LayoutParams(-1, 0, 1));
        View half = new View(a);
        half.setBackgroundColor(WHITE);
        two.addView(wide("home", 10.5f), beside ? new LinearLayout.LayoutParams(-1, 0, 1) : new LinearLayout.LayoutParams(0, -1, 1));
        two.addView(half, beside ? new LinearLayout.LayoutParams(-1, edge) : new LinearLayout.LayoutParams(edge, -1));
        two.addView(wide("work", 10.5f), beside ? new LinearLayout.LayoutParams(-1, 0, 1) : new LinearLayout.LayoutParams(0, -1, 1));
        text = keep;
        put(s, x, y, w, h);
    }

    private View go(float x, float y, float w, float h) {
        LinearLayout r = new LinearLayout(a);
        r.setGravity(Gravity.CENTER);
        r.setBackground(ripple(shape(accent, round), round));
        r.addView(glyph(R.drawable.ic_split, onAccent, 0), new LinearLayout.LayoutParams(Math.round(20 * u), Math.round(20 * u)));
        LinearLayout c = new LinearLayout(a);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setPadding(Math.round(7 * u), 0, 0, 0);
        TextView t = words(14, onAccent, L), s = words(8, onAccent, L);
        t.setText("ออกเดินทาง"); s.setText(a.pair());
        c.addView(t); c.addView(s);
        r.addView(c);
        r.setOnClickListener(v -> a.setOff());
        r.setOnLongClickListener(v -> { a.split(); return true; });
        put(r, x, y, w, h);
        return r;
    }

    private void care(float x, float y, float w, float h) {
        LinearLayout r = new LinearLayout(a);
        r.setGravity(Gravity.CENTER_VERTICAL);
        if (soft != null) r.setBackground(ripple(panel(r, 12), 12));
        else {
            GradientDrawable d = shape(0xE014161B, 7);
            d.setStroke(Math.max(1, Math.round(.6f * u)), 0x44FFFFFF);
            r.setBackground(ripple(d, 7));
        }
        LinearLayout.LayoutParams ip = new LinearLayout.LayoutParams(Math.round(17 * u), Math.round(17 * u));
        ip.leftMargin = Math.round(8 * u); ip.rightMargin = Math.round(6 * u);
        r.addView(glyph(R.drawable.ic_fuel, WHITE, 0), ip);
        LinearLayout c = new LinearLayout(a);
        c.setOrientation(LinearLayout.VERTICAL);
        TextView t = words(9.5f, WHITE, L), s = words(8, 0xFFC5CAD3, L);
        t.setText("ดูแลรถ");
        t.setIncludeFontPadding(false);
        c.addView(t); c.addView(s);
        r.addView(c, new LinearLayout.LayoutParams(0, -2, 1));
        r.setOnClickListener(v -> a.care());
        live.add(() -> {
            String soon = Obd.hot() ? "น้ำร้อน " + Math.round(Obd.water()) + "°C จอดพักเครื่อง" : Care.soon(a), engine = Obd.brief();
            MainActivity.put(s, soon != null ? soon : engine != null ? engine : "จดเติมน้ำมัน ตั้งเตือน");
            s.setTextColor(soon != null ? 0xFFFFC04D : soft != null ? 0xFFE4E7EE : 0xFFC5CAD3);
        });
        put(r, x, y, w, h);
    }

    private void rails() {
        frame(3, 3, 55, 354); frame(582, 3, 55, 354);
        for (int i = 0; i < LEFT.length; i++) put(item(LEFT[i], 17, 8), 1, 2 + i * 71.2f, 58, 70);
        for (int i = 0; i < RIGHT.length; i++) put(item(RIGHT[i], 17, 8), 581, 2 + i * 59.4f, 58, 58);
    }

    private void strip(String[] ids, float x, float y, float w, float h, float size) {
        int keep = text;
        text = WHITE;
        for (int i = 0; i < ids.length; i++) put(item(ids[i], 16, size), x + w / ids.length * i, y, w / ids.length, h);
        text = keep;
    }

    /** Icon above its name. */
    private View item(String id, float icon, float size) { return button(id, icon, size, LinearLayout.VERTICAL); }
    /** Icon beside its name. */
    private View wide(String id, float size) { return button(id, size * 1.6f, size, LinearLayout.HORIZONTAL); }

    private View button(String id, float icon, float size, int way) {
        LinearLayout c = new LinearLayout(a);
        c.setOrientation(way);
        c.setGravity(Gravity.CENTER);
        c.setBackground(ripple(shape(0, 8), 8));
        Shortcut s = Shortcut.find(id);
        Drawable own = s == null ? null : s.pickedIcon(a);
        ImageView i = glyph(s != null ? s.icon : smallIcon(id), text, 0);
        if (own != null) { i.setImageTintList(null); i.setImageDrawable(own); }
        c.addView(i, new LinearLayout.LayoutParams(Math.round(icon * u), Math.round(icon * u)));
        String name = s != null ? s.name(a) : label(id);
        c.setContentDescription(name);
        if (size > 0) {
            TextView t = words(size, text, C);
            t.setText(name);
            if (way == LinearLayout.VERTICAL) t.setPadding(Math.round(u), Math.round(2 * u), Math.round(u), 0); else t.setPadding(Math.round(6 * u), 0, 0, 0);
            c.addView(t, new LinearLayout.LayoutParams(way == LinearLayout.VERTICAL ? -1 : -2, -2));
            if (id.equals("mute")) live.add(() -> { MainActivity.put(t, a.muted() ? "เปิดเสียง" : "ปิดเสียง"); glyphOf(i, a.muted() ? R.drawable.ic_mute : R.drawable.ic_volume); });
        }
        if (id.equals("tune")) {
            TextView t = size > 0 ? (TextView) c.getChildAt(1) : null;
            int plain = text;
            live.add(() -> {
                boolean fresh = Update.newer != null;
                i.setImageTintList(ColorStateList.valueOf(fresh ? 0xFFFFB02E : plain));
                if (t != null) MainActivity.put(t, fresh ? "มีรุ่นใหม่" : name);
            });
        }
        act(c, id);
        return c;
    }

    private void act(View v, String id) {
        Shortcut s = Shortcut.find(id);
        if (s != null) {
            v.setOnClickListener(k -> a.tap(s));
            v.setOnLongClickListener(k -> { a.choose(s); return true; });
            return;
        }
        switch (id) {
            case "apps": v.setOnClickListener(k -> a.allApps()); break;
            case "mute": v.setOnClickListener(k -> { a.toggleMute(); refresh(); }); break;
            case "sound": case "light": v.setOnClickListener(k -> a.soundAndLight()); break;
            case "rest": v.setOnClickListener(k -> a.rest()); break;
            case "tune": v.setOnClickListener(k -> a.settings()); break;
            case "recent": v.setOnClickListener(k -> a.recent()); break;
            case "dials": v.setOnClickListener(k -> a.dials(false)); break;
            case "split": v.setOnClickListener(k -> a.setOff()); v.setOnLongClickListener(k -> { a.split(); return true; }); break;
            default: // home and work
                v.setOnClickListener(k -> a.goTo(id));
                v.setOnLongClickListener(k -> { a.place(id); return true; });
        }
    }

    private static String label(String id) {
        switch (id) {
            case "apps": return "แอปทั้งหมด";
            case "mute": return "ปิดเสียง";
            case "sound": return "ปรับเสียง";
            case "light": return "แสงจอ";
            case "rest": return "พักหน้าจอ";
            case "tune": return "ปรับแต่ง";
            case "recent": return "ล่าสุด";
            case "dials": return "เกจ";
            case "split": return "แบ่งจอ";
            case "home": return "บ้าน";
            case "work": return "ที่ทำงาน";
            default: throw new IllegalArgumentException(id);
        }
    }

    private static int smallIcon(String id) {
        switch (id) {
            case "apps": return R.drawable.ic_apps;
            case "mute": return R.drawable.ic_volume;
            case "sound": return R.drawable.ic_sliders;
            case "light": return R.drawable.ic_sun;
            case "rest": return R.drawable.ic_moon;
            case "tune": return R.drawable.ic_gear;
            case "recent": return R.drawable.ic_recent;
            case "dials": return R.drawable.ic_gauge;
            case "split": return R.drawable.ic_split;
            case "home": return R.drawable.ic_home;
            default: return R.drawable.ic_work;
        }
    }

    // ---- shapes ----

    private ImageView glyph(int id, int color, float pad) {
        ImageView i = new ImageView(a);
        i.setImageResource(id);
        i.setTag(id);
        i.setImageTintList(ColorStateList.valueOf(color));
        int p = Math.round(pad * u);
        i.setPadding(p, p, p, p);
        return i;
    }

    private static void glyphOf(ImageView i, int id) { if (!Integer.valueOf(id).equals(i.getTag())) { i.setTag(id); i.setImageResource(id); } }

    private GradientDrawable shape(int k, float r) { GradientDrawable d = new GradientDrawable(); d.setColor(k); d.setCornerRadius(r * u); return d; }
    private Drawable panel(View host, float r) {
        if (soft == null) return framed(panel, r);
        int[] solid = { 0x38, 0x70, 0xC4 };
        return new Glass(host, page, soft, panel & 0xFFFFFF | Math.max(dark, solid[Prefs.glass(a)]) << 24, r * u, u);
    }
    private GradientDrawable framed(int k, float r) { GradientDrawable d = shape(k, r); if (line != 0) d.setStroke(Math.max(1, Math.round(.6f * u)), line); return d; }
    private Drawable ripple(Drawable d, float r) { return new RippleDrawable(ColorStateList.valueOf(0x44888888), d, shape(Color.WHITE, r)); }
}
