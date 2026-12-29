package com.l1tjais.stratas.widget

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.Shader
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb
import androidx.core.graphics.createBitmap
import com.l1tjais.stratas.ui.SkyPhase
import kotlin.math.min

/**
 * The widget's sky: the same sunrise scene as the top of the app, drawn as a picture.
 * Below the front hill the picture is see-through, so the widget's own ground color
 * (Dusk or Daybreak, following dark mode) shows there.
 */
object SkyArt {
    private val Stars = listOf(0.58f to 0.10f, 0.66f to 0.30f, 0.74f to 0.06f, 0.82f to 0.22f, 0.90f to 0.08f, 0.95f to 0.34f, 0.62f to 0.52f)

    /**
     * [groundPx] is the height of the strip at the bottom; 0 draws only sky with a low hill.
     */
    fun draw(phase: SkyPhase, w: Int, h: Int, groundPx: Int, px: Float, radius: Float = 0f): Bitmap {
        val bmp = createBitmap(w.coerceAtLeast(1), h.coerceAtLeast(1))
        val c = Canvas(bmp)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        val wf = w.toFloat()
        val hf = h.toFloat()
        val skyH = (hf - groundPx).coerceAtLeast(hf * 0.4f)
        // Rounded corners, the same as the widget's own.
        if (radius > 0f) c.clipPath(Path().apply { addRoundRect(0f, 0f, wf, hf, radius, radius, Path.Direction.CW) })

        p.shader = LinearGradient(
            0f, 0f, 0f, skyH,
            intArrayOf(phase.top.toArgb(), phase.middle.toArgb(), phase.bottom.toArgb()),
            floatArrayOf(0f, 0.55f, 1f), Shader.TileMode.CLAMP,
        )
        c.drawRect(0f, 0f, wf, hf, p)
        p.shader = null

        val night = phase == SkyPhase.Night
        if (night) {
            p.color = 0xB3EDE3CF.toInt()
            Stars.forEach { (x, y) -> c.drawCircle(x * wf, y * skyH, 1.5f * px, p) }
        }

        // The back hill, like in the logo.
        val hillTop = if (groundPx > 0) skyH - 26f * px else hf * 0.80f

        // A rising sun on the right, half behind the hill, clear of the words on the left.
        // At midday it sits higher; at night a small moon hangs in the corner.
        val r = (min(wf, skyH * 2.2f) * phase.sunSize).coerceAtMost(min(skyH * 0.17f, 40f * px)).coerceAtLeast(9f * px)
        val sunX = wf - r * 1.6f - 14f * px
        val sunY = when (phase) {
            SkyPhase.Night -> hillTop - r * 2.4f
            SkyPhase.Midday -> hillTop - r * 1.5f
            else -> hillTop - r * 0.35f
        }
        p.color = phase.sun.toArgb()
        c.drawCircle(sunX, sunY, r, p)
        if (night) {
            // A second circle in the sky's own color there makes a crescent moon.
            val by = sunY - r * 0.25f
            p.color = skyAt(phase, by / skyH)
            c.drawCircle(sunX + r * 0.45f, by, r * 0.85f, p)
        }

        p.color = phase.backHill.toArgb()
        p.alpha = if (groundPx > 0) 255 else 150
        c.drawPath(
            Path().apply {
                moveTo(0f, hillTop + 4f * px)
                cubicTo(wf * 0.18f, hillTop - 10f * px, wf * 0.34f, hillTop - 12f * px, wf * 0.52f, hillTop)
                cubicTo(wf * 0.70f, hillTop + 10f * px, wf * 0.86f, hillTop + 8f * px, wf, hillTop - 4f * px)
                lineTo(wf, hf); lineTo(0f, hf); close()
            },
            p,
        )
        p.alpha = 255

        // The front hill is cut out, so the ground color shows through it.
        if (groundPx > 0) {
            val y = skyH - 2f * px
            p.xfermode = PorterDuffXfermode(PorterDuff.Mode.CLEAR)
            c.drawPath(
                Path().apply {
                    moveTo(0f, y)
                    cubicTo(wf * 0.20f, y - 12f * px, wf * 0.38f, y - 10f * px, wf * 0.56f, y)
                    cubicTo(wf * 0.74f, y + 8f * px, wf * 0.86f, y + 6f * px, wf, y - 4f * px)
                    lineTo(wf, hf); lineTo(0f, hf); close()
                },
                p,
            )
            p.xfermode = null
        }
        return bmp
    }

    /** The sky's color at [f] of the way down (same stops as the gradient). */
    private fun skyAt(phase: SkyPhase, f: Float): Int {
        val t = f.coerceIn(0f, 1f)
        return if (t < 0.55f) lerp(phase.top, phase.middle, t / 0.55f).toArgb()
        else lerp(phase.middle, phase.bottom, (t - 0.55f) / 0.45f).toArgb()
    }
}
