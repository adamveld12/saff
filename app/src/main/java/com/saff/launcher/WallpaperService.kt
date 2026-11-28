package com.saff.launcher

import android.app.WallpaperManager
import android.app.WallpaperColors
import android.content.Context
import android.os.Build
import android.os.Handler
import android.os.Looper
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.flowOf

interface WallpaperService {
    /** Emits whether the home wallpaper wants dark text, now and whenever it changes; always false below API 31. */
    fun darkText(): Flow<Boolean>
}

class SystemWallpaperService(private val context: Context) : WallpaperService {
    override fun darkText(): Flow<Boolean> = if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) flowOf(false) else callbackFlow {
        val manager = WallpaperManager.getInstance(context)
        val listener = WallpaperManager.OnColorsChangedListener { colors, which ->
            if (which and WallpaperManager.FLAG_SYSTEM != 0) trySend(supportsDarkText(colors))
        }
        manager.addOnColorsChangedListener(listener, Handler(Looper.getMainLooper()))
        trySend(supportsDarkText(manager.getWallpaperColors(WallpaperManager.FLAG_SYSTEM)))
        awaitClose { manager.removeOnColorsChangedListener(listener) }
    }

    private fun supportsDarkText(colors: WallpaperColors?) =
        colors != null && colors.colorHints and WallpaperColors.HINT_SUPPORTS_DARK_TEXT != 0
}
