package com.l1tjais.stratas.ui.home

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.Bedtime
import androidx.compose.material.icons.outlined.Cake
import androidx.compose.material.icons.outlined.DirectionsRun
import com.l1tjais.stratas.health.moves
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.EventNote
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.FavoriteBorder
import com.l1tjais.stratas.people.peopleLead
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Repeat
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.WbTwilight
import androidx.compose.material.icons.outlined.Work
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.l1tjais.stratas.data.Board
import com.l1tjais.stratas.data.Days
import com.l1tjais.stratas.data.Q
import com.l1tjais.stratas.data.habitLog
import com.l1tjais.stratas.data.setAmount
import com.l1tjais.stratas.data.setHabitDone
import com.l1tjais.stratas.habits.status
import com.l1tjais.stratas.ui.plans.calendarOn
import com.l1tjais.stratas.ui.AccentButton
import com.l1tjais.stratas.ui.SectionLabel
import com.l1tjais.stratas.ui.SkyPhase
import com.l1tjais.stratas.ui.SoftButton
import com.l1tjais.stratas.ui.Stratas
import com.l1tjais.stratas.ui.StratasCard
import com.l1tjais.stratas.ui.setup.TimeSlider
import com.l1tjais.stratas.ui.setup.hasArea
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/** One thing in your day. Times are minutes after midnight, kept on today's line (after-midnight times run past 24:00). */
class DayEntry(
    val key: String,
    val time: Int?,
    val label: String,
    val icon: ImageVector,
    val tint: Tint,
    val done: Boolean,
    val end: Int? = null,
    /** Tapping ticks it off (or back on). Null for things you can't tick, like waking up. */
    val toggle: (() -> Unit)? = null,
    /** For habits: lets you set when you usually do it. */
    val habit: String? = null,
) {
    val tickable get() = toggle != null
}

/** Your whole day: wake-up, work, plans, habits at their hour or any time, your one thing, birthdays, payday, bed. */
class DayPlan(val wake: Int, val sleep: Int, val now: Int, val entries: List<DayEntry>) {
    val timed get() = entries.filter { it.time != null }.sortedBy { it.time }
    val anytime get() = entries.filter { it.time == null }
    val tickables get() = entries.filter { it.tickable }
    val next get() = timed.firstOrNull { !it.done && (it.time ?: 0) >= now && it.key != "bed" }
    val minutesLeft get() = (sleep - now).coerceAtLeast(0)
    val fractionGone get() = ((now - wake).toFloat() / (sleep - wake)).coerceIn(0f, 1f)
}

private val ShortDays = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")

private fun mins(t: String?) = parseTime(t)?.let { it.hour * 60 + it.minute }

fun hhmm(m: Int) = "%02d:%02d".format((m / 60) % 24, m % 60)

/** Builds today from your answers and what you've logged. Reading it on screen keeps the screen up to date. */
fun buildDay(env: Env, board: Board): DayPlan {
    val a = env.answers
    val d = env.days
    val nowT = LocalTime.now()
    val wake = mins(a[Q.WAKE]) ?: 7 * 60
    var sleep = mins(a[Q.SLEEP]) ?: 23 * 60
    if (sleep <= wake) sleep += 1440
    // Right now. With a bedtime after midnight, the time until bedtime is still the evening of this day.
    val now = (nowT.hour * 60 + nowT.minute).let { if (sleep > 1440 && it < sleep - 1440) it + 1440 else it }
    // Things with a time: only times up to an hour past a bedtime after midnight go after midnight.
    // Earlier ones (like a 06:00 run before a 09:00 wake-up) stay in the morning, so nothing falls off the day.
    fun onLine(m: Int) = if (sleep >= 1440 && m < wake - 60 && m <= sleep - 1440 + 60) m + 1440 else m
    val today = d.today()
    val entries = buildList {
        add(DayEntry("wake", wake, "Wake up", Icons.Outlined.WbTwilight, Tint.Gold, now > wake))
        val ws = mins(a[Q.WORK_START])
        val we = mins(a[Q.WORK_END])
        if (ShortDays[today.dayOfWeek.value - 1] in a.list(Q.WORK_DAYS) && ws != null && we != null) {
            val end = onLine(we).let { if (it <= onLine(ws)) it + 1440 else it }
            add(DayEntry("work", onLine(ws), a[Q.OCCUPATION]?.takeIf { it.length < 24 } ?: "Work", Icons.Outlined.Work, Tint.Sky, now > end, end))
        }
        d.text(Days.ONE)?.let { one ->
            val done = d.text(Days.ONE_DONE) == "yes"
            add(DayEntry("one", null, one, Icons.Outlined.Flag, Tint.Lavender, done, toggle = { d.put(Days.ONE_DONE, if (done) null else "yes") }))
        }
        // Parts of life that are off stay out of your day too.
        if (a.hasArea(com.l1tjais.stratas.ui.setup.Area.Plans)) com.l1tjais.stratas.data.Plans.current?.let { plans ->
            plans.on(today).forEach { o ->
                add(DayEntry("plan:${o.key}", mins(o.time)?.let(::onLine), o.text, Icons.Outlined.EventNote, Tint.Lavender, o.done, toggle = { plans.setDone(o, !o.done) }))
            }
        }
        // Habits on today's list, at their time or any time. Days off aren't on the list to tick.
        if (a.hasArea(com.l1tjais.stratas.ui.setup.Area.Habits)) com.l1tjais.stratas.data.Habits.current?.let { habits ->
            val log = d.habitLog()
            habits.forDay(today).forEach { h ->
                val st = h.status(today, today, log)
                if (st == com.l1tjais.stratas.habits.Status.Off) return@forEach
                val done = st == com.l1tjais.stratas.habits.Status.Done || st == com.l1tjais.stratas.habits.Status.Extra
                add(DayEntry("habit:${h.id}", mins(h.time)?.let(::onLine), h.name, Icons.Outlined.Repeat, Tint.Coral, done, toggle = {
                    if (h.target != null) d.setAmount(h, if (done) null else h.target) else d.setHabitDone(h.name, !done)
                }, habit = h.id))
            }
        }
        // Your phone's calendar, if you chose to see it here. Only read, never ticked.
        if (board.calendarOn) com.l1tjais.stratas.plans.PhoneCalendar.app?.let { ctx ->
            com.l1tjais.stratas.plans.PhoneCalendar.events(ctx, today, today).forEachIndexed { i, e ->
                val start = e.time?.let { it.hour * 60 + it.minute }?.let(::onLine)
                val end = e.end?.let { it.hour * 60 + it.minute }?.let(::onLine)?.let { if (start != null && it <= start) it + 1440 else it }
                add(DayEntry("cal$i", start, e.title + (e.end?.let { " to " + it.toString().take(5) } ?: ""), Icons.Outlined.EventNote, Tint.Sky, start != null && end != null && now > end))
            }
        }
        // Workouts, at the time they happened, each counted once.
        if (a.hasArea(com.l1tjais.stratas.ui.setup.Area.Health)) d.moves(today).forEachIndexed { i, m ->
            add(DayEntry("move$i", m.time?.let { mins(it.toString().take(5)) }?.let(::onLine), "${m.type} · ${m.minutes} min", Icons.Outlined.DirectionsRun, Tint.Sage, true))
        }
        // People: birthdays and dates today (tick when you've wished them), plans together at their
        // time, and a heads-up a few days before a birthday or date, so there's time to plan.
        if (a.hasArea(com.l1tjais.stratas.ui.setup.Area.People)) com.l1tjais.stratas.data.Circle.current?.let { circle ->
            val people = circle.all()
            com.l1tjais.stratas.people.eventsOn(people, emptyList(), today).forEach { e ->
                val done = circle.isDone(e.key)
                val bday = e.kind == com.l1tjais.stratas.people.EventKind.Birthday
                add(DayEntry("ev:${e.key}", null, e.title, if (bday) Icons.Outlined.Cake else Icons.Outlined.FavoriteBorder, Tint.Rose, done, toggle = {
                    circle.markDone(e.key, e.person?.id, if (bday) com.l1tjais.stratas.people.Way.Birthday else com.l1tjais.stratas.people.Way.Together, today, !done)
                }))
            }
            circle.plans().filter { it.day == today }.forEach { t ->
                val who = t.people.mapNotNull { id -> people.firstOrNull { it.id == id }?.name }
                add(DayEntry("together:${t.id}", t.time?.let { it.hour * 60 + it.minute }?.let(::onLine), t.text + (if (who.isNotEmpty()) " with " + com.l1tjais.stratas.people.names(who) else ""),
                    Icons.Outlined.FavoriteBorder, Tint.Rose, t.done, toggle = { circle.setPlanDone(t.id, !t.done) }))
            }
            com.l1tjais.stratas.people.headsUps(people, today, board.peopleLead).forEach { e ->
                val gift = if (e.kind == com.l1tjais.stratas.people.EventKind.Birthday) e.person?.notes(com.l1tjais.stratas.people.NoteKind.Gift)?.firstOrNull()?.text else null
                add(DayEntry("soon:${e.key}", null, e.title + " " + com.l1tjais.stratas.people.whenWords(today, e.date) + (gift?.let { " · gift idea: $it" } ?: ""),
                    Icons.Outlined.Cake, Tint.Rose, false))
            }
        }
        val money = env.money
        if (money != null && a.hasArea(com.l1tjais.stratas.ui.setup.Area.Money)) {
            val plan = money.plan(a)
            if (plan.hasPayday && com.l1tjais.stratas.money.period(plan, today).start == today)
                add(DayEntry("pay", null, "Payday", Icons.Outlined.AccountBalanceWallet, Tint.Gold, false))
            // Bills show the day before they're due, and on the day.
            val cur = a[Q.CURRENCY] ?: ""
            com.l1tjais.stratas.ui.money.dueSoon(money, today, 2).forEach { (name, amount, due) ->
                val label = "$name ${if (due == today) "due today" else "due tomorrow"} · ${com.l1tjais.stratas.money.formatMoney(amount, cur, cents = true)}"
                add(DayEntry("bill:$name:$due", null, label, Icons.Outlined.ReceiptLong, Tint.Coral, false))
            }
        }
        add(DayEntry("bed", sleep, "Bed", Icons.Outlined.Bedtime, Tint.Lavender, false))
    }
    return DayPlan(wake, sleep, now, entries)
}

// ---------- The small card on Today ----------

/** On Today: how far through the day you are, what's done, and what's next. The whole day is one tap away. */
@Composable
fun ColumnScope.DayPreview(wide: Boolean) {
    val env = LocalEnv.current
    val c = Stratas.colors
    val tint = LocalTint.current
    val day = buildDay(env, env.board)
    val ticks = day.tickables
    val done = ticks.count { it.done }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Ring(if (ticks.isEmpty()) day.fractionGone else done.toFloat() / ticks.size, tint, if (wide) 64.dp else 52.dp, 7.dp) {
            Text(if (ticks.isEmpty()) "${(day.fractionGone * 100).toInt()}%" else "$done/${ticks.size}", style = MaterialTheme.typography.titleSmall, color = c.text)
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            // If the main card is already showing what's coming up in the next 45 minutes, show what comes after it.
            val next = day.next?.let { n ->
                if (n.tickable && (n.time ?: 0) - day.now in 0..45)
                    day.timed.firstOrNull { !it.done && it != n && (it.time ?: 0) >= day.now && it.key != "bed" } else n
            }
            Text(
                next?.let { "${hhmm(it.time!!)} ${it.label}" } ?: day.anytime.firstOrNull { !it.done && it.tickable }?.label ?: "Nothing else planned",
                style = MaterialTheme.typography.titleMedium, color = c.text, maxLines = 2, overflow = TextOverflow.Ellipsis,
            )
            Small(
                when {
                    next != null && next != day.next -> "After that, " + inText((next.time ?: 0) - day.now)
                    next != null -> "Next up, " + inText((next.time ?: 0) - day.now)
                    day.anytime.any { !it.done && it.tickable } -> "Any time today"
                    else -> leftText(day.minutesLeft)
                },
                2,
            )
        }
    }
    Spacer(Modifier.height(12.dp))
    DayStrip(day, tint)
    Spacer(Modifier.height(12.dp))
    Spacer(Modifier.weight(1f))
    MiniPill("See your whole day", { env.openTab(Tab.Day) }, filled = false)
}

private fun inText(m: Int) = when {
    m <= 1 -> "now"
    m < 60 -> "in $m min"
    m % 60 == 0 -> "in ${m / 60}h"
    else -> "in ${m / 60}h ${m % 60}m"
}

private fun leftText(m: Int) = when {
    m <= 0 -> "Your day is done"
    m < 60 -> "$m min left of your day"
    else -> "${m / 60}h ${m % 60}m left of your day"
}

/** The day as one line: work as a soft band, things as dots, the sun where you are now. */
@Composable
private fun DayStrip(day: DayPlan, tint: Color) {
    val c = Stratas.colors
    val span = (day.sleep - day.wake).toFloat()
    fun x(m: Int) = ((m - day.wake) / span).coerceIn(0f, 1f)
    val faded = c.subtext.copy(alpha = 0.5f)
    val track = c.chip
    androidx.compose.foundation.Canvas(Modifier.fillMaxWidth().height(16.dp)) {
        val y = size.height / 2
        val r = 6.dp.toPx()
        val w = size.width - 2 * r
        drawLine(track, androidx.compose.ui.geometry.Offset(r, y), androidx.compose.ui.geometry.Offset(r + w, y), 4.dp.toPx(), androidx.compose.ui.graphics.StrokeCap.Round)
        drawLine(tint.copy(alpha = 0.7f), androidx.compose.ui.geometry.Offset(r, y), androidx.compose.ui.geometry.Offset(r + w * x(day.now), y), 4.dp.toPx(), androidx.compose.ui.graphics.StrokeCap.Round)
        day.timed.forEach { e ->
            if (e.end != null) drawLine(Tint.Sky.dark.copy(alpha = 0.45f), androidx.compose.ui.geometry.Offset(r + w * x(e.time!!), y), androidx.compose.ui.geometry.Offset(r + w * x(e.end), y), 10.dp.toPx(), androidx.compose.ui.graphics.StrokeCap.Round)
        }
        day.timed.forEach { e ->
            if (e.end == null && e.key != "wake" && e.key != "bed") drawCircle(if (e.done) faded else tint, 4.dp.toPx(), androidx.compose.ui.geometry.Offset(r + w * x(e.time!!), y))
        }
        drawCircle(Color(0xFFF6D58E), r, androidx.compose.ui.geometry.Offset(r + w * x(day.now), y))
    }
}

// ---------- The full day ----------

/** Your whole day, hour by hour, with things for any time on top. Tick things off right here. */
@Composable
fun DayPage(board: Board, phase: SkyPhase) {
    val env = LocalEnv.current
    val c = Stratas.colors
    val day = buildDay(env, board)
    var timing by remember { mutableStateOf<String?>(null) }
    val date = env.days.today().format(DateTimeFormatter.ofPattern("EEEE d MMMM", Locale.getDefault())).uppercase(Locale.getDefault())

    SkyPage(board, phase, date, "Your day") {
        // How it's going, at a glance.
        StratasCard {
            val ticks = day.tickables
            val done = ticks.count { it.done }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Ring(if (ticks.isEmpty()) 0f else done.toFloat() / ticks.size, c.accent, 84.dp, 9.dp) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("$done", style = MaterialTheme.typography.headlineSmall, color = c.text)
                        Text("of ${ticks.size}", style = MaterialTheme.typography.bodySmall, color = c.subtext)
                    }
                }
                Spacer(Modifier.width(18.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        when {
                            ticks.isEmpty() -> "A free day"
                            done == ticks.size -> "All done today"
                            done == 0 -> "Let's get going"
                            else -> "${ticks.size - done} left to do"
                        },
                        style = MaterialTheme.typography.titleLarge, color = c.text,
                    )
                    Spacer(Modifier.height(4.dp))
                    Small(leftText(day.minutesLeft), 2)
                    day.next?.let { Small("Next: ${hhmm(it.time!!)} ${it.label}", 2) }
                }
            }
            Spacer(Modifier.height(14.dp))
            DayStrip(day, c.accent)
        }

        StratasCard {
            SectionLabel("Hour by hour", Icons.Outlined.Schedule)
            Spacer(Modifier.height(10.dp))
            Hours(day) { timing = it }
        }

        // Things still to do come first; what's done sinks to the bottom.
        val anytime = day.anytime.sortedBy { it.done }
        if (anytime.isNotEmpty()) StratasCard {
            SectionLabel("Any time today", Icons.Outlined.Schedule)
            Spacer(Modifier.height(8.dp))
            anytime.forEach { e -> EntryRow(e) { timing = e.habit } }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            AccentButton("Add a plan", { env.openPlans(com.l1tjais.stratas.ui.plans.PlanSheet.Add(env.days.today())) })
            if (com.l1tjais.stratas.data.Habits.current?.active().isNullOrEmpty()) SoftButton("Add a habit", { env.openHabits(com.l1tjais.stratas.ui.habits.HabitSheet.Add()) })
            else SoftButton("Your week", { env.openTab(Tab.Week) })
        }
        Text(
            "Tap the clock next to a habit to give it a time. Habits without one stay under \"Any time today\".",
            style = MaterialTheme.typography.bodySmall, color = c.subtext, modifier = Modifier.padding(horizontal = 6.dp),
        )
    }
    timing?.let { id ->
        val habits = com.l1tjais.stratas.data.Habits.get(androidx.compose.ui.platform.LocalContext.current)
        val h = habits.find(id)
        if (h == null) timing = null
        else HabitTimeDialog(h.name, h.time) { t, save -> if (save) habits.update(h.copy(time = t)); timing = null }
    }
}

/** Each hour from waking to bed. Hours with nothing in them stay slim; past hours fade; now is marked. */
@Composable
private fun Hours(day: DayPlan, onTime: (String) -> Unit) {
    val c = Stratas.colors
    // From waking (or the earliest thing in the day) to bedtime (or the latest thing), so everything shows.
    val firstHour = minOf(day.wake / 60, day.timed.minOfOrNull { it.time!! / 60 } ?: 24)
    val lastHour = maxOf((day.sleep - 1) / 60, day.timed.maxOfOrNull { it.time!! / 60 } ?: 0)
    val work = day.timed.firstOrNull { it.end != null }
    for (h in firstHour..lastHour) {
        val start = h * 60
        val inHour = day.timed.filter { (it.time!! / 60) == h && it.end == null || (it.end != null && it.time!! / 60 == h) }
        val isNow = day.now in start until start + 60
        val past = day.now >= start + 60
        // Past hours with nothing in them fold away, so now is never far down.
        if (past && inHour.isEmpty() && h != firstHour) continue
        val atWork = work != null && start < work.end!! && start + 60 > work.time!!
        Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
            Text(
                hhmm(start),
                style = MaterialTheme.typography.bodySmall.copy(fontWeight = if (isNow) FontWeight.Bold else FontWeight.Normal),
                color = if (isNow) c.accent else c.subtext.copy(alpha = if (past) 0.5f else 1f),
                modifier = Modifier.width(48.dp).padding(top = 2.dp),
            )
            // The rail: soft blue while you're at work, warm up to now.
            Box(Modifier.width(18.dp).fillMaxHeight(), contentAlignment = Alignment.TopCenter) {
                Box(
                    Modifier.width(if (atWork) 6.dp else 2.dp).fillMaxHeight().clip(RoundedCornerShape(3.dp))
                        .background(if (atWork) Tint.Sky.color.copy(alpha = 0.45f) else if (past || isNow) c.accent.copy(alpha = 0.6f) else c.chip),
                )
                if (isNow) Box(Modifier.padding(top = 3.dp).size(12.dp).clip(CircleShape).background(Color(0xFFF6D58E)).border(2.dp, c.card, CircleShape))
            }
            Column(Modifier.weight(1f).heightIn(min = 26.dp).padding(bottom = 4.dp)) {
                if (isNow) Text("Now · ${hhmm(day.now % 1440)}", style = MaterialTheme.typography.labelMedium, color = c.accent, modifier = Modifier.padding(bottom = 2.dp))
                inHour.forEach { e -> EntryRow(e, compact = true, faded = past && !e.tickable) { e.habit?.let(onTime) } }
            }
        }
    }
}

/** One thing in the day: tick it if you can, with its time and, for habits, a clock to set when. */
@Composable
private fun EntryRow(e: DayEntry, compact: Boolean = false, faded: Boolean = false, onClock: () -> Unit) {
    val c = Stratas.colors
    val tint = e.tint.color
    val alpha = if (e.done || faded) 0.5f else 1f
    val bg by animateColorAsState(if (e.done) c.chip.copy(alpha = 0.35f) else c.chip, tween(250), label = "entry")
    Row(
        Modifier
            .fillMaxWidth()
            .padding(vertical = if (compact) 2.dp else 4.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(if (e.tickable) bg else Color.Transparent)
            .then(if (e.toggle != null) Modifier.clickable(onClick = e.toggle) else Modifier)
            .padding(horizontal = if (e.tickable) 12.dp else 4.dp, vertical = if (e.tickable) 8.dp else 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val icon = when {
            !e.tickable -> e.icon
            e.done -> Icons.Outlined.CheckCircle
            else -> Icons.Outlined.RadioButtonUnchecked
        }
        Icon(icon, null, tint = tint.copy(alpha = alpha), modifier = Modifier.size(if (e.tickable) 22.dp else 18.dp))
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(
                e.label,
                style = if (e.tickable) MaterialTheme.typography.bodyLarge else MaterialTheme.typography.bodyMedium,
                color = c.text.copy(alpha = alpha),
                textDecoration = if (e.done) TextDecoration.LineThrough else null,
                maxLines = 2, overflow = TextOverflow.Ellipsis,
            )
            val sub = listOfNotNull(
                e.time?.let { t -> e.end?.let { "${hhmm(t)} to ${hhmm(it)}" } ?: if (!compact) hhmm(t) else null },
                when {
                    e.habit != null -> "Habit"
                    e.key == "one" -> "Your one thing"
                    else -> null
                },
            ).joinToString(" · ")
            if (sub.isNotEmpty() && e.tickable) Text(sub, style = MaterialTheme.typography.bodySmall, color = c.subtext.copy(alpha = alpha))
            else if (sub.isNotEmpty() && e.end != null) Text(sub, style = MaterialTheme.typography.bodySmall, color = c.subtext.copy(alpha = alpha))
        }
        if (e.habit != null) {
            Box(Modifier.size(36.dp).clip(CircleShape).clickable(onClickLabel = "Set a time for ${e.label}", onClick = onClock), contentAlignment = Alignment.Center) {
                Icon(Icons.Outlined.Schedule, "Set a time", tint = c.subtext, modifier = Modifier.size(18.dp))
            }
        }
    }
}

/** When you usually do a habit, set with a slider, or any time. */
@Composable
private fun HabitTimeDialog(habit: String, current: String?, onDone: (String?, Boolean) -> Unit) {
    val c = Stratas.colors
    var time by remember { mutableStateOf(current) }
    AlertDialog(
        onDismissRequest = { onDone(null, false) },
        containerColor = c.card,
        title = { Text((if (habit.length > 18) "When for \"$habit\"?" else "When do you ${habit.replaceFirstChar { it.lowercase() }}?"), style = MaterialTheme.typography.titleLarge, color = c.text) },
        text = {
            Column {
                TimeSlider(time, "08:00", 5 * 60, 24 * 60, { time = it })
                Spacer(Modifier.height(8.dp))
                Text(
                    if (time == null) "Any time today" else "Any time instead",
                    style = MaterialTheme.typography.labelMedium,
                    color = c.accent,
                    modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable { time = null }.padding(vertical = 4.dp),
                )
            }
        },
        confirmButton = { AccentButton("Save", { onDone(time, true) }) },
        dismissButton = { TextButton({ onDone(null, false) }) { Text("Cancel", color = c.subtext) } },
    )
}
