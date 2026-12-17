package com.thawshi.picktune.dsp

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GuitarSignalFilterTest {

    @Test
    fun `locks onto steady ringing guitar note after required stable frames and tracks peg turns`() {
        val filter = GuitarSignalFilter(
            minConfidence = 0.84,
            requiredStableFrames = 3,
            maxFrameDriftCents = 30.0,
            maxTrackingJumpCents = 90.0
        )
        val minHz = 61.74
        val maxHz = 440.0

        // First 2 frames build stability without prematurely locking.
        assertNull(filter.accept(PitchDetectionResult(110.0, 0.96, 0.1), minHz, maxHz))
        assertNull(filter.accept(PitchDetectionResult(110.2, 0.97, 0.1), minHz, maxHz))

        // 3rd steady frame locks and emits.
        val locked = filter.accept(PitchDetectionResult(110.1, 0.96, 0.1), minHz, maxHz)
        assertNotNull(locked)
        assertEquals(110.1, locked!!, 0.01)

        // Smooth peg turn (+20 cents) continues tracking immediately.
        val turned = filter.accept(PitchDetectionResult(111.4, 0.95, 0.1), minHz, maxHz)
        assertNotNull(turned)
        assertEquals(111.4, turned!!, 0.01)
    }

    @Test
    fun `rejects breathy low-confidence speech frames`() {
        val filter = GuitarSignalFilter()
        repeat(8) {
            val accepted = filter.accept(
                PitchDetectionResult(frequencyHz = 145.0, confidence = 0.72, rmsLevel = 0.08),
                minAllowedHz = 61.74,
                maxAllowedHz = 440.0
            )
            assertNull(accepted)
        }
    }

    @Test
    fun `rejects rapidly gliding speech pitch contours`() {
        val filter = GuitarSignalFilter()
        val speechContour = listOf(120.0, 128.0, 137.0, 149.0, 162.0, 151.0, 138.0, 126.0)
        for (hz in speechContour) {
            val accepted = filter.accept(
                PitchDetectionResult(frequencyHz = hz, confidence = 0.93, rmsLevel = 0.1),
                minAllowedHz = 61.74,
                maxAllowedHz = 440.0
            )
            assertNull("Speech glide at $hz Hz should not lock", accepted)
        }
    }

    @Test
    fun `keeps tracking quiet sustain frames once locked while rejecting unlocked speech`() {
        val filter = GuitarSignalFilter()
        val minHz = 61.74
        val maxHz = 440.0

        // Unlocked frames at confidence 0.74 (speech-like) are rejected.
        assertNull(filter.accept(PitchDetectionResult(110.0, 0.74, 0.05), minHz, maxHz))
        assertTrue(!filter.isTrackingGuitar)

        // Lock onto strong guitar attack (>= 0.80 for 2 frames).
        assertNull(filter.accept(PitchDetectionResult(110.0, 0.94, 0.10), minHz, maxHz))
        assertNotNull(filter.accept(PitchDetectionResult(110.1, 0.93, 0.08), minHz, maxHz))
        assertTrue(filter.isTrackingGuitar)

        // Quiet decaying sustain at confidence 0.74 continues tracking peg turn smoothly.
        val sustain = filter.accept(PitchDetectionResult(111.5, 0.74, 0.004), minHz, maxHz)
        assertNotNull(sustain)
        assertEquals(111.5, sustain!!, 0.01)
    }

    @Test
    fun `rejects frequencies outside preset guitar band`() {
        val filter = GuitarSignalFilter()
        repeat(6) {
            val highVoice = filter.accept(
                PitchDetectionResult(frequencyHz = 560.0, confidence = 0.97, rmsLevel = 0.12),
                minAllowedHz = 61.74,
                maxAllowedHz = 440.0
            )
            assertNull(highVoice)
        }
    }
}
