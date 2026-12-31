package com.liskovsoft.smartyoutubetv2.tv.ui.main;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;

/** Explicit phone launcher fallback; delegates authentication and startup to SplashActivity. */
public final class MobileModeLauncherActivity extends Activity {
    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getSharedPreferences("tube_device_mode", MODE_PRIVATE).edit().putBoolean("force_mobile", true).commit();
        Intent launch = new Intent(this, SplashActivity.class).setAction(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
        startActivity(launch);
        finish();
    }
}
