package com.jazzhome.launcher;

import android.content.Context;

/** An estimate from the owner's own numbers. The app cannot read how much fuel the car really used. */
final class Fuel {
    static final String PRICE = "fuel_price", RATE = "fuel_km_per_litre";

    /** 0 means not set. */
    static float get(Context c, String what) { return Prefs.of(c).getFloat(what, 0); }
    static void set(Context c, String what, float v) { Prefs.of(c).edit().putFloat(what, v).apply(); }

    /** Baht, or -1 until both numbers are set. */
    static double cost(Context c, double km) { return cost(km, get(c, PRICE), get(c, RATE)); }
    static double cost(double km, float price, float kmPerLitre) { return price <= 0 || kmPerLitre <= 0 ? -1 : km / kmPerLitre * price; }
}
