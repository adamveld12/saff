package com.vdhsn.saff.launcher

/** Remembers which tool calls already ran in the assistant's current turn (one question and its reply), shared by the tools and the assistant. */
interface TurnLogService {
    /** Forgets everything: a new question starts a new turn. */
    fun begin()
    fun seen(call: String): Boolean
    fun record(call: String)
}

class MemoryTurnLogService : TurnLogService {
    private val calls = mutableSetOf<String>()

    override fun begin() = synchronized(calls) { calls.clear() }
    override fun seen(call: String) = synchronized(calls) { call in calls }
    override fun record(call: String) { synchronized(calls) { calls += call } }
}
