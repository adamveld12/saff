package com.vdhsn.saff.launcher

import android.content.Context
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow

/** The FOSS build has no on-device model (ML Kit is proprietary), so the assistant reports itself unavailable. */
fun createAssistants(
    context: Context,
    gate: ConfirmationService,
    modelChoice: () -> Pair<ModelStage, ModelSpeed>,
    backend: () -> AssistantBackend,
): Assistants = UnavailableAssistantService.let { Assistants(it, it) }

private object UnavailableAssistantService : AssistantService, EvalService {
    override suspend fun availability() = ModelCheck(ModelStatus.Unavailable, "Not included in the FOSS build")
    override suspend fun toolNames() = emptyList<String>()
    override fun download(): Flow<DownloadProgress> = emptyFlow()
    override fun ask(text: String, image: String?, history: List<ChatMessage>): Flow<AssistantEvent> = emptyFlow()
    override fun confirmations(): Flow<Confirmation> = emptyFlow()
    override fun answer(confirmed: Boolean) = Unit
    override fun lastHandoff(): Long? = null
    override fun newChat() = Unit
    override fun close() = Unit
    override suspend fun run(requests: List<String>) = EvalRun(emptyList(), 0)
}
