package com.l1tjais.stratas.ui.money

import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CreditCard
import androidx.compose.material.icons.outlined.Handshake
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.l1tjais.stratas.data.Goal
import com.l1tjais.stratas.data.GoalKind
import com.l1tjais.stratas.data.Goals
import com.l1tjais.stratas.data.Money
import com.l1tjais.stratas.data.Q
import com.l1tjais.stratas.money.Debt
import com.l1tjais.stratas.money.DebtEntry
import com.l1tjais.stratas.money.DebtEntryKind
import com.l1tjais.stratas.money.Order
import com.l1tjais.stratas.money.Owed
import com.l1tjais.stratas.money.Tx
import com.l1tjais.stratas.money.TxType
import com.l1tjais.stratas.money.duePayment
import com.l1tjais.stratas.money.formatMoney
import com.l1tjais.stratas.money.freeBy
import com.l1tjais.stratas.money.nextDue
import com.l1tjais.stratas.money.ordered
import com.l1tjais.stratas.money.parseAmount
import com.l1tjais.stratas.money.payoff
import com.l1tjais.stratas.money.planAll
import com.l1tjais.stratas.ui.AccentButton
import com.l1tjais.stratas.ui.SectionLabel
import com.l1tjais.stratas.ui.SoftButton
import com.l1tjais.stratas.ui.Stratas
import com.l1tjais.stratas.ui.StratasCard
import com.l1tjais.stratas.ui.home.Bar
import com.l1tjais.stratas.ui.home.LocalEnv
import com.l1tjais.stratas.ui.home.MiniPill
import com.l1tjais.stratas.ui.home.Ring
import com.l1tjais.stratas.ui.home.Small
import com.l1tjais.stratas.ui.home.Tint
import com.l1tjais.stratas.ui.setup.OnePill
import com.l1tjais.stratas.ui.setup.Question
import com.l1tjais.stratas.ui.setup.TextAnswer
import com.l1tjais.stratas.ui.setup.ValueSlider
import com.l1tjais.stratas.ui.setup.ordinal
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

private fun monthYear(d: LocalDate) = d.format(DateTimeFormatter.ofPattern("MMMM yyyy", Locale.getDefault()))
private fun shortDay(d: LocalDate) = d.format(DateTimeFormatter.ofPattern("MMM d", Locale.getDefault()))
private fun monthsText(n: Int) = when {
    n < 12 -> if (n == 1) "1 month" else "$n months"
    n % 12 == 0 -> if (n == 12) "1 year" else "${n / 12} years"
    else -> "${n / 12} y ${n % 12} m"
}

/** Debts on the Money page: what's left, when it ends, and which to pay first. Shown only when there are some. */
@Composable
fun DebtsCard(money: Money, today: LocalDate, cur: String, onDebt: (String) -> Unit, onAdd: () -> Unit) {
    val c = Stratas.colors
    val context = LocalContext.current
    val goals = remember { Goals.get(context) }
    val all = money.debts()
    if (all.isEmpty()) return
    val lav = Tint.Lavender.color
    fun m(v: Double) = formatMoney(v, cur)
    val owe = all.filter { it.owed == Owed.IOwe }
    val open = owe.filter { !it.done }
    val owedToMe = all.filter { it.owed == Owed.OwedToMe && !it.done }
    StratasCard {
        SectionLabel("Debts", Icons.Outlined.CreditCard, lav)
        Spacer(Modifier.height(12.dp))
        if (owe.isNotEmpty()) {
            val left = open.sumOf { it.left }
            val most = owe.sumOf { it.most }
            val order = money.debtOrder()
            val plan = planAll(open, order)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Ring(if (most > 0) ((most - left) / most).toFloat() else 1f, lav, 64.dp, 7.dp) {
                    Text("${if (most > 0) ((most - left) / most * 100).toInt() else 100}%", style = MaterialTheme.typography.titleSmall, color = c.text)
                }
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(if (open.isEmpty()) "All paid off" else "${m(left)} left", style = MaterialTheme.typography.titleLarge, color = c.text)
                    Small(
                        when {
                            open.isEmpty() -> "Every debt here is done. That's a big one."
                            open.any { (it.payment ?: 0.0) <= 0 } -> "Add a monthly payment to each to see when they end."
                            plan.totalMonths == null -> "At these payments, not all of them end. A little more each month changes that."
                            else -> "Debt-free around ${monthYear(today.plusMonths(plan.totalMonths.toLong()))}, an estimate"
                        },
                        3,
                    )
                }
            }
            if (open.size > 1) {
                Spacer(Modifier.height(14.dp))
                OnePill(Order.entries.map { it.label }, order.label) { l -> Order.entries.firstOrNull { it.label == l }?.let { money.setDebtOrder(it) } }
                Spacer(Modifier.height(8.dp))
                Small(orderLine(open, order, cur), 6)
            }
            Spacer(Modifier.height(8.dp))
            ordered(owe, order).plus(owe.filter { it.done }).forEach { d -> DebtRow(d, today, cur, plan.months[d.id], { onDebt(d.id) }) {
                money.logDebt(d.id, d.regularPayment(today), goals)
                Toast.makeText(context, "Marked paid", Toast.LENGTH_SHORT).show()
            } }
        }
        if (owedToMe.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            SectionLabel("Owed to you", Icons.Outlined.Handshake, Tint.Sage.color)
            Spacer(Modifier.height(4.dp))
            owedToMe.forEach { d ->
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).clickable { onDebt(d.id) }.padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(d.name, style = MaterialTheme.typography.titleSmall, color = c.text, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(m(d.left), style = MaterialTheme.typography.titleSmall, color = c.text)
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        MiniPill("Add a debt", onAdd, filled = false)
    }
}

/** One sentence on why this order, and what the other one would cost. Everything is an estimate. */
private fun orderLine(open: List<Debt>, order: Order, cur: String): String {
    val first = ordered(open, order).firstOrNull() ?: return ""
    val why = when (order) {
        Order.Interest -> "Pay the regular amount on each, and anything extra goes to ${first.name} first: its interest is highest, so this costs the least."
        Order.Smallest -> "Pay the regular amount on each, and anything extra goes to ${first.name} first: it's the smallest, so it's gone soonest and its payment moves on to the next."
    }
    val a = planAll(open, Order.Interest)
    val b = planAll(open, Order.Smallest)
    if (a.totalMonths == null || b.totalMonths == null) return "$why When one is paid off, its payment moves to the next."
    val diff = b.interest - a.interest
    val compare = when {
        diff < 1 -> "With these debts, both orders come out about the same."
        order == Order.Interest -> "Smallest first would cost about ${formatMoney(diff, cur)} more in interest."
        else -> "Highest interest first would save about ${formatMoney(diff, cur)} in interest."
    }
    return "$why $compare (Estimates.)"
}

@Composable
private fun DebtRow(d: Debt, today: LocalDate, cur: String, months: Int?, onClick: () -> Unit, onPaid: () -> Unit) {
    val c = Stratas.colors
    val lav = Tint.Lavender.color
    val due = duePayment(d, today)
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).clickable(onClick = onClick).padding(vertical = 8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(d.name, style = MaterialTheme.typography.titleSmall, color = c.text, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(if (d.done) "Paid off" else formatMoney(d.left, cur), style = MaterialTheme.typography.titleSmall, color = if (d.done) Tint.Sage.color else c.text)
        }
        Spacer(Modifier.height(6.dp))
        Bar(d.fraction, if (d.done) Tint.Sage.color else lav)
        Spacer(Modifier.height(6.dp))
        if (!d.done) Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                when {
                    due != null -> "${formatMoney(d.paymentNow(), cur)} was due ${shortDay(due)}"
                    !d.hasPlan -> "Tap to add the monthly payment"
                    d.paymentNow() <= d.interestNow() -> "The payment doesn't cover the interest yet"
                    else -> "${formatMoney(d.paymentNow(), cur)} on ${shortDay(nextDue(d, today))}" + (months?.let { " · done around ${monthYear(today.plusMonths(it.toLong()))}" } ?: "")
                },
                style = MaterialTheme.typography.bodySmall, color = c.subtext, modifier = Modifier.weight(1f), maxLines = 2,
            )
            if (due != null) { Spacer(Modifier.width(8.dp)); MiniPill("Paid", onPaid) }
        }
    }
}

// ---------- One debt ----------

@Composable
fun DebtSheet(id: String, onEdit: () -> Unit, onClose: () -> Unit) {
    val env = LocalEnv.current
    val context = LocalContext.current
    val money = remember { Money.get(context) }
    val goals = remember { Goals.get(context) }
    val c = Stratas.colors
    val cur = env.answers[Q.CURRENCY] ?: ""
    val today = env.days.today()
    val d = money.debts().firstOrNull { it.id == id } ?: run { androidx.compose.runtime.LaunchedEffect(Unit) { onClose() }; return }
    fun m(v: Double) = formatMoney(v, cur)
    var ask by remember { mutableStateOf<String?>(null) }
    val mine = d.owed == Owed.IOwe
    MoneySheetFrame(onClose, d.name) {
        StratasCard {
            Text(if (d.done) "Paid off" else "${m(d.left)} left", style = MaterialTheme.typography.headlineMedium, color = c.text)
            Spacer(Modifier.height(10.dp))
            Bar(d.fraction, if (d.done) Tint.Sage.color else Tint.Lavender.color)
            Spacer(Modifier.height(8.dp))
            Small(if (mine) "${m(d.paidOff)} paid off of ${m(d.most)}" else "${m(d.paidOff)} paid back of ${m(d.most)}", 2)
            if (mine) {
                Spacer(Modifier.height(10.dp))
                val facts = buildList {
                    d.apr?.takeIf { it > 0 }?.let { add("Interest: ${"%.1f".format(Locale.getDefault(), it)}% a year, about ${m(d.interestNow())} this month") }
                        ?: add("No interest")
                    if (d.hasPlan) add("Payment: ${m(d.payment ?: 0.0)} on the ${ordinal(d.day!!)}" + if (d.bill != null) ", as one of your bills" else "")
                }
                facts.forEach { Small(it, 2) }
            }
        }
        val due = duePayment(d, today)
        if (mine && !d.done) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                if (due != null) AccentButton("Mark ${m(d.paymentNow())} paid", {
                    money.logDebt(d.id, d.regularPayment(today), goals)
                    Toast.makeText(context, "Marked paid", Toast.LENGTH_SHORT).show()
                })
                SoftButton("Pay extra", { ask = "extra" })
            }
            WhatIf(d, today, cur)
        }
        if (!mine && !d.done) AccentButton("Got some back", { ask = "back" })
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            SoftButton("Update what's left", { ask = "set" })
            SoftButton("Change", onEdit)
        }
        if (mine && d.goal == null && !d.done) SoftButton("Make it a goal in Progress", {
            val g = Goal(title = "Pay off ${d.name}", kind = GoalKind.Money, start = 0f, target = d.most.toFloat(), tint = "Lavender", from = "debt:${d.id}",
                log = listOf(com.l1tjais.stratas.data.Entry(today, d.paidOff.toFloat())))
            goals.add(g)
            money.saveDebt(d.copy(goal = g.id), goals)
            Toast.makeText(context, "Added to Progress", Toast.LENGTH_SHORT).show()
        })
        if (mine) Small("Dates and interest are estimates. Your bank's own numbers can differ a little, so update what's left now and then.", 4)
        TextButton({ money.removeDebt(d.id); onClose() }) { Text("Remove", color = c.subtext) }
    }
    when (ask) {
        "extra" -> AmountAsk("Pay extra", "All of it comes off what's left. It's taken from what's safe to spend until payday.", cur, null) { v ->
            if (v != null && v > 0) money.logDebt(d.id, DebtEntry(today, DebtEntryKind.Extra, minOf(v, d.left)), goals)
            ask = null
        }
        "set" -> AmountAsk("What's left now?", "From your bank or the person you owe. Stratas counts on from here.", cur, d.left) { v ->
            if (v != null) money.logDebt(d.id, DebtEntry(today, DebtEntryKind.Set, v), goals)
            ask = null
        }
        "back" -> AmountAsk("How much came back?", "It's added to what you can spend.", cur, null) { v ->
            if (v != null && v > 0) {
                val amt = minOf(v, d.left)
                val txId = Money.newId()
                money.logDebt(d.id, DebtEntry(today, DebtEntryKind.Extra, amt, tx = txId), goals)
                money.add(Tx(txId, today, TxType.In, amt, note = "Paid back: ${d.name}"))
            }
            ask = null
        }
    }
}

/** "What if I paid a bit more each month?" Moves the end date as you slide. */
@Composable
private fun WhatIf(d: Debt, today: LocalDate, cur: String) {
    if (!d.hasPlan) return
    val pay = d.payment ?: return
    val (top, step) = remember(d.id) { moneyRange(cur, 300f, (pay * 2).toFloat()) }
    var extra by remember { mutableFloatStateOf(0f) }
    val base = payoff(d.left, d.apr, pay)
    val more = payoff(d.left, d.apr, pay + extra)
    Question("What if you paid more each month?") {
        ValueSlider(
            extra, 0f, 0f..top, step,
            { if (it == 0f) "Just the regular payment" else "+${formatMoney(it.toDouble(), cur)} a month" },
            { extra = it },
            detail = { _ ->
                val mm = more.months
                val bm = base.months
                when {
                    mm == null -> "At this amount it doesn't cover the interest yet."
                    bm == null || extra == 0f -> "Done around ${monthYear(freeBy(d, today, mm))}, with about ${formatMoney(more.interest, cur)} in interest (estimates)."
                    else -> "Done around ${monthYear(freeBy(d, today, mm))}, ${monthsText(bm - mm)} sooner, about ${formatMoney(base.interest - more.interest, cur)} less interest (estimates)."
                }
            },
            ends = "As now" to "More",
        )
    }
}

/** Asks for one amount. Gives null when cancelled. */
@Composable
fun AmountAsk(title: String, line: String, cur: String, initial: Double?, onDone: (Double?) -> Unit) {
    val c = Stratas.colors
    var text by remember { mutableStateOf(initial?.let { formatMoney(it, "", cents = true) } ?: "") }
    AlertDialog(
        onDismissRequest = { onDone(null) },
        containerColor = c.card,
        title = { Text(title, style = MaterialTheme.typography.titleLarge, color = c.text) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Small(line, 4)
                AmountField(text, { text = it }, cur, autofocus = true, big = false)
            }
        },
        confirmButton = { AccentButton("Save", { onDone(parseAmount(text)) }) },
        dismissButton = { TextButton({ onDone(null) }) { Text("Cancel", color = c.subtext) } },
    )
}

// ---------- Adding or changing a debt ----------

@Composable
fun DebtEditor(id: String?, onClose: () -> Unit) {
    val env = LocalEnv.current
    val context = LocalContext.current
    val money = remember { Money.get(context) }
    val goals = remember { Goals.get(context) }
    val cur = env.answers[Q.CURRENCY] ?: ""
    val today = env.days.today()
    val old = money.debts().firstOrNull { it.id == id }
    var owed by remember { mutableStateOf(old?.owed ?: Owed.IOwe) }
    var name by remember { mutableStateOf(old?.name ?: "") }
    var leftText by remember { mutableStateOf(old?.left?.let { formatMoney(it, "", cents = true) } ?: "") }
    var apr by remember { mutableStateOf(old?.apr?.toFloat()) }
    var payText by remember { mutableStateOf(old?.payment?.let { formatMoney(it, "", cents = true) } ?: "") }
    var day by remember { mutableStateOf(old?.day?.toFloat()) }
    var bill by remember { mutableStateOf(old?.bill) }
    val left = parseAmount(leftText)
    val pay = parseAmount(payText)
    MoneySheetFrame(onClose, if (old == null) "A debt" else "Change ${old.name}") {
        OnePill(listOf("I owe", "Someone owes me"), if (owed == Owed.IOwe) "I owe" else "Someone owes me") { owed = if (it == "Someone owes me") Owed.OwedToMe else Owed.IOwe }
        TextAnswer(old?.name, { name = it }, if (owed == Owed.IOwe) "Like: credit card, car loan, Mum" else "Who? Like: Sam")
        Question("How much is left?") { AmountField(leftText, { leftText = it }, cur, autofocus = false, big = false) }
        if (owed == Owed.IOwe) {
            Question("Interest a year", "From the contract or the bank app. Leave it at zero if there's none.") {
                ValueSlider(apr, 0f, 0f..40f, 0.1f, { if (it == 0f) "No interest" else "%.1f%%".format(Locale.getDefault(), it) }, { apr = it },
                    detail = { v -> left?.takeIf { v > 0 }?.let { "About ${formatMoney(it * v / 100 / 12, cur)} a month at the start" } ?: "" })
            }
            Question("Monthly payment", "What you pay each month. Payments are set aside from what's safe to spend, like bills.") {
                AmountField(payText, { payText = it }, cur, autofocus = false, big = false)
                Spacer(Modifier.height(12.dp))
                ValueSlider(day, today.dayOfMonth.toFloat(), 1f..31f, 1f, { "On the ${ordinal(it.toInt())}" }, { day = it }, ends = "1st" to "31st")
                if (left != null && pay != null && (apr ?: 0f) > 0 && pay <= left * (apr ?: 0f) / 100 / 12) {
                    Spacer(Modifier.height(8.dp))
                    Small("That's less than the monthly interest, so the debt would grow. Many cards ask for more than this.", 3)
                }
            }
            val bills = money.bills()
            if (bills.isNotEmpty()) Question("Is the payment already one of your bills?", "Then it's only counted once.") {
                OnePill(bills.map { it.name } + "No", bills.firstOrNull { it.id == bill }?.name ?: "No") { n -> bill = bills.firstOrNull { it.name == n }?.id }
            }
        }
        val ready = name.isNotBlank() && left != null
        if (!ready) Small("Add a name and how much is left to save it.", 2)
        AccentButton("Save", {
            if (!ready) return@AccentButton
            val l = left!!
            val base = old ?: Debt(Money.newId(), name.trim(), owed, l, today)
            // A changed amount is kept as "what's left now", so the paid-off part stays right.
            val log = if (old != null && kotlin.math.abs(old.left - l) > 0.005) old.log + DebtEntry(today, DebtEntryKind.Set, l) else base.log
            money.saveDebt(
                base.copy(
                    name = name.trim(), owed = owed, log = log,
                    apr = if (owed == Owed.IOwe) apr?.toDouble()?.takeIf { it > 0 } else null,
                    payment = if (owed == Owed.IOwe) pay?.takeIf { it > 0 } else null,
                    day = if (owed == Owed.IOwe && pay != null) (day ?: today.dayOfMonth.toFloat()).toInt() else null,
                    bill = if (owed == Owed.IOwe) bill else null,
                ),
                goals,
            )
            onClose()
        }, Modifier.fillMaxWidth())
    }
}

/** The debts list for "Your money plan". */
@Composable
fun DebtList(money: Money, cur: String, onDebt: (String?) -> Unit) {
    val c = Stratas.colors
    Question("Debts", "Loans, cards, money you owe people, and money others owe you.") {
        money.debts().forEach { d ->
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).clickable { onDebt(d.id) }.padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(d.name, style = MaterialTheme.typography.titleSmall, color = c.text)
                    Text(
                        if (d.owed == Owed.OwedToMe) "Owes you" else d.payment?.let { "${formatMoney(it, cur)} a month" } ?: "No monthly payment yet",
                        style = MaterialTheme.typography.bodySmall, color = c.subtext,
                    )
                }
                Text(if (d.done) "Paid off" else formatMoney(d.left, cur), style = MaterialTheme.typography.titleSmall, color = c.text)
            }
        }
        Spacer(Modifier.height(6.dp))
        SoftButton("Add a debt", { onDebt(null) })
    }
}

