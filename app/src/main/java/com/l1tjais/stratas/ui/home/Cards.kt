package com.l1tjais.stratas.ui.home

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.outlined.Cake
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material.icons.outlined.SentimentDissatisfied
import androidx.compose.material.icons.outlined.SentimentNeutral
import androidx.compose.material.icons.outlined.SentimentSatisfied
import androidx.compose.material.icons.outlined.SentimentVeryDissatisfied
import androidx.compose.material.icons.outlined.SentimentVerySatisfied
import androidx.compose.material.icons.outlined.WaterDrop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.l1tjais.stratas.data.Answers
import com.l1tjais.stratas.data.Days
import com.l1tjais.stratas.data.Q
import com.l1tjais.stratas.learn.Insights
import com.l1tjais.stratas.learn.UsageInsights
import com.l1tjais.stratas.ui.AccentButton
import com.l1tjais.stratas.ui.SectionLabel
import com.l1tjais.stratas.ui.Stratas
import com.l1tjais.stratas.ui.duration
import com.l1tjais.stratas.ui.progress.GoalsBody
import com.l1tjais.stratas.ui.setup.TextAnswer
import com.l1tjais.stratas.ui.setup.metric
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.util.Locale
import kotlin.math.roundToInt

/** What every card can reach: your answers, your days, what Stratas learned, and ways to move around. */
class Env(
    val answers: Answers,
    val days: Days,
    val access: Boolean,
    val insights: Insights?,
    /** True once Stratas has finished looking at phone use, even if it found nothing. */
    val loaded: Boolean,
    val onEditAnswers: () -> Unit,
    val onAllowUsage: () -> Unit,
    val openTab: (Tab) -> Unit,
    val close: () -> Unit,
)

val LocalEnv = compositionLocalOf<Env> { error("No Env") }

/** A dashboard card: rounded, its own color on the icon, and the same height as its neighbour. */
@Composable
fun DashCard(kind: CardKind, tint: Tint, modifier: Modifier = Modifier, onClick: (() -> Unit)? = null, content: @Composable ColumnScope.() -> Unit) {
    val c = Stratas.colors
    Column(
        modifier
            .clip(RoundedCornerShape(28.dp))
            .background(c.card)
            .border(1.dp, c.line, RoundedCornerShape(28.dp))
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(18.dp),
    ) {
        CompositionLocalProvider(LocalTint provides tint.color) {
            SectionLabel(kind.title, kind.icon, color = tint.color)
            Spacer(Modifier.height(12.dp))
            content()
        }
    }
}

val LocalTint = compositionLocalOf { Color.Unspecified }

/** The body of a card. [wide] cards have room for a bit more. */
@Composable
fun ColumnScope.CardBody(kind: CardKind, wide: Boolean) {
    when (kind) {
        CardKind.Day -> DayBody(wide)
        CardKind.ScreenTime -> ScreenTimeBody(wide)
        CardKind.Instead -> InsteadBody(wide)
        CardKind.Goal -> GoalBody(wide)
        CardKind.Goals -> GoalsBody(wide)
        CardKind.Learning -> LearningBody(wide)
        CardKind.Habits -> HabitsBody(wide)
        CardKind.Water -> WaterBody(wide)
        CardKind.Weight -> WeightBody(wide)
        CardKind.Money -> MoneyBody(wide)
        CardKind.People -> PeopleBody(wide)
        CardKind.Plans -> PlansBody(wide)
        CardKind.Mood -> MoodBody(wide)
    }
}

/** Where a tap on the whole card goes, if anywhere. */
fun CardKind.tapTarget(): Tab? = when (this) {
    CardKind.Learning, CardKind.ScreenTime, CardKind.Goals -> Tab.Progress
    else -> null
}

// ---------- Small building blocks ----------

@Composable
fun Big(text: String) = Text(text, style = MaterialTheme.typography.headlineSmall, color = Stratas.colors.text, maxLines = 2, overflow = TextOverflow.Ellipsis)

@Composable
fun Small(text: String, maxLines: Int = 3) =
    Text(text, style = MaterialTheme.typography.bodyMedium, color = Stratas.colors.subtext, maxLines = maxLines, overflow = TextOverflow.Ellipsis)

/** A compact pill button that fits in a half-width card. */
@Composable
fun MiniPill(text: String, onClick: () -> Unit, filled: Boolean = true) {
    val c = Stratas.colors
    val tint = LocalTint.current.takeOrElse(c.accent)
    Box(
        Modifier
            .clip(RoundedCornerShape(50))
            .background(if (filled) tint else c.chip)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
    ) {
        Text(
            text,
            style = MaterialTheme.typography.labelLarge.copy(fontSize = MaterialTheme.typography.bodyMedium.fontSize),
            color = if (filled) onTint(tint) else c.text,
            maxLines = 1,
        )
    }
}

fun Color.takeOrElse(other: Color) = if (this == Color.Unspecified) other else this
fun onTint(color: Color) = if (color.luminance() > 0.45f) Color(0xFF33292B) else Color.White

/** An honest empty state: what this card will show, and how to fill it. */
@Composable
fun ColumnScope.Empty(line: String, action: String, onClick: () -> Unit) {
    Small(line, 4)
    Spacer(Modifier.height(12.dp))
    Spacer(Modifier.weight(1f))
    MiniPill(action, onClick)
}

/** A thin rounded bar that fills up. */
@Composable
fun Bar(fraction: Float, color: Color, modifier: Modifier = Modifier) {
    val f by animateFloatAsState(fraction.coerceIn(0f, 1f), tween(900), label = "bar")
    val track = Stratas.colors.chip
    Canvas(modifier.fillMaxWidth().height(8.dp)) {
        val y = size.height / 2
        drawLine(track, Offset(y, y), Offset(size.width - y, y), size.height, StrokeCap.Round)
        if (f > 0f) drawLine(color, Offset(y, y), Offset(y + (size.width - 2 * y) * f, y), size.height, StrokeCap.Round)
    }
}

// ---------- The cards ----------

@Composable
private fun ColumnScope.ScreenTimeBody(wide: Boolean) {
    val env = LocalEnv.current
    val c = Stratas.colors
    val tint = LocalTint.current
    val goalH = env.answers.float(Q.SCREEN_GOAL)
    val ins = env.insights
    when {
        !env.access -> Empty("See your real phone time here, next to your goal.", "Allow", env.onAllowUsage)
        ins == null -> Small(if (env.loaded) "Not enough phone use to show yet." else "Counting…")
        else -> {
            val today = ins.today?.screenMs ?: 0L
            val goal = goalH?.let { (it * 3_600_000).toLong() }
            Big(duration(today))
            Small(if (goal != null) "of ${duration(goal)} today" else "today")
            Spacer(Modifier.height(12.dp))
            Spacer(Modifier.weight(1f))
            val over = goal != null && today > goal
            Bar(if (goal != null) today.toFloat() / goal else 0f, if (over) c.rose else tint)
            if (wide) {
                Spacer(Modifier.height(10.dp))
                Small("Usually ${duration(ins.screenPerDay)} a day" + if (over) ". Past your goal today." else ".")
            }
        }
    }
}

@Composable
private fun ColumnScope.InsteadBody(wide: Boolean) {
    val env = LocalEnv.current
    val ideas = env.answers.list(Q.INSTEAD)
    if (ideas.isEmpty()) return Empty("What would you rather do than scroll? Stratas will suggest it here.", "Add ideas", env.onEditAnswers)
    val shuffle = env.days.int("instead") ?: 0
    val idea = ideas[(LocalDate.now().dayOfYear + shuffle) % ideas.size]
    Small("Today, try:")
    Big(idea)
    if (wide && ideas.size > 1) Small("Or: " + ideas.filter { it != idea }.take(3).joinToString(", ") { it.lowercase() })
    Spacer(Modifier.height(12.dp))
    Spacer(Modifier.weight(1f))
    if (ideas.size > 1) MiniPill("Another idea", { env.days.put("instead", shuffle + 1) }, filled = false)
}

@Composable
private fun ColumnScope.GoalBody(wide: Boolean) {
    val env = LocalEnv.current
    val goal = env.answers[Q.GOAL_3M]
    if (goal.isNullOrBlank()) return Empty("Picture a normal day 3 months from now. Write it down and it shows up here.", "Write it", env.onEditAnswers)
    Text("“$goal”", style = MaterialTheme.typography.titleMedium, color = Stratas.colors.text, maxLines = if (wide) 6 else 5, overflow = TextOverflow.Ellipsis)
    if (wide) env.answers[Q.GOAL_WHY]?.let { Spacer(Modifier.height(8.dp)); Small("Why: $it") }
}

@Composable
private fun ColumnScope.LearningBody(wide: Boolean) {
    val env = LocalEnv.current
    val ins = env.insights
    when {
        !env.access -> Empty("Stratas can notice when and where your phone time goes.", "Allow", env.onAllowUsage)
        ins == null -> Small(if (env.loaded) "Nothing to show yet. Give it a day." else "Looking at your last few days…")
        else -> {
            Small("Busiest hour")
            Big("%02d:00".format(ins.peakHour))
            ins.apps.firstOrNull { it.distracting }?.let {
                Spacer(Modifier.height(6.dp))
                Small("${it.label} takes ${duration(it.millisPerDay)} a day", 2)
            }
            if (wide) Small("You unlock about ${ins.unlocksPerDay.toInt()} times a day.")
            Spacer(Modifier.height(12.dp))
            Spacer(Modifier.weight(1f))
            MiniPill("See more", { env.openTab(Tab.Progress) }, filled = false)
        }
    }
}

@Composable
private fun ColumnScope.HabitsBody(wide: Boolean) {
    val env = LocalEnv.current
    val c = Stratas.colors
    val tint = LocalTint.current
    val habits = env.answers.list(Q.HABITS_BUILD)
    if (habits.isEmpty()) return Empty("Pick a few habits to build and tick them off here each day.", "Pick habits", env.onEditAnswers)
    val done = env.days.doneHabits()
    Small("${habits.count { it in done }} of ${habits.size} today")
    Spacer(Modifier.height(6.dp))
    val shown = if (wide) habits else habits.take(3)
    shown.forEach { h ->
        val on = h in done
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable { env.days.toggleHabit(h) }.padding(vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(if (on) Icons.Outlined.CheckCircle else Icons.Outlined.RadioButtonUnchecked, null, tint = if (on) tint else c.subtext, modifier = Modifier.size(22.dp))
            Spacer(Modifier.width(10.dp))
            Text(h, style = MaterialTheme.typography.bodyLarge, color = c.text, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
            if (wide) env.days.streak(h).takeIf { it > 1 }?.let { Text("$it days", style = MaterialTheme.typography.bodySmall, color = tint) }
        }
    }
    if (!wide && habits.size > 3) Small("+${habits.size - 3} more", 1)
}

@Composable
private fun ColumnScope.WaterBody(wide: Boolean) {
    val env = LocalEnv.current
    val c = Stratas.colors
    val tint = LocalTint.current
    val goal = env.answers.int(Q.WATER_GOAL) ?: 8
    val n = env.days.int(Days.WATER) ?: 0
    Row(verticalAlignment = Alignment.Bottom) {
        Big("$n")
        Text(" / $goal glasses", style = MaterialTheme.typography.bodyMedium, color = c.subtext, modifier = Modifier.padding(bottom = 3.dp))
    }
    Spacer(Modifier.height(10.dp))
    if (wide) {
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            repeat(goal) { i -> Icon(Icons.Outlined.WaterDrop, null, tint = if (i < n) tint else c.chip, modifier = Modifier.size(22.dp)) }
        }
    } else {
        Bar(n.toFloat() / goal, tint)
    }
    Spacer(Modifier.height(12.dp))
    Spacer(Modifier.weight(1f))
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        MiniPill("+ Glass", { env.days.put(Days.WATER, n + 1) })
        if (n > 0) Box(
            Modifier.size(36.dp).clip(CircleShape).background(c.chip).clickable { env.days.put(Days.WATER, n - 1) },
            contentAlignment = Alignment.Center,
        ) { Icon(Icons.Outlined.Remove, "One less", tint = c.subtext, modifier = Modifier.size(18.dp)) }
    }
}

@Composable
private fun ColumnScope.WeightBody(wide: Boolean) {
    val env = LocalEnv.current
    val a = env.answers
    val metric = a.metric()
    val unit = if (metric) "kg" else "lb"
    fun show(kg: Float) = "%.1f".format(Locale.US, if (metric) kg else kg * 2.20462f).removeSuffix(".0")
    val logged = env.days.lastWeight()
    val now = logged?.second ?: a.float(Q.WEIGHT)
    val goal = a.float(Q.GOAL_WEIGHT)
    var open by remember { mutableStateOf(false) }
    if (now == null) {
        Empty("Log your weight and watch the line move toward your goal.", "Log weight") { open = true }
    } else {
        Big("${show(now)} $unit")
        Small(
            when {
                goal != null && kotlin.math.abs(now - goal) < 0.05f -> "You're at your goal"
                goal != null -> "${show(kotlin.math.abs(now - goal))} $unit to go"
                else -> if (logged != null) "Logged ${ago(logged.first)}" else "From your answers"
            },
        )
        if (wide) Small(listOfNotNull(goal?.let { "Goal ${show(it)} $unit" }, a.float(Q.WEIGHT)?.takeIf { logged != null }?.let { "started at ${show(it)}" }, logged?.let { "logged ${ago(it.first)}" }).joinToString(", ").replaceFirstChar { it.uppercase() })
        Spacer(Modifier.height(12.dp))
        Spacer(Modifier.weight(1f))
        MiniPill("Log", { open = true })
    }
    if (open) WeightDialog(now ?: 70f, metric, onDismiss = { open = false }) { env.days.put(Days.WEIGHT, it); open = false }
}

private fun ago(d: LocalDate): String = when (val n = ChronoUnit.DAYS.between(d, LocalDate.now())) {
    0L -> "today"
    1L -> "yesterday"
    else -> "$n days ago"
}

/** Pick your weight with a slider, in steps of 0.1. */
@Composable
fun WeightDialog(startKg: Float, metric: Boolean, onDismiss: () -> Unit, onSave: (Float) -> Unit) {
    val c = Stratas.colors
    val factor = if (metric) 1f else 2.20462f
    val center = (startKg * factor * 10).roundToInt() / 10f
    var v by remember { mutableFloatStateOf(center) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = c.card,
        title = { Text("Your weight today", style = MaterialTheme.typography.titleLarge, color = c.text) },
        text = {
            Column {
                Text("%.1f %s".format(Locale.US, v, if (metric) "kg" else "lb"), style = MaterialTheme.typography.displaySmall, color = c.text)
                Slider(
                    value = v,
                    onValueChange = { v = (it * 10).roundToInt() / 10f },
                    valueRange = (center - 8f)..(center + 8f),
                    colors = SliderDefaults.colors(thumbColor = c.accent, activeTrackColor = c.accent, inactiveTrackColor = c.chip),
                )
                Small("Slide to set it. Same time of day each time works best.")
            }
        },
        confirmButton = { AccentButton("Save", { onSave(v / factor) }) },
        dismissButton = { TextButton(onDismiss) { Text("Cancel", color = c.subtext) } },
    )
}

@Composable
private fun ColumnScope.MoneyBody(wide: Boolean) {
    val env = LocalEnv.current
    val a = env.answers
    val cur = a[Q.CURRENCY] ?: ""
    val payday = a[Q.PAYDAY]?.toIntOrNull()?.takeIf { a[Q.PAY_RHYTHM] == "Once a month" && it in 1..31 }
    val budget = a[Q.MONTHLY_BUDGET]?.toFloatOrNull()
    if (payday == null && budget == null) return Empty("Add your payday and monthly budget, and Stratas counts down for you.", "Add them", env.onEditAnswers)
    val today = LocalDate.now()
    if (payday != null) {
        val days = daysUntilPayday(today, payday)
        Big(if (days == 0L) "Payday!" else "$days ${if (days == 1L) "day" else "days"}")
        Small(if (days == 0L) "Money comes in today" else "until payday")
    }
    if (budget != null) {
        if (payday != null) Spacer(Modifier.height(8.dp))
        val perDay = budget / today.lengthOfMonth()
        if (payday == null) Big(money(perDay, cur)) else Text(money(perDay, cur) + " a day", style = MaterialTheme.typography.titleMedium, color = Stratas.colors.text)
        Small(if (payday == null) "a day to spend, from your budget" else "from your ${money(budget, cur)} budget", 2)
    }
    if (wide) a[Q.SAVE_GOAL]?.toFloatOrNull()?.let { Spacer(Modifier.height(6.dp)); Small("Putting aside ${money(it, cur)} a month") }
}

fun daysUntilPayday(today: LocalDate, payday: Int): Long {
    fun inMonth(d: LocalDate) = d.withDayOfMonth(payday.coerceAtMost(d.lengthOfMonth()))
    val thisMonth = inMonth(today)
    val next = if (!thisMonth.isBefore(today)) thisMonth else inMonth(today.plusMonths(1))
    return ChronoUnit.DAYS.between(today, next)
}

fun money(v: Float, cur: String): String {
    val n = if (v >= 100) "%,.0f".format(Locale.US, v) else "%.0f".format(Locale.US, v)
    return when {
        cur.isEmpty() -> n
        cur in listOf("$", "£") -> "$cur$n"
        else -> "$n $cur"
    }
}

data class Birthday(val name: String, val inDays: Long, val turns: Int?)

/** Whose birthday comes next, from the people you added. */
fun nextBirthday(a: Answers, today: LocalDate = LocalDate.now()): Birthday? = a.records(Q.PEOPLE).mapNotNull { p ->
    val born = p["birthday"]?.let { runCatching { LocalDate.parse(it) }.getOrNull() } ?: return@mapNotNull null
    var next = runCatching { born.withYear(today.year) }.getOrElse { LocalDate.of(today.year, 3, 1) }
    if (next.isBefore(today)) next = runCatching { born.withYear(today.year + 1) }.getOrElse { LocalDate.of(today.year + 1, 3, 1) }
    Birthday(p["name"] ?: "", ChronoUnit.DAYS.between(today, next), (next.year - born.year).takeIf { born.year > 1900 })
}.minByOrNull { it.inDays }

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ColumnScope.PeopleBody(wide: Boolean) {
    val env = LocalEnv.current
    val c = Stratas.colors
    val people = env.answers.records(Q.PEOPLE)
    if (people.isEmpty()) return Empty("Add the people who matter, and never miss a birthday.", "Add people", env.onEditAnswers)
    val b = nextBirthday(env.answers)
    if (b != null) {
        Big(b.name)
        Small(
            when (b.inDays) {
                0L -> "Birthday today" + (b.turns?.let { ", turns $it" } ?: "")
                1L -> "Birthday tomorrow"
                else -> "Birthday in ${b.inDays} days"
            },
        )
    } else {
        Big("${people.size} ${if (people.size == 1) "person" else "people"}")
        Small("Add birthdays and they show up here", 2)
    }
    if (wide) {
        Spacer(Modifier.height(10.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            people.forEach { p ->
                Row(Modifier.clip(RoundedCornerShape(50)).background(c.chip).padding(horizontal = 12.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (p["birthday"] != null) { Icon(Icons.Outlined.Cake, null, tint = LocalTint.current, modifier = Modifier.size(14.dp)); Spacer(Modifier.width(6.dp)) }
                    Text(p["name"] ?: "", style = MaterialTheme.typography.bodyMedium, color = c.text)
                }
            }
        }
    }
}

@Composable
private fun ColumnScope.PlansBody(wide: Boolean) {
    val env = LocalEnv.current
    val c = Stratas.colors
    val tint = LocalTint.current
    val plans = env.days.plans()
    var adding by remember { mutableStateOf(false) }
    if (plans.isEmpty()) {
        Small("Nothing planned yet. Up to three things, so the day stays light.")
    } else {
        plans.forEachIndexed { i, p ->
            val done = p["done"] == "yes"
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                    .clickable { env.days.setPlans(plans.mapIndexed { j, q -> if (j == i) q + ("done" to if (done) "no" else "yes") else q }) }
                    .padding(vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(if (done) Icons.Outlined.CheckCircle else Icons.Outlined.RadioButtonUnchecked, null, tint = if (done) tint else c.subtext, modifier = Modifier.size(22.dp))
                Spacer(Modifier.width(10.dp))
                Text(listOfNotNull(p["time"], p["text"]).joinToString("  "), style = MaterialTheme.typography.bodyLarge, color = if (done) c.subtext else c.text, maxLines = if (wide) 2 else 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
    if (plans.size < 3) {
        Spacer(Modifier.height(12.dp))
        Spacer(Modifier.weight(1f))
        MiniPill("+ Add", { adding = true }, filled = plans.isEmpty())
    }
    if (adding) PlanDialog { t, time ->
        adding = false
        if (t != null) env.days.setPlans(sortPlans(plans + buildMap { put("text", t); time?.let { put("time", it) } }))
    }
}

val Moods = listOf(
    Icons.Outlined.SentimentVeryDissatisfied to "Rough",
    Icons.Outlined.SentimentDissatisfied to "Not great",
    Icons.Outlined.SentimentNeutral to "Okay",
    Icons.Outlined.SentimentSatisfied to "Good",
    Icons.Outlined.SentimentVerySatisfied to "Great",
)

@Composable
private fun ColumnScope.MoodBody(wide: Boolean) {
    val env = LocalEnv.current
    val mood = env.days.int(Days.MOOD)
    Big(mood?.let { Moods[it - 1].second } ?: "How are you?")
    Small(if (mood == null) "Tap a face" else "Tap to change", 1)
    Spacer(Modifier.height(12.dp))
    Spacer(Modifier.weight(1f))
    MoodRow(mood, if (wide) 34.dp else 21.dp) { env.days.put(Days.MOOD, it) }
}

@Composable
fun MoodRow(selected: Int?, iconSize: androidx.compose.ui.unit.Dp, onPick: (Int) -> Unit) {
    val c = Stratas.colors
    val tint = LocalTint.current.takeOrElse(c.accent)
    // Each face gets an equal share of the width, so five always fit, even in a narrow card.
    Row(Modifier.fillMaxWidth()) {
        Moods.forEachIndexed { i, (icon, label) ->
            Box(Modifier.weight(1f), contentAlignment = Alignment.Center) { MoodFace(icon, label, selected == i + 1, tint, iconSize) { onPick(i + 1) } }
        }
    }
}

@Composable
private fun MoodFace(icon: ImageVector, label: String, on: Boolean, tint: Color, size: androidx.compose.ui.unit.Dp, onClick: () -> Unit) {
    val c = Stratas.colors
    val color by animateColorAsState(if (on) tint else c.subtext.copy(alpha = 0.7f), tween(200), label = "mood")
    val scale by animateFloatAsState(if (on) 1.15f else 1f, tween(200), label = "moodScale")
    Box(Modifier.size(size * 1.15f), contentAlignment = Alignment.Center) {
        Icon(icon, label, tint = color, modifier = Modifier.clip(CircleShape).clickable(onClick = onClick).size(size * scale))
    }
}

/** Ask for one line of text. Gives null when cancelled. */
@Composable
fun TextDialog(title: String, placeholder: String, initial: String? = null, suggestions: List<String> = emptyList(), onDone: (String?) -> Unit) {
    val c = Stratas.colors
    var text by remember { mutableStateOf(initial ?: "") }
    var key by remember { mutableStateOf(0) }
    AlertDialog(
        onDismissRequest = { onDone(null) },
        containerColor = c.card,
        title = { Text(title, style = MaterialTheme.typography.titleLarge, color = c.text) },
        text = {
            Column {
                androidx.compose.runtime.key(key) { TextAnswer(text, { text = it }, placeholder) }
                if (suggestions.isNotEmpty()) {
                    Spacer(Modifier.height(12.dp))
                    com.l1tjais.stratas.ui.setup.Pills(suggestions.take(6), { it == text }) { text = it; key++ }
                }
            }
        },
        confirmButton = { AccentButton("Save", { onDone(text.trim().takeIf { it.isNotEmpty() }) }) },
        dismissButton = { TextButton({ onDone(null) }) { Text("Cancel", color = c.subtext) } },
    )
}

// ---------- Your day in one line ----------

/** One thing on today's line. [time] and [end] are minutes after midnight; untimed things have none. */
private class DayItem(val time: Int?, val label: String, val icon: ImageVector?, val done: Boolean, val end: Int? = null)

private fun minutes(t: String?) = parseTime(t)?.let { it.hour * 60 + it.minute }

private val ShortDays = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ColumnScope.DayBody(wide: Boolean) {
    val env = LocalEnv.current
    val c = Stratas.colors
    val tint = LocalTint.current
    val a = env.answers
    val d = env.days
    val nowT = java.time.LocalTime.now()
    val now = nowT.hour * 60 + nowT.minute
    val wake = minutes(a[Q.WAKE]) ?: 7 * 60
    var sleep = minutes(a[Q.SLEEP]) ?: 23 * 60
    if (sleep <= wake) sleep += 1440
    // Times after midnight belong to the end of today's line.
    fun onLine(m: Int) = if (m < wake) m + 1440 else m
    val nowOn = onLine(now)

    val items = buildList {
        add(DayItem(wake, "Wake up", null, nowOn > wake))
        val today = ShortDays[java.time.LocalDate.now().dayOfWeek.value - 1]
        val ws = minutes(a[Q.WORK_START])
        val we = minutes(a[Q.WORK_END])
        if (today in a.list(Q.WORK_DAYS) && ws != null && we != null) {
            add(DayItem(onLine(ws), "${a[Q.OCCUPATION] ?: "Work"} until ${a[Q.WORK_END]}", null, nowOn > onLine(we), onLine(we)))
        }
        d.plans().forEach { p -> add(DayItem(minutes(p["time"])?.let(::onLine), p["text"] ?: "", null, p["done"] == "yes")) }
        add(DayItem(sleep, "Bed", null, false))
        d.text(Days.ONE)?.let { add(DayItem(null, it, CardKind.Goal.icon, d.text(Days.ONE_DONE) == "yes")) }
        val done = d.doneHabits()
        a.list(Q.HABITS_BUILD).forEach { add(DayItem(null, it, CardKind.Habits.icon, it in done)) }
        nextBirthday(a)?.takeIf { it.inDays == 0L }?.let { add(DayItem(null, "${it.name}'s birthday", Icons.Outlined.Cake, false)) }
        a[Q.PAYDAY]?.toIntOrNull()?.takeIf { a[Q.PAY_RHYTHM] == "Once a month" && daysUntilPayday(java.time.LocalDate.now(), it) == 0L }
            ?.let { add(DayItem(null, "Payday", CardKind.Money.icon, false)) }
    }
    val timed = items.filter { it.time != null }.sortedBy { it.time }
    val anytime = items.filter { it.time == null }

    // The line: your day from waking to bed, work as a soft band, plans as dots, the sun where you are now.
    val span = (sleep - wake).toFloat()
    fun x(m: Int) = ((m - wake) / span).coerceIn(0f, 1f)
    val track = c.chip
    val faded = c.subtext.copy(alpha = 0.5f)
    Canvas(Modifier.fillMaxWidth().height(16.dp)) {
        val y = size.height / 2
        val r = 6.dp.toPx()
        val w = size.width - 2 * r
        drawLine(track, Offset(r, y), Offset(r + w, y), 4.dp.toPx(), StrokeCap.Round)
        drawLine(tint.copy(alpha = 0.75f), Offset(r, y), Offset(r + w * x(nowOn), y), 4.dp.toPx(), StrokeCap.Round)
        timed.forEach { it ->
            if (it.end != null) drawLine(tint.copy(alpha = 0.35f), Offset(r + w * x(it.time!!), y), Offset(r + w * x(it.end), y), 10.dp.toPx(), StrokeCap.Round)
        }
        timed.forEach { it ->
            if (it.end == null) drawCircle(if (it.done) faded else tint, 4.dp.toPx(), Offset(r + w * x(it.time!!), y))
        }
        drawCircle(Color(0xFFF6D58E), r, Offset(r + w * x(nowOn), y))
    }
    Spacer(Modifier.height(10.dp))
    if (!wide) {
        val next = timed.firstOrNull { !it.done && it.time!! >= nowOn } ?: timed.last()
        Small("Next: ${hhmm(next.time!!)} ${next.label}", 2)
        return
    }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        // Timed things in order, then things for any time today, and bed to close the day.
        val bed = timed.first { it.label == "Bed" && it.time == sleep }
        (timed.filter { it !== bed } + anytime + bed).forEach { item -> DayChip(item, tint) }
    }
}

private fun hhmm(m: Int) = "%02d:%02d".format((m / 60) % 24, m % 60)

/** One thing on the day. Done things fade back. */
@Composable
private fun DayChip(item: DayItem, tint: Color) {
    val c = Stratas.colors
    val alpha = if (item.done) 0.45f else 1f
    Row(
        Modifier.clip(RoundedCornerShape(50)).background(c.chip.copy(alpha = if (item.done) 0.5f else 1f)).padding(horizontal = 12.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        when {
            item.done -> Icon(Icons.Outlined.CheckCircle, null, tint = tint.copy(alpha = alpha), modifier = Modifier.size(14.dp))
            item.time != null -> Text(hhmm(item.time), style = MaterialTheme.typography.bodySmall.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.Bold), color = tint)
            item.icon != null -> Icon(item.icon, null, tint = tint, modifier = Modifier.size(14.dp))
        }
        Spacer(Modifier.width(6.dp))
        Text(item.label, style = MaterialTheme.typography.bodyMedium, color = c.text.copy(alpha = alpha), maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}
