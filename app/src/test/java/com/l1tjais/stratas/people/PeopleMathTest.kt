package com.l1tjais.stratas.people

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime

class PeopleMathTest {
    private fun d(y: Int, m: Int, day: Int) = LocalDate.of(y, m, day)
    private fun person(name: String, rel: Relation? = Relation.Friend, birthday: String? = null, every: Int? = rel?.defaultEvery, log: List<Touch> = emptyList(), added: LocalDate = d(2026, 1, 1), dates: List<Special> = emptyList()) =
        Person(name.lowercase(), name, rel, YearlyDate.parse(birthday), every, log = log, added = added, dates = dates)

    // ---------- Yearly dates ----------

    @Test fun parsesWithAndWithoutYear() {
        assertEquals(YearlyDate(4, 21, 1998), YearlyDate.parse("1998-04-21"))
        assertEquals(YearlyDate(4, 21, null), YearlyDate.parse("--04-21"))
        assertEquals("--04-21", YearlyDate(4, 21).text())
        assertEquals("1998-04-21", YearlyDate(4, 21, 1998).text())
        assertNull(YearlyDate.parse("--02-30"))
        assertNull(YearlyDate.parse("nonsense"))
        assertNull(YearlyDate.parse(null))
    }

    @Test fun impossibleFullDateKeepsDayAndDropsYear() {
        // 29 February 2001 never happened: keep the day, forget the year.
        assertEquals(YearlyDate(2, 29, null), YearlyDate.parse("2001-02-29"))
        assertEquals(YearlyDate(2, 29, 2000), YearlyDate.parse("2000-02-29"))
    }

    @Test fun leapDayBirthdayIsOn28FebruaryInOtherYears() {
        val b = YearlyDate(2, 29, 2000)
        assertEquals(d(2027, 2, 28), b.next(d(2027, 1, 10)))
        assertEquals(d(2028, 2, 29), b.next(d(2028, 1, 10)))
        // On 28 February 2027 it's today; the next day it jumps to 29 February 2028.
        assertEquals(0L, b.inDays(d(2027, 2, 28)))
        assertEquals(d(2028, 2, 29), b.next(d(2027, 3, 1)))
        // In a leap year, 28 February is the day before, not the birthday.
        assertEquals(1L, b.inDays(d(2028, 2, 28)))
        assertEquals(27, b.yearsAt(b.next(d(2027, 1, 1))))
        assertEquals(28, b.yearsAt(b.next(d(2028, 1, 1))))
    }

    @Test fun birthdayWithoutYearHasNoAge() {
        val b = YearlyDate(3, 5)
        assertEquals(d(2027, 3, 5), b.next(d(2026, 12, 29)))
        assertNull(b.yearsAt(b.next(d(2026, 12, 29))))
    }

    @Test fun acrossTheNewYear() {
        val b = YearlyDate(1, 2, 1990)
        val today = d(2026, 12, 30)
        assertEquals(d(2027, 1, 2), b.next(today))
        assertEquals(3L, b.inDays(today))
        // They turn the age of the coming year, not this one.
        assertEquals(37, b.yearsAt(b.next(today)))
        // New Year's Eve itself, and a birthday on 31 December.
        assertEquals(0L, YearlyDate(12, 31).inDays(d(2026, 12, 31)))
        assertEquals(364L, YearlyDate(12, 30).inDays(d(2026, 12, 31)))
    }

    @Test fun birthdayTodayAndYesterday() {
        val b = YearlyDate(12, 29, 2000)
        assertEquals(0L, b.inDays(d(2026, 12, 29)))
        assertEquals(26, b.yearsAt(b.next(d(2026, 12, 29))))
        assertEquals(d(2027, 12, 29), b.next(d(2026, 12, 30)))
    }

    @Test fun bornInTheFutureHasNoAge() {
        assertNull(YearlyDate(5, 1, 2030).yearsAt(d(2027, 5, 1)))
    }

    // ---------- Coming up ----------

    @Test fun upcomingIsSortedAndSkipsPaused() {
        val today = d(2026, 12, 29)
        val ana = person("Ana", birthday = "--01-05")
        val ben = person("Ben", birthday = "1990-12-31")
        val cleo = person("Cleo", birthday = "--12-30").copy(paused = true)
        val plan = Together("p1", listOf("ana"), "Dinner", d(2027, 1, 2), LocalTime.of(19, 0))
        val list = upcoming(listOf(ana, ben, cleo), listOf(plan), today)
        assertEquals(listOf("Ben turns 36", "Dinner with Ana", "Ana's birthday"), list.map { it.title })
        assertEquals(listOf(2L, 4L, 7L), list.map { it.inDays(today) })
    }

    @Test fun eventKeysDifferEachYear() {
        val ana = person("Ana", birthday = "--01-05")
        val a = upcoming(listOf(ana), emptyList(), d(2026, 12, 29)).single()
        val b = upcoming(listOf(ana), emptyList(), d(2027, 12, 29)).single()
        assertTrue(a.key != b.key)
    }

    @Test fun anniversaryCountsYears() {
        val today = d(2026, 12, 29)
        val ana = person("Ana", Relation.Partner, dates = listOf(Special("s", "Anniversary", YearlyDate(1, 10, 2023))))
        val e = upcoming(listOf(ana), emptyList(), today).single()
        assertEquals(EventKind.Date, e.kind)
        assertEquals(4, e.years)
        assertEquals("Anniversary · Ana, 4 years", e.title)
        assertEquals(d(2023, 1, 10), ana.since())
        assertEquals("3 years, 11 months", togetherFor(ana.since()!!, today))
    }

    @Test fun headsUpsComeEarlierForAPartner() {
        val today = d(2026, 12, 29)
        val ana = person("Ana", Relation.Partner, birthday = "--01-04")
        val ben = person("Ben", birthday = "--01-04")
        val cleo = person("Cleo", birthday = "--12-31")
        val ups = headsUps(listOf(ana, ben, cleo), today, 3)
        assertEquals(listOf("Cleo's birthday", "Ana's birthday"), ups.map { it.title })
        // Not on the day itself: that's the birthday, not a heads-up.
        assertTrue(headsUps(listOf(person("Dan", birthday = "--12-29")), today, 3).isEmpty())
    }

    @Test fun plansDoneOrPastLeaveComingUp() {
        val today = d(2026, 12, 29)
        val plans = listOf(
            Together("a", listOf("x"), "Old", d(2026, 12, 20)),
            Together("b", listOf("x"), "Done", d(2026, 12, 30), done = true),
            Together("c", listOf("x"), "Walk", d(2026, 12, 30)),
        )
        assertEquals(listOf("Walk"), upcoming(emptyList(), plans, today).map { it.title })
    }

    // ---------- Who to reach out to ----------

    @Test fun mostOverdueComesFirst() {
        val today = d(2026, 12, 29)
        val ana = person("Ana", every = 7, log = listOf(Touch(d(2026, 12, 15), Way.Call)))   // 2x the rhythm
        val ben = person("Ben", every = 30, log = listOf(Touch(d(2026, 11, 14), Way.Call)))  // 1.5x
        val cleo = person("Cleo", every = 30, log = listOf(Touch(d(2026, 12, 20), Way.Call))) // not yet
        val r = suggest(listOf(ben, ana, cleo), today)
        assertEquals("Ana", r?.person?.name)
        assertEquals(ReachKind.Due, r?.kind)
    }

    @Test fun nobodyPausedOrWithoutRhythmOrTouchedToday() {
        val today = d(2026, 12, 29)
        val old = listOf(Touch(d(2026, 1, 1), Way.Call))
        assertNull(suggest(listOf(person("Ana", every = 7, log = old).copy(paused = true)), today))
        assertNull(suggest(listOf(person("Ben", every = null, log = old)), today))
        assertNull(suggest(listOf(person("Cleo", every = 7, log = old + Touch(today, Way.Message))), today))
    }

    @Test fun notTodayQuietsNewSuggestionsButNotBirthdays() {
        val today = d(2026, 12, 29)
        val old = listOf(Touch(d(2026, 1, 1), Way.Call))
        val ana = person("Ana", every = 7, log = old).copy(skipped = today)
        val ben = person("Ben", every = 7, log = old)
        assertNull(suggest(listOf(ana, ben), today))
        val cleo = person("Cleo", birthday = "--12-29")
        assertEquals(ReachKind.Birthday, suggest(listOf(ana, ben, cleo), today)?.kind)
        // Tomorrow it's back.
        assertNotNull(suggest(listOf(ana, ben), today.plusDays(1)))
    }

    @Test fun birthdayWishedMovesOn() {
        val today = d(2026, 12, 29)
        val cleo = person("Cleo", birthday = "--12-29", every = null)
        val r = suggest(listOf(cleo), today)!!
        assertEquals(ReachKind.Birthday, r.kind)
        assertNull(suggest(listOf(cleo), today, done = setOf(r.event!!.key)))
    }

    @Test fun guessesMoveTheGapButNeverCount() {
        val today = d(2026, 12, 29)
        val ana = person("Ana", every = 14, log = listOf(Touch(today.minusDays(3), Way.Message, guess = true)))
        assertFalse(ana.due(today))
        assertFalse(ana.touchedOn(today.minusDays(3)))
        assertEquals(0, touchCount(listOf(ana), today.minusDays(6), today))
        assertEquals("In touch this week", ana.lastWords(today))
    }

    @Test fun unknownLastContactAsksOnceThenNotSureIsDue() {
        val today = d(2026, 12, 29)
        val ana = person("Ana", every = 21, added = today)
        assertEquals(ReachKind.Ask, suggest(listOf(ana), today)?.kind)
        assertEquals(ReachKind.Due, suggest(listOf(ana.copy(unsure = true)), today)?.kind)
    }

    @Test fun easyWayEndsInRealContact() {
        val sat = d(2027, 1, 2)
        val mon = d(2027, 1, 4)
        val friend = person("Ana", log = listOf(Touch(mon.minusDays(25), Way.Message)))
        assertEquals(Way.Met, easyWay(friend, sat, LocalTime.of(11, 0)))
        assertEquals(Way.Call, easyWay(friend, mon, LocalTime.of(19, 0)))
        assertEquals(Way.Call, easyWay(person("Mum", Relation.Family), mon, LocalTime.of(12, 0)))
        assertEquals(Way.Together, easyWay(person("Ana", Relation.Partner), mon, LocalTime.of(12, 0)))
    }

    // ---------- Counting ----------

    @Test fun eachPersonCountsOncePerDay() {
        val day = d(2026, 12, 29)
        val ana = person("Ana", log = listOf(Touch(day, Way.Call), Touch(day, Way.Together, from = "plan:x"), Touch(day.minusDays(2), Way.Message)))
        val ben = person("Ben", log = listOf(Touch(day, Way.Met)))
        assertEquals(3, touchCount(listOf(ana, ben), day.minusDays(6), day))
        assertEquals(2, touchedOn(listOf(ana, ben), day).size)
        assertEquals(0, touchCount(listOf(ana, ben), day.plusDays(1), day.plusDays(7)))
    }

    // ---------- Words ----------

    @Test fun gapWordsAreGentle() {
        assertEquals("today", gapWords(0))
        assertEquals("yesterday", gapWords(1))
        assertEquals("5 days ago", gapWords(5))
        assertEquals("about a week ago", gapWords(8))
        assertEquals("about 3 weeks ago", gapWords(20))
        assertEquals("about a month ago", gapWords(35))
        assertEquals("about 3 months ago", gapWords(92))
        assertEquals("over a year ago", gapWords(800))
    }

    @Test fun rhythmWords() {
        assertEquals("No rhythm", everyWords(null))
        assertEquals("Every week", everyWords(7))
        assertEquals("Every 3 weeks", everyWords(21))
        assertEquals("Every month", everyWords(30))
        assertEquals("Every 3 months", everyWords(90))
        assertEquals("Every 12 months", everyWords(360))
    }

    @Test fun namesInASentence() {
        assertEquals("Ana", names(listOf("Ana")))
        assertEquals("Ana and Ben", names(listOf("Ana", "Ben")))
        assertEquals("Ana, Ben and Cleo", names(listOf("Ana", "Ben", "Cleo")))
    }

    // ---------- Ideas ----------

    @Test fun ideasFitSeasonTimeAndCost() {
        val winter = d(2026, 12, 29)
        val all = ideasFor(winter, forPartner = false, span = null, cost = null, n = 100)
        assertTrue(all.none { it.partner })
        assertTrue(all.all { it.fits(Season.Winter) })
        assertTrue(all.none { "picnic" in it.text.lowercase() })
        // Free and cheap first, treats last.
        val firstTreat = all.indexOfFirst { it.cost == Cost.Treat }
        assertTrue(firstTreat < 0 || all.drop(firstTreat).all { it.cost == Cost.Treat })
        val free = ideasFor(winter, true, FreeTime.Evening, Cost.Free, n = 100)
        assertTrue(free.isNotEmpty() && free.all { it.cost == Cost.Free && it.span == FreeTime.Evening })
        // The same idea all day, a different one when you ask for another.
        assertEquals(ideasFor(winter, true, null, null)[0].text, ideasFor(winter, true, null, null)[0].text)
        assertTrue(ideasFor(winter, true, null, null, 0)[0].text != ideasFor(winter, true, null, null, 1)[0].text)
    }

    @Test fun seasons() {
        assertEquals(Season.Winter, seasonOf(d(2027, 2, 28)))
        assertEquals(Season.Spring, seasonOf(d(2027, 3, 1)))
        assertEquals(Season.Summer, seasonOf(d(2027, 7, 1)))
        assertEquals(Season.Autumn, seasonOf(d(2027, 11, 30)))
    }
}
