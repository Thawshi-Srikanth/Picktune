package com.thawshi.picktune.audio

import android.annotation.SuppressLint
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.isActive
import kotlin.math.max

/**
 * Streams overlapping 4096-sample mono float frames from the device microphone
 * at 44.1 kHz, updating every 1024 samples (~23 ms) for responsive tuning.
 */
class AudioCaptureEngine {

    @SuppressLint("MissingPermission")
    fun captureFrames(): Flow<FloatArray> = flow {
        val minBufBytes = AudioRecord.getMinBufferSize(
            SAMPLE_RATE,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_FLOAT
        )
        if (minBufBytes <= 0) {
            throw IllegalStateException("AudioRecord buffer size unavailable ($minBufBytes)")
        }

        val bufferSizeBytes = max(minBufBytes * 2, WINDOW_SIZE * Float.SIZE_BYTES)
        val audioRecord = createAudioRecord(bufferSizeBytes)
            ?: throw IllegalStateException("Unable to initialize microphone AudioRecord")

        val slidingWindow = FloatArray(WINDOW_SIZE)
        val hopBuffer = FloatArray(HOP_SIZE)
        var filledSamples = 0

        try {
            audioRecord.startRecording()
            if (audioRecord.recordingState != AudioRecord.RECORDSTATE_RECORDING) {
                throw IllegalStateException("Microphone recording failed to start")
            }

            while (currentCoroutineContext().isActive) {
                val readCount = audioRecord.read(
                    hopBuffer,
                    0,
                    HOP_SIZE,
                    AudioRecord.READ_BLOCKING
                )
                if (readCount < 0) {
                    throw IllegalStateException("AudioRecord read error: $readCount")
                }
                if (readCount == 0) continue

                if (readCount >= WINDOW_SIZE) {
                    System.arraycopy(
                        hopBuffer,
                        readCount - WINDOW_SIZE,
                        slidingWindow,
                        0,
                        WINDOW_SIZE
                    )
                    filledSamples = WINDOW_SIZE
                } else {
                    val keepCount = WINDOW_SIZE - readCount
                    System.arraycopy(slidingWindow, readCount, slidingWindow, 0, keepCount)
                    System.arraycopy(hopBuffer, 0, slidingWindow, keepCount, readCount)
                    filledSamples = minOf(WINDOW_SIZE, filledSamples + readCount)
                }

                if (filledSamples >= WINDOW_SIZE) {
                    emit(slidingWindow.copyOf())
                }
            }
        } finally {
            runCatching {
                if (audioRecord.recordingState == AudioRecord.RECORDSTATE_RECORDING) {
                    audioRecord.stop()
                }
            }
            runCatching {
                audioRecord.release()
            }
        }
    }.flowOn(Dispatchers.IO)

    @SuppressLint("MissingPermission")
    private fun createAudioRecord(bufferSizeBytes: Int): AudioRecord? {
        val sources = intArrayOf(
            MediaRecorder.AudioSource.VOICE_RECOGNITION,
            MediaRecorder.AudioSource.MIC,
            MediaRecorder.AudioSource.UNPROCESSED
        )
        for (source in sources) {
            val candidate = try {
                AudioRecord(
                    source,
                    SAMPLE_RATE,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_FLOAT,
                    bufferSizeBytes
                )
            } catch (_: SecurityException) {
                throw SecurityException("RECORD_AUDIO permission is required")
            } catch (_: IllegalArgumentException) {
                null
            }

            if (candidate != null) {
                if (candidate.state == AudioRecord.STATE_INITIALIZED) {
                    return candidate
                }
                candidate.release()
            }
        }
        return null
    }

    companion object {
        const val SAMPLE_RATE = 44100
        const val WINDOW_SIZE = 4096
        const val HOP_SIZE = 512
    }
}
