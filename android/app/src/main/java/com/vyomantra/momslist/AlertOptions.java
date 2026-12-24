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
    String permissionOwner="";
    void restoreAlerts(){
        if(a.me.isEmpty()||!a.account.getBoolean("alerts",false))return;
        if(!Alerts.permitted(a)){Alerts.stop(a);return;}
        if(!Alerts.schedule(a)){
            a.account.edit().putBoolean("alerts",false).apply();
            a.tip(a.t("Android couldn't schedule group updates. Try again in Profile.","குழு அறிவிப்புகளைத் தொடங்க முடியவில்லை. மீண்டும் முயற்சிக்கவும்."));
            if(a.tab==3)a.screen(3);
        }
    }
    Button tripButton;
    void updateTripButton(){
        if(tripButton==null||a.tab!=3)return;
        String text=LiveTrip.active(a.me)?
            a.tr("Stop live shopping|நேரடி அறிவிப்புகளை நிறுத்து|लाइव खरीदारी बंद करें|ಲೈವ್ ಶಾಪಿಂಗ್ ನಿಲ್ಲಿಸಿ|లైవ్ షాపింగ్ ఆపు|ലൈവ് ഷോപ്പിംഗ് നിർത്തുക"):
            a.tr("Start live shopping · 1 hr|நேரடி அறிவிப்புகள் · 1 மணி|लाइव खरीदारी · 1 घंटा|ಲೈವ್ ಶಾಪಿಂಗ್ · 1 ಗಂಟೆ|లైవ్ షాపింగ్ · 1 గంట|ലൈവ് ഷോപ്പിംഗ് · 1 മണിക്കൂർ");
        if(!text.contentEquals(tripButton.getText()))tripButton.setText(text);
    }
    void toggleTrip(){
        try{
            if(LiveTrip.active(a.me))LiveTrip.stop(a);
            else if(Alerts.permitted(a)&&a.account.getBoolean("alerts",false))LiveTrip.start(a);
            else{a.screen(3);return;}
            a.timer.postDelayed(this::updateTripButton,400);
        }catch(RuntimeException ex){a.tip("Android couldn't start live shopping. Check your notification settings.");}
    }
    void refreshAlerts(){
        updateTripButton();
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
        tripButton=null;
        if(opted&&allowed){
            a.put(a.hub.body,a.label(a.tr("Live shopping checks your groups about every 9 seconds, even with the screen off. It uses extra data and battery. Otherwise, background checks can take 15 minutes or more.|திரை அணைந்தாலும் சுமார் 9 வினாடிகளுக்கு ஒருமுறை சரிபார்க்கும். அதிக டேட்டா மற்றும் பேட்டரி தேவை. சாதாரணமாக 15 நிமிடங்கள் அல்லது கூடுதல் நேரம் ஆகலாம்.|लाइव मोड में स्क्रीन बंद होने पर भी लगभग हर 9 सेकंड में जाँच होती है। डेटा और बैटरी अधिक लगती है। सामान्य जाँच में 15 मिनट या अधिक लग सकते हैं।|ಲೈವ್ ಮೋಡ್ ಪ್ರತಿ 9 ಸೆಕೆಂಡಿಗೆ ಪರಿಶೀಲಿಸುತ್ತದೆ. ಹೆಚ್ಚು ಡೇಟಾ ಮತ್ತು ಬ್ಯಾಟರಿ ಬಳಸುತ್ತದೆ. ಸಾಮಾನ್ಯವಾಗಿ 15 ನಿಮಿಷ ಅಥವಾ ಹೆಚ್ಚು ಬೇಕಾಗಬಹುದು.|లైవ్ మోడ్ ప్రతి 9 సెకన్లకు తనిఖీ చేస్తుంది. ఎక్కువ డేటా, బ్యాటరీ వాడుతుంది. సాధారణంగా 15 నిమిషాలు లేదా ఎక్కువ పట్టవచ్చు.|ലൈവ് മോഡ് 9 സെക്കൻഡ് ഇടവിട്ട് പരിശോധിക്കും. കൂടുതൽ ഡാറ്റയും ബാറ്ററിയും ഉപയോഗിക്കും. സാധാരണയായി 15 മിനിറ്റോ കൂടുതലോ എടുക്കാം."),13,a.MUTED,false),9,false);
            tripButton=a.put(a.hub.body,a.button("",a.SOFT,v->toggleTrip()),10,false);
            a.withIcon(tripButton,"basket",a.GREEN);updateTripButton();
            Button test=a.put(a.hub.body,a.link(a.tr("Send test notification|சோதனை அறிவிப்பை அனுப்பு|टेस्ट सूचना भेजें|ಪರೀಕ್ಷಾ ಸೂಚನೆ ಕಳುಹಿಸಿ|పరీక్ష నోటిఫికేషన్ పంపు|പരീക്ഷണ അറിയിപ്പ് അയയ്ക്കുക"),v->{
                if(Alerts.post(a,a.me,"",""))a.tip(a.t("Check your notification shade.","அறிவிப்புகளைப் பார்க்கவும்."));
                else{a.tip("Check Android notification settings.");a.screen(3);}
            }),2,false);
            a.withIcon(test,"bell",a.GREEN);
        }else if(!allowed&&(opted||a.prefs.getBoolean("alertPermissionAsked",false)||android.os.Build.VERSION.SDK_INT<33)){
            a.put(a.hub.body,a.label(a.t("Android has blocked alerts. Your lists will still sync when you open them.","அறிவிப்புகள் முடக்கப்பட்டுள்ளன. பட்டியலைத் திறக்கும்போது அது புதுப்பிக்கப்படும்."),13,a.MUTED,false),8,false);
            a.put(a.hub.body,a.link(a.t("Open notification settings","அறிவிப்பு அமைப்புகளைத் திற"),v->systemAlerts()),0,false);
            if(opted)a.put(a.hub.body,a.link(a.t("Stop background checks","பின்னணி சோதனைகளை நிறுத்து"),v->notifications(false)),0,false);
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
        if(enabled)refreshAlerts();
        if(a.tab==3)a.screen(3);
    }
    void permissionResult(int code,int[] g){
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
