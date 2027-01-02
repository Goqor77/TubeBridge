package com.liskovsoft.smartyoutubetv2.common.utils;

/** Bounded, dependency-free policies for Turbo Edition. */
public final class TubeTurboPolicy {
    private TubeTurboPolicy() {}
    public static boolean fast(long bps, boolean stalled) { return bps >= 25000000L && !stalled; }
    public static int streamTarget(int normalMs, boolean fast, float speed) {
        return fast && speed == 1f && normalMs >= 15000 ? normalMs * 2 / 3 : normalMs;
    }
    public static boolean keepLoading(long bufferedUs, int targetMs, boolean capped) {
        return bufferedUs < (targetMs - (capped ? 3000 : 0)) * 1000L;
    }
    public static boolean warm(boolean foreground, boolean idle, boolean eligible, boolean constrained, long bps) {
        return foreground && idle && eligible && !constrained && bps >= 10000000L;
    }
    public static boolean confirmedNetwork(boolean connected, boolean validated, boolean live, int samples) {
        return connected && (!live || validated) && samples >= 2;
    }
    public static int livePollMs(boolean validated) { return validated ? 1000 : 1500; }
    public static final class Freeze {
        private long since = -1, last = -1, tick = -1;
        private boolean used;
        public void reset(boolean newVideo) { since = last = tick = -1; if (newVideo) used = false; }
        public boolean sample(boolean eligible, long position, long now) {
            if (!eligible || position < 1000 || now < 0 || (tick >= 0 && (now < tick || now-tick > 10000))) {
                reset(false); return false;
            }
            tick = now;
            if (since < 0 || position < last || position-last >= 250) { since = now; last = position; return false; }
            if (!used && now-since >= 20000) { used = true; return true; }
            return false;
        }
    }
}
