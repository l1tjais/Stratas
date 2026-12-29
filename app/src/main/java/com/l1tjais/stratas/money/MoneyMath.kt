package com.l1tjais.stratas.money

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters
import kotlin.math.max

/** How money comes in, as answered in setup. */
enum class Rhythm(val label: String) {
    Monthly("Once a month"), TwoWeeks("Every two weeks"), Weekly("Every week"), Varies("It varies"), None("No regular pay");

    val paid get() = this == Monthly || this == TwoWeeks || this == Weekly

    companion object {
        fun of(label: String?) = entries.firstOrNull { it.label == label }
    }
}

enum class TxType { Spend, In, Save }

/**
 * One thing that happened to your money, entered by you.
 * Spend: money spent. In: extra money that came in (a sale, a gift), with [toGoal] of it put aside.
 * Save: money put aside from your regular money.
 */
data class Tx(
    val id: String,
    val day: LocalDate,
    val type: TxType,
    val amount: Double,
    val category: String? = null,
    val note: String? = null,
    /** The goal it went into, if any. */
    val goal: String? = null,
    /** For money in: how much of it was put aside (or paid toward [debt]). The rest is for spending. */
    val toGoal: Double = 0.0,
    /** For money in: the debt the put-aside part paid toward, instead of a goal. */
    val debt: String? = null,
) {
    val toSpend get() = if (type == TxType.In) (amount - toGoal).coerceAtLeast(0.0) else 0.0
    /** How much went into savings or a goal. */
    val saved get() = when (type) { TxType.Save -> amount; TxType.In -> toGoal.coerceIn(0.0, amount); else -> 0.0 }
}

enum class Every(val label: String) { Month("Every month"), Year("Every year") }

/** A bill or subscription that comes back. Monthly bills on day 29 to 31 fall on the last day of shorter months. */
data class Bill(
    val id: String,
    val name: String,
    val amount: Double,
    val every: Every = Every.Month,
    val day: Int,
    /** For yearly bills: which month, 1 to 12. */
    val month: Int = 1,
) {
    /** Every due date from [from] up to, but not including, [until]. */
    fun dueBetween(from: LocalDate, until: LocalDate): List<LocalDate> {
        val out = mutableListOf<LocalDate>()
        when (every) {
            Every.Month -> {
                var m = from.withDayOfMonth(1)
                while (m.isBefore(until)) {
                    val d = m.withDayOfMonth(day.coerceIn(1, m.lengthOfMonth()))
                    if (!d.isBefore(from) && d.isBefore(until)) out += d
                    m = m.plusMonths(1)
                }
            }
            Every.Year -> {
                for (y in from.year..until.year) {
                    val ym = LocalDate.of(y, month.coerceIn(1, 12), 1)
                    val d = ym.withDayOfMonth(day.coerceIn(1, ym.lengthOfMonth()))
                    if (!d.isBefore(from) && d.isBefore(until)) out += d
                }
            }
        }
        return out
    }

    fun nextDue(today: LocalDate): LocalDate = dueBetween(today, today.plusYears(1).plusDays(1)).firstOrNull() ?: today
}

/** What you told Stratas about your money. Amounts are for one payday, except [budget] and [saving], which are per month. */
data class Plan(
    val rhythm: Rhythm?,
    val payday: Int? = null,
    /** For weekly and two-weekly pay: one real payday, to count from. */
    val anchor: LocalDate? = null,
    val income: Double? = null,
    val budget: Double? = null,
    val saving: Double? = null,
    /** When payday was changed: the last real payday under the old setting, so that money still counts. */
    val startOverride: LocalDate? = null,
) {
    /** True when there's a payday to count down to. */
    val hasPayday get() = when (rhythm) {
        Rhythm.Monthly -> payday != null
        Rhythm.Weekly, Rhythm.TwoWeeks -> anchor != null
        else -> false
    }
    val usesIncome get() = hasPayday && income != null
}

/** From one payday up to the next. [end] is the next payday, which starts a new period. Without a payday, a calendar month. */
data class Period(val start: LocalDate, val end: LocalDate, val payday: Boolean) {
    val days get() = ChronoUnit.DAYS.between(start, end).toInt()
    operator fun contains(d: LocalDate) = !d.isBefore(start) && d.isBefore(end)
}

/** The payday in [month]'s month. Payday on the 31st is the 30th in April and the 28th or 29th in February. */
fun paydayIn(month: LocalDate, payday: Int): LocalDate = month.withDayOfMonth(payday.coerceIn(1, month.lengthOfMonth()))

/** The pay period [today] is in. */
fun period(plan: Plan, today: LocalDate): Period {
    val base = when {
        plan.rhythm == Rhythm.Monthly && plan.payday != null -> {
            val p = plan.payday
            val thisMonth = paydayIn(today, p)
            if (!thisMonth.isAfter(today)) Period(thisMonth, paydayIn(today.plusMonths(1).withDayOfMonth(1), p), true)
            else Period(paydayIn(today.minusMonths(1).withDayOfMonth(1), p), thisMonth, true)
        }
        (plan.rhythm == Rhythm.Weekly || plan.rhythm == Rhythm.TwoWeeks) && plan.anchor != null -> {
            val len = if (plan.rhythm == Rhythm.Weekly) 7L else 14L
            val k = Math.floorDiv(ChronoUnit.DAYS.between(plan.anchor, today), len)
            val start = plan.anchor.plusDays(k * len)
            Period(start, start.plusDays(len), true)
        }
        else -> Period(today.withDayOfMonth(1), today.withDayOfMonth(1).plusMonths(1), false)
    }
    // After changing payday, money from the last real payday still lasts until the new one.
    val o = plan.startOverride
    return if (o != null && o.isAfter(base.start) && !o.isAfter(today)) base.copy(start = o) else base
}

/** Days left until payday, counting today. Never less than one. */
fun daysLeft(p: Period, today: LocalDate) = ChronoUnit.DAYS.between(today, p.end).toInt().coerceAtLeast(1)

/** Monthly amounts turned into this period's share: a whole month for monthly periods, by length otherwise. */
fun monthShare(p: Period, plan: Plan): Double =
    if (plan.rhythm == Rhythm.Monthly || !p.payday) 1.0 else p.days * 12.0 / 365.0

/** Everything that goes into today's number, so the screen can show how it came about. */
data class Safe(
    val period: Period,
    val daysLeft: Int,
    /** Regular pay this period (or your monthly budget when there's no pay amount). */
    val income: Double,
    val fromBudget: Boolean,
    val bills: Double,
    val billCount: Int,
    /** Kept aside for savings: your plan, or more if you put more aside. */
    val saving: Double,
    /** Debt payments this period: made already, or still due before payday. */
    val debts: Double,
    val debtCount: Int,
    val extra: Double,
    val spentBefore: Double,
    val spentToday: Double,
    /** What there was for spending this period, before anything was spent. */
    val pot: Double,
    /** Today's share: what's left divided by the days until payday. Spending today doesn't change it until tomorrow. */
    val daily: Double,
) {
    val leftToday get() = daily - spentToday
    val leftInPeriod get() = pot - spentBefore - spentToday
    /** How much was left for the rest of the period this morning. */
    val leftThisMorning get() = pot - spentBefore
    val spent get() = spentBefore + spentToday
    /** True when what's for spending is already used up before today. */
    val usedUp get() = leftThisMorning <= 0.0
}

/**
 * Safe to spend today. Null when there's nothing to work from yet (no pay amount, no budget, no money in).
 * Bills due this period and the savings plan are set aside first; what's left is shared out evenly over
 * the days until payday. Overspending one day simply makes the next days' shares a little smaller.
 */
fun safeToSpend(plan: Plan, bills: List<Bill>, txs: List<Tx>, today: LocalDate, skippedSaving: Boolean = false, debts: List<Debt> = emptyList()): Safe? {
    val p = period(plan, today)
    val inPeriod = txs.filter { it.day in p && !it.day.isAfter(today) }
    val extra = inPeriod.filter { it.type == TxType.In }.sumOf { it.toSpend }
    val savedRegular = inPeriod.filter { it.type == TxType.Save }.sumOf { it.amount }
    val due = bills.flatMap { b -> b.dueBetween(p.start, p.end).map { b } }
    val billSum = due.sumOf { it.amount }
    val share = monthShare(p, plan)
    val (income, fromBudget) = when {
        plan.usesIncome -> plan.income!! to false
        plan.budget != null -> plan.budget * share to true
        extra > 0 -> 0.0 to false
        else -> return null
    }
    val planned = if (plan.usesIncome && !skippedSaving) (plan.saving ?: 0.0) * share else 0.0
    val saving = max(planned, savedRegular)
    val (debtSum, debtCount) = debtsThisPeriod(debts, p)
    val pot = income - billSum - saving - debtSum + extra
    val spentBefore = inPeriod.filter { it.type == TxType.Spend && it.day.isBefore(today) }.sumOf { it.amount }
    val spentToday = inPeriod.filter { it.type == TxType.Spend && it.day == today }.sumOf { it.amount }
    val left = daysLeft(p, today)
    val daily = max(0.0, (pot - spentBefore) / left)
    return Safe(p, left, income, fromBudget, billSum, due.size, saving, debtSum, debtCount, extra, spentBefore, spentToday, pot, daily)
}

/** Spending per week, Monday to Sunday, oldest first, ending with this week. */
fun weeklySpending(txs: List<Tx>, today: LocalDate, weeks: Int): List<Pair<LocalDate, Double>> {
    val thisWeek = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
    return (weeks - 1 downTo 0).map { i ->
        val s = thisWeek.minusWeeks(i.toLong())
        val e = s.plusWeeks(1)
        s to txs.filter { it.type == TxType.Spend && !it.day.isBefore(s) && it.day.isBefore(e) }.sumOf { it.amount }
    }
}

/** Spending per calendar month, oldest first, ending with this month. */
fun monthlySpending(txs: List<Tx>, today: LocalDate, months: Int): List<Pair<LocalDate, Double>> {
    val thisMonth = today.withDayOfMonth(1)
    return (months - 1 downTo 0).map { i ->
        val s = thisMonth.minusMonths(i.toLong())
        val e = s.plusMonths(1)
        s to txs.filter { it.type == TxType.Spend && !it.day.isBefore(s) && it.day.isBefore(e) }.sumOf { it.amount }
    }
}

/** Where the money went between two days, biggest first. */
fun byCategory(txs: List<Tx>, from: LocalDate, until: LocalDate): List<Pair<String, Double>> =
    txs.filter { it.type == TxType.Spend && !it.day.isBefore(from) && it.day.isBefore(until) }
        .groupBy { it.category ?: "Other" }
        .map { (k, v) -> k to v.sumOf { it.amount } }
        .sortedByDescending { it.second }

/** Bills due from today for the next [days] days, soonest first. */
fun upcomingBills(bills: List<Bill>, today: LocalDate, days: Int): List<Pair<Bill, LocalDate>> =
    bills.flatMap { b -> b.dueBetween(today, today.plusDays(days.toLong())).map { b to it } }.sortedBy { it.second }
