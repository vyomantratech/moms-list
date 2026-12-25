package com.vyomantra.momslist;

import android.app.*;
import android.content.*;
import android.os.*;
import android.media.AudioAttributes;
import android.media.RingtoneManager;
import android.content.pm.PackageManager;
import org.json.JSONObject;

/** Started only from visible, explicit place/answer actions. */
public final class CallService extends Service {
    static final int MESSAGE=4143;
    static final String CHAT="com.vyomantra.momslist.CHAT";
    static void message(Context c){
        if(!Alerts.permitted(c))return;
        try{
            Notification.Builder b;
            if(Build.VERSION.SDK_INT>=26){
                NotificationChannel channel=new NotificationChannel("family_chats","Chats",NotificationManager.IMPORTANCE_DEFAULT);
                Alerts.manager(c).createNotificationChannel(channel);
                b=new Notification.Builder(c,"family_chats");
            }else b=new Notification.Builder(c);
            Alerts.manager(c).notify(MESSAGE,b.setSmallIcon(R.drawable.ic_alert).setContentTitle("Mom’s List")
                .setContentText("New message · Open chats").setContentIntent(open(c,CHAT)).setAutoCancel(true)
                .setCategory(Notification.CATEGORY_MESSAGE).setVisibility(Notification.VISIBILITY_PRIVATE).build());
        }catch(RuntimeException ignored){}
    }
    static final String OPEN="com.vyomantra.momslist.OPEN_CALL",END="com.vyomantra.momslist.END_CALL";
    static final int ONGOING=4141,INCOMING=4142;
    static PendingIntent open(Context c,String action){
        return PendingIntent.getActivity(c,action.hashCode(),new Intent(c,MainActivity.class)
            .setAction(action).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP|Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
    }
    static Notification.Builder notification(Context c,boolean incoming){
        String channel=incoming?"family_incoming":"family_voice";
        Notification.Builder b;
        if(Build.VERSION.SDK_INT>=26){
            NotificationChannel ch=new NotificationChannel(channel,incoming?"Incoming calls":"Voice calls",incoming?NotificationManager.IMPORTANCE_HIGH:NotificationManager.IMPORTANCE_LOW);
            if(incoming){
                ch.setSound(RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE),new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_NOTIFICATION_RINGTONE).build());
                ch.enableVibration(true);
            }
            Alerts.manager(c).createNotificationChannel(ch);
            b=new Notification.Builder(c,channel);
        }else{
            b=new Notification.Builder(c).setPriority(incoming?Notification.PRIORITY_HIGH:Notification.PRIORITY_LOW);
            if(incoming)b.setSound(RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)).setDefaults(Notification.DEFAULT_VIBRATE);
        }
        return b.setSmallIcon(R.drawable.ic_alert).setCategory(Notification.CATEGORY_CALL)
            .setOnlyAlertOnce(true).setVisibility(Notification.VISIBILITY_PRIVATE).setContentIntent(open(c,OPEN));
    }
    static void ring(Context c,JSONObject r){
        ring(c,r,r.optInt("seconds")*1000L);
    }
    static void ring(Context c,JSONObject r,long remaining){
        if(!r.optBoolean("incoming")||r.optBoolean("active")||remaining<=0)return;
        if(Build.VERSION.SDK_INT>=33&&c.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED)return;
        if(Build.VERSION.SDK_INT>=24&&!Alerts.manager(c).areNotificationsEnabled())return;
        try{
            Notification.Builder b=notification(c,true).setContentTitle("Incoming voice call")
                .setContentText("@"+r.optString("name")+"  ·  Tap to answer or decline").setAutoCancel(true);
            if(Build.VERSION.SDK_INT>=26)b.setTimeoutAfter(remaining);
            Alerts.manager(c).notify(INCOMING,b.build());
        }catch(RuntimeException ignored){}
    }
    public int onStartCommand(Intent intent,int flags,int startId){
        try{
            Notification n=notification(this,false).setContentTitle("Mom’s List · Voice call").setOngoing(true)
                .setContentText("Tap to return to your basket").addAction(android.R.drawable.ic_menu_close_clear_cancel,"End",open(this,END)).build();
            if(Build.VERSION.SDK_INT>=30)startForeground(ONGOING,n,android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE);
            else startForeground(ONGOING,n);
        }catch(RuntimeException e){stopSelf();}
        return START_NOT_STICKY;
    }
    @Override public void onDestroy(){stopForeground(true);super.onDestroy();}
    public IBinder onBind(Intent i){return null;}
}
