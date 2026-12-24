package com.vyomantra.momslist;

import android.app.*;
import android.content.*;
import android.graphics.*;
import android.media.*;
import android.os.*;
import android.view.*;
import android.widget.*;
import android.util.Base64;
import java.io.*;
import java.util.*;

/** Short AAC notes. Files live in private cache only while capturing or playing. */
final class VoiceNotes {
    interface Send {void send(String data);}
    private final MainActivity a;
    private MediaRecorder recorder;
    private MediaPlayer player;
    private File file;
    private Dialog dialog;
    private long start;
    private boolean locked;
    private final Handler ticks=new Handler(Looper.getMainLooper());
    VoiceNotes(MainActivity owner){a=owner;}
    static final class Meter extends View {
        final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
        final float[] peaks=new float[42];
        Meter(MainActivity a){super(a);paint.setColor(a.GREEN);paint.setStrokeCap(Paint.Cap.ROUND);}
        void add(int amplitude){
            System.arraycopy(peaks,1,peaks,0,41);
            peaks[41]=Math.min(1,(float)Math.sqrt(amplitude/20000.0));invalidate();
        }
        @Override protected void onDraw(Canvas c){
            float w=getWidth()/43f,y=getHeight()/2f;paint.setStrokeWidth(w*.46f);
            for(int i=0;i<42;i++){float h=Math.max(2,y*.85f*peaks[i]);c.drawLine(w*(i+1),y-h,w*(i+1),y+h,paint);}
        }
    }
    void stop(){
        ticks.removeCallbacksAndMessages(null);
        if(recorder!=null){
            try{recorder.stop();}catch(Exception ignored){}
            recorder.release();recorder=null;
        }
        if(player!=null){player.release();player=null;}
        if(file!=null){file.delete();file=null;}
        if(dialog!=null){Dialog d=dialog;dialog=null;d.dismiss();}
    }
    void record(String title,Send send){
        if(a.calls.busy()){a.tip("End the call before recording a voice note.");return;}
        a.microphone(()->sheet(title,send));
    }
    private void sheet(String title,Send send){
        stop();locked=false;
        LinearLayout p=a.line(true);a.pad(p,20,12);
        Meter meter=a.put(p,new Meter(a),4,false);meter.getLayoutParams().height=a.dp(52);
        TextView status=a.centered(p,"Up to 45 seconds",16,a.INK,true,6);
        Button hold=a.put(p,a.button("Hold to record",a.GREEN,v->{}),12,false);
        TextView help=a.centered(p,"Slide left to cancel  ·  Up to lock",13,a.MUTED,false,10);
        LinearLayout controls=a.put(p,a.line(false),14,false);
        a.put(controls,a.button("Cancel",a.WASH,v->stop()),0,true);
        Button finish=a.put(controls,a.button("Save note",a.SOFT,v->finish(send)),8,true);
        finish.setEnabled(false);
        dialog=new AlertDialog.Builder(a).setTitle(title).setView(p).setOnCancelListener(d->stop()).show();
        Runnable tick=new Runnable(){public void run(){
            if(recorder==null)return;
            int elapsed=(int)((SystemClock.elapsedRealtime()-start)/1000);
            status.setText((locked?"Locked   ·   ":"")+elapsed+" / 45 s");
            if(elapsed>=45){finish(send);return;}
            try{meter.add(recorder.getMaxAmplitude());}catch(RuntimeException ignored){}
            ticks.postDelayed(this,90);
        }};
        Runnable begin=()->{
            if(recorder!=null)return;
            try{
                file=File.createTempFile("note-",".m4a",a.getCacheDir());
                recorder=new MediaRecorder();
                recorder.setAudioSource(MediaRecorder.AudioSource.MIC);
                recorder.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4);
                recorder.setAudioEncoder(MediaRecorder.AudioEncoder.AAC);
                recorder.setAudioSamplingRate(16000);recorder.setAudioChannels(1);recorder.setAudioEncodingBitRate(20000);
                recorder.setOutputFile(file.getPath());recorder.prepare();recorder.start();
                start=SystemClock.elapsedRealtime();hold.setText("Recording…");finish.setEnabled(true);
                hold.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);tick.run();
            }catch(Exception e){stop();a.tip("Microphone unavailable. Close other recording apps and retry.");}
        };
        hold.setOnClickListener(v->{locked=true;begin.run();});
        hold.setOnTouchListener(new View.OnTouchListener(){
            float x,y;
            public boolean onTouch(View v,MotionEvent e){
                if(locked)return true;
                switch(e.getActionMasked()){
                    case MotionEvent.ACTION_DOWN:x=e.getRawX();y=e.getRawY();begin.run();break;
                    case MotionEvent.ACTION_MOVE:
                        if(x-e.getRawX()>a.dp(65)){stop();return true;}
                        if(y-e.getRawY()>a.dp(48)){
                            locked=true;help.setText("Hands free · tap Save note to finish");
                            v.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
                        }break;
                    case MotionEvent.ACTION_UP:finish(send);break;
                    case MotionEvent.ACTION_CANCEL:stop();break;
                }
                return true;
            }
        });
    }
    private void finish(Send send){
        if(recorder==null)return;
        String note=null;
        try{
            recorder.stop();recorder.release();recorder=null;
            if(SystemClock.elapsedRealtime()-start<450||file.length()<200||file.length()>133000)throw new IOException();
            byte[] bytes=new byte[(int)file.length()];
            try(DataInputStream in=new DataInputStream(new FileInputStream(file))){in.readFully(bytes);}
            note=Base64.encodeToString(bytes,Base64.NO_WRAP);
        }catch(Exception e){a.tip("Hold a little longer or try a shorter note.");}
        stop();if(note!=null)send.send(note);
    }
    void play(String data){
        if(a.calls.busy()){a.tip("Finish your call before playing a note.");return;}
        stop();
        try{
            if(data.length()>180000)throw new IOException();
            file=File.createTempFile("play-",".m4a",a.getCacheDir());
            try(FileOutputStream out=new FileOutputStream(file)){out.write(Base64.decode(data,Base64.DEFAULT));}
            player=new MediaPlayer();player.setDataSource(file.getPath());player.prepare();
            LinearLayout p=a.line(true);a.pad(p,18,12);
            SeekBar seek=a.put(p,new SeekBar(a),8,false);seek.setMax(player.getDuration());
            seek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
                public void onProgressChanged(SeekBar v,int n,boolean byUser){if(player!=null&&byUser)player.seekTo(n);}
                public void onStartTrackingTouch(SeekBar b){} public void onStopTrackingTouch(SeekBar b){}
            });
            LinearLayout row=a.put(p,a.line(false),10,false);
            Button toggle=a.put(row,a.button("Pause",a.GREEN,v->{
                if(player==null)return;
                if(player.isPlaying()){player.pause();((Button)v).setText("Play");}
                else{player.start();((Button)v).setText("Pause");}
            }),0,true);
            a.put(row,a.button("1×",a.SOFT,v->{
                if(player==null)return;
                try{
                    float speed=player.getPlaybackParams().getSpeed();
                    speed=speed<1.4f?1.5f:speed<1.9f?2f:1f;
                    player.setPlaybackParams(player.getPlaybackParams().setSpeed(speed));
                    ((Button)v).setText(speed+"×");toggle.setText("Pause");
                }catch(Exception e){a.tip("Speed control unavailable");}
            }),8,true);
            dialog=new AlertDialog.Builder(a).setTitle("Voice note").setView(p).setPositiveButton("Done",(d,w)->stop()).setOnCancelListener(d->stop()).show();
            player.setOnCompletionListener(v->{v.seekTo(0);toggle.setText("Play");});
            player.setOnErrorListener((v,what,extra)->{stop();a.tip("Playback failed");return true;});
            player.start();
            ticks.post(new Runnable(){public void run(){
                if(player!=null){seek.setProgress(player.getCurrentPosition());ticks.postDelayed(this,200);}
            }});
        }catch(Exception e){stop();a.tip("Couldn't play this note.");}
    }
}
