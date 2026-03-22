package goneepic.imt.meshtastic

import goneepic.imt.data.model.Notice
import goneepic.imt.data.model.Person
import goneepic.imt.data.model.Status
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow

interface MeshtasticCommunicator {
    val connectionState: StateFlow<ConnectionState>
    val receivedPacketEvents: SharedFlow<String>
    val conversationMessages: SharedFlow<ConversationMessage>
    val availableChannels: StateFlow<List<Int>>
    val channelDisplayNames: StateFlow<Map<Int, String>>
    val primaryChannelName: StateFlow<String?>
    val loraPresetName: StateFlow<String?>
    fun sendNotice(notice: Notice)
    fun sendStatusUpdate(person: Person, status: Status)
    fun sendSetupChange(changeType: String, details: Map<String, Any?>)
    fun sendConversationMessage(text: String, channelIndex: Int)
    fun connect()
    fun disconnect()
}


