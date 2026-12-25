package com.vyomantra.momslist;

import android.app.*;
import android.app.job.*;
import android.content.*;
import android.os.*;
import android.service.notification.StatusBarNotification;
import android.view.View;
import android.widget.TextView;
import android.widget.LinearLayout;
import android.widget.Button;
import org.json.*;
import java.util.ArrayList;

/** Run on a fresh disposable Android 15+ emulator; only audioOffer mode enables networking. */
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
    private boolean audioOnly;
    @Override public void onCreate(Bundle args){super.onCreate(args);audioOnly=args!=null&&"true".equals(args.getString("audioOnly"));start();}
    @Override public void onStart(){
        Bundle out=new Bundle();
        try{
            if(audioOnly){
                target=getTargetContext();
                expect(new Cloud(target).uid().isEmpty(),"Signed-out disposable device for WebRTC negotiation");
                android.net.ConnectivityManager cm=(android.net.ConnectivityManager)target.getSystemService(Context.CONNECTIVITY_SERVICE);
                for(int i=0;i<50&&cm.getActiveNetwork()==null;i++)SystemClock.sleep(200);
                expect(cm.getActiveNetwork()!=null,"Network enabled for real ICE candidate gathering");
                verifyAudioOffer();
                report.append("AUDIO_OFFER_OK\n");
            }else{runChecks();report.append("ALERT_CHECKS_OK\n");}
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
            if(n.getId()!=LiveTrip.ID&&(n.getNotification().flags&Notification.FLAG_GROUP_SUMMARY)==0)notices.add(n);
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
    StatusBarNotification session(){
        for(StatusBarNotification s:Alerts.manager(target).getActiveNotifications())if(s.getId()==LiveTrip.ID)return s;
        return null;
    }
    void openNotificationSettings(){
        runOnMainSync(()->{if(app.tab!=3)app.screen(3);});
        if(app.expandedProfileSection!=1)click("Notifications");
        expect(app.expandedProfileSection==1,"Notifications settings opened via visible section");
    }
    void exerciseProductAdditions()throws Exception{
        JSONObject data;
        try(java.io.BufferedReader reader=new java.io.BufferedReader(new java.io.InputStreamReader(target.openFileInput("household.json"),"UTF-8"))){
            data=new JSONObject(reader.readLine());
        }
        String id=data.getString("room");
        JSONObject initial=data.getJSONObject("initial"),milk=data.getJSONObject("milk"),unchanged=data.getJSONObject("unchanged");
        JSONArray later=data.getJSONObject("later").getJSONArray("groups");
        openNotificationSettings();
        click("Group notifications");
        runOnMainSync(()->{
            try{app.applyRedemption(data.getJSONObject("joined"));}
            catch(Exception e){throw new AssertionError(e);}
            expect(app.tab==0&&id.equals(app.room)&&"Test household".equals(app.title),"Redeemed invite opens the right shared basket");
            app.applySync(USER,id,-1,false,"[]",initial);
        });
        waitCount(0);
        runOnMainSync(()->app.applySync(USER,id,0,false,"[]",milk));
        waitCount(1);
        StatusBarNotification added=byTag(id);
        expect(added.getNotification().extras.getCharSequence(Notification.EXTRA_TEXT).toString().contains("Milk"),"Other member added Milk and Android displayed the product");
        expect(app.account.getString("items."+id,"").contains("Milk"),"The same read updated the open basket");
        runOnMainSync(()->{
            app.applySync(USER,id,1,false,app.account.getString("items."+id,""),unchanged);
            Alerts.check(app,USER,new JSONArray().put(Cloud.obj("room",id,"title","Test household","rev",1,"mine",false)));
        });
        SystemClock.sleep(500);waitCount(1);
        expect(byTag(id).getPostTime()==added.getPostTime(),"Routine sync neither cancels nor duplicates the alert");
        runOnMainSync(()->{Alerts.dismiss(app,id);app.screen(3);});
        // Invoke the same internal path from instrumentation, not a public
        // profile diagnostic button. The service still needs foreground state.
        runOnMainSync(()->app.alerts.toggleTrip());
        for(int i=0;i<50&&session()==null;i++)SystemClock.sleep(100);
        expect(session()!=null,"Live shopping service starts via the internal test path");
        getUiAutomation().performGlobalAction(android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_HOME);
        for(int i=0;i<50&&app.started;i++)SystemClock.sleep(100);
        expect(!app.started&&session()!=null,"Session remains active with Mom’s List in the background");
        runOnMainSync(()->Alerts.check(target,USER,later));
        waitCount(1);
        expect("Test household".equals(byTag(id).getNotification().extras.getString(Notification.EXTRA_TITLE)),"Second product update reaches Android while backgrounded");
        session().getNotification().actions[0].actionIntent.send();
        for(int i=0;i<50&&session()!=null;i++)SystemClock.sleep(100);
        expect(session()==null,"Stop action ends live checks");
        runOnMainSync(()->{app.alerts.notifications(false);});
        waitCount(0);
    }
    boolean handles(String address){
        Intent intent=new Intent(Intent.ACTION_VIEW,android.net.Uri.parse(address))
            .addCategory(Intent.CATEGORY_BROWSABLE).setPackage(target.getPackageName());
        return target.getPackageManager().resolveActivity(intent,android.content.pm.PackageManager.MATCH_DEFAULT_ONLY)!=null;
    }
    void invitationChecks(Cloud cloud){
        String url=InviteLinks.url(HOME);
        expect(url.equals("https://momslist.vyomantratech.com/join/#"+HOME),"Branded HTTPS invitation");
        expect(handles(url)&&handles(InviteLinks.HANDOFF+HOME),"Android resolves the App Link and browser button in the app");
        expect(!handles("https://momslist.vyomantratech.com/privacy")&&!handles("https://momslist.vyomantratech.com/terms"),"Policy pages remain in the browser");
        expect(handles(Cloud.CALLBACK),"OAuth callback is still registered");
        expect(HOME.equals(InviteLinks.shared("Mom’s List\n"+url,false))&&HOME.equals(InviteLinks.shared(InviteLinks.LEGACY+HOME,false)),"Shared text and older links are recognised");
        expect(InviteLinks.shared("https://unrelated.example/#"+HOME,false)==null&&InviteLinks.shared(url+"bad",true)==null,"Unrelated and malformed URLs are ignored");
        Intent pass=new Intent(Intent.ACTION_VIEW,android.net.Uri.parse(InviteLinks.HANDOFF+HOME));
        expect(HOME.equals(InviteLinks.incoming(pass)),"Browser button passes the original ticket");
        Intent view=new Intent(Intent.ACTION_VIEW,android.net.Uri.parse(url),target,MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        app=(MainActivity)startActivitySync(view);
        waitForIdleSync();
        expect(app.me.isEmpty()&&HOME.equals(app.prefs.getString("company.pending",""))&&app.inviteDialog==null,"Preserve an invitation through sign-in without redeeming");
        runOnMainSync(()->{
            cloud.prefs.edit().putString("uid",USER).putString("fullName","Example").commit();
            app.openAccount();app.screen(0);app.pending();
        });
        waitForIdleSync();
        expect(app.inviteDialog==null&&!TermsAcceptance.accepted(app)&&app.nav.getVisibility()==View.GONE,
            "Invitation cannot open before the signed-in member accepts the current terms");
        expect(HOME.equals(app.prefs.getString("company.pending","")),"Pending invitation is kept while terms are displayed");
        click("I agree and continue");
        expect(TermsAcceptance.accepted(app)&&TermsAcceptance.VERSION.equals(app.account.getString(TermsAcceptance.KEY,"")),
            "Affirmative acceptance saves the current version to this account");
        expect(app.inviteDialog!=null&&app.inviteDialog.isShowing(),"Signed-in member can now review the invitation");
        runOnMainSync(()->app.inviteDialog.cancel());
        waitForIdleSync();
        expect(!app.prefs.contains("company.pending")&&app.room.isEmpty(),"Cancel leaves membership and the basket alone");
        runOnMainSync(()->app.incoming(pass));
        waitForIdleSync();
        expect(app.inviteDialog.isShowing(),"Warm app receives a browser handoff");
        runOnMainSync(()->app.inviteDialog.cancel());
        waitForIdleSync();
    }
    void navigationMotion(){
        final View[] tabs=new View[4];
        runOnMainSync(()->{app.dismissWelcome();app.screen(4);});
        waitForIdleSync();SystemClock.sleep(550);
        runOnMainSync(()->{
            tabs[0]=app.nav.getChildAt(0);tabs[1]=app.nav.getChildAt(1);
            tabs[2]=app.nav.getChildAt(3);tabs[3]=app.nav.getChildAt(4);
            expect(Math.abs(app.nav.indicatorCenter()-app.nav.indicatorTarget())<1,"Indicator starts on Chats");
            app.screen(3);
            expect(app.nav.getChildAt(0)==tabs[0]&&app.nav.getChildAt(4)==tabs[3],"Tab controls persist across page switches");
            expect(tabs[3].isSelected(),"Profile is selected immediately");
            if(app.motion())expect(Math.abs(app.nav.indicatorCenter()-app.nav.indicatorTarget())>1,"Indicator travels instead of appearing at destination");
        });
        SystemClock.sleep(80);
        runOnMainSync(()->{
            app.screen(5);
            expect(tabs[1].isSelected()&&!tabs[3].isSelected(),"Rapid redirect selects Lists");
        });
        SystemClock.sleep(650);
        runOnMainSync(()->{
            expect(Math.abs(app.nav.indicatorCenter()-app.nav.indicatorTarget())<1,"Interrupted indicator settles at latest destination");
            expect(Math.abs(app.nav.indicatorTarget()-(tabs[1].getLeft()+tabs[1].getRight())/2f)<1,"Indicator is centered on Lists");
            expect(app.page.getTranslationX()==0&&app.page.getTranslationY()==0&&app.page.getAlpha()==1,"Page transition finishes fully visible");
        });
    }
    void googleProfileSetup(Cloud cloud){
        runOnMainSync(()->{
            String fixture="google-setup-fixture";
            SharedPreferences pending=target.getSharedPreferences("user."+fixture,0);
            String[] keys={"uid","fullName","shoppingName","email"};
            String[] previous=new String[keys.length];
            boolean[] present=new boolean[keys.length];
            for(int i=0;i<keys.length;i++){
                present[i]=cloud.prefs.contains(keys[i]);previous[i]=cloud.prefs.getString(keys[i],"");
            }
            int previousTab=app.tab;
            try{
                app.dismissWelcome();
                // Post-OAuth state only: never launch a real provider or
                // acquire a token in this disposable offline emulator.
                cloud.prefs.edit().putString("uid",fixture).putString("fullName","Provider Name")
                    .putString("shoppingName","").putString("email","new@example.invalid").commit();
                pending.edit().putBoolean("profileSetupPending",true).putString(TermsAcceptance.KEY,"outdated-revision").commit();
                app.openAccount();app.screen(4);
                expect(!TermsAcceptance.accepted(app)&&app.nav.getVisibility()==View.GONE&&app.setupHandleField==null,
                    "A different account and older terms revision cannot use the first account's acceptance");
                // Explicit fixture acceptance for a separate Google profile-setup test.
                pending.edit().putString(TermsAcceptance.KEY,TermsAcceptance.VERSION).commit();
                app.screen(4);
                expect(app.nav.getVisibility()==View.GONE&&app.setupHandleField!=null,"Pending Google sign-in opens profile setup before navigation");
                expect(app.value(app.fullField).isEmpty()&&app.value(app.aliasField).isEmpty()
                    &&app.value(app.setupHandleField).isEmpty(),"Provider name is not prefilled in the profile setup");
                expect("shopper_25".contentEquals(app.setupHandleField.getHint()),"Username example is neutral");
                app.authPrimary.performClick();
                expect(app.fullField.hasFocus()&&app.fullField.getError()!=null&&!app.busy,"Empty name cannot continue");
                app.fullField.setText("New shopper");app.setupHandleField.setText("1bad");
                app.authPrimary.performClick();
                expect(app.setupHandleField.hasFocus()&&app.setupHandleField.getError()!=null&&!app.busy,"Invalid username cannot reach server");
                app.setupHandleField.setText("shopper_25");
                app.screen(6);
                expect(app.nav.getVisibility()==View.GONE&&"New shopper".equals(app.value(app.fullField))
                    &&"shopper_25".equals(app.value(app.setupHandleField)),"Pending setup survives an attempted tab change with input intact");
            }finally{
                app.setupHandleField=null;app.setupName=app.setupAlias=app.setupUsername="";
                pending.edit().clear().commit();
                SharedPreferences.Editor restore=cloud.prefs.edit();
                for(int i=0;i<keys.length;i++)if(present[i])restore.putString(keys[i],previous[i]);else restore.remove(keys[i]);
                restore.commit();app.openAccount();app.screen(previousTab);
            }
        });
        waitForIdleSync();
    }
    boolean dialogClick(Dialog dialog,String title){
        ArrayList<View> views=new ArrayList<>();
        dialog.getWindow().getDecorView().findViewsWithText(views,title,View.FIND_VIEWS_WITH_TEXT);
        for(View v:views)if(v instanceof TextView&&title.contentEquals(((TextView)v).getText())&&v.isClickable())return v.performClick();
        return false;
    }
    void brandedPopups(){
        final int[] cancel={0},accept={0};
        runOnMainSync(()->{
            app.dismissWelcome();
            Dialog d=app.decision("Review","Test confirmation","Keep","Apply",true,()->cancel[0]++,dialog->{dialog.dismiss();accept[0]++;});
            expect(!(d instanceof AlertDialog)&&app.topSheet()==d,"Confirmation uses the rounded branded sheet");
            expect(dialogClick(d,"Keep"),"Confirmation negative action is accessible");
        });
        waitForIdleSync();
        expect(cancel[0]==1&&accept[0]==0,"Negative choice cancels without applying");
        runOnMainSync(()->{
            Dialog d=app.decision("Review","Test confirmation","Keep","Apply",false,()->cancel[0]++,dialog->{dialog.dismiss();accept[0]++;});
            expect(dialogClick(d,"Apply"),"Confirmation positive action is accessible");
        });
        waitForIdleSync();
        expect(cancel[0]==1&&accept[0]==1,"Positive choice applies exactly once, does not cancel");
        runOnMainSync(()->{
            android.widget.LinearLayout panel=app.line(true);
            MainActivity.UnitField unit=app.put(panel,app.units("pcs"),0,false);
            android.widget.EditText field=app.put(panel,app.input("Name",""),6,false);
            Dialog edit=app.sheet(panel);
            expect(unit.getSelectedItem().equals("pcs")&&unit.performClick(),"Unit opens a choice sheet");
            Dialog options=app.topSheet();
            expect(options!=null&&options!=edit,"Unit options are a branded modal");
            expect(dialogClick(options,"kg"),"Select kilograms from custom menu");
            expect(unit.getSelectedItemPosition()==1&&unit.getSelectedItem().equals("kg"),"Unit selection reaches the original field");
            field.setError("Enter a name");
            expect("Enter a name".contentEquals(field.getError()),"Field retains accessible validation error");
            expect(edit.getWindow().getDecorView().findViewWithTag("moms_notice")!=null,"Validation notice appears inside active modal");
            field.setText("Shopper");
            expect(field.getError()==null,"Editing clears the validation error");
            edit.dismiss();
            app.tip("Saved in Mom’s List");
            expect(app.getWindow().getDecorView().findViewWithTag("moms_notice")!=null,"Foreground tip uses branded in-app notice");
        });
        waitForIdleSync();
    }
    void groupNavigationScreens(){
        String saved=app.account.getString("groups",null);
        JSONObject fixture=Cloud.obj("room",HOME,"title","Family","admin",true,"invite",true);
        try{
            app.account.edit().putString("groups",new JSONArray().put(fixture).toString()).apply();
            app.screen(1);
            ArrayList<View> views=new ArrayList<>();
            for(String label:new String[]{"Share invitation","Members can invite","New group","Join with link","My list"}){
                views.clear();app.page.findViewsWithText(views,label,View.FIND_VIEWS_WITH_TEXT);
                expect(views.isEmpty(),"Group index does not expose inline "+label);
            }
            views.clear();app.page.findViewsWithText(views,"Family",View.FIND_VIEWS_WITH_TEXT);
            expect(!views.isEmpty(),"Group index lists a saved group");
            views.clear();app.page.findViewsWithText(views,"Group info for Family",View.FIND_VIEWS_WITH_CONTENT_DESCRIPTION);
            View info=null;
            for(View v:views)if("Group info for Family".equals(String.valueOf(v.getContentDescription())))info=v;
            expect(info!=null&&info.performClick()&&app.chats.info.shown.isShowing(),"Group index opens per-group information");
            Dialog details=app.chats.info.shown;
            views.clear();details.getWindow().getDecorView().findViewsWithText(views,"Who can invite?",View.FIND_VIEWS_WITH_TEXT);
            expect(views.isEmpty(),"Cached ownership alone does not expose invite-policy changes");
            app.chats.info.dismiss();
            Dialog actions=app.groupActions();
            views.clear();actions.getWindow().getDecorView().findViewsWithText(views,"New group",View.FIND_VIEWS_WITH_TEXT);
            expect(!views.isEmpty(),"Group actions sheet reaches creation");
            views.clear();actions.getWindow().getDecorView().findViewsWithText(views,"Join with link",View.FIND_VIEWS_WITH_TEXT);
            expect(!views.isEmpty(),"Group actions sheet reaches link redemption");
            actions.dismiss();
            LinearLayout panel=app.line(true);Dialog online=app.sheet(panel);
            JSONObject target=Cloud.obj("id",HOME,"group",true,"title","Family");
            app.chats.info.renderGroup(panel,online,target,Cloud.obj("title","Family","admin",true,"invite",true,"member_invites",false,"members",new JSONArray()),true);
            views.clear();panel.findViewsWithText(views,"Who can invite?",View.FIND_VIEWS_WITH_TEXT);
            expect(!views.isEmpty()&&views.get(0) instanceof Button,"Verified owner sees a branded invite-policy choice inside group info");
            views.clear();panel.findViewsWithText(views,"Share invitation",View.FIND_VIEWS_WITH_TEXT);
            expect(!views.isEmpty(),"Group info retains sharing the live invitation");
            app.chats.info.renderGroup(panel,online,target,Cloud.obj("title","Family","admin",false,"invite",false,"members",new JSONArray()),true);
            views.clear();panel.findViewsWithText(views,"Who can invite?",View.FIND_VIEWS_WITH_TEXT);
            expect(views.isEmpty(),"Ordinary members cannot see the owner-only policy choice");
            online.dismiss();
        }finally{
            app.chats.info.dismiss();
            if(saved==null)app.account.edit().remove("groups").apply();else app.account.edit().putString("groups",saved).apply();
        }
    }
    void familyScreens(){
        runOnMainSync(()->{
            app.dismissWelcome();
            expect(People.parse(InviteLinks.BASE+"user-test_shop").equals("test_shop"),"Profile QR uses approved domain");
            expect(People.parse(InviteLinks.BASE+"user-test_shop%23Intent").isEmpty(),"Malformed profile ignored");
            expect(People.parse(InviteLinks.url(HOME)).isEmpty(),"Basket ticket stays separate from contact");
            JSONObject peer=Cloud.obj("id",HOME,"user",FLAT,"title","shopper","accepted",true);
            app.screen(4);
            app.chats.generation++;
            app.chats.drawHome(Cloud.obj("handle","test_account","links",new JSONArray().put(peer),
                "groups",new JSONArray(),"blocked",new JSONArray(),"discover",false,
                "latest",Cloud.obj(HOME,Cloud.obj("body","New list","unread",true,"time",System.currentTimeMillis()))));
            expect(app.tab==4&&app.chats.people.handle().equals("test_account"),"Chats renders a registered user");
            app.hub.filter=1;app.hub.conversations();
            expect(app.hub.results.getChildCount()==1,"Unread filter matches the private conversation");
            app.hub.query.setText("Nobody");
            expect(app.hub.results.getChildCount()==1&&app.hub.results.getChildAt(0) instanceof TextView,"Search excludes non-matching people");
            app.hub.filter=0;app.hub.query.setText("");
            app.chats.open(peer);
            ArrayList<View> details=new ArrayList<>();
            app.chats.header.findViewsWithText(details,"Contact info",View.FIND_VIEWS_WITH_CONTENT_DESCRIPTION);
            View contactInfo=null;
            for(View button:details)if("Contact info".equals(String.valueOf(button.getContentDescription())))contactInfo=button;
            expect(contactInfo!=null&&contactInfo.performClick()&&app.chats.info.shown.isShowing(),"Contact info opens from chat header offline");
            app.chats.info.dismiss();
            app.chats.open(Cloud.obj("id",HOME,"group",true,"title","Family"));
            details.clear();app.chats.header.findViewsWithText(details,"Group info",View.FIND_VIEWS_WITH_CONTENT_DESCRIPTION);
            View groupInfo=null;
            for(View button:details)if("Group info".equals(String.valueOf(button.getContentDescription())))groupInfo=button;
            expect(groupInfo!=null&&groupInfo.performClick()&&app.chats.info.shown.isShowing(),"Group info opens from chat header offline");
            ArrayList<View> controls=new ArrayList<>();
            app.chats.info.shown.getWindow().getDecorView().findViewsWithText(controls,"Add member",View.FIND_VIEWS_WITH_TEXT);
            expect(controls.isEmpty(),"No owner management controls without server confirmation");
            app.chats.info.dismiss();
            groupNavigationScreens();
            app.chats.open(peer);
            app.chats.draw(new JSONArray().put(Cloud.obj("id",1,"kind","text","body","பால்","name","shopper","mine",false))
                .put(Cloud.obj("id",2,"kind","voice","body","Voice note","mine",true,"seen",1)));
            expect(app.chats.feed.getChildCount()==2,"Tamil message and voice bubble render");
            ArrayList<View> buttons=new ArrayList<>();
            app.chats.feed.findViewsWithText(buttons,"Play voice note",View.FIND_VIEWS_WITH_CONTENT_DESCRIPTION);
            expect(!buttons.isEmpty(),"Voice player is inside the conversation");
            app.chats.editor.setText("Rice");
            app.screen(0);
            expect("Rice".equals(app.account.getString("draft."+HOME,"")),"Conversation draft is saved");
            expect(app.nav.getVisibility()==View.GONE&&app.chats.composer==null&&app.form.getParent()==app.frame,"Chat gives way to the fixed item composer");
            app.screen(5);
            expect(app.nav.getVisibility()==View.VISIBLE&&app.nav.getChildCount()==5,"Dashboard restores four tabs and create");
            app.screen(6);
            expect(app.hub.contacts(true).size()==1,"Contacts shows the accepted fixture only");
            app.screen(0);
            String legacy=new JSONArray().put(new JSONArray().put("Milk").put("1").put("L").put(false)).toString();
            app.decode(legacy);
            String id=app.items.get(0).id;
            app.items.get(0).voice="voice-fixture";
            app.decode(app.encode());
            expect(app.items.get(0).voice.equals("voice-fixture")&&app.items.get(0).id.equals(id),"Product voice payload and ID survive round trip");
            app.items.clear();
            app.openLocal("local.breakfast");app.name.setText("2 kg rice");app.addItem();
            expect(app.items.size()==1&&"rice".equals(app.items.get(0).name)&&"kg".equals(app.items.get(0).unit),"Quick entry recognises units");
            app.openLocal("local.supper");
            expect(app.items.isEmpty(),"Named lists have separate storage");
            app.openLocal("local.breakfast");
            expect(app.items.size()==1&&"2".equals(app.items.get(0).qty),"Return to an offline named list");
            ArrayList<View> undoViews=new ArrayList<>();
            app.page.findViewsWithText(undoViews,"Undo",View.FIND_VIEWS_WITH_TEXT);
            expect(undoViews.isEmpty(),"Ordinary item additions leave no persistent Undo");
            java.util.Set<String> priorHistory=new java.util.HashSet<>(app.account.getAll().keySet());
            app.finishTrip();
            expect(dialogClick(app.topSheet(),app.getString(android.R.string.ok)),"Confirm finish trip");
            expect(!app.account.contains("items.local.breakfast"),"Finished named list is no longer active");
            String archived=null;
            for(String key:app.account.getAll().keySet())if(key.startsWith("trip.")&&!priorHistory.contains(key))archived=key;
            expect(archived!=null&&app.account.getString(archived,"").contains("rice"),"Finished trip is recoverable from History");
            app.openLocal("");
            undoViews.clear();app.page.findViewsWithText(undoViews,"Undo",View.FIND_VIEWS_WITH_TEXT);
            expect(undoViews.isEmpty(),"No Undo after finishing a shopping trip");
            if(archived!=null)app.account.edit().remove(archived).apply();
            app.account.edit().remove("items.local.breakfast").remove("changed.local.breakfast")
                .remove("handle").remove("inbox").remove("draft."+HOME).apply();
        });
        waitForIdleSync();
    }
    void verifyAudioOffer()throws Exception{
        getUiAutomation().grantRuntimePermission(target.getPackageName(),android.Manifest.permission.RECORD_AUDIO);
        java.util.concurrent.CountDownLatch ready=new java.util.concurrent.CountDownLatch(1);
        String[] result={""};
        AudioPeer[] pair=new AudioPeer[2];
        runOnMainSync(()->{
            android.util.Log.i("MLAudio","Starting offer");
            pair[0]=new AudioPeer(new AudioPeer.Listener(){
                public void failed(String error){result[0]=error;ready.countDown();}
                public void connected(){}
                public void state(String message){}
                public void description(String offer){
                    if(!CallSdp.usable(offer)||offer.contains("m=video")){failed("Expected audio only with an ICE candidate");return;}
                    android.util.Log.i("MLAudio","Starting answer");
                    pair[1]=new AudioPeer(new AudioPeer.Listener(){
                        public void failed(String error){result[0]=error;ready.countDown();}
                        public void connected(){}
                        public void state(String message){}
                        public void description(String answer){
                            android.util.Log.i("MLAudio","Applying answer");
                            pair[0].answer(answer,()->{
                                result[0]=CallSdp.usable(answer)&&!answer.contains("m=video")?"OK":"Missing audio ICE candidate";
                                ready.countDown();
                            });
                        }
                    });
                    pair[1].start(target,offer,CallSdp.MAX_GATHER_MS);
                }
            });
            pair[0].start(target,null,CallSdp.MAX_GATHER_MS);
        });
        ready.await(30,java.util.concurrent.TimeUnit.SECONDS);
        android.util.Log.i("MLAudio","Closing audio peers");
        runOnMainSync(()->{for(AudioPeer p:pair)if(p!=null)p.close();});
        expect("OK".equals(result[0]),"WebRTC audio-only offer and answer on emulator "+result[0]);
    }
    void verifyOfflineAudioRoute()throws Exception{
        android.net.ConnectivityManager cm=(android.net.ConnectivityManager)target.getSystemService(Context.CONNECTIVITY_SERVICE);
        for(int i=0;i<50&&cm.getActiveNetwork()!=null;i++)SystemClock.sleep(200);
        expect(cm.getActiveNetwork()==null,"Network remains disabled for offline tests");
        getUiAutomation().grantRuntimePermission(target.getPackageName(),android.Manifest.permission.RECORD_AUDIO);
        java.util.concurrent.CountDownLatch ready=new java.util.concurrent.CountDownLatch(1);
        String[] result={""};AudioPeer[] peer=new AudioPeer[1];
        try{
            runOnMainSync(()->{
                peer[0]=new AudioPeer(new AudioPeer.Listener(){
                    public void description(String sdp){result[0]="Unexpected offline candidate";ready.countDown();}
                    public void failed(String message){result[0]=message;ready.countDown();}
                    public void connected(){}
                    public void state(String message){}
                });
                peer[0].start(target,null,2500L);
            });
            expect(ready.await(8,java.util.concurrent.TimeUnit.SECONDS),"Offline audio setup resolves within its bound");
            expect(result[0].startsWith("Couldn't find an audio route"),"Offline audio rejects missing ICE route");
        }finally{runOnMainSync(()->{if(peer[0]!=null)peer[0].close();});}
    }
    void pushNotificationActions(Cloud cloud){
        runOnMainSync(()->{
            // No Firebase network, real account or credentials. Simulate only the
            // signed-in local state needed to verify notification action hygiene.
            PushRegistration.refresh(target,true);
            expect(PushRegistration.state(target).getString("registeredOwner","").isEmpty(),"No push registration while signed out");
            String owner="11111111-aaaa-4111-8111-111111111111";
            String call="22222222-bbbb-4222-8222-222222222222";
            SharedPreferences account=PushRegistration.account(target,owner);
            try{
                account.edit().putString(TermsAcceptance.KEY,TermsAcceptance.VERSION).commit();
                cloud.prefs.edit().putString("uid",owner).putString("access","offline-fixture-not-a-real-token").commit();
                PushDelivery.showIncoming(target,owner,call,30000,"Sample contact");
                String nonce=PushRegistration.state(target).getString("ringNonce","");
                expect(PushEnvelope.uuid(nonce),"Call alert records private one-shot action nonce");
                Intent wrong=new Intent(target,MainActivity.class).setAction(PushDelivery.ANSWER)
                    .putExtra("pushOwner",owner).putExtra("pushCall",call).putExtra("pushNonce","incorrect");
                expect(PushDelivery.claim(target,wrong)==null,"Spoofed exported activity call action is rejected");
                Intent valid=new Intent(wrong).putExtra("pushNonce",nonce);
                PushDelivery.Action result=PushDelivery.claim(target,valid);
                expect(result!=null&&result.answer&&call.equals(result.call),"Valid immutable action is eligible for server verification");
                expect(PushDelivery.claim(target,valid)==null,"Notification action is one-shot");
            }finally{
                PushDelivery.clearIncoming(target);account.edit().clear().commit();cloud.prefs.edit().clear().commit();
            }
        });
        waitForIdleSync();
    }
    void runChecks()throws Exception{
        PhotoChecks.run(this);
        target=getTargetContext();
        Cloud cloud=new Cloud(target);
        expect(cloud.uid().isEmpty(),"Disposable install with no user");
        expect(Build.VERSION.SDK_INT>=35,"Android 15 or later");
        expect(!Alerts.permitted(target)&&!Alerts.schedule(target),"No scheduling or crash when permission is denied");
        getUiAutomation().grantRuntimePermission(target.getPackageName(),android.Manifest.permission.POST_NOTIFICATIONS);
        expect(Alerts.permitted(target),"Notification permission granted");
        SharedPreferences defaultsFixture=target.getSharedPreferences("notification_defaults_fixture",0);
        defaultsFixture.edit().clear().commit();AlertOptions.defaults(defaultsFixture);
        expect(defaultsFixture.getBoolean("alerts",false)&&defaultsFixture.getBoolean(PushRegistration.COMMS,false),"New accounts default both notification preferences on");
        defaultsFixture.edit().putBoolean("alerts",false).putBoolean(PushRegistration.COMMS,false).commit();AlertOptions.defaults(defaultsFixture);
        expect(!defaultsFixture.getBoolean("alerts",true)&&!defaultsFixture.getBoolean(PushRegistration.COMMS,true),"Explicit notification opt-out preserved");defaultsFixture.edit().clear().commit();
        pushNotificationActions(cloud);
        invitationChecks(cloud);
        googleProfileSetup(cloud);
        brandedPopups();
        familyScreens();
        navigationMotion();
        VoiceMotionChecks.run(this);
        verifyOfflineAudioRoute();
        waitForIdleSync();
        runOnMainSync(()->{app.dismissWelcome();app.screen(3);});
        click("Privacy and contacts");
        expect(app.expandedProfileSection==2,"Privacy settings opened through visible row");
        click("Account");
        expect(app.expandedProfileSection==3,"Account settings opened through visible row");
        runOnMainSync(()->{
            ArrayList<View> views=new ArrayList<>();
            app.page.findViewsWithText(views,"Delete account",View.FIND_VIEWS_WITH_TEXT);
            expect(!views.isEmpty(),"Account deletion stays accessible");
        });
        openNotificationSettings();
        click("Group notifications");
        JobScheduler scheduler=(JobScheduler)target.getSystemService(Context.JOB_SCHEDULER_SERVICE);
        JobInfo job=scheduler.getPendingJob(Alerts.JOB);
        expect(job!=null&&job.isPersisted()&&job.isPeriodic()&&job.getRequiredNetwork()!=null,"Persisted periodic network job enabled");
        expect(app.account.getBoolean("alerts",false),"Opt-in saved");
        runOnMainSync(()->{
            for(String label:new String[]{"Start live shopping","Send test notification","Replay intro"}){
                ArrayList<View> views=new ArrayList<>();
                app.page.findViewsWithText(views,label,View.FIND_VIEWS_WITH_TEXT);
                expect(views.isEmpty(),"No profile diagnostic control: "+label);
            }
            expect(Alerts.post(app,app.me,"",""),"Internal test notification path succeeds");
        });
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
        runOnMainSync(()->Alerts.dismiss(app,HOME));
        snapshot(4,2,false);waitCount(0);
        runOnMainSync(()->app.screen(3));
        snapshot(6,2,false);waitCount(1);
        openNotificationSettings();
        click("Group notifications");waitCount(0);
        expect(scheduler.getPendingJob(Alerts.JOB)==null&&!app.account.getBoolean("alerts",true),"Disabling cancels the job and alerts");
        snapshot(7,3,false);waitCount(0);
        expect(!Alerts.post(target,"different-account",HOME,"Other"),"Account mismatch suppressed");
        exerciseProductAdditions();
        runOnMainSync(()->{cloud.prefs.edit().clear().commit();app.finish();});
    }
}
