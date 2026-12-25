package com.vyomantra.momslist;

import android.content.Context;
import android.os.*;
import org.webrtc.*;
import java.util.*;

/** Audio only. No signalling endpoints or untrusted remote scripts in a WebView. */
final class AudioPeer implements PeerConnection.Observer {
    interface Listener {void description(String sdp);void failed(String message);void connected();void state(String message);}
    private static boolean initialized;
    private PeerConnectionFactory factory;
    private boolean audioStarted,localSet,gatherComplete,failed,disconnecting;
    private long gatherUntil;
    private final Runnable gatherTimeout=()->send(true);
    private final Runnable reconnectTimeout=()->{if(disconnecting)fail("Audio disconnected. Try calling again on a stable network.");};
    private Runnable answerApplied;
    private final Handler main=new Handler(Looper.getMainLooper());
    private final Listener events;
    private PeerConnection peer;
    private AudioSource source;
    private AudioTrack track;
    private boolean sent,closed;
    AudioPeer(Listener cb){events=cb;}
    void start(Context context,String offer,long gatherMs){
        start(context,offer,gatherMs,Collections.emptyList());
    }
    void start(Context context,String offer,long gatherMs,List<PeerConnection.IceServer> relay){
        gatherUntil=SystemClock.elapsedRealtime()+gatherMs;
        if(offer!=null&&!CallSdp.usable(offer)){
            fail("The caller did not supply a usable audio route. Ask them to try again.");return;
        }
        try{
            if(!initialized){
                PeerConnectionFactory.initialize(PeerConnectionFactory.InitializationOptions.builder(context.getApplicationContext()).createInitializationOptions());
                Logging.enableLogToDebugOutput(Logging.Severity.LS_ERROR);
                initialized=true;
            }
            // Each call owns one audio engine. Defer device I/O until ICE actually connects.
            org.webrtc.audio.JavaAudioDeviceModule device=org.webrtc.audio.JavaAudioDeviceModule
                .builder(context.getApplicationContext()).setUseHardwareAcousticEchoCanceler(false)
                .setUseHardwareNoiseSuppressor(false)
                .setAudioRecordErrorCallback(new org.webrtc.audio.JavaAudioDeviceModule.AudioRecordErrorCallback(){
                    public void onWebRtcAudioRecordInitError(String error){fail("Microphone could not start. Check microphone access.");}
                    public void onWebRtcAudioRecordStartError(org.webrtc.audio.JavaAudioDeviceModule.AudioRecordStartErrorCode code,String error){onWebRtcAudioRecordInitError(error);}
                    public void onWebRtcAudioRecordError(String error){fail("Microphone stopped unexpectedly. Please call again.");}
                }).setAudioTrackErrorCallback(new org.webrtc.audio.JavaAudioDeviceModule.AudioTrackErrorCallback(){
                    public void onWebRtcAudioTrackInitError(String error){fail("Audio output could not start. Try another output device.");}
                    public void onWebRtcAudioTrackStartError(org.webrtc.audio.JavaAudioDeviceModule.AudioTrackStartErrorCode code,String error){onWebRtcAudioTrackInitError(error);}
                    public void onWebRtcAudioTrackError(String error){fail("Audio output stopped unexpectedly. Please call again.");}
                }).createAudioDeviceModule();
            try{factory=PeerConnectionFactory.builder().setAudioDeviceModule(device).createPeerConnectionFactory();}
            finally{device.release();}
            List<PeerConnection.IceServer> servers=new ArrayList<>();
            servers.add(PeerConnection.IceServer.builder("stun:stun.l.google.com:19302").createIceServer());
            servers.addAll(relay); // Direct ICE remains eligible; relay is only another route.
            PeerConnection.RTCConfiguration config=new PeerConnection.RTCConfiguration(servers);
            config.sdpSemantics=PeerConnection.SdpSemantics.UNIFIED_PLAN;
            config.iceTransportsType=PeerConnection.IceTransportsType.ALL;
            config.continualGatheringPolicy=PeerConnection.ContinualGatheringPolicy.GATHER_ONCE;
            peer=factory.createPeerConnection(config,this);
            if(peer==null)throw new IllegalStateException();
            peer.setAudioRecording(false);peer.setAudioPlayout(false);
            source=factory.createAudioSource(new MediaConstraints());
            track=factory.createAudioTrack("voice-"+java.util.UUID.randomUUID(),source);
            peer.addTrack(track,Collections.singletonList("voice"));
            if(offer==null)create(true);else peer.setRemoteDescription(new Step(1),new SessionDescription(SessionDescription.Type.OFFER,offer));
        }catch(RuntimeException|LinkageError e){fail("Audio setup failed. Check microphone access and try again.");}
    }
    void answer(String sdp){answer(sdp,null);}
    void answer(String sdp,Runnable afterSet){
        answerApplied=afterSet;
        if(!CallSdp.usable(sdp)){fail("No usable audio route was returned. Try calling again on the same Wi-Fi.");return;}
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
        public void onCreateFailure(String msg){fail("Couldn't prepare the audio connection. Please call again.");}
        public void onSetFailure(String msg){fail("Couldn't apply the audio connection. Please call again.");}
        public void onSetSuccess(){main.post(()->{
            if(closed)return;
            if(step==1)create(false);
            if(step==3&&answerApplied!=null){answerApplied.run();answerApplied=null;}
            if(step==2){
                localSet=true;
                // A COMPLETE callback can be empty, especially after a network
                // transition. Keep the bounded watchdog even after COMPLETE.
                main.postDelayed(gatherTimeout,Math.max(0L,gatherUntil-SystemClock.elapsedRealtime()));
                if(gatherComplete||peer.iceGatheringState()==PeerConnection.IceGatheringState.COMPLETE){gatherComplete=true;send(false);}
            }
        });}
    }
    // The server stores only one SDP per side. Prefer COMPLETE rather than
    // sending an early description that can silently lose later STUN candidates.
    private void send(boolean timeout){
        if(closed||sent||failed||!localSet)return;
        SessionDescription local=peer.getLocalDescription();
        if(local==null||!CallSdp.usable(local.description)){
            if(timeout)fail("Couldn't find an audio route. Try both phones on the same Wi-Fi or another network.");
            return;
        }
        sent=true;main.removeCallbacks(gatherTimeout);events.description(local.description);
    }
    private void fail(String message){
        main.post(()->{if(!closed&&!failed){failed=true;main.removeCallbacks(gatherTimeout);main.removeCallbacks(reconnectTimeout);events.failed(message);}});
    }
    public void onIceGatheringChange(PeerConnection.IceGatheringState s){
        if(s==PeerConnection.IceGatheringState.COMPLETE)main.post(()->{gatherComplete=true;send(false);});
    }
    public void onIceConnectionChange(PeerConnection.IceConnectionState s){
        android.util.Log.i("MLAudio","ICE state "+s);
        // ICE alone is not sufficient: DTLS must also connect before showing call time.
        if(s==PeerConnection.IceConnectionState.FAILED)
            fail("Audio route failed. Try the same Wi-Fi or a different network; some networks need a relay.");
    }
    @Override public void onConnectionChange(PeerConnection.PeerConnectionState state){
        android.util.Log.i("MLAudio","Peer connection state "+state);
        main.post(()->{
            if(closed||failed)return;
            switch(state){
                case CONNECTED:
                    disconnecting=false;main.removeCallbacks(reconnectTimeout);
                    if(!audioStarted){
                        try{peer.setAudioPlayout(true);peer.setAudioRecording(true);audioStarted=true;}
                        catch(RuntimeException e){fail("Couldn't open the microphone or audio output.");return;}
                    }
                    events.connected();break;
                case DISCONNECTED:
                    if(audioStarted&&!disconnecting){
                        disconnecting=true;events.state("Reconnecting audio");main.postDelayed(reconnectTimeout,10000L);
                    }
                    break;
                case FAILED:fail("Audio connection failed. Try the same Wi-Fi or a different network.");break;
                default:break;
            }
        });
    }
    public void onSignalingChange(PeerConnection.SignalingState state){}
    public void onIceConnectionReceivingChange(boolean receiving){}
    public void onIceCandidate(IceCandidate c){main.post(()->{if(gatherComplete)send(false);});}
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
