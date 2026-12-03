package com.vdhsn.saff.launcher

/** One entry of the conversation as the model sees it. */
sealed interface Turn {
    data class User(val text: String) : Turn
    data class Model(val text: String) : Turn
    data class Call(val id: String, val name: String, val args: Map<String, String>) : Turn
    data class Result(val id: String, val name: String, val text: String) : Turn
}

/** What the model answered: some text, and the tools it wants called. */
data class ModelReply(val text: String, val calls: List<Turn.Call>)

/** What the chat does after a [ModelReply]. */
sealed interface Step {
    data class CallTools(val calls: List<Turn.Call>) : Step
    data class Answer(val text: String) : Step
    data object TurnCapReached : Step
}

const val EMPTY_ANSWER = "The model gave no answer. Try asking another way."

/** The next step, given the [history] so far: the reply is the final answer when it calls no tool, and the turn cap ends a chain of calls. */
fun nextStep(history: List<Turn>, reply: ModelReply): Step = when {
    reply.calls.isEmpty() -> Step.Answer(reply.text.trim().ifEmpty { EMPTY_ANSWER })
    history.takeLastWhile { it !is Turn.User }.count { it is Turn.Call } + reply.calls.size > MAX_TURNS -> Step.TurnCapReached
    else -> Step.CallTools(reply.calls)
}

/** The conversation of a saved or running chat: tool cards that never got a result are left out. */
fun turnsOf(messages: List<ChatMessage>): List<Turn> = messages.flatMapIndexed { i, m ->
    val result = m.tool?.result
    when {
        m.fromUser -> listOf(Turn.User(questionText(m.text)))
        m.tool == null -> stripToolCall(m.text).takeIf { it.isNotEmpty() }?.let { listOf(Turn.Model(it)) }.orEmpty()
        result == null -> emptyList()
        else -> listOf(Turn.Call("c$i", m.tool.name, m.tool.args), Turn.Result("c$i", m.tool.name, result))
    }
}

/** The tokens in [text], roughly. */
fun estimateTokens(text: String) = text.length / 4 + 1

private fun turnTokens(turn: Turn) = estimateTokens(when (turn) {
    is Turn.User -> turn.text
    is Turn.Model -> turn.text
    is Turn.Call -> turn.name + turn.args.entries.joinToString { "${it.key}=${it.value}" }
    is Turn.Result -> turn.text
})

/** A tool result older than the newest is cut to this many characters when the conversation gets too long. */
const val OLD_RESULT_CHARS = 80

/** [turns] cut to about [budget] tokens: tool results shrink first, oldest first, then the oldest turns go. The newest question always stays, and when it alone is over budget its tool results are truncated. */
fun fitHistory(turns: List<Turn>, budget: Int): List<Turn> {
    if (turns.sumOf(::turnTokens) <= budget) return turns
    val long = turns.indexOfFirst { it is Turn.Result && it.text.length > OLD_RESULT_CHARS + 1 }
    if (long >= 0) return fitHistory(turns.mapIndexed { i, t -> if (i == long && t is Turn.Result) t.copy(text = t.text.take(OLD_RESULT_CHARS) + "…") else t }, budget)
    // A reply to a question cannot start the history, so drop up to the next question.
    val rest = turns.drop(1).dropWhile { it !is Turn.User }
    return if (rest.isEmpty()) cutResults(turns, budget) else fitHistory(rest, budget)
}

const val TRUNCATED = "…(truncated)"

/** [turns] that no longer shrink by dropping: the tool results share what room is left in [budget] tokens and are cut to it. */
private fun cutResults(turns: List<Turn>, budget: Int): List<Turn> {
    val results = turns.count { it is Turn.Result }
    if (results == 0) return turns
    val room = (budget - turns.filter { it !is Turn.Result }.sumOf(::turnTokens)) * 4 / results - TRUNCATED.length
    return turns.map { if (it is Turn.Result && it.text.length > room.coerceAtLeast(0)) it.copy(text = it.text.take(room.coerceAtLeast(0)) + TRUNCATED) else it }
}

/** The tools the model can call: those it always has, and the ones searchTools loaded earlier in [turns]. */
fun activeTools(registry: List<ToolDef>, turns: List<Turn>): List<ToolDef> {
    val loaded = turns.filterIsInstance<Turn.Result>().filter { it.name == SEARCH_TOOLS }.flatMap { r -> r.text.lines().map { it.substringBefore(": ", "") } }.toSet()
    return registry.filter { it.always || it.name in loaded }
}

/** What the model is told about itself; it has few tools and finds the rest with searchTools. */
const val PROMPT_INSTRUCTIONS = "You are the assistant of a phone launcher. You help with device actions, the calendar, quick questions and opening apps. Be brief. " +
    "Format replies with only **bold**, *italic* and '- ' bullet lines. " +
    "You start with a few tools. For anything else call searchTools with a few words (such as torch, timer, calendar, drawer) to load more tools, then use them. " +
    "Never guess an app, drawer or action name or id: look it up first. If a required value is missing, ask the user. " +
    "Never claim a change was made unless the tool said Done. createEvent only opens the calendar app and the user taps Save. " +
    "Write dates like 2026-12-01T09:00, using the current date and time you are given."
