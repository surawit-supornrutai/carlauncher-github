package com.jazzhome.launcher;

import android.content.Context;
import android.content.SharedPreferences;

final class Prefs {
    static final int[] COLORS = { 0xFFE5203B, 0xFFFF8A1F, 0xFFF2C230, 0xFF2FBF71, 0xFF2D9CFF, 0xFF9B6BFF };
    static SharedPreferences of(Context c) { return c.getSharedPreferences("settings", Context.MODE_PRIVATE); }
    static int color(Context c) { return of(c).getInt("color", COLORS[0]); }
    static boolean fullScreen(Context c) { return of(c).getBoolean("full", true); }
}
