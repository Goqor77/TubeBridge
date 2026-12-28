package com.liskovsoft.smartyoutubetv2.common.utils;

/** Pure policies; no Android dependencies. */
public final class TubeSystemPolicy {
    private TubeSystemPolicy() {}
    public static final long MIB=1048576L, CRASH_WINDOW=120000L, SAFE_DURATION=1800000L;
    public static boolean safe(long now,long until) { return until>now && until-now<=SAFE_DURATION; }
    public static int crashCount(long now,long previous,int count) { return previous>0 && now>=previous && now-previous<=CRASH_WINDOW ? Math.min(2,Math.max(0,count)+1) : 1; }
    public static String profile(String value) { return "lite".equals(value)||"balanced".equals(value)||"performance".equals(value)?value:"auto"; }
    public static String effective(String requested, boolean constrained, boolean safe) {
        if(constrained||safe||"lite".equals(requested))return "lite";
        return "performance".equals(requested)?"performance":"balanced";
    }
    public static int bufferMs(String effective) { return "lite".equals(effective)?15000:"performance".equals(effective)?45000:30000; }
    public static boolean stale(long now,long modified,String name) { return name!=null && name.startsWith("verified-") && name.endsWith(".apk") && modified>0 && now>=modified && now-modified>=172800000L; }
    public static boolean lowStorage(long free) { return free>=0 && free<256*MIB; }
    public static long rate(long previous,long current,long millis) { return previous<0||current<previous||millis<1000?-1:(long)((current-previous)*1000.0/millis); }
    public static long seek(long duration,int percent) { return duration<=0||percent<0||percent>100?-1:(long)(duration*(percent/100.0)); }
    public static boolean speed(float value) { return value==0.75f||value==1f||value==1.25f||value==1.5f||value==2f; }
}
