package com.l1tjais.stratas.goals

import com.l1tjais.stratas.data.Answers
import com.l1tjais.stratas.data.Days
import com.l1tjais.stratas.data.Goal
import com.l1tjais.stratas.data.GoalKind
import com.l1tjais.stratas.data.Q
import com.l1tjais.stratas.health.moves
import com.l1tjais.stratas.health.sleepMinutes
import com.l1tjais.stratas.health.steps
import com.l1tjais.stratas.ui.home.money
import com.l1tjais.stratas.ui.setup.metric
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters
import java.util.Locale
import kotlin.math.abs

/**
 * Everything a goal needs to fill itself in: logged weights and habit ticks, phone time per day
 * (hours, full days only), and your units. Nothing here is ever made up: no data means no number.
 */
class Sources(
    val days: Days, val answers: Answers, val screenHours: Map<LocalDate, Float>, val hideWeight: Boolean = false,
    val circle: com.l1tjais.stratas.data.Circle? = com.l1tjais.stratas.data.Circle.current,
)

/** Times in touch with people in the 7 days up to [until]: one per person per day. */
fun Sources.recentTouches(until: LocalDate = days.today()): Float =
    com.l1tjais.stratas.people.touchCount(circle?.all() ?: emptyList(), until.minusDays(6), until).toFloat()

/** Average steps a day over the [n] full days before [until] that have steps. Needs at least 2 days. */
fun Sources.recentSteps(n: Int = 7, until: LocalDate = days.today()): Float? =
    com.l1tjais.stratas.health.averageOf((1..n).map { days.steps(until.minusDays(it.toLong())) }, min = 2)

/** Average hours slept a night over the last [n] nights up to [until] (last night included). Needs 2 nights. */
fun Sources.recentSleep(n: Int = 7, until: LocalDate = days.today()): Float? =
    com.l1tjais.stratas.health.averageOf((0 until n).map { days.sleepMinutes(until.minusDays(it.toLong())) }, min = 2)?.div(60f)

/** Workouts in the 7 days up to [until], each counted once. */
fun Sources.recentMoves(until: LocalDate = days.today()): Float = (0 until 7).sumOf { days.moves(until.minusDays(it.toLong())).size }.toFloat()

/** Where a goal stands: start, now, target, and how far along (0 to 1). */
class Reading(val start: Float?, val now: Float?, val target: Float?, val fraction: Float, val hasData: Boolean)

enum class Pace { NotYet, Ahead, OnTrack, Behind, Reached }

enum class Span { Weeks, Months }

/** A point on a goal's line: the week or month it stands for, and the value. */
class Point(val day: LocalDate, val value: Float)

fun Sources.weights(): List<Pair<LocalDate, Float>> = days.weights()

/** Average phone hours a day over the last [n] full days that have data. Needs at least 2 days. */
fun Sources.recentScreen(n: Int = 7): Float? {
    val today = LocalDate.now()
    val recent = screenHours.filterKeys { it.isBefore(today) && !it.isBefore(today.minusDays(n.toLong())) }.values.filter { it > 0f }
    return if (recent.size >= 2) recent.average().toFloat() else null
}

private fun Sources.habitDays(g: Goal, until: LocalDate = LocalDate.now()): Int {
    val h = g.habit ?: return 0
    var n = 0
    var d = g.created
    while (!d.isAfter(until)) { if (h in days.doneHabits(d)) n++; d = d.plusDays(1) }
    return n
}

fun Sources.read(g: Goal): Reading {
    val now: Float? = when (g.kind) {
        GoalKind.Weight -> weights().lastOrNull()?.second
        GoalKind.Screen -> recentScreen()
        GoalKind.Walk -> recentSteps()
        GoalKind.Sleep -> recentSleep()
        GoalKind.Moves -> recentMoves()
        GoalKind.Touch -> recentTouches()
        GoalKind.Money, GoalKind.Number -> g.log.maxByOrNull { it.day }?.value
        GoalKind.Habit -> habitDays(g).toFloat()
        GoalKind.Steps -> g.steps.count { it.isDone }.toFloat()
    }
    val start = when (g.kind) {
        GoalKind.Habit, GoalKind.Steps -> 0f
        else -> g.start
    }
    val target = if (g.kind == GoalKind.Steps) g.steps.size.toFloat() else g.target
    val hasData = now != null && (g.kind != GoalKind.Steps || g.steps.isNotEmpty())
    val f = when {
        now == null || start == null || target == null -> 0f
        target == start -> if (g.kind == GoalKind.Steps && g.steps.isEmpty()) 0f else 1f
        else -> ((now - start) / (target - start)).coerceIn(0f, 1f)
    }
    return Reading(start, now ?: start, target, f, hasData)
}

/** Ahead, on track or behind, by comparing how far along you are with how much time has passed. */
fun Goal.pace(r: Reading, today: LocalDate = LocalDate.now()): Pace {
    if (r.hasData && r.fraction >= 0.999f) return Pace.Reached
    val due = due ?: return Pace.NotYet
    val total = ChronoUnit.DAYS.between(created, due).coerceAtLeast(1)
    val gone = ChronoUnit.DAYS.between(created, today)
    if (!r.hasData || gone < 7) return Pace.NotYet
    val expected = (gone.toFloat() / total).coerceIn(0f, 1f)
    val diff = r.fraction - expected
    return when {
        diff >= 0.1f -> Pace.Ahead
        diff >= -0.1f -> Pace.OnTrack
        else -> Pace.Behind
    }
}

/** True when the next step has waited ten days and nothing was ticked off in that time. */
fun Goal.stuck(today: LocalDate = LocalDate.now()): Boolean {
    val next = nextStep ?: return false
    val since = today.minusDays(10)
    return next.added.isBefore(since) && steps.none { it.done?.isAfter(since) == true }
}

private fun dates(from: LocalDate, to: LocalDate) = generateSequence(from) { it.plusDays(1) }.takeWhile { !it.isAfter(to) }.toList()

fun periodStart(d: LocalDate, span: Span): LocalDate =
    if (span == Span.Weeks) d.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)) else d.withDayOfMonth(1)

/** The goal's line over weeks or months, from where it started. Only periods with real data get a point. */
fun Sources.series(g: Goal, span: Span, today: LocalDate = LocalDate.now()): List<Point> {
    val first = periodStart(g.created, span)
    val periods = generateSequence(first) { if (span == Span.Weeks) it.plusWeeks(1) else it.plusMonths(1) }
        .takeWhile { !it.isAfter(today) }.toList().takeLast(if (span == Span.Weeks) 16 else 12)
    fun end(p: LocalDate) = (if (span == Span.Weeks) p.plusWeeks(1) else p.plusMonths(1)).minusDays(1)
    fun lastIn(list: List<Pair<LocalDate, Float>>, p: LocalDate) = list.lastOrNull { !it.first.isBefore(p) && !it.first.isAfter(end(p)) }?.second
    val pts = when (g.kind) {
        GoalKind.Weight -> {
            val w = weights()
            periods.mapNotNull { p -> lastIn(w, p)?.let { Point(p, it) } }
        }
        GoalKind.Screen -> periods.mapNotNull { p ->
            val v = screenHours.filterKeys { !it.isBefore(p) && !it.isAfter(end(p)) && it.isBefore(today) }.values.filter { it > 0f }
            if (v.isEmpty()) null else Point(p, v.average().toFloat())
        }
        GoalKind.Walk -> periods.mapNotNull { p ->
            com.l1tjais.stratas.health.averageOf(dates(p, minOf(end(p), today.minusDays(1))).map { days.steps(it) })?.let { Point(p, it) }
        }
        GoalKind.Sleep -> periods.mapNotNull { p ->
            com.l1tjais.stratas.health.averageOf(dates(p, minOf(end(p), today)).map { days.sleepMinutes(it) })?.let { Point(p, it / 60f) }
        }
        // Workouts a week: in months, the month's workouts shared over its weeks.
        GoalKind.Moves -> periods.map { p ->
            val ds = dates(p, minOf(end(p), today))
            val n = ds.sumOf { days.moves(it).size }.toFloat()
            Point(p, if (span == Span.Weeks) n else n / (ds.size.coerceAtLeast(1) / 7f).coerceAtLeast(1f))
        }
        // Times in touch a week: in months, the month's count shared over its weeks.
        GoalKind.Touch -> periods.map { p ->
            val to = minOf(end(p), today)
            val n = com.l1tjais.stratas.people.touchCount(circle?.all() ?: emptyList(), p, to).toFloat()
            val ds = dates(p, to).size
            Point(p, if (span == Span.Weeks) n else n / (ds.coerceAtLeast(1) / 7f).coerceAtLeast(1f))
        }
        GoalKind.Money, GoalKind.Number -> {
            val l = g.log.sortedBy { it.day }.map { it.day to it.value }
            periods.mapNotNull { p -> lastIn(l, p)?.let { Point(p, it) } }
        }
        GoalKind.Habit -> periods.map { p -> Point(p, habitDays(g, minOf(end(p), today)).toFloat()) }
        GoalKind.Steps -> periods.map { p -> Point(p, g.steps.count { s -> s.done?.let { !it.isAfter(end(p)) } == true }.toFloat()) }
    }
    // The line starts where you started, so the very first week already shows a direction.
    val start = when (g.kind) { GoalKind.Habit, GoalKind.Steps -> null; else -> g.start }
    return if (start != null && pts.firstOrNull()?.day != first) listOf(Point(first, start)) + pts else pts
}

// ---------- Words ----------

class Units(val metric: Boolean, val currency: String) {
    companion object { fun of(a: Answers) = Units(a.metric(), a[Q.CURRENCY] ?: "") }
}

private fun num(v: Float, decimals: Int = 1) = "%.${decimals}f".format(Locale.US, v).let { if (decimals > 0) it.trimEnd('0').trimEnd('.') else it }

/** A goal's value in its own words: 82.4 kg, 2h 30m, €450, 12 days, 5 books, 3 of 7 steps. */
fun Goal.show(v: Float, u: Units): String = when (kind) {
    GoalKind.Weight -> weightText(v, u)
    GoalKind.Screen -> hours(v)
    GoalKind.Walk -> "${com.l1tjais.stratas.health.stepsWords(Math.round(v))} steps"
    GoalKind.Sleep -> hours(v)
    GoalKind.Moves -> num(v).let { "$it ${if (it == "1") "workout" else "workouts"}" }
    GoalKind.Touch -> num(v).let { "$it ${if (it == "1") "time" else "times"}" }
    GoalKind.Money -> money(v, u.currency)
    GoalKind.Habit -> "${v.toInt()} ${if (v.toInt() == 1) "day" else "days"}"
    GoalKind.Number -> "${num(v)} ${unit.ifBlank { "" }}".trim()
    GoalKind.Steps -> "${v.toInt()} of ${steps.size} steps"
}

fun weightText(kg: Float, u: Units) = if (u.metric) "${num(kg)} kg" else "${num(kg * 2.20462f)} lb"

fun hours(h: Float): String {
    val m = Math.round(h * 60)
    return when {
        m < 60 -> "${m}m"
        m % 60 == 0 -> "${m / 60}h"
        else -> "${m / 60}h ${m % 60}m"
    }
}

/** What's left, in words: "4.4 kg to go", "3 steps left". Null when there's nothing to count. */
fun Goal.left(r: Reading, u: Units): String? {
    val now = r.now ?: return null
    val target = r.target ?: return null
    if (r.fraction >= 0.999f && r.hasData) return null
    val gap = abs(target - now)
    return when (kind) {
        GoalKind.Weight -> "${show(gap, u)} to go"
        GoalKind.Screen -> "${hours(gap)} a day to go"
        GoalKind.Walk -> "${com.l1tjais.stratas.health.stepsWords(Math.round(gap))} more a day"
        GoalKind.Sleep -> "${hours(gap)} more a night"
        GoalKind.Moves -> "${num(gap)} more a week"
        GoalKind.Touch -> "${num(gap)} more a week"
        GoalKind.Money -> "${money(gap, u.currency)} to go"
        GoalKind.Habit -> "${gap.toInt()} more ${if (gap.toInt() == 1) "day" else "days"}"
        GoalKind.Number -> "${num(gap)} more${if (unit.isNotBlank()) " $unit" else ""}"
        GoalKind.Steps -> if (steps.isEmpty()) "Add the first step" else "${gap.toInt()} ${if (gap.toInt() == 1) "step" else "steps"} left"
    }
}

/** "by Mar 23, 12 weeks left" or "3 days past the date". */
fun Goal.dueText(today: LocalDate = LocalDate.now()): String? {
    val due = due ?: return null
    val days = ChronoUnit.DAYS.between(today, due)
    val date = due.format(java.time.format.DateTimeFormatter.ofPattern("MMM d", Locale.getDefault()))
    return when {
        days < 0 -> "Planned for $date"
        days == 0L -> "Planned for today"
        days < 14 -> "By $date, ${days} ${if (days == 1L) "day" else "days"} left"
        days < 70 -> "By $date, ${days / 7} weeks left"
        else -> "By $date, about ${Math.round(days / 30.4)} months left"
    }
}

fun Pace.words(): String? = when (this) {
    Pace.NotYet -> null
    Pace.Ahead -> "Ahead of plan"
    Pace.OnTrack -> "On track"
    Pace.Behind -> "Slower than planned"
    Pace.Reached -> "Reached"
}
