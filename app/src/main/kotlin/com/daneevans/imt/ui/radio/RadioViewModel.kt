package goneepic.imt.ui.radio

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import goneepic.imt.meshtastic.ConnectionState
import goneepic.imt.meshtastic.MeshtasticCommunicator
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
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

    fun onPermissionsChanged() = bluetooth.refreshState()

    fun scan() {
        if (scanJob?.isActive == true) return
        found.clear()
        _devices.value = emptyList()
        _status.value = null
        scanJob = viewModelScope.launch {
            _scanning.value = true
            try {
                scanner.scan(timeout = 15.seconds, serviceUuid = MeshtasticBleConstants.SERVICE_UUID).collect { d ->
                    found[d.address] = d
                    _devices.value = found.values.map {
                        RadioDevice(it.name ?: it.address, it.address, bluetooth.isBonded(it.address))
                    }
                }
            } catch (e: Exception) {
                _status.value = "Scan failed: ${e.message}"
            } finally {
                _scanning.value = false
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
}
