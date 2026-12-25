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
        private const val MAX_PARTICLES = 180
        private const val MAX_BLOOD_DECALS = 90
        private const val MAX_TRAIL_SAMPLES = 9
    }

    lateinit var player: Fighter
    lateinit var enemy: Fighter

    val particles = ArrayList<Particle>(MAX_PARTICLES)
    val bloodDecals = ArrayList<BloodDecal>(MAX_BLOOD_DECALS)
    val callouts = ArrayList<FloatingCallout>(24)
    val droppedWeapons = ArrayList<DroppedWeapon>(4)

    var hitStopTimer = 0f
    var shakeIntensity = 0f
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
    private val aiDuelist = AiDuelist()
    private val rng = Random(System.nanoTime())

    fun startBout(
        playerTier: ArmorTier,
        playerWeapon: WeaponType,
        enemyTier: ArmorTier,
        enemyWeapon: WeaponType,
        enemyProfile: EnemyProfile? = null,
    ) {
        player = Fighter(isPlayer = true, tier = playerTier, weapon = playerWeapon, startX = -1.35f, facingDir = 1f)
        enemy = Fighter(
            isPlayer = false,
            tier = enemyTier,
            weapon = enemyWeapon,
            startX = 1.35f,
            facingDir = -1f,
            enemyProfile = enemyProfile,
        )

        particles.clear()
        bloodDecals.clear()
        callouts.clear()
        droppedWeapons.clear()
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

        updateDerivedPose(player, 0f)
        updateDerivedPose(enemy, 0f)
    }

    fun stepFrame(deltaSeconds: Float, playerInput: FighterControlInput) {
        val dtClamped = deltaSeconds.coerceIn(0f, 0.05f)
        accumulator += dtClamped

        // Camera shake decay runs even during hit-stop for visceral punch
        if (shakeIntensity > 0.001f) {
            shakeX = (rng.nextFloat() * 2f - 1f) * shakeIntensity
            shakeY = (rng.nextFloat() * 2f - 1f) * shakeIntensity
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

        while (accumulator >= FIXED_DT) {
            accumulator -= FIXED_DT
            if (hitStopTimer > 0f) {
                hitStopTimer -= FIXED_DT
                updateParticlesAndEffects(FIXED_DT * 0.25f)
            } else {
                stepPhysics(FIXED_DT, playerInput)
            }
        }

        updateCamera(dtClamped)
    }

    private fun stepPhysics(dt: Float, playerInput: FighterControlInput) {
        if (outcome == BoutOutcome.NONE) {
            boutTime += dt
        }

        val enemyInput = aiDuelist.computeInput(enemy, player, dt, boutTime)

        updateFighterCore(player, playerInput, dt)
        updateFighterCore(enemy, enemyInput, dt)

        // Square off facing automatically when upright and close
        if (!player.isFallen && !enemy.isFallen) {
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
            if (!player.isFallen && !enemy.isFallen) {
                resolveWeaponVsWeapon(dt)
                resolveWeaponVsShield(player, enemy)
                resolveWeaponVsShield(enemy, player)
                resolveKickHit(player, enemy)
                resolveKickHit(enemy, player)
            }
            if (!player.isFallen) {
                resolveWeaponVsBody(player, enemy)
            }
            if (!enemy.isFallen) {
                resolveWeaponVsBody(enemy, player)
            }
            checkBoutOutcome()
        } else {
            // Keep falling fighters animating & let dust/blood settle
            if (player.isFallen) stepRagdoll(player, dt)
            if (enemy.isFallen) stepRagdoll(enemy, dt)
        }

        updateDroppedWeapons(dt)
        updateParticlesAndEffects(dt)
        updateCape(player, dt)
        updateCape(enemy, dt)
    }

    private fun updateFighterCore(f: Fighter, input: FighterControlInput, dt: Float) {
        if (f.parryCooldown > 0f) f.parryCooldown -= dt
        if (f.kickCooldown > 0f) f.kickCooldown -= dt
        if (f.whooshCooldown > 0f) f.whooshCooldown -= dt
        if (f.stunTimer > 0f) f.stunTimer -= dt
        if (f.hitFlashTimer > 0f) f.hitFlashTimer -= dt

        for (i in f.zoneHitCooldown.indices) {
            if (f.zoneHitCooldown[i] > 0f) f.zoneHitCooldown[i] -= dt
        }

        // Decay trail
        val trailIter = f.trail.iterator()
        while (trailIter.hasNext()) {
            val s = trailIter.next()
            s.life -= dt
            if (s.life <= 0f) trailIter.remove()
        }

        if (f.isFallen) {
            f.fallTimer += dt
            if (!f.hasDroppedWeapon) {
                dropWeapon(f)
            }
            if (outcome == BoutOutcome.NONE) {
                stepRagdoll(f, dt)
            }
            return
        }

        // Bleed over time
        if (f.bleedRate > 0f) {
            f.hp = max(0f, f.hp - f.bleedRate * dt)
            f.bloodDripTimer -= dt
            if (f.bloodDripTimer <= 0f) {
                f.bloodDripTimer = (0.28f / (0.6f + f.bleedRate * 20f)).coerceIn(0.08f, 0.35f)
                spawnParticle(
                    x = f.chestPos.x + (rng.nextFloat() - 0.5f) * 0.16f,
                    y = f.chestPos.y - 0.1f,
                    vx = (rng.nextFloat() - 0.5f) * 0.35f,
                    vy = -0.3f,
                    life = 0.55f,
                    size = 0.025f + rng.nextFloat() * 0.02f,
                    kind = ParticleKind.BLOOD,
                    colorHex = 0xFF9C1814,
                )
            }
        }

        // Grip switching (only allowed for weapons supporting half-sword)
        val desiredGrip = if (input.wantsHalfSword && f.weapon.canHalfSword) GripMode.HALF_SWORD else GripMode.STANDARD
        if (desiredGrip != f.gripMode) {
            f.gripMode = desiredGrip
            soundQueue.add(CombatSound.GripShift)
            if (f.isPlayer) {
                addCallout(
                    text = if (desiredGrip == GripMode.HALF_SWORD) "HALF-SWORD" else "STANDARD",
                    x = f.x,
                    y = f.headPos.y + 0.25f,
                    colorHex = 0xFFE5C57B,
                    isCritical = false,
                )
            }
        }
        f.guardHold = input.wantsGuard

        // Kick activation
        if (input.triggerKick && f.kickCooldown <= 0f && f.kickTimer <= 0f && f.stunTimer <= 0f && f.stamina > 0.14f) {
            f.kickTimer = 0.34f
            f.kickCooldown = 0.95f
            f.kickHitApplied = false
            f.stamina = max(0f, f.stamina - 0.14f)
            f.vx += f.facing * 1.45f
            spawnDustBurst(f.x - f.facing * 0.15f, 0.05f, 4)
        }
        if (f.kickTimer > 0f) {
            f.kickTimer = max(0f, f.kickTimer - dt)
        }

        // Stamina & balance recovery
        val weight = f.tier.weightMultiplier
        val legDamagePenalty = 1f - (1f - f.zoneHp[HitZone.LEGS.ordinal]) * 0.5f
        val staminaRegen = if (input.isDraggingBlade || f.guardHold) 0.09f else 0.22f
        f.stamina = (f.stamina + staminaRegen * dt / weight).coerceIn(0f, 1f)
        val balanceRegen = if (f.stunTimer > 0f) 0.08f else 0.28f * legDamagePenalty
        f.balance = (f.balance + balanceRegen * dt).coerceIn(0f, 1f)

        // Footwork movement physics
        val movePower = (if (f.stunTimer > 0f) 0.35f else 1f) * legDamagePenalty / sqrt(weight)
        val maxSpeed = 2.65f * movePower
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
        val halfSwordBonus = if (f.gripMode == GripMode.HALF_SWORD) 1.50f else 1.0f
        val armDamagePenalty = 1f - (1f - f.zoneHp[HitZone.ARMS.ordinal]) * 0.35f
        val stunScale = if (f.stunTimer > 0f) 0.42f else 1f
        val massInv = (1.45f / f.weapon.mass).coerceIn(0.62f, 1.85f)

        val desiredHandXLocal = if (f.guardHold) {
            if (f.gripMode == GripMode.HALF_SWORD) 0.44f else 0.36f
        } else {
            input.handTargetX.coerceIn(-0.08f, 0.72f) + input.thrustBoost * 0.24f
        }
        val desiredHandYLocal = if (f.guardHold) {
            1.30f
        } else {
            input.handTargetY.coerceIn(0.58f, 1.92f)
        }
        val desiredWorldHandX = f.x + f.facing * desiredHandXLocal
        val desiredWorldHandY = desiredHandYLocal - f.crouch

        val handStiffness = (240f * massInv * armDamagePenalty * stunScale).coerceIn(75f, 360f)
        val handDamping = 21.0f * sqrt(massInv)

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
        val rotStiffness = (280f * massInv * halfSwordBonus * armDamagePenalty * stunScale).coerceIn(85f, 440f)
        val rotDamping = 19.5f * sqrt(massInv * halfSwordBonus)

        f.bladeAngVel += (angDiff * rotStiffness - f.bladeAngVel * rotDamping) * dt
        f.bladeAngVel = f.bladeAngVel.coerceIn(-28f, 28f)
        f.bladeAngle = normalizeAngle(f.bladeAngle + f.bladeAngVel * dt)

        // Drain slight stamina on rapid weapon acceleration
        val speedTip = sqrt(f.tipVx * f.tipVx + f.tipVy * f.tipVy)
        if (speedTip > 5.8f) {
            f.stamina = max(0f, f.stamina - f.weapon.staminaCost * dt * 2.1f)
            if (f.whooshCooldown <= 0f) {
                f.whooshCooldown = 0.26f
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
            f.frontShoulderPos.set(f.chestPos.x + f.facing * 0.08f, f.chestPos.y + 0.02f)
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

        val hipBob = abs(sin(f.gaitPhase)) * 0.035f
        val pelvisY = 0.88f - f.crouch + hipBob
        val sinLean = sin(f.leanAngle) * f.facing
        val cosLean = cos(f.leanAngle)

        f.pelvisPos.set(f.x, pelvisY)
        f.chestPos.set(f.x + sinLean * 0.44f, pelvisY + cosLean * 0.44f)
        f.neckPos.set(f.chestPos.x + sinLean * 0.16f, f.chestPos.y + cosLean * 0.16f)
        f.headPos.set(f.chestPos.x + sinLean * 0.31f, f.chestPos.y + cosLean * 0.31f)
        f.frontShoulderPos.set(f.chestPos.x + f.facing * 0.06f, f.chestPos.y + 0.02f)

        // Procedural stride feet & IK knees
        val stride = sin(f.gaitPhase) * 0.28f
        val frontFootLift = max(0f, cos(f.gaitPhase)) * 0.09f
        val backFootLift = max(0f, -cos(f.gaitPhase)) * 0.09f

        if (f.kickTimer > 0f) {
            val kickFrac = sin((1f - f.kickTimer / 0.34f) * PI.toFloat())
            f.frontFootPos.set(f.pelvisPos.x + f.facing * (0.24f + kickFrac * 0.72f), 0.12f + kickFrac * 0.86f)
            f.frontKneePos.set(f.pelvisPos.x + f.facing * (0.18f + kickFrac * 0.40f), 0.56f + kickFrac * 0.38f)
        } else {
            f.frontFootPos.set(f.x + f.facing * (0.20f + stride), frontFootLift)
            f.frontKneePos.set(
                (f.pelvisPos.x + f.frontFootPos.x) * 0.5f + f.facing * 0.09f,
                (f.pelvisPos.y + f.frontFootPos.y) * 0.5f + 0.05f,
            )
        }
        f.backFootPos.set(f.x - f.facing * (0.20f + stride), backFootLift)
        f.backKneePos.set(
            (f.pelvisPos.x + f.backFootPos.x) * 0.5f + f.facing * 0.06f,
            (f.pelvisPos.y + f.backFootPos.y) * 0.5f + 0.04f,
        )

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

        // IK elbow for front sword arm
        solveTwoBoneElbow(f.frontShoulderPos.x, f.frontShoulderPos.y, f.handX, f.handY, -f.facing, f.frontElbowPos)

        // Off-hand holds shield, grips pommel ONLY for Half-Sword or true two-handed polearms/greatsword,
        // otherwise swings back naturally as a fencer's counterbalance arm!
        if (f.weapon.hasShield) {
            val shieldTargetX = f.chestPos.x + f.facing * (if (f.guardHold) 0.42f else 0.34f)
            val shieldTargetY = f.chestPos.y + (if (f.guardHold) 0.08f else -0.04f)
            f.shieldX = shieldTargetX
            f.shieldY = shieldTargetY
            f.offHandPos.set(shieldTargetX, shieldTargetY)
        } else if (f.gripMode == GripMode.HALF_SWORD) {
            // Front hand grips mid-blade, rear hand locks pommel for precision thrust leverage
            f.offHandPos.set(f.pommelX + cosA * 0.14f, f.pommelY + sinA * 0.14f)
        } else if (f.weapon.isTwoHandedStandard) {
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
        val isHoldingWeaponWithOffHand = !f.weapon.hasShield && (f.gripMode == GripMode.HALF_SWORD || f.weapon.isTwoHandedStandard)
        val offElbowBend = if (isHoldingWeaponWithOffHand) -f.facing else f.facing
        solveTwoBoneElbow(f.chestPos.x - f.facing * 0.08f, f.chestPos.y, f.offHandPos.x, f.offHandPos.y, offElbowBend, f.offElbowPos)

        // Add swing motion trail ribbon when moving swiftly
        val tipSpeed = sqrt(f.tipVx * f.tipVx + f.tipVy * f.tipVy)
        if (tipSpeed > 2.6f && dt > 0f) {
            if (f.trail.size >= MAX_TRAIL_SAMPLES) {
                f.trail.removeAt(0)
            }
            val midX = (f.bladeStartX + f.tipX) * 0.5f
            val midY = (f.bladeStartY + f.tipY) * 0.5f
            f.trail.add(TrailSample(f.tipX, f.tipY, midX, midY, 0.11f))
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

    private fun resolveWeaponVsWeapon(dt: Float) {
        if (player.parryCooldown > 0f && enemy.parryCooldown > 0f) return
        val res = segmentClosestPoints(
            player.bladeStartX, player.bladeStartY, player.tipX, player.tipY,
            enemy.bladeStartX, enemy.bladeStartY, enemy.tipX, enemy.tipY,
        )
        if (res.dist < 0.085f) {
            val relVx = player.tipVx - enemy.tipVx
            val relVy = player.tipVy - enemy.tipVy
            val relSpeed = sqrt(relVx * relVx + relVy * relVy)
            val contactX = (res.p1x + res.p2x) * 0.5f
            val contactY = (res.p1y + res.p2y) * 0.5f

            // Opposing push-out & rebound impulse
            val dx = res.p1x - res.p2x
            val dy = res.p1y - res.p2y
            val d = max(0.001f, res.dist)
            val nx = dx / d
            val ny = dy / d

            val pMass = player.weapon.mass * (if (player.gripMode == GripMode.HALF_SWORD) 1.35f else 1f)
            val eMass = enemy.weapon.mass * (if (enemy.gripMode == GripMode.HALF_SWORD) 1.35f else 1f)
            val totalMass = pMass + eMass

            val impulse = (1.6f + relSpeed * 0.55f).coerceIn(1.5f, 8.5f)
            player.bladeAngVel += (eMass / totalMass) * impulse * (if (ny >= 0f) 1.6f else -1.6f)
            enemy.bladeAngVel -= (pMass / totalMass) * impulse * (if (ny >= 0f) 1.6f else -1.6f)
            player.handVx += nx * impulse * 0.35f
            enemy.handVx -= nx * impulse * 0.35f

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
                }
                player.balance = max(0f, player.balance - 0.04f * (eMass / pMass))
                enemy.balance = max(0f, enemy.balance - 0.04f * (pMass / eMass))
            } else {
                // Grinding bind sparks when pressing swords together
                if (rng.nextFloat() < dt * 16f) {
                    spawnSparkBurst(contactX, contactY, 2)
                }
            }
        }
    }

    private fun resolveWeaponVsShield(attacker: Fighter, defender: Fighter) {
        if (!defender.weapon.hasShield || defender.parryCooldown > 0f) return
        val dist = pointToSegmentDist(
            defender.shieldX, defender.shieldY,
            attacker.bladeStartX, attacker.bladeStartY, attacker.tipX, attacker.tipY,
        )
        if (dist < defender.weapon.shieldRadius + 0.04f) {
            val speed = sqrt(attacker.tipVx * attacker.tipVx + attacker.tipVy * attacker.tipVy)
            if (speed > 1.8f) {
                attacker.parryCooldown = 0.22f
                defender.parryCooldown = 0.20f
                attacker.bladeAngVel = -attacker.bladeAngVel * 0.85f - attacker.facing * 4.5f
                attacker.handVx -= attacker.facing * 2.2f
                defender.balance = max(0f, defender.balance - (speed * attacker.weapon.mass * 0.012f))
                spawnSparkBurst(defender.shieldX, defender.shieldY, 9)
                soundQueue.add(CombatSound.PlateRicochet)
                shakeIntensity = max(shakeIntensity, 0.06f)
                hapticPulseStrength = max(hapticPulseStrength, 0.35f)
                addCallout("BLOCKED", defender.shieldX, defender.shieldY + 0.18f, 0xFFC4CAD1, false)
            }
        }
    }

    private fun resolveKickHit(attacker: Fighter, defender: Fighter) {
        if (attacker.kickTimer <= 0.10f || attacker.kickTimer >= 0.28f || attacker.kickHitApplied) return
        val dist = attacker.frontFootPos.distTo(defender.pelvisPos)
        if (dist < 0.44f) {
            attacker.kickHitApplied = true
            defender.vx += attacker.facing * 3.8f
            defender.balance = max(0f, defender.balance - (0.38f / defender.poiseScale))
            defender.stunTimer = max(defender.stunTimer, 0.42f)
            defender.bladeAngVel += attacker.facing * 6.5f
            defender.hp = max(0f, defender.hp - (0.03f * attacker.damageScale / defender.hpScale))
            spawnDustBurst(defender.pelvisPos.x, defender.pelvisPos.y, 7)
            spawnShockRing(defender.pelvisPos.x, defender.pelvisPos.y, 0xFFD99A4E)
            soundQueue.add(CombatSound.KickThud)
            shakeIntensity = max(shakeIntensity, 0.11f)
            hitStopTimer = max(hitStopTimer, 0.032f)
            hapticPulseStrength = max(hapticPulseStrength, 0.65f)
            addCallout("SHOVED!", defender.pelvisPos.x, defender.chestPos.y + 0.28f, 0xFFE5A454, false)

            if (defender.balance <= 0.05f) {
                triggerKnockdown(defender, attacker.facing * 2.4f, isLethal = defender.hp <= 0.08f)
            }
        }
    }

    private fun resolveWeaponVsBody(attacker: Fighter, defender: Fighter) {
        val tipSpeed = sqrt(attacker.tipVx * attacker.tipVx + attacker.tipVy * attacker.tipVy)
        if (tipSpeed < 1.45f) return

        // Evaluate hit zones in priority order: head, neck, torso, legs, arms
        val zones = arrayOf(
            ZoneTarget(HitZone.HEAD, defender.headPos.x, defender.headPos.y, 0.155f),
            ZoneTarget(HitZone.NECK, defender.neckPos.x, defender.neckPos.y, 0.11f),
            ZoneTarget(HitZone.TORSO, (defender.pelvisPos.x + defender.chestPos.x) * 0.5f, (defender.pelvisPos.y + defender.chestPos.y) * 0.5f, 0.22f),
            ZoneTarget(HitZone.LEGS, (defender.pelvisPos.x + defender.frontKneePos.x) * 0.5f, 0.44f, 0.18f),
            ZoneTarget(HitZone.ARMS, defender.frontElbowPos.x, defender.frontElbowPos.y, 0.13f),
        )

        for (z in zones) {
            if (defender.zoneHitCooldown[z.zone.ordinal] > 0f) continue
            val dEdge = pointToSegmentDist(z.x, z.y, attacker.bladeStartX, attacker.bladeStartY, attacker.tipX, attacker.tipY)
            if (dEdge > z.radius) continue

            // Distinguish Thrust vs Slash by alignment of tip velocity with blade direction
            val bx = cos(attacker.bladeAngle)
            val by = sin(attacker.bladeAngle)
            val vxNorm = attacker.tipVx / max(0.001f, tipSpeed)
            val vyNorm = attacker.tipVy / max(0.001f, tipSpeed)
            val thrustAlign = abs(bx * vxNorm + by * vyNorm)
            val isThrust = thrustAlign > 0.62f

            // Check if tip actually connected close to target for thrust precision
            val tipDist = sqrt((attacker.tipX - z.x) * (attacker.tipX - z.x) + (attacker.tipY - z.y) * (attacker.tipY - z.y))
            val isHalfSwordThrust = isThrust && attacker.gripMode == GripMode.HALF_SWORD && tipDist < z.radius + 0.16f

            // Armor mitigation calculation
            val baseArmor = defender.armorFor(z.zone)
            val effectivePen = (attacker.weapon.armorPen + (if (isHalfSwordThrust) 0.42f else if (isThrust) 0.18f else 0f)).coerceIn(0f, 1.0f)
            val armorBlock = (baseArmor * (1f - effectivePen * 0.85f)).coerceIn(0f, 0.90f)

            val velocityFactor = ((tipSpeed - 1.5f) / 6.0f).coerceIn(0.28f, 1.85f)
            val rawDamage = if (isThrust) {
                attacker.weapon.thrustDamage * velocityFactor * (if (isHalfSwordThrust) 1.48f else 1.0f)
            } else {
                attacker.weapon.cutDamage * velocityFactor + attacker.weapon.bluntDamage * velocityFactor * 0.5f
            }
            val bluntShock = attacker.weapon.bluntDamage * velocityFactor * (1f + baseArmor * 0.35f)

            val zoneMult = when (z.zone) {
                HitZone.HEAD -> 1.55f
                HitZone.NECK -> 1.85f
                HitZone.TORSO -> 1.0f
                HitZone.LEGS -> 0.82f
                HitZone.ARMS -> 0.65f
            }

            val fleshDamage = rawDamage * (1f - armorBlock) * zoneMult
            val plateImpact = rawDamage * armorBlock * 0.25f + bluntShock * 0.52f * zoneMult
            val scaledRaw = (fleshDamage + plateImpact * 0.65f) * attacker.damageScale / defender.hpScale
            val finalDamage = scaledRaw.coerceIn(0.012f, 0.72f)

            // Cooldown & physical rebound
            defender.zoneHitCooldown[z.zone.ordinal] = 0.28f
            defender.hitFlashTimer = 0.20f
            defender.hitFlashZone = z.zone
            defender.hp = max(0f, defender.hp - finalDamage)
            defender.zoneHp[z.zone.ordinal] = max(0f, defender.zoneHp[z.zone.ordinal] - finalDamage * 1.15f)
            defender.balance = max(0f, defender.balance - ((0.14f + bluntShock * 0.45f) * zoneMult / defender.poiseScale))
            defender.vx += attacker.facing * (0.9f + velocityFactor * 1.1f)
            defender.leanVel -= attacker.facing * (1.8f + velocityFactor * 1.5f)

            val isDeflectedOnPlate = armorBlock > 0.52f && attacker.weapon.bluntDamage < 0.25f && !isHalfSwordThrust
            val isGapCrit = (isHalfSwordThrust && (z.zone == HitZone.HEAD || z.zone == HitZone.NECK)) ||
                (z.zone == HitZone.NECK && finalDamage > 0.16f)

            if (attacker.isPlayer) {
                landedHits++
                lastHitZone = z.zone
                lastHitTime = boutTime
                if (isGapCrit) gapCrits++
            }

            if (isDeflectedOnPlate) {
                // Steel spark deflection!
                attacker.bladeAngVel = -attacker.bladeAngVel * 0.65f
                spawnSparkBurst(z.x, z.y, 11)
                soundQueue.add(CombatSound.PlateRicochet)
                addCallout("DEFLECTED", z.x, z.y + 0.18f, 0xFFC4CAD1, false)
                shakeIntensity = max(shakeIntensity, 0.05f)
                hapticPulseStrength = max(hapticPulseStrength, 0.28f)
            } else {
                // Flesh wound or heavy armor crunch!
                if (fleshDamage > 0.07f) {
                    defender.woundCount++
                    defender.bleedRate = (defender.bleedRate + fleshDamage * 0.08f).coerceAtMost(0.055f)
                    spawnBloodSpray(z.x, z.y, attacker.facing, if (isGapCrit) 18 else 11)
                    soundQueue.add(if (attacker.weapon.bluntDamage > attacker.weapon.cutDamage) CombatSound.BluntCrunch else CombatSound.FleshCut)
                } else {
                    spawnShockRing(z.x, z.y, 0xFFD97828)
                    spawnSparkBurst(z.x, z.y, 5)
                    soundQueue.add(CombatSound.BluntCrunch)
                }

                defender.stunTimer = max(defender.stunTimer, (0.14f + finalDamage * 0.65f).coerceAtMost(0.55f))
                hitStopTimer = max(hitStopTimer, (0.022f + finalDamage * 0.06f).coerceIn(0.022f, 0.065f))
                shakeIntensity = max(shakeIntensity, (0.06f + finalDamage * 0.28f).coerceIn(0.06f, 0.24f))
                hapticPulseStrength = max(hapticPulseStrength, (0.45f + finalDamage * 0.9f).coerceAtMost(1.0f))

                val label = when {
                    isGapCrit && z.zone == HitZone.HEAD -> "VISOR GAP!"
                    isGapCrit && z.zone == HitZone.NECK -> "THROAT!"
                    attacker.weapon.bluntDamage >= 0.34f && baseArmor > 0.4f -> "CRUSH!"
                    z.zone == HitZone.HEAD -> "HEAD!"
                    z.zone == HitZone.NECK -> "NECK!"
                    z.zone == HitZone.LEGS -> "HAMSTRING!"
                    else -> if (isThrust) "THRUST" else "CUT"
                }
                addCallout(
                    text = label,
                    x = z.x,
                    y = z.y + 0.20f,
                    colorHex = if (isGapCrit) 0xFFFF594D else if (fleshDamage > 0.14f) 0xFFE86A54 else 0xFFE5C57B,
                    isCritical = isGapCrit,
                )
            }

            // Knockdown / KO check
            if (defender.hp <= 0.02f || (defender.balance <= 0.04f && finalDamage > 0.12f)) {
                triggerKnockdown(defender, attacker.facing * (1.8f + velocityFactor * 1.4f), isLethal = defender.hp <= 0.06f)
            }
            break
        }
    }

    private fun triggerKnockdown(f: Fighter, pushVx: Float, isLethal: Boolean) {
        if (f.isFallen) return
        f.isFallen = true
        f.isDead = isLethal
        f.fallTimer = 0f
        soundQueue.add(CombatSound.BodyFall)
        shakeIntensity = max(shakeIntensity, 0.18f)
        hapticPulseStrength = 1.0f
        addCallout(
            text = if (isLethal) "DOWN!" else "STAGGERED!",
            x = f.headPos.x,
            y = f.headPos.y + 0.24f,
            colorHex = 0xFFFF594D,
            isCritical = true,
        )

        // Seed Verlet ragdoll nodes from current exact pose with knockback velocity
        fun seedNode(idx: Int, px: Float, py: Float, vxBoost: Float = 0f, vyBoost: Float = 0f) {
            val n = f.ragdollNodes[idx]
            n.x = px
            n.y = py
            n.prevX = px - (pushVx + vxBoost) * FIXED_DT
            n.prevY = py - vyBoost * FIXED_DT
        }
        seedNode(NodeIdx.PELVIS, f.pelvisPos.x, f.pelvisPos.y, 0.2f, 0.4f)
        seedNode(NodeIdx.CHEST, f.chestPos.x, f.chestPos.y, 0.6f, 0.8f)
        seedNode(NodeIdx.HEAD, f.headPos.x, f.headPos.y, 1.1f, 1.1f)
        seedNode(NodeIdx.L_SHOULDER, f.chestPos.x - f.facing * 0.08f, f.chestPos.y, 0.4f, 0.5f)
        seedNode(NodeIdx.L_ELBOW, f.offElbowPos.x, f.offElbowPos.y, 0.3f, 0.4f)
        seedNode(NodeIdx.L_HAND, f.offHandPos.x, f.offHandPos.y, 0.2f, 0.6f)
        seedNode(NodeIdx.R_ELBOW, f.frontElbowPos.x, f.frontElbowPos.y, 0.5f, 0.4f)
        seedNode(NodeIdx.R_HAND, f.handX, f.handY, 0.7f, 0.7f)
        seedNode(NodeIdx.L_KNEE, f.backKneePos.x, f.backKneePos.y, 0.1f, 0.2f)
        seedNode(NodeIdx.L_FOOT, f.backFootPos.x, max(0.05f, f.backFootPos.y), 0f, 0.1f)
        seedNode(NodeIdx.R_KNEE, f.frontKneePos.x, f.frontKneePos.y, 0.1f, 0.2f)
        seedNode(NodeIdx.R_FOOT, f.frontFootPos.x, max(0.05f, f.frontFootPos.y), 0f, 0.1f)

        dropWeapon(f)
        spawnDustBurst(f.x, 0.08f, 10)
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
        for (n in f.ragdollNodes) {
            val vx = (n.x - n.prevX) * 0.992f
            val vy = (n.y - n.prevY) * 0.992f
            n.prevX = n.x
            n.prevY = n.y
            n.x += vx
            n.y += vy + GRAVITY * dtSq

            // Ground collision with friction
            if (n.y < n.radius) {
                n.y = n.radius
                val gVx = n.x - n.prevX
                n.prevX = n.x - gVx * 0.62f
                val bounce = (n.y - n.prevY) * -0.18f
                n.prevY = n.y - bounce
            }
            // Fence collision
            if (n.x < -ARENA_HALF_WIDTH + 0.25f) n.x = -ARENA_HALF_WIDTH + 0.25f
            if (n.x > ARENA_HALF_WIDTH - 0.25f) n.x = ARENA_HALF_WIDTH - 0.25f
        }

        // Satisfy stick constraints (5 relaxation iterations)
        repeat(5) {
            for (stick in f.ragdollSticks) {
                val a = f.ragdollNodes[stick.a]
                val b = f.ragdollNodes[stick.b]
                val dx = b.x - a.x
                val dy = b.y - a.y
                val dist = max(0.0001f, sqrt(dx * dx + dy * dy))
                val diff = (stick.length - dist) / dist * 0.5f
                a.x -= dx * diff
                a.y -= dy * diff
                b.x += dx * diff
                b.y += dy * diff
                if (a.y < a.radius) a.y = a.radius
                if (b.y < b.radius) b.y = b.radius
            }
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

    private fun checkBoutOutcome() {
        if (enemy.isFallen && (enemy.isDead || enemy.hp <= 0.12f || enemy.fallTimer > 2.2f)) {
            outcome = BoutOutcome.VICTORY
            statusBanner = "VICTORY"
            statusBannerTimer = 99f
            soundQueue.add(CombatSound.CrowdCheer)
        } else if (player.isFallen && (player.isDead || player.hp <= 0.12f || player.fallTimer > 2.2f)) {
            outcome = BoutOutcome.DEFEAT
            statusBanner = "FALLEN"
            statusBannerTimer = 99f
        } else if (enemy.hp <= 0.0f) {
            triggerKnockdown(enemy, player.facing * 2.5f, isLethal = true)
        } else if (player.hp <= 0.0f) {
            triggerKnockdown(player, enemy.facing * 2.5f, isLethal = true)
        } else if (player.isFallen && !player.isDead && player.fallTimer > 2.4f) {
            // Stand back up if non-lethal knockdown!
            recoverFromKnockdown(player)
        } else if (enemy.isFallen && !enemy.isDead && enemy.fallTimer > 2.4f) {
            recoverFromKnockdown(enemy)
        }
    }

    private fun recoverFromKnockdown(f: Fighter) {
        f.isFallen = false
        f.hasDroppedWeapon = false
        droppedWeapons.removeAll { it.isPlayer == f.isPlayer }
        f.balance = 0.65f
        f.x = f.ragdollNodes[NodeIdx.PELVIS].x.coerceIn(-ARENA_HALF_WIDTH + 0.5f, ARENA_HALF_WIDTH - 0.5f)
        f.handX = f.x + f.facing * 0.30f
        f.handY = 1.15f
        addCallout("RECOVERED", f.x, 1.85f, 0xFFE5C57B, false)
    }

    private fun updateCape(f: Fighter, dt: Float) {
        f.capePoints[0].set(f.chestPos.x - f.facing * 0.06f, f.chestPos.y + 0.02f)
        val segLen = 0.19f
        for (i in 1 until f.capePoints.size) {
            val prev = f.capePoints[i - 1]
            val cur = f.capePoints[i]
            cur.x += (-f.vx * 0.25f - f.facing * 0.45f) * dt
            cur.y -= 2.4f * dt
            val dx = cur.x - prev.x
            val dy = cur.y - prev.y
            val d = max(0.001f, sqrt(dx * dx + dy * dy))
            cur.x = prev.x + dx / d * segLen
            cur.y = max(0.06f, prev.y + dy / d * segLen)
        }
    }

    private fun updateCamera(dt: Float) {
        val midX = (player.x + enemy.x) * 0.5f
        val sep = abs(player.x - enemy.x)
        // Wide tactical panoramic framing so fighters, full weapon swings, and coded perspective fences breathe
        val desiredSpanX = (sep * 1.85f + 5.2f).coerceIn(7.6f, 11.4f)
        val desiredY = if (player.isFallen || enemy.isFallen) 0.78f else 0.96f
        camX += (midX - camX) * min(1f, dt * 6.5f)
        camY += (desiredY - camY) * min(1f, dt * 5.0f)
        camSpanX += (desiredSpanX - camSpanX) * min(1f, dt * 4.5f)
    }

    private fun updateParticlesAndEffects(dt: Float) {
        val pIter = particles.iterator()
        while (pIter.hasNext()) {
            val p = pIter.next()
            p.life -= dt
            if (p.life <= 0f) {
                pIter.remove()
                continue
            }
            if (p.kind != ParticleKind.SHOCK_RING) {
                val gravMult = if (p.kind == ParticleKind.DUST) -0.12f else if (p.kind == ParticleKind.SPARK) 0.55f else 0.85f
                p.vy += GRAVITY * gravMult * dt
                p.x += p.vx * dt
                p.y += p.vy * dt
                if (p.y < 0.01f) {
                    if (p.kind == ParticleKind.BLOOD) {
                        addBloodDecal(p.x, (0.08f + p.size * 3.5f).coerceIn(0.07f, 0.28f))
                        pIter.remove()
                    } else if (p.kind == ParticleKind.SPARK) {
                        p.y = 0.01f
                        p.vy = -p.vy * 0.3f
                        p.vx *= 0.7f
                    }
                }
            }
        }

        val cIter = callouts.iterator()
        while (cIter.hasNext()) {
            val c = cIter.next()
            c.life -= dt
            c.y += c.vy * dt
            if (c.life <= 0f) cIter.remove()
        }
    }

    private fun spawnSparkBurst(x: Float, y: Float, count: Int) {
        repeat(count) {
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

    private fun spawnBloodSpray(x: Float, y: Float, dir: Float, count: Int) {
        repeat(count) {
            val spread = (rng.nextFloat() - 0.5f) * 1.15f
            val spd = 1.2f + rng.nextFloat() * 4.4f
            spawnParticle(
                x = x,
                y = y,
                vx = dir * cos(spread) * spd,
                vy = sin(spread) * spd + 1.0f + rng.nextFloat() * 1.6f,
                life = 0.45f + rng.nextFloat() * 0.45f,
                size = 0.024f + rng.nextFloat() * 0.032f,
                kind = ParticleKind.BLOOD,
                colorHex = if (rng.nextBoolean()) 0xFFC7261E else 0xFF7D130E,
            )
        }
        addBloodDecal(x + dir * (0.15f + rng.nextFloat() * 0.35f), 0.16f + rng.nextFloat() * 0.16f)
    }

    private fun spawnDustBurst(x: Float, y: Float, count: Int) {
        repeat(count) {
            spawnParticle(
                x = x + (rng.nextFloat() - 0.5f) * 0.18f,
                y = y + rng.nextFloat() * 0.08f,
                vx = (rng.nextFloat() - 0.5f) * 1.5f,
                vy = 0.4f + rng.nextFloat() * 1.2f,
                life = 0.32f + rng.nextFloat() * 0.35f,
                size = 0.06f + rng.nextFloat() * 0.07f,
                kind = ParticleKind.DUST,
                colorHex = 0xFF6B5A45,
            )
        }
    }

    private fun spawnWoodBurst(x: Float, y: Float, count: Int) {
        repeat(count) {
            spawnParticle(
                x = x,
                y = y,
                vx = (rng.nextFloat() - 0.5f) * 3.0f,
                vy = 1.0f + rng.nextFloat() * 2.5f,
                life = 0.4f + rng.nextFloat() * 0.3f,
                size = 0.04f + rng.nextFloat() * 0.03f,
                kind = ParticleKind.WOOD,
                colorHex = 0xFF5D432C,
            )
        }
    }

    private fun spawnShockRing(x: Float, y: Float, colorHex: Long) {
        spawnParticle(x, y, 0f, 0f, 0.22f, 0.06f, ParticleKind.SHOCK_RING, colorHex)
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
        if (particles.size >= MAX_PARTICLES) {
            particles.removeAt(0)
        }
        particles.add(Particle(x, y, vx, vy, life, life, size, kind, colorHex))
    }

    private fun addBloodDecal(x: Float, radius: Float) {
        if (bloodDecals.size >= MAX_BLOOD_DECALS) {
            bloodDecals.removeAt(0)
        }
        bloodDecals.add(
            BloodDecal(
                x = x.coerceIn(-ARENA_HALF_WIDTH + 0.1f, ARENA_HALF_WIDTH - 0.1f),
                radiusX = radius,
                radiusY = radius * 0.24f,
                alpha = 0.42f + rng.nextFloat() * 0.32f,
            ),
        )
    }

    private fun addCallout(text: String, x: Float, y: Float, colorHex: Long, isCritical: Boolean) {
        if (callouts.size > 10) callouts.removeAt(0)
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

    fun snapshotHud(
        isPaused: Boolean,
        isTournamentMode: Boolean,
        currentTierIndex: Int,
        winStreak: Int,
    ): CombatHudState = CombatHudState(
        playerHp = player.hp,
        playerStamina = player.stamina,
        playerBalance = player.balance,
        playerBleeding = player.bleedRate > 0.004f,
        playerGrip = player.gripMode,
        playerCanHalfSword = player.weapon.canHalfSword,
        playerGuard = player.guardHold,
        playerWeaponName = player.weapon.displayName,
        playerTierTitle = player.tier.title,
        enemyHp = enemy.hp,
        enemyStamina = enemy.stamina,
        enemyBalance = enemy.balance,
        enemyBleeding = enemy.bleedRate > 0.004f,
        enemyName = enemy.displayName,
        enemyTierTitle = enemy.rankTitle,
        enemyWeaponName = enemy.weapon.displayName,
        enemyGrip = enemy.gripMode,
        boutOutcome = outcome,
        boutDurationSec = boutTime,
        landedHits = landedHits,
        parries = parries,
        gapCrits = gapCrits,
        isPaused = isPaused,
        isTournamentMode = isTournamentMode,
        currentTierIndex = currentTierIndex,
        enemyLevel = enemy.level,
        isBossLevel = enemy.isBoss,
        winStreak = winStreak,
        statusBanner = statusBanner,
        kickReady = player.kickCooldown <= 0f,
        lastHitZone = lastHitZone,
        lastHitTime = lastHitTime,
    )

    private data class ZoneTarget(val zone: HitZone, val x: Float, val y: Float, val radius: Float)
    private data class SegClosest(val p1x: Float, val p1y: Float, val p2x: Float, val p2y: Float, val dist: Float)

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
    ): SegClosest {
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
        val dx = c1x - c2x
        val dy = c1y - c2y
        return SegClosest(c1x, c1y, c2x, c2y, sqrt(dx * dx + dy * dy))
    }

    private fun normalizeAngle(angle: Float): Float {
        var a = angle
        while (a > PI) a -= (PI * 2.0).toFloat()
        while (a < -PI) a += (PI * 2.0).toFloat()
        return a
    }
}
