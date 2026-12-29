package com.l1tjais.stratas.ui.habits

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.LocalFireDepartment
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.l1tjais.stratas.data.Goals
import com.l1tjais.stratas.data.Habits
import com.l1tjais.stratas.data.firstDay
import com.l1tjais.stratas.data.habitLog
import com.l1tjais.stratas.data.setSkipped
import com.l1tjais.stratas.data.skipped
import com.l1tjais.stratas.habits.Habit
import com.l1tjais.stratas.habits.HabitIdea
import com.l1tjais.stratas.habits.HabitKind
import com.l1tjais.stratas.habits.Schedule
import com.l1tjais.stratas.habits.Status
import com.l1tjais.stratas.habits.StreakUnit
import com.l1tjais.stratas.habits.amountWords
import com.l1tjais.stratas.habits.daysDone
import com.l1tjais.stratas.habits.monthRate
import com.l1tjais.stratas.habits.short
import com.l1tjais.stratas.habits.status
import com.l1tjais.stratas.habits.streak
import com.l1tjais.stratas.ui.AccentButton
import com.l1tjais.stratas.ui.SectionLabel
import com.l1tjais.stratas.ui.SoftButton
import com.l1tjais.stratas.ui.Stratas
import com.l1tjais.stratas.ui.StratasCard
import com.l1tjais.stratas.ui.home.LocalEnv
import com.l1tjais.stratas.ui.home.Small
import com.l1tjais.stratas.ui.home.Tint
import com.l1tjais.stratas.ui.money.MoneySheetFrame
import com.l1tjais.stratas.ui.setup.OnePill
import com.l1tjais.stratas.ui.setup.Pill
import com.l1tjais.stratas.ui.setup.TextAnswer
import com.l1tjais.stratas.ui.setup.TimeSlider
import com.l1tjais.stratas.ui.setup.ValueSlider
import java.time.DayOfWeek
import java.time.YearMonth
import java.time.format.TextStyle
import java.util.Locale

/** Which habit sheet is open, from the Habits page, a card on Today or the plus button. */
sealed interface HabitSheet {
    data class Add(val idea: HabitIdea? = null) : HabitSheet
    data class Edit(val id: String) : HabitSheet
    data class Show(val id: String) : HabitSheet
    data object Settings : HabitSheet
}

@Composable
fun HabitSheets(sheet: HabitSheet, onChange: (HabitSheet?) -> Unit) {
    val close = { onChange(null) }
    when (sheet) {
        is HabitSheet.Add -> HabitEditor(null, sheet.idea, close) { onChange(null) }
        is HabitSheet.Edit -> HabitEditor(sheet.id, null, { onChange(HabitSheet.Show(sheet.id)) }) { onChange(HabitSheet.Show(sheet.id)) }
        is HabitSheet.Show -> HabitDetail(sheet.id, onChange)
        HabitSheet.Settings -> HabitSettings(close)
    }
}

// ---------- One habit ----------

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HabitDetail(id: String, onChange: (HabitSheet?) -> Unit) {
    val env = LocalEnv.current
    val c = Stratas.colors
    val habits = rememberHabits()
    val h = habits.find(id) ?: return onChange(null)
    val d = env.days
    val today = d.today()
    val first = env.board.firstDay()
    val log = d.habitLog()
    val s = h.streak(today, log, first)
    var removing by remember { mutableStateOf(false) }
    MoneySheetFrame({ onChange(null) }, h.name) {
        Small(h.summary(first), 3)
        h.small?.let { Small("On a hard day: ${it.replaceFirstChar { ch -> ch.lowercase() }}. That still counts.", 3) }
        h.why?.let { Small("Why: $it", 3) }

        StratasCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.LocalFireDepartment, null, tint = Tint.Coral.color)
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    val unit = if (s.unit == StreakUnit.Weeks) (if (s.count == 1) "week" else "weeks") else (if (s.count == 1) "time" else "times")
                    Text(if (s.count == 0) "A fresh start" else "${s.count} $unit in a row", style = MaterialTheme.typography.titleLarge, color = c.text)
                    Small(
                        listOfNotNull(
                            if (s.best > s.count) "Best so far: ${s.best}" else if (s.count > 1) "Your best yet" else null,
                            if (s.forgiven > 0) (if (s.forgiven == 1) "one miss forgiven" else "${s.forgiven} misses forgiven") else null,
                        ).joinToString(" · ").ifEmpty { if (s.unit == StreakUnit.Weeks) "Each week you reach ${h.schedule.perWeek} counts." else "Each day you do it counts." }, 2,
                    )
                }
            }
        }

        StratasCard {
            SectionLabel("The last 16 weeks", Icons.Outlined.CalendarMonth, Tint.Coral.color)
            Spacer(Modifier.height(12.dp))
            HabitGrid(h, 16, today, log, first)
            Spacer(Modifier.height(10.dp))
            Small("Filled: done. Outlined: today. Grey: missed. Dash: day off. Dot: not due.", 3)
            val month = YearMonth.from(today)
            Spacer(Modifier.height(14.dp))
            Text("Done on ${h.daysDone(month, today, log)} days in ${month.month.getDisplayName(TextStyle.FULL, Locale.getDefault())}", style = MaterialTheme.typography.titleSmall, color = c.text)
            // Month by month, back to when it started (at most six months).
            val months = (5 downTo 0).map { month.minusMonths(it.toLong()) }.filter { !it.atEndOfMonth().isBefore(h.created) }
            val rates = months.map { h.monthRate(it, today, log, first) }
            if (months.size >= 2 && rates.any { it != null }) {
                Spacer(Modifier.height(10.dp))
                // Each month as a column: how much of what was due got done.
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    months.forEachIndexed { i, m ->
                        val r = rates[i]
                        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(r?.let { "${(it * 100).toInt()}%" } ?: "–", style = MaterialTheme.typography.labelMedium, color = c.text)
                            androidx.compose.foundation.layout.Box(Modifier.height(56.dp).width(18.dp), contentAlignment = Alignment.BottomCenter) {
                                androidx.compose.foundation.layout.Box(Modifier.fillMaxWidth().height(56.dp).clip(RoundedCornerShape(9.dp)).background(c.chip))
                                if ((r ?: 0f) > 0f) androidx.compose.foundation.layout.Box(Modifier.fillMaxWidth().height((56 * r!!).coerceAtLeast(6f).dp).clip(RoundedCornerShape(9.dp)).background(Tint.Coral.color.copy(alpha = if (i == months.lastIndex) 1f else 0.7f)))
                            }
                            Text(m.month.getDisplayName(TextStyle.SHORT, Locale.getDefault()), style = MaterialTheme.typography.labelSmall, color = c.subtext)
                        }
                    }
                }
            }
        }

        FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            AccentButton("Change", { onChange(HabitSheet.Edit(h.id)) })
            val st = h.status(today, today, log)
            if (st == Status.Open || st == Status.Off) {
                val off = d.skipped(h.name)
                SoftButton(if (off) "Undo day off" else "Day off today", { d.setSkipped(h.name, !off) })
            }
            SoftButton(if (h.paused) "Start again" else "Pause", { habits.pause(h.id, !h.paused) })
            SoftButton("Remove", { removing = true })
        }
        if (removing) StratasCard {
            Text("Take ${h.name} off your list?", style = MaterialTheme.typography.titleMedium, color = c.text)
            Small("Its history is kept, and adding it again brings it all back.", 3)
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                AccentButton("Remove", { habits.archive(h.id); onChange(null) })
                SoftButton("Keep it", { removing = false })
            }
        }
    }
}

// ---------- Adding and changing ----------

private val Units = listOf("min", "pages", "glasses", "km", "times", "steps")

private fun rangeFor(unit: String): Triple<ClosedFloatingPointRange<Float>, Float, Float> = when (unit) {
    "min" -> Triple(5f..180f, 5f, 20f)
    "pages" -> Triple(1f..100f, 1f, 10f)
    "glasses" -> Triple(1f..12f, 1f, 6f)
    "km" -> Triple(0.5f..30f, 0.5f, 3f)
    "steps" -> Triple(1000f..30000f, 500f, 8000f)
    else -> Triple(1f..30f, 1f, 3f)
}

private enum class Often(val label: String) { Daily("Every day"), Days("Some days"), Week("Times a week") }

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HabitEditor(id: String?, idea: HabitIdea?, onClose: () -> Unit, onSaved: () -> Unit) {
    val env = LocalEnv.current
    val c = Stratas.colors
    val context = LocalContext.current
    val habits = rememberHabits()
    val old = id?.let { habits.find(it) }
    val first = env.board.firstDay()
    val start = old?.schedule ?: idea?.schedule ?: Schedule.Daily
    var name by remember { mutableStateOf(old?.name ?: idea?.name ?: "") }
    var kind by remember { mutableStateOf(old?.kind ?: idea?.kind ?: HabitKind.Build) }
    var small by remember { mutableStateOf(old?.small ?: idea?.small ?: "") }
    var often by remember { mutableStateOf(when { start.weekly -> Often.Week; start.days.size == 7 -> Often.Daily; else -> Often.Days }) }
    var days by remember { mutableStateOf(if (start.weekly || start.days.size == 7) com.l1tjais.stratas.habits.Weekdays else start.days) }
    var perWeek by remember { mutableStateOf(if (start.weekly) start.perWeek.toFloat() else 3f) }
    var time by remember { mutableStateOf(old?.time) }
    var timed by remember { mutableStateOf(old?.time != null) }
    var unit by remember { mutableStateOf(old?.unit?.ifBlank { null } ?: idea?.unit?.ifBlank { null }) }
    var target by remember { mutableStateOf(old?.target ?: idea?.target) }
    var why by remember { mutableStateOf(old?.why ?: "") }
    var problem by remember { mutableStateOf<String?>(null) }

    MoneySheetFrame(onClose, if (old == null) "A new habit" else "Change ${old.name}") {
        StratasCard {
            Text("What is it?", style = MaterialTheme.typography.titleMedium, color = c.text)
            Spacer(Modifier.height(10.dp))
            TextAnswer(name, { name = it }, "Like: read, walk, stretch")
            Spacer(Modifier.height(12.dp))
            OnePill(listOf("Do more of it", "Cut down on it"), if (kind == HabitKind.Build) "Do more of it" else "Cut down on it") {
                kind = if (it == "Cut down on it") HabitKind.Cut else HabitKind.Build
            }
            if (kind == HabitKind.Cut) {
                Spacer(Modifier.height(8.dp))
                Small("You tick it on days you kept to it, like a day without junk food.", 3)
            }
        }
        StratasCard {
            Text("How often?", style = MaterialTheme.typography.titleMedium, color = c.text)
            Spacer(Modifier.height(10.dp))
            OnePill(Often.entries.map { it.label }, often.label) { l -> Often.entries.firstOrNull { it.label == l }?.let { often = it } }
            when (often) {
                Often.Days -> {
                    Spacer(Modifier.height(12.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        (0L..6L).map { first.plus(it) }.forEach { dw ->
                            Pill(dw.short(), dw in days) { days = if (dw in days) (days - dw).ifEmpty { days } else days + dw }
                        }
                    }
                }
                Often.Week -> {
                    Spacer(Modifier.height(12.dp))
                    ValueSlider(perWeek, 3f, 1f..6f, 1f, { if (it.toInt() == 1) "Once a week" else "${it.toInt()} times a week" }, { perWeek = it }, detail = { "Any days you like" })
                }
                Often.Daily -> {}
            }
            if (old != null) {
                Spacer(Modifier.height(8.dp))
                Small("A new schedule counts from today. Days before keep the one they had, so your streak is safe.", 3)
            }
        }
        StratasCard {
            Text("When?", style = MaterialTheme.typography.titleMedium, color = c.text)
            Spacer(Modifier.height(10.dp))
            OnePill(listOf("Any time", "At a set time"), if (timed) "At a set time" else "Any time") { timed = it == "At a set time"; if (timed && time == null) time = "08:00" }
            if (timed) {
                Spacer(Modifier.height(10.dp))
                TimeSlider(time, "08:00", 5 * 60, 24 * 60, { time = it })
                Small("It shows at that hour on Your day.", 2)
            }
        }
        if (kind == HabitKind.Build) StratasCard {
            Text("How much counts?", style = MaterialTheme.typography.titleMedium, color = c.text)
            Spacer(Modifier.height(10.dp))
            OnePill(listOf("Just a tick") + Units, unit ?: "Just a tick") { u ->
                if (u == null || u == "Just a tick") { unit = null; target = null }
                else { unit = u; target = rangeFor(u).third }
            }
            val u = unit
            if (u != null) {
                val (r, step, def) = rangeFor(u)
                Spacer(Modifier.height(10.dp))
                ValueSlider(target, def, r, step, { amountWords(it, u) }, { target = it }, detail = { "A day. Reaching it ticks the habit off." })
            }
        }
        StratasCard {
            Text("The tiny version", style = MaterialTheme.typography.titleMedium, color = c.text)
            Small("For hard days: so small you can't say no. Doing it still counts.", 3)
            Spacer(Modifier.height(10.dp))
            TextAnswer(small, { small = it }, if (kind == HabitKind.Cut) "Like: wait ten minutes first" else "Like: one page, two minutes")
            Spacer(Modifier.height(12.dp))
            Text("Why it matters (optional)", style = MaterialTheme.typography.titleSmall, color = c.text)
            Spacer(Modifier.height(6.dp))
            TextAnswer(why, { why = it }, "Like: more energy, calmer evenings")
        }
        problem?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = c.rose) }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            AccentButton(if (old == null) "Add habit" else "Save", {
                val n = name.trim()
                val clash = habits.active().firstOrNull { it.name.equals(n, true) && it.id != old?.id }
                when {
                    n.isEmpty() -> problem = "Give it a name."
                    clash != null -> problem = "You already have ${clash.name}."
                    else -> {
                        val today = env.days.today()
                        val sched = when (often) {
                            Often.Daily -> Schedule.Daily
                            Often.Days -> Schedule(days)
                            Often.Week -> Schedule(perWeek = perWeek.toInt())
                        }
                        val t = if (timed) time else null
                        val tg = if (kind == HabitKind.Build && unit != null) target else null
                        val un = if (tg != null) unit ?: "" else ""
                        if (old == null) {
                            habits.addOrRestore(Habit(Habits.newId(), n, kind, listOf(today to sched), t, tg, un, small.trim().ifEmpty { null }, today, why = why.trim().ifEmpty { null }))
                            // Added from an idea: don't suggest it again.
                            idea?.let { habits.setList(Habits.DISMISSED, (habits.list(Habits.DISMISSED) + it.name).distinct()) }
                        } else {
                            habits.update(old.copy(kind = kind, time = t, target = tg, unit = un, small = small.trim().ifEmpty { null }, why = why.trim().ifEmpty { null }).withSchedule(sched, today))
                            if (n != old.name) habits.rename(old.id, n, Goals.get(context))
                        }
                        onSaved()
                    }
                }
            })
            SoftButton("Cancel", onClose)
        }
    }
}

// ---------- Settings ----------

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HabitSettings(onClose: () -> Unit) {
    val env = LocalEnv.current
    val c = Stratas.colors
    val board = env.board
    val habits = rememberHabits()
    MoneySheetFrame(onClose, "Habits") {
        StratasCard {
            Text("Your week starts on", style = MaterialTheme.typography.titleMedium, color = c.text)
            Small("Used for times-a-week habits and the week view.", 2)
            Spacer(Modifier.height(10.dp))
            val opts = listOf(DayOfWeek.MONDAY, DayOfWeek.SUNDAY, DayOfWeek.SATURDAY)
            OnePill(opts.map { it.getDisplayName(TextStyle.FULL, Locale.getDefault()) }, board.firstDay().getDisplayName(TextStyle.FULL, Locale.getDefault())) { l ->
                opts.firstOrNull { it.getDisplayName(TextStyle.FULL, Locale.getDefault()) == l }?.let { board["week_start"] = it.value.toString() }
            }
        }
        StratasCard {
            Text("Show on the Habits page", style = MaterialTheme.typography.titleMedium, color = c.text)
            Spacer(Modifier.height(10.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                HabitPart.entries.forEach { p -> Pill(p.label, !board.habitsHidden(p)) { board.setHabitsHidden(p, !board.habitsHidden(p)) } }
            }
            if (habits.list(Habits.DISMISSED).isNotEmpty()) {
                Spacer(Modifier.height(10.dp))
                Text(
                    "Show ideas I said no to again", style = MaterialTheme.typography.labelMedium, color = c.accent,
                    modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable { habits.setList(Habits.DISMISSED, emptyList()) }.padding(vertical = 4.dp),
                )
            }
        }
        val removed = habits.all().filter { !it.active }
        if (removed.isNotEmpty()) StratasCard {
            Text("Removed habits", style = MaterialTheme.typography.titleMedium, color = c.text)
            Small("Their history is kept. Bring one back and it carries on.", 2)
            Spacer(Modifier.height(6.dp))
            removed.forEach { h ->
                Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(h.name, style = MaterialTheme.typography.bodyLarge, color = c.text, modifier = Modifier.weight(1f))
                    com.l1tjais.stratas.ui.home.MiniPill("Bring back", { habits.update(h.restored(env.days.today())) }, filled = false)
                }
            }
        }
        AccentButton("Done", onClose)
    }
}
