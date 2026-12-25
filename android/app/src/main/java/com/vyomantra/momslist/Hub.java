package com.vyomantra.momslist;

import android.app.Dialog;
import android.graphics.*;
import android.graphics.drawable.*;
import android.text.TextUtils;
import android.view.*;
import android.widget.*;
import org.json.*;
import java.util.*;

/** Entry points shared by conversations, shopping and profiles. All data is scoped to a.account. */
final class Hub {
    final MainActivity a;
    final Chats chat;
    LinearLayout header,body,results,filters;
    EditText query;
    int filter,category;
    boolean privateOnly;
    int generation;
    Hub(MainActivity activity){a=activity;chat=a.chats;}
    String lists(){return a.tr("Lists|பட்டியல்கள்|सूचियाँ|ಪಟ್ಟಿಗಳು|జాబితాలు|ലിസ്റ്റുകൾ");}
    String contacts(){return a.tr("Contacts|தொடர்புகள்|संपर्क|ಸಂಪರ್ಕಗಳು|పరిచయాలు|കോൺടാക്റ്റുകൾ");}
    String mine(){return a.tr("My lists|என் பட்டியல்கள்|मेरी सूचियाँ|ನನ್ನ ಪಟ್ಟಿಗಳು|నా జాబితాలు|എന്റെ ലിസ്റ്റുകൾ");}
    String bought(){return a.tr("Bought|வாங்கியவை|खरीदा|ಖರೀದಿಸಿದ್ದು|కొన్నవి|വാങ്ങിയവ");}
    String todo(){return a.tr("To buy|வாங்க|खरीदना|ಖರೀದಿಸಿ|కొనాలి|വാങ്ങാൻ");}
    String newList(){return a.tr("New list|புதிய பட்டியல்|नई सूची|ಹೊಸ ಪಟ್ಟಿ|కొత్త జాబితా|പുതിയ ലിസ്റ്റ്");}
    static JSONArray array(JSONObject v,String key){JSONArray x=v.optJSONArray(key);return x==null?new JSONArray():x;}
    static JSONArray parse(String data){try{return new JSONArray(data);}catch(Exception e){return new JSONArray();}}
    void reset(){
        generation++;header=body=results=filters=null;query=null;
        a.page.setBackgroundColor(a.PAPER);a.page.setPadding(a.dp(16),a.dp(14),a.dp(16),a.dp(28));
        a.frame.setBackgroundColor(a.PAPER);a.scroll.setBackgroundColor(Color.TRANSPARENT);
        statusColor(false);
    }
    void statusColor(boolean solid){
        a.getWindow().setStatusBarColor(solid?a.BANNER:a.PAPER);
        View decor=a.getWindow().getDecorView();int flags=decor.getSystemUiVisibility();
        decor.setSystemUiVisibility(solid||a.dark?flags&~View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR:flags|View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR);
    }
    void shell(){
        a.page.removeAllViews();a.pad(a.page,0,0);a.page.setBackgroundColor(a.BANNER);
        a.frame.setBackgroundColor(a.BANNER);statusColor(true);
        header=a.put(a.page,a.line(true),0,false);header.setPadding(a.dp(19),a.dp(17),a.dp(19),a.dp(20));
        body=a.put(a.page,a.line(true),0,true);body.setBackground(a.curve());
        body.setGravity(Gravity.TOP);body.setPadding(a.dp(18),a.dp(18),a.dp(18),a.dp(22));
    }
    TextView single(TextView label){
        label.setSingleLine();label.setEllipsize(TextUtils.TruncateAt.END);return label;
    }
    TextView title(LinearLayout parent,String name){
        return a.heavy(a.put(parent,a.label(name,34,a.SNOW,true),0,false));
    }
    private final Map<Integer,Button> tabButtons=new LinkedHashMap<>();
    private int navLanguage=-1;
    int activeTab(int tab){return tab==0||tab==2?5:tab==1?6:tab;}
    int direction(int before,int after){
        List<Integer> order=Arrays.asList(4,5,6,3);
        return Integer.compare(order.indexOf(activeTab(after)),order.indexOf(activeTab(before)));
    }
    String navName(int id){return id==4?chat.title():id==5?lists():id==6?contacts():a.profile();}
    String navGlyph(int id){return id==4?"chat":id==5?"lists":id==6?"groups":"profile";}
    void navigation(int tab,boolean animate){
        a.nav.setBackgroundColor(a.PAPER);a.pad(a.nav,6,6);
        int active=activeTab(tab);
        if(a.nav.getChildCount()==0||navLanguage!=a.lang){
            a.nav.removeAllViews();tabButtons.clear();navLanguage=a.lang;
            for(int id:new int[]{4,5,-1,6,3}){
                if(id<0){
                    ImageButton add=a.put(a.nav,a.iconButton("plus",newList(),Color.WHITE,v->choose()),2,false);
                    a.square(add,56);a.ripple(add,a.bg(a.ACCENT,29));add.setImageDrawable(a.symbol("plus",Color.WHITE,30));
                    add.setElevation(a.dp(3));continue;
                }
                String name=navName(id);
                Button b=a.put(a.nav,a.link(name,v->{
                    if(id==5){category=0;privateOnly=false;}if(id==4)filter=0;
                    a.screen(id);
                }),0,true);
                b.setTextSize(12);b.setMaxLines(2);b.setEllipsize(TextUtils.TruncateAt.END);
                b.setContentDescription(name);b.setMinHeight(a.dp(60));a.pad(b,0,1);
                b.setGravity(Gravity.CENTER);
                float width=(a.getResources().getDisplayMetrics().widthPixels-a.dp(78))/4f;
                b.setTextScaleX(Math.min(1f,Math.max(.78f,width/b.getPaint().measureText(name))));
                tabButtons.put(id,b);
            }
            animate=false;
        }
        for(Map.Entry<Integer,Button> entry:tabButtons.entrySet()){
            int id=entry.getKey();Button b=entry.getValue();
            boolean on=active==id;
            if(b.getCompoundDrawables()[1]!=null&&b.isSelected()==on)continue;
            b.setSelected(on);b.setTextColor(on?a.INK:a.MUTED);
            Drawable glyph=a.symbol(navGlyph(id),on?a.NIGHT:a.MUTED,22);
            LayerDrawable icon=new LayerDrawable(new Drawable[]{a.bg(Color.TRANSPARENT,17),glyph});
            icon.setLayerInset(1,a.dp(15),a.dp(5),a.dp(15),a.dp(5));icon.setBounds(0,0,a.dp(52),a.dp(32));
            b.setCompoundDrawables(null,icon,null,null);b.setCompoundDrawablePadding(a.dp(3));
        }
        a.nav.select(tabButtons.get(active),animate);
    }
    int color(String seed){
        int[] colors={0xffad3379,0xff267160,0xff396cc4,0xff7650ba,0xffb3561e,0xff267d8e,0xffb03e52};
        return colors[(seed.hashCode()&Integer.MAX_VALUE)%colors.length];
    }
    View avatar(LinearLayout parent,String text,int size,boolean self){
        Bitmap pic=self?a.readPicture(a.account.getString("photo",""),256):null;
        View face;
        if(pic!=null){
            ImageView im=a.put(parent,new ImageView(a),0,false);im.setScaleType(ImageView.ScaleType.CENTER_CROP);
            im.setImageBitmap(pic);face=im;
        }else{
            String first=text.isEmpty()?"?":text.substring(0,text.offsetByCodePoints(0,1)).toUpperCase(Locale.ROOT);
            TextView t=a.heavy(a.put(parent,a.label(first,size*2/5,self?a.NIGHT:Color.WHITE,true),0,false));
            t.setGravity(Gravity.CENTER);face=t;
        }
        face.setBackground(a.bg(self?a.SUN:color(text),size));a.square(face,size);face.setClipToOutline(true);
        return face;
    }
    void ring(TextView v,int done,int total,int tint){
        v.setGravity(Gravity.CENTER);
        float ratio=total<=0?0:Math.max(0,Math.min(1f,done/(float)total));
        if(v.getBackground() instanceof ProgressRing){
            ProgressRing ring=(ProgressRing)v.getBackground();
            ring.update(ratio,tint);
        }else v.setBackground(new ProgressRing(ratio,tint));
    }
    final class ProgressRing extends Drawable {
        final Paint pen=new Paint(Paint.ANTI_ALIAS_FLAG);
        final RectF oval=new RectF();
        float ratio,target;
        int tint;
        android.animation.ValueAnimator motion;
        ProgressRing(float value,int color){ratio=target=value;tint=color;}
        void update(float value,int color){
            tint=color;
            if(value==target&&a.motion()){invalidateSelf();return;}
            if(motion!=null)motion.cancel();target=value;
            if(!a.motion()){ratio=value;invalidateSelf();return;}
            motion=android.animation.ValueAnimator.ofFloat(ratio,value);
            motion.setDuration(280);
            motion.setInterpolator(new android.view.animation.PathInterpolator(.2f,.8f,.2f,1f));
            motion.addUpdateListener(anim->{ratio=(float)anim.getAnimatedValue();invalidateSelf();});
            motion.start();
        }
        @Override public void draw(Canvas canvas){
            Rect r=getBounds();float pad=a.dp(3);
            pen.setStrokeWidth(a.dp(4));pen.setStyle(Paint.Style.STROKE);pen.setStrokeCap(Paint.Cap.ROUND);
            pen.setColor((tint&0xffffff)|0x38000000);
            canvas.drawCircle(r.exactCenterX(),r.exactCenterY(),Math.min(r.width(),r.height())/2f-pad,pen);
            pen.setColor(tint);oval.set(r.left+pad,r.top+pad,r.right-pad,r.bottom-pad);
            if(ratio>0)canvas.drawArc(oval,-90,360f*ratio,false,pen);
        }
        @Override public int getOpacity(){return PixelFormat.TRANSLUCENT;}
        @Override public void setAlpha(int alpha){}
        @Override public void setColorFilter(ColorFilter filter){}
    }
    TextView progress(LinearLayout p,int done,int total,int size){
        TextView v=a.put(p,a.label(done+"/"+total,total>99?10:14,a.INK,true),6,false);
        a.square(v,size);ring(v,done,total,a.GREEN);return v;
    }
    LinearLayout entry(LinearLayout parent,String title,String detail,String lock,Runnable action){
        return entry(parent,title,detail,lock,"",action);
    }
    LinearLayout entry(LinearLayout parent,String title,String detail,String lock,String user,Runnable action){
        LinearLayout row=a.put(parent,a.line(false),3,false);row.setMinimumHeight(a.dp(73));
        if(lock==null){if(user.isEmpty())avatar(row,title,53,false);else chat.info.avatar(row,title,53,user);}
        else{
            ImageView icon=a.put(row,new ImageView(a),0,false);a.square(icon,53);
            icon.setScaleType(ImageView.ScaleType.CENTER);icon.setBackground(a.bg(a.BANNER,28));icon.setImageDrawable(a.symbol(lock,Color.WHITE,23));
        }
        LinearLayout copy=a.put(row,a.line(true),13,true);
        single(a.put(copy,a.label(title,18,a.INK,true),0,false));
        if(!detail.isEmpty())single(a.put(copy,a.label(detail,14,a.MUTED,false),3,false));
        a.ripple(row,a.bg(0,16));row.setOnClickListener(v->action.run());return row;
    }
    String time(long stamp){
        if(stamp<=0)return "";
        Date date=new Date(stamp);
        return android.text.format.DateUtils.isToday(stamp)?android.text.format.DateFormat.getTimeFormat(a).format(date):
            android.text.format.DateUtils.formatDateTime(a,stamp,android.text.format.DateUtils.FORMAT_SHOW_DATE|android.text.format.DateUtils.FORMAT_ABBREV_MONTH);
    }
    ArrayList<JSONObject> contacts(boolean accepted){
        ArrayList<JSONObject> out=new ArrayList<>();
        JSONArray links=array(chat.directory,"links");
        for(int i=0;i<links.length();i++){JSONObject v=links.optJSONObject(i);if(v!=null&&v.optBoolean("accepted")==accepted)out.add(v);}
        return out;
    }
    String display(JSONObject person){
        String alias=a.account.getString("alias."+person.optString("user"),"");
        return alias.isEmpty()||person.optBoolean("group")?person.optString("title"):alias;
    }
    JSONObject latest(JSONObject item){
        JSONObject summaries=chat.directory.optJSONObject("latest");
        JSONObject last=summaries==null?null:summaries.optJSONObject(item.optString("id"));
        return last==null?new JSONObject():last;
    }
    void refresh(){
        int seq=++generation;
        chat.run(Cloud.obj("op","home"),v->{
            if(seq!=generation||!chat.thread.isEmpty())return;
            if(body!=null&&body.findViewWithTag("retry")!=null)body.removeView(body.findViewWithTag("retry"));
            chat.drawHome(v);
        },true,()->{
            if(seq!=generation||body==null||body.findViewWithTag("retry")!=null)return;
            a.put(body,a.link("Offline · Retry",b->a.screen(a.tab)),12,false).setTag("retry");
        });
    }
    void remember(JSONObject data){
        chat.directory=data;a.account.edit().putString("inbox",data.toString()).putString("handle",data.optString("handle")).apply();
    }
    void home(){
        shell();
        LinearLayout hello=a.put(header,a.line(false),0,false);
        LinearLayout left=a.put(hello,a.line(true),0,true);
        a.put(left,a.label(a.tr("Hi,|வணக்கம்,|नमस्ते,|ನಮಸ್ಕಾರ,|నమస్కారం,|ഹലോ,"),17,a.SNOW,false),0,false);
        String name=a.shoppingName().isEmpty()?a.firstName(a.fullName()):a.shoppingName();
        single(title(left,name.isEmpty()?"Mom’s List":name));
        View face=avatar(hello,name.isEmpty()?"M":name,52,true);face.setOnClickListener(b->a.screen(3));face.setContentDescription(a.profile());
        query=a.put(header,a.input(a.tr("Search chats and lists|அரட்டை அல்லது பட்டியல்|चैट और सूचियाँ खोजें|ಚಾಟ್ ಮತ್ತು ಪಟ್ಟಿಗಳು|చాట్లు, జాబితాలు|ചാറ്റും ലിസ്റ്റുകളും"),""),16,false);
        query.setBackground(a.bg(0x30000000,28));query.setTextColor(a.SNOW);query.setHintTextColor(0xeaffffff);
        a.withIcon(query,"search",Color.WHITE);a.pad(query,16,10);
        EditText search=query;
        a.watch(search,this::conversations);a.doneKey(search,()->a.keyboard(search));
        LinearLayout active=a.put(header,a.line(false),12,false);a.pad(active,12,9);a.ripple(active,a.bg(0x30000000,38));
        int total=0,done=0;for(MainActivity.Item item:a.items)if(!item.unit.equals("note")){total++;if(item.picked)done++;}
        String current=a.listTitle();
        TextView mark=a.put(active,a.label("",16,a.SNOW,true),0,false);a.square(mark,50);
        ring(mark,done,total,a.SUN);mark.setCompoundDrawables(null,a.symbol("basket",a.SNOW,22),null,null);mark.setPadding(0,a.dp(14),0,0);
        LinearLayout desc=a.put(active,a.line(true),11,true);
        single(a.put(desc,a.label(current,17,a.SNOW,true),0,false));
        a.put(desc,a.label(total==0?newList():done==total?bought():todo(),13,a.SNOW,false),1,false);
        a.heavy(a.put(active,a.label(done+"/"+total,20,a.SNOW,true),6,false));
        active.setOnClickListener(v->a.screen(0));active.setContentDescription("Open current list");
        filters=a.put(body,a.line(false),0,false);
        results=a.put(body,a.line(true),6,false);
        conversations();
    }
    void conversations(){
        if(query==null||results==null||a.tab!=4||!chat.thread.isEmpty())return;
        filters.removeAllViews();results.removeAllViews();
        String[] labels={a.tr("All|அனைத்தும்|सभी|ಎಲ್ಲ|అన్నీ|എല്ലാം"),a.tr("Unread|படிக்காதவை|अपठित|ಓದದವು|చదవనివి|വായിക്കാത്തവ"),lists()};
        for(int i=0;i<3;i++){
            int idx=i;boolean on=filter==i;
            Button b=a.put(filters,a.button(labels[i],on?a.INK:a.WASH,v->{filter=idx;conversations();}),i==0?0:7,false);
            a.ripple(b,a.bg(on?a.INK:a.WASH,24));b.setTextColor(on?a.PAPER:a.INK);b.setTextSize(a.lang==0?14:12);
            b.setSelected(on);a.pad(b,a.lang==0?17:9,7);
        }
        String key=a.value(query).toLowerCase(Locale.ROOT).replaceFirst("^@","");
        if(filter!=1&&mine().toLowerCase(Locale.ROOT).contains(key))
            entry(results,mine(),a.t("Private on this phone","இந்தச் சாதனத்தில் மட்டும்"),"lock",()->{category=0;privateOnly=true;a.screen(5);});
        if(filter!=1&&(!key.isEmpty()||filter==2)){
            for(String storage:a.account.getAll().keySet()){
                if(!storage.startsWith("title.local."))continue;
                String id=storage.substring(6),name=a.account.getString(storage,"");
                if(!name.toLowerCase(Locale.ROOT).contains(key))continue;
                entry(results,name,mine(),"lists",()->a.openLocal(id));
            }
        }
        ArrayList<JSONObject> rows=contacts(true);
        JSONArray groups=array(chat.directory,"groups");
        for(int i=0;i<groups.length();i++)rows.add(groups.optJSONObject(i));
        Collections.sort(rows,(x,y)->Long.compare(latest(y).optLong("time"),latest(x).optLong("time")));
        for(JSONObject data:rows){
            String title=display(data);JSONObject last=latest(data);
            boolean unread=last.optBoolean("unread"),group=data.optBoolean("group");
            if(filter==1&&!unread||filter==2&&!group||!(title+" "+data.optString("title")).toLowerCase(Locale.ROOT).contains(key))continue;
            LinearLayout row=entry(results,title,last.optString("body",group?"Shared list":"Start a conversation"),null,group?"":data.optString("user"),()->chat.open(data));
            LinearLayout end=a.put(row,a.line(true),5,false);
            a.put(end,a.label(time(last.optLong("time")),12,unread?a.GREEN:a.MUTED,unread),0,false);
            if(unread){
                TextView dot=a.put(end,a.label("",1,a.GREEN,false),4,false);a.square(dot,10);
                dot.setContentDescription("Unread");dot.setBackground(a.bg(a.GREEN,6));end.setGravity(Gravity.END);
            }
        }
        if(results.getChildCount()==0)a.centered(results,filter==1?"No unread chats":"No matches",15,a.MUTED,false,26);
        int requests=0;for(JSONObject d:contacts(false))if(d.optBoolean("incoming"))requests++;
        if(filter==0&&key.isEmpty()&&(rows.isEmpty()||requests>0))
            a.put(results,a.button(requests>0?"Contact requests · "+requests:a.t("Add a contact","தொடர்பைச் சேர்"),a.SOFT,b->a.screen(6)),12,false);
    }

    void register(){
        final int origin=a.tab;
        LinearLayout p=a.line(true);Dialog d=a.sheet(p);
        a.heavy(a.put(p,a.label("Choose a username",23,a.INK,true),0,false));
        a.put(p,a.label("Friends can find you without seeing your email. This name is permanent.",15,a.MUTED,false),6,false);
        EditText field=a.put(p,a.input("Username",""),16,false);a.limit(field,24);
        a.put(p,a.label("Start with a letter. Use 3–24 letters, numbers or underscores.",13,a.MUTED,false),7,false);
        Button submit=a.put(p,a.button("Create username",a.GREEN,b->{
            String h=a.value(field).toLowerCase(Locale.ROOT);
            if(!h.matches("[a-z][a-z0-9_]{2,23}")){field.setError("Try a name like shopper_25");return;}
            b.setEnabled(false);
            chat.run(Cloud.obj("op","register","handle",h),data->{
                d.dismiss();remember(data);a.screen(origin==3?3:6);chat.people.pending();
            },false,()->b.setEnabled(true));
        }),16,false);
        a.doneKey(field,submit::performClick);
        a.put(p,a.link(a.cancelText(),v->d.dismiss()),4,false);
    }
    void connect(){
        if(chat.people.handle().isEmpty())register();else chat.people.menu();
    }
    void addressBook(){
        shell();title(header,contacts());
        boolean joined=!chat.people.handle().isEmpty();
        Button add=a.put(header,a.button(joined?a.t("Add a contact","தொடர்பைச் சேர்"):"Choose a username",a.SUN,v->connect()),17,false);
        a.withIcon(add,joined?"groups":"profile",a.NIGHT);add.setTextColor(a.NIGHT);a.ripple(add,a.bg(a.SUN,30));add.setMinHeight(a.dp(56));add.setTextSize(17);
        ArrayList<JSONObject> requests=contacts(false);
        if(!requests.isEmpty()){
            a.put(body,a.label("Requests",18,a.INK,true),0,false);
            for(JSONObject d:requests){
                boolean in=d.optBoolean("incoming");String name=d.optString("title");
                LinearLayout row=entry(body,name,in?"Wants to connect":"Request sent",null,()->chat.safety(d.optString("user")));
                if(in)a.put(row,a.iconButton("check","Accept "+name,a.GREEN,b->chat.respond(d,"accept")),0,false);
                a.put(row,a.iconButton("close",in?"Decline":"Withdraw",a.DANGER,b->chat.respond(d,"decline")),0,false);
            }
        }
        a.put(body,a.label("On momlist",19,a.INK,true),4,false);
        for(JSONObject d:contacts(true)){
            LinearLayout row=entry(body,display(d),"@"+d.optString("title"),null,d.optString("user"),()->chat.info.contact(d));
            row.setOnLongClickListener(v->{chat.safety(d.optString("user"));return true;});
            a.put(row,a.iconButton("chat","Message "+d.optString("title"),a.GREEN,v->chat.open(d)),2,false);
        }
        if(contacts(true).isEmpty())a.put(body,a.label(joined?"Add friends by username, QR or verified contact.":"Pick a username to start chatting. You can shop without one.",15,a.MUTED,false),10,false);
    }
    void privacy(){
        LinearLayout box=a.card(body,14,0);
        a.setting(box,"photo","Profile photo visibility","",null,v->chat.info.photoSettings());
        TextView photoPrivacy=a.put(box,a.label("Your photo is private by default. Share it with accepted contacts and group members if you choose.",13,a.MUTED,false),0,false);a.pad(photoPrivacy,14,10);
        if(chat.people.handle().isEmpty()){
            a.setting(box,"profile","Choose a username","",null,v->register());return;
        }
        boolean discover=chat.directory.optBoolean("discover");
        a.setting(box,"lock","Let contacts find me","",discover,b->{
            b.setEnabled(false);
            chat.run(Cloud.obj("op","discover","enabled",!discover),r->{remember(r);if(a.tab==3)a.screen(3);},false,()->b.setEnabled(true));
        });
        TextView note=a.put(box,a.label("Allow a match on a verified email or phone number. Your details stay hidden.",13,a.MUTED,false),0,false);a.pad(note,14,10);
        JSONArray blocked=array(chat.directory,"blocked");
        for(int i=0;i<blocked.length();i++){
            JSONObject person=blocked.optJSONObject(i);
            a.setting(box,"profile","Unblock @"+person.optString("title"),"",null,b->
                chat.api(Cloud.obj("op","unblock","user",person.optString("user")),r->chat.api(Cloud.obj("op","home"),v->{remember(v);if(a.tab==3)a.screen(3);})));
        }
    }
    void choose(){
        LinearLayout p=a.line(true);Dialog d=a.sheet(p);
        View grip=a.put(p,new View(a),0,false);grip.setBackground(a.bg(a.EDGE,4));
        LinearLayout.LayoutParams lp=(LinearLayout.LayoutParams)grip.getLayoutParams();lp.width=a.dp(44);lp.height=a.dp(5);lp.gravity=Gravity.CENTER_HORIZONTAL;
        LinearLayout head=a.put(p,a.line(false),12,false);
        a.heavy(a.put(head,a.label(a.t("New list for…","யாருக்குப் பட்டியல்?"),23,a.INK,true),0,true));
        a.put(head,a.iconButton("close","Close",a.INK,v->d.dismiss()),0,false);
        entry(p,mine(),"Private on this phone","lock",()->{d.dismiss();create(null);});
        for(JSONObject person:contacts(true)){
            entry(p,display(person),"Shared with @"+person.optString("title"),null,person.optString("user"),()->{d.dismiss();create(person);});
        }
        entry(p,contacts(),"Add someone","profile",()->{d.dismiss();a.screen(6);});
        entry(p,a.groups(),"Open or create a group list","groups",()->{d.dismiss();a.screen(1);});
    }
    void create(JSONObject person){
        LinearLayout p=a.line(true);Dialog d=a.sheet(p);
        a.heavy(a.put(p,a.label(newList(),23,a.INK,true),0,false));
        a.put(p,a.label(person==null?"Only on this phone":"You and @"+person.optString("title")+" can both edit this list.",15,a.MUTED,false),6,false);
        EditText input=a.put(p,a.input("List name",""),12,false);a.limit(input,60);
        Button save=a.put(p,a.button(person==null?"Create list":"Create and share",a.GREEN,b->{
            String name=a.value(input);
            if(name.isEmpty()){input.setError("Enter a list name");return;}
            b.setEnabled(false);
            if(person==null){
                String key="local."+UUID.randomUUID();
                a.account.edit().putString("title."+key,name).putString("items."+key,"[]").putLong("changed."+key,System.currentTimeMillis()).apply();
                d.dismiss();a.openLocal(key);
            }else{
                d.setCancelable(false);
                chat.run(Cloud.obj("op","new_list","thread",person.optString("id"),"title",name),data->{
                    d.dismiss();String id=data.optString("room");
                    if(!id.isEmpty())a.selectRoom(id,name);
                },false,()->{d.setCancelable(true);b.setEnabled(true);});
            }
        }),15,false);
        a.doneKey(input,save::performClick);
        a.put(p,a.link(a.cancelText(),b->{if(save.isEnabled())d.dismiss();}),0,false);
    }
    static final class ListInfo {
        String key,title,by;int done,total;boolean sent,received,finished,local;long time;
        JSONArray icons=new JSONArray();
        void read(String data){
            done=total=0;icons=new JSONArray();JSONArray items=parse(data);
            for(int i=0;i<items.length();i++){
                JSONArray item=items.optJSONArray(i);
                if(item==null||"note".equals(item.optString(2)))continue;
                total++;if(item.optBoolean(3))done++;if(icons.length()<6)icons.put(item.optString(0));
            }
        }
    }
    ArrayList<ListInfo> summaries(){
        ArrayList<ListInfo> all=new ArrayList<>();
        Set<String> keys=a.account.getAll().keySet();
        for(String key:keys){
            if(!key.startsWith("trip.")&&!key.startsWith("items.local."))continue;
            ListInfo x=new ListInfo();x.finished=key.startsWith("trip.");x.local=true;
            if(x.finished){
                try{
                    JSONObject data=new JSONObject(a.account.getString(key,"{}"));x.key=key;x.time=Long.parseLong(key.substring(5));
                    x.title=data.getString("name");x.read(data.getString("items"));
                }catch(Exception bad){continue;}
            }else{
                x.key=key.substring(6);x.time=a.account.getLong("changed."+x.key,0);
                x.title=a.account.getString("title."+x.key,a.myList());x.read(a.account.getString(key,"[]"));
            }
            all.add(x);
        }
        ListInfo mine=new ListInfo();mine.key="";mine.title=a.myList();mine.local=true;
        mine.time=a.account.getLong("changed.",0);mine.read(a.account.getString("items.","[]"));all.add(mine);
        JSONArray data=parse(a.account.getString("list.index",a.account.getString("groups","[]")));
        for(int i=0;i<data.length();i++){
            JSONObject item=data.optJSONObject(i);if(item==null)continue;
            ListInfo x=new ListInfo();x.key=item.optString("id",item.optString("room"));if(x.key.isEmpty())continue;
            x.title=item.optString("title");x.by=item.optString("by");x.time=item.optLong("time");
            x.sent=item.optBoolean("sent");x.received=item.optBoolean("received");
            x.total=item.optInt("total");x.done=item.optInt("done");x.icons=array(item,"icons");
            if(a.account.getBoolean("dirty."+x.key,false)||!item.has("total")||a.account.getLong("rev."+x.key,-1)>item.optLong("rev"))
                x.read(a.account.getString("items."+x.key,"[]"));
            all.add(x);
        }
        Collections.sort(all,(x,y)->Long.compare(y.time,x.time));return all;
    }
    void index(){
        int seq=++generation;dashboard();
        chat.run(Cloud.obj("op","lists"),v->{
            if(seq!=generation||a.tab!=5||!v.has("lists"))return;
            String data=v.optString("lists");
            if(!data.equals(a.account.getString("list.index","[]"))){
                a.account.edit().putString("list.index",data).apply();dashboard();
            }
        },true,()->{if(seq==generation&&body!=null)a.put(body,a.link("Offline · Retry",v->index()),8,false);});
    }
    void stats(LinearLayout parent,int[] counts,String[] labels,boolean interactive){
        LinearLayout row=a.put(parent,a.line(false),18,false);
        for(int i=0;i<labels.length;i++){
            int id=i;boolean selected=interactive&&id==category;
            LinearLayout tile=a.put(row,a.line(true),i==0?0:6,true);
            a.ripple(tile,a.bg(selected?a.SUN:0x2d000000,20));a.pad(tile,1,9);
            int ink=selected?a.NIGHT:a.SNOW;
            a.heavy(a.centered(tile,String.valueOf(counts[i]),26,ink,true,0));
            TextView name=a.centered(tile,labels[i],13,ink,true,0);name.setMaxLines(2);
            float w=(a.getResources().getDisplayMetrics().widthPixels-a.dp(62))/((float)labels.length);
            name.setTextScaleX(Math.min(1f,Math.max(.75f,w/name.getPaint().measureText(labels[i]))));
            if(interactive){tile.setSelected(selected);tile.setOnClickListener(v->{category=id;privateOnly=false;dashboard();});}
        }
    }
    void dashboard(){
        shell();LinearLayout row=a.put(header,a.line(false),0,false);
        a.heavy(a.put(row,a.label(privateOnly?mine():lists(),34,a.SNOW,true),0,true));
        a.put(row,a.iconButton("history",a.history(),a.SNOW,b->a.screen(2)),0,false);
        ArrayList<ListInfo> all=summaries();int[] counts=new int[4];
        for(ListInfo x:all){
            if(x.finished){counts[3]++;continue;}
            if(!privateOnly||x.local)counts[0]++;if(x.sent)counts[1]++;if(x.received)counts[2]++;
        }
        stats(header,counts,new String[]{todo(),a.tr("Sent|அனுப்பியவை|भेजे|ಕಳಿಸಿದ|పంపినవి|അയച്ചവ"),a.tr("Received|பெற்றவை|प्राप्त|ಸ್ವೀಕೃತ|వచ్చినవి|ലഭിച്ചവ"),a.tr("Finished|முடிந்தவை|पूर्ण|ಮುಗಿದವು|పూర్తి|കഴിഞ്ഞവ")},true);
        if(privateOnly&&category==0){
            a.put(body,a.link("Show shared lists too",v->{privateOnly=false;dashboard();}),0,false);
        }
        for(ListInfo x:all){
            if(privateOnly&&category==0&&!x.local)continue;
            if(x.finished!=(category==3)||category==1&&!x.sent||category==2&&!x.received)continue;
            LinearLayout card=a.put(body,a.line(true),body.getChildCount()==0?0:12,false);
            a.pad(card,16,14);a.ripple(card,a.bg(a.WHITE,24));
            LinearLayout top=a.put(card,a.line(false),0,false);
            LinearLayout info=a.put(top,a.line(true),0,true);
            single(a.heavy(a.put(info,a.label(x.title,21,a.INK,true),0,false)));
            String line=x.finished?a.history():x.local?"Private":x.by.isEmpty()?a.groups():"@"+x.by;
            single(a.put(info,a.label(line+(x.time>0?" · "+time(x.time):""),14,a.MUTED,false),3,false));
            progress(top,x.done,x.total,54);
            if(x.icons.length()>0){
                LinearLayout icons=a.put(card,a.line(false),12,false);
                for(int j=0;j<x.icons.length();j++){
                    String name=x.icons.optString(j);
                    ImageView view=a.put(icons,new ImageView(a),j==0?0:-5,false);a.square(view,42);
                    a.pad(view,7,7);view.setBackground(a.border(a.WASH,a.WHITE,25));view.setImageDrawable(a.art(name));view.setContentDescription(name);
                }
            }
            card.setOnClickListener(v->{
                if(x.finished)a.trip(x.key);
                else if(x.local)a.openLocal(x.key);
                else a.selectRoom(x.key,x.title);
            });
        }
        if(counts[category]==0){
            a.centered(body,category==1?"No lists sent yet":category==2?"No lists received yet":"No finished trips yet",18,a.INK,true,32);
            if(category==1)a.put(body,a.button(newList(),a.SOFT,v->choose()),14,false);
        }
    }
    void profile(){
        shell();String name=a.fullName().isEmpty()?a.author():a.fullName();
        LinearLayout center=a.put(header,a.line(false),0,false);center.setGravity(Gravity.CENTER);
        View picture=avatar(center,name,88,true);picture.setContentDescription("Profile picture");picture.setOnClickListener(v->a.photoMenu());
        a.heavy(a.centered(header,name,31,a.SNOW,true,10));
        String handle=chat.people.handle();a.centered(header,handle.isEmpty()?a.cloud.prefs.getString("email",""):"@"+handle,15,a.SNOW,false,2);
        ArrayList<ListInfo> all=summaries();int bought=0;for(ListInfo x:all)bought+=x.done;
        stats(header,new int[]{contacts(true).size(),all.size(),bought},new String[]{contacts(),lists(),bought()},false);
        if(!handle.isEmpty()){
            LinearLayout share=a.put(header,a.line(false),12,false);
            Button profileLink=a.put(share,a.button("Share my profile",a.SUN,v->chat.people.share()),0,true);
            Button qr=a.put(share,a.button("My QR",a.SUN,v->chat.people.qr()),8,true);
            for(Button button:new Button[]{profileLink,qr}){button.setTextColor(a.NIGHT);button.setTextSize(13);a.pad(button,8,8);}
            a.withIcon(profileLink,"share",a.NIGHT);a.withIcon(qr,"profile",a.NIGHT);
        }else a.put(header,a.button("Choose a username",a.SUN,v->register()),12,false).setTextColor(a.NIGHT);
    }
}
