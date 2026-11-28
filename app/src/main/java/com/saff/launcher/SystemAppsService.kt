package com.saff.launcher

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.provider.AlarmClock

interface SystemAppsService {
    /** Opens the default clock app; false if there is none. */
    fun openClock(): Boolean
    /** Opens the default calendar app; false if there is none. */
    fun openCalendar(): Boolean
    /** Opens the wallpaper chooser; false if the system rejects it. */
    fun openWallpaperPicker(): Boolean
}

class IntentSystemAppsService(private val context: Context) : SystemAppsService {
    override fun openClock() = start(Intent(AlarmClock.ACTION_SHOW_ALARMS))
    override fun openCalendar() = start(Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_CALENDAR))

    override fun openWallpaperPicker() = start(Intent.createChooser(Intent(Intent.ACTION_SET_WALLPAPER), null))

    private fun start(intent: Intent) = try {
        context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        true
    } catch (_: ActivityNotFoundException) {
        false
    }
}
