package com.l1tjais.stratas.ui.home

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.l1tjais.stratas.data.Answers
import com.l1tjais.stratas.data.Days
import com.l1tjais.stratas.health.sleepMinutes
import com.l1tjais.stratas.data.Q
import com.l1tjais.stratas.ui.AccentButton
import com.l1tjais.stratas.ui.SoftButton
import com.l1tjais.stratas.ui.Stratas
import com.l1tjais.stratas.ui.setup.Area
import com.l1tjais.stratas.ui.setup.Pills
import com.l1tjais.stratas.ui.setup.TextAnswer
import com.l1tjais.stratas.ui.setup.TimeSlider
import com.l1tjais.stratas.ui.setup.ValueSlider
import com.l1tjais.stratas.ui.setup.hasArea
import java.time.LocalDate
import java.time.LocalTime

enum class Moment { Morning, Evening }

private fun LocalTime.min() = hour * 60 + minute

/** True when [now] falls between [from] and [to] minutes after midnight, even across midnight. */
private fun within(now: Int, from: Int, to: Int): Boolean {
    val f = from.mod(1440)
    val t = to.mod(1440)
    return if (f <= t) now in f until t else now >= f || now < t
}

/** Morning: from an hour before you wake until three hours after, until you've planned or skipped it. */
fun morningDue(a: Answers, d: Days, now: LocalTime = LocalTime.now()): Boolean {
    val wake = (parseTime(a[Q.WAKE]) ?: LocalTime.of(7, 0)).min()
    return d.text(Days.MORNING) == null && within(now.min(), wake - 60, wake + 180)
}

/** Evening: the three hours before bedtime, until you've looked back or skipped it. */
fun eveningDue(a: Answers, d: Days, now: LocalTime = LocalTime.now()): Boolean {
    val sleep = (parseTime(a[Q.SLEEP]) ?: LocalTime.of(23, 0)).min()
    return d.text(Days.EVENING) == null && within(now.min(), sleep - 180, sleep)
}

private class Step(val title: String, val hint: String?, val content: @Composable () -> Unit)

private val SleepWords = listOf("Badly", "Not great", "Okay", "Well", "Really well")
private val DayWords = listOf("Awful", "Rough", "Hard", "Meh", "Okay", "Fine", "Good", "Really good", "Great", "The best")

/**
 * A short guided moment in a sheet: a few quick steps, mostly taps and sliders.
 * Everything saves as you go; leaving early keeps what you answered.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MomentSheet(moment: Moment, onClose: () -> Unit) {
    val env = LocalEnv.current
    val c = Stratas.colors
    val a = env.answers
    val d = env.days
    val steps = remember(moment) { if (moment == Moment.Morning) morningSteps(a, d) else eveningSteps(a, d) }
    var i by remember { mutableIntStateOf(0) }
    fun finish() {
        d.put(if (moment == Moment.Morning) Days.MORNING else Days.EVENING, "done")
        onClose()
    }
    ModalBottomSheet(onDismissRequest = onClose, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), containerColor = c.background) {
        Column(Modifier.padding(horizontal = 22.dp).padding(bottom = 24.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(if (moment == Moment.Morning) "Your morning" else "Your evening", style = MaterialTheme.typography.labelSmall, color = c.subtext, modifier = Modifier.weight(1f))
                // Little dots show how far along you are.
                steps.indices.forEach { j ->
                    Box(Modifier.padding(start = 6.dp).size(if (j == i) 18.dp else 7.dp, 7.dp).clip(CircleShape).background(if (j <= i) c.accent else c.chip))
                }
            }
            Spacer(Modifier.height(14.dp))
            AnimatedContent(i, transitionSpec = { (fadeIn(tween(250)) + slideInHorizontally(tween(250)) { it / 8 }) togetherWith fadeOut(tween(150)) }, label = "step") { at ->
                val s = steps[at]
                Column(Modifier.fillMaxWidth().heightIn(min = 220.dp)) {
                    Text(s.title, style = MaterialTheme.typography.headlineSmall, color = c.text)
                    if (s.hint != null) {
                        Spacer(Modifier.height(4.dp))
                        Text(s.hint, style = MaterialTheme.typography.bodyMedium, color = c.subtext)
                    }
                    Spacer(Modifier.height(18.dp))
                    s.content()
                }
            }
            Spacer(Modifier.height(18.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                if (i > 0) SoftButton("Back", { i-- })
                Spacer(Modifier.weight(1f))
                if (i < steps.lastIndex) {
                    TextButton({ i++ }) { Text("Skip", color = c.subtext) }
                    AccentButton("Next", { i++ })
                } else {
                    AccentButton("Done", ::finish)
                }
            }
        }
    }
}

private fun morningSteps(a: Answers, d: Days): List<Step> = buildList {
    // How long comes from your phone or watch, if it shared it; how well is yours to say.
    val slept = if (a.hasArea(Area.Health)) d.sleepMinutes() else null
    add(Step("How did you sleep?", slept?.let { "${com.l1tjais.stratas.health.sleepWords(it)} last night." }) {
        ValueSlider(
            d.int(Days.SLEPT)?.toFloat(), 3f, 1f..5f, 1f, { SleepWords[it.toInt() - 1] }, { d.put(Days.SLEPT, it.toInt()) },
            ends = "Badly" to "Really well",
        )
    })
    add(Step("Your one thing today", "The thing that makes today count. Stratas keeps it on top until it's done.") {
        val yesterday = d.today().minusDays(1)
        val unfinished = d.text(Days.ONE, yesterday)?.takeIf { d.text(Days.ONE_DONE, yesterday) != "yes" }
        val ideas = (listOfNotNull(unfinished) + com.l1tjais.stratas.ui.progress.rememberNextStepTexts() + d.plans().mapNotNull { it["text"] } + a.list(Q.HABITS_BUILD) + a.list(Q.INSTEAD)).distinct().take(6)
        var key by remember { mutableIntStateOf(0) }
        androidx.compose.runtime.key(key) { TextAnswer(d.text(Days.ONE), { d.put(Days.ONE, it.trim().ifEmpty { null }); d.put(Days.ONE_DONE, null) }, "Like: go for a run, finish the report") }
        if (ideas.isNotEmpty()) {
            Spacer(Modifier.height(12.dp))
            if (unfinished != null) Text("Yesterday's is first, in case it's still waiting.", style = MaterialTheme.typography.bodySmall, color = Stratas.colors.subtext, modifier = Modifier.padding(bottom = 8.dp))
            Pills(ideas, { it == d.text(Days.ONE) }) { d.put(Days.ONE, it); d.put(Days.ONE_DONE, null); key++ }
        }
    })
    if (a.hasArea(Area.Plans)) add(Step("Anything else today?", "Up to three things, so the day stays light. A time is optional.") { PlansEditor(d) })
}

private fun eveningSteps(a: Answers, d: Days): List<Step> = buildList {
    d.text(Days.ONE)?.let { one ->
        add(Step("Did you do it?", "Your one thing: $one") {
            val done = d.text(Days.ONE_DONE) == "yes"
            Pills(listOf("Yes, done", "Not today"), { (it == "Yes, done") == done && (done || d.text(Days.ONE_DONE) == "no") }) {
                d.put(Days.ONE_DONE, if (it == "Yes, done") "yes" else "no")
            }
        })
    }
    add(Step("How was today?", null) {
        ValueSlider(d.int(Days.RATING)?.toFloat(), 6f, 1f..10f, 1f, { "${it.toInt()} · ${DayWords[it.toInt() - 1]}" }, { d.put(Days.RATING, it.toInt()) }, ends = "Awful" to "The best")
    })
    val habits = a.list(Q.HABITS_BUILD)
    if (a.hasArea(Area.Habits) && habits.isNotEmpty()) add(Step("Which habits did you do?", "Tap the ones you did today.") {
        Pills(habits, { it in d.doneHabits() }) { d.toggleHabit(it) }
    })
    add(Step("One good thing about today", "Small counts. It's just for you.") {
        TextAnswer(d.text(Days.GOOD), { d.put(Days.GOOD, it.trim().ifEmpty { null }) }, "Like: a long walk, a good talk with Sam", singleLine = false)
    })
}

/** Today's plans: up to three, each with an optional time. */
@Composable
fun PlansEditor(d: Days) {
    val c = Stratas.colors
    val plans = d.plans()
    var adding by remember { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        plans.forEachIndexed { i, p ->
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(c.chip).padding(start = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(listOfNotNull(p["time"], p["text"]).joinToString("  "), style = MaterialTheme.typography.bodyLarge, color = c.text, modifier = Modifier.weight(1f).padding(vertical = 12.dp))
                IconButton({ d.setPlans(plans.filterIndexed { j, _ -> j != i }) }) { Icon(Icons.Outlined.Close, "Remove", tint = c.subtext) }
            }
        }
        if (plans.size < 3) SoftButton(if (plans.isEmpty()) "Add a plan" else "Add another", { adding = true })
    }
    if (adding) PlanDialog { text, time ->
        adding = false
        if (text != null) d.setPlans(sortPlans(plans + buildMap { put("text", text); time?.let { put("time", it) } }))
    }
}

/** Plans with a time come first, earliest first. */
fun sortPlans(p: List<Map<String, String>>) = p.sortedWith(compareBy({ it["time"] == null }, { it["time"] ?: "" }))

/** A new plan for today, with an optional time. */
@Composable
fun PlanDialog(onDone: (String?, String?) -> Unit) {
    val c = Stratas.colors
    var text by remember { mutableStateOf("") }
    var time by remember { mutableStateOf<String?>(null) }
    AlertDialog(
        onDismissRequest = { onDone(null, null) },
        containerColor = c.card,
        title = { Text("A plan for today", style = MaterialTheme.typography.titleLarge, color = c.text) },
        text = {
            Column {
                TextAnswer("", { text = it }, "Like: call mum, gym")
                Spacer(Modifier.height(16.dp))
                Text("When? (optional)", style = MaterialTheme.typography.titleSmall, color = c.text)
                Spacer(Modifier.height(6.dp))
                TimeSlider(time, "18:00", 5 * 60, 24 * 60, { time = it })
                if (time != null) Text(
                    "Any time instead",
                    style = MaterialTheme.typography.labelMedium,
                    color = c.accent,
                    modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable { time = null }.padding(vertical = 4.dp),
                )
            }
        },
        confirmButton = { AccentButton("Add", { onDone(text.trim().takeIf { it.isNotEmpty() }, time) }) },
        dismissButton = { TextButton({ onDone(null, null) }) { Text("Cancel", color = c.subtext) } },
    )
}
