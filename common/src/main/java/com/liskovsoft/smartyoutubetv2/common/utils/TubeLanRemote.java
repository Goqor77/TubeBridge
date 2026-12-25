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
    private final Context context;
    private final Inet4Address address;
    private final int prefix;
    private final ServerSocket server;
    private final String token, origin;
    private final long expiry = SystemClock.elapsedRealtime() + SESSION_MS;
    private volatile boolean closed;
    private long lastCommand;
    private TubeLanRemote(Context c, Inet4Address ip, int bits) throws IOException {
        context = c.getApplicationContext(); address = ip; prefix = bits;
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
        return !g.isChildModeEnabled() && g.getMasterPassword()==null && AccountsData.instance(c).getAccountPassword()==null;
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
    public static void show(Activity a) {
        stop();
        final long ticket = generation;
        if(!allowed(a)){ new AlertDialog.Builder(a).setMessage("Local remote is unavailable while child mode or account/master password is enabled.").setPositiveButton("OK",null).show(); return; }
        // Socket bind on worker: Android's main thread must not perform network I/O.
        new Thread(() -> {
            TubeLanRemote r=null;
            try { LinkAddress l=lan(a); if(l!=null) r=new TubeLanRemote(a,(Inet4Address)l.getAddress(),l.getPrefixLength()); } catch(Exception ignored) {}
            final TubeLanRemote ready=r;
            MAIN.post(() -> {
                if(ticket!=generation||a.isFinishing()||a.isDestroyed()||!allowed(a)){if(ready!=null)ready.close();return;}
                if(ready==null){new AlertDialog.Builder(a).setMessage("Connect the TV to a private IPv4 Wi-Fi or Ethernet network.").setPositiveButton("OK",null).show();return;}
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
        TextView txt=new TextView(a); txt.setText("Scan with your phone. Trusted local network only (HTTP, not encrypted). Session: 15 minutes. Close settings before using.\n"+url); txt.setTextIsSelectable(true); layout.addView(txt);
        new AlertDialog.Builder(a).setTitle("TubeBridge Connect").setView(layout).setPositiveButton("OK",null).setNegativeButton("Disconnect",(d,w)->stop()).show();
    }
    private void run() {
        try {
            while(valid()) {
                LinkAddress l=lan(context); if(l==null||!address.equals(l.getAddress())||prefix!=l.getPrefixLength()) break;
                try(Socket s=server.accept()) {
                    if(!(s.getInetAddress() instanceof Inet4Address)||!TubeRuntimePolicy.sameSubnet(ipv4(address),ipv4(s.getInetAddress()),prefix))continue;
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
        if(length<1||length>32)return;
        byte[] b=new byte[length];for(int i=0;i<length;i++){if(SystemClock.elapsedRealtime()>=end)throw new IOException("timeout");int v=in.read();if(v<0)return;b[i]=(byte)v;}
        String command=new String(b,StandardCharsets.US_ASCII);
        long now=SystemClock.elapsedRealtime();
        if(now-lastCommand<150){reply(s,409,"text/plain","Try again");return;}
        lastCommand=now;
        FutureTask<Boolean> task=new FutureTask<>(()->execute(command)); MAIN.post(task);
        boolean ok=false;try{ok=task.get(1200,TimeUnit.MILLISECONDS);}catch(Exception e){task.cancel(false);}
        reply(s,ok?200:409,"text/plain",ok?"OK":"Open TubeBridge home or player first");
    }
    private boolean execute(String cmd) {
        if(!valid()||!allowed(context)||!com.liskovsoft.sharedutils.helpers.Helpers.isAppInForeground())return false;
        Class<?> top=ViewManager.instance(context).getTopView();
        if(top!=BrowseView.class && top!=PlaybackView.class)return false;
        PlaybackPresenter p=PlaybackPresenter.instance(context);
        if(cmd.startsWith("video:")&&TubeRuntimePolicy.videoId(cmd.substring(6))){p.openVideo(cmd.substring(6));return true;}
        PlaybackView v=p.getPlayer(); if(top!=PlaybackView.class||v==null||!v.isEngineInitialized()||v.isEmbed())return false;
        switch(cmd){case "toggle":v.setPlayWhenReady(!v.getPlayWhenReady());return true;
            case "back":case "forward":long pos=v.getPositionMs(),duration=v.getDurationMs();if(pos<0||duration<=0)return false;
                v.setPositionMs(TubePlaybackPolicy.seekTarget(pos,duration,PlayerData.instance(context).getSeekIncrementMs(),"forward".equals(cmd)));return true;
            default:return false;}
    }
    private static void reply(Socket s,int code,String type,String body)throws IOException{
        byte[] data=body.getBytes(StandardCharsets.UTF_8); OutputStream out=s.getOutputStream();
        out.write(("HTTP/1.1 "+code+(code==200?" OK":" Error")+"\r\nContent-Type: "+type+"\r\nContent-Length: "+data.length+"\r\nConnection: close\r\nCache-Control: no-store\r\nReferrer-Policy: no-referrer\r\nX-Content-Type-Options: nosniff\r\nX-Frame-Options: DENY\r\nContent-Security-Policy: default-src 'none'; style-src 'unsafe-inline'; script-src 'unsafe-inline'; connect-src 'self'; frame-ancestors 'none'; base-uri 'none'\r\n\r\n").getBytes(StandardCharsets.US_ASCII));out.write(data);out.flush();
    }
    private static final String PAGE="<!doctype html><html><meta charset=utf-8><meta name=viewport content='width=device-width,initial-scale=1'><title>TubeBridge Remote</title>"+
        "<style>body{background:#101010;color:white;font:18px system-ui;max-width:420px;margin:40px auto;padding:16px}h1{color:#ff3650}button,input{box-sizing:border-box;font:inherit;border:0;border-radius:14px;padding:16px;margin:6px 0}button{background:#333;color:white;cursor:pointer}input{width:100%;background:#242424;color:white}.row{display:flex;gap:8px}.row button{flex:1}small{color:#aaa}</style>"+
        "<h1>TubeBridge</h1><p>Local playback remote</p><div class=row><button onclick=send('back')>⏪</button><button onclick=send('toggle')>⏯</button><button onclick=send('forward')>⏩</button></div><input id=video placeholder='YouTube link or video ID'><button onclick=openVideo()>Play on TV</button><p id=status></p><small>Developed by Hamato Yoshi · 15 min local session</small>"+
        "<script>const key=location.hash.slice(1);history.replaceState(null,'','/');const statusEl=document.getElementById('status');let busy=false;async function send(c){if(busy)return;if(!key){statusEl.textContent='Scan the QR code again';return}busy=true;try{const r=await fetch('/cmd',{method:'POST',headers:{'X-Tube-Key':key,'Content-Type':'text/plain'},body:c});statusEl.textContent=await r.text()}catch(e){statusEl.textContent='Connection lost. Scan again.'}finally{busy=false}}function openVideo(){let v=document.getElementById('video').value.trim();if(!/^[A-Za-z0-9_-]{11}$/.test(v)){try{let u=new URL(v);if(u.protocol!=='https:'&&u.protocol!=='http:')throw 0;if(u.hostname==='youtu.be')v=u.pathname.split('/')[1];else if(['www.youtube.com','youtube.com','m.youtube.com'].includes(u.hostname))v=u.searchParams.get('v')||u.pathname.match(/^\\/(shorts|live|embed)\\/([^/]+)/)?.[2];else throw 0}catch(e){v=''}}if(/^[A-Za-z0-9_-]{11}$/.test(v||''))send('video:'+v);else statusEl.textContent='Invalid YouTube link'}</script></html>";
}
