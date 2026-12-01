package com.vdhsn.saff.launcher

import android.content.ContentResolver
import android.content.ContentUris
import android.content.Context
import android.provider.CalendarContract
import android.provider.CalendarContract.Instances
import java.time.ZoneId

interface CalendarService {
    /** The calendars the user has visible. Empty when calendar access is off. */
    fun calendars(): List<CalendarInfo>
    /** The occurrences (all-day ones by local date) between [from] and [to] (epoch milliseconds) in the calendars [calendarIds], all visible ones when null; only those of event [eventId] when given. Throws [SecurityException] when calendar access is off. */
    fun instances(from: Long, to: Long, calendarIds: Set<Long>?, eventId: Long? = null): List<CalendarEvent>
}

class ContentCalendarService(context: Context) : CalendarService {
    private val resolver: ContentResolver = context.contentResolver

    override fun calendars() = try {
        resolver.query(
            CalendarContract.Calendars.CONTENT_URI,
            arrayOf(CalendarContract.Calendars._ID, CalendarContract.Calendars.CALENDAR_DISPLAY_NAME, CalendarContract.Calendars.ACCOUNT_NAME),
            "${CalendarContract.Calendars.VISIBLE} = 1", null, CalendarContract.Calendars.CALENDAR_DISPLAY_NAME,
        )?.use { c -> generateSequence { if (c.moveToNext()) calendarFromRow(c.getLong(0), c.getString(1), c.getString(2)) else null }.toList() }.orEmpty()
    } catch (_: SecurityException) {
        emptyList()
    }

    override fun instances(from: Long, to: Long, calendarIds: Set<Long>?, eventId: Long?): List<CalendarEvent> {
        val uri = Instances.CONTENT_URI.buildUpon().also { ContentUris.appendId(it, from - DAY_MILLIS); ContentUris.appendId(it, to + DAY_MILLIS) }.build()
        // Ids are numbers, so they are safe to put in the selection; no ids selects nothing.
        val selection = listOfNotNull(
            calendarIds?.let { "${Instances.CALENDAR_ID} IN (${it.joinToString().ifEmpty { "-1" }})" },
            eventId?.let { "${Instances.EVENT_ID} = $it" },
        ).joinToString(" AND ").ifEmpty { null }
        val columns = arrayOf(Instances.EVENT_ID, Instances.TITLE, Instances.BEGIN, Instances.END, Instances.ALL_DAY, Instances.EVENT_LOCATION, Instances.DESCRIPTION, Instances.CALENDAR_DISPLAY_NAME)
        return resolver.query(uri, columns, selection, null, "${Instances.BEGIN} ASC")?.use { c ->
            generateSequence { if (c.moveToNext()) eventFromRow(c.getLong(0), c.getString(1), c.getLong(2), c.getLong(3), c.getInt(4), c.getString(5), c.getString(6), c.getString(7)) else null }.toList()
        }.orEmpty().let { inRange(it, from, to, ZoneId.systemDefault()) }
    }
}
