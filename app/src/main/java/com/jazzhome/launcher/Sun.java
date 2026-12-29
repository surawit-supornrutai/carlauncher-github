package com.jazzhome.launcher;

/** Where the sun stands, worked out on the unit itself so that it needs no internet. */
final class Sun {
    static boolean down(double lat, double lon, long at) { return height(lat, lon, at) < -.8; }

    /** Degrees above the horizon, right to about a tenth of a degree. */
    static double height(double lat, double lon, long at) {
        double d = at / 86_400_000.0 - 10957.5; // days since noon on 1 January 2000
        double g = Math.toRadians(357.529 + .98560028 * d), far = Math.toRadians(280.459 + .98564736 * d + 1.915 * Math.sin(g) + .02 * Math.sin(2 * g)), tilt = Math.toRadians(23.439);
        double up = Math.asin(Math.sin(tilt) * Math.sin(far)), right = Math.atan2(Math.cos(tilt) * Math.sin(far), Math.cos(far));
        double hour = Math.toRadians((18.697374558 + 24.06570982441908 * d) * 15 + lon) - right, l = Math.toRadians(lat);
        return Math.toDegrees(Math.asin(Math.sin(l) * Math.sin(up) + Math.cos(l) * Math.cos(up) * Math.cos(hour)));
    }
}
