package com.vyomantra.momslist;

import com.google.firebase.messaging.FirebaseMessagingService;
import com.google.firebase.messaging.RemoteMessage;

/** No exported service, no Firebase credentials, no background microphone. */
public final class MomsMessagingService extends FirebaseMessagingService {
    @Override public void onRegistered(String fid){PushRegistration.registered(this,fid);}
    @Override public void onMessageReceived(RemoteMessage message){PushDelivery.receive(this,message.getData());}
}
