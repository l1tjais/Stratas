package com.l1tjais.stratas.limits

import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.HourglassBottom
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.l1tjais.stratas.Away
import com.l1tjais.stratas.learn.UsageInsights
import com.l1tjais.stratas.ui.AccentButton
import com.l1tjais.stratas.ui.SectionLabel
import com.l1tjais.stratas.ui.SoftButton
import com.l1tjais.stratas.ui.Stratas
import com.l1tjais.stratas.ui.StratasCard
import com.l1tjais.stratas.ui.duration
import com.l1tjais.stratas.ui.setup.ValueSlider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Where you pick apps, give each a daily time, and turn limits on or off. */
class LimitsActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent {
            LimitsTheme {
                val dark = Stratas.colors.isDark
                val clear = android.graphics.Color.TRANSPARENT
                enableEdgeToEdge(
                    statusBarStyle = if (dark) SystemBarStyle.dark(clear) else SystemBarStyle.light(clear, clear),
                    navigationBarStyle = if (dark) SystemBarStyle.dark(clear) else SystemBarStyle.light(clear, clear),
                )
                LimitsScreen(onBack = ::finish)
            }
        }
    }

    override fun finish() {
        // Back to Stratas without replaying the sunrise.
        Away.markOwnTrip()
        super.finish()
    }

    companion object {
        fun open(context: Context) {
            Away.markOwnTrip()
            context.startActivity(Intent(context, LimitsActivity::class.java))
        }
    }
}

@Composable
fun LimitsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val c = Stratas.colors
    val limits = remember { Limits.get(context) }
    var refresh by remember { mutableIntStateOf(0) }
    var usage by remember { mutableStateOf(UsageInsights.hasAccess(context)) }
    var watcher by remember { mutableStateOf(Limits.watcherOn(context)) }
    var triedWatcher by remember { mutableStateOf(false) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        usage = UsageInsights.hasAccess(context)
        watcher = Limits.watcherOn(context)
        refresh++
    }
    val used by produceState(emptyMap<String, Long>(), usage, refresh) {
        value = if (usage) withContext(Dispatchers.Default) { runCatching { Limits.usedTodayAll(context) }.getOrDefault(emptyMap()) } else emptyMap()
    }
    val candidates by produceState(emptyList<String>(), usage) {
        value = withContext(Dispatchers.Default) { pickableApps(context) }
    }
    var open by remember { mutableStateOf<String?>(null) }
    var showAll by remember { mutableStateOf(false) }

    Column(
        Modifier
            .fillMaxSize()
            .background(c.background)
            .verticalScroll(rememberScrollState())
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 18.dp)
            .padding(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onBack) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, "Back", tint = c.text) }
            Text("App limits", style = MaterialTheme.typography.headlineSmall, color = c.text)
        }

        StratasCard {
            SectionLabel("How it works", Icons.Outlined.Lightbulb)
            Spacer(Modifier.height(10.dp))
            Line("Give an app a time for each day. A minute before it runs out, a small note lets you know.")
            Line("When the time is up, Stratas covers the app with a calm screen.")
            Line("You can always get more time, but each time today asks a little more of you.")
            Line("Calls, messages, contacts and settings are never blocked. Everything starts fresh at midnight.")
        }

        if (!usage || !watcher) {
            StratasCard {
                SectionLabel("Two permissions, one time", Icons.Outlined.Shield)
                Spacer(Modifier.height(12.dp))
                Permission(
                    done = usage,
                    title = "1. See how long apps are open",
                    text = "Stratas reads how many minutes each app was open today. This never leaves your phone.",
                    button = "Allow usage access",
                ) { UsageInsights.openAccessSettings(context) }
                Spacer(Modifier.height(16.dp))
                Permission(
                    done = watcher,
                    title = "2. Notice when a limited app opens",
                    text = "Android only lets apps know which app is open through its Accessibility settings. " +
                        "Stratas uses it for that alone: it doesn't read your screen or anything you type.\n\n" +
                        "In the list, tap Installed apps (or Downloaded apps), then Stratas, and turn it on.",
                    button = "Open Accessibility",
                ) { triedWatcher = true; Limits.openWatcherSettings(context) }
                if (!watcher && triedWatcher) {
                    Spacer(Modifier.height(12.dp))
                    Text(
                        "Switch grey, or a message about a restricted setting? Android does this for apps that aren't from the Play Store. " +
                            "Open App info, tap ⋮ at the top right, choose Allow restricted settings, then try step 2 again.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = c.subtext,
                    )
                    Spacer(Modifier.height(10.dp))
                    SoftButton("Open App info", { Limits.openAppInfo(context) })
                }
            }
        }

        if (limits.minutes.isNotEmpty()) {
            StratasCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Limits on", style = MaterialTheme.typography.titleMedium, color = c.text)
                        Text(
                            if (limits.on.value) "Apps are covered when their time is up." else "Paused. Nothing gets covered.",
                            style = MaterialTheme.typography.bodySmall,
                            color = c.subtext,
                        )
                    }
                    Switch(
                        checked = limits.on.value,
                        onCheckedChange = { limits.setOn(it) },
                        colors = SwitchDefaults.colors(checkedTrackColor = c.accent, checkedThumbColor = c.onAccent, uncheckedTrackColor = c.chip, uncheckedBorderColor = c.chip),
                    )
                }
            }

            StratasCard(Modifier.animateContentSize()) {
                SectionLabel("Your limits", Icons.Outlined.HourglassBottom)
                Spacer(Modifier.height(10.dp))
                limits.minutes.keys.sortedBy { UsageInsights.label(context, it).lowercase() }.forEach { pkg ->
                    val mins = limits.minutes[pkg] ?: return@forEach
                    val extra = limits.extraMinutesToday(pkg)
                    val spent = used[pkg] ?: 0L
                    LimitRow(pkg, mins, extra, spent, expanded = open == pkg) { open = if (open == pkg) null else pkg }
                    if (open == pkg) {
                        Spacer(Modifier.height(10.dp))
                        ValueSlider(
                            value = mins.toFloat(),
                            default = 30f,
                            range = 5f..240f,
                            step = 5f,
                            label = { minutesText(it.toInt()) + " a day" },
                            onChange = { limits.set(pkg, it.toInt()) },
                            ends = "5 min" to "4 h",
                        )
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                            TextButton(onClick = { limits.set(pkg, null); open = null }) {
                                Text("Remove limit", color = c.error, style = MaterialTheme.typography.labelLarge)
                            }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                }
            }
        }

        val free = candidates.filter { it !in limits.minutes }
        if (free.isNotEmpty()) {
            StratasCard(Modifier.animateContentSize()) {
                SectionLabel(if (limits.minutes.isEmpty()) "Pick an app to limit" else "Add a limit", Icons.Outlined.Add)
                Spacer(Modifier.height(10.dp))
                val shown = if (showAll) free else free.take(6)
                shown.forEach { pkg ->
                    AppRow(pkg, line = used[pkg]?.takeIf { it > 60_000 }?.let { "${duration(it)} today" }) {
                        limits.set(pkg, 30)
                        open = pkg
                    }
                    Spacer(Modifier.height(8.dp))
                }
                if (free.size > 6) {
                    TextButton(onClick = { showAll = !showAll }) {
                        Text(if (showAll) "Show fewer" else "Show all apps (${free.size})", color = c.accent, style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }

        val reasons = limits.reasons().take(5)
        if (reasons.isNotEmpty()) {
            StratasCard {
                SectionLabel("Why you kept going", Icons.Outlined.ChatBubbleOutline)
                Spacer(Modifier.height(10.dp))
                reasons.forEach { r ->
                    Text("“${r.why}”", style = MaterialTheme.typography.bodyLarge, color = c.text)
                    Text("${UsageInsights.label(context, r.pkg)}, ${dayName(r.date)}", style = MaterialTheme.typography.bodySmall, color = c.subtext)
                    Spacer(Modifier.height(8.dp))
                }
            }
        }
    }
}

@Composable
private fun Line(text: String) {
    Row(Modifier.padding(vertical = 3.dp)) {
        Text("•", color = Stratas.colors.accent, style = MaterialTheme.typography.bodyLarge)
        Spacer(Modifier.width(10.dp))
        Text(text, style = MaterialTheme.typography.bodyMedium, color = Stratas.colors.text)
    }
}

@Composable
private fun Permission(done: Boolean, title: String, text: String, button: String, onClick: () -> Unit) {
    val c = Stratas.colors
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(title, style = MaterialTheme.typography.titleSmall, color = c.text, modifier = Modifier.weight(1f))
        if (done) Icon(Icons.Outlined.CheckCircle, "Done", tint = c.accent)
    }
    if (!done) {
        Spacer(Modifier.height(4.dp))
        Text(text, style = MaterialTheme.typography.bodyMedium, color = c.subtext)
        Spacer(Modifier.height(10.dp))
        AccentButton(button, onClick)
    }
}

@Composable
private fun AppIcon(pkg: String) {
    val context = LocalContext.current
    val icon by produceState<ImageBitmap?>(null, pkg) {
        value = withContext(Dispatchers.IO) {
            runCatching { context.packageManager.getApplicationIcon(pkg).toBitmap(96, 96).asImageBitmap() }.getOrNull()
        }
    }
    icon?.let { Image(it, null, Modifier.size(36.dp).clip(RoundedCornerShape(10.dp))) } ?: Spacer(Modifier.size(36.dp))
}

@Composable
private fun LimitRow(pkg: String, mins: Int, extra: Int, spent: Long, expanded: Boolean, onClick: () -> Unit) {
    val context = LocalContext.current
    val c = Stratas.colors
    val label = remember(pkg) { UsageInsights.label(context, pkg) }
    val allowed = (mins + extra) * 60_000L
    val over = spent >= allowed
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(if (expanded) c.accent.copy(alpha = 0.14f) else c.chip.copy(alpha = 0.5f))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AppIcon(pkg)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(label, style = MaterialTheme.typography.titleSmall, color = c.text, modifier = Modifier.weight(1f))
                Text(minutesText(mins), style = MaterialTheme.typography.titleSmall, color = c.text)
            }
            Spacer(Modifier.height(6.dp))
            LinearProgressIndicator(
                progress = { (spent / allowed.toFloat()).coerceIn(0f, 1f) },
                modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)),
                color = if (over) c.rose else c.accent,
                trackColor = c.chip,
                drawStopIndicator = {},
                gapSize = 0.dp,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                when {
                    over -> "Time's up for today" + if (extra > 0) " (${minutesText(extra)} extra added)" else ""
                    spent < 60_000 -> "Not opened today"
                    else -> "${duration(spent)} used today" + if (extra > 0) ", ${minutesText(extra)} extra added" else ""
                },
                style = MaterialTheme.typography.bodySmall,
                color = c.subtext,
            )
        }
    }
}

@Composable
private fun AppRow(pkg: String, line: String?, onClick: () -> Unit) {
    val context = LocalContext.current
    val c = Stratas.colors
    val label = remember(pkg) { UsageInsights.label(context, pkg) }
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(c.chip.copy(alpha = 0.5f))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AppIcon(pkg)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.bodyLarge, color = c.text)
            if (line != null) Text(line, style = MaterialTheme.typography.bodySmall, color = c.subtext)
        }
        Icon(Icons.Outlined.Add, "Add a limit", tint = c.accent)
    }
}

/**
 * Apps you could limit: everything with an icon in the app drawer, except the ones that are never
 * blocked. The apps that pull you in most come first, then the ones you use most, then the rest.
 */
private fun pickableApps(context: Context): List<String> {
    val pm = context.packageManager
    val launcher = pm.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), PackageManager.MATCH_ALL)
        .map { it.activityInfo.packageName }.distinct()
        .filter { !Limits.neverBlock(context, it) }
    val week = if (UsageInsights.hasAccess(context)) runCatching {
        val now = System.currentTimeMillis()
        context.getSystemService(UsageStatsManager::class.java).queryAndAggregateUsageStats(now - 7L * 86_400_000, now)
            .mapValues { it.value.totalTimeInForeground }
    }.getOrDefault(emptyMap()) else emptyMap()
    return launcher.sortedWith(
        compareByDescending<String> { UsageInsights.isDistracting(context, it) }
            .thenByDescending { week[it] ?: 0L }
            .thenBy { UsageInsights.label(context, it).lowercase() },
    )
}

private fun dayName(date: String): String {
    val d = runCatching { java.time.LocalDate.parse(date) }.getOrNull() ?: return date
    val today = java.time.LocalDate.now()
    return when (d) {
        today -> "today"
        today.minusDays(1) -> "yesterday"
        else -> d.format(java.time.format.DateTimeFormatter.ofPattern("EEE d MMM"))
    }
}

/** The way in from the You tab: how many apps have limits, and a button to change them. */
@Composable
fun LimitsCard() {
    val context = LocalContext.current
    val c = Stratas.colors
    val limits = remember { Limits.get(context) }
    StratasCard {
        SectionLabel("App limits", Icons.Outlined.HourglassBottom)
        Spacer(Modifier.height(8.dp))
        val n = limits.minutes.size
        Text(
            when {
                n == 0 -> "Give the apps that pull you in a time for each day. When it's up, Stratas covers them with a calm screen."
                !limits.on.value -> "Paused. $n ${if (n == 1) "app has" else "apps have"} a limit, but nothing gets covered."
                else -> "$n ${if (n == 1) "app has" else "apps have"} a daily limit."
            },
            style = MaterialTheme.typography.bodyMedium,
            color = c.subtext,
        )
        Spacer(Modifier.height(14.dp))
        SoftButton(if (n == 0) "Set app limits" else "Change limits", { LimitsActivity.open(context) })
    }
}
