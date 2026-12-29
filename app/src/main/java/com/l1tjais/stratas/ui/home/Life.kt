package com.l1tjais.stratas.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.l1tjais.stratas.data.Board
import com.l1tjais.stratas.data.Days
import com.l1tjais.stratas.data.Q
import com.l1tjais.stratas.health.steps
import com.l1tjais.stratas.data.habitLog
import com.l1tjais.stratas.habits.status
import com.l1tjais.stratas.ui.AccentButton
import com.l1tjais.stratas.ui.SectionLabel
import com.l1tjais.stratas.ui.SkyPhase
import com.l1tjais.stratas.ui.SoftButton
import com.l1tjais.stratas.ui.Stratas
import com.l1tjais.stratas.ui.StratasCard
import com.l1tjais.stratas.ui.setup.Pills
import com.l1tjais.stratas.ui.setup.metric

/** One live thing for a part of life: a big value and a short line under it, plus how full its ring is, if it has one. */
private class Glance(val value: String, val line: String, val fill: Float? = null, val trend: List<Float> = emptyList())

/** What each part of life says at a glance. Only real numbers; when there's nothing yet, it says how to start. */
@Composable
private fun glance(t: Tab): Glance {
    val env = LocalEnv.current
    val a = env.answers
    val d = env.days
    val today = d.today()
    return when (t) {
        Tab.Money -> {
            val safe = com.l1tjais.stratas.ui.money.rememberSafe().second
            if (safe == null) Glance("Set up", "Your pay and payday, then what's safe to spend each day")
            else Glance(
                com.l1tjais.stratas.money.formatMoney(safe.leftToday.coerceAtLeast(0.0), a[Q.CURRENCY] ?: ""),
                "safe to spend today · " + if (safe.period.payday) (if (safe.daysLeft == 1) "payday tomorrow" else "${safe.daysLeft} days to payday") else "${safe.daysLeft} days left",
                if (safe.pot > 0) (safe.leftInPeriod / safe.pot).toFloat() else null,
            )
        }
        Tab.Health -> {
            val steps = d.steps()
            val weights = d.weights()
            val goal = a.int(Q.STEPS_GOAL) ?: 8000
            when {
                steps != null -> Glance(com.l1tjais.stratas.health.stepsWords(steps), "steps today, of ${com.l1tjais.stratas.health.stepsWords(goal)}", steps.toFloat() / goal)
                weights.isNotEmpty() -> {
                    val line = remember(weights) { com.l1tjais.stratas.health.weightTrend(weights) }.takeLast(30).map { it.trend }
                    val trend = line.lastOrNull() ?: weights.last().second
                    val g = a.float(Q.GOAL_WEIGHT)
                    Glance(
                        com.l1tjais.stratas.health.weightWords(trend, a.metric()),
                        if (g != null && kotlin.math.abs(trend - g) >= 0.1f) "${com.l1tjais.stratas.health.weightWords(kotlin.math.abs(trend - g), a.metric())} to your goal" else "your weight trend",
                        trend = line,
                    )
                }
                else -> {
                    val w = d.int(Days.WATER) ?: 0
                    val wg = a.int(Q.WATER_GOAL) ?: 8
                    if (w > 0) Glance("$w of $wg", "glasses of water today", w.toFloat() / wg) else Glance("Start", "Weight, steps, sleep, food and water")
                }
            }
        }
        Tab.People -> {
            val circle = com.l1tjais.stratas.ui.people.rememberCircle()
            val people = circle.all()
            val next = com.l1tjais.stratas.people.upcoming(people, circle.plans(), today, 366).firstOrNull()
            when {
                people.isEmpty() -> Glance("Add", "The people who matter, and their birthdays")
                next != null -> Glance(next.person?.name ?: next.title.substringBefore(" · "), next.title.substringBefore(" · ").let { tt -> if (next.person != null) tt.removePrefix(next.person.name).removePrefix("'s").trim().replaceFirstChar { it.uppercase() } else "Plan" } + " " + com.l1tjais.stratas.people.whenWords(today, next.date))
                else -> Glance("${people.size}", if (people.size == 1) "person who matters" else "people who matter")
            }
        }
        Tab.Habits -> {
            val habits = com.l1tjais.stratas.ui.habits.rememberHabits()
            val log = d.habitLog()
            val due = habits.forDay(today).map { it.status(today, today, log) }.filter { it != com.l1tjais.stratas.habits.Status.Off }
            val done = due.count { it == com.l1tjais.stratas.habits.Status.Done || it == com.l1tjais.stratas.habits.Status.Extra }
            if (habits.all().isEmpty()) Glance("Pick", "A few habits to build, one tap a day")
            else if (due.isEmpty()) Glance("Free", "No habits due today")
            else Glance("$done of ${due.size}", if (done == due.size) "all done today" else "habits done today", done.toFloat() / due.size)
        }
        Tab.Plans -> {
            val plans = com.l1tjais.stratas.ui.plans.rememberPlans().on(today)
            val left = plans.filter { !it.done }
            when {
                plans.isEmpty() -> Glance("Free", "Nothing planned today")
                left.isEmpty() -> Glance("All done", "${plans.size} ${if (plans.size == 1) "plan" else "plans"} today", 1f)
                else -> Glance("${left.size} left", (left.firstOrNull { it.time != null } ?: left.first()).let { o -> listOfNotNull(o.time, o.text).joinToString(" ") }, (plans.size - left.size).toFloat() / plans.size)
            }
        }
        Tab.Week -> {
            val plans = com.l1tjais.stratas.ui.plans.rememberPlans()
            val n = (0L..6L).sumOf { plans.on(today.plusDays(it)).size }
            Glance(if (n == 0) "Open" else "$n", if (n == 0) "Nothing planned in the next 7 days" else "plans in the next 7 days")
        }
        Tab.Mind -> {
            val m = d.int(Days.MOOD)
            if (m == null) Glance("How are you?", "A one-tap check-in") else Glance(Moods[m - 1].second, "how you feel today")
        }
        else -> Glance("", "")
    }
}

/** Life: one tile for each part of life you picked, most important first. Tap one to open it. */
@Composable
fun LifePage(board: Board, phase: SkyPhase) {
    val env = LocalEnv.current
    val c = Stratas.colors
    val a = env.answers
    var arranging by rememberSaveable { mutableStateOf(false) }
    val on = board.sections(a)
    val off = board.offSections(a)
    SkyPage(
        board, phase, null, "Your life",
        action = {
            IconButton({ arranging = !arranging }) {
                Icon(if (arranging) Icons.Outlined.CheckCircle else Icons.Outlined.Tune, if (arranging) "Done" else "Arrange Life", tint = it)
            }
        },
    ) {
        if (arranging) {
            ArrangeLife(board, on)
        } else {
            if (on.isEmpty()) StratasCard {
                Text("Nothing here yet", style = MaterialTheme.typography.titleMedium, color = c.text)
                Small("Turn on a part of life below and it gets a page of its own.")
            }
            // The most important part gets the whole width; the rest go two by two.
            on.firstOrNull()?.let { LifeTile(it, wide = true, Modifier.fillMaxWidth()) }
            on.drop(1).chunked(2).forEach { pair ->
                Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    pair.forEach { LifeTile(it, wide = false, Modifier.weight(1f).fillMaxHeight()) }
                    if (pair.size == 1) Spacer(Modifier.weight(1f))
                }
            }
        }
        if (off.isNotEmpty()) {
            Spacer(Modifier.height(4.dp))
            SectionLabel("Turned off")
            Small("Parts of life you didn't pick in setup. Turn one on and it shows up everywhere, with anything you logged before.")
            Pills(off.map { "+ " + it.label }, { false }) { l ->
                off.firstOrNull { "+ " + it.label == l }?.let { board.setSectionOn(it, a, true) }
            }
        }
        if (!arranging && on.size > 1) Text(
            "Tip: touch and hold Life in the bar to jump straight to one.",
            style = MaterialTheme.typography.bodySmall, color = c.subtext, textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
        )
    }
}

@Composable
private fun LifeTile(t: Tab, wide: Boolean, modifier: Modifier) {
    val env = LocalEnv.current
    val c = Stratas.colors
    val tint = t.tint.color
    val g = glance(t)
    val shape = RoundedCornerShape(28.dp)
    Column(
        modifier
            .heightIn(min = if (wide) 0.dp else 150.dp)
            .clip(shape)
            .background(c.card)
            .border(1.dp, c.line, shape)
            .clickable { env.openTab(t) }
            .padding(18.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(38.dp).clip(RoundedCornerShape(13.dp)).background(tint.copy(alpha = 0.16f)), contentAlignment = Alignment.Center) {
                Icon(t.icon, null, tint = tint, modifier = Modifier.size(20.dp))
            }
            Spacer(Modifier.width(12.dp))
            Text(t.label, style = MaterialTheme.typography.titleMedium, color = c.text, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
            if (wide && g.fill != null) Ring(g.fill, tint, 40.dp, 5.dp)
        }
        Spacer(Modifier.height(if (wide) 14.dp else 16.dp))
        Spacer(Modifier.weight(1f))
        BasicText(
            g.value,
            style = MaterialTheme.typography.headlineSmall.copy(color = c.text),
            maxLines = 1,
            autoSize = TextAutoSize.StepBased(minFontSize = 16.sp, maxFontSize = MaterialTheme.typography.headlineSmall.fontSize),
        )
        Spacer(Modifier.height(2.dp))
        Text(g.line, style = MaterialTheme.typography.bodySmall, color = c.subtext, maxLines = 2, overflow = TextOverflow.Ellipsis)
        if (wide && g.trend.size >= 2) {
            Spacer(Modifier.height(10.dp))
            Sparkline(g.trend, tint, height = 30.dp)
        }
        if (!wide && g.fill != null) {
            Spacer(Modifier.height(10.dp))
            Bar(g.fill, tint)
        }
    }
}

/** Move parts of life, pin them to the bar, or turn them off. */
@Composable
private fun ArrangeLife(board: Board, on: List<Tab>) {
    val env = LocalEnv.current
    val c = Stratas.colors
    val a = env.answers
    val bar = board.tabs(a)
    StratasCard {
        SectionLabel("Arrange Life")
        Small("Arrows move a part up or down. The pin also puts it in the bar (the bar holds $MAX_TABS). The crossed-out eye turns a part off everywhere, and nothing you logged is lost.", 6)
        Spacer(Modifier.height(8.dp))
        on.forEachIndexed { i, t ->
            Row(
                Modifier.fillMaxWidth().padding(vertical = 3.dp).clip(RoundedCornerShape(18.dp)).background(c.chip).padding(start = 14.dp, end = 2.dp, top = 2.dp, bottom = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(t.icon, null, tint = t.tint.color, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(10.dp))
                Text(t.label, style = MaterialTheme.typography.titleSmall, color = c.text, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                IconButton({ board.saveSections(on.toMutableList().apply { add(i - 1, removeAt(i)) }) }, enabled = i > 0) {
                    Icon(Icons.Outlined.ArrowUpward, "Move ${t.label} up", tint = if (i > 0) c.text else c.subtext.copy(alpha = 0.3f), modifier = Modifier.size(18.dp))
                }
                IconButton({ board.saveSections(on.toMutableList().apply { add(i + 1, removeAt(i)) }) }, enabled = i < on.lastIndex) {
                    Icon(Icons.Outlined.ArrowDownward, "Move ${t.label} down", tint = if (i < on.lastIndex) c.text else c.subtext.copy(alpha = 0.3f), modifier = Modifier.size(18.dp))
                }
                val pinned = t in bar
                val canPin = pinned || bar.size < MAX_TABS
                IconButton({ pinTab(board, a, t, !pinned) }, enabled = canPin) {
                    Icon(
                        if (pinned) Icons.Filled.PushPin else Icons.Outlined.PushPin,
                        if (pinned) "Unpin ${t.label} from the bar" else "Pin ${t.label} to the bar",
                        tint = if (pinned) c.accent else if (canPin) c.subtext else c.subtext.copy(alpha = 0.3f),
                        modifier = Modifier.size(18.dp),
                    )
                }
                IconButton({ board.setSectionOn(t, a, false) }) {
                    Icon(Icons.Outlined.VisibilityOff, "Turn ${t.label} off", tint = c.subtext, modifier = Modifier.size(18.dp))
                }
            }
        }
        if (bar.size >= MAX_TABS) {
            Spacer(Modifier.height(6.dp))
            Small("The bar is full. Unpin something to pin another.")
        }
    }
}

/** Pins a tab to the bar (just before You) or takes it off. Today and You always stay. */
fun pinTab(board: Board, a: com.l1tjais.stratas.data.Answers, t: Tab, pin: Boolean) {
    val bar = board.tabs(a)
    if (!pin) { if (t.removable) board.saveTabs(bar - t); return }
    if (t in bar || bar.size >= MAX_TABS) return
    board.saveTabs(if (bar.last() == Tab.You) bar.dropLast(1) + t + Tab.You else bar + t)
}

/** Touch and hold Life: every part of life, one tap away. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LifeJump(sections: List<Tab>, onPick: (Tab) -> Unit, onClose: () -> Unit) {
    val c = Stratas.colors
    ModalBottomSheet(onDismissRequest = onClose, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), containerColor = c.background) {
        Column(Modifier.padding(horizontal = 18.dp).padding(bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Jump to", style = MaterialTheme.typography.headlineSmall, color = c.text)
            (listOf(Tab.Life) + sections).chunked(3).forEach { row ->
                Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    row.forEach { t ->
                        Column(
                            Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(22.dp)).background(c.card).border(1.dp, c.line, RoundedCornerShape(22.dp))
                                .clickable { onPick(t) }.padding(vertical = 16.dp, horizontal = 6.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Box(Modifier.size(40.dp).clip(RoundedCornerShape(14.dp)).background((if (t == Tab.Life) c.accent else t.tint.color).copy(alpha = 0.16f)), contentAlignment = Alignment.Center) {
                                Icon(t.icon, null, tint = if (t == Tab.Life) c.accent else t.tint.color, modifier = Modifier.size(20.dp))
                            }
                            Spacer(Modifier.height(8.dp))
                            Text(if (t == Tab.Life) "All of life" else t.label, style = MaterialTheme.typography.labelLarge, color = c.text, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
                        }
                    }
                    repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
}

/** Once, for people who had arranged their own tabs: the new short bar, with an easy way back. */
@Composable
fun NewBarCard(board: Board) {
    val env = LocalEnv.current
    val old = board.oldTabs(env.answers) ?: return
    StratasCard {
        SectionLabel("A calmer bar", Icons.Outlined.Tune, Stratas.colors.accent)
        Spacer(Modifier.height(8.dp))
        Text("Money, Health and the other parts of life now live in Life, one tap away.", style = MaterialTheme.typography.titleSmall, color = Stratas.colors.text)
        Small("Touch and hold Life to jump straight to one. You can still pin any of them to the bar.")
        Spacer(Modifier.height(12.dp))
        androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            AccentButton("Keep it", { board.keepNewBar() })
            SoftButton("Bring back my ${old.size} tabs", { board.keepOldBar(env.answers) })
        }
    }
}
