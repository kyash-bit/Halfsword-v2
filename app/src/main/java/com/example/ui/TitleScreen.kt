package com.example.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material.icons.outlined.SportsMartialArts
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.game.ArmorTier
import com.example.game.ProgressState
import com.example.ui.theme.ArterialCrimson
import com.example.ui.theme.ForgedGold
import com.example.ui.theme.IronBorder
import com.example.ui.theme.IronCharcoal
import com.example.ui.theme.IronObsidian
import com.example.ui.theme.Oxblood
import com.example.ui.theme.ParchmentBright
import com.example.ui.theme.ParchmentDim
import com.example.ui.theme.ParchmentMuted

@Composable
fun TitleScreen(
    progress: ProgressState,
    onEnterLists: () -> Unit,
    onOpenArmory: () -> Unit,
    onToggleMute: () -> Unit,
) {
    var revealed by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { revealed = true }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(IronObsidian),
    ) {
        // Full-bleed atmospheric medieval duel artwork
        Image(
            painter = painterResource(id = R.drawable.img_title_hero_1798002480892),
            contentDescription = stringResource(R.string.cd_title_hero),
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )

        // Moody directional gradient scrims for crisp landscape contrast
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.horizontalGradient(
                        0.0f to IronObsidian.copy(alpha = 0.88f),
                        0.48f to IronObsidian.copy(alpha = 0.35f),
                        1.0f to IronObsidian.copy(alpha = 0.86f),
                    ),
                ),
        )

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0.0f to IronObsidian.copy(alpha = 0.55f),
                        0.5f to Color.Transparent,
                        1.0f to IronObsidian.copy(alpha = 0.82f),
                    ),
                ),
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 24.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            // Top bar: Endless level badge + mute toggle
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    shape = RoundedCornerShape(4.dp),
                    color = IronCharcoal.copy(alpha = 0.78f),
                    border = BorderStroke(1.dp, ForgedGold.copy(alpha = 0.45f)),
                ) {
                    val badgeText = if (progress.bestLevelCleared > 0) {
                        "ENDLESS LVL ${progress.highestLevelReached}  •  BEST ${progress.bestLevelCleared}"
                    } else {
                        "ENDLESS LVL ${progress.highestLevelReached}"
                    }
                    Text(
                        text = badgeText,
                        style = MaterialTheme.typography.labelSmall,
                        color = ForgedGold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    )
                }

                IconButton(
                    onClick = onToggleMute,
                    modifier = Modifier.testTag("title_audio_toggle"),
                ) {
                    Icon(
                        imageVector = if (progress.muted) Icons.Default.VolumeOff else Icons.Default.VolumeUp,
                        contentDescription = stringResource(R.string.cd_audio_toggle),
                        tint = if (progress.muted) ParchmentDim else ParchmentBright,
                        modifier = Modifier.size(22.dp),
                    )
                }
            }

            // Landscape split body: left emblem & stats, right action stack
            Row(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                AnimatedVisibility(
                    visible = revealed,
                    enter = fadeIn() + slideInVertically(
                        animationSpec = spring(stiffness = Spring.StiffnessLow),
                        initialOffsetY = { -it / 4 },
                    ),
                    modifier = Modifier.weight(1.1f),
                ) {
                    Column(
                        horizontalAlignment = Alignment.Start,
                        modifier = Modifier.padding(end = 24.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.widthIn(max = 260.dp),
                        ) {
                            HorizontalDivider(modifier = Modifier.weight(1f), color = ForgedGold.copy(alpha = 0.65f))
                            Icon(
                                imageVector = Icons.Default.Shield,
                                contentDescription = null,
                                tint = ForgedGold,
                                modifier = Modifier
                                    .padding(horizontal = 10.dp)
                                    .size(16.dp),
                            )
                            HorizontalDivider(modifier = Modifier.weight(1f), color = ForgedGold.copy(alpha = 0.65f))
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = stringResource(R.string.app_name).uppercase(),
                            style = MaterialTheme.typography.displayLarge.copy(
                                fontSize = 48.sp,
                                letterSpacing = 6.sp,
                            ),
                            color = ParchmentBright,
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = stringResource(R.string.title_subtitle),
                            style = MaterialTheme.typography.labelMedium.copy(letterSpacing = 2.6.sp),
                            color = ForgedGold,
                        )
                        Spacer(modifier = Modifier.height(18.dp))
                        Surface(
                            color = IronCharcoal.copy(alpha = 0.80f),
                            shape = RoundedCornerShape(6.dp),
                            border = BorderStroke(1.dp, IronBorder),
                            modifier = Modifier.widthIn(max = 360.dp).fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                StatBlock(label = "VICTORIES", value = progress.totalVictories.toString())
                                Box(
                                    modifier = Modifier
                                        .size(1.dp, 26.dp)
                                        .background(IronBorder),
                                )
                                StatBlock(label = "BEST STREAK", value = progress.bestStreak.toString())
                                Box(
                                    modifier = Modifier
                                        .size(1.dp, 26.dp)
                                        .background(IronBorder),
                                )
                                StatBlock(label = "ARMED WITH", value = progress.selectedWeapon.displayName.substringBefore(" "))
                            }
                        }
                    }
                }

                AnimatedVisibility(
                    visible = revealed,
                    enter = fadeIn() + slideInVertically(
                        animationSpec = spring(stiffness = Spring.StiffnessLow),
                        initialOffsetY = { it / 3 },
                    ),
                    modifier = Modifier.weight(0.85f),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 320.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Button(
                            onClick = onEnterLists,
                            shape = RoundedCornerShape(4.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Oxblood,
                                contentColor = ParchmentBright,
                            ),
                            border = BorderStroke(1.5.dp, ForgedGold.copy(alpha = 0.78f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(54.dp)
                                .testTag("enter_lists_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.SportsMartialArts,
                                contentDescription = null,
                                tint = ForgedGold,
                                modifier = Modifier.size(20.dp),
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = stringResource(R.string.action_enter_lists),
                                style = MaterialTheme.typography.labelLarge,
                            )
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        OutlinedButton(
                            onClick = onOpenArmory,
                            shape = RoundedCornerShape(4.dp),
                            border = BorderStroke(1.dp, ForgedGold.copy(alpha = 0.55f)),
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = IronCharcoal.copy(alpha = 0.78f),
                                contentColor = ParchmentBright,
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("open_armory_button"),
                        ) {
                            Text(
                                text = stringResource(R.string.action_armory),
                                style = MaterialTheme.typography.labelLarge.copy(letterSpacing = 2.2.sp),
                                color = ForgedGold,
                            )
                        }

                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = "Drag to swing • Double-tap thrust • Half-Sword for plate gaps",
                            style = MaterialTheme.typography.labelSmall,
                            color = ParchmentMuted.copy(alpha = 0.85f),
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StatBlock(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium,
            color = ParchmentBright,
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = ParchmentDim,
        )
    }
}
