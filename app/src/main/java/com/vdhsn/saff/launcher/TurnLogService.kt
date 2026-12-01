package com.vdhsn.saff.launcher

/** Remembers which tool calls already ran in the assistant's current turn (one question and its reply), shared by the tools and the assistant. */
interface TurnLogService {
    /** Forgets everything: a new question starts a new turn. */
    fun begin()
    fun seen(call: String): Boolean
    fun record(call: String)
    /** Notes that a tool is starting another app at [at] (epoch millis), which pauses the launcher. */
    fun handoff(at: Long)
    /** When this turn last handed off to another app; null if it did not. */
    fun lastHandoff(): Long?
}

class MemoryTurnLogService : TurnLogService {
    private val calls = mutableSetOf<String>()

    @Volatile private var handoffAt: Long? = null

    override fun begin() = synchronized(calls) { calls.clear(); handoffAt = null }
    override fun seen(call: String) = synchronized(calls) { call in calls }
    override fun record(call: String) { synchronized(calls) { calls += call } }
    override fun handoff(at: Long) { handoffAt = at }
    override fun lastHandoff() = handoffAt
}
