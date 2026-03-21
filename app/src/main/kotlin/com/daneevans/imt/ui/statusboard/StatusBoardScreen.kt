package com.daneevans.imt.ui.statusboard

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.daneevans.imt.data.model.Person
import com.daneevans.imt.data.model.Status

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StatusBoardScreen(
    viewModel: StatusBoardViewModel = hiltViewModel()
) {
    val persons by viewModel.persons.collectAsState()
    val statuses by viewModel.statuses.collectAsState()
    var showAddPersonDialog by remember { mutableStateOf(false) }
    var showManageStatusesDialog by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Status Board") },
                actions = {
                    IconButton(onClick = { showManageStatusesDialog = true }) {
                        Icon(Icons.Filled.Settings, contentDescription = "Manage Statuses")
                    }
                }
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = { showAddPersonDialog = true }) {
                Icon(Icons.Filled.Add, contentDescription = "Add Person")
            }
        }
    ) { padding ->
        if (persons.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentAlignment = Alignment.Center
            ) {
                Text("No personnel yet. Tap + to add someone.", style = MaterialTheme.typography.bodyLarge)
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(persons, key = { it.id }) { person ->
                    PersonCard(
                        person = person,
                        statuses = statuses,
                        onRemove = { viewModel.removePerson(person.id) },
                        onStatusSelected = { status -> viewModel.updatePersonStatus(person, status) }
                    )
                }
            }
        }
    }

    if (showAddPersonDialog) {
        AddPersonDialog(
            onDismiss = { showAddPersonDialog = false },
            onConfirm = { name ->
                viewModel.addPerson(name)
                showAddPersonDialog = false
            }
        )
    }

    if (showManageStatusesDialog) {
        ManageStatusesDialog(
            statuses = statuses,
            onDismiss = { showManageStatusesDialog = false },
            onAddStatus = { name, colorHex -> viewModel.addStatus(name, colorHex) },
            onRemoveStatus = { statusId -> viewModel.removeStatus(statusId) }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun PersonCard(
    person: Person,
    statuses: List<Status>,
    onRemove: () -> Unit,
    onStatusSelected: (Status) -> Unit
) {
    val currentStatus = statuses.find { it.id == person.statusId }

    Card(
        modifier = Modifier.fillMaxWidth(),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = person.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    currentStatus?.let {
                        Text(
                            text = it.name,
                            style = MaterialTheme.typography.labelMedium,
                            color = parseColor(it.colorHex),
                            modifier = Modifier.padding(end = 8.dp)
                        )
                    }
                    IconButton(onClick = onRemove) {
                        Icon(Icons.Filled.Delete, contentDescription = "Remove", tint = MaterialTheme.colorScheme.error)
                    }
                }
            }
            if (statuses.isNotEmpty()) {
                Spacer(modifier = Modifier.height(8.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    statuses.forEach { status ->
                        FilterChip(
                            selected = person.statusId == status.id,
                            onClick = { onStatusSelected(status) },
                            label = { Text(status.name) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = parseColor(status.colorHex).copy(alpha = 0.2f),
                                selectedLabelColor = parseColor(status.colorHex)
                            )
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun AddPersonDialog(
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var name by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add Personnel") },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Name") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            TextButton(
                onClick = { if (name.isNotBlank()) onConfirm(name) },
                enabled = name.isNotBlank()
            ) {
                Text("Add")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun ManageStatusesDialog(
    statuses: List<Status>,
    onDismiss: () -> Unit,
    onAddStatus: (String, String) -> Unit,
    onRemoveStatus: (String) -> Unit
) {
    var newStatusName by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Manage Statuses") },
        text = {
            Column {
                statuses.forEach { status ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = status.name,
                            color = parseColor(status.colorHex),
                            style = MaterialTheme.typography.bodyMedium
                        )
                        IconButton(onClick = { onRemoveStatus(status.id) }) {
                            Icon(Icons.Filled.Delete, contentDescription = "Remove Status", tint = MaterialTheme.colorScheme.error)
                        }
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = newStatusName,
                    onValueChange = { newStatusName = it },
                    label = { Text("New Status Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    trailingIcon = {
                        IconButton(
                            onClick = {
                                if (newStatusName.isNotBlank()) {
                                    onAddStatus(newStatusName, "#607D8B")
                                    newStatusName = ""
                                }
                            }
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = "Add Status")
                        }
                    }
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Done") }
        }
    )
}

private fun parseColor(hex: String): Color {
    return try {
        Color(android.graphics.Color.parseColor(hex))
    } catch (e: Exception) {
        Color(0xFF607D8B)
    }
}
