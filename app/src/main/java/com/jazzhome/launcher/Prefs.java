package com.jazzhome.launcher;

import android.content.Context;
import android.content.SharedPreferences;

final class Prefs {
    static final int[] COLORS = { 0xFFE5203B, 0xFFFF8A1F, 0xFFF2C230, 0xFF2FBF71, 0xFF2D9CFF, 0xFF9B6BFF };
    static SharedPreferences of(Context c) { return c.getSharedPreferences("settings", Context.MODE_PRIVATE); }
    static int color(Context c) { return of(c).getInt("color", COLORS[0]); }
    /** The design to show now. 0 is the first one; the others are the picture templates of ThemedHome. */
    static int template(Context c) { return chosen(c, auto(c) && night()); }
    static int chosen(Context c, boolean night) { return Math.max(0, Math.min(ThemedHome.NAMES.length - 1, of(c).getInt(night ? "template_night" : "template", ThemedHome.CARDS))); }
    /** One design by day and another by night. */
    static boolean auto(Context c) { return of(c).getBoolean("auto", false); }
    static boolean night() {
        if (Drive.last != null) return Sun.down(Drive.last.getLatitude(), Drive.last.getLongitude(), System.currentTimeMillis());
        int h = java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY);
        return h < 6 || h >= 18;
    }
    /** "" for none, "wifi", "usb", or the address of a paired Bluetooth reader. */
    static String obd(Context c) { return of(c).getString("obd", ""); }
    /** 0 clear, 1 medium, 2 nearly solid. */
    static int glass(Context c) { return of(c).getInt("glass", 1); }
    static boolean spin(Context c) { return of(c).getBoolean("spin", true); }
    /** After the car is started: come to the front, open the map. */
    static boolean startHome(Context c) { return of(c).getBoolean("start_home", false); }
    /** What to open after the start: "" nothing, "maps" or "carplay". Version 1.6 knew only the map. */
    static String startOpen(Context c) { return of(c).getString("start_open", of(c).getBoolean("start_map", false) ? "maps" : ""); }
    static boolean redDials(Context c) { return of(c).getBoolean("dials_red", false); }
    static boolean updates(Context c) { return of(c).getBoolean("updates", true); }
    /** Which part of a tall picture to show: 0 top, 1 middle, 2 bottom. */
    static int photoPlace(Context c) { return Math.max(0, Math.min(2, of(c).getInt("photo_place", 1))); }
    static boolean fullScreen(Context c) { return of(c).getBoolean("full", true); }
}
