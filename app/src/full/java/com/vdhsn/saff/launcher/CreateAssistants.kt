package com.vdhsn.saff.launcher

import android.content.Context

/** Gemini Nano through ML Kit: the agent runner or the prompt loop, as the developer setting picks. */
fun createAssistants(
    context: Context,
    gate: ConfirmationService,
    modelChoice: () -> Pair<ModelStage, ModelSpeed>,
    backend: () -> AssistantBackend,
): Assistants {
    val model = ModelClient(modelChoice)
    val prompt = MlKitPromptAssistantService(context, gate, model)
    return Assistants(ChosenAssistantService(MlKitAgentAssistantService(context, gate, model), prompt, backend), prompt)
}
