package com.vdhsn.saff.launcher

import android.provider.CalendarContract
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

/** A calendar the user can switch on or off for the assistant. */
data class CalendarInfo(val id: Long, val name: String, val account: String)

/** One occurrence of an event. All-day events have [begin] and [end] in UTC, the end being the start of the day after; timed ones are plain epoch milliseconds. */
data class CalendarEvent(
    val id: Long,
    val title: String,
    val begin: Long,
    val end: Long,
    val allDay: Boolean,
    val location: String,
    val description: String,
    val calendar: String,
)

const val CALENDAR_OFF = "Calendar access is off — turn it on in Search settings → Assistant → Calendars."
const val BAD_TIME = "Times must be ISO-8601 local date-times like 2026-12-01T09:00, or dates like 2026-12-01"
const val CALENDAR_PAGE = 20
const val FIND_DAYS = 90L
const val GET_EVENT_DAYS = 365L
const val DAY_MILLIS = 86_400_000L

/** An event from the raw columns of one row; missing text becomes empty. */
fun eventFromRow(id: Long, title: String?, begin: Long, end: Long, allDay: Int, location: String?, description: String?, calendar: String?) =
    CalendarEvent(id, title.orEmpty().ifBlank { "(no title)" }, begin, end, allDay != 0, location.orEmpty(), description.orEmpty(), calendar.orEmpty())

/** A calendar from the raw columns of one row. */
fun calendarFromRow(id: Long, name: String?, account: String?) = CalendarInfo(id, name.orEmpty(), account.orEmpty())

/** Epoch milliseconds of ISO-8601 [text], a local date-time in [zone] or a date; a date alone is its start, or with [endOfDay] its end. Null if it can't be read. */
fun parseTime(text: String, zone: ZoneId, endOfDay: Boolean = false): Long? = text.trim().let { t ->
    runCatching { LocalDateTime.parse(t).atZone(zone).toInstant().toEpochMilli() }.getOrNull()
        ?: runCatching { LocalDate.parse(t).let { if (endOfDay) it.plusDays(1) else it }.atStartOfDay(zone).toInstant().toEpochMilli() }.getOrNull()
}

/** The range from [from] to [to] in epoch milliseconds, or null if either can't be read or the range is empty. */
fun timeRange(from: String, to: String, zone: ZoneId): Pair<Long, Long>? =
    parseTime(from, zone)?.let { start -> parseTime(to, zone, endOfDay = true)?.takeIf { it > start }?.let { start to it } }

/** The range for a search: [from] (default [now]) up to [to] (default [FIND_DAYS] after it). */
fun searchRange(from: String, to: String, zone: ZoneId, now: Long): Pair<Long, Long>? {
    val start = if (from.isBlank()) now else parseTime(from, zone) ?: return null
    val end = if (to.isBlank()) start + FIND_DAYS * DAY_MILLIS else parseTime(to, zone, endOfDay = true) ?: return null
    return (start to end).takeIf { end > start }
}

/** The events whose title, location or description has [query] in it, ignoring case. */
fun matching(events: List<CalendarEvent>, query: String) = events.filter { e -> listOf(e.title, e.location, e.description).any { it.contains(query.trim(), ignoreCase = true) } }

private val dayFormat = DateTimeFormatter.ofPattern("EEE d MMM yyyy")
private val timeFormat = DateTimeFormatter.ofPattern("HH:mm")

/** The occurrences in [events] that fall in the local range [from] to [to]; the query is widened by a day, as an all-day event is kept as UTC dates that the plain range misjudges. */
fun inRange(events: List<CalendarEvent>, from: Long, to: Long, zone: ZoneId): List<CalendarEvent> {
    val first = Instant.ofEpochMilli(from).atZone(zone).toLocalDate().atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
    val last = Instant.ofEpochMilli(to - 1).atZone(zone).toLocalDate().plusDays(1).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
    return events.filter { if (it.allDay) it.begin < last && it.end > first else it.begin < to && it.end > from }
}

/** When [event] happens: dates for an all-day event, else times in [zone]. */
fun describeWhen(event: CalendarEvent, zone: ZoneId): String {
    if (event.allDay) {
        val first = Instant.ofEpochMilli(event.begin).atZone(ZoneOffset.UTC).toLocalDate()
        val last = Instant.ofEpochMilli(event.end).atZone(ZoneOffset.UTC).toLocalDate().minusDays(1).coerceAtLeast(first)
        return "${first.format(dayFormat)}${if (last != first) " to ${last.format(dayFormat)}" else ""}, all day"
    }
    val start = Instant.ofEpochMilli(event.begin).atZone(zone)
    val end = Instant.ofEpochMilli(event.end).atZone(zone)
    return "${start.format(dayFormat)} ${start.format(timeFormat)}-${if (end.toLocalDate() == start.toLocalDate()) end.format(timeFormat) else end.format(dayFormat) + " " + end.format(timeFormat)}"
}

/** One line per event, soonest first, at most [CALENDAR_PAGE], then how many more there are. */
fun describeEvents(events: List<CalendarEvent>, zone: ZoneId): String {
    val sorted = events.sortedBy { it.begin }
    val lines = sorted.take(CALENDAR_PAGE).map { "[${it.id}] ${it.title}: ${describeWhen(it, zone)}${if (it.location.isBlank()) "" else " at ${it.location}"}" }
    return (lines + listOfNotNull(sorted.size.minus(CALENDAR_PAGE).takeIf { it > 0 }?.let { "and $it more" })).joinToString("\n").ifEmpty { "No events" }
}

private val VIDEO_HOSTS = listOf("zoom.us", "meet.google.com", "teams.microsoft.com", "teams.live.com", "webex.com", "whereby.com", "gotomeeting.com")
private val URL = Regex("""https?://[^\s<>"]+""")

/** The first video-call link in [texts], or null. */
fun videoLink(vararg texts: String) = texts.firstNotNullOfOrNull { text -> URL.findAll(text).map { it.value }.firstOrNull { url -> VIDEO_HOSTS.any { it in url.substringAfter("://").substringBefore('/') } } }

/** Everything known about [event], without the attendees. */
fun describeEvent(event: CalendarEvent, zone: ZoneId) = listOfNotNull(
    "${event.title} [${event.id}]",
    "When: ${describeWhen(event, zone)}",
    "Calendar: ${event.calendar}",
    event.location.takeIf { it.isNotBlank() }?.let { "Where: $it" },
    videoLink(event.location, event.description)?.let { "Video call: $it" },
    event.description.takeIf { it.isNotBlank() }?.let { "Notes: $it" },
).joinToString("\n")

/** The occurrence of one event to show: the first that hasn't ended by [now], else the last. */
fun occurrence(events: List<CalendarEvent>, now: Long) = events.sortedBy { it.begin }.let { sorted -> sorted.firstOrNull { it.end > now } ?: sorted.lastOrNull() }

/** The calendars ticked: all of [all] when [enabled] is null. */
fun calendarsEnabled(all: List<CalendarInfo>, enabled: Set<Long>?) = enabled ?: all.map { it.id }.toSet()

/** The stored selection after [id] is ticked or unticked; null, meaning all, when every calendar is ticked. */
fun toggledCalendars(all: List<CalendarInfo>, enabled: Set<Long>?, id: Long, on: Boolean): Set<Long>? =
    calendarsEnabled(all, enabled).let { if (on) it + id else it - id }.takeUnless { it.containsAll(all.map { c -> c.id }) }

/** The stored selection without calendars that no longer exist; unchanged when none were listed, as then access is off. */
fun prunedCalendars(all: List<CalendarInfo>, enabled: Set<Long>?) = if (all.isEmpty()) enabled else enabled?.intersect(all.map { it.id }.toSet())

/** What the Calendars row shows. */
fun calendarsSummary(canRead: Boolean, enabled: Set<Long>?) = if (!canRead) "Off" else enabled?.let { "${it.size} selected" } ?: "All"

/** The extras for the calendar app's "new event" screen, or why they can't be made. [start] and [end] are as [parseTime] reads them. */
fun eventExtras(title: String, start: String, end: String, allDay: Boolean, location: String, notes: String, zone: ZoneId): Result<Map<String, Any>> {
    // An all-day event is dates in UTC, the way the calendar app keeps them.
    val begin = (if (allDay) dateMillis(start) else parseTime(start, zone)) ?: return Result.failure(IllegalArgumentException(BAD_TIME))
    val last = (if (allDay) dateMillis(end) else parseTime(end, zone)) ?: return Result.failure(IllegalArgumentException(BAD_TIME))
    // The calendar app wants an all-day event to end at the start of the day after its last day.
    val finish = if (allDay) last + DAY_MILLIS else last
    return when {
        title.isBlank() -> Result.failure(IllegalArgumentException("Title can't be empty"))
        last < begin -> Result.failure(IllegalArgumentException("End must not be before start"))
        else -> Result.success(
            mapOf(
                CalendarContract.Events.TITLE to title.trim(),
                CalendarContract.EXTRA_EVENT_BEGIN_TIME to begin,
                CalendarContract.EXTRA_EVENT_END_TIME to finish,
                CalendarContract.EXTRA_EVENT_ALL_DAY to allDay,
            ) + listOf(CalendarContract.Events.EVENT_LOCATION to location, CalendarContract.Events.DESCRIPTION to notes).filter { it.second.isNotBlank() },
        )
    }
}

/** The UTC midnight of the date at the start of [text]. */
private fun dateMillis(text: String) = parseTime(text.trim().take(10), ZoneOffset.UTC)
