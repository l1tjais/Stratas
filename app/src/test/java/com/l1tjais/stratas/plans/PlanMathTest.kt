package com.l1tjais.stratas.plans

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId
import java.time.LocalTime

class PlanMathTest {
    private val mon = LocalDate.of(2026, 12, 28)

    private fun plan(date: LocalDate = mon, repeat: Repeat = Repeat.None, time: String? = null, text: String = "Gym") =
        Plan("p", text, date, time, repeat)

    @Test fun aOneOffIsOnItsDay() {
        val p = plan()
        assertEquals(1, occurrences(listOf(p), mon).size)
        assertTrue(occurrences(listOf(p), mon.plusDays(1)).isEmpty())
        assertTrue(occurrences(listOf(p.copy(letGo = true)), mon).isEmpty())
    }

    @Test fun weeklyAndWeekdays() {
        val w = plan(repeat = Repeat.Weekly)
        assertEquals(1, occurrences(listOf(w), mon.plusWeeks(3)).size)
        assertTrue(occurrences(listOf(w), mon.plusDays(1)).isEmpty())
        assertTrue(occurrences(listOf(w), mon.minusWeeks(1)).isEmpty())
        assertTrue(occurrences(listOf(w.copy(until = mon.plusWeeks(1))), mon.plusWeeks(2)).isEmpty())
        val wd = plan(repeat = Repeat.Weekdays)
        assertTrue(wd.ruleOn(mon.plusDays(4)))
        assertFalse(wd.ruleOn(mon.plusDays(5)))
        assertFalse(wd.ruleOn(mon.plusDays(6)))
    }

    @Test fun everyTwoWeeks() {
        val p = plan(repeat = Repeat.TwoWeeks)
        assertTrue(p.ruleOn(mon.plusWeeks(2)))
        assertFalse(p.ruleOn(mon.plusWeeks(1)))
        assertTrue(p.ruleOn(mon.plusWeeks(52)))
    }

    @Test fun monthlyOnThe31stFallsOnMonthEnds() {
        val p = plan(LocalDate.of(2027, 1, 31), Repeat.Monthly)
        assertTrue(p.ruleOn(LocalDate.of(2027, 2, 28)))
        assertTrue(p.ruleOn(LocalDate.of(2027, 4, 30)))
        assertTrue(p.ruleOn(LocalDate.of(2027, 5, 31)))
        assertFalse(p.ruleOn(LocalDate.of(2027, 5, 30)))
        assertTrue(p.ruleOn(LocalDate.of(2028, 2, 29)))
        assertFalse(p.ruleOn(LocalDate.of(2028, 2, 28)))
        // The 15th stays the 15th.
        assertTrue(plan(LocalDate.of(2027, 1, 15), Repeat.Monthly).ruleOn(LocalDate.of(2027, 2, 15)))
    }

    @Test fun movingOneDayOfARepeat() {
        val p = plan(repeat = Repeat.Daily)
        val o = occurrences(listOf(p), mon.plusDays(2)).single()
        val moved = p.moveTo(o, mon.plusDays(3))
        val there = occurrences(listOf(moved), mon.plusDays(3))
        assertEquals(2, there.size)
        assertTrue(occurrences(listOf(moved), mon.plusDays(2)).isEmpty())
        // Done counts for the moved day only.
        val m = there.first { it.original == mon.plusDays(2) }
        val done = moved.setDone(m, true, mon.plusDays(3))
        assertEquals(1, occurrences(listOf(done), mon.plusDays(3)).count { it.done })
        // Moving it back to its own day undoes the move.
        assertTrue(moved.moveTo(m, mon.plusDays(2)).moves.isEmpty())
    }

    @Test fun movingAOneOffLaterCountsAPush() {
        val p = plan()
        val o = occurrences(listOf(p), mon).single()
        val later = p.moveTo(o, mon.plusDays(2))
        assertEquals(mon.plusDays(2), later.date)
        assertEquals(1, later.pushes)
        assertEquals(1, later.moveTo(occurrences(listOf(later), mon.plusDays(2)).single(), mon.plusDays(1)).pushes)
    }

    @Test fun skippingADay() {
        val p = plan(repeat = Repeat.Daily)
        val o = occurrences(listOf(p), mon.plusDays(1)).single()
        val s = p.skip(o)
        assertTrue(occurrences(listOf(s), mon.plusDays(1)).isEmpty())
        assertEquals(1, occurrences(listOf(s), mon.plusDays(2)).size)
        assertTrue(plan().skip(occurrences(listOf(plan()), mon).single()).letGo)
    }

    @Test fun fromBeforeIsOnlyOneOffsThatDidntHappen() {
        val list = listOf(
            plan(mon.minusDays(3), text = "Old").copy(id = "a"),
            plan(mon.minusDays(1), text = "Yesterday").copy(id = "b"),
            plan(mon.minusDays(2), text = "Done").copy(id = "c", done = mon.minusDays(2)),
            plan(mon.minusDays(2), text = "Gone").copy(id = "d", letGo = true),
            plan(mon.minusDays(5), Repeat.Daily, text = "Repeat").copy(id = "e"),
            plan(mon, text = "Today").copy(id = "f"),
        )
        assertEquals(listOf("Old", "Yesterday"), unfinished(list, mon).map { it.text })
    }

    @Test fun doneOneOffsKeepTheirDay() {
        val p = plan()
        val o = occurrences(listOf(p), mon).single()
        val d = p.setDone(o, true, mon.plusDays(1))
        assertEquals(mon.plusDays(1), d.done)
        // Ticking again doesn't move the day.
        assertEquals(mon.plusDays(1), d.setDone(o, true, mon.plusDays(5)).done)
        assertEquals(null, d.setDone(o, false, mon).done)
    }

    @Test fun timedPlansComeFirst() {
        val list = listOf(plan(text = "Any").copy(id = "1"), plan(time = "18:00", text = "Late").copy(id = "2"), plan(time = "07:30", text = "Early").copy(id = "3"))
        assertEquals(listOf("Early", "Late", "Any"), occurrences(list, mon).map { it.text })
    }

    @Test fun fullDays() {
        assertTrue(isFull(4, 4, false))
        assertFalse(isFull(3, 4, false))
        assertTrue(isFull(3, 4, true))
        assertTrue(isFull(1, 1, true))
        assertFalse(isFull(0, 1, true))
    }

    // ---------- The phone's calendar ----------

    @Test fun allDayEventsLandOnTheirDayInAnyTimeZone() {
        val begin = LocalDate.of(2026, 12, 31).atStartOfDay(java.time.ZoneOffset.UTC).toInstant().toEpochMilli()
        val end = LocalDate.of(2027, 1, 1).atStartOfDay(java.time.ZoneOffset.UTC).toInstant().toEpochMilli()
        listOf("America/Los_Angeles", "Europe/Bucharest", "Asia/Tokyo").forEach { z ->
            assertEquals(listOf(LocalDate.of(2026, 12, 31) to null), eventDays(begin, end, true, ZoneId.of(z)))
        }
        val three = LocalDate.of(2027, 1, 3).atStartOfDay(java.time.ZoneOffset.UTC).toInstant().toEpochMilli()
        assertEquals(3, eventDays(begin, three, true, ZoneId.of("America/Los_Angeles")).size)
    }

    @Test fun timedEventsUseTheLocalClockAcrossMidnightAndClockChanges() {
        val zone = ZoneId.of("Europe/Bucharest")
        // 23:00 to 01:00 over midnight: starts on the first day, carries into the next.
        val b = LocalDate.of(2027, 1, 8).atTime(23, 0).atZone(zone).toInstant().toEpochMilli()
        val e = LocalDate.of(2027, 1, 9).atTime(1, 0).atZone(zone).toInstant().toEpochMilli()
        assertEquals(listOf(LocalDate.of(2027, 1, 8) to LocalTime.of(23, 0), LocalDate.of(2027, 1, 9) to null), eventDays(b, e, false, zone))
        // The morning clocks go forward (28 March 2027 in Romania), a 10:00 event is still at 10:00.
        val dst = LocalDate.of(2027, 3, 28).atTime(10, 0).atZone(zone).toInstant().toEpochMilli()
        assertEquals(listOf(LocalDate.of(2027, 3, 28) to LocalTime.of(10, 0)), eventDays(dst, dst + 3_600_000, false, zone))
        // An event ending exactly at midnight stays on its own day.
        val late = LocalDate.of(2027, 1, 8).atTime(22, 0).atZone(zone).toInstant().toEpochMilli()
        val mid = LocalDate.of(2027, 1, 9).atStartOfDay(zone).toInstant().toEpochMilli()
        assertEquals(1, eventDays(late, mid, false, zone).size)
    }
}
