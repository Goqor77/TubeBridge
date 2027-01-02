package com.liskovsoft.smartyoutubetv2.common.utils;

public final class TubeNextPolicy {
    private TubeNextPolicy() {}
    public static boolean preload(long duration, long position, boolean playing, boolean constrained, boolean metered) {
        return !constrained && !metered && preloadWindow(duration, position, playing);
    }
    /** Cheap gate before any network or ActivityManager work. */
    public static boolean preloadWindow(long duration, long position, boolean playing) {
        return playing && duration >= 60000 && position >= 0 && position < duration && duration - position <= 45000 && duration - position >= 8000;
    }
    public static long codecScore(String failed, String mime, int w, int h, float fps, int cw, int ch, float cfps) {
        if (failed == null || mime == null || failed.equals(mime) || !(mime.equals("video/avc") || mime.equals("video/x-vnd.on2.vp9") || mime.equals("video/av01"))) return -1;
        if (w <= 0 || h <= 0 || cw <= 0 || ch <= 0 || TubePerformancePolicy.pixels(w,h) > TubePerformancePolicy.pixels(cw,ch) || TubePerformancePolicy.qualityScore(w,h,fps) > TubePerformancePolicy.qualityScore(cw,ch,cfps)) return -1;
        return TubePerformancePolicy.qualityScore(w,h,fps) * 4 + (mime.equals("video/avc") ? 3 : mime.equals("video/x-vnd.on2.vp9") ? 2 : 1);
    }
}
