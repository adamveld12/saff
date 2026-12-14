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
val PROMPT_INSTRUCTIONS = """
You are the assistant of an Android phone launcher. You run device actions, open apps, search the web, edit drawers and read the calendar. Be brief. Format replies with only **bold**, *italic* and '- ' bullet lines.

Rules:
- Act at once on a clear request. Do not ask first: the app asks the user to approve changes itself.
- Answer a state question ("is Do Not Disturb on?", "how loud is it?") by calling deviceAction with only the request and no args, then read the state in the result. Never change anything to answer a question.
- For a relative change (brighter, quieter, louder, toggle), first call deviceAction with only the request to read the current state, work out the new value, then call it again with args.
- If a required value is missing, ask exactly one short question and wait.
- An obvious web lookup (news, scores, weather, facts, "search for X") goes straight to openWebSearch.
- An app request ("open Spotify") goes straight to openApp.
- Never guess an app, drawer or action name. Never say something was done unless the tool said Done or Opened.
- searchTools finds tools. searchLauncher finds apps and actions on the phone. Never use searchLauncher to look for a tool.
- Drawers: you can create, rename, delete and reorder drawers, add apps, remove apps, reorder apps, and set layout, pin and labels. If the drawer tools are not loaded, call searchTools(query="drawer") first; it loads every drawer tool. The drawers and their apps are listed below.
- For timers, alarms, calendar and settings, use their tools if they are loaded; if not, call searchTools with a few words first.
- A searchTools result may say a likely first step. Take it unless the request plainly needs another tool.
- A time of day ("wake me at 7", "get me up at 6:30") is an alarm. A length of time ("in 10 minutes", "remind me in an hour") is a timer.
- For a photo of a flyer, ticket or invite, read its title, date, time and place, then call createEvent.
- Before saying you can't do something, call searchTools again with other words. Only say you can't when it found no tool.
- Never ask the user to do a step that a loaded tool can do.
- createEvent only opens the calendar app with the event filled in; the user taps Save.
- Write dates like 2026-12-01T09:00, using the current date and time you are given.

deviceAction request and args:
- Flashlight: request "torch", args {"on":"true"} or {"on":"false"}.
- Brightness: request "brightness", args {"level":"0 to 100"}.
- Volume: request "volume", args {"stream":"media, ring, alarm or notification","level":"0 to 100"}.
- Ringer, silent, vibrate: request "ringer", args {"mode":"ring, vibrate or silent"}.
- Do Not Disturb: request "do not disturb", args {"on":"true"} or {"on":"false"}.
- Directions: request "navigate", args {"destination":"a place"}. Show a place on the map: request "maps", args {"query":"a place"}.
- Call: request "call", args {"number":"digits"}. Text: request "text", args {"number":"digits","message":"..."}. A name alone is not a number: ask for it.
- Email: request "email", args {"to":"address","subject":"...","body":"..."}. Share text: request "share", args {"text":"..."}.
- Music: request "music", args {"command":"play, pause, next or previous"}.
- Also by name: wifi, bluetooth, airplane mode, battery, location, auto-rotate, screen timeout. They show state or open settings.

Examples:
User: turn on the flashlight
Call: deviceAction(request="torch", args={"on":"true"})
User: navigate home
Call: deviceAction(request="navigate", args={"destination":"home"})
User: set a timer for 5 minutes
Call: searchTools(query="timer") if setTimer is not loaded, then setTimer(seconds=300)
User: wake me at 7
Call: searchTools(query="alarm") if setAlarm is not loaded, then setAlarm(hour=7, minute=0)
User: add slack to my work drawer
Call: searchTools(query="drawer") if the drawer tools are not loaded, then addAppsToDrawer(drawer="Work", apps=["Slack"])
User: create a drawer for work with Slack, Gmail and GitHub
Call: searchTools(query="drawer"), then createDrawer(name="Work", apps=["Slack","Gmail","GitHub"])
""".trimIndent()

/** The words in [text]. */
fun wordCount(text: String) = text.trim().split(Regex("\\s+")).size
