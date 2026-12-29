package com.l1tjais.stratas.health

import com.l1tjais.stratas.data.Answers
import com.l1tjais.stratas.data.Board
import com.l1tjais.stratas.data.Days
import com.l1tjais.stratas.data.Q
import java.time.LocalDate
import java.time.LocalTime

/*
 * Where health numbers live. What you log yourself and what your phone or watch shares are kept
 * under different names in the same daily store, so neither ever overwrites the other, and each
 * thing is counted once when they're read together:
 *   yours:  "2026-12-29/weight", "steps", "sleep_min", "moves", "meals"
 *   shared: "2026-12-29/hc_weight", "hc_steps", "hc_sleep", "hc_bed", "hc_wake", "hc_moves"
 */

object HealthKeys {
    const val STEPS = "steps"
    const val SLEEP_MIN = "sleep_min"
    const val MOVES = "moves"
    const val MEALS = "meals"
    const val HC_STEPS = "hc_steps"
    const val HC_SLEEP = "hc_sleep"
    const val HC_BED = "hc_bed"
    const val HC_WAKE = "hc_wake"
    const val HC_WEIGHT = "hc_weight"
    const val HC_MOVES = "hc_moves"

    /** Board: parts of the Health page you've hidden. */
    const val HIDDEN = "health_hidden"
    /** Board: "on" when you want calories with your meals. Off unless you turn it on. */
    const val CALORIES = "health_calories"
    /** Board: when the phone's health data was last read, and from which apps. */
    const val LAST_SYNC = "hc_last_sync"
    const val SOURCES = "hc_sources"
    /** Board: "yes" once you've asked Stratas to fill things in by itself. */
    const val LINKED = "hc_linked"
}

/** The parts of health you can hide. Hiding weight hides it everywhere: Today, the plus button, goal ideas. */
enum class HealthPart(val label: String) {
    Weight("Weight"), Today("Today's rings"), Food("Food"), Moves("Moving"), Sleep("Sleep"), Steps("Steps"), Water("Water")
}

fun Board.healthHidden(p: HealthPart) = p.name in list(HealthKeys.HIDDEN)
fun Board.setHealthHidden(p: HealthPart, hide: Boolean) {
    val now = list(HealthKeys.HIDDEN)
    setList(HealthKeys.HIDDEN, if (hide) (now + p.name).distinct() else now - p.name)
}
val Board.caloriesOn get() = this[HealthKeys.CALORIES] == "on"

// ---------- Reading a day ----------

/** Steps on a day: from your phone or watch when it has them, else what you typed. */
fun Days.steps(day: LocalDate = today()): Int? = int(HealthKeys.HC_STEPS, day) ?: int(HealthKeys.STEPS, day)
fun Days.stepsShared(day: LocalDate = today()) = int(HealthKeys.HC_STEPS, day) != null

/** Minutes slept the night before [day]. What you typed wins: you know best how you slept. */
fun Days.sleepMinutes(day: LocalDate = today()): Int? = int(HealthKeys.SLEEP_MIN, day) ?: int(HealthKeys.HC_SLEEP, day)
fun Days.sleepShared(day: LocalDate = today()) = int(HealthKeys.SLEEP_MIN, day) == null && int(HealthKeys.HC_SLEEP, day) != null

/** Weights you typed yourself, by day. */
fun Days.myWeights(): Map<LocalDate, Float> = weightKeys(Days.WEIGHT)
fun Days.sharedWeights(): Map<LocalDate, Float> = weightKeys(HealthKeys.HC_WEIGHT)

private fun Days.weightKeys(what: String): Map<LocalDate, Float> = values.entries
    .filter { it.key.endsWith("/$what") }
    .mapNotNull { e -> runCatching { LocalDate.parse(e.key.substringBefore('/')) to e.value.toFloat() }.getOrNull() }
    .toMap()

private fun Map<String, String>.toMove(shared: Boolean): Move? {
    val min = this["min"]?.toIntOrNull()?.takeIf { it > 0 } ?: return null
    return Move(this["type"] ?: "Workout", min, this["time"]?.let { runCatching { LocalTime.parse(it) }.getOrNull() }, shared)
}

fun Days.myMoves(day: LocalDate = today()) = records(key(HealthKeys.MOVES, day)).mapNotNull { it.toMove(false) }
fun Days.sharedMoves(day: LocalDate = today()) = records(key(HealthKeys.HC_MOVES, day)).mapNotNull { it.toMove(true) }

/** Every move on a day, each counted once. */
fun Days.moves(day: LocalDate = today()): List<Move> = mergeMoves(sharedMoves(day), myMoves(day))

fun Days.addMove(m: Move, day: LocalDate = today()) {
    val now = records(key(HealthKeys.MOVES, day))
    setRecords(key(HealthKeys.MOVES, day), now + buildMap {
        put("type", m.type); put("min", m.minutes.toString()); m.time?.let { put("time", it.toString().take(5)) }
    })
}

fun Days.removeMyMove(index: Int, day: LocalDate = today()) {
    val now = records(key(HealthKeys.MOVES, day))
    if (index in now.indices) setRecords(key(HealthKeys.MOVES, day), now.filterIndexed { i, _ -> i != index })
}

/** A meal: which one, what kind, and calories only if you turned them on and typed them. */
data class Meal(val meal: String, val kind: String, val kcal: Int? = null)

fun Days.meals(day: LocalDate = today()) = records(key(HealthKeys.MEALS, day)).map { Meal(it["meal"] ?: "Meal", it["kind"] ?: "", it["kcal"]?.toIntOrNull()) }

fun Days.addMeal(m: Meal, day: LocalDate = today()) =
    setRecords(key(HealthKeys.MEALS, day), records(key(HealthKeys.MEALS, day)) + buildMap {
        put("meal", m.meal); put("kind", m.kind); m.kcal?.let { put("kcal", it.toString()) }
    })

fun Days.removeMeal(index: Int, day: LocalDate = today()) {
    val now = records(key(HealthKeys.MEALS, day))
    if (index in now.indices) setRecords(key(HealthKeys.MEALS, day), now.filterIndexed { i, _ -> i != index })
}

// ---------- Goals from your answers ----------

fun Answers.stepsGoal() = int(Q.STEPS_GOAL) ?: 8000
fun Answers.sleepGoalMinutes() = Math.round((float(Q.SLEEP_GOAL) ?: 8f) * 60)
fun Answers.waterGoal() = int(Q.WATER_GOAL) ?: 8

fun Days.stepsHit(a: Answers, day: LocalDate) = (steps(day) ?: 0) >= a.stepsGoal()
/** A night counts as enough sleep within a quarter of an hour of your goal. */
fun Days.sleepHit(a: Answers, day: LocalDate) = sleepMinutes(day)?.let { it >= a.sleepGoalMinutes() - 15 } == true

// ---------- Habits that tick themselves ----------

private val moveWords = listOf("workout", "exercise", "gym", "train", "run", "jog", "walk", "yoga", "swim", "bike", "cycl", "sport", "stretch", "pilates", "lift", "move", "active")

/** Which of your habits a move or reaching your steps can tick off by itself. */
fun autoHabitFor(habit: String, moved: Boolean, stepsHit: Boolean): Boolean {
    val h = habit.lowercase()
    if ("step" in h) return stepsHit
    return moved && moveWords.any { it in h }
}

/**
 * Ticks off habits like "Exercise" or "10k steps" when today's moves or steps show they're done.
 * Only ever adds a tick, and only once a day: if you untick it, it stays unticked.
 */
fun autoTickHabits(a: Answers, d: Days, day: LocalDate = d.today()) {
    val moved = d.moves(day).isNotEmpty()
    val hit = d.stepsHit(a, day)
    if (!moved && !hit) return
    val already = d.list(d.key("habits_auto", day))
    val done = d.doneHabits(day)
    val add = a.list(Q.HABITS_BUILD).filter { it !in already && it !in done && autoHabitFor(it, moved, hit) }
    if (add.isEmpty()) return
    d.setList(d.key(Days.HABITS, day), done + add)
    d.setList(d.key("habits_auto", day), already + add)
}
