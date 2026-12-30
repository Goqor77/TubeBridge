package com.liskovsoft.smartyoutubetv2.common.utils;
public final class TubeRemoteSettingsPolicy {
    private TubeRemoteSettingsPolicy() {}
    private static final String[] KEYS={"resume_checkpoint","accelerated_seek","network_reconnect","adaptive_buffer","retry_limit","quality_fallback","codec_fallback","next_metadata_preload","prefer_drc","prefer_voice","sleep_fade","auto_queue","auto_release_check"};
    public static String[] keys(){return KEYS.clone();}
    public static boolean defaultOn(String k){return "auto_release_check".equals(k)||"resume_checkpoint".equals(k)||"accelerated_seek".equals(k)||"network_reconnect".equals(k)||"adaptive_buffer".equals(k)||"retry_limit".equals(k);}
    public static boolean allowed(String k,String v){if("seek".equals(k))return "5".equals(v)||"10".equals(v);for(String key:KEYS)if(key.equals(k))return "true".equals(v)||"false".equals(v);return false;}
}
