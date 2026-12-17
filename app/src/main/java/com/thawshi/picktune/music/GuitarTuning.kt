package com.thawshi.picktune.music

import kotlin.math.pow

data class GuitarString(
    val stringNumber: Int,
    val noteName: String,
    val octave: Int,
    val midiNote: Int
) {
    val displayLabel: String
        get() = "$noteName$octave"

    fun frequencyHz(a4Hz: Double = 440.0): Double {
        return a4Hz * 2.0.pow((midiNote - 69) / 12.0)
    }
}

data class TuningPreset(
    val id: String,
    val name: String,
    val subtitle: String,
    val strings: List<GuitarString>,
    val isChromatic: Boolean = false
)

object GuitarTunings {
    val Standard = TuningPreset(
        id = "standard",
        name = "Standard",
        subtitle = "E2  A2  D3  G3  B3  E4",
        strings = listOf(
            GuitarString(6, "E", 2, 40),
            GuitarString(5, "A", 2, 45),
            GuitarString(4, "D", 3, 50),
            GuitarString(3, "G", 3, 55),
            GuitarString(2, "B", 3, 59),
            GuitarString(1, "E", 4, 64)
        )
    )

    val DropD = TuningPreset(
        id = "drop_d",
        name = "Drop D",
        subtitle = "D2  A2  D3  G3  B3  E4",
        strings = listOf(
            GuitarString(6, "D", 2, 38),
            GuitarString(5, "A", 2, 45),
            GuitarString(4, "D", 3, 50),
            GuitarString(3, "G", 3, 55),
            GuitarString(2, "B", 3, 59),
            GuitarString(1, "E", 4, 64)
        )
    )

    val HalfStepDown = TuningPreset(
        id = "half_step_down",
        name = "Half-Step Down",
        subtitle = "Eb2  Ab2  Db3  Gb3  Bb3  Eb4",
        strings = listOf(
            GuitarString(6, "Eb", 2, 39),
            GuitarString(5, "Ab", 2, 44),
            GuitarString(4, "Db", 3, 49),
            GuitarString(3, "Gb", 3, 54),
            GuitarString(2, "Bb", 3, 58),
            GuitarString(1, "Eb", 4, 63)
        )
    )

    val DStandard = TuningPreset(
        id = "d_standard",
        name = "D Standard",
        subtitle = "D2  G2  C3  F3  A3  D4",
        strings = listOf(
            GuitarString(6, "D", 2, 38),
            GuitarString(5, "G", 2, 43),
            GuitarString(4, "C", 3, 48),
            GuitarString(3, "F", 3, 53),
            GuitarString(2, "A", 3, 57),
            GuitarString(1, "D", 4, 62)
        )
    )

    val OpenG = TuningPreset(
        id = "open_g",
        name = "Open G",
        subtitle = "D2  G2  D3  G3  B3  D4",
        strings = listOf(
            GuitarString(6, "D", 2, 38),
            GuitarString(5, "G", 2, 43),
            GuitarString(4, "D", 3, 50),
            GuitarString(3, "G", 3, 55),
            GuitarString(2, "B", 3, 59),
            GuitarString(1, "D", 4, 62)
        )
    )

    val Dadgad = TuningPreset(
        id = "dadgad",
        name = "DADGAD",
        subtitle = "D2  A2  D3  G3  A3  D4",
        strings = listOf(
            GuitarString(6, "D", 2, 38),
            GuitarString(5, "A", 2, 45),
            GuitarString(4, "D", 3, 50),
            GuitarString(3, "G", 3, 55),
            GuitarString(2, "A", 3, 57),
            GuitarString(1, "D", 4, 62)
        )
    )

    val DropC = TuningPreset(
        id = "drop_c",
        name = "Drop C",
        subtitle = "C2  G2  C3  F3  A3  D4",
        strings = listOf(
            GuitarString(6, "C", 2, 36),
            GuitarString(5, "G", 2, 43),
            GuitarString(4, "C", 3, 48),
            GuitarString(3, "F", 3, 53),
            GuitarString(2, "A", 3, 57),
            GuitarString(1, "D", 4, 62)
        )
    )

    val Chromatic = TuningPreset(
        id = "chromatic",
        name = "Chromatic",
        subtitle = "All 12 Notes",
        strings = emptyList(),
        isChromatic = true
    )

    val presets: List<TuningPreset> = listOf(
        Standard,
        DropD,
        HalfStepDown,
        DStandard,
        OpenG,
        Dadgad,
        DropC,
        Chromatic
    )
}
