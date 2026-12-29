package com.jazzhome.launcher;

/** G-force and the 0-100 time, worked out from GPS speed and heading. Plain Java, so it can be tested without a car. */
final class RaceMeter {
    static final int KEEP = 180;
    private static final float G = 9.81f, STILL = 0.8f, HUNDRED = 100 / 3.6f;
    private static final long MAX_STEP_MS = 3_000L;

    /** Forward is positive, braking negative; right is positive. */
    float forwardG, sideG, topForward, topBrake, topSide, topMps;
    /** Seconds, 0 when there is none yet. */
    float lastRun, bestRun;
    /** The newest speeds, for the graph. */
    final long[] times = new long[KEEP];
    final float[] speeds = new float[KEEP];
    int count;

    private long at, stillAt, startAt;
    private float mps, bearing = Float.NaN;

    /** @param bearing direction of travel in degrees, or NaN when the GPS does not know it */
    void add(long now, float v, float bearing) {
        long step = now - at;
        if (at != 0 && step == 0) return;
        boolean joined = at != 0 && step > 0 && step <= MAX_STEP_MS;
        if (at != 0 && step < 0) count = 0;
        if (joined) {
            float s = step / 1000f, side = 0;
            if (v > 3 && mps > 3 && !Float.isNaN(bearing) && !Float.isNaN(this.bearing)) {
                float turn = ((bearing - this.bearing) % 360 + 540) % 360 - 180;
                side = (float) Math.toRadians(turn) / s * (v + mps) / 2 / G;
            }
            // GPS jitters, so each value is mixed with the one before.
            forwardG += ((v - mps) / s / G - forwardG) * .6f;
            sideG += (side - sideG) * .6f;
            topForward = Math.max(topForward, forwardG);
            topBrake = Math.max(topBrake, -forwardG);
            topSide = Math.max(topSide, Math.abs(sideG));
            time(now, v, step);
        } else { forwardG = sideG = 0; stillAt = startAt = 0; }
        topMps = Math.max(topMps, v);
        if (v < STILL) { stillAt = now; startAt = 0; }
        if (count == KEEP) {
            System.arraycopy(times, 1, times, 0, KEEP - 1);
            System.arraycopy(speeds, 1, speeds, 0, KEEP - 1);
            count--;
        }
        times[count] = now;
        speeds[count++] = v;
        at = now;
        mps = v;
        this.bearing = bearing;
    }

    private void time(long now, float v, long step) {
        if (stillAt == 0 || v < STILL) return;
        if (startAt == 0 && mps >= STILL) {
            // The car left between two fixes: follow the first acceleration back to zero.
            float a = (v - mps) / step;
            long guess = a <= 0 ? stillAt : at - Math.round(mps / a);
            startAt = Math.max(stillAt, Math.min(at, guess));
        }
        if (v < HUNDRED) return;
        long from = startAt == 0 ? stillAt : startAt;
        // Subtract the long times first: a date in milliseconds does not fit in a float.
        lastRun = ((at - from) + (HUNDRED - mps) / (v - mps) * step) / 1000f;
        if (bestRun == 0 || lastRun < bestRun) bestRun = lastRun;
        stillAt = startAt = 0;
    }

    void reset() { topForward = topBrake = topSide = topMps = lastRun = bestRun = 0; stillAt = startAt = 0; }
}
