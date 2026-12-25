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

        // 1. Coded overcast sky, subtle sun disc, drifting cloud bands & distant castle skyline
        drawCodedSkyAndLandscape(
            w = w,
            h = h,
            vpX = vpX,
            vpY = vpY,
            horizonY = backFenceBaseY,
            camWorldX = camWorldX,
            ppu = ppu,
            frameTimeSec = frameTimeSec,
        )

        // 2. Coded 3D perspective flanking timber spectator stands converging toward (vpX, vpY)
        drawPerspectiveStands(
            w = w,
            horizonY = backFenceBaseY,
            vpX = vpX,
            vpY = vpY,
            ppu = ppu,
            leftCornerX = leftCornerX,
            rightCornerX = rightCornerX,
        )

        // Soft atmospheric mist right along the horizon line so foreground silhouettes pop sharply
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(
                    Color.Transparent,
                    Color(0x55B2A58C),
                    Color(0x3293866E),
                    Color.Transparent,
                ),
                startY = backFenceBaseY - 1.1f * ppu,
                endY = backFenceBaseY + 0.25f * ppu,
            ),
            topLeft = Offset(0f, backFenceBaseY - 1.1f * ppu),
            size = Size(w, 1.35f * ppu),
        )

        // 3. Opaque coded 3D one-point perspective dirt & straw tournament floor
        drawCodedPerspectiveFloor(
            w = w,
            h = h,
            vpX = vpX,
            vpY = vpY,
            groundSpanTop = backFenceBaseY,
            floorTopY = floorTopY,
            camWorldX = camWorldX,
            ppu = ppu,
            wx = ::wx,
        )

        // 4. Full 3D perspective wooden tournament list fences (back rail + angled left/right side wings)
        drawPerspectiveArenaFences(
            leftCornerX = leftCornerX,
            rightCornerX = rightCornerX,
            backBaseY = backFenceBaseY,
            floorTopY = floorTopY,
            vpX = vpX,
            vpY = vpY,
            ppu = ppu,
            frameTimeSec = frameTimeSec,
            wx = ::wx,
        )

        // Permanent crisp crimson blood puddles soaked across the muddy perspective floor
        for (d in engine.bloodDecals) {
            val dx = wx(d.x)
            val radX = d.radiusX * ppu
            val radY = d.radiusY * ppu * 0.72f
            drawOval(
                color = Color(0xFF1F0302).copy(alpha = (d.alpha * 0.92f).coerceAtMost(0.95f)),
                topLeft = Offset(dx - radX - 2.5f, floorTopY - radY * 0.32f - 2f),
                size = Size(radX * 2f + 5f, radY * 1.52f + 4f),
            )
            drawOval(
                color = Color(0xFF8C140F).copy(alpha = (d.alpha * 1.15f).coerceAtMost(0.96f)),
                topLeft = Offset(dx - radX, floorTopY - radY * 0.3f),
                size = Size(radX * 2f, radY * 1.4f),
            )
            drawOval(
                color = Color(0xFFC4201B).copy(alpha = (d.alpha * 0.55f).coerceAtMost(0.65f)),
                topLeft = Offset(dx - radX * 0.58f, floorTopY - radY * 0.16f),
                size = Size(radX * 1.16f, radY * 0.68f),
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

        // 6. Subtle diegetic blade-guidance arc for the player (hidden on title demo duel)
        if (!engine.player.isFallen && engine.outcome == BoutOutcome.NONE && !engine.isDemoMode) {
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
                    val tailX = px - p.vx * 0.024f * ppu
                    val tailY = py + p.vy * 0.024f * ppu
                    val dropRad = max(2.4f, p.size * ppu)
                    drawLine(
                        color = Color(p.colorHex).copy(alpha = alpha * 0.85f),
                        start = Offset(tailX, tailY),
                        end = Offset(px, py),
                        strokeWidth = dropRad * 1.45f,
                        cap = StrokeCap.Round,
                    )
                    drawCircle(
                        color = Color(p.colorHex).copy(alpha = alpha * 0.96f),
                        radius = dropRad,
                        center = Offset(px, py),
                    )
                }
                ParticleKind.FLESH_CHUNK -> {
                    val cw = max(5.5f, p.size * ppu * 1.85f)
                    val ch = max(4.0f, p.size * ppu * 1.25f)
                    drawOval(
                        color = inkColor.copy(alpha = alpha * 0.92f),
                        topLeft = Offset(px - cw * 0.5f - 1.5f, py - ch * 0.5f - 1.5f),
                        size = Size(cw + 3f, ch + 3f),
                    )
                    drawOval(
                        color = Color(p.colorHex).copy(alpha = alpha),
                        topLeft = Offset(px - cw * 0.5f, py - ch * 0.5f),
                        size = Size(cw, ch),
                    )
                    drawCircle(
                        color = Color(0xFFD12822).copy(alpha = alpha * 0.72f),
                        radius = ch * 0.24f,
                        center = Offset(px - cw * 0.14f, py - ch * 0.14f),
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

    private fun DrawScope.drawCodedSkyAndLandscape(
        w: Float,
        h: Float,
        vpX: Float,
        vpY: Float,
        horizonY: Float,
        camWorldX: Float,
        ppu: Float,
        frameTimeSec: Float,
    ) {
        // Opaque overcast European sky gradient fading into dusty golden-grey horizon haze
        drawRect(
            brush = Brush.verticalGradient(
                colorStops = arrayOf(
                    0.00f to Color(0xFF23282D),
                    0.28f to Color(0xFF3E454A),
                    0.58f to Color(0xFF6B6A62),
                    0.82f to Color(0xFF9C917D),
                    1.00f to Color(0xFFB3A48A),
                ),
                startY = 0f,
                endY = horizonY + 18f,
            ),
            topLeft = Offset.Zero,
            size = Size(w, horizonY + 24f),
        )

        // Subtle diffused sun halo behind overcast clouds
        val sunCenter = Offset(w * 0.24f - camWorldX * ppu * 0.04f, h * 0.20f)
        val sunR = max(w, h) * 0.34f
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color(0x4AEFE3C4), Color(0x18D8C6A2), Color.Transparent),
                center = sunCenter,
                radius = sunR,
            ),
            radius = sunR,
            center = sunCenter,
        )

        // Slowly drifting layered overcast cloud strata
        for (i in 0 until 5) {
            val drift = ((frameTimeSec * (4.5f + i * 2.1f) - camWorldX * ppu * (0.03f + i * 0.01f)) % (w + 320f)) - 160f
            val cy = h * (0.10f + i * 0.075f)
            val cw = w * (0.34f + (i % 3) * 0.14f)
            val ch = h * (0.038f + (i % 2) * 0.022f)
            drawOval(
                color = if (i % 2 == 0) Color(0x1CB8B1A3) else Color(0x14202529),
                topLeft = Offset(drift, cy - ch * 0.5f),
                size = Size(cw, ch),
            )
            drawOval(
                color = Color(0x14CEC3AE),
                topLeft = Offset((drift + w * 0.52f) % (w + 260f) - 130f, cy + ch * 0.3f),
                size = Size(cw * 0.72f, ch * 0.8f),
            )
        }

        // Far parallax rolling hills fading into sky haze
        val farShift = -camWorldX * ppu * 0.10f
        val farHills = Path().apply {
            moveTo(-40f, horizonY + 12f)
            lineTo(-40f, horizonY - 0.55f * ppu)
            quadraticTo(w * 0.18f + farShift, horizonY - 1.25f * ppu, w * 0.42f + farShift, horizonY - 0.62f * ppu)
            quadraticTo(w * 0.68f + farShift, horizonY - 1.18f * ppu, w * 0.88f + farShift, horizonY - 0.68f * ppu)
            quadraticTo(w * 1.02f + farShift, horizonY - 0.92f * ppu, w + 40f, horizonY - 0.58f * ppu)
            lineTo(w + 40f, horizonY + 12f)
            close()
        }
        drawPath(farHills, Color(0xFF756E61))

        // Mid-distance parallax medieval castle curtain wall, towers, gatehouse & chapel spire
        val castleShift = -camWorldX * ppu * 0.22f
        val cx = vpX + castleShift * 0.55f
        val castleColor = Color(0xFF4F4B45)
        val castleDark = Color(0xFF3A3631)
        val castleRim = Color(0xFF6A6358)
        val baseY = horizonY + 4f

        // Curtain wall stretching behind arena center
        val wallHalfW = 4.6f * ppu
        val wallH = 1.05f * ppu
        drawRect(castleColor, Offset(cx - wallHalfW, baseY - wallH), Size(wallHalfW * 2f, wallH))
        drawRect(castleRim, Offset(cx - wallHalfW, baseY - wallH), Size(wallHalfW * 2f, 0.08f * ppu))

        // Wall battlements (merlons)
        var mx = cx - wallHalfW
        while (mx < cx + wallHalfW - 0.12f * ppu) {
            drawRect(castleColor, Offset(mx, baseY - wallH - 0.14f * ppu), Size(0.18f * ppu, 0.14f * ppu))
            mx += 0.34f * ppu
        }

        // Tall cathedral / keep spire peeking in the distant mist
        val spireX = cx - 0.85f * ppu
        val spireBaseY = baseY - wallH
        drawRect(castleDark, Offset(spireX - 0.22f * ppu, spireBaseY - 0.82f * ppu), Size(0.44f * ppu, 0.82f * ppu))
        val spireCone = Path().apply {
            moveTo(spireX - 0.26f * ppu, spireBaseY - 0.82f * ppu)
            lineTo(spireX, spireBaseY - 1.92f * ppu)
            lineTo(spireX + 0.26f * ppu, spireBaseY - 0.82f * ppu)
            close()
        }
        drawPath(spireCone, castleDark)

        // Central arched gatehouse
        val gateW = 1.1f * ppu
        val gateH = 1.48f * ppu
        drawRect(castleDark, Offset(cx - gateW * 0.5f, baseY - gateH), Size(gateW, gateH))
        drawRect(castleRim, Offset(cx - gateW * 0.5f, baseY - gateH), Size(gateW, 0.09f * ppu))
        // Dark archway opening leading toward the horizon vanishing point
        val archW = 0.52f * ppu
        val archH = 0.72f * ppu
        val archPath = Path().apply {
            moveTo(cx - archW * 0.5f, baseY)
            lineTo(cx - archW * 0.5f, baseY - archH * 0.55f)
            quadraticTo(cx, baseY - archH * 1.15f, cx + archW * 0.5f, baseY - archH * 0.55f)
            lineTo(cx + archW * 0.5f, baseY)
            close()
        }
        drawPath(archPath, Color(0xFF1F1B18))

        // Twin flanking keep towers with conical slate roofs
        for (side in floatArrayOf(-3.1f, 3.1f)) {
            val tx = cx + side * ppu
            val tw = 0.92f * ppu
            val th = 1.95f * ppu
            drawRect(castleDark, Offset(tx - tw * 0.5f, baseY - th), Size(tw, th))
            drawRect(castleColor, Offset(tx - tw * 0.16f, baseY - th), Size(tw * 0.42f, th))
            val roof = Path().apply {
                moveTo(tx - tw * 0.62f, baseY - th)
                lineTo(tx, baseY - th - 0.85f * ppu)
                lineTo(tx + tw * 0.62f, baseY - th)
                close()
            }
            drawPath(roof, Color(0xFF2D2B2A))
            // Narrow arrow slits
            drawRect(Color(0xFF1C1917), Offset(tx - 0.03f * ppu, baseY - th * 0.72f), Size(0.06f * ppu, 0.24f * ppu))
            drawRect(Color(0xFF1C1917), Offset(tx - 0.03f * ppu, baseY - th * 0.42f), Size(0.06f * ppu, 0.24f * ppu))
        }

        // Flanking distant striped medieval pavilion tents
        val tentShift = -camWorldX * ppu * 0.34f
        for (idx in 0 until 4) {
            val side = if (idx < 2) -1f else 1f
            val local = if (idx % 2 == 0) 2.25f else 4.95f
            val tx = vpX + side * local * ppu + tentShift * 0.45f
            val tentW = 0.96f * ppu
            val tentH = 0.78f * ppu
            val tentCol = if (idx % 2 == 0) Color(0xFF6B2823) else Color(0xFF8C7B5C)
            val tentBody = Path().apply {
                moveTo(tx - tentW * 0.5f, baseY)
                lineTo(tx - tentW * 0.42f, baseY - tentH * 0.42f)
                lineTo(tx, baseY - tentH)
                lineTo(tx + tentW * 0.42f, baseY - tentH * 0.42f)
                lineTo(tx + tentW * 0.5f, baseY)
                close()
            }
            drawPath(tentBody, tentCol)
            drawLine(Color(0xFFCBBBA0).copy(alpha = 0.45f), Offset(tx, baseY - tentH), Offset(tx, baseY), strokeWidth = 0.09f * ppu)
            drawPath(tentBody, inkColor.copy(alpha = 0.45f), style = Stroke(width = 1.6f, join = StrokeJoin.Round))
            // Tiny tent pole pennant
            val sway = sin(frameTimeSec * 2.2f + idx) * 0.06f * ppu
            drawLine(Color(0xFF2B221B), Offset(tx, baseY - tentH), Offset(tx, baseY - tentH - 0.34f * ppu), strokeWidth = 2f)
            val penn = Path().apply {
                moveTo(tx, baseY - tentH - 0.34f * ppu)
                lineTo(tx + side * 0.28f * ppu + sway, baseY - tentH - 0.26f * ppu)
                lineTo(tx, baseY - tentH - 0.18f * ppu)
                close()
            }
            drawPath(penn, if (idx % 2 == 0) Color(0xFF8A2B24) else Color(0xFFA88948))
        }
        // Subtle lower sky shaft for crisp figure-ground contrast
        val _unusedVpY = vpY
        drawRect(
            brush = Brush.linearGradient(
                colors = listOf(Color(0x18F2E6CB), Color.Transparent),
                start = Offset(w * 0.05f, _unusedVpY * 0.05f),
                end = Offset(w * 0.58f, horizonY),
            ),
            topLeft = Offset.Zero,
            size = Size(w, horizonY),
        )
    }

    private fun DrawScope.drawPerspectiveStands(
        w: Float,
        horizonY: Float,
        vpX: Float,
        vpY: Float,
        ppu: Float,
        leftCornerX: Float,
        rightCornerX: Float,
    ) {
        val woodDark = Color(0xFF33261B)
        val woodMid = Color(0xFF473526)
        val roofCol = Color(0xFF29221C)
        val crowdCol = Color(0xFF211B16)

        fun drawStandWing(anchorX: Float, isLeft: Boolean) {
            val sideSign = if (isLeft) -1f else 1f
            val outerX = if (isLeft) -60f else w + 60f
            val farY = horizonY
            val nearFactor = 1.48f
            val farTopY = horizonY - 1.12f * ppu
            val nearTopY = horizonY - 1.12f * ppu * nearFactor
            val roofTopFarY = farTopY - 0.36f * ppu
            val roofTopNearY = nearTopY - 0.36f * ppu * nearFactor

            // Rear timber stand body receding toward anchorX
            val standWall = Path().apply {
                moveTo(anchorX, farY)
                lineTo(outerX, farY + 0.14f * ppu)
                lineTo(outerX, nearTopY)
                lineTo(anchorX, farTopY)
                close()
            }
            drawPath(standWall, woodDark.copy(alpha = 0.90f))

            // Stepped perspective seating planks + shadowed spectator silhouettes
            for (row in 1..3) {
                val frac = row * 0.24f
                val ryFar = farY - (farY - farTopY) * frac
                val ryNear = (farY + 0.14f * ppu) - ((farY + 0.14f * ppu) - nearTopY) * frac
                drawLine(woodMid, Offset(anchorX, ryFar), Offset(outerX, ryNear), strokeWidth = 3f + row)
                // Crowd silhouettes seated along each receding tier
                val steps = 7
                for (s in 0 until steps) {
                    val u = (s + 0.45f) / steps
                    val px = anchorX + (outerX - anchorX) * u
                    val py = ryFar + (ryNear - ryFar) * u
                    val headR = (0.048f + u * 0.030f) * ppu
                    drawCircle(crowdCol, headR, Offset(px, py - headR * 1.4f))
                    drawRect(crowdCol, Offset(px - headR * 1.05f, py - headR * 0.5f), Size(headR * 2.1f, headR * 1.1f))
                }
            }

            // Pitched perspective timber roof converging along vanishing sightline
            val roof = Path().apply {
                moveTo(anchorX - sideSign * 0.10f * ppu, farTopY)
                lineTo(outerX, nearTopY)
                lineTo(outerX, roofTopNearY)
                lineTo(anchorX - sideSign * 0.06f * ppu, roofTopFarY)
                close()
            }
            drawPath(roof, roofCol)
            drawLine(
                color = inkColor.copy(alpha = 0.72f),
                start = Offset(anchorX - sideSign * 0.10f * ppu, farTopY),
                end = Offset(outerX, nearTopY),
                strokeWidth = 2.6f,
            )

            // Vertical perspective timber pillars
            for (p in 0..3) {
                val u = p / 3f
                val px = anchorX + (outerX - anchorX) * (u * u * 0.5f + u * 0.5f)
                val pyBot = farY + 0.14f * ppu * u
                val pyTop = farTopY + (nearTopY - farTopY) * u
                drawLine(Color(0xFF281D15), Offset(px, pyBot), Offset(px, pyTop), strokeWidth = (0.055f + u * 0.05f) * ppu)
            }
        }

        // Only draw side stands where their corner reaches near the viewport
        val _unusedVp = vpX + vpY
        if (leftCornerX > -w * 0.6f && _unusedVp.isFinite()) drawStandWing(leftCornerX + 0.4f * ppu, isLeft = true)
        if (rightCornerX < w * 1.6f && _unusedVp.isFinite()) drawStandWing(rightCornerX - 0.4f * ppu, isLeft = false)
    }

    private fun DrawScope.drawCodedPerspectiveFloor(
        w: Float,
        h: Float,
        vpX: Float,
        vpY: Float,
        groundSpanTop: Float,
        floorTopY: Float,
        camWorldX: Float,
        ppu: Float,
        wx: (Float) -> Float,
    ) {
        // Opaque earthy tournament ground plane fading darker near the foreground edge
        drawRect(
            brush = Brush.verticalGradient(
                colorStops = arrayOf(
                    0.00f to Color(0xFF5C503F),
                    0.18f to Color(0xFF4C4030),
                    0.52f to Color(0xFF392E22),
                    1.00f to Color(0xFF1F1711),
                ),
                startY = groundSpanTop,
                endY = h,
            ),
            topLeft = Offset(0f, groundSpanTop),
            size = Size(w, h - groundSpanTop),
        )

        // Subtle alternating packed-dirt perspective depth bands spaced quadratically near camera
        val depthSteps = floatArrayOf(0.0f, 0.12f, 0.25f, 0.40f, 0.56f, 0.74f, 0.92f, 1.0f)
        for (idx in 0 until depthSteps.size - 1) {
            val s0 = depthSteps[idx]
            val s1 = depthSteps[idx + 1]
            val y0 = groundSpanTop + (h - groundSpanTop) * (s0 * s0 * 0.62f + s0 * 0.38f)
            val y1 = groundSpanTop + (h - groundSpanTop) * (s1 * s1 * 0.62f + s1 * 0.38f)
            if (idx % 2 == 0) {
                drawRect(
                    color = Color(0x14A4906B),
                    topLeft = Offset(0f, y0),
                    size = Size(w, y1 - y0),
                )
            }
            drawLine(
                color = Color(0xFF1B130D).copy(alpha = 0.18f + s1 * 0.16f),
                start = Offset(0f, y1),
                end = Offset(w, y1),
                strokeWidth = 1.2f + s1 * 1.8f,
            )
        }

        // One-point perspective rut & stone lane lines converging strictly to (vpX, vpY)
        val denom = (floorTopY - vpY).coerceAtLeast(1f)
        val tTop = (groundSpanTop - vpY) / denom
        val tBot = (h - vpY) / denom
        for (i in -14..14) {
            val footX = wx(i * 0.85f)
            val backX = vpX + (footX - vpX) * tTop
            val nearX = vpX + (footX - vpX) * tBot
            val major = (i % 3 == 0)
            drawLine(
                color = if (major) Color(0xFF21170F).copy(alpha = 0.36f) else Color(0xFF8C7A58).copy(alpha = 0.16f),
                start = Offset(backX, groundSpanTop),
                end = Offset(nearX, h),
                strokeWidth = if (major) 2.5f else 1.3f,
            )
        }

        // Crisp foreshortened center duel ring painted in faded lime/chalk on the fighting dirt
        val centerX = wx(0f)
        val ringRx = 1.95f * ppu
        val ringRy = 0.24f * ppu
        drawOval(
            color = Color(0x36CFC2A4),
            topLeft = Offset(centerX - ringRx, floorTopY - ringRy * 0.55f),
            size = Size(ringRx * 2f, ringRy * 1.35f),
            style = Stroke(width = (0.045f * ppu).coerceIn(2f, 5f)),
        )
        // Center duel line across the ring converging slightly toward vanishing point
        drawLine(
            color = Color(0x32CFC2A4),
            start = Offset(vpX + (centerX - vpX) * tTop, groundSpanTop),
            end = Offset(vpX + (centerX - vpX) * tBot, h),
            strokeWidth = (0.03f * ppu).coerceIn(1.5f, 3.5f),
        )

        // Deterministic scattered straw tufts & dark mud pebbles scaled by perspective depth
        for (k in 0 until 42) {
            val seedX = ((k * 37 % 100) / 100f - 0.5f) * 16f
            val u = ((k * 53 % 100) / 100f)
            val p = u * u * 0.65f + u * 0.35f
            val sy = groundSpanTop + (h - groundSpanTop) * p
            val sx = wx(seedX) + (camWorldX * 0f)
            if (sx in -30f..(w + 30f)) {
                val len = (0.06f + u * 0.16f) * ppu
                if (k % 3 == 0) {
                    drawOval(
                        color = Color(0x4518110C),
                        topLeft = Offset(sx - len * 0.5f, sy - len * 0.16f),
                        size = Size(len, len * 0.30f),
                    )
                } else {
                    drawLine(
                        color = Color(0x52B59F6E),
                        start = Offset(sx - len * 0.5f, sy),
                        end = Offset(sx + len * 0.5f, sy + len * 0.12f * (if (k % 2 == 0) 1f else -1f)),
                        strokeWidth = (1.2f + u * 1.6f),
                        cap = StrokeCap.Round,
                    )
                }
            }
        }
    }

    private fun DrawScope.drawPerspectiveArenaFences(
        leftCornerX: Float,
        rightCornerX: Float,
        backBaseY: Float,
        floorTopY: Float,
        vpX: Float,
        vpY: Float,
        ppu: Float,
        frameTimeSec: Float,
        wx: (Float) -> Float,
    ) {
        val h = size.height
        val w = size.width
        val woodDark = Color(0xFF3E2D1E)
        val woodMid = Color(0xFF5A422D)
        val woodHighlight = Color(0xFF7D6041)
        val ironCol = Color(0xFF242120)
        val inkAlpha = 0.72f

        // --- A. Distant back wooden tournament fence stretching across the horizon ---
        val backPostH = 0.66f * ppu
        val backPostW = (0.072f * ppu).coerceAtLeast(6f)
        val backTopRailY = backBaseY - backPostH * 0.80f
        val backLowRailY = backBaseY - backPostH * 0.36f
        val fenceSpanMin = -PhysicsEngine.ARENA_HALF_WIDTH - 2.2f
        val fenceSpanMax = PhysicsEngine.ARENA_HALF_WIDTH + 2.2f

        // Ground shadow strip directly under the back fence
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(Color(0x550C0805), Color.Transparent),
                startY = backBaseY - 2f,
                endY = backBaseY + 0.14f * ppu,
            ),
            topLeft = Offset(0f, backBaseY - 2f),
            size = Size(w, 0.15f * ppu),
        )

        // Back fence horizontal timber rails spanning full visible width
        val railThickness = (0.068f * ppu).coerceAtLeast(5f)
        val xStart = wx(fenceSpanMin).coerceAtMost(-40f)
        val xEnd = wx(fenceSpanMax).coerceAtLeast(w + 40f)
        fun drawBackRail(ry: Float) {
            drawRect(inkColor.copy(alpha = inkAlpha), Offset(xStart, ry - 2f), Size(xEnd - xStart, railThickness + 4f))
            drawRect(woodMid, Offset(xStart, ry), Size(xEnd - xStart, railThickness))
            drawRect(woodHighlight.copy(alpha = 0.65f), Offset(xStart, ry), Size(xEnd - xStart, railThickness * 0.32f))
        }
        drawBackRail(backTopRailY)
        drawBackRail(backLowRailY)

        // Back fence posts + subtle fluttering heraldic pennants every 3rd post
        var worldPostX = -7.2f
        var postIdx = 0
        while (worldPostX <= 7.21f) {
            val px = wx(worldPostX)
            if (px in -80f..(w + 80f)) {
                val isCorner = kotlin.math.abs(kotlin.math.abs(worldPostX) - PhysicsEngine.ARENA_HALF_WIDTH) < 0.45f
                val ph = if (isCorner) backPostH * 1.18f else backPostH
                val pw = if (isCorner) backPostW * 1.25f else backPostW
                val topY = backBaseY - ph

                // Diagonal timber brace between every pair of posts
                val nextPx = wx(worldPostX + 1.2f)
                if (postIdx % 2 == 0) {
                    drawLine(
                        color = woodDark,
                        start = Offset(px, backTopRailY + railThickness * 0.5f),
                        end = Offset(nextPx, backLowRailY + railThickness * 0.5f),
                        strokeWidth = (0.042f * ppu).coerceAtLeast(3.5f),
                    )
                } else {
                    drawLine(
                        color = woodDark,
                        start = Offset(px, backLowRailY + railThickness * 0.5f),
                        end = Offset(nextPx, backTopRailY + railThickness * 0.5f),
                        strokeWidth = (0.042f * ppu).coerceAtLeast(3.5f),
                    )
                }

                // Vertical post with bevel & iron nail studs
                drawRect(inkColor.copy(alpha = 0.85f), Offset(px - pw * 0.5f - 2f, topY - 2f), Size(pw + 4f, ph + 4f))
                drawRect(woodDark, Offset(px - pw * 0.5f, topY), Size(pw, ph))
                drawRect(woodHighlight.copy(alpha = 0.55f), Offset(px - pw * 0.4f, topY), Size(pw * 0.28f, ph))
                drawCircle(ironCol, (pw * 0.16f).coerceAtLeast(1.8f), Offset(px, backTopRailY + railThickness * 0.5f))
                drawCircle(ironCol, (pw * 0.16f).coerceAtLeast(1.8f), Offset(px, backLowRailY + railThickness * 0.5f))

                // Occasional muted pennant pole rising above the back fence
                if (postIdx % 3 == 1) {
                    val poleH = 0.72f * ppu
                    val poleTop = topY - poleH
                    drawLine(woodDark, Offset(px, topY), Offset(px, poleTop), strokeWidth = (0.025f * ppu).coerceAtLeast(2f))
                    val sway = sin(frameTimeSec * 2.4f + postIdx * 1.1f) * 0.08f * ppu
                    val flagColor = if (postIdx % 2 == 0) Color(0xFF7D2520) else Color(0xFF9E7B3A)
                    val flag = Path().apply {
                        moveTo(px, poleTop + 2f)
                        lineTo(px + 0.42f * ppu + sway, poleTop + 0.11f * ppu + sway * 0.35f)
                        lineTo(px + 0.06f * ppu, poleTop + 0.24f * ppu)
                        close()
                    }
                    drawPath(flag, flagColor.copy(alpha = 0.88f))
                    drawPath(flag, inkColor.copy(alpha = 0.55f), style = Stroke(width = 1.6f, join = StrokeJoin.Round))
                }
            }
            worldPostX += 1.2f
            postIdx++
        }

        // --- B. True 3D perspective LEFT & RIGHT angled wooden side fences ---
        // Projects from back pit corner (ARENA_HALF_WIDTH) diagonally toward the foreground camera edge
        fun drawSideWing(cornerBackX: Float, isLeft: Boolean) {
            val sideSign = if (isLeft) -1f else 1f
            val depthSamples = 5 // 0 = far corner at back fence, 4 = foreground near viewer
            data class PostGeom(val bx: Float, val by: Float, val topY: Float, val width: Float, val railH: Float, val depthScale: Float)

            val posts = ArrayList<PostGeom>(depthSamples)
            for (i in 0 until depthSamples) {
                val u = i.toFloat() / (depthSamples - 1) // 0..1 depth progress
                // Perspective foreshortening curve: posts accelerate toward camera
                val p = u * u * 0.55f + u * 0.45f
                val by = backBaseY + (floorTopY + 0.56f * ppu - backBaseY) * p
                val perspFactor = ((by - vpY) / (backBaseY - vpY).coerceAtLeast(1f)).coerceIn(0.85f, 3.2f)
                // Side edge projects outward from the vanishing point + slightly wider toward the viewer
                val bx = vpX + (cornerBackX - vpX) * perspFactor + sideSign * (0.14f * ppu * u)
                val postH = backPostH * perspFactor * 1.06f
                val postW = backPostW * perspFactor * 1.15f
                val rH = railThickness * perspFactor * 1.05f
                posts.add(PostGeom(bx, by, by - postH, postW, rH, perspFactor))
            }

            // Cast polygon shadow on muddy dirt along the wing fence base
            val shadowPoly = Path().apply {
                val p0 = posts.first()
                val pLast = posts.last()
                moveTo(p0.bx, p0.by)
                lineTo(pLast.bx, pLast.by)
                lineTo(pLast.bx - sideSign * 0.34f * ppu, pLast.by + 0.14f * ppu)
                lineTo(p0.bx - sideSign * 0.12f * ppu, p0.by + 0.05f * ppu)
                close()
            }
            drawPath(shadowPoly, Color(0x480A0705))

            // Draw connecting tapered rails & diagonal X-braces from back -> front (painter's order!)
            for (i in 0 until posts.size - 1) {
                val a = posts[i]
                val b = posts[i + 1]

                fun drawTaperedRail(heightFrac: Float, col: Color, topHighlight: Color) {
                    val ay = a.topY + (a.by - a.topY) * heightFrac
                    val by = b.topY + (b.by - b.topY) * heightFrac
                    val quad = Path().apply {
                        moveTo(a.bx, ay)
                        lineTo(b.bx, by)
                        lineTo(b.bx, by + b.railH)
                        lineTo(a.bx, ay + a.railH)
                        close()
                    }
                    drawPath(quad, col)
                    drawLine(topHighlight, Offset(a.bx, ay + 1.5f), Offset(b.bx, by + 1.5f), strokeWidth = (2.2f * a.depthScale).coerceAtMost(5f))
                    drawPath(quad, inkColor.copy(alpha = 0.88f), style = Stroke(width = (2.0f * a.depthScale).coerceIn(2f, 4.5f), join = StrokeJoin.Round))
                }

                // Cross-brace plank behind main rails
                val aTop = a.topY + (a.by - a.topY) * 0.22f
                val aBot = a.topY + (a.by - a.topY) * 0.72f
                val bTop = b.topY + (b.by - b.topY) * 0.22f
                val bBot = b.topY + (b.by - b.topY) * 0.72f
                drawLine(
                    color = woodDark,
                    start = Offset(a.bx, aTop),
                    end = Offset(b.bx, bBot),
                    strokeWidth = (a.railH * 0.58f).coerceAtLeast(3f),
                )
                drawLine(
                    color = woodDark.copy(alpha = 0.85f),
                    start = Offset(a.bx, aBot),
                    end = Offset(b.bx, bTop),
                    strokeWidth = (a.railH * 0.52f).coerceAtLeast(2.6f),
                )

                // Lower & upper perspective horizontal split rails
                drawTaperedRail(0.62f, woodDark, woodMid)
                drawTaperedRail(0.18f, woodMid, woodHighlight)
            }

            // Draw posts back-to-front so closer posts overlap farther rails cleanly
            for (p in posts) {
                val strokeW = (2.0f * p.depthScale).coerceIn(2.2f, 4.8f)
                val postLeft = p.bx - p.width * 0.5f
                val postH = p.by - p.topY
                drawRect(inkColor, Offset(postLeft - strokeW * 0.5f, p.topY - strokeW * 0.5f), Size(p.width + strokeW, postH + strokeW))
                drawRect(woodDark, Offset(postLeft, p.topY), Size(p.width, postH))
                // Lit face angled toward upper-left sun
                val litOffset = if (isLeft) p.width * 0.56f else 0f
                drawRect(woodMid, Offset(postLeft + litOffset, p.topY), Size(p.width * 0.44f, postH))
                drawRect(woodHighlight.copy(alpha = 0.55f), Offset(postLeft + p.width * 0.14f, p.topY), Size(p.width * 0.18f, postH))

                // Slanted top post cap for crisp 3D thickness
                val cap = Path().apply {
                    moveTo(postLeft - strokeW * 0.35f, p.topY)
                    lineTo(p.bx, p.topY - p.width * 0.34f)
                    lineTo(postLeft + p.width + strokeW * 0.35f, p.topY)
                    close()
                }
                drawPath(cap, woodHighlight)
                drawPath(cap, inkColor, style = Stroke(width = strokeW * 0.7f, join = StrokeJoin.Round))

                // Iron bolts anchoring both rails
                drawCircle(ironCol, (p.width * 0.14f).coerceAtLeast(2f), Offset(p.bx, p.topY + postH * 0.24f))
                drawCircle(ironCol, (p.width * 0.14f).coerceAtLeast(2f), Offset(p.bx, p.topY + postH * 0.68f))
            }
        }

        drawSideWing(leftCornerX, isLeft = true)
        drawSideWing(rightCornerX, isLeft = false)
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
            bloodCoat = f.bloodCoat,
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
            bloodCoat = 0.25f,
        )
    }

    internal fun DrawScope.drawWeaponGeometry(
        weapon: WeaponType,
        pommel: Offset,
        tip: Offset,
        ppu: Float,
        isHalfSword: Boolean,
        bloodCoat: Float = 0f,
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

        // Heavy crimson gore smears coated along the blade/head edge after flesh strikes
        val coat = bloodCoat.coerceIn(0f, 1f)
        if (coat > 0.04f) {
            val bloodEdgeStart = Offset(
                bladeStart.x + (tip.x - bladeStart.x) * (0.48f - coat * 0.36f),
                bladeStart.y + (tip.y - bladeStart.y) * (0.48f - coat * 0.36f),
            )
            drawLine(
                color = Color(0xFF5A0806).copy(alpha = (0.42f + coat * 0.48f).coerceAtMost(0.9f)),
                start = bloodEdgeStart,
                end = tip,
                strokeWidth = max(2.8f, thick * (0.58f + coat * 0.45f)),
                cap = StrokeCap.Round,
            )
            drawLine(
                color = Color(0xFFBD1A14).copy(alpha = (0.35f + coat * 0.52f).coerceAtMost(0.88f)),
                start = Offset(
                    bloodEdgeStart.x + nx * thick * 0.24f,
                    bloodEdgeStart.y + ny * thick * 0.24f,
                ),
                end = Offset(
                    tip.x - ux * 0.04f * ppu + nx * thick * 0.14f,
                    tip.y - uy * 0.04f * ppu + ny * thick * 0.14f,
                ),
                strokeWidth = max(2.0f, thick * 0.32f),
                cap = StrokeCap.Round,
            )
            val beadCount = (2 + (coat * 4f).toInt()).coerceAtMost(6)
            for (b in 0 until beadCount) {
                val frac = 0.25f + b * (0.68f / beadCount)
                val side = if (b % 2 == 0) 1f else -1f
                val bx = bladeStart.x + (tip.x - bladeStart.x) * frac + nx * thick * 0.38f * side
                val by = bladeStart.y + (tip.y - bladeStart.y) * frac + ny * thick * 0.38f * side
                drawCircle(
                    color = Color(0xFF8C110D).copy(alpha = (0.55f + coat * 0.4f).coerceAtMost(0.92f)),
                    radius = max(2.2f, thick * (0.28f + coat * 0.18f)),
                    center = Offset(bx, by),
                )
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
