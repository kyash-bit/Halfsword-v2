package com.example.game

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

/**
 * High-detail medieval historical armor renderer in bold black-ink Bloody Bastards + Half Sword style.
 * Zero per-frame Path/List allocations via reusable scratch Paths and FloatArrays.
 * Renders all 18 Helmets, 14 Chestplates, 12 Leggings, and 12 Footings with anatomical contours,
 * articulated overlapping lames, beveled steel ridges, chainmail weave, rivets, straps, and plumes.
 */
internal object ArmorRenderer {
    private val inkColor = Color(0xFF141110)
    private val skinBase = Color(0xFFCDA586)
    private val skinShadow = Color(0xFF966E54)
    private val mailBase = Color(0xFF4B5059)
    private val mailHi = Color(0xFF8C94A2)
    private val leatherDark = Color(0xFF342115)
    private val leatherMid = Color(0xFF4F3423)

    // Reusable zero-allocation scratch Paths (DrawScope executes on UI thread)
    private val tmpPath = Path()
    private val tmpPath2 = Path()

    private val stroke15 = Stroke(width = 1.5f, join = StrokeJoin.Round, cap = StrokeCap.Round)
    private val stroke20 = Stroke(width = 2.0f, join = StrokeJoin.Round, cap = StrokeCap.Round)
    private val strokeMail = Stroke(width = 1.35f)
    private val strokeCache = HashMap<Int, Stroke>(24)
    internal var activeDetailLevel: QualityLevel = QualityLevel.HIGH

    private fun cachedStroke(width: Float, join: StrokeJoin = StrokeJoin.Round, cap: StrokeCap = StrokeCap.Round): Stroke {
        val q = (width * 4f).toInt().coerceIn(2, 200)
        val key = (q shl 2) or (if (join == StrokeJoin.Round) 1 else 0) or (if (cap == StrokeCap.Round) 2 else 0)
        return strokeCache[key] ?: Stroke(width = q * 0.25f, join = join, cap = cap).also { strokeCache[key] = it }
    }

    private val fluteOffsets = floatArrayOf(-0.30f, -0.15f, 0f, 0.15f, 0.30f)
    private val brigRows = floatArrayOf(-0.30f, -0.13f, 0.04f, 0.21f)
    private val gambCols = floatArrayOf(-0.28f, -0.09f, 0.09f, 0.28f)
    private val gambRows = floatArrayOf(-0.24f, -0.02f, 0.20f)
    private val jerkinRivets = floatArrayOf(-0.28f, -0.05f, 0.16f)
    private val brigCols = floatArrayOf(-0.28f, 0f, 0.28f)
    private val plateCols = floatArrayOf(-0.31f, -0.10f, 0.10f, 0.31f)
    private val tassetSides = floatArrayOf(-0.27f, 0.27f)
    private val splintOffsets = floatArrayOf(-0.24f, 0.02f, 0.26f)
    private val leatherGreaveStraps = floatArrayOf(-0.22f, 0.04f, 0.28f)
    private val wrappedBootFolds = floatArrayOf(0.05f, 0.30f, 0.55f)
    private val paddedCapQuilts = floatArrayOf(-0.42f, -0.06f, 0.30f)
    private val spangenRivets = floatArrayOf(-0.68f, 0f, 0.68f)
    private val sabatonLames = floatArrayOf(0.14f, 0.32f, 0.50f, 0.68f, 0.84f)
    private val greatHelmBreath = floatArrayOf(0.06f, 0.28f, 0.50f, 0.72f)
    private val sugarloafBreath = floatArrayOf(0.24f, 0.52f, 0.78f)
    private val execMaskRivets = floatArrayOf(-0.68f, 0.24f, 0.58f)
    private val houndBreathX = floatArrayOf(0.86f, 1.06f, 1.26f)
    private val maxFlutes = floatArrayOf(-0.52f, -0.22f, 0.08f, 0.36f)
    private val bellowsSlits = floatArrayOf(0.12f, 0.28f, 0.44f, 0.60f)

    private fun shade(color: Color, factor: Float): Color = Color(
        red = (color.red * factor).coerceIn(0f, 1f),
        green = (color.green * factor).coerceIn(0f, 1f),
        blue = (color.blue * factor).coerceIn(0f, 1f),
        alpha = color.alpha,
    )

    private fun blend(a: Color, b: Color, t: Float): Color {
        val k = t.coerceIn(0f, 1f)
        return Color(
            red = a.red + (b.red - a.red) * k,
            green = a.green + (b.green - a.green) * k,
            blue = a.blue + (b.blue - a.blue) * k,
            alpha = a.alpha + (b.alpha - a.alpha) * k,
        )
    }

    private fun DrawScope.drawRivet(center: Offset, radius: Float, rivetCol: Color) {
        if (activeDetailLevel <= QualityLevel.LOW) return
        val r = radius.coerceAtLeast(1.6f)
        drawCircle(inkColor, r * 1.35f, center)
        drawCircle(rivetCol, r, center)
        drawCircle(Color.White.copy(alpha = 0.55f), (r * 0.36f).coerceAtLeast(0.9f), Offset(center.x - r * 0.22f, center.y - r * 0.22f))
    }

    private fun DrawScope.drawStrap(a: Offset, b: Offset, width: Float, bucklePosFrac: Float, buckleCol: Color, inkW: Float) {
        if (activeDetailLevel != QualityLevel.NONE) {
            drawLine(inkColor, a, b, strokeWidth = width + inkW * 0.75f, cap = StrokeCap.Butt)
        }
        drawLine(leatherDark, a, b, strokeWidth = width, cap = StrokeCap.Butt)
        if (activeDetailLevel <= QualityLevel.LOW) return
        drawLine(leatherMid, Offset(a.x, a.y - width * 0.16f), Offset(b.x, b.y - width * 0.16f), strokeWidth = width * 0.32f, cap = StrokeCap.Butt)
        val bx = a.x + (b.x - a.x) * bucklePosFrac
        val by = a.y + (b.y - a.y) * bucklePosFrac
        val bw = (width * 1.35f).coerceAtLeast(4f)
        drawRect(inkColor, Offset(bx - bw * 0.55f, by - bw * 0.55f), Size(bw * 1.1f, bw * 1.1f))
        drawRect(buckleCol, Offset(bx - bw * 0.42f, by - bw * 0.42f), Size(bw * 0.84f, bw * 0.84f), style = stroke15)
    }

    private fun DrawScope.drawMailGrid(
        cx: Float,
        cy: Float,
        halfW: Float,
        halfH: Float,
        ringR: Float,
        cols: Int,
        rows: Int,
        inkAlpha: Float = 0.52f,
    ) {
        if (activeDetailLevel <= QualityLevel.LOW) return
        val effCols = cols
        val effRows = rows
        val stepX = (halfW * 2f) / effCols
        val stepY = (halfH * 2f) / effRows
        val r = ringR.coerceAtLeast(2.0f)
        for (ry in 0 until effRows) {
            val y = cy - halfH + (ry + 0.5f) * stepY
            val stagger = if (ry % 2 == 1) stepX * 0.45f else 0f
            for (rx in 0 until effCols) {
                val x = cx - halfW + (rx + 0.35f) * stepX + stagger
                if (x > cx + halfW - r * 0.4f) continue
                val center = Offset(x, y)
                drawCircle(inkColor.copy(alpha = inkAlpha), r, center, style = strokeMail)
                drawCircle(mailHi.copy(alpha = 0.68f), (r * 0.36f).coerceAtLeast(1.0f), Offset(x - r * 0.18f, y - r * 0.18f))
            }
        }
    }

    /**
     * Anatomically contoured limb segment (wider at proximal end, muscle/plate curve, narrower at distal joint).
     */
    private fun DrawScope.drawTaperedLimbSegment(
        a: Offset,
        b: Offset,
        wA: Float,
        wB: Float,
        facing: Float,
        baseCol: Color,
        shadowCol: Color,
        hiCol: Color,
        inkW: Float,
        calfBulge: Float = 0f,
    ) {
        if (activeDetailLevel == QualityLevel.NONE) {
            drawLine(baseCol, a, b, strokeWidth = (wA + wB) * 0.5f, cap = StrokeCap.Round)
            return
        }
        val dx = b.x - a.x
        val dy = b.y - a.y
        val len = max(1f, (b - a).getDistance())
        val ux = dx / len
        val uy = dy / len
        val nx = -uy
        val ny = ux

        val frontSign = if ((nx * facing) >= 0f) 1f else -1f
        val backSign = -frontSign
        val midX = (a.x + b.x) * 0.5f
        val midY = (a.y + b.y) * 0.5f
        val bulgeOffset = calfBulge * (wA + wB) * 0.5f

        tmpPath.reset()
        tmpPath.moveTo(a.x + nx * frontSign * wA * 0.52f, a.y + ny * frontSign * wA * 0.52f)
        tmpPath.quadraticTo(
            midX + nx * frontSign * ((wA + wB) * 0.27f),
            midY + ny * frontSign * ((wA + wB) * 0.27f),
            b.x + nx * frontSign * wB * 0.48f,
            b.y + ny * frontSign * wB * 0.48f,
        )
        tmpPath.lineTo(b.x + nx * backSign * wB * 0.48f, b.y + ny * backSign * wB * 0.48f)
        tmpPath.quadraticTo(
            midX + nx * backSign * ((wA + wB) * 0.27f + bulgeOffset),
            midY + ny * backSign * ((wA + wB) * 0.27f + bulgeOffset),
            a.x + nx * backSign * wA * 0.52f,
            a.y + ny * backSign * wA * 0.52f,
        )
        tmpPath.close()

        drawPath(tmpPath, baseCol)

        if (activeDetailLevel >= QualityLevel.MEDIUM) {
            // Back-side shadow half for realistic cylindrical depth
            tmpPath2.reset()
            tmpPath2.moveTo(a.x + nx * backSign * wA * 0.08f, a.y + ny * backSign * wA * 0.08f)
            tmpPath2.lineTo(b.x + nx * backSign * wB * 0.08f, b.y + ny * backSign * wB * 0.08f)
            tmpPath2.lineTo(b.x + nx * backSign * wB * 0.48f, b.y + ny * backSign * wB * 0.48f)
            tmpPath2.quadraticTo(
                midX + nx * backSign * ((wA + wB) * 0.27f + bulgeOffset),
                midY + ny * backSign * ((wA + wB) * 0.27f + bulgeOffset),
                a.x + nx * backSign * wA * 0.52f,
                a.y + ny * backSign * wA * 0.52f,
            )
            tmpPath2.close()
            drawPath(tmpPath2, shadowCol.copy(alpha = 0.55f))

            // Crisp specular ridge on front contour
            drawLine(
                color = hiCol.copy(alpha = 0.72f),
                start = Offset(a.x + ux * len * 0.12f + nx * frontSign * wA * 0.18f, a.y + uy * len * 0.12f + ny * frontSign * wA * 0.18f),
                end = Offset(b.x - ux * len * 0.12f + nx * frontSign * wB * 0.18f, b.y - uy * len * 0.12f + ny * frontSign * wB * 0.18f),
                strokeWidth = ((wA + wB) * 0.11f).coerceAtLeast(2.0f),
                cap = StrokeCap.Round,
            )
        }

        drawPath(tmpPath, inkColor, style = cachedStroke(inkW))
    }

    fun DrawScope.drawDetailedCape(
        capePoints: Array<Vec2>,
        facing: Float,
        chestplate: ChestplatePiece,
        overrideTunicHex: Long?,
        wx: (Float) -> Float,
        wy: (Float) -> Float,
        ppu: Float,
        inkW: Float,
    ) {
        if (!chestplate.hasCape || activeDetailLevel == QualityLevel.NONE) return
        val base = overrideTunicHex?.let { shade(Color(it), 0.72f) } ?: Color(chestplate.capeColorHex)
        val trim = Color(chestplate.accentHex)
        val dark = shade(base, 0.56f)
        val midHi = shade(base, 1.18f)

        val p0x = wx(capePoints[0].x); val p0y = wy(capePoints[0].y)
        val p1x = wx(capePoints[1].x); val p1y = wy(capePoints[1].y)
        val p2x = wx(capePoints[2].x); val p2y = wy(capePoints[2].y)
        val p3x = wx(capePoints[3].x); val p3y = wy(capePoints[3].y)

        tmpPath.reset()
        tmpPath.moveTo(p0x, p0y)
        tmpPath.lineTo(p1x, p1y)
        tmpPath.lineTo(p2x, p2y)
        tmpPath.lineTo(p3x - facing * 0.21f * ppu, p3y + 0.03f * ppu)
        tmpPath.lineTo(p3x - facing * 0.11f * ppu, p3y - 0.045f * ppu)
        tmpPath.lineTo(p3x - facing * 0.02f * ppu, p3y + 0.025f * ppu)
        tmpPath.lineTo(p2x - facing * 0.13f * ppu, p2y - 0.06f * ppu)
        tmpPath.close()

        drawPath(tmpPath, base.copy(alpha = 0.98f))
        if (activeDetailLevel >= QualityLevel.MEDIUM) {
            // Pleated fabric drapery folds
            drawLine(dark, Offset(p1x - facing * 0.02f * ppu, p1y), Offset(p3x - facing * 0.12f * ppu, p3y - 0.02f * ppu), strokeWidth = (0.046f * ppu).coerceAtLeast(3f), cap = StrokeCap.Round)
            drawLine(midHi.copy(alpha = 0.6f), Offset(p1x - facing * 0.05f * ppu, p1y + 0.02f * ppu), Offset(p3x - facing * 0.16f * ppu, p3y), strokeWidth = (0.022f * ppu).coerceAtLeast(1.8f), cap = StrokeCap.Round)
            if (chestplate.torsoArmor >= 0.72f) {
                drawLine(trim, Offset(p2x, p2y), Offset(p3x - facing * 0.20f * ppu, p3y + 0.02f * ppu), strokeWidth = (0.020f * ppu).coerceAtLeast(2f))
            }
        }
        drawPath(tmpPath, inkColor, style = cachedStroke(inkW))
    }

    fun DrawScope.drawDetailedNeckGorget(
        chest: Offset,
        neck: Offset,
        facing: Float,
        helmet: HelmetPiece,
        chestplate: ChestplatePiece,
        overrideMetalHex: Long?,
        ppu: Float,
        inkW: Float,
    ) {
        val neckProt = (helmet.neckArmor + chestplate.neckBonus).coerceIn(0f, 0.92f)
        val metal = overrideMetalHex?.let { Color(it) } ?: Color(chestplate.metalTintHex)
        if (activeDetailLevel <= QualityLevel.LOW) {
            val col = when {
                neckProt < 0.22f -> skinBase
                neckProt < 0.46f -> mailBase
                else -> metal
            }
            val w = (if (neckProt >= 0.45f) 0.17f else 0.12f) * ppu
            if (activeDetailLevel == QualityLevel.LOW) {
                drawLine(inkColor, chest, neck, strokeWidth = w + inkW, cap = StrokeCap.Butt)
            }
            drawLine(col, chest, neck, strokeWidth = w, cap = StrokeCap.Butt)
            return
        }
        val metalHi = shade(metal, 1.26f)
        val metalDk = shade(metal, 0.56f)
        val accent = Color(chestplate.accentHex)

        val ang = (atan2(neck.y - chest.y, neck.x - chest.x) * 180.0 / PI).toFloat() + 90f
        val neckLen = (neck - chest).getDistance().coerceAtLeast(0.06f * ppu)
        val mid = Offset((chest.x + neck.x) * 0.5f, (chest.y + neck.y) * 0.5f)

        rotate(degrees = ang, pivot = mid) {
            val w = (if (neckProt >= 0.45f) 0.175f else 0.125f) * ppu
            if (neckProt < 0.22f) {
                // Bare anatomical neck with shadow crease
                drawRect(inkColor, Offset(mid.x - w * 0.5f - inkW * 0.6f, mid.y - neckLen * 0.65f), Size(w + inkW * 1.2f, neckLen * 1.3f))
                drawRect(skinBase, Offset(mid.x - w * 0.5f, mid.y - neckLen * 0.65f), Size(w, neckLen * 1.3f))
                drawRect(skinShadow.copy(alpha = 0.5f), Offset(mid.x - w * 0.5f, mid.y - neckLen * 0.65f), Size(w * 0.35f, neckLen * 1.3f))
            } else if (neckProt < 0.46f) {
                // Riveted chainmail standard / collar
                drawRect(inkColor, Offset(mid.x - w * 0.54f - inkW * 0.6f, mid.y - neckLen * 0.62f), Size(w * 1.08f + inkW * 1.2f, neckLen * 1.28f))
                drawRect(mailBase, Offset(mid.x - w * 0.54f, mid.y - neckLen * 0.62f), Size(w * 1.08f, neckLen * 1.28f))
                drawMailGrid(mid.x, mid.y, w * 0.46f, neckLen * 0.55f, 0.015f * ppu, cols = 4, rows = 3)
            } else {
                // Sculpted overlapping steel gorget collar + shoulder lames
                tmpPath.reset()
                tmpPath.moveTo(mid.x - w * 0.60f, mid.y - neckLen * 0.56f)
                tmpPath.lineTo(mid.x + w * 0.60f, mid.y - neckLen * 0.56f)
                tmpPath.lineTo(mid.x + w * 0.94f, mid.y + neckLen * 0.58f)
                tmpPath.quadraticTo(mid.x, mid.y + neckLen * 0.86f, mid.x - w * 0.94f, mid.y + neckLen * 0.58f)
                tmpPath.close()
                drawPath(tmpPath, metal)
                // Shadow side + bright central gorget keel
                drawLine(metalDk, Offset(mid.x - w * 0.36f, mid.y - neckLen * 0.5f), Offset(mid.x - w * 0.52f, mid.y + neckLen * 0.5f), strokeWidth = w * 0.36f)
                drawLine(metalHi, Offset(mid.x + facing * w * 0.14f, mid.y - neckLen * 0.45f), Offset(mid.x + facing * w * 0.10f, mid.y + neckLen * 0.60f), strokeWidth = (0.022f * ppu).coerceAtLeast(1.8f))
                // Articulated neck lames + roped upper collar rim
                drawLine(inkColor.copy(alpha = 0.72f), Offset(mid.x - w * 0.68f, mid.y), Offset(mid.x + w * 0.68f, mid.y), strokeWidth = (0.014f * ppu).coerceAtLeast(1.4f))
                drawLine(accent, Offset(mid.x - w * 0.58f, mid.y - neckLen * 0.54f), Offset(mid.x + w * 0.58f, mid.y - neckLen * 0.54f), strokeWidth = (0.020f * ppu).coerceAtLeast(1.8f))
                drawPath(tmpPath, inkColor, style = cachedStroke(inkW * 0.85f))
                drawRivet(Offset(mid.x + facing * w * 0.45f, mid.y + neckLen * 0.30f), 0.014f * ppu, accent)
            }
        }
    }

    fun DrawScope.drawDetailedLeg(
        hip: Offset,
        knee: Offset,
        foot: Offset,
        facing: Float,
        leggings: LeggingsPiece,
        footings: FootingsPiece,
        isBackLeg: Boolean,
        ppu: Float,
        inkW: Float,
    ) {
        val dim = if (isBackLeg) 0.72f else 1.0f
        val metal = shade(Color(leggings.metalTintHex), dim)
        val metalHi = shade(metal, 1.28f)
        val metalDk = shade(metal, 0.54f)
        val cloth = shade(Color(leggings.clothTintHex), dim)
        val clothDk = shade(cloth, 0.62f)
        val clothHi = shade(cloth, 1.18f)
        val accent = shade(Color(leggings.accentHex), dim)
        val leather = shade(leatherMid, dim)

        val thighWTop = (if (leggings.legsArmor >= 0.55f) 0.192f else 0.172f) * ppu
        val thighWKnee = (if (leggings.legsArmor >= 0.55f) 0.145f else 0.132f) * ppu
        val shinWKnee = (if (leggings.legsArmor >= 0.65f) 0.146f else 0.134f) * ppu
        val shinWAnkle = (if (leggings.legsArmor >= 0.65f) 0.098f else 0.092f) * ppu

        val isPlateThigh = leggings.legsArmor >= 0.50f
        drawTaperedLimbSegment(
            a = hip,
            b = knee,
            wA = thighWTop,
            wB = thighWKnee,
            facing = facing,
            baseCol = if (isPlateThigh) metal else cloth,
            shadowCol = if (isPlateThigh) metalDk else clothDk,
            hiCol = if (isPlateThigh) metalHi else clothHi,
            inkW = inkW,
        )

        if (activeDetailLevel >= QualityLevel.MEDIUM) {
            val tMid = Offset((hip.x + knee.x) * 0.5f, (hip.y + knee.y) * 0.5f)
            val tAng = (atan2(knee.y - hip.y, knee.x - hip.x) * 180.0 / PI).toFloat() - 90f
            val tLen = (knee - hip).getDistance()
            val thighAvgW = (thighWTop + thighWKnee) * 0.5f
            rotate(tAng, pivot = tMid) {
                when (leggings.visual) {
                    LegVisual.PADDED_CHAUSSES -> {
                        for (yOff in brigRows) {
                            drawLine(inkColor.copy(alpha = 0.42f), Offset(tMid.x - thighAvgW * 0.44f, tMid.y + tLen * yOff), Offset(tMid.x + thighAvgW * 0.44f, tMid.y + tLen * yOff), strokeWidth = 1.8f)
                        }
                        drawLine(inkColor.copy(alpha = 0.42f), Offset(tMid.x, tMid.y - tLen * 0.42f), Offset(tMid.x, tMid.y + tLen * 0.42f), strokeWidth = 1.8f)
                    }
                    LegVisual.CHAIN_CHAUSSES -> {
                        drawMailGrid(tMid.x, tMid.y, thighAvgW * 0.42f, tLen * 0.36f, 0.016f * ppu, cols = 3, rows = 4)
                        drawStrap(Offset(tMid.x - thighAvgW * 0.46f, tMid.y - tLen * 0.14f), Offset(tMid.x + thighAvgW * 0.46f, tMid.y - tLen * 0.14f), 0.024f * ppu, 0.72f, accent, inkW * 0.5f)
                    }
                    LegVisual.SPLINTED_CUISSES -> {
                        for (xOff in splintOffsets) {
                            drawLine(inkColor, Offset(tMid.x + thighAvgW * xOff, tMid.y - tLen * 0.40f), Offset(tMid.x + thighAvgW * xOff, tMid.y + tLen * 0.40f), strokeWidth = 0.028f * ppu)
                            drawLine(metalHi, Offset(tMid.x + thighAvgW * xOff, tMid.y - tLen * 0.40f), Offset(tMid.x + thighAvgW * xOff, tMid.y + tLen * 0.40f), strokeWidth = 0.018f * ppu)
                        }
                        drawStrap(Offset(tMid.x - thighAvgW * 0.48f, tMid.y), Offset(tMid.x + thighAvgW * 0.48f, tMid.y), 0.026f * ppu, 0.72f, accent, inkW * 0.5f)
                    }
                    LegVisual.BRIGANDINE_LEGS -> {
                        for (yOff in brigRows) {
                            drawLine(inkColor.copy(alpha = 0.48f), Offset(tMid.x - thighAvgW * 0.44f, tMid.y + tLen * yOff), Offset(tMid.x + thighAvgW * 0.44f, tMid.y + tLen * yOff), strokeWidth = 1.6f)
                            drawRivet(Offset(tMid.x - thighAvgW * 0.22f, tMid.y + tLen * yOff), 0.011f * ppu, accent)
                            drawRivet(Offset(tMid.x + thighAvgW * 0.22f, tMid.y + tLen * yOff), 0.011f * ppu, accent)
                        }
                    }
                    LegVisual.FLUTED_LEG_PLATE, LegVisual.ROYAL_GILDED_LEGS -> {
                        // Rolled top cuisse lame + radiating flutes
                        drawLine(accent, Offset(tMid.x - thighWTop * 0.46f, tMid.y - tLen * 0.40f), Offset(tMid.x + thighWTop * 0.46f, tMid.y - tLen * 0.40f), strokeWidth = 0.026f * ppu)
                        for (xOff in fluteOffsets) {
                            val isHi = (xOff == 0f || xOff == 0.30f)
                            drawLine(if (isHi) metalHi else metalDk, Offset(tMid.x + thighWTop * xOff, tMid.y - tLen * 0.34f), Offset(tMid.x + thighWKnee * xOff * 0.85f, tMid.y + tLen * 0.40f), strokeWidth = (0.016f * ppu).coerceAtLeast(1.5f))
                        }
                        if (leggings.visual == LegVisual.ROYAL_GILDED_LEGS) {
                            drawLine(accent, Offset(tMid.x - thighWKnee * 0.45f, tMid.y + tLen * 0.32f), Offset(tMid.x + thighWKnee * 0.45f, tMid.y + tLen * 0.32f), strokeWidth = 0.022f * ppu)
                        }
                        drawStrap(Offset(tMid.x - thighAvgW * 0.48f, tMid.y + tLen * 0.08f), Offset(tMid.x + thighAvgW * 0.48f, tMid.y + tLen * 0.08f), 0.024f * ppu, 0.72f, accent, inkW * 0.45f)
                    }
                    LegVisual.GOTHIC_CUISSES, LegVisual.MILANESE_LEGS, LegVisual.HALF_PLATE_LEGS, LegVisual.CHARRED_GREAVES -> {
                        // Upper articulated thigh lame + buckled strap + side hinge rivets
                        drawLine(inkColor.copy(alpha = 0.65f), Offset(tMid.x - thighWTop * 0.44f, tMid.y - tLen * 0.28f), Offset(tMid.x + thighWTop * 0.44f, tMid.y - tLen * 0.28f), strokeWidth = (0.015f * ppu).coerceAtLeast(1.4f))
                        drawLine(metalHi.copy(alpha = 0.85f), Offset(tMid.x + facing * thighAvgW * 0.16f, tMid.y - tLen * 0.38f), Offset(tMid.x + facing * thighAvgW * 0.12f, tMid.y + tLen * 0.38f), strokeWidth = 0.026f * ppu)
                        drawStrap(Offset(tMid.x - thighAvgW * 0.48f, tMid.y + tLen * 0.06f), Offset(tMid.x + thighAvgW * 0.48f, tMid.y + tLen * 0.06f), 0.024f * ppu, 0.74f, accent, inkW * 0.45f)
                        drawRivet(Offset(tMid.x - facing * thighAvgW * 0.32f, tMid.y - tLen * 0.36f), 0.012f * ppu, accent)
                    }
                    else -> Unit
                }
            }
        }

        // Anatomically shaped Shin / Greave with natural calf curve
        val shinBase = when {
            leggings.legsArmor >= 0.62f -> metal
            leggings.visual == LegVisual.LEATHER_GREAVES || leggings.visual == LegVisual.SPLINTED_CUISSES -> leather
            leggings.visual == LegVisual.CHAIN_CHAUSSES -> mailBase
            else -> cloth
        }
        val shinDk = when {
            leggings.legsArmor >= 0.62f -> metalDk
            leggings.visual == LegVisual.LEATHER_GREAVES || leggings.visual == LegVisual.SPLINTED_CUISSES -> shade(leather, 0.58f)
            else -> clothDk
        }
        val shinHi = when {
            leggings.legsArmor >= 0.62f -> metalHi
            else -> clothHi
        }
        drawTaperedLimbSegment(
            a = knee,
            b = foot,
            wA = shinWKnee,
            wB = shinWAnkle,
            facing = facing,
            baseCol = shinBase,
            shadowCol = shinDk,
            hiCol = shinHi,
            inkW = inkW,
            calfBulge = 0.18f,
        )

        if (activeDetailLevel >= QualityLevel.MEDIUM) {
            val sMid = Offset((knee.x + foot.x) * 0.5f, (knee.y + foot.y) * 0.5f)
            val sAng = (atan2(foot.y - knee.y, foot.x - knee.x) * 180.0 / PI).toFloat() - 90f
            val sLen = (foot - knee).getDistance()
            val shinAvgW = (shinWKnee + shinWAnkle) * 0.5f
            rotate(sAng, pivot = sMid) {
                when {
                    leggings.legsArmor >= 0.65f -> {
                        // Sharp sculpted front shin keel highlight
                        drawLine(metalHi.copy(alpha = 0.90f), Offset(sMid.x + facing * shinAvgW * 0.22f, sMid.y - sLen * 0.42f), Offset(sMid.x + facing * shinAvgW * 0.18f, sMid.y + sLen * 0.42f), strokeWidth = 0.025f * ppu, cap = StrokeCap.Round)
                        // Hinge line along side of enclosed greave
                        drawLine(inkColor.copy(alpha = 0.55f), Offset(sMid.x - facing * shinAvgW * 0.10f, sMid.y - sLen * 0.36f), Offset(sMid.x - facing * shinAvgW * 0.08f, sMid.y + sLen * 0.36f), strokeWidth = 1.6f)
                        if (leggings.visual == LegVisual.ROYAL_GILDED_LEGS) {
                            drawLine(accent, Offset(sMid.x - shinWKnee * 0.42f, sMid.y - sLen * 0.28f), Offset(sMid.x + shinWKnee * 0.42f, sMid.y - sLen * 0.28f), strokeWidth = 0.022f * ppu)
                            drawLine(accent, Offset(sMid.x - shinWAnkle * 0.45f, sMid.y + sLen * 0.30f), Offset(sMid.x + shinWAnkle * 0.45f, sMid.y + sLen * 0.30f), strokeWidth = 0.022f * ppu)
                        } else if (leggings.visual == LegVisual.CHARRED_GREAVES) {
                            drawRivet(Offset(sMid.x, sMid.y - sLen * 0.24f), 0.013f * ppu, accent)
                            drawRivet(Offset(sMid.x, sMid.y + sLen * 0.24f), 0.013f * ppu, accent)
                        } else {
                            drawStrap(Offset(sMid.x - shinWKnee * 0.44f, sMid.y - sLen * 0.20f), Offset(sMid.x + shinWKnee * 0.44f, sMid.y - sLen * 0.20f), 0.020f * ppu, 0.72f, accent, inkW * 0.4f)
                            drawStrap(Offset(sMid.x - shinWAnkle * 0.46f, sMid.y + sLen * 0.24f), Offset(sMid.x + shinWAnkle * 0.46f, sMid.y + sLen * 0.24f), 0.020f * ppu, 0.72f, accent, inkW * 0.4f)
                        }
                        // Ankle pivot rivets
                        drawRivet(Offset(sMid.x, sMid.y + sLen * 0.40f), 0.012f * ppu, accent)
                    }
                    leggings.visual == LegVisual.LEATHER_GREAVES -> {
                        for (yOff in leatherGreaveStraps) {
                            drawStrap(Offset(sMid.x - shinAvgW * 0.44f, sMid.y + sLen * yOff), Offset(sMid.x + shinAvgW * 0.44f, sMid.y + sLen * yOff), 0.022f * ppu, 0.70f, accent, inkW * 0.45f)
                        }
                    }
                    leggings.visual == LegVisual.CHAIN_CHAUSSES -> {
                        drawMailGrid(sMid.x, sMid.y, shinAvgW * 0.38f, sLen * 0.34f, 0.014f * ppu, cols = 2, rows = 4)
                    }
                    leggings.visual == LegVisual.WOOL_HOSE -> {
                        drawStrap(Offset(sMid.x - shinWKnee * 0.42f, sMid.y - sLen * 0.28f), Offset(sMid.x + shinWKnee * 0.42f, sMid.y - sLen * 0.24f), 0.020f * ppu, 0.70f, accent, inkW * 0.4f)
                    }
                    else -> Unit
                }
            }
        }

        // Articulated Winged Poleyn (Knee Cop) with upper/lower articulation lames
        if (leggings.legsArmor >= 0.46f) {
            val kr = 0.088f * ppu
            if (activeDetailLevel <= QualityLevel.LOW) {
                if (activeDetailLevel == QualityLevel.LOW) {
                    drawCircle(inkColor, kr + inkW * 0.55f, knee)
                }
                drawCircle(metal, kr, knee)
            } else {
                if (leggings.legsArmor >= 0.65f) {
                    // Sculpted outer side fan wing
                    tmpPath.reset()
                    tmpPath.moveTo(knee.x - facing * kr * 0.6f, knee.y - kr * 0.78f)
                    tmpPath.quadraticTo(knee.x - facing * kr * 1.55f, knee.y - kr * 0.36f, knee.x - facing * kr * 1.48f, knee.y)
                    tmpPath.quadraticTo(knee.x - facing * kr * 1.55f, knee.y + kr * 0.36f, knee.x - facing * kr * 0.6f, knee.y + kr * 0.78f)
                    tmpPath.close()
                    drawPath(tmpPath, metalDk)
                    drawLine(metalHi.copy(alpha = 0.75f), Offset(knee.x - facing * kr * 0.75f, knee.y), Offset(knee.x - facing * kr * 1.38f, knee.y), strokeWidth = (0.014f * ppu).coerceAtLeast(1.4f))
                    drawPath(tmpPath, inkColor, style = cachedStroke(inkW * 0.75f))
                }
                // Upper & lower articulated knee lames
                drawArc(metalDk, 190f, 160f, true, Offset(knee.x - kr * 0.92f, knee.y - kr * 1.25f), Size(kr * 1.84f, kr * 0.9f))
                drawArc(inkColor, 190f, 160f, false, Offset(knee.x - kr * 0.92f, knee.y - kr * 1.25f), Size(kr * 1.84f, kr * 0.9f), style = stroke15)
                // Domed poleyn shell
                drawCircle(inkColor, kr + inkW * 0.65f, knee)
                drawCircle(metalDk, kr, knee)
                drawArc(metal, if (facing > 0) -110f else 70f, 220f, true, Offset(knee.x - kr * 0.96f, knee.y - kr * 0.96f), Size(kr * 1.92f, kr * 1.92f))
                drawArc(metalHi, if (facing > 0) -75f else 105f, 150f, true, Offset(knee.x - kr * 0.72f, knee.y - kr * 0.72f), Size(kr * 1.44f, kr * 1.44f))
                drawRivet(knee, kr * 0.24f, accent)
                if (leggings.visual == LegVisual.ROYAL_GILDED_LEGS || leggings.visual == LegVisual.FLUTED_LEG_PLATE) {
                    drawCircle(accent, kr * 0.95f, knee, style = cachedStroke((0.016f * ppu).coerceAtLeast(1.8f)))
                }
            }
        }

        drawDetailedFootings(foot, facing, footings, isBackLeg, ppu, inkW)
    }

    fun DrawScope.drawDetailedFootings(
        foot: Offset,
        facing: Float,
        footings: FootingsPiece,
        isBackLeg: Boolean,
        ppu: Float,
        inkW: Float,
    ) {
        val dim = if (isBackLeg) 0.72f else 1.0f
        val metal = shade(Color(footings.metalTintHex), dim)
        val metalHi = shade(metal, 1.26f)
        val metalDk = shade(metal, 0.56f)
        val leather = shade(Color(footings.leatherHex), dim)
        val leatherDk = shade(leather, 0.60f)
        val accent = shade(Color(footings.accentHex), dim)
        val isArmored = footings.footArmor >= 0.45f
        val base = if (isArmored) metal else leather

        val toeLen = when (footings.visual) {
            FootVisual.POULAINE_SABATONS -> 0.28f * ppu
            FootVisual.BROAD_SABATONS -> 0.21f * ppu
            FootVisual.SPURRED_SABATONS, FootVisual.ROYAL_GILDED_BOOTS, FootVisual.GOTHIC_SABATONS -> 0.22f * ppu
            else -> 0.18f * ppu
        }
        val footH = if (footings.visual == FootVisual.BROAD_SABATONS) 0.118f * ppu else 0.098f * ppu

        tmpPath.reset()
        tmpPath.moveTo(foot.x - facing * 0.068f * ppu, foot.y + footH * 0.50f)
        tmpPath.lineTo(foot.x - facing * 0.072f * ppu, foot.y - footH * 0.62f)
        tmpPath.lineTo(foot.x + facing * 0.048f * ppu, foot.y - footH * 0.60f)
        when (footings.visual) {
            FootVisual.POULAINE_SABATONS -> {
                tmpPath.lineTo(foot.x + facing * (toeLen * 0.58f), foot.y - footH * 0.12f)
                tmpPath.lineTo(foot.x + facing * toeLen, foot.y + footH * 0.22f)
                tmpPath.lineTo(foot.x + facing * (toeLen * 0.88f), foot.y + footH * 0.50f)
            }
            FootVisual.BROAD_SABATONS -> {
                tmpPath.lineTo(foot.x + facing * (toeLen * 0.94f), foot.y - footH * 0.26f)
                tmpPath.quadraticTo(foot.x + facing * (toeLen * 1.08f), foot.y + footH * 0.12f, foot.x + facing * (toeLen * 1.02f), foot.y + footH * 0.50f)
            }
            else -> {
                tmpPath.quadraticTo(
                    foot.x + facing * (toeLen * 0.86f),
                    foot.y - footH * 0.36f,
                    foot.x + facing * toeLen,
                    foot.y + footH * 0.50f,
                )
            }
        }
        tmpPath.close()

        drawPath(tmpPath, base)
        if (activeDetailLevel <= QualityLevel.LOW) {
            if (activeDetailLevel == QualityLevel.LOW) {
                drawPath(tmpPath, inkColor, style = cachedStroke(inkW * 0.85f))
            }
            return
        }
        // Lower shadow & stitched leather welt sole
        drawLine(if (isArmored) metalDk else leatherDk, Offset(foot.x - facing * 0.058f * ppu, foot.y + footH * 0.28f), Offset(foot.x + facing * (toeLen * 0.90f), foot.y + footH * 0.28f), strokeWidth = footH * 0.28f)
        drawLine(inkColor, Offset(foot.x - facing * 0.068f * ppu, foot.y + footH * 0.48f), Offset(foot.x + facing * (toeLen * 0.96f), foot.y + footH * 0.48f), strokeWidth = (0.028f * ppu).coerceAtLeast(2.6f))

        when (footings.visual) {
            FootVisual.WRAPPED_BOOTS -> {
                for (f in wrappedBootFolds) {
                    drawLine(accent, Offset(foot.x + facing * toeLen * (f - 0.12f), foot.y - footH * 0.46f), Offset(foot.x + facing * toeLen * f, foot.y + footH * 0.38f), strokeWidth = 0.020f * ppu)
                }
            }
            FootVisual.CUFFED_BOOTS -> {
                drawLine(accent, Offset(foot.x - facing * 0.068f * ppu, foot.y - footH * 0.58f), Offset(foot.x + facing * 0.058f * ppu, foot.y - footH * 0.58f), strokeWidth = 0.044f * ppu)
            }
            FootVisual.BUCKLED_RIDING -> {
                drawStrap(Offset(foot.x - facing * 0.060f * ppu, foot.y - footH * 0.26f), Offset(foot.x + facing * 0.075f * ppu, foot.y - footH * 0.26f), 0.022f * ppu, 0.55f, accent, inkW * 0.45f)
            }
            FootVisual.IRON_SHOD_BOOTS -> {
                drawArc(metalHi, if (facing > 0) -90f else 90f, 180f, true, Offset(foot.x + facing * (toeLen * 0.48f) - 0.045f * ppu, foot.y - footH * 0.18f), Size(0.092f * ppu, footH * 0.66f))
                drawRivet(Offset(foot.x + facing * (toeLen * 0.52f), foot.y + footH * 0.10f), 0.012f * ppu, accent)
            }
            FootVisual.MAIL_SABATONS -> {
                drawMailGrid(foot.x + facing * toeLen * 0.32f, foot.y + footH * 0.02f, toeLen * 0.38f, footH * 0.30f, 0.014f * ppu, cols = 3, rows = 2)
            }
            FootVisual.SOLDIER_SABATONS, FootVisual.BROAD_SABATONS, FootVisual.GOTHIC_SABATONS,
            FootVisual.SPURRED_SABATONS, FootVisual.POULAINE_SABATONS, FootVisual.ROYAL_GILDED_BOOTS,
            -> {
                // 5 articulated curved sabaton lames + side pivot rivets + instep ridge highlight
                for (f in sabatonLames) {
                    val lxTop = foot.x + facing * (toeLen * f)
                    val lxBot = foot.x + facing * (toeLen * f - facing * 0.022f * ppu)
                    drawLine(inkColor.copy(alpha = 0.78f), Offset(lxTop, foot.y - footH * 0.34f), Offset(lxBot, foot.y + footH * 0.38f), strokeWidth = (0.015f * ppu).coerceAtLeast(1.4f))
                    drawLine(metalHi.copy(alpha = 0.60f), Offset(lxTop + facing * 2f, foot.y - footH * 0.30f), Offset(lxBot + facing * 2f, foot.y + footH * 0.20f), strokeWidth = (0.012f * ppu).coerceAtLeast(1.1f))
                }
                drawLine(metalHi.copy(alpha = 0.88f), Offset(foot.x + facing * 0.015f * ppu, foot.y - footH * 0.36f), Offset(foot.x + facing * (toeLen * 0.82f), foot.y + footH * 0.06f), strokeWidth = (0.020f * ppu).coerceAtLeast(1.6f), cap = StrokeCap.Round)
                drawRivet(Offset(foot.x + facing * 0.02f * ppu, foot.y - footH * 0.20f), 0.011f * ppu, accent)
                if (footings.visual == FootVisual.ROYAL_GILDED_BOOTS) {
                    drawLine(accent, Offset(foot.x - facing * 0.058f * ppu, foot.y - footH * 0.54f), Offset(foot.x + facing * 0.052f * ppu, foot.y - footH * 0.54f), strokeWidth = 0.025f * ppu)
                }
            }
            else -> Unit
        }

        drawPath(tmpPath, inkColor, style = cachedStroke(inkW * 0.9f))

        // Detailed brass rowel spurs with heel strap & star wheel
        if (footings.visual == FootVisual.SPURRED_SABATONS || footings.visual == FootVisual.ROYAL_GILDED_BOOTS || footings.visual == FootVisual.BUCKLED_RIDING || footings.visual == FootVisual.POULAINE_SABATONS) {
            val heel = Offset(foot.x - facing * 0.068f * ppu, foot.y + footH * 0.14f)
            val spurTip = Offset(heel.x - facing * 0.070f * ppu, heel.y - footH * 0.05f)
            drawLine(inkColor, heel, spurTip, strokeWidth = (0.022f * ppu).coerceAtLeast(2.2f))
            drawLine(accent, heel, spurTip, strokeWidth = (0.014f * ppu).coerceAtLeast(1.4f))
            val sr = 0.028f * ppu
            for (sp in 0..3) {
                val a = sp * (PI.toFloat() / 4f)
                drawLine(inkColor, Offset(spurTip.x - cos(a) * sr, spurTip.y - sin(a) * sr), Offset(spurTip.x + cos(a) * sr, spurTip.y + sin(a) * sr), strokeWidth = 2.2f)
                drawLine(accent, Offset(spurTip.x - cos(a) * sr, spurTip.y - sin(a) * sr), Offset(spurTip.x + cos(a) * sr, spurTip.y + sin(a) * sr), strokeWidth = 1.2f)
            }
            drawCircle(accent, sr * 0.45f, spurTip)
        }
    }

    fun DrawScope.drawDetailedTorso(
        pelvis: Offset,
        chest: Offset,
        facing: Float,
        chestplate: ChestplatePiece,
        overrideTunicHex: Long?,
        overrideMetalHex: Long?,
        isFlashing: Boolean,
        ppu: Float,
        inkW: Float,
    ) {
        val metal = overrideMetalHex?.let { Color(it) } ?: Color(chestplate.metalTintHex)
        val metalHi = shade(metal, 1.30f)
        val metalDk = shade(metal, 0.54f)
        val tunic = overrideTunicHex?.let { Color(it) } ?: Color(chestplate.tunicColorHex)
        val tunicDk = shade(tunic, 0.58f)
        val tunicHi = shade(tunic, 1.18f)
        val accent = Color(chestplate.accentHex)
        val leather = leatherMid

        val isMetalTorso = chestplate.torsoArmor >= 0.65f && chestplate.visual != ChestVisual.TEMPLAR_SURCOAT
        val baseColor = when {
            isFlashing -> Color(0xFFE05A47)
            isMetalTorso -> metal
            else -> tunic
        }
        val baseDk = if (isMetalTorso) metalDk else tunicDk
        val baseHi = if (isMetalTorso) metalHi else tunicHi

        // Chainmail hauberk skirt peeking out under waist faulds
        if (activeDetailLevel >= QualityLevel.MEDIUM && chestplate.torsoArmor >= 0.45f) {
            val skirtTop = pelvis
            val skirtBot = Offset(pelvis.x, pelvis.y + 0.21f * ppu)
            drawTaperedLimbSegment(skirtTop, skirtBot, 0.30f * ppu, 0.35f * ppu, facing, mailBase, shade(mailBase, 0.65f), mailHi, inkW)
            drawMailGrid(pelvis.x, pelvis.y + 0.11f * ppu, 0.14f * ppu, 0.08f * ppu, 0.015f * ppu, cols = 5, rows = 3)
        }

        val mid = Offset((pelvis.x + chest.x) * 0.5f, (pelvis.y + chest.y) * 0.5f)
        val angleDeg = (atan2(chest.y - pelvis.y, chest.x - pelvis.x) * 180.0 / PI).toFloat() + 90f
        val torsoH = (pelvis - chest).getDistance() * 1.28f
        val chestW = (if (chestplate.torsoArmor >= 0.70f) 0.45f else 0.39f) * ppu
        val waistW = chestW * (if (isMetalTorso) 0.74f else 0.84f)
        val hipW = chestW * 0.94f

        rotate(degrees = angleDeg, pivot = mid) {
            val topY = mid.y - torsoH * 0.50f
            val waistY = mid.y + torsoH * 0.14f
            val botY = mid.y + torsoH * 0.50f

            // Anatomical tapered cuirass / torso silhouette (broad shoulders -> cinched waist -> flared hips)
            tmpPath.reset()
            tmpPath.moveTo(mid.x - chestW * 0.44f, topY)
            tmpPath.quadraticTo(mid.x, topY - torsoH * 0.06f, mid.x + chestW * 0.44f, topY)
            tmpPath.quadraticTo(mid.x + chestW * 0.54f, mid.y - torsoH * 0.16f, mid.x + waistW * 0.50f, waistY)
            tmpPath.lineTo(mid.x + hipW * 0.50f, botY)
            tmpPath.quadraticTo(mid.x, botY + torsoH * 0.05f, mid.x - hipW * 0.50f, botY)
            tmpPath.lineTo(mid.x - waistW * 0.50f, waistY)
            tmpPath.quadraticTo(mid.x - chestW * 0.54f, mid.y - torsoH * 0.16f, mid.x - chestW * 0.44f, topY)
            tmpPath.close()

            drawPath(tmpPath, baseColor)

            if (activeDetailLevel <= QualityLevel.LOW) {
                if (activeDetailLevel == QualityLevel.LOW) {
                    drawPath(tmpPath, inkColor, style = cachedStroke(inkW))
                }
                drawLine(
                    leatherDark,
                    Offset(mid.x - waistW * 0.50f, waistY + torsoH * 0.04f),
                    Offset(mid.x + waistW * 0.50f, waistY + torsoH * 0.04f),
                    strokeWidth = 0.056f * ppu,
                )
                return@rotate
            }

            // Back-side cylindrical shadow crescent
            val shadowSide = -facing
            tmpPath2.reset()
            tmpPath2.moveTo(mid.x + shadowSide * chestW * 0.04f, topY)
            tmpPath2.lineTo(mid.x + shadowSide * chestW * 0.44f, topY)
            tmpPath2.quadraticTo(mid.x + shadowSide * chestW * 0.54f, mid.y - torsoH * 0.16f, mid.x + shadowSide * waistW * 0.50f, waistY)
            tmpPath2.lineTo(mid.x + shadowSide * hipW * 0.50f, botY)
            tmpPath2.lineTo(mid.x + shadowSide * hipW * 0.04f, botY)
            tmpPath2.close()
            drawPath(tmpPath2, baseDk.copy(alpha = 0.48f))

            when (chestplate.visual) {
                ChestVisual.LINEN_SHIRT -> {
                    // Stitched rawhide apron & collar lace
                    drawRect(Color(0xFF563C28), Offset(mid.x - waistW * 0.38f, mid.y - torsoH * 0.16f), Size(waistW * 0.76f, torsoH * 0.62f))
                    drawRect(inkColor, Offset(mid.x - waistW * 0.38f, mid.y - torsoH * 0.16f), Size(waistW * 0.76f, torsoH * 0.62f), style = stroke20)
                    drawLine(inkColor, Offset(mid.x - chestW * 0.14f, topY + 2f), Offset(mid.x, mid.y - torsoH * 0.18f), strokeWidth = 2.4f)
                    drawLine(inkColor, Offset(mid.x + chestW * 0.14f, topY + 2f), Offset(mid.x, mid.y - torsoH * 0.18f), strokeWidth = 2.4f)
                }
                ChestVisual.QUILTED_GAMBESON -> {
                    for (x in gambCols) {
                        drawLine(inkColor.copy(alpha = 0.52f), Offset(mid.x + chestW * x, topY + 4f), Offset(mid.x + waistW * x, botY - 6f), strokeWidth = 2.0f)
                    }
                    for (y in gambRows) {
                        drawLine(inkColor.copy(alpha = 0.36f), Offset(mid.x - waistW * 0.46f, mid.y + torsoH * y), Offset(mid.x + waistW * 0.46f, mid.y + torsoH * y), strokeWidth = 1.8f)
                    }
                    drawRivet(Offset(mid.x + facing * chestW * 0.28f, topY + torsoH * 0.10f), 0.014f * ppu, accent)
                }
                ChestVisual.LEATHER_JERKIN -> {
                    // Molded panel seam + cross baldric harness + brass ring & studs
                    drawLine(inkColor.copy(alpha = 0.5f), Offset(mid.x, topY + 4f), Offset(mid.x, waistY), strokeWidth = 2.0f)
                    drawStrap(Offset(mid.x - chestW * 0.42f, topY + 4f), Offset(mid.x + waistW * 0.44f, waistY), 0.040f * ppu, 0.52f, accent, inkW * 0.5f)
                    for (ry in jerkinRivets) {
                        drawRivet(Offset(mid.x - waistW * 0.26f, mid.y + torsoH * ry), 0.015f * ppu, accent)
                        drawRivet(Offset(mid.x + waistW * 0.26f, mid.y + torsoH * ry), 0.015f * ppu, accent)
                    }
                }
                ChestVisual.CHAIN_HAUBERK -> {
                    drawMailGrid(mid.x, mid.y - torsoH * 0.05f, waistW * 0.42f, torsoH * 0.36f, 0.017f * ppu, cols = 5, rows = 5)
                    drawLine(inkColor, Offset(mid.x - chestW * 0.36f, topY + 2f), Offset(mid.x + chestW * 0.36f, topY + 2f), strokeWidth = 0.032f * ppu)
                    drawRect(tunic, Offset(mid.x - hipW * 0.48f, waistY + torsoH * 0.04f), Size(hipW * 0.96f, torsoH * 0.20f))
                }
                ChestVisual.RIVETED_BRIGANDINE -> {
                    // Authentic brigandine horizontal plate lames + triangular 3-rivet rosettes
                    for (ry in brigRows) {
                        val y = mid.y + torsoH * ry
                        drawLine(inkColor.copy(alpha = 0.52f), Offset(mid.x - waistW * 0.46f, y), Offset(mid.x + waistW * 0.46f, y), strokeWidth = 1.8f)
                        for (rx in brigCols) {
                            val cx = mid.x + waistW * rx
                            drawRivet(Offset(cx - 0.018f * ppu, y - 0.014f * ppu), 0.009f * ppu, accent)
                            drawRivet(Offset(cx + 0.018f * ppu, y - 0.014f * ppu), 0.009f * ppu, accent)
                            drawRivet(Offset(cx, y + 0.014f * ppu), 0.009f * ppu, accent)
                        }
                    }
                }
                ChestVisual.COAT_OF_PLATES -> {
                    for (rx in plateCols) {
                        drawRect(metalDk, Offset(mid.x + waistW * rx - 0.032f * ppu, mid.y - torsoH * 0.38f), Size(0.064f * ppu, torsoH * 0.56f))
                        drawRect(inkColor, Offset(mid.x + waistW * rx - 0.032f * ppu, mid.y - torsoH * 0.38f), Size(0.064f * ppu, torsoH * 0.56f), style = stroke15)
                        drawRivet(Offset(mid.x + waistW * rx, mid.y - torsoH * 0.26f), 0.011f * ppu, accent)
                        drawRivet(Offset(mid.x + waistW * rx, mid.y + torsoH * 0.06f), 0.011f * ppu, accent)
                    }
                }
                ChestVisual.TEMPLAR_SURCOAT -> {
                    // Fabric folds + bold crimson Templar cross patonce
                    drawLine(tunicDk.copy(alpha = 0.6f), Offset(mid.x - waistW * 0.22f, topY + 8f), Offset(mid.x - hipW * 0.24f, botY - 4f), strokeWidth = 2.4f)
                    drawLine(tunicDk.copy(alpha = 0.6f), Offset(mid.x + waistW * 0.24f, topY + 8f), Offset(mid.x + hipW * 0.26f, botY - 4f), strokeWidth = 2.4f)
                    val cw = 0.056f * ppu
                    drawRect(accent, Offset(mid.x + facing * 0.02f * ppu - cw * 0.5f, mid.y - torsoH * 0.36f), Size(cw, torsoH * 0.54f))
                    drawRect(accent, Offset(mid.x + facing * 0.02f * ppu - chestW * 0.26f, mid.y - torsoH * 0.20f), Size(chestW * 0.52f, cw))
                    drawRect(inkColor, Offset(mid.x + facing * 0.02f * ppu - cw * 0.5f, mid.y - torsoH * 0.36f), Size(cw, torsoH * 0.54f), style = stroke15)
                    drawLine(inkColor, Offset(mid.x - hipW * 0.48f, botY - torsoH * 0.12f), Offset(mid.x + hipW * 0.48f, botY - torsoH * 0.12f), strokeWidth = 2f)
                }
                ChestVisual.HALF_PLATE, ChestVisual.GOTHIC_CUIRASS, ChestVisual.MILANESE_PLATE,
                ChestVisual.EXECUTIONER_HARNESS, ChestVisual.FLUTED_MAXIMILIAN, ChestVisual.ROYAL_GILDED, ChestVisual.IMPERIAL_BLACK,
                -> {
                    // Rolled neck turn + bright sternum medial keel ridge
                    drawLine(baseHi, Offset(mid.x + facing * waistW * 0.14f, topY + torsoH * 0.08f), Offset(mid.x + facing * waistW * 0.06f, waistY - torsoH * 0.04f), strokeWidth = (0.040f * ppu).coerceAtLeast(2.4f), cap = StrokeCap.Round)
                    drawLine(accent, Offset(mid.x - chestW * 0.38f, topY + 2f), Offset(mid.x + chestW * 0.38f, topY + 2f), strokeWidth = (0.026f * ppu).coerceAtLeast(2f))

                    // Style-specific upper breastplate craft
                    when (chestplate.visual) {
                        ChestVisual.GOTHIC_CUIRASS -> {
                            // Scalloped Gothic upper placart cusp & brass stud
                            tmpPath2.reset()
                            tmpPath2.moveTo(mid.x - waistW * 0.48f, mid.y + torsoH * 0.02f)
                            tmpPath2.quadraticTo(mid.x + facing * waistW * 0.08f, mid.y - torsoH * 0.18f, mid.x + waistW * 0.48f, mid.y + torsoH * 0.02f)
                            drawPath(tmpPath2, inkColor, style = stroke20)
                            drawRivet(Offset(mid.x + facing * waistW * 0.08f, mid.y - torsoH * 0.12f), 0.017f * ppu, accent)
                        }
                        ChestVisual.MILANESE_PLATE -> {
                            // Heavy folding lance rest bolted on chest
                            drawRect(inkColor, Offset(mid.x + facing * waistW * 0.24f, mid.y - torsoH * 0.24f), Size(0.068f * ppu, 0.042f * ppu))
                            drawRect(accent, Offset(mid.x + facing * waistW * 0.25f, mid.y - torsoH * 0.23f), Size(0.056f * ppu, 0.030f * ppu))
                        }
                        ChestVisual.EXECUTIONER_HARNESS -> {
                            drawLine(inkColor, Offset(mid.x - chestW * 0.38f, topY + 6f), Offset(mid.x + waistW * 0.42f, waistY), strokeWidth = 0.030f * ppu)
                            drawLine(inkColor, Offset(mid.x + chestW * 0.38f, topY + 6f), Offset(mid.x - waistW * 0.42f, waistY), strokeWidth = 0.030f * ppu)
                        }
                        ChestVisual.FLUTED_MAXIMILIAN, ChestVisual.ROYAL_GILDED, ChestVisual.IMPERIAL_BLACK -> {
                            val fluteCol = if (chestplate.visual == ChestVisual.FLUTED_MAXIMILIAN) metalHi else accent
                            for (fx in fluteOffsets) {
                                drawLine(fluteCol.copy(alpha = 0.88f), Offset(mid.x + chestW * fx * 0.92f, topY + torsoH * 0.08f), Offset(mid.x + waistW * fx * 0.56f, waistY - torsoH * 0.02f), strokeWidth = (0.017f * ppu).coerceAtLeast(1.6f))
                            }
                            if (chestplate.visual == ChestVisual.ROYAL_GILDED || chestplate.visual == ChestVisual.IMPERIAL_BLACK) {
                                drawRivet(Offset(mid.x + facing * waistW * 0.08f, mid.y - torsoH * 0.16f), 0.024f * ppu, accent)
                            }
                        }
                        else -> Unit
                    }

                    // 3 overlapping articulated waist Fauld lames below the wasp-waist
                    for (l in 0..2) {
                        val fy = waistY + l * torsoH * 0.11f
                        val fw = waistW + (hipW - waistW) * (l / 2f)
                        drawLine(inkColor, Offset(mid.x - fw * 0.48f, fy), Offset(mid.x + fw * 0.48f, fy), strokeWidth = inkW * 0.72f)
                        drawLine(baseHi.copy(alpha = 0.70f), Offset(mid.x - fw * 0.42f, fy - 2.5f), Offset(mid.x + fw * 0.42f, fy - 2.5f), strokeWidth = (0.012f * ppu).coerceAtLeast(1.2f))
                        drawRivet(Offset(mid.x - fw * 0.36f, fy - torsoH * 0.045f), 0.010f * ppu, accent)
                        drawRivet(Offset(mid.x + fw * 0.36f, fy - torsoH * 0.045f), 0.010f * ppu, accent)
                    }

                    // Articulated hinged Tasset plates hanging over upper thighs
                    for (side in tassetSides) {
                        val tx = mid.x + hipW * side
                        val tw = 0.135f * ppu
                        val th = 0.130f * ppu
                        val ty = botY - torsoH * 0.05f
                        drawStrap(Offset(tx, ty - 0.035f * ppu), Offset(tx, ty + 0.015f * ppu), 0.022f * ppu, 0.5f, accent, inkW * 0.4f)
                        tmpPath2.reset()
                        tmpPath2.moveTo(tx - tw * 0.52f, ty)
                        tmpPath2.lineTo(tx + tw * 0.52f, ty)
                        tmpPath2.lineTo(tx + tw * 0.44f, ty + th * 0.78f)
                        tmpPath2.lineTo(tx, ty + th)
                        tmpPath2.lineTo(tx - tw * 0.44f, ty + th * 0.78f)
                        tmpPath2.close()
                        drawPath(tmpPath2, metalDk)
                        drawLine(baseHi.copy(alpha = 0.75f), Offset(tx + facing * tw * 0.12f, ty + 4f), Offset(tx + facing * tw * 0.08f, ty + th * 0.8f), strokeWidth = (0.014f * ppu).coerceAtLeast(1.4f))
                        drawLine(inkColor, Offset(tx - tw * 0.46f, ty + th * 0.42f), Offset(tx + tw * 0.46f, ty + th * 0.42f), strokeWidth = 1.6f)
                        drawPath(tmpPath2, if (chestplate.visual == ChestVisual.ROYAL_GILDED) accent else inkColor, style = stroke20)
                        drawRivet(Offset(tx, ty + th * 0.78f), 0.012f * ppu, accent)
                    }
                }
            }

            // Heavy torso outline + leather sword belt + sculpted buckle
            drawPath(tmpPath, inkColor, style = cachedStroke(inkW))
            drawStrap(
                Offset(mid.x - waistW * 0.54f, waistY + torsoH * 0.04f),
                Offset(mid.x + waistW * 0.54f, waistY + torsoH * 0.04f),
                0.064f * ppu,
                0.5f,
                accent,
                inkW * 0.55f,
            )
        }
    }

    fun DrawScope.drawDetailedArm(
        shoulder: Offset,
        elbow: Offset,
        hand: Offset,
        facing: Float,
        chestplate: ChestplatePiece,
        isBackArm: Boolean,
        ppu: Float,
        inkW: Float,
    ) {
        val dim = if (isBackArm) 0.72f else 1.0f
        val metal = shade(Color(chestplate.metalTintHex), dim)
        val metalHi = shade(metal, 1.28f)
        val metalDk = shade(metal, 0.54f)
        val tunic = shade(Color(chestplate.tunicColorHex), dim)
        val tunicDk = shade(tunic, 0.60f)
        val tunicHi = shade(tunic, 1.18f)
        val accent = shade(Color(chestplate.accentHex), dim)
        val leather = shade(leatherMid, dim)

        val isArmored = chestplate.armsArmor >= 0.42f
        val uCol = if (isArmored) metal else tunic
        val uDk = if (isArmored) metalDk else tunicDk
        val uHi = if (isArmored) metalHi else tunicHi
        val lCol = if (isArmored) metal else leather
        val lDk = if (isArmored) metalDk else shade(leather, 0.58f)

        // Tapered Rerebrace (upper arm) & Vambrace (forearm)
        drawTaperedLimbSegment(
            a = shoulder,
            b = elbow,
            wA = (if (isBackArm) 0.132f else 0.148f) * ppu,
            wB = (if (isBackArm) 0.106f else 0.118f) * ppu,
            facing = facing,
            baseCol = uCol,
            shadowCol = uDk,
            hiCol = uHi,
            inkW = inkW,
        )
        drawTaperedLimbSegment(
            a = elbow,
            b = hand,
            wA = (if (isBackArm) 0.110f else 0.122f) * ppu,
            wB = (if (isBackArm) 0.082f else 0.092f) * ppu,
            facing = facing,
            baseCol = lCol,
            shadowCol = lDk,
            hiCol = uHi,
            inkW = inkW,
        )

        // Detailed Multi-Lame Pauldron, Besagew Rondel, Winged Couter & Bell-Cuff Gauntlet
        if (!isBackArm && chestplate.armsArmor >= 0.45f) {
            val pr = 0.122f * ppu
            if (activeDetailLevel <= QualityLevel.LOW) {
                if (activeDetailLevel == QualityLevel.LOW) {
                    drawCircle(inkColor, pr + inkW * 0.5f, shoulder)
                }
                drawCircle(metal, pr, shoulder)
                val er = 0.070f * ppu
                if (activeDetailLevel == QualityLevel.LOW) {
                    drawCircle(inkColor, er + inkW * 0.4f, elbow)
                }
                drawCircle(metal, er, elbow)
            } else {
                // 3 overlapping lower pauldron lames draping down upper arm
                for (l in 2 downTo 1) {
                    val dy = l * pr * 0.42f
                    drawCircle(inkColor, pr * (0.94f - l * 0.08f) + inkW * 0.45f, Offset(shoulder.x, shoulder.y + dy))
                    drawCircle(if (l == 2) metalDk else metal, pr * (0.94f - l * 0.08f), Offset(shoulder.x, shoulder.y + dy))
                    drawRivet(Offset(shoulder.x + facing * pr * 0.45f, shoulder.y + dy), 0.010f * ppu, accent)
                }
                // Main sculpted shoulder dome + raised haute-piece neck guard on high plate
                drawCircle(inkColor, pr + inkW * 0.65f, shoulder)
                drawCircle(metalDk, pr, shoulder)
                drawArc(metal, if (facing > 0) -125f else -55f, 200f, true, Offset(shoulder.x - pr * 0.96f, shoulder.y - pr * 0.96f), Size(pr * 1.92f, pr * 1.92f))
                drawArc(metalHi, if (facing > 0) -95f else -35f, 130f, true, Offset(shoulder.x - pr * 0.72f, shoulder.y - pr * 0.72f), Size(pr * 1.44f, pr * 1.44f))
                drawLine(accent, Offset(shoulder.x - pr * 0.65f, shoulder.y - pr * 0.72f), Offset(shoulder.x + pr * 0.65f, shoulder.y - pr * 0.72f), strokeWidth = (0.018f * ppu).coerceAtLeast(1.6f))
                if (chestplate.armsArmor >= 0.80f) {
                    // Fluted besagew armpit rondel with brass boss
                    val rondel = Offset(shoulder.x + facing * 0.048f * ppu, shoulder.y + 0.032f * ppu)
                    drawCircle(inkColor, 0.058f * ppu, rondel)
                    drawCircle(metalDk, 0.046f * ppu, rondel)
                    drawCircle(metalHi, 0.032f * ppu, rondel, style = stroke15)
                    drawRivet(rondel, 0.018f * ppu, accent)
                }

                // Winged Couter elbow guard
                val er = 0.075f * ppu
                if (chestplate.armsArmor >= 0.64f) {
                    tmpPath.reset()
                    tmpPath.moveTo(elbow.x - facing * er * 0.5f, elbow.y - er * 0.72f)
                    tmpPath.quadraticTo(elbow.x - facing * er * 1.50f, elbow.y - er * 0.25f, elbow.x - facing * er * 1.42f, elbow.y + er * 0.12f)
                    tmpPath.lineTo(elbow.x - facing * er * 0.5f, elbow.y + er * 0.72f)
                    tmpPath.close()
                    drawPath(tmpPath, metalDk)
                    drawPath(tmpPath, inkColor, style = cachedStroke(inkW * 0.7f))
                }
                drawCircle(inkColor, er + inkW * 0.5f, elbow)
                drawCircle(metal, er, elbow)
                drawArc(metalHi, if (facing > 0) -90f else 90f, 180f, true, Offset(elbow.x - er * 0.78f, elbow.y - er * 0.78f), Size(er * 1.56f, er * 1.56f))
                drawRivet(elbow, er * 0.26f, accent)

                // Gauntlet flared bell cuff over forearm wrist
                val cuffPos = Offset(hand.x + (elbow.x - hand.x) * 0.24f, hand.y + (elbow.y - hand.y) * 0.24f)
                val ang = (atan2(hand.y - elbow.y, hand.x - elbow.x) * 180.0 / PI).toFloat() + 90f
                rotate(ang, pivot = cuffPos) {
                    val cw = 0.132f * ppu
                    val ch = 0.088f * ppu
                    tmpPath.reset()
                    tmpPath.moveTo(cuffPos.x - cw * 0.56f, cuffPos.y - ch * 0.5f)
                    tmpPath.lineTo(cuffPos.x + cw * 0.56f, cuffPos.y - ch * 0.5f)
                    tmpPath.lineTo(cuffPos.x + cw * 0.40f, cuffPos.y + ch * 0.5f)
                    tmpPath.lineTo(cuffPos.x - cw * 0.40f, cuffPos.y + ch * 0.5f)
                    tmpPath.close()
                    drawPath(tmpPath, metalDk)
                    drawLine(accent, Offset(cuffPos.x - cw * 0.52f, cuffPos.y - ch * 0.45f), Offset(cuffPos.x + cw * 0.52f, cuffPos.y - ch * 0.45f), strokeWidth = 2.0f)
                    drawPath(tmpPath, inkColor, style = stroke15)
                }
            }
        }

        // Articulated Gauntlet / Knuckle Gadlings
        val hr = (if (isBackArm) 0.058f else 0.070f) * ppu
        if (activeDetailLevel != QualityLevel.NONE) {
            drawCircle(inkColor, hr + inkW * 0.5f, hand)
        }
        drawCircle(if (isArmored) metalHi else leather, hr, hand)
        if (isArmored && activeDetailLevel >= QualityLevel.MEDIUM) {
            drawRivet(Offset(hand.x + facing * hr * 0.35f, hand.y - hr * 0.25f), hr * 0.18f, accent)
            drawRivet(Offset(hand.x + facing * hr * 0.40f, hand.y + hr * 0.15f), hr * 0.18f, accent)
        }
    }

    fun DrawScope.drawDetailedHelmet(
        head: Offset,
        facing: Float,
        helmet: HelmetPiece,
        overrideMetalHex: Long?,
        ppu: Float,
        inkW: Float,
        isFlashing: Boolean,
        isWounded: Boolean,
        isPlayer: Boolean,
        isBoss: Boolean,
    ) {
        val metal = overrideMetalHex?.let { blend(Color(it), Color(helmet.metalTintHex), 0.55f) } ?: Color(helmet.metalTintHex)
        val metalHi = shade(metal, 1.32f)
        val metalDk = shade(metal, 0.50f)
        val cloth = Color(helmet.clothTintHex)
        val clothDk = shade(cloth, 0.60f)
        val accent = Color(helmet.accentHex)
        val r = 0.162f * ppu

        if (isFlashing) {
            drawCircle(Color(0xFFFF4D40).copy(alpha = 0.62f), r * 1.48f, head)
        }

        // Layered feathered plume with central curved quill & barbs
        if (helmet.hasPlume && activeDetailLevel != QualityLevel.NONE) {
            val plumeCol = when {
                isBoss -> Color(0xFFF0CB70)
                helmet.visual == HelmetVisual.CROWNED_JOUST -> Color(0xFFF0CB70)
                isPlayer -> Color(0xFFD6AE5A)
                else -> Color(0xFF9E1F1A)
            }
            val plumeDk = shade(plumeCol, 0.62f)
            val plumeHi = shade(plumeCol, 1.24f)
            tmpPath.reset()
            tmpPath.moveTo(head.x - facing * r * 0.22f, head.y - r * 1.06f)
            tmpPath.quadraticTo(head.x - facing * r * 1.72f, head.y - r * 1.80f, head.x - facing * r * 2.12f, head.y - r * 0.44f)
            tmpPath.lineTo(head.x - facing * r * 1.66f, head.y - r * 0.68f)
            tmpPath.lineTo(head.x - facing * r * 1.46f, head.y - r * 0.42f)
            tmpPath.quadraticTo(head.x - facing * r * 0.96f, head.y - r * 0.80f, head.x - facing * r * 0.14f, head.y - r * 0.86f)
            tmpPath.close()
            drawPath(tmpPath, plumeCol)
            if (activeDetailLevel >= QualityLevel.MEDIUM) {
                drawLine(plumeDk, Offset(head.x - facing * r * 0.25f, head.y - r * 0.94f), Offset(head.x - facing * r * 1.86f, head.y - r * 0.72f), strokeWidth = 2.6f, cap = StrokeCap.Round)
                drawLine(plumeHi, Offset(head.x - facing * r * 0.30f, head.y - r * 1.10f), Offset(head.x - facing * r * 1.56f, head.y - r * 1.38f), strokeWidth = 2.0f, cap = StrokeCap.Round)
            }
            drawPath(tmpPath, inkColor, style = cachedStroke(inkW * 0.82f))
        }

        fun drawFace(offsetY: Float = 0f, hasBeard: Boolean = true) {
            if (activeDetailLevel <= QualityLevel.LOW) {
                if (activeDetailLevel == QualityLevel.LOW) {
                    drawCircle(inkColor, r * 0.94f + inkW, Offset(head.x, head.y + offsetY))
                }
                drawCircle(skinBase, r * 0.92f, Offset(head.x, head.y + offsetY))
                drawCircle(inkColor, r * 0.11f, Offset(head.x + facing * r * 0.44f, head.y + offsetY - r * 0.02f))
                return
            }
            drawCircle(inkColor, r * 0.94f + inkW, Offset(head.x, head.y + offsetY))
            drawCircle(skinBase, r * 0.92f, Offset(head.x, head.y + offsetY))
            drawArc(skinShadow.copy(alpha = 0.45f), if (facing > 0) 95f else -75f, 160f, true, Offset(head.x - r * 0.90f, head.y + offsetY - r * 0.90f), Size(r * 1.80f, r * 1.80f))
            if (hasBeard) {
                drawArc(Color(0xFF4B3628).copy(alpha = 0.72f), 10f, 160f, true, Offset(head.x - r * 0.88f, head.y + offsetY - r * 0.32f), Size(r * 1.76f, r * 1.24f))
            }
            // Eye socket shadow, fierce eyebrow & sharp eye glint
            drawCircle(skinShadow.copy(alpha = 0.65f), r * 0.19f, Offset(head.x + facing * r * 0.44f, head.y + offsetY - r * 0.04f))
            drawLine(inkColor, Offset(head.x + facing * r * 0.14f, head.y + offsetY - r * 0.24f), Offset(head.x + facing * r * 0.72f, head.y + offsetY - r * 0.12f), strokeWidth = inkW * 0.95f)
            drawCircle(inkColor, r * 0.11f, Offset(head.x + facing * r * 0.44f, head.y + offsetY - r * 0.02f))
        }

        val inkStroke = cachedStroke(inkW)
        when (helmet.visual) {
            HelmetVisual.BARE_COIF -> {
                drawFace()
                drawArc(cloth, if (facing > 0) 115f else -65f, 190f, true, Offset(head.x - r, head.y - r * 1.05f), Size(r * 2f, r * 2.08f))
                if (activeDetailLevel >= QualityLevel.MEDIUM) {
                    drawArc(clothDk, if (facing > 0) 140f else -40f, 110f, true, Offset(head.x - r * 0.95f, head.y - r * 0.98f), Size(r * 1.9f, r * 1.96f))
                }
                drawArc(inkColor, if (facing > 0) 115f else -65f, 190f, false, Offset(head.x - r, head.y - r * 1.05f), Size(r * 2f, r * 2.08f), style = inkStroke)
            }
            HelmetVisual.PADDED_CAP -> {
                drawFace()
                drawArc(cloth, 145f, 250f, true, Offset(head.x - r * 1.04f, head.y - r * 1.12f), Size(r * 2.08f, r * 1.98f))
                if (activeDetailLevel >= QualityLevel.MEDIUM) {
                    for (qx in paddedCapQuilts) {
                        drawLine(inkColor.copy(alpha = 0.65f), Offset(head.x + r * qx, head.y - r * 1.04f), Offset(head.x + r * qx, head.y - r * 0.28f), strokeWidth = 1.9f)
                    }
                    drawLine(leatherDark, Offset(head.x - r * 0.35f, head.y + r * 0.16f), Offset(head.x - r * 0.12f, head.y + r * 0.88f), strokeWidth = 0.024f * ppu)
                }
                drawArc(inkColor, 145f, 250f, false, Offset(head.x - r * 1.04f, head.y - r * 1.12f), Size(r * 2.08f, r * 1.98f), style = inkStroke)
            }
            HelmetVisual.LEATHER_SPANGEN -> {
                drawFace(offsetY = r * 0.08f)
                drawArc(metalDk, 175f, 190f, true, Offset(head.x - r * 1.04f, head.y - r * 1.10f), Size(r * 2.08f, r * 1.98f))
                drawArc(metal, 200f, 140f, true, Offset(head.x - r * 0.94f, head.y - r * 1.02f), Size(r * 1.88f, r * 1.82f))
                drawLine(accent, Offset(head.x - r * 1.04f, head.y - r * 0.08f), Offset(head.x + r * 1.04f, head.y - r * 0.08f), strokeWidth = 0.036f * ppu)
                drawLine(accent, Offset(head.x, head.y - r * 1.10f), Offset(head.x, head.y - r * 0.08f), strokeWidth = 0.030f * ppu)
                for (rx in spangenRivets) {
                    drawRivet(Offset(head.x + r * rx, head.y - r * 0.08f), r * 0.075f, accent)
                }
                drawArc(inkColor, 175f, 190f, true, Offset(head.x - r * 1.04f, head.y - r * 1.10f), Size(r * 2.08f, r * 1.98f), style = inkStroke)
            }
            HelmetVisual.KETTLE_HELM -> {
                drawFace(offsetY = r * 0.10f)
                drawArc(metalDk, 180f, 180f, true, Offset(head.x - r * 1.04f, head.y - r * 1.12f), Size(r * 2.08f, r * 1.92f))
                drawArc(metal, if (facing > 0) 200f else 180f, 140f, true, Offset(head.x - r * 0.92f, head.y - r * 1.04f), Size(r * 1.84f, r * 1.76f))
                drawLine(metalHi, Offset(head.x + facing * r * 0.15f, head.y - r * 1.10f), Offset(head.x + facing * r * 0.42f, head.y - r * 0.14f), strokeWidth = 0.026f * ppu, cap = StrokeCap.Round)
                drawArc(inkColor, 180f, 180f, true, Offset(head.x - r * 1.04f, head.y - r * 1.12f), Size(r * 2.08f, r * 1.92f), style = inkStroke)
                // Beveled carinated steel brim + rivets
                drawLine(inkColor, Offset(head.x - r * 1.60f, head.y - r * 0.08f), Offset(head.x + r * 1.60f, head.y - r * 0.08f), strokeWidth = 0.078f * ppu + inkW * 1.3f, cap = StrokeCap.Round)
                drawLine(metalHi, Offset(head.x - r * 1.52f, head.y - r * 0.08f), Offset(head.x + r * 1.52f, head.y - r * 0.08f), strokeWidth = 0.056f * ppu, cap = StrokeCap.Round)
                drawRivet(Offset(head.x - r * 0.8f, head.y - r * 0.08f), r * 0.065f, accent)
                drawRivet(Offset(head.x + r * 0.8f, head.y - r * 0.08f), r * 0.065f, accent)
            }
            HelmetVisual.CHAPEL_DE_FER -> {
                // Draped mail aventail curtain under cheek & chin
                drawRect(mailBase, Offset(head.x - r * 0.96f, head.y + r * 0.08f), Size(r * 1.92f, r * 0.90f))
                drawMailGrid(head.x, head.y + r * 0.52f, r * 0.84f, r * 0.36f, 0.015f * ppu, cols = 6, rows = 3)
                drawRect(inkColor, Offset(head.x - r * 0.96f, head.y + r * 0.08f), Size(r * 1.92f, r * 0.90f), style = inkStroke)
                drawFace(offsetY = r * 0.10f, hasBeard = false)
                drawArc(metalDk, 180f, 180f, true, Offset(head.x - r * 1.08f, head.y - r * 1.24f), Size(r * 2.16f, r * 2.10f))
                drawArc(metal, 195f, 145f, true, Offset(head.x - r * 0.96f, head.y - r * 1.16f), Size(r * 1.92f, r * 1.94f))
                drawLine(metalHi, Offset(head.x, head.y - r * 1.22f), Offset(head.x + facing * r * 0.34f, head.y - r * 0.12f), strokeWidth = 0.032f * ppu, cap = StrokeCap.Round)
                drawArc(inkColor, 180f, 180f, true, Offset(head.x - r * 1.08f, head.y - r * 1.24f), Size(r * 2.16f, r * 2.10f), style = inkStroke)
                drawLine(inkColor, Offset(head.x - r * 1.66f, head.y - r * 0.08f), Offset(head.x + r * 1.66f, head.y - r * 0.08f), strokeWidth = 0.078f * ppu + inkW * 1.3f, cap = StrokeCap.Round)
                drawLine(accent, Offset(head.x - r * 1.56f, head.y - r * 0.08f), Offset(head.x + r * 1.56f, head.y - r * 0.08f), strokeWidth = 0.044f * ppu, cap = StrokeCap.Round)
            }
            HelmetVisual.NASAL_HELM -> {
                drawFace(offsetY = r * 0.08f)
                tmpPath.reset()
                tmpPath.moveTo(head.x - r * 1.06f, head.y - r * 0.04f)
                tmpPath.lineTo(head.x - facing * r * 0.12f, head.y - r * 1.52f)
                tmpPath.lineTo(head.x + r * 1.06f, head.y - r * 0.04f)
                tmpPath.close()
                drawPath(tmpPath, metalDk)
                drawLine(metal, Offset(head.x + facing * r * 0.18f, head.y - r * 1.10f), Offset(head.x + facing * r * 0.56f, head.y - r * 0.12f), strokeWidth = 0.088f * ppu, cap = StrokeCap.Round)
                drawLine(metalHi, Offset(head.x + facing * r * 0.08f, head.y - r * 1.30f), Offset(head.x + facing * r * 0.42f, head.y - r * 0.14f), strokeWidth = 0.028f * ppu, cap = StrokeCap.Round)
                drawLine(accent, Offset(head.x - r * 1.02f, head.y - r * 0.08f), Offset(head.x + r * 1.02f, head.y - r * 0.08f), strokeWidth = 0.036f * ppu)
                drawPath(tmpPath, inkColor, style = inkStroke)
                drawRivet(Offset(head.x - facing * r * 0.12f, head.y - r * 1.48f), r * 0.09f, accent)
                // Beveled nasal bar
                drawLine(inkColor, Offset(head.x + facing * r * 0.72f, head.y - r * 0.12f), Offset(head.x + facing * r * 0.80f, head.y + r * 0.58f), strokeWidth = 0.048f * ppu + inkW)
                drawLine(metalHi, Offset(head.x + facing * r * 0.72f, head.y - r * 0.12f), Offset(head.x + facing * r * 0.80f, head.y + r * 0.58f), strokeWidth = 0.034f * ppu)
            }
            HelmetVisual.BARBUTE -> {
                tmpPath.reset()
                tmpPath.moveTo(head.x - facing * r * 0.96f, head.y + r * 0.88f)
                tmpPath.lineTo(head.x - facing * r * 0.96f, head.y - r * 0.45f)
                tmpPath.quadraticTo(head.x, head.y - r * 1.40f, head.x + facing * r * 0.98f, head.y - r * 0.40f)
                tmpPath.lineTo(head.x + facing * r * 1.04f, head.y + r * 0.88f)
                tmpPath.close()
                drawPath(tmpPath, metal)
                drawLine(metalDk, Offset(head.x - facing * r * 0.62f, head.y - r * 0.72f), Offset(head.x - facing * r * 0.64f, head.y + r * 0.78f), strokeWidth = 0.082f * ppu, cap = StrokeCap.Round)
                drawLine(metalHi, Offset(head.x - facing * r * 0.25f, head.y - r * 0.98f), Offset(head.x + facing * r * 0.65f, head.y - r * 0.36f), strokeWidth = 0.036f * ppu, cap = StrokeCap.Round)
                drawPath(tmpPath, inkColor, style = inkStroke)
                // T-visor opening with shadowed eye depth
                drawLine(inkColor, Offset(head.x + facing * r * 0.14f, head.y - r * 0.10f), Offset(head.x + facing * r * 0.98f, head.y - r * 0.08f), strokeWidth = 0.060f * ppu)
                drawLine(inkColor, Offset(head.x + facing * r * 0.58f, head.y - r * 0.10f), Offset(head.x + facing * r * 0.58f, head.y + r * 0.82f), strokeWidth = 0.062f * ppu)
                drawLine(accent, Offset(head.x - facing * r * 0.88f, head.y - r * 0.10f), Offset(head.x + facing * r * 0.14f, head.y - r * 0.10f), strokeWidth = 0.022f * ppu)
                drawRivet(Offset(head.x - facing * r * 0.66f, head.y - r * 0.10f), r * 0.065f, accent)
            }
            HelmetVisual.GREAT_HELM, HelmetVisual.TEMPLAR_GREATHELM -> {
                tmpPath.reset()
                tmpPath.moveTo(head.x - r * 1.04f, head.y + r * 0.94f)
                tmpPath.lineTo(head.x - r * 1.04f, head.y - r * 0.86f)
                tmpPath.quadraticTo(head.x, head.y - r * 1.24f, head.x + r * 1.04f, head.y - r * 0.86f)
                tmpPath.lineTo(head.x + r * 1.04f, head.y + r * 0.94f)
                tmpPath.close()
                drawPath(tmpPath, metal)
                drawLine(metalDk, Offset(head.x - facing * r * 0.66f, head.y - r * 0.90f), Offset(head.x - facing * r * 0.66f, head.y + r * 0.86f), strokeWidth = 0.10f * ppu)
                drawLine(metalHi, Offset(head.x + facing * r * 0.24f, head.y - r * 1.04f), Offset(head.x + facing * r * 0.24f, head.y + r * 0.86f), strokeWidth = 0.044f * ppu)
                val crossCol = if (helmet.visual == HelmetVisual.TEMPLAR_GREATHELM) accent else metalDk
                drawLine(crossCol, Offset(head.x + facing * r * 0.42f, head.y - r * 1.12f), Offset(head.x + facing * r * 0.42f, head.y + r * 0.90f), strokeWidth = 0.052f * ppu)
                drawLine(crossCol, Offset(head.x - r * 1.00f, head.y - r * 0.12f), Offset(head.x + r * 1.00f, head.y - r * 0.12f), strokeWidth = 0.052f * ppu)
                drawRivet(Offset(head.x + facing * r * 0.42f, head.y - r * 0.68f), r * 0.068f, accent)
                drawRivet(Offset(head.x + facing * r * 0.42f, head.y + r * 0.72f), r * 0.068f, accent)
                drawPath(tmpPath, inkColor, style = inkStroke)
                drawLine(inkColor, Offset(head.x - facing * r * 0.08f, head.y - r * 0.12f), Offset(head.x + facing * r * 1.00f, head.y - r * 0.12f), strokeWidth = 0.050f * ppu)
                if (activeDetailLevel >= QualityLevel.MEDIUM) {
                    for (bx in greatHelmBreath) {
                        drawCircle(inkColor, r * 0.062f, Offset(head.x + facing * r * bx, head.y + r * 0.30f))
                        drawCircle(inkColor, r * 0.062f, Offset(head.x + facing * r * bx, head.y + r * 0.54f))
                    }
                }
            }
            HelmetVisual.SUGARLOAF -> {
                tmpPath.reset()
                tmpPath.moveTo(head.x - r * 1.02f, head.y + r * 0.90f)
                tmpPath.lineTo(head.x - r * 0.94f, head.y - r * 0.48f)
                tmpPath.lineTo(head.x + facing * r * 0.08f, head.y - r * 1.48f)
                tmpPath.lineTo(head.x + r * 0.98f, head.y - r * 0.44f)
                tmpPath.lineTo(head.x + r * 1.02f, head.y + r * 0.90f)
                tmpPath.close()
                drawPath(tmpPath, metal)
                if (activeDetailLevel >= QualityLevel.MEDIUM) {
                    drawLine(metalDk, Offset(head.x - facing * r * 0.62f, head.y - r * 0.45f), Offset(head.x - facing * r * 0.66f, head.y + r * 0.84f), strokeWidth = 0.09f * ppu)
                }
                drawLine(accent, Offset(head.x + facing * r * 0.12f, head.y - r * 1.38f), Offset(head.x + facing * r * 0.48f, head.y + r * 0.88f), strokeWidth = 0.044f * ppu)
                drawPath(tmpPath, inkColor, style = inkStroke)
                drawLine(inkColor, Offset(head.x + facing * r * 0.06f, head.y - r * 0.14f), Offset(head.x + facing * r * 0.98f, head.y - r * 0.10f), strokeWidth = 0.048f * ppu)
                if (activeDetailLevel >= QualityLevel.MEDIUM) {
                    for (bx in sugarloafBreath) {
                        drawCircle(inkColor, r * 0.062f, Offset(head.x + facing * r * bx, head.y + r * 0.36f))
                    }
                }
            }
            HelmetVisual.SALLET_OPEN, HelmetVisual.GOTHIC_SALLET -> {
                if (helmet.visual == HelmetVisual.GOTHIC_SALLET) {
                    // Articulated chin Bevor + falling buffe lame
                    tmpPath.reset()
                    tmpPath.moveTo(head.x - facing * r * 0.42f, head.y + r * 0.18f)
                    tmpPath.lineTo(head.x + facing * r * 1.22f, head.y + r * 0.14f)
                    tmpPath.lineTo(head.x + facing * r * 0.88f, head.y + r * 0.98f)
                    tmpPath.lineTo(head.x - facing * r * 0.46f, head.y + r * 0.98f)
                    tmpPath.close()
                    drawPath(tmpPath, metalDk)
                    if (activeDetailLevel >= QualityLevel.MEDIUM) {
                        drawLine(metal, Offset(head.x + facing * r * 0.55f, head.y + r * 0.22f), Offset(head.x + facing * r * 0.45f, head.y + r * 0.88f), strokeWidth = 0.045f * ppu)
                        drawLine(inkColor, Offset(head.x - facing * r * 0.40f, head.y + r * 0.54f), Offset(head.x + facing * r * 1.00f, head.y + r * 0.54f), strokeWidth = 1.8f)
                    }
                    drawPath(tmpPath, inkColor, style = inkStroke)
                    drawRivet(Offset(head.x - facing * r * 0.20f, head.y + r * 0.36f), r * 0.07f, accent)
                } else {
                    // Open-faced sallet needs the underlying head/face so the helmet rests on the soldier
                    drawFace(offsetY = r * 0.10f)
                }
                // Swept sallet skull with 3-lame lobster tail & medial comb ridge
                tmpPath.reset()
                tmpPath.moveTo(head.x - facing * r * 1.72f, head.y + r * 0.44f)
                tmpPath.lineTo(head.x - facing * r * 0.96f, head.y - r * 0.78f)
                tmpPath.quadraticTo(head.x, head.y - r * 1.32f, head.x + facing * r * 0.98f, head.y - r * 0.48f)
                tmpPath.lineTo(head.x + facing * r * 1.26f, head.y + r * 0.24f)
                tmpPath.lineTo(head.x + facing * r * 0.56f, head.y + r * 0.44f)
                tmpPath.close()
                drawPath(tmpPath, metal)
                if (activeDetailLevel >= QualityLevel.MEDIUM) {
                    drawLine(metalHi, Offset(head.x - facing * r * 0.40f, head.y - r * 0.86f), Offset(head.x + facing * r * 0.68f, head.y - r * 0.44f), strokeWidth = 0.036f * ppu, cap = StrokeCap.Round)
                    // Articulated lobster tail lame lines
                    drawLine(inkColor.copy(alpha = 0.75f), Offset(head.x - facing * r * 1.35f, head.y + r * 0.34f), Offset(head.x - facing * r * 0.82f, head.y - r * 0.12f), strokeWidth = 1.8f)
                    drawLine(inkColor.copy(alpha = 0.75f), Offset(head.x - facing * r * 1.05f, head.y + r * 0.32f), Offset(head.x - facing * r * 0.62f, head.y - r * 0.18f), strokeWidth = 1.8f)
                }
                drawPath(tmpPath, inkColor, style = inkStroke)
                drawLine(inkColor, Offset(head.x + facing * r * 0.18f, head.y - r * 0.06f), Offset(head.x + facing * r * 1.16f, head.y - r * 0.02f), strokeWidth = 0.044f * ppu, cap = StrokeCap.Square)
                if (activeDetailLevel >= QualityLevel.MEDIUM) {
                    if (helmet.visual == HelmetVisual.GOTHIC_SALLET) {
                        drawLine(accent, Offset(head.x - facing * r * 1.54f, head.y + r * 0.34f), Offset(head.x + facing * r * 0.52f, head.y + r * 0.34f), strokeWidth = 0.022f * ppu)
                    } else {
                        drawLine(accent, Offset(head.x - facing * r * 1.10f, head.y - r * 0.24f), Offset(head.x + facing * r * 1.00f, head.y - r * 0.24f), strokeWidth = 0.022f * ppu)
                    }
                }
            }
            HelmetVisual.EXECUTIONER_MASK -> {
                tmpPath.reset()
                tmpPath.moveTo(head.x - facing * r * 1.02f, head.y + r * 0.92f)
                tmpPath.lineTo(head.x - facing * r * 0.92f, head.y - r * 0.72f)
                tmpPath.quadraticTo(head.x, head.y - r * 1.42f, head.x + facing * r * 0.96f, head.y - r * 0.60f)
                tmpPath.lineTo(head.x + facing * r * 1.08f, head.y + r * 0.92f)
                tmpPath.close()
                drawPath(tmpPath, metal)
                if (activeDetailLevel >= QualityLevel.MEDIUM) {
                    drawLine(metalDk, Offset(head.x - facing * r * 0.62f, head.y - r * 0.68f), Offset(head.x - facing * r * 0.64f, head.y + r * 0.84f), strokeWidth = 0.09f * ppu)
                }
                drawPath(tmpPath, inkColor, style = inkStroke)
                drawLine(accent, Offset(head.x + facing * r * 0.18f, head.y - r * 0.12f), Offset(head.x + facing * r * 0.98f, head.y - r * 0.10f), strokeWidth = 0.056f * ppu)
                drawLine(inkColor, Offset(head.x + facing * r * 0.20f, head.y - r * 0.12f), Offset(head.x + facing * r * 0.94f, head.y - r * 0.10f), strokeWidth = 0.028f * ppu)
                if (activeDetailLevel >= QualityLevel.MEDIUM) {
                    for (ry in execMaskRivets) {
                        drawRivet(Offset(head.x + facing * r * 0.06f, head.y + r * ry), r * 0.08f, metalHi)
                    }
                }
            }
            HelmetVisual.KLAPPVISOR, HelmetVisual.HOUNDSKULL -> {
                // Detailed mail aventail + leather vervelle strip
                drawRect(mailBase, Offset(head.x - r * 0.94f, head.y + r * 0.34f), Size(r * 1.88f, r * 0.64f))
                drawMailGrid(head.x, head.y + r * 0.64f, r * 0.82f, r * 0.24f, 0.014f * ppu, cols = 6, rows = 2)
                drawRect(inkColor, Offset(head.x - r * 0.94f, head.y + r * 0.34f), Size(r * 1.88f, r * 0.64f), style = cachedStroke(inkW * 0.85f))

                val snout = if (helmet.visual == HelmetVisual.HOUNDSKULL) 1.74f else 1.46f
                tmpPath.reset()
                tmpPath.moveTo(head.x - facing * r * 0.96f, head.y + r * 0.62f)
                tmpPath.lineTo(head.x - facing * r * 0.86f, head.y - r * 0.88f)
                tmpPath.quadraticTo(head.x, head.y - r * 1.50f, head.x + facing * r * 0.92f, head.y - r * 0.46f)
                tmpPath.lineTo(head.x + facing * r * snout, head.y + r * 0.18f)
                tmpPath.lineTo(head.x + facing * r * 0.84f, head.y + r * 0.68f)
                tmpPath.close()
                drawPath(tmpPath, metal)
                if (activeDetailLevel >= QualityLevel.MEDIUM) {
                    drawLine(metalDk, Offset(head.x - facing * r * 0.56f, head.y - r * 0.86f), Offset(head.x - facing * r * 0.60f, head.y + r * 0.56f), strokeWidth = 0.082f * ppu)
                    drawLine(metalHi, Offset(head.x - facing * r * 0.18f, head.y - r * 0.98f), Offset(head.x + facing * r * (snout * 0.74f), head.y + r * 0.08f), strokeWidth = 0.036f * ppu, cap = StrokeCap.Round)
                }
                drawPath(tmpPath, inkColor, style = inkStroke)
                // Eye slit + snout breathing perforations + brass hinge pivot stud
                drawLine(inkColor, Offset(head.x + facing * r * 0.28f, head.y - r * 0.20f), Offset(head.x + facing * r * 1.24f, head.y - r * 0.06f), strokeWidth = 0.044f * ppu)
                if (activeDetailLevel >= QualityLevel.MEDIUM) {
                    for (vx in houndBreathX) {
                        drawCircle(inkColor, r * 0.048f, Offset(head.x + facing * r * vx, head.y + r * 0.22f))
                    }
                    drawRivet(Offset(head.x - facing * r * 0.16f, head.y - r * 0.06f), r * 0.13f, accent)
                }
            }
            HelmetVisual.ARMET, HelmetVisual.MAXIMILIAN -> {
                tmpPath.reset()
                tmpPath.moveTo(head.x - facing * r * 0.96f, head.y + r * 0.86f)
                tmpPath.lineTo(head.x - facing * r * 0.94f, head.y - r * 0.66f)
                tmpPath.quadraticTo(head.x, head.y - r * 1.38f, head.x + facing * r * 0.94f, head.y - r * 0.52f)
                tmpPath.lineTo(head.x + facing * r * 1.36f, head.y + r * 0.18f)
                tmpPath.lineTo(head.x + facing * r * 0.78f, head.y + r * 0.86f)
                tmpPath.close()
                drawPath(tmpPath, metal)
                if (activeDetailLevel >= QualityLevel.MEDIUM) {
                    drawLine(metalDk, Offset(head.x - facing * r * 0.58f, head.y - r * 0.72f), Offset(head.x - facing * r * 0.62f, head.y + r * 0.76f), strokeWidth = 0.088f * ppu)
                    if (helmet.visual == HelmetVisual.MAXIMILIAN) {
                        for (fx in maxFlutes) {
                            drawLine(metalHi, Offset(head.x + facing * r * fx, head.y - r * 1.04f), Offset(head.x + facing * r * (fx - 0.14f), head.y - r * 0.26f), strokeWidth = 0.020f * ppu, cap = StrokeCap.Round)
                        }
                        for (by in bellowsSlits) {
                            drawLine(inkColor, Offset(head.x + facing * r * 0.36f, head.y + r * by), Offset(head.x + facing * r * 1.18f, head.y + r * by), strokeWidth = 0.022f * ppu)
                        }
                    } else {
                        drawLine(metalHi, Offset(head.x - facing * r * 0.28f, head.y - r * 0.92f), Offset(head.x + facing * r * 0.70f, head.y - r * 0.38f), strokeWidth = 0.038f * ppu, cap = StrokeCap.Round)
                        drawLine(inkColor.copy(alpha = 0.55f), Offset(head.x + facing * r * 0.14f, head.y + r * 0.14f), Offset(head.x + facing * r * 0.08f, head.y + r * 0.84f), strokeWidth = 1.8f)
                    }
                }
                drawPath(tmpPath, inkColor, style = inkStroke)
                drawLine(inkColor, Offset(head.x + facing * r * 0.24f, head.y - r * 0.10f), Offset(head.x + facing * r * 1.24f, head.y - r * 0.04f), strokeWidth = 0.046f * ppu)
                // Back-of-head ornamental rondel disc + hinge rivet
                drawRivet(Offset(head.x - facing * r * 0.82f, head.y + r * 0.18f), r * 0.17f, accent)
                drawRivet(Offset(head.x - facing * r * 0.12f, head.y + r * 0.06f), r * 0.14f, accent)
            }
            HelmetVisual.CROWNED_JOUST -> {
                // Royal gilded heraldic crest wing
                tmpPath.reset()
                tmpPath.moveTo(head.x - facing * r * 0.45f, head.y - r * 0.82f)
                tmpPath.lineTo(head.x - facing * r * 1.54f, head.y - r * 1.76f)
                tmpPath.lineTo(head.x - facing * r * 1.24f, head.y - r * 1.12f)
                tmpPath.lineTo(head.x - facing * r * 1.44f, head.y - r * 0.94f)
                tmpPath.lineTo(head.x - facing * r * 0.92f, head.y - r * 0.72f)
                tmpPath.close()
                drawPath(tmpPath, accent)
                drawPath(tmpPath, inkColor, style = cachedStroke(inkW * 0.8f))

                tmpPath.reset()
                tmpPath.moveTo(head.x - facing * r * 1.00f, head.y + r * 0.92f)
                tmpPath.lineTo(head.x - facing * r * 0.98f, head.y - r * 0.68f)
                tmpPath.quadraticTo(head.x, head.y - r * 1.40f, head.x + facing * r * 0.98f, head.y - r * 0.56f)
                tmpPath.lineTo(head.x + facing * r * 1.40f, head.y + r * 0.12f)
                tmpPath.lineTo(head.x + facing * r * 0.86f, head.y + r * 0.92f)
                tmpPath.close()
                drawPath(tmpPath, metal)
                drawLine(metalDk, Offset(head.x - facing * r * 0.62f, head.y - r * 0.72f), Offset(head.x - facing * r * 0.66f, head.y + r * 0.82f), strokeWidth = 0.088f * ppu)
                drawLine(accent, Offset(head.x + facing * r * 0.12f, head.y - r * 1.12f), Offset(head.x + facing * r * 0.72f, head.y + r * 0.86f), strokeWidth = 0.044f * ppu)
                drawPath(tmpPath, inkColor, style = inkStroke)
                drawLine(inkColor, Offset(head.x + facing * r * 0.24f, head.y - r * 0.12f), Offset(head.x + facing * r * 1.26f, head.y - r * 0.06f), strokeWidth = 0.046f * ppu)

                // Sculpted 3-point royal gold coronet
                tmpPath.reset()
                tmpPath.moveTo(head.x - r * 0.92f, head.y - r * 0.56f)
                tmpPath.lineTo(head.x - r * 0.88f, head.y - r * 1.18f)
                tmpPath.lineTo(head.x - r * 0.40f, head.y - r * 0.82f)
                tmpPath.lineTo(head.x, head.y - r * 1.32f)
                tmpPath.lineTo(head.x + r * 0.40f, head.y - r * 0.82f)
                tmpPath.lineTo(head.x + r * 0.88f, head.y - r * 1.18f)
                tmpPath.lineTo(head.x + r * 0.92f, head.y - r * 0.56f)
                tmpPath.close()
                drawPath(tmpPath, accent)
                drawPath(tmpPath, inkColor, style = cachedStroke(inkW * 0.7f))
                drawCircle(Color(0xFFD92118), r * 0.075f, Offset(head.x, head.y - r * 0.78f))
            }
        }

        if (isWounded) {
            drawLine(
                Color(0xFF9C1611),
                Offset(head.x + facing * r * 0.25f, head.y - r * 0.18f),
                Offset(head.x + facing * r * 0.12f, head.y + r * 0.62f),
                strokeWidth = 0.028f * ppu,
                cap = StrokeCap.Round,
            )
        }
    }

    // ---- Compact Armory Card Preview Icons ----

    fun DrawScope.drawHelmetIcon(helmet: HelmetPiece) {
        val ppu = size.minDimension * 1.55f
        val head = Offset(size.width * 0.52f, size.height * 0.58f)
        drawDetailedHelmet(
            head = head,
            facing = 1f,
            helmet = helmet,
            overrideMetalHex = null,
            ppu = ppu,
            inkW = (size.minDimension * 0.042f).coerceIn(1.6f, 3.2f),
            isFlashing = false,
            isWounded = false,
            isPlayer = true,
            isBoss = helmet.visual == HelmetVisual.CROWNED_JOUST,
        )
    }

    fun DrawScope.drawChestplateIcon(chestplate: ChestplatePiece) {
        val ppu = size.minDimension * 1.18f
        val pelvis = Offset(size.width * 0.5f, size.height * 0.78f)
        val chest = Offset(size.width * 0.5f, size.height * 0.28f)
        drawDetailedTorso(
            pelvis = pelvis,
            chest = chest,
            facing = 1f,
            chestplate = chestplate,
            overrideTunicHex = null,
            overrideMetalHex = null,
            isFlashing = false,
            ppu = ppu,
            inkW = (size.minDimension * 0.040f).coerceIn(1.6f, 3.0f),
        )
    }

    fun DrawScope.drawLeggingsIcon(leggings: LeggingsPiece) {
        val ppu = size.minDimension * 0.92f
        val hip = Offset(size.width * 0.44f, size.height * 0.16f)
        val knee = Offset(size.width * 0.55f, size.height * 0.50f)
        val foot = Offset(size.width * 0.50f, size.height * 0.84f)
        drawDetailedLeg(
            hip = hip,
            knee = knee,
            foot = foot,
            facing = 1f,
            leggings = leggings,
            footings = FootingsPiece.LEATHER_TURNSHOES,
            isBackLeg = false,
            ppu = ppu,
            inkW = (size.minDimension * 0.038f).coerceIn(1.6f, 2.8f),
        )
    }

    fun DrawScope.drawFootingsIcon(footings: FootingsPiece) {
        val ppu = size.minDimension * 2.15f
        val foot = Offset(size.width * 0.36f, size.height * 0.58f)
        drawDetailedFootings(
            foot = foot,
            facing = 1f,
            footings = footings,
            isBackLeg = false,
            ppu = ppu,
            inkW = (size.minDimension * 0.045f).coerceIn(1.6f, 3.0f),
        )
    }
}
