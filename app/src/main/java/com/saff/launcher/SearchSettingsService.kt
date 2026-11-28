package com.saff.launcher

import android.content.Context
import android.content.SharedPreferences

interface SearchSettingsService {
    /** The stored settings; defaults for anything missing. */
    fun settings(): SearchSettings
    fun save(settings: SearchSettings)
}

class PrefsSearchSettingsService(context: Context) : SearchSettingsService {
    private val prefs = context.getSharedPreferences("search_settings", Context.MODE_PRIVATE)

    override fun settings() = SearchSettings(
        prefs.enum("engine", WebEngine.Google), prefs.getString("custom_url", "").orEmpty(),
        prefs.getBoolean("apps", true), prefs.getBoolean("actions", true), prefs.getBoolean("web", true),
        prefs.getBoolean("grouped", false), prefs.enum("default_tab", SearchTab.All),
    )

    override fun save(settings: SearchSettings) = prefs.edit()
        .putString("engine", settings.engine.name).putString("custom_url", settings.customUrl)
        .putBoolean("apps", settings.apps).putBoolean("actions", settings.actions).putBoolean("web", settings.web)
        .putBoolean("grouped", settings.grouped).putString("default_tab", settings.defaultTab.name)
        .apply()

    private inline fun <reified E : Enum<E>> SharedPreferences.enum(key: String, default: E) =
        enumValues<E>().find { it.name == getString(key, null) } ?: default
}
