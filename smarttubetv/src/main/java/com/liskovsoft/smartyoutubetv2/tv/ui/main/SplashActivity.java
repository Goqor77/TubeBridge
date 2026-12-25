package com.liskovsoft.smartyoutubetv2.tv.ui.main;

import android.animation.ValueAnimator;
import android.content.Intent;
import android.os.Build;
import android.os.Bundle;
import android.view.KeyEvent;
import com.liskovsoft.smartyoutubetv2.common.app.presenters.SplashPresenter;
import com.liskovsoft.smartyoutubetv2.common.app.views.SplashView;
import com.liskovsoft.smartyoutubetv2.common.misc.MotherActivity;
import com.liskovsoft.smartyoutubetv2.common.prefs.MainUIData;
import com.liskovsoft.smartyoutubetv2.common.prefs.TubeIntroPreferences;
import com.liskovsoft.smartyoutubetv2.common.utils.IntentExtractor;

public class SplashActivity extends MotherActivity implements SplashView {
    private static boolean sLaunchSeen;
    private Intent mNewIntent;
    private SplashPresenter mPresenter;
    private TubeIntroView mIntro;
    private boolean mPending;
    private boolean mIntroStarted;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        mNewIntent = getIntent();
        mPresenter = SplashPresenter.instance(this);
        mPresenter.setView(this);
        boolean first = !sLaunchSeen;
        sLaunchSeen = true;
        if (first && savedInstanceState == null && isLauncherIntent(mNewIntent)
                && TubeIntroPreferences.isEnabled(this) && !MainUIData.instance(this).isLiteMode()
                && (Build.VERSION.SDK_INT < 26 || ValueAnimator.areAnimatorsEnabled())) {
            mPending = true;
            mIntro = new TubeIntroView(this);
            setContentView(mIntro);
        } else {
            mPresenter.onViewInitialized();
        }
    }

    private static boolean isLauncherIntent(Intent intent) {
        return intent != null && Intent.ACTION_MAIN.equals(intent.getAction())
                && intent.getData() == null && !IntentExtractor.isRestartIntent(intent)
                && (intent.hasCategory(Intent.CATEGORY_LAUNCHER)
                    || intent.hasCategory(Intent.CATEGORY_LEANBACK_LAUNCHER));
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (!mPending) return;
        if (mIntroStarted) {
            completeIntro(); // return from Home/another activity without replaying
        } else {
            mIntroStarted = true;
            mIntro.start(this::completeIntro);
            mIntro.postDelayed(() -> {
                if (mPending && !isFinishing() && !isDestroyed() && hasWindowFocus()) {
                    try { mPresenter.prepareDuringIntro(); } catch (RuntimeException ignored) { /* normal launch remains */ }
                }
            }, 450);
        }
    }

    @Override
    protected void onPause() {
        if (mPending && mIntro != null) mIntro.stop();
        super.onPause();
    }

    private void completeIntro() {
        if (!mPending || isFinishing() || isDestroyed()) return;
        mPending = false;
        if (mIntro != null) {
            mIntro.stop();
            mIntro.setProgress(1f);
        }
        mPresenter.onViewInitialized();
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        mNewIntent = intent;
        // Do not delay a new external playback/search intent behind the intro.
        if (mPending) completeIntro();
        else mPresenter.onViewInitialized();
    }

    @Override
    public boolean dispatchKeyEvent(KeyEvent event) {
        if (mPending && event != null && (event.getKeyCode() == KeyEvent.KEYCODE_DPAD_CENTER
                || event.getKeyCode() == KeyEvent.KEYCODE_ENTER)) {
            if (event.getAction() == KeyEvent.ACTION_UP) completeIntro();
            return true;
        }
        return super.dispatchKeyEvent(event);
    }

    @Override
    protected void onDestroy() {
        mPending = false;
        if (mIntro != null) mIntro.stop();
        super.onDestroy();
        if (mPresenter != null) mPresenter.onViewDestroyed();
    }

    @Override
    public Intent getNewIntent() { return mNewIntent; }

    @Override
    public void finishView() {
        try { finish(); }
        catch (NullPointerException e) { e.printStackTrace(); }
    }
}
