package com.saff.launcher

enum class SearchTab { All, Apps, Actions }

enum class ActionKind { Toggle, Slider, Open }

enum class ActionPermission { WriteSettings, NotificationPolicy }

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

sealed interface SearchResult {
    data class App(val app: AppEntry) : SearchResult
    data class Action(val action: SearchAction) : SearchResult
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

/** Results for [query] on [tab]: one list by match quality, or apps then actions when [grouped]. Empty for a blank query. */
fun search(query: String, tab: SearchTab, apps: List<AppEntry>, actions: List<SearchAction>, grouped: Boolean = false): List<SearchResult> {
    val needle = fold(query.trim())
    if (needle.isEmpty()) return emptyList()
    // Apps that matched only by package name rank after every label match.
    val appHits = if (tab == SearchTab.Actions) emptyList() else filterApps(apps, query).map { (matchRank(it.label, needle) ?: 4) to SearchResult.App(it) }
    val actionHits = if (tab == SearchTab.Apps) emptyList() else actions.mapNotNull { action ->
        (listOf(action.label) + action.keywords).mapNotNull { matchRank(it, needle) }.minOrNull()?.let { it to SearchResult.Action(action) }
    }
    return (if (grouped) appHits.sortedBy { it.first } + actionHits.sortedBy { it.first } else (appHits + actionHits).sortedBy { it.first }).map { it.second }
}
