package com.liskovsoft.smartyoutubetv2.common.utils;

/** Strict numeric release tags, without prerelease suffixes. */
public final class TubeReleaseVersion {
    private TubeReleaseVersion() {}

    public static int[] parse(String text) {
        if (text == null || !text.matches("v?(0|[1-9][0-9]{0,5})\\.(0|[1-9][0-9]{0,5})\\.(0|[1-9][0-9]{0,5})")) {
            throw new IllegalArgumentException("Invalid release version");
        }
        String[] parts = (text.startsWith("v") ? text.substring(1) : text).split("\\.");
        return new int[] {Integer.parseInt(parts[0]), Integer.parseInt(parts[1]), Integer.parseInt(parts[2])};
    }

    public static int compare(String left, String right) {
        int[] a = parse(left), b = parse(right);
        for (int i = 0; i < 3; i++) {
            if (a[i] != b[i]) return a[i] < b[i] ? -1 : 1;
        }
        return 0;
    }
}
