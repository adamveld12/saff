package com.vdhsn.saff.launcher

import android.content.Context
import android.graphics.Bitmap
import com.google.mlkit.genai.common.ExperimentalGenAiApi
import com.google.mlkit.genai.common.FunctionArgValue
import com.google.mlkit.genai.common.FunctionCall
import com.google.mlkit.genai.prompt.Content
import com.google.mlkit.genai.prompt.FunctionCallPart
import com.google.mlkit.genai.prompt.FunctionResponsePart
import com.google.mlkit.genai.prompt.GenerateContentRequest
import com.google.mlkit.genai.prompt.SystemInstruction
import com.google.mlkit.genai.schema.tools.FunctionDeclaration
import com.google.mlkit.genai.schema.tools.FunctionSchema
import com.google.mlkit.genai.schema.tools.FunctionType
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.FlowCollector
import kotlinx.coroutines.flow.flow
import org.json.JSONArray
import org.json.JSONObject

/** The model's whole context, in tokens, when it can't be asked. */
private const val CONTEXT_TOKENS = 4000

/** Room kept for the reply, in tokens. */
private const val REPLY_TOKENS = 400

/** How many times a request that is too long is cut again, using the model's own count. */
private const val FIT_PASSES = 3

private suspend fun <T> orElse(default: T, block: suspend () -> T) = try { block() } catch (e: CancellationException) { throw e } catch (_: Exception) { default }

/** Gemini Nano through the ML Kit prompt API, with our own chat loop: the history, the tools and the turn cap are ours. */
class MlKitPromptAssistantService(
    private val context: Context,
    private val gate: ConfirmationService,
    private val client: ModelClient,
    private val router: ToolRouterService,
) : AssistantService, EvalService {
    private val app get() = context.applicationContext as SaffApp

    private val tools by lazy { toolRegistry(AssistantToolbox(app)) }

    override suspend fun availability() = client.availability()

    override suspend fun toolNames() = tools.map { it.name }

    override fun download() = client.download()

    override fun ask(text: String, image: String?, history: List<ChatMessage>) = flow {
        app.turnLog.begin()
        val photo = image?.let { app.images.load(it) ?: return@flow emit(AssistantEvent.Failed("Couldn't read that photo.")) }
        val start = turnsOf(history) + Turn.User(text)
        val preload = preload(start, text, photo)
        for (turn in preload) when (turn) {
            is Turn.Call -> emit(AssistantEvent.ToolCalled(turn.name, turn.args))
            is Turn.Result -> emit(AssistantEvent.ToolReturned(turn.name, turn.text))
            else -> Unit
        }
        converse(start + preload, photo)
    }.mappingErrors(image)

    /** With the tool picker on, the tools [request] likely needs, loaded before the model's first reply; nothing when it is off or unsure. */
    private suspend fun preload(turns: List<Turn>, request: String, photo: Bitmap?) =
        if (app.searchSettings.settings().toolPicker) routedTurns(tools, router.route(request, photo, tools), turns) else emptyList()

    /** Asks the model, runs the tools it calls and asks again, until it answers or the turn cap ends it. */
    private suspend fun FlowCollector<AssistantEvent>.converse(start: List<Turn>, photo: Bitmap?) {
        var turns = start
        while (true) {
            val reply = generate(request(turns, photo), turns.size)
            when (val step = nextStep(turns, reply)) {
                is Step.Answer -> return emit(AssistantEvent.FinalText(step.text))
                Step.TurnCapReached -> return emit(AssistantEvent.TurnsExhausted(MAX_TURNS))
                is Step.CallTools -> for (call in step.calls) {
                    emit(AssistantEvent.Raw(RawKind.Call))
                    emit(AssistantEvent.ToolCalled(call.name, call.args))
                    val result = run(call)
                    emit(AssistantEvent.Raw(RawKind.Response))
                    emit(AssistantEvent.ToolReturned(call.name, result))
                    turns = turns + call + Turn.Result(call.id, call.name, result)
                }
            }
        }
    }

    private suspend fun run(call: Turn.Call) = tools.find { it.name == call.name }?.let { tool ->
        argError(tool, call.args) ?: try { tool.run(call.args) } catch (e: CancellationException) { throw e } catch (e: Exception) { "Failed: ${e.message}" }
    } ?: "No tool named ${call.name}"

    /** Streams the model's reply to [request], passing its text on as it arrives. */
    private suspend fun FlowCollector<AssistantEvent>.generate(request: GenerateContentRequest, round: Int) =
        generate(request, round) { emit(AssistantEvent.Raw(RawKind.Text)); emit(AssistantEvent.Text(it)) }

    private suspend fun generate(request: GenerateContentRequest, round: Int, onText: suspend (String) -> Unit): ModelReply {
        val text = StringBuilder()
        val calls = mutableListOf<FunctionCall>()
        client.model.generateContentStream(request).collect { chunk ->
            chunk.candidates.firstOrNull()?.let { candidate ->
                candidate.text.orEmpty().takeIf { it.isNotEmpty() }?.let { text.append(it); onText(it) }
                calls += candidate.functionCalls.orEmpty()
            }
        }
        return ModelReply(text.toString(), calls.mapIndexed { i, c -> Turn.Call(c.id ?: "call${round}_$i", c.name, c.arguments.mapValues { argText(it.value) }) })
    }

    /** Dry run: only the model's first reply to each of [requests] is read, so no tool runs. */
    override suspend fun run(requests: List<String>) = EvalRun(
        requests.map { q ->
            orElse<Turn.Call?>(null) { listOf(Turn.User(q)).let { start -> generate(request(start + preload(start, q, null), null), 0) {}.calls.firstOrNull() } }
        },
        orElse(estimateTokens(PROMPT_INSTRUCTIONS)) { client.model.countTokens(request(listOf(Turn.User("Hi")), null)).totalTokens },
    )

    /** The request for [turns]: the system prompt, the tools loaded so far and as much of the history as fits the model's context. */
    @OptIn(ExperimentalGenAiApi::class)
    private suspend fun request(turns: List<Turn>, photo: Bitmap?): GenerateContentRequest {
        val system = assistantInstructions(PROMPT_INSTRUCTIONS, app.searchSettings.settings().assistantPrompt, app.assistantContextNow())
        val active = activeTools(tools, turns)
        val declarations = active.map(::declaration)
        val limit = orElse(CONTEXT_TOKENS) { client.model.getTokenLimit() }
        val fixed = estimateTokens(system) + active.sumOf { estimateTokens(it.name + it.description + it.params.joinToString { p -> p.name + p.description }) + 20 }
        fun build(budget: Int) = fitHistory(turns, budget).let { fit ->
            GenerateContentRequest.Builder(fit.mapIndexed { i, t -> content(t, photo.takeIf { i == fit.indexOfLast { it is Turn.User } }) }).apply {
                systemInstruction = SystemInstruction(system)
                dynamicTools = declarations
                maxOutputTokens = REPLY_TOKENS
            }.build()
        }
        var budget = limit - REPLY_TOKENS - fixed
        repeat(FIT_PASSES) {
            val request = build(budget)
            val over = orElse(0) { client.model.countTokens(request).totalTokens } + REPLY_TOKENS - limit
            if (over <= 0) return request
            budget -= over
        }
        return build(budget)
    }

    override fun confirmations() = gate.requests()

    override fun answer(confirmed: Boolean) = gate.answer(confirmed)

    override fun lastHandoff() = app.turnLog.lastHandoff()

    override fun newChat() = gate.cancel()

    override fun close() {
        gate.cancel()
        router.close()
    }
}

private fun content(turn: Turn, photo: Bitmap?) = Content.builder().apply {
    when (turn) {
        is Turn.User -> { role(Content.Role.USER); text(turn.text); photo?.let { image(it) } }
        is Turn.Model -> { role(Content.Role.MODEL); text(turn.text) }
        is Turn.Call -> { role(Content.Role.MODEL); addPart(FunctionCallPart(FunctionCall(turn.name, turn.args.mapValues { FunctionArgValue.StringValue(it.value) }, turn.id))) }
        is Turn.Result -> { role(Content.Role.USER); addPart(FunctionResponsePart(turn.id, turn.name, mapOf("result" to turn.text))) }
    }
}.build()

private fun declaration(tool: ToolDef) =
    if (tool.params.isEmpty()) FunctionDeclaration(tool.name, tool.description)
    else FunctionDeclaration(tool.name, tool.description, FunctionSchema(FunctionType.OBJECT, null, tool.params.associate { it.name to schema(it) }, tool.params.filter { it.required }.map { it.name }))

private fun schema(param: Param) = when (param.type) {
    ParamType.Text -> FunctionSchema(FunctionType.STRING, param.description)
    ParamType.Number -> FunctionSchema(FunctionType.INTEGER, param.description)
    ParamType.Flag -> FunctionSchema(FunctionType.BOOLEAN, param.description)
    ParamType.TextList -> FunctionSchema(FunctionType.ARRAY, param.description, items = FunctionSchema(FunctionType.STRING))
}

/** A call argument as the text the tools take: lists as a JSON array, objects as JSON, whole numbers without a decimal point. */
private fun argText(value: FunctionArgValue): String = when (value) {
    is FunctionArgValue.StringValue -> value.value
    is FunctionArgValue.IntValue -> value.value.toString()
    is FunctionArgValue.LongValue -> value.value.toString()
    is FunctionArgValue.DoubleValue -> if (value.value % 1.0 == 0.0) value.value.toLong().toString() else value.value.toString()
    is FunctionArgValue.BoolValue -> value.value.toString()
    is FunctionArgValue.ListValue -> JSONArray(value.values.map { argText(it) }).toString()
    is FunctionArgValue.MapValue -> JSONObject(value.map.mapValues { argText(it.value) }).toString()
    else -> value.toString()
}
