package com.saff.launcher

import android.content.Context
import android.content.pm.LauncherActivityInfo
import android.content.pm.LauncherApps
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.UserManager
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap

class LauncherAppsService(context: Context) : AppsService {
    private val launcherApps = context.getSystemService(LauncherApps::class.java)
    private val users = context.getSystemService(UserManager::class.java)
    private val infos = ConcurrentHashMap<AppId, LauncherActivityInfo>()
    private val icons = ConcurrentHashMap<AppId, ImageBitmap>()

    override suspend fun list(): List<AppEntry> = withContext(Dispatchers.IO) {
        infos.clear()
        icons.clear()
        users.userProfiles.flatMap { user ->
            val serial = users.getSerialNumberForUser(user)
            launcherApps.getActivityList(null, user).map { info ->
                AppId(info.componentName, serial).also { infos[it] = info }
                    .let { AppEntry(it, info.label.toString()) }
            }
        }
    }

    override fun launch(id: AppId) {
        val user = users.getUserForSerialNumber(id.userSerial) ?: return
        launcherApps.startMainActivity(id.component, user, null, null)
    }

    override suspend fun icon(id: AppId): ImageBitmap? = icons[id] ?: withContext(Dispatchers.IO) {
        val drawable = infos[id]?.getIcon(0) ?: return@withContext null
        val size = 96
        val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        drawable.setBounds(0, 0, size, size)
        drawable.draw(Canvas(bitmap))
        bitmap.asImageBitmap().also { icons[id] = it }
    }
}
