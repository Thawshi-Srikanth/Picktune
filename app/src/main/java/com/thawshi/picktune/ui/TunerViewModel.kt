package com.thawshi.picktune.ui

import android.app.Application
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.thawshi.picktune.audio.AudioCaptureEngine
import com.thawshi.picktune.audio.ReferenceTonePlayer
import com.thawshi.picktune.dsp.GuitarSignalFilter
import com.thawshi.picktune.dsp.PitchSmoother
import com.thawshi.picktune.dsp.YinPitchDetector
import com.thawshi.picktune.music.GuitarTunings
import com.thawshi.picktune.music.MappedPitch
import com.thawshi.picktune.music.PitchMapper
import com.thawshi.picktune.music.TuningPreset
import com.thawshi.picktune.music.TuningStatus
import kotlin.math.abs

data class TrailSample(
    val normalizedOffset: Float,
    val amplitude: Float,
    val status: TuningStatus?
)

data class TunerUiState(
    val isListening: Boolean = false,
    val hasMicPermission: Boolean = false,
    val selectedPreset: TuningPreset = GuitarTunings.Standard,
    val isAutoMode: Boolean = true,
    val lockedStringIndex: Int? = null,
    val a4ReferenceHz: Double = 440.0,
    val detectedPitch: MappedPitch? = null,
    val isSignalActive: Boolean = false,
    val rmsLevel: Float = 0f,
    val verticalTrail: List<TrailSample> = emptyList(),
    val inTuneProgress: Float = 0f,
    val isInTuneConfirmed: Boolean = false,
    val tunedStringIndices: Set<Int> = emptySet(),
    val playingStringIndex: Int? = null,
    val isPlayingChime: Boolean = false,
    val errorMessage: String? = null
)

class TunerViewModel(application: Application) : AndroidViewModel(application) {

    private val audioCaptureEngine = AudioCaptureEngine()
    private val pitchDetector = YinPitchDetector()
    private val guitarSignalFilter = GuitarSignalFilter()
    private val pitchSmoother = PitchSmoother()
    private val referenceTonePlayer = ReferenceTonePlayer(application.applicationContext)

    private val _uiState = MutableStateFlow(TunerUiState())
    val uiState: StateFlow<TunerUiState> = _uiState.asStateFlow()

    private var listeningJob: Job? = null
    private var playbackControlJob: Job? = null
    private var isScreenStarted: Boolean = false
    private var lastValidPitchMs: Long = 0L
    private var toneRequestId: Long = 0L
    private var inTuneStartMs: Long = 0L
    private var inTuneStringIdx: Int? = null
    private var inTuneGraceFrames: Int = 0
    private var lastChimedStringIdx: Int? = null

    fun onScreenStarted() {
        isScreenStarted = true
        if (_uiState.value.hasMicPermission &&
            _uiState.value.playingStringIndex == null &&
            !_uiState.value.isPlayingChime
        ) {
            startListening()
        }
    }

    fun onScreenStopped() {
        isScreenStarted = false
        stopListening()
    }

    fun onPermissionChanged(granted: Boolean) {
        _uiState.update { it.copy(hasMicPermission = granted, errorMessage = null) }
        if (granted) {
            if (isScreenStarted &&
                _uiState.value.playingStringIndex == null &&
                !_uiState.value.isPlayingChime
            ) {
                startListening()
            }
        } else {
            stopListening()
        }
    }

    fun startListening() {
        if (!_uiState.value.hasMicPermission || listeningJob?.isActive == true) return

        _uiState.update { it.copy(isListening = true, errorMessage = null) }
        listeningJob = viewModelScope.launch {
            audioCaptureEngine.captureFrames()
                .catch { error ->
                    _uiState.update {
                        it.copy(
                            isListening = false,
                            isSignalActive = false,
                            rmsLevel = 0f,
                            verticalTrail = emptyList(),
                            errorMessage = error.message ?: "Microphone capture failed"
                        )
                    }
                }
                .collect { frame ->
                    processAudioFrame(frame)
                }
        }
    }

    fun stopListening() {
        listeningJob?.cancel()
        listeningJob = null
        guitarSignalFilter.reset()
        pitchSmoother.reset()
        resetInTuneTracker()
        lastChimedStringIdx = null
        _uiState.update {
            it.copy(
                isListening = false,
                isSignalActive = false,
                rmsLevel = 0f,
                verticalTrail = emptyList(),
                inTuneProgress = 0f,
                isInTuneConfirmed = false
            )
        }
    }

    fun selectPreset(preset: TuningPreset) {
        guitarSignalFilter.reset()
        pitchSmoother.reset()
        resetInTuneTracker()
        lastChimedStringIdx = null
        _uiState.update { state ->
            state.copy(
                selectedPreset = preset,
                isAutoMode = true,
                lockedStringIndex = null,
                detectedPitch = null,
                isSignalActive = false,
                verticalTrail = emptyList(),
                inTuneProgress = 0f,
                isInTuneConfirmed = false,
                tunedStringIndices = emptySet()
            )
        }
    }

    fun toggleAutoMode() {
        guitarSignalFilter.reset()
        pitchSmoother.reset()
        resetInTuneTracker()
        lastChimedStringIdx = null
        _uiState.update { state ->
            if (state.selectedPreset.isChromatic) return@update state
            val nextAuto = !state.isAutoMode
            val nextLocked = if (nextAuto) {
                null
            } else {
                state.lockedStringIndex ?: state.detectedPitch?.matchedStringIndex ?: 0
            }
            state.copy(
                isAutoMode = nextAuto,
                lockedStringIndex = nextLocked,
                inTuneProgress = 0f,
                isInTuneConfirmed = false
            )
        }
    }

    fun selectString(index: Int) {
        val strings = _uiState.value.selectedPreset.strings
        if (index !in strings.indices) return

        guitarSignalFilter.reset()
        pitchSmoother.reset()
        resetInTuneTracker()
        lastChimedStringIdx = null
        _uiState.update { state ->
            if (state.isAutoMode) {
                state.copy(
                    lockedStringIndex = null,
                    verticalTrail = emptyList(),
                    inTuneProgress = 0f,
                    isInTuneConfirmed = false
                )
            } else {
                state.copy(
                    lockedStringIndex = index,
                    verticalTrail = emptyList(),
                    inTuneProgress = 0f,
                    isInTuneConfirmed = false
                )
            }
        }
        playReferenceTone(stringIndex = index)
    }

    fun playReferenceTone(stringIndex: Int) {
        val state = _uiState.value
        val strings = state.selectedPreset.strings
        if (stringIndex !in strings.indices) return

        val targetString = strings[stringIndex]
        val requestId = ++toneRequestId
        val freqHz = targetString.frequencyHz(state.a4ReferenceHz)
        guitarSignalFilter.reset()
        pitchSmoother.reset()
        resetInTuneTracker()

        _uiState.update {
            it.copy(
                playingStringIndex = stringIndex,
                isPlayingChime = false,
                isSignalActive = false,
                verticalTrail = emptyList()
            )
        }

        playbackControlJob?.cancel()
        playbackControlJob = viewModelScope.launch {
            pauseListeningForPlayback()
            referenceTonePlayer.playGuitarNote(
                midiNote = targetString.midiNote,
                fallbackFrequencyHz = freqHz,
                scope = viewModelScope
            ) {
                _uiState.update { current ->
                    if (toneRequestId == requestId) {
                        current.copy(playingStringIndex = null)
                    } else {
                        current
                    }
                }
                if (toneRequestId == requestId) {
                    resumeListeningIfActive()
                }
            }
        }
    }

    private suspend fun pauseListeningForPlayback() {
        val job = listeningJob
        listeningJob = null
        job?.cancelAndJoin()
        guitarSignalFilter.reset()
        pitchSmoother.reset()
        _uiState.update { it.copy(isListening = false, rmsLevel = 0f) }
    }

    private fun resumeListeningIfActive() {
        if (isScreenStarted &&
            _uiState.value.hasMicPermission &&
            _uiState.value.playingStringIndex == null &&
            !_uiState.value.isPlayingChime
        ) {
            startListening()
        }
    }

    private suspend fun processAudioFrame(frame: FloatArray) {
        val currentState = _uiState.value
        if (currentState.playingStringIndex != null || currentState.isPlayingChime) {
            return
        }

        val activeRmsGate = if (guitarSignalFilter.isTrackingGuitar) {
            SUSTAIN_RMS_GATE
        } else {
            WAKE_RMS_GATE
        }
        val result = withContext(Dispatchers.Default) {
            pitchDetector.detect(frame, rmsGateOverride = activeRmsGate)
        }
        val normalizedRms = (result.rmsLevel * 8.0).toFloat().coerceIn(0f, 1f)
        val nowMs = System.currentTimeMillis()

        val (minAllowedHz, maxAllowedHz) = allowedFrequencyRange(
            preset = currentState.selectedPreset,
            a4Hz = currentState.a4ReferenceHz
        )
        val acceptedFreq = guitarSignalFilter.accept(
            result = result,
            minAllowedHz = minAllowedHz,
            maxAllowedHz = maxAllowedHz
        )

        if (acceptedFreq != null) {
            val smoothedFreq = pitchSmoother.smooth(acceptedFreq)
            val lockedIdx = if (currentState.isAutoMode) null else currentState.lockedStringIndex
            val mapped = PitchMapper.map(
                frequencyHz = smoothedFreq,
                preset = currentState.selectedPreset,
                lockedStringIndex = lockedIdx,
                a4Hz = currentState.a4ReferenceHz
            )
            lastValidPitchMs = nowMs

            Log.d(
                TAG_PITCH,
                "raw=${"%.2f".format(result.frequencyHz)}Hz conf=${"%.2f".format(result.confidence)} -> ${mapped.noteName}${mapped.octave} cents=${"%.1f".format(mapped.centsOff)} (${mapped.status})"
            )

            val matchedIdx = mapped.matchedStringIndex
            if (lastChimedStringIdx != null &&
                (matchedIdx != lastChimedStringIdx || abs(mapped.centsOff) > 15.0)
            ) {
                lastChimedStringIdx = null
            }

            var triggerTlickForIdx: Int? = null
            var holdProgress = 0f
            var confirmed = false

            if (mapped.status == TuningStatus.IN_TUNE && matchedIdx != null) {
                inTuneGraceFrames = 0
                if (lastChimedStringIdx == matchedIdx) {
                    holdProgress = 1f
                    confirmed = true
                } else if (inTuneStringIdx == matchedIdx) {
                    val elapsed = nowMs - inTuneStartMs
                    holdProgress = (elapsed.toFloat() / IN_TUNE_HOLD_MS).coerceIn(0f, 1f)
                    if (elapsed >= IN_TUNE_HOLD_MS) {
                        triggerTlickForIdx = matchedIdx
                        holdProgress = 1f
                        confirmed = true
                    }
                } else {
                    inTuneStringIdx = matchedIdx
                    inTuneStartMs = nowMs
                    holdProgress = 0f
                    confirmed = false
                }
            } else if (
                inTuneStringIdx != null &&
                inTuneStringIdx == matchedIdx &&
                abs(mapped.centsOff) <= 8.0 &&
                inTuneGraceFrames < 4
            ) {
                inTuneGraceFrames++
                holdProgress = ((nowMs - inTuneStartMs).toFloat() / IN_TUNE_HOLD_MS).coerceIn(0f, 1f)
                confirmed = lastChimedStringIdx == matchedIdx
            } else {
                resetInTuneTracker()
            }

            val newTrailSample = TrailSample(
                normalizedOffset = (mapped.centsOff / 50.0).toFloat().coerceIn(-1f, 1f),
                amplitude = normalizedRms.coerceIn(0.25f, 1f),
                status = mapped.status
            )

            _uiState.update { state ->
                val updatedTrail = prependTrailSample(state.verticalTrail, newTrailSample)
                val updatedTuned = if (triggerTlickForIdx != null) {
                    state.tunedStringIndices + triggerTlickForIdx
                } else {
                    state.tunedStringIndices
                }
                state.copy(
                    detectedPitch = mapped,
                    isSignalActive = true,
                    rmsLevel = normalizedRms,
                    verticalTrail = updatedTrail,
                    inTuneProgress = holdProgress,
                    isInTuneConfirmed = confirmed,
                    tunedStringIndices = updatedTuned
                )
            }

            if (triggerTlickForIdx != null) {
                lastChimedStringIdx = triggerTlickForIdx
                triggerInTuneTlick()
            }
        } else {
            resetInTuneTracker()
            val elapsedMs = nowMs - lastValidPitchMs
            if (elapsedMs > CHIME_RESET_DELAY_MS) {
                lastChimedStringIdx = null
            }

            // During brief quiet sustain gaps, keep scrolling at the real pitch offset (never 0f).
            _uiState.update { state ->
                when {
                    state.detectedPitch == null -> state.copy(
                        isSignalActive = false,
                        rmsLevel = normalizedRms,
                        verticalTrail = emptyList()
                    )
                    elapsedMs > PITCH_CLEAR_DELAY_MS -> {
                        pitchSmoother.reset()
                        state.copy(
                            detectedPitch = null,
                            isSignalActive = false,
                            rmsLevel = normalizedRms,
                            verticalTrail = emptyList(),
                            inTuneProgress = 0f,
                            isInTuneConfirmed = false
                        )
                    }
                    elapsedMs > SIGNAL_IDLE_DELAY_MS -> state.copy(
                        isSignalActive = false,
                        rmsLevel = normalizedRms
                    )
                    else -> {
                        val lastOffset = state.verticalTrail.firstOrNull()?.normalizedOffset
                            ?: (state.detectedPitch.centsOff / 50.0).toFloat().coerceIn(-1f, 1f)
                        val sustainSample = TrailSample(
                            normalizedOffset = lastOffset,
                            amplitude = normalizedRms.coerceIn(0.15f, 1f),
                            status = state.detectedPitch.status
                        )
                        state.copy(
                            rmsLevel = normalizedRms,
                            verticalTrail = prependTrailSample(state.verticalTrail, sustainSample)
                        )
                    }
                }
            }
        }
    }

    private fun triggerInTuneTlick() {
        val requestId = ++toneRequestId
        guitarSignalFilter.reset()
        pitchSmoother.reset()
        _uiState.update { it.copy(isPlayingChime = true) }

        playbackControlJob?.cancel()
        playbackControlJob = viewModelScope.launch {
            pauseListeningForPlayback()
            referenceTonePlayer.playInTuneTlick(scope = viewModelScope) {
                _uiState.update { current ->
                    if (toneRequestId == requestId) {
                        current.copy(isPlayingChime = false)
                    } else {
                        current
                    }
                }
                if (toneRequestId == requestId) {
                    resumeListeningIfActive()
                }
            }
        }
    }

    private fun resetInTuneTracker() {
        inTuneStartMs = 0L
        inTuneStringIdx = null
        inTuneGraceFrames = 0
    }

    private fun allowedFrequencyRange(preset: TuningPreset, a4Hz: Double): Pair<Double, Double> {
        if (preset.isChromatic || preset.strings.isEmpty()) {
            return 55.0 to 1200.0
        }
        val minMidi = preset.strings.minOf { it.midiNote }
        val maxMidi = preset.strings.maxOf { it.midiNote }
        val minHz = PitchMapper.midiToFrequency(minMidi - 5, a4Hz)
        // Allow up to 2nd harmonic of the highest open string so missing-fundamental
        // octave folding can catch 2nd-harmonic bass strings too.
        val maxHz = PitchMapper.midiToFrequency(maxMidi + 5, a4Hz)
        return minHz to maxHz
    }

    private fun prependTrailSample(
        current: List<TrailSample>,
        sample: TrailSample
    ): List<TrailSample> {
        val next = ArrayList<TrailSample>(minOf(current.size + 1, MAX_TRAIL_SAMPLES))
        next.add(sample)
        val copyCount = minOf(current.size, MAX_TRAIL_SAMPLES - 1)
        for (i in 0 until copyCount) {
            next.add(current[i])
        }
        return next
    }

    override fun onCleared() {
        super.onCleared()
        playbackControlJob?.cancel()
        stopListening()
        referenceTonePlayer.release()
    }

    private companion object {
        const val TAG_PITCH = "TunerPitch"
        const val WAKE_RMS_GATE = 0.0065
        const val SUSTAIN_RMS_GATE = 0.0018
        const val SIGNAL_IDLE_DELAY_MS = 900L
        const val PITCH_CLEAR_DELAY_MS = 2800L
        const val CHIME_RESET_DELAY_MS = 1800L
        const val IN_TUNE_HOLD_MS = 950L
        const val MAX_TRAIL_SAMPLES = 36
    }
}
