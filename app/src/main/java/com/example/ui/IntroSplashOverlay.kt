package com.example.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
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
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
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
import kotlin.math.roundToInt

@Composable
fun IntroSplashOverlay(
    onBeginFadeOut: () -> Unit,
    onFinished: () -> Unit,
) {
    val containerAlpha = remember { Animatable(1f) }
    val logoAppear = remember { Animatable(0f) }
    val splitProgress = remember { Animatable(0f) }
    val textAppear = remember { Animatable(0f) }
    val shimmer = remember { Animatable(0f) }
    val loadingProgress = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(Unit) {
        // Wait for 2 rendered frames so Android window transition finishes before animating
        withFrameNanos { }
        withFrameNanos { }
        delay(120)

        // 1. Forged emblem appears in the center while bar begins climbing
        val logoJob = launch {
            logoAppear.animateTo(1f, tween(durationMillis = 360, easing = FastOutSlowInEasing))
        }
        val loadStage1 = launch {
            loadingProgress.animateTo(0.28f, tween(durationMillis = 460, easing = FastOutSlowInEasing))
        }
        logoJob.join()
        loadStage1.join()

        // Pre-warm the detailed medieval crowd sprite atlas, blood splatter atlas & 1,000-cheat catalog during stage 2
        BackgroundCrowdRenderer.prewarm()
        GoreRenderer.prewarm()
        CheatCatalog.all

        // 2. Simultaneously slide Logo to the LEFT & "made by Kyash" to the RIGHT as bar fills
        val slideLogoJob = launch {
            splitProgress.animateTo(1f, tween(durationMillis = 820, easing = FastOutSlowInEasing))
        }
        val textFadeJob = launch {
            delay(100)
            textAppear.animateTo(1f, tween(durationMillis = 640, easing = FastOutSlowInEasing))
        }
        val loadStage2 = launch {
            loadingProgress.animateTo(0.76f, tween(durationMillis = 820, easing = FastOutSlowInEasing))
        }
        slideLogoJob.join()
        textFadeJob.join()
        loadStage2.join()

        // 3. Final molten forge shimmer & complete loading bar to 100%
        val shimmerJob = launch {
            shimmer.animateTo(1f, tween(durationMillis = 720, easing = LinearEasing))
        }
        val loadStage3 = launch {
            loadingProgress.animateTo(1f, tween(durationMillis = 640, easing = FastOutSlowInEasing))
        }
        shimmerJob.join()
        loadStage3.join()
        delay(180)

        // 4. Mount main menu underneath & smoothly fade out splash
        onBeginFadeOut()
        containerAlpha.animateTo(0f, tween(durationMillis = 680, easing = FastOutSlowInEasing))
        onFinished()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .alpha(containerAlpha.value)
            .background(
                Brush.radialGradient(
                    colors = listOf(
                        Color(0xFF281210),
                        Color(0xFF15100F),
                        IronObsidian,
                    ),
                ),
            )
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
            ) {
                scope.launch {
                    loadingProgress.animateTo(1f, tween(durationMillis = 120))
                    onBeginFadeOut()
                    containerAlpha.animateTo(0f, tween(durationMillis = 260))
                    onFinished()
                }
            }
            .statusBarsPadding()
            .navigationBarsPadding()
            .testTag("intro_splash_overlay"),
    ) {
        val split = splitProgress.value
        val goldBrush = Brush.linearGradient(
            colors = listOf(
                Color(0xFFFFE59E),
                ForgedGold,
                Color(0xFFB8842E),
                Color(0xFFFFF0B8),
            ),
            start = Offset(shimmer.value * 240f, 0f),
            end = Offset(220f + shimmer.value * 240f, 120f),
        )

        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .align(Alignment.Center)
                .padding(horizontal = 24.dp)
                .offset(y = (-24).dp),
        ) {
            // Super cool "made by Kyash" sliding cleanly to the RIGHT
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .offset { IntOffset((split * 124.dp.toPx()).roundToInt(), 0) }
                    .alpha(textAppear.value)
                    .testTag("intro_splash_credit"),
            ) {
                Box(
                    modifier = Modifier
                        .width(3.dp)
                        .height(68.dp)
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(Color.Transparent, ForgedGold, ArterialCrimson, Color.Transparent),
                            ),
                            RoundedCornerShape(2.dp),
                        ),
                )
                Spacer(modifier = Modifier.width(16.dp))
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "MADE BY",
                        style = MaterialTheme.typography.labelSmall.copy(
                            letterSpacing = 4.5.sp,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            shadow = Shadow(
                                color = Color.Black,
                                offset = Offset(0f, 2f),
                                blurRadius = 6f,
                            ),
                        ),
                        color = ParchmentMuted,
                    )
                    Text(
                        text = "Kyash",
                        style = TextStyle(
                            fontFamily = CinzelFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 46.sp,
                            letterSpacing = 3.5.sp,
                            brush = goldBrush,
                            shadow = Shadow(
                                color = Color(0xFF060403),
                                offset = Offset(0f, 5f),
                                blurRadius = 16f,
                            ),
                        ),
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .width(54.dp)
                                .height(2.dp)
                                .background(
                                    Brush.horizontalGradient(listOf(ArterialCrimson, ForgedGold)),
                                ),
                        )
                        Text(
                            text = "IRONBOUND STUDIO",
                            style = MaterialTheme.typography.labelSmall.copy(
                                letterSpacing = 2.sp,
                                fontSize = 9.sp,
                            ),
                            color = ParchmentBright.copy(alpha = 0.72f),
                        )
                    }
                }
            }

            // Subtle forged ember & gold aura behind the emblem
            Box(
                modifier = Modifier
                    .offset { IntOffset((-split * 138.dp.toPx()).roundToInt(), 0) }
                    .scale(0.8f + 0.2f * logoAppear.value)
                    .alpha(logoAppear.value * 0.85f)
                    .size(168.dp)
                    .background(
                        Brush.radialGradient(
                            colors = listOf(
                                ArterialCrimson.copy(alpha = 0.34f),
                                ForgedGold.copy(alpha = 0.16f),
                                Color.Transparent,
                            ),
                        ),
                        shape = CircleShape,
                    ),
            )

            // Game Logo emblem sliding cleanly to the LEFT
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
                border = BorderStroke(2.8.dp, bezelBrush),
                shadowElevation = 20.dp,
                modifier = Modifier
                    .offset { IntOffset((-split * 138.dp.toPx()).roundToInt(), 0) }
                    .scale(0.76f + 0.24f * logoAppear.value)
                    .alpha(logoAppear.value)
                    .size(130.dp)
                    .testTag("intro_splash_logo"),
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(3.dp)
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
                }
            }
        }

        // Forged steel & crimson startup loading bar anchored cleanly along bottom center
        val progress = loadingProgress.value.coerceIn(0f, 1f)
        val pct = (progress * 100f).roundToInt()
        val stageText = when {
            progress < 0.28f -> "FORGING STEEL & ARMOR..."
            progress < 0.62f -> "ASSEMBLING TOURNAMENT CROWD..."
            progress < 0.96f -> "RAISING THE ARENA LISTS..."
            else -> "READY FOR COMBAT"
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(horizontal = 24.dp, vertical = 22.dp)
                .widthIn(min = 260.dp, max = 440.dp)
                .fillMaxWidth(0.54f)
                .testTag("intro_loading_bar"),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stageText,
                    style = MaterialTheme.typography.labelSmall.copy(
                        letterSpacing = 2.2.sp,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                    ),
                    color = ParchmentMuted,
                )
                Text(
                    text = "$pct%",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = CinzelFontFamily,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                    ),
                    color = ForgedGold,
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(16.dp),
            ) {
                val w = size.width
                val h = size.height
                val radius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
                val inset = 2.5.dp.toPx()

                // Recessed forged iron trough
                drawRoundRect(
                    color = Color(0xFF0C0908),
                    topLeft = Offset.Zero,
                    size = size,
                    cornerRadius = radius,
                )
                drawRoundRect(
                    color = ForgedGold.copy(alpha = 0.55f),
                    topLeft = Offset.Zero,
                    size = size,
                    cornerRadius = radius,
                    style = Stroke(width = 1.4.dp.toPx()),
                )

                // Active molten crimson-to-gold fill bar
                val fillMaxW = (w - inset * 2f).coerceAtLeast(1f)
                val fillW = fillMaxW * progress
                if (fillW > 2f) {
                    val innerR = CornerRadius(2.5.dp.toPx(), 2.5.dp.toPx())
                    drawRoundRect(
                        brush = Brush.horizontalGradient(
                            colors = listOf(
                                Oxblood,
                                ArterialCrimson,
                                Color(0xFFC85D2A),
                                ForgedGold,
                            ),
                            startX = inset,
                            endX = inset + fillMaxW,
                        ),
                        topLeft = Offset(inset, inset),
                        size = Size(fillW, h - inset * 2f),
                        cornerRadius = innerR,
                    )
                    // Specular steel bevel highlight along top edge of bar
                    drawRoundRect(
                        color = Color(0x45FFF5D6),
                        topLeft = Offset(inset + 1f, inset + 1f),
                        size = Size((fillW - 2f).coerceAtLeast(0f), (h - inset * 2f) * 0.36f),
                        cornerRadius = innerR,
                    )
                    // Glowing hot forge spark at tip
                    val tipX = (inset + fillW).coerceIn(inset, w - inset)
                    drawCircle(
                        color = Color(0x99FFE59E),
                        radius = h * 0.52f,
                        center = Offset(tipX, h * 0.5f),
                    )
                    drawCircle(
                        color = Color(0xFFFFF4D2),
                        radius = h * 0.24f,
                        center = Offset(tipX, h * 0.5f),
                    )
                }

                // Subtle armored gauge notch ticks at 25%, 50%, 75%
                for (q in 1..3) {
                    val tx = w * (q * 0.25f)
                    drawLine(
                        color = Color(0x880B0908),
                        start = Offset(tx, inset),
                        end = Offset(tx, h - inset),
                        strokeWidth = 1.4.dp.toPx(),
                    )
                }
            }
        }
    }
}
