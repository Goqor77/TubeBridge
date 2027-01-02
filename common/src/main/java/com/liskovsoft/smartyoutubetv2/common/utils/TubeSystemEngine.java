package com.liskovsoft.smartyoutubetv2.common.utils;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Debug;
import android.os.Process;
import android.os.SystemClock;
import android.net.TrafficStats;
import com.liskovsoft.smartyoutubetv2.common.prefs.AppPrefs;
import com.liskovsoft.smartyoutubetv2.common.prefs.TubePlaybackOptions;
import org.json.JSONObject;
import java.io.File;
import java.util.List;

/** Local-only runtime health, bounded cleanup and allowlisted per-profile backup. */
public final class TubeSystemEngine {
    private TubeSystemEngine() {}
    private static final String PREFIX="tube_system_";
    private static final String[] BACKUP={"resume_checkpoint","accelerated_seek","skip_silence","network_reconnect","adaptive_buffer","codec_fallback","next_metadata_preload","quality_fallback","retry_limit","prefer_drc","prefer_voice","sleep_fade","private_history","auto_release_check","auto_queue"};
    private static final java.util.List<String> DEFAULT_ON=java.util.Arrays.asList("resume_checkpoint","accelerated_seek","network_reconnect","adaptive_buffer","retry_limit","private_history","auto_release_check");
    private static final String[] OPTIONAL={"codec_fallback","next_metadata_preload","quality_fallback","prefer_drc","prefer_voice","skip_silence","auto_release_check"};
    private static long lastTime=-1,lastRx=-1,lastCpu=-1;
    private static SharedPreferences health(Context c){return c.getSharedPreferences("tube_runtime_health",Context.MODE_PRIVATE);}
    public static boolean safe(Context c){return TubeSystemPolicy.safe(System.currentTimeMillis(),health(c).getLong("safe_until",0));}
    public static boolean suppress(Context c,String option){if(!safe(c))return false;for(String key:OPTIONAL)if(key.equals(option))return true;return false;}
    public static void crash(Context c){try{SharedPreferences h=health(c);long now=System.currentTimeMillis();int count=TubeSystemPolicy.crashCount(now,h.getLong("last_crash",0),h.getInt("crashes",0));SharedPreferences.Editor e=h.edit().putLong("last_crash",now).putInt("crashes",count);if(count>=2)e.putLong("safe_until",now+TubeSystemPolicy.SAFE_DURATION);e.commit();}catch(RuntimeException ignored){}}
    public static void clearSafe(Context c){health(c).edit().remove("safe_until").remove("last_crash").remove("crashes").apply();}
    public static String get(Context c,String key){return AppPrefs.instance(c).getProfileData(PREFIX+key);}
    public static void put(Context c,String key,String value){AppPrefs.instance(c).setProfileData(PREFIX+key,value);}
    public static boolean flag(Context c,String key,boolean fallback){String v=get(c,key);return v==null||v.isEmpty()?fallback:"true".equals(v);}
    public static String requested(Context c){return TubeSystemPolicy.profile(get(c,"profile"));}
    public static String effective(Context c,boolean constrained){return TubeSystemPolicy.effective(requested(c),constrained,safe(c));}
    public static boolean remoteAllowed(Context c){return !safe(c)&&flag(c,"remote_allowed",true);}
    public static void startup(Context c){Context app=c.getApplicationContext();if(!flag(app,"storage_auto",true))return;new Thread(()->{try{if(TubeSystemPolicy.lowStorage(free(app)))cleanup(app);}catch(RuntimeException ignored){}},"TubeStorageGuard").start();}
    public static long free(Context c){return c.getCacheDir().getUsableSpace();}
    public static long cleanup(Context c){long bytes=0;File dir=new File(c.getCacheDir(),"tube_verified_updates");File[] files=dir.listFiles();if(files==null)return 0;long now=System.currentTimeMillis();for(File f:files){try{if(!f.getCanonicalFile().getParentFile().equals(dir.getCanonicalFile())||!f.isFile()||!TubeSystemPolicy.stale(now,f.lastModified(),f.getName()))continue;long size=f.length();if(f.delete())bytes+=size;}catch(java.io.IOException|RuntimeException ignored){}}return bytes;}
    public static synchronized boolean backup(Context c){try{JSONObject j=new JSONObject();for(String key:BACKUP){String v=AppPrefs.instance(c).getProfileData("tube_playback_"+key);j.put(key,"true".equals(v)||"false".equals(v)?v:Boolean.toString(DEFAULT_ON.contains(key)));}j.put("profile",requested(c));put(c,"backup",j.toString());put(c,"backup_time",Long.toString(System.currentTimeMillis()));return true;}catch(Exception e){return false;}}
    public static synchronized boolean restore(Context c){try{String raw=get(c,"backup");if(raw==null||raw.isEmpty()||raw.length()>4096)return false;JSONObject j=new JSONObject(raw);for(String key:BACKUP){String v=j.optString(key,"");if("true".equals(v)||"false".equals(v))AppPrefs.instance(c).setProfileData("tube_playback_"+key,v);}put(c,"profile",TubeSystemPolicy.profile(j.optString("profile")));return true;}catch(Exception e){return false;}}
    public static int repairPlayback(Context c){int repaired=0;for(String key:BACKUP){String raw=AppPrefs.instance(c).getProfileData("tube_playback_"+key);if(raw!=null&&!raw.isEmpty()&&!"true".equals(raw)&&!"false".equals(raw)){AppPrefs.instance(c).setProfileData("tube_playback_"+key,Boolean.toString(DEFAULT_ON.contains(key)));repaired++;}}String profile=get(c,"profile");if(profile!=null&&!profile.isEmpty()&&!profile.equals(TubeSystemPolicy.profile(profile))){put(c,"profile",TubeSystemPolicy.profile(profile));repaired++;}return repaired;}
    public static void autoBackup(Context c){if(flag(c,"auto_backup",false))backup(c);}
    private static String timing(long ms){return ms<0?"n/a":Long.toString(ms);}
    public static synchronized void appendDiagnostics(Context c,List<String> lines){
        lines.add("Device profile: "+requested(c)+" / "+effective(c,TubeMemoryGuard.constrained(c)));
        lines.add("Crash Guard safe mode: "+safe(c));
        lines.add("Recent recorded crashes: "+health(c).getInt("crashes",0));
        lines.add("App PSS MiB: "+Debug.getPss()/1024);
        lines.add("Format request ms: "+timing(TubeSpeedStats.lastFormat()));
        lines.add("Prepare to READY ms: "+timing(TubeSpeedStats.lastReady()));
        lines.add("Mean READY ms (up to 10, n="+TubeSpeedStats.samples()+"): "+timing(TubeSpeedStats.averageReady()));
        lines.add("Prepare to first frame ms: "+timing(TubeSpeedStats.lastFirstFrame()));
        lines.add("Free storage MiB: "+free(c)/TubeSystemPolicy.MIB);
        long now=SystemClock.elapsedRealtime(),rx=TrafficStats.getUidRxBytes(Process.myUid()),cpu=Process.getElapsedCpuTime();
        long rate=TubeSystemPolicy.rate(lastRx,rx,now-lastTime),cpuRate=TubeSystemPolicy.rate(lastCpu,cpu,now-lastTime);
        lines.add("App received KiB/s (since previous snapshot): "+(rate<0?"n/a":Long.toString(rate/1024)));
        lines.add("App CPU % of one core (since previous snapshot): "+(cpuRate<0?"n/a":Long.toString(cpuRate/10)));
        lastTime=now;lastRx=rx;lastCpu=cpu;
        try {
            android.net.ConnectivityManager cm=(android.net.ConnectivityManager)c.getSystemService(Context.CONNECTIVITY_SERVICE);
            if(cm!=null){lines.add("Metered network: "+cm.isActiveNetworkMetered());
                if(android.os.Build.VERSION.SDK_INT>=23){android.net.Network n=cm.getActiveNetwork();android.net.NetworkCapabilities caps=n==null?null:cm.getNetworkCapabilities(n);lines.add("OS-validated Internet: "+(caps!=null&&caps.hasCapability(android.net.NetworkCapabilities.NET_CAPABILITY_VALIDATED)));}}
        }catch(RuntimeException ignored){}
        lines.add("Local remote allowed: "+remoteAllowed(c));
        lines.add("Backup scope: TubeBridge playback options only");
    }
}
