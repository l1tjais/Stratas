package com.l1tjais.stratas.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.outlined.WbTwilight
import androidx.compose.ui.graphics.Color
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.SystemUpdate
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.l1tjais.stratas.BuildConfig
import com.l1tjais.stratas.update.UpdateState
import java.time.LocalTime
import androidx.compose.foundation.clickable
import androidx.compose.material.icons.outlined.Insights
import androidx.compose.material.icons.outlined.Person
import androidx.compose.runtime.produceState
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.l1tjais.stratas.learn.Insights
import com.l1tjais.stratas.learn.UsageInsights
import com.l1tjais.stratas.ui.setup.Fact
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun HomeScreen(
    updateState: UpdateState,
    onCheckForUpdates: () -> Unit,
    onUpdate: () -> Unit,
    onAllowInstalls: () -> Unit,
    onShowWhatsNew: () -> Unit,
    onOpenInsights: () -> Unit,
    onEditAnswers: () -> Unit,
    name: String?,
    phase: SkyPhase = rememberSkyPhase(),
) {
    val c = Stratas.colors
    val topInset = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { visible = true }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(c.background)
            .verticalScroll(rememberScrollState())
            .windowInsetsPadding(WindowInsets.navigationBars),
    ) {
        Box {
            // The sky fills the top of the screen and changes with the time of day.
            SkyScene(phase, c.background, Modifier.fillMaxWidth().height(300.dp + topInset))
            Column(
                Modifier
                    .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))
                    .padding(horizontal = 18.dp)
                    .padding(top = 20.dp),
            ) {
                val onSky = if (phase.isBright) Color(0xFF33292B) else Color(0xFFFFF7F0)
                val onSkySoft = if (phase.isBright) Color(0xFF5C4A45) else Color(0xFFF3E4DC)
                Text(
                    "${today()} · ${phase.label()}",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = onSkySoft,
                )
                Spacer(Modifier.height(4.dp))
                Text(greeting() + (name?.let { ", $it" } ?: ""), style = MaterialTheme.typography.headlineMedium, color = onSky)
                Spacer(Modifier.height(150.dp))

                AnimatedVisibility(
                    visible = visible,
                    enter = fadeIn(tween(700)) + slideInVertically(tween(700)) { it / 6 },
                ) {
                    LearningCard(onOpenInsights)
                }
            }
        }

        Column(Modifier.padding(horizontal = 18.dp)) {
            Spacer(Modifier.height(16.dp))
            StratasCard {
                SectionLabel("About you", Icons.Outlined.Person)
                Spacer(Modifier.height(8.dp))
                Text(
                    "Your answers shape what Stratas shows you. Change them whenever life changes.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = c.subtext,
                )
                Spacer(Modifier.height(14.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    SoftButton("Change answers", onEditAnswers)
                    TextButton(onClick = onShowWhatsNew) { Text("What's new", color = c.accent, style = MaterialTheme.typography.labelLarge) }
                }
            }
            Spacer(Modifier.height(16.dp))
            UpdateCard(updateState, onCheckForUpdates, onUpdate, onAllowInstalls)
            Spacer(Modifier.height(14.dp))
            Text(
                "Version ${BuildConfig.VERSION_NAME}",
                style = MaterialTheme.typography.bodySmall,
                color = c.subtext,
                modifier = Modifier.padding(start = 6.dp),
            )
            Spacer(Modifier.height(24.dp))
        }
    }
}

/** A few things Stratas has noticed, or a way to let it start noticing. */
@Composable
private fun LearningCard(onOpen: () -> Unit) {
    val c = Stratas.colors
    val context = LocalContext.current
    var access by remember { mutableStateOf(UsageInsights.hasAccess(context)) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { access = UsageInsights.hasAccess(context) }
    val ins by produceState<Insights?>(null, access) {
        value = if (access) withContext(Dispatchers.Default) { UsageInsights.compute(context) } else null
    }
    StratasCard(Modifier.clickable(enabled = access, onClick = onOpen)) {
        SectionLabel("What I'm learning", Icons.Outlined.Insights)
        Spacer(Modifier.height(10.dp))
        val i = ins
        when {
            !access -> {
                Text("Let Stratas learn your habits", style = MaterialTheme.typography.headlineSmall, color = c.text)
                Spacer(Modifier.height(8.dp))
                Text(
                    "Allow usage access and Stratas notices when you're on your phone, on what, and what pulls you back in. It stays on your phone.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = c.subtext,
                )
                Spacer(Modifier.height(16.dp))
                AccentButton("Allow usage access", { UsageInsights.openAccessSettings(context) })
            }
            i == null -> Text("Looking at your last few days…", style = MaterialTheme.typography.bodyMedium, color = c.subtext)
            else -> {
                Text(
                    duration(i.today?.screenMs ?: 0) + " today",
                    style = MaterialTheme.typography.headlineSmall,
                    color = c.text,
                )
                Spacer(Modifier.height(4.dp))
                Text("Usually ${duration(i.screenPerDay)} a day", style = MaterialTheme.typography.bodyMedium, color = c.subtext)
                Spacer(Modifier.height(10.dp))
                Fact("Busiest hour: ${hourName(i.peakHour)}")
                i.apps.firstOrNull { it.distracting }?.let { Fact("${it.label} takes ${duration(it.millisPerDay)} a day") }
                Spacer(Modifier.height(12.dp))
                AccentButton("See everything", onOpen)
            }
        }
    }
}

@Composable
private fun UpdateCard(state: UpdateState, onCheck: () -> Unit, onUpdate: () -> Unit, onAllow: () -> Unit) {
    val c = Stratas.colors
    StratasCard(Modifier.padding(0.dp)) {
        AnimatedContent(
            targetState = state,
            contentKey = { it::class },
            transitionSpec = { fadeIn(tween(300)) togetherWith fadeOut(tween(300)) },
            label = "update",
        ) { s ->
            Column {
                when (s) {
                    UpdateState.Idle, UpdateState.UpToDate -> StatusRow(
                        icon = { Icon(Icons.Outlined.CheckCircle, null, tint = c.accent) },
                        title = if (s == UpdateState.UpToDate) "You're on the newest version" else "Looking for updates",
                        action = { TextButton(onClick = onCheck) { Text("Check now", color = c.accent, style = MaterialTheme.typography.labelLarge) } },
                    )
                    UpdateState.Checking -> StatusRow(
                        icon = { CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp, color = c.accent, trackColor = c.chip) },
                        title = "Looking for a new version…",
                    )
                    is UpdateState.Available -> StatusRow(
                        icon = { Icon(Icons.Outlined.SystemUpdate, null, tint = c.rose) },
                        title = "Version ${s.release.versionName} is ready",
                        action = { AccentButton("Update", onUpdate) },
                    )
                    is UpdateState.Downloading -> {
                        StatusRow(
                            icon = { Icon(Icons.Outlined.SystemUpdate, null, tint = c.rose) },
                            title = "Getting version ${s.release.versionName}…",
                        )
                        Spacer(Modifier.height(12.dp))
                        LinearProgressIndicator(progress = { s.progress }, modifier = Modifier.fillMaxWidth(), color = c.accent, trackColor = c.chip)
                    }
                    is UpdateState.Installing -> StatusRow(
                        icon = { CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp, color = c.accent, trackColor = c.chip) },
                        title = "Installing version ${s.release.versionName}…",
                    )
                    is UpdateState.NeedsPermission -> {
                        StatusRow(
                            icon = { Icon(Icons.Outlined.SystemUpdate, null, tint = c.rose) },
                            title = "Version ${s.release.versionName} is ready",
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            "One time only: allow Stratas to install its own updates. Turn on the switch, then come back.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = c.subtext,
                        )
                        Spacer(Modifier.height(12.dp))
                        AccentButton("Allow updates", onAllow)
                    }
                    is UpdateState.Failed -> StatusRow(
                        icon = { Icon(Icons.Outlined.CloudOff, null, tint = c.error) },
                        title = s.message,
                        action = { TextButton(onClick = onCheck) { Text("Try again", color = c.accent, style = MaterialTheme.typography.labelLarge) } },
                    )
                }
            }
        }
    }
}

@Composable
private fun StatusRow(
    icon: @Composable () -> Unit,
    title: String,
    action: (@Composable () -> Unit)? = null,
) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        icon()
        Text(title, style = MaterialTheme.typography.titleSmall, color = Stratas.colors.text, modifier = Modifier.weight(1f))
        action?.invoke()
    }
}

private fun today(): String =
    LocalDate.now().format(DateTimeFormatter.ofPattern("EEE, MMM d", Locale.getDefault())).uppercase(Locale.getDefault())

private fun SkyPhase.label(): String = when (this) {
    SkyPhase.EarlyMorning -> "EARLY MORNING"
    SkyPhase.Midday -> "DAYTIME"
    SkyPhase.Evening -> "EVENING"
    SkyPhase.Night -> "NIGHT"
}

private fun greeting(): String = when (LocalTime.now().hour) {
    in 5..11 -> "Good morning"
    in 12..17 -> "Good afternoon"
    in 18..22 -> "Good evening"
    else -> "Hey, it's late"
}
