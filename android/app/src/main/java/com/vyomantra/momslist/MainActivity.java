package com.vyomantra.momslist;


import android.app.*;
import android.content.*;

import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;

import android.text.InputType;
import android.view.*;
import android.widget.*;
import org.json.*;
import java.util.*;

public class MainActivity extends ShoppingUi {
    final Chats chats=new Chats(this);
    final Hub hub=new Hub(this);
    String localId="";
    String listTitle(){return room.isEmpty()&&localId.isEmpty()?myList():title;}
    void openLocal(String id){
        if(room.isEmpty()&&localId.equals(id)){screen(0);return;}
        account.edit().putString("current","").putString("localId",id).apply();
        openAccount();screen(0);
    }
    void trip(String k){
        try{
            JSONObject trip=new JSONObject(account.getString(k,"{}"));String data=trip.getString("items");
            LinearLayout p=line(true);Dialog d=sheet(p);
            heavy(put(p,label(trip.getString("name"),23,INK,true),0,false));
            JSONArray saved=new JSONArray(data);
            for(int i=0;i<saved.length();i++){
                JSONArray it=saved.getJSONArray(i);
                TextView row=put(p,label(it.optString(0)+"  ·  "+it.optString(1)+" "+it.optString(2),16,INK,false),11,false);
                decorate(row,it.optString(0));
                if(!it.optString(4).isEmpty())thumbnail(p,it.optString(4),92);
                if(!it.optString(9).isEmpty())put(p,link("Play voice note",v->notes.play(it.optString(9))),0,false);
            }
            put(p,button("Copy to a new list",GREEN,v->{
                d.dismiss();String id="local."+UUID.randomUUID();
                account.edit().putString("title."+id,trip.optString("name")).apply();openLocal(id);
                decode(data);for(Item item:items){item.id=UUID.randomUUID().toString();item.picked=false;item.pickedBy="";}
                save();
            }),22,false);
            put(p,link("Close",v->d.dismiss()),4,false);
        }catch(JSONException ex){tip("This saved trip is unavailable.");}
    }
    final Calls calls=new Calls(this);
    final VoiceNotes notes=new VoiceNotes(this);
    FamilyEvents events;
    Runnable pendingMic;
    boolean pendingSync;
    String animatedId="";
    void microphone(Runnable action){
        if(checkSelfPermission(android.Manifest.permission.RECORD_AUDIO)==android.content.pm.PackageManager.PERMISSION_GRANTED){action.run();return;}
        pendingMic=action;requestPermissions(new String[]{android.Manifest.permission.RECORD_AUDIO},214);
    }
    void changed(String event,String id){
        if(!TermsAcceptance.accepted(this)||cloud.setupPending())return;
        if(event.equals("call")||event.equals("resume"))calls.check();
        if(!started)return;
        if(event.equals("basket")||event.equals("resume")){
            if(loading)pendingSync=true;else sync();
            alerts.nextAlertCheck=0;alerts.refreshAlerts();
        }
        if(tab==5&&(event.equals("basket")||event.equals("people")))hub.index();
        if(tab==6&&event.equals("people"))hub.refresh();
        if(tab==4){
            if(chats.thread.isEmpty()){
                if(event.equals("people")||event.equals("send")||event.equals("call")||event.equals("resume"))hub.refresh();
            }else if(event.equals("people"))screen(4);
            else if(id.equals(chats.thread)||event.equals("resume"))chats.refresh();
        }
        if(event.equals("send")&&!id.equals(chats.thread))tip(t("New message · Chats","புதிய செய்தி · அரட்டை"));
    }
    @Override protected void onDestroy(){
        if(events!=null)events.stop();notes.stop();calls.end(true);timer.removeCallbacksAndMessages(null);
        super.onDestroy();
    }
    static final String[] QUOTES={
        "Never forget what Mom said.",
        "Made for every Indian home.",
        "Little lists. Happier homes.",
        "Everything Mom needs, remembered."
    };
    FrameLayout root;
    LinearLayout welcome, tools;
    boolean showOnStart, sharing;
    final Runnable closeIntro=()->dismissWelcome();
    void dismissWelcome(){
        if(welcome==null)return;
        welcome.removeCallbacks(closeIntro);
        root.removeView(welcome);
        welcome=null;
        page.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_AUTO);
    }
    @Override protected void onStart(){
        super.onStart();
        started=visible=true;PushRegistration.attach(this);
        if(TermsAcceptance.accepted(this)&&!cloud.setupPending()){
            events.start();if(!chats.thread.isEmpty())chats.refresh();
            calls.resumed();if(!me.isEmpty())calls.check();
            alerts.nextAlertCheck=0;alerts.restoreAlerts();
            PushRegistration.refresh(this,false);dispatchNotificationAction();
            timer.postDelayed(alerts::askDefaultPermission,1900);
        }
        timer.post(tick);if(showOnStart&&!sharing&&!calls.busy()&&pendingMic==null)showWelcome();
        showOnStart=false;
        sharing=false;
    }
    @Override protected void onResume(){
        super.onResume();
        sharing=false;
        PushRegistration.refresh(this,false);
        if(alerts.returningFromSettings){
            alerts.returningFromSettings=false;
            if(!me.isEmpty()&&tab==3)screen(3);
        }
    }
    @Override protected void onStop(){
        started=visible=false;PushRegistration.detach(this);timer.removeCallbacks(tick);dismissWelcome();notes.stop();calls.suspended();
        if(!calls.busy())events.stop();
        if(chats.editor!=null)account.edit().putString("draft."+chats.thread,value(chats.editor)).apply();
        showOnStart=true;
        super.onStop();
    }
    void showWelcome(){
        int index=prefs.getInt("nextQuote",0);
        prefs.edit().putInt("nextQuote",(index+1)%QUOTES.length).apply();
        welcome=line(true);
        welcome.setGravity(Gravity.CENTER);
        welcome.setPadding(dp(22),dp(14),dp(22),dp(14));
        welcome.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
            dark?new int[]{0xff18392e,PAPER,0xff132922}:new int[]{0xfffff2c9,PAPER,0xffdff5e7}));
        welcome.setOnClickListener(v->dismissWelcome());
        page.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        boolean compact=getResources().getConfiguration().screenHeightDp<440;
        ImageView logo=put(welcome,new ImageView(this),0,false);
        logo.setImageResource(R.drawable.momlist);
        logo.getLayoutParams().height=dp(compact?86:150);
        TextView brand=put(welcome,label("Mom’s List",compact?32:42,GREEN,true),10,false);
        heavy(brand);
        brand.setGravity(Gravity.CENTER);
        TextView quote=put(welcome,label(QUOTES[index],18,INK,false),12,false);
        quote.setGravity(Gravity.CENTER);
        quote.setTypeface(Typeface.create("serif",Typeface.ITALIC));
        quote.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        if(!compact&&motion()){
            ArcCaption arc=put(welcome,new ArcCaption(this),5,false);
            arc.getLayoutParams().height=dp(38);arc.setAlpha(0);
            arc.animate().alpha(1).setStartDelay(540).setDuration(370).start();
        }
        TextView credit=put(welcome,label("A product of Vyomantra Technologies",12,MUTED,false),compact?10:36,false);
        credit.setGravity(Gravity.CENTER);
        root.addView(welcome,new FrameLayout.LayoutParams(-1,-1));
        if(!motion()){welcome.postDelayed(closeIntro,2000);return;}
        logo.setScaleX(.83f);logo.setScaleY(.83f);
        logo.animate().scaleX(1).scaleY(1).setDuration(390)
            .setInterpolator(new android.view.animation.OvershootInterpolator(1.4f)).start();
        quote.setAlpha(0);quote.setTranslationY(dp(10));
        quote.animate().alpha(1).translationY(0).setStartDelay(430).setDuration(280).start();
        welcome.postDelayed(closeIntro,2500);
    }

    static volatile boolean visible;
    boolean ta;
    String t(String en,String tamil){return ta?tamil:en;}
    final ArrayList<Item> items=new ArrayList<>();
    final String[] units={"pcs","kg","g","L","ml","pack","dozen"};
    SharedPreferences prefs;
    LinearLayout page, rows;
    TextView counter;
    ProgressBar bar;
    EditText name, qty;
    UnitField unit;
    static class Item {
        String name, qty, unit, photo="",by="",pickedBy="",id=UUID.randomUUID().toString(),voice="";
        boolean picked;
        long time;
        Item(String n,String q,String u,boolean p){name=n; qty=q; unit=u; picked=p;}
    }
    /** A compact button with the same selection API as the old Spinner,
     * opening our branded choice sheet rather than the native dropdown. */
    final class UnitField extends Button {
        int position;
        final String title=tr("Unit|அலகு|इकाई|ಘಟಕ|యూనిట్|യൂണിറ്റ്");
        UnitField(String current){
            super(MainActivity.this);
            setAllCaps(false);setTextSize(15);setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));
            setTextColor(INK);setMinWidth(0);setMinimumWidth(0);setMinHeight(dp(48));setMinimumHeight(dp(48));
            setStateListAnimator(null);setElevation(0);
            ripple(this,border(WHITE,EDGE,16));pad(this,9,8);
            setCompoundDrawablesRelative(null,null,symbol("down",GREEN,15),null);
            setCompoundDrawablePadding(dp(3));
            setContentDescription(title);
            setSelection(Arrays.asList(units).indexOf(current));
            setOnClickListener(v->choices(title,units,position,this::setSelection));
        }
        void setSelection(int value){
            position=Math.max(0,Math.min(units.length-1,value));
            setText(units[position]);
            if(android.os.Build.VERSION.SDK_INT>=30)setStateDescription(units[position]);
        }
        int getSelectedItemPosition(){return position;}
        String getSelectedItem(){return units[position];}
    }
    UnitField units(String current){return new UnitField(current);}
    void tip(String s){notice(s);}
    Cloud cloud;
    SharedPreferences account;
    String room="",me="",next="",title="",draftPhoto="";
    int lang,tab;
    boolean busy,loading,started;
    LinearLayout frame;
    MotionNavigation nav;
    ScrollView scroll;
    TextView status;
    String[] languages={"English","தமிழ்","हिन्दी","ಕನ್ನಡ","తెలుగు","മലയാളം"};
    String tr(String words){String[] parts=words.split("[|]");return parts.length>lang?parts[lang]:parts[0];}
    String home(){return tr("Basket|கூடை|टोकरी|ಬುಟ್ಟಿ|బుట్ట|കൂട");}
    String groups(){return tr("Groups|குழுக்கள்|समूह|ಗುಂಪುಗಳು|సమూహాలు|ഗ്രൂപ്പുകൾ");}
    String history(){return tr("History|வரலாறு|इतिहास|ಇತಿಹಾಸ|చరిత్ర|ചരിത്രം");}
    String profile(){return tr("Profile|சுயவிவரம்|प्रोफ़ाइल|ಪ್ರೊಫೈಲ್|ప్రొఫైల్|പ്രൊഫൈൽ");}
    String myList(){return tr("My list|என் பட்டியல்|मेरी सूची|ನನ್ನ ಪಟ್ಟಿ|నా జాబితా|എന്റെ ലിസ്റ്റ്");}
    String key(){return "items."+(room.isEmpty()?localId:room);}
    void openAccount(){
        basketDraft=quantityDraft="";draftUnit=0;name=null;viewingNotes=false;
        draft=draftPhoto="";
        me=cloud.uid();
        account=getSharedPreferences("user."+me,0);
        if(PushEnvelope.uuid(me))AlertOptions.defaults(account);
        room=account.getString("current","");
        localId=room.isEmpty()?account.getString("localId",""):"";
        title=account.getString("title."+(room.isEmpty()?localId:room),myList());
        try{chats.directory=new JSONObject(account.getString("inbox","{}"));}catch(Exception e){chats.directory=new JSONObject();}
        items.clear();
        if(!me.isEmpty())decode(account.getString(key(),"[]"));
    }
    @Override public Object onRetainNonConfigurationInstance(){return Boolean.TRUE;}
    @Override public void onCreate(Bundle state){
        super.onCreate(state);
        prefs=getSharedPreferences("shopping",MODE_PRIVATE);
        cloud=new Cloud(this);events=new FamilyEvents(cloud,this::changed);
        lang=prefs.getInt("language",prefs.getBoolean("ta",false)?1:0);ta=lang==1;
        // Android owns light/dark mode. uiMode is intentionally not listed
        // in manifest configChanges, so a system night-mode change recreates
        // this Activity with the same saved account, tab and selected colors.
        dark=(getResources().getConfiguration().uiMode&android.content.res.Configuration.UI_MODE_NIGHT_MASK)==android.content.res.Configuration.UI_MODE_NIGHT_YES;
        if(prefs.contains("dark"))prefs.edit().remove("dark").apply();
        palette();brand(prefs.getBoolean("berry",true));
        openAccount();loadCatalog();
        getWindow().setStatusBarColor(PAPER);getWindow().setNavigationBarColor(PAPER);
        int flags=dark?0:View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
        if(!dark&&android.os.Build.VERSION.SDK_INT>=26)flags|=View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
        getWindow().getDecorView().setSystemUiVisibility(flags);
        root=new FrameLayout(this);frame=line(true);root.addView(frame);setContentView(root);
        frame.setBackgroundColor(PAPER);
        frame.setOnApplyWindowInsetsListener((v,i)->{
            v.setPadding(i.getSystemWindowInsetLeft(),i.getSystemWindowInsetTop(),i.getSystemWindowInsetRight(),i.getSystemWindowInsetBottom());return i;
        });
        scroll=put(frame,new ScrollView(this),0,true);scroll.setFillViewport(true);
        page=line(true);page.setGravity(Gravity.TOP);page.setPadding(dp(16),dp(14),dp(16),dp(28));
        page.setFocusableInTouchMode(true);scroll.addView(page);
        root.getViewTreeObserver().addOnGlobalLayoutListener(this::fitSearch);
        nav=put(frame,new MotionNavigation(this),0,false);
        nav.setGravity(Gravity.CENTER);
        if(motion())nav.setElevation(dp(5));
        showOnStart=getLastNonConfigurationInstance()==null;
        if(state!=null&&state.getString("owner","").equals(me)){
            alerts.permissionOwner=state.getString("permissionOwner","");
            authMode=state.getInt("auth");lastMail=state.getString("mail","");
            registrationName=state.getString("registration","");registrationAlias=state.getString("alias","");
            viewingNotes=state.getBoolean("notes");
            basketDraft=state.getString("name","");quantityDraft=state.getString("qty","");draftUnit=state.getInt("unit");
            setupName=state.getString("setupName","");setupAlias=state.getString("setupAlias","");setupUsername=state.getString("setupUsername","");
        }
        screen(state==null?4:state.getInt("tab"));
        if(state!=null&&tab==0&&TermsAcceptance.accepted(this)&&state.getBoolean("composer")&&me.equals(state.getString("owner"))&&room.equals(state.getString("room"))){
            draft=state.getString("note","");draftPhoto=state.getString("attachment","");commentDialog();
        }
        if(state==null)incoming(getIntent());else pending();
    }
    @Override protected void onSaveInstanceState(Bundle b){
        super.onSaveInstanceState(b);b.putString("permissionOwner",alerts.permissionOwner);b.putInt("tab",tab);b.putString("owner",me);b.putString("room",room);
        if(cloud.setupPending()){
            rememberSetup();
            b.putString("setupName",setupName);b.putString("setupAlias",setupAlias);b.putString("setupUsername",setupUsername);
        }else if(me.isEmpty()){
            rememberForm();b.putInt("auth",authMode);b.putString("mail",lastMail);
            b.putString("registration",registrationName);b.putString("alias",registrationAlias);
        }else{
            b.putBoolean("notes",viewingNotes);
            b.putString("name",name==null?basketDraft:name.getText().toString());
            b.putString("qty",qty==null?quantityDraft:qty.getText().toString());
            b.putInt("unit",unit==null?draftUnit:unit.getSelectedItemPosition());
            if(composer!=null&&noteField!=null){
                b.putBoolean("composer",true);b.putString("note",noteField.getText().toString());b.putString("attachment",draftPhoto);
            }
        }
    }
    void heading(String s){
        TextView h=put(page,label(s,30,INK,true),6,false);
        heavy(h);
    }
    TextView sub(String s){return put(page,label(s,15,MUTED,false),7,false);}
    Button action(String s,int col,View.OnClickListener l){return put(page,button(s,col,l),9,false);}
    @Override public void onBackPressed(){
        if(welcome!=null){dismissWelcome();return;}
        if(!me.isEmpty()&&!TermsAcceptance.accepted(this)){signOutPrompt();return;}
        if(cloud.setupPending()){signOutPrompt();return;}
        if(me.isEmpty()&&authMode!=LOGIN){authPage(LOGIN);return;}
        if(!chats.thread.isEmpty()){screen(4);return;}
        if(!me.isEmpty()&&tab==1){screen(6);return;}
        if(!me.isEmpty()&&tab==2){screen(5);return;}
        if(!me.isEmpty()&&tab==0&&viewingNotes){section(false);return;}
        if(!me.isEmpty()&&name!=null&&(name.hasFocus()||qty.hasFocus())){page.requestFocus();hideMatches();return;}
        if(!me.isEmpty()&&tab!=4){screen(tab==0?5:4);return;}
        super.onBackPressed();
    }
    String basketDraft="",quantityDraft="";
    int draftUnit;
    void screen(int n){
        int previousTab=tab;
        boolean hadVisibleNavigation=nav.getVisibility()==View.VISIBLE&&nav.getChildCount()>0;
        if(cloud.setupPending())rememberSetup();
        setupHandleField=null;
        keyboard(getCurrentFocus());chats.leave();hub.reset();
        if(form!=null)frame.removeView(form);
        form=null;
        timer.removeCallbacks(searchTask);
        if(tab==0&&name!=null&&!me.isEmpty()){
            basketDraft=name.getText().toString();quantityDraft=qty.getText().toString();draftUnit=unit.getSelectedItemPosition();
        }
        name=null;qty=null;unit=null;matches=null;rows=null;
        authPrimary=null;authMessage=null;emailField=fullField=aliasField=null;
        tab=n;page.removeAllViews();status=null;
        page.requestFocus();scroll.scrollTo(0,0);
        nav.setVisibility(me.isEmpty()?View.GONE:View.VISIBLE);
        if(me.isEmpty()){loginScreen();return;}
        if(!TermsAcceptance.accepted(this)){TermsAcceptance.show(this);return;}
        if(cloud.setupPending()){nav.setVisibility(View.GONE);profileSetup();return;}
        hub.navigation(n,hadVisibleNavigation&&previousTab!=n);
        if(n==0)nav.setVisibility(View.GONE);
        if(n==0){
            basket();
            if(!basketDraft.isEmpty()){name.setText(basketDraft);qty.setText(quantityDraft);unit.setSelection(draftUnit);}
        }else if(n==1)rooms();else if(n==2)past();else if(n==4)chats.home();
        else if(n==5)hub.index();
        else if(n==6){hub.addressBook();hub.refresh();}else settings();
        if(previousTab!=n)enterPage(page,hadVisibleNavigation?hub.direction(previousTab,n):0);
        else resetMotion(page);
        page.requestFocus();
    }
    interface Work{JSONObject run()throws Exception;}
    interface Done{void accept(JSONObject result)throws Exception;}
    void request(Work operation,Done done){
        if(busy){tip("Please wait for the previous request.");return;}busy=true;
        final String user=me;waiting(true);
        Cloud.IO.execute(()->{
            try{
                JSONObject data=operation.run();
                runOnUiThread(()->{
                    busy=false;if(isDestroyed()||!me.equals(user))return;
                    waiting(false);try{done.accept(data);}catch(Exception e){tip("Could not open this response.");}
                });
            }catch(Exception e){
                runOnUiThread(()->{
                    busy=false;if(isDestroyed()||!me.equals(user))return;waiting(false);
                    String message=e.getClass()==java.io.IOException.class?e.getMessage():t("Connection unavailable. Try again when online.","இணையம் கிடைக்கவில்லை. மீண்டும் முயற்சிக்கவும்.");
                    if(me.isEmpty()||cloud.setupPending()){
                        if(cloud.setupPending())lockSetupHandle();
                        feedback(message,true);
                    }else tip(message);
                });
            }
        });
    }
    void call(JSONObject p,Done done){
        if(!TermsAcceptance.accepted(this)){screen(4);return;}
        request(()->cloud.rpc(p),done);
    }
    void signed(JSONObject result){
        if(!result.optBoolean("ok")){tip("Check your email, verify your address and sign in.");return;}
        expandedProfileSection=0;authMode=LOGIN;lastMail=registrationName=registrationAlias="";
        setupName=setupAlias=setupUsername="";
        openAccount();
        if(!TermsAcceptance.accepted(this)||cloud.setupPending()){screen(4);return;}
        finishSignIn();
    }
    void finishSignIn(){
        screen(4);
        if(!TermsAcceptance.accepted(this)||cloud.setupPending())return;
        if(prefs.contains("items")&&!prefs.getString("items","[]").equals("[]")){
            confirm("Import previous local list?","Add the items from the earlier version on this device to your personal basket?",()->{
                selectRoom("","");ArrayList<Item> old=new ArrayList<>(items);
                decode(prefs.getString("items","[]"));for(Item copy:items)copy.id=UUID.randomUUID().toString();items.addAll(0,old);save();
                prefs.edit().remove("items").apply();
            });
        }
        alerts.nextAlertCheck=0;alerts.restoreAlerts();alerts.refreshAlerts();PushRegistration.refresh(this,true);
        timer.postDelayed(alerts::askDefaultPermission,1900);
        if("recover".equals(cloud.prefs.getString("flow",""))){
            cloud.prefs.edit().remove("flow").apply();changePassword();
        }
        loadProfile();
        if(started)events.start();
        if(prefs.contains("contactLink"))screen(6);
        pending();
    }
    String setupName="",setupAlias="",setupUsername="";
    EditText setupHandleField;
    void rememberSetup(){
        if(setupHandleField==null)return;
        setupName=value(fullField);setupAlias=value(aliasField);setupUsername=value(setupHandleField);
    }
    String usernameText(){return tr("Username|பயனர் பெயர்|यूज़रनेम|ಬಳಕೆದಾರ ಹೆಸರು|వినియోగదారు పేరు|ഉപയോക്തൃനാമം");}
    void lockSetupHandle(){
        String saved=cloud.setupHandle();
        if(setupHandleField!=null&&!saved.isEmpty()){
            setupHandleField.setText(saved);setupHandleField.setEnabled(false);
        }
    }
    void profileSetup(){
        LinearLayout top=put(page,line(false),0,false);
        ImageView logo=put(top,new ImageView(this),0,false);square(logo,38);logo.setImageResource(R.drawable.momlist);
        serif(put(top,label("Mom’s List",19,INK,true),8,true));
        put(top,link(languages[lang],v->language()),2,false);
        serif(put(page,label(tr("Set up your profile|உங்கள் சுயவிவரத்தை அமைக்கவும்|अपनी प्रोफ़ाइल सेट करें|ನಿಮ್ಮ ಪ್ರೊಫೈಲ್ ಹೊಂದಿಸಿ|మీ ప్రొఫైల్ ఏర్పాటు చేయండి|നിങ്ങളുടെ പ്രൊഫൈൽ സജ്ജമാക്കുക"),29,INK,true),30,false));
        sub(tr("Signed in with Google. Choose how you appear on Mom’s List.|Google மூலம் உள்நுழைந்துள்ளீர்கள். உங்கள் பெயரைத் தேர்வு செய்யவும்.|Google से साइन इन किया है। Mom’s List पर अपना नाम चुनें।|Google ಮೂಲಕ ಲಾಗಿನ್ ಮಾಡಿದ್ದೀರಿ. ನಿಮ್ಮ ಹೆಸರನ್ನು ಆರಿಸಿ.|Googleతో సైన్ ఇన్ అయ్యారు. మీ పేరును ఎంచుకోండి.|Google വഴി സൈൻ ഇൻ ചെയ്തു. നിങ്ങളുടെ പേര് തിരഞ്ഞെടുക്കുക."));
        fullField=person(page,fullText(),t("Your name","உங்கள் பெயர்"),setupName,80);
        // Google is for authentication only; prefer deliberately entered data,
        // rather than letting Android autofill a Google name in this step.
        if(android.os.Build.VERSION.SDK_INT>=26)fullField.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO);
        aliasField=person(page,aliasText(),t("Nickname","புனைப்பெயர்"),setupAlias,36);
        fieldLabel(page,usernameText());
        setupHandleField=put(page,input("shopper_25",setupUsername),6,false);
        setupHandleField.setContentDescription(usernameText());
        setupHandleField.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);limit(setupHandleField,24);
        put(page,label(tr("Friends find you by this permanent username. Use 3–24 letters, numbers or underscores, starting with a letter.|நண்பர்கள் இந்த நிரந்தரப் பெயரில் உங்களைத் தேடலாம். ஒரு எழுத்தில் தொடங்கி 3–24 எழுத்துகள், எண்கள் அல்லது அடிக்கோடுகளைப் பயன்படுத்தவும்.|दोस्त आपको इस स्थायी यूज़रनेम से खोज सकते हैं। अक्षर से शुरू करते हुए 3–24 अक्षर, अंक या अंडरस्कोर रखें।|ಸ್ನೇಹಿತರು ಈ ಶಾಶ್ವತ ಹೆಸರಿನಿಂದ ನಿಮ್ಮನ್ನು ಹುಡುಕುತ್ತಾರೆ. ಅಕ್ಷರದಿಂದ ಪ್ರಾರಂಭಿಸಿ 3–24 ಅಕ್ಷರ, ಸಂಖ್ಯೆ ಅಥವಾ ಅಂಡರ್‌ಸ್ಕೋರ್ ಬಳಸಿ.|ఈ శాశ్వత పేరుతో స్నేహితులు మిమ్మల్ని కనుగొంటారు. అక్షరంతో మొదలై 3–24 అక్షరాలు, సంఖ్యలు లేదా అండర్‌స్కోర్ వాడండి.|ഈ സ്ഥിരനാമം ഉപയോഗിച്ച് സുഹൃത്തുക്കൾ നിങ്ങളെ കണ്ടെത്തും. അക്ഷരത്തിൽ തുടങ്ങി 3–24 അക്ഷരങ്ങൾ, അക്കങ്ങൾ അല്ലെങ്കിൽ അണ്ടർസ്കോർ ഉപയോഗിക്കുക."),13,MUTED,false),6,false);
        authMessage=put(page,label("",14,DANGER,false),10,false);authMessage.setVisibility(View.GONE);
        authMessage.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        primaryTitle=tr("Continue|தொடரவும்|आगे बढ़ें|ಮುಂದುವರಿಸಿ|కొనసాగించండి|തുടരുക");
        authPrimary=put(page,button(primaryTitle,GREEN,v->{
            if(busy)return;
            rememberSetup();
            if(setupName.isEmpty()){invalid(fullField,t("Enter your name","பெயரை உள்ளிடவும்"));return;}
            String handle=ProfileSetup.normalizeHandle(setupUsername);
            if(!ProfileSetup.validHandle(handle)){invalid(setupHandleField,"Try a name like shopper_25");return;}
            final String full=setupName,nick=setupAlias.isEmpty()?firstName(full):setupAlias;
            keyboard(getCurrentFocus());page.requestFocus();
            request(()->cloud.finishSetup(full,nick,handle),r->{
                if(r.has("existingHandle")){
                    lockSetupHandle();
                    feedback("Your existing username is @"+r.optString("existingHandle")+". Tap Continue to keep it.",false);
                    return;
                }
                hub.remember(r);
                account.edit().putString("display",nick).apply();
                setupName=setupAlias=setupUsername="";setupHandleField=null;
                finishSignIn();
            });
        }),14,false);
        authPrimary.setMinHeight(dp(52));
        doneKey(setupHandleField,()->authPrimary.performClick());
        put(page,link(tr("Sign out|வெளியேறு|लॉग आउट|ಲಾಗ್ ಔಟ್|లాగ్ అవుట్|ലോഗ് ഔട്ട്"),v->signOutPrompt()),8,false);
        lockSetupHandle();waiting(busy);page.requestFocus();
    }
    static final int LOGIN=0, REGISTER=1, RESET=2;
    int authMode;
    String lastMail="",registrationName="",registrationAlias="";
    EditText emailField,fullField,aliasField;
    TextView authMessage;
    Button authPrimary;
    String primaryTitle;
    String signinText(){return tr("Sign in|உள்நுழை|लॉग इन|ಲಾಗಿನ್|లాగిన్|ലോഗിൻ");}
    String signupText(){return tr("Create account|பதிவு செய்|खाता बनाएं|ಖಾತೆ ತೆರೆಯಿರಿ|ఖాతా సృష్టించండి|അക്കൗണ്ട് സൃഷ്ടിക്കുക");}
    String emailText(){return tr("Email|மின்னஞ்சல்|ईमेल|ಇಮೇಲ್|ఇమెయిల్|ഇമെയിൽ");}
    String passwordText(){return tr("Password|கடவுச்சொல்|पासवर्ड|ಪಾಸ್‌ವರ್ಡ್|పాస్‌వర్డ్|പാസ്‌വേഡ്");}
    String confirmText(){return tr("Confirm password|கடவுச்சொல்லை உறுதிசெய்|पासवर्ड दोहराएं|ಪಾಸ್‌ವರ್ಡ್ ಪುನರಾವರ್ತಿಸಿ|పాస్‌వర్డ్ నిర్ధారించండి|പാസ്‌വേഡ് സ്ഥിരീകരിക്കുക");}
    String fullText(){return tr("Full name|முழுப் பெயர்|पूरा नाम|ಪೂರ್ಣ ಹೆಸರು|పూర్తి పేరు|മുഴുവൻ പേര്");}
    String aliasText(){return tr("Shopping name (optional)|பட்டியல் பெயர் (விருப்பம்)|सूची का नाम (वैकल्पिक)|ಪಟ್ಟಿಯ ಹೆಸರು (ಐಚ್ಛಿಕ)|జాబితా పేరు (ఐచ్ఛికం)|ലിസ്റ്റിലെ പേര് (ഐച്ഛികം)");}
    String editText(){return tr("Edit profile|சுயவிவரத்தைத் திருத்து|प्रोफ़ाइल संपादित करें|ಪ್ರೊಫೈಲ್ ತಿದ್ದಿ|ప్రొఫైల్ మార్చు|പ്രൊഫൈൽ തിരുത്തുക");}
    String saveText(){return tr("Save|சேமி|सहेजें|ಉಳಿಸಿ|సేవ్|സംരക്ഷിക്കുക");}
    String cancelText(){return tr("Cancel|ரத்து|रद्द करें|ರದ್ದು|రద్దు|റദ്ദാക്കുക");}
    String value(EditText e){return e.getText().toString().trim();}
    String firstName(String s){return s.trim().split("\\s+",2)[0];}
    void rememberForm(){
        if(emailField!=null)lastMail=value(emailField);
        if(fullField!=null)registrationName=value(fullField);
        if(aliasField!=null)registrationAlias=value(aliasField);
    }
    void authPage(int mode){
        if(busy)return;
        rememberForm();authMode=mode;screen(0);
    }
    void feedback(String message,boolean error){
        if(authMessage==null){tip(message);return;}
        authMessage.setTextColor(error?DANGER:GREEN);authMessage.setText(message);
        authMessage.setVisibility(View.VISIBLE);
        authMessage.post(()->{if(authMessage!=null)authMessage.requestRectangleOnScreen(new Rect(0,0,authMessage.getWidth(),authMessage.getHeight()));});
    }
    void waiting(boolean on){
        if(authPrimary==null)return;
        authPrimary.setEnabled(!on);authPrimary.setAlpha(on?.65f:1f);
        authPrimary.setText(on?t("Please wait…","காத்திருக்கவும்…"):primaryTitle);
        if(on)authMessage.setVisibility(View.GONE);
    }
    boolean invalid(EditText field,String message){
        field.requestFocus();field.setError(message);return false;
    }
    @Override void fieldLabel(LinearLayout p,String title){
        if(p==page&&me.isEmpty()&&authMode==REGISTER)put(p,label(title,13,INK,true),8,false);
        else super.fieldLabel(p,title);
    }
    EditText person(LinearLayout parent,String title,String hint,String current,int max){
        fieldLabel(parent,title);
        EditText field=put(parent,input(hint,current),6,false);
        if(parent==page)field.setMinHeight(dp(48));
        field.setContentDescription(title);field.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_PERSON_NAME|InputType.TYPE_TEXT_FLAG_CAP_WORDS);
        limit(field,max);
        if(android.os.Build.VERSION.SDK_INT>=26&&title.equals(fullText()))field.setAutofillHints(View.AUTOFILL_HINT_NAME);
        return field;
    }
    EditText secret(LinearLayout parent,String title,boolean fresh){
        fieldLabel(parent,title);
        FrameLayout box=put(parent,new FrameLayout(this),6,false);
        EditText e=input(fresh?t("At least 8 characters","குறைந்தது 8 எழுத்துகள்"):t("Enter password","கடவுச்சொல்லை உள்ளிடவும்"),"");
        if(title.equals(confirmText()))e.setHint(t("Repeat your password","கடவுச்சொல்லை மீண்டும் உள்ளிடவும்"));
        if(fresh)e.setMinHeight(dp(48));
        e.setContentDescription(title);e.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_PASSWORD);
        e.setSaveEnabled(false);e.setTypeface(Typeface.DEFAULT);e.setPaddingRelative(dp(14),dp(10),dp(54),dp(10));
        if(android.os.Build.VERSION.SDK_INT>=26)e.setAutofillHints(fresh?"newPassword":View.AUTOFILL_HINT_PASSWORD);
        box.addView(e,new FrameLayout.LayoutParams(-1,-2));
        String show=t("Show password","கடவுச்சொல்லைக் காட்டு"),hide=t("Hide password","கடவுச்சொல்லை மறை");
        ImageButton toggle=iconButton("eye",show,MUTED,v->{
            boolean reveal=e.getTransformationMethod()!=null;
            int pos=e.getSelectionEnd();
            e.setTransformationMethod(reveal?null:android.text.method.PasswordTransformationMethod.getInstance());
            e.setSelection(Math.max(0,pos));
            ((ImageButton)v).setImageDrawable(symbol(reveal?"hidden":"eye",MUTED,22));v.setContentDescription(reveal?hide:show);
        });
        box.addView(toggle,new FrameLayout.LayoutParams(dp(48),dp(48),Gravity.CENTER_VERTICAL|Gravity.END));
        return e;
    }
    boolean validNewPassword(EditText pw,EditText confirm){
        if(pw.length()<8)return invalid(pw,t("Use at least 8 characters","குறைந்தது 8 எழுத்துகள் தேவை"));
        if(!pw.getText().toString().equals(confirm.getText().toString()))return invalid(confirm,t("Passwords do not match","கடவுச்சொற்கள் பொருந்தவில்லை"));
        return true;
    }
    void loginScreen(){
        boolean join=authMode==REGISTER,reset=authMode==RESET;
        LinearLayout top=put(page,line(false),0,false);
        if(join||reset)put(top,iconButton("back",signinText(),INK,v->authPage(LOGIN)),0,false);
        ImageView logo=put(top,new ImageView(this),0,false);square(logo,38);logo.setImageResource(R.drawable.momlist);
        serif(put(top,label("Mom’s List",19,INK,true),8,true));
        Button language=put(top,link(languages[lang],v->language()),2,false);
        if(!join&&!reset)withIcon(language,"language",GREEN);
        serif(put(page,label(join?signupText():reset?tr("Reset password|கடவுச்சொல் மீட்டமைப்பு|पासवर्ड रीसेट करें|ಪಾಸ್‌ವರ್ಡ್ ಮರುಹೊಂದಿಸಿ|పాస్‌వర్డ్ రీసెట్|പാസ്‌വേഡ് പുനഃസജ്ജമാക്കുക"):
            tr("Welcome back|மீண்டும் வருக|फिर से स्वागत है|ಮತ್ತೆ ಸ್ವಾಗತ|తిరిగి స్వాగతం|വീണ്ടും സ്വാഗതം"),29,INK,true),join?6:32,false));
        sub(join?t("Shared lists use your nickname or first name.","குழுவில் புனைப்பெயர் அல்லது உங்கள் முதல் பெயர் தெரியும்."):
            reset?t("Enter your email and open the reset link on this phone.","இந்த மொபைலில் மின்னஞ்சல் இணைப்பைத் திறக்கவும்."):
            tr("Sign in to your shopping lists.|உங்கள் பட்டியல்களைப் பார்க்க உள்நுழையவும்.|अपनी सूचियों में साइन इन करें।|ನಿಮ್ಮ ಪಟ್ಟಿಗೆ ಲಾಗಿನ್ ಮಾಡಿ.|మీ జాబితాలకు లాగిన్ చేయండి.|ലിസ്റ്റുകൾ കാണാൻ ലോഗിൻ ചെയ്യുക."));
        if(Cloud.KEY.isEmpty())sub(t("Sign-in is currently unavailable.","தற்போது உள்நுழைய முடியவில்லை."));
        fullField=join?person(page,fullText(),t("Your name","உங்கள் பெயர்"),registrationName,80):null;
        aliasField=join?person(page,aliasText(),t("Nickname","புனைப்பெயர்"),registrationAlias,36):null;
        fieldLabel(page,emailText());
        emailField=put(page,input("you@example.com",lastMail),6,false);emailField.setContentDescription(emailText());
        if(join)emailField.setMinHeight(dp(48));
        emailField.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS);
        if(android.os.Build.VERSION.SDK_INT>=26)emailField.setAutofillHints(View.AUTOFILL_HINT_EMAIL_ADDRESS);
        EditText pw=reset?null:secret(page,passwordText(),join);
        EditText repeat=join?secret(page,confirmText(),true):null;
        if(!join&&!reset){
            Button help=put(page,link(tr("Forgot password?|கடவுச்சொல் மறந்ததா?|पासवर्ड भूल गए?|ಪಾಸ್‌ವರ್ಡ್ ಮರೆತಿರಾ?|పాస్‌వర్డ్ మర్చిపోయారా?|പാസ്‌വേഡ് മറന്നോ?"),v->authPage(RESET)),0,false);
            help.setGravity(Gravity.END|Gravity.CENTER_VERTICAL);
        }
        authMessage=put(page,label("",14,DANGER,false),10,false);authMessage.setVisibility(View.GONE);
        authMessage.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        primaryTitle=reset?tr("Send reset link|இணைப்பை அனுப்பு|लिंक भेजें|ಲಿಂಕ್ ಕಳುಹಿಸಿ|లింక్ పంపు|ലിങ്ക് അയയ്ക്കുക"):join?signupText():signinText();
        authPrimary=put(page,button(primaryTitle,GREEN,v->{
            if(busy)return;
            rememberForm();
            if(join&&registrationName.isEmpty()){invalid(fullField,t("Enter your name","பெயரை உள்ளிடவும்"));return;}
            final String mail=lastMail;
            if(!android.util.Patterns.EMAIL_ADDRESS.matcher(mail).matches()){invalid(emailField,t("Enter a valid email","சரியான மின்னஞ்சலை உள்ளிடவும்"));return;}
            if(join&&!validNewPassword(pw,repeat))return;
            if(!reset&&pw.length()==0){invalid(pw,passwordText());return;}
            keyboard(getCurrentFocus());page.requestFocus();
            JSONObject body=Cloud.obj("email",mail);
            if(reset){
                request(()->Cloud.obj("ok",cloud.login("recover",body)),r->feedback(t("Check your email. Open the latest link here to choose a new password.","மின்னஞ்சலில் உள்ள புதிய இணைப்பை இங்கே திறக்கவும்."),false));return;
            }
            String pass=pw.getText().toString();
            String alias=registrationAlias.isEmpty()?firstName(registrationName):registrationAlias;
            JSONObject params=join?Cloud.obj("email",mail,"password",pass,"data",Cloud.obj("full_name",registrationName,"display_name",alias)):
                Cloud.obj("email",mail,"password",pass);
            request(()->Cloud.obj("ok",cloud.login(join?"signup":"token?grant_type=password",params)),r->{
                if(join&&!r.optBoolean("ok")){
                    authPage(LOGIN);
                    feedback(t("Check your email to confirm your account on this phone, then sign in.","மின்னஞ்சலில் கணக்கை உறுதி செய்து உள்நுழையவும்."),false);
                }else signed(r);
            });
        }),join?12:reset?18:2,false);
        authPrimary.setMinHeight(dp(52));
        doneKey(reset?emailField:join?repeat:pw,()->authPrimary.performClick());
        if(!reset){
            LinearLayout or=put(page,line(false),16,false);
            rule(or,0);TextView word=put(or,label(tr("or|அல்லது|या|ಅಥವಾ|లేదా|അല്ലെങ്കിൽ"),13,MUTED,false),0,false);pad(word,12,0);rule(or,0);
            Button google=action("Continue with Google",Color.WHITE,v->{
                if(busy)return;
                keyboard(getCurrentFocus());
                try{sharing=true;startActivity(new Intent(Intent.ACTION_VIEW,android.net.Uri.parse(cloud.google())));}
                catch(Exception ex){sharing=false;feedback("Unable to open browser",true);}
            });
            google.setTextColor(0xff202124);ripple(google,border(Color.WHITE,0xffc5cdca,14));withIcon(google,"google",INK);pad(google,18,10);
        }
        LinearLayout bottom=put(page,line(false),10,false);bottom.setGravity(Gravity.CENTER);
        if(!reset){
            TextView invite=put(bottom,label(join?t("Have an account?","ஏற்கனவே கணக்கு உள்ளதா?"):t("New here?","புதியவரா?"),14,MUTED,false),0,false);
            invite.setMaxWidth(dp(148));
        }
        put(bottom,link(join||reset?signinText():signupText(),v->authPage(join||reset?LOGIN:REGISTER)),5,false);
        waiting(busy);page.requestFocus();
    }
    PushDelivery.Action pendingNotificationAction;
    void dispatchNotificationAction(){
        if(!started||pendingNotificationAction==null)return;
        PushDelivery.Action action=pendingNotificationAction;pendingNotificationAction=null;
        if(TermsAcceptance.accepted(this)&&!cloud.setupPending()&&action.owner.equals(me))calls.notificationAction(action);
    }
    @Override protected void onNewIntent(Intent i){super.onNewIntent(i);incoming(i);}
    void incoming(Intent i){
        if(PushDelivery.isAction(i)){
            pendingNotificationAction=PushDelivery.claim(this,i);
            if(pendingNotificationAction!=null){showOnStart=false;dismissWelcome();dispatchNotificationAction();}
            return;
        }
        // Invitations and profile links are saved for later; notification
        // shortcuts cannot open a posting surface before acceptance.
        if(!me.isEmpty()&&!TermsAcceptance.accepted(this)
            &&(CallService.CHAT.equals(i.getAction())||CallService.OPEN.equals(i.getAction())
                ||CallService.END.equals(i.getAction())||Alerts.PREVIEW.equals(i.getAction())||Alerts.OPEN.equals(i.getAction()))){
            screen(4);return;
        }
        if(CallService.CHAT.equals(i.getAction())&&!me.isEmpty()){showOnStart=false;dismissWelcome();screen(4);return;}
        if(CallService.END.equals(i.getAction())){if(calls.busy())confirm("End your call?","Disconnect this voice call.",()->calls.end(true));return;}
        if(CallService.OPEN.equals(i.getAction())){showOnStart=false;dismissWelcome();if(calls.busy()&&!calls.hasIncoming())calls.basket();else timer.post(()->calls.check());return;}
        if(chats.people.incoming(i))return;
        if(alerts.openAlert(i))return;
        android.net.Uri u=i.getData();
        if(u!=null&&"com.vyomantra.momslist".equals(u.getScheme())&&"login".equals(u.getHost())&&"/callback".equals(u.getPath())&&me.isEmpty()){
            String code=u.getQueryParameter("code"),verifier=cloud.prefs.getString("verifier",null);
            if(code!=null&&verifier!=null)
                request(()->Cloud.obj("ok",cloud.login("token?grant_type=pkce",Cloud.obj("auth_code",code,"code_verifier",verifier))),this::signed);
            else tip("Sign-in did not complete.");
            return;
        }
        String code=InviteLinks.incoming(i);
        if(code!=null){
            showOnStart=false;dismissWelcome();
            if(inviteDialog!=null&&inviteDialog.isShowing())inviteDialog.dismiss();
            prefs.edit().putString("company.pending",code).apply();
            if(me.isEmpty())tip(t("Sign in to open your invitation.","அழைப்பைத் திறக்க உள்நுழையவும்."));
        }else if(Intent.ACTION_SEND.equals(i.getAction())||
                (u!=null&&("join".equals(u.getHost())||"momslist.vyomantratech.com".equals(u.getHost())))){
            tip(t("This invitation is incomplete. Ask for the original link.","முழு அழைப்பு இணைப்பைக் கேட்கவும்."));return;
        }
        pending();
    }
    Dialog inviteDialog;
    void pending(){
        String code=InviteLinks.valid(prefs.getString("company.pending",""));
        if(!TermsAcceptance.accepted(this)||cloud.setupPending()||code==null||(inviteDialog!=null&&inviteDialog.isShowing()))return;
        showOnStart=false;dismissWelcome();
        String user=me;
        Runnable clear=()->{
            if(code.equals(prefs.getString("company.pending","")))prefs.edit().remove("company.pending").apply();
        };
        inviteDialog=decision(
            tr("Open invitation?|அழைப்பைத் திறக்கவா?|निमंत्रण खोलें?|ಆಹ್ವಾನ ತೆರೆಯುವುದೇ?|ఆహ్వానం తెరవాలా?|ക്ഷണം തുറക്കണോ?"),
            tr("This can join a group or add a shared list to your basket. Continue only if you trust the sender.|இது உங்களைக் குழுவில் சேர்க்கலாம் அல்லது பட்டியலை உங்கள் கூடையில் சேர்க்கலாம். அனுப்பியவரை நம்பினால் தொடரவும்.|इससे आप समूह में जुड़ सकते हैं या आपकी टोकरी में सूची जुड़ सकती है। भरोसेमंद व्यक्ति का लिंक ही खोलें।|ಗುಂಪಿಗೆ ಸೇರಬಹುದು ಅಥವಾ ನಿಮ್ಮ ಬುಟ್ಟಿಗೆ ಪಟ್ಟಿ ಸೇರಬಹುದು. ಕಳುಹಿಸಿದವರನ್ನು ನಂಬಿದರೆ ಮುಂದುವರಿಯಿರಿ.|మీరు గ్రూపులో చేరవచ్చు లేదా మీ బుట్టలో జాబితా చేరవచ్చు. పంపిన వారిని నమ్మితేనే కొనసాగండి.|ഗ്രൂപ്പിൽ ചേരുകയോ നിങ്ങളുടെ കൊട്ടയിൽ ലിസ്റ്റ് ചേർക്കുകയോ ചെയ്യും. അയച്ചയാളെ വിശ്വാസമുണ്ടെങ്കിൽ മാത്രം തുടരുക."),
            cancelText(),tr("Accept|ஏற்கவும்|स्वीकारें|ಸ್ವೀಕರಿಸಿ|అంగీకరించు|സ്വീകരിക്കുക"),false,clear,d->{
                if(!me.equals(user)||!code.equals(prefs.getString("company.pending",""))){d.dismiss();return;}
                if(busy){tip(t("Please wait a moment and tap Accept again.","சிறிது நேரம் கழித்து மீண்டும் ஏற்கவும்."));return;}
                clear.run();d.dismiss();redeem(code);
            });
    }
    void confirm(String title,String message,Runnable apply){
        decision(title,message,cancelText(),getString(android.R.string.ok),false,null,d->{d.dismiss();apply.run();});
    }
    interface Choice {void select(int index);}
    void choices(String title,String[] names,int selected,Choice action){
        LinearLayout panel=line(true);Dialog d=sheet(panel);
        LinearLayout head=put(panel,line(false),0,false);
        heavy(put(head,label(title,22,INK,true),0,true));
        put(head,iconButton("close",t("Close","மூடு"),INK,v->d.dismiss()),4,false);
        for(int i=0;i<names.length;i++){
            int id=i;
            Button b=put(panel,link(names[i],v->{d.dismiss();action.select(id);}),4,false);
            b.setTextSize(16);b.setTextColor(selected==id?GREEN:INK);pad(b,10,9);
            b.setGravity(Gravity.CENTER_VERTICAL|Gravity.START);
            if(selected==id){withIcon(b,"check",GREEN);ripple(b,bg(SOFT,16));}
        }
    }
    void send(String body){
        sharing=true;
        startActivity(Intent.createChooser(new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT,body),"Share"));
    }
    void sendLink(JSONObject p){
        call(p,r->send(t("Mom’s List · Tap to open. This link works once within 48 hours.","Mom’s List · திறக்கவும். இந்த இணைப்பை 48 மணி நேரத்திற்குள் ஒருமுறை பயன்படுத்தலாம்.")+"\n"+InviteLinks.url(r.getString("code"))));
    }
    void redeem(String code){
        if(InviteLinks.valid(code)==null){tip(t("Use the original invitation link.","அசல் அழைப்பு இணைப்பைப் பயன்படுத்தவும்."));return;}
        String owner=me;
        request(()->{
            JSONObject result=cloud.rpc(Cloud.obj("action","redeem","code",code));
            // Membership has already been granted. An unavailable title must not lose a one-use invite.
            if(result.has("room")&&owner.equals(cloud.uid())){
                try{result.put("groups",Alerts.fetch(cloud));}catch(Exception ignored){}
            }
            return result;
        },this::applyRedemption);
    }
    void applyRedemption(JSONObject r)throws Exception{
        if(r.has("items")){
            selectRoom("","");

            ArrayList<Item> old=new ArrayList<>(items);
            decode(r.getString("items"));for(Item copy:items)copy.id=UUID.randomUUID().toString();items.addAll(0,old);save();tip("Added to your personal list");
            return;
        }
        String id=r.getString("room");
        JSONArray updated=r.optJSONArray("groups");
        if(updated!=null)Alerts.check(this,me,updated);
        JSONObject group=Alerts.find(account,id);
        selectRoom(id,group==null?groups():group.optString("title",groups()));
        tip(tr("Joined group|குழுவில் சேர்ந்துவிட்டீர்கள்|समूह में शामिल हुए|ಗುಂಪಿಗೆ ಸೇರಿದ್ದೀರಿ|గ్రూపులో చేరారు|ഗ്രൂപ്പിൽ ചേർന്നു"));
    }
    interface Answer{void accept(String s);}
    void prompt(String title,Answer done){
        LinearLayout panel=line(true);Dialog d=sheet(panel);
        heavy(put(panel,label(title,22,INK,true),0,false));
        EditText e=put(panel,input(title,""),12,false);
        LinearLayout actions=put(panel,line(false),16,false);
        put(actions,link(cancelText(),v->d.dismiss()),0,true);
        Button ok=put(actions,button(getString(android.R.string.ok),GREEN,v->{
            if(value(e).isEmpty()){e.setError(title);return;}
            d.dismiss();done.accept(value(e));
        }),6,true);
        doneKey(e,ok::performClick);
    }
    void selectRoom(String id,String label){
        account.edit().putString("current",id).remove("localId").putString("title."+id,label).apply();
        openAccount();Alerts.dismiss(this,id);screen(0);sync();
    }
    // Keep creation and joining out of the group list; both are available from the centre +.
    Dialog groupActions(){
        LinearLayout panel=line(true);Dialog d=sheet(panel);
        heavy(put(panel,label(groups(),23,INK,true),0,false));
        if(tab!=1)menuAction(d,panel,"groups",t("View groups","குழுக்களைப் பார்"),()->screen(1),false);
        menuAction(d,panel,"plus",tr("New group|புதிய குழு|नया समूह|ಹೊಸ ಗುಂಪು|కొత్త సమూహం|പുതിയ ഗ്രൂപ്പ്"),()->prompt("Group name",s->
            call(Cloud.obj("action","create","title",s),r->selectRoom(r.getString("room"),s))),false);
        menuAction(d,panel,"share",tr("Join with link|இணைப்பில் சேர்|लिंक से जुड़ें|ಲಿಂಕ್ ಮೂಲಕ ಸೇರಿ|లింక్‌తో చేరండి|ലിങ്ക് വഴി ചേരുക"),()->prompt("Paste a link",s->redeem(InviteLinks.shared(s,true))),false);
        put(panel,link(cancelText(),v->d.dismiss()),8,false);
        return d;
    }
    void rooms(){
        hub.shell();
        LinearLayout top=put(hub.header,line(false),0,false);
        heavy(put(top,label(groups(),34,SNOW,true),0,true));
        ImageButton more=put(top,iconButton("plus","Group actions",SNOW,v->groupActions()),4,false);
        ripple(more,bg(0x26ffffff,28));
        TextView msg=put(hub.body,label("",14,MUTED,false),0,false);
        LinearLayout list=put(hub.body,line(true),2,false);
        JSONArray saved=Hub.parse(account.getString("groups","[]"));
        groupRows(list,saved);
        msg.setText(saved.length()==0?"No groups yet. Use + to create or join a group.":"Showing saved groups");
        msg.setVisibility(saved.length()==0||busy||cloud.prefs.getString("access","").isEmpty()?View.VISIBLE:View.GONE);
        if(busy||cloud.prefs.getString("access","").isEmpty())return;
        call(Cloud.obj("action","groups"),r->{
            JSONArray groups=r.getJSONArray("groups");
            Alerts.check(this,me,groups);
            if(tab!=1||!list.isAttachedToWindow())return;
            groupRows(list,groups);
            msg.setText("No groups yet. Use + to create or join a group.");
            msg.setVisibility(groups.length()==0?View.VISIBLE:View.GONE);
        });
    }
    void groupRows(LinearLayout list,JSONArray groups){
        list.removeAllViews();
        for(int i=0;i<groups.length();i++){
            JSONObject group=groups.optJSONObject(i);if(group==null)continue;
            String id=group.optString("room"),name=group.optString("title");
            if(id.isEmpty())continue;
            LinearLayout row=hub.entry(list,name,"Shared shopping list",null,()->selectRoom(id,name));
            put(row,iconButton("more","Group info for "+name,GREEN,v->chats.info.group(Cloud.obj("id",id,"group",true,"title",name))),3,false);
        }
    }
    final android.os.Handler timer=new android.os.Handler(android.os.Looper.getMainLooper());
    final Runnable tick=new Runnable(){public void run(){
        if(started){
            if(setupHandleField!=null&&!me.isEmpty()&&!cloud.setupPending()){
                // A save that completed during rotation belongs to this same
                // account; reopen its normal UI rather than a stale setup form.
                setupHandleField=null;openAccount();finishSignIn();
            }
            if(TermsAcceptance.accepted(MainActivity.this)&&!cloud.setupPending()){sync();alerts.refreshAlerts();}
            if(TermsAcceptance.accepted(MainActivity.this)&&!cloud.setupPending()){
                if(!calls.connectingOrActive())calls.check();
                if(!events.connected()&&tab==4&&chats.thread.isEmpty()&&!chats.people.handle().isEmpty()&&hub.query!=null)hub.refresh();
                if(!chats.thread.isEmpty())chats.refresh();
            }
            timer.postDelayed(this,9000);
        }
    }};
    void sync(){
        if(!started||!TermsAcceptance.accepted(this)||room.isEmpty()||loading||tab!=0||busy)return;
        String id=room,user=me,k=key(),snapshot=account.getString(key(),"[]");
        long rev=account.getLong("rev."+room,-1);
        boolean dirty=account.getBoolean("dirty."+id,false);
        loading=true;
        Cloud.IO.execute(()->{
            try{
                JSONObject p=Cloud.obj("action",dirty?"save":"read","room",id,"rev",rev);
                if(dirty)p.put("items",new JSONArray(snapshot));
                JSONObject r=cloud.rpc(p);
                runOnUiThread(()->applySync(user,id,rev,dirty,snapshot,r));
            }catch(Exception ex){runOnUiThread(()->{
                loading=false;if(status!=null&&room.equals(id)){
                    String why=ex.getMessage();
                    status.setText(why!=null&&why.startsWith("Original photo not uploaded")?"Original photo waiting for upload · tap to retry":"Not synced · tap to retry");
                }
            });}
        });
    }
    void applySync(String user,String id,long rev,boolean dirty,String snapshot,JSONObject r){
        loading=false;if(pendingSync){pendingSync=false;timer.post(()->sync());}
        if(isDestroyed()||!me.equals(user)||!cloud.uid().equals(user))return;
        String k="items."+id;
        long updated=r.optLong("rev",-1);
        if(updated<0||updated<account.getLong("rev."+id,-1))return;
        boolean conflict=r.optBoolean("conflict"),saved=dirty&&!conflict;
        boolean active=room.equals(id)&&tab==0;
        String groupTitle=account.getString("title."+id,groups());
        // Notify before replacing the local snapshot. Later polls of this revision are silent.
        if(r.has("items")||saved){
            String detail=active&&!dirty&&rev>=0&&updated==rev+1&&snapshot.equals(account.getString(k,"[]"))
                ?Alerts.addition(this,r.optJSONArray("items"),items.size()):null;
            Alerts.observe(this,user,account,id,groupTitle,updated,saved||r.optBoolean("mine"),rev,detail);
        }
        if(saved){
            account.edit().putLong("rev."+id,updated).putString("base."+id,snapshot)
                .putBoolean("dirty."+id,!snapshot.equals(account.getString(k,"[]"))).apply();
        }
        if(!active)return;
        if(conflict){
            String remote=r.optString("items","[]");
            String merged=BasketMerge.merge(account.getString("base."+id,null),encode(),remote);
            if(merged!=null){
                decode(merged);
                account.edit().putString("base."+id,remote).putLong("rev."+id,updated)
                    .putString(k,merged).putBoolean("dirty."+id,true).apply();
                render();sync();return;
            }
            archive("Unsynced copy · "+title,encode());
            tip("Another member edited this list. Your version is in History. Restore the items you want.");
        }
        if(r.has("items")&&(!dirty||conflict)){
            if(!dirty&&account.getBoolean("dirty."+id,false)){sync();return;}
            if(!dirty&&rev>=0&&!r.optBoolean("mine")&&!account.getBoolean("alerts",false))tip("Shopping list updated");
            decode(r.optString("items","[]"));
            account.edit().putLong("rev."+id,updated).putBoolean("dirty."+id,false).putString("base."+id,encode()).putString(k,encode()).apply();
            render();
        }
        boolean pending=account.getBoolean("dirty."+id,false);
        if(status!=null)status.setText(pending?"Saving changes…":"Synced · "+title);
        if(saved&&pending)sync();
    }
    void archive(String label,String data){
        String key="trip."+System.currentTimeMillis();
        account.edit().putString(key,Cloud.obj("name",label,"items",data).toString()).apply();
    }
    void past(){
        heading(history());sub("Saved on this phone · tap a trip to copy it into your personal list.");
        ArrayList<String> keys=new ArrayList<>(account.getAll().keySet());Collections.sort(keys,Collections.reverseOrder());
        for(String k:keys)if(k.startsWith("trip.")){
            try{
                JSONObject trip=new JSONObject(account.getString(k,"{}"));
                String data=trip.getString("items");
                String date=java.text.DateFormat.getDateTimeInstance(2,3).format(new Date(Long.parseLong(k.substring(5))));
                LinearLayout row=put(page,line(false),12,false);
                put(row,button(trip.getString("name")+" · "+new JSONArray(data).length()+"\n"+date,WHITE,v->confirm("Reuse this trip?", "Add a copy to your personal list?",()->{
                    selectRoom("","");ArrayList<Item> old=new ArrayList<>(items);decode(data);
                    for(Item it:items)it.picked=false;
                    for(Item copy:items)copy.id=UUID.randomUUID().toString();items.addAll(0,old);save();
                })),0,true);
                put(row,button("Delete",SOFT,v->confirm("Delete history?",date,()->{account.edit().remove(k).apply();screen(2);})),5,false);
            }catch(Exception ignored){}
        }
    }
    void changePassword(){
        LinearLayout p=line(true);
        serif(put(p,label(t("Change password","கடவுச்சொல்லை மாற்று"),23,INK,true),0,false));
        EditText pw=secret(p,t("New password","புதிய கடவுச்சொல்"),true);
        EditText repeat=secret(p,confirmText(),true);
        LinearLayout actions=put(p,line(false),16,false);
        Dialog d=sheet(p);
        put(actions,link(cancelText(),v->d.dismiss()),0,true);
        Button save=put(actions,button(saveText(),GREEN,v->{
            if(!validNewPassword(pw,repeat))return;
            String pass=pw.getText().toString();keyboard(d.getCurrentFocus());
            request(()->cloud.updateUser(Cloud.obj("password",pass)),r->{d.dismiss();tip("Password updated");});
        }),6,true);
        doneKey(repeat,save::performClick);
    }
    void language(){
        choices(tr("Language|மொழி|भाषा|ಭಾಷೆ|భాష|ഭാഷ"),languages,lang,i->{
            if(i==lang)return;
            lang=i;ta=lang==1;prefs.edit().putInt("language",i).apply();
            if(me.isEmpty())rememberForm();
            screen(tab);
        });
    }
    String fullName(){return cloud.prefs.getString("fullName","").trim();}
    String shoppingName(){
        String nick=cloud.prefs.getString("shoppingName","").trim();
        if(nick.isEmpty())nick=account.getString("display","").trim();
        return nick.isEmpty()?firstName(fullName()):nick;
    }
    String author(){String n=shoppingName();return n.isEmpty()?t("Shopper","வாங்குபவர்"):n;}
    void editProfile(){
        LinearLayout p=line(true);
        serif(put(p,label(editText(),23,INK,true),0,false));
        put(p,label(cloud.prefs.getString("email",""),14,MUTED,false),5,false);
        EditText full=person(p,fullText(),t("Your name","உங்கள் பெயர்"),fullName(),80);
        EditText alias=person(p,aliasText(),t("Nickname","புனைப்பெயர்"),shoppingName(),36);
        put(p,label(t("Your shopping name appears on new items and notes. Leave it blank to use your first name.","புதிய பொருட்களிலும் குறிப்புகளிலும் இந்த பெயர் தெரியும். காலியாக விட்டால் முதல் பெயர் தெரியும்."),13,MUTED,false),8,false);
        LinearLayout actions=put(p,line(false),16,false);
        Dialog d=sheet(p);
        put(actions,link(cancelText(),v->d.dismiss()),0,true);
        Button save=put(actions,button(saveText(),GREEN,v->{
            String real=value(full);
            if(real.isEmpty()){invalid(full,t("Enter your name","பெயரை உள்ளிடவும்"));return;}
            final String nick=value(alias).isEmpty()?firstName(real):value(alias);
            keyboard(d.getCurrentFocus());
            request(()->cloud.updateUser(Cloud.obj("data",Cloud.obj("full_name",real,"display_name",nick))),r->{
                account.edit().putString("display",nick).apply();d.dismiss();
                if(tab==3)screen(3);tip(t("Profile saved","சுயவிவரம் சேமிக்கப்பட்டது"));
            });
        }),6,true);doneKey(alias,save::performClick);
    }
    void photoMenu(){
        String data=account.getString("photo","");
        if(data.isEmpty()){pick(true);return;}
        choices(t("Profile picture","சுயவிவரப் படம்"),
            new String[]{t("View picture","படத்தைப் பார்"),t("Change picture","படத்தை மாற்று"),t("Remove picture","படத்தை நீக்கு")},-1,i->{
                if(i==0)preview(data);
                else if(i==1)pick(true);
                else confirm("Remove profile picture?","Your account will show initials instead.",()->setProfile(""));
            });
    }
    void setting(LinearLayout parent,String icon,String text,String detail,Boolean on,View.OnClickListener click){
        if(parent.getChildCount()>0)rule(parent,0);
        LinearLayout row=put(parent,line(false),0,false);pad(row,14,5);row.setMinimumHeight(dp(56));
        ripple(row,bg(Color.TRANSPARENT,14));row.setOnClickListener(click);
        TextView main=put(row,label(text,15,INK,false),0,true);withIcon(main,icon,GREEN);
        if(on==null){
            TextView info=put(row,label(detail,14,MUTED,false),4,false);
            info.setCompoundDrawables(null,null,symbol("next",MUTED,17),null);info.setCompoundDrawablePadding(dp(4));
        }else{
            Switch sw=put(row,themedSwitch(),4,false);sw.setChecked(on);sw.setClickable(false);sw.setFocusable(false);
            sw.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            row.setContentDescription(text);
            if(android.os.Build.VERSION.SDK_INT>=30)row.setStateDescription(on?"On":"Off");
            row.setAccessibilityDelegate(new View.AccessibilityDelegate(){
                @Override public void onInitializeAccessibilityNodeInfo(View v,android.view.accessibility.AccessibilityNodeInfo info){
                    super.onInitializeAccessibilityNodeInfo(v,info);
                    info.setClassName(Switch.class.getName());info.setCheckable(true);info.setChecked(on);
                }
            });
        }
    }
    Switch themedSwitch(){
        Switch sw=new Switch(this);
        sw.setShowText(false);
        int[][] states={{android.R.attr.state_checked},{}};
        sw.setThumbTintList(new android.content.res.ColorStateList(states,new int[]{GREEN,MUTED}));
        sw.setTrackTintList(new android.content.res.ColorStateList(states,new int[]{SOFT,EDGE}));
        sw.setTextColor(INK);sw.setMinHeight(dp(48));
        return sw;
    }
    Button themePreview;
    String themeName(){return berry?t("Berry","பெர்ரி"):t("Green / Mint","பச்சை / புதினா");}
    void themeCarousel(LinearLayout parent){
        if(parent.getChildCount()>0)rule(parent,0);
        LinearLayout group=put(parent,line(true),0,false);pad(group,12,9);
        TextView heading=put(group,label(tr("Theme|நிறத் தீம்|थीम|ಥೀಮ್|థీమ్|തീം"),13,MUTED,true),0,false);
        if(android.os.Build.VERSION.SDK_INT>=28)heading.setAccessibilityHeading(true);
        LinearLayout carousel=put(group,line(false),6,false);
        ImageButton previous=put(carousel,iconButton("previous",tr("Previous theme|முந்தைய தீம்|पिछली थीम|ಹಿಂದಿನ ಥೀಮ್|మునుపటి థీమ్|മുമ്പത്തെ തീം"),INK,v->cycleTheme(-1)),0,false);
        square(previous,48);ripple(previous,bg(WASH,17));
        themePreview=put(carousel,button(themeName(),WASH,v->cycleTheme(1)),4,true);
        themePreview.setTextColor(INK);themePreview.setTextSize(15);themePreview.setMinHeight(dp(48));
        themePreview.setGravity(Gravity.CENTER);
        android.graphics.drawable.Drawable swatches=new android.graphics.drawable.Drawable(){
            final Paint pen=new Paint(Paint.ANTI_ALIAS_FLAG);
            @Override public void draw(Canvas c){
                Rect r=getBounds();float size=r.height(),radius=size*.43f;
                int[] colors={BANNER,ACCENT,SUN};
                for(int i=0;i<colors.length;i++){
                    float x=r.left+radius+i*(r.width()-2*radius)/2f;
                    pen.setColor(EDGE);c.drawCircle(x,r.exactCenterY(),radius,pen);
                    pen.setColor(colors[i]);c.drawCircle(x,r.exactCenterY(),radius-dp(1),pen);
                }
            }
            @Override public void setAlpha(int alpha){}
            @Override public void setColorFilter(ColorFilter filter){}
            @Override public int getOpacity(){return android.graphics.PixelFormat.TRANSLUCENT;}
        };
        swatches.setBounds(0,0,dp(42),dp(18));
        themePreview.setCompoundDrawablesRelative(swatches,null,null,null);
        themePreview.setCompoundDrawablePadding(dp(6));
        themePreview.setContentDescription(themeName());
        if(android.os.Build.VERSION.SDK_INT>=30)themePreview.setStateDescription(tr("Current theme, tap to change|தற்போதைய தீம், மாற்ற தட்டவும்|वर्तमान थीम, बदलने के लिए टैप करें|ಪ್ರಸ್ತುತ ಥೀಮ್, ಬದಲಿಸಲು ಟ್ಯಾಪ್ ಮಾಡಿ|ప్రస్తుత థీమ్, మార్చడానికి నొక్కండి|നിലവിലെ തീം, മാറ്റാൻ ടാപ്പുചെയ്യുക"));
        ImageButton following=put(carousel,iconButton("next",tr("Next theme|அடுத்த தீம்|अगली थीम|ಮುಂದಿನ ಥೀಮ್|తదుపరి థీమ్|അടുത്ത തീം"),INK,v->cycleTheme(1)),4,false);
        square(following,48);ripple(following,bg(WASH,17));
        put(group,label(tr("Light and dark follow your device.|ஒளி மற்றும் இருள் சாதன அமைப்பைப் பின்பற்றும்.|लाइट और डार्क डिवाइस के अनुसार बदलते हैं।|ಲೈಟ್ ಮತ್ತು ಡಾರ್ಕ್ ಸಾಧನದ ಸೆಟ್ಟಿಂಗ್ ಅನುಸರಿಸುತ್ತವೆ.|లైట్ మరియు డార్క్ పరికరాన్ని అనుసరిస్తాయి.|ലൈറ്റ്, ഡാർക്ക് ഉപകരണത്തിന്റെ ക്രമീകരണം പിന്തുടരും."),12,MUTED,false),6,false);
    }
    void cycleTheme(int direction){
        if(busy){tip("Please wait for the previous request.");return;}
        // With two palettes either arrow wraps to the other. Persist only the
        // palette, never light/dark. Update in place so ongoing calls survive.
        boolean selected=!berry;
        prefs.edit().putBoolean("berry",selected).apply();
        int offset=scroll.getScrollY();
        palette();brand(selected);
        getWindow().setNavigationBarColor(PAPER);
        nav.removeAllViews();
        screen(3);
        scroll.post(()->{if(tab==3)scroll.scrollTo(0,offset);});
        if(themePreview!=null){
            enterPage(themePreview,direction);
            themePreview.announceForAccessibility(themeName());
        }
    }
    int expandedProfileSection;
    LinearLayout profileSection(LinearLayout panel,int id,String icon,String title,String summary){
        LinearLayout group=card(panel,10,0);
        LinearLayout row=put(group,line(false),0,false);pad(row,14,8);
        row.setMinimumHeight(dp(58));ripple(row,bg(Color.TRANSPARENT,14));
        LinearLayout text=put(row,line(true),0,true);
        withIcon(put(text,label(title,16,INK,true),0,false),icon,GREEN);
        put(text,label(summary,12,MUTED,false),3,false);
        boolean expanded=expandedProfileSection==id;
        ImageView chevron=put(row,new ImageView(this),4,false);square(chevron,22);
        chevron.setImageDrawable(symbol("next",MUTED,18));chevron.setRotation(expanded?90:0);
        row.setContentDescription(title);
        if(android.os.Build.VERSION.SDK_INT>=30)row.setStateDescription(expanded?"Expanded":"Collapsed");
        row.setOnClickListener(v->{
            expandedProfileSection=expanded?0:id;
            int offset=scroll.getScrollY();screen(3);
            scroll.post(()->{if(tab==3)scroll.scrollTo(0,offset);});
        });
        if(!expanded)return null;
        rule(group,0);
        LinearLayout content=put(group,line(true),0,false);
        return content;
    }
    void settings(){
        hub.profile();LinearLayout panel=hub.body;
        LinearLayout optionsBox=card(panel,0,0);
        setting(optionsBox,"edit",editText(),"",null,v->editProfile());
        setting(optionsBox,"language",tr("Language|மொழி|भाषा|ಭಾಷೆ|భాష|ഭാഷ"),languages[lang],null,v->language());
        themeCarousel(optionsBox);
        LinearLayout notification=profileSection(panel,1,"bell",t("Notifications","அறிவிப்புகள்"),
            t("Group, message and call alerts","குழு, செய்தி மற்றும் அழைப்பு அறிவிப்புகள்"));
        if(notification!=null)alerts.notificationOptions(notification);
        LinearLayout privacy=profileSection(panel,2,"lock",t("Privacy and contacts","தனியுரிமை மற்றும் தொடர்புகள்"),
            t("Photo visibility, discovery and blocked contacts","படம், தொடர்புத் தேடல் மற்றும் தடுக்கப்பட்ட தொடர்புகள்"));
        if(privacy!=null)hub.privacy(privacy);
        LinearLayout accountBox=profileSection(panel,3,"profile",tr("Account|கணக்கு|खाता|ಖಾತೆ|ఖాతా|അക്കൗണ്ട്"),
            t("Password, terms and account management","கடவுச்சொல், விதிமுறைகள் மற்றும் கணக்கு"));
        if(accountBox!=null){
            TextView email=put(accountBox,label(cloud.prefs.getString("email",""),14,MUTED,false),0,false);pad(email,14,9);
            setting(accountBox,"lock",tr("Change password|கடவுச்சொல்லை மாற்று|पासवर्ड बदलें|ಪಾಸ್‌ವರ್ಡ್ ಬದಲಿಸಿ|పాస్‌వర్డ్ మార్చు|പാസ്‌വേഡ് മാറ്റുക"),"",null,v->changePassword());
            TermsAcceptance.addLink(this,accountBox);
            AccountDeletion.add(this,accountBox);
            Button logout=put(accountBox,button(tr("Sign out|வெளியேறு|लॉग आउट|ಲಾಗ್ ಔಟ್|లాగ్ అవుట్|ലോഗ് ഔട്ട്"),Color.TRANSPARENT,v->signOutPrompt()),8,false);logout.setTextColor(DANGER);
        }
        centered(panel,"momlist  ·  Vyomantra Technologies",12,MUTED,false,12);
    }
    void signOutPrompt(){
        confirm("Sign out?","Local lists stay on this phone for next sign-in.",()->{
            if(busy||loading){tip("Please wait for sync to finish.");return;}
            if(calls.busy()){tip("End the call before signing out.");return;}
            events.stop();calls.end(false);chats.leave();chats.directory=new JSONObject();pendingMic=null;
            Alerts.stop(this);alerts.permissionOwner="";
            String token=cloud.prefs.getString("access","");
            PushRegistration.remove(this,cloud,token);pendingNotificationAction=null;
            cloud.prefs.edit().clear().apply();
            Cloud.IO.execute(()->{try{cloud.request("/auth/v1/logout?scope=local",new JSONObject(),token);}catch(Exception ignored){}});
            expandedProfileSection=0;authMode=LOGIN;lastMail=registrationName=registrationAlias="";
            setupName=setupAlias=setupUsername="";setupHandleField=null;
            openAccount();screen(0);
        });
    }
    final AlertOptions alerts=new AlertOptions(this);
    @Override public void onRequestPermissionsResult(int code,String[] p,int[] g){
        super.onRequestPermissionsResult(code,p,g);
        if(code==214){
            Runnable action=pendingMic;pendingMic=null;
            if(action!=null&&!me.isEmpty()&&g.length>0&&g[0]==0)action.run();
            else{calls.denied();tip("Microphone permission is needed for voice.");}
            return;
        }
        alerts.permissionResult(code,g);
    }
    void loadProfile(){
        String id=me;
        Cloud.IO.execute(()->{try{
            JSONObject response=cloud.rpc(Cloud.obj("action","profile"));
            runOnUiThread(()->{if(me.equals(id)&&!isDestroyed()){
                account.edit().putString("photo",response.optString("photo","")).apply();
                if(tab==3)screen(3);
            }});
        }catch(Exception ignored){}});
    }
    void setProfile(String data){
        call(Cloud.obj("action","profile","photo",data),r->{account.edit().putString("photo",data).apply();if(tab==3)screen(3);});
    }
    void pick(boolean avatar){
        sharing=true;
        try{startActivityForResult(new Intent(Intent.ACTION_GET_CONTENT).setType("image/*").addCategory(Intent.CATEGORY_OPENABLE),avatar?71:72);}
        catch(ActivityNotFoundException e){tip("Photo picker unavailable");}
    }
    @Override protected void onActivityResult(int code,int result,Intent data){
        super.onActivityResult(code,result,data);
        if(result!=RESULT_OK||data==null||!TermsAcceptance.accepted(this))return;
        if(code==People.PHONE||code==People.EMAIL||code==People.SCAN){chats.people.result(code,data);return;}
        if(data.getData()==null)return;
        android.net.Uri uri=data.getData();String who=me,sourceRoom=room;Dialog original=composer;
        if(!"content".equals(uri.getScheme()))return;
        if(code==72||code==73){
            Cloud.IO.execute(()->{
                try{
                    String payload=PhotoAssets.importOriginal(this,who,uri,code==72?PhotoAssets.INLINE_NOTE_BYTES:PhotoAssets.INLINE_CHAT_BYTES);
                    runOnUiThread(()->{
                        if(isDestroyed()||!who.equals(me))return;
                        if(code==73)chats.photo(payload);
                        else if(original==composer&&original!=null&&room.equals(sourceRoom)){draftPhoto=payload;showAttachment();}
                    });
                }catch(Exception e){runOnUiThread(()->{
                    if(!isDestroyed()&&who.equals(me))tip(e instanceof java.io.IOException?e.getMessage():"Could not keep this original photo.");
                });}
            });
            return;
        }
        if(code!=71)return;
        // Avatars remain small UI thumbnails. Posted photos are never recompressed.
        Cloud.IO.execute(()->{
            try{
                BitmapFactory.Options o=new BitmapFactory.Options();o.inJustDecodeBounds=true;
                try(java.io.InputStream in=getContentResolver().openInputStream(uri)){BitmapFactory.decodeStream(in,null,o);}
                int size=code==71?640:1600;
                if(o.outWidth<=0||o.outHeight<=0)throw new java.io.IOException();
                o.inJustDecodeBounds=false;o.inSampleSize=1;
                while(Math.max(o.outWidth,o.outHeight)/o.inSampleSize>size*1.5)o.inSampleSize*=2;
                Bitmap pic;
                try(java.io.InputStream in=getContentResolver().openInputStream(uri)){pic=BitmapFactory.decodeStream(in,null,o);}
                if(pic==null)throw new java.io.IOException();
                if(android.os.Build.VERSION.SDK_INT>=24){
                    try(java.io.InputStream in=getContentResolver().openInputStream(uri)){
                        android.media.ExifInterface exif=new android.media.ExifInterface(in);
                        int orientation=exif.getAttributeInt(android.media.ExifInterface.TAG_ORIENTATION,1);
                        Matrix transform=new Matrix();
                        if(orientation==6||orientation==5)transform.setRotate(90);
                        if(orientation==8||orientation==7)transform.setRotate(-90);
                        if(orientation==3||orientation==4)transform.setRotate(180);
                        if(orientation==2||orientation==4||orientation==5||orientation==7)transform.postScale(-1,1);
                        Bitmap rotated=Bitmap.createBitmap(pic,0,0,pic.getWidth(),pic.getHeight(),transform,true);
                        if(rotated!=pic){pic.recycle();pic=rotated;}
                    }catch(java.io.IOException ignored){}
                }
                int budget=code==73?134000:110000;
                java.io.ByteArrayOutputStream out=new java.io.ByteArrayOutputStream();
                for(;;){
                    int edge=Math.max(pic.getWidth(),pic.getHeight());
                    if(edge>size){
                        Bitmap scaled=Bitmap.createScaledBitmap(pic,Math.max(1,pic.getWidth()*size/edge),Math.max(1,pic.getHeight()*size/edge),true);
                        if(pic!=scaled)pic.recycle();pic=scaled;
                    }
                    for(int quality:new int[]{90,82,74,66}){
                        out.reset();if(!pic.compress(Bitmap.CompressFormat.JPEG,quality,out))throw new java.io.IOException();
                        if(out.size()<=budget)break;
                    }
                    if(out.size()<=budget||size<=400)break;
                    size=size*4/5;
                }
                pic.recycle();
                if(out.size()>budget)throw new java.io.IOException();
                String payload=android.util.Base64.encodeToString(out.toByteArray(),android.util.Base64.NO_WRAP);
                runOnUiThread(()->{if(isDestroyed()||!who.equals(me))return;
                    setProfile(payload);
                });
            }catch(Exception e){runOnUiThread(()->tip("Choose a smaller JPEG or PNG photo."));}
        });
    }
    Bitmap readPicture(String data,int target){
        if(data==null||data.isEmpty()||data.length()>180000||PhotoAssets.reference(data))return null;
        try{
            byte[] b=android.util.Base64.decode(data,0);
            BitmapFactory.Options o=new BitmapFactory.Options();o.inJustDecodeBounds=true;
            BitmapFactory.decodeByteArray(b,0,b.length,o);
            if(o.outWidth<=0||o.outHeight<=0)return null;
            o.inJustDecodeBounds=false;o.inSampleSize=PhotoAssets.sample(o.outWidth,o.outHeight,target,2000000);
            return BitmapFactory.decodeByteArray(b,0,b.length,o);
        }catch(IllegalArgumentException ex){return null;}
    }
    void preview(String data){
        String owner=me;
        Cloud.IO.execute(()->{
            java.io.File original=null;
            boolean temporary=!PhotoAssets.reference(data);
            try{
                if(!temporary)original=PhotoAssets.obtain(this,cloud,owner,data);
                else{
                    if(data==null||data.length()>180000)throw new java.io.IOException("Photo unavailable");
                    original=java.io.File.createTempFile("photo-preview-",".img",getCacheDir());
                    try(java.io.OutputStream out=new java.io.FileOutputStream(original)){
                        out.write(android.util.Base64.decode(data,0));
                    }
                }
                OriginalPhotoView.Source source=new OriginalPhotoView.Source(original);
                java.io.File file=original;
                runOnUiThread(()->{
                    if(isDestroyed()||!owner.equals(me)){source.release();if(temporary)file.delete();return;}
                    showOriginal(source,temporary);
                });
            }catch(Exception e){
                if(temporary&&original!=null)original.delete();
                runOnUiThread(()->{if(!isDestroyed()&&owner.equals(me))tip(e.getMessage()==null?"Photo unavailable":e.getMessage());});
            }
        });
    }
    void showOriginal(OriginalPhotoView.Source source,boolean temporary){
        Dialog d=new Dialog(this,android.R.style.Theme_Material_NoActionBar_Fullscreen);
        FrameLayout container=new FrameLayout(this);
        OriginalPhotoView image=new OriginalPhotoView(this,source);
        container.setBackgroundColor(Color.BLACK);container.addView(image,new FrameLayout.LayoutParams(-1,-1));
        ImageButton close=iconButton("close",t("Close","மூடு"),Color.WHITE,v->d.dismiss());
        ripple(close,bg(0x99212121,24));container.addView(close,new FrameLayout.LayoutParams(dp(48),dp(48),Gravity.TOP|Gravity.END));
        d.setContentView(container);d.setOnDismissListener(dialog->{if(temporary)source.file.delete();});d.show();
        container.setOnApplyWindowInsetsListener((v,insets)->{
            FrameLayout.LayoutParams lp=(FrameLayout.LayoutParams)close.getLayoutParams();
            lp.topMargin=insets.getSystemWindowInsetTop()+dp(8);lp.rightMargin=dp(10)+insets.getSystemWindowInsetRight();
            close.setLayoutParams(lp);return insets;
        });container.requestApplyInsets();
    }
    void thumbnail(LinearLayout parent,String data,int size){
        boolean original=PhotoAssets.reference(data);
        Bitmap pic=original?null:readPicture(data,Math.min(512,dp(size)*2));
        if(!original&&pic==null){put(parent,label(t("Photo unavailable","படம் கிடைக்கவில்லை"),13,MUTED,false),6,false);return;}
        ImageView image=put(parent,new ImageView(this),0,false);square(image,size);
        image.setScaleType(ImageView.ScaleType.CENTER_CROP);
        if(pic!=null)image.setImageBitmap(pic);else image.setImageDrawable(symbol("photo",MUTED,32));
        image.setBackground(bg(WASH,14));image.setClipToOutline(true);
        image.setContentDescription(t("View photo","படத்தைப் பார்"));image.setOnClickListener(v->preview(data));
        if(original){
            String owner=me;int target=Math.min(512,dp(size)*2);
            java.io.File cached=PhotoAssets.cached(this,owner,data);
            if(cached!=null)OriginalPhotoView.MEDIA.execute(()->decodeThumbnail(image,cached,target,owner));
            else Cloud.IO.execute(()->{
                try{
                    if(!owner.equals(cloud.uid()))return;
                    // Refresh authentication in the regular serialized API queue, then
                    // transfer the image on a separate bounded pool so chat/sync stay responsive.
                    String token=cloud.access();
                    PhotoAssets.TRANSFER.execute(()->{
                        try{
                            java.io.File f=PhotoAssets.obtain(this,cloud,owner,data,token);
                            OriginalPhotoView.MEDIA.execute(()->decodeThumbnail(image,f,target,owner));
                        }catch(Exception ignored){}
                    });
                }catch(Exception ignored){}
            });
        }
    }
    void decodeThumbnail(ImageView image,java.io.File file,int target,String owner){
        try{
            Bitmap thumb=PhotoAssets.decodeFile(file,target,262144);
            runOnUiThread(()->{
                if(isDestroyed()||!owner.equals(me)||image.getParent()==null){if(thumb!=null)thumb.recycle();return;}
                if(thumb!=null)image.setImageBitmap(thumb);
            });
        }catch(Exception ignored){}
    }
    Dialog composer;
    EditText noteField;
    String draft="";
    LinearLayout attachment;
    Button attachButton;
    void showAttachment(){
        if(composer==null||!composer.isShowing())return;
        attachment.removeAllViews();
        boolean empty=draftPhoto.isEmpty();
        attachButton.setText(empty?tr("Attach photo|படம் இணை|फ़ोटो लगाएं|ಚಿತ್ರ ಸೇರಿಸಿ|ఫోటో జోడించు|ചിത്രം ചേർക്കുക"):t("Replace photo","படத்தை மாற்று"));
        attachment.setVisibility(empty?View.GONE:View.VISIBLE);
        if(!empty){
            thumbnail(attachment,draftPhoto,96);
            put(attachment,link(t("Remove photo","படத்தை நீக்கு"),v->{draftPhoto="";showAttachment();}),10,true).setTextColor(DANGER);
        }
    }
    boolean groupReady(){
        if(room.isEmpty()||account.getLong("rev."+room,-1)!=-1)return true;
        tip("Wait for this group to load first.");sync();return false;
    }
    void commentDialog(){
        if(!groupReady()||composer!=null)return;
        LinearLayout p=line(true);
        serif(put(p,label(addNote(),22,INK,true),0,false));
        put(p,label((listTitle())+"  ·  "+author(),13,MUTED,false),4,false);
        noteField=put(p,input(t("What should the shopper know?","வாங்குபவருக்கு ஒரு குறிப்பு"),draft),15,false);
        noteField.setSingleLine(false);
        noteField.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_FLAG_CAP_SENTENCES|InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        noteField.setMinLines(3);noteField.setMaxLines(6);noteField.setGravity(Gravity.TOP|Gravity.START);
        attachment=put(p,line(false),10,false);
        attachButton=put(p,link("",v->{keyboard(noteField);pick(false);}),4,false);
        withIcon(attachButton,"photo",GREEN);
        LinearLayout actions=put(p,line(false),12,false);
        composer=sheet(p);
        composer.setOnDismissListener(d->{composer=null;noteField=null;draft="";draftPhoto="";attachment=null;attachButton=null;});
        put(actions,link(cancelText(),v->composer.dismiss()),0,true);
        put(actions,button(tr("Post|பதிவிடு|भेजें|ಹಂಚಿ|పంపు|പോസ്റ്റ്"),GREEN,v->{
            String note=value(noteField);
            if(note.isEmpty()&&draftPhoto.isEmpty()){invalid(noteField,t("Enter a note or attach a photo","குறிப்பு அல்லது படத்தைச் சேர்க்கவும்"));return;}
            if(!groupReady())return;
            Item it=new Item(note,"","note",false);it.by=author();it.photo=draftPhoto;it.time=System.currentTimeMillis();
            items.add(it);
            if(save()){composer.dismiss();scroll.scrollTo(0,0);}
        }),6,true);
        showAttachment();
    }
    void noteCard(Item it){
        LinearLayout card=card(rows,9,12);
        LinearLayout head=put(card,line(false),0,false);
        LinearLayout info=put(head,line(true),0,true);
        put(info,label(it.by.isEmpty()?t("Note","குறிப்பு"):it.by,14,GREEN,true),0,false);
        if(it.time>0){
            long now=System.currentTimeMillis();
            String when=now-it.time<60000?t("Just now","இப்போது"):android.text.format.DateUtils.getRelativeTimeSpanString(it.time,now,60000).toString();
            put(info,label(when,12,MUTED,false),2,false);
        }
        put(head,iconButton("trash",t("Remove note","குறிப்பை நீக்கு"),MUTED,v->confirm(t("Remove note?","குறிப்பை நீக்கவா?"),
            room.isEmpty()?t("This also removes its photo.","இதனுடன் படமும் நீக்கப்படும்."):"This removes it from the list for everyone.",
            ()->{if(items.contains(it)){items.remove(it);save();}})),4,false);
        LinearLayout content=put(card,line(false),4,false);
        content.setGravity(Gravity.START|Gravity.TOP);
        if(!it.photo.isEmpty())thumbnail(content,it.photo,96);
        if(!it.name.isEmpty()){
            TextView note=put(content,label(it.name,16,INK,false),it.photo.isEmpty()?0:12,true);
            note.setTextIsSelectable(true);note.setLineSpacing(dp(2),1);
        }
    }
    void finishTrip(){
        confirm("Finish shopping?","Save this trip on your phone and clear the active list"+(room.isEmpty()?".":" for everyone."),()->{
            archive(listTitle(),encode());items.clear();save();
            if(!localId.isEmpty()){
                String id=localId;
                account.edit().remove(key()).remove("title."+id).remove("changed."+id).apply();
                openLocal("");hub.privateOnly=false;hub.category=3;screen(5);
            }
        });
    }
    Catalogue catalogue;
    final android.util.LruCache<String,Bitmap> images=new android.util.LruCache<>(48);
    LinearLayout matches,fields,form,notesPanel,basketHeader;
    Button finishButton;
    ImageButton erase,shareIcon;
    Button itemsTab,notesTab;
    boolean viewingNotes,choosing;
    final Runnable searchTask=()->suggest();
    void loadCatalog(){
        Cloud.IO.execute(()->{
            try{
                Catalogue loaded=new Catalogue(getAssets());
                runOnUiThread(()->{
                    if(isDestroyed())return;
                    catalogue=loaded;
                    if(!me.isEmpty()&&tab==0){suggest();if(!loaded.icons.isEmpty())render();}
                });
            }catch(Exception e){runOnUiThread(()->tip("Search unavailable. You can still type an item."));}
        });
    }
    android.graphics.drawable.Drawable art(String s){
        String file=catalogue==null?null:catalogue.icons.get(Catalogue.norm(s));android.graphics.drawable.Drawable icon=getDrawable(R.drawable.basket);
        if(file!=null){
            Bitmap pic=images.get(file);
            if(pic==null)try(java.io.InputStream in=getAssets().open("product-icons/"+file)){
                pic=BitmapFactory.decodeStream(in);if(pic!=null)images.put(file,pic);
            }catch(Exception ignored){}
            if(pic!=null)icon=new android.graphics.drawable.BitmapDrawable(getResources(),pic);
        }
        icon.setBounds(0,0,dp(28),dp(28));return icon;
    }
    void decorate(TextView view,String s){
        view.setCompoundDrawables(art(s),null,null,null);view.setCompoundDrawablePadding(dp(7));
    }

    void suggest(){
        if(tab!=0||me.isEmpty()||matches==null)return;
        hideMatches();
        if(viewingNotes||!name.hasFocus()||value(name).isEmpty()||catalogue==null)return;
        String[] parts=ShoppingText.split(value(name));
        for(Catalogue.Product p:catalogue.search(parts[0])){
            LinearLayout row=put(matches,line(false),0,false);
            row.setMinimumHeight(dp(48));pad(row,12,6);
            ripple(row,bg(Color.TRANSPARENT,12));
            TextView result=put(row,label(p.title(lang),15,INK,false),0,true);decorate(result,p.name);
            TextView group=put(row,label(p.title(lang).equalsIgnoreCase(p.group)?"":p.group,12,MUTED,false),6,false);
            group.setMaxWidth(dp(104));group.setMaxLines(2);
            group.setCompoundDrawables(null,null,symbol("next",MUTED,16),null);
            row.setOnClickListener(v->{
                choosing=true;
                name.setText(p.title(lang));name.setSelection(name.length());unit.setSelection(p.unit);
                if(!parts[1].isEmpty()){qty.setText(parts[1]);unit.setSelection(Arrays.asList(units).indexOf(parts[2]));}
                choosing=false;hideMatches();keyboard(name);page.requestFocus();
            });
        }
        if(matches.getChildCount()>0){
            View holder=(View)matches.getParent();
            int max=Math.min(dp(195),Math.max(dp(48),frame.getHeight()-frame.getPaddingTop()-frame.getPaddingBottom()-dp(186)));
            holder.getLayoutParams().height=Math.min(max,dp(52)*matches.getChildCount());
            matches.setVisibility(View.VISIBLE);holder.scrollTo(0,0);holder.requestLayout();
        }
    }
    void hideMatches(){
        timer.removeCallbacks(searchTask);
        if(matches!=null){matches.setVisibility(View.GONE);matches.removeAllViews();
            View holder=(View)matches.getParent();holder.getLayoutParams().height=-2;holder.requestLayout();}
    }
    // Keep matches in reach while typing and restore the header when the IME closes.
    void fitSearch(){
        if(tab!=0||me.isEmpty()||basketHeader==null||name==null||viewingNotes)return;
        Rect visible=new Rect();root.getWindowVisibleDisplayFrame(visible);
        boolean ime;
        if(android.os.Build.VERSION.SDK_INT>=30&&root.getRootWindowInsets()!=null)
            ime=root.getRootWindowInsets().isVisible(WindowInsets.Type.ime());
        else ime=root.getRootView().getHeight()-visible.bottom>dp(120);
        int desired=ime&&(name.hasFocus()||qty.hasFocus())?View.GONE:View.VISIBLE;
        if(basketHeader.getVisibility()!=desired){
            basketHeader.setVisibility(desired);scroll.scrollTo(0,0);
        }
    }
    void buildSearch(){
        form=line(true);frame.addView(form,frame.indexOfChild(nav),new LinearLayout.LayoutParams(-1,-2));
        form.setBackgroundColor(PAPER);pad(form,12,8);
        ScrollView suggestions=put(form,new ScrollView(this),0,false);
        matches=line(true);matches.setBackground(bg(WHITE,18));suggestions.addView(matches);
        LinearLayout composerRow=put(form,line(false),4,false);
        FrameLayout search=put(composerRow,new FrameLayout(this),0,true);
        name=input(tr("Search or add an item|தேடு அல்லது பொருளைச் சேர்|खोजें या सामान जोड़ें|ಹುಡುಕಿ ಅಥವಾ ಸೇರಿಸಿ|వెతకండి లేదా జోడించండి|തിരയുക അല്ലെങ്കിൽ ചേർക്കുക"),"");
        name.setContentDescription(tr("Search products|தேடு|खोजें|ಹುಡುಕಿ|వెతకండి|തിരയുക"));
        if(lang==0)name.setHint("Add, e.g. 2 kg rice");
        name.setBackground(bg(WHITE,28));
        withIcon(name,"search",GREEN);name.setPaddingRelative(dp(14),dp(10),dp(14),dp(10));
        name.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        search.addView(name,new FrameLayout.LayoutParams(-1,-2));
        erase=iconButton("close",t("Clear search","தேடலை அழி"),MUTED,v->{name.setText("");qty.setText("");unit.setSelection(0);});
        erase.setVisibility(View.GONE);
        search.addView(erase,new FrameLayout.LayoutParams(dp(48),dp(48),Gravity.CENTER_VERTICAL|Gravity.END));
        ImageButton quick=put(composerRow,iconButton("plus",t("Add item","பொருளைச் சேர்"),Color.WHITE,b->addItem()),8,false);
        square(quick,52);ripple(quick,bg(ACCENT,28));
        fields=put(form,line(false),8,false);fields.setVisibility(View.GONE);
        qty=put(fields,input(tr("Qty|அளவு|मात्रा|ಪ್ರಮಾಣ|పరిమాణం|അളവ്"),""),0,true);
        qty.setHint(tr("Qty · 1|அளவு · 1|मात्रा · 1|ಪ್ರಮಾಣ · 1|పరిమాణం · 1|അളവ് · 1"));
        qty.setInputType(InputType.TYPE_CLASS_NUMBER|InputType.TYPE_NUMBER_FLAG_DECIMAL);
        unit=put(fields,units("pcs"),6,false);
        put(fields,button(tr("+ Add|+ சேர்|+ जोड़ें|+ ಸೇರಿಸಿ|+ చేర్చు|+ ചേർക്കുക"),GREEN,v->addItem()),6,false);
        matches.setVisibility(View.GONE);
        name.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_NEXT);
        name.setOnEditorActionListener((v,id,event)->{
            if(!value(name).isEmpty())qty.requestFocus();else invalid(name,t("Enter an item","பொருளை உள்ளிடவும்"));
            return true;
        });
        doneKey(qty,this::addItem);
        name.setOnFocusChangeListener((v,focus)->{
            if(focus){timer.post(searchTask);scroll.scrollTo(0,0);}
            else hideMatches();
        });
        watch(name,()->{
            boolean has=!value(name).isEmpty();
            fields.setVisibility(has?View.VISIBLE:View.GONE);erase.setVisibility(name.length()>0?View.VISIBLE:View.GONE);
            name.setPaddingRelative(dp(14),dp(10),dp(has?50:14),dp(10));
            hideMatches();
            if(!has){qty.setText("");unit.setSelection(0);}
            if(has&&!choosing)timer.postDelayed(searchTask,110);
        });
    }
    void section(boolean notes){
        keyboard(getCurrentFocus());page.requestFocus();hideMatches();
        boolean changed=viewingNotes!=notes;
        viewingNotes=notes;basketHeader.setVisibility(View.VISIBLE);render();scroll.scrollTo(0,0);
        if(changed){enterPage(rows,0);if(notes)enterPage(notesPanel,0);}
    }
    void paintTab(Button b,boolean on){
        b.setTextColor(on?GREEN:MUTED);b.setTextSize(14);
        pad(b,4,6);ripple(b,bg(on?(dark?SOFT:WHITE):Color.TRANSPARENT,12));
        b.setSelected(on);b.setTypeface(Typeface.DEFAULT,on?Typeface.BOLD:Typeface.NORMAL);
    }
    String notesTitle(){return tr("Notes & photos|குறிப்புகள்|नोट और फ़ोटो|ಟಿಪ್ಪಣಿಗಳು|గమనికలు|കുറിപ്പുകൾ");}
    String addNote(){return tr("Add note or photo|குறிப்பு அல்லது படம் சேர்|नोट या फ़ोटो जोड़ें|ಟಿಪ್ಪಣಿ ಅಥವಾ ಚಿತ್ರ ಸೇರಿಸಿ|గమనిక లేదా ఫోటో జోడించు|കുറിപ്പോ ചിത്രമോ ചേർക്കുക");}
    String finishLabel(){return tr("Finish trip|முடி|समाप्त|ಮುಗಿಸಿ|ముగించు|പൂർത്തിയാക്കുക");}
    void listMenu(){
        LinearLayout p=line(true);serif(put(p,label(listTitle(),22,INK,true),0,false));
        Dialog d=sheet(p);
        menuAction(d,p,"groups",t("Switch list","பட்டியலை மாற்று"),()->screen(5),false);
        menuAction(d,p,"groups",groups(),()->screen(1),false);
        if(!room.isEmpty())menuAction(d,p,"groups","Group info",()->chats.info.group(Cloud.obj("id",room,"group",true,"title",title)),false);
        if(!localId.isEmpty()){
            String id=localId;
            menuAction(d,p,"edit","Rename list",()->prompt("List name",newTitle->{
                if(!localId.equals(id))return;
                title=newTitle;account.edit().putString("title."+localId,title).apply();screen(0);
            }),false);
            menuAction(d,p,"trash","Remove private list",()->confirm("Remove "+title+"?","A copy of nonempty lists stays in History on this phone.",()->{
                if(!localId.equals(id))return;
                if(!items.isEmpty())archive(title,encode());
                account.edit().remove(key()).remove("title."+id).remove("changed."+id).apply();
                openLocal("");screen(5);
            }),true);
        }
        if(!items.isEmpty()){
            menuAction(d,p,"check",finishLabel(),this::finishTrip,false);
            if(bar.getProgress()>0)menuAction(d,p,"basket",tr("Clear picked|எடுத்ததை நீக்கு|खरीदा हटाएँ|ತೆಗೆದುಕೊಂಡವು ತೆಗೆದುಹಾಕಿ|కొన్నవి తొలగించు|എടുത്തവ നീക്കുക"),()->clear(true),false);
            menuAction(d,p,"trash",tr("Clear all|அனைத்தையும் நீக்கு|सब हटाएँ|ಎಲ್ಲ ತೆರವುಗೊಳಿಸಿ|అన్నీ తొలగించు|എല്ലാം മായ്ക്കുക"),()->clear(false),true);
        }
        put(p,button(cancelText(),SOFT,v->d.dismiss()),8,false);
    }
    void menuAction(Dialog d,LinearLayout p,String icon,String label,Runnable apply,boolean danger){
        Button b=put(p,link(label,v->{d.dismiss();apply.run();}),4,false);b.setGravity(Gravity.START|Gravity.CENTER_VERTICAL);
        b.setTextSize(16);b.setTextColor(danger?DANGER:INK);withIcon(b,icon,danger?DANGER:GREEN);
    }
    void basket(){
        hub.shell();basketHeader=hub.header;
        LinearLayout top=put(basketHeader,line(false),0,false);
        ImageButton back=put(top,iconButton("back","Back to lists",SNOW,b->screen(5)),0,false);
        ripple(back,bg(0x26ffffff,28));
        put(top,new Space(this),0,true).getLayoutParams().height=1;
        if(!room.isEmpty()){
            put(top,iconButton("call","Call a member",SNOW,v->chats.callMember()),0,false);
            put(top,iconButton("chat","Group chat",SNOW,v->chats.group(room,title)),0,false);
        }
        shareIcon=put(top,iconButton("share",tr("Share|பகிர்|साझा करें|ಹಂಚಿಕೊಳ್ಳಿ|పంచుకోండి|പങ്കിടുക"),SNOW,v->share()),0,false);
        ripple(shareIcon,bg(0x26ffffff,28));
        put(top,iconButton("more",t("List options","பட்டியல் விருப்பங்கள்"),SNOW,v->listMenu()),2,false);
        LinearLayout header=put(basketHeader,line(false),12,false);
        TextView heading=heavy(put(header,label(listTitle(),31,SNOW,true),0,true));
        heading.setMaxLines(2);heading.setEllipsize(android.text.TextUtils.TruncateAt.END);
        counter=put(header,label("",16,SNOW,true),6,false);square(counter,68);
        bar=new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal);
        if(!room.isEmpty()){
            status=put(basketHeader,label("Syncing…",13,SNOW,false),5,false);status.setOnClickListener(v->sync());
        }
        buildSearch();
        LinearLayout tabs=put(hub.body,line(false),0,false);tabs.setBackground(bg(WASH,24));pad(tabs,3,2);
        itemsTab=put(tabs,link("",v->section(false)),0,true);
        notesTab=put(tabs,link("",v->section(true)),2,true);
        notesPanel=put(hub.body,line(true),12,false);
        Button add=put(notesPanel,button(addNote(),GREEN,v->commentDialog()),0,false);
        withIcon(add,"plus",PAPER);
        rows=put(hub.body,line(true),6,false);
        tools=put(hub.body,line(false),10,false);
        put(tools,new Space(this),0,true).getLayoutParams().height=1;
        finishButton=put(tools,button(finishLabel(),SOFT,v->finishTrip()),4,false);
        render();
    }
    String encode(){
        JSONArray all=new JSONArray();
        for(Item i:items)all.put(new JSONArray().put(i.name).put(i.qty).put(i.unit).put(i.picked).put(i.photo).put(i.by).put(i.pickedBy).put(i.time).put(i.id).put(i.voice));
        return all.toString();
    }
    void decode(String json){
        try{
            JSONArray all=new JSONArray(json);
            ArrayList<Item> loaded=new ArrayList<>();
            for(int n=0;n<all.length();n++){
                JSONArray a=all.getJSONArray(n);
                Item it=new Item(a.getString(0),a.getString(1),a.getString(2),a.getBoolean(3));
                it.photo=a.optString(4,"");it.by=a.optString(5,"");it.pickedBy=a.optString(6,"");it.time=a.optLong(7,0);it.id=BasketMerge.id(a,n);it.voice=a.optString(9,"");loaded.add(it);
            }
            items.clear();items.addAll(loaded);
        }catch(JSONException e){tip(t("Could not read saved list.","பட்டியலைத் திறக்க முடியவில்லை."));}
    }
    boolean save(){
        String value=encode();
        if(items.size()>600||value.getBytes(java.nio.charset.StandardCharsets.UTF_8).length>2200000){
            decode(account.getString(key(),"[]"));tip("Basket full. Remove photos or voice notes, or finish the trip.");render();return false;
        }
        account.edit().putString(key(),value).putLong("changed."+(room.isEmpty()?localId:room),System.currentTimeMillis()).putBoolean("dirty."+room,!room.isEmpty()).apply();render();sync();return true;
    }
    boolean valid(EditText n,EditText q){
        if(n.getText().toString().trim().isEmpty()){n.setError(tr("Enter an item|பொருளை உள்ளிடவும்|नाम लिखें|ಹೆಸರು ಬರೆಯಿರಿ|పేరు నమోదు చేయండి|പേര് നൽകുക"));return false;}
        String value=q.getText().toString().trim().replace(',','.');
        if(!value.isEmpty()){
            try{
                if(!value.matches("[0-9]*[.]?[0-9]+")||new java.math.BigDecimal(value).signum()<=0)throw new NumberFormatException();
            }catch(NumberFormatException e){q.setError(t("Enter a positive quantity","பூஜ்ஜியத்திற்கு மேல் உள்ளிடவும்"));return false;}
        }
        return true;
    }
    String amount(EditText q){
        String v=q.getText().toString().trim();return v.isEmpty()?"1":v.replace(',','.');
    }
    void addItem(){
        String[] typed=ShoppingText.split(value(name));
        if(!typed[1].isEmpty()&&value(qty).isEmpty()){
            qty.setText(typed[1]);unit.setSelection(Arrays.asList(units).indexOf(typed[2]));
        }
        if(!valid(name,qty)||!groupReady())return;

        Item item=new Item(typed[0],amount(qty),unit.getSelectedItem().toString(),false);
        item.by=author();items.add(item);animatedId=item.id;
        if(!save())return;
        keyboard(getCurrentFocus());page.requestFocus();name.setText("");qty.setText("");unit.setSelection(0);
        scroll.scrollTo(0,0);
    }
    void render(){
        if(tab!=0||me.isEmpty()||rows==null)return;
        rows.removeAllViews();int count=0,total=0,notes=0;
        for(Item i:items)if(i.unit.equals("note"))notes++;else{total++;if(i.picked)count++;}
        counter.setText(count+"/"+total);counter.setTextSize(total>99?12:16);
        counter.setContentDescription(lang==0?count+" of "+total+" picked":count+" / "+total);
        hub.ring(counter,count,total,SUN);
        bar.setVisibility(total==0?View.GONE:View.VISIBLE);
        bar.setMax(Math.max(1,total));
        if(android.os.Build.VERSION.SDK_INT>=24)bar.setProgress(count,motion());else bar.setProgress(count);
        shareIcon.setVisibility(items.isEmpty()?View.GONE:View.VISIBLE);
        tools.setVisibility(total==0||viewingNotes?View.GONE:View.VISIBLE);
        finishButton.setVisibility(total==0||viewingNotes?View.GONE:View.VISIBLE);
        itemsTab.setText(tr("Items|பொருட்கள்|सामान|ವಸ್ತುಗಳು|వస్తువులు|സാധനങ്ങൾ")+(total==0?"":"  "+total));
        notesTab.setText(notesTitle()+(notes==0?"":"  "+notes));
        paintTab(itemsTab,!viewingNotes);paintTab(notesTab,viewingNotes);
        notesPanel.setVisibility(viewingNotes?View.VISIBLE:View.GONE);
        form.setVisibility(viewingNotes?View.GONE:View.VISIBLE);
        if(viewingNotes){
            if(notes==0){
                TextView hint=centered(rows,t("No notes yet","குறிப்புகள் இல்லை"),19,INK,true,36);
                hint.setCompoundDrawables(null,symbol("note",GREEN,38),null,null);hint.setCompoundDrawablePadding(dp(12));
                centered(rows,t("Add a reminder or a photo of the exact pack to buy.","வாங்க வேண்டிய பொருளின் படம் அல்லது குறிப்பைச் சேர்க்கவும்."),15,MUTED,false,7);
            }
            for(int n=items.size()-1;n>=0;n--)if(items.get(n).unit.equals("note"))noteCard(items.get(n));
            return;
        }
        if(total==0){
            ImageView mark=put(rows,new ImageView(this),38,false);mark.setImageResource(R.drawable.basket);
            mark.getLayoutParams().height=dp(100);
            serif(centered(rows,tr("What do we need?|இன்று என்ன வாங்கலாம்?|क्या चाहिए?|ಏನು ಬೇಕು?|ఏం కావాలి?|എന്തു വേണം?"),22,INK,true,14));
            TextView help=centered(rows,tr("Search for a product or type your own item to start this list.|பொருளைத் தேடவும் அல்லது பெயரை உள்ளிடவும்.|खोजें या सामान का नाम लिखें।|ಹುಡುಕಿ ಅಥವಾ ಹೆಸರು ಬರೆಯಿರಿ.|వెతకండి లేదా పేరు రాయండి.|തിരയുക അല്ലെങ്കിൽ പേര് നൽകുക."),15,MUTED,false,6);
            pad(help,22,0);help.setLineSpacing(dp(2),1);return;
        }
        for(boolean picked:new boolean[]{false,true}){
            if(picked&&count>0)put(rows,label(count==total?t("All done!","முடிந்தது!"):hub.bought(),19,INK,true),16,false);
            for(Item i:items){
                if(i.picked!=picked||i.unit.equals("note"))continue;
                LinearLayout row=put(rows,line(false),8,false);
                if(i.id.equals(animatedId)){pop(row);animatedId="";}
                pad(row,1,5);
                CheckBox box=put(row,new CheckBox(this),0,true);
                String details=i.qty+" "+i.unit;
                if(!room.isEmpty()&&!i.by.isEmpty())details+="  ·  "+i.by+(picked&&!i.pickedBy.isEmpty()?"  ✓ "+i.pickedBy:"");
                android.text.SpannableString label=new android.text.SpannableString(i.name+"\n"+details);
                label.setSpan(new android.text.style.StyleSpan(Typeface.BOLD),0,i.name.length(),0);
                label.setSpan(new android.text.style.RelativeSizeSpan(.85f),i.name.length()+1,label.length(),0);
                label.setSpan(new android.text.style.ForegroundColorSpan(MUTED),i.name.length()+1,label.length(),0);
                if(picked)label.setSpan(new android.text.style.StrikethroughSpan(),0,i.name.length(),0);
                box.setTextDirection(View.TEXT_DIRECTION_FIRST_STRONG);box.setText(label);box.setTextSize(19);decorate(box,i.name);box.setCompoundDrawablePadding(dp(12));
                box.setTextColor(picked?MUTED:INK);box.setMinHeight(dp(54));box.setChecked(picked);
                box.setButtonTintList(null);
                box.setButtonDrawable(symbol(picked?"picked":"unpicked",picked?GREEN:MUTED,34));
                box.setPadding(dp(6),dp(4),dp(4),dp(4));
                box.setOnClickListener(v->{v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);animatedId=i.id;i.picked=box.isChecked();i.pickedBy=i.picked?author():"";save();});
                if(!i.voice.isEmpty())put(row,iconButton(i.voice.isEmpty()?"mic":"play",i.voice.isEmpty()?"Record note for "+i.name:"Play note for "+i.name,
                    i.voice.isEmpty()?MUTED:GREEN,v->{
                        if(i.voice.isEmpty())recordFor(i);else MainActivity.this.notes.play(i.voice);
                    }),0,false);
                put(row,iconButton("edit",t("Edit ","திருத்து ")+i.name,MUTED,v->edit(i)),3,false);
            }
        }
    }
    void recordFor(Item i){
        String owner=me,id=i.id,current=room;
        notes.record(i.name,s->{
            if(!owner.equals(me)||!current.equals(room))return;
            for(Item product:items)if(product.id.equals(id)){
                product.voice=s;animatedId=id;save();return;
            }
            tip("This product has been removed.");
        });
    }
    void edit(Item i){
        LinearLayout panel=line(true);Dialog dialog=sheet(panel);
        heavy(put(panel,label(tr("Edit item|பொருளைத் திருத்து|सामान बदलें|ವಸ್ತು ತಿದ್ದು|వస్తువును మార్చు|സാധനം തിരുത്തുക"),22,INK,true),0,false));
        EditText n=put(panel,input(tr("Item|பொருள்|सामान|ವಸ್ತು|వస్తువు|സാധനം"),i.name),0,false);
        EditText q=put(panel,input(tr("Quantity|அளவு|मात्रा|ಪ್ರಮಾಣ|పరిమాణం|അളവ്"),i.qty),6,false);
        q.setInputType(InputType.TYPE_CLASS_NUMBER|InputType.TYPE_NUMBER_FLAG_DECIMAL);
        UnitField u=put(panel,units(i.unit),4,false);
        if(i.voice.isEmpty())put(panel,link("Record a voice note",v->{if(items.contains(i)){dialog.dismiss();recordFor(i);}}),6,false);
        if(!i.voice.isEmpty()){
            put(panel,link("Remove voice note",v->decision("Remove voice note?","Remove the voice note from this item.",cancelText(),"Remove",true,null,d->{
                d.dismiss();if(items.contains(i)){i.voice="";save();v.setVisibility(View.GONE);}
            })),7,false);
        }
        LinearLayout actions=put(panel,line(false),12,false);
        put(actions,link(cancelText(),v->dialog.dismiss()),0,true);
        Button save=put(actions,button(saveText(),GREEN,v->{
            if(!valid(n,q))return;
            if(!items.contains(i)){dialog.dismiss();tip("This item changed. Open it again.");return;}
            i.name=value(n);i.qty=amount(q);
            i.unit=u.getSelectedItem().toString();dialog.dismiss();save();
        }),8,true);
        doneKey(q,save::performClick);
        menuAction(dialog,panel,"trash",tr("Delete|நீக்கு|हटाएँ|ಅಳಿಸಿ|తొలగించు|നീക്കുക"),()->decision("Remove item?",i.name+" will be removed from this list.",cancelText(),"Remove",true,null,d->{
            d.dismiss();if(!items.contains(i)){tip("This item changed. Open it again.");return;}
            items.remove(i);save();
        }),true);
    }
    void clear(boolean pickedOnly){
        if(items.isEmpty())return;
        if(pickedOnly){
            if(bar.getProgress()==0){tip(t("No picked items yet","இன்னும் எதுவும் எடுக்கவில்லை"));return;}
            decision("Clear picked items?","Only checked items will be removed. Items still to buy stay in this list.",cancelText(),"Clear picked",true,null,d->{
                d.dismiss();for(int k=items.size()-1;k>=0;k--)if(items.get(k).picked)items.remove(k);save();
            });
        }else decision(tr("Clear the entire list?|அனைத்தையும் நீக்கவா?|पूरी सूची हटाएँ?|ಇಡೀ ಪಟ್ಟಿ ಅಳಿಸಬೇಕೇ?|మొత్తం జాబితాను తొలగించాలా?|ലിസ്റ്റ് മുഴുവൻ നീക്കണോ?"),
            t("This removes all "+items.size()+" items, including anything still to buy. A recovery copy stays in History.","வாங்க வேண்டியவை உட்பட அனைத்தும் நீக்கப்படும். நகல் வரலாற்றில் சேமிக்கப்படும்."),
            tr("Keep list|வேண்டாம்|सूची रखें|ಪಟ್ಟಿ ಉಳಿಸಿ|జాబితా ఉంచు|ലിസ്റ്റ് സൂക്ഷിക്കുക"),
            t("Clear all","அனைத்தையும் நீக்கு"),true,null,d->{
                d.dismiss();archive("Cleared copy · "+listTitle(),encode());items.clear();save();
            });
    }
    void share(){
        choices("Share a copy",new String[]{"One-use link · includes photos","Text only · works offline"},-1,k->{
            if(k==0){
                try{sendLink(Cloud.obj("action","share","items",new JSONArray(encode())));}catch(Exception e){tip("Unable to share");}
            }else{
                StringBuilder out=new StringBuilder("Mom’s List");
                for(Item it:items)out.append("\n").append(it.unit.equals("note")?"Note: ":it.picked?"✓ ":"□ ").append(it.name).append(it.unit.equals("note")?"":" · "+it.qty+" "+it.unit);
                send(out.toString());
            }
        });
    }
}
