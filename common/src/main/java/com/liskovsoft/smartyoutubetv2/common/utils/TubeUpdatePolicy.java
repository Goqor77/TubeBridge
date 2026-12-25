package com.liskovsoft.smartyoutubetv2.common.utils;

import java.net.URL;
import java.util.Locale;

/** Strict release metadata policy, independent of Android. */
public final class TubeUpdatePolicy {
    private TubeUpdatePolicy() {}
    public static final long MAX_APK = 160L * 1024 * 1024;
    public static String assetName(String version, String abi) {
        if (!version.matches("(0|[1-9][0-9]{0,5})\\.(0|[1-9][0-9]{0,5})\\.(0|[1-9][0-9]{0,5})")) throw new IllegalArgumentException("version");
        if (!"arm64-v8a".equals(abi) && !"armeabi-v7a".equals(abi) && !"universal".equals(abi)) throw new IllegalArgumentException("abi");
        return "TubeBridge-" + version + "-" + abi + ".apk";
    }
    public static boolean allowed(URL url) {
        if (!"https".equals(url.getProtocol()) || url.getUserInfo() != null || (url.getPort() != -1 && url.getPort() != 443)) return false;
        String host = url.getHost().toLowerCase(Locale.ROOT);
        if ("github.com".equals(host)) return url.getPath().startsWith("/Goqor77/TubeBridge/releases/download/");
        return "release-assets.githubusercontent.com".equals(host) || "objects.githubusercontent.com".equals(host);
    }
    public static String checksum(String text, String name) {
        String found = null;
        for (String line : text.split("\\r?\\n")) {
            if (!line.matches("[0-9a-fA-F]{64} [ *][^\\r\\n]+")) continue;
            if (!name.equals(line.substring(66))) continue;
            if (found != null) throw new IllegalArgumentException("duplicate checksum");
            found = line.substring(0,64).toLowerCase(Locale.ROOT);
        }
        if (found == null) throw new IllegalArgumentException("missing checksum");
        return found;
    }
    public static String certificate(String text) {
        boolean persistent = false;
        String cert = null;
        for (String line : text.split("\\r?\\n")) {
            if (line.startsWith("Signing mode:")) {
                if (persistent || !"Signing mode: persistent".equals(line)) throw new IllegalArgumentException("signing mode");
                persistent = true;
            }
            if (line.startsWith("Certificate SHA-256:")) {
                if (cert != null || !line.matches("Certificate SHA-256: [0-9a-fA-F]{64}")) throw new IllegalArgumentException("certificate");
                cert = line.substring("Certificate SHA-256: ".length()).toLowerCase(Locale.ROOT);
            }
        }
        if (!persistent || cert == null) throw new IllegalArgumentException("not persistent");
        return cert;
    }
    public static String hex(byte[] bytes) {
        StringBuilder s = new StringBuilder(bytes.length * 2);
        for (byte b : bytes) { int v = b & 255; s.append(Character.forDigit(v >>> 4,16)).append(Character.forDigit(v & 15,16)); }
        return s.toString();
    }
}
