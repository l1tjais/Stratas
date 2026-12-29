package com.l1tjais.stratas.money

import java.time.LocalDate
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToLong

enum class Owed { IOwe, OwedToMe }

enum class DebtEntryKind {
    /** The regular monthly payment: a month's interest is added first. */
    Pay,
    /** Anything paid on top: all of it lowers what's left. */
    Extra,
    /** "What's left" set by hand, for example from a bank statement. */
    Set,
}

/**
 * Something that happened to a debt. [fromIn] marks payments made from extra money that came in,
 * which were never part of the regular pay. [tx] links to the money-in entry it came from.
 */
data class DebtEntry(
    val day: LocalDate,
    val kind: DebtEntryKind,
    val amount: Double,
    val interest: Double = 0.0,
    val fromIn: Boolean = false,
    val tx: String? = null,
)

/**
 * A debt you owe, or money someone owes you. [start] is what was left when you added it.
 * [apr] is the yearly interest in percent. [payment] and [day] are the monthly payment and its day.
 * [bill] links to a bill that already covers the payment, so it's never counted twice.
 */
data class Debt(
    val id: String,
    val name: String,
    val owed: Owed = Owed.IOwe,
    val start: Double,
    val created: LocalDate,
    val apr: Double? = null,
    val payment: Double? = null,
    val day: Int? = null,
    val bill: String? = null,
    val goal: String? = null,
    val log: List<DebtEntry> = emptyList(),
) {
    /** What's left now. */
    val left: Double get() = log.sortedBy { it.day }.fold(start) { b, e -> nextBalance(b, e) }.coerceAtLeast(0.0)

    /** The most it has been: what you started with, or more if a later "what's left" was higher. */
    val most: Double get() = max(start, log.filter { it.kind == DebtEntryKind.Set }.maxOfOrNull { it.amount } ?: 0.0)
    val paidOff: Double get() = (most - left).coerceAtLeast(0.0)
    val fraction: Float get() = if (most <= 0) 1f else (paidOff / most).toFloat().coerceIn(0f, 1f)
    val done: Boolean get() = left < 0.005
    val monthlyRate: Double get() = (apr ?: 0.0) / 100.0 / 12.0
    val hasPlan: Boolean get() = owed == Owed.IOwe && (payment ?: 0.0) > 0 && day != null

    /** This month's interest on what's left, as a bank roughly works it out. */
    fun interestNow(): Double = cents(left * monthlyRate)

    /** The regular payment this month: never more than what's left plus its interest, so the last one is smaller. */
    fun paymentNow(): Double = min(payment ?: 0.0, cents(left + interestNow()))

    /** A regular payment, ready to log: the interest part comes off first. */
    fun regularPayment(day: LocalDate, amount: Double = paymentNow()): DebtEntry = DebtEntry(day, DebtEntryKind.Pay, amount, interestNow())

    /** Payment due dates from [from] up to, but not including, [until]. Days 29 to 31 fall on the last day of shorter months. */
    fun dueBetween(from: LocalDate, until: LocalDate): List<LocalDate> =
        if (!hasPlan) emptyList() else Bill(id, name, payment ?: 0.0, Every.Month, day!!).dueBetween(from, until)

    companion object {
        fun nextBalance(b: Double, e: DebtEntry): Double = when (e.kind) {
            DebtEntryKind.Pay -> b + e.interest - e.amount
            DebtEntryKind.Extra -> b - e.amount
            DebtEntryKind.Set -> e.amount
        }
    }
}

fun cents(v: Double) = (v * 100).roundToLong() / 100.0

/** How a debt ends at a steady monthly payment. [months] is null when the payment doesn't cover the interest. */
data class Payoff(val months: Int?, val interest: Double, val lastPayment: Double)

/**
 * Month by month: interest is added, then the payment comes off. The last payment is just what's left.
 * Never more than 100 years, and null months when it would never end.
 */
fun payoff(balance: Double, apr: Double?, monthly: Double): Payoff {
    if (balance <= 0.005) return Payoff(0, 0.0, 0.0)
    val r = (apr ?: 0.0) / 100.0 / 12.0
    if (monthly <= 0 || monthly <= cents(balance * r)) return Payoff(null, 0.0, 0.0)
    var b = balance
    var interest = 0.0
    var n = 0
    while (b > 0.005 && n < 1200) {
        val i = cents(b * r)
        interest += i
        b += i
        n++
        if (b <= monthly) return Payoff(n, cents(interest), cents(b))
        b -= monthly
    }
    return Payoff(null, cents(interest), 0.0)
}

enum class Order(val label: String) { Interest("Highest interest first"), Smallest("Smallest first") }

/** Debts in the order to pay them off. Unknown interest counts as none. Ties go to the smaller debt. */
fun ordered(debts: List<Debt>, order: Order): List<Debt> = debts.filter { it.owed == Owed.IOwe && !it.done }.let { list ->
    when (order) {
        Order.Interest -> list.sortedWith(compareByDescending<Debt> { it.apr ?: 0.0 }.thenBy { it.left })
        Order.Smallest -> list.sortedWith(compareBy<Debt> { it.left }.thenByDescending { it.apr ?: 0.0 })
    }
}

/** The order that fits: highest interest when the interest differs between debts, else the smallest first. */
fun suggestedOrder(debts: List<Debt>): Order {
    val rates = debts.filter { it.owed == Owed.IOwe && !it.done }.map { it.apr ?: 0.0 }.distinct()
    return if (rates.size > 1) Order.Interest else Order.Smallest
}

/** When every debt is gone, if paid in [order] with [extra] on top each month. */
data class AllPlan(
    /** Months until each debt is paid off, by debt id. Missing when it never would be. */
    val months: Map<String, Int>,
    val totalMonths: Int?,
    val interest: Double,
)

/**
 * Every debt pays its own regular payment. What's spare ([extra], plus the payments of debts already
 * paid off) goes to the first debt in [order] that's still open. Month by month, up to 100 years.
 */
fun planAll(debts: List<Debt>, order: Order, extra: Double = 0.0): AllPlan {
    val list = ordered(debts, order).filter { (it.payment ?: 0.0) > 0 }
    if (list.isEmpty()) return AllPlan(emptyMap(), 0, 0.0)
    val bal = list.associate { it.id to it.left }.toMutableMap()
    val rate = list.associate { it.id to it.monthlyRate }
    val pay = list.associate { it.id to (it.payment ?: 0.0) }
    val budget = pay.values.sum() + extra
    val months = mutableMapOf<String, Int>()
    var interest = 0.0
    var n = 0
    while (bal.values.any { it > 0.005 } && n < 1200) {
        n++
        list.forEach { d -> if (bal[d.id]!! > 0.005) { val i = cents(bal[d.id]!! * rate[d.id]!!); interest += i; bal[d.id] = bal[d.id]!! + i } }
        var spare = budget
        // Regular payments first, then whatever is spare goes down the list.
        list.forEach { d ->
            val b = bal[d.id]!!
            if (b > 0.005) { val p = min(pay[d.id]!!, b); bal[d.id] = b - p; spare -= p }
        }
        for (d in list) {
            if (spare <= 0.005) break
            val b = bal[d.id]!!
            if (b > 0.005) { val p = min(spare, b); bal[d.id] = b - p; spare -= p }
        }
        list.forEach { d -> if (bal[d.id]!! <= 0.005 && d.id !in months) months[d.id] = n }
        // Growing every month with nothing paid off means it would never end.
        if (n == 600 && months.isEmpty()) return AllPlan(months, null, cents(interest))
    }
    return AllPlan(months, if (bal.values.all { it <= 0.005 }) n else null, cents(interest))
}

/** The first payment day on or after [today], or a month from now when there's no day. */
fun nextDue(d: Debt, today: LocalDate): LocalDate = d.dueBetween(today, today.plusMonths(1).plusDays(1)).firstOrNull() ?: today.plusMonths(1)

/** The month a debt would be paid off after [months] payments, counting from its next payment. */
fun freeBy(d: Debt, today: LocalDate, months: Int): LocalDate = nextDue(d, today).plusMonths((months - 1).coerceAtLeast(0).toLong())

/**
 * What debts take out of this period's money: payments already made from pay this period, plus the
 * regular payments still due before payday. Payments covered by a linked bill are counted by the bill.
 * Payments made from extra money that came in were never part of pay, so they don't count.
 */
fun debtsThisPeriod(debts: List<Debt>, p: Period): Pair<Double, Int> {
    var total = 0.0
    var count = 0
    debts.filter { it.owed == Owed.IOwe }.forEach { d ->
        val inPeriod = d.log.filter { it.day in p && !it.fromIn }
        val paid = inPeriod.filter { it.kind == DebtEntryKind.Pay }
        val extra = inPeriod.filter { it.kind == DebtEntryKind.Extra }.sumOf { it.amount }
        val unpaid = (d.dueBetween(p.start, p.end).size - paid.size).coerceAtLeast(0)
        val ahead = if (d.done) 0.0 else unpaid * d.paymentNow()
        val regular = if (d.bill != null) 0.0 else paid.sumOf { it.amount } + ahead
        val sum = regular + extra
        if (sum > 0.005) { total += sum; count++ }
    }
    return cents(total) to count
}

/** The regular payment that's due (on or before today) and not yet marked paid, if any. */
fun duePayment(d: Debt, today: LocalDate): LocalDate? {
    if (!d.hasPlan || d.done) return null
    // Only payments due since the debt was added: earlier ones were paid before Stratas knew about it.
    val due = d.dueBetween(maxOf(today.minusDays(40), d.created), today.plusDays(1)).lastOrNull() ?: return null
    // Paid a week early or any time since counts.
    val paid = d.log.any { it.kind == DebtEntryKind.Pay && !it.day.isBefore(due.minusDays(7)) }
    return if (paid) null else due
}
