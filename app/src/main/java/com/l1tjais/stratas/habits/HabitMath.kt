package com.l1tjais.stratas.habits

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters

/** A habit to do more of, or one to cut down on. Both are ticked on the days they go well. */
enum class HabitKind { Build, Cut }

/** How often: on some days of the week, or a number of times a week on any days. */
data class Schedule(val days: Set<DayOfWeek> = DayOfWeek.entries.toSet(), val perWeek: Int = 0) {
    val weekly get() = perWeek > 0
    val everyDay get() = !weekly && days.size == 7

    fun encode(): String = if (weekly) "week:$perWeek" else "days:" + days.sorted().joinToString(",") { it.value.toString() }

    companion object {
        val Daily = Schedule()

        fun decode(s: String?): Schedule? = runCatching {
            when {
                s == null -> null
                s.startsWith("week:") -> Schedule(perWeek = s.substringAfter(':').toInt().coerceIn(1, 7))
                s.startsWith("days:") -> s.substringAfter(':').split(',').filter { it.isNotBlank() }
                    .map { DayOfWeek.of(it.trim().toInt()) }.toSet().takeIf { it.isNotEmpty() }?.let { Schedule(it) }
                else -> null
            }
        }.getOrNull()
    }
}

/** A stretch of days a habit was paused. [to] is null while it's still paused. */
data class Pause(val from: LocalDate, val to: LocalDate?) {
    fun covers(day: LocalDate) = !day.isBefore(from) && (to == null || !day.isAfter(to))
}

/**
 * A habit. Its schedule can change over time: each change applies from its own day on, so days
 * before the change keep the schedule they had.
 */
data class Habit(
    val id: String,
    val name: String,
    val kind: HabitKind = HabitKind.Build,
    /** The schedule from each date on, oldest first. Never empty. */
    val plan: List<Pair<LocalDate, Schedule>>,
    /** When you usually do it ("07:30"), or null for any time. */
    val time: String? = null,
    /** How much counts as done, like 10 pages. Null for a simple tick. */
    val target: Float? = null,
    val unit: String = "",
    /** The tiny version, for days that are hard: "one page". */
    val small: String? = null,
    val created: LocalDate,
    val pauses: List<Pause> = emptyList(),
    /** Removed from your list on this day. Its history stays. */
    val archived: LocalDate? = null,
    val why: String? = null,
) {
    val schedule get() = plan.last().second
    val paused get() = pauses.lastOrNull()?.to == null && pauses.isNotEmpty()
    val active get() = archived == null

    fun scheduleOn(day: LocalDate): Schedule = plan.lastOrNull { !it.first.isAfter(day) }?.second ?: plan.first().second
    fun pausedOn(day: LocalDate) = pauses.any { it.covers(day) }
    /** Whether the habit existed and was running on [day]. */
    fun liveOn(day: LocalDate) = !day.isBefore(created) && (archived == null || day.isBefore(archived)) && !pausedOn(day)

    /** Back on your list from [today]. The days it was off the list count as a pause, never as missed. */
    fun restored(today: LocalDate): Habit {
        val a = archived ?: return this
        val gap = if (a.isBefore(today)) listOf(Pause(a, today.minusDays(1))) else emptyList()
        return copy(archived = null, pauses = pauses + gap)
    }

    /** The same habit from [day] on with a new schedule; days before keep the old one. */
    fun withSchedule(s: Schedule, day: LocalDate): Habit {
        if (s == schedule) return this
        val kept = plan.filter { it.first.isBefore(day) }
        return copy(plan = if (kept.isEmpty()) listOf(minOf(day, created) to s) else kept + (day to s))
    }
}

/** What happened with a habit on a day. */
enum class Status {
    /** Not on the schedule, before it started, removed, or paused. */
    NotDue,
    /** A day off: skipped, or the whole day taken off. */
    Off,
    Done,
    /** Done on a day it wasn't due: a bonus. */
    Extra,
    /** Due today and not done yet. */
    Open,
    /** Due and not done, and the day is over. */
    Missed,
    /** A times-a-week habit on a day it wasn't done: no day is a miss on its own. */
    Free,
    /** Later than today. */
    Future,
}

/** What Stratas knows about your days: what was ticked, skipped and taken off. */
class HabitLog(
    val done: (LocalDate) -> Collection<String>,
    val skipped: (LocalDate) -> Collection<String> = { emptyList() },
    val dayOff: (LocalDate) -> Boolean = { false },
)

fun Habit.status(day: LocalDate, today: LocalDate, log: HabitLog): Status {
    if (day.isAfter(today)) return Status.Future
    if (!liveOn(day)) return Status.NotDue
    val done = name in log.done(day)
    val s = scheduleOn(day)
    val due = s.weekly || day.dayOfWeek in s.days
    if (done) return if (due) Status.Done else Status.Extra
    if (log.dayOff(day) || name in log.skipped(day)) return Status.Off
    return when {
        !due -> Status.NotDue
        s.weekly -> if (day == today) Status.Open else Status.Free
        day == today -> Status.Open
        else -> Status.Missed
    }
}

/** The first day of the week [day] is in. */
fun weekStart(day: LocalDate, first: DayOfWeek): LocalDate = day.with(TemporalAdjusters.previousOrSame(first))

/** The 7 days of the week [day] is in. */
fun weekOf(day: LocalDate, first: DayOfWeek): List<LocalDate> = weekStart(day, first).let { s -> (0L..6L).map { s.plusDays(it) } }

enum class StreakUnit { Days, Weeks }

/**
 * A streak that forgives: one missed day is fine, and the streak waits for you. Two missed in a
 * row, or two within a week, start it again. Days off and days that aren't due never count as
 * missed. For a times-a-week habit it counts weeks that reached the number, and one short week is
 * forgiven too, as long as the next one isn't short.
 */
data class Streak(val count: Int, val best: Int, val unit: StreakUnit, val forgiven: Int)

fun Habit.streak(today: LocalDate, log: HabitLog, first: DayOfWeek): Streak =
    if (schedule.weekly) weekStreak(today, log, first) else dayStreak(today, log)

private fun Habit.dayStreak(today: LocalDate, log: HabitLog): Streak {
    var count = 0
    var best = 0
    var forgiven = 0
    var lastMiss: LocalDate? = null
    var prevMiss = false
    // Ten years at most, so a very old habit stays quick.
    var d = maxOf(created, today.minusDays(3650))
    while (!d.isAfter(today)) {
        when (status(d, today, log)) {
            Status.Done, Status.Extra -> {
                if (count == 0) { lastMiss = null; forgiven = 0 }
                count++; prevMiss = false
                best = maxOf(best, count)
            }
            Status.Missed -> {
                val tooSoon = lastMiss?.let { ChronoUnit.DAYS.between(it, d) < 7 } == true
                if (count > 0 && !prevMiss && !tooSoon) forgiven++
                else { count = 0; forgiven = 0 }
                lastMiss = d; prevMiss = true
            }
            else -> {}
        }
        d = d.plusDays(1)
    }
    return Streak(count, best, StreakUnit.Days, forgiven)
}

/** Times a times-a-week habit was done in the week starting [start], and how many that week asked for. */
fun Habit.weekCount(start: LocalDate, today: LocalDate, log: HabitLog): Pair<Int, Int> {
    val days = (0L..6L).map { start.plusDays(it) }
    val done = days.count { !it.isAfter(today) && liveOn(it) && name in log.done(it) }
    // Days that could have counted: the habit was running and the day wasn't taken off.
    val possible = days.count { liveOn(it) && !log.dayOff(it) && name !in log.skipped(it) }
    val per = scheduleOn(minOf(days.last(), today)).perWeek.takeIf { it > 0 } ?: 1
    return done to minOf(per, possible)
}

private fun Habit.weekStreak(today: LocalDate, log: HabitLog, first: DayOfWeek): Streak {
    // Weeks count from when it became a times-a-week habit.
    val switched = plan.indices.lastOrNull { i -> plan[i].second.weekly && (i == 0 || !plan[i - 1].second.weekly) } ?: 0
    val since = if (switched == 0) created else plan[switched].first
    var w = weekStart(maxOf(since, today.minusWeeks(520)), first)
    val now = weekStart(today, first)
    var count = 0
    var best = 0
    var forgiven = 0
    var prevMiss = false
    while (!w.isAfter(now)) {
        val (done, need) = weekCount(w, today, log)
        when {
            need == 0 -> {}
            done >= need -> { count++; prevMiss = false; best = maxOf(best, count) }
            w == now -> {} // This week isn't over yet.
            count > 0 && !prevMiss -> { forgiven++; prevMiss = true }
            else -> { count = 0; forgiven = 0; prevMiss = true }
        }
        w = w.plusWeeks(1)
    }
    return Streak(count, best, StreakUnit.Weeks, forgiven)
}

/** Whether the habit belongs on today's list: due, done, or a times-a-week habit still short this week. */
fun Habit.onToday(today: LocalDate, log: HabitLog, first: DayOfWeek): Boolean = when (status(today, today, log)) {
    Status.Done, Status.Extra, Status.Off -> true
    Status.Open -> !schedule.weekly || weekCount(weekStart(today, first), today, log).let { (d, n) -> d < n }
    else -> false
}

/** How much of a month went well, from 0 to 1, or null when nothing was due. */
fun Habit.monthRate(month: YearMonth, today: LocalDate, log: HabitLog, first: DayOfWeek): Float? {
    val days = (1..month.lengthOfMonth()).map { month.atDay(it) }.filter { !it.isAfter(today) }
    if (days.isEmpty()) return null
    return if (schedule.weekly) {
        // Times done, against the number for each week (or part of a week) in the month.
        var done = 0; var need = 0f
        days.groupBy { weekStart(it, first) }.forEach { (_, ds) ->
            val live = ds.filter { liveOn(it) && !log.dayOff(it) && name !in log.skipped(it) }
            done += ds.count { liveOn(it) && name in log.done(it) }
            need += scheduleOn(ds.last()).let { s -> if (s.weekly) s.perWeek * live.size / 7f else live.count { it.dayOfWeek in s.days }.toFloat() }
        }
        if (need <= 0f) null else (done / need).coerceAtMost(1f)
    } else {
        val st = days.map { status(it, today, log) }
        val due = st.count { it == Status.Done || it == Status.Missed || (it == Status.Open) }
        val did = st.count { it == Status.Done }
        val open = st.count { it == Status.Open }
        // Today only counts against you once it's over.
        val counted = due - open
        if (counted <= 0 && did == 0) null else (did.toFloat() / maxOf(counted, did)).coerceAtMost(1f)
    }
}

/** Days the habit went well in a month (including bonus days). */
fun Habit.daysDone(month: YearMonth, today: LocalDate, log: HabitLog): Int =
    (1..month.lengthOfMonth()).map { month.atDay(it) }.count { !it.isAfter(today) && liveOn(it) && name in log.done(it) }

// ---------- Words ----------

private val dayLetters = mapOf(
    DayOfWeek.MONDAY to "Mon", DayOfWeek.TUESDAY to "Tue", DayOfWeek.WEDNESDAY to "Wed", DayOfWeek.THURSDAY to "Thu",
    DayOfWeek.FRIDAY to "Fri", DayOfWeek.SATURDAY to "Sat", DayOfWeek.SUNDAY to "Sun",
)

fun DayOfWeek.short(): String = dayLetters.getValue(this)

val Weekdays = setOf(DayOfWeek.MONDAY, DayOfWeek.TUESDAY, DayOfWeek.WEDNESDAY, DayOfWeek.THURSDAY, DayOfWeek.FRIDAY)
val Weekend = setOf(DayOfWeek.SATURDAY, DayOfWeek.SUNDAY)

fun Schedule.words(first: DayOfWeek = DayOfWeek.MONDAY): String = when {
    weekly -> if (perWeek == 1) "Once a week" else if (perWeek == 7) "Every day" else "$perWeek times a week"
    days.size == 7 -> "Every day"
    days == Weekdays -> "Weekdays"
    days == Weekend -> "Weekends"
    else -> (0L..6L).map { first.plus(it) }.filter { it in days }.joinToString(", ") { it.short() }
}

fun Streak.words(): String? = when {
    count <= 0 -> null
    unit == StreakUnit.Weeks -> if (count == 1) "1 week" else "$count weeks"
    else -> if (count == 1) "1 day" else "$count in a row"
}

/** The amount in words: "10 pages", "20 min". */
fun amountWords(v: Float, unit: String): String {
    val n = if (v % 1f == 0f) v.toInt().toString() else "%.1f".format(java.util.Locale.US, v)
    return if (unit.isBlank()) n else "$n $unit"
}
