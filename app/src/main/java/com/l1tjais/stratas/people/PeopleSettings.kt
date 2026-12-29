package com.l1tjais.stratas.people

import com.l1tjais.stratas.data.Board
import com.l1tjais.stratas.data.Circle
import java.time.LocalDate

/** The parts of the People page you can hide. */
enum class PeoplePart(val label: String) {
    Reach("Who to reach out to"), Partner("You and your partner"), Coming("Coming up"), Ideas("Ideas for time together"), List("Your people")
}

object PeopleKeys {
    const val HIDDEN = "people_hidden"
    /** Days ahead that birthdays and dates show up in Your day. */
    const val LEAD = "people_lead"
    /** "off" when Today's main card shouldn't suggest reaching out. */
    const val ON_TODAY = "people_on_today"
}

fun Board.peopleHidden(p: PeoplePart) = p.name in list(PeopleKeys.HIDDEN)
fun Board.setPeopleHidden(p: PeoplePart, hide: Boolean) {
    val now = list(PeopleKeys.HIDDEN)
    setList(PeopleKeys.HIDDEN, if (hide) (now + p.name).distinct() else now - p.name)
}

val Board.peopleLead: Int get() = this[PeopleKeys.LEAD]?.toIntOrNull()?.coerceIn(1, 14) ?: 3
val Board.reachOnToday: Boolean get() = this[PeopleKeys.ON_TODAY] != "off" && !peopleHidden(PeoplePart.Reach)

/** Birthdays and dates you've already marked today, so the suggestion moves on. */
fun Circle.doneKeys(): Set<String> = list(Circle.DONE).toSet()

/** Today's suggestion, as every screen sees it. */
fun Circle.today(day: LocalDate, now: java.time.LocalTime = java.time.LocalTime.now()): Reach? = suggest(all(), day, now, doneKeys())

/** Who you were really in touch with on [day], each once. */
fun Circle.touched(day: LocalDate) = touchedOn(all(), day)

/** A birthday or other date today that you haven't marked yet: the first one, if there are several. */
fun Circle.dayToday(day: LocalDate): Event? =
    eventsOn(all(), emptyList(), day).firstOrNull { it.kind != EventKind.Plan && it.person != null && !isDone(it.key) }

/** Wished them, or celebrated: counts as being in touch. */
fun Circle.markDay(e: Event, day: LocalDate, done: Boolean = true) =
    markDone(e.key, e.person?.id, if (e.kind == EventKind.Birthday) Way.Birthday else Way.Together, day, done)

/** "It's Ana's birthday", "Your anniversary with Ana", "Ana's name day". */
fun Event.headline(): String {
    val name = person?.name ?: ""
    return when (kind) {
        EventKind.Birthday -> "It's $name's birthday"
        EventKind.Date -> special?.label?.let { l -> if (l.contains("anniversary", true)) "Your anniversary with $name" else "$name's ${l.replaceFirstChar { it.lowercase() }}" } ?: title
        EventKind.Plan -> title
    }
}

/** What to do about it, in a line: a call over a message, and the gift idea you saved. */
fun Event.nudge(): String {
    val p = person
    val gift = p?.notes(NoteKind.Gift)?.firstOrNull()?.text
    return when (kind) {
        EventKind.Birthday -> (years?.takeIf { it > 0 }?.let { "They turn $it. " } ?: "") +
            (if (p?.phone != null) "A call means more than a message." else "Call them, or send a message from the heart.") +
            (gift?.let { " Your gift idea: $it." } ?: "")
        EventKind.Date -> (years?.takeIf { it > 0 }?.let { "$it ${if (it == 1) "year" else "years"}. " } ?: "") + "Something small together is plenty."
        EventKind.Plan -> ""
    }
}
