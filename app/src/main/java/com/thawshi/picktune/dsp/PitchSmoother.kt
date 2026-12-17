package com.thawshi.picktune.dsp

import kotlin.math.abs
import kotlin.math.ln

/**
 * Combines a short median filter with exponential smoothing to keep the tuning needle
 * steady while snapping immediately when the player switches to another string.
 */
class PitchSmoother(
    private val windowSize: Int = 6,
    private val emaAlpha: Double = 0.20,
    private val jumpSemitoneThreshold: Double = 1.5
) {
    private val recentFrequencies = ArrayDeque<Double>(windowSize)
    private var emaFrequency: Double? = null

    fun smooth(frequencyHz: Double): Double {
        val currentEma = emaFrequency
        if (currentEma != null && currentEma > 0.0 && frequencyHz > 0.0) {
            val semitoneDiff = abs(12.0 * ln(frequencyHz / currentEma) / LN_2)
            if (semitoneDiff > jumpSemitoneThreshold) {
                recentFrequencies.clear()
                emaFrequency = null
            }
        }

        if (recentFrequencies.size >= windowSize) {
            recentFrequencies.removeFirst()
        }
        recentFrequencies.addLast(frequencyHz)

        val sorted = recentFrequencies.sorted()
        val median = if (sorted.size % 2 == 1) {
            sorted[sorted.size / 2]
        } else {
            0.5 * (sorted[sorted.size / 2 - 1] + sorted[sorted.size / 2])
        }

        val updatedEma = emaFrequency?.let { prev ->
            emaAlpha * median + (1.0 - emaAlpha) * prev
        } ?: median

        emaFrequency = updatedEma
        return updatedEma
    }

    fun reset() {
        recentFrequencies.clear()
        emaFrequency = null
    }

    private companion object {
        val LN_2 = ln(2.0)
    }
}
