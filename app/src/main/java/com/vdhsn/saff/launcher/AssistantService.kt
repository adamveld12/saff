package com.vdhsn.saff.launcher

import android.content.Context
import android.os.Build
import com.google.mlkit.genai.agent.Agent
import com.google.mlkit.genai.agent.AgentRunner
import com.google.mlkit.genai.agent.AgentTool
import com.google.mlkit.genai.agent.AppFunctionAgentTools
import com.google.mlkit.genai.agent.textTokens
import com.google.mlkit.genai.common.FeatureStatus
import com.google.mlkit.genai.prompt.Content
import com.google.mlkit.genai.prompt.Generation
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow

interface AssistantService {
    /** The on-device model can run here; false on any failure. */
    suspend fun availability(): Boolean
    /** Streams the reply to [text] token by token; the conversation continues across calls. A failure is thrown into the flow. */
    fun ask(text: String): Flow<String>
    /** Emits when a tool waits for the user; [answer] resumes it. */
    fun confirmations(): Flow<Confirmation>
    fun answer(confirmed: Boolean)
    fun close()
}

private const val INSTRUCTIONS = "You manage a phone launcher. Use the tools to answer and to change drawers (named groups of apps). " +
    "Refer to drawers and apps by name. Be brief. Never claim a change was made unless the tool said Done."

/** Gemini Nano through the ML Kit agent API; its tools are [AssistantTools], run as app functions. */
class MlKitAgentAssistantService(private val context: Context, private val yolo: () -> Boolean) : AssistantService {
    private val asks = MutableSharedFlow<Confirmation>(extraBufferCapacity = 1)
    private var reply: CompletableDeferred<Boolean>? = null
    private var runner: AgentRunner? = null

    // App functions need Android 16.
    override suspend fun availability() = Build.VERSION.SDK_INT >= 36 && try {
        Generation.getClient().checkStatus() == FeatureStatus.AVAILABLE
    } catch (_: Exception) {
        false
    }

    // Not enableAppFunctions(true): the docs forbid mixing it with addTools, which the confirmation wrapper needs.
    private suspend fun runner() = runner ?: AgentRunner(
        context,
        Agent.builder().setName("Assistant").setInstructions(INSTRUCTIONS).setMaxTurns(8)
            .addTools(AppFunctionAgentTools.discover(context).map { ConfirmingTool(it, yolo, ::confirm) }).build(),
    ).also { runner = it }

    override fun ask(text: String) = flow {
        emitAll(runner().getOrCreateSession("chat").runAsync(Content.builder().text(text).build()).textTokens())
    }

    override fun confirmations(): Flow<Confirmation> = asks

    override fun answer(confirmed: Boolean) { reply?.complete(confirmed) }

    override fun close() { runner?.close() }

    private suspend fun confirm(tool: String, args: Map<String, Any>): Boolean {
        val answer = CompletableDeferred<Boolean>().also { reply = it }
        asks.emit(Confirmation(tool, args.entries.joinToString { "${it.key}: ${it.value}" }))
        return answer.await()
    }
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
