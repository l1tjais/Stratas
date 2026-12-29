package com.l1tjais.stratas.health

import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.temporal.ChronoUnit
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.pow

/*
 * The health numbers, worked out from what you logged and what your phone or watch shared.
 * Everything here is plain math with no Android in it, so it can be tested. Weights are in kg,
 * whatever units you see on screen. Nothing is made up: no data means no number.
 */

const val KG_TO_LB = 2.20462f

// ---------- Weight ----------

/** Weights outside this range are typing slips or a scale glitch, and are left out. */
fun plausibleKg(kg: Float) = kg in 25f..350f

/**
 * One weight per day. What you typed in Stratas wins, since you chose it. On other days, the
 * first reading of the day from your phone or scale counts (mornings are the steadiest), so
 * the same weigh-in shared by two apps is counted once.
 */
fun dailyWeights(mine: Map<LocalDate, Float>, shared: List<Pair<LocalDateTime, Float>>): List<Pair<LocalDate, Float>> {
    val byDay = shared.filter { plausibleKg(it.second) }
        .groupBy { it.first.toLocalDate() }
        .mapValues { (_, v) -> v.minBy { it.first }.second }
    return (byDay + mine.filterValues(::plausibleKg)).toSortedMap().map { it.key to it.value }
}

/** A day's weight, and the smoothed trend through it. [weight] is null on days without a weigh-in. */
data class TrendPoint(val day: LocalDate, val weight: Float?, val trend: Float)

/**
 * The smoothed trend through your weigh-ins: each new weight moves the trend only a little, so a
 * normal jump of a kilo after a salty dinner doesn't look like failure. Days without a weigh-in
 * don't count against you: after a gap, the next weight simply counts for more.
 */
fun weightTrend(weights: List<Pair<LocalDate, Float>>, alpha: Float = TREND_ALPHA): List<TrendPoint> {
    if (weights.isEmpty()) return emptyList()
    val sorted = weights.sortedBy { it.first }
    var t = sorted.first().second
    var last = sorted.first().first
    return sorted.mapIndexed { i, (day, w) ->
        if (i > 0) {
            val gap = ChronoUnit.DAYS.between(last, day).coerceAtLeast(1)
            val a = 1f - (1f - alpha).pow(gap.toFloat())
            t += a * (w - t)
            last = day
        }
        TrendPoint(day, w, t)
    }
}

const val TREND_ALPHA = 0.12f

/**
 * How fast the weight is moving, in kg a week (negative is down), from the weigh-ins in the last
 * [window] days. Needs at least three weigh-ins at least ten days apart in total, so a couple of
 * readings can't promise a date.
 */
fun weeklyPace(weights: List<Pair<LocalDate, Float>>, today: LocalDate, window: Long = 28): Float? {
    val recent = weights.filter { !it.first.isAfter(today) && !it.first.isBefore(today.minusDays(window)) }
    if (recent.size < 3) return null
    val span = ChronoUnit.DAYS.between(recent.first().first, recent.last().first)
    if (span < 10) return null
    // A straight line through the weigh-ins: steadier than the first and last alone.
    val xs = recent.map { ChronoUnit.DAYS.between(today, it.first).toDouble() }
    val ys = recent.map { it.second.toDouble() }
    val mx = xs.average()
    val my = ys.average()
    val den = xs.sumOf { (it - mx) * (it - mx) }
    if (den == 0.0) return null
    val slope = xs.indices.sumOf { (xs[it] - mx) * (ys[it] - my) } / den
    return (slope * 7).toFloat()
}

enum class Heading { Reached, Toward, Steady, Away, Unknown }

/** Where the weight is heading compared with your goal, and roughly when you'd get there. */
data class WeightOutlook(val heading: Heading, val pace: Float?, val eta: LocalDate?, val left: Float?)

fun outlook(trendNow: Float?, goal: Float?, pace: Float?, today: LocalDate): WeightOutlook {
    if (trendNow == null) return WeightOutlook(Heading.Unknown, null, null, null)
    val left = goal?.let { abs(it - trendNow) }
    if (goal != null && left!! < 0.3f) return WeightOutlook(Heading.Reached, pace, null, 0f)
    if (pace == null) return WeightOutlook(Heading.Unknown, null, null, left)
    if (abs(pace) < 0.1f) return WeightOutlook(Heading.Steady, pace, null, left)
    if (goal == null) return WeightOutlook(if (pace < 0) Heading.Toward else Heading.Away, pace, null, null)
    val toward = (goal < trendNow) == (pace < 0)
    if (!toward) return WeightOutlook(Heading.Away, pace, null, left)
    val weeks = left!! / abs(pace)
    // Past three years, a date means nothing.
    val eta = if (weeks > 156) null else today.plusDays(ceil(weeks * 7).toLong())
    return WeightOutlook(Heading.Toward, pace, eta, left)
}

/** The lowest goal Stratas accepts for your height: the bottom of a healthy weight (a BMI of 18.5), rounded up. */
fun healthyMinKg(heightCm: Float?): Float {
    val h = heightCm?.takeIf { it in 120f..230f } ?: return 40f
    val kg = 18.5f * (h / 100f) * (h / 100f)
    return ceil(kg * 2) / 2f
}

/** A gentle pace to suggest: about half a percent of your weight a week, between a quarter and three quarters of a kilo. */
fun gentlePace(kg: Float): Float = (kg * 0.005f).coerceIn(0.25f, 0.75f)

/** Losing more than about 1% of your weight a week (and more than half a kilo) is faster than is usually healthy. */
fun tooFast(pace: Float?, kg: Float?): Boolean {
    if (pace == null || kg == null || pace >= 0) return false
    return -pace > maxOf(kg * 0.01f, 0.5f)
}

/** Weeks to the goal at a gentle pace, for suggesting a date. */
fun gentleWeeks(now: Float, goal: Float): Int = ceil(abs(now - goal) / gentlePace(now)).toInt().coerceAtLeast(1)

/** Stratas never suggests a calorie number, and won't take a daily goal below this one. */
const val CALORIE_FLOOR = 1200

fun safeCalorieGoal(kcal: Int?): Int? = kcal?.coerceAtLeast(CALORIE_FLOOR)

// ---------- Sleep ----------

/** A sleep session from your phone or watch. [awake] are the parts marked awake or out of bed. */
data class SleepSession(val start: LocalDateTime, val end: LocalDateTime, val awake: List<Pair<LocalDateTime, LocalDateTime>> = emptyList())

/** A night of sleep, filed under the day you woke up. */
data class Night(val day: LocalDate, val minutes: Int, val bed: LocalTime, val wake: LocalTime)

/**
 * Nights from sleep sessions. When a watch and the phone both record the same night, the times
 * overlap and are counted once. Time marked awake doesn't count. Each night goes to the day you
 * woke up, naps included. Bedtime and wake-up come from the longest stretch of that day.
 */
fun nights(sessions: List<SleepSession>): Map<LocalDate, Night> {
    // What was really sleep: each session minus its awake parts.
    val asleep = sessions.filter { it.end.isAfter(it.start) }.flatMap { s -> subtract(s.start to s.end, s.awake) }
    val merged = union(asleep)
    // Stretches with less than an hour and a half between them are one night (getting up at 3 am).
    val blocks = mutableListOf<MutableList<Pair<LocalDateTime, LocalDateTime>>>()
    merged.forEach { p ->
        val b = blocks.lastOrNull()
        if (b != null && Duration.between(b.last().second, p.first).toMinutes() <= 90) b += p else blocks += mutableListOf(p)
    }
    return blocks.groupBy { it.last().second.toLocalDate() }.mapValues { (day, bs) ->
        val minutes = bs.sumOf { b -> b.sumOf { Duration.between(it.first, it.second).toMinutes() } }.toInt()
        val main = bs.maxBy { b -> Duration.between(b.first().first, b.last().second) }
        Night(day, minutes, main.first().first.toLocalTime(), main.last().second.toLocalTime())
    }
}

private fun subtract(span: Pair<LocalDateTime, LocalDateTime>, cuts: List<Pair<LocalDateTime, LocalDateTime>>): List<Pair<LocalDateTime, LocalDateTime>> {
    var parts = listOf(span)
    union(cuts).forEach { (cs, ce) ->
        parts = parts.flatMap { (s, e) ->
            if (!ce.isAfter(s) || !cs.isBefore(e)) listOf(s to e)
            else listOfNotNull((s to cs).takeIf { cs.isAfter(s) }, (ce to e).takeIf { e.isAfter(ce) })
        }
    }
    return parts
}

private fun union(spans: List<Pair<LocalDateTime, LocalDateTime>>): List<Pair<LocalDateTime, LocalDateTime>> {
    val out = mutableListOf<Pair<LocalDateTime, LocalDateTime>>()
    spans.filter { it.second.isAfter(it.first) }.sortedBy { it.first }.forEach { p ->
        val last = out.lastOrNull()
        if (last != null && !p.first.isAfter(last.second)) out[out.lastIndex] = last.first to maxOf(last.second, p.second)
        else out += p
    }
    return out
}

// ---------- Moving ----------

/** A workout or walk. [time] is when it started, if known. [shared] is true when it came from your phone or watch. */
data class Move(val type: String, val minutes: Int, val time: LocalTime? = null, val shared: Boolean = false)

/**
 * Today's moves, each counted once. Two shared sessions that mostly overlap (the watch and the
 * phone recording the same run) become one, the longer one. Something you logged yourself is
 * dropped when your phone or watch already has it: one that started within its time, or, without
 * a time, one of the same kind that day.
 */
fun mergeMoves(shared: List<Move>, mine: List<Move>): List<Move> {
    val kept = mutableListOf<Move>()
    shared.sortedByDescending { it.minutes }.forEach { m ->
        if (kept.none { overlapShare(it, m) >= 0.5f }) kept += m
    }
    val own = mine.filter { m ->
        kept.none { s ->
            val st = s.time
            val mt = m.time
            if (mt != null && st != null) !mt.isBefore(st.minusMinutes(15)) && !mt.isAfter(st.plusMinutes(s.minutes.toLong()))
            else mt == null && s.type == m.type
        }
    }
    return (kept + own).sortedWith(compareBy(nullsLast()) { it.time })
}

/** How much of the shorter of two timed moves overlaps the other (0 to 1). */
private fun overlapShare(a: Move, b: Move): Float {
    val at = a.time ?: return if (b.time == null && a.type == b.type) 1f else 0f
    val bt = b.time ?: return 0f
    val aS = at.toSecondOfDay() / 60
    val bS = bt.toSecondOfDay() / 60
    val o = minOf(aS + a.minutes, bS + b.minutes) - maxOf(aS, bS)
    val shorter = minOf(a.minutes, b.minutes).coerceAtLeast(1)
    return (o.toFloat() / shorter).coerceIn(0f, 1f)
}

// ---------- Days in a row, averages ----------

/** Average of the values present, or null with fewer than [min] of them. */
fun averageOf(values: List<Number?>, min: Int = 1): Float? {
    val v = values.filterNotNull().map { it.toFloat() }
    return if (v.size < min) null else v.average().toFloat()
}

/** Days in a row that [hit] is true, counting today only once it is, and stopping at the first miss. */
fun streak(today: LocalDate, hit: (LocalDate) -> Boolean): Int {
    var d = if (hit(today)) today else today.minusDays(1)
    var n = 0
    while (n < 3650 && hit(d)) { n++; d = d.minusDays(1) }
    return n
}

// ---------- Words ----------

/** A weight in your units: "72.4 kg" or "159.6 lb". */
fun weightWords(kg: Float, metric: Boolean, decimals: Int = 1): String {
    val v = if (metric) kg else kg * KG_TO_LB
    val s = "%.${decimals}f".format(java.util.Locale.US, v).let { if (decimals > 0) it.trimEnd('0').trimEnd('.') else it }
    return "$s ${if (metric) "kg" else "lb"}"
}

/** "7h 20m" from minutes. */
fun sleepWords(minutes: Int): String = when {
    minutes < 60 -> "${minutes}m"
    minutes % 60 == 0 -> "${minutes / 60}h"
    else -> "${minutes / 60}h ${minutes % 60}m"
}

/** Steps with a thousands mark the phone's way: "8,240". */
fun stepsWords(n: Int): String = "%,d".format(n)
