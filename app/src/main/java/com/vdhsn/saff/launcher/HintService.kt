package com.vdhsn.saff.launcher

import android.content.Context

interface HintService {
    /** Whether All apps has ever been opened. */
    fun allAppsOpened(): Boolean
    fun markAllAppsOpened()
}

class PrefsHintService(context: Context) : HintService {
    private val prefs = context.getSharedPreferences("hints", Context.MODE_PRIVATE)
    override fun allAppsOpened() = prefs.getBoolean(KEY, false)
    override fun markAllAppsOpened() = prefs.edit().putBoolean(KEY, true).apply()

    private companion object { const val KEY = "all_apps_opened" }
}
