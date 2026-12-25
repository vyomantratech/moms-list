package com.vyomantra.momslist;

import android.content.Context;
import android.graphics.Bitmap;
import android.media.ExifInterface;
import java.io.*;
import java.util.Arrays;
import java.util.Random;

/** Offline fixture: proves the picker storage path preserves bytes and does not depend on Storage. */
final class PhotoChecks {
    static void run(AlertChecks checks)throws Exception{
        Context context=checks.getTargetContext();
        Bitmap b=Bitmap.createBitmap(640,640,Bitmap.Config.ARGB_8888);
        int[] pixels=new int[640*640];Random r=new Random(77);
        for(int i=0;i<pixels.length;i++)pixels[i]=0xff000000|r.nextInt(0x1000000);
        b.setPixels(pixels,0,640,0,0,640,640);
        ByteArrayOutputStream encoded=new ByteArrayOutputStream();
        b.compress(Bitmap.CompressFormat.PNG,100,encoded);b.recycle();
        byte[] original=encoded.toByteArray();
        checks.expect(original.length>PhotoAssets.INLINE_NOTE_BYTES,"Photo fixture exceeds old note inline limit");
        String owner="sample-account";
        String ref=PhotoAssets.storeOriginal(context,owner,new ByteArrayInputStream(original),PhotoAssets.INLINE_NOTE_BYTES);
        File file=PhotoAssets.cached(context,owner,ref);
        checks.expect(PhotoAssets.reference(ref)&&file!=null&&file.length()==original.length,"Large offline note stores original by reference");
        checks.expect(Arrays.equals(original,read(file)),"Stored source bytes exactly equal selected photo");
        checks.expect(PhotoAssets.cached(context,"other-account",ref)==null,"Photo cache is account scoped");
        Bitmap thumbnail=PhotoAssets.decodeFile(file,128,16384);
        checks.expect(thumbnail!=null&&thumbnail.getWidth()<=128&&Arrays.equals(original,read(file)),"Thumbnail decoding leaves original bytes untouched");
        thumbnail.recycle();
        OriginalPhotoView.Source zoom=new OriginalPhotoView.Source(file);
        checks.expect(zoom.width==640&&zoom.height==640,"Original viewer retains source dimensions");
        zoom.release();file.delete();
        Bitmap label=Bitmap.createBitmap(1200,600,Bitmap.Config.ARGB_8888);
        File jpeg=File.createTempFile("photo-orientation",".jpg",context.getCacheDir());
        try(OutputStream out=new FileOutputStream(jpeg)){label.compress(Bitmap.CompressFormat.JPEG,95,out);}label.recycle();
        ExifInterface exif=new ExifInterface(jpeg.getAbsolutePath());
        exif.setAttribute(ExifInterface.TAG_ORIENTATION,String.valueOf(ExifInterface.ORIENTATION_ROTATE_90));exif.saveAttributes();
        OriginalPhotoView.Source rotated=new OriginalPhotoView.Source(jpeg);
        checks.expect(rotated.upright.width()==600&&rotated.upright.height()==1200,"Rotated phone photo opens upright in the original viewer");
        rotated.release();jpeg.delete();
        try{
            PhotoAssets.copy(new ByteArrayInputStream(new byte[11]),new ByteArrayOutputStream(),10);
            throw new AssertionError("oversize accepted");
        }catch(IOException e){checks.expect(e.getMessage().contains("no compression"),"Oversize photo reports rejection instead of silently compressing");}
    }
    private static byte[] read(File f)throws IOException{
        try(InputStream in=new FileInputStream(f);ByteArrayOutputStream out=new ByteArrayOutputStream()){
            PhotoAssets.copy(in,out,PhotoAssets.MAX_BYTES);return out.toByteArray();
        }
    }
}
