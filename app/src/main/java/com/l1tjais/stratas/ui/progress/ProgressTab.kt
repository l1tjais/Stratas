package com.l1tjais.stratas.ui.progress

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material.icons.outlined.SelfImprovement
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.l1tjais.stratas.data.Answers
import com.l1tjais.stratas.data.Board
import com.l1tjais.stratas.data.Goal
import com.l1tjais.stratas.data.GoalKind
import com.l1tjais.stratas.data.Goals
import com.l1tjais.stratas.goals.Idea
import com.l1tjais.stratas.goals.Pace
import com.l1tjais.stratas.goals.Sources
import com.l1tjais.stratas.goals.Units
import com.l1tjais.stratas.goals.dueText
import com.l1tjais.stratas.goals.ideas
import com.l1tjais.stratas.goals.left
import com.l1tjais.stratas.goals.pace
import com.l1tjais.stratas.goals.read
import com.l1tjais.stratas.goals.show
import com.l1tjais.stratas.goals.stuck
import com.l1tjais.stratas.goals.words
import com.l1tjais.stratas.ui.AccentButton
import com.l1tjais.stratas.ui.InsightsBody
import com.l1tjais.stratas.ui.SectionLabel
import com.l1tjais.stratas.ui.SkyPhase
import com.l1tjais.stratas.ui.Stratas
import com.l1tjais.stratas.ui.StratasCard
import com.l1tjais.stratas.ui.home.LocalEnv
import com.l1tjais.stratas.ui.home.MiniPill
import com.l1tjais.stratas.ui.home.SkyPage
import com.l1tjais.stratas.ui.setup.ValueSlider
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/** Parts of the Progress tab you can hide. Goals always stay. */
enum class ProgressPart(val label: String, val line: String) {
    Ideas("Goal ideas", "Goals Stratas suggests from your answers"),
    Feel("How life feels", "A 1 to 10 check-in every two weeks"),
    Week("Your week", "One thing, habits, water, mood and phone, day by day"),
    Phone("Phone time details", "What Stratas learned about your phone use"),
}

private const val HIDDEN = "progress_hidden"

/**
 * Progress: your goals first, each with where you started, where you are, what's left and the next step.
 * Then how life feels over time, your week, and your phone time.
 */
@Composable
fun ProgressTab(board: Board, phase: SkyPhase, week: @Composable () -> Unit) {
    val context = LocalContext.current
    val env = LocalEnv.current
    val goals = remember { Goals.get(context) }
    val src = rememberSources()
    var openId by rememberSaveable { mutableStateOf(GoalNav.open.value) }
    if (GoalNav.open.value != null) { openId = GoalNav.open.value; GoalNav.open.value = null }
    var editor by remember { mutableStateOf<Triple<Goal?, Boolean, List<String>>?>(null) }
    var arranging by remember { mutableStateOf(false) }

    val screen = when {
        editor != null -> "edit"
        openId != null -> "goal"
        else -> "list"
    }
    AnimatedContent(screen, transitionSpec = { fadeIn(tween(250)) togetherWith fadeOut(tween(150)) }, label = "progress") { s ->
        when (s) {
            "edit" -> editor?.let { (g, isNew, ideas) ->
                GoalEditor(env.answers, g, isNew, ideas, onClose = { editor = null }) { saved ->
                    if (isNew) { goals.add(saved); openId = saved.id } else goals.update(saved)
                    editor = null
                }
            } ?: Box(Modifier.fillMaxSize())
            "goal" -> openId?.let { id -> GoalScreen(goals, src, id, onBack = { openId = null }, onEdit = { editor = Triple(it, false, emptyList()) }) } ?: Box(Modifier.fillMaxSize())
            else -> {
                val hidden = board.list(HIDDEN)
                val active = goals.active()
                SkyPage(
                    board, phase, kicker = summary(goals, src), title = "Progress",
                    action = { tint -> IconButton({ arranging = true }) { Icon(Icons.Outlined.Tune, "Arrange Progress", tint = tint) } },
                ) {
                    GoalList(goals, src, active, onOpen = { openId = it }, onNew = { editor = Triple(null, true, emptyList()) }, onIdea = { editor = Triple(it.goal, true, it.steps) }, showIdeas = ProgressPart.Ideas.name !in hidden)
                    if (ProgressPart.Feel.name !in hidden) FeelCard(goals, env.answers)
                    if (ProgressPart.Week.name !in hidden) week()
                    if (ProgressPart.Phone.name !in hidden) {
                        Spacer(Modifier.height(4.dp))
                        SectionLabel("Phone time")
                        InsightsBody()
                    }
                }
            }
        }
    }
    if (arranging) ArrangeDialog(board, goals) { arranging = false }
}

/** A line of real numbers for the top of the page, like "2 GOALS · 3 STEPS THIS WEEK". */
private fun summary(goals: Goals, src: Sources): String? {
    val active = goals.active()
    if (active.isEmpty()) return null
    val weekAgo = LocalDate.now().minusDays(7)
    val steps = goals.all().sumOf { g -> g.steps.count { it.done?.isAfter(weekAgo) == true } }
    val onTrack = active.count { g -> g.pace(src.read(g)).let { it == Pace.OnTrack || it == Pace.Ahead || it == Pace.Reached } }
    return buildList {
        add("${active.size} ${if (active.size == 1) "GOAL" else "GOALS"}")
        if (steps > 0) add("$steps ${if (steps == 1) "STEP" else "STEPS"} THIS WEEK")
        if (onTrack > 0) add("$onTrack ON TRACK")
    }.joinToString(" · ")
}

@Composable
private fun ColumnScope.GoalList(goals: Goals, src: Sources, active: List<Goal>, onOpen: (String) -> Unit, onNew: () -> Unit, onIdea: (Idea) -> Unit, showIdeas: Boolean) {
    val c = Stratas.colors
    val env = LocalEnv.current
    val ideas = src.ideas(goals, env.insights?.apps?.firstOrNull { it.distracting }?.label)
    var ideasOpen by rememberSaveable { mutableStateOf(false) }
    val paused = goals.all().filter { it.paused && it.finished == null }
    val reached = goals.all().filter { it.finished != null }

    if (active.isEmpty()) {
        StratasCard {
            SectionLabel("Your goals", Icons.Outlined.Flag, c.accent)
            Spacer(Modifier.height(10.dp))
            Text("Where do you want to be?", style = MaterialTheme.typography.headlineSmall, color = c.text)
            Spacer(Modifier.height(6.dp))
            Text(
                "A goal has a start, a target and a date. Stratas breaks it into small steps, puts the next one on Today, and shows how far you've come.",
                style = MaterialTheme.typography.bodyMedium, color = c.subtext,
            )
            if (ideas.isEmpty()) {
                Spacer(Modifier.height(14.dp))
                AccentButton("Make a goal", onNew)
            }
        }
        if (ideas.isNotEmpty()) {
            SectionLabel("Ideas from your answers", Icons.Outlined.Lightbulb)
            ideas.forEach { IdeaCard(it) { onIdea(it) } }
            AddRow("Something else", onNew)
        }
    } else {
        active.forEach { g -> androidx.compose.runtime.key(g.id) { GoalCard(goals, src, g) { onOpen(g.id) } } }
        AddRow("New goal", onNew)
        if (showIdeas && ideas.isNotEmpty()) {
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).clickable { ideasOpen = !ideasOpen }.padding(horizontal = 6.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Outlined.Lightbulb, null, tint = c.subtext, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("${ideas.size} more ${if (ideas.size == 1) "idea" else "ideas"} from your answers", style = MaterialTheme.typography.bodyMedium, color = c.subtext, modifier = Modifier.weight(1f))
                Icon(if (ideasOpen) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore, null, tint = c.subtext)
            }
            AnimatedVisibility(ideasOpen) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) { ideas.forEach { IdeaCard(it) { onIdea(it) } } }
            }
        }
    }
    if (paused.isNotEmpty()) Folded("Paused", paused, src, onOpen)
    if (reached.isNotEmpty()) Folded("Reached", reached, src, onOpen)
}

@Composable
private fun AddRow(text: String, onClick: () -> Unit) {
    val c = Stratas.colors
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).border(1.dp, c.chip, RoundedCornerShape(22.dp)).clickable(onClick = onClick).padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        Icon(Icons.Outlined.Add, null, tint = c.accent, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(8.dp))
        Text(text, style = MaterialTheme.typography.titleSmall, color = c.accent)
    }
}

/** One goal on the Progress tab: how far, what's left, and the next step to tick. */
@Composable
fun GoalCard(goals: Goals, src: Sources, g: Goal, compact: Boolean = false, onOpen: () -> Unit) {
    val env = LocalEnv.current
    val c = Stratas.colors
    val u = Units.of(env.answers)
    val tint = g.tintColor
    val r = src.read(g)
    val pace = g.pace(r)
    var cheer by remember { mutableIntStateOf(0) }
    var smaller by remember { mutableStateOf(false) }
    val quarter = if (r.hasData) (r.fraction * 4 + 0.001f).toInt().coerceIn(0, 4) else 0

    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(c.card).border(1.dp, c.line, RoundedCornerShape(28.dp))
            .clickable(onClick = onOpen).padding(20.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f)) { SectionLabel(g.kind.label, Icons.Outlined.Flag, tint) }
            when {
                quarter > g.celebrated -> Tag(if (quarter == 4) "Reached!" else if (quarter == 2) "Halfway" else "${quarter * 25}%", tint)
                else -> pace.words()?.let { Tag(it, if (pace == Pace.Behind) c.subtext else tint) }
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(g.title, style = MaterialTheme.typography.titleLarge, color = c.text, maxLines = 2, overflow = TextOverflow.Ellipsis)
        Spacer(Modifier.height(4.dp))
        val now = when {
            g.kind == GoalKind.Steps -> if (g.steps.isEmpty()) "No steps yet" else "${g.steps.count { it.isDone }} of ${g.steps.size} steps done"
            r.hasData && r.now != null -> "Now ${g.show(r.now, u)}"
            g.kind == GoalKind.Weight -> "Log your weight to start the line"
            g.kind == GoalKind.Screen -> if (env.access) "Fills in after two days of phone use" else "Allow usage access to fill this in"
            g.kind == GoalKind.Walk -> "Fills in after two days of steps"
            g.kind == GoalKind.Sleep -> "Fills in after two nights of sleep"
            else -> null
        }
        Text(listOfNotNull(now, g.left(r, u)).joinToString(" · "), style = MaterialTheme.typography.bodyMedium, color = c.subtext)
        Spacer(Modifier.height(14.dp))
        GoalBar(
            r, tint,
            r.start?.takeIf { g.kind != GoalKind.Steps && g.kind != GoalKind.Habit }?.let { "From ${g.show(it, u)}" },
            r.target?.takeIf { g.kind != GoalKind.Steps }?.let { "Goal ${g.show(it, u)}" } ?: g.dueText(),
        )
        if (g.kind != GoalKind.Steps) g.dueText()?.let {
            Spacer(Modifier.height(2.dp))
            Text(it, style = MaterialTheme.typography.bodySmall, color = c.subtext)
        }
        if (compact) return@Column
        val next = g.nextStep
        if (next != null) {
            Spacer(Modifier.height(14.dp))
            SectionLabel("Next step")
            Spacer(Modifier.height(4.dp))
            StepRow(next, tint, highlight = true) { cheer++; tickStep(goals, env.days, g, next) }
            Cheer(cheer, tint)
            if (g.stuck() || pace == Pace.Behind) {
                Spacer(Modifier.height(10.dp))
                Text("This one has waited a while. That's okay. Want a smaller way in?", style = MaterialTheme.typography.bodySmall, color = c.subtext)
                Spacer(Modifier.height(8.dp))
                MiniPill("Make it smaller", { smaller = true }, filled = false)
            }
        } else {
            Cheer(cheer, tint)
            Spacer(Modifier.height(12.dp))
            Text(
                if (g.steps.isEmpty()) "Add a first small step, and it shows up here." else "All steps done. Add the next one when you're ready.",
                style = MaterialTheme.typography.bodySmall, color = c.subtext,
            )
        }
    }
    if (smaller) SmallerDialog(g, goals) { smaller = false }
}

@Composable
private fun IdeaCard(idea: Idea, onClick: () -> Unit) {
    val env = LocalEnv.current
    val c = Stratas.colors
    val u = Units.of(env.answers)
    val g = idea.goal
    val tint = g.tintColor
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(c.card).border(1.dp, c.line, RoundedCornerShape(24.dp)).clickable(onClick = onClick).padding(18.dp),
    ) {
        SectionLabel(g.kind.label, Icons.Outlined.Flag, tint)
        Spacer(Modifier.height(8.dp))
        Text(g.title, style = MaterialTheme.typography.titleMedium, color = c.text)
        Spacer(Modifier.height(4.dp))
        val range = if (g.start != null && g.target != null && g.kind != GoalKind.Habit) "${g.show(g.start, u)} to ${g.show(g.target, u)}" else null
        Text(listOfNotNull(range, g.dueText()).joinToString(" · "), style = MaterialTheme.typography.bodyMedium, color = c.subtext)
        Spacer(Modifier.height(4.dp))
        Text(idea.reason, style = MaterialTheme.typography.bodySmall, color = c.subtext)
        Spacer(Modifier.height(12.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("${idea.steps.size} first steps ready", style = MaterialTheme.typography.bodySmall, color = tint, modifier = Modifier.weight(1f))
            MiniPill("Look and add", onClick)
        }
    }
}

@Composable
private fun Folded(title: String, list: List<Goal>, src: Sources, onOpen: (String) -> Unit) {
    val c = Stratas.colors
    val u = Units.of(LocalEnv.current.answers)
    var open by rememberSaveable(title) { mutableStateOf(false) }
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).clickable { open = !open }.padding(horizontal = 6.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("$title (${list.size})", style = MaterialTheme.typography.bodyMedium, color = c.subtext, modifier = Modifier.weight(1f))
        Icon(if (open) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore, null, tint = c.subtext)
    }
    AnimatedVisibility(open) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            list.forEach { g ->
                val r = src.read(g)
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(c.card).clickable { onOpen(g.id) }.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(g.title, style = MaterialTheme.typography.titleSmall, color = c.text)
                        g.finished?.let { Text("Reached on ${it.format(java.time.format.DateTimeFormatter.ofPattern("MMM d"))}" + (r.now?.takeIf { r.hasData && g.kind != GoalKind.Steps }?.let { " at ${g.show(it, u)}" } ?: ""), style = MaterialTheme.typography.bodySmall, color = c.subtext) }
                    }
                    Text("${(r.fraction * 100).toInt()}%", style = MaterialTheme.typography.titleSmall, color = g.tintColor)
                }
            }
        }
    }
}

// ---------- How life feels ----------

private val parts = listOf("phone" to "Phone habits", "life" to "Life overall", "health" to "Health", "money" to "Money", "people" to "People")

/** Your 1 to 10 answers from setup as the start, and a check-in every two weeks to see them move. */
@Composable
private fun FeelCard(goals: Goals, a: Answers) {
    val c = Stratas.colors
    val shown = parts.filter { (k, _) -> a.int("rating_$k") != null }
    if (shown.isEmpty()) return
    val checks = goals.checkIns()
    val last = checks.lastOrNull()
    val due = last == null || ChronoUnit.DAYS.between(last.first, LocalDate.now()) >= 14
    var open by remember { mutableStateOf(false) }
    StratasCard {
        SectionLabel("How life feels", Icons.Outlined.SelfImprovement, c.accent)
        Spacer(Modifier.height(12.dp))
        shown.forEach { (k, label) ->
            val history = listOfNotNull(a.int("rating_$k")) + checks.mapNotNull { it.second[k] }
            Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(label, style = MaterialTheme.typography.bodyMedium, color = c.text, modifier = Modifier.weight(1f))
                Text(history.takeLast(4).joinToString("  →  "), style = MaterialTheme.typography.titleSmall, color = c.text)
                val diff = history.last() - history.first()
                if (history.size > 1 && diff != 0) {
                    Spacer(Modifier.width(8.dp))
                    Tag(if (diff > 0) "+$diff" else "$diff", if (diff > 0) Stratas.colors.accent else c.subtext)
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(
            if (last == null) "From setup, out of 10. Check in every two weeks to see how it moves."
            else if (due) "Two weeks since your last check-in. How do things feel now?"
            else "Next check-in in ${14 - ChronoUnit.DAYS.between(last.first, LocalDate.now())} days.",
            style = MaterialTheme.typography.bodySmall, color = c.subtext,
        )
        if (due) {
            Spacer(Modifier.height(12.dp))
            MiniPill("Check in, 1 minute", { open = true })
        }
    }
    if (open) CheckInDialog(shown, a, last?.second) { result -> result?.let { goals.checkIn(it) }; open = false }
}

@Composable
private fun CheckInDialog(shown: List<Pair<String, String>>, a: Answers, last: Map<String, Int>?, onDone: (Map<String, Int>?) -> Unit) {
    val c = Stratas.colors
    val values = remember { mutableStateMapOf<String, Float>() }
    AlertDialog(
        onDismissRequest = { onDone(null) },
        containerColor = c.card,
        title = { Text("How do things feel now?", style = MaterialTheme.typography.titleLarge, color = c.text) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                shown.forEach { (k, label) ->
                    val before = last?.get(k) ?: a.int("rating_$k") ?: 5
                    Text(label, style = MaterialTheme.typography.titleSmall, color = c.text)
                    ValueSlider(values[k], before.toFloat(), 1f..10f, 1f, { "${it.toInt()} / 10" }, { values[k] = it }, detail = { "Last time: $before" })
                }
            }
        },
        confirmButton = { AccentButton("Save", { onDone(shown.associate { (k, _) -> k to (values[k] ?: (last?.get(k) ?: a.int("rating_$k") ?: 5).toFloat()).toInt() }) }) },
        dismissButton = { TextButton({ onDone(null) }) { Text("Later", color = c.subtext) } },
    )
}


// ---------- Arranging ----------

@Composable
private fun ArrangeDialog(board: Board, goals: Goals, onDone: () -> Unit) {
    val c = Stratas.colors
    val hidden = board.list(HIDDEN)
    val active = goals.active()
    AlertDialog(
        onDismissRequest = onDone,
        containerColor = c.card,
        title = { Text("Arrange Progress", style = MaterialTheme.typography.titleLarge, color = c.text) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                if (active.size > 1) {
                    SectionLabel("Goal order")
                    active.forEachIndexed { i, g ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(g.title, style = MaterialTheme.typography.bodyMedium, color = c.text, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            IconButton({ goals.move(g.id, -1) }, enabled = i > 0) { Icon(Icons.Outlined.ArrowUpward, "Move up", tint = if (i > 0) c.text else c.subtext.copy(alpha = 0.3f)) }
                            IconButton({ goals.move(g.id, 1) }, enabled = i < active.lastIndex) { Icon(Icons.Outlined.ArrowDownward, "Move down", tint = if (i < active.lastIndex) c.text else c.subtext.copy(alpha = 0.3f)) }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                }
                SectionLabel("Show on this page")
                ProgressPart.entries.forEach { p ->
                    val on = p.name !in hidden
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                        Column(Modifier.weight(1f)) {
                            Text(p.label, style = MaterialTheme.typography.titleSmall, color = c.text)
                            Text(p.line, style = MaterialTheme.typography.bodySmall, color = c.subtext)
                        }
                        Switch(
                            on, { board.setList(HIDDEN, if (it) hidden - p.name else hidden + p.name) },
                            colors = SwitchDefaults.colors(checkedThumbColor = c.onAccent, checkedTrackColor = c.accent, uncheckedTrackColor = c.chip, uncheckedBorderColor = c.chip),
                        )
                    }
                }
            }
        },
        confirmButton = { AccentButton("Done", onDone) },
    )
}
