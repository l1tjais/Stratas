package com.l1tjais.stratas.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Bedtime
import androidx.compose.material.icons.outlined.Insights
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material.icons.outlined.Logout
import androidx.compose.material.icons.outlined.PieChart
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.l1tjais.stratas.data.Answers
import com.l1tjais.stratas.data.Q
import com.l1tjais.stratas.learn.AppJournal
import com.l1tjais.stratas.learn.Ending
import com.l1tjais.stratas.learn.Insights
import com.l1tjais.stratas.learn.UsageInsights
import com.l1tjais.stratas.ui.setup.Fact
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

/** Everything Stratas has noticed about how the phone is used, in plain words. */
@Composable
fun InsightsScreen(onBack: () -> Unit) {
    BackHandler(onBack = onBack)
    val c = Stratas.colors
    Column(
        Modifier
            .fillMaxSize()
            .background(c.background)
            .verticalScroll(rememberScrollState())
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onBack) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, "Back", tint = c.text) }
            Text("What I've learned", style = MaterialTheme.typography.headlineSmall, color = c.text)
        }
        InsightsBody()
    }
}

/** The cards of what Stratas has learned, for use inside any page. */
@Composable
fun InsightsBody() {
    val context = LocalContext.current
    val c = Stratas.colors
    val data by produceState<Pair<Insights?, AppJournal.Summary?>?>(null) {
        value = withContext(Dispatchers.Default) { runCatching { UsageInsights.compute(context) }.getOrNull() to runCatching { AppJournal.summary(context) }.getOrNull() }
    }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        val ins = data?.first
        when {
            data == null -> Text("Looking at the last few days…", color = c.subtext, modifier = Modifier.padding(6.dp))
            ins == null -> StratasCard {
                Text("Stratas can't see app use yet.", style = MaterialTheme.typography.titleMedium, color = c.text)
                Spacer(Modifier.height(12.dp))
                AccentButton("Allow usage access", { UsageInsights.openAccessSettings(context) })
            }
            else -> InsightCards(ins, Answers.get(context))
        }
        data?.second?.let { j -> StratasCard {
            SectionLabel("Stratas itself", Icons.Outlined.Logout)
            Spacer(Modifier.height(10.dp))
            Fact("You open Stratas about ${"%.1f".format(Locale.US, j.opensPerDay).removeSuffix(".0")} times a day, for ${duration(j.averageVisit)} each time")
            j.leftFrom.firstOrNull()?.let { Fact("You usually leave from ${it.first}") }
            Spacer(Modifier.height(6.dp))
            Text("The goal: get what you need, then get back to life.", style = MaterialTheme.typography.bodySmall, color = c.subtext)
        } }
        Text(
            "All of this stays on your phone. Nothing is sent anywhere.",
            style = MaterialTheme.typography.bodySmall,
            color = c.subtext,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().padding(vertical = 16.dp),
        )
    }
}

@Composable
private fun InsightCards(ins: Insights, a: Answers) {
    val c = Stratas.colors
    StratasCard {
        SectionLabel("A usual day", Icons.Outlined.Insights)
        Spacer(Modifier.height(10.dp))
        Text(duration(ins.screenPerDay), style = MaterialTheme.typography.displaySmall, color = c.text)
        Text(
            buildString {
                append("on your phone each day, over the last ${ins.days} days")
                a.float(Q.SCREEN_GOAL)?.let { append(". Your goal is ${duration((it * 3_600_000).toLong())}.") }
            },
            style = MaterialTheme.typography.bodyMedium,
            color = c.subtext,
        )
        Spacer(Modifier.height(16.dp))
        DayBars(ins)
        Spacer(Modifier.height(12.dp))
        Fact("${duration(ins.distractingPerDay)} of it in apps that pull you in")
        Fact("You unlock your phone about ${ins.unlocksPerDay.toInt()} times a day")
    }

    StratasCard {
        SectionLabel("When", Icons.Outlined.Schedule)
        Spacer(Modifier.height(12.dp))
        HourBars(ins, a)
        Spacer(Modifier.height(12.dp))
        Fact("Your busiest hour is ${hourName(ins.peakHour)}")
        if (ins.afterBedtimePerDay > 5 * 60_000) Fact("About ${duration(ins.afterBedtimePerDay)} a day after your bedtime (${a[Q.SLEEP] ?: "23:00"})")
    }

    if (ins.apps.isNotEmpty()) StratasCard {
        SectionLabel("Where the time goes", Icons.Outlined.PieChart)
        Spacer(Modifier.height(12.dp))
        val top = ins.apps.take(6)
        val max = top.first().millisPerDay.toFloat()
        top.forEach { app ->
            Column(Modifier.padding(vertical = 6.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (app.distracting) Box(Modifier.size(8.dp).clip(CircleShape).background(c.rose)) else Spacer(Modifier.size(8.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(app.label, style = MaterialTheme.typography.titleSmall, color = c.text, modifier = Modifier.weight(1f))
                    Text(duration(app.millisPerDay), style = MaterialTheme.typography.titleSmall, color = c.text)
                }
                Spacer(Modifier.height(4.dp))
                Box(Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)).background(c.chip)) {
                    Box(Modifier.fillMaxWidth(app.millisPerDay / max).fillMaxHeight().clip(RoundedCornerShape(3.dp)).background(if (app.distracting) c.rose else c.blue))
                }
                Spacer(Modifier.height(3.dp))
                Text(
                    "Opened ${app.opensPerDay.toInt().coerceAtLeast(1)} times a day, ${duration(app.averageSession)} each time",
                    style = MaterialTheme.typography.bodySmall,
                    color = c.subtext,
                )
            }
        }
    }

    StratasCard {
        SectionLabel("Habits", Icons.Outlined.LockOpen)
        Spacer(Modifier.height(10.dp))
        ins.firstAfterUnlock.firstOrNull()?.let { (name, _) ->
            Fact("After unlocking, you reach for $name first" + (ins.firstAfterUnlock.getOrNull(1)?.let { ", then ${it.first}" } ?: ""))
        }
        val total = ins.endings.values.sum()
        if (total > 0) {
            fun pct(e: Ending) = (ins.endings[e] ?: 0) * 100 / total
            Fact("When you leave an app that pulls you in, ${pct(Ending.LockedPhone)}% of the time you lock the phone, ${pct(Ending.HomeScreen)}% you go home, and ${pct(Ending.OtherApp)}% you jump straight to another app")
            ins.endedInto.firstOrNull()?.let { Fact("You jump to ${it.first} most often from there") }
        }
        ins.longest?.let { s ->
            val z = Instant.ofEpochMilli(s.start).atZone(ZoneId.systemDefault())
            Fact("Longest stretch: ${duration(s.length)} on ${ins.longestLabel}, ${z.dayOfWeek.getDisplayName(TextStyle.FULL, Locale.getDefault())} at ${z.format(DateTimeFormatter.ofPattern("HH:mm"))}")
        }
    }
}

/** One bar per day, the last bar is today. */
@Composable
private fun DayBars(ins: Insights) {
    val c = Stratas.colors
    val max = (ins.perDay.maxOfOrNull { it.screenMs } ?: 1L).coerceAtLeast(1L).toFloat()
    Row(Modifier.fillMaxWidth().height(90.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Bottom) {
        ins.perDay.forEachIndexed { i, d ->
            val today = i == ins.perDay.lastIndex
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.fillMaxWidth().height(70.dp), contentAlignment = Alignment.BottomCenter) {
                    Box(Modifier.fillMaxWidth().fillMaxHeight((d.screenMs / max).coerceAtLeast(0.03f)).clip(RoundedCornerShape(6.dp)).background(if (today) c.accent else c.subtext.copy(alpha = 0.4f)))
                }
                Spacer(Modifier.height(4.dp))
                Text(d.date.dayOfWeek.getDisplayName(TextStyle.NARROW, Locale.getDefault()), style = MaterialTheme.typography.bodySmall, color = c.subtext)
            }
        }
    }
}

/** 24 bars, one per hour; bedtime hours are shaded. */
@Composable
private fun HourBars(ins: Insights, a: Answers) {
    val c = Stratas.colors
    val bed = UsageInsights.minutesOf(a[Q.SLEEP]) ?: (23 * 60)
    val wake = UsageInsights.minutesOf(a[Q.WAKE]) ?: (7 * 60)
    fun asleep(h: Int): Boolean {
        val m = h * 60 + 30
        return if (bed > wake) m >= bed || m < wake else m in bed until wake
    }
    val max = (ins.byHour.maxOrNull() ?: 1L).coerceAtLeast(1L).toFloat()
    Canvas(Modifier.fillMaxWidth().height(80.dp)) {
        val gap = 3.dp.toPx()
        val bw = (size.width - gap * 23) / 24
        ins.byHour.forEachIndexed { h, ms ->
            val x = h * (bw + gap)
            val bh = (ms / max) * size.height
            drawRoundRect(
                if (h == ins.peakHour) c.accent else if (asleep(h)) c.blue else c.subtext.copy(alpha = 0.5f),
                Offset(x, size.height - bh), Size(bw, bh.coerceAtLeast(2f)), CornerRadius(4f),
            )
        }
    }
    Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.SpaceBetween) {
        listOf("0", "6", "12", "18", "24").forEach { Text(it, style = MaterialTheme.typography.bodySmall, color = c.subtext) }
    }
    Spacer(Modifier.height(4.dp))
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(10.dp).clip(RoundedCornerShape(3.dp)).background(c.blue))
        Spacer(Modifier.width(6.dp))
        Text("Your sleep hours", style = MaterialTheme.typography.bodySmall, color = c.subtext)
        Spacer(Modifier.width(14.dp))
        Icon(Icons.Outlined.Bedtime, null, tint = c.subtext, modifier = Modifier.size(12.dp))
        Spacer(Modifier.width(4.dp))
        Text("${a[Q.SLEEP] ?: "23:00"} to ${a[Q.WAKE] ?: "07:00"}", style = MaterialTheme.typography.bodySmall, color = c.subtext)
    }
}

