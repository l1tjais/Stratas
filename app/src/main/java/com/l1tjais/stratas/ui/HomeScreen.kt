package com.l1tjais.stratas.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.SystemUpdate
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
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

@Composable
fun HomeScreen(
    updateState: UpdateState,
    onCheckForUpdates: () -> Unit,
    onUpdate: () -> Unit,
    onAllowInstalls: () -> Unit,
    onShowWhatsNew: () -> Unit,
) {
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { visible = true }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .safeDrawingPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 32.dp),
    ) {
        AnimatedVisibility(
            visible = visible,
            enter = fadeIn(tween(700)) + slideInVertically(tween(700)) { it / 4 },
        ) {
            Column {
                Text(
                    greeting(),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    "Stratas",
                    style = MaterialTheme.typography.displaySmall,
                    fontWeight = FontWeight.SemiBold,
                )
                Spacer(Modifier.height(24.dp))
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(Modifier.padding(20.dp)) {
                        Text("Your life, in one place.", style = MaterialTheme.typography.titleLarge)
                        Spacer(Modifier.height(8.dp))
                        Text(
                            "This is the very first version. We're building it step by step: " +
                                "first open, then your dashboard, then money, health, plans, people and progress. " +
                                "The goal is simple: less time on screens, more time living.",
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }

        Spacer(Modifier.weight(1f))
        Spacer(Modifier.height(32.dp))

        UpdateCard(updateState, onCheckForUpdates, onUpdate, onAllowInstalls)

        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "Version ${BuildConfig.VERSION_NAME}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.width(8.dp))
            TextButton(onClick = onShowWhatsNew) { Text("What's new") }
        }
    }
}

@Composable
private fun UpdateCard(state: UpdateState, onCheck: () -> Unit, onUpdate: () -> Unit, onAllow: () -> Unit) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
        modifier = Modifier.fillMaxWidth(),
    ) {
        AnimatedContent(
            targetState = state,
            contentKey = { it::class },
            transitionSpec = { fadeIn(tween(300)) togetherWith fadeOut(tween(300)) },
            label = "update",
        ) { s ->
            Column(Modifier.padding(16.dp)) {
                when (s) {
                    UpdateState.Idle, UpdateState.UpToDate -> StatusRow(
                        icon = { Icon(Icons.Outlined.CheckCircle, null, tint = MaterialTheme.colorScheme.primary) },
                        title = if (s == UpdateState.UpToDate) "You're on the newest version" else "Looking for updates",
                        action = { TextButton(onClick = onCheck) { Text("Check now") } },
                    )
                    UpdateState.Checking -> StatusRow(
                        icon = { CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp) },
                        title = "Looking for a new version…",
                    )
                    is UpdateState.Available -> StatusRow(
                        icon = { Icon(Icons.Outlined.SystemUpdate, null, tint = MaterialTheme.colorScheme.secondary) },
                        title = "Version ${s.release.versionName} is ready",
                        action = { FilledTonalButton(onClick = onUpdate) { Text("Update") } },
                    )
                    is UpdateState.Downloading -> {
                        StatusRow(
                            icon = { Icon(Icons.Outlined.SystemUpdate, null, tint = MaterialTheme.colorScheme.secondary) },
                            title = "Getting version ${s.release.versionName}…",
                        )
                        Spacer(Modifier.height(12.dp))
                        LinearProgressIndicator(progress = { s.progress }, modifier = Modifier.fillMaxWidth())
                    }
                    is UpdateState.Installing -> StatusRow(
                        icon = { CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp) },
                        title = "Installing version ${s.release.versionName}…",
                    )
                    is UpdateState.NeedsPermission -> {
                        StatusRow(
                            icon = { Icon(Icons.Outlined.SystemUpdate, null, tint = MaterialTheme.colorScheme.secondary) },
                            title = "Version ${s.release.versionName} is ready",
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            "One time only: allow Stratas to install its own updates. Turn on the switch, then come back.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.height(12.dp))
                        FilledTonalButton(onClick = onAllow) { Text("Allow updates") }
                    }
                    is UpdateState.Failed -> StatusRow(
                        icon = { Icon(Icons.Outlined.CloudOff, null, tint = MaterialTheme.colorScheme.error) },
                        title = s.message,
                        action = { TextButton(onClick = onCheck) { Text("Try again") } },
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
        Text(title, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        action?.invoke()
    }
}

private fun greeting(): String = when (LocalTime.now().hour) {
    in 5..11 -> "Good morning"
    in 12..17 -> "Good afternoon"
    in 18..22 -> "Good evening"
    else -> "Hey, it's late"
}
