package com.liskovsoft.smartyoutubetv2.common.utils;

/** Pure policy helpers; independent of Android for regression tests. */
public final class TubePlaybackPolicy {
    public static final long CHECKPOINT_MS = 30_000L;
    public static final long RETRY_POLL_MS = 5_000L;
    public static final long MAX_RECONNECT_MS = 120_000L;
    public static final long MIN_SEEK_REPEAT_MS = 350L;
    private TubePlaybackPolicy() {}

    public static long seekStep(long baseMs, long heldMs) {
        long base = baseMs == 5_000L ? 5_000L : 10_000L;
        return base * (heldMs >= 4_000L ? 6 : heldMs >= 2_000L ? 3 : 1);
    }

    public static long seekTarget(long position, long duration, long step, boolean forward) {
        if (position < 0 || duration <= 0 || step < 0) return position;
        position = Math.min(position, duration);
        return forward ? position + Math.min(step, duration - position) : position - Math.min(step, position);
    }

    public static boolean validCheckpoint(long position, long duration) {
        return duration > 0 && position >= 1_000L && position < duration - 1_000L;
    }

    public static boolean retryExpired(long elapsedMs) {
        return elapsedMs >= MAX_RECONNECT_MS;
    }
}
