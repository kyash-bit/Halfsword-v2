package com.example.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Paid
import androidx.compose.material.icons.filled.Settings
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
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.game.ArenaRenderer
import com.example.game.CheatEntry
import com.example.game.CheatState
import com.example.game.CombatSound
import com.example.game.PhysicsEngine
import com.example.game.ProgressState
import com.example.game.QualityLevel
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
    cheats: CheatState,
    onEnterLists: () -> Unit,
    onOpenArmory: () -> Unit,
    onOpenMultiplayer: () -> Unit,
    onToggleMute: () -> Unit,
    onUnlockCheats: (String) -> Boolean,
    onLockCheats: () -> Unit,
    onActivateCheat: (CheatEntry) -> String?,
    onClearAllCheats: () -> Unit,
    settingsActions: SettingsActions,
    onDispatchDemoSounds: (List<CombatSound>) -> Unit = {},
) {
    var revealed by remember { mutableStateOf(false) }
    var showCheatsDialog by remember { mutableStateOf(false) }
    var showSettingsDialog by remember { mutableStateOf(false) }
    val modalOpen = showCheatsDialog || showSettingsDialog
    val demoEngine = remember { PhysicsEngine().apply { startDemoDuel() } }
    val demoRenderer = remember { ArenaRenderer() }
    var frameCount by remember { mutableLongStateOf(0L) }
    var frameTimeSec by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(Unit) {
        revealed = true
    }

    LaunchedEffect(progress.goreQuality, progress.effectsQuality, progress.detailsQuality, progress.performanceEnhancer) {
        demoEngine.applyQualitySettings(
            gore = progress.goreQuality,
            effects = progress.effectsQuality,
            details = progress.detailsQuality,
            enhancer = progress.performanceEnhancer,
        )
    }

    val lowDemoMode = progress.performanceEnhancer || progress.detailsQuality <= QualityLevel.LOW
    val titleScrimBrush = remember {
        Brush.verticalGradient(
            0.0f to IronObsidian.copy(alpha = 0.80f),
            0.28f to IronObsidian.copy(alpha = 0.24f),
            0.68f to Color.Transparent,
            0.82f to IronObsidian.copy(alpha = 0.56f),
            1.0f to IronObsidian.copy(alpha = 0.92f),
        )
    }

    LaunchedEffect(modalOpen, lowDemoMode) {
        if (modalOpen) {
            demoEngine.drainSoundQueue()
            return@LaunchedEffect
        }
        val stepIntervalNs = if (lowDemoMode) 40_000_000L else 30_000_000L
        var lastStepNanos = 0L
        while (true) {
            withFrameNanos { nanos ->
                if (lastStepNanos == 0L) {
                    lastStepNanos = nanos
                } else {
                    val elapsed = nanos - lastStepNanos
                    if (elapsed >= stepIntervalNs) {
                        val dt = (elapsed / 1_000_000_000.0).toFloat().coerceIn(0f, 0.05f)
                        frameTimeSec += dt
                        demoEngine.stepDemoFrame(dt)
                        val sounds = demoEngine.drainSoundQueue()
                        if (sounds.isNotEmpty()) {
                            onDispatchDemoSounds(sounds)
                        }
                        frameCount++
                        lastStepNanos = nanos
                    }
                }
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(IronObsidian),
    ) {
        if (!modalOpen) {
            // Live coded 3D perspective arena with 2 autonomous AI knights fighting in real time
            Canvas(modifier = Modifier.fillMaxSize()) {
                val _tick = frameCount
                with(demoRenderer) {
                    renderScene(demoEngine, frameTimeSec + (_tick * 0f))
                }
            }

            // Open-center atmospheric scrims: keep the live sword fight crystal clear in the middle
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(titleScrimBrush),
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 20.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            // Top bar: Live Duel badge + Title Crest + Utility controls (scrolls cleanly when squeezed)
            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                val topBarMaxWidth = maxWidth
                val isCompactTop = topBarMaxWidth < 740.dp
                val leftBadges: @Composable () -> Unit = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                    ) {
                        LiveArenaBadge(paused = modalOpen)

                        Surface(
                            shape = RoundedCornerShape(4.dp),
                            color = IronObsidian.copy(alpha = 0.72f),
                            border = BorderStroke(1.dp, ForgedGold.copy(alpha = 0.45f)),
                        ) {
                        val badgeText = if (progress.bestLevelCleared > 0) {
                            "LVL ${progress.highestLevelReached} • BEST ${progress.bestLevelCleared}"
                        } else {
                            "LVL ${progress.highestLevelReached}"
                        }
                        Text(
                            text = badgeText,
                            style = MaterialTheme.typography.labelSmall,
                            color = ForgedGold,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                        )
                    }

                    Surface(
                        shape = RoundedCornerShape(4.dp),
                        color = IronObsidian.copy(alpha = 0.80f),
                        border = BorderStroke(1.dp, ForgedGold.copy(alpha = 0.75f)),
                        modifier = Modifier.testTag("title_gold_badge"),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Default.Paid,
                                contentDescription = "Gold coins",
                                tint = ForgedGold,
                                modifier = Modifier.size(13.dp),
                            )
                            Text(
                                text = "${progress.gold} G",
                                style = MaterialTheme.typography.labelSmall,
                                color = ForgedGold,
                            )
                        }
                    }
                }
                }
                val titleCrest: @Composable () -> Unit = {
                    androidx.compose.animation.AnimatedVisibility(
                        visible = revealed,
                        enter = fadeIn() + slideInVertically(
                            animationSpec = spring(stiffness = Spring.StiffnessLow),
                            initialOffsetY = { -it / 3 },
                        ),
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.width(210.dp),
                            ) {
                                HorizontalDivider(
                                    modifier = Modifier.weight(1f),
                                    color = ForgedGold.copy(alpha = 0.75f),
                                )
                                Icon(
                                    imageVector = Icons.Default.Shield,
                                    contentDescription = null,
                                    tint = ForgedGold,
                                    modifier = Modifier
                                        .padding(horizontal = 8.dp)
                                        .size(14.dp),
                                )
                                HorizontalDivider(
                                    modifier = Modifier.weight(1f),
                                    color = ForgedGold.copy(alpha = 0.75f),
                                )
                            }
                            Text(
                                text = stringResource(R.string.app_name).uppercase(),
                                style = MaterialTheme.typography.displayLarge.copy(
                                    fontSize = if (isCompactTop) 34.sp else 44.sp,
                                    letterSpacing = if (isCompactTop) 6.sp else 8.sp,
                                    shadow = Shadow(
                                        color = Color(0xFF090706),
                                        offset = Offset(0f, 5f),
                                        blurRadius = 14f,
                                    ),
                                ),
                                color = ParchmentBright,
                                textAlign = TextAlign.Center,
                                maxLines = 1,
                                softWrap = false,
                            )
                            Text(
                                text = stringResource(R.string.title_subtitle),
                                style = MaterialTheme.typography.labelSmall.copy(
                                    letterSpacing = 2.8.sp,
                                    shadow = Shadow(
                                        color = Color(0xFF090706),
                                        offset = Offset(0f, 2f),
                                        blurRadius = 8f,
                                    ),
                                ),
                                color = ForgedGold,
                                textAlign = TextAlign.Center,
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                    }
                }
                val rightUtilities: @Composable () -> Unit = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                    ) {
                    Surface(
                        onClick = { showCheatsDialog = true },
                        shape = RoundedCornerShape(6.dp),
                        color = if (cheats.anyCombatActive) Oxblood.copy(alpha = 0.88f) else IronObsidian.copy(alpha = 0.78f),
                        border = BorderStroke(
                            width = 1.dp,
                            color = if (cheats.unlocked) ForgedGold else IronBorder,
                        ),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("title_cheats_button"),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                            modifier = Modifier.padding(horizontal = 12.dp),
                        ) {
                            Icon(
                                imageVector = if (cheats.unlocked) Icons.Default.LockOpen else Icons.Default.Lock,
                                contentDescription = "Cheats",
                                tint = if (cheats.unlocked) ForgedGold else ParchmentMuted,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = "CHEATS",
                                style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.2.sp),
                                color = if (cheats.unlocked) ForgedGold else ParchmentBright,
                            )
                        }
                    }

                    Surface(
                        onClick = { showSettingsDialog = true },
                        shape = RoundedCornerShape(6.dp),
                        color = IronObsidian.copy(alpha = 0.78f),
                        border = BorderStroke(1.dp, IronBorder),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("title_settings_button"),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                            modifier = Modifier.padding(horizontal = 12.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Default.Settings,
                                contentDescription = stringResource(R.string.cd_settings),
                                tint = ForgedGold,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = stringResource(R.string.action_settings),
                                style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.2.sp),
                                color = ParchmentBright,
                            )
                        }
                    }

                    Surface(
                        shape = CircleShape,
                        color = IronObsidian.copy(alpha = 0.72f),
                        border = BorderStroke(1.dp, IronBorder),
                    ) {
                        IconButton(
                            onClick = onToggleMute,
                            modifier = Modifier.testTag("title_audio_toggle"),
                        ) {
                            Icon(
                                imageVector = if (progress.muted) Icons.Default.VolumeOff else Icons.Default.VolumeUp,
                                contentDescription = stringResource(R.string.cd_audio_toggle),
                                tint = if (progress.muted) ParchmentDim else ParchmentBright,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                    }
                }

                if (isCompactTop) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Row(
                            modifier = Modifier
                                .horizontalScroll(rememberScrollState())
                                .widthIn(min = topBarMaxWidth),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            leftBadges()
                            Spacer(modifier = Modifier.width(12.dp))
                            rightUtilities()
                        }
                        titleCrest()
                    }
                } else {
                    Box(modifier = Modifier.fillMaxWidth()) {
                        Box(modifier = Modifier.align(Alignment.TopStart)) { leftBadges() }
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .padding(top = 4.dp),
                        ) { titleCrest() }
                        Box(modifier = Modifier.align(Alignment.TopEnd)) { rightUtilities() }
                    }
                }
            }

            // Bottom floating dock: leaves the live arena combat completely unobstructed above
            AnimatedVisibility(
                visible = revealed,
                enter = fadeIn() + slideInVertically(
                    animationSpec = spring(stiffness = Spring.StiffnessLow),
                    initialOffsetY = { it / 2 },
                ),
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier
                                .horizontalScroll(rememberScrollState())
                                .widthIn(min = maxWidth),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                        // Left compact fighter stats
                        Surface(
                            color = IronObsidian.copy(alpha = 0.80f),
                            shape = RoundedCornerShape(6.dp),
                            border = BorderStroke(1.dp, IronBorder),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp),
                                horizontalArrangement = Arrangement.spacedBy(18.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                StatBlock(label = "WINS", value = progress.totalVictories.toString())
                                Box(
                                    modifier = Modifier
                                        .size(1.dp, 24.dp)
                                        .background(IronBorder),
                                )
                                StatBlock(label = "STREAK", value = progress.bestStreak.toString())
                                Box(
                                    modifier = Modifier
                                        .size(1.dp, 24.dp)
                                        .background(IronBorder),
                                )
                                StatBlock(
                                    label = "LOADOUT",
                                    value = progress.selectedWeapon.displayName.substringBefore(" "),
                                )
                            }
                        }

                        Spacer(modifier = Modifier.width(12.dp))

                        // Right primary actions (Local button removed; scrolls cleanly if squeezed)
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            OutlinedButton(
                                onClick = onOpenArmory,
                                shape = RoundedCornerShape(6.dp),
                                border = BorderStroke(1.25.dp, ForgedGold.copy(alpha = 0.65f)),
                                colors = ButtonDefaults.outlinedButtonColors(
                                    containerColor = IronCharcoal.copy(alpha = 0.84f),
                                    contentColor = ParchmentBright,
                                ),
                                modifier = Modifier
                                    .height(50.dp)
                                    .testTag("open_armory_button"),
                            ) {
                                Text(
                                    text = stringResource(R.string.action_armory),
                                    style = MaterialTheme.typography.labelLarge.copy(letterSpacing = 1.6.sp),
                                    color = ForgedGold,
                                    maxLines = 1,
                                    softWrap = false,
                                    modifier = Modifier.padding(horizontal = 4.dp),
                                )
                            }

                            OutlinedButton(
                                onClick = onOpenMultiplayer,
                                shape = RoundedCornerShape(6.dp),
                                border = BorderStroke(1.25.dp, ForgedGold.copy(alpha = 0.78f)),
                                colors = ButtonDefaults.outlinedButtonColors(
                                    containerColor = IronObsidian.copy(alpha = 0.88f),
                                    contentColor = ParchmentBright,
                                ),
                                modifier = Modifier
                                    .height(50.dp)
                                    .testTag("title_multiplayer_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Groups,
                                    contentDescription = stringResource(R.string.cd_multiplayer),
                                    tint = ForgedGold,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(modifier = Modifier.width(5.dp))
                                Text(
                                    text = stringResource(R.string.action_multiplayer),
                                    style = MaterialTheme.typography.labelLarge.copy(letterSpacing = 1.2.sp),
                                    color = ParchmentBright,
                                    maxLines = 1,
                                    softWrap = false,
                                )
                            }

                            Button(
                                onClick = onEnterLists,
                                shape = RoundedCornerShape(6.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = Oxblood,
                                    contentColor = ParchmentBright,
                                ),
                                border = BorderStroke(1.75.dp, ForgedGold),
                                modifier = Modifier
                                    .height(50.dp)
                                    .testTag("enter_lists_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.SportsMartialArts,
                                    contentDescription = null,
                                    tint = ForgedGold,
                                    modifier = Modifier.size(19.dp),
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = stringResource(R.string.action_enter_lists),
                                    style = MaterialTheme.typography.labelLarge.copy(letterSpacing = 1.6.sp),
                                    maxLines = 1,
                                    softWrap = false,
                                    modifier = Modifier.padding(end = 4.dp),
                                )
                            }
                        }
                    }
                    }

                    Text(
                        text = "Drag to swing  •  Double-tap thrust  •  Half-Sword for plate gaps  •  Spam tap to stand when felled",
                        style = MaterialTheme.typography.labelSmall,
                        color = ParchmentMuted.copy(alpha = 0.82f),
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }

        if (showCheatsDialog) {
            CheatsDialog(
                cheats = cheats,
                inArena = false,
                onUnlock = onUnlockCheats,
                onLock = onLockCheats,
                onActivateCheat = onActivateCheat,
                onClearAll = onClearAllCheats,
                onDismiss = { showCheatsDialog = false },
            )
        }

        if (showSettingsDialog) {
            SettingsDialog(
                progress = progress,
                actions = settingsActions,
                onDismiss = { showSettingsDialog = false },
            )
        }
    }
}

@Composable
private fun LiveArenaBadge(paused: Boolean) {
    val dotAlpha = if (paused) {
        0.7f
    } else {
        val pulseTransition = rememberInfiniteTransition(label = "live_dot_pulse")
        pulseTransition.animateFloat(
            initialValue = 0.45f,
            targetValue = 1.0f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 700),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "live_dot_alpha",
        ).value
    }

    Surface(
        shape = RoundedCornerShape(4.dp),
        color = IronObsidian.copy(alpha = 0.78f),
        border = BorderStroke(1.dp, ArterialCrimson.copy(alpha = 0.75f)),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .background(ArterialCrimson.copy(alpha = dotAlpha), CircleShape),
            )
            Text(
                text = "LIVE ARENA",
                style = MaterialTheme.typography.labelSmall,
                color = ParchmentBright,
            )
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
