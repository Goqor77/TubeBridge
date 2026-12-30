package com.liskovsoft.smartyoutubetv2.common.utils;
import android.content.Context;
import org.json.JSONObject;
import com.liskovsoft.smartyoutubetv2.common.prefs.PlayerData;
import com.liskovsoft.smartyoutubetv2.common.prefs.TubePlaybackOptions;
import com.liskovsoft.smartyoutubetv2.common.prefs.AppPrefs;
/** Explicitly allowlisted settings only; called on the UI thread after remote authorization. */
public final class TubeRemoteSettings {
    private TubeRemoteSettings() {}
    public static String snapshot(Context c){try{JSONObject j=new JSONObject();j.put("seek",PlayerData.instance(c).getSeekIncrementMs()==5000?5:10);for(String k:TubeRemoteSettingsPolicy.keys()){String raw=AppPrefs.instance(c).getProfileData("tube_playback_"+k);j.put(k,raw==null||raw.isEmpty()?TubeRemoteSettingsPolicy.defaultOn(k):"true".equals(raw));}j.put("safe",TubeSystemEngine.safe(c));return j.toString();}catch(Exception e){return null;}}
    public static boolean apply(Context c,String command){String[] parts=command.split(":",-1);if(parts.length!=3||!"setting".equals(parts[0])||!TubeRemoteSettingsPolicy.allowed(parts[1],parts[2]))return false;if("seek".equals(parts[1]))PlayerData.instance(c).setSeekIncrementMs(Integer.parseInt(parts[2])*1000);else TubePlaybackOptions.set(c,parts[1],"true".equals(parts[2]));return true;}
}
