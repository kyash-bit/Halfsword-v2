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

        // Moody top & bottom gradient scrims so typography cuts cleanly through mist
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0.0f to IronObsidian.copy(alpha = 0.88f),
                        0.32f to IronObsidian.copy(alpha = 0.25f),
                        0.58f to IronObsidian.copy(alpha = 0.42f),
                        0.82f to IronObsidian.copy(alpha = 0.88f),
                        1.0f to IronObsidian.copy(alpha = 0.96f),
                    ),
                ),
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 24.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            // Top bar: mute toggle & subtle crest caption
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    shape = RoundedCornerShape(4.dp),
                    color = IronCharcoal.copy(alpha = 0.72f),
                    border = BorderStroke(1.dp, IronBorder),
                ) {
                    Text(
                        text = "TIER ${progress.highestUnlockedTier + 1} / ${ArmorTier.entries.size}",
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

            // Engraved Hero Title Block
            AnimatedVisibility(
                visible = revealed,
                enter = fadeIn() + slideInVertically(
                    animationSpec = spring(stiffness = Spring.StiffnessLow),
                    initialOffsetY = { -it / 4 },
                ),
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.padding(top = 8.dp),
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
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = stringResource(R.string.app_name).uppercase(),
                        style = MaterialTheme.typography.displayLarge.copy(
                            fontSize = 46.sp,
                            letterSpacing = 6.sp,
                        ),
                        color = ParchmentBright,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = stringResource(R.string.title_subtitle),
                        style = MaterialTheme.typography.labelMedium.copy(letterSpacing = 2.6.sp),
                        color = ForgedGold,
                        textAlign = TextAlign.Center,
                    )
                }
            }

            Spacer(modifier = Modifier.weight(1f))

            // Bottom Action & Record Stack
            AnimatedVisibility(
                visible = revealed,
                enter = fadeIn() + slideInVertically(
                    animationSpec = spring(stiffness = Spring.StiffnessLow),
                    initialOffsetY = { it / 3 },
                ),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 420.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    // Compact loadout preview chip row
                    Surface(
                        color = IronCharcoal.copy(alpha = 0.80f),
                        shape = RoundedCornerShape(6.dp),
                        border = BorderStroke(1.dp, IronBorder),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp),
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

                    Spacer(modifier = Modifier.height(16.dp))

                    // Primary CTA: Enter the Lists (Tournament Ladder)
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
                            .height(56.dp)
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

                    // Secondary CTA: Armory & Tier Selection
                    OutlinedButton(
                        onClick = onOpenArmory,
                        shape = RoundedCornerShape(4.dp),
                        border = BorderStroke(1.dp, ForgedGold.copy(alpha = 0.55f)),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = IronCharcoal.copy(alpha = 0.76f),
                            contentColor = ParchmentBright,
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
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
                        text = "Drag the arena to swing  •  Double-tap to thrust  •  Toggle Half-Sword for armor gaps",
                        style = MaterialTheme.typography.labelSmall,
                        color = ParchmentMuted.copy(alpha = 0.85f),
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 8.dp),
                    )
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
