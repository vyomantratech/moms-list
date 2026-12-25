package com.vyomantra.momslist;

import android.app.*;
import android.content.*;
import android.media.*;
import android.graphics.Color;
import android.os.*;
import android.view.*;
import android.widget.*;
import org.json.*;
import java.util.*;

final class Calls {
    final MainActivity a;
    private final Handler clock=new Handler(Looper.getMainLooper());
    private AudioPeer peer;
    private CallSounds sounds;
    private JSONObject incomingOffer;
    private CallMotion.IncomingPulse incomingPulse;
    private boolean focusReady;
    private CallSounds sounds(){if(sounds==null)sounds=new CallSounds(a);return sounds;}
    private void silence(){if(sounds!=null)sounds.stop();}
    private void ringback(){if(a.started&&focusReady&&peer!=null&&now()<deadline&&!remoteSet&&!connected&&"Ringing".equals(label))sounds().startRingback();}
    void suspended(){
        if(incomingPulse!=null)incomingPulse.pause();
        silence();
        if(incoming!=null&&incomingOffer!=null&&deadline>now())CallService.ring(a, incomingOffer,deadline-now());
    }
    void resumed(){if(incomingPulse!=null&&!answering&&now()<deadline)incomingPulse.resume();ringback();}
    private LinearLayout bar;
    private Button info;
    private Dialog incoming,expanded,routes;
    private TextView duration;
    private ImageButton compactMic,largeMic;
    private String detail="";
    private boolean answering;
    private AudioManager audio;
    private int previousMode,serial;
    private boolean muted,remoteSet,connected,previousSpeaker,reconnecting;
    private final CallPollGate polls=new CallPollGate();
    private long deadline,joined,connectUntil,answerAckUntil;
    private String callId="",name="",common="",label="";
    private final AudioManager.OnAudioFocusChangeListener focus=change->{
        if(audio==null||peer==null)return;
        focusReady=change==AudioManager.AUDIOFOCUS_GAIN;
        if(change==AudioManager.AUDIOFOCUS_LOSS)end(true);
        else if(peer!=null){
            peer.mute(change<0||muted);
            if(change<0&&sounds!=null)sounds.stopRingback();
            if(focusReady)ringback();
        }
    };
    Calls(MainActivity app){a=app;}
    boolean busy(){return peer!=null||incoming!=null||answering;}
    boolean connectingOrActive(){return peer!=null;}
    boolean hasIncoming(){return incoming!=null;}
    void dial(JSONObject person){
        if(person==null||!person.optBoolean("accepted"))return;
        if(busy()||incoming!=null){a.tip("Another call is in progress");return;}
        a.microphone(()->begin(person,null));
    }
    // Keep signaling independent from chat synchronization and file uploads.
    private interface SignalFailure {void failed(String notice);}
    private void signal(JSONObject data,Chats.Result callback,SignalFailure failed){
        String owner=a.me;
        Cloud.CALL_IO.execute(()->{
            if(owner.isEmpty()||!owner.equals(a.cloud.uid()))return;
            try{
                JSONObject r=a.cloud.family(data);
                a.runOnUiThread(()->{if(owner.equals(a.me)&&!a.isDestroyed())callback.ok(r);});
            }catch(Exception e){
                String reason=e.getMessage();
                String notice="Could not send call signaling. Check your internet connection and try again.";
                if(reason!=null)for(String known:new String[]{"Daily calling allowance reached","Already in another call","Cannot answer","This call ended","Calls require an accepted contact"})
                    if(reason.equals(known)){notice=known;break;}
                final String failure=notice;
                a.runOnUiThread(()->{if(owner.equals(a.me)&&!a.isDestroyed())failed.failed(failure);});
            }
        });
    }
    void check(){
        if(a.me.isEmpty()||a.cloud.prefs.getString("access","").isEmpty()||(!a.started&&!busy()))return;
        if(peer!=null&&callId.isEmpty())return;
        int seq=serial;
        if(!polls.begin(seq))return;
        signal(Cloud.obj("op","ring"),r->{
            if(!polls.finish(seq))return;
            if(!r.has("id")||(!callId.isEmpty()&&!callId.equals(r.optString("id")))){
                if(busy()){if(peer!=null&&!connected)a.tip("The call ended before audio connected.");end(false);}
                if(a.tab==4&&!a.chats.thread.isEmpty())a.chats.refresh();return;
            }
            if(peer==null){
                if(r.optBoolean("incoming")&&!r.optBoolean("active")&&incoming==null&&!answering){
                    if(a.started&&PushRegistration.deviceAwake(a))ring(r);else CallService.ring(a,r);
                }else if(r.optBoolean("active")&&incoming!=null)end(false);
                else if(incoming!=null&&!answering&&now()<deadline){
                    if(a.started&&PushRegistration.deviceAwake(a)){
                        Alerts.manager(a).cancel(CallService.INCOMING);sounds().startIncoming();
                    }else{
                        silence();CallService.ring(a,r,deadline-now());
                    }
                }
            }else if(r.optBoolean("active")&&!remoteSet){
                android.util.Log.i("MLAudio","Remote answer received");
                remoteSet=true;if(sounds!=null)sounds.stopRingback();deadline=now()+r.optInt("seconds")*1000L;
                connectUntil=now()+CallSdp.CONNECTION_MS;label="Connecting audio";peer.answer(r.optString("sdp"));
            }
        },notice->polls.finish(seq));
    }
    /** Only after the visible activity consumed a genuine PendingIntent.
     * Re-read server ring state: an expired/cancelled or other call never
     * triggers a microphone permission prompt or background audio. */
    void notificationAction(PushDelivery.Action command){
        if(command==null||!a.started||!command.owner.equals(a.me)||peer!=null||answering)return;
        String requested=command.call;
        signal(Cloud.obj("op","ring"),r->{
            if(!a.started||!command.owner.equals(a.me)||peer!=null||answering)return;
            if(!requested.equals(r.optString("id"))||!r.optBoolean("incoming")||r.optBoolean("active")||r.optInt("seconds")<=0){
                a.tip("This call has ended.");return;
            }
            if(!command.answer){
                if(incoming!=null&&requested.equals(callId))end(true);else hangup(requested);
                return;
            }
            if(incoming==null)ring(r);
            if(incoming!=null&&requested.equals(callId))answer(incomingOffer);
        },notice->a.tip("Could not check the incoming call. Open chats and try again."));
    }
    long now(){return SystemClock.elapsedRealtime();}
    private String callerName(JSONObject r){
        for(JSONObject person:a.hub.contacts(true))if(person.optString("id").equals(r.optString("thread")))return a.hub.display(person);
        return r.optString("name");
    }
    private void ring(JSONObject r){
        if(r.optInt("seconds")<=0)return;
        a.dismissWelcome();a.notes.stop();callId=r.optString("id");
        PushDelivery.clearIncoming(a);
        name=callerName(r);
        incomingOffer=r;deadline=now()+r.optInt("seconds")*1000L;
        incoming=phone(true,r);sounds().startIncoming();
        int seq=serial;
        clock.postDelayed(()->{if(seq==serial&&peer==null)end(false);},r.optInt("seconds")*1000L);
    }
    private void begin(JSONObject person,JSONObject ring){
        if(!a.started||peer!=null||(ring==null&&incoming!=null))return;
        boolean caller=ring==null;
        long remaining=caller?0:deadline-now();
        long gatherMs=caller?CallSdp.MAX_GATHER_MS:CallSdp.answerGatherBudget(remaining);
        if(!caller&&gatherMs<1000L){a.tip("The incoming call has expired. Ask them to call again.");end(true);return;}
        silence();incomingOffer=null;
        Alerts.manager(a).cancel(CallService.INCOMING);
        a.notes.stop();
        String basket=sharedBasket(a.room);
        int seq=++serial;
        // A status poll from the idle/ringing generation may still be pending.
        // Reset admission for this call before ignoring its stale callback.
        polls.reset(seq);
        name=caller?a.hub.display(person):callerName(ring);
        callId=caller?"":ring.optString("id");
        label=caller?"Preparing call":"Preparing answer";
        remoteSet=!caller;connected=muted=reconnecting=false;connectUntil=answerAckUntil=0;
        if(caller)deadline=now()+45000;
        try{
            audio=(AudioManager)a.getSystemService(Context.AUDIO_SERVICE);
            previousMode=audio.getMode();previousSpeaker=audio.isSpeakerphoneOn();
            if(audio.requestAudioFocus(focus,AudioManager.STREAM_VOICE_CALL,AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)!=AudioManager.AUDIOFOCUS_REQUEST_GRANTED){
                a.tip("Audio is busy");end(true);return;
            }
            focusReady=true;
            audio.setMode(AudioManager.MODE_IN_COMMUNICATION);
            Intent service=new Intent(a,CallService.class);
            if(Build.VERSION.SDK_INT>=26)a.startForegroundService(service);else a.startService(service);
            peer=new AudioPeer(new AudioPeer.Listener(){
                public void description(String sdp){
                    if(seq!=serial)return;
                    if(!caller){
                        if(now()>=deadline){a.tip("The incoming call has expired. Ask them to call again.");end(true);return;}
                        // Server offer expiry is authoritative. A valid answer RPC may
                        // be in flight when the local ring countdown expires.
                        answerAckUntil=now()+24000L;label="Sending answer";
                    }
                    JSONObject p=caller?Cloud.obj("op","dial","thread",person.optString("id"),"sdp",sdp,"basket",basket.isEmpty()?null:basket):
                        Cloud.obj("op","answer","call",callId,"sdp",sdp);
                    signal(p,r->{
                        if(serial!=seq){
                            if(r.has("id"))hangup(r.optString("id"));
                            return;
                        }
                        if(!r.has("id")){a.tip("This call expired.");end(false);return;}
                        callId=r.optString("id");common=r.optString("basket");answerAckUntil=0;
                        label=caller?"Ringing":"Connecting audio";
                        deadline=now()+r.optInt("seconds")*1000L;
                        if(!caller&&!connected){connectUntil=now()+CallSdp.CONNECTION_MS;android.util.Log.i("MLAudio","Answer acknowledged");}
                        ringback();
                        check();
                    },notice->{if(seq==serial){a.tip(notice);end(true);}});
                }
                public void failed(String message){if(seq==serial){a.tip(message);end(true);}}
                public void connected(){if(seq==serial){
                    if(!connected)joined=now();
                    connected=true;reconnecting=false;connectUntil=0;
                    if(sounds!=null)sounds.stopRingback();
                }}
                public void state(String message){if(seq==serial){reconnecting=true;label=message;}}
            });
            controls();tick(seq);
            // Try the optional relay before SDP creation, but never block the UI
            // or wait past the short fallback deadline. Server offer expiry wins.
            startPeer(seq,caller,caller?null:ring.optString("sdp"),caller?person.optString("id"):ring.optString("thread"));
        }catch(RuntimeException|LinkageError e){a.tip("Unable to open the microphone on this phone.");end(true);}
    }
    private void startPeer(int seq,boolean caller,String offer,String thread){
        final AudioPeer current=peer;
        final boolean[] started={false};
        TurnIce.Result ready=servers->{
            if(seq!=serial||peer!=current||started[0])return;
            started[0]=true;
            long budget=caller?CallSdp.MAX_GATHER_MS:CallSdp.answerGatherBudget(deadline-now());
            if(budget<1000L){a.tip("The incoming call has expired. Ask them to call again.");end(true);return;}
            current.start(a,offer,budget,servers);
        };
        long wait=caller?TurnIce.WAIT_MS:Math.min(TurnIce.WAIT_MS,Math.max(0L,deadline-now()-6500L));
        if(wait==0){ready.ready(Collections.emptyList());return;}
        clock.postDelayed(()->ready.ready(Collections.emptyList()),wait);
        // A late or failed credential request cannot restart or resurrect a call.
        TurnIce.fetch(a.cloud,a.me,thread,caller?"":callId,now()+wait,servers->a.runOnUiThread(()->ready.ready(servers)));
    }
    void tick(int seq){
        if(serial!=seq||peer==null)return;
        long left=Math.max(deadline,answerAckUntil)-now();
        if(left<=0){
            if(!connected)a.tip(remoteSet?"The call expired during setup. Try again.":"No answer. Try calling again.");
            end(true);return;
        }
        if(!connected&&connectUntil>0&&now()>=connectUntil){
            a.tip("Audio could not connect. Try both phones on the same Wi-Fi or another network.");end(true);return;
        }
        long elapsed=(now()-joined)/1000;
        detail=connected?(reconnecting?label+" · ":"")+String.format(Locale.ROOT,"%02d:%02d",elapsed/60,elapsed%60):label;
        detail+=remoteSet&&answerAckUntil==0&&left<61000?" · "+left/1000+"s left":"";
        info.setText("Return to call  ·  "+detail);
        if(duration!=null)duration.setText(detail);
        if(!callId.isEmpty()&&(!connected||reconnecting||!a.events.connected()||elapsed%10==0))check();
        clock.postDelayed(()->tick(seq),1000);
    }
    private ImageButton key(LinearLayout parent,String glyph,String text,int color,Runnable action){
        LinearLayout tile=a.put(parent,a.line(true),0,true);tile.setGravity(Gravity.CENTER_HORIZONTAL);
        LinearLayout center=a.put(tile,a.line(false),0,false);center.setGravity(Gravity.CENTER);
        ImageButton b=a.put(center,a.iconButton(glyph,text,Color.WHITE,v->action.run()),0,false);
        a.square(b,62);a.ripple(b,a.bg(color,32));b.setImageDrawable(a.symbol(glyph,Color.WHITE,26));
        CallMotion.responsive(a,b);
        a.centered(tile,text,13,a.SNOW,true,10);return b;
    }
    private void answer(JSONObject ring){
        if(answering||incoming==null)return;
        answering=true;if(incomingPulse!=null)incomingPulse.pause();silence();int seq=serial;
        a.microphone(()->{
            if(seq!=serial||incoming==null||!callId.equals(ring.optString("id"))){a.tip("This call has ended");return;}
            if(now()>=deadline){a.tip("This call has ended");end(true);return;}
            answering=false;silence();incoming.dismiss();incoming=null;
            if(a.started)begin(null,ring);else end(true);
        });
    }
    void denied(){
        if(answering){answering=false;if(incoming!=null&&a.started&&now()<deadline){if(incomingPulse!=null)incomingPulse.resume();sounds().startIncoming();}}
    }
    private Dialog phone(boolean ringing,JSONObject offer){
        a.keyboard(a.getCurrentFocus());
        Dialog d=new Dialog(a,android.R.style.Theme_Material_NoActionBar);
        ScrollView scroll=new ScrollView(a);scroll.setFillViewport(true);
        LinearLayout p=a.line(true);scroll.addView(p);a.pad(p,18,38);
        p.setBackground(new android.graphics.drawable.GradientDrawable(android.graphics.drawable.GradientDrawable.Orientation.TOP_BOTTOM,
            new int[]{a.BANNER,a.berry?0xff260e18:0xff0a2421}));
        a.centered(p,"momlist",17,a.SNOW,true,6);
        a.put(p,new Space(a),0,true).getLayoutParams().height=0;
        LinearLayout center=a.put(p,a.line(false),14,false);center.setGravity(Gravity.CENTER);
        if(ringing){
            CallMotion.IncomingPulse pulse=new CallMotion.IncomingPulse(a);
            center.addView(pulse,new LinearLayout.LayoutParams(a.dp(156),a.dp(156)));
            a.hub.avatar(pulse,name,108,false);incomingPulse=pulse;
            d.setOnDismissListener(v->{pulse.pause();if(incomingPulse==pulse)incomingPulse=null;});
        }else a.hub.avatar(center,name,108,false);
        a.heavy(a.centered(p,name,31,a.SNOW,true,20));
        TextView state=a.centered(p,ringing?"Incoming voice call":detail.isEmpty()?label:detail,18,a.SNOW,false,9);
        if(!ringing)duration=state;
        a.put(p,new Space(a),0,true).getLayoutParams().height=0;
        LinearLayout controls=a.put(p,a.line(false),22,false);
        if(ringing){
            key(controls,"end","Decline",0xffcf3048,()->end(true));
            key(controls,"call","Answer",0xff11875e,()->answer(offer));
            d.setOnCancelListener(v->end(true));
        }else{
            largeMic=key(controls,muted?"muted":"mic",muted?"Unmute":"Mute",0x30ffffff,this::mute);
            key(controls,"end","End call",0xffcf3048,()->end(true));
            key(controls,"speaker","Audio",0x30ffffff,this::route);
            LinearLayout tools=a.put(p,a.line(false),22,false);
            Button list=a.put(tools,a.button("Shopping list",0x23ffffff,v->{d.dismiss();basket();}),0,true);
            Button hide=a.put(tools,a.button("Minimize",0x23ffffff,v->d.dismiss()),10,true);
            list.setTextColor(a.SNOW);hide.setTextColor(a.SNOW);
            d.setOnDismissListener(v->{if(expanded==d){expanded=null;duration=null;largeMic=null;}});
        }
        d.setContentView(scroll);d.show();d.getWindow().setLayout(-1,-1);d.getWindow().setStatusBarColor(a.BANNER);
        if(ringing&&incomingPulse!=null)incomingPulse.resume();return d;
    }
    private void mute(){
        if(peer==null)return;
        muted=!muted;peer.mute(muted);
        for(ImageButton button:new ImageButton[]{compactMic,largeMic}){
            if(button==null)continue;
            button.setImageDrawable(a.symbol(muted?"muted":"mic",muted?0xffffb5af:Color.WHITE,24));
            button.setContentDescription(muted?"Unmute":"Mute");
            if(button==largeMic){
                LinearLayout tile=(LinearLayout)button.getParent().getParent();
                ((TextView)tile.getChildAt(1)).setText(muted?"Unmute":"Mute");
            }
        }
    }
    private void controls(){
        bar=a.line(false);a.pad(bar,6,0);bar.setBackgroundColor(a.BANNER);
        a.frame.addView(bar,0,new LinearLayout.LayoutParams(-1,-2));
        info=a.put(bar,a.link(name,v->{if(peer!=null&&expanded==null)expanded=phone(false,null);}),0,true);
        info.setTextSize(14);info.setTextColor(a.SNOW);a.withIcon(info,"call",a.SNOW);
        compactMic=a.put(bar,a.iconButton("mic","Mute",Color.WHITE,v->mute()),0,false);
        a.put(bar,a.iconButton("end","End call",0xffffc3b9,v->end(true)),0,false);
        if(a.chats.dial!=null&&!a.chats.room.optBoolean("group"))a.chats.dial.setVisibility(View.GONE);
        expanded=phone(false,null);
    }
    void basket(){
        if(common.isEmpty()||common.equals(a.room)){a.screen(0);return;}
        JSONObject g=Alerts.find(a.account,common);
        a.selectRoom(common,g==null?"Shared basket":g.optString("title"));
    }
    void route(){
        if(audio==null)return;
        LinearLayout p=a.line(true);Dialog d=a.sheet(p);routes=d;
        a.heavy(a.put(p,a.label("Audio output",22,a.INK,true),0,false));
        try{
            if(Build.VERSION.SDK_INT>=31){
                AudioDeviceInfo current=audio.getCommunicationDevice();
                List<AudioDeviceInfo> choices=audio.getAvailableCommunicationDevices();
                if(choices.isEmpty())a.put(p,a.label("No outputs available",15,a.MUTED,false),14,false);
                for(AudioDeviceInfo choice:choices){
                    String title;
                    switch(choice.getType()){
                        case AudioDeviceInfo.TYPE_BUILTIN_SPEAKER:title="Speaker";break;
                        case AudioDeviceInfo.TYPE_BUILTIN_EARPIECE:title="Earpiece";break;
                        default:title=String.valueOf(choice.getProductName());
                    }
                    boolean selected=current!=null&&current.getId()==choice.getId();
                    a.menuAction(d,p,selected?"check":"speaker",title,()->{
                        try{if(audio!=null&&!audio.setCommunicationDevice(choice))a.tip("Device unavailable");}
                        catch(RuntimeException ex){a.tip("Device unavailable");}
                    },false);
                }
            }else{
                boolean bluetooth=false;
                for(AudioDeviceInfo device:audio.getDevices(AudioManager.GET_DEVICES_OUTPUTS))
                    if(device.getType()==AudioDeviceInfo.TYPE_BLUETOOTH_SCO)bluetooth=true;
                for(int i=0;i<(bluetooth?3:2);i++){
                    int id=i;boolean selected=id==(audio.isBluetoothScoOn()?2:audio.isSpeakerphoneOn()?1:0);
                    a.menuAction(d,p,selected?"check":"speaker",i==0?"Phone":i==1?"Speaker":"Bluetooth",()->{
                        if(audio==null)return;
                        try{
                            if(id==2){audio.setSpeakerphoneOn(false);audio.startBluetoothSco();audio.setBluetoothScoOn(true);}
                            else{audio.stopBluetoothSco();audio.setBluetoothScoOn(false);audio.setSpeakerphoneOn(id==1);}
                        }catch(RuntimeException e){a.tip("Device unavailable");}
                    },false);
                }
            }
            a.put(p,a.link("Done",v->d.dismiss()),8,false);
        }catch(RuntimeException e){d.dismiss();a.tip("Audio routing unavailable");}
    }
    private static String sharedBasket(String value){
        // Local lists have local.* IDs, but the server accepts only UUID baskets.
        try{return UUID.fromString(value).toString();}catch(RuntimeException ignored){return "";}
    }
    void hangup(String id){
        String owner=a.me;
        Cloud.CALL_IO.execute(()->{try{if(owner.equals(a.cloud.uid()))a.cloud.family(Cloud.obj("op","hangup","call",id));}catch(Exception ignored){}});
    }
    void end(boolean notify){
        serial++;clock.removeCallbacksAndMessages(null);polls.reset(serial);
        silence();incomingOffer=null;focusReady=false;
        if(incomingPulse!=null){incomingPulse.pause();incomingPulse=null;}
        if(notify&&!callId.isEmpty())hangup(callId);
        callId=common=detail="";connected=remoteSet=answering=reconnecting=false;connectUntil=answerAckUntil=0;
        if(routes!=null){routes.dismiss();routes=null;}
        if(expanded!=null){expanded.dismiss();expanded=null;}
        duration=null;compactMic=largeMic=null;
        if(a.chats.dial!=null)a.chats.dial.setVisibility(View.VISIBLE);
        if(incoming!=null){incoming.dismiss();incoming=null;}
        if(bar!=null){a.frame.removeView(bar);bar=null;}
        if(peer!=null){peer.close();peer=null;}
        if(audio!=null){
            try{
                if(Build.VERSION.SDK_INT>=31)audio.clearCommunicationDevice();
                else{audio.stopBluetoothSco();audio.setBluetoothScoOn(false);audio.setSpeakerphoneOn(previousSpeaker);}
                audio.setMode(previousMode);audio.abandonAudioFocus(focus);
            }catch(RuntimeException ignored){}
            audio=null;
        }
        a.stopService(new Intent(a,CallService.class));Alerts.manager(a).cancel(CallService.INCOMING);
        if(!a.started)a.events.stop();
        if(a.started&&!a.chats.thread.isEmpty())a.chats.refresh();
    }
}
