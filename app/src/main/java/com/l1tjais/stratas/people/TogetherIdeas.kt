package com.l1tjais.stratas.people

import java.time.LocalDate
import java.time.Month

/** How long you have. */
enum class FreeTime(val label: String) { Hour("An hour"), Evening("An evening"), Day("A whole day") }

/** What it costs. Most ideas cost little or nothing. */
enum class Cost(val label: String) { Free("Free"), Little("A little"), Treat("A treat") }

enum class Season { Spring, Summer, Autumn, Winter }

/** Northern seasons, by month. */
fun seasonOf(day: LocalDate): Season = when (day.month) {
    Month.DECEMBER, Month.JANUARY, Month.FEBRUARY -> Season.Winter
    Month.MARCH, Month.APRIL, Month.MAY -> Season.Spring
    Month.JUNE, Month.JULY, Month.AUGUST -> Season.Summer
    else -> Season.Autumn
}

/**
 * Something to do together, away from screens. [partner] ideas are only offered for a partner;
 * the rest fit anyone: family, friends, a partner too. [seasons] empty means any time of year.
 */
class Idea(val text: String, val span: FreeTime, val cost: Cost, val seasons: Set<Season> = emptySet(), val partner: Boolean = false) {
    fun fits(s: Season) = seasons.isEmpty() || s in seasons
}

private val notWinter = setOf(Season.Spring, Season.Summer, Season.Autumn)
private val cold = setOf(Season.Autumn, Season.Winter)
private val warm = setOf(Season.Spring, Season.Summer)

val TogetherIdeas = listOf(
    // An hour
    Idea("A walk somewhere you've never been", FreeTime.Hour, Cost.Free, notWinter),
    Idea("Coffee and a slow walk", FreeTime.Hour, Cost.Little),
    Idea("Watch the sunset with something warm to drink", FreeTime.Hour, Cost.Free, notWinter),
    Idea("Hot chocolate and a winter walk", FreeTime.Hour, Cost.Little, setOf(Season.Winter)),
    Idea("A bike ride, just around the area", FreeTime.Hour, Cost.Free, notWinter),
    Idea("Look through old photos together", FreeTime.Hour, Cost.Free),
    Idea("Teach each other something small", FreeTime.Hour, Cost.Free),
    Idea("Have them over for tea", FreeTime.Hour, Cost.Little),
    Idea("A call while you both go for a walk", FreeTime.Hour, Cost.Free),
    Idea("Plant something together, even a pot of herbs", FreeTime.Hour, Cost.Little, setOf(Season.Spring)),
    Idea("Snowball fight or a sledge, if there's snow", FreeTime.Hour, Cost.Free, setOf(Season.Winter)),
    Idea("Breakfast in bed", FreeTime.Hour, Cost.Little, partner = true),
    Idea("Write each other a short letter and swap", FreeTime.Hour, Cost.Free, partner = true),
    Idea("Plan your next trip together, on paper", FreeTime.Hour, Cost.Free, partner = true),
    // An evening
    Idea("Cook a meal together", FreeTime.Evening, Cost.Little),
    Idea("Dinner with both phones in another room", FreeTime.Evening, Cost.Free),
    Idea("A board game or card game night", FreeTime.Evening, Cost.Free),
    Idea("Bake something together", FreeTime.Evening, Cost.Little, cold),
    Idea("A picnic in the park", FreeTime.Evening, Cost.Little, warm),
    Idea("Stargazing with a blanket", FreeTime.Evening, Cost.Free, setOf(Season.Summer, Season.Autumn)),
    Idea("A puzzle and a pot of tea", FreeTime.Evening, Cost.Little, cold),
    Idea("A museum or gallery", FreeTime.Evening, Cost.Little),
    Idea("Play a sport together: bowling, tennis, a kick-about", FreeTime.Evening, Cost.Little),
    Idea("Ice skating", FreeTime.Evening, Cost.Little, setOf(Season.Winter)),
    Idea("An autumn walk, then soup at home", FreeTime.Evening, Cost.Little, setOf(Season.Autumn)),
    Idea("Live music or a small concert", FreeTime.Evening, Cost.Treat),
    Idea("Try a restaurant you've never been to", FreeTime.Evening, Cost.Treat),
    Idea("Cook their childhood favorite", FreeTime.Evening, Cost.Little, partner = true),
    Idea("A spa evening at home: bath, candles, no phones", FreeTime.Evening, Cost.Little, cold, partner = true),
    Idea("Dance in the kitchen to the songs from when you met", FreeTime.Evening, Cost.Free, partner = true),
    // A whole day
    Idea("A hike with a packed lunch", FreeTime.Day, Cost.Little, notWinter),
    Idea("A market morning, then cook what you found", FreeTime.Day, Cost.Little, notWinter),
    Idea("A day at a lake or the sea", FreeTime.Day, Cost.Little, setOf(Season.Summer)),
    Idea("Pick berries or apples at a farm", FreeTime.Day, Cost.Little, setOf(Season.Summer, Season.Autumn)),
    Idea("Volunteer together for a morning", FreeTime.Day, Cost.Free),
    Idea("A day trip to a town you haven't seen", FreeTime.Day, Cost.Treat),
    Idea("A slow day at home: no plans, no phones", FreeTime.Day, Cost.Free, partner = true),
    Idea("A night away somewhere close", FreeTime.Day, Cost.Treat, partner = true),
)

/**
 * Ideas that fit the season, the time you have and what you'd like to spend, in an order that
 * changes each day. [shift] moves to the next ones. With [cost] null, cheap and free come first.
 */
fun ideasFor(day: LocalDate, forPartner: Boolean, span: FreeTime?, cost: Cost?, shift: Int = 0, n: Int = 1): List<Idea> {
    val s = seasonOf(day)
    val fit = TogetherIdeas.filter { (forPartner || !it.partner) && it.fits(s) && (span == null || it.span == span) && (cost == null || it.cost == cost) }
        .ifEmpty { TogetherIdeas.filter { (forPartner || !it.partner) && it.fits(s) && (span == null || it.span == span) } }
    if (fit.isEmpty()) return emptyList()
    // A fixed shuffle for the day, so the idea stays the same all day until you ask for another.
    val rnd = java.util.Random(day.toEpochDay() * 31 + if (forPartner) 7 else 0)
    val order = fit.sortedBy { if (cost == null && it.cost == Cost.Treat) 1 else 0 }.let { list ->
        val cheap = list.filter { cost != null || it.cost != Cost.Treat }.shuffled(rnd)
        val treats = list.filter { cost == null && it.cost == Cost.Treat }.shuffled(rnd)
        cheap + treats
    }
    return List(minOf(n, order.size)) { i -> order[(shift + i).mod(order.size)] }
}
