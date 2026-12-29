package com.l1tjais.stratas.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.lerp
import kotlin.math.min

/**
 * One sunrise from night to full morning, drawn for any point [t] from 0 (night) to 1 (day).
 * The intro plays it from night to dawn, and setup carries on from dawn to day, a bit more each chapter.
 */
object Sunrise {
    private class Stop(val at: Float, val top: Color, val middle: Color, val bottom: Color, val sun: Color, val hill: Color, val sunY: Float)

    private val stops = listOf(
        Stop(0f, Color(0xFF2F2B44), Color(0xFF433C5A), Color(0xFF5A5070), Color(0xFFE58E5E), Color(0xFF4A4262), 1.02f),
        Stop(0.45f, Color(0xFF6E5F86), Color(0xFFC98C8C), Color(0xFFF2C6A0), Color(0xFFF6D58E), Color(0xFFB7808A), 0.66f),
        Stop(1f, Color(0xFF9DB8D4), Color(0xFFD3DEE4), Color(0xFFF4E9DA), Color(0xFFF8DC96), Color(0xFFE2B8A2), 0.34f),
    )

    private val stars = listOf(
        0.12f to 0.14f, 0.30f to 0.26f, 0.46f to 0.10f, 0.70f to 0.08f, 0.88f to 0.20f, 0.95f to 0.42f,
        0.60f to 0.30f, 0.20f to 0.40f, 0.80f to 0.36f, 0.06f to 0.30f, 0.38f to 0.44f, 0.54f to 0.18f,
    )

    /** True when the sky is pale enough that text over it should be dark. */
    fun isBright(t: Float) = t > 0.78f

    fun textOn(t: Float) = if (isBright(t)) Color(0xFF33292B) else Color(0xFFFFF7F0)
    fun softTextOn(t: Float) = if (isBright(t)) Color(0xFF5C4A45) else Color(0xFFF3E4DC)

    /**
     * Draws the scene. [horizon] is where the hills start, as a share of the height.
     * [lift] (0 to 1) slides the hills up into place, for the intro.
     */
    fun DrawScope.drawSunrise(t: Float, ground: Color, horizon: Float = 0.66f, lift: Float = 1f, starTwinkle: Float = 0f, sunX: Float = 0.62f) {
        val tt = t.coerceIn(0f, 1f)
        val i = if (tt <= stops[1].at) 0 else 1
        val a = stops[i]
        val b = stops[i + 1]
        val f = ((tt - a.at) / (b.at - a.at)).coerceIn(0f, 1f)
        val top = lerp(a.top, b.top, f)
        val middle = lerp(a.middle, b.middle, f)
        val bottom = lerp(a.bottom, b.bottom, f)
        val sun = lerp(a.sun, b.sun, f)
        val hill = lerp(a.hill, b.hill, f)
        val sunY = a.sunY + (b.sunY - a.sunY) * f

        val w = size.width
        val h = size.height
        drawRect(Brush.verticalGradient(listOf(top, middle, bottom)))

        val starAlpha = (1f - tt / 0.38f).coerceIn(0f, 1f)
        if (starAlpha > 0f) {
            stars.forEachIndexed { n, (x, y) ->
                val flicker = 0.75f + 0.25f * kotlin.math.sin(starTwinkle * 6.28f + n)
                drawCircle(Color(0xFFEDE3CF).copy(alpha = 0.8f * starAlpha * flicker), radius = 1.5f * density, center = Offset(x * w, y * h * horizon * 1.4f))
            }
        }

        val r = min(w, h) * 0.16f
        val drop = (1f - lift) * h * 0.25f
        // The sun hides behind the hills while they settle.
        drawCircle(sun, r, Offset(w * sunX, h * horizon * (sunY / 0.66f) + drop))

        // Wave height follows the width, so the hills look the same on a short header and a full screen.
        val k = min(h, w * 0.6f)
        val y1 = h * horizon + drop
        drawPath(
            Path().apply {
                moveTo(0f, y1)
                cubicTo(w * 0.18f, y1 - k * 0.08f, w * 0.34f, y1 - k * 0.08f, w * 0.52f, y1 - k * 0.015f)
                cubicTo(w * 0.70f, y1 + k * 0.05f, w * 0.86f, y1 + k * 0.035f, w, y1 - k * 0.035f)
                lineTo(w, h); lineTo(0f, h); close()
            },
            hill,
        )
        val y2 = h * (horizon + (1f - horizon) * 0.42f) + drop * 1.6f
        drawPath(
            Path().apply {
                moveTo(0f, y2)
                cubicTo(w * 0.20f, y2 - k * 0.06f, w * 0.38f, y2 - k * 0.045f, w * 0.56f, y2)
                cubicTo(w * 0.74f, y2 + k * 0.045f, w * 0.84f, y2 + k * 0.03f, w, y2 - k * 0.025f)
                lineTo(w, h); lineTo(0f, h); close()
            },
            ground,
        )
    }
}
