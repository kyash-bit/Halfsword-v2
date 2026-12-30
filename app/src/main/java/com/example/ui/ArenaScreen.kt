package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Paid
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.SportsMartialArts
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import kotlinx.coroutines.delay
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.game.ArenaRenderer
import com.example.game.BoutOutcome
import com.example.game.CombatHudState
import com.example.game.DragonPhase
import com.example.game.GameViewModel
import com.example.game.GripMode
import com.example.game.LanMultiplayerViewModel
import com.example.ui.theme.ArterialCrimson
import com.example.ui.theme.BalanceAmber
import com.example.ui.theme.ForgedGold
import com.example.ui.theme.IronBorder
import com.example.ui.theme.IronCharcoal
import com.example.ui.theme.IronObsidian
import com.example.ui.theme.LocalBaseDensity
import com.example.ui.theme.Oxblood
import com.example.ui.theme.ParchmentBright
import com.example.ui.theme.ParchmentDim
import com.example.ui.theme.ParchmentMuted
import com.example.ui.theme.StaminaOlive
import com.example.ui.theme.VictoryEmerald
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlin.math.roundToInt

private data class BottomControlsUi(
    val visible: Boolean,
    val isLocalPvp: Boolean,
    val showDragHint: Boolean,
    val playerGrip: GripMode,
    val playerCanHalfSword: Boolean,
    val kickReady: Boolean,
    val playerGuard: Boolean,
    val enemyGrip: GripMode,
    val enemyCanHalfSword: Boolean,
    val enemyKickReady: Boolean,
    val enemyGuard: Boolean,
    val p1FallenAlive: Boolean,
    val p2FallenAlive: Boolean,
    val p1StandUpProgress: Float,
    val p2StandUpProgress: Float,
)

private data class OverlayModeUi(
    val boutOutcome: BoutOutcome,
    val isPaused: Boolean,
    val isLocalPvp: Boolean,
    val showStandUpSpam: Boolean,
)

@Composable
fun ArenaScreen(
    viewModel: GameViewModel,
    onExitToTitle: () -> Unit,
    onOpenArmory: () -> Unit,
    onMultiplayerRematch: () -> Unit = {},
    onMultiplayerExit: () -> Unit = {},
    onLocalSetupExit: () -> Unit = onExitToTitle,
    lanViewModel: LanMultiplayerViewModel? = null,
) {
    val hapticEvent by viewModel.hapticEvent.collectAsStateWithLifecycle()
    val renderer = remember { ArenaRenderer() }
    val density = LocalBaseDensity.current?.density ?: LocalDensity.current.density
    val haptics = LocalHapticFeedback.current
    var frameTimeSec by remember { mutableFloatStateOf(0f) }
    var showCheatsDialog by remember { mutableStateOf(false) }
    var showSettingsDialog by remember { mutableStateOf(false) }
    val modalOpen = showCheatsDialog || showSettingsDialog

    BackHandler {
        val hud = viewModel.hudState.value
        if (hud.boutOutcome != BoutOutcome.NONE) {
            when {
                hud.isMultiplayer -> onMultiplayerExit()
                hud.isLocalPvp -> onLocalSetupExit()
                else -> onExitToTitle()
            }
        } else {
            viewModel.togglePause()
        }
    }

    // Trigger Android haptic impulse on steel clashes, kicks, and heavy hits
    LaunchedEffect(hapticEvent) {
        if (hapticEvent > 0.05f) {
            if (viewModel.progress.value.hapticsEnabled) {
                val type = if (hapticEvent >= 0.55f) HapticFeedbackType.LongPress else HapticFeedbackType.TextHandleMove
                haptics.performHapticFeedback(type)
            }
            viewModel.clearHapticEvent()
        }
    }

    // Real-time 60fps simulation pump (paused while browsing Cheats/Settings so UI is effortless)
    LaunchedEffect(modalOpen) {
        if (modalOpen) return@LaunchedEffect
        var lastNanos = 0L
        while (true) {
            withFrameNanos { nanos ->
                if (lastNanos != 0L) {
                    val dt = ((nanos - lastNanos) / 1_000_000_000.0).toFloat()
                    frameTimeSec += dt.coerceIn(0f, 0.05f)
                    viewModel.tickFrame(dt)
                }
                lastNanos = nanos
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(IronObsidian),
    ) {
        if (!modalOpen) {
            ArenaCombatCanvas(
                viewModel = viewModel,
                renderer = renderer,
                density = density,
                getFrameTimeSec = { frameTimeSec },
            )
        }

        ArenaTopHud(viewModel = viewModel, lanViewModel = lanViewModel)

        ArenaBottomControls(
            viewModel = viewModel,
            modifier = Modifier.align(Alignment.BottomCenter),
        )

        ArenaOverlays(
            viewModel = viewModel,
            showCheatsDialog = showCheatsDialog,
            onShowCheatsDialog = { showCheatsDialog = it },
            showSettingsDialog = showSettingsDialog,
            onShowSettingsDialog = { showSettingsDialog = it },
            onOpenArmory = onOpenArmory,
            onExitToTitle = onExitToTitle,
            onMultiplayerRematch = onMultiplayerRematch,
            onMultiplayerExit = onMultiplayerExit,
            onLocalSetupExit = onLocalSetupExit,
        )
    }
}

@Composable
private fun ArenaTopHud(
    viewModel: GameViewModel,
    lanViewModel: LanMultiplayerViewModel? = null,
) {
    val hud by viewModel.hudState.collectAsStateWithLifecycle()
    val progress by viewModel.progress.collectAsStateWithLifecycle()
    val onToggleMute = remember(viewModel) { { viewModel.toggleMute() } }
    val onTogglePause = remember(viewModel) { { viewModel.togglePause() } }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 12.dp, vertical = 6.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            FighterVitalityPanel(
                name = hud.playerName,
                subtitle = "${hud.playerTierTitle} • ${hud.playerWeaponName}",
                hp = hud.playerHp,
                stamina = hud.playerStamina,
                balance = hud.playerBalance,
                bleeding = hud.playerBleeding,
                isPlayer = true,
                highlightLocal = hud.isLocalHost || hud.isLocalPvp,
                modifier = Modifier.weight(1f),
            )

            // Center pause/audio controls
            Row(
                modifier = Modifier.padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(
                    onClick = onToggleMute,
                    modifier = Modifier.testTag("arena_audio_toggle"),
                ) {
                    Icon(
                        imageVector = if (progress.muted) Icons.Default.VolumeOff else Icons.Default.VolumeUp,
                        contentDescription = stringResource(R.string.cd_audio_toggle),
                        tint = ParchmentMuted,
                        modifier = Modifier.size(20.dp),
                    )
                }
                IconButton(
                    onClick = onTogglePause,
                    modifier = Modifier.testTag("arena_pause_button"),
                ) {
                    Icon(
                        imageVector = if (hud.isPaused) Icons.Default.PlayArrow else Icons.Default.Pause,
                        contentDescription = stringResource(R.string.cd_pause),
                        tint = ForgedGold,
                        modifier = Modifier.size(22.dp),
                    )
                }
            }

            FighterVitalityPanel(
                name = if (hud.isBossLevel) "★ ${hud.enemyName.uppercase()}" else hud.enemyName.uppercase(),
                subtitle = if (hud.isMultiplayer || hud.isLocalPvp) {
                    "${hud.enemyTierTitle} • ${hud.enemyWeaponName}"
                } else {
                    "LVL ${hud.enemyLevel} • ${hud.enemyTierTitle} • ${hud.enemyWeaponName}"
                },
                hp = hud.enemyHp,
                stamina = hud.enemyStamina,
                balance = hud.enemyBalance,
                bleeding = hud.enemyBleeding,
                isPlayer = false,
                highlightLocal = (hud.isMultiplayer && !hud.isLocalHost) || hud.isLocalPvp,
                modifier = Modifier.weight(1f),
            )
        }

        if (lanViewModel != null && hud.isMultiplayer) {
            LanPingPill(
                lanViewModel = lanViewModel,
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .padding(top = 2.dp),
            )
        }

        if (hud.dragonActive && hud.boutOutcome == BoutOutcome.NONE) {
            DragonBossBar(
                hp = hud.dragonHp,
                phase = hud.dragonPhase,
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .padding(top = 6.dp),
            )
        }

        if (hud.cheatsActive && hud.boutOutcome == BoutOutcome.NONE) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
                contentAlignment = Alignment.Center,
            ) {
                Surface(
                    shape = RoundedCornerShape(3.dp),
                    color = Oxblood.copy(alpha = 0.85f),
                    border = BorderStroke(1.dp, ForgedGold),
                    modifier = Modifier.testTag("arena_cheat_badge"),
                ) {
                    Text(
                        text = "CHEAT",
                        style = MaterialTheme.typography.labelSmall,
                        color = ForgedGold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                    )
                }
            }
        }

        if (hud.statusBanner.isNotEmpty()) {
            Text(
                text = hud.statusBanner,
                style = MaterialTheme.typography.displayMedium,
                color = ForgedGold,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp),
            )
        }
    }
}

@Composable
private fun LanPingPill(
    lanViewModel: LanMultiplayerViewModel,
    modifier: Modifier = Modifier,
) {
    val pingMs by lanViewModel.pingMs.collectAsStateWithLifecycle()
    val usingUdp by lanViewModel.usingUdp.collectAsStateWithLifecycle()
    val ms = pingMs ?: return
    val pingColor = when {
        ms < 45 -> VictoryEmerald
        ms < 110 -> ForgedGold
        else -> ArterialCrimson
    }
    Surface(
        shape = RoundedCornerShape(4.dp),
        color = IronObsidian.copy(alpha = 0.78f),
        border = BorderStroke(1.dp, pingColor.copy(alpha = 0.7f)),
        modifier = modifier.testTag("arena_lan_ping_badge"),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
        ) {
            Icon(
                imageVector = Icons.Default.Wifi,
                contentDescription = "LAN ping",
                tint = pingColor,
                modifier = Modifier.size(12.dp),
            )
            Text(
                text = "${ms} ms • ${if (usingUdp) "UDP" else "TCP"}",
                style = MaterialTheme.typography.labelSmall,
                color = pingColor,
            )
        }
    }
}

@Composable
private fun DragonBossBar(
    hp: Float,
    phase: DragonPhase,
    modifier: Modifier = Modifier,
) {
    val label = when (phase) {
        DragonPhase.DYING -> "CRIMSON WYRM — FALLING!"
        DragonPhase.WINDUP_FIRE -> "CRIMSON WYRM — INFERNO INCOMING!"
        DragonPhase.BREATHING_FIRE -> "CRIMSON WYRM — GUARD OR DODGE!"
        else -> "CRIMSON WYRM • TRUCE: TEAM UP!"
    }
    Surface(
        shape = RoundedCornerShape(6.dp),
        color = IronObsidian.copy(alpha = 0.88f),
        border = BorderStroke(1.25.dp, ForgedGold.copy(alpha = 0.85f)),
        modifier = modifier
            .widthIn(max = 420.dp)
            .fillMaxWidth(0.76f)
            .testTag("arena_dragon_boss_bar"),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Icon(
                        imageVector = Icons.Default.LocalFireDepartment,
                        contentDescription = "Red Dragon",
                        tint = ArterialCrimson,
                        modifier = Modifier.size(14.dp),
                    )
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelSmall,
                        color = ForgedGold,
                    )
                }
                Text(
                    text = "${(hp * 100f).roundToInt()}%",
                    style = MaterialTheme.typography.labelSmall,
                    color = ParchmentBright,
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .background(IronCharcoal, RoundedCornerShape(4.dp)),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(hp.coerceIn(0f, 1f))
                        .height(8.dp)
                        .background(
                            color = if (phase == DragonPhase.WINDUP_FIRE || phase == DragonPhase.BREATHING_FIRE) {
                                BalanceAmber
                            } else {
                                ArterialCrimson
                            },
                            shape = RoundedCornerShape(4.dp),
                        ),
                )
            }
        }
    }
}

@Composable
private fun ArenaBottomControls(
    viewModel: GameViewModel,
    modifier: Modifier = Modifier,
) {
    val controlsFlow = remember(viewModel) {
        viewModel.hudState.map { hud ->
            val showStandUp = !hud.isLocalPvp && hud.localFallen && !hud.localDead && hud.boutOutcome == BoutOutcome.NONE && !hud.isPaused
            val vis = hud.boutOutcome == BoutOutcome.NONE && !hud.isPaused && !showStandUp
            BottomControlsUi(
                visible = vis,
                isLocalPvp = hud.isLocalPvp,
                showDragHint = vis && hud.boutDurationSec < 6f,
                playerGrip = hud.localGrip,
                playerCanHalfSword = hud.localCanHalfSword,
                kickReady = hud.localKickReady,
                playerGuard = hud.localGuard,
                enemyGrip = hud.enemyGrip,
                enemyCanHalfSword = hud.enemyCanHalfSword,
                enemyKickReady = hud.enemyKickReady,
                enemyGuard = hud.enemyGuard,
                p1FallenAlive = hud.isLocalPvp && hud.playerFallen && !hud.playerDead,
                p2FallenAlive = hud.isLocalPvp && hud.enemyFallen && !hud.enemyDead,
                p1StandUpProgress = hud.playerStandUpProgress,
                p2StandUpProgress = hud.enemyStandUpProgress,
            )
        }.distinctUntilChanged()
    }
    val ui by controlsFlow.collectAsStateWithLifecycle(
        initialValue = BottomControlsUi(
            visible = true,
            isLocalPvp = false,
            showDragHint = true,
            playerGrip = GripMode.STANDARD,
            playerCanHalfSword = true,
            kickReady = true,
            playerGuard = false,
            enemyGrip = GripMode.STANDARD,
            enemyCanHalfSword = true,
            enemyKickReady = true,
            enemyGuard = false,
            p1FallenAlive = false,
            p2FallenAlive = false,
            p1StandUpProgress = 0f,
            p2StandUpProgress = 0f,
        ),
    )

    val progress by viewModel.progress.collectAsStateWithLifecycle()
    val onMoveChange = remember(viewModel) { { dx: Float -> viewModel.setMoveInput(dx) } }
    val onToggleHalfSword = remember(viewModel) { { viewModel.toggleHalfSword() } }
    val onKick = remember(viewModel) { { viewModel.triggerKick() } }
    val onGuardChange = remember(viewModel) { { held: Boolean -> viewModel.setGuardHold(held) } }

    if (!ui.visible) return

    if (ui.isLocalPvp) {
        LocalPvpBottomControls(
            viewModel = viewModel,
            ui = ui,
            modifier = modifier,
        )
        return
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.safeDrawing),
    ) {
        val leftHanded = progress.leftHandedControls
        val actionsColumn: @Composable () -> Unit = {
            Column(
                horizontalAlignment = if (leftHanded) Alignment.Start else Alignment.End,
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CombatToggleChip(
                        label = if (ui.playerGrip == GripMode.HALF_SWORD) {
                            stringResource(R.string.action_half_sword)
                        } else {
                            "1H GRIP"
                        },
                        active = ui.playerGrip == GripMode.HALF_SWORD,
                        enabled = ui.playerCanHalfSword,
                        onClick = onToggleHalfSword,
                        tag = "grip_toggle_button",
                    )

                    CombatActionButton(
                        label = stringResource(R.string.action_kick),
                        enabled = ui.kickReady,
                        accent = BalanceAmber,
                        icon = {
                            Icon(
                                imageVector = Icons.Default.SportsMartialArts,
                                contentDescription = null,
                                tint = if (ui.kickReady) ParchmentBright else ParchmentDim,
                                modifier = Modifier.size(16.dp),
                            )
                        },
                        onClick = onKick,
                        tag = "kick_button",
                    )
                }

                GuardHoldButton(
                    active = ui.playerGuard,
                    onGuardChange = onGuardChange,
                )
            }
        }

        BoxWithConstraints(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier
                    .horizontalScroll(rememberScrollState())
                    .widthIn(min = maxWidth)
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom,
            ) {
                if (leftHanded) {
                    actionsColumn()
                    Spacer(modifier = Modifier.width(12.dp))
                    FootworkSlider(onMoveChange = onMoveChange)
                } else {
                    FootworkSlider(onMoveChange = onMoveChange)
                    Spacer(modifier = Modifier.width(12.dp))
                    actionsColumn()
                }
            }
        }

        if (ui.showDragHint && progress.showControlHints) {
            Surface(
                color = IronCharcoal.copy(alpha = 0.62f),
                shape = RoundedCornerShape(4.dp),
                border = BorderStroke(0.75.dp, ForgedGold.copy(alpha = 0.35f)),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 20.dp),
            ) {
                Text(
                    text = "DRAG TO SWING  •  DOUBLE-TAP TO THRUST",
                    style = MaterialTheme.typography.labelSmall,
                    color = ParchmentMuted,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                )
            }
        }
    }
}

@Composable
private fun ArenaOverlays(
    viewModel: GameViewModel,
    showCheatsDialog: Boolean,
    onShowCheatsDialog: (Boolean) -> Unit,
    showSettingsDialog: Boolean,
    onShowSettingsDialog: (Boolean) -> Unit,
    onOpenArmory: () -> Unit,
    onExitToTitle: () -> Unit,
    onMultiplayerRematch: () -> Unit,
    onMultiplayerExit: () -> Unit,
    onLocalSetupExit: () -> Unit,
) {
    val overlayFlow = remember(viewModel) {
        viewModel.hudState.map { hud ->
            OverlayModeUi(
                boutOutcome = hud.boutOutcome,
                isPaused = hud.isPaused,
                isLocalPvp = hud.isLocalPvp,
                showStandUpSpam = !hud.isLocalPvp && hud.localFallen && !hud.localDead && hud.boutOutcome == BoutOutcome.NONE && !hud.isPaused,
            )
        }.distinctUntilChanged()
    }
    val mode by overlayFlow.collectAsStateWithLifecycle(
        initialValue = OverlayModeUi(BoutOutcome.NONE, isPaused = false, isLocalPvp = false, showStandUpSpam = false),
    )

    if (mode.showStandUpSpam) {
        val standUpProgress by remember(viewModel) {
            viewModel.hudState.map { it.localStandUpProgress }.distinctUntilChanged()
        }.collectAsStateWithLifecycle(initialValue = 0f)
        StandUpSpamOverlay(
            progress = standUpProgress,
            onTap = { viewModel.onStandUpTap() },
        )
    }

    if (mode.isPaused && mode.boutOutcome == BoutOutcome.NONE) {
        val hud by viewModel.hudState.collectAsStateWithLifecycle()
        val cheats by viewModel.cheats.collectAsStateWithLifecycle()
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(IronObsidian.copy(alpha = 0.78f)),
            contentAlignment = Alignment.Center,
        ) {
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = IronCharcoal,
                border = BorderStroke(1.5.dp, ForgedGold.copy(alpha = 0.6f)),
                modifier = Modifier
                    .padding(24.dp)
                    .widthIn(max = 360.dp)
                    .fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier
                        .verticalScroll(rememberScrollState())
                        .padding(22.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text("PAUSED", style = MaterialTheme.typography.headlineLarge, color = ForgedGold)
                    Button(
                        onClick = { viewModel.togglePause() },
                        colors = ButtonDefaults.buttonColors(containerColor = Oxblood, contentColor = ParchmentBright),
                        shape = RoundedCornerShape(4.dp),
                        modifier = Modifier.fillMaxWidth().height(48.dp),
                    ) {
                        Text("RESUME", style = MaterialTheme.typography.labelLarge)
                    }
                    if (!hud.isMultiplayer) {
                        OutlinedButton(
                            onClick = { viewModel.rematch() },
                            border = BorderStroke(1.dp, ForgedGold.copy(alpha = 0.5f)),
                            shape = RoundedCornerShape(4.dp),
                            modifier = Modifier.fillMaxWidth().height(48.dp),
                        ) {
                            Text("RESTART BOUT", style = MaterialTheme.typography.labelLarge, color = ParchmentBright)
                        }
                        if (!hud.isLocalPvp) {
                            OutlinedButton(
                                onClick = { onShowCheatsDialog(true) },
                                border = BorderStroke(1.dp, if (cheats.unlocked) ForgedGold else IronBorder),
                                shape = RoundedCornerShape(4.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("pause_cheats_button"),
                            ) {
                                Icon(
                                    imageVector = if (cheats.unlocked) Icons.Default.LockOpen else Icons.Default.Lock,
                                    contentDescription = null,
                                    tint = if (cheats.unlocked) ForgedGold else ParchmentMuted,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "CHEATS",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (cheats.unlocked) ForgedGold else ParchmentBright,
                                )
                            }
                        }
                    }
                    OutlinedButton(
                        onClick = { onShowSettingsDialog(true) },
                        border = BorderStroke(1.dp, IronBorder),
                        shape = RoundedCornerShape(4.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("pause_settings_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Default.Settings,
                            contentDescription = null,
                            tint = ForgedGold,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.action_settings),
                            style = MaterialTheme.typography.labelLarge,
                            color = ParchmentBright,
                        )
                    }
                    OutlinedButton(
                        onClick = { viewModel.yieldBout() },
                        border = BorderStroke(1.dp, IronBorder),
                        shape = RoundedCornerShape(4.dp),
                        modifier = Modifier.fillMaxWidth().height(48.dp),
                    ) {
                        Text("YIELD", style = MaterialTheme.typography.labelLarge, color = ParchmentMuted)
                    }
                }
            }
        }
    }

    if (showCheatsDialog) {
        val cheats by viewModel.cheats.collectAsStateWithLifecycle()
        CheatsDialog(
            cheats = cheats,
            inArena = true,
            onUnlock = { viewModel.tryUnlockCheats(it) },
            onLock = { viewModel.lockCheats() },
            onActivateCheat = { viewModel.activateCheat(it) },
            onClearAll = { viewModel.clearAllCheats() },
            onDismiss = { onShowCheatsDialog(false) },
        )
    }

    if (showSettingsDialog) {
        val progress by viewModel.progress.collectAsStateWithLifecycle()
        SettingsDialog(
            progress = progress,
            actions = viewModel.settingsActions,
            onDismiss = { onShowSettingsDialog(false) },
        )
    }

    var showOutcomeOverlay by remember { mutableStateOf(false) }
    LaunchedEffect(mode.boutOutcome) {
        if (mode.boutOutcome == BoutOutcome.NONE) {
            showOutcomeOverlay = false
        } else {
            showOutcomeOverlay = false
            delay(3000L)
            showOutcomeOverlay = true
        }
    }

    AnimatedVisibility(visible = showOutcomeOverlay && mode.boutOutcome != BoutOutcome.NONE) {
        val hud by viewModel.hudState.collectAsStateWithLifecycle()
        OutcomeOverlay(
            hud = hud,
            onNextChallenger = { viewModel.nextChallenger() },
            onRematch = { if (hud.isMultiplayer) onMultiplayerRematch() else viewModel.rematch() },
            onArmory = onOpenArmory,
            onExit = {
                when {
                    hud.isMultiplayer -> onMultiplayerExit()
                    hud.isLocalPvp -> onLocalSetupExit()
                    else -> onExitToTitle()
                }
            },
        )
    }
}

@Composable
private fun FighterVitalityPanel(
    name: String,
    subtitle: String,
    hp: Float,
    stamina: Float,
    balance: Float,
    bleeding: Boolean,
    isPlayer: Boolean,
    highlightLocal: Boolean = isPlayer,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier,
        horizontalAlignment = if (isPlayer) Alignment.Start else Alignment.End,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = if (isPlayer) Arrangement.Start else Arrangement.End,
        ) {
            if (!isPlayer && bleeding) {
                Icon(
                    imageVector = Icons.Default.WaterDrop,
                    contentDescription = "Bleeding",
                    tint = ArterialCrimson,
                    modifier = Modifier.size(13.dp),
                )
                Spacer(modifier = Modifier.width(3.dp))
            }
            Text(
                text = name,
                style = MaterialTheme.typography.labelMedium,
                color = if (highlightLocal) ForgedGold else ParchmentBright,
                maxLines = 1,
            )
            if (isPlayer && bleeding) {
                Spacer(modifier = Modifier.width(3.dp))
                Icon(
                    imageVector = Icons.Default.WaterDrop,
                    contentDescription = "Bleeding",
                    tint = ArterialCrimson,
                    modifier = Modifier.size(13.dp),
                )
            }
        }
        Text(
            text = subtitle,
            style = MaterialTheme.typography.labelSmall,
            color = ParchmentDim,
            maxLines = 1,
        )
        Spacer(modifier = Modifier.height(4.dp))
        MeterBar(value = hp, color = ArterialCrimson, heightDp = 8, invert = !isPlayer)
        Spacer(modifier = Modifier.height(3.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            MeterBar(
                value = stamina,
                color = StaminaOlive,
                heightDp = 4,
                invert = !isPlayer,
                modifier = Modifier.weight(1f),
            )
            MeterBar(
                value = balance,
                color = BalanceAmber,
                heightDp = 4,
                invert = !isPlayer,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun MeterBar(
    value: Float,
    color: androidx.compose.ui.graphics.Color,
    heightDp: Int,
    invert: Boolean,
    modifier: Modifier = Modifier,
) {
    val bgColor = IronCharcoal.copy(alpha = 0.85f)
    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(heightDp.dp),
    ) {
        val r = CornerRadius(2.dp.toPx(), 2.dp.toPx())
        drawRoundRect(
            color = bgColor,
            topLeft = Offset.Zero,
            size = size,
            cornerRadius = r,
        )
        val frac = value.coerceIn(0f, 1f)
        val fillW = size.width * frac
        if (fillW > 0.5f) {
            drawRoundRect(
                color = color,
                topLeft = Offset(if (invert) size.width - fillW else 0f, 0f),
                size = Size(fillW, size.height),
                cornerRadius = r,
            )
        }
    }
}

@Composable
private fun FootworkSlider(onMoveChange: (Float) -> Unit) {
    var knobOffsetX by remember { mutableFloatStateOf(0f) }
    val maxDragPx = with(LocalDensity.current) { 46.dp.toPx() }

    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = "FOOTWORK",
            style = MaterialTheme.typography.labelSmall,
            color = ParchmentMuted.copy(alpha = 0.85f),
            modifier = Modifier.padding(bottom = 6.dp),
        )
        Surface(
            shape = RoundedCornerShape(30.dp),
            color = IronCharcoal.copy(alpha = 0.72f),
            border = BorderStroke(1.dp, ForgedGold.copy(alpha = 0.45f)),
            modifier = Modifier
                .width(136.dp)
                .height(58.dp)
                .pointerInput(Unit) {
                    detectDragGestures(
                        onDragEnd = {
                            knobOffsetX = 0f
                            onMoveChange(0f)
                        },
                        onDragCancel = {
                            knobOffsetX = 0f
                            onMoveChange(0f)
                        },
                        onDrag = { change, dragAmount ->
                            change.consume()
                            knobOffsetX = (knobOffsetX + dragAmount.x).coerceIn(-maxDragPx, maxDragPx)
                            onMoveChange((knobOffsetX / maxDragPx).coerceIn(-1f, 1f))
                        },
                    )
                }
                .testTag("footwork_slider"),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                        contentDescription = null,
                        tint = ParchmentDim,
                        modifier = Modifier.size(18.dp),
                    )
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = null,
                        tint = ParchmentDim,
                        modifier = Modifier.size(18.dp),
                    )
                }
                Surface(
                    shape = CircleShape,
                    color = ForgedGold.copy(alpha = 0.88f),
                    border = BorderStroke(1.5.dp, IronObsidian),
                    modifier = Modifier
                        .offset { IntOffset(knobOffsetX.roundToInt(), 0) }
                        .size(44.dp),
                ) {}
            }
        }
    }
}

@Composable
private fun CombatToggleChip(
    label: String,
    active: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    tag: String,
) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(6.dp),
        color = when {
            !enabled -> IronCharcoal.copy(alpha = 0.40f)
            active -> ForgedGold.copy(alpha = 0.90f)
            else -> IronCharcoal.copy(alpha = 0.78f)
        },
        border = BorderStroke(
            width = if (active) 1.5.dp else 1.dp,
            color = when {
                !enabled -> IronBorder.copy(alpha = 0.5f)
                active -> ParchmentBright
                else -> ForgedGold.copy(alpha = 0.55f)
            },
        ),
        modifier = Modifier
            .height(48.dp)
            .testTag(tag),
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 12.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = when {
                    !enabled -> ParchmentDim.copy(alpha = 0.5f)
                    active -> IronObsidian
                    else -> ParchmentBright
                },
            )
        }
    }
}

@Composable
private fun CombatActionButton(
    label: String,
    enabled: Boolean,
    accent: androidx.compose.ui.graphics.Color,
    icon: (@Composable () -> Unit)? = null,
    onClick: () -> Unit,
    tag: String,
) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(6.dp),
        color = if (enabled) Oxblood.copy(alpha = 0.85f) else IronCharcoal.copy(alpha = 0.55f),
        border = BorderStroke(1.dp, if (enabled) accent else IronBorder),
        modifier = Modifier
            .height(48.dp)
            .testTag(tag),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(if (icon != null) 5.dp else 0.dp),
        ) {
            icon?.invoke()
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = if (enabled) ParchmentBright else ParchmentDim,
            )
        }
    }
}

@Composable
private fun GuardHoldButton(
    active: Boolean,
    onGuardChange: (Boolean) -> Unit,
) {
    var pressed by remember { mutableStateOf(false) }
    val engaged = active || pressed
    Surface(
        shape = RoundedCornerShape(6.dp),
        color = if (engaged) ForgedGold.copy(alpha = 0.30f) else IronCharcoal.copy(alpha = 0.82f),
        border = BorderStroke(1.5.dp, if (engaged) ForgedGold else IronBorder),
        modifier = Modifier
            .width(128.dp)
            .height(50.dp)
            .pointerInput(Unit) {
                detectTapGestures(
                    onPress = {
                        pressed = true
                        onGuardChange(true)
                        tryAwaitRelease()
                        pressed = false
                        onGuardChange(false)
                    },
                )
            }
            .testTag("guard_hold_button"),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            Icon(
                imageVector = Icons.Default.Shield,
                contentDescription = null,
                tint = if (engaged) ForgedGold else ParchmentMuted,
                modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = stringResource(R.string.action_guard),
                style = MaterialTheme.typography.labelLarge,
                color = if (engaged) ForgedGold else ParchmentBright,
            )
        }
    }
}

@Composable
private fun OutcomeOverlay(
    hud: CombatHudState,
    onNextChallenger: () -> Unit,
    onRematch: () -> Unit,
    onArmory: () -> Unit,
    onExit: () -> Unit,
) {
    val isVictory = hud.boutOutcome == BoutOutcome.VICTORY
    val titleColor = when {
        hud.isLocalPvp -> ForgedGold
        isVictory -> VictoryEmerald
        else -> ArterialCrimson
    }
    val titleText = when {
        hud.isLocalPvp && hud.boutOutcome == BoutOutcome.VICTORY -> "${hud.playerName} WINS"
        hud.isLocalPvp && hud.boutOutcome == BoutOutcome.DEFEAT -> "${hud.enemyName} WINS"
        hud.boutOutcome == BoutOutcome.VICTORY -> stringResource(R.string.label_victory)
        hud.boutOutcome == BoutOutcome.DEFEAT -> stringResource(R.string.label_defeat)
        hud.boutOutcome == BoutOutcome.YIELD -> stringResource(R.string.label_yield)
        else -> ""
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(IronObsidian.copy(alpha = 0.78f)),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            shape = RoundedCornerShape(8.dp),
            color = IronCharcoal,
            border = BorderStroke(1.5.dp, if (isVictory || hud.isLocalPvp) ForgedGold else ArterialCrimson),
            modifier = Modifier
                .padding(24.dp)
                .widthIn(max = 380.dp)
                .fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = titleText,
                    style = MaterialTheme.typography.displayMedium,
                    color = titleColor,
                    textAlign = TextAlign.Center,
                )
                Text(
                    text = when {
                        hud.isMultiplayer -> "ROUND ${hud.multiplayerRound}  •  ${hud.playerName} vs ${hud.enemyName}"
                        hud.isLocalPvp -> "LOCAL 2P  •  ${hud.playerName} vs ${hud.enemyName}"
                        hud.isBossLevel -> "BOSS LVL ${hud.enemyLevel}  •  vs ${hud.enemyName} (${hud.enemyTierTitle})"
                        else -> "LVL ${hud.enemyLevel}  •  vs ${hud.enemyName} (${hud.enemyTierTitle})"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (hud.isBossLevel) ForgedGold else ParchmentMuted,
                    textAlign = TextAlign.Center,
                )
                if (isVictory && hud.goldReward > 0) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Surface(
                        shape = RoundedCornerShape(4.dp),
                        color = IronObsidian.copy(alpha = 0.85f),
                        border = BorderStroke(1.dp, ForgedGold.copy(alpha = 0.7f)),
                        modifier = Modifier.testTag("victory_gold_reward"),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Default.Paid,
                                contentDescription = null,
                                tint = ForgedGold,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = "+${hud.goldReward} GOLD",
                                style = MaterialTheme.typography.labelLarge,
                                color = ForgedGold,
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Bout statistics breakdown
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = IronObsidian.copy(alpha = 0.65f),
                    border = BorderStroke(1.dp, IronBorder),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 12.dp, horizontal = 10.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                    ) {
                        BoutStat("STREAK", hud.winStreak.toString())
                        BoutStat("HITS", hud.landedHits.toString())
                        BoutStat("PARRIES", hud.parries.toString())
                        BoutStat("GAP CRITS", hud.gapCrits.toString())
                    }
                }

                Spacer(modifier = Modifier.height(18.dp))

                if (isVictory && hud.isTournamentMode) {
                    Button(
                        onClick = onNextChallenger,
                        shape = RoundedCornerShape(4.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Oxblood, contentColor = ParchmentBright),
                        border = BorderStroke(1.5.dp, ForgedGold),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("next_challenger_button"),
                    ) {
                        Text("NEXT: LVL ${hud.enemyLevel + 1}", style = MaterialTheme.typography.labelLarge)
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                }

                Button(
                    onClick = onRematch,
                    shape = RoundedCornerShape(4.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isVictory) IronObsidian else Oxblood,
                        contentColor = ParchmentBright,
                    ),
                    border = BorderStroke(1.dp, ForgedGold.copy(alpha = 0.65f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("rematch_button"),
                ) {
                    Text(stringResource(R.string.action_rematch), style = MaterialTheme.typography.labelLarge)
                }

                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    if (!hud.isMultiplayer && !hud.isLocalPvp) {
                        OutlinedButton(
                            onClick = onArmory,
                            shape = RoundedCornerShape(4.dp),
                            border = BorderStroke(1.dp, IronBorder),
                            modifier = Modifier
                                .widthIn(min = 120.dp)
                                .height(48.dp),
                        ) {
                            Text(
                                stringResource(R.string.action_armory),
                                style = MaterialTheme.typography.labelMedium,
                                color = ForgedGold,
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                    }
                    OutlinedButton(
                        onClick = onExit,
                        shape = RoundedCornerShape(4.dp),
                        border = BorderStroke(1.dp, IronBorder),
                        modifier = Modifier
                            .widthIn(min = 136.dp)
                            .height(48.dp),
                    ) {
                        Text(
                            text = when {
                                hud.isMultiplayer -> "RETURN TO LOBBY"
                                hud.isLocalPvp -> "LOCAL SETUP"
                                else -> stringResource(R.string.action_retreat)
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = ParchmentMuted,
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
private fun StandUpSpamOverlay(
    progress: Float,
    onTap: () -> Unit,
) {
    val pulseTransition = rememberInfiniteTransition(label = "stand_up_pulse")
    val pulseAlpha by pulseTransition.animateFloat(
        initialValue = 0.68f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 360),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "pulse_alpha",
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                detectTapGestures(
                    onPress = {
                        onTap()
                    },
                )
            }
            .testTag("stand_up_tap_zone"),
    ) {
        // Subtle crimson vignette pulsing around screen edges
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(ArterialCrimson.copy(alpha = 0.10f * pulseAlpha)),
        )

        Surface(
            shape = RoundedCornerShape(10.dp),
            color = IronObsidian.copy(alpha = 0.88f),
            border = BorderStroke(
                width = 2.dp,
                color = if (progress > 0.55f) ForgedGold else ArterialCrimson.copy(alpha = pulseAlpha),
            ),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 24.dp, vertical = 22.dp)
                .widthIn(max = 380.dp)
                .fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = "KNOCKED DOWN!",
                    style = MaterialTheme.typography.titleMedium,
                    color = ArterialCrimson.copy(alpha = pulseAlpha),
                    textAlign = TextAlign.Center,
                )
                Text(
                    text = "SPAM TAP ANYWHERE TO STAND UP",
                    style = MaterialTheme.typography.labelLarge,
                    color = ForgedGold,
                    textAlign = TextAlign.Center,
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(14.dp)
                        .background(IronCharcoal, RoundedCornerShape(7.dp)),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(progress.coerceIn(0f, 1f))
                            .height(14.dp)
                            .background(
                                color = if (progress > 0.65f) ForgedGold else ArterialCrimson,
                                shape = RoundedCornerShape(7.dp),
                            ),
                    )
                }
                Text(
                    text = "STOP TAPPING AND YOU DROP BACK DOWN",
                    style = MaterialTheme.typography.labelSmall,
                    color = ParchmentMuted,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

@Composable
private fun BoutStat(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(text = value, style = MaterialTheme.typography.titleMedium, color = ParchmentBright)
        Text(text = label, style = MaterialTheme.typography.labelSmall, color = ParchmentDim)
    }
}

@Composable
private fun ArenaCombatCanvas(
    viewModel: GameViewModel,
    renderer: ArenaRenderer,
    density: Float,
    getFrameTimeSec: () -> Float,
) {
    val frameCount by viewModel.frameCounter.collectAsStateWithLifecycle()
    val isLocalPvp by remember(viewModel) {
        viewModel.hudState.map { it.isLocalPvp }.distinctUntilChanged()
    }.collectAsStateWithLifecycle(initialValue = false)

    Box(modifier = Modifier.fillMaxSize()) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val _tick = frameCount
            with(renderer) {
                renderScene(viewModel.physics, getFrameTimeSec() + (_tick * 0f))
            }
            if (isLocalPvp) {
                val midX = size.width * 0.5f
                drawLine(
                    color = ForgedGold.copy(alpha = 0.22f),
                    start = Offset(midX, 0f),
                    end = Offset(midX, size.height),
                    strokeWidth = 2f,
                )
            }
        }

        if (isLocalPvp) {
            Row(modifier = Modifier.fillMaxSize()) {
                // Left half drives P1 blade
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxSize()
                        .pointerInput(Unit) {
                            detectTapGestures(onDoubleTap = { viewModel.onBladeQuickThrust() })
                        }
                        .pointerInput(Unit) {
                            detectDragGestures(
                                onDragEnd = { viewModel.onBladeRelease() },
                                onDragCancel = { viewModel.onBladeRelease() },
                                onDrag = { change, dragAmount ->
                                    change.consume()
                                    viewModel.onBladeDragDelta(dragAmount.x, dragAmount.y, density)
                                },
                            )
                        },
                )
                // Right half drives P2 blade simultaneously via multi-touch
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxSize()
                        .pointerInput(Unit) {
                            detectTapGestures(onDoubleTap = { viewModel.onLocalP2BladeQuickThrust() })
                        }
                        .pointerInput(Unit) {
                            detectDragGestures(
                                onDragEnd = { viewModel.onLocalP2BladeRelease() },
                                onDragCancel = { viewModel.onLocalP2BladeRelease() },
                                onDrag = { change, dragAmount ->
                                    change.consume()
                                    viewModel.onLocalP2BladeDragDelta(dragAmount.x, dragAmount.y, density)
                                },
                            )
                        },
                )
            }
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(Unit) {
                        detectTapGestures(
                            onDoubleTap = { viewModel.onBladeQuickThrust() },
                        )
                    }
                    .pointerInput(Unit) {
                        detectDragGestures(
                            onDragStart = { /* blade immediately tracks delta */ },
                            onDragEnd = { viewModel.onBladeRelease() },
                            onDragCancel = { viewModel.onBladeRelease() },
                            onDrag = { change, dragAmount ->
                                change.consume()
                                viewModel.onBladeDragDelta(dragAmount.x, dragAmount.y, density)
                            },
                        )
                    },
            )
        }
    }
}

@Composable
private fun LocalPvpBottomControls(
    viewModel: GameViewModel,
    ui: BottomControlsUi,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.safeDrawing),
    ) {
        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Bottom,
        ) {
            // P1 Left Dock
            if (ui.p1FallenAlive) {
                LocalStandUpButton(
                    label = "P1 STAND UP",
                    progress = ui.p1StandUpProgress,
                    accent = ForgedGold,
                    onTap = { viewModel.onStandUpTap() },
                    tag = "local_p1_standup_button",
                )
            } else {
                LocalFighterDock(
                    accent = ForgedGold,
                    prefix = "local_p1",
                    grip = ui.playerGrip,
                    canHalfSword = ui.playerCanHalfSword,
                    kickReady = ui.kickReady,
                    guardActive = ui.playerGuard,
                    mirrorRight = false,
                    onMoveChange = { viewModel.setMoveInput(it) },
                    onKick = { viewModel.triggerKick() },
                    onToggleHalfSword = { viewModel.toggleHalfSword() },
                    onGuardChange = { viewModel.setGuardHold(it) },
                )
            }

            // P2 Right Dock
            if (ui.p2FallenAlive) {
                LocalStandUpButton(
                    label = "P2 STAND UP",
                    progress = ui.p2StandUpProgress,
                    accent = ArterialCrimson,
                    onTap = { viewModel.onLocalP2StandUpTap() },
                    tag = "local_p2_standup_button",
                )
            } else {
                LocalFighterDock(
                    accent = ArterialCrimson,
                    prefix = "local_p2",
                    grip = ui.enemyGrip,
                    canHalfSword = ui.enemyCanHalfSword,
                    kickReady = ui.enemyKickReady,
                    guardActive = ui.enemyGuard,
                    mirrorRight = true,
                    onMoveChange = { viewModel.setLocalP2MoveInput(it) },
                    onKick = { viewModel.triggerLocalP2Kick() },
                    onToggleHalfSword = { viewModel.toggleLocalP2HalfSword() },
                    onGuardChange = { viewModel.setLocalP2GuardHold(it) },
                )
            }
        }
    }
}

@Composable
private fun LocalFighterDock(
    accent: androidx.compose.ui.graphics.Color,
    prefix: String,
    grip: GripMode,
    canHalfSword: Boolean,
    kickReady: Boolean,
    guardActive: Boolean,
    mirrorRight: Boolean,
    onMoveChange: (Float) -> Unit,
    onKick: () -> Unit,
    onToggleHalfSword: () -> Unit,
    onGuardChange: (Boolean) -> Unit,
) {
    val actionButtons: @Composable () -> Unit = {
        Column(
            horizontalAlignment = if (mirrorRight) Alignment.End else Alignment.Start,
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.horizontalScroll(rememberScrollState()),
            ) {
                CompactHoldButton(
                    label = "GRD",
                    active = guardActive,
                    accent = accent,
                    onHoldChange = onGuardChange,
                    tag = "${prefix}_guard_button",
                )
                CombatActionButton(
                    label = "KICK",
                    enabled = kickReady,
                    accent = BalanceAmber,
                    onClick = onKick,
                    tag = "${prefix}_kick_button",
                )
                CombatToggleChip(
                    label = if (grip == GripMode.HALF_SWORD) "HALF" else "1H",
                    active = grip == GripMode.HALF_SWORD,
                    enabled = canHalfSword,
                    onClick = onToggleHalfSword,
                    tag = "${prefix}_grip_button",
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                LocalStepButton(
                    isLeft = true,
                    accent = accent,
                    onHold = { held -> onMoveChange(if (held) -1f else 0f) },
                    tag = "${prefix}_left_button",
                )
                LocalStepButton(
                    isLeft = false,
                    accent = accent,
                    onHold = { held -> onMoveChange(if (held) 1f else 0f) },
                    tag = "${prefix}_right_button",
                )
            }
        }
    }
    actionButtons()
}

@Composable
private fun LocalStepButton(
    isLeft: Boolean,
    accent: androidx.compose.ui.graphics.Color,
    onHold: (Boolean) -> Unit,
    tag: String,
) {
    var pressed by remember { mutableStateOf(false) }
    Surface(
        shape = RoundedCornerShape(6.dp),
        color = if (pressed) accent.copy(alpha = 0.35f) else IronCharcoal.copy(alpha = 0.84f),
        border = BorderStroke(1.25.dp, if (pressed) accent else IronBorder),
        modifier = Modifier
            .size(48.dp)
            .pointerInput(Unit) {
                detectTapGestures(
                    onPress = {
                        pressed = true
                        onHold(true)
                        tryAwaitRelease()
                        pressed = false
                        onHold(false)
                    },
                )
            }
            .testTag(tag),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = if (isLeft) {
                    Icons.AutoMirrored.Filled.KeyboardArrowLeft
                } else {
                    Icons.AutoMirrored.Filled.KeyboardArrowRight
                },
                contentDescription = if (isLeft) "Step left" else "Step right",
                tint = if (pressed) accent else ParchmentBright,
                modifier = Modifier.size(22.dp),
            )
        }
    }
}

@Composable
private fun CompactHoldButton(
    label: String,
    active: Boolean,
    accent: androidx.compose.ui.graphics.Color,
    onHoldChange: (Boolean) -> Unit,
    tag: String,
) {
    var pressed by remember { mutableStateOf(false) }
    val engaged = active || pressed
    Surface(
        shape = RoundedCornerShape(6.dp),
        color = if (engaged) accent.copy(alpha = 0.32f) else IronCharcoal.copy(alpha = 0.82f),
        border = BorderStroke(1.25.dp, if (engaged) accent else IronBorder),
        modifier = Modifier
            .height(48.dp)
            .width(74.dp)
            .pointerInput(Unit) {
                detectTapGestures(
                    onPress = {
                        pressed = true
                        onHoldChange(true)
                        tryAwaitRelease()
                        pressed = false
                        onHoldChange(false)
                    },
                )
            }
            .testTag(tag),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier.padding(horizontal = 6.dp),
        ) {
            Icon(
                imageVector = Icons.Default.Shield,
                contentDescription = null,
                tint = if (engaged) accent else ParchmentMuted,
                modifier = Modifier.size(14.dp),
            )
            Spacer(modifier = Modifier.width(3.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = if (engaged) accent else ParchmentBright,
            )
        }
    }
}

@Composable
private fun LocalStandUpButton(
    label: String,
    progress: Float,
    accent: androidx.compose.ui.graphics.Color,
    onTap: () -> Unit,
    tag: String,
) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = IronObsidian.copy(alpha = 0.90f),
        border = BorderStroke(2.dp, accent),
        modifier = Modifier
            .width(190.dp)
            .pointerInput(Unit) {
                detectTapGestures(onPress = { onTap() })
            }
            .testTag(tag),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = "TAP: $label",
                style = MaterialTheme.typography.labelLarge,
                color = accent,
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(10.dp)
                    .background(IronCharcoal, RoundedCornerShape(5.dp)),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(progress.coerceIn(0f, 1f))
                        .height(10.dp)
                        .background(accent, RoundedCornerShape(5.dp)),
                )
            }
        }
    }
}
