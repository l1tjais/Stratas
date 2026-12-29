package com.l1tjais.stratas.ui.progress

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.l1tjais.stratas.data.Goal
import com.l1tjais.stratas.data.GoalKind
import com.l1tjais.stratas.data.Goals
import com.l1tjais.stratas.data.Step
import com.l1tjais.stratas.goals.Point
import com.l1tjais.stratas.goals.Reading
import com.l1tjais.stratas.goals.Sources
import com.l1tjais.stratas.goals.Span
import com.l1tjais.stratas.learn.History
import com.l1tjais.stratas.ui.Stratas
import com.l1tjais.stratas.ui.home.LocalEnv
import com.l1tjais.stratas.health.healthHidden
import com.l1tjais.stratas.ui.home.Tint
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Which goal to open when the Progress tab shows, for example after a tap on Today. */
object GoalNav {
    val open = mutableStateOf<String?>(null)
}

/** Your logged days, your answers and your phone time per day, ready for goals to read. */
@Composable
fun rememberSources(): Sources {
    val env = LocalEnv.current
    val context = LocalContext.current
    val saved by produceState(emptyMap<LocalDate, Long>()) {
        value = withContext(Dispatchers.IO) { runCatching { History.all(context).associate { it.date to it.screenMs } }.getOrDefault(emptyMap()) }
    }
    val recent = env.insights?.perDay?.associate { it.date to it.screenMs } ?: emptyMap()
    return remember(saved, recent) {
        Sources(env.days, env.answers, (saved + recent).mapValues { it.value / 3_600_000f }, env.board.healthHidden(com.l1tjais.stratas.health.HealthPart.Weight))
    }
}

val Goal.tintColor: Color @Composable get() = (Tint.entries.firstOrNull { it.name == tint } ?: defaultTint).color

val Goal.defaultTint get() = when (kind) {
    GoalKind.Weight -> Tint.Rose
    GoalKind.Screen -> Tint.Gold
    GoalKind.Walk -> Tint.Sky
    GoalKind.Sleep -> Tint.Lavender
    GoalKind.Moves -> Tint.Sage
    GoalKind.Touch -> Tint.Rose
    GoalKind.Money -> Tint.Gold
    GoalKind.Habit -> Tint.Coral
    GoalKind.Number -> Tint.Sky
    GoalKind.Steps -> Tint.Lavender
}

/**
 * The progress bar every goal gets: filled from where you started to where you are,
 * with a small sun at "now", and the start and target written underneath.
 */
@Composable
fun GoalBar(r: Reading, tint: Color, startText: String?, targetText: String?, height: Int = 10) {
    val c = Stratas.colors
    val f by animateFloatAsState(if (r.hasData) r.fraction else 0f, tween(1100, easing = FastOutSlowInEasing), label = "goal")
    Canvas(Modifier.fillMaxWidth().height((height + 6).dp)) {
        val h = height.dp.toPx()
        val y = size.height / 2
        val r0 = h / 2
        drawLine(c.chip, Offset(r0, y), Offset(size.width - r0, y), h, StrokeCap.Round)
        val x = r0 + (size.width - 2 * r0) * f
        if (f > 0f) drawLine(tint, Offset(r0, y), Offset(x, y), h, StrokeCap.Round)
        drawCircle(Color(0xFFF6D58E), size.height / 2, Offset(x.coerceIn(size.height / 2, size.width - size.height / 2), y))
        drawCircle(c.card, size.height / 2, Offset(x.coerceIn(size.height / 2, size.width - size.height / 2), y), style = Stroke(2.dp.toPx()))
    }
    if (startText != null || targetText != null) {
        Spacer(Modifier.height(6.dp))
        Row {
            Text(startText ?: "", style = MaterialTheme.typography.bodySmall, color = c.subtext, modifier = Modifier.weight(1f), maxLines = 1)
            Text(targetText ?: "", style = MaterialTheme.typography.bodySmall, color = c.subtext, textAlign = TextAlign.End, maxLines = 1)
        }
    }
}

/** A step with a round tick. Ticking it gives a little bounce. */
@Composable
fun StepRow(step: Step, tint: Color, highlight: Boolean = false, trailing: (@Composable () -> Unit)? = null, onToggle: () -> Unit) {
    val c = Stratas.colors
    val bounce = remember(step.id) { Animatable(1f) }
    LaunchedEffect(step.isDone) {
        if (step.isDone && step.done == LocalDate.now()) { bounce.snapTo(0.6f); bounce.animateTo(1f, androidx.compose.animation.core.spring(dampingRatio = 0.35f, stiffness = 300f)) }
    }
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
            .then(if (highlight) Modifier.background(tint.copy(alpha = 0.14f)) else Modifier)
            .clickable(onClick = onToggle).padding(horizontal = if (highlight) 10.dp else 0.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            if (step.isDone) Icons.Outlined.CheckCircle else Icons.Outlined.RadioButtonUnchecked,
            if (step.isDone) "Done" else "Not done",
            tint = if (step.isDone || highlight) tint else c.subtext,
            modifier = Modifier.size(24.dp).scale(bounce.value),
        )
        Spacer(Modifier.width(12.dp))
        Text(
            step.text,
            style = MaterialTheme.typography.bodyLarge.copy(fontWeight = if (highlight) FontWeight.SemiBold else FontWeight.Normal),
            color = if (step.isDone) c.subtext else c.text,
            modifier = Modifier.weight(1f),
            maxLines = 3,
            overflow = TextOverflow.Ellipsis,
        )
        trailing?.invoke()
    }
}

/** A soft line that shows for a moment after a step is ticked off. */
@Composable
fun Cheer(key: Int, tint: Color) {
    val shown = remember { mutableStateOf(false) }
    val lines = listOf("Nice. One step closer.", "Done. That counts.", "Good one. Keep it small and steady.", "Another one down.")
    LaunchedEffect(key) { if (key > 0) { shown.value = true; delay(2600); shown.value = false } }
    AnimatedVisibility(shown.value, enter = fadeIn(tween(300)) + expandVertically(tween(300)), exit = fadeOut(tween(400)) + shrinkVertically(tween(400))) {
        Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            RisingSun(tint, Modifier.size(28.dp, 16.dp))
            Spacer(Modifier.width(8.dp))
            Text(lines[(key - 1).mod(lines.size)], style = MaterialTheme.typography.bodyMedium, color = tint)
        }
    }
}

/** A tiny half sun that rises over a line, like the logo. Used to celebrate softly. */
@Composable
fun RisingSun(color: Color, modifier: Modifier) {
    val rise = remember { Animatable(0f) }
    LaunchedEffect(Unit) { rise.animateTo(1f, tween(1200, easing = FastOutSlowInEasing)) }
    Canvas(modifier) {
        val base = size.height * 0.92f
        val r = size.width * 0.32f
        val cy = base + r * (1f - rise.value) * 0.9f
        clipRect(bottom = base) { drawCircle(color, r, Offset(size.width / 2, cy)) }
        drawLine(color.copy(alpha = 0.6f), Offset(0f, base), Offset(size.width, base), 1.5.dp.toPx(), StrokeCap.Round)
    }
}

/**
 * A goal's line over weeks or months, with a dashed line at the target.
 * Points are real logged data only; with fewer than two there's no line, just a note.
 */
@Composable
fun GoalChart(points: List<Point>, target: Float?, start: Float?, span: Span, tint: Color, label: (Float) -> String) {
    val c = Stratas.colors
    if (points.size < 2) {
        Text(
            if (span == Span.Weeks) "The line appears after your second week." else "The line appears after your second month. Try Weeks for now.",
            style = MaterialTheme.typography.bodyMedium,
            color = c.subtext,
            modifier = Modifier.padding(vertical = 12.dp),
        )
        return
    }
    val draw = remember(points) { Animatable(0f) }
    LaunchedEffect(points) { draw.animateTo(1f, tween(900, easing = FastOutSlowInEasing)) }
    val values = points.map { it.value } + listOfNotNull(target, start)
    val lo = values.min()
    val hi = values.max()
    val pad = ((hi - lo) * 0.15f).coerceAtLeast(0.5f)
    val min = lo - pad
    val max = hi + pad
    Row {
        Column(Modifier.weight(1f)) {
            Canvas(Modifier.fillMaxWidth().height(140.dp)) {
                fun x(i: Int) = if (points.size == 1) size.width / 2 else i * size.width / (points.size - 1)
                fun y(v: Float) = size.height - (v - min) / (max - min) * size.height
                // Soft guide lines.
                for (k in 0..2) drawLine(c.line.copy(alpha = 0.6f).compositeOn(c.chip), Offset(0f, size.height * k / 2f), Offset(size.width, size.height * k / 2f), 1.dp.toPx())
                target?.let { t ->
                    drawLine(tint.copy(alpha = 0.7f), Offset(0f, y(t)), Offset(size.width, y(t)), 1.5.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 10f)))
                }
                val path = Path()
                points.forEachIndexed { i, p -> if (i == 0) path.moveTo(x(i), y(p.value)) else path.lineTo(x(i), y(p.value)) }
                val shown = (points.size - 1) * draw.value
                // Draw the line only as far as the animation has reached, so it grows from the start.
                clipRect(right = x(0) + (size.width) * (shown / (points.size - 1).coerceAtLeast(1))) {
                    drawPath(path, tint, style = Stroke(3.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
                }
                points.forEachIndexed { i, p ->
                    if (i <= shown + 0.01f) {
                        val last = i == points.lastIndex
                        drawCircle(if (last) Color(0xFFF6D58E) else tint, if (last) 6.dp.toPx() else 3.5.dp.toPx(), Offset(x(i), y(p.value)))
                    }
                }
            }
            Spacer(Modifier.height(6.dp))
            Row {
                val fmt = DateTimeFormatter.ofPattern(if (span == Span.Weeks) "MMM d" else "MMM", Locale.getDefault())
                Text(points.first().day.format(fmt), style = MaterialTheme.typography.bodySmall, color = c.subtext, modifier = Modifier.weight(1f))
                Text(if (span == Span.Weeks) "This week" else "This month", style = MaterialTheme.typography.bodySmall, color = c.subtext)
            }
        }
        Spacer(Modifier.width(10.dp))
        // Labels sit at the height they stand for: the top, the bottom, and the goal line.
        Box(Modifier.height(140.dp)) {
            fun at(v: Float) = (140f * (1f - (v - min) / (max - min)) - 8f).coerceIn(0f, 124f).dp
            val goalAt = target?.let { at(it) }
            if (goalAt == null || goalAt > 22.dp) Text(label(max), style = MaterialTheme.typography.labelSmall, color = c.subtext)
            if (goalAt == null || goalAt < 102.dp) Text(label(min), style = MaterialTheme.typography.labelSmall, color = c.subtext, modifier = Modifier.offset(y = 124.dp))
            if (target != null && goalAt != null) Text("Goal " + label(target), style = MaterialTheme.typography.labelSmall, color = tint, modifier = Modifier.offset(y = goalAt))
        }
    }
}

private fun Color.compositeOn(under: Color) = Color(
    red = red * alpha + under.red * (1 - alpha),
    green = green * alpha + under.green * (1 - alpha),
    blue = blue * alpha + under.blue * (1 - alpha),
)

/** Weeks or months. */
@Composable
fun SpanSwitch(span: Span, onSpan: (Span) -> Unit) {
    val c = Stratas.colors
    Row(Modifier.clip(RoundedCornerShape(50)).background(c.chip).padding(3.dp)) {
        Span.entries.forEach { s ->
            val on = s == span
            Box(
                Modifier.clip(RoundedCornerShape(50)).background(if (on) c.card else Color.Transparent)
                    .then(if (on) Modifier.border(1.dp, c.line, RoundedCornerShape(50)) else Modifier)
                    .clickable { onSpan(s) }.padding(horizontal = 14.dp, vertical = 6.dp),
            ) { Text(s.name, style = MaterialTheme.typography.labelMedium, color = if (on) c.text else c.subtext) }
        }
    }
}

/** A small rounded tag, like "On track". */
@Composable
fun Tag(text: String, color: Color) {
    Box(Modifier.clip(RoundedCornerShape(50)).background(color.copy(alpha = 0.16f)).padding(horizontal = 10.dp, vertical = 4.dp)) {
        Text(text, style = MaterialTheme.typography.labelMedium, color = color, maxLines = 1)
    }
}

/** Ticking a step that is today's one thing also ticks today's one thing, and the other way round. */
fun tickStep(goals: Goals, days: com.l1tjais.stratas.data.Days, goal: Goal, step: Step) {
    val done = !step.isDone
    goals.setStepDone(goal.id, step.id, done)
    if (days.text(Goals.ONE_STEP) == "${goal.id}/${step.id}") days.put(com.l1tjais.stratas.data.Days.ONE_DONE, if (done) "yes" else null)
}

/** Makes a step today's one thing on the main card. */
fun makeOneThing(days: com.l1tjais.stratas.data.Days, goal: Goal, step: Step) {
    days.put(com.l1tjais.stratas.data.Days.ONE, step.text)
    days.put(com.l1tjais.stratas.data.Days.ONE_DONE, null)
    days.put(Goals.ONE_STEP, "${goal.id}/${step.id}")
}
