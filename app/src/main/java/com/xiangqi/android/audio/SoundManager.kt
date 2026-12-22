package com.xiangqi.android.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

enum class SoundEffect {
    MOVE,
    CAPTURE,
    CHECK,
    WIN,
    LOSS
}

class SoundManager {
    companion object {
        private const val SAMPLE_RATE = 22050
    }

    @Volatile
    var enabled: Boolean = true

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val movePcm: ShortArray by lazy { synthesizeWoodTap(freqStart = 185.0, freqEnd = 95.0, durationMs = 55, gain = 0.65) }
    private val capturePcm: ShortArray by lazy { synthesizeWoodTap(freqStart = 280.0, freqEnd = 115.0, durationMs = 80, gain = 0.85) }
    private val checkPcm: ShortArray by lazy { synthesizeChime(doubleArrayOf(784.0, 1174.66), durationMs = 230, gain = 0.55) }
    private val winPcm: ShortArray by lazy { synthesizeArpeggio(doubleArrayOf(523.25, 659.25, 783.99, 1046.5), noteMs = 95, gain = 0.5) }
    private val lossPcm: ShortArray by lazy { synthesizeArpeggio(doubleArrayOf(440.0, 392.0, 329.63), noteMs = 120, gain = 0.45) }

    fun play(effect: SoundEffect) {
        if (!enabled) return
        val samples = when (effect) {
            SoundEffect.MOVE -> movePcm
            SoundEffect.CAPTURE -> capturePcm
            SoundEffect.CHECK -> checkPcm
            SoundEffect.WIN -> winPcm
            SoundEffect.LOSS -> lossPcm
        }
        scope.launch {
            playPcm(samples)
        }
    }

    private fun playPcm(samples: ShortArray) {
        var track: AudioTrack? = null
        try {
            val byteSize = samples.size * 2
            track = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_GAME)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(SAMPLE_RATE)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setTransferMode(AudioTrack.MODE_STATIC)
                .setBufferSizeInBytes(byteSize)
                .build()
            track.write(samples, 0, samples.size)
            track.play()
            val sleepMs = (samples.size * 1000L) / SAMPLE_RATE + 40L
            Thread.sleep(sleepMs)
        } catch (_: Throwable) {
            // Gracefully ignore audio errors on headless or muted environments
        } finally {
            try {
                track?.stop()
            } catch (_: Throwable) {
            }
            try {
                track?.release()
            } catch (_: Throwable) {
            }
        }
    }

    private fun synthesizeWoodTap(
        freqStart: Double,
        freqEnd: Double,
        durationMs: Int,
        gain: Double
    ): ShortArray {
        val count = (SAMPLE_RATE * durationMs) / 1000
        val out = ShortArray(count)
        var phase = 0.0
        for (i in 0 until count) {
            val t = i.toDouble() / SAMPLE_RATE
            val progress = i.toDouble() / count
            val freq = freqStart + (freqEnd - freqStart) * progress
            phase += 2.0 * PI * freq / SAMPLE_RATE
            val envelope = exp(-progress * 6.5)
            val transient = if (i < count / 8) exp(-i.toDouble() / (count / 24.0)) * 0.45 else 0.0
            val sample = (sin(phase) * 0.8 + sin(phase * 2.3) * 0.2 + transient) * envelope * gain
            out[i] = (sample.coerceIn(-1.0, 1.0) * Short.MAX_VALUE).toInt().toShort()
        }
        return out
    }

    private fun synthesizeChime(freqs: DoubleArray, durationMs: Int, gain: Double): ShortArray {
        val count = (SAMPLE_RATE * durationMs) / 1000
        val out = ShortArray(count)
        for (i in 0 until count) {
            val t = i.toDouble() / SAMPLE_RATE
            val progress = i.toDouble() / count
            val attack = (i.toDouble() / (SAMPLE_RATE * 0.008)).coerceAtMost(1.0)
            val env = attack * exp(-progress * 4.5)
            var sum = 0.0
            for (f in freqs) {
                sum += sin(2.0 * PI * f * t)
            }
            val sample = (sum / freqs.size) * env * gain
            out[i] = (sample.coerceIn(-1.0, 1.0) * Short.MAX_VALUE).toInt().toShort()
        }
        return out
    }

    private fun synthesizeArpeggio(freqs: DoubleArray, noteMs: Int, gain: Double): ShortArray {
        val noteSamples = (SAMPLE_RATE * noteMs) / 1000
        val total = noteSamples * freqs.size
        val out = ShortArray(total)
        for ((idx, f) in freqs.withIndex()) {
            val offset = idx * noteSamples
            for (i in 0 until noteSamples) {
                val t = i.toDouble() / SAMPLE_RATE
                val progress = i.toDouble() / noteSamples
                val attack = (i.toDouble() / (SAMPLE_RATE * 0.006)).coerceAtMost(1.0)
                val env = attack * exp(-progress * 3.8)
                val wave = (sin(2.0 * PI * f * t) * 0.75 + sin(2.0 * PI * f * 2.0 * t) * 0.25)
                val sample = wave * env * gain
                out[offset + i] = (sample.coerceIn(-1.0, 1.0) * Short.MAX_VALUE).toInt().toShort()
            }
        }
        return out
    }

    fun release() {
        scope.cancel()
    }
}
