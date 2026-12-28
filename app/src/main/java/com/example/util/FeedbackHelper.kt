package com.example.util

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import com.example.data.FeedbackKind
import kotlin.concurrent.thread
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

class FeedbackHelper(private val context: Context) {
    private val sampleRate = 22050
    private val tapTone by lazy { buildTone(340.0, 95.0, 0.026, 0.14) }
    private val eqTone by lazy { buildTone(520.0, 260.0, 0.032, 0.16) }
    private val delTone by lazy { buildTone(210.0, 90.0, 0.028, 0.15) }

    fun trigger(kind: FeedbackKind, soundOn: Boolean) {
        vibrate(if (kind == FeedbackKind.EQ) 10L else 5L)
        if (!soundOn) return
        val pcm = when (kind) {
            FeedbackKind.TAP -> tapTone
            FeedbackKind.EQ -> eqTone
            FeedbackKind.DEL -> delTone
        }
        playPcm(pcm)
    }

    private fun vibrate(ms: Long) {
        try {
            val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                context.getSystemService(VibratorManager::class.java)?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            }
            if (vibrator?.hasVibrator() != true) return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator.vibrate(VibrationEffect.createOneShot(ms, VibrationEffect.DEFAULT_AMPLITUDE))
            } else {
                @Suppress("DEPRECATION")
                vibrator.vibrate(ms)
            }
        } catch (_: Exception) {
            // Ignore vibration restrictions
        }
    }

    private fun buildTone(startHz: Double, endHz: Double, durationSec: Double, amp: Double): ShortArray {
        val count = (sampleRate * durationSec).toInt().coerceAtLeast(1)
        val out = ShortArray(count)
        var phase = 0.0
        for (i in 0 until count) {
            val t = i.toDouble() / count
            val freq = startHz * Math.pow(endHz / startHz, t)
            phase += 2.0 * PI * freq / sampleRate
            val env = exp(-t * 4.5) * (1.0 - t)
            out[i] = (sin(phase) * env * amp * Short.MAX_VALUE).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
        return out
    }

    private fun playPcm(pcm: ShortArray) {
        thread(isDaemon = true) {
            try {
                val track = AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setSampleRate(sampleRate)
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build()
                    )
                    .setBufferSizeInBytes(pcm.size * 2)
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .build()
                track.write(pcm, 0, pcm.size)
                track.play()
                Thread.sleep(60)
                track.release()
            } catch (_: Exception) {
                // Ignore audio errors
            }
        }
    }
}
