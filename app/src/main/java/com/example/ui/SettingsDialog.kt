package com.example.ui

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.game.ProgressState
import com.example.game.QualityLevel
import com.example.ui.theme.ArterialCrimson
import com.example.ui.theme.ForgedGold
import com.example.ui.theme.IronBorder
import com.example.ui.theme.IronCharcoal
import com.example.ui.theme.IronObsidian
import com.example.ui.theme.LocalBaseDensity
import com.example.ui.theme.Oxblood
import com.example.ui.theme.ParchmentBright
import com.example.ui.theme.ParchmentDim
import com.example.ui.theme.ParchmentMuted
import kotlin.math.roundToInt

@Composable
fun SettingsDialog(
    progress: ProgressState,
    onSetGoreQuality: (QualityLevel) -> Unit,
    onSetEffectsQuality: (QualityLevel) -> Unit,
    onSetDetailsQuality: (QualityLevel) -> Unit,
    onApplyPreset: (QualityLevel) -> Unit,
    onSetUiScale: (Float) -> Unit,
    onToggleMute: () -> Unit,
    onDismiss: () -> Unit,
) {
    val stableDensity = LocalBaseDensity.current ?: LocalDensity.current
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        CompositionLocalProvider(LocalDensity provides stableDensity) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(IronObsidian.copy(alpha = 0.84f))
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                contentAlignment = Alignment.Center,
            ) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = IronCharcoal,
                border = BorderStroke(1.5.dp, ForgedGold.copy(alpha = 0.78f)),
                modifier = Modifier
                    .widthIn(max = 640.dp)
                    .fillMaxWidth()
                    .testTag("settings_dialog"),
            ) {
                Column(
                    modifier = Modifier
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 20.dp, vertical = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    // Header
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Default.Settings,
                                contentDescription = null,
                                tint = ForgedGold,
                                modifier = Modifier.size(22.dp),
                            )
                            Text(
                                text = stringResource(R.string.action_settings),
                                style = MaterialTheme.typography.headlineSmall.copy(letterSpacing = 2.4.sp),
                                color = ForgedGold,
                            )
                        }

                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.testTag("settings_close_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = stringResource(R.string.cd_back),
                                tint = ParchmentMuted,
                            )
                        }
                    }

                    HorizontalDivider(color = IronBorder)

                    // Quick Preset Strip
                    val activePreset = if (
                        progress.goreQuality == progress.effectsQuality &&
                        progress.effectsQuality == progress.detailsQuality
                    ) {
                        progress.goreQuality
                    } else {
                        null
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Default.Speed,
                                contentDescription = null,
                                tint = ForgedGold,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = "QUICK PRESET",
                                style = MaterialTheme.typography.labelMedium.copy(letterSpacing = 1.4.sp),
                                color = ParchmentBright,
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            for (level in QualityLevel.entries) {
                                val selected = activePreset == level
                                Surface(
                                    onClick = { onApplyPreset(level) },
                                    shape = RoundedCornerShape(6.dp),
                                    color = if (selected) ForgedGold.copy(alpha = 0.22f) else IronObsidian.copy(alpha = 0.72f),
                                    border = BorderStroke(
                                        width = if (selected) 1.5.dp else 1.dp,
                                        color = if (selected) ForgedGold else IronBorder,
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("settings_preset_${level.name.lowercase()}"),
                                ) {
                                    Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 4.dp)) {
                                        Text(
                                            text = level.label,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (selected) ForgedGold else ParchmentMuted,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                            }
                        }
                    }

                    HorizontalDivider(color = IronBorder.copy(alpha = 0.7f))

                    // Gore
                    QualitySettingSection(
                        title = "GORE",
                        subtitle = goreDescription(progress.goreQuality),
                        icon = Icons.Default.WaterDrop,
                        accent = ArterialCrimson,
                        selectedLevel = progress.goreQuality,
                        onSelect = onSetGoreQuality,
                        tagPrefix = "settings_gore",
                    )

                    // Effects
                    QualitySettingSection(
                        title = "EFFECTS",
                        subtitle = effectsDescription(progress.effectsQuality),
                        icon = Icons.Default.AutoAwesome,
                        accent = ForgedGold,
                        selectedLevel = progress.effectsQuality,
                        onSelect = onSetEffectsQuality,
                        tagPrefix = "settings_effects",
                    )

                    // Details
                    QualitySettingSection(
                        title = "DETAILS",
                        subtitle = detailsDescription(progress.detailsQuality),
                        icon = Icons.Default.Layers,
                        accent = ForgedGold,
                        selectedLevel = progress.detailsQuality,
                        onSelect = onSetDetailsQuality,
                        tagPrefix = "settings_details",
                    )

                    HorizontalDivider(color = IronBorder.copy(alpha = 0.7f))

                    // UI Scale Slider (25% - 200%, default 75%)
                    UiScaleSettingSection(
                        uiScale = progress.uiScale,
                        onSetUiScale = onSetUiScale,
                    )

                    HorizontalDivider(color = IronBorder.copy(alpha = 0.7f))

                    // Audio & Done Footer
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Surface(
                            onClick = onToggleMute,
                            shape = RoundedCornerShape(6.dp),
                            color = IronObsidian.copy(alpha = 0.85f),
                            border = BorderStroke(
                                width = 1.dp,
                                color = if (progress.muted) IronBorder else ForgedGold.copy(alpha = 0.65f),
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("settings_audio_toggle"),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center,
                                modifier = Modifier.padding(horizontal = 12.dp),
                            ) {
                                Icon(
                                    imageVector = if (progress.muted) Icons.Default.VolumeOff else Icons.Default.VolumeUp,
                                    contentDescription = stringResource(R.string.cd_audio_toggle),
                                    tint = if (progress.muted) ParchmentDim else ForgedGold,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = if (progress.muted) "AUDIO: MUTED" else "AUDIO: ON",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (progress.muted) ParchmentMuted else ParchmentBright,
                                    maxLines = 1,
                                )
                            }
                        }

                        Button(
                            onClick = onDismiss,
                            shape = RoundedCornerShape(6.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Oxblood,
                                contentColor = ParchmentBright,
                            ),
                            border = BorderStroke(1.25.dp, ForgedGold),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("settings_done_button"),
                        ) {
                            Text(
                                text = "DONE",
                                style = MaterialTheme.typography.labelLarge.copy(letterSpacing = 1.8.sp),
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
private fun UiScaleSettingSection(
    uiScale: Float,
    onSetUiScale: (Float) -> Unit,
) {
    val clamped = uiScale.coerceIn(0.25f, 2.0f)
    val percent = (clamped * 100f).roundToInt()
    val isDefault = percent == 75
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(
                    imageVector = Icons.Default.AspectRatio,
                    contentDescription = null,
                    tint = ForgedGold,
                    modifier = Modifier.size(17.dp),
                )
                Text(
                    text = "UI SCALE",
                    style = MaterialTheme.typography.labelLarge.copy(letterSpacing = 1.4.sp),
                    color = ParchmentBright,
                )
                Text(
                    text = "Default 75%",
                    style = MaterialTheme.typography.labelSmall,
                    color = ParchmentDim,
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Surface(
                    shape = RoundedCornerShape(5.dp),
                    color = IronObsidian.copy(alpha = 0.85f),
                    border = BorderStroke(1.dp, ForgedGold.copy(alpha = 0.65f)),
                    modifier = Modifier.testTag("settings_ui_scale_value"),
                ) {
                    Text(
                        text = "$percent%",
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.8.sp,
                        ),
                        color = ForgedGold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                }
                if (!isDefault) {
                    IconButton(
                        onClick = { onSetUiScale(0.75f) },
                        modifier = Modifier.testTag("settings_ui_scale_reset"),
                    ) {
                        Icon(
                            imageVector = Icons.Default.RestartAlt,
                            contentDescription = "Reset UI scale to 75%",
                            tint = ForgedGold,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
        }

        Slider(
            value = clamped,
            onValueChange = onSetUiScale,
            valueRange = 0.25f..2.0f,
            steps = 34,
            colors = SliderDefaults.colors(
                thumbColor = ForgedGold,
                activeTrackColor = ForgedGold,
                inactiveTrackColor = IronBorder,
                activeTickColor = Color.Transparent,
                inactiveTickColor = Color.Transparent,
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("settings_ui_scale_slider"),
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text("25%", style = MaterialTheme.typography.labelSmall, color = ParchmentDim)
            Text("75%", style = MaterialTheme.typography.labelSmall, color = ForgedGold.copy(alpha = 0.8f))
            Text("200%", style = MaterialTheme.typography.labelSmall, color = ParchmentDim)
        }
    }
}

@Composable
private fun QualitySettingSection(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accent: Color,
    selectedLevel: QualityLevel,
    onSelect: (QualityLevel) -> Unit,
    tagPrefix: String,
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(17.dp),
                )
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelLarge.copy(letterSpacing = 1.4.sp),
                    color = ParchmentBright,
                )
            }
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = ParchmentDim,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            for (level in QualityLevel.entries) {
                val selected = level == selectedLevel
                Surface(
                    onClick = { onSelect(level) },
                    shape = RoundedCornerShape(6.dp),
                    color = if (selected) Oxblood.copy(alpha = 0.88f) else IronObsidian.copy(alpha = 0.72f),
                    border = BorderStroke(
                        width = if (selected) 1.5.dp else 1.dp,
                        color = if (selected) accent else IronBorder,
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("${tagPrefix}_${level.name.lowercase()}"),
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.padding(horizontal = 4.dp),
                    ) {
                        Text(
                            text = level.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (selected) ParchmentBright else ParchmentMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

private fun goreDescription(level: QualityLevel): String = when (level) {
    QualityLevel.NONE -> "No blood, wounds, or splatters"
    QualityLevel.LOW -> "Light droplets, minimal decals"
    QualityLevel.MEDIUM -> "Balanced blood & floor splatters"
    QualityLevel.HIGH -> "Full sprays, wounds & decals"
    QualityLevel.ULTRA_HIGH -> "Maximum carnage, chunks & lens drops"
}

private fun effectsDescription(level: QualityLevel): String = when (level) {
    QualityLevel.NONE -> "No sparks, trails, embers, or shake"
    QualityLevel.LOW -> "Light clash sparks only"
    QualityLevel.MEDIUM -> "Sparks, dust & short swing trails"
    QualityLevel.HIGH -> "Full sparks, shock rings & embers"
    QualityLevel.ULTRA_HIGH -> "Dense sparks, long trails & heavy shake"
}

private fun detailsDescription(level: QualityLevel): String = when (level) {
    QualityLevel.NONE -> "Bare backdrop & mud floor (max FPS)"
    QualityLevel.LOW -> "Mountains & fences, no crowd or props"
    QualityLevel.MEDIUM -> "Royal box, light stands & terrain"
    QualityLevel.HIGH -> "Full grandstands, crowd & flora"
    QualityLevel.ULTRA_HIGH -> "Dense crowd, pebbles, capes & flora"
}
