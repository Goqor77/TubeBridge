package com.liskovsoft.smartyoutubetv2.common.utils;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Handler;
import android.os.Build;
import android.os.Looper;
import com.liskovsoft.sharedutils.helpers.AppInfoHelpers;
import com.liskovsoft.sharedutils.helpers.MessageHelpers;
import com.liskovsoft.smartyoutubetv2.common.R;
import org.json.JSONArray;
import org.json.JSONObject;
import javax.net.ssl.HttpsURLConnection;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.lang.ref.WeakReference;
import java.net.URL;
import java.util.concurrent.atomic.AtomicBoolean;

/** Public release check; downloading requires explicit confirmation. */
public final class TubeReleaseChecker {
    public static final String RELEASES = "https://github.com/Goqor77/TubeBridge/releases";
    private static final String API = "https://api.github.com/repos/Goqor77/TubeBridge/releases/latest";
    private static final AtomicBoolean RUNNING = new AtomicBoolean();
    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private TubeReleaseChecker() {}

    public static void check(Context context) { check(context, false); }

    public static void checkOnLaunch(Context context) {
        if (context == null || !com.liskovsoft.smartyoutubetv2.common.prefs.TubePlaybackOptions.enabled(context,
                com.liskovsoft.smartyoutubetv2.common.prefs.TubePlaybackOptions.AUTO_RELEASE_CHECK, true)) return;
        android.content.SharedPreferences prefs = context.getSharedPreferences("tube_release_schedule", Context.MODE_PRIVATE);
        long now = System.currentTimeMillis(), last = prefs.getLong("last_attempt", 0);
        if (now >= last && now - last < 86400000L) return;
        prefs.edit().putLong("last_attempt", now).apply();
        check(context, true);
    }

    private static void check(Context context, boolean quiet) {
        if (context == null || !RUNNING.compareAndSet(false, true)) return;
        Context app = context.getApplicationContext();
        WeakReference<Activity> activity = new WeakReference<>(context instanceof Activity ? (Activity) context : null);
        String current = AppInfoHelpers.getAppVersionName(context);
        if (!quiet) MessageHelpers.showMessage(context, R.string.tube_update_checking);
        new Thread(() -> {
            String newer = null;
            String chosenName = null, chosenTag = null;
            long chosenSize = 0;
            String notes = "";
            int status = R.string.tube_update_failed;
            HttpsURLConnection conn = null;
            try {
                conn = (HttpsURLConnection) new URL(API).openConnection();
                conn.setInstanceFollowRedirects(false);
                conn.setConnectTimeout(8000);
                conn.setReadTimeout(8000);
                conn.setRequestProperty("Accept", "application/vnd.github+json");
                conn.setRequestProperty("User-Agent", "TubeBridge-AndroidTV");
                int code = conn.getResponseCode();
                if (code == 404) {
                    status = R.string.tube_update_no_release;
                } else if (code == 200) {
                    byte[] buffer = new byte[4096];
                    ByteArrayOutputStream body = new ByteArrayOutputStream();
                    try (InputStream in = conn.getInputStream()) {
                        int read;
                        while ((read = in.read(buffer)) != -1) {
                            if (body.size() + read > 262144) throw new IllegalStateException("Response too large");
                            body.write(buffer, 0, read);
                        }
                    }
                    JSONObject release = new JSONObject(body.toString("UTF-8"));
                    String tag = release.getString("tag_name");
                    if (release.getBoolean("draft") || release.getBoolean("prerelease")) {
                        status = R.string.tube_update_no_release;
                    } else if (TubeReleaseVersion.compare(tag, current) <= 0) {
                        status = R.string.update_not_found;
                    } else {
                        String version = tag.startsWith("v") ? tag.substring(1) : tag;
                        JSONArray assets = release.getJSONArray("assets");
                        String preferredAbi = "universal";
                        if (Build.VERSION.SDK_INT >= 21 && Build.SUPPORTED_ABIS.length > 0) {
                            String abi = Build.SUPPORTED_ABIS[0];
                            if ("arm64-v8a".equals(abi) || "armeabi-v7a".equals(abi)) preferredAbi = abi;
                        }
                        String preferred = TubeUpdatePolicy.assetName(version, preferredAbi);
                        String universal = TubeUpdatePolicy.assetName(version, "universal");
                        long preferredSize = 0, universalSize = 0;
                        boolean checksum = false, signing = false;
                        for (int i = 0; i < assets.length(); i++) {
                            JSONObject asset = assets.getJSONObject(i);
                            long size = asset.optLong("size", 0);
                            if (size <= 0) continue;
                            String name = asset.optString("name");
                            if (size <= TubeUpdatePolicy.MAX_APK) {
                                if (preferred.equals(name)) preferredSize = size;
                                if (universal.equals(name)) universalSize = size;
                            }
                            checksum |= "SHA256SUMS.txt".equals(name) && size <= 65536;
                            signing |= "SIGNING.txt".equals(name) && size <= 65536;
                        }
                        if ((preferredSize > 0 || universalSize > 0) && checksum && signing) {
                            newer = version; chosenTag = tag;
                            notes = release.optString("body", "");
                            if (notes.length() > 3000) notes = notes.substring(0, 3000) + "…";
                            chosenName = preferredSize > 0 ? preferred : universal;
                            chosenSize = preferredSize > 0 ? preferredSize : universalSize;
                        } else status = R.string.tube_update_incomplete;
                    }
                }
            } catch (Exception ignored) {
                status = R.string.tube_update_failed;
            } finally {
                if (conn != null) conn.disconnect();
                RUNNING.set(false);
            }
            final String version = newer;
            final String tag = chosenTag, assetName = chosenName;
            final long assetSize = chosenSize;
            final int message = status;
            final String changelog = notes;
            MAIN.post(() -> {
                Activity a = activity.get();
                if (version == null) {
                    if (!quiet) MessageHelpers.showLongMessage(app, message);
                } else if (a != null && !a.isFinishing() && !a.isDestroyed()) {
                    new AlertDialog.Builder(a)
                            .setTitle(app.getString(R.string.tube_update_available, version))
                            .setMessage(app.getString(R.string.tube_update_download_detail, assetName) +
                                    (changelog.trim().isEmpty() ? "" : "\n\n" + changelog))
                            .setPositiveButton(R.string.tube_update_download, (dialog, which) -> TubeVerifiedUpdater.download(a, tag, version, assetName, assetSize))
                            .setNeutralButton(R.string.tube_update_open, (dialog, which) -> openReleases(a))
                            .setNegativeButton(android.R.string.cancel, null).show();
                } else {
                    MessageHelpers.showLongMessage(app, app.getString(R.string.tube_update_available, version) + "\n" + RELEASES);
                }
            });
        }, "TubeReleaseCheck").start();
    }

    public static void openReleases(Context context) {
        try {
            Intent intent = new Intent(Intent.ACTION_VIEW, Uri.parse(RELEASES));
            if (!(context instanceof Activity)) intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            context.startActivity(intent);
        } catch (RuntimeException e) {
            MessageHelpers.showLongMessage(context, RELEASES);
        }
    }
}
