package com.vyomantra.momslist;

import org.json.*;
import java.util.*;
import java.nio.charset.StandardCharsets;

/** Three-way merge on stable product IDs. Ambiguous edits go to History. */
final class BasketMerge {
    static String id(JSONArray row,int n){
        String id=row.optString(8,"");
        return id.isEmpty()?UUID.nameUUIDFromBytes((n+"|"+row).getBytes(StandardCharsets.UTF_8)).toString():id;
    }
    static LinkedHashMap<String,JSONArray> rows(String s)throws Exception{
        JSONArray a=new JSONArray(s);
        LinkedHashMap<String,JSONArray> map=new LinkedHashMap<>();
        for(int i=0;i<a.length();i++){
            JSONArray r=a.getJSONArray(i);
            String key=id(r,i);
            while(r.length()<10)r.put(r.length()==7?0:"");
            r.put(8,key);
            if(map.put(key,r)!=null)throw new JSONException("Duplicate product ID");
        }
        return map;
    }
    static String merge(String base,String local,String server){
        if(base==null)return null;
        try{
            Map<String,JSONArray> before=rows(base),mine=rows(local),out=rows(server);
            for(String k:before.keySet()){
                JSONArray old=before.get(k),l=mine.get(k),r=out.get(k);
                if(Objects.equals(String.valueOf(l),old.toString()))continue;
                if(Objects.equals(String.valueOf(l),String.valueOf(r)))continue;
                if(l==null){
                    if(!old.toString().equals(String.valueOf(r)))return null;
                    out.remove(k);continue;
                }
                if(r==null)return null;
                for(int i=0;i<10;i++){
                    if(Objects.equals(l.opt(i),old.opt(i)))continue;
                    if(!Objects.equals(r.opt(i),old.opt(i))&&!Objects.equals(l.opt(i),r.opt(i)))return null;
                    r.put(i,l.opt(i));
                }
            }
            for(String k:mine.keySet())if(!before.containsKey(k)){
                if(out.containsKey(k)&&!out.get(k).toString().equals(mine.get(k).toString()))return null;
                out.put(k,mine.get(k));
            }
            String result=new JSONArray(out.values()).toString();
            if(out.size()>600||result.getBytes(StandardCharsets.UTF_8).length>2200000)return null;
            return result;
        }catch(Exception e){return null;}
    }
}
