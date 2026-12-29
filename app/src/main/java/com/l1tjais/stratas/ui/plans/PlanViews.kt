package com.l1tjais.stratas.ui.plans

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.Cake
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Event
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.l1tjais.stratas.data.Board
import com.l1tjais.stratas.data.Plans
import com.l1tjais.stratas.data.Q
import com.l1tjais.stratas.plans.CalEvent
import com.l1tjais.stratas.plans.Occurrence
import com.l1tjais.stratas.plans.PhoneCalendar
import com.l1tjais.stratas.ui.Stratas
import com.l1tjais.stratas.ui.home.Env
import com.l1tjais.stratas.ui.home.LocalEnv
import com.l1tjais.stratas.ui.home.Tint
import com.l1tjais.stratas.ui.setup.Area
import com.l1tjais.stratas.ui.setup.Pill
import com.l1tjais.stratas.ui.setup.hasArea
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

@Composable
fun rememberPlans(): Plans {
    val context = LocalContext.current
    return remember { Plans.get(context) }
}

/** How many things make a day feel full, to you. */
val Board.fullAt get() = this["full_at"]?.toIntOrNull()?.coerceIn(2, 10) ?: 4

/** Whether you chose to see your phone's calendar in Stratas (and still allow it). */
val Board.calendarOn get() = this["cal_on"] == "yes"

/** Parts of the Plans page you can hide. Today's plans always stay. */
enum class PlanPart(val label: String) { Week("This week"), Coming("Coming up"), Big("Bigger plans"), Repeats("Repeats") }

fun Board.plansHidden(p: PlanPart) = p.name in list("plans_hidden")
fun Board.setPlansHidden(p: PlanPart, hidden: Boolean) {
    val now = list("plans_hidden")
    setList("plans_hidden", if (hidden) (now + p.name).distinct() else now - p.name)
}

/** Whether [day] is one of your work days. */
fun Env.workDay(day: LocalDate): Boolean {
    val short = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")[day.dayOfWeek.value - 1]
    return short in answers.list(Q.WORK_DAYS) && answers[Q.WORK_START] != null
}

/** Something on a day in the week view. [counts] means it takes up time, so it fills the day. */
class WeekItem(
    val key: String,
    val time: String?,
    val label: String,
    val icon: ImageVector,
    val tint: Tint,
    val done: Boolean?,
    val counts: Boolean,
    val toggle: (() -> Unit)? = null,
    val open: (() -> Unit)? = null,
    val faint: Boolean = false,
)

/**
 * Everything on [day] that isn't a habit: your plans, plans together, events from your phone's
 * calendar (if you turned that on), birthdays and dates, payday and bills. Each thing once.
 */
fun weekItems(env: Env, plans: Plans, day: LocalDate, events: List<CalEvent>): List<WeekItem> = buildList {
    plans.on(day).forEach { o ->
        add(WeekItem("plan:${o.key}", o.time, o.text + (if (o.plan.steps.isNotEmpty()) " · ${o.plan.stepsDone}/${o.plan.steps.size}" else ""), Icons.Outlined.Event, Tint.Lavender, o.done, true,
            toggle = { plans.setDone(o, !o.done) }, open = { env.openPlans(PlanSheet.Show(o.plan.id, o.original)) }))
    }
    com.l1tjais.stratas.data.Circle.current?.let { circle ->
        val people = circle.all()
        circle.plans().filter { it.day == day }.forEach { t ->
            val who = t.people.mapNotNull { id -> people.firstOrNull { it.id == id }?.name }
            add(WeekItem("together:${t.id}", t.time?.toString()?.take(5), t.text + (if (who.isNotEmpty()) " with " + com.l1tjais.stratas.people.names(who) else ""),
                Icons.Outlined.FavoriteBorder, Tint.Rose, t.done, true, toggle = { circle.setPlanDone(t.id, !t.done) }))
        }
        com.l1tjais.stratas.people.eventsOn(people, emptyList(), day).forEach { e ->
            add(WeekItem("ev:${e.key}", null, e.title, if (e.kind == com.l1tjais.stratas.people.EventKind.Birthday) Icons.Outlined.Cake else Icons.Outlined.FavoriteBorder, Tint.Rose, null, false))
        }
    }
    events.filter { it.day == day }.forEach { e ->
        add(WeekItem("cal:${e.title}:${e.time}", e.time?.toString()?.take(5), e.title + (e.end?.let { " to ${it.toString().take(5)}" } ?: ""), Icons.Outlined.Event, Tint.Sky, null, true, faint = true))
    }
    val money = env.money
    if (money != null && env.answers.hasArea(Area.Money)) {
        val plan = money.plan(env.answers)
        if (plan.hasPayday && com.l1tjais.stratas.money.period(plan, day).start == day) add(WeekItem("pay:$day", null, "Payday", Icons.Outlined.AccountBalanceWallet, Tint.Gold, null, false))
        com.l1tjais.stratas.ui.money.dueSoon(money, day, 1).filter { it.third == day }.forEach { (name, _, _) ->
            add(WeekItem("bill:$name:$day", null, "$name due", Icons.Outlined.ReceiptLong, Tint.Coral, null, false))
        }
    }
}.sortedWith(compareBy({ it.time == null }, { it.time ?: "" }))

/** Events from your phone's calendar for these days, read in the background. Empty when it's off. */
@Composable
fun rememberEvents(from: LocalDate, to: LocalDate): List<CalEvent> {
    val context = LocalContext.current
    val env = LocalEnv.current
    val on = env.board.calendarOn
    val list by androidx.compose.runtime.produceState(emptyList<CalEvent>(), from, to, on, env.minute) {
        value = if (on) kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { PhoneCalendar.events(context, from, to) } else emptyList()
    }
    return list
}

/** One thing on a day: tick it if it can be ticked, open it for more. */
@Composable
fun ItemRow(item: WeekItem, compact: Boolean = false) {
    val c = Stratas.colors
    val done = item.done == true
    val alpha = if (done || item.faint) 0.6f else 1f
    val bg by animateColorAsState(if (done) c.chip.copy(alpha = 0.35f) else c.chip, tween(250), label = "item")
    val tickable = item.toggle != null
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(if (tickable && !compact) bg else Color.Transparent)
            .then(if (item.open != null) Modifier.clickable(onClick = item.open) else if (tickable) Modifier.clickable(onClick = item.toggle!!) else Modifier)
            .padding(horizontal = if (tickable && !compact) 10.dp else 2.dp, vertical = if (compact) 4.dp else 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val icon = when { !tickable -> item.icon; done -> Icons.Outlined.CheckCircle; else -> Icons.Outlined.RadioButtonUnchecked }
        Box(
            Modifier.size(30.dp).clip(CircleShape).then(if (tickable) Modifier.clickable(onClickLabel = if (done) "Not done" else "Done", onClick = item.toggle!!) else Modifier),
            contentAlignment = Alignment.Center,
        ) { Icon(icon, null, tint = item.tint.color.copy(alpha = if (tickable && !done) 0.9f else alpha), modifier = Modifier.size(if (tickable) 22.dp else 18.dp)) }
        Spacer(Modifier.width(8.dp))
        // Small rows (in cards and the week) keep the time under the words, so narrow cards have room.
        if (!compact) item.time?.let {
            Text(it, style = MaterialTheme.typography.bodySmall, color = c.subtext.copy(alpha = alpha), modifier = Modifier.width(44.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(
                item.label, style = if (compact) MaterialTheme.typography.bodyMedium else MaterialTheme.typography.bodyLarge, color = c.text.copy(alpha = alpha),
                textDecoration = if (done) TextDecoration.LineThrough else null, maxLines = 2, overflow = TextOverflow.Ellipsis,
            )
            if (compact) item.time?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = c.subtext.copy(alpha = alpha)) }
        }
        if (item.open != null && !compact) Icon(Icons.Outlined.ChevronRight, null, tint = c.subtext.copy(alpha = 0.7f), modifier = Modifier.size(18.dp))
    }
}

/** A plan as a row: tick it, see its time and steps, tap for more. */
@Composable
fun PlanRow(o: Occurrence, compact: Boolean = false) {
    val env = LocalEnv.current
    val plans = rememberPlans()
    ItemRow(
        WeekItem(o.key, o.time, o.text + (if (o.plan.steps.isNotEmpty()) " · ${o.plan.stepsDone}/${o.plan.steps.size}" else ""), Icons.Outlined.Event, Tint.Lavender, o.done, true,
            toggle = { plans.setDone(o, !o.done) }, open = { env.openPlans(PlanSheet.Show(o.plan.id, o.original)) }),
        compact,
    )
}

fun dayName(day: LocalDate, today: LocalDate): String = when (day) {
    today -> "Today"
    today.plusDays(1) -> "Tomorrow"
    else -> day.dayOfWeek.getDisplayName(TextStyle.FULL, Locale.getDefault())
}

fun dayDate(day: LocalDate): String = day.format(DateTimeFormatter.ofPattern("d MMM", Locale.getDefault()))

/** Quick choice of a day: today, tomorrow, the rest of the next week, or any date. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DayChooser(value: LocalDate, today: LocalDate, onPick: (LocalDate) -> Unit) {
    val c = Stratas.colors
    var picking by remember { mutableStateOf(false) }
    val near = (0L..7L).map { today.plusDays(it) }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        near.forEach { d ->
            val label = when (d) {
                today -> "Today"
                today.plusDays(1) -> "Tomorrow"
                else -> d.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.getDefault()) + " " + d.dayOfMonth
            }
            Pill(label, d == value) { onPick(d) }
        }
        Pill(if (value !in near) dayDate(value) else "Another day", value !in near) { picking = true }
    }
    if (picking) PickDateDialog(value) { d -> d?.let(onPick); picking = false }
}

/** The phone's own calendar picker, for a date further out. */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun PickDateDialog(initial: LocalDate, onDone: (LocalDate?) -> Unit) {
    val c = Stratas.colors
    val state = androidx.compose.material3.rememberDatePickerState(
        initialSelectedDateMillis = initial.atStartOfDay(java.time.ZoneOffset.UTC).toInstant().toEpochMilli(),
    )
    androidx.compose.material3.DatePickerDialog(
        onDismissRequest = { onDone(null) },
        confirmButton = {
            com.l1tjais.stratas.ui.AccentButton("Pick", {
                onDone(state.selectedDateMillis?.let { java.time.Instant.ofEpochMilli(it).atZone(java.time.ZoneOffset.UTC).toLocalDate() })
            })
        },
        dismissButton = { androidx.compose.material3.TextButton({ onDone(null) }) { Text("Cancel", color = c.subtext) } },
    ) { androidx.compose.material3.DatePicker(state) }
}
