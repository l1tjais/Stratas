package com.l1tjais.stratas.ui.home

import com.l1tjais.stratas.data.Answers
import com.l1tjais.stratas.data.Days
import com.l1tjais.stratas.data.Q
import com.l1tjais.stratas.learn.Insights
import com.l1tjais.stratas.ui.SkyLife
import com.l1tjais.stratas.health.moves
import com.l1tjais.stratas.health.sleepHit
import com.l1tjais.stratas.health.stepsHit
import com.l1tjais.stratas.ui.setup.Area
import com.l1tjais.stratas.ui.setup.hasArea
import java.time.LocalDate

/**
 * The real things you did on a day. Only what you actually did counts:
 * nothing is guessed, and a quiet day takes nothing away.
 */
fun doneThings(a: Answers, d: Days, ins: Insights?, day: LocalDate): List<String> = buildList {
    val one = d.text(Days.ONE, day)?.takeIf { d.text(Days.ONE_DONE, day) == "yes" }
    if (one != null) add("your one thing")
    habitFlowers(d, day).takeIf { it > 0 }?.let { add(if (it == 1) "a habit" else "$it habits") }
    // Plans done that day; one that's also your one thing counts once.
    (com.l1tjais.stratas.data.Plans.current?.on(day) ?: emptyList()).count { it.done && !it.text.equals(one, ignoreCase = true) }
        .takeIf { it > 0 }?.let { add(if (it == 1) "a plan" else "$it plans") }
    val water = d.int(Days.WATER, day) ?: 0
    if (water > 0 && water >= (a.int(Q.WATER_GOAL) ?: 8)) add("your water")
    if (d.int(Days.MOOD, day) != null) add("a mood check-in")
    // Health counts once each: reaching your steps, any workouts (however many apps saw them), enough sleep.
    if (a.hasArea(Area.Health)) {
        if (d.stepsHit(a, day)) add("your steps")
        d.moves(day).size.takeIf { it > 0 }?.let { add(if (it == 1) "a workout" else "$it workouts") }
        if (d.sleepHit(a, day)) add("a good night's sleep")
    }
    // Being in touch with people: once per person per day, however many calls or plans.
    com.l1tjais.stratas.data.Circle.current?.let { c ->
        val t = com.l1tjais.stratas.people.touchedOn(c.all(), day)
        if (t.isNotEmpty()) add(if (t.size == 1) "in touch with ${t[0].name}" else "in touch with ${t.size} people")
    }
    if (d.text(Days.EVENING, day) == "done") add("an evening look-back")
    if (d.text(Days.MORNING, day) == "done") add("a planned morning")
    // Phone time counts only once the day is over, and only when it stayed under your goal.
    val goal = a.float(Q.SCREEN_GOAL)?.let { (it * 3_600_000).toLong() }
    val ms = ins?.perDay?.firstOrNull { it.date == day }?.screenMs
    if (day.isBefore(LocalDate.now()) && goal != null && ms != null && ms in 1..goal) add("phone time under your goal")
}

/**
 * Habits that went well on [day], each its own flower. Habits ticked off by your steps or a
 * workout aren't counted again: the steps or workout already grew one.
 */
fun habitFlowers(d: Days, day: LocalDate): Int {
    val names = com.l1tjais.stratas.data.Habits.current?.all()?.map { it.name }?.toSet() ?: emptySet()
    val auto = d.list(d.key("habits_auto", day)).toSet()
    val one = d.text(Days.ONE, day)?.takeIf { d.text(Days.ONE_DONE, day) == "yes" }
    return d.doneHabits(day).count { it in names && it !in auto && !it.equals(one, ignoreCase = true) }
}

/** A good day is one with at least two real things done. */
private fun good(a: Answers, d: Days, ins: Insights?, day: LocalDate) = doneThings(a, d, ins, day).size >= 2

/** Good days in a row, up to and including today once today is good. */
fun goodStreak(a: Answers, d: Days, ins: Insights?): Int {
    var day = d.today()
    if (!good(a, d, ins, day)) day = day.minusDays(1)
    var n = 0
    while (n < 60 && good(a, d, ins, day)) { n++; day = day.minusDays(1) }
    return n
}

/**
 * What grows in the sky: a tree on the hills for each good day in a row,
 * a flower for each thing done today (one per habit), and birds once your one thing is done.
 */
fun skyLife(a: Answers, d: Days, ins: Insights?): SkyLife {
    return SkyLife(
        trees = goodStreak(a, d, ins).coerceAtMost(9),
        flowers = flowerCount(a, d, ins).coerceAtMost(18),
        birds = if (d.text(Days.ONE_DONE) == "yes") 3 else 0,
    )
}

/** One flower per thing done today, where every habit ticked off is its own flower. */
fun flowerCount(a: Answers, d: Days, ins: Insights?): Int {
    val today = d.today()
    val others = doneThings(a, d, ins, today).count { !it.endsWith("habit") && !it.endsWith("habits") }
    return habitFlowers(d, today) + others
}

/** In plain words, what the sky is showing and why. */
fun skyStory(a: Answers, d: Days, ins: Insights?): String {
    val life = skyLife(a, d, ins)
    val today = doneThings(a, d, ins, d.today())
    val parts = buildList {
        if (life.trees > 0) add(if (life.trees == 1) "1 tree for a good day" else "${life.trees} trees for ${life.trees} good days in a row")
        val n = flowerCount(a, d, ins)
        if (n > 0) add("$n ${if (n == 1) "flower" else "flowers"} for today: ${today.joinToString(", ")}")
        if (life.birds > 0) add("birds because your one thing is done")
    }
    return if (parts.isEmpty()) "Your sky grows with what you do: a flower for each habit and thing done today, trees for good days in a row."
    else "Your sky: " + parts.joinToString("; ") + "."
}
