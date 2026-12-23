package com.vyomantra.momslist;

import android.app.*;
import android.app.job.*;
import android.content.*;
import android.net.Uri;
import android.os.*;
import org.json.*;
import java.util.HashSet;

/** One persisted job for the signed-in account. No group names or tokens in job extras. */
public class Alerts extends JobService {
    static final int JOB=293, UPDATE=294, TEST=295;
    static final String CHANNEL="lists";
    static final String OPEN="com.vyomantra.momslist.OPEN_UPDATE";
    static final String PREVIEW="com.vyomantra.momslist.PREVIEW";
    static final String OWNER="alertOwner";
    static final long INTERVAL=15*60*1000L;
    private static final String TAG="MomsListAlerts";
    private final Handler main=new Handler(Looper.getMainLooper());
    private volatile JobParameters running;

    static NotificationManager manager(Context c){
        return (NotificationManager)c.getSystemService(NOTIFICATION_SERVICE);
    }
    static boolean permitted(Context c){
        try{
            if(Build.VERSION.SDK_INT>=33&&c.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)
                    !=android.content.pm.PackageManager.PERMISSION_GRANTED)return false;
            NotificationManager nm=manager(c);
            if(nm==null||(Build.VERSION.SDK_INT>=24&&!nm.areNotificationsEnabled()))return false;
            if(Build.VERSION.SDK_INT>=26){
                NotificationChannel ch=nm.getNotificationChannel(CHANNEL);
                if(ch!=null&&ch.getImportance()==NotificationManager.IMPORTANCE_NONE)return false;
            }
            return true;
        }catch(RuntimeException ex){return false;}
    }
    static boolean schedule(Context c){
        if(!permitted(c))return false;
        try{
            NotificationManager nm=manager(c);
            if(Build.VERSION.SDK_INT>=26){
                NotificationChannel ch=new NotificationChannel(CHANNEL,"Shopping lists",NotificationManager.IMPORTANCE_DEFAULT);
                ch.setDescription("Updates to your shared shopping lists");
                nm.createNotificationChannel(ch);
            }
            JobScheduler js=(JobScheduler)c.getSystemService(JOB_SCHEDULER_SERVICE);
            if(js==null)return false;
            // Do not restart the timer every time the app enters the foreground.
            for(JobInfo job:js.getAllPendingJobs())
                if(job.getId()==JOB&&job.isPersisted())return true;
            JobInfo job=new JobInfo.Builder(JOB,new ComponentName(c,Alerts.class))
                .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
                .setPeriodic(INTERVAL).setPersisted(true).build();
            return js.schedule(job)==JobScheduler.RESULT_SUCCESS;
        }catch(RuntimeException ex){
            android.util.Log.w(TAG,"Cannot schedule group updates",ex);
            return false;
        }
    }
    static void stop(Context c){
        try{
            JobScheduler js=(JobScheduler)c.getSystemService(JOB_SCHEDULER_SERVICE);
            if(js!=null)js.cancel(JOB);
        }catch(RuntimeException ex){android.util.Log.w(TAG,"Could not stop scheduled checks",ex);}
        try{manager(c).cancelAll();}catch(RuntimeException ignored){}
    }
    static void clearBaseline(SharedPreferences s){
        SharedPreferences.Editor edit=s.edit();
        for(String key:s.getAll().keySet())if(key.startsWith("alert."))edit.remove(key);
        edit.apply();
    }
    static String text(Context c,String words){
        int lang=c.getSharedPreferences("shopping",MODE_PRIVATE).getInt("language",0);
        String[] list=words.split("[|]");
        return list[lang>=0&&lang<list.length?lang:0];
    }
    static boolean post(Context c,String user,String room,String title){
        if(user.isEmpty()||!user.equals(new Cloud(c).uid())||!permitted(c))return false;
        boolean test=room.isEmpty();
        try{
            Intent intent=new Intent(c,MainActivity.class)
                .setAction(test?PREVIEW:OPEN)
                .setData(new Uri.Builder().scheme("momslist-alert").authority("groups").appendPath(room).build())
                .putExtra(OWNER,user)
                .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP|Intent.FLAG_ACTIVITY_SINGLE_TOP);
            // PendingIntent matching ignores extras. A unique URI keeps each group independent.
            PendingIntent tap=PendingIntent.getActivity(c,test?TEST:UPDATE,intent,
                PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
            String body=test?
                text(c,"Group notifications are working.|குழு அறிவிப்புகள் செயல்படுகின்றன.|समूह सूचनाएँ चालू हैं।|ಗುಂಪಿನ ಸೂಚನೆಗಳು ಸಕ್ರಿಯವಾಗಿವೆ.|గ్రూప్ నోటిఫికేషన్లు పని చేస్తున్నాయి.|ഗ്രൂപ്പ് അറിയിപ്പുകൾ പ്രവർത്തിക്കുന്നു."):
                text(c,"Someone updated the shopping list. Tap to open.|பட்டியல் மாறியுள்ளது. திறக்க தட்டவும்.|सूची बदली है। खोलने के लिए टैप करें।|ಪಟ್ಟಿ ಬದಲಾಗಿದೆ. ತೆರೆಯಲು ಟ್ಯಾಪ್ ಮಾಡಿ.|జాబితా మారింది. తెరవడానికి నొక్కండి.|ലിസ്റ്റ് മാറി. തുറക്കാൻ ടാപ്പ് ചെയ്യുക.");
            Notification.Builder b=Build.VERSION.SDK_INT>=26?new Notification.Builder(c,CHANNEL):new Notification.Builder(c);
            b.setContentTitle(test?"Mom’s List":title).setContentText(body)
                .setStyle(new Notification.BigTextStyle().bigText(body))
                .setSmallIcon(R.drawable.ic_alert).setColor(0xff096451)
                .setCategory(Notification.CATEGORY_SOCIAL).setVisibility(Notification.VISIBILITY_PRIVATE)
                .setAutoCancel(true).setContentIntent(tap);
            manager(c).notify(room,test?TEST:UPDATE,b.build());
            return true;
        }catch(RuntimeException ex){
            android.util.Log.w(TAG,"Could not display notification",ex);return false;
        }
    }
    static void dismiss(Context c,String room){
        if(!room.isEmpty())try{manager(c).cancel(room,UPDATE);}catch(RuntimeException ignored){}
    }
    // All revision comparisons and account changes run on the main thread.
    static void seen(Context c,SharedPreferences s,String room,long revision){
        if(room.isEmpty()||revision<0||!s.getBoolean("alerts",false))return;
        String key="alert."+room;
        if(s.getLong(key,-1)<revision)s.edit().putLong(key,revision).apply();
        dismiss(c,room);
    }
    static JSONObject find(SharedPreferences s,String room){
        if(room==null||room.isEmpty())return null;
        try{
            JSONArray groups=new JSONArray(s.getString("groups","[]"));
            for(int n=0;n<groups.length();n++){
                JSONObject g=groups.optJSONObject(n);
                if(g!=null&&room.equals(g.optString("room")))return g;
            }
        }catch(JSONException ignored){}
        return null;
    }
    static void check(Context c,String user,JSONArray groups){
        if(user.isEmpty()||!user.equals(new Cloud(c).uid()))return;
        SharedPreferences s=c.getSharedPreferences("user."+user,MODE_PRIVATE);
        String json=groups.toString();
        if(!json.equals(s.getString("groups","")))s.edit().putString("groups",json).apply();
        if(!s.getBoolean("alerts",false)||!permitted(c))return;
        SharedPreferences.Editor edit=s.edit();
        HashSet<String> current=new HashSet<>();
        for(int i=0;i<groups.length();i++){
            JSONObject g=groups.optJSONObject(i);
            if(g==null)continue;
            String room=g.optString("room","");
            long revision=g.optLong("rev",-1);
            if(room.isEmpty()||revision<0)continue;
            String key="alert."+room;
            current.add(key);
            long before=s.getLong(key,-1);
            if(revision<=before)continue;
            // The first observation is silent. Ignore own edits and already-opened revisions.
            if(before>=0&&!g.optBoolean("mine")&&revision>s.getLong("rev."+room,-1)){
                if(!post(c,user,room,g.optString("title","Mom’s List")))continue;
            }else dismiss(c,room);
            edit.putLong(key,revision);
        }
        for(String key:s.getAll().keySet())if(key.startsWith("alert.")&&!current.contains(key)){
            dismiss(c,key.substring(6));edit.remove(key);
        }
        edit.apply();
    }
    static JSONArray fetch(Cloud cloud)throws Exception{
        return cloud.rpc(Cloud.obj("action","groups")).getJSONArray("groups");
    }
    @Override public boolean onStartJob(JobParameters p){
        Cloud cloud=new Cloud(this);String id=cloud.uid();
        if(id.isEmpty()||!permitted(this)||!getSharedPreferences("user."+id,MODE_PRIVATE).getBoolean("alerts",false))return false;
        running=p;
        Cloud.IO.execute(()->{
            JSONArray response=null;
            try{
                if(running==p&&cloud.uid().equals(id))response=fetch(cloud);
            }catch(Exception ignored){/* Keep the last baseline until the next successful check. */}
            final JSONArray groups=response;
            main.post(()->{
                if(running!=p)return;
                running=null;
                try{
                    if(groups!=null&&cloud.uid().equals(id))check(this,id,groups);
                }finally{jobFinished(p,false);}
            });
        });
        return true;
    }
    @Override public boolean onStopJob(JobParameters p){
        running=null;return false;
    }
}
