package com.l1tjais.stratas.ui.home

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.l1tjais.stratas.ui.Stratas

/** A soft ring that fills up, with something in the middle. Matte, rounded ends, no glow. */
@Composable
fun Ring(fraction: Float, color: Color, size: Dp, stroke: Dp = 8.dp, track: Color = Stratas.colors.chip, modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit = {}) {
    val f by animateFloatAsState(fraction.coerceIn(0f, 1f), tween(900), label = "ring")
    Box(modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(size)) {
            val w = stroke.toPx()
            val inset = w / 2
            val arc = Size(this.size.width - w, this.size.height - w)
            drawArc(track, -90f, 360f, false, Offset(inset, inset), arc, style = Stroke(w))
            if (f > 0f) drawArc(color, -90f, 360f * f, false, Offset(inset, inset), arc, style = Stroke(w, cap = StrokeCap.Round))
        }
        content()
    }
}

/** Little bars, one per value, the last one highlighted. Empty values show as a short stub. */
@Composable
fun MiniBars(values: List<Float>, color: Color, modifier: Modifier = Modifier, height: Dp = 36.dp, highlightLast: Boolean = true, limit: Float? = null) {
    val c = Stratas.colors
    val max = (values.maxOrNull() ?: 0f).coerceAtLeast(limit ?: 0f).coerceAtLeast(0.0001f)
    Canvas(modifier.fillMaxWidth().height(height)) {
        val n = values.size.coerceAtLeast(1)
        val gap = 4.dp.toPx()
        val bw = (size.width - gap * (n - 1)) / n
        values.forEachIndexed { i, v ->
            val h = (v / max * size.height).coerceAtLeast(3.dp.toPx())
            val last = highlightLast && i == values.lastIndex
            drawRoundRect(
                if (last) color else color.copy(alpha = if (v > 0f) 0.45f else 0.18f),
                Offset(i * (bw + gap), size.height - h), Size(bw, h), CornerRadius(bw / 2.5f),
            )
        }
        if (limit != null) {
            val y = size.height - limit / max * size.height
            drawLine(c.subtext.copy(alpha = 0.5f), Offset(0f, y), Offset(size.width, y), 1.dp.toPx(), pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(6f, 6f)))
        }
    }
}

/** A small smooth line through values, with a dot on the newest. */
@Composable
fun Sparkline(values: List<Float>, color: Color, modifier: Modifier = Modifier, height: Dp = 34.dp, target: Float? = null) {
    if (values.size < 2) return
    val c = Stratas.colors
    Canvas(modifier.fillMaxWidth().height(height)) {
        val all = values + listOfNotNull(target)
        val lo = all.min()
        val hi = all.max().let { if (it - lo < 0.001f) lo + 1f else it }
        fun pt(i: Int, v: Float) = Offset(i * size.width / (values.size - 1), size.height - (v - lo) / (hi - lo) * (size.height - 8.dp.toPx()) - 4.dp.toPx())
        if (target != null) {
            val y = pt(0, target).y
            drawLine(c.subtext.copy(alpha = 0.5f), Offset(0f, y), Offset(size.width, y), 1.dp.toPx(), pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(6f, 6f)))
        }
        val path = Path()
        values.forEachIndexed { i, v -> val p = pt(i, v); if (i == 0) path.moveTo(p.x, p.y) else path.lineTo(p.x, p.y) }
        drawPath(path, color, style = Stroke(2.5f.dp.toPx(), cap = StrokeCap.Round, join = androidx.compose.ui.graphics.StrokeJoin.Round))
        drawCircle(color, 4.dp.toPx(), pt(values.lastIndex, values.last()))
    }
}
