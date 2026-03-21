package com.daneevans.imt.meshtastic

import com.daneevans.imt.data.model.Notice
import com.daneevans.imt.data.model.Person
import com.daneevans.imt.data.model.Status
import kotlinx.coroutines.flow.StateFlow

interface MeshtasticCommunicator {
    val connectionState: StateFlow<ConnectionState>
    fun sendNotice(notice: Notice)
    fun sendStatusUpdate(person: Person, status: Status)
    fun connect()
    fun disconnect()
}
