package com.liskovsoft.smartyoutubetv2.common.utils;

import android.app.UiModeManager;
import android.content.Context;
import android.content.pm.PackageManager;
import android.content.res.Configuration;
import android.util.Log;

/** Detect a touch device even when its firmware advertises optional Leanback support. */
public final class TubeMobileDevice {
    private static Boolean lastReported;
    private TubeMobileDevice() {}

    public static boolean isPhone(Context context) {
        if (context == null || !"app.tubebridge.tv".equals(context.getPackageName())) return false;
        if (context.getSharedPreferences("tube_device_mode", Context.MODE_PRIVATE).getBoolean("force_mobile", false)) return true;
        PackageManager pm = context.getPackageManager();
        Configuration cfg = context.getResources().getConfiguration();
        UiModeManager manager = (UiModeManager) context.getSystemService(Context.UI_MODE_SERVICE);
        boolean tvMode = (cfg.uiMode & Configuration.UI_MODE_TYPE_MASK) == Configuration.UI_MODE_TYPE_TELEVISION
                || (manager != null && manager.getCurrentModeType() == Configuration.UI_MODE_TYPE_TELEVISION);
        boolean touch = pm.hasSystemFeature(PackageManager.FEATURE_TOUCHSCREEN)
                || pm.hasSystemFeature(PackageManager.FEATURE_TOUCHSCREEN_MULTITOUCH);
        boolean phone = pm.hasSystemFeature(PackageManager.FEATURE_TELEPHONY);
        boolean portrait = pm.hasSystemFeature(PackageManager.FEATURE_SCREEN_PORTRAIT)
                || cfg.orientation == Configuration.ORIENTATION_PORTRAIT;
        boolean tv = pm.hasSystemFeature(PackageManager.FEATURE_TELEVISION);
        boolean leanbackOnly = pm.hasSystemFeature("android.software.leanback_only");
        boolean mobile = TubeMobileDevicePolicy.isPhone(touch, phone, portrait, cfg.smallestScreenWidthDp,
                tvMode, tv, leanbackOnly);
        if (lastReported == null || lastReported != mobile) {
            lastReported = mobile;
            Log.i("TubeMobile", "device=" + (mobile ? "MOBILE" : "TV") + " touch=" + touch
                    + " telephony=" + phone + " portrait=" + portrait + " smallestDp=" + cfg.smallestScreenWidthDp
                    + " tvMode=" + tvMode + " television=" + tv + " leanbackOnly=" + leanbackOnly
                    + " leanback=" + pm.hasSystemFeature(PackageManager.FEATURE_LEANBACK));
        }
        return mobile;
    }
}
