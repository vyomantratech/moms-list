package com.vyomantra.momslist;

import org.json.JSONArray;
import org.json.JSONObject;
import org.webrtc.PeerConnection;
import java.util.*;
import java.util.concurrent.*;

/** Optional relay admission. Long-lived Cloudflare secrets never enter the app. */
final class TurnIce {
    static final long WAIT_MS=4500L;
    private static final ExecutorService IO=Executors.newSingleThreadExecutor();
    interface Result {void ready(List<PeerConnection.IceServer> servers);}
    private static final String UUID="[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}";
    private static final String URL="(?:stun:stun\\.cloudflare\\.com:(?:3478|443)|turn:turn\\.cloudflare\\.com:(?:3478|443|80)\\?transport=(?:udp|tcp)|turns:turn\\.cloudflare\\.com:(?:5349|443)\\?transport=tcp)";
    static void fetch(Cloud cloud,String owner,String thread,String call,long expiresAt,Result done){
        if(owner.isEmpty()||!thread.matches(UUID)||(!call.isEmpty()&&!call.matches(UUID))){
            done.ready(Collections.emptyList());return;
        }
        IO.execute(()->{
            List<PeerConnection.IceServer> servers=Collections.emptyList();
            try{
                if(owner.equals(cloud.uid())&&android.os.SystemClock.elapsedRealtime()<expiresAt){
                    String token=cloud.access();
                    if(!owner.equals(cloud.uid())||android.os.SystemClock.elapsedRealtime()>=expiresAt){done.ready(Collections.emptyList());return;}
                    JSONObject data=cloud.request("/functions/v1/turn-credentials",
                        Cloud.obj("thread",thread,"call",call.isEmpty()?JSONObject.NULL:call),token,2000,2500);
                    if(owner.equals(cloud.uid()))servers=parse(data);
                }
            }catch(Exception|LinkageError ignored){/* No relay configured/available: use direct ICE. */}
            done.ready(servers);
        });
    }
    static List<PeerConnection.IceServer> parse(JSONObject data){
        int ttl=data.optInt("ttl");
        JSONArray ice=data.optJSONArray("iceServers");
        if(ttl<60||ttl>1800||ice==null||ice.length()>8)return Collections.emptyList();
        List<PeerConnection.IceServer> servers=new ArrayList<>();
        boolean relay=false;
        for(int i=0;i<ice.length();i++){
            JSONObject item=ice.optJSONObject(i);
            if(item==null)continue;
            JSONArray urls=item.optJSONArray("urls");
            if(urls==null||urls.length()>16)continue;
            List<String> stuns=new ArrayList<>(),turns=new ArrayList<>();
            for(int n=0;n<urls.length();n++){
                String url=urls.optString(n);
                if(!url.matches(URL))continue;
                if(url.startsWith("stun:"))stuns.add(url);else turns.add(url);
            }
            if(!stuns.isEmpty())servers.add(PeerConnection.IceServer.builder(stuns).createIceServer());
            String username=item.optString("username"),credential=item.optString("credential");
            if(!turns.isEmpty()&&!item.isNull("username")&&!item.isNull("credential")&&!username.isEmpty()&&username.length()<=256&&!credential.isEmpty()&&credential.length()<=512){
                servers.add(PeerConnection.IceServer.builder(turns).setUsername(username).setPassword(credential).createIceServer());
                relay=true;
            }
        }
        return relay?servers:Collections.emptyList();
    }
    private TurnIce(){}
}
