package com.saff.launcher

import android.content.ComponentName
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.unit.IntRect
import kotlinx.coroutines.flow.Flow

/** App identity: activity + user profile. */
data class AppId(val component: ComponentName, val userSerial: Long)

data class AppEntry(val id: AppId, val label: String)

/** Icon edge in dp, shared by the service (bitmap size) and the UI (display size). */
const val ICON_DP = 40

interface AppsService {
    /** Launchable apps of all running (non-paused) profiles; never throws. */
    suspend fun list(): List<AppEntry>
    /** Launches the app; [bounds] is its on-screen rect for the open animation. Returns false on failure; never throws. */
    fun launch(id: AppId, bounds: IntRect?): Boolean
    /** Opens the system app info screen; never throws. */
    fun openAppInfo(id: AppId)
    suspend fun icon(id: AppId): ImageBitmap?
    /** Emits whenever installed apps or profile availability change. */
    fun changes(): Flow<Unit>
}
