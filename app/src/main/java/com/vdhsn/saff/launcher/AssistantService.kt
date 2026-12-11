package com.vdhsn.saff.launcher

import kotlinx.coroutines.flow.Flow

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

const val MAX_TURNS = 8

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

/** The assistant and the eval harness a flavor provides; see `createAssistants` in each distribution's source set. */
data class Assistants(val assistant: AssistantService, val eval: EvalService)
