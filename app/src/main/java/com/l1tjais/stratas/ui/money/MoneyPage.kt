package com.l1tjais.stratas.ui.money

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Celebration
import androidx.compose.material.icons.outlined.DirectionsBus
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.PieChart
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Restaurant
import androidx.compose.material.icons.outlined.Savings
import androidx.compose.material.icons.outlined.ShoppingBag
import androidx.compose.material.icons.outlined.ShoppingBasket
import androidx.compose.material.icons.outlined.TrendingUp
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.l1tjais.stratas.data.Board
import com.l1tjais.stratas.data.Money
import com.l1tjais.stratas.data.Q
import com.l1tjais.stratas.money.Safe
import com.l1tjais.stratas.money.Tx
import com.l1tjais.stratas.money.TxType
import com.l1tjais.stratas.money.byCategory
import com.l1tjais.stratas.money.formatMoney
import com.l1tjais.stratas.money.monthlySpending
import com.l1tjais.stratas.money.upcomingBills
import com.l1tjais.stratas.money.weeklySpending
import com.l1tjais.stratas.ui.AccentButton
import com.l1tjais.stratas.ui.SectionLabel
import com.l1tjais.stratas.ui.SkyPhase
import com.l1tjais.stratas.ui.SoftButton
import com.l1tjais.stratas.ui.Stratas
import com.l1tjais.stratas.ui.StratasCard
import com.l1tjais.stratas.ui.home.Bar
import com.l1tjais.stratas.ui.home.LocalEnv
import com.l1tjais.stratas.ui.home.MiniBars
import com.l1tjais.stratas.ui.home.MiniPill
import com.l1tjais.stratas.ui.home.Ring
import com.l1tjais.stratas.ui.home.SkyPage
import com.l1tjais.stratas.ui.home.Small
import com.l1tjais.stratas.ui.home.Tint
import com.l1tjais.stratas.ui.setup.OnePill
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.time.temporal.ChronoUnit
import java.util.Locale

/** The parts of the Money page you can hide, in "Your money plan". */
enum class MoneyPart(val label: String) { Debts("Debts"), Coming("Coming up"), Where("Where it went"), Time("Over time"), Recent("Recent") }

const val MONEY_HIDDEN = "money_hidden"

/** Which money sheet is open, from the Money page or the plus button. */
sealed interface MoneySheet {
    data object Spend : MoneySheet
    data object In : MoneySheet
    data object Save : MoneySheet
    data object Plan : MoneySheet
    data class EditBill(val id: String?) : MoneySheet
    data class ShowTx(val id: String) : MoneySheet
    data class ShowDebt(val id: String) : MoneySheet
    data class EditDebt(val id: String?) : MoneySheet
}

fun Board.moneyHidden(part: MoneyPart) = part.name in list(MONEY_HIDDEN)

/**
 * Money: one clear number, what's safe to spend today, and how it came about. Then what's coming up,
 * where the money went, and how spending moves over weeks and months. Everything is entered by hand.
 */
@Composable
fun MoneyPage(board: Board, phase: SkyPhase) {
    val env = LocalEnv.current
    val context = LocalContext.current
    val money = remember { Money.get(context) }
    val a = env.answers
    val cur = a[Q.CURRENCY] ?: ""
    @Suppress("UNUSED_EXPRESSION") env.minute // a new day starts while the page is open
    val today = env.days.today()
    val safe = money.safe(a, today)
    var sheet by remember { mutableStateOf<MoneySheet?>(null) }
    val kicker = safe?.let { s ->
        if (s.period.payday) (if (s.daysLeft == 1) "Payday tomorrow" else "Payday in ${s.daysLeft} days")
        else today.month.getDisplayName(TextStyle.FULL, Locale.getDefault()) + " · ${s.daysLeft} days left"
    }
    SkyPage(
        board, phase, kicker, "Money",
        action = { tint -> IconButton({ sheet = MoneySheet.Plan }) { Icon(Icons.Outlined.Tune, "Your money plan", tint = tint) } },
    ) {
        if (safe == null) StartCard { sheet = MoneySheet.Plan } else SafeCard(safe, cur, { sheet = MoneySheet.Spend }, { sheet = MoneySheet.In })
        if (safe != null) SavingNudge(money, safe, cur) { sheet = MoneySheet.Save }
        if (!board.moneyHidden(MoneyPart.Debts)) DebtsCard(money, today, cur, { sheet = MoneySheet.ShowDebt(it) }) { sheet = MoneySheet.EditDebt(null) }
        if (!board.moneyHidden(MoneyPart.Coming)) ComingUp(money, today, cur, { sheet = MoneySheet.EditBill(it) }, { sheet = MoneySheet.ShowDebt(it) })
        val txs = money.txs()
        if (!board.moneyHidden(MoneyPart.Where)) WhereItWent(txs, safe?.period?.start ?: today.withDayOfMonth(1), today, cur, safe?.period?.payday == true)
        if (!board.moneyHidden(MoneyPart.Time)) OverTime(board, txs, today, cur)
        if (!board.moneyHidden(MoneyPart.Recent)) Recent(txs, cur) { sheet = MoneySheet.ShowTx(it) }
        Text(
            "Everything here is what you entered, and it stays on this phone.",
            style = MaterialTheme.typography.bodySmall, color = Stratas.colors.subtext, textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
        )
    }
    sheet?.let { MoneySheets(it, onChange = { s -> sheet = s }) }
}

// ---------- The big number ----------

@Composable
private fun StartCard(onPlan: () -> Unit) {
    StratasCard {
        SectionLabel("Safe to spend today", Icons.Outlined.AccountBalanceWallet, Tint.Gold.color)
        Spacer(Modifier.height(12.dp))
        Text("Tell Stratas what comes in", style = MaterialTheme.typography.titleLarge, color = Stratas.colors.text)
        Spacer(Modifier.height(6.dp))
        Small("Your pay and payday, or a monthly budget. Stratas then works out what's safe to spend each day, after bills and savings.", 5)
        Spacer(Modifier.height(14.dp))
        AccentButton("Set up money", onPlan)
    }
}

@Composable
private fun SafeCard(s: Safe, cur: String, onSpend: () -> Unit, onIn: () -> Unit) {
    val c = Stratas.colors
    val gold = Tint.Gold.color
    var open by rememberSaveable { mutableStateOf(false) }
    fun m(v: Double) = formatMoney(v, cur)
    StratasCard {
        SectionLabel("Safe to spend today", Icons.Outlined.AccountBalanceWallet, gold)
        Spacer(Modifier.height(10.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(m(s.leftToday.coerceAtLeast(0.0)), style = MaterialTheme.typography.displaySmall.copy(fontWeight = FontWeight.SemiBold), color = c.text, maxLines = 1)
                Spacer(Modifier.height(2.dp))
                Text(
                    when {
                        s.usedUp -> "for today"
                        s.leftToday < 0 -> "left today, of ${m(s.daily)}"
                        s.spentToday > 0 -> "left of today's ${m(s.daily)}"
                        else -> "for today, and every day until payday".takeIf { s.period.payday } ?: "for today, and every day this month"
                    },
                    style = MaterialTheme.typography.bodyMedium, color = c.subtext,
                )
            }
            // The ring is what's left of this period's spending money.
            val frac = if (s.pot > 0) (s.leftInPeriod / s.pot).toFloat() else 0f
            Ring(frac, gold, 76.dp, 8.dp) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("${s.daysLeft}", style = MaterialTheme.typography.titleLarge, color = c.text)
                    Text(if (s.daysLeft == 1) "day" else "days", style = MaterialTheme.typography.labelSmall, color = c.subtext)
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        Small(message(s, cur), 4)
        Spacer(Modifier.height(14.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            AccentButton("I spent", onSpend)
            SoftButton("Money in", onIn)
        }
        Spacer(Modifier.height(10.dp))
        Row(
            Modifier.clip(RoundedCornerShape(12.dp)).clickable { open = !open }.padding(vertical = 6.dp, horizontal = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("How this is worked out", style = MaterialTheme.typography.labelLarge, color = gold)
            Icon(if (open) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore, null, tint = gold, modifier = Modifier.size(18.dp))
        }
        AnimatedVisibility(open, enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) { Breakdown(s, cur) }
    }
}

/** One calm sentence about where things stand. Never guilt. */
private fun message(s: Safe, cur: String): String {
    fun m(v: Double) = formatMoney(v, cur)
    val until = if (s.period.payday) "until payday" else "this month"
    return when {
        s.pot <= 0 && s.spent == 0.0 -> "Bills${if (s.debts > 0) ", debts" else ""} and savings take up everything this time. You can change them in your money plan."
        s.usedUp -> "The money for spending $until is used up. Bills${if (s.debts > 0) ", debt payments" else ""} and savings are still set aside."
        s.leftToday < 0 -> {
            val rest = s.daysLeft - 1
            if (rest <= 0) "${m(-s.leftToday)} over today's share. Payday is tomorrow, so it all starts fresh."
            else "${m(-s.leftToday)} over today's share. That's okay: it comes out of the next $rest ${if (rest == 1) "day" else "days"}, about ${m(-s.leftToday / rest)} less each."
        }
        else -> "${m(s.leftInPeriod)} left for spending $until."
    }
}

@Composable
private fun Breakdown(s: Safe, cur: String) {
    val c = Stratas.colors
    fun m(v: Double) = formatMoney(v, cur)
    val fmt = DateTimeFormatter.ofPattern("MMM d", Locale.getDefault())
    Column(Modifier.padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        if (s.fromBudget) Line("Your budget", "+" + m(s.income))
        else if (s.income > 0) Line(if (s.period.payday) "Pay on ${s.period.start.format(fmt)}" else "Pay", "+" + m(s.income))
        if (s.bills > 0) Line(if (s.billCount == 1) "1 bill until payday" else "${s.billCount} bills until ${if (s.period.payday) "payday" else "the month ends"}", "−" + m(s.bills))
        if (s.saving > 0) Line("Put aside for savings", "−" + m(s.saving))
        if (s.debts > 0) Line(if (s.debtCount == 1) "Debt payment" else "Debt payments (${s.debtCount})", "−" + m(s.debts))
        if (s.extra > 0) Line("Extra money in", "+" + m(s.extra))
        if (s.spentBefore > 0) Line("Spent before today", "−" + m(s.spentBefore))
        HorizontalDivider(color = c.line)
        Line("Left this morning", m(s.leftThisMorning), bold = true)
        Line("Shared over ${s.daysLeft} ${if (s.daysLeft == 1) "day" else "days"}", m(s.daily) + " a day", bold = true)
        if (s.spentToday > 0) Line("Spent today", "−" + m(s.spentToday))
        Spacer(Modifier.height(2.dp))
        Small("Bills count on the day they're due, as if paid. What you spend today changes tomorrow's share, not today's.", 4)
    }
}

@Composable
private fun Line(label: String, value: String, bold: Boolean = false) {
    val c = Stratas.colors
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = if (bold) c.text else c.subtext, modifier = Modifier.weight(1f))
        Text(value, style = if (bold) MaterialTheme.typography.titleSmall else MaterialTheme.typography.bodyMedium, color = c.text)
    }
}

/** On payday: a nudge to move the savings before they get spent. */
@Composable
private fun SavingNudge(money: Money, s: Safe, cur: String, onSave: () -> Unit) {
    val a = LocalEnv.current.answers
    val plan = money.plan(a)
    if (!plan.usesIncome || (plan.saving ?: 0.0) <= 0 || !s.period.payday) return
    if (money.savingSkipped(s.period.start)) return
    if (money.txs().any { it.type == TxType.Save && it.day in s.period }) return
    // A nudge for the first days after payday only; after that it would just be noise.
    if (ChronoUnit.DAYS.between(s.period.start, LocalEnv.current.days.today()) > 3) return
    StratasCard {
        SectionLabel("Payday", Icons.Outlined.Savings, Tint.Sage.color)
        Spacer(Modifier.height(10.dp))
        Text("Put aside ${formatMoney(s.saving, cur)}?", style = MaterialTheme.typography.titleMedium, color = Stratas.colors.text)
        Small("Moving it on payday, before it gets spent, is what makes saving work. It's already left out of today's number.", 4)
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            AccentButton("I put it aside", onSave)
            SoftButton("Skip", { money.skipSaving(s.period.start, true) })
        }
    }
}

// ---------- Coming up ----------

/** A bill or a debt payment coming up. */
private class Due(val id: String, val name: String, val amount: Double, val day: LocalDate, val debt: Boolean)

/** Bills and debt payments in the next [days] days, soonest first. Debt payments already covered by a bill aren't listed twice. */
fun dueSoon(money: Money, today: LocalDate, days: Int): List<Triple<String, Double, LocalDate>> = dues(money, today, days).map { Triple(it.name, it.amount, it.day) }

private fun dues(money: Money, today: LocalDate, days: Int): List<Due> {
    val until = today.plusDays(days.toLong())
    val bills = upcomingBills(money.bills(), today, days).map { (b, d) -> Due(b.id, b.name, b.amount, d, false) }
    val debts = money.debts().filter { it.owed == com.l1tjais.stratas.money.Owed.IOwe && !it.done && it.bill == null }.flatMap { d ->
        d.dueBetween(today, until).map { Due(d.id, "${d.name} payment", d.paymentNow(), it, true) }
    }
    return (bills + debts).sortedBy { it.day }
}

@Composable
private fun ComingUp(money: Money, today: LocalDate, cur: String, onBill: (String?) -> Unit, onDebt: (String) -> Unit) {
    val c = Stratas.colors
    val bills = money.bills()
    val up = dues(money, today, 14)
    StratasCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f)) { SectionLabel("Coming up", Icons.Outlined.ReceiptLong, Tint.Coral.color) }
            Icon(Icons.Outlined.Add, "Add a bill", tint = c.subtext, modifier = Modifier.clip(RoundedCornerShape(50)).clickable { onBill(null) }.padding(4.dp).size(20.dp))
        }
        Spacer(Modifier.height(12.dp))
        if (bills.isEmpty() && up.isEmpty()) {
            Small("Add rent, phone, subscriptions. Stratas keeps their money out of what's safe to spend, and shows them in Your day before they're due.", 5)
            Spacer(Modifier.height(12.dp))
            MiniPill("Add a bill", { onBill(null) })
            return@StratasCard
        }
        if (up.isEmpty()) Small("Nothing due in the next two weeks.")
        up.take(6).forEach { u ->
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).clickable { if (u.debt) onDebt(u.id) else onBill(u.id) }.padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(u.name, style = MaterialTheme.typography.titleSmall, color = c.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(dueText(u.day, today), style = MaterialTheme.typography.bodySmall, color = if (u.day == today) Tint.Coral.color else c.subtext)
                }
                Text(formatMoney(u.amount, cur, cents = true), style = MaterialTheme.typography.titleSmall, color = c.text)
            }
        }
        val later = bills.size - up.filter { !it.debt }.map { it.id }.distinct().size
        if (later > 0) Small("And $later more ${if (later == 1) "bill" else "bills"} later on. Tap + to add one, or a bill to change it.", 2)
    }
}

fun dueText(due: LocalDate, today: LocalDate): String {
    val n = ChronoUnit.DAYS.between(today, due)
    val day = due.format(DateTimeFormatter.ofPattern("EEE d MMM", Locale.getDefault()))
    return when (n) {
        0L -> "Due today"
        1L -> "Tomorrow · $day"
        else -> "In $n days · $day"
    }
}

// ---------- Where it went ----------

@Composable
private fun WhereItWent(txs: List<Tx>, from: LocalDate, today: LocalDate, cur: String, sincePayday: Boolean) {
    val c = Stratas.colors
    val cats = byCategory(txs, from, today.plusDays(1))
    StratasCard {
        SectionLabel("Where it went", Icons.Outlined.PieChart, Tint.Rose.color)
        Spacer(Modifier.height(4.dp))
        Small(if (sincePayday) "Since payday" else "This month", 1)
        Spacer(Modifier.height(12.dp))
        if (cats.isEmpty()) {
            Small("What you spend shows up here by category, so you can see where it goes.")
            return@StratasCard
        }
        val top = cats.first().second
        val total = cats.sumOf { it.second }
        cats.take(6).forEach { (cat, amt) ->
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 5.dp)) {
                Icon(categoryIcon(cat), null, tint = Tint.Rose.color, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Row {
                        Text(cat, style = MaterialTheme.typography.bodyMedium, color = c.text, modifier = Modifier.weight(1f), maxLines = 1)
                        Text(formatMoney(amt, cur), style = MaterialTheme.typography.bodyMedium, color = c.text)
                    }
                    Spacer(Modifier.height(4.dp))
                    Bar((amt / top).toFloat(), Tint.Rose.color)
                }
            }
        }
        if (cats.size > 6) Small("And ${cats.size - 6} more.", 1)
        Spacer(Modifier.height(6.dp))
        Text("${formatMoney(total, cur)} in all", style = MaterialTheme.typography.titleSmall, color = c.text)
    }
}

fun categoryIcon(cat: String): ImageVector = when (cat.lowercase()) {
    "food", "groceries" -> Icons.Outlined.ShoppingBasket
    "eating out", "restaurants", "coffee" -> Icons.Outlined.Restaurant
    "transport", "car", "fuel", "travel" -> Icons.Outlined.DirectionsBus
    "shopping", "clothes" -> Icons.Outlined.ShoppingBag
    "fun", "going out", "games" -> Icons.Outlined.Celebration
    "home", "house" -> Icons.Outlined.Home
    "health", "sport", "gym" -> Icons.Outlined.FavoriteBorder
    "bills" -> Icons.Outlined.ReceiptLong
    else -> Icons.Outlined.Payments
}

// ---------- Over time ----------

@Composable
private fun OverTime(board: Board, txs: List<Tx>, today: LocalDate, cur: String) {
    val c = Stratas.colors
    val months = board["money_chart"] == "months"
    val series = if (months) monthlySpending(txs, today, 6) else weeklySpending(txs, today, 8)
    StratasCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f)) { SectionLabel("Over time", Icons.Outlined.BarChart, Tint.Sky.color) }
        }
        Spacer(Modifier.height(10.dp))
        OnePill(listOf("Weeks", "Months"), if (months) "Months" else "Weeks") { board["money_chart"] = if (it == "Months") "months" else null }
        Spacer(Modifier.height(14.dp))
        if (series.all { it.second == 0.0 }) {
            Small("Your spending ${if (months) "month by month" else "week by week"} shows here as you add it.")
            return@StratasCard
        }
        val now = series.last().second
        // Only full weeks or months that had spending count toward the usual amount.
        val past = series.dropLast(1).map { it.second }.filter { it > 0 }
        Text(formatMoney(now, cur), style = MaterialTheme.typography.headlineSmall, color = c.text)
        Small(if (months) "this month so far" else "this week so far", 1)
        Spacer(Modifier.height(12.dp))
        MiniBars(series.map { it.second.toFloat() }, Tint.Sky.color, height = 64.dp)
        Spacer(Modifier.height(6.dp))
        Row {
            val f = DateTimeFormatter.ofPattern(if (months) "MMM" else "d MMM", Locale.getDefault())
            Text(series.first().first.format(f), style = MaterialTheme.typography.labelSmall, color = c.subtext, modifier = Modifier.weight(1f))
            Text(if (months) "This month" else "This week", style = MaterialTheme.typography.labelSmall, color = c.subtext)
        }
        if (past.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            val avg = past.average()
            Small("Usually about ${formatMoney(avg, cur)} a ${if (months) "month" else "week"}" + if (past.size < 3) ", from only ${past.size} so far." else ".", 2)
        }
    }
}

// ---------- Recent ----------

@Composable
private fun Recent(txs: List<Tx>, cur: String, onTx: (String) -> Unit) {
    val c = Stratas.colors
    var all by rememberSaveable { mutableStateOf(false) }
    val list = txs.sortedWith(compareByDescending<Tx> { it.day }).let { if (all) it.take(60) else it.take(6) }
    StratasCard {
        SectionLabel("Recent", Icons.Outlined.History, Tint.Lavender.color)
        Spacer(Modifier.height(8.dp))
        if (list.isEmpty()) {
            Small("Spends and extra money you add show here. Tap one to change or remove it.")
            return@StratasCard
        }
        list.forEach { t -> TxRow(t, cur) { onTx(t.id) } }
        if (txs.size > 6) {
            Spacer(Modifier.height(6.dp))
            MiniPill(if (all) "Show less" else "Show more", { all = !all }, filled = false)
        }
    }
}

@Composable
fun TxRow(t: Tx, cur: String, onClick: () -> Unit) {
    val c = Stratas.colors
    val (icon, tint) = when (t.type) {
        TxType.Spend -> categoryIcon(t.category ?: "") to Tint.Rose.color
        TxType.In -> Icons.Outlined.TrendingUp to Tint.Sage.color
        TxType.Save -> Icons.Outlined.Savings to Tint.Sage.color
    }
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).clickable(onClick = onClick).padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(34.dp).clip(RoundedCornerShape(12.dp)).background(c.chip), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = tint, modifier = Modifier.size(18.dp))
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(txTitle(t), style = MaterialTheme.typography.bodyMedium, color = c.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(dayText(t.day), style = MaterialTheme.typography.bodySmall, color = c.subtext, maxLines = 1)
        }
        Text(
            when (t.type) {
                TxType.Spend -> "−" + formatMoney(t.amount, cur, cents = true)
                else -> "+" + formatMoney(t.amount, cur, cents = true)
            },
            style = MaterialTheme.typography.titleSmall,
            color = if (t.type == TxType.Spend) c.text else Tint.Sage.color,
        )
    }
}

fun txTitle(t: Tx): String = when (t.type) {
    TxType.Spend -> t.note?.let { "$it · ${t.category ?: "Other"}" } ?: (t.category ?: "Spent")
    TxType.In -> t.note ?: "Money in"
    TxType.Save -> "Put aside" + (t.note?.let { " · $it" } ?: "")
}

fun dayText(d: LocalDate): String {
    val n = ChronoUnit.DAYS.between(d, LocalDate.now())
    return when (n) {
        0L -> "Today"
        1L -> "Yesterday"
        in 2..6 -> d.dayOfWeek.getDisplayName(TextStyle.FULL, Locale.getDefault())
        else -> d.format(DateTimeFormatter.ofPattern("d MMM", Locale.getDefault()))
    }
}

/** For cards elsewhere: the money store and today's number, kept fresh. */
@Composable
fun rememberSafe(): Pair<Money, Safe?> {
    val env = LocalEnv.current
    val context = LocalContext.current
    val money = remember { Money.get(context) }
    @Suppress("UNUSED_EXPRESSION") env.minute
    return money to money.safe(env.answers, env.days.today())
}
