package goneepic.imt.ui.conversations

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import goneepic.imt.meshtastic.ConversationDirection
import goneepic.imt.meshtastic.ConversationMessage
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ConversationsScreen(
    viewModel: ConversationsViewModel = hiltViewModel()
) {
    val messages by viewModel.messages.collectAsState()
    val channels by viewModel.availableChannels.collectAsState()
    val safeChannels = remember(channels) { if (channels.isEmpty()) listOf(0) else channels }
    val channelDisplayNames by viewModel.channelDisplayNames.collectAsState()
    val primaryChannelName by viewModel.primaryChannelName.collectAsState()
    val loraPresetName by viewModel.loraPresetName.collectAsState()
    var selectedChannel by rememberSaveable { mutableStateOf(0) }
    if (selectedChannel !in safeChannels) {
        selectedChannel = safeChannels.first()
    }
    val filteredMessages = remember(messages, selectedChannel) {
        messages.filter { it.channelIndex == selectedChannel }
    }
    var messageText by remember { mutableStateOf("") }

    Scaffold(
        topBar = {
            Column {
                TopAppBar(
                    title = { Text("Conversations") }
                )
                val primaryLabel = primaryChannelName?.takeIf { it.isNotBlank() } ?: loraPresetName ?: "Preset"
                val presetLabel = loraPresetName ?: "Unknown"
                Text(
                    text = "Primary: $primaryLabel   Preset: $presetLabel",
                    style = MaterialTheme.typography.labelSmall,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp)
                )
                ScrollableTabRow(selectedTabIndex = safeChannels.indexOf(selectedChannel).coerceAtLeast(0)) {
                    safeChannels.forEach { channel ->
                        val channelLabel = channelDisplayNames[channel]?.takeIf { it.isNotBlank() }
                            ?: loraPresetName ?: "Channel $channel"
                        Tab(
                            selected = selectedChannel == channel,
                            onClick = { selectedChannel = channel },
                            text = { Text(channelLabel) }
                        )
                    }
                }
            }
        },
        bottomBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = messageText,
                    onValueChange = { messageText = it },
                    label = { Text("Message") },
                    modifier = Modifier.fillMaxWidth()
                )
                Button(
                    onClick = {
                        val text = messageText.trim()
                        if (text.isNotEmpty()) {
                            viewModel.sendMessage(text, selectedChannel)
                            messageText = ""
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Send")
                }
            }
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(filteredMessages, key = { it.id }) { message ->
                ConversationRow(message = message)
            }
        }
    }
}

@Composable
private fun ConversationRow(message: ConversationMessage) {
    val dateFormat = remember { SimpleDateFormat("HH:mm:ss", Locale.getDefault()) }
    val containerColor = if (message.direction == ConversationDirection.SENT) {
        MaterialTheme.colorScheme.primaryContainer
    } else {
        MaterialTheme.colorScheme.secondaryContainer
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = containerColor)
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = if (message.direction == ConversationDirection.SENT) "Sent" else "Received",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = dateFormat.format(Date(message.timestamp)),
                    style = MaterialTheme.typography.labelSmall
                )
            }
            Text(
                text = if (message.direction == ConversationDirection.SENT) {
                    "From You"
                } else {
                    "From ${message.senderId ?: "Unknown"}"
                },
                style = MaterialTheme.typography.labelSmall
            )
            Text(
                text = message.text,
                style = MaterialTheme.typography.bodyMedium
            )
        }
    }
}
