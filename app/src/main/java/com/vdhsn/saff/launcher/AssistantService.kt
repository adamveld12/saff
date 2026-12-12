package com.vdhsn.saff.launcher

import android.content.Context
import java.time.LocalDateTime
import android.os.Build
import android.util.Log
import com.google.mlkit.genai.agent.Agent
import com.google.mlkit.genai.agent.AgentRunner
import com.google.mlkit.genai.agent.AppFunctionAgentTools
import com.google.mlkit.genai.agent.AgentEvent
import com.google.mlkit.genai.common.DownloadStatus
import com.google.mlkit.genai.common.FeatureStatus
import com.google.mlkit.genai.common.GenAiException
import java.time.Duration
import com.google.mlkit.genai.prompt.Content
import com.google.mlkit.genai.prompt.Generation
import com.google.mlkit.genai.prompt.GenerationConfig
import com.google.mlkit.genai.prompt.GenerativeModel
import com.google.mlkit.genai.prompt.ModelConfig
import com.google.mlkit.genai.prompt.ModelPreference
import com.google.mlkit.genai.prompt.ModelReleaseStage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.transform

interface AssistantService {
    /** Whether the on-device model can run here, and why; Unavailable on any failure. */
    suspend fun availability(): ModelCheck
    /** Names of the tools discovered as app functions. */
    suspend fun toolNames(): List<String>
    /** Downloads the model, emitting its progress; a failure is thrown into the flow. */
    fun download(): Flow<DownloadProgress>
    /** Streams the reply to [text], with the photo at [image] when given: text tokens and tool calls; the conversation continues across calls. A failure is thrown into the flow. [history] is the chat so far, for an assistant that does not keep it itself. */
    fun ask(text: String, image: String? = null, history: List<ChatMessage> = emptyList()): Flow<AssistantEvent>
    /** Emits when a tool waits for the user; [answer] resumes it. */
    fun confirmations(): Flow<Confirmation>
    fun answer(confirmed: Boolean)
    /** When the current reply last started another app, in epoch millis; null if it did not. */
    fun lastHandoff(): Long?
    /** Forgets the conversation; the next question starts a new one. */
    fun newChat()
    fun close()
}

private const val TAG = "SaffAssistant"

const val MAX_TURNS = 8

/** "in 5 minutes" for a retry [delay]; [fallback] when the service gave none. */
internal fun retryIn(delay: Duration?, fallback: String) = when {
    delay == null || delay.isZero || delay.isNegative -> fallback
    delay.seconds < 60 -> "in ${delay.seconds.coerceAtLeast(1)} seconds"
    delay.toMinutes() < 60 -> "in ${(delay.seconds + 59) / 60} minutes"
    else -> "in ${(delay.toMinutes() + 59) / 60} hours"
}

/** Plain words for the AICore errors the user can act on; null for anything else. */
private fun friendlyError(e: Throwable, withImage: Boolean) = generateSequence(e) { it.cause }.filterIsInstance<GenAiException>().firstOrNull()?.let { g ->
    when (g.errorCode) {
        GenAiException.ErrorCode.NOT_AVAILABLE -> "On-device AI is unavailable right now. Check AICore, or try again in a moment."
        GenAiException.ErrorCode.BUSY -> "On-device AI is busy. Try again ${retryIn(g.retryDelay, "in a moment")}."
        GenAiException.ErrorCode.PER_APP_BATTERY_USE_QUOTA_EXCEEDED -> "On-device AI has used up its battery quota for this app. Try again ${retryIn(g.retryDelay, "in about an hour")}."
        GenAiException.ErrorCode.INVALID_INPUT_IMAGE -> "The model couldn't use that photo. Try another."
        GenAiException.ErrorCode.NOT_SUPPORTED -> if (withImage) PHOTOS_UNSUPPORTED else "The on-device model doesn't support that request."
        else -> null
    }
}

private fun hasCode(e: Throwable, code: Int) = generateSequence(e) { it.cause }.any { it is GenAiException && it.errorCode == code }

private fun isMaxTurns(e: Throwable) = generateSequence(e) { it.cause }.any { it is GenAiException && it.errorCode == GenAiException.ErrorCode.MAX_TURNS_EXCEEDED }

private fun featureStatusName(status: Int) = when (status) {
    FeatureStatus.UNAVAILABLE -> "UNAVAILABLE"
    FeatureStatus.DOWNLOADABLE -> "DOWNLOADABLE"
    FeatureStatus.DOWNLOADING -> "DOWNLOADING"
    FeatureStatus.AVAILABLE -> "AVAILABLE"
    else -> "unknown"
}

private const val INSTRUCTIONS = "You manage a phone launcher. Use the tools to answer and to change drawers (named groups of apps). " +
    "Whenever a request involves drawers or apps, first call listDrawers and listInstalledApps to get the current, exact names, " +
    "even if you think you know them, and use those names in later calls. " +
    "Always reuse an existing drawer whose name is similar (for example finance, Finance Apps, Money); " +
    "create a new drawer only when the user explicitly asks for a new one. " +
    "The drawer named <user-hot-bar> is special: it is the hot bar of favorite apps on the home screen and holds at most 5 apps. " +
    "Use it when the user mentions the hot bar, favorites or the dock; you can add, remove and reorder its apps, but never rename, delete, pin or change its layout, " +
    "and call it \"hot bar\" when talking to the user. " +
    "Refer to drawers and apps by name. Be brief. Never claim a change was made unless the tool said Done. " +
    "When asked to add apps of a kind (finance, travel, ...), pick the matching installed apps yourself and add them; don't ask the user to choose. " +
    "For several renames or several apps to add, use renameDrawers or addAppsToDrawer once instead of repeating the single-item tools. " +
    "Don't make changes that wouldn't change anything. " +
    "Format replies with only **bold**, *italic*, '- ' bullet lines and the → arrow. Never use LaTeX, tables, headings or code blocks. " +
    "To open an app, use openApp. To search the web, use openWebSearch; search only looks things up inside the launcher. " +
    "For device actions (torch, brightness, Do Not Disturb, maps, navigation, calling, texting, email, sharing text, music) call findActions with the request in a few words (such as navigate home); it also shows the current state of the torch, brightness and Do Not Disturb, so use it to answer \"is Do Not Disturb on?\", " +
    "then runAction with the id and the parameters as JSON, such as {\"query\": \"coffee\"}; never guess an id or parameter. " +
    "If a required parameter is missing, ask the user for it. " +
    "Timers and alarms can be set but not listed or cancelled: use showTimers or showAlarms to open the clock app. " +
    "For calendar questions use listEvents, findEvents and getEvent, with dates and times written like 2026-12-01T09:00 using the current date and time you are given; getEvent takes the number in brackets. " +
    "createEvent only opens the calendar app with the event filled in and the user taps Save, so never say the event was added."

/** The on-device Gemini Nano 4 model (the preview release stage, the only one with tool calling) of the chosen speed, shared by the assistants; a new choice closes the old client. */
class ModelClient(private val choice: () -> ModelSpeed) {
    private var client: Pair<ModelSpeed, GenerativeModel>? = null
    // The speed used instead of the chosen one (first) when only the other (second) is available; the saved choice is not touched.
    private var fallback: Pair<ModelSpeed, ModelSpeed>? = null

    private fun clientFor(speed: ModelSpeed): GenerativeModel {
        client?.takeIf { it.first == speed }?.let { return it.second }
        client?.second?.close()
        return Generation.getClient(GenerationConfig.Builder().apply {
            modelConfig = ModelConfig.Builder().apply {
                releaseStage = ModelReleaseStage.PREVIEW
                preference = if (speed == ModelSpeed.Thinking) ModelPreference.FULL else ModelPreference.FAST
            }.build()
        }.build()).also { client = speed to it }
    }

    val model: GenerativeModel get() = choice().let { chosen -> clientFor(fallback?.takeIf { it.first == chosen }?.second ?: chosen) }

    /** The chosen speed's model, or the other speed's when the chosen is unavailable and the other is not. */
    suspend fun availability(): ModelCheck {
        val chosen = choice()
        val other = ModelSpeed.entries.first { it != chosen }
        fallback = null
        val first = check(chosen)
        if (first.status != ModelStatus.Unavailable) return first
        val second = check(other)
        return if (effectiveSpeed(chosen, first.status, second.status) == other) second.also { fallback = chosen to other } else first
    }

    private suspend fun check(speed: ModelSpeed): ModelCheck {
        val check = try {
            if (Build.VERSION.SDK_INT < 36) ModelCheck(ModelStatus.Unavailable, "Android SDK ${Build.VERSION.SDK_INT}, needs 36") else {
                val status = clientFor(speed).checkStatus()
                val mapped = when (status) {
                    FeatureStatus.AVAILABLE -> ModelStatus.Available
                    FeatureStatus.DOWNLOADABLE -> ModelStatus.Downloadable
                    FeatureStatus.DOWNLOADING -> ModelStatus.Downloading
                    else -> ModelStatus.Unavailable
                }
                ModelCheck(mapped, "$speed: FeatureStatus $status ${featureStatusName(status)}", if (mapped == ModelStatus.Available) modelVersion(speed) else null, speed)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            ModelCheck(ModelStatus.Unavailable, "${e::class.java.name}: ${e.message} at ${e.stackTrace.take(3).joinToString(" < ")}").also { Log.w(TAG, it.reason, e) }
        }
        if (check.status != ModelStatus.Available) Log.w(TAG, "Assistant ${check.status}: ${check.reason}")
        return check
    }

    /** The model's name, which changes when AICore updates it; null when it can't be read. */
    private suspend fun modelVersion(speed: ModelSpeed) = try { clientFor(speed).getBaseModelName() } catch (e: CancellationException) { throw e } catch (_: Exception) { null }

    fun download() = flow {
        var total = 0L
        model.download().collect {
            when (it) {
                is DownloadStatus.DownloadStarted -> { total = it.bytesToDownload; emit(DownloadProgress(0, total)) }
                is DownloadStatus.DownloadProgress -> emit(DownloadProgress(it.totalBytesDownloaded, total))
                is DownloadStatus.DownloadFailed -> throw it.e
                else -> Unit
            }
        }
    }

    fun close() { client?.second?.close(); client = null }
}

/** Gemini Nano through the ML Kit agent API; its tools are [AssistantTools], run as app functions. */
class MlKitAgentAssistantService(
    private val context: Context,
    private val gate: ConfirmationService,
    private val client: ModelClient,
) : AssistantService {
    private var runner: Pair<GenerativeModel, AgentRunner>? = null

    override suspend fun availability() = client.availability()

    // Our own functions by id, from the KSP-generated inventory, rather than whatever discovery happens to find.
    // Built on first use, not while the launcher starts.
    private val functionIds by lazy { `$AssistantTools_AppFunctionInventory`().functionIdToMetadataMap.keys.toList() }

    // The agent needs API 36, so below it there are no tools to find and discovery is skipped.
    override suspend fun toolNames(): List<String> = if (Build.VERSION.SDK_INT < 36) emptyList() else AppFunctionAgentTools.discover(context, functionIds).map { it.name }

    override fun download() = client.download()

    // The agent discovers our app functions itself; destructive ones ask the user inside AssistantTools.
    private suspend fun runner(): AgentRunner {
        val model = client.model
        runner?.takeIf { it.first === model }?.let { return it.second }
        runner?.second?.close()
        return AgentRunner(
            context,
            Agent.builder().setName("Assistant").setInstructions(assistantInstructions(INSTRUCTIONS, app.searchSettings.settings().assistantPrompt, context())).setMaxTurns(MAX_TURNS)
                .enableAppFunctions(true).addAppFunctionIds(functionIds).build(),
            model,
        ).also { runner = model to it }
    }

    override fun ask(text: String, image: String?, history: List<ChatMessage>) = flow {
        app.turnLog.begin()
        val dev = app.searchSettings.settings().devMode
        val photo = image?.let { app.images.load(it) ?: return@flow emit(AssistantEvent.Failed("Couldn't read that photo.")) }
        val content = Content.builder().text(withContext(context(), text)).apply { photo?.let { image(it) } }.build()
        emitAll(runner().getOrCreateSession("chat").runAsync(content).transform { raw ->
            if (dev) Log.d(TAG, rawEventLog(raw))
            rawKind(raw)?.let { emit(AssistantEvent.Raw(it)) }
            assistantEvent(raw)?.let { emit(it) }
        })
    }.mappingErrors(image)

    override fun confirmations(): Flow<Confirmation> = gate.requests()

    override fun answer(confirmed: Boolean) = gate.answer(confirmed)

    override fun lastHandoff() = app.turnLog.lastHandoff()

    private val app get() = context.applicationContext as SaffApp

    private suspend fun context() = app.assistantContextNow()

    override fun newChat() {
        gate.cancel()
        runner?.second?.close()
        runner = null
    }

    override fun close() {
        gate.cancel()
        runner?.second?.close()
        runner = null
        client.close()
    }
}

/** The date, time and every drawer with its apps, the hot bar included, as they are now. */
internal suspend fun SaffApp.assistantContextNow() =
    assistantContext(LocalDateTime.now(), withHotBar(drawers.current().orEmpty(), searchSettings.settings(), apps.cached(), searchSettings.recents(), clock.nowMillis()), apps.cached())

/** Failures the user can act on become [AssistantEvent.Failed] with plain words; others are rethrown. */
internal fun Flow<AssistantEvent>.mappingErrors(image: String?) = catch { e ->
    // ML Kit has no check for image input, so a refusal is how the model says it can't take photos.
    if (image != null && hasCode(e, GenAiException.ErrorCode.NOT_SUPPORTED)) emit(AssistantEvent.ImagesUnsupported)
    when {
        isMaxTurns(e) -> emit(AssistantEvent.TurnsExhausted(MAX_TURNS))
        else -> friendlyError(e, image != null)?.let { emit(AssistantEvent.Failed(it)) } ?: throw e
    }
}

/** Forwards to the assistant the developer setting picks, the agent runner unless it says otherwise. */
class ChosenAssistantService(
    private val agent: AssistantService,
    private val prompt: AssistantService,
    private val backend: () -> AssistantBackend,
) : AssistantService by agent {
    private val current get() = if (backend() == AssistantBackend.Prompt) prompt else agent

    override suspend fun availability() = current.availability()
    override suspend fun toolNames() = current.toolNames()
    override fun download() = current.download()
    override fun ask(text: String, image: String?, history: List<ChatMessage>) = current.ask(text, image, history)

    override fun newChat() { agent.newChat(); prompt.newChat() }
    override fun close() { agent.close(); prompt.close() }
}

private fun rawKind(event: AgentEvent) = when (event) {
    is AgentEvent.TextMessage -> RawKind.Text
    is AgentEvent.FunctionCall -> RawKind.Call
    is AgentEvent.FunctionResponse -> RawKind.Response
    else -> null
}

/** One line for the dev log: the event's type, and its name and args, or its text length. */
private fun rawEventLog(event: AgentEvent) = when (event) {
    is AgentEvent.TextMessage -> "TextMessage partial=${event.isPartial} length=${event.text.length}"
    is AgentEvent.FunctionCall -> "FunctionCall ${event.name} ${event.args}"
    is AgentEvent.FunctionResponse -> "FunctionResponse ${event.name} ${event.response}"
    else -> event::class.java.simpleName
}

/** Partial texts are deltas (what `textTokens()` emits); the final non-partial text is the whole reply and replaces them. */
private fun assistantEvent(event: AgentEvent) = when (event) {
    is AgentEvent.TextMessage -> if (event.isPartial) AssistantEvent.Text(event.text) else AssistantEvent.FinalText(event.text)
    is AgentEvent.FunctionCall -> AssistantEvent.ToolCalled(event.name, event.args.mapValues { it.value.toString() })
    is AgentEvent.FunctionResponse -> AssistantEvent.ToolReturned(event.name, toolResultText(event.response))
    else -> null
}
