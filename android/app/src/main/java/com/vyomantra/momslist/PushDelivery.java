package com.vyomantra.momslist;

import android.app.*;
import android.content.*;
import android.net.Uri;
import android.os.Build;
import org.json.JSONObject;
import java.util.Map;
import java.util.UUID;

/** A push is an invalidation, not an invitation/SDP or authority to start audio. */
final class PushDelivery {
    static final String ANSWER="com.vyomantra.momslist.PUSH_ANSWER",DECLINE="com.vyomantra.momslist.PUSH_DECLINE";
    private PushDelivery(){}
    static void receive(Context context,Map<String,String> data){
        Context c=context.getApplicationContext();Cloud cloud=new Cloud(c);
        if(!PushRegistration.available(c)||!PushRegistration.eligible(c,cloud))return;
        long now=System.currentTimeMillis();
        PushEnvelope e=PushEnvelope.parse(data,cloud.uid(),now);
        if(e==null)return;
        if(e.kind.equals("call_end")){
            ended(c,e.owner,e.target);PushRegistration.foreground(c,e);return;
        }
        if(e.kind.equals("basket")&&!PushRegistration.groups(c,e.owner))return;
        if(!e.kind.equals("basket")&&!PushRegistration.comms(c,e.owner))return;
        if(e.kind.equals("call")&&isEnded(c,e.target))return;
        if(!PushRegistration.foreground(c,e))background(c,e);
    }
    /** A foreground callback can race an Activity moving to background. */
    static void background(Context c,PushEnvelope e){
        Cloud cloud=new Cloud(c);
        long remaining=e.expires-System.currentTimeMillis();
        if(remaining<=0||!e.owner.equals(cloud.uid())||!PushRegistration.eligible(c,cloud))return;
        if(e.kind.equals("basket")&&PushRegistration.groups(c,e.owner))group(c,e);
        else if(PushRegistration.comms(c,e.owner)){
            if(e.kind.equals("message"))CallService.message(c);
            else if(e.kind.equals("call"))showIncoming(c,e.owner,e.target,Math.min(30000,remaining),"Mom’s List contact");
        }
    }
    private static synchronized void group(Context c,PushEnvelope e){
        SharedPreferences s=PushRegistration.account(c,e.owner);
        // Use the same revision high-water mark as fallback polling.
        if(s.getLong("alert."+e.target,-1)>=e.revision)return;
        if(Alerts.post(c,e.owner,e.target,"Mom’s List"))s.edit().putLong("alert."+e.target,e.revision).apply();
    }
    private static boolean isEnded(Context c,String call){
        return PushRegistration.state(c).getLong("ended."+call,0)>System.currentTimeMillis();
    }
    static synchronized void ended(Context c,String owner,String id){
        SharedPreferences s=PushRegistration.state(c);long now=System.currentTimeMillis();
        SharedPreferences.Editor editor=s.edit().putLong("ended."+id,now+120000);
        for(String key:s.getAll().keySet())if(key.startsWith("ended.")&&s.getLong(key,0)<now)editor.remove(key);
        editor.apply();
        if(owner.equals(s.getString("ringOwner",""))&&id.equals(s.getString("ringId","")))clearIncoming(c);
    }
    static synchronized void clearIncoming(Context c){
        PushRegistration.state(c).edit().remove("ringOwner").remove("ringId").remove("ringNonce").remove("ringExpiry").apply();
        try{Alerts.manager(c).cancel(CallService.INCOMING);}catch(RuntimeException ignored){}
    }
    private static PendingIntent action(Context c,String action,String owner,String id,String nonce){
        Intent i=new Intent(c,MainActivity.class).setAction(action)
            .setData(new Uri.Builder().scheme("momslist-alert").authority("call").appendPath(id).appendPath(action).build())
            .putExtra("pushOwner",owner).putExtra("pushCall",id).putExtra("pushNonce",nonce)
            .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP|Intent.FLAG_ACTIVITY_CLEAR_TOP);
        return PendingIntent.getActivity(c,action.hashCode(),i,PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
    }
    /** Used by push and the existing authenticated realtime/live-session fallback. */
    static synchronized void showIncoming(Context c,String owner,String id,long remaining,String name){
        if(!PushEnvelope.uuid(owner)||!PushEnvelope.uuid(id)||remaining<=0||isEnded(c,id)||!PushRegistration.permission(c))return;
        Cloud cloud=new Cloud(c);
        if(!owner.equals(cloud.uid())||!PushRegistration.eligible(c,cloud))return;
        SharedPreferences s=PushRegistration.state(c);long now=System.currentTimeMillis();
        if(s.getLong("handled."+id,0)>now)return;
        long expiry=now+Math.min(30000,remaining);
        if(id.equals(s.getString("ringId",""))&&s.getLong("ringExpiry",0)>now)expiry=Math.min(expiry,s.getLong("ringExpiry",expiry));
        String nonce=s.getString("ringNonce","");
        if(!owner.equals(s.getString("ringOwner",""))||!id.equals(s.getString("ringId",""))||nonce.isEmpty())nonce=UUID.randomUUID().toString();
        if(!s.edit().putString("ringOwner",owner).putString("ringId",id).putString("ringNonce",nonce).putLong("ringExpiry",expiry).commit())return;
        try{
            PendingIntent answer=action(c,ANSWER,owner,id,nonce),decline=action(c,DECLINE,owner,id,nonce);
            Notification.Builder b=CallService.notification(c,true).setContentTitle("Incoming voice call")
                .setContentText("Open Mom’s List to answer or decline").setAutoCancel(true);
            if(Build.VERSION.SDK_INT>=31){
                Person caller=new Person.Builder().setName(name==null||name.isEmpty()?"Mom’s List contact":name).setImportant(true).build();
                b.setStyle(Notification.CallStyle.forIncomingCall(caller,decline,answer));
            }else{
                b.addAction(android.R.drawable.ic_menu_call,"Answer",answer)
                    .addAction(android.R.drawable.ic_menu_close_clear_cancel,"Decline",decline);
            }
            if(Build.VERSION.SDK_INT>=26)b.setTimeoutAfter(Math.max(1,expiry-System.currentTimeMillis()));
            Notification alert=b.build();
            // The system loops channel ringtone, respecting its sound/vibration and DND policy.
            // Notification timeout (API 26+), answer, decline, or server cancellation stops it.
            // On older API versions prefer one alert over a potentially unbounded ringtone.
            if(Build.VERSION.SDK_INT>=26)alert.flags|=Notification.FLAG_INSISTENT;
            Alerts.manager(c).notify(CallService.INCOMING,alert);
        }catch(RuntimeException ignored){}
    }
    static boolean isAction(Intent i){return ANSWER.equals(i.getAction())||DECLINE.equals(i.getAction());}
    static final class Action{
        final String call,owner;final boolean answer;
        Action(String c,String o,boolean a){call=c;owner=o;answer=a;}
    }
    /** MainActivity is exported for links. Require the unguessable one-shot
     * secret embedded in the immutable notification PendingIntent. */
    static synchronized Action claim(Context c,Intent i){
        if(!isAction(i))return null;
        Cloud cloud=new Cloud(c);SharedPreferences s=PushRegistration.state(c);
        String owner=i.getStringExtra("pushOwner"),id=i.getStringExtra("pushCall"),nonce=i.getStringExtra("pushNonce");
        if(!PushRegistration.eligible(c,cloud)||!PushEnvelope.uuid(owner)||!owner.equals(cloud.uid())
            ||!PushEnvelope.uuid(id)||!PushEnvelope.uuid(nonce)||!id.equals(s.getString("ringId",""))
            ||!owner.equals(s.getString("ringOwner",""))||!nonce.equals(s.getString("ringNonce",""))
            ||s.getLong("ringExpiry",0)<=System.currentTimeMillis()||isEnded(c,id))return null;
        SharedPreferences.Editor editor=s.edit().remove("ringNonce").putLong("handled."+id,s.getLong("ringExpiry",0));
        for(String key:s.getAll().keySet())if(key.startsWith("handled.")&&s.getLong(key,0)<System.currentTimeMillis())editor.remove(key);
        if(!editor.commit())return null;
        try{Alerts.manager(c).cancel(CallService.INCOMING);}catch(RuntimeException ignored){}
        return new Action(id,owner,ANSWER.equals(i.getAction()));
    }
}
