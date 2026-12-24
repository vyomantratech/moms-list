package com.vyomantra.momslist;

import android.os.*;
import okhttp3.*;
import org.json.*;
import java.util.concurrent.TimeUnit;

/** A private invalidation stream. Lists, messages and call SDP never travel on this bus. */
final class FamilyEvents {
    interface Listener { void onChange(String event,String thread); }
    private static final OkHttpClient CLIENT=new OkHttpClient.Builder()
        .pingInterval(25,TimeUnit.SECONDS).readTimeout(0,TimeUnit.SECONDS).build();
    private final Handler main=new Handler(Looper.getMainLooper());
    private final Cloud cloud;
    private final Listener listener;
    private WebSocket current;
    private String user="";
    private int attempt,epoch;
    private long ref;
    private boolean ready;
    FamilyEvents(Cloud c,Listener l){cloud=c;listener=l;}
    boolean connected(){return ready;}
    void start(){
        if(user.equals(cloud.uid())||Cloud.KEY.isEmpty())return;
        stop();user=cloud.uid();if(!user.isEmpty())connect();
    }
    void stop(){
        epoch++;user="";attempt=0;ready=false;main.removeCallbacksAndMessages(null);
        if(current!=null)current.cancel();current=null;
    }
    void retry(int seq){
        if(seq!=epoch||user.isEmpty())return;
        epoch++;ready=false;main.removeCallbacksAndMessages(null);
        if(current!=null)current.cancel();current=null;
        main.postDelayed(this::connect,Math.min(30000,1500L<<Math.min(attempt++,5)));
    }
    void beat(int seq){
        if(epoch!=seq||current==null)return;
        if(!current.send(Cloud.obj("topic","phoenix","event","heartbeat","payload",new JSONObject(),"ref","h"+(++ref)).toString())){
            retry(seq);return;
        }
        main.postDelayed(()->beat(seq),24000);
    }
    private void connect(){
        final String id=user;
        final int seq=++epoch;
        if(id.isEmpty())return;
        Cloud.IO.execute(()->{
            try{
                String jwt=cloud.access();
                main.post(()->{
                    if(seq!=epoch||!id.equals(cloud.uid()))return;
                    Request req=new Request.Builder().url(Cloud.BASE.replace("https://","wss://")+"/realtime/v1/websocket?apikey="+Cloud.KEY+"&vsn=1.0.0").build();
                    current=CLIENT.newWebSocket(req,new WebSocketListener(){
                        @Override public void onOpen(WebSocket ws,Response r){
                            JSONObject config=Cloud.obj("broadcast",Cloud.obj("self",false,"ack",false),"presence",Cloud.obj("enabled",false,"key",""),"postgres_changes",new JSONArray(),"private",true);
                            ws.send(Cloud.obj("topic","realtime:ml:"+id,"event","phx_join","payload",Cloud.obj("config",config,"access_token",jwt),"ref","1","join_ref","1").toString());
                        }
                        @Override public void onMessage(WebSocket ws,String msg){
                            main.post(()->{
                                if(seq!=epoch||!id.equals(cloud.uid()))return;
                                try{
                                    JSONObject j=new JSONObject(msg),p=j.getJSONObject("payload");
                                    switch(j.optString("event")){
                                        case "phx_reply":
                                            if(!"1".equals(j.optString("ref")))break;
                                            if(!"ok".equals(p.optString("status"))){retry(seq);return;}
                                            ready=true;attempt=0;beat(seq);listener.onChange("resume","");break;
                                        case "broadcast":
                                            JSONObject d=p.getJSONObject("payload");
                                            listener.onChange(d.optString("kind"),d.optString("thread"));break;
                                        case "phx_close":case "phx_error":retry(seq);break;
                                    }
                                }catch(JSONException ignored){}
                            });
                        }
                        @Override public void onFailure(WebSocket w,Throwable e,Response r){main.post(()->retry(seq));}
                        @Override public void onClosing(WebSocket w,int code,String msg){main.post(()->retry(seq));}
                    });
                    main.postDelayed(()->{if(!ready)retry(seq);},12000);
                    main.postDelayed(()->retry(seq),Math.max(60000,cloud.prefs.getLong("expires",0)-System.currentTimeMillis()-60000));
                });
            }catch(Exception e){main.post(()->retry(seq));}
        });
    }
}
