package com.vyomantra.momslist;

import android.content.Context;
import android.graphics.*;
import android.net.Uri;
import android.util.Base64;
import org.json.*;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.UUID;

/** Original, immutable posted-photo bytes. No JPEG conversion or resampling on import/upload. */
final class PhotoAssets {
    static final int MAX_BYTES=10*1024*1024, INLINE_NOTE_BYTES=110000, INLINE_CHAT_BYTES=134000;
    static final String BUCKET="moms-original-photos", PREFIX="MLPHOTO1:";
    static final String PREFIX64="TUxQSE9UTzE6";
    static final java.util.concurrent.ExecutorService TRANSFER=java.util.concurrent.Executors.newFixedThreadPool(2);
    private static final Object[] DOWNLOAD_LOCKS=new Object[32];
    static{for(int i=0;i<DOWNLOAD_LOCKS.length;i++)DOWNLOAD_LOCKS[i]=new Object();}
    private static final String USER="[a-zA-Z0-9_-]{1,64}";
    private static final String ID="[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}";
    static String path(String reference){
        if(reference==null||reference.length()>140||!reference.startsWith(PREFIX64))return null;
        try{
            String raw=new String(Base64.decode(reference,Base64.DEFAULT),StandardCharsets.US_ASCII);
            String p=raw.substring(PREFIX.length());
            return raw.startsWith(PREFIX)&&p.matches(USER+"/"+ID)?p:null;
        }catch(Exception e){return null;}
    }
    static String ref(String path){return Base64.encodeToString((PREFIX+path).getBytes(StandardCharsets.US_ASCII),Base64.NO_WRAP);}
    static boolean reference(String data){return path(data)!=null;}
    private static File file(Context c,String user,String path)throws IOException{
        if(!user.matches(USER)||!path.matches(USER+"/"+ID))throw new IOException("Invalid photo reference");
        File f=new File(c.getFilesDir(),"posted-photos/"+user+"/"+path);
        if(!f.getParentFile().isDirectory()&&!f.getParentFile().mkdirs())throw new IOException("Photo storage unavailable");
        return f;
    }
    static File cached(Context c,String user,String reference){
        String p=path(reference);if(p==null)return null;
        try{File f=file(c,user,p);return f.isFile()?f:null;}catch(IOException e){return null;}
    }
    static long copy(InputStream in,OutputStream out,int limit)throws IOException{
        byte[] b=new byte[16384];int count=0,n;
        while((n=in.read(b))!=-1){
            if(n>limit-count)throw new IOException("Original photo is over 10 MB. Choose a smaller image file; no compression was applied.");
            out.write(b,0,n);count+=n;
        }
        if(count==0)throw new IOException("Photo is empty");
        return count;
    }
    static BitmapFactory.Options info(File file)throws IOException{
        BitmapFactory.Options o=new BitmapFactory.Options();o.inJustDecodeBounds=true;
        BitmapFactory.decodeFile(file.getAbsolutePath(),o);
        if(o.outWidth<=0||o.outHeight<=0||o.outMimeType==null||
                !o.outMimeType.matches("image/(jpeg|png|webp|heic|heif|avif)"))throw new IOException("Choose a supported JPEG, PNG, WebP, HEIC/HEIF or AVIF photo. Original file quality is kept.");
        return o;
    }
    static String importOriginal(Context c,String user,Uri uri,int inlineLimit)throws IOException{
        try(InputStream in=c.getContentResolver().openInputStream(uri)){
            if(in==null)throw new IOException("Photo unavailable");
            return storeOriginal(c,user,in,inlineLimit);
        }
    }
    static String storeOriginal(Context c,String user,InputStream source,int inlineLimit)throws IOException{
        String path=user+"/"+UUID.randomUUID();File dest=file(c,user,path),part=new File(dest+".part");
        try{
            try(OutputStream out=new FileOutputStream(part)){copy(source,out,MAX_BYTES);}
            info(part);
            if(part.length()<=inlineLimit){
                try(InputStream in=new FileInputStream(part);ByteArrayOutputStream out=new ByteArrayOutputStream()){
                    copy(in,out,inlineLimit);return Base64.encodeToString(out.toByteArray(),Base64.NO_WRAP);
                }
            }
            if(!part.renameTo(dest))throw new IOException("Could not save the original photo");
            return ref(path);
        }finally{part.delete();}
    }
    private static HttpURLConnection connection(String token,String path,String method)throws Exception{
        if(!path.matches(USER+"/"+ID))throw new IOException("Invalid photo reference");
        HttpURLConnection h=(HttpURLConnection)new URL(Cloud.BASE+"/storage/v1/object/"+(method.equals("GET")?"authenticated/":"")+BUCKET+"/"+path).openConnection();
        h.setConnectTimeout(12000);h.setReadTimeout(40000);h.setInstanceFollowRedirects(false);
        h.setRequestProperty("apikey",Cloud.KEY);h.setRequestProperty("Authorization","Bearer "+token);h.setRequestMethod(method);
        return h;
    }
    static File obtain(Context c,Cloud cloud,String user,String reference)throws Exception{
        return obtain(c,cloud,user,reference,null);
    }
    static File obtain(Context c,Cloud cloud,String user,String reference,String token)throws Exception{
        String path=path(reference);if(path==null)throw new IOException("Invalid photo reference");
        if(!user.equals(cloud.uid()))throw new IOException("Account changed");
        File local=file(c,user,path);if(local.isFile())return local;
        if(token==null)token=cloud.access();
        // A preview and thumbnail may request the same private object at once.
        // Serialize downloads by a bounded stripe, not one retained lock per photo.
        synchronized(DOWNLOAD_LOCKS[(user+path).hashCode()&31]){
            if(local.isFile())return local;
            File part=File.createTempFile("download-",".part",local.getParentFile());
            HttpURLConnection h=connection(token,path,"GET");
            try{
                if(h.getResponseCode()!=200)throw new IOException("Original photo is unavailable. Check connection and access.");
                try(InputStream in=h.getInputStream();OutputStream out=new FileOutputStream(part)){copy(in,out,MAX_BYTES);}
                info(part);
                if(!user.equals(cloud.uid()))throw new IOException("Account changed");
                if(!part.renameTo(local))throw new IOException("Could not cache the original photo");
                return local;
            }finally{part.delete();h.disconnect();}
        }
    }
    private static boolean same(File local,InputStream remote)throws Exception{
        MessageDigest a=MessageDigest.getInstance("SHA-256"),b=MessageDigest.getInstance("SHA-256");
        try(InputStream in=new FileInputStream(local)){
            byte[] buffer=new byte[16384];int n,count=0;
            while((n=in.read(buffer))!=-1)a.update(buffer,0,n);
            while((n=remote.read(buffer))!=-1){count+=n;if(count>MAX_BYTES)return false;b.update(buffer,0,n);}
            return count==local.length()&&MessageDigest.isEqual(a.digest(),b.digest());
        }
    }
    static void uploadOwned(Context c,Cloud cloud,String reference)throws Exception{
        String path=path(reference);if(path==null)return;
        String user=cloud.uid();if(user.isEmpty())throw new IOException("Sign in to share an original photo");
        if(!path.startsWith(user+"/"))return; // Other authors' references are checked by the server.
        File local=file(c,user,path);
        // An existing uploaded photo from this account could have been posted on another device.
        if(!local.isFile())return;
        android.content.SharedPreferences uploaded=c.getSharedPreferences("photo-uploads-"+user,0);
        if(uploaded.getBoolean(path,false))return;
        String token=cloud.access();
        HttpURLConnection h=connection(token,path,"POST");int status;
        try{
            h.setDoOutput(true);h.setRequestProperty("Content-Type",info(local).outMimeType);
            h.setRequestProperty("x-upsert","false");h.setFixedLengthStreamingMode(local.length());
            try(InputStream in=new FileInputStream(local);OutputStream out=h.getOutputStream()){copy(in,out,MAX_BYTES);}
            status=h.getResponseCode();
        }finally{h.disconnect();}
        if(status<200||status>=300){
            // Retrying a timed-out immutable upload is safe only if the remote bytes match exactly.
            h=connection(token,path,"GET");boolean equal=false;
            try{if(h.getResponseCode()==200)try(InputStream in=h.getInputStream()){equal=same(local,in);}}finally{h.disconnect();}
            if(!equal)throw new IOException("Original photo not uploaded. Photo storage is unavailable or full; the original stays on this phone.");
        }
        if(!user.equals(cloud.uid()))throw new IOException("Account changed");
        uploaded.edit().putBoolean(path,true).apply();
    }
    static void prepareList(Context c,Cloud cloud,JSONArray items)throws Exception{
        if(items==null)return;
        for(int i=0;i<items.length();i++){JSONArray row=items.optJSONArray(i);if(row!=null)uploadOwned(c,cloud,row.optString(4,""));}
    }
    static int sample(int w,int h,int target,int pixels){
        int s=1;while(Math.max(w,h)/(long)s>target||(w/(long)s)*(h/(long)s)>pixels)s*=2;return s;
    }
    static Bitmap orient(File file,Bitmap bitmap){
        if(android.os.Build.VERSION.SDK_INT<24||bitmap==null)return bitmap;
        try{
            android.media.ExifInterface exif=new android.media.ExifInterface(file.getAbsolutePath());
            int orientation=exif.getAttributeInt(android.media.ExifInterface.TAG_ORIENTATION,1);
            Matrix m=new Matrix();
            if(orientation==6||orientation==5)m.setRotate(90);
            if(orientation==8||orientation==7)m.setRotate(-90);
            if(orientation==3||orientation==4)m.setRotate(180);
            if(orientation==2||orientation==4||orientation==5||orientation==7)m.postScale(-1,1);
            if(m.isIdentity())return bitmap;
            Bitmap oriented=Bitmap.createBitmap(bitmap,0,0,bitmap.getWidth(),bitmap.getHeight(),m,true);
            if(oriented!=bitmap)bitmap.recycle();return oriented;
        }catch(Exception e){return bitmap;}
    }
    static Bitmap decodeFile(File file,int target,int maxPixels)throws IOException{
        BitmapFactory.Options o=info(file);o.inJustDecodeBounds=false;
        o.inSampleSize=sample(o.outWidth,o.outHeight,target,maxPixels);
        Bitmap bitmap=BitmapFactory.decodeFile(file.getAbsolutePath(),o);
        return orient(file,bitmap);
    }
}
