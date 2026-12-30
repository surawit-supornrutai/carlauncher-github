package com.jazzhome.launcher;

import android.Manifest;
import android.bluetooth.BluetoothClass;
import android.bluetooth.BluetoothDevice;
import android.bluetooth.BluetoothManager;
import android.content.Context;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.SystemClock;

/** The name of the phone that is connected by Bluetooth. Units whose Bluetooth is a chip of its own do not tell Android; then it stays null. */
final class Phone {
    private static final long EVERY_MS = 5_000;
    private static String name;
    private static long at;

    static boolean may(Context c) { return Build.VERSION.SDK_INT < 31 || c.checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED; }

    static String name(Context c) {
        long now = SystemClock.elapsedRealtime();
        if (at == 0 || now - at >= EVERY_MS) { at = Math.max(1, now); name = look(c); }
        return name;
    }

    static void forget() { at = 0; name = null; }

    private static String look(Context c) {
        BluetoothManager m = c.getSystemService(BluetoothManager.class);
        if (m == null || m.getAdapter() == null || !may(c)) return null;
        try {
            for (BluetoothDevice d : m.getAdapter().getBondedDevices()) {
                BluetoothClass k = d.getBluetoothClass();
                if (k != null && k.getMajorDeviceClass() == BluetoothClass.Device.Major.PHONE && connected(d)) return d.getName(); // not the OBD2 reader
            }
        } catch (RuntimeException ignored) { }
        return null;
    }

    /** Android has this but does not publish it. Where it is closed, no name is shown. */
    private static boolean connected(BluetoothDevice d) {
        try { return Boolean.TRUE.equals(BluetoothDevice.class.getMethod("isConnected").invoke(d)); }
        catch (ReflectiveOperationException e) { return false; }
    }
}
