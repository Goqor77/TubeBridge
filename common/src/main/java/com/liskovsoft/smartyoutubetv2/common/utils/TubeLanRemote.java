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
    private static final String PAGE=
        "<!doctype html>\n" +
        "<html lang=\"en\"><head><meta charset=\"utf-8\"><meta name=\"viewport\" content=\"width=device-width,initial-scale=1,viewport-fit=cover\"><meta name=\"color-scheme\" content=\"dark\"><title>TubeBridge Connect</title>\n" +
        "<style>\n" +
        "*{box-sizing:border-box}html{color-scheme:dark}body{margin:0;min-height:100vh;min-height:100dvh;background:#080808;color:#f5f5f5;font:16px -apple-system,BlinkMacSystemFont,\"Segoe UI\",sans-serif;-webkit-font-smoothing:antialiased;display:flex;justify-content:center}main{width:100%;max-width:460px;padding: max(32px,env(safe-area-inset-top)) 24px max(28px,env(safe-area-inset-bottom));display:flex;flex-direction:column;gap:25px}.brand{display:flex;align-items:center;justify-content:center;gap:12px;margin-top:18px}.brand svg{width:48px;height:36px;flex:none}.brand h1{font-size:32px;letter-spacing:-1.6px;margin:0;font-weight:750}.sub{text-align:center;color:#a2a2a2;margin:7px 0 0;font-size:13px;letter-spacing:.06em;text-transform:uppercase}.panel{border:1px solid #292929;border-radius:28px;background:#121212;padding:24px 20px;box-shadow:0 12px 36px #0005}.status{display:flex;align-items:center;justify-content:center;gap:8px;color:#bcbcbc;font-size:13px;min-height:20px}.dot{width:8px;height:8px;border-radius:50%;background:#dba44b;flex:none}.status.ok .dot{background:#4ade80;box-shadow:0 0 10px #4ade8050}.status.err .dot{background:#ff5267}.status.ok{color:#8ee7ad}.status.err{color:#ff9ba" +
        "7}.controls{display:flex;align-items:center;justify-content:space-between;gap:10px;margin:28px 0 12px}.control{display:flex;align-items:center;justify-content:center;flex-direction:column;gap:9px;border:1px solid #343434;border-radius:22px;background:#222;color:#fff;width:80px;height:86px;flex:1;max-width:90px}.control svg{width:28px;height:28px}.control span{font-size:12px;color:#bcbcbc}.primary{border:0;border-radius:50%;width:86px;height:86px;flex:none;color:#111;background:#fff;display:grid;place-items:center;box-shadow:0 6px 20px #ffffff12}.primary svg{width:38px;height:38px}button,input{font:inherit;-webkit-tap-highlight-color:transparent}button{cursor:pointer;touch-action:manipulation;transition:transform .15s ease,background .15s ease,opacity .15s ease}button:active{transform:scale(.95)}button:disabled{opacity:.48;cursor:default}button:focus-visible,input:focus-visible{outline:2px solid #ff5366;outline-offset:3px}.hint{text-align:center;color:#969696;font-size:12px;line-height:1.5;margin:14px 0 0}.divider{height:1px;background:#2a2a2a;margin:24px 0}h2{font-size:17px;font-weight:650;margin:0 0 12px}.field{display:flex;align-items:center;background:#202020;border:1px solid #3" +
        "53535;border-radius:15px;padding:0 13px;gap:10px;min-height:54px}.field svg{width:20px;height:20px;flex:none;color:#929292}.field input{width:100%;min-width:0;background:transparent;border:0;color:#fff;font-size:16px;padding:15px 0}.field input::placeholder{color:#929292}.field:focus-within{border-color:#ff3650}.send{display:flex;align-items:center;justify-content:center;gap:10px;background:#ee1635;color:#fff;border:0;border-radius:15px;width:100%;min-height:54px;font-size:16px;font-weight:650;margin-top:12px}.send svg{width:20px;height:20px}.message{min-height:36px;margin:14px 0 0;text-align:center;line-height:1.4;font-size:13px;color:#a9a9a9;overflow-wrap:anywhere}.message.ok{color:#8ee7ad}.message.err{color:#ff9ba7}footer{text-align:center;color:#a0a0a0;font-size:12px;line-height:1.8}footer strong{display:block;color:#d8d8d8;font-size:13px;font-weight:500}.lock{display:inline-block;width:13px;height:13px;vertical-align:-2px;margin-right:4px}@media(max-width:350px){main{padding-left:14px;padding-right:14px}.panel{padding:20px 14px}.primary{width:72px;height:72px}.control{height:74px}.brand h1{font-size:28px}}@media(prefers-reduced-motion:reduce){button{transition:none}}\n" +
        "</style></head><body><main>\n" +
        "<header><div class=\"brand\"><svg viewBox=\"0 0 56 40\" aria-hidden=\"true\"><rect width=\"56\" height=\"40\" rx=\"12\" fill=\"#ff1738\"/><path d=\"M23 10.5 39 20 23 29.5Z\" fill=\"white\"/></svg><h1>TubeBridge</h1></div><p class=\"sub\" id=\"subtitle\">Connect · Web remote</p></header>\n" +
        "<section class=\"panel\" aria-label=\"Playback remote\"><div class=\"status\" id=\"connection\" role=\"status\"><span class=\"dot\"></span><span id=\"connectionText\">Session ready</span></div>\n" +
        "<div class=\"controls\"><button class=\"control\" id=\"back\" type=\"button\" aria-label=\"Seek backward\"><svg viewBox=\"0 0 24 24\" fill=\"none\" stroke=\"currentColor\" stroke-width=\"1.8\" stroke-linecap=\"round\" stroke-linejoin=\"round\" aria-hidden=\"true\"><path d=\"M3 11a9 9 0 1 1 2.7 6.4M3 4v7h7\"/><path d=\"m13 8-4 4 4 4\"/></svg><span id=\"backText\">Back</span></button><button class=\"primary\" id=\"toggle\" type=\"button\" aria-label=\"Play or pause\"><svg viewBox=\"0 0 32 32\" fill=\"currentColor\" aria-hidden=\"true\"><path d=\"M5 6v20l15-10z\"/><rect x=\"21\" y=\"7\" width=\"3\" height=\"18\" rx=\"1\"/><rect x=\"26\" y=\"7\" width=\"3\" height=\"18\" rx=\"1\"/></svg></button><button class=\"control\" id=\"forward\" type=\"button\" aria-label=\"Seek forward\"><svg viewBox=\"0 0 24 24\" fill=\"none\" stroke=\"currentColor\" stroke-width=\"1.8\" stroke-linecap=\"round\" stroke-linejoin=\"round\" aria-hidden=\"true\"><path d=\"M21 11a9 9 0 1 0-2.7 6.4M21 4v7h-7\"/><path d=\"m11 8 4 4-4 4\"/></svg><span id=\"forwardText\">Forward</span></button></div>\n" +
        "<p class=\"hint\" id=\"seekHint\">Uses your TV's 5 or 10 second seek setting.</p><div class=\"divider\"></div>\n" +
        "<h2 id=\"sendTitle\">Send a video</h2><form id=\"videoForm\"><label class=\"field\"><svg viewBox=\"0 0 24 24\" fill=\"none\" stroke=\"currentColor\" stroke-width=\"1.8\" stroke-linecap=\"round\" aria-hidden=\"true\"><path d=\"m10 13 4-4M8 16l-1 1a4 4 0 0 1-6-6l4-4a4 4 0 0 1 6 0M16 8l1-1a4 4 0 0 1 6 6l-4 4a4 4 0 0 1-6 0\" transform=\"translate(1 0) scale(.92)\"/></svg><input id=\"video\" aria-label=\"YouTube link or video ID\" placeholder=\"YouTube link or video ID\" autocomplete=\"off\" autocapitalize=\"none\" spellcheck=\"false\" enterkeyhint=\"go\"></label><button class=\"send\" id=\"send\" type=\"submit\"><svg viewBox=\"0 0 24 24\" fill=\"none\" stroke=\"currentColor\" stroke-width=\"1.8\" stroke-linecap=\"round\" stroke-linejoin=\"round\" aria-hidden=\"true\"><rect x=\"3\" y=\"4\" width=\"18\" height=\"13\" rx=\"2\"/><path d=\"M8 21h8m-4-4v4m-2-13 5 3-5 3z\"/></svg><span id=\"sendText\">Play on TV</span></button></form><p class=\"message\" id=\"message\" role=\"status\" aria-live=\"polite\">Close settings on your TV before using the remote.</p></section>\n" +
        "<footer><strong>Developed by Hamato Yoshi</strong><span id=\"footerText\">15-minute session · Trusted local network only</span><br><span id=\"httpText\">Local HTTP connection (not encrypted)</span></footer>\n" +
        "</main><script>\n" +
        "const key=location.hash.slice(1);history.replaceState(null,'','/');const $=id=>document.getElementById(id);const ru=(navigator.language||'').toLowerCase().startsWith('ru');const tr=(en,rus)=>ru?rus:en;\n" +
        "const text={subtitle:tr('Connect · Web remote','Connect · Веб-пульт'),connectionText:tr('Session ready','Сессия готова'),backText:tr('Back','Назад'),forwardText:tr('Forward','Вперёд'),seekHint:tr(\"Uses your TV's 5 or 10 second seek setting.\",'Шаг перемотки 5 или 10 секунд из настроек ТВ.'),sendTitle:tr('Send a video','Отправить видео'),sendText:tr('Play on TV','Воспроизвести на ТВ'),message:tr('Close settings on your TV before using the remote.','Закрой настройки на телевизоре перед использованием пульта.'),footerText:tr('15-minute session · Trusted local network only','Сессия 15 минут · Только доверенная локальная сеть'),httpText:tr('Local HTTP connection (not encrypted)','Локальное HTTP-соединение (без шифрования)')};Object.keys(text).forEach(id=>$(id).textContent=text[id]);document.documentElement.lang=ru?'ru':'en';$('video').placeholder=tr('YouTube link or video ID','Ссылка YouTube или ID видео');$('video').setAttribute('aria-label',$('video').placeholder);$('back').setAttribute('aria-label',tr('Seek backward','Перемотать назад'));$('forward').setAttribute('aria-label',tr('Seek forward','Перемотать вперёд'));$('toggle').setAttribute('aria-label',tr('Play or pause','Воспроизведе" +
        "ние или пауза'));\n" +
        "let busy=false;const buttons=['back','toggle','forward','send'].map($);function state(kind,label,msg){$('connection').className='status '+kind;$('connectionText').textContent=label;$('message').className='message '+kind;$('message').textContent=msg;}function noKey(){state('err',tr('Session unavailable','Сессия недоступна'),tr('Scan the TV QR code again.','Отсканируй QR-код телевизора заново.'));}if(!/^[a-f0-9]{32}$/.test(key)){noKey();buttons.forEach(b=>b.disabled=true);}\n" +
        "async function send(c){if(busy)return;if(!/^[a-f0-9]{32}$/.test(key)){noKey();return;}busy=true;buttons.forEach(b=>b.disabled=true);state('',tr('Sending command…','Отправка команды…'),'');let timer,controller;try{if(typeof AbortController!=='undefined'){controller=new AbortController();timer=setTimeout(()=>controller.abort(),4500);}const r=await fetch('/cmd',{method:'POST',headers:{'X-Tube-Key':key,'Content-Type':'text/plain'},body:c,signal:controller?controller.signal:undefined});const response=await r.text();if(r.ok&&response==='OK'){state('ok',tr('TV responded','Телевизор ответил'),tr('Command accepted.','Команда принята.'));}else if(r.status===403){noKey();}else{state('err',tr('Command unavailable','Команда недоступна'),response==='Try again'?tr('Try again.','Попробуй ещё раз.'):tr('Open TubeBridge home or player first.','Открой главный экран TubeBridge или плеер.'));}}catch(e){state('err',tr('Connection lost','Соединение потеряно'),tr('Check Wi-Fi or scan the QR code again.','Проверь Wi-Fi или отсканируй QR-код заново.'));}finally{clearTimeout(timer);busy=false;buttons.forEach(b=>b.disabled=false);}}\n" +
        "function videoId(raw){let v=raw.trim();if(/^[A-Za-z0-9_-]{11}$/.test(v))return v;try{const u=new URL(v);if(u.protocol!=='https:'&&u.protocol!=='http:')return '';if(u.hostname==='youtu.be')v=u.pathname.split('/')[1];else if(['www.youtube.com','youtube.com','m.youtube.com'].includes(u.hostname)){const m=u.pathname.match(/^\\/(shorts|live|embed)\\/([^/]+)/);v=u.searchParams.get('v')||(m&&m[2]);}else return '';}catch(e){return '';}return /^[A-Za-z0-9_-]{11}$/.test(v||'')?v:'';}\n" +
        "$('back').addEventListener('click',()=>send('back'));$('toggle').addEventListener('click',()=>send('toggle'));$('forward').addEventListener('click',()=>send('forward'));$('videoForm').addEventListener('submit',e=>{e.preventDefault();const v=videoId($('video').value);if(v)send('video:'+v);else{$('message').className='message err';$('message').textContent=tr('Enter a valid YouTube link or video ID.','Введи корректную ссылку YouTube или ID видео.');}});\n" +
        "</script></body></html>\n";
}
