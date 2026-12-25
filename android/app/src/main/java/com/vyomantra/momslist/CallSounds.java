package com.vyomantra.momslist;

import android.app.NotificationManager;
import android.content.Context;
import android.media.AudioAttributes;
import android.media.AudioManager;
import android.media.Ringtone;
import android.media.RingtoneManager;
import android.media.ToneGenerator;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.Vibrator;
import android.provider.Settings;

/** In-process alert sounds only. All calls occur on the main thread. */
final class CallSounds {
    private final Context context;
    private final AudioManager audio;
    private final Handler timer=new Handler(Looper.getMainLooper());
    private static final AudioAttributes RING_ATTRIBUTES=new AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_NOTIFICATION_RINGTONE)
        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build();
    private Ringtone ringtone;
    private ToneGenerator ringback;
    private final Handler ringbackTimer=new Handler(Looper.getMainLooper());
    // Original call-progress cadence: two short Android ringback bursts, then a pause.
    // No third-party ringtone, melody or audio file is bundled.
    private final Runnable secondBurst=()->playBurst();
    private final Runnable ringbackCycle=new Runnable(){
        @Override public void run(){
            if(ringback==null)return;
            playBurst();
            if(ringback!=null){
                ringbackTimer.postDelayed(secondBurst,460L);
                ringbackTimer.postDelayed(this,2600L);
            }
        }
    };
    private void playBurst(){
        if(ringback==null)return;
        try{if(!ringback.startTone(ToneGenerator.TONE_SUP_RINGTONE,300))stopRingback();}
        catch(RuntimeException e){stopRingback();}
    }
    private Vibrator vibrator;
    private boolean incoming,focusHeld,focused,vibrating;
    private final AudioManager.OnAudioFocusChangeListener focus=change->timer.post(()->{
        if(!incoming)return;
        focused=change==AudioManager.AUDIOFOCUS_GAIN;
        if(focused)update();else stopRingtone();
    });
    private final Runnable tick=new Runnable(){
        public void run(){if(incoming){update();timer.postDelayed(this,1000);}}
    };
    CallSounds(Context c){context=c;audio=(AudioManager)c.getSystemService(Context.AUDIO_SERVICE);}
    void startIncoming(){
        if(incoming)return;
        stop();
        incoming=true;
        try{
            if(audio!=null){
                focusHeld=audio.requestAudioFocus(focus,AudioManager.STREAM_RING,
                    AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)==AudioManager.AUDIOFOCUS_REQUEST_GRANTED;
                focused=focusHeld;
            }
        }catch(RuntimeException ignored){}
        timer.post(tick);
    }
    private void update(){
        if(!incoming||audio==null)return;
        try{
            int mode=audio.getRingerMode();
            NotificationManager nm=(NotificationManager)context.getSystemService(Context.NOTIFICATION_SERVICE);
            // Don't bypass DND manually. Restrict vibration to the system's normal alert mode.
            int filter=nm==null?NotificationManager.INTERRUPTION_FILTER_UNKNOWN:nm.getCurrentInterruptionFilter();
            boolean dnd=filter!=NotificationManager.INTERRUPTION_FILTER_ALL;
            // Ringtone audio uses the system ringtone usage; in priority mode Android applies its own policy.
            boolean audioBlocked=filter==NotificationManager.INTERRUPTION_FILTER_NONE||filter==NotificationManager.INTERRUPTION_FILTER_ALARMS;
            boolean audible=focused&&!audioBlocked&&mode==AudioManager.RINGER_MODE_NORMAL&&audio.getStreamVolume(AudioManager.STREAM_RING)>0;
            if(audible){
                if(ringtone==null){
                    android.net.Uri uri=RingtoneManager.getActualDefaultRingtoneUri(context,RingtoneManager.TYPE_RINGTONE);
                    if(uri!=null)ringtone=RingtoneManager.getRingtone(context,uri);
                    if(ringtone!=null){
                        ringtone.setAudioAttributes(RING_ATTRIBUTES);
                        if(Build.VERSION.SDK_INT>=28)ringtone.setLooping(true);
                    }
                }
                if(ringtone!=null&&!ringtone.isPlaying())ringtone.play();
            }else stopRingtone();
            boolean vibrate=!dnd&&(mode==AudioManager.RINGER_MODE_VIBRATE||
                (mode==AudioManager.RINGER_MODE_NORMAL&&Settings.System.getInt(context.getContentResolver(),Settings.System.VIBRATE_WHEN_RINGING,0)==1));
            if(vibrate&&!vibrating){
                vibrator=(Vibrator)context.getSystemService(Context.VIBRATOR_SERVICE);
                if(vibrator!=null&&vibrator.hasVibrator()){
                    vibrator.vibrate(new long[]{0,450,850},0,RING_ATTRIBUTES);vibrating=true;
                }
            }else if(!vibrate)stopVibration();
        }catch(RuntimeException ignored){}
    }
    void startRingback(){
        if(ringback!=null)return;
        stopIncoming();
        try{
            ringback=new ToneGenerator(AudioManager.STREAM_VOICE_CALL,55);
            ringbackTimer.post(ringbackCycle);
        }catch(RuntimeException ignored){stopRingback();}
    }
    void stopRingback(){
        ringbackTimer.removeCallbacksAndMessages(null);
        if(ringback!=null){
            ToneGenerator old=ringback;ringback=null;
            try{old.stopTone();}catch(RuntimeException ignored){}
            try{old.release();}catch(RuntimeException ignored){}
        }
    }
    private void stopRingtone(){
        if(ringtone!=null){
            try{ringtone.stop();}catch(RuntimeException ignored){}
            ringtone=null;
        }
    }
    private void stopVibration(){
        if(vibrating&&vibrator!=null)try{vibrator.cancel();}catch(RuntimeException ignored){}
        vibrating=false;vibrator=null;
    }
    void stopIncoming(){
        incoming=false;timer.removeCallbacksAndMessages(null);stopRingtone();stopVibration();
        if(focusHeld&&audio!=null)try{audio.abandonAudioFocus(focus);}catch(RuntimeException ignored){}
        focusHeld=focused=false;
    }
    void stop(){stopRingback();stopIncoming();}
}
