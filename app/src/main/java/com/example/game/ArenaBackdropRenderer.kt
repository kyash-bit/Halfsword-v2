package com.example.game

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
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

/**
 * Ultra-detailed coded 3D one-point perspective medieval tournament yard.
 * Layers bold black-ink Bloody Bastards architecture with Half Sword atmospheric depth.
 */
internal object ArenaBackdropRenderer {
    private val inkColor = Color(0xFF141110)

    fun DrawScope.drawSkyAndCitadel(
        w: Float,
        h: Float,
        vpX: Float,
        vpY: Float,
        horizonY: Float,
        camWorldX: Float,
        ppu: Float,
        frameTimeSec: Float,
    ) {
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
            size = Size(w, horizonY + 28f),
        )

        // 2. Diffused sun disc + radial halo behind broken clouds
        val sunCenter = Offset(w * 0.22f - camWorldX * ppu * 0.04f, h * 0.19f)
        val sunR = max(w, h) * 0.36f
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

        // 3. Layered drifting overcast cloud banks with warm sunlit under-edges
        for (i in 0 until 7) {
            val speed = 3.2f + (i % 3) * 2.1f
            val span = w + 460f
            val drift = (((frameTimeSec * speed + i * 210f) - camWorldX * ppu * (0.025f + i * 0.008f)) % span + span) % span - 230f
            val cy = h * (0.07f + (i % 4) * 0.068f)
            val cw = w * (0.28f + (i % 3) * 0.12f)
            val ch = h * (0.036f + (i % 2) * 0.022f)
            val topTint = if (i % 2 == 0) Color(0x2622272D) else Color(0x1E1A1E24)
            val rimTint = if (i % 2 == 0) Color(0x2ADAC9A7) else Color(0x1FC4B497)
            drawOval(topTint, Offset(drift, cy - ch * 0.55f), Size(cw, ch))
            drawOval(topTint, Offset(drift + cw * 0.24f, cy - ch * 0.85f), Size(cw * 0.54f, ch * 0.9f))
            drawOval(rimTint, Offset(drift + cw * 0.10f, cy + ch * 0.10f), Size(cw * 0.78f, ch * 0.52f))
        }

        // 4. Diagonal atmospheric god-rays slicing down from the sun break
        for (r in 0 until 4) {
            val rayX0 = sunCenter.x + (r - 1.2f) * w * 0.075f
            val rayW = w * (0.055f + (r % 2) * 0.035f)
            val rayEndX = rayX0 + w * 0.30f + r * w * 0.04f
            val rayPath = Path().apply {
                moveTo(rayX0, 0f)
                lineTo(rayX0 + rayW, 0f)
                lineTo(rayEndX + rayW * 2.1f, horizonY + 12f)
                lineTo(rayEndX, horizonY + 12f)
                close()
            }
            drawPath(
                rayPath,
                Brush.verticalGradient(
                    colors = listOf(Color(0x16F5E7C6), Color(0x0CDCC89E), Color.Transparent),
                    startY = 0f,
                    endY = horizonY,
                ),
            )
        }

        // 5. Distant circling ravens across the cloudy horizon
        for (b in 0 until 5) {
            val wrap = w + 180f
            val bx = (((frameTimeSec * (11f + b * 2.4f) + b * 173f) - camWorldX * ppu * 0.08f) % wrap + wrap) % wrap - 90f
            val by = h * (0.14f + (b % 3) * 0.052f) + sin(frameTimeSec * 2.6f + b * 1.4f) * 6f
            val flap = sin(frameTimeSec * 7.2f + b * 2.1f) * 5.5f
            val wing = 6.5f + (b % 2) * 2.5f
            val bird = Path().apply {
                moveTo(bx - wing, by - flap)
                quadraticTo(bx - wing * 0.4f, by - 4f, bx, by)
                quadraticTo(bx + wing * 0.4f, by - 4f, bx + wing, by - flap)
            }
            drawPath(bird, Color(0xFF1F1C19).copy(alpha = 0.72f), style = Stroke(width = 1.9f, cap = StrokeCap.Round))
        }

        // 6. Far misty mountain range with pale upper-left ridge highlights
        val mtnShift = -camWorldX * ppu * 0.09f
        val farMtns = Path().apply {
            moveTo(-60f, horizonY + 16f)
            lineTo(-60f, horizonY - 0.85f * ppu)
            lineTo(w * 0.12f + mtnShift, horizonY - 1.72f * ppu)
            lineTo(w * 0.25f + mtnShift, horizonY - 1.18f * ppu)
            lineTo(w * 0.39f + mtnShift, horizonY - 1.94f * ppu)
            lineTo(w * 0.56f + mtnShift, horizonY - 1.24f * ppu)
            lineTo(w * 0.73f + mtnShift, horizonY - 2.02f * ppu)
            lineTo(w * 0.89f + mtnShift, horizonY - 1.38f * ppu)
            lineTo(w + 60f, horizonY - 1.66f * ppu)
            lineTo(w + 60f, horizonY + 16f)
            close()
        }
        drawPath(farMtns, Color(0xFF6B6860))
        // Atmospheric haze veil fading the mountains into the sky
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(Color.Transparent, Color(0x52B0A28A)),
                startY = horizonY - 2.1f * ppu,
                endY = horizonY,
            ),
            topLeft = Offset(0f, horizonY - 2.1f * ppu),
            size = Size(w, 2.1f * ppu),
        )

        // 7. Rolling mid hills + dense medieval conifer pine treeline
        val hillShift = -camWorldX * ppu * 0.16f
        val midHills = Path().apply {
            moveTo(-60f, horizonY + 14f)
            lineTo(-60f, horizonY - 0.52f * ppu)
            quadraticTo(w * 0.16f + hillShift, horizonY - 1.18f * ppu, w * 0.38f + hillShift, horizonY - 0.58f * ppu)
            quadraticTo(w * 0.64f + hillShift, horizonY - 1.10f * ppu, w * 0.86f + hillShift, horizonY - 0.62f * ppu)
            quadraticTo(w * 1.02f + hillShift, horizonY - 0.90f * ppu, w + 60f, horizonY - 0.50f * ppu)
            lineTo(w + 60f, horizonY + 14f)
            close()
        }
        drawPath(midHills, Color(0xFF47483F))
        // Silhouette pine trees clustered along the left & right hill flanks
        val treeBaseY = horizonY + 2f
        for (i in -18..18) {
            if (abs(i) < 5) continue // Leave center vista clear for the grand castle gatehouse
            val tx = vpX + i * 0.48f * ppu + hillShift * 0.6f
            if (tx !in -80f..(w + 80f)) continue
            val seed = abs((i * 37 + 13) % 7)
            val th = (0.48f + seed * 0.085f) * ppu
            val tw = th * 0.38f
            val treeCol = if (seed % 2 == 0) Color(0xFF2B3128) else Color(0xFF353B30)
            // Tiered pine branches
            for (tier in 0..2) {
                val yBot = treeBaseY - tier * th * 0.24f
                val yTop = yBot - th * (0.50f - tier * 0.08f)
                val hw = tw * (1.0f - tier * 0.22f)
                val tri = Path().apply {
                    moveTo(tx - hw, yBot)
                    lineTo(tx, yTop)
                    lineTo(tx + hw, yBot)
                    close()
                }
                drawPath(tri, treeCol)
            }
        }

        // 8. Grand Medieval Castle Citadel, Cathedral Spire, Gatehouse & Animated Rampart Banners
        val castleShift = -camWorldX * ppu * 0.22f
        val cx = vpX + castleShift * 0.55f
        val stoneMid = Color(0xFF4D4841)
        val stoneDark = Color(0xFF34302B)
        val stoneLight = Color(0xFF6B6357)
        val slateRoof = Color(0xFF25272B)
        val baseY = horizonY + 6f

        val wallHalfW = 4.9f * ppu
        val wallH = 1.12f * ppu
        // Curtain wall body + top walkway parapet + ashlar stone course lines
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
        // Machicolations & crenellated merlons
        var mx = cx - wallHalfW
        while (mx < cx + wallHalfW - 0.14f * ppu) {
            drawRect(stoneDark, Offset(mx, baseY - wallH + 0.09f * ppu), Size(0.08f * ppu, 0.09f * ppu))
            drawRect(stoneMid, Offset(mx, baseY - wallH - 0.16f * ppu), Size(0.20f * ppu, 0.16f * ppu))
            drawRect(stoneLight.copy(alpha = 0.7f), Offset(mx, baseY - wallH - 0.16f * ppu), Size(0.20f * ppu, 0.04f * ppu))
            mx += 0.36f * ppu
        }

        // Soaring Gothic Cathedral Spire with buttresses & warm glowing rose window
        val spireX = cx - 1.05f * ppu
        val spireBaseY = baseY - wallH
        drawRect(stoneDark, Offset(spireX - 0.30f * ppu, spireBaseY - 0.96f * ppu), Size(0.60f * ppu, 0.96f * ppu))
        drawRect(stoneMid, Offset(spireX - 0.05f * ppu, spireBaseY - 0.96f * ppu), Size(0.28f * ppu, 0.96f * ppu))
        // Flying buttress shoulders
        drawLine(stoneDark, Offset(spireX - 0.56f * ppu, spireBaseY), Offset(spireX - 0.30f * ppu, spireBaseY - 0.56f * ppu), strokeWidth = 0.08f * ppu)
        drawLine(stoneDark, Offset(spireX + 0.56f * ppu, spireBaseY), Offset(spireX + 0.30f * ppu, spireBaseY - 0.56f * ppu), strokeWidth = 0.08f * ppu)
        // Warm stained-glass rose window
        drawCircle(Color(0xFF1A1614), 0.13f * ppu, Offset(spireX, spireBaseY - 0.52f * ppu))
        drawCircle(Color(0xAA8D562E), 0.10f * ppu, Offset(spireX, spireBaseY - 0.52f * ppu))
        drawCircle(Color(0xCCF2BE68), 0.055f * ppu, Offset(spireX, spireBaseY - 0.52f * ppu))
        val spireCone = Path().apply {
            moveTo(spireX - 0.34f * ppu, spireBaseY - 0.96f * ppu)
            lineTo(spireX, spireBaseY - 2.28f * ppu)
            lineTo(spireX + 0.34f * ppu, spireBaseY - 0.96f * ppu)
            close()
        }
        drawPath(spireCone, slateRoof)
        drawLine(inkColor, Offset(spireX, spireBaseY - 2.28f * ppu), Offset(spireX, spireBaseY - 2.52f * ppu), strokeWidth = 2.4f)
        drawLine(inkColor, Offset(spireX - 0.07f * ppu, spireBaseY - 2.42f * ppu), Offset(spireX + 0.07f * ppu, spireBaseY - 2.42f * ppu), strokeWidth = 2.2f)

        // Secondary high watchtower behind right wall
        val watchX = cx + 1.48f * ppu
        drawRect(stoneDark, Offset(watchX - 0.24f * ppu, spireBaseY - 1.18f * ppu), Size(0.48f * ppu, 1.18f * ppu))
        val watchRoof = Path().apply {
            moveTo(watchX - 0.30f * ppu, spireBaseY - 1.18f * ppu)
            lineTo(watchX, spireBaseY - 1.82f * ppu)
            lineTo(watchX + 0.30f * ppu, spireBaseY - 1.18f * ppu)
            close()
        }
        drawPath(watchRoof, slateRoof)

        // Central arched fortified gatehouse with iron portcullis & glowing torch sconces
        val gateW = 1.38f * ppu
        val gateH = 1.66f * ppu
        drawRect(stoneDark, Offset(cx - gateW * 0.5f, baseY - gateH), Size(gateW, gateH))
        drawRect(stoneMid, Offset(cx - gateW * 0.16f, baseY - gateH), Size(gateW * 0.62f, gateH))
        drawRect(stoneLight, Offset(cx - gateW * 0.52f, baseY - gateH), Size(gateW * 1.04f, 0.11f * ppu))
        // Gatehouse crenellations
        for (gm in -2..2) {
            drawRect(stoneMid, Offset(cx + gm * 0.26f * ppu - 0.09f * ppu, baseY - gateH - 0.15f * ppu), Size(0.18f * ppu, 0.15f * ppu))
        }
        val archW = 0.62f * ppu
        val archH = 0.84f * ppu
        val archPath = Path().apply {
            moveTo(cx - archW * 0.5f, baseY)
            lineTo(cx - archW * 0.5f, baseY - archH * 0.55f)
            quadraticTo(cx, baseY - archH * 1.22f, cx + archW * 0.5f, baseY - archH * 0.55f)
            lineTo(cx + archW * 0.5f, baseY)
            close()
        }
        drawPath(archPath, Color(0xFF171412))
        // Raised iron portcullis grate bars
        for (bar in -2..2) {
            val bx = cx + bar * 0.105f * ppu
            drawLine(Color(0xFF3E3B38), Offset(bx, baseY - archH * 0.88f), Offset(bx, baseY - archH * 0.34f), strokeWidth = 2f)
        }
        drawLine(Color(0xFF3E3B38), Offset(cx - archW * 0.44f, baseY - archH * 0.60f), Offset(cx + archW * 0.44f, baseY - archH * 0.60f), strokeWidth = 2f)
        // Warm flickering gate torches
        for (side in floatArrayOf(-0.46f, 0.46f)) {
            val fx = cx + side * ppu
            val fy = baseY - 0.72f * ppu
            val flick = sin(frameTimeSec * 9.5f + side * 6f) * 0.02f * ppu
            drawCircle(Color(0x45FFA338), 0.24f * ppu + flick, Offset(fx, fy))
            drawCircle(Color(0xFFFFC15A), 0.055f * ppu + flick * 0.4f, Offset(fx, fy))
        }

        // Twin massive round flanking keep towers with shingled conical roofs & fluttering banners
        for (side in floatArrayOf(-3.35f, 3.35f)) {
            val tx = cx + side * ppu
            val tw = 1.04f * ppu
            val th = 2.08f * ppu
            drawRect(stoneDark, Offset(tx - tw * 0.5f, baseY - th), Size(tw, th))
            drawRect(stoneMid, Offset(tx - tw * 0.14f, baseY - th), Size(tw * 0.48f, th))
            drawRect(stoneLight.copy(alpha = 0.7f), Offset(tx + tw * 0.05f, baseY - th), Size(tw * 0.18f, th))
            drawRect(stoneLight, Offset(tx - tw * 0.56f, baseY - th), Size(tw * 1.12f, 0.14f * ppu))
            val roof = Path().apply {
                moveTo(tx - tw * 0.68f, baseY - th)
                lineTo(tx, baseY - th - 0.96f * ppu)
                lineTo(tx + tw * 0.68f, baseY - th)
                close()
            }
            drawPath(roof, slateRoof)
            // Shingle rib lines
            for (sh in 1..4) {
                val frac = sh / 5f
                val ry = baseY - th - 0.96f * ppu * frac
                val hw = tw * 0.68f * (1f - frac)
                drawLine(Color(0xFF18191D), Offset(tx - hw, ry), Offset(tx + hw, ry), strokeWidth = 1.4f)
            }
            // Arrow slits + lit amber window
            drawRect(Color(0xFF151210), Offset(tx - 0.032f * ppu, baseY - th * 0.78f), Size(0.064f * ppu, 0.28f * ppu))
            drawRect(Color(0xCCDA923E), Offset(tx - 0.055f * ppu, baseY - th * 0.46f), Size(0.11f * ppu, 0.20f * ppu))
            // Tower finial + waving banner
            val poleTop = baseY - th - 1.40f * ppu
            drawLine(inkColor, Offset(tx, baseY - th - 0.96f * ppu), Offset(tx, poleTop), strokeWidth = 2.4f)
            val sway = sin(frameTimeSec * 2.8f + side) * 0.09f * ppu
            val banner = Path().apply {
                moveTo(tx, poleTop + 2f)
                quadraticTo(tx + 0.28f * ppu, poleTop + 0.04f * ppu + sway * 0.4f, tx + 0.56f * ppu + sway, poleTop + 0.12f * ppu)
                lineTo(tx + 0.36f * ppu + sway * 0.6f, poleTop + 0.20f * ppu)
                lineTo(tx + 0.54f * ppu + sway, poleTop + 0.28f * ppu)
                lineTo(tx, poleTop + 0.26f * ppu)
                close()
            }
            drawPath(banner, if (side < 0) Color(0xFF7D1F1B) else Color(0xFF283F5B))
            drawPath(banner, inkColor.copy(alpha = 0.6f), style = Stroke(1.4f, join = StrokeJoin.Round))
        }

        // 9. Striped medieval tournament pavilion village behind the lists
        val tentShift = -camWorldX * ppu * 0.34f
        val tentSpecs = listOf(
            Triple(-5.4f, Color(0xFF752620), Color(0xFFCBBBA0)),
            Triple(-2.35f, Color(0xFF263B54), Color(0xFFCBBBA0)),
            Triple(-4.0f, Color(0xFF2F4A37), Color(0xFFCBB78E)),
            Triple(2.35f, Color(0xFF752620), Color(0xFFCBB78E)),
            Triple(4.05f, Color(0xFF492946), Color(0xFFD6AE5A)),
            Triple(5.55f, Color(0xFF752620), Color(0xFFCBBBA0)),
        )
        for ((idx, spec) in tentSpecs.withIndex()) {
            val (localX, mainCol, stripeCol) = spec
            val tx = vpX + localX * ppu + tentShift * 0.45f
            val tentW = (0.98f + (idx % 2) * 0.16f) * ppu
            val tentH = (0.82f + (idx % 3) * 0.12f) * ppu
            val wallTopY = baseY - tentH * 0.44f
            // Guy ropes staked out to the sides
            drawLine(inkColor.copy(alpha = 0.42f), Offset(tx - tentW * 0.42f, wallTopY), Offset(tx - tentW * 0.68f, baseY), strokeWidth = 1.3f)
            drawLine(inkColor.copy(alpha = 0.42f), Offset(tx + tentW * 0.42f, wallTopY), Offset(tx + tentW * 0.68f, baseY), strokeWidth = 1.3f)
            val tentBody = Path().apply {
                moveTo(tx - tentW * 0.48f, baseY)
                lineTo(tx - tentW * 0.44f, wallTopY)
                lineTo(tx, baseY - tentH)
                lineTo(tx + tentW * 0.44f, wallTopY)
                lineTo(tx + tentW * 0.48f, baseY)
                close()
            }
            drawPath(tentBody, mainCol)
            // Striped canvas gores
            for (g in listOf(-0.26f, 0f, 0.26f)) {
                val gore = Path().apply {
                    moveTo(tx, baseY - tentH)
                    lineTo(tx + tentW * (g - 0.08f), wallTopY)
                    lineTo(tx + tentW * (g - 0.09f), baseY)
                    lineTo(tx + tentW * (g + 0.09f), baseY)
                    lineTo(tx + tentW * (g + 0.08f), wallTopY)
                    close()
                }
                drawPath(gore, stripeCol.copy(alpha = if (g == 0f) 0.56f else 0.34f))
            }
            // Scalloped horizontal valance line
            drawLine(Color(0xFFD6AE5A).copy(alpha = 0.65f), Offset(tx - tentW * 0.45f, wallTopY), Offset(tx + tentW * 0.45f, wallTopY), strokeWidth = 2.4f)
            drawPath(tentBody, inkColor.copy(alpha = 0.65f), style = Stroke(width = 1.8f, join = StrokeJoin.Round))
            // Tent finial & rippling swallowtail pennant
            val poleTop = baseY - tentH - 0.38f * ppu
            drawLine(inkColor, Offset(tx, baseY - tentH), Offset(tx, poleTop), strokeWidth = 2.2f)
            drawCircle(Color(0xFFD6AE5A), 0.032f * ppu, Offset(tx, poleTop))
            val sway = sin(frameTimeSec * 2.6f + idx * 1.3f) * 0.07f * ppu
            val side = if (localX < 0) -1f else 1f
            val penn = Path().apply {
                moveTo(tx, poleTop + 2f)
                lineTo(tx + side * 0.32f * ppu + sway, poleTop + 0.08f * ppu)
                lineTo(tx + side * 0.18f * ppu + sway * 0.5f, poleTop + 0.13f * ppu)
                lineTo(tx + side * 0.30f * ppu + sway, poleTop + 0.18f * ppu)
                lineTo(tx, poleTop + 0.17f * ppu)
                close()
            }
            drawPath(penn, mainCol)
            drawPath(penn, inkColor.copy(alpha = 0.5f), style = Stroke(1.2f))
        }

        // Subtle horizon atmospheric haze separating background architecture from active arena
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(Color.Transparent, Color(0x4CB9AA8D), Color.Transparent),
                startY = horizonY - 1.25f * ppu,
                endY = horizonY + 0.22f * ppu,
            ),
            topLeft = Offset(0f, horizonY - 1.25f * ppu),
            size = Size(w, 1.47f * ppu),
        )
    }

    fun DrawScope.drawGrandstandsAndCrowd(
        w: Float,
        horizonY: Float,
        vpX: Float,
        ppu: Float,
        leftCornerX: Float,
        rightCornerX: Float,
        frameTimeSec: Float,
    ) {
        val woodDark = Color(0xFF2E2218)
        val woodMid = Color(0xFF4B3726)
        val woodHi = Color(0xFF6B4F37)
        val roofCol = Color(0xFF211B16)
        val clothColors = listOf(
            Color(0xFF7D2520),
            Color(0xFF2A3E57),
            Color(0xFF334B36),
            Color(0xFF5D462E),
            Color(0xFF4A2B45),
        )

        // Central rear Royal Canopy Viewing Box behind back fence
        val boxW = 3.2f * ppu
        val boxH = 0.96f * ppu
        val boxTopY = horizonY - boxH - 0.52f * ppu
        drawRect(woodDark, Offset(vpX - boxW * 0.5f, boxTopY), Size(boxW, boxH + 0.52f * ppu))
        drawRect(inkColor, Offset(vpX - boxW * 0.5f, boxTopY), Size(boxW, boxH + 0.52f * ppu), style = Stroke(2.2f))
        // Draped burgundy royal canopy & gold valance trim
        val canopy = Path().apply {
            moveTo(vpX - boxW * 0.56f, boxTopY)
            lineTo(vpX - boxW * 0.42f, boxTopY - 0.34f * ppu)
            lineTo(vpX + boxW * 0.42f, boxTopY - 0.34f * ppu)
            lineTo(vpX + boxW * 0.56f, boxTopY)
            close()
        }
        drawPath(canopy, Color(0xFF5F1A17))
        drawLine(Color(0xFFD6AE5A), Offset(vpX - boxW * 0.54f, boxTopY), Offset(vpX + boxW * 0.54f, boxTopY), strokeWidth = 3.2f)
        drawPath(canopy, inkColor, style = Stroke(2.2f, join = StrokeJoin.Round))
        // Royal nobles watching from the center box
        for (n in -4..4) {
            val nx = vpX + n * 0.30f * ppu
            val bob = abs(sin(frameTimeSec * 2.8f + n * 1.1f)) * 0.025f * ppu
            val nr = 0.068f * ppu
            val ny = horizonY - 0.78f * ppu - bob
            drawCircle(if (n == 0) Color(0xFFD6AE5A) else clothColors[abs(n) % clothColors.size], nr * 1.3f, Offset(nx, ny + nr * 1.6f))
            drawCircle(Color(0xFF1D1713), nr, Offset(nx, ny))
            if (n == 0) {
                // Tiny gold crown on the Lord Marshal
                drawRect(Color(0xFFEBC56A), Offset(nx - nr * 0.8f, ny - nr * 1.25f), Size(nr * 1.6f, nr * 0.55f))
            }
        }
        // Draped heraldic tapestry on front rail of royal box
        for (t in -1..1) {
            val tx = vpX + t * 0.88f * ppu
            val tapCol = if (t == 0) Color(0xFF7D1F1B) else Color(0xFF283E58)
            drawRect(tapCol, Offset(tx - 0.24f * ppu, horizonY - 0.56f * ppu), Size(0.48f * ppu, 0.44f * ppu))
            drawRect(Color(0xFFD6AE5A), Offset(tx - 0.24f * ppu, horizonY - 0.56f * ppu), Size(0.48f * ppu, 0.44f * ppu), style = Stroke(1.8f))
            // Heraldic diamond crest inside banner
            drawCircle(Color(0xFFD6AE5A), 0.075f * ppu, Offset(tx, horizonY - 0.35f * ppu))
        }

        // Flanking 3D perspective wooden spectator grandstands
        fun drawStandWing(anchorX: Float, isLeft: Boolean) {
            val sideSign = if (isLeft) -1f else 1f
            val outerX = if (isLeft) -80f else w + 80f
            val farY = horizonY
            val nearFactor = 1.56f
            val farTopY = horizonY - 1.18f * ppu
            val nearTopY = horizonY - 1.18f * ppu * nearFactor
            val roofTopFarY = farTopY - 0.40f * ppu
            val roofTopNearY = nearTopY - 0.40f * ppu * nearFactor

            val standWall = Path().apply {
                moveTo(anchorX, farY)
                lineTo(outerX, farY + 0.16f * ppu)
                lineTo(outerX, nearTopY)
                lineTo(anchorX, farTopY)
                close()
            }
            drawPath(standWall, woodDark.copy(alpha = 0.94f))

            // Stepped tiers + lively animated medieval spectators + waving arms
            for (row in 1..4) {
                val frac = row * 0.20f
                val ryFar = farY - (farY - farTopY) * frac
                val ryNear = (farY + 0.16f * ppu) - ((farY + 0.16f * ppu) - nearTopY) * frac
                drawLine(woodMid, Offset(anchorX, ryFar), Offset(outerX, ryNear), strokeWidth = 3f + row)
                val count = 9
                for (s in 0 until count) {
                    val u = (s + 0.42f) / count
                    val px = anchorX + (outerX - anchorX) * u
                    val py = ryFar + (ryNear - ryFar) * u
                    val cheer = abs(sin(frameTimeSec * (3.2f + (s % 3) * 0.8f) + s * 1.7f + row)) * 0.032f * ppu
                    val headR = (0.044f + u * 0.034f) * ppu
                    val tunic = clothColors[(s + row * 2 + if (isLeft) 0 else 1) % clothColors.size]
                    // Shoulders
                    drawRoundRect(
                        tunic,
                        Offset(px - headR * 1.15f, py - headR * 0.55f - cheer),
                        Size(headR * 2.3f, headR * 1.35f),
                        CornerRadius(4f, 4f),
                    )
                    // Raised cheering arm on select spectators
                    if ((s + row) % 3 == 0) {
                        val armUp = 0.09f * ppu + cheer * 1.5f
                        drawLine(tunic, Offset(px + headR * 0.9f, py - headR * 0.4f - cheer), Offset(px + headR * 1.3f, py - headR - armUp), strokeWidth = (headR * 0.55f).coerceAtLeast(2.2f), cap = StrokeCap.Round)
                    }
                    // Head silhouette
                    drawCircle(Color(0xFF1A1410), headR, Offset(px, py - headR * 1.45f - cheer))
                }
            }

            // Parapet banners draped along the front timber edge
            for (b in 0..2) {
                val u = 0.20f + b * 0.30f
                val bx = anchorX + (outerX - anchorX) * u
                val by = farY + 0.14f * ppu * u - 0.12f * ppu
                val bw = (0.28f + u * 0.18f) * ppu
                val bh = (0.44f + u * 0.14f) * ppu
                val col = if ((b + if (isLeft) 0 else 1) % 2 == 0) Color(0xFF7D2520) else Color(0xFF283E58)
                drawRect(col, Offset(bx - bw * 0.5f, by - bh), Size(bw, bh))
                drawRect(Color(0xFFD6AE5A), Offset(bx - bw * 0.5f, by - bh), Size(bw, bh), style = Stroke(1.8f))
            }

            // Pitched shingled timber roof converging along vanishing sightline
            val roof = Path().apply {
                moveTo(anchorX - sideSign * 0.10f * ppu, farTopY)
                lineTo(outerX, nearTopY)
                lineTo(outerX, roofTopNearY)
                lineTo(anchorX - sideSign * 0.06f * ppu, roofTopFarY)
                close()
            }
            drawPath(roof, roofCol)
            // Roof rafters receding into depth
            for (rf in 1..6) {
                val u = rf / 6f
                val xTop = (anchorX - sideSign * 0.06f * ppu) + (outerX - (anchorX - sideSign * 0.06f * ppu)) * u
                val xBot = (anchorX - sideSign * 0.10f * ppu) + (outerX - (anchorX - sideSign * 0.10f * ppu)) * u
                val yTop = roofTopFarY + (roofTopNearY - roofTopFarY) * u
                val yBot = farTopY + (nearTopY - farTopY) * u
                drawLine(Color(0xFF392B1F), Offset(xTop, yTop), Offset(xBot, yBot), strokeWidth = 2.0f + u * 1.4f)
            }
            drawLine(inkColor, Offset(anchorX - sideSign * 0.10f * ppu, farTopY), Offset(outerX, nearTopY), strokeWidth = 3f)

            // Heavy perspective timber support pillars with knee braces
            for (p in 0..4) {
                val u = p / 4f
                val pDepth = u * u * 0.52f + u * 0.48f
                val px = anchorX + (outerX - anchorX) * pDepth
                val pyBot = farY + 0.16f * ppu * pDepth
                val pyTop = farTopY + (nearTopY - farTopY) * pDepth
                val pw = (0.06f + u * 0.055f) * ppu
                drawLine(inkColor, Offset(px, pyBot), Offset(px, pyTop), strokeWidth = pw + 3f)
                drawLine(Color(0xFF281D15), Offset(px, pyBot), Offset(px, pyTop), strokeWidth = pw)
                drawLine(woodHi.copy(alpha = 0.42f), Offset(px - pw * 0.25f, pyBot), Offset(px - pw * 0.25f, pyTop), strokeWidth = pw * 0.22f)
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
    ) {
        // 1. Rich packed mud / earth plane gradient
        drawRect(
            brush = Brush.verticalGradient(
                colorStops = arrayOf(
                    0.00f to Color(0xFF645542),
                    0.16f to Color(0xFF524432),
                    0.44f to Color(0xFF3E3224),
                    0.78f to Color(0xFF281F16),
                    1.00f to Color(0xFF17110C),
                ),
                startY = groundSpanTop,
                endY = h,
            ),
            topLeft = Offset(0f, groundSpanTop),
            size = Size(w, h - groundSpanTop),
        )

        // 2. Beveled stone curb running along back edge of the tournament yard
        val curbH = (0.095f * ppu).coerceAtLeast(6f)
        drawRect(Color(0xFF47423C), Offset(0f, groundSpanTop - curbH * 0.2f), Size(w, curbH))
        var stoneX = wx(-9.6f)
        while (stoneX < w + 40f) {
            val sw = 0.56f * ppu
            if (stoneX > -sw) {
                drawRect(Color(0xFF5C554C), Offset(stoneX + 2f, groundSpanTop - curbH * 0.12f), Size(sw - 4f, curbH * 0.45f))
                drawLine(inkColor.copy(alpha = 0.65f), Offset(stoneX, groundSpanTop - curbH * 0.2f), Offset(stoneX, groundSpanTop + curbH * 0.8f), strokeWidth = 2f)
            }
            stoneX += sw
        }
        drawLine(inkColor.copy(alpha = 0.72f), Offset(0f, groundSpanTop + curbH * 0.8f), Offset(w, groundSpanTop + curbH * 0.8f), strokeWidth = 2.4f)

        // 3. Alternating compacted earth bands accelerating quadratically toward the camera
        val depthSteps = floatArrayOf(0.0f, 0.08f, 0.18f, 0.30f, 0.44f, 0.59f, 0.76f, 0.92f, 1.0f)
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

        // 4. Deep converging one-point perspective wagon ruts & churned mud lanes
        val denom = (floorTopY - vpY).coerceAtLeast(1f)
        val tTop = (groundSpanTop - vpY) / denom
        val tBot = (h - vpY) / denom
        for (i in -18..18) {
            val footX = wx(i * 0.72f)
            val backX = vpX + (footX - vpX) * tTop
            val nearX = vpX + (footX - vpX) * tBot
            val major = (i % 3 == 0)
            drawLine(
                color = if (major) Color(0xFF1D140D).copy(alpha = 0.42f) else Color(0xFF9E8A65).copy(alpha = 0.16f),
                start = Offset(backX, groundSpanTop),
                end = Offset(nearX, h),
                strokeWidth = if (major) 3.0f else 1.3f,
            )
            if (major) {
                // Warm highlight lip alongside major mud rut for crisp 3D relief
                drawLine(
                    color = Color(0x28B8A27A),
                    start = Offset(backX + 2f, groundSpanTop),
                    end = Offset(nearX + 4f, h),
                    strokeWidth = 1.5f,
                )
            }
        }

        // 5. Damp mud puddles reflecting faint amber sky light
        for (puddle in listOf(-2.8f to 0.35f, 1.95f to 0.55f, -0.65f to 0.78f, 3.6f to 0.42f)) {
            val px = wx(puddle.first)
            val u = puddle.second
            val py = groundSpanTop + (h - groundSpanTop) * (u * u * 0.6f + u * 0.4f)
            val rx = (0.34f + u * 0.28f) * ppu
            val ry = (0.045f + u * 0.042f) * ppu
            if (px in -rx..(w + rx)) {
                drawOval(Color(0x4516100C), Offset(px - rx, py - ry), Size(rx * 2f, ry * 2f))
                drawOval(Color(0x26928A7A), Offset(px - rx * 0.85f, py - ry * 0.7f), Size(rx * 1.7f, ry * 1.4f))
                drawOval(Color(0x2CEADAB8), Offset(px - rx * 0.42f, py - ry * 0.38f), Size(rx * 0.72f, ry * 0.48f))
            }
        }

        // 6. Weathered lime-chalk duel ring with compass ticks & center duel cross
        val centerX = wx(0f)
        val ringRx = 2.15f * ppu
        val ringRy = 0.26f * ppu
        val outerRingRx = 2.48f * ppu
        val outerRingRy = 0.31f * ppu
        drawOval(Color(0x22CFC2A4), Offset(centerX - outerRingRx, floorTopY - outerRingRy * 0.56f), Size(outerRingRx * 2f, outerRingRy * 1.38f), style = Stroke((0.025f * ppu).coerceIn(1.5f, 3.5f)))
        drawOval(Color(0x40D7C9AB), Offset(centerX - ringRx, floorTopY - ringRy * 0.55f), Size(ringRx * 2f, ringRy * 1.35f), style = Stroke((0.052f * ppu).coerceIn(2.2f, 5.5f)))
        // Center cross line receding into the vanishing point
        drawLine(Color(0x3CD7C9AB), Offset(vpX + (centerX - vpX) * tTop, groundSpanTop), Offset(vpX + (centerX - vpX) * tBot, h), strokeWidth = (0.032f * ppu).coerceIn(1.6f, 4f))
        // Horizontal fighting-line chalk ticks
        for (tick in listOf(-2.15f, -1.0f, 1.0f, 2.15f)) {
            val tx = wx(tick)
            drawLine(Color(0x34D7C9AB), Offset(tx, floorTopY - 0.04f * ppu), Offset(tx, floorTopY + 0.05f * ppu), strokeWidth = 2.5f)
        }

        // 7. Dense deterministic straw sheaves, flint pebbles, mud cracks & broken arrows
        for (k in 0 until 78) {
            val seedX = ((k * 43 % 100) / 100f - 0.5f) * 18f
            val u = (k * 61 % 100) / 100f
            val p = u * u * 0.65f + u * 0.35f
            val sy = groundSpanTop + (h - groundSpanTop) * p
            val sx = wx(seedX)
            if (sx !in -40f..(w + 40f)) continue
            val len = (0.055f + u * 0.19f) * ppu
            when (k % 5) {
                0 -> {
                    // Dark mud depression / flint stone
                    drawOval(Color(0x5217100B), Offset(sx - len * 0.45f, sy - len * 0.15f), Size(len * 0.9f, len * 0.30f))
                    drawOval(Color(0x3A6B6052), Offset(sx - len * 0.25f, sy - len * 0.14f), Size(len * 0.5f, len * 0.16f))
                }
                1, 2 -> {
                    // Scattered golden straw wisps
                    val tilt = (if (k % 2 == 0) 1f else -1f) * len * 0.15f
                    drawLine(Color(0x66BDA56E), Offset(sx - len * 0.5f, sy), Offset(sx + len * 0.5f, sy + tilt), strokeWidth = 1.2f + u * 1.7f, cap = StrokeCap.Round)
                    drawLine(Color(0x488E7948), Offset(sx - len * 0.25f, sy + tilt * 0.4f), Offset(sx + len * 0.35f, sy - tilt * 0.6f), strokeWidth = 1.0f + u * 1.1f, cap = StrokeCap.Round)
                }
                3 -> {
                    // Dry soil hairline crack
                    drawLine(Color(0x48140D08), Offset(sx - len * 0.3f, sy), Offset(sx, sy + len * 0.08f), strokeWidth = 1.4f)
                    drawLine(Color(0x48140D08), Offset(sx, sy + len * 0.08f), Offset(sx + len * 0.35f, sy - len * 0.05f), strokeWidth = 1.2f)
                }
                else -> {
                    // Tiny tuft of trampled grass near arena edges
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
    ) {
        val w = size.width
        val woodDark = Color(0xFF39291B)
        val woodMid = Color(0xFF5A422D)
        val woodHi = Color(0xFF836544)
        val ironCol = Color(0xFF221F1E)
        val backPostH = 0.68f * ppu
        val backPostW = (0.075f * ppu).coerceAtLeast(6f)
        val backTopRailY = backBaseY - backPostH * 0.80f
        val backLowRailY = backBaseY - backPostH * 0.36f
        val railThickness = (0.070f * ppu).coerceAtLeast(5f)

        // Props tucked right behind the back list fence (barrels, weapon rack, crate)
        for (barrelX in listOf(-3.8f, -3.42f, 3.65f)) {
            val bx = wx(barrelX)
            if (bx in -50f..(w + 50f)) {
                val bw = 0.28f * ppu
                val bh = 0.42f * ppu
                drawRoundRect(Color(0xFF47311E), Offset(bx - bw * 0.5f, backBaseY - bh), Size(bw, bh), CornerRadius(6f, 6f))
                drawLine(ironCol, Offset(bx - bw * 0.5f, backBaseY - bh * 0.72f), Offset(bx + bw * 0.5f, backBaseY - bh * 0.72f), strokeWidth = 2.6f)
                drawLine(ironCol, Offset(bx - bw * 0.5f, backBaseY - bh * 0.28f), Offset(bx + bw * 0.5f, backBaseY - bh * 0.28f), strokeWidth = 2.6f)
                drawRoundRect(inkColor, Offset(bx - bw * 0.5f, backBaseY - bh), Size(bw, bh), CornerRadius(6f, 6f), style = Stroke(2f))
            }
        }
        // Leaning wooden weapon rack with spears near back-right corner
        val rackX = wx(2.25f)
        if (rackX in -80f..(w + 80f)) {
            drawLine(inkColor, Offset(rackX - 0.36f * ppu, backBaseY), Offset(rackX - 0.30f * ppu, backBaseY - 0.86f * ppu), strokeWidth = 4.5f)
            drawLine(inkColor, Offset(rackX + 0.36f * ppu, backBaseY), Offset(rackX + 0.30f * ppu, backBaseY - 0.86f * ppu), strokeWidth = 4.5f)
            for (sp in -2..2) {
                val sx = rackX + sp * 0.11f * ppu
                drawLine(Color(0xFF5A422D), Offset(sx, backBaseY), Offset(sx + sp * 0.02f * ppu, backBaseY - 1.18f * ppu), strokeWidth = 2.6f)
                drawCircle(Color(0xFFB5BDC6), 0.03f * ppu, Offset(sx + sp * 0.02f * ppu, backBaseY - 1.20f * ppu))
            }
        }

        // Ground shadow strip directly under the back fence
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(Color(0x660A0704), Color.Transparent),
                startY = backBaseY - 2f,
                endY = backBaseY + 0.18f * ppu,
            ),
            topLeft = Offset(0f, backBaseY - 2f),
            size = Size(w, 0.20f * ppu),
        )

        // Back fence horizontal timber rails with wood-grain striations
        val xStart = wx(-PhysicsEngine.ARENA_HALF_WIDTH - 2.4f).coerceAtMost(-40f)
        val xEnd = wx(PhysicsEngine.ARENA_HALF_WIDTH + 2.4f).coerceAtLeast(w + 40f)
        fun drawBackRail(ry: Float) {
            drawRect(inkColor.copy(alpha = 0.82f), Offset(xStart, ry - 2f), Size(xEnd - xStart, railThickness + 4f))
            drawRect(woodMid, Offset(xStart, ry), Size(xEnd - xStart, railThickness))
            drawRect(woodHi.copy(alpha = 0.65f), Offset(xStart, ry), Size(xEnd - xStart, railThickness * 0.30f))
            drawLine(woodDark.copy(alpha = 0.55f), Offset(xStart, ry + railThickness * 0.65f), Offset(xEnd, ry + railThickness * 0.65f), strokeWidth = 1.5f)
        }
        drawBackRail(backTopRailY)
        drawBackRail(backLowRailY)

        // Back fence posts, diagonal X-braces, rope lashings, banners & burning iron braziers!
        var worldPostX = -7.2f
        var postIdx = 0
        while (worldPostX <= 7.21f) {
            val px = wx(worldPostX)
            if (px in -90f..(w + 90f)) {
                val isCorner = abs(abs(worldPostX) - PhysicsEngine.ARENA_HALF_WIDTH) < 0.45f
                val ph = if (isCorner) backPostH * 1.24f else backPostH
                val pw = if (isCorner) backPostW * 1.28f else backPostW
                val topY = backBaseY - ph

                val nextPx = wx(worldPostX + 1.2f)
                drawLine(woodDark, Offset(px, backTopRailY + railThickness * 0.5f), Offset(nextPx, backLowRailY + railThickness * 0.5f), strokeWidth = (0.042f * ppu).coerceAtLeast(3.2f))
                drawLine(woodDark.copy(alpha = 0.72f), Offset(px, backLowRailY + railThickness * 0.5f), Offset(nextPx, backTopRailY + railThickness * 0.5f), strokeWidth = (0.036f * ppu).coerceAtLeast(2.6f))

                // Post with beveled edge & iron strap bolts
                drawRect(inkColor.copy(alpha = 0.9f), Offset(px - pw * 0.5f - 2f, topY - 2f), Size(pw + 4f, ph + 4f))
                drawRect(woodDark, Offset(px - pw * 0.5f, topY), Size(pw, ph))
                drawRect(woodHi.copy(alpha = 0.58f), Offset(px - pw * 0.36f, topY), Size(pw * 0.28f, ph))
                drawCircle(ironCol, (pw * 0.16f).coerceAtLeast(2f), Offset(px, backTopRailY + railThickness * 0.5f))
                drawCircle(ironCol, (pw * 0.16f).coerceAtLeast(2f), Offset(px, backLowRailY + railThickness * 0.5f))

                // Mounted heraldic heater shield on alternating fence bays
                if (postIdx % 3 == 2 && !isCorner) {
                    val sx = (px + nextPx) * 0.5f
                    val sy = backTopRailY + railThickness * 2.2f
                    val sw = 0.20f * ppu
                    val sh = 0.24f * ppu
                    val shield = Path().apply {
                        moveTo(sx - sw * 0.5f, sy - sh * 0.4f)
                        lineTo(sx + sw * 0.5f, sy - sh * 0.4f)
                        quadraticTo(sx + sw * 0.46f, sy + sh * 0.25f, sx, sy + sh * 0.6f)
                        quadraticTo(sx - sw * 0.46f, sy + sh * 0.25f, sx - sw * 0.5f, sy - sh * 0.4f)
                        close()
                    }
                    drawPath(shield, if (postIdx % 2 == 0) Color(0xFF7D2520) else Color(0xFF283E58))
                    drawLine(Color(0xFFD6AE5A), Offset(sx, sy - sh * 0.38f), Offset(sx, sy + sh * 0.54f), strokeWidth = 2.4f)
                    drawPath(shield, inkColor, style = Stroke(2f, join = StrokeJoin.Round))
                }

                // Tall fluttering pennant poles
                if (postIdx % 3 == 1) {
                    val poleH = 0.80f * ppu
                    val poleTop = topY - poleH
                    drawLine(woodDark, Offset(px, topY), Offset(px, poleTop), strokeWidth = (0.026f * ppu).coerceAtLeast(2f))
                    drawCircle(Color(0xFFD6AE5A), 0.032f * ppu, Offset(px, poleTop))
                    val sway = sin(frameTimeSec * 2.6f + postIdx * 1.1f) * 0.09f * ppu
                    val flagColor = if (postIdx % 2 == 0) Color(0xFF83251F) else Color(0xFFA6813B)
                    val flag = Path().apply {
                        moveTo(px, poleTop + 2f)
                        quadraticTo(px + 0.26f * ppu, poleTop + 0.06f * ppu + sway * 0.3f, px + 0.52f * ppu + sway, poleTop + 0.14f * ppu)
                        lineTo(px + 0.05f * ppu, poleTop + 0.28f * ppu)
                        close()
                    }
                    drawPath(flag, flagColor.copy(alpha = 0.92f))
                    drawPath(flag, inkColor.copy(alpha = 0.6f), style = Stroke(width = 1.6f, join = StrokeJoin.Round))
                }

                // Burning forged iron braziers mounted at strategic posts for warm firelight
                if (isCorner || abs(worldPostX) < 1.3f) {
                    val bPoleTop = topY - 0.58f * ppu
                    drawLine(ironCol, Offset(px, topY), Offset(px, bPoleTop), strokeWidth = (0.035f * ppu).coerceAtLeast(3f))
                    // Iron fire basket
                    val bowl = Path().apply {
                        moveTo(px - 0.14f * ppu, bPoleTop - 0.08f * ppu)
                        lineTo(px + 0.14f * ppu, bPoleTop - 0.08f * ppu)
                        lineTo(px + 0.08f * ppu, bPoleTop + 0.04f * ppu)
                        lineTo(px - 0.08f * ppu, bPoleTop + 0.04f * ppu)
                        close()
                    }
                    drawPath(bowl, ironCol)
                    // Animated layered flame + warm glow pool
                    val flick = sin(frameTimeSec * 10.5f + postIdx * 2.3f) * 0.04f * ppu
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(Color(0x66FFA53B), Color(0x22E86B1A), Color.Transparent),
                            center = Offset(px, bPoleTop - 0.16f * ppu),
                            radius = 0.68f * ppu + flick,
                        ),
                        radius = 0.68f * ppu + flick,
                        center = Offset(px, bPoleTop - 0.16f * ppu),
                    )
                    val flame = Path().apply {
                        moveTo(px - 0.10f * ppu, bPoleTop - 0.08f * ppu)
                        quadraticTo(px - 0.06f * ppu, bPoleTop - 0.28f * ppu, px + flick * 0.8f, bPoleTop - 0.40f * ppu + flick)
                        quadraticTo(px + 0.08f * ppu, bPoleTop - 0.26f * ppu, px + 0.10f * ppu, bPoleTop - 0.08f * ppu)
                        close()
                    }
                    drawPath(flame, Color(0xFFE95C16))
                    drawCircle(Color(0xFFFFD15E), 0.068f * ppu, Offset(px + flick * 0.2f, bPoleTop - 0.14f * ppu))
                }
            }
            worldPostX += 1.2f
            postIdx++
        }

        // Angled 3D perspective LEFT & RIGHT wooden wing fences converging from (vpX, vpY)
        fun drawSideWing(cornerBackX: Float, isLeft: Boolean) {
            val sideSign = if (isLeft) -1f else 1f
            val depthSamples = 5
            data class PostGeom(val bx: Float, val by: Float, val topY: Float, val width: Float, val railH: Float, val depthScale: Float)

            val posts = ArrayList<PostGeom>(depthSamples)
            for (i in 0 until depthSamples) {
                val u = i.toFloat() / (depthSamples - 1)
                val p = u * u * 0.56f + u * 0.44f
                val by = backBaseY + (floorTopY + 0.58f * ppu - backBaseY) * p
                val perspFactor = ((by - vpY) / (backBaseY - vpY).coerceAtLeast(1f)).coerceIn(0.85f, 3.2f)
                val bx = vpX + (cornerBackX - vpX) * perspFactor + sideSign * (0.14f * ppu * u)
                val postH = backPostH * perspFactor * 1.08f
                val postW = backPostW * perspFactor * 1.18f
                val rH = railThickness * perspFactor * 1.08f
                posts.add(PostGeom(bx, by, by - postH, postW, rH, perspFactor))
            }

            // Cast polygon shadow on the mud along the side fence base
            val shadowPoly = Path().apply {
                val p0 = posts.first()
                val pLast = posts.last()
                moveTo(p0.bx, p0.by)
                lineTo(pLast.bx, pLast.by)
                lineTo(pLast.bx - sideSign * 0.40f * ppu, pLast.by + 0.16f * ppu)
                lineTo(p0.bx - sideSign * 0.12f * ppu, p0.by + 0.05f * ppu)
                close()
            }
            drawPath(shadowPoly, Color(0x52090604))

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
                    // Wood-grain streak running along perspective rail
                    drawLine(
                        Color(0x3820160E),
                        Offset(a.bx, ay + a.railH * 0.56f),
                        Offset(b.bx, by + b.railH * 0.56f),
                        strokeWidth = (1.6f * a.depthScale).coerceAtMost(3.5f),
                    )
                    drawLine(topHighlight, Offset(a.bx, ay + 1.5f), Offset(b.bx, by + 1.5f), strokeWidth = (2.4f * a.depthScale).coerceAtMost(5.2f))
                    drawPath(quad, inkColor.copy(alpha = 0.90f), style = Stroke(width = (2.1f * a.depthScale).coerceIn(2f, 4.6f), join = StrokeJoin.Round))
                }

                // Cross-brace plank behind main rails
                val aTop = a.topY + (a.by - a.topY) * 0.20f
                val aBot = a.topY + (a.by - a.topY) * 0.74f
                val bTop = b.topY + (b.by - b.topY) * 0.20f
                val bBot = b.topY + (b.by - b.topY) * 0.74f
                drawLine(woodDark, Offset(a.bx, aTop), Offset(b.bx, bBot), strokeWidth = (a.railH * 0.58f).coerceAtLeast(3f))
                drawLine(woodDark.copy(alpha = 0.85f), Offset(a.bx, aBot), Offset(b.bx, bTop), strokeWidth = (a.railH * 0.54f).coerceAtLeast(2.6f))

                drawTaperedRail(0.62f, woodDark, woodMid)
                drawTaperedRail(0.18f, woodMid, woodHi)

                // Draped heraldic cloth on mid-span bays
                if (i == 1 || i == 2) {
                    val mx = (a.bx + b.bx) * 0.5f
                    val my = ((a.topY + (a.by - a.topY) * 0.18f) + (b.topY + (b.by - b.topY) * 0.18f)) * 0.5f
                    val cw = abs(b.bx - a.bx) * 0.52f + 12f
                    val ch = (a.by - a.topY) * 0.52f
                    val cloth = Path().apply {
                        moveTo(mx - cw * 0.45f, my)
                        lineTo(mx + cw * 0.45f, my)
                        lineTo(mx + cw * 0.40f, my + ch)
                        lineTo(mx, my + ch * 1.15f)
                        lineTo(mx - cw * 0.40f, my + ch)
                        close()
                    }
                    drawPath(cloth, if (isLeft) Color(0xFF7D2520) else Color(0xFF283E58))
                    drawPath(cloth, Color(0xFFD6AE5A), style = Stroke(1.8f, join = StrokeJoin.Round))
                }
            }

            // Posts rendered back-to-front with wood bevels, forged iron bands & nail studs
            for (p in posts) {
                val strokeW = (2.1f * p.depthScale).coerceIn(2.2f, 5.0f)
                val postLeft = p.bx - p.width * 0.5f
                val postH = p.by - p.topY
                drawRect(inkColor, Offset(postLeft - strokeW * 0.5f, p.topY - strokeW * 0.5f), Size(p.width + strokeW, postH + strokeW))
                drawRect(woodDark, Offset(postLeft, p.topY), Size(p.width, postH))
                val litOffset = if (isLeft) p.width * 0.56f else 0f
                drawRect(woodMid, Offset(postLeft + litOffset, p.topY), Size(p.width * 0.44f, postH))
                drawRect(woodHi.copy(alpha = 0.56f), Offset(postLeft + p.width * 0.14f, p.topY), Size(p.width * 0.18f, postH))

                // Forged iron collar strap near top of each heavy post
                drawRect(ironCol, Offset(postLeft - 1f, p.topY + postH * 0.08f), Size(p.width + 2f, (postH * 0.06f).coerceAtLeast(3f)))

                val cap = Path().apply {
                    moveTo(postLeft - strokeW * 0.35f, p.topY)
                    lineTo(p.bx, p.topY - p.width * 0.36f)
                    lineTo(postLeft + p.width + strokeW * 0.35f, p.topY)
                    close()
                }
                drawPath(cap, woodHi)
                drawPath(cap, inkColor, style = Stroke(width = strokeW * 0.72f, join = StrokeJoin.Round))

                drawCircle(ironCol, (p.width * 0.14f).coerceAtLeast(2f), Offset(p.bx, p.topY + postH * 0.24f))
                drawCircle(ironCol, (p.width * 0.14f).coerceAtLeast(2f), Offset(p.bx, p.topY + postH * 0.68f))
            }
        }

        drawSideWing(leftCornerX, isLeft = true)
        drawSideWing(rightCornerX, isLeft = false)
    }

    /**
     * Subtle foreground diorama framing: swaying grass tufts at extreme lower corners
     * and crisp ground vignette so the arena feels deep and three-dimensional.
     */
    fun DrawScope.drawForegroundFraming(w: Float, h: Float, ppu: Float, frameTimeSec: Float) {
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(Color.Transparent, Color(0x5A0A0704)),
                startY = h * 0.84f,
                endY = h,
            ),
            topLeft = Offset(0f, h * 0.84f),
            size = Size(w, h * 0.16f),
        )
        // Swaying inked grass blades at extreme lower-left and lower-right edges only
        for (i in 0 until 14) {
            val isLeft = i < 7
            val idx = i % 7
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
