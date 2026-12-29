package com.jazzhome.launcher;

import android.content.Context;
import android.content.SharedPreferences;

final class Prefs {
    static final int[] COLORS = { 0xFFE5203B, 0xFFFF8A1F, 0xFFF2C230, 0xFF2FBF71, 0xFF2D9CFF, 0xFF9B6BFF };
    static SharedPreferences of(Context c) { return c.getSharedPreferences("settings", Context.MODE_PRIVATE); }
    static int color(Context c) { return of(c).getInt("color", COLORS[0]); }
    /** 0 is the first design; the others are the picture templates of ThemedHome. */
    static int template(Context c) { return Math.max(0, Math.min(ThemedHome.NAMES.length - 1, of(c).getInt("template", 10))); }
    /** 0 clear, 1 medium, 2 nearly solid. */
    static int glass(Context c) { return of(c).getInt("glass", 1); }
    static boolean fullScreen(Context c) { return of(c).getBoolean("full", true); }
}
