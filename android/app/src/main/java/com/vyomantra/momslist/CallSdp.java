package com.vyomantra.momslist;

/** Non-trickle SDP: the family RPC carries a complete offer/answer once. */
final class CallSdp {
    static final long MAX_GATHER_MS=12000L;
    static final long CONNECTION_MS=30000L;
    static long answerGatherBudget(long remainingMs){
        // Leave room for the answer RPC within the existing server ringing window.
        return Math.max(0L,Math.min(MAX_GATHER_MS,remainingMs-2500L));
    }
    static boolean usable(String sdp){
        if(sdp==null||sdp.length()<20||sdp.length()>60000||!sdp.startsWith("v=0"))return false;
        boolean audio=false,candidate=false;
        for(String line:sdp.split("\\r?\\n")){
            if(line.startsWith("m="))audio=line.startsWith("m=audio ")&&!line.startsWith("m=audio 0 ");
            if(audio&&line.startsWith("a=candidate:"))candidate=true;
        }
        return candidate;
    }
    private CallSdp(){}
}
