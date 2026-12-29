package com.earworm.app.ui

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.lerp
import kotlin.math.PI
import kotlin.math.sin

enum class Mood { CALM, LISTENING, HAPPY, SAD }

/** The earworm, from the ground up. Purely decorative, so it is invisible to screen readers. */
@Composable
fun Worm(color: Color, mood: Mood, modifier: Modifier = Modifier) {
    val time = rememberInfiniteTransition(label = "worm")
    val sway by time.animateFloat(
        0f, 1f,
        infiniteRepeatable(tween(if (mood == Mood.CALM) 3200 else 1100, easing = LinearEasing), RepeatMode.Restart),
        label = "sway",
    )
    val blink by time.animateFloat(
        0f, 0f,
        infiniteRepeatable(keyframes { durationMillis = 4200; 0f at 3950; 1f at 4040; 0f at 4140 }),
        label = "blink",
    )
    val headphones = palette.headphones
    Canvas(modifier) {
        val unit = size.minDimension / 100f
        val origin = Offset((size.width - 100 * unit) / 2, (size.height - 100 * unit) / 2)
        fun at(x: Float, y: Float) = origin + Offset(x * unit, y * unit)

        val swing = sin(sway * 2 * PI).toFloat()
        val lift = when (mood) {
            Mood.HAPPY -> -6f * kotlin.math.abs(swing)
            Mood.SAD -> 7f
            else -> 1.5f * swing
        }
        val lean = when (mood) {
            Mood.LISTENING -> 5f * swing
            Mood.SAD -> -3f
            else -> 1.2f * swing
        }
        val head = at(56f + lean, 36f + lift)
        val body = Path().apply {
            val tail = at(12f, 91f)
            moveTo(tail.x, tail.y)
            val a = at(30f, 72f); val b = at(38f, 70f); val c = at(46f, 86f)
            cubicTo(a.x, a.y, b.x, b.y, c.x, c.y)
            val d = at(54f, 100f); val e = at(66f + lean * 0.4f, 74f); val f = head
            cubicTo(d.x, d.y, e.x, e.y, f.x, f.y)
        }
        wormBody(body, color, width = 25f * unit)
        rotate(lean * 1.2f, head) { wormHead(head, 21f * unit, color, mood, headphones, blink) }
    }
}

/** A banded body along [path]. Shared by the mascot and the learning path. */
fun DrawScope.wormBody(path: Path, color: Color, width: Float) {
    val dark = color.shaded(0.2f)
    drawPath(path, dark, style = Stroke(width, cap = StrokeCap.Round))
    drawPath(path, color, style = Stroke(width * 0.82f, cap = StrokeCap.Round))
    val measure = PathMeasure().apply { setPath(path, false) }
    var along = width * 0.5f
    while (along < measure.length - width * 0.4f) {
        val center = measure.getPosition(along)
        val tangent = measure.getTangent(along)
        val across = Offset(-tangent.y, tangent.x) * (width * 0.27f)
        val bulge = tangent * (width * 0.1f)
        val band = Path().apply {
            moveTo((center - across).x, (center - across).y)
            quadraticTo((center + bulge * 2f).x, (center + bulge * 2f).y, (center + across).x, (center + across).y)
        }
        drawPath(band, color.shaded(0.16f), style = Stroke(width * 0.07f, cap = StrokeCap.Round))
        along += width * 0.46f
    }
}

fun DrawScope.wormHead(center: Offset, radius: Float, color: Color, mood: Mood, headphones: Color, blink: Float = 0f) {
    val r = radius
    val line = Stroke(r * 0.15f, cap = StrokeCap.Round)
    drawCircle(color.shaded(0.2f), r * 1.04f, center + Offset(0f, r * 0.08f))
    drawCircle(color, r, center)

    // Headphones
    drawArc(headphones, 188f, 164f, false, center - Offset(r * 1.05f, r * 1.12f), Size(r * 2.1f, r * 2.1f), style = Stroke(r * 0.2f, cap = StrokeCap.Round))
    for (side in listOf(-1f, 1f)) {
        val cup = Size(r * 0.44f, r * 0.84f)
        val middle = center + Offset(side * r * 1.03f, r * 0.08f)
        drawRoundRect(headphones, middle - Offset(cup.width / 2, cup.height / 2), cup, CornerRadius(r * 0.2f))
    }

    // Face
    val eye = r * 0.36f
    val eyeY = center.y - r * 0.08f
    for (side in listOf(-1f, 1f)) {
        val x = center.x + side * eye
        when (mood) {
            Mood.HAPPY -> drawArc(Ink, 200f, 140f, false, Offset(x - r * 0.17f, eyeY - r * 0.14f), Size(r * 0.34f, r * 0.36f), style = line)
            Mood.LISTENING -> drawArc(Ink, 20f, 140f, false, Offset(x - r * 0.17f, eyeY - r * 0.2f), Size(r * 0.34f, r * 0.3f), style = line)
            else -> {
                val open = 1 - blink
                val height = r * (0.08f + 0.34f * open)
                drawOval(Ink, Offset(x - r * 0.125f, eyeY - height / 2), Size(r * 0.25f, height))
                if (open > 0.6f) drawCircle(Color.White, r * 0.06f, Offset(x + r * 0.04f, eyeY - r * 0.1f))
                if (mood == Mood.SAD) {
                    drawLine(Ink, Offset(x - side * r * 0.16f, eyeY - r * 0.4f), Offset(x + side * r * 0.16f, eyeY - r * 0.28f), r * 0.11f, StrokeCap.Round)
                }
            }
        }
        drawCircle(lerp(color, Color.White, 0.38f), r * 0.13f, Offset(center.x + side * r * 0.62f, center.y + r * 0.28f))
    }
    val mouth = Size(r * 0.5f, r * 0.34f)
    val mouthAt = Offset(center.x - mouth.width / 2, center.y + r * 0.2f)
    when (mood) {
        Mood.HAPPY -> drawArc(Ink, 0f, 180f, true, mouthAt - Offset(0f, r * 0.08f), Size(mouth.width, mouth.height * 1.7f))
        Mood.SAD -> drawArc(Ink, 200f, 140f, false, mouthAt + Offset(0f, r * 0.16f), mouth, style = line)
        Mood.LISTENING -> drawOval(Ink, Offset(center.x - r * 0.1f, center.y + r * 0.34f), Size(r * 0.2f, r * 0.22f))
        Mood.CALM -> drawArc(Ink, 20f, 140f, false, mouthAt, mouth, style = line)
    }
}

internal val Settle = FastOutSlowInEasing
