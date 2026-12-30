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
 * - Plays looping lobby music (R.raw.cold_steel_falling) strictly while in lobby screens & foregrounded
 * - Supports polyphonic playback with per-hit pitch jitter
 */
class AudioEngine(
    private val cacheDir: File? = null,
    private val appContext: Context? = null,
) {
    private val sampleRate = 22050
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val soundVariants = ConcurrentHashMap<CombatSound, IntArray>()
    private val lastVariantIndex = ConcurrentHashMap<CombatSound, Int>()
    private val loadedIds = HashSet<Int>(64)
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

            val sfxDir = File(rootCacheDir, "ironbound_sfx_v4").apply { mkdirs() }
            // Remove older cached banks so updated clean groan variants always take effect immediately
            runCatching {
                File(rootCacheDir, "ironbound_sfx_v1").takeIf { it.exists() }?.deleteRecursively()
                File(rootCacheDir, "ironbound_sfx_v2").takeIf { it.exists() }?.deleteRecursively()
                File(rootCacheDir, "ironbound_sfx_v3").takeIf { it.exists() }?.deleteRecursively()
            }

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

            loadVariants(CombatSound.DragonRoar, listOf(
                { synthDragonRoar(duration = 1.45, seed = 1101, baseShift = 1.0) },
                { synthDragonRoar(duration = 1.32, seed = 1102, baseShift = 1.12) },
            ))
            loadVariants(CombatSound.DragonFire, listOf(
                { synthDragonFire(duration = 0.85, seed = 1201) },
                { synthDragonFire(duration = 0.78, seed = 1202) },
            ))

            // Load both user-supplied groan samples and interleave distinct vocal variations per hit
            val baseGroanList = loadAllBaseGroanSamples()
            if (baseGroanList.isNotEmpty()) {
                fun pickBase(idx: Int): DoubleArray = baseGroanList[idx % baseGroanList.size]
                val baseGroanSamples = pickBase(0)
                val altGroanSamples = pickBase(1)
                loadVariants(CombatSound.PainGroanLight, listOf(
                    {
                        transformGroanSample(
                            base = baseGroanSamples,
                            speedStart = 1.06, speedEnd = 0.98,
                            trimStartFrac = 0.00, trimEndFrac = 0.68,
                            f1 = 580.0, f2 = 1160.0, f3 = 2350.0, formantMix = 0.24,
                            subGrowl = 0.0, rasp = 0.08, breath = 0.08, gurgle = 0.0,
                            tremoloHz = 0.0, tremoloDepth = 0.0, helmFreq = 0.0,
                            reverbTail = 0.04, seed = 211,
                        )
                    },
                    {
                        transformGroanSample(
                            base = baseGroanSamples,
                            speedStart = 1.20, speedEnd = 1.08,
                            trimStartFrac = 0.02, trimEndFrac = 0.62,
                            f1 = 720.0, f2 = 1380.0, f3 = 2650.0, formantMix = 0.28,
                            subGrowl = 0.0, rasp = 0.10, breath = 0.12, gurgle = 0.0,
                            tremoloHz = 0.0, tremoloDepth = 0.0, helmFreq = 0.0,
                            reverbTail = 0.03, seed = 212,
                        )
                    },
                    {
                        transformGroanSample(
                            base = baseGroanSamples,
                            speedStart = 0.96, speedEnd = 0.88,
                            trimStartFrac = 0.04, trimEndFrac = 0.78,
                            f1 = 500.0, f2 = 980.0, f3 = 2050.0, formantMix = 0.26,
                            subGrowl = 0.08, rasp = 0.12, breath = 0.08, gurgle = 0.0,
                            tremoloHz = 7.2, tremoloDepth = 0.08, helmFreq = 0.0,
                            reverbTail = 0.05, seed = 213,
                        )
                    },
                    {
                        transformGroanSample(
                            base = baseGroanSamples,
                            speedStart = 1.14, speedEnd = 0.98,
                            trimStartFrac = 0.08, trimEndFrac = 0.72,
                            f1 = 640.0, f2 = 1480.0, f3 = 2580.0, formantMix = 0.30,
                            subGrowl = 0.0, rasp = 0.12, breath = 0.14, gurgle = 0.0,
                            tremoloHz = 8.6, tremoloDepth = 0.08, helmFreq = 0.0,
                            reverbTail = 0.04, seed = 214,
                        )
                    },
                    {
                        transformGroanSample(
                            base = baseGroanSamples,
                            speedStart = 1.00, speedEnd = 0.94,
                            trimStartFrac = 0.00, trimEndFrac = 0.64,
                            f1 = 540.0, f2 = 1040.0, f3 = 2180.0, formantMix = 0.14,
                            subGrowl = 0.04, rasp = 0.06, breath = 0.06, gurgle = 0.0,
                            tremoloHz = 0.0, tremoloDepth = 0.0, helmFreq = 0.0,
                            reverbTail = 0.02, seed = 215,
                        )
                    },
                    {
                        transformGroanSample(
                            base = baseGroanSamples,
                            speedStart = 1.28, speedEnd = 1.12,
                            trimStartFrac = 0.05, trimEndFrac = 0.66,
                            f1 = 760.0, f2 = 1280.0, f3 = 2740.0, formantMix = 0.26,
                            subGrowl = 0.0, rasp = 0.10, breath = 0.12, gurgle = 0.04,
                            tremoloHz = 0.0, tremoloDepth = 0.0, helmFreq = 0.0,
                            reverbTail = 0.03, seed = 216,
                        )
                    },
                    {
                        transformGroanSample(
                            base = altGroanSamples,
                            speedStart = 1.04, speedEnd = 0.94,
                            trimStartFrac = 0.00, trimEndFrac = 0.88,
                            f1 = 600.0, f2 = 1180.0, f3 = 2380.0, formantMix = 0.20,
                            subGrowl = 0.04, rasp = 0.08, breath = 0.10, gurgle = 0.0,
                            tremoloHz = 0.0, tremoloDepth = 0.0, helmFreq = 0.0,
                            reverbTail = 0.04, seed = 221,
                        )
                    },
                    {
                        transformGroanSample(
                            base = altGroanSamples,
                            speedStart = 1.20, speedEnd = 1.04,
                            trimStartFrac = 0.02, trimEndFrac = 0.78,
                            f1 = 720.0, f2 = 1380.0, f3 = 2640.0, formantMix = 0.26,
                            subGrowl = 0.0, rasp = 0.10, breath = 0.12, gurgle = 0.0,
                            tremoloHz = 8.0, tremoloDepth = 0.08, helmFreq = 0.0,
                            reverbTail = 0.03, seed = 222,
                        )
                    },
                    {
                        transformGroanSample(
                            base = altGroanSamples,
                            speedStart = 0.94, speedEnd = 0.86,
                            trimStartFrac = 0.00, trimEndFrac = 0.96,
                            f1 = 500.0, f2 = 960.0, f3 = 2040.0, formantMix = 0.26,
                            subGrowl = 0.08, rasp = 0.12, breath = 0.08, gurgle = 0.0,
                            tremoloHz = 6.8, tremoloDepth = 0.08, helmFreq = 0.0,
                            reverbTail = 0.05, seed = 223,
                        )
                    },
                ))
                loadVariants(CombatSound.PainGroanHeavy, listOf(
                    {
                        transformGroanSample(
                            base = baseGroanSamples,
                            speedStart = 0.98, speedEnd = 0.86,
                            trimStartFrac = 0.00, trimEndFrac = 1.00,
                            f1 = 590.0, f2 = 1140.0, f3 = 2340.0, formantMix = 0.26,
                            subGrowl = 0.08, rasp = 0.14, breath = 0.12, gurgle = 0.06,
                            tremoloHz = 7.8, tremoloDepth = 0.12, helmFreq = 0.0,
                            reverbTail = 0.10, seed = 311,
                        )
                    },
                    {
                        transformGroanSample(
                            base = baseGroanSamples,
                            speedStart = 0.88, speedEnd = 0.78,
                            trimStartFrac = 0.00, trimEndFrac = 1.00,
                            f1 = 480.0, f2 = 920.0, f3 = 1980.0, formantMix = 0.30,
                            subGrowl = 0.14, rasp = 0.18, breath = 0.12, gurgle = 0.08,
                            tremoloHz = 6.4, tremoloDepth = 0.12, helmFreq = 0.0,
                            reverbTail = 0.12, seed = 312,
                        )
                    },
                    {
                        transformGroanSample(
                            base = baseGroanSamples,
                            speedStart = 1.12, speedEnd = 0.92,
                            trimStartFrac = 0.00, trimEndFrac = 0.98,
                            f1 = 760.0, f2 = 1440.0, f3 = 2680.0, formantMix = 0.30,
                            subGrowl = 0.04, rasp = 0.16, breath = 0.16, gurgle = 0.05,
                            tremoloHz = 9.8, tremoloDepth = 0.10, helmFreq = 0.0,
                            reverbTail = 0.10, seed = 313,
                        )
                    },
                    {
                        transformGroanSample(
                            base = baseGroanSamples,
                            speedStart = 0.92, speedEnd = 0.82,
                            trimStartFrac = 0.02, trimEndFrac = 1.00,
                            f1 = 520.0, f2 = 1020.0, f3 = 2160.0, formantMix = 0.18,
                            subGrowl = 0.10, rasp = 0.14, breath = 0.14, gurgle = 0.10,
                            tremoloHz = 7.2, tremoloDepth = 0.14, helmFreq = 0.0,
                            reverbTail = 0.11, seed = 314,
                        )
                    },
                    {
                        transformGroanSample(
                            base = baseGroanSamples,
                            speedStart = 1.06, speedEnd = 0.88,
                            trimStartFrac = 0.00, trimEndFrac = 1.00,
                            f1 = 680.0, f2 = 1280.0, f3 = 2500.0, formantMix = 0.28,
                            subGrowl = 0.06, rasp = 0.18, breath = 0.16, gurgle = 0.08,
                            tremoloHz = 8.8, tremoloDepth = 0.10, helmFreq = 0.0,
                            reverbTail = 0.09, seed = 315,
                        )
                    },
                    {
                        transformGroanSample(
                            base = baseGroanSamples,
                            speedStart = 0.90, speedEnd = 0.80,
                            trimStartFrac = 0.00, trimEndFrac = 0.94,
                            f1 = 500.0, f2 = 1080.0, f3 = 2080.0, formantMix = 0.24,
                            subGrowl = 0.12, rasp = 0.16, breath = 0.12, gurgle = 0.10,
                            tremoloHz = 6.8, tremoloDepth = 0.12, helmFreq = 0.0,
                            reverbTail = 0.11, seed = 316,
                        )
                    },
                    {
                        transformGroanSample(
                            base = altGroanSamples,
                            speedStart = 1.00, speedEnd = 0.86,
                            trimStartFrac = 0.00, trimEndFrac = 1.00,
                            f1 = 580.0, f2 = 1120.0, f3 = 2300.0, formantMix = 0.24,
                            subGrowl = 0.10, rasp = 0.16, breath = 0.14, gurgle = 0.08,
                            tremoloHz = 8.0, tremoloDepth = 0.12, helmFreq = 0.0,
                            reverbTail = 0.10, seed = 321,
                        )
                    },
                    {
                        transformGroanSample(
                            base = altGroanSamples,
                            speedStart = 0.88, speedEnd = 0.76,
                            trimStartFrac = 0.00, trimEndFrac = 1.00,
                            f1 = 490.0, f2 = 940.0, f3 = 1980.0, formantMix = 0.30,
                            subGrowl = 0.14, rasp = 0.18, breath = 0.14, gurgle = 0.10,
                            tremoloHz = 6.6, tremoloDepth = 0.14, helmFreq = 0.0,
                            reverbTail = 0.12, seed = 322,
                        )
                    },
                    {
                        transformGroanSample(
                            base = altGroanSamples,
                            speedStart = 1.12, speedEnd = 0.90,
                            trimStartFrac = 0.00, trimEndFrac = 1.00,
                            f1 = 710.0, f2 = 1360.0, f3 = 2600.0, formantMix = 0.28,
                            subGrowl = 0.06, rasp = 0.16, breath = 0.14, gurgle = 0.06,
                            tremoloHz = 9.4, tremoloDepth = 0.12, helmFreq = 0.0,
                            reverbTail = 0.10, seed = 323,
                        )
                    },
                ))
                loadVariants(CombatSound.PainGroanHelm, listOf(
                    {
                        transformGroanSample(
                            base = baseGroanSamples,
                            speedStart = 1.00, speedEnd = 0.90,
                            trimStartFrac = 0.00, trimEndFrac = 0.92,
                            f1 = 520.0, f2 = 960.0, f3 = 1920.0, formantMix = 0.30,
                            subGrowl = 0.06, rasp = 0.12, breath = 0.10, gurgle = 0.04,
                            tremoloHz = 7.4, tremoloDepth = 0.08, helmFreq = 440.0,
                            reverbTail = 0.10, seed = 411,
                        )
                    },
                    {
                        transformGroanSample(
                            base = baseGroanSamples,
                            speedStart = 1.12, speedEnd = 0.96,
                            trimStartFrac = 0.02, trimEndFrac = 0.86,
                            f1 = 640.0, f2 = 1180.0, f3 = 2160.0, formantMix = 0.32,
                            subGrowl = 0.0, rasp = 0.14, breath = 0.12, gurgle = 0.04,
                            tremoloHz = 8.4, tremoloDepth = 0.10, helmFreq = 510.0,
                            reverbTail = 0.09, seed = 412,
                        )
                    },
                    {
                        transformGroanSample(
                            base = baseGroanSamples,
                            speedStart = 0.90, speedEnd = 0.80,
                            trimStartFrac = 0.00, trimEndFrac = 1.00,
                            f1 = 460.0, f2 = 860.0, f3 = 1820.0, formantMix = 0.34,
                            subGrowl = 0.10, rasp = 0.16, breath = 0.10, gurgle = 0.06,
                            tremoloHz = 6.6, tremoloDepth = 0.10, helmFreq = 395.0,
                            reverbTail = 0.11, seed = 413,
                        )
                    },
                    {
                        transformGroanSample(
                            base = baseGroanSamples,
                            speedStart = 1.06, speedEnd = 0.92,
                            trimStartFrac = 0.04, trimEndFrac = 0.88,
                            f1 = 560.0, f2 = 1060.0, f3 = 2040.0, formantMix = 0.28,
                            subGrowl = 0.04, rasp = 0.14, breath = 0.12, gurgle = 0.04,
                            tremoloHz = 8.0, tremoloDepth = 0.08, helmFreq = 540.0,
                            reverbTail = 0.10, seed = 414,
                        )
                    },
                    {
                        transformGroanSample(
                            base = baseGroanSamples,
                            speedStart = 0.94, speedEnd = 0.84,
                            trimStartFrac = 0.00, trimEndFrac = 0.96,
                            f1 = 490.0, f2 = 920.0, f3 = 1880.0, formantMix = 0.24,
                            subGrowl = 0.08, rasp = 0.12, breath = 0.10, gurgle = 0.06,
                            tremoloHz = 7.0, tremoloDepth = 0.10, helmFreq = 465.0,
                            reverbTail = 0.10, seed = 415,
                        )
                    },
                    {
                        transformGroanSample(
                            base = altGroanSamples,
                            speedStart = 0.98, speedEnd = 0.86,
                            trimStartFrac = 0.00, trimEndFrac = 1.00,
                            f1 = 510.0, f2 = 940.0, f3 = 1940.0, formantMix = 0.30,
                            subGrowl = 0.08, rasp = 0.14, breath = 0.10, gurgle = 0.06,
                            tremoloHz = 7.4, tremoloDepth = 0.10, helmFreq = 425.0,
                            reverbTail = 0.11, seed = 421,
                        )
                    },
                    {
                        transformGroanSample(
                            base = altGroanSamples,
                            speedStart = 1.10, speedEnd = 0.92,
                            trimStartFrac = 0.02, trimEndFrac = 0.96,
                            f1 = 600.0, f2 = 1120.0, f3 = 2120.0, formantMix = 0.30,
                            subGrowl = 0.04, rasp = 0.14, breath = 0.12, gurgle = 0.04,
                            tremoloHz = 8.4, tremoloDepth = 0.08, helmFreq = 515.0,
                            reverbTail = 0.10, seed = 422,
                        )
                    },
                ))
                loadVariants(CombatSound.DeathRattle, listOf(
                    {
                        transformGroanSample(
                            base = baseGroanSamples,
                            speedStart = 0.96, speedEnd = 0.72,
                            trimStartFrac = 0.00, trimEndFrac = 1.00,
                            f1 = 620.0, f2 = 1140.0, f3 = 2300.0, formantMix = 0.28,
                            subGrowl = 0.10, rasp = 0.20, breath = 0.18, gurgle = 0.26,
                            tremoloHz = 7.6, tremoloDepth = 0.18, helmFreq = 0.0,
                            reverbTail = 0.18, seed = 511,
                        )
                    },
                    {
                        transformGroanSample(
                            base = baseGroanSamples,
                            speedStart = 0.86, speedEnd = 0.68,
                            trimStartFrac = 0.00, trimEndFrac = 1.00,
                            f1 = 500.0, f2 = 940.0, f3 = 2000.0, formantMix = 0.32,
                            subGrowl = 0.16, rasp = 0.22, breath = 0.20, gurgle = 0.32,
                            tremoloHz = 6.4, tremoloDepth = 0.20, helmFreq = 0.0,
                            reverbTail = 0.20, seed = 512,
                        )
                    },
                    {
                        transformGroanSample(
                            base = baseGroanSamples,
                            speedStart = 1.08, speedEnd = 0.76,
                            trimStartFrac = 0.00, trimEndFrac = 1.00,
                            f1 = 740.0, f2 = 1360.0, f3 = 2560.0, formantMix = 0.30,
                            subGrowl = 0.06, rasp = 0.20, breath = 0.22, gurgle = 0.24,
                            tremoloHz = 9.0, tremoloDepth = 0.16, helmFreq = 0.0,
                            reverbTail = 0.18, seed = 513,
                        )
                    },
                    {
                        transformGroanSample(
                            base = baseGroanSamples,
                            speedStart = 0.90, speedEnd = 0.70,
                            trimStartFrac = 0.00, trimEndFrac = 1.00,
                            f1 = 520.0, f2 = 960.0, f3 = 2020.0, formantMix = 0.32,
                            subGrowl = 0.12, rasp = 0.20, breath = 0.18, gurgle = 0.28,
                            tremoloHz = 7.0, tremoloDepth = 0.18, helmFreq = 450.0,
                            reverbTail = 0.20, seed = 514,
                        )
                    },
                    {
                        transformGroanSample(
                            base = baseGroanSamples,
                            speedStart = 1.00, speedEnd = 0.76,
                            trimStartFrac = 0.02, trimEndFrac = 1.00,
                            f1 = 580.0, f2 = 1080.0, f3 = 2200.0, formantMix = 0.20,
                            subGrowl = 0.10, rasp = 0.18, breath = 0.16, gurgle = 0.26,
                            tremoloHz = 8.0, tremoloDepth = 0.16, helmFreq = 0.0,
                            reverbTail = 0.18, seed = 515,
                        )
                    },
                    {
                        transformGroanSample(
                            base = altGroanSamples,
                            speedStart = 0.92, speedEnd = 0.70,
                            trimStartFrac = 0.00, trimEndFrac = 1.00,
                            f1 = 540.0, f2 = 1020.0, f3 = 2100.0, formantMix = 0.28,
                            subGrowl = 0.12, rasp = 0.22, breath = 0.20, gurgle = 0.30,
                            tremoloHz = 6.8, tremoloDepth = 0.18, helmFreq = 0.0,
                            reverbTail = 0.20, seed = 521,
                        )
                    },
                    {
                        transformGroanSample(
                            base = altGroanSamples,
                            speedStart = 1.04, speedEnd = 0.74,
                            trimStartFrac = 0.00, trimEndFrac = 1.00,
                            f1 = 680.0, f2 = 1280.0, f3 = 2420.0, formantMix = 0.26,
                            subGrowl = 0.08, rasp = 0.20, breath = 0.18, gurgle = 0.26,
                            tremoloHz = 8.4, tremoloDepth = 0.16, helmFreq = 440.0,
                            reverbTail = 0.18, seed = 522,
                        )
                    },
                ))
                loadVariants(CombatSound.EffortGrunt, listOf(
                    {
                        transformGroanSample(
                            base = baseGroanSamples,
                            speedStart = 1.22, speedEnd = 1.08,
                            trimStartFrac = 0.00, trimEndFrac = 0.40,
                            f1 = 560.0, f2 = 1060.0, f3 = 2240.0, formantMix = 0.24,
                            subGrowl = 0.0, rasp = 0.10, breath = 0.12, gurgle = 0.0,
                            tremoloHz = 0.0, tremoloDepth = 0.0, helmFreq = 0.0,
                            reverbTail = 0.02, seed = 611,
                        )
                    },
                    {
                        transformGroanSample(
                            base = baseGroanSamples,
                            speedStart = 1.04, speedEnd = 0.94,
                            trimStartFrac = 0.04, trimEndFrac = 0.44,
                            f1 = 500.0, f2 = 960.0, f3 = 2080.0, formantMix = 0.26,
                            subGrowl = 0.06, rasp = 0.12, breath = 0.10, gurgle = 0.0,
                            tremoloHz = 0.0, tremoloDepth = 0.0, helmFreq = 0.0,
                            reverbTail = 0.02, seed = 612,
                        )
                    },
                    {
                        transformGroanSample(
                            base = baseGroanSamples,
                            speedStart = 1.32, speedEnd = 1.16,
                            trimStartFrac = 0.02, trimEndFrac = 0.38,
                            f1 = 680.0, f2 = 1320.0, f3 = 2580.0, formantMix = 0.26,
                            subGrowl = 0.0, rasp = 0.10, breath = 0.14, gurgle = 0.0,
                            tremoloHz = 0.0, tremoloDepth = 0.0, helmFreq = 0.0,
                            reverbTail = 0.02, seed = 613,
                        )
                    },
                    {
                        transformGroanSample(
                            base = baseGroanSamples,
                            speedStart = 1.12, speedEnd = 1.00,
                            trimStartFrac = 0.06, trimEndFrac = 0.46,
                            f1 = 580.0, f2 = 1140.0, f3 = 2300.0, formantMix = 0.16,
                            subGrowl = 0.04, rasp = 0.08, breath = 0.10, gurgle = 0.0,
                            tremoloHz = 0.0, tremoloDepth = 0.0, helmFreq = 0.0,
                            reverbTail = 0.02, seed = 614,
                        )
                    },
                    {
                        transformGroanSample(
                            base = altGroanSamples,
                            speedStart = 1.18, speedEnd = 1.04,
                            trimStartFrac = 0.00, trimEndFrac = 0.55,
                            f1 = 560.0, f2 = 1080.0, f3 = 2260.0, formantMix = 0.22,
                            subGrowl = 0.04, rasp = 0.10, breath = 0.12, gurgle = 0.0,
                            tremoloHz = 0.0, tremoloDepth = 0.0, helmFreq = 0.0,
                            reverbTail = 0.02, seed = 621,
                        )
                    },
                    {
                        transformGroanSample(
                            base = altGroanSamples,
                            speedStart = 1.28, speedEnd = 1.14,
                            trimStartFrac = 0.02, trimEndFrac = 0.52,
                            f1 = 680.0, f2 = 1320.0, f3 = 2560.0, formantMix = 0.26,
                            subGrowl = 0.0, rasp = 0.10, breath = 0.12, gurgle = 0.0,
                            tremoloHz = 0.0, tremoloDepth = 0.0, helmFreq = 0.0,
                            reverbTail = 0.02, seed = 622,
                        )
                    },
                ))
            } else {
                // Fallback formant-synthesized medieval vocal bank when raw resource is unavailable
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
            val afd = ctx.resources.openRawResourceFd(R.raw.cold_steel_falling) ?: return null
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
        // Avoid repeating the exact same vocal variant back-to-back
        val chosenIdx = if (variants.size > 1) {
            val prev = lastVariantIndex[sound] ?: -1
            var candidate = playRng.nextInt(variants.size)
            if (candidate == prev) {
                candidate = (candidate + 1 + playRng.nextInt(variants.size - 1)) % variants.size
            }
            lastVariantIndex[sound] = candidate
            candidate
        } else {
            0
        }
        val soundId = variants[chosenIdx]
        val isReady = synchronized(loadedIds) { soundId in loadedIds }
        if (!isReady) return

        val pitchJitter = when (sound) {
            CombatSound.PainGroanLight -> 0.92f + playRng.nextFloat() * 0.24f
            CombatSound.PainGroanHeavy -> 0.90f + playRng.nextFloat() * 0.22f
            CombatSound.PainGroanHelm -> 0.91f + playRng.nextFloat() * 0.20f
            CombatSound.DeathRattle -> 0.86f + playRng.nextFloat() * 0.20f
            CombatSound.EffortGrunt -> 0.94f + playRng.nextFloat() * 0.24f
            CombatSound.SteelClashHigh,
            CombatSound.SteelClashLow,
            CombatSound.PlateRicochet,
            CombatSound.BoneBreak -> 0.93f + playRng.nextFloat() * 0.14f
            else -> 1.0f
        }

        val volJitter = when (sound) {
            CombatSound.PainGroanLight,
            CombatSound.PainGroanHeavy,
            CombatSound.PainGroanHelm,
            CombatSound.DeathRattle,
            CombatSound.EffortGrunt -> 0.88f + playRng.nextFloat() * 0.14f
            else -> 1.0f
        }

        val vol = when (sound) {
            CombatSound.Whoosh -> 0.28f
            CombatSound.EffortGrunt -> 0.46f
            CombatSound.PainGroanLight -> 0.62f
            CombatSound.PainGroanHeavy,
            CombatSound.PainGroanHelm,
            CombatSound.DeathRattle -> 0.70f
            CombatSound.DragonRoar -> 0.88f
            CombatSound.DragonFire -> 0.80f
            CombatSound.BoneBreak,
            CombatSound.FleshGurgle -> 0.76f
            else -> 0.72f
        }
        val finalVol = (vol * volScale * volJitter).coerceIn(0f, 1f)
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
        lastVariantIndex.clear()
        synchronized(loadedIds) {
            loadedIds.clear()
        }
    }

    /**
     * Reads the bundled mono/stereo 16-bit PCM WAV groan resource (`R.raw.groan_base`) and
     * smoothly upsamples it to [sampleRate] using cubic interpolation.
     */
    internal fun decodeWavToMono22k(bytes: ByteArray): DoubleArray? {
        if (bytes.size < 44) return null
        if (bytes[0] != 'R'.code.toByte() || bytes[1] != 'I'.code.toByte() ||
            bytes[2] != 'F'.code.toByte() || bytes[3] != 'F'.code.toByte() ||
            bytes[8] != 'W'.code.toByte() || bytes[9] != 'A'.code.toByte() ||
            bytes[10] != 'V'.code.toByte() || bytes[11] != 'E'.code.toByte()
        ) {
            return null
        }

        fun readU16(off: Int): Int =
            (bytes[off].toInt() and 0xFF) or ((bytes[off + 1].toInt() and 0xFF) shl 8)

        fun readI16(off: Int): Int =
            ((bytes[off].toInt() and 0xFF) or (bytes[off + 1].toInt() shl 8)).toShort().toInt()

        fun readI32(off: Int): Int =
            (bytes[off].toInt() and 0xFF) or
                ((bytes[off + 1].toInt() and 0xFF) shl 8) or
                ((bytes[off + 2].toInt() and 0xFF) shl 16) or
                ((bytes[off + 3].toInt() and 0xFF) shl 24)

        var pos = 12
        var channels = 1
        var srcRate = 0
        var bitsPerSample = 16
        var audioFormat = 1
        var dataOffset = -1
        var dataSize = 0

        while (pos + 8 <= bytes.size) {
            val id = String(bytes, pos, 4, Charsets.US_ASCII)
            val chunkSize = readI32(pos + 4)
            val bodyPos = pos + 8
            if (chunkSize < 0 || bodyPos + chunkSize > bytes.size) break
            when (id) {
                "fmt " -> if (chunkSize >= 16) {
                    audioFormat = readU16(bodyPos)
                    channels = readU16(bodyPos + 2).coerceAtLeast(1)
                    srcRate = readI32(bodyPos + 4)
                    bitsPerSample = readU16(bodyPos + 14)
                }
                "data" -> {
                    dataOffset = bodyPos
                    dataSize = chunkSize
                    break
                }
            }
            pos = bodyPos + chunkSize + (chunkSize and 1)
        }

        if (audioFormat != 1 || bitsPerSample != 16 || srcRate <= 0 || dataOffset < 0 || dataSize <= 0) {
            return null
        }

        val frameBytes = channels * 2
        val frameCount = dataSize / frameBytes
        if (frameCount < 4) return null
        val mono = DoubleArray(frameCount)
        var meanSum = 0.0
        for (i in 0 until frameCount) {
            var sum = 0.0
            val fOff = dataOffset + i * frameBytes
            for (c in 0 until channels) {
                sum += readI16(fOff + c * 2) / 32768.0
            }
            val v = sum / channels
            mono[i] = v
            meanSum += v
        }
        val dcOffset = meanSum / frameCount
        var peak = 1e-6
        for (i in mono.indices) {
            val centered = mono[i] - dcOffset
            mono[i] = centered
            val a = abs(centered)
            if (a > peak) peak = a
        }
        // Leave generous headroom so downstream resampling & filters never clip
        val norm = (0.78 / peak).coerceAtMost(1.8)
        for (i in mono.indices) mono[i] *= norm

        if (srcRate == sampleRate) return mono

        val outCount = ((frameCount.toLong() * sampleRate) / srcRate).toInt().coerceAtLeast(4)
        val out = DoubleArray(outCount)
        val ratio = srcRate.toDouble() / sampleRate.toDouble()
        for (i in 0 until outCount) {
            val srcPos = i * ratio
            val idx = srcPos.toInt().coerceIn(0, frameCount - 1)
            val t = srcPos - idx
            val p0 = mono[(idx - 1).coerceAtLeast(0)]
            val p1 = mono[idx]
            val p2 = mono[(idx + 1).coerceAtMost(frameCount - 1)]
            val p3 = mono[(idx + 2).coerceAtMost(frameCount - 1)]
            val v = 0.5 * (
                (2.0 * p1) +
                    (-p0 + p2) * t +
                    (2.0 * p0 - 5.0 * p1 + 4.0 * p2 - p3) * t * t +
                    (-p0 + 3.0 * p1 - 3.0 * p2 + p3) * t * t * t
                )
            out[i] = v.coerceIn(-0.90, 0.90)
        }
        return out
    }

    private fun loadAllBaseGroanSamples(): List<DoubleArray> {
        val ctx = appContext ?: return emptyList()
        val resIds = listOf(R.raw.groan_base, R.raw.groan_base_2)
        val result = ArrayList<DoubleArray>(resIds.size)
        for (resId in resIds) {
            val decoded = runCatching {
                ctx.resources.openRawResource(resId).use { input ->
                    decodeWavToMono22k(input.readBytes())
                }
            }.getOrNull()
            if (decoded != null && decoded.isNotEmpty()) {
                result.add(decoded)
            }
        }
        return result
    }

    /**
     * Shapes the user's groan sample into a genuinely distinct vocal performance by combining
     * time-varying pitch warp, slice trimming, vowel/vocal-tract formant resculpting, sub-octave
     * growl, breathy grit, agonized quiver, wet throat gurgle, helmet cavity resonance, and
     * short arena slapback.
     */
    internal fun transformGroanSample(
        base: DoubleArray,
        speedStart: Double,
        speedEnd: Double,
        trimStartFrac: Double,
        trimEndFrac: Double,
        f1: Double,
        f2: Double,
        f3: Double,
        formantMix: Double,
        subGrowl: Double,
        rasp: Double,
        breath: Double,
        gurgle: Double,
        tremoloHz: Double,
        tremoloDepth: Double,
        helmFreq: Double,
        reverbTail: Double,
        seed: Int,
    ): ByteArray {
        val startIdx = (trimStartFrac.coerceIn(0.0, 0.85) * base.size).toInt()
        val endIdx = (trimEndFrac.coerceIn(trimStartFrac + 0.12, 1.0) * base.size).toInt().coerceAtMost(base.size)
        val span = (endIdx - startIdx).coerceAtLeast(256)
        val avgSpeed = ((speedStart + speedEnd) * 0.5).coerceIn(0.35, 2.2)
        val bodyCount = (span / avgSpeed).toInt().coerceAtLeast(512)
        val tailCount = (sampleRate * reverbTail.coerceIn(0.0, 0.35)).toInt()
        val outCount = bodyCount + tailCount
        val dryBuf = DoubleArray(outCount)
        val out = DoubleArray(outCount)
        val rng = Random(seed)

        // Moderate-Q formant filters shift vocal character without booming bass peaks
        val bp1 = BiquadBandpass().apply { configure(sampleRate.toDouble(), f1.coerceAtLeast(320.0), q = 2.0) }
        val bp2 = BiquadBandpass().apply { configure(sampleRate.toDouble(), f2.coerceAtLeast(720.0), q = 2.6) }
        val bp3 = BiquadBandpass().apply { configure(sampleRate.toDouble(), f3.coerceAtLeast(1500.0), q = 3.0) }
        val warmthBp = BiquadBandpass().apply { configure(sampleRate.toDouble(), 260.0, q = 1.6) }
        val helmBp = if (helmFreq > 1.0) {
            BiquadBandpass().apply { configure(sampleRate.toDouble(), helmFreq.coerceAtLeast(320.0), q = 3.2) }
        } else {
            null
        }
        val breathBp = BiquadBandpass().apply { configure(sampleRate.toDouble(), (f2 * 1.45).coerceIn(1000.0, 3200.0), q = 1.4) }

        var srcPos = startIdx.toDouble()
        var envFollower = 0.0
        var noiseLp = 0.0
        var gurgleLp = 0.0

        // 1-pole high-pass (~115 Hz) strips sub-bass boom and DC drift cleanly
        val hpR = exp(-2.0 * PI * 115.0 / sampleRate)
        var inHpX = 0.0
        var inHpY = 0.0
        var outHpX = 0.0
        var outHpY = 0.0

        val delay1 = (sampleRate * 0.043).toInt().coerceAtLeast(1)
        val delay2 = (sampleRate * 0.089).toInt().coerceAtLeast(1)

        val safeFormantMix = formantMix.coerceIn(0.0, 0.45)
        val safeWarmth = subGrowl.coerceIn(0.0, 0.25)
        val safeRasp = rasp.coerceIn(0.0, 0.30)
        val safeBreath = breath.coerceIn(0.0, 0.28)
        val safeGurgle = gurgle.coerceIn(0.0, 0.38)

        for (i in 0 until outCount) {
            val t = i.toDouble() / sampleRate
            val rawVoice = if (i < bodyCount) {
                val u = i.toDouble() / bodyCount
                val curSpeed = (speedStart + (speedEnd - speedStart) * u).coerceIn(0.55, 2.0)
                val idx = srcPos.toInt().coerceIn(startIdx, endIdx - 1)
                val frac = (srcPos - idx).coerceIn(0.0, 1.0)
                val nextIdx = (idx + 1).coerceAtMost(endIdx - 1)
                val dryRaw = base[idx] * (1.0 - frac) + base[nextIdx] * frac
                srcPos = (srcPos + curSpeed).coerceAtMost((endIdx - 1).toDouble())

                // High-pass input to prevent sub-bass buildup when pitched down
                val dry = dryRaw - inHpX + hpR * inHpY
                inHpX = dryRaw
                inHpY = dry

                // Track voice amplitude envelope to drive breath & wet textures naturally
                val a = abs(dry)
                envFollower = if (a > envFollower) envFollower * 0.78 + a * 0.22 else envFollower * 0.992 + a * 0.008

                // Clean low-mid chest warmth (replaces harsh square-wave sub-octave buzz)
                val chestWarmth = if (safeWarmth > 0.01) warmthBp.process(dry) * safeWarmth * 0.45 else 0.0

                // Light breath turbulence riding the natural groan contour
                val n = rng.nextDouble() * 2.0 - 1.0
                noiseLp = noiseLp * 0.58 + n * 0.42
                val air = if (safeBreath > 0.01) breathBp.process(noiseLp) * (0.18 + envFollower * 0.95) * safeBreath * 0.42 else 0.0

                // Subtle wet bubbling modulation for heavy hits / death rattles
                val bubbleMod = if (safeGurgle > 0.01) {
                    val bFreq = 14.0 + sin(t * 7.5 + seed) * 5.0
                    val bWave = sin(2.0 * PI * bFreq * t)
                    val gate = if (bWave > 0.16) (bWave - 0.16) * 1.18 else 0.0
                    1.0 - safeGurgle * (0.20 + u * 0.65) * 0.40 * (1.0 - gate)
                } else {
                    1.0
                }
                if (safeGurgle > 0.01) {
                    gurgleLp = gurgleLp * 0.80 + n * 0.20
                }
                val wet = if (safeGurgle > 0.01) gurgleLp * envFollower * safeGurgle * u * 0.28 else 0.0

                // Vocal-tract formant resculpting shifts timbre cleanly while keeping natural clarity
                val fShaped = bp1.process(dry) * 0.68 + bp2.process(dry) * 0.65 + bp3.process(dry) * 0.40
                var voice = (dry * (1.0 - safeFormantMix * 0.55) + fShaped * safeFormantMix + chestWarmth + air + wet) * bubbleMod

                if (tremoloHz > 0.5 && tremoloDepth > 0.01) {
                    val td = tremoloDepth.coerceIn(0.0, 0.24)
                    val quiver = 1.0 - td * 0.5 + td * 0.5 * sin(2.0 * PI * tremoloHz * t + seed)
                    voice *= quiver
                }

                // Very gentle soft-knee saturation for subtle grit without clipping distortion
                val drive = 1.0 + safeRasp * 0.35
                voice = kotlin.math.tanh(voice * drive) / kotlin.math.tanh(drive)

                // Hollow steel bucket timbre when wearing a helmet (no harsh ring)
                if (helmBp != null) {
                    val cavity = helmBp.process(voice) * 0.95
                    val ironRing = sin(2.0 * PI * (helmFreq * 1.62) * t) * envFollower * 0.06
                    voice = voice * 0.52 + cavity * 0.58 + ironRing
                }

                // Smooth attack/release fades so trimmed clips never click
                val fadeIn = (i / (sampleRate * 0.014)).coerceIn(0.0, 1.0)
                val rem = bodyCount - 1 - i
                val fadeOut = (rem / (sampleRate * 0.050)).coerceIn(0.0, 1.0)
                voice * fadeIn * fadeOut
            } else {
                0.0
            }

            dryBuf[i] = rawVoice

            // Feedforward single-tap arena slapback (zero resonant comb feedback!)
            var wetOut = rawVoice
            if (tailCount > 0) {
                if (i >= delay1) wetOut += dryBuf[i - delay1] * 0.16
                if (i >= delay2) wetOut += dryBuf[i - delay2] * 0.08
            }

            // Final high-pass removes any remaining sub-bass boom & DC offset
            val hpOut = wetOut - outHpX + hpR * outHpY
            outHpX = wetOut
            outHpY = hpOut
            out[i] = hpOut
        }

        // Peak-normalize to clean headroom so overlapping SFX + groans never clip the mixer
        var peak = 1e-6
        for (v in out) {
            val a = abs(v)
            if (a > peak) peak = a
        }
        val gain = (0.68 / peak).coerceAtMost(1.8)
        for (i in out.indices) {
            out[i] = (out[i] * gain).coerceIn(-0.85, 0.85)
        }
        return toPcm16(out)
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

            // Smooth sub-harmonic chest tone (no harsh square wave)
            fryPhase = (fryPhase + (f0 * 0.5) / sampleRate) % 1.0
            val subHarmonic = sin(2.0 * PI * fryPhase) * 0.10 * rasp

            // Breathy turbulent air passing strained cords
            val rawNoise = rng.nextDouble() * 2.0 - 1.0
            noiseLp = noiseLp * 0.62 + rawNoise * 0.38
            val air = noiseLp * breath * (0.35 + u * 0.55)

            // Wet bubbling throat gurgle for heavy injuries / death rattles
            val bubbleEnv = if (gurgle > 0.01) {
                val bFreq = 16.0 + sin(t * 9.0) * 6.5
                val bWave = sin(2.0 * PI * bFreq * t)
                val gate = if (bWave > 0.15) (bWave - 0.15) * 1.18 else 0.0
                val tailWeight = (u * 1.35).coerceIn(0.15, 1.0)
                1.0 - gurgle * tailWeight * 0.42 * (1.0 - gate)
            } else 1.0

            if (gurgle > 0.05) {
                gurgleLp = gurgleLp * 0.84 + rawNoise * 0.16
            }
            val wetBubble = gurgleLp * gurgle * u * 0.28

            val excitation = ((glottal + subHarmonic) * (0.88 + 0.12 * sin(t * 20.0)) + air + wetBubble) * bubbleEnv

            // Retune vocal-tract formants slowly as mouth closes from "AAH!" into "UHH..."
            if (i % 16 == 0) {
                val f1 = f1Start + (f1End - f1Start) * u
                val f2 = f2Start + (f2End - f2Start) * u
                bp1.configure(sampleRate.toDouble(), f1.coerceAtLeast(320.0), q = 3.2)
                bp2.configure(sampleRate.toDouble(), f2.coerceAtLeast(700.0), q = 4.0)
                bp3.configure(sampleRate.toDouble(), f3.coerceAtLeast(1500.0), q = 4.5)
                if (helmResonance) {
                    helmBp.configure(sampleRate.toDouble(), 440.0 + sin(u * PI) * 85.0, q = 3.8)
                }
            }

            val v = bp1.process(excitation) * 0.85 +
                bp2.process(excitation) * 0.82 +
                bp3.process(excitation) * 0.36

            var shaped = v * env * 1.1
            if (helmResonance) {
                // Hollow steel bucket muffling without harsh ring
                val cavity = helmBp.process(shaped) * 0.95
                val ironRing = sin(2.0 * PI * 640.0 * t) * abs(shaped) * 0.06
                shaped = (shaped * 0.50 + cavity * 0.55 + ironRing)
            }

            // Gentle soft limiting for clean clarity
            val sat = kotlin.math.tanh(shaped * 0.95)
            prevSmooth = prevSmooth * 0.14 + sat * 0.86
            samples[i] = prevSmooth.coerceIn(-0.85, 0.85)
        }
        var peak = 1e-6
        for (v in samples) {
            val a = abs(v)
            if (a > peak) peak = a
        }
        val gain = (0.68 / peak).coerceAtMost(1.8)
        for (i in samples.indices) {
            samples[i] = (samples[i] * gain).coerceIn(-0.85, 0.85)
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

    private fun synthDragonRoar(duration: Double, seed: Int, baseShift: Double): ByteArray {
        val count = (sampleRate * duration).toInt()
        val samples = DoubleArray(count)
        val rng = Random(seed)
        val bp1 = BiquadBandpass().apply { configure(sampleRate.toDouble(), 240.0 * baseShift, q = 2.6) }
        val bp2 = BiquadBandpass().apply { configure(sampleRate.toDouble(), 620.0 * baseShift, q = 3.2) }
        val bp3 = BiquadBandpass().apply { configure(sampleRate.toDouble(), 1180.0 * baseShift, q = 3.8) }
        var phase = 0.0
        var subPhase = 0.0
        var lpNoise = 0.0
        for (i in 0 until count) {
            val t = i.toDouble() / sampleRate
            val frac = i.toDouble() / count
            val env = when {
                frac < 0.12 -> frac / 0.12
                frac < 0.58 -> 1.0 - (frac - 0.12) * 0.25
                else -> exp(-(frac - 0.58) * 3.8)
            }
            val pitchHz = (118.0 - 54.0 * frac + sin(t * 28.0) * 6.5) * baseShift
            phase += 2.0 * PI * pitchHz / sampleRate
            subPhase += PI * pitchHz / sampleRate
            val glottal = sin(phase) * 0.5 + sin(phase * 2.0) * 0.35 + sin(phase * 3.0) * 0.22 + sin(subPhase) * 0.42
            val noise = rng.nextDouble() * 2.0 - 1.0
            lpNoise = lpNoise * 0.80 + noise * 0.20
            val raw = glottal * 0.65 + lpNoise * 0.95
            val shaped = bp1.process(raw) * 0.95 + bp2.process(raw) * 0.55 + bp3.process(raw) * 0.28 + raw * 0.25
            val saturated = kotlin.math.tanh(shaped * 1.65)
            samples[i] = (saturated * env * 0.92).coerceIn(-0.98, 0.98)
        }
        return toPcm16(samples)
    }

    private fun synthDragonFire(duration: Double, seed: Int): ByteArray {
        val count = (sampleRate * duration).toInt()
        val samples = DoubleArray(count)
        val rng = Random(seed)
        val midBp = BiquadBandpass().apply { configure(sampleRate.toDouble(), 520.0, q = 0.9) }
        val highBp = BiquadBandpass().apply { configure(sampleRate.toDouble(), 1650.0, q = 1.4) }
        var lp = 0.0
        for (i in 0 until count) {
            val t = i.toDouble() / sampleRate
            val frac = i.toDouble() / count
            val env = when {
                frac < 0.08 -> frac / 0.08
                frac < 0.72 -> 0.86 + sin(t * 36.0) * 0.14
                else -> (1.0 - frac) / 0.28
            }
            val n = rng.nextDouble() * 2.0 - 1.0
            lp = lp * 0.84 + n * 0.16
            val crackle = if (rng.nextDouble() < 0.008) (rng.nextDouble() * 2.0 - 1.0) * 0.95 else 0.0
            val roar = lp * 1.35 + midBp.process(n) * 0.75 + highBp.process(n) * 0.36 + crackle
            samples[i] = (kotlin.math.tanh(roar * 1.2) * env * 0.84).coerceIn(-0.96, 0.96)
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
