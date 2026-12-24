package com.example.game

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.nativeCanvas
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * High-craft Canvas renderer for Ironbound:
 * - Atmospheric dusk torch glow, timber list pit walls, mud ruts & permanent blood decals
 * - Layered 15th-century armored silhouettes (linen gambeson -> gothic fluted plate)
 * - Accurate helmet profiles (coif, kettle, sallet, bascinet, armet)
 * - Detailed forged weapons with visible half-sword grip shifting & motion ribbon trails
 * - Steel clash sparks, blood sprays, dust bursts, shock rings & crisp callouts
 */
class ArenaRenderer {

    /**
     * Renders a clean, centered weapon silhouette (plus shield if paired) for Armory cards & showcase.
     */
    fun DrawScope.renderWeaponPreview(
        weapon: WeaponType,
        tunicColorHex: Long = 0xFF701D18,
        metalTintHex: Long = 0xFFAAB1BA,
        tiltRad: Float = 0.42f,
        showShield: Boolean = true,
    ) {
        val w = size.width
        val h = size.height
        val cx = w * 0.5f
        val cy = h * 0.52f
        val cosT = cos(tiltRad)
        val sinT = sin(tiltRad)

        // Exact bounding fit so daggers fill the frame and polearms never clip
        val fitW = (w * 0.80f) / (kotlin.math.abs(cosT) * weapon.totalLength).coerceAtLeast(0.1f)
        val fitH = (h * 0.72f) / (kotlin.math.abs(sinT) * weapon.totalLength).coerceAtLeast(0.1f)
        val maxHeadSafe = min(w, h) * 0.92f
        val ppu = min(min(fitW, fitH), maxHeadSafe)
        val halfLenPx = weapon.totalLength * ppu * 0.48f

        val pommel = Offset(cx - cosT * halfLenPx, cy + sinT * halfLenPx)
        val tip = Offset(cx + cosT * halfLenPx, cy - sinT * halfLenPx)

        if (showShield && weapon.hasShield) {
            drawShield(
                pos = Offset(cx + w * 0.22f, cy + h * 0.08f),
                weapon = weapon,
                tunicColorHex = tunicColorHex,
                metal = Color(metalTintHex),
                ppu = ppu * 0.95f,
            )
        }
        drawWeaponGeometry(
            weapon = weapon,
            pommel = pommel,
            tip = tip,
            ppu = ppu,
            isHalfSword = false,
        )
    }

    /**
     * Renders a standing fighter preview with exact helm, cuirass/tunic, heraldic cape, and equipped weapon.
     */
    fun DrawScope.renderFighterPreview(
        tier: ArmorTier,
        weapon: WeaponType,
        enemyProfile: EnemyProfile? = null,
        frameTimeSec: Float = 0f,
    ) {
        val fighter = Fighter(
            isPlayer = false,
            tier = tier,
            weapon = weapon,
            startX = 0f,
            facingDir = 1f,
            enemyProfile = enemyProfile,
        )
        fighter.pelvisPos.set(0f, 0.88f)
        fighter.chestPos.set(0.02f, 1.32f)
        fighter.neckPos.set(0.03f, 1.48f)
        fighter.headPos.set(0.03f, 1.63f)
        fighter.frontShoulderPos.set(0.08f, 1.34f)
        fighter.frontElbowPos.set(0.22f, 1.16f)
        fighter.handX = 0.34f
        fighter.handY = 1.24f + sin(frameTimeSec * 1.6f) * 0.015f
        fighter.bladeAngle = 0.82f + sin(frameTimeSec * 1.2f) * 0.035f
        val cosA = cos(fighter.bladeAngle)
        val sinA = sin(fighter.bladeAngle)
        val gripOffset = weapon.gripHandleLength * 0.62f
        fighter.pommelX = fighter.handX - cosA * gripOffset
        fighter.pommelY = fighter.handY - sinA * gripOffset
        fighter.bladeStartX = fighter.pommelX + cosA * (weapon.totalLength * weapon.bladeStartFrac)
        fighter.bladeStartY = fighter.pommelY + sinA * (weapon.totalLength * weapon.bladeStartFrac)
        fighter.tipX = fighter.pommelX + cosA * weapon.totalLength
        fighter.tipY = fighter.pommelY + sinA * weapon.totalLength
        fighter.shieldX = 0.34f
        fighter.shieldY = 1.24f
        fighter.frontKneePos.set(0.14f, 0.44f)
        fighter.frontFootPos.set(0.22f, 0f)
        fighter.backKneePos.set(-0.14f, 0.44f)
        fighter.backFootPos.set(-0.22f, 0f)
        if (weapon.hasShield) {
            fighter.offHandPos.set(0.34f, 1.24f)
            fighter.offElbowPos.set(0.14f, 1.16f)
        } else if (weapon.isTwoHandedStandard) {
            fighter.offHandPos.set(fighter.pommelX + cosA * 0.10f, fighter.pommelY + sinA * 0.10f)
            fighter.offElbowPos.set(0.02f, 1.14f)
        } else {
            fighter.offHandPos.set(-0.26f, 1.12f)
            fighter.offElbowPos.set(-0.15f, 1.22f)
        }
        for (i in fighter.capePoints.indices) {
            fighter.capePoints[i].set(-0.06f - i * 0.09f, 1.34f - i * 0.19f)
        }

        val w = size.width
        val h = size.height
        val ppu = min(w / 2.3f, h / 2.15f)
        val floorY = h * 0.88f
        val wx: (Float) -> Float = { x -> w * 0.46f + x * ppu }
        val wy: (Float) -> Float = { y -> floorY - y * ppu }

        drawShadow(fighter, wx, floorY, ppu)
        drawFighter(fighter, wx, wy, ppu, frameTimeSec)
    }

    private val inkColor = Color(0xFF141110)

    private val calloutPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
    }

    private val calloutStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
        style = Paint.Style.STROKE
        strokeWidth = 6f
        color = android.graphics.Color.argb(225, 14, 12, 10)
    }

    fun DrawScope.renderScene(engine: PhysicsEngine, frameTimeSec: Float) {
        val w = size.width
        val h = size.height
        val isPortrait = h > w

        // Smart responsive pixels-per-meter scaling
        val ppuByWidth = w / engine.camSpanX
        val ppuByHeight = h / (if (isPortrait) 3.7f else 2.55f)
        val ppu = min(ppuByWidth, ppuByHeight)

        val groundScreenY = h * (if (isPortrait) 0.67f else 0.78f)
        val camWorldX = engine.camX + engine.shakeX
        val camWorldY = engine.camY - 0.98f + engine.shakeY

        fun wx(x: Float): Float = w * 0.5f + (x - camWorldX) * ppu
        fun wy(y: Float): Float = groundScreenY - (y - camWorldY) * ppu

        // 1. Subtle atmospheric vignette preserving crisp Bloody Bastards courtyard pixel art
        val flicker = 0.92f + sin(frameTimeSec * 7.3f) * 0.05f + cos(frameTimeSec * 13.1f) * 0.03f
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(
                    Color(0x520C0A09),
                    Color(0x00000000),
                    Color(0x1814100C),
                    Color(0x580C0908),
                ),
                startY = 0f,
                endY = h,
            ),
        )

        // Warm flickering brazier halos matching courtyard fire pots
        val brazierGlowR = w * 0.22f
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color(0x55FF9430).copy(alpha = 0.24f * flicker), Color.Transparent),
                center = Offset(w * 0.305f, h * 0.72f),
                radius = brazierGlowR,
            ),
            radius = brazierGlowR,
            center = Offset(w * 0.305f, h * 0.72f),
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color(0x55FF8C2A).copy(alpha = 0.24f * flicker), Color.Transparent),
                center = Offset(w * 0.695f, h * 0.72f),
                radius = brazierGlowR,
            ),
            radius = brazierGlowR,
            center = Offset(w * 0.695f, h * 0.72f),
        )

        // 2. Translucent contact tint & cobblestone horizon line so backdrop stones stay visible
        val floorTopY = wy(0.02f)
        val leftPostX = wx(-PhysicsEngine.ARENA_HALF_WIDTH + 0.1f)
        val rightPostX = wx(PhysicsEngine.ARENA_HALF_WIDTH - 0.1f)
        val torchY = wy(2.05f)
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(Color(0x38120E0B), Color(0x550C0907), Color(0x88080605)),
                startY = floorTopY - 0.04f * ppu,
                endY = h,
            ),
            topLeft = Offset(0f, floorTopY - 0.04f * ppu),
            size = Size(w, h - floorTopY + 0.04f * ppu),
        )
        drawLine(
            color = inkColor.copy(alpha = 0.55f),
            start = Offset(0f, floorTopY),
            end = Offset(w, floorTopY),
            strokeWidth = 3f,
        )

        // Boundary iron bollards kept minimal so castle gate & battlements remain clear
        drawArenaFence(leftPostX, rightPostX, floorTopY, torchY, ppu, flicker)

        // Permanent crisp crimson blood puddles soaked across cobblestones
        for (d in engine.bloodDecals) {
            val dx = wx(d.x)
            val radX = d.radiusX * ppu
            val radY = d.radiusY * ppu
            drawOval(
                color = Color(0xFF280504).copy(alpha = d.alpha * 0.9f),
                topLeft = Offset(dx - radX - 2f, floorTopY - radY * 0.25f - 1.5f),
                size = Size(radX * 2f + 4f, radY * 1.45f + 3f),
            )
            drawOval(
                color = Color(0xFF8C140F).copy(alpha = (d.alpha * 1.15f).coerceAtMost(0.95f)),
                topLeft = Offset(dx - radX, floorTopY - radY * 0.25f),
                size = Size(radX * 2f, radY * 1.4f),
            )
        }

        // 3. Dropped weapons resting in the dirt
        for (dw in engine.droppedWeapons) {
            drawDroppedWeapon(dw, ::wx, ::wy, ppu)
        }

        // 4. Cast shadows under both fighters
        drawShadow(engine.player, ::wx, floorTopY, ppu)
        drawShadow(engine.enemy, ::wx, floorTopY, ppu)

        // 5. Render enemy behind player during close overlap unless enemy is standing & player fallen
        if (engine.enemy.isFallen && !engine.player.isFallen) {
            drawFighter(engine.enemy, ::wx, ::wy, ppu, frameTimeSec)
            drawFighter(engine.player, ::wx, ::wy, ppu, frameTimeSec)
        } else {
            drawFighter(engine.enemy, ::wx, ::wy, ppu, frameTimeSec)
            drawFighter(engine.player, ::wx, ::wy, ppu, frameTimeSec)
        }

        // 6. Subtle diegetic blade-guidance arc for the player
        if (!engine.player.isFallen && engine.outcome == BoutOutcome.NONE) {
            drawPlayerBladeGuide(engine.player, ::wx, ::wy, ppu)
        }

        // 7. Sparks, blood spray, dust puffs, wood splinters, shock rings
        for (p in engine.particles) {
            val alpha = (p.life / p.maxLife).coerceIn(0f, 1f)
            val px = wx(p.x)
            val py = wy(p.y)
            when (p.kind) {
                ParticleKind.SPARK -> {
                    val tailX = px - p.vx * 0.016f * ppu
                    val tailY = py + p.vy * 0.016f * ppu
                    drawLine(
                        color = Color(p.colorHex).copy(alpha = alpha),
                        start = Offset(tailX, tailY),
                        end = Offset(px, py),
                        strokeWidth = max(2f, p.size * ppu * 0.9f),
                        cap = StrokeCap.Round,
                    )
                }
                ParticleKind.BLOOD -> {
                    drawCircle(
                        color = Color(p.colorHex).copy(alpha = alpha * 0.95f),
                        radius = max(2.2f, p.size * ppu),
                        center = Offset(px, py),
                    )
                }
                ParticleKind.DUST -> {
                    val expand = 1f + (1f - alpha) * 1.4f
                    drawCircle(
                        color = Color(p.colorHex).copy(alpha = alpha * 0.34f),
                        radius = p.size * ppu * expand,
                        center = Offset(px, py),
                    )
                }
                ParticleKind.WOOD -> {
                    drawRect(
                        color = Color(p.colorHex).copy(alpha = alpha),
                        topLeft = Offset(px - 3f, py - 2f),
                        size = Size(p.size * ppu * 1.6f, p.size * ppu * 0.7f),
                    )
                }
                ParticleKind.SHOCK_RING -> {
                    val rad = (p.size + (1f - alpha) * 0.38f) * ppu
                    drawCircle(
                        color = Color(p.colorHex).copy(alpha = alpha * 0.75f),
                        radius = rad,
                        center = Offset(px, py),
                        style = Stroke(width = max(2f, 5f * alpha)),
                    )
                }
            }
        }

        // 8. Drifting warm embers in the air for cinematic atmosphere
        for (i in 0 until 8) {
            val seed = i * 1.37f
            val ex = ((seed * 197f + frameTimeSec * (18f + i * 3f)) % (w + 40f)) - 20f
            val ey = (h * 0.65f) - ((seed * 113f + frameTimeSec * (26f + i * 5f)) % (h * 0.58f))
            val ea = (0.28f + sin(frameTimeSec * 3.1f + seed) * 0.16f).coerceIn(0.08f, 0.5f)
            drawCircle(
                color = Color(0xFFFFB25A).copy(alpha = ea),
                radius = 2.2f + (i % 3) * 0.9f,
                center = Offset(ex, ey),
            )
        }

        // 9. Floating combat callouts (VISOR GAP!, PARRY, DEFLECTED, etc.)
        for (c in engine.callouts) {
            val alpha = (c.life / c.maxLife).coerceIn(0f, 1f)
            val cx = wx(c.x)
            val cy = wy(c.y)
            val textSizePx = (if (c.isCritical) 0.19f else 0.135f) * ppu
            calloutPaint.textSize = textSizePx.coerceIn(22f, 54f)
            calloutStrokePaint.textSize = calloutPaint.textSize
            calloutPaint.color = android.graphics.Color.argb(
                (alpha * 255).toInt(),
                ((c.colorHex shr 16) and 0xFF).toInt(),
                ((c.colorHex shr 8) and 0xFF).toInt(),
                (c.colorHex and 0xFF).toInt(),
            )
            calloutStrokePaint.alpha = (alpha * 220).toInt()
            drawContext.canvas.nativeCanvas.drawText(c.text, cx, cy, calloutStrokePaint)
            drawContext.canvas.nativeCanvas.drawText(c.text, cx, cy, calloutPaint)
        }

        // 10. Low-HP arterial edge vignette on player injury
        if (engine.player.hp < 0.42f || engine.player.bleedRate > 0.006f) {
            val pulse = 0.72f + sin(frameTimeSec * 5.2f) * 0.28f
            val intensity = ((0.45f - engine.player.hp).coerceAtLeast(0.08f) * 1.15f * pulse).coerceAtMost(0.55f)
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(Color.Transparent, Color(0xFF7E120E).copy(alpha = intensity)),
                    center = Offset(w * 0.5f, h * 0.45f),
                    radius = max(w, h) * 0.72f,
                ),
            )
        }
    }

    private fun DrawScope.drawArenaFence(
        leftX: Float,
        rightX: Float,
        floorY: Float,
        torchY: Float,
        ppu: Float,
        flicker: Float,
    ) {
        val postW = 0.11f * ppu
        val postH = 1.05f * ppu
        val iron = Color(0xFF2B2827)
        val rim = Color(0xFF565250)

        fun drawBollard(bx: Float) {
            val top = floorY - postH
            drawRect(inkColor, Offset(bx - postW * 0.5f - 3f, top - 3f), Size(postW + 6f, postH + 6f))
            drawRect(iron, Offset(bx - postW * 0.5f, top), Size(postW, postH))
            drawRect(rim, Offset(bx - postW * 0.32f, top), Size(postW * 0.22f, postH))
            val cap = Path().apply {
                moveTo(bx - postW * 0.7f, top)
                lineTo(bx, top - 0.14f * ppu)
                lineTo(bx + postW * 0.7f, top)
                close()
            }
            drawPath(cap, iron)
            drawPath(cap, inkColor, style = Stroke(width = 3f, join = StrokeJoin.Round))
            // Small brazier flame tip
            val fy = top - 0.22f * ppu
            drawCircle(Color(0xFFFF8F26).copy(alpha = 0.78f * flicker), 0.065f * ppu, Offset(bx, fy))
            drawCircle(Color(0xFFFFE59E).copy(alpha = 0.9f), 0.028f * ppu, Offset(bx, fy + 0.01f * ppu))
        }

        if (leftX > -120f) drawBollard(leftX)
        if (rightX < size.width + 120f) drawBollard(rightX)
    }

    private fun DrawScope.drawShadow(f: Fighter, wx: (Float) -> Float, floorY: Float, ppu: Float) {
        val sx = wx(f.pelvisPos.x)
        val radX = (if (f.isFallen) 0.72f else 0.38f) * ppu
        val radY = 0.065f * ppu
        drawOval(
            color = Color(0x70070504),
            topLeft = Offset(sx - radX, floorY - radY * 0.5f),
            size = Size(radX * 2f, radY * 1.9f),
        )
    }

    private fun DrawScope.drawFighter(
        f: Fighter,
        wx: (Float) -> Float,
        wy: (Float) -> Float,
        ppu: Float,
        frameTimeSec: Float,
    ) {
        val metal = Color(f.metalTintHex)
        val metalHighlight = Color(
            red = (metal.red * 1.24f).coerceAtMost(1f),
            green = (metal.green * 1.24f).coerceAtMost(1f),
            blue = (metal.blue * 1.28f).coerceAtMost(1f),
        )
        val metalDark = Color(metal.red * 0.58f, metal.green * 0.58f, metal.blue * 0.60f)
        val tunic = Color(f.tunicColorHex)
        val tunicDark = Color(tunic.red * 0.65f, tunic.green * 0.65f, tunic.blue * 0.65f)
        val leather = Color(0xFF3E2B1D)
        val flash = if (f.hitFlashTimer > 0f) (f.hitFlashTimer / 0.20f) else 0f

        val pelvis = Offset(wx(f.pelvisPos.x), wy(f.pelvisPos.y))
        val chest = Offset(wx(f.chestPos.x), wy(f.chestPos.y))
        val neck = Offset(wx(f.neckPos.x), wy(f.neckPos.y))
        val head = Offset(wx(f.headPos.x), wy(f.headPos.y))
        val fShoulder = Offset(wx(f.frontShoulderPos.x), wy(f.frontShoulderPos.y))
        val fElbow = Offset(wx(f.frontElbowPos.x), wy(f.frontElbowPos.y))
        val fHand = Offset(wx(f.handX), wy(f.handY))
        val oShoulder = Offset(wx(f.chestPos.x - f.facing * 0.06f), wy(f.chestPos.y))
        val oElbow = Offset(wx(f.offElbowPos.x), wy(f.offElbowPos.y))
        val oHand = Offset(wx(f.offHandPos.x), wy(f.offHandPos.y))
        val fKnee = Offset(wx(f.frontKneePos.x), wy(f.frontKneePos.y))
        val fFoot = Offset(wx(f.frontFootPos.x), wy(f.frontFootPos.y))
        val bKnee = Offset(wx(f.backKneePos.x), wy(f.backKneePos.y))
        val bFoot = Offset(wx(f.backFootPos.x), wy(f.backFootPos.y))

        val inkW = (0.022f * ppu).coerceIn(2.6f, 5.5f)
        val legArmorColor = if (f.tier.armorLegs > 0.5f) metalDark else tunicDark
        val frontLegColor = if (f.tier.armorLegs > 0.5f) metal else tunic
        val armArmorColor = if (f.tier.armorArms > 0.4f) metal else tunic

        // Cape / tattered surcoat tail behind body for Soldier+ tiers
        if (f.tier.tierNumber >= 3 && !f.isFallen) {
            val capePath = Path().apply {
                moveTo(wx(f.capePoints[0].x), wy(f.capePoints[0].y))
                lineTo(wx(f.capePoints[1].x), wy(f.capePoints[1].y))
                lineTo(wx(f.capePoints[2].x), wy(f.capePoints[2].y))
                lineTo(wx(f.capePoints[3].x) - f.facing * 0.16f * ppu, wy(f.capePoints[3].y))
                lineTo(wx(f.capePoints[3].x) - f.facing * 0.05f * ppu, wy(f.capePoints[3].y) - 0.06f * ppu)
                lineTo(wx(f.capePoints[2].x) - f.facing * 0.10f * ppu, wy(f.capePoints[2].y) - 0.04f * ppu)
                close()
            }
            drawPath(capePath, color = tunicDark.copy(alpha = 0.96f))
            drawPath(capePath, color = inkColor, style = Stroke(width = inkW, join = StrokeJoin.Round))
        }

        // Back leg (chunky inked Bloody Bastards silhouette)
        drawLimb(pelvis, bKnee, 0.155f * ppu, legArmorColor, inkW)
        drawLimb(bKnee, bFoot, 0.13f * ppu, if (f.tier.armorLegs > 0.65f) metalDark else leather, inkW)
        drawBoot(bFoot, f.facing, ppu, if (f.tier.armorLegs > 0.68f) metalDark else leather, inkW)

        // Back arm
        drawLimb(oShoulder, oElbow, 0.125f * ppu, if (f.tier.armorArms > 0.4f) metalDark else tunicDark, inkW)
        drawLimb(oElbow, oHand, 0.11f * ppu, if (f.tier.armorArms > 0.4f) metalDark else leather, inkW)

        // Chainmail hauberk skirt behind hips
        if (f.tier.tierNumber >= 2) {
            drawLimb(pelvis, Offset(pelvis.x, pelvis.y + 0.18f * ppu), 0.28f * ppu, Color(0xFF474A52), inkW)
        }

        // Front leg
        drawLimb(pelvis, fKnee, 0.165f * ppu, frontLegColor, inkW)
        if (f.tier.armorLegs > 0.5f) {
            drawCircle(inkColor, 0.088f * ppu + inkW * 0.6f, fKnee)
            drawCircle(metalHighlight, 0.084f * ppu, fKnee)
            drawCircle(metalDark, 0.032f * ppu, fKnee)
        }
        drawLimb(fKnee, fFoot, 0.135f * ppu, if (f.tier.armorLegs > 0.65f) metal else leather, inkW)
        drawBoot(fFoot, f.facing, ppu, if (f.tier.armorLegs > 0.68f) metal else leather, inkW)

        // Torso (chunky inked gambeson / brigandine / gothic cuirass)
        val torsoColor = when {
            flash > 0.2f && f.hitFlashZone == HitZone.TORSO -> Color(0xFFE05A47)
            f.tier.armorTorso >= 0.72f -> metal
            else -> tunic
        }
        drawTorsoArmor(pelvis, chest, f.tier, torsoColor, metalHighlight, metalDark, tunicDark, ppu, inkW)

        // Persistent gritty blood smears on damaged torso
        if (f.woundCount > 0) {
            val smearAlpha = (0.50f + f.woundCount * 0.12f).coerceAtMost(0.95f)
            val cx = (pelvis.x + chest.x) * 0.5f + f.facing * 0.04f * ppu
            val cy = (pelvis.y + chest.y) * 0.5f
            val rWound = (0.055f + f.woundCount * 0.015f).coerceAtMost(0.115f) * ppu
            drawCircle(Color(0xFF8C140F).copy(alpha = smearAlpha), rWound, Offset(cx, cy))
            drawLine(
                Color(0xFF6A0D0A).copy(alpha = smearAlpha),
                Offset(cx - f.facing * 0.03f * ppu, cy),
                Offset(cx - f.facing * 0.05f * ppu, cy + 0.13f * ppu),
                strokeWidth = 0.028f * ppu,
                cap = StrokeCap.Round,
            )
        }

        // Neck gorget / chainmail collar
        drawLimb(chest, neck, 0.13f * ppu, if (f.tier.armorNeck > 0.4f) metalDark else Color(0xFF9C7A63), inkW)
        if (flash > 0.2f && f.hitFlashZone == HitZone.NECK) {
            drawCircle(Color(0xFFFF4D40).copy(alpha = 0.75f), 0.085f * ppu, neck)
        }

        // Expressive Bloody Bastards head & inked helmet
        drawHelmet(
            head = head,
            facing = f.facing,
            tier = f.tier,
            metal = metal,
            metalHighlight = metalHighlight,
            metalDark = metalDark,
            tunic = tunic,
            ppu = ppu,
            inkW = inkW,
            isFlashing = flash > 0.2f && f.hitFlashZone == HitZone.HEAD,
            isWounded = f.woundCount > 0 && f.zoneHp[HitZone.HEAD.ordinal] < 0.8f,
            isPlayer = f.isPlayer,
            isBoss = f.isBoss,
        )

        // Subtle player identity arrow overhead
        if (f.isPlayer && !f.isFallen) {
            val bob = sin(frameTimeSec * 4.5f) * 0.015f * ppu
            val markerPath = Path().apply {
                moveTo(head.x, head.y - 0.30f * ppu + bob)
                lineTo(head.x - 0.065f * ppu, head.y - 0.39f * ppu + bob)
                lineTo(head.x + 0.065f * ppu, head.y - 0.39f * ppu + bob)
                close()
            }
            drawPath(markerPath, Color(0xFFE5C57B))
            drawPath(markerPath, inkColor, style = Stroke(width = 2.5f, join = StrokeJoin.Round))
        }

        // Crisp swing ribbon trail
        if (!f.isFallen && f.trail.size >= 2) {
            val trailPath = Path()
            for (i in f.trail.indices) {
                val s = f.trail[i]
                val p = Offset(wx(s.tipX), wy(s.tipY))
                if (i == 0) trailPath.moveTo(p.x, p.y) else trailPath.lineTo(p.x, p.y)
            }
            drawPath(
                path = trailPath,
                color = if (f.isPlayer) Color(0x66FFE2A8) else Color(0x55D5DCE4),
                style = Stroke(width = (f.weapon.bladeThickness * ppu * 1.45f).coerceIn(5f, 16f), cap = StrokeCap.Round),
            )
        }

        // Active weapon
        if (!f.isFallen && !f.hasDroppedWeapon) {
            drawWeaponInHand(f, wx, wy, ppu)
        }

        // Front sword arm & inked pauldron/couter/gauntlet drawn OVER weapon grip
        drawLimb(fShoulder, fElbow, 0.14f * ppu, armArmorColor, inkW)
        if (f.tier.tierNumber >= 3) {
            drawCircle(inkColor, 0.112f * ppu + inkW * 0.6f, fShoulder)
            drawCircle(metalHighlight, 0.108f * ppu, fShoulder)
            drawCircle(metalDark, 0.068f * ppu, Offset(fShoulder.x - f.facing * 0.01f * ppu, fShoulder.y + 0.025f * ppu))
            drawCircle(inkColor, 0.072f * ppu + inkW * 0.5f, fElbow)
            drawCircle(metalDark, 0.068f * ppu, fElbow)
        }
        drawLimb(fElbow, fHand, 0.118f * ppu, if (f.tier.armorArms > 0.4f) metal else leather, inkW)
        drawCircle(inkColor, 0.068f * ppu + inkW * 0.5f, fHand)
        drawCircle(if (f.tier.armorArms > 0.4f) metalHighlight else leather, 0.064f * ppu, fHand)

        // Shield or off-hand half-swording grip
        if (f.weapon.hasShield && !f.isFallen) {
            drawShield(Offset(wx(f.shieldX), wy(f.shieldY)), f.weapon, f.tunicColorHex, metal, ppu)
        } else if (f.gripMode == GripMode.HALF_SWORD && !f.isFallen) {
            drawCircle(inkColor, 0.062f * ppu + inkW * 0.5f, oHand)
            drawCircle(if (f.tier.armorArms > 0.4f) metal else leather, 0.058f * ppu, oHand)
        }
    }

    private fun DrawScope.drawTorsoArmor(
        pelvis: Offset,
        chest: Offset,
        tier: ArmorTier,
        torsoColor: Color,
        metalHighlight: Color,
        metalDark: Color,
        tunicDark: Color,
        ppu: Float,
        inkW: Float,
    ) {
        val mid = Offset((pelvis.x + chest.x) * 0.5f, (pelvis.y + chest.y) * 0.5f)
        val angleDeg = (atan2(chest.y - pelvis.y, chest.x - pelvis.x) * 180.0 / PI).toFloat() + 90f
        val torsoH = (pelvis - chest).getDistance() * 1.24f
        val torsoW = (if (tier.armorTorso > 0.6f) 0.39f else 0.35f) * ppu

        rotate(degrees = angleDeg, pivot = mid) {
            val cr = CornerRadius(torsoW * 0.24f, torsoW * 0.24f)
            // Bold black ink border around chunky torso
            drawRoundRect(
                color = inkColor,
                topLeft = Offset(mid.x - torsoW * 0.5f - inkW, mid.y - torsoH * 0.5f - inkW),
                size = Size(torsoW + inkW * 2f, torsoH + inkW * 2f),
                cornerRadius = cr,
            )
            drawRoundRect(
                color = torsoColor,
                topLeft = Offset(mid.x - torsoW * 0.5f, mid.y - torsoH * 0.5f),
                size = Size(torsoW, torsoH),
                cornerRadius = cr,
            )
            // Flat-shaded cel shadow band down back edge
            drawRect(
                color = inkColor.copy(alpha = 0.20f),
                topLeft = Offset(mid.x - torsoW * 0.48f, mid.y - torsoH * 0.46f),
                size = Size(torsoW * 0.30f, torsoH * 0.90f),
            )
            // Leather sword belt + bold brass buckle
            drawRect(
                color = inkColor,
                topLeft = Offset(mid.x - torsoW * 0.52f - 2f, mid.y + torsoH * 0.22f - 2f),
                size = Size(torsoW * 1.04f + 4f, 0.068f * ppu + 4f),
            )
            drawRect(
                color = Color(0xFF3E291B),
                topLeft = Offset(mid.x - torsoW * 0.52f, mid.y + torsoH * 0.22f),
                size = Size(torsoW * 1.04f, 0.068f * ppu),
            )
            drawRect(
                color = Color(0xFFD6AE5A),
                topLeft = Offset(mid.x - 0.036f * ppu, mid.y + torsoH * 0.21f),
                size = Size(0.072f * ppu, 0.088f * ppu),
            )
            drawRect(
                color = inkColor,
                topLeft = Offset(mid.x - 0.036f * ppu, mid.y + torsoH * 0.21f),
                size = Size(0.072f * ppu, 0.088f * ppu),
                style = Stroke(width = 2.2f),
            )

            if (tier.armorTorso >= 0.72f) {
                // Chunky gothic plate specular bar + waist fauld lines
                drawLine(
                    color = metalHighlight.copy(alpha = 0.88f),
                    start = Offset(mid.x + torsoW * 0.14f, mid.y - torsoH * 0.38f),
                    end = Offset(mid.x + torsoW * 0.10f, mid.y + torsoH * 0.14f),
                    strokeWidth = 0.045f * ppu,
                    cap = StrokeCap.Square,
                )
                drawLine(
                    color = inkColor,
                    start = Offset(mid.x - torsoW * 0.48f, mid.y + torsoH * 0.06f),
                    end = Offset(mid.x + torsoW * 0.48f, mid.y + torsoH * 0.06f),
                    strokeWidth = inkW * 0.85f,
                )
                // Tasset rivets
                for (rx in listOf(-0.28f, 0f, 0.28f)) {
                    drawCircle(metalDark, 0.018f * ppu, Offset(mid.x + torsoW * rx, mid.y + torsoH * 0.38f))
                }
            } else if (tier.armorTorso >= 0.45f) {
                // Riveted brigandine grid
                for (ry in listOf(-0.30f, -0.10f, 0.10f)) {
                    drawLine(inkColor.copy(alpha = 0.45f), Offset(mid.x - torsoW * 0.46f, mid.y + torsoH * ry), Offset(mid.x + torsoW * 0.46f, mid.y + torsoH * ry), strokeWidth = 2f)
                    for (rx in listOf(-0.26f, 0f, 0.26f)) {
                        drawCircle(Color(0xFFD6AE5A), 0.018f * ppu, Offset(mid.x + torsoW * rx, mid.y + torsoH * ry))
                    }
                }
            } else {
                // Padded gambeson ribs
                for (rx in listOf(-0.26f, 0f, 0.26f)) {
                    drawLine(
                        color = inkColor.copy(alpha = 0.55f),
                        start = Offset(mid.x + torsoW * rx, mid.y - torsoH * 0.45f),
                        end = Offset(mid.x + torsoW * rx, mid.y + torsoH * 0.22f),
                        strokeWidth = 2.6f,
                    )
                }
            }
        }
    }

    private fun DrawScope.drawHelmet(
        head: Offset,
        facing: Float,
        tier: ArmorTier,
        metal: Color,
        metalHighlight: Color,
        metalDark: Color,
        tunic: Color,
        ppu: Float,
        inkW: Float,
        isFlashing: Boolean,
        isWounded: Boolean,
        isPlayer: Boolean,
        isBoss: Boolean,
    ) {
        val r = 0.155f * ppu // Slightly chunkier Bloody Bastards head/helm silhouette
        if (isFlashing) {
            drawCircle(Color(0xFFFF4D40).copy(alpha = 0.60f), r * 1.45f, head)
        }
        when (tier.helmStyle) {
            HelmStyle.NONE -> {
                // Expressive bare head with cloth coif, stern brow & beard stubble
                drawCircle(inkColor, r * 0.96f + inkW, head)
                drawCircle(Color(0xFFCDA586), r * 0.94f, head)
                // Stubble jaw shade
                drawArc(
                    color = Color(0xFF5C4332).copy(alpha = 0.55f),
                    startAngle = 15f,
                    sweepAngle = 150f,
                    useCenter = true,
                    topLeft = Offset(head.x - r * 0.90f, head.y - r * 0.42f),
                    size = Size(r * 1.80f, r * 1.32f),
                )
                // Coif hood
                drawArc(
                    color = tunic,
                    startAngle = if (facing > 0) 115f else -65f,
                    sweepAngle = 190f,
                    useCenter = true,
                    topLeft = Offset(head.x - r, head.y - r * 1.05f),
                    size = Size(r * 2f, r * 2.08f),
                )
                drawArc(
                    color = inkColor,
                    startAngle = if (facing > 0) 115f else -65f,
                    sweepAngle = 190f,
                    useCenter = false,
                    topLeft = Offset(head.x - r, head.y - r * 1.05f),
                    size = Size(r * 2f, r * 2.08f),
                    style = Stroke(width = inkW),
                )
                // Angry brow & dark eye
                drawLine(
                    inkColor,
                    Offset(head.x + facing * r * 0.16f, head.y - r * 0.24f),
                    Offset(head.x + facing * r * 0.68f, head.y - r * 0.14f),
                    strokeWidth = inkW * 0.95f,
                )
                drawCircle(inkColor, r * 0.12f, Offset(head.x + facing * r * 0.44f, head.y - r * 0.04f))
            }
            HelmStyle.KETTLE -> {
                drawCircle(inkColor, r * 0.90f + inkW, Offset(head.x, head.y + r * 0.10f))
                drawCircle(Color(0xFFC29A7C), r * 0.90f, Offset(head.x, head.y + r * 0.10f))
                drawLine(
                    inkColor,
                    Offset(head.x + facing * r * 0.16f, head.y + r * 0.02f),
                    Offset(head.x + facing * r * 0.66f, head.y + r * 0.08f),
                    strokeWidth = inkW * 0.85f,
                )
                drawCircle(inkColor, r * 0.11f, Offset(head.x + facing * r * 0.42f, head.y + r * 0.18f))
                drawArc(metal, 180f, 180f, true, Offset(head.x - r * 1.04f, head.y - r * 1.12f), Size(r * 2.08f, r * 1.92f))
                drawArc(inkColor, 180f, 180f, true, Offset(head.x - r * 1.04f, head.y - r * 1.12f), Size(r * 2.08f, r * 1.92f), style = Stroke(width = inkW))
                // Bold brim
                drawLine(inkColor, Offset(head.x - r * 1.54f, head.y - r * 0.08f), Offset(head.x + r * 1.54f, head.y - r * 0.08f), strokeWidth = 0.068f * ppu + inkW * 1.3f, cap = StrokeCap.Round)
                drawLine(metalHighlight, Offset(head.x - r * 1.48f, head.y - r * 0.08f), Offset(head.x + r * 1.48f, head.y - r * 0.08f), strokeWidth = 0.052f * ppu, cap = StrokeCap.Round)
            }
            HelmStyle.SALLET -> {
                val path = Path().apply {
                    moveTo(head.x - facing * r * 1.58f, head.y + r * 0.42f)
                    lineTo(head.x - facing * r * 0.96f, head.y - r * 0.78f)
                    quadraticTo(head.x, head.y - r * 1.26f, head.x + facing * r * 0.98f, head.y - r * 0.48f)
                    lineTo(head.x + facing * r * 1.18f, head.y + r * 0.28f)
                    lineTo(head.x + facing * r * 0.56f, head.y + r * 0.48f)
                    close()
                }
                drawPath(path, metal)
                drawLine(metalHighlight, Offset(head.x - facing * r * 0.35f, head.y - r * 0.75f), Offset(head.x + facing * r * 0.65f, head.y - r * 0.42f), strokeWidth = 0.036f * ppu, cap = StrokeCap.Round)
                drawPath(path, inkColor, style = Stroke(width = inkW, join = StrokeJoin.Round))
                drawLine(inkColor, Offset(head.x + facing * r * 0.18f, head.y - r * 0.05f), Offset(head.x + facing * r * 1.08f, head.y - r * 0.02f), strokeWidth = 0.044f * ppu, cap = StrokeCap.Square)
            }
            HelmStyle.BASCINET -> {
                val path = Path().apply {
                    moveTo(head.x - facing * r * 0.96f, head.y + r * 0.75f)
                    lineTo(head.x - facing * r * 0.86f, head.y - r * 0.84f)
                    quadraticTo(head.x, head.y - r * 1.40f, head.x + facing * r * 0.94f, head.y - r * 0.46f)
                    lineTo(head.x + facing * r * 1.52f, head.y + r * 0.14f)
                    lineTo(head.x + facing * r * 0.84f, head.y + r * 0.74f)
                    close()
                }
                drawPath(path, metal)
                drawLine(metalHighlight, Offset(head.x - facing * r * 0.18f, head.y - r * 0.88f), Offset(head.x + facing * r * 0.72f, head.y - r * 0.36f), strokeWidth = 0.036f * ppu, cap = StrokeCap.Round)
                drawPath(path, inkColor, style = Stroke(width = inkW, join = StrokeJoin.Round))
                drawLine(inkColor, Offset(head.x + facing * r * 0.30f, head.y - r * 0.18f), Offset(head.x + facing * r * 1.18f, head.y - r * 0.04f), strokeWidth = 0.042f * ppu)
            }
            HelmStyle.ARMET -> {
                val plumeColor = when {
                    isBoss -> Color(0xFFD6AE5A)
                    isPlayer -> Color(0xFFC8A158)
                    else -> Color(0xFF9E1F1A)
                }
                val plume = Path().apply {
                    moveTo(head.x - facing * r * 0.25f, head.y - r * 1.00f)
                    quadraticTo(
                        head.x - facing * r * 1.60f, head.y - r * 1.62f,
                        head.x - facing * r * 1.92f, head.y - r * 0.50f,
                    )
                    quadraticTo(
                        head.x - facing * r * 1.02f, head.y - r * 0.78f,
                        head.x - facing * r * 0.15f, head.y - r * 0.82f,
                    )
                    close()
                }
                drawPath(plume, plumeColor)
                drawPath(plume, inkColor, style = Stroke(width = inkW * 0.85f, join = StrokeJoin.Round))
                val dome = Path().apply {
                    moveTo(head.x - facing * r * 0.94f, head.y + r * 0.82f)
                    lineTo(head.x - facing * r * 0.94f, head.y - r * 0.66f)
                    quadraticTo(head.x, head.y - r * 1.34f, head.x + facing * r * 0.94f, head.y - r * 0.52f)
                    lineTo(head.x + facing * r * 1.30f, head.y + r * 0.16f)
                    lineTo(head.x + facing * r * 0.78f, head.y + r * 0.82f)
                    close()
                }
                drawPath(dome, metal)
                drawLine(metalHighlight, Offset(head.x - facing * r * 0.28f, head.y - r * 0.85f), Offset(head.x + facing * r * 0.66f, head.y - r * 0.40f), strokeWidth = 0.036f * ppu, cap = StrokeCap.Round)
                drawPath(dome, inkColor, style = Stroke(width = inkW, join = StrokeJoin.Round))
                drawLine(inkColor, Offset(head.x + facing * r * 0.24f, head.y - r * 0.10f), Offset(head.x + facing * r * 1.18f, head.y - r * 0.04f), strokeWidth = 0.044f * ppu)
                drawCircle(Color(0xFFD6AE5A), r * 0.15f, Offset(head.x - facing * r * 0.1f, head.y + r * 0.06f))
            }
        }
        if (isWounded) {
            drawLine(
                Color(0xFF9C1611),
                Offset(head.x + facing * r * 0.25f, head.y - r * 0.18f),
                Offset(head.x + facing * r * 0.12f, head.y + r * 0.58f),
                strokeWidth = 0.026f * ppu,
                cap = StrokeCap.Round,
            )
        }
    }

    private fun DrawScope.drawWeaponInHand(f: Fighter, wx: (Float) -> Float, wy: (Float) -> Float, ppu: Float) {
        drawWeaponGeometry(
            weapon = f.weapon,
            pommel = Offset(wx(f.pommelX), wy(f.pommelY)),
            tip = Offset(wx(f.tipX), wy(f.tipY)),
            ppu = ppu,
            isHalfSword = f.gripMode == GripMode.HALF_SWORD,
        )
    }

    private fun DrawScope.drawDroppedWeapon(dw: DroppedWeapon, wx: (Float) -> Float, wy: (Float) -> Float, ppu: Float) {
        val half = dw.weapon.totalLength * 0.5f
        val c = cos(dw.angle)
        val s = sin(dw.angle)
        drawWeaponGeometry(
            weapon = dw.weapon,
            pommel = Offset(wx(dw.x - c * half), wy(dw.y - s * half)),
            tip = Offset(wx(dw.x + c * half), wy(dw.y + s * half)),
            ppu = ppu,
            isHalfSword = false,
        )
    }

    internal fun DrawScope.drawWeaponGeometry(
        weapon: WeaponType,
        pommel: Offset,
        tip: Offset,
        ppu: Float,
        isHalfSword: Boolean,
    ) {
        val dx = tip.x - pommel.x
        val dy = tip.y - pommel.y
        val len = max(1f, (tip - pommel).getDistance())
        val ux = dx / len
        val uy = dy / len
        val nx = -uy
        val ny = ux

        val bladeStart = Offset(pommel.x + dx * weapon.bladeStartFrac, pommel.y + dy * weapon.bladeStartFrac)
        val thick = weapon.bladeThickness * ppu
        val wInk = (0.015f * ppu).coerceIn(2.0f, 4.2f)
        val inkStroke = Stroke(width = wInk, join = StrokeJoin.Round, cap = StrokeCap.Round)

        fun DrawScope.drawInkedLine(color: Color, start: Offset, end: Offset, strokeWidth: Float, cap: StrokeCap = StrokeCap.Round) {
            drawLine(inkColor, start, end, strokeWidth = strokeWidth + wInk * 1.85f, cap = cap)
            drawLine(color, start, end, strokeWidth = strokeWidth, cap = cap)
        }

        fun DrawScope.drawInkedPath(path: Path, color: Color) {
            drawPath(path, color)
            drawPath(path, inkColor, style = inkStroke)
        }

        when (weapon.visual) {
            WeaponVisual.POLEAXE -> {
                drawInkedLine(Color(0xFF5D422A), pommel, tip, 0.046f * ppu)
                val headCenter = Offset(pommel.x + dx * 0.80f, pommel.y + dy * 0.80f)
                val spikePath = Path().apply {
                    moveTo(headCenter.x + nx * 0.036f * ppu, headCenter.y + ny * 0.036f * ppu)
                    lineTo(tip.x, tip.y)
                    lineTo(headCenter.x - nx * 0.036f * ppu, headCenter.y - ny * 0.036f * ppu)
                    close()
                }
                drawInkedPath(spikePath, Color(0xFFBEC5CE))
                val axe = Path().apply {
                    moveTo(headCenter.x - ux * 0.08f * ppu, headCenter.y - uy * 0.08f * ppu)
                    lineTo(headCenter.x + nx * 0.19f * ppu + ux * 0.11f * ppu, headCenter.y + ny * 0.19f * ppu + uy * 0.11f * ppu)
                    quadraticTo(
                        headCenter.x + nx * 0.23f * ppu, headCenter.y + ny * 0.23f * ppu,
                        headCenter.x + nx * 0.15f * ppu - ux * 0.11f * ppu, headCenter.y + ny * 0.15f * ppu - uy * 0.11f * ppu,
                    )
                    close()
                }
                drawInkedPath(axe, Color(0xFFCED4DC))
                val hammerTopLeft = Offset(headCenter.x - nx * 0.14f * ppu - 0.04f * ppu, headCenter.y - ny * 0.14f * ppu - 0.04f * ppu)
                val hammerSize = Size(0.08f * ppu, 0.08f * ppu)
                drawRect(Color(0xFF8C929A), hammerTopLeft, hammerSize)
                drawRect(inkColor, hammerTopLeft, hammerSize, style = inkStroke)
            }
            WeaponVisual.HALBERD -> {
                drawInkedLine(Color(0xFF563D27), pommel, tip, 0.044f * ppu)
                val headCenter = Offset(pommel.x + dx * 0.76f, pommel.y + dy * 0.76f)
                val pike = Path().apply {
                    moveTo(headCenter.x + nx * 0.042f * ppu, headCenter.y + ny * 0.042f * ppu)
                    lineTo(tip.x, tip.y)
                    lineTo(headCenter.x - nx * 0.042f * ppu, headCenter.y - ny * 0.042f * ppu)
                    close()
                }
                drawInkedPath(pike, Color(0xFFD0D6DE))
                val axe = Path().apply {
                    moveTo(headCenter.x - ux * 0.06f * ppu, headCenter.y - uy * 0.06f * ppu)
                    lineTo(headCenter.x + nx * 0.22f * ppu + ux * 0.14f * ppu, headCenter.y + ny * 0.22f * ppu + uy * 0.14f * ppu)
                    lineTo(headCenter.x + nx * 0.20f * ppu - ux * 0.14f * ppu, headCenter.y + ny * 0.20f * ppu - uy * 0.14f * ppu)
                    close()
                }
                drawInkedPath(axe, Color(0xFFC2C9D2))
                // Rear curved beak/hook
                val hook = Path().apply {
                    moveTo(headCenter.x - nx * 0.02f * ppu, headCenter.y - ny * 0.02f * ppu)
                    lineTo(headCenter.x - nx * 0.18f * ppu - ux * 0.06f * ppu, headCenter.y - ny * 0.18f * ppu - uy * 0.06f * ppu)
                    lineTo(headCenter.x - nx * 0.06f * ppu + ux * 0.04f * ppu, headCenter.y - ny * 0.06f * ppu + uy * 0.04f * ppu)
                    close()
                }
                drawInkedPath(hook, Color(0xFF9EA5AF))
            }
            WeaponVisual.BILLHOOK -> {
                drawInkedLine(Color(0xFF5D4630), pommel, bladeStart, 0.044f * ppu)
                val hookPath = Path().apply {
                    moveTo(bladeStart.x - nx * 0.04f * ppu, bladeStart.y - ny * 0.04f * ppu)
                    lineTo(bladeStart.x + ux * 0.28f * ppu + nx * 0.02f * ppu, bladeStart.y + uy * 0.28f * ppu + ny * 0.02f * ppu)
                    quadraticTo(
                        tip.x + nx * 0.16f * ppu, tip.y + ny * 0.16f * ppu,
                        tip.x, tip.y,
                    )
                    lineTo(bladeStart.x + ux * 0.14f * ppu - nx * 0.07f * ppu, bladeStart.y + uy * 0.14f * ppu - ny * 0.07f * ppu)
                    close()
                }
                drawInkedPath(hookPath, Color(0xFFB5BCC4))
            }
            WeaponVisual.SPEAR -> {
                drawInkedLine(Color(0xFF6B4E34), pommel, bladeStart, 0.038f * ppu)
                val spearHead = Path().apply {
                    moveTo(bladeStart.x + nx * 0.052f * ppu, bladeStart.y + ny * 0.052f * ppu)
                    lineTo(tip.x, tip.y)
                    lineTo(bladeStart.x - nx * 0.052f * ppu, bladeStart.y - ny * 0.052f * ppu)
                    close()
                }
                drawInkedPath(spearHead, Color(0xFFD5DCE4))
                // Boar lugs cross-bar
                drawInkedLine(
                    Color(0xFF8C929A),
                    Offset(bladeStart.x + nx * 0.11f * ppu, bladeStart.y + ny * 0.11f * ppu),
                    Offset(bladeStart.x - nx * 0.11f * ppu, bladeStart.y - ny * 0.11f * ppu),
                    max(3f, 0.026f * ppu),
                )
            }
            WeaponVisual.BATTLE_AXE -> {
                drawInkedLine(Color(0xFF523823), pommel, tip, 0.046f * ppu)
                val headCenter = Offset(pommel.x + dx * 0.80f, pommel.y + dy * 0.80f)
                val beard = Path().apply {
                    moveTo(headCenter.x - ux * 0.05f * ppu, headCenter.y - uy * 0.05f * ppu)
                    lineTo(headCenter.x + nx * 0.24f * ppu + ux * 0.12f * ppu, headCenter.y + ny * 0.24f * ppu + uy * 0.12f * ppu)
                    quadraticTo(
                        headCenter.x + nx * 0.30f * ppu - ux * 0.04f * ppu, headCenter.y + ny * 0.30f * ppu - uy * 0.04f * ppu,
                        headCenter.x + nx * 0.16f * ppu - ux * 0.22f * ppu, headCenter.y + ny * 0.16f * ppu - uy * 0.22f * ppu,
                    )
                    lineTo(headCenter.x - ux * 0.10f * ppu, headCenter.y - uy * 0.10f * ppu)
                    close()
                }
                drawPath(beard, Color(0xFFC4CBD4))
                drawLine(
                    Color(0xFFF0F4F8).copy(alpha = 0.8f),
                    Offset(headCenter.x + nx * 0.23f * ppu + ux * 0.09f * ppu, headCenter.y + ny * 0.23f * ppu + uy * 0.09f * ppu),
                    Offset(headCenter.x + nx * 0.17f * ppu - ux * 0.17f * ppu, headCenter.y + ny * 0.17f * ppu - uy * 0.17f * ppu),
                    strokeWidth = max(2.2f, 0.018f * ppu),
                )
                drawPath(beard, inkColor, style = inkStroke)
            }
            WeaponVisual.WAR_HAMMER -> {
                drawInkedLine(Color(0xFF4C3524), pommel, tip, 0.044f * ppu)
                val headCenter = Offset(pommel.x + dx * 0.84f, pommel.y + dy * 0.84f)
                // Top thrust spike
                drawInkedLine(Color(0xFFD5DCE4), headCenter, tip, 0.034f * ppu)
                // Piercing crow's beak rear spike
                val beak = Path().apply {
                    moveTo(headCenter.x - nx * 0.02f * ppu + ux * 0.03f * ppu, headCenter.y - ny * 0.02f * ppu + uy * 0.03f * ppu)
                    lineTo(headCenter.x - nx * 0.22f * ppu - ux * 0.03f * ppu, headCenter.y - ny * 0.22f * ppu - uy * 0.03f * ppu)
                    lineTo(headCenter.x - nx * 0.02f * ppu - ux * 0.03f * ppu, headCenter.y - ny * 0.02f * ppu - uy * 0.03f * ppu)
                    close()
                }
                drawInkedPath(beak, Color(0xFFD5DCE4))
                // Flat crushing hammer head
                drawInkedLine(
                    Color(0xFF9EA5AF),
                    Offset(headCenter.x - nx * 0.02f * ppu, headCenter.y - ny * 0.02f * ppu),
                    Offset(headCenter.x + nx * 0.16f * ppu, headCenter.y + ny * 0.16f * ppu),
                    0.085f * ppu,
                    StrokeCap.Square,
                )
            }
            WeaponVisual.MACE -> {
                drawInkedLine(Color(0xFF4C3A2C), pommel, bladeStart, 0.045f * ppu)
                drawInkedLine(Color(0xFF8E959E), bladeStart, tip, 0.068f * ppu)
                val mCenter = Offset(pommel.x + dx * 0.84f, pommel.y + dy * 0.84f)
                drawCircle(inkColor, thick * 0.96f + wInk * 0.9f, mCenter)
                drawCircle(Color(0xFFAEB5BE), thick * 0.94f, mCenter)
                for (a in 0 until 6) {
                    val ang = a * (PI * 2.0 / 6.0).toFloat()
                    drawInkedLine(
                        Color(0xFFD6DCE4),
                        mCenter,
                        Offset(mCenter.x + cos(ang) * thick * 1.15f, mCenter.y + sin(ang) * thick * 1.15f),
                        0.024f * ppu,
                    )
                }
            }
            WeaponVisual.CURVED_MESSER, WeaponVisual.FALCHION -> {
                drawInkedLine(Color(0xFF3D2719), pommel, bladeStart, max(4f, thick * 0.80f))
                drawCircle(inkColor, max(4.5f, thick * 0.78f) + wInk * 0.9f, pommel)
                drawCircle(Color(0xFFC8A158), max(4.5f, thick * 0.78f), pommel)
                val curveAmt = if (weapon.visual == WeaponVisual.CURVED_MESSER) 0.14f else 0.09f
                val bladePath = Path().apply {
                    moveTo(bladeStart.x - nx * thick * 0.48f, bladeStart.y - ny * thick * 0.48f)
                    quadraticTo(
                        (bladeStart.x + tip.x) * 0.5f + nx * ppu * curveAmt,
                        (bladeStart.y + tip.y) * 0.5f + ny * ppu * curveAmt,
                        tip.x, tip.y,
                    )
                    quadraticTo(
                        (bladeStart.x + tip.x) * 0.5f - nx * thick * 0.98f,
                        (bladeStart.y + tip.y) * 0.5f - ny * thick * 0.98f,
                        bladeStart.x + nx * thick * 0.58f, bladeStart.y + ny * thick * 0.58f,
                    )
                    close()
                }
                drawInkedPath(bladePath, Color(0xFFC8CFD8))
                val guardHalf = 0.11f * ppu
                drawInkedLine(
                    Color(0xFFC8A158),
                    Offset(bladeStart.x + nx * guardHalf, bladeStart.y + ny * guardHalf),
                    Offset(bladeStart.x - nx * guardHalf, bladeStart.y - ny * guardHalf),
                    max(4f, 0.032f * ppu),
                )
            }
            else -> {
                // STRAIGHT_SWORD, ESTOC, GREATSWORD, DAGGER
                drawInkedLine(Color(0xFF3A271A), pommel, bladeStart, max(4f, thick * 0.82f))
                drawCircle(inkColor, max(4.5f, thick * 0.96f) + wInk * 0.9f, pommel)
                drawCircle(Color(0xFFC8A158), max(4.5f, thick * 0.96f), pommel)
                val bladePath = Path().apply {
                    moveTo(bladeStart.x + nx * thick * 0.68f, bladeStart.y + ny * thick * 0.68f)
                    lineTo(tip.x, tip.y)
                    lineTo(bladeStart.x - nx * thick * 0.68f, bladeStart.y - ny * thick * 0.68f)
                    close()
                }
                drawPath(bladePath, if (weapon.visual == WeaponVisual.ESTOC) Color(0xFFD5DCE4) else Color(0xFFC8CFD8))
                drawLine(
                    color = Color(0xFFF3F6FA).copy(alpha = 0.88f),
                    start = Offset(bladeStart.x + dx * 0.06f, bladeStart.y + dy * 0.06f),
                    end = Offset(tip.x - ux * 0.08f * ppu, tip.y - uy * 0.08f * ppu),
                    strokeWidth = max(1.8f, thick * 0.28f),
                )
                drawPath(bladePath, inkColor, style = inkStroke)
                val guardHalf = when (weapon.visual) {
                    WeaponVisual.GREATSWORD -> 0.17f
                    WeaponVisual.DAGGER -> 0.075f
                    else -> 0.125f
                } * ppu
                drawInkedLine(
                    Color(0xFFC8A158),
                    Offset(bladeStart.x + nx * guardHalf, bladeStart.y + ny * guardHalf),
                    Offset(bladeStart.x - nx * guardHalf, bladeStart.y - ny * guardHalf),
                    max(4f, 0.036f * ppu),
                )
                // Parrying lugs (pariershaken) for Zweihander
                if (weapon.visual == WeaponVisual.GREATSWORD) {
                    val lugPos = Offset(pommel.x + dx * 0.36f, pommel.y + dy * 0.36f)
                    drawInkedLine(
                        Color(0xFFC8A158),
                        Offset(lugPos.x + nx * 0.11f * ppu, lugPos.y + ny * 0.11f * ppu),
                        Offset(lugPos.x - nx * 0.11f * ppu, lugPos.y - ny * 0.11f * ppu),
                        max(3f, 0.026f * ppu),
                    )
                }
            }
        }

        // Subtle gold glint on blade center when half-swording
        if (isHalfSword) {
            val midGrip = Offset(pommel.x + dx * weapon.halfSwordGripFrac, pommel.y + dy * weapon.halfSwordGripFrac)
            drawCircle(Color(0x99E5C57B), 0.078f * ppu, midGrip, style = Stroke(width = 3f))
        }
    }

    internal fun DrawScope.drawShield(
        pos: Offset,
        weapon: WeaponType,
        tunicColorHex: Long,
        metal: Color,
        ppu: Float,
    ) {
        val r = weapon.shieldRadius * ppu
        val inkW = (0.020f * ppu).coerceIn(2.5f, 5f)
        if (weapon == WeaponType.ARMING_SWORD_SHIELD || weapon == WeaponType.WAR_MACE) {
            val heater = Path().apply {
                moveTo(pos.x - r * 0.85f, pos.y - r * 0.95f)
                lineTo(pos.x + r * 0.85f, pos.y - r * 0.95f)
                lineTo(pos.x + r * 0.80f, pos.y + r * 0.05f)
                quadraticTo(pos.x + r * 0.60f, pos.y + r * 0.85f, pos.x, pos.y + r * 1.15f)
                quadraticTo(pos.x - r * 0.60f, pos.y + r * 0.85f, pos.x - r * 0.80f, pos.y + r * 0.05f)
                close()
            }
            drawPath(heater, Color(tunicColorHex))
            drawLine(Color(0xFFD6AE5A), Offset(pos.x - r * 0.72f, pos.y - r * 0.25f), Offset(pos.x + r * 0.72f, pos.y - r * 0.25f), strokeWidth = r * 0.20f)
            drawPath(heater, metal, style = Stroke(width = max(4f, r * 0.20f), join = StrokeJoin.Round))
            drawPath(heater, inkColor, style = Stroke(width = inkW, join = StrokeJoin.Round))
        } else {
            drawCircle(inkColor, r + inkW, pos)
            drawCircle(Color(tunicColorHex), r, pos)
            drawCircle(metal, r, pos, style = Stroke(width = max(4f, r * 0.22f)))
            drawCircle(inkColor, r * 0.30f + inkW * 0.5f, pos)
            drawCircle(Color(0xFFD6AE5A), r * 0.28f, pos)
        }
    }

    private fun DrawScope.drawPlayerBladeGuide(player: Fighter, wx: (Float) -> Float, wy: (Float) -> Float, ppu: Float) {
        val tip = Offset(wx(player.tipX), wy(player.tipY))
        val targetColor = if (player.gripMode == GripMode.HALF_SWORD) Color(0xCCE5C57B) else Color(0x77EDE3CE)
        drawCircle(targetColor, 0.05f * ppu, tip, style = Stroke(width = 2.5f))
    }

    private fun DrawScope.drawLimb(a: Offset, b: Offset, width: Float, color: Color, inkW: Float = 4f) {
        // Bold Bloody Bastards ink silhouette underneath every limb
        drawLine(color = inkColor, start = a, end = b, strokeWidth = width + inkW * 2f, cap = StrokeCap.Round)
        drawLine(color = color, start = a, end = b, strokeWidth = width, cap = StrokeCap.Round)
    }

    private fun DrawScope.drawBoot(foot: Offset, facing: Float, ppu: Float, color: Color, inkW: Float = 4f) {
        val toe = Offset(foot.x + facing * 0.16f * ppu, foot.y)
        drawLine(color = inkColor, start = foot, end = toe, strokeWidth = 0.098f * ppu + inkW * 2f, cap = StrokeCap.Square)
        drawLine(color = color, start = foot, end = toe, strokeWidth = 0.096f * ppu, cap = StrokeCap.Square)
    }
}
