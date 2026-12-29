package com.l1tjais.stratas.plans

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/** How a plan comes back. */
enum class Repeat(val label: String) {
    None("Once"), Daily("Every day"), Weekdays("Weekdays"), Weekly("Every week"), TwoWeeks("Every 2 weeks"), Monthly("Every month"),
}

data class PlanStep(val id: String, val text: String, val done: Boolean = false)

/**
 * Something you plan to do on a day, maybe at a time, maybe again and again. Bigger plans can have
 * steps and belong to a goal. A one-off plan that didn't happen waits under "From before", without
 * guilt, until you move it or let it go.
 */
data class Plan(
    val id: String,
    val text: String,
    /** The day it's on. For a repeat, the first day. */
    val date: LocalDate,
    val time: String? = null,
    val repeat: Repeat = Repeat.None,
    val until: LocalDate? = null,
    val steps: List<PlanStep> = emptyList(),
    /** The goal step it stands for, as "goalId/stepId". */
    val goal: String? = null,
    val note: String? = null,
    /** One-off plans: the day it was done. */
    val done: LocalDate? = null,
    /** Repeats: the days (as first planned) it was done. */
    val doneOn: Set<LocalDate> = emptySet(),
    /** Repeats: days left out. */
    val skips: Set<LocalDate> = emptySet(),
    /** Repeats: a day moved to another day. */
    val moves: Map<LocalDate, LocalDate> = emptyMap(),
    /** A one-off you decided not to do after all. Kept so nothing is lost. */
    val letGo: Boolean = false,
    /** How many times it was moved to a later day. */
    val pushes: Int = 0,
    val created: LocalDate = date,
) {
    val repeats get() = repeat != Repeat.None
    val stepsDone get() = steps.count { it.done }

    /** Whether a repeat falls on [day] by its rule (before skips and moves). */
    fun ruleOn(day: LocalDate): Boolean {
        if (day.isBefore(date) || (until != null && day.isAfter(until))) return false
        return when (repeat) {
            Repeat.None -> day == date
            Repeat.Daily -> true
            Repeat.Weekdays -> day.dayOfWeek != DayOfWeek.SATURDAY && day.dayOfWeek != DayOfWeek.SUNDAY
            Repeat.Weekly -> day.dayOfWeek == date.dayOfWeek
            Repeat.TwoWeeks -> day.dayOfWeek == date.dayOfWeek && ChronoUnit.WEEKS.between(date, day) % 2 == 0L
            // The 31st falls on the last day of shorter months.
            Repeat.Monthly -> day.dayOfMonth == minOf(date.dayOfMonth, day.lengthOfMonth())
        }
    }
}

/** One plan on one day. [original] is the day it was first meant for (different when moved). */
data class Occurrence(val plan: Plan, val day: LocalDate, val original: LocalDate, val done: Boolean) {
    val key get() = "${plan.id}@$original"
    val text get() = plan.text
    val time get() = plan.time
}

/** Everything planned on [day], timed things first in time order. */
fun occurrences(plans: List<Plan>, day: LocalDate): List<Occurrence> = plans.flatMap { p ->
    if (!p.repeats) {
        if (p.date == day && !p.letGo) listOf(Occurrence(p, day, day, p.done != null)) else emptyList()
    } else buildList {
        if (p.ruleOn(day) && day !in p.skips && day !in p.moves) add(Occurrence(p, day, day, day in p.doneOn))
        p.moves.filterValues { it == day }.keys.forEach { orig -> add(Occurrence(p, day, orig, orig in p.doneOn)) }
    }
}.sortedWith(compareBy({ it.time == null }, { it.time ?: "" }))

/** One-off plans from before [today] that didn't happen and weren't let go, oldest first. */
fun unfinished(plans: List<Plan>, today: LocalDate): List<Plan> =
    plans.filter { !it.repeats && !it.letGo && it.done == null && it.date.isBefore(today) }.sortedBy { it.date }

/** Ticks a plan's day off, or back on. */
fun Plan.setDone(o: Occurrence, done: Boolean, today: LocalDate): Plan =
    if (!repeats) copy(done = if (done) (this.done ?: today) else null)
    else copy(doneOn = if (done) doneOn + o.original else doneOn - o.original)

/** Moves one day of a plan to [to]. A one-off moves whole; a repeat moves just that day. */
fun Plan.moveTo(o: Occurrence, to: LocalDate): Plan = when {
    !repeats -> copy(date = to, pushes = if (to.isAfter(date)) pushes + 1 else pushes, letGo = false)
    to == o.original -> copy(moves = moves - o.original)
    else -> copy(moves = moves + (o.original to to))
}

/** Leaves out one day of a repeat, or lets a one-off go. */
fun Plan.skip(o: Occurrence): Plan = if (!repeats) copy(letGo = true) else copy(skips = skips + o.original, moves = moves - o.original)

/**
 * Whether a day looks full: [count] things on it, against how many feel like a full day to you.
 * A work day fills up one thing sooner.
 */
fun isFull(count: Int, fullAt: Int, workDay: Boolean) = count >= (if (workDay) fullAt - 1 else fullAt).coerceAtLeast(1)

fun whenWords(day: LocalDate, today: LocalDate): String {
    val n = ChronoUnit.DAYS.between(today, day)
    return when {
        n == 0L -> "today"
        n == 1L -> "tomorrow"
        n == -1L -> "yesterday"
        n in 2..6 -> day.dayOfWeek.getDisplayName(java.time.format.TextStyle.FULL, java.util.Locale.getDefault())
        n < 0 && n > -7 -> "last " + day.dayOfWeek.getDisplayName(java.time.format.TextStyle.FULL, java.util.Locale.getDefault())
        else -> day.format(java.time.format.DateTimeFormatter.ofPattern("EEE d MMM", java.util.Locale.getDefault()))
    }
}
