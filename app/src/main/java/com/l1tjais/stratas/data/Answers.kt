package com.l1tjais.stratas.data

import android.content.Context
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.snapshots.SnapshotStateMap
import org.json.JSONArray
import org.json.JSONObject

/**
 * Everything you told Stratas during setup (and later), kept only on this phone.
 * Each answer is saved the moment you give it, so leaving halfway loses nothing.
 * The screen reads from [values], so changes show up everywhere at once.
 */
class Answers private constructor(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("answers", Context.MODE_PRIVATE)
    val values: SnapshotStateMap<String, String> = mutableStateMapOf<String, String>().apply {
        prefs.all.forEach { (k, v) -> if (v is String) put(k, v) }
    }

    operator fun get(key: String): String? = values[key]

    operator fun set(key: String, value: String?) {
        if (value.isNullOrBlank()) {
            values.remove(key); prefs.edit().remove(key).apply()
        } else {
            values[key] = value; prefs.edit().putString(key, value).apply()
        }
    }

    fun int(key: String): Int? = values[key]?.toIntOrNull()
    fun float(key: String): Float? = values[key]?.toFloatOrNull()
    fun setNumber(key: String, value: Number?) = set(key, value?.toString())

    fun list(key: String): List<String> = values[key]?.let { raw ->
        runCatching { JSONArray(raw).let { a -> List(a.length()) { a.getString(it) } } }.getOrDefault(emptyList())
    } ?: emptyList()

    fun setList(key: String, items: List<String>) = set(key, if (items.isEmpty()) null else JSONArray(items).toString())

    fun toggle(key: String, item: String) {
        val now = list(key)
        setList(key, if (item in now) now - item else now + item)
    }

    fun has(key: String, item: String) = item in list(key)

    /** A list of small records, such as the people who matter to you. */
    fun records(key: String): List<Map<String, String>> = values[key]?.let { raw ->
        runCatching {
            val a = JSONArray(raw)
            List(a.length()) { i ->
                val o = a.getJSONObject(i)
                o.keys().asSequence().associateWith { o.getString(it) }
            }
        }.getOrDefault(emptyList())
    } ?: emptyList()

    fun setRecords(key: String, items: List<Map<String, String>>) =
        set(key, if (items.isEmpty()) null else JSONArray(items.map { JSONObject(it) }).toString())

    val name: String? get() = this[Q.NAME]?.trim()?.takeIf { it.isNotEmpty() }
    val setupDone: Boolean get() = this[Q.SETUP_DONE] == "yes"

    companion object {
        @Volatile private var instance: Answers? = null
        fun get(context: Context): Answers =
            instance ?: synchronized(this) { instance ?: Answers(context).also { instance = it } }
    }
}

/** The names answers are saved under. */
object Q {
    const val SETUP_DONE = "setup_done"
    const val SETUP_CHAPTER = "setup_chapter"
    const val INTRO_SEEN = "intro_seen"

    // You
    const val NAME = "name"
    const val BIRTHDAY = "birthday"
    const val UNITS = "units"
    const val CURRENCY = "currency"
    const val THEME = "theme"

    // Your day
    const val WAKE = "wake_time"
    const val SLEEP = "sleep_time"
    const val OCCUPATION = "occupation"
    const val WORK_DAYS = "work_days"
    const val WORK_START = "work_start"
    const val WORK_END = "work_end"
    const val ENERGY = "best_energy"

    // Life areas
    const val AREAS = "areas"

    // Money
    const val PAY_RHYTHM = "pay_rhythm"
    const val PAYDAY = "payday"
    /** What comes in each payday. */
    const val INCOME = "income"
    /** For weekly and two-weekly pay: one real payday to count from. */
    const val PAY_ANCHOR = "pay_anchor"
    const val MONTHLY_BUDGET = "monthly_budget"
    const val SAVE_GOAL = "monthly_saving"
    const val MONEY_WISHES = "money_wishes"

    // Health and body
    const val HEIGHT = "height_cm"
    const val WEIGHT = "weight_kg"
    const val GOAL_WEIGHT = "goal_weight_kg"
    const val HEALTH_FOCUS = "health_focus"
    const val SLEEP_GOAL = "sleep_goal_hours"
    const val STEPS_GOAL = "steps_goal"
    const val ACTIVITY = "activity_level"
    const val WATER_GOAL = "water_goal_glasses"
    /** Only if you turned calories on and chose one yourself. Never below 1,200. */
    const val CALORIE_GOAL = "calorie_goal"

    // People
    const val PEOPLE = "people"
    const val PEOPLE_WISH = "people_wish"

    // Habits and mind
    const val HABITS_BUILD = "habits_build"
    const val HABITS_BREAK = "habits_break"
    const val MIND = "mind_wishes"
    const val PLANS = "plan_style"

    // Screen time
    const val PULLS = "screen_pulls"
    const val WHY = "screen_why"
    const val WORST_TIMES = "screen_worst_times"
    const val SCREEN_NOW = "screen_hours_now"
    const val SCREEN_GOAL = "screen_hours_goal"
    const val PICKUPS_GUESS = "pickups_guess"
    const val INSTEAD = "instead_of_phone"
    const val NUDGE = "nudge_style"
    const val DISTRACTING_APPS = "distracting_apps"

    // Goal
    const val GOAL_3M = "goal_3_months"
    const val GOAL_WHY = "goal_why"
    const val FIRST_FOCUS = "first_focus"
}
