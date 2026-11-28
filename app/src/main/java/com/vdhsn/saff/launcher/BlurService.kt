package com.vdhsn.saff.launcher

import android.content.Context
import android.os.Build
import android.view.WindowManager
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.flowOf

interface BlurService {
    /** Emits whether windows can blur what is behind them, now and whenever it changes; always false below API 31. */
    fun available(): Flow<Boolean>
}

class SystemBlurService(private val context: Context) : BlurService {
    override fun available(): Flow<Boolean> = if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) flowOf(false) else callbackFlow {
        val windows = context.getSystemService(WindowManager::class.java)
        val listener = java.util.function.Consumer<Boolean> { trySend(it) }
        windows.addCrossWindowBlurEnabledListener(context.mainExecutor, listener)
        trySend(windows.isCrossWindowBlurEnabled)
        awaitClose { windows.removeCrossWindowBlurEnabledListener(listener) }
    }
}
