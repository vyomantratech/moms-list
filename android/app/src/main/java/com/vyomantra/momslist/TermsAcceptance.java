package com.vyomantra.momslist;

import android.content.SharedPreferences;
import android.view.View;
import android.widget.LinearLayout;

/** A local, account-scoped UI prerequisite, not a server authorization claim. */
final class TermsAcceptance {
    static final String URL="https://momslist.vyomantratech.com/terms";
    static final String KEY="acceptedTermsVersion";
    // Website revision plus the explicit community rules shown below.
    // Bump this when the approved terms or rules change.
    static final String VERSION="2026-12-23-ugc1";
    private TermsAcceptance(){}

    static boolean accepted(MainActivity a){
        return !a.me.isEmpty()&&a.account!=null&&VERSION.equals(a.account.getString(KEY,""));
    }

    static void addLink(MainActivity a,LinearLayout panel){
        a.setting(a.card(panel,8,0),"lock","Terms of Service","",null,v->AccountDeletion.open(a,URL));
    }

    static void show(MainActivity a){
        a.nav.setVisibility(View.GONE);
        a.serif(a.put(a.page,a.label("Terms of Service",29,a.INK,true),28,false));
        a.sub("Before you create or share lists, photos, voice notes or messages, please read and accept the Mom’s List terms and community rules.");
        a.put(a.page,a.link("Read the Terms of Service",v->AccountDeletion.open(a,URL)),14,false);
        a.put(a.page,a.link("Read the privacy policy",v->AccountDeletion.open(a,AccountDeletion.PRIVACY_URL)),4,false);
        a.put(a.page,a.label("Community rules",18,a.INK,true),18,false);
        a.sub("Respect others. Do not post or share harassment, bullying, threats, hate, sexual exploitation, unlawful content, spam, impersonation or material you do not have permission to use. Report abusive content or accounts with the in-app report controls. You can block unwanted contacts.");
        final String owner=a.me;
        final SharedPreferences account=a.account;
        a.action("I agree and continue",a.GREEN,v->{
            if(owner.isEmpty()||!owner.equals(a.me)||account!=a.account)return;
            // The only production write of the accepted version is a deliberate tap.
            if(!account.edit().putString(KEY,VERSION).commit()){
                a.tip("Could not save acceptance. Please try again.");return;
            }
            if(a.cloud.setupPending())a.screen(4);
            else a.finishSignIn();
        });
        a.put(a.page,a.link("Decline and sign out",v->a.signOutPrompt()),12,false);
        // Account deletion and policy information remain accessible without consent.
        a.put(a.page,a.link("Delete account",v->AccountDeletion.show(a)),5,false);
    }
}
