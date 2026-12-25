package com.liskovsoft.smartyoutubetv2.common.misc;

import android.app.Notification;
import android.app.Service;
import android.content.Context;
import android.content.BroadcastReceiver;
import android.content.IntentFilter;
import android.net.ConnectivityManager;
import android.net.NetworkInfo;
import android.os.Handler;
import android.os.Looper;
import android.content.Intent;
import android.os.IBinder;

import androidx.annotation.Nullable;

import com.liskovsoft.sharedutils.helpers.AppInfoHelpers;
import com.liskovsoft.sharedutils.helpers.Helpers;
import com.liskovsoft.sharedutils.mylogger.Log;
import com.liskovsoft.smartyoutubetv2.common.R;
import com.liskovsoft.smartyoutubetv2.common.app.presenters.PlaybackPresenter;
import com.liskovsoft.smartyoutubetv2.common.app.views.ViewManager;
import com.liskovsoft.smartyoutubetv2.common.prefs.RemoteControlData;
import com.liskovsoft.smartyoutubetv2.common.utils.Utils;
import com.liskovsoft.youtubeapi.service.YouTubeServiceManager;

public class RemoteControlService extends Service {
    private static final String TAG = RemoteControlService.class.getSimpleName();
    private static final int NOTIFICATION_ID = RemoteControlService.class.hashCode();

    private final Handler mNetworkHandler = new Handler(Looper.getMainLooper());
    private String mNetworkIdentity;
    private boolean mReceiverRegistered;
    private final Runnable mNetworkChanged = () -> {
        String identity = networkIdentity();
        if (identity.equals(mNetworkIdentity)) return;
        mNetworkIdentity = identity;
        DialServer.startStop(false, null);
        if (!identity.isEmpty()) updateDialServer();
    };
    private final BroadcastReceiver mNetworkReceiver = new BroadcastReceiver() {
        @Override public void onReceive(Context context, Intent intent) {
            mNetworkHandler.removeCallbacks(mNetworkChanged);
            mNetworkHandler.postDelayed(mNetworkChanged, 2000);
        }
    };
    @SuppressWarnings("deprecation")
    private String networkIdentity() {
        try {
            ConnectivityManager cm = (ConnectivityManager)getSystemService(CONNECTIVITY_SERVICE);
            if (cm == null) return "unknown";
            NetworkInfo n = cm.getActiveNetworkInfo();
            if (n == null || !n.isConnected()) return "";
            if (android.os.Build.VERSION.SDK_INT >= 23) {
                android.net.Network network = cm.getActiveNetwork();
                android.net.LinkProperties lp = network == null ? null : cm.getLinkProperties(network);
                return n.getType() + ":" + network + ":" + (lp == null ? "" : lp.getLinkAddresses().toString());
            }
            return String.valueOf(n.getType());
        } catch (RuntimeException ignored) { return "unknown"; }
    }

    @Nullable
    @Override
    public IBinder onBind(Intent intent) {
        Log.d(TAG, "onBind: %s", Helpers.toString(intent));

        return null;
    }

    @Override
    public void onCreate() {
        super.onCreate();
        mNetworkIdentity = networkIdentity();
        try {
            registerReceiver(mNetworkReceiver, new IntentFilter(ConnectivityManager.CONNECTIVITY_ACTION));
            mReceiverRegistered = true;
        } catch (RuntimeException ignored) {}

        // https://stackoverflow.com/questions/46445265/android-8-0-java-lang-illegalstateexception-not-allowed-to-start-service-inten
        // NOTE: it's impossible to hide notification on Android 9 and above
        // https://stackoverflow.com/questions/10962418/how-to-startforeground-without-showing-notification
        try {
            startForeground(NOTIFICATION_ID, createNotification());
        } catch (Exception e) {
            // NullPointerException: Attempt to read from field 'int com.android.server.am.UidRecord.curProcState' on a null object reference
            // ForegroundServiceStartNotAllowedException: Service.startForeground() not allowed due to mAllowStartForeground false (Android 14)
            e.printStackTrace();
        }
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        Log.d(TAG, "onStartCommand: %s", Helpers.toString(intent));

        PlaybackPresenter.instance(getApplicationContext()); // init RemoteControlListener
        StreamReminderService.instance(getApplicationContext()).startStop(); // init reminder service
        updateDialServer();

        return START_STICKY;
    }

    @Override
    public void onDestroy() {
        mNetworkHandler.removeCallbacks(mNetworkChanged);
        if (mReceiverRegistered) unregisterReceiver(mNetworkReceiver);
        DialServer.startStop(false, null);
        super.onDestroy();
    }

    /**
     * DIAL makes the device show up in the cast dialog of YouTube apps on the same network.
     */
    private void updateDialServer() {
        Context context = getApplicationContext();
        RemoteControlData data = RemoteControlData.instance(context);
        DialServer.startStop(data.isDialEnabled(), () -> new DialServer(
                context,
                data.getDialUdn(),
                String.format("%s (%s)", Helpers.getUserDeviceName(context), AppInfoHelpers.getAppLabel(context)),
                YouTubeServiceManager.instance().getRemoteControlService(),
                () -> ViewManager.instance(context).moveAppToForeground()));
    }

    private Notification createNotification() {
        String remoteControl = getString(R.string.settings_remote_control);
        String serviceStarted = getString(R.string.background_service_started);

        return Utils.createNotification(
                getApplicationContext(),
                getApplicationInfo().icon,
                String.format("%s: %s", remoteControl, serviceStarted),
                ViewManager.instance(getApplicationContext()).getRootActivity());
    }
}
