package com.vdhsn.saff.launcher

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.AlarmClock
import android.provider.CalendarContract

interface SystemAppsService {
    /** Opens the default clock app; false if there is none. */
    fun openClock(): Boolean
    /** Opens the default calendar app; false if there is none. */
    fun openCalendar(): Boolean
    /** Opens the wallpaper chooser; false if nothing handles it. */
    fun openWallpaperPicker(): Boolean
    /** Opens [url] in the default browser; false if nothing handles it. */
    fun openUrl(url: String): Boolean
    /** Sends [request] to the default clock app; false if there is none. */
    fun clock(request: ClockRequest): Boolean
    /** Opens the calendar app's new event screen with [extras] filled in; fails with [ActivityNotFoundException] if there is no calendar app, or [SecurityException] if it refuses. */
    fun insertEvent(extras: Map<String, Any>): Result<Unit>
}

class IntentSystemAppsService(private val context: Context) : SystemAppsService {
    override fun openClock() = resume(Intent(AlarmClock.ACTION_SHOW_ALARMS))
    override fun openCalendar() = resume(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_APP_CALENDAR))

    /** Brings the app handling [intent] to front like its launcher icon would, keeping its state; falls back to [intent]. */
    private fun resume(intent: Intent): Boolean {
        val pkg = intent.resolveActivity(context.packageManager)?.packageName
        val launch = pkg?.let { context.packageManager.getLaunchIntentForPackage(it) }
        return start(launch ?: intent)
    }

    override fun openWallpaperPicker(): Boolean {
        val intent = Intent(Intent.ACTION_SET_WALLPAPER)
        return intent.resolveActivity(context.packageManager) != null && start(Intent.createChooser(intent, null))
    }

    override fun openUrl(url: String) = start(Intent(Intent.ACTION_VIEW, Uri.parse(url)))

    override fun clock(request: ClockRequest) = start(Intent(request.action).putExtras(request.extras))

    override fun insertEvent(extras: Map<String, Any>) = launch(Intent(Intent.ACTION_INSERT, CalendarContract.Events.CONTENT_URI).putExtras(extras))

    private fun Intent.putExtras(extras: Map<String, Any>) = apply {
        extras.forEach { (key, value) ->
            when (value) {
                is Int -> putExtra(key, value)
                is Long -> putExtra(key, value)
                is Boolean -> putExtra(key, value)
                is String -> putExtra(key, value)
                is ArrayList<*> -> putIntegerArrayListExtra(key, value.filterIsInstance<Int>().let { ArrayList(it) })
            }
        }
    }

    private fun launch(intent: Intent) = try {
        Result.success(context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)))
    } catch (e: ActivityNotFoundException) {
        Result.failure(e)
    } catch (e: SecurityException) {
        Result.failure(e)
    }

    private fun start(intent: Intent) = launch(intent).isSuccess
}
