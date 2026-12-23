package com.vyomantra.momslist;

import android.app.*;
import android.app.job.*;
import android.content.*;
import android.os.Build;
import org.json.*;

public class Alerts extends JobService {
    static final int JOB=293;
    static void schedule(Context c,boolean on){
        JobScheduler js=(JobScheduler)c.getSystemService(JOB_SCHEDULER_SERVICE);
        js.cancel(JOB);
        if(on)js.schedule(new JobInfo.Builder(JOB,new ComponentName(c,Alerts.class))
            .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY).setPeriodic(15*60*1000L).build());
    }
    static void check(Context c,SharedPreferences s,JSONArray rooms){
        if(!s.getBoolean("alerts",false))return;
        for(int i=0;i<rooms.length();i++){
            JSONObject r=rooms.optJSONObject(i);
            String k="alert."+r.optString("room");
            long n=r.optLong("rev"),before=s.getLong(k,n);
            s.edit().putLong(k,n).apply();
            if(n<=before||r.optBoolean("mine"))continue;
            NotificationManager nm=(NotificationManager)c.getSystemService(NOTIFICATION_SERVICE);
            Notification.Builder b;
            if(Build.VERSION.SDK_INT>=26){
                nm.createNotificationChannel(new NotificationChannel("lists","Shopping lists",NotificationManager.IMPORTANCE_DEFAULT));
                b=new Notification.Builder(c,"lists");
            }else b=new Notification.Builder(c);
            Intent intent=new Intent(c,MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP);
            b.setContentTitle("Mom’s List").setContentText(r.optString("title")+" · Shopping list updated")
              .setSmallIcon(android.R.drawable.ic_dialog_info).setAutoCancel(true)
              .setContentIntent(PendingIntent.getActivity(c,0,intent,PendingIntent.FLAG_IMMUTABLE));
            try{nm.notify(k.hashCode(),b.build());}catch(SecurityException denied){}
        }
    }
    public boolean onStartJob(JobParameters p){
        Cloud.IO.execute(()->{
            Cloud cloud=new Cloud(this);String id=cloud.uid();
            try{
                if(!id.isEmpty()){
                    JSONArray groups=cloud.rpc(Cloud.obj("action","groups")).getJSONArray("groups");
                    if(cloud.uid().equals(id))check(this,getSharedPreferences("user."+id,0),groups);
                }
            }catch(Exception ignored){}
            jobFinished(p,false);
        });return true;
    }
    public boolean onStopJob(JobParameters p){return false;}
}
