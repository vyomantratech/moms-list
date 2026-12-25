package com.vyomantra.momslist;

import android.app.Dialog;
import android.os.SystemClock;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import android.util.Base64;

/** Disposable-device test. The fixture is a short silent PCM stream, never a real voice recording. */
final class VoiceMotionChecks {
    private static VoiceNotes.Timeline timeline(View v){
        if(v instanceof VoiceNotes.Timeline)return (VoiceNotes.Timeline)v;
        if(v instanceof ViewGroup){
            ViewGroup g=(ViewGroup)v;
            for(int i=0;i<g.getChildCount();i++){
                VoiceNotes.Timeline found=timeline(g.getChildAt(i));if(found!=null)return found;
            }
        }
        return null;
    }
    static void run(AlertChecks test)throws Exception{
        MainActivity a=test.app;
        Dialog[] sheet=new Dialog[1];
        CallMotion.IncomingPulse[] pulse=new CallMotion.IncomingPulse[1];
        ImageButton[] action=new ImageButton[1],play=new ImageButton[1];
        VoiceNotes.Timeline[] position=new VoiceNotes.Timeline[1];
        int[] clicks={0},paused={0};
        try{
            test.runOnMainSync(()->{
                LinearLayout p=a.line(true);
                pulse[0]=new CallMotion.IncomingPulse(a);
                p.addView(pulse[0],new LinearLayout.LayoutParams(a.dp(156),a.dp(156)));
                a.hub.avatar(pulse[0],"Caller",108,false);
                action[0]=a.put(p,a.iconButton("call","Answer",a.GREEN,v->clicks[0]++),4,false);
                CallMotion.responsive(a,action[0]);
                sheet[0]=new Dialog(a);sheet[0].setContentView(p);sheet[0].show();pulse[0].resume();
            });
            test.waitForIdleSync();SystemClock.sleep(200);
            test.runOnMainSync(()->{
                test.expect(pulse[0].pulsing()==a.motion(),"Incoming avatar pulse follows animation setting");
                long now=SystemClock.uptimeMillis();
                MotionEvent down=MotionEvent.obtain(now,now,MotionEvent.ACTION_DOWN,action[0].getWidth()/2f,action[0].getHeight()/2f,0);
                action[0].dispatchTouchEvent(down);down.recycle();
            });
            SystemClock.sleep(180);
            test.runOnMainSync(()->{
                test.expect(a.motion()?action[0].getScaleX()<.99f:action[0].getScaleX()==1f,"Call button press honors reduced motion");
                long now=SystemClock.uptimeMillis();
                MotionEvent cancel=MotionEvent.obtain(now,now,MotionEvent.ACTION_CANCEL,0f,0f,0);
                action[0].dispatchTouchEvent(cancel);cancel.recycle();
                action[0].performClick();test.expect(clicks[0]==1,"Call motion never delays or duplicates click");
                pulse[0].pause();test.expect(!pulse[0].pulsing(),"Incoming pulse stops on lifecycle pause");
                sheet[0].dismiss();
                test.expect(!pulse[0].pulsing(),"Incoming pulse does not survive detach");
                LinearLayout p=a.line(true);
                play[0]=a.notes.inline(p,"voice-motion-fixture",done->done.send(silentWave()));
                position[0]=timeline(p);
                sheet[0]=new Dialog(a);sheet[0].setContentView(p);sheet[0].show();
                test.expect(position[0]!=null&&!position[0].isEnabled(),"Voice timeline waits for actual media");
                play[0].performClick();
            });
            for(int i=0;i<40;i++){
                SystemClock.sleep(100);
                final boolean[] advanced={false};
                test.runOnMainSync(()->advanced[0]=position[0].isEnabled()&&position[0].getProgress()>150);
                if(advanced[0])break;
            }
            test.runOnMainSync(()->{
                test.expect(position[0].isEnabled()&&position[0].getProgress()>150,"Voice progress advances from the actual player");
                play[0].performClick();paused[0]=position[0].getProgress();
            });
            SystemClock.sleep(450);
            test.runOnMainSync(()->{
                test.expect(position[0].getProgress()==paused[0],"Paused voice timeline stays still");
                play[0].performClick();
            });
            final boolean[] finished={false};
            for(int i=0;i<50&&!finished[0];i++){
                SystemClock.sleep(100);
                test.runOnMainSync(()->finished[0]=position[0].getProgress()==position[0].getMax()&&"Play voice note".contentEquals(play[0].getContentDescription()));
            }
            test.expect(finished[0],"Completed voice note stops exactly at its duration");
            test.runOnMainSync(()->{a.notes.detachPlayer();test.expect(position[0].getProgress()==0&&!position[0].isEnabled(),"Detached voice player resets timeline");});
        }finally{
            test.runOnMainSync(()->{
                a.notes.stop();
                if(pulse[0]!=null)pulse[0].pause();
                if(sheet[0]!=null)sheet[0].dismiss();
            });
        }
    }
    private static String silentWave(){
        // 3 seconds, mono 8 kHz, signed 16-bit PCM silence; Android detects WAVE from the header.
        int rate=8000,size=3*rate*2;
        ByteBuffer b=ByteBuffer.allocate(44+size).order(ByteOrder.LITTLE_ENDIAN);
        b.put(new byte[]{'R','I','F','F'}).putInt(36+size).put(new byte[]{'W','A','V','E'});
        b.put(new byte[]{'f','m','t',' '}).putInt(16).putShort((short)1).putShort((short)1)
            .putInt(rate).putInt(rate*2).putShort((short)2).putShort((short)16);
        b.put(new byte[]{'d','a','t','a'}).putInt(size);
        return Base64.encodeToString(b.array(),Base64.NO_WRAP);
    }
}
