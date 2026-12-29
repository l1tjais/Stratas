package com.l1tjais.stratas.health

import com.l1tjais.stratas.ui.health.MoveIdeas
import com.l1tjais.stratas.ui.health.ideasFor
import com.l1tjais.stratas.ui.health.mealNow
import com.l1tjais.stratas.ui.health.weightSentence
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime

class HealthWordsTest {
    private val day = LocalDate.of(2026, 12, 29)

    @Test fun ideasChangeEachDayAndOnRequest() {
        assertEquals(2, ideasFor(day, 0).size)
        assertNotEquals(ideasFor(day, 0), ideasFor(day.plusDays(1), 0))
        assertNotEquals(ideasFor(day, 0), ideasFor(day, 1))
        // Every idea comes round eventually.
        val seen = (0 until MoveIdeas.size).flatMap { ideasFor(day, it) }.toSet()
        assertEquals(MoveIdeas.size, seen.size)
    }

    @Test fun mealFitsTheTime() {
        assertEquals("Breakfast", mealNow(LocalTime.of(7, 30)))
        assertEquals("Lunch", mealNow(LocalTime.of(12, 45)))
        assertEquals("Snack", mealNow(LocalTime.of(16, 0)))
        assertEquals("Dinner", mealNow(LocalTime.of(19, 0)))
        assertEquals("Snack", mealNow(LocalTime.of(23, 30)))
    }

    @Test fun sentencesAreKindAndInYourUnits() {
        val toward = weightSentence(outlook(80f, 76f, -0.5f, day), 76f, metric = true, count = 10)
        assertTrue(toward, toward.contains("0.5 kg a week") && toward.contains("76 kg"))
        val lb = weightSentence(outlook(80f, 76f, -0.5f, day), 76f, metric = false, count = 10)
        assertTrue(lb, lb.contains("lb") && !lb.contains("kg"))
        val up = weightSentence(outlook(80f, 76f, 0.4f, day), 76f, metric = true, count = 10)
        listOf("fail", "bad", "should", "must").forEach { assertFalse(up, up.lowercase().contains(it)) }
        assertTrue(weightSentence(outlook(80f, 76f, null, day), 76f, true, 2).contains("few more weigh-ins"))
        assertTrue(weightSentence(outlook(76.1f, 76f, -0.2f, day), 76f, true, 10).contains("at your goal"))
    }
}
