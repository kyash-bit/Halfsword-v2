package com.example.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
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
    val scope = rememberCoroutineScope()

    LaunchedEffect(Unit) {
        // Wait for 2 rendered frames so Android window transition finishes before sliding begins
        withFrameNanos { }
        withFrameNanos { }
        delay(220)

        // 1. Forged emblem appears in the center
        logoAppear.animateTo(1f, tween(durationMillis = 360, easing = FastOutSlowInEasing))
        delay(160)

        // 2. Simultaneously slide Logo to the LEFT & "made by Kyash" to the RIGHT
        val slideLogoJob = launch {
            splitProgress.animateTo(1f, tween(durationMillis = 820, easing = FastOutSlowInEasing))
        }
        val textFadeJob = launch {
            delay(100)
            textAppear.animateTo(1f, tween(durationMillis = 640, easing = FastOutSlowInEasing))
        }
        slideLogoJob.join()
        textFadeJob.join()

        // 3. Shimmer showcase hold
        shimmer.animateTo(1f, tween(durationMillis = 880, easing = LinearEasing))

        // 4. Mount main menu underneath & smoothly fade out splash
        onBeginFadeOut()
        containerAlpha.animateTo(0f, tween(durationMillis = 720, easing = FastOutSlowInEasing))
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
                    onBeginFadeOut()
                    containerAlpha.animateTo(0f, tween(durationMillis = 280))
                    onFinished()
                }
            }
            .testTag("intro_splash_overlay"),
        contentAlignment = Alignment.Center,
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
            modifier = Modifier.padding(horizontal = 24.dp),
        ) {
            // Super cool "made by Kyash" sliding cleanly to the RIGHT
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .offset { IntOffset((split * 116.dp.toPx()).roundToInt(), 0) }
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

            // Game Logo emblem sliding cleanly to the LEFT
            Surface(
                shape = CircleShape,
                color = Oxblood,
                border = BorderStroke(3.dp, ForgedGold),
                shadowElevation = 16.dp,
                modifier = Modifier
                    .offset { IntOffset((-split * 130.dp.toPx()).roundToInt(), 0) }
                    .scale(0.76f + 0.24f * logoAppear.value)
                    .alpha(logoAppear.value)
                    .size(112.dp)
                    .testTag("intro_splash_logo"),
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(4.dp)
                        .clip(CircleShape)
                        .background(IronObsidian),
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.ic_launcher_art_1798002478800),
                        contentDescription = "Ironbound Logo",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(CircleShape),
                    )
                }
            }
        }
    }
}
