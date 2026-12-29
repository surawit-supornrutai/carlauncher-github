package com.jazzhome.launcher;

import android.content.Context;
import android.content.SharedPreferences;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Iterator;
import java.util.Map;
import org.json.JSONException;
import org.json.JSONObject;

/** Everything this app remembers, as one text file. */
final class Backup {
    private static final String APP = "Jazz Home";
    private static final String[] FILES = { "settings", "trip", "history", "care" };
    private static final int MOST = 4 << 20;

    static String write(Context c) {
        Drive.save(c);
        try {
            JSONObject files = new JSONObject();
            for (String f : FILES) {
                JSONObject o = new JSONObject();
                for (Map.Entry<String, ?> e : c.getSharedPreferences(f, Context.MODE_PRIVATE).getAll().entrySet()) {
                    Object v = e.getValue();
                    String type = v instanceof Boolean ? "b" : v instanceof Integer ? "i" : v instanceof Long ? "l" : v instanceof Float ? "f" : v instanceof String ? "s" : null;
                    if (type != null) o.put(e.getKey(), type + v); // the type stands before the value: b, i, l, f or s
                }
                files.put(f, o);
            }
            return new JSONObject().put("app", APP).put("format", 1).put("at", System.currentTimeMillis()).put("files", files).toString(1);
        } catch (JSONException e) { throw new IllegalStateException(e); }
    }

    static String read(InputStream in) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] b = new byte[8192];
        for (int n; (n = in.read(b)) > 0; ) { out.write(b, 0, n); if (out.size() > MOST) throw new IOException("too big"); }
        return new String(out.toByteArray(), StandardCharsets.UTF_8);
    }

    /** When the file was made. Throws when it is not one of ours or any part of it is damaged. */
    static long check(String text) throws JSONException { return use(null, text); }

    /** Replaces what the app remembers. Nothing is changed unless the whole file is good. */
    static void restore(Context c, String text) throws JSONException {
        check(text);
        use(c, text);
        Drive.reload(c);
    }

    private static long use(Context c, String text) throws JSONException {
        JSONObject all = new JSONObject(text), files = all.getJSONObject("files");
        if (!APP.equals(all.getString("app")) || all.getInt("format") != 1) throw new JSONException("not ours");
        for (String f : FILES) {
            JSONObject o = files.getJSONObject(f);
            SharedPreferences.Editor e = c == null ? null : c.getSharedPreferences(f, Context.MODE_PRIVATE).edit().clear();
            for (Iterator<String> i = o.keys(); i.hasNext(); ) {
                String k = i.next(), v = o.getString(k);
                if (v.isEmpty()) throw new JSONException(k);
                char type = v.charAt(0);
                v = v.substring(1);
                try {
                    if (type == 'b') { boolean x = Boolean.parseBoolean(v); if (e != null) e.putBoolean(k, x); }
                    else if (type == 'i') { int x = Integer.parseInt(v); if (e != null) e.putInt(k, x); }
                    else if (type == 'l') { long x = Long.parseLong(v); if (e != null) e.putLong(k, x); }
                    else if (type == 'f') { float x = Float.parseFloat(v); if (e != null) e.putFloat(k, x); }
                    else if (type == 's') { if (e != null) e.putString(k, v); }
                    else throw new JSONException(k);
                } catch (NumberFormatException x) { throw new JSONException(k); }
            }
            if (e != null) e.commit();
        }
        return all.getLong("at");
    }
}
