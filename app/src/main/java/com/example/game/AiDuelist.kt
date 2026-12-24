package com.example.game

import kotlin.math.abs
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

/**
 * Tier-scaled AI duelist driving the exact same FighterControlInput interface as the player.
 */
class AiDuelist {
    private enum class Phase {
        CIRCLE,
        WINDUP_HIGH,
        STRIKE_DOWN,
        WINDUP_LOW,
        STRIKE_UP,
        THRUST_PREP,
        THRUST,
        GUARD,
        RETREAT,
    }

    private var phase = Phase.CIRCLE
    private var phaseTimer = 0.7f
    private var wantHalfSword = false
    private val rng = Random(System.nanoTime() xor 0x5A3C91L)

    fun computeInput(ai: Fighter, opponent: Fighter, dt: Float, boutTime: Float): FighterControlInput {
        val input = FighterControlInput()
        if (ai.isFallen || opponent.isFallen) return input

        val aggression = ai.aiAggression
        val defense = ai.aiDefense
        val halfSwordSkill = ai.aiHalfSwordSkill
        val reaction = ai.aiReactionScale.coerceIn(0.8f, 1.6f)
        val dist = abs(ai.x - opponent.x)
        val idealRange = ai.weapon.totalLength * (if (wantHalfSword) 0.56f else 0.88f) + 0.36f
        val opponentTipSpeed = sqrt(opponent.tipVx * opponent.tipVx + opponent.tipVy * opponent.tipVy)
        val opponentThreatening = opponentTipSpeed > 3.8f && dist < opponent.weapon.totalLength + 0.85f

        phaseTimer -= dt

        // Reactive defense when the player swings fast at close range
        if (opponentThreatening && phase != Phase.GUARD && rng.nextFloat() < defense * dt * 6.5f * reaction) {
            phase = Phase.GUARD
            phaseTimer = (0.38f + rng.nextFloat() * 0.25f) / reaction
        }

        // Half-sword switch when heavily armored or in clinch range
        if (ai.weapon.canHalfSword && phaseTimer <= 0f) {
            val shouldHalfSword = (dist < 1.35f || opponent.tier.armorTorso > 0.55f) &&
                rng.nextFloat() < halfSwordSkill
            wantHalfSword = shouldHalfSword
        }

        if (phaseTimer <= 0f) {
            val roll = rng.nextFloat()
            when {
                dist < 0.92f && roll < 0.34f * aggression -> {
                    input.triggerKick = true
                    phase = Phase.RETREAT
                    phaseTimer = 0.42f / reaction
                }
                dist > idealRange + 0.45f -> {
                    phase = Phase.CIRCLE
                    phaseTimer = (0.45f + rng.nextFloat() * 0.35f) / reaction
                }
                wantHalfSword && roll < 0.65f -> {
                    phase = Phase.THRUST_PREP
                    phaseTimer = (0.28f + rng.nextFloat() * 0.14f) / reaction
                }
                roll < 0.34f * aggression -> {
                    phase = Phase.WINDUP_HIGH
                    phaseTimer = ((0.34f - aggression * 0.08f) / reaction).coerceAtLeast(0.14f)
                }
                roll < 0.62f * aggression -> {
                    phase = Phase.THRUST_PREP
                    phaseTimer = (0.28f / reaction).coerceAtLeast(0.16f)
                }
                roll < 0.80f * aggression -> {
                    phase = Phase.WINDUP_LOW
                    phaseTimer = (0.32f / reaction).coerceAtLeast(0.16f)
                }
                roll < 0.88f -> {
                    phase = Phase.GUARD
                    phaseTimer = 0.42f / reaction
                }
                else -> {
                    phase = Phase.RETREAT
                    phaseTimer = 0.36f / reaction
                }
            }
        }

        input.wantsHalfSword = wantHalfSword

        // Footwork relative to arena facing
        val toOpponent = ai.facing
        input.moveX = when (phase) {
            Phase.CIRCLE -> {
                if (dist > idealRange + 0.18f) toOpponent * 0.85f
                else if (dist < idealRange - 0.32f) -toOpponent * 0.55f
                else sin(boutTime * 2.1f) * 0.45f
            }
            Phase.WINDUP_HIGH, Phase.WINDUP_LOW, Phase.THRUST_PREP -> {
                if (dist > idealRange + 0.12f) toOpponent * 0.65f else -toOpponent * 0.18f
            }
            Phase.STRIKE_DOWN, Phase.STRIKE_UP, Phase.THRUST -> toOpponent * 0.92f
            Phase.GUARD -> -toOpponent * 0.28f
            Phase.RETREAT -> -toOpponent * 0.92f
        }

        // Blade pose & swing arcs
        when (phase) {
            Phase.CIRCLE -> {
                input.handTargetX = 0.32f
                input.handTargetY = 1.24f + sin(boutTime * 3.1f) * 0.08f
                input.bladeLocalAngle = if (wantHalfSword) 0.18f else 0.72f + sin(boutTime * 2.3f) * 0.14f
            }
            Phase.WINDUP_HIGH -> {
                input.handTargetX = 0.20f
                input.handTargetY = 1.62f
                input.bladeLocalAngle = 2.08f
                if (phaseTimer <= 0.02f) {
                    phase = Phase.STRIKE_DOWN
                    phaseTimer = 0.22f
                }
            }
            Phase.STRIKE_DOWN -> {
                input.handTargetX = 0.54f
                input.handTargetY = 1.04f
                input.bladeLocalAngle = -0.35f
                input.isDraggingBlade = true
                if (phaseTimer <= 0.02f) {
                    phase = Phase.CIRCLE
                    phaseTimer = (0.35f + (1f - aggression) * 0.45f) / reaction
                }
            }
            Phase.WINDUP_LOW -> {
                input.handTargetX = 0.16f
                input.handTargetY = 0.88f
                input.bladeLocalAngle = -1.05f
                if (phaseTimer <= 0.02f) {
                    phase = Phase.STRIKE_UP
                    phaseTimer = 0.22f
                }
            }
            Phase.STRIKE_UP -> {
                input.handTargetX = 0.52f
                input.handTargetY = 1.54f
                input.bladeLocalAngle = 0.98f
                input.isDraggingBlade = true
                if (phaseTimer <= 0.02f) {
                    phase = Phase.CIRCLE
                    phaseTimer = (0.38f + (1f - aggression) * 0.42f) / reaction
                }
            }
            Phase.THRUST_PREP -> {
                input.handTargetX = 0.14f
                input.handTargetY = if (opponent.tier.armorHead < 0.7f || wantHalfSword) 1.46f else 1.18f
                input.bladeLocalAngle = 0.06f
                if (phaseTimer <= 0.02f) {
                    phase = Phase.THRUST
                    phaseTimer = 0.24f
                }
            }
            Phase.THRUST -> {
                input.handTargetX = 0.64f
                input.handTargetY = if (opponent.tier.armorHead < 0.7f || wantHalfSword) 1.48f else 1.22f
                input.bladeLocalAngle = 0.04f
                input.thrustBoost = 1.0f
                input.isDraggingBlade = true
                if (phaseTimer <= 0.02f) {
                    phase = Phase.RETREAT
                    phaseTimer = 0.34f
                }
            }
            Phase.GUARD -> {
                input.wantsGuard = true
                input.handTargetX = 0.34f
                input.handTargetY = 1.32f
                input.bladeLocalAngle = 1.05f
            }
            Phase.RETREAT -> {
                input.handTargetX = 0.28f
                input.handTargetY = 1.28f
                input.bladeLocalAngle = 0.85f
            }
        }

        // Prevent stuck transition when timer already zeroed on windup -> strike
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
