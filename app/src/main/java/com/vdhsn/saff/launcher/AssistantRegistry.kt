package com.vdhsn.saff.launcher

import org.json.JSONArray

enum class ParamType { Text, Number, Flag, TextList }

/** A tool parameter; the model always sends it as text, and [ParamType.TextList] arrives as a JSON array of strings, or a plain string for one item. */
data class Param(val name: String, val type: ParamType, val description: String, val required: Boolean = true)

/** A tool the assistant can call: [keywords] are what searchTools matches, [always] tools are loaded from the start. */
data class ToolDef(
    val name: String,
    val description: String,
    val params: List<Param>,
    val keywords: List<String>,
    val always: Boolean = false,
    val run: suspend (Map<String, String>) -> String,
)

const val SEARCH_TOOLS = "searchTools"
const val MAX_FOUND_TOOLS = 4

private fun words(text: String) = text.lowercase().split(Regex("[^a-z0-9]+")).filter { it.length > 1 }

private fun wordScore(tool: ToolDef, word: String) = when {
    word in tool.keywords -> 3
    word.length > 2 && tool.keywords.any { it.length > 2 && (it.startsWith(word) || word.startsWith(it)) } || word in words(humanTool(tool.name)) -> 2
    word in words(tool.description) -> 1
    else -> 0
}

/** The tools [query] best matches by keyword and alias, best first; the always loaded ones are left out. */
fun findTools(registry: List<ToolDef>, query: String) = words(query).let { q ->
    registry.filter { !it.always }.map { it to q.sumOf { w -> wordScore(it, w) } }.filter { it.second > 0 }.sortedByDescending { it.second }.take(MAX_FOUND_TOOLS).map { it.first }
}

/** "name: description" per tool: the first word of a line is what [activeTools] loads. */
fun describeFound(tools: List<ToolDef>) = tools.joinToString("\n") { "${it.name}: ${it.description}" }.ifEmpty { "No tool matches. Try other words." }

/** What is wrong with [args] for [tool], in words; null when it can run. */
fun argError(tool: ToolDef, args: Map<String, String>) = tool.params.mapNotNull { p ->
    val v = args[p.name]
    when {
        v.isNullOrBlank() -> if (p.required) "${p.name} is required" else null
        p.type == ParamType.Number && v.toLongOrNull() == null -> "${p.name} must be a number"
        p.type == ParamType.Flag && v.toBooleanStrictOrNull() == null -> "${p.name} must be true or false"
        else -> null
    }
}.joinToString().ifEmpty { null }

private fun Map<String, String>.text(key: String) = this[key].orEmpty()
private fun Map<String, String>.number(key: String) = this[key]?.toLongOrNull() ?: 0L
private fun Map<String, String>.flag(key: String) = this[key].toBoolean()
private fun Map<String, String>.list(key: String) = text(key).trim().let { v ->
    (if (v.startsWith("[")) JSONArray(v).let { a -> List(a.length()) { a.getString(it) } } else listOf(v)).map { it.trim() }.filter { it.isNotEmpty() }
}

private fun text(name: String, description: String, required: Boolean = true) = Param(name, ParamType.Text, description, required)
private fun number(name: String, description: String) = Param(name, ParamType.Number, description)
private fun flag(name: String, description: String) = Param(name, ParamType.Flag, description)
private fun list(name: String, description: String) = Param(name, ParamType.TextList, description)

private fun kw(words: String) = words.split(" ")

/** Every tool of [box], plus searchTools, which loads others by keyword. Handlers run the same code the app functions do, so approvals apply as before. */
fun toolRegistry(box: AssistantToolbox): List<ToolDef> {
    lateinit var all: List<ToolDef>
    val find = ToolDef(SEARCH_TOOLS, "Finds more tools by keywords and loads them", listOf(text("query", "A few words about what you want to do, such as torch or calendar")), emptyList(), always = true) {
        describeFound(findTools(all, it.text("query")))
    }
    all = listOf(
        find,
        ToolDef("openWebSearch", "Opens a web search in the browser", listOf(text("query", "What to search for")), kw("web search google internet browse online lookup"), always = true) { box.openWebSearch(it.text("query")) },
        ToolDef("search", "Looks up apps and actions in the launcher without opening anything", listOf(text("query", "Text to search for"), text("tab", "All, Apps or Actions", required = false)), kw("find app apps launcher look"), always = true) { box.search(it.text("query"), it.text("tab").ifEmpty { "All" }) },
        ToolDef("listDrawers", "Lists the drawers with how many apps each holds", emptyList(), kw("drawers folders groups"), always = true) { box.listDrawers() },
        ToolDef("openApp", "Opens an installed app", listOf(text("app", "The app's name")), kw("open launch start run app")) { box.openApp(it.text("app")) },
        ToolDef("findActions", "Finds device actions such as torch, brightness, volume, Do Not Disturb, maps, calling, texting, email, sharing and music; shows their ids and current state", listOf(text("query", "A few words, such as torch or navigate home")), kw("torch flashlight light brightness volume ringer silent vibrate dnd disturb rotate timeout wifi bluetooth battery airplane location music play pause next previous song map navigate directions route call phone dial text sms message email mail share device action state")) { box.findActions(it.text("query")) },
        ToolDef("runAction", "Runs a device action found with findActions", listOf(text("id", "The action's id from findActions"), text("args", "The action's parameters as a JSON object of text values, {} when it has none")), kw("run perform toggle turn set change torch flashlight brightness volume ringer dnd music map navigate call text email share device action")) { box.runAction(it.text("id"), it.text("args").ifEmpty { "{}" }) },
        ToolDef("setTimer", "Starts a countdown timer in the clock app", listOf(number("seconds", "Seconds, 1 to 86400"), text("label", "What it is for", required = false)), kw("timer countdown minutes seconds")) { box.setTimer(it.number("seconds").toInt(), it.text("label")) },
        ToolDef("setAlarm", "Sets an alarm in the clock app", listOf(number("hour", "0 to 23"), number("minute", "0 to 59"), text("label", "What it is for", required = false), text("days", "Days to repeat on, such as Monday,Friday or weekdays; empty rings once", required = false)), kw("alarm wake ring morning")) { box.setAlarm(it.number("hour").toInt(), it.number("minute").toInt(), it.text("label"), it.text("days")) },
        ToolDef("showTimers", "Opens the clock app's timers to see or cancel them", emptyList(), kw("timers cancel list show clock")) { box.showTimers() },
        ToolDef("showAlarms", "Opens the clock app's alarms to see or cancel them", emptyList(), kw("alarms cancel list show clock")) { box.showAlarms() },
        ToolDef("getDatetime", "Gives the current local date and time", emptyList(), kw("time date today now day clock")) { box.getDatetime() },
        ToolDef("listEvents", "Lists calendar events between two times, with the number getEvent takes", listOf(text("from", "Start, like 2026-12-01T09:00 or a date"), text("to", "End in the same form; a date alone includes that day")), kw("calendar events schedule agenda meetings appointments today tomorrow week busy free")) { box.listEvents(it.text("from"), it.text("to")) },
        ToolDef("findEvents", "Finds calendar events whose title, place or notes contain some text", listOf(text("query", "Text to look for"), text("from", "Start of the search; empty for now", required = false), text("to", "End of the search; empty for 90 days on", required = false)), kw("calendar events find search meeting appointment")) { box.findEvents(it.text("query"), it.text("from"), it.text("to")) },
        ToolDef("getEvent", "Shows one calendar event in full", listOf(number("id", "The number in brackets from listEvents")), kw("calendar event details meeting appointment")) { box.getEvent(it.number("id")) },
        ToolDef("createEvent", "Opens the calendar app with a new event filled in; the user taps Save", listOf(text("title", "The event's title"), text("start", "Like 2026-12-01T09:00, or a date for all day"), text("end", "In the same form"), flag("allDay", "True for an all day event"), text("location", "Where", required = false), text("notes", "Notes", required = false)), kw("calendar event create add new schedule book meeting appointment")) {
            box.createEvent(it.text("title"), it.text("start"), it.text("end"), it.flag("allDay"), it.text("location"), it.text("notes"))
        },
        ToolDef("getDrawer", "Shows one drawer's layout and apps", listOf(text("drawer", "The drawer's name")), kw("drawer folder group show contents apps layout")) { box.getDrawer(it.text("drawer")) },
        ToolDef("createDrawer", "Creates an empty drawer", listOf(text("name", "The new drawer's name")), kw("drawer folder group create new make")) { box.createDrawer(it.text("name")) },
        ToolDef("renameDrawers", "Renames drawers", listOf(list("drawers", "Current names"), list("names", "New names, in the same order")), kw("drawer folder group rename name")) { box.renameDrawers(it.list("drawers"), it.list("names")) },
        ToolDef("deleteDrawer", "Deletes a drawer; its apps stay installed", listOf(text("drawer", "The drawer's name")), kw("drawer folder group delete remove")) { box.deleteDrawer(it.text("drawer")) },
        ToolDef("setDrawerLayout", "Sets how a drawer shows its apps", listOf(text("drawer", "The drawer's name"), text("layout", "ROWS or COLUMNS")), kw("drawer layout rows columns grid list")) { box.setDrawerLayout(it.text("drawer"), it.text("layout")) },
        ToolDef("setDrawerPinned", "Pins a drawer open on the home screen, or unpins it", listOf(text("drawer", "The drawer's name"), flag("pinned", "True to pin")), kw("drawer pin pinned unpin home open")) { box.setDrawerPinned(it.text("drawer"), it.flag("pinned")) },
        ToolDef("setDrawerLabels", "Shows or hides the app names in a drawer", listOf(text("drawer", "The drawer's name"), flag("show", "True to show names")), kw("drawer labels names show hide")) { box.setDrawerLabels(it.text("drawer"), it.flag("show")) },
        ToolDef("addAppsToDrawer", "Adds installed apps to a drawer or the hot bar (max 5 apps)", listOf(text("drawer", "The drawer's name, or <user-hot-bar>"), list("apps", "App names")), kw("add apps drawer hotbar dock favorites organize move put")) { box.addAppsToDrawer(it.text("drawer"), it.list("apps")) },
        ToolDef("removeAppFromDrawer", "Removes an app from a drawer or the hot bar", listOf(text("drawer", "The drawer's name"), text("app", "The app's name")), kw("remove app drawer hotbar dock delete")) { box.removeAppFromDrawer(it.text("drawer"), it.text("app")) },
        ToolDef("reorderDrawers", "Puts the drawers in a new order", listOf(list("drawers", "Drawer names, first to last")), kw("reorder sort order arrange drawers")) { box.reorderDrawers(it.list("drawers")) },
        ToolDef("reorderAppsInDrawer", "Puts the apps of a drawer in a new order", listOf(text("drawer", "The drawer's name"), list("apps", "App names, first to last")), kw("reorder sort order arrange apps drawer hotbar")) { box.reorderAppsInDrawer(it.text("drawer"), it.list("apps")) },
        ToolDef("listInstalledApps", "Lists the names of all installed apps", emptyList(), kw("apps installed list names")) { box.listInstalledApps() },
        ToolDef("getAppUsage", "Shows how much each app is used, most used first", emptyList(), kw("usage most used launched frequent recent")) { box.getAppUsage() },
        ToolDef("getSearchSettings", "Shows the launcher's search settings", emptyList(), kw("settings search engine preferences options")) { box.getSearchSettings() },
        ToolDef("setSearchSetting", "Changes one search setting", listOf(text("name", "engine, apps, actions, web, defaultTab, halfLife, hotBarMostUsed, appLayout, historyLimit, chatResume, multiTurnOnly or focusOnSwipe"), text("value", "The new value")), kw("settings setting search engine change configure preferences option")) { box.setSearchSetting(it.text("name"), it.text("value")) },
    )
    return all
}
