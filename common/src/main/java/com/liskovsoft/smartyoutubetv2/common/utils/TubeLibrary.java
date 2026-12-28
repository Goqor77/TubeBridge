package com.liskovsoft.smartyoutubetv2.common.utils;

import android.content.Context;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.Playlist;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.Video;
import com.liskovsoft.smartyoutubetv2.common.app.models.playback.controllers.VideoStateController;
import com.liskovsoft.smartyoutubetv2.common.app.presenters.PlaybackPresenter;
import com.liskovsoft.smartyoutubetv2.common.app.views.PlaybackView;
import com.liskovsoft.smartyoutubetv2.common.prefs.AppPrefs;
import com.liskovsoft.smartyoutubetv2.common.prefs.GeneralData;
import org.json.JSONArray;
import org.json.JSONObject;
import java.util.ArrayList;
import java.util.List;

/** Explicit local, profile-scoped library. Does not transmit titles or history. Main-thread callers only. */
public final class TubeLibrary {
    private static final String MARKS="tube_bookmarks_v1", QUEUE="tube_queue_v1";
    private TubeLibrary() {}
    public static boolean permitted(Context c) {
        VideoStateController state=PlaybackPresenter.instance(c).getController(VideoStateController.class);
        return !GeneralData.instance(c).isChildModeEnabled() && (state==null || !state.isTubeIncognitoSession());
    }
    public static JSONArray read(Context c,boolean marks) {
        if(!permitted(c))return new JSONArray();
        try { String raw=AppPrefs.instance(c).getProfileData(marks?MARKS:QUEUE);
            if(raw!=null&&raw.length()<=65536)return new JSONArray(raw);
        } catch(Exception ignored) {} return new JSONArray();
    }
    private static void write(Context c,boolean marks,JSONArray rows) {
        AppPrefs.instance(c).setProfileData(marks?MARKS:QUEUE,rows.toString());
    }
    public static void clear(Context c,boolean marks) { if(permitted(c))write(c,marks,new JSONArray()); }
    private static JSONObject row(Video v,long pos) throws Exception {
        JSONObject o=new JSONObject();o.put("id",v.videoId);o.put("pos",Math.max(0,pos));
        String title=v.getTitle();o.put("title",title==null?v.videoId:title.substring(0,Math.min(160,title.length())));return o;
    }
    public static boolean mark(Context c) {
        if(!permitted(c))return false;
        PlaybackView p=PlaybackPresenter.instance(c).getPlayer();
        if(p==null||p.isEmbed()||!p.isEngineInitialized()||p.getDurationMs()<=0)return false;
        Video v=p.getVideo();if(v==null||v.isLive||!TubeRuntimePolicy.videoId(v.videoId))return false;
        try {JSONArray old=read(c,true),next=new JSONArray();long pos=Math.max(0,Math.min(p.getPositionMs(),p.getDurationMs()));
            next.put(row(v,pos));for(int i=0;i<old.length()&&next.length()<50;i++){JSONObject x=old.optJSONObject(i);if(x!=null&&!(v.videoId.equals(x.optString("id"))&&Math.abs(pos-x.optLong("pos"))<1000))next.put(x);}
            write(c,true,next);return true;
        }catch(Exception e){return false;}
    }
    public static boolean saveQueue(Context c) {
        if(!permitted(c))return false;
        try {Playlist list=Playlist.instance();JSONArray out=new JSONArray();Video current=list.getCurrent();
            if(current!=null&&TubeRuntimePolicy.videoId(current.videoId)&&!current.isLive){PlaybackView p=PlaybackPresenter.instance(c).getPlayer();long pos=p!=null&&p.getVideo()!=null&&current.videoId.equals(p.getVideo().videoId)?p.getPositionMs():0;out.put(row(current,pos));}
            List<Video> after=list.getAllAfterCurrent();if(after!=null)for(Video v:after){if(out.length()>=50)break;if(v!=null&&TubeRuntimePolicy.videoId(v.videoId)&&!v.isLive)out.put(row(v,0));}
            if(out.length()==0)return false;write(c,false,out);return true;
        }catch(Exception e){return false;}
    }
    public static boolean openMark(Context c,JSONObject x) {
        if(x==null||!permitted(c)||!TubeRuntimePolicy.videoId(x.optString("id")))return false;
        PlaybackPresenter.instance(c).openVideo(x.optString("id"),false,Math.max(0,x.optLong("pos")),false);return true;
    }
    public static boolean restoreQueue(Context c) {
        if(!permitted(c))return false;
        JSONArray a=read(c,false);List<Video> videos=new ArrayList<>();
        for(int i=0;i<a.length()&&videos.size()<50;i++){JSONObject x=a.optJSONObject(i);if(x==null||!TubeRuntimePolicy.videoId(x.optString("id")))continue;Video v=Video.from(x.optString("id"));v.title=x.optString("title",v.videoId);v.pendingPosMs=Math.max(0,x.optLong("pos"));if(!videos.contains(v))videos.add(v);}
        if(videos.isEmpty())return false;Playlist list=Playlist.instance();list.clear();list.addAll(videos);Video first=videos.get(0);list.setCurrent(first);first.fromQueue=true;PlaybackPresenter.instance(c).openVideo(first);return true;
    }
    public static boolean enqueue(Context c,String id) {
        if(!permitted(c)||!TubeRuntimePolicy.videoId(id))return false;
        Playlist list=Playlist.instance();if(list.getCurrent()==null||list.getAll().size()>=300)return false;
        Video v=Video.from(id);if(list.contains(v))return false;list.add(v);return true;
    }
}
