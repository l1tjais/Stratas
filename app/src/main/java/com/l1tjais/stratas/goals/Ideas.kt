package com.l1tjais.stratas.goals

import com.l1tjais.stratas.data.Goal
import com.l1tjais.stratas.data.GoalKind
import com.l1tjais.stratas.data.Goals
import com.l1tjais.stratas.data.Q
import com.l1tjais.stratas.ui.home.money
import com.l1tjais.stratas.ui.setup.hasArea
import java.time.LocalDate
import kotlin.math.abs
import kotlin.math.ceil

/**
 * A goal Stratas suggests from your answers, ready to add as it is or to change first.
 * [steps] are suggested first steps; you keep the ones you like.
 */
class Idea(val key: String, val goal: Goal, val reason: String, val steps: List<String>)

/** Goals that fit what you told Stratas, leaving out ones you already have. */
fun Sources.ideas(goals: Goals, topApp: String? = null): List<Idea> {
    val a = answers
    val u = Units.of(a)
    val mine = goals.all().filter { it.finished == null }
    // Leave out ideas you already took, and ideas for something you already have a goal for.
    val have = mine.mapNotNull { it.from }.toSet() + mine.mapNotNull { g ->
        when (g.kind) {
            GoalKind.Weight -> "weight"
            GoalKind.Screen -> "screen"
            GoalKind.Walk -> "walk"
            GoalKind.Sleep -> "sleep"
            GoalKind.Money -> "money"
            GoalKind.Touch -> "touch"
            GoalKind.Habit -> g.habit?.let { "habit:$it" }
            else -> null
        }
    }
    val today = LocalDate.now()
    // Ideas only for parts of life that are on; phone time and your 3 months are always yours.
    val health = a.hasArea(com.l1tjais.stratas.ui.setup.Area.Health)
    val list = buildList {
        // Weight: from your latest weight (or your setup answer) to your goal weight, about half a kilo a week.
        val goalW = a.float(Q.GOAL_WEIGHT)
        val nowW = weights().lastOrNull()?.second ?: a.float(Q.WEIGHT)
        if (health && !hideWeight && goalW != null && nowW != null && abs(nowW - goalW) >= 0.5f && goalW >= com.l1tjais.stratas.health.healthyMinKg(a.float(Q.HEIGHT))) {
            val losing = goalW < nowW
            val weeks = com.l1tjais.stratas.health.gentleWeeks(nowW, goalW).toLong().coerceIn(4, 104)
            val g = Goal(title = "Reach ${weightText(if (u.metric) goalW else Math.round(goalW * 2.20462f) / 2.20462f, u)}", kind = GoalKind.Weight, start = nowW, target = goalW, due = today.plusWeeks(weeks), tint = "Rose", from = "weight")
            add(Idea("weight", g, "To your goal weight, at a gentle ${weightText(com.l1tjais.stratas.health.gentlePace(nowW), u)} a week.", if (losing) listOf(
                "Log your weight every Monday morning",
                "Swap one sugary drink a day for water",
                "Walk 20 minutes after dinner, 3 times this week",
                "Plan three days of meals ahead",
            ) else listOf(
                "Log your weight every Monday morning",
                "Add one extra meal or snack with protein each day",
                "Plan three days of meals ahead",
            )))
        }
        // Steps: from what you really walk now to your daily goal.
        val stepsGoal = a.int(Q.STEPS_GOAL)
        val nowSteps = recentSteps()
        if (health && stepsGoal != null && nowSteps != null && stepsGoal - nowSteps >= 500) {
            val g = Goal(title = "${com.l1tjais.stratas.health.stepsWords(stepsGoal)} steps a day", kind = GoalKind.Walk, start = nowSteps, target = stepsGoal.toFloat(), due = today.plusWeeks(8), tint = "Sky", from = "walk")
            add(Idea("walk", g, "You walk about ${com.l1tjais.stratas.health.stepsWords(Math.round(nowSteps))} steps a day now.", listOf(
                "Walk 10 minutes after lunch",
                "Take the stairs once a day",
                "Get off one stop early, or park further away",
            )))
        }
        // Sleep: when sleeping better matters to you and the nights are shorter than your goal.
        val sleepGoal = a.float(Q.SLEEP_GOAL)
        val nowSleep = recentSleep()
        if (health && "Sleep better" in a.list(Q.HEALTH_FOCUS) && sleepGoal != null && nowSleep != null && sleepGoal - nowSleep >= 0.25f) {
            val g = Goal(title = "Sleep ${hours(sleepGoal)} a night", kind = GoalKind.Sleep, start = nowSleep, target = sleepGoal, due = today.plusWeeks(6), tint = "Lavender", from = "sleep")
            add(Idea("sleep", g, "You sleep about ${hours(nowSleep)} a night now.", listOf(
                "Go to bed 15 minutes earlier this week",
                "Charge your phone outside the bedroom",
                "Same wake-up time every day, weekends too",
            )))
        }
        // Phone time: from what you really use now (or your guess) to your goal.
        val goalS = a.float(Q.SCREEN_GOAL)
        val nowS = recentScreen() ?: a.float(Q.SCREEN_NOW)
        if (goalS != null && nowS != null && nowS - goalS >= 0.25f) {
            val g = Goal(title = "Phone time down to ${hours(goalS)} a day", kind = GoalKind.Screen, start = nowS, target = goalS, due = today.plusWeeks(12), tint = "Gold", from = "screen")
            val instead = a.list(Q.INSTEAD).firstOrNull()
            add(Idea("screen", g, if (recentScreen() != null) "You use your phone about ${hours(nowS)} a day now." else "From the phone time you guessed in setup.", listOfNotNull(
                topApp?.let { "Move $it off your home screen" } ?: "Move your most-used app off the home screen",
                "Charge your phone outside the bedroom tonight",
                "No phone for the first 30 minutes after waking up",
                instead?.let { "When you reach for the phone, ${it.lowercase()} instead" },
            )))
        }
        // Saving: three months of your monthly saving.
        val save = a.float(Q.SAVE_GOAL)
        if (a.hasArea(com.l1tjais.stratas.ui.setup.Area.Money) && save != null && save > 0f) {
            val target = save * 3
            val g = Goal(title = "Save ${money(target, u.currency)} in 3 months", kind = GoalKind.Money, start = 0f, target = target, due = today.plusMonths(3), tint = "Gold", from = "money")
            add(Idea("money", g, "Three months of the ${money(save, u.currency)} you'd like to put aside each month.", listOf(
                "Set up an automatic transfer on payday",
                "Write down everything you spend for one week",
                "Cancel one subscription you don't use",
            )))
        }
        // Keeping in touch: when people are a part of life you picked and you've added some.
        val circleNow = circle?.all()?.filter { !it.paused } ?: emptyList()
        if (a.hasArea(com.l1tjais.stratas.ui.setup.Area.People) && circleNow.isNotEmpty()) {
            val nowT = recentTouches()
            val target = maxOf(3f, nowT + 1f).coerceAtMost(14f)
            val g = Goal(title = "In touch ${target.toInt()} times a week", kind = GoalKind.Touch, start = nowT, target = target, due = today.plusWeeks(8), tint = "Rose", from = "touch")
            add(Idea("touch", g, if ("Keep in touch" in a.list(Q.PEOPLE_WISH)) "You said you'd like to keep in touch better." else "Calls, meetups and time together, from the People page.", listOf(
                "Pick the three people you'd most like to see more",
                "Call one of them this week",
                "Plan one meetup this month",
            )))
        }
        // Habits you want to build: make each one stick, 20 days in 6 weeks.
        if (a.hasArea(com.l1tjais.stratas.ui.setup.Area.Habits)) a.list(Q.HABITS_BUILD).take(3).forEach { h ->
            val g = Goal(title = "$h on 20 days", kind = GoalKind.Habit, habit = h, start = 0f, target = 20f, due = today.plusWeeks(6), tint = "Coral", from = "habit:$h")
            add(Idea("habit:$h", g, "A habit you want to build. Ticks from Today count.", listOf(
                "Pick a set time of day for it",
                "Make it tiny: two minutes counts",
                "Do it three days in a row",
            )))
        }
        // Your 3-month picture, broken into steps.
        a[Q.GOAL_3M]?.takeIf { it.isNotBlank() }?.let { text ->
            val g = Goal(title = "My 3 months", kind = GoalKind.Steps, why = text.trim(), due = today.plusMonths(3), tint = "Lavender", from = "3m")
            add(Idea("3m", g, "Your picture of life in 3 months, from setup.", listOf(
                "Pick the one part of it to start with",
                "Write down the very first small step",
                "Tell someone close about it",
                "Look back at it every Sunday",
            )))
        }
    }
    return list.filter { it.key !in have }
}

/** Step ideas when you add a step yourself, so you don't have to come up with one. */
fun Goal.stepIdeas(a: com.l1tjais.stratas.data.Answers): List<String> = when (kind) {
    GoalKind.Weight -> listOf("Log your weight on Monday", "Walk 20 minutes after dinner", "Swap one sugary drink for water", "Cook at home three nights this week", "Plan tomorrow's lunch tonight", "Go to bed 30 minutes earlier")
    GoalKind.Screen -> listOf("Turn off notifications for one app", "Charge the phone outside the bedroom", "Delete one app you don't need", "No phone at meals today", "Grey mode after 9 pm", "Leave the phone in another room for an hour")
    GoalKind.Walk -> listOf("Walk 10 minutes after a meal", "Take the stairs today", "Walk while you're on a call", "Get off one stop early")
    GoalKind.Sleep -> listOf("Bed 15 minutes earlier tonight", "Phone charging outside the bedroom", "No screens for the last half hour", "Same wake-up time all week")
    GoalKind.Moves -> listOf("Pick two days for a workout this week", "Lay out your clothes the night before", "A 10-minute home workout today", "Ask someone to join you")
    GoalKind.Touch -> listOf("Call someone on your walk home", "Invite a friend for coffee this week", "Plan a phone-free dinner together", "Send a photo to family", "Ask someone how their week went")
    GoalKind.Money -> listOf("Move money to savings on payday", "Check your bank balance once this week", "Cancel one subscription", "Cook instead of ordering once", "Sell one thing you don't use")
    GoalKind.Habit -> listOf("Pick a set time for it", "Put what you need for it out the night before", "Do two minutes of it today", "Pair it with something you already do")
    GoalKind.Number, GoalKind.Steps -> emptyList()
} + a.list(Q.INSTEAD).take(2)

/** Smaller versions of a step, for when it has waited a while. No guilt, just an easier way in. */
fun smallerSteps(step: String): List<String> {
    val s = step.trim().trimEnd('.')
    val low = s.replaceFirstChar { it.lowercase() }
    return listOf(
        "Just 5 minutes of: $low",
        "Get ready for it: $low",
        "Write down what would make it easy: $low",
    )
}
