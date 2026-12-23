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

public class MainActivity extends Activity {
    int GREEN=0xff10503e, INK=0xff182f26, SOFT=0xffe4f1e8,
        PAPER=0xfffffaf0, GOLD=0xffffe6ad, MUTED=0xff52665c, WHITE=Color.WHITE;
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
        started=true;timer.post(tick);if(showOnStart&&!sharing)showWelcome();
        showOnStart=false;
        sharing=false;
    }
    @Override protected void onResume(){
        super.onResume();
        sharing=false;
    }
    @Override protected void onStop(){
        started=false;timer.removeCallbacks(tick);dismissWelcome();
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
        logo.setImageResource(R.drawable.basket);
        logo.getLayoutParams().height=dp(compact?86:150);
        TextView brand=put(welcome,label("Mom’s List",compact?32:42,GREEN,true),10,false);
        brand.setTypeface(Typeface.create("serif",Typeface.BOLD));
        brand.setGravity(Gravity.CENTER);
        TextView quote=put(welcome,label(QUOTES[index],18,INK,false),12,false);
        quote.setGravity(Gravity.CENTER);
        quote.setTypeface(Typeface.create("serif",Typeface.ITALIC));
        quote.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        TextView credit=put(welcome,label("A product of Vyomantra Technologies",12,MUTED,false),compact?10:36,false);
        credit.setGravity(Gravity.CENTER);
        root.addView(welcome,new FrameLayout.LayoutParams(-1,-1));
        logo.setScaleX(.83f);logo.setScaleY(.83f);
        logo.animate().scaleX(1).scaleY(1).setDuration(390)
            .setInterpolator(new android.view.animation.OvershootInterpolator(1.4f)).start();
        quote.setAlpha(0);quote.setTranslationY(dp(10));
        quote.animate().alpha(1).translationY(0).setStartDelay(430).setDuration(280).start();
        welcome.postDelayed(closeIntro,2550);
    }

    boolean ta;
    String t(String en,String tamil){return ta?tamil:en;}
    final ArrayList<Item> items=new ArrayList<>();
    final String[] units={"pcs","kg","g","L","ml","pack","dozen"};
    SharedPreferences prefs;
    LinearLayout page, rows;
    TextView counter;
    ProgressBar bar;
    EditText name, qty;
    Spinner unit;
    String undo;
    Button restore;
    static class Item {
        String name, qty, unit, photo="",by="",pickedBy="";
        boolean picked;
        Item(String n,String q,String u,boolean p){name=n; qty=q; unit=u; picked=p;}
    }
    int dp(int v){return Math.round(v*getResources().getDisplayMetrics().density);}
    GradientDrawable bg(int color,int radius){
        GradientDrawable d=new GradientDrawable();
        d.setCornerRadius(dp(radius)); d.setColor(color); return d;
    }
    LinearLayout line(boolean vertical){
        LinearLayout l=new LinearLayout(this);
        l.setOrientation(vertical?LinearLayout.VERTICAL:LinearLayout.HORIZONTAL);
        l.setGravity(Gravity.CENTER_VERTICAL);
        return l;
    }
    <T extends View> T put(LinearLayout l,T view,int gap,boolean fill){
        boolean vertical=l.getOrientation()==LinearLayout.VERTICAL;
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(vertical?-1:fill?0:-2,-2,fill?1:0);
        if(vertical)p.topMargin=dp(gap); else p.setMarginStart(dp(gap));
        l.addView(view,p); return view;
    }
    TextView label(String s,int size,int color,boolean bold){
        TextView t=new TextView(this); t.setText(s); t.setTextColor(color);
        t.setTextSize(size); if(bold)t.setTypeface(Typeface.DEFAULT_BOLD); return t;
    }
    Button button(String s,int color,View.OnClickListener action){
        Button b=new Button(this); b.setAllCaps(false); b.setText(s);
        b.setTextSize(15); b.setTypeface(Typeface.DEFAULT_BOLD);
        b.setMinWidth(0); b.setMinimumWidth(0); b.setMinHeight(dp(48));
        b.setTextColor(color==GREEN?WHITE:GREEN);
        b.setBackground(new android.graphics.drawable.RippleDrawable(
            android.content.res.ColorStateList.valueOf(0x22757575),bg(color,16),null));
        b.setPadding(dp(12),dp(9),dp(12),dp(9)); b.setElevation(0);
        b.setOnClickListener(action); return b;
    }
    EditText input(String hint,String value){
        EditText e=new EditText(this); e.setSingleLine(); e.setTextDirection(View.TEXT_DIRECTION_FIRST_STRONG); e.setHint(hint);
        e.setText(value); e.setTextSize(17); e.setTextColor(INK); e.setHintTextColor(MUTED);
        e.setContentDescription(hint); e.setMinHeight(dp(52)); e.setBackground(bg(dark?0xff132823:0xfff2f5ed,14));
        e.setPadding(dp(12),dp(8),dp(10),dp(8)); return e;
    }
    Spinner units(String current){
        Spinner s=new Spinner(this); s.setContentDescription(tr("Unit|அலகு|इकाई|ಘಟಕ|యూనిట్|യൂണിറ്റ്"));
        ArrayAdapter<String> a=new ArrayAdapter<>(this,android.R.layout.simple_spinner_item,units);
        a.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        s.setAdapter(a); s.setSelection(Math.max(0,a.getPosition(current)));
        s.setMinimumHeight(dp(48)); return s;
    }
    void tip(String s){Toast.makeText(this,s,Toast.LENGTH_LONG).show();}
    Cloud cloud;
    SharedPreferences account;
    String room="",me="",next="",title="",draftPhoto="";
    int lang,tab;
    boolean dark,busy,loading,started;
    LinearLayout frame,nav;
    ScrollView scroll;
    TextView status;
    String[] languages={"English","தமிழ்","हिन्दी","ಕನ್ನಡ","తెలుగు","മലയാളം"};
    String tr(String words){String[] parts=words.split("[|]");return parts.length>lang?parts[lang]:parts[0];}
    String home(){return tr("Basket|கூடை|टोकरी|ಬುಟ್ಟಿ|బుట్ట|കൂട");}
    String groups(){return tr("Groups|குழுக்கள்|समूह|ಗುಂಪುಗಳು|సమూహాలు|ഗ്രൂപ്പുകൾ");}
    String history(){return tr("History|வரலாறு|इतिहास|ಇತಿಹಾಸ|చరిత్ర|ചരിത്രം");}
    String profile(){return tr("Profile|சுயவிவரம்|प्रोफ़ाइल|ಪ್ರೊಫೈಲ್|ప్రొఫైల్|പ്രൊഫൈൽ");}
    String myList(){return tr("My list|என் பட்டியல்|मेरी सूची|ನನ್ನ ಪಟ್ಟಿ|నా జాబితా|എന്റെ ലിസ്റ്റ്");}
    String key(){return "items."+room;}
    void openAccount(){
        me=cloud.uid();
        account=getSharedPreferences("user."+me,0);
        room=account.getString("current","");
        title=account.getString("title."+room,myList());
        items.clear();undo=null;
        if(!me.isEmpty())decode(account.getString(key(),"[]"));
    }
    @Override public Object onRetainNonConfigurationInstance(){return Boolean.TRUE;}
    @Override public void onCreate(Bundle state){
        super.onCreate(state);
        prefs=getSharedPreferences("shopping",MODE_PRIVATE);
        cloud=new Cloud(this);
        lang=prefs.getInt("language",prefs.getBoolean("ta",false)?1:0);ta=lang==1;
        dark=prefs.getBoolean("dark",(getResources().getConfiguration().uiMode&48)==32);
        if(dark){
            setTheme(android.R.style.Theme_Material_NoActionBar);
            PAPER=0xff101e1c;WHITE=0xff203330;INK=0xfff4f8ee;GREEN=0xff94ecc4;
            MUTED=0xffbfd1cb;GOLD=0xff584521;SOFT=0xff29473f;
        }
        openAccount();loadCatalog();
        getWindow().setStatusBarColor(PAPER);getWindow().setNavigationBarColor(PAPER);
        getWindow().getDecorView().setSystemUiVisibility(dark?0:View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR);
        root=new FrameLayout(this);frame=line(true);root.addView(frame);setContentView(root);
        frame.setBackgroundColor(PAPER);
        frame.setOnApplyWindowInsetsListener((v,i)->{
            v.setPadding(i.getSystemWindowInsetLeft(),i.getSystemWindowInsetTop(),i.getSystemWindowInsetRight(),i.getSystemWindowInsetBottom());return i;
        });
        scroll=put(frame,new ScrollView(this),0,true);scroll.setFillViewport(true);
        page=line(true);page.setGravity(Gravity.TOP);page.setPadding(dp(16),dp(14),dp(16),dp(28));
        page.setFocusableInTouchMode(true);scroll.addView(page);
        nav=put(frame,line(false),0,false);
        nav.setBackgroundColor(WHITE);nav.setPadding(dp(4),dp(5),dp(4),dp(5));
        showOnStart=getLastNonConfigurationInstance()==null;
        screen(state==null?0:state.getInt("tab"));
        if(state!=null&&tab==0&&!me.isEmpty()){
            name.setText(state.getString("name",""));qty.setText(state.getString("qty",""));unit.setSelection(state.getInt("unit"));
        }
        if(state==null)incoming(getIntent());
    }
    @Override protected void onSaveInstanceState(Bundle b){
        super.onSaveInstanceState(b);b.putInt("tab",tab);
        if(tab==0&&name!=null){b.putString("name",name.getText().toString());b.putString("qty",qty.getText().toString());b.putInt("unit",unit.getSelectedItemPosition());}
    }
    void heading(String s){
        TextView h=put(page,label(s,30,INK,true),6,false);
        h.setTypeface(Typeface.create("serif",Typeface.BOLD));
    }
    TextView sub(String s){return put(page,label(s,15,MUTED,false),7,false);}
    Button action(String s,int col,View.OnClickListener l){return put(page,button(s,col,l),9,false);}
    void screen(int n){
        tab=n;page.removeAllViews();nav.removeAllViews();status=null;
        scroll.scrollTo(0,0);page.requestFocus();
        nav.setVisibility(me.isEmpty()?View.GONE:View.VISIBLE);
        if(me.isEmpty()){loginScreen();return;}
        String[] titles={home(),groups(),history(),profile()};
        for(int i=0;i<4;i++){
            int index=i;
            Button b=put(nav,button(titles[i],n==i?SOFT:WHITE,v->screen(index)),2,true);
            b.setPadding(dp(2),dp(6),dp(2),dp(6));b.setTextSize(13);
        }
        if(n==0)basket();else if(n==1)rooms();else if(n==2)past();else settings();
        page.requestFocus();
    }
    interface Work{JSONObject run()throws Exception;}
    interface Done{void accept(JSONObject result)throws Exception;}
    void request(Work operation,Done done){
        if(busy){tip("Please wait for the previous request.");return;}busy=true;
        final String user=me;
        Cloud.IO.execute(()->{
            try{
                JSONObject data=operation.run();
                runOnUiThread(()->{
                    busy=false;if(isDestroyed()||!me.equals(user))return;
                    try{done.accept(data);}catch(Exception e){tip("Could not open this response.");}
                });
            }catch(Exception e){
                runOnUiThread(()->{busy=false;if(!isDestroyed())tip(e instanceof java.io.IOException&&e.getClass()==java.io.IOException.class?e.getMessage():"Connection unavailable. Try again when online.");});
            }
        });
    }
    void call(JSONObject p,Done done){request(()->cloud.rpc(p),done);}
    void signed(JSONObject result){
        if(!result.optBoolean("ok")){tip("Check your email, verify your address and sign in.");return;}
        openAccount();screen(0);
        if(prefs.contains("items")&&!prefs.getString("items","[]").equals("[]")){
            confirm("Import previous local list?","Add the items from the earlier version on this device to your personal basket?",()->{
                selectRoom("","");undo=encode();ArrayList<Item> old=new ArrayList<>(items);
                decode(prefs.getString("items","[]"));items.addAll(0,old);save();
                prefs.edit().remove("items").apply();
            });
        }
        if(account.getBoolean("alerts",false))Alerts.schedule(this,true);
        if("recover".equals(cloud.prefs.getString("flow",""))){
            cloud.prefs.edit().remove("flow").apply();changePassword();
        }
        loadProfile();
        pending();
    }
    void loginScreen(){
        if(Cloud.KEY.isEmpty())sub("Offline test build · company sign-in is not configured.");
        ImageView logo=put(page,new ImageView(this),28,false);
        logo.setImageResource(R.drawable.basket);logo.getLayoutParams().height=dp(95);
        heading("Mom’s List");
        sub(tr("One shopping list for everyone at home.|வீட்டில் அனைவருக்கும் ஒரே பட்டியல்.|घर के लिए एक सूची|ಮನೆಗೆ ಒಂದೇ ಪಟ್ಟಿ|ఇంటికి ఒకే జాబితా|വീട്ടിലേക്ക് ഒരു ലിസ്റ്റ്"));
        EditText email=put(page,input(tr("Email|மின்னஞ்சல்|ईमेल|ಇಮೇಲ್|ఇమెయిల్|ഇമെയിൽ"),""),22,false);
        email.setInputType(33);
        EditText password=put(page,input(tr("Password|கடவுச்சொல்|पासवर्ड|ಪಾಸ್‌ವರ್ಡ್|పాస్‌వర్డ్|പാസ്‌വേഡ്"),""),10,false);
        password.setInputType(129);password.setSaveEnabled(false);
        for(int i=0;i<2;i++){
            boolean signup=i==1;
            action(signup?tr("Create account|பதிவு செய்|खाता बनाएं|ಖಾತೆ ತೆರೆಯಿರಿ|ఖాతా సృష్టించండి|അക്കൗണ്ട് സൃഷ്ടിക്കുക"):tr("Sign in|உள்நுழை|लॉग इन|ಲಾಗಿನ್|లాగిన్|ലോഗിൻ"),signup?SOFT:GREEN,v->{
                String mail=email.getText().toString().trim(),pw=password.getText().toString();
                if(!android.util.Patterns.EMAIL_ADDRESS.matcher(mail).matches()){email.setError("Check your email");return;}
                if(pw.length()<6){password.setError("Use at least six characters");return;}
                tip("Connecting…");
                request(()->Cloud.obj("ok",cloud.login(signup?"signup":"token?grant_type=password",Cloud.obj("email",mail,"password",pw))),this::signed);
            });
        }
        action("Continue with Google",WHITE,v->{
            try{sharing=true;startActivity(new Intent(Intent.ACTION_VIEW,android.net.Uri.parse(cloud.google())));}
            catch(Exception ex){tip("Unable to open browser");}
        });
        action("Forgot password?",PAPER,v->{
            String mail=email.getText().toString().trim();
            if(!android.util.Patterns.EMAIL_ADDRESS.matcher(mail).matches()){email.setError("Enter email");return;}
            request(()->Cloud.obj("ok",cloud.login("recover",Cloud.obj("email",mail))),j->tip("Check your inbox for a recovery link."));
        });
        languageButton();
    }
    @Override protected void onNewIntent(Intent i){super.onNewIntent(i);incoming(i);}
    void incoming(Intent i){
        android.net.Uri u=i.getData();
        if(u!=null&&"com.vyomantra.momslist".equals(u.getScheme())&&"login".equals(u.getHost())&&me.isEmpty()){
            String code=u.getQueryParameter("code"),verifier=cloud.prefs.getString("verifier",null);
            if(code!=null&&verifier!=null)
                request(()->Cloud.obj("ok",cloud.login("token?grant_type=pkce",Cloud.obj("auth_code",code,"code_verifier",verifier))),this::signed);
            else tip("Sign-in did not complete.");
            return;
        }
        String text=u==null?i.getStringExtra(Intent.EXTRA_TEXT):u.toString();
        if(text!=null){
            String code=extract(text);
            if(code!=null)prefs.edit().putString("company.pending",code).apply();
        }
        pending();
    }
    void pending(){
        String code=prefs.getString("company.pending","");
        if(me.isEmpty()||code.isEmpty())return;
        prefs.edit().remove("company.pending").apply();
        confirm("Open invitation?","Accept a shared list or join a group from someone you trust.",()->redeem(code));
    }
    void confirm(String title,String message,Runnable apply){
        new AlertDialog.Builder(this).setTitle(title).setMessage(message).setNegativeButton(android.R.string.cancel,null)
            .setPositiveButton(android.R.string.ok,(d,w)->apply.run()).show();
    }
    static final String LINK="https://github.com/vyomantratech/moms-list/blob/main/SHARE.md#";
    String extract(String text){
        java.util.regex.Matcher m=java.util.regex.Pattern.compile("(?i)[0-9a-f]{8}(?:-[0-9a-f]{4}){3}-[0-9a-f]{12}").matcher(text);
        return m.find()?m.group():null;
    }
    void send(String body){
        sharing=true;
        startActivity(Intent.createChooser(new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT,body),"Share"));
    }
    void sendLink(JSONObject p){
        call(p,r->send("Mom’s List · Open once within 48 hours. If your browser opens, paste this link in Groups → Open link.\n"+LINK+r.getString("code")));
    }
    void redeem(String code){
        if(code==null){tip("Paste the original invitation link");return;}
        call(Cloud.obj("action","redeem","code",code),r->{
            if(r.has("items")){
                selectRoom("","");
                undo=encode();
                ArrayList<Item> old=new ArrayList<>(items);
                decode(r.getString("items"));items.addAll(0,old);save();tip("Added to your personal list");
            }else{screen(1);tip("Joined group");}
        });
    }
    interface Answer{void accept(String s);}
    void prompt(String title,Answer done){
        EditText e=input(title,"");
        new AlertDialog.Builder(this).setTitle(title).setView(e).setNegativeButton(android.R.string.cancel,null)
            .setPositiveButton(android.R.string.ok,(d,w)->{String s=e.getText().toString().trim();if(!s.isEmpty())done.accept(s);}).show();
    }
    void selectRoom(String id,String label){
        account.edit().putString("current",id).putString("title."+id,label).apply();
        openAccount();screen(0);sync();
    }
    void rooms(){
        heading(groups());
        action(myList(),GREEN,v->selectRoom("",""));
        LinearLayout actions=put(page,line(false),10,false);
        put(actions,button(tr("New group|புதிய குழு|नया समूह|ಹೊಸ ಗುಂಪು|కొత్త సమూహం|പുതിയ ഗ്രൂപ്പ്"),SOFT,v->prompt("Group name",s->
            call(Cloud.obj("action","create","title",s),r->selectRoom(r.getString("room"),s)))),0,true);
        put(actions,button(tr("Open link|இணைப்பைத் திற|लिंक खोलें|ಲಿಂಕ್ ತೆರೆಯಿರಿ|లింక్ తెరువు|ലിങ്ക് തുറക്കുക"),GOLD,v->prompt("Paste a link",s->redeem(extract(s)))),6,true);
        TextView msg=sub("Updating groups…");
        LinearLayout list=put(page,line(true),6,false);
        try{groupRows(list,new JSONArray(account.getString("groups","[]")));}catch(Exception ignored){}
        if(busy){msg.setText("Showing saved groups");return;}
        call(Cloud.obj("action","groups"),r->{
            JSONArray a=r.getJSONArray("groups");
            account.edit().putString("groups",a.toString()).apply();
            Alerts.check(this,account,a);
            msg.setText(a.length()==0?"Start a household or join one with a link.":"Tap a group to open its list.");
            groupRows(list,a);
        });
    }
    void groupRows(LinearLayout list,JSONArray a){
        list.removeAllViews();
        for(int i=0;i<a.length();i++){
            JSONObject r=a.optJSONObject(i);String id=r.optString("room"),label=r.optString("title");
            boolean admin=r.optBoolean("admin"),allow=r.optBoolean("invite");
            LinearLayout card=put(list,line(true),10,false);
            card.setPadding(dp(12),dp(10),dp(12),dp(12));card.setBackground(bg(WHITE,20));
            put(card,button(label,SOFT,v->selectRoom(id,label)),0,false);
            if(admin||allow)put(card,button("Share invitation",PAPER,v->sendLink(Cloud.obj("action","invite","room",id))),6,false);
            if(admin){
                Switch sw=put(card,new Switch(this),6,false);sw.setText("Members can invite");sw.setChecked(allow);sw.setMinHeight(dp(46));
                sw.setOnClickListener(v->{sw.setChecked(allow);call(Cloud.obj("action","policy","room",id,"allow",!allow),reply->screen(1));});
            }
        }
    }
    final android.os.Handler timer=new android.os.Handler(android.os.Looper.getMainLooper());
    final Runnable tick=new Runnable(){public void run(){
        if(started){sync();timer.postDelayed(this,9000);}
    }};
    void sync(){
        if(!started||me.isEmpty()||room.isEmpty()||loading||tab!=0||busy)return;
        String id=room,user=me,k=key(),snapshot=account.getString(key(),"[]");
        long rev=account.getLong("rev."+room,-1);
        boolean dirty=account.getBoolean("dirty."+id,false);
        loading=true;
        Cloud.IO.execute(()->{
            try{
                JSONObject p=Cloud.obj("action",dirty?"save":"read","room",id,"rev",rev);
                if(dirty)p.put("items",new JSONArray(snapshot));
                JSONObject r=cloud.rpc(p);
                runOnUiThread(()->{
                    loading=false;
                    if(isDestroyed()||!me.equals(user))return;
                    if(dirty&&!r.optBoolean("conflict")){
                        account.edit().putLong("rev."+id,r.optLong("rev"))
                            .putBoolean("dirty."+id,!snapshot.equals(account.getString(k,"[]"))).apply();
                    }
                    if(!room.equals(id)||tab!=0)return;
                    if(r.optBoolean("conflict")){
                        archive("Unsynced copy · "+title,encode());
                        tip("Another member edited this list. Your version is in History. Restore the items you want.");
                    }
                    if(r.has("items")&&(!dirty||r.optBoolean("conflict"))){
                        if(!dirty&&account.getBoolean("dirty."+id,false))return;
                        if(!dirty&&rev>=0&&!r.optBoolean("mine"))tip("Shopping list updated");
                        undo=null;decode(r.optString("items","[]"));
                        account.edit().putLong("rev."+id,r.optLong("rev")).putBoolean("dirty."+id,false).putString(k,encode()).apply();
                        render();
                    }
                    if(status!=null)status.setText(account.getBoolean("dirty."+id,false)?"Saving changes…":"Synced · "+title);
                });
            }catch(Exception ex){runOnUiThread(()->{loading=false;if(status!=null&&room.equals(id))status.setText("Not synced · tap to retry");});}
        });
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
                    selectRoom("","");undo=encode();ArrayList<Item> old=new ArrayList<>(items);decode(data);
                    for(Item it:items)it.picked=false;
                    items.addAll(0,old);save();
                })),0,true);
                put(row,button("Delete",SOFT,v->confirm("Delete history?",date,()->{account.edit().remove(k).apply();screen(2);})),5,false);
            }catch(Exception ignored){}
        }
    }
    void changePassword(){
        EditText password=input("New password","");
        password.setInputType(129);password.setSaveEnabled(false);
        new AlertDialog.Builder(this).setTitle("Choose a new password").setView(password)
            .setNegativeButton("Cancel",null).setPositiveButton("Save",(dialog,which)->{
                String value=password.getText().toString();
                if(value.length()<8){tip("Choose at least 8 characters");return;}
                request(()->cloud.request("/auth/v1/user",Cloud.obj("password",value),cloud.prefs.getString("access","")),r->tip("Password updated"));
            }).show();
    }
    void languageButton(){
        action(languages[lang]+"   ▾",SOFT,v->new AlertDialog.Builder(this).setTitle("Language").setItems(languages,(d,i)->{
            prefs.edit().putInt("language",i).apply();recreate();
        }).show());
    }
    void settings(){
        heading(profile());sub(cloud.prefs.getString("email",""));
        action("Shopping name · "+author(),SOFT,v->prompt("Name other shoppers see",n->{account.edit().putString("display",n.substring(0,Math.min(36,n.length()))).apply();screen(3);}));
        String photo=account.getString("photo","");
        if(!photo.isEmpty())showPhoto(page,photo,104);
        action("Choose profile picture",SOFT,v->pick(true));
        if(!photo.isEmpty())action("Remove picture",WHITE,v->setProfile(""));
        languageButton();
        action(dark?tr("Light mode|ஒளி முறை|लाइट मोड|ಬೆಳಕಿನ ಮೋಡ್|లైట్ మోడ్|ലൈറ്റ് മോഡ്"):tr("Dark mode|இருள் முறை|डार्क मोड|ಡಾರ್ಕ್ ಮೋಡ್|డార్క్ మోడ్|ഡാർക്ക് മോഡ്"),WHITE,v->{
            prefs.edit().putBoolean("dark",!dark).apply();recreate();
        });
        boolean notify=account.getBoolean("alerts",false);
        action(notify?"Turn off notifications":"Notify me of group changes",SOFT,v->{
            if(!notify&&android.os.Build.VERSION.SDK_INT>=33&&checkSelfPermission("android.permission.POST_NOTIFICATIONS")!=0){
                requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"},23);return;
            }
            notifications(!notify);
        });
        sub("Background checks are periodic. Open a group for faster updates.");
        action("Change password",WHITE,v->changePassword());
        action("Sign out",GOLD,v->confirm("Sign out?","Local lists stay on this phone for your next sign-in.",()->{
            if(busy||loading){tip("Please wait for sync to finish.");return;}
            Alerts.schedule(this,false);
            String token=cloud.prefs.getString("access","");
            cloud.prefs.edit().clear().apply();
            Cloud.IO.execute(()->{try{cloud.request("/auth/v1/logout?scope=local",new JSONObject(),token);}catch(Exception ignored){}});
            openAccount();recreate();
        }));
        sub("Mom’s List   •   A product of Vyomantra Technologies");
    }
    void notifications(boolean on){
        account.edit().putBoolean("alerts",on).apply();Alerts.schedule(this,on);screen(3);
    }
    public void onRequestPermissionsResult(int code,String[] p,int[] g){
        super.onRequestPermissionsResult(code,p,g);
        if(code==23)notifications(g.length>0&&g[0]==0);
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
        call(Cloud.obj("action","profile","photo",data),r->{account.edit().putString("photo",data).apply();screen(3);});
    }
    void pick(boolean avatar){
        sharing=true;
        try{startActivityForResult(new Intent(Intent.ACTION_GET_CONTENT).setType("image/*").addCategory(Intent.CATEGORY_OPENABLE),avatar?71:72);}
        catch(ActivityNotFoundException e){tip("Photo picker unavailable");}
    }
    @Override protected void onActivityResult(int code,int result,Intent data){
        super.onActivityResult(code,result,data);
        if(result!=RESULT_OK||data==null||data.getData()==null||me.isEmpty())return;
        android.net.Uri uri=data.getData();String who=me;
        if(!"content".equals(uri.getScheme()))return;
        Cloud.IO.execute(()->{
            try{
                BitmapFactory.Options o=new BitmapFactory.Options();o.inJustDecodeBounds=true;
                try(java.io.InputStream in=getContentResolver().openInputStream(uri)){BitmapFactory.decodeStream(in,null,o);}
                int size=code==71?256:480;
                o.inJustDecodeBounds=false;o.inSampleSize=1;
                while(Math.max(o.outWidth,o.outHeight)/o.inSampleSize>size)o.inSampleSize*=2;
                Bitmap pic;
                try(java.io.InputStream in=getContentResolver().openInputStream(uri)){pic=BitmapFactory.decodeStream(in,null,o);}
                java.io.ByteArrayOutputStream out=new java.io.ByteArrayOutputStream();
                pic.compress(Bitmap.CompressFormat.JPEG,70,out);pic.recycle();
                if(out.size()>108000)throw new java.io.IOException();
                String payload=android.util.Base64.encodeToString(out.toByteArray(),android.util.Base64.NO_WRAP);
                runOnUiThread(()->{if(isDestroyed()||!who.equals(me))return;
                    if(code==71)setProfile(payload);
                    else{draftPhoto=payload;commentDialog();}
                });
            }catch(Exception e){runOnUiThread(()->tip("Choose a smaller JPEG or PNG photo."));}
        });
    }
    void showPhoto(LinearLayout parent,String data,int size){
        try{
            if(data.length()>150000)return;
            byte[] b=android.util.Base64.decode(data,0);
            BitmapFactory.Options o=new BitmapFactory.Options();o.inJustDecodeBounds=true;
            BitmapFactory.decodeByteArray(b,0,b.length,o);
            if(o.outWidth>512||o.outHeight>512||o.outWidth<=0||o.outHeight<=0)return;
            ImageView view=put(parent,new ImageView(this),8,false);
            view.getLayoutParams().height=dp(size);
            view.setImageBitmap(BitmapFactory.decodeByteArray(b,0,b.length));
            view.setContentDescription("Photo");
        }catch(Exception ignored){}
    }
    String draft="";
    void commentDialog(){
        LinearLayout p=line(true);p.setPadding(dp(16),dp(8),dp(16),dp(10));
        if(!draftPhoto.isEmpty())showPhoto(p,draftPhoto,160);
        EditText comment=put(p,input("Add a note for the shopper",draft),4,false);
        new AlertDialog.Builder(this).setTitle("Comment or photo").setView(p)
            .setNegativeButton("Cancel",(d,w)->{draft="";draftPhoto="";})
            .setNeutralButton("Photo",(d,w)->{draft=comment.getText().toString();pick(false);})
            .setPositiveButton("Post",(d,w)->{
                String note=comment.getText().toString().trim();if(note.isEmpty()&&draftPhoto.isEmpty())return;
                undo=encode();Item it=new Item(note,"","note",false);it.photo=draftPhoto;it.by=author();items.add(it);
                draft="";draftPhoto="";save();
            }).show();
    }
    String author(){return account.getString("display","Shopper "+me.substring(0,Math.min(4,me.length())));}
    void finishTrip(){
        confirm("Finish shopping?","Save this trip on your phone and clear the active list"+(room.isEmpty()?".":" for everyone."),()->{
            archive(room.isEmpty()?myList():title,encode());undo=encode();items.clear();save();
        });
    }
    final ArrayList<String[]> products=new ArrayList<>();
    final HashMap<String,String> icons=new HashMap<>();
    final android.util.LruCache<String,Bitmap> images=new android.util.LruCache<>(48);
    String norm(String s){return s.trim().toLowerCase(Locale.ROOT);}
    void loadCatalog(){
        Cloud.IO.execute(()->{
            ArrayList<String[]> records=new ArrayList<>();
            try(java.io.BufferedReader br=new java.io.BufferedReader(new java.io.InputStreamReader(getAssets().open("product-icons/icon-manifest.csv"),"UTF-8"))){
                br.readLine();
                String row;while((row=br.readLine())!=null){
                    String[] c=row.split(",");if(c.length==3)records.add(c);
                }
                HashSet<String> present=new HashSet<>(Arrays.asList(getAssets().list("product-icons")));
                runOnUiThread(()->{
                    products.addAll(records);
                    for(String[] r:records)if(present.contains(r[2]))icons.put(norm(r[1]),r[2]);
                    if(!icons.isEmpty()&&!me.isEmpty()&&tab==0)render();
                });
            }catch(Exception e){runOnUiThread(()->tip("Catalogue unavailable"));}
        });
    }
    android.graphics.drawable.Drawable art(String s){
        String file=icons.get(norm(s));android.graphics.drawable.Drawable icon=getDrawable(R.drawable.basket);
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
    static final String[][] QUICK={
        {"Rice","அரிசி","चावल","ಅಕ್ಕಿ","బియ్యం","അരി","arisi chawal akki biyyam ari"},
        {"Milk","பால்","दूध","ಹಾಲು","పాలు","പാൽ","paal doodh haalu palu"},
        {"Toor dal","துவரம் பருப்பு","अरहर दाल","ತೊಗರಿ ಬೇಳೆ","కంది పప్పు","തുവര പരിപ്പ്","thuvaram paruppu arhar"},
        {"Tomato","தக்காளி","टमाटर","ಟೊಮೇಟೊ","టమాటా","തക്കാളി","thakkali tamatar"},
        {"Onion","வெங்காயம்","प्याज","ಈರುಳ್ಳಿ","ఉల్లిపాయ","ഉള്ളി","vengayam pyaz"},
        {"Wheat atta","கோதுமை மாவு","आटा","ಗೋಧಿ ಹಿಟ್ಟು","గోధుమ పిండి","ഗോതമ്പ് പൊടി","gothumai"},
        {"Sugar","சர்க்கரை","चीनी","ಸಕ್ಕರೆ","చక్కెర","പഞ്ചസാര","sakkarai cheeni"},
        {"Salt","உப்பு","नमक","ಉಪ್ಪು","ఉప్పు","ഉപ്പ്","uppu namak"},
        {"Cooking oil","சமையல் எண்ணெய்","तेल","ಎಣ್ಣೆ","నూనె","എണ്ണ","ennai tel"},
        {"Potato","உருளைக்கிழங்கு","आलू","ಆಲೂಗಡ್ಡೆ","బంగాళాదుంప","ഉരുളക്കിഴങ്ങ്","aloo urulai"},
        {"Tea powder","தேயிலை","चाय पत्ती","ಚಹಾ ಪುಡಿ","టీ పొడి","ചായപ്പൊടി","chai"},
        {"Bread","பிரெட்","ब्रेड","ಬ್ರೆಡ್","బ్రెడ్","ബ്രെഡ്",""},
        {"Soap","சோப்பு","साबुन","ಸಾಬೂನು","సబ్బు","സോപ്പ്","sabun"},
        {"Detergent","சலவைத் தூள்","डिटर्जेंट","ಡಿಟರ್ಜೆಂಟ್","డిటర్జెంట్","ഡിറ്റർജന്റ്",""}};
    void choose(String s){
        name.setText(s);qty.setText("");unit.setSelection(0);
        for(int i=0;i<QUICK.length;i++)if(QUICK[i][0].equals(s)){
            name.setText(QUICK[i][lang]);unit.setSelection(i==1||i==8?3:i>10?0:1);break;
        }
        qty.requestFocus();
    }
    void browse(){
        if(products.isEmpty()){tip("Loading catalogue…");return;}
        Dialog d=new Dialog(this);LinearLayout panel=line(true);panel.setPadding(dp(14),dp(12),dp(14),dp(12));
        panel.setBackgroundColor(PAPER);
        EditText search=put(panel,input(tr("Search products|தேடு|खोजें|ಹುಡುಕಿ|వెతకండి|തിരയുക"),""),0,false);
        Spinner categories=put(panel,new Spinner(this),6,false);
        LinkedHashSet<String> names=new LinkedHashSet<>();names.add("All categories");
        for(String[] r:products)names.add(r[0]);
        categories.setAdapter(new ArrayAdapter<String>(this,android.R.layout.simple_spinner_dropdown_item,new ArrayList<>(names)));
        categories.setMinimumHeight(dp(48));
        ListView list=put(panel,new ListView(this),5,true);
        ArrayList<String[]> filtered=new ArrayList<>();
        BaseAdapter adapter=new BaseAdapter(){
            public int getCount(){return filtered.size();}
            public Object getItem(int i){return filtered.get(i);}
            public long getItemId(int i){return i;}
            public View getView(int i,View v,ViewGroup parent){
                TextView row=v==null?label("",16,INK,false):(TextView)v;
                String[] r=filtered.get(i);row.setText(r[1]+"\n"+r[0]);row.setPadding(8,dp(9),8,dp(9));decorate(row,r[1]);return row;
            }
        };
        list.setAdapter(adapter);
        Runnable filter=()->{
            filtered.clear();String query=norm(search.getText().toString());
            HashSet<String> matches=new HashSet<>();
            if(!query.isEmpty())for(String[] q:QUICK)if(norm(Arrays.toString(q)).contains(query))matches.add(q[0]);
            for(String[] r:products)if((categories.getSelectedItemPosition()<=0||r[0].equals(categories.getSelectedItem()))&&
                (query.isEmpty()||norm(r[1]).contains(query)||matches.contains(r[1])))filtered.add(r);
            adapter.notifyDataSetChanged();list.setSelection(0);
        };
        search.addTextChangedListener(new android.text.TextWatcher(){
            public void beforeTextChanged(CharSequence s,int a,int b,int c){}
            public void onTextChanged(CharSequence s,int a,int b,int c){search.removeCallbacks(filter);search.postDelayed(filter,120);}
            public void afterTextChanged(android.text.Editable s){}
        });
        categories.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener(){
            public void onItemSelected(AdapterView<?> a,View v,int i,long id){filter.run();}
            public void onNothingSelected(AdapterView<?> a){}
        });
        list.setOnItemClickListener((p,v,i,id)->{choose(filtered.get(i)[1]);d.dismiss();});
        put(panel,button("Close",SOFT,v->d.dismiss()),6,false);
        filter.run();d.setContentView(panel);d.show();d.getWindow().setLayout(-1,-1);
    }

    void basket(){
        LinearLayout h=put(page,line(false),0,false);
        TextView brand=put(h,label("Mom’s List",27,INK,true),0,true);brand.setTypeface(Typeface.SERIF,Typeface.BOLD);
        put(h,button(languages[lang],SOFT,v->new AlertDialog.Builder(this).setItems(languages,(d,i)->{
            prefs.edit().putInt("language",i).apply();recreate();
        }).show()),4,false);
        if(!room.isEmpty()){status=sub("Syncing · "+title);status.setOnClickListener(v->sync());}
        LinearLayout hero=put(page,line(false),12,false);
        hero.setPadding(dp(16),dp(9),dp(10),dp(9));
        hero.setBackground(bg(GREEN,24));
        LinearLayout info=put(hero,line(true),0,true);
        TextView caption=put(info,label(room.isEmpty()?myList():title,12,GOLD,true),0,false);
        caption.setLetterSpacing(.1f);
        counter=put(info,label("",17,WHITE,true),5,false);
        ImageView art=put(hero,new ImageView(this),8,false);
        art.setImageResource(R.drawable.basket);
        art.getLayoutParams().height=dp(72);art.getLayoutParams().width=dp(72);
        bar=put(info,new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal),6,false);
        bar.setProgressTintList(android.content.res.ColorStateList.valueOf(0xffffc458));
        bar.setProgressBackgroundTintList(android.content.res.ColorStateList.valueOf(0xff43816a));
        LinearLayout form=put(page,line(true),12,false);
        form.setPadding(dp(12),dp(12),dp(12),dp(12));
        form.setBackground(bg(WHITE,22));form.setElevation(dp(2));
        
        name=put(form,input(tr("Item, e.g. Toor dal|பொருள், எ.கா. அரிசி|सामान, जैसे अरहर दाल|ಉದಾ. ತೊಗರಿ ಬೇಳೆ|ఉదా. కంది పప్పు|ഉദാ. തുവര പരിപ്പ്"),""),0,false);
        LinearLayout fields=put(form,line(false),8,false);
        qty=put(fields,input(tr("Qty|அளவு|मात्रा|ಪ್ರಮಾಣ|పరిమాణం|അളവ്"),""),0,true);
        qty.setInputType(InputType.TYPE_CLASS_NUMBER|InputType.TYPE_NUMBER_FLAG_DECIMAL);
        unit=put(fields,units("pcs"),4,false);
        put(fields,button(tr("+ Add|+ சேர்|+ जोड़ें|+ ಸೇರಿಸಿ|+ చేర్చు|+ ചേർക്കുക"),GREEN,v->addItem()),4,false);
        name.setTextDirection(View.TEXT_DIRECTION_FIRST_STRONG);
        name.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_NEXT);
        name.setOnEditorActionListener((v,id,event)->{qty.requestFocus();return true;});
        qty.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_DONE);
        qty.setOnEditorActionListener((v,id,event)->{
            if(event==null||event.getAction()==KeyEvent.ACTION_UP)addItem();
            return true;
        });
        put(page,label(tr("Quick picks|விரைவு தேர்வு|झटपट चुनें|ತ್ವರಿತ ಆಯ್ಕೆ|త్వరిత ఎంపిక|വേഗം തിരഞ്ഞെടുക്കാം"),15,MUTED,true),16,false);
        HorizontalScrollView shortcuts=put(page,new HorizontalScrollView(this),6,false);
        shortcuts.setHorizontalScrollBarEnabled(false);
        LinearLayout chips=line(false); shortcuts.addView(chips);

        for(String[] q:QUICK){
            Button chip=put(chips,button(q[lang],GOLD,v->choose(q[0])),chips.getChildCount()==0?0:7,false);
            decorate(chip,q[0]);
        }
        LinearLayout opts=put(page,line(false),10,false);
        put(opts,button(tr("Catalogue|பொருட்கள்|उत्पाद|ಉತ್ಪನ್ನಗಳು|వస్తువులు|ഉൽപ്പന്നങ്ങൾ"),SOFT,v->browse()),0,true);
        put(opts,button(tr("Note + photo|குறிப்பு + படம்|नोट + फोटो|ಟಿಪ್ಪಣಿ + ಚಿತ್ರ|గమనిక + ఫోటో|കുറിപ്പ് + ചിത്രം"),SOFT,v->commentDialog()),6,true);
        rows=put(page,line(true),10,false);
        tools=put(page,line(true),0,false);
        put(tools,button(tr("Share|பகிர்|साझा करें|ಹಂಚಿಕೊಳ್ಳಿ|పంచుకోండి|പങ്കിടുക"),GREEN,v->share()),14,false);
        put(tools,button(tr("Finish trip|முடி|समाप्त|ಮುಗಿಸಿ|ముగించు|പൂർത്തിയാക്കുക"),SOFT,v->finishTrip()),8,false);
        LinearLayout actions=put(tools,line(false),8,false);
        put(actions,button(tr("Clear picked|எடுத்ததை நீக்கு|खरीदा हटाएँ|ತೆಗೆದುಕೊಂಡವು ತೆಗೆದುಹಾಕಿ|కొన్నవి తొలగించు|എടുത്തവ നീക്കുക"),SOFT,v->clear(true)),0,true);
        put(actions,button(tr("Clear all|அனைத்தையும் நீக்கு|सब हटाएँ|ಎಲ್ಲ ತೆರವುಗೊಳಿಸಿ|అన్నీ తొలగించు|എല്ലാം മായ്ക്കുക"),WHITE,v->clear(false)),8,true);
        restore=put(page,button(tr("Undo last change|முந்தைய நிலைக்குத் திரும்பு|पिछला बदलाव हटाएँ|ಕೊನೆಯ ಬದಲಾವಣೆ ರದ್ದು|మార్పు రద్దు|മാറ്റം പഴയപടിയാക്കുക"),GOLD,v->{
            if(undo!=null){decode(undo);undo=null;save();}
        }),8,false);
        render();
    }
    String encode(){
        JSONArray all=new JSONArray();
        for(Item i:items)all.put(new JSONArray().put(i.name).put(i.qty).put(i.unit).put(i.picked).put(i.photo).put(i.by).put(i.pickedBy));
        return all.toString();
    }
    void decode(String json){
        try{
            JSONArray all=new JSONArray(json);
            ArrayList<Item> loaded=new ArrayList<>();
            for(int n=0;n<all.length();n++){
                JSONArray a=all.getJSONArray(n);
                Item it=new Item(a.getString(0),a.getString(1),a.getString(2),a.getBoolean(3));
                it.photo=a.optString(4,"");it.by=a.optString(5,"");it.pickedBy=a.optString(6,"");loaded.add(it);
            }
            items.clear();items.addAll(loaded);
        }catch(JSONException e){tip(t("Could not read saved list.","பட்டியலைத் திறக்க முடியவில்லை."));}
    }
    void save(){
        String value=encode();
        if(items.size()>600||value.getBytes(java.nio.charset.StandardCharsets.UTF_8).length>2200000){
            decode(account.getString(key(),"[]"));tip("List is too large. Remove some photos or finish the trip.");render();return;
        }
        account.edit().putString(key(),value).putBoolean("dirty."+room,!room.isEmpty()).apply();render();sync();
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
        if(!valid(name,qty))return;
        if(!room.isEmpty()&&account.getLong("rev."+room,-1)==-1){tip("Wait for this group to load first.");sync();return;}
        undo=encode();
        items.add(new Item(name.getText().toString().trim(),amount(qty),unit.getSelectedItem().toString(),false));
        items.get(items.size()-1).by=author();
        name.setText(""); qty.setText(""); unit.setSelection(0);
        ((android.view.inputmethod.InputMethodManager)getSystemService(INPUT_METHOD_SERVICE))
            .hideSoftInputFromWindow(name.getWindowToken(),0);
        name.clearFocus();qty.clearFocus();save();
    }
    void render(){
        rows.removeAllViews();int count=0;
        int total=0;for(Item i:items)if(!i.unit.equals("note")){total++;if(i.picked)count++;}
        counter.setText(total==0?tr("What do we need?|இன்று என்ன வாங்கலாம்?|क्या चाहिए?|ಏನು ಬೇಕು?|ఏం కావాలి?|എന്തു വേണം?"):
             (lang==0?count+" of "+total+" picked":count+" / "+total)+(count==total?t("  ·  All done!","  ·  முடிந்தது!"):""));
        bar.setMax(Math.max(1,total));bar.setProgress(count);
        tools.setVisibility(items.isEmpty()?View.GONE:View.VISIBLE);
        restore.setVisibility(undo==null?View.GONE:View.VISIBLE);
        if(items.isEmpty()){
            TextView bloom=put(rows,label("✦   ♡   ✦",23,0xffac5919,true),14,false);
            bloom.setGravity(Gravity.CENTER);
            bloom.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            put(rows,label(tr("Your basket is empty|கூடை காலியாக உள்ளது|आपकी टोकरी खाली है|ಬುಟ್ಟಿ ಖಾಲಿಯಾಗಿದೆ|మీ బుట్ట ఖాళీగా ఉంది|കൂട ശൂന്യമാണ്"),20,GREEN,true),12,false).setGravity(Gravity.CENTER);
            put(rows,label(tr("Pick a favourite above or enter your first item.|மேலே தேர்வு செய்யவும் அல்லது பொருளை உள்ளிடவும்.|सामान चुनें या नाम लिखें।|ಆಯ್ಕೆ ಮಾಡಿ ಅಥವಾ ಹೆಸರು ಬರೆಯಿರಿ.|వస్తువు ఎంచుకోండి లేదా పేరు రాయండి.|തിരഞ്ഞെടുക്കുക അല്ലെങ്കിൽ പേര് നൽകുക."),15,MUTED,false),6,false).setGravity(Gravity.CENTER);
        }
        for(boolean picked:new boolean[]{false,true})for(Item i:items){
            if(i.picked!=picked)continue;
            LinearLayout row=put(rows,line(false),8,false);
            row.setBackground(bg(picked?SOFT:WHITE,18));row.setElevation(dp(1));
            row.setPadding(dp(8),dp(6),dp(8),dp(6));
            if(i.unit.equals("note")){
                LinearLayout msg=put(row,line(true),4,true);
                put(msg,label(i.by,13,GREEN,true),2,false);
                if(!i.name.isEmpty())put(msg,label(i.name,16,INK,false),3,false);
                if(!i.photo.isEmpty())showPhoto(msg,i.photo,145);
                put(row,button("×",PAPER,v->{undo=encode();items.remove(i);save();}),4,false).setContentDescription("Remove note");
                continue;
            }
            CheckBox box=put(row,new CheckBox(this),0,true);
            box.setTextDirection(View.TEXT_DIRECTION_FIRST_STRONG);box.setText(i.name+"\n"+i.qty+" "+i.unit+(room.isEmpty()?"":("\n"+i.by+(picked?"  ✓ "+i.pickedBy:""))));box.setTextSize(16);decorate(box,i.name);
            box.setTextColor(picked?MUTED:INK); box.setMinHeight(dp(54));box.setChecked(picked);
            box.setButtonTintList(android.content.res.ColorStateList.valueOf(GREEN));
            if(picked)box.setPaintFlags(box.getPaintFlags()|Paint.STRIKE_THRU_TEXT_FLAG);
            box.setOnClickListener(v->{undo=encode();i.picked=box.isChecked();i.pickedBy=i.picked?author():"";save();});
            put(row,button(tr("Edit|திருத்து|बदलें|ತಿದ್ದು|మార్చు|തിരുത്തുക"),PAPER,v->edit(i)),6,false).setContentDescription(t("Edit ","திருத்து ")+i.name);
        }
    }
    void edit(Item i){
        LinearLayout panel=line(true);panel.setPadding(dp(20),dp(8),dp(20),0);
        EditText n=put(panel,input(tr("Item|பொருள்|सामान|ವಸ್ತು|వస్తువు|സാധനം"),i.name),0,false);
        EditText q=put(panel,input(tr("Quantity|அளவு|मात्रा|ಪ್ರಮಾಣ|పరిమాణం|അളവ്"),i.qty),6,false);
        q.setInputType(InputType.TYPE_CLASS_NUMBER|InputType.TYPE_NUMBER_FLAG_DECIMAL);
        Spinner u=put(panel,units(i.unit),4,false);
        AlertDialog dialog=new AlertDialog.Builder(this).setTitle(tr("Edit item|பொருளைத் திருத்து|सामान बदलें|ವಸ್ತು ತಿದ್ದು|వస్తువును మార్చు|സാധനം തിരുത്തുക")).setView(panel)
            .setNegativeButton(tr("Cancel|ரத்து|रद्द करें|ರದ್ದು|రద్దు|റദ്ദാക്കുക"),null).setNeutralButton(tr("Delete|நீக்கு|हटाएँ|ಅಳಿಸಿ|తొలగించు|നീക്കുക"),(d,w)->{
                undo=encode();items.remove(i);save();
            }).setPositiveButton(tr("Save|சேமி|सहेजें|ಉಳಿಸಿ|సేవ్|സംരക്ഷിക്കുക"),null).show();
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{
            if(!valid(n,q))return;
            undo=encode();i.name=n.getText().toString().trim();i.qty=amount(q);
            i.unit=u.getSelectedItem().toString();dialog.dismiss();save();
        });
    }
    void clear(boolean pickedOnly){
        if(items.isEmpty())return;
        if(pickedOnly){
            if(bar.getProgress()==0){tip(t("No picked items yet","இன்னும் எதுவும் எடுக்கவில்லை"));return;}
            undo=encode();
            for(int k=items.size()-1;k>=0;k--)if(items.get(k).picked)items.remove(k);
            save();
        }else new AlertDialog.Builder(this).setTitle(tr("Clear the entire list?|அனைத்தையும் நீக்கவா?|पूरी सूची हटाएँ?|ಇಡೀ ಪಟ್ಟಿ ಅಳಿಸಬೇಕೇ?|మొత్తం జాబితాను తొలగించాలా?|ലിസ്റ്റ് മുഴുവൻ നീക്കണോ?"))
            .setMessage(t("This removes all "+items.size()+" items, including anything still to buy.","வாங்க வேண்டியவை உட்பட அனைத்தும் நீக்கப்படும்."))
            .setNegativeButton(tr("Keep list|வேண்டாம்|सूची रखें|ಪಟ್ಟಿ ಉಳಿಸಿ|జాబితా ఉంచు|ലിസ്റ്റ് സൂക്ഷിക്കുക"),null).setPositiveButton(t("Clear all","அனைத்தையும் நீக்கு"),(d,w)->{
                undo=encode();items.clear();save();
            }).show();
    }
    void share(){
        new AlertDialog.Builder(this).setTitle("Share a copy").setItems(new String[]{"One-use link · includes photos","Text only · works offline"},(d,k)->{
            if(k==0){
                try{sendLink(Cloud.obj("action","share","items",new JSONArray(encode())));}catch(Exception e){tip("Unable to share");}
            }else{
                StringBuilder out=new StringBuilder("Mom’s List");
                for(Item it:items)out.append("\n").append(it.unit.equals("note")?"Note: ":it.picked?"✓ ":"□ ").append(it.name).append(it.unit.equals("note")?"":" · "+it.qty+" "+it.unit);
                send(out.toString());
            }
        }).show();
    }
}
