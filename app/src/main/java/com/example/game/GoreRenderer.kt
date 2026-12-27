package com.example.game

import android.graphics.Paint
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageBitmapConfig
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * High-performance Bloody Bastards-style gore renderer:
 * - Pre-baked GPU splatter/fence-drip atlas
 * - Persistent offscreen floor & fence blood decal caches (O(1) single-blit per frame regardless of decal count!)
 * - Incremental O(1) stamping when new decals are appended (zero full-layer redraws during normal hits)
 * - Zero-allocation nativeCanvas wound, severed-part, and lens-drop rendering with cached Paints
 */
object GoreRenderer {
    private val inkColor = Color(0xFF141110)
    private val clotDark = Color(0xFF2B0302)
    private val venousDark = Color(0xFF6B0B08)
    private val crimsonMid = Color(0xFF9E140E)
    private val arterialBright = Color(0xFFD92118)
    private val boneIvory = Color(0xFFEBE2CA)
    private val tmpPath = Path()
    private val splatterStroke = Stroke(width = 2.6f, join = StrokeJoin.Round)
    private val crushStroke = Stroke(width = 1.8f)

    // Pre-baked native Paints (zero per-frame Paint allocation or Compose Color conversion churn)
    private val woundFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val woundLinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.SQUARE
    }
    private val dropPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val dropLinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.BUTT
    }

    private const val INK_ARGB = 0xFF141110.toInt()
    private const val CLOT_ARGB = 0xFF2B0302.toInt()
    private const val VENOUS_ARGB = 0xFF6B0B08.toInt()
    private const val CRIMSON_ARGB = 0xFF9E140E.toInt()
    private const val ARTERIAL_ARGB = 0xFFD92118.toInt()
    private const val SPECULAR_ARGB = 0xFFFF8F85.toInt()

    private const val ATLAS_CELL = 96
    private const val ATLAS_COLS = 4
    private const val ATLAS_ROWS = 2
    private var splatterAtlas: ImageBitmap? = null
    private val bakeScope = CanvasDrawScope()

    // Persistent cached world-space blood layers (turns 20-80 decal blits into 1 blit per frame!)
    private const val FLOOR_CACHE_W = 512
    private const val FLOOR_CACHE_H = 96
    private const val FLOOR_MIN_X = -PhysicsEngine.ARENA_HALF_WIDTH - 0.65f
    private const val FLOOR_MAX_X = PhysicsEngine.ARENA_HALF_WIDTH + 0.65f
    private const val FLOOR_SPAN_X = FLOOR_MAX_X - FLOOR_MIN_X
    private const val FLOOR_MIN_Y_OFF = -0.26f
    private const val FLOOR_MAX_Y_OFF = 0.26f
    private const val FLOOR_SPAN_Y_OFF = FLOOR_MAX_Y_OFF - FLOOR_MIN_Y_OFF

    private const val FENCE_CACHE_W = 512
    private const val FENCE_CACHE_H = 80
    private const val FENCE_MIN_Y_OFF = -1.05f
    private const val FENCE_MAX_Y_OFF = 0.16f
    private const val FENCE_SPAN_Y_OFF = FENCE_MAX_Y_OFF - FENCE_MIN_Y_OFF

    private var floorCacheBmp: ImageBitmap? = null
    private var fenceCacheBmp: ImageBitmap? = null
    private var cachedFloorResetGen = -1
    private var cachedFloorCount = 0
    private var cachedFloorHasAny = false
    private var cachedFenceResetGen = -1
    private var cachedFenceCount = 0
    private var cachedFenceHasAny = false

    private val srcCellSize = IntSize(ATLAS_CELL, ATLAS_CELL)
    private val floorSrcSize = IntSize(FLOOR_CACHE_W, FLOOR_CACHE_H)
    private val fenceSrcSize = IntSize(FENCE_CACHE_W, FENCE_CACHE_H)

    private fun ensureAtlas(): ImageBitmap {
        splatterAtlas?.let { return it }
        val w = ATLAS_COLS * ATLAS_CELL
        val h = ATLAS_ROWS * ATLAS_CELL
        val bmp = ImageBitmap(w, h, ImageBitmapConfig.Argb8888)
        val canvas = Canvas(bmp)
        bakeScope.draw(
            density = Density(1f, 1f),
            layoutDirection = LayoutDirection.Ltr,
            canvas = canvas,
            size = Size(w.toFloat(), h.toFloat()),
        ) {
            // Row 0: 4 seeded ink-outlined floor blood pools & splatters
            for (c in 0 until ATLAS_COLS) {
                val cx = c * ATLAS_CELL + ATLAS_CELL * 0.5f
                val cy = ATLAS_CELL * 0.5f
                drawInkSplatterBlob(cx, cy, ATLAS_CELL * 0.34f, ATLAS_CELL * 0.32f, seed = 101 + c * 97, alpha = 1f)
            }
            // Row 1: 4 fence splatters with baked plank drip runs
            for (c in 0 until ATLAS_COLS) {
                val cx = c * ATLAS_CELL + ATLAS_CELL * 0.5f
                val cy = ATLAS_CELL + ATLAS_CELL * 0.34f
                val r = ATLAS_CELL * 0.25f
                val seed = 313 + c * 61
                drawInkSplatterBlob(cx, cy, r, r * 0.88f, seed = seed, alpha = 1f)
                for (k in 0..2) {
                    val hFrac = ((seed + k * 37) % 100) / 100f
                    val dx = (hFrac - 0.5f) * r * 1.4f
                    val len = r * (0.95f + ((seed + k * 19) % 100) / 60f)
                    drawLine(
                        color = inkColor.copy(alpha = 0.72f),
                        start = Offset(cx + dx, cy + r * 0.22f),
                        end = Offset(cx + dx, cy + len),
                        strokeWidth = max(3.2f, r * 0.22f),
                        cap = StrokeCap.Round,
                    )
                    drawLine(
                        color = crimsonMid.copy(alpha = 0.94f),
                        start = Offset(cx + dx, cy + r * 0.18f),
                        end = Offset(cx + dx, cy + len * 0.96f),
                        strokeWidth = max(2f, r * 0.14f),
                        cap = StrokeCap.Round,
                    )
                }
            }
        }
        splatterAtlas = bmp
        return bmp
    }

    private fun ensureFloorCache(): ImageBitmap {
        floorCacheBmp?.let { return it }
        return ImageBitmap(FLOOR_CACHE_W, FLOOR_CACHE_H, ImageBitmapConfig.Argb8888).also {
            floorCacheBmp = it
        }
    }

    private fun ensureFenceCache(): ImageBitmap {
        fenceCacheBmp?.let { return it }
        return ImageBitmap(FENCE_CACHE_W, FENCE_CACHE_H, ImageBitmapConfig.Argb8888).also {
            fenceCacheBmp = it
        }
    }

    fun prewarm() {
        ensureAtlas()
        ensureFloorCache()
        ensureFenceCache()
    }

    private fun DrawScope.stampFloorDecal(atlas: ImageBitmap, d: BloodDecal) {
        if (d.kind == BloodDecalKind.FENCE_SPLAT) return
        val pxPerUnitX = FLOOR_CACHE_W / FLOOR_SPAN_X
        val pxPerUnitY = FLOOR_CACHE_H / FLOOR_SPAN_Y_OFF
        val cx = (d.x - FLOOR_MIN_X) * pxPerUnitX
        val cy = (d.depthZ * 0.36f - FLOOR_MIN_Y_OFF) * pxPerUnitY
        val rx = d.radiusX * pxPerUnitX
        val ry = max(3f, d.radiusY * 0.82f * pxPerUnitY)
        val a = d.alpha.coerceIn(0f, 0.96f)

        when (d.kind) {
            BloodDecalKind.POOL, BloodDecalKind.SPLATTER -> {
                val scaleW = if (d.kind == BloodDecalKind.POOL) 2.55f else 2.15f
                val scaleH = if (d.kind == BloodDecalKind.POOL) 2.75f else 2.25f
                val dstW = (rx * scaleW).roundToInt().coerceAtLeast(8)
                val dstH = (ry * scaleH).roundToInt().coerceAtLeast(4)
                val cell = d.seed and 3
                drawImage(
                    image = atlas,
                    srcOffset = IntOffset(cell * ATLAS_CELL, 0),
                    srcSize = srcCellSize,
                    dstOffset = IntOffset((cx - dstW * 0.5f).roundToInt(), (cy - dstH * 0.5f).roundToInt()),
                    dstSize = IntSize(dstW, dstH),
                    alpha = a,
                )
            }
            BloodDecalKind.STREAK -> {
                val stretch = rx * 1.65f
                val startX = cx - d.dirX * stretch * 0.3f
                val endX = cx + d.dirX * stretch * 0.7f
                drawLine(
                    color = clotDark.copy(alpha = a * 0.88f),
                    start = Offset(startX, cy),
                    end = Offset(endX, cy),
                    strokeWidth = max(2.8f, ry * 0.92f),
                    cap = StrokeCap.Round,
                )
                drawLine(
                    color = crimsonMid.copy(alpha = a * 0.92f),
                    start = Offset(startX, cy),
                    end = Offset(endX, cy),
                    strokeWidth = max(1.8f, ry * 0.62f),
                    cap = StrokeCap.Round,
                )
            }
            BloodDecalKind.SMEAR -> {
                drawOval(
                    color = venousDark.copy(alpha = a * 0.86f),
                    topLeft = Offset(cx - rx, cy - ry * 0.48f),
                    size = Size(rx * 2.0f, ry * 0.96f),
                )
            }
            BloodDecalKind.FENCE_SPLAT -> Unit
        }
    }

    private fun DrawScope.stampFenceDecal(atlas: ImageBitmap, d: BloodDecal) {
        if (d.kind != BloodDecalKind.FENCE_SPLAT) return
        val pxPerUnitX = FENCE_CACHE_W / FLOOR_SPAN_X
        val pxPerUnitY = FENCE_CACHE_H / FENCE_SPAN_Y_OFF
        val cx = (d.x - FLOOR_MIN_X) * pxPerUnitX
        val cy = (-d.fenceY * 0.85f - FENCE_MIN_Y_OFF) * pxPerUnitY
        val r = (d.radiusX * pxPerUnitX * 0.72f).coerceIn(6f, 26f)
        val boxW = (r * 3.8f).roundToInt().coerceAtLeast(14)
        val cell = d.seed and 3
        drawImage(
            image = atlas,
            srcOffset = IntOffset(cell * ATLAS_CELL, ATLAS_CELL),
            srcSize = srcCellSize,
            dstOffset = IntOffset((cx - boxW * 0.5f).roundToInt(), (cy - boxW * 0.34f).roundToInt()),
            dstSize = IntSize(boxW, boxW),
            alpha = d.alpha.coerceIn(0f, 0.94f),
        )
    }

    private fun updateFloorCacheIfNeeded(decals: List<BloodDecal>, resetGen: Int) {
        val count = decals.size
        val needsFullRebuild = resetGen != cachedFloorResetGen || count < cachedFloorCount
        val needsAppend = !needsFullRebuild && count > cachedFloorCount
        if (!needsFullRebuild && !needsAppend) return

        val atlas = ensureAtlas()
        val cache = ensureFloorCache()
        val canvas = Canvas(cache)
        val startIdx = if (needsFullRebuild) 0 else cachedFloorCount
        var hasAny = if (needsFullRebuild) false else cachedFloorHasAny

        bakeScope.draw(
            density = Density(1f, 1f),
            layoutDirection = LayoutDirection.Ltr,
            canvas = canvas,
            size = Size(FLOOR_CACHE_W.toFloat(), FLOOR_CACHE_H.toFloat()),
        ) {
            if (needsFullRebuild) {
                drawRect(
                    color = Color.Transparent,
                    topLeft = Offset.Zero,
                    size = Size(FLOOR_CACHE_W.toFloat(), FLOOR_CACHE_H.toFloat()),
                    blendMode = BlendMode.Clear,
                )
            }
            for (i in startIdx until count) {
                val d = decals[i]
                if (d.kind != BloodDecalKind.FENCE_SPLAT) {
                    stampFloorDecal(atlas, d)
                    hasAny = true
                }
            }
        }
        cachedFloorResetGen = resetGen
        cachedFloorCount = count
        cachedFloorHasAny = hasAny
    }

    private fun updateFenceCacheIfNeeded(decals: List<BloodDecal>, resetGen: Int) {
        val count = decals.size
        val needsFullRebuild = resetGen != cachedFenceResetGen || count < cachedFenceCount
        val needsAppend = !needsFullRebuild && count > cachedFenceCount
        if (!needsFullRebuild && !needsAppend) return

        val atlas = ensureAtlas()
        val cache = ensureFenceCache()
        val canvas = Canvas(cache)
        val startIdx = if (needsFullRebuild) 0 else cachedFenceCount
        var hasAny = if (needsFullRebuild) false else cachedFenceHasAny

        bakeScope.draw(
            density = Density(1f, 1f),
            layoutDirection = LayoutDirection.Ltr,
            canvas = canvas,
            size = Size(FENCE_CACHE_W.toFloat(), FENCE_CACHE_H.toFloat()),
        ) {
            if (needsFullRebuild) {
                drawRect(
                    color = Color.Transparent,
                    topLeft = Offset.Zero,
                    size = Size(FENCE_CACHE_W.toFloat(), FENCE_CACHE_H.toFloat()),
                    blendMode = BlendMode.Clear,
                )
            }
            for (i in startIdx until count) {
                val d = decals[i]
                if (d.kind == BloodDecalKind.FENCE_SPLAT) {
                    stampFenceDecal(atlas, d)
                    hasAny = true
                }
            }
        }
        cachedFenceResetGen = resetGen
        cachedFenceCount = count
        cachedFenceHasAny = hasAny
    }

    fun DrawScope.drawFenceBloodSplatters(
        decals: List<BloodDecal>,
        resetGen: Int,
        backFenceBaseY: Float,
        ppu: Float,
        wx: (Float) -> Float,
    ) {
        updateFenceCacheIfNeeded(decals, resetGen)
        if (!cachedFenceHasAny) return
        val cache = fenceCacheBmp ?: return
        val leftX = wx(FLOOR_MIN_X)
        val rightX = wx(FLOOR_MAX_X)
        val topY = backFenceBaseY + FENCE_MIN_Y_OFF * ppu
        val botY = backFenceBaseY + FENCE_MAX_Y_OFF * ppu
        drawImage(
            image = cache,
            srcOffset = IntOffset.Zero,
            srcSize = fenceSrcSize,
            dstOffset = IntOffset(leftX.roundToInt(), topY.roundToInt()),
            dstSize = IntSize((rightX - leftX).roundToInt().coerceAtLeast(1), (botY - topY).roundToInt().coerceAtLeast(1)),
        )
    }

    fun DrawScope.drawFloorBloodDecals(
        decals: List<BloodDecal>,
        resetGen: Int,
        floorTopY: Float,
        ppu: Float,
        wx: (Float) -> Float,
    ) {
        updateFloorCacheIfNeeded(decals, resetGen)
        if (!cachedFloorHasAny) return
        val cache = floorCacheBmp ?: return
        val leftX = wx(FLOOR_MIN_X)
        val rightX = wx(FLOOR_MAX_X)
        val topY = floorTopY + FLOOR_MIN_Y_OFF * ppu
        val botY = floorTopY + FLOOR_MAX_Y_OFF * ppu
        drawImage(
            image = cache,
            srcOffset = IntOffset.Zero,
            srcSize = floorSrcSize,
            dstOffset = IntOffset(leftX.roundToInt(), topY.roundToInt()),
            dstSize = IntSize((rightX - leftX).roundToInt().coerceAtLeast(1), (botY - topY).roundToInt().coerceAtLeast(1)),
        )
    }

    private fun DrawScope.drawInkSplatterBlob(cx: Float, cy: Float, rx: Float, ry: Float, seed: Int, alpha: Float) {
        val points = 12
        tmpPath.reset()
        for (i in 0 until points) {
            val ang = (i.toFloat() / points) * (Math.PI.toFloat() * 2f)
            val wobble = 0.72f + (((seed * (i + 3) + i * 71) and 0xFF) / 255f) * 0.52f
            val px = cx + cos(ang) * rx * wobble
            val py = cy + sin(ang) * ry * wobble
            if (i == 0) tmpPath.moveTo(px, py) else tmpPath.lineTo(px, py)
        }
        tmpPath.close()
        drawPath(tmpPath, clotDark.copy(alpha = (alpha * 0.95f).coerceAtMost(0.98f)))
        drawPath(tmpPath, inkColor.copy(alpha = (alpha * 0.72f).coerceAtMost(0.85f)), style = splatterStroke)
        drawOval(
            color = crimsonMid.copy(alpha = (alpha * 0.92f).coerceAtMost(0.96f)),
            topLeft = Offset(cx - rx * 0.78f, cy - ry * 0.68f),
            size = Size(rx * 1.56f, ry * 1.36f),
        )
        drawOval(
            color = arterialBright.copy(alpha = (alpha * 0.58f).coerceAtMost(0.72f)),
            topLeft = Offset(cx - rx * 0.45f, cy - ry * 0.36f),
            size = Size(rx * 0.88f, ry * 0.52f),
        )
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
    ) {
        val wounds = f.wounds
        val size = wounds.size
        if (size == 0 || goreQuality == QualityLevel.NONE) return
        val nc = drawContext.canvas.nativeCanvas
        val torsoCx = (pelvis.x + chest.x) * 0.5f
        val torsoCy = (pelvis.y + chest.y) * 0.5f
        val isLow = goreQuality == QualityLevel.LOW
        val isHighPlus = goreQuality >= QualityLevel.HIGH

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

    fun DrawScope.drawScreenBloodDrops(drops: List<ScreenBloodDrop>, w: Float, h: Float, goreQuality: QualityLevel) {
        if (goreQuality < QualityLevel.MEDIUM) return
        val nc = drawContext.canvas.nativeCanvas
        val highDrops = goreQuality >= QualityLevel.HIGH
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
