package com.l1tjais.stratas.habits

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth

class HabitMathTest {
    // Monday 28 December 2026.
    private val mon = LocalDate.of(2026, 12, 28)
    private val first = DayOfWeek.MONDAY

    private class Book {
        val done = mutableMapOf<LocalDate, MutableSet<String>>()
        val skips = mutableMapOf<LocalDate, MutableSet<String>>()
        val off = mutableSetOf<LocalDate>()
        fun log() = HabitLog({ done[it] ?: emptySet() }, { skips[it] ?: emptySet() }, { it in off })
        fun tick(vararg days: LocalDate) = days.forEach { done.getOrPut(it) { mutableSetOf() } += "Read" }
    }

    private fun habit(s: Schedule = Schedule.Daily, created: LocalDate = mon.minusDays(20)) =
        Habit("h", "Read", plan = listOf(created to s), created = created)

    private fun days(from: LocalDate, n: Int) = (0 until n).map { from.plusDays(it.toLong()) }

    @Test fun everyDayCounts() {
        val b = Book()
        val h = habit(created = mon)
        b.tick(*days(mon, 5).toTypedArray())
        val s = h.streak(mon.plusDays(4), b.log(), first)
        assertEquals(5, s.count); assertEquals(0, s.forgiven); assertEquals(5, s.best)
    }

    @Test fun oneMissIsForgiven() {
        val b = Book()
        val h = habit(created = mon)
        b.tick(mon, mon.plusDays(1), mon.plusDays(3), mon.plusDays(4))
        val s = h.streak(mon.plusDays(4), b.log(), first)
        assertEquals(4, s.count); assertEquals(1, s.forgiven)
    }

    @Test fun twoMissesInARowStartAgain() {
        val b = Book()
        val h = habit(created = mon)
        b.tick(mon, mon.plusDays(1), mon.plusDays(4))
        assertEquals(1, h.streak(mon.plusDays(4), b.log(), first).count)
        assertEquals(2, h.streak(mon.plusDays(4), b.log(), first).best)
    }

    @Test fun twoMissesInAWeekStartAgain() {
        val b = Book()
        val h = habit(created = mon)
        // Missed Tuesday and Friday.
        b.tick(mon, mon.plusDays(2), mon.plusDays(3), mon.plusDays(5))
        assertEquals(1, h.streak(mon.plusDays(5), b.log(), first).count)
    }

    @Test fun missesMoreThanAWeekApartAreBothForgiven() {
        val b = Book()
        val h = habit(created = mon)
        val all = days(mon, 20).filter { it != mon.plusDays(2) && it != mon.plusDays(10) }
        b.tick(*all.toTypedArray())
        val s = h.streak(mon.plusDays(19), b.log(), first)
        assertEquals(18, s.count); assertEquals(2, s.forgiven)
    }

    @Test fun todayNotDoneYetDoesNotBreakIt() {
        val b = Book()
        val h = habit(created = mon)
        b.tick(mon, mon.plusDays(1), mon.plusDays(2))
        val today = mon.plusDays(3)
        assertEquals(Status.Open, h.status(today, today, b.log()))
        assertEquals(3, h.streak(today, b.log(), first).count)
    }

    @Test fun daysNotOnTheScheduleNeverCount() {
        val b = Book()
        val h = habit(Schedule(setOf(DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY, DayOfWeek.FRIDAY)), created = mon)
        b.tick(mon, mon.plusDays(2), mon.plusDays(4))
        val s = h.streak(mon.plusDays(6), b.log(), first)
        assertEquals(3, s.count); assertEquals(0, s.forgiven)
        assertEquals(Status.NotDue, h.status(mon.plusDays(1), mon.plusDays(6), b.log()))
    }

    @Test fun aBonusDayIsExtra() {
        val b = Book()
        val h = habit(Schedule(setOf(DayOfWeek.MONDAY)), created = mon)
        b.tick(mon.plusDays(1))
        assertEquals(Status.Extra, h.status(mon.plusDays(1), mon.plusDays(1), b.log()))
    }

    @Test fun daysOffAreNotMisses() {
        val b = Book()
        val h = habit(created = mon)
        b.tick(mon, mon.plusDays(2))
        b.off += mon.plusDays(1)
        val s = h.streak(mon.plusDays(2), b.log(), first)
        assertEquals(2, s.count); assertEquals(0, s.forgiven)
        b.skips[mon.plusDays(3)] = mutableSetOf("Read")
        assertEquals(Status.Off, h.status(mon.plusDays(3), mon.plusDays(3), b.log()))
    }

    @Test fun changingTheDaysPartwayKeepsThePast() {
        val b = Book()
        // Daily until Thursday, then weekends only.
        val h = habit(created = mon).withSchedule(Schedule(Weekend), mon.plusDays(3))
        b.tick(mon, mon.plusDays(1), mon.plusDays(2), mon.plusDays(5))
        val sat = mon.plusDays(5)
        assertEquals(Status.Done, h.status(mon.plusDays(2), sat, b.log()))
        assertEquals(Status.NotDue, h.status(mon.plusDays(3), sat, b.log()))
        assertEquals(Status.NotDue, h.status(mon.plusDays(4), sat, b.log()))
        assertEquals(4, h.streak(sat, b.log(), first).count)
        assertEquals(2, h.plan.size)
    }

    @Test fun changingTwiceOnOneDayKeepsOnlyTheLast() {
        val h = habit(created = mon).withSchedule(Schedule(Weekend), mon.plusDays(3)).withSchedule(Schedule(Weekdays), mon.plusDays(3))
        assertEquals(2, h.plan.size)
        assertEquals(Schedule(Weekdays), h.scheduleOn(mon.plusDays(3)))
        assertEquals(Schedule.Daily, h.scheduleOn(mon.plusDays(2)))
        // A change on the first day replaces the first schedule.
        assertEquals(1, habit(created = mon).withSchedule(Schedule(Weekend), mon).plan.size)
    }

    @Test fun timesAWeekCountsWeeks() {
        val b = Book()
        val start = mon.minusWeeks(3)
        val h = habit(Schedule(perWeek = 2), created = start)
        // Weeks 1 and 2 reach 2; week 3 has only 1 (forgiven); this week has 1 so far.
        b.tick(start, start.plusDays(2), start.plusDays(7), start.plusDays(9), start.plusDays(14), mon)
        val s = h.streak(mon.plusDays(1), b.log(), first)
        assertEquals(StreakUnit.Weeks, s.unit)
        assertEquals(2, s.count); assertEquals(1, s.forgiven)
        // Past days without a tick are free, not missed.
        assertEquals(Status.Free, h.status(start.plusDays(1), mon.plusDays(1), b.log()))
        // Two short weeks in a row start it again.
        val b2 = Book()
        b2.tick(start, start.plusDays(2), start.plusDays(7), start.plusDays(14))
        assertEquals(0, h.streak(mon.plusDays(1), b2.log(), first).count)
    }

    @Test fun aFirstPartWeekAsksOnlyForTheDaysLeft() {
        val b = Book()
        val sat = mon.plusDays(5)
        val h = habit(Schedule(perWeek = 3), created = sat)
        assertEquals(0 to 2, h.weekCount(mon, sat, b.log()))
        b.tick(sat, sat.plusDays(1))
        assertEquals(1, h.streak(sat.plusDays(1), b.log(), first).count)
    }

    @Test fun weekStartFollowsYourChoice() {
        assertEquals(mon, weekStart(mon.plusDays(3), DayOfWeek.MONDAY))
        assertEquals(mon.minusDays(1), weekStart(mon.plusDays(3), DayOfWeek.SUNDAY))
        assertEquals(mon.plusDays(6), weekStart(mon.plusDays(6), DayOfWeek.SUNDAY))
        assertEquals(7, weekOf(mon, DayOfWeek.SATURDAY).size)
        assertEquals(DayOfWeek.SATURDAY, weekOf(mon, DayOfWeek.SATURDAY).first().dayOfWeek)
    }

    @Test fun onTodaysList() {
        val b = Book()
        val weekly = habit(Schedule(perWeek = 2), created = mon)
        b.tick(mon, mon.plusDays(1))
        // Reached this week: not offered again, unless done today.
        assertTrue(weekly.onToday(mon.plusDays(1), b.log(), first))
        assertFalse(weekly.onToday(mon.plusDays(2), b.log(), first))
        val monOnly = habit(Schedule(setOf(DayOfWeek.MONDAY)), created = mon)
        assertFalse(monOnly.onToday(mon.plusDays(2), Book().log(), first))
        assertTrue(monOnly.onToday(mon.plusWeeks(1), Book().log(), first))
    }

    @Test fun monthsAndMonthEnds() {
        val b = Book()
        val h = habit(created = LocalDate.of(2028, 2, 1))
        b.tick(*days(LocalDate.of(2028, 2, 1), 29).toTypedArray())
        assertEquals(29, h.daysDone(YearMonth.of(2028, 2), LocalDate.of(2028, 3, 1), b.log()))
        assertEquals(1f, h.monthRate(YearMonth.of(2028, 2), LocalDate.of(2028, 3, 1), b.log(), first)!!, 0.001f)
        // A month that hasn't started has nothing to show.
        assertNull(h.monthRate(YearMonth.of(2028, 4), LocalDate.of(2028, 3, 1), b.log(), first))
        // Half the days: half.
        val b2 = Book()
        b2.tick(*days(LocalDate.of(2028, 2, 1), 29).filterIndexed { i, _ -> i % 2 == 0 }.toTypedArray())
        assertEquals(15f / 29f, h.monthRate(YearMonth.of(2028, 2), LocalDate.of(2028, 3, 1), b2.log(), first)!!, 0.001f)
    }

    @Test fun pausedAndRemovedDaysAreNotMisses() {
        val b = Book()
        val h = habit(created = mon).copy(pauses = listOf(Pause(mon.plusDays(1), mon.plusDays(3))))
        b.tick(mon, mon.plusDays(4))
        assertEquals(2, h.streak(mon.plusDays(4), b.log(), first).count)
        // Removed on Tuesday, back on Friday: the days between are a pause.
        val back = habit(created = mon).copy(archived = mon.plusDays(1)).restored(mon.plusDays(4))
        assertTrue(back.active)
        assertEquals(Status.NotDue, back.status(mon.plusDays(2), mon.plusDays(4), b.log()))
        assertEquals(2, back.streak(mon.plusDays(4), b.log(), first).count)
    }

    @Test fun beforeItStartedAndLaterDays() {
        val h = habit(created = mon)
        assertEquals(Status.NotDue, h.status(mon.minusDays(1), mon, Book().log()))
        assertEquals(Status.Future, h.status(mon.plusDays(1), mon, Book().log()))
    }

    @Test fun schedulesSaveAndLoad() {
        listOf(Schedule.Daily, Schedule(Weekdays), Schedule(perWeek = 3), Schedule(setOf(DayOfWeek.SUNDAY))).forEach {
            assertEquals(it, Schedule.decode(it.encode()))
        }
        assertNull(Schedule.decode("days:"))
        assertNull(Schedule.decode("nonsense"))
    }

    @Test fun words() {
        assertEquals("Weekdays", Schedule(Weekdays).words())
        assertEquals("3 times a week", Schedule(perWeek = 3).words())
        assertEquals("Sun, Mon", Schedule(setOf(DayOfWeek.MONDAY, DayOfWeek.SUNDAY)).words(DayOfWeek.SUNDAY))
        assertEquals("10 pages", amountWords(10f, "pages"))
        assertEquals("2.5 km", amountWords(2.5f, "km"))
    }

    @Test fun ideasFitWhatYouSaid() {
        val ideas = ideasFor(listOf("scrolling in bed", "too much gaming"), have = listOf("read"), dismissed = emptyList())
        assertEquals("Phone out of the bedroom", ideas.first().name)
        assertTrue(ideas.none { it.name == "Read" })
    }
}
