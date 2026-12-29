package com.l1tjais.stratas.limits

import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import android.provider.Telephony
import android.telecom.TelecomManager
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.snapshots.SnapshotStateMap
import com.l1tjais.stratas.Away
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.time.ZoneId

/**
 * Daily time limits for apps you pick. Off until you set one. Everything stays on the phone.
 *
 * When an app's time for the day is used up, [LimitWatcher] covers it with [BlockActivity].
 * More time is always possible, but each extra stretch on the same day asks a bit more of you
 * (see [Ladder]). Everything starts fresh at midnight.
 */
class Limits private constructor(context: Context) {
    private val app = context.applicationContext
    private val prefs = app.getSharedPreferences("limits", Context.MODE_PRIVATE)

    /** Minutes allowed per day, by app. */
    val minutes: SnapshotStateMap<String, Int> = mutableStateMapOf<String, Int>().apply {
        prefs.getString(KEY_APPS, null)?.let { raw ->
            runCatching { JSONObject(raw).let { o -> o.keys().forEach { put(it, o.getInt(it)) } } }
        }
    }

    /** The main switch. Turning it off stops all blocking at once. */
    val on = mutableStateOf(prefs.getBoolean(KEY_ON, true))

    fun setOn(value: Boolean) {
        on.value = value
        prefs.edit().putBoolean(KEY_ON, value).apply()
    }

    fun set(pkg: String, mins: Int?) {
        if (mins == null) minutes.remove(pkg) else minutes[pkg] = mins
        prefs.edit().putString(KEY_APPS, JSONObject(minutes.toMap()).toString()).apply()
    }

    /** True when this app is limited right now (the switch is on and it has a limit). */
    fun isLimited(pkg: String) = on.value && pkg in minutes && !neverBlock(app, pkg)

    // Extra time, counted per app and per day.

    private fun today() = LocalDate.now().toString()

    /** How many times you asked for more time in this app today. */
    fun extensionsToday(pkg: String): Int = prefs.getInt("ext/${today()}/$pkg", 0)

    /** Extra minutes added to this app today. */
    fun extraMinutesToday(pkg: String): Int = prefs.getInt("extra/${today()}/$pkg", 0)

    fun allowedMillisToday(pkg: String): Long = ((minutes[pkg] ?: 0) + extraMinutesToday(pkg)) * 60_000L

    fun grantExtra(pkg: String, mins: Int, reason: String?) {
        val d = today()
        prefs.edit()
            .putInt("ext/$d/$pkg", extensionsToday(pkg) + 1)
            .putInt("extra/$d/$pkg", extraMinutesToday(pkg) + mins)
            .apply()
        if (!reason.isNullOrBlank()) addReason(pkg, reason.trim())
        clearOldDays()
    }

    /** The reasons you gave for wanting more time, newest first, so you can look back on them. */
    fun reasons(): List<Reason> = prefs.getString(KEY_REASONS, null)?.let { raw ->
        runCatching {
            val a = JSONArray(raw)
            List(a.length()) { i -> a.getJSONObject(i).let { Reason(it.getString("date"), it.getString("pkg"), it.getString("why")) } }
        }.getOrNull()
    } ?: emptyList()

    private fun addReason(pkg: String, why: String) {
        val list = listOf(Reason(today(), pkg, why)) + reasons().take(49)
        val a = JSONArray(list.map { JSONObject(mapOf("date" to it.date, "pkg" to it.pkg, "why" to it.why)) })
        prefs.edit().putString(KEY_REASONS, a.toString()).apply()
    }

    private fun clearOldDays() {
        val d = today()
        val e = prefs.edit()
        prefs.all.keys.filter { (it.startsWith("ext/") || it.startsWith("extra/")) && !it.contains("/$d/") }.forEach { e.remove(it) }
        e.apply()
    }

    data class Reason(val date: String, val pkg: String, val why: String)

    companion object {
        private const val KEY_APPS = "apps"
        private const val KEY_ON = "on"
        private const val KEY_REASONS = "reasons"

        @Volatile private var instance: Limits? = null
        fun get(context: Context): Limits =
            instance ?: synchronized(this) { instance ?: Limits(context).also { instance = it } }

        /**
         * Apps that can never be limited: Stratas itself, the phone and calls, messages,
         * contacts, emergency, settings, the home screen and Android's own screens.
         */
        fun neverBlock(context: Context, pkg: String): Boolean {
            if (pkg == context.packageName || pkg in AlwaysAllowed) return true
            if (AlwaysAllowedParts.any { pkg.contains(it, ignoreCase = true) }) return true
            val pm = context.packageManager
            val home = pm.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME), PackageManager.MATCH_ALL)
            if (home.any { it.activityInfo.packageName == pkg }) return true
            val dialer = runCatching { context.getSystemService(TelecomManager::class.java)?.defaultDialerPackage }.getOrNull()
            val sms = runCatching { Telephony.Sms.getDefaultSmsPackage(context) }.getOrNull()
            return pkg == dialer || pkg == sms
        }

        private val AlwaysAllowed = setOf(
            "android", "com.android.systemui", "com.android.settings", "com.android.phone", "com.android.server.telecom",
            "com.android.emergency", "com.android.contacts", "com.android.dialer", "com.android.mms",
            "com.google.android.dialer", "com.google.android.apps.messaging", "com.google.android.contacts",
            "com.samsung.android.dialer", "com.samsung.android.incallui", "com.samsung.android.messaging",
            "com.samsung.android.app.contacts", "com.samsung.android.contacts", "com.samsung.android.emergency",
            "com.sec.android.app.launcher", "com.samsung.android.app.telephonyui", "com.sec.android.app.safetyassurance",
            "com.google.android.permissioncontroller", "com.android.permissioncontroller",
            "com.google.android.packageinstaller", "com.android.packageinstaller",
            "com.samsung.android.lool", // Device care
        )
        private val AlwaysAllowedParts = listOf("emergency", "incallui", "telecom", ".dialer")

        // Is the watcher allowed to run?

        fun watcherOn(context: Context): Boolean {
            val me = ComponentName(context, LimitWatcher::class.java)
            val list = Settings.Secure.getString(context.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES) ?: return false
            return list.split(':').any { ComponentName.unflattenFromString(it) == me }
        }

        /** Opens Android's accessibility list, with Stratas highlighted where the phone supports it. */
        fun openWatcherSettings(context: Context) {
            Away.markOwnTrip()
            val name = ComponentName(context, LimitWatcher::class.java).flattenToString()
            val args = android.os.Bundle().apply { putString(":settings:fragment_args_key", name) }
            val intent = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
                .putExtra(":settings:fragment_args_key", name)
                .putExtra(":settings:show_fragment_args", args)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            runCatching { context.startActivity(intent) }
        }

        /** Stratas's App info page, where "Allow restricted settings" lives. */
        fun openAppInfo(context: Context) {
            Away.markOwnTrip()
            runCatching {
                context.startActivity(
                    Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null))
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                )
            }
        }

        /**
         * How long this app has been open today, in milliseconds, from Android's own usage record.
         * Counts from midnight, so limits start fresh every day.
         */
        fun usedToday(context: Context, pkg: String): Long = usedTodayAll(context)[pkg] ?: 0L

        /** Time in all apps today, leaving out the home screen and Stratas itself. */
        fun appTimeToday(context: Context, all: Map<String, Long> = usedTodayAll(context)): Long {
            val home = context.packageManager.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME), PackageManager.MATCH_ALL)
                .map { it.activityInfo.packageName }.toSet()
            return all.filterKeys { it != context.packageName && it != "com.android.systemui" && it !in home }.values.sum()
        }

        fun usedTodayAll(context: Context): Map<String, Long> {
            val usm = context.getSystemService(UsageStatsManager::class.java) ?: return emptyMap()
            val from = LocalDate.now().atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
            val now = System.currentTimeMillis()
            val events = runCatching { usm.queryEvents(from, now) }.getOrNull() ?: return emptyMap()
            val total = HashMap<String, Long>()
            val openSince = HashMap<String, Long>()
            val seen = HashSet<String>()
            val e = UsageEvents.Event()
            while (events.hasNextEvent()) {
                events.getNextEvent(e)
                val pkg = e.packageName ?: continue
                when (e.eventType) {
                    UsageEvents.Event.ACTIVITY_RESUMED -> { if (pkg !in openSince) openSince[pkg] = e.timeStamp; seen += pkg }
                    UsageEvents.Event.ACTIVITY_PAUSED, UsageEvents.Event.ACTIVITY_STOPPED -> {
                        // Open since before midnight: count from midnight.
                        val start = openSince.remove(pkg) ?: if (pkg !in seen && e.eventType == UsageEvents.Event.ACTIVITY_PAUSED) from else null
                        if (start != null) total.merge(pkg, e.timeStamp - start, Long::plus)
                        seen += pkg
                    }
                    UsageEvents.Event.SCREEN_NON_INTERACTIVE -> {
                        openSince.forEach { (p, s) -> total.merge(p, e.timeStamp - s, Long::plus) }
                        openSince.clear()
                    }
                }
            }
            openSince.forEach { (p, s) -> total.merge(p, now - s, Long::plus) }
            return total
        }
    }
}

/**
 * What it takes to get more time, step by step. The more often you ask on the same day,
 * the longer the pause, the more you're asked, and the less time you get.
 */
data class Ladder(
    /** Seconds to wait before more time can be added. */
    val waitSeconds: Int,
    /** Minutes you get. */
    val minutes: Int,
    /** A slow breath with the sunrise while you wait. */
    val breathe: Boolean = false,
    /** You type why you want to keep going. */
    val askWhy: Boolean = false,
    /** Today's total is shown next to your goal while you wait. */
    val showTotals: Boolean = false,
    /** You type this sentence exactly. */
    val sentence: Boolean = false,
) {
    companion object {
        fun step(timesAlready: Int): Ladder = when (timesAlready) {
            0 -> Ladder(waitSeconds = 16, minutes = 10, breathe = true)
            1 -> Ladder(waitSeconds = 20, minutes = 5, askWhy = true)
            2 -> Ladder(waitSeconds = 60, minutes = 3, showTotals = true)
            // From the fourth time on: a whole sentence, and the wait grows each time (up to 3 minutes).
            else -> Ladder(waitSeconds = (90 + (timesAlready - 3) * 30).coerceAtMost(180), minutes = 3, showTotals = true, sentence = true)
        }
    }
}
