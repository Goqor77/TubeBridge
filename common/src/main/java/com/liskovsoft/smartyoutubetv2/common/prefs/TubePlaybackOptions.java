package com.liskovsoft.smartyoutubetv2.common.prefs;

import android.content.Context;

/** Optional playback behavior. Uses the existing profile preference mechanism. */
public final class TubePlaybackOptions {
    public static final String CHECKPOINT = "resume_checkpoint";
    public static final String ACCELERATED_SEEK = "accelerated_seek";
    public static final String SKIP_SILENCE = "skip_silence";
    public static final String RECONNECT = "network_reconnect";
    private TubePlaybackOptions() {}

    public static boolean enabled(Context context, String option, boolean defaultValue) {
        String value = AppPrefs.instance(context).getProfileData("tube_playback_" + option);
        return value == null || value.isEmpty() ? defaultValue : "true".equals(value);
    }

    public static void set(Context context, String option, boolean enabled) {
        AppPrefs.instance(context).setProfileData("tube_playback_" + option, Boolean.toString(enabled));
    }
}
