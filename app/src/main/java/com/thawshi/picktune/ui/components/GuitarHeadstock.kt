package com.thawshi.picktune.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.thawshi.picktune.R
import com.thawshi.picktune.music.GuitarString
import com.thawshi.picktune.music.TuningStatus
import com.thawshi.picktune.ui.theme.TunerColors
import kotlin.math.roundToInt

@Composable
fun GuitarHeadstock(
    strings: List<GuitarString>,
    isAutoMode: Boolean,
    lockedStringIndex: Int?,
    matchedStringIndex: Int?,
    isMatchedInTune: Boolean,
    matchedStatus: TuningStatus?,
    playingStringIndex: Int?,
    tunedStringIndices: Set<Int>,
    onSelectString: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    // Exact Y-fractions of the 3 chrome tuning peg centers measured from guitar_headstock.png (508x1031).
    val pegRowFractions = floatArrayOf(0.1775f, 0.3288f, 0.4806f)
    val imageAspect = 508f / 1031f

    BoxWithConstraints(
        modifier = modifier.fillMaxWidth()
    ) {
        val density = LocalDensity.current
        val containerW = with(density) { maxWidth.toPx() }
        val containerH = with(density) { maxHeight.toPx() }

        // Keep only 84.dp horizontal reserve so the realistic headstock fills more of the screen.
        val horizontalReservePx = with(density) { 84.dp.toPx() }
        val maxImgWidthPx = (containerW - horizontalReservePx).coerceAtLeast(120f)
        val imgHeightPx = minOf(containerH, maxImgWidthPx / imageAspect)
        val imgWidthPx = imgHeightPx * imageAspect
        val imgTopPx = containerH - imgHeightPx

        val imgWidthDp = with(density) { imgWidthPx.toDp() }
        val imgHeightDp = with(density) { imgHeightPx.toDp() }

        val buttonSize = 50.dp
        val ringSize = buttonSize + 10.dp
        val ringSizePx = with(density) { ringSize.toPx() }

        Image(
            painter = painterResource(id = R.drawable.guitar_headstock),
            contentDescription = "Acoustic guitar headstock",
            contentScale = ContentScale.FillBounds,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .size(width = imgWidthDp, height = imgHeightDp)
        )

        val buttonMappings = listOf(
            Triple(2, true, 0),
            Triple(1, true, 1),
            Triple(0, true, 2),
            Triple(3, false, 0),
            Triple(4, false, 1),
            Triple(5, false, 2)
        )

        buttonMappings.forEach { (stringIdx, isLeft, rowIdx) ->
            val guitarString = strings.getOrNull(stringIdx) ?: return@forEach
            val centerYPx = imgTopPx + imgHeightPx * pegRowFractions[rowIdx]
            val offsetY = (centerYPx - ringSizePx / 2f).roundToInt()

            val isLocked = !isAutoMode && lockedStringIndex == stringIdx
            val isMatched = matchedStringIndex == stringIdx
            val isPlaying = playingStringIndex == stringIdx
            val isTuned = stringIdx in tunedStringIndices
            val showOrbitArrow = isMatched &&
                (matchedStatus == TuningStatus.FLAT || matchedStatus == TuningStatus.SHARP)

            val borderColor = when {
                isPlaying -> TunerColors.BrandOrange
                isMatched && isMatchedInTune -> TunerColors.InTuneGreen
                isMatched && matchedStatus != null -> TunerColors.WarnAmber
                isLocked -> TunerColors.BrandOrange
                else -> TunerColors.BorderSubtle
            }
            val bgColor = when {
                isMatched && isMatchedInTune -> TunerColors.InTuneGreen.copy(alpha = 0.24f)
                isPlaying -> TunerColors.BrandOrange.copy(alpha = 0.24f)
                isLocked -> TunerColors.BrandOrange.copy(alpha = 0.14f)
                isMatched -> TunerColors.WarnAmber.copy(alpha = 0.16f)
                else -> Color(0xFF282C33)
            }

            Box(
                modifier = Modifier
                    .align(if (isLeft) Alignment.TopStart else Alignment.TopEnd)
                    .offset {
                        IntOffset(
                            x = if (isLeft) 3.dp.roundToPx() else (-3).dp.roundToPx(),
                            y = offsetY
                        )
                    }
                    .size(ringSize),
                contentAlignment = Alignment.Center
            ) {
                if (showOrbitArrow && matchedStatus != null) {
                    RotatingDirectionArrow(
                        clockwise = shouldRotateClockwise(stringIdx, matchedStatus),
                        color = TunerColors.WarnAmber,
                        modifier = Modifier.size(ringSize),
                        strokeWidth = 2.5.dp
                    )
                }

                Box(modifier = Modifier.size(buttonSize)) {
                    Box(
                        modifier = Modifier
                            .size(buttonSize)
                            .clip(CircleShape)
                            .background(bgColor)
                            .border(
                                width = if (borderColor == TunerColors.BorderSubtle) 1.dp else 2.4.dp,
                                color = borderColor,
                                shape = CircleShape
                            )
                            .clickable { onSelectString(stringIdx) },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = guitarString.noteName,
                            color = TunerColors.TextPrimary,
                            fontSize = if (guitarString.noteName.length > 1) 15.sp else 17.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }

                    if (isTuned) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .size(17.dp)
                                .clip(CircleShape)
                                .background(TunerColors.InTuneGreen),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = "Tuned",
                                tint = Color(0xFF032116),
                                modifier = Modifier.size(11.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
