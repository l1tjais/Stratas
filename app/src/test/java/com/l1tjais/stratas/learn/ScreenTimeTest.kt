package com.l1tjais.stratas.learn

import android.app.usage.UsageEvents.Event.ACTIVITY_PAUSED
import android.app.usage.UsageEvents.Event.ACTIVITY_RESUMED
import android.app.usage.UsageEvents.Event.ACTIVITY_STOPPED
import android.app.usage.UsageEvents.Event.DEVICE_SHUTDOWN
import android.app.usage.UsageEvents.Event.DEVICE_STARTUP
import android.app.usage.UsageEvents.Event.KEYGUARD_HIDDEN
import android.app.usage.UsageEvents.Event.KEYGUARD_SHOWN
import android.app.usage.UsageEvents.Event.SCREEN_INTERACTIVE
import android.app.usage.UsageEvents.Event.SCREEN_NON_INTERACTIVE
import com.l1tjais.stratas.learn.ScreenTime.Ev
import org.junit.Assert.assertEquals
import org.junit.Test

/** Phone time must match Samsung's screen time, even when Android leaves events out. */
class ScreenTimeTest {
    private val min = 60_000L
    private val day = 24 * 60 * min
    private val apps = setOf("tiktok", "browser", "stratas", "whatsapp")
    private fun count(vararg ev: Ev, from: Long = 0, to: Long = day) =
        ScreenTime.count(ev.asSequence(), from, to) { it in apps }

    private fun m(minutes: Int) = minutes * min

    @Test fun plainSessions() {
        val r = count(
            Ev(m(60), SCREEN_INTERACTIVE, "android"), Ev(m(60), KEYGUARD_HIDDEN, "android"),
            Ev(m(61), ACTIVITY_RESUMED, "tiktok", "Main"), Ev(m(91), ACTIVITY_PAUSED, "tiktok", "Main"),
            Ev(m(91), ACTIVITY_RESUMED, "launcher"), Ev(m(92), ACTIVITY_RESUMED, "browser", "B"),
            Ev(m(102), ACTIVITY_PAUSED, "browser", "B"), Ev(m(103), SCREEN_NON_INTERACTIVE, "android"),
        )
        assertEquals(m(40), r.total())
        assertEquals(m(30), r.app("tiktok"))
        assertEquals(m(10), r.app("browser"))
    }

    @Test fun missingPauseEndsAtScreenOff() {
        // The bug from 0.1.20: TikTok never reported closing, so it ran until midnight.
        val r = count(Ev(m(60), ACTIVITY_RESUMED, "tiktok", "Main"), Ev(m(80), SCREEN_NON_INTERACTIVE, "android"), to = m(16 * 60 + 55))
        assertEquals(m(20), r.total())
    }

    @Test fun missingPauseEndsAtLockOrHomeOrNextApp() {
        assertEquals(m(5), count(Ev(0, ACTIVITY_RESUMED, "tiktok"), Ev(m(5), KEYGUARD_SHOWN, "android"), to = m(600)).total())
        assertEquals(m(5), count(Ev(0, ACTIVITY_RESUMED, "tiktok"), Ev(m(5), ACTIVITY_RESUMED, "launcher"), to = m(600)).total())
        val r = count(Ev(0, ACTIVITY_RESUMED, "tiktok"), Ev(m(5), ACTIVITY_RESUMED, "browser"), Ev(m(8), ACTIVITY_PAUSED, "browser"), to = m(600))
        assertEquals(m(8), r.total())
        assertEquals(m(5), r.app("tiktok"))
    }

    @Test fun systemPartsAndHomeDontCount() {
        val r = count(
            Ev(0, ACTIVITY_RESUMED, "launcher"), Ev(m(30), ACTIVITY_RESUMED, "com.samsung.cover"),
            Ev(m(200), ACTIVITY_RESUMED, "com.android.systemui"), to = m(300),
        )
        assertEquals(0L, r.total())
    }

    @Test fun pullDownPanelDoesntEndApp() {
        val r = count(
            Ev(0, ACTIVITY_RESUMED, "tiktok"), Ev(m(5), ACTIVITY_RESUMED, "com.android.systemui"),
            Ev(m(6), ACTIVITY_PAUSED, "com.android.systemui"), Ev(m(10), ACTIVITY_PAUSED, "tiktok"), to = m(60),
        )
        assertEquals(m(10), r.total())
    }

    @Test fun twoScreensOfOneAppCountOnce() {
        val r = count(
            Ev(0, ACTIVITY_RESUMED, "whatsapp", "Chats"), Ev(m(2), ACTIVITY_RESUMED, "whatsapp", "Chat"),
            Ev(m(2), ACTIVITY_STOPPED, "whatsapp", "Chats"), Ev(m(9), ACTIVITY_PAUSED, "whatsapp", "Chat"), to = m(60),
        )
        assertEquals(m(9), r.total())
    }

    @Test fun pastMidnightCountsOnlyTheDaysPart() {
        // Opened at 23:50 yesterday, closed at 00:20 today: 20 minutes today.
        val r = count(Ev(-m(10), ACTIVITY_RESUMED, "tiktok"), Ev(m(20), ACTIVITY_PAUSED, "tiktok"), from = 0, to = m(60))
        assertEquals(m(20), r.total())
    }

    @Test fun openRightNowCountsUntilNow() {
        assertEquals(m(7), count(Ev(m(53), ACTIVITY_RESUMED, "stratas"), to = m(60)).total())
    }

    @Test fun restartDropsWhatWasOpen() {
        val r = count(Ev(0, ACTIVITY_RESUMED, "tiktok"), Ev(m(10), DEVICE_SHUTDOWN, "android"), Ev(m(50), DEVICE_STARTUP, "android"), to = m(60))
        assertEquals(m(10), r.total())
        val lost = count(Ev(0, ACTIVITY_RESUMED, "tiktok"), Ev(m(50), DEVICE_STARTUP, "android"), to = m(60))
        assertEquals(0L, lost.total())
    }
}
