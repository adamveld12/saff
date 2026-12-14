package com.vdhsn.saff.launcher

import android.content.ComponentName
import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlin.math.roundToInt

interface SearchSettingsService {
    /** The stored settings; defaults for anything missing. */
    fun settings(): SearchSettings
    fun save(settings: SearchSettings)
    /** Stores only that the first-run walkthrough was finished, leaving every other setting as stored. */
    fun markWalkthroughSeen()
    /** Emits the stored settings whenever something else changes them. */
    fun changes(): Flow<SearchSettings>
    /** Each app's latest launch times, oldest first. */
    fun recents(): Map<AppId, List<Long>>
    /** Emits the stored [recents] whenever they change, whoever changed them. */
    fun recentsChanges(): Flow<Map<AppId, List<Long>>>
    /** Counts [id] as launched at [now]. */
    fun recordLaunch(id: AppId, now: Long)
    fun clearRecents()
}

class PrefsSearchSettingsService(context: Context) : SearchSettingsService {
    private val prefs = context.getSharedPreferences("search_settings", Context.MODE_PRIVATE)

    override fun settings() = SearchSettings(
        prefs.enum("engine", WebEngine.Google), prefs.getString("custom_url", "").orEmpty(),
        prefs.getBoolean("apps", true), prefs.getBoolean("actions", true), prefs.getBoolean("web", true),
        prefs.enum("default_tab", SearchTab.All).takeUnless { prefs.getString("default_tab", null) == "History" } ?: SearchTab.Assistant, prefs.enum("half_life", HalfLife.Week), prefs.getBoolean("hot_bar_most_used", false),
        prefs.enum("app_layout", DrawerLayout.COLUMNS), prefs.enum("assistant_approval", AssistantApproval.Destructive), prefs.getString("assistant_prompt", "").orEmpty(), prefs.getBoolean("dev_mode", false),
        prefs.enum("model_speed", ModelSpeed.Flash),
        prefs.enum("history_limit", HistoryLimit.Hundred), prefs.getBoolean("multi_turn_only", false), prefs.enum("chat_resume", ChatResume.Always),
        prefs.getString("hot_bar", "").orEmpty().split(",").mapNotNull(::parseAppId), prefs.getBoolean("hot_bar_add", true),
        prefs.getBoolean("focus_on_swipe", true), prefs.getBoolean("images_supported", true), prefs.getString("images_model", null),
        prefs.getString("calendar_ids", null)?.split(",")?.mapNotNull { it.toLongOrNull() }?.toSet(),
        prefs.enum("assistant_backend", AssistantBackend.Prompt), prefs.getBoolean("swipe_down_assistant", true), prefs.getBoolean("walkthrough_seen", false),
        prefs.getBoolean("tool_picker", false),
    )

    // Read when collected, not when notified, so a stale value can't overwrite a newer save; recents writes are ignored.
    override fun changes() = callbackFlow {
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, key -> if (key != RECENTS) trySend(Unit) }
        prefs.registerOnSharedPreferenceChangeListener(listener)
        awaitClose { prefs.unregisterOnSharedPreferenceChangeListener(listener) }
    }.conflate().map { settings() }.distinctUntilChanged()

    override fun recentsChanges() = callbackFlow {
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, key -> if (key == RECENTS) trySend(Unit) }
        prefs.registerOnSharedPreferenceChangeListener(listener)
        awaitClose { prefs.unregisterOnSharedPreferenceChangeListener(listener) }
    }.conflate().map { recents() }

    override fun save(settings: SearchSettings) = prefs.edit()
        .putString("engine", settings.engine.name).putString("custom_url", settings.customUrl)
        .putBoolean("apps", settings.apps).putBoolean("actions", settings.actions).putBoolean("web", settings.web)
        .putString("default_tab", settings.defaultTab.name).putString("half_life", settings.halfLife.name).putBoolean("hot_bar_most_used", settings.hotBarMostUsed).putString("app_layout", settings.appLayout.name)
        .putString("assistant_approval", settings.assistantApproval.name).putString("assistant_prompt", settings.assistantPrompt).putBoolean("dev_mode", settings.devMode)
        .putString("model_speed", settings.modelSpeed.name).putString("history_limit", settings.historyLimit.name).putBoolean("multi_turn_only", settings.multiTurnOnly).putString("chat_resume", settings.chatResume.name)
        .putString("hot_bar", settings.hotBar.joinToString(",") { "${it.component.flattenToString()}|${it.userSerial}" }).putBoolean("hot_bar_add", settings.hotBarAdd).putBoolean("focus_on_swipe", settings.focusOnSwipe).putBoolean("images_supported", settings.imagesSupported).putString("images_model", settings.imagesModel)
        .putString("calendar_ids", settings.calendarIds?.joinToString(",")).putString("assistant_backend", settings.assistantBackend.name).putBoolean("swipe_down_assistant", settings.swipeDownAssistant).putBoolean("walkthrough_seen", settings.walkthroughSeen)
        .putBoolean("tool_picker", settings.toolPicker)
        .apply()

    override fun markWalkthroughSeen() = prefs.edit().putBoolean("walkthrough_seen", true).apply()

    // One "component|userSerial|t1,t2,..." entry per app. An old "component|userSerial|time|count" entry becomes that many launches at its time.
    override fun recents() = prefs.getStringSet(RECENTS, emptySet()).orEmpty().mapNotNull { entry ->
        val parts = entry.split('|')
        val component = ComponentName.unflattenFromString(parts[0])
        val serial = parts.getOrNull(1)?.toLongOrNull()
        val times = if (parts.size > 3) parts[3].toDoubleOrNull()?.let { count -> parts[2].toLongOrNull()?.let { at -> List(count.roundToInt().coerceIn(1, LAUNCH_HISTORY)) { at } } }
        else parts.getOrNull(2)?.split(',')?.map { it.toLongOrNull() }?.takeIf { null !in it }?.filterNotNull()
        if (component == null || serial == null || times.isNullOrEmpty()) null else AppId(component, serial) to times
    }.toMap()

    override fun recordLaunch(id: AppId, now: Long) = recents().let { it + (id to launchedAt(it[id], now)) }.let { all ->
        prefs.edit().putStringSet(RECENTS, all.map { (app, times) -> "${app.component.flattenToString()}|${app.userSerial}|${times.joinToString(",")}" }.toSet()).apply()
    }

    override fun clearRecents() = prefs.edit().remove(RECENTS).apply()

    // "component|userSerial"; malformed entries are dropped.
    private fun parseAppId(entry: String): AppId? {
        val parts = entry.split('|')
        val component = ComponentName.unflattenFromString(parts[0])
        val serial = parts.getOrNull(1)?.toLongOrNull()
        return if (component == null || serial == null) null else AppId(component, serial)
    }

    private companion object { const val RECENTS = "recents" }

    private inline fun <reified E : Enum<E>> SharedPreferences.enum(key: String, default: E) =
        enumValues<E>().find { it.name == getString(key, null) } ?: default
}
