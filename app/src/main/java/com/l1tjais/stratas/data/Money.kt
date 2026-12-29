package com.l1tjais.stratas.data

import android.content.Context
import com.l1tjais.stratas.money.Bill
import com.l1tjais.stratas.money.Debt
import com.l1tjais.stratas.money.DebtEntry
import com.l1tjais.stratas.money.DebtEntryKind
import com.l1tjais.stratas.money.Order
import com.l1tjais.stratas.money.Owed
import com.l1tjais.stratas.money.suggestedOrder
import com.l1tjais.stratas.money.Every
import com.l1tjais.stratas.money.Plan
import com.l1tjais.stratas.money.Rhythm
import com.l1tjais.stratas.money.Safe
import com.l1tjais.stratas.money.Tx
import com.l1tjais.stratas.money.TxType
import com.l1tjais.stratas.money.period
import com.l1tjais.stratas.money.safeToSpend
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.util.UUID

/**
 * Your money, entered by hand and kept only on this phone: what you spent, extra money that came in,
 * what you put aside, and your bills. The plan itself (pay, payday, savings) lives in [Answers].
 */
class Money private constructor(context: Context) : KeyStore(context, "money") {
    private var txCache: Pair<String?, List<Tx>> = null to emptyList()
    private var billCache: Pair<String?, List<Bill>> = null to emptyList()
    private var debtCache: Pair<String?, List<Debt>> = null to emptyList()

    /** Everything you entered, oldest first. Reading it on screen keeps the screen up to date. */
    fun txs(): List<Tx> {
        val raw = this[TX]
        if (raw == txCache.first) return txCache.second
        val list = raw?.let { r -> runCatching { JSONArray(r).let { a -> List(a.length()) { a.getJSONObject(it) }.mapNotNull(::txFrom) } }.getOrNull() } ?: emptyList()
        txCache = raw to list.sortedBy { it.day }
        return txCache.second
    }

    private fun saveTxs(list: List<Tx>) = set(TX, if (list.isEmpty()) null else JSONArray(list.map(::txJson)).toString())

    fun add(tx: Tx) = saveTxs(txs() + tx)
    fun replace(tx: Tx) = saveTxs(txs().map { if (it.id == tx.id) tx else it })

    /** Takes a spend or money-in back out. What it had put into a goal comes back out of the goal too. */
    fun remove(id: String, goals: Goals) {
        val tx = txs().firstOrNull { it.id == id } ?: return
        if (tx.goal != null && tx.debt == null && tx.saved > 0) addToGoal(goals, tx.goal, -tx.saved, LocalDate.now())
        // Money in that paid toward a debt: the payment comes back off the debt.
        // Money in that paid toward a debt, or money paid back to you: it comes back off the debt too.
        debts().filter { d -> d.log.any { it.tx == tx.id } }.forEach { d -> saveDebt(d.copy(log = d.log.filter { it.tx != tx.id }), goals) }
        saveTxs(txs().filter { it.id != id })
    }

    // ---- Debts ----

    /** Debts you owe and money owed to you, in the order you added them. */
    fun debts(): List<Debt> {
        val raw = this[DEBTS]
        if (raw == debtCache.first) return debtCache.second
        val list = raw?.let { r -> runCatching { JSONArray(r).let { a -> List(a.length()) { a.getJSONObject(it) }.mapNotNull(::debtFrom) } }.getOrNull() } ?: emptyList()
        debtCache = raw to list
        return list
    }

    /** Saves a debt, and moves its goal in Progress (if it has one) to what's been paid off. */
    fun saveDebt(d: Debt, goals: Goals? = null) {
        val now = debts()
        val list = if (now.any { it.id == d.id }) now.map { if (it.id == d.id) d else it } else now + d
        set(DEBTS, if (list.isEmpty()) null else JSONArray(list.map(::debtJson)).toString())
        if (goals != null && d.goal != null) goals.update(d.goal) { g ->
            val today = LocalDate.now()
            g.copy(log = g.log.filter { it.day != today } + Entry(today, d.paidOff.toFloat()), finished = if (d.done) (g.finished ?: today) else g.finished)
        }
    }

    fun removeDebt(id: String) {
        val list = debts().filter { it.id != id }
        set(DEBTS, if (list.isEmpty()) null else JSONArray(list.map(::debtJson)).toString())
    }

    fun logDebt(id: String, e: DebtEntry, goals: Goals) {
        val d = debts().firstOrNull { it.id == id } ?: return
        saveDebt(d.copy(log = d.log + e), goals)
    }

    /** Which order to pay debts off in: your choice, or the one that fits. */
    fun debtOrder(): Order = Order.entries.firstOrNull { it.name == this[ORDER] } ?: suggestedOrder(debts())
    fun setDebtOrder(o: Order) { this[ORDER] = o.name }

    fun bills(): List<Bill> {
        val raw = this[BILLS]
        if (raw == billCache.first) return billCache.second
        val list = raw?.let { r -> runCatching { JSONArray(r).let { a -> List(a.length()) { a.getJSONObject(it) }.mapNotNull(::billFrom) } }.getOrNull() } ?: emptyList()
        billCache = raw to list
        return list
    }

    fun saveBill(b: Bill) {
        val now = bills()
        saveBills(if (now.any { it.id == b.id }) now.map { if (it.id == b.id) b else it } else now + b)
    }

    fun removeBill(id: String) = saveBills(bills().filter { it.id != id })
    private fun saveBills(list: List<Bill>) = set(BILLS, if (list.isEmpty()) null else JSONArray(list.map(::billJson)).toString())

    /** Your spending categories, in your order. A few to start with; change them as you like. */
    fun categories(): List<String> = if (this[CATS] != null) list(CATS) else DefaultCategories
    fun setCategories(list: List<String>) = setList(CATS, list.ifEmpty { listOf("Other") })

    /** The category you picked last, so the next spend starts there. */
    var lastCategory: String?
        get() = this[LAST_CAT]
        set(v) { this[LAST_CAT] = v }

    /** The goal your savings usually go into. */
    var saveGoal: String?
        get() = this[SAVE_GOAL]
        set(v) { this[SAVE_GOAL] = v }

    fun plan(a: Answers): Plan = Plan(
        rhythm = Rhythm.of(a[Q.PAY_RHYTHM]),
        payday = a[Q.PAYDAY]?.toFloatOrNull()?.toInt()?.takeIf { it in 1..31 },
        anchor = a[Q.PAY_ANCHOR]?.let { runCatching { LocalDate.parse(it) }.getOrNull() },
        income = a[Q.INCOME]?.toDoubleOrNull()?.takeIf { it > 0 },
        budget = a[Q.MONTHLY_BUDGET]?.toDoubleOrNull()?.takeIf { it > 0 },
        saving = a[Q.SAVE_GOAL]?.toDoubleOrNull()?.takeIf { it > 0 },
        startOverride = this[START_OVERRIDE]?.let { runCatching { LocalDate.parse(it) }.getOrNull() },
    )

    /** Safe to spend today, or null when Stratas doesn't know enough yet. */
    fun safe(a: Answers, today: LocalDate): Safe? {
        val p = plan(a)
        return safeToSpend(p, bills(), txs(), today, savingSkipped(period(p, today).start), debts())
    }

    /** "Not this time" for this payday's saving: the planned amount is free to spend instead. */
    fun savingSkipped(periodStart: LocalDate) = this["$SKIP/$periodStart"] == "yes"
    fun skipSaving(periodStart: LocalDate, skip: Boolean) { this["$SKIP/$periodStart"] = if (skip) "yes" else null }

    /**
     * When payday changes (here or in your answers), the money from your last real payday should still
     * count until the new payday comes. Call whenever answers may have changed.
     */
    fun noticePlanChange(a: Answers, today: LocalDate) {
        val p = plan(a)
        val now = "${p.rhythm}|${p.payday}|${p.anchor}"
        val before = this[PLAN_SEEN]
        if (before == now) return
        this[PLAN_SEEN] = now
        if (before == null) return
        val old = before.split('|')
        val oldPlan = p.copy(
            rhythm = Rhythm.entries.firstOrNull { it.name == old.getOrNull(0) },
            payday = old.getOrNull(1)?.toIntOrNull(),
            anchor = old.getOrNull(2)?.let { runCatching { LocalDate.parse(it) }.getOrNull() },
        )
        this[START_OVERRIDE] = if (oldPlan.hasPayday) period(oldPlan, today).start.toString() else null
    }

    companion object {
        const val TX = "tx"
        const val BILLS = "bills"
        const val CATS = "cats"
        const val LAST_CAT = "last_cat"
        const val SAVE_GOAL = "save_goal"
        const val SKIP = "save_skip"
        const val PLAN_SEEN = "plan_seen"
        const val START_OVERRIDE = "start_override"
        const val DEBTS = "debts"
        const val ORDER = "debt_order"

        val DefaultCategories = listOf("Food", "Eating out", "Transport", "Shopping", "Fun", "Home", "Health", "Other")

        fun newId() = UUID.randomUUID().toString().take(8)

        @Volatile private var instance: Money? = null
        fun get(context: Context): Money =
            instance ?: synchronized(this) { instance ?: Money(context.applicationContext).also { instance = it } }

        private fun txJson(t: Tx) = JSONObject().apply {
            put("id", t.id); put("day", t.day.toString()); put("type", t.type.name); put("amt", t.amount)
            t.category?.let { put("cat", it) }; t.note?.let { put("note", it) }; t.goal?.let { put("goal", it) }
            if (t.toGoal > 0) put("toGoal", t.toGoal)
            t.debt?.let { put("debt", it) }
        }

        private fun txFrom(o: JSONObject): Tx? = runCatching {
            Tx(
                id = o.getString("id"), day = LocalDate.parse(o.getString("day")), type = TxType.valueOf(o.getString("type")),
                amount = o.getDouble("amt"), category = o.optString("cat").ifEmpty { null }, note = o.optString("note").ifEmpty { null },
                goal = o.optString("goal").ifEmpty { null }, toGoal = o.optDouble("toGoal", 0.0),
                debt = o.optString("debt").ifEmpty { null },
            )
        }.getOrNull()

        private fun billJson(b: Bill) = JSONObject().apply {
            put("id", b.id); put("name", b.name); put("amt", b.amount); put("every", b.every.name); put("day", b.day); put("month", b.month)
        }

        private fun billFrom(o: JSONObject): Bill? = runCatching {
            Bill(
                id = o.getString("id"), name = o.getString("name"), amount = o.getDouble("amt"),
                every = Every.valueOf(o.optString("every", Every.Month.name)), day = o.getInt("day"), month = o.optInt("month", 1),
            )
        }.getOrNull()

        private fun debtJson(d: Debt) = JSONObject().apply {
            put("id", d.id); put("name", d.name); put("owed", d.owed.name); put("start", d.start); put("created", d.created.toString())
            d.apr?.let { put("apr", it) }; d.payment?.let { put("pay", it) }; d.day?.let { put("day", it) }
            d.bill?.let { put("bill", it) }; d.goal?.let { put("goal", it) }
            put("log", JSONArray(d.log.map { e ->
                JSONObject().put("day", e.day.toString()).put("kind", e.kind.name).put("amt", e.amount).put("int", e.interest).put("in", e.fromIn).apply { e.tx?.let { put("tx", it) } }
            }))
        }

        private fun debtFrom(o: JSONObject): Debt? = runCatching {
            fun num(k: String) = if (o.has(k)) o.getDouble(k) else null
            val log = o.optJSONArray("log")?.let { a ->
                List(a.length()) { i ->
                    a.getJSONObject(i).let { e ->
                        DebtEntry(LocalDate.parse(e.getString("day")), DebtEntryKind.valueOf(e.getString("kind")), e.getDouble("amt"), e.optDouble("int", 0.0), e.optBoolean("in"), e.optString("tx").ifEmpty { null })
                    }
                }
            } ?: emptyList()
            Debt(
                id = o.getString("id"), name = o.getString("name"), owed = Owed.valueOf(o.optString("owed", Owed.IOwe.name)),
                start = o.getDouble("start"), created = LocalDate.parse(o.getString("created")),
                apr = num("apr"), payment = num("pay"), day = if (o.has("day")) o.getInt("day") else null,
                bill = o.optString("bill").ifEmpty { null }, goal = o.optString("goal").ifEmpty { null }, log = log,
            )
        }.getOrNull()

        /** Moves a money goal's "put aside so far" up (or down) by [amount], as today's entry. */
        fun addToGoal(goals: Goals, goalId: String, amount: Double, day: LocalDate) {
            goals.update(goalId) { g ->
                val now = g.log.maxByOrNull { it.day }?.value ?: g.start ?: 0f
                val v = (now + amount.toFloat()).coerceAtLeast(0f)
                g.copy(log = g.log.filter { it.day != day } + Entry(day, v))
            }
        }
    }
}
