package goneepic.imt.ui.radio

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import org.meshtastic.core.model.InterfaceId

private fun requiredPermissions(): Array<String> = buildList {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        add(Manifest.permission.BLUETOOTH_SCAN)
        add(Manifest.permission.BLUETOOTH_CONNECT)
    } else {
        add(Manifest.permission.ACCESS_FINE_LOCATION)
    }
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) add(Manifest.permission.POST_NOTIFICATIONS)
}.toTypedArray()

@Composable
fun RadioScreen(viewModel: RadioViewModel = hiltViewModel()) {
    val devices by viewModel.devices.collectAsState()
    val scanning by viewModel.scanning.collectAsState()
    val status by viewModel.status.collectAsState()
    val connection by viewModel.connectionState.collectAsState()
    val selected by viewModel.selectedAddress.collectAsState()
    val liveDevices = devices.filter { !it.bonded }
    val pairedDevices = devices.filter { it.bonded }

    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        viewModel.onPermissionsChanged()
        viewModel.scan()
    }

    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Radio", style = MaterialTheme.typography.headlineSmall)
        Text("Status: ${connection.name.lowercase()}")
        selected?.takeIf { it.firstOrNull() == InterfaceId.BLUETOOTH.id }?.let { Text("Selected: ${it.drop(1)}") }
        status?.let { Text(it, color = MaterialTheme.colorScheme.error) }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = { permissionLauncher.launch(requiredPermissions()) }, enabled = !scanning) {
                Text(if (scanning) "Scanning…" else "Scan for radios")
            }
            Button(onClick = { viewModel.disconnect() }) {
                Text("Disconnect")
            }
        }

        if (liveDevices.isEmpty() && pairedDevices.isEmpty()) {
            Text("No radios found yet.", style = MaterialTheme.typography.bodyMedium)
        } else {
            if (liveDevices.isNotEmpty()) {
                Text("Live scan", style = MaterialTheme.typography.titleMedium)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    liveDevices.forEach { device ->
                        AssistChip(
                            onClick = { viewModel.connect(device) },
                            label = {
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(device.name)
                                    Text(device.address, style = MaterialTheme.typography.labelSmall)
                                }
                            },
                            leadingIcon = { Text("◎") },
                        )
                    }
                }
            }

            if (pairedDevices.isNotEmpty()) {
                Text("Paired", style = MaterialTheme.typography.titleMedium)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    pairedDevices.forEach { device ->
                        AssistChip(
                            onClick = { viewModel.connect(device) },
                            label = {
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(device.name)
                                    Text(device.address, style = MaterialTheme.typography.labelSmall)
                                }
                            },
                            leadingIcon = { Text("✓") },
                        )
                    }
                }
            }
        }
    }
}
