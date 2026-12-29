package com.l1tjais.stratas.learn

import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import java.time.LocalDate
import java.time.ZoneId

/**
 * The one place phone time is counted, so every screen in Stratas shows the same number.
 *
 * It counts the way Samsung's Digital Wellbeing does: time with an app open on screen.
 * The home screen, the lock screen and the notification shade don't count, and neither does
 * time with the screen off. Two apps side by side count once. An app left open past midnight
 * counts on each day for its own part.
 */
object ScreenTime {
    /** A stretch of time [start, end) in milliseconds. */
    data class Span(val start: Long, val end: Long) { val length get() = end - start }

    data class Reading(
        /** Every stretch each app was open on screen. */
        val byApp: Map<String, List<Span>>,
        /** All of those merged, so overlapping apps count once. */
        val onScreen: List<Span>,
    ) {
        fun total(from: Long = Long.MIN_VALUE, to: Long = Long.MAX_VALUE) = onScreen.sumOf { clip(it, from, to) }
        fun app(pkg: String, from: Long = Long.MIN_VALUE, to: Long = Long.MAX_VALUE) = byApp[pkg].orEmpty().sumOf { clip(it, from, to) }
        fun perApp(from: Long = Long.MIN_VALUE, to: Long = Long.MAX_VALUE): Map<String, Long> =
            byApp.mapValues { (_, spans) -> spans.sumOf { clip(it, from, to) } }.filterValues { it > 0 }
    }

    private fun clip(s: Span, from: Long, to: Long) = (minOf(s.end, to) - maxOf(s.start, from)).coerceAtLeast(0)

    /** Screens that aren't "using an app": the home screen and the system bars. */
    fun notApps(context: Context): Set<String> {
        val home = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        return context.packageManager.queryIntentActivities(home, PackageManager.MATCH_ALL)
            .map { it.activityInfo.packageName }.toSet() + setOf("com.android.systemui", "android")
    }

    /** One usage event, reduced to what counting needs. */
    data class Ev(val time: Long, val type: Int, val pkg: String, val cls: String = "")

    /** App use between [from] and [to], clipped to that window. */
    fun read(context: Context, from: Long, to: Long = System.currentTimeMillis()): Reading {
        val usm = context.getSystemService(UsageStatsManager::class.java)
        // Start a few hours early, so an app that was already open at [from] is counted from [from].
        val events = runCatching { usm.queryEvents(from - LOOK_BACK, to) }.getOrNull()
            ?: return Reading(emptyMap(), emptyList())
        val skip = notApps(context)
        val pm = context.packageManager
        val isAppCache = HashMap<String, Boolean>()
        // Only apps you can open from the app drawer count, like on Samsung's screen time.
        // Background system parts (cover screen, keyboard, call overlay) never do.
        val isApp = { pkg: String ->
            isAppCache.getOrPut(pkg) { pkg !in skip && (pkg == context.packageName || pm.getLaunchIntentForPackage(pkg) != null) }
        }
        val list = sequence {
            val e = UsageEvents.Event()
            while (events.hasNextEvent()) {
                events.getNextEvent(e)
                yield(Ev(e.timeStamp, e.eventType, e.packageName ?: "", e.className ?: ""))
            }
        }
        return count(list, from, to, isApp)
    }

    /**
     * Turns usage events into time on screen. Android sometimes leaves out the "closed" event,
     * so anything still marked open is closed when another app opens, the home screen shows,
     * the phone locks, or the screen goes off. That way one lost event can't run for hours.
     */
    fun count(events: Sequence<Ev>, from: Long, to: Long, isApp: (String) -> Boolean): Reading {
        val byApp = HashMap<String, MutableList<Span>>()
        val showing = HashMap<String, MutableSet<String>>()
        val since = HashMap<String, Long>()

        fun end(pkg: String, at: Long) {
            val s = since.remove(pkg) ?: return
            showing.remove(pkg)
            val a = maxOf(s, from)
            val b = minOf(at, to)
            if (b > a) byApp.getOrPut(pkg) { mutableListOf() } += Span(a, b)
        }
        fun endAll(at: Long, except: String? = null) = since.keys.filter { it != except }.forEach { end(it, at) }

        for (e in events) {
            val t = e.time
            if (t > to) break
            when (e.type) {
                UsageEvents.Event.ACTIVITY_RESUMED -> {
                    if (!isApp(e.pkg)) {
                        // The home screen or a system screen took over: no app is on screen.
                        if (e.pkg !in SYSTEM_OVERLAYS) endAll(t)
                    } else {
                        // One app at a time: a newly opened app ends whatever was open before.
                        endAll(t, except = e.pkg)
                        showing.getOrPut(e.pkg) { mutableSetOf() } += e.cls
                        since.putIfAbsent(e.pkg, t)
                    }
                }
                UsageEvents.Event.ACTIVITY_PAUSED, UsageEvents.Event.ACTIVITY_STOPPED -> {
                    val open = showing[e.pkg] ?: continue
                    open -= e.cls
                    if (open.isEmpty()) end(e.pkg, t)
                }
                // Screen off, lock screen, phone switched off: nothing is on screen.
                UsageEvents.Event.SCREEN_NON_INTERACTIVE, UsageEvents.Event.KEYGUARD_SHOWN,
                UsageEvents.Event.DEVICE_SHUTDOWN -> endAll(t)
                // After a restart, anything still marked open was closed at an unknown time: drop it.
                UsageEvents.Event.DEVICE_STARTUP -> { since.clear(); showing.clear() }
            }
        }
        // Apps open right now count up to now.
        endAll(to)
        return Reading(byApp, merge(byApp.values.flatten()))
    }

    /** Pull-down panels and pop-ups that sit over an app without closing it. */
    private val SYSTEM_OVERLAYS = setOf("com.android.systemui")

    /** Today's phone time, from midnight until now. */
    fun today(context: Context): Long {
        val from = LocalDate.now().atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
        return read(context, from).total()
    }

    private fun merge(spans: List<Span>): List<Span> {
        val out = mutableListOf<Span>()
        spans.sortedBy { it.start }.forEach { s ->
            val last = out.lastOrNull()
            if (last != null && s.start <= last.end) out[out.lastIndex] = Span(last.start, maxOf(last.end, s.end)) else out += s
        }
        return out
    }

    private const val LOOK_BACK = 6 * 3_600_000L
}
