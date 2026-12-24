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

    private val calloutPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
    }

    private val calloutStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
        style = Paint.Style.STROKE
        strokeWidth = 6f
        color = android.graphics.Color.argb(215, 14, 12, 10)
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

        // 1. Subtle torch flicker ambient lighting & drifting vignette over backdrop photo
        val flicker = 0.92f + sin(frameTimeSec * 7.3f) * 0.05f + cos(frameTimeSec * 13.1f) * 0.03f
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(
                    Color(0xB80E0C0A),
                    Color(0x52171310),
                    Color(0x451D1610),
                    Color(0xCC120E0B),
                ),
                startY = 0f,
                endY = h,
            ),
        )

        // Warm torch pools at left/right arena posts
        val leftPostX = wx(-PhysicsEngine.ARENA_HALF_WIDTH + 0.1f)
        val rightPostX = wx(PhysicsEngine.ARENA_HALF_WIDTH - 0.1f)
        val torchY = wy(2.05f)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color(0x66FF9D3B).copy(alpha = 0.30f * flicker), Color.Transparent),
                center = Offset(w * 0.12f, h * 0.34f),
                radius = w * 0.42f,
            ),
            radius = w * 0.42f,
            center = Offset(w * 0.12f, h * 0.34f),
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color(0x66FF8C2A).copy(alpha = 0.28f * flicker), Color.Transparent),
                center = Offset(w * 0.88f, h * 0.34f),
                radius = w * 0.42f,
            ),
            radius = w * 0.42f,
            center = Offset(w * 0.88f, h * 0.34f),
        )

        // 2. Muddy arena ground plane & ruts
        val floorTopY = wy(0.02f)
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(Color(0xFF2B2118), Color(0xFF1A140F), Color(0xFF0E0B09)),
                startY = floorTopY - 0.08f * ppu,
                endY = h,
            ),
            topLeft = Offset(0f, floorTopY - 0.08f * ppu),
            size = Size(w, h - floorTopY + 0.08f * ppu),
        )

        // Distant mist band hovering right over the timber rail
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(Color.Transparent, Color(0x28D4C5AA), Color.Transparent),
                startY = wy(1.3f),
                endY = floorTopY,
            ),
            topLeft = Offset(0f, wy(1.3f)),
            size = Size(w, floorTopY - wy(1.3f)),
        )

        // Arena timber fence boundary rails
        drawArenaFence(leftPostX, rightPostX, floorTopY, torchY, ppu, flicker)

        // Ground ruts & texture lines
        for (i in -9..9) {
            val rx = wx(i * 0.55f)
            if (rx < -40f || rx > w + 40f) continue
            drawLine(
                color = Color(0x33120D0A),
                start = Offset(rx, floorTopY + 0.02f * ppu),
                end = Offset(rx + 0.36f * ppu, floorTopY + 0.14f * ppu),
                strokeWidth = 3f,
                cap = StrokeCap.Round,
            )
        }

        // Permanent blood decals soaked into the mud
        for (d in engine.bloodDecals) {
            val dx = wx(d.x)
            val radX = d.radiusX * ppu
            val radY = d.radiusY * ppu
            drawOval(
                color = Color(0xFF4F0B08).copy(alpha = d.alpha),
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
        val fenceTop = floorY - 0.92f * ppu
        val fenceMid = floorY - 0.50f * ppu
        val postW = 0.14f * ppu
        val woodDark = Color(0xFF2C2017)
        val woodEdge = Color(0xFF473425)

        // Left boundary fence & lit torch brazier
        if (leftX > -120f) {
            drawRect(woodDark, Offset(leftX - postW * 0.5f, fenceTop - 0.3f * ppu), Size(postW, floorY - fenceTop + 0.32f * ppu))
            drawRect(woodEdge, Offset(leftX - postW * 0.5f, fenceTop), Size(postW * 0.28f, floorY - fenceTop))
            drawRect(woodDark, Offset(-60f, fenceTop + 0.1f * ppu), Size(leftX + 60f, 0.11f * ppu))
            drawRect(woodDark, Offset(-60f, fenceMid), Size(leftX + 60f, 0.11f * ppu))
            drawCircle(Color(0xFFFFAE42).copy(alpha = 0.85f * flicker), 0.08f * ppu, Offset(leftX, torchY))
            drawCircle(Color(0xFFFFE59E).copy(alpha = 0.9f), 0.035f * ppu, Offset(leftX, torchY + 0.01f * ppu))
        }
        // Right boundary fence & lit torch brazier
        if (rightX < size.width + 120f) {
            drawRect(woodDark, Offset(rightX - postW * 0.5f, fenceTop - 0.3f * ppu), Size(postW, floorY - fenceTop + 0.32f * ppu))
            drawRect(woodEdge, Offset(rightX + postW * 0.22f, fenceTop), Size(postW * 0.28f, floorY - fenceTop))
            drawRect(woodDark, Offset(rightX, fenceTop + 0.1f * ppu), Size(size.width - rightX + 60f, 0.11f * ppu))
            drawRect(woodDark, Offset(rightX, fenceMid), Size(size.width - rightX + 60f, 0.11f * ppu))
            drawCircle(Color(0xFFFFAE42).copy(alpha = 0.85f * flicker), 0.08f * ppu, Offset(rightX, torchY))
            drawCircle(Color(0xFFFFE59E).copy(alpha = 0.9f), 0.035f * ppu, Offset(rightX, torchY + 0.01f * ppu))
        }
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

        val legArmorColor = if (f.tier.armorLegs > 0.5f) metalDark else tunicDark
        val frontLegColor = if (f.tier.armorLegs > 0.5f) metal else tunic
        val armArmorColor = if (f.tier.armorArms > 0.4f) metal else tunic

        // Cape / surcoat tail cloth behind body for Soldier+ tiers
        if (f.tier.tierNumber >= 3 && !f.isFallen) {
            val capePath = Path().apply {
                moveTo(wx(f.capePoints[0].x), wy(f.capePoints[0].y))
                lineTo(wx(f.capePoints[1].x), wy(f.capePoints[1].y))
                lineTo(wx(f.capePoints[2].x), wy(f.capePoints[2].y))
                lineTo(wx(f.capePoints[3].x) - f.facing * 0.14f * ppu, wy(f.capePoints[3].y))
                lineTo(wx(f.capePoints[2].x) - f.facing * 0.09f * ppu, wy(f.capePoints[2].y) - 0.04f * ppu)
                close()
            }
            drawPath(capePath, color = tunicDark.copy(alpha = 0.88f))
        }

        // Back leg
        drawLimb(pelvis, bKnee, 0.14f * ppu, legArmorColor)
        drawLimb(bKnee, bFoot, 0.115f * ppu, if (f.tier.armorLegs > 0.65f) metalDark else leather)
        drawBoot(bFoot, f.facing, ppu, if (f.tier.armorLegs > 0.68f) metalDark else leather)

        // Back arm
        drawLimb(oShoulder, oElbow, 0.11f * ppu, if (f.tier.armorArms > 0.4f) metalDark else tunicDark)
        drawLimb(oElbow, oHand, 0.095f * ppu, if (f.tier.armorArms > 0.4f) metalDark else leather)

        // Mail skirt / fauld behind torso
        if (f.tier.tierNumber >= 2) {
            drawLimb(pelvis, Offset(pelvis.x, pelvis.y + 0.18f * ppu), 0.25f * ppu, Color(0xFF393B40))
        }

        // Front leg
        drawLimb(pelvis, fKnee, 0.15f * ppu, frontLegColor)
        if (f.tier.armorLegs > 0.5f) {
            drawCircle(metalHighlight, 0.075f * ppu, fKnee) // Steel knee poleyn
        }
        drawLimb(fKnee, fFoot, 0.12f * ppu, if (f.tier.armorLegs > 0.65f) metal else leather)
        drawBoot(fFoot, f.facing, ppu, if (f.tier.armorLegs > 0.68f) metal else leather)

        // Torso (gambeson / brigandine / gothic cuirass)
        val torsoColor = when {
            flash > 0.2f && f.hitFlashZone == HitZone.TORSO -> Color(0xFFD96452)
            f.tier.armorTorso >= 0.72f -> metal
            f.tier.armorTorso >= 0.45f -> tunic
            else -> tunic
        }
        drawTorsoArmor(pelvis, chest, f.tier, torsoColor, metalHighlight, metalDark, tunicDark, ppu)

        // Blood stain marks on damaged torso
        if (f.woundCount > 0) {
            drawCircle(
                color = Color(0xFF7D110D).copy(alpha = (0.35f + f.woundCount * 0.12f).coerceAtMost(0.85f)),
                radius = (0.055f + f.woundCount * 0.015f).coerceAtMost(0.11f) * ppu,
                center = Offset((pelvis.x + chest.x) * 0.5f + f.facing * 0.04f * ppu, (pelvis.y + chest.y) * 0.5f),
            )
        }

        // Neck gorget / vulnerable gap
        drawLimb(chest, neck, 0.115f * ppu, if (f.tier.armorNeck > 0.4f) metalDark else Color(0xFF9C7A63))
        if (flash > 0.2f && f.hitFlashZone == HitZone.NECK) {
            drawCircle(Color(0xFFFF4D40).copy(alpha = 0.7f), 0.08f * ppu, neck)
        }

        // Head & Helmet per tier
        drawHelmet(head, f.facing, f.tier, metal, metalHighlight, metalDark, tunic, ppu, flash > 0.2f && f.hitFlashZone == HitZone.HEAD, f.isPlayer)

        // Player subtle identity rim-glow crest above shoulder so you never lose track in a clinch
        if (f.isPlayer && !f.isFallen) {
            val bob = sin(frameTimeSec * 4.5f) * 0.015f * ppu
            val markerPath = Path().apply {
                moveTo(head.x, head.y - 0.26f * ppu + bob)
                lineTo(head.x - 0.06f * ppu, head.y - 0.34f * ppu + bob)
                lineTo(head.x + 0.06f * ppu, head.y - 0.34f * ppu + bob)
                close()
            }
            drawPath(markerPath, Color(0xFFE5C57B).copy(alpha = 0.85f))
        }

        // Sword motion ribbon trail
        if (!f.isFallen && f.trail.size >= 2) {
            val trailPath = Path()
            for (i in f.trail.indices) {
                val s = f.trail[i]
                val p = Offset(wx(s.tipX), wy(s.tipY))
                if (i == 0) trailPath.moveTo(p.x, p.y) else trailPath.lineTo(p.x, p.y)
            }
            drawPath(
                path = trailPath,
                color = if (f.isPlayer) Color(0x66FFE2A8) else Color(0x55C4CAD1),
                style = Stroke(width = (f.weapon.bladeThickness * ppu * 1.45f).coerceIn(5f, 16f), cap = StrokeCap.Round),
            )
        }

        // Draw active weapon (when upright)
        if (!f.isFallen && !f.hasDroppedWeapon) {
            drawWeaponInHand(f, wx, wy, ppu)
        }

        // Front sword arm & gauntlet (drawn OVER weapon handle so grip reads cleanly!)
        drawLimb(fShoulder, fElbow, 0.125f * ppu, armArmorColor)
        if (f.tier.tierNumber >= 3) {
            drawCircle(metalHighlight, 0.095f * ppu, fShoulder) // Pauldron
            drawCircle(metalDark, 0.062f * ppu, fElbow) // Couter
        }
        drawLimb(fElbow, fHand, 0.105f * ppu, if (f.tier.armorArms > 0.4f) metal else leather)
        drawCircle(if (f.tier.armorArms > 0.4f) metalHighlight else leather, 0.056f * ppu, fHand) // Gauntlet

        // Off-hand gripping blade during half-sword or shield boss
        if (f.weapon.hasShield && !f.isFallen) {
            drawShield(Offset(wx(f.shieldX), wy(f.shieldY)), f.weapon, f.tunicColorHex, metal, ppu)
        } else if (f.gripMode == GripMode.HALF_SWORD && !f.isFallen) {
            drawCircle(if (f.tier.armorArms > 0.4f) metal else leather, 0.052f * ppu, oHand)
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
    ) {
        val mid = Offset((pelvis.x + chest.x) * 0.5f, (pelvis.y + chest.y) * 0.5f)
        val angleDeg = (atan2(chest.y - pelvis.y, chest.x - pelvis.x) * 180.0 / PI).toFloat() + 90f
        val torsoH = (pelvis - chest).getDistance() * 1.18f
        val torsoW = (if (tier.armorTorso > 0.6f) 0.34f else 0.30f) * ppu

        rotate(degrees = angleDeg, pivot = mid) {
            drawRoundRect(
                color = torsoColor,
                topLeft = Offset(mid.x - torsoW * 0.5f, mid.y - torsoH * 0.5f),
                size = Size(torsoW, torsoH),
                cornerRadius = CornerRadius(torsoW * 0.34f, torsoW * 0.34f),
            )
            // Belt
            drawRect(
                color = Color(0xFF312116),
                topLeft = Offset(mid.x - torsoW * 0.52f, mid.y + torsoH * 0.24f),
                size = Size(torsoW * 1.04f, 0.055f * ppu),
            )
            drawRect(
                color = Color(0xFFC8A158),
                topLeft = Offset(mid.x - 0.03f * ppu, mid.y + torsoH * 0.23f),
                size = Size(0.06f * ppu, 0.075f * ppu),
            )
            if (tier.armorTorso >= 0.72f) {
                // Gothic fluted steel specular sheen & fauld ridges
                drawLine(
                    color = metalHighlight.copy(alpha = 0.75f),
                    start = Offset(mid.x - torsoW * 0.16f, mid.y - torsoH * 0.40f),
                    end = Offset(mid.x - torsoW * 0.12f, mid.y + torsoH * 0.15f),
                    strokeWidth = 0.035f * ppu,
                    cap = StrokeCap.Round,
                )
                drawLine(
                    color = metalDark,
                    start = Offset(mid.x - torsoW * 0.46f, mid.y + torsoH * 0.06f),
                    end = Offset(mid.x + torsoW * 0.46f, mid.y + torsoH * 0.06f),
                    strokeWidth = 2.5f,
                )
            } else if (tier.armorTorso >= 0.45f) {
                // Brigandine brass rivets
                for (ry in listOf(-0.28f, -0.06f, 0.14f)) {
                    for (rx in listOf(-0.24f, 0f, 0.24f)) {
                        drawCircle(Color(0xFFC8A158), 0.015f * ppu, Offset(mid.x + torsoW * rx, mid.y + torsoH * ry))
                    }
                }
            } else {
                // Quilted gambeson vertical stitching lines
                for (rx in listOf(-0.25f, 0f, 0.25f)) {
                    drawLine(
                        color = tunicDark,
                        start = Offset(mid.x + torsoW * rx, mid.y - torsoH * 0.45f),
                        end = Offset(mid.x + torsoW * rx, mid.y + torsoH * 0.22f),
                        strokeWidth = 2f,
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
        isFlashing: Boolean,
        isPlayer: Boolean,
    ) {
        val r = 0.135f * ppu
        if (isFlashing) {
            drawCircle(Color(0xFFFF4D40).copy(alpha = 0.55f), r * 1.45f, head)
        }
        when (tier.helmStyle) {
            HelmStyle.NONE -> {
                // Human face + cloth coif
                drawCircle(Color(0xFFCBA689), r * 0.92f, head)
                drawArc(
                    color = tunic,
                    startAngle = if (facing > 0) 115f else -65f,
                    sweepAngle = 190f,
                    useCenter = true,
                    topLeft = Offset(head.x - r, head.y - r * 1.05f),
                    size = Size(r * 2f, r * 2.1f),
                )
                drawCircle(Color(0xFF281E17), r * 0.12f, Offset(head.x + facing * r * 0.45f, head.y - r * 0.12f))
            }
            HelmStyle.KETTLE -> {
                drawCircle(Color(0xFFB89275), r * 0.88f, Offset(head.x, head.y + r * 0.12f))
                drawArc(metal, 180f, 180f, true, Offset(head.x - r * 1.02f, head.y - r * 1.08f), Size(r * 2.04f, r * 1.9f))
                // Wide brim
                drawLine(
                    color = metalHighlight,
                    start = Offset(head.x - r * 1.48f, head.y - r * 0.08f),
                    end = Offset(head.x + r * 1.48f, head.y - r * 0.08f),
                    strokeWidth = 0.05f * ppu,
                    cap = StrokeCap.Round,
                )
            }
            HelmStyle.SALLET -> {
                val path = Path().apply {
                    moveTo(head.x - facing * r * 1.55f, head.y + r * 0.42f) // Iconic swept tail
                    lineTo(head.x - facing * r * 0.95f, head.y - r * 0.78f)
                    quadraticTo(head.x, head.y - r * 1.25f, head.x + facing * r * 0.98f, head.y - r * 0.48f)
                    lineTo(head.x + facing * r * 1.15f, head.y + r * 0.28f)
                    lineTo(head.x + facing * r * 0.55f, head.y + r * 0.48f)
                    close()
                }
                drawPath(path, metal)
                drawPath(path, metalDark, style = Stroke(width = 2.5f))
                // Dark visor slit
                drawLine(
                    color = Color(0xFF0B0A09),
                    start = Offset(head.x + facing * r * 0.22f, head.y - r * 0.05f),
                    end = Offset(head.x + facing * r * 1.06f, head.y - r * 0.02f),
                    strokeWidth = 0.036f * ppu,
                    cap = StrokeCap.Square,
                )
            }
            HelmStyle.BASCINET -> {
                val path = Path().apply {
                    moveTo(head.x - facing * r * 0.95f, head.y + r * 0.75f)
                    lineTo(head.x - facing * r * 0.85f, head.y - r * 0.82f)
                    quadraticTo(head.x, head.y - r * 1.38f, head.x + facing * r * 0.92f, head.y - r * 0.45f)
                    lineTo(head.x + facing * r * 1.48f, head.y + r * 0.14f) // Pointed visor snout
                    lineTo(head.x + facing * r * 0.82f, head.y + r * 0.72f)
                    close()
                }
                drawPath(path, metal)
                drawPath(path, metalHighlight, style = Stroke(width = 2.5f))
                drawLine(
                    color = Color(0xFF0B0A09),
                    start = Offset(head.x + facing * r * 0.35f, head.y - r * 0.18f),
                    end = Offset(head.x + facing * r * 1.15f, head.y - r * 0.04f),
                    strokeWidth = 0.034f * ppu,
                )
            }
            HelmStyle.ARMET -> {
                // Knightly plume crest
                val plumeColor = if (isPlayer) Color(0xFFC8A158) else Color(0xFF8C1D18)
                val plume = Path().apply {
                    moveTo(head.x - facing * r * 0.25f, head.y - r * 1.02f)
                    quadraticTo(
                        head.x - facing * r * 1.55f, head.y - r * 1.55f,
                        head.x - facing * r * 1.85f, head.y - r * 0.52f,
                    )
                    quadraticTo(
                        head.x - facing * r * 1.0f, head.y - r * 0.78f,
                        head.x - facing * r * 0.15f, head.y - r * 0.85f,
                    )
                    close()
                }
                drawPath(plume, plumeColor)
                val dome = Path().apply {
                    moveTo(head.x - facing * r * 0.92f, head.y + r * 0.82f)
                    lineTo(head.x - facing * r * 0.92f, head.y - r * 0.65f)
                    quadraticTo(head.x, head.y - r * 1.32f, head.x + facing * r * 0.92f, head.y - r * 0.52f)
                    lineTo(head.x + facing * r * 1.28f, head.y + r * 0.16f)
                    lineTo(head.x + facing * r * 0.78f, head.y + r * 0.82f)
                    close()
                }
                drawPath(dome, metal)
                drawPath(dome, metalHighlight, style = Stroke(width = 3f))
                // Visor slit & brass pivot rivet
                drawLine(
                    color = Color(0xFF0A0908),
                    start = Offset(head.x + facing * r * 0.28f, head.y - r * 0.10f),
                    end = Offset(head.x + facing * r * 1.16f, head.y - r * 0.04f),
                    strokeWidth = 0.036f * ppu,
                )
                drawCircle(Color(0xFFC8A158), r * 0.14f, Offset(head.x - facing * r * 0.1f, head.y + r * 0.06f))
            }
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

        when (weapon.visual) {
            WeaponVisual.POLEAXE -> {
                drawLine(Color(0xFF5D422A), pommel, tip, strokeWidth = 0.046f * ppu, cap = StrokeCap.Round)
                val headCenter = Offset(pommel.x + dx * 0.80f, pommel.y + dy * 0.80f)
                val spikePath = Path().apply {
                    moveTo(headCenter.x + nx * 0.03f * ppu, headCenter.y + ny * 0.03f * ppu)
                    lineTo(tip.x, tip.y)
                    lineTo(headCenter.x - nx * 0.03f * ppu, headCenter.y - ny * 0.03f * ppu)
                    close()
                }
                drawPath(spikePath, Color(0xFFBEC5CE))
                val axe = Path().apply {
                    moveTo(headCenter.x - ux * 0.08f * ppu, headCenter.y - uy * 0.08f * ppu)
                    lineTo(headCenter.x + nx * 0.19f * ppu + ux * 0.11f * ppu, headCenter.y + ny * 0.19f * ppu + uy * 0.11f * ppu)
                    quadraticTo(
                        headCenter.x + nx * 0.23f * ppu, headCenter.y + ny * 0.23f * ppu,
                        headCenter.x + nx * 0.15f * ppu - ux * 0.11f * ppu, headCenter.y + ny * 0.15f * ppu - uy * 0.11f * ppu,
                    )
                    close()
                }
                drawPath(axe, Color(0xFFCED4DC))
                drawRect(Color(0xFF8C929A), Offset(headCenter.x - nx * 0.14f * ppu - 4f, headCenter.y - ny * 0.14f * ppu - 4f), Size(0.08f * ppu, 0.08f * ppu))
            }
            WeaponVisual.HALBERD -> {
                drawLine(Color(0xFF563D27), pommel, tip, strokeWidth = 0.044f * ppu, cap = StrokeCap.Round)
                val headCenter = Offset(pommel.x + dx * 0.76f, pommel.y + dy * 0.76f)
                val pike = Path().apply {
                    moveTo(headCenter.x + nx * 0.04f * ppu, headCenter.y + ny * 0.04f * ppu)
                    lineTo(tip.x, tip.y)
                    lineTo(headCenter.x - nx * 0.04f * ppu, headCenter.y - ny * 0.04f * ppu)
                    close()
                }
                drawPath(pike, Color(0xFFD0D6DE))
                val axe = Path().apply {
                    moveTo(headCenter.x - ux * 0.06f * ppu, headCenter.y - uy * 0.06f * ppu)
                    lineTo(headCenter.x + nx * 0.22f * ppu + ux * 0.14f * ppu, headCenter.y + ny * 0.22f * ppu + uy * 0.14f * ppu)
                    lineTo(headCenter.x + nx * 0.20f * ppu - ux * 0.14f * ppu, headCenter.y + ny * 0.20f * ppu - uy * 0.14f * ppu)
                    close()
                }
                drawPath(axe, Color(0xFFC2C9D2))
                // Rear curved beak/hook
                val hook = Path().apply {
                    moveTo(headCenter.x - nx * 0.02f * ppu, headCenter.y - ny * 0.02f * ppu)
                    lineTo(headCenter.x - nx * 0.18f * ppu - ux * 0.06f * ppu, headCenter.y - ny * 0.18f * ppu - uy * 0.06f * ppu)
                    lineTo(headCenter.x - nx * 0.06f * ppu + ux * 0.04f * ppu, headCenter.y - ny * 0.06f * ppu + uy * 0.04f * ppu)
                    close()
                }
                drawPath(hook, Color(0xFF9EA5AF))
            }
            WeaponVisual.BILLHOOK -> {
                drawLine(Color(0xFF5D4630), pommel, bladeStart, strokeWidth = 0.044f * ppu, cap = StrokeCap.Round)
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
                drawPath(hookPath, Color(0xFFB5BCC4))
            }
            WeaponVisual.SPEAR -> {
                drawLine(Color(0xFF6B4E34), pommel, bladeStart, strokeWidth = 0.038f * ppu, cap = StrokeCap.Round)
                val spearHead = Path().apply {
                    moveTo(bladeStart.x + nx * 0.048f * ppu, bladeStart.y + ny * 0.048f * ppu)
                    lineTo(tip.x, tip.y)
                    lineTo(bladeStart.x - nx * 0.048f * ppu, bladeStart.y - ny * 0.048f * ppu)
                    close()
                }
                drawPath(spearHead, Color(0xFFD5DCE4))
                // Boar lugs cross-bar
                drawLine(
                    color = Color(0xFF8C929A),
                    start = Offset(bladeStart.x + nx * 0.11f * ppu, bladeStart.y + ny * 0.11f * ppu),
                    end = Offset(bladeStart.x - nx * 0.11f * ppu, bladeStart.y - ny * 0.11f * ppu),
                    strokeWidth = max(3f, 0.026f * ppu),
                    cap = StrokeCap.Round,
                )
            }
            WeaponVisual.BATTLE_AXE -> {
                drawLine(Color(0xFF523823), pommel, tip, strokeWidth = 0.046f * ppu, cap = StrokeCap.Round)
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
                    Color(0xFFF0F4F8).copy(alpha = 0.7f),
                    Offset(headCenter.x + nx * 0.24f * ppu + ux * 0.10f * ppu, headCenter.y + ny * 0.24f * ppu + uy * 0.10f * ppu),
                    Offset(headCenter.x + nx * 0.18f * ppu - ux * 0.18f * ppu, headCenter.y + ny * 0.18f * ppu - uy * 0.18f * ppu),
                    strokeWidth = 2.5f,
                )
            }
            WeaponVisual.WAR_HAMMER -> {
                drawLine(Color(0xFF4C3524), pommel, tip, strokeWidth = 0.044f * ppu, cap = StrokeCap.Round)
                val headCenter = Offset(pommel.x + dx * 0.84f, pommel.y + dy * 0.84f)
                // Flat crushing hammer head
                drawLine(
                    color = Color(0xFF9EA5AF),
                    start = Offset(headCenter.x - nx * 0.02f * ppu, headCenter.y - ny * 0.02f * ppu),
                    end = Offset(headCenter.x + nx * 0.16f * ppu, headCenter.y + ny * 0.16f * ppu),
                    strokeWidth = 0.085f * ppu,
                    cap = StrokeCap.Square,
                )
                // Piercing crow's beak rear spike
                val beak = Path().apply {
                    moveTo(headCenter.x - nx * 0.02f * ppu + ux * 0.03f * ppu, headCenter.y - ny * 0.02f * ppu + uy * 0.03f * ppu)
                    lineTo(headCenter.x - nx * 0.22f * ppu - ux * 0.03f * ppu, headCenter.y - ny * 0.22f * ppu - uy * 0.03f * ppu)
                    lineTo(headCenter.x - nx * 0.02f * ppu - ux * 0.03f * ppu, headCenter.y - ny * 0.02f * ppu - uy * 0.03f * ppu)
                    close()
                }
                drawPath(beak, Color(0xFFD5DCE4))
                // Top thrust spike
                drawLine(Color(0xFFD5DCE4), headCenter, tip, strokeWidth = 0.034f * ppu, cap = StrokeCap.Round)
            }
            WeaponVisual.MACE -> {
                drawLine(Color(0xFF4C3A2C), pommel, bladeStart, strokeWidth = 0.045f * ppu, cap = StrokeCap.Round)
                drawLine(Color(0xFF8E959E), bladeStart, tip, strokeWidth = 0.068f * ppu, cap = StrokeCap.Round)
                val mCenter = Offset(pommel.x + dx * 0.84f, pommel.y + dy * 0.84f)
                drawCircle(Color(0xFFAEB5BE), thick * 0.92f, mCenter)
                drawCircle(Color(0xFF565B63), thick * 0.92f, mCenter, style = Stroke(width = 3f))
                for (a in 0 until 6) {
                    val ang = a * (PI * 2.0 / 6.0).toFloat()
                    drawLine(
                        color = Color(0xFFD6DCE4),
                        start = mCenter,
                        end = Offset(mCenter.x + cos(ang) * thick * 1.15f, mCenter.y + sin(ang) * thick * 1.15f),
                        strokeWidth = 0.024f * ppu,
                        cap = StrokeCap.Round,
                    )
                }
            }
            WeaponVisual.CURVED_MESSER, WeaponVisual.FALCHION -> {
                drawLine(Color(0xFF3D2719), pommel, bladeStart, strokeWidth = max(4f, thick * 0.80f), cap = StrokeCap.Round)
                drawCircle(Color(0xFFC8A158), max(4.5f, thick * 0.75f), pommel)
                val curveAmt = if (weapon.visual == WeaponVisual.CURVED_MESSER) 0.14f else 0.09f
                val bladePath = Path().apply {
                    moveTo(bladeStart.x - nx * thick * 0.45f, bladeStart.y - ny * thick * 0.45f)
                    quadraticTo(
                        (bladeStart.x + tip.x) * 0.5f + nx * ppu * curveAmt,
                        (bladeStart.y + tip.y) * 0.5f + ny * ppu * curveAmt,
                        tip.x, tip.y,
                    )
                    quadraticTo(
                        (bladeStart.x + tip.x) * 0.5f - nx * thick * 0.95f,
                        (bladeStart.y + tip.y) * 0.5f - ny * thick * 0.95f,
                        bladeStart.x + nx * thick * 0.55f, bladeStart.y + ny * thick * 0.55f,
                    )
                    close()
                }
                drawPath(bladePath, Color(0xFFC8CFD8))
                val guardHalf = 0.11f * ppu
                drawLine(
                    color = Color(0xFFC8A158),
                    start = Offset(bladeStart.x + nx * guardHalf, bladeStart.y + ny * guardHalf),
                    end = Offset(bladeStart.x - nx * guardHalf, bladeStart.y - ny * guardHalf),
                    strokeWidth = max(4f, 0.032f * ppu),
                    cap = StrokeCap.Round,
                )
            }
            else -> {
                // STRAIGHT_SWORD, ESTOC, GREATSWORD, DAGGER
                drawLine(Color(0xFF3A271A), pommel, bladeStart, strokeWidth = max(4f, thick * 0.82f), cap = StrokeCap.Round)
                drawCircle(Color(0xFFC8A158), max(4.5f, thick * 0.95f), pommel)
                val bladePath = Path().apply {
                    moveTo(bladeStart.x + nx * thick * 0.65f, bladeStart.y + ny * thick * 0.65f)
                    lineTo(tip.x, tip.y)
                    lineTo(bladeStart.x - nx * thick * 0.65f, bladeStart.y - ny * thick * 0.65f)
                    close()
                }
                drawPath(bladePath, if (weapon.visual == WeaponVisual.ESTOC) Color(0xFFD5DCE4) else Color(0xFFC8CFD8))
                drawLine(
                    color = Color(0xFFF3F6FA).copy(alpha = 0.84f),
                    start = Offset(bladeStart.x + dx * 0.06f, bladeStart.y + dy * 0.06f),
                    end = Offset(tip.x - ux * 0.08f * ppu, tip.y - uy * 0.08f * ppu),
                    strokeWidth = max(1.8f, thick * 0.28f),
                )
                val guardHalf = when (weapon.visual) {
                    WeaponVisual.GREATSWORD -> 0.17f
                    WeaponVisual.DAGGER -> 0.075f
                    else -> 0.125f
                } * ppu
                drawLine(
                    color = Color(0xFFC8A158),
                    start = Offset(bladeStart.x + nx * guardHalf, bladeStart.y + ny * guardHalf),
                    end = Offset(bladeStart.x - nx * guardHalf, bladeStart.y - ny * guardHalf),
                    strokeWidth = max(4f, 0.036f * ppu),
                    cap = StrokeCap.Round,
                )
                // Parrying lugs (pariershaken) for Zweihander
                if (weapon.visual == WeaponVisual.GREATSWORD) {
                    val lugPos = Offset(pommel.x + dx * 0.36f, pommel.y + dy * 0.36f)
                    drawLine(
                        color = Color(0xFFC8A158),
                        start = Offset(lugPos.x + nx * 0.11f * ppu, lugPos.y + ny * 0.11f * ppu),
                        end = Offset(lugPos.x - nx * 0.11f * ppu, lugPos.y - ny * 0.11f * ppu),
                        strokeWidth = max(3f, 0.026f * ppu),
                        cap = StrokeCap.Round,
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
        if (weapon == WeaponType.ARMING_SWORD_SHIELD || weapon == WeaponType.WAR_MACE) {
            // Heraldic heater shield silhouette
            val heater = Path().apply {
                moveTo(pos.x - r * 0.85f, pos.y - r * 0.95f)
                lineTo(pos.x + r * 0.85f, pos.y - r * 0.95f)
                lineTo(pos.x + r * 0.80f, pos.y + r * 0.05f)
                quadraticTo(pos.x + r * 0.60f, pos.y + r * 0.85f, pos.x, pos.y + r * 1.15f)
                quadraticTo(pos.x - r * 0.60f, pos.y + r * 0.85f, pos.x - r * 0.80f, pos.y + r * 0.05f)
                close()
            }
            drawPath(heater, Color(tunicColorHex))
            drawPath(heater, metal, style = Stroke(width = max(4f, r * 0.18f), join = StrokeJoin.Round))
            // Heraldic gold chevron band
            drawLine(Color(0xFFC8A158), Offset(pos.x - r * 0.65f, pos.y - r * 0.25f), Offset(pos.x + r * 0.65f, pos.y - r * 0.25f), strokeWidth = r * 0.18f)
        } else {
            // Round iron buckler
            drawCircle(Color(tunicColorHex), r, pos)
            drawCircle(metal, r, pos, style = Stroke(width = max(4f, r * 0.22f)))
            drawCircle(Color(0xFFC8A158), r * 0.28f, pos)
        }
    }

    private fun DrawScope.drawPlayerBladeGuide(player: Fighter, wx: (Float) -> Float, wy: (Float) -> Float, ppu: Float) {
        val tip = Offset(wx(player.tipX), wy(player.tipY))
        val targetColor = if (player.gripMode == GripMode.HALF_SWORD) Color(0xAAE5C57B) else Color(0x66EDE3CE)
        drawCircle(targetColor, 0.05f * ppu, tip, style = Stroke(width = 2.5f))
    }

    private fun DrawScope.drawLimb(a: Offset, b: Offset, width: Float, color: Color) {
        drawLine(color = color, start = a, end = b, strokeWidth = width, cap = StrokeCap.Round)
    }

    private fun DrawScope.drawBoot(foot: Offset, facing: Float, ppu: Float, color: Color) {
        drawLine(
            color = color,
            start = foot,
            end = Offset(foot.x + facing * 0.14f * ppu, foot.y),
            strokeWidth = 0.082f * ppu,
            cap = StrokeCap.Round,
        )
    }
}
