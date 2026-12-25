package com.vyomantra.momslist;

import android.content.*;
import android.net.Uri;
import android.util.Base64;
import org.json.*;
import java.io.*;
import java.net.*;
import java.security.*;
import java.util.*;
import java.util.concurrent.*;

final class Cloud {
    static final String BASE="https://riwlqecorqkqlvzfenhq.supabase.co";
    static final String KEY=BuildConfig.SUPABASE_KEY;
    static final String CALLBACK="com.vyomantra.momslist://login/callback";
    static final ExecutorService IO=Executors.newSingleThreadExecutor();
    // Call signaling is latency-sensitive and must not queue behind photo uploads.
    static final ExecutorService CALL_IO=Executors.newSingleThreadExecutor();
    private static final Object AUTH_REFRESH=new Object();
    final SharedPreferences prefs;
    final Context context;
    Cloud(Context context){this.context=context.getApplicationContext();prefs=context.getSharedPreferences("company_account",0);}
    private SharedPreferences profile(String id){return context.getSharedPreferences("user."+id,0);}
    boolean setupPending(){return !uid().isEmpty()&&profile(uid()).getBoolean("profileSetupPending",false);}
    String setupHandle(){return profile(uid()).getString("profileSetupHandle","");}
    String uid(){return prefs.getString("uid","");}
    static JSONObject obj(Object... pairs){
        JSONObject j=new JSONObject();
        try{for(int i=0;i<pairs.length;i+=2)j.put((String)pairs[i],pairs[i+1]);}
        catch(JSONException ex){throw new IllegalArgumentException(ex);}
        return j;
    }
    static String b64(byte[] b){return Base64.encodeToString(b,Base64.URL_SAFE|Base64.NO_WRAP|Base64.NO_PADDING);}
    String challenge(String flow) throws Exception{
        byte[] bytes=new byte[48];new SecureRandom().nextBytes(bytes);
        String verifier=b64(bytes);
        String challenge=b64(MessageDigest.getInstance("SHA-256").digest(verifier.getBytes("UTF-8")));
        prefs.edit().putString("verifier",verifier).putString("flow",flow).apply();
        return challenge;
    }
    String google() throws Exception{
        String challenge=challenge("google");
        return BASE+"/auth/v1/authorize?provider=google&redirect_to="+Uri.encode(CALLBACK)+"&code_challenge_method=s256&code_challenge="+challenge;
    }
    JSONObject request(String path,JSONObject body,String token)throws Exception{
        return request(path,body,token,10000,14000);
    }
    JSONObject request(String path,JSONObject body,String token,int connectMs,int readMs)throws Exception{
        if(KEY.isEmpty())throw new IOException("Company connection is not configured in this build.");
        HttpURLConnection h=(HttpURLConnection)new URL(BASE+path).openConnection();
        h.setConnectTimeout(connectMs);h.setReadTimeout(readMs);h.setInstanceFollowRedirects(false);
        h.setRequestProperty("apikey",KEY);h.setRequestProperty("Content-Type","application/json");
        if(token!=null)h.setRequestProperty("Authorization","Bearer "+token);
        h.setRequestMethod(path.equals("/auth/v1/user")?"PUT":"POST");h.setDoOutput(true);
        try{
            try(OutputStream out=h.getOutputStream()){out.write(body.toString().getBytes("UTF-8"));}
            int status=h.getResponseCode();InputStream in=status>=400?h.getErrorStream():h.getInputStream();
            StringBuilder text=new StringBuilder();
            if(in!=null)try(BufferedReader br=new BufferedReader(new InputStreamReader(in,"UTF-8"))){
                String line;while((line=br.readLine())!=null)text.append(line);
            }
            JSONObject data=text.length()==0?new JSONObject():new JSONObject(text.toString());
            if(status>=300)throw new IOException(data.optString("msg",data.optString("message",data.optString("error_description","Request failed ("+status+")"))));
            return data;
        }finally{h.disconnect();}
    }
    // These names are for display only. Group permissions are enforced by the server.
    static String displayValue(JSONObject metadata,String field){
        if(metadata==null || metadata.isNull(field))return "";
        return metadata.optString(field,"").replaceAll("[\\p{Cntrl}]+"," ").trim();
    }
    void storeIdentity(JSONObject user){
        JSONObject metadata=user.optJSONObject("user_metadata");
        String full=displayValue(metadata,"full_name");
        if(full.isEmpty())full=displayValue(metadata,"name");
        prefs.edit().putString("fullName",full)
            .putString("shoppingName",displayValue(metadata,"display_name")).apply();
    }
    boolean login(String path,JSONObject params)throws Exception{
        if(path.equals("signup")||path.equals("recover")){
            params.put("code_challenge",challenge(path));
            params.put("code_challenge_method","s256");
            path+="?redirect_to="+Uri.encode(CALLBACK);
        }
        JSONObject data=request("/auth/v1/"+path,params,null);
        if(!data.has("access_token"))return false;
        JSONObject user=data.getJSONObject("user");
        String id=user.getString("id");
        if(path.contains("refresh_token")&&!uid().equals(id))throw new IOException("Account changed");
        SharedPreferences profile=profile(id);
        boolean googleCallback=path.contains("pkce")&&"google".equals(prefs.getString("flow",""));
        boolean setup=ProfileSetup.required(user,googleCallback,profile.getBoolean("profileSetupPending",false));
        if(setup)profile.edit().putBoolean("profileSetupPending",true).apply();
        else if(ProfileSetup.COMPLETE.equals(ProfileSetup.marker(user)))profile.edit().remove("profileSetupPending").remove("profileSetupHandle").apply();
        storeIdentity(user);
        if(!path.contains("pkce"))prefs.edit().remove("flow").apply();
        prefs.edit().putString("uid",id).putString("email",user.optString("email"))
            .putString("access",data.getString("access_token")).putString("refresh",data.getString("refresh_token"))
            .putLong("expires",System.currentTimeMillis()+1000L*data.optLong("expires_in",3600)).remove("verifier").apply();
        // Retain the pending state across devices if possible. Local state
        // survives an interrupted sign-in even when this optional write fails.
        if(googleCallback&&setup&&!ProfileSetup.PENDING.equals(ProfileSetup.marker(user))){
            try{updateUser(obj("data",obj(ProfileSetup.KEY,ProfileSetup.PENDING)));}catch(Exception ignored){}
        }
        return true;
    }
    String access()throws Exception{
        synchronized(AUTH_REFRESH){
            if(uid().isEmpty())throw new IOException("Please sign in again");
            if(System.currentTimeMillis()+90000>=prefs.getLong("expires",0)){
                if(!login("token?grant_type=refresh_token",obj("refresh_token",prefs.getString("refresh",""))))
                    throw new IOException("Please sign in again");
            }
            return prefs.getString("access","");
        }
    }
    JSONObject updateUser(JSONObject changes)throws Exception{
        JSONObject user=request("/auth/v1/user",changes,access());
        if(!uid().equals(user.optString("id")))throw new IOException("Account changed");
        storeIdentity(user);
        return user;
    }
    JSONObject finishSetup(String full,String nick,String handle)throws Exception{
        String id=uid();
        if(id.isEmpty()||!setupPending()||!ProfileSetup.validHandle(handle))
            throw new IOException("Choose your username and sign in first.");
        JSONObject directory=family(obj("op","register","handle",handle));
        String registered=directory.optString("handle","");
        if(!ProfileSetup.validHandle(registered)||!id.equals(uid()))throw new IOException("Could not reserve your username. Please try again.");
        // Registration is idempotent and permanent. Remember a successful
        // reservation if the following profile metadata update is interrupted.
        profile(id).edit().putString("profileSetupHandle",registered).apply();
        if(!registered.equals(handle))return obj("existingHandle",registered);
        JSONObject updated=updateUser(obj("data",obj("full_name",full,"display_name",nick,ProfileSetup.KEY,ProfileSetup.COMPLETE)));
        if(!ProfileSetup.COMPLETE.equals(ProfileSetup.marker(updated)))throw new IOException("Please retry saving your profile.");
        profile(id).edit().remove("profileSetupPending").remove("profileSetupHandle").apply();
        return directory;
    }
    JSONObject family(JSONObject p)throws Exception{
        if("send".equals(p.optString("op"))&&"photo".equals(p.optString("kind")))PhotoAssets.uploadOwned(context,this,p.optString("media"));
        return request("/rest/v1/rpc/family",obj("p",p),access());
    }
    JSONObject rpc(JSONObject p)throws Exception{
        if("save".equals(p.optString("action"))||"share".equals(p.optString("action")))PhotoAssets.prepareList(context,this,p.optJSONArray("items"));
        return request("/rest/v1/rpc/shopping",obj("p",p),access());
    }
}
