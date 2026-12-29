package com.l1tjais.stratas.ui.health

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Bedtime
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DirectionsRun
import androidx.compose.material.icons.outlined.DirectionsWalk
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.MonitorWeight
import androidx.compose.material.icons.outlined.Restaurant
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.WaterDrop
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.l1tjais.stratas.Away
import com.l1tjais.stratas.data.Answers
import com.l1tjais.stratas.data.Board
import com.l1tjais.stratas.data.Days
import com.l1tjais.stratas.data.Q
import com.l1tjais.stratas.health.HealthKeys
import com.l1tjais.stratas.health.HealthLink
import com.l1tjais.stratas.health.HealthPart
import com.l1tjais.stratas.health.Heading
import com.l1tjais.stratas.health.Move
import com.l1tjais.stratas.health.TrendPoint
import com.l1tjais.stratas.health.addMove
import com.l1tjais.stratas.health.autoTickHabits
import com.l1tjais.stratas.health.caloriesOn
import com.l1tjais.stratas.health.healthHidden
import com.l1tjais.stratas.health.healthyMinKg
import com.l1tjais.stratas.health.meals
import com.l1tjais.stratas.health.moves
import com.l1tjais.stratas.health.myMoves
import com.l1tjais.stratas.health.outlook
import com.l1tjais.stratas.health.removeMeal
import com.l1tjais.stratas.health.removeMyMove
import com.l1tjais.stratas.health.sleepGoalMinutes
import com.l1tjais.stratas.health.sleepHit
import com.l1tjais.stratas.health.sleepMinutes
import com.l1tjais.stratas.health.sleepShared
import com.l1tjais.stratas.health.sleepWords
import com.l1tjais.stratas.health.steps
import com.l1tjais.stratas.health.stepsGoal
import com.l1tjais.stratas.health.stepsHit
import com.l1tjais.stratas.health.stepsShared
import com.l1tjais.stratas.health.stepsWords
import com.l1tjais.stratas.health.streak
import com.l1tjais.stratas.health.tooFast
import com.l1tjais.stratas.health.waterGoal
import com.l1tjais.stratas.health.weeklyPace
import com.l1tjais.stratas.health.weightTrend
import com.l1tjais.stratas.health.weightWords
import com.l1tjais.stratas.ui.AccentButton
import com.l1tjais.stratas.ui.SectionLabel
import com.l1tjais.stratas.ui.SkyPhase
import com.l1tjais.stratas.ui.SoftButton
import com.l1tjais.stratas.ui.Stratas
import com.l1tjais.stratas.ui.StratasCard
import com.l1tjais.stratas.ui.home.LocalEnv
import com.l1tjais.stratas.ui.home.MiniBars
import com.l1tjais.stratas.ui.home.MiniPill
import com.l1tjais.stratas.ui.home.Ring
import com.l1tjais.stratas.ui.home.SkyPage
import com.l1tjais.stratas.ui.home.Small
import com.l1tjais.stratas.ui.home.Tint
import com.l1tjais.stratas.ui.setup.metric
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.time.temporal.ChronoUnit
import java.util.Locale
import kotlin.math.abs

/** Which health sheet is open, from the Health page, a card or the plus button. */
sealed interface HealthSheet {
    data object Weight : HealthSheet
    data object Meal : HealthSheet
    data class Move(val idea: MoveIdea? = null) : HealthSheet
    data object Steps : HealthSheet
    data object Sleep : HealthSheet
    data object Plan : HealthSheet
}

/**
 * Health: one clear answer on top (how your weight is really going, if you track it), then
 * today's steps, sleep and water, food in two taps, moving, and the last week of sleep and steps.
 * Fills in by itself from Samsung Health through Health Connect when you allow it, and works
 * just as well by hand.
 */
@Composable
fun HealthPage(board: Board, phase: SkyPhase) {
    val env = LocalEnv.current
    val a = env.answers
    val d = env.days
    @Suppress("UNUSED_EXPRESSION") env.minute
    val today = d.today()
    var sheet by remember { mutableStateOf<HealthSheet?>(null) }
    val link = rememberHealthLink()
    fun shown(p: HealthPart) = !board.healthHidden(p)
    SkyPage(
        board, phase, today.dayOfWeek.getDisplayName(TextStyle.FULL, Locale.getDefault()) + " · " + today.format(DateTimeFormatter.ofPattern("MMM d", Locale.getDefault())), "Health",
        action = { tint -> IconButton({ sheet = HealthSheet.Plan }) { Icon(Icons.Outlined.Tune, "Health settings", tint = tint) } },
    ) {
        if (link.offer) ConnectCard(link)
        if (shown(HealthPart.Weight)) WeightCard({ sheet = HealthSheet.Weight }, { sheet = HealthSheet.Plan })
        if (shown(HealthPart.Today)) TodayRings(board, { sheet = it })
        if (shown(HealthPart.Food)) FoodCard(board) { sheet = HealthSheet.Meal }
        if (shown(HealthPart.Moves)) MovesCard { sheet = it }
        if (shown(HealthPart.Sleep)) SleepWeek { sheet = HealthSheet.Sleep }
        if (shown(HealthPart.Steps)) StepsWeek { sheet = HealthSheet.Steps }
        if (!link.offer) LinkCard(link)
        Text(
            "What you log stays on this phone. Stratas is here to help you notice, not to give medical advice: for anything about your health, ask a doctor.",
            style = MaterialTheme.typography.bodySmall, color = Stratas.colors.subtext, textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().padding(top = 4.dp, start = 8.dp, end = 8.dp),
        )
    }
    sheet?.let { HealthSheets(it, link) { s -> sheet = s } }
}

// ---------- Filling in by itself ----------

/** Health Connect, as the Health page sees it: is it there, what may Stratas read, and a way to ask. */
class LinkState(
    val state: HealthLink.State,
    val granted: Set<String>,
    val linked: Boolean,
    val dismissed: Boolean,
    val ask: () -> Unit,
    val refresh: () -> Unit,
    val dismiss: () -> Unit,
) {
    val connected get() = granted.isNotEmpty()
    /** Offer it near the top only until you've said yes or not now. */
    val offer get() = state != HealthLink.State.Missing && !connected && !dismissed && !linked
}

@Composable
fun rememberHealthLink(): LinkState {
    val env = LocalEnv.current
    val context = LocalContext.current
    val board = env.board
    val scope = rememberCoroutineScope()
    val state = remember { HealthLink.state(context) }
    var granted by remember { mutableStateOf(emptySet<String>()) }
    var tick by remember { mutableIntStateOf(0) }
    LaunchedEffect(tick, env.minute / 5) { granted = HealthLink.granted(context) }
    val launcher = rememberLauncherForActivityResult(HealthLink.requestContract()) { got ->
        granted = got
        board[HealthKeys.LINKED] = "yes"
        if (got.isEmpty()) Toast.makeText(context, "Nothing was allowed. Everything still works by hand.", Toast.LENGTH_LONG).show()
        else scope.launch {
            HealthLink.sync(context, env.days, board, force = true)
            autoTickHabits(env.answers, env.days)
            Toast.makeText(context, "Connected. Your steps, sleep and workouts now fill in by themselves.", Toast.LENGTH_LONG).show()
        }
    }
    return LinkState(
        state, granted, board[HealthKeys.LINKED] == "yes", board["hc_dismissed"] == "yes",
        ask = {
            Away.markOwnTrip()
            when (state) {
                HealthLink.State.Ready -> runCatching { launcher.launch(HealthLink.permissions(!board.healthHidden(HealthPart.Weight))) }
                    .onFailure { Toast.makeText(context, "Health Connect didn't open. Try again from Health settings.", Toast.LENGTH_LONG).show() }
                HealthLink.State.NeedsUpdate -> runCatching { context.startActivity(HealthLink.updateIntent()) }
                HealthLink.State.Missing -> Unit
            }
        },
        refresh = {
            scope.launch {
                val ok = HealthLink.sync(context, env.days, board, force = true)
                autoTickHabits(env.answers, env.days)
                granted = HealthLink.granted(context)
                tick++
                Toast.makeText(context, if (ok) "Up to date" else "Couldn't read from Health Connect", Toast.LENGTH_SHORT).show()
            }
        },
        dismiss = { board["hc_dismissed"] = "yes" },
    )
}

@Composable
private fun ConnectCard(link: LinkState) {
    StratasCard {
        SectionLabel("Fill this in by itself", Icons.Outlined.Sync, Tint.Sky.color)
        Spacer(Modifier.height(10.dp))
        Text("Use your Samsung Health data", style = MaterialTheme.typography.titleLarge, color = Stratas.colors.text)
        Spacer(Modifier.height(6.dp))
        Small(
            if (link.state == HealthLink.State.NeedsUpdate) "Health Connect needs an update first. After that, Stratas can read your steps, sleep, weight and workouts from Samsung Health and your watch."
            else "Stratas can read your steps, sleep, weight and workouts from Samsung Health and your watch, so you don't have to type them. It only reads, and it all stays on this phone.",
            6,
        )
        Spacer(Modifier.height(14.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            AccentButton(if (link.state == HealthLink.State.NeedsUpdate) "Update" else "Connect", link.ask)
            SoftButton("Not now", link.dismiss)
        }
    }
}

/** At the bottom: where things come from, and a way to connect, refresh or change it. */
@Composable
private fun LinkCard(link: LinkState) {
    val env = LocalEnv.current
    val context = LocalContext.current
    val c = Stratas.colors
    if (link.state == HealthLink.State.Missing) return
    StratasCard {
        SectionLabel("Filling in by itself", Icons.Outlined.Sync, Tint.Sky.color)
        Spacer(Modifier.height(8.dp))
        if (link.connected) {
            val from = env.board.list(HealthKeys.SOURCES).filter { it != "your phone" }.ifEmpty { listOf("Samsung Health") }.joinToString(" and ")
            Text("From $from", style = MaterialTheme.typography.titleMedium, color = c.text)
            val what = listOfNotNull(
                "steps".takeIf { HealthLink.STEPS in link.granted }, "sleep".takeIf { HealthLink.SLEEP in link.granted },
                "weight".takeIf { HealthLink.WEIGHT in link.granted }, "workouts".takeIf { HealthLink.EXERCISE in link.granted },
            )
            val last = env.board[HealthKeys.LAST_SYNC]?.toLongOrNull()?.let { ago(it) }
            Small(listOfNotNull(what.joinToString(", ").replaceFirstChar { it.uppercase() }, last?.let { "updated $it" }).joinToString(" · "), 3)
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                SoftButton("Refresh", link.refresh)
                SoftButton("Change", { Away.markOwnTrip(); runCatching { context.startActivity(HealthLink.settingsIntent()) } })
            }
        } else {
            Small("Steps, sleep, weight and workouts can come from Samsung Health and your watch. Everything also works by hand.", 4)
            Spacer(Modifier.height(12.dp))
            AccentButton(if (link.state == HealthLink.State.NeedsUpdate) "Update Health Connect" else "Connect", link.ask)
        }
    }
}

private fun ago(ms: Long): String {
    val min = (System.currentTimeMillis() - ms) / 60_000
    return when {
        min < 1 -> "just now"
        min < 60 -> "$min min ago"
        min < 24 * 60 -> "${min / 60} h ago"
        else -> "${min / (24 * 60)} days ago"
    }
}

// ---------- Weight ----------

@Composable
private fun WeightCard(onLog: () -> Unit, onGoal: () -> Unit) {
    val env = LocalEnv.current
    val a = env.answers
    val c = Stratas.colors
    val rose = Tint.Rose.color
    val metric = a.metric()
    val today = env.days.today()
    val weights = env.days.weights()
    val trend = remember(weights) { weightTrend(weights) }
    val goal = a.float(Q.GOAL_WEIGHT)
    val now = trend.lastOrNull()
    val pace = remember(weights, today) { weeklyPace(weights, today) }
    val o = outlook(now?.trend, goal, pace, today)
    var why by rememberSaveable { mutableStateOf(false) }
    fun w(kg: Float) = weightWords(kg, metric)
    StratasCard {
        SectionLabel("Weight", Icons.Outlined.MonitorWeight, rose)
        Spacer(Modifier.height(10.dp))
        if (now == null) {
            Text("Your first weigh-in", style = MaterialTheme.typography.titleLarge, color = c.text)
            Spacer(Modifier.height(6.dp))
            Small("In the morning, before breakfast, works best. Two or three times a week is plenty: Stratas draws a calm trend line through them.", 5)
            Spacer(Modifier.height(14.dp))
            AccentButton("Log weight", onLog)
            return@StratasCard
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(w(now.trend), style = MaterialTheme.typography.displaySmall.copy(fontWeight = FontWeight.SemiBold), color = c.text, maxLines = 1)
                val last = weights.last()
                Text(
                    "your trend · last weigh-in ${w(last.second)} ${dayWords(last.first, today)}",
                    style = MaterialTheme.typography.bodyMedium, color = c.subtext, maxLines = 2,
                )
            }
            // From where you started (your setup answer, or the first weigh-in) to your goal.
            if (goal != null) {
                val start = a.float(Q.WEIGHT) ?: weights.first().second
                val f = if (abs(goal - start) < 0.1f) 1f else ((start - now.trend) / (start - goal)).coerceIn(0f, 1f)
                Ring(f, rose, 76.dp, 8.dp) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("${(f * 100).toInt()}%", style = MaterialTheme.typography.titleMedium, color = c.text)
                        Text("there", style = MaterialTheme.typography.labelSmall, color = c.subtext)
                    }
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        Text(weightSentence(o, goal, metric, weights.size), style = MaterialTheme.typography.bodyLarge, color = c.text)
        changeLine(trend, today, metric)?.let { Spacer(Modifier.height(4.dp)); Small(it, 2) }
        if (tooFast(pace, now.trend)) {
            Spacer(Modifier.height(8.dp))
            Small("That's faster than about 1% a week. A slower pace is easier to keep and kinder to your body.", 4)
        }
        val floor = healthyMinKg(a.float(Q.HEIGHT))
        if (goal != null && goal < floor) {
            Spacer(Modifier.height(8.dp))
            Small("Your goal is below a healthy weight for your height. A goal of at least ${w(floor)} is safer; a doctor can help you pick one.", 4)
        }
        if (trend.size >= 2) {
            Spacer(Modifier.height(14.dp))
            WeightChart(trend.filter { !it.day.isBefore(today.minusDays(90)) }, goal, rose)
        }
        Spacer(Modifier.height(14.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            AccentButton("Log weight", onLog)
            SoftButton(if (goal == null) "Set a goal" else "Change goal", onGoal)
        }
        Spacer(Modifier.height(8.dp))
        Row(
            Modifier.clip(RoundedCornerShape(12.dp)).clickable { why = !why }.padding(vertical = 6.dp, horizontal = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Why a trend?", style = MaterialTheme.typography.labelLarge, color = rose)
            Icon(if (why) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore, null, tint = rose, modifier = Modifier.size(18.dp))
        }
        AnimatedVisibility(why, enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) {
            Small(
                "Your weight goes up and down by a kilo or more from one day to the next: water, salt, a late dinner. That's normal and says nothing about how you're doing. " +
                    "The trend moves only a little with each weigh-in, so it shows where you're really heading. Days you skip don't count against you.",
                8,
            )
        }
    }
}

private fun dayWords(d: LocalDate, today: LocalDate) = when (val n = ChronoUnit.DAYS.between(d, today)) {
    0L -> "today"
    1L -> "yesterday"
    else -> "$n days ago"
}

/** One calm sentence about where your weight is heading. Never shame, never pressure. */
fun weightSentence(o: com.l1tjais.stratas.health.WeightOutlook, goal: Float?, metric: Boolean, count: Int): String {
    fun w(kg: Float) = weightWords(kg, metric)
    val pace = o.pace?.let { w(abs(it)) }
    val losing = goal != null && o.left != null && o.pace != null && o.pace < 0
    return when (o.heading) {
        Heading.Reached -> "You're at your goal. Keeping it steady is a win too."
        Heading.Unknown -> if (count < 3) "A few more weigh-ins and the trend settles. Two or three a week is plenty." else "Keep logging now and then, and the pace shows up here."
        Heading.Steady -> if (goal != null) "Steady lately, ${w(o.left ?: 0f)} from your goal. Small steps add up." else "Steady lately."
        Heading.Toward -> when {
            goal == null -> "Going down about $pace a week."
            o.eta != null -> "Heading the right way, about $pace a week. At this pace you'd reach ${w(goal)} around ${o.eta.format(DateTimeFormatter.ofPattern("MMM d", Locale.getDefault()))}."
            else -> "Heading the right way, slowly. ${w(o.left ?: 0f)} to go."
        }
        Heading.Away -> when {
            goal == null -> "Going up about $pace a week."
            losing || (o.pace ?: 0f) < 0 -> "Going down a little lately. The trend matters more than any single week."
            else -> "Up a little lately. It happens; the trend matters more than any single week."
        }
    }
}

/** "Down 1.2 kg in 4 weeks", from the trend now and about four weeks ago. */
private fun changeLine(trend: List<TrendPoint>, today: LocalDate, metric: Boolean): String? {
    val now = trend.lastOrNull() ?: return null
    val then = trend.lastOrNull { !it.day.isAfter(today.minusDays(28)) } ?: trend.first()
    val days = ChronoUnit.DAYS.between(then.day, now.day)
    if (days < 7) return null
    val diff = now.trend - then.trend
    val span = if (days >= 26) "${Math.round(days / 7f)} weeks" else "$days days"
    return when {
        abs(diff) < 0.1f -> "About the same as $span ago"
        diff < 0 -> "Down ${weightWords(-diff, metric)} in $span"
        else -> "Up ${weightWords(diff, metric)} in $span"
    }
}

/** Weigh-ins as soft dots, the trend as a line through them, and your goal as a dashed line when it's near. */
@Composable
private fun WeightChart(points: List<TrendPoint>, goal: Float?, color: Color) {
    val c = Stratas.colors
    if (points.size < 2) return
    Canvas(Modifier.fillMaxWidth().height(120.dp)) {
        val first = points.first().day
        val spanDays = ChronoUnit.DAYS.between(first, points.last().day).coerceAtLeast(1).toFloat()
        val vals = points.flatMap { listOfNotNull(it.weight, it.trend) }
        val lo0 = vals.min()
        val hi0 = vals.max()
        val showGoal = goal != null && goal >= lo0 - 3f && goal <= hi0 + 3f
        val lo = minOf(lo0, if (showGoal) goal!! else lo0) - 0.3f
        val hi = maxOf(hi0, if (showGoal) goal!! else hi0) + 0.3f
        val pad = 6.dp.toPx()
        fun x(d: LocalDate) = pad + ChronoUnit.DAYS.between(first, d) / spanDays * (size.width - 2 * pad)
        fun y(v: Float) = pad + (hi - v) / (hi - lo) * (size.height - 2 * pad)
        if (showGoal) drawLine(c.subtext.copy(alpha = 0.55f), Offset(0f, y(goal!!)), Offset(size.width, y(goal)), 1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f)))
        points.forEach { p -> p.weight?.let { drawCircle(color.copy(alpha = 0.35f), 3.dp.toPx(), Offset(x(p.day), y(it))) } }
        val path = Path()
        points.forEachIndexed { i, p -> if (i == 0) path.moveTo(x(p.day), y(p.trend)) else path.lineTo(x(p.day), y(p.trend)) }
        drawPath(path, color, style = Stroke(3.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
        drawCircle(color, 5.dp.toPx(), Offset(x(points.last().day), y(points.last().trend)))
    }
}

// ---------- Today: steps, sleep, water ----------

@Composable
private fun TodayRings(board: Board, open: (HealthSheet) -> Unit) {
    val env = LocalEnv.current
    val a = env.answers
    val d = env.days
    val c = Stratas.colors
    val context = LocalContext.current
    val today = d.today()
    val showSteps = !board.healthHidden(HealthPart.Steps)
    val showSleep = !board.healthHidden(HealthPart.Sleep)
    val showWater = !board.healthHidden(HealthPart.Water)
    if (!showSteps && !showSleep && !showWater) return
    StratasCard {
        SectionLabel("Today", Icons.Outlined.DirectionsWalk, Tint.Gold.color)
        Spacer(Modifier.height(14.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
            if (showSteps) {
                val n = d.steps(today)
                RingStat(Tint.Sky.color, (n ?: 0).toFloat() / a.stepsGoal(), Icons.Outlined.DirectionsWalk, n?.let { stepsWords(it) } ?: "–", "of ${stepsWords(a.stepsGoal())} steps") {
                    if (d.stepsShared(today)) Toast.makeText(context, "Your steps come from your phone and watch.", Toast.LENGTH_SHORT).show() else open(HealthSheet.Steps)
                }
            }
            if (showSleep) {
                val m = d.sleepMinutes(today)
                RingStat(Tint.Lavender.color, (m ?: 0).toFloat() / a.sleepGoalMinutes(), Icons.Outlined.Bedtime, m?.let { sleepWords(it) } ?: "–", "slept, of ${sleepWords(a.sleepGoalMinutes())}") { open(HealthSheet.Sleep) }
            }
            if (showWater) {
                val w = d.int(Days.WATER) ?: 0
                RingStat(Tint.Sky.color.copy(alpha = 0.85f), w.toFloat() / a.waterGoal(), Icons.Outlined.WaterDrop, "$w", "of ${a.waterGoal()} glasses") {
                    d.put(Days.WATER, w + 1)
                    Toast.makeText(context, "Glass ${w + 1} logged", Toast.LENGTH_SHORT).show()
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        val notes = listOfNotNull(
            "Steps and sleep fill in from your phone and watch".takeIf { d.stepsShared(today) || d.sleepShared(today) },
            "Tap water to add a glass".takeIf { showWater },
        )
        if (notes.isNotEmpty()) Small(notes.joinToString(". ") + ".", 3)
    }
}

@Composable
private fun RingStat(color: Color, fraction: Float, icon: ImageVector, value: String, line: String, onClick: () -> Unit) {
    val c = Stratas.colors
    Column(
        Modifier.width(100.dp).clip(RoundedCornerShape(20.dp)).clickable(onClick = onClick).padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Ring(fraction, color, 68.dp, 7.dp) { Icon(icon, null, tint = color, modifier = Modifier.size(22.dp)) }
        Spacer(Modifier.height(8.dp))
        Text(value, style = MaterialTheme.typography.titleMedium, color = c.text, maxLines = 1)
        Text(line, style = MaterialTheme.typography.bodySmall, color = c.subtext, maxLines = 2, textAlign = TextAlign.Center)
    }
}

// ---------- Food ----------

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FoodCard(board: Board, onAdd: () -> Unit) {
    val env = LocalEnv.current
    val d = env.days
    val a = env.answers
    val c = Stratas.colors
    val tint = Tint.Coral.color
    val today = d.today()
    val meals = d.meals(today)
    StratasCard {
        SectionLabel("Food", Icons.Outlined.Restaurant, tint)
        Spacer(Modifier.height(10.dp))
        Text(if (meals.isEmpty()) "Nothing logged yet today" else "${meals.size} ${if (meals.size == 1) "meal" else "meals"} today", style = MaterialTheme.typography.titleMedium, color = c.text)
        if (meals.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                meals.forEachIndexed { i, m ->
                    Chip(listOfNotNull(m.meal, m.kind.takeIf { it.isNotEmpty() }, m.kcal?.takeIf { board.caloriesOn }?.let { "$it kcal" }).joinToString(" · "), tint) { d.removeMeal(i, today) }
                }
            }
        }
        if (board.caloriesOn) {
            val kcal = meals.mapNotNull { it.kcal }.sum()
            val goal = a.int(Q.CALORIE_GOAL)
            if (kcal > 0 || goal != null) {
                Spacer(Modifier.height(8.dp))
                Small(if (goal != null) "${"%,d".format(kcal)} of your ${"%,d".format(goal)} kcal" else "${"%,d".format(kcal)} kcal so far", 1)
            }
        }
        // The last week, gently: how many of your meals were made at home or fresh.
        val week = (0..6).flatMap { d.meals(today.minusDays(it.toLong())) }
        if (week.size >= 3) {
            val good = week.count { it.kind == "Home-cooked" || it.kind == "Fresh & light" }
            Spacer(Modifier.height(8.dp))
            Small("$good of your last ${week.size} meals were home-cooked or fresh.", 2)
        } else {
            Spacer(Modifier.height(6.dp))
            Small("Two taps a meal: which one, and what kind. No counting unless you want it.", 3)
        }
        Spacer(Modifier.height(12.dp))
        AccentButton("Add a meal", onAdd)
    }
}

@Composable
private fun Chip(text: String, tint: Color, onRemove: (() -> Unit)?) {
    val c = Stratas.colors
    Row(
        Modifier.clip(RoundedCornerShape(50)).background(c.chip).padding(start = 12.dp, end = if (onRemove != null) 4.dp else 12.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(8.dp).clip(CircleShape).background(tint))
        Spacer(Modifier.width(8.dp))
        Text(text, style = MaterialTheme.typography.bodyMedium, color = c.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (onRemove != null) Box(
            Modifier.padding(start = 4.dp).size(24.dp).clip(CircleShape).clickable(onClick = onRemove),
            contentAlignment = Alignment.Center,
        ) { Icon(Icons.Outlined.Close, "Remove", tint = c.subtext, modifier = Modifier.size(14.dp)) }
    }
}

// ---------- Moving ----------

@Composable
private fun MovesCard(open: (HealthSheet) -> Unit) {
    val env = LocalEnv.current
    val d = env.days
    val c = Stratas.colors
    val context = LocalContext.current
    val sage = Tint.Sage.color
    val today = d.today()
    val moves = d.moves(today)
    val mine = d.myMoves(today)
    StratasCard {
        SectionLabel("Moving", Icons.Outlined.DirectionsRun, sage)
        Spacer(Modifier.height(10.dp))
        if (moves.isEmpty()) Text("No workout yet today", style = MaterialTheme.typography.titleMedium, color = c.text)
        else moves.forEach { m ->
            Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(10.dp).clip(CircleShape).background(sage))
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text("${m.type} · ${m.minutes} min", style = MaterialTheme.typography.titleSmall, color = c.text)
                    Text(listOfNotNull(m.time?.toString()?.take(5), if (m.shared) "from your phone or watch" else "you logged it").joinToString(" · "), style = MaterialTheme.typography.bodySmall, color = c.subtext)
                }
                // Only what you logged yourself can be removed here; shared workouts belong to Samsung Health.
                val mineAt = mine.indexOf(m.copy(shared = false))
                if (!m.shared && mineAt >= 0) IconButton({ d.removeMyMove(mineAt, today) }) { Icon(Icons.Outlined.Close, "Remove", tint = c.subtext, modifier = Modifier.size(18.dp)) }
            }
        }
        val week = (0..6).count { d.moves(today.minusDays(it.toLong())).isNotEmpty() }
        if (week > 0) {
            Spacer(Modifier.height(4.dp))
            Small("You moved on $week of the last 7 days.", 2)
        }
        Spacer(Modifier.height(14.dp))
        // A couple of short ideas that need no equipment and no screen: read it once, put the phone down.
        var shift by rememberSaveable { mutableIntStateOf(0) }
        val ideas = ideasFor(today, shift)
        SectionLabel("Short ideas, no equipment")
        Spacer(Modifier.height(8.dp))
        ideas.forEach { idea ->
            Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("${idea.title} · ${idea.minutes} min", style = MaterialTheme.typography.titleSmall, color = c.text)
                    Text(idea.how, style = MaterialTheme.typography.bodySmall, color = c.subtext, maxLines = 3)
                }
                Spacer(Modifier.width(10.dp))
                androidx.compose.runtime.CompositionLocalProvider(com.l1tjais.stratas.ui.home.LocalTint provides sage) {
                    MiniPill("Did it", {
                        d.addMove(Move(idea.type, idea.minutes, java.time.LocalTime.now().minusMinutes(idea.minutes.toLong()).withSecond(0).withNano(0)), today)
                        autoTickHabits(env.answers, d)
                        Toast.makeText(context, "Nice. ${idea.title} logged.", Toast.LENGTH_SHORT).show()
                    }, filled = false)
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            AccentButton("Log a workout", { open(HealthSheet.Move()) })
            SoftButton("More", { shift++ })
        }
    }
}

// ---------- Sleep and steps over the week ----------

@Composable
private fun SleepWeek(onLog: () -> Unit) {
    val env = LocalEnv.current
    val a = env.answers
    val d = env.days
    val c = Stratas.colors
    val tint = Tint.Lavender.color
    val today = d.today()
    val week = (6 downTo 0).map { today.minusDays(it.toLong()) }
    val mins = week.map { d.sleepMinutes(it) }
    val goal = a.sleepGoalMinutes()
    StratasCard {
        SectionLabel("Sleep", Icons.Outlined.Bedtime, tint)
        Spacer(Modifier.height(10.dp))
        val last = mins.last()
        Text(if (last != null) "${sleepWords(last)} last night" else "Last night isn't logged", style = MaterialTheme.typography.titleMedium, color = c.text)
        val bed = d.text(HealthKeys.HC_BED, today)
        val wake = d.text(HealthKeys.HC_WAKE, today)
        if (bed != null && wake != null && d.sleepShared(today)) Small("Asleep around $bed, up at $wake", 1)
        if (mins.count { it != null } >= 2) {
            Spacer(Modifier.height(12.dp))
            MiniBars(mins.map { (it ?: 0) / 60f }, tint, height = 52.dp, limit = goal / 60f)
            DayLetters(week, today)
            val avg = mins.filterNotNull().average().toInt()
            val hits = week.count { d.sleepHit(a, it) }
            Spacer(Modifier.height(8.dp))
            Small("${sleepWords(avg)} a night on average, goal ${sleepWords(goal)}. Enough sleep on $hits of the last ${week.size} nights.", 3)
        }
        Spacer(Modifier.height(12.dp))
        SoftButton(if (last == null) "Log last night" else "Change last night", onLog)
    }
}

@Composable
private fun StepsWeek(onLog: () -> Unit) {
    val env = LocalEnv.current
    val a = env.answers
    val d = env.days
    val c = Stratas.colors
    val tint = Tint.Sky.color
    val today = d.today()
    val week = (6 downTo 0).map { today.minusDays(it.toLong()) }
    val steps = week.map { d.steps(it) }
    val goal = a.stepsGoal()
    StratasCard {
        SectionLabel("Steps", Icons.Outlined.DirectionsWalk, tint)
        Spacer(Modifier.height(10.dp))
        if (steps.all { it == null }) {
            Text("No steps yet", style = MaterialTheme.typography.titleMedium, color = c.text)
            Small("Connect Samsung Health and they fill in by themselves, or add them by hand.", 3)
        } else {
            val run = streak(today) { d.stepsHit(a, it) }
            Text(if (run >= 2) "Goal reached $run days in a row" else "${week.count { d.stepsHit(a, it) }} of 7 days at your goal", style = MaterialTheme.typography.titleMedium, color = c.text)
            Spacer(Modifier.height(12.dp))
            MiniBars(steps.map { (it ?: 0).toFloat() }, tint, height = 52.dp, limit = goal.toFloat())
            DayLetters(week, today)
            val full = week.dropLast(1).mapNotNull { d.steps(it) }
            if (full.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                Small("About ${stepsWords(full.average().toInt())} a day this week, goal ${stepsWords(goal)}.", 2)
            }
        }
        if (!d.stepsShared(today)) {
            Spacer(Modifier.height(12.dp))
            SoftButton("Add steps by hand", onLog)
        }
    }
}

@Composable
private fun DayLetters(week: List<LocalDate>, today: LocalDate) {
    val c = Stratas.colors
    Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        week.forEach { day ->
            Text(
                day.dayOfWeek.getDisplayName(TextStyle.NARROW, Locale.getDefault()),
                style = MaterialTheme.typography.labelSmall, color = if (day == today) c.accent else c.subtext,
                textAlign = TextAlign.Center, modifier = Modifier.weight(1f),
            )
        }
    }
}

// ---------- Ideas for moving ----------

/** A short way to move that needs no equipment and no screen. */
data class MoveIdea(val title: String, val how: String, val minutes: Int, val type: String)

val MoveIdeas = listOf(
    MoveIdea("A walk, phone in your pocket", "Out the door and back. Look up, not down.", 10, "Walk"),
    MoveIdea("Squats, push-ups, plank", "10 squats, 10 push-ups (against a wall is fine), a 30-second plank. Twice.", 8, "Home workout"),
    MoveIdea("Stairs", "Up and down the stairs five times, at your own pace.", 5, "Home workout"),
    MoveIdea("Stretch it out", "Neck, shoulders, back, hips, legs: about 30 seconds each.", 5, "Stretching"),
    MoveIdea("Three songs", "Music on, screen off. Move however you like.", 10, "Dance"),
    MoveIdea("A walk after eating", "A slow 15 minutes after a meal. You'll feel lighter.", 15, "Walk"),
    MoveIdea("Wall sit and calf raises", "30 seconds against a wall, then 20 calf raises. Three rounds.", 6, "Home workout"),
    MoveIdea("A brisk walk", "20 minutes, a bit faster than usual, so talking takes a little effort.", 20, "Walk"),
)

/** Two ideas for the day, different each day, and different again with "Other ideas". */
fun ideasFor(day: LocalDate, shift: Int): List<MoveIdea> {
    val start = ((day.dayOfYear + shift * 2) % MoveIdeas.size + MoveIdeas.size) % MoveIdeas.size
    return listOf(MoveIdeas[start], MoveIdeas[(start + 1) % MoveIdeas.size])
}
