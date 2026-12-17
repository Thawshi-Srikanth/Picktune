package com.thawshi.picktune.music

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import kotlin.math.pow

class PitchMapperTest {

    @Test
    fun `maps A4 at 440 Hz and A4 at 432 Hz calibration`() {
        val standardA4 = PitchMapper.map(
            frequencyHz = 440.0,
            preset = GuitarTunings.Chromatic,
            lockedStringIndex = null,
            a4Hz = 440.0
        )
        assertEquals("A", standardA4.noteName)
        assertEquals(4, standardA4.octave)
        assertEquals(0.0, standardA4.centsOff, 0.01)
        assertEquals(TuningStatus.IN_TUNE, standardA4.status)

        val calibratedA4 = PitchMapper.map(
            frequencyHz = 432.0,
            preset = GuitarTunings.Chromatic,
            lockedStringIndex = null,
            a4Hz = 432.0
        )
        assertEquals("A", calibratedA4.noteName)
        assertEquals(4, calibratedA4.octave)
        assertEquals(0.0, calibratedA4.centsOff, 0.01)
        assertEquals(TuningStatus.IN_TUNE, calibratedA4.status)
    }

    @Test
    fun `respects plus minus 6 cent in-tune thresholds`() {
        val flatHz = 440.0 * 2.0.pow(-9.0 / 1200.0)
        val inTuneLowHz = 440.0 * 2.0.pow(-5.0 / 1200.0)
        val inTuneHighHz = 440.0 * 2.0.pow(5.0 / 1200.0)
        val sharpHz = 440.0 * 2.0.pow(9.0 / 1200.0)

        assertEquals(TuningStatus.FLAT, PitchMapper.map(flatHz, GuitarTunings.Chromatic, null).status)
        assertEquals(TuningStatus.IN_TUNE, PitchMapper.map(inTuneLowHz, GuitarTunings.Chromatic, null).status)
        assertEquals(TuningStatus.IN_TUNE, PitchMapper.map(inTuneHighHz, GuitarTunings.Chromatic, null).status)
        assertEquals(TuningStatus.SHARP, PitchMapper.map(sharpHz, GuitarTunings.Chromatic, null).status)
    }

    @Test
    fun `auto mode matches Standard and Drop D strings`() {
        val lowE = PitchMapper.map(82.41, GuitarTunings.Standard, lockedStringIndex = null)
        assertEquals(0, lowE.matchedStringIndex)
        assertEquals("E", lowE.noteName)
        assertEquals(2, lowE.octave)
        assertEquals(TuningStatus.IN_TUNE, lowE.status)

        val dropD = PitchMapper.map(73.42, GuitarTunings.DropD, lockedStringIndex = null)
        assertEquals(0, dropD.matchedStringIndex)
        assertEquals("D", dropD.noteName)
        assertEquals(2, dropD.octave)
        assertEquals(TuningStatus.IN_TUNE, dropD.status)
    }

    @Test
    fun `manual string lock guides player even when far out of tune`() {
        // String 5 (index 1) in Standard is A2 (110 Hz); playing G2 (~98 Hz) is 200 cents flat.
        val mapped = PitchMapper.map(
            frequencyHz = 98.0,
            preset = GuitarTunings.Standard,
            lockedStringIndex = 1
        )
        assertEquals(1, mapped.matchedStringIndex)
        assertEquals("A", mapped.noteName)
        assertEquals(2, mapped.octave)
        assertEquals(TuningStatus.FLAT, mapped.status)
        assertEquals(-200.0, mapped.centsOff, 2.0)
    }

    @Test
    fun `chromatic mode leaves matchedStringIndex null`() {
        val mapped = PitchMapper.map(
            frequencyHz = 261.63,
            preset = GuitarTunings.Chromatic,
            lockedStringIndex = null
        )
        assertNull(mapped.matchedStringIndex)
        assertEquals("C", mapped.noteName)
        assertEquals(4, mapped.octave)
    }

    @Test
    fun `folds missing-fundamental 2nd harmonic of bass strings to true open string`() {
        // 2nd harmonic of E2 (82.41 Hz) is E3 (164.81 Hz).
        val autoMapped = PitchMapper.map(
            frequencyHz = 164.81,
            preset = GuitarTunings.Standard,
            lockedStringIndex = null
        )
        assertEquals(0, autoMapped.matchedStringIndex)
        assertEquals("E", autoMapped.noteName)
        assertEquals(2, autoMapped.octave)
        assertEquals(TuningStatus.IN_TUNE, autoMapped.status)

        val lockedMapped = PitchMapper.map(
            frequencyHz = 164.81,
            preset = GuitarTunings.Standard,
            lockedStringIndex = 0
        )
        assertEquals(0, lockedMapped.matchedStringIndex)
        assertEquals("E", lockedMapped.noteName)
        assertEquals(2, lockedMapped.octave)
        assertEquals(TuningStatus.IN_TUNE, lockedMapped.status)

        // Real high E4 (329.63 Hz) must stay E4, not fold down.
        val highE = PitchMapper.map(
            frequencyHz = 329.63,
            preset = GuitarTunings.Standard,
            lockedStringIndex = null
        )
        assertEquals(5, highE.matchedStringIndex)
        assertEquals("E", highE.noteName)
        assertEquals(4, highE.octave)
        assertEquals(TuningStatus.IN_TUNE, highE.status)
    }
}
