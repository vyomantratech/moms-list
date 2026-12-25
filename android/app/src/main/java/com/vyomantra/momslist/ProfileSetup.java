package com.vyomantra.momslist;

import org.json.JSONObject;
import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.Locale;
import java.util.TimeZone;

/** UI-only onboarding state, never an authorization decision. */
final class ProfileSetup {
    static final String KEY="moms_profile_setup", PENDING="pending", COMPLETE="complete";
    private ProfileSetup(){}
    static String marker(JSONObject user){
        JSONObject metadata=user.optJSONObject("user_metadata");
        return metadata==null?"":metadata.optString(KEY,"");
    }
    static boolean required(JSONObject user,boolean googleCallback,boolean localPending){
        String marker=marker(user);
        if(COMPLETE.equals(marker))return false;
        if(localPending||PENDING.equals(marker))return true;
        if(!googleCallback)return false;
        JSONObject app=user.optJSONObject("app_metadata");
        // An email/password account that linked Google has its own signup flow.
        if(app!=null&&!app.optString("provider","google").equals("google"))return false;
        Long created=timestamp(user.optString("created_at",""));
        Long signed=timestamp(user.optString("last_sign_in_at",""));
        // New OAuth accounts are created and signed in by the same server
        // operation. Use server timestamps instead of the phone's clock.
        return created!=null&&signed!=null&&Math.abs(signed-created)<=120000L;
    }
    private static Long timestamp(String input){
        if(input.isEmpty())return null;
        // GoTrue emits ISO-8601 UTC timestamps, including optional microseconds
        // and either Z or +00:00. Normalize to milliseconds for Android API 23.
        String value=input.replaceFirst("\\.(\\d{3})\\d+(?=Z|[+-]\\d{2}:?\\d{2}$)",".$1");
        value=value.replaceFirst("Z$","+0000").replaceFirst("([+-]\\d{2}):(\\d{2})$","$1$2");
        for(String format:new String[]{"yyyy-MM-dd'T'HH:mm:ss.SSSZ","yyyy-MM-dd'T'HH:mm:ssZ"}){
            SimpleDateFormat parser=new SimpleDateFormat(format,Locale.ROOT);
            parser.setLenient(false);parser.setTimeZone(TimeZone.getTimeZone("UTC"));
            try{return parser.parse(value).getTime();}catch(ParseException ignored){}
        }
        return null;
    }
    static String normalizeHandle(String value){return value.trim().toLowerCase(Locale.ROOT);}
    static boolean validHandle(String value){return value.matches("[a-z][a-z0-9_]{2,23}");}
}
