package com.vyomantra.momslist;

import android.app.Dialog;
import android.os.SystemClock;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageButton;
import android.widget.LinearLayout;

/** Disposable-device test. The fixture is four seconds of silent AAC in an M4A container. */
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
    // Capture assertion errors on the test thread; a failed test must not crash
    // the main Android looper and erase the instrumentation report.
    private static void onMain(AlertChecks test,Runnable action){
        Throwable[] failure={null};
        test.runOnMainSync(()->{try{action.run();}catch(Throwable e){failure[0]=e;}});
        if(failure[0]!=null)throw new AssertionError("Voice/call motion check failed",failure[0]);
    }
    static void run(AlertChecks test)throws Exception{
        MainActivity a=test.app;
        Dialog[] sheet=new Dialog[1];
        CallMotion.IncomingPulse[] pulse=new CallMotion.IncomingPulse[1];
        ImageButton[] action=new ImageButton[1],play=new ImageButton[1];
        VoiceNotes.Timeline[] position=new VoiceNotes.Timeline[1];
        int[] clicks={0},paused={0};
        try{
            onMain(test,()->{
                LinearLayout p=a.line(true);
                pulse[0]=new CallMotion.IncomingPulse(a);
                p.addView(pulse[0],new LinearLayout.LayoutParams(a.dp(156),a.dp(156)));
                a.hub.avatar(pulse[0],"Caller",108,false);
                action[0]=a.put(p,a.iconButton("call","Answer",a.GREEN,v->clicks[0]++),4,false);
                CallMotion.responsive(a,action[0]);
                sheet[0]=new Dialog(a);sheet[0].setContentView(p);sheet[0].show();pulse[0].resume();
            });
            test.waitForIdleSync();SystemClock.sleep(200);
            onMain(test,()->{
                test.expect(pulse[0].pulsing()==a.motion(),"Incoming avatar pulse follows animation setting");
                long now=SystemClock.uptimeMillis();
                MotionEvent down=MotionEvent.obtain(now,now,MotionEvent.ACTION_DOWN,action[0].getWidth()/2f,action[0].getHeight()/2f,0);
                action[0].dispatchTouchEvent(down);down.recycle();
            });
            SystemClock.sleep(180);
            onMain(test,()->{
                test.expect(a.motion()?action[0].getScaleX()<.99f:action[0].getScaleX()==1f,"Call button press honors reduced motion");
                long now=SystemClock.uptimeMillis();
                MotionEvent cancel=MotionEvent.obtain(now,now,MotionEvent.ACTION_CANCEL,0f,0f,0);
                action[0].dispatchTouchEvent(cancel);cancel.recycle();
                action[0].performClick();test.expect(clicks[0]==1,"Call motion never delays or duplicates click");
                pulse[0].pause();test.expect(!pulse[0].pulsing(),"Incoming pulse stops on lifecycle pause");
                sheet[0].dismiss();
                test.expect(!pulse[0].pulsing(),"Incoming pulse does not survive detach");
                LinearLayout p=a.line(true);
                play[0]=a.notes.inline(p,"voice-motion-fixture",done->done.send(SILENT_AAC));
                position[0]=timeline(p);
                sheet[0]=new Dialog(a);sheet[0].setContentView(p);sheet[0].show();
                test.expect(position[0]!=null&&!position[0].isEnabled(),"Voice timeline waits for actual media");
            });
            // show() adds a window, but its contents attach on the next traversal.
            // A real user cannot tap before attachment; do not bypass the app's guard.
            test.waitForIdleSync();
            final boolean[] attached={false};
            for(int i=0;i<50&&!attached[0];i++){
                SystemClock.sleep(100);
                onMain(test,()->attached[0]=play[0].isAttachedToWindow()&&position[0].isAttachedToWindow()&&a.started&&!a.calls.busy());
            }
            test.expect(attached[0],"Voice note view attached before user clicks");
            onMain(test,()->test.expect(play[0].performClick(),"Tap actual voice player"));
            for(int i=0;i<100;i++){
                SystemClock.sleep(100);
                final boolean[] advanced={false};
                onMain(test,()->advanced[0]=position[0].isEnabled()&&position[0].getProgress()>150&&position[0].getProgress()<position[0].getMax()&&"Pause voice note".contentEquals(play[0].getContentDescription()));
                if(advanced[0])break;
            }
            onMain(test,()->{
                test.expect(position[0].isEnabled()&&position[0].getProgress()>150&&position[0].getProgress()<position[0].getMax()
                    &&"Pause voice note".contentEquals(play[0].getContentDescription()),
                    "Voice progress advances from actual player (enabled="+position[0].isEnabled()+", position="+position[0].getProgress()
                    +"/"+position[0].getMax()+", button="+play[0].getContentDescription()+")");
                play[0].performClick();paused[0]=position[0].getProgress();
            });
            SystemClock.sleep(450);
            onMain(test,()->{
                test.expect(position[0].getProgress()==paused[0],"Paused voice timeline stays still");
                play[0].performClick();
            });
            final boolean[] finished={false};
            for(int i=0;i<100&&!finished[0];i++){
                SystemClock.sleep(100);
                onMain(test,()->finished[0]=position[0].getProgress()==position[0].getMax()&&"Play voice note".contentEquals(play[0].getContentDescription()));
            }
            test.expect(finished[0],"Completed voice note stops exactly at its duration");
            onMain(test,()->{a.notes.detachPlayer();test.expect(position[0].getProgress()==0&&!position[0].isEnabled(),"Detached voice player resets timeline");});
        }finally{
            onMain(test,()->{
                a.notes.stop();
                if(pulse[0]!=null)pulse[0].pause();
                if(sheet[0]!=null)sheet[0].dismiss();
            });
        }
    }
    // Generated silence, 4s/16 kHz mono AAC. No external music or voice material.
    private static final String SILENT_AAC=
        "AAAAHGZ0eXBNNEEgAAACAE00QSBpc29taXNvMgAAA/ptb292AAAAbG12aGQAAAAAAAAAAAAAAAAAAAPoAAAPoAABAAABAAAAAAAA" +
        "AAAAAAAAAQAAAAAAAAAAAAAAAAAAAAEAAAAAAAAAAAAAAAAAAEAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAACAAADJXRy" +
        "YWsAAABcdGtoZAAAAAMAAAAAAAAAAAAAAAEAAAAAAAAPoAAAAAAAAAAAAAAAAQEAAAAAAQAAAAAAAAAAAAAAAAAAAAEAAAAAAAAA" +
        "AAAAAAAAAEAAAAAAAAAAAAAAAAAAACRlZHRzAAAAHGVsc3QAAAAAAAAAAQAAD6AAAAQAAAEAAAAAAp1tZGlhAAAAIG1kaGQAAAAA" +
        "AAAAAAAAAAAAAD6AAAD+AFXEAAAAAAAtaGRscgAAAAAAAAAAc291bgAAAAAAAAAAAAAAAFNvdW5kSGFuZGxlcgAAAAJIbWluZgAA" +
        "ABBzbWhkAAAAAAAAAAAAAAAkZGluZgAAABxkcmVmAAAAAAAAAAEAAAAMdXJsIAAAAAEAAAIMc3RibAAAAGpzdHNkAAAAAAAAAAEA" +
        "AABabXA0YQAAAAAAAAABAAAAAAAAAAAAAQAQAAAAAD6AAAAAAAA2ZXNkcwAAAAADgICAJQABAASAgIAXQBUAAAAAAE4gAAACGQWA" +
        "gIAFFAhW5QAGgICAAQIAAAAgc3R0cwAAAAAAAAACAAAAPwAABAAAAAABAAACAAAAABxzdHNjAAAAAAAAAAEAAAABAAAAQAAAAAEA" +
        "AAEUc3RzegAAAAAAAAAAAAAAQAAAABUAAAAEAAAABAAAAAQAAAAEAAAABAAAAAQAAAAEAAAABAAAAAQAAAAEAAAABAAAAAQAAAAE" +
        "AAAABAAAAAQAAAAEAAAABAAAAAQAAAAEAAAABAAAAAQAAAAEAAAABAAAAAQAAAAEAAAABAAAAAQAAAAEAAAABAAAAAQAAAAEAAAA" +
        "BAAAAAQAAAAEAAAABAAAAAQAAAAEAAAABAAAAAQAAAAEAAAABAAAAAQAAAAEAAAABAAAAAQAAAAEAAAABAAAAAQAAAAEAAAABAAA" +
        "AAQAAAAEAAAABAAAAAQAAAAEAAAABAAAAAQAAAAEAAAABAAAAAQAAAAEAAAABAAAAAQAAAAUc3RjbwAAAAAAAAABAAAEJgAAABpz" +
        "Z3BkAQAAAHJvbGwAAAACAAAAAf//AAAAHHNiZ3AAAAAAcm9sbAAAAAEAAABAAAAAAQAAAGF1ZHRhAAAAWW1ldGEAAAAAAAAAIWhk" +
        "bHIAAAAAAAAAAG1kaXJhcHBsAAAAAAAAAAAAAAAALGlsc3QAAAAkqXRvbwAAABxkYXRhAAAAAQAAAABMYXZmNjEuNy4xMDMAAAAI" +
        "ZnJlZQAAARltZGF03gIATGF2YzYxLjE5LjEwMQACMEAOARggBwEYIAcBGCAHARggBwEYIAcBGCAHARggBwEYIAcBGCAHARggBwEY" +
        "IAcBGCAHARggBwEYIAcBGCAHARggBwEYIAcBGCAHARggBwEYIAcBGCAHARggBwEYIAcBGCAHARggBwEYIAcBGCAHARggBwEYIAcB" +
        "GCAHARggBwEYIAcBGCAHARggBwEYIAcBGCAHARggBwEYIAcBGCAHARggBwEYIAcBGCAHARggBwEYIAcBGCAHARggBwEYIAcBGCAH" +
        "ARggBwEYIAcBGCAHARggBwEYIAcBGCAHARggBwEYIAcBGCAHARggBwEYIAcBGCAHARggBwEYIAcBGCAH";
}
