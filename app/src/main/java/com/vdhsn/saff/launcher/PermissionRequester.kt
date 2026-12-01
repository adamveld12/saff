package com.vdhsn.saff.launcher

/** Asks for runtime permissions; the answer comes back as an event. */
interface PermissionRequester {
    fun requestMicrophone()
    fun requestCalendar()
}
