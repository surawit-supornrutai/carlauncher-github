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
    static final int RPM = 0, WATER = 1, LOAD = 2, VOLT = 3, INTAKE = 4, THROTTLE = 5, TIMING = 6, SHORT = 7, LONG = 8, MANIFOLD = 9, LAMBDA = 10, OXYGEN = 11, FUEL = 12, AIR = 13, SPEED = 14;
    /** The questions, in the order of the numbers above. The battery is measured by the reader itself. */
    private static final String[] PID = { "0C", "05", "04", null, "0F", "11", "0E", "06", "07", "0B", "44", "14", "5E", "10", "0D" };
    private static final int[] ALWAYS = { WATER, VOLT, LOAD };
    private static final float[] value = new float[PID.length];
    private static final long[] at = new long[PID.length];
    /** What this car says it can tell, by question number; null until it has said so. */
    private static volatile boolean[] can;
    private static volatile int[] wanted = {};
    private static Worker worker;

    private static synchronized Float get(int i, long keep) { return at[i] != 0 && SystemClock.elapsedRealtime() - at[i] < keep ? (Float) value[i] : null; }
    private static synchronized void set(int i, Float v) { if (v != null) { value[i] = v; at[i] = Math.max(1, SystemClock.elapsedRealtime()); } }
    private static synchronized void clear() { java.util.Arrays.fill(at, 0); can = null; }
    static Float get(int i) { return get(i, i == RPM ? 3_000 : 15_000); }

    static boolean tells(int i) {
        boolean[] c = can;
        return c != null && (PID[i] == null || c[Integer.parseInt(PID[i], 16)] || i == OXYGEN && c[0x15]);
    }

    /** The gauges on the screen. The fewer are asked for, the more often each one is answered. */
    static void want(int... which) { wanted = which; }

    /** Litres an hour: from the car, or from the air it breathes at 14.7 to 1 with petrol of 745 g a litre. */
    static Float fuel() {
        Float f = get(FUEL), a = get(AIR);
        return f != null ? f : a == null ? null : (Float) (a * 3600 / (14.7f * 745));
    }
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
            int missed = 0, next = 0;
            for (int turn = 0; alive; turn++) {
                if (!car) {
                    car = parse(ask(l, "0100", 15_000), "00", 4) != null;
                    if (car) { boolean[] c = learn(l); synchronized (Obd.class) { if (alive && worker == this) can = c; } }
                    say(car ? Phase.READY : Phase.NO_CAR);
                    if (!car) { sleep(4_000); continue; }
                }
                Float r = number(ask(l, "010C", 3_000), "0C");
                keep(RPM, r);
                missed = r == null ? missed + 1 : 0;
                if (missed > 5) { car = false; missed = 0; continue; }
                int[] list = wanted;
                boolean open = list.length > 0;
                if (open || turn % 4 == 0) {
                    // The water is asked for now and then whatever is on the screen: the home screen warns when it boils.
                    int i = open && turn % 16 == 0 ? WATER : open ? list[next++ % list.length] : ALWAYS[next++ % 3];
                    if (i == VOLT) keep(VOLT, volts(ask(l, "ATRV", 3_000)));
                    else if (i != RPM && (tells(i) || i == WATER || i == LOAD)) {
                        String pid = i == OXYGEN && !can[0x14] ? "15" : PID[i];
                        keep(i, number(ask(l, "01" + pid, 3_000), pid));
                    }
                }
                sleep(open ? 20 : 60);
            }
        }

        /** Asks which questions the car answers. Each answer has 32 of them, the last telling whether there are more. */
        private boolean[] learn(Link l) throws IOException, InterruptedException {
            boolean[] c = new boolean[256];
            for (int from = 0; from <= 0x40; from += 0x20) {
                if (from > 0 && !c[from]) break;
                String pid = String.format(Locale.US, "%02X", from);
                mark(c, from, ask(l, "01" + pid, 5_000), pid);
            }
            return c;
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

    /** More than one computer in the car may answer, each for itself. */
    static void mark(boolean[] c, int from, String reply, String pid) {
        for (String line : reply.split("[\r\n]+")) {
            int[] v = parse(line, pid, 4);
            if (v != null) for (int i = 0; i < 32; i++) c[from + 1 + i] |= (v[i / 8] >> 7 - i % 8 & 1) != 0;
        }
    }

    static Float number(String reply, String pid) {
        int[] v = parse(reply, pid, "0C 10 44 5E".contains(pid) ? 2 : 1);
        if (v == null) return null;
        switch (pid) {
            case "0C": return (v[0] * 256 + v[1]) / 4f;
            case "05": case "0F": return v[0] - 40f;
            case "0B": case "0D": return (float) v[0];
            case "0E": return v[0] / 2f - 64;
            case "06": case "07": return (v[0] - 128) * 100 / 128f;
            case "10": return (v[0] * 256 + v[1]) / 100f;
            case "14": case "15": return v[0] / 200f;
            case "44": return (v[0] * 256 + v[1]) * 2 / 65536f;
            case "5E": return (v[0] * 256 + v[1]) / 20f;
            default: return v[0] * 100 / 255f;
        }
    }

    static Float volts(String reply) {
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("(\\d{1,2}\\.\\d+)\\s*V").matcher(reply.toUpperCase(Locale.US));
        return m.find() ? (Float) Float.parseFloat(m.group(1)) : null;
    }
}
