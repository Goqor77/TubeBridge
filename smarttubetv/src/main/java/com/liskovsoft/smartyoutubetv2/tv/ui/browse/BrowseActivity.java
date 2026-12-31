package com.liskovsoft.smartyoutubetv2.tv.ui.browse;

import android.os.Bundle;
import android.view.WindowManager;
import com.liskovsoft.smartyoutubetv2.common.utils.TubeMobileDevice;

import com.liskovsoft.sharedutils.helpers.MessageHelpers;
import com.liskovsoft.smartyoutubetv2.common.prefs.MainUIData;
import com.liskovsoft.smartyoutubetv2.tv.R;
import com.liskovsoft.smartyoutubetv2.tv.ui.common.LeanbackActivity;

public class BrowseActivity extends LeanbackActivity {
    private static final String TAG = BrowseActivity.class.getSimpleName();

    private MobileBrowseView mMobile;

    @Override
    public void onCreate(Bundle savedInstanceState) {
        boolean mobile = TubeMobileDevice.isPhone(this);
        super.onCreate(mobile ? null : savedInstanceState);
        android.util.Log.i("TubeMobile", "BrowseActivity layout=" + (mobile ? "MOBILE" : "TV"));
        if (mobile) {
            mMobile = new MobileBrowseView(this);
            setContentView(mMobile);
            mMobile.initialize();
            return;
        }
        try {
            setContentView(R.layout.fragment_main);
        } catch (NoClassDefFoundError e) {
            // Failed resolution of: Landroidx/lifecycle/ViewTreeLifecycleOwner;
            MessageHelpers.showMessage(this, e.getMessage());
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        if ((mMobile != null) != TubeMobileDevice.isPhone(this)) {
            recreate();
            return;
        }
        if (mMobile != null) {
            getWindow().clearFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN);
            getWindow().getDecorView().setSystemUiVisibility(0);
            getWindow().setStatusBarColor(android.graphics.Color.BLACK);
            getWindow().setNavigationBarColor(android.graphics.Color.BLACK);
            mMobile.resume();
        }
    }

    @Override
    protected void onPause() {
        if (mMobile != null) mMobile.pause();
        super.onPause();
    }

    @Override
    protected void onDestroy() {
        if (mMobile != null) mMobile.destroy();
        super.onDestroy();
    }

    @Override
    public void onBackPressed() {
        if (mMobile != null && mMobile.back()) return;
        super.onBackPressed();
    }

    @Override
    protected void initTheme() {
        int browseThemeResId = MainUIData.instance(this).getColorScheme().browseThemeResId;
        if (browseThemeResId > 0) {
            setTheme(browseThemeResId);
        }
    }
}
