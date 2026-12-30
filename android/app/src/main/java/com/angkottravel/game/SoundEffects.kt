package com.angkottravel.game

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlin.concurrent.thread
import kotlin.math.PI
import kotlin.math.sin

object SoundEffects {
    @Volatile
    var muted: Boolean = false

    private const val SAMPLE_RATE = 22050

    private fun playTone(freqHz: Double, durationMs: Int, volume: Double = 0.25) {
        if (muted) return
        thread(isDaemon = true) {
            try {
                val numSamples = (SAMPLE_RATE * durationMs) / 1000
                val buffer = ShortArray(numSamples)
                for (i in 0 until numSamples) {
                    val env = 1.0 - (i.toDouble() / numSamples)
                    val sample = sin(2.0 * PI * i * freqHz / SAMPLE_RATE) * volume * env
                    buffer[i] = (sample * Short.MAX_VALUE).toInt().toShort()
                }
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
                    .setBufferSizeInBytes(buffer.size * 2)
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .build()
                track.write(buffer, 0, buffer.size)
                track.play()
                Thread.sleep(durationMs.toLong() + 30L)
                track.release()
            } catch (_: Exception) {
            }
        }
    }

    fun horn(telolet: Boolean = false) {
        if (muted) return
        if (telolet) {
            thread(isDaemon = true) {
                listOf(523.0, 587.0, 659.0, 523.0, 659.0, 784.0).forEach {
                    playTone(it, 95, 0.2)
                    Thread.sleep(90)
                }
            }
        } else {
            thread(isDaemon = true) {
                playTone(440.0, 100, 0.22)
                Thread.sleep(135)
                playTone(440.0, 130, 0.22)
            }
        }
    }

    fun pickup() {
        playTone(587.0, 90, 0.22)
    }

    fun dropoff() {
        thread(isDaemon = true) {
            playTone(784.0, 80, 0.24)
            Thread.sleep(70)
            playTone(1046.0, 140, 0.24)
        }
    }

    fun coin() = playTone(988.0, 70, 0.18)

    fun fuel() = playTone(523.0, 150, 0.22)

    fun crash() = playTone(120.0, 220, 0.32)

    fun gameOver() {
        thread(isDaemon = true) {
            playTone(300.0, 180, 0.24)
            Thread.sleep(200)
            playTone(220.0, 260, 0.24)
        }
    }
}
