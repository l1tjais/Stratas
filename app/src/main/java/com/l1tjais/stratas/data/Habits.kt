package com.l1tjais.stratas.data

import android.content.Context
import com.l1tjais.stratas.habits.Habit
import com.l1tjais.stratas.habits.HabitKind
import com.l1tjais.stratas.habits.HabitLog
import com.l1tjais.stratas.habits.Pause
import com.l1tjais.stratas.habits.Schedule
import com.l1tjais.stratas.habits.onToday
import org.json.JSONArray
import org.json.JSONObject
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.WeekFields
import java.util.Locale
import java.util.UUID

/**
 * Your habits: what, how often, when and how much. Kept only on this phone. What you did each day
 * stays in [Days] ("2026-12-29/habits"), so the history from before this list existed is kept.
 */
class Habits private constructor(context: Context) : KeyStore(context, "habits") {
    private val answers = Answers.get(context)
    private val days = Days.get(context)
    private val board = Board.get(context)
    private var cache: Pair<String?, List<Habit>> = null to emptyList()

    init {
        // Once: bring over the habits picked in setup, with the times set on Your day and their history.
        if (this[ALL] == null && this[MIGRATED] == null) {
            val firstTick = mutableMapOf<String, LocalDate>()
            days.values.keys.filter { it.endsWith("/" + Days.HABITS) }.forEach { k ->
                val day = runCatching { LocalDate.parse(k.substringBefore('/')) }.getOrNull() ?: return@forEach
                days.list(k).forEach { n -> if (firstTick[n]?.isAfter(day) != false) firstTick[n] = day }
            }
            val today = days.today()
            val list = answers.list(Q.HABITS_BUILD).distinct().map { n ->
                val created = minOf(firstTick[n] ?: today, today)
                Habit(newId(), n, HabitKind.Build, listOf(created to Schedule.Daily), time = board["habit_time/$n"], created = created)
            }
            if (list.isNotEmpty()) saveAll(list)
            this[MIGRATED] = "yes"
        }
    }

    /** Every habit, removed ones too, in your order. Reading this on screen keeps the screen up to date. */
    fun all(): List<Habit> {
        val raw = this[ALL]
        if (raw == cache.first) return cache.second
        val list = raw?.let { r -> runCatching { JSONArray(r).let { a -> List(a.length()) { a.getJSONObject(it) }.mapNotNull(::habit) } }.getOrNull() } ?: emptyList()
        cache = raw to list
        return list
    }

    fun active() = all().filter { it.active }
    fun find(id: String?) = all().firstOrNull { it.id == id }
    fun named(name: String) = all().firstOrNull { it.name.equals(name, ignoreCase = true) }

    fun saveAll(list: List<Habit>) {
        set(ALL, if (list.isEmpty()) null else JSONArray(list.map(::json)).toString())
        mirror(list)
    }
    fun add(h: Habit) = saveAll(all() + h)
    fun update(h: Habit) = saveAll(all().map { if (it.id == h.id) h else it })
    fun update(id: String, change: (Habit) -> Habit) = find(id)?.let { update(change(it)) }
    fun move(id: String, by: Int) {
        val list = all().toMutableList()
        val i = list.indexOfFirst { it.id == id }
        val j = i + by
        if (i < 0 || j !in list.indices) return
        list.add(j, list.removeAt(i))
        saveAll(list)
    }

    /** Takes it off your list from today. Its history stays, and adding it again brings it back. */
    fun archive(id: String) = update(id) { it.copy(archived = days.today()) }

    fun pause(id: String, on: Boolean) = update(id) { h ->
        val today = days.today()
        when {
            on && !h.paused -> h.copy(pauses = h.pauses + Pause(today, null))
            !on && h.paused -> {
                // A pause started and ended on the same day leaves no trace.
                val last = h.pauses.last()
                val end = today.minusDays(1)
                h.copy(pauses = h.pauses.dropLast(1) + listOfNotNull(if (end.isBefore(last.from)) null else last.copy(to = end)))
            }
            else -> h
        }
    }

    /** Adds a habit, or brings back one with the same name, with its history. */
    fun addOrRestore(h: Habit): Habit {
        val old = named(h.name)
        return if (old != null) {
            val back = old.restored(days.today()).copy(kind = h.kind, time = h.time ?: old.time, target = h.target ?: old.target, unit = h.unit.ifBlank { old.unit }, small = h.small ?: old.small)
                .withSchedule(h.schedule, days.today())
            update(back); back
        } else { add(h); h }
    }

    /** The habits that belong on [day]'s list. */
    fun forDay(day: LocalDate = days.today()): List<Habit> {
        val log = days.habitLog()
        val first = board.firstDay()
        return active().filter { it.onToday(day, log, first) }
    }

    /**
     * Setup still keeps a list of habits to build. Picking one there adds it here; unpicking one
     * there takes it off. Habits added here are written back, so both always agree.
     */
    fun syncFromSetup() {
        val want = answers.list(Q.HABITS_BUILD).map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        val builds = active().filter { it.kind == HabitKind.Build }
        val have = builds.map { it.name.lowercase() }.toSet()
        val wantLower = want.map { it.lowercase() }.toSet()
        if (want.all { it.lowercase() in have } && builds.all { it.name.lowercase() in wantLower }) return
        val today = days.today()
        var list = all().map { h -> if (h.active && h.kind == HabitKind.Build && h.name.lowercase() !in wantLower) h.copy(archived = today) else h }
        want.filter { it.lowercase() !in have }.forEach { n ->
            val old = list.firstOrNull { it.name.equals(n, ignoreCase = true) }
            list = if (old != null) list.map { if (it.id == old.id) it.restored(today) else it }
            else list + Habit(newId(), n, HabitKind.Build, listOf(today to Schedule.Daily), created = today)
        }
        saveAll(list)
    }

    private fun mirror(list: List<Habit>) {
        val names = list.filter { it.active && it.kind == HabitKind.Build }.map { it.name }
        if (answers.list(Q.HABITS_BUILD) != names) answers.setList(Q.HABITS_BUILD, names)
    }

    /**
     * Gives a habit a new name everywhere: its ticks, amounts and days off, and goals that count it.
     */
    fun rename(id: String, to: String, goals: Goals) {
        val h = find(id) ?: return
        val new = to.trim()
        if (new.isEmpty() || new == h.name) return
        val old = h.name
        days.values.keys.toList().forEach { k ->
            when {
                k.endsWith("/" + Days.HABITS) || k.endsWith("/habits_auto") || k.endsWith("/" + SKIP) -> {
                    val l = days.list(k)
                    if (old in l) days.setList(k, l.map { if (it == old) new else it }.distinct())
                }
                k.endsWith("/amt/$old") -> { days[k.removeSuffix(old) + new] = days[k]; days[k] = null }
            }
        }
        goals.saveAll(goals.all().map { if (it.habit == old) it.copy(habit = new) else it })
        update(h.copy(name = new))
    }

    companion object {
        const val ALL = "all"
        const val MIGRATED = "migrated"
        const val SKIP = "habit_skip"
        const val OFF = "habits_off"
        const val DISMISSED = "ideas_dismissed"

        fun newId() = UUID.randomUUID().toString().take(8)

        @Volatile private var instance: Habits? = null
        fun get(context: Context): Habits =
            instance ?: synchronized(this) { instance ?: Habits(context.applicationContext).also { instance = it } }

        val current: Habits? get() = instance

        fun json(h: Habit): JSONObject = JSONObject().apply {
            put("id", h.id); put("name", h.name); put("kind", h.kind.name)
            put("plan", JSONArray(h.plan.map { JSONObject().put("from", it.first.toString()).put("s", it.second.encode()) }))
            h.time?.let { put("time", it) }
            h.target?.let { put("target", it.toDouble()) }
            put("unit", h.unit)
            h.small?.let { put("small", it) }
            put("created", h.created.toString())
            put("pauses", JSONArray(h.pauses.map { p -> JSONObject().put("from", p.from.toString()).apply { p.to?.let { put("to", it.toString()) } } }))
            h.archived?.let { put("archived", it.toString()) }
            h.why?.let { put("why", it) }
        }

        fun habit(o: JSONObject): Habit? = runCatching {
            fun date(k: String) = o.optString(k).takeIf { it.isNotEmpty() }?.let { LocalDate.parse(it) }
            val created = date("created") ?: LocalDate.now()
            val plan = o.optJSONArray("plan")?.let { a ->
                List(a.length()) { a.getJSONObject(it) }.mapNotNull { p -> Schedule.decode(p.optString("s"))?.let { LocalDate.parse(p.getString("from")) to it } }
            }?.sortedBy { it.first }?.takeIf { it.isNotEmpty() } ?: listOf(created to Schedule.Daily)
            Habit(
                id = o.getString("id"), name = o.getString("name"),
                kind = runCatching { HabitKind.valueOf(o.optString("kind")) }.getOrDefault(HabitKind.Build),
                plan = plan,
                time = o.optString("time").takeIf { it.isNotEmpty() },
                target = if (o.has("target")) o.getDouble("target").toFloat() else null,
                unit = o.optString("unit"),
                small = o.optString("small").takeIf { it.isNotEmpty() },
                created = created,
                pauses = o.optJSONArray("pauses")?.let { a -> List(a.length()) { a.getJSONObject(it) }.map { p -> Pause(LocalDate.parse(p.getString("from")), p.optString("to").takeIf { it.isNotEmpty() }?.let { LocalDate.parse(it) }) } } ?: emptyList(),
                archived = date("archived"),
                why = o.optString("why").takeIf { it.isNotEmpty() },
            )
        }.getOrNull()
    }
}

// ---------- What you did each day, kept in Days ----------

/** Ticks, skips and days off, as the habit maths reads them. */
fun Days.habitLog() = HabitLog(
    done = { doneHabits(it) },
    skipped = { list(key(Habits.SKIP, it)) },
    dayOff = { text(Habits.OFF, it) == "yes" },
)

fun Days.amount(h: Habit, day: LocalDate = today()): Float? = float("amt/${h.name}", day)

/** Logs how much you did; reaching the amount ticks the habit off, going under unticks it. */
fun Days.setAmount(h: Habit, v: Float?, day: LocalDate = today()) {
    put("amt/${h.name}", v?.takeIf { it > 0f })
    val target = h.target ?: return
    val done = doneHabits(day)
    val reached = (v ?: 0f) >= target
    if (reached && h.name !in done) setList(key(Days.HABITS, day), done + h.name)
    else if (!reached && h.name in done) setList(key(Days.HABITS, day), done - h.name)
}

fun Days.setHabitDone(name: String, done: Boolean, day: LocalDate = today()) {
    val now = doneHabits(day)
    if (done && name !in now) setList(key(Days.HABITS, day), now + name)
    else if (!done && name in now) setList(key(Days.HABITS, day), now - name)
}

fun Days.skipped(name: String, day: LocalDate = today()) = name in list(key(Habits.SKIP, day))
fun Days.setSkipped(name: String, on: Boolean, day: LocalDate = today()) {
    val now = list(key(Habits.SKIP, day))
    setList(key(Habits.SKIP, day), if (on) (now + name).distinct() else now - name)
}

fun Days.dayOff(day: LocalDate = today()) = text(Habits.OFF, day) == "yes"
fun Days.setDayOff(on: Boolean, day: LocalDate = today()) = put(Habits.OFF, if (on) "yes" else null, day)

/** The first day of your week: your choice, or what's usual where you live. */
fun Board.firstDay(): DayOfWeek = this["week_start"]?.toIntOrNull()?.let { DayOfWeek.of(it.coerceIn(1, 7)) }
    ?: WeekFields.of(Locale.getDefault()).firstDayOfWeek
