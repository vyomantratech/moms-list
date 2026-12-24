package com.vyomantra.momslist;

import android.graphics.*;
import android.view.*;
import android.widget.ImageView;

/** Fit to the screen initially. Zoom around the user's fingers and constrain panning. */
final class PhotoView extends ImageView {
    final Matrix position=new Matrix();
    final Bitmap bitmap;
    final ScaleGestureDetector pinch;
    final GestureDetector gestures;
    float zoom=1,fit,x,y;
    PhotoView(MainActivity owner,Bitmap source){
        super(owner);bitmap=source;setScaleType(ScaleType.MATRIX);setImageBitmap(source);setContentDescription("Photo");
        pinch=new ScaleGestureDetector(owner,new ScaleGestureDetector.SimpleOnScaleGestureListener(){
            @Override public boolean onScale(ScaleGestureDetector detector){
                resize(zoom*detector.getScaleFactor(),detector.getFocusX(),detector.getFocusY());return true;
            }
        });
        gestures=new GestureDetector(owner,new GestureDetector.SimpleOnGestureListener(){
            @Override public boolean onDown(MotionEvent e){return true;}
            @Override public boolean onDoubleTap(MotionEvent e){resize(zoom>1?1:2.5f,e.getX(),e.getY());return true;}
            @Override public boolean onScroll(MotionEvent from,MotionEvent e,float dx,float dy){
                if(!pinch.isInProgress()&&zoom>1){x-=dx;y-=dy;drawPosition();}return true;
            }
        });
    }
    @Override protected void onSizeChanged(int w,int h,int oldW,int oldH){
        super.onSizeChanged(w,h,oldW,oldH);
        fit=Math.min(w/(float)bitmap.getWidth(),h/(float)bitmap.getHeight());zoom=1;drawPosition();
    }
    void resize(float wanted,float fx,float fy){
        float next=Math.max(1,Math.min(wanted,5));
        x=fx-(fx-x)*next/zoom;y=fy-(fy-y)*next/zoom;zoom=next;drawPosition();
    }
    void drawPosition(){
        float scale=fit*zoom,dx=getWidth()-bitmap.getWidth()*scale,dy=getHeight()-bitmap.getHeight()*scale;
        x=dx>=0?dx/2:Math.min(0,Math.max(dx,x));y=dy>=0?dy/2:Math.min(0,Math.max(dy,y));
        position.setScale(scale,scale);position.postTranslate(x,y);setImageMatrix(position);
    }
    @Override public boolean onTouchEvent(MotionEvent e){
        pinch.onTouchEvent(e);gestures.onTouchEvent(e);return true;
    }
}
