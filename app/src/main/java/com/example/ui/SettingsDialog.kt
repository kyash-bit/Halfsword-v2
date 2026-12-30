package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.PauseCircleOutline
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.TipsAndUpdates
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material.icons.filled.Vibration
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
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

@Immutable
data class SettingsActions(
    val onSetGoreQuality: (QualityLevel) -> Unit,
    val onSetEffectsQuality: (QualityLevel) -> Unit,
    val onSetDetailsQuality: (QualityLevel) -> Unit,
    val onApplyPreset: (QualityLevel) -> Unit,
    val onSetPerformanceEnhancer: (Boolean) -> Unit,
    val onSetUiScale: (Float) -> Unit,
    val onToggleMute: () -> Unit,
    val onSetMasterVolume: (Float) -> Unit,
    val onSetVocalsEnabled: (Boolean) -> Unit,
    val onSetHapticsEnabled: (Boolean) -> Unit,
    val onSetScreenShake: (Float) -> Unit,
    val onSetHitStopEnabled: (Boolean) -> Unit,
    val onSetBladeSensitivity: (Float) -> Unit,
    val onSetLeftHandedControls: (Boolean) -> Unit,
    val onSetShowControlHints: (Boolean) -> Unit,
    val onSetShowCombatCallouts: (Boolean) -> Unit,
    val onTestSound: () -> Unit,
    val onResetDefaults: () -> Unit,
)

private enum class SettingsTab(
    val label: String,
    val icon: ImageVector,
    val tag: String,
) {
    GRAPHICS("GRAPHICS", Icons.Default.AutoAwesome, "settings_tab_graphics"),
    AUDIO("AUDIO", Icons.AutoMirrored.Filled.VolumeUp, "settings_tab_audio"),
    CONTROLS("CONTROLS", Icons.Default.SportsEsports, "settings_tab_controls"),
    DISPLAY("DISPLAY", Icons.Default.AspectRatio, "settings_tab_display"),
}

private val uiScalePresets = listOf(0.50f, 0.75f, 1.00f, 1.25f, 1.50f)

@Composable
fun SettingsDialog(
    progress: ProgressState,
    actions: SettingsActions,
    onDismiss: () -> Unit,
) {
    val baseDensity = LocalBaseDensity.current ?: LocalDensity.current
    val scaledDensity = remember(baseDensity.density, baseDensity.fontScale, progress.uiScale) {
        val factor = progress.uiScale.coerceIn(0.25f, 2.0f)
        Density(
            density = baseDensity.density * factor,
            fontScale = baseDensity.fontScale,
        )
    }
    var activeTab by remember { mutableStateOf(SettingsTab.GRAPHICS) }
    var showResetConfirm by remember { mutableStateOf(false) }

    val activePreset = if (
        progress.goreQuality == progress.effectsQuality &&
        progress.effectsQuality == progress.detailsQuality
    ) {
        progress.goreQuality
    } else {
        null
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        CompositionLocalProvider(LocalDensity provides scaledDensity) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(IronObsidian.copy(alpha = 0.86f))
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                contentAlignment = Alignment.Center,
            ) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = IronCharcoal,
                    border = BorderStroke(
                        width = 1.5.dp,
                        brush = Brush.verticalGradient(
                            colors = listOf(ForgedGold, IronBorder, ForgedGold.copy(alpha = 0.45f)),
                        ),
                    ),
                    modifier = Modifier
                        .widthIn(max = 760.dp)
                        .fillMaxWidth()
                        .shadow(22.dp, RoundedCornerShape(16.dp))
                        .testTag("settings_dialog"),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(Color(0xFF231C18), IronCharcoal, IronObsidian),
                                ),
                            )
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 20.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        // Sculpted Medallion Header
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(CircleShape)
                                        .background(Oxblood.copy(alpha = 0.85f))
                                        .border(1.25.dp, ForgedGold, CircleShape),
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Settings,
                                        contentDescription = null,
                                        tint = ForgedGold,
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                                Column {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        Text(
                                            text = stringResource(R.string.action_settings),
                                            style = MaterialTheme.typography.headlineSmall.copy(
                                                letterSpacing = 2.6.sp,
                                                fontWeight = FontWeight.Black,
                                            ),
                                            color = ForgedGold,
                                        )
                                        Surface(
                                            shape = RoundedCornerShape(5.dp),
                                            color = IronObsidian.copy(alpha = 0.85f),
                                            border = BorderStroke(1.dp, ForgedGold.copy(alpha = 0.55f)),
                                        ) {
                                            Text(
                                                text = activePreset?.label?.uppercase() ?: "CUSTOM",
                                                style = MaterialTheme.typography.labelSmall.copy(
                                                    letterSpacing = 1.1.sp,
                                                    fontWeight = FontWeight.Bold,
                                                ),
                                                color = if (activePreset != null) ForgedGold else ParchmentBright,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                            )
                                        }
                                    }
                                    Text(
                                        text = "Graphics, audio, touch response & display tuning",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = ParchmentDim,
                                    )
                                }
                            }

                            Surface(
                                shape = CircleShape,
                                color = IronObsidian.copy(alpha = 0.75f),
                                border = BorderStroke(1.dp, IronBorder),
                            ) {
                                IconButton(
                                    onClick = onDismiss,
                                    modifier = Modifier
                                        .size(48.dp)
                                        .testTag("settings_close_button"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Close,
                                        contentDescription = stringResource(R.string.cd_back),
                                        tint = ParchmentBright,
                                    )
                                }
                            }
                        }

                        // Segmented 4-tab forged-iron dock
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = IronObsidian.copy(alpha = 0.78f),
                            border = BorderStroke(1.dp, IronBorder),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState())
                                    .padding(4.dp),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                for (tab in SettingsTab.entries) {
                                    val selected = tab == activeTab
                                    Surface(
                                        onClick = { activeTab = tab },
                                        shape = RoundedCornerShape(7.dp),
                                        color = if (selected) Oxblood else Color.Transparent,
                                        border = if (selected) {
                                            BorderStroke(1.25.dp, ForgedGold.copy(alpha = 0.9f))
                                        } else {
                                            null
                                        },
                                        modifier = Modifier
                                            .widthIn(min = 122.dp)
                                            .height(48.dp)
                                            .testTag(tab.tag),
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.Center,
                                            modifier = Modifier.padding(horizontal = 14.dp),
                                        ) {
                                            Icon(
                                                imageVector = tab.icon,
                                                contentDescription = null,
                                                tint = if (selected) ForgedGold else ParchmentDim,
                                                modifier = Modifier.size(16.dp),
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(
                                                text = tab.label,
                                                style = MaterialTheme.typography.labelSmall.copy(
                                                    letterSpacing = 1.2.sp,
                                                    fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.Medium,
                                                ),
                                                color = if (selected) ParchmentBright else ParchmentMuted,
                                                maxLines = 1,
                                                softWrap = false,
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // Active tab framed content card
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = IronObsidian.copy(alpha = 0.44f),
                            border = BorderStroke(1.dp, IronBorder.copy(alpha = 0.65f)),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                            when (activeTab) {
                                SettingsTab.GRAPHICS -> GraphicsTabContent(
                                    progress = progress,
                                    activePreset = activePreset,
                                    actions = actions,
                                )
                                SettingsTab.AUDIO -> AudioTabContent(
                                    progress = progress,
                                    actions = actions,
                                )
                                SettingsTab.CONTROLS -> ControlsTabContent(
                                    progress = progress,
                                    actions = actions,
                                )
                                SettingsTab.DISPLAY -> DisplayTabContent(
                                    progress = progress,
                                    actions = actions,
                                )
                            }
                            }
                        }

                        // Footer (scrolls horizontally if squeezed at high UI scale)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            OutlinedButton(
                                onClick = { showResetConfirm = true },
                                shape = RoundedCornerShape(6.dp),
                                border = BorderStroke(1.dp, IronBorder),
                                modifier = Modifier
                                    .widthIn(min = 120.dp)
                                    .height(48.dp)
                                    .testTag("settings_reset_all_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Default.RestartAlt,
                                    contentDescription = null,
                                    tint = ParchmentMuted,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "DEFAULTS",
                                    style = MaterialTheme.typography.labelMedium.copy(letterSpacing = 1.sp),
                                    color = ParchmentMuted,
                                    maxLines = 1,
                                    softWrap = false,
                                )
                            }

                            Surface(
                                onClick = actions.onToggleMute,
                                shape = RoundedCornerShape(6.dp),
                                color = IronObsidian.copy(alpha = 0.85f),
                                border = BorderStroke(
                                    width = 1.dp,
                                    color = if (progress.muted) IronBorder else ForgedGold.copy(alpha = 0.65f),
                                ),
                                modifier = Modifier
                                    .widthIn(min = 148.dp)
                                    .height(48.dp)
                                    .testTag("settings_audio_toggle"),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center,
                                    modifier = Modifier.padding(horizontal = 12.dp),
                                ) {
                                    Icon(
                                        imageVector = if (progress.muted) {
                                            Icons.AutoMirrored.Filled.VolumeOff
                                        } else {
                                            Icons.AutoMirrored.Filled.VolumeUp
                                        },
                                        contentDescription = stringResource(R.string.cd_audio_toggle),
                                        tint = if (progress.muted) ParchmentDim else ForgedGold,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = if (progress.muted) "AUDIO: MUTED" else "AUDIO: ON (${(progress.masterVolume * 100f).roundToInt()}%)",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (progress.muted) ParchmentMuted else ParchmentBright,
                                        maxLines = 1,
                                        softWrap = false,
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
                                    .widthIn(min = 120.dp)
                                    .height(48.dp)
                                    .testTag("settings_done_button"),
                            ) {
                                Text(
                                    text = "DONE",
                                    style = MaterialTheme.typography.labelLarge.copy(letterSpacing = 1.8.sp),
                                    maxLines = 1,
                                    softWrap = false,
                                )
                            }
                        }
                    }
                }

                if (showResetConfirm) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(IronObsidian.copy(alpha = 0.72f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = IronCharcoal,
                            border = BorderStroke(1.5.dp, ArterialCrimson),
                            modifier = Modifier
                                .widthIn(max = 380.dp)
                                .fillMaxWidth()
                                .padding(horizontal = 24.dp),
                        ) {
                            Column(
                                modifier = Modifier.padding(18.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Text(
                                    text = "RESET SETTINGS?",
                                    style = MaterialTheme.typography.titleMedium.copy(letterSpacing = 1.6.sp),
                                    color = ForgedGold,
                                )
                                Text(
                                    text = "Restores all graphics, audio, control, and display preferences to defaults. Your gold, weapons, and progress stay safe.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = ParchmentMuted,
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    OutlinedButton(
                                        onClick = { showResetConfirm = false },
                                        shape = RoundedCornerShape(6.dp),
                                        border = BorderStroke(1.dp, IronBorder),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .testTag("settings_reset_cancel"),
                                    ) {
                                        Text("CANCEL", color = ParchmentMuted)
                                    }
                                    Button(
                                        onClick = {
                                            actions.onResetDefaults()
                                            showResetConfirm = false
                                        },
                                        shape = RoundedCornerShape(6.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = ArterialCrimson,
                                            contentColor = ParchmentBright,
                                        ),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .testTag("settings_reset_confirm"),
                                    ) {
                                        Text("RESET")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GraphicsTabContent(
    progress: ProgressState,
    activePreset: QualityLevel?,
    actions: SettingsActions,
) {
    SettingToggleRow(
        title = "PERFORMANCE ENHANCER",
        subtitle = if (progress.performanceEnhancer) {
            "Boost active: ultra-light blood, sparks, decals & no mist/embers"
        } else {
            "Cut heavy blood mist, lens drops, embers & outlines for higher FPS"
        },
        icon = Icons.Default.Bolt,
        accent = ForgedGold,
        checked = progress.performanceEnhancer,
        onCheckedChange = actions.onSetPerformanceEnhancer,
        tag = "settings_performance_enhancer_toggle",
    )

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
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            for (level in QualityLevel.entries) {
                val selected = activePreset == level
                Surface(
                    onClick = { actions.onApplyPreset(level) },
                    shape = RoundedCornerShape(6.dp),
                    color = if (selected) ForgedGold.copy(alpha = 0.22f) else IronObsidian.copy(alpha = 0.72f),
                    border = BorderStroke(
                        width = if (selected) 1.5.dp else 1.dp,
                        color = if (selected) ForgedGold else IronBorder,
                    ),
                    modifier = Modifier
                        .widthIn(min = 78.dp)
                        .height(48.dp)
                        .testTag("settings_preset_${level.name.lowercase()}"),
                ) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 10.dp)) {
                        Text(
                            text = level.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (selected) ForgedGold else ParchmentMuted,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                }
            }
        }
    }

    QualitySettingSection(
        title = "GORE",
        subtitle = goreDescription(progress.goreQuality),
        icon = Icons.Default.WaterDrop,
        accent = ArterialCrimson,
        selectedLevel = progress.goreQuality,
        onSelect = actions.onSetGoreQuality,
        tagPrefix = "settings_gore",
    )

    QualitySettingSection(
        title = "EFFECTS",
        subtitle = effectsDescription(progress.effectsQuality),
        icon = Icons.Default.AutoAwesome,
        accent = ForgedGold,
        selectedLevel = progress.effectsQuality,
        onSelect = actions.onSetEffectsQuality,
        tagPrefix = "settings_effects",
    )

    QualitySettingSection(
        title = "DETAILS",
        subtitle = detailsDescription(progress.detailsQuality),
        icon = Icons.Default.Layers,
        accent = ForgedGold,
        selectedLevel = progress.detailsQuality,
        onSelect = actions.onSetDetailsQuality,
        tagPrefix = "settings_details",
    )

    HorizontalDivider(color = IronBorder.copy(alpha = 0.55f))

    SettingSliderRow(
        title = "SCREEN SHAKE",
        subtitle = "Camera punch on heavy hits & parries",
        icon = Icons.Default.Vibration,
        accent = ForgedGold,
        value = progress.screenShake.coerceIn(0f, 1.5f),
        valueRange = 0f..1.5f,
        steps = 29,
        defaultValue = 1.0f,
        minLabel = "0%",
        defaultLabel = "100%",
        maxLabel = "150%",
        valueLabel = "${(progress.screenShake.coerceIn(0f, 1.5f) * 100f).roundToInt()}%",
        onValueChange = actions.onSetScreenShake,
        sliderTag = "settings_screen_shake_slider",
        resetTag = "settings_screen_shake_reset",
    )

    SettingToggleRow(
        title = "HIT-STOP FREEZE",
        subtitle = "Brief impact pause on solid blade strikes & parries",
        icon = Icons.Default.PauseCircleOutline,
        accent = ForgedGold,
        checked = progress.hitStopEnabled,
        onCheckedChange = actions.onSetHitStopEnabled,
        tag = "settings_hitstop_toggle",
    )
}

@Composable
private fun AudioTabContent(
    progress: ProgressState,
    actions: SettingsActions,
) {
    SettingToggleRow(
        title = "MASTER AUDIO",
        subtitle = if (progress.muted) "All sound effects are muted" else "Steel clashes, impacts & atmosphere active",
        icon = if (progress.muted) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
        accent = ForgedGold,
        checked = !progress.muted,
        onCheckedChange = { actions.onToggleMute() },
        tag = "settings_master_audio_switch",
    )

    SettingSliderRow(
        title = "MASTER VOLUME",
        subtitle = "Adjust overall combat audio loudness",
        icon = Icons.Default.GraphicEq,
        accent = ForgedGold,
        value = progress.masterVolume.coerceIn(0f, 1f),
        valueRange = 0f..1f,
        steps = 19,
        defaultValue = 1.0f,
        minLabel = "0%",
        defaultLabel = "100%",
        maxLabel = "100%",
        valueLabel = "${(progress.masterVolume.coerceIn(0f, 1f) * 100f).roundToInt()}%",
        onValueChange = actions.onSetMasterVolume,
        sliderTag = "settings_volume_slider",
        resetTag = "settings_volume_reset",
        trailingAction = {
            OutlinedButton(
                onClick = actions.onTestSound,
                shape = RoundedCornerShape(6.dp),
                border = BorderStroke(1.dp, ForgedGold.copy(alpha = 0.7f)),
                modifier = Modifier
                    .height(48.dp)
                    .testTag("settings_test_sound_button"),
            ) {
                Icon(
                    imageVector = Icons.Default.GraphicEq,
                    contentDescription = null,
                    tint = ForgedGold,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "TEST",
                    style = MaterialTheme.typography.labelMedium,
                    color = ForgedGold,
                )
            }
        },
    )

    HorizontalDivider(color = IronBorder.copy(alpha = 0.55f))

    SettingToggleRow(
        title = "IMPACT VOCALS",
        subtitle = "Knight groans, effort grunts & death rattles",
        icon = Icons.Default.RecordVoiceOver,
        accent = ArterialCrimson,
        checked = progress.vocalsEnabled,
        onCheckedChange = actions.onSetVocalsEnabled,
        tag = "settings_vocals_toggle",
    )

    SettingToggleRow(
        title = "HAPTICS & VIBRATION",
        subtitle = "Tactile buzz on steel clashes, kicks & heavy hits",
        icon = Icons.Default.Vibration,
        accent = ForgedGold,
        checked = progress.hapticsEnabled,
        onCheckedChange = actions.onSetHapticsEnabled,
        tag = "settings_haptics_toggle",
    )
}

@Composable
private fun ControlsTabContent(
    progress: ProgressState,
    actions: SettingsActions,
) {
    SettingSliderRow(
        title = "BLADE SENSITIVITY",
        subtitle = "Controls how fast your sword follows thumb drags",
        icon = Icons.Default.TouchApp,
        accent = ForgedGold,
        value = progress.bladeSensitivity.coerceIn(0.5f, 2.0f),
        valueRange = 0.5f..2.0f,
        steps = 29,
        defaultValue = 1.0f,
        minLabel = "50%",
        defaultLabel = "100%",
        maxLabel = "200%",
        valueLabel = "${(progress.bladeSensitivity.coerceIn(0.5f, 2.0f) * 100f).roundToInt()}%",
        onValueChange = actions.onSetBladeSensitivity,
        sliderTag = "settings_sensitivity_slider",
        resetTag = "settings_sensitivity_reset",
    )

    HorizontalDivider(color = IronBorder.copy(alpha = 0.55f))

    SettingToggleRow(
        title = "LEFT-HANDED LAYOUT",
        subtitle = "Moves footwork slider to the right and buttons to the left",
        icon = Icons.Default.SwapHoriz,
        accent = ForgedGold,
        checked = progress.leftHandedControls,
        onCheckedChange = actions.onSetLeftHandedControls,
        tag = "settings_left_handed_toggle",
    )

    SettingToggleRow(
        title = "SHOW CONTROL HINTS",
        subtitle = "Display drag & double-tap guidance at the start of bouts",
        icon = Icons.Default.TipsAndUpdates,
        accent = ForgedGold,
        checked = progress.showControlHints,
        onCheckedChange = actions.onSetShowControlHints,
        tag = "settings_hints_toggle",
    )
}

@Composable
private fun DisplayTabContent(
    progress: ProgressState,
    actions: SettingsActions,
) {
    UiScaleSettingSection(
        uiScale = progress.uiScale,
        onSetUiScale = actions.onSetUiScale,
    )

    HorizontalDivider(color = IronBorder.copy(alpha = 0.55f))

    SettingToggleRow(
        title = "COMBAT CALLOUTS",
        subtitle = "Show floating hit labels like PARRY, THRUST, and GAP CRIT",
        icon = Icons.Default.Subtitles,
        accent = ForgedGold,
        checked = progress.showCombatCallouts,
        onCheckedChange = actions.onSetShowCombatCallouts,
        tag = "settings_callouts_toggle",
    )
}

@Composable
private fun UiScaleSettingSection(
    uiScale: Float,
    onSetUiScale: (Float) -> Unit,
) {
    val clamped = uiScale.coerceIn(0.25f, 2.0f)
    val percent = (clamped * 100f).roundToInt()
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        SettingSliderRow(
            title = "UI SCALE",
            subtitle = "Scales menus & HUD live (Default 75%)",
            icon = Icons.Default.AspectRatio,
            accent = ForgedGold,
            value = clamped,
            valueRange = 0.25f..2.0f,
            steps = 34,
            defaultValue = 0.75f,
            minLabel = "25%",
            defaultLabel = "75%",
            maxLabel = "200%",
            valueLabel = "$percent%",
            onValueChange = onSetUiScale,
            sliderTag = "settings_ui_scale_slider",
            resetTag = "settings_ui_scale_reset",
            valueTag = "settings_ui_scale_value",
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            for (preset in uiScalePresets) {
                val pInt = (preset * 100f).roundToInt()
                val selected = percent == pInt
                Surface(
                    onClick = { onSetUiScale(preset) },
                    shape = RoundedCornerShape(6.dp),
                    color = if (selected) ForgedGold.copy(alpha = 0.22f) else IronObsidian.copy(alpha = 0.72f),
                    border = BorderStroke(
                        width = if (selected) 1.5.dp else 1.dp,
                        color = if (selected) ForgedGold else IronBorder,
                    ),
                    modifier = Modifier
                        .widthIn(min = 68.dp)
                        .height(48.dp)
                        .testTag("settings_ui_scale_preset_$pInt"),
                ) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 10.dp)) {
                        Text(
                            text = "$pInt%",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            ),
                            color = if (selected) ForgedGold else ParchmentMuted,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingSliderRow(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accent: Color,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    steps: Int,
    defaultValue: Float,
    minLabel: String,
    defaultLabel: String,
    maxLabel: String,
    valueLabel: String,
    onValueChange: (Float) -> Unit,
    sliderTag: String,
    resetTag: String,
    valueTag: String? = null,
    trailingAction: (@Composable () -> Unit)? = null,
) {
    val isDefault = kotlin.math.abs(value - defaultValue) < 0.02f
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f),
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(18.dp),
                )
                Column {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.labelLarge.copy(letterSpacing = 1.2.sp),
                        color = ParchmentBright,
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = ParchmentDim,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                if (trailingAction != null) {
                    trailingAction()
                }
                Surface(
                    shape = RoundedCornerShape(5.dp),
                    color = IronObsidian.copy(alpha = 0.85f),
                    border = BorderStroke(1.dp, accent.copy(alpha = 0.65f)),
                    modifier = if (valueTag != null) Modifier.testTag(valueTag) else Modifier,
                ) {
                    Text(
                        text = valueLabel,
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.8.sp,
                        ),
                        color = accent,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                }
                if (!isDefault) {
                    IconButton(
                        onClick = { onValueChange(defaultValue) },
                        modifier = Modifier.testTag(resetTag),
                    ) {
                        Icon(
                            imageVector = Icons.Default.RestartAlt,
                            contentDescription = "Reset $title",
                            tint = accent,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
        }

        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = valueRange,
            steps = steps,
            colors = SliderDefaults.colors(
                thumbColor = accent,
                activeTrackColor = accent,
                inactiveTrackColor = IronBorder,
                activeTickColor = Color.Transparent,
                inactiveTickColor = Color.Transparent,
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag(sliderTag),
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(minLabel, style = MaterialTheme.typography.labelSmall, color = ParchmentDim)
            Text(defaultLabel, style = MaterialTheme.typography.labelSmall, color = accent.copy(alpha = 0.8f))
            Text(maxLabel, style = MaterialTheme.typography.labelSmall, color = ParchmentDim)
        }
    }
}

@Composable
private fun SettingToggleRow(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accent: Color,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    tag: String,
) {
    Surface(
        onClick = { onCheckedChange(!checked) },
        shape = RoundedCornerShape(10.dp),
        color = IronObsidian.copy(alpha = 0.72f),
        border = BorderStroke(
            width = 1.dp,
            color = if (checked) accent.copy(alpha = 0.55f) else IronBorder.copy(alpha = 0.8f),
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag(tag),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 12.dp),
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (checked) accent.copy(alpha = 0.16f) else IronCharcoal)
                        .border(1.dp, if (checked) accent.copy(alpha = 0.5f) else IronBorder, RoundedCornerShape(8.dp)),
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = if (checked) accent else ParchmentDim,
                        modifier = Modifier.size(18.dp),
                    )
                }
                Column {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.labelLarge.copy(letterSpacing = 1.1.sp),
                        color = if (checked) ParchmentBright else ParchmentMuted,
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = ParchmentDim,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Switch(
                checked = checked,
                onCheckedChange = onCheckedChange,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = IronObsidian,
                    checkedTrackColor = accent,
                    uncheckedThumbColor = ParchmentMuted,
                    uncheckedTrackColor = IronCharcoal,
                    uncheckedBorderColor = IronBorder,
                ),
            )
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
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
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
                        .widthIn(min = 78.dp)
                        .height(48.dp)
                        .testTag("${tagPrefix}_${level.name.lowercase()}"),
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.padding(horizontal = 10.dp),
                    ) {
                        Text(
                            text = level.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (selected) ParchmentBright else ParchmentMuted,
                            maxLines = 1,
                            softWrap = false,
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
