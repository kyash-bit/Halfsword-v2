package com.example.game

import kotlin.math.abs
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

/**
 * Formidable tier-scaled AI duelist driving the exact same FighterControlInput interface as the player.
 * Actively reads incoming swings, matches guard height to parry, sidesteps/backs out of windups,
 * and punishes openings with ripostes, kicks, and half-sword thrusts.
 */
class AiDuelist(seedOffset: Long = 0x5A3C91L) {
    private enum class Phase {
        CIRCLE,
        WINDUP_HIGH,
        STRIKE_DOWN,
        WINDUP_LOW,
        STRIKE_UP,
        THRUST_PREP,
        THRUST,
        GUARD,
        RIPOSTE,
        RETREAT,
    }

    private var phase = Phase.CIRCLE
    private var phaseTimer = 0.45f
    private var guardHigh = true
    private var wantHalfSword = false
    private var lastWasGuarding = false
    private val rng = Random(System.nanoTime() xor seedOffset)

    fun computeInput(ai: Fighter, opponent: Fighter, dt: Float, boutTime: Float): FighterControlInput {
        val input = FighterControlInput()
        if (ai.isFallen || opponent.isFallen) return input

        // If weapon arm is severed, AI cannot swing or half-sword — rely on spacing, remaining shield & kicks!
        val canHalfSword = ai.weapon.canHalfSword && !ai.weaponArmSevered && !ai.offHandArmSevered
        val canShieldBlock = ai.weapon.hasShield && !ai.offHandArmSevered && !ai.hasDroppedShield
        val dist = abs(ai.x - opponent.x)
        if (ai.weaponArmSevered) {
            val toOpp = ai.facing
            input.moveX = if (dist > 1.05f) toOpp * 0.72f else if (dist < 0.72f) -toOpp * 0.65f else 0f
            input.wantsGuard = canShieldBlock && sqrt(opponent.tipVx * opponent.tipVx + opponent.tipVy * opponent.tipVy) > 2.2f
            if (dist < 1.0f && ai.kickCooldown <= 0f) {
                input.triggerKick = true
            }
            return input
        }

        // Floor defense slightly so even early enemies actively parry & challenge the player
        val aggression = ai.aiAggression.coerceIn(0.45f, 1.15f)
        val defense = ai.aiDefense.coerceIn(0.42f, 0.98f)
        val halfSwordSkill = ai.aiHalfSwordSkill
        val reaction = ai.aiReactionScale.coerceIn(0.95f, 1.65f)
        val idealRange = ai.weapon.totalLength * (if (wantHalfSword) 0.56f else 0.88f) + 0.36f
        val opponentTipSpeed = sqrt(opponent.tipVx * opponent.tipVx + opponent.tipVy * opponent.tipVy)
        val opponentReach = opponent.weapon.totalLength + 1.15f
        val opponentSwinging = !opponent.weaponArmSevered && opponentTipSpeed > 2.2f && dist < opponentReach
        val opponentWindingUp = !opponent.weaponArmSevered && dist < opponentReach && (opponent.handY > 1.46f || opponent.handY < 0.96f)

        phaseTimer -= dt

        // Reactive active parry matching incoming blade height
        if ((opponentSwinging || (opponentWindingUp && dist < opponent.weapon.totalLength + 0.55f)) &&
            phase != Phase.GUARD &&
            phase != Phase.STRIKE_DOWN &&
            phase != Phase.THRUST &&
            rng.nextFloat() < defense * dt * 15f * reaction
        ) {
            phase = Phase.GUARD
            guardHigh = opponent.tipY >= 1.08f
            phaseTimer = (0.34f + rng.nextFloat() * 0.22f) / reaction
            lastWasGuarding = true
        }

        // Half-sword switch when heavily armored or in clinch range
        if (canHalfSword && phaseTimer <= 0f) {
            wantHalfSword = (dist < 1.38f || opponent.armorFor(HitZone.TORSO) > 0.52f) &&
                rng.nextFloat() < (halfSwordSkill + 0.16f)
        } else if (!canHalfSword) {
            wantHalfSword = false
        }

        // Quick riposte counterattack right after deflecting an attack
        if (phase == Phase.GUARD && lastWasGuarding && !opponentSwinging && phaseTimer <= 0.10f && dist < idealRange + 0.45f) {
            phase = if (wantHalfSword || rng.nextFloat() < 0.48f) Phase.THRUST else Phase.RIPOSTE
            phaseTimer = 0.22f
            lastWasGuarding = false
        }

        if (phaseTimer <= 0f) {
            lastWasGuarding = false
            val roll = rng.nextFloat()
            when {
                // Punish stunned or off-balance opponent relentlessly
                (opponent.stunTimer > 0.08f || opponent.balance < 0.35f) && dist < idealRange + 0.55f -> {
                    phase = if (roll < 0.52f) Phase.THRUST else Phase.STRIKE_DOWN
                    phaseTimer = 0.24f
                }
                dist < 0.96f && roll < 0.42f * aggression && ai.kickCooldown <= 0f -> {
                    input.triggerKick = true
                    phase = Phase.RETREAT
                    phaseTimer = 0.34f / reaction
                }
                dist > idealRange + 0.48f -> {
                    phase = Phase.CIRCLE
                    phaseTimer = (0.34f + rng.nextFloat() * 0.24f) / reaction
                }
                // Evade out of range briefly if opponent charges in
                opponentSwinging && dist < opponent.weapon.totalLength + 0.25f && roll < defense * 0.7f -> {
                    phase = Phase.GUARD
                    guardHigh = opponent.tipY >= 1.05f
                    phaseTimer = 0.36f / reaction
                }
                wantHalfSword && roll < 0.58f -> {
                    phase = Phase.THRUST_PREP
                    phaseTimer = (0.20f + rng.nextFloat() * 0.10f) / reaction
                }
                roll < 0.32f * aggression -> {
                    phase = Phase.WINDUP_HIGH
                    phaseTimer = ((0.26f - aggression * 0.06f) / reaction).coerceAtLeast(0.12f)
                }
                roll < 0.62f * aggression -> {
                    phase = Phase.THRUST_PREP
                    phaseTimer = (0.22f / reaction).coerceAtLeast(0.12f)
                }
                roll < 0.78f * aggression -> {
                    phase = Phase.WINDUP_LOW
                    phaseTimer = (0.24f / reaction).coerceAtLeast(0.13f)
                }
                roll < 0.90f -> {
                    phase = Phase.GUARD
                    guardHigh = rng.nextBoolean()
                    phaseTimer = 0.34f / reaction
                }
                else -> {
                    phase = Phase.RETREAT
                    phaseTimer = 0.28f / reaction
                }
            }
        }

        input.wantsHalfSword = wantHalfSword

        // Disciplined footwork relative to arena facing
        val toOpponent = ai.facing
        input.moveX = when (phase) {
            Phase.CIRCLE -> {
                if (dist > idealRange + 0.14f) toOpponent * 0.94f
                else if (dist < idealRange - 0.26f) -toOpponent * 0.72f
                else sin(boutTime * 2.6f) * 0.56f
            }
            Phase.WINDUP_HIGH, Phase.WINDUP_LOW, Phase.THRUST_PREP -> {
                if (dist > idealRange + 0.10f) toOpponent * 0.78f else -toOpponent * 0.34f
            }
            Phase.STRIKE_DOWN, Phase.STRIKE_UP, Phase.THRUST, Phase.RIPOSTE -> toOpponent * 0.96f
            Phase.GUARD -> if (opponentSwinging) -toOpponent * 0.58f else -toOpponent * 0.22f
            Phase.RETREAT -> -toOpponent * 1.0f
        }

        // Blade pose & crisp defensive parry heights
        when (phase) {
            Phase.CIRCLE -> {
                input.handTargetX = 0.36f
                input.handTargetY = 1.28f + sin(boutTime * 3.4f) * 0.08f
                input.bladeLocalAngle = if (wantHalfSword) 0.18f else 0.92f + sin(boutTime * 2.7f) * 0.16f
            }
            Phase.WINDUP_HIGH -> {
                input.handTargetX = 0.18f
                input.handTargetY = 1.66f
                input.bladeLocalAngle = 2.12f
                if (phaseTimer <= 0.02f) {
                    phase = Phase.STRIKE_DOWN
                    phaseTimer = 0.22f
                }
            }
            Phase.STRIKE_DOWN, Phase.RIPOSTE -> {
                input.handTargetX = 0.58f
                input.handTargetY = 1.00f
                input.bladeLocalAngle = -0.45f
                input.isDraggingBlade = true
                if (phaseTimer <= 0.02f) {
                    phase = Phase.GUARD
                    guardHigh = true
                    phaseTimer = (0.28f + (1f - aggression) * 0.26f) / reaction
                }
            }
            Phase.WINDUP_LOW -> {
                input.handTargetX = 0.16f
                input.handTargetY = 0.86f
                input.bladeLocalAngle = -1.08f
                if (phaseTimer <= 0.02f) {
                    phase = Phase.STRIKE_UP
                    phaseTimer = 0.22f
                }
            }
            Phase.STRIKE_UP -> {
                input.handTargetX = 0.56f
                input.handTargetY = 1.56f
                input.bladeLocalAngle = 1.05f
                input.isDraggingBlade = true
                if (phaseTimer <= 0.02f) {
                    phase = Phase.CIRCLE
                    phaseTimer = (0.26f + (1f - aggression) * 0.28f) / reaction
                }
            }
            Phase.THRUST_PREP -> {
                input.handTargetX = 0.14f
                input.handTargetY = if (opponent.armorFor(HitZone.HEAD) < 0.7f || wantHalfSword) 1.48f else 1.18f
                input.bladeLocalAngle = 0.06f
                if (phaseTimer <= 0.02f) {
                    phase = Phase.THRUST
                    phaseTimer = 0.24f
                }
            }
            Phase.THRUST -> {
                input.handTargetX = 0.68f
                input.handTargetY = if (opponent.armorFor(HitZone.HEAD) < 0.7f || wantHalfSword) 1.50f else 1.22f
                input.bladeLocalAngle = 0.04f
                input.thrustBoost = 1.0f
                input.isDraggingBlade = true
                if (phaseTimer <= 0.02f) {
                    phase = Phase.RETREAT
                    phaseTimer = 0.28f
                }
            }
            Phase.GUARD -> {
                input.wantsGuard = true
                input.handTargetX = 0.40f
                input.handTargetY = if (guardHigh) 1.46f else 1.02f
                input.bladeLocalAngle = if (guardHigh) 1.26f else -0.24f
            }
            Phase.RETREAT -> {
                input.wantsGuard = true
                input.handTargetX = 0.34f
                input.handTargetY = 1.32f
                input.bladeLocalAngle = 1.06f
            }
        }

        if (phaseTimer <= 0.02f && (phase == Phase.WINDUP_HIGH || phase == Phase.WINDUP_LOW || phase == Phase.THRUST_PREP)) {
            phase = when (phase) {
                Phase.WINDUP_HIGH -> Phase.STRIKE_DOWN
                Phase.WINDUP_LOW -> Phase.STRIKE_UP
                else -> Phase.THRUST
            }
            phaseTimer = 0.24f
        }

        return input
    }
}
