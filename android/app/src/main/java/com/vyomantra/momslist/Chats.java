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
    JSONObject directory=new JSONObject(),room;
    String thread="",signature="",photoTarget="";
    LinearLayout feed,composer,header;
    TextView typing,quote;
    EditText editor;
    long reply,lastTyped,before;
    boolean loading,again,sending;
    int generation;
    final Runnable clearTyping=()->{if(typing!=null)typing.setText("");};
    Chats(MainActivity app){a=app;people=new People(a,this);}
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
        if(editor!=null&&!thread.isEmpty()&&!a.me.isEmpty())a.account.edit().putString("draft."+thread,a.value(editor)).apply();
        if(header!=null)a.frame.removeView(header);
        if(composer!=null)a.frame.removeView(composer);
        header=composer=feed=null;typing=quote= null;editor=null;
        signature=thread="";reply=lastTyped=before=0;room=null;generation++;
        sending=loading=again=false;a.timer.removeCallbacks(clearTyping);
    }
    void home(){
        if(a.tab!=4||a.me.isEmpty()||!thread.isEmpty())return;
        int seq=++generation;
        if(a.page.getChildCount()==0){a.heading(title());a.sub("Opening your conversations…");}
        run(Cloud.obj("op","home"),v->{if(seq==generation)drawHome(v);},true,()->{
            if(seq!=generation)return;
            a.page.removeAllViews();a.heading(title());a.sub("Chats need a connection. You can keep shopping offline.");
            a.action("Try again",a.SOFT,b->home());
        });
    }
    void drawHome(JSONObject v){
        directory=v;
        a.page.removeAllViews();a.heading(title());
        if(!v.has("handle")){
            a.sub("Choose a username for family and friends. Your email stays private.");
            LinearLayout panel=a.card(a.page,18,16);
            a.put(panel,a.label("Your username",15,a.INK,true),0,false);
            EditText field=a.put(panel,a.input("e.g. roobin",""),8,false);a.limit(field,24);
            a.put(panel,a.label("3–24 letters, numbers or underscores. Start with a letter. Choose carefully, this name is permanent.",13,a.MUTED,false),8,false);
            a.put(panel,a.button("Create username",a.GREEN,b->{
                String h=a.value(field).toLowerCase(Locale.ROOT);
                if(!h.matches("[a-z][a-z0-9_]{2,23}")){field.setError("Try a name like roobin_25");return;}
                int seq=generation;
                api(Cloud.obj("op","register","handle",h),data->{if(generation==seq)drawHome(data);});
            }),16,false);
            return;
        }
        a.account.edit().putString("handle",v.optString("handle")).apply();Alerts.manager(a).cancel(CallService.MESSAGE);
        LinearLayout row=a.card(a.page,12,14);
        row.setBackground(a.glass(a.SOFT,22));
        a.put(row,a.label("@"+people.handle(),19,a.INK,true),0,false);
        LinearLayout buttons=a.put(row,a.line(false),9,false);
        a.put(buttons,a.button("Add people",a.GREEN,b->people.menu()),0,true);
        a.put(buttons,a.button("My QR",a.WHITE,b->people.qr()),6,true);
        JSONArray links=v.optJSONArray("links"), groups=v.optJSONArray("groups");
        for(int pass=0;pass<2;pass++){
            boolean accepted=pass==1;LinearLayout panel=null;
            for(int i=0;i<links.length();i++){
                JSONObject person=links.optJSONObject(i);
                if(person.optBoolean("accepted")!=accepted)continue;
                if(panel==null){
                    a.put(a.page,a.label(accepted?"People":"Requests",15,a.MUTED,true),20,false);
                    panel=a.card(a.page,7,10);
                }
                if(accepted)contact(panel,person);
                else{
                    boolean incoming=person.optBoolean("incoming");
                    a.put(panel,a.label("@"+person.optString("title")+(incoming?"":" · Sent"),16,a.INK,true),8,false);
                    LinearLayout r=a.put(panel,a.line(false),6,false);
                    if(incoming)a.put(r,a.button("Accept",a.GREEN,b->respond(person,"accept")),0,true);
                    a.put(r,a.button(incoming?"Decline":"Withdraw",a.SOFT,b->respond(person,"decline")),5,true);
                    a.put(r,a.iconButton("more","Contact options",a.MUTED,b->safety(person.optString("user"))),3,false);
                }
            }
        }
        if(groups.length()>0){
            a.put(a.page,a.label("Shared baskets",15,a.MUTED,true),20,false);
            LinearLayout panel=a.card(a.page,7,10);
            for(int i=0;i<groups.length();i++)contact(panel,groups.optJSONObject(i));
        }else if(links.length()==0){
            a.centered(a.page,"Start with someone you shop for",18,a.INK,true,26);
            a.centered(a.page,"Share your QR, or open Groups to start a family basket.",14,a.MUTED,false,6);
        }
        a.put(a.page,a.label("Privacy",15,a.MUTED,true),22,false);
        LinearLayout options=a.card(a.page,8,12);
        Switch visible=a.put(options,new Switch(a),2,false);
        visible.setText("Let contacts find me");visible.setTextColor(a.INK);visible.setMinHeight(a.dp(46));
        visible.setChecked(v.optBoolean("discover"));
        visible.setOnClickListener(b->{
            boolean on=visible.isChecked();visible.setChecked(!on);
            api(Cloud.obj("op","discover","enabled",on),r->home());
        });
        a.put(options,a.label("Allow matching by verified email or verified phone. Phone sign-in is not enabled in this pilot.",13,a.MUTED,false),4,false);
        JSONArray blocked=v.optJSONArray("blocked");
        for(int i=0;i<blocked.length();i++){
            JSONObject d=blocked.optJSONObject(i);
            a.put(options,a.link("Unblock @"+d.optString("title"),b->api(Cloud.obj("op","unblock","user",d.optString("user")),r->home())),6,false);
        }
        people.pending();
    }
    void respond(JSONObject person,String op){api(Cloud.obj("op",op,"thread",person.optString("id")),r->home());}
    void safety(String user){
        new AlertDialog.Builder(a).setTitle("Contact options").setItems(new String[]{"Block","Report"},(d,i)->{
            if(i==0)a.confirm("Block this person?","Direct messages and calls will stop. Shared baskets remain accessible to members.",()->
                api(Cloud.obj("op","block","user",user),r->a.screen(4)));
            else a.prompt("Describe the problem",s->api(Cloud.obj("op","report","user",user,"body",s),r->a.tip("Report saved for review.")));
        }).show();
    }
    void contact(LinearLayout panel,JSONObject person){
        boolean group=person.optBoolean("group");
        LinearLayout row=a.put(panel,a.line(false),3,false);
        TextView avatar=a.put(row,a.label(initial(person),19,a.GREEN,true),2,false);
        avatar.setGravity(Gravity.CENTER);avatar.setBackground(a.bg(a.SOFT,22));a.square(avatar,42);
        LinearLayout column=a.put(row,a.line(true),12,true);
        column.setMinimumHeight(a.dp(62));
        TextView label=a.put(column,a.label((group?"":"@")+person.optString("title"),16,a.INK,true),0,false);
        label.setMaxLines(1);label.setEllipsize(android.text.TextUtils.TruncateAt.END);
        JSONObject latest=directory.optJSONObject("latest");
        JSONObject summary=latest==null?null:latest.optJSONObject(person.optString("id"));
        String preview=summary==null?(group?"Shared shopping list":"Start a conversation"):summary.optString("body");
        boolean unread=summary!=null&&summary.optBoolean("unread");
        TextView detail=a.put(column,a.label(preview,13,unread?a.GREEN:a.MUTED,unread),3,false);
        detail.setMaxLines(1);detail.setEllipsize(android.text.TextUtils.TruncateAt.END);
        if(unread){TextView dot=a.put(row,a.label("",1,a.GREEN,false),4,false);a.square(dot,9);dot.setBackground(a.bg(a.GREEN,5));}
        a.ripple(row,a.bg(a.WHITE,14));row.setOnClickListener(v->open(person));
        a.put(row,a.iconButton(group?"basket":"call",group?"Open basket":"Call contact",a.GREEN,b->{
            if(group)a.selectRoom(person.optString("id"),person.optString("title"));else a.calls.dial(person);
        }),2,false);
    }
    String initial(JSONObject d){
        String s=d.optString("title").trim();
        return s.isEmpty()?"·":s.substring(0,s.offsetByCodePoints(0,1)).toUpperCase(Locale.ROOT);
    }
    void callMember(){
        String id=a.room;
        if(people.handle().isEmpty()){a.screen(4);return;}
        api(Cloud.obj("op","members","thread",id),r->{
            if(!a.room.equals(id)||a.tab!=0)return;
            JSONArray list=r.optJSONArray("members");
            if(list==null||list.length()==0){a.tip("Add a group member as a contact in Chats first.");return;}
            String[] names=new String[list.length()];
            for(int i=0;i<names.length;i++)names[i]="@"+list.optJSONObject(i).optString("title");
            new AlertDialog.Builder(a).setTitle("Call about this basket").setItems(names,(dialog,index)->a.calls.dial(list.optJSONObject(index))).show();
        });
    }
    void group(String id,String title){
        a.screen(4);
        if(people.handle().isEmpty())return;
        open(Cloud.obj("id",id,"group",true,"title",title));
    }
    void open(JSONObject d){
        leave();room=d;thread=d.optString("id");a.page.removeAllViews();
        boolean group=d.optBoolean("group");String name=d.optString("title");
        a.nav.setVisibility(View.GONE);a.pop(a.page);
        header=a.line(false);a.frame.addView(header,a.frame.indexOfChild(a.scroll),new LinearLayout.LayoutParams(-1,-2));
        header.setBackground(a.glass(a.WHITE,20));a.pad(header,6,4);
        a.put(header,a.iconButton("back","Back to chats",a.GREEN,b->a.screen(4)),0,false);
        LinearLayout h=a.put(header,a.line(true),4,true);
        TextView heading=a.put(h,a.label((group?"":"@")+name,18,a.INK,true),0,false);heading.setMaxLines(1);
        typing=a.put(h,a.label("",12,a.GREEN,false),0,false);
        a.put(header,a.iconButton(group?"basket":"call",group?"Open basket":"Call",a.GREEN,b->{
            if(group)a.selectRoom(d.optString("id"),name);else a.calls.dial(d);
        }),0,false);
        if(!group)a.put(header,a.iconButton("more","Contact options",a.MUTED,b->safety(d.optString("user"))),0,false);
        feed=a.put(a.page,a.line(true),0,false);feed.setGravity(Gravity.BOTTOM);
        composer=a.put(a.frame,a.line(true),0,false);a.pad(composer,8,7);composer.setBackground(a.glass(a.WHITE,20));
        quote=a.put(composer,a.label("",14,a.GREEN,false),0,false);quote.setVisibility(View.GONE);
        quote.setOnClickListener(b->{reply=0;quote.setVisibility(View.GONE);});
        LinearLayout row=a.put(composer,a.line(false),0,false);
        a.put(row,a.iconButton("plus","Attachments",a.GREEN,b->attach()),0,false);
        editor=a.put(row,a.input("Message",a.account.getString("draft."+thread,"")),2,true);a.limit(editor,2000);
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
        String[] names=room.optBoolean("group")?new String[]{"Photo","Voice note","Share live basket"}:new String[]{"Photo","Voice note"};
        new AlertDialog.Builder(a).setTitle("Attach").setItems(names,(d,i)->{
            if(i==0){photoTarget=thread;a.sharing=true;
                try{a.startActivityForResult(new Intent(Intent.ACTION_GET_CONTENT).setType("image/*").addCategory(Intent.CATEGORY_OPENABLE),73);}
                catch(Exception e){a.tip("No photo picker available");}
            }else if(i==1)record();else send("basket","Open "+room.optString("title"),null,room);
        }).show();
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
            typing.setText(writing.isEmpty()?"":writing+" is typing…");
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
            LinearLayout bubble=a.put(line,a.line(true),0,false);a.pad(bubble,13,9);
            a.ripple(bubble,a.bg(mine?a.SOFT:a.WHITE,18));
            ((LinearLayout.LayoutParams)bubble.getLayoutParams()).setMargins(mine?a.dp(30):0,0,mine?0:a.dp(30),0);
            if(!mine)a.put(bubble,a.label("@"+p.optString("name"),13,a.GREEN,true),0,false);
            if(!p.optString("reply").isEmpty())a.put(bubble,a.label("↳ "+p.optString("reply"),13,a.MUTED,false),3,false);
            TextView content=a.put(bubble,a.label(msg,16,a.INK,false),4,false);
            if(!kind.equals("text"))content.setCompoundDrawables(a.symbol(kind.equals("voice")?"mic":kind,a.GREEN,20),null,null,null);
            content.setCompoundDrawablePadding(a.dp(8));content.setTextIsSelectable(false);
            String reaction=p.optString("reactions");
            if(!reaction.isEmpty())a.put(bubble,a.label(reaction,16,a.INK,false),4,false);
            int seen=p.optInt("seen");
            long timestamp=p.optLong("time");
            String stamp=android.text.format.DateUtils.isToday(timestamp)?"":android.text.format.DateFormat.getDateFormat(a).format(new Date(timestamp))+" · ";
            stamp+=android.text.format.DateFormat.getTimeFormat(a).format(new Date(timestamp));
            a.put(bubble,a.label(stamp+(mine?(seen>0?"  ·  Seen "+seen:"  ·  Sent"):""),11,a.MUTED,false),4,false);
            bubble.setOnLongClickListener(v->{options(p);return true;});
            bubble.setOnClickListener(v->{
                if(kind.equals("voice")||kind.equals("photo"))media(p,s->{if(kind.equals("voice"))a.notes.play(s);else a.preview(s);});
                else if(kind.equals("call"))a.calls.dial(room);
                else if(kind.equals("basket"))a.selectRoom(thread,room.optString("title"));
                else options(p);
            });
        }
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
        new AlertDialog.Builder(a).setItems(actions,(dlg,which)->{
            if(which==0){
                reply=id;String s=p.optString("body");
                quote.setText("↳ "+s.substring(0,Math.min(s.length(),60))+"   ×");quote.setVisibility(View.VISIBLE);editor.requestFocus();
            }else if(which==1){
                new AlertDialog.Builder(a).setTitle("React").setItems(new String[]{"👍","❤️","😂","🙏","✅","Remove reaction"},(d,w)->
                    api(Cloud.obj("op","react","thread",thread,"post",id,"body",reactions[w]),v->refresh())).show();
            }else if(which==2)forward(p);else safety(p.optString("user"));
        }).show();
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
            new AlertDialog.Builder(a).setTitle("Forward to").setItems(names.toArray(new String[0]),(dlg,w)->{
                if(generation!=seq)return;
                String body=post.optString("body");
                if(post.optBoolean("hasMedia"))media(post,s->send(post.optString("kind"),body,s,dest.get(w)));
                else send("text",body,null,dest.get(w));
            }).show();
        });
    }
}
