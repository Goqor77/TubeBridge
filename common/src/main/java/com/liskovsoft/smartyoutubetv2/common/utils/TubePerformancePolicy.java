package com.liskovsoft.smartyoutubetv2.common.utils;

/** Deterministic, bounded policies, independent of Android. */
public final class TubePerformancePolicy {
    private TubePerformancePolicy() {}
    public static final long MIB = 1048576L;
    public static boolean constrained(boolean lowRam, long total, long available, boolean process32) {
        return lowRam || (total > 0 && total <= 2 * 1024 * MIB) ||
                (available > 0 && available < 384 * MIB) || (process32 && total > 0 && total <= 3 * 1024 * MIB);
    }
    public static int bufferBytes(long total, long available, boolean constrained) {
        long cap = constrained ? 32 * MIB : 96 * MIB;
        if (total > 0) cap = Math.min(cap, total / 24);
        if (available > 0) cap = Math.min(cap, available / 8);
        return (int)Math.max(8 * MIB, cap);
    }
    public static int bufferMillis(boolean constrained) { return constrained ? 15000 : 30000; }
    public static long pixels(int w, int h) { return w > 0 && h > 0 ? (long)w * h : 0; }
    public static long qualityScore(int w, int h, float fps) {
        long p = pixels(w,h);
        return p == 0 ? 0 : p * Math.max(1, Math.min(120, Float.isNaN(fps) || fps <= 0 ? 30 : (int)fps));
    }
    public static boolean lower(int w, int h, float fps, int cw, int ch, float cfps) {
        long p = pixels(w,h), cp = pixels(cw,ch);
        return p > 0 && cp > 0 && p <= cp && qualityScore(w,h,fps) < qualityScore(cw,ch,cfps);
    }
    /** At most 4 attempts in a rolling incident; only sustained playback clears it. */
    public static final class RetryBudget {
        private int attempts;
        private long stableSince = -1;
        public void reset() { attempts = 0; stableSince = -1; }
        public void playing(long now) { if (stableSince < 0) stableSince = now; }
        public void interrupted(long now) {
            if (stableSince >= 0 && now - stableSince >= 120000) attempts = 0;
            stableSince = -1;
        }
        public boolean take(long now) { interrupted(now); if (attempts >= 4) return false; attempts++; return true; }
    }
    public static float fade(float original, int step, int total) {
        if (total <= 0 || Float.isNaN(original)) return 0;
        return Math.max(0, Math.min(1, original)) * (1f - Math.max(0, Math.min(total, step)) / (float)total);
    }
}
