package com.example.core

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

private const val TAG = "SoundEngine"
private const val SAMPLE_RATE = 22050

enum class SoundCue {
    STARTUP_WAKE,
    OPTICAL_LOCK,
    FAST_PING,
    DEEP_PULSE,
    VERIFIED_OK,
    WARNING_TONE,
    ERROR_TONE,
    DISMISS,
}

/**
 * Original procedural acoustic feedback engine. Synthesizes brief, restrained
 * tonal transients locally without copyrighted or external audio assets.
 * Always honors Quiet / DND / Recording / Meeting modes and user toggles.
 */
class SoundEngine {
    suspend fun play(
        cue: SoundCue,
        soundEnabled: Boolean,
        presenceMode: PresenceMode,
    ) {
        if (!soundEnabled || presenceMode.suppressSpeech) return
        withContext(Dispatchers.Default) {
            try {
                val samples = synthesize(cue)
                val track = AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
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
                    .setBufferSizeInBytes(samples.size * 2)
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .build()

                try {
                    track.write(samples, 0, samples.size)
                    track.play()
                    val durationMs = (samples.size * 1000L) / SAMPLE_RATE
                    Thread.sleep(durationMs + 25L)
                } finally {
                    try {
                        track.stop()
                    } catch (_: Exception) {
                    }
                    track.release()
                }
            } catch (e: Exception) {
                Log.w(TAG, "Procedural sound cue $cue skipped: ${e.message}")
            }
        }
    }

    private fun synthesize(cue: SoundCue): ShortArray {
        val (durationMs, fStart, fEnd, harmonicRatio, amp) = when (cue) {
            SoundCue.STARTUP_WAKE -> ToneSpec(240, 220.0, 440.0, 1.5, 0.22)
            SoundCue.OPTICAL_LOCK -> ToneSpec(90, 620.0, 880.0, 2.0, 0.16)
            SoundCue.FAST_PING -> ToneSpec(75, 520.0, 660.0, 1.5, 0.14)
            SoundCue.DEEP_PULSE -> ToneSpec(280, 140.0, 290.0, 1.98, 0.24)
            SoundCue.VERIFIED_OK -> ToneSpec(160, 440.0, 659.25, 1.25, 0.18)
            SoundCue.WARNING_TONE -> ToneSpec(190, 390.0, 310.0, 1.4, 0.20)
            SoundCue.ERROR_TONE -> ToneSpec(220, 260.0, 180.0, 1.5, 0.22)
            SoundCue.DISMISS -> ToneSpec(80, 420.0, 240.0, 1.0, 0.12)
        }
        val count = (SAMPLE_RATE * durationMs) / 1000
        val buffer = ShortArray(count)
        var phase = 0.0
        for (i in 0 until count) {
            val t = i.toDouble() / count.toDouble()
            val freq = fStart + (fEnd - fStart) * t
            phase += (2.0 * PI * freq) / SAMPLE_RATE
            val attack = (i / (SAMPLE_RATE * 0.008)).coerceAtMost(1.0)
            val decay = exp(-3.2 * t)
            val env = attack * decay
            val wave = sin(phase) * 0.72 + sin(phase * harmonicRatio) * 0.28
            buffer[i] = (wave * env * amp * Short.MAX_VALUE).toInt()
                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
        return buffer
    }

    private data class ToneSpec(
        val durationMs: Int,
        val fStart: Double,
        val fEnd: Double,
        val harmonicRatio: Double,
        val amplitude: Double,
    )
}
