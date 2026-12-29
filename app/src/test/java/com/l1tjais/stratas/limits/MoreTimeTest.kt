package com.l1tjais.stratas.limits

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MoreTimeTest {
    private fun min(m: Int) = m * 60_000L

    @Test fun tiktokPastItsLimitStillGetsRealMinutes() {
        // 30 min limit, 18 extra already given, 1h 24m used: 3 more minutes must be 3 real minutes.
        val extra = Limits.extraAfter(30, 18, min(84), 3)
        assertEquals(30 + extra - 84, 3)
    }

    @Test fun normalCaseJustAdds() {
        assertEquals(10, Limits.extraAfter(30, 0, min(30), 10))
        assertEquals(15, Limits.extraAfter(30, 10, min(39), 5))
    }

    @Test fun everyStepGivesTimeLeft() {
        var extra = 0
        var used = min(120)
        for (step in 0 until 6) {
            val mins = Ladder.step(step).minutes
            extra = Limits.extraAfter(30, extra, used, mins)
            val left = (30 + extra) * 60_000L - used
            assertTrue("step $step leaves $left ms", left >= (mins - 1) * 60_000L)
            used += left // used it all up
        }
    }
}
