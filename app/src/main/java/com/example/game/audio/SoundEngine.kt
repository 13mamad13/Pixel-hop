package com.example.game.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.util.concurrent.Executors
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random

/**
 * Procedural 8-bit chiptune sound synthesizer using Android AudioTrack.
 * Generates all sound effects in memory without external audio assets.
 */
class SoundEngine {
    @Volatile
    var isMuted: Boolean = false

    private val sampleRate = 22050
    private val audioExecutor = Executors.newFixedThreadPool(3)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    private enum class Wave { SQUARE, TRIANGLE, NOISE }

    private data class ToneStep(
        val freqStart: Double,
        val freqEnd: Double,
        val durationMs: Int,
        val wave: Wave = Wave.SQUARE,
        val volume: Double = 0.28
    )

    private val jumpSmallBuf by lazy {
        renderSteps(listOf(ToneStep(240.0, 560.0, 125, Wave.SQUARE, 0.24)))
    }
    private val jumpSuperBuf by lazy {
        renderSteps(listOf(ToneStep(190.0, 490.0, 145, Wave.SQUARE, 0.26)))
    }
    private val coinBuf by lazy {
        renderSteps(
            listOf(
                ToneStep(987.77, 987.77, 65, Wave.SQUARE, 0.24),
                ToneStep(1318.51, 1318.51, 210, Wave.SQUARE, 0.24)
            )
        )
    }
    private val bumpBuf by lazy {
        renderSteps(listOf(ToneStep(160.0, 85.0, 85, Wave.TRIANGLE, 0.35)))
    }
    private val brickBreakBuf by lazy {
        renderSteps(
            listOf(
                ToneStep(220.0, 90.0, 55, Wave.NOISE, 0.32),
                ToneStep(140.0, 55.0, 95, Wave.NOISE, 0.24)
            )
        )
    }
    private val stompBuf by lazy {
        renderSteps(
            listOf(
                ToneStep(320.0, 110.0, 75, Wave.SQUARE, 0.28),
                ToneStep(520.0, 660.0, 65, Wave.TRIANGLE, 0.26)
            )
        )
    }
    private val powerUpAppearBuf by lazy {
        renderSteps(
            listOf(
                ToneStep(330.0, 440.0, 70, Wave.TRIANGLE, 0.25),
                ToneStep(440.0, 587.0, 70, Wave.TRIANGLE, 0.25),
                ToneStep(587.0, 784.0, 90, Wave.TRIANGLE, 0.25)
            )
        )
    }
    private val powerUpCollectBuf by lazy {
        val notes = listOf(523.25, 659.25, 783.99, 1046.50, 783.99, 1046.50)
        renderSteps(notes.map { ToneStep(it, it, 65, Wave.SQUARE, 0.24) })
    }
    private val fireballBuf by lazy {
        renderSteps(listOf(ToneStep(780.0, 260.0, 85, Wave.SQUARE, 0.22)))
    }
    private val checkpointBuf by lazy {
        renderSteps(
            listOf(
                ToneStep(523.25, 523.25, 75, Wave.SQUARE, 0.24),
                ToneStep(659.25, 659.25, 75, Wave.SQUARE, 0.24),
                ToneStep(1046.50, 1046.50, 180, Wave.SQUARE, 0.26)
            )
        )
    }
    private val hurtBuf by lazy {
        renderSteps(
            listOf(
                ToneStep(392.0, 293.66, 95, Wave.SQUARE, 0.28),
                ToneStep(293.66, 164.81, 160, Wave.SQUARE, 0.26)
            )
        )
    }
    private val stageClearBuf by lazy {
        renderSteps(
            listOf(
                ToneStep(523.25, 523.25, 95, Wave.SQUARE, 0.25),
                ToneStep(659.25, 659.25, 95, Wave.SQUARE, 0.25),
                ToneStep(783.99, 783.99, 95, Wave.SQUARE, 0.25),
                ToneStep(1046.50, 1046.50, 140, Wave.SQUARE, 0.26),
                ToneStep(783.99, 783.99, 95, Wave.SQUARE, 0.24),
                ToneStep(1046.50, 1046.50, 340, Wave.SQUARE, 0.28)
            )
        )
    }
    private val gameOverBuf by lazy {
        renderSteps(
            listOf(
                ToneStep(392.0, 392.0, 150, Wave.TRIANGLE, 0.30),
                ToneStep(349.23, 349.23, 150, Wave.TRIANGLE, 0.30),
                ToneStep(329.63, 329.63, 150, Wave.TRIANGLE, 0.30),
                ToneStep(261.63, 196.0, 380, Wave.TRIANGLE, 0.30)
            )
        )
    }

    init {
        // Warm up buffers in background so first SFX has zero latency
        scope.launch {
            jumpSmallBuf
            jumpSuperBuf
            coinBuf
            bumpBuf
            brickBreakBuf
            stompBuf
            powerUpAppearBuf
            powerUpCollectBuf
            fireballBuf
            checkpointBuf
            hurtBuf
            stageClearBuf
            gameOverBuf
        }
    }

    fun playJump(isSuper: Boolean) = playBuffer(if (isSuper) jumpSuperBuf else jumpSmallBuf)
    fun playCoin() = playBuffer(coinBuf)
    fun playBump() = playBuffer(bumpBuf)
    fun playBrickBreak() = playBuffer(brickBreakBuf)
    fun playStomp() = playBuffer(stompBuf)
    fun playPowerUpAppear() = playBuffer(powerUpAppearBuf)
    fun playPowerUpCollect() = playBuffer(powerUpCollectBuf)
    fun playFireball() = playBuffer(fireballBuf)
    fun playCheckpoint() = playBuffer(checkpointBuf)
    fun playHurt() = playBuffer(hurtBuf)
    fun playStageClear() = playBuffer(stageClearBuf)
    fun playGameOver() = playBuffer(gameOverBuf)

    private fun playBuffer(pcm: ShortArray) {
        if (isMuted) return
        audioExecutor.execute {
            runCatching {
                val byteCount = pcm.size * 2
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
                            .setSampleRate(sampleRate)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build()
                    )
                    .setBufferSizeInBytes(byteCount)
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .build()

                track.write(pcm, 0, pcm.size)
                track.play()
                val durationMs = (pcm.size * 1000L) / sampleRate
                Thread.sleep(durationMs + 25L)
                track.stop()
                track.release()
            }
        }
    }

    private fun renderSteps(steps: List<ToneStep>): ShortArray {
        val totalSamples = steps.sumOf { (sampleRate * it.durationMs) / 1000 }
        val out = ShortArray(totalSamples)
        var offset = 0
        var phase = 0.0
        val rng = Random(42)

        for (step in steps) {
            val count = (sampleRate * step.durationMs) / 1000
            for (i in 0 until count) {
                val t = i.toDouble() / count.coerceAtLeast(1)
                val freq = step.freqStart + (step.freqEnd - step.freqStart) * t
                phase += freq / sampleRate
                if (phase >= 1.0) phase -= phase.toInt()

                // Smooth attack/release envelope to avoid speaker clicks
                val attack = (i / (sampleRate * 0.005)).coerceIn(0.0, 1.0)
                val release = ((count - i) / (sampleRate * 0.012)).coerceIn(0.0, 1.0)
                val env = minOf(attack, release)

                val sampleVal = when (step.wave) {
                    Wave.SQUARE -> if (phase < 0.5) 1.0 else -1.0
                    Wave.TRIANGLE -> 1.0 - 4.0 * kotlin.math.abs(phase - 0.5)
                    Wave.NOISE -> if (i % 3 == 0) rng.nextDouble(-1.0, 1.0) else sin(2.0 * PI * phase)
                }

                val scaled = (sampleVal * step.volume * env * Short.MAX_VALUE)
                    .toInt()
                    .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                out[offset + i] = scaled.toShort()
            }
            offset += count
        }
        return out
    }

    fun release() {
        audioExecutor.shutdownNow()
    }
}
