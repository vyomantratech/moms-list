package com.vyomantra.momslist;

import org.json.JSONObject;
import org.junit.Test;
import static org.junit.Assert.*;

public class ProfileSetupTest {
    private JSONObject account(String provider,String created,String signed,String marker)throws Exception{
        return new JSONObject().put("app_metadata",new JSONObject().put("provider",provider))
            .put("created_at",created).put("last_sign_in_at",signed)
            .put("user_metadata",new JSONObject().put("name","Provider Name").put(ProfileSetup.KEY,marker));
    }
    @Test public void freshGoogleSignInRequiresSetup()throws Exception{
        JSONObject u=account("google","2026-12-24T12:23:44.012345Z","2026-12-24T12:23:45.980103+00:00","");
        assertTrue(ProfileSetup.required(u,true,false));
        assertFalse(ProfileSetup.required(u,false,false));
    }
    @Test public void existingAndLinkedAccountsRetainIdentity()throws Exception{
        assertFalse(ProfileSetup.required(account("google","2026-12-20T12:23:44Z","2026-12-24T12:23:44Z",""),true,false));
        assertFalse(ProfileSetup.required(account("email","2026-12-24T12:23:44Z","2026-12-24T12:23:45Z",""),true,false));
    }
    @Test public void interruptedSetupResumesAcrossSignIn()throws Exception{
        assertTrue(ProfileSetup.required(account("google","","",ProfileSetup.PENDING),false,false));
        assertTrue(ProfileSetup.required(account("google","","",""),false,true));
        assertFalse(ProfileSetup.required(account("google","","",ProfileSetup.COMPLETE),true,true));
    }
    @Test public void usernameRulesMatchServer(){
        assertEquals("shopper_25",ProfileSetup.normalizeHandle(" Shopper_25 "));
        assertTrue(ProfileSetup.validHandle("shopper_25"));
        for(String value:new String[]{"shop","!shop","1shop","sh","shop-per","shop per","abcdefghijklmnopqrstuvwxy"}){
            if(value.equals("shop"))assertTrue(ProfileSetup.validHandle(value));else assertFalse(value,ProfileSetup.validHandle(value));
        }
    }
}
