package com.jazzhome.launcher;

import android.bluetooth.BluetoothManager;
import android.bluetooth.BluetoothSocket;
import android.content.Context;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.os.SystemClock;
import java.io.Closeable;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.UUID;

/**
 * Engine figures through an ELM327 reader in the car's OBD2 socket. It only asks the car for current values (service 01);
 * it never clears a fault or changes anything.
 */
final class Obd {
    enum Phase { OFF, CONNECTING, NO_READER, NO_CAR, READY }
    interface Door { Link open(Worker w) throws IOException; }
    static final class Link { InputStream in; OutputStream out; Link(InputStream in, OutputStream out) { this.in = in; this.out = out; } }

    /** Above this the lights are red. The Jazz GK 1.5 has its red line near here. */
    static final int REDLINE = 6500;
    static final int HOT = 110;
    static volatile Phase state = Phase.OFF;
    private static final int RPM = 0, WATER = 1, LOAD = 2, VOLT = 3;
    private static final float[] value = new float[4];
    private static final long[] at = new long[4];
    private static Worker worker;

    private static synchronized Float get(int i, long keep) { return at[i] != 0 && SystemClock.elapsedRealtime() - at[i] < keep ? (Float) value[i] : null; }
    private static synchronized void set(int i, Float v) { if (v != null) { value[i] = v; at[i] = Math.max(1, SystemClock.elapsedRealtime()); } }
    private static synchronized void clear() { java.util.Arrays.fill(at, 0); }
    /** Null when not known now: an old number must never look like a true one. */
    static Float rpm() { return get(RPM, 3_000); }
    static Float water() { return get(WATER, 15_000); }
    static Float load() { return get(LOAD, 15_000); }
    static Float volt() { return get(VOLT, 15_000); }
    static boolean hot() { Float w = water(); return w != null && w >= HOT; }

    /** One line for a small space, or null without a car. */
    static String brief() {
        Float r = rpm(), w = water(), v = volt();
        if (r == null) return null;
        return String.format(Locale.US, "%,.0f รอบ", r) + (w == null ? "" : String.format(Locale.US, " · น้ำ %.0f°", w)) + (v == null ? "" : String.format(Locale.US, " · %.1f V", v));
    }

    static synchronized void start(Door d) {
        if (worker != null) return;
        state = Phase.CONNECTING;
        worker = new Worker(d);
        worker.start();
    }

    static synchronized void stop() {
        if (worker != null) worker.end();
        worker = null;
        state = Phase.OFF;
        clear();
    }

    static Door bluetooth(Context c, String address) {
        return w -> {
            BluetoothManager m = c.getSystemService(BluetoothManager.class);
            if (m == null || m.getAdapter() == null) throw new IOException("no bluetooth");
            UUID serial = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB");
            BluetoothSocket s = m.getAdapter().getRemoteDevice(address).createRfcommSocketToServiceRecord(serial);
            w.hold(s);
            try { s.connect(); }
            catch (IOException e) { // many cheap readers accept only this kind
                s.close();
                s = m.getAdapter().getRemoteDevice(address).createInsecureRfcommSocketToServiceRecord(serial);
                w.hold(s);
                s.connect();
            }
            return new Link(s.getInputStream(), s.getOutputStream());
        };
    }

    static Door wifi(Context c) {
        return w -> {
            // The reader's Wi-Fi has no internet, so Android would send this out another way unless told.
            ConnectivityManager m = c.getSystemService(ConnectivityManager.class);
            Network wifi = null;
            for (Network n : m.getAllNetworks()) {
                NetworkCapabilities k = m.getNetworkCapabilities(n);
                if (k != null && k.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) wifi = n;
            }
            if (wifi == null) throw new IOException("no wifi");
            Socket s = wifi.getSocketFactory().createSocket();
            w.hold(s);
            s.connect(new InetSocketAddress("192.168.0.10", 35000), 5_000);
            return new Link(s.getInputStream(), s.getOutputStream());
        };
    }

    static final class Worker extends Thread {
        private final Door door;
        private volatile boolean alive = true;
        private Closeable held;

        Worker(Door d) { super("obd"); door = d; setDaemon(true); }

        /** Closing it from outside is the only way to interrupt a connection being made. */
        synchronized void hold(Closeable c) throws IOException { held = c; if (!alive) { c.close(); throw new IOException("stopped"); } }
        synchronized void end() { alive = false; interrupt(); shut(); }
        private synchronized void shut() { try { if (held != null) held.close(); } catch (IOException ignored) { } held = null; }
        private void say(Phase s) { synchronized (Obd.class) { if (alive && worker == this) state = s; } }
        private void keep(int i, Float v) { synchronized (Obd.class) { if (alive && worker == this) set(i, v); } }

        @Override public void run() {
            while (alive) {
                try { talk(door.open(this)); }
                catch (IOException | RuntimeException e) { say(Phase.NO_READER); }
                catch (InterruptedException e) { return; }
                finally { shut(); }
                try { sleep(8_000); } catch (InterruptedException e) { return; }
            }
        }

        private void talk(Link l) throws IOException, InterruptedException {
            ask(l, "ATZ", 5_000);
            for (String s : new String[] { "ATE0", "ATL0", "ATS0", "ATH0", "ATSP0" }) ask(l, s, 3_000);
            boolean car = false;
            int missed = 0;
            for (int turn = 0; alive; turn++) {
                if (!car) {
                    car = parse(ask(l, "0100", 15_000), "00", 4) != null;
                    say(car ? Phase.READY : Phase.NO_CAR);
                    if (!car) { sleep(4_000); continue; }
                }
                Float r = number(ask(l, "010C", 3_000), "0C");
                keep(RPM, r);
                missed = r == null ? missed + 1 : 0;
                if (missed > 5) { car = false; missed = 0; continue; }
                if (turn % 4 == 0) switch (turn / 4 % 3) {
                    case 0: keep(WATER, number(ask(l, "0105", 3_000), "05")); break;
                    case 1: keep(VOLT, volts(ask(l, "ATRV", 3_000))); break;
                    default: keep(LOAD, number(ask(l, "0104", 3_000), "04"));
                }
                sleep(60);
            }
        }

        /** The reader ends every answer with the sign >. */
        private String ask(Link l, String s, long wait) throws IOException, InterruptedException {
            while (l.in.available() > 0) if (l.in.read() < 0) throw new IOException("closed");
            l.out.write((s + "\r").getBytes(StandardCharsets.US_ASCII));
            l.out.flush();
            StringBuilder b = new StringBuilder();
            long until = System.nanoTime() + wait * 1_000_000;
            while (System.nanoTime() < until) {
                if (l.in.available() == 0) { sleep(10); continue; } // a Bluetooth stream has no time limit of its own
                int c = l.in.read();
                if (c < 0) throw new IOException("closed");
                if (c == '>') return b.toString();
                if (c != 0 && b.length() < 4_000) b.append((char) c);
            }
            throw new IOException("no answer to " + s);
        }
    }

    /** The data bytes of the first good answer, or null. */
    static int[] parse(String reply, String pid, int bytes) {
        for (String line : reply.toUpperCase(Locale.US).replace("SEARCHING...", "\r").split("[\r\n]+")) {
            String s = line.replace(" ", "");
            if (!s.startsWith("41" + pid) || s.length() < 4 + bytes * 2) continue;
            int[] v = new int[bytes];
            try { for (int i = 0; i < bytes; i++) v[i] = Integer.parseInt(s.substring(4 + i * 2, 6 + i * 2), 16); }
            catch (NumberFormatException e) { continue; }
            return v;
        }
        return null;
    }

    static Float number(String reply, String pid) {
        int[] v = parse(reply, pid, pid.equals("0C") ? 2 : 1);
        if (v == null) return null;
        switch (pid) {
            case "0C": return (v[0] * 256 + v[1]) / 4f;
            case "05": return v[0] - 40f;
            default: return v[0] * 100 / 255f;
        }
    }

    static Float volts(String reply) {
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("(\\d{1,2}\\.\\d+)\\s*V").matcher(reply.toUpperCase(Locale.US));
        return m.find() ? (Float) Float.parseFloat(m.group(1)) : null;
    }
}
