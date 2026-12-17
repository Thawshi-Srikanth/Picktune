package com.thawshi.picktune.dsp

import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.sqrt

data class PitchDetectionResult(
    val frequencyHz: Double?,
    val confidence: Double,
    val rmsLevel: Double
)

/**
 * Pure-Kotlin YIN fundamental frequency estimator tuned for guitar acoustics.
 */
class YinPitchDetector(
    val sampleRate: Int = 44100,
    val minFrequencyHz: Double = 55.0,
    val maxFrequencyHz: Double = 1200.0,
    val threshold: Double = 0.12,
    val fallbackThreshold: Double = 0.16,
    val rmsNoiseGate: Double = 0.0065
) {
    private val minTau = max(2, floor(sampleRate / maxFrequencyHz).toInt())
    private val maxTau = ceil(sampleRate / minFrequencyHz).toInt()

    fun detect(
        samples: FloatArray,
        rmsGateOverride: Double = rmsNoiseGate
    ): PitchDetectionResult {
        if (samples.size < 2 * maxTau + 2) {
            return PitchDetectionResult(frequencyHz = null, confidence = 0.0, rmsLevel = 0.0)
        }

        // Remove DC offset and measure RMS energy in a single pass.
        var sum = 0.0
        for (s in samples) {
            sum += s.toDouble()
        }
        val mean = sum / samples.size

        var sumSquares = 0.0
        val centered = DoubleArray(samples.size)
        for (i in samples.indices) {
            val v = samples[i].toDouble() - mean
            centered[i] = v
            sumSquares += v * v
        }
        val rms = sqrt(sumSquares / samples.size)
        if (rms < rmsGateOverride) {
            return PitchDetectionResult(frequencyHz = null, confidence = 0.0, rmsLevel = rms)
        }

        val integrationLen = minOf(samples.size / 2, samples.size - maxTau - 1)
        if (integrationLen <= 0) {
            return PitchDetectionResult(frequencyHz = null, confidence = 0.0, rmsLevel = rms)
        }

        val diff = DoubleArray(maxTau + 1)
        for (tau in 1..maxTau) {
            var squaredDiff = 0.0
            for (j in 0 until integrationLen) {
                val delta = centered[j] - centered[j + tau]
                squaredDiff += delta * delta
            }
            diff[tau] = squaredDiff
        }

        // Cumulative Mean Normalized Difference Function (CMNDF)
        val cmndf = DoubleArray(maxTau + 1)
        cmndf[0] = 1.0
        var runningSum = 0.0
        for (tau in 1..maxTau) {
            runningSum += diff[tau]
            cmndf[tau] = if (runningSum > 1e-12) {
                diff[tau] * tau / runningSum
            } else {
                1.0
            }
        }

        // Step 1: Absolute threshold search for the first valley below threshold.
        var tauEstimate = -1
        var tau = minTau
        while (tau <= maxTau) {
            if (cmndf[tau] < threshold) {
                while (tau + 1 <= maxTau && cmndf[tau + 1] < cmndf[tau]) {
                    tau++
                }
                tauEstimate = tau
                break
            }
            tau++
        }

        // Step 2: Fallback to global minimum if periodic enough (e.g. noisy attack).
        if (tauEstimate == -1) {
            var bestTau = minTau
            var bestVal = cmndf[minTau]
            for (t in (minTau + 1)..maxTau) {
                if (cmndf[t] < bestVal) {
                    bestVal = cmndf[t]
                    bestTau = t
                }
            }
            if (bestVal < fallbackThreshold) {
                tauEstimate = bestTau
            }
        }

        if (tauEstimate == -1) {
            return PitchDetectionResult(frequencyHz = null, confidence = 0.0, rmsLevel = rms)
        }

        // Step 2b: Subharmonic / octave verification for acoustic bass strings whose 2nd/3rd
        // harmonic dominates the mic input (leaving the fundamental dip deeper at 2*tau or 3*tau).
        if (cmndf[tauEstimate] > 0.025) {
            for (k in 2..3) {
                val targetTau = k * tauEstimate
                if (targetTau > maxTau) break
                val searchFrom = maxOf(minTau, targetTau - 3)
                val searchTo = minOf(maxTau, targetTau + 3)
                var bestTauK = searchFrom
                var bestValK = cmndf[searchFrom]
                for (t in (searchFrom + 1)..searchTo) {
                    if (cmndf[t] < bestValK) {
                        bestValK = cmndf[t]
                        bestTauK = t
                    }
                }
                if (bestValK < cmndf[tauEstimate] * 0.75) {
                    tauEstimate = bestTauK
                    break
                }
            }
        }

        // Step 3: Parabolic interpolation for sub-sample lag precision.
        val refinedTau = parabolicInterpolation(cmndf, tauEstimate)
        if (refinedTau <= 0.0) {
            return PitchDetectionResult(frequencyHz = null, confidence = 0.0, rmsLevel = rms)
        }

        val frequencyHz = sampleRate / refinedTau
        if (frequencyHz !in minFrequencyHz..maxFrequencyHz) {
            return PitchDetectionResult(frequencyHz = null, confidence = 0.0, rmsLevel = rms)
        }

        val confidence = (1.0 - cmndf[tauEstimate]).coerceIn(0.0, 1.0)
        return PitchDetectionResult(
            frequencyHz = frequencyHz,
            confidence = confidence,
            rmsLevel = rms
        )
    }

    private fun parabolicInterpolation(cmndf: DoubleArray, tau: Int): Double {
        if (tau <= 0 || tau >= cmndf.lastIndex) {
            return tau.toDouble()
        }
        val s0 = cmndf[tau - 1]
        val s1 = cmndf[tau]
        val s2 = cmndf[tau + 1]
        val denom = 2.0 * (s0 + s2 - 2.0 * s1)
        if (abs(denom) < 1e-12) {
            return tau.toDouble()
        }
        val shift = ((s0 - s2) / denom).coerceIn(-0.5, 0.5)
        return tau + shift
    }
}
