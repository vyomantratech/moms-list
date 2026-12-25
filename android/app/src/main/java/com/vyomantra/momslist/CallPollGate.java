package com.vyomantra.momslist;

/** One ring-status poll per call generation; stale network replies cannot
 * block the next call or clear that next call's in-flight poll. Main thread only. */
final class CallPollGate {
    private int generation;
    private boolean pending;
    void reset(int generation){
        this.generation=generation;pending=false;
    }
    boolean begin(int generation){
        if(this.generation!=generation||pending)return false;
        pending=true;return true;
    }
    boolean finish(int generation){
        if(this.generation!=generation||!pending)return false;
        pending=false;return true;
    }
}
