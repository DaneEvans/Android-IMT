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
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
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
        private const val EXTRA_CHANNEL_INDEX = "goneepic.imt.ChannelIndex"
        private const val EXTRA_CHANNEL_NAME = "goneepic.imt.ChannelName"
        private const val MSG_TYPE_NOTICE = "NOTICE"
        private const val MSG_TYPE_STATUS = "STATUS"
        private const val MSG_TYPE_SETUP_CHANGE = "SETUP_CHANGE"
        private const val APP_PORTNUM = 256
        private const val TEXT_MESSAGE_PORTNUM = 1
        private const val MAX_PAYLOAD_SIZE = 231
        private const val CHANNEL_SET_RETRY_MS = 3000L
        private const val CHANNEL_SET_MAX_ATTEMPTS = 20
    }

    private val _connectionState = MutableStateFlow(ConnectionState.DISCONNECTED)
    override val connectionState: StateFlow<ConnectionState> = _connectionState.asStateFlow()
    private val _receivedPacketEvents = MutableSharedFlow<String>(extraBufferCapacity = 8)
    override val receivedPacketEvents: SharedFlow<String> = _receivedPacketEvents.asSharedFlow()
    private val _conversationMessages = MutableSharedFlow<ConversationMessage>(extraBufferCapacity = 64)
    override val conversationMessages: SharedFlow<ConversationMessage> = _conversationMessages.asSharedFlow()
    private val _availableChannels = MutableStateFlow<List<Int>>(emptyList())
    override val availableChannels: StateFlow<List<Int>> = _availableChannels.asStateFlow()
    private val _channelDisplayNames = MutableStateFlow<Map<Int, String>>(emptyMap())
    override val channelDisplayNames: StateFlow<Map<Int, String>> = _channelDisplayNames.asStateFlow()
    private val _primaryChannelName = MutableStateFlow<String?>(null)
    override val primaryChannelName: StateFlow<String?> = _primaryChannelName.asStateFlow()
    private val _loraPresetName = MutableStateFlow<String?>(null)
    override val loraPresetName: StateFlow<String?> = _loraPresetName.asStateFlow()

    private var meshServiceBinder: IBinder? = null
    private var meshServiceProxy: Any? = null
    private var serviceBound = false
    private var meshLinked = false
    private var channelSetLoaded = false
    private var channelSetRequestInFlight = false
    private var channelSetNextRetryAtMs = 0L
    private var channelSetRequestCount = 0
    private var channelSetRetryJob: Job? = null
    private val recentConversationSignatures = LinkedHashMap<String, Long>()
    private val ioScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val channelSetLock = Any()

    private val serviceConnection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, service: IBinder?) {
            meshServiceBinder = service
            meshServiceProxy = createMeshServiceProxy(service)
            serviceBound = true
            Log.d(TAG, "Meshtastic service connected (binder=${meshServiceBinder != null}, proxy=${meshServiceProxy != null})")
            subscribeReceiverIfAvailable()
            requestChannelSetIfAvailable("serviceConnected")
            ensureChannelSetRetryLoop("serviceConnected")
            refreshConnectionState()
        }

        override fun onServiceDisconnected(name: ComponentName?) {
            Log.d(TAG, "Meshtastic service disconnected")
            meshServiceBinder = null
            meshServiceProxy = null
            serviceBound = false
            meshLinked = false
            channelSetLoaded = false
            channelSetRequestInFlight = false
            channelSetNextRetryAtMs = 0L
            channelSetRetryJob?.cancel()
            channelSetRetryJob = null
            _primaryChannelName.value = null
            _loraPresetName.value = null
            refreshConnectionState()
        }
    }

    private val messageReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            when (intent.action) {
                ACTION_RECEIVED_OPAQUE,
                ACTION_RECEIVED,
                ACTION_RECEIVED_PACKET,
                ACTION_RECEIVED_OPAQUE_PROXY -> {
                    requestChannelSetIfAvailable("rx:${intent.action}")
                    ingestChannelMetadata(intent)
                    if (serviceBound && !meshLinked) {
                        meshLinked = true
                        refreshConnectionState()
                    }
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
                    serviceBound = true
                    ingestChannelMetadata(intent)
                    requestChannelSetIfAvailable("broadcastServiceConnected")
                    ensureChannelSetRetryLoop("broadcastServiceConnected")
                    refreshConnectionState()
                }
                ACTION_MESH_CONNECTED -> {
                    val connected = parseMeshConnected(intent) ?: true
                    Log.d(TAG, "Mesh connected broadcast connected=$connected")
                    subscribeReceiverIfAvailable()
                    ingestChannelMetadata(intent)
                    meshLinked = connected
                    if (connected) {
                        serviceBound = true
                        requestChannelSetIfAvailable("broadcastMeshConnected")
                        ensureChannelSetRetryLoop("broadcastMeshConnected")
                    }
                    refreshConnectionState()
                }
                ACTION_MESH_DISCONNECTED -> {
                    Log.d(TAG, "Mesh disconnected broadcast received")
                    meshLinked = false
                    channelSetLoaded = false
                    channelSetRequestInFlight = false
                    channelSetNextRetryAtMs = 0L
                    channelSetRetryJob?.cancel()
                    channelSetRetryJob = null
                    _primaryChannelName.value = null
                    _loraPresetName.value = null
                    refreshConnectionState()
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

            val portNum = extractPortNum(intent)

            val payloadText = String(payloadBytes, Charsets.UTF_8)
            val channelIndex = extractChannelIndex(intent)
            val channelName = extractChannelName(intent)
            Log.d(
                TAG,
                "RX channel decode action=${intent.action} channelIndex=$channelIndex channelName=${channelName ?: "<none>"}"
            )
            observeChannel(channelIndex, channelName)
            if (portNum == TEXT_MESSAGE_PORTNUM && !payloadText.trimStart().startsWith("{")) {
                val senderId = extractSenderId(intent)
                if (isDuplicateConversationRx(senderId, channelIndex, payloadText)) {
                    Log.d(TAG, "RX TEXT duplicate suppressed sender=${senderId ?: "<unknown>"} channel=$channelIndex payload=$payloadText")
                    return
                }
                _conversationMessages.tryEmit(
                    ConversationMessage(
                        id = "rx-${System.currentTimeMillis()}-${Random.nextInt(1, Int.MAX_VALUE)}",
                        text = payloadText,
                        channelIndex = channelIndex,
                        senderId = senderId,
                        direction = ConversationDirection.RECEIVED,
                        timestamp = System.currentTimeMillis()
                    )
                )
                Log.d(TAG, "RX TEXT port=$portNum channel=$channelIndex payload=$payloadText")
                return
            }

            if (!payloadText.trimStart().startsWith("{")) {
                Log.d(TAG, "RX non-text/non-json packet ignored port=$portNum bytes=${payloadBytes.size}")
                return
            }

            val json = JSONObject(payloadText)
            val type = json.optString("type")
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
        serviceBound = false
        meshLinked = false
        channelSetLoaded = false
        channelSetRequestInFlight = false
        channelSetNextRetryAtMs = 0L
        channelSetRequestCount = 0
        channelSetRetryJob?.cancel()
        channelSetRetryJob = null
        _availableChannels.value = emptyList()
        _channelDisplayNames.value = emptyMap()
        _primaryChannelName.value = null
        _loraPresetName.value = null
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
        channelSetRetryJob?.cancel()
        channelSetRetryJob = null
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
        serviceBound = false
        meshLinked = false
        channelSetLoaded = false
        channelSetRequestInFlight = false
        channelSetNextRetryAtMs = 0L
        channelSetRequestCount = 0
        _primaryChannelName.value = null
        _loraPresetName.value = null
        refreshConnectionState()
    }

    private fun ensureChannelSetRetryLoop(trigger: String) {
        if (channelSetLoaded) return
        if (channelSetRetryJob?.isActive == true) return

        channelSetRetryJob = ioScope.launch {
            Log.d(TAG, "Starting getChannelSet retry loop trigger=$trigger")
            while (serviceBound && !channelSetLoaded && channelSetRequestCount < CHANNEL_SET_MAX_ATTEMPTS) {
                requestChannelSetIfAvailable("timer")
                if (channelSetLoaded) break
                delay(CHANNEL_SET_RETRY_MS)
            }
            if (channelSetLoaded) {
                Log.d(TAG, "Stopping getChannelSet retry loop reason=loaded attempts=$channelSetRequestCount")
            } else {
                Log.d(TAG, "Stopping getChannelSet retry loop reason=exhaustedOrDisconnected attempts=$channelSetRequestCount")
            }
        }
    }

    override fun sendNotice(notice: Notice) {
        if (!canTransmit()) {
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
        } catch (e: Exception) {
            Log.e(TAG, "Error sending notice", e)
        }
    }

    override fun sendStatusUpdate(person: Person, status: Status) {
        if (!canTransmit()) {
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
        } catch (e: Exception) {
            Log.e(TAG, "Error sending status update", e)
        }
    }

    override fun sendSetupChange(changeType: String, details: Map<String, Any?>) {
        if (!canTransmit()) {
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
        } catch (e: Exception) {
            Log.e(TAG, "Error sending setup change", e)
        }
    }

    override fun sendConversationMessage(text: String, channelIndex: Int) {
        if (!canTransmit()) {
            Log.w(TAG, "Not connected - cannot send conversation message")
            return
        }
        if (text.isBlank()) {
            return
        }

        try {
            val trimmed = text.trim()
            Log.d(
                TAG,
                "TX conversation text bytes=${trimmed.toByteArray(Charsets.UTF_8).size} channelIndex=$channelIndex channelName=${_channelDisplayNames.value[channelIndex] ?: "<unknown>"} availableChannels=${_availableChannels.value}"
            )
            sendPayload(trimmed.toByteArray(Charsets.UTF_8), TEXT_MESSAGE_PORTNUM, channelIndex)
            observeChannel(channelIndex, null)
            _conversationMessages.tryEmit(
                ConversationMessage(
                    id = "tx-${System.currentTimeMillis()}-${Random.nextInt(1, Int.MAX_VALUE)}",
                    text = trimmed,
                    channelIndex = channelIndex,
                    senderId = org.meshtastic.core.model.DataPacket.ID_LOCAL,
                    direction = ConversationDirection.SENT,
                    timestamp = System.currentTimeMillis()
                )
            )
        } catch (e: Exception) {
            Log.e(TAG, "Error sending conversation message", e)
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

        sendOpaqueBroadcast(bytes, effectivePort, channelIndex)
        Log.d(TAG, "TX via broadcast bytes=${bytes.size} port=$effectivePort channel=$channelIndex")
    }

    private fun sendOpaqueBroadcast(bytes: ByteArray, portNum: Int, channelIndex: Int) {
        val channelName = _channelDisplayNames.value[channelIndex]
        val intent = Intent("com.geeksville.mesh.SEND_OPAQUE").apply {
            setPackage(MESHTASTIC_PACKAGE)
            putExtra(EXTRA_PAYLOAD, bytes)
            putExtra("channel", channelIndex)
            putExtra("Channel", channelIndex)
            putExtra("channelIndex", channelIndex)
            putExtra("com.geeksville.mesh.ChannelIndex", channelIndex)
            putExtra("com.geeksville.mesh.Channel", channelName ?: channelIndex.toString())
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
        if (portNum != APP_PORTNUM) {
            Log.d(TAG, "RX event suppressed for non-app port=$portNum")
            return
        }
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
        // Meshtastic encodes port in the action string as either the numeric portnum
        // (e.g. "com.geeksville.mesh.RECEIVED.256") or the named portnum enum value
        // (e.g. "com.geeksville.mesh.RECEIVED.ADMIN_APP").  Also check sourceAction
        // set by MeshtasticOpaqueReceiver for the original broadcast action.
        val sourceAction = intent.getStringExtra("sourceAction") ?: intent.action
        val suffix = sourceAction?.substringAfterLast('.') ?: ""
        return suffix.toIntOrNull() ?: namedPortNum(suffix) ?: -1
    }

    private fun namedPortNum(name: String): Int? = when (name) {
        "TEXT_MESSAGE_APP" -> TEXT_MESSAGE_PORTNUM
        "ROUTING_APP" -> 5
        "NODEINFO_APP" -> 4
        "POSITION_APP" -> 3
        else -> null
    }

    private fun extractChannelIndex(intent: Intent): Int {
        val extras = safelyReadExtras(intent)
        val directKeys = listOf(
            EXTRA_CHANNEL_INDEX,
            "channel",
            "Channel",
            "channelIndex",
            "com.geeksville.mesh.Channel",
            "com.geeksville.mesh.channel",
            EXTRA_PAYLOAD,
            "packet",
            "dataPacket",
            "com.geeksville.mesh.Packet"
        )
        val fromDirectKeys = directKeys.firstNotNullOfOrNull { key -> extras?.get(key)?.let(::extractChannelFromValue) }
        if (fromDirectKeys != null) return fromDirectKeys
        val fromAnyExtraValue = extras?.keySet()?.firstNotNullOfOrNull { key ->
            extractChannelFromValue(extras.get(key))
        }
        return fromAnyExtraValue ?: 0
    }

    private fun extractChannelName(intent: Intent): String? {
        val extras = safelyReadExtras(intent)
        val keyCandidates = listOf(
            EXTRA_CHANNEL_NAME,
            "channelName",
            "ChannelName",
            "com.geeksville.mesh.ChannelName",
            "com.geeksville.mesh.Channel"
        )
        for (key in keyCandidates) {
            val raw = extras?.get(key)
            val value = (raw as? String)?.trim().orEmpty()
            if (value.isNotBlank() && value.toIntOrNull() == null) {
                return value
            }
        }
        return null
    }

    private fun extractChannelFromValue(raw: Any?): Int? {
        return when (raw) {
            is Int -> raw
            is Long -> raw.toInt()
            is String -> raw.toIntOrNull()
            is org.meshtastic.core.model.DataPacket -> raw.channel
            is com.geeksville.mesh.DataPacket -> raw.channel
            else -> {
                if (raw == null) return null
                try {
                    val method = raw.javaClass.methods.firstOrNull {
                        it.name.equals("getChannel", ignoreCase = true) && it.parameterCount == 0
                    }
                    val methodValue = method?.invoke(raw)
                    when (methodValue) {
                        is Int -> methodValue
                        is Long -> methodValue.toInt()
                        is String -> methodValue.toIntOrNull()
                        else -> {
                            val field = raw.javaClass.fields.firstOrNull {
                                it.name.equals("channel", ignoreCase = true)
                            }
                            when (val fieldValue = field?.get(raw)) {
                                is Int -> fieldValue
                                is Long -> fieldValue.toInt()
                                is String -> fieldValue.toIntOrNull()
                                else -> null
                            }
                        }
                    }
                } catch (_: Exception) {
                    null
                }
            }
        }
    }

    private fun canTransmit(): Boolean {
        return meshServiceProxy != null || meshServiceBinder != null || serviceBound
    }

    private fun isDuplicateConversationRx(senderId: String?, channelIndex: Int, text: String): Boolean {
        val now = System.currentTimeMillis()
        val windowMs = 2500L
        val expiry = now - windowMs
        val it = recentConversationSignatures.entries.iterator()
        while (it.hasNext()) {
            if (it.next().value < expiry) it.remove()
        }

        val signature = "${senderId ?: "<unknown>"}|$channelIndex|$text"
        val previous = recentConversationSignatures[signature]
        if (previous != null && now - previous <= windowMs) {
            return true
        }
        recentConversationSignatures[signature] = now
        if (recentConversationSignatures.size > 256) {
            val firstKey = recentConversationSignatures.keys.firstOrNull()
            if (firstKey != null) recentConversationSignatures.remove(firstKey)
        }
        return false
    }

    private fun observeChannel(channelIndex: Int, channelName: String?) {
        if (channelIndex < 0) return
        val current = _availableChannels.value
        if (channelIndex !in current) {
            _availableChannels.value = (current + channelIndex).distinct().sorted()
            Log.d(TAG, "Observed new channel index=$channelIndex channels=${_availableChannels.value}")
        }

        val cleanName = channelName?.trim().orEmpty()
        if (cleanName.isNotBlank()) {
            val names = _channelDisplayNames.value
            if (names[channelIndex] != cleanName) {
                _channelDisplayNames.value = names + (channelIndex to cleanName)
                Log.d(TAG, "Observed channel name index=$channelIndex name=$cleanName names=${_channelDisplayNames.value}")
            }
        }
    }

    private fun requestChannelSetIfAvailable(trigger: String) {
        if (channelSetLoaded) return
        val proxy = meshServiceProxy ?: return

        val now = System.currentTimeMillis()
        val attemptNumber = synchronized(channelSetLock) {
            if (channelSetLoaded) return
            if (channelSetRequestInFlight) return
            if (now < channelSetNextRetryAtMs) return
            channelSetRequestInFlight = true
            channelSetRequestCount += 1
            channelSetRequestCount
        }

        ioScope.launch {
            try {
                val getChannelSetMethod = proxy.javaClass.methods.firstOrNull {
                    it.name == "getChannelSet" && it.parameterCount == 0
                }

                if (getChannelSetMethod == null) {
                    Log.d(TAG, "getChannelSet not available on IMeshService proxy")
                    return@launch
                }

                Log.d(TAG, "Requesting getChannelSet trigger=$trigger attempt=$attemptNumber")
                val channelSetBytes = getChannelSetMethod.invoke(proxy) as? ByteArray
                if (channelSetBytes == null || channelSetBytes.isEmpty()) {
                    synchronized(channelSetLock) {
                        channelSetNextRetryAtMs = System.currentTimeMillis() + CHANNEL_SET_RETRY_MS
                    }
                    Log.d(TAG, "getChannelSet returned no channel data trigger=$trigger retryInMs=$CHANNEL_SET_RETRY_MS")
                    return@launch
                }

                if (seedChannelsFromChannelSet(channelSetBytes)) {
                    synchronized(channelSetLock) {
                        channelSetLoaded = true
                        channelSetNextRetryAtMs = Long.MAX_VALUE
                    }
                    Log.d(
                        TAG,
                        "Loaded channel set from radio bytes=${channelSetBytes.size} channels=${_availableChannels.value} names=${_channelDisplayNames.value}"
                    )
                } else {
                    synchronized(channelSetLock) {
                        channelSetNextRetryAtMs = System.currentTimeMillis() + CHANNEL_SET_RETRY_MS
                    }
                    Log.w(
                        TAG,
                        "Channel set decode produced no channels bytes=${channelSetBytes.size} trigger=$trigger retryInMs=$CHANNEL_SET_RETRY_MS"
                    )
                }
            } catch (e: Exception) {
                synchronized(channelSetLock) {
                    channelSetNextRetryAtMs = System.currentTimeMillis() + CHANNEL_SET_RETRY_MS
                }
                Log.w(TAG, "getChannelSet failed trigger=$trigger", e)
            } finally {
                synchronized(channelSetLock) {
                    channelSetRequestInFlight = false
                }
            }
        }
    }

    private fun seedChannelsFromChannelSet(channelSetBytes: ByteArray): Boolean {
        val metadata = parseChannelSetMetadata(channelSetBytes)
        if (metadata.channelNames.isEmpty()) return false

        metadata.channelNames.forEachIndexed { index, channelName ->
            observeChannel(index, channelName)
        }
        _primaryChannelName.value = metadata.channelNames.firstOrNull()
        _loraPresetName.value = metadata.loraPreset
        return true
    }

    private data class ChannelSetMetadata(
        val channelNames: List<String>,
        val loraPreset: String?
    )

    private fun parseChannelSetMetadata(bytes: ByteArray): ChannelSetMetadata {
        val channelNames = mutableListOf<String>()
        var loraPreset: String? = null
        var offset = 0

        while (offset < bytes.size) {
            val tagRead = readProtoVarint(bytes, offset) ?: break
            val tag = tagRead.first.toInt()
            offset = tagRead.second

            val fieldNumber = tag ushr 3
            val wireType = tag and 0x07

            if (fieldNumber == 1 && wireType == 2) {
                val lengthRead = readProtoVarint(bytes, offset) ?: break
                val messageLength = lengthRead.first.toInt()
                val messageStart = lengthRead.second
                val messageEnd = messageStart + messageLength
                if (messageLength < 0 || messageEnd > bytes.size) break

                channelNames += parseChannelSettingsName(bytes, messageStart, messageEnd)
                offset = messageEnd
            } else if (fieldNumber == 2 && wireType == 2) {
                val lengthRead = readProtoVarint(bytes, offset) ?: break
                val messageLength = lengthRead.first.toInt()
                val messageStart = lengthRead.second
                val messageEnd = messageStart + messageLength
                if (messageLength < 0 || messageEnd > bytes.size) break

                loraPreset = parseLoraPresetName(bytes, messageStart, messageEnd)
                offset = messageEnd
            } else {
                offset = skipProtoField(bytes, offset, wireType) ?: break
            }
        }

        // If no lora_config submessage at all, proto3 default applies (0 = LONG_FAST)
        return ChannelSetMetadata(channelNames = channelNames, loraPreset = loraPreset ?: mapLoraPreset(0))
    }

    private fun parseChannelSettingsName(bytes: ByteArray, start: Int, end: Int): String {
        var offset = start

        while (offset < end) {
            val tagRead = readProtoVarint(bytes, offset) ?: break
            val tag = tagRead.first.toInt()
            offset = tagRead.second

            val fieldNumber = tag ushr 3
            val wireType = tag and 0x07

            if (fieldNumber == 3 && wireType == 2) {
                val lengthRead = readProtoVarint(bytes, offset) ?: break
                val nameLength = lengthRead.first.toInt()
                val nameStart = lengthRead.second
                val nameEnd = nameStart + nameLength
                if (nameLength < 0 || nameEnd > end) break
                return bytes.copyOfRange(nameStart, nameEnd).toString(Charsets.UTF_8)
            }

            offset = skipProtoField(bytes, offset, wireType) ?: break
        }

        return ""
    }

    private fun parseLoraPresetName(bytes: ByteArray, start: Int, end: Int): String? {
        var offset = start

        while (offset < end) {
            val tagRead = readProtoVarint(bytes, offset) ?: break
            val tag = tagRead.first.toInt()
            offset = tagRead.second

            val fieldNumber = tag ushr 3
            val wireType = tag and 0x07

            if (fieldNumber == 2 && wireType == 0) {
                val valueRead = readProtoVarint(bytes, offset) ?: break
                val presetValue = valueRead.first.toInt()
                return mapLoraPreset(presetValue)
            }

            offset = skipProtoField(bytes, offset, wireType) ?: break
        }

        // modem_preset absent means proto3 default (0 = LONG_FAST)
        return mapLoraPreset(0)
    }

    private fun mapLoraPreset(value: Int): String {
        return when (value) {
            0 -> "LONG_FAST"
            1 -> "LONG_SLOW"
            2 -> "VERY_LONG_SLOW"
            3 -> "MEDIUM_SLOW"
            4 -> "MEDIUM_FAST"
            5 -> "SHORT_SLOW"
            6 -> "SHORT_FAST"
            7 -> "LONG_MODERATE"
            8 -> "SHORT_TURBO"
            else -> "UNKNOWN($value)"
        }
    }

    private fun readProtoVarint(bytes: ByteArray, start: Int): Pair<Long, Int>? {
        var result = 0L
        var shift = 0
        var offset = start

        while (offset < bytes.size && shift < 64) {
            val current = bytes[offset].toInt() and 0xFF
            result = result or ((current and 0x7F).toLong() shl shift)
            offset += 1
            if ((current and 0x80) == 0) {
                return result to offset
            }
            shift += 7
        }

        return null
    }

    private fun skipProtoField(bytes: ByteArray, start: Int, wireType: Int): Int? {
        return when (wireType) {
            0 -> readProtoVarint(bytes, start)?.second
            1 -> (start + 8).takeIf { it <= bytes.size }
            2 -> {
                val lengthRead = readProtoVarint(bytes, start) ?: return null
                val length = lengthRead.first.toInt()
                val end = lengthRead.second + length
                end.takeIf { length >= 0 && it <= bytes.size }
            }
            5 -> (start + 4).takeIf { it <= bytes.size }
            else -> null
        }
    }

    private fun ingestChannelMetadata(intent: Intent) {
        val directChannelIndex = extractChannelIndex(intent)
        val directChannelName = extractChannelName(intent)
        observeChannel(directChannelIndex, directChannelName)
    }

    private fun parseMeshConnected(intent: Intent): Boolean? {
        val extras = safelyReadExtras(intent)
        val keys = listOf(EXTRA_CONNECTED, "connected", "isConnected", "state")
        for (key in keys) {
            val raw = extras?.get(key) ?: continue
            when (raw) {
                is Boolean -> return raw
                is Int -> return raw != 0
                is Long -> return raw != 0L
                is String -> {
                    when (raw.trim().lowercase()) {
                        "true", "1", "connected" -> return true
                        "false", "0", "disconnected" -> return false
                    }
                }
            }
        }
        return null
    }

    private fun refreshConnectionState() {
        _connectionState.value = when {
            !serviceBound -> ConnectionState.DISCONNECTED
            meshLinked -> ConnectionState.CONNECTED
            else -> ConnectionState.CONNECTING
        }
    }

    private fun buildPacketForType(
        typeName: String,
        bytes: ByteArray,
        portNum: Int,
        packetId: Int,
        channelIndex: Int,
        to: String? = null,
    ): Any? {
        return when (typeName) {
            "com.geeksville.mesh.DataPacket" -> {
                com.geeksville.mesh.DataPacket(
                    to = to ?: com.geeksville.mesh.DataPacket.ID_BROADCAST,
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
                    to = to ?: org.meshtastic.core.model.DataPacket.ID_BROADCAST,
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


