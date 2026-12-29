package com.l1tjais.stratas.ui.money

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.l1tjais.stratas.data.Answers
import com.l1tjais.stratas.data.Q
import com.l1tjais.stratas.money.Rhythm
import com.l1tjais.stratas.money.currencyScale
import com.l1tjais.stratas.money.formatMoney
import com.l1tjais.stratas.money.niceStep
import com.l1tjais.stratas.ui.setup.DateAnswer
import com.l1tjais.stratas.ui.setup.OnePill
import com.l1tjais.stratas.ui.setup.Question
import com.l1tjais.stratas.ui.setup.TextAnswer
import com.l1tjais.stratas.ui.setup.ValueSlider
import com.l1tjais.stratas.ui.setup.ordinal

val Currencies = listOf("€", "$", "£", "lei", "CHF", "zł", "kr")

/** A slider's top and step for amounts in this currency: [euros] worth, scaled to the currency, with round stops. */
fun moneyRange(cur: String, euros: Float, atLeast: Float = 0f): Pair<Float, Float> {
    val raw = maxOf(euros * currencyScale(cur), atLeast)
    val step = niceStep(raw)
    return (Math.ceil((raw / step).toDouble()).toFloat() * step) to step
}

/**
 * The questions behind your money plan: currency, how and when pay comes in, how much, and what to put aside.
 * Used in setup and in Money's "Your money plan", so both always match.
 */
@Composable
fun PlanQuestions(a: Answers) {
    Question("Which currency?") {
        OnePill(Currencies, a[Q.CURRENCY]?.takeIf { it in Currencies }) { a[Q.CURRENCY] = it }
        Spacer(Modifier.height(10.dp))
        TextAnswer(a[Q.CURRENCY]?.takeIf { it !in Currencies }, { a[Q.CURRENCY] = it.trim() }, "Or type another")
    }
    val cur = a[Q.CURRENCY] ?: ""
    fun money(v: Float) = formatMoney(v.toDouble(), cur)
    Question("How does money come in?") {
        OnePill(Rhythm.entries.map { it.label }, a[Q.PAY_RHYTHM]) { a[Q.PAY_RHYTHM] = it }
    }
    val rhythm = Rhythm.of(a[Q.PAY_RHYTHM])
    if (rhythm == Rhythm.Monthly) Question("Which day is payday?", "On the 29th to 31st, shorter months pay on their last day.") {
        ValueSlider(a.float(Q.PAYDAY), 15f, 1f..31f, 1f, { "The ${ordinal(it.toInt())}" }, { a.setNumber(Q.PAYDAY, it.toInt()) }, ends = "1st" to "31st")
    }
    if (rhythm == Rhythm.Weekly || rhythm == Rhythm.TwoWeeks) Question("When was your last payday?", "Stratas counts on from there.") {
        DateAnswer(a[Q.PAY_ANCHOR], "Pick the day") { a[Q.PAY_ANCHOR] = it }
    }
    if (rhythm?.paid == true) {
        val per = when (rhythm) { Rhythm.Weekly -> 800f; Rhythm.TwoWeeks -> 1600f; else -> 3500f }
        // The range is set once when the question opens, so the slider doesn't shift while you drag it.
        val (top, step) = androidx.compose.runtime.remember(cur, rhythm) { moneyRange(cur, per * 1.8f, (a.float(Q.INCOME) ?: 0f) * 1.6f) }
        Question("How much comes in each payday?", "After tax, what lands in your account. Extra money, like selling something, you add when it happens.") {
            ValueSlider(a.float(Q.INCOME), per * currencyScale(cur), 0f..top, step, ::money, { a.setNumber(Q.INCOME, it.toInt()) })
        }
    }
    // Up to about half of what comes in each month, or a sensible amount for the currency.
    val (saveTop, saveStep) = androidx.compose.runtime.remember(cur, rhythm) {
        val monthly = a.float(Q.INCOME)?.let { if (rhythm == Rhythm.Weekly) it * 4.3f else if (rhythm == Rhythm.TwoWeeks) it * 2.2f else it }
        if (monthly != null && rhythm?.paid == true) moneyRange("", monthly * 0.6f, (a.float(Q.SAVE_GOAL) ?: 0f) * 1.6f)
        else moneyRange(cur, 1500f, (a.float(Q.SAVE_GOAL) ?: 0f) * 1.6f)
    }
    Question("And put aside each month?", "Stratas keeps it out of what's safe to spend.") {
        ValueSlider(a.float(Q.SAVE_GOAL), 200f * currencyScale(cur), 0f..saveTop, saveStep, ::money, { a.setNumber(Q.SAVE_GOAL, it.toInt()) })
    }
    if (rhythm?.paid != true || a.float(Q.INCOME) == null) {
        val (top, step) = androidx.compose.runtime.remember(cur) { moneyRange(cur, 5000f, (a.float(Q.MONTHLY_BUDGET) ?: 0f) * 1.6f) }
        Question("How much do you want to spend in a month?", "Everything except savings, bills included. A rough number is fine.") {
            ValueSlider(a.float(Q.MONTHLY_BUDGET), 1500f * currencyScale(cur), 0f..top, step, ::money, { a.setNumber(Q.MONTHLY_BUDGET, it.toInt()) })
        }
    }
}
