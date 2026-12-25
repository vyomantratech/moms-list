package com.vyomantra.momslist;

import android.app.*;
import android.content.*;
import android.os.*;
import android.view.*;
import android.widget.*;
import org.json.*;
import java.util.*;

/** Family inbox and individual/group conversations. Media is fetched only on demand. */
final class Chats {
    final MainActivity a;
    final People people;
    final ChatInfo info;
    JSONObject directory=new JSONObject(),room;
    String thread="",signature="",photoTarget="";
    LinearLayout feed,composer,header;
    ImageButton dial;
    TextView typing,quote;
    EditText editor;
    long reply,lastTyped,before;
    boolean loading,again,sending;
    int generation;
    void subtitle(){if(typing!=null&&room!=null)typing.setText(room.optBoolean("group")?"Shared shopping list":"@"+room.optString("title"));}
    final Runnable clearTyping=this::subtitle;
    Chats(MainActivity app){a=app;people=new People(a,this);info=new ChatInfo(a,this);}
    String title(){return a.tr("Chats|அரட்டை|चैट|ಚಾಟ್|చాట్|ചാറ്റ്");}
    interface Result {void ok(JSONObject v);}
    void api(JSONObject p,Result callback){run(p,callback,false,()->{});}
    void run(JSONObject p,Result callback,boolean quiet,Runnable failure){
        String user=a.me;
        Cloud.IO.execute(()->{
            if(user.isEmpty()||!user.equals(a.cloud.uid()))return;
            try{
                JSONObject r=a.cloud.family(p);
                a.runOnUiThread(()->{if(user.equals(a.me)&&!a.isDestroyed())callback.ok(r);});
            }catch(Exception e){
                a.runOnUiThread(()->{
                    if(!user.equals(a.me)||a.isDestroyed())return;
                    failure.run();
                    if(!quiet)a.tip(e.getClass()==java.io.IOException.class?e.getMessage():"Can't connect. Check your internet and retry.");
                });
            }
        });
    }
    void leave(){
        info.dismiss();
        if(editor!=null&&!thread.isEmpty()&&!a.me.isEmpty())a.account.edit().putString("draft."+thread,a.value(editor)).apply();
        a.notes.detachPlayer();
        if(header!=null)a.frame.removeView(header);
        if(composer!=null)a.frame.removeView(composer);
        dial=null;header=composer=feed=null;typing=quote= null;editor=null;
        signature=thread="";reply=lastTyped=before=0;room=null;generation++;
        sending=loading=again=false;a.timer.removeCallbacks(clearTyping);
    }
    void home(){
        if(!thread.isEmpty()||a.me.isEmpty())return;
        if(a.tab==4&&a.hub.query==null)a.hub.home();
        if(a.tab==4||a.tab==6)a.hub.refresh();
    }
    void drawHome(JSONObject v){
        a.hub.remember(v);
        if(!thread.isEmpty())return;
        if(a.tab==4){
            if(a.hub.query==null)a.hub.home();else a.hub.conversations();
            Alerts.manager(a).cancel(CallService.MESSAGE);
        }else if(a.tab==6)a.hub.addressBook();
        people.pending();
    }
    void respond(JSONObject person,String op){api(Cloud.obj("op",op,"thread",person.optString("id")),r->home());}
    void safety(String user){
        LinearLayout p=a.line(true);Dialog d=a.sheet(p);
        a.heavy(a.put(p,a.label("Contact options",22,a.INK,true),0,false));
        for(JSONObject person:a.hub.contacts(true))if(user.equals(person.optString("user"))){
            a.menuAction(d,p,"edit","Name on this phone",()->{
                LinearLayout fields=a.line(true);Dialog edit=a.sheet(fields);
                EditText name=a.put(fields,a.input("Name",a.hub.display(person)),0,false);a.limit(name,36);
                a.put(fields,a.label("Only you see this name. Their username stays @"+person.optString("title")+".",14,a.MUTED,false),10,false);
                a.put(fields,a.button(a.saveText(),a.GREEN,b->{
                    a.account.edit().putString("alias."+user,a.value(name)).apply();edit.dismiss();
                    if(room!=null&&user.equals(room.optString("user")))open(person);
                    else if(thread.isEmpty())a.screen(a.tab);
                }),12,false);
            },false);
            break;
        }
        a.menuAction(d,p,"lock","Block",()->a.confirm("Block this person?","Direct messages and calls will stop. Shared baskets remain accessible to members.",()->
            api(Cloud.obj("op","block","user",user),r->{a.account.edit().remove("inbox").remove("alias."+user).apply();directory=new JSONObject();a.screen(4);})),true);
        a.menuAction(d,p,"note","Report",()->a.prompt("Describe the problem",s->api(Cloud.obj("op","report","user",user,"body",s),r->a.tip("Report saved for review."))),false);
    }
    String initial(JSONObject d){
        String s=d.optString("title").trim();
        return s.isEmpty()?"·":s.substring(0,s.offsetByCodePoints(0,1)).toUpperCase(Locale.ROOT);
    }
    void callMember(){
        String id=a.room;
        if(people.handle().isEmpty()){a.hub.register();return;}
        api(Cloud.obj("op","members","thread",id),r->{
            if(!a.room.equals(id)||a.tab!=0)return;
            JSONArray list=r.optJSONArray("members");
            if(list==null||list.length()==0){a.tip("Add a group member in Contacts first.");return;}
            String[] names=new String[list.length()];
            for(int i=0;i<names.length;i++)names[i]=a.hub.display(list.optJSONObject(i));
            a.choices("Call about this basket",names,-1,index->a.calls.dial(list.optJSONObject(index)));
        });
    }
    void group(String id,String title){
        a.screen(4);
        if(people.handle().isEmpty()){a.hub.register();return;}
        open(Cloud.obj("id",id,"group",true,"title",title));
    }
    void open(JSONObject d){
        a.keyboard(a.getCurrentFocus());leave();a.hub.reset();a.tab=4;room=d;thread=d.optString("id");a.page.removeAllViews();a.scroll.scrollTo(0,0);
        boolean group=d.optBoolean("group");String name=a.hub.display(d);
        a.nav.setVisibility(View.GONE);a.pop(a.page);
        header=a.line(false);a.frame.addView(header,a.frame.indexOfChild(a.scroll),new LinearLayout.LayoutParams(-1,-2));
        header.setBackgroundColor(a.BANNER);a.pad(header,4,8);a.frame.setBackgroundColor(a.BANNER);
        a.hub.statusColor(true);a.scroll.setBackgroundColor(a.PAPER);
        a.put(header,a.iconButton("back","Back to chats",a.SNOW,b->a.screen(4)),0,false);
        View picture=group?a.hub.avatar(header,name,42,false):info.avatar(header,name,42,d.optString("user"));
        picture.setOnClickListener(b->info.open(d));
        picture.setContentDescription(group?"Open group info":"Open contact info");
        LinearLayout h=a.put(header,a.line(true),10,true);
        h.setOnClickListener(b->info.open(d));
        a.hub.single(a.put(h,a.label(name,18,a.SNOW,true),0,false));
        typing=a.hub.single(a.put(h,a.label(group?"Shared shopping list":"@"+d.optString("title"),12,0xddffffff,false),0,false));
        dial=a.put(header,a.iconButton(group?"basket":"call",group?"Open basket":"Call",a.SNOW,b->{
            if(group)a.selectRoom(d.optString("id"),name);else a.calls.dial(d);
        }),0,false);
        if(!group&&a.calls.busy())header.getChildAt(header.getChildCount()-1).setVisibility(View.GONE);
        a.put(header,a.iconButton("more",group?"Group info":"Contact info",a.SNOW,b->info.open(d)),0,false);
        feed=a.put(a.page,a.line(true),0,true);feed.setGravity(Gravity.BOTTOM);
        composer=a.put(a.frame,a.line(true),0,false);a.pad(composer,8,7);composer.setBackgroundColor(a.PAPER);
        quote=a.put(composer,a.label("",14,a.GREEN,false),0,false);quote.setVisibility(View.GONE);
        quote.setOnClickListener(b->{reply=0;quote.setVisibility(View.GONE);});
        LinearLayout row=a.put(composer,a.line(false),0,false);
        a.put(row,a.iconButton("plus","Attachments",a.GREEN,b->attach()),0,false);
        editor=a.put(row,a.input("Message",a.account.getString("draft."+thread,"")),2,true);a.limit(editor,2000);
        editor.setBackground(a.bg(a.WHITE,28));a.pad(editor,16,11);
        a.watch(editor,()->{
            if(editor==null||a.value(editor).isEmpty()||SystemClock.elapsedRealtime()-lastTyped<3000)return;
            lastTyped=SystemClock.elapsedRealtime();
            run(Cloud.obj("op","typing","thread",thread),r->{},true,()->{});
        });
        a.put(row,a.iconButton("mic","Voice note",a.GREEN,b->record()),1,false);
        ImageButton send=a.put(row,a.iconButton("send","Send",a.PAPER,b->text()),1,false);
        a.ripple(send,a.bg(a.GREEN,24));a.doneKey(editor,this::text);
        refresh();
    }
    void attach(){
        LinearLayout p=a.line(true);Dialog d=a.sheet(p);
        a.heavy(a.put(p,a.label("Add to chat",21,a.INK,true),0,false));
        a.menuAction(d,p,"photo","Photo",()->{
            photoTarget=thread;a.sharing=true;
            try{a.startActivityForResult(new Intent(Intent.ACTION_GET_CONTENT).setType("image/*").addCategory(Intent.CATEGORY_OPENABLE),73);}
            catch(Exception e){a.tip("No photo picker available");}
        },false);
        a.menuAction(d,p,"mic","Voice note",this::record,false);
        if(room.optBoolean("group"))a.menuAction(d,p,"basket","Share live basket",()->send("basket","Open "+room.optString("title"),null,room),false);
        else a.menuAction(d,p,"lists","New shared list",()->a.hub.create(room),false);
    }
    void record(){JSONObject dest=room;a.notes.record("Voice message",s->send("voice","Voice note",s,dest));}
    void photo(String data){
        if(thread.equals(photoTarget)&&!thread.isEmpty()){
            JSONObject dest=room;a.confirm("Send this photo?",dest.optString("title"),()->send("photo","Photo",data,dest));
        }
    }
    void text(){if(editor!=null&&!a.value(editor).isEmpty())send("text",a.value(editor),null,room);}
    void send(String kind,String body,String media,JSONObject dest){
        if(dest==null)return;
        if(sending){a.tip("Still sending your previous message.");return;}
        int seq=generation;String target=dest.optString("id");boolean here=thread.equals(target);
        JSONObject p=Cloud.obj("op","send","thread",target,"kind",kind,"body",body,"media",media,"nonce",UUID.randomUUID().toString());
        if(reply!=0&&here)p=copyWith(p,"reply",reply);
        sending=true;
        final JSONObject request=p;
        run(request,v->{
            if(generation!=seq)return;
            sending=false;
            if(here){
                if(kind.equals("text")&&a.value(editor).equals(body))editor.setText("");
                reply=before=0;quote.setVisibility(View.GONE);refresh();
            }else a.tip("Forwarded to "+dest.optString("title"));
        },false,()->{
            if(generation!=seq)return;
            sending=false;
            if(media!=null)a.confirm("Connection interrupted","Retry sending the attachment?",()->retry(request,seq));
        });
    }
    void retry(JSONObject p,int seq){if(seq==generation)api(p,r->{if(generation==seq)refresh();});}
    static JSONObject copyWith(JSONObject p,String key,long value){try{p.put(key,value);}catch(Exception ignored){}return p;}
    void refresh(){
        if(thread.isEmpty()||!a.started)return;
        if(loading){again=true;return;}
        int seq=generation;loading=true;
        long requestedPage=before;
        JSONObject req=Cloud.obj("op","feed","thread",thread);
        if(before>0)copyWith(req,"before",before);
        run(req,v->{
            if(generation!=seq)return;
            loading=false;
            if(before!=requestedPage){again=false;refresh();return;}
            String writing=v.optString("typing");
            if(writing.isEmpty())subtitle();else typing.setText(writing+" is typing…");
            a.timer.removeCallbacks(clearTyping);a.timer.postDelayed(clearTyping,4300);
            JSONArray posts=v.optJSONArray("posts");
            if(posts!=null&&!signature.equals(posts.toString())){
                signature=posts.toString();draw(posts);
            }
            if(again){again=false;refresh();}
        },true,()->{
            if(generation==seq){loading=false;typing.setText("Offline · tap to retry");typing.setOnClickListener(b->refresh());}
        });
    }
    void draw(JSONArray posts){
        boolean follow=feed.getChildCount()==0||!a.scroll.canScrollVertically(1);
        feed.removeAllViews();
        if(before>0)a.put(feed,a.link("Latest messages",v->{signature="";before=0;refresh();}),0,false);
        if(posts.length()==40)a.put(feed,a.link("Earlier messages",v->{before=posts.optJSONObject(0).optLong("id");refresh();}),0,false);
        if(posts.length()==0)a.centered(feed,"You’re all caught up",16,a.MUTED,false,26);
        for(int i=0;i<posts.length();i++){
            JSONObject p=posts.optJSONObject(i);boolean mine=p.optBoolean("mine");
            String kind=p.optString("kind"),msg=p.optString("body");
            LinearLayout line=a.put(feed,a.line(false),9,false);
            line.setGravity(mine?Gravity.END:Gravity.START);
            a.pad(line,mine?0:1,0);
            if(!mine){
                String sender=p.optString("user"),senderName=p.optString("name");
                JSONObject contact=Cloud.obj("user",sender,"title",senderName);
                if(!room.optBoolean("group"))contact=room;
                final JSONObject person=contact;
                View avatar=info.avatar(line,a.hub.display(person),32,sender);
                avatar.setOnClickListener(b->info.contact(person));
            }
            LinearLayout bubble=a.put(line,a.line(true),mine?0:6,false);a.pad(bubble,13,9);
            a.ripple(bubble,a.bg(mine?a.SOFT:a.WHITE,18));
            ((LinearLayout.LayoutParams)bubble.getLayoutParams()).setMargins(mine?a.dp(30):0,0,mine?0:a.dp(30),0);
            if(!mine&&room.optBoolean("group"))a.put(bubble,a.label("@"+p.optString("name"),13,a.GREEN,true),0,false);
            if(!p.optString("reply").isEmpty())a.put(bubble,a.label("↳ "+p.optString("reply"),13,a.MUTED,false),3,false);
            if(kind.equals("voice")){
                a.notes.inline(bubble,thread+"."+p.optLong("id"),done->media(p,done));
            }else{
                boolean call=kind.equals("call");
                TextView content=a.put(bubble,a.label(msg,16,a.INK,call),3,false);
                if(!kind.equals("text"))a.withIcon(content,kind,call&&(msg.contains("Declined")||msg.contains("Missed"))?a.DANGER:a.GREEN);
                if(kind.equals("photo"))content.setText("View photo");
                if(call)content.setPadding(0,a.dp(4),0,a.dp(4));
            }
            String reaction=p.optString("reactions");
            if(!reaction.isEmpty())a.put(bubble,a.label(reaction,16,a.INK,false),4,false);
            int seen=p.optInt("seen");
            long timestamp=p.optLong("time");
            String stamp=android.text.format.DateUtils.isToday(timestamp)?"":android.text.format.DateFormat.getDateFormat(a).format(new Date(timestamp))+" · ";
            stamp+=android.text.format.DateFormat.getTimeFormat(a).format(new Date(timestamp));
            a.put(bubble,a.label(stamp+(mine?(seen>0?room.optBoolean("group")?"  ·  Seen by "+seen:"  ✓✓":"  ✓"):""),11,a.MUTED,false),4,false);
            bubble.setOnLongClickListener(v->{options(p);return true;});
            bubble.setOnClickListener(v->{
                if(kind.equals("photo"))media(p,a::preview);
                else if(kind.equals("voice"))options(p);
                else if(kind.equals("call"))a.calls.dial(room);
                else if(kind.equals("basket"))a.selectRoom(thread,room.optString("title"));
                else options(p);
            });
        }
        a.notes.finishBinding();
        int seq=generation;
        if(follow&&before==0)a.scroll.post(()->{if(seq==generation)a.scroll.fullScroll(View.FOCUS_DOWN);});
    }
    void media(JSONObject p,VoiceNotes.Send done){
        int seq=generation;
        api(Cloud.obj("op","media","post",p.optLong("id"),"thread",thread),r->{if(generation==seq)done.send(r.optString("media"));});
    }
    void options(JSONObject p){
        long id=p.optLong("id");
        String[] reactions={"👍","❤️","😂","🙏","✅",""};
        String[] actions=p.optBoolean("mine")?new String[]{"Reply","React","Forward"}:new String[]{"Reply","React","Forward","Block or report"};
        a.choices("Message",actions,-1,which->{
            if(which==0){
                reply=id;String s=p.optString("body");
                quote.setText("↳ "+s.substring(0,Math.min(s.length(),60))+"   ×");quote.setVisibility(View.VISIBLE);editor.requestFocus();
            }else if(which==1){
                a.choices("React",new String[]{"👍","❤️","😂","🙏","✅","Remove reaction"},-1,w->
                    api(Cloud.obj("op","react","thread",thread,"post",id,"body",reactions[w]),v->refresh()));
            }else if(which==2)forward(p);else safety(p.optString("user"));
        });
    }
    void forward(JSONObject post){
        if(post.optString("kind").equals("basket")){a.tip("Share an invitation from Groups to grant basket access.");return;}
        int seq=generation;
        api(Cloud.obj("op","home"),v->{
            if(seq!=generation)return;
            ArrayList<JSONObject> dest=new ArrayList<>();ArrayList<String> names=new ArrayList<>();
            for(String key:new String[]{"groups","links"}){
                JSONArray list=v.optJSONArray(key);
                if(list==null)continue;
                for(int i=0;i<list.length();i++){
                    JSONObject d=list.optJSONObject(i);
                    if(d.optString("id").equals(thread)||!(d.optBoolean("group")||d.optBoolean("accepted")))continue;
                    dest.add(d);names.add((d.optBoolean("group")?"":"@")+d.optString("title"));
                }
            }
            if(dest.isEmpty()){a.tip("Add another contact or group first.");return;}
            a.choices("Forward to",names.toArray(new String[0]),-1,w->{
                if(generation!=seq)return;
                String body=post.optString("body");
                if(post.optBoolean("hasMedia"))media(post,s->send(post.optString("kind"),body,s,dest.get(w)));
                else send("text",body,null,dest.get(w));
            });
        });
    }
}
