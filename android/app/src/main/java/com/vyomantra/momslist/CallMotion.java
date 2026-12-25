package com.vyomantra.momslist;

import android.animation.ValueAnimator;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.animation.AccelerateDecelerateInterpolator;
import android.widget.LinearLayout;

/** Decorative call UI only. No animation controls an answer, decline or ringtone. */
final class CallMotion {
    static void responsive(MainActivity a,View button){
        button.setOnTouchListener((v,event)->{
            int action=event.getActionMasked();
            if(action==MotionEvent.ACTION_DOWN||action==MotionEvent.ACTION_UP||action==MotionEvent.ACTION_CANCEL){
                v.animate().cancel();
                float scale=action==MotionEvent.ACTION_DOWN?.93f:1f;
                if(a.motion())v.animate().scaleX(scale).scaleY(scale).setDuration(action==MotionEvent.ACTION_DOWN?85:145).start();
                else{v.setScaleX(1);v.setScaleY(1);}
            }
            return false; // Preserve native click, accessibility and ripple behavior.
        });
        button.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener(){
            public void onViewAttachedToWindow(View v){}
            public void onViewDetachedFromWindow(View v){v.animate().cancel();v.setScaleX(1);v.setScaleY(1);}
        });
    }

    static final class IncomingPulse extends LinearLayout {
        private final MainActivity a;
        private final Paint ring=new Paint(Paint.ANTI_ALIAS_FLAG);
        private ValueAnimator animator;
        private boolean requested;
        private float phase;
        IncomingPulse(MainActivity owner){
            super(owner);a=owner;setGravity(Gravity.CENTER);setOrientation(HORIZONTAL);
            setWillNotDraw(false);ring.setStyle(Paint.Style.STROKE);ring.setStrokeWidth(a.dp(2));
            ring.setColor(a.SNOW);
        }
        void resume(){
            requested=true;
            if(!isAttachedToWindow()||getWindowVisibility()!=VISIBLE||!a.started||!a.motion()||animator!=null)return;
            animator=ValueAnimator.ofFloat(0f,1f);
            animator.setDuration(1650);animator.setRepeatCount(ValueAnimator.INFINITE);
            animator.setInterpolator(new AccelerateDecelerateInterpolator());
            animator.addUpdateListener(value->{
                if(android.os.Build.VERSION.SDK_INT>=26&&!ValueAnimator.areAnimatorsEnabled()){pause();return;}
                phase=(float)value.getAnimatedValue();
                invalidate();
            });
            animator.start();
        }
        void pause(){requested=false;stop();}
        private void stop(){
            ValueAnimator old=animator;animator=null;
            if(old!=null){old.removeAllUpdateListeners();old.cancel();}
            phase=0;invalidate();
        }
        boolean pulsing(){return animator!=null&&animator.isRunning();}
        @Override protected void onAttachedToWindow(){super.onAttachedToWindow();if(requested)resume();}
        @Override protected void onWindowVisibilityChanged(int visibility){
            super.onWindowVisibilityChanged(visibility);
            if(visibility!=VISIBLE)stop();else if(requested)resume();
        }
        @Override protected void onDetachedFromWindow(){pause();super.onDetachedFromWindow();}
        @Override protected void onDraw(Canvas c){
            super.onDraw(c);
            if(animator==null)return;
            float x=getWidth()/2f,y=getHeight()/2f;
            float base=a.dp(55),spread=Math.min(a.dp(21),Math.min(x,y)-base-a.dp(2));
            if(spread<=0)return;
            for(int i=0;i<2;i++){
                float p=(phase+i*.5f)%1f;
                ring.setAlpha(Math.round(120*(1-p)));
                c.drawCircle(x,y,base+p*spread,ring);
            }
        }
    }
    private CallMotion(){}
}
