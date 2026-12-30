package com.example.game

import androidx.compose.runtime.Immutable

enum class ScreenRoute {
    TITLE,
    ARMORY,
    LOCAL,
    LOCAL_ARMORY,
    MULTIPLAYER,
    LAN_MULTIPLAYER,
    ARENA,
}

enum class GripMode {
    STANDARD,
    HALF_SWORD,
}

enum class HitZone {
    HEAD,
    NECK,
    TORSO,
    ARMS,
    LEGS,
}

enum class HelmStyle {
    NONE,
    KETTLE,
    SALLET,
    BASCINET,
    ARMET,
}



enum class ArmorTier(
    val tierNumber: Int,
    val title: String,
    val opponentName: String,
    val armorDesc: String,
    val helmStyle: HelmStyle,
    val armorHead: Float,
    val armorNeck: Float,
    val armorTorso: Float,
    val armorArms: Float,
    val armorLegs: Float,
    val weightMultiplier: Float,
    val defaultEnemyWeapon: WeaponType,
    val tunicColorHex: Long,
    val metalTintHex: Long,
    val aiAggression: Float,
    val aiDefense: Float,
    val aiHalfSwordSkill: Float,
) {
    PEASANT(
        tierNumber = 1,
        title = "Peasant",
        opponentName = "Tanner Wat",
        armorDesc = "Linen shirt & rawhide apron",
        helmStyle = HelmStyle.NONE,
        armorHead = 0.0f,
        armorNeck = 0.0f,
        armorTorso = 0.12f,
        armorArms = 0.05f,
        armorLegs = 0.05f,
        weightMultiplier = 0.92f,
        defaultEnemyWeapon = WeaponType.BILLHOOK,
        tunicColorHex = 0xFF6B5D4D,
        metalTintHex = 0xFF6E685F,
        aiAggression = 0.48f,
        aiDefense = 0.25f,
        aiHalfSwordSkill = 0.10f,
    ),
    COMMONER(
        tierNumber = 2,
        title = "Commoner",
        opponentName = "Militia Rolf",
        armorDesc = "Quilted gambeson & kettle helm",
        helmStyle = HelmStyle.KETTLE,
        armorHead = 0.46f,
        armorNeck = 0.12f,
        armorTorso = 0.30f,
        armorArms = 0.20f,
        armorLegs = 0.16f,
        weightMultiplier = 1.0f,
        defaultEnemyWeapon = WeaponType.BOAR_SPEAR,
        tunicColorHex = 0xFF4A5344,
        metalTintHex = 0xFF7D828A,
        aiAggression = 0.56f,
        aiDefense = 0.42f,
        aiHalfSwordSkill = 0.28f,
    ),
    SOLDIER(
        tierNumber = 3,
        title = "Soldier",
        opponentName = "Sergeant Hagen",
        armorDesc = "Riveted brigandine & sallet",
        helmStyle = HelmStyle.SALLET,
        armorHead = 0.68f,
        armorNeck = 0.28f,
        armorTorso = 0.58f,
        armorArms = 0.42f,
        armorLegs = 0.35f,
        weightMultiplier = 1.12f,
        defaultEnemyWeapon = WeaponType.HALBERD,
        tunicColorHex = 0xFF5D2A24,
        metalTintHex = 0xFF9399A2,
        aiAggression = 0.64f,
        aiDefense = 0.58f,
        aiHalfSwordSkill = 0.50f,
    ),
    MAN_AT_ARMS(
        tierNumber = 4,
        title = "Man-at-Arms",
        opponentName = "Squire Albrecht",
        armorDesc = "Half-plate harness & bascinet",
        helmStyle = HelmStyle.BASCINET,
        armorHead = 0.80f,
        armorNeck = 0.42f,
        armorTorso = 0.76f,
        armorArms = 0.64f,
        armorLegs = 0.56f,
        weightMultiplier = 1.24f,
        defaultEnemyWeapon = WeaponType.POLEAXE,
        tunicColorHex = 0xFF283A52,
        metalTintHex = 0xFFAAB1BA,
        aiAggression = 0.72f,
        aiDefense = 0.70f,
        aiHalfSwordSkill = 0.72f,
    ),
    KNIGHT(
        tierNumber = 5,
        title = "Knight",
        opponentName = "Sir Konrad of Graz",
        armorDesc = "Full gothic plate & armet",
        helmStyle = HelmStyle.ARMET,
        armorHead = 0.88f,
        armorNeck = 0.52f,
        armorTorso = 0.88f,
        armorArms = 0.82f,
        armorLegs = 0.76f,
        weightMultiplier = 1.36f,
        defaultEnemyWeapon = WeaponType.GREATSWORD,
        tunicColorHex = 0xFF701D18,
        metalTintHex = 0xFFC8CFD8,
        aiAggression = 0.80f,
        aiDefense = 0.82f,
        aiHalfSwordSkill = 0.90f,
    ),
    TEMPLAR(
        tierNumber = 6,
        title = "Templar",
        opponentName = "Brother Cassian",
        armorDesc = "Surcoat over blackened plate & armet",
        helmStyle = HelmStyle.ARMET,
        armorHead = 0.89f,
        armorNeck = 0.54f,
        armorTorso = 0.89f,
        armorArms = 0.84f,
        armorLegs = 0.78f,
        weightMultiplier = 1.38f,
        defaultEnemyWeapon = WeaponType.WAR_HAMMER,
        tunicColorHex = 0xFF8C7A5B,
        metalTintHex = 0xFF7D848F,
        aiAggression = 0.82f,
        aiDefense = 0.84f,
        aiHalfSwordSkill = 0.92f,
    ),
    EXECUTIONER(
        tierNumber = 7,
        title = "Executioner",
        opponentName = "Headsman Vane",
        armorDesc = "Charred harness & heavy bascinet",
        helmStyle = HelmStyle.BASCINET,
        armorHead = 0.86f,
        armorNeck = 0.56f,
        armorTorso = 0.88f,
        armorArms = 0.82f,
        armorLegs = 0.78f,
        weightMultiplier = 1.35f,
        defaultEnemyWeapon = WeaponType.BATTLE_AXE,
        tunicColorHex = 0xFF3A1A1A,
        metalTintHex = 0xFF666A70,
        aiAggression = 0.86f,
        aiDefense = 0.82f,
        aiHalfSwordSkill = 0.88f,
    ),
    CHAMPION(
        tierNumber = 8,
        title = "Grand Champion",
        opponentName = "Duke Reinhard",
        armorDesc = "Royal blued gothic plate & armet",
        helmStyle = HelmStyle.ARMET,
        armorHead = 0.91f,
        armorNeck = 0.58f,
        armorTorso = 0.91f,
        armorArms = 0.86f,
        armorLegs = 0.82f,
        weightMultiplier = 1.40f,
        defaultEnemyWeapon = WeaponType.POLEAXE,
        tunicColorHex = 0xFF472844,
        metalTintHex = 0xFFB5A07D,
        aiAggression = 0.88f,
        aiDefense = 0.86f,
        aiHalfSwordSkill = 0.94f,
    );

    fun protectionFor(zone: HitZone): Float = when (zone) {
        HitZone.HEAD -> armorHead
        HitZone.NECK -> armorNeck
        HitZone.TORSO -> armorTorso
        HitZone.ARMS -> armorArms
        HitZone.LEGS -> armorLegs
    }
}

enum class BoutOutcome {
    NONE,
    VICTORY,
    DEFEAT,
    YIELD,
}

data class Vec2(var x: Float = 0f, var y: Float = 0f) {
    fun set(nx: Float, ny: Float) {
        x = nx
        y = ny
    }

    fun distTo(other: Vec2): Float {
        val dx = x - other.x
        val dy = y - other.y
        return kotlin.math.sqrt(dx * dx + dy * dy)
    }
}

data class RagdollNode(
    var x: Float,
    var y: Float,
    var prevX: Float,
    var prevY: Float,
    val radius: Float = 0.06f,
)

data class RagdollStick(
    val a: Int,
    val b: Int,
    val length: Float,
)

// Skeleton node indices
object NodeIdx {
    const val PELVIS = 0
    const val CHEST = 1
    const val HEAD = 2
    const val L_SHOULDER = 3
    const val L_ELBOW = 4
    const val L_HAND = 5
    const val R_ELBOW = 6
    const val R_HAND = 7
    const val L_KNEE = 8
    const val L_FOOT = 9
    const val R_KNEE = 10
    const val R_FOOT = 11
    const val R_SHOULDER = 12
    const val COUNT = 13
}

data class DroppedWeapon(
    var x: Float,
    var y: Float,
    var vx: Float,
    var vy: Float,
    var angle: Float,
    var angVel: Float,
    val weapon: WeaponType,
    val isPlayer: Boolean,
)

enum class BloodDecalKind {
    POOL,
    STREAK,
    SPLATTER,
    FENCE_SPLAT,
    SMEAR,
}

data class BloodDecal(
    val x: Float,
    var radiusX: Float,
    var radiusY: Float,
    var alpha: Float,
    val isMud: Boolean = false,
    val depthZ: Float = 0f,
    val kind: BloodDecalKind = BloodDecalKind.POOL,
    val dirX: Float = 1f,
    val seed: Int = 0,
    var maxRadiusX: Float = radiusX,
    val fenceY: Float = 0.55f,
)

enum class WoundKind {
    SLASH,
    STAB,
    CRUSH,
}

data class BodyWound(
    val zone: HitZone,
    val localX: Float,
    val localY: Float,
    val angle: Float,
    val size: Float,
    val kind: WoundKind,
    val cosAngle: Float = kotlin.math.cos(angle),
    val sinAngle: Float = kotlin.math.sin(angle),
)

enum class SeveredPartKind {
    HEAD_WITH_HELM,
    HELMET_ONLY,
    ARM_WEAPON,
    ARM_OFFHAND,
    SHIELD,
}

data class SeveredPart(
    var x: Float,
    var y: Float,
    var vx: Float,
    var vy: Float,
    var angle: Float,
    var angVel: Float,
    val helmet: HelmetPiece,
    val metalTintHex: Long,
    val isHeadWithHelm: Boolean,
    val isPlayer: Boolean,
    val isBoss: Boolean,
    val facing: Float,
    var bounceCount: Int = 0,
    var bloodTrailTimer: Float = 0f,
    val kind: SeveredPartKind = if (isHeadWithHelm) SeveredPartKind.HEAD_WITH_HELM else SeveredPartKind.HELMET_ONLY,
    val tunicColorHex: Long = 0xFF5D2A24,
    val weaponType: WeaponType = WeaponType.LONGSWORD,
    val isArmoredArm: Boolean = false,
)

data class ScreenBloodDrop(
    val xFrac: Float,
    var yFrac: Float,
    val radius: Float,
    var alpha: Float,
    val slideSpeed: Float,
    val seed: Int,
)

enum class ParticleKind {
    SPARK,
    BLOOD,
    BLOOD_MIST,
    ARTERIAL_DROP,
    FLESH_CHUNK,
    BONE_SHARD,
    DUST,
    WOOD,
    SHOCK_RING,
    TOMATO_SPLAT,
    FLAME,
    EMBER,
}

enum class ThrownItemKind {
    TOMATO,
    ROCK,
}

data class ThrownProjectile(
    var x: Float,
    var y: Float,
    var vx: Float,
    var vy: Float,
    var angle: Float,
    var angVel: Float,
    var size: Float,
    var kind: ThrownItemKind,
    var hasHitTarget: Boolean = false,
    var settled: Boolean = false,
    var squashed: Boolean = false,
    var life: Float = 8.0f,
    val seed: Int = 0,
)

data class Particle(
    var x: Float,
    var y: Float,
    var vx: Float,
    var vy: Float,
    var life: Float,
    var maxLife: Float,
    var size: Float,
    var kind: ParticleKind,
    var colorHex: Long,
)

data class FloatingCallout(
    val text: String,
    var x: Float,
    var y: Float,
    var vy: Float,
    var life: Float,
    val maxLife: Float,
    val colorHex: Long,
    val isCritical: Boolean = false,
)

data class TrailSample(
    val tipX: Float,
    val tipY: Float,
    val midX: Float,
    val midY: Float,
    var life: Float,
)

class Fighter(
    val isPlayer: Boolean,
    var tier: ArmorTier,
    var weapon: WeaponType,
    startX: Float,
    facingDir: Float,
    val enemyProfile: EnemyProfile? = null,
    val customArmorLoadout: ArmorLoadout? = null,
    val customDisplayName: String? = null,
) {
    var armorLoadout: ArmorLoadout = customArmorLoadout
        ?: enemyProfile?.armorLoadout
        ?: ArmorLoadout.fromTier(tier)
    val displayName: String get() = customDisplayName ?: enemyProfile?.name ?: tier.opponentName
    val rankTitle: String get() = enemyProfile?.rankTitle ?: tier.title
    val tunicColorHex: Long get() = enemyProfile?.tunicColorHex ?: armorLoadout.chestplate.tunicColorHex
    val metalTintHex: Long get() = enemyProfile?.metalTintHex ?: armorLoadout.chestplate.metalTintHex
    val hpScale: Float get() = enemyProfile?.hpScale ?: 1f
    val damageScale: Float get() = enemyProfile?.damageScale ?: 1f
    val poiseScale: Float get() = (enemyProfile?.poiseScale ?: 1f) + armorLoadout.poiseBonus
    val aiAggression: Float get() = enemyProfile?.aiAggression ?: tier.aiAggression
    val aiDefense: Float get() = enemyProfile?.aiDefense ?: tier.aiDefense
    val aiHalfSwordSkill: Float get() = enemyProfile?.aiHalfSwordSkill ?: tier.aiHalfSwordSkill
    val aiReactionScale: Float get() = enemyProfile?.aiReactionScale ?: 1f
    val level: Int get() = enemyProfile?.level ?: tier.tierNumber
    val isBoss: Boolean get() = enemyProfile?.isBoss ?: false

    fun armorFor(zone: HitZone): Float {
        val bonus = enemyProfile?.armorBonus ?: 0f
        return (armorLoadout.protectionFor(zone) + bonus).coerceIn(0f, 0.94f)
    }

    var x: Float = startX
    var y: Float = 0f
    var vx: Float = 0f
    var facing: Float = facingDir // +1 right, -1 left

    var gripMode: GripMode = GripMode.STANDARD
    var guardHold: Boolean = false

    // Simulated weapon physics state (world coordinates, Y-up where 0 is ground)
    var handX: Float = startX + facingDir * 0.36f
    var handY: Float = 1.24f
    var handVx: Float = 0f
    var handVy: Float = 0f
    var bladeAngle: Float = if (facingDir > 0) 0.58f else Math.PI.toFloat() - 0.58f
    var bladeAngVel: Float = 0f

    // Derived world blade endpoints
    var pommelX: Float = 0f
    var pommelY: Float = 0f
    var bladeStartX: Float = 0f
    var bladeStartY: Float = 0f
    var tipX: Float = 0f
    var tipY: Float = 0f
    var prevBladeStartX: Float = 0f
    var prevBladeStartY: Float = 0f
    var prevTipX: Float = 0f
    var prevTipY: Float = 0f
    var tipVx: Float = 0f
    var tipVy: Float = 0f
    var shieldX: Float = 0f
    var shieldY: Float = 0f

    // Body posture & animation
    var gaitPhase: Float = 0f
    var leanAngle: Float = 0f
    var leanVel: Float = 0f
    var crouch: Float = 0f
    var kickTimer: Float = 0f
    var kickCooldown: Float = 0f
    var kickHitApplied: Boolean = false
    var stunTimer: Float = 0f
    var hitFlashTimer: Float = 0f
    var hitFlashZone: HitZone = HitZone.TORSO
    var parryCooldown: Float = 0f
    var whooshCooldown: Float = 0f
    var bloodDripTimer: Float = 0f
    var footstepPhaseLast: Int = 0

    // Health, balance, stamina
    var hp: Float = 1.0f
    var stamina: Float = 1.0f
    var balance: Float = 1.0f
    var bleedRate: Float = 0f
    var woundCount: Int = 0
    val zoneHp: FloatArray = FloatArray(HitZone.entries.size) { 1.0f }
    val zoneHitCooldown: FloatArray = FloatArray(HitZone.entries.size) { 0f }

    // Ragdoll state on KO / knockdown
    var isFallen: Boolean = false
    var isDead: Boolean = false
    var isYielded: Boolean = false
    var isDecapitated: Boolean = false
    var weaponArmSevered: Boolean = false
    var offHandArmSevered: Boolean = false
    var helmPoppedOff: Boolean = false
    var fallTimer: Float = 0f
    var deathTwitchTimer: Float = 0f
    var arterialSpurtTimer: Float = 0f
    var arterialSpurtPhase: Float = 0f
    var armStumpSpurtTimer: Float = 0f
    var offArmStumpSpurtTimer: Float = 0f
    var riposteTimer: Float = 0f
    var lastHitZone: HitZone = HitZone.TORSO
    var lastHitDirX: Float = 1f
    var standUpProgress: Float = 0f
    var standUpAnchorX: Float = startX
    var lastStandUpTapAge: Float = 99f
    var groanCooldown: Float = 0f
    var sufferGroanTimer: Float = 1.4f
    var bloodCoat: Float = 0f
    var hasDroppedWeapon: Boolean = false
    var hasDroppedShield: Boolean = false
    var airY: Float = 0f
    var respawnTimer: Float = 0f
    var spawnInvulnTimer: Float = 0f
    var dragonMountActive: Boolean = false
    val wounds: MutableList<BodyWound> = mutableListOf()

    // Living micro-recoil offsets per region so standing hits visibly snap the struck body part
    var recoilHeadX: Float = 0f
    var recoilHeadY: Float = 0f
    var recoilTorsoX: Float = 0f
    var recoilArmX: Float = 0f
    var recoilLegX: Float = 0f
    var voicePitch: Float = if (isPlayer) 1.0f else 0.92f

    var ragdollNodes: Array<RagdollNode> = Array(NodeIdx.COUNT) { idx ->
        val r = when (idx) {
            NodeIdx.HEAD -> 0.11f
            NodeIdx.PELVIS, NodeIdx.CHEST -> 0.09f
            NodeIdx.L_SHOULDER, NodeIdx.R_SHOULDER -> 0.065f
            else -> 0.055f
        }
        RagdollNode(startX, 1.0f, startX, 1.0f, radius = r)
    }
    val ragdollSticks: List<RagdollStick> = listOf(
        RagdollStick(NodeIdx.PELVIS, NodeIdx.CHEST, 0.44f),
        RagdollStick(NodeIdx.CHEST, NodeIdx.HEAD, 0.30f),
        RagdollStick(NodeIdx.CHEST, NodeIdx.L_SHOULDER, 0.13f),
        RagdollStick(NodeIdx.CHEST, NodeIdx.R_SHOULDER, 0.13f),
        RagdollStick(NodeIdx.L_SHOULDER, NodeIdx.R_SHOULDER, 0.22f),
        RagdollStick(NodeIdx.L_SHOULDER, NodeIdx.L_ELBOW, 0.28f),
        RagdollStick(NodeIdx.L_ELBOW, NodeIdx.L_HAND, 0.27f),
        RagdollStick(NodeIdx.R_SHOULDER, NodeIdx.R_ELBOW, 0.28f),
        RagdollStick(NodeIdx.R_ELBOW, NodeIdx.R_HAND, 0.27f),
        RagdollStick(NodeIdx.PELVIS, NodeIdx.L_KNEE, 0.42f),
        RagdollStick(NodeIdx.L_KNEE, NodeIdx.L_FOOT, 0.42f),
        RagdollStick(NodeIdx.PELVIS, NodeIdx.R_KNEE, 0.42f),
        RagdollStick(NodeIdx.R_KNEE, NodeIdx.R_FOOT, 0.42f),
    )

    // Motion trail samples
    val trail: MutableList<TrailSample> = mutableListOf()

    // Cached joint world positions for drawing & hitboxes (updated every step)
    var pelvisPos = Vec2(startX, 0.90f)
    var chestPos = Vec2(startX, 1.32f)
    var headPos = Vec2(startX, 1.62f)
    var neckPos = Vec2(startX, 1.46f)
    var frontShoulderPos = Vec2(startX + facingDir * 0.08f, 1.34f)
    var frontElbowPos = Vec2(startX + facingDir * 0.22f, 1.18f)
    var offHandPos = Vec2(startX - facingDir * 0.24f, 1.18f)
    var offElbowPos = Vec2(startX - facingDir * 0.14f, 1.24f)
    var frontKneePos = Vec2(startX + facingDir * 0.14f, 0.45f)
    var frontFootPos = Vec2(startX + facingDir * 0.22f, 0.0f)
    var backKneePos = Vec2(startX - facingDir * 0.14f, 0.45f)
    var backFootPos = Vec2(startX - facingDir * 0.22f, 0.0f)

    // Cape cloth simulation (4 points)
    val capePoints: Array<Vec2> = Array(4) { i -> Vec2(startX - facingDir * (0.08f * i), 1.34f - 0.18f * i) }
}

data class FighterControlInput(
    var moveX: Float = 0f,
    var handTargetX: Float = 0.36f,
    var handTargetY: Float = 1.22f,
    var bladeLocalAngle: Float = 0.56f,
    var wantsGuard: Boolean = false,
    var wantsHalfSword: Boolean = false,
    var triggerKick: Boolean = false,
    var isDraggingBlade: Boolean = false,
    var thrustBoost: Float = 0f,
)

sealed interface CombatSound {
    data object SteelClashHigh : CombatSound
    data object SteelClashLow : CombatSound
    data object PlateRicochet : CombatSound
    data object BluntCrunch : CombatSound
    data object FleshCut : CombatSound
    data object KickThud : CombatSound
    data object BodyFall : CombatSound
    data object ArmorClankHeavy : CombatSound
    data object CrowdCheer : CombatSound
    data object Whoosh : CombatSound
    data object GripShift : CombatSound
    data object PainGroanLight : CombatSound
    data object PainGroanHeavy : CombatSound
    data object PainGroanHelm : CombatSound
    data object DeathRattle : CombatSound
    data object EffortGrunt : CombatSound
    data object FleshGurgle : CombatSound
    data object BoneBreak : CombatSound
    data object CoinPurse : CombatSound
    data object DragonRoar : CombatSound
    data object DragonFire : CombatSound
}

enum class DragonPhase {
    INACTIVE,
    DESCENDING,
    HOVERING,
    WINDUP_FIRE,
    BREATHING_FIRE,
    SWOOP_MAUL,
    RECOVERING,
    DYING,
    SLAIN,
}

data class DragonWound(
    val ux: Float,
    val uy: Float,
    val angle: Float,
    val length: Float,
    val kind: WoundKind,
)

class DragonState {
    companion object {
        const val VISUAL_SCALE: Float = 1.92f
    }

    var phase: DragonPhase = DragonPhase.INACTIVE
    var x: Float = 0f
    var y: Float = 8.4f
    var vx: Float = 0f
    var vy: Float = 0f
    var facing: Float = -1f
    var hp: Float = 1f
    var maxHp: Float = 1f
    var phaseTimer: Float = 0f
    var wingPhase: Float = 0f
    var tailPhase: Float = 0f
    var jawOpen: Float = 0f
    var fireAngle: Float = -2.25f
    var fireSweepDir: Float = 1f
    var fireLength: Float = 9.2f
    var perchSide: Float = 1f
    var fireTargetX: Float = 0f
    var fireStartX: Float = 1.5f
    var fireEndX: Float = -2.5f
    var hitFlashTimer: Float = 0f
    var playerHitCooldown: Float = 0f
    var enemyHitCooldown: Float = 0f
    var fireDamageCooldownP: Float = 0f
    var fireDamageCooldownE: Float = 0f
    var maulHitCooldownP: Float = 0f
    var maulHitCooldownE: Float = 0f
    var maulLungeStarted: Boolean = false
    var jawBloodyTimer: Float = 0f
    var bleedDripTimer: Float = 0f
    var wingTornCount: Int = 0
    val wounds: MutableList<DragonWound> = ArrayList()
    var deathTimer: Float = 0f
    var fireSoundCooldown: Float = 0f
    var pendingBonusGold: Int = 0
    var hasSpawnedThisBout: Boolean = false
    var slainDuringBout: Boolean = false
    var pendingSpawnTimer: Float = -1f
    var truceEndTimer: Float = -1f
    var targetIsPlayer: Boolean = true
    var mountCooldown: Float = 0f
    var mountedByPlayer: Boolean? = null
    var mountTimer: Float = 0f
    var mountStartX: Float = 0f
    var mountReturnX: Float = 0f
    var mountHitApplied: Boolean = false
    var attackCycleCount: Int = 0
    var mountStage: Int = 0 // 0=none, 1=leap, 2=struggle, 3=plunge, 4=vault, 5=flung
    var mountGrip: Float = 0f
    var mountStabProgress: Float = 0f
    var mountSwayPhase: Float = 0f
    var mountBuckTimer: Float = 0f
    var mountBuckBurst: Float = 0f
    var flingStartX: Float = 0f
    var flingTargetX: Float = 0f
    var swayOffsetX: Float = 0f
    var swayOffsetY: Float = 0f
    var swayTiltDeg: Float = 0f

    val isActive: Boolean
        get() = phase != DragonPhase.INACTIVE && phase != DragonPhase.SLAIN

    val isTruceActive: Boolean
        get() = isActive && phase != DragonPhase.DYING

    val hpFraction: Float
        get() = if (maxHp <= 0.001f) 0f else (hp / maxHp).coerceIn(0f, 1f)

    fun reset() {
        phase = DragonPhase.INACTIVE
        x = 0f
        y = 8.4f
        vx = 0f
        vy = 0f
        facing = -1f
        hp = 1f
        maxHp = 1f
        phaseTimer = 0f
        wingPhase = 0f
        tailPhase = 0f
        jawOpen = 0f
        fireAngle = -2.25f
        fireSweepDir = 1f
        fireLength = 9.2f
        perchSide = 1f
        fireTargetX = 0f
        fireStartX = 1.5f
        fireEndX = -2.5f
        hitFlashTimer = 0f
        playerHitCooldown = 0f
        enemyHitCooldown = 0f
        fireDamageCooldownP = 0f
        fireDamageCooldownE = 0f
        maulHitCooldownP = 0f
        maulHitCooldownE = 0f
        maulLungeStarted = false
        jawBloodyTimer = 0f
        bleedDripTimer = 0f
        wingTornCount = 0
        wounds.clear()
        deathTimer = 0f
        fireSoundCooldown = 0f
        pendingBonusGold = 0
        hasSpawnedThisBout = false
        slainDuringBout = false
        pendingSpawnTimer = -1f
        truceEndTimer = -1f
        targetIsPlayer = true
        mountCooldown = 0f
        mountedByPlayer = null
        mountTimer = 0f
        mountStartX = 0f
        mountReturnX = 0f
        mountHitApplied = false
        attackCycleCount = 0
        mountStage = 0
        mountGrip = 0f
        mountStabProgress = 0f
        mountSwayPhase = 0f
        mountBuckTimer = 0f
        mountBuckBurst = 0f
        flingStartX = 0f
        flingTargetX = 0f
        swayOffsetX = 0f
        swayOffsetY = 0f
        swayTiltDeg = 0f
    }

    /** World position of dragon's jaw/snout origin for fire breath and head hitbox. */
    fun headPos(): Pair<Float, Float> {
        val bob = kotlin.math.sin(wingPhase * 0.9f) * 0.06f
        return (x + swayOffsetX + facing * (1.28f * VISUAL_SCALE)) to (y + swayOffsetY + bob + (0.28f * VISUAL_SCALE))
    }

    /** World position of dragon's exposed upper back/shoulders for the leap finisher. */
    fun backMountPos(): Pair<Float, Float> {
        val bob = kotlin.math.sin(wingPhase * 0.9f) * 0.06f
        return (x + swayOffsetX - facing * (0.14f * VISUAL_SCALE)) to (y + swayOffsetY + bob + (0.34f * VISUAL_SCALE))
    }

    /** World center of the dragon's muscular chest/torso. */
    fun bodyCenter(): Pair<Float, Float> = (x + swayOffsetX) to (y + swayOffsetY)
}

@Immutable
data class CheatState(
    val unlocked: Boolean = false,
    val godMode: Boolean = false,
    val oneHitKill: Boolean = false,
    val infiniteStamina: Boolean = false,
    val ironBalance: Boolean = false,
    val instantBehead: Boolean = false,
    val superGore: Boolean = false,
    val activeIds: Set<String> = emptySet(),
    val mods: ResolvedCheatMods = ResolvedCheatMods(),
) {
    val anyCombatActive: Boolean
        get() = godMode || oneHitKill || infiniteStamina || ironBalance || instantBehead || superGore || activeIds.isNotEmpty()

    val activeCount: Int
        get() = activeIds.size

    fun withActiveIds(nextIds: Set<String>): CheatState {
        val resolved = CheatCatalog.resolve(nextIds)
        return copy(
            activeIds = nextIds,
            mods = resolved,
            godMode = resolved.godMode,
            oneHitKill = resolved.oneHitKill,
            infiniteStamina = resolved.infiniteStamina,
            ironBalance = resolved.ironBalance,
            instantBehead = resolved.instantBehead,
            superGore = resolved.superGore,
        )
    }

    companion object {
        const val PASSWORD = "Kyuubi123"
    }
}

@Immutable
data class CombatHudState(
    val playerHp: Float = 1f,
    val playerStamina: Float = 1f,
    val playerBalance: Float = 1f,
    val playerBleeding: Boolean = false,
    val playerFallen: Boolean = false,
    val playerDead: Boolean = false,
    val playerStandUpProgress: Float = 0f,
    val playerGrip: GripMode = GripMode.STANDARD,
    val playerCanHalfSword: Boolean = true,
    val playerGuard: Boolean = false,
    val playerWeaponName: String = WeaponType.LONGSWORD.displayName,
    val playerTierTitle: String = ArmorTier.COMMONER.title,
    val playerName: String = "YOU",
    val isLocalPvp: Boolean = false,
    val isMultiplayer: Boolean = false,
    val isLocalHost: Boolean = true,
    val multiplayerRound: Int = 1,
    val enemyHp: Float = 1f,
    val enemyStamina: Float = 1f,
    val enemyBalance: Float = 1f,
    val enemyBleeding: Boolean = false,
    val enemyName: String = ArmorTier.PEASANT.opponentName,
    val enemyTierTitle: String = ArmorTier.PEASANT.title,
    val enemyWeaponName: String = WeaponType.BILLHOOK.displayName,
    val enemyGrip: GripMode = GripMode.STANDARD,
    val enemyFallen: Boolean = false,
    val enemyDead: Boolean = false,
    val enemyStandUpProgress: Float = 0f,
    val enemyCanHalfSword: Boolean = true,
    val enemyGuard: Boolean = false,
    val enemyKickReady: Boolean = true,
    val boutOutcome: BoutOutcome = BoutOutcome.NONE,
    val boutDurationSec: Float = 0f,
    val landedHits: Int = 0,
    val parries: Int = 0,
    val gapCrits: Int = 0,
    val isPaused: Boolean = false,
    val isTournamentMode: Boolean = true,
    val currentTierIndex: Int = 0,
    val enemyLevel: Int = 1,
    val isBossLevel: Boolean = false,
    val winStreak: Int = 0,
    val statusBanner: String = "",
    val kickReady: Boolean = true,
    val lastHitZone: HitZone? = null,
    val lastHitTime: Float = 0f,
    val goldReward: Int = 0,
    val cheatsActive: Boolean = false,
    val dragonActive: Boolean = false,
    val dragonHp: Float = 0f,
    val dragonPhase: DragonPhase = DragonPhase.INACTIVE,
    val dragonSlainBonus: Boolean = false,
    val dragonCanMount: Boolean = false,
    val dragonTurnedAway: Boolean = false,
    val dragonMounted: Boolean = false,
    val dragonMountStage: Int = 0,
    val dragonMountGrip: Float = 0f,
    val dragonMountStabProgress: Float = 0f,
    val localRespawnTimer: Float = 0f,
    val playerWeaponArmSevered: Boolean = false,
    val playerOffArmSevered: Boolean = false,
    val playerHasShield: Boolean = false,
    val enemyWeaponArmSevered: Boolean = false,
    val enemyOffArmSevered: Boolean = false,
    val enemyHasShield: Boolean = false,
) {
    val localFallen: Boolean get() = if (isLocalHost) playerFallen else enemyFallen
    val localDead: Boolean get() = if (isLocalHost) playerDead else enemyDead
    val localStandUpProgress: Float get() = if (isLocalHost) playerStandUpProgress else enemyStandUpProgress
    val localGrip: GripMode get() = if (isLocalHost) playerGrip else enemyGrip
    val localCanHalfSword: Boolean get() = if (isLocalHost) (playerCanHalfSword && !playerWeaponArmSevered && !playerOffArmSevered) else (enemyCanHalfSword && !enemyWeaponArmSevered && !enemyOffArmSevered)
    val localGuard: Boolean get() = if (isLocalHost) playerGuard else enemyGuard
    val localKickReady: Boolean get() = if (isLocalHost) kickReady else enemyKickReady
    val localWeaponArmSevered: Boolean get() = if (isLocalHost) playerWeaponArmSevered else enemyWeaponArmSevered
    val localOffArmSevered: Boolean get() = if (isLocalHost) playerOffArmSevered else enemyOffArmSevered
    val playerCanGuard: Boolean get() = !playerWeaponArmSevered || playerHasShield
    val enemyCanGuard: Boolean get() = !enemyWeaponArmSevered || enemyHasShield
    val localCanGuard: Boolean get() = if (isLocalHost) playerCanGuard else enemyCanGuard
}

@Immutable
enum class QualityLevel(
    val label: String,
    val shortLabel: String,
) {
    NONE("None", "None"),
    LOW("Low", "Low"),
    MEDIUM("Medium", "Med"),
    HIGH("High", "High"),
    ULTRA_HIGH("Ultra High", "Ultra"),
}

@Immutable
data class ProgressState(
    val highestUnlockedTier: Int = 0,
    val highestLevelReached: Int = 1,
    val bestLevelCleared: Int = 0,
    val bestStreak: Int = 0,
    val totalVictories: Int = 0,
    val totalGapCrits: Int = 0,
    val gold: Int = 120,
    val ownedWeapons: Set<String> = setOf(WeaponType.LONGSWORD.name),
    val selectedWeapon: WeaponType = WeaponType.LONGSWORD,
    val selectedPlayerTier: ArmorTier = ArmorTier.PEASANT,
    val selectedHelmet: HelmetPiece = HelmetPiece.BARE_COIF,
    val selectedChestplate: ChestplatePiece = ChestplatePiece.LINEN_SHIRT,
    val selectedLeggings: LeggingsPiece = LeggingsPiece.WOOL_HOSE,
    val selectedFootings: FootingsPiece = FootingsPiece.WRAPPED_BOOTS,
    val muted: Boolean = false,
    val goreQuality: QualityLevel = QualityLevel.HIGH,
    val effectsQuality: QualityLevel = QualityLevel.HIGH,
    val detailsQuality: QualityLevel = QualityLevel.HIGH,
    val uiScale: Float = 0.75f,
    val masterVolume: Float = 1.0f,
    val vocalsEnabled: Boolean = true,
    val hapticsEnabled: Boolean = true,
    val screenShake: Float = 1.0f,
    val hitStopEnabled: Boolean = true,
    val bladeSensitivity: Float = 1.0f,
    val leftHandedControls: Boolean = false,
    val showControlHints: Boolean = true,
    val showCombatCallouts: Boolean = true,
    val performanceEnhancer: Boolean = false,
    val upgradeArmor: Int = 1,          // 1 - 50
    val upgradeWeaponDamage: Int = 1,    // 1 - 35
    val upgradeHealing: Int = 0,         // 0 - 5
    val upgradeHaste: Int = 1,           // 1 - 5
    val upgradeCrit: Int = 1,            // 1 - 25
    val upgradeStamina: Int = 1,         // 1 - 20
    val upgradeParry: Int = 1,           // 1 - 15
    val upgradeShield: Int = 0,          // 0 - 15
    val upgradeGoldFind: Int = 1,        // 1 - 10
    val upgradeLifesteal: Int = 0,       // 0 - 10
) {
    fun isWeaponOwned(weapon: WeaponType): Boolean =
        weapon == WeaponType.LONGSWORD || ownedWeapons.contains(weapon.name)

    val armorLoadout: ArmorLoadout
        get() = ArmorLoadout(
            helmet = selectedHelmet,
            chestplate = selectedChestplate,
            leggings = selectedLeggings,
            footings = selectedFootings,
        )
}
