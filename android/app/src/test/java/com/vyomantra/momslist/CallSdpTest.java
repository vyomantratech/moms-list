package com.vyomantra.momslist;

import org.junit.Test;
import static org.junit.Assert.*;

public final class CallSdpTest {
    private static final String HEADER="v=0\r\ns=-\r\nt=0 0\r\n";
    private static final String AUDIO="m=audio 9 UDP/TLS/RTP/SAVPF 111\r\n";
    private static final String CANDIDATE="a=candidate:1 1 udp 100 192.0.2.1 12345 typ host\r\n";

    @Test public void needsAudioCandidate(){
        assertTrue(CallSdp.usable(HEADER+AUDIO+CANDIDATE));
        assertFalse(CallSdp.usable(HEADER+AUDIO));
        assertFalse(CallSdp.usable(HEADER+"m=video 9 UDP/TLS/RTP/SAVPF 100\r\n"+CANDIDATE));
        assertFalse(CallSdp.usable(HEADER+"m=audio 0 UDP/TLS/RTP/SAVPF 111\r\n"+CANDIDATE));
        assertFalse(CallSdp.usable(null));
    }

    @Test public void lateAnswerLeavesTimeForSignaling(){
        assertEquals(12000L,CallSdp.answerGatherBudget(29000L));
        assertEquals(5500L,CallSdp.answerGatherBudget(8000L));
        assertEquals(0L,CallSdp.answerGatherBudget(1500L));
        assertEquals(0L,CallSdp.answerGatherBudget(-1L));
    }
}
