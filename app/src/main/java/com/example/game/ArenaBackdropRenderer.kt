package com.example.game

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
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
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Ultra-detailed coded 3D one-point perspective medieval tournament yard.
 * Uses offscreen ImageBitmap caching for the static sky/citadel/mountain/pine panorama
 * and zero-allocation Path/Brush reuse for dynamic perspective layers.
 */
internal object ArenaBackdropRenderer {
    private val inkColor = Color(0xFF141110)
    private val woodDark = Color(0xFF39291B)
    private val woodMid = Color(0xFF5A422D)
    private val woodHi = Color(0xFF836544)
    private val standWoodDark = Color(0xFF2E2218)
    private val standWoodMid = Color(0xFF4B3726)
    private val standWoodHi = Color(0xFF6B4F37)
    private val roofCol = Color(0xFF211B16)
    private val ironCol = Color(0xFF221F1E)
    private val goldTrim = Color(0xFFD6AE5A)
    private val crimsonBanner = Color(0xFF7D2520)
    private val navyBanner = Color(0xFF283E58)

    private val clothColors = arrayOf(
        Color(0xFF7D2520),
        Color(0xFF2A3E57),
        Color(0xFF334B36),
        Color(0xFF5D462E),
        Color(0xFF4A2B45),
    )

    private val tentLocalX = floatArrayOf(-5.4f, -2.35f, -4.0f, 2.35f, 4.05f, 5.55f)
    private val tentMainColors = arrayOf(
        Color(0xFF752620),
        Color(0xFF263B54),
        Color(0xFF2F4A37),
        Color(0xFF752620),
        Color(0xFF492946),
        Color(0xFF752620),
    )
    private val tentStripeColors = arrayOf(
        Color(0xFFCBBBA0),
        Color(0xFFCBBBA0),
        Color(0xFFCBB78E),
        Color(0xFFCBB78E),
        Color(0xFFD6AE5A),
        Color(0xFFCBBBA0),
    )
    private val tentGoreOffsets = floatArrayOf(-0.26f, 0f, 0.26f)

    private val depthSteps = floatArrayOf(0.0f, 0.08f, 0.18f, 0.30f, 0.44f, 0.59f, 0.76f, 0.92f, 1.0f)
    private val puddleX = floatArrayOf(-2.8f, 1.95f, -0.65f, 3.6f)
    private val puddleU = floatArrayOf(0.35f, 0.55f, 0.78f, 0.42f)
    private val chalkTicks = floatArrayOf(-2.15f, -1.0f, 1.0f, 2.15f)
    private val barrelPositions = floatArrayOf(-3.8f, -3.42f, 3.65f)
    private val sideFlags = floatArrayOf(-3.35f, 3.35f)
    private val torchSides = floatArrayOf(-0.46f, 0.46f)
    private val royalBoxIds = intArrayOf(
        BackgroundCrowdRenderer.ID_HALBERDIER,
        BackgroundCrowdRenderer.ID_HERALD,
        BackgroundCrowdRenderer.ID_NOBLE_LADY,
        BackgroundCrowdRenderer.ID_QUEEN,
        BackgroundCrowdRenderer.ID_KING,
        BackgroundCrowdRenderer.ID_BISHOP,
        BackgroundCrowdRenderer.ID_DUKE,
        BackgroundCrowdRenderer.ID_KNIGHT,
        BackgroundCrowdRenderer.ID_HALBERDIER,
    )
    private val fenceCrowdX = floatArrayOf(-5.55f, -4.35f, -3.05f, -2.05f, -1.32f, 1.32f, 2.72f, 3.45f, 4.58f, 5.65f)
    private val fenceCrowdIds = intArrayOf(
        BackgroundCrowdRenderer.ID_HALBERDIER,
        BackgroundCrowdRenderer.ID_YEOMAN,
        BackgroundCrowdRenderer.ID_MERCHANT,
        BackgroundCrowdRenderer.ID_NOBLE_LADY,
        BackgroundCrowdRenderer.ID_HERALD,
        BackgroundCrowdRenderer.ID_HALBERDIER,
        BackgroundCrowdRenderer.ID_KNIGHT,
        BackgroundCrowdRenderer.ID_SQUIRE,
        BackgroundCrowdRenderer.ID_BLACKSMITH,
        BackgroundCrowdRenderer.ID_HALBERDIER,
    )

    // Reusable paths & scratch arrays (DrawScope runs on UI thread; zero GC pressure per frame)
    private val tmpPath = Path()
    private val offscreenDrawScope = CanvasDrawScope()

    private const val SIDE_SAMPLES = 5
    private val postBx = FloatArray(SIDE_SAMPLES)
    private val postBy = FloatArray(SIDE_SAMPLES)
    private val postTopY = FloatArray(SIDE_SAMPLES)
    private val postW = FloatArray(SIDE_SAMPLES)
    private val postRailH = FloatArray(SIDE_SAMPLES)
    private val postDepth = FloatArray(SIDE_SAMPLES)

    // Cached offscreen sky+mountains+pines+castle+tents panoramic strip (keyed ONLY by viewport & Low/High flag)
    private var cachedBackdrop: ImageBitmap? = null
    private var cachedW = -1
    private var cachedH = -1
    private var cachedBackdropLow = false
    private var cachedBaseHorizonY = 0f
    private var cachedBasePpu = 1f
    private var cachedPadPx = 0

    // Cached brushes keyed by Y coordinates with generous tolerances to prevent per-frame Shader churn
    private var mudBrush: Brush? = null
    private var mudBrushTop = Float.NaN
    private var mudBrushBot = Float.NaN

    private var fenceShadowBrush: Brush? = null
    private var fenceShadowTop = Float.NaN
    private var fenceShadowPpu = Float.NaN

    private var fgVignetteBrush: Brush? = null
    private var fgVignetteH = Float.NaN

    private var skyHazeBrush: Brush? = null
    private var skyHazeHorizon = Float.NaN
    private var skyHazePpu = Float.NaN

    private val strokeBanner = Stroke(1.4f, join = StrokeJoin.Round)
    private var cachedOuterRingW = -1f
    private var cachedOuterRingStroke = Stroke(2.2f)
    private var cachedInnerRingW = -1f
    private var cachedInnerRingStroke = Stroke(3.6f)
    private val strokeFenceBanner = Stroke(1.8f, join = StrokeJoin.Round)
    private val strokeBird = Stroke(width = 1.9f, cap = StrokeCap.Round)
    private val cornerBarrel = CornerRadius(6f, 6f)

    private fun ensureSkyBackdrop(
        w: Float,
        h: Float,
        isLowDetail: Boolean,
    ): ImageBitmap {
        val wI = w.roundToInt().coerceAtLeast(1)
        val hI = h.roundToInt().coerceAtLeast(1)
        val existing = cachedBackdrop
        if (existing != null && wI == cachedW && hI == cachedH && isLowDetail == cachedBackdropLow) {
            return existing
        }

        val isPortrait = h > w
        val basePpu = min(w / 8.8f, h / (if (isPortrait) 5.6f else 4.6f)).coerceAtLeast(32f)
        val baseHorizonY = h * (if (isPortrait) 0.56f else 0.58f)
        val padPx = if (isLowDetail) {
            (basePpu * 1.4f).roundToInt().coerceIn(80, 320)
        } else {
            (basePpu * 1.9f).roundToInt().coerceIn(140, 640)
        }
        val bmpW = (wI + padPx * 2).coerceAtLeast(64)
        val bmpH = (baseHorizonY + 48f).roundToInt().coerceIn(64, hI)

        val bmp = ImageBitmap(bmpW, bmpH, ImageBitmapConfig.Argb8888)
        val canvas = Canvas(bmp)
        offscreenDrawScope.draw(
            density = Density(1f, 1f),
            layoutDirection = LayoutDirection.Ltr,
            canvas = canvas,
            size = Size(bmpW.toFloat(), bmpH.toFloat()),
        ) {
            if (isLowDetail) {
                bakeLowSkyAndCitadel(
                    totalW = bmpW.toFloat(),
                    viewW = w,
                    padPx = padPx.toFloat(),
                    horizonY = baseHorizonY,
                    ppu = basePpu,
                )
            } else {
                bakeStaticSkyAndCitadel(
                    totalW = bmpW.toFloat(),
                    viewW = w,
                    h = h,
                    padPx = padPx.toFloat(),
                    horizonY = baseHorizonY,
                    ppu = basePpu,
                )
            }
        }

        cachedBackdrop = bmp
        cachedW = wI
        cachedH = hI
        cachedBackdropLow = isLowDetail
        cachedBaseHorizonY = baseHorizonY
        cachedBasePpu = basePpu
        cachedPadPx = padPx
        return bmp
    }

    private fun DrawScope.bakeLowSkyAndCitadel(
        totalW: Float,
        viewW: Float,
        padPx: Float,
        horizonY: Float,
        ppu: Float,
    ) {
        val vpX = padPx + viewW * 0.5f
        // Clean 3-band dusk sky + simple mountain ridge + clean castle silhouette (zero clouds/rays/trees/masonry)
        drawRect(Color(0xFF1C2127), Offset.Zero, Size(totalW, horizonY * 0.42f))
        drawRect(Color(0xFF3E454A), Offset(0f, horizonY * 0.40f), Size(totalW, horizonY * 0.34f))
        drawRect(Color(0xFF837866), Offset(0f, horizonY * 0.72f), Size(totalW, horizonY * 0.28f + 48f))

        tmpPath.reset()
        tmpPath.moveTo(0f, horizonY + 16f)
        tmpPath.lineTo(0f, horizonY - 0.85f * ppu)
        tmpPath.lineTo(padPx + viewW * 0.24f, horizonY - 1.55f * ppu)
        tmpPath.lineTo(padPx + viewW * 0.52f, horizonY - 1.10f * ppu)
        tmpPath.lineTo(padPx + viewW * 0.78f, horizonY - 1.65f * ppu)
        tmpPath.lineTo(totalW, horizonY - 1.20f * ppu)
        tmpPath.lineTo(totalW, horizonY + 16f)
        tmpPath.close()
        drawPath(tmpPath, Color(0xFF5A5850))

        drawRect(Color(0xFF42433B), Offset(0f, horizonY - 0.52f * ppu), Size(totalW, 0.54f * ppu + 24f))

        val baseY = horizonY + 8f
        val stoneMid = Color(0xFF4A453E)
        val stoneDark = Color(0xFF34302B)
        val slateRoof = Color(0xFF25272B)
        val wallHalfW = 4.6f * ppu
        val wallH = 1.05f * ppu
        drawRect(stoneMid, Offset(vpX - wallHalfW, baseY - wallH), Size(wallHalfW * 2f, wallH + 16f))
        // Gatehouse + twin towers
        drawRect(stoneDark, Offset(vpX - 0.65f * ppu, baseY - 1.55f * ppu), Size(1.30f * ppu, 1.55f * ppu + 16f))
        for (side in sideFlags) {
            val tx = vpX + side * ppu
            val tw = 0.96f * ppu
            val th = 1.95f * ppu
            drawRect(stoneDark, Offset(tx - tw * 0.5f, baseY - th), Size(tw, th + 16f))
            tmpPath.reset()
            tmpPath.moveTo(tx - tw * 0.65f, baseY - th)
            tmpPath.lineTo(tx, baseY - th - 0.88f * ppu)
            tmpPath.lineTo(tx + tw * 0.65f, baseY - th)
            tmpPath.close()
            drawPath(tmpPath, slateRoof)
        }
    }

    private fun DrawScope.bakeStaticSkyAndCitadel(
        totalW: Float,
        viewW: Float,
        h: Float,
        padPx: Float,
        horizonY: Float,
        ppu: Float,
    ) {
        val vpX = padPx + viewW * 0.5f

        // 1. Stormy medieval dusk-overcast sky gradient fading to misty golden ochre
        drawRect(
            brush = Brush.verticalGradient(
                colorStops = arrayOf(
                    0.00f to Color(0xFF1C2127),
                    0.22f to Color(0xFF2F373E),
                    0.48f to Color(0xFF535857),
                    0.74f to Color(0xFF837B6A),
                    0.91f to Color(0xFFA8997E),
                    1.00f to Color(0xFFC2B192),
                ),
                startY = 0f,
                endY = horizonY + 24f,
            ),
            topLeft = Offset.Zero,
            size = Size(totalW, horizonY + 28f),
        )

        // 2. Diffused sun disc + radial halo behind broken clouds
        val sunCenter = Offset(padPx + viewW * 0.22f, h * 0.19f)
        val sunR = max(viewW, h) * 0.36f
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color(0x66F8EBD0), Color(0x2AE2CFA6), Color(0x0CCEB98E), Color.Transparent),
                center = sunCenter,
                radius = sunR,
            ),
            radius = sunR,
            center = sunCenter,
        )
        drawCircle(Color(0x55FFF4DA), max(18f, 0.26f * ppu), sunCenter)

        // 3. Layered overcast cloud banks with warm sunlit under-edges
        for (i in 0 until 8) {
            val drift = padPx * 0.2f + i * (totalW / 7.5f) - 120f
            val cy = h * (0.07f + (i % 4) * 0.068f)
            val cw = viewW * (0.28f + (i % 3) * 0.12f)
            val ch = h * (0.036f + (i % 2) * 0.022f)
            val topTint = if (i % 2 == 0) Color(0x2622272D) else Color(0x1E1A1E24)
            val rimTint = if (i % 2 == 0) Color(0x2ADAC9A7) else Color(0x1FC4B497)
            drawOval(topTint, Offset(drift, cy - ch * 0.55f), Size(cw, ch))
            drawOval(topTint, Offset(drift + cw * 0.24f, cy - ch * 0.85f), Size(cw * 0.54f, ch * 0.9f))
            drawOval(rimTint, Offset(drift + cw * 0.10f, cy + ch * 0.10f), Size(cw * 0.78f, ch * 0.52f))
        }

        // 4. Diagonal atmospheric god-rays slicing down from the sun break
        val rayBrush = Brush.verticalGradient(
            colors = listOf(Color(0x16F5E7C6), Color(0x0CDCC89E), Color.Transparent),
            startY = 0f,
            endY = horizonY,
        )
        for (r in 0 until 4) {
            val rayX0 = sunCenter.x + (r - 1.2f) * viewW * 0.075f
            val rayW = viewW * (0.055f + (r % 2) * 0.035f)
            val rayEndX = rayX0 + viewW * 0.30f + r * viewW * 0.04f
            tmpPath.reset()
            tmpPath.moveTo(rayX0, 0f)
            tmpPath.lineTo(rayX0 + rayW, 0f)
            tmpPath.lineTo(rayEndX + rayW * 2.1f, horizonY + 12f)
            tmpPath.lineTo(rayEndX, horizonY + 12f)
            tmpPath.close()
            drawPath(tmpPath, rayBrush)
        }

        // 5. Far misty mountain range with atmospheric haze veil
        tmpPath.reset()
        tmpPath.moveTo(-40f, horizonY + 16f)
        tmpPath.lineTo(-40f, horizonY - 0.95f * ppu)
        tmpPath.lineTo(padPx + viewW * 0.10f, horizonY - 1.72f * ppu)
        tmpPath.lineTo(padPx + viewW * 0.25f, horizonY - 1.18f * ppu)
        tmpPath.lineTo(padPx + viewW * 0.39f, horizonY - 1.94f * ppu)
        tmpPath.lineTo(padPx + viewW * 0.56f, horizonY - 1.24f * ppu)
        tmpPath.lineTo(padPx + viewW * 0.73f, horizonY - 2.02f * ppu)
        tmpPath.lineTo(padPx + viewW * 0.90f, horizonY - 1.38f * ppu)
        tmpPath.lineTo(totalW + 40f, horizonY - 1.70f * ppu)
        tmpPath.lineTo(totalW + 40f, horizonY + 16f)
        tmpPath.close()
        drawPath(tmpPath, Color(0xFF6B6860))

        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(Color.Transparent, Color(0x52B0A28A)),
                startY = horizonY - 2.1f * ppu,
                endY = horizonY,
            ),
            topLeft = Offset(0f, horizonY - 2.1f * ppu),
            size = Size(totalW, 2.1f * ppu),
        )

        // 6. Rolling mid hills + dense medieval conifer pine treeline
        tmpPath.reset()
        tmpPath.moveTo(-40f, horizonY + 14f)
        tmpPath.lineTo(-40f, horizonY - 0.56f * ppu)
        tmpPath.quadraticTo(padPx + viewW * 0.16f, horizonY - 1.18f * ppu, padPx + viewW * 0.38f, horizonY - 0.58f * ppu)
        tmpPath.quadraticTo(padPx + viewW * 0.64f, horizonY - 1.10f * ppu, padPx + viewW * 0.86f, horizonY - 0.62f * ppu)
        tmpPath.quadraticTo(padPx + viewW * 1.06f, horizonY - 0.90f * ppu, totalW + 40f, horizonY - 0.50f * ppu)
        tmpPath.lineTo(totalW + 40f, horizonY + 14f)
        tmpPath.close()
        drawPath(tmpPath, Color(0xFF47483F))

        val treeBaseY = horizonY + 2f
        for (i in -18..18) {
            if (abs(i) < 5) continue
            val tx = vpX + i * 0.48f * ppu
            if (tx !in -80f..(totalW + 80f)) continue
            val seed = abs((i * 37 + 13) % 7)
            val th = (0.48f + seed * 0.085f) * ppu
            val tw = th * 0.38f
            val treeCol = if (seed % 2 == 0) Color(0xFF2B3128) else Color(0xFF353B30)
            for (tier in 0..2) {
                val yBot = treeBaseY - tier * th * 0.24f
                val yTop = yBot - th * (0.50f - tier * 0.08f)
                val hw = tw * (1.0f - tier * 0.22f)
                tmpPath.reset()
                tmpPath.moveTo(tx - hw, yBot)
                tmpPath.lineTo(tx, yTop)
                tmpPath.lineTo(tx + hw, yBot)
                tmpPath.close()
                drawPath(tmpPath, treeCol)
            }
        }

        // 7. Grand Medieval Castle Citadel, Cathedral Spire & Gatehouse
        val cx = vpX
        val stoneMid = Color(0xFF4D4841)
        val stoneDark = Color(0xFF34302B)
        val stoneLight = Color(0xFF6B6357)
        val slateRoof = Color(0xFF25272B)
        val baseY = horizonY + 6f

        val wallHalfW = 4.9f * ppu
        val wallH = 1.12f * ppu
        drawRect(stoneMid, Offset(cx - wallHalfW, baseY - wallH), Size(wallHalfW * 2f, wallH))
        drawRect(stoneLight, Offset(cx - wallHalfW, baseY - wallH), Size(wallHalfW * 2f, 0.09f * ppu))
        for (cRow in 1..4) {
            val ry = baseY - wallH + cRow * (wallH * 0.22f)
            drawLine(stoneDark.copy(alpha = 0.55f), Offset(cx - wallHalfW, ry), Offset(cx + wallHalfW, ry), strokeWidth = 1.4f)
            var sx = cx - wallHalfW + (cRow % 2) * 0.22f * ppu
            while (sx < cx + wallHalfW) {
                drawLine(stoneDark.copy(alpha = 0.38f), Offset(sx, ry), Offset(sx, ry + wallH * 0.22f), strokeWidth = 1.1f)
                sx += 0.44f * ppu
            }
        }
        var mx = cx - wallHalfW
        while (mx < cx + wallHalfW - 0.14f * ppu) {
            drawRect(stoneDark, Offset(mx, baseY - wallH + 0.09f * ppu), Size(0.08f * ppu, 0.09f * ppu))
            drawRect(stoneMid, Offset(mx, baseY - wallH - 0.16f * ppu), Size(0.20f * ppu, 0.16f * ppu))
            drawRect(stoneLight.copy(alpha = 0.7f), Offset(mx, baseY - wallH - 0.16f * ppu), Size(0.20f * ppu, 0.04f * ppu))
            mx += 0.36f * ppu
        }

        // Soaring Gothic Cathedral Spire
        val spireX = cx - 1.05f * ppu
        val spireBaseY = baseY - wallH
        drawRect(stoneDark, Offset(spireX - 0.30f * ppu, spireBaseY - 0.96f * ppu), Size(0.60f * ppu, 0.96f * ppu))
        drawRect(stoneMid, Offset(spireX - 0.05f * ppu, spireBaseY - 0.96f * ppu), Size(0.28f * ppu, 0.96f * ppu))
        drawLine(stoneDark, Offset(spireX - 0.56f * ppu, spireBaseY), Offset(spireX - 0.30f * ppu, spireBaseY - 0.56f * ppu), strokeWidth = 0.08f * ppu)
        drawLine(stoneDark, Offset(spireX + 0.56f * ppu, spireBaseY), Offset(spireX + 0.30f * ppu, spireBaseY - 0.56f * ppu), strokeWidth = 0.08f * ppu)
        drawCircle(Color(0xFF1A1614), 0.13f * ppu, Offset(spireX, spireBaseY - 0.52f * ppu))
        drawCircle(Color(0xAA8D562E), 0.10f * ppu, Offset(spireX, spireBaseY - 0.52f * ppu))
        drawCircle(Color(0xCCF2BE68), 0.055f * ppu, Offset(spireX, spireBaseY - 0.52f * ppu))
        tmpPath.reset()
        tmpPath.moveTo(spireX - 0.34f * ppu, spireBaseY - 0.96f * ppu)
        tmpPath.lineTo(spireX, spireBaseY - 2.28f * ppu)
        tmpPath.lineTo(spireX + 0.34f * ppu, spireBaseY - 0.96f * ppu)
        tmpPath.close()
        drawPath(tmpPath, slateRoof)
        drawLine(inkColor, Offset(spireX, spireBaseY - 2.28f * ppu), Offset(spireX, spireBaseY - 2.52f * ppu), strokeWidth = 2.4f)
        drawLine(inkColor, Offset(spireX - 0.07f * ppu, spireBaseY - 2.42f * ppu), Offset(spireX + 0.07f * ppu, spireBaseY - 2.42f * ppu), strokeWidth = 2.2f)

        // Secondary high watchtower
        val watchX = cx + 1.48f * ppu
        drawRect(stoneDark, Offset(watchX - 0.24f * ppu, spireBaseY - 1.18f * ppu), Size(0.48f * ppu, 1.18f * ppu))
        tmpPath.reset()
        tmpPath.moveTo(watchX - 0.30f * ppu, spireBaseY - 1.18f * ppu)
        tmpPath.lineTo(watchX, spireBaseY - 1.82f * ppu)
        tmpPath.lineTo(watchX + 0.30f * ppu, spireBaseY - 1.18f * ppu)
        tmpPath.close()
        drawPath(tmpPath, slateRoof)

        // Central arched fortified gatehouse + raised portcullis
        val gateW = 1.38f * ppu
        val gateH = 1.66f * ppu
        drawRect(stoneDark, Offset(cx - gateW * 0.5f, baseY - gateH), Size(gateW, gateH))
        drawRect(stoneMid, Offset(cx - gateW * 0.16f, baseY - gateH), Size(gateW * 0.62f, gateH))
        drawRect(stoneLight, Offset(cx - gateW * 0.52f, baseY - gateH), Size(gateW * 1.04f, 0.11f * ppu))
        for (gm in -2..2) {
            drawRect(stoneMid, Offset(cx + gm * 0.26f * ppu - 0.09f * ppu, baseY - gateH - 0.15f * ppu), Size(0.18f * ppu, 0.15f * ppu))
        }
        val archW = 0.62f * ppu
        val archH = 0.84f * ppu
        tmpPath.reset()
        tmpPath.moveTo(cx - archW * 0.5f, baseY)
        tmpPath.lineTo(cx - archW * 0.5f, baseY - archH * 0.55f)
        tmpPath.quadraticTo(cx, baseY - archH * 1.22f, cx + archW * 0.5f, baseY - archH * 0.55f)
        tmpPath.lineTo(cx + archW * 0.5f, baseY)
        tmpPath.close()
        drawPath(tmpPath, Color(0xFF171412))
        for (bar in -2..2) {
            val bx = cx + bar * 0.105f * ppu
            drawLine(Color(0xFF3E3B38), Offset(bx, baseY - archH * 0.88f), Offset(bx, baseY - archH * 0.34f), strokeWidth = 2f)
        }
        drawLine(Color(0xFF3E3B38), Offset(cx - archW * 0.44f, baseY - archH * 0.60f), Offset(cx + archW * 0.44f, baseY - archH * 0.60f), strokeWidth = 2f)

        // Twin flanking keep towers with conical roofs
        for (side in sideFlags) {
            val tx = cx + side * ppu
            val tw = 1.04f * ppu
            val th = 2.08f * ppu
            drawRect(stoneDark, Offset(tx - tw * 0.5f, baseY - th), Size(tw, th))
            drawRect(stoneMid, Offset(tx - tw * 0.14f, baseY - th), Size(tw * 0.48f, th))
            drawRect(stoneLight.copy(alpha = 0.7f), Offset(tx + tw * 0.05f, baseY - th), Size(tw * 0.18f, th))
            drawRect(stoneLight, Offset(tx - tw * 0.56f, baseY - th), Size(tw * 1.12f, 0.14f * ppu))
            tmpPath.reset()
            tmpPath.moveTo(tx - tw * 0.68f, baseY - th)
            tmpPath.lineTo(tx, baseY - th - 0.96f * ppu)
            tmpPath.lineTo(tx + tw * 0.68f, baseY - th)
            tmpPath.close()
            drawPath(tmpPath, slateRoof)
            for (sh in 1..4) {
                val frac = sh / 5f
                val ry = baseY - th - 0.96f * ppu * frac
                val hw = tw * 0.68f * (1f - frac)
                drawLine(Color(0xFF18191D), Offset(tx - hw, ry), Offset(tx + hw, ry), strokeWidth = 1.4f)
            }
            drawRect(Color(0xFF151210), Offset(tx - 0.032f * ppu, baseY - th * 0.78f), Size(0.064f * ppu, 0.28f * ppu))
            drawRect(Color(0xCCDA923E), Offset(tx - 0.055f * ppu, baseY - th * 0.46f), Size(0.11f * ppu, 0.20f * ppu))
            val poleTop = baseY - th - 1.40f * ppu
            drawLine(inkColor, Offset(tx, baseY - th - 0.96f * ppu), Offset(tx, poleTop), strokeWidth = 2.4f)
        }

        // 8. Striped medieval tournament pavilion village behind the lists
        for (idx in tentLocalX.indices) {
            val localX = tentLocalX[idx]
            val mainCol = tentMainColors[idx]
            val stripeCol = tentStripeColors[idx]
            val tx = vpX + localX * ppu
            val tentW = (0.98f + (idx % 2) * 0.16f) * ppu
            val tentH = (0.82f + (idx % 3) * 0.12f) * ppu
            val wallTopY = baseY - tentH * 0.44f
            drawLine(inkColor.copy(alpha = 0.42f), Offset(tx - tentW * 0.42f, wallTopY), Offset(tx - tentW * 0.68f, baseY), strokeWidth = 1.3f)
            drawLine(inkColor.copy(alpha = 0.42f), Offset(tx + tentW * 0.42f, wallTopY), Offset(tx + tentW * 0.68f, baseY), strokeWidth = 1.3f)
            tmpPath.reset()
            tmpPath.moveTo(tx - tentW * 0.48f, baseY)
            tmpPath.lineTo(tx - tentW * 0.44f, wallTopY)
            tmpPath.lineTo(tx, baseY - tentH)
            tmpPath.lineTo(tx + tentW * 0.44f, wallTopY)
            tmpPath.lineTo(tx + tentW * 0.48f, baseY)
            tmpPath.close()
            drawPath(tmpPath, mainCol)
            for (g in tentGoreOffsets) {
                tmpPath.reset()
                tmpPath.moveTo(tx, baseY - tentH)
                tmpPath.lineTo(tx + tentW * (g - 0.08f), wallTopY)
                tmpPath.lineTo(tx + tentW * (g - 0.09f), baseY)
                tmpPath.lineTo(tx + tentW * (g + 0.09f), baseY)
                tmpPath.lineTo(tx + tentW * (g + 0.08f), wallTopY)
                tmpPath.close()
                drawPath(tmpPath, stripeCol.copy(alpha = if (g == 0f) 0.56f else 0.34f))
            }
            drawLine(Color(0xFFD6AE5A).copy(alpha = 0.65f), Offset(tx - tentW * 0.45f, wallTopY), Offset(tx + tentW * 0.45f, wallTopY), strokeWidth = 2.4f)
            tmpPath.reset()
            tmpPath.moveTo(tx - tentW * 0.48f, baseY)
            tmpPath.lineTo(tx - tentW * 0.44f, wallTopY)
            tmpPath.lineTo(tx, baseY - tentH)
            tmpPath.lineTo(tx + tentW * 0.44f, wallTopY)
            tmpPath.lineTo(tx + tentW * 0.48f, baseY)
            tmpPath.close()
            drawPath(tmpPath, inkColor.copy(alpha = 0.65f), style = strokeFenceBanner)

            val poleTop = baseY - tentH - 0.38f * ppu
            drawLine(inkColor, Offset(tx, baseY - tentH), Offset(tx, poleTop), strokeWidth = 2.2f)
            drawCircle(goldTrim, 0.032f * ppu, Offset(tx, poleTop))
        }
    }

    fun DrawScope.drawSkyAndCitadel(
        w: Float,
        h: Float,
        vpX: Float,
        vpY: Float,
        horizonY: Float,
        camWorldX: Float,
        ppu: Float,
        frameTimeSec: Float,
        detailsQuality: QualityLevel = QualityLevel.HIGH,
        effectsQuality: QualityLevel = QualityLevel.HIGH,
    ) {
        if (detailsQuality == QualityLevel.NONE) {
            val hSky = (horizonY + 12f).coerceAtLeast(12f)
            drawRect(Color(0xFF1C2127), Offset.Zero, Size(w, hSky * 0.42f))
            drawRect(Color(0xFF474E52), Offset(0f, hSky * 0.40f), Size(w, hSky * 0.36f))
            drawRect(Color(0xFF837866), Offset(0f, hSky * 0.74f), Size(w, hSky * 0.28f))
            return
        }

        val isLow = detailsQuality == QualityLevel.LOW
        val bmp = ensureSkyBackdrop(w, h, isLowDetail = isLow)
        val parallaxOffset = (-camWorldX * cachedBasePpu * 0.22f).coerceIn(-cachedPadPx.toFloat(), cachedPadPx.toFloat())
        val drawX = (-cachedPadPx + parallaxOffset).roundToInt()
        val drawY = (horizonY - cachedBaseHorizonY).roundToInt()
        if (drawY > 0) {
            drawRect(Color(0xFF1C2127), Offset.Zero, Size(w, drawY.toFloat() + 2f))
        }
        drawImage(
            image = bmp,
            dstOffset = IntOffset(drawX, drawY),
            dstSize = IntSize(bmp.width, bmp.height),
        )
        val bmpBottom = drawY + bmp.height
        if (bmpBottom < horizonY + 8f) {
            drawRect(Color(0xFF47483F), Offset(0f, bmpBottom.toFloat() - 2f), Size(w, horizonY + 10f - bmpBottom))
        }

        if (isLow) return

        val cx = w * 0.5f + parallaxOffset
        val baseY = horizonY + 6f

        // Animated circling ravens across the cloudy horizon
        val birdCount = when (detailsQuality) {
            QualityLevel.NONE, QualityLevel.LOW -> 0
            QualityLevel.MEDIUM -> 2
            QualityLevel.HIGH -> 5
            QualityLevel.ULTRA_HIGH -> 8
        }
        for (b in 0 until birdCount) {
            val wrap = w + 180f
            val bx = (((frameTimeSec * (11f + b * 2.4f) + b * 173f) - camWorldX * ppu * 0.08f) % wrap + wrap) % wrap - 90f
            val by = h * (0.14f + (b % 3) * 0.052f) + sin(frameTimeSec * 2.6f + b * 1.4f) * 6f
            val flap = sin(frameTimeSec * 7.2f + b * 2.1f) * 5.5f
            val wing = 6.5f + (b % 2) * 2.5f
            tmpPath.reset()
            tmpPath.moveTo(bx - wing, by - flap)
            tmpPath.quadraticTo(bx - wing * 0.4f, by - 4f, bx, by)
            tmpPath.quadraticTo(bx + wing * 0.4f, by - 4f, bx + wing, by - flap)
            drawPath(tmpPath, Color(0xFF1F1C19).copy(alpha = 0.72f), style = strokeBird)
        }

        // Warm flickering gate torches (simple layered translucent circles — zero Shader alloc!)
        if (effectsQuality != QualityLevel.NONE) {
            val glowScale = if (effectsQuality == QualityLevel.ULTRA_HIGH) 1.25f else 1.0f
            for (side in torchSides) {
                val fx = cx + side * ppu
                val fy = baseY - 0.72f * ppu
                val flick = sin(frameTimeSec * 9.5f + side * 6f) * 0.02f * ppu
                if (effectsQuality >= QualityLevel.MEDIUM) {
                    drawCircle(Color(0x32FFA338), 0.24f * ppu * glowScale + flick, Offset(fx, fy))
                }
                drawCircle(Color(0xFFFFC15A), 0.055f * ppu + flick * 0.4f, Offset(fx, fy))
            }
        }

        if (detailsQuality >= QualityLevel.MEDIUM) {
            // Keep tower waving banners
            val th = 2.08f * ppu
            for (side in sideFlags) {
                val tx = cx + side * ppu
                val poleTop = baseY - th - 1.40f * ppu
                val sway = sin(frameTimeSec * 2.8f + side) * 0.09f * ppu
                tmpPath.reset()
                tmpPath.moveTo(tx, poleTop + 2f)
                tmpPath.quadraticTo(tx + 0.28f * ppu, poleTop + 0.04f * ppu + sway * 0.4f, tx + 0.56f * ppu + sway, poleTop + 0.12f * ppu)
                tmpPath.lineTo(tx + 0.36f * ppu + sway * 0.6f, poleTop + 0.20f * ppu)
                tmpPath.lineTo(tx + 0.54f * ppu + sway, poleTop + 0.28f * ppu)
                tmpPath.lineTo(tx, poleTop + 0.26f * ppu)
                tmpPath.close()
                drawPath(tmpPath, if (side < 0) Color(0xFF7D1F1B) else Color(0xFF283F5B))
                drawPath(tmpPath, inkColor.copy(alpha = 0.6f), style = strokeBanner)
            }

            // Tent rippling swallowtail pennants
            for (idx in tentLocalX.indices) {
                val localX = tentLocalX[idx]
                val tx = cx + localX * ppu
                val tentH = (0.82f + (idx % 3) * 0.12f) * ppu
                val poleTop = baseY - tentH - 0.38f * ppu
                val sway = sin(frameTimeSec * 2.6f + idx * 1.3f) * 0.07f * ppu
                val side = if (localX < 0) -1f else 1f
                tmpPath.reset()
                tmpPath.moveTo(tx, poleTop + 2f)
                tmpPath.lineTo(tx + side * 0.32f * ppu + sway, poleTop + 0.08f * ppu)
                tmpPath.lineTo(tx + side * 0.18f * ppu + sway * 0.5f, poleTop + 0.13f * ppu)
                tmpPath.lineTo(tx + side * 0.30f * ppu + sway, poleTop + 0.18f * ppu)
                tmpPath.lineTo(tx, poleTop + 0.17f * ppu)
                tmpPath.close()
                drawPath(tmpPath, tentMainColors[idx])
            }

            // Subtle cached horizon atmospheric haze (with tolerance to avoid zoom-shake Shader churn)
            val haze = if (skyHazeBrush != null && abs(skyHazeHorizon - horizonY) <= 16f && abs(skyHazePpu - ppu) <= 8f) {
                skyHazeBrush!!
            } else {
                Brush.verticalGradient(
                    colors = listOf(Color.Transparent, Color(0x4CB9AA8D), Color.Transparent),
                    startY = horizonY - 1.25f * ppu,
                    endY = horizonY + 0.22f * ppu,
                ).also {
                    skyHazeBrush = it
                    skyHazeHorizon = horizonY
                    skyHazePpu = ppu
                }
            }
            drawRect(
                brush = haze,
                topLeft = Offset(0f, horizonY - 1.25f * ppu),
                size = Size(w, 1.47f * ppu),
            )
        }
    }

    fun DrawScope.drawGrandstandsAndCrowd(
        w: Float,
        horizonY: Float,
        vpX: Float,
        ppu: Float,
        leftCornerX: Float,
        rightCornerX: Float,
        frameTimeSec: Float,
        detailsQuality: QualityLevel = QualityLevel.HIGH,
    ) {
        if (detailsQuality <= QualityLevel.LOW) return

        // Central rear Royal Canopy Viewing Box behind back fence
        val boxW = 3.2f * ppu
        val boxH = 0.96f * ppu
        val boxTopY = horizonY - boxH - 0.52f * ppu
        val boxParapetY = horizonY - 0.56f * ppu
        // Recessed shadowed box interior behind royals
        drawRect(Color(0xFF1A1410), Offset(vpX - boxW * 0.5f, boxTopY), Size(boxW, boxH + 0.52f * ppu))
        // Timber posts flanking interior
        drawRect(standWoodDark, Offset(vpX - boxW * 0.5f, boxTopY), Size(0.11f * ppu, boxH + 0.52f * ppu))
        drawRect(standWoodDark, Offset(vpX + boxW * 0.5f - 0.11f * ppu, boxTopY), Size(0.11f * ppu, boxH + 0.52f * ppu))

        // Ultra-detailed Royal Box retinue (Halberdiers, Herald, Queen, King, Bishop, Duke, Knight)
        for (idx in royalBoxIds.indices) {
            if (detailsQuality == QualityLevel.MEDIUM && idx % 2 == 1 && idx != 4) continue
            val n = idx - 4
            val spriteId = royalBoxIds[idx]
            val nx = vpX + n * 0.31f * ppu
            val isKing = (n == 0)
            val isGuard = (abs(n) == 4)
            val bob = if (isGuard) 0f else abs(sin(frameTimeSec * 2.4f + n * 1.15f)) * 0.018f * ppu
            val charH = (when {
                isGuard -> 0.84f
                isKing -> 0.78f
                else -> 0.72f
            }) * ppu
            val charW = charH * 0.75f
            val dstTop = boxParapetY - charH * 0.64f - bob
            with(BackgroundCrowdRenderer) {
                drawPersonSprite(
                    archetypeId = spriteId,
                    dstLeft = nx - charW * 0.5f,
                    dstTop = dstTop,
                    dstW = charW,
                    dstH = charH,
                    facingRight = n <= 0,
                )
            }
        }

        // Front wooden balustrade parapet & royal tapestries occluding waist-down of the Royals
        drawRect(standWoodDark, Offset(vpX - boxW * 0.5f, boxParapetY), Size(boxW, 0.56f * ppu))
        drawRect(standWoodMid, Offset(vpX - boxW * 0.5f, boxParapetY), Size(boxW, 0.065f * ppu))
        drawRect(standWoodHi.copy(alpha = 0.65f), Offset(vpX - boxW * 0.5f, boxParapetY), Size(boxW, 0.022f * ppu))
        drawRect(inkColor, Offset(vpX - boxW * 0.5f, boxTopY), Size(boxW, boxH + 0.52f * ppu), style = strokeFenceBanner)

        tmpPath.reset()
        tmpPath.moveTo(vpX - boxW * 0.56f, boxTopY)
        tmpPath.lineTo(vpX - boxW * 0.42f, boxTopY - 0.34f * ppu)
        tmpPath.lineTo(vpX + boxW * 0.42f, boxTopY - 0.34f * ppu)
        tmpPath.lineTo(vpX + boxW * 0.56f, boxTopY)
        tmpPath.close()
        drawPath(tmpPath, Color(0xFF5F1A17))
        drawLine(goldTrim, Offset(vpX - boxW * 0.54f, boxTopY), Offset(vpX + boxW * 0.54f, boxTopY), strokeWidth = 3.2f)
        drawPath(tmpPath, inkColor, style = strokeFenceBanner)

        for (t in -1..1) {
            val tx = vpX + t * 0.88f * ppu
            val tapCol = if (t == 0) Color(0xFF7D1F1B) else navyBanner
            drawRect(tapCol, Offset(tx - 0.24f * ppu, horizonY - 0.54f * ppu), Size(0.48f * ppu, 0.42f * ppu))
            drawRect(goldTrim, Offset(tx - 0.24f * ppu, horizonY - 0.54f * ppu), Size(0.48f * ppu, 0.42f * ppu), style = strokeFenceBanner)
            drawCircle(goldTrim, 0.075f * ppu, Offset(tx, horizonY - 0.33f * ppu))
        }

        fun drawStandWing(anchorX: Float, isLeft: Boolean) {
            val sideSign = if (isLeft) -1f else 1f
            val outerX = if (isLeft) -80f else w + 80f
            val farY = horizonY
            val nearFactor = 1.56f
            val farTopY = horizonY - 1.18f * ppu
            val nearTopY = horizonY - 1.18f * ppu * nearFactor
            val roofTopFarY = farTopY - 0.40f * ppu
            val roofTopNearY = nearTopY - 0.40f * ppu * nearFactor

            // Deep shadowed wooden backdrop behind grandstand tiers
            tmpPath.reset()
            tmpPath.moveTo(anchorX, farY)
            tmpPath.lineTo(outerX, farY + 0.16f * ppu)
            tmpPath.lineTo(outerX, nearTopY)
            tmpPath.lineTo(anchorX, farTopY)
            tmpPath.close()
            drawPath(tmpPath, Color(0xFF1F1710).copy(alpha = 0.96f))

            // Draw back-to-front tiers (row 3 down to row 1) so front rows & plank rails naturally overlap behind
            val pool = BackgroundCrowdRenderer.crowdPool
            val startRow = if (detailsQuality == QualityLevel.MEDIUM) 2 else 3
            val count = when (detailsQuality) {
                QualityLevel.MEDIUM -> 3
                QualityLevel.HIGH -> 5
                QualityLevel.ULTRA_HIGH -> 7
                else -> 0
            }
            for (row in startRow downTo 1) {
                val frac = row * 0.25f
                val ryFar = farY - (farY - farTopY) * frac
                val ryNear = (farY + 0.16f * ppu) - ((farY + 0.16f * ppu) - nearTopY) * frac

                for (s in 0 until count) {
                    val u = (s + 0.34f + (row % 2) * 0.24f) / count
                    val px = anchorX + (outerX - anchorX) * u
                    if (px !in -90f..(w + 90f)) continue
                    val py = ryFar + (ryNear - ryFar) * u
                    val phase = frameTimeSec * (3.1f + (s % 3) * 0.85f) + s * 1.7f + row * 1.3f
                    val cheer = abs(sin(phase)) * (0.016f + u * 0.016f) * ppu
                    val specH = (0.38f + u * 0.26f) * ppu
                    val specW = specH * 0.75f
                    val archetype = pool[(s * 3 + row * 5 + if (isLeft) 0 else 2) % pool.size]
                    val tunicCol = clothColors[(s + row * 2 + if (isLeft) 0 else 1) % clothColors.size]
                    val dstTop = py - specH * 0.62f - cheer

                    with(BackgroundCrowdRenderer) {
                        drawPersonSprite(
                            archetypeId = archetype,
                            dstLeft = px - specW * 0.5f,
                            dstTop = dstTop,
                            dstW = specW,
                            dstH = specH,
                            facingRight = isLeft,
                        )
                        val cheerMod = if (detailsQuality == QualityLevel.ULTRA_HIGH) 2 else 3
                        if (detailsQuality >= QualityLevel.HIGH && (s + row) % cheerMod == 0) {
                            drawCheeringOverlay(
                                cx = px,
                                shoulderY = dstTop + specH * 0.38f,
                                scaleH = specH,
                                sleeveColor = tunicCol,
                                facingRight = isLeft,
                                phase = phase,
                                isPennant = (s + row) % 6 == 0,
                                isTankard = (s + row) % 6 == 3,
                            )
                        }
                    }
                }

                // Tiered wooden balustrade plank drawn IN FRONT of this row's lower bodies
                val plankW = 4.5f + (4 - row) * 1.8f
                drawLine(inkColor, Offset(anchorX, ryFar), Offset(outerX, ryNear), strokeWidth = plankW + 3f)
                drawLine(standWoodMid, Offset(anchorX, ryFar), Offset(outerX, ryNear), strokeWidth = plankW)
                drawLine(standWoodHi.copy(alpha = 0.55f), Offset(anchorX, ryFar - plankW * 0.25f), Offset(outerX, ryNear - plankW * 0.25f), strokeWidth = plankW * 0.28f)
            }

            // Solid lower timber wall beneath the front grandstand row
            tmpPath.reset()
            tmpPath.moveTo(anchorX, farY)
            tmpPath.lineTo(outerX, farY + 0.16f * ppu)
            tmpPath.lineTo(outerX, (farY + 0.16f * ppu) - ((farY + 0.16f * ppu) - nearTopY) * 0.18f)
            tmpPath.lineTo(anchorX, farY - (farY - farTopY) * 0.18f)
            tmpPath.close()
            drawPath(tmpPath, standWoodDark)

            for (b in 0..2) {
                val u = 0.20f + b * 0.30f
                val bx = anchorX + (outerX - anchorX) * u
                val by = farY + 0.14f * ppu * u - 0.12f * ppu
                val bw = (0.28f + u * 0.18f) * ppu
                val bh = (0.44f + u * 0.14f) * ppu
                val col = if ((b + if (isLeft) 0 else 1) % 2 == 0) crimsonBanner else navyBanner
                drawRect(col, Offset(bx - bw * 0.5f, by - bh), Size(bw, bh))
                drawRect(goldTrim, Offset(bx - bw * 0.5f, by - bh), Size(bw, bh), style = strokeFenceBanner)
            }

            tmpPath.reset()
            tmpPath.moveTo(anchorX - sideSign * 0.10f * ppu, farTopY)
            tmpPath.lineTo(outerX, nearTopY)
            tmpPath.lineTo(outerX, roofTopNearY)
            tmpPath.lineTo(anchorX - sideSign * 0.06f * ppu, roofTopFarY)
            tmpPath.close()
            drawPath(tmpPath, roofCol)

            for (rf in 1..6) {
                val u = rf / 6f
                val xTop = (anchorX - sideSign * 0.06f * ppu) + (outerX - (anchorX - sideSign * 0.06f * ppu)) * u
                val xBot = (anchorX - sideSign * 0.10f * ppu) + (outerX - (anchorX - sideSign * 0.10f * ppu)) * u
                val yTop = roofTopFarY + (roofTopNearY - roofTopFarY) * u
                val yBot = farTopY + (nearTopY - farTopY) * u
                drawLine(Color(0xFF392B1F), Offset(xTop, yTop), Offset(xBot, yBot), strokeWidth = 2.0f + u * 1.4f)
            }
            drawLine(inkColor, Offset(anchorX - sideSign * 0.10f * ppu, farTopY), Offset(outerX, nearTopY), strokeWidth = 3f)

            for (p in 0..4) {
                val u = p / 4f
                val pDepth = u * u * 0.52f + u * 0.48f
                val px = anchorX + (outerX - anchorX) * pDepth
                val pyBot = farY + 0.16f * ppu * pDepth
                val pyTop = farTopY + (nearTopY - farTopY) * pDepth
                val pw = (0.06f + u * 0.055f) * ppu
                drawLine(inkColor, Offset(px, pyBot), Offset(px, pyTop), strokeWidth = pw + 3f)
                drawLine(Color(0xFF281D15), Offset(px, pyBot), Offset(px, pyTop), strokeWidth = pw)
                drawLine(standWoodHi.copy(alpha = 0.42f), Offset(px - pw * 0.25f, pyBot), Offset(px - pw * 0.25f, pyTop), strokeWidth = pw * 0.22f)
            }
        }

        if (leftCornerX > -w * 0.7f) drawStandWing(leftCornerX + 0.35f * ppu, isLeft = true)
        if (rightCornerX < w * 1.7f) drawStandWing(rightCornerX - 0.35f * ppu, isLeft = false)
    }

    fun DrawScope.drawDetailedPerspectiveFloor(
        w: Float,
        h: Float,
        vpX: Float,
        vpY: Float,
        groundSpanTop: Float,
        floorTopY: Float,
        ppu: Float,
        wx: (Float) -> Float,
        detailsQuality: QualityLevel = QualityLevel.HIGH,
    ) {
        val floorSpan = (h - groundSpanTop).coerceAtLeast(1f)
        if (detailsQuality <= QualityLevel.LOW) {
            // Flat 3-band earth floor on Low/None — zero per-frame Shader allocations
            drawRect(Color(0xFF5A4C3A), Offset(0f, groundSpanTop), Size(w, floorSpan * 0.32f))
            drawRect(Color(0xFF423526), Offset(0f, groundSpanTop + floorSpan * 0.30f), Size(w, floorSpan * 0.38f))
            drawRect(Color(0xFF231A12), Offset(0f, groundSpanTop + floorSpan * 0.66f), Size(w, floorSpan * 0.36f))
        } else {
            val floorBrush = if (mudBrush != null && abs(mudBrushTop - groundSpanTop) <= 16f && abs(mudBrushBot - h) <= 4f) {
                mudBrush!!
            } else {
                Brush.verticalGradient(
                    colorStops = arrayOf(
                        0.00f to Color(0xFF645542),
                        0.16f to Color(0xFF524432),
                        0.44f to Color(0xFF3E3224),
                        0.78f to Color(0xFF281F16),
                        1.00f to Color(0xFF17110C),
                    ),
                    startY = groundSpanTop,
                    endY = h,
                ).also {
                    mudBrush = it
                    mudBrushTop = groundSpanTop
                    mudBrushBot = h
                }
            }
            drawRect(
                brush = floorBrush,
                topLeft = Offset(0f, groundSpanTop),
                size = Size(w, floorSpan),
            )
        }

        val centerX = wx(0f)
        val ringRx = 2.15f * ppu
        val ringRy = 0.26f * ppu
        val inW = (0.052f * ppu).coerceIn(2.2f, 5.5f)
        if (abs(inW - cachedInnerRingW) > 0.3f) {
            cachedInnerRingW = inW
            cachedInnerRingStroke = Stroke(inW)
        }

        if (detailsQuality == QualityLevel.NONE) {
            drawLine(inkColor.copy(alpha = 0.65f), Offset(0f, groundSpanTop), Offset(w, groundSpanTop), strokeWidth = 2f)
            drawOval(Color(0x36D7C9AB), Offset(centerX - ringRx, floorTopY - ringRy * 0.55f), Size(ringRx * 2f, ringRy * 1.35f), style = cachedInnerRingStroke)
            return
        }

        // Beveled stone curb running along back edge
        val curbH = (0.095f * ppu).coerceAtLeast(6f)
        drawRect(Color(0xFF47423C), Offset(0f, groundSpanTop - curbH * 0.2f), Size(w, curbH))
        if (detailsQuality >= QualityLevel.MEDIUM) {
            var stoneX = wx(-9.6f)
            val sw = 0.56f * ppu
            while (stoneX < w + 40f) {
                if (stoneX > -sw) {
                    drawRect(Color(0xFF5C554C), Offset(stoneX + 2f, groundSpanTop - curbH * 0.12f), Size(sw - 4f, curbH * 0.45f))
                    drawLine(inkColor.copy(alpha = 0.65f), Offset(stoneX, groundSpanTop - curbH * 0.2f), Offset(stoneX, groundSpanTop + curbH * 0.8f), strokeWidth = 2f)
                }
                stoneX += sw
            }
        }
        drawLine(inkColor.copy(alpha = 0.72f), Offset(0f, groundSpanTop + curbH * 0.8f), Offset(w, groundSpanTop + curbH * 0.8f), strokeWidth = 2.4f)

        if (detailsQuality >= QualityLevel.MEDIUM) {
            for (idx in 0 until depthSteps.size - 1) {
                val s0 = depthSteps[idx]
                val s1 = depthSteps[idx + 1]
                val y0 = groundSpanTop + (h - groundSpanTop) * (s0 * s0 * 0.62f + s0 * 0.38f)
                val y1 = groundSpanTop + (h - groundSpanTop) * (s1 * s1 * 0.62f + s1 * 0.38f)
                if (idx % 2 == 0) {
                    drawRect(Color(0x16B09A72), Offset(0f, y0), Size(w, y1 - y0))
                }
                drawLine(Color(0xFF1A120C).copy(alpha = 0.18f + s1 * 0.18f), Offset(0f, y1), Offset(w, y1), strokeWidth = 1.2f + s1 * 2.0f)
            }
        }

        val denom = (floorTopY - vpY).coerceAtLeast(1f)
        val tTop = (groundSpanTop - vpY) / denom
        val tBot = (h - vpY) / denom
        val lineStep = if (detailsQuality == QualityLevel.LOW) 4 else 2
        for (i in -12..12 step lineStep) {
            val footX = wx(i * 0.90f)
            val backX = vpX + (footX - vpX) * tTop
            val nearX = vpX + (footX - vpX) * tBot
            val major = (i % 4 == 0)
            drawLine(
                color = if (major) Color(0xFF1D140D).copy(alpha = 0.42f) else Color(0xFF9E8A65).copy(alpha = 0.16f),
                start = Offset(backX, groundSpanTop),
                end = Offset(nearX, h),
                strokeWidth = if (major) 3.0f else 1.3f,
            )
            if (major && detailsQuality >= QualityLevel.MEDIUM) {
                drawLine(
                    color = Color(0x28B8A27A),
                    start = Offset(backX + 2f, groundSpanTop),
                    end = Offset(nearX + 4f, h),
                    strokeWidth = 1.5f,
                )
            }
        }

        val puddleCount = when (detailsQuality) {
            QualityLevel.NONE, QualityLevel.LOW -> 0
            QualityLevel.MEDIUM -> 2
            QualityLevel.HIGH, QualityLevel.ULTRA_HIGH -> puddleX.size
        }
        for (i in 0 until puddleCount) {
            val px = wx(puddleX[i])
            val u = puddleU[i]
            val py = groundSpanTop + (h - groundSpanTop) * (u * u * 0.6f + u * 0.4f)
            val rx = (0.34f + u * 0.28f) * ppu
            val ry = (0.045f + u * 0.042f) * ppu
            if (px in -rx..(w + rx)) {
                drawOval(Color(0x4516100C), Offset(px - rx, py - ry), Size(rx * 2f, ry * 2f))
                drawOval(Color(0x26928A7A), Offset(px - rx * 0.85f, py - ry * 0.7f), Size(rx * 1.7f, ry * 1.4f))
                drawOval(Color(0x2CEADAB8), Offset(px - rx * 0.42f, py - ry * 0.38f), Size(rx * 0.72f, ry * 0.48f))
            }
        }

        val outerRingRx = 2.48f * ppu
        val outerRingRy = 0.31f * ppu
        val outW = (0.025f * ppu).coerceIn(1.5f, 3.5f)
        if (abs(outW - cachedOuterRingW) > 0.3f) {
            cachedOuterRingW = outW
            cachedOuterRingStroke = Stroke(outW)
        }
        if (detailsQuality >= QualityLevel.MEDIUM) {
            drawOval(Color(0x22CFC2A4), Offset(centerX - outerRingRx, floorTopY - outerRingRy * 0.56f), Size(outerRingRx * 2f, outerRingRy * 1.38f), style = cachedOuterRingStroke)
        }
        drawOval(Color(0x40D7C9AB), Offset(centerX - ringRx, floorTopY - ringRy * 0.55f), Size(ringRx * 2f, ringRy * 1.35f), style = cachedInnerRingStroke)
        drawLine(Color(0x3CD7C9AB), Offset(vpX + (centerX - vpX) * tTop, groundSpanTop), Offset(vpX + (centerX - vpX) * tBot, h), strokeWidth = (0.032f * ppu).coerceIn(1.6f, 4f))
        if (detailsQuality >= QualityLevel.MEDIUM) {
            for (tick in chalkTicks) {
                val tx = wx(tick)
                drawLine(Color(0x34D7C9AB), Offset(tx, floorTopY - 0.04f * ppu), Offset(tx, floorTopY + 0.05f * ppu), strokeWidth = 2.5f)
            }
        }

        val pebbleCount = when (detailsQuality) {
            QualityLevel.NONE, QualityLevel.LOW -> 0
            QualityLevel.MEDIUM -> 8
            QualityLevel.HIGH -> 18
            QualityLevel.ULTRA_HIGH -> 32
        }
        for (k in 0 until pebbleCount) {
            val seedX = ((k * 43 % 100) / 100f - 0.5f) * 18f
            val u = (k * 61 % 100) / 100f
            val p = u * u * 0.65f + u * 0.35f
            val sy = groundSpanTop + (h - groundSpanTop) * p
            val sx = wx(seedX)
            if (sx !in -40f..(w + 40f)) continue
            val len = (0.055f + u * 0.19f) * ppu
            when (k % 5) {
                0 -> {
                    drawOval(Color(0x5217100B), Offset(sx - len * 0.45f, sy - len * 0.15f), Size(len * 0.9f, len * 0.30f))
                    drawOval(Color(0x3A6B6052), Offset(sx - len * 0.25f, sy - len * 0.14f), Size(len * 0.5f, len * 0.16f))
                }
                1, 2 -> {
                    val tilt = (if (k % 2 == 0) 1f else -1f) * len * 0.15f
                    drawLine(Color(0x66BDA56E), Offset(sx - len * 0.5f, sy), Offset(sx + len * 0.5f, sy + tilt), strokeWidth = 1.2f + u * 1.7f, cap = StrokeCap.Round)
                    drawLine(Color(0x488E7948), Offset(sx - len * 0.25f, sy + tilt * 0.4f), Offset(sx + len * 0.35f, sy - tilt * 0.6f), strokeWidth = 1.0f + u * 1.1f, cap = StrokeCap.Round)
                }
                3 -> {
                    drawLine(Color(0x48140D08), Offset(sx - len * 0.3f, sy), Offset(sx, sy + len * 0.08f), strokeWidth = 1.4f)
                    drawLine(Color(0x48140D08), Offset(sx, sy + len * 0.08f), Offset(sx + len * 0.35f, sy - len * 0.05f), strokeWidth = 1.2f)
                }
                else -> {
                    if (abs(seedX) > 2.6f) {
                        drawLine(Color(0x553B462B), Offset(sx, sy), Offset(sx - len * 0.18f, sy - len * 0.26f), strokeWidth = 1.8f, cap = StrokeCap.Round)
                        drawLine(Color(0x554D5936), Offset(sx, sy), Offset(sx + len * 0.16f, sy - len * 0.28f), strokeWidth = 1.6f, cap = StrokeCap.Round)
                    }
                }
            }
        }
    }

    fun DrawScope.drawDetailedPerspectiveFences(
        leftCornerX: Float,
        rightCornerX: Float,
        backBaseY: Float,
        floorTopY: Float,
        vpX: Float,
        vpY: Float,
        ppu: Float,
        frameTimeSec: Float,
        wx: (Float) -> Float,
        detailsQuality: QualityLevel = QualityLevel.HIGH,
        effectsQuality: QualityLevel = QualityLevel.HIGH,
    ) {
        val w = size.width
        val backPostH = 0.68f * ppu
        val backPostW = (0.075f * ppu).coerceAtLeast(6f)
        val backTopRailY = backBaseY - backPostH * 0.80f
        val backLowRailY = backBaseY - backPostH * 0.36f
        val railThickness = (0.070f * ppu).coerceAtLeast(5f)

        // Standing detailed Men-at-Arms, Heralds, Knights & spectators behind the back fence rails
        if (detailsQuality >= QualityLevel.MEDIUM) {
            for (i in fenceCrowdX.indices) {
                if (detailsQuality == QualityLevel.MEDIUM && i % 2 != 0) continue
                val worldX = fenceCrowdX[i]
                val px = wx(worldX)
                if (px !in -100f..(w + 100f)) continue
                val spriteId = fenceCrowdIds[i]
                val isGuard = spriteId == BackgroundCrowdRenderer.ID_HALBERDIER || spriteId == BackgroundCrowdRenderer.ID_KNIGHT
                val personH = (if (isGuard) 1.24f else 1.14f) * ppu
                val personW = personH * 0.75f
                val footY = backBaseY - 0.02f * ppu
                val phase = frameTimeSec * (2.6f + (i % 3) * 0.6f) + i * 1.9f
                val bob = if (isGuard) 0f else abs(sin(phase)) * 0.022f * ppu
                drawOval(Color(0x420A0704), Offset(px - personW * 0.30f, footY - 0.04f * ppu), Size(personW * 0.60f, 0.08f * ppu))
                with(BackgroundCrowdRenderer) {
                    drawPersonSprite(
                        archetypeId = spriteId,
                        dstLeft = px - personW * 0.5f,
                        dstTop = footY - personH - bob,
                        dstW = personW,
                        dstH = personH,
                        facingRight = worldX < 0f,
                    )
                }
            }
        }

        if (detailsQuality >= QualityLevel.MEDIUM) {
            for (barrelX in barrelPositions) {
                val bx = wx(barrelX)
                if (bx in -50f..(w + 50f)) {
                    val bw = 0.28f * ppu
                    val bh = 0.42f * ppu
                    drawRoundRect(Color(0xFF47311E), Offset(bx - bw * 0.5f, backBaseY - bh), Size(bw, bh), cornerBarrel)
                    drawLine(ironCol, Offset(bx - bw * 0.5f, backBaseY - bh * 0.72f), Offset(bx + bw * 0.5f, backBaseY - bh * 0.72f), strokeWidth = 2.6f)
                    drawLine(ironCol, Offset(bx - bw * 0.5f, backBaseY - bh * 0.28f), Offset(bx + bw * 0.5f, backBaseY - bh * 0.28f), strokeWidth = 2.6f)
                    drawRoundRect(inkColor, Offset(bx - bw * 0.5f, backBaseY - bh), Size(bw, bh), cornerBarrel, style = strokeFenceBanner)
                }
            }
            val rackX = wx(2.25f)
            if (rackX in -80f..(w + 80f)) {
                drawLine(inkColor, Offset(rackX - 0.36f * ppu, backBaseY), Offset(rackX - 0.30f * ppu, backBaseY - 0.86f * ppu), strokeWidth = 4.5f)
                drawLine(inkColor, Offset(rackX + 0.36f * ppu, backBaseY), Offset(rackX + 0.30f * ppu, backBaseY - 0.86f * ppu), strokeWidth = 4.5f)
                for (sp in -2..2) {
                    val sx = rackX + sp * 0.11f * ppu
                    drawLine(woodMid, Offset(sx, backBaseY), Offset(sx + sp * 0.02f * ppu, backBaseY - 1.18f * ppu), strokeWidth = 2.6f)
                    drawCircle(Color(0xFFB5BDC6), 0.03f * ppu, Offset(sx + sp * 0.02f * ppu, backBaseY - 1.20f * ppu))
                }
            }
        }

        if (detailsQuality == QualityLevel.LOW) {
            drawRect(Color(0x420A0704), Offset(0f, backBaseY - 2f), Size(w, 0.14f * ppu))
        } else if (detailsQuality >= QualityLevel.MEDIUM) {
            val shBrush = if (fenceShadowBrush != null && abs(fenceShadowTop - backBaseY) <= 16f && abs(fenceShadowPpu - ppu) <= 8f) {
                fenceShadowBrush!!
            } else {
                Brush.verticalGradient(
                    colors = listOf(Color(0x660A0704), Color.Transparent),
                    startY = backBaseY - 2f,
                    endY = backBaseY + 0.18f * ppu,
                ).also {
                    fenceShadowBrush = it
                    fenceShadowTop = backBaseY
                    fenceShadowPpu = ppu
                }
            }
            drawRect(
                brush = shBrush,
                topLeft = Offset(0f, backBaseY - 2f),
                size = Size(w, 0.20f * ppu),
            )
        }

        val xStart = wx(-PhysicsEngine.ARENA_HALF_WIDTH - 2.4f).coerceAtMost(-40f)
        val xEnd = wx(PhysicsEngine.ARENA_HALF_WIDTH + 2.4f).coerceAtLeast(w + 40f)
        fun drawBackRail(ry: Float) {
            drawRect(inkColor.copy(alpha = 0.82f), Offset(xStart, ry - 2f), Size(xEnd - xStart, railThickness + 4f))
            drawRect(woodMid, Offset(xStart, ry), Size(xEnd - xStart, railThickness))
            if (detailsQuality >= QualityLevel.MEDIUM) {
                drawRect(woodHi.copy(alpha = 0.65f), Offset(xStart, ry), Size(xEnd - xStart, railThickness * 0.30f))
                drawLine(woodDark.copy(alpha = 0.55f), Offset(xStart, ry + railThickness * 0.65f), Offset(xEnd, ry + railThickness * 0.65f), strokeWidth = 1.5f)
            }
        }
        drawBackRail(backTopRailY)
        drawBackRail(backLowRailY)

        var worldPostX = -7.2f
        var postIdx = 0
        val postStep = if (detailsQuality <= QualityLevel.LOW) 2.4f else 1.2f
        while (worldPostX <= 7.21f) {
            val px = wx(worldPostX)
            if (px in -90f..(w + 90f)) {
                val isCorner = abs(abs(worldPostX) - PhysicsEngine.ARENA_HALF_WIDTH) < 0.45f
                val ph = if (isCorner) backPostH * 1.24f else backPostH
                val pw = if (isCorner) backPostW * 1.28f else backPostW
                val topY = backBaseY - ph

                val nextPx = wx(worldPostX + postStep)
                if (detailsQuality >= QualityLevel.MEDIUM) {
                    drawLine(woodDark, Offset(px, backTopRailY + railThickness * 0.5f), Offset(nextPx, backLowRailY + railThickness * 0.5f), strokeWidth = (0.042f * ppu).coerceAtLeast(3.2f))
                    drawLine(woodDark.copy(alpha = 0.72f), Offset(px, backLowRailY + railThickness * 0.5f), Offset(nextPx, backTopRailY + railThickness * 0.5f), strokeWidth = (0.036f * ppu).coerceAtLeast(2.6f))
                }

                drawRect(inkColor.copy(alpha = 0.9f), Offset(px - pw * 0.5f - 2f, topY - 2f), Size(pw + 4f, ph + 4f))
                drawRect(woodDark, Offset(px - pw * 0.5f, topY), Size(pw, ph))
                if (detailsQuality >= QualityLevel.MEDIUM) {
                    drawRect(woodHi.copy(alpha = 0.58f), Offset(px - pw * 0.36f, topY), Size(pw * 0.28f, ph))
                    drawCircle(ironCol, (pw * 0.16f).coerceAtLeast(2f), Offset(px, backTopRailY + railThickness * 0.5f))
                    drawCircle(ironCol, (pw * 0.16f).coerceAtLeast(2f), Offset(px, backLowRailY + railThickness * 0.5f))
                }

                if (detailsQuality >= QualityLevel.MEDIUM && postIdx % 3 == 2 && !isCorner) {
                    val sx = (px + nextPx) * 0.5f
                    val sy = backTopRailY + railThickness * 2.2f
                    val sw = 0.20f * ppu
                    val sh = 0.24f * ppu
                    tmpPath.reset()
                    tmpPath.moveTo(sx - sw * 0.5f, sy - sh * 0.4f)
                    tmpPath.lineTo(sx + sw * 0.5f, sy - sh * 0.4f)
                    tmpPath.quadraticTo(sx + sw * 0.46f, sy + sh * 0.25f, sx, sy + sh * 0.6f)
                    tmpPath.quadraticTo(sx - sw * 0.46f, sy + sh * 0.25f, sx - sw * 0.5f, sy - sh * 0.4f)
                    tmpPath.close()
                    drawPath(tmpPath, if (postIdx % 2 == 0) crimsonBanner else navyBanner)
                    drawLine(goldTrim, Offset(sx, sy - sh * 0.38f), Offset(sx, sy + sh * 0.54f), strokeWidth = 2.4f)
                    drawPath(tmpPath, inkColor, style = strokeFenceBanner)
                }

                if (detailsQuality >= QualityLevel.MEDIUM && postIdx % 3 == 1) {
                    val poleH = 0.80f * ppu
                    val poleTop = topY - poleH
                    drawLine(woodDark, Offset(px, topY), Offset(px, poleTop), strokeWidth = (0.026f * ppu).coerceAtLeast(2f))
                    drawCircle(goldTrim, 0.032f * ppu, Offset(px, poleTop))
                    val sway = sin(frameTimeSec * 2.6f + postIdx * 1.1f) * 0.09f * ppu
                    val flagColor = if (postIdx % 2 == 0) Color(0xFF83251F) else Color(0xFFA6813B)
                    tmpPath.reset()
                    tmpPath.moveTo(px, poleTop + 2f)
                    tmpPath.quadraticTo(px + 0.26f * ppu, poleTop + 0.06f * ppu + sway * 0.3f, px + 0.52f * ppu + sway, poleTop + 0.14f * ppu)
                    tmpPath.lineTo(px + 0.05f * ppu, poleTop + 0.28f * ppu)
                    tmpPath.close()
                    drawPath(tmpPath, flagColor.copy(alpha = 0.92f))
                    drawPath(tmpPath, inkColor.copy(alpha = 0.6f), style = strokeBanner)
                }

                if (detailsQuality >= QualityLevel.MEDIUM && (isCorner || abs(worldPostX) < 1.3f)) {
                    val bPoleTop = topY - 0.58f * ppu
                    drawLine(ironCol, Offset(px, topY), Offset(px, bPoleTop), strokeWidth = (0.035f * ppu).coerceAtLeast(3f))
                    tmpPath.reset()
                    tmpPath.moveTo(px - 0.14f * ppu, bPoleTop - 0.08f * ppu)
                    tmpPath.lineTo(px + 0.14f * ppu, bPoleTop - 0.08f * ppu)
                    tmpPath.lineTo(px + 0.08f * ppu, bPoleTop + 0.04f * ppu)
                    tmpPath.lineTo(px - 0.08f * ppu, bPoleTop + 0.04f * ppu)
                    tmpPath.close()
                    drawPath(tmpPath, ironCol)
                    if (effectsQuality != QualityLevel.NONE) {
                        val flick = sin(frameTimeSec * 10.5f + postIdx * 2.3f) * 0.04f * ppu
                        if (effectsQuality == QualityLevel.LOW) {
                            drawCircle(Color(0xFFE95C16), 0.11f * ppu + flick * 0.3f, Offset(px, bPoleTop - 0.15f * ppu))
                        } else {
                            if (effectsQuality >= QualityLevel.HIGH) {
                                val haloScale = if (effectsQuality == QualityLevel.ULTRA_HIGH) 1.25f else 1.0f
                                drawCircle(Color(0x1EE86B1A), 0.66f * ppu * haloScale + flick, Offset(px, bPoleTop - 0.16f * ppu))
                                drawCircle(Color(0x38FFA53B), 0.34f * ppu * haloScale + flick * 0.6f, Offset(px, bPoleTop - 0.16f * ppu))
                            } else {
                                drawCircle(Color(0x2EFFA53B), 0.32f * ppu + flick * 0.5f, Offset(px, bPoleTop - 0.16f * ppu))
                            }
                            tmpPath.reset()
                            tmpPath.moveTo(px - 0.10f * ppu, bPoleTop - 0.08f * ppu)
                            tmpPath.quadraticTo(px - 0.06f * ppu, bPoleTop - 0.28f * ppu, px + flick * 0.8f, bPoleTop - 0.40f * ppu + flick)
                            tmpPath.quadraticTo(px + 0.08f * ppu, bPoleTop - 0.26f * ppu, px + 0.10f * ppu, bPoleTop - 0.08f * ppu)
                            tmpPath.close()
                            drawPath(tmpPath, Color(0xFFE95C16))
                            drawCircle(Color(0xFFFFD15E), 0.068f * ppu, Offset(px + flick * 0.2f, bPoleTop - 0.14f * ppu))
                        }
                    }
                }
            }
            worldPostX += postStep
            postIdx++
        }

        if (detailsQuality == QualityLevel.NONE) return

        fun drawSideWing(cornerBackX: Float, isLeft: Boolean) {
            val sideSign = if (isLeft) -1f else 1f
            for (i in 0 until SIDE_SAMPLES) {
                val u = i.toFloat() / (SIDE_SAMPLES - 1)
                val p = u * u * 0.56f + u * 0.44f
                val by = backBaseY + (floorTopY + 0.58f * ppu - backBaseY) * p
                val perspFactor = ((by - vpY) / (backBaseY - vpY).coerceAtLeast(1f)).coerceIn(0.85f, 3.2f)
                val bx = vpX + (cornerBackX - vpX) * perspFactor + sideSign * (0.14f * ppu * u)
                val ph = backPostH * perspFactor * 1.08f
                postBx[i] = bx
                postBy[i] = by
                postTopY[i] = by - ph
                postW[i] = backPostW * perspFactor * 1.18f
                postRailH[i] = railThickness * perspFactor * 1.08f
                postDepth[i] = perspFactor
            }

            if (detailsQuality == QualityLevel.LOW) {
                // Fast straight-line perspective rails on Low (zero Path tessellations)
                val x0 = postBx[0]; val y0b = postBy[0]; val y0t = postTopY[0]
                val x1 = postBx[SIDE_SAMPLES - 1]; val y1b = postBy[SIDE_SAMPLES - 1]; val y1t = postTopY[SIDE_SAMPLES - 1]
                val rw = (railThickness * 1.35f).coerceAtLeast(5f)
                val lowTopY0 = y0t + (y0b - y0t) * 0.22f
                val lowTopY1 = y1t + (y1b - y1t) * 0.22f
                val lowBotY0 = y0t + (y0b - y0t) * 0.64f
                val lowBotY1 = y1t + (y1b - y1t) * 0.64f
                drawLine(woodDark, Offset(x0, lowBotY0), Offset(x1, lowBotY1), strokeWidth = rw)
                drawLine(woodMid, Offset(x0, lowTopY0), Offset(x1, lowTopY1), strokeWidth = rw)
                for (i in 0 until SIDE_SAMPLES step 2) {
                    val pbx = postBx[i]; val pby = postBy[i]; val pty = postTopY[i]; val pw = postW[i]
                    drawRect(woodDark, Offset(pbx - pw * 0.5f, pty), Size(pw, pby - pty))
                }
                return
            }

            tmpPath.reset()
            tmpPath.moveTo(postBx[0], postBy[0])
            tmpPath.lineTo(postBx[SIDE_SAMPLES - 1], postBy[SIDE_SAMPLES - 1])
            tmpPath.lineTo(postBx[SIDE_SAMPLES - 1] - sideSign * 0.40f * ppu, postBy[SIDE_SAMPLES - 1] + 0.16f * ppu)
            tmpPath.lineTo(postBx[0] - sideSign * 0.12f * ppu, postBy[0] + 0.05f * ppu)
            tmpPath.close()
            drawPath(tmpPath, Color(0x52090604))

            for (i in 0 until SIDE_SAMPLES - 1) {
                val ax = postBx[i]; val aby = postBy[i]; val aty = postTopY[i]; val arh = postRailH[i]; val ads = postDepth[i]
                val bx = postBx[i + 1]; val bby = postBy[i + 1]; val bty = postTopY[i + 1]; val brh = postRailH[i + 1]

                fun drawTaperedRail(heightFrac: Float, col: Color, topHighlight: Color) {
                    val ay = aty + (aby - aty) * heightFrac
                    val by = bty + (bby - bty) * heightFrac
                    tmpPath.reset()
                    tmpPath.moveTo(ax, ay)
                    tmpPath.lineTo(bx, by)
                    tmpPath.lineTo(bx, by + brh)
                    tmpPath.lineTo(ax, ay + arh)
                    tmpPath.close()
                    drawPath(tmpPath, col)
                    drawLine(
                        Color(0x3820160E),
                        Offset(ax, ay + arh * 0.56f),
                        Offset(bx, by + brh * 0.56f),
                        strokeWidth = (1.6f * ads).coerceAtMost(3.5f),
                    )
                    drawLine(topHighlight, Offset(ax, ay + 1.5f), Offset(bx, by + 1.5f), strokeWidth = (2.4f * ads).coerceAtMost(5.2f))
                    drawPath(tmpPath, inkColor.copy(alpha = 0.90f), style = strokeFenceBanner)
                }

                val aTop = aty + (aby - aty) * 0.20f
                val aBot = aty + (aby - aty) * 0.74f
                val bTop = bty + (bby - bty) * 0.20f
                val bBot = bty + (bby - bty) * 0.74f
                drawLine(woodDark, Offset(ax, aTop), Offset(bx, bBot), strokeWidth = (arh * 0.58f).coerceAtLeast(3f))
                drawLine(woodDark.copy(alpha = 0.85f), Offset(ax, aBot), Offset(bx, bTop), strokeWidth = (arh * 0.54f).coerceAtLeast(2.6f))

                drawTaperedRail(0.62f, woodDark, woodMid)
                drawTaperedRail(0.18f, woodMid, woodHi)

                if (i == 1 || i == 2) {
                    val mx = (ax + bx) * 0.5f
                    val my = ((aty + (aby - aty) * 0.18f) + (bty + (bby - bty) * 0.18f)) * 0.5f
                    val cw = abs(bx - ax) * 0.52f + 12f
                    val ch = (aby - aty) * 0.52f
                    tmpPath.reset()
                    tmpPath.moveTo(mx - cw * 0.45f, my)
                    tmpPath.lineTo(mx + cw * 0.45f, my)
                    tmpPath.lineTo(mx + cw * 0.40f, my + ch)
                    tmpPath.lineTo(mx, my + ch * 1.15f)
                    tmpPath.lineTo(mx - cw * 0.40f, my + ch)
                    tmpPath.close()
                    drawPath(tmpPath, if (isLeft) crimsonBanner else navyBanner)
                    drawPath(tmpPath, goldTrim, style = strokeFenceBanner)
                }
            }

            for (i in 0 until SIDE_SAMPLES) {
                val pbx = postBx[i]; val pby = postBy[i]; val pty = postTopY[i]
                val pw = postW[i]; val pds = postDepth[i]
                val strokeW = (2.1f * pds).coerceIn(2.2f, 5.0f)
                val postLeft = pbx - pw * 0.5f
                val ph = pby - pty
                drawRect(inkColor, Offset(postLeft - strokeW * 0.5f, pty - strokeW * 0.5f), Size(pw + strokeW, ph + strokeW))
                drawRect(woodDark, Offset(postLeft, pty), Size(pw, ph))
                val litOffset = if (isLeft) pw * 0.56f else 0f
                drawRect(woodMid, Offset(postLeft + litOffset, pty), Size(pw * 0.44f, ph))
                drawRect(woodHi.copy(alpha = 0.56f), Offset(postLeft + pw * 0.14f, pty), Size(pw * 0.18f, ph))
                drawRect(ironCol, Offset(postLeft - 1f, pty + ph * 0.08f), Size(pw + 2f, (ph * 0.06f).coerceAtLeast(3f)))

                tmpPath.reset()
                tmpPath.moveTo(postLeft - strokeW * 0.35f, pty)
                tmpPath.lineTo(pbx, pty - pw * 0.36f)
                tmpPath.lineTo(postLeft + pw + strokeW * 0.35f, pty)
                tmpPath.close()
                drawPath(tmpPath, woodHi)
                drawPath(tmpPath, inkColor, style = strokeBanner)

                drawCircle(ironCol, (pw * 0.14f).coerceAtLeast(2f), Offset(pbx, pty + ph * 0.24f))
                drawCircle(ironCol, (pw * 0.14f).coerceAtLeast(2f), Offset(pbx, pty + ph * 0.68f))
            }
        }

        drawSideWing(leftCornerX, isLeft = true)
        drawSideWing(rightCornerX, isLeft = false)
    }

    fun DrawScope.drawForegroundFraming(
        w: Float,
        h: Float,
        ppu: Float,
        frameTimeSec: Float,
        detailsQuality: QualityLevel = QualityLevel.HIGH,
    ) {
        if (detailsQuality == QualityLevel.NONE) return
        if (detailsQuality == QualityLevel.LOW) {
            drawRect(Color(0x380A0704), Offset(0f, h * 0.88f), Size(w, h * 0.12f))
            return
        }
        val fgBrush = if (fgVignetteBrush != null && abs(fgVignetteH - h) <= 4f) {
            fgVignetteBrush!!
        } else {
            Brush.verticalGradient(
                colors = listOf(Color.Transparent, Color(0x5A0A0704)),
                startY = h * 0.84f,
                endY = h,
            ).also {
                fgVignetteBrush = it
                fgVignetteH = h
            }
        }
        drawRect(
            brush = fgBrush,
            topLeft = Offset(0f, h * 0.84f),
            size = Size(w, h * 0.16f),
        )
        val bladeCount = when (detailsQuality) {
            QualityLevel.NONE, QualityLevel.LOW -> 0
            QualityLevel.MEDIUM -> 6
            QualityLevel.HIGH -> 12
            QualityLevel.ULTRA_HIGH -> 20
        }
        for (i in 0 until bladeCount) {
            val isLeft = i < bladeCount / 2
            val idx = i % (bladeCount / 2)
            val gx = if (isLeft) idx * w * 0.022f else w - idx * w * 0.022f
            val gh = (0.28f + (idx % 3) * 0.14f) * ppu
            val sway = sin(frameTimeSec * 2.2f + i * 0.9f) * 6f
            val tipX = gx + (if (isLeft) 1f else -1f) * 14f + sway
            drawLine(
                color = Color(0xFF1A1F13).copy(alpha = 0.82f),
                start = Offset(gx, h + 4f),
                end = Offset(tipX, h - gh),
                strokeWidth = 5f - (idx % 2) * 1.2f,
                cap = StrokeCap.Round,
            )
        }
    }
}
