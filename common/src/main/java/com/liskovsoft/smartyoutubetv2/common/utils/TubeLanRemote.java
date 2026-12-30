package com.liskovsoft.smartyoutubetv2.common.utils;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.graphics.Bitmap;
import android.net.ConnectivityManager;
import android.net.LinkAddress;
import android.net.LinkProperties;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import com.google.zxing.BarcodeFormat;
import com.google.zxing.qrcode.QRCodeWriter;
import com.google.zxing.common.BitMatrix;
import com.liskovsoft.smartyoutubetv2.common.app.presenters.PlaybackPresenter;
import com.liskovsoft.smartyoutubetv2.common.app.views.PlaybackView;
import com.liskovsoft.smartyoutubetv2.common.app.views.BrowseView;
import com.liskovsoft.smartyoutubetv2.common.app.views.ViewManager;
import com.liskovsoft.smartyoutubetv2.common.prefs.AccountsData;
import com.liskovsoft.smartyoutubetv2.common.prefs.GeneralData;
import com.liskovsoft.smartyoutubetv2.common.prefs.PlayerData;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Locale;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;

/** Opt-in, foreground-only local playback remote. No cloud or router port forwarding. */
public final class TubeLanRemote {
    private static final long SESSION_MS = 15 * 60 * 1000L;
    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static volatile TubeLanRemote active;
    private static long generation;
    private static java.lang.ref.WeakReference<Activity> foreground = new java.lang.ref.WeakReference<>(null);
    public static void resumed(Activity a) { foreground = new java.lang.ref.WeakReference<>(a); }
    public static void paused(Activity a) { if (foreground.get() == a) foreground.clear(); }
    private static boolean key(int code) {
        Activity a = foreground.get();
        if (a == null || a.isFinishing() || a.isDestroyed() || !a.hasWindowFocus()) return false;
        long now = SystemClock.uptimeMillis();
        a.dispatchKeyEvent(new android.view.KeyEvent(now,now,android.view.KeyEvent.ACTION_DOWN,code,0));
        a.dispatchKeyEvent(new android.view.KeyEvent(now,now,android.view.KeyEvent.ACTION_UP,code,0));
        return true;
    }
    private final Context context;
    private final Inet4Address address;
    private final int prefix;
    private final boolean tailnet;
    private final ServerSocket server;
    private final String token, origin;
    private final long expiry = SystemClock.elapsedRealtime() + SESSION_MS;
    private volatile boolean closed;
    private long lastCommand;
    private TubeLanRemote(Context c, Inet4Address ip, int bits, boolean tail) throws IOException {
        context = c.getApplicationContext(); address = ip; prefix = bits; tailnet=tail;
        byte[] random = new byte[16]; new SecureRandom().nextBytes(random);
        StringBuilder t = new StringBuilder(); for (byte b: random) t.append(String.format(Locale.US,"%02x", b & 255)); token=t.toString();
        server = new ServerSocket();
        try { server.bind(new InetSocketAddress(ip, 0), 4); server.setSoTimeout(1000); }
        catch(IOException e) { server.close(); throw e; }
        origin = "http://" + ip.getHostAddress() + ":" + server.getLocalPort();
    }
    public static void stop() { generation++; TubeLanRemote old=active; active=null; if(old!=null) old.close(); }
    private void close() { closed=true; try { server.close(); } catch(IOException ignored) {} }
    private boolean valid() { return !closed && active==this && SystemClock.elapsedRealtime()<expiry; }
    private static boolean allowed(Context c) {
        GeneralData g=GeneralData.instance(c);
        return TubeSystemEngine.remoteAllowed(c) && !g.isChildModeEnabled() && g.getMasterPassword()==null && AccountsData.instance(c).getAccountPassword()==null;
    }
    private static int ipv4(InetAddress a) { byte[] b=a.getAddress(); return b.length==4 ? ((b[0]&255)<<24)|((b[1]&255)<<16)|((b[2]&255)<<8)|(b[3]&255) : 0; }
    private static LinkAddress lan(Context c) {
        if(Build.VERSION.SDK_INT<23) return null;
        ConnectivityManager cm=(ConnectivityManager)c.getSystemService(Context.CONNECTIVITY_SERVICE);
        if(cm==null) return null;
        Network n=cm.getActiveNetwork(); if(n==null) return null;
        NetworkCapabilities cap=cm.getNetworkCapabilities(n);
        if(cap==null || cap.hasTransport(NetworkCapabilities.TRANSPORT_VPN) || !(cap.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)||cap.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET))) return null;
        LinkProperties lp=cm.getLinkProperties(n); if(lp==null)return null;
        for(LinkAddress a:lp.getLinkAddresses()) if(a.getAddress() instanceof Inet4Address && TubeRuntimePolicy.privateAddress(ipv4(a.getAddress())) && a.getPrefixLength()>=8 && a.getPrefixLength()<=30) return a;
        return null;
    }
    private static LinkAddress tailAddress(Context c) {
        if(Build.VERSION.SDK_INT<23)return null;
        ConnectivityManager cm=(ConnectivityManager)c.getSystemService(Context.CONNECTIVITY_SERVICE);
        if(cm==null)return null;
        for(Network n:cm.getAllNetworks()) {
            NetworkCapabilities cap=cm.getNetworkCapabilities(n);
            if(cap==null||!cap.hasTransport(NetworkCapabilities.TRANSPORT_VPN))continue;
            LinkProperties lp=cm.getLinkProperties(n);if(lp==null)continue;
            for(LinkAddress a:lp.getLinkAddresses())if(a.getAddress() instanceof Inet4Address&&TubeRuntimePolicy.tailAddress(ipv4(a.getAddress())))return a;
        }
        return null;
    }
    public static void show(Activity a) { show(a,false); }
    public static void showTailnet(Activity a) {
        new AlertDialog.Builder(a).setTitle("Tailscale / VPN").setMessage("Enable Tailscale on both devices. Only use your own trusted tailnet. The app cannot verify the VPN provider. HTTP session: 15 minutes. No public port forwarding.")
                .setPositiveButton("Connect",(d,w)->show(a,true)).setNegativeButton("Cancel",null).show();
    }
    private static void show(Activity a,boolean tail) {
        stop();
        final long ticket = generation;
        if(!allowed(a)){ new AlertDialog.Builder(a).setMessage("Local remote is unavailable while child mode or account/master password is enabled.").setPositiveButton("OK",null).show(); return; }
        // Socket bind on worker: Android's main thread must not perform network I/O.
        new Thread(() -> {
            TubeLanRemote r=null;
            try { LinkAddress l=tail?tailAddress(a):lan(a); if(l!=null) r=new TubeLanRemote(a,(Inet4Address)l.getAddress(),l.getPrefixLength(),tail); } catch(Exception ignored) {}
            final TubeLanRemote ready=r;
            MAIN.post(() -> {
                if(ticket!=generation||a.isFinishing()||a.isDestroyed()||!allowed(a)){if(ready!=null)ready.close();return;}
                if(ready==null){new AlertDialog.Builder(a).setMessage(tail?"No compatible VPN IPv4 address or VPN does not allow listening. Check Tailscale on TV.":"Connect the TV to a private IPv4 Wi-Fi or Ethernet network.").setPositiveButton("OK",null).show();return;}
                stop(); active=ready;
                try { ready.dialog(a); new Thread(ready::run,"TubeLanRemote").start(); }
                catch(RuntimeException e) { stop(); }
            });
        },"TubeLanSetup").start();
    }
    private void dialog(Activity a) {
        String url=origin+"/#"+token;
        LinearLayout layout=new LinearLayout(a); layout.setOrientation(LinearLayout.VERTICAL); layout.setPadding(24,12,24,12);
        try {
            BitMatrix m=new QRCodeWriter().encode(url,BarcodeFormat.QR_CODE,320,320);
            int[] pixels=new int[320*320]; for(int y=0;y<320;y++)for(int x=0;x<320;x++) pixels[y*320+x]=m.get(x,y)?0xff000000:0xffffffff;
            Bitmap bitmap=Bitmap.createBitmap(pixels,320,320,Bitmap.Config.ARGB_8888);
            ImageView qr=new ImageView(a); qr.setImageBitmap(bitmap); qr.setScaleType(ImageView.ScaleType.FIT_CENTER);
            layout.addView(qr,new LinearLayout.LayoutParams(-1,320));
        } catch(Exception ignored) {}
        TextView txt=new TextView(a); txt.setText((tailnet?"Trusted VPN / Tailscale only. HTTP inside VPN. ":"Trusted local network only (HTTP, not encrypted). ")+"Scan QR to control playback and change allowed playback settings. Session: 15 minutes. Close settings before using.\n"+url); txt.setTextIsSelectable(true); layout.addView(txt);
        new AlertDialog.Builder(a).setTitle("TubeBridge Connect").setView(layout).setPositiveButton("OK",null).setNegativeButton("Disconnect",(d,w)->stop()).show();
    }
    private void run() {
        try {
            while(valid()) {
                LinkAddress l=tailnet?tailAddress(context):lan(context); if(l==null||!address.equals(l.getAddress())||prefix!=l.getPrefixLength()) break;
                try(Socket s=server.accept()) {
                    if(!(s.getInetAddress() instanceof Inet4Address)||!(tailnet?TubeRuntimePolicy.tailAddress(ipv4(s.getInetAddress())):TubeRuntimePolicy.sameSubnet(ipv4(address),ipv4(s.getInetAddress()),prefix)))continue;
                    s.setSoTimeout(1000); handle(s);
                } catch(SocketTimeoutException ignored) {} catch(IOException ignored) {}
            }
        } catch(RuntimeException ignored) {} finally { close(); }
    }
    private static String line(InputStream in,long end) throws IOException {
        ByteArrayOutputStream b=new ByteArrayOutputStream();
        while(b.size()<2048 && SystemClock.elapsedRealtime()<end) {int c=in.read();if(c<0)throw new EOFException();if(c=='\n')return b.toString("US-ASCII").replace("\r","");b.write(c);}
        throw new IOException("header limit");
    }
    private void handle(Socket s) throws IOException {
        InputStream in=s.getInputStream(); long end=SystemClock.elapsedRealtime()+3000;
        String request=line(in,end); Map<String,String> h=new HashMap<>();
        for(int i=0;i<32;i++){String l=line(in,end);if(l.isEmpty())break;if(i==31)throw new IOException("header limit");int n=l.indexOf(':');if(n<=0)throw new IOException("bad header");String k=l.substring(0,n).toLowerCase(Locale.US);if(h.put(k,l.substring(n+1).trim())!=null)throw new IOException("duplicate header");}
        if(!origin.substring(7).equals(h.get("host"))){reply(s,403,"text/plain","Denied");return;}
        if(request.startsWith("GET / HTTP/1.")){reply(s,200,"text/html; charset=utf-8",PAGE);return;}
        if(!request.startsWith("POST /cmd HTTP/1.")||!origin.equals(h.get("origin"))||h.containsKey("transfer-encoding")||!MessageDigest.isEqual(token.getBytes(StandardCharsets.US_ASCII),String.valueOf(h.get("x-tube-key")).getBytes(StandardCharsets.US_ASCII))){reply(s,403,"text/plain","Denied");return;}
        int length;try{length=Integer.parseInt(h.get("content-length"));}catch(Exception e){return;}
        if(length<1||length>512){reply(s,400,"text/plain","Invalid command");return;}
        byte[] b=new byte[length];for(int i=0;i<length;i++){if(SystemClock.elapsedRealtime()>=end)throw new IOException("timeout");int v=in.read();if(v<0)return;b[i]=(byte)v;}
        String command=new String(b,StandardCharsets.UTF_8);
        long now=SystemClock.elapsedRealtime();
        if(now-lastCommand<150){reply(s,409,"text/plain","Try again");return;}
        lastCommand=now;
        FutureTask<String> task=new FutureTask<>(()->"status".equals(command)?status():"settings".equals(command)?(execute("ping")?TubeRemoteSettings.snapshot(context):null):execute(command)?"OK":null); MAIN.post(task);
        String result=null;try{result=task.get(1200,TimeUnit.MILLISECONDS);}catch(Exception e){task.cancel(false);}
        reply(s,result!=null?200:409,("status".equals(command)||"settings".equals(command))&&result!=null?"application/json; charset=utf-8":"text/plain",result!=null?result:"Open TubeBridge home or player first");
    }
    private String status() {
        if(!execute("ping"))return null;
        try {
            org.json.JSONObject data=new org.json.JSONObject();
            PlaybackView v=PlaybackPresenter.instance(context).getPlayer();
            boolean ready=ViewManager.instance(context).getTopView()==PlaybackView.class && v!=null && v.isEngineInitialized() && !v.isEmbed();
            data.put("ready",ready);data.put("tailnet",tailnet);
            if(ready){data.put("position",Math.max(0,v.getPositionMs()));data.put("duration",Math.max(0,v.getDurationMs()));data.put("playing",v.getPlayWhenReady());data.put("speed",v.getSpeed());
                if(TubeSystemEngine.flag(context,"remote_title",false)){
                    com.liskovsoft.smartyoutubetv2.common.app.models.playback.controllers.VideoStateController state=PlaybackPresenter.instance(context).getController(com.liskovsoft.smartyoutubetv2.common.app.models.playback.controllers.VideoStateController.class);
                    if(state!=null&&!state.isTubeIncognitoSession()&&v.getVideo()!=null&&v.getVideo().title!=null){String title=v.getVideo().title;data.put("title",title.substring(0,Math.min(title.length(),200)));}
                }
            }
            return data.toString();
        }catch(Exception e){return null;}
    }
    private boolean execute(String cmd) {
        if(!valid()||!allowed(context)||!com.liskovsoft.sharedutils.helpers.Helpers.isAppInForeground())return false;
        Class<?> top=ViewManager.instance(context).getTopView();
        if(top!=BrowseView.class && top!=PlaybackView.class && top!=com.liskovsoft.smartyoutubetv2.common.app.views.SearchView.class)return false;
        if(com.liskovsoft.smartyoutubetv2.common.app.presenters.AppDialogPresenter.instance(context).isDialogShown())return false;
        if("ping".equals(cmd)) return true;
        if(cmd.startsWith("setting:"))return TubeRemoteSettings.apply(context,cmd);
        if(cmd.startsWith("search:") && cmd.length()>7 && cmd.length()<=127 && !cmd.substring(7).matches("(?s).*\\p{Cntrl}.*")) {
            com.liskovsoft.smartyoutubetv2.common.app.presenters.SearchPresenter.instance(context).startSearch(cmd.substring(7)); return true;
        }
        switch(cmd) {
            case "up": return key(android.view.KeyEvent.KEYCODE_DPAD_UP);
            case "down": return key(android.view.KeyEvent.KEYCODE_DPAD_DOWN);
            case "left": return key(android.view.KeyEvent.KEYCODE_DPAD_LEFT);
            case "right": return key(android.view.KeyEvent.KEYCODE_DPAD_RIGHT);
            case "ok": return key(android.view.KeyEvent.KEYCODE_DPAD_CENTER);
            case "return": return key(android.view.KeyEvent.KEYCODE_BACK);
            case "volup": return key(android.view.KeyEvent.KEYCODE_VOLUME_UP);
            case "voldown": return key(android.view.KeyEvent.KEYCODE_VOLUME_DOWN);
        }
        PlaybackPresenter p=PlaybackPresenter.instance(context);
        if(cmd.startsWith("video:")&&TubeRuntimePolicy.videoId(cmd.substring(6))){p.openVideo(cmd.substring(6));return true;}
        if(cmd.startsWith("queue:")&&TubeRuntimePolicy.videoId(cmd.substring(6)))return TubeLibrary.enqueue(context,cmd.substring(6));
        PlaybackView v=p.getPlayer(); if(top!=PlaybackView.class||v==null||!v.isEngineInitialized()||v.isEmbed())return false;
        if(cmd.startsWith("seek:")){try{int percent=Integer.parseInt(cmd.substring(5));long pos=TubeSystemPolicy.seek(v.getDurationMs(),percent);if(pos<0)return false;v.setPositionMs(pos);return true;}catch(NumberFormatException e){return false;}}
        if(cmd.startsWith("speed:")){try{float speed=Float.parseFloat(cmd.substring(6));if(!TubeSystemPolicy.speed(speed))return false;v.setSpeed(speed);return true;}catch(NumberFormatException e){return false;}}
        if("mark".equals(cmd))return TubeLibrary.mark(context);
        switch(cmd){case "toggle":v.setPlayWhenReady(!v.getPlayWhenReady());return true;
            case "back":case "forward":long pos=v.getPositionMs(),duration=v.getDurationMs();if(pos<0||duration<=0)return false;
                v.setPositionMs(TubePlaybackPolicy.seekTarget(pos,duration,PlayerData.instance(context).getSeekIncrementMs(),"forward".equals(cmd)));return true;
            default:return false;}
    }
    private static void reply(Socket s,int code,String type,String body)throws IOException{
        byte[] data=body.getBytes(StandardCharsets.UTF_8); OutputStream out=s.getOutputStream();
        out.write(("HTTP/1.1 "+code+(code==200?" OK":" Error")+"\r\nContent-Type: "+type+"\r\nContent-Length: "+data.length+"\r\nConnection: close\r\nCache-Control: no-store\r\nReferrer-Policy: no-referrer\r\nX-Content-Type-Options: nosniff\r\nX-Frame-Options: DENY\r\nContent-Security-Policy: default-src 'none'; style-src 'unsafe-inline'; script-src 'unsafe-inline'; connect-src 'self'; frame-ancestors 'none'; base-uri 'none'\r\n\r\n").getBytes(StandardCharsets.US_ASCII));out.write(data);out.flush();
    }
    private static final String PAGE=
        "<!doctype html>\n<html lang=\"en\"><head><meta charset=\"utf-8\"><meta name=\"viewport\" content=\"width=device-width,initial-scale=1,viewport-fit=cover\"><meta name=\"color-scheme\" content=\"dark\"><title>TubeBridge Connect</title>\n<style>\n*{box-sizing:border-box}html{color-scheme:dark}body{margin:0;min-height:100vh;min-height:100dvh;background:#080808;color:#f5f5f5;font:16px -apple-system,BlinkMacSystemFont,\"Segoe UI\",sans-serif;-webkit-font-smoothing:antialiased;display:flex;justify-content:center}main{width:100%;max-width:460px;padding: max(32px,env(safe-area-inset-top)) 24px max(28px,env(safe-area-inset-bottom));display:flex;flex-direction:column;gap:25px}.brand{display:flex;align-items:center;justify-content:center;gap:12px;margin-top:18px}.brand svg{width:48px;height:36px;flex:none}.brand h1{font-size:32px;letter-spacing:-1.6px;margin:0;font-weight:750}.sub{text-align:center;color:#a2a2a2;margin:7px 0 0;font-size:13px;letter-spacing:.06em;text-transform:uppercase}.panel{border:1px solid #292929;border-radius:28px;background:#121212;padding:24px 20px;box-shadow:0 12px 36px #0005}.status{display:flex;align-items:center;justify-content:center;gap:8px;color:#bcbcbc;font-size:13px;min-height:20px}.dot{width:8px;height:8px;border-radius:50%;background:#dba44b;flex:none}.status.ok .dot{background:#4ade80;box-shadow:0 0 10px #4ade8050}.status.err .dot{background:#ff5267}.status.ok{color:#8ee7ad}.status.err{color:#ff9ba7}.controls{display:flex;align-items:center;justify-content:space-between;gap:10px;margin:28px 0 12px}.control{display:flex;align-items:center;justify-content:center;flex-direction:column;gap:9px;border:1px solid #343434;border-radius:22px;background:#222;color:#fff;width:80px;height:86px;flex:1;max-width:90px}.control svg{width:28px;height:28px}.control span{font-size:12px;color:#bcbcbc}.primary{border:0;border-radius:50%;width:86px;height:86px;flex:none;color:#111;background:#fff;display:grid;place-items:center;box-shadow:0 6px 20px #ffffff12}.primary svg{width:38px;height:38px}button,input{font:inherit;-webkit-tap-highlight-color:transparent}button{cursor:pointer;touch-action:manipulation;transition:transform .15s ease,background .15s ease,opacity .15s ease}button:active{transform:scale(.95)}button:disabled{opacity:.48;cursor:default}button:focus-visible,input:focus-visible{outline:2px solid #ff5366;outline-offset:3px}.hint{text-align:center;color:#969696;font-size:12px;line-height:1.5;margin:14px 0 0}.divider{height:1px;background:#2a2a2a;margin:24px 0}h2{font-size:17px;font-weight:650;margin:0 0 12px}.field{display:flex;align-items:center;background:#202020;border:1px solid #353535;border-radius:15px;padding:0 13px;gap:10px;min-height:54px}.field svg{width:20px;height:20px;flex:none;color:#929292}.field input{width:100%;min-width:0;background:transparent;border:0;color:#fff;font-size:16px;padding:15px 0}.field input::placeholder{color:#929292}.field:focus-within{border-color:#ff3650}.send{display:flex;align-items:center;justify-content:center;gap:10px;background:#ee1635;color:#fff;border:0;border-radius:15px;width:100%;min-height:54px;font-size:16px;font-weight:650;margin-top:12px}.send svg{width:20px;height:20px}.message{min-height:36px;margin:14px 0 0;text-align:center;line-height:1.4;font-size:13px;color:#a9a9a9;overflow-wrap:anywhere}.message.ok{color:#8ee7ad}.message.err{color:#ff9ba7}footer{text-align:center;color:#a0a0a0;font-size:12px;line-height:1.8}footer strong{display:block;color:#d8d8d8;font-size:13px;font-weight:500}" +
        ".lock{display:inline-block;width:13px;height:13px;vertical-align:-2px;margin-right:4px}@media(max-width:350px){main{padding-left:14px;padding-right:14px}.panel{padding:20px 14px}.primary{width:72px;height:72px}.control{height:74px}.brand h1{font-size:28px}}@media(prefers-reduced-motion:reduce){button{transition:none}}\n.nav{display:grid;grid-template-columns:repeat(3,1fr);grid-template-rows:repeat(3,56px);gap:7px;margin:18px auto 12px;max-width:228px}.nav button,.aux button{background:#242424;border:1px solid #363636;border-radius:17px;color:#fff;display:grid;place-items:center;min-height:48px}.nav button svg,.aux button svg{width:24px;height:24px;fill:none;stroke:currentColor;stroke-width:2;stroke-linecap:round;stroke-linejoin:round}.nav .center{background:#fff;color:#111;font-weight:800}.aux{display:grid;grid-template-columns:repeat(3,1fr);gap:8px;margin:12px 0}.searchbtn{background:#292929;border:1px solid #414141;color:#fff;border-radius:12px;padding:13px;margin-top:8px;width:100%}.controls{margin:20px 0 10px}main{gap:16px}.brand{margin-top:0}.panel{padding:18px 18px}.divider{margin:18px 0}</style></head><body><main>\n<header><div class=\"brand\"><svg viewBox=\"0 0 56 40\" aria-hidden=\"true\"><rect width=\"56\" height=\"40\" rx=\"12\" fill=\"#ff1738\"/><path d=\"M23 10.5 39 20 23 29.5Z\" fill=\"white\"/></svg><h1>TubeBridge</h1></div><p class=\"sub\" id=\"subtitle\">Connect · Web remote</p></header>\n<section class=\"panel\" aria-label=\"Playback remote\"><div class=\"status\" id=\"connection\" role=\"status\"><span class=\"dot\"></span><span id=\"connectionText\">Session ready</span></div>\n<form id=\"searchForm\"><label class=\"field\"><input id=\"search\" maxlength=\"120\" placeholder=\"Search videos\" aria-label=\"Search videos\"></label><button class=\"searchbtn\" id=\"searchSend\" type=\"submit\">Search on TV</button></form><div class=\"nav\"><span></span><button type=\"button\" id=\"up\" class=\"\" aria-label=\"Up\"><svg viewBox=\"0 0 24 24\" aria-hidden=\"true\"><path d=\"m6 15 6-6 6 6\"/></svg></button><span></span><button type=\"button\" id=\"left\" class=\"\" aria-label=\"Left\"><svg viewBox=\"0 0 24 24\" aria-hidden=\"true\"><path d=\"m15 6-6 6 6 6\"/></svg></button><button type=\"button\" id=\"ok\" class=\"center\" aria-label=\"OK\">OK</button><button type=\"button\" id=\"right\" class=\"\" aria-label=\"Right\"><svg viewBox=\"0 0 24 24\" aria-hidden=\"true\"><path d=\"m9 6 6 6-6 6\"/></svg></button><span></span><button type=\"button\" id=\"down\" class=\"\" aria-label=\"Down\"><svg viewBox=\"0 0 24 24\" aria-hidden=\"true\"><path d=\"m6 9 6 6 6-6\"/></svg></button><span></span></div><div class=\"aux\"><button type=\"button\" id=\"return\" class=\"\" aria-label=\"Back\"><svg viewBox=\"0 0 24 24\" aria-hidden=\"true\"><path d=\"M19 12H5m7-7-7 7 7 7\"/></svg></button><button type=\"button\" id=\"voldown\" class=\"\" aria-label=\"Volume down\"><svg viewBox=\"0 0 24 24\" aria-hidden=\"true\"><path d=\"M3 9v6h4l5 4V5L7 9H3m13 3h5\"/></svg></button><button type=\"button\" id=\"volup\" class=\"\" aria-label=\"Volume up\"><svg viewBox=\"0 0 24 24\" aria-hidden=\"true\"><path d=\"M3 9v6h4l5 4V5L7 9H3m13 3h5m-2.5-2.5v5\"/></svg></button></div><div class=\"controls\"><button class=\"control\" id=\"back\" type=\"button\" aria-label=\"Seek backward\"><svg viewBox=\"0 0 24 24\" fill=\"none\" stroke=\"currentColor\" stroke-width=\"1.8\" stroke-linecap=\"round\" stroke-linejoin=\"round\" aria-hidden=\"true\"><path d=\"M3 11a9 9 0 1 1 2.7 6.4M3 4v7h7\"/><path d=\"m13 8-4 4 4 4\"/></svg><span id=\"backText\">Back</span></button><button class=\"primary\" id=\"toggle\" type=\"button\" aria-label=\"Play or pause\"><svg viewBox=\"0 0 32 32\" fil" +
        "l=\"currentColor\" aria-hidden=\"true\"><path d=\"M5 6v20l15-10z\"/><rect x=\"21\" y=\"7\" width=\"3\" height=\"18\" rx=\"1\"/><rect x=\"26\" y=\"7\" width=\"3\" height=\"18\" rx=\"1\"/></svg></button><button class=\"control\" id=\"forward\" type=\"button\" aria-label=\"Seek forward\"><svg viewBox=\"0 0 24 24\" fill=\"none\" stroke=\"currentColor\" stroke-width=\"1.8\" stroke-linecap=\"round\" stroke-linejoin=\"round\" aria-hidden=\"true\"><path d=\"M21 11a9 9 0 1 0-2.7 6.4M21 4v7h-7\"/><path d=\"m11 8 4 4-4 4\"/></svg><span id=\"forwardText\">Forward</span></button></div>\n<div id=\"playbackState\" style=\"margin-top:16px\" hidden><p id=\"currentTitle\" style=\"font-weight:600;overflow-wrap:anywhere\" hidden></p><p class=\"hint\" id=\"timeState\">0:00 / 0:00</p><input id=\"timeline\" aria-label=\"Seek position\" type=\"range\" min=\"0\" max=\"100\" step=\"1\" value=\"0\" style=\"width:100%;accent-color:#ff1738\"><label for=\"speedSelect\" id=\"speedLabel\" class=\"hint\">Speed</label><select id=\"speedSelect\" style=\"background:#252525;color:white;border:1px solid #444;border-radius:10px;padding:9px;margin-left:10px\"><option>0.75</option><option selected>1</option><option>1.25</option><option>1.5</option><option>2</option></select></div><button id=\"mark\" type=\"button\" class=\"searchbtn\">Save bookmark</button><p class=\"hint\" id=\"seekHint\">Uses your TV's 5 or 10 second seek setting.</p><div class=\"divider\"></div>\n<h2 id=\"sendTitle\">Send a video</h2><form id=\"videoForm\"><label class=\"field\"><svg viewBox=\"0 0 24 24\" fill=\"none\" stroke=\"currentColor\" stroke-width=\"1.8\" stroke-linecap=\"round\" aria-hidden=\"true\"><path d=\"m10 13 4-4M8 16l-1 1a4 4 0 0 1-6-6l4-4a4 4 0 0 1 6 0M16 8l1-1a4 4 0 0 1 6 6l-4 4a4 4 0 0 1-6 0\" transform=\"translate(1 0) scale(.92)\"/></svg><input id=\"video\" aria-label=\"YouTube link or video ID\" placeholder=\"YouTube link or video ID\" autocomplete=\"off\" autocapitalize=\"none\" spellcheck=\"false\" enterkeyhint=\"go\"></label><button class=\"send\" id=\"send\" type=\"submit\"><svg viewBox=\"0 0 24 24\" fill=\"none\" stroke=\"currentColor\" stroke-width=\"1.8\" stroke-linecap=\"round\" stroke-linejoin=\"round\" aria-hidden=\"true\"><rect x=\"3\" y=\"4\" width=\"18\" height=\"13\" rx=\"2\"/><path d=\"M8 21h8m-4-4v4m-2-13 5 3-5 3z\"/></svg><span id=\"sendText\">Play on TV</span></button></form><button id=\"enqueue\" type=\"button\" class=\"searchbtn\">Add to queue</button><p class=\"message\" id=\"message\" role=\"status\" aria-live=\"polite\">Close settings on your TV before using the remote.</p></section>\n<section class=\"panel\" id=\"settingsPanel\" style=\"margin-top:16px;padding:16px;border:1px solid #353535;border-radius:20px;background:#181818\"><h2 id=\"settingsTitle\" style=\"margin:0 0 8px\">TV settings</h2><p class=\"hint\" id=\"settingsHint\">Only supported playback settings. Changes apply on TV.</p><button class=\"searchbtn\" id=\"openSettings\" type=\"button\">Load settings</button><div id=\"settingsRows\" hidden></div><p id=\"settingsResult\" class=\"hint\" role=\"status\" aria-live=\"polite\"></p></section><footer><strong>Developed by Hamato Yoshi</strong><span id=\"footerText\">15-minute session · Trusted local network only</span><br><span id=\"httpText\">Local HTTP connection (not encrypted)</span></footer>\n</main><script>\nlet key=location.hash.slice(1);try{if(/^[a-f0-9]{32}$/.test(key))sessionStorage.setItem('tb-session',key);else key=sessionStorage.getItem('tb-session')||'';}catch(e){}history.replaceState(null,'','/');const $=id=>document.getElementById(id);const ru=(navigator.language||'').toLowerCase().startsWith('ru');const tr=(en,rus)=>ru?rus:en;\nconst text={subtitle:tr('Connect 5." +
        "0 · Web remote','Connect 5.0 · Веб-пульт'),connectionText:tr('Session ready','Сессия готова'),backText:tr('Back','Назад'),forwardText:tr('Forward','Вперёд'),seekHint:tr(\"Uses your TV's 5 or 10 second seek setting.\",'Шаг перемотки 5 или 10 секунд из настроек ТВ.'),sendTitle:tr('Send a video','Отправить видео'),sendText:tr('Play on TV','Воспроизвести на ТВ'),message:tr('Close settings on your TV before using the remote.','Закрой настройки на телевизоре перед использованием пульта.'),footerText:tr('15-minute session · Trusted local network only','Сессия 15 минут · Только доверенная локальная сеть'),httpText:tr('Local HTTP connection (not encrypted)','Локальное HTTP-соединение (без шифрования)')};Object.keys(text).forEach(id=>$(id).textContent=text[id]);document.documentElement.lang=ru?'ru':'en';$('video').placeholder=tr('YouTube link or video ID','Ссылка YouTube или ID видео');$('video').setAttribute('aria-label',$('video').placeholder);$('back').setAttribute('aria-label',tr('Seek backward','Перемотать назад'));$('forward').setAttribute('aria-label',tr('Seek forward','Перемотать вперёд'));$('toggle').setAttribute('aria-label',tr('Play or pause','Воспроизведение или пауза'));\nlet busy=false,expired=false;const buttons=['back','toggle','forward','send','up','down','left','right','ok','return','volup','voldown','searchSend','mark','enqueue'].map($);function state(kind,label,msg){$('connection').className='status '+kind;$('connectionText').textContent=label;$('message').className='message '+kind;$('message').textContent=msg;}function noKey(){state('err',tr('Session unavailable','Сессия недоступна'),tr('Scan the TV QR code again.','Отсканируй QR-код телевизора заново.'));}if(!/^[a-f0-9]{32}$/.test(key)){noKey();buttons.forEach(b=>b.disabled=true);}\nasync function send(c){if(busy||expired)return;if(polling){for(let i=0;i<45&&polling;i++)await new Promise(r=>setTimeout(r,100));if(polling||busy||expired)return;}if(!/^[a-f0-9]{32}$/.test(key)){noKey();return;}busy=true;buttons.forEach(b=>b.disabled=true);state('',tr('Sending command…','Отправка команды…'),'');let timer,controller;try{if(typeof AbortController!=='undefined'){controller=new AbortController();timer=setTimeout(()=>controller.abort(),4500);}const r=await fetch('/cmd',{method:'POST',headers:{'X-Tube-Key':key,'Content-Type':'text/plain'},body:c,signal:controller?controller.signal:undefined});const response=await r.text();if(r.ok&&response==='OK'){state('ok',tr('TV responded','Телевизор ответил'),c==='ping'?'':tr('Command accepted.','Команда принята.'));}else if(r.status===403){expired=true;try{sessionStorage.removeItem('tb-session');}catch(e){}noKey();}else{state('err',tr('Command unavailable','Команда недоступна'),response==='Try again'?tr('Try again.','Попробуй ещё раз.'):tr('Open TubeBridge home or player first.','Открой главный экран TubeBridge или плеер.'));}}catch(e){state('err',tr('Connection lost','Соединение потеряно'),tr('Check Wi-Fi or VPN; scan QR again.','Проверь Wi-Fi или VPN; отсканируй QR заново.'));}finally{clearTimeout(timer);busy=false;buttons.forEach(b=>b.disabled=expired);}}\nfunction videoId(raw){let v=raw.trim();if(/^[A-Za-z0-9_-]{11}$/.test(v))return v;try{const u=new URL(v);if(u.protocol!=='https:'&&u.protocol!=='http:')return '';if(u.hostname==='youtu.be')v=u.pathname.split('/')[1];else if(['www.youtube.com','youtube.com','m.youtube.com'].includes(u.hostname)){const m=u.pathname.match(/^\\/(shorts|live|embed)\\/([^/]+)/);v=u.searchParams.get('v')||(m&&m[2]);}else re" +
        "turn '';}catch(e){return '';}return /^[A-Za-z0-9_-]{11}$/.test(v||'')?v:'';}\n$('back').addEventListener('click',()=>send('back'));$('toggle').addEventListener('click',()=>send('toggle'));$('forward').addEventListener('click',()=>send('forward'));$('videoForm').addEventListener('submit',e=>{e.preventDefault();const v=videoId($('video').value);if(v)send('video:'+v);else{$('message').className='message err';$('message').textContent=tr('Enter a valid YouTube link or video ID.','Введи корректную ссылку YouTube или ID видео.');}});\n$('enqueue').textContent=tr('Add to queue','Добавить в очередь');$('mark').textContent=tr('Save bookmark','Сохранить момент');$('enqueue').addEventListener('click',()=>{const v=videoId($('video').value);if(v)send('queue:'+v);else state('err',tr('Invalid video','Некорректное видео'),tr('Enter a YouTube link first.','Введите ссылку на видео.'));});$('mark').addEventListener('click',()=>send('mark'));$('search').placeholder=tr('Search videos','Поиск видео');$('search').setAttribute('aria-label',$('search').placeholder);$('searchSend').textContent=tr('Search on TV','Искать на ТВ');\nconst navLabels={up:'Вверх',down:'Вниз',left:'Влево',right:'Вправо',ok:'OK',return:'Назад',volup:'Громче',voldown:'Тише'};Object.keys(navLabels).forEach(id=>{$(id).addEventListener('click',()=>send(id));if(ru)$(id).setAttribute('aria-label',navLabels[id]);});$('searchForm').addEventListener('submit',e=>{e.preventDefault();const q=$('search').value.trim();if(q&&q.length<=120)send('search:'+q);});$('speedLabel').textContent=tr('Speed','Скорость');$('timeline').setAttribute('aria-label',tr('Seek position','Позиция видео'));\nlet dragging=false, polling=false;const fmt=ms=>{let sec=Math.floor(ms/1000);return Math.floor(sec/60)+':'+String(sec%60).padStart(2,'0');};\nasync function poll(){if(busy||polling||expired||! /^[a-f0-9]{32}$/.test(key))return;polling=true;let timer,ctl;try{if(typeof AbortController!=='undefined'){ctl=new AbortController();timer=setTimeout(()=>ctl.abort(),4000);}const r=await fetch('/cmd',{method:'POST',headers:{'X-Tube-Key':key,'Content-Type':'text/plain'},body:'status',signal:ctl?ctl.signal:undefined});if(r.status===403){expired=true;try{sessionStorage.removeItem('tb-session');}catch(e){}noKey();buttons.forEach(b=>b.disabled=true);$('playbackState').hidden=true;return;}if(!r.ok){$('playbackState').hidden=true;state('err',tr('Command unavailable','Команда недоступна'),tr('Open TubeBridge home or player first.','Открой главный экран TubeBridge или плеер.'));return;}const v=await r.json();$('footerText').textContent=v.tailnet?tr('15-minute VPN session · Trusted tailnet only','Сессия VPN 15 минут · Только доверенная сеть'):text.footerText;$('httpText').textContent=v.tailnet?tr('HTTP inside VPN','HTTP внутри VPN'):text.httpText;$('connection').className='status ok';$('connectionText').textContent=tr('TV responded','Телевизор ответил');$('playbackState').hidden=!v.ready;if(v.ready){$('currentTitle').hidden=!v.title;$('currentTitle').textContent=v.title||'';$('timeState').textContent=fmt(v.position)+' / '+fmt(v.duration);if(!dragging)$('timeline').value=v.duration>0?Math.round(v.position/v.duration*100):0;$('timeline').disabled=!v.duration;if(document.activeElement!==$('speedSelect')&&[0.75,1,1.25,1.5,2].includes(v.speed))$('speedSelect').value=String(v.speed);}}catch(e){$('playbackState').hidden=true;state('err',tr('Connection lost','Соединение потеряно'),tr('Check Wi-Fi or VPN; scan QR again.','Проверь Wi-Fi или VPN; отсканируй " +
        "QR заново.'));}finally{clearTimeout(timer);polling=false;}}\n$('timeline').addEventListener('input',()=>{dragging=true;});$('timeline').addEventListener('change',async()=>{await send('seek:'+$('timeline').value);dragging=false;});$('timeline').addEventListener('blur',()=>{dragging=false;});$('speedSelect').addEventListener('change',()=>send('speed:'+$('speedSelect').value));\nif(/^[a-f0-9]{32}$/.test(key)){send('ping');setInterval(()=>{if(!document.hidden&&!busy&&!polling)poll();},5000);document.addEventListener('visibilitychange',()=>{if(!document.hidden&&!busy&&!polling)poll();});}\n\n$('settingsTitle').textContent=tr('TV settings','Настройки телевизора');$('settingsHint').textContent=tr('Only supported playback settings. Close TV dialogs first. Some changes apply on the next video.','Только разрешённые параметры. Закрой окна настроек на ТВ. Часть изменений применяется со следующего видео.');$('openSettings').textContent=tr('Load settings','Загрузить настройки');\nconst settingsList=[['resume_checkpoint','Save position','Сохранять позицию'],['accelerated_seek','Accelerated seek','Ускоренная перемотка'],['network_reconnect','Network recovery','Восстановление сети'],['adaptive_buffer','Adaptive buffer','Адаптивный буфер'],['retry_limit','Limit retries','Ограничивать повторные ошибки'],['quality_fallback','Quality fallback','Автоснижение качества'],['codec_fallback','Codec fallback','Автовыбор кодека при сбое'],['next_metadata_preload','Preload metadata','Предзагрузка метаданных'],['prefer_drc','Prefer DRC audio','Предпочитать DRC-звук'],['prefer_voice','Prefer voice track','Предпочитать дорожку речи'],['sleep_fade','Sleep fade','Затухание по таймеру'],['auto_queue','Save queue','Сохранять очередь'],['auto_release_check','Check updates','Проверять обновления']];\nlet settingBusy=false;\nasync function settingRequest(c){if(settingBusy||busy||polling||expired||! /^[a-f0-9]{32}$/.test(key))throw Error('busy');settingBusy=true;busy=true;let timer,ctl;try{ctl=new AbortController();timer=setTimeout(()=>ctl.abort(),4000);const r=await fetch('/cmd',{method:'POST',headers:{'X-Tube-Key':key,'Content-Type':'text/plain'},body:c,signal:ctl.signal});if(r.status===403){expired=true;try{sessionStorage.removeItem('tb-session');}catch(e){}noKey();}if(!r.ok)throw Error('request');return await r.text();}finally{clearTimeout(timer);busy=false;settingBusy=false;}}\nfunction settingRow(label,control){let row=document.createElement('label');row.style.cssText='display:flex;justify-content:space-between;align-items:center;gap:12px;padding:13px 0;border-top:1px solid #343434';let name=document.createElement('span');name.textContent=label;row.append(name,control);return row;}\nasync function changeSetting(k,v,old,control){control.disabled=true;try{if(await settingRequest('setting:'+k+':'+v)!=='OK')throw Error('response');$('settingsResult').textContent=tr('Saved on TV','Сохранено на телевизоре');}catch(e){if(control.type==='checkbox')control.checked=old;else control.value=old;$('settingsResult').textContent=tr('Not saved. Try again.','Не сохранено. Повтори попытку.');}finally{control.disabled=false;}}\n$('openSettings').addEventListener('click',async()=>{try{let values=JSON.parse(await settingRequest('settings'));let root=$('settingsRows');root.replaceChildren();let seek=document.createElement('select');seek.style.cssText='background:#292929;color:white;border:1px solid #555;border-radius:8px;padding:8px';for(const n of [5,10]){let o=document.createElement('option');o.value=" +
        "n;o.textContent=n+' s';seek.append(o);}seek.value=values.seek;seek.onchange=async()=>{let old=String(values.seek);await changeSetting('seek',seek.value,old,seek);values.seek=Number(seek.value);};root.append(settingRow(tr('Seek interval','Шаг перемотки'),seek));for(const [k,en,rus] of settingsList){let input=document.createElement('input');input.type='checkbox';input.style.cssText='width:24px;height:24px;accent-color:#ff1738;flex:none';input.checked=values[k]===true;input.onchange=()=>changeSetting(k,String(input.checked),!input.checked,input);root.append(settingRow(tr(en,rus),input));}root.hidden=false;$('settingsResult').textContent=values.safe?tr('Safe mode may suppress some options','Безопасный режим может отключать часть функций'):tr('Settings loaded','Настройки загружены');}catch(e){$('settingsResult').textContent=tr('Unable to load. Close TV dialogs and retry.','Не удалось загрузить. Закрой окна на ТВ и повтори.');}});\n</script></body></html>\n";
}
