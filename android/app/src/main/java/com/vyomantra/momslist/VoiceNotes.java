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
    private boolean locked,prepared,completed,playRequested;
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
        ticks.removeCallbacksAndMessages(null);playId++;requested="";prepared=completed=playRequested=false;
        if(active!=null){active.paint(false);active.seek.setProgress(0);active.seek.setEnabled(false);active.clock.setText("Voice note");active.speed.setText("1×");active.speed.setEnabled(false);active=null;}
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
        a.heavy(a.put(p,a.label(title,22,a.INK,true),0,false));
        Meter meter=a.put(p,new Meter(a),4,false);meter.getLayoutParams().height=a.dp(52);
        TextView status=a.centered(p,"Up to 45 seconds",16,a.INK,true,6);
        Button hold=a.put(p,a.button("Hold to record",a.GREEN,v->{}),12,false);
        TextView help=a.centered(p,"Slide left to cancel  ·  Up to lock",13,a.MUTED,false,10);
        LinearLayout controls=a.put(p,a.line(false),14,false);
        a.put(controls,a.button("Cancel",a.WASH,v->stop()),0,true);
        Button finish=a.put(controls,a.button("Save note",a.SOFT,v->finish(send)),8,true);
        finish.setEnabled(false);
        dialog=a.sheet(p);dialog.setOnCancelListener(d->stop());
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
    interface Load {void request(Send done);}
    /** An elapsed-time timeline, not a fabricated amplitude waveform. */
    static final class Timeline extends SeekBar {
        private final Paint ink=new Paint(Paint.ANTI_ALIAS_FLAG);
        private final int played,unplayed;
        Timeline(MainActivity a){
            super(a);played=a.GREEN;unplayed=0x44000000|(a.GREEN&0xffffff);
            android.content.res.ColorStateList clear=android.content.res.ColorStateList.valueOf(Color.TRANSPARENT);
            setProgressTintList(clear);setProgressBackgroundTintList(clear);
            setSecondaryProgressTintList(clear);
        }
        @Override protected synchronized void onDraw(Canvas canvas){
            float left=getPaddingLeft(),right=getWidth()-getPaddingRight(),width=right-left;
            int n=24;float unit=width/n,gap=Math.min(unit*.32f,4*getResources().getDisplayMetrics().density);
            float height=6*getResources().getDisplayMetrics().density,top=getHeight()/2f-height/2f;
            float progress=(getMax()==0?0f:(float)getProgress()/getMax())*width;
            boolean rtl=getLayoutDirection()==View.LAYOUT_DIRECTION_RTL;
            if(width>0)for(int i=0;i<n;i++){
                float start=i*unit+gap/2,end=(i+1)*unit-gap/2;
                float l=rtl?right-end:left+start,r=rtl?right-start:left+end;
                ink.setColor(unplayed);canvas.drawRoundRect(l,top,r,top+height,height/2,height/2,ink);
                float amount=Math.max(0,Math.min(end-start,progress-start));
                if(amount>0){
                    ink.setColor(played);
                    canvas.drawRoundRect(rtl?r-amount:l,top,rtl?r:l+amount,top+height,height/2,height/2,ink);
                }
            }
            super.onDraw(canvas); // Keep the native thumb, seek gestures and accessibility.
        }
    }
    private Row active;
    private String requested="";
    private int playId;
    private final Runnable playbackTick=new Runnable(){
        public void run(){
            if(player==null||active==null||!prepared)return;
            if(!a.started||!active.button.isAttachedToWindow()){detachPlayer();return;}
            try{
                active.update();
                // MediaPlayer.isPlaying() can briefly lag start() on a busy device.
                // Keep polling while play is requested; position still comes only from the player.
                if(player!=null&&playRequested&&!completed)ticks.postDelayed(this,a.motion()?120L:240L);
            }catch(RuntimeException e){stop();a.tip("Playback failed");}
        }
    };
    private void refreshPlayback(){
        ticks.removeCallbacks(playbackTick);
        playbackTick.run();
    }
    private final class Row {
        String id;
        ImageButton button;
        SeekBar seek;
        TextView clock;
        Button speed;
        float rate=1;
        boolean scrubbing,painted,playingIcon;
        Row(String key){id=key;}
        void paint(boolean playing){
            if(painted&&playingIcon==playing)return;
            painted=true;playingIcon=playing;
            button.setImageDrawable(a.symbol(playing?"pause":"play",a.GREEN,28));
            button.setContentDescription(playing?"Pause voice note":"Play voice note");
        }
        void update(){
            if(player==null||active!=this||!prepared)return;
            int duration=player.getDuration(),n=completed?duration:player.getCurrentPosition();
            n=Math.max(0,Math.min(n,duration));
            seek.setMax(Math.max(duration,1));seek.setEnabled(true);
            if(!scrubbing){seek.setProgress(n);showTime(n,duration);}
            paint(playRequested&&!completed);
            String speedText=rate==1?"1×":rate==2?"2×":"1.5×";
            if(!speedText.contentEquals(speed.getText()))speed.setText(speedText);
            speed.setEnabled(true);
        }
        void showTime(int n,int duration){
            String caption=format(n)+" / "+format(duration);
            if(!caption.contentEquals(clock.getText()))clock.setText(caption);
        }
    }
    String format(int ms){return String.format(Locale.ROOT,"%d:%02d",ms/60000,ms/1000%60);}
    void finishBinding(){
        if(active!=null&&!active.button.isAttachedToWindow())detachPlayer();
    }
    void detachPlayer(){if(player!=null||!requested.isEmpty())stop();}
    ImageButton inline(LinearLayout parent,String id,Load load){
        LinearLayout box=a.put(parent,a.line(true),0,false);
        box.setMinimumWidth(a.dp(Math.min(218,a.getResources().getConfiguration().screenWidthDp-125)));
        Row r=new Row(id);
        LinearLayout top=a.put(box,a.line(false),0,false);
        r.button=a.put(top,a.iconButton("play","Play voice note",a.GREEN,b->{
            if(a.calls.busy()||recorder!=null){a.tip("Finish the call or recording first.");return;}
            if(active==r&&player!=null){
                if(!prepared)return;
                try{
                    if(playRequested){playRequested=false;player.pause();}
                    else{if(completed){completed=false;player.seekTo(0);}playRequested=true;player.start();}
                    refreshPlayback();
                }catch(RuntimeException e){stop();a.tip("Playback failed");}
                return;
            }
            if(id.equals(requested))return;
            if(id.equals("item")&&player==null){playId++;}else stop();
            requested=id;int seq=playId;
            r.clock.setText("Loading…");
            ticks.postDelayed(()->{if(seq==playId&&requested.equals(id)){requested="";r.clock.setText("Tap to retry");}},12000);
            load.request(data->{
                if(seq!=playId||!id.equals(requested))return;
                requested="";
                if(!r.button.isAttachedToWindow()||a.calls.busy()||!a.started){
                    android.util.Log.i("MLAudio","Voice note load discarded: row detached or activity unavailable");return;
                }
                startPlayer(r,data);
            });
        }),0,false);
        r.paint(false);
        r.seek=a.put(top,new Timeline(a),0,true);
        r.seek.setContentDescription("Voice position");r.seek.setMinimumHeight(a.dp(44));r.seek.setEnabled(false);
        r.seek.setThumbTintList(android.content.res.ColorStateList.valueOf(a.GREEN));
        r.seek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
            public void onProgressChanged(SeekBar bar,int n,boolean user){
                if(user&&active==r&&player!=null&&prepared){
                    try{completed=false;player.seekTo(n);r.showTime(n,player.getDuration());}
                    catch(RuntimeException e){stop();a.tip("Playback failed");}
                }
            }
            public void onStartTrackingTouch(SeekBar b){r.scrubbing=true;}
            public void onStopTrackingTouch(SeekBar b){r.scrubbing=false;}
        });
        LinearLayout bottom=a.put(box,a.line(false),0,false);
        r.clock=a.put(bottom,a.label("Voice note",13,a.INK,true),8,true);
        r.speed=a.put(bottom,a.link("1×",b->{
            if(player==null||active!=r||!prepared)return;
            try{
                boolean playing=playRequested;float rate=r.rate==1?1.5f:r.rate==1.5f?2f:1f;
                player.setPlaybackParams(player.getPlaybackParams().setSpeed(rate));
                if(!playing)player.pause();
                r.rate=rate;refreshPlayback();
            }catch(Exception ex){a.tip("Playback speed unavailable");}
        }),3,false);
        r.speed.setEnabled(false);r.speed.setMinHeight(a.dp(36));r.speed.setMinimumHeight(a.dp(36));
        if(active!=null&&active.id.equals(id)&&player!=null){
            r.rate=active.rate;active=r;
            if(prepared)r.update();else r.clock.setText("Loading…");
        }
        return r.button;
    }
    void startPlayer(Row row,String data){
        try{
            if(data.length()>180000)throw new IOException();
            file=File.createTempFile("play-",".m4a",a.getCacheDir());
            try(FileOutputStream out=new FileOutputStream(file)){out.write(Base64.decode(data,Base64.DEFAULT));}
            player=new MediaPlayer();
            // File descriptor avoids private-cache pathname access differences in platform media services.
            try(FileInputStream in=new FileInputStream(file)){player.setDataSource(in.getFD());}
            active=row;prepared=completed=playRequested=false;
            player.setOnPreparedListener(v->{
                if(v!=player)return;
                if(active==null||!active.button.isAttachedToWindow()||!a.started||a.calls.busy()){
                    android.util.Log.i("MLAudio","Voice note prepared after row/activity became unavailable");stop();return;
                }
                try{
                    prepared=true;playRequested=true;v.start();
                    android.util.Log.i("MLAudio","Voice note prepared durationMs="+v.getDuration());
                    refreshPlayback();
                }catch(RuntimeException e){android.util.Log.w("MLAudio","Voice note start failed");stop();a.tip("Playback failed");}
            });
            player.setOnSeekCompleteListener(v->{if(v==player&&prepared&&!completed)refreshPlayback();});
            player.setOnCompletionListener(v->{
                if(v==player){completed=true;playRequested=false;ticks.removeCallbacks(playbackTick);if(active!=null)active.update();}
            });
            player.setOnErrorListener((v,w,x)->{if(v==player){android.util.Log.w("MLAudio","Voice note player error "+w+"/"+x);stop();a.tip("Playback failed");}return true;});
            player.prepareAsync();
        }catch(Exception e){android.util.Log.w("MLAudio","Voice note preparation failed: "+e.getClass().getSimpleName());stop();row.clock.setText("Tap to retry");a.tip("Couldn't play this note.");}
    }
    void play(String data){
        if(a.calls.busy()){a.tip("Finish your call before playing a note.");return;}
        stop();
        LinearLayout p=a.line(true);Dialog sheet=a.sheet(p);
        a.heavy(a.put(p,a.label("Voice note",22,a.INK,true),0,false));
        ImageButton toggle=inline(p,"item",done->done.send(data));dialog=sheet;
        sheet.setOnDismissListener(d->{if(dialog==sheet){dialog=null;stop();}});
        a.put(p,a.link("Done",v->sheet.dismiss()),0,false);
        // The item play button opens this sheet, so start immediately.
        toggle.post(()->{if(sheet.isShowing())toggle.performClick();});
    }
}
