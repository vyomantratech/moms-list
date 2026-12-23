package com.vyomantra.momslist;

import android.content.Intent;
import android.net.Uri;
import java.util.regex.Pattern;

/** A single-use ticket is a bearer credential. Keep it out of HTTP requests and logs. */
final class InviteLinks {
    static final String BASE="https://momslist.vyomantratech.com/join/#";
    static final String LEGACY="https://github.com/vyomantratech/moms-list/blob/main/SHARE.md#";
    static final String HANDOFF="com.vyomantra.momslist://join/";
    private static final Pattern CODE=Pattern.compile("[0-9A-Fa-f]{8}(?:-[0-9A-Fa-f]{4}){3}-[0-9A-Fa-f]{12}");

    static String valid(String code){
        return code!=null&&CODE.matcher(code).matches()?code:null;
    }
    static String url(String code){
        if(valid(code)==null)throw new IllegalArgumentException("Invalid invitation");
        return BASE+code;
    }
    private static String ticket(String value,String prefix){
        return value.startsWith(prefix)?valid(value.substring(prefix.length())):null;
    }
    static String shared(String text,boolean manual){
        if(text==null||text.length()>8192)return null;
        text=text.trim();
        if(manual&&valid(text)!=null)return text;
        for(String part:text.split("\\s+")){
            String code=ticket(part,BASE);
            if(code==null)code=ticket(part,LEGACY);
            if(code!=null)return code;
        }
        return null;
    }
    static String incoming(Intent intent){
        if(Intent.ACTION_SEND.equals(intent.getAction())&&"text/plain".equals(intent.getType()))
            return shared(intent.getStringExtra(Intent.EXTRA_TEXT),false);
        Uri data=intent.getData();
        if(!Intent.ACTION_VIEW.equals(intent.getAction())||data==null)return null;
        String value=data.toString();
        String code=ticket(value,BASE);
        return code!=null?code:ticket(value,HANDOFF);
    }
    private InviteLinks(){}
}