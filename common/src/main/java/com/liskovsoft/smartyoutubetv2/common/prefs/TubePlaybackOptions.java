package com.liskovsoft.smartyoutubetv2.common.prefs;

import android.content.Context;

/** Optional playback behavior. Uses the existing profile preference mechanism. */
public final class TubePlaybackOptions {
    public static final String AUTO_QUEUE = "auto_queue";
    public static final String CHECKPOINT = "resume_checkpoint";
    public static final String ACCELERATED_SEEK = "accelerated_seek";
    public static final String SKIP_SILENCE = "skip_silence";
    public static final String RECONNECT = "network_reconnect";
    public static final String ADAPTIVE_BUFFER = "adaptive_buffer";
    public static final String CODEC_FALLBACK = "codec_fallback";
    public static final String PRELOAD = "next_metadata_preload";
    public static final String QUALITY_FALLBACK = "quality_fallback";
    public static final String RETRY_LIMIT = "retry_limit";
    public static final String PREFER_DRC = "prefer_drc";
    public static final String PREFER_VOICE = "prefer_voice";
    public static final String SLEEP_FADE = "sleep_fade";
    public static final String PRIVATE_HISTORY = "private_history";
    public static final String AUTO_RELEASE_CHECK = "auto_release_check";
    private TubePlaybackOptions() {}

    public static boolean enabled(Context context, String option, boolean defaultValue) {
        if (com.liskovsoft.smartyoutubetv2.common.utils.TubeSystemEngine.suppress(context, option)) return false;
        String value = AppPrefs.instance(context).getProfileData("tube_playback_" + option);
        return value == null || value.isEmpty() ? defaultValue : "true".equals(value);
    }

    public static void set(Context context, String option, boolean enabled) {
        AppPrefs.instance(context).setProfileData("tube_playback_" + option, Boolean.toString(enabled));
        com.liskovsoft.smartyoutubetv2.common.utils.TubeSystemEngine.autoBackup(context);
    }
}
