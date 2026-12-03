package com.vdhsn.saff.launcher

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.SystemClock
import androidx.core.content.ContextCompat
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.flow
import java.time.LocalDateTime

interface ClockService {
    /** Emits the current time now, then on every minute tick and on time or timezone changes. */
    fun ticks(): Flow<LocalDateTime>
    /** The current time in epoch milliseconds. */
    fun nowMillis(): Long
    /** Emits the elapsed-realtime millis now and every second, for as long as it is collected. */
    fun seconds(): Flow<Long>
}

class SystemClockService(private val context: Context) : ClockService {
    override fun nowMillis() = System.currentTimeMillis()

    override fun seconds(): Flow<Long> = flow {
        while (true) {
            emit(SystemClock.elapsedRealtime())
            delay(1000)
        }
    }

    override fun ticks(): Flow<LocalDateTime> = callbackFlow {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) { trySend(LocalDateTime.now()) }
        }
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_TIME_TICK)
            addAction(Intent.ACTION_TIME_CHANGED)
            addAction(Intent.ACTION_TIMEZONE_CHANGED)
        }
        ContextCompat.registerReceiver(context, receiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
        trySend(LocalDateTime.now())
        awaitClose { context.unregisterReceiver(receiver) }
    }
}
