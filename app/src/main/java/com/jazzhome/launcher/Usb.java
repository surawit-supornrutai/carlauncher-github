package com.jazzhome.launcher;

import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.hardware.usb.UsbConstants;
import android.hardware.usb.UsbDevice;
import android.hardware.usb.UsbDeviceConnection;
import android.hardware.usb.UsbEndpoint;
import android.hardware.usb.UsbInterface;
import android.hardware.usb.UsbManager;
import java.io.Closeable;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayDeque;

/**
 * An ELM327 reader on a USB cable. Inside is a chip that turns USB into a serial line, and each make is set up in its own way;
 * the numbers for that were checked against usb-serial-for-android (MIT, see res/raw/licences.txt).
 */
final class Usb {
    enum Chip { FTDI, CH340, CP210 }
    /** What is needed of a plugged in chip, so that tests can pretend to be one. */
    interface Wire extends Closeable {
        /** Tells the chip something; false when it refuses. */
        boolean tell(int type, int request, int value, int index, byte[] data);
        /** Bytes read, or zero or less when none came in time. */
        int read(byte[] into);
        boolean write(byte[] b);
        /** The size of one packet from the chip. */
        int packet();
        @Override void close();
    }

    /** Most cables run at the first, the next ones are seen too. */
    static final int[] SPEEDS = { 38_400, 115_200, 9_600, 500_000 };
    private static final int OUT = UsbConstants.USB_TYPE_VENDOR;

    private Usb() { }

    static Chip chip(int vendor, int product) {
        if (vendor == 0x0403 && (product == 0x6001 || product == 0x6015)) return Chip.FTDI;
        if (vendor == 0x1A86 && (product == 0x7523 || product == 0x5523)) return Chip.CH340;
        if (vendor == 0x10C4 && product == 0xEA60) return Chip.CP210;
        return null;
    }

    static UsbDevice find(Context c) {
        UsbManager m = c.getSystemService(UsbManager.class);
        if (m != null) for (UsbDevice d : m.getDeviceList().values()) if (chip(d.getVendorId(), d.getProductId()) != null) return d;
        return null;
    }

    static boolean allowed(Context c, UsbDevice d) { return c.getSystemService(UsbManager.class).hasPermission(d); }

    /** Android asks the user; the connection is tried again every few seconds, so nobody needs to wait for the answer. */
    static void ask(Context c, UsbDevice d) {
        c.getSystemService(UsbManager.class).requestPermission(d, PendingIntent.getBroadcast(c, 0, new Intent(c.getPackageName() + ".USB").setPackage(c.getPackageName()), PendingIntent.FLAG_IMMUTABLE));
    }

    static Obd.Door door(Context c) {
        return w -> {
            UsbDevice d = find(c);
            if (d == null) throw new IOException("no cable");
            if (!allowed(c, d)) throw new IOException("not allowed");
            Serial s = new Serial(new Plug(c.getSystemService(UsbManager.class), d), chip(d.getVendorId(), d.getProductId()));
            w.hold(s);
            return s.open();
        };
    }

    /** The real thing. */
    private static final class Plug implements Wire {
        private final UsbDeviceConnection line;
        private UsbEndpoint in, out;

        Plug(UsbManager m, UsbDevice d) throws IOException {
            line = m.openDevice(d);
            if (line == null) throw new IOException("cannot open");
            UsbInterface face = d.getInterface(d.getInterfaceCount() - 1);
            for (int i = 0; i < face.getEndpointCount(); i++) {
                UsbEndpoint e = face.getEndpoint(i);
                if (e.getType() != UsbConstants.USB_ENDPOINT_XFER_BULK) continue;
                if (e.getDirection() == UsbConstants.USB_DIR_IN) in = e; else out = e;
            }
            if (in == null || out == null || !line.claimInterface(face, true)) { line.close(); throw new IOException("cannot use"); }
        }
        @Override public boolean tell(int type, int request, int value, int index, byte[] data) { return line.controlTransfer(type, request, value, index, data, data == null ? 0 : data.length, 2_000) >= 0; }
        @Override public int read(byte[] into) { return line.bulkTransfer(in, into, into.length, 500); }
        @Override public boolean write(byte[] b) { return line.bulkTransfer(out, b, b.length, 2_000) == b.length; }
        @Override public int packet() { return in.getMaxPacketSize(); }
        @Override public void close() { line.close(); }
    }

    /** The serial line: a thread of its own collects what comes in, as a chip that nobody listens to loses it. */
    static final class Serial implements Closeable {
        private final Wire wire;
        private final Chip chip;
        private final ArrayDeque<Byte> got = new ArrayDeque<>();
        private volatile boolean closed;

        Serial(Wire w, Chip c) {
            wire = w;
            chip = c;
            Thread t = new Thread(this::listen, "obd-usb");
            t.setDaemon(true);
            t.start();
        }

        /** The listening thread puts the wire away itself, so it is never pulled from under it. */
        @Override public void close() { closed = true; synchronized (got) { got.notifyAll(); } }

        private void listen() {
            byte[] b = new byte[Math.max(64, wire.packet())];
            try {
                while (!closed) {
                    int n = wire.read(b);
                    int from = chip == Chip.FTDI ? 2 : 0; // FTDI puts two bytes about itself before each packet
                    if (n <= from) { if (n < 0) Thread.sleep(5); continue; }
                    synchronized (got) { for (int i = from; i < n; i++) got.add(b[i]); got.notifyAll(); }
                }
            } catch (RuntimeException | InterruptedException ignored) {
            } finally { close(); wire.close(); }
        }

        Obd.Link open() throws IOException, InterruptedException {
            setUp();
            for (int speed : SPEEDS) {
                speed(speed);
                for (int i = 0; i < 2; i++) { // the first may end a line half written before
                    synchronized (got) { got.clear(); }
                    send("ATI\r".getBytes(StandardCharsets.US_ASCII));
                    if (reader(answer(700))) return new Obd.Link(in, out);
                }
            }
            throw new IOException("no reader on the cable");
        }

        private String answer(long wait) throws InterruptedException {
            StringBuilder b = new StringBuilder();
            long until = System.nanoTime() + wait * 1_000_000;
            while (System.nanoTime() < until && !closed) {
                Byte c;
                synchronized (got) { c = got.poll(); }
                if (c == null) { Thread.sleep(10); continue; }
                b.append((char) (c & 0xFF));
                if (c == '>') break;
            }
            return b.toString();
        }

        /** At a wrong speed the answer is rubbish. */
        static boolean reader(String s) { return s.endsWith(">") && s.matches("[\\x00\\r\\n\\x20-\\x7E]+"); }

        private void setUp() throws IOException {
            switch (chip) {
                case FTDI:
                    tell(OUT, 0, 0, 1);          // start afresh
                    tell(OUT, 4, 8, 1);          // 8 bits, no parity
                    tell(OUT, 2, 0, 1);          // no flow control
                    tell(OUT, 1, 0x0303, 1);     // the two "ready" lines
                    break;
                case CH340:
                    tell(OUT, 0xA1, 0, 0);
                    break;
                default:
                    tell(OUT | 1, 0, 1, 0);      // switch on
                    tell(OUT | 1, 3, 0x0800, 0); // 8 bits, no parity
                    tell(OUT | 1, 7, 0x0303, 0);
            }
        }

        private void speed(int baud) throws IOException {
            switch (chip) {
                case FTDI: { int d = ftdi(baud); tell(OUT, 3, d & 0xFFFF, d >>> 16); break; }
                case CH340: {
                    int d = ch340(baud);
                    tell(OUT, 0x9A, 0x1312, d & 0xFF00 | d >>> 16);
                    tell(OUT, 0x9A, 0x0F2C, d & 0xFF);
                    tell(OUT, 0x9A, 0x2518, 0xC3); // both ways, 8 bits, no parity
                    tell(OUT, 0xA4, ~0x60 & 0xFFFF, 0);
                    break;
                }
                default:
                    if (!wire.tell(OUT | 1, 0x1E, 0, 0, new byte[] { (byte) baud, (byte) (baud >> 8), (byte) (baud >> 16), (byte) (baud >> 24) })) throw new IOException("speed refused");
            }
        }

        private void tell(int type, int request, int value, int index) throws IOException {
            if (!wire.tell(type, request, value, index, null)) throw new IOException("refused " + Integer.toHexString(request));
        }

        private void send(byte[] b) throws IOException { if (closed || !wire.write(b)) throw new IOException("cable gone"); }

        private final InputStream in = new InputStream() {
            @Override public int available() throws IOException { synchronized (got) { if (closed) throw new IOException("closed"); return got.size(); } }
            @Override public int read() throws IOException {
                synchronized (got) {
                    try { while (got.isEmpty() && !closed) got.wait(); } catch (InterruptedException e) { Thread.currentThread().interrupt(); throw new IOException("stopped"); }
                    return got.isEmpty() ? -1 : got.poll() & 0xFF;
                }
            }
        };
        private final OutputStream out = new OutputStream() {
            @Override public void write(int b) throws IOException { send(new byte[] { (byte) b }); }
            @Override public void write(byte[] b, int from, int n) throws IOException { send(java.util.Arrays.copyOfRange(b, from, from + n)); }
        };
    }

    /** FTDI divides 3 MHz by a number with eighths; the eighths have a code of their own, its third bit in the upper half. */
    static int ftdi(int baud) {
        int eighths = Math.round(24_000_000f / baud), code = new int[] { 0, 3, 2, 4, 1, 5, 6, 7 }[eighths & 7];
        return eighths >> 3 | (code & 3) << 14 | (code >> 2) << 16;
    }

    /** CH340: a step (upper half, with the bit that sends bytes on at once) and how far to count (lower half). */
    static int ch340(int baud) {
        int count = 1_532_620_800 / baud, step = 3;
        while (count > 0xFFF0 && step > 0) { count >>= 3; step--; }
        return (step | 0x80) << 16 | 0x10000 - count;
    }
}
