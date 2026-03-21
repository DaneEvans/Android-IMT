package org.meshtastic.core.model

import android.os.Parcel
import android.os.Parcelable

enum class MessageStatus {
    UNKNOWN,
    RECEIVED,
    QUEUED,
    ENROUTE,
    DELIVERED,
    ERROR,
}

class DataPacket(
    var to: String? = ID_BROADCAST,
    var bytes: ByteArray? = null,
    var dataType: Int = 0,
    var from: String? = ID_LOCAL,
    var time: Long = System.currentTimeMillis(),
    var id: Int = 0,
    var status: MessageStatus? = MessageStatus.UNKNOWN,
    var hopLimit: Int = 0,
    var channel: Int = 0,
    var wantAck: Boolean = true,
    var hopStart: Int = 0,
    var snr: Float = 0f,
    var rssi: Int = 0,
    var replyId: Int? = null,
    var relayNode: Int? = null,
    var relays: Int = 0,
    var viaMqtt: Boolean = false,
    var emoji: Int = 0,
    var sfppHash: ByteArray? = null,
    var transportMechanism: Int = 0,
) : Parcelable {

    constructor(parcel: Parcel) : this() {
        readFromParcel(parcel)
    }

    fun readFromParcel(parcel: Parcel) {
        to = parcel.readString()
        bytes = parcel.createByteArray()
        dataType = parcel.readInt()
        from = parcel.readString()
        time = parcel.readLong()
        id = parcel.readInt()

        status = if (parcel.readInt() != 0) {
            val name = parcel.readString()
            try {
                if (name != null) MessageStatus.valueOf(name) else MessageStatus.UNKNOWN
            } catch (_: IllegalArgumentException) {
                MessageStatus.UNKNOWN
            }
        } else {
            null
        }

        hopLimit = parcel.readInt()
        channel = parcel.readInt()
        wantAck = parcel.readInt() != 0
        hopStart = parcel.readInt()
        snr = parcel.readFloat()
        rssi = parcel.readInt()
        replyId = if (parcel.readInt() == 0) null else parcel.readInt()
        relayNode = if (parcel.readInt() == 0) null else parcel.readInt()
        relays = parcel.readInt()
        viaMqtt = parcel.readInt() != 0
        emoji = parcel.readInt()
        sfppHash = parcel.createByteArray()
        transportMechanism = parcel.readInt()
    }

    override fun writeToParcel(parcel: Parcel, flags: Int) {
        parcel.writeString(to)
        parcel.writeByteArray(bytes)
        parcel.writeInt(dataType)
        parcel.writeString(from)
        parcel.writeLong(time)
        parcel.writeInt(id)

        if (status != null) {
            parcel.writeInt(1)
            parcel.writeString(status?.name)
        } else {
            parcel.writeInt(0)
        }

        parcel.writeInt(hopLimit)
        parcel.writeInt(channel)
        parcel.writeInt(if (wantAck) 1 else 0)
        parcel.writeInt(hopStart)
        parcel.writeFloat(snr)
        parcel.writeInt(rssi)

        if (replyId != null) {
            parcel.writeInt(1)
            parcel.writeInt(replyId ?: 0)
        } else {
            parcel.writeInt(0)
        }

        if (relayNode != null) {
            parcel.writeInt(1)
            parcel.writeInt(relayNode ?: 0)
        } else {
            parcel.writeInt(0)
        }

        parcel.writeInt(relays)
        parcel.writeInt(if (viaMqtt) 1 else 0)
        parcel.writeInt(emoji)
        parcel.writeByteArray(sfppHash)
        parcel.writeInt(transportMechanism)
    }

    override fun describeContents(): Int = 0

    companion object CREATOR : Parcelable.Creator<DataPacket> {
        const val ID_BROADCAST = "^all"
        const val ID_LOCAL = "^local"

        override fun createFromParcel(parcel: Parcel): DataPacket = DataPacket(parcel)

        override fun newArray(size: Int): Array<DataPacket?> = arrayOfNulls(size)
    }
}
