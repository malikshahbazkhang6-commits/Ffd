package com.example.data

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.sin

/**
 * Real stereo AudioTrack engine for:
 * 1. Find Earbuds high-clarity acoustic beacon chirp (routable to Left, Right, or Both).
 * 2. Hearing & stereo balance sine wave test tones applying live L/R gain balance.
 */
class SoundBeaconEngine(private val scope: CoroutineScope) {

    private var pingJob: Job? = null
    private var toneJob: Job? = null
    private val sampleRate = 44100

    fun startFindPing(channel: AudioChannel, onFinished: () -> Unit = {}) {
        stopAll()
        pingJob = scope.launch(Dispatchers.Default) {
            var track: AudioTrack? = null
            try {
                val frameCount = sampleRate / 2 // 0.5 s chunk
                val bufferBytes = frameCount * 4 // stereo 16-bit PCM
                val minBuf = AudioTrack.getMinBufferSize(
                    sampleRate,
                    AudioFormat.CHANNEL_OUT_STEREO,
                    AudioFormat.ENCODING_PCM_16BIT,
                ).coerceAtLeast(bufferBytes)

                track = AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(sampleRate)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO)
                            .build()
                    )
                    .setBufferSizeInBytes(minBuf)
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .build()

                track.play()

                val samples = ShortArray(frameCount * 2)
                val leftGain = if (channel == AudioChannel.RIGHT) 0f else 1f
                val rightGain = if (channel == AudioChannel.LEFT) 0f else 1f

                // Play rhythmic sonar chirp sequence until cancelled or 30 cycles (~18s)
                var cycle = 0
                while (isActive && cycle < 25) {
                    val isBeep = cycle % 2 == 0
                    val phaseBase = 0.0
                    var phase = phaseBase
                    for (i in 0 until frameCount) {
                        val t = i.toDouble() / sampleRate
                        val sampleVal = if (isBeep) {
                            // Crisp dual-sweep locating chirp (1650 Hz -> 2550 Hz)
                            val freq = 1650.0 + 900.0 * (i.toDouble() / frameCount)
                            val env = when {
                                i < 800 -> i / 800.0
                                i > frameCount - 1600 -> (frameCount - i) / 1600.0
                                else -> 1.0
                            }
                            phase += (2.0 * PI * freq) / sampleRate
                            val pulseMod = if ((t * 8.0).toInt() % 2 == 0) 1.0 else 0.25
                            sin(phase) * 0.72 * env * pulseMod
                        } else {
                            0.0
                        }
                        val pcmL = (sampleVal * leftGain * Short.MAX_VALUE).toInt().coerceIn(-32768, 32767).toShort()
                        val pcmR = (sampleVal * rightGain * Short.MAX_VALUE).toInt().coerceIn(-32768, 32767).toShort()
                        samples[i * 2] = pcmL
                        samples[i * 2 + 1] = pcmR
                    }
                    track.write(samples, 0, samples.size)
                    cycle++
                }
            } catch (_: Throwable) {
                // Swallow audio focus/hardware failures gracefully on devices without audio sink
            } finally {
                runCatching {
                    track?.stop()
                    track?.release()
                }
                onFinished()
            }
        }
    }

    fun playTestTone(
        frequencyHz: Float,
        channel: AudioChannel,
        leftBalance: Float,
        rightBalance: Float,
        durationMs: Int = 1800,
        onFinished: () -> Unit = {},
    ) {
        stopAll()
        toneJob = scope.launch(Dispatchers.Default) {
            var track: AudioTrack? = null
            try {
                val frameCount = ((sampleRate * durationMs) / 1000).coerceAtLeast(sampleRate / 4)
                val samples = ShortArray(frameCount * 2)
                val leftGain = if (channel == AudioChannel.RIGHT) 0f else leftBalance.coerceIn(0f, 1f)
                val rightGain = if (channel == AudioChannel.LEFT) 0f else rightBalance.coerceIn(0f, 1f)

                val fadeFrames = (sampleRate * 0.04).toInt()
                for (i in 0 until frameCount) {
                    val env = when {
                        i < fadeFrames -> i.toDouble() / fadeFrames
                        i > frameCount - fadeFrames -> (frameCount - i).toDouble() / fadeFrames
                        else -> 1.0
                    }
                    val angle = 2.0 * PI * frequencyHz.toDouble() * i / sampleRate
                    val wave = sin(angle) * 0.55 * env
                    samples[i * 2] = (wave * leftGain * Short.MAX_VALUE).toInt().coerceIn(-32768, 32767).toShort()
                    samples[i * 2 + 1] = (wave * rightGain * Short.MAX_VALUE).toInt().coerceIn(-32768, 32767).toShort()
                }

                track = AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(sampleRate)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO)
                            .build()
                    )
                    .setBufferSizeInBytes(samples.size * 2)
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .build()

                track.write(samples, 0, samples.size)
                track.play()

                var elapsed = 0
                while (isActive && elapsed < durationMs) {
                    kotlinx.coroutines.delay(50)
                    elapsed += 50
                }
            } catch (_: Throwable) {
                // Ignore if device has no audio output
            } finally {
                runCatching {
                    track?.stop()
                    track?.release()
                }
                onFinished()
            }
        }
    }

    fun stopAll() {
        pingJob?.cancel()
        pingJob = null
        toneJob?.cancel()
        toneJob = null
    }
}
