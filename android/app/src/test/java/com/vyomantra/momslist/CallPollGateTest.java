package com.vyomantra.momslist;

import org.junit.Test;
import static org.junit.Assert.*;

public final class CallPollGateTest {
    @Test public void idlePollCannotBlockDialOrAnswer(){
        CallPollGate gate=new CallPollGate();
        assertTrue(gate.begin(0)); // Idle status RPC is still in flight.
        gate.reset(1); // Dial or answer starts before it completes.
        assertTrue(gate.begin(1)); // New call must read the remote answer.
        assertFalse(gate.finish(0)); // Stale response/failure is ignored.
        assertFalse(gate.begin(1)); // It did not clear the new call's active poll.
        assertTrue(gate.finish(1));
        assertTrue(gate.begin(1)); // Continue polling while connecting.
    }
    @Test public void hangupPreventsPreviousPollFromTouchingNextCall(){
        CallPollGate gate=new CallPollGate();
        gate.reset(4);assertTrue(gate.begin(4));
        gate.reset(5); // End.
        assertFalse(gate.finish(4));
        gate.reset(6); // Next call.
        assertTrue(gate.begin(6));
        assertFalse(gate.finish(4));
        assertTrue(gate.finish(6));
        assertFalse(gate.finish(6)); // Duplicate callback cannot change the gate.
    }
}
