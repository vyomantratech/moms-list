package com.vyomantra.momslist;

import android.Manifest;
import android.app.NotificationManager;
import android.content.*;
import android.os.Build;
import android.content.pm.PackageManager;
import com.google.firebase.FirebaseApp;
import com.google.firebase.messaging.FirebaseMessaging;
import java.lang.ref.WeakReference;
import java.util.UUID;
import java.util.concurrent.Executors;
import java.util.concurrent.ExecutorService;

/** FID registration is optional and never starts before account, consent and permission. */
final class PushRegistration {
    private static final ExecutorService IO=Executors.newSingleThreadExecutor();
    private static WeakReference<MainActivity> foreground=new WeakReference<>(null);
    private static long lastAttempt;
    static final String COMMS="pushComms";
    private PushRegistration(){}
    static SharedPreferences state(Context c){return c.getSharedPreferences("push_delivery",0);}
    static boolean available(Context c){
        try{return !FirebaseApp.getApps(c).isEmpty();}catch(RuntimeException|LinkageError ex){return false;}
    }
    static boolean permission(Context c){
        try{
            if(Build.VERSION.SDK_INT>=33&&c.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED)return false;
            NotificationManager n=Alerts.manager(c);
            return n!=null&&(Build.VERSION.SDK_INT<24||n.areNotificationsEnabled());
        }catch(RuntimeException e){return false;}
    }
    static SharedPreferences account(Context c,String u){return c.getSharedPreferences("user."+u,0);}
    static boolean eligible(Context c,Cloud cloud){
        String u=cloud.uid();
        return !u.isEmpty()&&!cloud.setupPending()&&!cloud.prefs.getString("access","").isEmpty()
            &&TermsAcceptance.VERSION.equals(account(c,u).getString(TermsAcceptance.KEY,""))
            &&permission(c);
    }
    static boolean groups(Context c,String u){return account(c,u).getBoolean("alerts",false)&&Alerts.permitted(c);}
    static boolean comms(Context c,String u){return account(c,u).getBoolean(COMMS,false)&&permission(c);}
    private static synchronized String installation(Context c){
        SharedPreferences s=state(c);
        String id=s.getString("installation","");
        if(!PushEnvelope.uuid(id)){id=UUID.randomUUID().toString();s.edit().putString("installation",id).commit();}
        return id;
    }
    static synchronized void attach(MainActivity a){foreground=new WeakReference<>(a);}
    static synchronized void detach(MainActivity a){if(foreground.get()==a)foreground.clear();}
    static boolean visiblyForeground(Context c,MainActivity a,String owner){
        if(a==null||!a.started||!a.me.equals(owner)||a.isDestroyed()||!a.hasWindowFocus())return false;
        return deviceAwake(c);
    }
    static boolean deviceAwake(Context c){
        try{
            android.os.PowerManager pm=(android.os.PowerManager)c.getSystemService(Context.POWER_SERVICE);
            android.app.KeyguardManager keyguard=(android.app.KeyguardManager)c.getSystemService(Context.KEYGUARD_SERVICE);
            return pm!=null&&pm.isInteractive()&&keyguard!=null&&!keyguard.isKeyguardLocked();
        }catch(RuntimeException e){return false;}
    }
    static synchronized boolean foreground(Context c,PushEnvelope e){
        MainActivity a=foreground.get();
        if(!visiblyForeground(c,a,e.owner))return false;
        a.runOnUiThread(()->{
            if(!visiblyForeground(c,a,e.owner)){
                PushDelivery.background(c,e);return;
            }
            if(e.kind.equals("call")||e.kind.equals("call_end"))a.calls.check();
            else a.changed(e.kind.equals("message")?"send":"basket",e.target);
        });
        return true;
    }
    /** Called on entry/resume and after notification preference changes. */
    static synchronized void refresh(Context context,boolean immediately){
        Context c=context.getApplicationContext();
        if(!available(c))return;
        Cloud cloud=new Cloud(c);String owner=cloud.uid();
        boolean enabled=eligible(c,cloud)&&(groups(c,owner)||comms(c,owner));
        if(!enabled){
            if(!state(c).getString("registeredOwner","").isEmpty()||!state(c).getString("fid","").isEmpty())remove(c,cloud,cloud.prefs.getString("access",""));
            return;
        }
        long now=android.os.SystemClock.elapsedRealtime();
        if(!immediately&&now-lastAttempt<60000L&&lastAttempt!=0)return;
        lastAttempt=now;
        try{
            // Register asynchronously; Firebase delivers/refreshes the FID in onRegistered.
            FirebaseMessaging.getInstance().register();
            // A cached FID can be reuploaded if a prior callback's network request failed.
            String fid=state(c).getString("fid","");
            if(!fid.isEmpty())registered(c,fid);
        }catch(RuntimeException ignored){}
    }
    static void registered(Context context,String fid){
        if(fid==null||fid.length()<8||fid.length()>256||!fid.matches("[A-Za-z0-9_-]+"))return;
        Context c=context.getApplicationContext();Cloud cloud=new Cloud(c);String owner=cloud.uid();
        if(!available(c)||!eligible(c,cloud)||!groups(c,owner)&&!comms(c,owner))return;
        SharedPreferences s=state(c);String install=installation(c);
        s.edit().putString("fid",fid).apply();
        IO.execute(()->{
            try{
                if(!owner.equals(cloud.uid())||!eligible(c,cloud))return;
                boolean group=groups(c,owner),communications=comms(c,owner);
                if(!group&&!communications)return;
                String jwt=cloud.access();
                if(!owner.equals(cloud.uid()))return;
                org.json.JSONObject result=cloud.request("/rest/v1/rpc/register_fcm_device",
                    Cloud.obj("p_installation",install,"p_fid",fid,"p_groups",group,"p_comms",communications),jwt);
                // Supabase registration is an upsert, so routine callbacks keep it fresh.
                if(result.optBoolean("registered")&&owner.equals(cloud.uid()))s.edit().putString("registeredOwner",owner).apply();
            }catch(Exception ignored){/* Optional push is not required for sign-in or sync. */}
        });
    }
    static synchronized void remove(Context context,Cloud cloud,String jwt){
        Context c=context.getApplicationContext();SharedPreferences s=state(c);
        String install=s.getString("installation","");
        s.edit().remove("registeredOwner").remove("fid").apply();
        lastAttempt=0;
        PushDelivery.clearIncoming(c);
        if(!available(c))return;
        if(PushEnvelope.uuid(install)&&jwt!=null&&!jwt.isEmpty())IO.execute(()->{
            try{cloud.request("/rest/v1/rpc/unregister_fcm_device",Cloud.obj("p_installation",install),jwt);}catch(Exception ignored){}
        });
        try{FirebaseMessaging.getInstance().unregister();}catch(RuntimeException ignored){}
    }
}
