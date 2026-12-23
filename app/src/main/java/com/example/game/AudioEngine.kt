package com.example.game

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

/**
 * Procedural PCM foley synthesizer for metallic steel clashes, armor ricochets,
 * flesh impacts, kicks, mud falls, and crowd roars — zero external audio assets required.
 */
class AudioEngine {
    private val sampleRate = 22050
    private val tracks = mutableMapOf<CombatSound, ByteArray>()
    private val activeTracks = mutableListOf<AudioTrack>()
    @Volatile var muted: Boolean = false

    init {
        tracks[CombatSound.SteelClashHigh] = synthSteelClash(baseFreq = 1680.0, duration = 0.42)
        tracks[CombatSound.SteelClashLow] = synthSteelClash(baseFreq = 980.0, duration = 0.45)
        tracks[CombatSound.PlateRicochet] = synthPlatePing()
        tracks[CombatSound.BluntCrunch] = synthBluntCrunch()
        tracks[CombatSound.FleshCut] = synthFleshCut()
        tracks[CombatSound.KickThud] = synthThud(baseFreq = 95.0, duration = 0.20)
        tracks[CombatSound.BodyFall] = synthThud(baseFreq = 68.0, duration = 0.34)
        tracks[CombatSound.CrowdCheer] = synthCrowdCheer()
        tracks[CombatSound.Whoosh] = synthWhoosh()
        tracks[CombatSound.GripShift] = synthGripShift()
    }

    fun play(sound: CombatSound) {
        if (muted) return
        val pcm = tracks[sound] ?: return
        try {
            // Reclaim finished tracks
            synchronized(activeTracks) {
                activeTracks.removeAll { it.playState == AudioTrack.PLAYSTATE_STOPPED && runCatching { it.release() }.isSuccess }
                if (activeTracks.size >= 8) {
                    val oldest = activeTracks.removeAt(0)
                    runCatching { oldest.stop(); oldest.release() }
                }
                val attrs = AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_GAME)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
                val format = AudioFormat.Builder()
                    .setSampleRate(sampleRate)
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build()
                val track = AudioTrack.Builder()
                    .setAudioAttributes(attrs)
                    .setAudioFormat(format)
                    .setBufferSizeInBytes(pcm.size)
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .build()
                track.write(pcm, 0, pcm.size)
                track.setVolume(if (sound == CombatSound.Whoosh) 0.32f else 0.78f)
                track.play()
                activeTracks.add(track)
            }
        } catch (_: Throwable) {
            // Ignore audio device exhaustion on headless environments
        }
    }

    fun release() {
        synchronized(activeTracks) {
            for (t in activeTracks) {
                runCatching { t.stop(); t.release() }
            }
            activeTracks.clear()
        }
    }

    private fun synthSteelClash(baseFreq: Double, duration: Double): ByteArray {
        val count = (sampleRate * duration).toInt()
        val samples = DoubleArray(count)
        val rng = Random(42)
        val partials = doubleArrayOf(1.0, 1.47, 2.09, 2.84, 3.62, 4.71)
        for (i in 0 until count) {
            val t = i.toDouble() / sampleRate
            var bell = 0.0
            for (pIdx in partials.indices) {
                val f = baseFreq * partials[pIdx]
                val decay = exp(-t * (6.5 + pIdx * 3.8))
                bell += sin(2.0 * PI * f * t) * decay * (0.28 / (pIdx * 0.55 + 1.0))
            }
            val snap = (rng.nextDouble() * 2.0 - 1.0) * exp(-t * 55.0) * 0.75
            samples[i] = (bell + snap).coerceIn(-0.98, 0.98)
        }
        return toPcm16(samples)
    }

    private fun synthPlatePing(): ByteArray {
        val count = (sampleRate * 0.34).toInt()
        val samples = DoubleArray(count)
        val rng = Random(7)
        for (i in 0 until count) {
            val t = i.toDouble() / sampleRate
            val env = exp(-t * 14.0)
            val ping = (sin(2.0 * PI * 720.0 * t) * 0.45 +
                sin(2.0 * PI * 1140.0 * t) * 0.30 +
                sin(2.0 * PI * 1980.0 * t) * 0.16) * env
            val clack = (rng.nextDouble() * 2.0 - 1.0) * exp(-t * 70.0) * 0.65
            samples[i] = (ping + clack).coerceIn(-0.98, 0.98)
        }
        return toPcm16(samples)
    }

    private fun synthBluntCrunch(): ByteArray {
        val count = (sampleRate * 0.28).toInt()
        val samples = DoubleArray(count)
        val rng = Random(13)
        var lp = 0.0
        for (i in 0 until count) {
            val t = i.toDouble() / sampleRate
            val thump = sin(2.0 * PI * (120.0 - 70.0 * t) * t) * exp(-t * 16.0) * 0.85
            val rawNoise = rng.nextDouble() * 2.0 - 1.0
            lp = lp * 0.78 + rawNoise * 0.22
            val crunch = lp * exp(-t * 28.0) * 0.72
            samples[i] = (thump + crunch).coerceIn(-0.98, 0.98)
        }
        return toPcm16(samples)
    }

    private fun synthFleshCut(): ByteArray {
        val count = (sampleRate * 0.26).toInt()
        val samples = DoubleArray(count)
        val rng = Random(99)
        var lp = 0.0
        for (i in 0 until count) {
            val t = i.toDouble() / sampleRate
            val raw = rng.nextDouble() * 2.0 - 1.0
            lp = lp * 0.55 + raw * 0.45
            val slice = lp * exp(-t * 22.0) * 0.68
            val meat = sin(2.0 * PI * (150.0 - 95.0 * t) * t) * exp(-t * 20.0) * 0.52
            samples[i] = (slice + meat).coerceIn(-0.98, 0.98)
        }
        return toPcm16(samples)
    }

    private fun synthThud(baseFreq: Double, duration: Double): ByteArray {
        val count = (sampleRate * duration).toInt()
        val samples = DoubleArray(count)
        val rng = Random(23)
        for (i in 0 until count) {
            val t = i.toDouble() / sampleRate
            val body = sin(2.0 * PI * (baseFreq - 35.0 * t) * t) * exp(-t * 12.0) * 0.88
            val grit = (rng.nextDouble() * 2.0 - 1.0) * exp(-t * 32.0) * 0.35
            samples[i] = (body + grit).coerceIn(-0.98, 0.98)
        }
        return toPcm16(samples)
    }

    private fun synthWhoosh(): ByteArray {
        val count = (sampleRate * 0.16).toInt()
        val samples = DoubleArray(count)
        val rng = Random(101)
        var lp = 0.0
        for (i in 0 until count) {
            val t = i.toDouble() / count
            val env = sin(PI * t)
            lp = lp * 0.86 + (rng.nextDouble() * 2.0 - 1.0) * 0.14
            samples[i] = (lp * env * 0.72).coerceIn(-0.95, 0.95)
        }
        return toPcm16(samples)
    }

    private fun synthGripShift(): ByteArray {
        val count = (sampleRate * 0.11).toInt()
        val samples = DoubleArray(count)
        val rng = Random(5)
        for (i in 0 until count) {
            val t = i.toDouble() / sampleRate
            val click = sin(2.0 * PI * 840.0 * t) * exp(-t * 48.0) * 0.45 +
                (rng.nextDouble() * 2.0 - 1.0) * exp(-t * 60.0) * 0.35
            samples[i] = click.coerceIn(-0.9, 0.9)
        }
        return toPcm16(samples)
    }

    private fun synthCrowdCheer(): ByteArray {
        val count = (sampleRate * 1.65).toInt()
        val samples = DoubleArray(count)
        val rng = Random(313)
        var lp1 = 0.0
        var lp2 = 0.0
        for (i in 0 until count) {
            val frac = i.toDouble() / count
            val env = when {
                frac < 0.18 -> frac / 0.18
                else -> exp(-(frac - 0.18) * 1.9)
            }
            val n = rng.nextDouble() * 2.0 - 1.0
            lp1 = lp1 * 0.88 + n * 0.12
            lp2 = lp2 * 0.94 + lp1 * 0.06
            val rumble = sin(2.0 * PI * 185.0 * (i.toDouble() / sampleRate)) * 0.08
            samples[i] = ((lp2 * 2.1 + rumble) * env * 0.78).coerceIn(-0.96, 0.96)
        }
        return toPcm16(samples)
    }

    private fun toPcm16(samples: DoubleArray): ByteArray {
        val out = ByteArray(samples.size * 2)
        for (i in samples.indices) {
            val s = (samples[i] * 32767.0).toInt().coerceIn(-32768, 32767)
            out[i * 2] = (s and 0xFF).toByte()
            out[i * 2 + 1] = ((s shr 8) and 0xFF).toByte()
        }
        return out
    }
}
