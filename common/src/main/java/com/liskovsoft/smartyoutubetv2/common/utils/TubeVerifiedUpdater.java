package com.liskovsoft.smartyoutubetv2.common.utils;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.pm.Signature;
import android.net.Uri;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import androidx.core.content.FileProvider;
import com.liskovsoft.sharedutils.helpers.MessageHelpers;
import com.liskovsoft.smartyoutubetv2.common.R;
import java.io.*;
import java.net.URL;
import java.security.MessageDigest;
import java.lang.ref.WeakReference;
import java.util.concurrent.atomic.AtomicBoolean;
import javax.net.ssl.HttpsURLConnection;

/** Explicit download only; no silent installation and no externally writable APK. */
public final class TubeVerifiedUpdater {
    private static final AtomicBoolean BUSY = new AtomicBoolean();
    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private TubeVerifiedUpdater() {}
    public static class UpdateProvider extends FileProvider {}

    public static void download(Activity activity, String tag, String version, String name, long expectedSize) {
        if (activity == null || activity.isFinishing() || activity.isDestroyed()) return;
        if (Build.VERSION.SDK_INT >= 26 && !activity.getPackageManager().canRequestPackageInstalls()) {
            MessageHelpers.showLongMessage(activity, R.string.tube_update_permission);
            try {activity.startActivity(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,Uri.parse("package:"+activity.getPackageName())));} catch(RuntimeException ignored) {}
            return;
        }
        if (!BUSY.compareAndSet(false, true)) return;
        Context app = activity.getApplicationContext();
        WeakReference<Activity> ref = new WeakReference<>(activity);
        MessageHelpers.showLongMessage(app, R.string.tube_update_downloading);
        new Thread(() -> {
            File file = null;
            boolean verified = false;
            try {
                if (!tag.equals(version) && !tag.equals("v" + version)) throw new IOException("tag");
                if (!name.equals(TubeUpdatePolicy.assetName(version,"universal")) && !name.equals(TubeUpdatePolicy.assetName(version,"arm64-v8a")) && !name.equals(TubeUpdatePolicy.assetName(version,"armeabi-v7a"))) throw new IOException("asset");
                if (expectedSize <= 0 || expectedSize > TubeUpdatePolicy.MAX_APK) throw new IOException("size");
                String root = "https://github.com/Goqor77/TubeBridge/releases/download/" + tag + "/";
                PackageManager pm = app.getPackageManager();
                PackageInfo installed = pm.getPackageInfo(app.getPackageName(), flags());
                String currentCert = signer(installed);
                String declaredCert = TubeUpdatePolicy.certificate(readText(root + "SIGNING.txt"));
                if (!currentCert.equals(declaredCert)) throw new SecurityException("release certificate");
                String expected = TubeUpdatePolicy.checksum(readText(root + "SHA256SUMS.txt"), name);
                File dir = new File(app.getCacheDir(), "tube_verified_updates");
                if (!dir.isDirectory() && !dir.mkdirs()) throw new IOException("cache");
                File[] old = dir.listFiles();
                if (old != null) for (File f : old) if (f.isFile() && System.currentTimeMillis() - f.lastModified() > 86400000L) f.delete();
                if (dir.getUsableSpace() < expectedSize + 16L * 1024 * 1024) throw new IOException("space");
                file = File.createTempFile("verified-", ".apk", dir);
                MessageDigest digest = MessageDigest.getInstance("SHA-256");
                HttpsURLConnection conn = connect(root + name);
                try (InputStream in = conn.getInputStream(); OutputStream out = new FileOutputStream(file)) {
                    byte[] buf = new byte[32768]; long count = 0; int n;
                    while ((n = in.read(buf)) != -1) {
                        count += n;
                        if (count > expectedSize) throw new IOException("size overflow");
                        digest.update(buf,0,n); out.write(buf,0,n);
                    }
                    if (count != expectedSize) throw new IOException("truncated");
                } finally { conn.disconnect(); }
                if (!expected.equals(TubeUpdatePolicy.hex(digest.digest()))) throw new SecurityException("checksum");
                PackageInfo candidate = pm.getPackageArchiveInfo(file.getAbsolutePath(), flags());
                if (candidate == null || !app.getPackageName().equals(candidate.packageName) || !version.equals(candidate.versionName) || versionCode(candidate) <= versionCode(installed) || !currentCert.equals(signer(candidate))) throw new SecurityException("APK identity");
                verified = true;
                final File ready = file;
                MAIN.post(() -> {
                    Activity a = ref.get();
                    if (a == null || a.isFinishing() || a.isDestroyed()) { ready.delete(); return; }
                    new AlertDialog.Builder(a).setTitle(R.string.tube_update_verified)
                            .setMessage(R.string.tube_update_verified_detail)
                            .setPositiveButton(R.string.install_update, (d,w) -> install(a, ready))
                            .setNegativeButton(android.R.string.cancel, (d,w) -> ready.delete())
                            .setOnCancelListener(d -> ready.delete()).show();
                });
            } catch (Exception e) {
                MAIN.post(() -> MessageHelpers.showLongMessage(app, R.string.tube_update_verification_failed));
            } finally {
                if (!verified && file != null) file.delete();
                BUSY.set(false);
            }
        }, "TubeVerifiedUpdate").start();
    }
    private static int flags() { return Build.VERSION.SDK_INT >= 28 ? PackageManager.GET_SIGNING_CERTIFICATES : PackageManager.GET_SIGNATURES; }
    private static long versionCode(PackageInfo p) { return Build.VERSION.SDK_INT >= 28 ? p.getLongVersionCode() : p.versionCode; }
    private static String signer(PackageInfo p) throws Exception {
        Signature[] s = Build.VERSION.SDK_INT >= 28 ? (p.signingInfo == null ? null : p.signingInfo.getApkContentsSigners()) : p.signatures;
        if (s == null || s.length != 1) throw new SecurityException("signer");
        return TubeUpdatePolicy.hex(MessageDigest.getInstance("SHA-256").digest(s[0].toByteArray()));
    }
    private static HttpsURLConnection connect(String address) throws IOException {
        URL url = new URL(address);
        for (int i = 0; i < 5; i++) {
            if (!TubeUpdatePolicy.allowed(url)) throw new IOException("redirect");
            HttpsURLConnection c = (HttpsURLConnection) url.openConnection();
            c.setInstanceFollowRedirects(false); c.setConnectTimeout(10000); c.setReadTimeout(15000);
            c.setRequestProperty("User-Agent", "TubeBridge-AndroidTV");
            try {
                int status = c.getResponseCode();
                if (status == 200) return c;
                String next = c.getHeaderField("Location");
                if ((status == 301 || status == 302 || status == 303 || status == 307 || status == 308) && next != null) { url = new URL(url,next); }
                else throw new IOException("HTTP " + status);
            } catch (IOException | RuntimeException e) { c.disconnect(); throw e; }
            c.disconnect();
        }
        throw new IOException("too many redirects");
    }
    private static String readText(String url) throws IOException {
        HttpsURLConnection c = connect(url);
        try (InputStream in = c.getInputStream(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            byte[] b = new byte[4096]; int n;
            while ((n = in.read(b)) != -1) { if (out.size()+n > 65536) throw new IOException("metadata size"); out.write(b,0,n); }
            return out.toString("UTF-8");
        } finally { c.disconnect(); }
    }
    private static void install(Activity a, File file) {
        try {
            if (Build.VERSION.SDK_INT >= 26 && !a.getPackageManager().canRequestPackageInstalls()) {
                MessageHelpers.showLongMessage(a, R.string.tube_update_permission);
                a.startActivity(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:" + a.getPackageName())));
                file.delete(); return;
            }
            Uri uri = FileProvider.getUriForFile(a, a.getPackageName() + ".tubeupdates", file);
            Intent i = new Intent(Intent.ACTION_VIEW).setDataAndType(uri,"application/vnd.android.package-archive").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            a.startActivity(i);
        } catch (RuntimeException e) { file.delete(); MessageHelpers.showLongMessage(a, R.string.tube_update_verification_failed); }
    }
}
