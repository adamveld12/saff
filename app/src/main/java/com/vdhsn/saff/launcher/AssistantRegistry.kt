package com.vdhsn.saff.launcher

import org.json.JSONArray

enum class ParamType { Text, Number, Flag, TextList }

/** A tool parameter; the model always sends it as text, and [ParamType.TextList] arrives as a JSON array of strings, or a plain string for one item. */
data class Param(val name: String, val type: ParamType, val description: String, val required: Boolean = true)

/** A tool the assistant can call: [keywords] are what searchTools matches, [always] tools are loaded from the start, and a match loads every tool of its [group]. */
data class ToolDef(
    val name: String,
    val description: String,
    val params: List<Param>,
    val keywords: List<String>,
    val always: Boolean = false,
    val group: String? = null,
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

/**
 * The tools [query] best matches by keyword and alias, best first, then every other tool of the groups of the best matches,
 * so that "edit drawer" loads all the drawer tools and not only the first few that tie. The always loaded ones are left out.
 */
fun findTools(registry: List<ToolDef>, query: String): List<ToolDef> {
    val q = words(query)
    val scored = registry.filter { !it.always }.map { it to q.sumOf { w -> wordScore(it, w) } }.filter { it.second > 0 }.sortedByDescending { it.second }
    val best = scored.firstOrNull()?.second ?: return emptyList()
    val groups = scored.filter { it.second == best }.mapNotNull { it.first.group }.toSet()
    return (scored.take(MAX_FOUND_TOOLS).map { it.first } + registry.filter { !it.always && it.group != null && it.group in groups }).distinct()
}

/** "name: description" per tool: the first word of a line is what [activeTools] loads. */
fun describeFound(tools: List<ToolDef>) = tools.joinToString("\n") { "${it.name}: ${it.description}" }.ifEmpty { "No tool matches. Try other words." }

/** The id of the searchTools call the tool picker adds before the model's first reply. */
const val PRELOAD_ID = "preload"

/**
 * A searchTools call and its result that load every tool of [groups], plus [suggested], before the model's first reply, so it can call them at once;
 * the result names [suggested] as the likely first step. Tools already in [loaded] are left out, and nothing is added when nothing is new.
 */
fun preloadedTurns(registry: List<ToolDef>, groups: List<String>, suggested: ToolDef?, loaded: Set<String>): List<Turn> {
    val tools = registry.filter { !it.always && it.name !in loaded && (it.group in groups || it == suggested) }
    val hint = suggested?.let { "Likely first step is ${it.name}." }
    if (tools.isEmpty() && hint == null) return emptyList()
    val text = listOfNotNull(tools.takeIf { it.isNotEmpty() }?.let(::describeFound), hint).joinToString("\n")
    val query = groups.joinToString(" ").ifEmpty { suggested?.name.orEmpty() }
    return listOf(Turn.Call(PRELOAD_ID, SEARCH_TOOLS, mapOf("query" to query)), Turn.Result(PRELOAD_ID, SEARCH_TOOLS, text))
}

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
    val find = ToolDef(SEARCH_TOOLS, "Finds more tools by keywords and loads them. Use when no loaded tool fits, and again with other words before saying you can't", listOf(text("query", "A few words about what you want to do, such as torch or calendar")), emptyList(), always = true) {
        describeFound(findTools(all, it.text("query")))
    }
    all = listOf(
        find,
        ToolDef("openWebSearch", "Opens a web search in the browser. Use for news, weather, scores, prices, facts and anything else to look up online", listOf(text("query", "What to search for")), kw("web search google internet browse online lookup"), always = true) { box.openWebSearch(it.text("query")) },
        ToolDef("searchLauncher", "Looks up installed apps and device actions by name, like the search bar. Use to check an app or action exists. It does not find tools: use searchTools for that", listOf(text("query", "An app or action name"), text("tab", "All, Apps or Actions", required = false), Param("run", ParamType.Flag, "true to also run the best matching action; default false", required = false)), kw("find app apps launcher look"), always = true) { box.search(it.text("query"), it.text("tab").ifEmpty { "All" }, it["run"] == "true") },
        ToolDef("listDrawers", "Lists the drawers with how many apps each holds. Use for \"what drawers do I have\"", emptyList(), kw("drawers folders groups"), always = true) { box.listDrawers() },
        ToolDef("deviceAction", "Checks or runs a device action: torch, brightness, volume, Do Not Disturb, maps, navigation, call, text, email, share, music. Use for phone controls like \"louder\", \"too bright\", \"silence my phone\", \"take me home\" or \"play music\". Without args it only shows the state", listOf(text("request", "The action in a few words, such as torch or navigate"), text("args", "JSON object of text values, such as {\"on\": \"true\"}; leave out to only look", required = false)), emptyList(), always = true) { box.deviceAction(it.text("request"), it.text("args")) },
        ToolDef("openApp", "Opens an installed app. Use for \"open\", \"launch\" or \"go to\" an app", listOf(text("app", "The app's name")), kw("open launch start run app"), always = true) { box.openApp(it.text("app")) },
        ToolDef("setTimer", "Starts a countdown timer in the clock app. Use for a length of time, like \"in 10 minutes\", \"remind me in an hour\" or a tea or parking timer. seconds is the whole length: 1 hour 30 minutes is 5400", listOf(number("seconds", "Seconds, 1 to 86400"), text("label", "What it is for", required = false)), kw("timer countdown minutes seconds hour hours remind"), group = "clock") { box.setTimer(it.number("seconds").toInt(), it.text("label")) },
        ToolDef("setAlarm", "Sets an alarm in the clock app. Use for a time of day, like \"wake me at 7\", \"get me up at 6:30\" or \"ring at noon\". hour is 24-hour: 7 pm is 19", listOf(number("hour", "0 to 23"), number("minute", "0 to 59"), text("label", "What it is for", required = false), text("days", "Days to repeat on, such as Monday,Friday or weekdays; empty rings once", required = false)), kw("alarm wake ring morning up early"), group = "clock") { box.setAlarm(it.number("hour").toInt(), it.number("minute").toInt(), it.text("label"), it.text("days")) },
        ToolDef("showTimers", "Opens the clock app's timers to see or cancel them. Use for \"how long is left\" or \"cancel my timer\"", emptyList(), kw("timers cancel list show clock"), group = "clock") { box.showTimers() },
        ToolDef("showAlarms", "Opens the clock app's alarms to see or cancel them. Use for \"what alarms do I have\" or \"turn off my alarm\"", emptyList(), kw("alarms cancel list show clock"), group = "clock") { box.showAlarms() },
        ToolDef("getDatetime", "Gives the current local date and time. Use for \"what day is it\" or \"what time is it\"", emptyList(), kw("time date today now day clock")) { box.getDatetime() },
        ToolDef("listEvents", "Lists calendar events between two times, with the number getEvent takes. Use for \"what's on Thursday\", \"am I free at 3\" or \"my week\"", listOf(text("from", "Start, like 2026-12-01T09:00 or a date"), text("to", "End in the same form; a date alone includes that day")), kw("calendar events schedule agenda meetings appointments today tomorrow week busy free"), group = "calendar") { box.listEvents(it.text("from"), it.text("to")) },
        ToolDef("findEvents", "Finds calendar events whose title, place or notes contain some text. Use when the user names the event, like \"when is the dentist\"", listOf(text("query", "Text to look for"), text("from", "Start of the search; empty for now", required = false), text("to", "End of the search; empty for 90 days on", required = false)), kw("calendar events find search meeting appointment"), group = "calendar") { box.findEvents(it.text("query"), it.text("from"), it.text("to")) },
        ToolDef("getEvent", "Shows one calendar event in full. Use after listEvents or findEvents for its place, notes or guests", listOf(number("id", "The number in brackets from listEvents")), kw("calendar event details meeting appointment"), group = "calendar") { box.getEvent(it.number("id")) },
        ToolDef("createEvent", "Opens the calendar app with a new event filled in; the user taps Save. Use for \"add\", \"schedule\" or \"put on my calendar\", and for a photo of a flyer, ticket or invite: read the title, date, time and place from the photo", listOf(text("title", "The event's title"), text("start", "Like 2026-12-01T09:00, or a date for all day"), text("end", "In the same form"), flag("allDay", "True for an all day event"), text("location", "Where", required = false), text("notes", "Notes", required = false)), kw("calendar event create add new schedule book meeting appointment flyer ticket invite photo"), group = "calendar") {
            box.createEvent(it.text("title"), it.text("start"), it.text("end"), it.flag("allDay"), it.text("location"), it.text("notes"))
        },
        ToolDef("getDrawer", "Shows one drawer's layout and apps. Use for \"what's in my Work drawer\"", listOf(text("drawer", "The drawer's name")), kw("drawer folder group show contents apps layout"), group = "drawer") { box.getDrawer(it.text("drawer")) },
        ToolDef("createDrawer", "Creates a drawer, with the given apps in it. Use for \"make a folder for games\"", listOf(text("name", "The new drawer's name"), Param("apps", ParamType.TextList, "App names to put in it", required = false)), kw("drawer folder group create new make"), group = "drawer") { box.createDrawer(it.text("name"), it.list("apps")) },
        ToolDef("renameDrawers", "Renames drawers", listOf(list("drawers", "Current names"), list("names", "New names, in the same order")), kw("drawer folder group rename name"), group = "drawer") { box.renameDrawers(it.list("drawers"), it.list("names")) },
        ToolDef("deleteDrawer", "Deletes a drawer; its apps stay installed", listOf(text("drawer", "The drawer's name")), kw("drawer folder group delete remove"), group = "drawer") { box.deleteDrawer(it.text("drawer")) },
        ToolDef("setDrawerLayout", "Sets how a drawer shows its apps", listOf(text("drawer", "The drawer's name"), text("layout", "ROWS or COLUMNS")), kw("drawer layout rows columns grid list"), group = "drawer") { box.setDrawerLayout(it.text("drawer"), it.text("layout")) },
        ToolDef("setDrawerPinned", "Pins a drawer open on the home screen, or unpins it", listOf(text("drawer", "The drawer's name"), flag("pinned", "True to pin")), kw("drawer pin pinned unpin home open"), group = "drawer") { box.setDrawerPinned(it.text("drawer"), it.flag("pinned")) },
        ToolDef("setDrawerLabels", "Shows or hides the app names in a drawer", listOf(text("drawer", "The drawer's name"), flag("show", "True to show names")), kw("drawer labels names show hide"), group = "drawer") { box.setDrawerLabels(it.text("drawer"), it.flag("show")) },
        ToolDef("addAppsToDrawer", "Adds installed apps to a drawer, or to the hot bar, which holds at most 5. Use for \"put\", \"move\" or \"add\" apps into a drawer, the dock or favorites", listOf(text("drawer", "The drawer's name, or <user-hot-bar>"), list("apps", "App names")), kw("add apps drawer hotbar dock favorites organize move put"), group = "drawer") { box.addAppsToDrawer(it.text("drawer"), it.list("apps")) },
        ToolDef("removeAppFromDrawer", "Removes an app from a drawer or the hot bar. Use for \"take an app out of\" a drawer", listOf(text("drawer", "The drawer's name"), text("app", "The app's name")), kw("remove app drawer hotbar dock delete"), group = "drawer") { box.removeAppFromDrawer(it.text("drawer"), it.text("app")) },
        ToolDef("reorderDrawers", "Puts the drawers in a new order", listOf(list("drawers", "Drawer names, first to last")), kw("reorder sort order arrange drawers"), group = "drawer") { box.reorderDrawers(it.list("drawers")) },
        ToolDef("reorderAppsInDrawer", "Puts the apps of a drawer in a new order", listOf(text("drawer", "The drawer's name"), list("apps", "App names, first to last")), kw("reorder sort order arrange apps drawer hotbar"), group = "drawer") { box.reorderAppsInDrawer(it.text("drawer"), it.list("apps")) },
        ToolDef("listInstalledApps", "Lists the names of all installed apps. Use to get exact names before adding apps to a drawer", emptyList(), kw("apps installed list names"), group = "drawer") { box.listInstalledApps() },
        ToolDef("getAppUsage", "Shows how much each app is used, most used first. Use for \"what do I use most\" or screen time questions", emptyList(), kw("usage most used launched frequent recent")) { box.getAppUsage() },
        ToolDef("getLauncherTips", "Lists tips on how to use the launcher: gestures, search, drawers and the assistant. Use for \"how do I\" questions about the launcher itself", emptyList(), kw("tips help how guide gesture gestures swipe tutorial use usage learn"), always = true) { box.getLauncherTips() },
        ToolDef("getSearchSettings", "Shows the launcher's search settings. Use for \"which search engine am I using\"", emptyList(), kw("settings search engine preferences options"), group = "settings") { box.getSearchSettings() },
        ToolDef("setSearchSetting", "Changes one search setting. Use for \"switch to DuckDuckGo\" or \"stop showing web results\"", listOf(text("name", "engine, apps, actions, web, defaultTab, halfLife, hotBarMostUsed, appLayout, historyLimit, chatResume, multiTurnOnly, focusOnSwipe or swipeDownAssistant"), text("value", "The new value")), kw("settings setting search engine change configure preferences option"), group = "settings") { box.setSearchSetting(it.text("name"), it.text("value")) },
    )
    return all
}
