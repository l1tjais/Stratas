package com.l1tjais.stratas.people

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.Year
import java.time.temporal.ChronoUnit

/*
 * The people who matter, and the small things that keep you close: birthdays, other yearly
 * dates, how often you'd like to be in touch, when you last were, notes and plans together.
 * Everything here is plain math on plain data, so it can be tested without a phone.
 * There are no scores for people: a long gap is just a gap, and a short hello is enough.
 */

enum class Relation(val label: String) {
    Partner("Partner"), Family("Family"), Friend("Friend"), Work("Work"), Other("Other");

    /** How often to be in touch, until you change it. A partner you see anyway, so no rhythm by default. */
    val defaultEvery: Int?
        get() = when (this) {
            Partner -> null
            Family -> 14
            Friend -> 21
            Work -> null
            Other -> 30
        }

    companion object {
        fun of(label: String?) = entries.firstOrNull { it.label.equals(label, true) || it.name.equals(label, true) }
    }
}

/** How you were in touch. */
enum class Way(val label: String, val past: String) {
    Call("Call", "called"),
    Message("Message", "messaged"),
    Met("Met up", "met up"),
    Together("Time together", "spent time together"),
    Birthday("Birthday wishes", "wished them a happy birthday");

    companion object {
        /** The ways you pick from when you log it yourself. */
        val logged = listOf(Call, Message, Met, Together)
    }
}

/**
 * A date that comes back every year, like a birthday. The year is optional.
 * Someone born on 29 February is celebrated on 28 February in years without one:
 * a day early is kinder than a day late.
 */
data class YearlyDate(val month: Int, val day: Int, val year: Int? = null) {
    init {
        require(month in 1..12 && day in 1..maxDay(month)) { "Not a date: $month/$day" }
    }

    /** Saved as "1998-04-21", or "--04-21" without a year. */
    fun text(): String = (year?.let { "%04d".format(it) } ?: "-") + "-%02d-%02d".format(month, day)

    /** The day it falls on in [y]. */
    fun on(y: Int): LocalDate =
        if (month == 2 && day == 29 && !Year.isLeap(y.toLong())) LocalDate.of(y, 2, 28) else LocalDate.of(y, month, day)

    /** Its next day, today included. */
    fun next(today: LocalDate): LocalDate {
        val now = on(today.year)
        return if (now.isBefore(today)) on(today.year + 1) else now
    }

    fun inDays(today: LocalDate): Long = ChronoUnit.DAYS.between(today, next(today))

    /** How many years it will be on its next day: the age someone turns, or years together. Null without a year. */
    fun yearsAt(next: LocalDate): Int? = year?.let { next.year - it }?.takeIf { it >= 0 }

    companion object {
        fun maxDay(month: Int) = when (month) { 2 -> 29; 4, 6, 9, 11 -> 30; else -> 31 }

        fun parse(s: String?): YearlyDate? {
            val t = s?.trim() ?: return null
            return runCatching {
                if (t.startsWith("--")) {
                    val (m, d) = t.removePrefix("--").split('-').map { it.toInt() }
                    YearlyDate(m, d)
                } else {
                    val (y, m, d) = t.split('-').map { it.toInt() }
                    // A full date has to be real (no 29 February in 2001), but the day and month still count.
                    val ok = runCatching { LocalDate.of(y, m, d) }.isSuccess
                    YearlyDate(m, d, if (ok && y in 1850..2200) y else null)
                }
            }.getOrNull()
        }
    }
}

/** Another date that matters, like an anniversary or a name day. */
data class Special(val id: String, val label: String, val date: YearlyDate)

enum class NoteKind(val label: String, val plural: String) {
    Gift("Gift idea", "Gift ideas"), Ask("To ask about", "To ask about"), Remember("To remember", "To remember")
}

data class Note(val id: String, val kind: NoteKind, val text: String, val added: LocalDate)

/**
 * Being in touch on a day. [guess] is your own rough answer to "when did you last talk?",
 * so it moves the gap but never counts as something done. [from] ties it to a plan or a
 * birthday, so taking that back takes this back too.
 */
data class Touch(val day: LocalDate, val way: Way, val guess: Boolean = false, val from: String? = null)

data class Person(
    val id: String,
    val name: String,
    val relation: Relation? = null,
    val birthday: YearlyDate? = null,
    /** Days between being in touch that feel right. Null: no rhythm, Stratas never brings it up. */
    val every: Int? = relation?.defaultEvery,
    /** Paused people are never suggested and their dates stay quiet, until you unpause them. */
    val paused: Boolean = false,
    val phone: String? = null,
    val dates: List<Special> = emptyList(),
    val notes: List<Note> = emptyList(),
    val log: List<Touch> = emptyList(),
    val added: LocalDate = LocalDate.now(),
    /** You said you're not sure when you last talked. */
    val unsure: Boolean = false,
    /** The day you said "not today" to reaching out. */
    val skipped: LocalDate? = null,
) {
    val isPartner get() = relation == Relation.Partner
    val lastTouch: LocalDate? get() = log.maxOfOrNull { it.day }
    /** True until you've logged something or said roughly when you last talked. */
    val lastUnknown get() = log.isEmpty() && !unsure

    fun daysSince(today: LocalDate): Long? = lastTouch?.let { ChronoUnit.DAYS.between(it, today).coerceAtLeast(0) }

    /** Has the gap reached the rhythm you chose? Never for paused people or people without a rhythm. */
    fun due(today: LocalDate): Boolean {
        val e = every ?: return false
        if (paused) return false
        val since = daysSince(today) ?: return unsure || ChronoUnit.DAYS.between(added, today) >= e
        return since >= e
    }

    fun touchedOn(day: LocalDate) = log.any { it.day == day && !it.guess }

    fun notes(kind: NoteKind) = notes.filter { it.kind == kind }
}

/** A plan to spend time with someone (or a few people). */
data class Together(
    val id: String,
    val people: List<String>,
    val text: String,
    val day: LocalDate,
    val time: LocalTime? = null,
    val done: Boolean = false,
)

// ---------- Words ----------

/** "today", "yesterday", "5 days ago", "about 3 weeks ago", "about 2 months ago". */
fun gapWords(days: Long, guess: Boolean = false): String {
    val about = if (guess) "about " else ""
    return when {
        days <= 0 -> if (guess) "recently" else "today"
        days == 1L -> if (guess) "recently" else "yesterday"
        days < 7 -> if (guess) "this week" else "$days days ago"
        days < 11 -> "about a week ago"
        days < 25 -> "about ${Math.round(days / 7.0)} weeks ago"
        days < 45 -> "about a month ago"
        days < 330 -> "${about.ifEmpty { "about " }}${Math.round(days / 30.4)} months ago"
        days < 550 -> "about a year ago"
        else -> "over a year ago"
    }
}

/** When you were last in touch, in words, without any judging. */
fun Person.lastWords(today: LocalDate): String {
    val last = log.maxByOrNull { it.day }
    return when {
        last != null -> "In touch " + gapWords(ChronoUnit.DAYS.between(last.day, today).coerceAtLeast(0), last.guess)
        unsure -> "Not sure when you last talked"
        else -> "No contact logged yet"
    }
}

/** A rhythm in words: "Every week", "Every 3 weeks", "Every 2 months". */
fun everyWords(days: Int?): String = when {
    days == null -> "No rhythm"
    days == 1 -> "Every day"
    days < 7 -> "Every $days days"
    days == 7 -> "Every week"
    days % 7 == 0 && days < 60 -> "Every ${days / 7} weeks"
    days == 30 || days == 31 -> "Every month"
    days % 30 == 0 -> "Every ${days / 30} months"
    else -> "Every $days days"
}

/** The rhythms the slider moves through. */
val Rhythms = listOf(3, 7, 14, 21, 30, 60, 90, 180, 365)

/** "in 3 days", "tomorrow", "today", "on Friday", "on 12 March". */
fun whenWords(today: LocalDate, date: LocalDate): String {
    val n = ChronoUnit.DAYS.between(today, date)
    return when {
        n == 0L -> "today"
        n == 1L -> "tomorrow"
        n in 2..6 -> "on " + date.dayOfWeek.getDisplayName(java.time.format.TextStyle.FULL, java.util.Locale.getDefault())
        else -> "in $n days"
    }
}

// ---------- Dates coming up ----------

enum class EventKind { Birthday, Date, Plan }

class Event(
    val kind: EventKind,
    val person: Person?,
    val date: LocalDate,
    val title: String,
    /** Age they turn, or years since, when the year is known. */
    val years: Int? = null,
    val plan: Together? = null,
    val special: Special? = null,
) {
    fun inDays(today: LocalDate) = ChronoUnit.DAYS.between(today, date)
    /** A stable name for this one occurrence, like "bday:ab12:2027-02-28". */
    val key: String get() = when (kind) {
        EventKind.Birthday -> "bday:${person?.id}:$date"
        EventKind.Date -> "date:${special?.id}:$date"
        EventKind.Plan -> "plan:${plan?.id}"
    }
}

/** "Ana's birthday", "Ana turns 30", "Anniversary with Ana, 3 years". */
private fun birthdayTitle(p: Person, years: Int?) = if (years != null && years > 0) "${p.name} turns $years" else "${p.name}'s birthday"

private fun dateTitle(p: Person, s: Special, years: Int?) =
    s.label + " · " + p.name + (years?.takeIf { it > 0 }?.let { ", $it ${if (it == 1) "year" else "years"}" } ?: "")

/**
 * Birthdays, other dates and plans from [today] to [within] days ahead, soonest first.
 * Paused people stay quiet.
 */
fun upcoming(people: List<Person>, plans: List<Together>, today: LocalDate, within: Int = 60): List<Event> = buildList {
    people.filter { !it.paused }.forEach { p ->
        p.birthday?.let { b ->
            val next = b.next(today)
            if (ChronoUnit.DAYS.between(today, next) <= within) add(Event(EventKind.Birthday, p, next, birthdayTitle(p, b.yearsAt(next)), b.yearsAt(next)))
        }
        p.dates.forEach { s ->
            val next = s.date.next(today)
            if (ChronoUnit.DAYS.between(today, next) <= within) add(Event(EventKind.Date, p, next, dateTitle(p, s, s.date.yearsAt(next)), s.date.yearsAt(next), special = s))
        }
    }
    plans.filter { !it.done && !it.day.isBefore(today) && ChronoUnit.DAYS.between(today, it.day) <= within }.forEach { t ->
        val who = t.people.mapNotNull { id -> people.firstOrNull { it.id == id } }
        add(Event(EventKind.Plan, who.firstOrNull(), t.day, t.text + (if (who.isNotEmpty()) " with " + names(who.map { it.name }) else ""), plan = t))
    }
}.sortedWith(compareBy<Event>({ it.date }, { it.plan?.time ?: LocalTime.MIDNIGHT }, { it.kind.ordinal }))

/** Everything on one day. */
fun eventsOn(people: List<Person>, plans: List<Together>, day: LocalDate) =
    upcoming(people, plans, day, 0).filter { it.date == day }

/** "Ana", "Ana and Ben", "Ana, Ben and Cleo". */
fun names(list: List<String>): String = when (list.size) {
    0 -> ""
    1 -> list[0]
    else -> list.dropLast(1).joinToString(", ") + " and " + list.last()
}

/** How many days ahead a birthday or date shows up in Your day: a week for a partner, so there's time for a gift. */
fun leadDays(p: Person?, lead: Int) = if (p?.isPartner == true) maxOf(lead, 7) else lead

/** Birthdays and dates that are close enough to show a heads-up today (not on the day itself). */
fun headsUps(people: List<Person>, today: LocalDate, lead: Int): List<Event> =
    upcoming(people, emptyList(), today, 14).filter { e -> e.inDays(today) in 1..leadDays(e.person, lead).toLong() }

// ---------- Who to reach out to ----------

enum class ReachKind { Birthday, Date, Due, Ask }

/** Today's one suggestion: who, why, and an easy way to do it. */
class Reach(val kind: ReachKind, val person: Person, val way: Way, val line: String, val event: Event? = null) {
    val ask: Note? get() = person.notes(NoteKind.Ask).firstOrNull()
}

/**
 * Picks one person for today. A birthday or anniversary today comes first. Then whoever is
 * furthest past the rhythm you chose, then someone you haven't said "when did you last talk"
 * about yet. Nobody you've paused, nobody you were in touch with today, and nothing new on a day
 * you've said "not today" (birthdays still show).
 */
fun suggest(people: List<Person>, today: LocalDate, now: LocalTime = LocalTime.NOON, done: Set<String> = emptySet()): Reach? {
    val active = people.filter { !it.paused }
    // Birthdays and dates today, until you've wished them.
    eventsOn(active, emptyList(), today).firstOrNull { it.key !in done && it.person != null }?.let { e ->
        val p = e.person!!
        return if (e.kind == EventKind.Birthday) Reach(ReachKind.Birthday, p, if (p.phone != null) Way.Call else Way.Message, birthdayLine(p, e), e)
        else Reach(ReachKind.Date, p, Way.Together, "It's ${e.special?.label?.lowercase() ?: "a special day"} today. Something small together is plenty.", e)
    }
    if (active.any { it.skipped == today }) return null
    val free = active.filter { !it.touchedOn(today) && it.skipped != today }
    free.filter { it.due(today) }
        .maxWithOrNull(compareBy<Person>({ ratio(it, today) }, { it.daysSince(today) ?: Long.MAX_VALUE }))
        ?.let { p -> val w = easyWay(p, today, now); return Reach(ReachKind.Due, p, w, dueLine(w)) }
    free.firstOrNull { it.lastUnknown && it.every != null }?.let { p ->
        return Reach(ReachKind.Ask, p, easyWay(p, today, now), "When were you last in touch? One tap, and Stratas knows when to bring ${p.name} up.")
    }
    return null
}

private fun ratio(p: Person, today: LocalDate): Double {
    val e = p.every ?: return 0.0
    val since = p.daysSince(today) ?: (e + 1L)
    return since.toDouble() / e
}

/**
 * An easy way in, that ends in real contact: a call over a message when you have their number
 * and texted last time, meeting up with friends at the weekend, a quick hello in the middle of
 * a working day.
 */
fun easyWay(p: Person, today: LocalDate, now: LocalTime): Way {
    val last = p.log.filter { !it.guess }.maxByOrNull { it.day }?.way
    val weekend = today.dayOfWeek == DayOfWeek.SATURDAY || today.dayOfWeek == DayOfWeek.SUNDAY || today.dayOfWeek == DayOfWeek.FRIDAY
    val longGap = (p.daysSince(today) ?: 0) >= 2L * (p.every ?: 30)
    return when (p.relation) {
        Relation.Partner -> Way.Together
        Relation.Family -> if (last == Way.Call && weekend) Way.Met else Way.Call
        Relation.Friend -> when {
            weekend || longGap -> Way.Met
            last == Way.Message -> Way.Call
            now.hour in 9..17 -> Way.Message
            else -> Way.Call
        }
        Relation.Work -> if (weekend) Way.Message else Way.Met
        else -> if (last == Way.Message) Way.Call else Way.Message
    }
}

/** What to do, in a line. When you were last in touch shows next to their name, so it isn't repeated here. */
private fun dueLine(w: Way): String {
    val how = when (w) {
        Way.Call -> "A ten-minute call is plenty."
        Way.Message -> "A short hello is enough, and you could ask to meet up."
        Way.Met -> "Ask if they're free for a coffee or a walk."
        Way.Together -> "Plan something small together."
        Way.Birthday -> ""
    }
    return how
}

private fun birthdayLine(p: Person, e: Event): String {
    val gift = p.notes(NoteKind.Gift).firstOrNull()?.text
    return (if (p.phone != null) "A call means more than a message." else "Send them a message from the heart.") +
        (gift?.let { " Your gift idea: $it." } ?: "")
}

// ---------- Counting, for the sky and for goals ----------

/** People you were really in touch with on [day], each counted once however many times. */
fun touchedOn(people: List<Person>, day: LocalDate): List<Person> = people.filter { it.touchedOn(day) }

/** Times in touch from [from] to [to]: one per person per day, so a call and a coffee the same day count once. */
fun touchCount(people: List<Person>, from: LocalDate, to: LocalDate): Int =
    people.sumOf { p -> p.log.filter { !it.guess && !it.day.isBefore(from) && !it.day.isAfter(to) }.map { it.day }.distinct().size }

/** Years and months since a date, like "2 years, 3 months". Null for less than a month. */
fun togetherFor(since: LocalDate, today: LocalDate): String? {
    if (since.isAfter(today)) return null
    val p = java.time.Period.between(since, today)
    val y = p.years
    val m = p.months
    return when {
        y == 0 && m == 0 -> null
        y == 0 -> "$m ${if (m == 1) "month" else "months"}"
        m == 0 -> "$y ${if (y == 1) "year" else "years"}"
        else -> "$y ${if (y == 1) "year" else "years"}, $m ${if (m == 1) "month" else "months"}"
    }
}

/** The date your relationship started, if you added an anniversary with its year. */
fun Person.since(): LocalDate? = dates.firstOrNull { it.label.contains("anniversary", true) || it.label.contains("together", true) }
    ?.date?.let { d -> d.year?.let { y -> runCatching { LocalDate.of(y, d.month, d.day) }.getOrNull() } }
