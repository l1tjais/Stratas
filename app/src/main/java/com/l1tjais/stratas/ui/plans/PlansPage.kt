package com.l1tjais.stratas.ui.plans

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarViewWeek
import androidx.compose.material.icons.outlined.ChecklistRtl
import androidx.compose.material.icons.outlined.EventNote
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Repeat
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.Upcoming
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.l1tjais.stratas.data.Board
import com.l1tjais.stratas.data.Habits
import com.l1tjais.stratas.data.firstDay
import com.l1tjais.stratas.habits.weekOf
import com.l1tjais.stratas.plans.Plan
import com.l1tjais.stratas.plans.isFull
import com.l1tjais.stratas.ui.AccentButton
import com.l1tjais.stratas.ui.SectionLabel
import com.l1tjais.stratas.ui.SkyPhase
import com.l1tjais.stratas.ui.SoftButton
import com.l1tjais.stratas.ui.Stratas
import com.l1tjais.stratas.ui.StratasCard
import com.l1tjais.stratas.ui.home.Bar
import com.l1tjais.stratas.ui.home.LocalEnv
import com.l1tjais.stratas.ui.home.MiniPill
import com.l1tjais.stratas.ui.home.SkyPage
import com.l1tjais.stratas.ui.home.Small
import com.l1tjais.stratas.ui.home.Tab
import com.l1tjais.stratas.ui.home.Tint
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale

/**
 * Plans: anything from before that's still waiting (no guilt), today's plans, the week at a
 * glance, what's coming up, bigger plans with steps, and what repeats.
 */
@Composable
fun PlansPage(board: Board, phase: SkyPhase) {
    val env = LocalEnv.current
    val plans = rememberPlans()
    @Suppress("UNUSED_EXPRESSION") env.minute
    val today = env.days.today()
    val todays = plans.on(today)
    SkyPage(
        board, phase, if (todays.isEmpty()) "NOTHING PLANNED TODAY" else "${todays.count { it.done }} OF ${todays.size} DONE TODAY", "Plans",
        action = { tint -> IconButton({ env.openPlans(PlanSheet.Settings) }) { Icon(Icons.Outlined.Tune, "Plan settings", tint = tint) } },
    ) {
        FromBefore()
        TodayPlans()
        if (!board.plansHidden(PlanPart.Week)) WeekGlance()
        if (!board.plansHidden(PlanPart.Coming)) ComingUp()
        if (!board.plansHidden(PlanPart.Big)) BiggerPlans()
        if (!board.plansHidden(PlanPart.Repeats)) Repeats()
        Text(
            "Plans stay on this phone. Anything that doesn't happen waits for you under \"From before\", to move or let go.",
            style = MaterialTheme.typography.bodySmall, color = Stratas.colors.subtext, textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().padding(top = 4.dp, start = 8.dp, end = 8.dp),
        )
    }
}

/** Plans from earlier days that didn't happen: bring them to today, pick a day, or let them go. */
@Composable
fun FromBefore(limit: Int = 4) {
    val env = LocalEnv.current
    val c = Stratas.colors
    val plans = rememberPlans()
    val today = env.days.today()
    val waiting = plans.fromBefore(today)
    if (waiting.isEmpty()) return
    var picking by remember { mutableStateOf<Plan?>(null) }
    StratasCard {
        SectionLabel("From before", Icons.Outlined.History, Tint.Lavender.color)
        Spacer(Modifier.height(4.dp))
        Small(if (waiting.size == 1) "Still want to do this?" else "Still want to do these? Bring them along, or let them go. Both are fine.", 3)
        waiting.take(limit).forEach { p ->
            Column(Modifier.fillMaxWidth().padding(top = 12.dp)) {
                Text(p.text, style = MaterialTheme.typography.titleSmall, color = c.text, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text("Planned for ${com.l1tjais.stratas.plans.whenWords(p.date, today)}", style = MaterialTheme.typography.bodySmall, color = c.subtext)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MiniPill("Today", { plans.bringBack(p, today) })
                    MiniPill("Another day", { picking = p }, filled = false)
                    MiniPill("Let it go", { plans.letGo(p) }, filled = false)
                }
            }
        }
        if (waiting.size > limit) {
            Spacer(Modifier.height(10.dp))
            Small("And ${waiting.size - limit} more.", 1)
        }
    }
    picking?.let { p ->
        PickDateDialog(today.plusDays(1)) { d -> if (d != null) plans.bringBack(p, d); picking = null }
    }
}

@Composable
private fun TodayPlans() {
    val env = LocalEnv.current
    val plans = rememberPlans()
    val today = env.days.today()
    val list = plans.on(today)
    val events = rememberEvents(today, today)
    val items = weekItems(env, plans, today, events).filter { !it.key.startsWith("plan:") }
    StratasCard {
        SectionLabel("Today", Icons.Outlined.EventNote, Tint.Lavender.color)
        Spacer(Modifier.height(8.dp))
        if (list.isEmpty() && items.isEmpty()) Small("Nothing planned. Add one or two things, and leave room to breathe.", 3)
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            list.forEach { o -> androidx.compose.runtime.key(o.key) { PlanRow(o) } }
            items.forEach { ItemRow(it, compact = true) }
        }
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            AccentButton("Add a plan", { env.openPlans(PlanSheet.Add(today)) })
            SoftButton("Your week", { env.openTab(Tab.Week) })
        }
    }
}

/** This week in one row: how full each day is, with full days marked. Tap for the whole week. */
@Composable
fun WeekGlance() {
    val env = LocalEnv.current
    val c = Stratas.colors
    val plans = rememberPlans()
    val today = env.days.today()
    val week = weekOf(today, env.board.firstDay())
    val events = rememberEvents(week.first(), week.last())
    val fullAt = env.board.fullAt
    StratasCard(Modifier.clickable { env.openTab(Tab.Week) }) {
        SectionLabel("This week", Icons.Outlined.CalendarViewWeek, Tint.Lavender.color)
        Spacer(Modifier.height(12.dp))
        WeekBars(week, today) { day -> weekItems(env, plans, day, events).count { it.counts } to env.workDay(day) }
        Spacer(Modifier.height(10.dp))
        val full = week.filter { !it.isBefore(today) }.filter { d -> isFull(weekItems(env, plans, d, events).count { it.counts }, fullAt, env.workDay(d)) }
        Small(
            when {
                full.isEmpty() -> "No full days ahead this week. Tap to plan it."
                full.size == 1 -> "${dayName(full[0], today)} looks full. Tap to see your week."
                else -> "${full.size} full days ahead. Tap to see your week."
            }, 2,
        )
    }
}

/**
 * The week as seven soft columns: taller means more on that day, and a full day turns rose.
 * [load] gives each day's count of things and whether it's a work day.
 */
@Composable
fun WeekBars(week: List<LocalDate>, today: LocalDate, onDay: ((LocalDate) -> Unit)? = null, load: (LocalDate) -> Pair<Int, Boolean>) {
    val env = LocalEnv.current
    val c = Stratas.colors
    val fullAt = env.board.fullAt
    val habits = Habits.current
    Row(Modifier.fillMaxWidth().height(112.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        week.forEach { day ->
            val (n, work) = load(day)
            val full = isFull(n, fullAt, work)
            val past = day.isBefore(today)
            val color = (if (full) Tint.Rose else Tint.Lavender).color.copy(alpha = if (past) 0.45f else 1f)
            Column(
                Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(14.dp))
                    .background(if (day == today) c.chip else androidx.compose.ui.graphics.Color.Transparent)
                    .then(if (onDay != null) Modifier.clickable { onDay(day) } else Modifier)
                    .padding(vertical = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(day.dayOfWeek.getDisplayName(TextStyle.NARROW, Locale.getDefault()), style = MaterialTheme.typography.labelSmall, color = if (day == today) c.accent else c.subtext)
                Text("${day.dayOfMonth}", style = MaterialTheme.typography.labelMedium, color = if (day == today) c.accent else c.text)
                Box(Modifier.weight(1f).width(14.dp).padding(vertical = 4.dp), contentAlignment = Alignment.BottomCenter) {
                    val f = (n.toFloat() / (fullAt + 1)).coerceIn(0f, 1f)
                    Box(Modifier.fillMaxWidth().fillMaxHeight().clip(RoundedCornerShape(7.dp)).background(c.chip.copy(alpha = 0.7f)))
                    if (n > 0) Box(Modifier.fillMaxWidth().fillMaxHeight(maxOf(f, 0.12f)).clip(RoundedCornerShape(7.dp)).background(color))
                    if (work) Box(Modifier.align(Alignment.TopCenter).size(6.dp).clip(CircleShape).background(Tint.Sky.color))
                }
                // Habits due that day, as one small dot each (up to four).
                val due = habits?.let { h -> h.active().count { it.liveOn(day) && it.scheduleOn(day).let { s -> !s.weekly && day.dayOfWeek in s.days } } } ?: 0
                Row(horizontalArrangement = Arrangement.spacedBy(2.dp), modifier = Modifier.height(6.dp)) {
                    repeat(due.coerceAtMost(4)) { Box(Modifier.size(4.dp).clip(CircleShape).background(Tint.Coral.color.copy(alpha = 0.8f))) }
                }
            }
        }
    }
}

@Composable
private fun ComingUp() {
    val env = LocalEnv.current
    val c = Stratas.colors
    val plans = rememberPlans()
    val today = env.days.today()
    val ahead = (1L..21L).map { today.plusDays(it) }.flatMap { d -> plans.on(d).filter { !it.plan.repeats }.map { d to it } }.take(8)
    if (ahead.isEmpty()) return
    StratasCard {
        SectionLabel("Coming up", Icons.Outlined.Upcoming, Tint.Lavender.color)
        Spacer(Modifier.height(6.dp))
        var last: LocalDate? = null
        ahead.forEach { (d, o) ->
            if (d != last) {
                Text(dayName(d, today) + ", " + dayDate(d), style = MaterialTheme.typography.labelMedium, color = c.subtext, modifier = Modifier.padding(top = 8.dp, bottom = 2.dp))
                last = d
            }
            PlanRow(o, compact = true)
        }
    }
}

@Composable
private fun BiggerPlans() {
    val env = LocalEnv.current
    val c = Stratas.colors
    val plans = rememberPlans()
    val big = plans.all().filter { it.steps.isNotEmpty() && it.done == null && !it.letGo && !it.repeats }
    if (big.isEmpty()) return
    StratasCard {
        SectionLabel("Bigger plans", Icons.Outlined.ChecklistRtl, Tint.Lavender.color)
        big.forEach { p ->
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).clickable { env.openPlans(PlanSheet.Show(p.id)) }.padding(vertical = 10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(p.text, style = MaterialTheme.typography.titleSmall, color = c.text, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text("${p.stepsDone} of ${p.steps.size}", style = MaterialTheme.typography.bodySmall, color = c.subtext)
                }
                Spacer(Modifier.height(6.dp))
                Bar(p.stepsDone.toFloat() / p.steps.size, Tint.Lavender.color)
                p.steps.firstOrNull { !it.done }?.let { Text("Next: ${it.text}", style = MaterialTheme.typography.bodySmall, color = c.subtext, modifier = Modifier.padding(top = 4.dp)) }
            }
        }
    }
}

@Composable
private fun Repeats() {
    val env = LocalEnv.current
    val c = Stratas.colors
    val plans = rememberPlans()
    val today = env.days.today()
    val list = plans.all().filter { it.repeats && (it.until == null || !it.until.isBefore(today)) }
    if (list.isEmpty()) return
    StratasCard {
        SectionLabel("Repeats", Icons.Outlined.Repeat, Tint.Lavender.color)
        list.forEach { p ->
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).clickable { env.openPlans(PlanSheet.Show(p.id)) }.padding(vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(p.text, style = MaterialTheme.typography.titleSmall, color = c.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(listOfNotNull(p.repeat.label, p.time).joinToString(" · "), style = MaterialTheme.typography.bodySmall, color = c.subtext)
                }
            }
        }
    }
}

/** The Plans card on Today: today's plans to tick, and a way to add one. */
@Composable
fun PlansCardBody(wide: Boolean) {
    val env = LocalEnv.current
    val plans = rememberPlans()
    val today = env.days.today()
    val list = plans.on(today)
    val waiting = plans.fromBefore(today).size
    if (list.isEmpty()) Small(if (waiting > 0) "Nothing planned today. $waiting from before still waiting." else "Nothing planned yet. One or two things is plenty.", 3)
    else {
        val shown = if (wide) list else list.take(3)
        shown.forEach { o -> androidx.compose.runtime.key(o.key) { PlanRow(o, compact = true) } }
        if (!wide && list.size > 3) Small("+${list.size - 3} more", 1)
        else if (waiting > 0 && wide) Small("$waiting from before still waiting.", 1)
    }
    Spacer(Modifier.height(12.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        MiniPill("+ Add", { env.openPlans(PlanSheet.Add(today)) }, filled = list.isEmpty())
        if (wide) MiniPill("Your week", { env.openTab(Tab.Week) }, filled = false)
    }
}
