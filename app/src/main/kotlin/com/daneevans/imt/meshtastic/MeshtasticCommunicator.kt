package goneepic.imt.meshtastic

import goneepic.imt.data.model.Notice
import goneepic.imt.data.model.Person
import goneepic.imt.data.model.Status
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow

interface MeshtasticCommunicator {
    val connectionState: StateFlow<ConnectionState>
    val receivedPacketEvents: SharedFlow<String>
    fun sendNotice(notice: Notice)
    fun sendStatusUpdate(person: Person, status: Status)
    fun sendSetupChange(changeType: String, details: Map<String, Any?>)
    fun connect()
    fun disconnect()
}


