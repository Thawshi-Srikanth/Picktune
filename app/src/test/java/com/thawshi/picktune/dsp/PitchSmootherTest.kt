package com.thawshi.picktune.dsp

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PitchSmootherTest {

    @Test
    fun `rejects single-frame outlier spike via median window`() {
        val smoother = PitchSmoother(windowSize = 5, emaAlpha = 0.5, jumpSemitoneThreshold = 1.5)
        smoother.smooth(110.0)
        smoother.smooth(110.2)
        smoother.smooth(109.9)
        // Brief spike within jump threshold or outlier should not pull smoothed output away strongly.
        val afterSpike = smoother.smooth(118.0)
        assertTrue("Expected smoothed frequency near 110 Hz, got $afterSpike", afterSpike in 109.5..111.0)
    }

    @Test
    fun `snaps immediately when switching to another string`() {
        val smoother = PitchSmoother(windowSize = 5, emaAlpha = 0.35, jumpSemitoneThreshold = 1.5)
        smoother.smooth(82.41)
        smoother.smooth(82.41)
        smoother.smooth(82.41)

        // Switching from E2 (82.41 Hz) to E4 (329.63 Hz) is 24 semitones -> instant reset & snap.
        val snapped = smoother.smooth(329.63)
        assertEquals(329.63, snapped, 0.01)
    }
}
