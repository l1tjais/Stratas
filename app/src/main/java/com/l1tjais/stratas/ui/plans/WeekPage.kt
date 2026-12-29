package com.l1tjais.stratas.ui.plans

import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Repeat
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.l1tjais.stratas.data.Board
import com.l1tjais.stratas.data.firstDay
import com.l1tjais.stratas.data.habitLog
import com.l1tjais.stratas.habits.Status
import com.l1tjais.stratas.habits.status
import com.l1tjais.stratas.habits.weekOf
import com.l1tjais.stratas.plans.CalEvent
import com.l1tjais.stratas.plans.isFull
import com.l1tjais.stratas.ui.SkyPhase
import com.l1tjais.stratas.ui.Stratas
import com.l1tjais.stratas.ui.StratasCard
import com.l1tjais.stratas.ui.home.LocalEnv
import com.l1tjais.stratas.ui.home.MiniPill
import com.l1tjais.stratas.ui.home.SkyPage
import com.l1tjais.stratas.ui.home.Small
import com.l1tjais.stratas.ui.home.Tint
import com.l1tjais.stratas.ui.habits.rememberHabits
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale

/**
 * Your week on one calm page: how full each day is at a glance, then each day with its plans,
 * plans together, calendar events, birthdays, bills and habits. Planning a week takes a minute:
 * a plus on each day.
 */
@Composable
fun WeekPage(board: Board, phase: SkyPhase) {
    val env = LocalEnv.current
    val c = Stratas.colors
    val plans = rememberPlans()
    @Suppress("UNUSED_EXPRESSION") env.minute
    var offset by rememberSaveable { mutableIntStateOf(0) }
    val today = env.days.today()
    val week = weekOf(today.plusWeeks(offset.toLong()), board.firstDay())
    val events = rememberEvents(week.first(), week.last())
    val loads = week.associateWith { d -> weekItems(env, plans, d, events).count { it.counts } }
    SkyPage(board, phase, "${dayDate(week.first())} – ${dayDate(week.last())}".uppercase(Locale.getDefault()), "Your week") {
        StratasCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton({ offset-- }) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, "Week before", tint = c.text) }
                Text(
                    when (offset) { 0 -> "This week"; 1 -> "Next week"; -1 -> "Last week"; else -> if (offset > 0) "In $offset weeks" else "${-offset} weeks ago" },
                    style = MaterialTheme.typography.titleMedium, color = c.text, textAlign = TextAlign.Center, modifier = Modifier.weight(1f),
                )
                IconButton({ offset++ }) { Icon(Icons.AutoMirrored.Outlined.ArrowForward, "Week after", tint = c.text) }
            }
            Spacer(Modifier.height(8.dp))
            WeekBars(week, today) { d -> (loads[d] ?: 0) to env.workDay(d) }
            Spacer(Modifier.height(10.dp))
            val ahead = week.filter { !it.isBefore(today) }
            val full = ahead.count { isFull(loads[it] ?: 0, board.fullAt, env.workDay(it)) }
            val total = week.sumOf { plans.on(it).size }
            Small(
                listOf(
                    if (total == 0) "Nothing planned yet" else "$total ${if (total == 1) "plan" else "plans"}",
                    when { ahead.isEmpty() -> null; full == 0 -> "no full days ahead"; full == 1 -> "1 full day ahead"; else -> "$full full days ahead" },
                ).filterNotNull().joinToString(", ") + ". Taller means busier; rose means full.", 3,
            )
            if (offset != 0) {
                Spacer(Modifier.height(6.dp))
                MiniPill("Back to this week", { offset = 0 }, filled = false)
            }
        }
        if (offset == 0) FromBefore(3)
        week.forEach { day -> androidx.compose.runtime.key(day) { DayCard(day, today, events, loads[day] ?: 0) } }
        if (!board.calendarOn) StratasCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.CalendarMonth, null, tint = Tint.Sky.color)
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text("Your phone's calendar too?", style = MaterialTheme.typography.titleSmall, color = c.text)
                    Small("Shifts and appointments from it can show here. Only read, never changed.", 3)
                }
            }
            Spacer(Modifier.height(10.dp))
            MiniPill("Show it", { env.openPlans(PlanSheet.Settings) }, filled = false)
        }
    }
}

@Composable
private fun DayCard(day: LocalDate, today: LocalDate, events: List<CalEvent>, load: Int) {
    val env = LocalEnv.current
    val c = Stratas.colors
    val plans = rememberPlans()
    val habits = rememberHabits()
    val past = day.isBefore(today)
    val work = env.workDay(day)
    val full = isFull(load, env.board.fullAt, work)
    val items = weekItems(env, plans, day, events)
    StratasCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(dayName(day, today), style = MaterialTheme.typography.titleMedium, color = c.text.copy(alpha = if (past) 0.6f else 1f))
                Text(
                    listOfNotNull(dayDate(day), if (work) "work ${env.answers[com.l1tjais.stratas.data.Q.WORK_START] ?: ""}–${env.answers[com.l1tjais.stratas.data.Q.WORK_END] ?: ""}" else null).joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall, color = c.subtext,
                )
            }
            if (full && !past) Tag("Full day", Tint.Rose)
            else if (day == today) Tag("Today", Tint.Gold)
        }
        if (items.isNotEmpty()) {
            Spacer(Modifier.height(6.dp))
            items.forEach { ItemRow(it, compact = true) }
        }
        // Habits due that day: done ones filled, the rest as rings.
        val log = env.days.habitLog()
        val due = habits.active().mapNotNull { h ->
            val s = h.status(day, today, log)
            val show = when (s) {
                Status.Done, Status.Extra, Status.Open, Status.Missed, Status.Off -> true
                Status.Future -> h.liveOn(day) && h.scheduleOn(day).let { sc -> !sc.weekly && day.dayOfWeek in sc.days }
                else -> false
            }
            if (show) h to s else null
        }
        if (due.isNotEmpty()) {
            Spacer(Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.Repeat, null, tint = Tint.Coral.color, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    due.joinToString(", ") { it.first.name }, style = MaterialTheme.typography.bodySmall, color = c.subtext,
                    maxLines = 2, modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                    due.take(6).forEach { (_, s) ->
                        val on = s == Status.Done || s == Status.Extra
                        Box(Modifier.size(8.dp).clip(CircleShape).background(if (on) Tint.Coral.color else c.chip))
                    }
                }
            }
        }
        if (!past) {
            Spacer(Modifier.height(10.dp))
            MiniPill("+ Plan", { env.openPlans(PlanSheet.Add(day)) }, filled = false)
        } else if (items.isEmpty() && due.isEmpty()) Small("A quiet day.", 1)
    }
}

@Composable
private fun Tag(text: String, tint: Tint) {
    Text(
        text, style = MaterialTheme.typography.labelMedium, color = tint.color,
        modifier = Modifier.clip(RoundedCornerShape(50)).background(tint.color.copy(alpha = 0.16f)).padding(horizontal = 10.dp, vertical = 4.dp),
    )
}

/** The Week card on Today: the week in seven columns. */
@Composable
fun WeekCardBody() {
    val env = LocalEnv.current
    val plans = rememberPlans()
    val today = env.days.today()
    val week = weekOf(today, env.board.firstDay())
    val events = rememberEvents(week.first(), week.last())
    WeekBars(week, today) { d -> weekItems(env, plans, d, events).count { it.counts } to env.workDay(d) }
    Spacer(Modifier.height(8.dp))
    val next = week.firstOrNull { !it.isBefore(today) && isFull(weekItems(env, plans, it, events).count { i -> i.counts }, env.board.fullAt, env.workDay(it)) }
    Small(next?.let { "${dayName(it, today)} looks full." } ?: "No full days ahead this week.", 2)
}
