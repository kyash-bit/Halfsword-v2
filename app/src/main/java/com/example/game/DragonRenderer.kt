package com.example.game

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * High-craft procedural Canvas renderer for the Crimson Dragon arena event.
 * Features articulated bat-like wings, sinuous spiked tail, layered crimson scales,
 * bronze ribbed underbelly, sweeping obsidian horns, hinged fang-lined jaw, glowing throat,
 * cast shadow, ember haze, and a volumetric sweeping fire breath stream.
 */
object DragonRenderer {
    private val ink = Color(0xFF140807)
    private val scaleDark = Color(0xFF4A0A0A)
    private val scaleMid = Color(0xFF8C1414)
    private val scaleBright = Color(0xFFC8281C)
    private val scaleHighlight = Color(0xFFE84C2B)
    private val wingMembraneDark = Color(0xFF5A0B0E)
    private val wingMembraneGlow = Color(0xFFD93F1E)
    private val bellyGold = Color(0xFFD89C4B)
    private val bellyShade = Color(0xFF8F5926)
    private val hornIvory = Color(0xFFEADAB4)
    private val hornDark = Color(0xFF2B1B18)
    private val eyeAmber = Color(0xFFFFD64A)
    private val fireCore = Color(0xFFFFFAD1)
    private val fireMid = Color(0xFFFF9A1F)
    private val fireOuter = Color(0xFFE02814)

    fun DrawScope.drawDragonBackdropGlow(
        dragon: DragonState,
        wx: (Float) -> Float,
        floorTopY: Float,
        ppu: Float,
    ) {
        if (!dragon.isActive) return
        val deathFade = if (dragon.phase == DragonPhase.DYING) {
            (1f - dragon.deathTimer / 2.6f).coerceIn(0f, 1f)
        } else 1f

        // Ominous warm crimson sky wash when the beast claims the arena
        val skyAlpha = when (dragon.phase) {
            DragonPhase.DESCENDING -> ((8.4f - dragon.y) / 5.7f).coerceIn(0f, 1f) * 0.32f
            DragonPhase.WINDUP_FIRE -> 0.38f
            DragonPhase.BREATHING_FIRE -> 0.42f
            DragonPhase.DYING -> 0.28f * deathFade
            else -> 0.28f
        }
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(
                    Color(0xFF5C0A06).copy(alpha = skyAlpha),
                    Color(0xFFB3280E).copy(alpha = skyAlpha * 0.58f),
                    Color.Transparent,
                ),
            ),
        )

        // Massive pulsing wing shadow on the mud yard
        val sx = wx(dragon.x)
        val heightFactor = (1f - (dragon.y / 10.5f)).coerceIn(0.24f, 1f)
        val wingSpread = (2.85f + cos(dragon.wingPhase) * 0.68f) * ppu * heightFactor
        drawOval(
            color = Color(0xFF0E0504).copy(alpha = 0.46f * heightFactor * deathFade),
            topLeft = Offset(sx - wingSpread, floorTopY - 0.18f * ppu),
            size = Size(wingSpread * 2f, 0.42f * ppu),
        )

        // Blazing bounce light on the mud when winding up or breathing fire
        if (dragon.phase == DragonPhase.BREATHING_FIRE || dragon.phase == DragonPhase.WINDUP_FIRE) {
            val (hx, hy) = dragon.headPos()
            val targetX = if (dragon.phase == DragonPhase.BREATHING_FIRE) {
                val dist = if (sin(dragon.fireAngle) < -0.06f) (-hy / sin(dragon.fireAngle)).coerceIn(0.8f, dragon.fireLength) else dragon.fireLength
                (hx + cos(dragon.fireAngle) * dist).coerceIn(-PhysicsEngine.ARENA_HALF_WIDTH + 0.15f, PhysicsEngine.ARENA_HALF_WIDTH - 0.15f)
            } else {
                dragon.fireTargetX.coerceIn(-PhysicsEngine.ARENA_HALF_WIDTH + 0.15f, PhysicsEngine.ARENA_HALF_WIDTH - 0.15f)
            }
            val gx = wx(targetX)
            val glowR = (if (dragon.phase == DragonPhase.BREATHING_FIRE) 3.4f else 1.85f) * ppu
            drawOval(
                brush = Brush.radialGradient(
                    colors = listOf(
                        fireMid.copy(alpha = if (dragon.phase == DragonPhase.BREATHING_FIRE) 0.58f else 0.30f),
                        fireOuter.copy(alpha = if (dragon.phase == DragonPhase.BREATHING_FIRE) 0.30f else 0.12f),
                        Color.Transparent,
                    ),
                    center = Offset(gx, floorTopY + 0.04f * ppu),
                    radius = glowR,
                ),
                topLeft = Offset(gx - glowR, floorTopY - glowR * 0.28f),
                size = Size(glowR * 2f, glowR * 0.60f),
            )
        }
    }

    fun DrawScope.drawDragon(
        dragon: DragonState,
        wx: (Float) -> Float,
        wy: (Float) -> Float,
        ppu: Float,
        frameTimeSec: Float,
        showMountTarget: Boolean = false,
    ) {
        if (!dragon.isActive) return
        val deathFrac = if (dragon.phase == DragonPhase.DYING) {
            (dragon.deathTimer / 2.6f).coerceIn(0f, 1f)
        } else 0f
        val alpha = (1f - (deathFrac - 0.55f).coerceAtLeast(0f) / 0.45f).coerceIn(0f, 1f)
        if (alpha <= 0.02f) return

        val bob = if (dragon.phase == DragonPhase.DYING) 0f else sin(dragon.wingPhase * 0.9f) * 0.06f
        val cx = wx(dragon.x + dragon.swayOffsetX)
        val cy = wy(dragon.y + dragon.swayOffsetY + bob)
        val u = ppu * DragonState.VISUAL_SCALE // colossal scale unit (~1.92x world scale)
        val flap = sin(dragon.wingPhase)
        val hitFlash = (dragon.hitFlashTimer / 0.14f).coerceIn(0f, 1f)
        val chargeGlow = when (dragon.phase) {
            DragonPhase.WINDUP_FIRE -> (0.5f + 0.5f * sin(frameTimeSec * 28f)).coerceIn(0f, 1f)
            DragonPhase.BREATHING_FIRE -> 1f
            else -> 0f
        }

        withTransform({
            translate(left = cx, top = cy)
            scale(scaleX = dragon.facing, scaleY = 1f, pivot = Offset.Zero)
            if (dragon.phase == DragonPhase.DYING) {
                rotate(degrees = deathFrac * 52f, pivot = Offset.Zero)
            } else if (kotlin.math.abs(dragon.swayTiltDeg) > 0.1f) {
                rotate(degrees = dragon.swayTiltDeg, pivot = Offset.Zero)
            }
        }) {
            // 1. Rear Wing (behind torso, darker membrane for strong depth separation)
            drawDragonWing(
                u = u,
                origin = Offset(-0.18f * u, -0.22f * u),
                flap = flap * 0.92f - 0.16f,
                scaleX = 0.88f,
                isBack = true,
                alpha = alpha,
                hitFlash = hitFlash,
            )

            // 2. Sinuous Spiked Tail (curving gracefully behind the dragon)
            drawDragonTail(u = u, tailPhase = dragon.tailPhase, alpha = alpha, hitFlash = hitFlash)

            // 3. Hind Leg (tucked armored haunch + claws)
            drawDragonLeg(
                u = u,
                hip = Offset(-0.56f * u, 0.16f * u),
                knee = Offset(-0.42f * u, 0.52f * u),
                foot = Offset(-0.66f * u, 0.72f * u),
                isFront = false,
                alpha = alpha,
                hitFlash = hitFlash,
            )

            // 4. Muscular Crimson Torso + Bronze Ribbed Belly Plates
            drawDragonTorso(u = u, alpha = alpha, hitFlash = hitFlash, chargeGlow = chargeGlow)

            // 5. Foreleg with Extended Razor Claws
            drawDragonLeg(
                u = u,
                hip = Offset(0.36f * u, 0.14f * u),
                knee = Offset(0.56f * u, 0.48f * u),
                foot = Offset(0.76f * u, 0.66f * u),
                isFront = true,
                alpha = alpha,
                hitFlash = hitFlash,
            )

            // 6. S-Curved Scaled Neck + Dorsal Ivory Spines + Glowing Fire Throat
            drawDragonNeck(u = u, bob = bob, chargeGlow = chargeGlow, alpha = alpha, hitFlash = hitFlash)

            // 7. Horned Draconic Head, Snarling Jaw, Fangs & Blazing Amber Eye
            drawDragonHead(
                u = u,
                jawOpen = dragon.jawOpen,
                chargeGlow = chargeGlow,
                alpha = alpha,
                hitFlash = hitFlash,
            )

            // 8. Foreground Wing (bold crimson silhouette sweeping above the arena)
            drawDragonWing(
                u = u,
                origin = Offset(0.02f * u, -0.26f * u),
                flap = flap,
                scaleX = 1.0f,
                isBack = false,
                alpha = alpha,
                hitFlash = hitFlash,
            )

            // 9. Pulsing weak-spot mount sigil on upper back when dragon turns away
            if (showMountTarget && dragon.isTruceActive) {
                val pulse = 0.7f + 0.3f * sin(frameTimeSec * 9f)
                val targetX = -0.14f * u
                val targetY = -0.34f * u
                val r = (0.28f + 0.06f * pulse) * u * 0.55f
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color(0xFFFFE57F).copy(alpha = 0.55f * pulse),
                            Color(0xFFFF8F00).copy(alpha = 0.25f * pulse),
                            Color.Transparent,
                        ),
                        center = Offset(targetX, targetY),
                        radius = r * 1.9f,
                    ),
                    radius = r * 1.9f,
                    center = Offset(targetX, targetY),
                )
                val diamond = Path().apply {
                    moveTo(targetX, targetY - r)
                    lineTo(targetX + r, targetY)
                    lineTo(targetX, targetY + r)
                    lineTo(targetX - r, targetY)
                    close()
                }
                drawPath(diamond, Color(0xFFFFD54F).copy(alpha = 0.92f), style = Stroke(width = 0.032f * u))
                drawCircle(Color(0xFFFFF8E1).copy(alpha = 0.95f), r * 0.28f, Offset(targetX, targetY))
                // Small downward plunge arrow hovering above back
                val arrowY = targetY - r * (1.42f + 0.18f * pulse)
                val chevron = Path().apply {
                    moveTo(targetX - r * 0.52f, arrowY - r * 0.34f)
                    lineTo(targetX, arrowY + r * 0.22f)
                    lineTo(targetX + r * 0.52f, arrowY - r * 0.34f)
                }
                drawPath(chevron, Color(0xFFFFE57F).copy(alpha = 0.95f), style = Stroke(width = 0.036f * u, cap = StrokeCap.Round, join = StrokeJoin.Round))
            }
        }
    }

    fun DrawScope.drawDragonFireBreath(
        dragon: DragonState,
        wx: (Float) -> Float,
        wy: (Float) -> Float,
        ppu: Float,
        frameTimeSec: Float,
    ) {
        if (!dragon.isActive) return
        val (hx, hy) = dragon.headPos()
        val ox = wx(hx)
        val oy = wy(hy - 0.04f)

        // Glowing throat embers during fire windup telegraph
        if (dragon.phase == DragonPhase.WINDUP_FIRE) {
            val pulse = 0.65f + 0.35f * sin(frameTimeSec * 30f)
            val r = (0.58f + pulse * 0.38f) * ppu
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(fireCore, fireMid.copy(alpha = 0.88f), fireOuter.copy(alpha = 0.45f), Color.Transparent),
                    center = Offset(ox, oy),
                    radius = r,
                ),
                radius = r,
                center = Offset(ox, oy),
            )
            return
        }

        if (dragon.phase != DragonPhase.BREATHING_FIRE) return

        val dirX = cos(dragon.fireAngle)
        val dirY = sin(dragon.fireAngle)
        val maxLen = if (dirY < -0.06f) {
            (-hy / dirY).coerceIn(1.0f, dragon.fireLength)
        } else {
            dragon.fireLength
        }
        val ex = wx((hx + dirX * maxLen).coerceIn(-PhysicsEngine.ARENA_HALF_WIDTH + 0.15f, PhysicsEngine.ARENA_HALF_WIDTH - 0.15f))
        val ey = wy((hy + dirY * maxLen).coerceAtLeast(0.04f))

        // Screen-space perpendicular vector for volumetric widening flame cone
        val dx = ex - ox
        val dy = ey - oy
        val lenPx = kotlin.math.sqrt(dx * dx + dy * dy).coerceAtLeast(1f)
        val px = -dy / lenPx
        val py = dx / lenPx

        val wobble = sin(frameTimeSec * 40f) * 0.24f * ppu
        val endW = 1.22f * ppu + wobble * 0.55f
        val startW = 0.20f * ppu

        // Outer crimson flame sheath
        val outerPath = Path().apply {
            moveTo(ox + px * startW, oy + py * startW)
            quadraticTo(
                ox + dx * 0.48f + px * (endW * 0.66f + wobble),
                oy + dy * 0.48f + py * (endW * 0.66f + wobble),
                ex + px * endW,
                ey + py * endW,
            )
            quadraticTo(
                ex + dx / lenPx * 0.35f * ppu,
                ey + dy / lenPx * 0.35f * ppu,
                ex - px * endW,
                ey - py * endW,
            )
            quadraticTo(
                ox + dx * 0.48f - px * (endW * 0.66f - wobble),
                oy + dy * 0.48f - py * (endW * 0.66f - wobble),
                ox - px * startW,
                oy - py * startW,
            )
            close()
        }
        drawPath(
            path = outerPath,
            brush = Brush.linearGradient(
                colors = listOf(fireMid.copy(alpha = 0.92f), fireOuter.copy(alpha = 0.85f), Color(0xFF7A0D08).copy(alpha = 0.25f)),
                start = Offset(ox, oy),
                end = Offset(ex, ey),
            ),
        )

        // Blazing golden-orange mid jet
        val midW = endW * 0.56f
        val midPath = Path().apply {
            moveTo(ox + px * startW * 0.72f, oy + py * startW * 0.72f)
            quadraticTo(
                ox + dx * 0.52f + px * (midW * 0.6f - wobble * 0.6f),
                oy + dy * 0.52f + py * (midW * 0.6f - wobble * 0.6f),
                ex + px * midW,
                ey + py * midW,
            )
            lineTo(ex - px * midW, ey - py * midW)
            quadraticTo(
                ox + dx * 0.52f - px * (midW * 0.6f + wobble * 0.6f),
                oy + dy * 0.52f - py * (midW * 0.6f + wobble * 0.6f),
                ox - px * startW * 0.72f,
                oy - py * startW * 0.72f,
            )
            close()
        }
        drawPath(
            path = midPath,
            brush = Brush.linearGradient(
                colors = listOf(fireCore, fireMid, fireOuter.copy(alpha = 0.45f)),
                start = Offset(ox, oy),
                end = Offset(ex, ey),
            ),
        )

        // Incandescent white-yellow inner blast line
        drawLine(
            brush = Brush.linearGradient(
                colors = listOf(Color.White, fireCore, fireMid.copy(alpha = 0f)),
                start = Offset(ox, oy),
                end = Offset(ox + dx * 0.78f, oy + dy * 0.78f),
            ),
            start = Offset(ox, oy),
            end = Offset(ox + dx * 0.78f, oy + dy * 0.78f),
            strokeWidth = 0.24f * ppu,
            cap = StrokeCap.Round,
        )

        // Impact splash billows where the stream strikes the arena ground
        if (hy + dirY * maxLen <= 0.30f) {
            val splashR = (0.92f + 0.26f * sin(frameTimeSec * 44f)) * ppu
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(fireCore.copy(alpha = 0.9f), fireMid.copy(alpha = 0.75f), fireOuter.copy(alpha = 0.35f), Color.Transparent),
                    center = Offset(ex, ey),
                    radius = splashR,
                ),
                radius = splashR,
                center = Offset(ex, ey),
            )
        }
    }

    private fun DrawScope.drawDragonWing(
        u: Float,
        origin: Offset,
        flap: Float,
        scaleX: Float,
        isBack: Boolean,
        alpha: Float,
        hitFlash: Float,
    ) {
        val sx = scaleX
        val shoulder = origin
        val elbow = Offset(origin.x - 0.72f * u * sx, origin.y - (0.62f + flap * 0.36f) * u)
        val wrist = Offset(origin.x - 1.56f * u * sx, origin.y - (0.98f + flap * 0.62f) * u)
        val tip1 = Offset(wrist.x - 0.95f * u * sx, wrist.y + (0.28f - flap * 0.26f) * u)
        val tip2 = Offset(wrist.x - 0.56f * u * sx, wrist.y + (0.86f - flap * 0.18f) * u)
        val tip3 = Offset(wrist.x + 0.04f * u * sx, wrist.y + (1.08f - flap * 0.10f) * u)
        val tip4 = Offset(elbow.x + 0.18f * u * sx, elbow.y + (0.96f - flap * 0.08f) * u)
        val baseAttach = Offset(origin.x - 0.48f * u * sx, origin.y + 0.36f * u)

        val memColor = blendFlash(if (isBack) wingMembraneDark else scaleMid, hitFlash).copy(alpha = alpha * if (isBack) 0.90f else 0.96f)
        val memEdge = blendFlash(if (isBack) Color(0xFF7D1412) else wingMembraneGlow, hitFlash).copy(alpha = alpha)

        val wingPath = Path().apply {
            moveTo(shoulder.x, shoulder.y)
            lineTo(elbow.x, elbow.y)
            lineTo(wrist.x, wrist.y)
            lineTo(tip1.x, tip1.y)
            quadraticTo((tip1.x + tip2.x) * 0.52f, (tip1.y + tip2.y) * 0.46f - 0.12f * u, tip2.x, tip2.y)
            quadraticTo((tip2.x + tip3.x) * 0.52f, (tip2.y + tip3.y) * 0.46f - 0.12f * u, tip3.x, tip3.y)
            quadraticTo((tip3.x + tip4.x) * 0.52f, (tip3.y + tip4.y) * 0.46f - 0.14f * u, tip4.x, tip4.y)
            quadraticTo((tip4.x + baseAttach.x) * 0.5f, (tip4.y + baseAttach.y) * 0.5f - 0.14f * u, baseAttach.x, baseAttach.y)
            close()
        }

        drawPath(
            path = wingPath,
            brush = Brush.linearGradient(
                colors = listOf(memColor, memEdge.copy(alpha = alpha * 0.88f)),
                start = shoulder,
                end = tip2,
            ),
        )
        drawPath(path = wingPath, color = ink.copy(alpha = alpha), style = Stroke(width = 0.036f * u, join = StrokeJoin.Round))

        // Wing membrane finger spars
        val sparColor = blendFlash(if (isBack) Color(0xFF3A0909) else scaleDark, hitFlash).copy(alpha = alpha)
        val sparW = 0.042f * u
        drawLine(sparColor, wrist, tip1, strokeWidth = sparW * 0.72f, cap = StrokeCap.Round)
        drawLine(sparColor, wrist, tip2, strokeWidth = sparW * 0.65f, cap = StrokeCap.Round)
        drawLine(sparColor, wrist, tip3, strokeWidth = sparW * 0.58f, cap = StrokeCap.Round)
        drawLine(sparColor, elbow, tip4, strokeWidth = sparW * 0.55f, cap = StrokeCap.Round)

        // Heavy armored leading wing arm
        drawLine(sparColor, shoulder, elbow, strokeWidth = 0.13f * u, cap = StrokeCap.Round)
        drawLine(sparColor, elbow, wrist, strokeWidth = 0.095f * u, cap = StrokeCap.Round)
        drawLine(blendFlash(scaleHighlight, hitFlash).copy(alpha = alpha * 0.65f), shoulder, elbow, strokeWidth = 0.045f * u, cap = StrokeCap.Round)

        // Curved thumb talon on wing wrist
        val clawPath = Path().apply {
            moveTo(wrist.x, wrist.y)
            lineTo(wrist.x + 0.06f * u * sx, wrist.y - 0.24f * u)
            lineTo(wrist.x - 0.12f * u * sx, wrist.y - 0.06f * u)
            close()
        }
        drawPath(clawPath, hornIvory.copy(alpha = alpha))
        drawPath(clawPath, ink.copy(alpha = alpha), style = Stroke(width = 0.02f * u))
    }

    private fun DrawScope.drawDragonTail(u: Float, tailPhase: Float, alpha: Float, hitFlash: Float) {
        val pts = ArrayList<Offset>(9)
        for (i in 0..8) {
            val t = i / 8f
            val tx = (-0.68f - t * 1.95f) * u
            val ty = (0.04f + sin(tailPhase - t * 3.8f) * (0.16f + t * 0.24f) + t * 0.18f) * u
            pts.add(Offset(tx, ty))
        }
        // Tapered muscular tail body
        for (i in 0 until pts.size - 1) {
            val t = i / (pts.size - 1f)
            val segW = (0.30f * (1f - t * 0.78f)) * u
            drawLine(ink.copy(alpha = alpha), pts[i], pts[i + 1], strokeWidth = segW + 0.05f * u, cap = StrokeCap.Round)
            drawLine(blendFlash(scaleDark, hitFlash).copy(alpha = alpha), pts[i], pts[i + 1], strokeWidth = segW, cap = StrokeCap.Round)
            drawLine(blendFlash(scaleMid, hitFlash).copy(alpha = alpha), pts[i], pts[i + 1], strokeWidth = segW * 0.65f, cap = StrokeCap.Round)

            // Dorsal obsidian tail spikes
            val spikeH = (0.18f * (1f - t * 0.55f)) * u
            val p = pts[i]
            val spPath = Path().apply {
                moveTo(p.x - 0.05f * u, p.y - segW * 0.36f)
                lineTo(p.x - 0.11f * u, p.y - segW * 0.36f - spikeH)
                lineTo(p.x + 0.05f * u, p.y - segW * 0.36f)
                close()
            }
            drawPath(spPath, hornDark.copy(alpha = alpha))
        }
        // Barbed spear-head tail spade
        val last = pts.last()
        val prev = pts[pts.size - 2]
        val ang = kotlin.math.atan2(last.y - prev.y, last.x - prev.x)
        val dx = cos(ang)
        val dy = sin(ang)
        val px = -dy
        val py = dx
        val spade = Path().apply {
            moveTo(last.x + dx * 0.34f * u, last.y + dy * 0.34f * u)
            lineTo(last.x - dx * 0.06f * u + px * 0.17f * u, last.y - dy * 0.06f * u + py * 0.17f * u)
            lineTo(last.x + dx * 0.04f * u, last.y + dy * 0.04f * u)
            lineTo(last.x - dx * 0.06f * u - px * 0.17f * u, last.y - dy * 0.06f * u - py * 0.17f * u)
            close()
        }
        drawPath(spade, blendFlash(hornDark, hitFlash).copy(alpha = alpha))
        drawPath(spade, ink.copy(alpha = alpha), style = Stroke(width = 0.025f * u))
    }

    private fun DrawScope.drawDragonTorso(u: Float, alpha: Float, hitFlash: Float, chargeGlow: Float) {
        val body = Path().apply {
            moveTo(-0.82f * u, 0.05f * u)
            cubicTo(-0.56f * u, -0.46f * u, 0.25f * u, -0.50f * u, 0.66f * u, -0.18f * u)
            cubicTo(0.84f * u, 0.02f * u, 0.72f * u, 0.38f * u, 0.30f * u, 0.44f * u)
            cubicTo(-0.22f * u, 0.50f * u, -0.68f * u, 0.34f * u, -0.82f * u, 0.05f * u)
            close()
        }
        drawPath(
            path = body,
            brush = Brush.verticalGradient(
                colors = listOf(
                    blendFlash(scaleBright, hitFlash).copy(alpha = alpha),
                    blendFlash(scaleMid, hitFlash).copy(alpha = alpha),
                    blendFlash(scaleDark, hitFlash).copy(alpha = alpha),
                ),
                startY = -0.48f * u,
                endY = 0.46f * u,
            ),
        )

        // Glowing internal chest furnace during fire charge
        if (chargeGlow > 0.05f) {
            drawOval(
                color = fireMid.copy(alpha = 0.32f * chargeGlow * alpha),
                topLeft = Offset(0.05f * u, -0.16f * u),
                size = Size(0.68f * u, 0.54f * u),
            )
        }

        // Ribbed golden-bronze armored underbelly plates
        val belly = Path().apply {
            moveTo(-0.56f * u, 0.24f * u)
            cubicTo(-0.18f * u, 0.44f * u, 0.32f * u, 0.44f * u, 0.64f * u, 0.18f * u)
            cubicTo(0.42f * u, 0.22f * u, -0.10f * u, 0.20f * u, -0.56f * u, 0.24f * u)
            close()
        }
        drawPath(
            path = belly,
            brush = Brush.verticalGradient(
                colors = listOf(bellyGold.copy(alpha = alpha), bellyShade.copy(alpha = alpha)),
                startY = 0.16f * u,
                endY = 0.44f * u,
            ),
        )
        for (i in 0..5) {
            val rx = (-0.42f + i * 0.18f) * u
            drawLine(
                color = ink.copy(alpha = alpha * 0.65f),
                start = Offset(rx, 0.18f * u),
                end = Offset(rx + 0.05f * u, 0.40f * u),
                strokeWidth = 0.024f * u,
            )
        }

        // Overlapping dorsal crimson scale ridge plates
        for (i in 0..5) {
            val sx = (-0.54f + i * 0.20f) * u
            val sy = (-0.30f - sin(i / 5f * PI.toFloat()) * 0.13f) * u
            val plate = Path().apply {
                moveTo(sx - 0.10f * u, sy + 0.08f * u)
                lineTo(sx - 0.06f * u, sy - 0.14f * u)
                lineTo(sx + 0.09f * u, sy + 0.05f * u)
                close()
            }
            drawPath(plate, blendFlash(hornDark, hitFlash).copy(alpha = alpha))
        }
        // Subtle scale texture arcs along flank
        for (r in 0..1) {
            for (c in 0..4) {
                val ax = (-0.44f + c * 0.22f + r * 0.09f) * u
                val ay = (-0.12f + r * 0.16f) * u
                drawArc(
                    color = scaleHighlight.copy(alpha = 0.35f * alpha),
                    startAngle = -60f,
                    sweepAngle = 120f,
                    useCenter = false,
                    topLeft = Offset(ax, ay),
                    size = Size(0.16f * u, 0.12f * u),
                    style = Stroke(width = 0.018f * u),
                )
            }
        }
        drawPath(body, ink.copy(alpha = alpha), style = Stroke(width = 0.042f * u, join = StrokeJoin.Round))
    }

    private fun DrawScope.drawDragonLeg(
        u: Float,
        hip: Offset,
        knee: Offset,
        foot: Offset,
        isFront: Boolean,
        alpha: Float,
        hitFlash: Float,
    ) {
        val cDark = blendFlash(scaleDark, hitFlash).copy(alpha = alpha)
        val cMid = blendFlash(if (isFront) scaleBright else scaleMid, hitFlash).copy(alpha = alpha)
        val thick = (if (isFront) 0.20f else 0.22f) * u

        drawLine(ink.copy(alpha = alpha), hip, knee, strokeWidth = thick + 0.045f * u, cap = StrokeCap.Round)
        drawLine(cDark, hip, knee, strokeWidth = thick, cap = StrokeCap.Round)
        drawLine(cMid, hip, knee, strokeWidth = thick * 0.6f, cap = StrokeCap.Round)

        drawLine(ink.copy(alpha = alpha), knee, foot, strokeWidth = thick * 0.78f + 0.04f * u, cap = StrokeCap.Round)
        drawLine(cDark, knee, foot, strokeWidth = thick * 0.76f, cap = StrokeCap.Round)

        // Three curved ivory talons
        for (i in -1..1) {
            val ox = foot.x + (0.06f + i * 0.07f) * u
            val oy = foot.y + 0.02f * u
            val talon = Path().apply {
                moveTo(ox - 0.03f * u, oy)
                lineTo(ox + 0.10f * u, oy + (0.17f + if (i == 0) 0.05f else 0f) * u)
                lineTo(ox + 0.02f * u, oy + 0.04f * u)
                close()
            }
            drawPath(talon, hornIvory.copy(alpha = alpha))
            drawPath(talon, ink.copy(alpha = alpha), style = Stroke(width = 0.018f * u))
        }
    }

    private fun DrawScope.drawDragonNeck(
        u: Float,
        bob: Float,
        chargeGlow: Float,
        alpha: Float,
        hitFlash: Float,
    ) {
        val neckPath = Path().apply {
            moveTo(0.42f * u, -0.26f * u)
            cubicTo(0.76f * u, -0.62f * u, 0.90f * u, (-0.54f - bob * 0.4f) * u, 1.08f * u, (-0.48f - bob * 0.5f) * u)
            lineTo(1.04f * u, (-0.16f - bob * 0.5f) * u)
            cubicTo(0.84f * u, -0.22f * u, 0.70f * u, -0.10f * u, 0.56f * u, 0.18f * u)
            close()
        }
        drawPath(
            path = neckPath,
            brush = Brush.verticalGradient(
                colors = listOf(
                    blendFlash(scaleBright, hitFlash).copy(alpha = alpha),
                    blendFlash(scaleDark, hitFlash).copy(alpha = alpha),
                ),
                startY = -0.60f * u,
                endY = 0.18f * u,
            ),
        )
        // Incandescent throat seam glow before & during fire breath
        if (chargeGlow > 0.05f) {
            drawLine(
                color = fireMid.copy(alpha = 0.72f * chargeGlow * alpha),
                start = Offset(0.62f * u, 0.04f * u),
                end = Offset(1.02f * u, (-0.22f - bob * 0.5f) * u),
                strokeWidth = 0.09f * u,
                cap = StrokeCap.Round,
            )
            drawLine(
                color = fireCore.copy(alpha = 0.65f * chargeGlow * alpha),
                start = Offset(0.70f * u, -0.02f * u),
                end = Offset(1.02f * u, (-0.22f - bob * 0.5f) * u),
                strokeWidth = 0.04f * u,
                cap = StrokeCap.Round,
            )
        }
        // Neck crest spines
        for (i in 0..3) {
            val sx = (0.56f + i * 0.14f) * u
            val sy = (-0.40f - i * 0.03f) * u
            val spine = Path().apply {
                moveTo(sx - 0.05f * u, sy + 0.06f * u)
                lineTo(sx - 0.11f * u, sy - 0.16f * u)
                lineTo(sx + 0.06f * u, sy + 0.04f * u)
                close()
            }
            drawPath(spine, hornIvory.copy(alpha = alpha * 0.92f))
            drawPath(spine, ink.copy(alpha = alpha), style = Stroke(width = 0.02f * u))
        }
        drawPath(neckPath, ink.copy(alpha = alpha), style = Stroke(width = 0.04f * u, join = StrokeJoin.Round))
    }

    private fun DrawScope.drawDragonHead(
        u: Float,
        jawOpen: Float,
        chargeGlow: Float,
        alpha: Float,
        hitFlash: Float,
    ) {
        val hx = 1.06f * u
        val hy = -0.36f * u

        // Sweeping main obsidian-ivory horns
        val backHorn = Path().apply {
            moveTo(hx - 0.04f * u, hy - 0.12f * u)
            quadraticTo(hx - 0.34f * u, hy - 0.42f * u, hx - 0.58f * u, hy - 0.32f * u)
            lineTo(hx - 0.14f * u, hy - 0.02f * u)
            close()
        }
        drawPath(backHorn, hornDark.copy(alpha = alpha))

        val frontHorn = Path().apply {
            moveTo(hx + 0.06f * u, hy - 0.14f * u)
            quadraticTo(hx - 0.24f * u, hy - 0.54f * u, hx - 0.62f * u, hy - 0.46f * u)
            quadraticTo(hx - 0.26f * u, hy - 0.34f * u, hx - 0.08f * u, hy - 0.04f * u)
            close()
        }
        drawPath(
            path = frontHorn,
            brush = Brush.linearGradient(
                colors = listOf(hornIvory.copy(alpha = alpha), hornDark.copy(alpha = alpha)),
                start = Offset(hx - 0.62f * u, hy - 0.46f * u),
                end = Offset(hx + 0.06f * u, hy - 0.04f * u),
            ),
        )
        drawPath(frontHorn, ink.copy(alpha = alpha), style = Stroke(width = 0.024f * u))

        // Hinged lower jaw
        val openAngle = jawOpen.coerceIn(0f, 1f) * 0.48f
        val jawCos = cos(openAngle)
        val jawSin = sin(openAngle)
        fun jPt(lx: Float, ly: Float): Offset = Offset(hx + lx * jawCos - ly * jawSin, hy + 0.08f * u + lx * jawSin + ly * jawCos)
        val lowerJaw = Path().apply {
            moveTo(jPt(-0.08f * u, -0.02f * u).x, jPt(-0.08f * u, -0.02f * u).y)
            lineTo(jPt(0.56f * u, 0.04f * u).x, jPt(0.56f * u, 0.04f * u).y)
            lineTo(jPt(0.46f * u, 0.15f * u).x, jPt(0.46f * u, 0.15f * u).y)
            lineTo(jPt(-0.06f * u, 0.16f * u).x, jPt(-0.06f * u, 0.16f * u).y)
            close()
        }
        // Molten mouth interior glow when jaw opens
        if (openAngle > 0.06f || chargeGlow > 0.05f) {
            val mAlpha = max(openAngle * 1.4f, chargeGlow).coerceIn(0f, 1f) * alpha
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(fireCore.copy(alpha = mAlpha), fireMid.copy(alpha = mAlpha * 0.8f), Color.Transparent),
                    center = Offset(hx + 0.22f * u, hy + 0.08f * u),
                    radius = 0.24f * u,
                ),
                radius = 0.24f * u,
                center = Offset(hx + 0.22f * u, hy + 0.08f * u),
            )
        }
        drawPath(lowerJaw, blendFlash(scaleDark, hitFlash).copy(alpha = alpha))
        drawPath(lowerJaw, ink.copy(alpha = alpha), style = Stroke(width = 0.03f * u))

        // Lower fangs
        val lf1 = jPt(0.46f * u, 0.02f * u)
        drawLine(hornIvory.copy(alpha = alpha), lf1, Offset(lf1.x + 0.02f * u, lf1.y - 0.09f * u), strokeWidth = 0.035f * u, cap = StrokeCap.Round)

        // Upper armored skull & snout
        val skull = Path().apply {
            moveTo(hx - 0.16f * u, hy - 0.10f * u)
            lineTo(hx + 0.12f * u, hy - 0.20f * u) // aggressive brow crest
            lineTo(hx + 0.62f * u, hy - 0.06f * u) // snout bridge
            lineTo(hx + 0.66f * u, hy + 0.05f * u) // hooked nose beak
            lineTo(hx + 0.04f * u, hy + 0.08f * u)
            lineTo(hx - 0.14f * u, hy + 0.06f * u)
            close()
        }
        drawPath(
            path = skull,
            brush = Brush.verticalGradient(
                colors = listOf(
                    blendFlash(scaleHighlight, hitFlash).copy(alpha = alpha),
                    blendFlash(scaleMid, hitFlash).copy(alpha = alpha),
                ),
                startY = hy - 0.20f * u,
                endY = hy + 0.10f * u,
            ),
        )
        drawPath(skull, ink.copy(alpha = alpha), style = Stroke(width = 0.036f * u, join = StrokeJoin.Round))

        // Upper sharp fangs
        for (i in 0..2) {
            val fx = hx + (0.28f + i * 0.13f) * u
            val fy = hy + 0.07f * u
            drawLine(
                hornIvory.copy(alpha = alpha),
                Offset(fx, fy),
                Offset(fx + 0.02f * u, fy + (if (i == 2) 0.11f else 0.075f) * u),
                strokeWidth = 0.032f * u,
                cap = StrokeCap.Round,
            )
        }

        // Blazing amber eye with vertical slit pupil
        val eyeCenter = Offset(hx + 0.16f * u, hy - 0.07f * u)
        drawCircle(eyeAmber.copy(alpha = alpha * 0.35f), radius = 0.10f * u, center = eyeCenter)
        drawOval(
            color = eyeAmber.copy(alpha = alpha),
            topLeft = Offset(eyeCenter.x - 0.055f * u, eyeCenter.y - 0.032f * u),
            size = Size(0.11f * u, 0.064f * u),
        )
        drawLine(
            ink.copy(alpha = alpha),
            Offset(eyeCenter.x, eyeCenter.y - 0.030f * u),
            Offset(eyeCenter.x, eyeCenter.y + 0.030f * u),
            strokeWidth = 0.022f * u,
        )

        // Glowing nostril ember
        val nostril = Offset(hx + 0.54f * u, hy - 0.01f * u)
        drawCircle(
            if (chargeGlow > 0.2f) fireCore.copy(alpha = alpha) else ink.copy(alpha = alpha),
            radius = 0.026f * u,
            center = nostril,
        )
    }

    private fun blendFlash(base: Color, flash: Float): Color {
        if (flash <= 0.01f) return base
        return Color(
            red = base.red + (1f - base.red) * flash * 0.85f,
            green = base.green + (0.94f - base.green) * flash * 0.72f,
            blue = base.blue + (0.85f - base.blue) * flash * 0.65f,
            alpha = base.alpha,
        )
    }
}
