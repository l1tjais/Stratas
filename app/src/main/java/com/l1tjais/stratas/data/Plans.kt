package com.l1tjais.stratas.data

import android.content.Context
import com.l1tjais.stratas.plans.Occurrence
import com.l1tjais.stratas.plans.Plan
import com.l1tjais.stratas.plans.PlanStep
import com.l1tjais.stratas.plans.Repeat
import com.l1tjais.stratas.plans.moveTo
import com.l1tjais.stratas.plans.occurrences
import com.l1tjais.stratas.plans.setDone
import com.l1tjais.stratas.plans.skip
import com.l1tjais.stratas.plans.unfinished
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.util.UUID

/**
 * Your plans: one-offs and repeats, with times, steps and goals. Kept only on this phone.
 * Plans made before this list existed (kept day by day in [Days]) are brought over once.
 */
class Plans private constructor(context: Context) : KeyStore(context, "plans") {
    private val days = Days.get(context)
    private val goals = Goals.get(context)
    private var cache: Pair<String?, List<Plan>> = null to emptyList()

    init {
        if (this[ALL] == null && this[MIGRATED] == null) {
            val today = days.today()
            val old = days.values.keys.filter { it.endsWith("/" + Days.PLANS) }.flatMap { k ->
                val day = runCatching { LocalDate.parse(k.substringBefore('/')) }.getOrNull() ?: return@flatMap emptyList()
                days.records(k).mapNotNull { r ->
                    val text = r["text"]?.trim()?.takeIf { it.isNotEmpty() } ?: return@mapNotNull null
                    val done = r["done"] == "yes"
                    // Old plans that didn't happen more than a week ago are kept, but not brought back up.
                    Plan(newId(), text, day, r["time"], done = if (done) day else null, letGo = !done && day.isBefore(today.minusDays(7)))
                }
            }
            if (old.isNotEmpty()) saveAll(old)
            this[MIGRATED] = "yes"
        }
    }

    fun all(): List<Plan> {
        val raw = this[ALL]
        if (raw == cache.first) return cache.second
        val list = raw?.let { r -> runCatching { JSONArray(r).let { a -> List(a.length()) { a.getJSONObject(it) }.mapNotNull(::plan) } }.getOrNull() } ?: emptyList()
        cache = raw to list
        return list
    }

    fun find(id: String?) = all().firstOrNull { it.id == id }
    fun saveAll(list: List<Plan>) = set(ALL, if (list.isEmpty()) null else JSONArray(list.map(::json)).toString())
    fun add(p: Plan) = saveAll(all() + p)
    fun update(p: Plan) = saveAll(all().map { if (it.id == p.id) p else it })
    fun update(id: String, change: (Plan) -> Plan) = find(id)?.let { update(change(it)) }

    /** Removes a plan. A goal step it stood for goes too, unless that step is already done. */
    fun remove(id: String) {
        val p = find(id) ?: return
        p.goal?.let { link ->
            val g = goals.find(link.substringBefore('/'))
            val s = g?.steps?.firstOrNull { it.id == link.substringAfter('/') }
            if (g != null && s != null && !s.isDone) goals.update(g.copy(steps = g.steps - s))
        }
        saveAll(all().filter { it.id != id })
    }

    fun on(day: LocalDate = days.today()): List<Occurrence> = occurrences(all(), day)
    fun fromBefore(today: LocalDate = days.today()): List<Plan> = unfinished(all(), today)

    fun setDone(o: Occurrence, done: Boolean) {
        val p = find(o.plan.id) ?: return
        val next = p.setDone(o, done, days.today())
        // A plan with steps is done with all its steps.
        update(if (done && next.steps.isNotEmpty()) next.copy(steps = next.steps.map { it.copy(done = true) }) else next)
        p.goal?.let { link -> goals.setStepDone(link.substringBefore('/'), link.substringAfter('/'), done) }
    }

    fun move(o: Occurrence, to: LocalDate) = update(o.plan.id) { it.moveTo(o, to) }
    fun skip(o: Occurrence) = update(o.plan.id) { it.skip(o) }

    /** Moves a plan that didn't happen to [to] (usually today). */
    fun bringBack(p: Plan, to: LocalDate) = update(p.id) { it.copy(date = to, letGo = false, pushes = it.pushes + 1) }
    fun letGo(p: Plan) = update(p.id) { it.copy(letGo = true) }

    fun toggleStep(planId: String, stepId: String) = update(planId) { p ->
        val steps = p.steps.map { if (it.id == stepId) it.copy(done = !it.done) else it }
        val allDone = steps.isNotEmpty() && steps.all { it.done }
        // Ticking the last step finishes a one-off plan.
        if (!p.repeats && allDone && p.done == null) {
            p.goal?.let { link -> goals.setStepDone(link.substringBefore('/'), link.substringAfter('/'), true) }
            p.copy(steps = steps, done = days.today())
        } else p.copy(steps = steps)
    }

    /**
     * A plan that stands for a goal step: ticking either ticks both. Steps ticked on the goal's own
     * screen show here too.
     */
    fun syncGoals() {
        val list = all()
        var changed = false
        val next = list.map { p ->
            val link = p.goal ?: return@map p
            val step = goals.find(link.substringBefore('/'))?.steps?.firstOrNull { it.id == link.substringAfter('/') }
            when {
                step == null -> { changed = true; p.copy(goal = null) }
                step.isDone && p.done == null && !p.repeats -> { changed = true; p.copy(done = step.done, date = if (p.date.isAfter(step.done!!)) step.done else p.date) }
                !step.isDone && p.done != null && !p.repeats -> { changed = true; p.copy(done = null) }
                else -> p
            }
        }
        if (changed) saveAll(next)
    }

    companion object {
        const val ALL = "all"
        const val MIGRATED = "migrated"

        fun newId() = UUID.randomUUID().toString().take(8)

        @Volatile private var instance: Plans? = null
        fun get(context: Context): Plans =
            instance ?: synchronized(this) { instance ?: Plans(context.applicationContext).also { instance = it } }

        val current: Plans? get() = instance

        fun json(p: Plan): JSONObject = JSONObject().apply {
            put("id", p.id); put("text", p.text); put("date", p.date.toString())
            p.time?.let { put("time", it) }
            put("repeat", p.repeat.name)
            p.until?.let { put("until", it.toString()) }
            put("steps", JSONArray(p.steps.map { JSONObject().put("id", it.id).put("text", it.text).put("done", it.done) }))
            p.goal?.let { put("goal", it) }
            p.note?.let { put("note", it) }
            p.done?.let { put("done", it.toString()) }
            put("doneOn", JSONArray(p.doneOn.sorted().map { it.toString() }))
            put("skips", JSONArray(p.skips.sorted().map { it.toString() }))
            put("moves", JSONObject().apply { p.moves.forEach { (k, v) -> put(k.toString(), v.toString()) } })
            put("letGo", p.letGo)
            put("pushes", p.pushes)
            put("created", p.created.toString())
        }

        fun plan(o: JSONObject): Plan? = runCatching {
            fun date(k: String) = o.optString(k).takeIf { it.isNotEmpty() }?.let { LocalDate.parse(it) }
            fun dates(k: String) = o.optJSONArray(k)?.let { a -> List(a.length()) { LocalDate.parse(a.getString(it)) }.toSet() } ?: emptySet()
            val date = LocalDate.parse(o.getString("date"))
            Plan(
                id = o.getString("id"), text = o.getString("text"), date = date,
                time = o.optString("time").takeIf { it.isNotEmpty() },
                repeat = runCatching { Repeat.valueOf(o.optString("repeat")) }.getOrDefault(Repeat.None),
                until = date("until"),
                steps = o.optJSONArray("steps")?.let { a -> List(a.length()) { a.getJSONObject(it) }.map { s -> PlanStep(s.getString("id"), s.getString("text"), s.optBoolean("done")) } } ?: emptyList(),
                goal = o.optString("goal").takeIf { it.isNotEmpty() },
                note = o.optString("note").takeIf { it.isNotEmpty() },
                done = date("done"),
                doneOn = dates("doneOn"),
                skips = dates("skips"),
                moves = o.optJSONObject("moves")?.let { m -> m.keys().asSequence().associate { LocalDate.parse(it) to LocalDate.parse(m.getString(it)) } } ?: emptyMap(),
                letGo = o.optBoolean("letGo"),
                pushes = o.optInt("pushes"),
                created = date("created") ?: date,
            )
        }.getOrNull()
    }
}
