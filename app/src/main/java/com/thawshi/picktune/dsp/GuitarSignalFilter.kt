package com.thawshi.picktune.dsp

import kotlin.math.abs
import kotlin.math.ln

/**
 * Distinguishes sustained, periodic guitar strings from human speech and room noise.
 * Uses hysteresis: strict periodicity (>= 0.84) is required to lock initially, while
 * quiet decaying sustain continues tracking down to confidence >= 0.72 while turning the peg.
 */
class GuitarSignalFilter(
    private val minConfidence: Double = 0.80,
    private val minSustainConfidence: Double = 0.70,
    private val requiredStableFrames: Int = 2,
    private val maxFrameDriftCents: Double = 32.0,
    private val maxTrackingJumpCents: Double = 95.0
) {
    private var lastFrequencyHz: Double? = null
    private var stableCount: Int = 0
    private var invalidStreak: Int = 0
    private var isLocked: Boolean = false

    val isTrackingGuitar: Boolean
        get() = isLocked

    fun accept(
        result: PitchDetectionResult,
        minAllowedHz: Double,
        maxAllowedHz: Double
    ): Double? {
        val freq = result.frequencyHz
        val requiredConfidence = if (isLocked) minSustainConfidence else minConfidence
        if (freq == null || result.confidence < requiredConfidence || freq !in minAllowedHz..maxAllowedHz) {
            invalidStreak++
            val resetLimit = if (isLocked) 8 else 3
            if (invalidStreak >= resetLimit) {
                reset()
            }
            return null
        }

        invalidStreak = 0
        val prevFreq = lastFrequencyHz
        if (prevFreq == null || prevFreq <= 0.0) {
            lastFrequencyHz = freq
            stableCount = 1
            isLocked = false
            return if (requiredStableFrames <= 1) {
                isLocked = true
                freq
            } else {
                null
            }
        }

        val deltaCents = abs(1200.0 * ln(freq / prevFreq) / LN_2)
        lastFrequencyHz = freq

        return if (isLocked) {
            if (deltaCents <= maxTrackingJumpCents) {
                freq
            } else {
                isLocked = false
                stableCount = 1
                null
            }
        } else {
            if (deltaCents <= maxFrameDriftCents) {
                stableCount++
            } else {
                stableCount = 1
            }

            if (stableCount >= requiredStableFrames) {
                isLocked = true
                freq
            } else {
                null
            }
        }
    }

    fun reset() {
        lastFrequencyHz = null
        stableCount = 0
        invalidStreak = 0
        isLocked = false
    }

    private companion object {
        val LN_2 = ln(2.0)
    }
}
