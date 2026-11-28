package com.saff.launcher

import java.time.LocalDateTime

interface ClockService {
    fun now(): LocalDateTime
}

class SystemClockService : ClockService {
    override fun now(): LocalDateTime = LocalDateTime.now()
}
