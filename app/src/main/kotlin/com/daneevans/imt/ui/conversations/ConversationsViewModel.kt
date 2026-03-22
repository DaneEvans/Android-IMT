package goneepic.imt.ui.conversations

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import goneepic.imt.meshtastic.ConversationMessage
import goneepic.imt.meshtastic.MeshtasticCommunicator
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class ConversationsViewModel @Inject constructor(
    private val meshtasticCommunicator: MeshtasticCommunicator
) : ViewModel() {

    private val _messages = MutableStateFlow<List<ConversationMessage>>(emptyList())
    val messages: StateFlow<List<ConversationMessage>> = _messages.asStateFlow()
    val availableChannels: StateFlow<List<Int>> = meshtasticCommunicator.availableChannels
    val channelDisplayNames: StateFlow<Map<Int, String>> = meshtasticCommunicator.channelDisplayNames
    val primaryChannelName: StateFlow<String?> = meshtasticCommunicator.primaryChannelName
    val loraPresetName: StateFlow<String?> = meshtasticCommunicator.loraPresetName

    init {
        viewModelScope.launch {
            meshtasticCommunicator.conversationMessages.collect { message ->
                _messages.value = (_messages.value + message).takeLast(500)
            }
        }
    }

    fun sendMessage(text: String, channelIndex: Int) {
        meshtasticCommunicator.sendConversationMessage(text, channelIndex)
    }
}
