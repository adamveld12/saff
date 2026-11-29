package com.vdhsn.saff.launcher

data class ChatMessage(val fromUser: Boolean, val text: String)

/** A tool call waiting for the user's answer; [args] is readable text. */
data class Confirmation(val tool: String, val args: String)

/** The assistant chat; kept in memory only. The last message is the assistant's reply while [streaming]. */
data class ChatState(
    val messages: List<ChatMessage> = emptyList(),
    val streaming: Boolean = false,
    val pendingConfirmation: Confirmation? = null,
    val error: String? = null,
)

sealed interface ChatEvent {
    data class Submit(val text: String) : ChatEvent
    data class Token(val text: String) : ChatEvent
    data object Done : ChatEvent
    data class Failed(val message: String) : ChatEvent
    data class ConfirmRequested(val confirmation: Confirmation) : ChatEvent
    data object Confirmed : ChatEvent
    data object Rejected : ChatEvent
}

fun reduceChat(state: ChatState, event: ChatEvent): ChatState = when (event) {
    // One question at a time.
    is ChatEvent.Submit ->
        if (event.text.isBlank() || state.streaming) state
        else state.copy(messages = state.messages + ChatMessage(true, event.text.trim()) + ChatMessage(false, ""), streaming = true, error = null)
    is ChatEvent.Token -> state.copy(messages = state.messages.dropLast(1) + (state.messages.lastOrNull()?.let { it.copy(text = it.text + event.text) } ?: ChatMessage(false, event.text)))
    ChatEvent.Done -> state.copy(streaming = false, pendingConfirmation = null)
    is ChatEvent.Failed -> state.copy(streaming = false, pendingConfirmation = null, error = event.message, messages = state.messages.filterNot { !it.fromUser && it.text.isEmpty() })
    is ChatEvent.ConfirmRequested -> state.copy(pendingConfirmation = event.confirmation)
    ChatEvent.Confirmed, ChatEvent.Rejected -> state.copy(pendingConfirmation = null)
}

private val destructiveTools = listOf("deleteDrawer", "removeAppFromDrawer")

/** Destructive tools ask first, unless [yolo]. Matches by suffix, as discovered tool names may carry a prefix. */
fun needsConfirmation(tool: String, yolo: Boolean) = !yolo && destructiveTools.any { tool.endsWith(it) }
