package com.jazzhome.launcher;

/** Adds up distance, driving time and top speed from GPS fixes. Plain Java, so it can be tested without a car. */
final class TripMeter {
    private static final long MAX_STEP_MS = 5_000L;
    private static final float STILL_MPS = 0.8f;

    double meters;
    long movingMs, startedAt;
    float topMps;
    private long lastFixAt;

    /** Never starts over by itself. @param at satellite time of the fix in milliseconds */
    void add(long at, float mps, float accuracyM) {
        long step = lastFixAt == 0 ? 0 : at - lastFixAt;
        if (lastFixAt != 0 && step == 0) return;
        lastFixAt = at; // also when time jumps back, or one wrong date would stop the trip for good
        if (accuracyM > 40f || mps < STILL_MPS) return;
        if (startedAt == 0) startedAt = at;
        if (mps > topMps) topMps = mps;
        if (step <= 0 || step > MAX_STEP_MS) return; // signal was lost: do not guess what happened in between
        meters += mps * step / 1000.0;
        movingMs += step;
    }

    void reset() { meters = 0; movingMs = 0; topMps = 0; startedAt = 0; lastFixAt = 0; }

    double km() { return meters / 1000.0; }
    int averageKmh() { return movingMs == 0 ? 0 : (int) Math.round(meters / (movingMs / 1000.0) * 3.6); }
    int topKmh() { return Math.round(topMps * 3.6f); }
    static int shownKmh(float mps) { return mps < STILL_MPS ? 0 : Math.round(mps * 3.6f); }
}
