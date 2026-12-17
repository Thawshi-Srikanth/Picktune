package com.thawshi.picktune.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.media.MediaPlayer
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import com.thawshi.picktune.R
import kotlin.coroutines.resume
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Plays real studio-recorded steel-string acoustic guitar samples via MediaPlayer
 * when tapping string buttons, and a crisp "Tlick" confirmation chime via AudioTrack.MODE_STREAM.
 */
class ReferenceTonePlayer(private val context: Context) {

    private var activeJob: Job? = null
    private var activeTrack: AudioTrack? = null
    private var activeMediaPlayer: MediaPlayer? = null
    private val lock = Any()

    fun playGuitarNote(
        midiNote: Int,
        fallbackFrequencyHz: Double,
        scope: CoroutineScope,
        onFinished: () -> Unit
    ) {
        val resId = MIDI_TO_RAW_RES[midiNote]
        if (resId != null) {
            playRawSample(resId = resId, midiNote = midiNote, scope = scope, onFinished = onFinished)
        } else {
            playSynthesized(
                scope = scope,
                tag = "pluck(${fallbackFrequencyHz.roundToInt()}Hz)",
                onFinished = onFinished
            ) {
                synthesizeGuitarPluck(fallbackFrequencyHz, durationMs = 1200)
            }
        }
    }

    fun playInTuneTlick(
        scope: CoroutineScope,
        onFinished: () -> Unit
    ) {
        playSynthesized(scope = scope, tag = "tlick", onFinished = onFinished) {
            synthesizeTlickSound(durationMs = 280)
        }
    }

    private fun playRawSample(
        resId: Int,
        midiNote: Int,
        scope: CoroutineScope,
        onFinished: () -> Unit
    ) {
        stop()

        activeJob = scope.launch {
            try {
                withContext(Dispatchers.IO) {
                    val player = MediaPlayer()
                    synchronized(lock) {
                        activeMediaPlayer = player
                    }

                    val attributes = AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build()
                    player.setAudioAttributes(attributes)

                    val afd = context.resources.openRawResourceFd(resId)
                    try {
                        player.setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
                    } finally {
                        afd.close()
                    }
                    player.prepare()
                    player.setVolume(1.0f, 1.0f)

                    withTimeoutOrNull(1800L) {
                        suspendCancellableCoroutine<Unit> { cont ->
                            player.setOnCompletionListener {
                                if (cont.isActive) cont.resume(Unit)
                            }
                            player.setOnErrorListener { _, what, extra ->
                                Log.e(TAG, "MediaPlayer error what=$what extra=$extra")
                                if (cont.isActive) cont.resume(Unit)
                                true
                            }
                            player.start()
                        }
                    }
                    Log.d(TAG, "Played real sample resId=$resId midi=$midiNote")
                }
            } catch (t: Throwable) {
                Log.e(TAG, "Sample playback error midi=$midiNote", t)
            } finally {
                releaseActiveMediaPlayer()
                onFinished()
            }
        }
    }

    private fun playSynthesized(
        scope: CoroutineScope,
        tag: String,
        onFinished: () -> Unit,
        generator: () -> ShortArray
    ) {
        stop()

        activeJob = scope.launch {
            try {
                val pcm = withContext(Dispatchers.Default) { generator() }
                withContext(Dispatchers.IO) {
                    val minBufBytes = AudioTrack.getMinBufferSize(
                        SAMPLE_RATE,
                        AudioFormat.CHANNEL_OUT_MONO,
                        AudioFormat.ENCODING_PCM_16BIT
                    ).coerceAtLeast(4096)
                    val bufferBytes = maxOf(minBufBytes * 2, 8192)

                    val attributes = AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build()
                    val format = AudioFormat.Builder()
                        .setSampleRate(SAMPLE_RATE)
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()

                    val track = AudioTrack.Builder()
                        .setAudioAttributes(attributes)
                        .setAudioFormat(format)
                        .setBufferSizeInBytes(bufferBytes)
                        .setTransferMode(AudioTrack.MODE_STREAM)
                        .build()

                    synchronized(lock) {
                        activeTrack = track
                    }

                    if (track.state != AudioTrack.STATE_INITIALIZED) {
                        Log.e(TAG, "AudioTrack init failed for $tag (state=${track.state})")
                        return@withContext
                    }

                    track.setVolume(AudioTrack.getMaxVolume())
                    track.play()

                    var offset = 0
                    var totalWritten = 0
                    val chunkSize = 2048
                    while (offset < pcm.size) {
                        val count = minOf(chunkSize, pcm.size - offset)
                        val written = track.write(pcm, offset, count, AudioTrack.WRITE_BLOCKING)
                        if (written <= 0) {
                            Log.w(TAG, "AudioTrack write stopped for $tag (written=$written)")
                            break
                        }
                        offset += written
                        totalWritten += written
                    }

                    val tailSilence = ShortArray(4410)
                    track.write(tailSilence, 0, tailSilence.size, AudioTrack.WRITE_BLOCKING)
                    Log.d(TAG, "Played $tag: state=${track.state}, written=$totalWritten/${pcm.size}")
                }
            } catch (t: Throwable) {
                Log.e(TAG, "Playback error for $tag", t)
            } finally {
                releaseActiveTrack()
                onFinished()
            }
        }
    }

    fun stop() {
        activeJob?.cancel()
        activeJob = null
        releaseActiveMediaPlayer()
        releaseActiveTrack()
    }

    fun release() {
        stop()
    }

    private fun releaseActiveMediaPlayer() {
        val player = synchronized(lock) {
            val p = activeMediaPlayer
            activeMediaPlayer = null
            p
        } ?: return

        runCatching {
            if (player.isPlaying) {
                player.stop()
            }
        }
        runCatching {
            player.release()
        }
    }

    private fun releaseActiveTrack() {
        val track = synchronized(lock) {
            val t = activeTrack
            activeTrack = null
            t
        } ?: return

        runCatching {
            if (track.playState == AudioTrack.PLAYSTATE_PLAYING) {
                track.pause()
                track.flush()
            }
            track.stop()
        }
        runCatching {
            track.release()
        }
    }

    private fun synthesizeGuitarPluck(frequencyHz: Double, durationMs: Int): ShortArray {
        val totalSamples = (SAMPLE_RATE * durationMs / 1000.0).roundToInt()
        val raw = DoubleArray(totalSamples)
        val attackSamples = (SAMPLE_RATE * 0.004).roundToInt().coerceAtLeast(1)
        val releaseSamples = (SAMPLE_RATE * 0.12).roundToInt().coerceAtLeast(1)

        val harmonicWeights = doubleArrayOf(0.85, 0.95, 0.68, 0.40, 0.25, 0.14)
        val harmonicDecays = doubleArrayOf(1.5, 2.2, 3.0, 4.2, 5.8, 7.6)

        var maxAbs = 1e-6
        for (i in 0 until totalSamples) {
            val t = i.toDouble() / SAMPLE_RATE
            var sum = 0.0
            for (h in harmonicWeights.indices) {
                val harmonicFreq = frequencyHz * (h + 1)
                if (harmonicFreq < SAMPLE_RATE * 0.45) {
                    val decay = exp(-harmonicDecays[h] * t)
                    sum += harmonicWeights[h] * decay * sin(2.0 * PI * harmonicFreq * t)
                }
            }

            var env = 1.0
            if (i < attackSamples) {
                env = i.toDouble() / attackSamples
            } else if (i > totalSamples - releaseSamples) {
                env = (totalSamples - i).toDouble() / releaseSamples
            }

            val sample = sum * env
            raw[i] = sample
            val absVal = abs(sample)
            if (absVal > maxAbs) maxAbs = absVal
        }

        val scale = (0.90 * Short.MAX_VALUE) / maxAbs
        return ShortArray(totalSamples) { i ->
            (raw[i] * scale)
                .roundToInt()
                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                .toShort()
        }
    }

    private fun synthesizeTlickSound(durationMs: Int): ShortArray {
        val totalSamples = (SAMPLE_RATE * durationMs / 1000.0).roundToInt()
        val raw = DoubleArray(totalSamples)
        val pingDelaySamples = (SAMPLE_RATE * 0.020).roundToInt()
        val attackSamples = (SAMPLE_RATE * 0.001).roundToInt().coerceAtLeast(1)
        val releaseSamples = (SAMPLE_RATE * 0.035).roundToInt().coerceAtLeast(1)

        var maxAbs = 1e-6
        for (i in 0 until totalSamples) {
            val t = i.toDouble() / SAMPLE_RATE

            val click = if (i < SAMPLE_RATE * 0.018) {
                exp(-240.0 * t) * (0.75 * sin(2.0 * PI * 1800.0 * t) + 0.65 * sin(2.0 * PI * 3200.0 * t))
            } else {
                0.0
            }

            val ping = if (i >= pingDelaySamples) {
                val tp = (i - pingDelaySamples).toDouble() / SAMPLE_RATE
                exp(-16.0 * tp) * (
                    0.85 * sin(2.0 * PI * 1046.50 * tp) +
                        0.55 * sin(2.0 * PI * 1567.98 * tp)
                    )
            } else {
                0.0
            }

            var fade = 1.0
            if (i < attackSamples) {
                fade = i.toDouble() / attackSamples
            } else if (i > totalSamples - releaseSamples) {
                fade = (totalSamples - i).toDouble() / releaseSamples
            }

            val sample = (click + ping) * fade
            raw[i] = sample
            val absVal = abs(sample)
            if (absVal > maxAbs) maxAbs = absVal
        }

        val scale = (0.90 * Short.MAX_VALUE) / maxAbs
        return ShortArray(totalSamples) { i ->
            (raw[i] * scale)
                .roundToInt()
                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                .toShort()
        }
    }

    companion object {
        private const val TAG = "TunerAudio"
        const val SAMPLE_RATE = 44100

        private val MIDI_TO_RAW_RES = mapOf(
            36 to R.raw.guitar_c2,
            38 to R.raw.guitar_d2,
            39 to R.raw.guitar_eb2,
            40 to R.raw.guitar_e2,
            43 to R.raw.guitar_g2,
            44 to R.raw.guitar_ab2,
            45 to R.raw.guitar_a2,
            48 to R.raw.guitar_c3,
            49 to R.raw.guitar_db3,
            50 to R.raw.guitar_d3,
            53 to R.raw.guitar_f3,
            54 to R.raw.guitar_gb3,
            55 to R.raw.guitar_g3,
            57 to R.raw.guitar_a3,
            58 to R.raw.guitar_bb3,
            59 to R.raw.guitar_b3,
            62 to R.raw.guitar_d4,
            63 to R.raw.guitar_eb4,
            64 to R.raw.guitar_e4
        )
    }
}
