package com.liskovsoft.smartyoutubetv2.common.utils;

import android.app.ActivityManager;
import android.content.Context;
import android.os.Build;
import android.os.SystemClock;

/** Records OS pressure; never kills processes or clears user data. */
public final class TubeMemoryGuard {
    private static volatile long lastPressure = -1;
    private TubeMemoryGuard() {}
    public static void onTrim(int level) { if (TubeRuntimePolicy.memoryPressure(level)) onLowMemory(); }
    public static void onLowMemory() { lastPressure = SystemClock.elapsedRealtime(); }
    public static boolean constrained(Context context) {
        if (TubeRuntimePolicy.recentlyPressured(SystemClock.elapsedRealtime(), lastPressure)) return true;
        try {
            ActivityManager am = (ActivityManager) context.getSystemService(Context.ACTIVITY_SERVICE);
            if (am == null) return true;
            ActivityManager.MemoryInfo info = new ActivityManager.MemoryInfo(); am.getMemoryInfo(info);
            Runtime r = Runtime.getRuntime();
            long freeHeap = r.maxMemory() - (r.totalMemory() - r.freeMemory());
            return freeHeap < 24 * TubePerformancePolicy.MIB || TubePerformancePolicy.constrained(
                info.lowMemory || (Build.VERSION.SDK_INT >= 19 && am.isLowRamDevice()), info.totalMem, info.availMem,
                Build.VERSION.SDK_INT >= 23 && !android.os.Process.is64Bit());
        } catch (RuntimeException e) { return true; }
    }
}
