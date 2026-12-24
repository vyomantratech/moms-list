package com.vyomantra.momslist;

import android.app.*;
import android.content.*;
import android.media.*;
import android.os.*;
import android.view.*;
import android.widget.*;
import org.json.*;
import java.util.*;

final class Calls {
    final MainActivity a;
    private final Handler clock=new Handler(Looper.getMainLooper());
    private AudioPeer peer;
    private LinearLayout bar;
    private Button info;
    private AlertDialog incoming;
    private AudioManager audio;
    private int previousMode,serial;
    private boolean muted,remoteSet,connected,checking,previousSpeaker;
    private long deadline,joined;
    private String callId="",name="",common="",label="";
    private final AudioManager.OnAudioFocusChangeListener focus=change->{
        if(change==AudioManager.AUDIOFOCUS_LOSS)end(true);
        else if(peer!=null)peer.mute(change<0||muted);
    };
    Calls(MainActivity app){a=app;}
    boolean busy(){return peer!=null;}
    void dial(JSONObject person){
        if(person==null||!person.optBoolean("accepted"))return;
        if(busy()||incoming!=null){a.tip("Another call is in progress");return;}
        a.microphone(()->begin(person,null));
    }
    void check(){
        if(a.me.isEmpty()||a.cloud.prefs.getString("access","").isEmpty()||checking||(!a.started&&!busy()))return;
        if(peer!=null&&callId.isEmpty())return;
        int seq=serial;
        checking=true;
        a.chats.run(Cloud.obj("op","ring"),r->{
            checking=false;
            if(seq!=serial)return;
            if(!r.has("id")||(!callId.isEmpty()&&!callId.equals(r.optString("id")))){
                if(peer!=null||incoming!=null)end(false);
                if(a.tab==4&&!a.chats.thread.isEmpty())a.chats.refresh();return;
            }
            if(peer==null){
                if(r.optBoolean("incoming")&&!r.optBoolean("active")&&incoming==null){
                    if(a.started)ring(r);else CallService.ring(a,r);
                }else if(r.optBoolean("active")&&incoming!=null)end(false);
            }else if(r.optBoolean("active")&&!remoteSet){
                remoteSet=true;deadline=now()+r.optInt("seconds")*1000L;
                peer.answer(r.optString("sdp"));label="Connecting";
            }
        },true,()->checking=false);
    }
    long now(){return SystemClock.elapsedRealtime();}
    private void ring(JSONObject r){
        if(r.optInt("seconds")<=0)return;
        a.dismissWelcome();a.notes.stop();callId=r.optString("id");
        Alerts.manager(a).cancel(CallService.INCOMING);
        incoming=new AlertDialog.Builder(a).setTitle("Incoming voice call").setMessage("@"+r.optString("name")+" is calling")
            .setPositiveButton("Answer",(d,w)->{
                incoming=null;
                a.microphone(()->{if(callId.equals(r.optString("id")))begin(null,r);else a.tip("This call has ended");});
            }).setNegativeButton("Decline",(d,w)->end(true)).setOnCancelListener(d->end(true)).show();
        a.root.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
        int seq=serial;
        clock.postDelayed(()->{if(seq==serial&&!busy())end(false);},r.optInt("seconds")*1000L);
    }
    private void begin(JSONObject person,JSONObject ring){
        if(!a.started||busy())return;
        a.notes.stop();
        boolean caller=ring==null;
        String basket=a.room;
        int seq=++serial;
        name=caller?person.optString("title"):ring.optString("name");
        callId=caller?"":ring.optString("id");
        label=caller?"Starting":"Answering";
        remoteSet=!caller;connected=muted=false;deadline=now()+45000;
        try{
            audio=(AudioManager)a.getSystemService(Context.AUDIO_SERVICE);
            previousMode=audio.getMode();previousSpeaker=audio.isSpeakerphoneOn();
            if(audio.requestAudioFocus(focus,AudioManager.STREAM_VOICE_CALL,AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)!=AudioManager.AUDIOFOCUS_REQUEST_GRANTED){
                a.tip("Audio is busy");end(true);return;
            }
            audio.setMode(AudioManager.MODE_IN_COMMUNICATION);
            Intent service=new Intent(a,CallService.class);
            if(Build.VERSION.SDK_INT>=26)a.startForegroundService(service);else a.startService(service);
            peer=new AudioPeer(new AudioPeer.Listener(){
                public void description(String sdp){
                    if(seq!=serial)return;
                    JSONObject p=caller?Cloud.obj("op","dial","thread",person.optString("id"),"sdp",sdp,"basket",basket.isEmpty()?null:basket):
                        Cloud.obj("op","answer","call",callId,"sdp",sdp);
                    a.chats.run(p,r->{
                        if(serial!=seq){
                            if(r.has("id"))hangup(r.optString("id"));
                            return;
                        }
                        if(!r.has("id")){a.tip("This call expired.");end(false);return;}
                        callId=r.optString("id");common=r.optString("basket");
                        label=caller?"Ringing":"Connecting";
                        deadline=now()+r.optInt("seconds")*1000L;
                        check();
                    },false,()->{if(seq==serial)end(true);});
                }
                public void failed(String message){if(seq==serial){a.tip(message);end(true);}}
                public void connected(){if(seq==serial&&!connected){connected=true;joined=now();}}
            });
            controls();tick(seq);peer.start(a,caller?null:ring.optString("sdp"));
        }catch(RuntimeException|LinkageError e){a.tip("Unable to open the microphone on this phone.");end(true);}
    }
    void tick(int seq){
        if(serial!=seq||peer==null)return;
        long left=deadline-now();
        if(left<=0){end(remoteSet);return;}
        long elapsed=(now()-joined)/1000;
        String detail=connected?String.format(Locale.ROOT,"%02d:%02d",elapsed/60,elapsed%60):label;
        info.setText("@"+name+"\n"+detail+(remoteSet&&left<61000?" · "+left/1000+"s left":""));
        if(!callId.isEmpty()&&(!a.events.connected()||!remoteSet||elapsed%10==0))check();
        clock.postDelayed(()->tick(seq),1000);
    }
    private void controls(){
        bar=a.line(false);a.pad(bar,7,3);bar.setBackground(a.glass(a.SOFT,20));
        a.frame.addView(bar,0,new LinearLayout.LayoutParams(-1,-2));
        info=a.put(bar,a.link(name,v->basket()),0,true);info.setMaxLines(2);info.setTextSize(13);
        a.put(bar,a.iconButton("basket","Open shopping list",a.GREEN,v->basket()),0,false);
        a.put(bar,a.iconButton("mic","Mute",a.GREEN,v->{
            if(peer!=null){muted=!muted;peer.mute(muted);v.setContentDescription(muted?"Unmute":"Mute");
                ((ImageButton)v).setImageDrawable(a.symbol(muted?"muted":"mic",muted?a.DANGER:a.GREEN,22));}
        }),0,false);
        a.put(bar,a.iconButton("speaker","Audio output",a.GREEN,v->route()),0,false);
        a.put(bar,a.iconButton("end","End call",a.DANGER,v->end(true)),0,false);
        a.pop(bar);
    }
    void basket(){
        if(common.isEmpty()||common.equals(a.room)){a.screen(0);return;}
        JSONObject g=Alerts.find(a.account,common);
        a.selectRoom(common,g==null?"Shared basket":g.optString("title"));
    }
    void route(){
        try{
            if(Build.VERSION.SDK_INT>=31){
                List<AudioDeviceInfo> choices=audio.getAvailableCommunicationDevices();
                String[] names=new String[choices.size()];
                for(int i=0;i<names.length;i++){
                    AudioDeviceInfo choice=choices.get(i);
                    switch(choice.getType()){
                        case AudioDeviceInfo.TYPE_BUILTIN_SPEAKER:names[i]="Speaker";break;
                        case AudioDeviceInfo.TYPE_BUILTIN_EARPIECE:names[i]="Earpiece";break;
                        default:names[i]=choice.getProductName().toString();
                    }
                }
                new AlertDialog.Builder(a).setTitle("Audio output").setItems(names,(d,i)->{
                    try{if(audio!=null&&!audio.setCommunicationDevice(choices.get(i)))a.tip("Device unavailable");}
                    catch(RuntimeException e){a.tip("Device unavailable");}
                }).show();
            }else{
                new AlertDialog.Builder(a).setTitle("Audio output").setItems(new String[]{"Phone","Speaker","Bluetooth"},(d,i)->{
                    if(audio==null)return;
                    try{
                        if(i==2){audio.setSpeakerphoneOn(false);audio.startBluetoothSco();audio.setBluetoothScoOn(true);}
                        else{audio.stopBluetoothSco();audio.setBluetoothScoOn(false);audio.setSpeakerphoneOn(i==1);}
                    }catch(RuntimeException e){a.tip("Device unavailable");}
                }).show();
            }
        }catch(RuntimeException e){a.tip("Audio routing unavailable");}
    }
    void hangup(String id){
        String owner=a.me;
        Cloud.IO.execute(()->{try{if(owner.equals(a.cloud.uid()))a.cloud.family(Cloud.obj("op","hangup","call",id));}catch(Exception ignored){}});
    }
    void end(boolean notify){
        serial++;clock.removeCallbacksAndMessages(null);checking=false;
        if(notify&&!callId.isEmpty())hangup(callId);
        callId=common="";connected=remoteSet=false;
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
