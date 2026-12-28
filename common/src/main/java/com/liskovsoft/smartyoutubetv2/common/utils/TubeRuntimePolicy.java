package com.liskovsoft.smartyoutubetv2.common.utils;

/** Pure bounded policies shared by network and memory guards. */
public final class TubeRuntimePolicy {
    private TubeRuntimePolicy() {}
    public static boolean memoryPressure(int level) { return level == 10 || level == 15 || level == 60 || level >= 80; }
    public static boolean recentlyPressured(long now, long last) { return last >= 0 && now >= last && now - last < 60000; }
    public static long networkDelay(int misses) { return Math.min(10000L, 1000L << Math.min(4, Math.max(0, misses))); }
    public static boolean stableNetwork(int connectedSamples) { return connectedSamples >= 2; }
    public static boolean privateAddress(int ip) { return (ip >>> 24) == 10 || (ip >>> 20) == 0xac1 || (ip >>> 16) == 0xc0a8; }
    public static boolean sameSubnet(int a, int b, int prefix) { if (prefix < 8 || prefix > 30) return false; int mask = -1 << (32-prefix); return (a & mask) == (b & mask); }
    public static boolean tailAddress(int ip) { return (ip & 0xffc00000) == 0x64400000; }
    public static boolean videoId(String id) { return id != null && id.matches("[A-Za-z0-9_-]{11}"); }
}
