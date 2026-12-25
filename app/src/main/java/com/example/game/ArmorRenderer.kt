package com.example.game

import androidx.compose.ui.geometry.CornerRadius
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

/**
 * Bold black-ink Bloody Bastards + Half Sword detailed vector armor renderer.
 * Renders every HelmetPiece, ChestplatePiece, LeggingsPiece, and FootingsPiece distinctly,
 * both on live ragdoll fighters and as standalone Armory card icons.
 */
internal object ArmorRenderer {
    private val inkColor = Color(0xFF141110)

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

    private fun DrawScope.inkLine(a: Offset, b: Offset, width: Float, color: Color, inkW: Float, cap: StrokeCap = StrokeCap.Round) {
        drawLine(inkColor, a, b, strokeWidth = width + inkW * 2f, cap = cap)
        drawLine(color, a, b, strokeWidth = width, cap = cap)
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
        if (!chestplate.hasCape) return
        val base = overrideTunicHex?.let { shade(Color(it), 0.72f) } ?: Color(chestplate.capeColorHex)
        val trim = Color(chestplate.accentHex)
        val dark = shade(base, 0.65f)
        val path = Path().apply {
            moveTo(wx(capePoints[0].x), wy(capePoints[0].y))
            lineTo(wx(capePoints[1].x), wy(capePoints[1].y))
            lineTo(wx(capePoints[2].x), wy(capePoints[2].y))
            lineTo(wx(capePoints[3].x) - facing * 0.19f * ppu, wy(capePoints[3].y) + 0.03f * ppu)
            lineTo(wx(capePoints[3].x) - facing * 0.09f * ppu, wy(capePoints[3].y) - 0.04f * ppu)
            lineTo(wx(capePoints[3].x) - facing * 0.02f * ppu, wy(capePoints[3].y) + 0.02f * ppu)
            lineTo(wx(capePoints[2].x) - facing * 0.12f * ppu, wy(capePoints[2].y) - 0.06f * ppu)
            close()
        }
        drawPath(path, base.copy(alpha = 0.97f))
        // Vertical fold shadow
        drawLine(
            dark,
            Offset(wx(capePoints[1].x) - facing * 0.03f * ppu, wy(capePoints[1].y)),
            Offset(wx(capePoints[3].x) - facing * 0.11f * ppu, wy(capePoints[3].y) - 0.02f * ppu),
            strokeWidth = (0.04f * ppu).coerceAtLeast(3f),
        )
        // Gold heraldic trim on noble capes
        if (chestplate.torsoArmor >= 0.85f) {
            drawLine(
                trim,
                Offset(wx(capePoints[2].x), wy(capePoints[2].y)),
                Offset(wx(capePoints[3].x) - facing * 0.18f * ppu, wy(capePoints[3].y) + 0.02f * ppu),
                strokeWidth = (0.018f * ppu).coerceAtLeast(2f),
            )
        }
        drawPath(path, inkColor, style = Stroke(width = inkW, join = StrokeJoin.Round))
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
        val metalHi = shade(metal, 1.24f)
        val metalDk = shade(metal, 0.56f)
        val cloth = shade(Color(leggings.clothTintHex), dim)
        val accent = shade(Color(leggings.accentHex), dim)
        val leather = shade(Color(0xFF422C1D), dim)

        val thighW = (if (leggings.legsArmor >= 0.55f) 0.165f else 0.150f) * ppu
        val shinW = (if (leggings.legsArmor >= 0.65f) 0.138f else 0.125f) * ppu

        // Thigh cuisse base
        val thighBase = if (leggings.legsArmor >= 0.50f) metal else cloth
        inkLine(hip, knee, thighW, thighBase, inkW)

        // Thigh detailing by style
        val tMid = Offset((hip.x + knee.x) * 0.5f, (hip.y + knee.y) * 0.5f)
        val tAng = (atan2(knee.y - hip.y, knee.x - hip.x) * 180.0 / PI).toFloat() - 90f
        val tLen = (knee - hip).getDistance()
        rotate(tAng, pivot = tMid) {
            when (leggings.visual) {
                LegVisual.PADDED_CHAUSSES -> {
                    for (yOff in listOf(-0.28f, 0f, 0.28f)) {
                        drawLine(inkColor.copy(alpha = 0.45f), Offset(tMid.x - thighW * 0.45f, tMid.y + tLen * yOff), Offset(tMid.x + thighW * 0.45f, tMid.y + tLen * yOff), strokeWidth = 2f)
                    }
                    drawLine(inkColor.copy(alpha = 0.4f), Offset(tMid.x, tMid.y - tLen * 0.42f), Offset(tMid.x, tMid.y + tLen * 0.42f), strokeWidth = 2f)
                }
                LegVisual.CHAIN_CHAUSSES -> {
                    for (yOff in listOf(-0.3f, -0.1f, 0.1f, 0.3f)) {
                        for (xOff in listOf(-0.25f, 0f, 0.25f)) {
                            drawCircle(inkColor.copy(alpha = 0.45f), 0.018f * ppu, Offset(tMid.x + thighW * xOff, tMid.y + tLen * yOff), style = Stroke(1.3f))
                        }
                    }
                }
                LegVisual.SPLINTED_CUISSES -> {
                    for (xOff in listOf(-0.26f, 0.26f)) {
                        drawLine(metalHi, Offset(tMid.x + thighW * xOff, tMid.y - tLen * 0.42f), Offset(tMid.x + thighW * xOff, tMid.y + tLen * 0.42f), strokeWidth = 0.025f * ppu)
                    }
                    drawLine(leather, Offset(tMid.x - thighW * 0.48f, tMid.y), Offset(tMid.x + thighW * 0.48f, tMid.y), strokeWidth = 0.032f * ppu)
                }
                LegVisual.BRIGANDINE_LEGS -> {
                    for (yOff in listOf(-0.26f, 0f, 0.26f)) {
                        drawLine(inkColor.copy(alpha = 0.45f), Offset(tMid.x - thighW * 0.46f, tMid.y + tLen * yOff), Offset(tMid.x + thighW * 0.46f, tMid.y + tLen * yOff), strokeWidth = 1.8f)
                        drawCircle(accent, 0.014f * ppu, Offset(tMid.x - thighW * 0.22f, tMid.y + tLen * yOff))
                        drawCircle(accent, 0.014f * ppu, Offset(tMid.x + thighW * 0.22f, tMid.y + tLen * yOff))
                    }
                }
                LegVisual.FLUTED_LEG_PLATE, LegVisual.ROYAL_GILDED_LEGS -> {
                    for (xOff in listOf(-0.26f, 0f, 0.26f)) {
                        drawLine(if (xOff == 0f) metalHi else metalDk, Offset(tMid.x + thighW * xOff, tMid.y - tLen * 0.44f), Offset(tMid.x + thighW * xOff, tMid.y + tLen * 0.44f), strokeWidth = 0.022f * ppu)
                    }
                    if (leggings.visual == LegVisual.ROYAL_GILDED_LEGS) {
                        drawLine(accent, Offset(tMid.x - thighW * 0.48f, tMid.y - tLen * 0.34f), Offset(tMid.x + thighW * 0.48f, tMid.y - tLen * 0.34f), strokeWidth = 0.026f * ppu)
                        drawLine(accent, Offset(tMid.x - thighW * 0.48f, tMid.y + tLen * 0.34f), Offset(tMid.x + thighW * 0.48f, tMid.y + tLen * 0.34f), strokeWidth = 0.026f * ppu)
                    }
                }
                LegVisual.GOTHIC_CUISSES, LegVisual.MILANESE_LEGS, LegVisual.HALF_PLATE_LEGS, LegVisual.CHARRED_GREAVES -> {
                    drawLine(metalHi.copy(alpha = 0.8f), Offset(tMid.x + facing * thighW * 0.16f, tMid.y - tLen * 0.40f), Offset(tMid.x + facing * thighW * 0.14f, tMid.y + tLen * 0.38f), strokeWidth = 0.028f * ppu)
                    drawLine(leather, Offset(tMid.x - thighW * 0.5f, tMid.y + tLen * 0.06f), Offset(tMid.x + thighW * 0.5f, tMid.y + tLen * 0.06f), strokeWidth = 0.026f * ppu)
                    drawCircle(accent, 0.015f * ppu, Offset(tMid.x + facing * thighW * 0.3f, tMid.y + tLen * 0.06f))
                }
                else -> Unit
            }
        }

        // Shin greave base
        val shinBase = when {
            leggings.legsArmor >= 0.62f -> metal
            leggings.visual == LegVisual.LEATHER_GREAVES || leggings.visual == LegVisual.SPLINTED_CUISSES -> leather
            leggings.visual == LegVisual.CHAIN_CHAUSSES -> metalDk
            else -> cloth
        }
        inkLine(knee, foot, shinW, shinBase, inkW)

        // Shin detailing (straps, rivets, flutes, vertical steel shin ridge)
        val sMid = Offset((knee.x + foot.x) * 0.5f, (knee.y + foot.y) * 0.5f)
        val sAng = (atan2(foot.y - knee.y, foot.x - knee.x) * 180.0 / PI).toFloat() - 90f
        val sLen = (foot - knee).getDistance()
        rotate(sAng, pivot = sMid) {
            when {
                leggings.legsArmor >= 0.65f -> {
                    drawLine(metalHi.copy(alpha = 0.85f), Offset(sMid.x + facing * shinW * 0.18f, sMid.y - sLen * 0.42f), Offset(sMid.x + facing * shinW * 0.14f, sMid.y + sLen * 0.42f), strokeWidth = 0.026f * ppu)
                    if (leggings.visual == LegVisual.ROYAL_GILDED_LEGS) {
                        drawLine(accent, Offset(sMid.x - shinW * 0.45f, sMid.y - sLen * 0.25f), Offset(sMid.x + shinW * 0.45f, sMid.y - sLen * 0.25f), strokeWidth = 0.022f * ppu)
                        drawLine(accent, Offset(sMid.x - shinW * 0.45f, sMid.y + sLen * 0.25f), Offset(sMid.x + shinW * 0.45f, sMid.y + sLen * 0.25f), strokeWidth = 0.022f * ppu)
                    } else if (leggings.visual == LegVisual.CHARRED_GREAVES) {
                        drawCircle(accent, 0.014f * ppu, Offset(sMid.x, sMid.y - sLen * 0.24f))
                        drawCircle(accent, 0.014f * ppu, Offset(sMid.x, sMid.y + sLen * 0.24f))
                    } else {
                        drawLine(leather, Offset(sMid.x - shinW * 0.48f, sMid.y - sLen * 0.18f), Offset(sMid.x + shinW * 0.48f, sMid.y - sLen * 0.18f), strokeWidth = 0.022f * ppu)
                        drawLine(leather, Offset(sMid.x - shinW * 0.48f, sMid.y + sLen * 0.22f), Offset(sMid.x + shinW * 0.48f, sMid.y + sLen * 0.22f), strokeWidth = 0.022f * ppu)
                    }
                }
                leggings.visual == LegVisual.LEATHER_GREAVES -> {
                    for (yOff in listOf(-0.24f, 0f, 0.24f)) {
                        drawLine(inkColor, Offset(sMid.x - shinW * 0.48f, sMid.y + sLen * yOff), Offset(sMid.x + shinW * 0.48f, sMid.y + sLen * yOff), strokeWidth = 0.022f * ppu)
                        drawCircle(accent, 0.014f * ppu, Offset(sMid.x + facing * shinW * 0.2f, sMid.y + sLen * yOff))
                    }
                }
                leggings.visual == LegVisual.WOOL_HOSE -> {
                    drawLine(leather, Offset(sMid.x - shinW * 0.45f, sMid.y - sLen * 0.30f), Offset(sMid.x + shinW * 0.45f, sMid.y - sLen * 0.20f), strokeWidth = 0.020f * ppu)
                }
                else -> Unit
            }
        }

        // Articulated poleyn knee cop with side wings on armored leggings
        if (leggings.legsArmor >= 0.48f) {
            val kr = 0.088f * ppu
            // Side wing flare
            val wing = Path().apply {
                moveTo(knee.x - facing * kr * 0.9f, knee.y - kr * 0.6f)
                lineTo(knee.x - facing * kr * 1.45f, knee.y)
                lineTo(knee.x - facing * kr * 0.9f, knee.y + kr * 0.6f)
                close()
            }
            if (leggings.legsArmor >= 0.72f) {
                drawPath(wing, metalDk)
                drawPath(wing, inkColor, style = Stroke(inkW * 0.75f, join = StrokeJoin.Round))
            }
            drawCircle(inkColor, kr + inkW * 0.7f, knee)
            drawCircle(metal, kr, knee)
            drawArc(metalHi, if (facing > 0) -90f else 90f, 180f, true, Offset(knee.x - kr * 0.9f, knee.y - kr * 0.9f), Size(kr * 1.8f, kr * 1.8f))
            drawCircle(accent, kr * 0.22f, knee)
            if (leggings.visual == LegVisual.ROYAL_GILDED_LEGS) {
                drawCircle(accent, kr, knee, style = Stroke(width = (0.018f * ppu).coerceAtLeast(2f)))
            }
        }

        // Footing / Sabaton / Boot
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
        val metalHi = shade(metal, 1.24f)
        val leather = shade(Color(footings.leatherHex), dim)
        val accent = shade(Color(footings.accentHex), dim)
        val isArmored = footings.footArmor >= 0.45f
        val base = if (isArmored) metal else leather

        val toeLen = when (footings.visual) {
            FootVisual.POULAINE_SABATONS -> 0.27f * ppu
            FootVisual.BROAD_SABATONS -> 0.20f * ppu
            FootVisual.SPURRED_SABATONS, FootVisual.ROYAL_GILDED_BOOTS, FootVisual.GOTHIC_SABATONS -> 0.21f * ppu
            else -> 0.17f * ppu
        }
        val footH = when (footings.visual) {
            FootVisual.BROAD_SABATONS -> 0.115f * ppu
            else -> 0.095f * ppu
        }

        val shoePath = Path().apply {
            moveTo(foot.x - facing * 0.065f * ppu, foot.y + footH * 0.48f)
            lineTo(foot.x - facing * 0.068f * ppu, foot.y - footH * 0.56f)
            lineTo(foot.x + facing * 0.055f * ppu, foot.y - footH * 0.54f)
            when (footings.visual) {
                FootVisual.POULAINE_SABATONS -> {
                    lineTo(foot.x + facing * toeLen, foot.y + footH * 0.18f)
                    lineTo(foot.x + facing * (toeLen * 0.85f), foot.y + footH * 0.48f)
                }
                FootVisual.BROAD_SABATONS -> {
                    lineTo(foot.x + facing * toeLen, foot.y - footH * 0.22f)
                    lineTo(foot.x + facing * (toeLen * 1.04f), foot.y + footH * 0.48f)
                }
                else -> {
                    quadraticTo(
                        foot.x + facing * (toeLen * 0.88f), foot.y - footH * 0.35f,
                        foot.x + facing * toeLen, foot.y + footH * 0.48f,
                    )
                }
            }
            close()
        }

        drawPath(shoePath, base)
        // Thick inked sole
        drawLine(
            inkColor,
            Offset(foot.x - facing * 0.068f * ppu, foot.y + footH * 0.46f),
            Offset(foot.x + facing * (toeLen * 0.96f), foot.y + footH * 0.46f),
            strokeWidth = (0.028f * ppu).coerceAtLeast(2.6f),
        )

        // Piece-specific surface details
        when (footings.visual) {
            FootVisual.WRAPPED_BOOTS -> {
                for (f in listOf(0.1f, 0.35f, 0.6f)) {
                    drawLine(accent, Offset(foot.x + facing * toeLen * (f - 0.1f), foot.y - footH * 0.42f), Offset(foot.x + facing * toeLen * f, foot.y + footH * 0.38f), strokeWidth = 0.018f * ppu)
                }
            }
            FootVisual.CUFFED_BOOTS -> {
                drawLine(accent, Offset(foot.x - facing * 0.065f * ppu, foot.y - footH * 0.56f), Offset(foot.x + facing * 0.065f * ppu, foot.y - footH * 0.56f), strokeWidth = 0.042f * ppu)
            }
            FootVisual.BUCKLED_RIDING -> {
                drawLine(inkColor, Offset(foot.x - facing * 0.055f * ppu, foot.y - footH * 0.25f), Offset(foot.x + facing * 0.08f * ppu, foot.y - footH * 0.25f), strokeWidth = 0.022f * ppu)
                drawRect(accent, Offset(foot.x + facing * 0.01f * ppu - 3f, foot.y - footH * 0.34f), Size(0.032f * ppu, 0.032f * ppu))
            }
            FootVisual.IRON_SHOD_BOOTS -> {
                drawArc(metalHi, if (facing > 0) -90f else 90f, 180f, true, Offset(foot.x + facing * (toeLen * 0.52f) - 0.045f * ppu, foot.y - footH * 0.18f), Size(0.09f * ppu, footH * 0.66f))
            }
            FootVisual.MAIL_SABATONS -> {
                for (f in listOf(0.0f, 0.28f, 0.56f)) {
                    drawCircle(inkColor.copy(alpha = 0.5f), 0.016f * ppu, Offset(foot.x + facing * toeLen * f, foot.y + 0.01f * ppu), style = Stroke(1.3f))
                }
            }
            FootVisual.SOLDIER_SABATONS, FootVisual.BROAD_SABATONS, FootVisual.GOTHIC_SABATONS,
            FootVisual.SPURRED_SABATONS, FootVisual.POULAINE_SABATONS, FootVisual.ROYAL_GILDED_BOOTS,
            -> {
                // Articulated sabaton lames
                for (f in listOf(0.18f, 0.40f, 0.62f)) {
                    drawLine(
                        inkColor.copy(alpha = 0.7f),
                        Offset(foot.x + facing * (toeLen * f), foot.y - footH * 0.34f),
                        Offset(foot.x + facing * (toeLen * f - facing * 0.02f * ppu), foot.y + footH * 0.38f),
                        strokeWidth = (0.016f * ppu).coerceAtLeast(1.5f),
                    )
                }
                drawLine(
                    metalHi.copy(alpha = 0.85f),
                    Offset(foot.x + facing * 0.02f * ppu, foot.y - footH * 0.32f),
                    Offset(foot.x + facing * (toeLen * 0.84f), foot.y + footH * 0.06f),
                    strokeWidth = (0.020f * ppu).coerceAtLeast(1.6f),
                )
                if (footings.visual == FootVisual.ROYAL_GILDED_BOOTS) {
                    drawLine(accent, Offset(foot.x - facing * 0.055f * ppu, foot.y - footH * 0.50f), Offset(foot.x + facing * 0.06f * ppu, foot.y - footH * 0.50f), strokeWidth = 0.025f * ppu)
                }
            }
            else -> Unit
        }

        drawPath(shoePath, inkColor, style = Stroke(width = inkW * 0.9f, join = StrokeJoin.Round))

        // Brass rowel spurs on knight/royal/buckled boots
        if (footings.visual == FootVisual.SPURRED_SABATONS || footings.visual == FootVisual.ROYAL_GILDED_BOOTS || footings.visual == FootVisual.BUCKLED_RIDING || footings.visual == FootVisual.POULAINE_SABATONS) {
            val heel = Offset(foot.x - facing * 0.065f * ppu, foot.y + footH * 0.14f)
            val spurTip = Offset(heel.x - facing * 0.065f * ppu, heel.y)
            drawLine(inkColor, heel, spurTip, strokeWidth = (0.022f * ppu).coerceAtLeast(2.2f))
            drawLine(accent, heel, spurTip, strokeWidth = (0.014f * ppu).coerceAtLeast(1.4f))
            drawCircle(inkColor, 0.026f * ppu, spurTip)
            drawCircle(accent, 0.018f * ppu, spurTip)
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
        val metalHi = shade(metal, 1.25f)
        val metalDk = shade(metal, 0.56f)
        val tunic = overrideTunicHex?.let { Color(it) } ?: Color(chestplate.tunicColorHex)
        val accent = Color(chestplate.accentHex)
        val leather = Color(0xFF3E291B)

        val baseColor = when {
            isFlashing -> Color(0xFFE05A47)
            chestplate.torsoArmor >= 0.72f && chestplate.visual != ChestVisual.TEMPLAR_SURCOAT -> metal
            else -> tunic
        }

        // Chainmail hauberk skirt behind belt for medium+ chestplates
        if (chestplate.torsoArmor >= 0.45f) {
            inkLine(pelvis, Offset(pelvis.x, pelvis.y + 0.19f * ppu), 0.29f * ppu, Color(0xFF4F535C), inkW)
        }

        val mid = Offset((pelvis.x + chest.x) * 0.5f, (pelvis.y + chest.y) * 0.5f)
        val angleDeg = (atan2(chest.y - pelvis.y, chest.x - pelvis.x) * 180.0 / PI).toFloat() + 90f
        val torsoH = (pelvis - chest).getDistance() * 1.26f
        val torsoW = (if (chestplate.torsoArmor >= 0.70f) 0.41f else 0.36f) * ppu

        rotate(degrees = angleDeg, pivot = mid) {
            val cr = CornerRadius(torsoW * 0.24f, torsoW * 0.24f)
            drawRoundRect(inkColor, Offset(mid.x - torsoW * 0.5f - inkW, mid.y - torsoH * 0.5f - inkW), Size(torsoW + inkW * 2f, torsoH + inkW * 2f), cr)
            drawRoundRect(baseColor, Offset(mid.x - torsoW * 0.5f, mid.y - torsoH * 0.5f), Size(torsoW, torsoH), cr)
            // Back cel shadow
            drawRect(inkColor.copy(alpha = 0.22f), Offset(mid.x - torsoW * 0.48f, mid.y - torsoH * 0.46f), Size(torsoW * 0.28f, torsoH * 0.90f))

            when (chestplate.visual) {
                ChestVisual.LINEN_SHIRT -> {
                    // Rawhide apron
                    drawRect(Color(0xFF563C28), Offset(mid.x - torsoW * 0.38f, mid.y - torsoH * 0.16f), Size(torsoW * 0.76f, torsoH * 0.62f))
                    drawRect(inkColor, Offset(mid.x - torsoW * 0.38f, mid.y - torsoH * 0.16f), Size(torsoW * 0.76f, torsoH * 0.62f), style = Stroke(2f))
                    // V-neck collar lace
                    drawLine(inkColor, Offset(mid.x - torsoW * 0.14f, mid.y - torsoH * 0.48f), Offset(mid.x, mid.y - torsoH * 0.20f), strokeWidth = 2.4f)
                    drawLine(inkColor, Offset(mid.x + torsoW * 0.14f, mid.y - torsoH * 0.48f), Offset(mid.x, mid.y - torsoH * 0.20f), strokeWidth = 2.4f)
                }
                ChestVisual.QUILTED_GAMBESON -> {
                    for (x in listOf(-0.28f, 0f, 0.28f)) {
                        drawLine(inkColor.copy(alpha = 0.5f), Offset(mid.x + torsoW * x, mid.y - torsoH * 0.46f), Offset(mid.x + torsoW * x, mid.y + torsoH * 0.38f), strokeWidth = 2.2f)
                    }
                    for (y in listOf(-0.24f, 0f, 0.22f)) {
                        drawLine(inkColor.copy(alpha = 0.35f), Offset(mid.x - torsoW * 0.46f, mid.y + torsoH * y), Offset(mid.x + torsoW * 0.46f, mid.y + torsoH * y), strokeWidth = 1.8f)
                    }
                }
                ChestVisual.LEATHER_JERKIN -> {
                    // Cross harness straps & brass studs
                    drawLine(inkColor, Offset(mid.x - torsoW * 0.45f, mid.y - torsoH * 0.42f), Offset(mid.x + torsoW * 0.45f, mid.y + torsoH * 0.22f), strokeWidth = 0.042f * ppu)
                    drawLine(Color(0xFF332014), Offset(mid.x - torsoW * 0.45f, mid.y - torsoH * 0.42f), Offset(mid.x + torsoW * 0.45f, mid.y + torsoH * 0.22f), strokeWidth = 0.028f * ppu)
                    for (ry in listOf(-0.28f, -0.04f, 0.18f)) {
                        for (rx in listOf(-0.26f, 0.26f)) {
                            drawCircle(accent, 0.017f * ppu, Offset(mid.x + torsoW * rx, mid.y + torsoH * ry))
                        }
                    }
                }
                ChestVisual.CHAIN_HAUBERK -> {
                    for (ry in listOf(-0.34f, -0.18f, -0.02f, 0.14f, 0.30f)) {
                        for (rx in listOf(-0.30f, -0.10f, 0.10f, 0.30f)) {
                            drawCircle(inkColor.copy(alpha = 0.48f), 0.022f * ppu, Offset(mid.x + torsoW * rx, mid.y + torsoH * ry), style = Stroke(1.5f))
                        }
                    }
                    // Heraldic belt trim
                    drawRect(tunic, Offset(mid.x - torsoW * 0.48f, mid.y + torsoH * 0.26f), Size(torsoW * 0.96f, torsoH * 0.18f))
                }
                ChestVisual.RIVETED_BRIGANDINE -> {
                    for (ry in listOf(-0.32f, -0.14f, 0.04f, 0.20f)) {
                        drawLine(inkColor.copy(alpha = 0.5f), Offset(mid.x - torsoW * 0.47f, mid.y + torsoH * ry), Offset(mid.x + torsoW * 0.47f, mid.y + torsoH * ry), strokeWidth = 2f)
                        for (rx in listOf(-0.30f, 0f, 0.30f)) {
                            drawCircle(inkColor, 0.022f * ppu, Offset(mid.x + torsoW * rx, mid.y + torsoH * ry))
                            drawCircle(accent, 0.016f * ppu, Offset(mid.x + torsoW * rx, mid.y + torsoH * ry))
                        }
                    }
                }
                ChestVisual.COAT_OF_PLATES -> {
                    for (rx in listOf(-0.32f, -0.11f, 0.11f, 0.32f)) {
                        drawRect(metalDk, Offset(mid.x + torsoW * rx - 0.032f * ppu, mid.y - torsoH * 0.40f), Size(0.064f * ppu, torsoH * 0.58f))
                        drawRect(inkColor, Offset(mid.x + torsoW * rx - 0.032f * ppu, mid.y - torsoH * 0.40f), Size(0.064f * ppu, torsoH * 0.58f), style = Stroke(1.5f))
                        drawCircle(accent, 0.013f * ppu, Offset(mid.x + torsoW * rx, mid.y - torsoH * 0.26f))
                        drawCircle(accent, 0.013f * ppu, Offset(mid.x + torsoW * rx, mid.y + torsoH * 0.08f))
                    }
                }
                ChestVisual.TEMPLAR_SURCOAT -> {
                    // Bold crimson Templar cross over bone tabard
                    val cw = 0.058f * ppu
                    val crossCol = accent
                    drawRect(crossCol, Offset(mid.x + facing * 0.02f * ppu - cw * 0.5f, mid.y - torsoH * 0.36f), Size(cw, torsoH * 0.56f))
                    drawRect(crossCol, Offset(mid.x + facing * 0.02f * ppu - torsoW * 0.28f, mid.y - torsoH * 0.20f), Size(torsoW * 0.56f, cw))
                    drawRect(inkColor, Offset(mid.x + facing * 0.02f * ppu - cw * 0.5f, mid.y - torsoH * 0.36f), Size(cw, torsoH * 0.56f), style = Stroke(1.4f))
                    drawLine(inkColor, Offset(mid.x - torsoW * 0.48f, mid.y + torsoH * 0.36f), Offset(mid.x + torsoW * 0.48f, mid.y + torsoH * 0.36f), strokeWidth = 2f)
                }
                ChestVisual.HALF_PLATE, ChestVisual.GOTHIC_CUIRASS, ChestVisual.MILANESE_PLATE -> {
                    // Sculpted breastplate specular & articulated fauld waist lames
                    drawLine(metalHi.copy(alpha = 0.9f), Offset(mid.x + facing * torsoW * 0.14f, mid.y - torsoH * 0.39f), Offset(mid.x + facing * torsoW * 0.08f, mid.y + torsoH * 0.12f), strokeWidth = 0.044f * ppu, cap = StrokeCap.Square)
                    drawLine(inkColor, Offset(mid.x - torsoW * 0.48f, mid.y + torsoH * 0.04f), Offset(mid.x + torsoW * 0.48f, mid.y + torsoH * 0.04f), strokeWidth = inkW * 0.85f)
                    drawLine(inkColor, Offset(mid.x - torsoW * 0.48f, mid.y + torsoH * 0.16f), Offset(mid.x + torsoW * 0.48f, mid.y + torsoH * 0.16f), strokeWidth = inkW * 0.72f)
                    // Tasset plates hanging below belt
                    for (side in listOf(-0.26f, 0.26f)) {
                        drawRoundRect(metalDk, Offset(mid.x + torsoW * side - 0.068f * ppu, mid.y + torsoH * 0.28f), Size(0.136f * ppu, 0.12f * ppu), CornerRadius(6f, 6f))
                        drawRoundRect(inkColor, Offset(mid.x + torsoW * side - 0.068f * ppu, mid.y + torsoH * 0.28f), Size(0.136f * ppu, 0.12f * ppu), CornerRadius(6f, 6f), style = Stroke(inkW * 0.7f))
                        drawCircle(accent, 0.015f * ppu, Offset(mid.x + torsoW * side, mid.y + torsoH * 0.39f))
                    }
                    if (chestplate.visual == ChestVisual.MILANESE_PLATE) {
                        // Lance rest hook
                        drawRect(accent, Offset(mid.x + facing * torsoW * 0.32f, mid.y - torsoH * 0.22f), Size(0.05f * ppu, 0.032f * ppu))
                    }
                }
                ChestVisual.EXECUTIONER_HARNESS -> {
                    // X-shaped iron ribs + glowing ember trim
                    drawLine(inkColor, Offset(mid.x - torsoW * 0.42f, mid.y - torsoH * 0.40f), Offset(mid.x + torsoW * 0.42f, mid.y + torsoH * 0.14f), strokeWidth = 0.034f * ppu)
                    drawLine(inkColor, Offset(mid.x + torsoW * 0.42f, mid.y - torsoH * 0.40f), Offset(mid.x - torsoW * 0.42f, mid.y + torsoH * 0.14f), strokeWidth = 0.034f * ppu)
                    for (rx in listOf(-0.28f, 0f, 0.28f)) {
                        drawCircle(accent, 0.019f * ppu, Offset(mid.x + torsoW * rx, mid.y + torsoH * 0.38f))
                    }
                }
                ChestVisual.FLUTED_MAXIMILIAN, ChestVisual.ROYAL_GILDED, ChestVisual.IMPERIAL_BLACK -> {
                    // Radiating Maximilian flutes
                    for (rx in listOf(-0.28f, -0.10f, 0.10f, 0.28f)) {
                        drawLine(
                            if (chestplate.visual == ChestVisual.ROYAL_GILDED || chestplate.visual == ChestVisual.IMPERIAL_BLACK) accent.copy(alpha = 0.85f) else metalHi.copy(alpha = 0.85f),
                            Offset(mid.x + torsoW * rx * 1.15f, mid.y - torsoH * 0.40f),
                            Offset(mid.x + torsoW * rx * 0.55f, mid.y + torsoH * 0.14f),
                            strokeWidth = (0.018f * ppu).coerceAtLeast(1.8f),
                        )
                    }
                    // Gold roped chest collar & filigree border
                    drawLine(accent, Offset(mid.x - torsoW * 0.45f, mid.y - torsoH * 0.45f), Offset(mid.x + torsoW * 0.45f, mid.y - torsoH * 0.45f), strokeWidth = 0.034f * ppu)
                    drawLine(inkColor, Offset(mid.x - torsoW * 0.48f, mid.y + torsoH * 0.06f), Offset(mid.x + torsoW * 0.48f, mid.y + torsoH * 0.06f), strokeWidth = inkW * 0.85f)
                    for (side in listOf(-0.26f, 0.26f)) {
                        drawRoundRect(metalDk, Offset(mid.x + torsoW * side - 0.072f * ppu, mid.y + torsoH * 0.28f), Size(0.144f * ppu, 0.13f * ppu), CornerRadius(6f, 6f))
                        drawRoundRect(accent, Offset(mid.x + torsoW * side - 0.072f * ppu, mid.y + torsoH * 0.28f), Size(0.144f * ppu, 0.13f * ppu), CornerRadius(6f, 6f), style = Stroke(2.2f))
                    }
                }
            }

            // Leather sword belt + bold brass buckle
            drawRect(inkColor, Offset(mid.x - torsoW * 0.53f - 2f, mid.y + torsoH * 0.20f - 2f), Size(torsoW * 1.06f + 4f, 0.068f * ppu + 4f))
            drawRect(leather, Offset(mid.x - torsoW * 0.53f, mid.y + torsoH * 0.20f), Size(torsoW * 1.06f, 0.068f * ppu))
            drawRect(accent, Offset(mid.x - 0.038f * ppu, mid.y + torsoH * 0.19f), Size(0.076f * ppu, 0.088f * ppu))
            drawRect(inkColor, Offset(mid.x - 0.038f * ppu, mid.y + torsoH * 0.19f), Size(0.076f * ppu, 0.088f * ppu), style = Stroke(2.2f))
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
        val metalHi = shade(metal, 1.24f)
        val metalDk = shade(metal, 0.56f)
        val tunic = shade(Color(chestplate.tunicColorHex), dim)
        val accent = shade(Color(chestplate.accentHex), dim)
        val leather = shade(Color(0xFF422C1D), dim)

        val isArmored = chestplate.armsArmor >= 0.42f
        val upperCol = if (isArmored) metal else tunic
        val lowerCol = if (isArmored) metal else leather

        inkLine(shoulder, elbow, (if (isBackArm) 0.125f else 0.140f) * ppu, upperCol, inkW)
        inkLine(elbow, hand, (if (isBackArm) 0.110f else 0.118f) * ppu, lowerCol, inkW)

        // Pauldrons, besagew rondel, couter elbow cop, and gauntlet for front arm (or high plate)
        if (!isBackArm && chestplate.armsArmor >= 0.45f) {
            val pr = 0.116f * ppu
            drawCircle(inkColor, pr + inkW * 0.65f, shoulder)
            drawCircle(metal, pr, shoulder)
            drawArc(metalHi, if (facing > 0) -120f else -60f, 180f, true, Offset(shoulder.x - pr * 0.9f, shoulder.y - pr * 0.9f), Size(pr * 1.8f, pr * 1.8f))
            // Layered pauldron lames
            drawArc(inkColor, 15f, 150f, false, Offset(shoulder.x - pr * 0.85f, shoulder.y - pr * 0.42f), Size(pr * 1.7f, pr * 1.2f), style = Stroke(2.2f))
            if (chestplate.armsArmor >= 0.80f) {
                // Rondel besagew with gold boss
                val rondel = Offset(shoulder.x + facing * 0.045f * ppu, shoulder.y + 0.03f * ppu)
                drawCircle(inkColor, 0.056f * ppu, rondel)
                drawCircle(metalDk, 0.044f * ppu, rondel)
                drawCircle(accent, 0.022f * ppu, rondel)
            }
            // Couter elbow wing
            val er = 0.072f * ppu
            drawCircle(inkColor, er + inkW * 0.5f, elbow)
            drawCircle(metalDk, er, elbow)
            drawCircle(accent, er * 0.28f, elbow)
        }

        // Hand / articulated gauntlet
        val hr = (if (isBackArm) 0.058f else 0.068f) * ppu
        drawCircle(inkColor, hr + inkW * 0.5f, hand)
        drawCircle(if (isArmored) metalHi else leather, hr, hand)
        if (isArmored && chestplate.armsArmor >= 0.80f) {
            drawCircle(accent, hr * 0.34f, hand)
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
        val metalHi = shade(metal, 1.26f)
        val metalDk = shade(metal, 0.55f)
        val cloth = Color(helmet.clothTintHex)
        val accent = Color(helmet.accentHex)
        val skin = Color(0xFFCDA586)
        val r = 0.160f * ppu

        if (isFlashing) {
            drawCircle(Color(0xFFFF4D40).copy(alpha = 0.62f), r * 1.48f, head)
        }

        // Sweeping feather plume behind plumed helms
        if (helmet.hasPlume) {
            val plumeCol = when {
                isBoss -> Color(0xFFF0CB70)
                helmet.visual == HelmetVisual.CROWNED_JOUST -> Color(0xFFF0CB70)
                isPlayer -> Color(0xFFD6AE5A)
                else -> Color(0xFF9E1F1A)
            }
            val plume = Path().apply {
                moveTo(head.x - facing * r * 0.25f, head.y - r * 1.04f)
                quadraticTo(head.x - facing * r * 1.65f, head.y - r * 1.72f, head.x - facing * r * 2.04f, head.y - r * 0.52f)
                quadraticTo(head.x - facing * r * 1.08f, head.y - r * 0.80f, head.x - facing * r * 0.15f, head.y - r * 0.85f)
                close()
            }
            drawPath(plume, plumeCol)
            drawPath(plume, inkColor, style = Stroke(width = inkW * 0.85f, join = StrokeJoin.Round))
        }

        // Helper for open-face stern eye/brow
        fun drawFace(offsetY: Float = 0f, hasBeard: Boolean = true) {
            drawCircle(inkColor, r * 0.94f + inkW, Offset(head.x, head.y + offsetY))
            drawCircle(skin, r * 0.92f, Offset(head.x, head.y + offsetY))
            if (hasBeard) {
                drawArc(Color(0xFF5C4332).copy(alpha = 0.55f), 15f, 150f, true, Offset(head.x - r * 0.88f, head.y + offsetY - r * 0.36f), Size(r * 1.76f, r * 1.24f))
            }
            drawLine(inkColor, Offset(head.x + facing * r * 0.16f, head.y + offsetY - r * 0.22f), Offset(head.x + facing * r * 0.68f, head.y + offsetY - r * 0.12f), strokeWidth = inkW * 0.92f)
            drawCircle(inkColor, r * 0.12f, Offset(head.x + facing * r * 0.44f, head.y + offsetY - r * 0.02f))
        }

        when (helmet.visual) {
            HelmetVisual.BARE_COIF -> {
                drawFace()
                drawArc(cloth, if (facing > 0) 115f else -65f, 190f, true, Offset(head.x - r, head.y - r * 1.05f), Size(r * 2f, r * 2.08f))
                drawArc(inkColor, if (facing > 0) 115f else -65f, 190f, false, Offset(head.x - r, head.y - r * 1.05f), Size(r * 2f, r * 2.08f), style = Stroke(inkW))
            }
            HelmetVisual.PADDED_CAP -> {
                drawFace()
                drawArc(cloth, 145f, 250f, true, Offset(head.x - r * 1.04f, head.y - r * 1.12f), Size(r * 2.08f, r * 1.98f))
                drawLine(inkColor, Offset(head.x - r * 0.35f, head.y - r * 1.0f), Offset(head.x - r * 0.35f, head.y - r * 0.25f), strokeWidth = 2f)
                drawLine(inkColor, Offset(head.x + r * 0.15f, head.y - r * 1.05f), Offset(head.x + r * 0.15f, head.y - r * 0.32f), strokeWidth = 2f)
                drawArc(inkColor, 145f, 250f, false, Offset(head.x - r * 1.04f, head.y - r * 1.12f), Size(r * 2.08f, r * 1.98f), style = Stroke(inkW))
            }
            HelmetVisual.LEATHER_SPANGEN -> {
                drawFace(offsetY = r * 0.08f)
                drawArc(metal, 175f, 190f, true, Offset(head.x - r * 1.02f, head.y - r * 1.08f), Size(r * 2.04f, r * 1.94f))
                // Brass spangen frame band
                drawLine(accent, Offset(head.x - r * 1.02f, head.y - r * 0.08f), Offset(head.x + r * 1.02f, head.y - r * 0.08f), strokeWidth = 0.036f * ppu)
                drawLine(accent, Offset(head.x, head.y - r * 1.08f), Offset(head.x, head.y - r * 0.08f), strokeWidth = 0.030f * ppu)
                drawArc(inkColor, 175f, 190f, true, Offset(head.x - r * 1.02f, head.y - r * 1.08f), Size(r * 2.04f, r * 1.94f), style = Stroke(inkW))
            }
            HelmetVisual.KETTLE_HELM -> {
                drawFace(offsetY = r * 0.10f)
                drawArc(metal, 180f, 180f, true, Offset(head.x - r * 1.04f, head.y - r * 1.12f), Size(r * 2.08f, r * 1.92f))
                drawArc(inkColor, 180f, 180f, true, Offset(head.x - r * 1.04f, head.y - r * 1.12f), Size(r * 2.08f, r * 1.92f), style = Stroke(inkW))
                drawLine(inkColor, Offset(head.x - r * 1.56f, head.y - r * 0.08f), Offset(head.x + r * 1.56f, head.y - r * 0.08f), strokeWidth = 0.072f * ppu + inkW * 1.3f, cap = StrokeCap.Round)
                drawLine(metalHi, Offset(head.x - r * 1.48f, head.y - r * 0.08f), Offset(head.x + r * 1.48f, head.y - r * 0.08f), strokeWidth = 0.052f * ppu, cap = StrokeCap.Round)
            }
            HelmetVisual.CHAPEL_DE_FER -> {
                // Mail aventail curtain below wide brim
                drawRect(Color(0xFF4F535C), Offset(head.x - r * 0.96f, head.y + r * 0.08f), Size(r * 1.92f, r * 0.88f))
                drawRect(inkColor, Offset(head.x - r * 0.96f, head.y + r * 0.08f), Size(r * 1.92f, r * 0.88f), style = Stroke(inkW))
                drawFace(offsetY = r * 0.10f, hasBeard = false)
                drawArc(metal, 180f, 180f, true, Offset(head.x - r * 1.08f, head.y - r * 1.24f), Size(r * 2.16f, r * 2.10f))
                drawLine(metalHi, Offset(head.x, head.y - r * 1.20f), Offset(head.x + facing * r * 0.3f, head.y - r * 0.12f), strokeWidth = 0.030f * ppu)
                drawArc(inkColor, 180f, 180f, true, Offset(head.x - r * 1.08f, head.y - r * 1.24f), Size(r * 2.16f, r * 2.10f), style = Stroke(inkW))
                drawLine(inkColor, Offset(head.x - r * 1.62f, head.y - r * 0.08f), Offset(head.x + r * 1.62f, head.y - r * 0.08f), strokeWidth = 0.074f * ppu + inkW * 1.3f, cap = StrokeCap.Round)
                drawLine(accent, Offset(head.x - r * 1.54f, head.y - r * 0.08f), Offset(head.x + r * 1.54f, head.y - r * 0.08f), strokeWidth = 0.040f * ppu, cap = StrokeCap.Round)
            }
            HelmetVisual.NASAL_HELM -> {
                drawFace(offsetY = r * 0.08f)
                val cone = Path().apply {
                    moveTo(head.x - r * 1.04f, head.y - r * 0.05f)
                    lineTo(head.x - facing * r * 0.12f, head.y - r * 1.48f)
                    lineTo(head.x + r * 1.04f, head.y - r * 0.05f)
                    close()
                }
                drawPath(cone, metal)
                drawLine(accent, Offset(head.x - r * 1.02f, head.y - r * 0.08f), Offset(head.x + r * 1.02f, head.y - r * 0.08f), strokeWidth = 0.036f * ppu)
                drawPath(cone, inkColor, style = Stroke(inkW, join = StrokeJoin.Round))
                // Nasal nose bar
                drawLine(inkColor, Offset(head.x + facing * r * 0.72f, head.y - r * 0.10f), Offset(head.x + facing * r * 0.80f, head.y + r * 0.56f), strokeWidth = 0.046f * ppu + inkW)
                drawLine(metalHi, Offset(head.x + facing * r * 0.72f, head.y - r * 0.10f), Offset(head.x + facing * r * 0.80f, head.y + r * 0.56f), strokeWidth = 0.034f * ppu)
            }
            HelmetVisual.BARBUTE -> {
                val path = Path().apply {
                    moveTo(head.x - facing * r * 0.96f, head.y + r * 0.88f)
                    lineTo(head.x - facing * r * 0.96f, head.y - r * 0.45f)
                    quadraticTo(head.x, head.y - r * 1.38f, head.x + facing * r * 0.98f, head.y - r * 0.40f)
                    lineTo(head.x + facing * r * 1.02f, head.y + r * 0.88f)
                    close()
                }
                drawPath(path, metal)
                drawLine(metalHi, Offset(head.x - facing * r * 0.25f, head.y - r * 0.92f), Offset(head.x + facing * r * 0.65f, head.y - r * 0.35f), strokeWidth = 0.036f * ppu)
                drawPath(path, inkColor, style = Stroke(inkW, join = StrokeJoin.Round))
                // Iconic T-visor opening
                drawLine(inkColor, Offset(head.x + facing * r * 0.16f, head.y - r * 0.10f), Offset(head.x + facing * r * 0.98f, head.y - r * 0.08f), strokeWidth = 0.056f * ppu)
                drawLine(inkColor, Offset(head.x + facing * r * 0.58f, head.y - r * 0.10f), Offset(head.x + facing * r * 0.58f, head.y + r * 0.82f), strokeWidth = 0.058f * ppu)
                drawLine(accent, Offset(head.x - facing * r * 0.88f, head.y - r * 0.10f), Offset(head.x + facing * r * 0.16f, head.y - r * 0.10f), strokeWidth = 0.022f * ppu)
            }
            HelmetVisual.GREAT_HELM, HelmetVisual.TEMPLAR_GREATHELM -> {
                val rect = Offset(head.x - r * 1.04f, head.y - r * 1.18f)
                val sz = Size(r * 2.08f, r * 2.12f)
                drawRoundRect(inkColor, Offset(rect.x - inkW, rect.y - inkW), Size(sz.width + inkW * 2f, sz.height + inkW * 2f), CornerRadius(r * 0.26f, r * 0.26f))
                drawRoundRect(metal, rect, sz, CornerRadius(r * 0.24f, r * 0.24f))
                drawLine(metalHi, Offset(head.x + facing * r * 0.36f, head.y - r * 1.05f), Offset(head.x + facing * r * 0.36f, head.y + r * 0.82f), strokeWidth = 0.044f * ppu)
                // Brass/gold cross face reinforcement
                val crossCol = if (helmet.visual == HelmetVisual.TEMPLAR_GREATHELM) accent else metalDk
                drawLine(crossCol, Offset(head.x + facing * r * 0.42f, head.y - r * 1.14f), Offset(head.x + facing * r * 0.42f, head.y + r * 0.90f), strokeWidth = 0.048f * ppu)
                drawLine(crossCol, Offset(head.x - r * 1.02f, head.y - r * 0.12f), Offset(head.x + r * 1.02f, head.y - r * 0.12f), strokeWidth = 0.048f * ppu)
                // Eye slit & breath holes
                drawLine(inkColor, Offset(head.x - facing * r * 0.08f, head.y - r * 0.12f), Offset(head.x + facing * r * 1.00f, head.y - r * 0.12f), strokeWidth = 0.046f * ppu)
                for (bx in listOf(0.05f, 0.30f, 0.55f, 0.80f)) {
                    drawCircle(inkColor, r * 0.068f, Offset(head.x + facing * r * bx, head.y + r * 0.32f))
                    drawCircle(inkColor, r * 0.068f, Offset(head.x + facing * r * bx, head.y + r * 0.56f))
                }
            }
            HelmetVisual.SUGARLOAF -> {
                val path = Path().apply {
                    moveTo(head.x - r * 1.02f, head.y + r * 0.90f)
                    lineTo(head.x - r * 0.94f, head.y - r * 0.48f)
                    lineTo(head.x + facing * r * 0.08f, head.y - r * 1.46f)
                    lineTo(head.x + r * 0.98f, head.y - r * 0.44f)
                    lineTo(head.x + r * 1.02f, head.y + r * 0.90f)
                    close()
                }
                drawPath(path, metal)
                drawLine(accent, Offset(head.x + facing * r * 0.12f, head.y - r * 1.38f), Offset(head.x + facing * r * 0.48f, head.y + r * 0.88f), strokeWidth = 0.042f * ppu)
                drawPath(path, inkColor, style = Stroke(inkW, join = StrokeJoin.Round))
                drawLine(inkColor, Offset(head.x + facing * r * 0.06f, head.y - r * 0.14f), Offset(head.x + facing * r * 0.98f, head.y - r * 0.10f), strokeWidth = 0.046f * ppu)
                for (bx in listOf(0.24f, 0.52f, 0.78f)) {
                    drawCircle(inkColor, r * 0.062f, Offset(head.x + facing * r * bx, head.y + r * 0.36f))
                }
            }
            HelmetVisual.SALLET_OPEN, HelmetVisual.GOTHIC_SALLET -> {
                if (helmet.visual == HelmetVisual.GOTHIC_SALLET) {
                    // Chin bevor
                    val bevor = Path().apply {
                        moveTo(head.x - facing * r * 0.42f, head.y + r * 0.18f)
                        lineTo(head.x + facing * r * 1.18f, head.y + r * 0.14f)
                        lineTo(head.x + facing * r * 0.86f, head.y + r * 0.96f)
                        lineTo(head.x - facing * r * 0.46f, head.y + r * 0.96f)
                        close()
                    }
                    drawPath(bevor, metalDk)
                    drawPath(bevor, inkColor, style = Stroke(inkW, join = StrokeJoin.Round))
                }
                val path = Path().apply {
                    moveTo(head.x - facing * r * 1.66f, head.y + r * 0.42f)
                    lineTo(head.x - facing * r * 0.96f, head.y - r * 0.78f)
                    quadraticTo(head.x, head.y - r * 1.30f, head.x + facing * r * 0.98f, head.y - r * 0.48f)
                    lineTo(head.x + facing * r * 1.24f, head.y + r * 0.24f)
                    lineTo(head.x + facing * r * 0.56f, head.y + r * 0.44f)
                    close()
                }
                drawPath(path, metal)
                drawLine(metalHi, Offset(head.x - facing * r * 0.35f, head.y - r * 0.78f), Offset(head.x + facing * r * 0.65f, head.y - r * 0.42f), strokeWidth = 0.036f * ppu, cap = StrokeCap.Round)
                drawPath(path, inkColor, style = Stroke(inkW, join = StrokeJoin.Round))
                drawLine(inkColor, Offset(head.x + facing * r * 0.18f, head.y - r * 0.06f), Offset(head.x + facing * r * 1.14f, head.y - r * 0.02f), strokeWidth = 0.044f * ppu, cap = StrokeCap.Square)
                if (helmet.visual == HelmetVisual.GOTHIC_SALLET) {
                    drawLine(accent, Offset(head.x - facing * r * 1.48f, head.y + r * 0.34f), Offset(head.x + facing * r * 0.52f, head.y + r * 0.34f), strokeWidth = 0.022f * ppu)
                }
            }
            HelmetVisual.EXECUTIONER_MASK -> {
                val hood = Path().apply {
                    moveTo(head.x - facing * r * 1.02f, head.y + r * 0.92f)
                    lineTo(head.x - facing * r * 0.92f, head.y - r * 0.72f)
                    quadraticTo(head.x, head.y - r * 1.42f, head.x + facing * r * 0.96f, head.y - r * 0.60f)
                    lineTo(head.x + facing * r * 1.08f, head.y + r * 0.92f)
                    close()
                }
                drawPath(hood, metal)
                drawPath(hood, inkColor, style = Stroke(inkW, join = StrokeJoin.Round))
                // Crimson eye slit + vertical riveted iron strap
                drawLine(accent, Offset(head.x + facing * r * 0.18f, head.y - r * 0.12f), Offset(head.x + facing * r * 0.98f, head.y - r * 0.10f), strokeWidth = 0.056f * ppu)
                drawLine(inkColor, Offset(head.x + facing * r * 0.20f, head.y - r * 0.12f), Offset(head.x + facing * r * 0.94f, head.y - r * 0.10f), strokeWidth = 0.028f * ppu)
                for (ry in listOf(-0.68f, 0.24f, 0.58f)) {
                    drawCircle(metalHi, r * 0.08f, Offset(head.x + facing * r * 0.06f, head.y + r * ry))
                }
            }
            HelmetVisual.KLAPPVISOR, HelmetVisual.HOUNDSKULL -> {
                // Mail aventail under chin
                drawRect(Color(0xFF4F535C), Offset(head.x - r * 0.94f, head.y + r * 0.36f), Size(r * 1.88f, r * 0.62f))
                drawRect(inkColor, Offset(head.x - r * 0.94f, head.y + r * 0.36f), Size(r * 1.88f, r * 0.62f), style = Stroke(inkW * 0.85f))
                val snout = if (helmet.visual == HelmetVisual.HOUNDSKULL) 1.72f else 1.44f
                val path = Path().apply {
                    moveTo(head.x - facing * r * 0.96f, head.y + r * 0.62f)
                    lineTo(head.x - facing * r * 0.86f, head.y - r * 0.88f)
                    quadraticTo(head.x, head.y - r * 1.48f, head.x + facing * r * 0.92f, head.y - r * 0.46f)
                    lineTo(head.x + facing * r * snout, head.y + r * 0.18f)
                    lineTo(head.x + facing * r * 0.84f, head.y + r * 0.68f)
                    close()
                }
                drawPath(path, metal)
                drawLine(metalHi, Offset(head.x - facing * r * 0.18f, head.y - r * 0.96f), Offset(head.x + facing * r * (snout * 0.72f), head.y + r * 0.08f), strokeWidth = 0.036f * ppu, cap = StrokeCap.Round)
                drawPath(path, inkColor, style = Stroke(inkW, join = StrokeJoin.Round))
                drawLine(inkColor, Offset(head.x + facing * r * 0.28f, head.y - r * 0.20f), Offset(head.x + facing * r * 1.24f, head.y - r * 0.06f), strokeWidth = 0.044f * ppu)
                drawCircle(accent, r * 0.14f, Offset(head.x - facing * r * 0.16f, head.y - r * 0.06f))
            }
            HelmetVisual.ARMET, HelmetVisual.MAXIMILIAN -> {
                val dome = Path().apply {
                    moveTo(head.x - facing * r * 0.94f, head.y + r * 0.84f)
                    lineTo(head.x - facing * r * 0.94f, head.y - r * 0.66f)
                    quadraticTo(head.x, head.y - r * 1.38f, head.x + facing * r * 0.94f, head.y - r * 0.52f)
                    lineTo(head.x + facing * r * 1.34f, head.y + r * 0.18f)
                    lineTo(head.x + facing * r * 0.78f, head.y + r * 0.84f)
                    close()
                }
                drawPath(dome, metal)
                if (helmet.visual == HelmetVisual.MAXIMILIAN) {
                    // Fluted skull ridges & bellows visor
                    for (fx in listOf(-0.45f, -0.10f, 0.25f)) {
                        drawLine(metalHi, Offset(head.x + facing * r * fx, head.y - r * 1.04f), Offset(head.x + facing * r * (fx - 0.15f), head.y - r * 0.28f), strokeWidth = 0.022f * ppu)
                    }
                    for (by in listOf(0.16f, 0.36f, 0.56f)) {
                        drawLine(inkColor, Offset(head.x + facing * r * 0.38f, head.y + r * by), Offset(head.x + facing * r * 1.18f, head.y + r * by), strokeWidth = 0.024f * ppu)
                    }
                } else {
                    drawLine(metalHi, Offset(head.x - facing * r * 0.28f, head.y - r * 0.88f), Offset(head.x + facing * r * 0.68f, head.y - r * 0.38f), strokeWidth = 0.038f * ppu, cap = StrokeCap.Round)
                }
                drawPath(dome, inkColor, style = Stroke(inkW, join = StrokeJoin.Round))
                drawLine(inkColor, Offset(head.x + facing * r * 0.24f, head.y - r * 0.10f), Offset(head.x + facing * r * 1.22f, head.y - r * 0.04f), strokeWidth = 0.046f * ppu)
                drawCircle(accent, r * 0.16f, Offset(head.x - facing * r * 0.12f, head.y + r * 0.06f))
            }
            HelmetVisual.CROWNED_JOUST -> {
                // Royal golden wings + coronet over closed joust helm
                val wing = Path().apply {
                    moveTo(head.x - facing * r * 0.45f, head.y - r * 0.82f)
                    lineTo(head.x - facing * r * 1.48f, head.y - r * 1.72f)
                    lineTo(head.x - facing * r * 0.95f, head.y - r * 0.72f)
                    close()
                }
                drawPath(wing, accent)
                drawPath(wing, inkColor, style = Stroke(inkW * 0.8f, join = StrokeJoin.Round))
                val dome = Path().apply {
                    moveTo(head.x - facing * r * 1.00f, head.y + r * 0.92f)
                    lineTo(head.x - facing * r * 0.98f, head.y - r * 0.68f)
                    quadraticTo(head.x, head.y - r * 1.40f, head.x + facing * r * 0.98f, head.y - r * 0.56f)
                    lineTo(head.x + facing * r * 1.38f, head.y + r * 0.12f)
                    lineTo(head.x + facing * r * 0.86f, head.y + r * 0.92f)
                    close()
                }
                drawPath(dome, metal)
                drawLine(accent, Offset(head.x + facing * r * 0.12f, head.y - r * 1.12f), Offset(head.x + facing * r * 0.72f, head.y + r * 0.86f), strokeWidth = 0.042f * ppu)
                drawPath(dome, inkColor, style = Stroke(inkW, join = StrokeJoin.Round))
                drawLine(inkColor, Offset(head.x + facing * r * 0.24f, head.y - r * 0.12f), Offset(head.x + facing * r * 1.24f, head.y - r * 0.06f), strokeWidth = 0.046f * ppu)
                // Gold crown band with 3 points
                val crown = Path().apply {
                    moveTo(head.x - r * 0.92f, head.y - r * 0.56f)
                    lineTo(head.x - r * 0.88f, head.y - r * 1.18f)
                    lineTo(head.x - r * 0.40f, head.y - r * 0.82f)
                    lineTo(head.x, head.y - r * 1.28f)
                    lineTo(head.x + r * 0.40f, head.y - r * 0.82f)
                    lineTo(head.x + r * 0.88f, head.y - r * 1.18f)
                    lineTo(head.x + r * 0.92f, head.y - r * 0.56f)
                    close()
                }
                drawPath(crown, accent)
                drawPath(crown, inkColor, style = Stroke(inkW * 0.7f, join = StrokeJoin.Round))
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
