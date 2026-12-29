package com.l1tjais.stratas.ui.habits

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
import androidx.compose.material.icons.outlined.CalendarViewWeek
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material.icons.outlined.List
import androidx.compose.material.icons.outlined.Repeat
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.l1tjais.stratas.data.Board
import com.l1tjais.stratas.data.Habits
import com.l1tjais.stratas.data.Q
import com.l1tjais.stratas.data.dayOff
import com.l1tjais.stratas.data.firstDay
import com.l1tjais.stratas.data.habitLog
import com.l1tjais.stratas.data.setDayOff
import com.l1tjais.stratas.habits.Habit
import com.l1tjais.stratas.habits.HabitIdea
import com.l1tjais.stratas.habits.HabitKind
import com.l1tjais.stratas.habits.Status
import com.l1tjais.stratas.habits.ideasFor
import com.l1tjais.stratas.habits.status
import com.l1tjais.stratas.habits.streak
import com.l1tjais.stratas.habits.weekOf
import com.l1tjais.stratas.habits.words
import com.l1tjais.stratas.ui.AccentButton
import com.l1tjais.stratas.ui.SectionLabel
import com.l1tjais.stratas.ui.SkyPhase
import com.l1tjais.stratas.ui.SoftButton
import com.l1tjais.stratas.ui.Stratas
import com.l1tjais.stratas.ui.StratasCard
import com.l1tjais.stratas.ui.home.LocalEnv
import com.l1tjais.stratas.ui.home.MiniPill
import com.l1tjais.stratas.ui.home.Ring
import com.l1tjais.stratas.ui.home.SkyPage
import com.l1tjais.stratas.ui.home.Small
import com.l1tjais.stratas.ui.home.Tint
import java.time.format.TextStyle
import java.util.Locale

/** Parts of the Habits page you can hide. Today's list and your habits always stay. */
enum class HabitPart(val label: String) { Week("This week"), Ideas("Ideas") }

fun Board.habitsHidden(p: HabitPart) = p.name in list("habits_hidden")
fun Board.setHabitsHidden(p: HabitPart, hidden: Boolean) {
    val now = list("habits_hidden")
    setList("habits_hidden", if (hidden) (now + p.name).distinct() else now - p.name)
}

/** Done and due today: habits ticked off, against the ones on today's list that aren't a day off. */
fun todayCount(list: List<Habit>, d: com.l1tjais.stratas.data.Days): Pair<Int, Int> {
    val today = d.today()
    val log = d.habitLog()
    val st = list.map { it.status(today, today, log) }
    return st.count { it == Status.Done || it == Status.Extra } to st.count { it != Status.Off }
}

/**
 * Habits: today's list on top, the week at a glance, every habit with its streak, and a few ideas
 * that start small. Ticking off takes one tap; nothing here is about guilt.
 */
@Composable
fun HabitsPage(board: Board, phase: SkyPhase) {
    val env = LocalEnv.current
    val habits = rememberHabits()
    @Suppress("UNUSED_EXPRESSION") env.minute
    val list = habits.active()
    val todays = habits.forDay()
    val (done, due) = todayCount(todays, env.days)
    SkyPage(
        board, phase, if (list.isEmpty()) null else if (due == 0) "NOTHING DUE TODAY" else "$done OF $due DONE TODAY", "Habits",
        action = { tint -> IconButton({ env.openHabits(HabitSheet.Settings) }) { Icon(Icons.Outlined.Tune, "Habit settings", tint = tint) } },
    ) {
        if (list.isEmpty()) EmptyHabits()
        else {
            TodayHabits(todays)
            if (!board.habitsHidden(HabitPart.Week)) WeekHabits(list)
            AllHabits(list)
            if (!board.habitsHidden(HabitPart.Ideas)) IdeasCard(false)
        }
        Text(
            "Miss a day and your streak waits for you. Miss two in a row, or two in a week, and it starts again. Days off never count as missed.",
            style = MaterialTheme.typography.bodySmall, color = Stratas.colors.subtext, textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().padding(top = 4.dp, start = 8.dp, end = 8.dp),
        )
    }
}

@Composable
private fun EmptyHabits() {
    val env = LocalEnv.current
    StratasCard {
        SectionLabel("Habits", Icons.Outlined.Repeat, Tint.Coral.color)
        Spacer(Modifier.height(10.dp))
        Text("Small things, most days", style = MaterialTheme.typography.titleLarge, color = Stratas.colors.text)
        Spacer(Modifier.height(6.dp))
        Small("Pick one or two to start. Choose the days, a time if you like, and a tiny version for hard days. A missed day never wipes out your streak.", 6)
        Spacer(Modifier.height(14.dp))
        AccentButton("Add a habit", { env.openHabits(HabitSheet.Add()) })
    }
    IdeasCard(true)
}

@Composable
private fun TodayHabits(todays: List<Habit>) {
    val env = LocalEnv.current
    val c = Stratas.colors
    val d = env.days
    val (done, due) = todayCount(todays, d)
    StratasCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Ring(if (due == 0) 0f else done.toFloat() / due, Tint.Coral.color, 64.dp, 7.dp) {
                Text(if (due == 0) "–" else "$done/$due", style = MaterialTheme.typography.titleSmall, color = c.text)
            }
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    when {
                        d.dayOff() -> "A day off"
                        todays.isEmpty() || due == 0 -> "Nothing due today"
                        done >= due -> "All done today"
                        done == 0 -> "Today's habits"
                        else -> "${due - done} to go"
                    },
                    style = MaterialTheme.typography.titleLarge, color = c.text,
                )
                Small(if (d.dayOff()) "Nothing counts as missed today. Rest up." else "Tap one when it's done.", 2)
            }
        }
        if (todays.isNotEmpty()) {
            Spacer(Modifier.height(12.dp))
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                // What's still to do first; done and days off sink to the bottom.
                val today = d.today()
                val log = d.habitLog()
                todays.sortedBy { val s = it.status(today, today, log); s == Status.Done || s == Status.Extra || s == Status.Off }
                    .forEach { h -> androidx.compose.runtime.key(h.id) { HabitTick(h) { env.openHabits(HabitSheet.Show(h.id)) } } }
            }
        }
        Spacer(Modifier.height(10.dp))
        Text(
            if (d.dayOff()) "Undo day off" else "Take today off",
            style = MaterialTheme.typography.labelMedium, color = c.accent,
            modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable { d.setDayOff(!d.dayOff()) }.padding(vertical = 4.dp, horizontal = 2.dp),
        )
    }
}

/** This week, habit by habit and day by day. */
@Composable
private fun WeekHabits(list: List<Habit>) {
    val env = LocalEnv.current
    val c = Stratas.colors
    val d = env.days
    val today = d.today()
    val first = env.board.firstDay()
    val week = weekOf(today, first)
    val log = d.habitLog()
    StratasCard {
        SectionLabel("This week", Icons.Outlined.CalendarViewWeek, Tint.Coral.color)
        Spacer(Modifier.height(12.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Spacer(Modifier.weight(1.6f))
            week.forEach { day ->
                Text(
                    day.dayOfWeek.getDisplayName(TextStyle.NARROW, Locale.getDefault()),
                    style = MaterialTheme.typography.labelSmall, color = if (day == today) c.accent else c.subtext,
                    textAlign = TextAlign.Center, modifier = Modifier.weight(1f),
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        list.forEach { h ->
            Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(h.name, style = MaterialTheme.typography.bodySmall, color = c.text, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1.6f).padding(end = 6.dp))
                week.forEach { day ->
                    Box(Modifier.weight(1f).padding(horizontal = 3.dp)) { DayCell(h.status(day, today, log), Modifier.fillMaxWidth(), today = day == today) }
                }
            }
        }
    }
}

@Composable
private fun AllHabits(list: List<Habit>) {
    val env = LocalEnv.current
    val c = Stratas.colors
    val d = env.days
    val first = env.board.firstDay()
    StratasCard {
        SectionLabel("Your habits", Icons.Outlined.List, Tint.Coral.color)
        Spacer(Modifier.height(8.dp))
        list.forEach { h ->
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).clickable { env.openHabits(HabitSheet.Show(h.id)) }.padding(vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(h.name, style = MaterialTheme.typography.titleSmall, color = c.text.copy(alpha = if (h.paused) 0.6f else 1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(h.summary(first), style = MaterialTheme.typography.bodySmall, color = c.subtext, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                h.streak(d.today(), d.habitLog(), first).words()?.let { Text(it, style = MaterialTheme.typography.labelMedium, color = Tint.Coral.color) }
                Icon(Icons.Outlined.ChevronRight, null, tint = c.subtext)
            }
        }
        Spacer(Modifier.height(6.dp))
        MiniPill("+ Add a habit", { env.openHabits(HabitSheet.Add()) }, filled = false)
    }
}

/** Habits that fit what you told Stratas, each with a tiny first version. */
fun habitIdeas(a: com.l1tjais.stratas.data.Answers, habits: Habits, n: Int = 3): List<HabitIdea> {
    val said = a.values.values.map { it.lowercase() }
    val dismissed = habits.list(Habits.DISMISSED)
    val have = habits.active().map { it.name }
    // Habits you said you'd like to drop come first, as ones to cut down on.
    val drop = a.list(Q.HABITS_BREAK).filter { b -> have.none { it.equals(b, true) } && b !in dismissed }
        .filter { b -> com.l1tjais.stratas.habits.HabitIdeas.none { i -> i.fits.any { f -> f in b.lowercase() } } }
        .map { HabitIdea(it, "One day at a time", HabitKind.Cut, why = "You said you'd like to drop this.") }
    return (drop + ideasFor(said, have, dismissed, n)).take(n)
}

@Composable
private fun IdeasCard(first: Boolean) {
    val env = LocalEnv.current
    val c = Stratas.colors
    val habits = rememberHabits()
    val ideas = habitIdeas(env.answers, habits, if (first) 4 else 3)
    if (ideas.isEmpty()) return
    StratasCard {
        SectionLabel(if (first) "Ideas to start with" else "Ideas", Icons.Outlined.Lightbulb, Tint.Gold.color)
        Spacer(Modifier.height(8.dp))
        ideas.forEach { idea ->
            Column(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
                Text(idea.name + if (idea.kind == HabitKind.Cut) " (cut down)" else "", style = MaterialTheme.typography.titleSmall, color = c.text)
                Text("Start with: ${idea.small.replaceFirstChar { it.lowercase() }}. ${idea.why}", style = MaterialTheme.typography.bodySmall, color = c.subtext)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MiniPill("Add", { env.openHabits(HabitSheet.Add(idea)) })
                    MiniPill("Not for me", { habits.setList(Habits.DISMISSED, (habits.list(Habits.DISMISSED) + idea.name).distinct()) }, filled = false)
                }
            }
        }
    }
}

/** The Habits page's own card for Today: done today, and today's habits to tick. */
@Composable
fun HabitsCardBody(wide: Boolean) {
    val env = LocalEnv.current
    val c = Stratas.colors
    val habits = rememberHabits()
    val todays = habits.forDay()
    val (done, due) = todayCount(todays, env.days)
    if (habits.active().isEmpty()) {
        Small("Pick one or two small habits and tick them off here.", 4)
        Spacer(Modifier.height(12.dp))
        MiniPill("Add a habit", { env.openHabits(HabitSheet.Add()) })
        return
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Ring(if (due == 0) 0f else done.toFloat() / due, Tint.Coral.color, 44.dp, 5.dp) {
            Text(if (due == 0) "–" else "$done/$due", style = MaterialTheme.typography.labelSmall, color = c.text)
        }
        Spacer(Modifier.width(12.dp))
        Small(
            when {
                env.days.dayOff() -> "A day off"
                due == 0 -> "Nothing due today"
                done >= due -> "All done today"
                else -> "${due - done} to go today"
            }, 2,
        )
    }
    Spacer(Modifier.height(6.dp))
    val today = env.days.today()
    val log = env.days.habitLog()
    val sorted = todays.sortedBy { val s = it.status(today, today, log); s == Status.Done || s == Status.Extra || s == Status.Off }
    val shown = if (wide) sorted else sorted.take(3)
    shown.forEach { h -> androidx.compose.runtime.key(h.id) { HabitTick(h, compact = true, showStreak = wide) } }
    if (!wide && sorted.size > 3) Small("+${sorted.size - 3} more", 1)
}
