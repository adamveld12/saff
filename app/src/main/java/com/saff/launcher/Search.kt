package com.saff.launcher

import java.net.URLEncoder

enum class SearchTab { All, Apps, Actions }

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

/** Web search engines; [url] holds %s where the query goes. */
enum class WebEngine(val label: String, val url: String) {
    Google("Google", "https://www.google.com/search?q=%s"),
    DuckDuckGo("DuckDuckGo", "https://duckduckgo.com/?q=%s"),
    Bing("Bing", "https://www.bing.com/search?q=%s"),
    Brave("Brave", "https://search.brave.com/search?q=%s"),
    Startpage("Startpage", "https://www.startpage.com/do/search?q=%s"),
    Ecosia("Ecosia", "https://www.ecosia.org/search?q=%s"),
    Custom("Custom", ""),
}

/** What the user chose on the Search settings page. */
data class SearchSettings(
    val engine: WebEngine = WebEngine.Google,
    val customUrl: String = "",
    val apps: Boolean = true,
    val actions: Boolean = true,
    val web: Boolean = true,
    /** Apps, then actions, then the web row; otherwise one list by relevance. */
    val grouped: Boolean = false,
    val defaultTab: SearchTab = SearchTab.All,
)

/** The engine's URL with %s for the query; null when web results are off or a custom URL lacks %s. */
fun webTemplate(settings: SearchSettings) = (if (settings.engine == WebEngine.Custom) settings.customUrl else settings.engine.url).takeIf { settings.web && "%s" in it }

/** The web search for [query]; null when it is blank or [webTemplate] is null. */
fun webSearchUrl(settings: SearchSettings, query: String) =
    query.trim().takeIf { it.isNotEmpty() }?.let { q -> webTemplate(settings)?.replace("%s", URLEncoder.encode(q, "UTF-8")) }

sealed interface SearchResult {
    data class App(val app: AppEntry) : SearchResult
    data class Action(val action: SearchAction) : SearchResult
    data class Web(val query: String) : SearchResult
}

private val nonWord = Regex("[^\\p{L}\\p{N}]+")

/** 0 exact, 1 prefix, 2 word start, 3 substring; null when [needle] is not in [text]. */
private fun matchRank(text: String, needle: String): Int? {
    val folded = fold(text)
    return when {
        folded == needle -> 0
        folded.startsWith(needle) -> 1
        folded.split(nonWord).any { it.startsWith(needle) } -> 2
        needle in folded -> 3
        else -> null
    }
}

/** Results for [query] on [tab]: one list by match quality, or apps then actions when [SearchSettings.grouped]; All ends with the web row. Result types switched off are left out. Empty for a blank query. */
fun search(query: String, tab: SearchTab, apps: List<AppEntry>, actions: List<SearchAction>, settings: SearchSettings): List<SearchResult> {
    val needle = fold(query.trim())
    if (needle.isEmpty()) return emptyList()
    // Apps that matched only by package name rank after every label match.
    val appHits = if (tab == SearchTab.Actions || !settings.apps) emptyList() else filterApps(apps, query).map { (matchRank(it.label, needle) ?: 4) to SearchResult.App(it) }
    val actionHits = if (tab == SearchTab.Apps || !settings.actions) emptyList() else actions.mapNotNull { action ->
        (listOf(action.label) + action.keywords).mapNotNull { matchRank(it, needle) }.minOrNull()?.let { it to SearchResult.Action(action) }
    }
    val web = if (tab == SearchTab.All && webTemplate(settings) != null) listOf(SearchResult.Web(query.trim())) else emptyList()
    return (if (settings.grouped) appHits.sortedBy { it.first } + actionHits.sortedBy { it.first } else (appHits + actionHits).sortedBy { it.first }).map { it.second } + web
}
