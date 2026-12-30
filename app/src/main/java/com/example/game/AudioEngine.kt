package com.example.game

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.SoundPool
import com.example.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

/**
 * Procedural PCM foley, formant-synthesized vocal engine, and lobby music controller for Ironbound:
 * - Synthesizes and caches 16-bit WAV foley/vocal banks off the main thread
 * - Plays all combat impacts via low-latency Android SoundPool (zero UI-thread IPC stalls)
 * - Plays looping lobby music (R.raw.arena_lapidea) strictly while in lobby screens & foregrounded
 * - Supports polyphonic playback with per-hit pitch jitter
 */
class AudioEngine(
    private val cacheDir: File? = null,
    private val appContext: Context? = null,
) {
    private val sampleRate = 22050
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val soundVariants = ConcurrentHashMap<CombatSound, IntArray>()
    private val loadedIds = HashSet<Int>(48)
    private val playRng = Random(System.nanoTime())

    @Volatile private var soundPool: SoundPool? = null
    @Volatile private var released = false
    @Volatile var muted: Boolean = false
        set(value) {
            field = value
            syncLobbyMusicPlayback()
        }
    @Volatile var masterVolume: Float = 1.0f
        set(value) {
            field = value
            syncLobbyMusicPlayback()
        }
    @Volatile var vocalsEnabled: Boolean = true

    private var lobbyMusicPlayer: MediaPlayer? = null
    private var lobbyMusicInLobby: Boolean = false
    private var lobbyMusicForeground: Boolean = true
    private val lobbyMusicLock = Any()

    init {
        if (cacheDir != null) {
            scope.launch {
                initSoundPoolAsync(cacheDir)
            }
        }
    }

    private fun initSoundPoolAsync(rootCacheDir: File) {
        runCatching {
            val attrs = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_GAME)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
            val pool = SoundPool.Builder()
                .setMaxStreams(10)
                .setAudioAttributes(attrs)
                .build()
            pool.setOnLoadCompleteListener { _, sampleId, status ->
                if (status == 0) {
                    synchronized(loadedIds) {
                        loadedIds.add(sampleId)
                    }
                }
            }
            if (released) {
                pool.release()
                return
            }
            soundPool = pool

            val sfxDir = File(rootCacheDir, "ironbound_sfx_v1").apply { mkdirs() }

            fun loadVariants(sound: CombatSound, builders: List<() -> ByteArray>) {
                if (released) return
                val tag = sound::class.simpleName ?: sound.hashCode().toString()
                val ids = IntArray(builders.size)
                for (idx in builders.indices) {
                    if (released) return
                    val wavFile = File(sfxDir, "${tag}_$idx.wav")
                    if (!wavFile.exists() || wavFile.length() <= 44L) {
                        val pcm = builders[idx]()
                        writeWavFile(wavFile, pcm, sampleRate)
                    }
                    ids[idx] = pool.load(wavFile.absolutePath, 1)
                }
                soundVariants[sound] = ids
            }

            // Load core impact clashes first so immediate strikes have audio ready fastest
            loadVariants(CombatSound.SteelClashHigh, listOf(
                { synthSteelClash(baseFreq = 1680.0, duration = 0.42, seed = 42) },
                { synthSteelClash(baseFreq = 1840.0, duration = 0.38, seed = 43) },
            ))
            loadVariants(CombatSound.SteelClashLow, listOf(
                { synthSteelClash(baseFreq = 980.0, duration = 0.45, seed = 44) },
                { synthSteelClash(baseFreq = 860.0, duration = 0.48, seed = 45) },
            ))
            loadVariants(CombatSound.FleshCut, listOf(
                { synthFleshCut(seed = 99) },
                { synthFleshCut(seed = 100) },
            ))
            loadVariants(CombatSound.BluntCrunch, listOf(
                { synthBluntCrunch(seed = 13) },
                { synthBluntCrunch(seed = 14) },
            ))
            loadVariants(CombatSound.PlateRicochet, listOf(
                { synthPlatePing(seed = 7, pitchShift = 1.0) },
                { synthPlatePing(seed = 8, pitchShift = 1.12) },
            ))
            loadVariants(CombatSound.KickThud, listOf(
                { synthThud(baseFreq = 95.0, duration = 0.20, seed = 23) },
            ))
            loadVariants(CombatSound.Whoosh, listOf({ synthWhoosh() }))
            loadVariants(CombatSound.GripShift, listOf({ synthGripShift() }))
            loadVariants(CombatSound.BoneBreak, listOf(
                { synthBoneBreak(seed = 801) },
                { synthBoneBreak(seed = 802) },
            ))
            loadVariants(CombatSound.FleshGurgle, listOf(
                { synthFleshGurgle(seed = 701) },
                { synthFleshGurgle(seed = 702) },
            ))
            loadVariants(CombatSound.BodyFall, listOf(
                { synthThud(baseFreq = 68.0, duration = 0.36, seed = 24) },
                { synthThud(baseFreq = 58.0, duration = 0.38, seed = 25) },
            ))
            loadVariants(CombatSound.ArmorClankHeavy, listOf(
                { synthArmorSlam(seed = 51) },
                { synthArmorSlam(seed = 52) },
            ))
            loadVariants(CombatSound.CrowdCheer, listOf({ synthCrowdCheer() }))
            loadVariants(CombatSound.CoinPurse, listOf(
                { synthCoinPurse(seed = 901) },
                { synthCoinPurse(seed = 902) },
            ))

            // Formant-synthesized medieval vocal bank
            loadVariants(CombatSound.PainGroanLight, listOf(
                {
                    synthVocalGroan(
                        duration = 0.32, startF0 = 132.0, endF0 = 84.0,
                        f1Start = 580.0, f1End = 420.0, f2Start = 1080.0, f2End = 820.0, f3 = 2350.0,
                        rasp = 0.42, breath = 0.34, gurgle = 0.0, helmResonance = false, seed = 201,
                    )
                },
                {
                    synthVocalGroan(
                        duration = 0.28, startF0 = 146.0, endF0 = 96.0,
                        f1Start = 640.0, f1End = 480.0, f2Start = 1190.0, f2End = 900.0, f3 = 2450.0,
                        rasp = 0.48, breath = 0.38, gurgle = 0.0, helmResonance = false, seed = 202,
                    )
                },
                {
                    synthVocalGroan(
                        duration = 0.35, startF0 = 114.0, endF0 = 72.0,
                        f1Start = 500.0, f1End = 360.0, f2Start = 960.0, f2End = 740.0, f3 = 2200.0,
                        rasp = 0.55, breath = 0.30, gurgle = 0.08, helmResonance = false, seed = 203,
                    )
                },
            ))
            loadVariants(CombatSound.PainGroanHeavy, listOf(
                {
                    synthVocalGroan(
                        duration = 0.72, startF0 = 152.0, endF0 = 74.0,
                        f1Start = 760.0, f1End = 420.0, f2Start = 1280.0, f2End = 860.0, f3 = 2480.0,
                        rasp = 0.62, breath = 0.42, gurgle = 0.22, helmResonance = false, seed = 301,
                    )
                },
                {
                    synthVocalGroan(
                        duration = 0.66, startF0 = 128.0, endF0 = 66.0,
                        f1Start = 690.0, f1End = 390.0, f2Start = 1150.0, f2End = 760.0, f3 = 2320.0,
                        rasp = 0.68, breath = 0.46, gurgle = 0.28, helmResonance = false, seed = 302,
                    )
                },
                {
                    synthVocalGroan(
                        duration = 0.80, startF0 = 138.0, endF0 = 62.0,
                        f1Start = 710.0, f1End = 350.0, f2Start = 1220.0, f2End = 790.0, f3 = 2400.0,
                        rasp = 0.58, breath = 0.50, gurgle = 0.30, helmResonance = false, seed = 303,
                    )
                },
            ))
            loadVariants(CombatSound.PainGroanHelm, listOf(
                {
                    synthVocalGroan(
                        duration = 0.56, startF0 = 124.0, endF0 = 68.0,
                        f1Start = 520.0, f1End = 330.0, f2Start = 980.0, f2End = 720.0, f3 = 1950.0,
                        rasp = 0.58, breath = 0.36, gurgle = 0.14, helmResonance = true, seed = 401,
                    )
                },
                {
                    synthVocalGroan(
                        duration = 0.64, startF0 = 140.0, endF0 = 76.0,
                        f1Start = 620.0, f1End = 380.0, f2Start = 1090.0, f2End = 780.0, f3 = 2050.0,
                        rasp = 0.64, breath = 0.42, gurgle = 0.20, helmResonance = true, seed = 402,
                    )
                },
            ))
            loadVariants(CombatSound.DeathRattle, listOf(
                {
                    synthVocalGroan(
                        duration = 1.22, startF0 = 168.0, endF0 = 48.0,
                        f1Start = 840.0, f1End = 310.0, f2Start = 1420.0, f2End = 680.0, f3 = 2560.0,
                        rasp = 0.72, breath = 0.56, gurgle = 0.68, helmResonance = false, seed = 501,
                    )
                },
                {
                    synthVocalGroan(
                        duration = 1.34, startF0 = 144.0, endF0 = 44.0,
                        f1Start = 780.0, f1End = 290.0, f2Start = 1310.0, f2End = 620.0, f3 = 2420.0,
                        rasp = 0.78, breath = 0.62, gurgle = 0.76, helmResonance = false, seed = 502,
                    )
                },
                {
                    synthVocalGroan(
                        duration = 1.15, startF0 = 156.0, endF0 = 52.0,
                        f1Start = 700.0, f1End = 320.0, f2Start = 1180.0, f2End = 700.0, f3 = 2240.0,
                        rasp = 0.74, breath = 0.58, gurgle = 0.70, helmResonance = true, seed = 503,
                    )
                },
            ))
            loadVariants(CombatSound.EffortGrunt, listOf(
                {
                    synthVocalGroan(
                        duration = 0.19, startF0 = 118.0, endF0 = 92.0,
                        f1Start = 480.0, f1End = 380.0, f2Start = 960.0, f2End = 820.0, f3 = 2250.0,
                        rasp = 0.52, breath = 0.48, gurgle = 0.0, helmResonance = false, seed = 601,
                    )
                },
                {
                    synthVocalGroan(
                        duration = 0.22, startF0 = 104.0, endF0 = 78.0,
                        f1Start = 440.0, f1End = 340.0, f2Start = 880.0, f2End = 760.0, f3 = 2150.0,
                        rasp = 0.60, breath = 0.52, gurgle = 0.0, helmResonance = false, seed = 602,
                    )
                },
            ))
        }
    }

    private fun writeWavFile(file: File, pcm16: ByteArray, rate: Int) {
        val totalDataLen = pcm16.size + 36
        val byteRate = rate * 2
        val header = byteArrayOf(
            'R'.code.toByte(), 'I'.code.toByte(), 'F'.code.toByte(), 'F'.code.toByte(),
            (totalDataLen and 0xff).toByte(),
            ((totalDataLen shr 8) and 0xff).toByte(),
            ((totalDataLen shr 16) and 0xff).toByte(),
            ((totalDataLen shr 24) and 0xff).toByte(),
            'W'.code.toByte(), 'A'.code.toByte(), 'V'.code.toByte(), 'E'.code.toByte(),
            'f'.code.toByte(), 'm'.code.toByte(), 't'.code.toByte(), ' '.code.toByte(),
            16, 0, 0, 0, // PCM subchunk size
            1, 0,       // Linear PCM
            1, 0,       // Mono
            (rate and 0xff).toByte(),
            ((rate shr 8) and 0xff).toByte(),
            ((rate shr 16) and 0xff).toByte(),
            ((rate shr 24) and 0xff).toByte(),
            (byteRate and 0xff).toByte(),
            ((byteRate shr 8) and 0xff).toByte(),
            ((byteRate shr 16) and 0xff).toByte(),
            ((byteRate shr 24) and 0xff).toByte(),
            2, 0,       // Block align
            16, 0,      // Bits per sample
            'd'.code.toByte(), 'a'.code.toByte(), 't'.code.toByte(), 'a'.code.toByte(),
            (pcm16.size and 0xff).toByte(),
            ((pcm16.size shr 8) and 0xff).toByte(),
            ((pcm16.size shr 16) and 0xff).toByte(),
            ((pcm16.size shr 24) and 0xff).toByte(),
        )
        FileOutputStream(file).use { out ->
            out.write(header)
            out.write(pcm16)
        }
    }

    fun setLobbyMusicState(inLobby: Boolean, isForeground: Boolean) {
        synchronized(lobbyMusicLock) {
            lobbyMusicInLobby = inLobby
            lobbyMusicForeground = isForeground
        }
        syncLobbyMusicPlayback()
    }

    private fun ensureLobbyPlayerLocked(): MediaPlayer? {
        lobbyMusicPlayer?.let { return it }
        val ctx = appContext ?: return null
        if (released) return null
        return runCatching {
            val afd = ctx.resources.openRawResourceFd(R.raw.arena_lapidea) ?: return null
            val mp = MediaPlayer()
            try {
                val attrs = AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_GAME)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build()
                mp.setAudioAttributes(attrs)
                mp.setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
                mp.isLooping = true
                mp.setOnErrorListener { failed, _, _ ->
                    synchronized(lobbyMusicLock) {
                        if (lobbyMusicPlayer === failed) {
                            lobbyMusicPlayer = null
                        }
                    }
                    runCatching { failed.release() }
                    true
                }
                mp.prepare()
                lobbyMusicPlayer = mp
                mp
            } catch (t: Throwable) {
                runCatching { mp.release() }
                throw t
            } finally {
                runCatching { afd.close() }
            }
        }.getOrNull()
    }

    private fun syncLobbyMusicPlayback() {
        synchronized(lobbyMusicLock) {
            if (released) return
            val volScale = masterVolume.coerceIn(0f, 1.0f)
            val shouldPlay = lobbyMusicInLobby && lobbyMusicForeground && !muted && volScale > 0.001f
            if (!shouldPlay) {
                val mp = lobbyMusicPlayer ?: return
                runCatching {
                    if (mp.isPlaying) {
                        mp.pause()
                    }
                    if (!lobbyMusicInLobby) {
                        mp.seekTo(0)
                    }
                }
                return
            }

            val mp = ensureLobbyPlayerLocked() ?: return
            val musicVol = (0.52f * volScale).coerceIn(0f, 1f)
            runCatching {
                mp.setVolume(musicVol, musicVol)
                if (!mp.isPlaying) {
                    mp.start()
                }
            }
        }
    }

    fun play(sound: CombatSound, volumeScaleMultiplier: Float = 1.0f) {
        if (muted || released) return
        val volScale = (masterVolume * volumeScaleMultiplier).coerceIn(0f, 1.0f)
        if (volScale <= 0.001f) return
        if (!vocalsEnabled && (
                sound == CombatSound.PainGroanLight ||
                    sound == CombatSound.PainGroanHeavy ||
                    sound == CombatSound.PainGroanHelm ||
                    sound == CombatSound.DeathRattle ||
                    sound == CombatSound.EffortGrunt
                )
        ) {
            return
        }
        val pool = soundPool ?: return
        val variants = soundVariants[sound] ?: return
        if (variants.isEmpty()) return
        val soundId = variants[playRng.nextInt(variants.size)]
        val isReady = synchronized(loadedIds) { soundId in loadedIds }
        if (!isReady) return

        val pitchJitter = when (sound) {
            CombatSound.PainGroanLight,
            CombatSound.PainGroanHeavy,
            CombatSound.PainGroanHelm,
            CombatSound.DeathRattle,
            CombatSound.EffortGrunt -> 0.87f + playRng.nextFloat() * 0.25f
            CombatSound.SteelClashHigh,
            CombatSound.SteelClashLow,
            CombatSound.PlateRicochet,
            CombatSound.BoneBreak -> 0.93f + playRng.nextFloat() * 0.14f
            else -> 1.0f
        }

        val vol = when (sound) {
            CombatSound.Whoosh -> 0.30f
            CombatSound.EffortGrunt -> 0.56f
            CombatSound.PainGroanLight -> 0.82f
            CombatSound.PainGroanHeavy,
            CombatSound.PainGroanHelm,
            CombatSound.DeathRattle -> 0.94f
            CombatSound.BoneBreak,
            CombatSound.FleshGurgle -> 0.88f
            else -> 0.78f
        }
        val finalVol = (vol * volScale).coerceIn(0f, 1f)
        runCatching {
            pool.play(soundId, finalVol, finalVol, 1, 0, pitchJitter.coerceIn(0.5f, 2.0f))
        }
    }

    fun release() {
        released = true
        scope.cancel()
        synchronized(lobbyMusicLock) {
            runCatching { lobbyMusicPlayer?.stop() }
            runCatching { lobbyMusicPlayer?.release() }
            lobbyMusicPlayer = null
        }
        runCatching { soundPool?.release() }
        soundPool = null
        soundVariants.clear()
        synchronized(loadedIds) {
            loadedIds.clear()
        }
    }

    /**
     * Formant-filtered glottal voice synthesizer generating raw, raspy, Bloody Bastards-style
     * medieval groans, agonized yells, helmet-muffled screams, and bubbling death rattles.
     */
    private fun synthVocalGroan(
        duration: Double,
        startF0: Double,
        endF0: Double,
        f1Start: Double,
        f1End: Double,
        f2Start: Double,
        f2End: Double,
        f3: Double,
        rasp: Double,
        breath: Double,
        gurgle: Double,
        helmResonance: Boolean,
        seed: Int,
    ): ByteArray {
        val count = (sampleRate * duration).toInt()
        val samples = DoubleArray(count)
        val rng = Random(seed)

        val bp1 = BiquadBandpass()
        val bp2 = BiquadBandpass()
        val bp3 = BiquadBandpass()
        val helmBp = BiquadBandpass()

        var phase = 0.0
        var fryPhase = 0.0
        var noiseLp = 0.0
        var gurgleLp = 0.0
        var prevSmooth = 0.0

        for (i in 0 until count) {
            val u = i.toDouble() / count
            val t = i.toDouble() / sampleRate

            // Sharp intake attack, wavering agonized sustain, guttural tail drop
            val env = when {
                u < 0.06 -> (u / 0.06) * (u / 0.06)
                u < 0.35 -> 1.0 - (u - 0.06) * 0.22
                else -> (0.936 * exp(-(u - 0.35) * 3.1)).coerceAtLeast(0.0)
            }

            // Pain pitch drop with irregular strained quiver & vocal-cord fry
            val quiver = sin(2.0 * PI * (6.8 + u * 2.4) * t) * (5.5 + rasp * 6.0)
            val pitchJitter = (rng.nextDouble() - 0.5) * rasp * 8.0
            val f0 = (startF0 + (endF0 - startF0) * Math.pow(u, 0.72) + quiver + pitchJitter).coerceAtLeast(36.0)
            phase = (phase + f0 / sampleRate) % 1.0

            // Asymmetric Rosenberg-like glottal pulse (rich in low & mid harmonics)
            val glottal = if (phase < 0.42) {
                sin(PI * phase / 0.42)
            } else if (phase < 0.62) {
                cos(PI * (phase - 0.42) / 0.40) * 0.72 - 0.28
            } else {
                -0.28
            }

            // Sub-harmonic vocal fry / gravelly throat rasp
            fryPhase = (fryPhase + (f0 * 0.5) / sampleRate) % 1.0
            val subHarmonic = (if (fryPhase < 0.5) 1.0 else -1.0) * 0.35 * rasp

            // Breathy turbulent air passing strained cords
            val rawNoise = rng.nextDouble() * 2.0 - 1.0
            noiseLp = noiseLp * 0.62 + rawNoise * 0.38
            val air = noiseLp * breath * (0.55 + u * 0.95)

            // Wet bubbling throat gurgle for heavy injuries / death rattles
            val bubbleEnv = if (gurgle > 0.01) {
                val bFreq = 16.0 + sin(t * 9.0) * 6.5
                val bWave = sin(2.0 * PI * bFreq * t)
                val gate = if (bWave > 0.15) (bWave - 0.15) * 1.18 else 0.0
                val tailWeight = (u * 1.45).coerceIn(0.15, 1.0)
                1.0 - gurgle * tailWeight * 0.62 * (1.0 - gate)
            } else 1.0

            if (gurgle > 0.05) {
                gurgleLp = gurgleLp * 0.84 + rawNoise * 0.16
            }
            val wetBubble = gurgleLp * gurgle * u * 0.55

            val excitation = ((glottal + subHarmonic) * (0.85 + 0.15 * sin(t * 23.0)) + air + wetBubble) * bubbleEnv

            // Retune vocal-tract formants slowly as mouth closes from "AAH!" into "UHH..."
            if (i % 16 == 0) {
                val f1 = f1Start + (f1End - f1Start) * u
                val f2 = f2Start + (f2End - f2Start) * u
                bp1.configure(sampleRate.toDouble(), f1, q = 4.2)
                bp2.configure(sampleRate.toDouble(), f2, q = 5.4)
                bp3.configure(sampleRate.toDouble(), f3, q = 6.2)
                if (helmResonance) {
                    helmBp.configure(sampleRate.toDouble(), 390.0 + sin(u * PI) * 85.0, q = 5.8)
                }
            }

            val v = bp1.process(excitation) * 1.45 +
                bp2.process(excitation) * 0.92 +
                bp3.process(excitation) * 0.34

            var shaped = v * env * 1.35
            if (helmResonance) {
                // Hollow steel bucket muffling & faint iron ring
                val cavity = helmBp.process(shaped) * 1.55
                val ironRing = sin(2.0 * PI * 640.0 * t) * abs(shaped) * 0.18
                shaped = (shaped * 0.36 + cavity + ironRing)
            }

            // Soft grit saturation so voices punch through steel clashes
            val driven = shaped * 1.45
            val sat = driven / (1.0 + abs(driven) * 0.65)
            prevSmooth = prevSmooth * 0.14 + sat * 0.86
            samples[i] = prevSmooth.coerceIn(-0.98, 0.98)
        }
        return toPcm16(samples)
    }

    private fun synthFleshGurgle(seed: Int): ByteArray {
        val count = (sampleRate * 0.62).toInt()
        val samples = DoubleArray(count)
        val rng = Random(seed)
        val bp = BiquadBandpass()
        var lp = 0.0
        for (i in 0 until count) {
            val u = i.toDouble() / count
            val t = i.toDouble() / sampleRate
            if (i % 16 == 0) {
                val freq = 320.0 + 480.0 * abs(sin(t * 21.0 + sin(t * 7.0) * 1.8))
                bp.configure(sampleRate.toDouble(), freq, q = 3.2)
            }
            val n = rng.nextDouble() * 2.0 - 1.0
            lp = lp * 0.72 + n * 0.28
            val bubble = 0.35 + 0.65 * abs(sin(2.0 * PI * (12.0 + 9.0 * sin(t * 6.0)) * t))
            val env = exp(-u * 2.4) * (if (u < 0.05) u / 0.05 else 1.0)
            samples[i] = (bp.process(lp) * bubble * env * 2.6).coerceIn(-0.98, 0.98)
        }
        return toPcm16(samples)
    }

    private fun synthBoneBreak(seed: Int): ByteArray {
        val count = (sampleRate * 0.26).toInt()
        val samples = DoubleArray(count)
        val rng = Random(seed)
        val bp = BiquadBandpass()
        bp.configure(sampleRate.toDouble(), 1180.0, q = 2.4)
        for (i in 0 until count) {
            val t = i.toDouble() / sampleRate
            val n = rng.nextDouble() * 2.0 - 1.0
            val crack1 = bp.process(n) * exp(-t * 62.0) * 2.2
            val crack2 = if (t > 0.032) {
                val t2 = t - 0.032
                n * exp(-t2 * 48.0) * 0.95
            } else 0.0
            val hollow = sin(2.0 * PI * (240.0 - 120.0 * t) * t) * exp(-t * 26.0) * 0.72
            samples[i] = (crack1 + crack2 + hollow).coerceIn(-0.98, 0.98)
        }
        return toPcm16(samples)
    }

    private fun synthCoinPurse(seed: Int): ByteArray {
        val count = (sampleRate * 0.36).toInt()
        val samples = DoubleArray(count)
        val rng = Random(seed)
        val chimes = doubleArrayOf(2480.0, 3120.0, 3760.0, 4190.0)
        val delays = doubleArrayOf(0.0, 0.055, 0.115, 0.175)
        for (i in 0 until count) {
            val t = i.toDouble() / sampleRate
            var acc = 0.0
            for (c in chimes.indices) {
                val dt = t - delays[c]
                if (dt >= 0.0) {
                    val f = chimes[c] + (rng.nextDouble() - 0.5) * 8.0
                    acc += (sin(2.0 * PI * f * dt) * 0.28 + sin(2.0 * PI * f * 1.52 * dt) * 0.14) * exp(-dt * 26.0)
                }
            }
            samples[i] = acc.coerceIn(-0.95, 0.95)
        }
        return toPcm16(samples)
    }

    private fun synthArmorSlam(seed: Int): ByteArray {
        val count = (sampleRate * 0.44).toInt()
        val samples = DoubleArray(count)
        val rng = Random(seed)
        for (i in 0 until count) {
            val t = i.toDouble() / sampleRate
            val thud = sin(2.0 * PI * (72.0 - 38.0 * t) * t) * exp(-t * 10.5) * 0.85
            val clank1 = (sin(2.0 * PI * 420.0 * t) * 0.28 + sin(2.0 * PI * 685.0 * t) * 0.22 +
                sin(2.0 * PI * 1140.0 * t) * 0.14) * exp(-t * 16.0)
            val clank2 = if (t > 0.075) {
                val t2 = t - 0.075
                (sin(2.0 * PI * 510.0 * t2) * 0.20 + sin(2.0 * PI * 890.0 * t2) * 0.15) * exp(-t2 * 22.0)
            } else 0.0
            val grit = (rng.nextDouble() * 2.0 - 1.0) * exp(-t * 28.0) * 0.42
            samples[i] = (thud + clank1 + clank2 + grit).coerceIn(-0.98, 0.98)
        }
        return toPcm16(samples)
    }

    private fun synthSteelClash(baseFreq: Double, duration: Double, seed: Int): ByteArray {
        val count = (sampleRate * duration).toInt()
        val samples = DoubleArray(count)
        val rng = Random(seed)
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

    private fun synthPlatePing(seed: Int, pitchShift: Double): ByteArray {
        val count = (sampleRate * 0.34).toInt()
        val samples = DoubleArray(count)
        val rng = Random(seed)
        for (i in 0 until count) {
            val t = i.toDouble() / sampleRate
            val env = exp(-t * 14.0)
            val ping = (sin(2.0 * PI * 720.0 * pitchShift * t) * 0.45 +
                sin(2.0 * PI * 1140.0 * pitchShift * t) * 0.30 +
                sin(2.0 * PI * 1980.0 * pitchShift * t) * 0.16) * env
            val clack = (rng.nextDouble() * 2.0 - 1.0) * exp(-t * 70.0) * 0.65
            samples[i] = (ping + clack).coerceIn(-0.98, 0.98)
        }
        return toPcm16(samples)
    }

    private fun synthBluntCrunch(seed: Int): ByteArray {
        val count = (sampleRate * 0.28).toInt()
        val samples = DoubleArray(count)
        val rng = Random(seed)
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

    private fun synthFleshCut(seed: Int): ByteArray {
        val count = (sampleRate * 0.26).toInt()
        val samples = DoubleArray(count)
        val rng = Random(seed)
        var lp = 0.0
        for (i in 0 until count) {
            val t = i.toDouble() / sampleRate
            val raw = rng.nextDouble() * 2.0 - 1.0
            lp = lp * 0.50 + raw * 0.50
            val slice = lp * exp(-t * 22.0) * 0.72
            val meat = sin(2.0 * PI * (155.0 - 95.0 * t) * t) * exp(-t * 18.0) * 0.58
            samples[i] = (slice + meat).coerceIn(-0.98, 0.98)
        }
        return toPcm16(samples)
    }

    private fun synthThud(baseFreq: Double, duration: Double, seed: Int): ByteArray {
        val count = (sampleRate * duration).toInt()
        val samples = DoubleArray(count)
        val rng = Random(seed)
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

    private class BiquadBandpass {
        private var b0 = 0.0
        private var b1 = 0.0
        private var b2 = 0.0
        private var a1 = 0.0
        private var a2 = 0.0
        private var x1 = 0.0
        private var x2 = 0.0
        private var y1 = 0.0
        private var y2 = 0.0

        fun configure(sampleRate: Double, freq: Double, q: Double) {
            val safeFreq = freq.coerceIn(60.0, sampleRate * 0.42)
            val omega = 2.0 * PI * safeFreq / sampleRate
            val sinO = sin(omega)
            val cosO = cos(omega)
            val alpha = sinO / (2.0 * q)
            val a0 = 1.0 + alpha
            b0 = alpha / a0
            b1 = 0.0
            b2 = -alpha / a0
            a1 = (-2.0 * cosO) / a0
            a2 = (1.0 - alpha) / a0
        }

        fun process(x: Double): Double {
            val y = b0 * x + b1 * x1 + b2 * x2 - a1 * y1 - a2 * y2
            x2 = x1
            x1 = x
            y2 = y1
            y1 = y
            return y
        }
    }
}
