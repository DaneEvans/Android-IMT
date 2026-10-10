package goneepic.imt.meshtastic

import android.content.Context
import android.util.Log
import dagger.hilt.android.qualifiers.ApplicationContext
import goneepic.imt.data.local.NoticeDao
import goneepic.imt.data.local.NoticeEntity
import goneepic.imt.data.local.PersonDao
import goneepic.imt.data.local.PersonEntity
import goneepic.imt.data.local.StatusDao
import goneepic.imt.data.local.StatusEntity
import goneepic.imt.data.model.Notice
import goneepic.imt.data.model.Person
import goneepic.imt.data.model.Status
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch
import okio.ByteString.Companion.toByteString
import org.json.JSONObject
import org.koin.core.context.GlobalContext
import org.meshtastic.core.model.DataPacket
import org.meshtastic.core.model.NodeAddress
import org.meshtastic.core.repository.RadioConfigRepository
import org.meshtastic.core.repository.RadioController
import org.meshtastic.core.repository.ServiceRepository
import org.meshtastic.core.service.MeshService
import org.meshtastic.core.service.ServiceStartTrigger
import org.meshtastic.core.service.startService
import org.meshtastic.proto.MeshPacket
import org.meshtastic.proto.PortNum
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.random.Random
import org.meshtastic.core.model.ConnectionState as CoreConnectionState

@Singleton
class CoreMeshtasticCommunicator @Inject constructor(
    @ApplicationContext private val context: Context,
    private val noticeDao: NoticeDao,
    private val personDao: PersonDao,
    private val statusDao: StatusDao,
) : MeshtasticCommunicator {

    private companion object {
        const val TAG = "CoreMeshtasticComm"
        const val APP_PORTNUM = 256
        const val TEXT_MESSAGE_PORTNUM = 1
        const val MAX_PAYLOAD_SIZE = 231
        const val MSG_TYPE_NOTICE = "NOTICE"
        const val MSG_TYPE_STATUS = "STATUS"
        const val MSG_TYPE_SETUP_CHANGE = "SETUP_CHANGE"
    }

    private val koin get() = GlobalContext.get()
    private val radio: RadioController by lazy { koin.get() }
    private val serviceRepository: ServiceRepository by lazy { koin.get() }
    private val radioConfig: RadioConfigRepository by lazy { koin.get() }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var collecting = false

    private val _connectionState = MutableStateFlow(ConnectionState.DISCONNECTED)
    override val connectionState: StateFlow<ConnectionState> = _connectionState

    private val _receivedPacketEvents = MutableSharedFlow<String>(extraBufferCapacity = 8)
    override val receivedPacketEvents: SharedFlow<String> = _receivedPacketEvents.asSharedFlow()

    private val _conversationMessages = MutableSharedFlow<ConversationMessage>(extraBufferCapacity = 64)
    override val conversationMessages: SharedFlow<ConversationMessage> = _conversationMessages.asSharedFlow()

    private val _availableChannels = MutableStateFlow<List<Int>>(emptyList())
    override val availableChannels: StateFlow<List<Int>> = _availableChannels

    private val _channelDisplayNames = MutableStateFlow<Map<Int, String>>(emptyMap())
    override val channelDisplayNames: StateFlow<Map<Int, String>> = _channelDisplayNames

    private val _primaryChannelName = MutableStateFlow<String?>(null)
    override val primaryChannelName: StateFlow<String?> = _primaryChannelName

    private val _loraPresetName = MutableStateFlow<String?>(null)
    override val loraPresetName: StateFlow<String?> = _loraPresetName

    override fun connect() {
        MeshService.startService(context, ServiceStartTrigger.UserInterface)
        if (collecting) return
        collecting = true

        serviceRepository.connectionState
            .onEach { _connectionState.value = it.toImt() }
            .launchIn(scope)

        radioConfig.channelSetFlow
            .onEach { set ->
                _availableChannels.value = set.settings.indices.toList()
                _channelDisplayNames.value = set.settings
                    .mapIndexedNotNull { i, s -> s.name.takeIf { it.isNotBlank() }?.let { i to it } }
                    .toMap()
                _primaryChannelName.value = set.settings.firstOrNull()?.name?.takeIf { it.isNotBlank() }
            }
            .launchIn(scope)

        radioConfig.localConfigFlow
            .onEach { _loraPresetName.value = it.lora?.modem_preset?.name }
            .launchIn(scope)

        serviceRepository.meshPacketFlow
            .onEach { handlePacket(it) }
            .launchIn(scope)
    }

    override fun disconnect() {
        // The service owns the radio link; leaving it running keeps the mesh session alive.
        Log.d(TAG, "disconnect() ignored; core service manages the link")
    }

    private fun CoreConnectionState.toImt() = when (this) {
        is CoreConnectionState.Connected -> ConnectionState.CONNECTED
        is CoreConnectionState.Connecting -> ConnectionState.CONNECTING
        else -> ConnectionState.DISCONNECTED
    }

    override fun sendNotice(notice: Notice) = sendJson(
        APP_PORTNUM,
        JSONObject().apply {
            put("type", MSG_TYPE_NOTICE)
            put("id", notice.id)
            put("title", notice.title)
            put("body", notice.body)
            put("author", notice.author)
            put("timestamp", notice.timestamp)
        },
    )

    override fun sendStatusUpdate(person: Person, status: Status) = sendJson(
        APP_PORTNUM,
        JSONObject().apply {
            put("type", MSG_TYPE_STATUS)
            put("personId", person.id)
            put("personName", person.name)
            put("statusId", status.id)
            put("statusName", status.name)
            put("timestamp", System.currentTimeMillis())
        },
    )

    override fun sendSetupChange(changeType: String, details: Map<String, Any?>) = sendJson(
        APP_PORTNUM,
        JSONObject().apply {
            put("type", MSG_TYPE_SETUP_CHANGE)
            put("changeType", changeType)
            put("timestamp", System.currentTimeMillis())
            put("details", JSONObject().also { d -> details.forEach { (k, v) -> d.put(k, v) } })
        },
    )

    override fun sendConversationMessage(text: String, channelIndex: Int) {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return
        send(trimmed.toByteArray(Charsets.UTF_8), TEXT_MESSAGE_PORTNUM, channelIndex)
        _conversationMessages.tryEmit(
            ConversationMessage(
                id = "tx-${System.currentTimeMillis()}-${Random.nextInt(1, Int.MAX_VALUE)}",
                text = trimmed,
                channelIndex = channelIndex,
                senderId = NodeAddress.ID_LOCAL,
                direction = ConversationDirection.SENT,
                timestamp = System.currentTimeMillis(),
            ),
        )
    }

    private fun sendJson(port: Int, json: JSONObject) = send(json.toString().toByteArray(Charsets.UTF_8), port, 0)

    private fun send(bytes: ByteArray, port: Int, channelIndex: Int) {
        if (_connectionState.value != ConnectionState.CONNECTED) {
            Log.w(TAG, "Not connected - dropping TX on port $port")
            return
        }
        if (bytes.size > MAX_PAYLOAD_SIZE) {
            Log.w(TAG, "Payload too large (${bytes.size} > $MAX_PAYLOAD_SIZE)")
            return
        }
        scope.launch {
            try {
                radio.sendMessage(
                    DataPacket(
                        to = NodeAddress.ID_BROADCAST,
                        bytes = bytes.toByteString(),
                        dataType = port,
                        id = radio.generatePacketId(),
                        channel = channelIndex,
                    ),
                )
            } catch (e: Exception) {
                Log.e(TAG, "TX failed port=$port", e)
            }
        }
    }

    private fun handlePacket(packet: MeshPacket) {
        val decoded = packet.decoded ?: return
        val port = decoded.portnum.value
        val payload = decoded.payload.toByteArray()
        val text = payload.toString(Charsets.UTF_8)
        val sender = "!%08x".format(packet.from)

        if (port == APP_PORTNUM) {
            _receivedPacketEvents.tryEmit("Packet received on port $port (${payload.size} bytes)")
        }
        if (port == TEXT_MESSAGE_PORTNUM && !text.trimStart().startsWith("{")) {
            _conversationMessages.tryEmit(
                ConversationMessage(
                    id = "rx-${packet.id}",
                    text = text,
                    channelIndex = packet.channel,
                    senderId = sender,
                    direction = ConversationDirection.RECEIVED,
                    timestamp = System.currentTimeMillis(),
                ),
            )
            return
        }
        if (!text.trimStart().startsWith("{")) return

        try {
            val json = JSONObject(text)
            when {
                json.optString("type") == MSG_TYPE_NOTICE -> applyNotice(json, sender)
                json.optString("type") == MSG_TYPE_STATUS -> applyStatus(json)
                json.optString("type") == MSG_TYPE_SETUP_CHANGE || port == APP_PORTNUM -> applySetupChange(json)
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error handling received message", e)
        }
    }

    private fun applyNotice(json: JSONObject, sender: String) {
        val id = json.optString("id")
        val title = json.optString("title")
        val body = json.optString("body")
        if (id.isBlank() || title.isBlank() || body.isBlank()) return
        val author = sender.takeUnless { it == NodeAddress.ID_LOCAL } ?: json.optString("author", "Unknown")
        scope.launch {
            noticeDao.insertNotice(
                NoticeEntity(
                    id = id,
                    title = title,
                    body = body,
                    author = author,
                    timestamp = json.optLong("timestamp", System.currentTimeMillis()),
                ),
            )
        }
    }

    private fun applyStatus(json: JSONObject) {
        val personId = json.optString("personId")
        val statusId = json.optString("statusId")
        if (personId.isBlank() || statusId.isBlank()) return
        scope.launch { personDao.updatePersonStatus(personId, statusId, System.currentTimeMillis()) }
    }

    private fun applySetupChange(json: JSONObject) {
        val details = json.optJSONObject("details") ?: return
        scope.launch {
            when (json.optString("changeType")) {
                "ADD_PERSON" -> {
                    val id = details.optString("personId")
                    val name = details.optString("personName")
                    if (id.isNotBlank() && name.isNotBlank()) {
                        personDao.insertPerson(
                            PersonEntity(id = id, name = name, statusId = null, lastUpdated = System.currentTimeMillis()),
                        )
                    }
                }
                "REMOVE_PERSON" -> details.optString("personId").takeIf { it.isNotBlank() }
                    ?.let { personDao.deletePersonById(it) }
                "ADD_STATUS" -> {
                    val id = details.optString("statusId")
                    val name = details.optString("statusName")
                    if (id.isNotBlank() && name.isNotBlank()) {
                        statusDao.insertStatus(
                            StatusEntity(id = id, name = name, colorHex = details.optString("colorHex", "#FFFFFF")),
                        )
                    }
                }
                "REMOVE_STATUS" -> details.optString("statusId").takeIf { it.isNotBlank() }
                    ?.let { statusDao.deleteStatusById(it) }
            }
        }
    }
}
