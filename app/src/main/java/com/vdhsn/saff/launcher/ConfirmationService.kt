package com.vdhsn.saff.launcher

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow

/** Asks the user before an assistant tool runs a destructive action; shared by the tools and the chat. */
interface ConfirmationService {
    /** Waits for the user's answer to [confirmation]; a newer request or [cancel] answers no. */
    suspend fun confirm(confirmation: Confirmation): Boolean
    /** Emits each confirmation the chat should show. */
    fun requests(): Flow<Confirmation>
    fun answer(confirmed: Boolean)
    fun cancel()
}

class ChatConfirmationService : ConfirmationService {
    private val asks = MutableSharedFlow<Confirmation>(extraBufferCapacity = 1)
    private var reply: CompletableDeferred<Boolean>? = null

    override suspend fun confirm(confirmation: Confirmation): Boolean {
        reply?.complete(false)
        val answer = CompletableDeferred<Boolean>().also { reply = it }
        asks.emit(confirmation)
        return try { answer.await() } finally { if (reply === answer) reply = null }
    }

    override fun requests(): Flow<Confirmation> = asks
    override fun answer(confirmed: Boolean) { reply?.complete(confirmed) }
    override fun cancel() { reply?.complete(false) }
}
