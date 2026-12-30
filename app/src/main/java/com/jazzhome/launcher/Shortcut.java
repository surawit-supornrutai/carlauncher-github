package com.jazzhome.launcher;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.drawable.Drawable;
import android.net.Uri;
import java.util.ArrayList;
import java.util.List;

/** One button of the bottom row: a sensible app if the unit has it, or whatever the owner picked. */
final class Shortcut {
    final String id, label;
    final int icon;
    private final String[] guesses;
    private final Intent fallback;

    private Shortcut(String id, String label, int icon, Intent fallback, String... guesses) {
        this.id = id; this.label = label; this.icon = icon; this.fallback = fallback; this.guesses = guesses;
    }

    static final Shortcut[] ALL = {
        new Shortcut("maps", "นำทาง", R.drawable.ic_nav, new Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0")), "com.google.android.apps.maps", "com.waze"),
        new Shortcut("video", "YouTube", R.drawable.ic_video, null, "com.google.android.youtube", "app.revanced.android.youtube"),
        new Shortcut("music", "เพลง", R.drawable.ic_music, null, "com.spotify.music", "com.google.android.apps.youtube.music", "com.apple.android.music"),
        new Shortcut("phone", "โทรศัพท์", R.drawable.ic_phone, null, "com.syu.bt", "com.microntek.bluetooth", "com.tw.bt"),
        new Shortcut("radio", "วิทยุ", R.drawable.ic_radio, null, "com.syu.radio", "com.microntek.radio", "com.tw.radio", "com.android.fmradio"),
        new Shortcut("camera", "กล้อง", R.drawable.ic_camera, null),
        new Shortcut("extra1", "เพิ่มแอป", R.drawable.ic_plus, null),
        new Shortcut("extra2", "เพิ่มแอป", R.drawable.ic_plus, null),
    };

    /** The app that shows an iPhone's CarPlay, if the unit came with one. It takes the first free place among the extra buttons. */
    static final Shortcut CARPLAY = new Shortcut("carplay", "CarPlay", R.drawable.ic_phone, null, "com.zjinnova.zlink", "cn.manstep.phonemirrorBox", "com.carbit.link");
    /** The two apps of the split screen. */
    static final Shortcut LEFT = new Shortcut("pair_left", "แอปที่ 1", R.drawable.ic_video, null), RIGHT = new Shortcut("pair_right", "แอปที่ 2", R.drawable.ic_nav, null);

    static boolean hasCarPlay(Context c) { return CARPLAY.intent(c) != null; }

    /** This button, or CarPlay standing in for it. */
    private Shortcut acting(Context c) {
        if (!id.startsWith("extra") || picked(c) != null) return this;
        Intent i = CARPLAY.intent(c);
        if (i == null || id.equals("extra2") && find("extra1").picked(c) == null) return this;
        for (Shortcut s : ALL) { ComponentName n = s.picked(c); if (n != null && n.getPackageName().equals(i.getComponent().getPackageName())) return this; } // it has a button already
        return CARPLAY;
    }

    static Shortcut find(String id) {
        for (Shortcut s : ALL) if (s.id.equals(id)) return s;
        return null;
    }

    Drawable pickedIcon(Context c) {
        ComponentName n = picked(c);
        if (this != CARPLAY && acting(c) == CARPLAY) return CARPLAY.pickedIcon(c);
        if (this == CARPLAY && n == null) n = intent(c) == null ? null : intent(c).getComponent();
        try { return n == null ? null : c.getPackageManager().getActivityIcon(n); }
        catch (PackageManager.NameNotFoundException e) { return null; }
    }

    String name(Context c) {
        if (acting(c) == CARPLAY) return CARPLAY.label;
        ComponentName n = picked(c);
        try { return n == null ? label : String.valueOf(c.getPackageManager().getActivityInfo(n, 0).loadLabel(c.getPackageManager())); }
        catch (PackageManager.NameNotFoundException e) { return label; }
    }

    /** The app the owner picked, or null. Forgets nothing if that app is missing for now. */
    ComponentName picked(Context c) {
        String s = Prefs.of(c).getString("slot_" + id, null);
        ComponentName n = s == null ? null : ComponentName.unflattenFromString(s);
        if (n == null) return null;
        try { c.getPackageManager().getActivityInfo(n, 0); return n; }
        catch (PackageManager.NameNotFoundException e) { return null; }
    }

    void pick(Context c, ComponentName n) { Prefs.of(c).edit().putString("slot_" + id, n == null ? null : n.flattenToString()).apply(); }

    /** Null means nothing suitable is installed, so ask. */
    Intent intent(Context c) {
        if (acting(c) == CARPLAY && this != CARPLAY) return CARPLAY.intent(c);
        ComponentName n = picked(c);
        if (n != null) return launch(n);
        for (String p : guesses) {
            Intent i = c.getPackageManager().getLaunchIntentForPackage(p);
            if (i != null) return i;
        }
        return fallback == null ? null : new Intent(fallback).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
    }

    static Intent launch(ComponentName n) {
        return new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER).setComponent(n)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);
    }

    static final class App {
        final String name; final ComponentName component; final Drawable icon;
        App(String name, ComponentName component, Drawable icon) { this.name = name; this.component = component; this.icon = icon; }
    }

    /** Slow on units with many apps: call it off the main thread. */
    static List<App> installed(Context c) {
        PackageManager pm = c.getPackageManager();
        List<App> out = new ArrayList<>();
        for (ResolveInfo r : pm.queryIntentActivities(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)) {
            if (r.activityInfo.packageName.equals(c.getPackageName())) continue;
            out.add(new App(String.valueOf(r.loadLabel(pm)), new ComponentName(r.activityInfo.packageName, r.activityInfo.name), r.loadIcon(pm)));
        }
        java.text.Collator order = java.text.Collator.getInstance(new java.util.Locale("th"));
        out.sort((a, b) -> order.compare(a.name, b.name));
        return out;
    }
}
