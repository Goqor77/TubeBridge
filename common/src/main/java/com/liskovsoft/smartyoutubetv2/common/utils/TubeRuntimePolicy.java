package com.liskovsoft.smartyoutubetv2.common.utils;

/** Pure bounded policies shared by network and memory guards. */
public final class TubeRuntimePolicy {
    private TubeRuntimePolicy() {}
    public static boolean memoryPressure(int level) { return level == 10 || level == 15 || level == 60 || level >= 80; }
    public static boolean recentlyPressured(long now, long last) { return last >= 0 && now >= last && now - last < 60000; }
    public static long networkDelay(int misses) { return Math.min(10000L, 1000L << Math.min(4, Math.max(0, misses))); }
    public static long recoveryDelay(int misses, boolean live) {
        return Math.min(live ? 4000L : 10000L, 1000L << Math.min(4, misses <= 1 ? 0 : misses - 1));
    }
    public static boolean stableNetwork(int connectedSamples) { return connectedSamples >= 2; }
    public static boolean privateAddress(int ip) { return (ip >>> 24) == 10 || (ip >>> 20) == 0xac1 || (ip >>> 16) == 0xc0a8; }
    public static boolean sameSubnet(int a, int b, int prefix) { if (prefix < 8 || prefix > 30) return false; int mask = -1 << (32-prefix); return (a & mask) == (b & mask); }
    public static boolean tailAddress(int ip) { return (ip & 0xffc00000) == 0x64400000; }
    public static boolean videoId(String id) {
        if (id == null || id.length() != 11) return false;
        for (int i = 0; i < 11; i++) {
            char ch = id.charAt(i);
            // ASCII alphabet masks: 0..63 and 64..127. Guard before Java's masked shift.
            if (ch < 64) {
                if (((0x03ff200000000000L >>> ch) & 1L) == 0) return false;
            } else if (ch >= 128 || ((0x07fffffe87fffffeL >>> (ch - 64)) & 1L) == 0) {
                return false;
            }
        }
        return true;
    }
}
