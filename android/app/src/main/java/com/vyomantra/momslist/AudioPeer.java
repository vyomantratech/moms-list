package com.vyomantra.momslist;

import android.content.Context;
import android.os.*;
import org.webrtc.*;
import java.util.*;

/** Audio only. No signalling endpoints or untrusted remote scripts in a WebView. */
final class AudioPeer implements PeerConnection.Observer {
    interface Listener {void description(String sdp);void failed(String message);void connected();}
    private static boolean initialized;
    private PeerConnectionFactory factory;
    private boolean audioStarted;
    private Runnable answerApplied;
    private final Handler main=new Handler(Looper.getMainLooper());
    private final Listener events;
    private PeerConnection peer;
    private AudioSource source;
    private AudioTrack track;
    private boolean sent,closed;
    AudioPeer(Listener cb){events=cb;}
    void start(Context context,String offer){
        try{
            if(!initialized){
                PeerConnectionFactory.initialize(PeerConnectionFactory.InitializationOptions.builder(context.getApplicationContext()).createInitializationOptions());
                Logging.enableLogToDebugOutput(Logging.Severity.LS_ERROR);
                initialized=true;
            }
            // Each call owns one audio engine. Defer device I/O until ICE actually connects.
            org.webrtc.audio.JavaAudioDeviceModule device=org.webrtc.audio.JavaAudioDeviceModule
                .builder(context.getApplicationContext()).setUseHardwareAcousticEchoCanceler(false)
                .setUseHardwareNoiseSuppressor(false).createAudioDeviceModule();
            try{factory=PeerConnectionFactory.builder().setAudioDeviceModule(device).createPeerConnectionFactory();}
            finally{device.release();}
            List<PeerConnection.IceServer> servers=Collections.singletonList(
                PeerConnection.IceServer.builder("stun:stun.l.google.com:19302").createIceServer());
            PeerConnection.RTCConfiguration config=new PeerConnection.RTCConfiguration(servers);
            config.sdpSemantics=PeerConnection.SdpSemantics.UNIFIED_PLAN;
            peer=factory.createPeerConnection(config,this);
            if(peer==null)throw new IllegalStateException();
            peer.setAudioRecording(false);peer.setAudioPlayout(false);
            source=factory.createAudioSource(new MediaConstraints());
            track=factory.createAudioTrack("voice-"+java.util.UUID.randomUUID(),source);
            peer.addTrack(track,Collections.singletonList("voice"));
            if(offer==null)create(true);else peer.setRemoteDescription(new Step(1),new SessionDescription(SessionDescription.Type.OFFER,offer));
        }catch(RuntimeException|LinkageError e){fail();}
    }
    void answer(String sdp){answer(sdp,null);}
    void answer(String sdp,Runnable afterSet){
        answerApplied=afterSet;
        if(peer!=null&&!closed)peer.setRemoteDescription(new Step(3),new SessionDescription(SessionDescription.Type.ANSWER,sdp));
    }
    void mute(boolean muted){if(track!=null)track.setEnabled(!muted);}
    private void create(boolean offer){
        if(closed)return;
        if(offer)peer.createOffer(new Step(0),new MediaConstraints());
        else peer.createAnswer(new Step(0),new MediaConstraints());
    }
    private class Step implements SdpObserver {
        final int step;
        Step(int s){step=s;}
        public void onCreateSuccess(SessionDescription s){main.post(()->{if(!closed)peer.setLocalDescription(new Step(2),s);});}
        public void onCreateFailure(String msg){fail();}
        public void onSetFailure(String msg){fail();}
        public void onSetSuccess(){main.post(()->{
            if(closed)return;
            if(step==1)create(false);
            if(step==3&&answerApplied!=null){answerApplied.run();answerApplied=null;}
            if(step==2)main.postDelayed(AudioPeer.this::send,5000);
        });}
    }
    private void send(){
        if(closed||sent)return;
        SessionDescription local=peer.getLocalDescription();
        if(local==null)return;
        sent=true;events.description(local.description);
    }
    private void fail(){main.post(()->{if(!closed)events.failed("Audio couldn't connect. Try another network or send a voice note.");});}
    public void onIceGatheringChange(PeerConnection.IceGatheringState s){
        if(s==PeerConnection.IceGatheringState.COMPLETE)main.post(this::send);
    }
    public void onIceConnectionChange(PeerConnection.IceConnectionState s){
        if(s==PeerConnection.IceConnectionState.FAILED)fail();
        if(s==PeerConnection.IceConnectionState.CONNECTED||s==PeerConnection.IceConnectionState.COMPLETED)
            main.post(()->{
                if(closed||audioStarted)return;
                audioStarted=true;
                peer.setAudioPlayout(true);peer.setAudioRecording(true);
                events.connected();
            });
    }
    public void onSignalingChange(PeerConnection.SignalingState state){}
    public void onIceConnectionReceivingChange(boolean receiving){}
    public void onIceCandidate(IceCandidate c){}
    public void onIceCandidatesRemoved(IceCandidate[] c){}
    public void onAddStream(MediaStream stream){}
    public void onRemoveStream(MediaStream stream){}
    public void onDataChannel(DataChannel c){}
    public void onRenegotiationNeeded(){}
    public void onAddTrack(RtpReceiver receiver,MediaStream[] streams){}
    void close(){
        closed=true;main.removeCallbacksAndMessages(null);
        if(peer!=null){
            if(audioStarted){peer.setAudioRecording(false);peer.setAudioPlayout(false);}
            peer.dispose();peer=null;
        }
        if(track!=null){track.dispose();track=null;}
        if(source!=null){source.dispose();source=null;}
        if(factory!=null){factory.dispose();factory=null;}
    }
}
