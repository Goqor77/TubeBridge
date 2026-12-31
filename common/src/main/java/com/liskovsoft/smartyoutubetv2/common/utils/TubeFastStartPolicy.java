package com.liskovsoft.smartyoutubetv2.common.utils;

/** Startup buffer targets only; never changes formats, rebuffer or memory limits. */
public final class TubeFastStartPolicy {
    private TubeFastStartPolicy() {}
    public static final int DEFAULT_START_MS = 2500;
    public static final int REBUFFER_MS = 5000;
    public static boolean eligibleNetwork(boolean validated, boolean metered, int downstreamKbps) {
        return validated && !metered && downstreamKbps >= 10000;
    }
    public static int startMs(boolean adaptive, boolean eligible, String profile) {
        if (!adaptive || !eligible) return DEFAULT_START_MS;
        if ("lite".equals(profile)) return 1800;
        if ("balanced".equals(profile) || "performance".equals(profile)) return 1500;
        return DEFAULT_START_MS;
    }
}
