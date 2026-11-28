package com.saff.launcher

import android.content.ComponentName
import androidx.compose.ui.graphics.ImageBitmap

/** App identity: activity + user profile. */
data class AppId(val component: ComponentName, val userSerial: Long)

data class AppEntry(val id: AppId, val label: String)

interface AppsService {
    suspend fun list(): List<AppEntry>
    fun launch(id: AppId)
    suspend fun icon(id: AppId): ImageBitmap?
}
