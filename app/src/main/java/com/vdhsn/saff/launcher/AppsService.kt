package com.vdhsn.saff.launcher

import android.content.ComponentName
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.unit.IntRect
import kotlinx.coroutines.flow.Flow

/** App identity: activity + user profile. */
data class AppId(val component: ComponentName, val userSerial: Long)

/** [system] is a built-in or updated built-in app, which can't be uninstalled. */
data class AppEntry(val id: AppId, val label: String, val system: Boolean = false) {
    /** [label] folded once, so search doesn't normalize every label on every keystroke; not part of equality. */
    val folded: String = fold(label)
}

/** A package uninstalled for one profile. */
data class RemovedPackage(val packageName: String, val userSerial: Long)

enum class UninstallResult { Done, Cancelled, Failed }

/** Icon edge in dp: the bitmap size the service loads, matching the design system's app icon size. */
const val ICON_DP = 48

interface AppsService {
    /** Launchable apps of all running (non-paused) profiles; never throws. */
    suspend fun list(): List<AppEntry>
    /** The apps from the last [list], or a fresh [list] when there was none; for readers that don't need a rescan. */
    suspend fun cached(): List<AppEntry>
    /** Launches the app; [bounds] is its on-screen rect for the open animation. Returns false on failure; never throws. */
    fun launch(id: AppId, bounds: IntRect?): Boolean
    /** Opens the system app info screen; never throws. */
    fun openAppInfo(id: AppId)
    /** Shows the system uninstall confirmation and waits for the outcome; never throws. Work-profile apps can't report one and return [UninstallResult.Done]. */
    suspend fun uninstall(id: AppId): UninstallResult
    suspend fun icon(id: AppId): ImageBitmap?
    /** The icon if it is already loaded, else null; doesn't load it. */
    fun cachedIcon(id: AppId): ImageBitmap?
    /** Emits when a package is uninstalled; not for profile pause or temporary unavailability. */
    fun removedPackages(): Flow<RemovedPackage>
    /** Emits whenever installed apps or profile availability change. */
    fun changes(): Flow<Unit>
}
