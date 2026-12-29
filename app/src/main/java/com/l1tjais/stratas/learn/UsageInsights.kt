package com.l1tjais.stratas.learn

import android.app.AppOpsManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Process
import android.provider.Settings
import com.l1tjais.stratas.data.Answers
import com.l1tjais.stratas.data.Q
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.temporal.ChronoUnit

/** How a stretch of time in one app ended. */
enum class Ending { LockedPhone, HomeScreen, OtherApp }

data class Session(val pkg: String, val start: Long, val end: Long, val ending: Ending, val next: String?) {
    val length get() = end - start
}

data class AppUse(
    val pkg: String,
    val label: String,
    val millisPerDay: Long,
    val opensPerDay: Float,
    val averageSession: Long,
    val distracting: Boolean,
)

data class DayTotal(val date: LocalDate, val screenMs: Long, val distractingMs: Long, val unlocks: Int)

/** What Stratas has worked out from how this phone is used. Times are in milliseconds. */
data class Insights(
    val days: Int,
    val screenPerDay: Long,
    val today: DayTotal?,
    val perDay: List<DayTotal>,
    /** Average screen time in each hour of the day, 0 to 23. */
    val byHour: List<Long>,
    val peakHour: Int,
    val apps: List<AppUse>,
    val unlocksPerDay: Float,
    /** The apps you open first after unlocking, with how many times. */
    val firstAfterUnlock: List<Pair<String, Int>>,
    /** For distracting apps: how the time in them ended. */
    val endings: Map<Ending, Int>,
    /** For distracting apps that ended in another app: which apps took over. */
    val endedInto: List<Pair<String, Int>>,
    val distractingPerDay: Long,
    val afterBedtimePerDay: Long,
    val longest: Session?,
    val longestLabel: String?,
)

object UsageInsights {
    private val KnownDistracting = listOf(
        "instagram", "tiktok", "zhiliaoapp", "musically", "youtube", "snapchat", "facebook", "twitter",
        "com.x.android", "reddit", "pinterest", "twitch", "netflix", "discord", "tumblr", "threads",
        "9gag", "roblox", "supercell", "king.", "mojang", "epicgames", "activision", "miHoYo", "hoyoverse",
    )

    fun hasAccess(context: Context): Boolean {
        val ops = context.getSystemService(AppOpsManager::class.java)
        val mode = ops.unsafeCheckOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), context.packageName)
        return if (mode == AppOpsManager.MODE_DEFAULT) {
            context.checkCallingOrSelfPermission(android.Manifest.permission.PACKAGE_USAGE_STATS) == PackageManager.PERMISSION_GRANTED
        } else mode == AppOpsManager.MODE_ALLOWED
    }

    /** Opens the Android screen where you allow Stratas to see app usage. */
    fun openAccessSettings(context: Context) {
        com.l1tjais.stratas.Away.markOwnTrip()
        val direct = Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS, Uri.fromParts("package", context.packageName, null))
        try {
            context.startActivity(direct)
        } catch (_: ActivityNotFoundException) {
            context.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
        } catch (_: SecurityException) {
            context.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
        }
    }

    fun label(context: Context, pkg: String): String = runCatching {
        val pm = context.packageManager
        pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString()
    }.getOrDefault(
        pkg.split('.').lastOrNull { it !in setOf("android", "app", "mobile", "com", "org", "www") && it.length > 2 }
            ?.replaceFirstChar { it.uppercase() } ?: pkg,
    )

    /** True for social media, games and video apps, unless you picked your own list in setup. */
    fun isDistracting(context: Context, pkg: String, answers: Answers = Answers.get(context)): Boolean {
        val chosen = answers.list(Q.DISTRACTING_APPS)
        if (answers[Q.DISTRACTING_APPS] != null) return pkg in chosen
        return guessDistracting(context, pkg)
    }

    fun guessDistracting(context: Context, pkg: String): Boolean {
        if (KnownDistracting.any { pkg.contains(it, ignoreCase = true) }) return true
        val cat = runCatching { context.packageManager.getApplicationInfo(pkg, 0).category }.getOrDefault(ApplicationInfo.CATEGORY_UNDEFINED)
        return cat == ApplicationInfo.CATEGORY_GAME || cat == ApplicationInfo.CATEGORY_SOCIAL || cat == ApplicationInfo.CATEGORY_VIDEO
    }

    private fun homeApps(context: Context): Set<String> {
        val home = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        return context.packageManager.queryIntentActivities(home, PackageManager.MATCH_ALL)
            .map { it.activityInfo.packageName }.toSet() + setOf("com.android.systemui")
    }

    /** Reads the last [days] days of app use (Android keeps about a week) and works out the patterns. */
    fun compute(context: Context, days: Int = 7): Insights? {
        if (!hasAccess(context)) return null
        val zone = ZoneId.systemDefault()
        val now = System.currentTimeMillis()
        val from = ZonedDateTime.now(zone).toLocalDate().minusDays((days - 1).toLong()).atStartOfDay(zone).toInstant().toEpochMilli()
        val usm = context.getSystemService(UsageStatsManager::class.java)
        val events = usm.queryEvents(from, now) ?: return null
        val home = homeApps(context)
        val answers = Answers.get(context)

        // Phone time itself comes from ScreenTime, the same count used everywhere in Stratas.
        val reading = ScreenTime.read(context, from, now)
        val screenOn = reading.onScreen.map { it.start to it.end }
        val sessions = mutableListOf<Session>()
        val unlocks = mutableListOf<Long>()
        val firstAfter = mutableMapOf<String, Int>()

        var current: String? = null
        var currentStart = 0L
        var pausedAt: Long? = null
        var waitingAfterUnlock: Long? = null
        var firstEvent: Long? = null

        fun close(at: Long, ending: Ending, next: String?) {
            val pkg = current ?: return
            val end = pausedAt ?: at
            if (end > currentStart) sessions += Session(pkg, currentStart, end, ending, next)
            current = null; pausedAt = null
        }

        val e = UsageEvents.Event()
        while (events.hasNextEvent()) {
            events.getNextEvent(e)
            val t = e.timeStamp
            if (firstEvent == null) firstEvent = t
            when (e.eventType) {
                UsageEvents.Event.ACTIVITY_RESUMED -> {
                    val pkg = e.packageName
                    if (pkg in home) {
                        if (current != null) close(t, Ending.HomeScreen, null)
                    } else if (pkg == current) {
                        pausedAt = null
                    } else {
                        if (current != null) close(t, Ending.OtherApp, pkg)
                        current = pkg; currentStart = t; pausedAt = null
                        waitingAfterUnlock?.let { u ->
                            if (t - u < 60_000) firstAfter.merge(pkg, 1, Int::plus)
                            waitingAfterUnlock = null
                        }
                    }
                }
                UsageEvents.Event.ACTIVITY_PAUSED, UsageEvents.Event.ACTIVITY_STOPPED ->
                    if (e.packageName == current && pausedAt == null) pausedAt = t
                UsageEvents.Event.SCREEN_NON_INTERACTIVE -> {
                    close(t, Ending.LockedPhone, null)
                    waitingAfterUnlock = null
                }
                UsageEvents.Event.KEYGUARD_HIDDEN -> { unlocks += t; waitingAfterUnlock = t }
            }
        }
        // Whatever is still open runs until now.
        current?.let { sessions += Session(it, currentStart, pausedAt ?: now, Ending.LockedPhone, null) }

        val start = firstEvent ?: return null
        val coveredDays = (ChronoUnit.DAYS.between(Instant.ofEpochMilli(start).atZone(zone).toLocalDate(), LocalDate.now(zone)) + 1)
            .toInt().coerceIn(1, days)
        // Days count fully except today, which counts by how much of it has passed.
        val dayWeight = (coveredDays - 1) + (LocalTime.now(zone).toSecondOfDay() / 86_400f).coerceAtLeast(0.1f)

        val distracting = HashMap<String, Boolean>()
        fun isDis(pkg: String) = distracting.getOrPut(pkg) { pkg != context.packageName && isDistracting(context, pkg, answers) }

        // Screen time by hour of day, and time after bedtime.
        val byHour = LongArray(24)
        val bedStart = minutesOf(answers[Q.SLEEP]) ?: (23 * 60)
        val bedEnd = minutesOf(answers[Q.WAKE]) ?: (7 * 60)
        var afterBed = 0L
        val perDayScreen = HashMap<LocalDate, Long>()
        screenOn.forEach { (a, b) ->
            splitByHour(a, b, zone) { pieceStart, pieceEnd ->
                val z = Instant.ofEpochMilli(pieceStart).atZone(zone)
                byHour[z.hour] += pieceEnd - pieceStart
                perDayScreen.merge(z.toLocalDate(), pieceEnd - pieceStart, Long::plus)
                val m0 = z.hour * 60 + z.minute
                val m1 = m0 + ((pieceEnd - pieceStart) / 60_000).toInt()
                afterBed += overlapMinutes(m0, m1, bedStart, bedEnd) * 60_000L
            }
        }
        val perDayDis = HashMap<LocalDate, Long>()
        reading.byApp.filterKeys { isDis(it) }.values.flatten().forEach { s ->
            splitByHour(s.start, s.end, zone) { a, b ->
                perDayDis.merge(Instant.ofEpochMilli(a).atZone(zone).toLocalDate(), b - a, Long::plus)
            }
        }
        val perDayUnlocks = unlocks.groupingBy { Instant.ofEpochMilli(it).atZone(zone).toLocalDate() }.eachCount()
        val perDay = (0 until coveredDays).map { LocalDate.now(zone).minusDays(it.toLong()) }.reversed().map { d ->
            DayTotal(d, perDayScreen[d] ?: 0, perDayDis[d] ?: 0, perDayUnlocks[d] ?: 0)
        }

        val opens = sessions.groupingBy { it.pkg }.eachCount()
        val apps = reading.perApp().map { (pkg, total) ->
            val n = (opens[pkg] ?: reading.byApp[pkg]?.size ?: 1).coerceAtLeast(1)
            AppUse(
                pkg = pkg,
                label = label(context, pkg),
                millisPerDay = (total / dayWeight).toLong(),
                opensPerDay = n / dayWeight,
                averageSession = total / n,
                distracting = isDis(pkg),
            )
        }.filter { it.millisPerDay > 30_000 }.sortedByDescending { it.millisPerDay }

        val disSessions = sessions.filter { isDis(it.pkg) && it.length > 30_000 }
        val endings = disSessions.groupingBy { it.ending }.eachCount()
        val endedInto = disSessions.mapNotNull { it.next }.groupingBy { it }.eachCount()
            .entries.sortedByDescending { it.value }.take(3).map { label(context, it.key) to it.value }
        val longest = sessions.filter { isDis(it.pkg) }.maxByOrNull { it.length }
            ?: sessions.filter { it.pkg != context.packageName }.maxByOrNull { it.length }

        val hourAvg = byHour.map { (it / dayWeight).toLong() }
        val insights = Insights(
            days = coveredDays,
            screenPerDay = (screenOn.sumOf { it.second - it.first } / dayWeight).toLong(),
            today = perDay.lastOrNull(),
            perDay = perDay,
            byHour = hourAvg,
            peakHour = hourAvg.indices.maxByOrNull { hourAvg[it] } ?: 21,
            apps = apps,
            unlocksPerDay = unlocks.size / dayWeight,
            firstAfterUnlock = firstAfter.entries.sortedByDescending { it.value }.take(3).map { label(context, it.key) to it.value },
            endings = endings,
            endedInto = endedInto,
            distractingPerDay = (reading.perApp().filterKeys { isDis(it) }.values.sum() / dayWeight).toLong(),
            afterBedtimePerDay = (afterBed / dayWeight).toLong(),
            longest = longest,
            longestLabel = longest?.let { label(context, it.pkg) },
        )
        // Keep a short summary of each finished day, so progress can be shown long after Android forgets.
        // Today isn't finished, and the oldest day may be only partly remembered by Android.
        History.save(context, perDay.dropLast(1).let { if (coveredDays < days) it.drop(1) else it })
        return insights
    }

    /** The apps used most lately, so setup can ask which ones pull you in. */
    fun recentApps(context: Context): List<String> {
        if (!hasAccess(context)) return emptyList()
        val usm = context.getSystemService(UsageStatsManager::class.java)
        val now = System.currentTimeMillis()
        val home = homeApps(context)
        return usm.queryAndAggregateUsageStats(now - 7L * 86_400_000, now)
            .values.filter { it.totalTimeInForeground > 60_000 && it.packageName !in home && it.packageName != context.packageName }
            .filter { context.packageManager.getLaunchIntentForPackage(it.packageName) != null }
            .sortedByDescending { it.totalTimeInForeground }
            .map { it.packageName }
            .take(16)
    }

    private inline fun splitByHour(a: Long, b: Long, zone: ZoneId, piece: (Long, Long) -> Unit) {
        var s = a
        while (s < b) {
            val nextHour = Instant.ofEpochMilli(s).atZone(zone).truncatedTo(ChronoUnit.HOURS).plusHours(1).toInstant().toEpochMilli()
            val e = minOf(b, nextHour)
            piece(s, e)
            s = e
        }
    }

    /** Minutes of [m0, m1) that fall inside the bedtime window, which may cross midnight. */
    private fun overlapMinutes(m0: Int, m1: Int, bedStart: Int, bedEnd: Int): Int {
        fun ov(a: Int, b: Int) = (minOf(m1, b) - maxOf(m0, a)).coerceAtLeast(0)
        return if (bedStart > bedEnd) ov(bedStart, 1440) + ov(0, bedEnd) else ov(bedStart, bedEnd)
    }

    fun minutesOf(time: String?): Int? = time?.split(":")?.takeIf { it.size == 2 }?.let {
        val h = it[0].toIntOrNull() ?: return null
        val m = it[1].toIntOrNull() ?: return null
        h * 60 + m
    }
}
