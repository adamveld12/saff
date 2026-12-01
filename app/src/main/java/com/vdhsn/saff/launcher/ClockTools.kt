package com.vdhsn.saff.launcher

import android.provider.AlarmClock
import java.util.Calendar

/** A clock-app request: an [AlarmClock] intent [action] with its [extras] (Int, String, Boolean or ArrayList<Int>). */
data class ClockRequest(val action: String, val extras: Map<String, Any> = emptyMap())

private val WEEKDAYS = mapOf("mon" to Calendar.MONDAY, "tue" to Calendar.TUESDAY, "wed" to Calendar.WEDNESDAY, "thu" to Calendar.THURSDAY, "fri" to Calendar.FRIDAY, "sat" to Calendar.SATURDAY, "sun" to Calendar.SUNDAY)

private val ALL_DAYS = WEEKDAYS.values.toList()
private val ALIASES = mapOf("weekdays" to ALL_DAYS.take(5), "weekends" to listOf(Calendar.SATURDAY, Calendar.SUNDAY), "daily" to ALL_DAYS, "everyday" to ALL_DAYS)
private val FULL_NAMES = mapOf("monday" to "mon", "tuesday" to "tue", "wednesday" to "wed", "thursday" to "thu", "friday" to "fri", "saturday" to "sat", "sunday" to "sun")

/** The [Calendar] weekdays of a comma separated list of full names, 3 letter abbreviations or weekdays/weekends/daily/everyday; null if any entry isn't one of those. */
fun weekdays(days: String): List<Int>? = days.split(',').map { it.trim().lowercase() }.filter { it.isNotEmpty() }
    .map { ALIASES[it] ?: (WEEKDAYS[FULL_NAMES[it] ?: it])?.let(::listOf) }.let { if (null in it) null else it.filterNotNull().flatten().distinct() }

/** The request for a timer, or the reason it can't be made. */
fun timerRequest(seconds: Int, label: String): Result<ClockRequest> =
    if (seconds !in 1..MAX_TIMER_SECONDS) Result.failure(IllegalArgumentException("Seconds must be between 1 and $MAX_TIMER_SECONDS"))
    else Result.success(ClockRequest(AlarmClock.ACTION_SET_TIMER, mapOf(AlarmClock.EXTRA_LENGTH to seconds, AlarmClock.EXTRA_MESSAGE to label, AlarmClock.EXTRA_SKIP_UI to true)))

/** The request for an alarm, repeating on [days] (comma separated weekdays, empty for once), or the reason it can't be made. */
fun alarmRequest(hour: Int, minute: Int, label: String, days: String): Result<ClockRequest> = when {
    hour !in 0..23 || minute !in 0..59 -> Result.failure(IllegalArgumentException("Hour must be 0-23 and minute 0-59"))
    else -> weekdays(days)?.let {
        Result.success(ClockRequest(AlarmClock.ACTION_SET_ALARM, mapOf(AlarmClock.EXTRA_HOUR to hour, AlarmClock.EXTRA_MINUTES to minute, AlarmClock.EXTRA_MESSAGE to label, AlarmClock.EXTRA_SKIP_UI to true) + if (it.isEmpty()) emptyMap() else mapOf(AlarmClock.EXTRA_DAYS to ArrayList(it))))
    } ?: Result.failure(IllegalArgumentException("days must be day names like Mon,Wednesday, or weekdays, weekends, daily"))
}

const val MAX_TIMER_SECONDS = 86400
