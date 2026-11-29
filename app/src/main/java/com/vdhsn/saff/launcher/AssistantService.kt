package com.vdhsn.saff.launcher

import android.content.Context
import android.os.Build
import android.util.Log
import com.google.mlkit.genai.agent.Agent
import com.google.mlkit.genai.agent.AgentRunner
import com.google.mlkit.genai.agent.AgentTool
import com.google.mlkit.genai.agent.AppFunctionAgentTools
import com.google.mlkit.genai.agent.AgentEvent
import com.google.mlkit.genai.common.DownloadStatus
import com.google.mlkit.genai.common.FeatureStatus
import com.google.mlkit.genai.prompt.Content
import com.google.mlkit.genai.prompt.Generation
import com.google.mlkit.genai.prompt.GenerationConfig
import com.google.mlkit.genai.prompt.GenerativeModel
import com.google.mlkit.genai.prompt.ModelConfig
import com.google.mlkit.genai.prompt.ModelPreference
import com.google.mlkit.genai.prompt.ModelReleaseStage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.mapNotNull

interface AssistantService {
    /** Whether the on-device model can run here, and why; Unavailable on any failure. */
    suspend fun availability(): ModelCheck
    /** Names of the tools discovered as app functions. */
    suspend fun toolNames(): List<String>
    /** Downloads the model, emitting its progress; a failure is thrown into the flow. */
    fun download(): Flow<DownloadProgress>
    /** Streams the reply to [text]: text tokens and tool calls; the conversation continues across calls. A failure is thrown into the flow. */
    fun ask(text: String): Flow<AssistantEvent>
    /** Emits when a tool waits for the user; [answer] resumes it. */
    fun confirmations(): Flow<Confirmation>
    fun answer(confirmed: Boolean)
    fun close()
}

private const val TAG = "SaffAssistant"

private fun featureStatusName(status: Int) = when (status) {
    FeatureStatus.UNAVAILABLE -> "UNAVAILABLE"
    FeatureStatus.DOWNLOADABLE -> "DOWNLOADABLE"
    FeatureStatus.DOWNLOADING -> "DOWNLOADING"
    FeatureStatus.AVAILABLE -> "AVAILABLE"
    else -> "unknown"
}

private const val INSTRUCTIONS = "You manage a phone launcher. Use the tools to answer and to change drawers (named groups of apps). " +
    "Refer to drawers and apps by name. Be brief. Never claim a change was made unless the tool said Done."

/** Gemini Nano through the ML Kit agent API; its tools are [AssistantTools], run as app functions. */
class MlKitAgentAssistantService(private val context: Context, private val yolo: () -> Boolean, private val choice: () -> Pair<ModelStage, ModelSpeed>) : AssistantService {
    private val asks = MutableSharedFlow<Confirmation>(extraBufferCapacity = 1)
    private var reply: CompletableDeferred<Boolean>? = null
    private var runner: AgentRunner? = null

    private var client: Pair<Pair<ModelStage, ModelSpeed>, GenerativeModel>? = null

    /** The client for the chosen model; a new choice closes the old client and the agent built on it. */
    private val model: GenerativeModel get() {
        val chosen = choice()
        client?.takeIf { it.first == chosen }?.let { return it.second }
        runner?.close(); runner = null
        client?.second?.close()
        return Generation.getClient(GenerationConfig.Builder().apply {
            modelConfig = ModelConfig.Builder().apply {
                releaseStage = if (chosen.first == ModelStage.Preview) ModelReleaseStage.PREVIEW else ModelReleaseStage.STABLE
                preference = if (chosen.second == ModelSpeed.Full) ModelPreference.FULL else ModelPreference.FAST
            }.build()
        }.build()).also { client = chosen to it }
    }


    override suspend fun availability(): ModelCheck {
        val check = try {
            if (Build.VERSION.SDK_INT < 36) ModelCheck(ModelStatus.Unavailable, "Android SDK ${Build.VERSION.SDK_INT}, needs 36") else {
                val status = model.checkStatus()
                val mapped = when (status) {
                    FeatureStatus.AVAILABLE -> ModelStatus.Available
                    FeatureStatus.DOWNLOADABLE -> ModelStatus.Downloadable
                    FeatureStatus.DOWNLOADING -> ModelStatus.Downloading
                    else -> ModelStatus.Unavailable
                }
                ModelCheck(mapped, "FeatureStatus $status ${featureStatusName(status)}")
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            ModelCheck(ModelStatus.Unavailable, "${e::class.java.name}: ${e.message} at ${e.stackTrace.take(3).joinToString(" < ")}").also { Log.w(TAG, it.reason, e) }
        }
        if (check.status != ModelStatus.Available) Log.w(TAG, "Assistant ${check.status}: ${check.reason}")
        return check
    }

    // Our own functions by id, from the KSP-generated inventory, rather than whatever discovery happens to find.
    private val functionIds = `$AssistantTools_AppFunctionInventory`().functionIdToMetadataMap.keys.toList()

    override suspend fun toolNames() = AppFunctionAgentTools.discover(context, functionIds).map { it.name }

    override fun download() = flow {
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

    // Not enableAppFunctions(true): the docs forbid mixing it with addTools, which the confirmation wrapper needs.
    private suspend fun runner() = runner ?: AgentRunner(
        context,
        Agent.builder().setName("Assistant").setInstructions(INSTRUCTIONS).setMaxTurns(8)
            .addTools(AppFunctionAgentTools.discover(context, functionIds).map { ConfirmingTool(it, yolo, ::confirm) }).build(),
        model,
    ).also { runner = it }

    override fun ask(text: String) = flow {
        emitAll(runner().getOrCreateSession("chat").runAsync(Content.builder().text(text).build()).mapNotNull(::assistantEvent))
    }

    override fun confirmations(): Flow<Confirmation> = asks

    override fun answer(confirmed: Boolean) { reply?.complete(confirmed) }

    override fun close() {
        reply?.complete(false)
        runner?.close()
        runner = null
        client?.second?.close(); client = null
    }

    private suspend fun confirm(tool: String, args: Map<String, Any>): Boolean {
        reply?.complete(false)
        val answer = CompletableDeferred<Boolean>().also { reply = it }
        asks.emit(Confirmation(tool, args.entries.joinToString { "${it.key}: ${it.value}" }))
        return try { answer.await() } finally { if (reply === answer) reply = null }
    }
}

/** Partial texts are deltas (what `textTokens()` emits); the final non-partial text repeats them, so it is dropped. */
private fun assistantEvent(event: AgentEvent) = when (event) {
    is AgentEvent.TextMessage -> if (event.isPartial) AssistantEvent.Text(event.text) else null
    is AgentEvent.FunctionCall -> AssistantEvent.ToolCalled(event.name, event.args.mapValues { it.value.toString() })
    is AgentEvent.FunctionResponse -> AssistantEvent.ToolReturned(event.name, toolResultText(event.response))
    else -> null
}

/** Runs [delegate] after the user agrees, when [needsConfirmation] says it must. */
private class ConfirmingTool(
    delegate: AgentTool,
    private val yolo: () -> Boolean,
    private val confirm: suspend (String, Map<String, Any>) -> Boolean,
) : AgentTool(delegate) {
    override suspend fun execute(args: Map<String, Any>): Map<String, Any?> =
        if (needsConfirmation(name, yolo()) && !confirm(name, args)) mapOf("status" to "CANCELLED_BY_USER", "message" to "Action was declined by the user.")
        else checkNotNull(delegate).execute(args)
}
