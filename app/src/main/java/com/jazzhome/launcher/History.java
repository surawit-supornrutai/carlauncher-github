package com.jazzhome.launcher;

import android.content.Context;
import android.content.SharedPreferences;
import java.util.ArrayList;
import java.util.List;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** Finished days and trips, newest first. Only totals are kept, never where the car was. */
final class History {
    static final int DAYS = 90, TRIPS = 50;

    static final class Entry {
        String kind; long start, end, movingMs; double km, cost; int average, top;
    }

    /** The cost is stored as it was, so a new fuel price does not change the past. */
    static void add(Context c, String kind, TripMeter t) {
        if (t.meters < 100) return;
        try {
            JSONObject o = new JSONObject().put("k", kind).put("s", t.startedAt).put("e", t == Drive.day || Drive.last == null ? t.startedAt : Drive.last.getTime())
                .put("t", t.movingMs).put("km", t.km()).put("avg", t.averageKmh()).put("top", t.topKmh()).put("baht", Fuel.cost(c, t.km()));
            String list = kind.equals("day") ? "days" : "trips";
            JSONArray old = read(c, list), now = new JSONArray().put(o);
            for (int i = 0; i < old.length() && now.length() < (kind.equals("day") ? DAYS : TRIPS); i++) now.put(old.get(i));
            prefs(c).edit().putString(list, now.toString()).apply();
        } catch (JSONException e) { throw new IllegalStateException(e); }
    }

    static List<Entry> list(Context c, boolean days) {
        List<Entry> out = new ArrayList<>();
        JSONArray a = read(c, days ? "days" : "trips");
        for (int i = 0; i < a.length(); i++) {
            JSONObject o = a.optJSONObject(i);
            if (o == null) continue;
            Entry e = new Entry();
            e.kind = o.optString("k"); e.start = o.optLong("s"); e.end = o.optLong("e"); e.movingMs = o.optLong("t");
            e.km = o.optDouble("km", 0); e.cost = o.optDouble("baht", -1); e.average = o.optInt("avg"); e.top = o.optInt("top");
            out.add(e);
        }
        return out;
    }

    static void clear(Context c) { prefs(c).edit().clear().apply(); }

    private static JSONArray read(Context c, String list) {
        try { return new JSONArray(prefs(c).getString(list, "[]")); } catch (JSONException e) { return new JSONArray(); }
    }
    private static SharedPreferences prefs(Context c) { return c.getSharedPreferences("history", Context.MODE_PRIVATE); }
}
