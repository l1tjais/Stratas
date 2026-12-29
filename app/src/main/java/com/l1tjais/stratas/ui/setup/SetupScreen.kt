package com.l1tjais.stratas.ui.setup

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.l1tjais.stratas.data.Answers
import com.l1tjais.stratas.data.Q
import com.l1tjais.stratas.learn.AppJournal
import com.l1tjais.stratas.ui.AccentButton
import com.l1tjais.stratas.ui.SoftButton
import com.l1tjais.stratas.ui.Stratas
import com.l1tjais.stratas.ui.Sunrise
import com.l1tjais.stratas.ui.Sunrise.drawSunrise

/**
 * Setup, one chapter at a time. Answers save as you go, so you can leave and come back to the
 * same chapter. The sky at the top keeps rising with every chapter, picking up where the intro left off.
 */
@Composable
fun SetupScreen(answers: Answers, onFinish: () -> Unit, onClose: (() -> Unit)?) {
    val c = Stratas.colors
    val list = chapters(answers)
    var index by remember {
        mutableIntStateOf(list.indexOfFirst { it.id == answers[Q.SETUP_CHAPTER] }.coerceAtLeast(0))
    }
    val chapter = list[index.coerceIn(0, list.lastIndex)]
    LaunchedEffect(chapter.id) {
        answers[Q.SETUP_CHAPTER] = chapter.id
        AppJournal.onScreen("Setup: ${chapter.title}")
    }
    var forward by remember { mutableIntStateOf(1) }
    fun go(to: Int) {
        forward = if (to > index) 1 else -1
        index = to.coerceIn(0, list.lastIndex)
    }
    val last = index == list.lastIndex
    // Back goes to the chapter before. From the first one, when changing answers later, it closes setup.
    BackHandler(enabled = index > 0 || onClose != null) { if (index > 0) go(index - 1) else onClose?.invoke() }

    val progress by animateFloatAsState(index / list.lastIndex.toFloat(), tween(900), label = "sky")
    val t = 0.45f + 0.55f * progress
    val topInset = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()

    Column(Modifier.fillMaxSize().background(c.background).imePadding()) {
        Box {
            Canvas(Modifier.fillMaxWidth().height(190.dp + topInset)) { drawSunrise(t, c.background, horizon = 0.7f, sunX = 0.84f) }
            Column(Modifier.padding(top = topInset).padding(horizontal = 20.dp, vertical = 12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        if (last) "DONE" else "${index + 1} OF ${list.size - 1}",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = Sunrise.softTextOn(t),
                        modifier = Modifier.weight(1f),
                    )
                    if (onClose != null) {
                        IconButton(onClose) { Icon(Icons.Outlined.Close, "Close", tint = Sunrise.textOn(t)) }
                    } else {
                        Spacer(Modifier.height(48.dp))
                    }
                }
                ProgressDots(index, list.size - 1, Sunrise.textOn(t))
                Spacer(Modifier.height(14.dp))
                AnimatedContent(chapter.title, transitionSpec = { fadeIn(tween(300)) togetherWith fadeOut(tween(200)) }, label = "title") {
                    Text(it, style = MaterialTheme.typography.headlineMedium, color = Sunrise.textOn(t))
                }
            }
        }

        AnimatedContent(
            targetState = chapter,
            transitionSpec = {
                (slideInHorizontally(tween(320)) { it / 4 * forward } + fadeIn(tween(320))) togetherWith
                    (slideOutHorizontally(tween(240)) { -it / 4 * forward } + fadeOut(tween(200)))
            },
            contentKey = { it.id },
            modifier = Modifier.weight(1f),
            label = "chapter",
        ) { ch ->
            Column(
                Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 18.dp)
                    .padding(bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (ch.intro.isNotEmpty()) {
                    Text(ch.intro, style = MaterialTheme.typography.bodyLarge, color = c.subtext, modifier = Modifier.padding(horizontal = 4.dp))
                }
                ch.content(answers)
            }
        }

        Row(
            Modifier
                .fillMaxWidth()
                .background(c.background)
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(horizontal = 18.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (index > 0) SoftButton("Back", { go(index - 1) })
            Spacer(Modifier.weight(1f))
            if (!last && chapter.id != "look") TextButton({ go(index + 1) }) { Text("Skip", color = c.subtext, style = MaterialTheme.typography.labelLarge) }
            AccentButton(if (last) "Open Stratas" else "Next", {
                if (last) {
                    answers[Q.SETUP_DONE] = "yes"
                    answers[Q.SETUP_CHAPTER] = null
                    onFinish()
                } else go(index + 1)
            })
        }
    }
}

@Composable
private fun ProgressDots(index: Int, count: Int, color: androidx.compose.ui.graphics.Color) {
    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        repeat(count) { i ->
            val on = i <= index
            Box(
                Modifier
                    .weight(1f)
                    .height(4.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(color.copy(alpha = if (on) 0.9f else 0.28f)),
            )
        }
    }
}
