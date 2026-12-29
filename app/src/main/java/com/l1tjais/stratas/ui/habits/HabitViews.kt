package com.l1tjais.stratas.ui.habits

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.DoNotDisturbOn
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.l1tjais.stratas.data.Days
import com.l1tjais.stratas.data.Habits
import com.l1tjais.stratas.data.amount
import com.l1tjais.stratas.data.firstDay
import com.l1tjais.stratas.data.habitLog
import com.l1tjais.stratas.data.setAmount
import com.l1tjais.stratas.data.setHabitDone
import com.l1tjais.stratas.data.setSkipped
import com.l1tjais.stratas.habits.Habit
import com.l1tjais.stratas.habits.HabitKind
import com.l1tjais.stratas.habits.Status
import com.l1tjais.stratas.habits.amountWords
import com.l1tjais.stratas.habits.status
import com.l1tjais.stratas.habits.streak
import com.l1tjais.stratas.habits.weekCount
import com.l1tjais.stratas.habits.weekStart
import com.l1tjais.stratas.habits.words
import com.l1tjais.stratas.ui.Stratas
import com.l1tjais.stratas.ui.home.LocalEnv
import com.l1tjais.stratas.ui.home.Tint
import java.time.LocalDate

@Composable
fun rememberHabits(): Habits {
    val context = LocalContext.current
    return remember { Habits.get(context) }
}

/** How much one tap on plus adds: five minutes, or one of anything else. */
fun stepFor(h: Habit): Float = when {
    h.unit == "min" -> 5f
    (h.target ?: 0f) >= 1000f -> 500f
    (h.target ?: 0f) >= 30f -> 5f
    else -> 1f
}

/** A short line on how a habit stands today: this week's count, the amount, or a day off. */
fun todayLine(h: Habit, d: Days, today: LocalDate, first: java.time.DayOfWeek): String? {
    val log = d.habitLog()
    val st = h.status(today, today, log)
    val parts = buildList {
        if (st == Status.Off) add("Day off")
        if (h.schedule.weekly) h.weekCount(weekStart(today, first), today, log).let { (n, need) -> add("$n of $need this week") }
        h.target?.let { t -> add("${amountWords(d.amount(h, today) ?: 0f, "")} of ${amountWords(t, h.unit)}") }
        if (h.kind == HabitKind.Cut && st != Status.Done && st != Status.Off && h.target == null) add("Tick when you kept to it")
        if (st == Status.Open && h.small != null && h.target == null && h.kind == HabitKind.Build) add("Small version: ${h.small.replaceFirstChar { it.lowercase() }}")
        h.time?.takeIf { st == Status.Open }?.let { add("At $it") }
    }
    return parts.joinToString(" · ").ifEmpty { null }
}

/**
 * One habit on today's list: tap to tick it off (or back on). Habits with an amount get a minus
 * and plus to log how much; reaching the amount ticks them off.
 */
@Composable
fun HabitTick(h: Habit, compact: Boolean = false, showStreak: Boolean = true, onOpen: (() -> Unit)? = null) {
    val env = LocalEnv.current
    val c = Stratas.colors
    val d = env.days
    val today = d.today()
    val first = env.board.firstDay()
    val st = h.status(today, today, d.habitLog())
    val done = st == Status.Done || st == Status.Extra
    val off = st == Status.Off
    val tint = Tint.Coral.color
    val bg by animateColorAsState(if (done || off) c.chip.copy(alpha = 0.35f) else c.chip, tween(250), label = "habit")
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(if (compact) Color.Transparent else bg)
            .clickable(onClickLabel = if (done) "Untick ${h.name}" else "Tick off ${h.name}") {
                when {
                    off -> d.setSkipped(h.name, false)
                    h.target != null -> d.setAmount(h, if (done) null else h.target)
                    else -> d.setHabitDone(h.name, !done)
                }
            }
            .padding(horizontal = if (compact) 0.dp else 12.dp, vertical = if (compact) 6.dp else 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            when { off -> Icons.Outlined.DoNotDisturbOn; done -> Icons.Outlined.CheckCircle; else -> Icons.Outlined.RadioButtonUnchecked },
            null, tint = if (done) tint else c.subtext, modifier = Modifier.size(22.dp),
        )
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(
                h.name, style = MaterialTheme.typography.bodyLarge, color = c.text.copy(alpha = if (done || off) 0.6f else 1f),
                textDecoration = if (done) TextDecoration.LineThrough else null, maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
            if (!compact) todayLine(h, d, today, first)?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = c.subtext, maxLines = 2, overflow = TextOverflow.Ellipsis) }
        }
        if (h.target != null && !off) {
            val v = d.amount(h, today) ?: 0f
            if (!compact) {
                RoundTap(Icons.Outlined.Remove, "Less ${h.name}", v > 0f) { d.setAmount(h, (v - stepFor(h)).coerceAtLeast(0f)) }
                Spacer(Modifier.width(6.dp))
            }
            RoundTap(Icons.Outlined.Add, "More ${h.name}", true) { d.setAmount(h, v + stepFor(h)) }
        } else if (compact && showStreak) {
            h.streak(today, d.habitLog(), first).words()?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = tint) }
        }
        if (onOpen != null) {
            Box(Modifier.size(36.dp).clip(CircleShape).clickable(onClickLabel = "More about ${h.name}", onClick = onOpen), contentAlignment = Alignment.Center) {
                Icon(Icons.Outlined.ChevronRight, "More about ${h.name}", tint = c.subtext, modifier = Modifier.size(20.dp))
            }
        }
    }
}

@Composable
fun RoundTap(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, enabled: Boolean, size: Dp = 34.dp, onClick: () -> Unit) {
    val c = Stratas.colors
    Box(
        Modifier.size(size).clip(CircleShape).background(c.card).border(1.dp, c.line, CircleShape).clickable(enabled = enabled, onClickLabel = label, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Icon(icon, label, tint = if (enabled) c.text else c.subtext.copy(alpha = 0.35f), modifier = Modifier.size(18.dp)) }
}

/** A small square for one day of a habit, colored by how it went. */
@Composable
fun DayCell(st: Status, modifier: Modifier = Modifier, today: Boolean = false) {
    val c = Stratas.colors
    val tint = Tint.Coral.color
    val shape = RoundedCornerShape(6.dp)
    val base = modifier.aspectRatio(1f).clip(shape)
    when (st) {
        Status.Done -> Box(base.background(tint))
        Status.Extra -> Box(base.background(tint.copy(alpha = 0.55f)))
        Status.Open -> Box(base.border(2.dp, tint, shape))
        Status.Missed -> Box(base.background(c.chip).border(1.dp, c.subtext.copy(alpha = 0.25f), shape))
        Status.Off -> Box(base.background(c.chip.copy(alpha = 0.5f)), contentAlignment = Alignment.Center) {
            Box(Modifier.fillMaxWidth(0.5f).height(2.dp).background(c.subtext.copy(alpha = 0.5f)))
        }
        Status.Free -> Box(base.background(c.chip.copy(alpha = 0.6f)))
        Status.NotDue -> Box(base, contentAlignment = Alignment.Center) { Box(Modifier.size(3.dp).clip(CircleShape).background(c.subtext.copy(alpha = 0.3f))) }
        Status.Future -> Box(base.then(if (today) Modifier.border(1.dp, c.line, shape) else Modifier))
    }
}

/**
 * Weeks and months at a glance: one column per week, one row per day of the week, the newest
 * week on the right.
 */
@Composable
fun HabitGrid(h: Habit, weeks: Int, today: LocalDate, log: com.l1tjais.stratas.habits.HabitLog, first: java.time.DayOfWeek) {
    val c = Stratas.colors
    val start = weekStart(today, first).minusWeeks((weeks - 1).toLong())
    // One row per day of the week, so the day letters line up with their squares.
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        (0L..6L).forEach { i ->
            Row(horizontalArrangement = Arrangement.spacedBy(3.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    if (i % 2 == 0L) first.plus(i).getDisplayName(java.time.format.TextStyle.NARROW, java.util.Locale.getDefault()) else "",
                    style = MaterialTheme.typography.labelSmall, color = c.subtext, modifier = Modifier.width(16.dp),
                )
                (0 until weeks).forEach { w ->
                    val day = start.plusWeeks(w.toLong()).plusDays(i)
                    DayCell(h.status(day, today, log), Modifier.weight(1f), today = day == today)
                }
            }
        }
    }
}

/** The schedule, time and amount in a few words: "Weekdays · 07:30 · 10 pages". */
fun Habit.summary(first: java.time.DayOfWeek): String = listOfNotNull(
    if (kind == HabitKind.Cut) "Cutting down" else null,
    schedule.words(first),
    time,
    target?.let { amountWords(it, unit) },
    if (paused) "Paused" else null,
).joinToString(" · ")
