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
import androidx.compose.material.icons.outlined.Celebration
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material.icons.outlined.SentimentDissatisfied
import androidx.compose.material.icons.outlined.SentimentNeutral
import androidx.compose.material.icons.outlined.SentimentSatisfied
import androidx.compose.material.icons.outlined.SentimentVeryDissatisfied
import androidx.compose.material.icons.outlined.SentimentVerySatisfied
import androidx.compose.material.icons.outlined.WaterDrop
import androidx.compose.material.icons.outlined.DirectionsWalk
import androidx.compose.material.icons.outlined.Bedtime
import com.l1tjais.stratas.health.steps
import com.l1tjais.stratas.health.sleepMinutes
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
import androidx.compose.ui.unit.sp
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
    val board: com.l1tjais.stratas.data.Board,
    val days: Days,
    val access: Boolean,
    val insights: Insights?,
    /** True once Stratas has finished looking at phone use, even if it found nothing. */
    val loaded: Boolean,
    val onEditAnswers: () -> Unit,
    val onAllowUsage: () -> Unit,
    val openTab: (Tab) -> Unit,
    val close: () -> Unit,
    /** Changes every minute, so screens that show "now" redraw. */
    val minute: Int = 0,
    /** Opens a money sheet, like "I spent", from anywhere. */
    val openMoney: (com.l1tjais.stratas.ui.money.MoneySheet) -> Unit = {},
    val money: com.l1tjais.stratas.data.Money? = null,
    /** Opens a health sheet, like "a meal", from anywhere. */
    val openHealth: (com.l1tjais.stratas.ui.health.HealthSheet) -> Unit = {},
    /** Opens a people sheet, like "we were in touch", from anywhere. */
    val openPeople: (com.l1tjais.stratas.ui.people.PeopleSheet) -> Unit = {},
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
        CardKind.Day -> DayPreview(wide)
        CardKind.ScreenTime -> ScreenTimeBody(wide)
        CardKind.Goal -> GoalBody(wide)
        CardKind.Goals -> GoalsBody(wide)
        CardKind.Learning -> LearningBody(wide)
        CardKind.Habits -> HabitsBody(wide)
        CardKind.Water -> WaterBody(wide)
        CardKind.Weight -> WeightBody(wide)
        CardKind.Steps -> StepsBody(wide)
        CardKind.Sleep -> SleepBody(wide)
        CardKind.Money -> MoneyBody(wide)
        CardKind.People -> PeopleBody(wide)
        CardKind.Plans -> PlansBody(wide)
        CardKind.Mood -> MoodBody(wide)
    }
}

/** Where a tap on the whole card goes, if anywhere. */
fun CardKind.tapTarget(): Tab? = when (this) {
    CardKind.Learning, CardKind.ScreenTime, CardKind.Goals -> Tab.Progress
    CardKind.Money -> Tab.Money
    CardKind.Weight, CardKind.Steps, CardKind.Sleep, CardKind.Water -> Tab.Health
    CardKind.People -> Tab.People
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
            val over = goal != null && today > goal
            val color = if (over) c.rose else tint
            val week = ins.perDay.sortedBy { it.date }.takeLast(7).map { it.screenMs / 3_600_000f }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Ring(if (goal != null) today.toFloat() / goal else 0f, color, if (wide) 92.dp else 84.dp, 8.dp) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(duration(today), style = MaterialTheme.typography.titleMedium, color = c.text, maxLines = 1)
                        Text("today", style = MaterialTheme.typography.labelSmall, color = c.subtext)
                    }
                }
                if (wide) {
                    Spacer(Modifier.width(18.dp))
                    Column(Modifier.weight(1f)) {
                        Small(
                            when {
                                goal == null -> "Usually ${duration(ins.screenPerDay)} a day."
                                over -> "${duration(today - goal)} over your ${duration(goal)} goal."
                                else -> "${duration(goal - today)} left of your ${duration(goal)} goal."
                            },
                            2,
                        )
                        if (week.size > 1) {
                            Spacer(Modifier.height(8.dp))
                            MiniBars(week, tint, height = 34.dp, limit = goalH)
                        }
                    }
                }
            }
            if (!wide) {
                Spacer(Modifier.height(10.dp))
                Spacer(Modifier.weight(1f))
                Small(
                    when {
                        goal == null -> "Usually ${duration(ins.screenPerDay)}"
                        over -> "${duration(today - goal)} over your goal"
                        else -> "${duration(goal - today)} left of ${duration(goal)}"
                    },
                    3,
                )
            }
        }
    }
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
            if (ins.byHour.size == 24 && ins.byHour.any { it > 0 }) {
                Spacer(Modifier.height(6.dp))
                // Your phone time across the day, hour by hour, the busiest hour stands out.
                HourBars(ins.byHour, ins.peakHour, LocalTint.current)
            }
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
    val n = habits.count { it in done }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Ring(n.toFloat() / habits.size, tint, 44.dp, 5.dp) { Text("$n/${habits.size}", style = MaterialTheme.typography.labelSmall, color = c.text) }
        Spacer(Modifier.width(12.dp))
        Small(if (n == habits.size) "All done today" else "${habits.size - n} to go today", 2)
    }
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
    Row(verticalAlignment = Alignment.CenterVertically) {
        Ring(n.toFloat() / goal, tint, 56.dp, 6.dp) { Icon(Icons.Outlined.WaterDrop, null, tint = tint, modifier = Modifier.size(20.dp)) }
        Spacer(Modifier.width(12.dp))
        Column {
            Big("$n")
            Small("of $goal", 1)
        }
    }
    if (wide) {
        Spacer(Modifier.height(10.dp))
        // Wraps onto a second line when the goal has more glasses than fit across a narrow phone.
        FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            repeat(goal) { i -> Icon(Icons.Outlined.WaterDrop, null, tint = if (i < n) tint else c.chip, modifier = Modifier.size(22.dp)) }
        }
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
    val weights = env.days.weights()
    // The trend, not the day's jump: a salty dinner shouldn't look like failure.
    val trend = remember(weights) { com.l1tjais.stratas.health.weightTrend(weights) }
    val now = trend.lastOrNull()?.trend
    val goal = a.float(Q.GOAL_WEIGHT)
    fun w(kg: Float) = com.l1tjais.stratas.health.weightWords(kg, metric)
    if (now == null) {
        Empty("Log your weight and see a calm trend toward your goal.", "Log weight") { env.openHealth(com.l1tjais.stratas.ui.health.HealthSheet.Weight) }
        return
    }
    Big(w(now))
    val today = env.days.today()
    val o = com.l1tjais.stratas.health.outlook(now, goal, com.l1tjais.stratas.health.weeklyPace(weights, today), today)
    Small(
        when {
            o.heading == com.l1tjais.stratas.health.Heading.Reached -> "At your goal"
            goal != null && o.eta != null && wide -> "Trend · ${w(o.left ?: 0f)} to go, around ${o.eta.format(java.time.format.DateTimeFormatter.ofPattern("MMM d", Locale.getDefault()))}"
            goal != null -> "Trend · ${w(o.left ?: kotlin.math.abs(now - goal))} to go"
            else -> "Your trend, logged ${ago(weights.last().first)}"
        },
    )
    val line = trend.takeLast(30).map { it.trend }
    if (line.size >= 2) {
        Spacer(Modifier.height(10.dp))
        val near = goal?.takeIf { g -> kotlin.math.abs(g - line.last()) <= (line.max() - line.min()).coerceAtLeast(2f) }
        Sparkline(line, LocalTint.current, target = near)
    }
    Spacer(Modifier.height(12.dp))
    Spacer(Modifier.weight(1f))
    MiniPill("Log", { env.openHealth(com.l1tjais.stratas.ui.health.HealthSheet.Weight) })
}

/** A ring with a number: side by side on a wide card; stacked on a half card, so long numbers never break. */
@Composable
private fun RingNumber(fraction: Float, icon: ImageVector, value: String, line: String, wide: Boolean) {
    val tint = LocalTint.current
    val ring = @Composable { Ring(fraction, tint, if (wide) 60.dp else 52.dp, 6.dp) { Icon(icon, null, tint = tint, modifier = Modifier.size(20.dp)) } }
    val number = @Composable {
        androidx.compose.foundation.text.BasicText(
            value, style = MaterialTheme.typography.headlineSmall.copy(color = Stratas.colors.text), maxLines = 1,
            autoSize = androidx.compose.foundation.text.TextAutoSize.StepBased(minFontSize = 16.sp, maxFontSize = MaterialTheme.typography.headlineSmall.fontSize),
        )
    }
    if (wide) Row(verticalAlignment = Alignment.CenterVertically) {
        ring(); Spacer(Modifier.width(12.dp))
        Column { number(); Small(line, 1) }
    } else Column {
        ring(); Spacer(Modifier.height(10.dp)); number(); Small(line, 1)
    }
}

@Composable
private fun ColumnScope.StepsBody(wide: Boolean) {
    val env = LocalEnv.current
    val d = env.days
    val tint = LocalTint.current
    val goal = env.answers.int(Q.STEPS_GOAL) ?: 8000
    val n = d.steps()
    if (n == null) {
        Empty("Your steps, from Samsung Health or by hand.", "Open") { env.openTab(Tab.Health) }
        return
    }
    RingNumber(n.toFloat() / goal, Icons.Outlined.DirectionsWalk, com.l1tjais.stratas.health.stepsWords(n), "of ${com.l1tjais.stratas.health.stepsWords(goal)}", wide)
    if (wide) {
        val today = d.today()
        Spacer(Modifier.height(10.dp))
        MiniBars((6 downTo 0).map { (d.steps(today.minusDays(it.toLong())) ?: 0).toFloat() }, tint, limit = goal.toFloat())
    }
    Spacer(Modifier.weight(1f))
}

@Composable
private fun ColumnScope.SleepBody(wide: Boolean) {
    val env = LocalEnv.current
    val d = env.days
    val tint = LocalTint.current
    val goal = Math.round((env.answers.float(Q.SLEEP_GOAL) ?: 8f) * 60)
    val m = d.sleepMinutes()
    if (m == null) {
        Empty("How long you slept, from your watch or by hand.", "Log sleep") { env.openHealth(com.l1tjais.stratas.ui.health.HealthSheet.Sleep) }
        return
    }
    RingNumber(m.toFloat() / goal, Icons.Outlined.Bedtime, com.l1tjais.stratas.health.sleepWords(m), "last night", wide)
    if (wide) {
        val today = d.today()
        Spacer(Modifier.height(10.dp))
        MiniBars((6 downTo 0).map { (d.sleepMinutes(today.minusDays(it.toLong())) ?: 0) / 60f }, tint, limit = goal / 60f)
    }
    Spacer(Modifier.weight(1f))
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
    val (money, safe) = com.l1tjais.stratas.ui.money.rememberSafe()
    if (safe == null) return Empty("Add your pay and payday, and Stratas shows what's safe to spend each day.", "Set up money") { env.openTab(Tab.Money) }
    val tint = LocalTint.current
    Row(verticalAlignment = Alignment.CenterVertically) {
        // The ring is what's left of the money for spending until payday.
        Ring(if (safe.pot > 0) (safe.leftInPeriod / safe.pot).toFloat() else 0f, tint, if (wide) 60.dp else 52.dp, 6.dp) {
            Text("${safe.daysLeft}", style = MaterialTheme.typography.titleMedium, color = Stratas.colors.text)
        }
        Spacer(Modifier.width(12.dp))
        // Big amounts shrink a little rather than get cut off in a half card.
        androidx.compose.foundation.text.BasicText(
            com.l1tjais.stratas.money.formatMoney(safe.leftToday.coerceAtLeast(0.0), cur),
            style = MaterialTheme.typography.titleLarge.copy(color = Stratas.colors.text),
            maxLines = 1,
            autoSize = androidx.compose.foundation.text.TextAutoSize.StepBased(minFontSize = 14.sp, maxFontSize = MaterialTheme.typography.titleLarge.fontSize),
            modifier = Modifier.weight(1f),
        )
    }
    Spacer(Modifier.height(8.dp))
    Small(
        "Safe to spend today. " + when {
            safe.period.payday && safe.daysLeft == 1 -> "Payday tomorrow."
            safe.period.payday -> "${safe.daysLeft} days to payday."
            else -> "${safe.daysLeft} days left this month."
        },
        3,
    )
    if (wide) {
        val today = env.days.today()
        com.l1tjais.stratas.ui.money.dueSoon(money, today, 3).firstOrNull()?.let { (name, _, due) ->
            Small("$name: ${com.l1tjais.stratas.ui.money.dueText(due, today).substringBefore(" ·").lowercase()}", 1)
        }
    }
    Spacer(Modifier.height(10.dp))
    Spacer(Modifier.weight(1f))
    MiniPill("I spent", { env.openMoney(com.l1tjais.stratas.ui.money.MoneySheet.Spend) })
}

fun daysUntilPayday(today: LocalDate, payday: Int): Long {
    fun inMonth(d: LocalDate) = d.withDayOfMonth(payday.coerceAtMost(d.lengthOfMonth()))
    val thisMonth = inMonth(today)
    val next = if (!thisMonth.isBefore(today)) thisMonth else inMonth(today.plusMonths(1))
    return ChronoUnit.DAYS.between(today, next)
}

/** An amount written the currency's way, like 1.200 lei or $1,200. */
fun money(v: Float, cur: String): String = com.l1tjais.stratas.money.formatMoney(v.toDouble(), cur)

/** Who to reach out to today, or the next birthday, date or plan. The People page is one tap away. */
@Composable
private fun ColumnScope.PeopleBody(wide: Boolean) {
    val env = LocalEnv.current
    val context = androidx.compose.ui.platform.LocalContext.current
    val circle = remember { com.l1tjais.stratas.data.Circle.get(context) }
    val today = env.days.today()
    val people = circle.all()
    if (people.isEmpty()) return Empty("Add the people who matter, and never miss a birthday.", "Add someone") { env.openPeople(com.l1tjais.stratas.ui.people.PeopleSheet.Add) }
    val reach = com.l1tjais.stratas.people.suggest(people, today, java.time.LocalTime.now(), circle.list(com.l1tjais.stratas.data.Circle.DONE).toSet())
    val next = com.l1tjais.stratas.people.upcoming(people, circle.plans(), today, 366).firstOrNull { it.date != today || reach?.event?.key != it.key }
    when {
        reach != null -> {
            Big(reach.person.name)
            Small(
                when (reach.kind) {
                    com.l1tjais.stratas.people.ReachKind.Birthday -> "Birthday today" + (reach.event?.years?.takeIf { it > 0 }?.let { ", turns $it" } ?: "")
                    com.l1tjais.stratas.people.ReachKind.Date -> reach.event?.special?.label ?: "A special day"
                    com.l1tjais.stratas.people.ReachKind.Due -> "Time to say hello"
                    com.l1tjais.stratas.people.ReachKind.Ask -> "When did you last talk?"
                },
                2,
            )
        }
        next != null -> {
            Big(next.person?.name ?: next.title)
            Small(next.title.substringBefore(" · ").let { t -> if (next.person != null && next.kind != com.l1tjais.stratas.people.EventKind.Plan) t.removePrefix(next.person.name).removePrefix("'s ").replaceFirstChar { it.uppercase() } else t } + " " + com.l1tjais.stratas.people.whenWords(today, next.date), 2)
        }
        else -> {
            Big("${people.size} ${if (people.size == 1) "person" else "people"}")
            Small("Add birthdays and they show up here", 2)
        }
    }
    if (wide && reach != null && next != null) {
        Spacer(Modifier.height(6.dp))
        Small("Next: " + next.title + " " + com.l1tjais.stratas.people.whenWords(today, next.date), 2)
    }
    Spacer(Modifier.height(10.dp))
    Spacer(Modifier.weight(1f))
    if (reach?.kind == com.l1tjais.stratas.people.ReachKind.Due) MiniPill("We talked", {
        circle.logTouch(reach.person.id, reach.way, today)
        android.widget.Toast.makeText(context, "Nice. Saved for ${reach.person.name}.", android.widget.Toast.LENGTH_SHORT).show()
    })
    else MiniPill("See your people", { env.openTab(Tab.People) }, filled = false)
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
    if (wide) {
        val week = (6 downTo 0).map { env.days.int(Days.MOOD, env.days.today().minusDays(it.toLong())) }
        if (week.count { it != null } >= 2) {
            Spacer(Modifier.height(12.dp))
            MoodWeek(week)
        }
    }
}

/** The last seven days of moods as dots: higher and fuller on better days, a faint ring on days you skipped. */
@Composable
private fun MoodWeek(week: List<Int?>) {
    val c = Stratas.colors
    val tint = LocalTint.current
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text("This week", style = MaterialTheme.typography.labelSmall, color = c.subtext)
        Spacer(Modifier.width(12.dp))
        androidx.compose.foundation.Canvas(Modifier.weight(1f).height(28.dp)) {
            val step = size.width / 7
            week.forEachIndexed { i, m ->
                val x = step * (i + 0.5f)
                if (m == null) drawCircle(c.chip, 4.dp.toPx(), androidx.compose.ui.geometry.Offset(x, size.height / 2))
                else {
                    val y = size.height - 5.dp.toPx() - (m - 1) / 4f * (size.height - 10.dp.toPx())
                    drawCircle(tint.copy(alpha = 0.45f + m * 0.11f), 5.dp.toPx(), androidx.compose.ui.geometry.Offset(x, y))
                }
            }
        }
    }
}

/** Phone time per hour of the day, as thin bars, with the busiest hour in full color. */
@Composable
private fun HourBars(byHour: List<Long>, peak: Int, tint: Color) {
    val max = (byHour.maxOrNull() ?: 1L).coerceAtLeast(1L).toFloat()
    androidx.compose.foundation.Canvas(Modifier.fillMaxWidth().height(26.dp)) {
        val gap = 1.5f.dp.toPx()
        val bw = (size.width - gap * 23) / 24
        byHour.forEachIndexed { i, v ->
            val h = (v / max * size.height).coerceAtLeast(2.dp.toPx())
            drawRoundRect(
                if (i == peak) tint else tint.copy(alpha = 0.35f),
                androidx.compose.ui.geometry.Offset(i * (bw + gap), size.height - h),
                androidx.compose.ui.geometry.Size(bw, h),
                androidx.compose.ui.geometry.CornerRadius(bw / 2),
            )
        }
    }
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

