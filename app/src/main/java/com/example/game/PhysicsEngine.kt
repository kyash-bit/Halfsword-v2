package com.example.game

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

/**
 * Pure Kotlin 2D physics simulation for Ironbound.
 * Coordinate system: X = horizontal meters (0 = arena center), Y = height above mud floor (0 = ground, +Y = up).
 */
class PhysicsEngine {

    companion object {
        const val ARENA_HALF_WIDTH = 4.6f
        const val GRAVITY = -14.5f
        const val FIXED_DT = 1f / 120f
        const val MIN_FIGHTER_SEPARATION = 0.56f
        private const val MAX_PARTICLES = 124
        private const val MAX_BLOOD_DECALS = 48
        private const val MAX_TRAIL_SAMPLES = 7
        private val nextDecalResetGen = java.util.concurrent.atomic.AtomicInteger(1)
    }

    lateinit var player: Fighter
    lateinit var enemy: Fighter

    val particles = ArrayList<Particle>(MAX_PARTICLES)
    val bloodDecals = ArrayList<BloodDecal>(MAX_BLOOD_DECALS)
    val callouts = ArrayList<FloatingCallout>(24)
    val droppedWeapons = ArrayList<DroppedWeapon>(4)
    val severedParts = ArrayList<SeveredPart>(4)
    val screenBloodDrops = ArrayList<ScreenBloodDrop>(8)
    val thrownProjectiles = ArrayList<ThrownProjectile>(28)
    private var crowdThrowTimer = 0f
    private var crowdThrowCount = 0
    private var crowdThrowTargetIsPlayer: Boolean? = null
    val dragon = DragonState()
    var bloodDecalsResetGen: Int = nextDecalResetGen.getAndIncrement()
        private set
    private var bloodPoolDirtyTimer = 0f
    private var bloodPoolPendingDirty = false
    private var activeGoreCount = 0
    private var activeFxCount = 0

    var hitStopTimer = 0f
    var shakeIntensity = 0f
    var screenShakeScale = 1.0f
    var hitStopEnabled = true
    var showCombatCallouts = true
    var shakeX = 0f
    var shakeY = 0f
    var camX = 0f
    var camY = 0.96f
    var camSpanX = 8.4f
    var boutTime = 0f
    var outcome = BoutOutcome.NONE
    var statusBanner = ""
    var statusBannerTimer = 0f

    // Match telemetry
    var landedHits = 0
    var parries = 0
    var gapCrits = 0
    var lastHitZone: HitZone? = null
    var lastHitTime = 0f

    // Sound event queue drained by the ViewModel each frame
    val soundQueue = ArrayList<CombatSound>(16)
    var hapticPulseStrength = 0f // 0..1 drained by UI

    private var accumulator = 0f
    private var particleOverwriteIdx = 0
    private val deadParticlePool = ArrayList<Particle>(64)
    private var segP1x = 0f
    private var segP1y = 0f
    private var segP2x = 0f
    private var segP2y = 0f
    private var segS = 0f
    private var segT = 0f
    private val ragdollInitVx = FloatArray(NodeIdx.COUNT)
    private val ragdollInitVy = FloatArray(NodeIdx.COUNT)
    private val aiDuelist = AiDuelist(0x5A3C91L)
    private val demoAiLeft = AiDuelist(0x1F9B47L)
    var isDemoMode = false
        private set
    var isLocalPvpMode = false
        private set
    var isMultiplayerMode = false
        private set
    var isMultiplayerHost = false
        private set
    var remoteEnemyInput = FighterControlInput()
    var localP2Input = FighterControlInput()
    var multiplayerOutcomeCode = "NONE"

    // Guest-side smooth snapshot interpolation targets (eliminates choppy stepping & input lag feel)
    private var guestHasSnapshot = false
    private var guestP1TargetX = -1.35f
    private var guestP1TargetVx = 0f
    private var guestP1TargetHandX = -0.99f
    private var guestP1TargetHandY = 1.24f
    private var guestP1TargetBladeAngle = 0.58f
    private var guestP1TargetLean = 0f
    private var guestP2TargetX = 1.35f
    private var guestP2TargetVx = 0f
    private var guestP2TargetHandX = 0.99f
    private var guestP2TargetHandY = 1.24f
    private var guestP2TargetBladeAngle = 2.56f
    private var guestP2TargetLean = 0f
    var cheats: CheatState = CheatState()
    var goreQuality: QualityLevel = QualityLevel.HIGH
    var effectsQuality: QualityLevel = QualityLevel.HIGH
    var detailsQuality: QualityLevel = QualityLevel.HIGH
    var performanceEnhancer: Boolean = false
    private var demoRestartTimer = 0f
    private var guestLastAppliedSeq = -1L
    private var guestLastAppliedRound = -1L
    private val rng = Random(System.nanoTime())

    private fun allowCheats(): Boolean = !isDemoMode && !isMultiplayerMode && !isLocalPvpMode

    fun applyQualitySettings(
        gore: QualityLevel,
        effects: QualityLevel,
        details: QualityLevel,
        enhancer: Boolean = performanceEnhancer,
    ) {
        goreQuality = gore
        effectsQuality = effects
        detailsQuality = details
        performanceEnhancer = enhancer

        if (gore == QualityLevel.NONE) {
            bloodDecals.clear()
            markDecalsReset()
            screenBloodDrops.clear()
            if (::player.isInitialized) {
                player.wounds.clear()
                player.woundCount = 0
                player.bloodCoat = 0f
                player.arterialSpurtTimer = 0f
            }
            if (::enemy.isInitialized) {
                enemy.wounds.clear()
                enemy.woundCount = 0
                enemy.bloodCoat = 0f
                enemy.arterialSpurtTimer = 0f
            }
            var i = 0
            while (i < particles.size) {
                if (isGoreParticle(particles[i].kind)) {
                    removeParticleAt(i)
                } else {
                    i++
                }
            }
        } else {
            val decalCap = maxBloodDecalsCap()
            if (bloodDecals.size > decalCap) {
                while (bloodDecals.size > decalCap) {
                    bloodDecals.removeAt(0)
                }
                markDecalsReset()
            }
            val dropCap = maxScreenBloodCap()
            while (screenBloodDrops.size > dropCap) {
                screenBloodDrops.removeAt(0)
            }
        }

        if (effects == QualityLevel.NONE) {
            shakeIntensity = 0f
            shakeX = 0f
            shakeY = 0f
            if (::player.isInitialized) player.trail.clear()
            if (::enemy.isInitialized) enemy.trail.clear()
            var i = 0
            while (i < particles.size) {
                val k = particles[i].kind
                if (k == ParticleKind.SPARK || k == ParticleKind.DUST ||
                    k == ParticleKind.WOOD || k == ParticleKind.SHOCK_RING
                ) {
                    removeParticleAt(i)
                } else {
                    i++
                }
            }
        } else {
            val trailCap = maxTrailSamplesCap()
            if (::player.isInitialized) {
                while (player.trail.size > trailCap) player.trail.removeAt(0)
            }
            if (::enemy.isInitialized) {
                while (enemy.trail.size > trailCap) enemy.trail.removeAt(0)
            }
        }

        trimParticlesToCategoryCaps()
    }

    private fun markDecalsReset() {
        bloodDecalsResetGen = nextDecalResetGen.getAndIncrement()
        bloodPoolPendingDirty = false
    }

    private fun isGoreParticle(kind: ParticleKind): Boolean = when (kind) {
        ParticleKind.BLOOD,
        ParticleKind.ARTERIAL_DROP,
        ParticleKind.BLOOD_MIST,
        ParticleKind.FLESH_CHUNK,
        ParticleKind.BONE_SHARD -> true
        ParticleKind.SPARK,
        ParticleKind.DUST,
        ParticleKind.WOOD,
        ParticleKind.SHOCK_RING,
        ParticleKind.TOMATO_SPLAT,
        ParticleKind.FLAME,
        ParticleKind.EMBER -> false
    }

    private fun trimParticlesToCategoryCaps() {
        val gCap = maxGoreParticlesCap()
        val fCap = maxFxParticlesCap()
        var i = 0
        while (i < particles.size && (activeGoreCount > gCap || activeFxCount > fCap)) {
            val gore = isGoreParticle(particles[i].kind)
            if ((gore && activeGoreCount > gCap) || (!gore && activeFxCount > fCap)) {
                removeParticleAt(i)
            } else {
                i++
            }
        }
    }

    private fun maxGoreParticlesCap(): Int {
        val base = when (goreQuality) {
            QualityLevel.NONE -> 0
            QualityLevel.LOW -> 10
            QualityLevel.MEDIUM -> 20
            QualityLevel.HIGH -> 40
            QualityLevel.ULTRA_HIGH -> 72
        }
        return if (performanceEnhancer) min(base, 10) else base
    }

    private fun maxFxParticlesCap(): Int {
        val base = when (effectsQuality) {
            QualityLevel.NONE -> 0
            QualityLevel.LOW -> 8
            QualityLevel.MEDIUM -> 16
            QualityLevel.HIGH -> 30
            QualityLevel.ULTRA_HIGH -> 48
        }
        return if (performanceEnhancer) min(base, 8) else base
    }

    private fun maxBloodDecalsCap(): Int {
        val base = when (goreQuality) {
            QualityLevel.NONE -> 0
            QualityLevel.LOW -> 8
            QualityLevel.MEDIUM -> 16
            QualityLevel.HIGH -> 28
            QualityLevel.ULTRA_HIGH -> 48
        }
        return if (performanceEnhancer) min(base, 10) else base
    }

    private fun maxScreenBloodCap(): Int {
        if (performanceEnhancer) return 0
        return when (goreQuality) {
            QualityLevel.NONE, QualityLevel.LOW -> 0
            QualityLevel.MEDIUM -> 1
            QualityLevel.HIGH -> 2
            QualityLevel.ULTRA_HIGH -> 4
        }
    }

    private fun maxTrailSamplesCap(): Int {
        val base = when (effectsQuality) {
            QualityLevel.NONE -> 0
            QualityLevel.LOW -> 2
            QualityLevel.MEDIUM -> 4
            QualityLevel.HIGH -> 5
            QualityLevel.ULTRA_HIGH -> 8
        }
        return if (performanceEnhancer) min(base, 3) else base
    }

    private fun goreCountMult(): Float {
        val base = when (goreQuality) {
            QualityLevel.NONE -> 0f
            QualityLevel.LOW -> 0.22f
            QualityLevel.MEDIUM -> 0.38f
            QualityLevel.HIGH -> 0.58f
            QualityLevel.ULTRA_HIGH -> 0.88f
        }
        return if (performanceEnhancer) base * 0.5f else base
    }

    private fun effectsCountMult(): Float {
        val base = when (effectsQuality) {
            QualityLevel.NONE -> 0f
            QualityLevel.LOW -> 0.25f
            QualityLevel.MEDIUM -> 0.42f
            QualityLevel.HIGH -> 0.62f
            QualityLevel.ULTRA_HIGH -> 0.92f
        }
        return if (performanceEnhancer) base * 0.5f else base
    }

    private fun effectsShakeMult(): Float = when (effectsQuality) {
        QualityLevel.NONE -> 0f
        QualityLevel.LOW -> 0.35f
        QualityLevel.MEDIUM -> 0.65f
        QualityLevel.HIGH -> 1.0f
        QualityLevel.ULTRA_HIGH -> 1.40f
    } * screenShakeScale.coerceIn(0f, 1.5f)

    fun startBout(
        playerTier: ArmorTier,
        playerWeapon: WeaponType,
        enemyTier: ArmorTier,
        enemyWeapon: WeaponType,
        enemyProfile: EnemyProfile? = null,
        playerLoadout: ArmorLoadout? = null,
        enemyLoadout: ArmorLoadout? = null,
    ) {
        player = Fighter(
            isPlayer = true,
            tier = playerTier,
            weapon = playerWeapon,
            startX = -1.35f,
            facingDir = 1f,
            customArmorLoadout = playerLoadout,
        )
        enemy = Fighter(
            isPlayer = false,
            tier = enemyTier,
            weapon = enemyWeapon,
            startX = 1.35f,
            facingDir = -1f,
            enemyProfile = enemyProfile,
            customArmorLoadout = enemyLoadout,
        )

        particles.clear()
        activeGoreCount = 0
        activeFxCount = 0
        bloodDecals.clear()
        markDecalsReset()
        callouts.clear()
        droppedWeapons.clear()
        severedParts.clear()
        screenBloodDrops.clear()
        thrownProjectiles.clear()
        crowdThrowTimer = 0f
        crowdThrowCount = 0
        crowdThrowTargetIsPlayer = null
        dragon.reset()
        soundQueue.clear()

        hitStopTimer = 0f
        shakeIntensity = 0f
        shakeX = 0f
        shakeY = 0f
        camX = 0f
        camY = 0.96f
        camSpanX = 8.4f
        boutTime = 0f
        outcome = BoutOutcome.NONE
        statusBanner = if (enemyProfile?.isBoss == true) "CHAMPION • LVL ${enemyProfile.level}" else "FIGHT"
        statusBannerTimer = if (enemyProfile?.isBoss == true) 1.7f else 1.3f

        landedHits = 0
        parries = 0
        gapCrits = 0
        lastHitZone = null
        lastHitTime = 0f
        hapticPulseStrength = 0f
        accumulator = 0f
        particleOverwriteIdx = 0

        updateDerivedPose(player, 0f)
        updateDerivedPose(enemy, 0f)
        isDemoMode = false
        isMultiplayerMode = false
        isMultiplayerHost = false
        remoteEnemyInput = FighterControlInput()
        multiplayerOutcomeCode = "NONE"
        isLocalPvpMode = false
        localP2Input = FighterControlInput()
        guestLastAppliedSeq = -1L
        guestLastAppliedRound = -1L
        demoRestartTimer = 0f
    }

    /**
     * Rolls whether a solo bout gets the rare Crimson Dragon event (10% normally, 50% with cheat toggle).
     * Call right after assigning [cheats] when starting a bout.
     */
    fun rollDragonEventForBout() {
        if (isDemoMode || isMultiplayerMode || isLocalPvpMode || dragon.hasSpawnedThisBout) return
        val chance = when {
            allowCheats() && cheats.mods.dragonAlways -> 1.0f
            allowCheats() && cheats.mods.dragonEvent50 -> 0.50f
            else -> 0.10f
        }
        if (rng.nextFloat() < chance) {
            dragon.pendingSpawnTimer = 3.2f + rng.nextFloat() * 3.8f
        } else {
            dragon.pendingSpawnTimer = -1f
        }
    }

    /** Immediately summons the Crimson Dragon into the active arena and initiates the fighter truce. */
    fun triggerDragonEventNow(): Boolean {
        if (isDemoMode || isMultiplayerMode || outcome != BoutOutcome.NONE || dragon.isActive) return false
        dragon.reset()
        dragon.hasSpawnedThisBout = true
        dragon.phase = DragonPhase.DESCENDING
        // Perch on the opposite side from the player facing INWARD so jaws & fire sweep across the entire arena!
        dragon.perchSide = if (player.x >= 0f) -1f else 1f
        dragon.x = dragon.perchSide * 4.20f
        dragon.y = 8.4f
        dragon.facing = -dragon.perchSide
        val levelScale = (enemy.level - 1).coerceAtLeast(0).toFloat()
        dragon.maxHp = (24.0f + levelScale * 2.5f).coerceAtMost(42.0f)
        dragon.hp = dragon.maxHp
        dragon.phaseTimer = 0f
        dragon.wingPhase = 0f
        dragon.tailPhase = 0f
        dragon.jawOpen = 0.35f
        dragon.targetIsPlayer = true
        dragon.attackCycleCount = 0
        dragon.mountCooldown = 0f
        statusBanner = "MYTHIC WYRM! TRUCE — TEAM UP!"
        statusBannerTimer = 3.0f
        shakeIntensity = max(shakeIntensity, 0.32f)
        soundQueue.add(CombatSound.DragonRoar)
        soundQueue.add(CombatSound.CrowdCheer)
        // Heal knocked-down fighters briefly so both can fight the dragon together
        if (player.isFallen && !player.isDead) recoverFromKnockdown(player)
        if (enemy.isFallen && !enemy.isDead) recoverFromKnockdown(enemy)
        player.stunTimer = 0f
        enemy.stunTimer = 0f
        player.respawnTimer = 0f
        enemy.respawnTimer = 0f
        player.airY = 0f
        enemy.airY = 0f
        player.dragonMountActive = false
        enemy.dragonMountActive = false
        return true
    }

    /** True when [f] is allowed to leap onto the dragon's exposed back for the 50% HP finisher. */
    fun canFighterMountDragon(f: Fighter): Boolean {
        val d = dragon
        if (!d.isTruceActive || d.phase == DragonPhase.DESCENDING || d.phase == DragonPhase.DYING) return false
        if (f.isFallen || f.isDead || f.weaponArmSevered || f.hasDroppedWeapon) return false
        if (d.mountedByPlayer != null || d.mountCooldown > 0f) return false
        val dx = f.x - d.x
        val behindSnout = (dx * d.facing) < 0.25f
        val turnedToOther = d.targetIsPlayer != f.isPlayer
        return turnedToOther || behindSnout
    }

    /** Launches [player] or [enemy] onto the dragon's back to deal 50% of its max HP. */
    fun triggerDragonMount(forPlayer: Boolean = true): Boolean {
        val f = if (forPlayer) player else enemy
        if (!canFighterMountDragon(f)) return false
        val d = dragon
        d.mountedByPlayer = forPlayer
        d.mountStage = 1 // LEAP
        d.mountTimer = 0f
        d.mountStartX = f.x
        val backOffset = if (f.x >= d.x) 1.75f else -1.75f
        d.mountReturnX = (d.x + backOffset).coerceIn(-ARENA_HALF_WIDTH + 0.7f, ARENA_HALF_WIDTH - 0.7f)
        d.mountHitApplied = false
        d.mountGrip = 0.80f
        d.mountStabProgress = 0f
        d.mountSwayPhase = 0f
        d.mountBuckTimer = 0.85f
        d.mountBuckBurst = 0f
        d.swayOffsetX = 0f
        d.swayOffsetY = 0f
        d.swayTiltDeg = 0f
        f.dragonMountActive = true
        f.guardHold = false
        f.stunTimer = 0f
        f.kickTimer = 0f
        f.vx = 0f
        soundQueue.add(CombatSound.EffortGrunt)
        soundQueue.add(CombatSound.Whoosh)
        spawnDustBurst(f.x, 0.06f, 8)
        addCallout("LEAP!", f.x, 1.85f, 0xFFFFE57FL, isCritical = true)
        return true
    }

    /** Player spams this while riding the thrashing dragon to maintain grip and drive the blade home. */
    fun onDragonMountHoldTap() {
        val d = dragon
        if (d.mountedByPlayer != true || d.mountStage != 2) return
        d.mountGrip = (d.mountGrip + 0.18f).coerceAtMost(1.0f)
        d.mountStabProgress = (d.mountStabProgress + 0.135f).coerceAtMost(1.0f)
        val (bx, by) = d.backMountPos()
        shakeIntensity = max(shakeIntensity, 0.09f)
        hapticPulseStrength = max(hapticPulseStrength, 0.45f)
        spawnSparkBurst(bx, by + 0.12f, 4)
        if (goreQuality != QualityLevel.NONE) {
            player.bloodCoat = (player.bloodCoat + 0.14f).coerceAtMost(1.0f)
            spawnBloodSpray(bx, by + 0.05f, -d.facing, 7, severe = false)
            if (rng.nextFloat() < 0.45f) {
                spawnFleshChunks(bx, by + 0.05f, -d.facing, 1)
            }
            if (d.wounds.size < 20 && rng.nextFloat() < 0.40f) {
                addDragonWound(
                    ux = -0.18f + (rng.nextFloat() - 0.5f) * 0.24f,
                    uy = -0.30f + (rng.nextFloat() - 0.5f) * 0.14f,
                    angle = (rng.nextFloat() - 0.5f) * 0.9f,
                    length = 0.20f,
                    kind = WoundKind.STAB,
                )
            }
        }
        soundQueue.add(CombatSound.FleshCut)
        if (rng.nextFloat() < 0.45f) {
            soundQueue.add(CombatSound.SteelClashLow)
        } else {
            soundQueue.add(CombatSound.EffortGrunt)
        }
    }

    fun drainDragonBonusGold(): Int {
        val g = dragon.pendingBonusGold
        dragon.pendingBonusGold = 0
        return g
    }

    fun startLocalBout(
        p1Name: String,
        p1Tier: ArmorTier,
        p1Weapon: WeaponType,
        p1Loadout: ArmorLoadout,
        p2Name: String,
        p2Tier: ArmorTier,
        p2Weapon: WeaponType,
        p2Loadout: ArmorLoadout,
        twoPlayer: Boolean,
    ) {
        startBout(
            playerTier = p1Tier,
            playerWeapon = p1Weapon,
            enemyTier = p2Tier,
            enemyWeapon = p2Weapon,
            playerLoadout = p1Loadout,
            enemyLoadout = p2Loadout,
        )
        player = Fighter(
            isPlayer = true,
            tier = p1Tier,
            weapon = p1Weapon,
            startX = -1.35f,
            facingDir = 1f,
            customArmorLoadout = p1Loadout,
            customDisplayName = p1Name,
        )
        enemy = Fighter(
            isPlayer = false,
            tier = p2Tier,
            weapon = p2Weapon,
            startX = 1.35f,
            facingDir = -1f,
            customArmorLoadout = p2Loadout,
            customDisplayName = p2Name,
        )
        updateDerivedPose(player, 0f)
        updateDerivedPose(enemy, 0f)
        isDemoMode = false
        isMultiplayerMode = false
        isMultiplayerHost = false
        isLocalPvpMode = twoPlayer
        localP2Input = FighterControlInput()
        statusBanner = if (twoPlayer) "LOCAL 2P DUEL" else "SKIRMISH"
        statusBannerTimer = 1.5f
    }

    fun onLocalP2StandUpTap() {
        onEnemyStandUpTap()
    }

    fun startMultiplayerBout(
        hostName: String,
        hostTier: ArmorTier,
        hostWeapon: WeaponType,
        hostLoadout: ArmorLoadout,
        guestName: String,
        guestTier: ArmorTier,
        guestWeapon: WeaponType,
        guestLoadout: ArmorLoadout,
        isLocalHost: Boolean,
        roundNumber: Long,
    ) {
        startBout(
            playerTier = hostTier,
            playerWeapon = hostWeapon,
            enemyTier = guestTier,
            enemyWeapon = guestWeapon,
            playerLoadout = hostLoadout,
            enemyLoadout = guestLoadout,
        )
        player = Fighter(
            isPlayer = true,
            tier = hostTier,
            weapon = hostWeapon,
            startX = -1.35f,
            facingDir = 1f,
            customArmorLoadout = hostLoadout,
            customDisplayName = hostName,
        )
        enemy = Fighter(
            isPlayer = false,
            tier = guestTier,
            weapon = guestWeapon,
            startX = 1.35f,
            facingDir = -1f,
            customArmorLoadout = guestLoadout,
            customDisplayName = guestName,
        )
        updateDerivedPose(player, 0f)
        updateDerivedPose(enemy, 0f)
        isDemoMode = false
        isMultiplayerMode = true
        isMultiplayerHost = isLocalHost
        remoteEnemyInput = FighterControlInput()
        multiplayerOutcomeCode = "NONE"
        guestLastAppliedSeq = -1L
        guestLastAppliedRound = roundNumber
        guestHasSnapshot = false
        guestP1TargetX = player.x
        guestP1TargetVx = 0f
        guestP1TargetHandX = player.handX
        guestP1TargetHandY = player.handY
        guestP1TargetBladeAngle = player.bladeAngle
        guestP1TargetLean = 0f
        guestP2TargetX = enemy.x
        guestP2TargetVx = 0f
        guestP2TargetHandX = enemy.handX
        guestP2TargetHandY = enemy.handY
        guestP2TargetBladeAngle = enemy.bladeAngle
        guestP2TargetLean = 0f
        statusBanner = "ROUND $roundNumber"
        statusBannerTimer = 1.6f
    }

    /**
     * Launches a live AI-vs-AI duel for the Main Menu background, auto-restarting after each KO.
     */
    fun startDemoDuel() {
        val tiers = ArmorTier.entries
        val weapons = WeaponType.entries
        val leftTier = tiers[rng.nextInt(2, tiers.size)]
        val rightTier = tiers[rng.nextInt(2, tiers.size)]
        val leftWeapon = weapons[rng.nextInt(weapons.size)]
        val rightWeapon = weapons[rng.nextInt(weapons.size)]
        val leftLoadout = ArmorLoadout(
            helmet = HelmetPiece.entries[rng.nextInt(3, HelmetPiece.entries.size)],
            chestplate = ChestplatePiece.entries[rng.nextInt(3, ChestplatePiece.entries.size)],
            leggings = LeggingsPiece.entries[rng.nextInt(3, LeggingsPiece.entries.size)],
            footings = FootingsPiece.entries[rng.nextInt(3, FootingsPiece.entries.size)],
        )
        val rightLoadout = ArmorLoadout(
            helmet = HelmetPiece.entries[rng.nextInt(3, HelmetPiece.entries.size)],
            chestplate = ChestplatePiece.entries[rng.nextInt(3, ChestplatePiece.entries.size)],
            leggings = LeggingsPiece.entries[rng.nextInt(3, LeggingsPiece.entries.size)],
            footings = FootingsPiece.entries[rng.nextInt(3, FootingsPiece.entries.size)],
        )
        startBout(leftTier, leftWeapon, rightTier, rightWeapon, playerLoadout = leftLoadout, enemyLoadout = rightLoadout)
        statusBanner = ""
        statusBannerTimer = 0f
        isDemoMode = true
        demoRestartTimer = 0f
    }

    fun stepDemoFrame(deltaSeconds: Float) {
        if (!isDemoMode) return
        val dtClamped = deltaSeconds.coerceIn(0f, 0.05f)
        val leftInput = demoAiLeft.computeInput(player, enemy, dtClamped, boutTime)
        stepFrame(dtClamped, leftInput)
        // Keep demo duel haptics silent so the lobby never vibrates the phone
        hapticPulseStrength = 0f
        if (outcome != BoutOutcome.NONE) {
            demoRestartTimer += dtClamped
            if (demoRestartTimer > 2.6f) {
                startDemoDuel()
            }
        }
    }

    /**
     * Called when the player spams anywhere on screen while knocked down (non-lethal).
     * Each tap drives the ragdoll upward; stopping lets gravity pull them back down.
     */
    fun onPlayerStandUpTap() {
        onFighterStandUpTap(player)
    }

    fun onEnemyStandUpTap() {
        onFighterStandUpTap(enemy)
    }

    private fun onFighterStandUpTap(f: Fighter) {
        if (!f.isFallen || f.isDead || outcome != BoutOutcome.NONE) return
        f.standUpProgress = (f.standUpProgress + 0.14f).coerceAtMost(1.0f)
        f.lastStandUpTapAge = 0f
        // Lock horizontal anchor in place and kill lateral slide velocity so spamming rises straight up
        val anchorX = f.standUpAnchorX.coerceIn(-ARENA_HALF_WIDTH + 0.55f, ARENA_HALF_WIDTH - 0.55f)
        f.standUpAnchorX = anchorX
        for (n in f.ragdollNodes) {
            val vx = (n.x - n.prevX) * 0.12f
            val vy = (n.y - n.prevY) * 0.25f
            n.prevX = n.x - vx.coerceIn(-0.004f, 0.004f)
            n.prevY = n.y - vy.coerceIn(-0.008f, 0.008f)
        }
        val pelvis = f.ragdollNodes[NodeIdx.PELVIS]
        val chest = f.ragdollNodes[NodeIdx.CHEST]
        val head = f.ragdollNodes[NodeIdx.HEAD]
        val pullX = (anchorX - pelvis.x).coerceIn(-0.02f, 0.02f)
        pelvis.x += pullX
        pelvis.prevX = pelvis.x
        pelvis.prevY = pelvis.y - 0.004f
        chest.prevY = chest.y - 0.006f
        head.prevY = head.y - 0.007f
        spawnDustBurst(pelvis.x, 0.04f, 3)
        if (f.groanCooldown <= 0f) {
            soundQueue.add(CombatSound.EffortGrunt)
            f.groanCooldown = 0.42f
        }
        hapticPulseStrength = max(hapticPulseStrength, 0.16f)
        if (f.standUpProgress >= 1.0f) {
            recoverFromKnockdown(f)
        }
    }

    fun stepFrame(deltaSeconds: Float, playerInput: FighterControlInput) {
        val dtClamped = deltaSeconds.coerceIn(0f, 0.05f)
        if (isMultiplayerMode && !isMultiplayerHost) {
            stepGuestVisualFrame(dtClamped, playerInput)
            return
        }
        val simScale = if (allowCheats()) cheats.mods.timeScale.coerceIn(0.15f, 2.5f) else 1f
        val maxAccum = if (performanceEnhancer || detailsQuality <= QualityLevel.LOW) FIXED_DT * 2f else FIXED_DT * 3f
        accumulator = (accumulator + dtClamped * simScale).coerceAtMost(maxAccum)

        // Camera shake decay runs even during hit-stop for visceral punch
        val fxShake = effectsShakeMult()
        if (fxShake > 0f && shakeIntensity > 0.001f) {
            val shScale = (if (allowCheats()) cheats.mods.shakeMult else 1f) * fxShake
            shakeX = (rng.nextFloat() * 2f - 1f) * shakeIntensity * shScale
            shakeY = (rng.nextFloat() * 2f - 1f) * shakeIntensity * shScale
            shakeIntensity *= (1f - min(1f, dtClamped * 14f))
        } else {
            shakeX = 0f
            shakeY = 0f
            shakeIntensity = 0f
        }

        if (statusBannerTimer > 0f) {
            statusBannerTimer -= dtClamped
            if (statusBannerTimer <= 0f && outcome == BoutOutcome.NONE) {
                statusBanner = ""
            }
        }

        if (!hitStopEnabled) {
            hitStopTimer = 0f
        }
        val inHitStop = hitStopTimer > 0f
        var cachedAiInput: FighterControlInput? = null
        while (accumulator >= FIXED_DT) {
            accumulator -= FIXED_DT
            if (hitStopTimer > 0f) {
                hitStopTimer -= FIXED_DT
            } else {
                val enemyInput = when {
                    isMultiplayerHost -> remoteEnemyInput
                    isLocalPvpMode -> localP2Input
                    dragon.isTruceActive -> cachedAiInput ?: computeCoopDragonAiInput(FIXED_DT).also { cachedAiInput = it }
                    allowCheats() && cheats.mods.enemyPassive -> cachedAiInput ?: FighterControlInput().also { cachedAiInput = it }
                    else -> cachedAiInput ?: run {
                        val remainingSteps = 1 + (accumulator / FIXED_DT).toInt()
                        val raw = aiDuelist.computeInput(enemy, player, remainingSteps * FIXED_DT, boutTime)
                        if (allowCheats() && cheats.mods.aiDefenseMult < 0.5f) raw.wantsGuard = false
                        if (allowCheats() && cheats.mods.aiAggressionMult < 0.35f) raw.triggerKick = false
                        if (allowCheats() && cheats.mods.enemyBerserk) {
                            raw.wantsGuard = false
                            raw.moveX = if (player.x >= enemy.x) 1f else -1f
                            raw.isDraggingBlade = true
                            raw.thrustBoost = max(raw.thrustBoost, 0.75f)
                        }
                        cachedAiInput = raw
                        raw
                    }
                }
                stepPhysics(FIXED_DT, playerInput, enemyInput)
            }
        }

        // Step particles, callouts, and camera-lens drops once per rendered frame instead of 2-6x in 120Hz substeps
        updateParticlesAndEffects(if (inHitStop) dtClamped * simScale * 0.25f else dtClamped * simScale)
        updateCamera(dtClamped)
    }

    private fun stepGuestVisualFrame(dt: Float, localGuestInput: FighterControlInput) {
        val fxShake = effectsShakeMult()
        if (fxShake > 0f && shakeIntensity > 0.001f) {
            shakeX = (rng.nextFloat() * 2f - 1f) * shakeIntensity * fxShake
            shakeY = (rng.nextFloat() * 2f - 1f) * shakeIntensity * fxShake
            shakeIntensity *= (1f - min(1f, dt * 14f))
        } else {
            shakeX = 0f
            shakeY = 0f
            shakeIntensity = 0f
        }
        if (statusBannerTimer > 0f) {
            statusBannerTimer -= dt
            if (statusBannerTimer <= 0f && outcome == BoutOutcome.NONE) {
                statusBanner = ""
            }
        }
        if (outcome == BoutOutcome.NONE) {
            boutTime += dt
        }

        val posAlpha = 1f - kotlin.math.exp((-20f * dt).toDouble()).toFloat()
        val limbAlpha = 1f - kotlin.math.exp((-26f * dt).toDouble()).toFloat()

        fun lerpAngle(a: Float, b: Float, t: Float): Float {
            var diff = (b - a) % (2f * PI.toFloat())
            if (diff > PI.toFloat()) diff -= 2f * PI.toFloat()
            if (diff < -PI.toFloat()) diff += 2f * PI.toFloat()
            return a + diff * t
        }

        fun stepGuestFighter(
            f: Fighter,
            targetX: Float,
            targetVx: Float,
            targetHandX: Float,
            targetHandY: Float,
            targetBladeAngle: Float,
            targetLean: Float,
            predictLocal: Boolean,
        ) {
            if (f.hitFlashTimer > 0f) f.hitFlashTimer -= dt
            for (i in f.trail.lastIndex downTo 0) {
                val s = f.trail[i]
                s.life -= dt
                if (s.life <= 0f) f.trail.removeAt(i)
            }
            val absVx = abs(f.vx)
            if (!f.isFallen && absVx > 0.12f) {
                f.gaitPhase += f.vx * f.facing * dt * 4.4f
            } else if (!f.isFallen) {
                f.gaitPhase += (0f - sin(f.gaitPhase)) * min(1f, dt * 3f)
            }
            if (!f.isFallen) {
                if (guestHasSnapshot) {
                    val predVx = if (predictLocal && abs(localGuestInput.moveX) > 0.08f) {
                        localGuestInput.moveX * 2.55f
                    } else {
                        targetVx
                    }
                    f.vx += (predVx - f.vx) * posAlpha
                    val predX = (f.x + predVx * dt).coerceIn(-ARENA_HALF_WIDTH + 0.35f, ARENA_HALF_WIDTH - 0.35f)
                    val xErr = targetX - predX
                    f.x = if (abs(xErr) > 0.55f) targetX else (predX + xErr * posAlpha).coerceIn(-ARENA_HALF_WIDTH + 0.35f, ARENA_HALF_WIDTH - 0.35f)

                    if (predictLocal && (localGuestInput.isDraggingBlade || localGuestInput.wantsGuard || localGuestInput.thrustBoost > 0.05f)) {
                        // Immediate visual blade responsiveness for Guest while gently honoring Host bounds
                        val desiredLocalHandX = f.x + f.facing * localGuestInput.handTargetX
                        val desiredLocalHandY = localGuestInput.handTargetY
                        val desiredWorldAngle = if (f.facing > 0f) {
                            localGuestInput.bladeLocalAngle
                        } else {
                            PI.toFloat() - localGuestInput.bladeLocalAngle
                        }
                        f.handX += ((desiredLocalHandX * 0.72f + targetHandX * 0.28f) - f.handX) * limbAlpha
                        f.handY += ((desiredLocalHandY * 0.72f + targetHandY * 0.28f) - f.handY) * limbAlpha
                        f.bladeAngle = lerpAngle(f.bladeAngle, lerpAngle(targetBladeAngle, desiredWorldAngle, 0.72f), limbAlpha)
                    } else {
                        f.handX += (targetHandX - f.handX) * limbAlpha
                        f.handY += (targetHandY - f.handY) * limbAlpha
                        f.bladeAngle = lerpAngle(f.bladeAngle, targetBladeAngle, limbAlpha)
                    }
                    f.leanAngle += (targetLean - f.leanAngle) * limbAlpha
                } else {
                    if (predictLocal && (localGuestInput.isDraggingBlade || localGuestInput.wantsGuard || abs(localGuestInput.moveX) > 0.08f)) {
                        f.vx = localGuestInput.moveX * 2.55f
                        f.x = (f.x + f.vx * dt).coerceIn(-ARENA_HALF_WIDTH + 0.35f, ARENA_HALF_WIDTH - 0.35f)
                        val desiredLocalHandX = f.x + f.facing * localGuestInput.handTargetX
                        val desiredLocalHandY = localGuestInput.handTargetY
                        val desiredWorldAngle = if (f.facing > 0f) {
                            localGuestInput.bladeLocalAngle
                        } else {
                            PI.toFloat() - localGuestInput.bladeLocalAngle
                        }
                        f.handX += (desiredLocalHandX - f.handX) * limbAlpha
                        f.handY += (desiredLocalHandY - f.handY) * limbAlpha
                        f.bladeAngle = lerpAngle(f.bladeAngle, desiredWorldAngle, limbAlpha)
                    } else {
                        f.x = (f.x + f.vx * dt).coerceIn(-ARENA_HALF_WIDTH + 0.35f, ARENA_HALF_WIDTH - 0.35f)
                    }
                }
                updateDerivedPose(f, dt)
            } else {
                stepRagdoll(f, dt)
                updateDerivedPose(f, dt)
            }
            updateCape(f, dt)
        }

        if (guestHasSnapshot) {
            guestP1TargetX = (guestP1TargetX + guestP1TargetVx * dt * 0.45f).coerceIn(-ARENA_HALF_WIDTH + 0.35f, ARENA_HALF_WIDTH - 0.35f)
            guestP2TargetX = (guestP2TargetX + guestP2TargetVx * dt * 0.45f).coerceIn(-ARENA_HALF_WIDTH + 0.35f, ARENA_HALF_WIDTH - 0.35f)
        }
        stepGuestFighter(
            f = player,
            targetX = guestP1TargetX,
            targetVx = guestP1TargetVx,
            targetHandX = guestP1TargetHandX,
            targetHandY = guestP1TargetHandY,
            targetBladeAngle = guestP1TargetBladeAngle,
            targetLean = guestP1TargetLean,
            predictLocal = false,
        )
        stepGuestFighter(
            f = enemy,
            targetX = guestP2TargetX,
            targetVx = guestP2TargetVx,
            targetHandX = guestP2TargetHandX,
            targetHandY = guestP2TargetHandY,
            targetBladeAngle = guestP2TargetBladeAngle,
            targetLean = guestP2TargetLean,
            predictLocal = true,
        )
        if (!player.isFallen && !enemy.isFallen) {
            val dx = enemy.x - player.x
            if (abs(dx) > 0.14f) {
                player.facing = if (dx >= 0f) 1f else -1f
                enemy.facing = if (dx >= 0f) -1f else 1f
            }
        }
        updateDroppedWeapons(dt)
        updateSeveredParts(dt)
        updateCrowdThrows(dt)
        updateParticlesAndEffects(dt)
        updateCamera(dt)
    }

    private fun stepPhysics(dt: Float, playerInput: FighterControlInput, enemyInput: FighterControlInput) {
        if (outcome == BoutOutcome.NONE) {
            boutTime += dt
        }

        updateFighterCore(player, playerInput, dt)
        updateFighterCore(enemy, enemyInput, dt)

        // Scheduled rare Crimson Dragon descent mid-duel
        if (!isDemoMode && !isMultiplayerMode && !isLocalPvpMode &&
            outcome == BoutOutcome.NONE && !dragon.hasSpawnedThisBout && dragon.pendingSpawnTimer >= 0f
        ) {
            dragon.pendingSpawnTimer -= dt
            if (dragon.pendingSpawnTimer <= 0f) {
                triggerDragonEventNow()
            }
        }

        // Square off facing automatically when upright and close (face dragon during truce!)
        if (dragon.isTruceActive) {
            if (!player.isFallen) {
                player.facing = if (dragon.x >= player.x) 1f else -1f
            }
            if (!enemy.isFallen) {
                enemy.facing = if (dragon.x >= enemy.x) 1f else -1f
            }
        } else if (!player.isFallen && !enemy.isFallen) {
            val dx = enemy.x - player.x
            if (abs(dx) > 0.14f) {
                player.facing = if (dx >= 0f) 1f else -1f
                enemy.facing = if (dx >= 0f) -1f else 1f
            }
            resolveBodySeparation()
        }

        // Update joint transforms & weapon endpoints
        updateDerivedPose(player, dt)
        updateDerivedPose(enemy, dt)

        // Combat interactions when bout is active
        if (outcome == BoutOutcome.NONE) {
            if (dragon.isActive) {
                val dragonDt = if (allowCheats()) dt * cheats.mods.dragonSpeedMult.coerceIn(0.25f, 3.0f) else dt
                stepDragonEvent(dragonDt)
            }
            if (dragon.truceEndTimer > 0f) {
                dragon.truceEndTimer -= dt
                if (dragon.truceEndTimer <= 0f) {
                    statusBanner = "TRUCE BROKEN • FIGHT!"
                    statusBannerTimer = 1.6f
                }
            }
            if (!dragon.isTruceActive && dragon.truceEndTimer <= 0f) {
                if (!player.isFallen && !enemy.isFallen) {
                    resolveWeaponVsWeapon(dt)
                    resolveWeaponVsShield(player, enemy)
                    resolveWeaponVsShield(enemy, player)
                    resolveKickHit(player, enemy)
                    resolveKickHit(enemy, player)
                }
                if (!player.isFallen) {
                    if (enemy.isFallen) resolveWeaponVsRagdoll(player, enemy) else resolveWeaponVsBody(player, enemy)
                }
                if (!enemy.isFallen) {
                    if (player.isFallen) resolveWeaponVsRagdoll(enemy, player) else resolveWeaponVsBody(enemy, player)
                }
            }
            checkBoutOutcome()
        } else {
            // Keep falling fighters animating & allow brutal follow-up hits on corpses during victory beat
            if (player.isFallen) {
                stepRagdoll(player, dt)
                if (!enemy.isFallen) resolveWeaponVsRagdoll(enemy, player)
            }
            if (enemy.isFallen) {
                stepRagdoll(enemy, dt)
                if (!player.isFallen) resolveWeaponVsRagdoll(player, enemy)
            }
        }

        updateDroppedWeapons(dt)
        updateSeveredParts(dt)
        updateCrowdThrows(dt)
        updateCape(player, dt)
        updateCape(enemy, dt)
    }

    private fun updateFighterCore(f: Fighter, input: FighterControlInput, dt: Float) {
        if (f.parryCooldown > 0f) f.parryCooldown -= dt
        if (f.kickCooldown > 0f) f.kickCooldown -= dt
        if (f.whooshCooldown > 0f) f.whooshCooldown -= dt
        if (f.stunTimer > 0f) f.stunTimer -= dt
        if (f.hitFlashTimer > 0f) f.hitFlashTimer -= dt
        if (f.groanCooldown > 0f) f.groanCooldown -= dt
        if (f.riposteTimer > 0f) f.riposteTimer -= dt
        if (f.spawnInvulnTimer > 0f) f.spawnInvulnTimer -= dt
        if (f.dragonMountActive) return

        // Spring-decay standing micro-recoil offsets
        val recDecay = min(1f, dt * 14f)
        f.recoilHeadX *= (1f - recDecay)
        f.recoilHeadY *= (1f - recDecay)
        f.recoilTorsoX *= (1f - recDecay)
        f.recoilArmX *= (1f - recDecay)
        f.recoilLegX *= (1f - recDecay)

        for (i in f.zoneHitCooldown.indices) {
            if (f.zoneHitCooldown[i] > 0f) f.zoneHitCooldown[i] -= dt
        }

        // Decay trail (index backwards to avoid Iterator allocation)
        for (i in f.trail.lastIndex downTo 0) {
            val s = f.trail[i]
            s.life -= dt
            if (s.life <= 0f) f.trail.removeAt(i)
        }

        // Pulsing arterial fountain spurting from decapitated neck / fatal throat wound
        val goreScale = goreCountMult()
        if (f.arterialSpurtTimer > 0f) {
            f.arterialSpurtTimer -= dt
            if (goreScale > 0f) {
                f.arterialSpurtPhase += dt * 9.5f
                val pulse = max(0f, sin(f.arterialSpurtPhase))
                if (rng.nextFloat() < dt * (22f + pulse * 48f) * goreScale) {
                    val neckNode = if (f.isFallen) f.ragdollNodes[NodeIdx.CHEST] else null
                    val sx = if (f.isFallen && neckNode != null) neckNode.x + f.facing * 0.08f else f.neckPos.x
                    val sy = if (f.isFallen && neckNode != null) max(0.08f, neckNode.y + 0.06f) else f.neckPos.y
                    val artMult = if (!isDemoMode) cheats.mods.arterialMult else 1f
                    val spurtPower = (1.6f + pulse * 3.8f) * artMult * (0.4f + 0.6f * (f.arterialSpurtTimer / 4.2f).coerceIn(0f, 1f))
                    val dirAngle = if (f.isFallen) (PI.toFloat() * 0.5f + (rng.nextFloat() - 0.5f) * 0.72f) else (PI.toFloat() * 0.42f - f.facing * 0.25f + (rng.nextFloat() - 0.5f) * 0.45f)
                    spawnParticle(
                        x = sx,
                        y = sy,
                        vx = cos(dirAngle) * spurtPower,
                        vy = sin(dirAngle) * spurtPower + 0.6f,
                        life = 0.52f + rng.nextFloat() * 0.35f,
                        size = 0.028f + rng.nextFloat() * 0.026f,
                        kind = ParticleKind.ARTERIAL_DROP,
                        colorHex = activeBloodColor(bright = rng.nextFloat() < 0.6f),
                    )
                }
            }
        }
        // Pulsing arterial sprays from severed arm stumps
        if (f.armStumpSpurtTimer > 0f) {
            f.armStumpSpurtTimer -= dt
            if (goreScale > 0f && rng.nextFloat() < dt * 26f * goreScale) {
                val sx = f.frontShoulderPos.x + f.facing * 0.09f
                val sy = f.frontShoulderPos.y - 0.04f
                val sp = 1.4f + rng.nextFloat() * 2.2f
                val ang = (if (f.facing > 0f) -0.25f else PI.toFloat() + 0.25f) + (rng.nextFloat() - 0.5f) * 0.65f
                spawnParticle(sx, sy, cos(ang) * sp, sin(ang) * sp + 0.4f, 0.42f, 0.026f, ParticleKind.ARTERIAL_DROP, activeBloodColor(bright = rng.nextFloat() < 0.55f))
            }
        }
        if (f.offArmStumpSpurtTimer > 0f) {
            f.offArmStumpSpurtTimer -= dt
            if (goreScale > 0f && rng.nextFloat() < dt * 24f * goreScale) {
                val sx = f.chestPos.x - f.facing * 0.11f
                val sy = f.chestPos.y - 0.04f
                val sp = 1.2f + rng.nextFloat() * 2.0f
                val ang = (if (f.facing > 0f) PI.toFloat() + 0.25f else -0.25f) + (rng.nextFloat() - 0.5f) * 0.65f
                spawnParticle(sx, sy, cos(ang) * sp, sin(ang) * sp + 0.35f, 0.40f, 0.024f, ParticleKind.ARTERIAL_DROP, activeBloodColor(bright = rng.nextFloat() < 0.55f))
            }
        }

        if (f.isFallen) {
            f.fallTimer += dt
            f.lastStandUpTapAge += dt
            if (!f.hasDroppedWeapon) {
                dropWeapon(f)
            }
            // Co-op dragon battle: auto-respawn dead/fallen fighters so the team fight continues!
            if (dragon.isTruceActive && outcome == BoutOutcome.NONE) {
                if (f.respawnTimer > 0f) {
                    f.respawnTimer -= dt
                    if (f.respawnTimer <= 0f) {
                        respawnFighterForDragon(f)
                        return
                    }
                } else if (!f.isDead && f.fallTimer > 2.2f) {
                    recoverFromKnockdown(f)
                    return
                }
            }
            // Struggle decay: stop spamming and you drop right back down!
            if ((f.isPlayer || isMultiplayerHost) && !f.isDead && !isDemoMode && outcome == BoutOutcome.NONE) {
                if (f.lastStandUpTapAge > 0.28f) {
                    val suMult = if (allowCheats()) cheats.mods.standUpMult.coerceAtLeast(0.5f) else 1f
                    f.standUpProgress = max(0f, f.standUpProgress - (0.56f / suMult) * dt)
                }
            }
            // Periodic suffering groans while knocked down alive
            if (!f.isDead && !f.isDecapitated && !isDemoMode && f.fallTimer > 0.8f) {
                f.sufferGroanTimer -= dt
                if (f.sufferGroanTimer <= 0f) {
                    f.sufferGroanTimer = 2.0f + rng.nextFloat() * 1.8f
                    emitPainGroan(f, heavy = f.hp < 0.45f || f.woundCount >= 2, lethal = false)
                }
            }
            // Arterial oozing & expanding crimson blood pools under fallen wounded fighters
            if (goreScale > 0f && (f.woundCount > 0 || f.isDecapitated)) {
                if (rng.nextFloat() < dt * (3.6f + f.woundCount * 1.2f).coerceAtMost(12f) * goreScale) {
                    val bleedNode = f.ragdollNodes[if (f.isDecapitated || rng.nextBoolean()) NodeIdx.CHEST else NodeIdx.HEAD]
                    spawnParticle(
                        x = bleedNode.x + (rng.nextFloat() - 0.5f) * 0.14f,
                        y = max(0.04f, bleedNode.y),
                        vx = (rng.nextFloat() - 0.5f) * 0.72f,
                        vy = 0.20f + rng.nextFloat() * 0.65f,
                        life = 0.45f,
                        size = 0.026f + rng.nextFloat() * 0.026f,
                        kind = ParticleKind.BLOOD,
                        colorHex = if (rng.nextBoolean()) 0xFF9C1611 else 0xFF660B08,
                    )
                }
                if (rng.nextFloat() < dt * 2.2f * goreScale) {
                    growBloodPoolAt(f.ragdollNodes[NodeIdx.CHEST].x, dt)
                }
            }
            if (outcome == BoutOutcome.NONE) {
                stepRagdoll(f, dt)
            }
            return
        }

        // Passive HP regeneration cheat for player
        if (f.isPlayer && !f.isDead && allowCheats() && cheats.mods.hpRegenPerSec > 0f) {
            f.hp = (f.hp + cheats.mods.hpRegenPerSec * dt).coerceAtMost(1f)
        }

        // Bleed over time (God Mode / Clot Blood prevent player bleed damage)
        if (f.bleedRate > 0f) {
            val bleedBlocked = f.isPlayer && (cheats.godMode || cheats.mods.noBleed) && allowCheats()
            if (!bleedBlocked) {
                f.hp = max(0f, f.hp - f.bleedRate * dt)
            }
            if (goreScale > 0f) {
                f.bloodDripTimer -= dt * goreScale
                if (f.bloodDripTimer <= 0f) {
                    f.bloodDripTimer = (0.18f / (0.6f + f.bleedRate * 22f)).coerceIn(0.05f, 0.24f)
                    spawnParticle(
                        x = f.chestPos.x + (rng.nextFloat() - 0.5f) * 0.16f,
                        y = f.chestPos.y - 0.06f,
                        vx = (rng.nextFloat() - 0.5f) * 0.55f,
                        vy = -0.1f + rng.nextFloat() * 0.35f,
                        life = 0.55f,
                        size = 0.028f + rng.nextFloat() * 0.024f,
                        kind = ParticleKind.BLOOD,
                        colorHex = activeBloodColor(bright = rng.nextBoolean()),
                    )
                }
            }
        }

        // Grip switching (only allowed for weapons supporting half-sword AND both arms intact)
        val canHalfSwordNow = f.weapon.canHalfSword && !f.weaponArmSevered && !f.offHandArmSevered
        val desiredGrip = if (input.wantsHalfSword && canHalfSwordNow) GripMode.HALF_SWORD else GripMode.STANDARD
        if (desiredGrip != f.gripMode) {
            f.gripMode = desiredGrip
            soundQueue.add(CombatSound.GripShift)
            if (f.isPlayer || isMultiplayerMode || isLocalPvpMode) {
                addCallout(
                    text = if (desiredGrip == GripMode.HALF_SWORD) "HALF-SWORD" else "STANDARD",
                    x = f.x,
                    y = f.headPos.y + 0.25f,
                    colorHex = 0xFFE5C57B,
                    isCritical = false,
                )
            }
        }
        val canGuardNow = when {
            !f.weaponArmSevered -> true
            !f.offHandArmSevered && f.weapon.hasShield && !f.hasDroppedShield -> true
            else -> false
        }
        f.guardHold = input.wantsGuard && canGuardNow
        if (f.weaponArmSevered && !f.hasDroppedWeapon) {
            dropWeapon(f)
        }
        if (f.offHandArmSevered && f.weapon.hasShield && !f.hasDroppedShield) {
            dropShield(f, -f.facing * 1.4f)
        }

        // Kick activation
        if (input.triggerKick && f.kickCooldown <= 0f && f.kickTimer <= 0f && f.stunTimer <= 0f && f.stamina > 0.14f) {
            f.kickTimer = 0.34f
            f.kickCooldown = 0.95f
            f.kickHitApplied = false
            f.stamina = max(0f, f.stamina - 0.14f)
            f.vx += f.facing * 1.45f
            spawnDustBurst(f.x - f.facing * 0.15f, 0.05f, 4)
            if (f.groanCooldown <= 0f) {
                soundQueue.add(CombatSound.EffortGrunt)
                f.groanCooldown = 0.35f
            }
        }
        if (f.kickTimer > 0f) {
            f.kickTimer = max(0f, f.kickTimer - dt)
        }

        // Stamina & balance recovery (infinite stamina / iron balance / regen cheats)
        val weight = f.armorLoadout.weightMultiplier
        val legDamagePenalty = 1f - (1f - f.zoneHp[HitZone.LEGS.ordinal]) * 0.5f
        val stamMult = if (f.isPlayer && allowCheats()) cheats.mods.staminaRegenMult else 1f
        val balMult = if (f.isPlayer && allowCheats()) cheats.mods.balanceRegenMult else 1f
        val staminaRegen = (if (input.isDraggingBlade || f.guardHold) 0.09f else 0.22f) * stamMult
        if (f.isPlayer && cheats.infiniteStamina && allowCheats()) {
            f.stamina = 1.0f
        } else {
            f.stamina = (f.stamina + staminaRegen * dt / weight).coerceIn(0f, 1f)
        }
        val balanceRegen = (if (f.stunTimer > 0f) 0.08f else 0.28f * legDamagePenalty) * balMult
        if (f.isPlayer && cheats.ironBalance && allowCheats()) {
            f.balance = 1.0f
        } else {
            f.balance = (f.balance + balanceRegen * dt).coerceIn(0f, 1f)
        }

        // Footwork movement physics
        val movePower = (if (f.stunTimer > 0f) 0.35f else 1f) * legDamagePenalty / sqrt(weight)
        val cheatSpeed = if (allowCheats()) {
            if (f.isPlayer) cheats.mods.moveSpeedMult else cheats.mods.enemySpeedMult
        } else 1f
        val maxSpeed = 2.65f * movePower * cheatSpeed
        val targetVx = input.moveX.coerceIn(-1f, 1f) * maxSpeed
        val accel = if (abs(targetVx) > 0.05f) 14f else 10f
        f.vx += (targetVx - f.vx) * min(1f, accel * dt)
        f.x += f.vx * dt

        // Arena timber fence boundary collision
        if (f.x < -ARENA_HALF_WIDTH + 0.35f) {
            f.x = -ARENA_HALF_WIDTH + 0.35f
            if (f.vx < -1.8f) {
                spawnWoodBurst(f.x - 0.2f, 0.9f, 5)
                shakeIntensity = max(shakeIntensity, 0.06f)
            }
            f.vx = max(0f, f.vx * -0.25f)
        } else if (f.x > ARENA_HALF_WIDTH - 0.35f) {
            f.x = ARENA_HALF_WIDTH - 0.35f
            if (f.vx > 1.8f) {
                spawnWoodBurst(f.x + 0.2f, 0.9f, 5)
                shakeIntensity = max(shakeIntensity, 0.06f)
            }
            f.vx = min(0f, f.vx * -0.25f)
        }

        // Gait animation phase & subtle dust puffs
        val speedAbs = abs(f.vx)
        if (speedAbs > 0.15f) {
            f.gaitPhase += f.vx * f.facing * dt * 4.4f
            val stepIdx = (f.gaitPhase / PI.toFloat()).toInt()
            if (stepIdx != f.footstepPhaseLast) {
                f.footstepPhaseLast = stepIdx
                spawnDustBurst(f.x + (rng.nextFloat() - 0.5f) * 0.2f, 0.03f, 2)
            }
        } else {
            f.gaitPhase += (0f - sin(f.gaitPhase)) * min(1f, dt * 3f)
        }

        // Body lean driven by momentum + stun + blade drag
        val targetLean = (f.vx * f.facing * 0.06f) +
            (if (f.gripMode == GripMode.HALF_SWORD) 0.14f else 0.05f) +
            (if (f.kickTimer > 0.12f) -0.18f else 0f) +
            ((1f - f.balance) * -0.16f)
        val leanForce = (targetLean - f.leanAngle) * 42f - f.leanVel * 9f
        f.leanVel += leanForce * dt
        f.leanAngle = (f.leanAngle + f.leanVel * dt).coerceIn(-0.62f, 0.48f)

        val targetCrouch = if (f.gripMode == GripMode.HALF_SWORD) 0.08f else 0f
        f.crouch += (targetCrouch + (1f - f.zoneHp[HitZone.LEGS.ordinal]) * 0.14f - f.crouch) * min(1f, dt * 8f)

        // Check weapon hand & blade spring-damper targets
        // If weapon arm is severed (Bloody Bastards style!), player CANNOT move the hand at all!
        if (f.weaponArmSevered) {
            f.handX = f.frontShoulderPos.x + f.facing * 0.08f
            f.handY = f.frontShoulderPos.y - 0.06f
            f.handVx = 0f
            f.handVy = 0f
            f.bladeAngVel = 0f
            f.tipVx = 0f
            f.tipVy = 0f
            f.trail.clear()
            return
        }

        val halfSwordBonus = if (f.gripMode == GripMode.HALF_SWORD) 1.50f else 1.0f
        val armDamagePenalty = 1f - (1f - f.zoneHp[HitZone.ARMS.ordinal]) * 0.30f
        val stunScale = if (f.stunTimer > 0f) 0.42f else 1f
        val massInv = (1.50f / f.weapon.mass).coerceIn(0.65f, 1.92f)

        val desiredHandXLocal = if (f.guardHold) {
            if (f.gripMode == GripMode.HALF_SWORD) 0.44f else 0.36f
        } else {
            input.handTargetX.coerceIn(-0.08f, 0.72f) + input.thrustBoost * 0.26f
        }
        val desiredHandYLocal = if (f.guardHold) {
            1.30f
        } else {
            input.handTargetY.coerceIn(0.58f, 1.92f)
        }
        val desiredWorldHandX = f.x + f.facing * desiredHandXLocal
        val desiredWorldHandY = desiredHandYLocal - f.crouch

        val handStiffness = (272f * massInv * armDamagePenalty * stunScale).coerceIn(88f, 405f)
        val handDamping = 21.8f * sqrt(massInv)

        f.handVx += ((desiredWorldHandX - f.handX) * handStiffness - f.handVx * handDamping) * dt
        f.handVy += ((desiredWorldHandY - f.handY) * handStiffness - f.handVy * handDamping) * dt
        f.handX += f.handVx * dt
        f.handY += f.handVy * dt

        // Keep hand tethered to maximum arm reach from chest
        val maxReach = if (f.gripMode == GripMode.HALF_SWORD) 0.68f else 0.64f
        val shX = f.x + f.facing * 0.08f
        val shY = 1.32f - f.crouch
        val hdx = f.handX - shX
        val hdy = f.handY - shY
        val hDist = sqrt(hdx * hdx + hdy * hdy)
        if (hDist > maxReach) {
            val inv = maxReach / hDist
            f.handX = shX + hdx * inv
            f.handY = shY + hdy * inv
        }

        // Wide expressive local blade angle range (-1.95 low rear sweep to +2.68 full overhead windup)
        val desiredLocalAngle = if (f.guardHold) {
            if (f.gripMode == GripMode.HALF_SWORD) 0.22f else 1.02f
        } else {
            input.bladeLocalAngle.coerceIn(-1.95f, 2.68f)
        }
        val desiredWorldAngle = if (f.facing > 0f) desiredLocalAngle else (PI.toFloat() - desiredLocalAngle)

        val angDiff = normalizeAngle(desiredWorldAngle - f.bladeAngle)
        val rotStiffness = (318f * massInv * halfSwordBonus * armDamagePenalty * stunScale).coerceIn(96f, 480f)
        val rotDamping = 20.4f * sqrt(massInv * halfSwordBonus)

        f.bladeAngVel += (angDiff * rotStiffness - f.bladeAngVel * rotDamping) * dt
        f.bladeAngVel = f.bladeAngVel.coerceIn(-30f, 30f)
        f.bladeAngle = normalizeAngle(f.bladeAngle + f.bladeAngVel * dt)

        // Drain slight stamina & add subtle forward footwork lunge on rapid weapon acceleration
        val speedTip = sqrt(f.tipVx * f.tipVx + f.tipVy * f.tipVy)
        if (speedTip > 5.4f) {
            if (input.thrustBoost > 0.2f || (f.tipVx * f.facing > 4.2f)) {
                f.vx += f.facing * 0.85f * dt
            }
            f.stamina = max(0f, f.stamina - f.weapon.staminaCost * dt * 2.0f)
            if (f.whooshCooldown <= 0f) {
                f.whooshCooldown = 0.24f
                soundQueue.add(CombatSound.Whoosh)
            }
        }
    }

    private fun resolveBodySeparation() {
        val dx = enemy.x - player.x
        val dist = abs(dx)
        if (dist < MIN_FIGHTER_SEPARATION) {
            val overlap = (MIN_FIGHTER_SEPARATION - dist) * 0.5f
            val dir = if (dx >= 0f) 1f else -1f
            player.x -= dir * overlap
            enemy.x += dir * overlap
            val avgVx = (player.vx + enemy.vx) * 0.5f
            player.vx = avgVx - dir * 0.15f
            enemy.vx = avgVx + dir * 0.15f
        }
    }

    private fun updateDerivedPose(f: Fighter, dt: Float) {
        if (f.isFallen) {
            // Mirror pelvis/chest/head from ragdoll nodes
            f.pelvisPos.set(f.ragdollNodes[NodeIdx.PELVIS].x, f.ragdollNodes[NodeIdx.PELVIS].y)
            f.chestPos.set(f.ragdollNodes[NodeIdx.CHEST].x, f.ragdollNodes[NodeIdx.CHEST].y)
            f.headPos.set(f.ragdollNodes[NodeIdx.HEAD].x, f.ragdollNodes[NodeIdx.HEAD].y)
            f.neckPos.set((f.chestPos.x + f.headPos.x) * 0.5f, (f.chestPos.y + f.headPos.y) * 0.5f)
            f.frontShoulderPos.set(f.ragdollNodes[NodeIdx.R_SHOULDER].x, f.ragdollNodes[NodeIdx.R_SHOULDER].y)
            f.frontElbowPos.set(f.ragdollNodes[NodeIdx.R_ELBOW].x, f.ragdollNodes[NodeIdx.R_ELBOW].y)
            f.handX = f.ragdollNodes[NodeIdx.R_HAND].x
            f.handY = f.ragdollNodes[NodeIdx.R_HAND].y
            f.offElbowPos.set(f.ragdollNodes[NodeIdx.L_ELBOW].x, f.ragdollNodes[NodeIdx.L_ELBOW].y)
            f.offHandPos.set(f.ragdollNodes[NodeIdx.L_HAND].x, f.ragdollNodes[NodeIdx.L_HAND].y)
            f.frontKneePos.set(f.ragdollNodes[NodeIdx.R_KNEE].x, f.ragdollNodes[NodeIdx.R_KNEE].y)
            f.frontFootPos.set(f.ragdollNodes[NodeIdx.R_FOOT].x, f.ragdollNodes[NodeIdx.R_FOOT].y)
            f.backKneePos.set(f.ragdollNodes[NodeIdx.L_KNEE].x, f.ragdollNodes[NodeIdx.L_KNEE].y)
            f.backFootPos.set(f.ragdollNodes[NodeIdx.L_FOOT].x, f.ragdollNodes[NodeIdx.L_FOOT].y)
            return
        }

        val prevTipX = f.tipX
        val prevTipY = f.tipY
        if (prevTipX != 0f || prevTipY != 0f) {
            f.prevBladeStartX = f.bladeStartX
            f.prevBladeStartY = f.bladeStartY
            f.prevTipX = prevTipX
            f.prevTipY = prevTipY
        }

        val hipBob = abs(sin(f.gaitPhase)) * 0.035f
        val pelvisY = 0.88f - f.crouch + hipBob + f.airY
        val sinLean = sin(f.leanAngle) * f.facing
        val cosLean = cos(f.leanAngle)

        f.pelvisPos.set(f.x, pelvisY)
        f.chestPos.set(f.x + sinLean * 0.44f + f.recoilTorsoX, pelvisY + cosLean * 0.44f)
        f.neckPos.set(f.chestPos.x + sinLean * 0.16f + f.recoilHeadX * 0.55f, f.chestPos.y + cosLean * 0.16f + f.recoilHeadY * 0.4f)
        f.headPos.set(f.chestPos.x + sinLean * 0.31f + f.recoilHeadX, f.chestPos.y + cosLean * 0.31f + f.recoilHeadY)
        f.frontShoulderPos.set(f.chestPos.x + f.facing * 0.06f + f.recoilArmX * 0.45f, f.chestPos.y + 0.02f)

        // Procedural stride feet & IK knees
        val stride = sin(f.gaitPhase) * 0.28f
        val frontFootLift = max(0f, cos(f.gaitPhase)) * 0.09f
        val backFootLift = max(0f, -cos(f.gaitPhase)) * 0.09f

        if (f.dragonMountActive && f.airY > 0.08f) {
            // Tucked heroic jumping / clinging-onto-dragon leg pose (NEVER stretches to floor!)
            val isStruggling = dragon.mountStage == 2
            val isFlung = dragon.mountStage == 5
            if (isFlung) {
                val spin = dragon.mountTimer * 14f
                f.frontFootPos.set(f.pelvisPos.x + cos(spin) * 0.56f, max(0.08f, f.pelvisPos.y + sin(spin) * 0.56f))
                f.frontKneePos.set(f.pelvisPos.x + cos(spin) * 0.28f, max(0.10f, f.pelvisPos.y + sin(spin) * 0.28f))
                f.backFootPos.set(f.pelvisPos.x - cos(spin + 0.7f) * 0.52f, max(0.08f, f.pelvisPos.y - sin(spin + 0.7f) * 0.52f))
                f.backKneePos.set(f.pelvisPos.x - cos(spin + 0.7f) * 0.26f, max(0.10f, f.pelvisPos.y - sin(spin + 0.7f) * 0.26f))
            } else if (isStruggling) {
                // Braced straddling crouch gripping onto the dragon's swaying scales
                val swayKick = sin(dragon.mountSwayPhase) * 0.06f
                f.frontKneePos.set(f.pelvisPos.x + f.facing * 0.28f, f.pelvisPos.y - 0.14f + swayKick)
                f.frontFootPos.set(f.pelvisPos.x + f.facing * 0.14f, f.pelvisPos.y - 0.44f + swayKick)
                f.backKneePos.set(f.pelvisPos.x - f.facing * 0.26f, f.pelvisPos.y - 0.16f - swayKick)
                f.backFootPos.set(f.pelvisPos.x - f.facing * 0.16f, f.pelvisPos.y - 0.46f - swayKick)
            } else {
                // Dynamic mid-air tucked leap pose
                f.frontKneePos.set(f.pelvisPos.x + f.facing * 0.26f, f.pelvisPos.y - 0.12f)
                f.frontFootPos.set(f.pelvisPos.x + f.facing * 0.12f, f.pelvisPos.y - 0.48f)
                f.backKneePos.set(f.pelvisPos.x - f.facing * 0.18f, f.pelvisPos.y - 0.24f)
                f.backFootPos.set(f.pelvisPos.x - f.facing * 0.34f, f.pelvisPos.y - 0.56f)
            }
        } else {
            if (f.kickTimer > 0f) {
                val kickFrac = sin((1f - f.kickTimer / 0.34f) * PI.toFloat())
                f.frontFootPos.set(f.pelvisPos.x + f.facing * (0.24f + kickFrac * 0.72f), f.airY + 0.12f + kickFrac * 0.86f)
                f.frontKneePos.set(f.pelvisPos.x + f.facing * (0.18f + kickFrac * 0.40f), f.airY + 0.56f + kickFrac * 0.38f)
            } else {
                f.frontFootPos.set(f.x + f.facing * (0.20f + stride), f.airY + frontFootLift)
                f.frontKneePos.set(
                    (f.pelvisPos.x + f.frontFootPos.x) * 0.5f + f.facing * 0.09f + f.recoilLegX,
                    (f.pelvisPos.y + f.frontFootPos.y) * 0.5f + 0.05f,
                )
            }
            f.backFootPos.set(f.x - f.facing * (0.20f + stride), f.airY + backFootLift)
            f.backKneePos.set(
                (f.pelvisPos.x + f.backFootPos.x) * 0.5f + f.facing * 0.06f,
                (f.pelvisPos.y + f.backFootPos.y) * 0.5f + 0.04f,
            )
        }

        // Compute blade geometry in world space from grip hand & blade angle
        val cosA = cos(f.bladeAngle)
        val sinA = sin(f.bladeAngle)
        val gripOffsetAlongWeapon = if (f.gripMode == GripMode.HALF_SWORD) {
            f.weapon.totalLength * f.weapon.halfSwordGripFrac
        } else {
            f.weapon.gripHandleLength * 0.62f
        }

        f.pommelX = f.handX - cosA * gripOffsetAlongWeapon
        f.pommelY = f.handY - sinA * gripOffsetAlongWeapon
        f.bladeStartX = f.pommelX + cosA * (f.weapon.totalLength * f.weapon.bladeStartFrac)
        f.bladeStartY = f.pommelY + sinA * (f.weapon.totalLength * f.weapon.bladeStartFrac)
        f.tipX = f.pommelX + cosA * f.weapon.totalLength
        f.tipY = f.pommelY + sinA * f.weapon.totalLength

        if (dt > 0f && (prevTipX != 0f || prevTipY != 0f)) {
            val rawVx = (f.tipX - prevTipX) / dt
            val rawVy = (f.tipY - prevTipY) / dt
            f.tipVx = f.tipVx * 0.35f + rawVx * 0.65f
            f.tipVy = f.tipVy * 0.35f + rawVy * 0.65f
        }

        // IK elbow for front sword arm (pin cleanly to bleeding stump if severed!)
        if (f.weaponArmSevered) {
            f.frontElbowPos.set(f.frontShoulderPos.x + f.facing * 0.11f, f.frontShoulderPos.y - 0.06f)
            f.handX = f.frontElbowPos.x
            f.handY = f.frontElbowPos.y
            f.tipX = f.handX
            f.tipY = f.handY
            f.bladeStartX = f.handX
            f.bladeStartY = f.handY
            f.pommelX = f.handX
            f.pommelY = f.handY
            f.tipVx = 0f
            f.tipVy = 0f
        } else {
            solveTwoBoneElbow(f.frontShoulderPos.x, f.frontShoulderPos.y, f.handX, f.handY, -f.facing, f.frontElbowPos)
        }

        // Off-hand holds shield, grips pommel ONLY for Half-Sword or true two-handed polearms/greatsword,
        // otherwise swings back naturally as a fencer's counterbalance arm!
        if (f.offHandArmSevered) {
            f.offElbowPos.set(f.chestPos.x - f.facing * 0.14f, f.chestPos.y - 0.06f)
            f.offHandPos.set(f.offElbowPos.x, f.offElbowPos.y)
        } else {
            if (f.weapon.hasShield && !f.hasDroppedShield) {
                val shieldTargetX = f.chestPos.x + f.facing * (if (f.guardHold) 0.42f else 0.34f)
                val shieldTargetY = f.chestPos.y + (if (f.guardHold) 0.08f else -0.04f)
                f.shieldX = shieldTargetX
                f.shieldY = shieldTargetY
                f.offHandPos.set(shieldTargetX, shieldTargetY)
            } else if (!f.weaponArmSevered && f.gripMode == GripMode.HALF_SWORD) {
                // Front hand grips mid-blade, rear hand locks pommel for precision thrust leverage
                f.offHandPos.set(f.pommelX + cosA * 0.14f, f.pommelY + sinA * 0.14f)
            } else if (!f.weaponArmSevered && f.weapon.isTwoHandedStandard) {
                // True two-handed polearm / Zweihander spaced grip
                f.offHandPos.set(f.pommelX + cosA * 0.10f, f.pommelY + sinA * 0.10f)
            } else {
                // Expressive free counterbalance arm behind torso during single-hand swordplay
                val armSwingOffset = (f.bladeAngle - 0.5f) * 0.12f
                f.offHandPos.set(
                    f.chestPos.x - f.facing * (0.28f + kotlin.math.abs(armSwingOffset) * 0.3f),
                    f.chestPos.y - 0.18f + sin(f.gaitPhase * 0.5f) * 0.05f - armSwingOffset,
                )
            }
            val isHoldingWeaponWithOffHand = !f.weaponArmSevered && !f.weapon.hasShield &&
                (f.gripMode == GripMode.HALF_SWORD || f.weapon.isTwoHandedStandard)
            val offElbowBend = if (isHoldingWeaponWithOffHand) -f.facing else f.facing
            solveTwoBoneElbow(f.chestPos.x - f.facing * 0.08f, f.chestPos.y, f.offHandPos.x, f.offHandPos.y, offElbowBend, f.offElbowPos)
        }

        // Add swing motion trail ribbon when moving swiftly (only with intact weapon arm!)
        val maxTrail = maxTrailSamplesCap()
        if (maxTrail > 0 && !f.weaponArmSevered && !f.hasDroppedWeapon) {
            val tipSpeed = sqrt(f.tipVx * f.tipVx + f.tipVy * f.tipVy)
            if (tipSpeed > 2.4f && dt > 0f) {
                while (f.trail.size >= maxTrail) {
                    f.trail.removeAt(0)
                }
                val midX = (f.bladeStartX + f.tipX) * 0.5f
                val midY = (f.bladeStartY + f.tipY) * 0.5f
                f.trail.add(TrailSample(f.tipX, f.tipY, midX, midY, 0.14f))
            }
        }
    }

    private fun solveTwoBoneElbow(
        sx: Float,
        sy: Float,
        hx: Float,
        hy: Float,
        bendDir: Float,
        outElbow: Vec2,
    ) {
        val l1 = 0.28f
        val l2 = 0.28f
        val dx = hx - sx
        val dy = hy - sy
        val dist = sqrt(dx * dx + dy * dy).coerceIn(0.05f, l1 + l2 - 0.01f)
        val cosAngle = ((dist * dist + l1 * l1 - l2 * l2) / (2f * dist * l1)).coerceIn(-1f, 1f)
        val angle = kotlin.math.acos(cosAngle)
        val baseAngle = atan2(dy, dx)
        val elbowAngle = baseAngle + bendDir * angle * 0.9f
        outElbow.set(sx + cos(elbowAngle) * l1, sy + sin(elbowAngle) * l1)
    }

    private fun clampHandToArmReach(f: Fighter) {
        if (f.isFallen) return
        val maxReach = if (f.gripMode == GripMode.HALF_SWORD) 0.68f else 0.64f
        val shX = f.x + f.facing * 0.08f
        val shY = 1.32f - f.crouch
        val hdx = f.handX - shX
        val hdy = f.handY - shY
        val hDist = sqrt(hdx * hdx + hdy * hdy)
        if (hDist > maxReach) {
            val inv = maxReach / hDist
            f.handX = shX + hdx * inv
            f.handY = shY + hdy * inv
        }
        f.handY = f.handY.coerceIn(0.32f, 2.05f)
    }

    private fun syncBladeEndpoints(f: Fighter) {
        if (f.isFallen) return
        val cosA = cos(f.bladeAngle)
        val sinA = sin(f.bladeAngle)
        val gripOffsetAlongWeapon = if (f.gripMode == GripMode.HALF_SWORD) {
            f.weapon.totalLength * f.weapon.halfSwordGripFrac
        } else {
            f.weapon.gripHandleLength * 0.62f
        }
        f.pommelX = f.handX - cosA * gripOffsetAlongWeapon
        f.pommelY = f.handY - sinA * gripOffsetAlongWeapon
        f.bladeStartX = f.pommelX + cosA * (f.weapon.totalLength * f.weapon.bladeStartFrac)
        f.bladeStartY = f.pommelY + sinA * (f.weapon.totalLength * f.weapon.bladeStartFrac)
        f.tipX = f.pommelX + cosA * f.weapon.totalLength
        f.tipY = f.pommelY + sinA * f.weapon.totalLength
        solveTwoBoneElbow(f.frontShoulderPos.x, f.frontShoulderPos.y, f.handX, f.handY, -f.facing, f.frontElbowPos)
        if (!f.weapon.hasShield && (f.gripMode == GripMode.HALF_SWORD || f.weapon.isTwoHandedStandard)) {
            val offFrac = if (f.gripMode == GripMode.HALF_SWORD) 0.14f else 0.10f
            f.offHandPos.set(f.pommelX + cosA * offFrac, f.pommelY + sinA * offFrac)
            solveTwoBoneElbow(f.chestPos.x - f.facing * 0.08f, f.chestPos.y, f.offHandPos.x, f.offHandPos.y, -f.facing, f.offElbowPos)
        }
    }

    private fun resolveWeaponVsWeapon(dt: Float) {
        if (player.weaponArmSevered || player.hasDroppedWeapon || enemy.weaponArmSevered || enemy.hasDroppedWeapon) return
        // Guard/ricasso starts slightly ahead of the hand so crossguards also block incoming steel
        val pStartX = player.pommelX + (player.bladeStartX - player.pommelX) * 0.52f
        val pStartY = player.pommelY + (player.bladeStartY - player.pommelY) * 0.52f
        val eStartX = enemy.pommelX + (enemy.bladeStartX - enemy.pommelX) * 0.52f
        val eStartY = enemy.pommelY + (enemy.bladeStartY - enemy.pommelY) * 0.52f

        var closestDist = segmentClosestPoints(
            pStartX, pStartY, player.tipX, player.tipY,
            eStartX, eStartY, enemy.tipX, enemy.tipY,
        )
        val bladeRadiusSum = 0.078f
        var sweptHit = false
        if (closestDist >= bladeRadiusSum &&
            (player.prevTipX != 0f || player.prevTipY != 0f) &&
            (enemy.prevTipX != 0f || enemy.prevTipY != 0f)
        ) {
            val midPStartX = (pStartX + player.prevBladeStartX) * 0.5f
            val midPStartY = (pStartY + player.prevBladeStartY) * 0.5f
            val midPTipX = (player.tipX + player.prevTipX) * 0.5f
            val midPTipY = (player.tipY + player.prevTipY) * 0.5f
            val midEStartX = (eStartX + enemy.prevBladeStartX) * 0.5f
            val midEStartY = (eStartY + enemy.prevBladeStartY) * 0.5f
            val midETipX = (enemy.tipX + enemy.prevTipX) * 0.5f
            val midETipY = (enemy.tipY + enemy.prevTipY) * 0.5f
            val sweptDist = segmentClosestPoints(
                midPStartX, midPStartY, midPTipX, midPTipY,
                midEStartX, midEStartY, midETipX, midETipY,
            )
            if (sweptDist < bladeRadiusSum) {
                closestDist = sweptDist
                sweptHit = true
            }
        }
        if (closestDist >= bladeRadiusSum) return

        val contactX = (segP1x + segP2x) * 0.5f
        val contactY = (segP1y + segP2y) * 0.5f

        val relVx = player.tipVx - enemy.tipVx
        val relVy = player.tipVy - enemy.tipVy
        val relSpeed = sqrt(relVx * relVx + relVy * relVy)

        // Compute non-zero separating normal from Enemy blade toward Player blade (even when blades cross!)
        var nx: Float
        var ny: Float
        if (closestDist >= 0.005f) {
            nx = (segP1x - segP2x) / closestDist
            ny = (segP1y - segP2y) / closestDist
            // If crossing slightly pushed contact past enemy hand side, flip toward player hand side
            val handBiasX = player.handX - enemy.handX
            val handBiasY = player.handY - enemy.handY
            if (sweptHit && (nx * handBiasX + ny * handBiasY) < 0f) {
                nx = -nx
                ny = -ny
            }
        } else {
            // Blades crossed at an X! Recover perpendicular to opposing blade oriented toward Player's hilt/side
            val eDx = enemy.tipX - eStartX
            val eDy = enemy.tipY - eStartY
            val eLen = max(0.001f, sqrt(eDx * eDx + eDy * eDy))
            nx = -eDy / eLen
            ny = eDx / eLen
            val sideX = (player.handX - segP2x) * 0.7f + (player.x - enemy.x) * 0.3f
            val sideY = (player.handY - segP2y) * 0.7f
            val sideDot = nx * sideX + ny * sideY
            val velDot = -(relVx * nx + relVy * ny)
            val signRef = if (abs(sideDot) > 0.02f) sideDot else if (abs(velDot) > 0.05f) velDot else (player.x - enemy.x) * nx
            if (signRef < 0f) {
                nx = -nx
                ny = -ny
            }
        }

        val pMass = player.weapon.mass * (if (player.gripMode == GripMode.HALF_SWORD) 1.35f else 1f)
        val eMass = enemy.weapon.mass * (if (enemy.gripMode == GripMode.HALF_SWORD) 1.35f else 1f)
        val totalMass = pMass + eMass
        val pShare = eMass / totalMass
        val eShare = pMass / totalMass

        // Solid positional & angular push-out (always enforced, even during parryCooldown!)
        val pen = (bladeRadiusSum - closestDist).coerceIn(0.005f, 0.14f)
        val handPush = pen * 0.78f
        player.handX += nx * handPush * pShare
        player.handY += ny * handPush * pShare
        enemy.handX -= nx * handPush * eShare
        enemy.handY -= ny * handPush * eShare

        val rAx = segP1x - player.handX
        val rAy = segP1y - player.handY
        val torqueA = (rAx * ny - rAy * nx).coerceIn(-1.1f, 1.1f)
        val rBx = segP2x - enemy.handX
        val rBy = segP2y - enemy.handY
        val torqueB = (rBx * (-ny) - rBy * (-nx)).coerceIn(-1.1f, 1.1f)

        val angPush = pen * 1.45f
        player.bladeAngle = normalizeAngle(player.bladeAngle + torqueA * angPush * pShare)
        enemy.bladeAngle = normalizeAngle(enemy.bladeAngle + torqueB * angPush * eShare)

        clampHandToArmReach(player)
        clampHandToArmReach(enemy)
        syncBladeEndpoints(player)
        syncBladeEndpoints(enemy)

        // Contact-point velocity arrest & steel rebound
        val cVAx = player.handVx - player.bladeAngVel * rAy
        val cVAy = player.handVy + player.bladeAngVel * rAx
        val cVBx = enemy.handVx - enemy.bladeAngVel * rBy
        val cVBy = enemy.handVy + enemy.bladeAngVel * rBx
        val vn = (cVAx - cVBx) * nx + (cVAy - cVBy) * ny
        if (vn < 0f) {
            val bounce = if (-vn > 2.2f) 0.36f else 0.08f
            val j = (-(1f + bounce) * vn).coerceIn(0f, 11.5f)
            player.handVx += nx * j * 0.62f * pShare
            player.handVy += ny * j * 0.62f * pShare
            enemy.handVx -= nx * j * 0.62f * eShare
            enemy.handVy -= ny * j * 0.62f * eShare
            player.bladeAngVel = (player.bladeAngVel + torqueA * j * 2.2f * pShare).coerceIn(-22f, 22f)
            enemy.bladeAngVel = (enemy.bladeAngVel + torqueB * j * 2.2f * eShare).coerceIn(-22f, 22f)
        } else {
            // Bind friction while sliding blades against each other
            player.bladeAngVel *= 0.88f
            enemy.bladeAngVel *= 0.88f
        }

        // Parry audio/sparks/callout only when cooldown allows
        if (relSpeed > 1.8f && (player.parryCooldown <= 0f || enemy.parryCooldown <= 0f)) {
            player.parryCooldown = 0.16f
            enemy.parryCooldown = 0.16f
            parries++
            spawnSparkBurst(contactX, contactY, if (relSpeed > 5.5f) 14 else 8)
            spawnShockRing(contactX, contactY, 0xFFF2D492)
            soundQueue.add(if (relSpeed > 5.0f) CombatSound.SteelClashHigh else CombatSound.SteelClashLow)
            hapticPulseStrength = max(hapticPulseStrength, (relSpeed / 10f).coerceIn(0.25f, 0.75f))
            shakeIntensity = max(shakeIntensity, (relSpeed * 0.012f).coerceIn(0.03f, 0.12f))
            hitStopTimer = max(hitStopTimer, (0.016f + relSpeed * 0.003f).coerceIn(0.018f, 0.038f))

            if (relSpeed > 3.6f) {
                addCallout("PARRY", contactX, contactY + 0.16f, 0xFFE5C57B, isCritical = false)
                // Reward clean guarding/heavy blade parries with a crisp riposte counter window!
                if (player.guardHold || pMass > eMass) player.riposteTimer = 0.65f
                if (enemy.guardHold || eMass > pMass) enemy.riposteTimer = 0.65f
            }
            player.balance = max(0f, player.balance - 0.04f * (eMass / pMass))
            enemy.balance = max(0f, enemy.balance - 0.04f * (pMass / eMass))
        } else if (rng.nextFloat() < dt * 16f) {
            spawnSparkBurst(contactX, contactY, 2)
        }
    }

    private fun resolveWeaponVsShield(attacker: Fighter, defender: Fighter) {
        if (attacker.weaponArmSevered || attacker.hasDroppedWeapon) return
        if (!defender.weapon.hasShield || defender.offHandArmSevered || defender.hasDroppedShield) return
        val dist = pointToSegmentDist(
            defender.shieldX, defender.shieldY,
            attacker.bladeStartX, attacker.bladeStartY, attacker.tipX, attacker.tipY,
        )
        val shieldBlockRadius = defender.weapon.shieldRadius + 0.045f
        if (dist < shieldBlockRadius) {
            // Physical push-out so weapons never pass through a raised shield even during cooldown
            var nx = attacker.handX - defender.shieldX
            var ny = attacker.handY - defender.shieldY
            val nLen = sqrt(nx * nx + ny * ny)
            if (nLen > 0.004f) {
                nx /= nLen
                ny /= nLen
            } else {
                nx = -attacker.facing
                ny = 0.25f
            }
            val pen = (shieldBlockRadius - dist).coerceIn(0f, 0.18f)
            attacker.handX += nx * pen * 0.85f
            attacker.handY += ny * pen * 0.85f
            clampHandToArmReach(attacker)
            syncBladeEndpoints(attacker)

            val vn = attacker.handVx * nx + attacker.handVy * ny
            if (vn < 0f) {
                attacker.handVx -= nx * vn * 1.28f
                attacker.handVy -= ny * vn * 1.28f
            }

            val speed = sqrt(attacker.tipVx * attacker.tipVx + attacker.tipVy * attacker.tipVy)
            if (defender.parryCooldown <= 0f && speed > 1.8f) {
                attacker.parryCooldown = 0.20f
                defender.parryCooldown = 0.20f
                attacker.bladeAngVel = -attacker.bladeAngVel * 0.80f - attacker.facing * 4.5f
                attacker.handVx -= attacker.facing * 2.0f
                defender.balance = max(0f, defender.balance - (speed * attacker.weapon.mass * 0.012f))
                spawnSparkBurst(defender.shieldX, defender.shieldY, 9)
                soundQueue.add(CombatSound.PlateRicochet)
                shakeIntensity = max(shakeIntensity, 0.06f)
                hapticPulseStrength = max(hapticPulseStrength, 0.35f)
                addCallout("BLOCKED", defender.shieldX, defender.shieldY + 0.18f, 0xFFC4CAD1, false)
            } else {
                attacker.bladeAngVel *= 0.65f
            }
        }
    }

    private fun resolveKickHit(attacker: Fighter, defender: Fighter) {
        if (attacker.kickTimer <= 0.10f || attacker.kickTimer >= 0.28f || attacker.kickHitApplied) return
        val dist = attacker.frontFootPos.distTo(defender.pelvisPos)
        if (dist < 0.44f) {
            attacker.kickHitApplied = true
            val kickForce = if (attacker.isPlayer && allowCheats()) cheats.mods.kickForceMult else 1f
            defender.vx += attacker.facing * 3.8f * kickForce
            val defIron = defender.isPlayer && (cheats.ironBalance || cheats.mods.noKnockdown) && allowCheats()
            val defGod = defender.isPlayer && cheats.godMode && allowCheats()
            if (!defIron) {
                defender.balance = max(0f, defender.balance - (0.38f * kickForce / defender.poiseScale))
                defender.stunTimer = max(defender.stunTimer, 0.42f)
            }
            defender.bladeAngVel += attacker.facing * 6.5f
            if (!defGod) {
                defender.hp = max(0f, defender.hp - (0.03f * attacker.damageScale / defender.hpScale))
            }
            spawnDustBurst(defender.pelvisPos.x, defender.pelvisPos.y, 7)
            spawnShockRing(defender.pelvisPos.x, defender.pelvisPos.y, 0xFFD99A4E)
            soundQueue.add(CombatSound.KickThud)
            defender.recoilTorsoX += attacker.facing * 0.12f
            emitPainGroan(defender, heavy = false, lethal = false)
            shakeIntensity = max(shakeIntensity, 0.11f)
            hitStopTimer = max(hitStopTimer, 0.032f)
            hapticPulseStrength = max(hapticPulseStrength, 0.65f)
            addCallout("SHOVED!", defender.pelvisPos.x, defender.chestPos.y + 0.28f, 0xFFE5A454, false)

            if (defender.balance <= 0.05f && !defIron) {
                defender.lastHitZone = HitZone.TORSO
                defender.lastHitDirX = attacker.facing
                triggerKnockdown(defender, attacker.facing * 2.7f, isLethal = defender.hp <= 0.08f && !defGod)
            }
        }
    }

    private fun resolveWeaponVsBody(attacker: Fighter, defender: Fighter) {
        if (attacker.weaponArmSevered || attacker.hasDroppedWeapon) return
        val tipSpeed = sqrt(attacker.tipVx * attacker.tipVx + attacker.tipVy * attacker.tipVy)
        val canInflictHit = tipSpeed >= 2.05f
        val segAx = attacker.bladeStartX
        val segAy = attacker.bladeStartY
        val segBx = attacker.tipX
        val segBy = attacker.tipY
        val abx = segBx - segAx
        val aby = segBy - segAy
        val segLenSq = max(1e-5f, abx * abx + aby * aby)

        // Evaluate hit zones in priority order: head, neck, arms (so weapon arms can actually be severed!), torso, legs
        for (zoneIdx in 0..4) {
            val zone: HitZone
            val zx: Float
            val zy: Float
            val zRadius: Float
            when (zoneIdx) {
                0 -> {
                    zone = HitZone.HEAD
                    zx = defender.headPos.x; zy = defender.headPos.y; zRadius = 0.155f
                }
                1 -> {
                    zone = HitZone.NECK
                    zx = defender.neckPos.x; zy = defender.neckPos.y; zRadius = 0.11f
                }
                2 -> {
                    if (defender.weaponArmSevered && defender.offHandArmSevered) continue
                    zone = HitZone.ARMS
                    if (!defender.weaponArmSevered) {
                        zx = (defender.frontElbowPos.x + defender.handX) * 0.5f
                        zy = (defender.frontElbowPos.y + defender.handY) * 0.5f
                    } else {
                        zx = (defender.offElbowPos.x + defender.offHandPos.x) * 0.5f
                        zy = (defender.offElbowPos.y + defender.offHandPos.y) * 0.5f
                    }
                    zRadius = 0.145f
                }
                3 -> {
                    zone = HitZone.TORSO
                    zx = (defender.pelvisPos.x + defender.chestPos.x) * 0.5f
                    zy = (defender.pelvisPos.y + defender.chestPos.y) * 0.5f
                    zRadius = 0.22f
                }
                else -> {
                    zone = HitZone.LEGS
                    zx = (defender.pelvisPos.x + defender.frontKneePos.x) * 0.5f
                    zy = 0.44f
                    zRadius = 0.18f
                }
            }
            val tClosest = (((zx - segAx) * abx + (zy - segAy) * aby) / segLenSq).coerceIn(0f, 1f)
            val cBx = segAx + tClosest * abx
            val cBy = segAy + tClosest * aby
            val dxBody = cBx - zx
            val dyBody = cBy - zy
            val dEdge = sqrt(dxBody * dxBody + dyBody * dyBody)
            if (dEdge > zRadius) continue

            // Always apply physical body stopping / armor deflection on solid body zones (never ghost through!)
            var nx: Float
            var ny: Float
            if (dEdge >= 0.004f) {
                nx = dxBody / dEdge
                ny = dyBody / dEdge
            } else {
                val hx = attacker.handX - zx
                val hy = attacker.handY - zy
                val hLen = sqrt(hx * hx + hy * hy)
                if (hLen > 0.004f) {
                    nx = hx / hLen
                    ny = hy / hLen
                } else {
                    nx = -attacker.facing
                    ny = 0.15f
                }
            }

            if (!canInflictHit || defender.zoneHitCooldown[zone.ordinal] > 0f) {
                if (zone != HitZone.ARMS) {
                    val pen = (zRadius - dEdge).coerceIn(0f, 0.14f)
                    attacker.handX += nx * pen * 0.62f
                    attacker.handY += ny * pen * 0.62f
                    clampHandToArmReach(attacker)
                    syncBladeEndpoints(attacker)
                    val vn = attacker.handVx * nx + attacker.handVy * ny
                    if (vn < 0f) {
                        attacker.handVx -= nx * vn * 1.05f
                        attacker.handVy -= ny * vn * 1.05f
                    }
                    attacker.bladeAngVel *= 0.62f
                    break
                }
                continue
            }

            // Distinguish Thrust vs Slash by alignment of tip velocity with blade direction
            val bx = cos(attacker.bladeAngle)
            val by = sin(attacker.bladeAngle)
            val vxNorm = attacker.tipVx / max(0.001f, tipSpeed)
            val vyNorm = attacker.tipVy / max(0.001f, tipSpeed)
            val thrustAlign = abs(bx * vxNorm + by * vyNorm)
            val isThrust = thrustAlign > 0.62f

            val tipDist = sqrt((attacker.tipX - zx) * (attacker.tipX - zx) + (attacker.tipY - zy) * (attacker.tipY - zy))
            val isHalfSwordThrust = isThrust && attacker.gripMode == GripMode.HALF_SWORD && tipDist < zRadius + 0.16f

            // Tougher armor mitigation & grounded multi-exchange duel pacing (no one-touch kills)
            val baseArmor = (defender.armorFor(zone) + if (defender.isPlayer && allowCheats()) cheats.mods.playerDefenseBonus else 0f).coerceIn(0f, 0.96f)
            val penCheat = if (attacker.isPlayer && allowCheats()) cheats.mods.armorPenBonus else 0f
            val effectivePen = (attacker.weapon.armorPen + penCheat + (if (isHalfSwordThrust) 0.36f else if (isThrust) 0.14f else 0f)).coerceIn(0f, 0.96f)
            val armorBlock = (baseArmor * (1f - effectivePen * 0.80f)).coerceIn(0f, 0.90f)

            val velocityFactor = ((tipSpeed - 2.05f) / 6.6f).coerceIn(0.26f, 1.55f)
            val isSweetSpot = tClosest > 0.68f && tipSpeed > 3.6f
            val isRiposte = attacker.riposteTimer > 0f
            if (isRiposte) attacker.riposteTimer = 0f
            val sweetMult = if (isSweetSpot) 1.18f else 1.0f
            val riposteMult = if (isRiposte) 1.28f else 1.0f

            val rawDamage = (if (isThrust) {
                attacker.weapon.thrustDamage * velocityFactor * (if (isHalfSwordThrust) 1.38f else 1.0f)
            } else {
                attacker.weapon.cutDamage * velocityFactor + attacker.weapon.bluntDamage * velocityFactor * 0.45f
            }) * 0.58f * sweetMult * riposteMult
            val bluntShock = attacker.weapon.bluntDamage * velocityFactor * (1f + baseArmor * 0.32f) * 0.76f * riposteMult

            val zoneMult = when (zone) {
                HitZone.HEAD -> 1.32f
                HitZone.NECK -> 1.48f
                HitZone.TORSO -> 0.95f
                HitZone.LEGS -> 0.76f
                HitZone.ARMS -> 0.74f
            }

            val fleshDamage = rawDamage * (1f - armorBlock) * zoneMult
            val plateImpact = rawDamage * armorBlock * 0.22f + bluntShock * 0.44f * zoneMult
            val dmgCheat = if (allowCheats()) {
                if (attacker.isPlayer) cheats.mods.playerDmgMult else cheats.mods.enemyDmgMult
            } else 1f
            val scaledRaw = (fleshDamage + plateImpact * 0.60f) * attacker.damageScale * dmgCheat / defender.hpScale
            val isGodTarget = defender.isPlayer && cheats.godMode && allowCheats()
            val isIronTarget = defender.isPlayer && (cheats.ironBalance || cheats.mods.noKnockdown) && allowCheats()
            val isOhkHit = attacker.isPlayer && (cheats.oneHitKill || cheats.mods.enemyFragile) && allowCheats()
            // Cap single-blow damage so normal enemies always survive multiple clean strikes
            val finalDamage = when {
                isGodTarget -> 0f
                isOhkHit -> 1.0f
                attacker.isPlayer && allowCheats() && cheats.mods.playerDmgMult > 1.05f -> scaledRaw.coerceIn(0.02f, 1.0f)
                else -> scaledRaw.coerceIn(0.012f, 0.32f)
            }

            // Cooldown & physical rebound
            defender.zoneHitCooldown[zone.ordinal] = 0.38f
            defender.hitFlashTimer = 0.22f
            defender.hitFlashZone = zone
            defender.hp = if (isGodTarget) defender.hp else max(0f, defender.hp - finalDamage)
            if (attacker.isPlayer && allowCheats() && cheats.mods.vampireMode && finalDamage > 0f) {
                attacker.hp = (attacker.hp + finalDamage * 0.25f).coerceAtMost(1f)
            }
            if (defender.isPlayer && allowCheats() && cheats.mods.thornsPct > 0f && scaledRaw > 0f) {
                attacker.hp = max(0f, attacker.hp - scaledRaw * cheats.mods.thornsPct)
            }
            if (!isGodTarget) {
                defender.zoneHp[zone.ordinal] = max(0f, defender.zoneHp[zone.ordinal] - finalDamage * 1.15f)
            }
            if (!isIronTarget) {
                defender.balance = max(0f, defender.balance - ((0.10f + bluntShock * 0.36f) * zoneMult / defender.poiseScale))
            }
            val isImmovableTarget = defender.isPlayer && allowCheats() && cheats.mods.immovablePlayer
            val kbCheat = if (attacker.isPlayer && allowCheats()) cheats.mods.knockbackMult else 1f
            if (!isImmovableTarget) {
                defender.vx += attacker.facing * (0.95f + velocityFactor * 1.15f) * kbCheat
                defender.leanVel -= attacker.facing * (2.0f + velocityFactor * 1.6f) * kbCheat.coerceAtMost(3f)
            }
            defender.lastHitZone = zone
            defender.lastHitDirX = attacker.facing

            // Living micro-recoil snaps the struck body zone immediately on impact
            val snap = if (isImmovableTarget) 0f else (0.09f + velocityFactor * 0.08f).coerceAtMost(0.20f)
            when (zone) {
                HitZone.HEAD -> {
                    defender.recoilHeadX += attacker.facing * snap * 1.35f
                    defender.recoilHeadY += if (isImmovableTarget) 0f else 0.045f
                    defender.recoilTorsoX += attacker.facing * snap * 0.45f
                }
                HitZone.NECK -> {
                    defender.recoilHeadX += attacker.facing * snap * 1.15f
                    defender.recoilTorsoX += attacker.facing * snap * 0.65f
                }
                HitZone.TORSO -> defender.recoilTorsoX += attacker.facing * snap * 1.15f
                HitZone.ARMS -> defender.recoilArmX += attacker.facing * snap * 1.2f
                HitZone.LEGS -> defender.recoilLegX += attacker.facing * snap * 1.25f
            }

            val isDeflectedOnPlate = !isOhkHit && armorBlock > 0.48f && attacker.weapon.bluntDamage < 0.25f && !isHalfSwordThrust
            val forceHyperCrit = attacker.isPlayer && allowCheats() && cheats.mods.hyperCrit
            val isGapCrit = isOhkHit || forceHyperCrit || (isHalfSwordThrust && (zone == HitZone.HEAD || zone == HitZone.NECK)) ||
                (zone == HitZone.NECK && finalDamage > 0.13f)
            val willBeLethal = !isGodTarget && defender.hp <= 0.035f

            if (attacker.isPlayer && !isDemoMode) {
                landedHits++
                lastHitZone = zone
                lastHitTime = boutTime
                if (isGapCrit) gapCrits++
                if (allowCheats() && cheats.mods.shieldBreaker) {
                    defender.guardHold = false
                    defender.balance = max(0f, defender.balance - 0.55f)
                    defender.stunTimer = max(defender.stunTimer, 0.55f)
                    spawnShockRing(zx, zy, 0xFFE5A454)
                }
                if (allowCheats() && cheats.mods.bloodNova) {
                    spawnShockRing(zx, zy, 0xFFB8120EL)
                    spawnBloodSpray(zx, zy, attacker.facing, 28, severe = true)
                    spawnScreenBlood(2)
                }
            }

            if (isDeflectedOnPlate) {
                attacker.bladeAngVel = -attacker.bladeAngVel * 0.68f
                spawnSparkBurst(zx, zy, 8)
                soundQueue.add(CombatSound.PlateRicochet)
                addCallout("DEFLECTED", zx, zy + 0.18f, 0xFFC4CAD1, false)
                shakeIntensity = max(shakeIntensity, 0.05f)
                hapticPulseStrength = max(hapticPulseStrength, 0.28f)
            } else {
                // Crisp gore on flesh wounds, brutal crushes, and gap crits
                val woundKind = when {
                    isThrust -> WoundKind.STAB
                    attacker.weapon.bluntDamage > attacker.weapon.cutDamage -> WoundKind.CRUSH
                    else -> WoundKind.SLASH
                }
                val goreMult = if (allowCheats()) cheats.mods.goreMult.coerceIn(1f, 3.5f) else 1.0f
                if (fleshDamage > 0.024f || willBeLethal || isOhkHit) {
                    if (goreQuality != QualityLevel.NONE) {
                        defender.woundCount++
                        attacker.bloodCoat = (attacker.bloodCoat + fleshDamage * 2.8f + 0.22f).coerceAtMost(1.0f)
                        recordWound(defender, zone, woundKind, attacker.bladeAngle, finalDamage.coerceAtLeast(0.10f))
                    }
                    if (!isGodTarget) {
                        val bleedCheat = if (attacker.isPlayer && allowCheats()) cheats.mods.bleedMult else 1f
                        defender.bleedRate = (defender.bleedRate + fleshDamage * 0.105f * bleedCheat).coerceAtMost(0.20f)
                    }

                    val baseDrops = when {
                        willBeLethal && (zone == HitZone.HEAD || zone == HitZone.NECK) -> 24
                        isGapCrit -> 18
                        finalDamage > 0.14f -> 14
                        else -> 10
                    }
                    spawnBloodSpray(zx, zy, attacker.facing, (baseDrops * goreMult).toInt().coerceAtMost(38), severe = isGapCrit || finalDamage > 0.14f || willBeLethal)
                    if (isGapCrit || finalDamage > 0.09f || attacker.weapon.bluntDamage >= 0.24f || attacker.weapon.cutDamage >= 0.30f) {
                        spawnFleshChunks(zx, zy, attacker.facing, ((if (isGapCrit || willBeLethal) 4 else 2) * goreMult).toInt().coerceAtMost(6))
                    }
                    if (attacker.weapon.bluntDamage >= 0.28f || (willBeLethal && zone == HitZone.HEAD) || (goreMult > 1.5f && allowCheats())) {
                        spawnBoneShards(zx, zy, attacker.facing, ((if (willBeLethal) 4 else 2) * goreMult).toInt().coerceAtMost(6))
                        soundQueue.add(CombatSound.BoneBreak)
                    }
                    if (zone == HitZone.NECK && (isGapCrit || finalDamage > 0.10f)) {
                        defender.arterialSpurtTimer = max(defender.arterialSpurtTimer, 2.8f)
                        soundQueue.add(CombatSound.FleshGurgle)
                    }
                    if (!isDemoMode && (isGapCrit || finalDamage > 0.14f || willBeLethal || goreMult > 1.5f)) {
                        spawnScreenBlood(if (goreMult > 1.5f) 3 else if (defender.isPlayer) 2 else 1)
                    }
                    if (abs(zx) < ARENA_HALF_WIDTH - 0.1f && (isGapCrit || finalDamage > 0.10f)) {
                        addFenceSplatter(zx + attacker.facing * (0.25f + rng.nextFloat() * 0.65f), zy)
                    }
                    soundQueue.add(if (attacker.weapon.bluntDamage > attacker.weapon.cutDamage) CombatSound.BluntCrunch else CombatSound.FleshCut)
                    emitPainGroan(
                        defender,
                        heavy = isGapCrit || finalDamage > 0.12f || zone == HitZone.HEAD || zone == HitZone.NECK,
                        lethal = willBeLethal,
                    )
                } else {
                    spawnShockRing(zx, zy, 0xFFD97828)
                    spawnSparkBurst(zx, zy, 6)
                    if (attacker.weapon.bluntDamage >= 0.28f) {
                        spawnBloodMist(zx, zy, attacker.facing, 2)
                        emitPainGroan(defender, heavy = false, lethal = false)
                    }
                    soundQueue.add(CombatSound.BluntCrunch)
                }

                // Decapitation, ARM SEVERING (Bloody Bastards style!), OR flying helmet on brutal blows!
                val isSharpWeapon = attacker.weapon.cutDamage >= 0.22f || isHalfSwordThrust
                val forceDismember = attacker.isPlayer && (cheats.instantBehead || cheats.mods.alwaysDismember) && allowCheats()
                val canDecap = (forceDismember && willBeLethal && !defender.isDecapitated) ||
                    (willBeLethal && (zone == HitZone.NECK || zone == HitZone.HEAD) &&
                        isSharpWeapon && !defender.isDecapitated && (isGapCrit || finalDamage > 0.12f || rng.nextFloat() < 0.68f))
                val forceHelmPop = attacker.isPlayer && allowCheats() && cheats.mods.helmPopAlways && !defender.helmPoppedOff &&
                    defender.armorLoadout.helmet != HelmetPiece.BARE_COIF
                val canPopHelm = forceHelmPop || (willBeLethal && !canDecap && zone == HitZone.HEAD &&
                    defender.armorLoadout.helmet != HelmetPiece.BARE_COIF && !defender.helmPoppedOff)

                // Sever weapon arm first, then off-hand/shield arm on repeated/brutal arm cuts!
                var didSeverWeaponArm = false
                var didSeverOffArm = false
                if (!canDecap && zone == HitZone.ARMS && !isGodTarget && (isSharpWeapon || attacker.weapon.bluntDamage >= 0.34f)) {
                    val armHp = defender.zoneHp[HitZone.ARMS.ordinal]
                    val severThresholdMet = (forceDismember && (finalDamage > 0.04f)) ||
                        armHp <= 0.14f ||
                        (armHp <= 0.34f && (finalDamage >= 0.10f || isSweetSpot || isRiposte))
                    if (severThresholdMet) {
                        if (!defender.weaponArmSevered) {
                            triggerArmSever(defender, isWeaponArm = true, attacker.facing * (2.4f + velocityFactor * 1.6f))
                            didSeverWeaponArm = true
                            // Reset arm HP slightly so the SECOND arm takes a dedicated follow-up chop!
                            defender.zoneHp[HitZone.ARMS.ordinal] = 0.42f
                        } else if (!defender.offHandArmSevered) {
                            triggerArmSever(defender, isWeaponArm = false, attacker.facing * (2.2f + velocityFactor * 1.4f))
                            didSeverOffArm = true
                        }
                    }
                }

                // Heavy Guard Break if defender is guarding with depleted posture
                val didGuardBreak = !canDecap && defender.guardHold && defender.balance <= 0.14f && !isIronTarget
                if (didGuardBreak) {
                    defender.guardHold = false
                    defender.stunTimer = max(defender.stunTimer, 0.72f)
                    spawnShockRing(zx, zy, 0xFFE5A454)
                    soundQueue.add(CombatSound.ArmorClankHeavy)
                }

                if (canDecap) {
                    triggerDecapitation(defender, attacker.facing * (2.6f + velocityFactor * 1.8f))
                } else if (canPopHelm) {
                    triggerHelmPopOff(defender, attacker.facing * (2.2f + velocityFactor * 1.5f))
                }

                val hsScale = if (allowCheats()) {
                    if (cheats.mods.zeroHitstop) 0f else cheats.mods.hitstopMult
                } else 1f
                defender.stunTimer = max(defender.stunTimer, (0.14f + finalDamage * 0.72f).coerceAtMost(0.58f))
                val extraHitStop = if (didSeverWeaponArm || didSeverOffArm || canDecap) 0.048f else if (isRiposte) 0.022f else 0f
                if (hsScale > 0f) {
                    hitStopTimer = max(hitStopTimer, (0.026f + finalDamage * 0.08f + extraHitStop).coerceIn(0.026f, 0.105f) * hsScale)
                }
                shakeIntensity = max(shakeIntensity, (0.08f + finalDamage * 0.38f + if (didSeverWeaponArm || didSeverOffArm) 0.14f else 0f).coerceIn(0.08f, 0.36f))
                hapticPulseStrength = max(hapticPulseStrength, (0.50f + finalDamage * 0.9f).coerceAtMost(1.0f))

                val label = when {
                    canDecap -> "BEHEADED!"
                    didSeverWeaponArm -> "ARM SEVERED!"
                    didSeverOffArm -> if (defender.weapon.hasShield) "SHIELD ARM LOST!" else "ARM LOST!"
                    didGuardBreak -> "GUARD BREAK!"
                    isRiposte -> "RIPOSTE!"
                    canPopHelm -> "CRUSHED HELM!"
                    isGapCrit && zone == HitZone.HEAD -> "VISOR GAP!"
                    isGapCrit && zone == HitZone.NECK -> "THROAT!"
                    isSweetSpot -> "SWEET SPOT!"
                    attacker.weapon.bluntDamage >= 0.34f && baseArmor > 0.4f -> "CRUSH!"
                    zone == HitZone.HEAD -> "HEAD!"
                    zone == HitZone.NECK -> "NECK!"
                    zone == HitZone.ARMS -> "ARM CUT!"
                    zone == HitZone.LEGS -> "HAMSTRING!"
                    else -> if (isThrust) "THRUST" else "CUT"
                }
                addCallout(
                    text = label,
                    x = zx,
                    y = zy + 0.22f,
                    colorHex = if (canDecap || didSeverWeaponArm || didSeverOffArm || isGapCrit) 0xFFFF4035
                        else if (isRiposte || isSweetSpot || didGuardBreak) 0xFFFFD54F
                        else if (fleshDamage > 0.08f) 0xFFE86A54
                        else 0xFFE5C57B,
                    isCritical = canDecap || didSeverWeaponArm || didSeverOffArm || isGapCrit || isRiposte || didGuardBreak,
                )
            }

            // Physical blade resistance / armor rebound so swings stop or bounce off the enemy
            val pen = (zRadius - dEdge).coerceIn(0f, 0.14f)
            val leverX = cBx - attacker.handX
            val leverY = cBy - attacker.handY
            val impactTorque = (leverX * ny - leverY * nx).coerceIn(-1.0f, 1.0f)
            if (isDeflectedOnPlate) {
                attacker.handX += nx * pen * 0.85f
                attacker.handY += ny * pen * 0.85f
                attacker.bladeAngle = normalizeAngle(attacker.bladeAngle + impactTorque * pen * 1.4f)
                attacker.bladeAngVel = (-attacker.bladeAngVel * 0.55f + impactTorque * 5.2f).coerceIn(-20f, 20f)
                val vn = attacker.handVx * nx + attacker.handVy * ny
                if (vn < 0f) {
                    attacker.handVx -= nx * vn * 1.42f
                    attacker.handVy -= ny * vn * 1.42f
                }
            } else {
                // Blade bites into flesh/padding and arrests forward swing instead of passing right through
                attacker.handX += nx * pen * 0.54f
                attacker.handY += ny * pen * 0.54f
                attacker.bladeAngVel *= 0.28f
                attacker.handVx *= 0.44f
                attacker.handVy *= 0.44f
                val vn = attacker.handVx * nx + attacker.handVy * ny
                if (vn < 0f) {
                    attacker.handVx -= nx * vn * 1.06f
                    attacker.handVy -= ny * vn * 1.06f
                }
            }
            clampHandToArmReach(attacker)
            syncBladeEndpoints(attacker)

            // Knockdown / KO check
            if (defender.hp <= 0.015f || (defender.balance <= 0.03f && finalDamage > 0.10f)) {
                triggerKnockdown(defender, attacker.facing * (2.2f + velocityFactor * 1.7f), isLethal = willBeLethal)
            }
            break
        }
    }

    /**
     * Allows beating/mutilating fallen fighters with real ragdoll limb impulses, gore sprays,
     * and muffled agony groans (classic Bloody Bastards brutality).
     */
    private fun resolveWeaponVsRagdoll(attacker: Fighter, fallen: Fighter) {
        if (attacker.weaponArmSevered || attacker.hasDroppedWeapon) return
        val tipSpeed = sqrt(attacker.tipVx * attacker.tipVx + attacker.tipVy * attacker.tipVy)
        if (tipSpeed < 2.1f) return
        val targets = intArrayOf(NodeIdx.HEAD, NodeIdx.CHEST, NodeIdx.PELVIS, NodeIdx.L_KNEE, NodeIdx.R_KNEE, NodeIdx.R_HAND)
        for (idx in targets) {
            if (fallen.isDecapitated && idx == NodeIdx.HEAD) continue
            val zoneKey = when (idx) {
                NodeIdx.HEAD -> HitZone.HEAD.ordinal
                NodeIdx.CHEST, NodeIdx.PELVIS -> HitZone.TORSO.ordinal
                NodeIdx.R_HAND -> HitZone.ARMS.ordinal
                else -> HitZone.LEGS.ordinal
            }
            if (fallen.zoneHitCooldown[zoneKey] > 0f) continue
            val n = fallen.ragdollNodes[idx]
            val d = pointToSegmentDist(n.x, n.y, attacker.bladeStartX, attacker.bladeStartY, attacker.tipX, attacker.tipY)
            if (d > n.radius + 0.12f) continue

            fallen.zoneHitCooldown[zoneKey] = 0.28f
            val hitPower = (tipSpeed / 5.5f).coerceIn(0.45f, 1.15f)
            // Controlled limb knock without launching the whole corpse across the arena
            val impulseVx = (attacker.facing * hitPower * 2.2f * FIXED_DT).coerceIn(-0.036f, 0.036f)
            val impulseVy = ((0.9f + hitPower * 1.1f) * FIXED_DT).coerceIn(0f, 0.028f)
            n.prevX = n.x - impulseVx
            n.prevY = n.y - impulseVy
            if (idx == NodeIdx.CHEST) {
                val headNode = fallen.ragdollNodes[NodeIdx.HEAD]
                headNode.prevY = headNode.y - min(0.016f, 0.8f * FIXED_DT)
            }

            if (goreQuality != QualityLevel.NONE) {
                fallen.woundCount++
                attacker.bloodCoat = (attacker.bloodCoat + 0.22f).coerceAtMost(1.0f)
            }
            spawnBloodSpray(n.x, max(0.08f, n.y), attacker.facing, 20, severe = true)
            spawnFleshChunks(n.x, max(0.08f, n.y), attacker.facing, 4)
            if (attacker.weapon.bluntDamage >= 0.26f) {
                spawnBoneShards(n.x, max(0.08f, n.y), attacker.facing, 3)
            }
            soundQueue.add(if (attacker.weapon.bluntDamage > attacker.weapon.cutDamage) CombatSound.BluntCrunch else CombatSound.FleshCut)
            if (!fallen.isDead && !fallen.isDecapitated) {
                fallen.hp = max(0f, fallen.hp - 0.08f)
                emitPainGroan(fallen, heavy = true, lethal = fallen.hp <= 0.02f)
                if (fallen.hp <= 0.02f) fallen.isDead = true
            }
            shakeIntensity = max(shakeIntensity, 0.09f)
            hapticPulseStrength = max(hapticPulseStrength, 0.45f)
            attacker.bladeAngVel *= 0.45f
            attacker.handVy = max(attacker.handVy, 0.4f)
            break
        }
    }

    private fun triggerDecapitation(f: Fighter, launchVx: Float) {
        if (f.isDecapitated) return
        if (f.isPlayer && allowCheats() && (cheats.godMode || cheats.mods.noPlayerDismember)) return
        f.isDecapitated = true
        f.isDead = true
        f.arterialSpurtTimer = 4.4f
        val headX = f.headPos.x
        val headY = max(0.28f, f.headPos.y)
        if (severedParts.size >= 4) severedParts.removeAt(0)
        severedParts.add(
            SeveredPart(
                x = headX,
                y = headY,
                vx = launchVx * (0.9f + rng.nextFloat() * 0.4f),
                vy = 4.4f + rng.nextFloat() * 1.8f,
                angle = 0f,
                angVel = (if (launchVx >= 0f) -1f else 1f) * (10f + rng.nextFloat() * 8f),
                helmet = f.armorLoadout.helmet,
                metalTintHex = f.metalTintHex,
                isHeadWithHelm = true,
                isPlayer = f.isPlayer,
                isBoss = f.isBoss,
                facing = f.facing,
            ),
        )
        soundQueue.add(CombatSound.FleshGurgle)
        soundQueue.add(CombatSound.BoneBreak)
        spawnBloodMist(headX, headY - 0.06f, if (launchVx >= 0f) 1f else -1f, 3)
        spawnBoneShards(headX, headY - 0.06f, if (launchVx >= 0f) 1f else -1f, 4)
        spawnFleshChunks(headX, headY - 0.06f, if (launchVx >= 0f) 1f else -1f, 4)
        spawnBloodSpray(headX, headY - 0.08f, if (launchVx >= 0f) 1f else -1f, 22, severe = true)
        addFenceSplatter(headX + (if (launchVx >= 0f) 0.45f else -0.45f), headY)
        if (!isDemoMode) spawnScreenBlood(3)
    }

    private fun triggerHelmPopOff(f: Fighter, launchVx: Float) {
        if (f.helmPoppedOff) return
        f.helmPoppedOff = true
        val headX = f.headPos.x
        val headY = max(0.28f, f.headPos.y + 0.06f)
        if (severedParts.size >= 6) severedParts.removeAt(0)
        severedParts.add(
            SeveredPart(
                x = headX,
                y = headY,
                vx = launchVx * 0.85f,
                vy = 4.0f + rng.nextFloat() * 1.6f,
                angle = 0f,
                angVel = (if (launchVx >= 0f) -1f else 1f) * (12f + rng.nextFloat() * 7f),
                helmet = f.armorLoadout.helmet,
                metalTintHex = f.metalTintHex,
                isHeadWithHelm = false,
                isPlayer = f.isPlayer,
                isBoss = f.isBoss,
                facing = f.facing,
                kind = SeveredPartKind.HELMET_ONLY,
            ),
        )
        soundQueue.add(CombatSound.PlateRicochet)
        spawnSparkBurst(headX, headY, 10)
    }

    private fun triggerArmSever(f: Fighter, isWeaponArm: Boolean, launchVx: Float) {
        if (f.isPlayer && allowCheats() && (cheats.godMode || cheats.mods.noPlayerDismember)) return
        if (isWeaponArm) {
            if (f.weaponArmSevered) return
            f.weaponArmSevered = true
            f.armStumpSpurtTimer = 4.4f
            f.gripMode = GripMode.STANDARD
            dropWeapon(f)
            f.trail.clear()
        } else {
            if (f.offHandArmSevered) return
            f.offHandArmSevered = true
            f.offArmStumpSpurtTimer = 4.2f
            f.gripMode = GripMode.STANDARD
            if (f.weapon.hasShield && !f.hasDroppedShield) {
                dropShield(f, launchVx * 0.72f)
            }
        }
        val armX = if (isWeaponArm) (f.frontElbowPos.x + f.handX) * 0.5f else (f.offElbowPos.x + f.offHandPos.x) * 0.5f
        val armY = max(0.32f, if (isWeaponArm) (f.frontElbowPos.y + f.handY) * 0.5f else (f.offElbowPos.y + f.offHandPos.y) * 0.5f)
        if (severedParts.size >= 6) severedParts.removeAt(0)
        severedParts.add(
            SeveredPart(
                x = armX,
                y = armY,
                vx = launchVx * (0.85f + rng.nextFloat() * 0.35f),
                vy = 3.6f + rng.nextFloat() * 1.5f,
                angle = if (isWeaponArm) f.bladeAngle else -f.facing * 0.6f,
                angVel = (if (launchVx >= 0f) -1f else 1f) * (11f + rng.nextFloat() * 7f),
                helmet = f.armorLoadout.helmet,
                metalTintHex = f.metalTintHex,
                isHeadWithHelm = false,
                isPlayer = f.isPlayer,
                isBoss = f.isBoss,
                facing = f.facing,
                kind = if (isWeaponArm) SeveredPartKind.ARM_WEAPON else SeveredPartKind.ARM_OFFHAND,
                tunicColorHex = f.tunicColorHex,
                isArmoredArm = f.armorLoadout.chestplate.armsArmor >= 0.42f,
            ),
        )
        f.bleedRate = (f.bleedRate + 0.018f).coerceAtMost(0.20f)
        soundQueue.add(CombatSound.FleshGurgle)
        soundQueue.add(CombatSound.BoneBreak)
        emitPainGroan(f, heavy = true, lethal = false)
        spawnBloodMist(armX, armY, if (launchVx >= 0f) 1f else -1f, 3)
        spawnBoneShards(armX, armY, if (launchVx >= 0f) 1f else -1f, 4)
        spawnFleshChunks(armX, armY, if (launchVx >= 0f) 1f else -1f, 4)
        spawnBloodSpray(armX, armY, if (launchVx >= 0f) 1f else -1f, 20, severe = true)
        addFenceSplatter(armX + (if (launchVx >= 0f) 0.35f else -0.35f), armY)
        if (!isDemoMode) spawnScreenBlood(2)
    }

    private fun dropShield(f: Fighter, launchVx: Float) {
        if (f.hasDroppedShield || !f.weapon.hasShield) return
        f.hasDroppedShield = true
        if (severedParts.size >= 6) severedParts.removeAt(0)
        severedParts.add(
            SeveredPart(
                x = f.shieldX,
                y = max(0.32f, f.shieldY),
                vx = launchVx,
                vy = 2.8f + rng.nextFloat() * 1.2f,
                angle = 0f,
                angVel = (if (launchVx >= 0f) -1f else 1f) * (7f + rng.nextFloat() * 5f),
                helmet = f.armorLoadout.helmet,
                metalTintHex = f.metalTintHex,
                isHeadWithHelm = false,
                isPlayer = f.isPlayer,
                isBoss = f.isBoss,
                facing = f.facing,
                kind = SeveredPartKind.SHIELD,
                tunicColorHex = f.tunicColorHex,
                weaponType = f.weapon,
            ),
        )
        soundQueue.add(CombatSound.SteelClashLow)
    }

    private fun emitPainGroan(f: Fighter, heavy: Boolean, lethal: Boolean) {
        if (f.isDecapitated) return
        if (!lethal && f.groanCooldown > 0f) return
        val sound = when {
            lethal -> CombatSound.DeathRattle
            f.armorFor(HitZone.HEAD) >= 0.56f && !f.helmPoppedOff -> CombatSound.PainGroanHelm
            heavy -> CombatSound.PainGroanHeavy
            else -> CombatSound.PainGroanLight
        }
        soundQueue.add(sound)
        f.groanCooldown = if (lethal) 1.4f else if (heavy) 0.50f else 0.28f
    }

    private fun recordWound(f: Fighter, zone: HitZone, kind: WoundKind, bladeAngle: Float, dmg: Float) {
        if (goreQuality == QualityLevel.NONE) return
        val maxWounds = when (goreQuality) {
            QualityLevel.NONE -> 0
            QualityLevel.LOW -> 3
            QualityLevel.MEDIUM -> 7
            QualityLevel.HIGH -> 12
            QualityLevel.ULTRA_HIGH -> 18
        }
        if (f.wounds.size >= maxWounds) f.wounds.removeAt(0)
        f.wounds.add(
            BodyWound(
                zone = zone,
                localX = (rng.nextFloat() - 0.5f) * 0.14f,
                localY = (rng.nextFloat() - 0.5f) * 0.18f,
                angle = bladeAngle + (rng.nextFloat() - 0.5f) * 0.5f,
                size = (0.045f + dmg * 0.22f).coerceIn(0.045f, 0.115f),
                kind = kind,
            ),
        )
    }

    private fun triggerKnockdown(f: Fighter, pushVx: Float, isLethal: Boolean) {
        if (f.isFallen) return
        f.isFallen = true
        f.isDead = isLethal
        f.fallTimer = 0f
        f.deathTwitchTimer = if (isLethal) 1.65f else 0f
        f.standUpProgress = 0f
        f.standUpAnchorX = f.pelvisPos.x.coerceIn(-ARENA_HALF_WIDTH + 0.55f, ARENA_HALF_WIDTH - 0.55f)
        f.lastStandUpTapAge = 99f
        f.sufferGroanTimer = 1.6f
        val heavyArmor = f.armorLoadout.weightMultiplier >= 1.16f
        soundQueue.add(if (heavyArmor) CombatSound.ArmorClankHeavy else CombatSound.BodyFall)
        if (isLethal && !f.isDecapitated) emitPainGroan(f, heavy = true, lethal = true)
        shakeIntensity = max(shakeIntensity, if (heavyArmor) 0.26f else 0.20f)
        hapticPulseStrength = 1.0f
        addCallout(
            text = if (f.isDecapitated) "EXECUTED!" else if (isLethal) "DOWN!" else "KNOCKED DOWN!",
            x = f.headPos.x,
            y = f.headPos.y + 0.24f,
            colorHex = 0xFFFF594D,
            isCritical = true,
        )

        val clampedPush = pushVx.coerceIn(-2.8f, 2.8f)
        if (isLethal || f.woundCount > 0) {
            spawnBloodSpray(f.chestPos.x, f.chestPos.y, if (clampedPush >= 0f) 1f else -1f, if (isLethal) 26 else 14, severe = isLethal)
            addBloodDecal(f.x, if (isLethal) 0.44f else 0.26f, kind = BloodDecalKind.POOL, dirX = if (clampedPush >= 0f) 1f else -1f)
        }

        // Zone-driven ragdoll knockback (clamped so deaths collapse with weight instead of flinging)
        val dir = if (clampedPush >= 0f) 1f else -1f
        val z = f.lastHitZone
        val headVx = when (z) {
            HitZone.HEAD -> 1.65f * dir
            HitZone.NECK -> 1.35f * dir
            HitZone.LEGS -> -0.45f * dir
            else -> 0.85f * dir
        }
        val chestVx = when (z) {
            HitZone.TORSO -> 1.25f * dir
            HitZone.LEGS -> -0.25f * dir
            else -> 0.55f * dir
        }
        val footVx = when (z) {
            HitZone.LEGS -> 1.55f * dir
            else -> -0.15f * dir
        }
        val footVy = if (z == HitZone.LEGS) 1.0f else 0.08f

        val initVx = ragdollInitVx
        val initVy = ragdollInitVy
        fun seedNode(idx: Int, px: Float, py: Float, vxBoost: Float = 0f, vyBoost: Float = 0f) {
            val n = f.ragdollNodes[idx]
            n.x = px.coerceIn(-ARENA_HALF_WIDTH + 0.35f, ARENA_HALF_WIDTH - 0.35f)
            n.y = max(n.radius, py)
            initVx[idx] = (clampedPush + vxBoost).coerceIn(-3.0f, 3.0f)
            initVy[idx] = vyBoost.coerceIn(-1.5f, 1.8f)
        }
        val lShX = f.chestPos.x - f.facing * 0.10f
        val rShX = f.chestPos.x + f.facing * 0.10f
        seedNode(NodeIdx.PELVIS, f.pelvisPos.x, f.pelvisPos.y, 0.18f * dir, if (z == HitZone.LEGS) 0.7f else 0.2f)
        seedNode(NodeIdx.CHEST, f.chestPos.x, f.chestPos.y, chestVx, 0.55f)
        seedNode(NodeIdx.HEAD, f.headPos.x, f.headPos.y, headVx, if (z == HitZone.HEAD) 1.05f else 0.7f)
        seedNode(NodeIdx.L_SHOULDER, lShX, f.chestPos.y + 0.02f, chestVx * 0.75f, 0.45f)
        seedNode(NodeIdx.R_SHOULDER, rShX, f.chestPos.y + 0.02f, chestVx * 0.85f, 0.45f)
        seedNode(NodeIdx.L_ELBOW, f.offElbowPos.x, f.offElbowPos.y, 0.30f * dir, 0.30f)
        seedNode(NodeIdx.L_HAND, f.offHandPos.x, f.offHandPos.y, 0.15f * dir, 0.50f)
        seedNode(NodeIdx.R_ELBOW, f.frontElbowPos.x, f.frontElbowPos.y, 0.45f * dir, 0.35f)
        seedNode(NodeIdx.R_HAND, f.handX, f.handY, 0.65f * dir, 0.55f)
        seedNode(NodeIdx.L_KNEE, f.backKneePos.x, f.backKneePos.y, footVx * 0.5f, 0.15f)
        seedNode(NodeIdx.L_FOOT, f.backFootPos.x, max(0.06f, f.backFootPos.y), footVx, footVy)
        seedNode(NodeIdx.R_KNEE, f.frontKneePos.x, f.frontKneePos.y, footVx * 0.6f, 0.18f)
        seedNode(NodeIdx.R_FOOT, f.frontFootPos.x, max(0.06f, f.frontFootPos.y), footVx * 1.0f, footVy * 1.05f)

        // Pre-relax bones BEFORE setting prevX/prevY so frame #1 never snaps bones into a 12 m/s launch!
        val nodes = f.ragdollNodes
        repeat(8) {
            for (stick in f.ragdollSticks) {
                val a = nodes[stick.a]
                val b = nodes[stick.b]
                val dx = b.x - a.x
                val dy = b.y - a.y
                val dist = max(0.0001f, sqrt(dx * dx + dy * dy))
                val diff = (stick.length - dist) / dist * 0.5f
                a.x -= dx * diff
                a.y -= dy * diff
                b.x += dx * diff
                b.y += dy * diff
            }
            for (n in nodes) {
                if (n.y < n.radius) n.y = n.radius
            }
        }
        for (idx in nodes.indices) {
            val n = nodes[idx]
            n.prevX = n.x - initVx[idx] * FIXED_DT
            n.prevY = n.y - initVy[idx] * FIXED_DT
        }
        f.standUpAnchorX = nodes[NodeIdx.PELVIS].x.coerceIn(-ARENA_HALF_WIDTH + 0.55f, ARENA_HALF_WIDTH - 0.55f)

        dropWeapon(f)
        spawnDustBurst(f.x, 0.08f, 12)
    }

    private fun dropWeapon(f: Fighter) {
        if (f.hasDroppedWeapon) return
        f.hasDroppedWeapon = true
        val cx = (f.pommelX + f.tipX) * 0.5f
        val cy = (f.pommelY + f.tipY) * 0.5f
        droppedWeapons.add(
            DroppedWeapon(
                x = cx,
                y = cy,
                vx = -f.facing * (1.2f + rng.nextFloat() * 1.4f),
                vy = 2.2f + rng.nextFloat() * 1.2f,
                angle = f.bladeAngle,
                angVel = -f.facing * (4f + rng.nextFloat() * 5f),
                weapon = f.weapon,
                isPlayer = f.isPlayer,
            ),
        )
    }

    private fun stepRagdoll(f: Fighter, dt: Float) {
        val dtSq = dt * dt
        val weight = f.armorLoadout.weightMultiplier
        val dampCheat = if (!isDemoMode) cheats.mods.ragdollDampMult else 1f
        val isStandingUp = (f.isPlayer || isMultiplayerHost || isLocalPvpMode) && !f.isDead && f.standUpProgress > 0.01f
        val baseDamp = if (isStandingUp) 0.86f else if (f.isDead) 0.968f else 0.976f
        val damp = ((baseDamp - (weight - 0.9f) * 0.010f) * dampCheat).coerceIn(0.80f, 0.990f)
        val preMaxVx = if (isStandingUp) 0.016f else 0.052f
        val preMaxVy = if (isStandingUp) 0.026f else 0.052f
        val nodes = f.ragdollNodes
        val effGravity = GRAVITY * (if (!isDemoMode) cheats.mods.gravityMult else 1f)

        // Subtle decaying agonal death-throes tremor on fresh corpses
        if (f.isDead && f.deathTwitchTimer > 0f) {
            f.deathTwitchTimer -= dt
            val spasmPower = (f.deathTwitchTimer / 1.65f) * 0.0014f
            if (rng.nextFloat() < dt * 14f) {
                val limb = nodes[if (rng.nextBoolean()) NodeIdx.R_HAND else if (rng.nextBoolean()) NodeIdx.L_HAND else NodeIdx.R_FOOT]
                limb.prevX += (rng.nextFloat() - 0.5f) * spasmPower * 2.0f
                limb.prevY -= rng.nextFloat() * spasmPower * 1.8f
            }
            if (!f.isDecapitated && rng.nextFloat() < dt * 6f) {
                nodes[NodeIdx.HEAD].prevY -= spasmPower * 1.1f
            }
        }

        // Faint breathing heave when knocked down alive
        if (!f.isDead && !f.isDecapitated && f.standUpProgress <= 0.05f) {
            val breath = sin(f.fallTimer * 3.4f) * 0.0004f
            nodes[NodeIdx.CHEST].y += breath
        }

        val minWallX = -ARENA_HALF_WIDTH + 0.25f
        val maxWallX = ARENA_HALF_WIDTH - 0.25f

        for (i in nodes.indices) {
            val n = nodes[i]
            val vx = ((n.x - n.prevX) * damp).coerceIn(-preMaxVx, preMaxVx)
            val vy = ((n.y - n.prevY) * damp).coerceIn(-preMaxVy, preMaxVy)
            n.prevX = n.x
            n.prevY = n.y
            n.x += vx
            n.y += vy + effGravity * dtSq

            // Mud floor collision with armor-weighted bounce, smear trails & metallic clanks
            if (n.y < n.radius) {
                val rawVy = n.y - n.prevY
                val impactSpeed = abs(rawVy) / max(0.001f, dt)
                n.y = n.radius
                val gVx = n.x - n.prevX
                val friction = when {
                    isStandingUp -> 0.18f
                    weight > 1.15f -> 0.42f
                    else -> 0.50f
                }
                n.prevX = n.x - gVx * friction
                val bounceCoeff = if (weight > 1.15f) -0.14f else -0.10f
                val bounce = if (!isStandingUp && impactSpeed > 1.9f) {
                    (rawVy * bounceCoeff).coerceIn(0f, 0.015f)
                } else {
                    0f
                }
                n.prevY = n.y - bounce
                if (impactSpeed > 2.6f) {
                    spawnDustBurst(n.x, 0.04f, 3)
                    if (weight > 1.15f && (i == NodeIdx.CHEST || i == NodeIdx.HEAD) && impactSpeed > 3.8f) {
                        soundQueue.add(CombatSound.PlateRicochet)
                    }
                    if ((f.woundCount > 0 || f.isDecapitated) && (i == NodeIdx.HEAD || i == NodeIdx.CHEST)) {
                        addBloodDecal(
                            x = n.x,
                            radius = 0.22f + rng.nextFloat() * 0.16f,
                            kind = if (abs(gVx) > 0.015f) BloodDecalKind.SMEAR else BloodDecalKind.POOL,
                            dirX = if (gVx >= 0f) 1f else -1f,
                        )
                    }
                }
            }
            // Fence clamp also shifts prevX so hitting a wall stops cleanly instead of slingshotting back!
            if (n.x < minWallX) {
                val oldVx = n.x - n.prevX
                n.x = minWallX
                n.prevX = n.x + (oldVx * -0.15f).coerceIn(-0.008f, 0.008f)
            } else if (n.x > maxWallX) {
                val oldVx = n.x - n.prevX
                n.x = maxWallX
                n.prevX = n.x + (oldVx * -0.15f).coerceIn(-0.008f, 0.008f)
            }
        }

        // Physical stand-up lift anchored to the LOCKED fall position (zero ratcheting slide!)
        if (isStandingUp) {
            val p = f.standUpProgress
            val pelvis = nodes[NodeIdx.PELVIS]
            val chest = nodes[NodeIdx.CHEST]
            val head = nodes[NodeIdx.HEAD]
            val lFoot = nodes[NodeIdx.L_FOOT]
            val rFoot = nodes[NodeIdx.R_FOOT]
            val lHand = nodes[NodeIdx.L_HAND]
            val rHand = nodes[NodeIdx.R_HAND]
            val lKnee = nodes[NodeIdx.L_KNEE]
            val rKnee = nodes[NodeIdx.R_KNEE]
            val anchorX = f.standUpAnchorX.coerceIn(-ARENA_HALF_WIDTH + 0.55f, ARENA_HALF_WIDTH - 0.55f)

            fun moveNodeToward(
                n: RagdollNode,
                tx: Float,
                ty: Float,
                alpha: Float,
                velKeepX: Float = 0.12f,
                velKeepY: Float = 0.28f,
            ) {
                val dx = ((tx - n.x) * alpha).coerceIn(-0.035f, 0.035f)
                val dy = ((ty - n.y) * alpha).coerceIn(-0.035f, 0.035f)
                val vx = (n.x - n.prevX) * velKeepX
                val vy = (n.y - n.prevY) * velKeepY
                n.x += dx
                n.y += dy
                n.prevX = n.x - vx
                n.prevY = n.y - vy
            }

            val targetPelvisY = 0.08f + p * 0.80f
            val targetChestY = 0.12f + p * 1.18f
            val targetHeadY = 0.18f + p * 1.42f
            val pull = (0.12f + p * 0.14f)
            moveNodeToward(pelvis, anchorX, targetPelvisY, pull)
            moveNodeToward(chest, anchorX + f.facing * 0.05f * p, targetChestY, pull)
            moveNodeToward(head, anchorX + f.facing * 0.08f * p, targetHeadY, pull)
            if (p < 0.65f) {
                moveNodeToward(lHand, anchorX - f.facing * 0.22f, 0.07f, 0.16f)
                moveNodeToward(rHand, anchorX + f.facing * 0.26f, 0.07f, 0.16f)
            }
            moveNodeToward(lKnee, anchorX - f.facing * 0.12f, 0.18f + p * 0.28f, pull * 0.70f)
            moveNodeToward(rKnee, anchorX + f.facing * 0.14f, 0.18f + p * 0.28f, pull * 0.70f)
            moveNodeToward(lFoot, anchorX - f.facing * 0.22f, lFoot.radius, pull * 0.75f, velKeepX = 0.06f, velKeepY = 0.15f)
            moveNodeToward(rFoot, anchorX + f.facing * 0.22f, rFoot.radius, pull * 0.75f, velKeepX = 0.06f, velKeepY = 0.15f)
        }

        // Weighted inverse masses: heavy armored core, lighter whipping extremities
        fun invMass(idx: Int): Float = when (idx) {
            NodeIdx.PELVIS, NodeIdx.CHEST -> 0.36f
            NodeIdx.L_SHOULDER, NodeIdx.R_SHOULDER -> 0.58f
            NodeIdx.HEAD -> 0.68f
            NodeIdx.L_HAND, NodeIdx.R_HAND, NodeIdx.L_FOOT, NodeIdx.R_FOOT -> 1.18f
            else -> 0.85f
        }

        fun enforceMinDist(iA: Int, iB: Int, minLen: Float, stiffness: Float) {
            val a = nodes[iA]
            val b = nodes[iB]
            val dx = b.x - a.x
            val dy = b.y - a.y
            val dist = max(0.0001f, sqrt(dx * dx + dy * dy))
            if (dist < minLen) {
                val wA = invMass(iA)
                val wB = invMass(iB)
                val wSum = wA + wB
                val diff = (minLen - dist) / dist * stiffness
                a.x -= dx * diff * (wA / wSum)
                a.y -= dy * diff * (wA / wSum)
                b.x += dx * diff * (wB / wSum)
                b.y += dy * diff * (wB / wSum)
            }
        }

        // Anatomical angle clamp prevents knees/elbows/neck from snapping backwards like rubber
        fun enforceJointBend(parentIdx: Int, jointIdx: Int, childIdx: Int, maxBendRad: Float, stiffness: Float) {
            val p = nodes[parentIdx]
            val j = nodes[jointIdx]
            val c = nodes[childIdx]
            val a1 = atan2(j.y - p.y, j.x - p.x)
            val a2 = atan2(c.y - j.y, c.x - j.x)
            val delta = normalizeAngle(a2 - a1)
            if (abs(delta) > maxBendRad) {
                val clamped = a1 + (if (delta > 0f) maxBendRad else -maxBendRad)
                val len = max(0.05f, sqrt((c.x - j.x) * (c.x - j.x) + (c.y - j.y) * (c.y - j.y)))
                val tx = j.x + cos(clamped) * len
                val ty = j.y + sin(clamped) * len
                c.x += (tx - c.x) * stiffness
                c.y += (ty - c.y) * stiffness
            }
        }

        // Relaxation iterations + softened structural braces (prevents floor/bend fighting oscillations)
        val relaxIters = if (performanceEnhancer || detailsQuality <= QualityLevel.LOW) 8 else 12
        repeat(relaxIters) {
            for (stick in f.ragdollSticks) {
                val a = nodes[stick.a]
                val b = nodes[stick.b]
                val dx = b.x - a.x
                val dy = b.y - a.y
                val dist = max(0.0001f, sqrt(dx * dx + dy * dy))
                val wA = invMass(stick.a)
                val wB = invMass(stick.b)
                val wSum = wA + wB
                val diff = (stick.length - dist) / dist
                a.x -= dx * diff * (wA / wSum)
                a.y -= dy * diff * (wA / wSum)
                b.x += dx * diff * (wB / wSum)
                b.y += dy * diff * (wB / wSum)
            }
            enforceMinDist(NodeIdx.PELVIS, NodeIdx.HEAD, 0.56f, 0.30f)
            enforceMinDist(NodeIdx.L_KNEE, NodeIdx.R_KNEE, 0.16f, 0.14f)
            enforceMinDist(NodeIdx.PELVIS, NodeIdx.L_FOOT, 0.42f, 0.14f)
            enforceMinDist(NodeIdx.PELVIS, NodeIdx.R_FOOT, 0.42f, 0.14f)
            enforceMinDist(NodeIdx.L_SHOULDER, NodeIdx.R_SHOULDER, 0.18f, 0.22f)

            enforceJointBend(NodeIdx.PELVIS, NodeIdx.CHEST, NodeIdx.HEAD, 0.85f, 0.18f)
            enforceJointBend(NodeIdx.L_SHOULDER, NodeIdx.L_ELBOW, NodeIdx.L_HAND, 2.25f, 0.16f)
            enforceJointBend(NodeIdx.R_SHOULDER, NodeIdx.R_ELBOW, NodeIdx.R_HAND, 2.25f, 0.16f)
            enforceJointBend(NodeIdx.PELVIS, NodeIdx.L_KNEE, NodeIdx.L_FOOT, 2.05f, 0.16f)
            enforceJointBend(NodeIdx.PELVIS, NodeIdx.R_KNEE, NodeIdx.R_FOOT, 2.05f, 0.16f)

            for (n in nodes) {
                if (n.y < n.radius) n.y = n.radius
                if (n.x < minWallX) n.x = minWallX
                if (n.x > maxWallX) n.x = maxWallX
            }
        }

        // Global post-constraint velocity clamp for ALL ragdolls (dead, knocked down, or standing up!)
        val maxVelX = if (isStandingUp) 0.015f else 0.052f
        val maxVelY = if (isStandingUp) 0.025f else 0.052f
        for (n in nodes) {
            val vx = (n.x - n.prevX).coerceIn(-maxVelX, maxVelX)
            val vy = (n.y - n.prevY).coerceIn(-maxVelY, maxVelY)
            n.prevX = n.x - vx
            n.prevY = n.y - vy
        }
    }

    private fun updateDroppedWeapons(dt: Float) {
        for (dw in droppedWeapons) {
            dw.vy += GRAVITY * dt
            dw.x += dw.vx * dt
            dw.y += dw.vy * dt
            dw.angle += dw.angVel * dt
            if (dw.y < 0.05f) {
                dw.y = 0.05f
                if (abs(dw.vy) > 1.2f) {
                    dw.vy = -dw.vy * 0.28f
                    spawnDustBurst(dw.x, 0.03f, 4)
                    soundQueue.add(CombatSound.SteelClashLow)
                } else {
                    dw.vy = 0f
                }
                dw.vx *= 0.80f
                dw.angVel *= 0.72f
                // Settle flat onto the mud
                val targetAngle = if (cos(dw.angle) >= 0f) 0f else PI.toFloat()
                dw.angle += normalizeAngle(targetAngle - dw.angle) * min(1f, dt * 8f)
            }
        }
    }

    private fun updateSeveredParts(dt: Float) {
        for (sp in severedParts) {
            sp.vy += GRAVITY * dt
            sp.x += sp.vx * dt
            sp.y += sp.vy * dt
            sp.angle += sp.angVel * dt
            val radius = 0.125f
            if (sp.y < radius) {
                sp.y = radius
                if (abs(sp.vy) > 1.0f) {
                    sp.vy = -sp.vy * 0.38f
                    sp.bounceCount++
                    spawnDustBurst(sp.x, 0.03f, 4)
                    val isFleshy = sp.kind == SeveredPartKind.HEAD_WITH_HELM ||
                        sp.kind == SeveredPartKind.ARM_WEAPON ||
                        sp.kind == SeveredPartKind.ARM_OFFHAND
                    if (isFleshy) {
                        spawnBloodSpray(sp.x, 0.08f, if (sp.vx >= 0f) 1f else -1f, 8, severe = false)
                        addBloodDecal(sp.x, 0.18f + rng.nextFloat() * 0.12f, BloodDecalKind.SPLATTER, if (sp.vx >= 0f) 1f else -1f)
                    } else if (sp.kind == SeveredPartKind.SHIELD) {
                        soundQueue.add(CombatSound.SteelClashLow)
                    } else {
                        soundQueue.add(CombatSound.PlateRicochet)
                    }
                } else {
                    sp.vy = 0f
                }
                sp.vx *= 0.84f
                sp.angVel *= 0.82f
            }
            if (sp.x < -ARENA_HALF_WIDTH + 0.18f) {
                sp.x = -ARENA_HALF_WIDTH + 0.18f
                sp.vx = abs(sp.vx) * 0.45f
            } else if (sp.x > ARENA_HALF_WIDTH - 0.18f) {
                sp.x = ARENA_HALF_WIDTH - 0.18f
                sp.vx = -abs(sp.vx) * 0.45f
            }
            val bleedsInAir = sp.kind == SeveredPartKind.HEAD_WITH_HELM ||
                sp.kind == SeveredPartKind.ARM_WEAPON ||
                sp.kind == SeveredPartKind.ARM_OFFHAND
            if (bleedsInAir && goreQuality != QualityLevel.NONE && goreQuality != QualityLevel.LOW &&
                (abs(sp.vx) > 0.3f || abs(sp.vy) > 0.5f)
            ) {
                sp.bloodTrailTimer -= dt * goreCountMult()
                if (sp.bloodTrailTimer <= 0f) {
                    sp.bloodTrailTimer = 0.04f
                    spawnParticle(
                        x = sp.x,
                        y = sp.y,
                        vx = -sp.vx * 0.15f + (rng.nextFloat() - 0.5f) * 0.6f,
                        vy = 0.2f + rng.nextFloat() * 0.5f,
                        life = 0.38f,
                        size = 0.024f + rng.nextFloat() * 0.020f,
                        kind = ParticleKind.BLOOD,
                        colorHex = 0xFF9C120E,
                    )
                }
            }
        }
    }

    private fun checkBoutOutcome() {
        // Co-op dragon boss: fallen/dead fighters respawn instead of ending the bout!
        if (dragon.isTruceActive) {
            if (player.hp <= 0f && !player.isFallen) {
                triggerKnockdown(player, -dragon.facing * 2.8f, isLethal = true)
            }
            if (enemy.hp <= 0f && !enemy.isFallen) {
                triggerKnockdown(enemy, -dragon.facing * 2.8f, isLethal = true)
            }
            if (player.isFallen && (player.isDead || player.hp <= 0.08f) && player.respawnTimer <= 0f) {
                player.respawnTimer = 2.4f
                addCallout("RESPAWNING...", player.x, 1.4f, 0xFF3AD17AL, isCritical = false)
            }
            if (enemy.isFallen && (enemy.isDead || enemy.hp <= 0.08f) && enemy.respawnTimer <= 0f) {
                enemy.respawnTimer = 2.6f
                addCallout("ALLY RESPAWNING", enemy.x, 1.4f, 0xFFE5C57BL, isCritical = false)
            }
            return
        }

        if (isMultiplayerHost) {
            if (enemy.isFallen && (enemy.isDead || enemy.hp <= 0.08f || (!enemy.isDead && enemy.standUpProgress <= 0.01f && enemy.fallTimer > 9.5f))) {
                outcome = BoutOutcome.VICTORY
                multiplayerOutcomeCode = "HOST_WIN"
                statusBanner = "${player.displayName.uppercase()} WINS"
                statusBannerTimer = 99f
                soundQueue.add(CombatSound.CrowdCheer)
            } else if (player.isFallen && (player.isDead || player.hp <= 0.05f || (!player.isDead && player.standUpProgress <= 0.01f && player.fallTimer > 9.5f))) {
                outcome = BoutOutcome.DEFEAT
                multiplayerOutcomeCode = "GUEST_WIN"
                statusBanner = "${enemy.displayName.uppercase()} WINS"
                statusBannerTimer = 99f
                soundQueue.add(CombatSound.CrowdCheer)
            } else if (enemy.hp <= 0.0f) {
                triggerKnockdown(enemy, player.facing * 2.5f, isLethal = true)
            } else if (player.hp <= 0.0f) {
                triggerKnockdown(player, enemy.facing * 2.5f, isLethal = true)
            }
            return
        }

        if (isLocalPvpMode) {
            if (enemy.isFallen && (enemy.isDead || enemy.hp <= 0.08f || (!enemy.isDead && enemy.standUpProgress <= 0.01f && enemy.fallTimer > 9.5f))) {
                outcome = BoutOutcome.VICTORY
                statusBanner = "${player.displayName.uppercase()} WINS"
                statusBannerTimer = 99f
                soundQueue.add(CombatSound.CrowdCheer)
            } else if (player.isFallen && (player.isDead || player.hp <= 0.05f || (!player.isDead && player.standUpProgress <= 0.01f && player.fallTimer > 9.5f))) {
                outcome = BoutOutcome.DEFEAT
                statusBanner = "${enemy.displayName.uppercase()} WINS"
                statusBannerTimer = 99f
                soundQueue.add(CombatSound.CrowdCheer)
            } else if (enemy.hp <= 0.0f) {
                triggerKnockdown(enemy, player.facing * 2.5f, isLethal = true)
            } else if (player.hp <= 0.0f) {
                triggerKnockdown(player, enemy.facing * 2.5f, isLethal = true)
            }
            return
        }

        if (allowCheats() && cheats.mods.autoRevive && (player.isDead || player.hp <= 0.03f || (player.isFallen && player.isDecapitated))) {
            respawnFighterForDragon(player)
            addCallout("PHOENIX REVIVE!", player.x, 2.0f, 0xFFE5C57BL, isCritical = true)
            return
        }

        if (enemy.isFallen && (enemy.isDead || enemy.hp <= 0.08f || enemy.fallTimer > 2.2f)) {
            outcome = BoutOutcome.VICTORY
            statusBanner = "VICTORY"
            statusBannerTimer = 99f
            soundQueue.add(CombatSound.CrowdCheer)
        } else if (player.isFallen && (player.isDead || player.hp <= 0.05f || (isDemoMode && player.fallTimer > 2.2f))) {
            outcome = BoutOutcome.DEFEAT
            statusBanner = "FALLEN"
            statusBannerTimer = 99f
            if (isDemoMode) soundQueue.add(CombatSound.CrowdCheer)
        } else if (enemy.hp <= 0.0f) {
            triggerKnockdown(enemy, player.facing * 2.5f, isLethal = true)
        } else if (player.hp <= 0.0f) {
            triggerKnockdown(player, enemy.facing * 2.5f, isLethal = true)
        } else if (player.isFallen && !player.isDead && !isDemoMode && player.standUpProgress <= 0.01f && player.fallTimer > 9.5f) {
            // Only lose non-lethal knockdown if player gives up completely without standing
            outcome = BoutOutcome.DEFEAT
            statusBanner = "FALLEN"
            statusBannerTimer = 99f
        } else if (enemy.isFallen && !enemy.isDead && enemy.fallTimer > 2.6f) {
            recoverFromKnockdown(enemy)
        }
    }

    private fun recoverFromKnockdown(f: Fighter) {
        f.isFallen = false
        f.standUpProgress = 0f
        f.lastStandUpTapAge = 99f
        // If weapon arm was severed, fighter stays disarmed on recovery (Bloody Bastards authenticity!)
        if (!f.weaponArmSevered) {
            f.hasDroppedWeapon = false
            droppedWeapons.removeAll { it.isPlayer == f.isPlayer }
        }
        f.balance = 0.72f
        f.stunTimer = 0.25f
        f.x = f.standUpAnchorX.coerceIn(-ARENA_HALF_WIDTH + 0.5f, ARENA_HALF_WIDTH - 0.5f)
        f.handX = f.x + f.facing * 0.30f
        f.handY = 1.15f
        addCallout(if (f.isPlayer) "BACK ON FEET!" else "RECOVERED", f.x, 1.85f, 0xFFE5C57B, false)
    }

    private fun respawnFighterForDragon(f: Fighter) {
        val safeX = (-dragon.perchSide * (if (f.isPlayer) 2.5f else 1.35f))
            .coerceIn(-ARENA_HALF_WIDTH + 0.7f, ARENA_HALF_WIDTH - 0.7f)
        f.x = safeX
        f.vx = 0f
        f.airY = 0f
        f.dragonMountActive = false
        f.facing = if (dragon.x >= safeX) 1f else -1f
        f.isFallen = false
        f.isDead = false
        f.isDecapitated = false
        f.weaponArmSevered = false
        f.offHandArmSevered = false
        f.helmPoppedOff = false
        f.hasDroppedWeapon = false
        f.hasDroppedShield = false
        droppedWeapons.removeAll { it.isPlayer == f.isPlayer }
        f.hp = 1f
        f.stamina = 1f
        f.balance = 1f
        f.bleedRate = 0f
        f.arterialSpurtTimer = 0f
        f.armStumpSpurtTimer = 0f
        f.offArmStumpSpurtTimer = 0f
        f.stunTimer = 0f
        f.fallTimer = 0f
        f.respawnTimer = 0f
        f.standUpProgress = 0f
        f.lastStandUpTapAge = 99f
        f.spawnInvulnTimer = 1.4f
        f.zoneHp.fill(1f)
        f.wounds.clear()
        f.trail.clear()
        f.handX = f.x + f.facing * 0.30f
        f.handY = 1.15f
        f.bladeAngle = if (f.facing > 0f) 0.85f else (PI.toFloat() - 0.85f)
        spawnShockRing(safeX, 1.0f, if (f.isPlayer) 0xFF3AD17A else 0xFFE5C57B)
        soundQueue.add(CombatSound.CrowdCheer)
        addCallout(
            if (f.isPlayer) "RESPAWNED!" else "ALLY RISEN!",
            safeX,
            1.95f,
            if (f.isPlayer) 0xFF3AD17AL else 0xFFE5C57BL,
            isCritical = true,
        )
    }

    private fun updateCape(f: Fighter, dt: Float) {
        if (f.isFallen) {
            f.capePoints[0].set(f.ragdollNodes[NodeIdx.CHEST].x - f.facing * 0.05f, max(0.06f, f.ragdollNodes[NodeIdx.CHEST].y + 0.02f))
        } else {
            f.capePoints[0].set(f.chestPos.x - f.facing * 0.06f, f.chestPos.y + 0.02f)
        }
        val segLen = 0.19f
        for (i in 1 until f.capePoints.size) {
            val prev = f.capePoints[i - 1]
            val cur = f.capePoints[i]
            cur.x += (-f.vx * 0.25f - f.facing * (if (f.isFallen) 0.12f else 0.45f)) * dt
            cur.y -= (if (f.isFallen) 3.4f else 2.4f) * dt
            val dx = cur.x - prev.x
            val dy = cur.y - prev.y
            val d = max(0.001f, sqrt(dx * dx + dy * dy))
            cur.x = prev.x + dx / d * segLen
            cur.y = max(0.04f, prev.y + dy / d * segLen)
        }
    }

    private fun updateCamera(dt: Float) {
        val midX = (player.x + enemy.x) * 0.5f
        val sep = abs(player.x - enemy.x)
        // Wide tactical panoramic framing so fighters, full weapon swings, and coded perspective fences breathe
        val zoomMult = if (!isDemoMode) cheats.mods.cameraZoomMult.coerceIn(0.6f, 2.2f) else 1f
        var desiredSpanX = ((sep * 1.85f + 5.2f) * zoomMult).coerceIn(5.0f, 18.0f)
        var desiredY = if (player.isFallen || enemy.isFallen) 0.78f else 0.96f
        if (dragon.isActive) {
            val dyingBlend = if (dragon.phase == DragonPhase.DYING) {
                (1f - dragon.deathTimer / 3.0f).coerceIn(0f, 1f)
            } else 1f
            desiredSpanX = max(desiredSpanX, (8.4f + 4.4f * dyingBlend) * zoomMult).coerceIn(5.0f, 20.0f)
            desiredY = max(desiredY, 1.05f + 0.88f * dyingBlend)
        }
        camX += (midX - camX) * min(1f, dt * 6.5f)
        camY += (desiredY - camY) * min(1f, dt * 4.5f)
        camSpanX += (desiredSpanX - camSpanX) * min(1f, dt * 4.0f)
    }

    private fun removeParticleAt(idx: Int) {
        val dead = particles[idx]
        if (isGoreParticle(dead.kind)) {
            if (activeGoreCount > 0) activeGoreCount--
        } else {
            if (activeFxCount > 0) activeFxCount--
        }
        val last = particles.size - 1
        if (idx != last) {
            particles[idx] = particles[last]
        }
        particles.removeAt(last)
        if (deadParticlePool.size < 80) {
            deadParticlePool.add(dead)
        }
    }

    private fun updateParticlesAndEffects(dt: Float) {
        if (bloodPoolPendingDirty) {
            bloodPoolDirtyTimer -= dt
            if (bloodPoolDirtyTimer <= 0f) {
                bloodDecalsResetGen = nextDecalResetGen.getAndIncrement()
                bloodPoolPendingDirty = false
                bloodPoolDirtyTimer = 0.16f
            }
        }
        val effGravity = GRAVITY * (if (!isDemoMode) cheats.mods.gravityMult else 1f)
        var i = 0
        while (i < particles.size) {
            val p = particles[i]
            p.life -= dt
            if (p.life <= 0f) {
                removeParticleAt(i)
                continue
            }
            var removed = false
            if (p.kind != ParticleKind.SHOCK_RING) {
                val gravMult = when (p.kind) {
                    ParticleKind.DUST -> -0.12f
                    ParticleKind.BLOOD_MIST -> -0.04f
                    ParticleKind.FLAME -> -0.22f
                    ParticleKind.EMBER -> -0.18f
                    ParticleKind.SPARK -> 0.55f
                    else -> 0.88f
                }
                p.vy += effGravity * gravMult * dt
                if (p.kind == ParticleKind.BLOOD_MIST || p.kind == ParticleKind.FLAME) {
                    val damp = 1f - min(1f, dt * 3.8f)
                    p.vx *= damp
                    p.vy *= damp
                }
                p.x += p.vx * dt
                p.y += p.vy * dt
                if (p.y < 0.01f) {
                    when (p.kind) {
                        ParticleKind.BLOOD, ParticleKind.ARTERIAL_DROP -> {
                            // Keep decal counts light and skip extra landing decals in enhancer mode
                            if (!performanceEnhancer && rng.nextFloat() < 0.25f) {
                                addBloodDecal(
                                    x = p.x,
                                    radius = (0.09f + p.size * 4.0f).coerceIn(0.08f, 0.30f),
                                    kind = if (abs(p.vx) > 2.2f) BloodDecalKind.STREAK else BloodDecalKind.SPLATTER,
                                    dirX = if (p.vx >= 0f) 1f else -1f,
                                )
                            }
                            removeParticleAt(i)
                            removed = true
                        }
                        ParticleKind.FLESH_CHUNK -> {
                            p.y = 0.01f
                            p.vy = -p.vy * 0.24f
                            p.vx *= 0.52f
                            if (!performanceEnhancer && abs(p.vx) > 0.65f) {
                                addBloodDecal(p.x, (0.09f + p.size * 2.6f).coerceIn(0.07f, 0.18f), BloodDecalKind.SMEAR, if (p.vx >= 0f) 1f else -1f)
                            }
                        }
                        ParticleKind.BONE_SHARD -> {
                            p.y = 0.01f
                            p.vy = -p.vy * 0.38f
                            p.vx *= 0.64f
                        }
                        ParticleKind.SPARK -> {
                            p.y = 0.01f
                            p.vy = -p.vy * 0.3f
                            p.vx *= 0.7f
                        }
                        ParticleKind.TOMATO_SPLAT -> {
                            p.y = 0.012f
                            p.vy = 0f
                            p.vx *= 0.35f
                        }
                        else -> Unit
                    }
                }
            }
            if (!removed) i++
        }

        // Slide & fade camera-lens blood droplets (swap-remove)
        var sIdx = 0
        while (sIdx < screenBloodDrops.size) {
            val d = screenBloodDrops[sIdx]
            d.yFrac += d.slideSpeed * dt
            d.alpha -= dt * 0.16f
            if (d.alpha <= 0.02f || d.yFrac > 1.15f) {
                val last = screenBloodDrops.size - 1
                if (sIdx != last) screenBloodDrops[sIdx] = screenBloodDrops[last]
                screenBloodDrops.removeAt(last)
            } else {
                sIdx++
            }
        }

        var cIdx = 0
        while (cIdx < callouts.size) {
            val c = callouts[cIdx]
            c.life -= dt
            c.y += c.vy * dt
            if (c.life <= 0f) {
                val last = callouts.size - 1
                if (cIdx != last) callouts[cIdx] = callouts[last]
                callouts.removeAt(last)
            } else {
                cIdx++
            }
        }
    }

    private fun spawnSparkBurst(x: Float, y: Float, count: Int) {
        if (effectsQuality == QualityLevel.NONE) return
        val scaled = (count * effectsCountMult()).toInt().coerceAtLeast(1)
        repeat(scaled) {
            val a = rng.nextFloat() * PI.toFloat() * 2f
            val spd = 1.8f + rng.nextFloat() * 5.8f
            spawnParticle(
                x = x,
                y = y,
                vx = cos(a) * spd,
                vy = sin(a) * spd + 1.2f,
                life = 0.16f + rng.nextFloat() * 0.24f,
                size = 0.022f + rng.nextFloat() * 0.02f,
                kind = ParticleKind.SPARK,
                colorHex = if (rng.nextBoolean()) 0xFFFFE59E else 0xFFFF9838,
            )
        }
    }

    private fun spawnBloodSpray(x: Float, y: Float, dir: Float, count: Int, severe: Boolean = false) {
        if (goreQuality == QualityLevel.NONE) return
        val mult = goreCountMult()
        val maxBurst = if (performanceEnhancer) 4 else if (goreQuality == QualityLevel.LOW) 5 else 14
        val scaled = (count * mult).toInt().coerceIn(if (performanceEnhancer || goreQuality == QualityLevel.LOW) 2 else 3, maxBurst)
        val lifeBase = if (performanceEnhancer) 0.28f else 0.40f
        val lifeSpan = if (performanceEnhancer) 0.22f else 0.38f
        repeat(scaled) {
            val spread = (rng.nextFloat() - 0.5f) * (if (severe) 1.75f else 1.45f)
            val spd = (if (severe) 2.2f else 1.4f) + rng.nextFloat() * 6.0f
            val isBright = rng.nextFloat() < 0.45f
            spawnParticle(
                x = x,
                y = y,
                vx = dir * cos(spread) * spd,
                vy = sin(spread) * spd + 1.0f + rng.nextFloat() * (if (severe) 3.0f else 2.3f),
                life = lifeBase + rng.nextFloat() * lifeSpan,
                size = 0.028f + rng.nextFloat() * (if (severe) 0.040f else 0.032f),
                kind = if (severe && rng.nextFloat() < 0.25f) ParticleKind.ARTERIAL_DROP else ParticleKind.BLOOD,
                colorHex = activeBloodColor(bright = isBright),
            )
        }
        // Translucent crimson aerosol mist on brutal slashes/crushes (Medium+, skipped in Performance Enhancer)
        if (!performanceEnhancer && goreQuality >= QualityLevel.MEDIUM) {
            spawnBloodMist(x, y, dir, if (severe) 2 else 1)
        }
        // Light floor decal footprint
        addBloodDecal(x + dir * (0.14f + rng.nextFloat() * 0.45f), if (severe) 0.26f + rng.nextFloat() * 0.20f else 0.19f + rng.nextFloat() * 0.14f, BloodDecalKind.POOL, dir)
        if (!performanceEnhancer && severe && goreQuality >= QualityLevel.HIGH) {
            addBloodDecal(x + dir * (0.42f + rng.nextFloat() * 0.65f), 0.15f + rng.nextFloat() * 0.14f, BloodDecalKind.STREAK, dir)
        }
    }

    private fun spawnBloodMist(x: Float, y: Float, dir: Float, count: Int) {
        if (performanceEnhancer || goreQuality < QualityLevel.MEDIUM) return
        val maxMist = when (goreQuality) {
            QualityLevel.MEDIUM -> 1
            QualityLevel.HIGH -> 1
            QualityLevel.ULTRA_HIGH -> 2
            else -> 0
        }
        val scaled = (count * goreCountMult()).toInt().coerceIn(1, maxMist)
        repeat(scaled) {
            spawnParticle(
                x = x + (rng.nextFloat() - 0.5f) * 0.12f,
                y = y + (rng.nextFloat() - 0.5f) * 0.12f,
                vx = dir * (0.4f + rng.nextFloat() * 1.4f),
                vy = 0.2f + (rng.nextFloat() - 0.5f) * 1.0f,
                life = 0.24f + rng.nextFloat() * 0.16f,
                size = 0.06f + rng.nextFloat() * 0.045f,
                kind = ParticleKind.BLOOD_MIST,
                colorHex = if (rng.nextBoolean()) 0xFFAC1610 else 0xFF6B0B08,
            )
        }
    }

    private fun spawnFleshChunks(x: Float, y: Float, dir: Float, count: Int) {
        if (performanceEnhancer || goreQuality < QualityLevel.MEDIUM) return
        val scaled = (count * goreCountMult()).toInt().coerceIn(1, if (goreQuality == QualityLevel.ULTRA_HIGH) 5 else 3)
        repeat(scaled) {
            val spd = 1.8f + rng.nextFloat() * 4.5f
            val spread = (rng.nextFloat() - 0.5f) * 1.35f
            spawnParticle(
                x = x,
                y = y,
                vx = dir * cos(spread) * spd,
                vy = 1.5f + rng.nextFloat() * 3.0f,
                life = 0.95f + rng.nextFloat() * 0.55f,
                size = 0.038f + rng.nextFloat() * 0.030f,
                kind = ParticleKind.FLESH_CHUNK,
                colorHex = if (rng.nextBoolean()) 0xFF6E0E0A else 0xFF470806,
            )
        }
    }

    private fun spawnBoneShards(x: Float, y: Float, dir: Float, count: Int) {
        if (performanceEnhancer || goreQuality < QualityLevel.MEDIUM) return
        val scaled = (count * goreCountMult()).toInt().coerceIn(1, if (goreQuality == QualityLevel.ULTRA_HIGH) 4 else 2)
        repeat(scaled) {
            val spd = 2.0f + rng.nextFloat() * 4.6f
            val spread = (rng.nextFloat() - 0.5f) * 1.55f
            spawnParticle(
                x = x,
                y = y,
                vx = dir * cos(spread) * spd,
                vy = 1.8f + rng.nextFloat() * 3.2f,
                life = 1.35f + rng.nextFloat() * 0.8f,
                size = 0.030f + rng.nextFloat() * 0.022f,
                kind = ParticleKind.BONE_SHARD,
                colorHex = if (rng.nextBoolean()) 0xFFEBE2CA else 0xFFCDBFA2,
            )
        }
    }

    private fun spawnScreenBlood(count: Int) {
        val maxCap = maxScreenBloodCap()
        if (maxCap <= 0) return
        val scaled = (count * goreCountMult()).toInt().coerceIn(1, maxCap)
        repeat(scaled) {
            if (screenBloodDrops.size >= maxCap) screenBloodDrops.removeAt(0)
            val leftEdge = rng.nextBoolean()
            val xFrac = if (leftEdge) 0.03f + rng.nextFloat() * 0.22f else 0.75f + rng.nextFloat() * 0.22f
            screenBloodDrops.add(
                ScreenBloodDrop(
                    xFrac = xFrac,
                    yFrac = 0.08f + rng.nextFloat() * 0.42f,
                    radius = 12f + rng.nextFloat() * 20f,
                    alpha = 0.78f + rng.nextFloat() * 0.20f,
                    slideSpeed = 0.015f + rng.nextFloat() * 0.035f,
                    seed = rng.nextInt(10000),
                ),
            )
        }
    }

    private fun spawnDustBurst(x: Float, y: Float, count: Int) {
        if (performanceEnhancer || effectsQuality < QualityLevel.MEDIUM) return
        val scaled = (count * effectsCountMult()).toInt().coerceIn(1, 3)
        repeat(scaled) {
            spawnParticle(
                x = x + (rng.nextFloat() - 0.5f) * 0.16f,
                y = y + rng.nextFloat() * 0.08f,
                vx = (rng.nextFloat() - 0.5f) * 1.4f,
                vy = 0.35f + rng.nextFloat() * 1.0f,
                life = 0.20f + rng.nextFloat() * 0.16f,
                size = 0.048f + rng.nextFloat() * 0.038f,
                kind = ParticleKind.DUST,
                colorHex = 0xFF6B5A45,
            )
        }
    }

    private fun spawnWoodBurst(x: Float, y: Float, count: Int) {
        if (effectsQuality == QualityLevel.NONE) return
        val scaled = (count * effectsCountMult()).toInt().coerceIn(1, if (performanceEnhancer) 2 else 6)
        repeat(scaled) {
            spawnParticle(
                x = x,
                y = y,
                vx = (rng.nextFloat() - 0.5f) * 3.0f,
                vy = 1.0f + rng.nextFloat() * 2.5f,
                life = 0.32f + rng.nextFloat() * 0.24f,
                size = 0.04f + rng.nextFloat() * 0.03f,
                kind = ParticleKind.WOOD,
                colorHex = 0xFF5D432C,
            )
        }
    }

    private fun spawnShockRing(x: Float, y: Float, colorHex: Long) {
        if (performanceEnhancer || effectsQuality < QualityLevel.MEDIUM) return
        spawnParticle(x, y, 0f, 0f, 0.20f, 0.06f, ParticleKind.SHOCK_RING, colorHex)
    }

    private fun spawnTomatoSplat(x: Float, y: Float, impactVx: Float) {
        val count = if (performanceEnhancer || effectsQuality <= QualityLevel.LOW) 5 else 10
        val dir = if (impactVx >= 0f) 1f else -1f
        repeat(count) { idx ->
            val ang = (rng.nextFloat() - 0.5f) * PI.toFloat() * 1.4f
            val spd = 1.2f + rng.nextFloat() * 3.4f
            val isSeed = idx % 4 == 0
            spawnParticle(
                x = x,
                y = y,
                vx = cos(ang) * spd * dir * 0.65f + (rng.nextFloat() - 0.5f) * 1.6f,
                vy = 0.9f + abs(sin(ang)) * spd * 0.85f,
                life = 0.42f + rng.nextFloat() * 0.34f,
                size = if (isSeed) 0.016f else (0.026f + rng.nextFloat() * 0.022f),
                kind = ParticleKind.TOMATO_SPLAT,
                colorHex = when {
                    isSeed -> 0xFFF2C94C
                    rng.nextBoolean() -> 0xFFD92B1E
                    else -> 0xFFE5532A
                },
            )
        }
    }

    private fun updateCrowdThrows(dt: Float) {
        if (outcome == BoutOutcome.NONE) return
        val loser = when (outcome) {
            BoutOutcome.VICTORY -> enemy
            BoutOutcome.DEFEAT, BoutOutcome.YIELD -> player
            BoutOutcome.NONE -> return
        }
        if (crowdThrowTargetIsPlayer == null) {
            crowdThrowTargetIsPlayer = loser.isPlayer
            crowdThrowTimer = 0.06f
            crowdThrowCount = 0
        }

        val maxThrows = if (performanceEnhancer || effectsQuality <= QualityLevel.LOW) 10
        else if (effectsQuality == QualityLevel.MEDIUM) 16
        else 22

        if (crowdThrowCount < maxThrows) {
            crowdThrowTimer -= dt
            if (crowdThrowTimer <= 0f) {
                val burst = if (crowdThrowCount < 3) 2 else 1
                repeat(burst) {
                    if (crowdThrowCount >= maxThrows || thrownProjectiles.size >= 26) return@repeat
                    crowdThrowCount++
                    val targetNode = if (loser.isFallen) {
                        val pool = if (loser.isDecapitated) intArrayOf(NodeIdx.CHEST, NodeIdx.PELVIS)
                        else intArrayOf(NodeIdx.CHEST, NodeIdx.HEAD, NodeIdx.PELVIS)
                        loser.ragdollNodes[pool[rng.nextInt(pool.size)]]
                    } else null
                    val tx = ((targetNode?.x ?: loser.chestPos.x) + (rng.nextFloat() - 0.5f) * 0.24f)
                        .coerceIn(-ARENA_HALF_WIDTH + 0.4f, ARENA_HALF_WIDTH - 0.4f)
                    val ty = max(0.14f, (targetNode?.y ?: loser.chestPos.y) + (rng.nextFloat() - 0.35f) * 0.16f)

                    val fromLeft = rng.nextBoolean()
                    val sx = (tx + (if (fromLeft) -(2.4f + rng.nextFloat() * 2.1f) else (2.4f + rng.nextFloat() * 2.1f)))
                        .coerceIn(-ARENA_HALF_WIDTH - 1.1f, ARENA_HALF_WIDTH + 1.1f)
                    val sy = 1.65f + rng.nextFloat() * 0.95f
                    val flightT = 0.42f + rng.nextFloat() * 0.24f
                    val effGravity = GRAVITY * (if (!isDemoMode) cheats.mods.gravityMult else 1f)
                    val vx = (tx - sx) / flightT
                    val vy = (ty - sy - 0.5f * effGravity * flightT * flightT) / flightT
                    val kind = if (rng.nextFloat() < 0.58f) ThrownItemKind.TOMATO else ThrownItemKind.ROCK
                    thrownProjectiles.add(
                        ThrownProjectile(
                            x = sx,
                            y = sy,
                            vx = vx,
                            vy = vy,
                            angle = rng.nextFloat() * PI.toFloat() * 2f,
                            angVel = (if (fromLeft) -1f else 1f) * (7f + rng.nextFloat() * 9f),
                            size = if (kind == ThrownItemKind.TOMATO) 0.056f + rng.nextFloat() * 0.016f else 0.050f + rng.nextFloat() * 0.020f,
                            kind = kind,
                            seed = rng.nextInt(10000),
                        ),
                    )
                }
                crowdThrowTimer = if (performanceEnhancer || effectsQuality <= QualityLevel.LOW) {
                    0.34f + rng.nextFloat() * 0.24f
                } else {
                    0.18f + rng.nextFloat() * 0.22f
                }
            }
        }

        val effGravity = GRAVITY * (if (!isDemoMode) cheats.mods.gravityMult else 1f)
        var i = 0
        while (i < thrownProjectiles.size) {
            val p = thrownProjectiles[i]
            p.life -= dt
            if (p.life <= 0f) {
                val last = thrownProjectiles.size - 1
                if (i != last) thrownProjectiles[i] = thrownProjectiles[last]
                thrownProjectiles.removeAt(last)
                continue
            }
            if (!p.settled) {
                p.vy += effGravity * dt
                p.x += p.vx * dt
                p.y += p.vy * dt
                p.angle += p.angVel * dt

                if (!p.hasHitTarget) {
                    val hx: Float
                    val hy: Float
                    val hitNode = if (loser.isFallen) loser.ragdollNodes[NodeIdx.CHEST] else null
                    val headNode = if (loser.isFallen && !loser.isDecapitated) loser.ragdollNodes[NodeIdx.HEAD] else null
                    val hitChest = hitNode != null && sqrt((p.x - hitNode.x) * (p.x - hitNode.x) + (p.y - hitNode.y) * (p.y - hitNode.y)) < 0.26f
                    val hitHead = headNode != null && sqrt((p.x - headNode.x) * (p.x - headNode.x) + (p.y - headNode.y) * (p.y - headNode.y)) < 0.22f
                    val hitStanding = !loser.isFallen && (
                        sqrt((p.x - loser.chestPos.x) * (p.x - loser.chestPos.x) + (p.y - loser.chestPos.y) * (p.y - loser.chestPos.y)) < 0.28f ||
                            sqrt((p.x - loser.headPos.x) * (p.x - loser.headPos.x) + (p.y - loser.headPos.y) * (p.y - loser.headPos.y)) < 0.22f
                        )
                    if (hitChest || hitHead || hitStanding) {
                        p.hasHitTarget = true
                        val impactedNode = if (hitHead) headNode else hitNode
                        hx = impactedNode?.x ?: loser.chestPos.x
                        hy = max(0.08f, impactedNode?.y ?: loser.chestPos.y)
                        if (p.kind == ThrownItemKind.TOMATO) {
                            p.squashed = true
                            p.vx *= 0.22f
                            p.vy = -0.25f
                            p.angVel = 0f
                            spawnTomatoSplat(p.x, p.y, p.vx)
                            impactedNode?.let { n ->
                                n.prevX = n.x - (p.vx * 0.002f).coerceIn(-0.006f, 0.006f)
                                n.prevY = n.y - 0.004f
                            }
                            soundQueue.add(CombatSound.FleshCut)
                        } else {
                            // Rock bounces cleanly off armor/body and visibly jolts the fallen loser
                            val dir = if (p.vx >= 0f) 1f else -1f
                            p.vx = -p.vx * 0.32f + (rng.nextFloat() - 0.5f) * 1.4f
                            p.vy = max(1.05f, abs(p.vy) * 0.36f)
                            p.angVel = -p.angVel * 0.65f
                            impactedNode?.let { n ->
                                n.prevX = n.x - dir * 0.011f
                                n.prevY = n.y - 0.013f
                            }
                            if (loser.armorFor(HitZone.TORSO) > 0.35f) {
                                spawnSparkBurst(hx, hy, 5)
                                soundQueue.add(CombatSound.PlateRicochet)
                            } else {
                                spawnDustBurst(hx, hy, 4)
                                soundQueue.add(CombatSound.KickThud)
                            }
                        }
                    }
                }

                val floorLimit = if (p.kind == ThrownItemKind.TOMATO && !p.squashed) p.size * 0.5f else p.size * 0.55f
                if (p.y <= floorLimit) {
                    p.y = floorLimit
                    if (p.kind == ThrownItemKind.TOMATO) {
                        if (!p.squashed) {
                            spawnTomatoSplat(p.x, 0.04f, p.vx)
                            if (!p.hasHitTarget) soundQueue.add(CombatSound.FleshCut)
                        }
                        p.squashed = true
                        p.settled = true
                        p.vx = 0f
                        p.vy = 0f
                        p.angVel = 0f
                    } else {
                        if (abs(p.vy) > 0.85f) {
                            p.vy = -p.vy * 0.34f
                            p.vx *= 0.62f
                            p.angVel *= 0.65f
                            spawnDustBurst(p.x, 0.02f, 2)
                        } else {
                            p.vy = 0f
                            p.vx = 0f
                            p.angVel = 0f
                            p.settled = true
                        }
                    }
                }
            }
            i++
        }
    }

    private fun spawnParticle(
        x: Float,
        y: Float,
        vx: Float,
        vy: Float,
        life: Float,
        size: Float,
        kind: ParticleKind,
        colorHex: Long,
    ) {
        val isGore = isGoreParticle(kind)
        val catCap = if (isGore) maxGoreParticlesCap() else maxFxParticlesCap()
        if (catCap <= 0) return
        val catCount = if (isGore) activeGoreCount else activeFxCount
        if (catCount >= catCap) {
            // Overwrite an existing particle from the same category so caps stay strictly independent
            val n = particles.size
            if (n > 0) {
                val start = particleOverwriteIdx % n
                for (step in 0 until n) {
                    val idx = (start + step) % n
                    val existing = particles[idx]
                    if (isGoreParticle(existing.kind) == isGore) {
                        particleOverwriteIdx = (idx + 1) % n
                        existing.x = x
                        existing.y = y
                        existing.vx = vx
                        existing.vy = vy
                        existing.life = life
                        existing.maxLife = life
                        existing.size = size
                        existing.kind = kind
                        existing.colorHex = colorHex
                        return
                    }
                }
            }
            return
        }
        if (deadParticlePool.isNotEmpty()) {
            val recycled = deadParticlePool.removeAt(deadParticlePool.size - 1)
            recycled.x = x
            recycled.y = y
            recycled.vx = vx
            recycled.vy = vy
            recycled.life = life
            recycled.maxLife = life
            recycled.size = size
            recycled.kind = kind
            recycled.colorHex = colorHex
            particles.add(recycled)
        } else {
            particles.add(Particle(x, y, vx, vy, life, life, size, kind, colorHex))
        }
        if (isGore) activeGoreCount++ else activeFxCount++
    }

    private fun addBloodDecal(
        x: Float,
        radius: Float,
        kind: BloodDecalKind = BloodDecalKind.POOL,
        dirX: Float = 1f,
    ) {
        val maxDecals = maxBloodDecalsCap()
        if (maxDecals <= 0) return
        val clampedX = x.coerceIn(-ARENA_HALF_WIDTH + 0.1f, ARENA_HALF_WIDTH - 0.1f)
        val depthZ = (rng.nextFloat() - 0.45f) * 0.42f
        val startRad = if (kind == BloodDecalKind.POOL) radius * 0.72f else radius

        // Merge with an existing nearby floor decal of the same kind instead of piling overlapping sprites
        if (kind == BloodDecalKind.POOL || kind == BloodDecalKind.SPLATTER) {
            for (i in bloodDecals.lastIndex downTo 0) {
                val existing = bloodDecals[i]
                if (existing.kind == kind &&
                    abs(existing.x - clampedX) < 0.22f &&
                    abs(existing.depthZ - depthZ) < 0.16f
                ) {
                    val mergedR = max(existing.radiusX, startRad * 1.08f).coerceAtMost(0.58f)
                    existing.radiusX = mergedR
                    existing.radiusY = mergedR * 0.25f
                    existing.maxRadiusX = max(existing.maxRadiusX, mergedR * 1.2f)
                    existing.alpha = (existing.alpha + 0.14f).coerceAtMost(0.96f)
                    markDecalsReset()
                    return
                }
            }
        }

        if (bloodDecals.size >= maxDecals) {
            val last = bloodDecals.size - 1
            bloodDecals[0] = bloodDecals[last]
            bloodDecals.removeAt(last)
            markDecalsReset()
        }
        bloodDecals.add(
            BloodDecal(
                x = clampedX,
                radiusX = startRad,
                radiusY = startRad * 0.25f,
                alpha = (if (kind == BloodDecalKind.POOL) 0.76f else 0.58f) + rng.nextFloat() * 0.22f,
                depthZ = depthZ,
                kind = kind,
                dirX = dirX,
                seed = rng.nextInt(10000),
                maxRadiusX = if (kind == BloodDecalKind.POOL) radius * 1.55f else radius,
            ),
        )
    }

    private fun addFenceSplatter(x: Float, worldY: Float) {
        if (performanceEnhancer || goreQuality < QualityLevel.MEDIUM) return
        val maxDecals = maxBloodDecalsCap()
        if (maxDecals <= 0) return
        if (bloodDecals.size >= maxDecals) {
            bloodDecals.removeAt(0)
            markDecalsReset()
        }
        bloodDecals.add(
            BloodDecal(
                x = x.coerceIn(-ARENA_HALF_WIDTH + 0.2f, ARENA_HALF_WIDTH - 0.2f),
                radiusX = 0.16f + rng.nextFloat() * 0.16f,
                radiusY = 0.16f + rng.nextFloat() * 0.16f,
                alpha = 0.68f + rng.nextFloat() * 0.22f,
                kind = BloodDecalKind.FENCE_SPLAT,
                seed = rng.nextInt(10000),
                fenceY = (worldY * 0.42f).coerceIn(0.20f, 0.92f),
            ),
        )
    }

    private fun growBloodPoolAt(x: Float, dt: Float) {
        if (performanceEnhancer || goreQuality == QualityLevel.NONE) return
        var nearest: BloodDecal? = null
        var bestDist = 0.55f
        for (i in 0 until bloodDecals.size) {
            val d = bloodDecals[i]
            if (d.kind != BloodDecalKind.POOL) continue
            val dist = abs(d.x - x)
            if (dist < bestDist) {
                bestDist = dist
                nearest = d
            }
        }
        if (nearest != null) {
            if (nearest.radiusX < nearest.maxRadiusX) {
                nearest.radiusX += dt * 0.20f
                nearest.radiusY = nearest.radiusX * 0.25f
                bloodPoolPendingDirty = true
            }
        } else {
            addBloodDecal(x, 0.30f, BloodDecalKind.POOL, 1f)
        }
    }

    private fun addCallout(text: String, x: Float, y: Float, colorHex: Long, isCritical: Boolean) {
        if (callouts.size >= 6) callouts.removeAt(0)
        callouts.add(
            FloatingCallout(
                text = text,
                x = x,
                y = y,
                vy = if (isCritical) 0.95f else 0.72f,
                life = if (isCritical) 0.92f else 0.65f,
                maxLife = if (isCritical) 0.92f else 0.65f,
                colorHex = colorHex,
                isCritical = isCritical,
            ),
        )
    }

    fun drainSoundQueue(): List<CombatSound> {
        if (soundQueue.isEmpty()) return emptyList()
        val copy = soundQueue.toList()
        soundQueue.clear()
        return copy
    }

    fun drainHaptic(): Float {
        val v = hapticPulseStrength
        hapticPulseStrength = 0f
        return v
    }

    private fun activeBloodColor(bright: Boolean): Long {
        if (!isDemoMode) {
            cheats.mods.bloodHueHex?.let { return it }
        }
        return if (bright) 0xFFDC1F16 else if (rng.nextBoolean()) 0xFF8C110C else 0xFF4F0907
    }

    fun healPlayerFull() {
        player.hp = 1.0f
        player.bleedRate = 0f
        player.woundCount = 0
        for (i in player.zoneHp.indices) player.zoneHp[i] = 1.0f
        addCallout("MENDED!", player.x, player.headPos.y + 0.24f, 0xFF4CAF50, false)
    }

    fun restorePlayerStamina() {
        player.stamina = 1.0f
        player.balance = 1.0f
        player.stunTimer = 0f
        addCallout("SECOND WIND!", player.x, player.headPos.y + 0.24f, 0xFFE5C57B, false)
    }

    fun standUpPlayerNow() {
        if (player.isFallen && !player.isDead) {
            player.standUpProgress = 1.0f
            recoverFromKnockdown(player)
        }
    }

    fun staggerEnemyNow() {
        if (enemy.isDead) return
        enemy.balance = 0f
        enemy.stunTimer = 1.4f
        if (!enemy.isFallen) {
            triggerKnockdown(enemy, player.facing * 2.8f, isLethal = false)
        }
    }

    fun disarmEnemyNow() {
        if (!enemy.hasDroppedWeapon) dropWeapon(enemy)
    }

    fun bleedEnemyNow() {
        if (enemy.isDead) return
        enemy.bleedRate = 0.08f
        enemy.arterialSpurtTimer = 4.0f
        enemy.woundCount += 2
        spawnBloodSpray(enemy.neckPos.x, enemy.neckPos.y, player.facing, 34, severe = true)
    }

    fun crushEnemyHelmNow() {
        if (!enemy.helmPoppedOff) triggerHelmPopOff(enemy, player.facing * 3.2f)
    }

    fun setEnemyWeaponNow(weapon: WeaponType) {
        enemy.weapon = weapon
        addCallout(weapon.displayName.uppercase(), enemy.x, enemy.headPos.y + 0.28f, 0xFFE5C57B, false)
    }

    fun setEnemyTierNow(tier: ArmorTier) {
        enemy.tier = tier
        enemy.armorLoadout = ArmorLoadout.fromTier(tier)
        addCallout("FOE: ${tier.title.uppercase()}", enemy.x, enemy.headPos.y + 0.28f, 0xFFE5C57B, false)
    }

    fun setPlayerTierNow(tier: ArmorTier) {
        player.tier = tier
        player.armorLoadout = ArmorLoadout.fromTier(tier)
        addCallout("P1: ${tier.title.uppercase()}", player.x, player.headPos.y + 0.28f, 0xFF3AD17A, false)
    }

    fun adminHealBoth() {
        if (player.isFallen && !player.isDead) recoverFromKnockdown(player)
        if (enemy.isFallen && !enemy.isDead) recoverFromKnockdown(enemy)
        player.hp = 1.0f
        player.bleedRate = 0f
        player.woundCount = 0
        player.zoneHp.fill(1.0f)
        enemy.hp = 1.0f
        enemy.bleedRate = 0f
        enemy.woundCount = 0
        enemy.zoneHp.fill(1.0f)
        addCallout("BOTH MENDED!", (player.x + enemy.x) * 0.5f, 1.95f, 0xFF4CAF50, true)
    }

    fun adminFullRecoverPlayer() {
        if (player.isFallen || player.isDead || player.isDecapitated) {
            respawnFighterForDragon(player)
        } else {
            healPlayerFull()
            restorePlayerStamina()
            adminRestorePlayerLimbs()
        }
    }

    fun adminRestorePlayerLimbs() {
        player.weaponArmSevered = false
        player.offHandArmSevered = false
        player.helmPoppedOff = false
        player.hasDroppedWeapon = false
        player.hasDroppedShield = false
        player.isDecapitated = false
        player.armStumpSpurtTimer = 0f
        player.offArmStumpSpurtTimer = 0f
        player.zoneHp.fill(1.0f)
        droppedWeapons.removeAll { it.isPlayer }
        addCallout("LIMBS RESTORED!", player.x, player.headPos.y + 0.28f, 0xFF4CAF50, true)
    }

    fun adminSlayDragonNow(): Boolean {
        val d = dragon
        if (!d.isActive || d.phase == DragonPhase.SLAIN) return false
        d.mountedByPlayer = null
        d.mountStage = 0
        player.dragonMountActive = false
        enemy.dragonMountActive = false
        d.hp = 0f
        d.phase = DragonPhase.DYING
        d.deathTimer = 0f
        d.slainDuringBout = true
        d.pendingBonusGold = 500
        statusBanner = "MYTHIC WYRM SLAIN! +500G"
        statusBannerTimer = 3.0f
        shakeIntensity = max(shakeIntensity, 0.45f)
        spawnBloodSpray(d.x, d.y, -d.facing, 34, severe = true)
        spawnFleshChunks(d.x, d.y, -d.facing, 6)
        soundQueue.add(CombatSound.DragonRoar)
        soundQueue.add(CombatSound.CrowdCheer)
        return true
    }

    fun adminHealDragonNow(): Boolean {
        val d = dragon
        if (!d.isActive || d.phase == DragonPhase.DYING || d.phase == DragonPhase.SLAIN) return false
        d.hp = d.maxHp
        d.wounds.clear()
        d.wingTornCount = 0
        addCallout("WYRM HEALED!", d.x, d.y + 1.2f, 0xFFFFD54F, true)
        return true
    }

    fun adminForceMountDragon(): Boolean {
        if (isDemoMode || isMultiplayerMode || outcome != BoutOutcome.NONE) return false
        if (!dragon.isActive) {
            if (!triggerDragonEventNow()) return false
        }
        if (dragon.phase == DragonPhase.DESCENDING || dragon.phase == DragonPhase.RECOVERING) {
            dragon.phase = DragonPhase.HOVERING
            dragon.y = 2.22f
            dragon.phaseTimer = 0f
        }
        dragon.mountCooldown = 0f
        dragon.mountedByPlayer = null
        dragon.targetIsPlayer = false
        if (player.isFallen || player.isDead) respawnFighterForDragon(player)
        player.weaponArmSevered = false
        player.hasDroppedWeapon = false
        return triggerDragonMount(forPlayer = true)
    }

    fun adminRageDragon(): Boolean {
        val d = dragon
        if (!d.isActive || !d.isTruceActive || d.mountedByPlayer != null) return false
        d.phase = DragonPhase.SWOOP_MAUL
        d.phaseTimer = 0f
        d.maulLungeStarted = false
        d.maulHitCooldownP = 0f
        d.maulHitCooldownE = 0f
        soundQueue.add(CombatSound.DragonRoar)
        addCallout("WYRM ENRAGED!", d.x, d.y + 1.3f, 0xFFFF3D00L, true)
        return true
    }

    fun adminSmiteEnemy() {
        if (enemy.isDead) return
        enemy.hp = max(0f, enemy.hp - 0.60f)
        enemy.balance = 0f
        enemy.stunTimer = 1.2f
        val dir = if (enemy.x >= player.x) 1f else -1f
        enemy.vx += dir * 5.2f
        spawnShockRing(enemy.x, enemy.chestPos.y, 0xFFFFD54F)
        spawnSparkBurst(enemy.x, enemy.chestPos.y, 18)
        soundQueue.add(CombatSound.ArmorClankHeavy)
        shakeIntensity = max(shakeIntensity, 0.34f)
        addCallout("SMITED!", enemy.x, enemy.headPos.y + 0.3f, 0xFFFFD54F, true)
        if (enemy.hp <= 0f) {
            triggerKnockdown(enemy, dir * 3.2f, isLethal = true)
        }
    }

    fun adminLaunchEnemy() {
        if (enemy.isDead) return
        val dir = if (enemy.x >= player.x) 1f else -1f
        triggerKnockdown(enemy, dir * 4.5f, isLethal = false)
        for (i in enemy.ragdollNodes.indices) {
            val n = enemy.ragdollNodes[i]
            n.prevX -= dir * 3.8f * FIXED_DT
            n.prevY -= 4.6f * FIXED_DT
        }
        spawnShockRing(enemy.x, 0.4f, 0xFF5CA8E6)
        addCallout("SKY LAUNCH!", enemy.x, 1.8f, 0xFF5CA8E6, true)
    }

    fun adminSwapPositions() {
        val px = player.x
        player.x = enemy.x
        enemy.x = px
        player.vx = 0f
        enemy.vx = 0f
        updateDerivedPose(player, 0f)
        updateDerivedPose(enemy, 0f)
        spawnShockRing(player.x, 0.8f, 0xFF3AD17A)
        spawnShockRing(enemy.x, 0.8f, 0xFFD93B32)
        addCallout("SWAPPED!", (player.x + enemy.x) * 0.5f, 1.75f, 0xFFE5C57B, true)
    }

    fun adminClearGore() {
        bloodDecals.clear()
        markDecalsReset()
        screenBloodDrops.clear()
        severedParts.clear()
        var i = 0
        while (i < particles.size) {
            if (isGoreParticle(particles[i].kind)) {
                removeParticleAt(i)
            } else {
                i++
            }
        }
        player.wounds.clear()
        player.woundCount = 0
        player.bloodCoat = 0f
        player.arterialSpurtTimer = 0f
        enemy.wounds.clear()
        enemy.woundCount = 0
        enemy.bloodCoat = 0f
        enemy.arterialSpurtTimer = 0f
        addCallout("ARENA PURGED", (player.x + enemy.x) * 0.5f, 1.7f, 0xFFE5C57B, false)
    }

    fun adminSeverEnemyArm(isWeaponArm: Boolean) {
        if (enemy.isDead) return
        triggerArmSever(enemy, isWeaponArm = isWeaponArm, launchVx = player.facing * 2.8f)
    }

    fun adminBreakEnemyPoise() {
        if (enemy.isDead) return
        enemy.guardHold = false
        enemy.stamina = 0f
        enemy.balance = 0f
        enemy.stunTimer = 1.8f
        spawnShockRing(enemy.x, enemy.chestPos.y, 0xFFE5A454)
        soundQueue.add(CombatSound.ArmorClankHeavy)
        addCallout("POISE BROKEN!", enemy.x, enemy.headPos.y + 0.25f, 0xFFE5A454, true)
    }

    fun adminFirestormBurst() {
        for (i in 0 until 44) {
            val fx = (rng.nextFloat() * 2f - 1f) * (ARENA_HALF_WIDTH - 0.6f)
            spawnParticle(
                x = fx,
                y = 0.2f + rng.nextFloat() * 0.8f,
                vx = (rng.nextFloat() - 0.5f) * 3.8f,
                vy = 1.6f + rng.nextFloat() * 3.8f,
                life = 0.55f + rng.nextFloat() * 0.4f,
                size = 0.09f + rng.nextFloat() * 0.08f,
                kind = if (i % 2 == 0) ParticleKind.FLAME else ParticleKind.EMBER,
                colorHex = if (i % 3 == 0) 0xFFFFD54F else 0xFFFF4500,
            )
        }
        spawnShockRing(0f, 0.25f, 0xFFFF5722)
        soundQueue.add(CombatSound.DragonFire)
        shakeIntensity = max(shakeIntensity, 0.35f)
        addCallout("FIRESTORM!", 0f, 1.9f, 0xFFFF6D00, true)
    }

    fun adminResetBoutState() {
        if (outcome != BoutOutcome.NONE) return
        respawnFighterForDragon(player)
        respawnFighterForDragon(enemy)
        player.x = -1.35f
        enemy.x = 1.35f
        player.facing = 1f
        enemy.facing = -1f
        dragon.reset()
        updateDerivedPose(player, 0f)
        updateDerivedPose(enemy, 0f)
        addCallout("BOUT RESET", 0f, 1.9f, 0xFFE5C57B, true)
    }

    fun adminCloneFoeGearToPlayer() {
        player.weapon = enemy.weapon
        player.tier = enemy.tier
        player.armorLoadout = enemy.armorLoadout
        addCallout("CLONED FOE GEAR!", player.x, player.headPos.y + 0.3f, 0xFF3AD17A, true)
    }

    fun adminClonePlayerGearToFoe() {
        enemy.weapon = player.weapon
        enemy.tier = player.tier
        enemy.armorLoadout = player.armorLoadout
        addCallout("MIRRORED TO FOE!", enemy.x, enemy.headPos.y + 0.3f, 0xFFFFB74D, true)
    }

    fun forceKillEnemy() {
        if (outcome != BoutOutcome.NONE) return
        if (!enemy.isDead) {
            enemy.hp = 0f
            enemy.lastHitZone = HitZone.NECK
            enemy.lastHitDirX = player.facing
            if (cheats.instantBehead || !enemy.isDecapitated) {
                triggerDecapitation(enemy, player.facing * 3.8f)
            }
            triggerKnockdown(enemy, player.facing * 3.4f, isLethal = true)
        }
        dragon.reset()
        outcome = BoutOutcome.VICTORY
        statusBanner = "VICTORY"
        statusBannerTimer = 99f
        soundQueue.add(CombatSound.CrowdCheer)
    }

    fun toLiveStateDoc(
        hostId: String,
        memberUids: List<String>,
        roundNumber: Long,
        seq: Long,
    ): DuelLiveStateDoc = DuelLiveStateDoc(
        id = "live",
        hostId = hostId,
        memberUids = memberUids,
        roundNumber = roundNumber.coerceIn(1L, 999L),
        boutTime = boutTime.toDouble().coerceIn(0.0, 3599.0),
        outcome = multiplayerOutcomeCode,
        statusBanner = statusBanner.take(40),
        landedHits = landedHits.toLong().coerceIn(0L, 10000L),
        parries = parries.toLong().coerceIn(0L, 10000L),
        gapCrits = gapCrits.toLong().coerceIn(0L, 10000L),
        p1X = player.x.toDouble().coerceIn(-9.5, 9.5),
        p1Vx = player.vx.toDouble().coerceIn(-29.0, 29.0),
        p1Hp = player.hp.toDouble().coerceIn(0.0, 1.5),
        p1Stamina = player.stamina.toDouble().coerceIn(0.0, 1.5),
        p1Balance = player.balance.toDouble().coerceIn(0.0, 1.5),
        p1Bleed = player.bleedRate.toDouble().coerceIn(0.0, 5.0),
        p1HandX = player.handX.toDouble().coerceIn(-9.5, 9.5),
        p1HandY = player.handY.toDouble().coerceIn(-1.9, 4.9),
        p1BladeAngle = player.bladeAngle.toDouble().coerceIn(-19.0, 19.0),
        p1Lean = player.leanAngle.toDouble().coerceIn(-2.9, 2.9),
        p1Grip = player.gripMode.name,
        p1Guard = player.guardHold,
        p1Fallen = player.isFallen,
        p1Dead = player.isDead,
        p1Decap = player.isDecapitated,
        p1HelmOff = player.helmPoppedOff,
        p1StandUp = player.standUpProgress.toDouble().coerceIn(0.0, 1.5),
        p2X = enemy.x.toDouble().coerceIn(-9.5, 9.5),
        p2Vx = enemy.vx.toDouble().coerceIn(-29.0, 29.0),
        p2Hp = enemy.hp.toDouble().coerceIn(0.0, 1.5),
        p2Stamina = enemy.stamina.toDouble().coerceIn(0.0, 1.5),
        p2Balance = enemy.balance.toDouble().coerceIn(0.0, 1.5),
        p2Bleed = enemy.bleedRate.toDouble().coerceIn(0.0, 5.0),
        p2HandX = enemy.handX.toDouble().coerceIn(-9.5, 9.5),
        p2HandY = enemy.handY.toDouble().coerceIn(-1.9, 4.9),
        p2BladeAngle = enemy.bladeAngle.toDouble().coerceIn(-19.0, 19.0),
        p2Lean = enemy.leanAngle.toDouble().coerceIn(-2.9, 2.9),
        p2Grip = enemy.gripMode.name,
        p2Guard = enemy.guardHold,
        p2Fallen = enemy.isFallen,
        p2Dead = enemy.isDead,
        p2Decap = enemy.isDecapitated,
        p2HelmOff = enemy.helmPoppedOff,
        p2StandUp = enemy.standUpProgress.toDouble().coerceIn(0.0, 1.5),
        seq = seq,
    )

    fun applyLiveStateDoc(doc: DuelLiveStateDoc, localIsHost: Boolean) {
        if (!isMultiplayerMode || localIsHost) return
        if (doc.roundNumber > guestLastAppliedRound) {
            guestLastAppliedRound = doc.roundNumber
            guestLastAppliedSeq = -1L
        } else if (doc.roundNumber < guestLastAppliedRound) {
            return
        }
        if (doc.seq <= guestLastAppliedSeq && doc.outcome == "NONE") return
        guestLastAppliedSeq = doc.seq

        boutTime = doc.boutTime.toFloat()
        landedHits = doc.landedHits.toInt()
        if (doc.parries > parries) {
            parries = doc.parries.toInt()
            soundQueue.add(CombatSound.SteelClashHigh)
            spawnSparkBurst((player.x + enemy.x) * 0.5f, 1.3f, 8)
            hapticPulseStrength = max(hapticPulseStrength, 0.45f)
        }
        gapCrits = doc.gapCrits.toInt()
        if (doc.statusBanner.isNotBlank()) {
            statusBanner = doc.statusBanner
            statusBannerTimer = 1.6f
        }

        val firstSnapshot = !guestHasSnapshot
        applySnapshotToFighter(
            f = player,
            dirX = enemy.facing * -1f,
            x = doc.p1X.toFloat(),
            vx = doc.p1Vx.toFloat(),
            hp = doc.p1Hp.toFloat(),
            stamina = doc.p1Stamina.toFloat(),
            balance = doc.p1Balance.toFloat(),
            bleed = doc.p1Bleed.toFloat(),
            handX = doc.p1HandX.toFloat(),
            handY = doc.p1HandY.toFloat(),
            bladeAngle = doc.p1BladeAngle.toFloat(),
            lean = doc.p1Lean.toFloat(),
            gripName = doc.p1Grip,
            guard = doc.p1Guard,
            fallen = doc.p1Fallen,
            dead = doc.p1Dead,
            decap = doc.p1Decap,
            helmOff = doc.p1HelmOff,
            standUp = doc.p1StandUp.toFloat(),
            forceSnap = firstSnapshot,
        )
        applySnapshotToFighter(
            f = enemy,
            dirX = player.facing,
            x = doc.p2X.toFloat(),
            vx = doc.p2Vx.toFloat(),
            hp = doc.p2Hp.toFloat(),
            stamina = doc.p2Stamina.toFloat(),
            balance = doc.p2Balance.toFloat(),
            bleed = doc.p2Bleed.toFloat(),
            handX = doc.p2HandX.toFloat(),
            handY = doc.p2HandY.toFloat(),
            bladeAngle = doc.p2BladeAngle.toFloat(),
            lean = doc.p2Lean.toFloat(),
            gripName = doc.p2Grip,
            guard = doc.p2Guard,
            fallen = doc.p2Fallen,
            dead = doc.p2Dead,
            decap = doc.p2Decap,
            helmOff = doc.p2HelmOff,
            standUp = doc.p2StandUp.toFloat(),
            forceSnap = firstSnapshot,
        )
        guestHasSnapshot = true

        multiplayerOutcomeCode = doc.outcome
        outcome = when (doc.outcome) {
            "HOST_WIN" -> BoutOutcome.DEFEAT
            "GUEST_WIN" -> BoutOutcome.VICTORY
            "HOST_YIELD" -> BoutOutcome.VICTORY
            "GUEST_YIELD" -> BoutOutcome.YIELD
            else -> BoutOutcome.NONE
        }
        if (outcome == BoutOutcome.VICTORY) {
            soundQueue.add(CombatSound.CrowdCheer)
        }
    }

    private fun applySnapshotToFighter(
        f: Fighter,
        dirX: Float,
        x: Float,
        vx: Float,
        hp: Float,
        stamina: Float,
        balance: Float,
        bleed: Float,
        handX: Float,
        handY: Float,
        bladeAngle: Float,
        lean: Float,
        gripName: String,
        guard: Boolean,
        fallen: Boolean,
        dead: Boolean,
        decap: Boolean,
        helmOff: Boolean,
        standUp: Float,
        forceSnap: Boolean = false,
    ) {
        val hpDrop = f.hp - hp
        if (hpDrop > 0.01f) {
            f.hitFlashTimer = 0.20f
            f.hitFlashZone = HitZone.TORSO
            spawnBloodSpray(f.chestPos.x, f.chestPos.y, dirX, 14, severe = hpDrop > 0.12f)
            soundQueue.add(CombatSound.FleshCut)
            hapticPulseStrength = max(hapticPulseStrength, 0.55f)
            shakeIntensity = max(shakeIntensity, 0.09f)
        }

        val snapImmediate = forceSnap || abs(f.x - x) > 0.65f || (fallen && !f.isFallen) || (!fallen && f.isFallen)
        if (f.isPlayer) {
            guestP1TargetX = x
            guestP1TargetVx = vx
            guestP1TargetHandX = handX
            guestP1TargetHandY = handY
            guestP1TargetBladeAngle = bladeAngle
            guestP1TargetLean = lean
        } else {
            guestP2TargetX = x
            guestP2TargetVx = vx
            guestP2TargetHandX = handX
            guestP2TargetHandY = handY
            guestP2TargetBladeAngle = bladeAngle
            guestP2TargetLean = lean
        }

        if (snapImmediate) {
            f.x = x
            f.vx = vx
            f.handX = handX
            f.handY = handY
            f.bladeAngle = bladeAngle
            f.leanAngle = lean
        } else {
            f.vx = f.vx * 0.35f + vx * 0.65f
        }
        f.hp = hp
        f.stamina = stamina
        f.balance = balance
        f.bleedRate = bleed
        f.gripMode = if (gripName == GripMode.HALF_SWORD.name) GripMode.HALF_SWORD else GripMode.STANDARD
        f.guardHold = guard
        f.standUpProgress = standUp

        if (decap && !f.isDecapitated) {
            triggerDecapitation(f, dirX * 3.2f)
        } else if (helmOff && !f.helmPoppedOff) {
            triggerHelmPopOff(f, dirX * 2.6f)
        }
        if (fallen && !f.isFallen) {
            triggerKnockdown(f, dirX * 2.4f, isLethal = dead)
        } else if (!fallen && f.isFallen) {
            recoverFromKnockdown(f)
        }
        f.isFallen = fallen
        f.isDead = dead
        if (snapImmediate) {
            updateDerivedPose(f, 0f)
        }
    }

    fun snapshotHud(
        isPaused: Boolean,
        isTournamentMode: Boolean,
        currentTierIndex: Int,
        winStreak: Int,
        goldReward: Int = 0,
        multiplayerSession: ActiveMultiplayerSession? = null,
    ): CombatHudState {
        val isMp = multiplayerSession != null || isMultiplayerMode
        val isLocal2p = !isMp && isLocalPvpMode
        val isLocalHost = multiplayerSession?.isHost ?: true
        val leftName = when {
            isMp -> if (isLocalHost) "${player.displayName.uppercase()} (YOU)" else player.displayName.uppercase()
            isLocal2p -> player.displayName.uppercase()
            else -> "YOU"
        }
        val rightName = when {
            isMp -> if (!isLocalHost) "${enemy.displayName.uppercase()} (YOU)" else enemy.displayName.uppercase()
            isLocal2p -> enemy.displayName.uppercase()
            else -> enemy.displayName
        }
        fun q(v: Float): Float = (v * 100f).toInt() * 0.01f
        return CombatHudState(
            playerHp = q(player.hp),
            playerStamina = q(player.stamina),
            playerBalance = q(player.balance),
            playerBleeding = player.bleedRate > 0.004f,
            playerFallen = player.isFallen,
            playerDead = player.isDead,
            playerStandUpProgress = q(player.standUpProgress),
            playerGrip = player.gripMode,
            playerCanHalfSword = player.weapon.canHalfSword,
            playerGuard = player.guardHold,
            playerWeaponName = player.weapon.displayName,
            playerTierTitle = player.tier.title,
            playerName = leftName,
            isLocalPvp = isLocal2p,
            isMultiplayer = isMp,
            isLocalHost = isLocalHost,
            multiplayerRound = (multiplayerSession?.roundNumber ?: 1L).toInt(),
            enemyHp = q(enemy.hp),
            enemyStamina = q(enemy.stamina),
            enemyBalance = q(enemy.balance),
            enemyBleeding = enemy.bleedRate > 0.004f,
            enemyName = rightName,
            enemyTierTitle = enemy.rankTitle,
            enemyWeaponName = enemy.weapon.displayName,
            enemyGrip = enemy.gripMode,
            enemyFallen = enemy.isFallen,
            enemyDead = enemy.isDead,
            enemyStandUpProgress = q(enemy.standUpProgress),
            enemyCanHalfSword = enemy.weapon.canHalfSword,
            enemyGuard = enemy.guardHold,
            enemyKickReady = enemy.kickCooldown <= 0f,
            boutOutcome = outcome,
            boutDurationSec = if (outcome != BoutOutcome.NONE) boutTime else if (boutTime < 6f) 0f else 6f,
            landedHits = landedHits,
            parries = parries,
            gapCrits = gapCrits,
            isPaused = isPaused,
            isTournamentMode = isTournamentMode && !isMp && !isLocal2p,
            currentTierIndex = currentTierIndex,
            enemyLevel = enemy.level,
            isBossLevel = !isMp && !isLocal2p && enemy.isBoss,
            winStreak = winStreak,
            statusBanner = statusBanner,
            kickReady = player.kickCooldown <= 0f,
            lastHitZone = lastHitZone,
            lastHitTime = lastHitTime,
            goldReward = goldReward,
            cheatsActive = allowCheats() && cheats.anyCombatActive,
            dragonActive = dragon.isActive,
            dragonHp = dragon.hpFraction,
            dragonPhase = dragon.phase,
            dragonSlainBonus = dragon.slainDuringBout,
            dragonCanMount = canFighterMountDragon(player),
            dragonTurnedAway = dragon.isTruceActive && (!dragon.targetIsPlayer || ((player.x - dragon.x) * dragon.facing < 0.25f)),
            dragonMounted = dragon.mountedByPlayer != null,
            dragonMountStage = dragon.mountStage,
            dragonMountGrip = dragon.mountGrip,
            dragonMountStabProgress = dragon.mountStabProgress,
            localRespawnTimer = player.respawnTimer,
            playerWeaponArmSevered = player.weaponArmSevered,
            playerOffArmSevered = player.offHandArmSevered,
            playerHasShield = player.weapon.hasShield && !player.hasDroppedShield && !player.offHandArmSevered,
            enemyWeaponArmSevered = enemy.weaponArmSevered,
            enemyOffArmSevered = enemy.offHandArmSevered,
            enemyHasShield = enemy.weapon.hasShield && !enemy.hasDroppedShield && !enemy.offHandArmSevered,
        )
    }

    private fun computeCoopDragonAiInput(dt: Float): FighterControlInput {
        val d = dragon
        if (enemy.isFallen || enemy.isDead) return FighterControlInput()
        val (hx, _) = d.headPos()
        val dx = hx - enemy.x
        val dist = abs(dx)
        val facingDir = if (dx >= 0f) 1f else -1f

        // During fire breath, step away from the active flame sweep zone or raise guard!
        if (d.phase == DragonPhase.BREATHING_FIRE || d.phase == DragonPhase.WINDUP_FIRE) {
            val nearFlame = abs(enemy.x - d.fireTargetX) < 1.55f
            if (nearFlame) {
                return FighterControlInput(
                    moveX = if (enemy.x < d.fireTargetX) -0.95f else 0.95f,
                    handTargetX = 0.30f,
                    handTargetY = 1.50f,
                    bladeLocalAngle = 1.25f,
                    wantsGuard = true,
                )
            }
        }

        val desiredRange = 1.35f
        val move = when {
            dist > desiredRange + 0.45f -> facingDir * 0.95f
            dist < 0.70f -> -facingDir * 0.65f
            else -> 0f
        }
        val swingPhase = boutTime * 5.8f
        val isStriking = d.y < 3.65f && dist < 2.85f && sin(swingPhase) > -0.15f
        val handY = if (isStriking) 1.72f + sin(swingPhase) * 0.34f else 1.38f
        val handX = if (isStriking) 0.56f else 0.36f
        val angle = if (isStriking) 1.08f + cos(swingPhase) * 0.52f else 0.90f
        return FighterControlInput(
            moveX = move,
            handTargetX = handX,
            handTargetY = handY,
            bladeLocalAngle = angle,
            wantsGuard = !isStriking && d.phase == DragonPhase.WINDUP_FIRE,
            isDraggingBlade = isStriking,
            thrustBoost = if (isStriking && sin(swingPhase) > 0.65f) 0.75f else 0f,
        )
    }

    private fun stepDragonEvent(dt: Float) {
        val d = dragon
        d.phaseTimer += dt
        d.tailPhase += dt * (if (d.phase == DragonPhase.DYING) 1.8f else 4.9f)
        if (d.hitFlashTimer > 0f) d.hitFlashTimer -= dt
        if (d.playerHitCooldown > 0f) d.playerHitCooldown -= dt
        if (d.enemyHitCooldown > 0f) d.enemyHitCooldown -= dt
        if (d.fireDamageCooldownP > 0f) d.fireDamageCooldownP -= dt
        if (d.fireDamageCooldownE > 0f) d.fireDamageCooldownE -= dt
        if (d.maulHitCooldownP > 0f) d.maulHitCooldownP -= dt
        if (d.maulHitCooldownE > 0f) d.maulHitCooldownE -= dt
        if (d.jawBloodyTimer > 0f) d.jawBloodyTimer -= dt
        if (d.fireSoundCooldown > 0f) d.fireSoundCooldown -= dt
        if (d.mountCooldown > 0f) d.mountCooldown -= dt

        // Step active leap-on-wyrm finisher sequence
        if (d.mountedByPlayer != null) {
            stepDragonMount(dt)
            return
        }

        // Ambient arterial blood dripping from wounded wyrm onto the arena mud
        if (goreQuality != QualityLevel.NONE && (d.wounds.isNotEmpty() || d.hpFraction < 0.88f) && d.phase != DragonPhase.SLAIN) {
            d.bleedDripTimer -= dt
            if (d.bleedDripTimer <= 0f) {
                val severity = (1f - d.hpFraction).coerceIn(0.15f, 1f)
                d.bleedDripTimer = (0.16f - severity * 0.09f).coerceAtLeast(0.055f)
                val (cx, cy) = d.bodyCenter()
                val dropX = cx + (rng.nextFloat() - 0.5f) * 2.2f
                val dropY = cy - 0.25f + rng.nextFloat() * 0.65f
                spawnParticle(
                    x = dropX,
                    y = dropY,
                    vx = (rng.nextFloat() - 0.5f) * 0.9f,
                    vy = -0.35f + rng.nextFloat() * 0.45f,
                    life = 0.62f,
                    size = 0.036f + rng.nextFloat() * 0.026f,
                    kind = if (rng.nextFloat() < 0.35f) ParticleKind.ARTERIAL_DROP else ParticleKind.BLOOD,
                    colorHex = activeBloodColor(bright = rng.nextBoolean()),
                )
            }
        }

        // Ambient ember glow flakes drifting off the colossal dragon
        if (rng.nextFloat() < dt * 20f && d.phase != DragonPhase.DYING) {
            spawnParticle(
                x = d.x + (rng.nextFloat() - 0.5f) * 4.2f,
                y = d.y + (rng.nextFloat() - 0.5f) * 2.0f,
                vx = (rng.nextFloat() - 0.5f) * 1.3f,
                vy = 0.7f + rng.nextFloat() * 1.5f,
                life = 0.60f + rng.nextFloat() * 0.45f,
                size = 0.032f + rng.nextFloat() * 0.028f,
                kind = ParticleKind.EMBER,
                colorHex = if (rng.nextBoolean()) 0xFFFFB02E else 0xFFFF4B1F,
            )
        }

        val edgeLimit = ARENA_HALF_WIDTH - 0.55f

        when (d.phase) {
            DragonPhase.DESCENDING -> {
                d.wingPhase += dt * 8.4f
                val targetX = d.perchSide * 4.05f
                val targetY = 2.35f
                d.x += (targetX - d.x) * min(1f, dt * 2.8f)
                d.y += (targetY - d.y) * min(1f, dt * 2.6f)
                d.facing = -d.perchSide
                d.jawOpen = 0.62f + 0.30f * sin(d.phaseTimer * 7f)
                if (abs(d.y - targetY) < 0.16f || d.phaseTimer > 2.2f) {
                    d.y = targetY
                    d.phase = DragonPhase.HOVERING
                    d.phaseTimer = 0f
                    d.jawOpen = 0.35f
                    shakeIntensity = max(shakeIntensity, 0.42f)
                    spawnShockRing(d.x - d.perchSide * 1.4f, 0.16f, 0xFFFF5722)
                    spawnDustBurst(d.x - d.perchSide * 1.2f, 0.12f, 12)
                    // Violent wing-slam downdraft bruises and hurls both knights backward!
                    if (!player.isFallen && !player.isDead) {
                        val pushP = if (player.x >= d.x) 1f else -1f
                        player.vx += pushP * 4.4f
                        player.stamina = max(0f, player.stamina - 0.24f)
                        if (!(allowCheats() && cheats.mods.godMode)) {
                            player.hp = max(0.05f, player.hp - 0.08f)
                            player.hitFlashTimer = 0.14f
                        }
                    }
                    if (!enemy.isFallen && !enemy.isDead) {
                        val pushE = if (enemy.x >= d.x) 1f else -1f
                        enemy.vx += pushE * 4.4f
                        enemy.stamina = max(0f, enemy.stamina - 0.24f)
                        enemy.hp = max(0.05f, enemy.hp - 0.08f)
                        enemy.hitFlashTimer = 0.14f
                    }
                    addCallout("WYRM SLAM!", d.x - d.perchSide * 1.4f, 1.45f, 0xFFFF6D00L, isCritical = true)
                }
            }
            DragonPhase.HOVERING -> {
                d.wingPhase += dt * 7.8f
                val targetF = if (d.targetIsPlayer && !player.isFallen && !player.isDead) player else if (!enemy.isFallen && !enemy.isDead) enemy else player
                val hoverX = d.perchSide * (2.95f + sin(boutTime * 1.6f) * 0.40f)
                d.x += (hoverX - d.x) * min(1f, dt * 3.0f)
                d.facing = if (targetF.x >= d.x) 1f else -1f
                d.y += (2.22f - d.y) * min(1f, dt * 2.8f)
                d.jawOpen = 0.28f + 0.22f * abs(sin(boutTime * 7f))
                if (d.phaseTimer > 0.88f) {
                    d.phaseTimer = 0f
                    d.attackCycleCount++
                    val bothAlive = !player.isFallen && !player.isDead && !enemy.isFallen && !enemy.isDead
                    d.targetIsPlayer = if (bothAlive) (d.attackCycleCount % 2 == 0) else !player.isFallen
                    val focus = if (d.targetIsPlayer) player else enemy
                    if (d.targetIsPlayer) {
                        d.perchSide = if (player.x >= 0f) -1f else 1f
                        d.facing = -d.perchSide
                    } else {
                        d.perchSide = if (enemy.x >= 0f) -1f else 1f
                        d.facing = if (enemy.x >= d.x) 1f else -1f
                    }

                    // Alternate fierce claw-bite swoop mauls with sweeping cataclysmic fire!
                    val doSwoopMaul = d.attackCycleCount % 2 == 1
                    if (doSwoopMaul) {
                        d.phase = DragonPhase.SWOOP_MAUL
                        d.maulLungeStarted = false
                        d.maulHitCooldownP = 0f
                        d.maulHitCooldownE = 0f
                        soundQueue.add(CombatSound.DragonRoar)
                        addCallout(
                            if (!d.targetIsPlayer) "BACK EXPOSED!" else "WYRM LUNGE!",
                            d.x - d.perchSide * 1.1f,
                            d.y + 1.45f,
                            if (!d.targetIsPlayer) 0xFFFFE57FL else 0xFFFF3D00L,
                            isCritical = true,
                        )
                    } else {
                        d.phase = DragonPhase.WINDUP_FIRE
                        val nearStart = (focus.x - d.facing * 1.55f).coerceIn(-edgeLimit, edgeLimit)
                        val farEnd = (focus.x + d.facing * 1.95f).coerceIn(-edgeLimit, edgeLimit)
                        d.fireStartX = nearStart
                        d.fireEndX = farEnd
                        d.fireTargetX = nearStart
                        val (hx, hy) = d.headPos()
                        d.fireAngle = atan2(0.28f - hy, d.fireTargetX - hx)
                        soundQueue.add(CombatSound.DragonRoar)
                        addCallout(
                            if (!d.targetIsPlayer) "BACK EXPOSED!" else "CATACLYSM!",
                            d.x - d.perchSide * 1.2f,
                            d.y + 1.45f,
                            if (!d.targetIsPlayer) 0xFFFFE57FL else 0xFFFF6D00L,
                            isCritical = true,
                        )
                    }
                }
            }
            DragonPhase.SWOOP_MAUL -> {
                d.wingPhase += dt * 11.2f
                val focus = if (d.targetIsPlayer && !player.isFallen && !player.isDead) player else if (!enemy.isFallen && !enemy.isDead) enemy else player
                if (d.phaseTimer < 0.36f) {
                    // Snarling crouch telegraph before lunging forward
                    val crouchX = (focus.x - d.facing * 2.55f).coerceIn(-edgeLimit, edgeLimit)
                    d.x += (crouchX - d.x) * min(1f, dt * 4.5f)
                    d.y += (1.82f - d.y) * min(1f, dt * 5.2f)
                    d.facing = if (focus.x >= d.x) 1f else -1f
                    d.jawOpen = 1.0f
                    d.swayTiltDeg = -8f
                } else if (d.phaseTimer < 0.92f) {
                    // Brutal low swoop: jaws snap shut and razor foreclaws rake across the knight!
                    if (!d.maulLungeStarted) {
                        d.maulLungeStarted = true
                        soundQueue.add(CombatSound.Whoosh)
                        soundQueue.add(CombatSound.DragonRoar)
                        shakeIntensity = max(shakeIntensity, 0.22f)
                    }
                    val lungeTargetX = (focus.x - d.facing * 1.05f).coerceIn(-edgeLimit, edgeLimit)
                    d.x += (lungeTargetX - d.x) * min(1f, dt * 9.5f)
                    d.y += (1.42f - d.y) * min(1f, dt * 8.0f)
                    d.jawOpen = (0.95f - ((d.phaseTimer - 0.36f) * 3.8f)).coerceIn(0.08f, 0.95f)
                    d.swayTiltDeg = 13f
                    checkDragonMaulHit(player, isPlayer = true)
                    checkDragonMaulHit(enemy, isPlayer = false)
                } else {
                    d.swayTiltDeg *= max(0f, 1f - dt * 10f)
                    if (d.phaseTimer >= 1.15f) {
                        d.swayTiltDeg = 0f
                        d.phase = DragonPhase.RECOVERING
                        d.phaseTimer = 0f
                    }
                }
            }
            DragonPhase.WINDUP_FIRE -> {
                d.wingPhase += dt * 9.4f
                val focus = if (d.targetIsPlayer && !player.isFallen && !player.isDead) player else if (!enemy.isFallen && !enemy.isDead) enemy else player
                val perchX = d.perchSide * (if (d.targetIsPlayer) 4.10f else 3.20f)
                d.x += (perchX - d.x) * min(1f, dt * 4.4f)
                d.y += (2.48f - d.y) * min(1f, dt * 3.2f)
                d.facing = if (focus.x >= d.x) 1f else -1f
                d.jawOpen = min(1f, d.jawOpen + dt * 3.4f)
                val (hx, hy) = d.headPos()
                d.fireTargetX = focus.x.coerceIn(-edgeLimit, edgeLimit)
                d.fireAngle = atan2(0.22f - hy, d.fireTargetX - hx)
                if (rng.nextFloat() < dt * 32f) {
                    spawnParticle(
                        x = hx + (rng.nextFloat() - 0.5f) * 0.55f,
                        y = hy + (rng.nextFloat() - 0.5f) * 0.40f,
                        vx = d.facing * (0.6f + rng.nextFloat() * 1.3f),
                        vy = 0.5f + rng.nextFloat() * 0.9f,
                        life = 0.30f + rng.nextFloat() * 0.22f,
                        size = 0.065f + rng.nextFloat() * 0.045f,
                        kind = ParticleKind.FLAME,
                        colorHex = if (rng.nextBoolean()) 0xFFFFE57F else 0xFFFF6D00,
                    )
                }
                if (d.phaseTimer > 0.68f) {
                    d.phase = DragonPhase.BREATHING_FIRE
                    d.phaseTimer = 0f
                    d.fireSoundCooldown = 0f
                    d.fireStartX = (focus.x - d.facing * 1.35f).coerceIn(-edgeLimit, edgeLimit)
                    d.fireEndX = (focus.x + d.facing * 2.05f).coerceIn(-edgeLimit, edgeLimit)
                    d.fireTargetX = d.fireStartX
                    shakeIntensity = max(shakeIntensity, 0.28f)
                }
            }
            DragonPhase.BREATHING_FIRE -> {
                d.wingPhase += dt * 8.4f
                d.jawOpen = 1.0f
                val focus = if (d.targetIsPlayer && !player.isFallen && !player.isDead) player else if (!enemy.isFallen && !enemy.isDead) enemy else player
                d.facing = if (focus.x >= d.x) 1f else -1f
                if (d.fireSoundCooldown <= 0f) {
                    soundQueue.add(CombatSound.DragonFire)
                    d.fireSoundCooldown = 0.52f
                }
                // Sweep directly across the arena floor onto the targeted fighter (NEVER shooting out of the arena!)
                val sweepFrac = (d.phaseTimer / 2.10f).coerceIn(0f, 1f)
                val baseSweepX = d.fireStartX + (d.fireEndX - d.fireStartX) * sweepFrac
                val liveTargetX = focus.x.coerceIn(-edgeLimit, edgeLimit)
                d.fireTargetX = (baseSweepX * 0.52f + liveTargetX * 0.48f).coerceIn(-edgeLimit, edgeLimit)

                val (hx, hy) = d.headPos()
                val desiredAimAngle = atan2(0.16f - hy, d.fireTargetX - hx)
                d.fireAngle += normalizeAngle(desiredAimAngle - d.fireAngle) * min(1f, dt * 9.5f)
                val dirX = cos(d.fireAngle)
                val dirY = sin(d.fireAngle)
                val maxLen = if (dirY < -0.06f) (-hy / dirY).coerceIn(1.0f, d.fireLength) else d.fireLength
                val ex = (hx + dirX * maxLen).coerceIn(-ARENA_HALF_WIDTH + 0.15f, ARENA_HALF_WIDTH - 0.15f)
                val ey = max(0.05f, hy + dirY * maxLen)

                if (rng.nextFloat() < dt * 52f) {
                    val t = 0.20f + rng.nextFloat() * 0.80f
                    spawnParticle(
                        x = hx + (ex - hx) * t + (rng.nextFloat() - 0.5f) * 0.62f,
                        y = hy + (ey - hy) * t + (rng.nextFloat() - 0.5f) * 0.42f,
                        vx = dirX * (1.7f + rng.nextFloat() * 2.0f),
                        vy = 0.55f + rng.nextFloat() * 1.3f,
                        life = 0.30f + rng.nextFloat() * 0.30f,
                        size = 0.115f + rng.nextFloat() * 0.085f,
                        kind = ParticleKind.FLAME,
                        colorHex = if (rng.nextBoolean()) 0xFFFF8F00 else 0xFFD82B14,
                    )
                }
                checkDragonFireHit(player, isPlayer = true, hx, hy, ex, ey)
                checkDragonFireHit(enemy, isPlayer = false, hx, hy, ex, ey)

                if (d.phaseTimer > 2.25f) {
                    d.phase = DragonPhase.RECOVERING
                    d.phaseTimer = 0f
                }
            }
            DragonPhase.RECOVERING -> {
                d.wingPhase += dt * 7.0f
                // Swoop low and closer so melee knights get a real punish window on the dragon's skull & belly!
                val recoverX = d.perchSide * 3.00f
                d.x += (recoverX - d.x) * min(1f, dt * 3.2f)
                d.y += (1.92f - d.y) * min(1f, dt * 3.8f)
                d.jawOpen = max(0.16f, d.jawOpen - dt * 1.8f)
                if (d.phaseTimer > 1.38f) {
                    d.phase = DragonPhase.HOVERING
                    d.phaseTimer = 0f
                }
            }
            DragonPhase.DYING -> {
                d.deathTimer += dt
                d.wingPhase += dt * 3.2f
                val prevY = d.y
                d.y = max(1.05f, d.y - dt * 0.85f)
                if (prevY > 1.08f && d.y <= 1.08f) {
                    shakeIntensity = max(shakeIntensity, 0.55f)
                    spawnBloodSpray(d.x, 0.45f, -d.facing, 28, severe = true)
                    spawnFleshChunks(d.x, 0.55f, d.facing, 5)
                    spawnBoneShards(d.x, 0.55f, -d.facing, 4)
                    spawnShockRing(d.x, 0.25f, 0xFFB8120E)
                    soundQueue.add(CombatSound.BodyFall)
                    soundQueue.add(CombatSound.FleshGurgle)
                }
                if (goreQuality != QualityLevel.NONE && rng.nextFloat() < dt * 26f) {
                    val gX = d.x + (rng.nextFloat() - 0.5f) * 3.2f
                    val gY = d.y + (rng.nextFloat() - 0.5f) * 1.1f
                    spawnParticle(
                        x = gX,
                        y = gY,
                        vx = (rng.nextFloat() - 0.5f) * 3.4f,
                        vy = 1.2f + rng.nextFloat() * 2.6f,
                        life = 0.55f + rng.nextFloat() * 0.35f,
                        size = 0.042f + rng.nextFloat() * 0.032f,
                        kind = if (rng.nextFloat() < 0.35f) ParticleKind.ARTERIAL_DROP else ParticleKind.BLOOD,
                        colorHex = activeBloodColor(bright = rng.nextBoolean()),
                    )
                }
                if (rng.nextFloat() < dt * 34f) {
                    spawnParticle(
                        x = d.x + (rng.nextFloat() - 0.5f) * 4.2f,
                        y = d.y + (rng.nextFloat() - 0.5f) * 1.8f,
                        vx = (rng.nextFloat() - 0.5f) * 2.8f,
                        vy = 1.0f + rng.nextFloat() * 2.4f,
                        life = 0.50f + rng.nextFloat() * 0.45f,
                        size = 0.09f + rng.nextFloat() * 0.07f,
                        kind = if (rng.nextBoolean()) ParticleKind.FLAME else ParticleKind.EMBER,
                        colorHex = if (rng.nextFloat() < 0.35f) 0xFFFFD54F else 0xFFFF5722,
                    )
                }
                if (d.deathTimer >= 3.0f) {
                    d.phase = DragonPhase.SLAIN
                    d.truceEndTimer = 1.6f
                    statusBanner = "DUEL RESUMES!"
                    statusBannerTimer = 1.5f
                }
            }
            DragonPhase.INACTIVE, DragonPhase.SLAIN -> Unit
        }

        // Let both player and enemy team up to slash/thrust the dragon!
        if (d.isTruceActive) {
            if (!player.isFallen && d.playerHitCooldown <= 0f) {
                checkFighterBladeVsDragon(player, isPlayer = true)
            }
            if (!enemy.isFallen && d.enemyHitCooldown <= 0f) {
                checkFighterBladeVsDragon(enemy, isPlayer = false)
            }
        }
    }

    private fun stepDragonMount(dt: Float) {
        val d = dragon
        val isPlayerMount = d.mountedByPlayer ?: return
        val f = if (isPlayerMount) player else enemy
        d.mountTimer += dt
        d.wingPhase += dt * (if (d.mountStage == 2) 14.5f else 10.5f)
        val t = d.mountTimer

        when (d.mountStage) {
            1 -> {
                // Stage 1: High parabolic leap straight onto the dragon's exposed shoulders
                val (bx, by) = d.backMountPos()
                val u = (t / 0.36f).coerceIn(0f, 1f)
                f.x = d.mountStartX + (bx - d.mountStartX) * u
                f.airY = (by - 0.72f) * u + sin(u * PI.toFloat()) * 0.78f
                f.facing = d.facing
                f.leanAngle = 0.28f
                f.bladeAngle = if (f.facing > 0f) 2.25f else (PI.toFloat() - 2.25f)
                f.handX = f.x + f.facing * 0.14f
                f.handY = 1.62f + f.airY
                if (rng.nextFloat() < dt * 26f) {
                    spawnParticle(f.x, f.airY + 0.6f, (rng.nextFloat() - 0.5f) * 1.2f, -0.8f, 0.25f, 0.045f, ParticleKind.EMBER, 0xFFFFE57F)
                }
                if (t >= 0.36f) {
                    d.mountStage = 2 // Enter violent bucking struggle!
                    d.mountTimer = 0f
                    d.mountGrip = 0.80f
                    d.mountStabProgress = 0f
                    d.mountBuckTimer = 0.85f
                    d.mountBuckBurst = 0.25f
                    shakeIntensity = max(shakeIntensity, 0.22f)
                    soundQueue.add(CombatSound.DragonRoar)
                    addCallout("SPAM TO HOLD ON!", bx, by + 0.9f, 0xFFFFE57FL, isCritical = true)
                }
            }
            2 -> {
                // Stage 2: Furious swaying, bucking & responsive spam-to-hold-on struggle!
                d.mountBuckBurst = max(0f, d.mountBuckBurst - dt * 1.85f)
                d.mountBuckTimer -= dt
                if (d.mountBuckTimer <= 0f) {
                    d.mountBuckTimer = 0.95f + rng.nextFloat() * 0.45f
                    d.mountBuckBurst = 1.0f
                    shakeIntensity = max(shakeIntensity, 0.26f)
                    soundQueue.add(CombatSound.DragonRoar)
                    addCallout("BUCK!", d.x, d.y + 1.55f, 0xFFFF6D00L, isCritical = true)
                }
                d.mountSwayPhase += dt * (9.2f + d.mountBuckBurst * 7.8f)
                d.swayOffsetX = sin(d.mountSwayPhase) * (0.28f + d.mountBuckBurst * 0.44f)
                d.swayOffsetY = cos(d.mountSwayPhase * 1.45f) * (0.14f + d.mountBuckBurst * 0.28f)
                d.swayTiltDeg = sin(d.mountSwayPhase * 0.92f) * (10.5f + d.mountBuckBurst * 16.5f)
                d.jawOpen = 0.65f + d.mountBuckBurst * 0.35f

                // Tense grip drain (stop tapping -> flung off; brisk spamming -> conquer the wyrm!)
                val drain = if (allowCheats() && cheats.mods.dragonEasyHold) 0f else (0.14f + d.mountBuckBurst * 0.15f + d.mountStabProgress * 0.05f)
                d.mountGrip = if (allowCheats() && cheats.mods.dragonEasyHold) 1.0f else (d.mountGrip - drain * dt).coerceAtLeast(0f)
                d.mountStabProgress = (d.mountStabProgress + 0.030f * dt).coerceAtMost(1f)

                val (bx, by) = d.backMountPos()
                f.x = bx
                f.airY = (by - 0.72f)
                f.facing = d.facing
                f.leanAngle = sin(d.mountSwayPhase) * 0.32f
                val gripAng = 1.95f + sin(d.mountSwayPhase * 1.3f) * 0.38f - d.mountStabProgress * 0.55f
                f.bladeAngle = if (f.facing > 0f) gripAng else (PI.toFloat() - gripAng)
                f.handX = f.x + f.facing * 0.24f
                f.handY = 1.36f + f.airY

                if (rng.nextFloat() < dt * (18f + d.mountBuckBurst * 22f)) {
                    spawnParticle(bx, by + 0.2f, (rng.nextFloat() - 0.5f) * 2.8f, 0.5f + rng.nextFloat() * 1.6f, 0.28f, 0.045f, ParticleKind.EMBER, 0xFFFF8F00)
                }

                if (d.mountStabProgress >= 1.0f) {
                    // SUCCESS: Drive blade straight through spine for -50% HP!
                    d.mountStage = 3
                    d.mountTimer = 0f
                    d.mountHitApplied = false
                } else if (d.mountGrip <= 0f) {
                    // FAILURE: Dragon violently flings rider across the entire arena!
                    d.mountStage = 5
                    d.mountTimer = 0f
                    d.flingStartX = bx
                    val flingDir = if (d.facing > 0f) -1f else 1f
                    d.flingTargetX = (flingDir * (ARENA_HALF_WIDTH - 0.50f)).coerceIn(-ARENA_HALF_WIDTH + 0.45f, ARENA_HALF_WIDTH - 0.45f)
                    shakeIntensity = max(shakeIntensity, 0.42f)
                    soundQueue.add(CombatSound.DragonRoar)
                    soundQueue.add(CombatSound.Whoosh)
                    addCallout("FLUNG OFF!", bx, by + 0.9f, 0xFFFF3D00L, isCritical = true)
                }
            }
            3 -> {
                // Stage 3: Brutal overhead plunge straight into the dragon's spine (-50% MAX HP, or 100% with admin mod!)
                d.swayOffsetX *= max(0f, 1f - dt * 10f)
                d.swayOffsetY *= max(0f, 1f - dt * 10f)
                d.swayTiltDeg *= max(0f, 1f - dt * 10f)
                val (bx, by) = d.backMountPos()
                val u = (t / 0.24f).coerceIn(0f, 1f)
                f.x = bx
                f.airY = (by - 0.72f)
                f.facing = d.facing
                val plungeAng = 2.25f - u * 3.15f
                f.bladeAngle = if (f.facing > 0f) plungeAng else (PI.toFloat() - plungeAng)
                f.handX = f.x + f.facing * 0.22f
                f.handY = (1.58f - u * 0.68f) + f.airY

                if (!d.mountHitApplied && t >= 0.08f) {
                    d.mountHitApplied = true
                    val dmgPct = if (allowCheats() && cheats.mods.dragonOneTapMount) 1.0f else 0.50f
                    val dmg = d.maxHp * dmgPct
                    d.hp = max(0f, d.hp - dmg)
                    d.hitFlashTimer = 0.30f
                    d.jawOpen = 0.98f
                    landedHits++
                    shakeIntensity = max(shakeIntensity, 0.52f)
                    hapticPulseStrength = 1.0f
                    if (hitStopEnabled) hitStopTimer = 0.095f
                    soundQueue.add(CombatSound.SteelClashHigh)
                    soundQueue.add(CombatSound.FleshCut)
                    soundQueue.add(CombatSound.BoneBreak)
                    soundQueue.add(CombatSound.FleshGurgle)
                    soundQueue.add(CombatSound.DragonRoar)
                    spawnShockRing(bx, by, 0xFFFFD54F)
                    spawnSparkBurst(bx, by, 22)
                    if (goreQuality != QualityLevel.NONE) {
                        f.bloodCoat = 1.0f
                        val goreMult = if (allowCheats()) cheats.mods.goreMult.coerceIn(1f, 3.5f) else 1.0f
                        spawnBloodSpray(bx, by, d.facing, (28 * goreMult).toInt().coerceAtMost(38), severe = true)
                        spawnFleshChunks(bx, by, -d.facing, (5 * goreMult).toInt().coerceAtMost(6))
                        spawnBoneShards(bx, by, d.facing, (4 * goreMult).toInt().coerceAtMost(6))
                        spawnScreenBlood(3)
                        addFenceSplatter(bx, 1.45f)
                        addDragonWound(-0.14f, -0.32f, -0.65f, 0.38f, WoundKind.CRUSH)
                        d.wingTornCount = (d.wingTornCount + 1).coerceAtMost(5)
                    }
                    addCallout(
                        if (d.hp <= 0f) "WYRM SLAIN!" else "BACKSTAB! -50%",
                        bx,
                        by + 0.85f,
                        0xFFFFD54FL,
                        isCritical = true,
                    )
                    if (d.hp <= 0f) {
                        d.phase = DragonPhase.DYING
                        d.deathTimer = 0f
                        d.slainDuringBout = true
                        d.pendingBonusGold = 500
                        statusBanner = "MYTHIC WYRM SLAIN! +500G"
                        statusBannerTimer = 3.0f
                        soundQueue.add(CombatSound.CrowdCheer)
                        soundQueue.add(CombatSound.CoinPurse)
                        if (!player.isDead) {
                            player.hp = min(1f, player.hp + 0.35f)
                            player.stamina = 1f
                            player.balance = 1f
                        }
                        if (!enemy.isDead) {
                            enemy.hp = min(1f, enemy.hp + 0.35f)
                            enemy.stamina = 1f
                            enemy.balance = 1f
                        }
                    } else {
                        d.phase = DragonPhase.RECOVERING
                        d.phaseTimer = 0f
                    }
                }
                if (t >= 0.26f) {
                    d.mountStage = 4 // Vault off
                    d.mountTimer = 0f
                }
            }
            4 -> {
                // Stage 4: Heroic vault cleanly back down to the arena floor
                d.swayOffsetX *= max(0f, 1f - dt * 10f)
                d.swayOffsetY *= max(0f, 1f - dt * 10f)
                d.swayTiltDeg *= max(0f, 1f - dt * 10f)
                val (bx, by) = d.backMountPos()
                val u = (t / 0.36f).coerceIn(0f, 1f)
                f.x = bx + (d.mountReturnX - bx) * u
                f.airY = (by - 0.72f) * (1f - u) + sin(u * PI.toFloat()) * 0.42f
                f.facing = if (d.x >= f.x) 1f else -1f
                f.leanAngle = 0.08f
                f.bladeAngle = if (f.facing > 0f) 0.85f else (PI.toFloat() - 0.85f)
                f.handX = f.x + f.facing * 0.28f
                f.handY = 1.18f + f.airY
                if (t >= 0.36f) {
                    f.x = d.mountReturnX.coerceIn(-ARENA_HALF_WIDTH + 0.6f, ARENA_HALF_WIDTH - 0.6f)
                    f.airY = 0f
                    f.vx = 0f
                    f.leanAngle = 0f
                    f.dragonMountActive = false
                    f.spawnInvulnTimer = 0.95f
                    spawnDustBurst(f.x, 0.05f, 9)
                    d.mountedByPlayer = null
                    d.mountStage = 0
                    d.mountCooldown = 4.2f
                    d.swayOffsetX = 0f
                    d.swayOffsetY = 0f
                    d.swayTiltDeg = 0f
                    if (d.hp > 0f) d.targetIsPlayer = isPlayerMount
                }
            }
            5 -> {
                // Stage 5: Flung violently across the arena into the wall -> triggers respawn!
                d.swayOffsetX *= max(0f, 1f - dt * 8f)
                d.swayOffsetY *= max(0f, 1f - dt * 8f)
                d.swayTiltDeg *= max(0f, 1f - dt * 8f)
                val u = (t / 0.58f).coerceIn(0f, 1f)
                f.x = d.flingStartX + (d.flingTargetX - d.flingStartX) * u
                f.airY = (d.y - 0.5f) * (1f - u) + sin(u * PI.toFloat()) * 2.1f
                f.leanAngle = sin(t * 15f) * 0.48f
                f.bladeAngle = normalizeAngle(t * 12f)
                f.handX = f.x + cos(t * 12f) * 0.35f
                f.handY = 1.15f + f.airY + sin(t * 12f) * 0.35f
                if (rng.nextFloat() < dt * 28f) {
                    spawnDustBurst(f.x, f.airY + 0.6f, 2)
                }
                if (t >= 0.58f) {
                    val flingDir = if (d.flingTargetX >= d.flingStartX) 1f else -1f
                    f.x = d.flingTargetX
                    f.airY = 0f
                    f.leanAngle = 0f
                    f.dragonMountActive = false
                    f.hp = 0f
                    d.mountedByPlayer = null
                    d.mountStage = 0
                    d.mountCooldown = 3.2f
                    d.swayOffsetX = 0f
                    d.swayOffsetY = 0f
                    d.swayTiltDeg = 0f
                    spawnWoodBurst(f.x, 0.9f, 14)
                    spawnDustBurst(f.x, 0.1f, 12)
                    spawnShockRing(f.x, 0.4f, 0xFFFF3D00)
                    soundQueue.add(CombatSound.BodyFall)
                    soundQueue.add(CombatSound.ArmorClankHeavy)
                    shakeIntensity = max(shakeIntensity, 0.45f)
                    hapticPulseStrength = 1.0f
                    triggerKnockdown(f, flingDir * 5.2f, isLethal = true)
                    f.respawnTimer = 2.4f
                    addCallout("CRASH! RESPAWNING", f.x, 1.8f, 0xFF3AD17AL, isCritical = true)
                    if (d.hp > 0f) d.targetIsPlayer = isPlayerMount
                    return
                }
            }
            else -> {
                d.mountedByPlayer = null
                d.mountStage = 0
                f.airY = 0f
                f.dragonMountActive = false
            }
        }
        updateDerivedPose(f, dt)
    }

    private fun checkDragonMaulHit(f: Fighter, isPlayer: Boolean) {
        if (f.isDead || f.isFallen || f.dragonMountActive || f.spawnInvulnTimer > 0f) return
        val cd = if (isPlayer) dragon.maulHitCooldownP else dragon.maulHitCooldownE
        if (cd > 0f) return
        val d = dragon
        val clawStrikeX = d.x + d.facing * 1.95f
        val dist = abs(f.x - clawStrikeX)
        if (dist > 1.48f) return

        if (isPlayer) d.maulHitCooldownP = 0.58f else d.maulHitCooldownE = 0.58f
        if (isPlayer && allowCheats() && cheats.mods.godMode) return

        val blocked = f.guardHold && f.stamina > 0.14f
        val pushDir = if (f.x >= d.x) 1f else -1f
        if (blocked) {
            f.hp = max(0f, f.hp - 0.10f)
            f.stamina = max(0f, f.stamina - 0.34f)
            f.balance = max(0f, f.balance - 0.28f)
            f.vx += pushDir * 4.8f
            f.hitFlashTimer = 0.16f
            spawnSparkBurst(f.handX, f.handY, 16)
            spawnShockRing(f.handX, f.handY, 0xFFFFD54F)
            soundQueue.add(CombatSound.SteelClashHigh)
            soundQueue.add(CombatSound.ArmorClankHeavy)
            addCallout("CLAW PARRY!", f.x, 1.95f, 0xFFFFD54FL, isCritical = true)
            if (isPlayer) {
                shakeIntensity = max(shakeIntensity, 0.24f)
                hapticPulseStrength = max(hapticPulseStrength, 0.78f)
            }
        } else {
            val dmg = 0.30f
            f.hp = max(0f, f.hp - dmg)
            f.hitFlashTimer = 0.24f
            f.hitFlashZone = HitZone.TORSO
            f.bleedRate = (f.bleedRate + 0.045f).coerceAtMost(0.20f)
            f.woundCount++
            f.vx += pushDir * 6.4f
            f.balance = max(0f, f.balance - 0.54f)
            d.jawBloodyTimer = 2.8f
            if (goreQuality != QualityLevel.NONE) {
                val goreMult = if (allowCheats()) cheats.mods.goreMult.coerceIn(1f, 3.5f) else 1.0f
                recordWound(f, HitZone.TORSO, WoundKind.SLASH, -0.45f, dmg)
                spawnBloodSpray(f.chestPos.x, f.chestPos.y, pushDir, (22 * goreMult).toInt().coerceAtMost(36), severe = true)
                spawnFleshChunks(f.chestPos.x, f.chestPos.y, pushDir, (3 * goreMult).toInt().coerceAtMost(6))
                spawnBoneShards(f.chestPos.x, f.chestPos.y, pushDir, 2)
                spawnScreenBlood(if (isPlayer) 3 else 1)
                addFenceSplatter(f.chestPos.x + pushDir * 0.4f, 1.15f)
            }
            soundQueue.add(CombatSound.FleshCut)
            soundQueue.add(CombatSound.BoneBreak)
            emitPainGroan(f, heavy = true, lethal = f.hp <= 0f)
            addCallout("MAULED!", f.x, 2.02f, 0xFFFF2E1FL, isCritical = true)
            if (isPlayer) {
                shakeIntensity = max(shakeIntensity, 0.42f)
                hapticPulseStrength = 1.0f
            }
            if (f.hp <= 0f) {
                triggerKnockdown(f, pushDir * 4.5f, isLethal = true)
            } else if (f.balance <= 0.14f) {
                triggerKnockdown(f, pushDir * 3.8f, isLethal = false)
            }
        }
    }

    private fun checkDragonFireHit(
        f: Fighter,
        isPlayer: Boolean,
        hx: Float,
        hy: Float,
        ex: Float,
        ey: Float,
    ) {
        if (f.isDead || f.isFallen || f.dragonMountActive || f.spawnInvulnTimer > 0f) return
        val cd = if (isPlayer) dragon.fireDamageCooldownP else dragon.fireDamageCooldownE
        if (cd > 0f) return
        val dToCone = pointToSegmentDist(f.x, 1.05f, hx, hy, ex, ey)
        val inGroundSplash = ey < 0.70f && abs(f.x - ex) < 1.25f
        if (dToCone > 1.22f && !inGroundSplash) return
        if (isPlayer && allowCheats() && cheats.mods.godMode) return

        val blocked = f.guardHold
        val dmg = if (blocked) 0.12f else 0.32f
        f.hp = max(0f, f.hp - dmg)
        f.hitFlashTimer = 0.20f
        if (!blocked) {
            f.bleedRate = (f.bleedRate + 0.015f).coerceAtMost(0.20f)
        }
        val pushDir = if (f.x >= hx) 1f else -1f
        f.vx += pushDir * (if (blocked) 2.5f else 4.6f)
        f.balance = max(0f, f.balance - if (blocked) 0.16f else 0.42f)
        if (isPlayer) dragon.fireDamageCooldownP = 0.22f else dragon.fireDamageCooldownE = 0.22f
        emitPainGroan(f, heavy = !blocked, lethal = f.hp <= 0f)
        addCallout(
            if (blocked) "SCORCHED" else "INCINERATED!",
            f.x,
            1.95f,
            if (blocked) 0xFFFFB74DL else 0xFFFF3D00L,
            isCritical = !blocked,
        )
        if (isPlayer) hapticPulseStrength = max(hapticPulseStrength, if (blocked) 0.65f else 1.0f)
        if (f.hp <= 0f) {
            triggerKnockdown(f, pushDir * 3.8f, isLethal = true)
        } else if (!blocked && f.balance <= 0.12f) {
            triggerKnockdown(f, pushDir * 3.0f, isLethal = false)
        }
    }

    private fun checkFighterBladeVsDragon(f: Fighter, isPlayer: Boolean) {
        if (f.weaponArmSevered || f.hasDroppedWeapon) return
        val d = dragon
        val (hx, hy) = d.headPos()
        val (cx, cy) = d.bodyCenter()
        val bodyDist = pointToSegmentDist(cx, cy, f.bladeStartX, f.bladeStartY, f.tipX, f.tipY)
        val headDist = pointToSegmentDist(hx, hy, f.bladeStartX, f.bladeStartY, f.tipX, f.tipY)
        val hitHead = headDist <= 1.28f
        val hitBody = bodyDist <= 1.92f
        if (!hitHead && !hitBody) return

        val impactX = if (hitHead) hx else cx
        val impactY = if (hitHead) hy else cy
        // Armored mythic scales sharply resist ordinary steel
        val baseDmg = (f.weapon.cutDamage + f.weapon.bluntDamage) * 0.058f + 0.06f
        val mult = when {
            isPlayer && allowCheats() && cheats.mods.oneHitKill -> 12.0f
            isPlayer && allowCheats() -> cheats.mods.playerDmgMult * 0.85f
            isPlayer -> 0.85f
            else -> 0.62f
        }
        val crit = hitHead
        val dmg = baseDmg * mult * (if (crit) 1.35f else 1.0f)
        d.hp = max(0f, d.hp - dmg)
        d.hitFlashTimer = 0.14f
        if (isPlayer) d.playerHitCooldown = 0.24f else d.enemyHitCooldown = 0.24f

        landedHits++
        soundQueue.add(if (crit) CombatSound.SteelClashHigh else CombatSound.BluntCrunch)
        soundQueue.add(CombatSound.FleshCut)
        spawnSparkBurst(impactX, impactY, 12)
        spawnParticle(
            x = impactX,
            y = impactY,
            vx = (rng.nextFloat() - 0.5f) * 3.2f,
            vy = 1.6f + rng.nextFloat() * 2.0f,
            life = 0.35f,
            size = 0.055f,
            kind = ParticleKind.EMBER,
            colorHex = 0xFFFFD54F,
        )

        // Visceral dragon gore on every slash/thrust/crush against the wyrm!
        if (goreQuality != QualityLevel.NONE) {
            val hitDir = if (impactX >= f.x) 1f else -1f
            val goreMult = if (allowCheats()) cheats.mods.goreMult.coerceIn(1f, 3.5f) else 1.0f
            f.bloodCoat = (f.bloodCoat + 0.32f).coerceAtMost(1.0f)
            val sprayCount = ((if (crit) 22 else 15) * goreMult).toInt().coerceAtMost(36)
            spawnBloodSpray(impactX, impactY, hitDir, sprayCount, severe = true)
            spawnFleshChunks(impactX, impactY, hitDir, ((if (crit) 4 else 2) * goreMult).toInt().coerceAtMost(6))
            if (crit || f.weapon.bluntDamage >= 0.28f || (goreMult > 1.4f && allowCheats())) {
                spawnBoneShards(impactX, impactY, hitDir, ((if (crit) 3 else 2) * goreMult).toInt().coerceAtMost(5))
                soundQueue.add(CombatSound.BoneBreak)
            }
            if (crit) {
                soundQueue.add(CombatSound.FleshGurgle)
            }
            if (!isDemoMode && (crit || dmg > 0.14f || d.hp <= 0f || goreMult > 1.5f)) {
                spawnScreenBlood(if (crit) 2 else 1)
            }
            addFenceSplatter(impactX, impactY.coerceAtMost(1.65f))

            val woundKind = when {
                f.gripMode == GripMode.HALF_SWORD -> WoundKind.STAB
                f.weapon.bluntDamage > f.weapon.cutDamage -> WoundKind.CRUSH
                else -> WoundKind.SLASH
            }
            if (hitHead) {
                addDragonWound(
                    ux = 1.02f + (rng.nextFloat() - 0.5f) * 0.42f,
                    uy = -0.34f + (rng.nextFloat() - 0.5f) * 0.22f,
                    angle = (rng.nextFloat() - 0.5f) * 1.4f,
                    length = 0.22f + rng.nextFloat() * 0.14f,
                    kind = woundKind,
                )
            } else {
                addDragonWound(
                    ux = (rng.nextFloat() - 0.48f) * 0.95f,
                    uy = (rng.nextFloat() - 0.50f) * 0.46f,
                    angle = (rng.nextFloat() - 0.5f) * 1.6f,
                    length = 0.24f + rng.nextFloat() * 0.16f,
                    kind = woundKind,
                )
            }
            if (rng.nextFloat() < 0.38f) {
                d.wingTornCount = (d.wingTornCount + 1).coerceAtMost(5)
            }
        }

        addCallout(
            if (crit) "CRIT! -${(dmg * 100).toInt()}" else "-${(dmg * 100).toInt()}",
            impactX,
            impactY + 0.65f,
            if (crit) 0xFFFFD54FL else 0xFFE86F3AL,
            isCritical = crit,
        )
        if (isPlayer) {
            shakeIntensity = max(shakeIntensity, if (crit) 0.18f else 0.11f)
            hapticPulseStrength = max(hapticPulseStrength, if (crit) 0.78f else 0.48f)
            if (hitStopEnabled) hitStopTimer = if (crit) 0.044f else 0.024f
        }

        if (d.hp <= 0f) {
            d.phase = DragonPhase.DYING
            d.deathTimer = 0f
            d.slainDuringBout = true
            d.pendingBonusGold = 500
            statusBanner = "MYTHIC WYRM SLAIN! +500G"
            statusBannerTimer = 3.0f
            shakeIntensity = max(shakeIntensity, 0.44f)
            soundQueue.add(CombatSound.DragonRoar)
            soundQueue.add(CombatSound.FleshGurgle)
            soundQueue.add(CombatSound.CrowdCheer)
            soundQueue.add(CombatSound.CoinPurse)
            spawnShockRing(d.x, d.y, 0xFFFFD54F)
            if (goreQuality != QualityLevel.NONE) {
                spawnBloodSpray(d.x, d.y, -d.facing, 28, severe = true)
                spawnFleshChunks(d.x, d.y, d.facing, 5)
                spawnBoneShards(d.x, d.y, -d.facing, 4)
            }
            // Reward both teammates with a fresh breath of vitality before resuming the duel
            if (!player.isDead) {
                player.hp = min(1f, player.hp + 0.25f)
                player.stamina = 1f
                player.balance = 1f
            }
            if (!enemy.isDead) {
                enemy.hp = min(1f, enemy.hp + 0.25f)
                enemy.stamina = 1f
                enemy.balance = 1f
            }
        }
    }

    private fun addDragonWound(ux: Float, uy: Float, angle: Float, length: Float, kind: WoundKind) {
        if (dragon.wounds.size >= 24) {
            dragon.wounds.removeAt(0)
        }
        dragon.wounds.add(DragonWound(ux = ux, uy = uy, angle = angle, length = length, kind = kind))
    }

    private fun pointToSegmentDist(px: Float, py: Float, ax: Float, ay: Float, bx: Float, by: Float): Float {
        val abx = bx - ax
        val aby = by - ay
        val lenSq = abx * abx + aby * aby
        if (lenSq < 1e-6f) return sqrt((px - ax) * (px - ax) + (py - ay) * (py - ay))
        val t = (((px - ax) * abx + (py - ay) * aby) / lenSq).coerceIn(0f, 1f)
        val cx = ax + t * abx
        val cy = ay + t * aby
        return sqrt((px - cx) * (px - cx) + (py - cy) * (py - cy))
    }

    private fun segmentClosestPoints(
        p1x: Float, p1y: Float, q1x: Float, q1y: Float,
        p2x: Float, p2y: Float, q2x: Float, q2y: Float,
    ): Float {
        val d1x = q1x - p1x
        val d1y = q1y - p1y
        val d2x = q2x - p2x
        val d2y = q2y - p2y
        val rx = p1x - p2x
        val ry = p1y - p2y
        val a = d1x * d1x + d1y * d1y
        val e = d2x * d2x + d2y * d2y
        val f = d2x * rx + d2y * ry

        var s: Float
        var t: Float
        if (a <= 1e-6f && e <= 1e-6f) {
            s = 0f; t = 0f
        } else if (a <= 1e-6f) {
            s = 0f
            t = (f / e).coerceIn(0f, 1f)
        } else {
            val c = d1x * rx + d1y * ry
            if (e <= 1e-6f) {
                t = 0f
                s = (-c / a).coerceIn(0f, 1f)
            } else {
                val b = d1x * d2x + d1y * d2y
                val denom = a * e - b * b
                s = if (denom != 0f) ((b * f - c * e) / denom).coerceIn(0f, 1f) else 0f
                t = (b * s + f) / e
                if (t < 0f) {
                    t = 0f
                    s = (-c / a).coerceIn(0f, 1f)
                } else if (t > 1f) {
                    t = 1f
                    s = ((b - c) / a).coerceIn(0f, 1f)
                }
            }
        }
        val c1x = p1x + d1x * s
        val c1y = p1y + d1y * s
        val c2x = p2x + d2x * t
        val c2y = p2y + d2y * t
        segP1x = c1x
        segP1y = c1y
        segP2x = c2x
        segP2y = c2y
        val dx = c1x - c2x
        val dy = c1y - c2y
        return sqrt(dx * dx + dy * dy)
    }

    private fun normalizeAngle(angle: Float): Float {
        var a = angle
        while (a > PI) a -= (PI * 2.0).toFloat()
        while (a < -PI) a += (PI * 2.0).toFloat()
        return a
    }
}
