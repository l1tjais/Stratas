package com.l1tjais.stratas.ui.progress

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.l1tjais.stratas.data.Days
import com.l1tjais.stratas.data.Goals
import com.l1tjais.stratas.goals.Units
import com.l1tjais.stratas.goals.left
import com.l1tjais.stratas.goals.read
import com.l1tjais.stratas.ui.Stratas
import com.l1tjais.stratas.ui.home.Empty
import com.l1tjais.stratas.ui.home.LocalEnv
import com.l1tjais.stratas.ui.home.Small
import com.l1tjais.stratas.ui.home.Tab

/** The Goals card on Today: your top goal (two on a full-width card), how far along, and its next step. */
@Composable
fun ColumnScope.GoalsBody(wide: Boolean) {
    val env = LocalEnv.current
    val c = Stratas.colors
    val goals = Goals.get(LocalContext.current)
    val src = rememberSources()
    val u = Units.of(env.answers)
    val active = goals.active()
    if (active.isEmpty()) return Empty("Set a goal, and its next step and progress show up here.", "See ideas") { env.openTab(Tab.Progress) }
    active.take(if (wide) 2 else 1).forEachIndexed { i, g ->
        val r = src.read(g)
        val tint = g.tintColor
        if (i > 0) Spacer(Modifier.height(14.dp))
        Text(g.title, style = MaterialTheme.typography.titleMedium, color = c.text, maxLines = 2, overflow = TextOverflow.Ellipsis)
        Spacer(Modifier.height(8.dp))
        GoalBar(r, tint, null, null, height = 8)
        Spacer(Modifier.height(6.dp))
        Small(listOfNotNull(if (r.hasData) "${(r.fraction * 100).toInt()}%" else null, g.left(r, u)).joinToString(" · ").ifEmpty { "Just started" }, 1)
        g.nextStep?.let { s ->
            Spacer(Modifier.height(6.dp))
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable { tickStep(goals, env.days, g, s) }.padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Outlined.RadioButtonUnchecked, "Tick off", tint = tint, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text(s.text, style = MaterialTheme.typography.bodyMedium, color = c.text, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
    }
    if (!wide && active.size > 1) Small("+${active.size - 1} more", 1)
}

/** When today's one thing came from a goal, ticking it off on Today ticks the step too (and undo unticks it). */
fun oneThingDone(goals: Goals, days: Days, done: Boolean) {
    val link = days.text(Goals.ONE_STEP) ?: return
    goals.setStepDone(link.substringBefore('/'), link.substringAfter('/'), done)
}

/** After picking today's one thing: link it to a goal's next step if it is one, otherwise unlink. */
fun linkOneThing(goals: Goals, days: Days, text: String) {
    val match = goals.nextSteps().firstOrNull { it.second.text == text }
    days.put(Goals.ONE_STEP, match?.let { "${it.first.id}/${it.second.id}" })
}

/**
 * Keeps today's one thing and goal steps in step, wherever the one thing was set or ticked
 * (Today, the morning moment, the evening look-back or the widget).
 */
fun syncOneThing(goals: Goals, days: Days) {
    val one = days.text(Days.ONE)
    var link = days.text(Goals.ONE_STEP)
    val linked = link?.let { l -> goals.find(l.substringBefore('/'))?.steps?.firstOrNull { it.id == l.substringAfter('/') } }
    if (one == null || (linked != null && linked.text != one) || (link != null && linked == null)) {
        days.put(Goals.ONE_STEP, null); link = null
    }
    if (link == null && one != null) {
        goals.nextSteps().firstOrNull { it.second.text == one }?.let { (g, s) -> link = "${g.id}/${s.id}"; days.put(Goals.ONE_STEP, link) }
    }
    val l = link ?: return
    val step = goals.find(l.substringBefore('/'))?.steps?.firstOrNull { it.id == l.substringAfter('/') } ?: return
    val oneDone = days.text(Days.ONE_DONE) == "yes"
    if (oneDone && !step.isDone) goals.setStepDone(l.substringBefore('/'), step.id, true)
    else if (!oneDone && step.done == java.time.LocalDate.now()) goals.setStepDone(l.substringBefore('/'), step.id, false)
}

/** The next steps of your goals, as ideas for today's one thing. */
@Composable
fun rememberNextStepTexts(): List<String> {
    val context = LocalContext.current
    val goals = remember { Goals.get(context) }
    return goals.nextSteps().map { it.second.text }
}
