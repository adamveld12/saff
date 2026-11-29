package com.vdhsn.saff.launcher

import kotlinx.coroutines.flow.Flow
import org.json.JSONArray
import org.json.JSONObject

/** A saved chat as the history list shows it. */
data class ChatSummary(val id: Long, val startedAt: Long, val title: String, val messageCount: Int)

/** A chat to store: [title] is the first question; [startedAt] is epoch millis. */
data class SavedChat(val id: Long, val startedAt: Long, val title: String, val messages: List<ChatMessage>)

interface ChatHistoryService {
    /** Emits the saved chats, newest first, whenever they change. */
    fun chats(): Flow<List<ChatSummary>>
    /** The transcript of chat [id]; null if it is gone or unreadable. */
    suspend fun load(id: Long): List<ChatMessage>?
    /** Stores the chat, replacing the one with its id, and drops all but the newest [MAX_SAVED_CHATS]. Writes never throw; false on failure. */
    suspend fun save(chat: SavedChat): Boolean
    suspend fun delete(id: Long): Boolean
}

const val MAX_SAVED_CHATS = 50

/** The chat to store for [chat]; null while it has no messages or has not started. */
fun savedChat(chat: ChatState): SavedChat? = chat.id?.takeIf { chat.messages.isNotEmpty() }?.let { id ->
    SavedChat(id, id, chat.messages.firstOrNull { it.fromUser }?.text.orEmpty(), chat.messages)
}

/** How many messages the history list counts: questions and replies, not tool cards. */
fun messageCount(messages: List<ChatMessage>) = messages.count { it.tool == null }

fun messagesJson(messages: List<ChatMessage>): String = JSONArray(messages.map { m ->
    JSONObject().put("fromUser", m.fromUser).put("text", m.text).apply {
        m.tool?.let { put("tool", JSONObject().put("name", it.name).put("args", JSONObject(it.args)).put("result", it.result ?: JSONObject.NULL)) }
    }
}).toString()

fun messagesOf(json: String): List<ChatMessage> = JSONArray(json).let { array ->
    List(array.length()) { i ->
        array.getJSONObject(i).let { m ->
            ChatMessage(m.getBoolean("fromUser"), m.getString("text"), m.optJSONObject("tool")?.let { t ->
                ToolCall(t.getString("name"), t.getJSONObject("args").let { a -> a.keys().asSequence().associateWith { k -> a.getString(k) } }, t.optString("result").takeIf { !t.isNull("result") })
            })
        }
    }
}

private val historyDate = java.time.format.DateTimeFormatter.ofPattern("MMM d, h:mm a")

/** "Nov 29, 2:05 PM · 4 messages" in [zone]. */
fun historyDetail(chat: ChatSummary, zone: java.time.ZoneId) =
    "${java.time.Instant.ofEpochMilli(chat.startedAt).atZone(zone).format(historyDate)} \u00b7 ${chat.messageCount} message" + if (chat.messageCount == 1) "" else "s"
