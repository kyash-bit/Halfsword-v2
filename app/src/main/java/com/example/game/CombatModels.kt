package com.example.game

import androidx.compose.runtime.Immutable

enum class ScreenRoute {
    TITLE,
    ARMORY,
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

enum class WeaponVisual {
    STRAIGHT_SWORD,
    CURVED_MESSER,
    FALCHION,
    ESTOC,
    GREATSWORD,
    DAGGER,
    MACE,
    WAR_HAMMER,
    BATTLE_AXE,
    SPEAR,
    BILLHOOK,
    HALBERD,
    POLEAXE,
}

enum class WeaponType(
    val displayName: String,
    val shortDesc: String,
    val visual: WeaponVisual,
    val totalLength: Float,
    val gripHandleLength: Float,
    val bladeStartFrac: Float,
    val halfSwordGripFrac: Float,
    val mass: Float,
    val cutDamage: Float,
    val thrustDamage: Float,
    val bluntDamage: Float,
    val armorPen: Float,
    val canHalfSword: Boolean,
    val isTwoHandedStandard: Boolean,
    val hasShield: Boolean,
    val shieldRadius: Float,
    val bladeThickness: Float,
    val staminaCost: Float,
    val ratingReach: Int,
    val ratingArmorPen: Int,
    val ratingSpeed: Int,
) {
    LONGSWORD(
        displayName = "Longsword",
        shortDesc = "Versatile knightly blade. One-hand sweep or half-sword thrust.",
        visual = WeaponVisual.STRAIGHT_SWORD,
        totalLength = 1.40f,
        gripHandleLength = 0.28f,
        bladeStartFrac = 0.22f,
        halfSwordGripFrac = 0.54f,
        mass = 1.45f,
        cutDamage = 0.30f,
        thrustDamage = 0.36f,
        bluntDamage = 0.14f,
        armorPen = 0.38f,
        canHalfSword = true,
        isTwoHandedStandard = false,
        hasShield = false,
        shieldRadius = 0f,
        bladeThickness = 0.044f,
        staminaCost = 0.08f,
        ratingReach = 4,
        ratingArmorPen = 4,
        ratingSpeed = 4,
    ),
    ARMING_SWORD_SHIELD(
        displayName = "Arming Sword & Heater",
        shortDesc = "Classic knight's sidearm paired with heraldic heater shield.",
        visual = WeaponVisual.STRAIGHT_SWORD,
        totalLength = 1.06f,
        gripHandleLength = 0.19f,
        bladeStartFrac = 0.18f,
        halfSwordGripFrac = 0.50f,
        mass = 1.20f,
        cutDamage = 0.29f,
        thrustDamage = 0.31f,
        bluntDamage = 0.12f,
        armorPen = 0.30f,
        canHalfSword = false,
        isTwoHandedStandard = false,
        hasShield = true,
        shieldRadius = 0.25f,
        bladeThickness = 0.046f,
        staminaCost = 0.07f,
        ratingReach = 3,
        ratingArmorPen = 3,
        ratingSpeed = 5,
    ),
    FALCHION_BUCKLER(
        displayName = "Falchion & Buckler",
        shortDesc = "Heavy cleaving edge paired with iron buckler.",
        visual = WeaponVisual.FALCHION,
        totalLength = 0.98f,
        gripHandleLength = 0.18f,
        bladeStartFrac = 0.20f,
        halfSwordGripFrac = 0.50f,
        mass = 1.30f,
        cutDamage = 0.38f,
        thrustDamage = 0.17f,
        bluntDamage = 0.19f,
        armorPen = 0.22f,
        canHalfSword = false,
        isTwoHandedStandard = false,
        hasShield = true,
        shieldRadius = 0.21f,
        bladeThickness = 0.068f,
        staminaCost = 0.08f,
        ratingReach = 2,
        ratingArmorPen = 2,
        ratingSpeed = 5,
    ),
    KRIEGSMESSER(
        displayName = "Kriegsmesser",
        shortDesc = "Curved German war blade built for brutal draw cuts.",
        visual = WeaponVisual.CURVED_MESSER,
        totalLength = 1.34f,
        gripHandleLength = 0.24f,
        bladeStartFrac = 0.20f,
        halfSwordGripFrac = 0.52f,
        mass = 1.48f,
        cutDamage = 0.42f,
        thrustDamage = 0.24f,
        bluntDamage = 0.18f,
        armorPen = 0.28f,
        canHalfSword = true,
        isTwoHandedStandard = false,
        hasShield = false,
        shieldRadius = 0f,
        bladeThickness = 0.056f,
        staminaCost = 0.09f,
        ratingReach = 4,
        ratingArmorPen = 3,
        ratingSpeed = 4,
    ),
    ESTOC(
        displayName = "Estoc",
        shortDesc = "Rigid spike sword engineered to pierce plate gaps.",
        visual = WeaponVisual.ESTOC,
        totalLength = 1.36f,
        gripHandleLength = 0.26f,
        bladeStartFrac = 0.20f,
        halfSwordGripFrac = 0.54f,
        mass = 1.38f,
        cutDamage = 0.12f,
        thrustDamage = 0.46f,
        bluntDamage = 0.10f,
        armorPen = 0.78f,
        canHalfSword = true,
        isTwoHandedStandard = false,
        hasShield = false,
        shieldRadius = 0f,
        bladeThickness = 0.032f,
        staminaCost = 0.07f,
        ratingReach = 4,
        ratingArmorPen = 5,
        ratingSpeed = 4,
    ),
    WAR_MACE(
        displayName = "Mace & Shield",
        shortDesc = "Flanged steel crushes armor & shatters balance.",
        visual = WeaponVisual.MACE,
        totalLength = 0.94f,
        gripHandleLength = 0.22f,
        bladeStartFrac = 0.68f,
        halfSwordGripFrac = 0.50f,
        mass = 1.75f,
        cutDamage = 0.10f,
        thrustDamage = 0.12f,
        bluntDamage = 0.44f,
        armorPen = 0.72f,
        canHalfSword = false,
        isTwoHandedStandard = false,
        hasShield = true,
        shieldRadius = 0.25f,
        bladeThickness = 0.088f,
        staminaCost = 0.10f,
        ratingReach = 2,
        ratingArmorPen = 5,
        ratingSpeed = 3,
    ),
    WAR_HAMMER(
        displayName = "War Hammer",
        shortDesc = "Crushing hammer face & armor-punching crow beak.",
        visual = WeaponVisual.WAR_HAMMER,
        totalLength = 1.02f,
        gripHandleLength = 0.24f,
        bladeStartFrac = 0.68f,
        halfSwordGripFrac = 0.50f,
        mass = 1.65f,
        cutDamage = 0.14f,
        thrustDamage = 0.26f,
        bluntDamage = 0.48f,
        armorPen = 0.80f,
        canHalfSword = false,
        isTwoHandedStandard = false,
        hasShield = false,
        shieldRadius = 0f,
        bladeThickness = 0.076f,
        staminaCost = 0.09f,
        ratingReach = 2,
        ratingArmorPen = 5,
        ratingSpeed = 4,
    ),
    BATTLE_AXE(
        displayName = "Battle Axe",
        shortDesc = "Bearded crescent head delivers ferocious chopping arcs.",
        visual = WeaponVisual.BATTLE_AXE,
        totalLength = 1.08f,
        gripHandleLength = 0.26f,
        bladeStartFrac = 0.66f,
        halfSwordGripFrac = 0.50f,
        mass = 1.70f,
        cutDamage = 0.42f,
        thrustDamage = 0.14f,
        bluntDamage = 0.30f,
        armorPen = 0.48f,
        canHalfSword = false,
        isTwoHandedStandard = false,
        hasShield = false,
        shieldRadius = 0f,
        bladeThickness = 0.064f,
        staminaCost = 0.10f,
        ratingReach = 3,
        ratingArmorPen = 4,
        ratingSpeed = 3,
    ),
    BILLHOOK(
        displayName = "Billhook",
        shortDesc = "Peasant polearm with curved hook & pike tip.",
        visual = WeaponVisual.BILLHOOK,
        totalLength = 1.74f,
        gripHandleLength = 0.62f,
        bladeStartFrac = 0.68f,
        halfSwordGripFrac = 0.44f,
        mass = 2.05f,
        cutDamage = 0.34f,
        thrustDamage = 0.30f,
        bluntDamage = 0.22f,
        armorPen = 0.46f,
        canHalfSword = true,
        isTwoHandedStandard = true,
        hasShield = false,
        shieldRadius = 0f,
        bladeThickness = 0.048f,
        staminaCost = 0.11f,
        ratingReach = 5,
        ratingArmorPen = 4,
        ratingSpeed = 3,
    ),
    BOAR_SPEAR(
        displayName = "Boar Spear",
        shortDesc = "Fast winged thrusting spear to keep foes at bay.",
        visual = WeaponVisual.SPEAR,
        totalLength = 1.92f,
        gripHandleLength = 0.72f,
        bladeStartFrac = 0.76f,
        halfSwordGripFrac = 0.46f,
        mass = 1.70f,
        cutDamage = 0.18f,
        thrustDamage = 0.44f,
        bluntDamage = 0.14f,
        armorPen = 0.62f,
        canHalfSword = true,
        isTwoHandedStandard = true,
        hasShield = false,
        shieldRadius = 0f,
        bladeThickness = 0.042f,
        staminaCost = 0.09f,
        ratingReach = 5,
        ratingArmorPen = 4,
        ratingSpeed = 4,
    ),
    HALBERD(
        displayName = "Halberd",
        shortDesc = "Long Swiss polearm combining axe, spike & hook.",
        visual = WeaponVisual.HALBERD,
        totalLength = 1.96f,
        gripHandleLength = 0.70f,
        bladeStartFrac = 0.72f,
        halfSwordGripFrac = 0.44f,
        mass = 2.50f,
        cutDamage = 0.38f,
        thrustDamage = 0.36f,
        bluntDamage = 0.28f,
        armorPen = 0.64f,
        canHalfSword = true,
        isTwoHandedStandard = true,
        hasShield = false,
        shieldRadius = 0f,
        bladeThickness = 0.052f,
        staminaCost = 0.13f,
        ratingReach = 5,
        ratingArmorPen = 5,
        ratingSpeed = 2,
    ),
    POLEAXE(
        displayName = "Poleaxe",
        shortDesc = "Reach weapon built to crack gothic plate.",
        visual = WeaponVisual.POLEAXE,
        totalLength = 1.82f,
        gripHandleLength = 0.65f,
        bladeStartFrac = 0.72f,
        halfSwordGripFrac = 0.44f,
        mass = 2.35f,
        cutDamage = 0.32f,
        thrustDamage = 0.30f,
        bluntDamage = 0.38f,
        armorPen = 0.72f,
        canHalfSword = true,
        isTwoHandedStandard = true,
        hasShield = false,
        shieldRadius = 0f,
        bladeThickness = 0.050f,
        staminaCost = 0.12f,
        ratingReach = 5,
        ratingArmorPen = 5,
        ratingSpeed = 2,
    ),
    GREATSWORD(
        displayName = "Zweihander",
        shortDesc = "Monstrous reach & momentum. Brutal half-sword.",
        visual = WeaponVisual.GREATSWORD,
        totalLength = 1.72f,
        gripHandleLength = 0.38f,
        bladeStartFrac = 0.24f,
        halfSwordGripFrac = 0.52f,
        mass = 2.55f,
        cutDamage = 0.44f,
        thrustDamage = 0.40f,
        bluntDamage = 0.26f,
        armorPen = 0.44f,
        canHalfSword = true,
        isTwoHandedStandard = true,
        hasShield = false,
        shieldRadius = 0f,
        bladeThickness = 0.056f,
        staminaCost = 0.13f,
        ratingReach = 5,
        ratingArmorPen = 4,
        ratingSpeed = 2,
    ),
    RONDEL_DAGGER(
        displayName = "Rondel Dagger",
        shortDesc = "Close-quarters visor & throat killer.",
        visual = WeaponVisual.DAGGER,
        totalLength = 0.58f,
        gripHandleLength = 0.16f,
        bladeStartFrac = 0.28f,
        halfSwordGripFrac = 0.52f,
        mass = 0.55f,
        cutDamage = 0.15f,
        thrustDamage = 0.45f,
        bluntDamage = 0.06f,
        armorPen = 0.88f,
        canHalfSword = false,
        isTwoHandedStandard = false,
        hasShield = false,
        shieldRadius = 0f,
        bladeThickness = 0.028f,
        staminaCost = 0.05f,
        ratingReach = 1,
        ratingArmorPen = 5,
        ratingSpeed = 5,
    ),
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
    const val COUNT = 12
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

data class BloodDecal(
    val x: Float,
    val radiusX: Float,
    val radiusY: Float,
    val alpha: Float,
    val isMud: Boolean = false,
)

enum class ParticleKind {
    SPARK,
    BLOOD,
    FLESH_CHUNK,
    DUST,
    WOOD,
    SHOCK_RING,
}

data class Particle(
    var x: Float,
    var y: Float,
    var vx: Float,
    var vy: Float,
    var life: Float,
    val maxLife: Float,
    val size: Float,
    val kind: ParticleKind,
    val colorHex: Long,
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
) {
    val displayName: String get() = enemyProfile?.name ?: tier.opponentName
    val rankTitle: String get() = enemyProfile?.rankTitle ?: tier.title
    val tunicColorHex: Long get() = enemyProfile?.tunicColorHex ?: tier.tunicColorHex
    val metalTintHex: Long get() = enemyProfile?.metalTintHex ?: tier.metalTintHex
    val hpScale: Float get() = enemyProfile?.hpScale ?: 1f
    val damageScale: Float get() = enemyProfile?.damageScale ?: 1f
    val poiseScale: Float get() = enemyProfile?.poiseScale ?: 1f
    val aiAggression: Float get() = enemyProfile?.aiAggression ?: tier.aiAggression
    val aiDefense: Float get() = enemyProfile?.aiDefense ?: tier.aiDefense
    val aiHalfSwordSkill: Float get() = enemyProfile?.aiHalfSwordSkill ?: tier.aiHalfSwordSkill
    val aiReactionScale: Float get() = enemyProfile?.aiReactionScale ?: 1f
    val level: Int get() = enemyProfile?.level ?: tier.tierNumber
    val isBoss: Boolean get() = enemyProfile?.isBoss ?: false

    fun armorFor(zone: HitZone): Float {
        val bonus = enemyProfile?.armorBonus ?: 0f
        return (tier.protectionFor(zone) + bonus).coerceIn(0f, 0.92f)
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
    var fallTimer: Float = 0f
    var standUpProgress: Float = 0f
    var lastStandUpTapAge: Float = 99f
    var bloodCoat: Float = 0f
    var hasDroppedWeapon: Boolean = false
    var ragdollNodes: Array<RagdollNode> = Array(NodeIdx.COUNT) { RagdollNode(startX, 1.0f, startX, 1.0f) }
    val ragdollSticks: List<RagdollStick> = listOf(
        RagdollStick(NodeIdx.PELVIS, NodeIdx.CHEST, 0.44f),
        RagdollStick(NodeIdx.CHEST, NodeIdx.HEAD, 0.30f),
        RagdollStick(NodeIdx.CHEST, NodeIdx.L_SHOULDER, 0.14f),
        RagdollStick(NodeIdx.L_SHOULDER, NodeIdx.L_ELBOW, 0.28f),
        RagdollStick(NodeIdx.L_ELBOW, NodeIdx.L_HAND, 0.27f),
        RagdollStick(NodeIdx.CHEST, NodeIdx.R_ELBOW, 0.30f),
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
    data object CrowdCheer : CombatSound
    data object Whoosh : CombatSound
    data object GripShift : CombatSound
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
    val enemyHp: Float = 1f,
    val enemyStamina: Float = 1f,
    val enemyBalance: Float = 1f,
    val enemyBleeding: Boolean = false,
    val enemyName: String = ArmorTier.PEASANT.opponentName,
    val enemyTierTitle: String = ArmorTier.PEASANT.title,
    val enemyWeaponName: String = WeaponType.BILLHOOK.displayName,
    val enemyGrip: GripMode = GripMode.STANDARD,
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
)

@Immutable
data class ProgressState(
    val highestUnlockedTier: Int = 0,
    val highestLevelReached: Int = 1,
    val bestLevelCleared: Int = 0,
    val bestStreak: Int = 0,
    val totalVictories: Int = 0,
    val totalGapCrits: Int = 0,
    val selectedWeapon: WeaponType = WeaponType.LONGSWORD,
    val selectedPlayerTier: ArmorTier = ArmorTier.PEASANT,
    val muted: Boolean = false,
)
