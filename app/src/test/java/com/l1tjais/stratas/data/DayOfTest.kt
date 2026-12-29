package com.l1tjais.stratas.data

import com.l1tjais.stratas.ui.home.isLate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

class DayOfTest {
    private val d = LocalDate.of(2026, 12, 30)
    private fun at(h: Int, m: Int = 0) = LocalDateTime.of(d, LocalTime.of(h, m))

    @Test fun midnightBedtimeChangesDayAtMidnight() {
        assertEquals(d, Days.dayOf(at(0, 10), "00:00", "07:00"))
        assertEquals(d, Days.dayOf(at(23, 50), "00:00", "07:00"))
    }

    @Test fun lateBedtimeKeepsTheEvening() {
        assertEquals(d.minusDays(1), Days.dayOf(at(0, 30), "01:00", "07:00"))
        assertEquals(d, Days.dayOf(at(1, 0), "01:00", "07:00"))
        assertEquals(d, Days.dayOf(at(12), "01:00", "07:00"))
    }

    @Test fun eveningBedtimeOrNothingSetUsesTheCalendar() {
        assertEquals(d, Days.dayOf(at(0, 30), "23:00", "07:00"))
        assertEquals(d, Days.dayOf(at(0, 30), null, null))
        assertEquals(d, Days.dayOf(at(0, 30), "garbage", "07:00"))
    }

    @Test fun lateWindow() {
        val wake = LocalTime.of(7, 0)
        assertTrue(isLate(LocalTime.of(0, 5), wake, LocalTime.MIDNIGHT))
        assertFalse(isLate(LocalTime.of(23, 55), wake, LocalTime.MIDNIGHT))
        assertFalse(isLate(LocalTime.of(6, 0), wake, LocalTime.MIDNIGHT))
        assertTrue(isLate(LocalTime.of(23, 30), wake, LocalTime.of(23, 0)))
        // Bedtime exactly an hour before waking: never "past bedtime" all day long.
        assertFalse(isLate(LocalTime.of(12, 0), LocalTime.of(7, 0), LocalTime.of(6, 0)))
    }
}
