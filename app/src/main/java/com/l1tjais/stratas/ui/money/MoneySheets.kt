package com.l1tjais.stratas.ui.money

import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.l1tjais.stratas.data.Board
import com.l1tjais.stratas.data.GoalKind
import com.l1tjais.stratas.data.Goals
import com.l1tjais.stratas.data.Money
import com.l1tjais.stratas.data.Q
import com.l1tjais.stratas.money.Bill
import com.l1tjais.stratas.money.Every
import com.l1tjais.stratas.money.Tx
import com.l1tjais.stratas.money.TxType
import com.l1tjais.stratas.money.currencyScale
import com.l1tjais.stratas.money.formatMoney
import com.l1tjais.stratas.money.parseAmount
import com.l1tjais.stratas.ui.AccentButton
import com.l1tjais.stratas.ui.SectionLabel
import com.l1tjais.stratas.ui.SoftButton
import com.l1tjais.stratas.ui.Stratas
import com.l1tjais.stratas.ui.StratasCard
import com.l1tjais.stratas.ui.home.LocalEnv
import com.l1tjais.stratas.ui.home.Small
import com.l1tjais.stratas.ui.setup.OnePill
import com.l1tjais.stratas.ui.setup.Pills
import com.l1tjais.stratas.ui.setup.Question
import com.l1tjais.stratas.ui.setup.TextAnswer
import com.l1tjais.stratas.ui.setup.ValueSlider
import com.l1tjais.stratas.ui.setup.ordinal
import java.time.Month
import java.time.format.TextStyle
import java.util.Locale

/** Opens whichever money sheet is asked for. [onChange] moves to another sheet, or null to close. */
@Composable
fun MoneySheets(sheet: MoneySheet, onChange: (MoneySheet?) -> Unit) {
    val close = { onChange(null) }
    when (sheet) {
        MoneySheet.Spend -> SpendSheet(close)
        MoneySheet.In -> InSheet(close)
        MoneySheet.Save -> SaveSheet(close)
        MoneySheet.Plan -> PlanSheet(close)
        is MoneySheet.EditBill -> BillDialog(sheet.id, close)
        is MoneySheet.ShowTx -> TxDialog(sheet.id, close)
        is MoneySheet.ShowDebt -> DebtSheet(sheet.id, { onChange(MoneySheet.EditDebt(sheet.id)) }, close)
        is MoneySheet.EditDebt -> DebtEditor(sheet.id, close)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MoneySheetFrame(onClose: () -> Unit, title: String, content: @Composable ColumnScope.() -> Unit) {
    val c = Stratas.colors
    ModalBottomSheet(onDismissRequest = onClose, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), containerColor = c.background) {
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 18.dp).padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(title, style = MaterialTheme.typography.headlineSmall, color = c.text)
            content()
        }
    }
}

/** A big field for an amount, ready to type into as soon as it opens. */
@Composable
fun AmountField(text: String, onText: (String) -> Unit, cur: String, autofocus: Boolean = true, big: Boolean = true) {
    val c = Stratas.colors
    val focus = remember { FocusRequester() }
    if (autofocus) LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
    OutlinedTextField(
        value = text,
        onValueChange = { new -> onText(new.filter { it.isDigit() || it == '.' || it == ',' || it == ' ' }.take(12)) },
        modifier = Modifier.fillMaxWidth().focusRequester(focus),
        placeholder = { Text(if (big) "0" else "How much", style = if (big) MaterialTheme.typography.displaySmall else MaterialTheme.typography.bodyLarge, color = c.subtext.copy(alpha = if (big) 0.5f else 1f)) },
        suffix = cur.takeIf { it.isNotEmpty() }?.let { { Text(it, style = if (big) MaterialTheme.typography.headlineSmall else MaterialTheme.typography.bodyLarge, color = c.subtext) } },
        singleLine = true,
        textStyle = (if (big) MaterialTheme.typography.displaySmall else MaterialTheme.typography.bodyLarge).copy(color = c.text),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        shape = RoundedCornerShape(22.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = c.accent, unfocusedBorderColor = c.chip, cursorColor = c.accent,
            focusedContainerColor = c.card, unfocusedContainerColor = c.card,
        ),
    )
}

// ---------- I spent ----------

@Composable
private fun SpendSheet(onClose: () -> Unit) {
    val env = LocalEnv.current
    val context = LocalContext.current
    val money = remember { Money.get(context) }
    val a = env.answers
    val cur = a[Q.CURRENCY] ?: ""
    val today = env.days.today()
    val cats = money.categories()
    var text by remember { mutableStateOf("") }
    var cat by remember { mutableStateOf(money.lastCategory?.takeIf { it in cats } ?: cats.first()) }
    var note by remember { mutableStateOf("") }
    var yesterday by remember { mutableStateOf(false) }
    val amount = parseAmount(text)
    MoneySheetFrame(onClose, "What did you spend?") {
        AmountField(text, { text = it }, cur)
        SectionLabel("On")
        Pills(cats, { it == cat }) { cat = it }
        TextAnswer(null, { note = it }, "What for? (if you like)")
        OnePill(listOf("Today", "Yesterday"), if (yesterday) "Yesterday" else "Today") { yesterday = it == "Yesterday" }
        AccentButton("Save", {
            if (amount == null || amount <= 0) return@AccentButton
            val day = if (yesterday) today.minusDays(1) else today
            money.add(Tx(Money.newId(), day, TxType.Spend, amount, cat, note.trim().ifEmpty { null }))
            money.lastCategory = cat
            val left = money.safe(a, today)?.leftToday
            Toast.makeText(
                context,
                if (left == null) "Saved" else if (left >= 0) "Saved. ${formatMoney(left, cur)} left for today." else "Saved. The rest of the days share it.",
                Toast.LENGTH_SHORT,
            ).show()
            onClose()
        }, Modifier.fillMaxWidth())
    }
}

// ---------- Money in ----------

@Composable
private fun GoalPicker(goal: String?, onGoal: (String?) -> Unit) {
    val context = LocalContext.current
    val goals = remember { Goals.get(context) }
    val list = goals.active().filter { it.kind == GoalKind.Money && it.from?.startsWith("debt:") != true }
    if (list.isEmpty()) {
        Small("Add a savings goal in Progress, and money you put aside fills it in.", 3)
        return
    }
    val names = list.map { it.title } + "Just savings"
    val picked = list.firstOrNull { it.id == goal }?.title ?: "Just savings"
    OnePill(names, picked) { t -> onGoal(list.firstOrNull { it.title == t }?.id) }
}

/** The goal savings usually go into: the last one used, else the first savings goal. */
@Composable
private fun defaultGoal(money: Money): String? {
    val context = LocalContext.current
    val list = remember { Goals.get(context) }.active().filter { it.kind == GoalKind.Money && it.from?.startsWith("debt:") != true }
    return list.firstOrNull { it.id == money.saveGoal }?.id ?: list.firstOrNull()?.id
}

@Composable
private fun InSheet(onClose: () -> Unit) {
    val env = LocalEnv.current
    val context = LocalContext.current
    val money = remember { Money.get(context) }
    val goals = remember { Goals.get(context) }
    val a = env.answers
    val cur = a[Q.CURRENCY] ?: ""
    val today = env.days.today()
    var text by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var pct by remember { mutableFloatStateOf(50f) }
    // Where the kept part goes: a debt ("debt:<id>"), a savings goal (its id), or just savings (null).
    val openDebts = money.debts().filter { it.owed == com.l1tjais.stratas.money.Owed.IOwe && !it.done }
    val dearest = openDebts.filter { (it.apr ?: 0.0) > 0 }.maxByOrNull { it.apr ?: 0.0 }
    val dg = defaultGoal(money)
    var target by remember { mutableStateOf<String?>(null) }
    var picked by remember { mutableStateOf(false) }
    // A debt that charges interest usually costs more than savings earn, so it's suggested first. You still choose.
    LaunchedEffect(dg, dearest?.id) { if (!picked) target = dearest?.let { "debt:${it.id}" } ?: dg }
    val toDebt = target?.startsWith("debt:") == true
    val amount = parseAmount(text) ?: 0.0
    val toSave = amount * pct / 100
    val toSpend = amount - toSave
    val safe = money.safe(a, today)
    val keepWord = if (toDebt) "to the debt" else "to savings"
    MoneySheetFrame(onClose, "Money came in") {
        Small("Extra money, like selling something or a gift. Your regular pay stays as it is.", 3)
        AmountField(text, { text = it }, cur)
        TextAnswer(null, { note = it }, "What was it? Like: sold my old bike")
        Question("Where should it go?") {
            ValueSlider(
                pct, 50f, 0f..100f, 5f,
                { p -> when (p.toInt()) { 0 -> "All to spend"; 100 -> "All $keepWord"; else -> "${p.toInt()}% $keepWord" } },
                { pct = it },
                detail = { _ ->
                    if (amount <= 0) "Type the amount to see the split"
                    else buildString {
                        if (toSpend > 0) {
                            append("${formatMoney(toSpend, cur)} to spend")
                            safe?.let { append(", about +${formatMoney(toSpend / it.daysLeft, cur)} a day ${if (it.period.payday) "until payday" else "this month"}") }
                        }
                        if (toSave > 0) { if (isNotEmpty()) append(" · "); append("${formatMoney(toSave, cur)} ${if (toDebt) "off the debt" else "put aside"}") }
                    }
                },
                ends = "Spend" to "Keep",
            )
            if (pct > 0) {
                Spacer(Modifier.height(12.dp))
                val goalList = remember { Goals.get(context) }.active().filter { it.kind == GoalKind.Money && it.from?.startsWith("debt:") != true }
                val options = openDebts.map { "debt:${it.id}" to "Pay off ${it.name}" } + goalList.map { it.id to it.title } + (null to "Just savings")
                OnePill(options.map { it.second }, options.firstOrNull { it.first == target }?.second ?: "Just savings") { l ->
                    picked = true; target = options.firstOrNull { it.second == l }?.first
                }
                if (dearest != null) {
                    Spacer(Modifier.height(8.dp))
                    Small("${dearest.name} charges about ${"%.1f".format(java.util.Locale.getDefault(), dearest.apr)}% a year, usually more than savings earn, so paying it down often saves more. Your choice.", 4)
                }
            }
        }
        AccentButton("Save", {
            if (amount <= 0) return@AccentButton
            val txId = Money.newId()
            val t = target.takeIf { toSave > 0 }
            if (t != null && t.startsWith("debt:")) {
                val debtId = t.removePrefix("debt:")
                val d = money.debts().firstOrNull { it.id == debtId }
                val part = minOf(toSave, d?.left ?: toSave)
                money.add(Tx(txId, today, TxType.In, amount, note = note.trim().ifEmpty { null }, debt = debtId, toGoal = part))
                money.logDebt(debtId, com.l1tjais.stratas.money.DebtEntry(today, com.l1tjais.stratas.money.DebtEntryKind.Extra, part, fromIn = true, tx = txId), goals)
            } else {
                money.add(Tx(txId, today, TxType.In, amount, note = note.trim().ifEmpty { null }, goal = t, toGoal = toSave))
                if (t != null) { Money.addToGoal(goals, t, toSave, today); money.saveGoal = t }
            }
            Toast.makeText(context, "Added", Toast.LENGTH_SHORT).show()
            onClose()
        }, Modifier.fillMaxWidth())
    }
}

// ---------- Put aside ----------

@Composable
private fun SaveSheet(onClose: () -> Unit) {
    val env = LocalEnv.current
    val context = LocalContext.current
    val money = remember { Money.get(context) }
    val goals = remember { Goals.get(context) }
    val a = env.answers
    val cur = a[Q.CURRENCY] ?: ""
    val today = env.days.today()
    val planned = a.float(Q.SAVE_GOAL) ?: (200f * currencyScale(cur))
    val (top, step) = moneyRange(cur, 3000f, planned * 2)
    var v by remember { mutableFloatStateOf(planned) }
    var goal by remember { mutableStateOf<String?>(null) }
    val dg = defaultGoal(money)
    LaunchedEffect(dg) { if (goal == null) goal = dg }
    MoneySheetFrame(onClose, "Put aside") {
        Small("From your pay, into savings. More than your plan leaves a little less to spend until payday.", 3)
        StratasCard {
            ValueSlider(v, planned, 0f..top, step, { formatMoney(it.toDouble(), cur) }, { v = it })
            Spacer(Modifier.height(12.dp))
            GoalPicker(goal) { goal = it }
        }
        AccentButton("Save", {
            if (v <= 0f) return@AccentButton
            val g = goal
            money.add(Tx(Money.newId(), today, TxType.Save, v.toDouble(), goal = g))
            if (g != null) { Money.addToGoal(goals, g, v.toDouble(), today); money.saveGoal = g }
            Toast.makeText(context, "Put aside. Nice.", Toast.LENGTH_SHORT).show()
            onClose()
        }, Modifier.fillMaxWidth())
    }
}

// ---------- Your money plan ----------

@Composable
private fun PlanSheet(onClose: () -> Unit) {
    val env = LocalEnv.current
    val context = LocalContext.current
    val money = remember { Money.get(context) }
    val board = remember { Board.get(context) }
    val a = env.answers
    val c = Stratas.colors
    val cur = a[Q.CURRENCY] ?: ""
    var bill by remember { mutableStateOf<String?>(null) }
    var billOpen by remember { mutableStateOf(false) }
    var debt by remember { mutableStateOf<String?>(null) }
    var debtOpen by remember { mutableStateOf(false) }
    MoneySheetFrame(onClose, "Your money plan") {
        Small("Change anything, any time. Today's number follows at once.", 2)
        PlanQuestions(a)
        Question("Bills and subscriptions", "They repeat by themselves. Their money is set aside before what's safe to spend.") {
            money.bills().sortedBy { it.nextDue(env.days.today()) }.forEach { b ->
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).clickable { bill = b.id; billOpen = true }.padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(b.name, style = MaterialTheme.typography.titleSmall, color = c.text)
                        Text(billWhen(b), style = MaterialTheme.typography.bodySmall, color = c.subtext)
                    }
                    Text(formatMoney(b.amount, cur, cents = true), style = MaterialTheme.typography.titleSmall, color = c.text)
                }
            }
            Spacer(Modifier.height(6.dp))
            SoftButton("Add a bill", { bill = null; billOpen = true })
        }
        DebtList(money, cur) { debt = it; debtOpen = true }
        Question("Spending categories", "Tap the cross to remove one.") {
            val cats = money.categories()
            androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                cats.forEach { cat ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        com.l1tjais.stratas.ui.setup.Pill(cat, false) {}
                        if (cats.size > 1) Icon(
                            Icons.Outlined.Close, "Remove $cat", tint = c.subtext,
                            modifier = Modifier.clip(RoundedCornerShape(50)).clickable { money.setCategories(cats - cat) }.padding(4.dp).size(16.dp),
                        )
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            var new by remember { mutableStateOf("") }
            var key by remember { mutableStateOf(0) }
            Row(verticalAlignment = Alignment.CenterVertically) {
                androidx.compose.foundation.layout.Box(Modifier.weight(1f)) { androidx.compose.runtime.key(key) { TextAnswer(null, { new = it }, "Add a category") } }
                if (new.isNotBlank()) {
                    Spacer(Modifier.size(8.dp))
                    SoftButton("Add", { val t = new.trim(); if (t !in cats) money.setCategories(cats + t); new = ""; key++ })
                }
            }
        }
        Question("Show on the Money page", "The number on top always stays.") {
            Pills(MoneyPart.entries.map { it.label }, { l -> !board.moneyHidden(MoneyPart.entries.first { it.label == l }) }) { l ->
                val p = MoneyPart.entries.first { it.label == l }.name
                val now = board.list(MONEY_HIDDEN)
                board.setList(MONEY_HIDDEN, if (p in now) now - p else now + p)
            }
        }
        AccentButton("Done", onClose, Modifier.fillMaxWidth())
    }
    if (billOpen) BillDialog(bill) { billOpen = false }
    if (debtOpen) DebtEditor(debt) { debtOpen = false }
}

private fun billWhen(b: Bill) = when (b.every) {
    Every.Month -> "Every month on the ${ordinal(b.day)}"
    Every.Year -> "Every year on ${Month.of(b.month).getDisplayName(TextStyle.FULL, Locale.getDefault())} ${b.day}"
}

// ---------- A bill ----------

@Composable
private fun BillDialog(id: String?, onDone: () -> Unit) {
    val env = LocalEnv.current
    val context = LocalContext.current
    val money = remember { Money.get(context) }
    val c = Stratas.colors
    val cur = env.answers[Q.CURRENCY] ?: ""
    val old = money.bills().firstOrNull { it.id == id }
    var name by remember { mutableStateOf(old?.name ?: "") }
    var amountText by remember { mutableStateOf(old?.amount?.let { formatMoney(it, "", cents = true) } ?: "") }
    var every by remember { mutableStateOf(old?.every ?: Every.Month) }
    var day by remember { mutableFloatStateOf((old?.day ?: env.days.today().dayOfMonth).toFloat()) }
    var month by remember { mutableFloatStateOf((old?.month ?: env.days.today().monthValue).toFloat()) }
    val amount = parseAmount(amountText)
    AlertDialog(
        onDismissRequest = onDone,
        containerColor = c.card,
        title = { Text(if (old == null) "A bill" else old.name, style = MaterialTheme.typography.titleLarge, color = c.text) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                TextAnswer(old?.name, { name = it }, "Like: rent, phone, Netflix")
                AmountField(amountText, { amountText = it }, cur, autofocus = false, big = false)
                OnePill(Every.entries.map { it.label }, every.label) { l -> Every.entries.firstOrNull { it.label == l }?.let { every = it } }
                if (every == Every.Year) ValueSlider(month, month, 1f..12f, 1f, { Month.of(it.toInt()).getDisplayName(TextStyle.FULL, Locale.getDefault()) }, { month = it })
                ValueSlider(day, day, 1f..31f, 1f, { "On the ${ordinal(it.toInt())}" }, { day = it },
                    detail = { if (it >= 29f) "In shorter months, on the last day" else "" })
                if (old != null) TextButton({ money.removeBill(old.id); onDone() }) { Text("Remove this bill", color = c.error) }
            }
        },
        confirmButton = {
            AccentButton("Save", {
                if (name.isBlank() || amount == null || amount <= 0) return@AccentButton
                money.saveBill(Bill(old?.id ?: Money.newId(), name.trim(), amount, every, day.toInt(), month.toInt()))
                onDone()
            })
        },
        dismissButton = { TextButton(onDone) { Text("Cancel", color = c.subtext) } },
    )
}

// ---------- One spend or money in ----------

@Composable
private fun TxDialog(id: String, onDone: () -> Unit) {
    val env = LocalEnv.current
    val context = LocalContext.current
    val money = remember { Money.get(context) }
    val goals = remember { Goals.get(context) }
    val c = Stratas.colors
    val cur = env.answers[Q.CURRENCY] ?: ""
    val t = money.txs().firstOrNull { it.id == id } ?: run { LaunchedEffect(Unit) { onDone() }; return }
    AlertDialog(
        onDismissRequest = onDone,
        containerColor = c.card,
        title = { Text(formatMoney(t.amount, cur, cents = true), style = MaterialTheme.typography.headlineSmall, color = c.text) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(txTitle(t) + " · " + dayText(t.day), style = MaterialTheme.typography.bodyMedium, color = c.subtext)
                if (t.type == TxType.In && t.toGoal > 0) Small("${formatMoney(t.toGoal, cur)} of it ${if (t.debt != null) "went to a debt" else "was put aside"}.", 2)
                if (t.type == TxType.Spend) {
                    SectionLabel("Category")
                    Pills(money.categories(), { it == t.category }) { cat -> money.replace(t.copy(category = cat)) }
                }
                if ((t.goal != null || t.debt != null) && t.saved > 0) Small("Removing it also takes it back out of the ${if (t.debt != null) "debt" else "goal"}.", 2)
            }
        },
        confirmButton = { TextButton({ money.remove(t.id, goals); onDone() }) { Text("Remove", color = c.error) } },
        dismissButton = { TextButton(onDone) { Text("Close", color = c.subtext) } },
    )
}
