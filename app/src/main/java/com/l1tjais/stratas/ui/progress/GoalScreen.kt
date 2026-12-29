package com.l1tjais.stratas.ui.progress

import androidx.compose.ui.graphics.luminance
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.Insights
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.unit.dp
import com.l1tjais.stratas.data.Days
import com.l1tjais.stratas.data.Entry
import com.l1tjais.stratas.data.Goal
import com.l1tjais.stratas.data.GoalKind
import com.l1tjais.stratas.data.Goals
import com.l1tjais.stratas.goals.Pace
import com.l1tjais.stratas.goals.Sources
import com.l1tjais.stratas.goals.Span
import com.l1tjais.stratas.goals.Units
import com.l1tjais.stratas.goals.dueText
import com.l1tjais.stratas.goals.left
import com.l1tjais.stratas.goals.pace
import com.l1tjais.stratas.goals.read
import com.l1tjais.stratas.goals.series
import com.l1tjais.stratas.goals.show
import com.l1tjais.stratas.goals.stepIdeas
import com.l1tjais.stratas.goals.stuck
import com.l1tjais.stratas.goals.words
import com.l1tjais.stratas.ui.AccentButton
import com.l1tjais.stratas.ui.SectionLabel
import com.l1tjais.stratas.ui.SoftButton
import com.l1tjais.stratas.ui.Stratas
import com.l1tjais.stratas.ui.StratasCard
import com.l1tjais.stratas.ui.home.LocalEnv
import com.l1tjais.stratas.ui.home.MiniPill
import com.l1tjais.stratas.ui.home.TextDialog
import com.l1tjais.stratas.ui.home.WeightDialog
import com.l1tjais.stratas.ui.home.money
import com.l1tjais.stratas.ui.setup.ValueSlider
import com.l1tjais.stratas.ui.setup.metric
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/** One goal, all of it: where you started, where you are, what's left, the line over time, and the steps. */
@Composable
fun GoalScreen(goals: Goals, src: Sources, id: String, onBack: () -> Unit, onEdit: (Goal) -> Unit) {
    val g = goals.find(id)
    if (g == null) { androidx.compose.runtime.LaunchedEffect(Unit) { onBack() }; return }
    val env = LocalEnv.current
    val c = Stratas.colors
    val u = Units.of(env.answers)
    val tint = g.tintColor
    val r = src.read(g)
    val pace = g.pace(r)
    var span by rememberSaveable { mutableStateOf(Span.Weeks) }
    var cheer by remember { mutableIntStateOf(0) }
    var dialog by remember { mutableStateOf<String?>(null) }
    var editSteps by remember { mutableStateOf(false) }
    BackHandler(onBack = onBack)
    // No sky on this screen: the clock and icons follow the page.
    androidx.compose.runtime.SideEffect { com.l1tjais.stratas.ui.home.TopBar.pale = c.background.luminance() > 0.5f }

    Column(Modifier.fillMaxSize().background(c.background).windowInsetsPadding(WindowInsets.safeDrawing)) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onBack) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, "Back", tint = c.text) }
            Spacer(Modifier.weight(1f))
            TextButton({ onEdit(g) }) { Text("Change", color = c.accent) }
        }
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 18.dp).padding(bottom = 28.dp + com.l1tjais.stratas.ui.home.LocalBarSpace.current),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            SectionLabel(g.kind.label, Icons.Outlined.Flag, tint)
            Text(g.title, style = MaterialTheme.typography.headlineMedium, color = c.text)
            g.why?.let { Text("“$it”", style = MaterialTheme.typography.bodyLarge.copy(fontStyle = FontStyle.Italic), color = c.subtext) }

            Celebration(goals, g, r, u)

            // Where you started, where you are, what's left.
            StratasCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            when {
                                g.kind == GoalKind.Steps -> "${(r.fraction * 100).toInt()}%"
                                r.now != null -> g.show(r.now, u)
                                else -> "Not yet"
                            },
                            style = MaterialTheme.typography.displaySmall, color = c.text,
                        )
                        Text(if (g.kind == GoalKind.Steps) g.show(r.now ?: 0f, u) else nowLine(g, r.hasData), style = MaterialTheme.typography.bodyMedium, color = c.subtext)
                    }
                    pace.words()?.let { Tag(it, if (pace == Pace.Behind) c.subtext else tint) }
                }
                Spacer(Modifier.height(16.dp))
                GoalBar(r, tint, r.start?.takeIf { g.kind != GoalKind.Steps }?.let { "Started at ${g.show(it, u)}" }, r.target?.takeIf { g.kind != GoalKind.Steps }?.let { "Goal ${g.show(it, u)}" }, height = 12)
                Spacer(Modifier.height(14.dp))
                Facts(listOfNotNull(
                    "Started" to g.created.format(DateTimeFormatter.ofPattern("MMM d", Locale.getDefault())),
                    g.left(r, u)?.let { "Left" to it.replaceFirstChar { ch -> ch.uppercase() } },
                    g.dueText()?.let { "Date" to it },
                ))
                updateAction(g)?.let { (label, key) ->
                    Spacer(Modifier.height(14.dp))
                    AccentButton(label, { dialog = key })
                }
                if (g.kind == GoalKind.Screen && !env.access) {
                    Spacer(Modifier.height(12.dp))
                    Text("Allow usage access and this fills in by itself.", style = MaterialTheme.typography.bodySmall, color = c.subtext)
                    Spacer(Modifier.height(8.dp))
                    MiniPill("Allow", env.onAllowUsage)
                }
            }

            // The line over weeks or months.
            StratasCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.weight(1f)) { SectionLabel("Over time", Icons.Outlined.Insights, tint) }
                    SpanSwitch(span) { span = it }
                }
                Spacer(Modifier.height(14.dp))
                GoalChart(src.series(g, span), if (g.kind == GoalKind.Steps) g.steps.size.toFloat() else r.target, r.start, span, tint) { v -> axis(g, v, u) }
            }

            // The steps.
            StratasCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.weight(1f)) { SectionLabel("Steps", null, tint) }
                    if (g.steps.isNotEmpty()) TextButton({ editSteps = !editSteps }) { Text(if (editSteps) "Done" else "Edit", color = c.accent) }
                }
                if (g.steps.isEmpty()) Text("Break it into small steps you could do this week.", style = MaterialTheme.typography.bodyMedium, color = c.subtext)
                val next = g.nextStep
                g.steps.forEachIndexed { i, s ->
                    StepRow(s, tint, highlight = s == next && !editSteps, trailing = if (editSteps) { {
                        Row {
                            SmallIcon(Icons.Outlined.ArrowUpward, "Move up", i > 0) { goals.update(g.copy(steps = g.steps.toMutableList().apply { add(i - 1, removeAt(i)) })) }
                            SmallIcon(Icons.Outlined.ArrowDownward, "Move down", i < g.steps.lastIndex) { goals.update(g.copy(steps = g.steps.toMutableList().apply { add(i + 1, removeAt(i)) })) }
                            SmallIcon(Icons.Outlined.Close, "Remove", true) { goals.update(g.copy(steps = g.steps.filter { it.id != s.id })) }
                        }
                    } } else null) {
                        if (!editSteps) { if (!s.isDone) cheer++; tickStep(goals, env.days, g, s) }
                    }
                }
                Cheer(cheer, tint)
                Spacer(Modifier.height(12.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    MiniPill("+ Step", { dialog = "step" })
                    if (next != null) {
                        val linked = env.days.text(Goals.ONE_STEP) == "${g.id}/${next.id}"
                        if (!linked) MiniPill("Make it today's one thing", { makeOneThing(env.days, g, next) }, filled = false)
                        else Tag("Today's one thing", tint)
                        if (g.stuck() || pace == Pace.Behind) MiniPill("Make it smaller", { dialog = "smaller" }, filled = false)
                    }
                }
            }

            // Pause, finish or remove.
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                if (g.finished == null) SoftButton("Mark as reached", { goals.update(g.copy(finished = LocalDate.now())); onBack() })
                else SoftButton("Bring it back", { goals.update(g.copy(finished = null)) })
                SoftButton(if (g.paused) "Resume" else "Pause", { goals.update(g.copy(paused = !g.paused)) })
            }
            Text(
                "Remove goal",
                style = MaterialTheme.typography.labelLarge,
                color = c.subtext,
                modifier = Modifier.clip(RoundedCornerShape(12.dp)).clickable { dialog = "remove" }.padding(8.dp),
            )
        }
    }

    when (dialog) {
        "step" -> TextDialog("A next step", "Something small you could do this week", null, g.stepIdeas(env.answers).filter { idea -> g.steps.none { it.text == idea } }) { t ->
            dialog = null
            t?.let { goals.update(g.copy(steps = g.steps + Goal.newStep(it))) }
        }
        "smaller" -> SmallerDialog(g, goals) { dialog = null }
        "remove" -> AlertDialog(
            onDismissRequest = { dialog = null },
            containerColor = c.card,
            title = { Text("Remove this goal?", color = c.text) },
            text = { Text("Its steps and history go with it. This can't be undone.", color = c.subtext) },
            confirmButton = { AccentButton("Remove", { goals.remove(g.id); dialog = null; onBack() }) },
            dismissButton = { TextButton({ dialog = null }) { Text("Keep it", color = c.subtext) } },
        )
        "weight" -> WeightDialog(r.now ?: g.start ?: 70f, env.answers.metric(), { dialog = null }) { env.days.put(Days.WEIGHT, it); dialog = null }
        "amount" -> AmountDialog(g, r.now ?: g.start ?: 0f, u, { dialog = null }) { v ->
            goals.update(g.copy(log = g.log.filter { it.day != LocalDate.now() } + Entry(LocalDate.now(), v)))
            dialog = null
        }
    }
}

private fun nowLine(g: Goal, has: Boolean) = when (g.kind) {
    GoalKind.Weight -> if (has) "Your latest weigh-in" else "Log your weight to start the line"
    GoalKind.Screen -> if (has) "A day, over the last week" else "Fills in after two days of phone use"
    GoalKind.Walk -> if (has) "A day, over the last week" else "Fills in after two days of steps"
    GoalKind.Sleep -> if (has) "A night, over the last week" else "Fills in after two nights of sleep"
    GoalKind.Moves -> "In the last 7 days"
    GoalKind.Touch -> "In the last 7 days"
    GoalKind.Money -> if (g.from?.startsWith("debt:") == true) "Paid off so far" else "Put aside so far"
    GoalKind.Habit -> "Ticked off since you started"
    GoalKind.Number -> "So far"
    GoalKind.Steps -> ""
}

/** How you move the number yourself, if you do. */
private fun updateAction(g: Goal): Pair<String, String>? = when (g.kind) {
    GoalKind.Weight -> "Log weight" to "weight"
    GoalKind.Money -> "Update amount" to "amount"
    GoalKind.Number -> "Update" to "amount"
    else -> null
}

private fun axis(g: Goal, v: Float, u: Units): String = when (g.kind) {
    GoalKind.Habit -> "${v.toInt()}"
    GoalKind.Steps -> "${v.toInt()}"
    GoalKind.Money -> money(v, u.currency)
    else -> g.show(v, u)
}

@Composable
private fun Facts(rows: List<Pair<String, String>>) {
    val c = Stratas.colors
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        rows.forEach { (k, v) ->
            Row {
                Text(k, style = MaterialTheme.typography.bodyMedium, color = c.subtext, modifier = Modifier.width(72.dp))
                Text(v, style = MaterialTheme.typography.bodyMedium, color = c.text)
            }
        }
    }
}

@Composable
private fun SmallIcon(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, enabled: Boolean, onClick: () -> Unit) {
    val c = Stratas.colors
    Box(Modifier.size(34.dp).clip(CircleShape).clickable(enabled = enabled, onClick = onClick), contentAlignment = Alignment.Center) {
        Icon(icon, label, tint = if (enabled) c.subtext else c.subtext.copy(alpha = 0.3f), modifier = Modifier.size(18.dp))
    }
}

/** Set how much you have now, on a slider. */
@Composable
private fun AmountDialog(g: Goal, now: Float, u: Units, onDismiss: () -> Unit, onSave: (Float) -> Unit) {
    val c = Stratas.colors
    val top = remember { maxOf((g.target ?: now) * 1.5f, now * 1.5f, 10f) }
    val step = if (g.kind == GoalKind.Money) (com.l1tjais.stratas.money.niceStep(top) / 5f).coerceAtLeast(1f) else 1f
    var v by remember { mutableStateOf(now) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = c.card,
        title = { Text(if (g.kind == GoalKind.Money) "How much is put aside now?" else "Where are you now?", style = MaterialTheme.typography.titleLarge, color = c.text) },
        text = { ValueSlider(v, now, 0f..top, step, { g.show(it, u) }, { v = it }) },
        confirmButton = { AccentButton("Save", { onSave(v) }) },
        dismissButton = { TextButton(onDismiss) { Text("Cancel", color = c.subtext) } },
    )
}

/** When a step has waited a while: a smaller way in, or more time. Never guilt. */
@Composable
fun SmallerDialog(g: Goal, goals: Goals, onDone: () -> Unit) {
    val next = g.nextStep
    if (next == null) { androidx.compose.runtime.LaunchedEffect(Unit) { onDone() }; return }
    TextDialog(
        "A smaller step",
        "Or write your own",
        null,
        com.l1tjais.stratas.goals.smallerSteps(next.text),
    ) { t ->
        if (t != null) {
            val i = g.steps.indexOf(next)
            goals.update(g.copy(steps = g.steps.toMutableList().apply { add(i, Goal.newStep(t)) }))
        }
        onDone()
    }
}

/** A soft moment when you pass a quarter of the way, and when you get there. Each shows once. */
@Composable
fun Celebration(goals: Goals, g: Goal, r: com.l1tjais.stratas.goals.Reading, u: Units) {
    if (!r.hasData) return
    val quarter = (r.fraction * 4 + 0.001f).toInt().coerceIn(0, 4)
    if (quarter <= g.celebrated || quarter == 0) return
    val c = Stratas.colors
    val tint = g.tintColor
    val title = when (quarter) {
        1 -> "A quarter of the way there"
        2 -> "Halfway there"
        3 -> "Three quarters done"
        else -> "You reached it"
    }
    val line = when {
        g.kind == GoalKind.Steps -> "${g.steps.count { it.isDone }} steps done."
        r.start != null && r.now != null && g.kind != GoalKind.Habit -> "From ${g.show(r.start, u)} to ${g.show(r.now, u)}."
        r.now != null -> "${g.show(r.now, u)} so far."
        else -> null
    }
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(tint.copy(alpha = 0.16f)).padding(18.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            RisingSun(tint, Modifier.size(44.dp, 26.dp))
            Spacer(Modifier.width(12.dp))
            Column {
                Text(title, style = MaterialTheme.typography.titleMedium, color = c.text)
                line?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = c.subtext) }
            }
        }
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (quarter == 4) {
                MiniPill("Mark as reached", { goals.update(g.copy(celebrated = 4, finished = LocalDate.now())) })
                MiniPill("Keep going", { goals.update(g.copy(celebrated = 4)) }, filled = false)
            } else MiniPill("Thanks", { goals.update(g.copy(celebrated = quarter)) }, filled = false)
        }
    }
}
