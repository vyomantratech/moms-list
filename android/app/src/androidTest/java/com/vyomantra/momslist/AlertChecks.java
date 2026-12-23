package com.vyomantra.momslist;

import android.app.*;
import android.app.job.*;
import android.content.*;
import android.os.*;
import android.service.notification.StatusBarNotification;
import android.view.View;
import android.widget.TextView;
import org.json.*;
import java.util.ArrayList;

/** Run only on a fresh offline Android 15 emulator. No network or real account required. */
public final class AlertChecks extends Instrumentation {
    static final String USER="sample-account";
    static final String HOME="11111111-1111-4111-8111-111111111111";
    static final String FLAT="22222222-2222-4222-8222-222222222222";
    final StringBuilder report=new StringBuilder();
    MainActivity app;
    Context target;
    void expect(boolean condition,String message){
        if(!condition)throw new AssertionError(message);
        report.append("PASS ").append(message).append('\n');
    }
    @Override public void onCreate(Bundle args){super.onCreate(args);start();}
    @Override public void onStart(){
        Bundle out=new Bundle();
        try{
            runChecks();report.append("ALERT_CHECKS_OK\n");
            out.putString("stream",report.toString());finish(Activity.RESULT_OK,out);
        }catch(Throwable e){
            out.putString("stream",report.toString()+android.util.Log.getStackTraceString(e));finish(Activity.RESULT_CANCELED,out);
        }
    }
    void click(String label){
        boolean[] found={false};
        runOnMainSync(()->{
            ArrayList<View> views=new ArrayList<>();
            app.page.findViewsWithText(views,label,View.FIND_VIEWS_WITH_TEXT);
            for(View view:views){
                if(!(view instanceof TextView)||!label.contentEquals(((TextView)view).getText()))continue;
                View button=view;
                while(!button.isClickable()&&button.getParent() instanceof View)button=(View)button.getParent();
                found[0]=button.performClick();break;
            }
        });
        waitForIdleSync();
        expect(found[0],"Tap "+label);
    }
    void snapshot(long home,long flat,boolean mine){
        JSONArray groups=new JSONArray()
            .put(Cloud.obj("room",HOME,"title","Family","rev",home,"mine",mine))
            .put(Cloud.obj("room",FLAT,"title","Flatmates","rev",flat,"mine",false));
        runOnMainSync(()->Alerts.check(target,USER,groups));
        SystemClock.sleep(550);
    }
    StatusBarNotification[] active(){
        ArrayList<StatusBarNotification> notices=new ArrayList<>();
        for(StatusBarNotification n:Alerts.manager(target).getActiveNotifications()){
            if((n.getNotification().flags&Notification.FLAG_GROUP_SUMMARY)==0)notices.add(n);
        }
        return notices.toArray(new StatusBarNotification[0]);
    }
    StatusBarNotification byTag(String id){
        for(StatusBarNotification n:active())if(id.equals(n.getTag()))return n;
        throw new AssertionError("Missing notification "+id);
    }
    void waitCount(int n){
        for(int i=0;i<30&&active().length!=n;i++)SystemClock.sleep(100);
        StatusBarNotification[] all=Alerts.manager(target).getActiveNotifications();
        report.append("Android records: ").append(all.length);
        for(StatusBarNotification entry:all)report.append(" [").append(entry.getId()).append(' ')
            .append(entry.getTag()).append(" flags=").append(entry.getNotification().flags).append(']');
        report.append(" observed revisions ").append(app.account.getLong("alert."+HOME,-1))
            .append('/').append(app.account.getLong("alert."+FLAT,-1)).append('\n');
        expect(active().length==n,n+" individual notifications, found "+active().length);
    }
    void runChecks()throws Exception{
        target=getTargetContext();
        Cloud cloud=new Cloud(target);
        expect(cloud.uid().isEmpty(),"Disposable install with no user");
        expect(Build.VERSION.SDK_INT>=35,"Android 15 or later");
        expect(!Alerts.permitted(target)&&!Alerts.schedule(target),"No scheduling or crash when permission is denied");
        getUiAutomation().grantRuntimePermission(target.getPackageName(),android.Manifest.permission.POST_NOTIFICATIONS);
        expect(Alerts.permitted(target),"Notification permission granted");
        cloud.prefs.edit().putString("uid",USER).putString("fullName","Example").commit();
        app=(MainActivity)startActivitySync(new Intent(target,MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        waitForIdleSync();
        runOnMainSync(()->{app.dismissWelcome();app.screen(3);});
        click("Group notifications");
        JobScheduler scheduler=(JobScheduler)target.getSystemService(Context.JOB_SCHEDULER_SERVICE);
        JobInfo job=scheduler.getPendingJob(Alerts.JOB);
        expect(job!=null&&job.isPersisted()&&job.isPeriodic()&&job.getRequiredNetwork()!=null,"Persisted periodic network job enabled");
        expect(app.account.getBoolean("alerts",false),"Opt-in saved");
        click("Send test notification");
        waitCount(1);
        expect(active()[0].getId()==Alerts.TEST,"Test notification delivered by Android");
        Alerts.manager(target).cancelAll();waitCount(0);
        snapshot(1,1,false);waitCount(0);
        snapshot(2,1,true);waitCount(0);
        snapshot(3,2,false);waitCount(2);
        StatusBarNotification first=byTag(HOME),second=byTag(FLAT);
        expect(!first.getNotification().contentIntent.equals(second.getNotification().contentIntent),"Separate destinations for two rooms");
        expect("Family".equals(first.getNotification().extras.getString(Notification.EXTRA_TITLE)),"Group name displayed");
        snapshot(3,2,false);
        expect(first.getPostTime()==byTag(HOME).getPostTime(),"Repeated revision is silent");
        snapshot(4,2,false);waitCount(2);
        expect(byTag(HOME).getPostTime()>first.getPostTime(),"New revision replaces the same group notification");
        ActivityOptions options=ActivityOptions.makeBasic();
        options.setPendingIntentBackgroundActivityStartMode(ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED);
        byTag(FLAT).getNotification().contentIntent.send(target,0,null,null,null,null,options.toBundle());
        for(int i=0;i<50&&!FLAT.equals(app.account.getString("current",""));i++)SystemClock.sleep(100);
        waitForIdleSync();
        expect(FLAT.equals(app.account.getString("current","")),"Notification tap opens the intended basket");
        expect(!app.prefs.contains("company.pending"),"Alert is never mistaken for a join link");
        waitCount(1);
        runOnMainSync(()->Alerts.seen(app,app.account,HOME,5));
        snapshot(5,2,false);waitCount(0);
        runOnMainSync(()->app.screen(3));
        snapshot(6,2,false);waitCount(1);
        click("Group notifications");waitCount(0);
        expect(scheduler.getPendingJob(Alerts.JOB)==null&&!app.account.getBoolean("alerts",true),"Disabling cancels the job and alerts");
        snapshot(7,3,false);waitCount(0);
        expect(!Alerts.post(target,"different-account",HOME,"Other"),"Account mismatch suppressed");
        runOnMainSync(()->{cloud.prefs.edit().clear().commit();app.finish();});
    }
}
