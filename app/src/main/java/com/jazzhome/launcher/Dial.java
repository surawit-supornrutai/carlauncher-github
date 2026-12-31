package com.jazzhome.launcher;

import android.content.Context;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** What a round gauge can show. Every value is measured or null; none is guessed. */
enum Dial {
    // from the engine, through an OBD2 reader
    RPM("รอบเครื่อง", "x1000 rpm", "%.1f", 0, 8, 1, Obd.RPM),
    WATER("น้ำหล่อเย็น", "°C", "%.0f", 40, 130, 15, Obd.WATER),
    VOLT("แบตเตอรี่", "โวลต์", "%.1f", 11, 16, 1, Obd.VOLT),
    CVT("น้ำมันเกียร์ CVT", "°C", "%.0f", 0, 150, 25, Obd.CVT),
    MIX("อากาศต่อน้ำมัน", "A/F", "%.1f", 8, 22, 2, Obd.MIX),
    RADIATOR("น้ำออกหม้อน้ำ", "°C", "%.0f", 0, 125, 25, Obd.RADIATOR),
    LOAD("โหลดเครื่องยนต์", "%", "%.0f", 0, 100, 20, Obd.LOAD),
    INTAKE("อากาศเข้าเครื่อง", "°C", "%.0f", 0, 100, 20, Obd.INTAKE),
    ECONOMY("สิ้นเปลืองขณะนี้", "กม./ลิตร", "%.1f", 0, 30, 5, Obd.FUEL, Obd.AIR, Obd.SPEED),
    THROTTLE("ลิ้นเร่ง", "%", "%.0f", 0, 100, 20, Obd.THROTTLE),
    TIMING("องศาจุดระเบิด", "องศา", "%.0f", -20, 60, 20, Obd.TIMING),
    SHORT("ปรับน้ำมันระยะสั้น", "% STFT", "%.1f", -25, 25, 10, Obd.SHORT),
    LONG("ปรับน้ำมันระยะยาว", "% LTFT", "%.1f", -25, 25, 10, Obd.LONG),
    MANIFOLD("แรงดันท่อไอดี", "kPa", "%.0f", 0, 120, 20, Obd.MANIFOLD),
    LAMBDA("ส่วนผสมที่สั่ง", "แลมบ์ดา", "%.2f", .6f, 1.4f, .2f, Obd.LAMBDA),
    OXYGEN("ออกซิเจนเซ็นเซอร์", "โวลต์", "%.2f", 0, 1, .2f, Obd.OXYGEN),
    FUEL("ใช้น้ำมัน", "ลิตร/ชม.", "%.1f", 0, 20, 5, Obd.FUEL, Obd.AIR),
    CATALYST("ความร้อนท่อ (แคต)", "°C", "%.0f", 0, 1000, 200, Obd.CATALYST),
    OUTSIDE("อากาศนอกรถ", "°C", "%.0f", 0, 60, 10, Obd.OUTSIDE),
    // from GPS, always there
    SPEED("ความเร็ว", "กม./ชม.", "%.0f", 0, 180, 20),
    FORCE("แรง G", "G", "%.2f", 0, 1, .2f),
    AVERAGE("ความเร็วเฉลี่ย ทริป A", "กม./ชม.", "%.0f", 0, 180, 20),
    TOP("ความเร็วสูงสุด ทริป A", "กม./ชม.", "%.0f", 0, 180, 20),
    HEIGHT("ความสูง", "เมตร", "%.0f", 0, 2500, 500),
    HEADING("ทิศ", "", "%.0f°", 0, 360, 60);

    static final int BIG = 6, SMALL = 15;
    /** The same six as the owner's own gauge in the car; what a car does not tell is filled up with the others. */
    private static final Dial[] FIRST = { MIX, WATER, INTAKE, CATALYST, CVT, VOLT, RADIATOR };
    private static final Dial[] GPS = { SPEED, FORCE, AVERAGE, TOP, HEIGHT, HEADING };
    private static final String[] POINTS = { "เหนือ", "ตะวันออกเฉียงเหนือ", "ตะวันออก", "ตะวันออกเฉียงใต้", "ใต้", "ตะวันตกเฉียงใต้", "ตะวันตก", "ตะวันตกเฉียงเหนือ" };

    final String name, unit, form;
    final float from, to, step;
    final int[] asks;

    Dial(String name, String unit, String form, float from, float to, float step, int... asks) {
        this.name = name; this.unit = unit; this.form = form; this.from = from; this.to = to; this.step = step; this.asks = asks;
    }

    boolean engine() { return asks.length > 0; }

    /** Whether this car can tell it. A gauge that would stay empty is not offered. */
    boolean known() {
        if (!engine()) return true;
        if (Obd.state != Obd.Phase.READY) return false;
        return this == ECONOMY || this == FUEL ? Obd.tells(Obd.FUEL) || Obd.tells(Obd.AIR) : Obd.tells(asks[0]);
    }

    Float value() {
        boolean fix = Drive.fresh();
        switch (this) {
            case RPM: { Float r = Obd.rpm(); return r == null ? null : r / 1000; }
            case FUEL: return Obd.fuel();
            case MIX: { Float l = Obd.get(Obd.MIX); return l == null ? null : (Float) (l * 14.7f); }
            case ECONOMY: {
                Float f = Obd.fuel(), v = Obd.get(Obd.SPEED);
                if (v == null && fix && Drive.last.hasSpeed()) v = Drive.last.getSpeed() * 3.6f;
                return f == null || v == null || v < 5 ? null : (Float) Math.min(to, v / Math.max(.05f, f)); // standing still has no distance; rolling without fuel has no end
            }
            case SPEED: return fix && Drive.last.hasSpeed() ? (Float) (float) TripMeter.shownKmh(Drive.last.getSpeed()) : null;
            case FORCE: return fix ? (Float) (float) Math.hypot(Drive.race.forwardG, Drive.race.sideG) : null;
            case AVERAGE: return (float) Drive.a.averageKmh();
            case TOP: return (float) Drive.a.topKmh();
            case HEIGHT: return fix && Drive.last.hasAltitude() ? (Float) (float) Drive.last.getAltitude() : null;
            case HEADING: return Float.isNaN(Drive.heading) ? null : (Float) ((Drive.heading % 360 + 360) % 360);
            default: return Obd.get(asks[0]);
        }
    }

    String unit(Float v) { return this == HEADING && v != null ? POINTS[Math.round(v / 45) % 8] : unit; }
    String text(Float v) { return v == null ? "--" : String.format(Locale.US, form, v); }

    /** Red marks are for the health of the engine only. */
    float high() { return this == RPM ? Obd.REDLINE / 1000f : this == WATER ? Obd.HOT : this == VOLT ? 15.2f : Float.MAX_VALUE; }
    float low() { return this == VOLT ? 11.8f : -Float.MAX_VALUE; }
    boolean bad(Float v) { return v != null && (v >= high() || v <= low()); }

    // ---- which ones are on the page ----

    static boolean withEngine() { return Obd.state == Obd.Phase.READY; }
    private static String key() { return withEngine() ? "dials_obd" : "dials_gps"; }

    /** The six big ones: the owner's choice, with something that works in place of what this car cannot tell. */
    static List<Dial> big(Context c) {
        List<Dial> out = new ArrayList<>(), spare = all();
        for (String s : Prefs.of(c).getString(key(), "").split(",")) {
            try { Dial d = valueOf(s); if (!out.contains(d) && out.size() < BIG) out.add(d); } catch (IllegalArgumentException ignored) { } // from another version
        }
        if (withEngine()) for (Dial d : FIRST) if (out.size() < BIG && !out.contains(d) && d.known()) out.add(d);
        for (Dial d : withEngine() ? values() : GPS) if (out.size() < BIG && !out.contains(d) && d.known()) out.add(d);
        spare.removeAll(out);
        for (int i = 0; i < out.size(); i++) if (!out.get(i).known()) out.set(i, spare.isEmpty() ? GPS[i] : spare.remove(0));
        return out;
    }

    /** Everything that works now, engine first. */
    static List<Dial> all() {
        List<Dial> out = new ArrayList<>();
        for (Dial d : values()) if (d.known()) out.add(d);
        return out;
    }

    /** Two for the home screen, where only the engine's main values are asked for and the speed is shown already. */
    static List<Dial> brief(Context c) {
        List<Dial> out = new ArrayList<>();
        if (withEngine() && !Prefs.of(c).contains(key())) { out.add(RPM); out.add(WATER); return out; }
        for (Dial d : big(c)) if (out.size() < 2 && d != SPEED && (!d.engine() || d == RPM || d == WATER || d == VOLT || d == LOAD)) out.add(d);
        for (Dial d : new Dial[] { AVERAGE, FORCE }) if (out.size() < 2 && !out.contains(d)) out.add(d);
        return out;
    }

    static List<Dial> small() { List<Dial> l = all(); return l.subList(0, Math.min(SMALL, l.size())); }

    /** Puts d in this place. If it is on the page already, the two change places. */
    static void choose(Context c, int place, Dial d) {
        List<Dial> l = big(c);
        int old = l.indexOf(d);
        if (old >= 0) l.set(old, l.get(place));
        l.set(place, d);
        StringBuilder s = new StringBuilder();
        for (Dial x : l) s.append(s.length() == 0 ? "" : ",").append(x.name());
        Prefs.of(c).edit().putString(key(), s.toString()).apply();
    }

    static int[] asks(List<Dial> l) {
        java.util.TreeSet<Integer> s = new java.util.TreeSet<>();
        for (Dial d : l) for (int a : d.asks) s.add(a);
        int[] out = new int[s.size()];
        int i = 0;
        for (int a : s) out[i++] = a;
        return out;
    }
}
