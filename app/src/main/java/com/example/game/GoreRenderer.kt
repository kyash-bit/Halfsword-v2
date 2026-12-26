package com.example.game

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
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
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Bold black-ink Bloody Bastards-style gore renderer:
 * - Pre-baked GPU splatter/fence-drip atlas for zero-tessellation decal blits
 * - Decapitated neck stump with ivory spine tip, battered exposed skull when helm pops off
 * - Rolling severed heads / popped helmets
 * - Persistent per-zone slash gashes, stab punctures & crush bruises
 * - Crimson aerosol mist, arterial jet streaks, spinning bone shards & flesh chunks
 * - Sliding camera-lens blood droplets on brutal hits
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

    private const val ATLAS_CELL = 128
    private const val ATLAS_COLS = 4
    private const val ATLAS_ROWS = 2
    private var splatterAtlas: ImageBitmap? = null
    private val bakeScope = CanvasDrawScope()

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
                        strokeWidth = max(4f, r * 0.22f),
                        cap = StrokeCap.Round,
                    )
                    drawLine(
                        color = crimsonMid.copy(alpha = 0.94f),
                        start = Offset(cx + dx, cy + r * 0.18f),
                        end = Offset(cx + dx, cy + len * 0.96f),
                        strokeWidth = max(2.4f, r * 0.14f),
                        cap = StrokeCap.Round,
                    )
                }
            }
        }
        splatterAtlas = bmp
        return bmp
    }

    fun prewarm() {
        ensureAtlas()
    }

    fun DrawScope.drawFenceBloodSplatters(
        decals: List<BloodDecal>,
        backFenceBaseY: Float,
        ppu: Float,
        wx: (Float) -> Float,
    ) {
        val atlas = ensureAtlas()
        val srcSize = IntSize(ATLAS_CELL, ATLAS_CELL)
        for (i in decals.indices) {
            val d = decals[i]
            if (d.kind != BloodDecalKind.FENCE_SPLAT) continue
            val sx = wx(d.x)
            val sy = backFenceBaseY - d.fenceY * ppu * 0.85f
            val r = (d.radiusX * ppu * 0.72f).coerceIn(8f, 36f)
            val boxW = (r * 3.8f).roundToInt().coerceAtLeast(16)
            val cell = d.seed and 3
            drawImage(
                image = atlas,
                srcOffset = IntOffset(cell * ATLAS_CELL, ATLAS_CELL),
                srcSize = srcSize,
                dstOffset = IntOffset((sx - boxW * 0.5f).roundToInt(), (sy - boxW * 0.34f).roundToInt()),
                dstSize = IntSize(boxW, boxW),
                alpha = d.alpha.coerceIn(0f, 0.94f),
            )
        }
    }

    fun DrawScope.drawFloorBloodDecals(
        decals: List<BloodDecal>,
        floorTopY: Float,
        ppu: Float,
        wx: (Float) -> Float,
    ) {
        val atlas = ensureAtlas()
        val srcSize = IntSize(ATLAS_CELL, ATLAS_CELL)
        for (i in decals.indices) {
            val d = decals[i]
            if (d.kind == BloodDecalKind.FENCE_SPLAT) continue
            val dx = wx(d.x)
            val dy = floorTopY + d.depthZ * ppu * 0.36f
            val rx = d.radiusX * ppu
            val ry = max(4f, d.radiusY * ppu * 0.82f)
            val a = d.alpha.coerceIn(0f, 0.96f)

            when (d.kind) {
                BloodDecalKind.POOL, BloodDecalKind.SPLATTER -> {
                    val scaleW = if (d.kind == BloodDecalKind.POOL) 2.55f else 2.15f
                    val scaleH = if (d.kind == BloodDecalKind.POOL) 2.75f else 2.25f
                    val dstW = (rx * scaleW).roundToInt().coerceAtLeast(10)
                    val dstH = (ry * scaleH).roundToInt().coerceAtLeast(5)
                    val cell = d.seed and 3
                    drawImage(
                        image = atlas,
                        srcOffset = IntOffset(cell * ATLAS_CELL, 0),
                        srcSize = srcSize,
                        dstOffset = IntOffset((dx - dstW * 0.5f).roundToInt(), (dy - dstH * 0.5f).roundToInt()),
                        dstSize = IntSize(dstW, dstH),
                        alpha = a,
                    )
                }
                BloodDecalKind.STREAK -> {
                    val stretch = rx * 1.65f
                    val startX = dx - d.dirX * stretch * 0.3f
                    val endX = dx + d.dirX * stretch * 0.7f
                    drawLine(
                        color = clotDark.copy(alpha = a * 0.88f),
                        start = Offset(startX, dy),
                        end = Offset(endX, dy),
                        strokeWidth = max(4f, ry * 0.92f),
                        cap = StrokeCap.Round,
                    )
                    drawLine(
                        color = crimsonMid.copy(alpha = a * 0.92f),
                        start = Offset(startX, dy),
                        end = Offset(endX, dy),
                        strokeWidth = max(2.4f, ry * 0.62f),
                        cap = StrokeCap.Round,
                    )
                }
                BloodDecalKind.SMEAR -> {
                    drawOval(
                        color = venousDark.copy(alpha = a * 0.86f),
                        topLeft = Offset(dx - rx, dy - ry * 0.48f),
                        size = Size(rx * 2.0f, ry * 0.96f),
                    )
                }
                BloodDecalKind.FENCE_SPLAT -> Unit
            }
        }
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
        // Outer dark coagulated ink border
        drawPath(tmpPath, clotDark.copy(alpha = (alpha * 0.95f).coerceAtMost(0.98f)))
        drawPath(tmpPath, inkColor.copy(alpha = (alpha * 0.72f).coerceAtMost(0.85f)), style = splatterStroke)
        // Rich venous blood body
        drawOval(
            color = crimsonMid.copy(alpha = (alpha * 0.92f).coerceAtMost(0.96f)),
            topLeft = Offset(cx - rx * 0.78f, cy - ry * 0.68f),
            size = Size(rx * 1.56f, ry * 1.36f),
        )
        // Wet glossy arterial highlight shimmer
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
            // Jagged torn meat collar
            drawOval(inkColor, Offset(neck.x - rw - inkW * 0.6f, neck.y - rh - inkW * 0.6f), Size((rw + inkW * 0.6f) * 2f, (rh + inkW * 0.6f) * 2f))
            drawOval(venousDark, Offset(neck.x - rw, neck.y - rh), Size(rw * 2f, rh * 2f))
            drawOval(arterialBright.copy(alpha = pulse), Offset(neck.x - rw * 0.74f, neck.y - rh * 0.65f), Size(rw * 1.48f, rh * 1.3f))
            // Exposed cervical spine ivory tip
            drawCircle(inkColor, 0.025f * ppu, Offset(neck.x - facing * 0.01f * ppu, neck.y))
            drawCircle(boneIvory, 0.018f * ppu, Offset(neck.x - facing * 0.01f * ppu, neck.y))
        }
    }

    fun DrawScope.drawExposedBatteredHead(head: Offset, facing: Float, ppu: Float, inkW: Float) {
        val r = 0.125f * ppu
        drawCircle(inkColor, r + inkW * 0.75f, head)
        drawCircle(Color(0xFFC29A82), r, head)
        // Bruised forehead & bloody scalp gash
        drawCircle(Color(0xFF7D2E35).copy(alpha = 0.62f), r * 0.45f, Offset(head.x + facing * r * 0.25f, head.y - r * 0.35f))
        drawLine(
            color = crimsonMid,
            start = Offset(head.x - r * 0.45f, head.y - r * 0.55f),
            end = Offset(head.x + r * 0.4f, head.y - r * 0.22f),
            strokeWidth = max(2.8f, r * 0.22f),
            cap = StrokeCap.Round,
        )
        // Open screaming mouth & squinted hurt eye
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
        for (sp in parts) {
            val pos = Offset(wx(sp.x), wy(sp.y))
            // Soft shadow underneath rolling head/helmet
            val groundY = wy(0.01f)
            val heightFade = (1f - (sp.y / 2.2f)).coerceIn(0.25f, 1f)
            drawOval(
                color = Color(0x66060403).copy(alpha = 0.55f * heightFade),
                topLeft = Offset(pos.x - 0.15f * ppu * heightFade, groundY - 0.03f * ppu),
                size = Size(0.30f * ppu * heightFade, 0.07f * ppu),
            )
            rotate(degrees = -sp.angle * 180f / Math.PI.toFloat(), pivot = pos) {
                if (sp.isHeadWithHelm) {
                    // Dangling raw bloody neck stump beneath the severed head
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
                    // Dripping torn tendons
                    drawLine(arterialBright, Offset(pos.x - 0.04f * ppu, stumpY), Offset(pos.x - 0.055f * ppu, stumpY + 0.09f * ppu), 3f, cap = StrokeCap.Round)
                    drawLine(venousDark, Offset(pos.x + 0.03f * ppu, stumpY), Offset(pos.x + 0.04f * ppu, stumpY + 0.11f * ppu), 3.4f, cap = StrokeCap.Round)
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
    ) {
        if (f.wounds.isEmpty()) return
        val torsoCenter = Offset((pelvis.x + chest.x) * 0.5f, (pelvis.y + chest.y) * 0.5f)
        for ((idx, w) in f.wounds.withIndex()) {
            if (f.isDecapitated && (w.zone == HitZone.HEAD || w.zone == HitZone.NECK)) continue
            val anchor = when (w.zone) {
                HitZone.HEAD -> head
                HitZone.NECK -> neck
                HitZone.TORSO -> torsoCenter
                HitZone.ARMS -> fElbow
                HitZone.LEGS -> fKnee
            }
            val px = anchor.x + w.localX * ppu
            val py = anchor.y + w.localY * ppu
            val r = (w.size * ppu).coerceIn(5f, 22f)
            when (w.kind) {
                WoundKind.SLASH -> {
                    rotate(degrees = w.angle * 180f / Math.PI.toFloat(), pivot = Offset(px, py)) {
                        drawLine(inkColor, Offset(px - r * 1.1f, py), Offset(px + r * 1.1f, py), max(4.5f, r * 0.56f), cap = StrokeCap.Round)
                        drawLine(venousDark, Offset(px - r, py), Offset(px + r, py), max(3.2f, r * 0.42f), cap = StrokeCap.Round)
                        drawLine(arterialBright, Offset(px - r * 0.7f, py), Offset(px + r * 0.7f, py), max(1.8f, r * 0.22f), cap = StrokeCap.Round)
                    }
                }
                WoundKind.STAB -> {
                    drawCircle(inkColor, r * 0.52f, Offset(px, py))
                    drawCircle(clotDark, r * 0.40f, Offset(px, py))
                    drawCircle(arterialBright, r * 0.22f, Offset(px, py))
                }
                WoundKind.CRUSH -> {
                    drawOval(
                        color = venousDark.copy(alpha = 0.78f),
                        topLeft = Offset(px - r * 0.72f, py - r * 0.56f),
                        size = Size(r * 1.44f, r * 1.12f),
                    )
                    drawOval(
                        color = inkColor.copy(alpha = 0.45f),
                        topLeft = Offset(px - r * 0.72f, py - r * 0.56f),
                        size = Size(r * 1.44f, r * 1.12f),
                        style = crushStroke,
                    )
                }
            }
            // Animated blood trickle running downward from severe wounds
            if (idx % 2 == 0) {
                val dripLen = r * (1.2f + 0.45f * sin(frameTimeSec * 2.8f + idx * 1.7f))
                drawLine(
                    color = crimsonMid.copy(alpha = 0.85f),
                    start = Offset(px, py + r * 0.12f),
                    end = Offset(px, py + dripLen),
                    strokeWidth = max(2f, r * 0.20f),
                    cap = StrokeCap.Round,
                )
            }
        }
    }

    fun DrawScope.drawGoreParticle(p: Particle, px: Float, py: Float, ppu: Float, alpha: Float) {
        when (p.kind) {
            ParticleKind.BLOOD -> {
                val tailX = px - p.vx * 0.028f * ppu
                val tailY = py + p.vy * 0.028f * ppu
                val dropRad = max(2.6f, p.size * ppu)
                drawLine(
                    color = inkColor.copy(alpha = alpha * 0.55f),
                    start = Offset(tailX, tailY),
                    end = Offset(px, py),
                    strokeWidth = dropRad * 1.75f,
                    cap = StrokeCap.Round,
                )
                drawLine(
                    color = Color(p.colorHex).copy(alpha = alpha * 0.92f),
                    start = Offset(tailX, tailY),
                    end = Offset(px, py),
                    strokeWidth = dropRad * 1.38f,
                    cap = StrokeCap.Round,
                )
            }
            ParticleKind.ARTERIAL_DROP -> {
                val tailX = px - p.vx * 0.036f * ppu
                val tailY = py + p.vy * 0.036f * ppu
                val dropRad = max(3.0f, p.size * ppu * 1.15f)
                drawLine(
                    color = clotDark.copy(alpha = alpha * 0.72f),
                    start = Offset(tailX, tailY),
                    end = Offset(px, py),
                    strokeWidth = dropRad * 1.85f,
                    cap = StrokeCap.Round,
                )
                drawLine(
                    color = arterialBright.copy(alpha = alpha * 0.96f),
                    start = Offset(tailX, tailY),
                    end = Offset(px, py),
                    strokeWidth = dropRad * 1.25f,
                    cap = StrokeCap.Round,
                )
            }
            ParticleKind.BLOOD_MIST -> {
                val expand = 1.0f + (1f - alpha) * 1.85f
                drawCircle(
                    color = Color(p.colorHex).copy(alpha = alpha * 0.30f),
                    radius = p.size * ppu * expand,
                    center = Offset(px, py),
                )
            }
            ParticleKind.FLESH_CHUNK -> {
                val cw = max(6.0f, p.size * ppu * 1.95f)
                val ch = max(4.5f, p.size * ppu * 1.35f)
                drawOval(
                    color = inkColor.copy(alpha = alpha * 0.94f),
                    topLeft = Offset(px - cw * 0.5f - 1.8f, py - ch * 0.5f - 1.8f),
                    size = Size(cw + 3.6f, ch + 3.6f),
                )
                drawOval(
                    color = Color(p.colorHex).copy(alpha = alpha),
                    topLeft = Offset(px - cw * 0.5f, py - ch * 0.5f),
                    size = Size(cw, ch),
                )
            }
            ParticleKind.BONE_SHARD -> {
                val halfLen = max(4.0f, p.size * ppu * 1.25f)
                val thick = max(2.8f, p.size * ppu * 0.76f)
                val ang = p.vx * 0.78f + p.life * 7.3f
                val dx = cos(ang) * halfLen
                val dy = sin(ang) * halfLen
                drawLine(
                    color = inkColor.copy(alpha = alpha * 0.92f),
                    start = Offset(px - dx, py - dy),
                    end = Offset(px + dx, py + dy),
                    strokeWidth = thick + 2.6f,
                    cap = StrokeCap.Round,
                )
                drawLine(
                    color = Color(p.colorHex).copy(alpha = alpha),
                    start = Offset(px - dx, py - dy),
                    end = Offset(px + dx, py + dy),
                    strokeWidth = thick,
                    cap = StrokeCap.Round,
                )
            }
            else -> Unit
        }
    }

    fun DrawScope.drawScreenBloodDrops(drops: List<ScreenBloodDrop>, w: Float, h: Float) {
        for (d in drops) {
            val cx = d.xFrac * w
            val cy = d.yFrac * h
            val r = d.radius
            val a = d.alpha.coerceIn(0f, 0.92f)
            // Trailing vertical drip above sliding camera-lens droplet
            drawLine(
                color = crimsonMid.copy(alpha = a * 0.42f),
                start = Offset(cx, max(0f, cy - r * 3.8f)),
                end = Offset(cx, cy),
                strokeWidth = r * 0.46f,
                cap = StrokeCap.Round,
            )
            // Inked crimson droplet
            drawCircle(inkColor.copy(alpha = a * 0.62f), r + 2.2f, Offset(cx, cy))
            drawCircle(venousDark.copy(alpha = a * 0.88f), r, Offset(cx, cy))
            drawCircle(arterialBright.copy(alpha = a * 0.72f), r * 0.64f, Offset(cx - r * 0.14f, cy - r * 0.12f))
            drawCircle(Color(0xFFFF8F85).copy(alpha = a * 0.48f), r * 0.22f, Offset(cx - r * 0.28f, cy - r * 0.28f))
        }
    }
}
