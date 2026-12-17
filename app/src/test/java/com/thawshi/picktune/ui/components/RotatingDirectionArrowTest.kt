package com.thawshi.picktune.ui.components

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import com.thawshi.picktune.music.TuningStatus

class RotatingDirectionArrowTest {

    @Test
    fun `left headstock pegs rotate counter-clockwise to tune up and clockwise to tune down`() {
        for (leftIdx in 0..2) {
            assertFalse(shouldRotateClockwise(leftIdx, TuningStatus.FLAT))
            assertTrue(shouldRotateClockwise(leftIdx, TuningStatus.SHARP))
        }
    }

    @Test
    fun `right headstock pegs rotate clockwise to tune up and counter-clockwise to tune down`() {
        for (rightIdx in 3..5) {
            assertTrue(shouldRotateClockwise(rightIdx, TuningStatus.FLAT))
            assertFalse(shouldRotateClockwise(rightIdx, TuningStatus.SHARP))
        }
    }
}
