package com.vyomantra.momslist;

import android.app.*;
import android.content.*;
import android.widget.*;
import org.json.*;

/** Lifecycle, permission prompts and group alert navigation for the current account. */
final class AlertOptions {
    final MainActivity a;
    AlertOptions(MainActivity host){a=host;}
    boolean checkingAlerts,returningFromSettings;
    long nextAlertCheck;
    String permissionOwner="",pushPermissionOwner="",defaultPermissionOwner="";
    static void defaults(SharedPreferences prefs){
        SharedPreferences.Editor e=prefs.edit();
        if(!prefs.contains("alerts"))e.putBoolean("alerts",true);
        if(!prefs.contains(PushRegistration.COMMS))e.putBoolean(PushRegistration.COMMS,true);
        e.apply();
    }
    void askDefaultPermission(){
        if(!a.started||!PushEnvelope.uuid(a.me)||!TermsAcceptance.accepted(a)||a.cloud.setupPending()||a.busy||a.inviteDialog!=null||a.calls.busy())return;
        if(android.os.Build.VERSION.SDK_INT<33||PushRegistration.permission(a)||a.prefs.getBoolean("alertPermissionAsked",false))return;
        if(!a.account.getBoolean("alerts",false)&&!a.account.getBoolean(PushRegistration.COMMS,false))return;
        defaultPermissionOwner=a.me;a.prefs.edit().putBoolean("alertPermissionAsked",true).apply();
        a.requestPermissions(new String[]{android.Manifest.permission.POST_NOTIFICATIONS},25);
    }
    void restoreAlerts(){
        if(a.me.isEmpty()||!a.account.getBoolean("alerts",false))return;
        if(!Alerts.permitted(a)){Alerts.stop(a);return;}
        if(!Alerts.schedule(a)){
            a.account.edit().putBoolean("alerts",false).apply();
            a.tip(a.t("Android couldn't schedule group updates. Try again in Profile.","குழு அறிவிப்புகளைத் தொடங்க முடியவில்லை. மீண்டும் முயற்சிக்கவும்."));
            if(a.tab==3)a.screen(3);
        }
    }
    /** Retained for offline instrumentation of the foreground service. No
     * normal account setting launches a manual diagnostic session. */
    void toggleTrip(){
        try{
            if(LiveTrip.active(a.me))LiveTrip.stop(a);
            else if(Alerts.permitted(a)&&a.account.getBoolean("alerts",false))LiveTrip.start(a);
            else{a.screen(3);return;}
        }catch(RuntimeException ex){a.tip("Android couldn't start live shopping. Check your notification settings.");}
    }
    void refreshAlerts(){
        if(LiveTrip.active(a.me))return;
        if(!a.started||a.busy||checkingAlerts||a.me.isEmpty()||!a.account.getBoolean("alerts",false))return;
        long now=android.os.SystemClock.elapsedRealtime();
        if(now<nextAlertCheck||!Alerts.permitted(a))return;
        nextAlertCheck=now+8500;
        String user=a.me;
        checkingAlerts=true;
        Cloud.IO.execute(()->{
            JSONArray result=null;
            try{
                if(Alerts.online(a)&&user.equals(a.cloud.uid()))result=Alerts.fetch(a.cloud);
            }catch(Exception ignored){/* Offline. Keep the current snapshot. */}
            JSONArray groups=result;
            a.runOnUiThread(()->{
                checkingAlerts=false;
                if(!a.isDestroyed()&&groups!=null&&user.equals(a.me)&&a.account.getBoolean("alerts",false))Alerts.check(a,user,groups);
            });
        });
    }
    void systemAlerts(){
        try{
            Intent settings;
            if(android.os.Build.VERSION.SDK_INT>=26){
                NotificationManager nm=Alerts.manager(a);
                android.app.NotificationChannel channel=nm.getNotificationChannel(Alerts.CHANNEL);
                if(nm.areNotificationsEnabled()&&channel!=null&&channel.getImportance()==NotificationManager.IMPORTANCE_NONE)
                    settings=new Intent(android.provider.Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS)
                        .putExtra(android.provider.Settings.EXTRA_CHANNEL_ID,Alerts.CHANNEL);
                else settings=new Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS);
                settings.putExtra(android.provider.Settings.EXTRA_APP_PACKAGE,a.getPackageName());
            }else settings=new Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                android.net.Uri.parse("package:"+a.getPackageName()));
            returningFromSettings=true;a.sharing=true;a.startActivity(settings);
        }catch(RuntimeException ex){
            returningFromSettings=false;a.sharing=false;
            a.tip("Open Android Settings → Apps → Mom’s List → Notifications.");
        }
    }
    void notificationOptions(LinearLayout box){
        boolean opted=a.account.getBoolean("alerts",false),allowed=Alerts.permitted(a);
        String label=a.tr("Group notifications|குழு அறிவிப்புகள்|समूह सूचनाएँ|ಗುಂಪಿನ ಸೂಚನೆಗಳು|గ్రూప్ నోటిఫికేషన్లు|ഗ്രൂപ്പ് അറിയിപ്പുകൾ");
        a.setting(box,"bell",label,"",opted&&allowed,v->{
            if(opted&&allowed){notifications(false);return;}
            if(android.os.Build.VERSION.SDK_INT>=33&&a.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)!=0){
                if(a.prefs.getBoolean("alertPermissionAsked",false)&&!a.shouldShowRequestPermissionRationale(android.Manifest.permission.POST_NOTIFICATIONS)){
                    systemAlerts();return;
                }
                permissionOwner=a.me;
                a.requestPermissions(new String[]{android.Manifest.permission.POST_NOTIFICATIONS},23);return;
            }
            if(!Alerts.permitted(a)){systemAlerts();return;}
            notifications(true);
        });
        if(PushRegistration.available(a)){
            boolean communications=a.account.getBoolean(PushRegistration.COMMS,false);
            a.setting(box,"bell",a.t("Message and call alerts","செய்தி மற்றும் அழைப்பு அறிவிப்புகள்"),"",communications&&PushRegistration.permission(a),v->{
                if(communications&&PushRegistration.permission(a)){comms(false);return;}
                if(android.os.Build.VERSION.SDK_INT>=33&&a.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)!=0){
                    if(a.prefs.getBoolean("alertPermissionAsked",false)&&!a.shouldShowRequestPermissionRationale(android.Manifest.permission.POST_NOTIFICATIONS)){systemAlerts();return;}
                    pushPermissionOwner=a.me;a.requestPermissions(new String[]{android.Manifest.permission.POST_NOTIFICATIONS},24);return;
                }
                if(!PushRegistration.permission(a)){systemAlerts();return;}
                comms(true);
            });
        }
        if(opted&&allowed&&PushRegistration.available(a)){
            a.put(box,a.label(a.t("Push alerts depend on your phone and connection. Background checks remain a fallback.","புஷ் அறிவிப்புகள் சாதனம் மற்றும் இணைப்பைப் பொறுத்தது. பின்னணி சரிபார்ப்பு மாற்றாக இருக்கும்."),13,a.MUTED,false),9,false);
        }else if(opted&&allowed){
            a.put(box,a.label(a.tr("Background group updates may take 15 minutes or longer. Open Mom’s List to sync sooner.|பின்னணி குழு புதுப்பிப்புகளுக்கு 15 நிமிடங்கள் அல்லது கூடுதல் நேரம் ஆகலாம். விரைவாகப் புதுப்பிக்க Mom’s List ஐத் திறக்கவும்.|बैकग्राउंड समूह अपडेट में 15 मिनट या अधिक लग सकते हैं। जल्दी सिंक के लिए Mom’s List खोलें।|ಹಿನ್ನೆಲೆ ಗುಂಪಿನ ನವೀಕರಣಕ್ಕೆ 15 ನಿಮಿಷ ಅಥವಾ ಹೆಚ್ಚು ಬೇಕಾಗಬಹುದು. ವೇಗದ ಸಿಂಕ್‌ಗಾಗಿ Mom’s List ತೆರೆಯಿರಿ.|బ్యాక్‌గ్రౌండ్ గ్రూప్ అప్‌డేట్‌లకు 15 నిమిషాలు లేదా ఎక్కువ పట్టవచ్చు. త్వరగా సింక్ చేయడానికి Mom’s List తెరవండి.|പശ്ചാത്തല ഗ്രൂപ്പ് അപ്‌ഡേറ്റുകൾക്ക് 15 മിനിറ്റോ കൂടുതലോ എടുത്തേക്കാം. വേഗത്തിൽ സമന്വയിപ്പിക്കാൻ Mom’s List തുറക്കുക."),13,a.MUTED,false),9,false);
        }else if(!allowed&&(opted||a.prefs.getBoolean("alertPermissionAsked",false)||android.os.Build.VERSION.SDK_INT<33)){
            a.put(box,a.label(a.t("Android has blocked alerts. Your lists will still sync when you open them.","அறிவிப்புகள் முடக்கப்பட்டுள்ளன. பட்டியலைத் திறக்கும்போது அது புதுப்பிக்கப்படும்."),13,a.MUTED,false),8,false);
            a.put(box,a.link(a.t("Open notification settings","அறிவிப்பு அமைப்புகளைத் திற"),v->systemAlerts()),0,false);
            if(opted)a.put(box,a.link(a.t("Stop background checks","பின்னணி சோதனைகளை நிறுத்து"),v->notifications(false)),0,false);
        }
    }
    void notifications(boolean on){
        if(a.me.isEmpty())return;
        boolean enabled=on&&Alerts.schedule(a);
        if(!enabled)Alerts.stop(a);
        if(on&&!enabled)a.tip(a.t("Couldn’t enable alerts. Check Android settings.","அறிவிப்புகளை இயக்க முடியவில்லை."));
        Alerts.clearBaseline(a.account);
        a.account.edit().putBoolean("alerts",enabled).apply();
        nextAlertCheck=0;
        PushRegistration.refresh(a,true);
        if(enabled)refreshAlerts();
        if(a.tab==3)a.screen(3);
    }
    void comms(boolean enabled){
        if(a.me.isEmpty())return;
        a.account.edit().putBoolean(PushRegistration.COMMS,enabled).apply();
        if(!enabled)PushDelivery.clearIncoming(a);
        PushRegistration.refresh(a,true);
        if(a.tab==3)a.screen(3);
    }
    void permissionResult(int code,int[] g){
        if(code==25){
            if(!a.me.equals(defaultPermissionOwner))return;
            defaultPermissionOwner="";
            restoreAlerts();PushRegistration.refresh(a,true);
            if(a.tab==3)a.screen(3);return;
        }
        if(code==24){
            if(a.me.isEmpty()||!pushPermissionOwner.equals(a.me))return;
            pushPermissionOwner="";
            if(g.length>0)a.prefs.edit().putBoolean("alertPermissionAsked",true).apply();
            comms(g.length>0&&g[0]==android.content.pm.PackageManager.PERMISSION_GRANTED);return;
        }
        if(code!=23||a.me.isEmpty()||!permissionOwner.equals(a.me))return;
        permissionOwner="";
        if(g.length>0)a.prefs.edit().putBoolean("alertPermissionAsked",true).apply();
        notifications(g.length>0&&g[0]==android.content.pm.PackageManager.PERMISSION_GRANTED);
    }
    boolean openAlert(Intent intent){
        boolean preview=Alerts.PREVIEW.equals(intent.getAction());
        if(!preview&&!Alerts.OPEN.equals(intent.getAction()))return false;
        // Never treat a group UUID from a notification as a one-use invitation.
        if(a.me.isEmpty()||!a.me.equals(intent.getStringExtra(Alerts.OWNER))||!a.account.getBoolean("alerts",false))return true;
        android.net.Uri data=intent.getData();
        if(data==null||!"momslist-alert".equals(data.getScheme())||!"groups".equals(data.getHost()))return true;
        if(a.composer!=null&&a.composer.isShowing()){
            a.tip(a.t("Finish your note first, then open Groups.","குறிப்பை முடித்த பின் குழுக்களைத் திறக்கவும்."));return true;
        }
        a.showOnStart=false;a.dismissWelcome();
        if(preview){a.screen(3);return true;}
        String target=data.getLastPathSegment();
        if(target==null||target.isEmpty())return true;
        Alerts.dismiss(a,target);
        if(target.equals(a.room)){a.screen(0);a.sync();return true;}
        JSONObject group=Alerts.find(a.account,target);
        if(group==null){a.screen(1);return true;}
        a.selectRoom(target,group.optString("title",a.groups()));
        return true;
    }
}
