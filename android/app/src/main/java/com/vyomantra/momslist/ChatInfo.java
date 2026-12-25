package com.vyomantra.momslist;

import android.app.Dialog;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.os.SystemClock;
import android.view.Gravity;
import android.view.View;
import android.widget.*;
import org.json.*;
import java.lang.ref.WeakReference;
import java.util.*;

/** Chat details and per-account, memory-only avatars. Server permission checks are authoritative. */
final class ChatInfo {
    final MainActivity a;
    final Chats chat;
    private static final long PHOTO_TTL=30000L;
    private final LinkedHashMap<String,Cached> cache=new LinkedHashMap<String,Cached>(16,.75f,true){
        @Override protected boolean removeEldestEntry(Map.Entry<String,Cached> e){return size()>40;}
    };
    private final LinkedHashMap<String,ArrayList<WeakReference<ImageView>>> pending=new LinkedHashMap<>();
    private String cacheOwner="";
    private boolean scheduled,fetching;
    private int accountGeneration;
    Dialog shown;
    private long retryAfter;
    private static final class Cached {
        final Bitmap picture;final long expires;
        Cached(Bitmap picture){this.picture=picture;expires=SystemClock.elapsedRealtime()+PHOTO_TTL;}
    }
    ChatInfo(MainActivity activity,Chats chats){a=activity;chat=chats;}
    private void call(JSONObject request,Chats.Result success,Runnable failure){run(request,false,success,failure);}
    private void shopping(JSONObject request,Chats.Result success,Runnable failure){run(request,true,success,failure);}
    private void run(JSONObject request,boolean shopping,Chats.Result success,Runnable failure){
        String owner=a.me;
        if(owner.isEmpty()||!TermsAcceptance.accepted(a)||a.cloud.prefs.getString("access","").isEmpty()){failure.run();return;}
        Cloud.IO.execute(()->{
            try{
                if(owner.isEmpty()||!owner.equals(a.cloud.uid()))return;
                JSONObject result=shopping?a.cloud.rpc(request):a.cloud.request("/rest/v1/rpc/moms_chat_info",Cloud.obj("p",request),a.cloud.access());
                a.runOnUiThread(()->{if(owner.equals(a.me)&&!a.isDestroyed())success.ok(result);});
            }catch(Exception ignored){
                a.runOnUiThread(()->{if(owner.equals(a.me)&&!a.isDestroyed())failure.run();});
            }
        });
    }
    private static boolean validUser(String id){
        if(id==null)return false;
        try{return UUID.fromString(id).toString().equalsIgnoreCase(id);}
        catch(IllegalArgumentException e){return false;}
    }
    private void account(){
        if(!cacheOwner.equals(a.me)){
            accountGeneration++;cacheOwner=a.me;cache.clear();pending.clear();retryAfter=0;fetching=false;scheduled=false;
        }
    }
    void clear(){accountGeneration++;cacheOwner="";cache.clear();pending.clear();retryAfter=0;fetching=false;scheduled=false;}
    View avatar(LinearLayout parent,String name,int size,String user){
        if(!validUser(user))return a.hub.avatar(parent,name,size,false);
        FrameLayout box=a.put(parent,new FrameLayout(a),0,false);a.square(box,size);
        box.setBackground(a.bg(a.hub.color(name),size));box.setClipToOutline(true);
        String first=name.isEmpty()?"?":name.substring(0,name.offsetByCodePoints(0,1)).toUpperCase(Locale.ROOT);
        TextView initial=a.heavy(a.label(first,size*2/5,android.graphics.Color.WHITE,true));initial.setGravity(Gravity.CENTER);
        box.addView(initial,new FrameLayout.LayoutParams(-1,-1));
        ImageView image=new ImageView(a);image.setScaleType(ImageView.ScaleType.CENTER_CROP);
        image.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);image.setVisibility(View.INVISIBLE);
        box.addView(image,new FrameLayout.LayoutParams(-1,-1));
        box.setContentDescription("Profile picture for "+name);
        String owner=a.me;
        bindAvatar(user,image);
        // Never persist another person's photo. Recheck opt-in/membership while a chat stays open.
        Runnable refresh=new Runnable(){public void run(){
            if(!image.isAttachedToWindow()||!owner.equals(a.me)||a.isDestroyed())return;
            if(a.started)bindAvatar(user,image);else setImage(image,null);
            image.postDelayed(this,PHOTO_TTL);
        }};
        image.postDelayed(refresh,PHOTO_TTL);
        return box;
    }
    private void bindAvatar(String user,ImageView image){
        account();
        Cached old=cache.get(user);
        if(old!=null&&old.expires>SystemClock.elapsedRealtime()){
            setImage(image,old.picture);return;
        }
        setImage(image,null);
        if(!a.me.isEmpty()&&!a.cloud.prefs.getString("access","").isEmpty()&&SystemClock.elapsedRealtime()>=retryAfter){
            ArrayList<WeakReference<ImageView>> waiters=pending.get(user);
            if(waiters==null){waiters=new ArrayList<>();pending.put(user,waiters);}
            waiters.add(new WeakReference<>(image));schedule();
        }
    }
    private void setImage(ImageView image,Bitmap bitmap){
        image.setImageBitmap(bitmap);image.setVisibility(bitmap==null?View.INVISIBLE:View.VISIBLE);
    }
    private static Bitmap decodeAvatar(String data){
        if(data==null||data.length()==0||data.length()>150000)return null;
        try{
            byte[] bytes=android.util.Base64.decode(data,android.util.Base64.DEFAULT);
            BitmapFactory.Options o=new BitmapFactory.Options();o.inJustDecodeBounds=true;
            BitmapFactory.decodeByteArray(bytes,0,bytes.length,o);
            if(o.outWidth<=0||o.outHeight<=0||o.outWidth>1600||o.outHeight>1600)return null;
            o.inJustDecodeBounds=false;o.inSampleSize=1;
            while(Math.max(o.outWidth,o.outHeight)/o.inSampleSize>256)o.inSampleSize*=2;
            return BitmapFactory.decodeByteArray(bytes,0,bytes.length,o);
        }catch(RuntimeException e){return null;}
    }
    private void schedule(){
        if(scheduled||fetching||pending.isEmpty())return;
        int generation=accountGeneration;
        scheduled=true;a.timer.postDelayed(()->{if(generation==accountGeneration){scheduled=false;fetch();}},90L);
    }
    private void fetch(){
        account();
        if(fetching||pending.isEmpty()||a.me.isEmpty()||SystemClock.elapsedRealtime()<retryAfter)return;
        final String owner=a.me;
        final int generation=accountGeneration;
        ArrayList<String> users=new ArrayList<>();
        for(String id:pending.keySet()){users.add(id);if(users.size()==12)break;}
        fetching=true;
        Cloud.IO.execute(()->{
            Map<String,Bitmap> result=new HashMap<>();
            boolean success=false;
            try{
                if(!owner.equals(a.cloud.uid()))return;
                JSONObject response=a.cloud.request("/rest/v1/rpc/moms_chat_info",
                    Cloud.obj("p",Cloud.obj("op","avatars","users",new JSONArray(users))),a.cloud.access());
                JSONObject photos=response.optJSONObject("avatars");
                if(photos!=null){
                    for(String id:users)result.put(id,decodeAvatar(photos.optString(id,"")));
                    success=true;
                }
            }catch(Exception ignored){}
            final boolean ok=success;
            a.runOnUiThread(()->{
                if(generation!=accountGeneration||!owner.equals(a.me)||!owner.equals(cacheOwner)||a.isDestroyed())return;
                fetching=false;
                if(!ok){pending.clear();retryAfter=SystemClock.elapsedRealtime()+60000L;return;}
                for(String id:users){
                    Bitmap bitmap=result.get(id);cache.put(id,new Cached(bitmap));
                    ArrayList<WeakReference<ImageView>> waiters=pending.remove(id);
                    if(waiters!=null)for(WeakReference<ImageView> ref:waiters){
                        ImageView v=ref.get();if(v!=null&&v.isAttachedToWindow())setImage(v,bitmap);
                    }
                }
                schedule();
            });
        });
    }
    void open(JSONObject target){
        if(target==null)return;
        if(target.optBoolean("group"))group(target);else contact(target);
    }
    void dismiss(){if(shown!=null){shown.dismiss();shown=null;}}
    private Dialog sheet(LinearLayout panel){
        dismiss();shown=a.sheet(panel);return shown;
    }
    private void head(LinearLayout panel,Dialog dialog,String title){
        LinearLayout row=a.put(panel,a.line(false),0,false);
        a.heavy(a.put(row,a.label(title,23,a.INK,true),0,true));
        a.put(row,a.iconButton("close","Close info",a.INK,b->dialog.dismiss()),0,false);
    }
    private void identity(LinearLayout panel,JSONObject target,boolean group,String detail){
        LinearLayout row=a.put(panel,a.line(false),16,false);
        String name=a.hub.display(target);
        if(name.isEmpty())name="Group member";
        if(group)a.hub.avatar(row,name,70,false);
        else avatar(row,name,70,target.optString("user"));
        LinearLayout copy=a.put(row,a.line(true),12,true);
        a.heavy(a.put(copy,a.label(name,21,a.INK,true),0,false));
        a.put(copy,a.label(detail,14,a.MUTED,false),4,false);
    }
    void contact(JSONObject target){
        String user=target.optString("user"),handle=target.optString("title");
        boolean accepted=false;
        JSONObject known=target;
        for(JSONObject d:a.hub.contacts(true))if(user.equals(d.optString("user"))){accepted=true;known=d;break;}
        final JSONObject person=known;
        final boolean direct=accepted;
        LinearLayout panel=a.line(true);Dialog d=sheet(panel);
        head(panel,d,"Contact info");
        identity(panel,person,false,(handle.isEmpty()?"Group member":"@"+handle)+(direct?" · Connected":""));
        if(direct){
            a.menuAction(d,panel,"chat","Message",()->chat.open(person),false);
            a.menuAction(d,panel,"call","Call",()->a.calls.dial(person),false);
            a.menuAction(d,panel,"more","Contact options",()->chat.safety(user),false);
        }else if(!handle.isEmpty()&&!user.equals(a.me)){
            a.menuAction(d,panel,"groups","Add contact",()->chat.people.request(handle),false);
            if(validUser(user))a.menuAction(d,panel,"more","Block or report",()->chat.safety(user),false);
        }
        a.put(panel,a.link("Done",b->d.dismiss()),10,false);
    }
    void group(JSONObject target){
        String room=target.optString("id");
        if(room.isEmpty())return;
        LinearLayout panel=a.line(true);Dialog d=sheet(panel);
        head(panel,d,"Group info");
        identity(panel,target,true,"Shared shopping list");
        a.put(panel,a.label("Loading members…",14,a.MUTED,false),12,false);
        call(Cloud.obj("op","group_info","room",room),r->{
            if(d.isShowing()){
                renderGroup(panel,d,target,r,true);
                if(r.optBoolean("admin"))loadInvitePolicy(panel,d,target,r,true);
            }
        },()->{
            if(!d.isShowing())return;
            // Old server: invitations still work. Existing members RPC is only the accepted-contact subset.
            JSONObject saved=Alerts.find(a.account,room);
            JSONObject fallback=Cloud.obj("title",target.optString("title"),"admin",false,
                "invite",saved!=null&&(saved.optBoolean("admin")||saved.optBoolean("invite")),
                "members",new JSONArray());
            renderGroup(panel,d,target,fallback,false);
            loadInvitePolicy(panel,d,target,fallback,false);
            if(a.cloud.prefs.getString("access","").isEmpty())return;
            chat.run(Cloud.obj("op","members","thread",room),r->{
                if(!d.isShowing())return;
                JSONArray roster=r.optJSONArray("members");
                try{fallback.put("members",roster==null?new JSONArray():roster);}catch(JSONException ignored){}
                renderGroup(panel,d,target,fallback,false);
            },true,()->{});
        });
    }
    // The group-info RPC's invite flag includes owner privileges. Read the existing
    // shopping RPC to show the actual member policy and require fresh owner access.
    private void loadInvitePolicy(LinearLayout panel,Dialog d,JSONObject target,JSONObject result,boolean complete){
        shopping(Cloud.obj("action","groups"),r->{
            if(!d.isShowing())return;
            JSONArray groups=Hub.array(r,"groups");
            String room=target.optString("id");
            JSONObject current=null;
            for(int i=0;i<groups.length();i++){
                JSONObject g=groups.optJSONObject(i);
                if(g!=null&&room.equals(g.optString("room"))){current=g;break;}
            }
            if(current==null){
                // Membership may have changed since the first response.
                renderGroup(panel,d,target,Cloud.obj("title",target.optString("title"),"members",new JSONArray()),false);
                return;
            }
            try{
                boolean owner=current.optBoolean("admin"),allow=current.optBoolean("invite");
                result.put("admin",owner);result.put("invite",owner||allow);
                if(owner)result.put("member_invites",allow);else result.remove("member_invites");
            }catch(JSONException ignored){}
            renderGroup(panel,d,target,result,complete);
        },()->{}); // Older/no network: keep the roster and never expose an unverified policy control.
    }
    private void invitePolicy(LinearLayout panel,Dialog dialog,JSONObject target,JSONObject result,boolean complete){
        if(!result.optBoolean("admin")||!result.has("member_invites"))return;
        boolean allow=result.optBoolean("member_invites");
        String[] choices={"Everyone in the group","Only the owner"};
        Button policy=a.put(panel,a.button("Who can invite? · "+choices[allow?0:1],a.SOFT,v->
            a.choices("Who can invite?",choices,allow?0:1,k->{
                if(!dialog.isShowing()||k==(allow?0:1))return;
                v.setEnabled(false);
                shopping(Cloud.obj("action","policy","room",target.optString("id"),"allow",k==0),r->{
                    if(!dialog.isShowing())return;
                    try{result.put("member_invites",k==0);}catch(JSONException ignored){}
                    renderGroup(panel,dialog,target,result,complete);
                    a.tip("Invitation setting updated.");
                },()->{
                    if(dialog.isShowing())v.setEnabled(true);
                    a.tip("Could not change invitation settings. Check group access and connection.");
                });
            })),6,false);
        policy.setAllCaps(false);policy.setMinHeight(a.dp(48));
    }
    void renderGroup(LinearLayout panel,Dialog d,JSONObject target,JSONObject result,boolean complete){
        if(!d.isShowing())return;
        panel.removeAllViews();head(panel,d,"Group info");
        String room=target.optString("id"),title=result.optString("title",target.optString("title"));
        JSONArray members=Hub.array(result,"members");
        identity(panel,Cloud.obj("title",title,"group",true),true,complete?members.length()+" members":"Shared shopping list");
        a.menuAction(d,panel,"basket","Open shopping list",()->a.selectRoom(room,title),false);
        if(result.optBoolean("invite"))a.menuAction(d,panel,"share","Share invitation",()->a.sendLink(Cloud.obj("action","invite","room",room)),false);
        invitePolicy(panel,d,target,result,complete);
        if(result.optBoolean("admin")&&!result.has("member_invites"))
            a.put(panel,a.link("Refresh invitation settings",b->loadInvitePolicy(panel,d,target,result,complete)),4,false);
        boolean owner=complete&&result.optBoolean("admin");
        if(owner)a.menuAction(d,panel,"groups","Add member",()->addMember(target,members),false);
        a.put(panel,a.label(complete?"Members":"Known contacts in this group",18,a.INK,true),14,false);
        if(!complete)a.put(panel,a.label("Full member management needs the online group service. Invitations still follow the existing group permissions.",14,a.MUTED,false),5,false);
        if(members.length()==0)a.put(panel,a.label(complete?"No members":"No contact details available",14,a.MUTED,false),6,false);
        for(int i=0;i<members.length();i++){
            JSONObject m=members.optJSONObject(i);if(m==null)continue;
            String user=m.optString("user");
            boolean self=m.optBoolean("self"),isOwner=m.optBoolean("owner");
            String name=self?"You":a.hub.display(m);
            if(name.isEmpty())name="Group member";
            LinearLayout row=a.put(panel,a.line(false),8,false);a.pad(row,4,6);
            if(self)a.hub.avatar(row,a.author(),43,true);else avatar(row,name,43,user);
            LinearLayout copy=a.put(row,a.line(true),10,true);
            a.put(copy,a.label(name,16,a.INK,true),0,false);
            String role=isOwner?"Owner":"Member";
            if(!m.optString("title").isEmpty())role+=" · @"+m.optString("title");
            a.put(copy,a.label(role,13,a.MUTED,false),3,false);
            if(!self){row.setOnClickListener(b->contact(m));row.setContentDescription("Contact info for "+name);}
            if(owner&&!isOwner&&!self&&validUser(user)){
                final String display=name;
                a.put(row,a.iconButton("close","Remove "+display,a.DANGER,b->{
                    d.dismiss();a.confirm("Remove "+display+"?","They will lose access to this shared list and group chat.",()->mutate(target,"remove_member",user));
                }),3,false);
            }
        }
        if(!complete)a.put(panel,a.link("Retry",b->{d.dismiss();group(target);}),8,false);
        a.put(panel,a.link("Done",b->d.dismiss()),6,false);
    }
    private void addMember(JSONObject target,JSONArray members){
        HashSet<String> current=new HashSet<>();
        for(int i=0;i<members.length();i++){JSONObject m=members.optJSONObject(i);if(m!=null)current.add(m.optString("user"));}
        LinearLayout panel=a.line(true);Dialog d=sheet(panel);head(panel,d,"Add member");
        a.put(panel,a.label("Choose an accepted contact to add. For anyone else, share an invitation.",14,a.MUTED,false),9,false);
        int count=0;
        for(JSONObject person:a.hub.contacts(true)){
            String id=person.optString("user");
            if(current.contains(id)||!validUser(id))continue;
            count++;String name=a.hub.display(person);
            LinearLayout row=a.put(panel,a.line(false),8,false);a.pad(row,4,6);
            avatar(row,name,40,id);a.put(row,a.label(name,16,a.INK,true),10,true);
            a.put(row,a.iconButton("plus","Add "+name,a.GREEN,b->{
                d.dismiss();a.confirm("Add "+name+"?","They can read this group’s list and chat history.",()->mutate(target,"add_member",id));
            }),3,false);
        }
        if(count==0)a.put(panel,a.label("All available contacts are already members.",14,a.MUTED,false),10,false);
        a.put(panel,a.link("Back to group info",b->{d.dismiss();group(target);}),12,false);
    }
    private void mutate(JSONObject target,String op,String user){
        call(Cloud.obj("op",op,"room",target.optString("id"),"user",user),r->{
            a.tip("Group updated");clear();group(target);
        },()->{a.tip("Could not update members. Check your owner access and connection.");group(target);});
    }
    void photoSettings(){
        LinearLayout panel=a.line(true);Dialog d=sheet(panel);head(panel,d,"Profile photo visibility");
        a.put(panel,a.label("Keep your current picture private, or let accepted contacts and current group members see it in chats. It is never public.",15,a.MUTED,false),10,false);
        TextView status=a.put(panel,a.label("Checking sharing setting…",14,a.MUTED,false),12,false);
        call(Cloud.obj("op","photo_settings"),r->{
            if(!d.isShowing())return;
            boolean shared=r.optBoolean("share");
            status.setText(shared?"Visible to contacts and groups":"Private");
            Button change=a.put(panel,a.button(shared?"Keep photo private":"Share photo in chats",a.GREEN,b->{
                if(shared){b.setEnabled(false);setSharing(d,false,b);}
                else a.confirm("Share your profile photo?","Accepted contacts and current group members will see your profile picture. You can turn this off at any time.",()->{
                    b.setEnabled(false);setSharing(d,true,b);
                });
            }),14,false);
            change.setMinHeight(a.dp(48));
            a.put(panel,a.link("Done",b->d.dismiss()),6,false);
        },()->{
            if(!d.isShowing())return;
            status.setText("Sharing is unavailable until the chat server is updated. Your picture stays private.");
            a.put(panel,a.link("Done",b->d.dismiss()),10,false);
        });
    }
    private void setSharing(Dialog d,boolean share,View control){
        call(Cloud.obj("op","photo_settings","share",share),r->{
            clear();d.dismiss();a.tip(r.optBoolean("share")?"Profile photo shared with your contacts and groups":"Profile photo is private");
        },()->{if(d.isShowing())control.setEnabled(true);a.tip("Could not save profile photo visibility.");});
    }
}
