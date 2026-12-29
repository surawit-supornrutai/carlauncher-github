/*
 * Adapted from CarOps (https://github.com/homelouis/CarOpsLauncher), Copyright (c) 2026 homelouis, MIT License.
 * The full licence text is in res/raw/licences.txt. Changed: only trip A and the average are read, and nothing is added to our own trips.
 */
package com.jazzhome.launcher;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.ServiceConnection;
import android.os.Binder;
import android.os.Bundle;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.Parcel;
import android.os.RemoteException;
import android.provider.Settings;

/**
 * Trip and fuel figures from the CAN bus service of SPD head units. It only ever reads. On other units nothing happens.
 * The service has no public library, so its calls are written out by hand: the numbers are its transaction codes.
 */
final class CarData implements ServiceConnection {
    static final String PACKAGE = "com.spd.carinfo";
    private static final String SERVICE = "com.spd.carinfo.ICarInfoAidlInterface", CALLBACK = "com.spd.carinfo.ICarInfoAidlCallback";
    private static final String[] GROUPS = { "Instruments" };
    private static final int REGISTER = 1, UNREGISTER = 2, GET_BUNDLE = 12, ON_BUNDLE = 4;
    private static final int AVERAGE = 100003, TRIP_A = 100150;
    /** Other CAN boxes number their units differently, so only the family CarOps checked on a real car is used. */
    private static final int RAISE_HONDA = 0x0103;

    private final Context context;
    private final Runnable changed;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private IBinder service;
    private boolean bound;
    /** The car's own trip A in km and its average in km per litre. Below zero means unknown. */
    float trip = -1, average = -1;

    private final Binder callback = new Binder() {
        @Override protected boolean onTransact(int code, Parcel in, Parcel out, int flags) throws RemoteException {
            if (code < 1 || code > ON_BUNDLE) return super.onTransact(code, in, out, flags);
            in.enforceInterface(CALLBACK);
            int id = in.readInt();
            if (code == ON_BUNDLE && (id == AVERAGE || id == TRIP_A) && in.readInt() != 0) {
                Bundle b = Bundle.CREATOR.createFromParcel(in);
                handler.post(() -> { if (service != null && take(id, b)) changed.run(); });
            }
            if (out != null) out.writeNoException();
            return true;
        }
    };

    CarData(Context context, Runnable changed) { this.context = context; this.changed = changed; }

    /** The unit's number for the car and CAN box chosen in its factory settings, 0 when there is none. */
    static int box(Context c) {
        try { return Settings.System.getInt(c.getContentResolver(), "SETTING_FACTORY_CAR", 0); } catch (RuntimeException e) { return 0; }
    }
    static boolean known(Context c) { return box(c) >>> 16 == RAISE_HONDA; }
    boolean connected() { return service != null; }

    void start() {
        if (bound || !known(context)) return;
        try {
            bound = context.bindService(new Intent("com.spd.carinfo.service").setPackage(PACKAGE), this, Context.BIND_AUTO_CREATE);
            if (!bound) context.unbindService(this);
        } catch (RuntimeException e) { bound = false; }
    }

    void stop() {
        if (!bound) return;
        if (service != null) call(UNREGISTER, 0);
        service = null;
        bound = false;
        context.unbindService(this);
    }

    @Override public void onServiceConnected(ComponentName n, IBinder b) {
        if (!bound) return;
        service = b;
        call(REGISTER, 0);
        boolean a = take(AVERAGE, call(GET_BUNDLE, AVERAGE)), t = take(TRIP_A, call(GET_BUNDLE, TRIP_A));
        if (a || t) changed.run();
    }

    @Override public void onServiceDisconnected(ComponentName n) {
        service = null;
        trip = average = -1;
        changed.run();
    }

    private Bundle call(int code, int id) {
        Parcel in = Parcel.obtain(), out = Parcel.obtain();
        try {
            in.writeInterfaceToken(SERVICE);
            if (code == GET_BUNDLE) {
                in.writeInt(id);
                in.writeInt(0);
            } else {
                in.writeString(context.getPackageName());
                in.writeStringArray(GROUPS);
                if (code == REGISTER) in.writeStrongBinder(callback);
            }
            if (!service.transact(code, in, out, 0)) return null;
            out.readException();
            return code == GET_BUNDLE && out.readInt() != 0 ? Bundle.CREATOR.createFromParcel(out) : null;
        } catch (RemoteException | RuntimeException e) {
            return null; // The unit's service is restarting or differs from the one we know.
        } finally {
            in.recycle();
            out.recycle();
        }
    }

    /** Zero is what the service answers before the car has said anything, so it is never used. */
    boolean take(int id, Bundle b) {
        if (b == null) return false;
        float v = b.getFloat("value");
        int unit = b.getInt("unit");
        if (!(v > 0) || v > 10_000) v = -1;
        if (id == AVERAGE) {
            v = v < 0 ? -1 : unit == 1 ? v : unit == 2 ? 100 / v : v * 0.42514f; // 0 is US mpg, 1 km/l, 2 l/100 km.
            if (v == average) return false;
            average = v;
            return true;
        }
        if (v > 0 && unit == 1) v *= 1.609344f;
        if (v == trip) return false;
        trip = v;
        return true;
    }
}
