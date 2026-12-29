package com.l1tjais.stratas.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.util.UUID

/** What a goal measures, and where its numbers come from. */
enum class GoalKind(val label: String, val line: String) {
    Weight("Weight", "Fills in from the weights you log"),
    Walk("Steps a day", "Fills in from your steps, as a week's average"),
    Sleep("Sleep", "Fills in from your nights, as a week's average"),
    Moves("Workouts a week", "Counts your workouts over the last 7 days"),
    Touch("Keeping in touch", "Counts the times you're in touch with people who matter, over 7 days"),
    Screen("Phone time", "Fills in by itself from your phone use"),
    Money("Saving money", "Fills in from Money as you put aside, or set it yourself"),
    Habit("A habit", "Counts the days you tick it off"),
    Number("A number", "Books, km, sessions: anything you can count"),
    Steps("Just steps", "Done when the steps are done"),
}

data class Step(val id: String, val text: String, val added: LocalDate, val done: LocalDate? = null) {
    val isDone get() = done != null
}

data class Entry(val day: LocalDate, val value: Float)

/**
 * A goal: where you started, where you want to be, by when, and the small steps that get you there.
 * Numbers are kept in one unit (kg, hours a day, money, days, or your own unit).
 */
data class Goal(
    val id: String = UUID.randomUUID().toString().take(8),
    val title: String,
    val kind: GoalKind,
    val start: Float? = null,
    val target: Float? = null,
    /** For a number goal: what you count, like "books". */
    val unit: String = "",
    /** For a habit goal: which habit's ticks count. */
    val habit: String? = null,
    val created: LocalDate = LocalDate.now(),
    val due: LocalDate? = null,
    val why: String? = null,
    val steps: List<Step> = emptyList(),
    val log: List<Entry> = emptyList(),
    val tint: String? = null,
    /** Which suggestion it came from, so it isn't suggested again. */
    val from: String? = null,
    val finished: LocalDate? = null,
    val paused: Boolean = false,
    /** The last quarter (1 to 4) that was celebrated, so each is celebrated once. */
    val celebrated: Int = 0,
) {
    val active get() = finished == null && !paused
    val nextStep get() = steps.firstOrNull { !it.isDone }
    val numeric get() = kind != GoalKind.Steps

    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id); put("title", title); put("kind", kind.name)
        start?.let { put("start", it.toDouble()) }; target?.let { put("target", it.toDouble()) }
        put("unit", unit); habit?.let { put("habit", it) }
        put("created", created.toString()); due?.let { put("due", it.toString()) }; why?.let { put("why", it) }
        put("steps", JSONArray(steps.map { s -> JSONObject().put("id", s.id).put("text", s.text).put("added", s.added.toString()).apply { s.done?.let { put("done", it.toString()) } } }))
        put("log", JSONArray(log.map { e -> JSONObject().put("day", e.day.toString()).put("v", e.value.toDouble()) }))
        tint?.let { put("tint", it) }; from?.let { put("from", it) }; finished?.let { put("finished", it.toString()) }
        put("paused", paused); put("celebrated", celebrated)
    }

    companion object {
        fun newStep(text: String) = Step(UUID.randomUUID().toString().take(8), text.trim(), LocalDate.now())

        fun fromJson(o: JSONObject): Goal? = runCatching {
            fun date(k: String) = o.optString(k).takeIf { it.isNotEmpty() }?.let { LocalDate.parse(it) }
            fun num(k: String) = if (o.has(k)) o.getDouble(k).toFloat() else null
            val steps = o.optJSONArray("steps")?.let { a ->
                List(a.length()) { i -> a.getJSONObject(i).let { s -> Step(s.getString("id"), s.getString("text"), LocalDate.parse(s.getString("added")), s.optString("done").takeIf { it.isNotEmpty() }?.let { LocalDate.parse(it) }) } }
            } ?: emptyList()
            val log = o.optJSONArray("log")?.let { a ->
                List(a.length()) { i -> a.getJSONObject(i).let { e -> Entry(LocalDate.parse(e.getString("day")), e.getDouble("v").toFloat()) } }
            } ?: emptyList()
            Goal(
                id = o.getString("id"), title = o.getString("title"), kind = GoalKind.valueOf(o.getString("kind")),
                start = num("start"), target = num("target"), unit = o.optString("unit"),
                habit = o.optString("habit").takeIf { it.isNotEmpty() },
                created = date("created") ?: LocalDate.now(), due = date("due"), why = o.optString("why").takeIf { it.isNotEmpty() },
                steps = steps, log = log, tint = o.optString("tint").takeIf { it.isNotEmpty() },
                from = o.optString("from").takeIf { it.isNotEmpty() }, finished = date("finished"),
                paused = o.optBoolean("paused"), celebrated = o.optInt("celebrated"),
            )
        }.getOrNull()
    }
}

/**
 * Your goals and how you feel about each part of life over time. Kept only on this phone.
 * Goals are stored in your order under "all"; check-ins under "feel/2026-12-29".
 */
class Goals private constructor(context: Context) : KeyStore(context, "goals") {
    private var cache: Pair<String?, List<Goal>> = null to emptyList()

    /** Every goal, in your order. Reading this on screen keeps the screen up to date. */
    fun all(): List<Goal> {
        val raw = this[ALL]
        if (raw == cache.first) return cache.second
        val list = raw?.let { r -> runCatching { JSONArray(r).let { a -> List(a.length()) { a.getJSONObject(it) }.mapNotNull(Goal::fromJson) } }.getOrNull() } ?: emptyList()
        cache = raw to list
        return list
    }

    fun active() = all().filter { it.active }
    fun find(id: String?) = all().firstOrNull { it.id == id }

    fun saveAll(goals: List<Goal>) = set(ALL, if (goals.isEmpty()) null else JSONArray(goals.map { it.toJson() }).toString())
    fun add(goal: Goal) = saveAll(all() + goal)
    fun update(goal: Goal) = saveAll(all().map { if (it.id == goal.id) goal else it })
    fun update(id: String, change: (Goal) -> Goal) = find(id)?.let { update(change(it)) }
    fun remove(id: String) = saveAll(all().filter { it.id != id })
    fun move(id: String, by: Int) {
        val list = all().toMutableList()
        val i = list.indexOfFirst { it.id == id }
        val j = i + by
        if (i < 0 || j !in list.indices) return
        list.add(j, list.removeAt(i))
        saveAll(list)
    }

    fun setStepDone(goalId: String, stepId: String, done: Boolean) = update(goalId) { g ->
        g.copy(steps = g.steps.map { if (it.id == stepId) it.copy(done = if (done) LocalDate.now() else null) else it })
    }

    /** The next step of each active goal, in your order. */
    fun nextSteps(): List<Pair<Goal, Step>> = active().mapNotNull { g -> g.nextStep?.let { g to it } }

    // ---- How life feels, 1 to 10, over time ----

    fun checkIn(ratings: Map<String, Int>, day: LocalDate = LocalDate.now()) =
        set("$FEEL/$day", JSONObject(ratings.mapValues { it.value }).toString())

    /** Every check-in, oldest first. */
    fun checkIns(): List<Pair<LocalDate, Map<String, Int>>> = values.entries
        .filter { it.key.startsWith("$FEEL/") }
        .mapNotNull { e ->
            runCatching {
                val o = JSONObject(e.value)
                LocalDate.parse(e.key.substringAfter('/')) to o.keys().asSequence().associateWith { o.getInt(it) }
            }.getOrNull()
        }
        .sortedBy { it.first }

    companion object {
        const val ALL = "all"
        const val FEEL = "feel"
        /** Which goal step today's one thing came from: "goalId/stepId". Kept in [Days]. */
        const val ONE_STEP = "one_step"

        @Volatile private var instance: Goals? = null
        fun get(context: Context): Goals =
            instance ?: synchronized(this) { instance ?: Goals(context).also { instance = it } }
    }
}
