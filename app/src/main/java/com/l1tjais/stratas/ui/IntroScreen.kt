package com.l1tjais.stratas.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.l1tjais.stratas.ui.Sunrise.drawSunrise
import kotlinx.coroutines.launch

private val Gentle = CubicBezierEasing(0.33f, 0f, 0.2f, 1f)

/**
 * The first thing you see: night turns to dawn, the hills settle, the sun comes up to the horizon
 * (the Stratas logo, life size) and the name writes itself in. Tap anywhere to skip ahead.
 */
@Composable
fun IntroScreen(onBegin: () -> Unit, welcomeBack: String? = null) {
    // On everyday opens there's no button: the sunrise plays a little quicker, then Stratas opens by itself.
    val auto = welcomeBack != null
    val pace = if (auto) 0.7f else 1f
    fun ms(v: Int) = (v * pace).toInt()
    val c = Stratas.colors
    val sky = remember { Animatable(0f) }
    val hills = remember { Animatable(0f) }
    val words = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val twinkle by rememberInfiniteTransition(label = "stars").animateFloat(
        0f, 1f, infiniteRepeatable(tween(3000, easing = LinearEasing), RepeatMode.Restart), label = "twinkle",
    )

    LaunchedEffect(Unit) {
        launch { hills.animateTo(1f, tween(ms(1400), easing = Gentle)) }
        launch { sky.animateTo(0.45f, tween(ms(3200), delayMillis = ms(300), easing = Gentle)) }
        words.animateTo(1f, tween(ms(2400), delayMillis = ms(1900), easing = LinearEasing))
        if (auto) {
            kotlinx.coroutines.delay(500)
            onBegin()
        }
    }

    fun skip() {
        if (auto) { onBegin(); return }
        scope.launch {
            launch { sky.snapTo(0.45f) }
            launch { hills.snapTo(1f) }
            launch { words.snapTo(1f) }
        }
    }

    BoxWithConstraints(
        Modifier
            .fillMaxSize()
            .clickable(remember { MutableInteractionSource() }, indication = null) { skip() },
    ) {
        val t = sky.value
        Canvas(Modifier.fillMaxSize()) { drawSunrise(t, c.background, horizon = 0.6f, lift = hills.value, starTwinkle = twinkle) }

        val onSky = Sunrise.textOn(t)
        val name = "Stratas"
        Column(
            Modifier
                .fillMaxWidth()
                .padding(top = maxHeight * 0.22f),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row {
                name.forEachIndexed { i, ch ->
                    // Each letter rises in a little after the one before it.
                    val p = ((words.value * 1.6f) - i * 0.08f).coerceIn(0f, 1f)
                    Text(
                        ch.toString(),
                        style = MaterialTheme.typography.displaySmall.copy(fontSize = 52.sp, fontWeight = FontWeight.ExtraBold),
                        color = onSky,
                        modifier = Modifier.graphicsLayer {
                            alpha = p
                            translationY = (1f - p) * 18.dp.toPx()
                        },
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            val tag = ((words.value - 0.55f) / 0.3f).coerceIn(0f, 1f)
            Text(
                welcomeBack ?: "Your whole life, in one calm place.",
                style = MaterialTheme.typography.bodyLarge,
                color = Sunrise.softTextOn(t),
                textAlign = TextAlign.Center,
                modifier = Modifier.alpha(tag).offset(y = ((1f - tag) * 8).dp),
            )
        }

        val ready = ((words.value - 0.8f) / 0.2f).coerceIn(0f, 1f)
        if (!auto) Column(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(horizontal = 24.dp, vertical = 28.dp)
                .alpha(ready)
                .offset(y = ((1f - ready) * 12).dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                "Let's get to know you. It takes a few minutes, everything stays on this phone, and you can skip anything.",
                style = MaterialTheme.typography.bodyMedium,
                color = c.subtext,
                textAlign = TextAlign.Center,
            )
            Box(Modifier.fillMaxWidth()) {
                AccentButton("Let's begin", { if (ready > 0.5f) onBegin() else skip() }, Modifier.fillMaxWidth().height(54.dp))
            }
        }
    }
}
