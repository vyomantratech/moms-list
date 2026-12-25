package com.vyomantra.momslist;

import java.util.Map;
import java.util.UUID;

/** Strict, data-only routing hint. It is never authority for a call or content read. */
final class PushEnvelope {
    final String id,owner,kind,target;
    final long expires,revision;
    private PushEnvelope(String id,String owner,String kind,String target,long expires,long revision){
        this.id=id;this.owner=owner;this.kind=kind;this.target=target;this.expires=expires;this.revision=revision;
    }
    static boolean uuid(String v){
        try{return v!=null&&v.length()==36&&UUID.fromString(v).toString().equals(v);}catch(IllegalArgumentException e){return false;}
    }
    static PushEnvelope parse(Map<String,String> d,String account,long now){
        if(d==null||!"1".equals(d.get("v"))||!uuid(account)||!account.equals(d.get("owner")))return null;
        String kind=d.get("kind"),id=d.get("id"),target=d.get("target");
        if(!uuid(id)||!uuid(target)||kind==null||(!kind.equals("basket")&&!kind.equals("message")&&!kind.equals("call")&&!kind.equals("call_end")))return null;
        try{
            long expiry=Long.parseLong(d.get("expires"));
            long rev=kind.equals("basket")?Long.parseLong(d.get("revision")):-1;
            if(expiry<=now||expiry-now>86400000L||kind.equals("basket")&&rev<0)return null;
            return new PushEnvelope(id,account,kind,target,expiry,rev);
        }catch(RuntimeException ex){return null;}
    }
}
