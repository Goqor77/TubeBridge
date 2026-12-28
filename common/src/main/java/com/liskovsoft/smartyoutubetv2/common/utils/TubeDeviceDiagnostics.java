package com.liskovsoft.smartyoutubetv2.common.utils;

import android.app.ActivityManager;
import android.content.Context;
import android.net.ConnectivityManager;
import android.net.NetworkInfo;
import android.os.Build;
import android.os.Process;
import android.os.SystemClock;
import com.liskovsoft.sharedutils.helpers.AppInfoHelpers;
import java.util.Arrays;
import java.util.ArrayList;
import java.util.List;

/** On-demand local snapshot. No identifiers, addresses, account details, logs or network requests. */
public final class TubeDeviceDiagnostics {
    private TubeDeviceDiagnostics() {}
    public static List<String> snapshot(Context context) {
        List<String> lines = new ArrayList<>();
        lines.add("TubeBridge " + AppInfoHelpers.getAppVersionName(context));
        lines.add("Android API: " + Build.VERSION.SDK_INT);
        if (Build.VERSION.SDK_INT >= 21) lines.add("ABIs: " + Arrays.toString(Build.SUPPORTED_ABIS));
        else lines.add("ABI: " + Build.CPU_ABI);
        if (Build.VERSION.SDK_INT >= 23) lines.add("Process: " + (Process.is64Bit() ? "64-bit" : "32-bit"));
        try {
            ActivityManager am = (ActivityManager) context.getSystemService(Context.ACTIVITY_SERVICE);
            if (am != null) {
                ActivityManager.MemoryInfo info = new ActivityManager.MemoryInfo();
                am.getMemoryInfo(info);
                lines.add("RAM available / total MiB: " + info.availMem / 1048576 + " / " + info.totalMem / 1048576);
                lines.add("Low memory: " + info.lowMemory);
                lines.add("Heap limit MiB: " + am.getMemoryClass());
                lines.add("Low RAM device: " + am.isLowRamDevice());
            }
        } catch (RuntimeException ignored) { lines.add("RAM: unavailable"); }
        Runtime rt = Runtime.getRuntime();
        lines.add("Java heap used / max MiB: " + (rt.totalMemory() - rt.freeMemory()) / 1048576 + " / " + rt.maxMemory() / 1048576);
        try {
            ConnectivityManager cm = (ConnectivityManager) context.getSystemService(Context.CONNECTIVITY_SERVICE);
            NetworkInfo net = cm == null ? null : cm.getActiveNetworkInfo();
            String transport = "none";
            if (net != null && net.isConnected()) {
                switch (net.getType()) {
                    case ConnectivityManager.TYPE_WIFI: transport = "Wi-Fi"; break;
                    case ConnectivityManager.TYPE_ETHERNET: transport = "Ethernet"; break;
                    case ConnectivityManager.TYPE_MOBILE: transport = "mobile"; break;
                    default: transport = "other";
                }
            }
            lines.add("Connected transport (not Internet test): " + transport);
        } catch (RuntimeException ignored) { lines.add("Network: unavailable"); }
        lines.add("Device uptime min: " + SystemClock.elapsedRealtime() / 60000);
        try { TubeSystemEngine.appendDiagnostics(context, lines); } catch (RuntimeException ignored) { lines.add("Runtime diagnostics unavailable"); }
        return lines;
    }
}
