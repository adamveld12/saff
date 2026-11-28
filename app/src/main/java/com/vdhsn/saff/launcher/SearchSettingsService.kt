package com.vdhsn.saff.launcher

import android.content.ComponentName
import android.content.Context
import android.content.SharedPreferences

interface SearchSettingsService {
    /** The stored settings; defaults for anything missing. */
    fun settings(): SearchSettings
    fun save(settings: SearchSettings)
    /** Each app's last launch time (epoch ms). */
    fun recents(): Map<AppId, Long>
    /** Stamps [id] as launched now; returns the updated [recents]. */
    fun recordLaunch(id: AppId): Map<AppId, Long>
    fun clearRecents()
}

class PrefsSearchSettingsService(context: Context) : SearchSettingsService {
    private val prefs = context.getSharedPreferences("search_settings", Context.MODE_PRIVATE)

    override fun settings() = SearchSettings(
        prefs.enum("engine", WebEngine.Google), prefs.getString("custom_url", "").orEmpty(),
        prefs.getBoolean("apps", true), prefs.getBoolean("actions", true), prefs.getBoolean("web", true),
        prefs.getBoolean("grouped", false), prefs.enum("default_tab", SearchTab.All), prefs.getBoolean("recents_on", true),
    )

    override fun save(settings: SearchSettings) = prefs.edit()
        .putString("engine", settings.engine.name).putString("custom_url", settings.customUrl)
        .putBoolean("apps", settings.apps).putBoolean("actions", settings.actions).putBoolean("web", settings.web)
        .putBoolean("grouped", settings.grouped).putString("default_tab", settings.defaultTab.name).putBoolean("recents_on", settings.recents)
        .apply()

    // One "component|userSerial|time" entry per app.
    override fun recents() = prefs.getStringSet(RECENTS, emptySet()).orEmpty().mapNotNull { entry ->
        val parts = entry.split('|')
        val component = ComponentName.unflattenFromString(parts[0])
        val serial = parts.getOrNull(1)?.toLongOrNull()
        val at = parts.getOrNull(2)?.toLongOrNull()
        if (component == null || serial == null || at == null) null else AppId(component, serial) to at
    }.toMap()

    override fun recordLaunch(id: AppId) = (recents() + (id to System.currentTimeMillis())).also { all ->
        prefs.edit().putStringSet(RECENTS, all.map { (app, at) -> "${app.component.flattenToString()}|${app.userSerial}|$at" }.toSet()).apply()
    }

    override fun clearRecents() = prefs.edit().remove(RECENTS).apply()

    private companion object { const val RECENTS = "recents" }

    private inline fun <reified E : Enum<E>> SharedPreferences.enum(key: String, default: E) =
        enumValues<E>().find { it.name == getString(key, null) } ?: default
}
