package com.vdhsn.saff.launcher

/** A request to try on the Prompt backend, and the tool its first call should be (or several, split by |, as the tool picker can skip searchTools); [arg] is a substring (or several, split by |) one of that call's arguments should hold. */
data class EvalCase(val request: String, val tool: String, val arg: String = "")

/** How the model did on one [EvalCase]: [call] is its first tool call, null when it made none. */
data class EvalResult(val case: EvalCase, val call: Turn.Call?, val passed: Boolean)

/** What an eval run recorded: the first call per request in order, and the tokens the system prompt and tools take. */
data class EvalRun(val calls: List<Turn.Call?>, val promptTokens: Int)

/** The dev screen's eval: [results] of the last run, with the system prompt's size. */
data class EvalState(val running: Boolean = false, val results: List<EvalResult> = emptyList(), val promptWords: Int = 0, val promptTokens: Int = 0)

/** Runs the first model turn of each request without running any tool. */
interface EvalService {
    suspend fun run(requests: List<String>): EvalRun
}

val EVAL_CASES = listOf(
    EvalCase("turn on the flashlight", "deviceAction", "torch"),
    EvalCase("turn my flashlight on", "deviceAction", "torch|flashlight"),
    EvalCase("turn off the torch", "deviceAction", "torch"),
    EvalCase("make it brighter", "deviceAction", "brightness"),
    EvalCase("set the volume to 30 percent", "deviceAction", "volume"),
    EvalCase("put the phone on silent", "deviceAction", "ringer|silent"),
    EvalCase("is do not disturb on", "deviceAction", "disturb|dnd"),
    EvalCase("navigate home", "deviceAction", "navigate"),
    EvalCase("call mom", "deviceAction", "call|dial"),
    EvalCase("text mom I am late", "deviceAction", "text|sms"),
    EvalCase("pause the music", "deviceAction", "music|media"),
    EvalCase("open spotify", "openApp", "spotify"),
    EvalCase("who won the game last night", "openWebSearch", "game"),
    EvalCase("set a timer for 5 minutes", "searchTools|setTimer", "timer|300"),
    EvalCase("remind me in 10 minutes", "searchTools|setTimer", "timer|600"),
    EvalCase("wake me at 7", "searchTools|setAlarm", "alarm|7"),
    EvalCase("get me up at 6:30 tomorrow", "searchTools|setAlarm", "alarm|6"),
    EvalCase("what is on my calendar tomorrow", "searchTools|listEvents", "calendar|20"),
    EvalCase("am I free friday afternoon", "searchTools|listEvents", "calendar|20"),
    EvalCase("when is my dentist appointment", "searchTools|findEvents", "calendar|dentist"),
    EvalCase("switch my search engine to duckduckgo", "searchTools|setSearchSetting", "setting|engine"),
    EvalCase("create a drawer called Work", "searchTools|createDrawer", "drawer|work"),
    EvalCase("add slack to my work drawer", "searchTools|addAppsToDrawer", "drawer|work"),
    EvalCase("create a drawer for work with slack, gmail and github", "searchTools|createDrawer", "drawer|work"),
)

/** Each case with the call recorded for it, passed when the call is the expected tool and one of its arguments holds the expected text. */
fun scoreEval(cases: List<EvalCase>, calls: List<Turn.Call?>) = cases.zip(calls) { case, call ->
    EvalResult(case, call, call != null && call.name in case.tool.split("|") && call.args.values.any { v -> case.arg.split("|").any { v.contains(it, ignoreCase = true) } })
}

/** A call as one line: its name and arguments. */
fun describeCall(call: Turn.Call?) = call?.let { "${it.name}(${it.args.entries.joinToString { (k, v) -> "$k=$v" }})" } ?: "no tool call"
