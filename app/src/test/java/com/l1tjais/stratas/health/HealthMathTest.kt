package com.l1tjais.stratas.health

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import kotlin.math.abs

class HealthMathTest {
    private val d0 = LocalDate.of(2026, 12, 1)
    private fun day(n: Int) = d0.plusDays(n.toLong())
    private fun at(n: Int, h: Int, m: Int = 0) = day(n).atTime(h, m)

    // ---------- Weights from two places ----------

    @Test fun ownWeightWinsOverShared() {
        val w = dailyWeights(mapOf(day(0) to 80f), listOf(at(0, 7) to 81f, at(1, 7) to 79.5f))
        assertEquals(listOf(day(0) to 80f, day(1) to 79.5f), w)
    }

    @Test fun sameWeighInFromTwoAppsCountsOnce() {
        // The scale app and Samsung Health both share the morning weigh-in, and an evening one.
        val w = dailyWeights(emptyMap(), listOf(at(0, 7, 2) to 80.2f, at(0, 7, 2) to 80.2f, at(0, 21) to 81.4f))
        assertEquals(1, w.size)
        assertEquals(80.2f, w[0].second, 0.001f)
    }

    @Test fun firstReadingOfTheDayCounts() {
        val w = dailyWeights(emptyMap(), listOf(at(0, 21) to 81.4f, at(0, 6) to 80.0f))
        assertEquals(80.0f, w.single().second, 0.001f)
    }

    @Test fun slipsAreLeftOut() {
        val w = dailyWeights(mapOf(day(0) to 7.9f), listOf(at(1, 7) to 790f, at(2, 7) to 79f))
        assertEquals(listOf(day(2) to 79f), w)
    }

    // ---------- Trend ----------

    @Test fun trendSmoothsADailyJump() {
        val w = (0..13).map { day(it) to 80f } + (day(14) to 81.5f)
        val t = weightTrend(w)
        // A 1.5 kg jump moves the trend less than a quarter of a kilo.
        assertTrue(t.last().trend - 80f < 0.25f)
    }

    @Test fun trendFollowsARealChange() {
        val w = (0..59).map { day(it) to 80f - it * 0.07f } // about half a kilo a week
        val t = weightTrend(w)
        assertTrue(t.last().trend < 77f)
        assertTrue(t.last().trend > t.last().weight!!) // a little behind, as a trend is
    }

    @Test fun missingDaysCountMoreForTheNextWeighIn() {
        val daily = weightTrend(listOf(day(0) to 80f, day(1) to 78f))
        val gap = weightTrend(listOf(day(0) to 80f, day(20) to 78f))
        assertTrue(abs(gap.last().trend - 78f) < abs(daily.last().trend - 78f))
    }

    @Test fun trendOrderDoesNotMatter() {
        val a = weightTrend(listOf(day(2) to 79f, day(0) to 80f, day(1) to 79.5f))
        assertEquals(day(2), a.last().day)
    }

    @Test fun emptyTrendIsEmpty() = assertTrue(weightTrend(emptyList()).isEmpty())

    // ---------- Pace and date ----------

    @Test fun paceNeedsEnoughWeighIns() {
        assertNull(weeklyPace(listOf(day(0) to 80f, day(14) to 79f), day(14)))
        assertNull(weeklyPace(listOf(day(0) to 80f, day(3) to 79.8f, day(6) to 79.6f), day(6)))
    }

    @Test fun paceIsKilosAWeek() {
        val w = (0..27 step 2).map { day(it) to 80f - it * (0.5f / 7) }
        assertEquals(-0.5f, weeklyPace(w, day(27))!!, 0.02f)
    }

    @Test fun paceIgnoresOldWeighIns() {
        val old = (0..20).map { day(it) to 90f - it * 0.2f }
        val recent = (60..90 step 3).map { day(it) to 80f }
        assertEquals(0f, weeklyPace(old + recent, day(90))!!, 0.01f)
    }

    @Test fun outlookGivesADateTowardTheGoal() {
        val o = outlook(80f, 76f, -0.5f, day(0))
        assertEquals(Heading.Toward, o.heading)
        assertEquals(day(56), o.eta)
        assertEquals(4f, o.left!!, 0.001f)
    }

    @Test fun outlookForGainingWeight() {
        val o = outlook(60f, 64f, 0.25f, day(0))
        assertEquals(Heading.Toward, o.heading)
        assertEquals(day(112), o.eta)
    }

    @Test fun outlookAwayAndSteady() {
        assertEquals(Heading.Away, outlook(80f, 76f, 0.3f, day(0)).heading)
        assertNull(outlook(80f, 76f, 0.3f, day(0)).eta)
        assertEquals(Heading.Steady, outlook(80f, 76f, -0.05f, day(0)).heading)
        assertEquals(Heading.Reached, outlook(76.2f, 76f, -0.4f, day(0)).heading)
        assertEquals(Heading.Unknown, outlook(80f, 76f, null, day(0)).heading)
        assertEquals(Heading.Unknown, outlook(null, 76f, -0.5f, day(0)).heading)
    }

    @Test fun noDateMoreThanThreeYearsAway() = assertNull(outlook(120f, 70f, -0.15f, day(0)).eta)

    // ---------- Staying healthy ----------

    @Test fun healthyFloorFromHeight() {
        assertEquals(55f, healthyMinKg(172f), 0.001f) // 54.7 rounded up to the next half kilo
        assertEquals(40f, healthyMinKg(null), 0.001f)
        assertEquals(40f, healthyMinKg(20f), 0.001f) // a slip, not a height
    }

    @Test fun gentlePaceStaysInRange() {
        assertEquals(0.4f, gentlePace(80f), 0.001f)
        assertEquals(0.25f, gentlePace(45f), 0.001f)
        assertEquals(0.75f, gentlePace(200f), 0.001f)
    }

    @Test fun tooFastIsAboutOnePercentAWeek() {
        assertTrue(tooFast(-1.2f, 80f))
        assertFalse(tooFast(-0.7f, 80f))
        assertFalse(tooFast(0.9f, 80f)) // gaining isn't "too fast" losing
        assertFalse(tooFast(-0.5f, 45f)) // never below half a kilo
        assertFalse(tooFast(null, 80f))
    }

    @Test fun calorieGoalNeverBelowTheFloor() {
        assertEquals(1200, safeCalorieGoal(800))
        assertEquals(1800, safeCalorieGoal(1800))
        assertNull(safeCalorieGoal(null))
    }

    // ---------- Units ----------

    @Test fun unitsChangeOnlyTheWords() {
        assertEquals("72.4 kg", weightWords(72.4f, true))
        assertEquals("159.6 lb", weightWords(72.4f, false))
        assertEquals("80 kg", weightWords(80f, true))
        // Switching back and forth never changes what's stored, only how it reads.
        val lb = 72.4f * KG_TO_LB
        assertEquals(72.4f, lb / KG_TO_LB, 0.0001f)
    }

    @Test fun sleepAndStepsWords() {
        assertEquals("7h 20m", sleepWords(440))
        assertEquals("8h", sleepWords(480))
        assertEquals("45m", sleepWords(45))
    }

    // ---------- Sleep ----------

    @Test fun oneNightGoesToTheDayYouWokeUp() {
        val n = nights(listOf(SleepSession(at(0, 23, 30), at(1, 7, 0))))
        assertEquals(setOf(day(1)), n.keys)
        assertEquals(450, n[day(1)]!!.minutes)
        assertEquals(LocalTime.of(23, 30), n[day(1)]!!.bed)
        assertEquals(LocalTime.of(7, 0), n[day(1)]!!.wake)
    }

    @Test fun watchAndPhoneSameNightCountOnce() {
        val n = nights(listOf(SleepSession(at(0, 23, 30), at(1, 7, 0)), SleepSession(at(0, 23, 40), at(1, 6, 50))))
        assertEquals(450, n[day(1)]!!.minutes)
    }

    @Test fun awakeTimeIsLeftOut() {
        val n = nights(listOf(SleepSession(at(0, 23, 0), at(1, 7, 0), awake = listOf(at(1, 3, 0) to at(1, 3, 30)))))
        assertEquals(450, n[day(1)]!!.minutes)
        // Waking up for half an hour doesn't split the night: bedtime stays 23:00.
        assertEquals(LocalTime.of(23, 0), n[day(1)]!!.bed)
    }

    @Test fun napsAddToTheDay() {
        val n = nights(listOf(SleepSession(at(0, 23, 0), at(1, 6, 0)), SleepSession(at(1, 14, 0), at(1, 14, 40))))
        assertEquals(460, n[day(1)]!!.minutes)
        assertEquals(LocalTime.of(6, 0), n[day(1)]!!.wake) // the main night sets the times
    }

    @Test fun missingNightsAreMissing() {
        val n = nights(listOf(SleepSession(at(0, 23, 0), at(1, 7, 0)), SleepSession(at(2, 23, 0), at(3, 7, 0))))
        assertEquals(setOf(day(1), day(3)), n.keys)
        assertTrue(nights(emptyList()).isEmpty())
    }

    @Test fun brokenSessionsAreIgnored() = assertTrue(nights(listOf(SleepSession(at(1, 7), at(0, 23)))).isEmpty())

    // ---------- Moves ----------

    @Test fun watchAndPhoneSameRunCountOnce() {
        val m = mergeMoves(listOf(Move("Run", 30, LocalTime.of(7, 0), true), Move("Run", 32, LocalTime.of(6, 59), true)), emptyList())
        assertEquals(1, m.size)
        assertEquals(32, m[0].minutes)
    }

    @Test fun twoSeparateWorkoutsBothCount() {
        val m = mergeMoves(listOf(Move("Walk", 20, LocalTime.of(8, 0), true), Move("Gym", 45, LocalTime.of(18, 0), true)), emptyList())
        assertEquals(2, m.size)
    }

    @Test fun ownLogDroppedWhenTheWatchHasIt() {
        val shared = listOf(Move("Run", 30, LocalTime.of(7, 0), true))
        assertEquals(1, mergeMoves(shared, listOf(Move("Run", 30, LocalTime.of(7, 10)))).size)
        assertEquals(1, mergeMoves(shared, listOf(Move("Run", 25))).size)
        // A different workout you logged yourself still counts.
        assertEquals(2, mergeMoves(shared, listOf(Move("Yoga", 15))).size)
        assertEquals(2, mergeMoves(shared, listOf(Move("Run", 20, LocalTime.of(19, 0)))).size)
    }

    @Test fun movesInTimeOrder() {
        val m = mergeMoves(listOf(Move("Gym", 45, LocalTime.of(18, 0), true)), listOf(Move("Walk", 10, LocalTime.of(8, 0)), Move("Stretching", 5)))
        assertEquals(listOf("Walk", "Gym", "Stretching"), m.map { it.type })
    }

    // ---------- Days in a row ----------

    @Test fun streakCountsTodayOnlyOnceDone() {
        val hits = setOf(day(8), day(9))
        assertEquals(2, streak(day(10)) { it in hits })
        assertEquals(3, streak(day(10)) { it in hits + day(10) })
        assertEquals(0, streak(day(10)) { false })
    }

    @Test fun averageNeedsEnoughValues() {
        assertNull(averageOf(listOf(null, 5), min = 2))
        assertEquals(6f, averageOf(listOf(5, null, 7))!!, 0.001f)
    }

    // ---------- Habits ----------

    @Test fun habitsThatTickThemselves() {
        assertTrue(autoHabitFor("Exercise", moved = true, stepsHit = false))
        assertTrue(autoHabitFor("Go to the gym", moved = true, stepsHit = false))
        assertTrue(autoHabitFor("10k steps", moved = true, stepsHit = true))
        assertFalse(autoHabitFor("10k steps", moved = true, stepsHit = false)) // a workout isn't the steps
        assertFalse(autoHabitFor("Read 10 pages", moved = true, stepsHit = true))
        assertFalse(autoHabitFor("Exercise", moved = false, stepsHit = true))
    }

    @Test fun etaIsNotNullWhenClose() = assertNotNull(outlook(77f, 76f, -0.5f, day(0)).eta)
}
