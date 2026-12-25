package com.vyomantra.momslist;

import android.app.Dialog;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.net.Uri;
import android.widget.LinearLayout;

/** Only requests deletion; no account or data is removed by the client. */
final class AccountDeletion {
    static final String PRIVACY_URL = "https://momslist.vyomantratech.com/privacy";
    static final String DELETE_URL = "https://momslist.vyomantratech.com/delete-account/";
    private AccountDeletion() {}

    static void add(MainActivity a, LinearLayout panel) {
        LinearLayout box = a.card(panel,8,0);
        a.setting(box,"lock","Privacy policy","",null,v->open(a,PRIVACY_URL));
        a.setting(box,"trash","Delete account","",null,v->show(a));
    }

    static void open(MainActivity a,String url) {
        try { a.startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse(url))); }
        catch(ActivityNotFoundException e) { a.tip("No browser available. Visit "+url); }
    }

    static void show(MainActivity a) {
        String owner=a.me;
        if(owner.isEmpty()) { a.tip("Sign in to request deletion.");return; }
        LinearLayout content=a.line(true);
        Dialog d=a.sheet(content);
        a.heavy(a.put(content,a.label("Delete account",22,a.INK,true),0,false));
        a.put(content,a.label("Request permanent deletion of your Mom’s List account and associated data, including your profile, chats, media and lists. Shared records may affect other members. This will be processed by the team after review; it is not just signing out. Private lists stored on this phone can be erased by clearing the app’s storage after the request is completed.",15,a.MUTED,false),10,false);
        a.put(content,a.label("The team will confirm completion. Some records may need to be kept for legitimate legal or security reasons, as explained in the privacy policy.",14,a.MUTED,false),8,false);
        a.put(content,a.button("Request permanent deletion",a.DANGER,v->{
            if(!owner.equals(a.me)) {d.dismiss();a.tip("Account changed. Sign in again.");return;}
            d.dismiss();
            a.request(()->a.cloud.request("/rest/v1/rpc/request_account_deletion",Cloud.obj(),a.cloud.access()),r->{
                String receipt=r.optString("request_id");
                if(!r.optBoolean("requested")||receipt.isEmpty()) {
                    a.tip("Could not confirm request. Please try again online.");return;
                }
                LinearLayout result=a.line(true);Dialog done=a.sheet(result);
                a.heavy(a.put(result,a.label("Deletion requested",22,a.INK,true),0,false));
                a.put(result,a.label("Your request is recorded. Reference: "+receipt+"\nYour account has not been deleted yet. The team will contact you about processing it.",15,a.MUTED,false),10,false);
                a.put(result,a.button("Close",a.GREEN,b->done.dismiss()),16,false);
            });
        }),18,false);
        a.put(content,a.link("Request via website instead",v->{d.dismiss();open(a,DELETE_URL);}),8,false);
        a.put(content,a.link(a.cancelText(),v->d.dismiss()),4,false);
    }
}
