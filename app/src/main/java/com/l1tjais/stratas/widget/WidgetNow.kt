package com.l1tjais.stratas.widget

import android.content.Context
import com.l1tjais.stratas.data.Answers
import com.l1tjais.stratas.data.Days
import com.l1tjais.stratas.data.Q
import com.l1tjais.stratas.data.habitLog
import com.l1tjais.stratas.habits.status
import com.l1tjais.stratas.ui.home.isLate
import com.l1tjais.stratas.people.dayToday
import com.l1tjais.stratas.people.headline
import com.l1tjais.stratas.people.nudge
import com.l1tjais.stratas.ui.home.parseTime
import com.l1tjais.stratas.ui.setup.Area
import com.l1tjais.stratas.ui.setup.hasArea
import java.time.Duration
import java.time.LocalTime

/** What the widget shows right now. Everything comes from what you saved in Stratas; nothing is made up. */
data class WidgetNow(
    val kind: Kind,
    val kicker: String,
    val title: String,
    val line: String?,
    /** The filled button, if any, and what it does. */
    val main: Button?,
    /** The outlined button, if any. */
    val alt: Button?,
    /** Small one-tap things on the strip at the bottom. */
    val chips: List<Chip>,
    /** A short note on the bottom strip, like how much of your day is left. */
    val info: String?,
) {
    enum class Kind { Setup, Late, Birthday, One, OneDone, Pick }

    data class Button(val text: String, val action: Action, val check: Boolean = false)

    data class Chip(val kind: ChipKind, val text: String, val description: String, val action: Action?, val arg: String? = null)
    enum class ChipKind { Water, Habit, HabitsDone }

    enum class Action { Open, Pick, Done, Undo, BirthdaySeen, Water, Habit }

    companion object {
        fun read(context: Context, now: LocalTime = LocalTime.now()): WidgetNow {
            val a = Answers.get(context)
            val d = Days.get(context)
            if (!a.setupDone) return WidgetNow(
                Kind.Setup, "STRATAS", "Finish setting up Stratas", "Then your one thing for the day shows here.",
                Button("Open Stratas", Action.Open), null, emptyList(), null,
            )
            val wake = parseTime(a[Q.WAKE]) ?: LocalTime.of(7, 0)
            val sleep = parseTime(a[Q.SLEEP]) ?: LocalTime.of(23, 0)
            if (isLate(now, wake, sleep)) return WidgetNow(
                Kind.Late, "BEDTIME", "It's past your bedtime", "Sleep beats scrolling. Everything will still be here tomorrow.",
                null, null, emptyList(), "Sleep well",
            )
            val chips = chips(a, d)
            val info = dayLeft(now, wake, sleep)
            val one = d.text(Days.ONE)
            val oneDone = d.text(Days.ONE_DONE) == "yes"
            val bday = com.l1tjais.stratas.data.Circle.get(context).dayToday(d.today())
            return when {
                bday != null -> WidgetNow(
                    Kind.Birthday, "TODAY", bday.headline(), bday.nudge(),
                    Button("Done", Action.BirthdaySeen, check = true), null, chips, info,
                )
                one != null && !oneDone -> WidgetNow(
                    Kind.One, "YOUR ONE THING", one, "Do this and today counts.",
                    Button("Done", Action.Done, check = true), Button("Change", Action.Pick), chips, info,
                )
                one != null -> WidgetNow(
                    Kind.OneDone, "DONE TODAY", one, "That was the big one. The rest is a bonus.",
                    null, Button("Undo", Action.Undo), chips, info,
                )
                else -> WidgetNow(
                    Kind.Pick, "RIGHT NOW", "Pick today's one thing", "The one thing that matters most. It stays here until it's done.",
                    Button("Pick it", Action.Pick), null, chips, info,
                )
            }
        }

        /** Water if you track health, and your next habit if you track habits. */
        private fun chips(a: Answers, d: Days): List<Chip> = buildList {
            if (a.hasArea(Area.Health)) {
                val goal = a.int(Q.WATER_GOAL) ?: 8
                val n = d.int(Days.WATER) ?: 0
                add(Chip(ChipKind.Water, "+  $n/$goal", "Add a glass of water. $n of $goal glasses today.", Action.Water))
            }
            // The next habit still to do today, by its time if it has one. Days off aren't offered.
            val today = d.today()
            val log = d.habitLog()
            val habits = (com.l1tjais.stratas.data.Habits.current?.forDay(today) ?: emptyList())
                .filter { it.status(today, today, log) != com.l1tjais.stratas.habits.Status.Off }
            if (a.hasArea(Area.Habits) && habits.isNotEmpty()) {
                val done = d.doneHabits()
                val next = habits.filter { it.name !in done }.sortedBy { it.time ?: "99" }.firstOrNull()?.name
                if (next != null) add(Chip(ChipKind.Habit, next, "Tick off $next for today", Action.Habit, next))
                else add(Chip(ChipKind.HabitsDone, "Habits done", "All your habits are done today", null))
            }
        }

        private fun dayLeft(now: LocalTime, wake: LocalTime, sleep: LocalTime): String {
            val total = Duration.between(wake, sleep).let { if (it.isNegative || it.isZero) it.plusHours(24) else it }.toMinutes()
            val gone = Duration.between(wake, now).let { if (it.isNegative) it.plusHours(24) else it }.toMinutes()
            val left = total - gone
            return when {
                left <= 0 || gone >= total -> "Your day is done"
                left < 60 -> "Under an hour left today"
                left < 90 -> "About 1 hour left today"
                else -> "About ${(left + 30) / 60} hours left today"
            }
        }
    }
}
