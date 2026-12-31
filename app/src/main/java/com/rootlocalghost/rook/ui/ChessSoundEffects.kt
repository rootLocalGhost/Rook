package com.rootlocalghost.rook.ui

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

enum class ChessSound {
    MOVE,
    CAPTURE,
    CASTLE,
    CHECK,
    CHECKMATE,
    CLICK
}

/**
 * Lightweight offline PCM sound synthesizer for chess interactions.
 */
object ChessSoundEffects {
    private const val SAMPLE_RATE = 22_050
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    fun play(sound: ChessSound, enabled: Boolean = true) {
        if (!enabled) return
        scope.launch {
            try {
                val samples = synthesize(sound)
                val track = AudioTrack.Builder()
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
                    .setBufferSizeInBytes(samples.size * 2)
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .build()
                track.write(samples, 0, samples.size)
                track.play()
                val durationMs = (samples.size * 1000L / SAMPLE_RATE) + 40L
                Thread.sleep(durationMs)
                track.stop()
                track.release()
            } catch (_: Throwable) {
                // Ignore audio hardware failures on restricted devices.
            }
        }
    }

    private fun synthesize(sound: ChessSound): ShortArray = when (sound) {
        ChessSound.MOVE -> tone(durationMs = 55, startHz = 280.0, endHz = 180.0, volume = 0.25)
        ChessSound.CAPTURE -> tone(durationMs = 75, startHz = 220.0, endHz = 95.0, volume = 0.38)
        ChessSound.CASTLE -> concat(
            tone(durationMs = 45, startHz = 260.0, endHz = 180.0, volume = 0.24),
            tone(durationMs = 55, startHz = 320.0, endHz = 200.0, volume = 0.24)
        )
        ChessSound.CHECK -> tone(durationMs = 110, startHz = 560.0, endHz = 440.0, volume = 0.30)
        ChessSound.CHECKMATE -> concat(
            tone(durationMs = 110, startHz = 520.0, endHz = 390.0, volume = 0.32),
            tone(durationMs = 180, startHz = 390.0, endHz = 260.0, volume = 0.35)
        )
        ChessSound.CLICK -> tone(durationMs = 28, startHz = 620.0, endHz = 420.0, volume = 0.14)
    }

    private fun tone(
        durationMs: Int,
        startHz: Double,
        endHz: Double,
        volume: Double
    ): ShortArray {
        val count = (SAMPLE_RATE * durationMs) / 1000
        val out = ShortArray(count)
        var phase = 0.0
        for (i in 0 until count) {
            val t = i.toDouble() / count.toDouble()
            val freq = startHz + (endHz - startHz) * t
            phase += 2.0 * PI * freq / SAMPLE_RATE
            val env = exp(-t * 5.0)
            out[i] = (sin(phase) * env * volume * Short.MAX_VALUE).toInt().toShort()
        }
        return out
    }

    private fun concat(a: ShortArray, b: ShortArray): ShortArray = ShortArray(a.size + b.size).also {
        a.copyInto(it, 0)
        b.copyInto(it, a.size)
    }
}
