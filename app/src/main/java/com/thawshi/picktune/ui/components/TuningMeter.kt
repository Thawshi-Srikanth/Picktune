package com.thawshi.picktune.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.thawshi.picktune.music.MappedPitch
import com.thawshi.picktune.music.TuningStatus
import com.thawshi.picktune.ui.TrailSample
import com.thawshi.picktune.ui.theme.TunerColors
import kotlin.math.abs

@Composable
fun TuningMeter(
    detectedPitch: MappedPitch?,
    isSignalActive: Boolean,
    verticalTrail: List<TrailSample>,
    inTuneProgress: Float,
    isInTuneConfirmed: Boolean,
    targetStringLabel: String?,
    isPlayingReference: Boolean,
    modifier: Modifier = Modifier
) {
    val targetCents = (detectedPitch?.centsOff?.toFloat() ?: 0f).coerceIn(-50f, 50f)
    val animatedCents by animateFloatAsState(
        targetValue = if (detectedPitch != null) targetCents else 0f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessLow
        ),
        label = "pinCentsOffset"
    )

    val animatedHoldProgress by animateFloatAsState(
        targetValue = inTuneProgress.coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 90),
        label = "holdProgress"
    )

    val statusColor by animateColorAsState(
        targetValue = when {
            detectedPitch == null -> TunerColors.TextPrimary
            !isSignalActive -> TunerColors.TextSecondary
            detectedPitch.status == TuningStatus.IN_TUNE -> TunerColors.InTuneGreen
            abs(detectedPitch.centsOff) <= 16.0 -> TunerColors.WarnAmber
            else -> TunerColors.OffRed
        },
        label = "pinStatusColor"
    )

    val isInTuneActive = detectedPitch?.status == TuningStatus.IN_TUNE && isInTuneConfirmed && isSignalActive
    val isHoldingInTune = detectedPitch?.status == TuningStatus.IN_TUNE && !isInTuneConfirmed && isSignalActive
    val isFlatActive = detectedPitch?.status == TuningStatus.FLAT && isSignalActive
    val isSharpActive = detectedPitch?.status == TuningStatus.SHARP && isSignalActive
    val textMeasurer = rememberTextMeasurer()

    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "♭",
                color = if (isFlatActive) statusColor else TunerColors.TextSecondary,
                fontSize = 22.sp,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = "♯",
                color = if (isSharpActive) statusColor else TunerColors.TextSecondary,
                fontSize = 20.sp,
                fontWeight = FontWeight.SemiBold
            )
        }

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(140.dp)
        ) {
            val centerX = size.width / 2f
            val pinRadius = 21.dp.toPx()
            val pinCenterY = 28.dp.toPx()
            val tipY = pinCenterY + pinRadius + 7.dp.toPx()
            val maxPinOffset = size.width * 0.36f
            val pinX = centerX + (animatedCents / 50f) * maxPinOffset

            // Center target ring on vertical pitch line
            drawCircle(
                color = if (isInTuneActive) TunerColors.InTuneGreen.copy(alpha = 0.78f) else TunerColors.CenterLine,
                radius = 7.dp.toPx(),
                center = Offset(centerX, pinCenterY),
                style = Stroke(width = 1.6.dp.toPx())
            )

            // Vertical pitch line strictly following the real detected pitch X-offset
            // (never padded or falling back toward centerX).
            val trailStartY = tipY + 2.dp.toPx()
            val trailEndY = size.height - 6.dp.toPx()
            val trailSpanY = (trailEndY - trailStartY).coerceAtLeast(1f)
            val maxTrailSlots = 35f

            val activeTrailColor = when {
                detectedPitch == null -> TunerColors.CenterLine
                !isSignalActive -> statusColor.copy(alpha = 0.45f)
                else -> statusColor
            }

            if (detectedPitch != null && verticalTrail.isNotEmpty()) {
                val trailPoints = ArrayList<Offset>(verticalTrail.size)
                for (i in verticalTrail.indices) {
                    val sample = verticalTrail[i]
                    val y = trailStartY + (i.toFloat() / maxTrailSlots) * trailSpanY
                    val x = centerX + sample.normalizedOffset * maxPinOffset
                    trailPoints.add(Offset(x, y))
                }

                val trailPath = Path().apply {
                    moveTo(pinX, tipY)
                    for (i in trailPoints.indices) {
                        val pt = trailPoints[i]
                        if (i == 0) {
                            lineTo(pt.x, pt.y)
                        } else {
                            val prev = trailPoints[i - 1]
                            val midY = (prev.y + pt.y) * 0.5f
                            cubicTo(prev.x, midY, pt.x, midY, pt.x, pt.y)
                        }
                    }
                }

                val lastY = trailPoints.last().y.coerceAtLeast(trailStartY + 12.dp.toPx())
                drawPath(
                    path = trailPath,
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            activeTrailColor.copy(alpha = 0.25f),
                            activeTrailColor.copy(alpha = 0.08f)
                        ),
                        startY = trailStartY,
                        endY = lastY
                    ),
                    style = Stroke(width = 11.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                )

                drawPath(
                    path = trailPath,
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            activeTrailColor.copy(alpha = 0.92f),
                            activeTrailColor.copy(alpha = 0.35f)
                        ),
                        startY = trailStartY,
                        endY = lastY
                    ),
                    style = Stroke(width = 3.2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                )
            }

            if (detectedPitch != null) {
                val hintText = when (detectedPitch.status) {
                    TuningStatus.FLAT -> "Tune up  ›"
                    TuningStatus.SHARP -> "‹  Tune down"
                    TuningStatus.IN_TUNE -> if (isInTuneConfirmed) "In tune" else "Hold..."
                }
                val measuredHint = textMeasurer.measure(
                    text = hintText,
                    style = TextStyle(
                        color = if (isSignalActive) statusColor else TunerColors.TextSecondary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                )
                val hintY = pinCenterY - measuredHint.size.height / 2f
                val rawHintX = when (detectedPitch.status) {
                    TuningStatus.FLAT -> pinX + pinRadius + 10.dp.toPx()
                    TuningStatus.SHARP -> pinX - pinRadius - 10.dp.toPx() - measuredHint.size.width
                    TuningStatus.IN_TUNE -> centerX + pinRadius + 12.dp.toPx()
                }
                val clampedHintX = rawHintX.coerceIn(
                    12.dp.toPx(),
                    (size.width - measuredHint.size.width - 12.dp.toPx()).coerceAtLeast(12.dp.toPx())
                )
                if (abs((clampedHintX + measuredHint.size.width / 2f) - pinX) > pinRadius + 8.dp.toPx()) {
                    drawText(
                        textLayoutResult = measuredHint,
                        topLeft = Offset(clampedHintX, hintY)
                    )
                }
            }

            // Seamless single-contour teardrop Pitch Pointer Pin (zero interior chord line)
            val pinRect = Rect(
                left = pinX - pinRadius,
                top = pinCenterY - pinRadius,
                right = pinX + pinRadius,
                bottom = pinCenterY + pinRadius
            )
            val pinPath = Path().apply {
                arcTo(
                    rect = pinRect,
                    startAngleDegrees = 128f,
                    sweepAngleDegrees = 284f,
                    forceMoveTo = true
                )
                lineTo(pinX, tipY)
                close()
            }

            if (isInTuneActive) {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            TunerColors.InTuneGreen.copy(alpha = 0.36f),
                            Color.Transparent
                        ),
                        center = Offset(pinX, pinCenterY),
                        radius = pinRadius * 2.2f
                    ),
                    radius = pinRadius * 2.2f,
                    center = Offset(pinX, pinCenterY)
                )
            }

            val fillColor = when {
                detectedPitch == null -> TunerColors.Background
                isInTuneActive -> TunerColors.InTuneGreen
                isSignalActive -> statusColor.copy(alpha = 0.24f)
                else -> TunerColors.Surface
            }
            val strokeColor = if (detectedPitch == null) Color.White else statusColor

            drawPath(path = pinPath, color = fillColor)
            drawPath(
                path = pinPath,
                color = strokeColor,
                style = Stroke(width = 2.6.dp.toPx(), join = StrokeJoin.Round)
            )

            // Smooth circular progress ring around pointer while waiting ~950 ms to confirm tuning.
            if (isHoldingInTune && animatedHoldProgress > 0.01f) {
                val ringRadius = pinRadius + 5.dp.toPx()
                drawArc(
                    color = TunerColors.InTuneGreen,
                    startAngle = -90f,
                    sweepAngle = 360f * animatedHoldProgress,
                    useCenter = false,
                    topLeft = Offset(pinX - ringRadius, pinCenterY - ringRadius),
                    size = Size(ringRadius * 2f, ringRadius * 2f),
                    style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
                )
            }

            if (detectedPitch != null) {
                val pinLabel = if (isInTuneActive) "✓" else detectedPitch.noteName
                val labelColor = if (isInTuneActive) Color(0xFF032116) else TunerColors.TextPrimary
                val measured = textMeasurer.measure(
                    text = pinLabel,
                    style = TextStyle(
                        color = labelColor,
                        fontSize = if (pinLabel.length > 1) 14.sp else 16.sp,
                        fontWeight = FontWeight.Bold
                    )
                )
                drawText(
                    textLayoutResult = measured,
                    topLeft = Offset(
                        x = pinX - measured.size.width / 2f,
                        y = pinCenterY - measured.size.height / 2f
                    )
                )
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        val pillText = when {
            isPlayingReference && targetStringLabel != null ->
                "Playing $targetStringLabel note..."
            detectedPitch == null ->
                if (targetStringLabel != null) "Play $targetStringLabel string"
                else "Start tuning by playing any string"
            detectedPitch.status == TuningStatus.IN_TUNE ->
                if (isInTuneConfirmed) "In tune  ✓" else "Hold steady..."
            detectedPitch.status == TuningStatus.FLAT ->
                "Too low  •  Tune up"
            else ->
                "Too high  •  Tune down"
        }

        val pillBorderColor = when {
            isInTuneActive -> TunerColors.InTuneGreen.copy(alpha = 0.70f)
            isHoldingInTune -> TunerColors.InTuneGreen.copy(alpha = 0.35f)
            detectedPitch != null && isSignalActive -> statusColor.copy(alpha = 0.45f)
            else -> Color.Transparent
        }
        val pillTextColor = when {
            isInTuneActive -> TunerColors.InTuneGreen
            detectedPitch != null && isSignalActive -> statusColor
            else -> TunerColors.TextPrimary
        }

        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(50))
                .background(TunerColors.SurfacePill)
                .border(1.dp, pillBorderColor, RoundedCornerShape(50))
                .padding(horizontal = 20.dp, vertical = 10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                if (detectedPitch != null && detectedPitch.status != TuningStatus.IN_TUNE) {
                    RotatingDirectionArrow(
                        clockwise = shouldRotateClockwise(
                            stringIndex = detectedPitch.matchedStringIndex,
                            status = detectedPitch.status
                        ),
                        color = statusColor,
                        modifier = Modifier.size(20.dp),
                        strokeWidth = 2.2.dp
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                }
                Text(
                    text = pillText,
                    color = pillTextColor,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium
                )
            }
        }
    }
}
