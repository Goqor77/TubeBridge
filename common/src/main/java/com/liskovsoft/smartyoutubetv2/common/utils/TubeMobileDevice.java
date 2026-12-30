package com.liskovsoft.smartyoutubetv2.common.utils;

import android.content.Context;
import android.content.pm.PackageManager;
import android.content.res.Configuration;

/** Do not infer a phone from resolution: many TVs run at 720p. */
public final class TubeMobileDevice {
    private TubeMobileDevice() {}
    public static boolean isPhone(Context context) {
        if (context == null || !"app.tubebridge.tv".equals(context.getPackageName())) return false;
        PackageManager pm = context.getPackageManager();
        int type = context.getResources().getConfiguration().uiMode & Configuration.UI_MODE_TYPE_MASK;
        return type != Configuration.UI_MODE_TYPE_TELEVISION
                && !pm.hasSystemFeature(PackageManager.FEATURE_LEANBACK)
                && !pm.hasSystemFeature(PackageManager.FEATURE_TELEVISION)
                && pm.hasSystemFeature(PackageManager.FEATURE_TOUCHSCREEN);
    }
}
