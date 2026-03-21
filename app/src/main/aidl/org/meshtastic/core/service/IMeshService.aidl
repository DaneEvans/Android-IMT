package org.meshtastic.core.service;

import org.meshtastic.core.model.DataPacket;

interface IMeshService {
    void subscribeReceiver(String packageName, String receiverName);
    void setOwner(in String user);
    void setRemoteOwner(in int requestId, in int destNum, in byte []payload);
    void getRemoteOwner(in int requestId, in int destNum);
    String getMyId();
    int getPacketId();
    void send(inout DataPacket packet);
}
