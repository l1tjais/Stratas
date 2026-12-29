package com.l1tjais.stratas.ui.home

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.IconButton
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.SystemUpdate
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.l1tjais.stratas.BuildConfig
import com.l1tjais.stratas.data.Board
import com.l1tjais.stratas.data.Q
import com.l1tjais.stratas.ui.AccentButton
import com.l1tjais.stratas.ui.Daybreak
import com.l1tjais.stratas.ui.Dusk
import com.l1tjais.stratas.ui.SectionLabel
import com.l1tjais.stratas.ui.SkyPhase
import com.l1tjais.stratas.ui.SoftButton
import com.l1tjais.stratas.ui.Stratas
import com.l1tjais.stratas.ui.StratasCard
import com.l1tjais.stratas.ui.setup.Area
import com.l1tjais.stratas.ui.setup.OnePill
import com.l1tjais.stratas.ui.setup.Pills
import com.l1tjais.stratas.ui.setup.hasArea
import com.l1tjais.stratas.limits.LimitsCard
import com.l1tjais.stratas.update.UpdateState

/** You: how Stratas looks and behaves, your answers, and updates. */
@Composable
fun YouPage(board: Board, phase: SkyPhase, updateState: UpdateState, actions: ShellActions, onArrange: () -> Unit) {
    val env = LocalEnv.current
    val a = env.answers
    val c = Stratas.colors
    SkyPage(board, phase, null, a.name ?: "You") {
        StratasCard {
            SectionLabel("Make it yours", Icons.Outlined.Palette)
            Spacer(Modifier.height(14.dp))

            Setting("Dark or light")
            val theme = when (a[Q.THEME]) { "dark" -> "Dusk"; "light" -> "Daybreak"; else -> "Follow phone" }
            OnePill(listOf("Follow phone", "Dusk", "Daybreak"), theme) {
                a[Q.THEME] = when (it) { "Dusk" -> "dark"; "Daybreak" -> "light"; else -> "phone" }
            }

            Setting("Accent color", "Buttons, the plus and the tabs")
            val accent = board.accent()
            val usual = if (c.isDark) Dusk.accent else Daybreak.accent
            SwatchRow(listOf(Brush.linearGradient(listOf(usual, usual))) + Tint.entries.map { Brush.linearGradient(listOf(it.color, it.color)) }, if (accent == null) 0 else accent.ordinal + 1) { i ->
                board[Board.ACCENT] = if (i == 0) null else Tint.entries[i - 1].name
            }
            Spacer(Modifier.height(4.dp))
            Small(accent?.label ?: "Sunrise (the usual)", 1)

            Setting("Main card", "The big card on Today")
            val hero = board.hero()
            SwatchRow(Hero.entries.map { h -> h.colors(phase).let { (from, to) -> Brush.linearGradient(listOf(from, to)) } }, hero.ordinal) { i ->
                board[Board.HERO] = Hero.entries[i].name
            }
            Spacer(Modifier.height(4.dp))
            Small(hero.label, 1)

            Setting("Sky at the top")
            OnePill(SkySize.entries.map { it.label }, board.sky().label) { pick ->
                board[Board.SKY] = SkySize.entries.firstOrNull { it.label == pick }?.name
            }

            Setting("Tabs in the bar", "Up to $MAX_TABS, in any order. Today, Life and You always stay. Every part of life is also in Life, so the bar can stay short.")
            TabChooser(board)

            Setting("Cards on Today")
            SoftButton("Arrange cards", onArrange)
        }

        LimitsCard()

        StratasCard {
            SectionLabel("About you", Icons.Outlined.Person)
            Spacer(Modifier.height(8.dp))
            val picked = Area.entries.filter { a.hasArea(it) }.joinToString(", ") { it.title.lowercase() }
            Small(
                if (picked.isEmpty()) "Your answers shape what Stratas shows you. Change them whenever life changes."
                else "Helping with screen time, $picked. Change your answers whenever life changes.",
                4,
            )
            Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                SoftButton("Change answers", actions.onEditAnswers)
                TextButton(onClick = actions.onShowWhatsNew) { Text("What's new", color = c.accent, style = MaterialTheme.typography.labelLarge) }
            }
        }

        UpdateCard(updateState, actions.onCheckForUpdates, actions.onUpdate, actions.onAllowInstalls)
        Text("Version ${BuildConfig.VERSION_NAME}", style = MaterialTheme.typography.bodySmall, color = c.subtext, modifier = Modifier.padding(start = 6.dp))
    }
}

/** Your tabs in order, with arrows to move them, then the ones you can add. */
@Composable
private fun TabChooser(board: Board) {
    val env = LocalEnv.current
    val c = Stratas.colors
    val chosen = board.tabs(env.answers)
    val others = availableTabs(env.answers).filter { it !in chosen && (!it.isSection || board.sectionOn(it, env.answers)) }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        chosen.forEachIndexed { i, t ->
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(c.chip).padding(start = 14.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(t.icon, null, tint = c.accent, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(12.dp))
                Text(t.label, style = MaterialTheme.typography.titleSmall, color = c.text, modifier = Modifier.weight(1f), maxLines = 1)
                IconButton({ board.saveTabs(chosen.toMutableList().apply { add(i - 1, removeAt(i)) }) }, enabled = i > 0) {
                    Icon(Icons.Outlined.ArrowUpward, "Move ${t.label} earlier", tint = if (i > 0) c.text else c.subtext.copy(alpha = 0.3f), modifier = Modifier.size(20.dp))
                }
                IconButton({ board.saveTabs(chosen.toMutableList().apply { add(i + 1, removeAt(i)) }) }, enabled = i < chosen.lastIndex) {
                    Icon(Icons.Outlined.ArrowDownward, "Move ${t.label} later", tint = if (i < chosen.lastIndex) c.text else c.subtext.copy(alpha = 0.3f), modifier = Modifier.size(20.dp))
                }
                if (t.removable) {
                    IconButton({ board.saveTabs(chosen - t) }) { Icon(Icons.Outlined.Close, "Remove ${t.label}", tint = c.subtext, modifier = Modifier.size(20.dp)) }
                } else {
                    // Today and You stay; a lock in the same spot keeps the rows lined up.
                    Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) { Icon(Icons.Outlined.Lock, "${t.label} always stays", tint = c.subtext.copy(alpha = 0.5f), modifier = Modifier.size(16.dp)) }
                }
            }
        }
        if (chosen.size >= MAX_TABS) {
            Spacer(Modifier.height(4.dp))
            Text("The bar holds $MAX_TABS. Everything else is in Life, and touching and holding Life jumps straight to any part.", style = MaterialTheme.typography.bodySmall, color = c.subtext)
        } else if (others.isNotEmpty()) {
            Spacer(Modifier.height(4.dp))
            // New tabs go just before You, so You stays at the end.
            Pills(others.map { "+ " + it.label }, { false }) { l -> others.firstOrNull { "+ " + it.label == l }?.let { pinTab(board, env.answers, it, true) } }
        }
    }
}

@Composable
private fun Setting(title: String, hint: String? = null) {
    Spacer(Modifier.height(14.dp))
    Text(title, style = MaterialTheme.typography.titleSmall, color = Stratas.colors.text)
    if (hint != null) Text(hint, style = MaterialTheme.typography.bodySmall, color = Stratas.colors.subtext)
    Spacer(Modifier.height(10.dp))
}

/**
 * Round color choices in one row. Every row has room for seven, so rows line up,
 * and the circles shrink a little on narrow screens instead of wrapping or squashing.
 */
@Composable
private fun SwatchRow(brushes: List<Brush>, selected: Int, onPick: (Int) -> Unit) {
    val c = Stratas.colors
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        repeat(7) { i ->
            Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                val brush = brushes.getOrNull(i) ?: return@Box
                val on = i == selected
                Box(
                    Modifier
                        .widthIn(max = 40.dp)
                        .fillMaxWidth()
                        .aspectRatio(1f)
                        .clip(CircleShape)
                        .background(brush)
                        .border(if (on) 3.dp else 1.dp, if (on) c.text else c.line, CircleShape)
                        .clickable { onPick(i) },
                    contentAlignment = Alignment.Center,
                ) { if (on) Icon(Icons.Outlined.Check, null, tint = Color.White, modifier = Modifier.size(16.dp)) }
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
