package com.l1tjais.stratas.ui.plans

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.l1tjais.stratas.Away
import com.l1tjais.stratas.data.Goal
import com.l1tjais.stratas.data.Goals
import com.l1tjais.stratas.data.Plans
import com.l1tjais.stratas.data.firstDay
import com.l1tjais.stratas.plans.Occurrence
import com.l1tjais.stratas.plans.PhoneCalendar
import com.l1tjais.stratas.plans.Plan
import com.l1tjais.stratas.plans.PlanStep
import com.l1tjais.stratas.plans.Repeat
import com.l1tjais.stratas.ui.AccentButton
import com.l1tjais.stratas.ui.SoftButton
import com.l1tjais.stratas.ui.Stratas
import com.l1tjais.stratas.ui.StratasCard
import com.l1tjais.stratas.ui.home.LocalEnv
import com.l1tjais.stratas.ui.home.MiniPill
import com.l1tjais.stratas.ui.home.Small
import com.l1tjais.stratas.ui.home.Tint
import com.l1tjais.stratas.ui.money.MoneySheetFrame
import com.l1tjais.stratas.ui.setup.OnePill
import com.l1tjais.stratas.ui.setup.Pill
import com.l1tjais.stratas.ui.setup.TextAnswer
import com.l1tjais.stratas.ui.setup.TimeSlider
import com.l1tjais.stratas.ui.setup.ValueSlider
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale

/** Which plan sheet is open, from Plans, the week, Today or the plus button. */
sealed interface PlanSheet {
    data class Add(val day: LocalDate? = null, val text: String? = null) : PlanSheet
    data class Show(val id: String, val original: LocalDate? = null) : PlanSheet
    data class Edit(val id: String) : PlanSheet
    data object Settings : PlanSheet
}

@Composable
fun PlanSheets(sheet: PlanSheet, onChange: (PlanSheet?) -> Unit) {
    val close = { onChange(null) }
    when (sheet) {
        is PlanSheet.Add -> PlanEditor(null, sheet.day, sheet.text, close) { close() }
        is PlanSheet.Edit -> PlanEditor(sheet.id, null, null, { onChange(PlanSheet.Show(sheet.id)) }) { onChange(PlanSheet.Show(sheet.id)) }
        is PlanSheet.Show -> PlanDetail(sheet.id, sheet.original, onChange)
        PlanSheet.Settings -> PlanSettings(close)
    }
}

/** The one day of a plan a sheet is about. */
fun occurrenceOf(p: Plan, original: LocalDate?): Occurrence =
    if (!p.repeats || original == null) Occurrence(p, p.date, p.date, if (p.repeats) p.date in p.doneOn else p.done != null)
    else Occurrence(p, p.moves[original] ?: original, original, original in p.doneOn)

// ---------- One plan ----------

@Composable
private fun PlanDetail(id: String, original: LocalDate?, onChange: (PlanSheet?) -> Unit) {
    val env = LocalEnv.current
    val c = Stratas.colors
    val context = LocalContext.current
    val plans = rememberPlans()
    val p = plans.find(id) ?: return onChange(null)
    val today = env.days.today()
    val o = occurrenceOf(p, original)
    var moving by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf(false) }
    MoneySheetFrame({ onChange(null) }, p.text) {
        Small(
            listOfNotNull(
                dayName(o.day, today) + (if (o.day != today && o.day != today.plusDays(1)) ", " + dayDate(o.day) else ""),
                p.time,
                if (p.repeats) p.repeat.label else null,
                if (o.day != o.original) "moved from ${dayName(o.original, today).lowercase()}" else null,
            ).joinToString(" · "), 3,
        )
        p.goal?.let { link -> Goals.get(context).find(link.substringBefore('/'))?.let { g -> Small("A step toward “${g.title}”. Ticking it here ticks it there too.", 3) } }
        p.note?.let { Small(it, 6) }
        if (p.pushes >= 3 && !o.done) StratasCard {
            Text("Moved ${p.pushes} times", style = MaterialTheme.typography.titleMedium, color = c.text)
            Small("That happens. Maybe it's bigger than it looks: break it into small steps, and do just the first one.", 4)
        }

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            AccentButton(if (o.done) "Not done" else "Done", { plans.setDone(o, !o.done) })
            SoftButton("Move", { moving = !moving })
            SoftButton("Change", { onChange(PlanSheet.Edit(p.id)) })
        }
        if (moving) StratasCard {
            Text(if (p.repeats) "Move just this day to" else "Move it to", style = MaterialTheme.typography.titleMedium, color = c.text)
            Spacer(Modifier.height(10.dp))
            DayChooser(o.day, today) { d -> plans.move(o, d); moving = false; onChange(null) }
        }

        StepsCard(p)

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            if (p.repeats) SoftButton("Skip this day", { plans.skip(o); onChange(null) })
            else if (!o.done) SoftButton("Let it go", { plans.letGo(p); onChange(null) })
            SoftButton("Delete", { deleting = true })
        }
        if (deleting) StratasCard {
            Text(if (p.repeats) "Delete every day of it?" else "Delete this plan?", style = MaterialTheme.typography.titleMedium, color = c.text)
            if (p.repeats) Small("To leave out just one day, use Skip this day.", 2)
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                AccentButton("Delete", { plans.remove(p.id); onChange(null) })
                SoftButton("Keep it", { deleting = false })
            }
        }
    }
}

/** Small steps for a bigger plan. Ticking the last one finishes it. */
@Composable
private fun StepsCard(p: Plan) {
    val c = Stratas.colors
    val plans = rememberPlans()
    var text by remember { mutableStateOf("") }
    var k by remember { mutableIntStateOf(0) }
    StratasCard {
        Text("Steps", style = MaterialTheme.typography.titleMedium, color = c.text)
        if (p.steps.isEmpty()) Small("Something bigger? Break it into small steps you can tick off one by one.", 3)
        Spacer(Modifier.height(6.dp))
        p.steps.forEach { s ->
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable { plans.toggleStep(p.id, s.id) }.padding(vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(if (s.done) Icons.Outlined.CheckCircle else Icons.Outlined.RadioButtonUnchecked, null, tint = if (s.done) Tint.Lavender.color else c.subtext, modifier = Modifier.size(22.dp))
                Spacer(Modifier.width(10.dp))
                Text(s.text, style = MaterialTheme.typography.bodyLarge, color = c.text.copy(alpha = if (s.done) 0.6f else 1f), textDecoration = if (s.done) TextDecoration.LineThrough else null, modifier = Modifier.weight(1f))
                IconButton({ plans.update(p.id) { it.copy(steps = it.steps.filter { x -> x.id != s.id }) } }) { Icon(Icons.Outlined.Close, "Remove step", tint = c.subtext, modifier = Modifier.size(18.dp)) }
            }
        }
        Spacer(Modifier.height(6.dp))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            androidx.compose.runtime.key(k) { TextAnswer("", { text = it }, "A small step", Modifier.weight(1f)) }
            SoftButton("Add", {
                val t = text.trim()
                if (t.isNotEmpty()) { plans.update(p.id) { it.copy(steps = it.steps + PlanStep(Plans.newId(), t)) }; text = ""; k++ }
            })
        }
    }
}

// ---------- Adding and changing ----------

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PlanEditor(id: String?, day: LocalDate?, startText: String?, onClose: () -> Unit, onSaved: () -> Unit) {
    val env = LocalEnv.current
    val c = Stratas.colors
    val context = LocalContext.current
    val plans = rememberPlans()
    val goals = remember { Goals.get(context) }
    val old = id?.let { plans.find(it) }
    val today = env.days.today()
    var text by remember { mutableStateOf(old?.text ?: startText ?: "") }
    var date by remember { mutableStateOf(old?.date ?: day ?: today) }
    var time by remember { mutableStateOf(old?.time) }
    var repeat by remember { mutableStateOf(old?.repeat ?: Repeat.None) }
    var goalId by remember { mutableStateOf(old?.goal?.substringBefore('/')) }
    var note by remember { mutableStateOf(old?.note ?: "") }
    var steps by remember { mutableStateOf(old?.steps ?: emptyList()) }
    var stepText by remember { mutableStateOf("") }
    var k by remember { mutableIntStateOf(0) }
    var more by remember { mutableStateOf(old != null && (old.repeats || old.goal != null || old.note != null)) }
    var problem by remember { mutableStateOf<String?>(null) }

    MoneySheetFrame(onClose, if (old == null) "A new plan" else "Change plan") {
        StratasCard {
            TextAnswer(text, { text = it }, "Like: call mum, gym, finish the report")
            Spacer(Modifier.height(14.dp))
            Text(if (repeat == Repeat.None) "When?" else "Starting", style = MaterialTheme.typography.titleSmall, color = c.text)
            Spacer(Modifier.height(8.dp))
            DayChooser(date, today) { date = it }
            Spacer(Modifier.height(14.dp))
            OnePill(listOf("Any time", "At a time"), if (time == null) "Any time" else "At a time") { time = if (it == "At a time") (time ?: "18:00") else null }
            if (time != null) {
                Spacer(Modifier.height(8.dp))
                TimeSlider(time, "18:00", 5 * 60, 26 * 60, { time = it })
            }
        }
        if (!more) Text(
            "Repeat, steps, a goal or a note", style = MaterialTheme.typography.labelLarge, color = c.accent,
            modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable { more = true }.padding(vertical = 6.dp, horizontal = 4.dp),
        )
        if (more) {
            StratasCard {
                Text("Repeat", style = MaterialTheme.typography.titleSmall, color = c.text)
                Spacer(Modifier.height(8.dp))
                OnePill(Repeat.entries.map { it.label }, repeat.label) { l -> repeat = Repeat.entries.firstOrNull { it.label == l } ?: Repeat.None }
                if (repeat == Repeat.Monthly && date.dayOfMonth > 28) Small("In shorter months it falls on the last day.", 2)
            }
            StratasCard {
                Text("Steps (optional)", style = MaterialTheme.typography.titleSmall, color = c.text)
                Spacer(Modifier.height(6.dp))
                steps.forEach { s ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("• ${s.text}", style = MaterialTheme.typography.bodyLarge, color = c.text, modifier = Modifier.weight(1f))
                        IconButton({ steps = steps - s }) { Icon(Icons.Outlined.Close, "Remove step", tint = c.subtext, modifier = Modifier.size(18.dp)) }
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    androidx.compose.runtime.key(k) { TextAnswer("", { stepText = it }, "A small step", Modifier.weight(1f)) }
                    SoftButton("Add", { stepText.trim().takeIf { it.isNotEmpty() }?.let { steps = steps + PlanStep(Plans.newId(), it); stepText = ""; k++ } })
                }
            }
            val active = goals.active()
            if (repeat == Repeat.None && active.isNotEmpty()) StratasCard {
                Text("Part of a goal?", style = MaterialTheme.typography.titleSmall, color = c.text)
                Small("It becomes a step of that goal. Ticking one ticks the other.", 2)
                Spacer(Modifier.height(8.dp))
                OnePill(active.map { it.title }, active.firstOrNull { it.id == goalId }?.title) { t -> goalId = active.firstOrNull { it.title == t }?.id }
            }
            StratasCard {
                Text("Note (optional)", style = MaterialTheme.typography.titleSmall, color = c.text)
                Spacer(Modifier.height(6.dp))
                TextAnswer(note, { note = it }, "Where, what to bring, anything", singleLine = false)
            }
        }
        problem?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = c.rose) }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            AccentButton(if (old == null) "Add plan" else "Save", {
                val t = text.trim()
                if (t.isEmpty()) { problem = "What's the plan?"; return@AccentButton }
                val gid = if (repeat == Repeat.None) goalId else null
                // Link to a goal step: a new step for a new link, the same step when it stays.
                val link = linkGoal(goals, old?.goal, gid, t)
                val base = old ?: Plan(Plans.newId(), t, date, created = today)
                val dateChanged = old != null && old.date != date
                val next = base.copy(
                    text = t, date = date, time = time, repeat = repeat, steps = steps, goal = link, note = note.trim().ifEmpty { null },
                    // A new repeat rule starts fresh: old skips and moves belonged to the old rule.
                    skips = if (old != null && (old.repeat != repeat || dateChanged)) emptySet() else base.skips,
                    moves = if (old != null && (old.repeat != repeat || dateChanged)) emptyMap() else base.moves,
                    letGo = false,
                )
                if (old == null) plans.add(next) else plans.update(next)
                onSaved()
            })
            SoftButton("Cancel", onClose)
        }
    }
}

/** Keeps a plan's goal step in line with the goal picked: adds, renames or takes away the step. */
private fun linkGoal(goals: Goals, oldLink: String?, goalId: String?, text: String): String? {
    val oldGoal = oldLink?.substringBefore('/')
    val oldStep = oldLink?.substringAfter('/')
    if (oldGoal != null && oldGoal != goalId) {
        goals.update(oldGoal) { g -> g.copy(steps = g.steps.filter { it.id != oldStep || it.isDone }) }
    }
    if (goalId == null) return null
    if (oldGoal == goalId && oldStep != null) {
        goals.update(goalId) { g -> g.copy(steps = g.steps.map { if (it.id == oldStep) it.copy(text = text) else it }) }
        return oldLink
    }
    val step = Goal.newStep(text)
    goals.update(goalId) { g -> g.copy(steps = g.steps + step) } ?: return null
    return "$goalId/${step.id}"
}

// ---------- Settings ----------

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PlanSettings(onClose: () -> Unit) {
    val env = LocalEnv.current
    val c = Stratas.colors
    val context = LocalContext.current
    val board = env.board
    var denied by remember { mutableStateOf(false) }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        PhoneCalendar.forget()
        if (ok) board["cal_on"] = "yes" else denied = true
    }
    MoneySheetFrame(onClose, "Plans and your week") {
        StratasCard {
            Text("A day feels full with", style = MaterialTheme.typography.titleMedium, color = c.text)
            Spacer(Modifier.height(8.dp))
            ValueSlider(board.fullAt.toFloat(), 4f, 2f..10f, 1f, { "${it.toInt()} things" }, { board["full_at"] = it.toInt().toString() }, detail = { "One less on work days. Full days are marked on your week." })
        }
        StratasCard {
            Text("Your phone's calendar", style = MaterialTheme.typography.titleMedium, color = c.text)
            Spacer(Modifier.height(4.dp))
            Small("Stratas can show what's already in your phone's calendar, like shifts and appointments, on your week and your day. It only reads it: it never adds, changes or shares anything, and nothing leaves your phone.", 6)
            Spacer(Modifier.height(10.dp))
            if (board.calendarOn && PhoneCalendar.allowed(context)) {
                SoftButton("Stop showing my calendar", { board["cal_on"] = null; PhoneCalendar.forget() })
            } else {
                AccentButton("Show my calendar", {
                    if (PhoneCalendar.allowed(context)) board["cal_on"] = "yes"
                    else { Away.markOwnTrip(); ask.launch(Manifest.permission.READ_CALENDAR) }
                })
                if (denied) {
                    Spacer(Modifier.height(8.dp))
                    Small("Android didn't allow it. If you'd like it after all, allow Calendar for Stratas in the phone's settings.", 4)
                    Spacer(Modifier.height(6.dp))
                    SoftButton("Open settings", {
                        Away.markOwnTrip()
                        runCatching { context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + context.packageName)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                    })
                }
            }
        }
        StratasCard {
            Text("Your week starts on", style = MaterialTheme.typography.titleMedium, color = c.text)
            Spacer(Modifier.height(10.dp))
            val opts = listOf(DayOfWeek.MONDAY, DayOfWeek.SUNDAY, DayOfWeek.SATURDAY)
            OnePill(opts.map { it.getDisplayName(TextStyle.FULL, Locale.getDefault()) }, board.firstDay().getDisplayName(TextStyle.FULL, Locale.getDefault())) { l ->
                opts.firstOrNull { it.getDisplayName(TextStyle.FULL, Locale.getDefault()) == l }?.let { board["week_start"] = it.value.toString() }
            }
        }
        StratasCard {
            Text("Show on the Plans page", style = MaterialTheme.typography.titleMedium, color = c.text)
            Spacer(Modifier.height(10.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                PlanPart.entries.forEach { p -> Pill(p.label, !board.plansHidden(p)) { board.setPlansHidden(p, !board.plansHidden(p)) } }
            }
        }
        val gone = rememberPlans().all().filter { it.letGo && !it.repeats }.sortedByDescending { it.date }.take(10)
        if (gone.isNotEmpty()) StratasCard {
            Text("Plans you let go", style = MaterialTheme.typography.titleMedium, color = c.text)
            Small("Still here, in case you change your mind.", 2)
            Spacer(Modifier.height(6.dp))
            val plans = rememberPlans()
            gone.forEach { p ->
                Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(p.text, style = MaterialTheme.typography.bodyLarge, color = c.text, modifier = Modifier.weight(1f))
                    MiniPill("Today", { plans.bringBack(p, env.days.today()) }, filled = false)
                }
            }
        }
        AccentButton("Done", onClose)
    }
}
