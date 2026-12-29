package com.l1tjais.stratas.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import kotlinx.coroutines.delay
import java.time.LocalTime
import kotlin.math.min

/** The part of the day the sky shows. It changes on its own as the day goes. */
enum class SkyPhase(
    val top: Color,
    val middle: Color,
    val bottom: Color,
    val sun: Color,
    /** Where the sun sits, from the top (0) to the bottom (1) of the sky. */
    val sunY: Float,
    val sunSize: Float,
    val backHill: Color,
    /** True when the sky is pale, so text over it should be dark. */
    val isBright: Boolean,
) {
    EarlyMorning(Color(0xFF6E5F86), Color(0xFFC98C8C), Color(0xFFF2C6A0), Color(0xFFF6D58E), 0.74f, 0.20f, Color(0xFFB7808A), false),
    Midday(Color(0xFF9DB8D4), Color(0xFFD3DEE4), Color(0xFFF4E9DA), Color(0xFFF8DC96), 0.42f, 0.13f, Color(0xFFE2B8A2), true),
    Evening(Color(0xFF5E5277), Color(0xFFB9727E), Color(0xFFEBA77F), Color(0xFFF2B36A), 0.66f, 0.18f, Color(0xFF9C6A7E), false),
    Night(Color(0xFF2F2B44), Color(0xFF433C5A), Color(0xFF5A5070), Color(0xFFEDE3CF), 0.40f, 0.10f, Color(0xFF4A4262), false);

    companion object {
        fun at(time: LocalTime): SkyPhase = when (time.hour) {
            in 5..9 -> EarlyMorning
            in 10..16 -> Midday
            in 17..20 -> Evening
            else -> Night
        }
    }
}

/** The current sky phase, checked again every minute. */
@Composable
fun rememberSkyPhase(): SkyPhase {
    var phase by remember { mutableStateOf(SkyPhase.at(LocalTime.now())) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(60_000)
            phase = SkyPhase.at(LocalTime.now())
        }
    }
    return phase
}

private val Stars = listOf(0.12f to 0.44f, 0.30f to 0.36f, 0.46f to 0.30f, 0.70f to 0.10f, 0.90f to 0.16f, 0.95f to 0.42f, 0.60f to 0.40f)

/**
 * A sunrise scene: sky, sun (or moon and stars at night) and two soft hills, like the Stratas logo.
 * The front hill takes [groundColor] so the scene melts into the screen below it.
 * When it first appears, the sun rises gently into place.
 */
@Composable
fun SkyScene(phase: SkyPhase, groundColor: Color, modifier: Modifier = Modifier) {
    val spec = tween<Color>(1200)
    val top by animateColorAsState(phase.top, spec, label = "top")
    val middle by animateColorAsState(phase.middle, spec, label = "middle")
    val bottom by animateColorAsState(phase.bottom, spec, label = "bottom")
    val sun by animateColorAsState(phase.sun, spec, label = "sun")
    val back by animateColorAsState(phase.backHill, spec, label = "hill")
    val ground by animateColorAsState(groundColor, spec, label = "ground")
    val sunY by animateFloatAsState(phase.sunY, tween(1200), label = "sunY")
    val sunSize by animateFloatAsState(phase.sunSize, tween(1200), label = "sunSize")
    val night by animateFloatAsState(if (phase == SkyPhase.Night) 1f else 0f, tween(1200), label = "night")

    val rise = remember { Animatable(0.22f) }
    LaunchedEffect(Unit) { rise.animateTo(0f, tween(1600)) }

    Canvas(modifier.clipToBounds()) {
        val w = size.width
        val h = size.height
        drawRect(Brush.verticalGradient(listOf(top, middle, bottom)))

        if (night > 0f) {
            Stars.forEach { (x, y) ->
                drawCircle(Color(0xFFEDE3CF).copy(alpha = 0.7f * night), radius = 1.6f * density, center = Offset(x * w, y * h))
            }
        }
        val r = min(w, h * 2.2f) * sunSize
        // A high sun sits further right, clear of the greeting.
        val sunX = if (sunY < 0.5f) 0.78f else 0.62f
        val c = Offset(w * sunX, h * (sunY + rise.value))
        drawCircle(sun, r, c)
        if (night > 0f) {
            // A second circle in the sky's color turns the sun into a crescent moon.
            val bite = Offset(c.x + r * 0.45f, c.y - r * 0.25f)
            val skyThere = lerp(top, middle, (bite.y / (h / 2f)).coerceIn(0f, 1f))
            drawCircle(skyThere.copy(alpha = night), r * 0.85f, bite)
        }

        val y1 = h * 0.66f
        drawPath(
            Path().apply {
                moveTo(0f, y1)
                cubicTo(w * 0.18f, y1 - h * 0.10f, w * 0.34f, y1 - h * 0.10f, w * 0.52f, y1 - h * 0.02f)
                cubicTo(w * 0.70f, y1 + h * 0.06f, w * 0.86f, y1 + h * 0.04f, w, y1 - h * 0.04f)
                lineTo(w, h); lineTo(0f, h); close()
            },
            back,
        )
        val y2 = h * 0.80f
        drawPath(
            Path().apply {
                moveTo(0f, y2)
                cubicTo(w * 0.20f, y2 - h * 0.08f, w * 0.38f, y2 - h * 0.06f, w * 0.56f, y2)
                cubicTo(w * 0.74f, y2 + h * 0.06f, w * 0.84f, y2 + h * 0.04f, w, y2 - h * 0.03f)
                lineTo(w, h); lineTo(0f, h); close()
            },
            ground,
        )
    }
}
