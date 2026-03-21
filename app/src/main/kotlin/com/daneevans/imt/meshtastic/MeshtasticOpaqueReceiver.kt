package goneepic.imt.meshtastic

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.util.Log

class MeshtasticOpaqueReceiver : BroadcastReceiver() {

    companion object {
        private const val TAG = "MeshtasticOpaqueRx"
        private const val ACTION_RECEIVED_OPAQUE_PROXY = "goneepic.imt.RECEIVED_OPAQUE_PROXY"
        private const val ACTION_RECEIVED = "com.geeksville.mesh.RECEIVED"
        private const val ACTION_RECEIVED_OPAQUE = "com.geeksville.mesh.RECEIVED_OPAQUE"
        private const val ACTION_RECEIVED_PACKET = "com.geeksville.mesh.RECEIVED_PACKET"
        private const val EXTRA_PAYLOAD = "com.geeksville.mesh.Payload"
        private const val EXTRA_PORTNUM = "com.geeksville.mesh.PortNum"
        private const val EXTRA_SENDER_ID = "goneepic.imt.SenderId"
    }

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        if (!shouldForward(action)) {
            Log.d(TAG, "Ignoring manifest RX action=$action")
            return
        }

        val portNum = action.substringAfterLast('.').toIntOrNull() ?: -1
        val payloadBytes = extractPayloadBytes(intent, action)
        val senderId = extractSenderId(intent, action)
        val explicitPortNum = try {
            intent.getIntExtra(EXTRA_PORTNUM, portNum)
        } catch (e: Exception) {
            Log.w(TAG, "Could not read port for action=$action: ${e.javaClass.simpleName}")
            portNum
        }

        Log.d(TAG, "Manifest RX action=$action port=$explicitPortNum bytes=${payloadBytes?.size ?: 0} from=${senderId ?: "<unknown>"}")

        val forward = Intent(ACTION_RECEIVED_OPAQUE_PROXY).apply {
            `package` = context.packageName
            putExtra("sourceAction", action)
            putExtra(EXTRA_PORTNUM, explicitPortNum)
            senderId?.let { putExtra(EXTRA_SENDER_ID, it) }
            payloadBytes?.let {
                putExtra(EXTRA_PAYLOAD, it)
            }
        }
        context.sendBroadcast(forward)
    }

    private fun shouldForward(action: String): Boolean {
        return action == ACTION_RECEIVED_OPAQUE ||
            action == ACTION_RECEIVED ||
            action == ACTION_RECEIVED_PACKET ||
            action.startsWith("$ACTION_RECEIVED.")
    }

    private fun extractPayloadBytes(intent: Intent, action: String): ByteArray? {
        val extras = try {
            intent.extras
        } catch (e: Exception) {
            Log.w(TAG, "Could not read extras for action=$action: ${e.javaClass.simpleName}")
            null
        } ?: return null

        return extractPayloadFromBundle(extras, action)
    }

    private fun extractPayloadFromBundle(extras: Bundle, action: String): ByteArray? {
        val classLoaders = listOf(
            org.meshtastic.core.model.DataPacket::class.java.classLoader,
            com.geeksville.mesh.DataPacket::class.java.classLoader,
        )

        for (classLoader in classLoaders) {
            try {
                extras.classLoader = classLoader
                val raw = extras.get(EXTRA_PAYLOAD)
                extractPayloadFromRaw(raw)?.let { return it }
            } catch (e: Exception) {
                Log.w(TAG, "Could not unwrap payload for action=$action: ${e.javaClass.simpleName}")
            }
        }

        return null
    }

    private fun extractPayloadFromRaw(raw: Any?): ByteArray? {
        return when (raw) {
            is ByteArray -> raw
            is org.meshtastic.core.model.DataPacket -> raw.bytes
            is com.geeksville.mesh.DataPacket -> raw.bytes
            else -> null
        }
    }

    private fun extractSenderId(intent: Intent, action: String): String? {
        val extras = try {
            intent.extras
        } catch (e: Exception) {
            Log.w(TAG, "Could not read sender for action=$action: ${e.javaClass.simpleName}")
            null
        } ?: return null

        val classLoaders = listOf(
            org.meshtastic.core.model.DataPacket::class.java.classLoader,
            com.geeksville.mesh.DataPacket::class.java.classLoader,
        )

        for (classLoader in classLoaders) {
            try {
                extras.classLoader = classLoader
                when (val raw = extras.get(EXTRA_PAYLOAD)) {
                    is org.meshtastic.core.model.DataPacket -> return raw.from
                    is com.geeksville.mesh.DataPacket -> return raw.from
                }
            } catch (e: Exception) {
                Log.w(TAG, "Could not unwrap sender for action=$action: ${e.javaClass.simpleName}")
            }
        }

        return null
    }
}
