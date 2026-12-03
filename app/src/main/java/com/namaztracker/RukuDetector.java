package com.namaztracker;

/** Experimental motion heuristic, not a validated posture classifier. */
public final class RukuDetector {
    private final boolean sequence;
    private final double threshold;
    private long uprightSince = -1, bentSince = -1, lastSample = -1;
    private boolean armed, heldBow;
    private int skip;
    private String status = "Stand upright";
    public RukuDetector(boolean sequence, double threshold) {
        this.sequence = sequence; this.threshold = threshold;
    }
    public String status() { return status; }
    public int remainingSkippedBends() { return skip; }
    public boolean update(long ms, double angle) {
        if (!Double.isFinite(angle) || angle < 0 || angle > 180) return false;
        if (lastSample >= 0 && (ms <= lastSample || ms - lastSample > 700)) {
            uprightSince = bentSince = -1; armed = heldBow = false;
        }
        lastSample = ms;
        if (angle <= 22) {
            bentSince = -1;
            if (uprightSince < 0) uprightSince = ms;
            if (heldBow && ms - uprightSince >= 650) {
                heldBow = false; armed = false; uprightSince = ms;
                if (skip > 0) { skip--; status = "Possible Sajdah cycle skipped"; return false; }
                if (sequence) skip = 2;
                status = "Ruku counted"; return true;
            }
            if (!heldBow && ms - uprightSince >= (skip > 0 ? 350 : 1300)) {
                armed = true; status = skip > 0 ? "Waiting for possible Sajdah " + (3 - skip) : "Ready for Ruku";
            }
        } else {
            uprightSince = -1;
            if (armed && angle >= (skip > 0 ? Math.max(30, threshold - 10) : threshold)) {
                if (bentSince < 0) bentSince = ms;
                if (ms - bentSince >= (skip > 0 ? 650 : 1000)) {
                    heldBow = true; status = skip > 0 ? "Possible Sajdah — return upright" : "Bow held — return upright";
                }
            } else { bentSince = -1; }
        }
        return false;
    }
    public static double angle(float[] a, float[] b) {
        double dot = 0, aa = 0, bb = 0;
        for (int i=0; i<3; i++) { dot += a[i]*b[i]; aa += a[i]*a[i]; bb += b[i]*b[i]; }
        if (aa < 1 || bb < 1) return Double.NaN;
        return Math.toDegrees(Math.acos(Math.max(-1, Math.min(1, dot / Math.sqrt(aa*bb)))));
    }
}
