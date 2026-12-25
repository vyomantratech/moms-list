package com.vyomantra.momslist;

import android.app.*;
import android.content.*;
import android.os.*;
import org.json.JSONArray;

/** A user-started, cancellable shopping trip. Never started from boot or a background job. */
public final class LiveTrip extends Service {
    static final int ID=296;
    static final long DURATION=60L*60*1000, CHECK=9000;
    static final String CHANNEL="live_trip", STOP="com.vyomantra.momslist.STOP_TRIP";
    private static String activeUser="";
    private final Handler main=new Handler(Looper.getMainLooper());
    private String user="";
    private long until;
    private boolean ended;
    private Cloud cloud;
    private FamilyEvents events;
    private void checkCall(){
        Cloud.IO.execute(()->{
            if(!valid())return;
            try{
                org.json.JSONObject ring=cloud.family(Cloud.obj("op","ring"));
                main.post(()->{
                    if(!valid())return;
                    if(!ring.optBoolean("incoming")||ring.optBoolean("active"))Alerts.manager(this).cancel(CallService.INCOMING);
                    else if(!MainActivity.visible)CallService.ring(this,ring);
                });
            }catch(Exception ignored){}
        });
    }

    static boolean active(String who){return !who.isEmpty()&&who.equals(activeUser);}
    static void start(Context c){
        Intent i=new Intent(c,LiveTrip.class);
        if(Build.VERSION.SDK_INT>=26)c.startForegroundService(i);else c.startService(i);
    }
    static void stop(Context c){
        try{c.stopService(new Intent(c,LiveTrip.class));}catch(RuntimeException ignored){}
    }
    String text(String words){return Alerts.text(this,words);}
    Notification indicator(){
        Notification.Builder b;
        if(Build.VERSION.SDK_INT>=26){
            NotificationChannel ch=new NotificationChannel(CHANNEL,"Live shopping",NotificationManager.IMPORTANCE_LOW);
            Alerts.manager(this).createNotificationChannel(ch);
            b=new Notification.Builder(this,CHANNEL);
        }else b=new Notification.Builder(this).setPriority(Notification.PRIORITY_LOW);
        PendingIntent end=PendingIntent.getService(this,ID,new Intent(this,LiveTrip.class).setAction(STOP),
            PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
        Intent open=new Intent(this,MainActivity.class).setAction(Alerts.PREVIEW)
            .putExtra(Alerts.OWNER,user).setData(android.net.Uri.parse("momslist-alert://groups/live"))
            .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP|Intent.FLAG_ACTIVITY_SINGLE_TOP);
        String time=android.text.format.DateFormat.getTimeFormat(this).format(new java.util.Date(System.currentTimeMillis()+DURATION));
        return b.setSmallIcon(R.drawable.ic_alert).setContentTitle("Mom’s List")
            .setContentText(text("Checking shared lists until|இந்த நேரம் வரை பட்டியல்களைச் சரிபார்க்கும்|सूचियों की जाँच का समय|ಪಟ್ಟಿಗಳ ಪರಿಶೀಲನೆ ಮುಗಿಯುವ ಸಮಯ|జాబితాల తనిఖీ ముగిసే సమయం|ലിസ്റ്റ് പരിശോധന അവസാനിക്കുന്നത്")+" "+time)
            .setContentIntent(PendingIntent.getActivity(this,ID,open,PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT))
            .setOngoing(true).setOnlyAlertOnce(true).setCategory(Notification.CATEGORY_SERVICE)
            .addAction(android.R.drawable.ic_media_pause,text("Stop|நிறுத்து|रोकें|ನಿಲ್ಲಿಸಿ|ఆపు|നിർത്തുക"),end).build();
    }
    @Override public int onStartCommand(Intent intent,int flags,int startId){
        if(intent==null||STOP.equals(intent.getAction())){end();return START_NOT_STICKY;}
        if(!user.isEmpty())return START_NOT_STICKY;
        cloud=new Cloud(this);user=cloud.uid();
        try{
            if(Build.VERSION.SDK_INT>=29)
                startForeground(ID,indicator(),android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC);
            else startForeground(ID,indicator());
        }catch(RuntimeException blocked){
            String message="Android could not start live shopping.";
            if(!ShoppingUi.foregroundNotice(message))
                android.widget.Toast.makeText(this,message,android.widget.Toast.LENGTH_LONG).show();
            end();return START_NOT_STICKY;
        }
        activeUser=user;
        until=SystemClock.elapsedRealtime()+DURATION;
        main.postDelayed(this::end,DURATION);
        events=new FamilyEvents(cloud,(event,id)->{if(event.equals("call")||event.equals("resume"))checkCall();else if(event.equals("send")&&valid()&&!MainActivity.visible)CallService.message(this);});
        events.start();poll();return START_NOT_STICKY;
    }
    boolean valid(){
        return !ended&&SystemClock.elapsedRealtime()<until&&!user.isEmpty()&&user.equals(cloud.uid())
            &&getSharedPreferences("user."+user,MODE_PRIVATE).getBoolean("alerts",false)&&Alerts.permitted(this);
    }
    void poll(){
        if(!valid()){end();return;}
        if(!events.connected())checkCall();
        Cloud.IO.execute(()->{
            JSONArray response=null;
            try{if(user.equals(cloud.uid())&&Alerts.online(this))response=Alerts.fetch(cloud);}
            catch(Exception ignored){/* Retry on the next check without changing the baseline. */}
            JSONArray groups=response;
            main.post(()->{
                if(ended)return;
                if(!valid()){end();return;}
                if(groups!=null)Alerts.check(this,user,groups);
                main.postDelayed(this::poll,CHECK);
            });
        });
    }
    void end(){
        if(ended)return;
        ended=true;if(events!=null)events.stop();main.removeCallbacksAndMessages(null);
        if(user.equals(activeUser))activeUser="";
        stopForeground(true);stopSelf();
    }
    @Override public void onTimeout(int startId,int type){end();}
    @Override public void onDestroy(){
        ended=true;if(events!=null)events.stop();main.removeCallbacksAndMessages(null);
        if(user.equals(activeUser))activeUser="";
        super.onDestroy();
    }
    @Override public IBinder onBind(Intent i){return null;}
}
