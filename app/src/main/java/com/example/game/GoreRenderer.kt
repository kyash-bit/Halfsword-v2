package com.example.game

import android.graphics.Paint
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.nativeCanvas
import kotlin.math.max
import kotlin.math.sin

/**
 * Ultra-light gore renderer with ZERO per-hit bitmap mutation or GPU texture re-uploads:
 * - Direct hardware-accelerated nativeCanvas decals (eliminates 10-40ms HWUI upload hitches on blood hits!)
 * - Cached Paints with AA toggled off in low/enhancer mode for minimal GPU fill-rate cost
 * - Zero-allocation wound, severed-part, and lens-drop rendering
 */
object GoreRenderer {
    private val inkColor = Color(0xFF141110)
    private val clotDark = Color(0xFF2B0302)
    private val venousDark = Color(0xFF6B0B08)
    private val crimsonMid = Color(0xFF9E140E)
    private val arterialBright = Color(0xFFD92118)
    private val boneIvory = Color(0xFFEBE2CA)

    // Pre-baked native Paints (zero per-frame Paint allocation or Compose Color conversion churn)
    private val decalFillPaint = Paint().apply {
        isAntiAlias = false
        style = Paint.Style.FILL
    }
    private val decalLinePaint = Paint().apply {
        isAntiAlias = false
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    private val woundFillPaint = Paint().apply {
        isAntiAlias = false
        style = Paint.Style.FILL
    }
    private val woundLinePaint = Paint().apply {
        isAntiAlias = false
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.SQUARE
    }
    private val dropPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val dropLinePaint = Paint().apply {
        isAntiAlias = false
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.BUTT
    }

    private const val INK_ARGB = 0xFF141110.toInt()
    private const val CLOT_ARGB = 0xFF2B0302.toInt()
    private const val VENOUS_ARGB = 0xFF6B0B08.toInt()
    private const val CRIMSON_ARGB = 0xFF9E140E.toInt()
    private const val ARTERIAL_ARGB = 0xFFD92118.toInt()
    private const val SPECULAR_ARGB = 0xFFFF8F85.toInt()

    // No-op kept for startup hook compatibility (zero bitmap RAM / bake cost!)
    fun prewarm() = Unit

    fun DrawScope.drawFenceBloodSplatters(
        decals: List<BloodDecal>,
        resetGen: Int,
        backFenceBaseY: Float,
        ppu: Float,
        wx: (Float) -> Float,
        lightMode: Boolean = false,
    ) {
        if (lightMode) return
        val count = decals.size
        if (count == 0) return
        val nc = drawContext.canvas.nativeCanvas
        decalFillPaint.isAntiAlias = false
        decalLinePaint.isAntiAlias = false

        for (i in 0 until count) {
            val d = decals[i]
            if (d.kind != BloodDecalKind.FENCE_SPLAT) continue
            val cx = wx(d.x)
            val cy = backFenceBaseY - d.fenceY * 0.85f * ppu
            val r = (d.radiusX * ppu * 0.62f).coerceIn(6f, 24f)
            val a255 = (d.alpha.coerceIn(0f, 0.90f) * 255f).toInt()
            if (a255 < 10) continue

            decalFillPaint.color = VENOUS_ARGB
            decalFillPaint.alpha = a255
            nc.drawOval(cx - r * 1.1f, cy - r * 0.85f, cx + r * 1.1f, cy + r * 0.85f, decalFillPaint)

            // Baked-style plank drip run without any offscreen bitmap upload
            val dripOff = (((d.seed and 7) - 3.5f) / 7f) * r
            val dripLen = r * (1.25f + (d.seed % 5) * 0.25f)
            decalLinePaint.color = CRIMSON_ARGB
            decalLinePaint.alpha = (a255 * 0.92f).toInt()
            decalLinePaint.strokeWidth = max(2.2f, r * 0.22f)
            nc.drawLine(cx + dripOff, cy + r * 0.15f, cx + dripOff, cy + dripLen, decalLinePaint)
        }
        decalFillPaint.alpha = 255
        decalLinePaint.alpha = 255
    }

    fun DrawScope.drawFloorBloodDecals(
        decals: List<BloodDecal>,
        resetGen: Int,
        floorTopY: Float,
        ppu: Float,
        wx: (Float) -> Float,
        lightMode: Boolean = false,
    ) {
        val count = decals.size
        if (count == 0) return
        val nc = drawContext.canvas.nativeCanvas
        decalFillPaint.isAntiAlias = false
        decalLinePaint.isAntiAlias = false

        for (i in 0 until count) {
            val d = decals[i]
            if (d.kind == BloodDecalKind.FENCE_SPLAT) continue
            val cx = wx(d.x)
            val cy = floorTopY + d.depthZ * 0.36f * ppu
            val rx = (d.radiusX * ppu).coerceAtLeast(6f)
            val ry = max(3f, d.radiusY * 0.82f * ppu)
            val a255 = (d.alpha.coerceIn(0f, 0.92f) * 255f).toInt()
            if (a255 < 10) continue

            when (d.kind) {
                BloodDecalKind.POOL, BloodDecalKind.SPLATTER -> {
                    val scale = if (d.kind == BloodDecalKind.POOL) 1.05f else 0.88f
                    val ox = rx * scale
                    val oy = ry * scale
                    if (lightMode) {
                        decalFillPaint.color = VENOUS_ARGB
                        decalFillPaint.alpha = a255
                        nc.drawOval(cx - ox, cy - oy, cx + ox, cy + oy, decalFillPaint)
                    } else {
                        decalFillPaint.color = CLOT_ARGB
                        decalFillPaint.alpha = a255
                        nc.drawOval(cx - ox, cy - oy, cx + ox, cy + oy, decalFillPaint)
                        decalFillPaint.color = CRIMSON_ARGB
                        decalFillPaint.alpha = (a255 * 0.90f).toInt()
                        nc.drawOval(cx - ox * 0.76f, cy - oy * 0.68f, cx + ox * 0.76f, cy + oy * 0.68f, decalFillPaint)
                    }
                }
                BloodDecalKind.STREAK -> {
                    val stretch = rx * 1.45f
                    val startX = cx - d.dirX * stretch * 0.3f
                    val endX = cx + d.dirX * stretch * 0.7f
                    decalLinePaint.color = if (lightMode) VENOUS_ARGB else CRIMSON_ARGB
                    decalLinePaint.alpha = (a255 * 0.88f).toInt()
                    decalLinePaint.strokeWidth = max(2.2f, ry * 0.72f)
                    nc.drawLine(startX, cy, endX, cy, decalLinePaint)
                }
                BloodDecalKind.SMEAR -> {
                    decalFillPaint.color = VENOUS_ARGB
                    decalFillPaint.alpha = (a255 * 0.84f).toInt()
                    nc.drawOval(cx - rx, cy - ry * 0.48f, cx + rx, cy + ry * 0.48f, decalFillPaint)
                }
                BloodDecalKind.FENCE_SPLAT -> Unit
            }
        }
        decalFillPaint.alpha = 255
        decalLinePaint.alpha = 255
    }

    fun DrawScope.drawDecapitatedNeckStump(neck: Offset, chest: Offset, facing: Float, ppu: Float, inkW: Float, frameTimeSec: Float) {
        val ang = kotlin.math.atan2(neck.y - chest.y, neck.x - chest.x)
        val pulse = 0.85f + 0.15f * sin(frameTimeSec * 9.5f)
        rotate(degrees = (ang * 180f / Math.PI.toFloat()) + 90f, pivot = neck) {
            val rw = 0.088f * ppu
            val rh = 0.056f * ppu
            drawOval(inkColor, Offset(neck.x - rw - inkW * 0.6f, neck.y - rh - inkW * 0.6f), Size((rw + inkW * 0.6f) * 2f, (rh + inkW * 0.6f) * 2f))
            drawOval(venousDark, Offset(neck.x - rw, neck.y - rh), Size(rw * 2f, rh * 2f))
            drawOval(arterialBright.copy(alpha = pulse), Offset(neck.x - rw * 0.74f, neck.y - rh * 0.65f), Size(rw * 1.48f, rh * 1.3f))
            drawCircle(inkColor, 0.025f * ppu, Offset(neck.x - facing * 0.01f * ppu, neck.y))
            drawCircle(boneIvory, 0.018f * ppu, Offset(neck.x - facing * 0.01f * ppu, neck.y))
        }
    }

    fun DrawScope.drawExposedBatteredHead(head: Offset, facing: Float, ppu: Float, inkW: Float) {
        val r = 0.125f * ppu
        drawCircle(inkColor, r + inkW * 0.75f, head)
        drawCircle(Color(0xFFC29A82), r, head)
        drawCircle(Color(0xFF7D2E35).copy(alpha = 0.62f), r * 0.45f, Offset(head.x + facing * r * 0.25f, head.y - r * 0.35f))
        drawLine(
            color = crimsonMid,
            start = Offset(head.x - r * 0.45f, head.y - r * 0.55f),
            end = Offset(head.x + r * 0.4f, head.y - r * 0.22f),
            strokeWidth = max(2.8f, r * 0.22f),
            cap = StrokeCap.Butt,
        )
        drawCircle(inkColor, max(2f, r * 0.12f), Offset(head.x + facing * r * 0.38f, head.y - r * 0.12f))
        drawOval(
            color = clotDark,
            topLeft = Offset(head.x + facing * r * 0.18f, head.y + r * 0.26f),
            size = Size(r * 0.44f, r * 0.32f),
        )
    }

    fun DrawScope.drawSeveredArmStump(
        shoulder: Offset,
        facing: Float,
        isFrontArm: Boolean,
        ppu: Float,
        inkW: Float,
        frameTimeSec: Float,
        isSpurting: Boolean,
    ) {
        val dir = if (isFrontArm) facing else -facing
        val stumpEnd = Offset(shoulder.x + dir * 0.11f * ppu, shoulder.y + 0.055f * ppu)
        val ang = kotlin.math.atan2(stumpEnd.y - shoulder.y, stumpEnd.x - shoulder.x)
        val pulse = if (isSpurting) 0.78f + 0.22f * sin(frameTimeSec * 14f) else 0.72f
        // Short ragged upper-arm stub
        drawLine(inkColor, shoulder, stumpEnd, strokeWidth = 0.11f * ppu + inkW, cap = StrokeCap.Round)
        drawLine(venousDark, shoulder, stumpEnd, strokeWidth = 0.105f * ppu, cap = StrokeCap.Round)
        rotate(degrees = (ang * 180f / Math.PI.toFloat()) + 90f, pivot = stumpEnd) {
            val rw = 0.068f * ppu
            val rh = 0.048f * ppu
            drawOval(inkColor, Offset(stumpEnd.x - rw - inkW * 0.5f, stumpEnd.y - rh - inkW * 0.5f), Size((rw + inkW * 0.5f) * 2f, (rh + inkW * 0.5f) * 2f))
            drawOval(venousDark, Offset(stumpEnd.x - rw, stumpEnd.y - rh), Size(rw * 2f, rh * 2f))
            drawOval(arterialBright.copy(alpha = pulse), Offset(stumpEnd.x - rw * 0.72f, stumpEnd.y - rh * 0.62f), Size(rw * 1.44f, rh * 1.24f))
            drawCircle(inkColor, 0.022f * ppu, stumpEnd)
            drawCircle(boneIvory, 0.016f * ppu, stumpEnd)
        }
    }

    fun DrawScope.drawSeveredParts(
        parts: List<SeveredPart>,
        ppu: Float,
        wx: (Float) -> Float,
        wy: (Float) -> Float,
    ) {
        val inkW = (0.022f * ppu).coerceIn(2.6f, 5.5f)
        for (i in 0 until parts.size) {
            val sp = parts[i]
            val pos = Offset(wx(sp.x), wy(sp.y))
            val groundY = wy(0.01f)
            val heightFade = (1f - (sp.y / 2.2f)).coerceIn(0.25f, 1f)
            drawOval(
                color = Color(0x66060403).copy(alpha = 0.55f * heightFade),
                topLeft = Offset(pos.x - 0.15f * ppu * heightFade, groundY - 0.03f * ppu),
                size = Size(0.30f * ppu * heightFade, 0.07f * ppu),
            )
            rotate(degrees = -sp.angle * 180f / Math.PI.toFloat(), pivot = pos) {
                when (sp.kind) {
                    SeveredPartKind.ARM_WEAPON, SeveredPartKind.ARM_OFFHAND -> {
                        val halfLen = 0.16f * ppu
                        val sleeveCol = if (sp.isArmoredArm) Color(sp.metalTintHex) else Color(sp.tunicColorHex)
                        val startPt = Offset(pos.x - halfLen, pos.y)
                        val endPt = Offset(pos.x + halfLen, pos.y)
                        val w = 0.088f * ppu
                        // Forearm + gauntlet flying through the air
                        drawLine(inkColor, startPt, endPt, strokeWidth = w + inkW, cap = StrokeCap.Round)
                        drawLine(sleeveCol, startPt, endPt, strokeWidth = w, cap = StrokeCap.Round)
                        // Hand / gauntlet fist
                        drawCircle(inkColor, 0.056f * ppu + inkW * 0.45f, endPt)
                        drawCircle(if (sp.isArmoredArm) Color(sp.metalTintHex) else Color(0xFF422C1D), 0.052f * ppu, endPt)
                        // Bleeding severed elbow stump + bone tip
                        drawOval(inkColor, Offset(startPt.x - 0.048f * ppu, startPt.y - 0.052f * ppu), Size(0.096f * ppu, 0.104f * ppu))
                        drawOval(crimsonMid, Offset(startPt.x - 0.038f * ppu, startPt.y - 0.042f * ppu), Size(0.076f * ppu, 0.084f * ppu))
                        drawCircle(boneIvory, 0.017f * ppu, startPt)
                    }
                    SeveredPartKind.SHIELD -> {
                        with(WeaponRenderer) {
                            drawDetailedShield(
                                pos = pos,
                                weapon = sp.weaponType,
                                tunicColorHex = sp.tunicColorHex,
                                metal = Color(sp.metalTintHex),
                                ppu = ppu,
                            )
                        }
                    }
                    SeveredPartKind.HEAD_WITH_HELM, SeveredPartKind.HELMET_ONLY -> {
                        if (sp.isHeadWithHelm) {
                            val stumpY = pos.y + 0.12f * ppu
                            drawOval(
                                color = inkColor,
                                topLeft = Offset(pos.x - 0.088f * ppu, stumpY - 0.042f * ppu),
                                size = Size(0.176f * ppu, 0.088f * ppu),
                            )
                            drawOval(
                                color = crimsonMid,
                                topLeft = Offset(pos.x - 0.076f * ppu, stumpY - 0.032f * ppu),
                                size = Size(0.152f * ppu, 0.068f * ppu),
                            )
                            drawCircle(boneIvory, 0.022f * ppu, Offset(pos.x, stumpY + 0.005f * ppu))
                            drawLine(arterialBright, Offset(pos.x - 0.04f * ppu, stumpY), Offset(pos.x - 0.055f * ppu, stumpY + 0.09f * ppu), 3f, cap = StrokeCap.Butt)
                            drawLine(venousDark, Offset(pos.x + 0.03f * ppu, stumpY), Offset(pos.x + 0.04f * ppu, stumpY + 0.11f * ppu), 3.4f, cap = StrokeCap.Butt)
                        }
                        with(ArmorRenderer) {
                            drawDetailedHelmet(
                                head = pos,
                                facing = sp.facing,
                                helmet = sp.helmet,
                                overrideMetalHex = sp.metalTintHex,
                                ppu = ppu,
                                inkW = inkW,
                                isFlashing = false,
                                isWounded = sp.isHeadWithHelm,
                                isPlayer = sp.isPlayer,
                                isBoss = sp.isBoss,
                            )
                        }
                    }
                }
            }
        }
    }

    /**
     * Zero-allocation wound rendering using nativeCanvas + precomputed cos/sin (no rotate save/restore, no withIndex iterator).
     */
    fun DrawScope.drawBodyWounds(
        f: Fighter,
        pelvis: Offset,
        chest: Offset,
        neck: Offset,
        head: Offset,
        fElbow: Offset,
        fKnee: Offset,
        ppu: Float,
        frameTimeSec: Float,
        goreQuality: QualityLevel,
        lightMode: Boolean = false,
    ) {
        val wounds = f.wounds
        val size = wounds.size
        if (size == 0 || goreQuality == QualityLevel.NONE) return
        val nc = drawContext.canvas.nativeCanvas
        val torsoCx = (pelvis.x + chest.x) * 0.5f
        val torsoCy = (pelvis.y + chest.y) * 0.5f
        val isLow = lightMode || goreQuality == QualityLevel.LOW
        val isHighPlus = !lightMode && goreQuality >= QualityLevel.ULTRA_HIGH

        for (idx in 0 until size) {
            val w = wounds[idx]
            if (f.isDecapitated && (w.zone == HitZone.HEAD || w.zone == HitZone.NECK)) continue
            val ax: Float
            val ay: Float
            when (w.zone) {
                HitZone.HEAD -> { ax = head.x; ay = head.y }
                HitZone.NECK -> { ax = neck.x; ay = neck.y }
                HitZone.TORSO -> { ax = torsoCx; ay = torsoCy }
                HitZone.ARMS -> { ax = fElbow.x; ay = fElbow.y }
                HitZone.LEGS -> { ax = fKnee.x; ay = fKnee.y }
            }
            val px = ax + w.localX * ppu
            val py = ay + w.localY * ppu
            val r = (w.size * ppu).coerceIn(5f, 20f)
            when (w.kind) {
                WoundKind.SLASH -> {
                    val dx = w.cosAngle * r
                    val dy = w.sinAngle * r
                    if (isLow) {
                        woundLinePaint.color = CRIMSON_ARGB
                        woundLinePaint.strokeWidth = max(2.6f, r * 0.34f)
                        nc.drawLine(px - dx, py - dy, px + dx, py + dy, woundLinePaint)
                    } else {
                        woundLinePaint.color = INK_ARGB
                        woundLinePaint.strokeWidth = max(4.2f, r * 0.52f)
                        nc.drawLine(px - dx * 1.1f, py - dy * 1.1f, px + dx * 1.1f, py + dy * 1.1f, woundLinePaint)
                        woundLinePaint.color = VENOUS_ARGB
                        woundLinePaint.strokeWidth = max(2.8f, r * 0.38f)
                        nc.drawLine(px - dx, py - dy, px + dx, py + dy, woundLinePaint)
                        if (isHighPlus) {
                            woundLinePaint.color = ARTERIAL_ARGB
                            woundLinePaint.strokeWidth = max(1.6f, r * 0.20f)
                            nc.drawLine(px - dx * 0.7f, py - dy * 0.7f, px + dx * 0.7f, py + dy * 0.7f, woundLinePaint)
                        }
                    }
                }
                WoundKind.STAB -> {
                    if (isLow) {
                        woundFillPaint.color = CRIMSON_ARGB
                        nc.drawCircle(px, py, r * 0.42f, woundFillPaint)
                    } else {
                        woundFillPaint.color = INK_ARGB
                        nc.drawCircle(px, py, r * 0.52f, woundFillPaint)
                        woundFillPaint.color = CLOT_ARGB
                        nc.drawCircle(px, py, r * 0.38f, woundFillPaint)
                        if (isHighPlus) {
                            woundFillPaint.color = ARTERIAL_ARGB
                            nc.drawCircle(px, py, r * 0.20f, woundFillPaint)
                        }
                    }
                }
                WoundKind.CRUSH -> {
                    woundFillPaint.color = VENOUS_ARGB
                    woundFillPaint.alpha = 200
                    nc.drawOval(px - r * 0.72f, py - r * 0.56f, px + r * 0.72f, py + r * 0.56f, woundFillPaint)
                    woundFillPaint.alpha = 255
                }
            }
            if (isHighPlus && idx % 2 == 0) {
                val dripLen = r * (1.15f + 0.42f * sin(frameTimeSec * 2.8f + idx * 1.7f))
                woundLinePaint.color = CRIMSON_ARGB
                woundLinePaint.alpha = 215
                woundLinePaint.strokeWidth = max(2f, r * 0.18f)
                nc.drawLine(px, py + r * 0.12f, px, py + dripLen, woundLinePaint)
                woundLinePaint.alpha = 255
            }
        }
    }

    fun DrawScope.drawScreenBloodDrops(
        drops: List<ScreenBloodDrop>,
        w: Float,
        h: Float,
        goreQuality: QualityLevel,
        lightMode: Boolean = false,
    ) {
        if (lightMode || goreQuality < QualityLevel.MEDIUM) return
        val nc = drawContext.canvas.nativeCanvas
        val highDrops = goreQuality >= QualityLevel.ULTRA_HIGH
        for (i in 0 until drops.size) {
            val d = drops[i]
            val cx = d.xFrac * w
            val cy = d.yFrac * h
            val r = d.radius
            val a = d.alpha.coerceIn(0f, 0.90f)
            val a255 = (a * 255f).toInt()
            if (a255 < 8) continue

            dropLinePaint.color = CRIMSON_ARGB
            dropLinePaint.alpha = (a255 * 0.40f).toInt()
            dropLinePaint.strokeWidth = r * 0.42f
            nc.drawLine(cx, max(0f, cy - r * 3.2f), cx, cy, dropLinePaint)

            dropPaint.color = VENOUS_ARGB
            dropPaint.alpha = (a255 * 0.86f).toInt()
            nc.drawCircle(cx, cy, r, dropPaint)

            dropPaint.color = ARTERIAL_ARGB
            dropPaint.alpha = (a255 * 0.68f).toInt()
            nc.drawCircle(cx - r * 0.14f, cy - r * 0.12f, r * 0.62f, dropPaint)

            if (highDrops) {
                dropPaint.color = SPECULAR_ARGB
                dropPaint.alpha = (a255 * 0.46f).toInt()
                nc.drawCircle(cx - r * 0.28f, cy - r * 0.28f, r * 0.22f, dropPaint)
            }
        }
        dropPaint.alpha = 255
        dropLinePaint.alpha = 255
    }
}
