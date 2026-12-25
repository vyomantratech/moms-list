package com.vyomantra.momslist;

import android.graphics.*;
import android.view.*;
import java.io.*;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Fits a sampled preview, then renders a full-detail crop of the original as the user zooms. */
final class OriginalPhotoView extends View {
    static final ExecutorService MEDIA=Executors.newFixedThreadPool(2);
    static final class Source {
        final File file;
        final Bitmap preview;
        final int width,height;
        final Matrix orientation=new Matrix();
        final RectF upright;
        Source(File f)throws IOException{
            file=f;
            BitmapFactory.Options o=PhotoAssets.info(f);width=o.outWidth;height=o.outHeight;
            o.inJustDecodeBounds=false;o.inSampleSize=PhotoAssets.sample(width,height,1600,2000000);
            preview=BitmapFactory.decodeFile(f.getAbsolutePath(),o);
            if(preview==null)throw new IOException("Photo unavailable");
            if(android.os.Build.VERSION.SDK_INT>=24)try{
                int e=new android.media.ExifInterface(f.getAbsolutePath()).getAttributeInt(android.media.ExifInterface.TAG_ORIENTATION,1);
                if(e==6||e==5)orientation.setRotate(90);
                if(e==8||e==7)orientation.setRotate(-90);
                if(e==3||e==4)orientation.setRotate(180);
                if(e==2||e==4||e==5||e==7)orientation.postScale(-1,1);
            }catch(IOException ignored){}
            upright=new RectF(0,0,width,height);orientation.mapRect(upright);
            orientation.postTranslate(-upright.left,-upright.top);
            upright.offsetTo(0,0);
        }
        void release(){preview.recycle();}
    }
    final Source source;
    final Matrix transform=new Matrix(),inverse=new Matrix();
    final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
    final RectF original;
    final ScaleGestureDetector pinch;
    final GestureDetector gestures;
    final Runnable detailTask=this::fetchTile;
    Bitmap tile;Rect tileRect;
    float fit=1,zoom=1,x,y;
    int generation;
    boolean detached,decoding,queued;
    OriginalPhotoView(MainActivity owner,Source source){
        super(owner);this.source=source;original=new RectF(0,0,source.width,source.height);
        setContentDescription("Photo");
        pinch=new ScaleGestureDetector(owner,new ScaleGestureDetector.SimpleOnScaleGestureListener(){
            @Override public boolean onScale(ScaleGestureDetector detector){
                resize(zoom*detector.getScaleFactor(),detector.getFocusX(),detector.getFocusY());return true;
            }
        });
        gestures=new GestureDetector(owner,new GestureDetector.SimpleOnGestureListener(){
            @Override public boolean onDown(MotionEvent event){return true;}
            @Override public boolean onDoubleTap(MotionEvent event){resize(zoom>1?1:Math.max(2.5f,1/fit),event.getX(),event.getY());return true;}
            @Override public boolean onScroll(MotionEvent start,MotionEvent end,float dx,float dy){
                if(!pinch.isInProgress()&&zoom>1){x-=dx;y-=dy;position();}return true;
            }
        });
    }
    @Override protected void onSizeChanged(int w,int h,int ow,int oh){
        super.onSizeChanged(w,h,ow,oh);
        fit=Math.min(w/source.upright.width(),h/source.upright.height());zoom=1;position();
    }
    void resize(float wanted,float fx,float fy){
        float next=Math.max(1,Math.min(wanted,Math.min(24,Math.max(5,2/fit))));
        x=fx-(fx-x)*next/zoom;y=fy-(fy-y)*next/zoom;zoom=next;position();
    }
    void position(){
        float scale=fit*zoom,dx=getWidth()-source.upright.width()*scale,dy=getHeight()-source.upright.height()*scale;
        x=dx>=0?dx/2:Math.min(0,Math.max(dx,x));y=dy>=0?dy/2:Math.min(0,Math.max(dy,y));
        transform.set(source.orientation);transform.postScale(scale,scale);transform.postTranslate(x,y);
        generation++;invalidate();removeCallbacks(detailTask);postDelayed(detailTask,100);
    }
    @Override protected void onDraw(Canvas canvas){
        super.onDraw(canvas);if(detached)return;
        canvas.save();canvas.concat(transform);
        canvas.drawBitmap(source.preview,null,original,paint);
        if(tile!=null&&!tile.isRecycled())canvas.drawBitmap(tile,null,tileRect,paint);
        canvas.restore();
    }
    void fetchTile(){
        if(detached||zoom<=1||!transform.invert(inverse))return;
        if(decoding){queued=true;return;}
        RectF area=new RectF(0,0,getWidth(),getHeight());inverse.mapRect(area);
        if(!area.intersect(original))return;
        Rect wanted=new Rect();area.roundOut(wanted);
        // Decode just the visible region, preserving source-pixel detail at 1:1 zoom.
        int sample=1;float scale=fit*zoom;
        while(1f/(sample*2)>=scale||(wanted.width()/(long)sample)*(wanted.height()/(long)sample)>4000000)sample*=2;
        final int s=sample,seq=generation;
        decoding=true;queued=false;
        MEDIA.execute(()->{
            Bitmap result=null;BitmapRegionDecoder decoder=null;
            try{
                decoder=android.os.Build.VERSION.SDK_INT>=31?BitmapRegionDecoder.newInstance(source.file.getAbsolutePath()):BitmapRegionDecoder.newInstance(source.file.getAbsolutePath(),false);
                BitmapFactory.Options o=new BitmapFactory.Options();o.inSampleSize=s;
                result=decoder.decodeRegion(wanted,o);
            }catch(Exception ignored){}finally{if(decoder!=null)decoder.recycle();}
            Bitmap ready=result;
            new android.os.Handler(android.os.Looper.getMainLooper()).post(()->{
                decoding=false;
                if(detached||generation!=seq){if(ready!=null)ready.recycle();}
                else{tile=ready;tileRect=wanted;invalidate();}
                if(!detached&&queued){queued=false;removeCallbacks(detailTask);post(detailTask);}
            });
        });
    }
    @Override protected void onDetachedFromWindow(){
        detached=true;generation++;removeCallbacks(detailTask);
        // Previously drawn bitmaps may still be referenced by the hardware display list.
        // Drop references and let Android reclaim them after rendering has finished.
        tile=null;super.onDetachedFromWindow();
    }
    @Override public boolean onTouchEvent(MotionEvent event){
        pinch.onTouchEvent(event);gestures.onTouchEvent(event);return true;
    }
}
