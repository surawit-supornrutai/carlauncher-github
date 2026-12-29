package com.jazzhome.launcher;

import android.content.Context;
import android.content.SharedPreferences;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** Fuel fill-ups and reminders. Kilometres are the ones this app has measured, not the car's own counter. */
final class Care {
    static final String[] IDS = { "oil", "tyre", "tax", "insurance" };
    static final String[] NAMES = { "น้ำมันเครื่อง", "สลับยาง", "ภาษีรถ", "ประกันรถ" };
    private static final long DAY = 86_400_000L;
    private static final int KEEP = 60;

    static boolean byKm(int i) { return i < 2; }

    static void remind(Context c, int i, float in) {
        double due = byKm(i) ? Drive.total.km() + in : System.currentTimeMillis() + in * (double) DAY;
        prefs(c).edit().putLong(IDS[i], Double.doubleToRawLongBits(due)).apply();
    }
    static void forget(Context c, int i) { prefs(c).edit().remove(IDS[i]).apply(); }

    /** Kilometres or days left, negative when late, null when not set. */
    static Double left(Context c, int i) {
        if (!prefs(c).contains(IDS[i])) return null;
        double due = Double.longBitsToDouble(prefs(c).getLong(IDS[i], 0));
        return byKm(i) ? due - Drive.total.km() : (due - System.currentTimeMillis()) / DAY;
    }

    static String words(Context c, int i) {
        Double l = left(c, i);
        if (l == null) return "ยังไม่ตั้ง";
        return String.format(Locale.US, l < 0 ? "เลยกำหนด %,.0f %s" : "อีก %,.0f %s", Math.abs(l), byKm(i) ? "กม." : "วัน");
    }

    /** The first thing that needs doing soon, or null. */
    static String soon(Context c) {
        for (int i = 0; i < IDS.length; i++) {
            Double l = left(c, i);
            if (l != null && l <= (byKm(i) ? 500 : 14)) return NAMES[i] + " " + words(c, i);
        }
        return null;
    }

    static final class Fill { long at; double litres, baht, km; }

    static void fill(Context c, float litres, float baht) {
        try {
            JSONArray now = new JSONArray().put(new JSONObject().put("at", System.currentTimeMillis()).put("l", litres).put("b", baht).put("km", Drive.total.km())), old = read(c);
            for (int i = 0; i < old.length() && now.length() < KEEP; i++) now.put(old.get(i));
            prefs(c).edit().putString("fills", now.toString()).apply();
        } catch (JSONException e) { throw new IllegalStateException(e); }
        Fuel.set(c, Fuel.PRICE, Math.round(baht / litres * 100) / 100f);
    }

    static List<Fill> fills(Context c) {
        List<Fill> out = new ArrayList<>();
        JSONArray a = read(c);
        for (int i = 0; i < a.length(); i++) {
            JSONObject o = a.optJSONObject(i);
            if (o == null) continue;
            Fill f = new Fill();
            f.at = o.optLong("at"); f.litres = o.optDouble("l", 0); f.baht = o.optDouble("b", 0); f.km = o.optDouble("km", 0);
            out.add(f);
        }
        return out;
    }

    /** Right only when the tank was full both times. 0 when it cannot be known. */
    static double kmPerLitre(List<Fill> fills, int i) {
        if (i + 1 >= fills.size() || fills.get(i).litres <= 0) return 0;
        double km = fills.get(i).km - fills.get(i + 1).km;
        return km < 20 ? 0 : km / fills.get(i).litres;
    }

    private static JSONArray read(Context c) {
        try { return new JSONArray(prefs(c).getString("fills", "[]")); } catch (JSONException e) { return new JSONArray(); }
    }
    private static SharedPreferences prefs(Context c) { return c.getSharedPreferences("care", Context.MODE_PRIVATE); }
}
