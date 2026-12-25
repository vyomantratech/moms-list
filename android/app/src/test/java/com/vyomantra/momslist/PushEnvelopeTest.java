package com.vyomantra.momslist;

import org.junit.Test;
import java.util.HashMap;
import java.util.Map;
import static org.junit.Assert.*;

public class PushEnvelopeTest {
    static final String OWNER="11111111-1111-4111-8111-111111111111",OTHER="22222222-2222-4222-8222-222222222222",
        ID="33333333-3333-4333-8333-333333333333",TARGET="44444444-4444-4444-8444-444444444444";
    Map<String,String> data(String kind){
        Map<String,String> d=new HashMap<>();
        d.put("v","1");d.put("kind",kind);d.put("owner",OWNER);d.put("id",ID);d.put("target",TARGET);d.put("expires","2000");
        return d;
    }
    @Test public void onlyCurrentAccountReceives(){
        assertNotNull(PushEnvelope.parse(data("call"),OWNER,1000));
        assertNull(PushEnvelope.parse(data("call"),OTHER,1000));
        assertNull(PushEnvelope.parse(data("call"),"",1000));
    }
    @Test public void rejectsLateOrMalformed(){
        assertNull(PushEnvelope.parse(data("call"),OWNER,2000));
        assertNull(PushEnvelope.parse(data("open_browser"),OWNER,1000));
        Map<String,String> d=data("call");d.put("target","malformed");
        assertNull(PushEnvelope.parse(d,OWNER,1000));
    }
    @Test public void groupRevisionRequired(){
        Map<String,String> d=data("basket");
        assertNull(PushEnvelope.parse(d,OWNER,1000));
        d.put("revision","5");
        assertEquals(5L,PushEnvelope.parse(d,OWNER,1000).revision);
    }
}
