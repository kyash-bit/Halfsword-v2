package com.example.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.MilitaryTech
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.SportsMartialArts
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.game.BackgroundCrowdRenderer
import com.example.game.CheatCatalog
import com.example.game.GoreRenderer
import com.example.ui.theme.ArterialCrimson
import com.example.ui.theme.CinzelFontFamily
import com.example.ui.theme.ForgedGold
import com.example.ui.theme.IronObsidian
import com.example.ui.theme.Oxblood
import com.example.ui.theme.ParchmentBright
import com.example.ui.theme.ParchmentMuted
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

private class ForgeParticle(
    var xFrac: Float,
    var yFrac: Float,
    var vx: Float,
    var vy: Float,
    var life: Float,
    var maxLife: Float,
    var radiusDp: Float,
    var isSpark: Boolean,
    var color: Color,
)

private val COMBAT_TIPS = listOf(
    "Switch to Half-Sword grip to pierce heavy plate gaps.",
    "Watch stamina and balance — kicks shatter stubborn guards.",
    "When the Crimson Wyrm turns away, Leap onto its spine.",
    "Spam Hold On briskly to survive the Wyrm's bucking thrash.",
)

@Composable
fun IntroSplashOverlay(
    onBeginFadeOut: () -> Unit,
    onFinished: () -> Unit,
) {
    val containerAlpha = remember { Animatable(1f) }
    val exitZoom = remember { Animatable(1f) }
    val swordSweep = remember { Animatable(0f) }
    val clashFlash = remember { Animatable(0f) }
    val logoAppear = remember { Animatable(0f) }
    val splitProgress = remember { Animatable(0f) }
    val textAppear = remember { Animatable(0f) }
    val shimmer = remember { Animatable(0f) }
    val loadingProgress = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    var skipping by remember { mutableStateOf(false) }
    var tipIndex by remember { mutableIntStateOf(0) }
    var simClock by remember { mutableFloatStateOf(0f) }

    val particles = remember {
        mutableStateListOf<ForgeParticle>().apply {
            val rng = Random(42)
            repeat(42) {
                add(
                    ForgeParticle(
                        xFrac = rng.nextFloat(),
                        yFrac = 0.25f + rng.nextFloat() * 0.85f,
                        vx = (rng.nextFloat() - 0.5f) * 0.045f,
                        vy = -(0.07f + rng.nextFloat() * 0.14f),
                        life = rng.nextFloat() * 2.2f,
                        maxLife = 1.6f + rng.nextFloat() * 1.8f,
                        radiusDp = 1.4f + rng.nextFloat() * 2.4f,
                        isSpark = false,
                        color = if (rng.nextFloat() < 0.65f) ForgedGold else Color(0xFFFF6D2D),
                    ),
                )
            }
        }
    }

    fun spawnClashSparks(count: Int, originYFrac: Float = 0.43f) {
        val rng = Random(System.nanoTime())
        repeat(count) {
            val ang = rng.nextFloat() * (2f * PI.toFloat())
            val spd = 0.18f + rng.nextFloat() * 0.58f
            particles.add(
                ForgeParticle(
                    xFrac = 0.5f + (rng.nextFloat() - 0.5f) * 0.03f,
                    yFrac = originYFrac + (rng.nextFloat() - 0.5f) * 0.03f,
                    vx = cos(ang) * spd,
                    vy = sin(ang) * spd * 1.25f - 0.08f,
                    life = 0f,
                    maxLife = 0.45f + rng.nextFloat() * 0.55f,
                    radiusDp = 1.5f + rng.nextFloat() * 2.2f,
                    isSpark = true,
                    color = when {
                        rng.nextFloat() < 0.45f -> Color(0xFFFFF5CC)
                        rng.nextFloat() < 0.78f -> ForgedGold
                        else -> Color(0xFFFF6D2D)
                    },
                ),
            )
        }
        while (particles.size > 96) {
            particles.removeAt(0)
        }
    }

    val infiniteTransition = rememberInfiniteTransition(label = "forge_idle")
    val haloSpin by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(18_000, easing = LinearEasing)),
        label = "halo_spin",
    )
    val furnacePulse by infiniteTransition.animateFloat(
        initialValue = 0.75f,
        targetValue = 1.15f,
        animationSpec = infiniteRepeatable(tween(1_450, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "furnace_pulse",
    )
    val sweepWave by infiniteTransition.animateFloat(
        initialValue = -0.35f,
        targetValue = 1.35f,
        animationSpec = infiniteRepeatable(tween(1_550, easing = LinearEasing)),
        label = "bar_sweep",
    )

    // Continuous 60fps forge ember & spark particle simulation
    LaunchedEffect(Unit) {
        val rng = Random(77)
        var lastNs = 0L
        while (true) {
            withFrameNanos { ns ->
                if (lastNs == 0L) {
                    lastNs = ns
                } else {
                    val dt = ((ns - lastNs) / 1_000_000_000.0).toFloat().coerceIn(0f, 0.05f)
                    lastNs = ns
                    simClock += dt
                    for (i in particles.indices) {
                        val p = particles[i]
                        p.life += dt
                        if (p.isSpark) {
                            p.vy += 0.55f * dt // gravity on metallic sparks
                            p.vx *= (1f - dt * 1.1f)
                            p.xFrac += p.vx * dt
                            p.yFrac += p.vy * dt
                        } else {
                            p.xFrac += (p.vx + sin(simClock * 2.2f + i) * 0.014f) * dt
                            p.yFrac += p.vy * dt
                            if (p.life >= p.maxLife || p.yFrac < -0.05f) {
                                p.xFrac = 0.08f + rng.nextFloat() * 0.84f
                                p.yFrac = 0.96f + rng.nextFloat() * 0.08f
                                p.vx = (rng.nextFloat() - 0.5f) * 0.05f
                                p.vy = -(0.08f + rng.nextFloat() * 0.16f)
                                p.life = 0f
                                p.maxLife = 1.6f + rng.nextFloat() * 1.8f
                            }
                        }
                    }
                    particles.removeAll { it.isSpark && it.life >= it.maxLife }
                }
            }
        }
    }

    // Rotate medieval combat tips during load
    LaunchedEffect(Unit) {
        while (true) {
            delay(1_150)
            tipIndex = (tipIndex + 1) % COMBAT_TIPS.size
        }
    }

    // Orchestrated forge entrance + asset pre-warming
    LaunchedEffect(Unit) {
        withFrameNanos { }
        withFrameNanos { }
        delay(80)

        // 1. Crossed steel longswords sweep inward and clash with spark burst
        val clashJob = launch {
            swordSweep.animateTo(1f, tween(durationMillis = 420, easing = FastOutSlowInEasing))
            clashFlash.snapTo(1f)
            spawnClashSparks(28, originYFrac = 0.43f)
            clashFlash.animateTo(0f, tween(durationMillis = 420, easing = FastOutSlowInEasing))
        }
        val logoJob = launch {
            delay(200)
            logoAppear.animateTo(1f, tween(durationMillis = 420, easing = FastOutSlowInEasing))
        }
        val stage1Job = launch {
            loadingProgress.animateTo(0.30f, tween(durationMillis = 520, easing = FastOutSlowInEasing))
        }
        clashJob.join()
        logoJob.join()
        stage1Job.join()

        // 2. Pre-warm sprite atlases & 1,000-cheat catalog while emblem and Kyash plaque split cleanly
        BackgroundCrowdRenderer.prewarm()
        GoreRenderer.prewarm()
        CheatCatalog.all

        val splitJob = launch {
            splitProgress.animateTo(1f, tween(durationMillis = 780, easing = FastOutSlowInEasing))
        }
        val textJob = launch {
            delay(90)
            textAppear.animateTo(1f, tween(durationMillis = 600, easing = FastOutSlowInEasing))
        }
        val stage2Job = launch {
            loadingProgress.animateTo(0.78f, tween(durationMillis = 800, easing = FastOutSlowInEasing))
        }
        splitJob.join()
        textJob.join()
        stage2Job.join()

        // 3. Final molten temper flash + gold shimmer sweep to 100%
        val shimmerJob = launch {
            shimmer.animateTo(1f, tween(durationMillis = 680, easing = LinearEasing))
        }
        val stage3Job = launch {
            loadingProgress.animateTo(1f, tween(durationMillis = 620, easing = FastOutSlowInEasing))
        }
        spawnClashSparks(14, originYFrac = 0.43f)
        shimmerJob.join()
        stage3Job.join()
        delay(180)

        // 4. Reveal live duel pit underneath with subtle cinematic zoom-dissolve
        if (!skipping) {
            onBeginFadeOut()
            launch {
                exitZoom.animateTo(1.06f, tween(durationMillis = 640, easing = FastOutSlowInEasing))
            }
            containerAlpha.animateTo(0f, tween(durationMillis = 620, easing = FastOutSlowInEasing))
            onFinished()
        }
    }

    val progress = loadingProgress.value.coerceIn(0f, 1f)
    val pct = (progress * 100f).roundToInt()

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .scale(exitZoom.value)
            .alpha(containerAlpha.value)
            .background(
                Brush.radialGradient(
                    colors = listOf(
                        Color(0xFF31120E),
                        Color(0xFF170E0D),
                        IronObsidian,
                    ),
                ),
            )
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
            ) {
                if (!skipping) {
                    skipping = true
                    spawnClashSparks(24, originYFrac = 0.43f)
                    scope.launch {
                        loadingProgress.animateTo(1f, tween(durationMillis = 120))
                        onBeginFadeOut()
                        launch {
                            exitZoom.animateTo(1.05f, tween(durationMillis = 260))
                        }
                        containerAlpha.animateTo(0f, tween(durationMillis = 260))
                        onFinished()
                    }
                }
            }
            .testTag("intro_splash_overlay"),
    ) {
        val maxW = maxWidth
        val compactLayout = maxW < 700.dp
        val splitTargetDp = if (compactLayout) 108f else 144f
        val logoSize = if (compactLayout) 114.dp else 138.dp

        // Full-bleed forged atmosphere Canvas: furnace breathing glow, crossed steel swords, shockwave & embers
        Canvas(modifier = Modifier.fillMaxSize()) {
            val _frameClock = simClock
            val w = size.width
            val h = size.height
            val cx = w * 0.5f
            val cy = h * 0.43f

            // Breathing forge hearth glow + top/bottom vignette depth
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        ArterialCrimson.copy(alpha = 0.24f * furnacePulse),
                        ForgedGold.copy(alpha = 0.09f * furnacePulse),
                        Color.Transparent,
                    ),
                    center = Offset(cx, cy),
                    radius = min(w, h) * 0.58f,
                ),
                radius = min(w, h) * 0.58f,
                center = Offset(cx, cy),
            )

            // Subtle architectural palisade & chain lattice lines along outer wings
            val beamColor = Color(0xFF281915).copy(alpha = 0.55f)
            for (k in 0..3) {
                val xL = w * (0.04f + k * 0.038f)
                val xR = w - xL
                drawLine(beamColor, Offset(xL, h * 0.14f), Offset(xL, h * 0.88f), strokeWidth = 2.dp.toPx())
                drawLine(beamColor, Offset(xR, h * 0.14f), Offset(xR, h * 0.88f), strokeWidth = 2.dp.toPx())
            }

            // Crossed steel longswords that sweep inward and lock behind the emblem
            val swordLen = min(w, h) * 0.44f
            val sFrac = swordSweep.value
            val splitPull = splitProgress.value
            val swordCenter = Offset(cx - splitPull * (splitTargetDp * 0.18f).dp.toPx(), cy)
            drawForgedCrossedSword(
                center = swordCenter,
                angleDeg = -48f + (1f - sFrac) * -35f,
                length = swordLen * sFrac,
                alpha = (sFrac * 0.85f) * (1f - splitPull * 0.42f),
            )
            drawForgedCrossedSword(
                center = swordCenter,
                angleDeg = 48f + (1f - sFrac) * 35f,
                length = swordLen * sFrac,
                alpha = (sFrac * 0.85f) * (1f - splitPull * 0.42f),
            )

            // Expanding steel-clash shockwave & starburst flash
            val flash = clashFlash.value
            if (flash > 0.01f) {
                val ringR = (1f - flash) * min(w, h) * 0.42f + 16.dp.toPx()
                drawCircle(
                    color = Color(0xFFFFE7A3).copy(alpha = flash * 0.62f),
                    radius = ringR,
                    center = Offset(cx, cy),
                    style = Stroke(width = (3.5f * flash + 1f).dp.toPx()),
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color.White.copy(alpha = flash * 0.72f),
                            ForgedGold.copy(alpha = flash * 0.45f),
                            Color.Transparent,
                        ),
                        center = Offset(cx, cy),
                        radius = min(w, h) * 0.24f,
                    ),
                    radius = min(w, h) * 0.24f,
                    center = Offset(cx, cy),
                )
            }

            // Live 60fps rising embers & metallic impact sparks
            for (p in particles) {
                val tFrac = (p.life / p.maxLife).coerceIn(0f, 1f)
                val alpha = if (p.isSpark) (1f - tFrac) else sin(tFrac * PI.toFloat()).coerceIn(0f, 1f) * 0.85f
                if (alpha <= 0.02f) continue
                val px = p.xFrac * w
                val py = p.yFrac * h
                val r = p.radiusDp.dp.toPx()
                if (p.isSpark) {
                    val tailX = px - p.vx * w * 0.045f
                    val tailY = py - p.vy * h * 0.045f
                    drawLine(
                        color = p.color.copy(alpha = alpha),
                        start = Offset(tailX, tailY),
                        end = Offset(px, py),
                        strokeWidth = r * 1.15f,
                        cap = StrokeCap.Round,
                    )
                } else {
                    drawCircle(
                        color = p.color.copy(alpha = alpha * 0.28f),
                        radius = r * 2.4f,
                        center = Offset(px, py),
                    )
                    drawCircle(
                        color = p.color.copy(alpha = alpha),
                        radius = r,
                        center = Offset(px, py),
                    )
                }
            }
        }

        // Safe-area outer forged filigree frame & corner brackets
        Box(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(14.dp),
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                val bLen = 26.dp.toPx()
                val strokeW = 1.6.dp.toPx()
                val bracketColor = ForgedGold.copy(alpha = 0.52f)
                val railColor = ForgedGold.copy(alpha = 0.16f)

                drawRect(color = railColor, topLeft = Offset.Zero, size = size, style = Stroke(1.dp.toPx()))
                // Top-left, Top-right, Bottom-left, Bottom-right forged brackets
                drawLine(bracketColor, Offset(0f, 0f), Offset(bLen, 0f), strokeW)
                drawLine(bracketColor, Offset(0f, 0f), Offset(0f, bLen), strokeW)
                drawLine(bracketColor, Offset(w, 0f), Offset(w - bLen, 0f), strokeW)
                drawLine(bracketColor, Offset(w, 0f), Offset(w, bLen), strokeW)
                drawLine(bracketColor, Offset(0f, h), Offset(bLen, h), strokeW)
                drawLine(bracketColor, Offset(0f, h), Offset(0f, h - bLen), strokeW)
                drawLine(bracketColor, Offset(w, h), Offset(w - bLen, h), strokeW)
                drawLine(bracketColor, Offset(w, h), Offset(w, h - bLen), strokeW)
            }

            // Subtle top-right skip pill
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = IronObsidian.copy(alpha = 0.65f),
                border = BorderStroke(1.dp, ForgedGold.copy(alpha = 0.28f)),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(10.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                ) {
                    Icon(
                        imageVector = Icons.Default.Bolt,
                        contentDescription = null,
                        tint = ForgedGold.copy(alpha = 0.8f),
                        modifier = Modifier.size(12.dp),
                    )
                    Text(
                        text = "TAP TO ENTER",
                        style = MaterialTheme.typography.labelSmall.copy(
                            letterSpacing = 1.6.sp,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.SemiBold,
                        ),
                        color = ParchmentMuted.copy(alpha = 0.86f),
                    )
                }
            }

            // Centerpiece: Rotating Runic Halo + Ironbound Emblem (LEFT) & Kyash Studio Plaque (RIGHT)
            val split = splitProgress.value
            val goldBrush = Brush.linearGradient(
                colors = listOf(
                    Color(0xFFFFE7A6),
                    ForgedGold,
                    Color(0xFFB37D27),
                    Color(0xFFFFF2C2),
                ),
                start = Offset(shimmer.value * 260f, 0f),
                end = Offset(240f + shimmer.value * 260f, 130f),
            )

            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .align(Alignment.Center)
                    .offset(y = (-34).dp)
                    .padding(horizontal = 16.dp),
            ) {
                // "MADE BY Kyash" studio plaque sliding right
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .offset { IntOffset((split * splitTargetDp.dp.toPx()).roundToInt(), 0) }
                        .alpha(textAppear.value)
                        .testTag("intro_splash_credit"),
                ) {
                    Box(
                        modifier = Modifier
                            .width(3.5.dp)
                            .height(if (compactLayout) 64.dp else 76.dp)
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(Color.Transparent, ForgedGold, ArterialCrimson, Color.Transparent),
                                ),
                                RoundedCornerShape(2.dp),
                            ),
                    )
                    Spacer(modifier = Modifier.width(if (compactLayout) 12.dp else 16.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Default.Shield,
                                contentDescription = null,
                                tint = ForgedGold.copy(alpha = 0.85f),
                                modifier = Modifier.size(11.dp),
                            )
                            Text(
                                text = "MADE BY",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    letterSpacing = 4.2.sp,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    shadow = Shadow(color = Color.Black, offset = Offset(0f, 2f), blurRadius = 6f),
                                ),
                                color = ParchmentMuted,
                            )
                        }
                        Text(
                            text = "Kyash",
                            style = TextStyle(
                                fontFamily = CinzelFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = if (compactLayout) 38.sp else 46.sp,
                                letterSpacing = 3.2.sp,
                                brush = goldBrush,
                                shadow = Shadow(color = Color(0xFF060403), offset = Offset(0f, 5f), blurRadius = 16f),
                            ),
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(48.dp)
                                    .height(2.dp)
                                    .background(Brush.horizontalGradient(listOf(ArterialCrimson, ForgedGold))),
                            )
                            Text(
                                text = "IRONBOUND STUDIO",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    letterSpacing = 2.0.sp,
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold,
                                ),
                                color = ParchmentBright.copy(alpha = 0.78f),
                            )
                        }
                    }
                }

                // Rotating Astrolabe Steel/Gold Halo behind logo emblem
                Canvas(
                    modifier = Modifier
                        .offset { IntOffset((-split * (splitTargetDp + 10f).dp.toPx()).roundToInt(), 0) }
                        .scale(0.84f + 0.16f * logoAppear.value)
                        .alpha(logoAppear.value * 0.9f)
                        .size(logoSize + 44.dp),
                ) {
                    val c = Offset(size.width * 0.5f, size.height * 0.5f)
                    val outerR = size.minDimension * 0.48f
                    val innerR = size.minDimension * 0.41f

                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                ArterialCrimson.copy(alpha = 0.36f * furnacePulse),
                                ForgedGold.copy(alpha = 0.18f),
                                Color.Transparent,
                            ),
                            center = c,
                            radius = outerR * 1.15f,
                        ),
                        radius = outerR * 1.15f,
                        center = c,
                    )

                    rotate(haloSpin, pivot = c) {
                        drawCircle(
                            color = ForgedGold.copy(alpha = 0.38f),
                            radius = outerR,
                            center = c,
                            style = Stroke(width = 1.2.dp.toPx()),
                        )
                        for (t in 0 until 24) {
                            val ang = t * (2f * PI.toFloat() / 24f)
                            val tickLen = if (t % 3 == 0) 6.dp.toPx() else 3.dp.toPx()
                            drawLine(
                                color = if (t % 6 == 0) ForgedGold.copy(alpha = 0.85f) else ParchmentMuted.copy(alpha = 0.35f),
                                start = Offset(c.x + cos(ang) * (outerR - tickLen), c.y + sin(ang) * (outerR - tickLen)),
                                end = Offset(c.x + cos(ang) * outerR, c.y + sin(ang) * outerR),
                                strokeWidth = if (t % 3 == 0) 1.6.dp.toPx() else 1.dp.toPx(),
                            )
                        }
                    }
                    rotate(-haloSpin * 1.4f, pivot = c) {
                        drawCircle(
                            color = ArterialCrimson.copy(alpha = 0.42f),
                            radius = innerR,
                            center = c,
                            style = Stroke(width = 1.dp.toPx()),
                        )
                    }
                }

                // Ironbound Forged Emblem Medallion sliding left
                val bezelBrush = Brush.linearGradient(
                    colors = listOf(
                        Color(0xFFFFE7A3),
                        ForgedGold,
                        Color(0xFF9E6E21),
                        Color(0xFFFFD87A),
                    ),
                )
                Surface(
                    shape = CircleShape,
                    color = Color(0xFF100B08),
                    border = BorderStroke(3.dp, bezelBrush),
                    shadowElevation = 22.dp,
                    modifier = Modifier
                        .offset { IntOffset((-split * (splitTargetDp + 10f).dp.toPx()).roundToInt(), 0) }
                        .scale(0.74f + 0.26f * logoAppear.value)
                        .alpha(logoAppear.value)
                        .size(logoSize)
                        .testTag("intro_splash_logo"),
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(3.5.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF100B08)),
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.ironbound_logo),
                            contentDescription = "Ironbound Logo",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(CircleShape),
                        )
                        // Subtle traveling specular sheen across the circular emblem
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val sheenOffset = sweepWave * size.width * 1.4f
                            drawLine(
                                brush = Brush.linearGradient(
                                    colors = listOf(Color.Transparent, Color.White.copy(alpha = 0.16f), Color.Transparent),
                                    start = Offset(sheenOffset - 40f, 0f),
                                    end = Offset(sheenOffset + 40f, size.height),
                                ),
                                start = Offset(sheenOffset - 28f, 0f),
                                end = Offset(sheenOffset + 28f, size.height),
                                strokeWidth = 26.dp.toPx(),
                            )
                        }
                    }
                }
            }

            // Bottom Forged Armory Progress Console + Milestone Pips + Rotating Combat Tip
            val stageText = when {
                progress < 0.30f -> "TEMPERING DAMASCUS STEEL..."
                progress < 0.64f -> "ASSEMBLING TOURNAMENT CROWD..."
                progress < 0.96f -> "AWAKENING THE CRIMSON WYRM..."
                else -> "BLADES DRAWN — ENTER THE LISTS"
            }
            val stageIcon = when {
                progress < 0.30f -> Icons.Default.Shield
                progress < 0.64f -> Icons.Default.SportsMartialArts
                progress < 0.96f -> Icons.Default.LocalFireDepartment
                else -> Icons.Default.Bolt
            }

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = IronObsidian.copy(alpha = 0.86f),
                border = BorderStroke(
                    width = 1.2.dp,
                    brush = Brush.horizontalGradient(
                        colors = listOf(
                            ArterialCrimson.copy(alpha = 0.55f),
                            ForgedGold.copy(alpha = 0.72f),
                            ArterialCrimson.copy(alpha = 0.55f),
                        ),
                    ),
                ),
                shadowElevation = 14.dp,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(horizontal = 20.dp, vertical = 14.dp)
                    .widthIn(min = 300.dp, max = 560.dp)
                    .fillMaxWidth(0.72f)
                    .testTag("intro_loading_bar"),
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 11.dp),
                ) {
                    // Header row: status icon + label + percentage
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(7.dp),
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(
                                imageVector = stageIcon,
                                contentDescription = null,
                                tint = if (progress >= 0.96f) ForgedGold else ArterialCrimson,
                                modifier = Modifier.size(15.dp),
                            )
                            Text(
                                text = stageText,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    letterSpacing = 2.0.sp,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                ),
                                color = ParchmentBright.copy(alpha = 0.92f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Text(
                            text = "$pct%",
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontFamily = CinzelFontFamily,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                            ),
                            color = ForgedGold,
                        )
                    }

                    Spacer(modifier = Modifier.height(7.dp))

                    // Molten steel progress gauge
                    Canvas(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(18.dp),
                    ) {
                        val w = size.width
                        val h = size.height
                        val radius = CornerRadius(5.dp.toPx(), 5.dp.toPx())
                        val inset = 2.5.dp.toPx()

                        drawRoundRect(
                            color = Color(0xFF0A0707),
                            topLeft = Offset.Zero,
                            size = size,
                            cornerRadius = radius,
                        )
                        drawRoundRect(
                            color = ForgedGold.copy(alpha = 0.60f),
                            topLeft = Offset.Zero,
                            size = size,
                            cornerRadius = radius,
                            style = Stroke(width = 1.4.dp.toPx()),
                        )

                        val fillMaxW = (w - inset * 2f).coerceAtLeast(1f)
                        val fillW = fillMaxW * progress
                        if (fillW > 2f) {
                            val innerR = CornerRadius(3.dp.toPx(), 3.dp.toPx())
                            drawRoundRect(
                                brush = Brush.horizontalGradient(
                                    colors = listOf(
                                        Oxblood,
                                        ArterialCrimson,
                                        Color(0xFFD85B26),
                                        ForgedGold,
                                        Color(0xFFFFF2C2),
                                    ),
                                    startX = inset,
                                    endX = inset + fillMaxW,
                                ),
                                topLeft = Offset(inset, inset),
                                size = Size(fillW, h - inset * 2f),
                                cornerRadius = innerR,
                            )

                            // Traveling molten specular pulse along the filled segment
                            val shineCenter = inset + ((sweepWave.coerceIn(0f, 1f)) * fillW)
                            drawRoundRect(
                                brush = Brush.horizontalGradient(
                                    colors = listOf(
                                        Color.Transparent,
                                        Color.White.copy(alpha = 0.42f),
                                        Color.Transparent,
                                    ),
                                    startX = shineCenter - 38.dp.toPx(),
                                    endX = shineCenter + 38.dp.toPx(),
                                ),
                                topLeft = Offset(inset, inset),
                                size = Size(fillW, h - inset * 2f),
                                cornerRadius = innerR,
                            )

                            // Steel highlight bevel
                            drawRoundRect(
                                color = Color(0x45FFF5D6),
                                topLeft = Offset(inset + 1f, inset + 1f),
                                size = Size((fillW - 2f).coerceAtLeast(0f), (h - inset * 2f) * 0.34f),
                                cornerRadius = innerR,
                            )

                            // Blazing forge spark flare at active tip
                            val tipX = (inset + fillW).coerceIn(inset, w - inset)
                            drawCircle(
                                color = Color(0x66FF9E42),
                                radius = h * 0.72f,
                                center = Offset(tipX, h * 0.5f),
                            )
                            drawCircle(
                                color = Color(0xAAFFE59E),
                                radius = h * 0.42f,
                                center = Offset(tipX, h * 0.5f),
                            )
                            drawCircle(
                                color = Color.White,
                                radius = h * 0.20f,
                                center = Offset(tipX, h * 0.5f),
                            )
                        }

                        // Armored notch ribs
                        for (q in 1..3) {
                            val tx = w * (q * 0.25f)
                            drawLine(
                                color = Color(0x990A0707),
                                start = Offset(tx, inset),
                                end = Offset(tx, h - inset),
                                strokeWidth = 1.5.dp.toPx(),
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    // Subsystem milestone badges + rotating combat tip
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            MilestonePip(Icons.Default.Shield, active = progress >= 0.26f)
                            MilestonePip(Icons.Default.SportsMartialArts, active = progress >= 0.62f)
                            MilestonePip(Icons.Default.LocalFireDepartment, active = progress >= 0.92f)
                        }
                        AnimatedContent(
                            targetState = COMBAT_TIPS[tipIndex],
                            transitionSpec = { fadeIn(tween(260)) togetherWith fadeOut(tween(220)) },
                            label = "combat_tip",
                            modifier = Modifier
                                .weight(1f)
                                .padding(start = 10.dp),
                        ) { tip ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.End,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Icon(
                                    imageVector = Icons.Default.MilitaryTech,
                                    contentDescription = null,
                                    tint = ForgedGold.copy(alpha = 0.72f),
                                    modifier = Modifier.size(12.dp),
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = tip,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontSize = 10.sp,
                                        letterSpacing = 0.4.sp,
                                    ),
                                    color = ParchmentMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MilestonePip(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    active: Boolean,
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(20.dp)
            .clip(CircleShape)
            .background(if (active) ForgedGold.copy(alpha = 0.18f) else Color(0xFF120D0C))
            .border(
                width = 1.dp,
                color = if (active) ForgedGold else ParchmentMuted.copy(alpha = 0.25f),
                shape = CircleShape,
            ),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (active) ForgedGold else ParchmentMuted.copy(alpha = 0.35f),
            modifier = Modifier.size(11.dp),
        )
    }
}

private fun DrawScope.drawForgedCrossedSword(
    center: Offset,
    angleDeg: Float,
    length: Float,
    alpha: Float,
) {
    if (length <= 4f || alpha <= 0.01f) return
    rotate(angleDeg, pivot = center) {
        val halfBlade = length * 0.56f
        val hiltY = center.y + length * 0.32f
        val tipY = center.y - halfBlade

        // Blade body
        val bladePath = Path().apply {
            moveTo(center.x, tipY)
            lineTo(center.x + 6.dp.toPx(), tipY + 18.dp.toPx())
            lineTo(center.x + 5.dp.toPx(), hiltY)
            lineTo(center.x - 5.dp.toPx(), hiltY)
            lineTo(center.x - 6.dp.toPx(), tipY + 18.dp.toPx())
            close()
        }
        drawPath(
            path = bladePath,
            brush = Brush.horizontalGradient(
                colors = listOf(
                    Color(0xFF5D656F).copy(alpha = alpha),
                    Color(0xFFE7ECF2).copy(alpha = alpha),
                    Color(0xFF6B737E).copy(alpha = alpha),
                ),
                startX = center.x - 7.dp.toPx(),
                endX = center.x + 7.dp.toPx(),
            ),
        )
        // Fuller ridge
        drawLine(
            color = Color.White.copy(alpha = alpha * 0.65f),
            start = Offset(center.x, tipY + 10.dp.toPx()),
            end = Offset(center.x, hiltY - 4.dp.toPx()),
            strokeWidth = 1.4.dp.toPx(),
        )
        // Forged gold crossguard & pommel
        drawLine(
            color = ForgedGold.copy(alpha = alpha),
            start = Offset(center.x - 19.dp.toPx(), hiltY),
            end = Offset(center.x + 19.dp.toPx(), hiltY),
            strokeWidth = 3.5.dp.toPx(),
            cap = StrokeCap.Round,
        )
        drawLine(
            color = Color(0xFF4A251A).copy(alpha = alpha),
            start = Offset(center.x, hiltY),
            end = Offset(center.x, hiltY + 24.dp.toPx()),
            strokeWidth = 4.5.dp.toPx(),
            cap = StrokeCap.Round,
        )
        drawCircle(
            color = ForgedGold.copy(alpha = alpha),
            radius = 5.dp.toPx(),
            center = Offset(center.x, hiltY + 26.dp.toPx()),
        )
    }
}
