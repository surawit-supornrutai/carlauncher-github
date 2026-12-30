package com.jazzhome.launcher;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ActivityInfo;
import android.content.pm.PackageManager;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** The apps opened from this screen, newest first. It keeps its own list, so it needs no permission to watch the other apps. */
final class Recent {
    static final int KEEP = 6;

    static void note(Context c, Intent i) {
        ComponentName n = i.getComponent();
        if (n == null || n.getPackageName().equals(c.getPackageName())) return;
        List<String> l = read(c);
        l.remove(n.flattenToString());
        l.add(0, n.flattenToString());
        Prefs.of(c).edit().putString("recent", String.join("\n", l.subList(0, Math.min(KEEP, l.size())))).apply();
    }

    private static List<String> read(Context c) {
        String s = Prefs.of(c).getString("recent", "");
        return s.isEmpty() ? new ArrayList<>() : new ArrayList<>(Arrays.asList(s.split("\n")));
    }

    /** Without those that have been removed since. */
    static List<Shortcut.App> list(Context c) {
        PackageManager pm = c.getPackageManager();
        List<Shortcut.App> out = new ArrayList<>();
        for (String s : read(c)) {
            ComponentName n = ComponentName.unflattenFromString(s);
            if (n == null) continue;
            try {
                ActivityInfo i = pm.getActivityInfo(n, 0);
                out.add(new Shortcut.App(String.valueOf(i.loadLabel(pm)), n, i.loadIcon(pm)));
            } catch (PackageManager.NameNotFoundException ignored) { }
        }
        return out;
    }
}
