package com.l1tjais.stratas.data

import android.content.Context
import com.l1tjais.stratas.people.Note
import com.l1tjais.stratas.people.NoteKind
import com.l1tjais.stratas.people.Person
import com.l1tjais.stratas.people.Relation
import com.l1tjais.stratas.people.Special
import com.l1tjais.stratas.people.Together
import com.l1tjais.stratas.people.Touch
import com.l1tjais.stratas.people.Way
import com.l1tjais.stratas.people.YearlyDate
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.time.LocalTime
import java.util.UUID

/**
 * The people who matter to you, with their dates, notes and the times you were in touch, and
 * your plans together. Kept only on this phone, never shared, never backed up anywhere else.
 *   "all"   = the people, in your order
 *   "plans" = plans together
 *   "done"  = birthdays and dates you've marked, by event
 */
class Circle private constructor(context: Context) : KeyStore(context, "people") {
    private var cache: Pair<String?, List<Person>> = null to emptyList()
    private var planCache: Pair<String?, List<Together>> = null to emptyList()

    init {
        // Once: bring over the people you added in setup before this screen existed.
        if (this[ALL] == null && this[MIGRATED] == null) {
            val old = Answers.get(context).records(Q.PEOPLE).mapNotNull { r ->
                val name = r["name"]?.trim()?.takeIf { it.isNotEmpty() } ?: return@mapNotNull null
                val rel = Relation.of(r["relation"])
                Person(newId(), name, rel, YearlyDate.parse(r["birthday"]), if (rel != null) rel.defaultEvery else 30)
            }
            if (old.isNotEmpty()) saveAll(old)
            this[MIGRATED] = "yes"
        }
    }

    /** Everyone, in your order. Reading this on screen keeps the screen up to date. */
    fun all(): List<Person> {
        val raw = this[ALL]
        if (raw == cache.first) return cache.second
        val list = raw?.let { r -> runCatching { JSONArray(r).let { a -> List(a.length()) { a.getJSONObject(it) }.mapNotNull(::person) } }.getOrNull() } ?: emptyList()
        cache = raw to list
        return list
    }

    fun find(id: String?) = all().firstOrNull { it.id == id }
    fun partner() = all().firstOrNull { it.isPartner && !it.paused }

    fun saveAll(list: List<Person>) = set(ALL, if (list.isEmpty()) null else JSONArray(list.map(::json)).toString())
    fun add(p: Person) = saveAll(all() + p)
    fun update(p: Person) = saveAll(all().map { if (it.id == p.id) p else it })
    fun update(id: String, change: (Person) -> Person) = find(id)?.let { update(change(it)) }

    /** Removes someone and everything about them, including them from plans. */
    fun remove(id: String) {
        saveAll(all().filter { it.id != id })
        savePlans(plans().mapNotNull { t -> t.copy(people = t.people - id).takeIf { it.people.isNotEmpty() } })
    }

    fun move(id: String, by: Int) {
        val list = all().toMutableList()
        val i = list.indexOfFirst { it.id == id }
        val j = i + by
        if (i < 0 || j !in list.indices) return
        list.add(j, list.removeAt(i))
        saveAll(list)
    }

    /** One tap: you were in touch today (or on [day]). Once per way per day. */
    fun logTouch(id: String, way: Way, day: LocalDate, from: String? = null) = update(id) { p ->
        if (p.log.any { it.day == day && it.way == way && !it.guess && it.from == from }) p
        else p.copy(log = (p.log + Touch(day, way, from = from)).sortedBy { it.day }.takeLast(400), skipped = null)
    }

    fun undoTouch(id: String, day: LocalDate, from: String? = null) = update(id) { p ->
        val i = p.log.indexOfLast { it.day == day && !it.guess && it.from == from }
        if (i < 0) p else p.copy(log = p.log.filterIndexed { j, _ -> j != i })
    }

    /** Your rough answer to "when did you last talk?". Null means you're not sure. */
    fun setLastGuess(id: String, daysAgo: Int?, today: LocalDate) = update(id) { p ->
        if (daysAgo == null) p.copy(unsure = true)
        else p.copy(log = (p.log.filter { !it.guess } + Touch(today.minusDays(daysAgo.toLong()), Way.Message, guess = true)).sortedBy { it.day }, unsure = false)
    }

    // ---- Plans together ----

    fun plans(): List<Together> {
        val raw = this[PLANS]
        if (raw == planCache.first) return planCache.second
        val list = raw?.let { r -> runCatching { JSONArray(r).let { a -> List(a.length()) { a.getJSONObject(it) }.mapNotNull(::plan) } }.getOrNull() } ?: emptyList()
        planCache = raw to list
        return list
    }

    fun savePlans(list: List<Together>) = set(PLANS, if (list.isEmpty()) null else JSONArray(list.sortedBy { it.day }.map(::json)).toString())
    fun addPlan(t: Together) = savePlans(plans() + t)
    fun removePlan(id: String) = savePlans(plans().filter { it.id != id })

    /** Ticks a plan off (or back on). Done counts as time together with each person in it, once. */
    fun setPlanDone(id: String, done: Boolean) {
        val t = plans().firstOrNull { it.id == id } ?: return
        savePlans(plans().map { if (it.id == id) it.copy(done = done) else it })
        t.people.forEach { pid -> if (done) logTouch(pid, Way.Together, t.day, "plan:$id") else undoTouch(pid, t.day, "plan:$id") }
    }

    // ---- Birthdays and dates you've marked ----

    fun isDone(key: String) = key in list(DONE)

    /** Wished them, or celebrated: counts as being in touch on that day. */
    fun markDone(key: String, personId: String?, way: Way, day: LocalDate, done: Boolean) {
        val now = list(DONE)
        setList(DONE, (if (done) (now + key).distinct() else now - key).takeLast(200))
        if (personId != null) { if (done) logTouch(personId, way, day, key) else undoTouch(personId, day, key) }
    }

    companion object {
        const val ALL = "all"
        const val PLANS = "plans"
        const val DONE = "done"
        const val MIGRATED = "migrated_from_setup"

        fun newId() = UUID.randomUUID().toString().take(8)

        @Volatile private var instance: Circle? = null
        fun get(context: Context): Circle =
            instance ?: synchronized(this) { instance ?: Circle(context.applicationContext).also { instance = it } }

        /** The store, if Stratas has opened it already (it does as it starts). */
        val current: Circle? get() = instance

        // ---- Saving ----

        fun json(p: Person): JSONObject = JSONObject().apply {
            put("id", p.id); put("name", p.name)
            p.relation?.let { put("relation", it.name) }
            p.birthday?.let { put("birthday", it.text()) }
            put("every", p.every ?: 0)
            put("paused", p.paused)
            p.phone?.let { put("phone", it) }
            put("added", p.added.toString())
            put("unsure", p.unsure)
            p.skipped?.let { put("skipped", it.toString()) }
            put("dates", JSONArray(p.dates.map { JSONObject().put("id", it.id).put("label", it.label).put("date", it.date.text()) }))
            put("notes", JSONArray(p.notes.map { JSONObject().put("id", it.id).put("kind", it.kind.name).put("text", it.text).put("added", it.added.toString()) }))
            put("log", JSONArray(p.log.map { t -> JSONObject().put("day", t.day.toString()).put("way", t.way.name).apply { if (t.guess) put("guess", true); t.from?.let { put("from", it) } } }))
        }

        fun person(o: JSONObject): Person? = runCatching {
            fun date(k: String) = o.optString(k).takeIf { it.isNotEmpty() }?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
            fun <T> arr(k: String, f: (JSONObject) -> T?): List<T> = o.optJSONArray(k)?.let { a -> List(a.length()) { a.getJSONObject(it) }.mapNotNull { runCatching { f(it) }.getOrNull() } } ?: emptyList()
            Person(
                id = o.getString("id"),
                name = o.getString("name"),
                relation = o.optString("relation").takeIf { it.isNotEmpty() }?.let { Relation.of(it) },
                birthday = YearlyDate.parse(o.optString("birthday").takeIf { it.isNotEmpty() }),
                every = o.optInt("every").takeIf { it > 0 },
                paused = o.optBoolean("paused"),
                phone = o.optString("phone").takeIf { it.isNotEmpty() },
                added = date("added") ?: LocalDate.now(),
                unsure = o.optBoolean("unsure"),
                skipped = date("skipped"),
                dates = arr("dates") { d -> YearlyDate.parse(d.getString("date"))?.let { Special(d.getString("id"), d.getString("label"), it) } },
                notes = arr("notes") { n -> Note(n.getString("id"), NoteKind.valueOf(n.getString("kind")), n.getString("text"), LocalDate.parse(n.getString("added"))) },
                log = arr("log") { t -> Touch(LocalDate.parse(t.getString("day")), Way.valueOf(t.getString("way")), t.optBoolean("guess"), t.optString("from").takeIf { it.isNotEmpty() }) },
            )
        }.getOrNull()

        fun json(t: Together): JSONObject = JSONObject().apply {
            put("id", t.id); put("people", JSONArray(t.people)); put("text", t.text); put("day", t.day.toString())
            t.time?.let { put("time", it.toString().take(5)) }
            put("done", t.done)
        }

        fun plan(o: JSONObject): Together? = runCatching {
            val ids = o.getJSONArray("people").let { a -> List(a.length()) { a.getString(it) } }
            Together(o.getString("id"), ids, o.getString("text"), LocalDate.parse(o.getString("day")),
                o.optString("time").takeIf { it.isNotEmpty() }?.let { LocalTime.parse(it) }, o.optBoolean("done"))
        }.getOrNull()
    }
}
