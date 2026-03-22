package goneepic.imt.meshtastic

enum class ConversationDirection {
    SENT,
    RECEIVED
}

data class ConversationMessage(
    val id: String,
    val text: String,
    val channelIndex: Int,
    val senderId: String? = null,
    val direction: ConversationDirection,
    val timestamp: Long
)
