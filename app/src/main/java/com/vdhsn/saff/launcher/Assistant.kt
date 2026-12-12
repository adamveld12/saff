package com.vdhsn.saff.launcher

/** A tool the assistant called; [result] is null while it runs. */
data class ToolCall(val name: String, val args: Map<String, String>, val result: String? = null)

/** A question, a reply, or (when [tool] is set) a tool call card. */
data class ChatMessage(val fromUser: Boolean, val text: String, val tool: ToolCall? = null)

/** The kinds of raw agent event the dev counts tell apart. */
enum class RawKind { Text, Call, Response }

/** What the assistant does while answering. */
sealed interface AssistantEvent {
    data class Text(val token: String) : AssistantEvent
    /** The whole reply once the model finishes it; it replaces the streamed pieces. */
    data class FinalText(val text: String) : AssistantEvent
    /** The reply failed for a reason the user can act on, in plain words. */
    data class Failed(val message: String) : AssistantEvent
    data class ToolCalled(val name: String, val args: Map<String, String>) : AssistantEvent
    data class ToolReturned(val name: String, val result: String) : AssistantEvent
    /** One raw agent event of [kind], before any filtering; only counted. */
    data class Raw(val kind: RawKind) : AssistantEvent
    /** The agent used up its [turns] without a final reply. */
    data class TurnsExhausted(val turns: Int) : AssistantEvent
    /** The model refused a photo: it can't take images. */
    data object ImagesUnsupported : AssistantEvent
}

fun chatEventOf(event: AssistantEvent) = when (event) {
    is AssistantEvent.Text -> ChatEvent.Token(event.token)
    is AssistantEvent.FinalText -> ChatEvent.FinalText(event.text)
    is AssistantEvent.Failed -> ChatEvent.Failed(event.message)
    is AssistantEvent.ToolCalled -> ChatEvent.ToolCalled(event.name, event.args)
    is AssistantEvent.ToolReturned -> ChatEvent.ToolReturned(event.name, event.result)
    is AssistantEvent.TurnsExhausted -> ChatEvent.TurnsExhausted(event.turns)
    is AssistantEvent.Raw -> ChatEvent.Raw(event.kind)
    AssistantEvent.ImagesUnsupported -> ChatEvent.ImagesUnsupported
}

/** What the chat says when the model can't read photos. */
const val PHOTOS_UNSUPPORTED = "This device's model can't read photos."

/** What a question with a photo shows in the transcript: the photo is not stored, only this marker. */
const val PHOTO_LABEL = "\uD83D\uDCF7 Photo"

/** The longest side, in pixels, of a photo sent to the model. */
const val MAX_PHOTO_SIDE = 768

/** [width] x [height] shrunk to fit [max] on the long side, keeping the shape; unchanged when it already fits. */
fun fitWithin(width: Int, height: Int, max: Int = MAX_PHOTO_SIDE): Pair<Int, Int> {
    val long = maxOf(width, height)
    if (long <= max) return width to height
    val scale = max.toFloat() / long
    return maxOf(1, Math.round(width * scale)) to maxOf(1, Math.round(height * scale))
}

/** The transcript text of a question: [text] under the photo marker when it has a photo. */
fun photoMessage(text: String, hasPhoto: Boolean) = if (hasPhoto) listOf(PHOTO_LABEL, text).filter { it.isNotBlank() }.joinToString("\n") else text

/** What the model is asked for a transcript [text]: the photo marker is dropped, and a photo alone asks to describe it. */
fun questionText(text: String) = text.removePrefix(PHOTO_LABEL).trim().ifEmpty { "Describe this photo." }

/** Whether the chat can take a photo: the model is ready and has not refused images. */
fun canAttach(state: LauncherState) = state.chat.model == ModelStatus.Available && state.settings.imagesSupported

/** Whether the interrupted question can be asked again: a photo question needs its photo, which a reloaded chat no longer has. */
fun canRetry(chat: ChatState) = chat.interrupted?.let { !it.startsWith(PHOTO_LABEL) || chat.sentImage != null } == true

// The model sometimes writes a tool call as text, like <ctrl42>call:tool_launcher:create_drawer{name:"x"}<ctrl43>; it may still be streaming, so the end is optional.
private val rawToolCall = Regex("<ctrl\\d+>call:.*?(<ctrl\\d+>|\\z)", RegexOption.DOT_MATCHES_ALL)

// The tail of a call the agent did catch can still leak into the text, like `Finance Apps<ctrl46>}<ctrl43>`: drop everything up to its last control token.
private val callTail = Regex(".*<ctrl\\d+>", RegexOption.DOT_MATCHES_ALL)

/** [text] without raw tool-call text or leaked call fragments. */
fun stripToolCall(text: String) = callTail.replace(rawToolCall.replace(text, ""), "").trim()

/** "createDrawer" or "tool_launcher:create_drawer" become "Create drawer". */
fun humanTool(name: String) =
    name.substringAfterLast(':').replace(Regex("([a-z])([A-Z])"), "$1 $2").replace('_', ' ').lowercase().replaceFirstChar { it.uppercase() }

/** A tool's response as one short line: its result or message, else whatever it holds. */
fun toolResultText(response: Map<String, Any?>) =
    listOf("result", "message", "error", "status").firstNotNullOfOrNull { response[it] }?.toString() ?: response.entries.joinToString { "${it.key}: ${it.value}" }

/** A tool call waiting for the user's answer: its [args], and for renames the old name and new name of each. */
data class Confirmation(val tool: String, val args: Map<String, String>, val renames: List<Pair<String, String>> = emptyList())

/** The lines the approval card shows: each rename as "old \u2192 new", else each arg as "key: value". */
fun confirmationLines(confirmation: Confirmation) =
    confirmation.renames.map { (old, new) -> "$old \u2192 $new" } + confirmation.args.map { "${it.key}: ${it.value}" }

/** Whether the on-device model can run: Downloadable and Downloading mean it first has to arrive. */
enum class ModelStatus { Unavailable, Downloadable, Downloading, Available }

/** The model's status and why: the reason is for diagnosis. */
/** [version] is the model's name while it is available, to tell when it was updated. */
data class ModelCheck(val status: ModelStatus, val reason: String, val version: String? = null, val speed: ModelSpeed? = null)

/** The speed to run: the [chosen] one unless it is unavailable and the [other] is not. */
fun effectiveSpeed(chosen: ModelSpeed, chosenStatus: ModelStatus, otherStatus: ModelStatus) =
    if (chosenStatus == ModelStatus.Unavailable && otherStatus != ModelStatus.Unavailable) ModelSpeed.entries.first { it != chosen } else chosen

/** Why the model of the [chosen] speed isn't the one running, else null. */
fun speedNotice(chosen: ModelSpeed, running: ModelSpeed?) = running?.takeIf { it != chosen }?.let { "${chosen.name} isn't available on this phone, using ${it.name}" }

data class DownloadProgress(val done: Long, val total: Long)

/** The assistant chat; kept in memory only. */
data class ChatState(
    /** Names this chat in the history: its start time in epoch millis, set as its first question goes out, cleared by a new chat. */
    val id: Long? = null,
    val messages: List<ChatMessage> = emptyList(),
    val streaming: Boolean = false,
    val pendingConfirmation: Confirmation? = null,
    val error: String? = null,
    val model: ModelStatus = ModelStatus.Unavailable,
    val modelReason: String = "",
    val modelVersion: String? = null,
    /** The speed the available model runs at, which is not the chosen one when that is unavailable. */
    val modelSpeed: ModelSpeed? = null,
    val progress: DownloadProgress? = null,
    /** The discovered tools, for diagnosis: names, or the failure's text. */
    val tools: String = "",
    /** Rows (by index in the transcript) whose long tool result the user expanded. */
    val expanded: Set<Int> = emptySet(),
    /** How many steps the agent took before it ran out of turns on the last reply. */
    val stoppedAfter: Int? = null,
    /** How many raw agent events of each kind the last reply had, for dev mode. */
    val rawCounts: Map<RawKind, Int> = emptyMap(),
    /** The question whose reply stopped because the launcher left the screen, offered for retry. */
    val interrupted: String? = null,
    /** When a message was last added, in epoch millis; null while the chat is empty. */
    val lastMessageAt: Long? = null,
    /** The photo (a uri) attached to the next question; one at most, and never stored. */
    val image: String? = null,
    /** The photo (a uri) sent with the question being answered. */
    val sentImage: String? = null,
)

sealed interface ChatEvent {
    /** [at] is when it happened, stamped on as it is sent. */
    data class Submit(val text: String, val at: Long? = null) : ChatEvent
    data class Token(val text: String, val at: Long? = null) : ChatEvent
    /** The model's complete reply, replacing the text streamed since the last question or tool card. */
    data class FinalText(val text: String, val at: Long? = null) : ChatEvent
    data class ToolsDiscovered(val tools: String) : ChatEvent
    data class ToolCalled(val name: String, val args: Map<String, String>, val at: Long? = null) : ChatEvent
    data class ToolReturned(val name: String, val result: String) : ChatEvent
    /** The chat got its [id] as its first question went out. */
    data class Started(val id: Long) : ChatEvent
    data object Done : ChatEvent
    data class TurnsExhausted(val turns: Int) : ChatEvent
    data class Raw(val kind: RawKind) : ChatEvent
    /** Clears the transcript and starts a fresh conversation. */
    data object NewChat : ChatEvent
    /** Expands or collapses the tool card at row [index]. */
    data class ToolToggled(val index: Int) : ChatEvent
    data class ModelChecked(val check: ModelCheck) : ChatEvent
    data class DownloadProgressed(val progress: DownloadProgress) : ChatEvent
    data class Failed(val message: String) : ChatEvent
    /** The reply stopped because the launcher left the screen; on-device AI runs only in the foreground. */
    data object Interrupted : ChatEvent
    /** Asks the interrupted question again, replacing it and its cut-off answer. */
    data object Retry : ChatEvent
    /** The user stopped the reply; what has arrived so far stays. */
    data object Stop : ChatEvent
    data class ConfirmRequested(val confirmation: Confirmation) : ChatEvent
    data object Confirmed : ChatEvent
    data object Rejected : ChatEvent
    /** A photo at [uri] replaces any attached one. */
    data class Attach(val uri: String) : ChatEvent
    data object Detach : ChatEvent
    data object ImagesUnsupported : ChatEvent
}

fun reduceChat(state: ChatState, event: ChatEvent): ChatState = when (event) {
    ChatEvent.NewChat -> state.copy(id = null, messages = emptyList(), streaming = false, pendingConfirmation = null, error = null, expanded = emptySet(), stoppedAfter = null, interrupted = null, lastMessageAt = null, image = null, sentImage = null)
    is ChatEvent.Attach -> state.copy(image = event.uri)
    ChatEvent.Detach -> state.copy(image = null)
    ChatEvent.ImagesUnsupported -> state.copy(image = null)
    is ChatEvent.ToolToggled -> state.copy(expanded = if (event.index in state.expanded) state.expanded - event.index else state.expanded + event.index)
    // One question at a time.
    is ChatEvent.Submit ->
        if (event.text.isBlank() && state.image == null || state.streaming || state.model != ModelStatus.Available) state
        else state.copy(messages = state.messages + ChatMessage(true, photoMessage(event.text.trim(), state.image != null)), image = null, sentImage = state.image, streaming = true, error = null, stoppedAfter = null, rawCounts = emptyMap(), interrupted = null, lastMessageAt = event.at ?: state.lastMessageAt)
    // Streamed text is deltas; it continues the last reply, or starts a new one after a question or a tool card.
    // Raw tool-call text stays in the message, since later tokens continue it; the chat shows it stripped.
    is ChatEvent.Token -> state.messages.lastOrNull()?.takeIf { !it.fromUser && it.tool == null }.let { last ->
        val text = (last?.text.orEmpty()) + event.text
        state.copy(
            messages = state.messages.dropLast(if (last == null) 0 else 1) + ChatMessage(false, text), lastMessageAt = event.at ?: state.lastMessageAt,
        )
    }
    // The final text is the clean, complete reply: it replaces the streamed pieces, or starts the reply if none came.
    is ChatEvent.FinalText -> if (event.text.isBlank()) state else state.messages.lastOrNull()?.takeIf { !it.fromUser && it.tool == null }.let { last ->
        state.copy(messages = state.messages.dropLast(if (last == null) 0 else 1) + ChatMessage(false, event.text), lastMessageAt = event.at ?: state.lastMessageAt)
    }
    // The agent can report one call twice; a repeat of a call that is still running is the same call.
    is ChatEvent.ToolCalled ->
        if (state.messages.any { it.tool?.name == event.name && it.tool.args == event.args && it.tool.result == null }) state
        else state.copy(messages = state.messages + ChatMessage(false, "", ToolCall(event.name, event.args)), lastMessageAt = event.at ?: state.lastMessageAt)
    // The oldest call of this name still running gets the result.
    is ChatEvent.ToolReturned -> state.copy(messages = state.messages.indexOfFirst { it.tool?.name == event.name && it.tool.result == null }.let { i ->
        state.messages.mapIndexed { n, m -> if (n == i) m.copy(tool = m.tool?.copy(result = event.result)) else m }
    })
    is ChatEvent.ToolsDiscovered -> state.copy(tools = event.tools)
    is ChatEvent.ModelChecked -> state.copy(model = event.check.status, modelReason = event.check.reason, modelVersion = event.check.version, modelSpeed = event.check.speed, progress = state.progress.takeIf { event.check.status == ModelStatus.Downloading })
    is ChatEvent.DownloadProgressed -> state.copy(model = ModelStatus.Downloading, progress = event.progress)
    is ChatEvent.Raw -> state.copy(rawCounts = state.rawCounts + (event.kind to (state.rawCounts[event.kind] ?: 0) + 1))
    is ChatEvent.TurnsExhausted -> state.copy(stoppedAfter = event.turns)
    is ChatEvent.Started -> state.copy(id = event.id)
    ChatEvent.Done -> state.copy(streaming = false, pendingConfirmation = null)
    is ChatEvent.Failed -> state.copy(streaming = false, pendingConfirmation = null, error = event.message)
    ChatEvent.Stop -> state.copy(streaming = false, pendingConfirmation = null, sentImage = null)
    ChatEvent.Retry -> state.interrupted?.takeIf { canRetry(state) }?.let { question ->
        val trimmed = state.copy(messages = state.messages.take(state.messages.indexOfLast { it.fromUser }.coerceAtLeast(0)))
        reduceChat(trimmed.copy(image = state.sentImage), ChatEvent.Submit(question.removePrefix(PHOTO_LABEL)))
    } ?: state
    // After a tool with side effects ran, a retry would repeat it: end on its result instead.
    ChatEvent.Interrupted ->
        if (ranSideEffect(state)) state.copy(streaming = false, pendingConfirmation = null, messages = state.messages + listOfNotNull(lastToolResult(state)?.let { ChatMessage(false, it) }))
        else state.copy(streaming = false, pendingConfirmation = null, error = INTERRUPTED_TEXT, interrupted = state.messages.lastOrNull { it.fromUser }?.text)
    is ChatEvent.ConfirmRequested -> state.copy(pendingConfirmation = event.confirmation)
    ChatEvent.Confirmed, ChatEvent.Rejected -> state.copy(pendingConfirmation = null)
}

private val READ_ONLY_TOOLS = setOf("listDrawers", "getDrawer", "listInstalledApps", "getAppUsage", "getDatetime", "getSearchSettings", "getLauncherTips", "search", "searchLauncher", "searchTools", "findActions", "listEvents", "findEvents", "getEvent")

private fun replyTools(chat: ChatState) = chat.messages.takeLastWhile { !it.fromUser }.mapNotNull { it.tool }

/** A tool that changes something was called in the current reply. */
fun ranSideEffect(chat: ChatState) = replyTools(chat).any { it.name.substringAfterLast(':') !in READ_ONLY_TOOLS }

private fun lastToolResult(chat: ChatState) = replyTools(chat).lastOrNull { it.result != null }?.result

/** A pause within this long of a tool starting another app is that handoff, not the user leaving. */
const val HANDOFF_WINDOW_MS = 1_000L

/** How long the launcher may stay away after a handoff before the reply is ended. */
const val HANDOFF_GRACE_MS = 3_000L

/** The launcher pausing at [now] is the tool's handoff started at [handoffAt]. */
fun expectedHandoff(handoffAt: Long?, now: Long) = handoffAt != null && now - handoffAt in 0..HANDOFF_WINDOW_MS

const val INTERRUPTED_TEXT = "Stopped because you left the launcher. On-device AI only runs while it's on screen."

/** "Tools: N" and the names, comma-separated. */
fun describeTools(names: List<String>) = "Tools: ${names.size}" + if (names.isEmpty()) "" else " \u2014 ${names.joinToString()}"

/** What the chat says while the model is not ready; null when it is. */
fun modelStatusText(chat: ChatState) = when (chat.model) {
    ModelStatus.Downloadable -> "The on-device model has to download first."
    ModelStatus.Downloading -> "Downloading the on-device model" + downloadPercent(chat)
    else -> null
}

/** " 42%" once the download size is known, else empty; padded with figure spaces so its width stays put. */
private fun downloadPercent(chat: ChatState) = chat.progress?.takeIf { it.total > 0 }?.let { " ${(it.done * 100 / it.total).toString().padStart(3, '\u2007')}%" }.orEmpty()

/** The Assistant pill's text: the model's progress while it is not ready. */
fun assistantPillLabel(chat: ChatState) =
    if (chat.model == ModelStatus.Downloadable || chat.model == ModelStatus.Downloading) "Preparing assistant" + downloadPercent(chat) else SearchTab.Assistant.name

/** A download already under way is followed right away; a new one starts only once the Assistant tab is open. */
fun shouldDownload(state: LauncherState) =
    state.chat.model == ModelStatus.Downloading || (state.searchOpen && state.searchTab == SearchTab.Assistant && state.chat.model == ModelStatus.Downloadable)

/** Why the reply stopped early, and what it got done first; null when it didn't run out of turns. */
fun stoppedText(chat: ChatState) = chat.stoppedAfter?.let { turns ->
    val done = chat.messages.takeLastWhile { !it.fromUser }.mapNotNull { it.tool }.filter { it.result != null }.groupingBy { humanTool(it.name) }.eachCount()
    "Stopped after $turns steps." + if (done.isEmpty()) "" else " Done so far: " + done.entries.joinToString { (name, n) -> if (n == 1) name else "$name \u00d7$n" }
}

/** "Last reply: 14 text, 2 calls, 1 response" for dev mode. */
fun rawCountsText(chat: ChatState) = "Last reply: " + listOf(
    "text" to RawKind.Text, "call" to RawKind.Call, "response" to RawKind.Response,
).joinToString { (word, kind) -> chat.rawCounts[kind].let { n -> "${n ?: 0} $word" + if (kind != RawKind.Text && n != 1) "s" else "" } }

/** The newest row is the reply being streamed (shown, not held back), so the Stop chip sits under it. */
fun replying(chat: ChatState) = chat.streaming && visibleItems(chat).lastOrNull().let { it is ChatItem.Message && !it.fromUser }

/** The shimmering "Thinking" shows while the model streams but no reply text is shown yet. */
fun thinking(chat: ChatState) = chat.streaming && !replying(chat)

/** A transcript row: a question or reply, or one card for a run of calls to the same tool. */
sealed interface ChatItem {
    data class Message(val fromUser: Boolean, val text: String) : ChatItem
    data class Tools(val name: String, val calls: List<ToolCall>) : ChatItem
}

/** [messages] as rows: calls to the same tool in a row share one card, and text left empty once raw call text is stripped is dropped. */
fun chatItems(messages: List<ChatMessage>): List<ChatItem> = messages.fold(emptyList()) { items, message ->
    val last = items.lastOrNull()
    when {
        message.tool != null && last is ChatItem.Tools && last.name == message.tool.name -> items.dropLast(1) + last.copy(calls = last.calls + message.tool)
        message.tool != null -> items + ChatItem.Tools(message.tool.name, listOf(message.tool))
        else -> stripToolCall(message.text).takeIf { it.isNotEmpty() }?.let { items + ChatItem.Message(message.fromUser, it) } ?: items
    }
}

/** The args every call shares, then each varying arg with its values in order. */
fun groupedArgs(calls: List<ToolCall>): List<Pair<String, String>> = calls.flatMap { it.args.keys }.distinct().map { key ->
    val values = calls.mapNotNull { it.args[key] }.distinct()
    key to values.joinToString()
}

/** "Done" when one call finished; for a group, how many are done, or the shared result once all are. */
fun groupedResult(calls: List<ToolCall>): String {
    val done = calls.mapNotNull { it.result }
    return when {
        done.size < calls.size -> if (calls.size == 1) "Running…" else "${done.size} of ${calls.size} done"
        done.distinct().size == 1 -> done.first()
        else -> done.groupingBy { it }.eachCount().entries.joinToString { (result, n) -> if (n == 1) result else "$result ×$n" }
    }
}

/** Streaming text shorter than this is held back: a tool call's first word looks like a reply until its control token arrives. */
const val STREAM_HOLD = 12

/**
 * The rows to show. Reply text right before a tool card is a fragment of that call, so it is hidden.
 * While the model streams, its newest text shows live once it is [STREAM_HOLD] characters long, unless it holds a control token.
 */
fun visibleItems(chat: ChatState): List<ChatItem> {
    val items = chatItems(chat.messages)
    return items.filterIndexed { i, item ->
        val reply = item is ChatItem.Message && !item.fromUser
        val next = items.getOrNull(i + 1)
        when {
            !reply -> true
            next is ChatItem.Tools -> false
            next == null && chat.streaming -> chat.messages.last().text.let { it.length >= STREAM_HOLD && "<ctrl" !in it }
            else -> true
        }
    }
}

/** How many rows the transcript shows: the model status, each item, the thinking row, a pending confirmation, an error and the stopped notice. */
fun chatRows(chat: ChatState) = listOf(modelStatusText(chat), chat.pendingConfirmation, chat.error, stoppedText(chat)).count { it != null } + visibleItems(chat).size + if (thinking(chat)) 1 else 0

/** The chosen on-device model differs between [before] and [after]. */
fun modelChanged(before: SearchSettings, after: SearchSettings) = before.modelSpeed != after.modelSpeed || before.assistantBackend != after.assistantBackend

/** A submitted question started a reply: streaming flipped on. */
fun accepted(before: ChatState, after: ChatState) = !before.streaming && after.streaming

/** A first question started a chat that has no id yet. */
fun startedChat(before: ChatState, after: ChatState) = accepted(before, after) && after.id == null

/** A new chat cleared the transcript. */
/** Whether opening search at [now] starts a new chat: the chat has messages, is not streaming, and [resume] says it is stale. */
fun resumeExpired(chat: ChatState, resume: ChatResume, now: Long) =
    chat.messages.isNotEmpty() && !chat.streaming && (resume == ChatResume.Never || resume.timeoutMillis != null && chat.lastMessageAt != null && now - chat.lastMessageAt > resume.timeoutMillis)

fun chatEnded(before: ChatState, after: ChatState) = before.messages.isNotEmpty() && after.messages.isEmpty()

private val destructiveTools = listOf("deleteDrawer", "removeAppFromDrawer", "setSearchSetting", "renameDrawer", "renameDrawers", "setTimer", "setAlarm")

private val editTools = listOf("createDrawer", "setDrawerLayout", "setDrawerPinned", "setDrawerLabels", "addAppsToDrawer", "reorderDrawers", "reorderAppsInDrawer")

/** The tier of [tool]. Matches by suffix, as discovered tool names may carry a prefix. */
fun toolTier(tool: String) = when {
    destructiveTools.any { tool.endsWith(it) } -> ApprovalTier.Destructive
    editTools.any { tool.endsWith(it) } -> ApprovalTier.Edit
    else -> ApprovalTier.Read
}

/** Whether a call of [tier] (by default that of [tool]) asks first under [approval]. */
fun needsConfirmation(tool: String, approval: AssistantApproval, tier: ApprovalTier = toolTier(tool)) = when (approval) {
    AssistantApproval.Never -> false
    AssistantApproval.Destructive -> tier == ApprovalTier.Destructive
    AssistantApproval.All -> tier != ApprovalTier.Read
}

fun drawerNamed(drawers: List<DrawerContent>, label: String) = drawers.find { it.label.equals(label.trim(), ignoreCase = true) }

/** The app called [label], ignoring case and accents; else the only app whose name contains it, so "slack" finds "Slack - Team Chat". */
fun appNamed(apps: List<AppEntry>, label: String) = fold(label.trim()).let { needle ->
    apps.find { it.folded == needle } ?: needle.takeIf { it.isNotEmpty() }?.let { n -> apps.filter { n in it.folded }.singleOrNull() }
}

/** Whether renaming [drawer] to [name] would change nothing: the same name, case-sensitive, after trimming. */
fun alreadyNamed(drawer: DrawerContent?, name: String) = drawer != null && drawer.label == name.trim()

fun pinnedNote(drawer: DrawerContent) = (if (drawer.pinned) ", pinned open" else "") + (if (drawer.showLabels) "" else ", labels hidden")

/** Id of the home hot bar, which the assistant sees as a drawer; real drawers never have it. */
const val HOT_BAR_ID = -1L

/** [drawers] followed by the hot bar as shown on home, i.e. the most used apps when that is on, shown as a drawer called "<user-hot-bar>". */
fun withHotBar(drawers: List<DrawerContent>, settings: SearchSettings, apps: List<AppEntry>, recents: Map<AppId, List<Long>>, now: Long) =
    drawers + DrawerContent(HOT_BAR_ID, HOT_BAR_LABEL, if (settings.hotBarMostUsed) hotBarApps(apps, recents, now, settings).map { it.id } else settings.hotBar)

const val HOT_BAR_LABEL = "<user-hot-bar>"

/** Whether [label] names the hot bar, which only takes app changes. */
fun isHotBar(label: String) = label.trim().equals(HOT_BAR_LABEL, ignoreCase = true)

const val HOT_BAR_MOST_USED_REFUSAL = "The hot bar is in Most used mode, so it can't be edited until Most used is turned off in Search settings"
const val HOT_BAR_REFUSAL = "The hot bar only supports adding, removing and reordering apps"

fun describeDrawer(drawer: DrawerContent, apps: List<AppEntry>) =
    "${drawer.label} (${if (drawer.id == HOT_BAR_ID) "the home screen hot bar, up to $HOT_BAR_MAX apps" else drawer.layout.name + pinnedNote(drawer)}): ${installedApps(drawer, apps).joinToString { it.label }.ifEmpty { "no apps" }}"

fun describeSettings(settings: SearchSettings) = with(settings) {
    "Web engine: ${engine.label}${if (engine == WebEngine.Custom) " ($customUrl)" else ""}. Show apps: $apps, actions: $actions, web: $web. " +
        "App results layout: ${appLayout.name}. Default tab: ${defaultTab.name}. Usage half-life: ${halfLife.label}. Hot bar shows most used apps: $hotBarMostUsed. " +
        "History limit: ${historyLimit.name}. Chat resume: ${chatResume.name}. Multi-turn only: $multiTurnOnly. Show keyboard when opened by swiping up or down: $focusOnSwipe. Swipe down for assistant: $swipeDownAssistant."
}

fun describeUsage(recents: Map<AppId, List<Long>>, apps: List<AppEntry>, now: Long, halfLife: HalfLife) =
    mostUsed(apps, recents, now, halfLife).joinToString("\n") { "${it.label}: score ${"%.1f".format(score(recents.getValue(it.id), now, halfLife))}, last ${java.time.Instant.ofEpochMilli(recents.getValue(it.id).last())}" }.ifEmpty { "No app usage recorded" }

/** One line per search result, for the assistant; the web row is left out so the model never gets a link from here. */
fun describeSearch(results: List<SearchResult>) =
    results.take(20).mapNotNull {
        when (it) {
            is SearchResult.App -> "App: ${it.app.label}"
            is SearchResult.Action -> "Action: ${it.action.label}"
            is SearchResult.Web -> null
            is SearchResult.Assistant -> "Assistant: ${it.query}"
        }
    }.joinToString("\n").ifEmpty { "No results" }

/** Tool outputs for a write: what happened in words the model can relay. */
fun describeSave(result: SaveResult) = when (result) {
    SaveResult.Saved -> "Done"
    SaveResult.Conflict -> "A drawer with this name already exists"
    SaveResult.Failed -> "Couldn't save"
}

fun describeWrite(ok: Boolean) = if (ok) "Done" else "Couldn't save"

/** The enum value called [text], ignoring case and spaces around it. */
inline fun <reified E : Enum<E>> enumNamed(text: String) = enumValues<E>().find { it.name.equals(text.trim(), ignoreCase = true) }

/** [settings] with the setting [name] set to [value]; a failure's message says why not. The custom URL and assistant approvals are the user's to change. */
fun applySetting(settings: SearchSettings, name: String, value: String): Result<SearchSettings> {
    val flag = value.trim().lowercase().toBooleanStrictOrNull()
    fun <T> pick(new: T?, expected: String, apply: (T) -> SearchSettings) =
        new?.let { Result.success(apply(it)) } ?: Result.failure(IllegalArgumentException("Value must be $expected"))
    return when (name.trim().lowercase()) {
        "engine" -> pick(enumNamed<WebEngine>(value)?.takeIf { it != WebEngine.Custom }, "one of ${WebEngine.entries.filter { it != WebEngine.Custom }.joinToString { it.name }}") { settings.copy(engine = it) }
        "apps" -> pick(flag, "true or false") { settings.copy(apps = it) }
        "actions" -> pick(flag, "true or false") { settings.copy(actions = it) }
        "web" -> pick(flag, "true or false") { settings.copy(web = it) }
        "hotbarmostused" -> pick(flag, "true or false") { settings.copy(hotBarMostUsed = it) }
        "halflife" -> pick(enumNamed<HalfLife>(value), "one of ${HalfLife.entries.joinToString { it.name }}") { settings.copy(halfLife = it) }
        // The assistant only runs when its tab is shown.
        "defaulttab" -> pick(enumNamed<SearchTab>(value)?.takeIf { it in visibleTabs(true) }, "one of ${visibleTabs(true).joinToString { it.name }}") { settings.copy(defaultTab = it) }
        "applayout" -> pick(enumNamed<DrawerLayout>(value), "ROWS or COLUMNS") { settings.copy(appLayout = it) }
        "historylimit" -> pick(enumNamed<HistoryLimit>(value), "one of ${HistoryLimit.entries.joinToString { it.name }}") { settings.copy(historyLimit = it) }
        "chatresume" -> pick(enumNamed<ChatResume>(value), "one of ${ChatResume.entries.joinToString { it.name }}") { settings.copy(chatResume = it) }
        "focusonswipe" -> pick(flag, "true or false") { settings.copy(focusOnSwipe = it) }
        "swipedownassistant" -> pick(flag, "true or false") { settings.copy(swipeDownAssistant = it) }
        "multiturnonly" -> pick(flag, "true or false") { settings.copy(multiTurnOnly = it) }
        "customurl", "assistantapproval" -> Result.failure(IllegalArgumentException("$name can only be changed by the user in Search settings"))
        else -> Result.failure(IllegalArgumentException("Unknown setting $name"))
    }
}

private val contextTime = java.time.format.DateTimeFormatter.ofPattern("EEEE, MMMM d yyyy, h:mm a")

/** The date and time, for the assistant's instructions. */
fun timeContext(now: java.time.LocalDateTime) = "Now: ${now.format(contextTime)}."

/** The date, time and every drawer with its apps, for the assistant's instructions and each question. */
fun assistantContext(now: java.time.LocalDateTime, drawers: List<DrawerContent>, apps: List<AppEntry>) =
    timeContext(now) + " Drawers: " + drawers.joinToString("; ") { describeDrawer(it, apps) }.ifEmpty { "none" } + "."

/** [question] with the current [context] in front, since the agent's instructions are fixed for the whole chat. */
fun withContext(context: String, question: String) = "[$context]\n$question"

/** Tool results longer than this start collapsed. */
const val COLLAPSED_RESULT = 60

/** Whether a card's result is long enough to start collapsed. */
fun collapsible(result: String) = result.length > COLLAPSED_RESULT || '\n' in result

/** The agent's system prompt: the built-in [base], the user's own [prompt] when set, then the current [context]. */
fun assistantInstructions(base: String, prompt: String, context: String) =
    listOfNotNull(base, prompt.trim().ifEmpty { null }?.let { "The user's own instructions, which take priority:\n$it" }, context).joinToString("\n\n")
