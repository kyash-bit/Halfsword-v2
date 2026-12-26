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
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Offscreen pre-baked medieval character atlas & zero-allocation crowd renderer.
 *
 * Bakes 16 richly shaded, anatomically proportioned medieval figures (King, Queen, Bishop,
 * Royal Halberdier, Duke, Noble Lady, Yeoman, Merchant, Townsman, Blacksmith, Matron,
 * Herald Trumpeter, Court Jester, Armored Knight, Monk, Squire) once into a 768x1024 GPU
 * ImageBitmap. Per-frame rendering uses textured quad blits (`drawImage`) + lightweight
 * animated cheering/pennant accents with zero Path/Brush allocations.
 */
internal object BackgroundCrowdRenderer {
    private const val COLS = 4
    private const val ARCHETYPE_ROWS = 4
    private const val ROWS = ARCHETYPE_ROWS * 2
    private const val CELL_W = 96
    private const val CELL_H = 128
    private const val DESIGN_W = 192f

    const val ID_KING = 0
    const val ID_QUEEN = 1
    const val ID_BISHOP = 2
    const val ID_HALBERDIER = 3
    const val ID_DUKE = 4
    const val ID_NOBLE_LADY = 5
    const val ID_YEOMAN = 6
    const val ID_MERCHANT = 7
    const val ID_TOWNSMAN = 8
    const val ID_BLACKSMITH = 9
    const val ID_MATRON = 10
    const val ID_HERALD = 11
    const val ID_JESTER = 12
    const val ID_KNIGHT = 13
    const val ID_MONK = 14
    const val ID_SQUIRE = 15

    // Shared spectator archetype pools for stands & rear list fence
    val crowdPool = intArrayOf(
        ID_YEOMAN, ID_MERCHANT, ID_TOWNSMAN, ID_BLACKSMITH,
        ID_MATRON, ID_DUKE, ID_NOBLE_LADY, ID_SQUIRE,
        ID_KNIGHT, ID_MONK, ID_HERALD, ID_JESTER,
    )

    private val ink = Color(0xFF14100E)
    private val skinWarm = Color(0xFFD8A986)
    private val skinFair = Color(0xFFE3BCA0)
    private val skinWeathered = Color(0xFFC5906D)
    private val skinOlive = Color(0xFFB98562)
    private val steelDark = Color(0xFF4F555E)
    private val steelMid = Color(0xFF8C949F)
    private val steelHi = Color(0xFFD3DAE2)
    private val leatherDark = Color(0xFF3E291A)
    private val leatherMid = Color(0xFF60412B)
    private val leatherHi = Color(0xFF876042)
    private val gold = Color(0xFFD8AF56)
    private val goldBright = Color(0xFFF3D483)

    private var atlasBitmap: ImageBitmap? = null
    private val bakeDrawScope = CanvasDrawScope()
    private val tmpPath = Path()
    private val pennantPath = Path()

    private val strokeInk = Stroke(2.2f, cap = StrokeCap.Round, join = StrokeJoin.Round)
    private val strokeThin = Stroke(1.3f, cap = StrokeCap.Round, join = StrokeJoin.Round)
    private val strokeFlag = Stroke(1.4f, join = StrokeJoin.Round)

    private fun ensureAtlas(): ImageBitmap {
        atlasBitmap?.let { return it }
        val w = COLS * CELL_W
        val h = ROWS * CELL_H
        val bmp = ImageBitmap(w, h, ImageBitmapConfig.Argb8888)
        val canvas = Canvas(bmp)
        bakeDrawScope.draw(
            density = Density(1f, 1f),
            layoutDirection = LayoutDirection.Ltr,
            canvas = canvas,
            size = Size(w.toFloat(), h.toFloat()),
        ) {
            for (id in 0 until COLS * ARCHETYPE_ROWS) {
                val col = id % COLS
                val row = id / COLS
                val ox = (col * CELL_W).toFloat()
                val oyRight = (row * CELL_H).toFloat()
                val oyLeft = ((row + ARCHETYPE_ROWS) * CELL_H).toFloat()

                // Right-facing sprite scaled 0.5x cleanly into 96x128 cell
                canvas.save()
                canvas.translate(ox, oyRight)
                canvas.scale(0.5f, 0.5f)
                drawCharacterArchetype(id, 0f, 0f)
                canvas.restore()

                // Pre-mirrored left-facing sprite (avoids 45+ canvas.save/scale/restore per frame)
                canvas.save()
                canvas.translate(ox + CELL_W, oyLeft)
                canvas.scale(-0.5f, 0.5f)
                drawCharacterArchetype(id, 0f, 0f)
                canvas.restore()
            }
        }
        atlasBitmap = bmp
        return bmp
    }

    fun prewarm() {
        ensureAtlas()
    }

    /**
     * Draws one pre-baked detailed person inside [dstLeft, dstTop, dstW, dstH]
     * using pre-baked directional cells (zero canvas save/scale/restore per frame).
     */
    fun DrawScope.drawPersonSprite(
        archetypeId: Int,
        dstLeft: Float,
        dstTop: Float,
        dstW: Float,
        dstH: Float,
        facingRight: Boolean,
        alpha: Float = 1f,
    ) {
        val atlas = ensureAtlas()
        val id = ((archetypeId % 16) + 16) % 16
        val col = id % COLS
        val row = (id / COLS) + if (facingRight) 0 else ARCHETYPE_ROWS
        val srcOffset = IntOffset(col * CELL_W, row * CELL_H)
        val srcSize = IntSize(CELL_W, CELL_H)
        val dstOffset = IntOffset(dstLeft.roundToInt(), dstTop.roundToInt())
        val dstSize = IntSize(dstW.roundToInt().coerceAtLeast(1), dstH.roundToInt().coerceAtLeast(1))

        drawImage(
            image = atlas,
            srcOffset = srcOffset,
            srcSize = srcSize,
            dstOffset = dstOffset,
            dstSize = dstSize,
            alpha = alpha,
        )
    }

    /**
     * Draws a lively animated cheering arm / mug / crimson pennant waving over selected grandstand
     * spectators with zero heap allocation.
     */
    fun DrawScope.drawCheeringOverlay(
        cx: Float,
        shoulderY: Float,
        scaleH: Float,
        sleeveColor: Color,
        facingRight: Boolean,
        phase: Float,
        isPennant: Boolean,
        isTankard: Boolean,
    ) {
        val dir = if (facingRight) 1f else -1f
        val wave = sin(phase) * scaleH * 0.14f
        val elbowX = cx + dir * scaleH * 0.14f
        val elbowY = shoulderY - scaleH * 0.04f
        val handX = cx + dir * scaleH * 0.22f + wave * 0.45f
        val handY = shoulderY - scaleH * 0.24f - abs(wave) * 0.5f
        val armW = (scaleH * 0.075f).coerceAtLeast(2.2f)

        drawLine(ink, Offset(cx + dir * scaleH * 0.06f, shoulderY), Offset(elbowX, elbowY), strokeWidth = armW + 2f, cap = StrokeCap.Round)
        drawLine(ink, Offset(elbowX, elbowY), Offset(handX, handY), strokeWidth = armW + 1.8f, cap = StrokeCap.Round)
        drawLine(sleeveColor, Offset(cx + dir * scaleH * 0.06f, shoulderY), Offset(elbowX, elbowY), strokeWidth = armW, cap = StrokeCap.Round)
        drawLine(sleeveColor, Offset(elbowX, elbowY), Offset(handX, handY), strokeWidth = armW * 0.88f, cap = StrokeCap.Round)
        drawCircle(skinWarm, armW * 0.62f, Offset(handX, handY))

        if (isPennant) {
            val staffTopY = handY - scaleH * 0.26f
            drawLine(leatherDark, Offset(handX, handY + scaleH * 0.04f), Offset(handX, staffTopY), strokeWidth = (scaleH * 0.022f).coerceAtLeast(1.4f))
            val flap = sin(phase * 1.4f) * scaleH * 0.06f
            pennantPath.reset()
            pennantPath.moveTo(handX, staffTopY)
            pennantPath.lineTo(handX - dir * scaleH * 0.18f, staffTopY + scaleH * 0.05f + flap)
            pennantPath.lineTo(handX, staffTopY + scaleH * 0.11f)
            pennantPath.close()
            drawPath(pennantPath, Color(0xFF9A2620))
            drawPath(pennantPath, ink.copy(alpha = 0.7f), style = strokeFlag)
        } else if (isTankard) {
            val mugW = (scaleH * 0.08f).coerceAtLeast(3f)
            val mugH = (scaleH * 0.10f).coerceAtLeast(3.6f)
            drawRoundRect(
                Color(0xFF6B4628),
                Offset(handX - mugW * 0.5f, handY - mugH),
                Size(mugW, mugH),
                CornerRadius(2f, 2f),
            )
            drawRect(Color(0xFFF0E4C8), Offset(handX - mugW * 0.45f, handY - mugH), Size(mugW * 0.9f, mugH * 0.22f))
            drawLine(steelMid, Offset(handX - mugW * 0.5f, handY - mugH * 0.35f), Offset(handX + mugW * 0.5f, handY - mugH * 0.35f), strokeWidth = 1.4f)
        }
    }

    // -------------------------------------------------------------------------
    // 16 Detailed Medieval Character Painters (executed once into 768x1024 atlas)
    // -------------------------------------------------------------------------

    private fun DrawScope.drawCharacterArchetype(id: Int, ox: Float, oy: Float) {
        val cx = ox + DESIGN_W * 0.5f
        val headY = oy + 68f
        val shY = oy + 98f

        when (id) {
            ID_KING -> {
                drawLegsAndBoots(cx, oy, Color(0xFF3E1818), Color(0xFF281A12))
                drawCloakBack(cx, shY, oy + 236f, 52f, Color(0xFF541414), gold)
                drawShadedTunic(cx, shY, oy + 188f, 36f, Color(0xFF8C1D1B), Color(0xFFBC352E), gold, withBelt = true, beltCol = gold)
                drawBrocadeTrim(cx, shY + 12f, oy + 184f)
                drawErmineMantle(cx, shY, width = 40f, height = 26f)
                drawChainOfOffice(cx, shY + 6f, 23f)
                drawArmWithProp(cx - 28f, shY + 4f, cx - 44f, oy + 132f, cx - 42f, oy + 106f, Color(0xFF7D1A18), skinFair, prop = PropType.SCEPTER)
                drawArmWithProp(cx + 28f, shY + 4f, cx + 44f, oy + 134f, cx + 38f, oy + 114f, Color(0xFF8C1D1B), skinFair, prop = PropType.CHALICE)
                drawRealisticHead(cx, headY, skinFair, hairColor = Color(0xFF6B655D), beardStyle = BeardStyle.ROYAL, expression = Expression.STERN, isFemale = false)
                drawRoyalCrown(cx, headY - 19f)
            }
            ID_QUEEN -> {
                drawGownSkirt(cx, oy + 148f, oy + 244f, 44f, Color(0xFF1E3758), Color(0xFF30537F), gold)
                drawShadedTunic(cx, shY, oy + 150f, 28f, Color(0xFF223E63), Color(0xFF396191), gold, withBelt = true, beltCol = gold)
                drawNecklace(cx, shY - 4f, Color(0xFFF3EFE2))
                drawArmWithProp(cx - 23f, shY + 4f, cx - 34f, oy + 134f, cx - 22f, oy + 148f, Color(0xFF223E63), skinFair, prop = PropType.NONE)
                drawArmWithProp(cx + 23f, shY + 4f, cx + 36f, oy + 130f, cx + 34f, oy + 108f, Color(0xFF396191), skinFair, prop = PropType.KERCHIEF)
                drawVeilBack(cx, headY, oy + 146f, Color(0xFFEDE6D5))
                drawRealisticHead(cx, headY, skinFair, hairColor = Color(0xFF704628), beardStyle = BeardStyle.NONE, expression = Expression.SERENE, isFemale = true)
                drawWimpleAndCirclet(cx, headY, gold)
            }
            ID_BISHOP -> {
                drawGownSkirt(cx, oy + 144f, oy + 244f, 42f, Color(0xFFDDD4C2), Color(0xFFF1EADF), gold)
                drawCloakBack(cx, shY, oy + 232f, 48f, Color(0xFF6B1822), gold)
                drawShadedTunic(cx, shY, oy + 186f, 34f, Color(0xFF7D1C28), Color(0xFFA62939), gold, withBelt = false, beltCol = gold)
                drawBrocadeTrim(cx, shY + 4f, oy + 216f)
                drawArmWithProp(cx - 26f, shY + 4f, cx - 38f, oy + 136f, cx - 30f, oy + 150f, Color(0xFF7D1C28), skinWarm, prop = PropType.CROZIER)
                drawArmWithProp(cx + 26f, shY + 4f, cx + 38f, oy + 124f, cx + 34f, oy + 98f, Color(0xFFA62939), skinWarm, prop = PropType.NONE)
                drawRealisticHead(cx, headY, skinWarm, hairColor = Color(0xFF8C867C), beardStyle = BeardStyle.NONE, expression = Expression.SERENE, isFemale = false)
                drawBishopMitre(cx, headY - 16f)
            }
            ID_HALBERDIER -> {
                drawLegsAndBoots(cx, oy, Color(0xFF3E4248), Color(0xFF2B1E16))
                drawShadedTunic(cx, shY, oy + 182f, 34f, Color(0xFF6D1E1B), Color(0xFF932D28), gold, withBelt = true, beltCol = leatherDark)
                drawSteelBreastplateOverlay(cx, shY, oy + 150f, 30f)
                drawShoulderPauldrons(cx, shY, 36f)
                drawArmWithProp(cx - 28f, shY + 6f, cx - 40f, oy + 134f, cx - 32f, oy + 148f, steelMid, steelDark, prop = PropType.NONE, isGauntlet = true)
                drawArmWithProp(cx + 28f, shY + 6f, cx + 44f, oy + 126f, cx + 48f, oy + 104f, steelMid, steelDark, prop = PropType.HALBERD, isGauntlet = true)
                drawRealisticHead(cx, headY, skinWeathered, hairColor = Color(0xFF3E291C), beardStyle = BeardStyle.STUBBLE, expression = Expression.SCOWL, isFemale = false)
                drawKettleOrSalletHelm(cx, headY, isSallet = true)
            }
            ID_DUKE -> {
                drawLegsAndBoots(cx, oy, Color(0xFF42282B), leatherDark)
                drawShadedTunic(cx, shY, oy + 190f, 36f, Color(0xFF4A203A), Color(0xFF6B3256), gold, withBelt = true, beltCol = leatherDark)
                drawFurCollar(cx, shY, 38f, Color(0xFF362A22), Color(0xFF5A483A))
                drawChainOfOffice(cx, shY + 10f, 22f)
                drawArmWithProp(cx - 27f, shY + 4f, cx - 38f, oy + 136f, cx - 30f, oy + 152f, Color(0xFF4A203A), skinWarm, prop = PropType.NONE)
                drawArmWithProp(cx + 27f, shY + 4f, cx + 42f, oy + 130f, cx + 40f, oy + 104f, Color(0xFF6B3256), skinWarm, prop = PropType.CHALICE)
                drawRealisticHead(cx, headY, skinWarm, hairColor = Color(0xFF493020), beardStyle = BeardStyle.GOATEE, expression = Expression.CHEER, isFemale = false)
                drawChaperonHat(cx, headY, Color(0xFF6B3256), gold)
            }
            ID_NOBLE_LADY -> {
                drawGownSkirt(cx, oy + 146f, oy + 244f, 42f, Color(0xFF254D37), Color(0xFF387252), gold)
                drawShadedTunic(cx, shY, oy + 150f, 27f, Color(0xFF254D37), Color(0xFF3D7D59), gold, withBelt = true, beltCol = gold)
                drawNecklace(cx, shY - 3f, goldBright)
                drawArmWithProp(cx - 22f, shY + 4f, cx - 32f, oy + 136f, cx - 18f, oy + 144f, Color(0xFF254D37), skinFair, prop = PropType.NONE)
                drawArmWithProp(cx + 22f, shY + 4f, cx + 38f, oy + 126f, cx + 42f, oy + 100f, Color(0xFF3D7D59), skinFair, prop = PropType.NONE)
                drawVeilBack(cx, headY - 12f, oy + 136f, Color(0x55F3EFE2))
                drawRealisticHead(cx, headY, skinFair, hairColor = Color(0xFFA9743E), beardStyle = BeardStyle.NONE, expression = Expression.CHEER, isFemale = true)
                drawHenninHat(cx, headY - 14f, Color(0xFF254D37), gold)
            }
            ID_YEOMAN -> {
                drawLegsAndBoots(cx, oy, Color(0xFF473A2B), Color(0xFF2E2118))
                drawShadedTunic(cx, shY, oy + 178f, 34f, Color(0xFF3E5233), Color(0xFF567047), Color(0xFF2D2218), withBelt = true, beltCol = leatherMid)
                drawLeatherBaldric(cx, shY, oy + 154f, 34f)
                drawArmWithProp(cx - 26f, shY + 4f, cx - 42f, oy + 124f, cx - 48f, oy + 94f, Color(0xFFD2C4AA), skinWeathered, prop = PropType.FIST)
                drawArmWithProp(cx + 26f, shY + 4f, cx + 44f, oy + 122f, cx + 46f, oy + 96f, Color(0xFFD2C4AA), skinWeathered, prop = PropType.TANKARD)
                drawRealisticHead(cx, headY, skinWeathered, hairColor = Color(0xFF843B21), beardStyle = BeardStyle.FULL, expression = Expression.SHOUT, isFemale = false)
                drawFeltCap(cx, headY, Color(0xFF4F3824))
            }
            ID_MERCHANT -> {
                drawLegsAndBoots(cx, oy, Color(0xFF3A2F28), leatherDark)
                drawShadedTunic(cx, shY, oy + 186f, 37f, Color(0xFF7B5728), Color(0xFFA5773A), Color(0xFF3B2816), withBelt = true, beltCol = leatherDark)
                drawFurCollar(cx, shY, 38f, Color(0xFF4A3628), Color(0xFF725540))
                drawArmWithProp(cx - 28f, shY + 4f, cx - 40f, oy + 136f, cx - 28f, oy + 152f, Color(0xFF7B5728), skinWarm, prop = PropType.NONE)
                drawArmWithProp(cx + 28f, shY + 4f, cx + 44f, oy + 118f, cx + 52f, oy + 96f, Color(0xFFA5773A), skinWarm, prop = PropType.POINT)
                drawRealisticHead(cx, headY, skinWarm, hairColor = Color(0xFF543C2D), beardStyle = BeardStyle.FORKED, expression = Expression.CHEER, isFemale = false)
                drawFeatheredBeret(cx, headY, Color(0xFF6B2220), Color(0xFFEDE2C7))
            }
            ID_TOWNSMAN -> {
                drawLegsAndBoots(cx, oy, Color(0xFF36332D), Color(0xFF281F19))
                drawShadedTunic(cx, shY, oy + 178f, 33f, Color(0xFF2D4339), Color(0xFF426052), Color(0xFF261E16), withBelt = true, beltCol = leatherMid)
                drawArmWithProp(cx - 25f, shY + 4f, cx - 38f, oy + 134f, cx - 30f, oy + 150f, Color(0xFF2D4339), skinOlive, prop = PropType.NONE)
                drawArmWithProp(cx + 25f, shY + 4f, cx + 42f, oy + 126f, cx + 46f, oy + 100f, Color(0xFF426052), skinOlive, prop = PropType.FIST)
                drawHoodedCowl(cx, headY, shY, Color(0xFF354F43), Color(0xFF4A6B5B))
                drawRealisticHead(cx, headY, skinOlive, hairColor = Color(0xFF2B221D), beardStyle = BeardStyle.STUBBLE, expression = Expression.SHOUT, isFemale = false, skipTopHair = true)
            }
            ID_BLACKSMITH -> {
                drawLegsAndBoots(cx, oy, Color(0xFF2F2824), Color(0xFF201813))
                drawShadedTunic(cx, shY, oy + 174f, 37f, Color(0xFFC2B49B), Color(0xFFDCD0BA), leatherDark, withBelt = true, beltCol = leatherDark)
                drawLeatherApron(cx, shY + 4f, oy + 204f, 32f)
                drawArmWithProp(cx - 29f, shY + 4f, cx - 44f, oy + 134f, cx - 48f, oy + 104f, skinWeathered, skinWeathered, prop = PropType.FIST)
                drawArmWithProp(cx + 29f, shY + 4f, cx + 46f, oy + 126f, cx + 50f, oy + 96f, skinWeathered, skinWeathered, prop = PropType.TANKARD)
                drawRealisticHead(cx, headY, skinWeathered, hairColor = Color(0xFF29211D), beardStyle = BeardStyle.FULL, expression = Expression.SHOUT, isFemale = false)
            }
            ID_MATRON -> {
                drawGownSkirt(cx, oy + 148f, oy + 244f, 40f, Color(0xFF6B3D2B), Color(0xFF8C533D), Color(0xFFD8CCB4))
                drawShadedTunic(cx, shY, oy + 150f, 30f, Color(0xFF7B442E), Color(0xFF9C5B42), Color(0xFFD8CCB4), withBelt = true, beltCol = leatherDark)
                drawArmWithProp(cx - 24f, shY + 4f, cx - 36f, oy + 132f, cx - 40f, oy + 106f, Color(0xFFD5C8B1), skinWarm, prop = PropType.NONE)
                drawArmWithProp(cx + 24f, shY + 4f, cx + 38f, oy + 128f, cx + 42f, oy + 102f, Color(0xFFE7DBC6), skinWarm, prop = PropType.FIST)
                drawRealisticHead(cx, headY, skinWarm, hairColor = Color(0xFF66442C), beardStyle = BeardStyle.NONE, expression = Expression.CHEER, isFemale = true)
                drawPeasantKerchief(cx, headY, Color(0xFFEAE1CE))
            }
            ID_HERALD -> {
                drawLegsAndBoots(cx, oy, Color(0xFF253A54), leatherDark)
                drawQuarteredTabard(cx, shY, oy + 186f, 33f, Color(0xFF82221E), Color(0xFF253A54), gold)
                drawArmWithProp(cx - 25f, shY + 4f, cx - 36f, oy + 136f, cx - 26f, oy + 148f, Color(0xFF82221E), skinFair, prop = PropType.NONE)
                drawArmWithProp(cx + 25f, shY + 4f, cx + 40f, oy + 114f, cx + 34f, oy + 86f, Color(0xFF253A54), skinFair, prop = PropType.TRUMPET)
                drawRealisticHead(cx, headY, skinFair, hairColor = Color(0xFF5A3E26), beardStyle = BeardStyle.NONE, expression = Expression.BLOW, isFemale = false)
                drawFeatheredBeret(cx, headY, Color(0xFF253A54), goldBright)
            }
            ID_JESTER -> {
                drawLegsAndBoots(cx, oy, Color(0xFF8C211E), Color(0xFFC2902C))
                drawQuarteredTabard(cx, shY, oy + 178f, 30f, Color(0xFF9C2520), Color(0xFFD6A030), Color(0xFF2A3E57))
                drawJesterCollar(cx, shY, 32f)
                drawArmWithProp(cx - 24f, shY + 4f, cx - 42f, oy + 122f, cx - 46f, oy + 92f, Color(0xFF9C2520), skinFair, prop = PropType.MAROTTE)
                drawArmWithProp(cx + 24f, shY + 4f, cx + 42f, oy + 124f, cx + 46f, oy + 94f, Color(0xFFD6A030), skinFair, prop = PropType.FIST)
                drawRealisticHead(cx, headY, skinFair, hairColor = Color(0xFF423020), beardStyle = BeardStyle.NONE, expression = Expression.CHEER, isFemale = false, skipTopHair = true)
                drawJesterCap(cx, headY)
            }
            ID_KNIGHT -> {
                drawLegsAndBoots(cx, oy, steelDark, steelDark)
                drawShadedTunic(cx, shY, oy + 184f, 35f, Color(0xFF263E5C), Color(0xFF395B84), gold, withBelt = true, beltCol = leatherDark)
                drawSteelBreastplateOverlay(cx, shY, oy + 150f, 32f)
                drawShoulderPauldrons(cx, shY, 38f)
                drawArmWithProp(cx - 29f, shY + 6f, cx - 40f, oy + 134f, cx - 34f, oy + 146f, steelMid, steelDark, prop = PropType.SHIELD, isGauntlet = true)
                drawArmWithProp(cx + 29f, shY + 6f, cx + 44f, oy + 122f, cx + 48f, oy + 96f, steelMid, steelDark, prop = PropType.FIST, isGauntlet = true)
                drawRealisticHead(cx, headY, skinWeathered, hairColor = Color(0xFF36281F), beardStyle = BeardStyle.STUBBLE, expression = Expression.SCOWL, isFemale = false, skipTopHair = true)
                drawBascinetOpenVisor(cx, headY)
            }
            ID_MONK -> {
                drawGownSkirt(cx, oy + 140f, oy + 244f, 36f, Color(0xFF4A3626), Color(0xFF634A36), Color(0xFF2E2015))
                drawShadedTunic(cx, shY, oy + 154f, 31f, Color(0xFF4A3626), Color(0xFF664C37), Color(0xFF2E2015), withBelt = true, beltCol = Color(0xFFCBBBA0))
                drawArmWithProp(cx - 24f, shY + 4f, cx - 36f, oy + 132f, cx - 18f, oy + 140f, Color(0xFF4A3626), skinWarm, prop = PropType.NONE)
                drawArmWithProp(cx + 24f, shY + 4f, cx + 36f, oy + 132f, cx + 18f, oy + 138f, Color(0xFF664C37), skinWarm, prop = PropType.NONE)
                drawMonkCowl(cx, shY)
                drawRealisticHead(cx, headY, skinWarm, hairColor = Color(0xFF544335), beardStyle = BeardStyle.NONE, expression = Expression.SERENE, isFemale = false, isTonsured = true)
            }
            else -> { // ID_SQUIRE
                drawLegsAndBoots(cx, oy, Color(0xFF4A3B2C), leatherMid)
                drawShadedTunic(cx, shY, oy + 174f, 29f, Color(0xFF7D2722), Color(0xFFA23831), leatherDark, withBelt = true, beltCol = leatherMid)
                drawArmWithProp(cx - 23f, shY + 4f, cx - 34f, oy + 132f, cx - 38f, oy + 106f, Color(0xFFD6C8AE), skinFair, prop = PropType.NONE)
                drawArmWithProp(cx + 23f, shY + 4f, cx + 38f, oy + 122f, cx + 44f, oy + 92f, Color(0xFFD6C8AE), skinFair, prop = PropType.PENNANT)
                drawRealisticHead(cx, headY, skinFair, hairColor = Color(0xFF7A4F2C), beardStyle = BeardStyle.NONE, expression = Expression.CHEER, isFemale = false)
                drawFeltCap(cx, headY, Color(0xFF7D2722))
            }
        }
    }

    private enum class BeardStyle { NONE, STUBBLE, GOATEE, FULL, FORKED, ROYAL }
    private enum class Expression { SERENE, STERN, CHEER, SHOUT, SCOWL, BLOW }
    private enum class PropType { NONE, FIST, TANKARD, CHALICE, SCEPTER, HALBERD, CROZIER, KERCHIEF, POINT, TRUMPET, MAROTTE, SHIELD, PENNANT }

    private fun DrawScope.drawLegsAndBoots(cx: Float, oy: Float, hoseCol: Color, bootCol: Color) {
        for (side in -1..1 step 2) {
            val lx = cx + side * 12f
            drawLine(ink, Offset(lx, oy + 174f), Offset(lx + side * 2f, oy + 240f), strokeWidth = 17f, cap = StrokeCap.Round)
            drawLine(hoseCol, Offset(lx, oy + 174f), Offset(lx + side * 2f, oy + 216f), strokeWidth = 13f, cap = StrokeCap.Round)
            drawLine(bootCol, Offset(lx + side * 1f, oy + 208f), Offset(lx + side * 2f, oy + 242f), strokeWidth = 13f, cap = StrokeCap.Round)
            drawOval(bootCol, Offset(lx - 7f + side * 2f, oy + 236f), Size(16f, 9f))
            drawOval(ink, Offset(lx - 7f + side * 2f, oy + 236f), Size(16f, 9f), style = strokeThin)
        }
    }

    private fun DrawScope.drawGownSkirt(cx: Float, topY: Float, botY: Float, botHalfW: Float, darkCol: Color, midCol: Color, trimCol: Color) {
        tmpPath.reset()
        tmpPath.moveTo(cx - 24f, topY)
        tmpPath.lineTo(cx + 24f, topY)
        tmpPath.lineTo(cx + botHalfW, botY)
        tmpPath.lineTo(cx - botHalfW, botY)
        tmpPath.close()
        drawPath(
            tmpPath,
            Brush.horizontalGradient(listOf(darkCol, midCol, darkCol), cx - botHalfW, cx + botHalfW),
        )
        for (f in -2..2) {
            drawLine(
                ink.copy(alpha = 0.28f),
                Offset(cx + f * 7f, topY + 4f),
                Offset(cx + f * (botHalfW * 0.30f), botY - 4f),
                strokeWidth = 2f,
            )
        }
        drawRect(trimCol.copy(alpha = 0.85f), Offset(cx - botHalfW + 2f, botY - 6f), Size(botHalfW * 2f - 4f, 4f))
        drawPath(tmpPath, ink, style = strokeInk)
    }

    private fun DrawScope.drawCloakBack(cx: Float, topY: Float, botY: Float, botHalfW: Float, col: Color, trimCol: Color) {
        tmpPath.reset()
        tmpPath.moveTo(cx - 34f, topY)
        tmpPath.lineTo(cx + 34f, topY)
        tmpPath.lineTo(cx + botHalfW, botY)
        tmpPath.lineTo(cx - botHalfW, botY)
        tmpPath.close()
        drawPath(tmpPath, col)
        drawLine(trimCol, Offset(cx - 34f, topY), Offset(cx - botHalfW, botY), strokeWidth = 3f)
        drawLine(trimCol, Offset(cx + 34f, topY), Offset(cx + botHalfW, botY), strokeWidth = 3f)
        drawPath(tmpPath, ink, style = strokeInk)
    }

    private fun DrawScope.drawShadedTunic(
        cx: Float,
        shY: Float,
        hemY: Float,
        halfW: Float,
        darkCol: Color,
        litCol: Color,
        trimCol: Color,
        withBelt: Boolean,
        beltCol: Color,
    ) {
        val waistY = shY + 50f
        tmpPath.reset()
        tmpPath.moveTo(cx - halfW, shY + 8f)
        tmpPath.quadraticTo(cx, shY - 4f, cx + halfW, shY + 8f)
        tmpPath.lineTo(cx + halfW * 0.82f, waistY)
        tmpPath.lineTo(cx + halfW * 0.98f, hemY)
        tmpPath.lineTo(cx - halfW * 0.98f, hemY)
        tmpPath.lineTo(cx - halfW * 0.82f, waistY)
        tmpPath.close()
        drawPath(
            tmpPath,
            Brush.horizontalGradient(listOf(darkCol, litCol, darkCol), cx - halfW, cx + halfW),
        )
        // Fabric drape folds & chest shading
        drawLine(ink.copy(alpha = 0.25f), Offset(cx - 9f, shY + 14f), Offset(cx - 12f, hemY - 6f), strokeWidth = 2.2f)
        drawLine(ink.copy(alpha = 0.25f), Offset(cx + 10f, shY + 14f), Offset(cx + 13f, hemY - 6f), strokeWidth = 2.2f)
        drawLine(Color(0x28FFFFFF), Offset(cx - 2f, shY + 12f), Offset(cx - 2f, hemY - 8f), strokeWidth = 3f)
        // Bottom hem trim
        drawLine(trimCol.copy(alpha = 0.8f), Offset(cx - halfW * 0.94f, hemY - 3f), Offset(cx + halfW * 0.94f, hemY - 3f), strokeWidth = 3.2f)
        drawPath(tmpPath, ink, style = strokeInk)

        if (withBelt) {
            drawRect(beltCol, Offset(cx - halfW * 0.83f, waistY - 4f), Size(halfW * 1.66f, 8f))
            drawRect(ink, Offset(cx - halfW * 0.83f, waistY - 4f), Size(halfW * 1.66f, 8f), style = strokeThin)
            drawRoundRect(gold, Offset(cx - 5.5f, waistY - 5.5f), Size(11f, 11f), CornerRadius(2f, 2f))
            drawRoundRect(ink, Offset(cx - 5.5f, waistY - 5.5f), Size(11f, 11f), CornerRadius(2f, 2f), style = strokeThin)
            // Hanging leather belt pouch
            drawRoundRect(leatherMid, Offset(cx + halfW * 0.40f, waistY + 4f), Size(10f, 12f), CornerRadius(3f, 3f))
            drawRoundRect(ink, Offset(cx + halfW * 0.40f, waistY + 4f), Size(10f, 12f), CornerRadius(3f, 3f), style = strokeThin)
        }
    }

    private fun DrawScope.drawQuarteredTabard(cx: Float, shY: Float, hemY: Float, halfW: Float, colA: Color, colB: Color, trimCol: Color) {
        val waistY = shY + 50f
        // Left half
        tmpPath.reset()
        tmpPath.moveTo(cx - halfW, shY + 8f)
        tmpPath.lineTo(cx, shY)
        tmpPath.lineTo(cx, hemY)
        tmpPath.lineTo(cx - halfW * 0.95f, hemY)
        tmpPath.lineTo(cx - halfW * 0.82f, waistY)
        tmpPath.close()
        drawPath(tmpPath, colA)
        // Right half
        tmpPath.reset()
        tmpPath.moveTo(cx, shY)
        tmpPath.lineTo(cx + halfW, shY + 8f)
        tmpPath.lineTo(cx + halfW * 0.82f, waistY)
        tmpPath.lineTo(cx + halfW * 0.95f, hemY)
        tmpPath.lineTo(cx, hemY)
        tmpPath.close()
        drawPath(tmpPath, colB)
        // Gold cross emblem on chest
        drawLine(trimCol, Offset(cx, shY + 8f), Offset(cx, shY + 38f), strokeWidth = 4f)
        drawLine(trimCol, Offset(cx - 12f, shY + 20f), Offset(cx + 12f, shY + 20f), strokeWidth = 4f)
        drawRect(leatherDark, Offset(cx - halfW * 0.83f, waistY - 4f), Size(halfW * 1.66f, 7f))
        drawRect(gold, Offset(cx - 4.5f, waistY - 5f), Size(9f, 9f))
    }

    private fun DrawScope.drawBrocadeTrim(cx: Float, topY: Float, botY: Float) {
        drawRect(gold, Offset(cx - 4.5f, topY), Size(9f, botY - topY))
        drawRect(ink.copy(alpha = 0.6f), Offset(cx - 4.5f, topY), Size(9f, botY - topY), style = strokeThin)
        var y = topY + 10f
        while (y < botY - 8f) {
            drawCircle(Color(0xFF9C201D), 2.5f, Offset(cx, y))
            y += 14f
        }
    }

    private fun DrawScope.drawErmineMantle(cx: Float, shY: Float, width: Float, height: Float) {
        tmpPath.reset()
        tmpPath.moveTo(cx - width, shY + 12f)
        tmpPath.quadraticTo(cx, shY - 8f, cx + width, shY + 12f)
        tmpPath.quadraticTo(cx + width * 0.7f, shY + height + 8f, cx, shY + height)
        tmpPath.quadraticTo(cx - width * 0.7f, shY + height + 8f, cx - width, shY + 12f)
        tmpPath.close()
        drawPath(tmpPath, Color(0xFFF3EFE6))
        drawPath(tmpPath, ink, style = strokeInk)
        for (i in -3..3) {
            val sx = cx + i * 9.5f
            val sy = shY + 10f + (abs(i) % 2) * 8f
            drawOval(ink, Offset(sx - 1.4f, sy), Size(2.8f, 5.2f))
        }
    }

    private fun DrawScope.drawFurCollar(cx: Float, shY: Float, width: Float, darkCol: Color, hiCol: Color) {
        drawOval(darkCol, Offset(cx - width, shY - 4f), Size(width * 2f, 22f))
        drawOval(hiCol, Offset(cx - width * 0.88f, shY - 2f), Size(width * 1.76f, 15f))
        drawOval(ink, Offset(cx - width, shY - 4f), Size(width * 2f, 22f), style = strokeInk)
    }

    private fun DrawScope.drawChainOfOffice(cx: Float, y: Float, halfW: Float) {
        tmpPath.reset()
        tmpPath.moveTo(cx - halfW, y)
        tmpPath.quadraticTo(cx, y + 22f, cx + halfW, y)
        drawPath(tmpPath, goldBright, style = Stroke(4.2f, cap = StrokeCap.Round))
        drawCircle(gold, 4.5f, Offset(cx, y + 12f))
        drawCircle(Color(0xFF9E1F1B), 2.3f, Offset(cx, y + 12f))
    }

    private fun DrawScope.drawNecklace(cx: Float, y: Float, pearlCol: Color) {
        for (i in -3..3) {
            val px = cx + i * 4.5f
            val py = y + 8f - (i * i) * 0.6f
            drawCircle(ink, 2.6f, Offset(px, py))
            drawCircle(pearlCol, 1.9f, Offset(px, py))
        }
    }

    private fun DrawScope.drawLeatherBaldric(cx: Float, shY: Float, waistY: Float, halfW: Float) {
        drawLine(ink, Offset(cx - halfW * 0.68f, shY + 2f), Offset(cx + halfW * 0.72f, waistY), strokeWidth = 10.5f)
        drawLine(leatherMid, Offset(cx - halfW * 0.68f, shY + 2f), Offset(cx + halfW * 0.72f, waistY), strokeWidth = 7.5f)
        drawCircle(gold, 4f, Offset(cx, (shY + waistY) * 0.5f))
    }

    private fun DrawScope.drawLeatherApron(cx: Float, shY: Float, hemY: Float, halfW: Float) {
        tmpPath.reset()
        tmpPath.moveTo(cx - 18f, shY + 8f)
        tmpPath.lineTo(cx + 18f, shY + 8f)
        tmpPath.lineTo(cx + halfW * 0.85f, hemY)
        tmpPath.lineTo(cx - halfW * 0.85f, hemY)
        tmpPath.close()
        drawPath(tmpPath, Brush.horizontalGradient(listOf(leatherDark, leatherMid, leatherDark), cx - halfW, cx + halfW))
        drawPath(tmpPath, ink, style = strokeInk)
        drawLine(leatherDark, Offset(cx - 15f, shY + 8f), Offset(cx - 18f, shY - 2f), strokeWidth = 4f)
        drawLine(leatherDark, Offset(cx + 15f, shY + 8f), Offset(cx + 18f, shY - 2f), strokeWidth = 4f)
    }

    private fun DrawScope.drawSteelBreastplateOverlay(cx: Float, shY: Float, waistY: Float, halfW: Float) {
        tmpPath.reset()
        tmpPath.moveTo(cx - halfW, shY + 6f)
        tmpPath.quadraticTo(cx, shY - 4f, cx + halfW, shY + 6f)
        tmpPath.lineTo(cx + halfW * 0.78f, waistY)
        tmpPath.quadraticTo(cx, waistY + 8f, cx - halfW * 0.78f, waistY)
        tmpPath.close()
        drawPath(tmpPath, Brush.horizontalGradient(listOf(steelDark, steelHi, steelMid, steelDark), cx - halfW, cx + halfW))
        drawLine(steelHi, Offset(cx, shY + 4f), Offset(cx, waistY + 4f), strokeWidth = 2.6f)
        drawCircle(gold, 2.2f, Offset(cx - halfW * 0.72f, shY + 14f))
        drawCircle(gold, 2.2f, Offset(cx + halfW * 0.72f, shY + 14f))
        drawPath(tmpPath, ink, style = strokeInk)
    }

    private fun DrawScope.drawShoulderPauldrons(cx: Float, shY: Float, halfW: Float) {
        for (side in -1..1 step 2) {
            val px = cx + side * (halfW - 6f)
            drawOval(steelDark, Offset(px - 13f, shY - 2f), Size(26f, 22f))
            drawOval(steelHi, Offset(px - 10f, shY), Size(18f, 11f))
            drawOval(ink, Offset(px - 13f, shY - 2f), Size(26f, 22f), style = strokeInk)
        }
    }

    private fun DrawScope.drawArmWithProp(
        sx: Float,
        sy: Float,
        ex: Float,
        ey: Float,
        hx: Float,
        hy: Float,
        sleeveCol: Color,
        handCol: Color,
        prop: PropType,
        isGauntlet: Boolean = false,
    ) {
        drawLine(ink, Offset(sx, sy), Offset(ex, ey), strokeWidth = 15f, cap = StrokeCap.Round)
        drawLine(ink, Offset(ex, ey), Offset(hx, hy), strokeWidth = 13.5f, cap = StrokeCap.Round)
        drawLine(sleeveCol, Offset(sx, sy), Offset(ex, ey), strokeWidth = 11f, cap = StrokeCap.Round)
        drawLine(sleeveCol, Offset(ex, ey), Offset(hx, hy), strokeWidth = 9.5f, cap = StrokeCap.Round)
        // Specular upper arm ridge
        drawLine(Color(0x28FFFFFF), Offset(sx, sy - 2f), Offset(ex, ey - 2f), strokeWidth = 3f, cap = StrokeCap.Round)

        // Held prop drawn behind/through fingers
        when (prop) {
            PropType.HALBERD -> {
                drawLine(ink, Offset(hx, hy + 115f), Offset(hx, 8f), strokeWidth = 6f)
                drawLine(leatherMid, Offset(hx, hy + 115f), Offset(hx, 8f), strokeWidth = 3.6f)
                tmpPath.reset()
                tmpPath.moveTo(hx, 6f)
                tmpPath.lineTo(hx + 6f, 26f)
                tmpPath.lineTo(hx + 20f, 32f)
                tmpPath.quadraticTo(hx + 16f, 44f, hx + 4f, 48f)
                tmpPath.lineTo(hx, 52f)
                tmpPath.lineTo(hx - 14f, 36f)
                tmpPath.close()
                drawPath(tmpPath, steelHi)
                drawPath(tmpPath, ink, style = strokeThin)
            }
            PropType.CROZIER -> {
                drawLine(ink, Offset(hx, hy + 88f), Offset(hx, 18f), strokeWidth = 5.5f)
                drawLine(gold, Offset(hx, hy + 88f), Offset(hx, 18f), strokeWidth = 3.2f)
                drawCircle(goldBright, 10f, Offset(hx - 6f, 22f), style = Stroke(3.6f))
            }
            PropType.SCEPTER -> {
                drawLine(gold, Offset(hx, hy + 16f), Offset(hx + 4f, hy - 34f), strokeWidth = 3.5f, cap = StrokeCap.Round)
                drawCircle(goldBright, 5.5f, Offset(hx + 4f, hy - 36f))
                drawCircle(Color(0xFF9E1F1B), 2.5f, Offset(hx + 4f, hy - 36f))
            }
            PropType.CHALICE -> {
                drawRect(gold, Offset(hx - 2f, hy - 10f), Size(4f, 10f))
                tmpPath.reset()
                tmpPath.moveTo(hx - 8f, hy - 22f)
                tmpPath.lineTo(hx + 8f, hy - 22f)
                tmpPath.lineTo(hx + 5f, hy - 10f)
                tmpPath.lineTo(hx - 5f, hy - 10f)
                tmpPath.close()
                drawPath(tmpPath, goldBright)
                drawPath(tmpPath, ink, style = strokeThin)
            }
            PropType.TANKARD -> {
                drawRoundRect(leatherMid, Offset(hx - 7f, hy - 18f), Size(14f, 18f), CornerRadius(3f, 3f))
                drawRect(Color(0xFFF3EBDA), Offset(hx - 6f, hy - 19f), Size(12f, 4f))
                drawLine(steelMid, Offset(hx - 7f, hy - 13f), Offset(hx + 7f, hy - 13f), strokeWidth = 2f)
                drawLine(steelMid, Offset(hx - 7f, hy - 5f), Offset(hx + 7f, hy - 5f), strokeWidth = 2f)
                drawRoundRect(ink, Offset(hx - 7f, hy - 18f), Size(14f, 18f), CornerRadius(3f, 3f), style = strokeThin)
            }
            PropType.TRUMPET -> {
                tmpPath.reset()
                tmpPath.moveTo(hx - 26f, hy - 20f)
                tmpPath.lineTo(hx + 22f, hy - 30f)
                tmpPath.lineTo(hx + 26f, hy - 14f)
                tmpPath.lineTo(hx - 26f, hy - 16f)
                tmpPath.close()
                drawPath(tmpPath, goldBright)
                drawPath(tmpPath, ink, style = strokeThin)
                // Hanging royal banneret
                drawRect(Color(0xFF8C201C), Offset(hx - 4f, hy - 15f), Size(20f, 16f))
                drawRect(gold, Offset(hx - 4f, hy - 15f), Size(20f, 16f), style = strokeThin)
            }
            PropType.PENNANT -> {
                drawLine(leatherDark, Offset(hx, hy + 14f), Offset(hx + 6f, 22f), strokeWidth = 3.5f)
                tmpPath.reset()
                tmpPath.moveTo(hx + 6f, 24f)
                tmpPath.lineTo(hx + 34f, 34f)
                tmpPath.lineTo(hx + 4f, 44f)
                tmpPath.close()
                drawPath(tmpPath, Color(0xFF9C2520))
                drawPath(tmpPath, ink, style = strokeThin)
            }
            PropType.MAROTTE -> {
                drawLine(leatherDark, Offset(hx, hy + 10f), Offset(hx - 6f, hy - 32f), strokeWidth = 3.5f)
                drawCircle(goldBright, 6f, Offset(hx - 7f, hy - 34f))
                drawCircle(Color(0xFF9C2520), 4f, Offset(hx - 7f, hy - 40f))
            }
            PropType.SHIELD -> {
                tmpPath.reset()
                tmpPath.moveTo(hx - 14f, hy - 24f)
                tmpPath.lineTo(hx + 14f, hy - 24f)
                tmpPath.lineTo(hx + 13f, hy + 4f)
                tmpPath.lineTo(hx, hy + 20f)
                tmpPath.lineTo(hx - 13f, hy + 4f)
                tmpPath.close()
                drawPath(tmpPath, Color(0xFF284261))
                drawLine(gold, Offset(hx, hy - 22f), Offset(hx, hy + 17f), strokeWidth = 3f)
                drawLine(gold, Offset(hx - 12f, hy - 6f), Offset(hx + 12f, hy - 6f), strokeWidth = 3f)
                drawPath(tmpPath, ink, style = strokeInk)
            }
            PropType.KERCHIEF -> {
                tmpPath.reset()
                tmpPath.moveTo(hx, hy)
                tmpPath.lineTo(hx + 10f, hy + 16f)
                tmpPath.lineTo(hx - 4f, hy + 18f)
                tmpPath.close()
                drawPath(tmpPath, Color(0xFFF3EFE6))
            }
            PropType.POINT -> {
                drawLine(handCol, Offset(hx, hy), Offset(hx + 9f, hy - 7f), strokeWidth = 3.2f, cap = StrokeCap.Round)
            }
            PropType.FIST, PropType.NONE -> Unit
        }

        // Articulated hand / gauntlet
        drawCircle(ink, 6.8f, Offset(hx, hy))
        drawCircle(if (isGauntlet) steelHi else handCol, 5.2f, Offset(hx, hy))
    }

    private fun DrawScope.drawRealisticHead(
        cx: Float,
        cy: Float,
        skin: Color,
        hairColor: Color,
        beardStyle: BeardStyle,
        expression: Expression,
        isFemale: Boolean,
        skipTopHair: Boolean = false,
        isTonsured: Boolean = false,
    ) {
        // Neck column + sternocleidomastoid shadow
        drawRect(ink, Offset(cx - 8f, cy + 12f), Size(16f, 20f))
        drawRect(skin.copy(alpha = 0.85f), Offset(cx - 6.5f, cy + 12f), Size(13f, 19f))
        drawOval(Color(0x36000000), Offset(cx - 7f, cy + 13f), Size(14f, 8f))

        // Ears
        drawOval(skin, Offset(cx - 19f, cy - 3f), Size(5f, 9f))
        drawOval(skin, Offset(cx + 14f, cy - 3f), Size(5f, 9f))

        // Back hair behind jaw/neck
        if (!skipTopHair) {
            if (isFemale) {
                drawRoundRect(hairColor, Offset(cx - 19f, cy - 12f), Size(38f, 36f), CornerRadius(14f, 14f))
            } else if (!isTonsured) {
                drawRoundRect(hairColor, Offset(cx - 18f, cy - 16f), Size(36f, 24f), CornerRadius(12f, 12f))
            }
        }

        // Sculpted oval face / jaw contour
        tmpPath.reset()
        tmpPath.moveTo(cx - 16f, cy - 4f)
        tmpPath.quadraticTo(cx - 16f, cy - 22f, cx, cy - 22f)
        tmpPath.quadraticTo(cx + 16f, cy - 22f, cx + 16f, cy - 4f)
        tmpPath.quadraticTo(cx + 15f, cy + 12f, cx + 7f, cy + 18f)
        tmpPath.quadraticTo(cx, cy + 21f, cx - 7f, cy + 18f)
        tmpPath.quadraticTo(cx - 15f, cy + 12f, cx - 16f, cy - 4f)
        tmpPath.close()
        drawPath(
            tmpPath,
            Brush.horizontalGradient(
                listOf(skin.copy(alpha = 0.86f), skin, skin.copy(alpha = 0.82f)),
                cx - 16f,
                cx + 16f,
            ),
        )
        // Cheekbone warmth & brow shadow
        drawOval(Color(0x28C45646), Offset(cx - 12f, cy + 1f), Size(7f, 4.5f))
        drawOval(Color(0x28C45646), Offset(cx + 5f, cy + 1f), Size(7f, 4.5f))
        drawPath(tmpPath, ink, style = strokeInk)

        // Hair fringe / tonsure ring
        if (isTonsured) {
            drawOval(hairColor, Offset(cx - 16f, cy - 14f), Size(32f, 8f), style = Stroke(3.5f))
        } else if (!skipTopHair) {
            tmpPath.reset()
            tmpPath.moveTo(cx - 16f, cy - 5f)
            tmpPath.quadraticTo(cx - 15f, cy - 22f, cx, cy - 22f)
            tmpPath.quadraticTo(cx + 15f, cy - 22f, cx + 16f, cy - 5f)
            tmpPath.quadraticTo(cx + 8f, cy - 13f, cx, cy - 11f)
            tmpPath.quadraticTo(cx - 8f, cy - 13f, cx - 16f, cy - 5f)
            tmpPath.close()
            drawPath(tmpPath, hairColor)
        }

        // Brows & Eyes (sclera + dark iris + upper lid)
        val browTilt = if (expression == Expression.SCOWL) 2.2f else -0.8f
        for (side in -1..1 step 2) {
            val ex = cx + side * 6.2f
            val ey = cy - 4.2f
            drawOval(Color(0xFFF6F2EA), Offset(ex - 3.2f, ey - 2.0f), Size(6.4f, 4.0f))
            drawCircle(Color(0xFF1D1714), 1.7f, Offset(ex + 0.4f, ey))
            drawLine(ink, Offset(ex - 3.4f, ey - 2.0f), Offset(ex + 3.4f, ey - 2.0f), strokeWidth = 1.4f)
            drawLine(
                hairColor,
                Offset(ex - 4.0f, ey - 4.6f - side * browTilt * 0.5f),
                Offset(ex + 4.0f, ey - 4.6f + side * browTilt * 0.5f),
                strokeWidth = 2.0f,
                cap = StrokeCap.Round,
            )
        }

        // Sculpted nose bridge & tip shadow
        drawLine(Color(0x555E3A24), Offset(cx, cy - 4f), Offset(cx - 0.8f, cy + 4.5f), strokeWidth = 1.6f, cap = StrokeCap.Round)
        drawLine(Color(0x665E3A24), Offset(cx - 2.4f, cy + 4.8f), Offset(cx + 2.4f, cy + 4.8f), strokeWidth = 1.5f, cap = StrokeCap.Round)

        // Facial Hair (underneath mouth or framing it)
        when (beardStyle) {
            BeardStyle.NONE -> Unit
            BeardStyle.STUBBLE -> {
                drawOval(hairColor.copy(alpha = 0.28f), Offset(cx - 11f, cy + 6f), Size(22f, 13f))
            }
            BeardStyle.GOATEE -> {
                tmpPath.reset()
                tmpPath.moveTo(cx - 7f, cy + 8f)
                tmpPath.lineTo(cx + 7f, cy + 8f)
                tmpPath.lineTo(cx, cy + 25f)
                tmpPath.close()
                drawPath(tmpPath, hairColor)
                drawLine(hairColor, Offset(cx - 7f, cy + 8.5f), Offset(cx + 7f, cy + 8.5f), strokeWidth = 2.4f, cap = StrokeCap.Round)
            }
            BeardStyle.FULL -> {
                tmpPath.reset()
                tmpPath.moveTo(cx - 15f, cy + 4f)
                tmpPath.quadraticTo(cx - 16f, cy + 25f, cx, cy + 29f)
                tmpPath.quadraticTo(cx + 16f, cy + 25f, cx + 15f, cy + 4f)
                tmpPath.close()
                drawPath(tmpPath, hairColor)
                drawPath(tmpPath, ink, style = strokeThin)
            }
            BeardStyle.FORKED -> {
                tmpPath.reset()
                tmpPath.moveTo(cx - 14f, cy + 4f)
                tmpPath.lineTo(cx - 8f, cy + 28f)
                tmpPath.lineTo(cx, cy + 21f)
                tmpPath.lineTo(cx + 8f, cy + 28f)
                tmpPath.lineTo(cx + 14f, cy + 4f)
                tmpPath.close()
                drawPath(tmpPath, hairColor)
                drawPath(tmpPath, ink, style = strokeThin)
            }
            BeardStyle.ROYAL -> {
                tmpPath.reset()
                tmpPath.moveTo(cx - 14f, cy + 5f)
                tmpPath.quadraticTo(cx - 12f, cy + 26f, cx, cy + 30f)
                tmpPath.quadraticTo(cx + 12f, cy + 26f, cx + 14f, cy + 5f)
                tmpPath.close()
                drawPath(tmpPath, hairColor)
                drawLine(Color(0xFFD5D1C8), Offset(cx - 4f, cy + 16f), Offset(cx, cy + 27f), strokeWidth = 2.2f)
                drawPath(tmpPath, ink, style = strokeThin)
            }
        }

        // Expressive mouth
        when (expression) {
            Expression.SHOUT -> {
                drawOval(Color(0xFF471614), Offset(cx - 5f, cy + 8.5f), Size(10f, 7f))
                drawRect(Color(0xFFF3EFE6), Offset(cx - 3.5f, cy + 9f), Size(7f, 2f))
            }
            Expression.CHEER -> {
                drawOval(Color(0xFF5A1D19), Offset(cx - 4.5f, cy + 8.5f), Size(9f, 4.8f))
                drawLine(Color(0xFFF3EFE6), Offset(cx - 3.2f, cy + 9.8f), Offset(cx + 3.2f, cy + 9.8f), strokeWidth = 1.6f)
            }
            Expression.BLOW -> {
                drawCircle(Color(0xFF4E1B18), 2.5f, Offset(cx, cy + 11f))
            }
            Expression.SCOWL, Expression.STERN -> {
                drawLine(ink, Offset(cx - 4.5f, cy + 11f), Offset(cx + 4.5f, cy + 10.5f), strokeWidth = 1.8f, cap = StrokeCap.Round)
            }
            Expression.SERENE -> {
                drawLine(Color(0xFF7D3D34), Offset(cx - 4f, cy + 10.5f), Offset(cx + 4f, cy + 10.5f), strokeWidth = 1.8f, cap = StrokeCap.Round)
            }
        }
    }

    // -------------------------------------------------------------------------
    // Headwear & Realistic Helmets
    // -------------------------------------------------------------------------

    private fun DrawScope.drawRoyalCrown(cx: Float, baseY: Float) {
        tmpPath.reset()
        tmpPath.moveTo(cx - 17f, baseY + 4f)
        tmpPath.lineTo(cx - 19f, baseY - 11f)
        tmpPath.lineTo(cx - 9f, baseY - 3f)
        tmpPath.lineTo(cx, baseY - 15f)
        tmpPath.lineTo(cx + 9f, baseY - 3f)
        tmpPath.lineTo(cx + 19f, baseY - 11f)
        tmpPath.lineTo(cx + 17f, baseY + 4f)
        tmpPath.close()
        drawPath(tmpPath, Brush.horizontalGradient(listOf(gold, goldBright, gold), cx - 18f, cx + 18f))
        drawPath(tmpPath, ink, style = strokeInk)
        drawCircle(Color(0xFFA81C1C), 2.8f, Offset(cx, baseY - 2f))
        drawCircle(Color(0xFF1F4F8A), 2.2f, Offset(cx - 11f, baseY - 1f))
        drawCircle(Color(0xFF1F4F8A), 2.2f, Offset(cx + 11f, baseY - 1f))
    }

    private fun DrawScope.drawVeilBack(cx: Float, headY: Float, botY: Float, col: Color) {
        tmpPath.reset()
        tmpPath.moveTo(cx - 18f, headY - 16f)
        tmpPath.lineTo(cx + 18f, headY - 16f)
        tmpPath.lineTo(cx + 28f, botY)
        tmpPath.lineTo(cx - 28f, botY)
        tmpPath.close()
        drawPath(tmpPath, col)
        drawPath(tmpPath, ink.copy(alpha = 0.45f), style = strokeThin)
    }

    private fun DrawScope.drawWimpleAndCirclet(cx: Float, headY: Float, goldCol: Color) {
        drawArc(
            color = Color(0xFFF3EFE6),
            startAngle = 195f,
            sweepAngle = 150f,
            useCenter = false,
            topLeft = Offset(cx - 19f, headY - 24f),
            size = Size(38f, 32f),
            style = Stroke(7f),
        )
        drawRect(goldCol, Offset(cx - 17f, headY - 18f), Size(34f, 4.5f))
        drawCircle(Color(0xFF28609A), 2.4f, Offset(cx, headY - 16f))
    }

    private fun DrawScope.drawHenninHat(cx: Float, baseY: Float, col: Color, trimCol: Color) {
        tmpPath.reset()
        tmpPath.moveTo(cx - 15f, baseY)
        tmpPath.lineTo(cx - 3f, baseY - 34f)
        tmpPath.lineTo(cx + 15f, baseY)
        tmpPath.close()
        drawPath(tmpPath, col)
        drawLine(trimCol, Offset(cx - 14f, baseY - 2f), Offset(cx + 14f, baseY - 2f), strokeWidth = 3f)
        drawPath(tmpPath, ink, style = strokeInk)
    }

    private fun DrawScope.drawBishopMitre(cx: Float, baseY: Float) {
        tmpPath.reset()
        tmpPath.moveTo(cx - 17f, baseY + 3f)
        tmpPath.lineTo(cx - 15f, baseY - 18f)
        tmpPath.lineTo(cx, baseY - 34f)
        tmpPath.lineTo(cx + 15f, baseY - 18f)
        tmpPath.lineTo(cx + 17f, baseY + 3f)
        tmpPath.close()
        drawPath(tmpPath, Color(0xFFF2EBDC))
        drawLine(gold, Offset(cx, baseY - 30f), Offset(cx, baseY + 2f), strokeWidth = 3.5f)
        drawLine(gold, Offset(cx - 12f, baseY - 12f), Offset(cx + 12f, baseY - 12f), strokeWidth = 3f)
        drawLine(gold, Offset(cx - 16f, baseY + 1f), Offset(cx + 16f, baseY + 1f), strokeWidth = 4f)
        drawPath(tmpPath, ink, style = strokeInk)
    }

    private fun DrawScope.drawKettleOrSalletHelm(cx: Float, headY: Float, isSallet: Boolean) {
        if (isSallet) {
            tmpPath.reset()
            tmpPath.moveTo(cx - 24f, headY + 10f)
            tmpPath.lineTo(cx - 19f, headY - 16f)
            tmpPath.quadraticTo(cx, headY - 28f, cx + 19f, headY - 12f)
            tmpPath.lineTo(cx + 18f, headY + 4f)
            tmpPath.lineTo(cx - 4f, headY + 4f)
            tmpPath.lineTo(cx - 12f, headY + 12f)
            tmpPath.close()
            drawPath(tmpPath, Brush.horizontalGradient(listOf(steelDark, steelHi, steelMid), cx - 22f, cx + 20f))
            drawLine(ink, Offset(cx - 2f, headY - 5f), Offset(cx + 17f, headY - 4f), strokeWidth = 2.8f)
            drawPath(tmpPath, ink, style = strokeInk)
        }
    }

    private fun DrawScope.drawBascinetOpenVisor(cx: Float, headY: Float) {
        // Chainmail aventail drape around jaw/neck
        drawRoundRect(Color(0xFF474C54), Offset(cx - 18f, headY + 6f), Size(36f, 20f), CornerRadius(8f, 8f))
        drawRoundRect(ink, Offset(cx - 18f, headY + 6f), Size(36f, 20f), CornerRadius(8f, 8f), style = strokeThin)
        // Bascinet skull dome + raised visor snout
        tmpPath.reset()
        tmpPath.moveTo(cx - 18f, headY + 4f)
        tmpPath.quadraticTo(cx - 17f, headY - 24f, cx, headY - 28f)
        tmpPath.quadraticTo(cx + 17f, headY - 24f, cx + 18f, headY + 4f)
        tmpPath.lineTo(cx + 15f, headY - 6f)
        tmpPath.lineTo(cx - 15f, headY - 6f)
        tmpPath.close()
        drawPath(tmpPath, Brush.horizontalGradient(listOf(steelDark, steelHi, steelMid), cx - 18f, cx + 18f))
        drawPath(tmpPath, ink, style = strokeInk)
        // Raised visor brow peak
        tmpPath.reset()
        tmpPath.moveTo(cx - 14f, headY - 12f)
        tmpPath.lineTo(cx + 4f, headY - 32f)
        tmpPath.lineTo(cx + 17f, headY - 14f)
        tmpPath.close()
        drawPath(tmpPath, steelMid)
        drawPath(tmpPath, ink, style = strokeInk)
    }

    private fun DrawScope.drawChaperonHat(cx: Float, headY: Float, col: Color, trimCol: Color) {
        drawOval(col, Offset(cx - 21f, headY - 26f), Size(42f, 18f))
        drawOval(ink, Offset(cx - 21f, headY - 26f), Size(42f, 18f), style = strokeInk)
        // Draped liripipe scarf tail
        tmpPath.reset()
        tmpPath.moveTo(cx - 18f, headY - 16f)
        tmpPath.quadraticTo(cx - 26f, headY, cx - 22f, headY + 24f)
        tmpPath.lineTo(cx - 15f, headY + 22f)
        tmpPath.close()
        drawPath(tmpPath, col)
        drawCircle(trimCol, 3.5f, Offset(cx + 4f, headY - 20f))
    }

    private fun DrawScope.drawFeatheredBeret(cx: Float, headY: Float, col: Color, featherCol: Color) {
        drawOval(col, Offset(cx - 20f, headY - 26f), Size(40f, 15f))
        drawOval(ink, Offset(cx - 20f, headY - 26f), Size(40f, 15f), style = strokeInk)
        // Plume feather sweeping right
        tmpPath.reset()
        tmpPath.moveTo(cx - 6f, headY - 24f)
        tmpPath.quadraticTo(cx + 10f, headY - 40f, cx + 26f, headY - 26f)
        tmpPath.quadraticTo(cx + 10f, headY - 30f, cx - 6f, headY - 24f)
        drawPath(tmpPath, featherCol)
    }

    private fun DrawScope.drawFeltCap(cx: Float, headY: Float, col: Color) {
        tmpPath.reset()
        tmpPath.moveTo(cx - 18f, headY - 10f)
        tmpPath.quadraticTo(cx - 14f, headY - 28f, cx + 4f, headY - 26f)
        tmpPath.quadraticTo(cx + 18f, headY - 24f, cx + 19f, headY - 10f)
        tmpPath.close()
        drawPath(tmpPath, col)
        drawPath(tmpPath, ink, style = strokeInk)
        drawLine(ink, Offset(cx - 18f, headY - 10f), Offset(cx + 19f, headY - 10f), strokeWidth = 4.5f, cap = StrokeCap.Round)
    }

    private fun DrawScope.drawHoodedCowl(cx: Float, headY: Float, shY: Float, darkCol: Color, midCol: Color) {
        tmpPath.reset()
        tmpPath.moveTo(cx - 26f, shY + 14f)
        tmpPath.lineTo(cx - 20f, headY - 14f)
        tmpPath.quadraticTo(cx, headY - 30f, cx + 20f, headY - 14f)
        tmpPath.lineTo(cx + 26f, shY + 14f)
        tmpPath.close()
        drawPath(tmpPath, midCol)
        drawPath(tmpPath, ink, style = strokeInk)
    }

    private fun DrawScope.drawMonkCowl(cx: Float, shY: Float) {
        drawOval(Color(0xFF3A2A1D), Offset(cx - 24f, shY - 6f), Size(48f, 18f))
        drawOval(ink, Offset(cx - 24f, shY - 6f), Size(48f, 18f), style = strokeThin)
    }

    private fun DrawScope.drawPeasantKerchief(cx: Float, headY: Float, col: Color) {
        tmpPath.reset()
        tmpPath.moveTo(cx - 19f, headY + 4f)
        tmpPath.quadraticTo(cx - 18f, headY - 24f, cx, headY - 24f)
        tmpPath.quadraticTo(cx + 18f, headY - 24f, cx + 19f, headY + 4f)
        tmpPath.lineTo(cx + 14f, headY - 10f)
        tmpPath.lineTo(cx - 14f, headY - 10f)
        tmpPath.close()
        drawPath(tmpPath, col)
        drawPath(tmpPath, ink, style = strokeInk)
    }

    private fun DrawScope.drawJesterCollar(cx: Float, shY: Float, halfW: Float) {
        tmpPath.reset()
        tmpPath.moveTo(cx - halfW, shY + 6f)
        tmpPath.lineTo(cx - 18f, shY + 20f)
        tmpPath.lineTo(cx - 6f, shY + 10f)
        tmpPath.lineTo(cx, shY + 22f)
        tmpPath.lineTo(cx + 6f, shY + 10f)
        tmpPath.lineTo(cx + 18f, shY + 20f)
        tmpPath.lineTo(cx + halfW, shY + 6f)
        tmpPath.close()
        drawPath(tmpPath, Color(0xFFD6A030))
        drawPath(tmpPath, ink, style = strokeThin)
        drawCircle(goldBright, 2.5f, Offset(cx - 18f, shY + 20f))
        drawCircle(goldBright, 2.5f, Offset(cx, shY + 22f))
        drawCircle(goldBright, 2.5f, Offset(cx + 18f, shY + 20f))
    }

    private fun DrawScope.drawJesterCap(cx: Float, headY: Float) {
        tmpPath.reset()
        tmpPath.moveTo(cx - 17f, headY - 8f)
        tmpPath.quadraticTo(cx - 26f, headY - 34f, cx - 34f, headY - 24f)
        tmpPath.lineTo(cx - 6f, headY - 18f)
        tmpPath.lineTo(cx + 4f, headY - 34f)
        tmpPath.lineTo(cx + 14f, headY - 18f)
        tmpPath.quadraticTo(cx + 28f, headY - 34f, cx + 34f, headY - 22f)
        tmpPath.lineTo(cx + 17f, headY - 8f)
        tmpPath.close()
        drawPath(tmpPath, Color(0xFF9C2520))
        drawPath(tmpPath, ink, style = strokeInk)
        drawCircle(goldBright, 3.2f, Offset(cx - 34f, headY - 24f))
        drawCircle(goldBright, 3.2f, Offset(cx + 4f, headY - 34f))
        drawCircle(goldBright, 3.2f, Offset(cx + 34f, headY - 22f))
    }
}
