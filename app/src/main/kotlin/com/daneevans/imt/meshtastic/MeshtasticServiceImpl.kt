package com.daneevans.imt.meshtastic

import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.ServiceConnection
import android.os.Build
import android.os.IBinder
import android.util.Log
import com.daneevans.imt.data.model.Notice
import com.daneevans.imt.data.model.Person
import com.daneevans.imt.data.model.Status
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONObject
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class MeshtasticServiceImpl @Inject constructor(
    @ApplicationContext private val context: Context
) : MeshtasticCommunicator {

    companion object {
        private const val TAG = "MeshtasticServiceImpl"
        private const val MESHTASTIC_PACKAGE = "com.geeksville.mesh"
        private const val ACTION_SERVICE_CONNECTED = "com.geeksville.mesh.SERVICE_CONNECTED"
        private const val ACTION_RECEIVED_OPAQUE = "com.geeksville.mesh.RECEIVED_OPAQUE"
        private const val EXTRA_PAYLOAD = "com.geeksville.mesh.Payload"
        private const val IMT_CHANNEL = "IMT"
        private const val MSG_TYPE_NOTICE = "NOTICE"
        private const val MSG_TYPE_STATUS = "STATUS"
    }

    private val _connectionState = MutableStateFlow(ConnectionState.DISCONNECTED)
    override val connectionState: StateFlow<ConnectionState> = _connectionState.asStateFlow()

    private var meshService: IBinder? = null

    private val serviceConnection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, service: IBinder?) {
            Log.d(TAG, "Meshtastic service connected")
            meshService = service
            _connectionState.value = ConnectionState.CONNECTED
        }

        override fun onServiceDisconnected(name: ComponentName?) {
            Log.d(TAG, "Meshtastic service disconnected")
            meshService = null
            _connectionState.value = ConnectionState.DISCONNECTED
        }
    }

    private val messageReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            when (intent.action) {
                ACTION_RECEIVED_OPAQUE -> handleReceivedMessage(intent)
                ACTION_SERVICE_CONNECTED -> {
                    Log.d(TAG, "Service connected broadcast received")
                    _connectionState.value = ConnectionState.CONNECTED
                }
            }
        }
    }

    private fun handleReceivedMessage(intent: Intent) {
        try {
            val payloadBytes = intent.getByteArrayExtra(EXTRA_PAYLOAD) ?: return
            val json = JSONObject(String(payloadBytes, Charsets.UTF_8))
            val type = json.optString("type")
            Log.d(TAG, "Received IMT message type: $type")
        } catch (e: Exception) {
            Log.e(TAG, "Error handling received message", e)
        }
    }

    override fun connect() {
        _connectionState.value = ConnectionState.CONNECTING
        try {
            val filter = IntentFilter().apply {
                addAction(ACTION_RECEIVED_OPAQUE)
                addAction(ACTION_SERVICE_CONNECTED)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.registerReceiver(messageReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
            } else {
                context.registerReceiver(messageReceiver, filter)
            }

            val intent = Intent().apply {
                setClassName(MESHTASTIC_PACKAGE, "$MESHTASTIC_PACKAGE.service.MeshService")
            }
            val bound = context.bindService(intent, serviceConnection, Context.BIND_AUTO_CREATE)
            if (!bound) {
                Log.w(TAG, "Could not bind to Meshtastic service - app may not be installed")
                _connectionState.value = ConnectionState.DISCONNECTED
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error connecting to Meshtastic", e)
            _connectionState.value = ConnectionState.DISCONNECTED
        }
    }

    override fun disconnect() {
        try {
            context.unregisterReceiver(messageReceiver)
        } catch (e: Exception) {
            Log.w(TAG, "Error unregistering receiver", e)
        }
        try {
            context.unbindService(serviceConnection)
        } catch (e: Exception) {
            Log.w(TAG, "Error unbinding service", e)
        }
        meshService = null
        _connectionState.value = ConnectionState.DISCONNECTED
    }

    override fun sendNotice(notice: Notice) {
        if (_connectionState.value != ConnectionState.CONNECTED) {
            Log.w(TAG, "Not connected - cannot send notice")
            return
        }
        try {
            val json = JSONObject().apply {
                put("type", MSG_TYPE_NOTICE)
                put("id", notice.id)
                put("title", notice.title)
                put("body", notice.body)
                put("author", notice.author)
                put("timestamp", notice.timestamp)
            }
            sendPayload(json.toString().toByteArray(Charsets.UTF_8))
        } catch (e: Exception) {
            Log.e(TAG, "Error sending notice", e)
        }
    }

    override fun sendStatusUpdate(person: Person, status: Status) {
        if (_connectionState.value != ConnectionState.CONNECTED) {
            Log.w(TAG, "Not connected - cannot send status update")
            return
        }
        try {
            val json = JSONObject().apply {
                put("type", MSG_TYPE_STATUS)
                put("personId", person.id)
                put("personName", person.name)
                put("statusId", status.id)
                put("statusName", status.name)
                put("timestamp", System.currentTimeMillis())
            }
            sendPayload(json.toString().toByteArray(Charsets.UTF_8))
        } catch (e: Exception) {
            Log.e(TAG, "Error sending status update", e)
        }
    }

    private fun sendPayload(bytes: ByteArray) {
        val intent = Intent("com.geeksville.mesh.SEND_OPAQUE").apply {
            setPackage(MESHTASTIC_PACKAGE)
            putExtra(EXTRA_PAYLOAD, bytes)
            putExtra("com.geeksville.mesh.Channel", IMT_CHANNEL)
        }
        context.sendBroadcast(intent)
        Log.d(TAG, "Sent payload of ${bytes.size} bytes")
    }
}
