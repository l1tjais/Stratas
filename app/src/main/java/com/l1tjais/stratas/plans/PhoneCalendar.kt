package com.l1tjais.stratas.plans

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.provider.CalendarContract
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset

/** An event from the phone's own calendar. Stratas only reads these; it never changes or shares them. */
data class CalEvent(val title: String, val day: LocalDate, val time: LocalTime?, val end: LocalTime?, val allDay: Boolean)

/**
 * The days an event covers, in the phone's time zone. All-day events are stored at midnight UTC,
 * so they're read in UTC to land on the right day wherever you are. [endMs] is exclusive.
 */
fun eventDays(beginMs: Long, endMs: Long, allDay: Boolean, zone: ZoneId): List<Pair<LocalDate, LocalTime?>> {
    if (allDay) {
        val first = Instant.ofEpochMilli(beginMs).atZone(ZoneOffset.UTC).toLocalDate()
        val last = Instant.ofEpochMilli(maxOf(beginMs, endMs - 1)).atZone(ZoneOffset.UTC).toLocalDate()
        return generateSequence(first) { it.plusDays(1) }.takeWhile { !it.isAfter(last) }.take(62).map { it to null }.toList()
    }
    val start = Instant.ofEpochMilli(beginMs).atZone(zone)
    val end = Instant.ofEpochMilli(maxOf(beginMs, endMs - 1)).atZone(zone)
    val days = generateSequence(start.toLocalDate()) { it.plusDays(1) }.takeWhile { !it.isAfter(end.toLocalDate()) }.take(62).toList()
    // The start time on its first day; later days of a long event show as all day.
    return days.mapIndexed { i, d -> d to if (i == 0) start.toLocalTime().withSecond(0).withNano(0) else null }
}

object PhoneCalendar {
    /** The app, set as Stratas starts, for screens that read the calendar outside a page. */
    @Volatile var app: Context? = null

    fun allowed(context: Context) = context.checkSelfPermission(Manifest.permission.READ_CALENDAR) == PackageManager.PERMISSION_GRANTED

    private var cache: Triple<Pair<LocalDate, LocalDate>, Long, List<CalEvent>>? = null

    /** Events from [from] to [to] (both included), from calendars shown on the phone. Empty if not allowed. */
    fun events(context: Context, from: LocalDate, to: LocalDate): List<CalEvent> {
        if (!allowed(context)) return emptyList()
        val now = System.currentTimeMillis()
        cache?.let { (range, at, list) -> if (range == (from to to) && now - at < 60_000) return list }
        val zone = ZoneId.systemDefault()
        // A day wider on each side, so all-day events (kept in UTC) aren't missed, then trimmed to the days asked for.
        val begin = from.minusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
        val end = to.plusDays(2).atStartOfDay(zone).toInstant().toEpochMilli()
        val uri = CalendarContract.Instances.CONTENT_URI.buildUpon().also {
            android.content.ContentUris.appendId(it, begin); android.content.ContentUris.appendId(it, end)
        }.build()
        val cols = arrayOf(
            CalendarContract.Instances.TITLE, CalendarContract.Instances.BEGIN, CalendarContract.Instances.END,
            CalendarContract.Instances.ALL_DAY, CalendarContract.Instances.VISIBLE,
        )
        val out = mutableListOf<CalEvent>()
        runCatching {
            context.contentResolver.query(uri, cols, null, null, CalendarContract.Instances.BEGIN + " ASC")?.use { c ->
                while (c.moveToNext()) {
                    if (c.getInt(4) == 0) continue
                    val title = c.getString(0)?.trim()?.takeIf { it.isNotEmpty() } ?: "Busy"
                    val b = c.getLong(1)
                    val e = c.getLong(2)
                    val allDay = c.getInt(3) == 1
                    val endTime = if (allDay) null else Instant.ofEpochMilli(e).atZone(zone).toLocalTime().withSecond(0).withNano(0)
                    eventDays(b, e, allDay, zone).forEach { (d, t) ->
                        if (!d.isBefore(from) && !d.isAfter(to)) out += CalEvent(title, d, t, if (t != null) endTime else null, t == null)
                    }
                }
            }
        }
        val list = out.distinct()
        cache = Triple(from to to, now, list)
        return list
    }

    fun forget() { cache = null }
}
