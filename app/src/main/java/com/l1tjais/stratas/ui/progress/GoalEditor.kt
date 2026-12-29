package com.l1tjais.stratas.ui.progress

import androidx.compose.ui.graphics.luminance
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.l1tjais.stratas.data.Answers
import com.l1tjais.stratas.data.Goal
import com.l1tjais.stratas.data.GoalKind
import com.l1tjais.stratas.data.Q
import com.l1tjais.stratas.goals.Units
import com.l1tjais.stratas.goals.hours
import com.l1tjais.stratas.goals.weightText
import com.l1tjais.stratas.ui.AccentButton
import com.l1tjais.stratas.ui.SoftButton
import com.l1tjais.stratas.ui.Stratas
import com.l1tjais.stratas.ui.home.Tint
import com.l1tjais.stratas.ui.home.money
import com.l1tjais.stratas.ui.setup.ChoiceRow
import com.l1tjais.stratas.ui.setup.Pills
import com.l1tjais.stratas.ui.setup.Question
import com.l1tjais.stratas.ui.setup.TextAnswer
import com.l1tjais.stratas.ui.setup.ValueSlider
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale
import kotlin.math.max

/**
 * Make a goal or change one. [start] is a goal to begin from (a suggestion, or the goal being changed);
 * null starts with picking what kind of goal it is. [stepIdeas] are offered as first steps for new goals.
 */
@Composable
fun GoalEditor(answers: Answers, start: Goal?, isNew: Boolean, stepIdeas: List<String>, onClose: () -> Unit, onSave: (Goal) -> Unit) {
    val c = Stratas.colors
    val u = Units.of(answers)
    var kind by remember { mutableStateOf(start?.kind) }
    var title by remember { mutableStateOf(start?.title ?: "") }
    var from by remember { mutableStateOf(start?.start) }
    var to by remember { mutableStateOf(start?.target) }
    var unit by remember { mutableStateOf(start?.unit ?: "") }
    var habit by remember { mutableStateOf(start?.habit) }
    var due by remember { mutableStateOf(start?.due) }
    var why by remember { mutableStateOf(start?.why ?: "") }
    var tint by remember { mutableStateOf(start?.tint) }
    val picked = remember { mutableStateListOf<String>().apply { addAll(stepIdeas) } }
    var own by remember { mutableStateOf("") }
    var titleKey by remember { mutableStateOf(0) }
    BackHandler(onBack = onClose)
    // No sky on this screen: the clock and icons follow the page.
    androidx.compose.runtime.SideEffect { com.l1tjais.stratas.ui.home.TopBar.pale = c.background.luminance() > 0.5f }

    Column(Modifier.fillMaxSize().background(c.background).windowInsetsPadding(WindowInsets.safeDrawing).imePadding()) {
        Row(Modifier.fillMaxWidth().padding(start = 18.dp, end = 6.dp, top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(if (isNew) "New goal" else "Change goal", style = MaterialTheme.typography.headlineSmall, color = c.text, modifier = Modifier.weight(1f))
            IconButton(onClose) { Icon(Icons.Outlined.Close, "Close", tint = c.subtext) }
        }
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 18.dp).padding(top = 8.dp, bottom = 24.dp + com.l1tjais.stratas.ui.home.LocalBarSpace.current),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (isNew && start?.from == null) Question("What kind of goal?", "Pick the one that fits. Numbers fill in by themselves where they can.") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    GoalKind.entries.forEach { k ->
                        ChoiceRow(k.label, k.line, kind == k) {
                            if (kind != k) {
                                kind = k
                                val d = defaults(k, answers)
                                from = d.first; to = d.second; habit = null
                            }
                        }
                    }
                }
            }
            val k = kind ?: return@Column
            androidx.compose.runtime.key(titleKey) {
                Question("Name it", "Short and clear, like \"Reach 80 kg\" or \"Read 6 books\".") {
                    TextAnswer(title, { title = it }, placeholder(k))
                }
            }
            when (k) {
                GoalKind.Weight -> {
                    val f = if (u.metric) 1f else 2.20462f
                    val center = remember { (from ?: 75f) }
                    Question("Where you start", "Your weight now. New weigh-ins fill in the rest.") {
                        ValueSlider(from?.times(f), center * f, (center - 40f) * f..(center + 40f) * f, 0.5f, { weightText(it / f, u) }, { from = it / f })
                    }
                    // Never lower than a healthy weight for your height.
                    val floor = com.l1tjais.stratas.health.healthyMinKg(answers.float(Q.HEIGHT))
                    val lo = maxOf(center - 40f, floor)
                    Question("Where you want to be", "Stratas won't go below ${weightText(floor, u)}, the low end of a healthy weight for your height.") {
                        ValueSlider(to?.coerceAtLeast(lo)?.times(f), (from ?: center).coerceAtLeast(lo) * f, lo * f..maxOf(center + 40f, lo + 10f) * f, 0.5f, { weightText(it / f, u) }, { to = (it / f).coerceAtLeast(floor) },
                            detail = { v -> from?.let { s -> val w = kotlin.math.abs(v / f - s); if (w < 0.25f) "" else "${weightText(w, u)} ${if (v / f < s) "less" else "more"}, about ${com.l1tjais.stratas.health.gentleWeeks(s, v / f)} weeks at a gentle pace" } ?: "" })
                    }
                }
                GoalKind.Screen -> {
                    Question("Where you start", "Hours a day now. Stratas checks the real number for you.") {
                        ValueSlider(from, 4f, 0.5f..12f, 0.25f, { "${hours(it)} a day" }, { from = it })
                    }
                    Question("Where you want to be") {
                        ValueSlider(to, 2f, 0.25f..10f, 0.25f, { "${hours(it)} a day" }, { to = it },
                            detail = { v -> from?.let { s -> if (s > v) "${hours((s - v) * 7)} back each week" else "That's not less than now" } ?: "" })
                    }
                }
                GoalKind.Walk -> {
                    Question("Where you start", "Steps a day now. Your phone fills in the real number.") {
                        ValueSlider(from, 5000f, 0f..25000f, 250f, { "${com.l1tjais.stratas.health.stepsWords(it.toInt())} steps" }, { from = it })
                    }
                    Question("Where you want to be") {
                        ValueSlider(to, (answers.int(Q.STEPS_GOAL) ?: 8000).toFloat(), 1000f..25000f, 250f, { "${com.l1tjais.stratas.health.stepsWords(it.toInt())} steps" }, { to = it })
                    }
                }
                GoalKind.Sleep -> {
                    Question("Where you start", "Hours a night now. Your nights fill in the real number.") {
                        ValueSlider(from, 6.5f, 3f..11f, 0.25f, { "${hours(it)} a night" }, { from = it })
                    }
                    Question("Where you want to be") {
                        ValueSlider(to, answers.float(Q.SLEEP_GOAL) ?: 8f, 5f..10f, 0.25f, { "${hours(it)} a night" }, { to = it })
                    }
                }
                GoalKind.Moves -> {
                    Question("Where you start", "Workouts in a normal week now.") {
                        ValueSlider(from ?: 0f, 0f, 0f..14f, 1f, { "${it.toInt()} a week" }, { from = it })
                    }
                    Question("Where you want to be") {
                        ValueSlider(to, 3f, 1f..14f, 1f, { "${it.toInt()} a week" }, { to = it })
                    }
                }
                GoalKind.Touch -> {
                    Question("Where you start", "Times a week you're in touch with people who matter now. Logging it on the People page fills in the rest.") {
                        ValueSlider(from ?: 0f, 0f, 0f..14f, 1f, { "${it.toInt()} a week" }, { from = it })
                    }
                    Question("Where you want to be") {
                        ValueSlider(to, 3f, 1f..14f, 1f, { "${it.toInt()} a week" }, { to = it })
                    }
                }
                GoalKind.Money -> {
                    // Scaled to the currency, so 5.000 lei or 50.000 kr fit as well as 1.000 €.
                    val (top, step) = remember { com.l1tjais.stratas.ui.money.moneyRange(u.currency, 5000f, maxOf((to ?: 0f) * 2f, (from ?: 0f) * 2f, (answers.float(Q.SAVE_GOAL) ?: 0f) * 24f)) }
                    Question("Already put aside", "Leave it at zero to start fresh.") {
                        ValueSlider(from ?: 0f, 0f, 0f..top, step, { money(it, u.currency) }, { from = it })
                    }
                    Question("How much in total") {
                        ValueSlider(to, top / 5, step..top, step, { money(it, u.currency) }, { to = it })
                    }
                }
                GoalKind.Habit -> {
                    val habits = (answers.list(Q.HABITS_BUILD) + listOfNotNull(habit)).distinct()
                    Question("Which habit?", "Ticks on Today count toward it.") {
                        if (habits.isNotEmpty()) Pills(habits, { it == habit }) { habit = it; if (title.isBlank()) { title = "$it on ${(to ?: 20f).toInt()} days"; titleKey++ } }
                        Spacer(Modifier.height(10.dp))
                        TextAnswer(null, { habit = it.trim().ifEmpty { null } }, if (habits.isEmpty()) "Like: walk, read, stretch" else "Or a new one")
                    }
                    Question("On how many days?") {
                        ValueSlider(to, 20f, 5f..120f, 1f, { "${it.toInt()} days" }, { to = it })
                    }
                }
                GoalKind.Number -> {
                    Question("What do you count?", "Like books, km, gym sessions, pages.") {
                        TextAnswer(unit, { unit = it.trim() }, "books")
                    }
                    val top = remember { max(100f, (to ?: 0f) * 2f) }
                    Question("Where you start") { ValueSlider(from ?: 0f, 0f, 0f..top, 1f, { "${it.toInt()} $unit".trim() }, { from = it }) }
                    Question("Where you want to be") { ValueSlider(to, 10f, 1f..top, 1f, { "${it.toInt()} $unit".trim() }, { to = it }) }
                }
                GoalKind.Steps -> Unit
            }
            Question("By when?", "A date makes it real. Stratas shows if you're on track, never to make you feel bad.") {
                val weeks = due?.let { ChronoUnit.WEEKS.between(LocalDate.now(), it).toFloat().coerceIn(1f, 52f) }
                ValueSlider(
                    weeks, 12f, 1f..52f, 1f,
                    { w -> if (w.toInt() == 1) "In 1 week" else "In ${w.toInt()} weeks" },
                    { due = LocalDate.now().plusWeeks(it.toLong()) },
                    detail = { w -> LocalDate.now().plusWeeks(w.toLong()).format(DateTimeFormatter.ofPattern("EEEE, MMM d", Locale.getDefault())) },
                    onClear = { due = null },
                )
            }
            if (isNew && (stepIdeas.isNotEmpty() || k == GoalKind.Steps || start == null)) {
                Question("First steps", "Small things you can do this week. Keep the ones you like. You can add more later.") {
                    val all = (stepIdeas + picked).distinct()
                    if (all.isNotEmpty()) Pills(all, { it in picked }) { if (it in picked) picked.remove(it) else picked.add(it) }
                    Spacer(Modifier.height(10.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.weight(1f)) { androidx.compose.runtime.key(picked.size) { TextAnswer(own, { own = it }, "Add your own step") } }
                        if (own.isNotBlank()) {
                            Spacer(Modifier.size(8.dp))
                            SoftButton("Add", { picked.add(own.trim()); own = "" })
                        }
                    }
                }
            }
            Question("Why it matters", "On hard days, this is what you'll see.") {
                TextAnswer(why, { why = it }, "In your words", singleLine = false)
            }
            Question("Color") {
                Row(Modifier.fillMaxWidth()) {
                    Tint.entries.forEach { t ->
                        val on = (tint ?: Goal(title = "", kind = k).defaultTint.name) == t.name
                        Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                            Box(
                                Modifier.size(34.dp).clip(CircleShape).background(t.color)
                                    .then(if (on) Modifier.border(3.dp, c.text, CircleShape) else Modifier)
                                    .clickable { tint = t.name },
                            )
                        }
                    }
                }
            }
            val ready = title.isNotBlank() && when (k) {
                GoalKind.Steps -> true
                GoalKind.Habit -> habit != null && to != null
                else -> from != null && to != null
            }
            if (!ready) Text(
                when {
                    title.isBlank() -> "Give it a name to save it."
                    k == GoalKind.Habit -> "Pick a habit and a number of days."
                    else -> "Set where you start and where you want to be."
                },
                style = MaterialTheme.typography.bodySmall, color = c.subtext, modifier = Modifier.padding(horizontal = 6.dp),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                AccentButton(if (isNew) "Add goal" else "Save", {
                    if (!ready) return@AccentButton
                    val steps = if (isNew) (picked + listOfNotNull(own.trim().takeIf { it.isNotEmpty() })).distinct().map { Goal.newStep(it) } else start?.steps ?: emptyList()
                    val base = start ?: Goal(title = title, kind = k)
                    // A new habit typed here joins your habits, so it can be ticked off on Today and Your day.
                    val h = habit
                    if (k == GoalKind.Habit && h != null && h !in answers.list(Q.HABITS_BUILD)) answers.setList(Q.HABITS_BUILD, answers.list(Q.HABITS_BUILD) + h)
                    onSave(
                        base.copy(
                            title = title.trim(), kind = k,
                            start = if (k == GoalKind.Habit || k == GoalKind.Steps) 0f else from, target = if (k == GoalKind.Steps) null else to,
                            unit = unit, habit = if (k == GoalKind.Habit) habit else null, due = due,
                            why = why.trim().ifEmpty { null }, tint = tint, steps = steps,
                            // A new number or money goal remembers where it started as its first entry.
                            log = if (isNew && (k == GoalKind.Money || k == GoalKind.Number) && from != null) listOf(com.l1tjais.stratas.data.Entry(LocalDate.now(), from!!)) else base.log,
                        ),
                    )
                })
                SoftButton("Cancel", onClose)
            }
        }
    }
}

private fun placeholder(k: GoalKind) = when (k) {
    GoalKind.Weight -> "Reach 80 kg"
    GoalKind.Screen -> "Phone time down to 2h a day"
    GoalKind.Walk -> "8,000 steps a day"
    GoalKind.Sleep -> "Sleep 8 hours a night"
    GoalKind.Moves -> "3 workouts a week"
    GoalKind.Touch -> "See or call someone 3 times a week"
    GoalKind.Money -> "Save for a trip"
    GoalKind.Habit -> "Walk on 20 days"
    GoalKind.Number -> "Read 6 books"
    GoalKind.Steps -> "Find a new job"
}

/** Sensible starting numbers for a new goal, from your answers where there are some. */
private fun defaults(k: GoalKind, a: Answers): Pair<Float?, Float?> = when (k) {
    GoalKind.Weight -> a.float(Q.WEIGHT) to a.float(Q.GOAL_WEIGHT)
    GoalKind.Screen -> a.float(Q.SCREEN_NOW) to a.float(Q.SCREEN_GOAL)
    GoalKind.Walk -> null to a.int(Q.STEPS_GOAL)?.toFloat()
    GoalKind.Sleep -> null to a.float(Q.SLEEP_GOAL)
    GoalKind.Moves -> 0f to 3f
    GoalKind.Touch -> 0f to 3f
    GoalKind.Money -> 0f to a.float(Q.SAVE_GOAL)?.times(3)
    GoalKind.Habit -> 0f to 20f
    GoalKind.Number -> 0f to null
    GoalKind.Steps -> null to null
}
