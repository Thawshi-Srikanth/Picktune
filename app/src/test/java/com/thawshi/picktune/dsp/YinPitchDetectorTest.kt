package com.thawshi.picktune.dsp

import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.ln
import kotlin.math.sin

class YinPitchDetectorTest {

    private val detector = YinPitchDetector(sampleRate = 44100)

    private fun centsError(detectedHz: Double, expectedHz: Double): Double {
        return abs(1200.0 * ln(detectedHz / expectedHz) / ln(2.0))
    }

    private fun generateSine(frequencyHz: Double, numSamples: Int = 4096, amplitude: Double = 0.5): FloatArray {
        return FloatArray(numSamples) { i ->
            (amplitude * sin(2.0 * PI * frequencyHz * i / 44100.0)).toFloat()
        }
    }

    private fun generateGuitarLikeWave(fundamentalHz: Double, numSamples: Int = 4096): FloatArray {
        // Acoustic guitar strings often have a 2nd harmonic stronger than the fundamental.
        return FloatArray(numSamples) { i ->
            val t = 2.0 * PI * fundamentalHz * i / 44100.0
            val value = 0.35 * sin(t) +
                0.55 * sin(2.0 * t + 0.4) +
                0.30 * sin(3.0 * t + 1.1) +
                0.15 * sin(4.0 * t + 2.0)
            value.toFloat()
        }
    }

    @Test
    fun `detects standard guitar and drop C sine waves within 1_5 cents`() {
        val frequencies = listOf(
            65.41,  // C2 (Drop C)
            82.41,  // E2
            110.00, // A2
            146.83, // D3
            196.00, // G3
            246.94, // B3
            329.63  // E4
        )

        for (targetHz in frequencies) {
            val result = detector.detect(generateSine(targetHz))
            assertNotNull("Expected pitch for $targetHz Hz", result.frequencyHz)
            val errorCents = centsError(result.frequencyHz!!, targetHz)
            assertTrue(
                "Error for $targetHz Hz was $errorCents cents (detected ${result.frequencyHz})",
                errorCents <= 1.5
            )
            assertTrue("Confidence should be high for pure sine", result.confidence >= 0.90)
        }
    }

    @Test
    fun `detects fundamental on harmonic-rich guitar wave without octave error`() {
        val fundamentals = listOf(82.41, 110.00, 146.83, 196.00, 246.94, 329.63)

        for (targetHz in fundamentals) {
            val result = detector.detect(generateGuitarLikeWave(targetHz))
            assertNotNull("Expected pitch for harmonic wave $targetHz Hz", result.frequencyHz)
            val errorCents = centsError(result.frequencyHz!!, targetHz)
            assertTrue(
                "Harmonic error for $targetHz Hz was $errorCents cents (detected ${result.frequencyHz})",
                errorCents <= 2.0
            )
        }
    }

    @Test
    fun `detects fundamental on bass strings even when phone mic rolls off fundamental`() {
        val bassStrings = listOf(82.41, 110.00, 146.83)
        for (targetHz in bassStrings) {
            val wave = FloatArray(4096) { i ->
                val t = 2.0 * PI * targetHz * i / 44100.0
                (
                    0.08 * sin(t) +
                        0.85 * sin(2.0 * t + 0.3) +
                        0.35 * sin(3.0 * t + 1.0) +
                        0.20 * sin(4.0 * t + 1.8)
                    ).toFloat()
            }
            val result = detector.detect(wave)
            assertNotNull("Expected fundamental for $targetHz Hz", result.frequencyHz)
            val errorCents = centsError(result.frequencyHz!!, targetHz)
            assertTrue(
                "Rolled-off bass error for $targetHz Hz was $errorCents cents (detected ${result.frequencyHz})",
                errorCents <= 2.0
            )
        }
    }

    @Test
    fun `detects quiet decaying guitar sustain when sustain gate override is used`() {
        val quietSustain = generateSine(146.83, amplitude = 0.004) // RMS ~0.0028

        // Rejected under default wake gate (0.0065) to ignore background noise when idle.
        assertNull(detector.detect(quietSustain).frequencyHz)

        // Tracked accurately under sustain gate override (0.0018) while turning the peg.
        val result = detector.detect(quietSustain, rmsGateOverride = 0.0018)
        assertNotNull(result.frequencyHz)
        val errorCents = centsError(result.frequencyHz!!, 146.83)
        assertTrue("Expected <= 1.5 cents error, got $errorCents", errorCents <= 1.5)
    }

    @Test
    fun `returns null for silence or sub-gate noise`() {
        val silence = FloatArray(4096) { 0f }
        assertNull(detector.detect(silence).frequencyHz)

        val quietNoise = FloatArray(4096) { i ->
            (0.004 * sin(2.0 * PI * 110.0 * i / 44100.0)).toFloat()
        }
        assertNull(detector.detect(quietNoise).frequencyHz)
    }
}
