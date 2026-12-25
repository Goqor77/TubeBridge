package com.liskovsoft.smartyoutubetv2.common.utils;

import java.util.concurrent.atomic.AtomicLong;

/** In-memory process counters only. No video IDs, account information, URLs or upload. */
public final class TubePlaybackDiagnostics {
    private static final AtomicLong DROPPED = new AtomicLong();
    private static final AtomicLong BUFFERING = new AtomicLong();
    private static final AtomicLong ERRORS = new AtomicLong();
    private static final AtomicLong RECONNECTS = new AtomicLong();
    private static volatile String decoder = "—";
    private TubePlaybackDiagnostics() {}
    public static void dropped(int count) { if (count > 0) DROPPED.addAndGet(count); }
    public static void buffering() { BUFFERING.incrementAndGet(); }
    public static void error() { ERRORS.incrementAndGet(); }
    public static void reconnect() { RECONNECTS.incrementAndGet(); }
    public static void decoder(String name) { decoder = name == null ? "—" : name; }
    public static long dropped() { return DROPPED.get(); }
    public static long bufferingCount() { return BUFFERING.get(); }
    public static long errors() { return ERRORS.get(); }
    public static long reconnects() { return RECONNECTS.get(); }
    public static String decoder() { return decoder; }
}
