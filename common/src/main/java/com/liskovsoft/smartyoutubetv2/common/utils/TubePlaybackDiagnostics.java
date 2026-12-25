package com.liskovsoft.smartyoutubetv2.common.utils;

import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicLongArray;

/** Process counters only. No video IDs, account information, URLs or upload. */
public final class TubePlaybackDiagnostics {
    private static final AtomicLong QUALITY_DOWNSHIFTS = new AtomicLong();
    private static final AtomicLong RETRY_LIMITS = new AtomicLong();
    public static void qualityDownshift() { QUALITY_DOWNSHIFTS.incrementAndGet(); }
    public static void retryLimit() { RETRY_LIMITS.incrementAndGet(); }
    public static long qualityDownshifts() { return QUALITY_DOWNSHIFTS.get(); }
    public static long retryLimits() { return RETRY_LIMITS.get(); }
    private static final AtomicLong DROPPED = new AtomicLong();
    private static final AtomicLong BUFFERING = new AtomicLong();
    private static final AtomicLong ERRORS = new AtomicLong();
    private static final AtomicLong RECONNECTS = new AtomicLong();
    private static final AtomicLong BUFFER_MS = new AtomicLong();
    private static final AtomicLong LONGEST_BUFFER_MS = new AtomicLong();
    // Exo error types 0..4; slot 5 is unknown/future errors.
    private static final AtomicLongArray ERROR_TYPES = new AtomicLongArray(6);
    private static volatile String decoder = "—";
    private TubePlaybackDiagnostics() {}
    public static void dropped(int count) { if (count > 0) DROPPED.addAndGet(count); }
    public static void buffering() { BUFFERING.incrementAndGet(); }
    public static void error() { error(-1); }
    public static void error(int type) {
        ERRORS.incrementAndGet();
        ERROR_TYPES.incrementAndGet(type >= 0 && type < 5 ? type : 5);
    }
    public static void reconnect() { RECONNECTS.incrementAndGet(); }
    public static void decoder(String name) { decoder = name == null ? "—" : name; }
    public static long dropped() { return DROPPED.get(); }
    public static long bufferingCount() { return BUFFERING.get(); }
    public static long errors() { return ERRORS.get(); }
    public static long reconnects() { return RECONNECTS.get(); }
    public static String decoder() { return decoder; }
    public static long bufferMillis() { return BUFFER_MS.get(); }
    public static long longestBufferMillis() { return LONGEST_BUFFER_MS.get(); }
    public static long errorsOfType(int type) { return ERROR_TYPES.get(type >= 0 && type < 5 ? type : 5); }

    /** One instance per player; timestamps must use a monotonic clock. */
    public static final class BufferTracker {
        private long started = -1;
        public synchronized void update(boolean bufferingNow, long now) {
            if (bufferingNow) {
                if (started < 0 && now >= 0) {
                    started = now;
                    buffering();
                }
            } else if (started >= 0) {
                long duration = now >= started ? now - started : 0;
                started = -1;
                BUFFER_MS.addAndGet(duration);
                long previous;
                do {
                    previous = LONGEST_BUFFER_MS.get();
                    if (duration <= previous) break;
                } while (!LONGEST_BUFFER_MS.compareAndSet(previous, duration));
            }
        }
    }
}
