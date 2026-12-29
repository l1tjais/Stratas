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
/** What has grown in the sky from things you really did. */
data class SkyLife(val trees: Int = 0, val flowers: Int = 0, val birds: Int = 0)

private val TreeSpots = listOf(0.30f, 0.20f, 0.38f, 0.12f, 0.45f, 0.05f, 0.88f, 0.94f, 0.82f)
/** Where flowers grow (x across the hill, and how tall), in the order they appear. */
private val FlowerSpots = listOf(
    0.30f to 0.6f, 0.36f to 0.1f, 0.24f to 0.9f, 0.42f to 0.4f, 0.18f to 0.2f, 0.48f to 0.8f,
    0.12f to 0.5f, 0.54f to 0.0f, 0.06f to 0.7f, 0.60f to 0.5f, 0.27f to 0.0f, 0.39f to 1.0f,
    0.66f to 0.3f, 0.21f to 0.4f, 0.45f to 0.1f, 0.72f to 0.7f, 0.15f to 0.9f, 0.51f to 0.3f,
)
private val FlowerColors = listOf(Color(0xFFF2C46B), Color(0xFFE48FA8), Color(0xFFF6EEE6), Color(0xFFA996D6), Color(0xFFEFA57E))
private val BirdSpots = listOf(Triple(0.46f, 0.34f, 1f), Triple(0.52f, 0.29f, 0.8f), Triple(0.56f, 0.36f, 0.7f))

@Composable
fun SkyScene(phase: SkyPhase, groundColor: Color, modifier: Modifier = Modifier, life: SkyLife = SkyLife()) {
    // New trees, flowers and birds grow in gently.
    val trees by animateFloatAsState(life.trees.toFloat(), tween(1400), label = "trees")
    val flowers by animateFloatAsState(life.flowers.toFloat(), tween(1400), label = "flowers")
    val birds by animateFloatAsState(life.birds.toFloat(), tween(1400), label = "birds")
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
        // Birds fly in front of the sky, behind the hills.
        val birdInk = if (phase.isBright) Color(0xFF5C4A45).copy(alpha = 0.55f) else Color(0xFFF3E4DC).copy(alpha = 0.65f)
        BirdSpots.forEachIndexed { i, (bx, by, s) ->
            val a = (birds - i).coerceIn(0f, 1f)
            if (a > 0f) {
                val cx = w * bx
                val cy = h * by
                val span = 7f * density * s
                val wing = Path().apply {
                    moveTo(cx - span, cy - span * 0.35f)
                    quadraticTo(cx - span * 0.45f, cy - span * 0.6f, cx, cy)
                    quadraticTo(cx + span * 0.45f, cy - span * 0.6f, cx + span, cy - span * 0.35f)
                }
                drawPath(wing, birdInk.copy(alpha = birdInk.alpha * a), style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.6f * density, cap = androidx.compose.ui.graphics.StrokeCap.Round))
            }
        }
        drawPath(
            Path().apply {
                moveTo(0f, y1)
                cubicTo(w * 0.18f, y1 - h * 0.10f, w * 0.34f, y1 - h * 0.10f, w * 0.52f, y1 - h * 0.02f)
                cubicTo(w * 0.70f, y1 + h * 0.06f, w * 0.86f, y1 + h * 0.04f, w, y1 - h * 0.04f)
                lineTo(w, h); lineTo(0f, h); close()
            },
            back,
        )
        // Trees stand on the back hill, one per good day in a row; flowers dot its top, one per thing done today.
        val treeColor = lerp(back, Color(0xFF2A2433), 0.28f)
        TreeSpots.forEachIndexed { i, x ->
            val g = (trees - i).coerceIn(0f, 1f)
            if (g > 0f) {
                val baseY = backHillY(x, y1, h) + 3f * density
                val th = h * 0.075f * g * (if (i % 3 == 1) 0.85f else 1f)
                val cx = w * x
                drawRect(treeColor, Offset(cx - 1.2f * density, baseY - th * 0.45f), androidx.compose.ui.geometry.Size(2.4f * density, th * 0.45f))
                drawCircle(treeColor, th * 0.36f, Offset(cx, baseY - th * 0.62f))
                drawCircle(treeColor, th * 0.28f, Offset(cx, baseY - th * 0.92f))
            }
        }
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
        // Flowers grow on the face of the back hill, in front of the trees, where the cards never cover them:
        // one for each thing done today (each habit is its own flower).
        val stem = lerp(back, Color(0xFF5E7A5A), 0.55f)
        FlowerSpots.forEachIndexed { i, (x, lift) ->
            val g = (flowers - i).coerceIn(0f, 1f)
            if (g > 0f) {
                val baseY = backHillY(x, y1, h) + (10f + lift * 6f) * density
                val cx = w * x
                val tall = (7f + (1f - lift) * 4f) * density * g
                val head = Offset(cx, baseY - tall)
                drawLine(stem, Offset(cx, baseY), head, strokeWidth = 1.6f * density, cap = androidx.compose.ui.graphics.StrokeCap.Round)
                val petal = 2.7f * density * g
                val color = FlowerColors[i % FlowerColors.size]
                for (k in 0 until 5) {
                    val ang = Math.toRadians(k * 72.0 - 90.0)
                    drawCircle(color, petal, Offset(head.x + (petal * 1.05f * kotlin.math.cos(ang)).toFloat(), head.y + (petal * 1.05f * kotlin.math.sin(ang)).toFloat()))
                }
                drawCircle(Color(0xFFE09A4E), petal * 0.78f, head)
            }
        }
    }
}

/** The height of the back hill's top edge at [x] (0 to 1 across), following the same curves it's drawn with. */
private fun backHillY(x: Float, y1: Float, h: Float): Float = hillY(
    x,
    listOf(0f, 0.18f, 0.34f, 0.52f), listOf(y1, y1 - h * 0.10f, y1 - h * 0.10f, y1 - h * 0.02f),
    listOf(0.52f, 0.70f, 0.86f, 1f), listOf(y1 - h * 0.02f, y1 + h * 0.06f, y1 + h * 0.04f, y1 - h * 0.04f),
)

/** The height of a two-curve hill at [x] (0..1 across). */
private fun hillY(x: Float, x1: List<Float>, y1s: List<Float>, x2: List<Float>, y2s: List<Float>): Float {
    fun cubic(t: Float, p0: Float, p1: Float, p2: Float, p3: Float): Float {
        val u = 1 - t
        return u * u * u * p0 + 3 * u * u * t * p1 + 3 * u * t * t * p2 + t * t * t * p3
    }
    val first = x <= x1[3]
    val xs = if (first) x1 else x2
    val ys = if (first) y1s else y2s
    var lo = 0f
    var hi = 1f
    repeat(20) {
        val mid = (lo + hi) / 2
        if (cubic(mid, xs[0], xs[1], xs[2], xs[3]) < x) lo = mid else hi = mid
    }
    return cubic((lo + hi) / 2, ys[0], ys[1], ys[2], ys[3])
}
