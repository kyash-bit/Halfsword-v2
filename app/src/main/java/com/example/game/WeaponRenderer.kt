package com.example.game

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

internal object WeaponRenderer {
    private val inkColor = Color(0xFF141110)

    private fun shade(color: Color, factor: Float): Color = Color(
        red = (color.red * factor).coerceIn(0f, 1f),
        green = (color.green * factor).coerceIn(0f, 1f),
        blue = (color.blue * factor).coerceIn(0f, 1f),
        alpha = color.alpha,
    )

    private val tmpPath = Path()
    private val tmpPath2 = Path()
    private val tmpPath3 = Path()
    private val strokeCache = HashMap<Int, Stroke>(24)
    private val stroke3 = Stroke(width = 3f)
    private val stroke15 = Stroke(width = 1.5f)
    private val stroke16 = Stroke(width = 1.6f)
    internal var activeDetailLevel: QualityLevel = QualityLevel.HIGH

    private fun cachedStroke(width: Float, cap: StrokeCap = StrokeCap.Round, join: StrokeJoin = StrokeJoin.Round): Stroke {
        val q = (width * 4f).toInt().coerceIn(2, 240)
        val key = (q shl 2) or (if (join == StrokeJoin.Round) 1 else 0) or (if (cap == StrokeCap.Round) 2 else 0)
        return strokeCache[key] ?: Stroke(width = q * 0.25f, cap = cap, join = join).also { strokeCache[key] = it }
    }

    private val sideSigns = floatArrayOf(-1f, 1f)
    private val hammerProngOffsets = floatArrayOf(-0.028f, 0.028f)
    private val maulRivetOffsets = floatArrayOf(-0.05f, 0f, 0.05f)
    private val guisarmeSpikeOffsets = floatArrayOf(0.10f, 0.24f)
    private val voulgeBandFracs = floatArrayOf(0.70f, 0.80f)
    private val poleaxeSpikeOffsets = floatArrayOf(-0.025f, 0.025f)
    private val goedendagStudOffsets = floatArrayOf(-0.032f, 0f, 0.032f)
    private val roundShieldPlanks = floatArrayOf(-0.45f, 0f, 0.45f)

    private val flambergeLeftX = FloatArray(15)
    private val flambergeLeftY = FloatArray(15)
    private val flambergeRightX = FloatArray(15)
    private val flambergeRightY = FloatArray(15)

    private class WeaponFrame {
        var pommel: Offset = Offset.Zero
        var tip: Offset = Offset.Zero
        var bladeStart: Offset = Offset.Zero
        var bladeStartFrac: Float = 0f
        var ppu: Float = 1f
        var dx: Float = 0f
        var dy: Float = 0f
        var len: Float = 1f
        var ux: Float = 1f
        var uy: Float = 0f
        var nx: Float = 0f
        var ny: Float = 1f
        var thick: Float = 1f
        var inkW: Float = 2f
        var steel: Color = Color.Gray
        var steelDark: Color = Color.DarkGray
        var steelEdge: Color = Color.LightGray
        var accent: Color = Color.Yellow
        var accentDark: Color = Color.Yellow
        var wood: Color = Color.Black
        var woodLight: Color = Color.Black
        var inkStroke: Stroke = stroke3

        fun set(
            pommel: Offset,
            tip: Offset,
            bladeStart: Offset,
            bladeStartFrac: Float,
            ppu: Float,
            dx: Float,
            dy: Float,
            len: Float,
            ux: Float,
            uy: Float,
            nx: Float,
            ny: Float,
            thick: Float,
            inkW: Float,
            steel: Color,
            steelDark: Color,
            steelEdge: Color,
            accent: Color,
            accentDark: Color,
            wood: Color,
            woodLight: Color,
        ) {
            this.pommel = pommel
            this.tip = tip
            this.bladeStart = bladeStart
            this.bladeStartFrac = bladeStartFrac
            this.ppu = ppu
            this.dx = dx
            this.dy = dy
            this.len = len
            this.ux = ux
            this.uy = uy
            this.nx = nx
            this.ny = ny
            this.thick = thick
            this.inkW = inkW
            this.steel = steel
            this.steelDark = steelDark
            this.steelEdge = steelEdge
            this.accent = accent
            this.accentDark = accentDark
            this.wood = wood
            this.woodLight = woodLight
            this.inkStroke = cachedStroke(inkW)
        }

        fun pt(frac: Float, latPpu: Float = 0f): Offset = Offset(
            pommel.x + dx * frac + nx * latPpu * ppu,
            pommel.y + dy * frac + ny * latPpu * ppu,
        )

        fun rel(origin: Offset, alongPpu: Float, latPpu: Float): Offset = Offset(
            origin.x + ux * alongPpu * ppu + nx * latPpu * ppu,
            origin.y + uy * alongPpu * ppu + ny * latPpu * ppu,
        )
    }

    private val reusableFrame = WeaponFrame()

    fun DrawScope.drawDetailedWeapon(
        weapon: WeaponType,
        pommel: Offset,
        tip: Offset,
        ppu: Float,
        isHalfSword: Boolean,
        bloodCoat: Float = 0f,
        goreQuality: QualityLevel = QualityLevel.HIGH,
        mirrorNormal: Boolean = false,
    ) {
        val dx = tip.x - pommel.x
        val dy = tip.y - pommel.y
        val len = max(1f, (tip - pommel).getDistance())
        val ux = dx / len
        val uy = dy / len
        val nx = if (mirrorNormal) uy else -uy
        val ny = if (mirrorNormal) -ux else ux
        val bladeStart = Offset(pommel.x + dx * weapon.bladeStartFrac, pommel.y + dy * weapon.bladeStartFrac)
        val steel = Color(weapon.steelTintHex)
        val accent = Color(weapon.accentHex)
        val wood = Color(weapon.shaftTintHex)

        val f = reusableFrame
        f.set(
            pommel = pommel,
            tip = tip,
            bladeStart = bladeStart,
            bladeStartFrac = weapon.bladeStartFrac,
            ppu = ppu,
            dx = dx,
            dy = dy,
            len = len,
            ux = ux,
            uy = uy,
            nx = nx,
            ny = ny,
            thick = weapon.bladeThickness * ppu,
            inkW = (0.014f * ppu).coerceIn(1.8f, 3.8f),
            steel = steel,
            steelDark = shade(steel, 0.64f),
            steelEdge = shade(steel, 1.24f),
            accent = accent,
            accentDark = shade(accent, 0.68f),
            wood = wood,
            woodLight = shade(wood, 1.32f),
        )

        when (weapon.visual) {
            WeaponVisual.STRAIGHT_SWORD -> drawStraightSword(f, guardHalf = 0.125f, fullerLen = 0.68f, pommelKind = 0)
            WeaponVisual.BASTARD_SWORD -> drawStraightSword(f, guardHalf = 0.145f, fullerLen = 0.62f, pommelKind = 1)
            WeaponVisual.ESTOC -> drawEstoc(f)
            WeaponVisual.GREATSWORD -> drawGreatsword(f, wavy = false)
            WeaponVisual.FLAMBERGE -> drawGreatsword(f, wavy = true)
            WeaponVisual.CLAYMORE -> drawClaymore(f)
            WeaponVisual.EXECUTIONER_SWORD -> drawExecutionerSword(f)
            WeaponVisual.CURVED_MESSER -> drawCurvedMesser(f, curve = 0.14f, isGross = false)
            WeaponVisual.GROSS_MESSER -> drawCurvedMesser(f, curve = 0.11f, isGross = true)
            WeaponVisual.FALCHION -> drawFalchion(f)
            WeaponVisual.DUSACK -> drawDusack(f)
            WeaponVisual.CINQUEDEA -> drawCinquedea(f)
            WeaponVisual.KATZBALGER -> drawKatzbalger(f)
            WeaponVisual.SIDE_SWORD -> drawSideSword(f)
            WeaponVisual.SCHIAVONA -> drawSchiavona(f)
            WeaponVisual.DAGGER -> drawRondelDagger(f)
            WeaponVisual.BOLLOCK_DAGGER -> drawBollockDagger(f)
            WeaponVisual.BASELARD -> drawBaselard(f)
            WeaponVisual.MAIN_GAUCHE -> drawMainGauche(f)
            WeaponVisual.MISERICORDE -> drawMisericorde(f)
            WeaponVisual.MACE -> drawFlangedMace(f, allSteel = false, flanges = 6)
            WeaponVisual.FLANGED_MACE -> drawFlangedMace(f, allSteel = true, flanges = 7)
            WeaponVisual.MORNINGSTAR -> drawMorningstar(f)
            WeaponVisual.WAR_FLAIL -> drawWarFlail(f)
            WeaponVisual.TWO_HAND_FLAIL -> drawTwoHandFlail(f)
            WeaponVisual.WAR_HAMMER -> drawWarHammer(f, longPole = false, fourProng = false)
            WeaponVisual.BEC_DE_CORBIN -> drawWarHammer(f, longPole = true, fourProng = false)
            WeaponVisual.LUCERNE_HAMMER -> drawWarHammer(f, longPole = true, fourProng = true)
            WeaponVisual.WAR_MAUL -> drawWarMaul(f)
            WeaponVisual.BATTLE_AXE -> drawBeardedAxe(f, scale = 1.0f, longShaft = false, hasRearFluke = false)
            WeaponVisual.DANE_AXE -> drawDaneAxe(f)
            WeaponVisual.LOCHABER_AXE -> drawLochaberAxe(f)
            WeaponVisual.BARDICHE -> drawBardiche(f)
            WeaponVisual.HAND_AXE -> drawBeardedAxe(f, scale = 0.86f, longShaft = false, hasRearFluke = false)
            WeaponVisual.HORSEMAN_AXE -> drawBeardedAxe(f, scale = 0.84f, longShaft = false, hasRearFluke = true, steelShaft = true)
            WeaponVisual.WOODSMAN_AXE -> drawWoodsmanAxe(f)
            WeaponVisual.SPEAR -> drawSpear(f, leafWidth = 0.052f, crossLugs = true, tassel = false)
            WeaponVisual.HEWING_SPEAR -> drawSpear(f, leafWidth = 0.072f, crossLugs = false, tassel = true)
            WeaponVisual.PARTISAN -> drawPartisan(f)
            WeaponVisual.RANSEUR -> drawRanseur(f)
            WeaponVisual.BILLHOOK -> drawBillhook(f, refined = false)
            WeaponVisual.GUISARME -> drawBillhook(f, refined = true)
            WeaponVisual.GLAIVE -> drawGlaive(f)
            WeaponVisual.VOULGE -> drawVoulge(f)
            WeaponVisual.HALBERD -> drawHalberd(f)
            WeaponVisual.POLEAXE -> drawPoleaxe(f)
            WeaponVisual.GOEDENDAG -> drawGoedendag(f)
        }

        // Dynamic blood smears & dripping beads accumulated during combat
        val coat = bloodCoat.coerceIn(0f, 1f)
        if (coat > 0.04f && goreQuality != QualityLevel.NONE) {
            drawBloodCoating(f, coat, goreQuality)
        }

        // Gold half-sword grip ring
        if (isHalfSword) {
            val midGrip = f.pt(weapon.halfSwordGripFrac)
            drawCircle(Color(0x9CE5C57B), 0.076f * ppu, midGrip, style = stroke3)
            drawCircle(inkColor.copy(alpha = 0.45f), 0.088f * ppu, midGrip, style = stroke15)
        }
    }

    // =========================================================================
    // SHARED BLACKSMITH PRIMITIVES
    // =========================================================================

    private fun DrawScope.inkLine(f: WeaponFrame, color: Color, a: Offset, b: Offset, w: Float, cap: StrokeCap = StrokeCap.Round) {
        if (activeDetailLevel != QualityLevel.NONE) {
            drawLine(inkColor, a, b, strokeWidth = w + f.inkW * 1.75f, cap = cap)
        }
        drawLine(color, a, b, strokeWidth = w, cap = cap)
    }

    private fun DrawScope.inkPath(f: WeaponFrame, path: Path, fill: Color) {
        drawPath(path, fill)
        if (activeDetailLevel != QualityLevel.NONE) {
            drawPath(path, inkColor, style = f.inkStroke)
        }
    }

    private fun DrawScope.drawWoodShaft(
        f: WeaponFrame,
        a: Offset,
        b: Offset,
        widthPpu: Float,
        langetFracStart: Float = 0.60f,
        langetFracEnd: Float = 0.80f,
        buttSpike: Boolean = true,
        leatherWrapFrac: Float? = 0.34f,
        steelShaft: Boolean = false,
    ) {
        val w = widthPpu * f.ppu
        val base = if (steelShaft) f.steelDark else f.wood
        val highlight = if (steelShaft) f.steelEdge.copy(alpha = 0.55f) else f.woodLight
        inkLine(f, base, a, b, w, StrokeCap.Butt)
        if (activeDetailLevel <= QualityLevel.LOW) {
            if (leatherWrapFrac != null) {
                val wa = f.pt((leatherWrapFrac - 0.10f).coerceAtLeast(0.05f))
                val wb = f.pt((leatherWrapFrac + 0.12f).coerceAtMost(0.65f))
                drawLine(Color(0xFF332016), wa, wb, strokeWidth = w * 1.12f, cap = StrokeCap.Butt)
            }
            return
        }
        // Lit wood/steel strip along upper side
        drawLine(
            color = highlight.copy(alpha = 0.58f),
            start = Offset(a.x + f.nx * w * 0.22f, a.y + f.ny * w * 0.22f),
            end = Offset(b.x + f.nx * w * 0.22f, b.y + f.ny * w * 0.22f),
            strokeWidth = max(1.2f, w * 0.26f),
            cap = StrokeCap.Round,
        )
        // Wood grain notch ticks
        if (!steelShaft) {
            val segs = 5
            for (i in 1 until segs) {
                val t = i.toFloat() / segs
                val gx = a.x + (b.x - a.x) * t
                val gy = a.y + (b.y - a.y) * t
                drawLine(
                    color = inkColor.copy(alpha = 0.25f),
                    start = Offset(gx - f.ux * 0.04f * f.ppu - f.nx * w * 0.28f, gy - f.uy * 0.04f * f.ppu - f.ny * w * 0.28f),
                    end = Offset(gx + f.ux * 0.04f * f.ppu + f.nx * w * 0.14f, gy + f.uy * 0.04f * f.ppu + f.ny * w * 0.14f),
                    strokeWidth = max(1f, w * 0.12f),
                )
            }
        }
        // Leather grip wrap near lower hand zone
        if (leatherWrapFrac != null) {
            val wa = f.pt((leatherWrapFrac - 0.10f).coerceAtLeast(0.05f))
            val wb = f.pt((leatherWrapFrac + 0.12f).coerceAtMost(0.65f))
            drawLine(Color(0xFF332016), wa, wb, strokeWidth = w * 1.12f, cap = StrokeCap.Butt)
            for (k in 0..5) {
                val kt = k / 5f
                val cx = wa.x + (wb.x - wa.x) * kt
                val cy = wa.y + (wb.y - wa.y) * kt
                drawLine(
                    color = Color(0xFF6B472E),
                    start = Offset(cx - f.nx * w * 0.50f - f.ux * 0.01f * f.ppu, cy - f.ny * w * 0.50f - f.uy * 0.01f * f.ppu),
                    end = Offset(cx + f.nx * w * 0.50f + f.ux * 0.01f * f.ppu, cy + f.ny * w * 0.50f + f.uy * 0.01f * f.ppu),
                    strokeWidth = max(1.1f, f.ppu * 0.008f),
                )
            }
            // Brass retaining rings
            drawLine(f.accent, Offset(wa.x - f.nx * w * 0.62f, wa.y - f.ny * w * 0.62f), Offset(wa.x + f.nx * w * 0.62f, wa.y + f.ny * w * 0.62f), strokeWidth = max(2f, f.ppu * 0.014f))
            drawLine(f.accent, Offset(wb.x - f.nx * w * 0.62f, wb.y - f.ny * w * 0.62f), Offset(wb.x + f.nx * w * 0.62f, wb.y + f.ny * w * 0.62f), strokeWidth = max(2f, f.ppu * 0.014f))
        }
        // Riveted iron langets anchoring head to shaft
        if (langetFracEnd > langetFracStart) {
            val la = f.pt(langetFracStart)
            val lb = f.pt(langetFracEnd)
            for (side in sideSigns) {
                val off = w * 0.44f * side
                drawLine(
                    color = f.steelDark,
                    start = Offset(la.x + f.nx * off, la.y + f.ny * off),
                    end = Offset(lb.x + f.nx * off, lb.y + f.ny * off),
                    strokeWidth = max(1.6f, w * 0.24f),
                    cap = StrokeCap.Butt,
                )
            }
            for (r in 0..2) {
                val rt = r / 2f
                val rp = Offset(la.x + (lb.x - la.x) * rt, la.y + (lb.y - la.y) * rt)
                drawCircle(f.accent, max(1.4f, w * 0.14f), rp)
            }
            // Socket collar band
            drawLine(
                f.steel,
                Offset(lb.x - f.nx * w * 0.72f, lb.y - f.ny * w * 0.72f),
                Offset(lb.x + f.nx * w * 0.72f, lb.y + f.ny * w * 0.72f),
                strokeWidth = max(2.2f, f.ppu * 0.020f),
            )
            drawLine(
                inkColor,
                Offset(lb.x - f.nx * w * 0.76f, lb.y - f.ny * w * 0.76f),
                Offset(lb.x + f.nx * w * 0.76f, lb.y + f.ny * w * 0.76f),
                strokeWidth = max(1f, f.inkW * 0.45f),
            )
        }
        // Bottom ferrule / spike cap
        if (buttSpike) {
            val capEnd = Offset(a.x - f.ux * 0.05f * f.ppu, a.y - f.uy * 0.05f * f.ppu)
            tmpPath.reset()
            tmpPath.moveTo(a.x + f.nx * w * 0.56f, a.y + f.ny * w * 0.56f)
            tmpPath.lineTo(capEnd.x, capEnd.y)
            tmpPath.lineTo(a.x - f.nx * w * 0.56f, a.y - f.ny * w * 0.56f)
            tmpPath.close()
            inkPath(f, tmpPath, f.steelDark)
        } else {
            drawCircle(inkColor, w * 0.62f + f.inkW * 0.6f, a)
            drawCircle(f.accent, w * 0.56f, a)
        }
    }

    private fun DrawScope.drawLeatherGrip(f: WeaponFrame, start: Offset, end: Offset, widthPpu: Float, darkWood: Boolean = false) {
        val w = widthPpu * f.ppu
        val base = if (darkWood) Color(0xFF472C1A) else Color(0xFF2E1E14)
        val cord = if (darkWood) Color(0xFF7B5030) else Color(0xFF6B482C)
        inkLine(f, base, start, end, w, StrokeCap.Butt)
        if (activeDetailLevel <= QualityLevel.LOW) return
        // Spiral cord wrap highlights
        val steps = 6
        for (i in 1 until steps) {
            val t = i.toFloat() / steps
            val cx = start.x + (end.x - start.x) * t
            val cy = start.y + (end.y - start.y) * t
            drawLine(
                color = cord,
                start = Offset(cx - f.nx * w * 0.46f - f.ux * 0.008f * f.ppu, cy - f.ny * w * 0.46f - f.uy * 0.008f * f.ppu),
                end = Offset(cx + f.nx * w * 0.46f + f.ux * 0.008f * f.ppu, cy + f.ny * w * 0.46f + f.uy * 0.008f * f.ppu),
                strokeWidth = max(1.1f, w * 0.16f),
            )
        }
        // Central brass spacer ring
        val mid = Offset((start.x + end.x) * 0.5f, (start.y + end.y) * 0.5f)
        drawLine(
            f.accent,
            Offset(mid.x - f.nx * w * 0.58f, mid.y - f.ny * w * 0.58f),
            Offset(mid.x + f.nx * w * 0.58f, mid.y + f.ny * w * 0.58f),
            strokeWidth = max(1.8f, f.ppu * 0.014f),
        )
    }

    private fun DrawScope.drawPommel(f: WeaponFrame, kind: Int, r: Float) {
        val c = f.pommel
        if (activeDetailLevel <= QualityLevel.LOW) {
            if (activeDetailLevel == QualityLevel.LOW) {
                drawCircle(inkColor, r + f.inkW * 0.7f, c)
            }
            drawCircle(if (kind == 1) f.steel else f.accent, r, c)
            return
        }
        when (kind) {
            0 -> {
                // Wheel pommel with inner recessed coin & peen block
                drawCircle(inkColor, r + f.inkW * 0.85f, c)
                drawCircle(f.accent, r, c)
                drawCircle(f.accentDark, r * 0.62f, c)
                drawCircle(f.steelEdge.copy(alpha = 0.7f), r * 0.28f, c)
            }
            1 -> {
                // Faceted pear / scent-stopper pommel
                tmpPath.reset()
                tmpPath.moveTo(c.x - f.ux * r * 1.25f, c.y - f.uy * r * 1.25f)
                tmpPath.lineTo(c.x + f.nx * r * 0.82f, c.y + f.ny * r * 0.82f)
                tmpPath.lineTo(c.x + f.ux * r * 0.95f + f.nx * r * 0.45f, c.y + f.uy * r * 0.95f + f.ny * r * 0.45f)
                tmpPath.lineTo(c.x + f.ux * r * 0.95f - f.nx * r * 0.45f, c.y + f.uy * r * 0.95f - f.ny * r * 0.45f)
                tmpPath.lineTo(c.x - f.nx * r * 0.82f, c.y - f.ny * r * 0.82f)
                tmpPath.close()
                inkPath(f, tmpPath, f.steel)
                drawLine(f.steelEdge, f.rel(c, -0.02f, 0.008f), f.rel(c, 0.02f, 0.005f), max(1.2f, r * 0.25f))
            }
            2 -> {
                // Cat-head / lion-head Venetian pommel
                drawCircle(inkColor, r * 1.05f + f.inkW * 0.8f, c)
                drawCircle(f.accent, r * 1.02f, c)
                drawCircle(f.steelDark, r * 0.52f, c)
                drawCircle(f.steelEdge, r * 0.22f, Offset(c.x + f.nx * r * 0.26f, c.y + f.ny * r * 0.26f))
            }
            else -> {
                // Heavy fishtail / flared disc pommel
                tmpPath.reset()
                tmpPath.moveTo(c.x - f.ux * r * 0.9f + f.nx * r * 1.1f, c.y - f.uy * r * 0.9f + f.ny * r * 1.1f)
                tmpPath.lineTo(c.x + f.ux * r * 0.9f + f.nx * r * 0.5f, c.y + f.uy * r * 0.9f + f.ny * r * 0.5f)
                tmpPath.lineTo(c.x + f.ux * r * 0.9f - f.nx * r * 0.5f, c.y + f.uy * r * 0.9f - f.ny * r * 0.5f)
                tmpPath.lineTo(c.x - f.ux * r * 0.9f - f.nx * r * 1.1f, c.y - f.uy * r * 0.9f - f.ny * r * 1.1f)
                tmpPath.close()
                inkPath(f, tmpPath, f.accent)
            }
        }
    }

    private fun DrawScope.drawTwoToneBlade(
        f: WeaponFrame,
        baseHalfW: Float,
        tipHalfW: Float = 0f,
        fullerFrac: Float = 0.65f,
        etchTicks: Boolean = false,
    ) {
        val bs = f.bladeStart
        val t = f.tip
        val tipTop = Offset(t.x + f.nx * tipHalfW, t.y + f.ny * tipHalfW)
        val tipBot = Offset(t.x - f.nx * tipHalfW, t.y - f.ny * tipHalfW)
        val baseTop = Offset(bs.x + f.nx * baseHalfW, bs.y + f.ny * baseHalfW)
        val baseBot = Offset(bs.x - f.nx * baseHalfW, bs.y - f.ny * baseHalfW)

        if (activeDetailLevel <= QualityLevel.LOW) {
            tmpPath.reset()
            tmpPath.moveTo(baseTop.x, baseTop.y)
            tmpPath.lineTo(tipTop.x, tipTop.y)
            if (tipHalfW > 1f) tmpPath.lineTo(tipBot.x, tipBot.y)
            tmpPath.lineTo(baseBot.x, baseBot.y)
            tmpPath.close()
            drawPath(tmpPath, f.steel)
            if (activeDetailLevel == QualityLevel.LOW) {
                drawPath(tmpPath, inkColor, style = f.inkStroke)
            }
            return
        }

        // Dark lower bevel
        tmpPath.reset()
        tmpPath.moveTo(bs.x, bs.y)
        tmpPath.lineTo(t.x, t.y)
        tmpPath.lineTo(tipBot.x, tipBot.y)
        tmpPath.lineTo(baseBot.x, baseBot.y)
        tmpPath.close()
        drawPath(tmpPath, f.steelDark)

        // Bright upper bevel
        tmpPath2.reset()
        tmpPath2.moveTo(bs.x, bs.y)
        tmpPath2.lineTo(baseTop.x, baseTop.y)
        tmpPath2.lineTo(tipTop.x, tipTop.y)
        tmpPath2.lineTo(t.x, t.y)
        tmpPath2.close()
        drawPath(tmpPath2, f.steel)

        // Outer bold ink contour
        tmpPath3.reset()
        tmpPath3.moveTo(baseTop.x, baseTop.y)
        tmpPath3.lineTo(tipTop.x, tipTop.y)
        if (tipHalfW > 1f) tmpPath3.lineTo(tipBot.x, tipBot.y)
        tmpPath3.lineTo(baseBot.x, baseBot.y)
        tmpPath3.close()
        drawPath(tmpPath3, inkColor, style = f.inkStroke)

        // Central recessed fuller groove + highlight lip
        if (fullerFrac > 0.08f) {
            val fStart = Offset(bs.x + (t.x - bs.x) * 0.05f, bs.y + (t.y - bs.y) * 0.05f)
            val fEnd = Offset(bs.x + (t.x - bs.x) * fullerFrac, bs.y + (t.y - bs.y) * fullerFrac)
            drawLine(
                color = inkColor.copy(alpha = 0.42f),
                start = fStart,
                end = fEnd,
                strokeWidth = max(1.6f, baseHalfW * 0.36f),
                cap = StrokeCap.Round,
            )
            drawLine(
                color = f.steelEdge.copy(alpha = 0.72f),
                start = Offset(fStart.x + f.nx * baseHalfW * 0.14f, fStart.y + f.ny * baseHalfW * 0.14f),
                end = Offset(fEnd.x + f.nx * baseHalfW * 0.08f, fEnd.y + f.ny * baseHalfW * 0.08f),
                strokeWidth = max(1.0f, baseHalfW * 0.14f),
                cap = StrokeCap.Round,
            )
        }

        // Sharp upper edge gleam
        drawLine(
            color = Color(0xFFF6F9FC).copy(alpha = 0.85f),
            start = Offset(baseTop.x * 0.94f + bs.x * 0.06f, baseTop.y * 0.94f + bs.y * 0.06f),
            end = Offset(tipTop.x * 0.92f + t.x * 0.08f, tipTop.y * 0.92f + t.y * 0.08f),
            strokeWidth = max(1.2f, baseHalfW * 0.15f),
        )

        // Etched inlaid gold marks near ricasso
        if (etchTicks) {
            for (k in 0..2) {
                val p = Offset(bs.x + (t.x - bs.x) * (0.10f + k * 0.055f), bs.y + (t.y - bs.y) * (0.10f + k * 0.055f))
                drawCircle(f.accent.copy(alpha = 0.8f), max(1.3f, baseHalfW * 0.16f), p)
            }
        }
    }

    private fun DrawScope.drawTassel(f: WeaponFrame, anchor: Offset, color: Color = Color(0xFF9F221C)) {
        if (activeDetailLevel <= QualityLevel.LOW) return
        val len = 0.095f * f.ppu
        val endA = Offset(anchor.x - f.ux * len * 0.7f - f.nx * len * 0.72f, anchor.y - f.uy * len * 0.7f - f.ny * len * 0.72f)
        val endB = Offset(anchor.x - f.ux * len * 0.92f - f.nx * len * 0.35f, anchor.y - f.uy * len * 0.92f - f.ny * len * 0.35f)
        drawLine(inkColor, anchor, endA, strokeWidth = max(4.5f, 0.028f * f.ppu), cap = StrokeCap.Round)
        drawLine(color, anchor, endA, strokeWidth = max(2.8f, 0.018f * f.ppu), cap = StrokeCap.Round)
        drawLine(inkColor, anchor, endB, strokeWidth = max(4.0f, 0.024f * f.ppu), cap = StrokeCap.Round)
        drawLine(f.accent, anchor, endB, strokeWidth = max(2.2f, 0.014f * f.ppu), cap = StrokeCap.Round)
    }

    private fun DrawScope.drawBloodCoating(f: WeaponFrame, coat: Float, goreQuality: QualityLevel) {
        val edgeStart = Offset(
            f.bladeStart.x + (f.tip.x - f.bladeStart.x) * (0.48f - coat * 0.36f),
            f.bladeStart.y + (f.tip.y - f.bladeStart.y) * (0.48f - coat * 0.36f),
        )
        drawLine(
            color = Color(0xFF5A0806).copy(alpha = (0.42f + coat * 0.48f).coerceAtMost(0.9f)),
            start = edgeStart,
            end = f.tip,
            strokeWidth = max(2.8f, f.thick * (0.54f + coat * 0.42f)),
            cap = StrokeCap.Butt,
        )
        if (goreQuality == QualityLevel.LOW) return
        if (goreQuality >= QualityLevel.HIGH) {
            drawLine(
                color = Color(0xFFBD1A14).copy(alpha = (0.35f + coat * 0.52f).coerceAtMost(0.88f)),
                start = Offset(edgeStart.x + f.nx * f.thick * 0.24f, edgeStart.y + f.ny * f.thick * 0.24f),
                end = Offset(f.tip.x - f.ux * 0.04f * f.ppu + f.nx * f.thick * 0.14f, f.tip.y - f.uy * 0.04f * f.ppu + f.ny * f.thick * 0.14f),
                strokeWidth = max(2.0f, f.thick * 0.30f),
                cap = StrokeCap.Butt,
            )
        }
        val maxBeads = if (goreQuality == QualityLevel.MEDIUM) 2 else 4
        val beadCount = (1 + (coat * maxBeads).toInt()).coerceAtMost(maxBeads)
        for (b in 0 until beadCount) {
            val frac = 0.25f + b * (0.68f / beadCount)
            val side = if (b % 2 == 0) 1f else -1f
            val bx = f.bladeStart.x + (f.tip.x - f.bladeStart.x) * frac + f.nx * f.thick * 0.38f * side
            val by = f.bladeStart.y + (f.tip.y - f.bladeStart.y) * frac + f.ny * f.thick * 0.38f * side
            drawCircle(
                color = Color(0xFF8C110D).copy(alpha = (0.55f + coat * 0.4f).coerceAtMost(0.92f)),
                radius = max(2.2f, f.thick * (0.26f + coat * 0.16f)),
                center = Offset(bx, by),
            )
        }
    }

    // =========================================================================
    // SWORDS
    // =========================================================================

    private fun DrawScope.drawStraightSword(f: WeaponFrame, guardHalf: Float, fullerLen: Float, pommelKind: Int) {
        drawLeatherGrip(f, f.pommel, f.bladeStart, 0.036f)
        drawPommel(f, pommelKind, max(4.8f, f.thick * 0.94f))
        drawTwoToneBlade(f, baseHalfW = f.thick * 0.72f, fullerFrac = fullerLen, etchTicks = pommelKind == 1)
        val g = guardHalf * f.ppu
        inkLine(
            f, f.accent,
            Offset(f.bladeStart.x + f.nx * g, f.bladeStart.y + f.ny * g),
            Offset(f.bladeStart.x - f.nx * g, f.bladeStart.y - f.ny * g),
            max(4f, 0.034f * f.ppu),
        )
        // Quillon finials
        for (side in sideSigns) {
            val q = Offset(f.bladeStart.x + f.nx * g * side, f.bladeStart.y + f.ny * g * side)
            drawCircle(inkColor, max(3f, 0.022f * f.ppu) + f.inkW * 0.6f, q)
            drawCircle(f.accentDark, max(2.5f, 0.020f * f.ppu), q)
        }
        // Rain-guard / chape plaque
        drawCircle(inkColor, max(2.8f, 0.022f * f.ppu) + f.inkW * 0.5f, f.bladeStart)
        drawCircle(f.accent, max(2.4f, 0.020f * f.ppu), f.bladeStart)
    }

    private fun DrawScope.drawEstoc(f: WeaponFrame) {
        drawLeatherGrip(f, f.pommel, f.bladeStart, 0.034f)
        drawPommel(f, 1, max(4.8f, f.thick * 1.15f))
        // Rigid triangular armor-piercing blade with strong central spine
        drawTwoToneBlade(f, baseHalfW = f.thick * 0.62f, fullerFrac = 0.0f)
        drawLine(f.steelEdge, f.bladeStart, f.tip, strokeWidth = max(1.4f, f.thick * 0.24f))
        val g = 0.135f * f.ppu
        inkLine(
            f, f.steel,
            Offset(f.bladeStart.x + f.nx * g, f.bladeStart.y + f.ny * g),
            Offset(f.bladeStart.x - f.nx * g, f.bladeStart.y - f.ny * g),
            max(3.6f, 0.028f * f.ppu),
        )
        // Knuckle bow ring
        drawCircle(f.steelDark, 0.044f * f.ppu, f.rel(f.bladeStart, 0.04f, 0.04f), style = cachedStroke(max(2f, f.ppu * 0.014f)))
    }

    private fun DrawScope.drawGreatsword(f: WeaponFrame, wavy: Boolean) {
        drawLeatherGrip(f, f.pommel, f.bladeStart, 0.042f)
        drawPommel(f, 1, max(6f, f.thick * 0.92f))
        if (wavy) {
            // Flame-undulating Flamberge blade (zero allocations)
            val steps = 14
            for (i in 0..steps) {
                val t = i.toFloat() / steps
                val cx = f.bladeStart.x + (f.tip.x - f.bladeStart.x) * t
                val cy = f.bladeStart.y + (f.tip.y - f.bladeStart.y) * t
                val taper = (1f - t * 0.85f).coerceAtLeast(0.08f)
                val wave = if (i in 1 until steps) sin(t * PI * 6.0).toFloat() * 0.022f * f.ppu * taper else 0f
                val hw = f.thick * 0.72f * taper
                flambergeLeftX[i] = cx + f.nx * (hw + wave)
                flambergeLeftY[i] = cy + f.ny * (hw + wave)
                flambergeRightX[i] = cx - f.nx * (hw - wave)
                flambergeRightY[i] = cy - f.ny * (hw - wave)
            }
            tmpPath.reset()
            tmpPath.moveTo(flambergeLeftX[0], flambergeLeftY[0])
            for (i in 1..steps) tmpPath.lineTo(flambergeLeftX[i], flambergeLeftY[i])
            for (i in steps downTo 0) tmpPath.lineTo(flambergeRightX[i], flambergeRightY[i])
            tmpPath.close()
            inkPath(f, tmpPath, f.steel)
            drawLine(f.steelDark, f.bladeStart, f.tip, strokeWidth = max(1.8f, f.thick * 0.24f))
        } else {
            drawTwoToneBlade(f, baseHalfW = f.thick * 0.74f, fullerFrac = 0.68f, etchTicks = true)
        }
        // Leather-wrapped ricasso section
        val ricEnd = f.pt(0.35f)
        drawLine(Color(0xFF3E2618), f.bladeStart, ricEnd, strokeWidth = f.thick * 0.88f, cap = StrokeCap.Butt)
        // Massive crossguard + side rings
        val g = 0.19f * f.ppu
        inkLine(
            f, f.accent,
            Offset(f.bladeStart.x + f.nx * g, f.bladeStart.y + f.ny * g),
            Offset(f.bladeStart.x - f.nx * g, f.bladeStart.y - f.ny * g),
            max(4.5f, 0.038f * f.ppu),
        )
        val ringInkStroke = cachedStroke(max(3f, f.ppu * 0.022f))
        val ringGoldStroke = cachedStroke(max(1.6f, f.ppu * 0.012f))
        for (side in sideSigns) {
            val ringCenter = Offset(f.bladeStart.x + f.nx * 0.055f * f.ppu * side, f.bladeStart.y + f.ny * 0.055f * f.ppu * side)
            drawCircle(inkColor, 0.045f * f.ppu, ringCenter, style = ringInkStroke)
            drawCircle(f.accent, 0.045f * f.ppu, ringCenter, style = ringGoldStroke)
        }
        // Pariershaken parrying lugs above ricasso
        for (side in sideSigns) {
            val lugEnd = f.rel(ricEnd, 0.045f, 0.12f * side)
            inkLine(f, f.accent, ricEnd, lugEnd, max(3.2f, 0.024f * f.ppu))
        }
    }

    private fun DrawScope.drawClaymore(f: WeaponFrame) {
        drawLeatherGrip(f, f.pommel, f.bladeStart, 0.040f)
        drawPommel(f, 0, max(6f, f.thick * 0.96f))
        drawTwoToneBlade(f, baseHalfW = f.thick * 0.72f, fullerFrac = 0.62f, etchTicks = true)
        // Iconic down-angled V-shaped Highland guard with quatrefoil terminals
        for (side in sideSigns) {
            val qTip = f.rel(f.bladeStart, 0.11f, 0.165f * side)
            inkLine(f, f.accent, f.bladeStart, qTip, max(4f, 0.030f * f.ppu))
            for (k in 0 until 4) {
                val ang = k * (PI / 2.0).toFloat()
                val petal = Offset(qTip.x + cos(ang) * 0.022f * f.ppu, qTip.y + sin(ang) * 0.022f * f.ppu)
                drawCircle(inkColor, 0.017f * f.ppu + f.inkW * 0.5f, petal)
                drawCircle(f.steelDark, 0.016f * f.ppu, petal)
            }
        }
    }

    private fun DrawScope.drawExecutionerSword(f: WeaponFrame) {
        drawLeatherGrip(f, f.pommel, f.bladeStart, 0.044f)
        drawPommel(f, 1, max(6.2f, f.thick * 0.80f))
        // Broad parallel flat-tipped beheading blade
        drawTwoToneBlade(f, baseHalfW = f.thick * 0.76f, tipHalfW = f.thick * 0.58f, fullerFrac = 0.74f, etchTicks = true)
        // Justice wheel emblem near tip
        val emblem = f.pt(0.84f)
        drawCircle(f.accent, f.thick * 0.24f, emblem, style = cachedStroke(max(1.6f, f.ppu * 0.010f)))
        val g = 0.145f * f.ppu
        inkLine(
            f, f.accent,
            Offset(f.bladeStart.x + f.nx * g, f.bladeStart.y + f.ny * g),
            Offset(f.bladeStart.x - f.nx * g, f.bladeStart.y - f.ny * g),
            max(4.5f, 0.036f * f.ppu),
        )
    }

    private fun DrawScope.drawCurvedMesser(f: WeaponFrame, curve: Float, isGross: Boolean) {
        // Riveted wood slab handle scales
        drawLeatherGrip(f, f.pommel, f.bladeStart, 0.038f, darkWood = true)
        for (i in 0..2) {
            val rp = f.pt(0.05f + i * 0.06f)
            drawCircle(f.accent, max(1.5f, 0.010f * f.ppu), rp)
        }
        drawPommel(f, 3, max(4.8f, f.thick * 0.65f))
        // Curved single-edged blade
        val mid = Offset((f.bladeStart.x + f.tip.x) * 0.5f, (f.bladeStart.y + f.tip.y) * 0.5f)
        tmpPath.reset()
        tmpPath.moveTo(f.bladeStart.x - f.nx * f.thick * 0.45f, f.bladeStart.y - f.ny * f.thick * 0.45f)
        tmpPath.quadraticTo(mid.x + f.nx * f.ppu * curve, mid.y + f.ny * f.ppu * curve, f.tip.x, f.tip.y)
        tmpPath.quadraticTo(mid.x - f.nx * f.thick * 0.96f, mid.y - f.ny * f.thick * 0.96f, f.bladeStart.x + f.nx * f.thick * 0.58f, f.bladeStart.y + f.ny * f.thick * 0.58f)
        tmpPath.close()
        inkPath(f, tmpPath, f.steel)
        drawLine(f.steelEdge, f.bladeStart, f.tip, strokeWidth = max(1.5f, f.thick * 0.22f))
        // Guard + German side nagel nail
        val g = (if (isGross) 0.115f else 0.13f) * f.ppu
        inkLine(
            f, f.accent,
            Offset(f.bladeStart.x + f.nx * g, f.bladeStart.y + f.ny * g),
            Offset(f.bladeStart.x - f.nx * g, f.bladeStart.y - f.ny * g),
            max(4f, 0.032f * f.ppu),
        )
        drawCircle(inkColor, 0.028f * f.ppu + f.inkW * 0.5f, f.rel(f.bladeStart, 0.01f, -0.048f))
        drawCircle(f.accent, 0.025f * f.ppu, f.rel(f.bladeStart, 0.01f, -0.048f))
    }

    private fun DrawScope.drawFalchion(f: WeaponFrame) {
        drawLeatherGrip(f, f.pommel, f.bladeStart, 0.036f)
        drawPommel(f, 0, max(5f, f.thick * 0.65f))
        val swell = f.pt(0.76f)
        tmpPath.reset()
        tmpPath.moveTo(f.bladeStart.x - f.nx * f.thick * 0.34f, f.bladeStart.y - f.ny * f.thick * 0.34f)
        tmpPath.lineTo(swell.x - f.nx * f.thick * 0.42f, swell.y - f.ny * f.thick * 0.42f)
        tmpPath.lineTo(f.tip.x, f.tip.y)
        tmpPath.quadraticTo(swell.x + f.nx * f.thick * 1.18f, swell.y + f.ny * f.thick * 1.18f, f.bladeStart.x + f.nx * f.thick * 0.42f, f.bladeStart.y + f.ny * f.thick * 0.42f)
        tmpPath.close()
        inkPath(f, tmpPath, f.steel)
        drawLine(f.steelEdge, f.rel(f.bladeStart, 0.05f, 0.022f), f.rel(swell, 0.02f, 0.056f), max(1.6f, f.thick * 0.16f))
        val g = 0.11f * f.ppu
        inkLine(
            f, f.accent,
            Offset(f.bladeStart.x + f.nx * g, f.bladeStart.y + f.ny * g),
            Offset(f.bladeStart.x - f.nx * g, f.bladeStart.y - f.ny * g),
            max(4f, 0.030f * f.ppu),
        )
    }

    private fun DrawScope.drawDusack(f: WeaponFrame) {
        // Curved integral hand-guard loop
        tmpPath.reset()
        tmpPath.moveTo(f.pommel.x, f.pommel.y)
        val loopCtrl = f.rel(f.pommel, 0.10f, -0.10f)
        tmpPath.quadraticTo(loopCtrl.x, loopCtrl.y, f.bladeStart.x, f.bladeStart.y)
        drawPath(tmpPath, inkColor, style = cachedStroke(0.042f * f.ppu))
        drawPath(tmpPath, f.steelDark, style = cachedStroke(0.026f * f.ppu))
        drawLeatherGrip(f, f.pommel, f.bladeStart, 0.034f)
        val mid = Offset((f.bladeStart.x + f.tip.x) * 0.5f, (f.bladeStart.y + f.tip.y) * 0.5f)
        tmpPath2.reset()
        tmpPath2.moveTo(f.bladeStart.x - f.nx * f.thick * 0.36f, f.bladeStart.y - f.ny * f.thick * 0.36f)
        tmpPath2.quadraticTo(mid.x + f.nx * 0.10f * f.ppu, mid.y + f.ny * 0.10f * f.ppu, f.tip.x, f.tip.y)
        tmpPath2.quadraticTo(mid.x - f.nx * f.thick * 0.85f, mid.y - f.ny * f.thick * 0.85f, f.bladeStart.x + f.nx * f.thick * 0.54f, f.bladeStart.y + f.ny * f.thick * 0.54f)
        tmpPath2.close()
        inkPath(f, tmpPath2, f.steel)
    }

    private fun DrawScope.drawCinquedea(f: WeaponFrame) {
        drawLeatherGrip(f, f.pommel, f.bladeStart, 0.038f, darkWood = true)
        drawPommel(f, 3, max(4.6f, f.thick * 0.55f))
        // Extra wide triangular blade with twin parallel fullers
        drawTwoToneBlade(f, baseHalfW = f.thick * 0.92f, fullerFrac = 0.0f, etchTicks = true)
        for (side in sideSigns) {
            val fa = f.rel(f.bladeStart, 0.04f, 0.024f * side)
            val fb = f.rel(f.pt(0.72f), 0f, 0.008f * side)
            drawLine(inkColor.copy(alpha = 0.45f), fa, fb, strokeWidth = max(1.6f, f.thick * 0.18f), cap = StrokeCap.Round)
        }
        // Arched Italian renaissance guard
        for (side in sideSigns) {
            inkLine(f, f.accent, f.bladeStart, f.rel(f.bladeStart, 0.06f, 0.10f * side), max(3.6f, 0.028f * f.ppu))
        }
    }

    private fun DrawScope.drawKatzbalger(f: WeaponFrame) {
        drawLeatherGrip(f, f.pommel, f.bladeStart, 0.040f, darkWood = true)
        drawPommel(f, 3, max(5.2f, f.thick * 0.72f))
        drawTwoToneBlade(f, baseHalfW = f.thick * 0.72f, fullerFrac = 0.65f, etchTicks = true)
        // Iconic figure-8 S-guard
        val katzInkStroke = cachedStroke(max(4.2f, 0.028f * f.ppu))
        val katzGoldStroke = cachedStroke(max(2.2f, 0.016f * f.ppu))
        for (side in sideSigns) {
            val rc = Offset(f.bladeStart.x + f.nx * 0.068f * f.ppu * side, f.bladeStart.y + f.ny * 0.068f * f.ppu * side)
            drawCircle(inkColor, 0.048f * f.ppu, rc, style = katzInkStroke)
            drawCircle(f.accent, 0.048f * f.ppu, rc, style = katzGoldStroke)
        }
    }

    private fun DrawScope.drawSideSword(f: WeaponFrame) {
        drawLeatherGrip(f, f.pommel, f.bladeStart, 0.030f)
        drawPommel(f, 1, max(4.4f, f.thick * 0.98f))
        drawTwoToneBlade(f, baseHalfW = f.thick * 0.64f, fullerFrac = 0.44f, etchTicks = false)
        // Ornate swept hilt knuckle-bow + dual side rings
        val g = 0.125f * f.ppu
        inkLine(f, f.steel, Offset(f.bladeStart.x + f.nx * g, f.bladeStart.y + f.ny * g), Offset(f.bladeStart.x - f.nx * g, f.bladeStart.y - f.ny * g), max(3f, 0.024f * f.ppu))
        tmpPath.reset()
        tmpPath.moveTo(f.pommel.x - f.nx * 0.02f * f.ppu, f.pommel.y - f.ny * 0.02f * f.ppu)
        val bowCtrl = f.rel(f.pommel, 0.10f, -0.105f)
        val bowEnd = f.rel(f.bladeStart, 0f, -0.09f)
        tmpPath.quadraticTo(bowCtrl.x, bowCtrl.y, bowEnd.x, bowEnd.y)
        drawPath(tmpPath, inkColor, style = cachedStroke(max(4.5f, 0.028f * f.ppu)))
        drawPath(tmpPath, f.steel, style = cachedStroke(max(2.4f, 0.016f * f.ppu)))
        drawCircle(f.accent, 0.048f * f.ppu, f.rel(f.bladeStart, 0.055f, 0.02f), style = cachedStroke(max(2.0f, 0.012f * f.ppu)))
    }

    private fun DrawScope.drawSchiavona(f: WeaponFrame) {
        drawLeatherGrip(f, f.pommel, f.bladeStart, 0.032f)
        drawPommel(f, 2, max(5.2f, f.thick * 0.88f))
        drawTwoToneBlade(f, baseHalfW = f.thick * 0.68f, fullerFrac = 0.60f, etchTicks = true)
        // Venetian lattice basket hilt
        val basketCenter = Offset((f.pommel.x + f.bladeStart.x) * 0.5f, (f.pommel.y + f.bladeStart.y) * 0.5f)
        val br = 0.072f * f.ppu
        drawCircle(inkColor, br + f.inkW * 0.6f, basketCenter, style = cachedStroke(max(4f, 0.024f * f.ppu)))
        drawCircle(f.accent, br, basketCenter, style = cachedStroke(max(2f, 0.014f * f.ppu)))
        for (i in -1..1) {
            val lat = i * 0.036f
            drawLine(f.steel, f.rel(f.pommel, 0.02f, lat), f.rel(f.bladeStart, -0.01f, lat * 1.4f), max(1.8f, 0.012f * f.ppu))
        }
    }

    // =========================================================================
    // DAGGERS
    // =========================================================================

    private fun DrawScope.drawRondelDagger(f: WeaponFrame) {
        drawLeatherGrip(f, f.pommel, f.bladeStart, 0.028f)
        drawTwoToneBlade(f, baseHalfW = f.thick * 0.72f, fullerFrac = 0.0f)
        val discSpan = 0.056f * f.ppu
        val discW = max(4.5f, 0.030f * f.ppu)
        inkLine(f, f.accent, Offset(f.pommel.x + f.nx * discSpan, f.pommel.y + f.ny * discSpan), Offset(f.pommel.x - f.nx * discSpan, f.pommel.y - f.ny * discSpan), discW)
        inkLine(f, f.accent, Offset(f.bladeStart.x + f.nx * discSpan, f.bladeStart.y + f.ny * discSpan), Offset(f.bladeStart.x - f.nx * discSpan, f.bladeStart.y - f.ny * discSpan), discW)
    }

    private fun DrawScope.drawBollockDagger(f: WeaponFrame) {
        drawLeatherGrip(f, f.pommel, f.bladeStart, 0.030f, darkWood = true)
        drawPommel(f, 0, max(3.6f, f.thick * 0.72f))
        drawTwoToneBlade(f, baseHalfW = f.thick * 0.72f, fullerFrac = 0.42f)
        for (side in sideSigns) {
            val lobe = Offset(f.bladeStart.x + f.nx * 0.034f * f.ppu * side, f.bladeStart.y + f.ny * 0.034f * f.ppu * side)
            drawCircle(inkColor, 0.028f * f.ppu + f.inkW * 0.6f, lobe)
            drawCircle(f.wood, 0.026f * f.ppu, lobe)
        }
    }

    private fun DrawScope.drawBaselard(f: WeaponFrame) {
        drawLeatherGrip(f, f.pommel, f.bladeStart, 0.032f, darkWood = true)
        for (i in 0..2) {
            drawCircle(f.accent, max(1.4f, 0.009f * f.ppu), f.pt(0.05f + i * 0.07f))
        }
        drawTwoToneBlade(f, baseHalfW = f.thick * 0.74f, fullerFrac = 0.55f)
        // H-shaped guard and pommel bars
        val barW = max(4f, 0.028f * f.ppu)
        inkLine(f, f.steelDark, Offset(f.pommel.x + f.nx * 0.064f * f.ppu, f.pommel.y + f.ny * 0.064f * f.ppu), Offset(f.pommel.x - f.nx * 0.064f * f.ppu, f.pommel.y - f.ny * 0.064f * f.ppu), barW)
        inkLine(f, f.steelDark, Offset(f.bladeStart.x + f.nx * 0.078f * f.ppu, f.bladeStart.y + f.ny * 0.078f * f.ppu), Offset(f.bladeStart.x - f.nx * 0.078f * f.ppu, f.bladeStart.y - f.ny * 0.078f * f.ppu), barW)
    }

    private fun DrawScope.drawMainGauche(f: WeaponFrame) {
        drawLeatherGrip(f, f.pommel, f.bladeStart, 0.026f)
        drawPommel(f, 1, max(3.6f, f.thick * 0.90f))
        drawTwoToneBlade(f, baseHalfW = f.thick * 0.68f, fullerFrac = 0.36f)
        // Deep sail guard + long quillons
        tmpPath.reset()
        tmpPath.moveTo(f.pommel.x - f.nx * 0.04f * f.ppu, f.pommel.y - f.ny * 0.04f * f.ppu)
        val sailCtrl = f.rel(f.bladeStart, -0.05f, -0.10f)
        tmpPath.quadraticTo(sailCtrl.x, sailCtrl.y, f.bladeStart.x - f.nx * 0.08f * f.ppu, f.bladeStart.y - f.ny * 0.08f * f.ppu)
        tmpPath.lineTo(f.bladeStart.x + f.nx * 0.02f * f.ppu, f.bladeStart.y + f.ny * 0.02f * f.ppu)
        tmpPath.close()
        inkPath(f, tmpPath, f.steelDark)
        inkLine(f, f.steel, Offset(f.bladeStart.x + f.nx * 0.11f * f.ppu, f.bladeStart.y + f.ny * 0.11f * f.ppu), Offset(f.bladeStart.x - f.nx * 0.11f * f.ppu, f.bladeStart.y - f.ny * 0.11f * f.ppu), max(3f, 0.020f * f.ppu))
    }

    private fun DrawScope.drawMisericorde(f: WeaponFrame) {
        drawLeatherGrip(f, f.pommel, f.bladeStart, 0.024f)
        drawTwoToneBlade(f, baseHalfW = f.thick * 0.72f, fullerFrac = 0.0f)
        drawLine(Color.White.copy(alpha = 0.85f), f.bladeStart, f.tip, strokeWidth = max(1.2f, f.thick * 0.25f))
        val span = 0.045f * f.ppu
        val w = max(3.6f, 0.022f * f.ppu)
        inkLine(f, f.accent, Offset(f.pommel.x + f.nx * span, f.pommel.y + f.ny * span), Offset(f.pommel.x - f.nx * span, f.pommel.y - f.ny * span), w)
        inkLine(f, f.accent, Offset(f.bladeStart.x + f.nx * span, f.bladeStart.y + f.ny * span), Offset(f.bladeStart.x - f.nx * span, f.bladeStart.y - f.ny * span), w)
    }

    // =========================================================================
    // MACES, FLAILS, HAMMERS & MAULS
    // =========================================================================

    private fun DrawScope.drawFlangedMace(f: WeaponFrame, allSteel: Boolean, flanges: Int) {
        drawWoodShaft(
            f, f.pommel, f.bladeStart, 0.042f,
            langetFracStart = 0.56f, langetFracEnd = 0.68f, buttSpike = false, leatherWrapFrac = 0.18f, steelShaft = allSteel,
        )
        inkLine(f, f.steelDark, f.bladeStart, f.tip, 0.056f * f.ppu)
        val mc = f.pt(0.84f)
        val r = f.thick * 0.88f
        // Central iron finial spike
        tmpPath.reset()
        tmpPath.moveTo(mc.x + f.nx * r * 0.36f, mc.y + f.ny * r * 0.36f)
        tmpPath.lineTo(f.tip.x, f.tip.y)
        tmpPath.lineTo(mc.x - f.nx * r * 0.36f, mc.y - f.ny * r * 0.36f)
        tmpPath.close()
        inkPath(f, tmpPath, f.steel)
        drawCircle(inkColor, r + f.inkW * 0.85f, mc)
        drawCircle(f.steelDark, r, mc)
        for (a in 0 until flanges) {
            val ang = a * (PI * 2.0 / flanges).toFloat()
            val finEnd = Offset(mc.x + cos(ang) * r * 1.24f, mc.y + sin(ang) * r * 1.24f)
            inkLine(f, f.steelEdge, mc, finEnd, max(3f, 0.024f * f.ppu))
        }
        drawCircle(f.accent, r * 0.32f, mc)
    }

    private fun DrawScope.drawMorningstar(f: WeaponFrame) {
        drawWoodShaft(f, f.pommel, f.pt(0.76f), 0.046f, langetFracStart = 0.58f, langetFracEnd = 0.72f, buttSpike = false, leatherWrapFrac = 0.18f)
        val mc = f.pt(0.84f)
        val r = f.thick * 0.90f
        // Top thrust nail spike
        tmpPath.reset()
        tmpPath.moveTo(mc.x + f.nx * 0.026f * f.ppu, mc.y + f.ny * 0.026f * f.ppu)
        tmpPath.lineTo(f.tip.x + f.ux * 0.04f * f.ppu, f.tip.y + f.uy * 0.04f * f.ppu)
        tmpPath.lineTo(mc.x - f.nx * 0.026f * f.ppu, mc.y - f.ny * 0.026f * f.ppu)
        tmpPath.close()
        inkPath(f, tmpPath, f.steel)
        // Iron-banded spiked hardwood head
        for (a in 0 until 8) {
            val ang = a * (PI * 2.0 / 8.0).toFloat()
            val sEnd = Offset(mc.x + cos(ang) * r * 1.38f, mc.y + sin(ang) * r * 1.38f)
            val sL = Offset(mc.x + cos(ang + 0.25f) * r * 0.78f, mc.y + sin(ang + 0.25f) * r * 0.78f)
            val sR = Offset(mc.x + cos(ang - 0.25f) * r * 0.78f, mc.y + sin(ang - 0.25f) * r * 0.78f)
            tmpPath.reset(); tmpPath.moveTo(sL.x, sL.y); tmpPath.lineTo(sEnd.x, sEnd.y); tmpPath.lineTo(sR.x, sR.y); tmpPath.close()
            inkPath(f, tmpPath, f.steelEdge)
        }
        drawCircle(inkColor, r + f.inkW * 0.85f, mc)
        drawCircle(f.wood, r, mc)
        drawCircle(f.steelDark, r * 0.88f, mc, style = cachedStroke(max(2.2f, 0.018f * f.ppu)))
        drawCircle(f.steel, r * 0.32f, mc)
    }

    private fun DrawScope.drawWarFlail(f: WeaponFrame) {
        val shaftEnd = f.pt(0.58f)
        drawWoodShaft(f, f.pommel, shaftEnd, 0.044f, langetFracStart = 0.45f, langetFracEnd = 0.58f, buttSpike = false, leatherWrapFrac = 0.16f)
        // Iron link chain segments drooping slightly toward the heavy spiked ball
        val chainLinks = 5
        val ball = f.pt(0.92f, -0.055f)
        var prev = shaftEnd
        for (i in 1..chainLinks) {
            val t = i.toFloat() / chainLinks
            val sag = sin(t * PI).toFloat() * -0.032f * f.ppu
            val cur = Offset(shaftEnd.x + (ball.x - shaftEnd.x) * t + f.nx * sag, shaftEnd.y + (ball.y - shaftEnd.y) * t + f.ny * sag)
            inkLine(f, f.steel, prev, cur, max(3f, 0.018f * f.ppu))
            drawCircle(f.accentDark, max(2f, 0.012f * f.ppu), cur, style = stroke16)
            prev = cur
        }
        val r = f.thick * 0.72f
        for (a in 0 until 7) {
            val ang = a * (PI * 2.0 / 7.0).toFloat()
            val sEnd = Offset(ball.x + cos(ang) * r * 1.48f, ball.y + sin(ang) * r * 1.48f)
            inkLine(f, f.steelEdge, ball, sEnd, max(2.4f, 0.018f * f.ppu))
        }
        drawCircle(inkColor, r + f.inkW * 0.85f, ball)
        drawCircle(f.steelDark, r, ball)
        drawCircle(f.steelEdge.copy(alpha = 0.5f), r * 0.35f, Offset(ball.x + f.nx * r * 0.25f, ball.y + f.ny * r * 0.25f))
    }

    private fun DrawScope.drawTwoHandFlail(f: WeaponFrame) {
        val hinge = f.pt(0.68f)
        drawWoodShaft(f, f.pommel, hinge, 0.044f, langetFracStart = 0.58f, langetFracEnd = 0.68f, buttSpike = true, leatherWrapFrac = 0.34f)
        // Heavy iron chain ring
        drawCircle(inkColor, 0.030f * f.ppu + f.inkW * 0.6f, hinge)
        drawCircle(f.steel, 0.028f * f.ppu, hinge, style = cachedStroke(max(3f, 0.018f * f.ppu)))
        // Hinged iron-bound swinging beater bar
        val beaterEnd = f.pt(0.98f, -0.09f)
        inkLine(f, f.wood, hinge, beaterEnd, 0.056f * f.ppu, StrokeCap.Round)
        for (k in 0..3) {
            val t = 0.22f + k * 0.24f
            val bp = Offset(hinge.x + (beaterEnd.x - hinge.x) * t, hinge.y + (beaterEnd.y - hinge.y) * t)
            inkLine(f, f.steel, Offset(bp.x - f.nx * 0.038f * f.ppu, bp.y - f.ny * 0.038f * f.ppu), Offset(bp.x + f.nx * 0.038f * f.ppu, bp.y + f.ny * 0.038f * f.ppu), max(2.2f, 0.016f * f.ppu))
            drawCircle(f.steelEdge, max(2f, 0.012f * f.ppu), Offset(bp.x + f.nx * 0.046f * f.ppu, bp.y + f.ny * 0.046f * f.ppu))
        }
    }

    private fun DrawScope.drawWarHammer(f: WeaponFrame, longPole: Boolean, fourProng: Boolean) {
        val headFrac = if (longPole) 0.80f else 0.84f
        drawWoodShaft(
            f, f.pommel, f.pt(headFrac + 0.02f),
            widthPpu = if (longPole) 0.042f else 0.044f,
            langetFracStart = headFrac - 0.16f,
            langetFracEnd = headFrac,
            buttSpike = longPole,
            leatherWrapFrac = if (longPole) 0.36f else 0.18f,
        )
        val hc = f.pt(headFrac)
        // Top thrust spike
        tmpPath.reset()
        tmpPath.moveTo(hc.x + f.nx * 0.032f * f.ppu, hc.y + f.ny * 0.032f * f.ppu)
        tmpPath.lineTo(f.tip.x, f.tip.y)
        tmpPath.lineTo(hc.x - f.nx * 0.032f * f.ppu, hc.y - f.ny * 0.032f * f.ppu)
        tmpPath.close()
        inkPath(f, tmpPath, f.steelEdge)
        // Rear curved armor-punching crow's beak
        val bkA = f.rel(hc, 0.03f, -0.02f)
        val bkB = f.rel(hc, 0.01f, -0.16f)
        val bkC = f.rel(hc, -0.045f, -0.24f)
        val bkD = f.rel(hc, -0.035f, -0.12f)
        val bkE = f.rel(hc, -0.032f, -0.02f)
        tmpPath.reset()
        tmpPath.moveTo(bkA.x, bkA.y)
        tmpPath.quadraticTo(bkB.x, bkB.y, bkC.x, bkC.y)
        tmpPath.quadraticTo(bkD.x, bkD.y, bkE.x, bkE.y)
        tmpPath.close()
        inkPath(f, tmpPath, f.steel)
        // Hammer face
        val hFaceEnd = f.rel(hc, 0f, 0.155f)
        inkLine(f, f.steelDark, hc, hFaceEnd, 0.076f * f.ppu, StrokeCap.Square)
        if (fourProng) {
            for (o in hammerProngOffsets) {
                val pStart = f.rel(hFaceEnd, o, 0f)
                val pEnd = f.rel(hFaceEnd, o * 1.15f, 0.048f)
                inkLine(f, f.steelEdge, pStart, pEnd, max(2.2f, 0.016f * f.ppu))
            }
            drawTassel(f, f.pt(headFrac - 0.10f), Color(0xFFA0221C))
        }
        drawCircle(f.accent, max(2.2f, 0.018f * f.ppu), hc)
    }

    private fun DrawScope.drawWarMaul(f: WeaponFrame) {
        val hc = f.pt(0.84f)
        drawWoodShaft(f, f.pommel, f.pt(0.92f), 0.052f, langetFracStart = 0.66f, langetFracEnd = 0.80f, buttSpike = false, leatherWrapFrac = 0.34f)
        val topL = f.rel(hc, 0.095f, -0.19f)
        val topR = f.rel(hc, 0.095f, 0.19f)
        val botR = f.rel(hc, -0.095f, 0.19f)
        val botL = f.rel(hc, -0.095f, -0.19f)
        tmpPath.reset()
        tmpPath.moveTo(topL.x, topL.y); tmpPath.lineTo(topR.x, topR.y); tmpPath.lineTo(botR.x, botR.y); tmpPath.lineTo(botL.x, botL.y); tmpPath.close()
        inkPath(f, tmpPath, f.wood)
        // Heavy riveted iron bands clamping both striking faces
        for (side in sideSigns) {
            inkLine(f, f.steelDark, f.rel(hc, 0.098f, 0.16f * side), f.rel(hc, -0.098f, 0.16f * side), 0.050f * f.ppu, StrokeCap.Square)
            for (r in maulRivetOffsets) {
                drawCircle(f.steelEdge, max(1.6f, 0.011f * f.ppu), f.rel(hc, r, 0.16f * side))
            }
        }
    }

    // =========================================================================
    // AXES
    // =========================================================================

    private fun DrawScope.drawBeardedAxe(
        f: WeaponFrame,
        scale: Float,
        longShaft: Boolean,
        hasRearFluke: Boolean,
        steelShaft: Boolean = false,
    ) {
        val hc = f.pt(0.80f)
        drawWoodShaft(
            f, f.pommel, f.pt(0.92f),
            widthPpu = 0.044f,
            langetFracStart = 0.62f,
            langetFracEnd = 0.78f,
            buttSpike = longShaft,
            leatherWrapFrac = 0.22f,
            steelShaft = steelShaft,
        )
        if (hasRearFluke) {
            val fA = f.rel(hc, 0.025f, -0.02f)
            val fB = f.rel(hc, -0.01f, -0.18f)
            val fC = f.rel(hc, -0.035f, -0.02f)
            tmpPath.reset()
            tmpPath.moveTo(fA.x, fA.y); tmpPath.lineTo(fB.x, fB.y); tmpPath.lineTo(fC.x, fC.y); tmpPath.close()
            inkPath(f, tmpPath, f.steel)
        }
        val bA = f.rel(hc, -0.05f * scale, 0f)
        val bB = f.rel(hc, 0.12f * scale, 0.24f * scale)
        val bC = f.rel(hc, -0.04f * scale, 0.30f * scale)
        val bD = f.rel(hc, -0.22f * scale, 0.16f * scale)
        val bE = f.rel(hc, -0.10f * scale, 0f)
        tmpPath.reset()
        tmpPath.moveTo(bA.x, bA.y)
        tmpPath.lineTo(bB.x, bB.y)
        tmpPath.quadraticTo(bC.x, bC.y, bD.x, bD.y)
        tmpPath.lineTo(bE.x, bE.y)
        tmpPath.close()
        inkPath(f, tmpPath, f.steel)
        drawLine(f.steelEdge, f.rel(hc, 0.10f * scale, 0.225f * scale), f.rel(hc, -0.18f * scale, 0.165f * scale), max(2.2f, 0.018f * f.ppu))
        drawCircle(f.accent, max(2.2f, 0.016f * f.ppu), hc)
    }

    private fun DrawScope.drawDaneAxe(f: WeaponFrame) {
        val hc = f.pt(0.84f)
        drawWoodShaft(f, f.pommel, f.pt(0.94f), 0.044f, langetFracStart = 0.66f, langetFracEnd = 0.80f, buttSpike = true, leatherWrapFrac = 0.36f)
        val d0 = f.rel(hc, 0.04f, 0f)
        val d1 = f.rel(hc, 0.12f, 0.18f)
        val d2 = f.rel(hc, 0.22f, 0.27f)
        val d3 = f.rel(hc, -0.02f, 0.33f)
        val d4 = f.rel(hc, -0.24f, 0.22f)
        val d5 = f.rel(hc, -0.10f, 0.12f)
        val d6 = f.rel(hc, -0.06f, 0f)
        tmpPath.reset()
        tmpPath.moveTo(d0.x, d0.y)
        tmpPath.quadraticTo(d1.x, d1.y, d2.x, d2.y)
        tmpPath.quadraticTo(d3.x, d3.y, d4.x, d4.y)
        tmpPath.quadraticTo(d5.x, d5.y, d6.x, d6.y)
        tmpPath.close()
        inkPath(f, tmpPath, f.steel)
        drawLine(f.steelEdge, f.rel(hc, 0.19f, 0.255f), f.rel(hc, -0.21f, 0.21f), max(2.4f, 0.018f * f.ppu))
        drawCircle(f.accent, 0.018f * f.ppu, f.rel(hc, 0.02f, 0.08f))
    }

    private fun DrawScope.drawLochaberAxe(f: WeaponFrame) {
        drawWoodShaft(f, f.pommel, f.pt(0.92f), 0.044f, langetFracStart = 0.62f, langetFracEnd = 0.78f, buttSpike = true, leatherWrapFrac = 0.34f)
        val a = f.pt(0.68f)
        val b = f.tip
        // Rear curved climbing hook
        val hk = f.pt(0.76f)
        val h1 = f.rel(hk, -0.02f, -0.14f)
        val h2 = f.rel(hk, -0.14f, -0.18f)
        val h3 = f.rel(hk, -0.06f, -0.08f)
        val h4 = f.rel(hk, -0.05f, 0f)
        tmpPath.reset()
        tmpPath.moveTo(hk.x, hk.y)
        tmpPath.quadraticTo(h1.x, h1.y, h2.x, h2.y)
        tmpPath.quadraticTo(h3.x, h3.y, h4.x, h4.y)
        tmpPath.close()
        inkPath(f, tmpPath, f.steelDark)
        val b1 = f.rel(a, 0.10f, 0.17f)
        val b2 = f.rel(f.pt(0.84f), 0.02f, 0.22f)
        val b3 = f.pt(0.90f)
        tmpPath.reset()
        tmpPath.moveTo(a.x, a.y)
        tmpPath.lineTo(b1.x, b1.y)
        tmpPath.quadraticTo(b2.x, b2.y, b.x, b.y)
        tmpPath.lineTo(b3.x, b3.y)
        tmpPath.close()
        inkPath(f, tmpPath, f.steel)
        drawLine(f.steelEdge, f.rel(a, 0.10f, 0.16f), b, max(2f, 0.016f * f.ppu))
    }

    private fun DrawScope.drawBardiche(f: WeaponFrame) {
        drawWoodShaft(f, f.pommel, f.pt(0.88f), 0.048f, langetFracStart = 0.56f, langetFracEnd = 0.72f, buttSpike = true, leatherWrapFrac = 0.30f)
        val pBot = f.pt(0.58f)
        val pMid = f.pt(0.76f)
        val pTop = f.tip
        val m1 = f.rel(pBot, 0.12f, 0.14f)
        val m2 = f.rel(pMid, 0.02f, 0.24f)
        val m3 = f.rel(pTop, -0.10f, 0.19f)
        val m4 = f.pt(0.82f)
        val m5 = f.rel(pMid, -0.02f, 0.08f)
        tmpPath.reset()
        tmpPath.moveTo(pBot.x, pBot.y)
        tmpPath.quadraticTo(m1.x, m1.y, m2.x, m2.y)
        tmpPath.quadraticTo(m3.x, m3.y, pTop.x, pTop.y)
        tmpPath.lineTo(m4.x, m4.y)
        tmpPath.quadraticTo(m5.x, m5.y, pBot.x, pBot.y)
        tmpPath.close()
        inkPath(f, tmpPath, f.steel)
        drawLine(f.steelEdge, f.rel(pMid, 0f, 0.22f), pTop, max(2.2f, 0.018f * f.ppu))
    }

    private fun DrawScope.drawWoodsmanAxe(f: WeaponFrame) {
        drawWoodShaft(f, f.pommel, f.pt(0.92f), 0.046f, langetFracStart = 0.70f, langetFracEnd = 0.80f, buttSpike = false, leatherWrapFrac = 0.20f)
        val hc = f.pt(0.82f)
        val w0 = f.rel(hc, 0.04f, -0.06f)
        val w1 = f.rel(hc, 0.09f, 0.22f)
        val w2 = f.rel(hc, 0f, 0.25f)
        val w3 = f.rel(hc, -0.11f, 0.22f)
        val w4 = f.rel(hc, -0.05f, -0.06f)
        tmpPath.reset()
        tmpPath.moveTo(w0.x, w0.y); tmpPath.lineTo(w1.x, w1.y)
        tmpPath.quadraticTo(w2.x, w2.y, w3.x, w3.y)
        tmpPath.lineTo(w4.x, w4.y); tmpPath.close()
        inkPath(f, tmpPath, f.steelDark)
        drawLine(f.steelEdge, f.rel(hc, 0.075f, 0.21f), f.rel(hc, -0.095f, 0.21f), max(2.4f, 0.020f * f.ppu))
    }

    // =========================================================================
    // SPEARS & POLEARMS
    // =========================================================================

    private fun DrawScope.drawSpear(f: WeaponFrame, leafWidth: Float, crossLugs: Boolean, tassel: Boolean) {
        drawWoodShaft(f, f.pommel, f.bladeStart, 0.038f, langetFracStart = 0.62f, langetFracEnd = f.bladeStartFrac, buttSpike = true, leatherWrapFrac = 0.36f)
        drawTwoToneBlade(f, baseHalfW = leafWidth * f.ppu, fullerFrac = 0.55f)
        if (crossLugs) {
            inkLine(
                f, f.steelDark,
                Offset(f.bladeStart.x + f.nx * 0.12f * f.ppu, f.bladeStart.y + f.ny * 0.12f * f.ppu),
                Offset(f.bladeStart.x - f.nx * 0.12f * f.ppu, f.bladeStart.y - f.ny * 0.12f * f.ppu),
                max(3.2f, 0.024f * f.ppu),
            )
        }
        if (tassel) drawTassel(f, f.pt(f.bladeStartFrac - 0.04f))
    }

    private fun DrawScope.drawPartisan(f: WeaponFrame) {
        drawWoodShaft(f, f.pommel, f.bladeStart, 0.040f, langetFracStart = 0.60f, langetFracEnd = f.bladeStartFrac, buttSpike = true, leatherWrapFrac = 0.38f)
        // Winged ceremonial flanking blades
        for (side in sideSigns) {
            val w1 = f.rel(f.bladeStart, 0.11f, 0.125f * side)
            val w2 = f.rel(f.bladeStart, 0.16f, 0.028f * side)
            tmpPath.reset()
            tmpPath.moveTo(f.bladeStart.x, f.bladeStart.y); tmpPath.lineTo(w1.x, w1.y); tmpPath.lineTo(w2.x, w2.y); tmpPath.close()
            inkPath(f, tmpPath, f.steel)
        }
        drawTwoToneBlade(f, baseHalfW = 0.056f * f.ppu, fullerFrac = 0.62f, etchTicks = true)
        drawTassel(f, f.pt(f.bladeStartFrac - 0.03f), Color(0xFFB3241D))
    }

    private fun DrawScope.drawRanseur(f: WeaponFrame) {
        drawWoodShaft(f, f.pommel, f.bladeStart, 0.040f, langetFracStart = 0.60f, langetFracEnd = f.bladeStartFrac, buttSpike = true, leatherWrapFrac = 0.38f)
        // Twin upward-swept fork prongs flanking the central pike
        for (side in sideSigns) {
            val p1 = f.rel(f.bladeStart, 0.04f, 0.13f * side)
            val p2 = f.rel(f.bladeStart, 0.22f, 0.14f * side)
            val p3 = f.rel(f.bladeStart, 0.08f, 0.07f * side)
            val p4 = f.rel(f.bladeStart, 0.06f, 0.02f * side)
            tmpPath.reset()
            tmpPath.moveTo(f.bladeStart.x, f.bladeStart.y)
            tmpPath.quadraticTo(p1.x, p1.y, p2.x, p2.y)
            tmpPath.quadraticTo(p3.x, p3.y, p4.x, p4.y)
            tmpPath.close()
            inkPath(f, tmpPath, f.steelDark)
        }
        drawTwoToneBlade(f, baseHalfW = 0.040f * f.ppu, fullerFrac = 0.50f)
        drawTassel(f, f.pt(f.bladeStartFrac - 0.03f), f.accent)
    }

    private fun DrawScope.drawBillhook(f: WeaponFrame, refined: Boolean) {
        drawWoodShaft(f, f.pommel, f.bladeStart, 0.044f, langetFracStart = 0.56f, langetFracEnd = f.bladeStartFrac, buttSpike = true, leatherWrapFrac = 0.34f)
        val h1 = f.rel(f.bladeStart, 0.28f, 0.02f)
        val h2 = f.rel(f.tip, 0.01f, 0.18f)
        val h3 = f.rel(f.bladeStart, 0.15f, -0.07f)
        tmpPath.reset()
        tmpPath.moveTo(f.bladeStart.x - f.nx * 0.04f * f.ppu, f.bladeStart.y - f.ny * 0.04f * f.ppu)
        tmpPath.lineTo(h1.x, h1.y)
        tmpPath.quadraticTo(h2.x, h2.y, f.tip.x, f.tip.y)
        tmpPath.lineTo(h3.x, h3.y)
        tmpPath.close()
        inkPath(f, tmpPath, f.steel)
        if (refined) {
            // Twin rear armor-catching spikes of the Guisarme
            for (o in guisarmeSpikeOffsets) {
                val s0 = f.rel(f.bladeStart, o + 0.03f, -0.02f)
                val s1 = f.rel(f.bladeStart, o + 0.02f, -0.17f)
                val s2 = f.rel(f.bladeStart, o - 0.02f, -0.02f)
                tmpPath.reset()
                tmpPath.moveTo(s0.x, s0.y); tmpPath.lineTo(s1.x, s1.y); tmpPath.lineTo(s2.x, s2.y); tmpPath.close()
                inkPath(f, tmpPath, f.steelEdge)
            }
            drawTassel(f, f.pt(f.bladeStartFrac - 0.04f))
        }
    }

    private fun DrawScope.drawGlaive(f: WeaponFrame) {
        drawWoodShaft(f, f.pommel, f.bladeStart, 0.044f, langetFracStart = 0.56f, langetFracEnd = f.bladeStartFrac, buttSpike = true, leatherWrapFrac = 0.36f)
        val mid = Offset((f.bladeStart.x + f.tip.x) * 0.5f, (f.bladeStart.y + f.tip.y) * 0.5f)
        tmpPath.reset()
        tmpPath.moveTo(f.bladeStart.x - f.nx * 0.032f * f.ppu, f.bladeStart.y - f.ny * 0.032f * f.ppu)
        tmpPath.quadraticTo(mid.x - f.nx * 0.055f * f.ppu, mid.y - f.ny * 0.055f * f.ppu, f.tip.x, f.tip.y)
        tmpPath.quadraticTo(mid.x + f.nx * 0.14f * f.ppu, mid.y + f.ny * 0.14f * f.ppu, f.bladeStart.x + f.nx * 0.068f * f.ppu, f.bladeStart.y + f.ny * 0.068f * f.ppu)
        tmpPath.close()
        inkPath(f, tmpPath, f.steel)
        drawLine(f.steelEdge, f.rel(f.bladeStart, 0.05f, 0.06f), f.tip, max(2f, 0.015f * f.ppu))
        // Rear dorsal hook spike
        val l0 = f.rel(f.bladeStart, 0.12f, -0.02f)
        val l1 = f.rel(f.bladeStart, 0.10f, -0.14f)
        val l2 = f.rel(f.bladeStart, 0.06f, -0.02f)
        tmpPath.reset()
        tmpPath.moveTo(l0.x, l0.y); tmpPath.lineTo(l1.x, l1.y); tmpPath.lineTo(l2.x, l2.y); tmpPath.close()
        inkPath(f, tmpPath, f.steelDark)
        drawTassel(f, f.pt(f.bladeStartFrac - 0.02f), Color(0xFFA6201A))
    }

    private fun DrawScope.drawVoulge(f: WeaponFrame) {
        drawWoodShaft(f, f.pommel, f.pt(0.84f), 0.048f, langetFracStart = 0.56f, langetFracEnd = 0.70f, buttSpike = true, leatherWrapFrac = 0.32f)
        val c1 = f.rel(f.bladeStart, 0.06f, 0.18f)
        val c2 = f.rel(f.pt(0.90f), 0f, 0.16f)
        val c3 = f.pt(0.84f)
        tmpPath.reset()
        tmpPath.moveTo(f.bladeStart.x, f.bladeStart.y)
        tmpPath.lineTo(c1.x, c1.y); tmpPath.lineTo(c2.x, c2.y); tmpPath.lineTo(f.tip.x, f.tip.y); tmpPath.lineTo(c3.x, c3.y); tmpPath.close()
        inkPath(f, tmpPath, f.steel)
        drawLine(f.steelEdge, f.rel(f.bladeStart, 0.06f, 0.17f), f.rel(f.pt(0.90f), 0f, 0.15f), max(2.2f, 0.018f * f.ppu))
        for (rf in voulgeBandFracs) {
            val rp = f.pt(rf)
            inkLine(f, f.steelDark, Offset(rp.x - f.nx * 0.045f * f.ppu, rp.y - f.ny * 0.045f * f.ppu), Offset(rp.x + f.nx * 0.045f * f.ppu, rp.y + f.ny * 0.045f * f.ppu), max(3f, 0.022f * f.ppu))
        }
    }

    private fun DrawScope.drawHalberd(f: WeaponFrame) {
        val hc = f.pt(0.76f)
        drawWoodShaft(f, f.pommel, hc, 0.044f, langetFracStart = 0.58f, langetFracEnd = 0.74f, buttSpike = true, leatherWrapFrac = 0.36f)
        // Top pike
        tmpPath.reset()
        tmpPath.moveTo(hc.x + f.nx * 0.042f * f.ppu, hc.y + f.ny * 0.042f * f.ppu)
        tmpPath.lineTo(f.tip.x, f.tip.y)
        tmpPath.lineTo(hc.x - f.nx * 0.042f * f.ppu, hc.y - f.ny * 0.042f * f.ppu)
        tmpPath.close()
        inkPath(f, tmpPath, f.steelEdge)
        // Sweeping broad axe head
        val a0 = f.rel(hc, -0.06f, 0f)
        val a1 = f.rel(hc, 0.14f, 0.23f)
        val a2 = f.rel(hc, 0f, 0.26f)
        val a3 = f.rel(hc, -0.15f, 0.21f)
        tmpPath.reset()
        tmpPath.moveTo(a0.x, a0.y); tmpPath.lineTo(a1.x, a1.y)
        tmpPath.quadraticTo(a2.x, a2.y, a3.x, a3.y); tmpPath.close()
        inkPath(f, tmpPath, f.steel)
        drawLine(f.steelEdge, f.rel(hc, 0.12f, 0.215f), f.rel(hc, -0.13f, 0.20f), max(2.2f, 0.016f * f.ppu))
        // Rear curved beak
        val k0 = f.rel(hc, 0.04f, -0.02f)
        val k1 = f.rel(hc, -0.06f, -0.19f)
        val k2 = f.rel(hc, -0.04f, -0.02f)
        tmpPath.reset()
        tmpPath.moveTo(k0.x, k0.y); tmpPath.lineTo(k1.x, k1.y); tmpPath.lineTo(k2.x, k2.y); tmpPath.close()
        inkPath(f, tmpPath, f.steelDark)
        drawTassel(f, f.pt(0.68f))
    }

    private fun DrawScope.drawPoleaxe(f: WeaponFrame) {
        val hc = f.pt(0.80f)
        drawWoodShaft(f, f.pommel, hc, 0.046f, langetFracStart = 0.60f, langetFracEnd = 0.78f, buttSpike = true, leatherWrapFrac = 0.36f)
        // Top diamond spike
        tmpPath.reset()
        tmpPath.moveTo(hc.x + f.nx * 0.036f * f.ppu, hc.y + f.ny * 0.036f * f.ppu)
        tmpPath.lineTo(f.tip.x, f.tip.y)
        tmpPath.lineTo(hc.x - f.nx * 0.036f * f.ppu, hc.y - f.ny * 0.036f * f.ppu)
        tmpPath.close()
        inkPath(f, tmpPath, f.steelEdge)
        // Front crescent axe blade
        val p0 = f.rel(hc, -0.08f, 0f)
        val p1 = f.rel(hc, 0.11f, 0.20f)
        val p2 = f.rel(hc, 0f, 0.24f)
        val p3 = f.rel(hc, -0.11f, 0.16f)
        tmpPath.reset()
        tmpPath.moveTo(p0.x, p0.y); tmpPath.lineTo(p1.x, p1.y)
        tmpPath.quadraticTo(p2.x, p2.y, p3.x, p3.y); tmpPath.close()
        inkPath(f, tmpPath, f.steel)
        // Rear spiked hammer block
        inkLine(f, f.steelDark, hc, f.rel(hc, 0f, -0.145f), 0.072f * f.ppu, StrokeCap.Square)
        for (k in poleaxeSpikeOffsets) {
            drawCircle(f.steelEdge, max(1.6f, 0.012f * f.ppu), f.rel(hc, k, -0.165f))
        }
        drawCircle(f.accent, max(2.6f, 0.020f * f.ppu), hc)
        drawTassel(f, f.pt(0.71f), f.accent)
    }

    private fun DrawScope.drawGoedendag(f: WeaponFrame) {
        val collar = f.pt(0.76f)
        // Tapering heavy Flemish oak club body
        val c0 = f.rel(f.pommel, 0f, 0.026f)
        val c1 = f.rel(collar, 0f, 0.056f)
        val c2 = f.rel(collar, 0f, -0.056f)
        val c3 = f.rel(f.pommel, 0f, -0.026f)
        tmpPath.reset()
        tmpPath.moveTo(c0.x, c0.y); tmpPath.lineTo(c1.x, c1.y); tmpPath.lineTo(c2.x, c2.y); tmpPath.lineTo(c3.x, c3.y); tmpPath.close()
        inkPath(f, tmpPath, f.wood)
        // Heavy riveted iron collar ferrule
        inkLine(f, f.steelDark, f.rel(collar, 0f, -0.062f), f.rel(collar, 0f, 0.062f), 0.052f * f.ppu, StrokeCap.Square)
        for (s in goedendagStudOffsets) {
            drawCircle(f.accent, max(1.6f, 0.012f * f.ppu), f.rel(collar, 0f, s))
        }
        // Thick armor-piercing steel spike emerging from the collar
        val s0 = f.rel(collar, 0.02f, 0.030f)
        val s1 = f.rel(collar, 0.02f, -0.030f)
        tmpPath.reset()
        tmpPath.moveTo(s0.x, s0.y); tmpPath.lineTo(f.tip.x, f.tip.y); tmpPath.lineTo(s1.x, s1.y); tmpPath.close()
        inkPath(f, tmpPath, f.steelEdge)
    }

    // =========================================================================
    // DETAILED HERALDIC SHIELDS
    // =========================================================================

    fun DrawScope.drawDetailedShield(
        pos: Offset,
        weapon: WeaponType,
        tunicColorHex: Long,
        metal: Color,
        ppu: Float,
    ) {
        val r = weapon.shieldRadius * ppu
        val inkW = (0.018f * ppu).coerceIn(2.2f, 4.6f)
        when (weapon.shieldStyle) {
            ShieldStyle.HEATER -> {
                tmpPath.reset()
                tmpPath.moveTo(pos.x - r * 0.85f, pos.y - r * 0.95f)
                tmpPath.lineTo(pos.x + r * 0.85f, pos.y - r * 0.95f)
                tmpPath.lineTo(pos.x + r * 0.80f, pos.y + r * 0.05f)
                tmpPath.quadraticTo(pos.x + r * 0.60f, pos.y + r * 0.85f, pos.x, pos.y + r * 1.15f)
                tmpPath.quadraticTo(pos.x - r * 0.60f, pos.y + r * 0.85f, pos.x - r * 0.80f, pos.y + r * 0.05f)
                tmpPath.close()
                drawPath(tmpPath, Color(tunicColorHex))
                // Heraldic gold cross + central iron rivet boss
                drawLine(Color(0xFFD6AE5A), Offset(pos.x - r * 0.76f, pos.y - r * 0.22f), Offset(pos.x + r * 0.76f, pos.y - r * 0.22f), strokeWidth = r * 0.20f)
                drawLine(Color(0xFFD6AE5A), Offset(pos.x, pos.y - r * 0.90f), Offset(pos.x, pos.y + r * 0.96f), strokeWidth = r * 0.16f)
                drawPath(tmpPath, metal, style = cachedStroke(max(4f, r * 0.20f)))
                drawPath(tmpPath, inkColor, style = cachedStroke(inkW))
            }
            ShieldStyle.ROUND -> {
                drawCircle(inkColor, r + inkW, pos)
                drawCircle(Color(tunicColorHex), r, pos)
                // Vertical timber plank seams
                for (px in roundShieldPlanks) {
                    val halfY = kotlin.math.sqrt((1f - px * px).coerceAtLeast(0f)) * r * 0.96f
                    drawLine(inkColor.copy(alpha = 0.26f), Offset(pos.x + r * px, pos.y - halfY), Offset(pos.x + r * px, pos.y + halfY), strokeWidth = max(1.2f, r * 0.05f))
                }
                drawCircle(metal, r, pos, style = cachedStroke(max(4f, r * 0.18f)))
                for (i in 0 until 8) {
                    val ang = i * (PI * 2.0 / 8.0).toFloat()
                    drawCircle(Color(0xFFD6AE5A), max(1.8f, r * 0.055f), Offset(pos.x + cos(ang) * r * 0.88f, pos.y + sin(ang) * r * 0.88f))
                }
                drawCircle(inkColor, r * 0.30f + inkW * 0.5f, pos)
                drawCircle(metal, r * 0.28f, pos)
                drawCircle(Color(0xFFE5EDF5), r * 0.11f, Offset(pos.x - r * 0.06f, pos.y - r * 0.06f))
            }
            else -> {
                // Ribbed steel Buckler
                drawCircle(inkColor, r + inkW, pos)
                drawCircle(shade(metal, 0.80f), r, pos)
                drawCircle(metal, r * 0.72f, pos, style = cachedStroke(max(2f, r * 0.14f)))
                drawCircle(inkColor, r * 0.34f + inkW * 0.5f, pos)
                drawCircle(Color(0xFFD6AE5A), r * 0.30f, pos)
                drawCircle(Color(0xFFF6F9FC).copy(alpha = 0.75f), r * 0.10f, Offset(pos.x - r * 0.07f, pos.y - r * 0.07f))
            }
        }
    }
}
