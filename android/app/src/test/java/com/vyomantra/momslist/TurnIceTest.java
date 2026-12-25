package com.vyomantra.momslist;

import org.json.JSONObject;
import org.junit.Test;
import static org.junit.Assert.*;

public final class TurnIceTest {
    @Test public void allowlistedRelayAndStunOnly() throws Exception {
        JSONObject safe=new JSONObject("{\"ttl\":1020,\"iceServers\":[{\"urls\":[\"stun:stun.cloudflare.com:3478\",\"stun:bad.example:3478\"]},{\"urls\":[\"turn:turn.cloudflare.com:3478?transport=udp\",\"turn:bad.example:3478?transport=udp\"],\"username\":\"ephemeral\",\"credential\":\"temporary\"}]}");
        java.util.List<org.webrtc.PeerConnection.IceServer> servers=TurnIce.parse(safe);
        assertEquals(2,servers.size());
        assertEquals(1,servers.get(0).urls.size());
        assertEquals(1,servers.get(1).urls.size());
        assertEquals("ephemeral",servers.get(1).username);
    }
    @Test public void noValidRelayMeansDirectFallback() throws Exception {
        assertTrue(TurnIce.parse(new JSONObject()).isEmpty());
        assertTrue(TurnIce.parse(new JSONObject("{\"ttl\":100,\"iceServers\":[{\"urls\":[\"stun:stun.cloudflare.com:3478\"]}]}")).isEmpty());
        assertTrue(TurnIce.parse(new JSONObject("{\"ttl\":100,\"iceServers\":[{\"urls\":[\"turn:turn.cloudflare.com:3478?transport=udp\"],\"username\":null,\"credential\":\"x\"}]}")).isEmpty());
        assertTrue(TurnIce.parse(new JSONObject("{\"ttl\":90000,\"iceServers\":[]}")).isEmpty());
    }
}
