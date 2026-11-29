package com.vdhsn.saff.launcher

import android.app.WallpaperManager
import android.app.WallpaperColors
import android.content.Context
import android.os.Build
import android.os.Handler
import android.os.Looper
import androidx.annotation.RequiresApi
import androidx.core.graphics.ColorUtils
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.flowOf

interface WallpaperService {
    /** Emits whether the home wallpaper wants dark text, now and whenever it changes; from the color hints on API 31+, else from the colors' luminance; always false on API 26. */
    fun darkText(): Flow<Boolean>
}

class SystemWallpaperService(private val context: Context) : WallpaperService {
    override fun darkText(): Flow<Boolean> = if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O_MR1) flowOf(false) else callbackFlow {
        val manager = WallpaperManager.getInstance(context)
        val listener = WallpaperManager.OnColorsChangedListener { colors, which ->
            if (which and WallpaperManager.FLAG_SYSTEM != 0) trySend(supportsDarkText(colors))
        }
        manager.addOnColorsChangedListener(listener, Handler(Looper.getMainLooper()))
        trySend(supportsDarkText(manager.getWallpaperColors(WallpaperManager.FLAG_SYSTEM)))
        awaitClose { manager.removeOnColorsChangedListener(listener) }
    }

    @RequiresApi(Build.VERSION_CODES.O_MR1)
    private fun supportsDarkText(colors: WallpaperColors?) = when {
        colors == null -> false
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> colors.colorHints and WallpaperColors.HINT_SUPPORTS_DARK_TEXT != 0
        else -> prefersDarkText(listOfNotNull(colors.primaryColor, colors.secondaryColor).map { it.toArgb() })
    }
}

/** Dark text suits a wallpaper whose [colors] are on average light. */
fun prefersDarkText(colors: List<Int>) = colors.map { ColorUtils.calculateLuminance(it) }.average() > 0.5
