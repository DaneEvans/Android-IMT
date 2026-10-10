package goneepic.imt.ui.radio

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import goneepic.imt.meshtastic.ConnectionState
import goneepic.imt.meshtastic.MeshtasticCommunicator
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import org.koin.core.context.GlobalContext
import org.meshtastic.core.ble.BleDevice
import org.meshtastic.core.ble.BleScanner
import org.meshtastic.core.ble.BluetoothRepository
import org.meshtastic.core.ble.MeshtasticBleConstants
import org.meshtastic.core.model.InterfaceId
import org.meshtastic.core.repository.RadioController
import org.meshtastic.core.repository.RadioInterfaceService
import javax.inject.Inject
import kotlin.time.Duration.Companion.seconds

data class RadioDevice(val name: String, val address: String, val bonded: Boolean)

@HiltViewModel
class RadioViewModel @Inject constructor(
    private val communicator: MeshtasticCommunicator,
) : ViewModel() {

    private val koin get() = GlobalContext.get()
    private val scanner: BleScanner by lazy { koin.get() }
    private val bluetooth: BluetoothRepository by lazy { koin.get() }
    private val radio: RadioController by lazy { koin.get() }
    private val radioInterface: RadioInterfaceService by lazy { koin.get() }

    val connectionState: StateFlow<ConnectionState> = communicator.connectionState
    val selectedAddress: StateFlow<String?> get() = radioInterface.currentDeviceAddressFlow

    private val found = LinkedHashMap<String, BleDevice>()
    private val _devices = MutableStateFlow<List<RadioDevice>>(emptyList())
    val devices: StateFlow<List<RadioDevice>> = _devices.asStateFlow()

    private val _scanning = MutableStateFlow(false)
    val scanning: StateFlow<Boolean> = _scanning.asStateFlow()

    private val _status = MutableStateFlow<String?>(null)
    val status: StateFlow<String?> = _status.asStateFlow()

    private var scanJob: Job? = null

    private fun isMeshtasticDevice(device: BleDevice): Boolean {
        val name = device.name ?: return false
        return name.matches(Regex(MeshtasticBleConstants.BLE_NAME_PATTERN))
    }

    init {
        viewModelScope.launch {
            bluetooth.state.collectLatest { state ->
                rebuildDeviceList(state.bondedDevices.filter(::isMeshtasticDevice))
            }
        }
    }

    private fun rebuildDeviceList(bondedDevices: List<BleDevice> = bluetooth.state.value.bondedDevices.filter(::isMeshtasticDevice)) {
        val merged = LinkedHashMap<String, BleDevice>()
        bondedDevices.forEach { merged[it.address] = it }
        found.forEach { (address, device) ->
            if (isMeshtasticDevice(device) || address.isNotBlank()) {
                merged[address] = device
            }
        }

        _devices.value = merged.values
            .map { discovered ->
                RadioDevice(
                    name = discovered.name?.takeIf { it.isNotBlank() } ?: discovered.address,
                    address = discovered.address,
                    bonded = bluetooth.isBonded(discovered.address),
                )
            }
            .sortedWith(compareBy<RadioDevice> { it.bonded }.thenBy { it.name.lowercase() })
    }

    fun onPermissionsChanged() {
        bluetooth.refreshState()
        rebuildDeviceList()
    }

    fun scan() {
        if (scanJob?.isActive == true) return

        found.clear()
        rebuildDeviceList()
        _status.value = null

        scanJob = viewModelScope.launch {
            _scanning.value = true
            try {
                scanner.scan(timeout = 15.seconds)
                    .collect { device ->
                        if (!isMeshtasticDevice(device)) return@collect
                        found[device.address] = device
                        rebuildDeviceList()
                    }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _status.value = "Scan failed: ${e.message ?: "unknown error"}"
            } finally {
                _scanning.value = false
                scanJob = null
            }
        }
    }

    fun connect(device: RadioDevice) {
        viewModelScope.launch {
            try {
                _status.value = "Connecting to ${device.name}…"
                val ble = found[device.address]
                if (ble != null && !bluetooth.isBonded(device.address)) bluetooth.bond(ble)
                communicator.connect()
                radio.setDeviceAddress("${InterfaceId.BLUETOOTH.id}${device.address}")
                _status.value = null
            } catch (e: Exception) {
                _status.value = "Connect failed: ${e.message}"
            }
        }
    }

    fun disconnect() {
        viewModelScope.launch {
            try {
                _status.value = "Disconnecting…"
                radioInterface.setDeviceAddress(null)
                communicator.disconnect()
                _status.value = null
            } catch (e: Exception) {
                _status.value = "Disconnect failed: ${e.message}"
            }
        }
    }
}
