package com.vdhsn.saff.launcher

import java.net.URLEncoder

/** Keep the setSearchSetting KDoc in AssistantTools in step with these. */
enum class SearchTab { All, Apps, Actions, Assistant, History }

/** The tabs to show; the assistant's and its history's only when it is [assistantAvailable], and the history's not when [limit] keeps none. */
fun visibleTabs(assistantAvailable: Boolean, limit: HistoryLimit = HistoryLimit.Hundred) =
    SearchTab.entries.filter { (it != SearchTab.Assistant && it != SearchTab.History) || assistantAvailable }.filter { it != SearchTab.History || limit != HistoryLimit.None }

/** The tabs search can open on: the visible ones but the history. */
fun defaultTabs(assistantAvailable: Boolean) = visibleTabs(assistantAvailable) - SearchTab.History

enum class ActionKind { Toggle, Slider, Open }


/** A device action: [fallbacks] and [panel] are Settings intent actions; [panel] is preferred from API 29, then [fallbacks] from specific to broad. */
data class SearchAction(
    val id: String,
    val label: String,
    val keywords: List<String>,
    val kind: ActionKind,
    val permission: ActionPermission?,
    val fallbacks: List<String>,
    val panel: String? = null,
)

/** Web search engines; [url] holds %s where the query goes. Keep the setSearchSetting KDoc in AssistantTools in step with these (Custom excluded). */
enum class WebEngine(val label: String, val url: String) {
    Google("Google", "https://www.google.com/search?q=%s"),
    DuckDuckGo("DuckDuckGo", "https://duckduckgo.com/?q=%s"),
    Bing("Bing", "https://www.bing.com/search?q=%s"),
    Brave("Brave", "https://search.brave.com/search?q=%s"),
    Perplexity("Perplexity", "https://www.perplexity.ai/search?q=%s"),
    Custom("Custom", ""),
}

/** Which assistant tools ask first: every change, only destructive ones, or none. */
enum class AssistantApproval(val label: String) { All("Ask before every change"), Destructive("Ask before deleting or renaming"), Never("Never ask (YOLO)") }

/** When opening search starts a new chat instead of resuming the last one: [timeoutMillis] after its last message; Never always does. */
enum class ChatResume(val label: String, val timeoutMillis: Long?) {
    Always("Always", null), After30s("New chat after 30s", 30_000), After1m("New chat after 1 min", 60_000), After5m("New chat after 5 min", 300_000), Never("New chat always", null)
}

/** How many saved chats to keep; [max] null keeps all. */
enum class HistoryLimit(val label: String, val max: Int?) { None("0", 0), Thirty("30", 30), Hundred("100", 100), All("All", null) }

/** The newest [limit] of [chats], which are newest first. */
fun visibleHistory(chats: List<ChatSummary>, limit: HistoryLimit) = limit.max?.let { chats.take(it) } ?: chats

/** What the user chose on the Search settings page. */
data class SearchSettings(
    val engine: WebEngine = WebEngine.Google,
    val customUrl: String = "",
    val apps: Boolean = true,
    val actions: Boolean = true,
    val web: Boolean = true,
    val defaultTab: SearchTab = SearchTab.All,
    /** Remember launched apps for suggestions and ranking. */
    val recents: Boolean = true,
    /** Columns: app results in a grid; Rows: one app per row. */
    val appLayout: DrawerLayout = DrawerLayout.COLUMNS,
    /** Which assistant tools ask the user first. */
    val assistantApproval: AssistantApproval = AssistantApproval.Destructive,
    /** The user's own instructions for the assistant, added to its system prompt. */
    val assistantPrompt: String = "",
    /** Shows diagnostics, such as why the assistant is unavailable. */
    val devMode: Boolean = false,
    /** Which on-device model the assistant runs on. */
    val modelStage: ModelStage = ModelStage.Stable,
    val modelSpeed: ModelSpeed = ModelSpeed.Fast,
    /** How many saved chats to keep. */
    val historyLimit: HistoryLimit = HistoryLimit.Hundred,
    /** Saves only chats with at least two questions. */
    val multiTurnOnly: Boolean = false,
    /** Whether opening search resumes the last chat. */
    val chatResume: ChatResume = ChatResume.Always,
    /** The apps on home's hot bar, in order; at most [HOT_BAR_MAX]. */
    val hotBar: List<AppId> = emptyList(),
    /** Shows the hot bar's "+" and, while empty, its hint. */
    val hotBarAdd: Boolean = true,
    /** Focus the text field and show the keyboard when search is opened by a swipe, as a tap on the bar does. */
    val focusOnSwipe: Boolean = true,
)

/** AICore's model tracks: Stable ships with the phone; Preview needs the AICore Developer Preview. */
enum class ModelStage { Stable, Preview }
enum class ModelSpeed { Fast, Full }

/** The engine's URL with %s for the query; null when web results are off or a custom URL lacks %s. */
fun webTemplate(settings: SearchSettings) = (if (settings.engine == WebEngine.Custom) settings.customUrl else settings.engine.url).takeIf { settings.web && "%s" in it }

/** The web search for [query]; null when it is blank or [webTemplate] is null. */
fun webSearchUrl(settings: SearchSettings, query: String) =
    query.trim().takeIf { it.isNotEmpty() }?.let { q -> webTemplate(settings)?.replace("%s", URLEncoder.encode(q, "UTF-8")) }

/** How often an app was launched and when last (epoch ms). */
data class Launch(val count: Int, val at: Long)

sealed interface SearchResult {
    data class App(val app: AppEntry) : SearchResult
    data class Action(val action: SearchAction) : SearchResult
    data class Web(val query: String) : SearchResult
    data class Assistant(val query: String) : SearchResult
}

private val nonWord = Regex("[^\\p{L}\\p{N}]+")

/** 0 exact, 1 prefix, 2 word start, 3 substring; null when [needle] is not in [text]. */
private fun matchRank(text: String, needle: String): Int? = foldedRank(fold(text), needle)

/** [matchRank] for text that is already folded. */
private fun foldedRank(folded: String, needle: String): Int? {
    return when {
        folded == needle -> 0
        folded.startsWith(needle) -> 1
        folded.split(nonWord).any { it.startsWith(needle) } -> 2
        needle in folded -> 3
        else -> null
    }
}

private const val SUGGESTIONS = 4

/** A match: lower [rank] is better; among equals the more recently launched app comes first. */
private data class Hit(val rank: Int, val launchedAt: Long, val result: SearchResult)

private val byRelevance = compareBy<Hit>({ it.rank }, { -it.launchedAt })

/** Most launched first, then most recently launched; the sort is stable, so ties keep the A–Z order of [apps]. */
private fun byLaunches(launched: Map<AppId, Launch>) = compareByDescending<AppEntry> { launched[it.id]?.count ?: 0 }.thenByDescending { launched[it.id]?.at ?: 0L }

/**
 * Results for [query] on [tab]: one list by match quality then recency; All ends with the web row, then the ask-the-assistant row when [assistantAvailable].
 * Result types switched off are left out. A blank query gives on All up to 4 recent apps and 4 actions, then every other app A–Z; on Apps all apps by launch count; on Actions all actions.
 */
fun search(query: String, tab: SearchTab, apps: List<AppEntry>, actions: List<SearchAction>, recents: Map<AppId, Launch>, settings: SearchSettings, assistantAvailable: Boolean = false): List<SearchResult> {
    val needle = fold(query.trim())
    val showApps = tab != SearchTab.Actions && settings.apps
    val showActions = tab != SearchTab.Apps && settings.actions
    val launched = if (settings.recents) recents else emptyMap()
    if (needle.isEmpty()) {
        if (tab == SearchTab.Apps) return if (showApps) apps.sortedWith(byLaunches(launched)).map { SearchResult.App(it) } else emptyList()
        if (tab == SearchTab.Actions) return if (showActions) actions.map { SearchResult.Action(it) } else emptyList()
        val byId = apps.associateBy { it.id }
        val recentApps = launched.entries.sortedByDescending { it.value.at }.asSequence().mapNotNull { (id, _) -> byId[id] }.take(SUGGESTIONS).toList()
        val recentIds = recentApps.mapTo(HashSet()) { it.id }
        val rest = apps.filter { it.id !in recentIds }
        return (if (showApps) recentApps.map { SearchResult.App(it) } else emptyList()) +
            (if (showActions) actions.take(SUGGESTIONS).map { SearchResult.Action(it) } else emptyList()) +
            (if (showApps) rest.map { SearchResult.App(it) } else emptyList())
    }
    // Apps that matched only by package name rank after every label match.
    val appHits = if (!showApps) emptyList() else filterApps(apps, query).map { Hit(foldedRank(it.folded, needle) ?: 4, launched[it.id]?.at ?: 0L, SearchResult.App(it)) }
    val actionHits = if (!showActions) emptyList() else actions.mapNotNull { action ->
        (listOf(action.label) + action.keywords).mapNotNull { matchRank(it, needle) }.minOrNull()?.let { Hit(it, 0L, SearchResult.Action(action)) }
    }
    val web = if (tab == SearchTab.All && webTemplate(settings) != null) listOf(SearchResult.Web(query.trim())) else emptyList()
    val assistant = if (tab == SearchTab.All && assistantAvailable) listOf(SearchResult.Assistant(query.trim())) else emptyList()
    return (appHits + actionHits).sortedWith(byRelevance).map { it.result } + web + assistant
}

/**
 * Column layout order for [results]: a first row of at most [cols] apps (on All only; with a blank query just the leading recent apps), then the actions, the other apps, the web row and the assistant row.
 * Apps and Actions tabs keep their order, so apps there all fall in the grid below.
 */
fun columnsOrder(results: List<SearchResult>, tab: SearchTab, cols: Int, blank: Boolean): List<SearchResult> {
    val apps = results.filterIsInstance<SearchResult.App>()
    val head = if (tab != SearchTab.All) 0 else if (blank) results.takeWhile { it is SearchResult.App }.size.coerceAtMost(cols) else cols
    return apps.take(head) + results.filterIsInstance<SearchResult.Action>() + apps.drop(head) + results.filterIsInstance<SearchResult.Web>() + results.filterIsInstance<SearchResult.Assistant>()
}
