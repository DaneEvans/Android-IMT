package goneepic.imt.meshtastic

import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.ServiceConnection
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.os.IBinder
import android.util.Log
import goneepic.imt.data.local.NoticeDao
import goneepic.imt.data.local.NoticeEntity
import goneepic.imt.data.local.PersonDao
import goneepic.imt.data.local.PersonEntity
import goneepic.imt.data.local.StatusDao
import goneepic.imt.data.local.StatusEntity
import goneepic.imt.data.model.Notice
import goneepic.imt.data.model.Person
import goneepic.imt.data.model.Status
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import org.json.JSONObject
import kotlin.random.Random
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class MeshtasticServiceImpl @Inject constructor(
    @ApplicationContext private val context: Context,
    private val noticeDao: NoticeDao,
    private val personDao: PersonDao,
    private val statusDao: StatusDao
) : MeshtasticCommunicator {

    companion object {
        private const val TAG = "MeshtasticServiceImpl"
        private const val MESHTASTIC_PACKAGE = "com.geeksville.mesh"
        private const val LEGACY_SERVICE_CLASS = "$MESHTASTIC_PACKAGE.service.MeshService"
        private const val ACTION_SERVICE_CONNECTED = "com.geeksville.mesh.SERVICE_CONNECTED"
        private const val ACTION_MESH_CONNECTED = "com.geeksville.mesh.MESH_CONNECTED"
        private const val ACTION_MESH_DISCONNECTED = "com.geeksville.mesh.MESH_DISCONNECTED"
        private const val ACTION_RECEIVED_OPAQUE = "com.geeksville.mesh.RECEIVED_OPAQUE"
        private const val ACTION_RECEIVED = "com.geeksville.mesh.RECEIVED"
        private const val ACTION_RECEIVED_PACKET = "com.geeksville.mesh.RECEIVED_PACKET"
        private const val ACTION_RECEIVED_OPAQUE_PROXY = "goneepic.imt.RECEIVED_OPAQUE_PROXY"
        private const val EXTRA_CONNECTED = "com.geeksville.mesh.Connected"
        private const val EXTRA_PAYLOAD = "com.geeksville.mesh.Payload"
        private const val EXTRA_PORTNUM = "com.geeksville.mesh.PortNum"
        private const val EXTRA_SENDER_ID = "goneepic.imt.SenderId"
        private const val IMT_CHANNEL = "IMT"
        private const val MSG_TYPE_NOTICE = "NOTICE"
        private const val MSG_TYPE_STATUS = "STATUS"
        private const val MSG_TYPE_SETUP_CHANGE = "SETUP_CHANGE"
        private const val APP_PORTNUM = 256
        private const val TEXT_MESSAGE_PORTNUM = 1
        private const val MAX_PAYLOAD_SIZE = 231
    }

    private val _connectionState = MutableStateFlow(ConnectionState.DISCONNECTED)
    override val connectionState: StateFlow<ConnectionState> = _connectionState.asStateFlow()
    private val _receivedPacketEvents = MutableSharedFlow<String>(extraBufferCapacity = 8)
    override val receivedPacketEvents: SharedFlow<String> = _receivedPacketEvents.asSharedFlow()

    private var meshServiceBinder: IBinder? = null
    private var meshServiceProxy: Any? = null
    private val ioScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val serviceConnection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, service: IBinder?) {
            meshServiceBinder = service
            meshServiceProxy = createMeshServiceProxy(service)
            Log.d(TAG, "Meshtastic service connected (binder=${meshServiceBinder != null}, proxy=${meshServiceProxy != null})")
            subscribeReceiverIfAvailable()
            _connectionState.value = ConnectionState.CONNECTED
        }

        override fun onServiceDisconnected(name: ComponentName?) {
            Log.d(TAG, "Meshtastic service disconnected")
            meshServiceBinder = null
            meshServiceProxy = null
            _connectionState.value = ConnectionState.DISCONNECTED
        }
    }

    private val messageReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            when (intent.action) {
                ACTION_RECEIVED_OPAQUE,
                ACTION_RECEIVED,
                ACTION_RECEIVED_PACKET,
                ACTION_RECEIVED_OPAQUE_PROXY -> {
                    val portNum = extractPortNum(intent)
                    val payloadSize = try {
                        extractPayload(intent)?.size ?: 0
                    } catch (e: Exception) {
                        Log.w(TAG, "Error getting payload size: ${e.javaClass.simpleName}")
                        0
                    }
                    val extras = try {
                        intent.extras?.keySet()?.joinToString(",")
                    } catch (e: Exception) {
                        "<unreadable: ${e.javaClass.simpleName}>"
                    } ?: "<none>"
                    Log.d(TAG, "RX broadcast action=${intent.action} port=$portNum bytes=$payloadSize keys=$extras")
                    emitPacketEvent(intent, portNum, payloadSize)
                    handleReceivedMessage(intent)
                }
                ACTION_SERVICE_CONNECTED -> {
                    Log.d(TAG, "Service connected broadcast received")
                    subscribeReceiverIfAvailable()
                    _connectionState.value = ConnectionState.CONNECTED
                }
                ACTION_MESH_CONNECTED -> {
                    val state = intent.getStringExtra(EXTRA_CONNECTED)
                    Log.d(TAG, "Mesh connected broadcast state=$state")
                    subscribeReceiverIfAvailable()
                    _connectionState.value = ConnectionState.CONNECTED
                }
                ACTION_MESH_DISCONNECTED -> {
                    Log.d(TAG, "Mesh disconnected broadcast received")
                    _connectionState.value = ConnectionState.DISCONNECTED
                }
            }
        }
    }

    private fun handleReceivedMessage(intent: Intent) {
        try {
            val payloadBytes = extractPayload(intent)
            if (payloadBytes == null) {
                val extras = try {
                    intent.extras?.keySet()?.joinToString(",")
                } catch (e: Exception) {
                    "<unreadable: ${e.javaClass.simpleName}>"
                } ?: "<none>"
                Log.w(TAG, "RX skipped - missing payload for action=${intent.action} keys=$extras")
                return
            }
            val payloadText = String(payloadBytes, Charsets.UTF_8)
            if (!payloadText.trimStart().startsWith("{")) {
                Log.d(TAG, "RX TEXT port=${extractPortNum(intent)} payload=$payloadText")
                return
            }

            val json = JSONObject(payloadText)
            val type = json.optString("type")
            val portNum = extractPortNum(intent)
            when {
                type == MSG_TYPE_NOTICE -> {
                    Log.d(TAG, "RX NOTICE port=$portNum payload=$json")
                    applyNotice(json, extractSenderId(intent))
                }
                type == MSG_TYPE_STATUS -> {
                    Log.d(TAG, "RX STATUS port=$portNum payload=$json")
                    applyStatusUpdate(json)
                }
                type == MSG_TYPE_SETUP_CHANGE || portNum == APP_PORTNUM -> {
                    Log.d(TAG, "RX SETUP_CHANGE port=$portNum payload=$json")
                    applySetupChange(json)
                }
                else -> {
                    Log.d(TAG, "RX UNKNOWN type=$type port=$portNum payload=$json")
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error handling received message", e)
        }
    }

    private fun applySetupChange(json: JSONObject) {
        val changeType = json.optString("changeType")
        val details = json.optJSONObject("details")

        if (changeType.isBlank() || details == null) {
            Log.w(TAG, "RX APPLY skipped - missing changeType/details: $json")
            return
        }

        ioScope.launch {
            try {
                when (changeType) {
                    "ADD_PERSON" -> {
                        val personId = details.optString("personId")
                        val personName = details.optString("personName")
                        if (personId.isBlank() || personName.isBlank()) {
                            Log.w(TAG, "RX APPLY ADD_PERSON skipped - missing personId/personName")
                            return@launch
                        }
                        personDao.insertPerson(
                            PersonEntity(
                                id = personId,
                                name = personName,
                                statusId = null,
                                lastUpdated = System.currentTimeMillis()
                            )
                        )
                        Log.d(TAG, "RX APPLY ADD_PERSON id=$personId name=$personName")
                    }
                    "REMOVE_PERSON" -> {
                        val personId = details.optString("personId")
                        if (personId.isBlank()) {
                            Log.w(TAG, "RX APPLY REMOVE_PERSON skipped - missing personId")
                            return@launch
                        }
                        personDao.deletePersonById(personId)
                        Log.d(TAG, "RX APPLY REMOVE_PERSON id=$personId")
                    }
                    "ADD_STATUS" -> {
                        val statusId = details.optString("statusId")
                        val statusName = details.optString("statusName")
                        val colorHex = details.optString("colorHex", "#FFFFFF")
                        if (statusId.isBlank() || statusName.isBlank()) {
                            Log.w(TAG, "RX APPLY ADD_STATUS skipped - missing statusId/statusName")
                            return@launch
                        }
                        statusDao.insertStatus(
                            StatusEntity(
                                id = statusId,
                                name = statusName,
                                colorHex = colorHex
                            )
                        )
                        Log.d(TAG, "RX APPLY ADD_STATUS id=$statusId name=$statusName")
                    }
                    "REMOVE_STATUS" -> {
                        val statusId = details.optString("statusId")
                        if (statusId.isBlank()) {
                            Log.w(TAG, "RX APPLY REMOVE_STATUS skipped - missing statusId")
                            return@launch
                        }
                        statusDao.deleteStatusById(statusId)
                        Log.d(TAG, "RX APPLY REMOVE_STATUS id=$statusId")
                    }
                    else -> {
                        Log.d(TAG, "RX APPLY ignored unknown setup change type=$changeType")
                    }
                }
            } catch (e: Exception) {
                Log.e(TAG, "RX APPLY failed for setup change type=$changeType", e)
            }
        }
    }

    private fun applyStatusUpdate(json: JSONObject) {
        val personId = json.optString("personId")
        val statusId = json.optString("statusId")
        if (personId.isBlank() || statusId.isBlank()) {
            Log.d(TAG, "RX APPLY STATUS ignored - missing personId/statusId")
            return
        }

        ioScope.launch {
            try {
                personDao.updatePersonStatus(personId, statusId, System.currentTimeMillis())
                Log.d(TAG, "RX APPLY STATUS personId=$personId statusId=$statusId")
            } catch (e: Exception) {
                Log.e(TAG, "RX APPLY STATUS failed personId=$personId statusId=$statusId", e)
            }
        }
    }

    private fun applyNotice(json: JSONObject, senderId: String?) {
        val id = json.optString("id")
        val title = json.optString("title")
        val body = json.optString("body")
        val author = senderId?.takeUnless { it.isBlank() || it == org.meshtastic.core.model.DataPacket.ID_LOCAL || it == com.geeksville.mesh.DataPacket.ID_LOCAL }
            ?: json.optString("author", "Unknown")
        val timestamp = json.optLong("timestamp", System.currentTimeMillis())

        if (id.isBlank() || title.isBlank() || body.isBlank()) {
            Log.d(TAG, "RX APPLY NOTICE ignored - missing id/title/body")
            return
        }

        ioScope.launch {
            try {
                noticeDao.insertNotice(
                    NoticeEntity(
                        id = id,
                        title = title,
                        body = body,
                        author = author,
                        timestamp = timestamp,
                    )
                )
                Log.d(TAG, "RX APPLY NOTICE id=$id title=$title author=$author")
            } catch (e: Exception) {
                Log.e(TAG, "RX APPLY NOTICE failed id=$id", e)
            }
        }
    }

    private fun extractSenderId(intent: Intent): String? {
        intent.getStringExtra(EXTRA_SENDER_ID)?.let { return it }

        val extras = safelyReadExtras(intent) ?: return null
        return when (val raw = extras.get(EXTRA_PAYLOAD)) {
            is org.meshtastic.core.model.DataPacket -> raw.from
            is com.geeksville.mesh.DataPacket -> raw.from
            else -> null
        }
    }

    override fun connect() {
        _connectionState.value = ConnectionState.CONNECTING
        try {
            // On Android 11+, package visibility can hide external apps unless queried in manifest.
            val meshtasticInstalled = try {
                context.packageManager.getPackageInfo(MESHTASTIC_PACKAGE, 0)
                true
            } catch (_: PackageManager.NameNotFoundException) {
                false
            }
            if (!meshtasticInstalled) {
                Log.w(TAG, "Meshtastic package not visible/installed: $MESHTASTIC_PACKAGE")
                _connectionState.value = ConnectionState.DISCONNECTED
                return
            }

            val filter = IntentFilter().apply {
                addAction(ACTION_RECEIVED_OPAQUE)
                addAction(ACTION_RECEIVED)
                addAction(ACTION_RECEIVED_PACKET)
                addAction(ACTION_RECEIVED_OPAQUE_PROXY)
                addAction(ACTION_SERVICE_CONNECTED)
                addAction(ACTION_MESH_CONNECTED)
                addAction(ACTION_MESH_DISCONNECTED)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.registerReceiver(messageReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
            } else {
                context.registerReceiver(messageReceiver, filter)
            }

            val candidates = discoverServiceCandidates()
            Log.d(TAG, "Meshtastic bind candidates: ${candidates.joinToString { it.className }}")

            var bound = false
            for (candidate in candidates) {
                val intent = Intent().setComponent(candidate)
                try {
                    val attempt = context.bindService(intent, serviceConnection, Context.BIND_AUTO_CREATE)
                    if (attempt) {
                        bound = true
                        Log.d(TAG, "Bind request sent to Meshtastic service: ${candidate.className}")
                        break
                    }
                } catch (se: SecurityException) {
                    Log.w(TAG, "SecurityException binding ${candidate.className}: ${se.message}")
                }
            }

            if (!bound) {
                Log.w(TAG, "Could not bind to any Meshtastic service (service unavailable or not exported)")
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
        meshServiceBinder = null
        meshServiceProxy = null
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
            sendPayload(json.toString().toByteArray(Charsets.UTF_8), APP_PORTNUM)

            val noticeText = "IMT NOTICE: ${notice.title} - ${notice.body}"
            sendPayload(noticeText.toByteArray(Charsets.UTF_8), TEXT_MESSAGE_PORTNUM, 0)
            Log.d(TAG, "Sent notice text message on channel 0: $noticeText")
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
            sendPayload(json.toString().toByteArray(Charsets.UTF_8), APP_PORTNUM)

            val statusText = "IMT STATUS: ${person.name} -> ${status.name}"
            sendPayload(statusText.toByteArray(Charsets.UTF_8), TEXT_MESSAGE_PORTNUM, 0)
            Log.d(TAG, "Sent status text message on channel 0: $statusText")
        } catch (e: Exception) {
            Log.e(TAG, "Error sending status update", e)
        }
    }

    override fun sendSetupChange(changeType: String, details: Map<String, Any?>) {
        if (_connectionState.value != ConnectionState.CONNECTED) {
            Log.w(TAG, "Not connected - cannot send setup change")
            return
        }
        try {
            val detailsJson = JSONObject()
            details.forEach { (key, value) ->
                detailsJson.put(key, value)
            }
            val json = JSONObject().apply {
                put("type", MSG_TYPE_SETUP_CHANGE)
                put("changeType", changeType)
                put("timestamp", System.currentTimeMillis())
                put("details", detailsJson)
            }
            sendPayload(json.toString().toByteArray(Charsets.UTF_8), APP_PORTNUM)
            Log.d(TAG, "Sent setup change: $changeType")

            val setupText = "IMT SETUP: $changeType ${detailsJson.toString()}"
            sendPayload(setupText.toByteArray(Charsets.UTF_8), TEXT_MESSAGE_PORTNUM, 0)
            Log.d(TAG, "Sent setup text message on channel 0: $setupText")
        } catch (e: Exception) {
            Log.e(TAG, "Error sending setup change", e)
        }
    }

    private fun sendPayload(bytes: ByteArray, portNum: Int? = null, channelIndex: Int = 0) {
        val effectivePort = portNum ?: APP_PORTNUM

        if (bytes.size > MAX_PAYLOAD_SIZE) {
            Log.w(TAG, "Skipping TX - payload too large (${bytes.size} > $MAX_PAYLOAD_SIZE)")
            return
        }

        val proxy = meshServiceProxy
        if (proxy != null) {
            try {
                val packetIdMethod = proxy.javaClass.methods.firstOrNull {
                    it.name == "getPacketId" && it.parameterCount == 0
                }
                val sendMethod = proxy.javaClass.methods.firstOrNull {
                    it.name == "send" && it.parameterCount == 1
                }
                if (packetIdMethod != null && sendMethod != null) {
                    val rawPacketId = (packetIdMethod.invoke(proxy) as? Int) ?: 0
                    val packetId = if (rawPacketId > 0) rawPacketId else Random.nextInt(1, Int.MAX_VALUE)
                    val paramTypeName = sendMethod.parameterTypes[0].name
                    val packet = buildPacketForType(paramTypeName, bytes, effectivePort, packetId, channelIndex)
                    if (packet != null) {
                        sendMethod.invoke(proxy, packet)
                        Log.d(TAG, "TX via binder packetId=$packetId (raw=$rawPacketId) bytes=${bytes.size} port=$effectivePort channel=$channelIndex paramType=$paramTypeName")
                        return
                    }
                    Log.w(TAG, "Unsupported binder packet type: $paramTypeName")
                }
                Log.w(TAG, "Binder proxy does not expose expected methods getPacketId/send")
            } catch (e: Exception) {
                Log.w(TAG, "Binder send failed, falling back to broadcast", e)
            }
        }

        sendOpaqueBroadcast(bytes, effectivePort)
        Log.d(TAG, "TX via broadcast bytes=${bytes.size} port=$effectivePort channel=$channelIndex")
    }

    private fun sendOpaqueBroadcast(bytes: ByteArray, portNum: Int) {
        val intent = Intent("com.geeksville.mesh.SEND_OPAQUE").apply {
            setPackage(MESHTASTIC_PACKAGE)
            putExtra(EXTRA_PAYLOAD, bytes)
            putExtra("com.geeksville.mesh.Channel", IMT_CHANNEL)
            putExtra(EXTRA_PORTNUM, portNum)
        }
        context.sendBroadcast(intent)
    }

    private fun extractPayload(intent: Intent): ByteArray? {
        val candidateKeys = listOf(EXTRA_PAYLOAD, "Payload", "payload", "raw", "bytes")
        val extras = safelyReadExtras(intent)
        for (key in candidateKeys) {
            try {
                val raw = extras?.get(key)
                when (raw) {
                    is ByteArray -> return raw
                    is String -> return raw.toByteArray(Charsets.UTF_8)
                    is CharSequence -> return raw.toString().toByteArray(Charsets.UTF_8)
                    is org.meshtastic.core.model.DataPacket -> return raw.bytes
                    is com.geeksville.mesh.DataPacket -> return raw.bytes
                }
            } catch (e: Exception) {
                Log.w(TAG, "Could not extract payload from key '$key': ${e.javaClass.simpleName}")
            }
        }
        return null
    }

    private fun safelyReadExtras(intent: Intent): Bundle? {
        val extras = try {
            intent.extras
        } catch (e: Exception) {
            Log.w(TAG, "Could not read intent extras: ${e.javaClass.simpleName}")
            return null
        } ?: return null

        val classLoaders = listOf(
            org.meshtastic.core.model.DataPacket::class.java.classLoader,
            com.geeksville.mesh.DataPacket::class.java.classLoader,
        )

        for (classLoader in classLoaders) {
            try {
                extras.classLoader = classLoader
                return extras
            } catch (_: Exception) {
                // Try the next known packet classloader.
            }
        }

        return extras
    }

    private fun emitPacketEvent(intent: Intent, portNum: Int, payloadSize: Int) {
        val sourceAction = intent.getStringExtra("sourceAction") ?: intent.action.orEmpty()
        val message = if (payloadSize > 0) {
            "Packet received on port $portNum ($payloadSize bytes)"
        } else {
            "Packet received on port $portNum"
        }
        _receivedPacketEvents.tryEmit(message)
        Log.d(TAG, "RX event source=$sourceAction banner=$message")
    }

    private fun extractPortNum(intent: Intent): Int {
        val fromExtra = intent.getIntExtra(EXTRA_PORTNUM, intent.getIntExtra("portnum", -1))
        if (fromExtra != -1) return fromExtra
        // Meshtastic encodes port in the action string e.g. "com.geeksville.mesh.RECEIVED.256"
        return intent.action?.substringAfterLast('.')?.toIntOrNull() ?: -1
    }

    private fun buildPacketForType(typeName: String, bytes: ByteArray, portNum: Int, packetId: Int, channelIndex: Int): Any? {
        return when (typeName) {
            "com.geeksville.mesh.DataPacket" -> {
                com.geeksville.mesh.DataPacket(
                    to = com.geeksville.mesh.DataPacket.ID_BROADCAST,
                    bytes = bytes,
                    dataType = portNum,
                    from = com.geeksville.mesh.DataPacket.ID_LOCAL,
                    time = System.currentTimeMillis(),
                    id = packetId,
                    status = com.geeksville.mesh.MessageStatus.UNKNOWN,
                    hopLimit = 3,
                    channel = channelIndex,
                    wantAck = true,
                    hopStart = 0,
                    snr = 0f,
                    rssi = 0,
                    replyId = null,
                    relayNode = null,
                    relays = 0,
                    viaMqtt = false,
                    emoji = 0,
                    sfppHash = null,
                    transportMechanism = 0,
                )
            }
            "org.meshtastic.core.model.DataPacket" -> {
                org.meshtastic.core.model.DataPacket(
                    to = org.meshtastic.core.model.DataPacket.ID_BROADCAST,
                    bytes = bytes,
                    dataType = portNum,
                    from = org.meshtastic.core.model.DataPacket.ID_LOCAL,
                    time = System.currentTimeMillis(),
                    id = packetId,
                    status = org.meshtastic.core.model.MessageStatus.UNKNOWN,
                    hopLimit = 3,
                    channel = channelIndex,
                    wantAck = true,
                    hopStart = 0,
                    snr = 0f,
                    rssi = 0,
                    replyId = null,
                    relayNode = null,
                    relays = 0,
                    viaMqtt = false,
                    emoji = 0,
                    sfppHash = null,
                    transportMechanism = 0,
                )
            }
            else -> null
        }
    }

    private fun createMeshServiceProxy(service: IBinder?): Any? {
        if (service == null) return null
        val stubClassNames = listOf(
            "org.meshtastic.core.service.IMeshService\$Stub",
            "com.geeksville.mesh.IMeshService\$Stub"
        )
        for (stubClassName in stubClassNames) {
            try {
                val stubClass = Class.forName(stubClassName)
                val asInterface = stubClass.getMethod("asInterface", IBinder::class.java)
                val proxy = asInterface.invoke(null, service)
                if (proxy != null) {
                    Log.d(TAG, "Created mesh service proxy using $stubClassName")
                    return proxy
                }
            } catch (_: ClassNotFoundException) {
                // Try next known API namespace.
            } catch (e: Exception) {
                Log.w(TAG, "Unable to create proxy via $stubClassName", e)
            }
        }
        Log.w(TAG, "Unable to create IMeshService proxy via reflection")
        return null
    }

    private fun subscribeReceiverIfAvailable() {
        val proxy = meshServiceProxy ?: return
        try {
            val subscribeMethod = proxy.javaClass.methods.firstOrNull {
                it.name == "subscribeReceiver" && it.parameterCount == 2
            }
            if (subscribeMethod != null) {
                val packageName = context.packageName
                val receiverNames = listOf(
                    MeshtasticOpaqueReceiver::class.java.name,
                    ".meshtastic.MeshtasticOpaqueReceiver",
                    "meshtastic.MeshtasticOpaqueReceiver"
                )

                var successCount = 0
                receiverNames.forEach { receiverName ->
                    try {
                        subscribeMethod.invoke(proxy, packageName, receiverName)
                        successCount += 1
                        Log.d(TAG, "subscribeReceiver registered package=$packageName receiver=$receiverName")
                    } catch (e: Exception) {
                        Log.w(TAG, "subscribeReceiver attempt failed receiver=$receiverName", e)
                    }
                }

                if (successCount == 0) {
                    Log.w(TAG, "subscribeReceiver failed for all receiver name formats")
                }
            } else {
                Log.w(TAG, "subscribeReceiver not available on IMeshService proxy")
            }
        } catch (e: Exception) {
            Log.w(TAG, "subscribeReceiver failed", e)
        }
    }

    private fun discoverServiceCandidates(): List<ComponentName> {
        val discovered = mutableListOf<ComponentName>()
        val pkg = getPackageInfoCompat(MESHTASTIC_PACKAGE)
        val services = pkg?.services.orEmpty()

        services
            .filter { it.enabled && it.exported }
            .sortedBy { it.name }
            .forEach {
                val serviceName = it.name
                // Prefer plausible radio/mesh service names first, but keep all exported as fallback.
                if (
                    serviceName.contains("mesh", ignoreCase = true) ||
                    serviceName.contains("radio", ignoreCase = true) ||
                    serviceName.contains("service", ignoreCase = true)
                ) {
                    discovered.add(ComponentName(MESHTASTIC_PACKAGE, serviceName))
                }
                Log.d(
                    TAG,
                    "Meshtastic service: name=${it.name} exported=${it.exported} enabled=${it.enabled} permission=${it.permission}"
                )
            }

        discovered.add(ComponentName(MESHTASTIC_PACKAGE, LEGACY_SERVICE_CLASS))
        return discovered.distinctBy { it.className }
    }

    @Suppress("DEPRECATION")
    private fun getPackageInfoCompat(packageName: String): PackageInfo? {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.packageManager.getPackageInfo(
                    packageName,
                    PackageManager.PackageInfoFlags.of(PackageManager.GET_SERVICES.toLong())
                )
            } else {
                context.packageManager.getPackageInfo(packageName, PackageManager.GET_SERVICES)
            }
        } catch (e: Exception) {
            Log.w(TAG, "Failed to read package info for $packageName", e)
            null
        }
    }
}


