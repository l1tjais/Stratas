package com.l1tjais.stratas.data

import android.content.Context
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.snapshots.SnapshotStateMap
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import com.l1tjais.stratas.health.myWeights
import com.l1tjais.stratas.health.sharedWeights

/** A small saved key-value store whose changes show on screen at once. Kept only on this phone. */
open class KeyStore(context: Context, file: String) {
    private val prefs = context.applicationContext.getSharedPreferences(file, Context.MODE_PRIVATE)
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

    fun list(key: String): List<String> = values[key]?.let { raw ->
        runCatching { JSONArray(raw).let { a -> List(a.length()) { a.getString(it) } } }.getOrDefault(emptyList())
    } ?: emptyList()

    fun setList(key: String, items: List<String>) = set(key, if (items.isEmpty()) null else JSONArray(items).toString())

    fun records(key: String): List<Map<String, String>> = values[key]?.let { raw ->
        runCatching {
            val a = JSONArray(raw)
            List(a.length()) { i -> a.getJSONObject(i).let { o -> o.keys().asSequence().associateWith { o.getString(it) } } }
        }.getOrDefault(emptyList())
    } ?: emptyList()

    fun setRecords(key: String, items: List<Map<String, String>>) =
        set(key, if (items.isEmpty()) null else JSONArray(items.map { JSONObject(it) }).toString())
}

/** How the dashboard is laid out and colored. */
class Board private constructor(context: Context) : KeyStore(context, "board") {
    companion object {
        const val CARDS = "cards"
        const val TABS = "tabs"
        const val ACCENT = "accent"
        const val HERO = "hero"
        const val SKY = "sky"

        @Volatile private var instance: Board? = null
        fun get(context: Context): Board =
            instance ?: synchronized(this) { instance ?: Board(context).also { instance = it } }
    }
}

/**
 * What happened each day: water, mood, habits done, plans, your one thing.
 * Keys look like "2026-12-29/water".
 */
class Days private constructor(context: Context) : KeyStore(context, "days") {
    private val answers by lazy { Answers.get(context) }

    /**
     * The day you're living, which is the calendar day except late at night when your bedtime is
     * after midnight: until bedtime, things you tick off still count for the evening you're in.
     */
    fun today(): LocalDate = dayOf(LocalDateTime.now(), answers[Q.SLEEP], answers[Q.WAKE])

    fun key(what: String, day: LocalDate = today()) = "$day/$what"

    fun int(what: String, day: LocalDate = today()) = this[key(what, day)]?.toIntOrNull()
    fun float(what: String, day: LocalDate = today()) = this[key(what, day)]?.toFloatOrNull()
    fun text(what: String, day: LocalDate = today()) = this[key(what, day)]
    fun put(what: String, value: Any?, day: LocalDate = today()) = set(key(what, day), value?.toString())

    fun doneHabits(day: LocalDate = today()) = list(key(HABITS, day))
    fun toggleHabit(habit: String, day: LocalDate = today()) {
        val now = doneHabits(day)
        setList(key(HABITS, day), if (habit in now) now - habit else now + habit)
    }

    /** Days in a row the habit was done, counting today only once it's done. */
    fun streak(habit: String): Int {
        var day = today()
        if (habit !in doneHabits(day)) day = day.minusDays(1)
        var n = 0
        while (habit in doneHabits(day) && n < 3650) { n++; day = day.minusDays(1) }
        return n
    }

    fun plans(day: LocalDate = today()) = records(key(PLANS, day))
    fun setPlans(items: List<Map<String, String>>, day: LocalDate = today()) = setRecords(key(PLANS, day), items)

    /** The newest weight you logged, and its day. */
    fun lastWeight(): Pair<LocalDate, Float>? = weights().lastOrNull()

    /**
     * One weight per day, oldest first: what you logged in Stratas, and on other days what your
     * phone or scale shared. Each weigh-in counts once.
     */
    fun weights(): List<Pair<LocalDate, Float>> = com.l1tjais.stratas.health.dailyWeights(
        myWeights(), sharedWeights().map { it.key.atStartOfDay() to it.value },
    )

    companion object {
        const val WATER = "water"
        const val MOOD = "mood"
        const val WEIGHT = "weight"
        const val HABITS = "habits"
        const val PLANS = "plans"
        const val ONE = "one"
        const val ONE_DONE = "one_done"
        const val MORNING = "morning"
        const val EVENING = "evening"
        const val SLEPT = "slept"
        const val RATING = "rating"
        const val GOOD = "good_thing"

        @Volatile private var instance: Days? = null
        fun get(context: Context): Days =
            instance ?: synchronized(this) { instance ?: Days(context.applicationContext).also { instance = it } }

        /**
         * Which day [now] belongs to. With a bedtime after midnight (like 01:00), the hours between
         * midnight and bedtime still belong to the day before. Otherwise days change at midnight.
         */
        fun dayOf(now: LocalDateTime, sleep: String?, wake: String?): LocalDate {
            val s = sleep?.let { runCatching { LocalTime.parse(it) }.getOrNull() } ?: return now.toLocalDate()
            val w = wake?.let { runCatching { LocalTime.parse(it) }.getOrNull() } ?: LocalTime.of(7, 0)
            val afterMidnight = s.isAfter(LocalTime.MIDNIGHT) && s.isBefore(LocalTime.NOON) && s.isBefore(w)
            return if (afterMidnight && now.toLocalTime().isBefore(s)) now.toLocalDate().minusDays(1) else now.toLocalDate()
        }
    }
}
