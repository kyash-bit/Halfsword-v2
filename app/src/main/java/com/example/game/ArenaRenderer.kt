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

        WeaponRenderer.activeDetailLevel = QualityLevel.HIGH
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
        loadout: ArmorLoadout? = null,
        frameTimeSec: Float = 0f,
    ) {
        val fighter = Fighter(
            isPlayer = enemyProfile == null,
            tier = tier,
            weapon = weapon,
            startX = 0f,
            facingDir = 1f,
            enemyProfile = enemyProfile,
            customArmorLoadout = loadout,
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

        ArmorRenderer.activeDetailLevel = QualityLevel.HIGH
        WeaponRenderer.activeDetailLevel = QualityLevel.HIGH
        drawShadow(fighter, wx, floorY, ppu)
        drawFighter(
            f = fighter,
            wx = wx,
            wy = wy,
            ppu = ppu,
            frameTimeSec = frameTimeSec,
            goreQuality = QualityLevel.HIGH,
            effectsQuality = QualityLevel.HIGH,
        )
    }

    private val inkColor = Color(0xFF141110)

    private val calloutPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
    }

    private val tmpPath = Path()
    private val markerStroke = Stroke(width = 2.5f, join = StrokeJoin.Round)
    private val bladeGuideStroke = Stroke(width = 2.5f)
    private var cachedTrailWidth = -1f
    private var cachedTrailStroke = Stroke(width = 8f, cap = StrokeCap.Butt)

    // Pre-allocated native Paints & FloatArray line batch buffers (zero per-frame allocations, hardware quad fast-path)
    private val MAX_LINE_BATCH = 128
    private val bloodFreshBuf = FloatArray(MAX_LINE_BATCH * 4)
    private val bloodFadeBuf = FloatArray(MAX_LINE_BATCH * 4)
    private val arterialFreshBuf = FloatArray(MAX_LINE_BATCH * 4)
    private val arterialFadeBuf = FloatArray(MAX_LINE_BATCH * 4)
    private val sparkGoldBuf = FloatArray(MAX_LINE_BATCH * 4)
    private val sparkOrangeBuf = FloatArray(MAX_LINE_BATCH * 4)
    private val boneBuf = FloatArray(MAX_LINE_BATCH * 4)

    private val linePaint = Paint().apply {
        isAntiAlias = false
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.SQUARE
    }
    private val fillPaint = Paint().apply {
        isAntiAlias = false
        style = Paint.Style.FILL
    }
    private val softPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }
    private val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
    }

    private val calloutShadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
        style = Paint.Style.FILL
        color = android.graphics.Color.argb(225, 14, 12, 10)
    }

    fun DrawScope.renderScene(engine: PhysicsEngine, frameTimeSec: Float) {
        val w = size.width
        val h = size.height
        val isPortrait = h > w

        // Wide panoramic framing so fighters, full weapon arcs, sky, floor & coded perspective fences all breathe
        val ppuByWidth = w / engine.camSpanX
        val ppuByHeight = h / (if (isPortrait) 5.6f else 4.6f)
        val ppu = min(ppuByWidth, ppuByHeight)

        val groundScreenY = h * (if (isPortrait) 0.69f else 0.74f)
        val camWorldX = engine.camX + engine.shakeX
        val camWorldY = engine.camY - 0.96f + engine.shakeY

        fun wx(x: Float): Float = w * 0.5f + (x - camWorldX) * ppu
        fun wy(y: Float): Float = groundScreenY - (y - camWorldY) * ppu

        // Dynamic vanishing point shifting subtly with camera pan for true 2.5D perspective parallax
        val vpX = w * 0.5f - camWorldX * ppu * 0.16f
        val vpY = h * (if (isPortrait) 0.49f else 0.48f)
        val floorTopY = wy(0.02f)
        val backFenceBaseY = floorTopY - 0.34f * ppu
        val leftCornerX = wx(-PhysicsEngine.ARENA_HALF_WIDTH)
        val rightCornerX = wx(PhysicsEngine.ARENA_HALF_WIDTH)

        val goreQ = engine.goreQuality
        val fxQ = engine.effectsQuality
        val detQ = engine.detailsQuality
        val perfBoost = engine.performanceEnhancer
        val lightGore = perfBoost || goreQ <= QualityLevel.LOW
        val lightFx = perfBoost || fxQ <= QualityLevel.LOW
        val renderDetQ = if (perfBoost && detQ > QualityLevel.LOW) QualityLevel.LOW else detQ

        with(ArenaBackdropRenderer) {
            // 1. Stormy sky, god-rays, circling ravens, mountains, treeline, citadel & pavilions
            drawSkyAndCitadel(
                w = w,
                h = h,
                vpX = vpX,
                vpY = vpY,
                horizonY = backFenceBaseY,
                camWorldX = camWorldX,
                ppu = ppu,
                frameTimeSec = frameTimeSec,
                detailsQuality = renderDetQ,
                effectsQuality = if (perfBoost) QualityLevel.LOW else fxQ,
            )

            // 2. Royal Canopy Box + flanking 3D perspective grandstands with cheering medieval crowd
            drawGrandstandsAndCrowd(
                w = w,
                horizonY = backFenceBaseY,
                vpX = vpX,
                ppu = ppu,
                leftCornerX = leftCornerX,
                rightCornerX = rightCornerX,
                frameTimeSec = frameTimeSec,
                detailsQuality = renderDetQ,
            )

            // 3. Detailed 3D one-point perspective mud yard, stone curb, puddles, ruts & duel ring
            drawDetailedPerspectiveFloor(
                w = w,
                h = h,
                vpX = vpX,
                vpY = vpY,
                groundSpanTop = backFenceBaseY,
                floorTopY = floorTopY,
                ppu = ppu,
                wx = ::wx,
                detailsQuality = renderDetQ,
            )

            // 4. Detailed 3D perspective fences, weapon rack, barrels, shields, banners & burning braziers
            drawDetailedPerspectiveFences(
                leftCornerX = leftCornerX,
                rightCornerX = rightCornerX,
                backBaseY = backFenceBaseY,
                floorTopY = floorTopY,
                vpX = vpX,
                vpY = vpY,
                ppu = ppu,
                frameTimeSec = frameTimeSec,
                wx = ::wx,
                detailsQuality = renderDetQ,
                effectsQuality = if (perfBoost) QualityLevel.LOW else fxQ,
            )
        }

        // 4b. Zero-upload direct blood splatters on back fence & floor (zero per-hit GPU texture stalls!)
        if (goreQ != QualityLevel.NONE && engine.bloodDecals.isNotEmpty()) {
            with(GoreRenderer) {
                if (!perfBoost && goreQ >= QualityLevel.MEDIUM) {
                    drawFenceBloodSplatters(engine.bloodDecals, engine.bloodDecalsResetGen, backFenceBaseY, ppu, ::wx, lightMode = lightGore)
                }
                drawFloorBloodDecals(engine.bloodDecals, engine.bloodDecalsResetGen, floorTopY, ppu, ::wx, lightMode = lightGore)
            }
        }

        val effectiveGore = if (perfBoost && goreQ > QualityLevel.LOW) QualityLevel.LOW else goreQ
        val effectiveFx = if (perfBoost && fxQ > QualityLevel.LOW) QualityLevel.LOW else fxQ

        // 3. Dropped weapons resting in the dirt
        WeaponRenderer.activeDetailLevel = renderDetQ
        ArmorRenderer.activeDetailLevel = renderDetQ
        try {
            val dropped = engine.droppedWeapons
            for (i in 0 until dropped.size) {
                drawDroppedWeapon(dropped[i], ::wx, ::wy, ppu, goreQuality = effectiveGore)
            }

            // 3b. Crimson Dragon ominous sky haze, wing shadow & scorch bounce light
            if (engine.dragon.isActive) {
                with(DragonRenderer) {
                    drawDragonBackdropGlow(engine.dragon, ::wx, floorTopY, ppu)
                }
            }

            // 4. Cast shadows under both fighters
            if (renderDetQ != QualityLevel.NONE) {
                drawShadow(engine.player, ::wx, floorTopY, ppu)
                drawShadow(engine.enemy, ::wx, floorTopY, ppu)
            }

            // 4b. Detailed articulated Red Dragon descending into the pit
            if (engine.dragon.isActive) {
                with(DragonRenderer) {
                    drawDragon(
                        dragon = engine.dragon,
                        wx = ::wx,
                        wy = ::wy,
                        ppu = ppu,
                        frameTimeSec = frameTimeSec,
                        showMountTarget = engine.canFighterMountDragon(engine.player),
                    )
                }
            }

            // 5. Render fighters + rolling severed heads / popped helmets
            if (engine.enemy.isFallen && !engine.player.isFallen) {
                drawFighter(engine.enemy, ::wx, ::wy, ppu, frameTimeSec, effectiveGore, effectiveFx, perfBoost)
                drawFighter(engine.player, ::wx, ::wy, ppu, frameTimeSec, effectiveGore, effectiveFx, perfBoost)
            } else {
                drawFighter(engine.enemy, ::wx, ::wy, ppu, frameTimeSec, effectiveGore, effectiveFx, perfBoost)
                drawFighter(engine.player, ::wx, ::wy, ppu, frameTimeSec, effectiveGore, effectiveFx, perfBoost)
            }
            with(GoreRenderer) {
                drawSeveredParts(engine.severedParts, ppu, ::wx, ::wy)
            }
            if (engine.thrownProjectiles.isNotEmpty()) {
                drawThrownProjectiles(engine.thrownProjectiles, ::wx, ::wy, ppu)
            }
            if (engine.dragon.isActive) {
                with(DragonRenderer) {
                    drawDragonFireBreath(engine.dragon, ::wx, ::wy, ppu, frameTimeSec)
                }
            }
        } finally {
            ArmorRenderer.activeDetailLevel = QualityLevel.HIGH
            WeaponRenderer.activeDetailLevel = QualityLevel.HIGH
        }

        // 6. Subtle diegetic blade-guidance arc for the player (hidden on title demo duel or when disarmed)
        if (!engine.player.isFallen && !engine.player.weaponArmSevered && !engine.player.hasDroppedWeapon && engine.outcome == BoutOutcome.NONE && !engine.isDemoMode) {
            drawPlayerBladeGuide(engine.player, ::wx, ::wy, ppu)
        }

        // 7. Batched sparks, blood spray, dust puffs, wood splinters, flesh chunks, bone shards, shock rings & tomato splats
        val particles = engine.particles
        val pSize = particles.size
        if (pSize > 0) {
            val nc = drawContext.canvas.nativeCanvas
            val highGore = !perfBoost && goreQ >= QualityLevel.ULTRA_HIGH
            val aaParticles = !perfBoost && fxQ >= QualityLevel.ULTRA_HIGH
            softPaint.isAntiAlias = aaParticles
            ringPaint.isAntiAlias = aaParticles
            var bloodFreshN = 0
            var bloodFadeN = 0
            var artFreshN = 0
            var artFadeN = 0
            var sparkGoldN = 0
            var sparkOrangeN = 0
            var boneN = 0

            val drawBlood = goreQ != QualityLevel.NONE
            val drawBloodDetails = !perfBoost && goreQ >= QualityLevel.MEDIUM
            val drawFx = fxQ != QualityLevel.NONE
            val drawFxDetails = !perfBoost && fxQ >= QualityLevel.MEDIUM

            for (i in 0 until pSize) {
                val p = particles[i]
                val alpha = (p.life / p.maxLife).coerceIn(0f, 1f)
                if (alpha <= 0.04f) continue
                val px = wx(p.x)
                val py = wy(p.y)
                when (p.kind) {
                    ParticleKind.SPARK -> {
                        if (!drawFx) continue
                        val tailX = px - p.vx * 0.016f * ppu
                        val tailY = py + p.vy * 0.016f * ppu
                        if (p.colorHex == 0xFFFFE59EL) {
                            if (sparkGoldN < MAX_LINE_BATCH) {
                                val o = sparkGoldN * 4
                                sparkGoldBuf[o] = tailX; sparkGoldBuf[o + 1] = tailY
                                sparkGoldBuf[o + 2] = px; sparkGoldBuf[o + 3] = py
                                sparkGoldN++
                            }
                        } else {
                            if (sparkOrangeN < MAX_LINE_BATCH) {
                                val o = sparkOrangeN * 4
                                sparkOrangeBuf[o] = tailX; sparkOrangeBuf[o + 1] = tailY
                                sparkOrangeBuf[o + 2] = px; sparkOrangeBuf[o + 3] = py
                                sparkOrangeN++
                            }
                        }
                    }
                    ParticleKind.BLOOD -> {
                        if (!drawBlood) continue
                        val tailX = px - p.vx * 0.026f * ppu
                        val tailY = py + p.vy * 0.026f * ppu
                        if (alpha > 0.45f) {
                            if (bloodFreshN < MAX_LINE_BATCH) {
                                val o = bloodFreshN * 4
                                bloodFreshBuf[o] = tailX; bloodFreshBuf[o + 1] = tailY
                                bloodFreshBuf[o + 2] = px; bloodFreshBuf[o + 3] = py
                                bloodFreshN++
                            }
                        } else {
                            if (bloodFadeN < MAX_LINE_BATCH) {
                                val o = bloodFadeN * 4
                                bloodFadeBuf[o] = tailX; bloodFadeBuf[o + 1] = tailY
                                bloodFadeBuf[o + 2] = px; bloodFadeBuf[o + 3] = py
                                bloodFadeN++
                            }
                        }
                    }
                    ParticleKind.ARTERIAL_DROP -> {
                        if (!drawBlood) continue
                        val tailX = px - p.vx * 0.034f * ppu
                        val tailY = py + p.vy * 0.034f * ppu
                        if (alpha > 0.45f) {
                            if (artFreshN < MAX_LINE_BATCH) {
                                val o = artFreshN * 4
                                arterialFreshBuf[o] = tailX; arterialFreshBuf[o + 1] = tailY
                                arterialFreshBuf[o + 2] = px; arterialFreshBuf[o + 3] = py
                                artFreshN++
                            }
                        } else {
                            if (artFadeN < MAX_LINE_BATCH) {
                                val o = artFadeN * 4
                                arterialFadeBuf[o] = tailX; arterialFadeBuf[o + 1] = tailY
                                arterialFadeBuf[o + 2] = px; arterialFadeBuf[o + 3] = py
                                artFadeN++
                            }
                        }
                    }
                    ParticleKind.BLOOD_MIST -> {
                        if (!drawBloodDetails) continue
                        val expand = 1.0f + (1f - alpha) * 0.65f
                        softPaint.color = p.colorHex.toInt()
                        softPaint.alpha = (alpha * 58f).toInt().coerceIn(4, 72)
                        nc.drawCircle(px, py, p.size * ppu * expand, softPaint)
                    }
                    ParticleKind.FLESH_CHUNK -> {
                        if (!drawBloodDetails) continue
                        val cw = max(5f, p.size * ppu * 1.55f)
                        val ch = max(4f, p.size * ppu * 1.15f)
                        val a255 = (alpha * 255f).toInt()
                        if (highGore) {
                            fillPaint.color = 0xFF141110.toInt()
                            fillPaint.alpha = a255
                            nc.drawRect(px - cw * 0.5f - 1.5f, py - ch * 0.5f - 1.5f, px + cw * 0.5f + 1.5f, py + ch * 0.5f + 1.5f, fillPaint)
                        }
                        fillPaint.color = p.colorHex.toInt()
                        fillPaint.alpha = a255
                        nc.drawRect(px - cw * 0.5f, py - ch * 0.5f, px + cw * 0.5f, py + ch * 0.5f, fillPaint)
                    }
                    ParticleKind.BONE_SHARD -> {
                        if (!drawBloodDetails) continue
                        if (boneN < MAX_LINE_BATCH) {
                            val halfLen = max(4f, p.size * ppu * 1.2f)
                            val ang = p.vx * 0.78f + p.life * 7.3f
                            val dx = cos(ang) * halfLen
                            val dy = sin(ang) * halfLen
                            val o = boneN * 4
                            boneBuf[o] = px - dx; boneBuf[o + 1] = py - dy
                            boneBuf[o + 2] = px + dx; boneBuf[o + 3] = py + dy
                            boneN++
                        }
                    }
                    ParticleKind.DUST -> {
                        if (!drawFxDetails) continue
                        val expand = 1f + (1f - alpha) * 0.85f
                        softPaint.color = p.colorHex.toInt()
                        softPaint.alpha = (alpha * 68f).toInt().coerceIn(4, 80)
                        nc.drawCircle(px, py, p.size * ppu * expand, softPaint)
                    }
                    ParticleKind.WOOD -> {
                        if (!drawFx) continue
                        val ww = max(4f, p.size * ppu * 1.4f)
                        val wh = max(2.5f, p.size * ppu * 0.65f)
                        fillPaint.color = p.colorHex.toInt()
                        fillPaint.alpha = (alpha * 255f).toInt()
                        nc.drawRect(px - ww * 0.5f, py - wh * 0.5f, px + ww * 0.5f, py + wh * 0.5f, fillPaint)
                    }
                    ParticleKind.SHOCK_RING -> {
                        if (!drawFxDetails) continue
                        val rad = (p.size + (1f - alpha) * 0.34f) * ppu
                        ringPaint.color = p.colorHex.toInt()
                        ringPaint.alpha = (alpha * 185f).toInt()
                        ringPaint.strokeWidth = if (alpha > 0.5f) 4.0f else 2.2f
                        nc.drawCircle(px, py, rad, ringPaint)
                    }
                    ParticleKind.TOMATO_SPLAT -> {
                        val rad = max(3f, p.size * ppu * (1f + (1f - alpha) * 0.45f))
                        softPaint.color = p.colorHex.toInt()
                        softPaint.alpha = (alpha * 235f).toInt().coerceIn(8, 240)
                        nc.drawCircle(px, py, rad, softPaint)
                    }
                    ParticleKind.FLAME -> {
                        val rad = max(4f, p.size * ppu * (1f + (1f - alpha) * 1.15f))
                        softPaint.color = p.colorHex.toInt()
                        softPaint.alpha = (alpha * 210f).toInt().coerceIn(10, 225)
                        nc.drawCircle(px, py, rad, softPaint)
                    }
                    ParticleKind.EMBER -> {
                        val rad = max(2.2f, p.size * ppu)
                        softPaint.color = p.colorHex.toInt()
                        softPaint.alpha = (alpha * 245f).toInt().coerceIn(12, 250)
                        nc.drawCircle(px, py, rad, softPaint)
                    }
                }
            }

            // Flush all line batches in minimal GPU draw commands!
            val bloodW = max(3.6f, 0.042f * ppu)
            if (bloodFreshN > 0) {
                val c = bloodFreshN * 4
                if (highGore) {
                    linePaint.color = 0x99141110.toInt()
                    linePaint.strokeWidth = bloodW + 2.4f
                    nc.drawLines(bloodFreshBuf, 0, c, linePaint)
                }
                linePaint.color = 0xEC9E140E.toInt()
                linePaint.strokeWidth = bloodW
                nc.drawLines(bloodFreshBuf, 0, c, linePaint)
            }
            if (bloodFadeN > 0) {
                val c = bloodFadeN * 4
                linePaint.color = 0x808B110D.toInt()
                linePaint.strokeWidth = bloodW * 0.85f
                nc.drawLines(bloodFadeBuf, 0, c, linePaint)
            }
            val artW = max(4.2f, 0.052f * ppu)
            if (artFreshN > 0) {
                val c = artFreshN * 4
                if (highGore) {
                    linePaint.color = 0xC02B0302.toInt()
                    linePaint.strokeWidth = artW + 2.6f
                    nc.drawLines(arterialFreshBuf, 0, c, linePaint)
                }
                linePaint.color = 0xF5D92118.toInt()
                linePaint.strokeWidth = artW
                nc.drawLines(arterialFreshBuf, 0, c, linePaint)
            }
            if (artFadeN > 0) {
                val c = artFadeN * 4
                linePaint.color = 0x88D92118.toInt()
                linePaint.strokeWidth = artW * 0.85f
                nc.drawLines(arterialFadeBuf, 0, c, linePaint)
            }
            if (boneN > 0) {
                val c = boneN * 4
                val boneW = max(3.2f, 0.036f * ppu)
                if (highGore) {
                    linePaint.color = 0xEB141110.toInt()
                    linePaint.strokeWidth = boneW + 2.4f
                    nc.drawLines(boneBuf, 0, c, linePaint)
                }
                linePaint.color = 0xFFEBE2CA.toInt()
                linePaint.strokeWidth = boneW
                nc.drawLines(boneBuf, 0, c, linePaint)
            }
            val sparkW = max(2.2f, 0.024f * ppu)
            if (sparkGoldN > 0) {
                linePaint.color = 0xFFFFE59E.toInt()
                linePaint.strokeWidth = sparkW
                nc.drawLines(sparkGoldBuf, 0, sparkGoldN * 4, linePaint)
            }
            if (sparkOrangeN > 0) {
                linePaint.color = 0xFFFF9838.toInt()
                linePaint.strokeWidth = sparkW
                nc.drawLines(sparkOrangeBuf, 0, sparkOrangeN * 4, linePaint)
            }
            fillPaint.alpha = 255
        }

        // 8. Drifting warm embers in the air (0 on None, Low, or Performance Enhancer for rock-solid FPS)
        val emberCount = if (perfBoost) 0 else when (fxQ) {
            QualityLevel.NONE, QualityLevel.LOW -> 0
            QualityLevel.MEDIUM -> 2
            QualityLevel.HIGH -> 4
            QualityLevel.ULTRA_HIGH -> 6
        }
        if (emberCount > 0) {
            val nc = drawContext.canvas.nativeCanvas
            softPaint.isAntiAlias = false
            softPaint.color = 0xFFFFB25A.toInt()
            for (i in 0 until emberCount) {
                val seed = i * 1.37f
                val ex = ((seed * 197f + frameTimeSec * (18f + i * 3f)) % (w + 40f)) - 20f
                val ey = (h * 0.65f) - ((seed * 113f + frameTimeSec * (26f + i * 5f)) % (h * 0.58f))
                val ea = (0.28f + sin(frameTimeSec * 3.1f + seed) * 0.16f).coerceIn(0.08f, 0.5f)
                softPaint.alpha = (ea * 255f).toInt()
                nc.drawCircle(ex, ey, 2.2f + (i % 3) * 0.9f, softPaint)
            }
            softPaint.alpha = 255
        }

        // 9. Floating combat callouts (fast glyph-atlas drop shadow instead of expensive vector STROKE!)
        val callouts = engine.callouts
        if (engine.showCombatCallouts && callouts.isNotEmpty()) {
            val nc = drawContext.canvas.nativeCanvas
            for (i in 0 until callouts.size) {
                val c = callouts[i]
                val alpha = (c.life / c.maxLife).coerceIn(0f, 1f)
                val cx = wx(c.x)
                val cy = wy(c.y)
                val textSizePx = ((if (c.isCritical) 0.19f else 0.135f) * ppu).coerceIn(22f, 54f)
                calloutPaint.textSize = textSizePx
                calloutShadowPaint.textSize = textSizePx
                val a255 = (alpha * 255).toInt()
                calloutShadowPaint.alpha = (alpha * 225).toInt()
                calloutPaint.color = android.graphics.Color.argb(
                    a255,
                    ((c.colorHex shr 16) and 0xFF).toInt(),
                    ((c.colorHex shr 8) and 0xFF).toInt(),
                    (c.colorHex and 0xFF).toInt(),
                )
                nc.drawText(c.text, cx + 2.5f, cy + 2.5f, calloutShadowPaint)
                nc.drawText(c.text, cx, cy, calloutPaint)
            }
        }

        // 10. Foreground diorama depth framing (dark lower edge & corner grass silhouettes)
        with(ArenaBackdropRenderer) {
            drawForegroundFraming(w = w, h = h, ppu = ppu, frameTimeSec = frameTimeSec, detailsQuality = renderDetQ)
        }

        // 11. Sliding camera-lens blood droplets on brutal hits
        if (!perfBoost && goreQ >= QualityLevel.MEDIUM && engine.screenBloodDrops.isNotEmpty()) {
            with(GoreRenderer) {
                drawScreenBloodDrops(engine.screenBloodDrops, w, h, goreQ, lightMode = lightGore)
            }
        }

        // 12. Atmospheric Time & FX cheat filter overlay
        if (!engine.isDemoMode) {
            engine.cheats.mods.screenTintHex?.let { tintHex ->
                drawRect(color = Color(tintHex))
            }
        }

        // 13. Low-HP arterial edge vignette on player injury (fast 4-edge bars instead of per-frame RadialGradient)
        if (fxQ != QualityLevel.NONE && (engine.player.hp < 0.42f || engine.player.bleedRate > 0.006f)) {
            val pulse = 0.72f + sin(frameTimeSec * 5.2f) * 0.28f
            val intensity = ((0.45f - engine.player.hp).coerceAtLeast(0.08f) * 1.15f * pulse).coerceAtMost(0.55f)
            val edgeCol = Color(0xFF7E120E).copy(alpha = intensity * 0.52f)
            val rim = 16f
            drawRect(edgeCol, Offset.Zero, Size(w, rim))
            drawRect(edgeCol, Offset(0f, h - rim), Size(w, rim))
            drawRect(edgeCol, Offset(0f, rim), Size(rim, (h - rim * 2f).coerceAtLeast(0f)))
            drawRect(edgeCol, Offset(w - rim, rim), Size(rim, (h - rim * 2f).coerceAtLeast(0f)))
        }
    }



    private fun DrawScope.drawShadow(f: Fighter, wx: (Float) -> Float, floorY: Float, ppu: Float) {
        val sx = wx(f.pelvisPos.x)
        val heightFactor = (1f - (f.airY / 4.2f)).coerceIn(0.28f, 1f)
        val radX = (if (f.isFallen) 0.72f else 0.38f) * ppu * heightFactor
        val radY = 0.065f * ppu * heightFactor
        drawOval(
            color = Color(0x70070504).copy(alpha = 0.44f * heightFactor),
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
        goreQuality: QualityLevel,
        effectsQuality: QualityLevel,
        lightMode: Boolean = false,
    ) {
        val loadout = f.armorLoadout
        val metal = Color(f.metalTintHex)
        val metalDark = Color(metal.red * 0.58f, metal.green * 0.58f, metal.blue * 0.60f)
        val flash = if (f.hitFlashTimer > 0f) (f.hitFlashTimer / 0.20f) else 0f

        val pelvis = Offset(wx(f.pelvisPos.x), wy(f.pelvisPos.y))
        val chest = Offset(wx(f.chestPos.x), wy(f.chestPos.y))
        val neck = Offset(wx(f.neckPos.x), wy(f.neckPos.y))
        val head = Offset(wx(f.headPos.x), wy(f.headPos.y))
        val fShoulder = Offset(wx(f.frontShoulderPos.x), wy(f.frontShoulderPos.y))
        val fElbow = Offset(wx(f.frontElbowPos.x), wy(f.frontElbowPos.y))
        val fHand = Offset(wx(f.handX), wy(f.handY))
        val oShoulder = if (f.isFallen) {
            Offset(wx(f.ragdollNodes[NodeIdx.L_SHOULDER].x), wy(f.ragdollNodes[NodeIdx.L_SHOULDER].y))
        } else {
            Offset(wx(f.chestPos.x - f.facing * 0.06f), wy(f.chestPos.y))
        }
        val oElbow = Offset(wx(f.offElbowPos.x), wy(f.offElbowPos.y))
        val oHand = Offset(wx(f.offHandPos.x), wy(f.offHandPos.y))
        val fKnee = Offset(wx(f.frontKneePos.x), wy(f.frontKneePos.y))
        val fFoot = Offset(wx(f.frontFootPos.x), wy(f.frontFootPos.y))
        val bKnee = Offset(wx(f.backKneePos.x), wy(f.backKneePos.y))
        val bFoot = Offset(wx(f.backFootPos.x), wy(f.backFootPos.y))

        val inkW = (0.022f * ppu).coerceIn(2.6f, 5.5f)
        val overrideTunic = f.enemyProfile?.tunicColorHex
        val overrideMetal = f.enemyProfile?.metalTintHex

        with(ArmorRenderer) {
            // Flowing heraldic cape behind body (drapes realistically onto mud when fallen!)
            drawDetailedCape(f.capePoints, f.facing, loadout.chestplate, overrideTunic, wx, wy, ppu, inkW)

            // Back leg + footing
            drawDetailedLeg(pelvis, bKnee, bFoot, f.facing, loadout.leggings, loadout.footings, isBackLeg = true, ppu = ppu, inkW = inkW)

            // Back arm (or bleeding shoulder stump when off-hand arm is severed)
            if (f.offHandArmSevered) {
                with(GoreRenderer) {
                    drawSeveredArmStump(oShoulder, f.facing, isFrontArm = false, ppu = ppu, inkW = inkW, frameTimeSec = frameTimeSec, isSpurting = f.offArmStumpSpurtTimer > 0f)
                }
            } else {
                drawDetailedArm(oShoulder, oElbow, oHand, f.facing, loadout.chestplate, isBackArm = true, ppu = ppu, inkW = inkW)
            }

            // Front leg + articulated poleyn + footing
            drawDetailedLeg(pelvis, fKnee, fFoot, f.facing, loadout.leggings, loadout.footings, isBackLeg = false, ppu = ppu, inkW = inkW)

            // Detailed torso cuirass / brigandine / surcoat / gambeson
            drawDetailedTorso(
                pelvis = pelvis,
                chest = chest,
                facing = f.facing,
                chestplate = loadout.chestplate,
                overrideTunicHex = overrideTunic,
                overrideMetalHex = overrideMetal,
                isFlashing = flash > 0.2f && f.hitFlashZone == HitZone.TORSO,
                ppu = ppu,
                inkW = inkW,
            )

            // Persistent gritty blood smears & per-zone slash/stab/crush wounds
            if (goreQuality != QualityLevel.NONE && f.woundCount > 0) {
                val smearAlpha = (0.54f + f.woundCount * 0.12f).coerceAtMost(0.95f)
                val cx = (pelvis.x + chest.x) * 0.5f + f.facing * 0.04f * ppu
                val cy = (pelvis.y + chest.y) * 0.5f
                val rWound = (0.060f + f.woundCount * 0.016f).coerceAtMost(0.125f) * ppu
                drawCircle(Color(0xFF8C140F).copy(alpha = smearAlpha), rWound, Offset(cx, cy))
                drawLine(
                    Color(0xFF6A0D0A).copy(alpha = smearAlpha),
                    Offset(cx - f.facing * 0.03f * ppu, cy),
                    Offset(cx - f.facing * 0.05f * ppu, cy + 0.15f * ppu),
                    strokeWidth = 0.030f * ppu,
                    cap = StrokeCap.Round,
                )
            }

            // Neck gorget / chainmail collar (or torn crimson stump when decapitated!)
            if (f.isDecapitated) {
                with(GoreRenderer) {
                    drawDecapitatedNeckStump(neck, chest, f.facing, ppu, inkW, frameTimeSec)
                }
            } else {
                drawDetailedNeckGorget(
                    chest = chest,
                    neck = neck,
                    facing = f.facing,
                    helmet = loadout.helmet,
                    chestplate = loadout.chestplate,
                    overrideMetalHex = overrideMetal,
                    ppu = ppu,
                    inkW = inkW,
                )
                if (flash > 0.2f && f.hitFlashZone == HitZone.NECK) {
                    drawCircle(Color(0xFFFF4D40).copy(alpha = 0.75f), 0.085f * ppu, neck)
                }

                if (f.helmPoppedOff) {
                    with(GoreRenderer) {
                        drawExposedBatteredHead(head, f.facing, ppu, inkW)
                    }
                } else {
                    // Ultra-detailed custom HelmetPiece
                    drawDetailedHelmet(
                        head = head,
                        facing = f.facing,
                        helmet = loadout.helmet,
                        overrideMetalHex = overrideMetal,
                        ppu = ppu,
                        inkW = inkW,
                        isFlashing = flash > 0.2f && f.hitFlashZone == HitZone.HEAD,
                        isWounded = goreQuality != QualityLevel.NONE && f.woundCount > 0 && f.zoneHp[HitZone.HEAD.ordinal] < 0.85f,
                        isPlayer = f.isPlayer,
                        isBoss = f.isBoss,
                    )
                }
            }

            if (goreQuality != QualityLevel.NONE) {
                with(GoreRenderer) {
                    drawBodyWounds(f, pelvis, chest, neck, head, fElbow, fKnee, ppu, frameTimeSec, goreQuality, lightMode = lightMode || goreQuality <= QualityLevel.LOW)
                }
            }
        }

        // Subtle player identity arrow overhead
        if (f.isPlayer && !f.isFallen) {
            val bob = sin(frameTimeSec * 4.5f) * 0.015f * ppu
            tmpPath.reset()
            tmpPath.moveTo(head.x, head.y - 0.34f * ppu + bob)
            tmpPath.lineTo(head.x - 0.065f * ppu, head.y - 0.43f * ppu + bob)
            tmpPath.lineTo(head.x + 0.065f * ppu, head.y - 0.43f * ppu + bob)
            tmpPath.close()
            drawPath(tmpPath, Color(0xFFE5C57B))
            drawPath(tmpPath, inkColor, style = markerStroke)
        }

        // Crisp dual-layer tapered slash ribbon trail (mid -> tip)
        if (effectsQuality != QualityLevel.NONE && !f.isFallen && !f.weaponArmSevered && !f.hasDroppedWeapon && f.trail.size >= 2) {
            val trail = f.trail
            val n = trail.size
            val isRiposte = f.riposteTimer > 0f
            val tipSpeed = kotlin.math.sqrt(f.tipVx * f.tipVx + f.tipVy * f.tipVy)
            val isFast = tipSpeed > 4.2f
            val outerColor = when {
                isRiposte -> Color(0x88FFBE4A)
                f.isPlayer && isFast -> Color(0x77FFE096)
                f.isPlayer -> Color(0x52FFE2A8)
                isFast -> Color(0x66FF9D8A)
                else -> Color(0x44D5DCE4)
            }
            val innerColor = when {
                isRiposte -> Color(0xCCFFF2C2)
                isFast -> Color(0xBBFFFFFF)
                else -> Color(0x88FFF6E2)
            }
            if (lightMode || effectsQuality == QualityLevel.LOW) {
                val first = trail[0]
                val last = trail[n - 1]
                val tw = (f.weapon.bladeThickness * ppu * 1.25f).coerceIn(3.5f, 12f)
                drawLine(
                    color = outerColor,
                    start = Offset(wx(first.tipX), wy(first.tipY)),
                    end = Offset(wx(last.tipX), wy(last.tipY)),
                    strokeWidth = tw,
                    cap = StrokeCap.Butt,
                )
            } else {
                // Outer luminous tapered crescent polygon
                tmpPath.reset()
                tmpPath.moveTo(wx(trail[0].tipX), wy(trail[0].tipY))
                for (i in 1 until n) {
                    val s = trail[i]
                    tmpPath.lineTo(wx(s.tipX), wy(s.tipY))
                }
                for (i in n - 1 downTo 0) {
                    val s = trail[i]
                    val t = i.toFloat() / (n - 1).coerceAtLeast(1)
                    // Taper tail cleanly toward tip, wider sweep closer to newest edge
                    val blend = 0.25f + (1f - t) * 0.68f
                    val ix = s.midX + (s.tipX - s.midX) * blend
                    val iy = s.midY + (s.tipY - s.midY) * blend
                    tmpPath.lineTo(wx(ix), wy(iy))
                }
                tmpPath.close()
                drawPath(path = tmpPath, color = outerColor)

                // Inner crisp steel core edge along the hottest leading arc
                val coreStart = (n / 3).coerceAtLeast(0)
                if (n - coreStart >= 2) {
                    tmpPath.reset()
                    tmpPath.moveTo(wx(trail[coreStart].tipX), wy(trail[coreStart].tipY))
                    for (i in coreStart + 1 until n) {
                        val s = trail[i]
                        tmpPath.lineTo(wx(s.tipX), wy(s.tipY))
                    }
                    val coreW = (f.weapon.bladeThickness * ppu * if (isRiposte) 0.92f else 0.68f).coerceIn(2.2f, 7.5f)
                    if (kotlin.math.abs(coreW - cachedTrailWidth) > 0.35f) {
                        cachedTrailWidth = coreW
                        cachedTrailStroke = Stroke(width = coreW, cap = StrokeCap.Round, join = StrokeJoin.Round)
                    }
                    drawPath(path = tmpPath, color = innerColor, style = cachedTrailStroke)
                }
            }
        }

        // Active weapon (+ subtle 4-point steel glint on fast swings or riposte window)
        if (!f.isFallen && !f.hasDroppedWeapon && !f.weaponArmSevered) {
            drawWeaponInHand(f, wx, wy, ppu, goreQuality)
            if (effectsQuality != QualityLevel.NONE) {
                val tipSpeed = kotlin.math.sqrt(f.tipVx * f.tipVx + f.tipVy * f.tipVy)
                if (tipSpeed > 4.2f || f.riposteTimer > 0f) {
                    val tx = wx(f.tipX)
                    val ty = wy(f.tipY)
                    val glintSize = (if (f.riposteTimer > 0f) 0.16f else 0.11f) * ppu
                    val glintAlpha = if (f.riposteTimer > 0f) {
                        0.72f + 0.25f * sin(frameTimeSec * 22f)
                    } else {
                        ((tipSpeed - 4.2f) / 6f).coerceIn(0.28f, 0.85f)
                    }
                    val glintTint = if (f.riposteTimer > 0f) Color(0xFFFFD86B) else Color(0xFFFFFBF0)
                    tmpPath.reset()
                    tmpPath.moveTo(tx, ty - glintSize)
                    tmpPath.lineTo(tx + glintSize * 0.22f, ty - glintSize * 0.22f)
                    tmpPath.lineTo(tx + glintSize, ty)
                    tmpPath.lineTo(tx + glintSize * 0.22f, ty + glintSize * 0.22f)
                    tmpPath.lineTo(tx, ty + glintSize)
                    tmpPath.lineTo(tx - glintSize * 0.22f, ty + glintSize * 0.22f)
                    tmpPath.lineTo(tx - glintSize, ty)
                    tmpPath.lineTo(tx - glintSize * 0.22f, ty - glintSize * 0.22f)
                    tmpPath.close()
                    drawPath(tmpPath, glintTint.copy(alpha = glintAlpha))
                    drawCircle(Color.White.copy(alpha = glintAlpha), glintSize * 0.20f, Offset(tx, ty))
                }
            }
        }

        // Front sword arm (or bleeding shoulder stump when weapon arm is severed)
        if (f.weaponArmSevered) {
            with(GoreRenderer) {
                drawSeveredArmStump(fShoulder, f.facing, isFrontArm = true, ppu = ppu, inkW = inkW, frameTimeSec = frameTimeSec, isSpurting = f.armStumpSpurtTimer > 0f)
            }
        } else {
            with(ArmorRenderer) {
                drawDetailedArm(fShoulder, fElbow, fHand, f.facing, loadout.chestplate, isBackArm = false, ppu = ppu, inkW = inkW)
            }
        }

        // Shield or off-hand half-swording grip (hidden if arm severed or shield dropped)
        if (f.weapon.hasShield && !f.isFallen && !f.hasDroppedShield && !f.offHandArmSevered) {
            drawShield(Offset(wx(f.shieldX), wy(f.shieldY)), f.weapon, f.tunicColorHex, metal, ppu)
        } else if (!f.weapon.hasShield && f.gripMode == GripMode.HALF_SWORD && !f.isFallen && !f.weaponArmSevered && !f.offHandArmSevered) {
            drawCircle(inkColor, 0.062f * ppu + inkW * 0.5f, oHand)
            drawCircle(if (loadout.armsProtection > 0.4f) metal else Color(0xFF422C1D), 0.058f * ppu, oHand)
        }
    }



    private fun DrawScope.drawWeaponInHand(
        f: Fighter,
        wx: (Float) -> Float,
        wy: (Float) -> Float,
        ppu: Float,
        goreQuality: QualityLevel,
    ) {
        drawWeaponGeometry(
            weapon = f.weapon,
            pommel = Offset(wx(f.pommelX), wy(f.pommelY)),
            tip = Offset(wx(f.tipX), wy(f.tipY)),
            ppu = ppu,
            isHalfSword = f.gripMode == GripMode.HALF_SWORD,
            bloodCoat = if (goreQuality == QualityLevel.NONE) 0f else f.bloodCoat,
            goreQuality = goreQuality,
            mirrorNormal = f.facing < 0f,
        )
    }

    private fun DrawScope.drawDroppedWeapon(
        dw: DroppedWeapon,
        wx: (Float) -> Float,
        wy: (Float) -> Float,
        ppu: Float,
        goreQuality: QualityLevel,
    ) {
        val half = dw.weapon.totalLength * 0.5f
        val c = cos(dw.angle)
        val s = sin(dw.angle)
        val pommel = Offset(wx(dw.x - c * half), wy(dw.y - s * half))
        val tip = Offset(wx(dw.x + c * half), wy(dw.y + s * half))
        drawWeaponGeometry(
            weapon = dw.weapon,
            pommel = pommel,
            tip = tip,
            ppu = ppu,
            isHalfSword = false,
            bloodCoat = if (goreQuality == QualityLevel.NONE) 0f else 0.25f,
            goreQuality = goreQuality,
            mirrorNormal = tip.x < pommel.x,
        )
    }

    internal fun DrawScope.drawWeaponGeometry(
        weapon: WeaponType,
        pommel: Offset,
        tip: Offset,
        ppu: Float,
        isHalfSword: Boolean,
        bloodCoat: Float = 0f,
        goreQuality: QualityLevel = QualityLevel.HIGH,
        mirrorNormal: Boolean = false,
    ) {
        with(WeaponRenderer) {
            drawDetailedWeapon(
                weapon = weapon,
                pommel = pommel,
                tip = tip,
                ppu = ppu,
                isHalfSword = isHalfSword,
                bloodCoat = bloodCoat,
                goreQuality = goreQuality,
                mirrorNormal = mirrorNormal,
            )
        }
    }

    internal fun DrawScope.drawShield(
        pos: Offset,
        weapon: WeaponType,
        tunicColorHex: Long,
        metal: Color,
        ppu: Float,
    ) {
        with(WeaponRenderer) {
            drawDetailedShield(
                pos = pos,
                weapon = weapon,
                tunicColorHex = tunicColorHex,
                metal = metal,
                ppu = ppu,
            )
        }
    }

    private fun DrawScope.drawPlayerBladeGuide(player: Fighter, wx: (Float) -> Float, wy: (Float) -> Float, ppu: Float) {
        val tip = Offset(wx(player.tipX), wy(player.tipY))
        val targetColor = if (player.gripMode == GripMode.HALF_SWORD) Color(0xCCE5C57B) else Color(0x77EDE3CE)
        drawCircle(targetColor, 0.05f * ppu, tip, style = bladeGuideStroke)
    }

    private fun DrawScope.drawThrownProjectiles(
        projectiles: List<ThrownProjectile>,
        wx: (Float) -> Float,
        wy: (Float) -> Float,
        ppu: Float,
    ) {
        val inkW = (0.016f * ppu).coerceIn(2f, 4f)
        for (i in 0 until projectiles.size) {
            val p = projectiles[i]
            val fadeAlpha = (p.life / 1.2f).coerceIn(0f, 1f)
            if (fadeAlpha <= 0.03f) continue
            val sx = wx(p.x)
            val sy = wy(p.y)
            val rad = max(5f, p.size * ppu)

            when (p.kind) {
                ThrownItemKind.TOMATO -> {
                    if (p.squashed) {
                        val splatW = rad * 2.5f
                        val splatH = rad * 0.85f
                        drawOval(
                            color = Color(0xFFB31D15).copy(alpha = fadeAlpha * 0.88f),
                            topLeft = Offset(sx - splatW * 0.5f, sy - splatH * 0.5f),
                            size = Size(splatW, splatH),
                        )
                        drawOval(
                            color = Color(0xFFE03E26).copy(alpha = fadeAlpha * 0.92f),
                            topLeft = Offset(sx - splatW * 0.36f, sy - splatH * 0.36f),
                            size = Size(splatW * 0.72f, splatH * 0.72f),
                        )
                        drawCircle(
                            color = Color(0xFFF2C94C).copy(alpha = fadeAlpha * 0.95f),
                            radius = max(1.5f, rad * 0.16f),
                            center = Offset(sx - splatW * 0.15f, sy),
                        )
                        drawCircle(
                            color = Color(0xFFF2C94C).copy(alpha = fadeAlpha * 0.95f),
                            radius = max(1.5f, rad * 0.14f),
                            center = Offset(sx + splatW * 0.18f, sy - splatH * 0.1f),
                        )
                    } else {
                        drawCircle(inkColor.copy(alpha = fadeAlpha), rad + inkW, Offset(sx, sy))
                        drawCircle(Color(0xFFC82319).copy(alpha = fadeAlpha), rad, Offset(sx, sy))
                        drawCircle(Color(0xFFE8422A).copy(alpha = fadeAlpha), rad * 0.72f, Offset(sx - rad * 0.14f, sy - rad * 0.14f))
                        drawCircle(Color(0xFFFFA58A).copy(alpha = fadeAlpha * 0.85f), rad * 0.24f, Offset(sx - rad * 0.32f, sy - rad * 0.32f))
                        // Rotating green stem calyx
                        val ca = cos(p.angle)
                        val sa = sin(p.angle)
                        val stemCx = sx + sa * rad * 0.65f
                        val stemCy = sy - ca * rad * 0.65f
                        drawLine(
                            color = Color(0xFF3E7A2A).copy(alpha = fadeAlpha),
                            start = Offset(stemCx - ca * rad * 0.38f, stemCy - sa * rad * 0.38f),
                            end = Offset(stemCx + ca * rad * 0.38f, stemCy + sa * rad * 0.38f),
                            strokeWidth = max(2f, rad * 0.26f),
                            cap = StrokeCap.Round,
                        )
                    }
                }
                ThrownItemKind.ROCK -> {
                    val ca = cos(p.angle)
                    val sa = sin(p.angle)
                    val r0 = rad * 1.05f
                    val r1 = rad * 0.88f
                    val r2 = rad * 1.12f
                    val r3 = rad * 0.82f
                    val r4 = rad * 0.96f
                    tmpPath.reset()
                    tmpPath.moveTo(sx + ca * r0, sy + sa * r0)
                    val a1 = p.angle + 1.25f
                    tmpPath.lineTo(sx + cos(a1) * r1, sy + sin(a1) * r1)
                    val a2 = p.angle + 2.55f
                    tmpPath.lineTo(sx + cos(a2) * r2, sy + sin(a2) * r2)
                    val a3 = p.angle + 3.90f
                    tmpPath.lineTo(sx + cos(a3) * r3, sy + sin(a3) * r3)
                    val a4 = p.angle + 5.15f
                    tmpPath.lineTo(sx + cos(a4) * r4, sy + sin(a4) * r4)
                    tmpPath.close()
                    drawPath(tmpPath, Color(0xFF7C7973).copy(alpha = fadeAlpha))
                    drawPath(tmpPath, inkColor.copy(alpha = fadeAlpha), style = markerStroke)
                    drawCircle(
                        color = Color(0xFFA9A59B).copy(alpha = fadeAlpha * 0.85f),
                        radius = rad * 0.32f,
                        center = Offset(sx - rad * 0.22f, sy - rad * 0.22f),
                    )
                }
            }
        }
    }

    private fun DrawScope.drawLimb(a: Offset, b: Offset, width: Float, color: Color, inkW: Float = 4f) {
        // Bold Bloody Bastards ink silhouette underneath every limb
        drawLine(color = inkColor, start = a, end = b, strokeWidth = width + inkW * 2f, cap = StrokeCap.Round)
        drawLine(color = color, start = a, end = b, strokeWidth = width, cap = StrokeCap.Round)
    }

}
