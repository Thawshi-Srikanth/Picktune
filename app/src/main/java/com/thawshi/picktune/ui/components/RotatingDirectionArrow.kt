package com.thawshi.picktune.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.thawshi.picktune.music.TuningStatus
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Returns the physical peg-turn direction for a standard 3+3 guitar headstock:
 * - Left pegs (E2=0, A2=1, D3=2): counter-clockwise to tighten (tune up), clockwise to loosen (tune down).
 * - Right pegs (G3=3, B3=4, E4=5): clockwise to tighten (tune up), counter-clockwise to loosen (tune down).
 */
fun shouldRotateClockwise(stringIndex: Int?, status: TuningStatus): Boolean {
    return when {
        stringIndex != null && stringIndex in 0..2 -> status == TuningStatus.SHARP
        stringIndex != null && stringIndex in 3..5 -> status == TuningStatus.FLAT
        else -> status == TuningStatus.FLAT
    }
}

@Composable
fun RotatingDirectionArrow(
    clockwise: Boolean,
    color: Color,
    modifier: Modifier = Modifier,
    strokeWidth: Dp = 2.4.dp
) {
    val infiniteTransition = rememberInfiniteTransition(label = "pegRotateArrow")
    val rotationDeg by infiniteTransition.animateFloat(
        initialValue = if (clockwise) 0f else 360f,
        targetValue = if (clockwise) 360f else 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1250, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "pegArrowAngle"
    )

    Canvas(modifier = modifier) {
        val strokePx = strokeWidth.toPx()
        val arrowLen = maxOf(strokePx * 2.4f, size.minDimension * 0.14f)
        val radius = ((size.minDimension - strokePx) / 2f - arrowLen * 0.35f).coerceAtLeast(2f)
        val cx = size.width / 2f
        val cy = size.height / 2f

        val startAngle = -90f
        val sweepAngle = if (clockwise) 255f else -255f
        val tipAngleDeg = startAngle + sweepAngle
        val tipRad = tipAngleDeg * (PI / 180.0)
        val tangentRad = (tipAngleDeg + if (clockwise) 90.0 else -90.0) * (PI / 180.0)

        rotate(degrees = rotationDeg, pivot = Offset(cx, cy)) {
            drawArc(
                color = color,
                startAngle = startAngle,
                sweepAngle = sweepAngle,
                useCenter = false,
                topLeft = Offset(cx - radius, cy - radius),
                size = Size(radius * 2f, radius * 2f),
                style = Stroke(width = strokePx, cap = StrokeCap.Round)
            )

            val tipX = cx + (radius * cos(tipRad)).toFloat()
            val tipY = cy + (radius * sin(tipRad)).toFloat()
            val tx = cos(tangentRad).toFloat()
            val ty = sin(tangentRad).toFloat()
            val nx = -ty
            val ny = tx

            val headForward = arrowLen * 0.65f
            val headBack = arrowLen * 0.45f
            val headHalfWidth = arrowLen * 0.52f

            val arrowHead = Path().apply {
                moveTo(tipX + tx * headForward, tipY + ty * headForward)
                lineTo(tipX - tx * headBack + nx * headHalfWidth, tipY - ty * headBack + ny * headHalfWidth)
                lineTo(tipX - tx * headBack - nx * headHalfWidth, tipY - ty * headBack - ny * headHalfWidth)
                close()
            }
            drawPath(path = arrowHead, color = color)
        }
    }
}
