package com.liskovsoft.smartyoutubetv2.common.utils;

/** Process-only timing and network observations. No account IDs, video IDs or URLs. */
public final class TubeSpeedStats {
    private static final long FRESH_MS = 120000L;
    private static final long[] ready = new long[10];
    // Accessed only inside synchronized medianReady; no per-call array allocation.
    private static final long[] medianScratch = new long[ready.length];
    private static int count, next, freezeRecoveries, decoderRecoveries;
    public static synchronized void freezeRecovery() { if (freezeRecoveries < Integer.MAX_VALUE) freezeRecoveries++; }
    public static synchronized void decoderRecovery() { if (decoderRecoveries < Integer.MAX_VALUE) decoderRecoveries++; }
    public static synchronized int freezeRecoveries() { return freezeRecoveries; }
    public static synchronized int decoderRecoveries() { return decoderRecoveries; }
    public static synchronized long medianReady() {
        if (count == 0) return -1;
        System.arraycopy(ready, 0, medianScratch, 0, count);
        java.util.Arrays.sort(medianScratch, 0, count);
        return count % 2 == 1 ? medianScratch[count/2] : (medianScratch[count/2-1] + medianScratch[count/2])/2;
    }
    private static long formatMs = -1, firstFrameMs = -1;
    private static Object bandwidthNetwork, stalledNetwork;
    private static long bandwidthAt = -1, bitrate = -1, stalledAt = -1;
    private TubeSpeedStats() {}
    private static boolean valid(long value) { return value >= 0 && value <= 120000L; }
    private static boolean fresh(long now, long at) { return at >= 0 && now >= at && now - at <= FRESH_MS; }
    public static synchronized void format(long ms) { if (valid(ms)) formatMs = ms; }
    public static synchronized void firstFrame(long ms) { if (valid(ms)) firstFrameMs = ms; }
    public static synchronized void ready(long ms) {
        if (!valid(ms)) return;
        ready[next] = ms; next = (next + 1) % ready.length; count = Math.min(count + 1, ready.length);
    }
    public static synchronized long lastReady() { return count == 0 ? -1 : ready[(next + ready.length - 1) % ready.length]; }
    public static synchronized long averageReady() {
        if (count == 0) return -1;
        long sum = 0; for (int i = 0; i < count; i++) sum += ready[i]; return sum / count;
    }
    public static synchronized int samples() { return count; }
    public static synchronized long lastFormat() { return formatMs; }
    public static synchronized long lastFirstFrame() { return firstFrameMs; }
    public static boolean usableBandwidthSample(int loadMs, long bytes, long estimate) {
        return loadMs >= 100 && bytes >= 131072 && estimate > 0;
    }
    public static synchronized void bandwidth(Object network, long now, int loadMs, long bytes, long estimate) {
        if (network == null || now < 0 || !usableBandwidthSample(loadMs, bytes, estimate)) return;
        bandwidthNetwork = network; bandwidthAt = now; bitrate = estimate;
    }
    public static synchronized long bandwidth(Object network, long now) {
        return network != null && network.equals(bandwidthNetwork) && fresh(now, bandwidthAt) ? bitrate : -1;
    }
    public static synchronized void rebuffer(Object network, long now) {
        if (network != null && now >= 0) { stalledNetwork = network; stalledAt = now; }
    }
    public static synchronized boolean recentRebuffer(Object network, long now) {
        return network != null && network.equals(stalledNetwork) && fresh(now, stalledAt);
    }
}
