package com.thawshi.picktune.music

import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.roundToInt

enum class TuningStatus {
    FLAT,
    IN_TUNE,
    SHARP
}

data class MappedPitch(
    val detectedFrequencyHz: Double,
    val targetFrequencyHz: Double,
    val noteName: String,
    val octave: Int,
    val targetMidi: Int,
    val centsOff: Double,
    val status: TuningStatus,
    val matchedStringIndex: Int?
)

object PitchMapper {
    const val IN_TUNE_THRESHOLD_CENTS = 6.0
    private const val AUTO_STRING_SNAP_SEMITONES = 2.5

    private val NOTE_NAMES = arrayOf(
        "C", "C#", "D", "D#", "E", "F", "F#", "G", "G#", "A", "A#", "B"
    )
    private val LN_2 = ln(2.0)

    fun frequencyToMidi(frequencyHz: Double, a4Hz: Double = 440.0): Double {
        require(frequencyHz > 0.0) { "frequencyHz must be positive" }
        require(a4Hz > 0.0) { "a4Hz must be positive" }
        return 69.0 + 12.0 * (ln(frequencyHz / a4Hz) / LN_2)
    }

    fun midiToFrequency(midiNote: Int, a4Hz: Double = 440.0): Double {
        require(a4Hz > 0.0) { "a4Hz must be positive" }
        return a4Hz * 2.0.pow((midiNote - 69) / 12.0)
    }

    fun midiToNoteAndOctave(midiNote: Int): Pair<String, Int> {
        val noteIndex = ((midiNote % 12) + 12) % 12
        val octave = floor(midiNote / 12.0).toInt() - 1
        return NOTE_NAMES[noteIndex] to octave
    }

    fun map(
        frequencyHz: Double,
        preset: TuningPreset,
        lockedStringIndex: Int?,
        a4Hz: Double = 440.0
    ): MappedPitch {
        val exactMidi = frequencyToMidi(frequencyHz, a4Hz)

        if (!preset.isChromatic && preset.strings.isNotEmpty()) {
            if (lockedStringIndex != null && lockedStringIndex in preset.strings.indices) {
                val target = preset.strings[lockedStringIndex]
                // Missing-fundamental octave folding if phone mic only passes 2nd harmonic of bass string.
                val foldOctave = abs(exactMidi - target.midiNote) > 6.0 &&
                    abs((exactMidi - 12.0) - target.midiNote) <= 1.2
                val adjustedMidi = if (foldOctave) exactMidi - 12.0 else exactMidi
                val adjustedFreq = if (foldOctave) frequencyHz / 2.0 else frequencyHz

                return buildMappedPitch(
                    detectedFrequencyHz = adjustedFreq,
                    exactMidi = adjustedMidi,
                    targetMidi = target.midiNote,
                    noteName = target.noteName,
                    octave = target.octave,
                    matchedStringIndex = lockedStringIndex,
                    a4Hz = a4Hz
                )
            }

            var bestIdx = 0
            var bestDistance = Double.MAX_VALUE
            preset.strings.forEachIndexed { index, guitarString ->
                val dist = abs(exactMidi - guitarString.midiNote)
                if (dist < bestDistance) {
                    bestDistance = dist
                    bestIdx = index
                }
            }

            // If detected pitch is far from all open strings, check if it's the 2nd harmonic
            // (exactMidi - 12) of an open bass string (e.g., E3 -> E2, A3 -> A2, D4 -> D3).
            if (bestDistance > 1.5) {
                var foldedIdx = -1
                var foldedDist = Double.MAX_VALUE
                val foldedMidi = exactMidi - 12.0
                preset.strings.forEachIndexed { index, guitarString ->
                    val dist = abs(foldedMidi - guitarString.midiNote)
                    if (dist < foldedDist) {
                        foldedDist = dist
                        foldedIdx = index
                    }
                }
                if (foldedIdx != -1 && foldedDist <= 1.0) {
                    val target = preset.strings[foldedIdx]
                    return buildMappedPitch(
                        detectedFrequencyHz = frequencyHz / 2.0,
                        exactMidi = foldedMidi,
                        targetMidi = target.midiNote,
                        noteName = target.noteName,
                        octave = target.octave,
                        matchedStringIndex = foldedIdx,
                        a4Hz = a4Hz
                    )
                }
            }

            if (bestDistance <= AUTO_STRING_SNAP_SEMITONES) {
                val target = preset.strings[bestIdx]
                return buildMappedPitch(
                    detectedFrequencyHz = frequencyHz,
                    exactMidi = exactMidi,
                    targetMidi = target.midiNote,
                    noteName = target.noteName,
                    octave = target.octave,
                    matchedStringIndex = bestIdx,
                    a4Hz = a4Hz
                )
            }
        }

        val nearestMidi = exactMidi.roundToInt()
        val (noteName, octave) = midiToNoteAndOctave(nearestMidi)
        return buildMappedPitch(
            detectedFrequencyHz = frequencyHz,
            exactMidi = exactMidi,
            targetMidi = nearestMidi,
            noteName = noteName,
            octave = octave,
            matchedStringIndex = null,
            a4Hz = a4Hz
        )
    }

    private fun buildMappedPitch(
        detectedFrequencyHz: Double,
        exactMidi: Double,
        targetMidi: Int,
        noteName: String,
        octave: Int,
        matchedStringIndex: Int?,
        a4Hz: Double
    ): MappedPitch {
        val centsOff = (exactMidi - targetMidi) * 100.0
        val status = when {
            centsOff < -IN_TUNE_THRESHOLD_CENTS -> TuningStatus.FLAT
            centsOff > IN_TUNE_THRESHOLD_CENTS -> TuningStatus.SHARP
            else -> TuningStatus.IN_TUNE
        }
        return MappedPitch(
            detectedFrequencyHz = detectedFrequencyHz,
            targetFrequencyHz = midiToFrequency(targetMidi, a4Hz),
            noteName = noteName,
            octave = octave,
            targetMidi = targetMidi,
            centsOff = centsOff,
            status = status,
            matchedStringIndex = matchedStringIndex
        )
    }
}
