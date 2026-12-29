package com.l1tjais.stratas.habits

/**
 * Ready-made habits, each with a tiny first version so day one is easy. Picked to fit what you
 * said in setup; the ones you already have are left out.
 */
data class HabitIdea(
    val name: String,
    val small: String,
    val kind: HabitKind = HabitKind.Build,
    val schedule: Schedule = Schedule.Daily,
    val target: Float? = null,
    val unit: String = "",
    val why: String,
    /** Words from your setup answers that make this idea a good fit. */
    val fits: List<String> = emptyList(),
)

val HabitIdeas = listOf(
    HabitIdea("Read", "One page", target = 10f, unit = "pages", why = "Ten pages a day is about a book a month.", fits = listOf("read", "learn")),
    HabitIdea("Walk", "Around the block", target = 20f, unit = "min", why = "The easiest way to move more, and it clears your head.", fits = listOf("walk", "move more", "lose weight", "exercise")),
    HabitIdea("Stretch", "One minute after waking", target = 5f, unit = "min", why = "Small, and you feel it the same day.", fits = listOf("stretch", "health")),
    HabitIdea("Exercise", "Ten squats", schedule = Schedule(perWeek = 3), why = "Three times a week is plenty to start.", fits = listOf("exercise", "lose weight", "move more", "gym")),
    HabitIdea("Water first thing", "One glass before your phone", why = "Starts the day with something good instead of a screen.", fits = listOf("water", "health")),
    HabitIdea("Meditate", "Three slow breaths", target = 5f, unit = "min", why = "A calmer head, in minutes.", fits = listOf("meditate", "calm", "stress", "anxious")),
    HabitIdea("Journal", "One line about today", why = "Helps you notice good days.", fits = listOf("journal", "present", "happier")),
    HabitIdea("Cook at home", "One simple meal", schedule = Schedule(perWeek = 4), why = "Cheaper and healthier than takeaway.", fits = listOf("cook", "money", "junk food", "lose weight")),
    HabitIdea("Tidy up", "Clear one surface", target = 10f, unit = "min", why = "Ten minutes a day keeps the big clean away.", fits = listOf("tidy")),
    HabitIdea("Learn something", "Five minutes of a lesson", target = 15f, unit = "min", why = "Better than scrolling, and it adds up.", fits = listOf("learn", "scrolling", "boredom")),
    HabitIdea("Phone out of the bedroom", "Charge it in another room", HabitKind.Cut, why = "The simplest fix for scrolling in bed and late nights.", fits = listOf("scrolling in bed", "late nights", "can't sleep", "sleep better")),
    HabitIdea("No phone for the first 30 minutes", "Get dressed before you look", HabitKind.Cut, why = "Your morning stays yours.", fits = listOf("first thing", "pure habit", "notification", "morning")),
    HabitIdea("Less gaming", "Stop at the end of one match", HabitKind.Cut, why = "Keep the fun, lose the lost evenings.", fits = listOf("gaming")),
    HabitIdea("No junk food", "Swap one snack for fruit", HabitKind.Cut, why = "One swap at a time is how it sticks.", fits = listOf("junk food", "lose weight")),
    HabitIdea("No impulse buys", "Wait a day before you buy", HabitKind.Cut, why = "Most of the urge is gone by tomorrow.", fits = listOf("impulse buying", "money")),
    HabitIdea("In bed on time", "Lights out at your bedtime", why = "Sleep makes every other habit easier.", fits = listOf("late nights", "sleep better", "wake up early", "can't sleep")),
)

/**
 * The best few ideas for you: ones that fit your answers first, never ones you already have.
 * [said] is everything you picked in setup, in lower case.
 */
fun ideasFor(said: List<String>, have: Collection<String>, dismissed: Collection<String>, n: Int = 4): List<HabitIdea> {
    val haveLower = have.map { it.lowercase() }.toSet()
    val free = HabitIdeas.filter { it.name.lowercase() !in haveLower && it.name !in dismissed }
    // Longer, more exact matches count for more: "scrolling in bed" beats "scrolling".
    val score = { i: HabitIdea -> i.fits.filter { f -> said.any { f in it } }.sumOf { it.length } }
    return free.sortedByDescending(score).take(n)
}
