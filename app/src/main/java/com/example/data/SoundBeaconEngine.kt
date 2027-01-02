package com.example.data

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

/**
 * Real stereo AudioTrack PCM engine for:
 * 1. Find Earbuds high-clarity acoustic beacon chirp (routable to Left, Right, or Both).
 * 2. Hearing & stereo balance sine wave test tones applying live L/R gain balance + true PCM swap.
 * 3. PUBG-style spatial gaming cue test (footsteps, gunshot snap, vehicle pan, grenade ping)
 *    with genuine Left <-> Right stereo PCM channel reversal when Stereo Reverse Audio is ON.
 */
class SoundBeaconEngine(private val scope: CoroutineScope) {

    private var pingJob: Job? = null
    private var toneJob: Job? = null
    private var pubgJob: Job? = null
    private val sampleRate = 44100

    fun startFindPing(
        channel: AudioChannel,
        reverseStereo: Boolean = false,
        onFinished: () -> Unit = {},
    ) {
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
                val baseL = if (channel == AudioChannel.RIGHT) 0f else 1f
                val baseR = if (channel == AudioChannel.LEFT) 0f else 1f

                // Play rhythmic sonar chirp sequence until cancelled or 25 cycles (~12.5s)
                var cycle = 0
                while (isActive && cycle < 25) {
                    val isBeep = cycle % 2 == 0
                    var phase = 0.0
                    for (i in 0 until frameCount) {
                        val t = i.toDouble() / sampleRate
                        val sampleVal = if (isBeep) {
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
                        val outL = if (reverseStereo) sampleVal * baseR else sampleVal * baseL
                        val outR = if (reverseStereo) sampleVal * baseL else sampleVal * baseR
                        samples[i * 2] = (outL * Short.MAX_VALUE).toInt().coerceIn(-32768, 32767).toShort()
                        samples[i * 2 + 1] = (outR * Short.MAX_VALUE).toInt().coerceIn(-32768, 32767).toShort()
                    }
                    track.write(samples, 0, samples.size)
                    cycle++
                }
            } catch (_: Throwable) {
                // Gracefully swallow audio sink errors on devices without audio output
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
        reverseStereo: Boolean = false,
        durationMs: Int = 1800,
        onFinished: () -> Unit = {},
    ) {
        stopAll()
        toneJob = scope.launch(Dispatchers.Default) {
            var track: AudioTrack? = null
            try {
                val frameCount = ((sampleRate * durationMs) / 1000).coerceAtLeast(sampleRate / 4)
                val samples = ShortArray(frameCount * 2)
                val logicalL = if (channel == AudioChannel.RIGHT) 0f else leftBalance.coerceIn(0f, 1f)
                val logicalR = if (channel == AudioChannel.LEFT) 0f else rightBalance.coerceIn(0f, 1f)

                val fadeFrames = (sampleRate * 0.04).toInt()
                for (i in 0 until frameCount) {
                    val env = when {
                        i < fadeFrames -> i.toDouble() / fadeFrames
                        i > frameCount - fadeFrames -> (frameCount - i).toDouble() / fadeFrames
                        else -> 1.0
                    }
                    val angle = 2.0 * PI * frequencyHz.toDouble() * i / sampleRate
                    val wave = sin(angle) * 0.58 * env
                    val outL = if (reverseStereo) wave * logicalR else wave * logicalL
                    val outR = if (reverseStereo) wave * logicalL else wave * logicalR
                    samples[i * 2] = (outL * Short.MAX_VALUE).toInt().coerceIn(-32768, 32767).toShort()
                    samples[i * 2 + 1] = (outR * Short.MAX_VALUE).toInt().coerceIn(-32768, 32767).toShort()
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
                    delay(50)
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

    /**
     * Synthesizes and plays a real stereo PUBG-style spatial audio cue sequence:
     * 1. Left Footsteps (3 rhythmic low-mid crunch thuds panned 100% Left)
     * 2. Right Gunshot Crack (2 sharp crisp snaps panned 100% Right)
     * 3. Vehicle Sweep (engine rumble smoothly panning Left -> Right)
     * 4. Right Grenade Ping (high metallic alert beep panned 100% Right)
     *
     * When [reverseStereo] is true, EVERY stereo sample pair (L, R) is truly swapped
     * before writing to AudioTrack so physical Left <-> Right output is genuinely reversed!
     */
    fun playPubgSpatialTest(
        leftBalance: Float,
        rightBalance: Float,
        reverseStereo: Boolean,
        onCueChanged: (PubgTestCue) -> Unit,
        onFinished: () -> Unit = {},
    ) {
        stopAll()
        pubgJob = scope.launch(Dispatchers.Default) {
            var track: AudioTrack? = null
            try {
                val cueFrames = (sampleRate * 1.45).toInt() // ~1.45s per spatial cue
                val minBuf = AudioTrack.getMinBufferSize(
                    sampleRate,
                    AudioFormat.CHANNEL_OUT_STEREO,
                    AudioFormat.ENCODING_PCM_16BIT,
                ).coerceAtLeast(cueFrames * 4)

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
                            .setSampleRate(sampleRate)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO)
                            .build()
                    )
                    .setBufferSizeInBytes(minBuf)
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .build()

                track.play()
                val samples = ShortArray(cueFrames * 2)
                val rng = Random(42)

                for (cue in PubgTestCue.entries) {
                    if (!isActive) break
                    onCueChanged(cue)

                    var phase = 0.0
                    for (i in 0 until cueFrames) {
                        val t = i.toDouble() / sampleRate
                        val normT = i.toDouble() / cueFrames

                        val (monoSignal, panL, panR) = when (cue) {
                            PubgTestCue.FOOTSTEPS_LEFT -> {
                                // 3 crisp directional footsteps (0.12s, 0.56s, 1.00s)
                                val hits = doubleArrayOf(0.12, 0.56, 1.00)
                                var sig = 0.0
                                for (h in hits) {
                                    val dt = t - h
                                    if (dt in 0.0..0.14) {
                                        val env = exp(-dt * 26.0)
                                        val thud = sin(2.0 * PI * (120.0 - dt * 260.0).coerceAtLeast(52.0) * dt)
                                        val grit = (rng.nextDouble() * 2.0 - 1.0) * 0.38
                                        sig += (thud * 0.85 + grit) * env
                                    }
                                }
                                Triple(sig * 0.72, 1.0, 0.0)
                            }

                            PubgTestCue.GUNSHOT_RIGHT -> {
                                // 2 sharp suppressed-snap gunfire cracks (0.16s, 0.72s)
                                val shots = doubleArrayOf(0.16, 0.72)
                                var sig = 0.0
                                for (s in shots) {
                                    val dt = t - s
                                    if (dt in 0.0..0.24) {
                                        val crack = (rng.nextDouble() * 2.0 - 1.0) * exp(-dt * 32.0)
                                        val punch = sin(2.0 * PI * 190.0 * dt) * exp(-dt * 18.0)
                                        sig += (crack * 0.80 + punch * 0.65)
                                    }
                                }
                                Triple(sig * 0.78, 0.0, 1.0)
                            }

                            PubgTestCue.VEHICLE_SWEEP -> {
                                // Smooth engine rumble sweeping Left -> Right
                                val engineFreq = 82.0 + 38.0 * normT + 8.0 * sin(2.0 * PI * 14.0 * t)
                                phase += (2.0 * PI * engineFreq) / sampleRate
                                val harmonic = sin(phase) * 0.55 + sin(phase * 2.0) * 0.25 + sin(phase * 3.0) * 0.12
                                val fade = when {
                                    normT < 0.08 -> normT / 0.08
                                    normT > 0.92 -> (1.0 - normT) / 0.08
                                    else -> 1.0
                                }
                                // Constant-power pan from Left (1,0) to Right (0,1)
                                val pL = kotlin.math.cos(normT * (PI / 2.0))
                                val pR = kotlin.math.sin(normT * (PI / 2.0))
                                Triple(harmonic * fade * 0.62, pL, pR)
                            }

                            PubgTestCue.GRENADE_RIGHT -> {
                                // Metallic pull + high radar warning triple ping on Right
                                val pings = doubleArrayOf(0.10, 0.42, 0.74, 1.02)
                                var sig = 0.0
                                for (p in pings) {
                                    val dt = t - p
                                    if (dt in 0.0..0.18) {
                                        val env = exp(-dt * 15.0)
                                        sig += (sin(2.0 * PI * 1980.0 * dt) * 0.6 + sin(2.0 * PI * 2640.0 * dt) * 0.35) * env
                                    }
                                }
                                Triple(sig * 0.58, 0.0, 1.0)
                            }
                        }

                        // Real PCM L/R swap when Stereo Reverse Audio is ON
                        val rawL = monoSignal * panL
                        val rawR = monoSignal * panR
                        val swappedL = if (reverseStereo) rawR else rawL
                        val swappedR = if (reverseStereo) rawL else rawR

                        val outL = swappedL * leftBalance.coerceIn(0f, 1f)
                        val outR = swappedR * rightBalance.coerceIn(0f, 1f)

                        samples[i * 2] = (outL * Short.MAX_VALUE).toInt().coerceIn(-32768, 32767).toShort()
                        samples[i * 2 + 1] = (outR * Short.MAX_VALUE).toInt().coerceIn(-32768, 32767).toShort()
                    }
                    track.write(samples, 0, samples.size)
                }

                // Wait briefly for final queued samples to finish playing
                var tail = 0
                while (isActive && tail < 250) {
                    delay(50)
                    tail += 50
                }
            } catch (_: Throwable) {
                // Gracefully swallow audio hardware errors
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
        pubgJob?.cancel()
        pubgJob = null
    }
}
