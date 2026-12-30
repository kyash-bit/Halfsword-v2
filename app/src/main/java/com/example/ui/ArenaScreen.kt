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
import androidx.compose.material.icons.filled.Bolt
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
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
    val playerCanGuard: Boolean,
    val playerWeaponArmSevered: Boolean,
    val kickReady: Boolean,
    val playerGuard: Boolean,
    val enemyGrip: GripMode,
    val enemyCanHalfSword: Boolean,
    val enemyCanGuard: Boolean,
    val enemyWeaponArmSevered: Boolean,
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

        DragonActionOverlays(
            viewModel = viewModel,
            modifier = Modifier.align(Alignment.Center),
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
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            FighterVitalityPanel(
                name = hud.playerName.uppercase(),
                subtitle = "${hud.playerTierTitle} • ${hud.playerWeaponName}",
                badgeLabel = if (hud.isLocalPvp) "P1" else null,
                hp = hud.playerHp,
                stamina = hud.playerStamina,
                balance = hud.playerBalance,
                bleeding = hud.playerBleeding,
                isPlayer = true,
                highlightLocal = hud.isLocalHost || hud.isLocalPvp,
                modifier = Modifier.weight(1f),
            )

            // Center forged-iron utility medallion
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = IronObsidian.copy(alpha = 0.84f),
                    border = BorderStroke(1.dp, ForgedGold.copy(alpha = 0.55f)),
                    modifier = Modifier.shadow(6.dp, RoundedCornerShape(10.dp)),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 2.dp),
                    ) {
                        IconButton(
                            onClick = onToggleMute,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("arena_audio_toggle"),
                        ) {
                            Icon(
                                imageVector = if (progress.muted) Icons.Default.VolumeOff else Icons.Default.VolumeUp,
                                contentDescription = stringResource(R.string.cd_audio_toggle),
                                tint = if (progress.muted) ParchmentDim else ParchmentBright,
                                modifier = Modifier.size(19.dp),
                            )
                        }
                        Box(
                            modifier = Modifier
                                .size(1.dp, 22.dp)
                                .background(ForgedGold.copy(alpha = 0.25f)),
                        )
                        IconButton(
                            onClick = onTogglePause,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("arena_pause_button"),
                        ) {
                            Icon(
                                imageVector = if (hud.isPaused) Icons.Default.PlayArrow else Icons.Default.Pause,
                                contentDescription = stringResource(R.string.cd_pause),
                                tint = ForgedGold,
                                modifier = Modifier.size(21.dp),
                            )
                        }
                    }
                }

                // Compact center bout pill
                Surface(
                    shape = RoundedCornerShape(4.dp),
                    color = IronObsidian.copy(alpha = 0.78f),
                    border = BorderStroke(1.dp, IronBorder.copy(alpha = 0.85f)),
                ) {
                    Text(
                        text = when {
                            hud.isMultiplayer -> "R${hud.multiplayerRound} • VS"
                            hud.isLocalPvp -> "2P DUEL"
                            hud.isBossLevel -> "BOSS • L${hud.enemyLevel}"
                            else -> "LVL ${hud.enemyLevel}"
                        },
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.1.sp,
                        ),
                        color = if (hud.isBossLevel) ForgedGold else ParchmentMuted,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                    )
                }
            }

            FighterVitalityPanel(
                name = if (hud.isBossLevel) "BOSS ${hud.enemyName.uppercase()}" else hud.enemyName.uppercase(),
                subtitle = if (hud.isMultiplayer || hud.isLocalPvp) {
                    "${hud.enemyTierTitle} • ${hud.enemyWeaponName}"
                } else {
                    "${hud.enemyTierTitle} • ${hud.enemyWeaponName}"
                },
                badgeLabel = if (hud.isLocalPvp) "P2" else null,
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
                    .padding(top = 4.dp),
            )
        }

        if (hud.dragonActive && hud.boutOutcome == BoutOutcome.NONE) {
            DragonBossBar(
                hp = hud.dragonHp,
                phase = hud.dragonPhase,
                turnedAway = hud.dragonTurnedAway && hud.dragonCanMount,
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
                    shape = RoundedCornerShape(4.dp),
                    color = Oxblood.copy(alpha = 0.88f),
                    border = BorderStroke(1.dp, ForgedGold.copy(alpha = 0.9f)),
                    modifier = Modifier.testTag("arena_cheat_badge"),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Default.LockOpen,
                            contentDescription = null,
                            tint = ForgedGold,
                            modifier = Modifier.size(11.dp),
                        )
                        Text(
                            text = "CHEAT ACTIVE",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.sp,
                            ),
                            color = ForgedGold,
                        )
                    }
                }
            }
        }

        if (hud.statusBanner.isNotEmpty()) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp),
            ) {
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = IronObsidian.copy(alpha = 0.82f),
                    border = BorderStroke(
                        width = 1.25.dp,
                        brush = Brush.horizontalGradient(
                            colors = listOf(Color.Transparent, ForgedGold.copy(alpha = 0.85f), Color.Transparent),
                        ),
                    ),
                ) {
                    Text(
                        text = hud.statusBanner,
                        style = MaterialTheme.typography.headlineSmall.copy(
                            fontWeight = FontWeight.Black,
                            letterSpacing = 2.2.sp,
                            shadow = Shadow(Color.Black, Offset(0f, 3f), 10f),
                        ),
                        color = ForgedGold,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 24.dp, vertical = 6.dp),
                    )
                }
            }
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
    turnedAway: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val danger = phase == DragonPhase.WINDUP_FIRE ||
        phase == DragonPhase.BREATHING_FIRE ||
        phase == DragonPhase.SWOOP_MAUL
    val label = when {
        phase == DragonPhase.DYING -> "MYTHIC CRIMSON WYRM — FALLING!"
        turnedAway -> "BACK EXPOSED — LEAP ON WYRM! (-50%)"
        phase == DragonPhase.SWOOP_MAUL -> "MYTHIC WYRM — CLAW & JAW MAUL!"
        phase == DragonPhase.WINDUP_FIRE -> "MYTHIC WYRM — CATACLYSM INCOMING!"
        phase == DragonPhase.BREATHING_FIRE -> "MYTHIC WYRM — BRACE OR FLEE!"
        else -> "MYTHIC CRIMSON WYRM • TRUCE: TEAM UP!"
    }
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = IronObsidian.copy(alpha = 0.90f),
        border = BorderStroke(
            width = 1.5.dp,
            brush = Brush.horizontalGradient(
                colors = if (danger) {
                    listOf(ArterialCrimson, BalanceAmber, ArterialCrimson)
                } else {
                    listOf(ArterialCrimson.copy(alpha = 0.8f), ForgedGold, ArterialCrimson.copy(alpha = 0.8f))
                },
            ),
        ),
        modifier = modifier
            .widthIn(max = 460.dp)
            .fillMaxWidth(0.78f)
            .shadow(10.dp, RoundedCornerShape(8.dp), ambientColor = ArterialCrimson)
            .testTag("arena_dragon_boss_bar"),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(20.dp)
                            .background(ArterialCrimson.copy(alpha = 0.25f), CircleShape)
                            .border(1.dp, if (danger) BalanceAmber else ArterialCrimson, CircleShape),
                    ) {
                        Icon(
                            imageVector = Icons.Default.LocalFireDepartment,
                            contentDescription = "Red Dragon",
                            tint = if (danger) BalanceAmber else ArterialCrimson,
                            modifier = Modifier.size(13.dp),
                        )
                    }
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.1.sp,
                        ),
                        color = if (danger) BalanceAmber else ForgedGold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Text(
                    text = "${(hp * 100f).roundToInt()}%",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.ExtraBold,
                    ),
                    color = ParchmentBright,
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(10.dp)
                    .clip(RoundedCornerShape(5.dp))
                    .background(Color(0xFF1A0909))
                    .border(0.75.dp, ForgedGold.copy(alpha = 0.35f), RoundedCornerShape(5.dp)),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(hp.coerceIn(0f, 1f))
                        .height(10.dp)
                        .background(
                            brush = Brush.horizontalGradient(
                                colors = if (danger) {
                                    listOf(Color(0xFFFF3D00), BalanceAmber, Color(0xFFFFE57F))
                                } else {
                                    listOf(Color(0xFF5A0A0E), ArterialCrimson, Color(0xFFFF6D3A))
                                },
                            ),
                            shape = RoundedCornerShape(5.dp),
                        ),
                )
            }
        }
    }
}

@Composable
private fun DragonActionOverlays(
    viewModel: GameViewModel,
    modifier: Modifier = Modifier,
) {
    val hud by viewModel.hudState.collectAsStateWithLifecycle()
    if (!hud.dragonActive || hud.boutOutcome != BoutOutcome.NONE || hud.isPaused) return

    if (hud.localRespawnTimer > 0f) {
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = IronObsidian.copy(alpha = 0.88f),
            border = BorderStroke(1.5.dp, VictoryEmerald),
            modifier = modifier
                .shadow(12.dp, RoundedCornerShape(12.dp), ambientColor = VictoryEmerald)
                .testTag("dragon_respawn_banner"),
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 14.dp),
            ) {
                Text(
                    text = "RESPAWNING",
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.Black,
                        letterSpacing = 2.4.sp,
                    ),
                    color = VictoryEmerald,
                )
                Text(
                    text = "Returning to battle in ${"%.1f".format(hud.localRespawnTimer)}s",
                    style = MaterialTheme.typography.bodySmall,
                    color = ParchmentBright,
                )
            }
        }
        return
    }

    if (hud.dragonMountStage == 2) {
        val pulseTransition = rememberInfiniteTransition(label = "hold_on_pulse")
        val dangerPulse by pulseTransition.animateFloat(
            initialValue = 0.65f,
            targetValue = 1.0f,
            animationSpec = infiniteRepeatable(
                animation = tween(220),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "grip_danger",
        )
        val grip = hud.dragonMountGrip.coerceIn(0f, 1f)
        val stab = hud.dragonMountStabProgress.coerceIn(0f, 1f)
        val gripColor = when {
            grip > 0.52f -> VictoryEmerald
            grip > 0.28f -> BalanceAmber
            else -> ArterialCrimson
        }
        Box(
            modifier = modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(bottom = 26.dp),
            contentAlignment = Alignment.BottomCenter,
        ) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = IronObsidian.copy(alpha = 0.92f),
                border = BorderStroke(
                    2.dp,
                    if (grip < 0.30f) ArterialCrimson.copy(alpha = dangerPulse) else ForgedGold.copy(alpha = 0.9f),
                ),
                modifier = Modifier
                    .widthIn(max = 360.dp)
                    .fillMaxWidth(0.86f)
                    .shadow(18.dp, RoundedCornerShape(16.dp), ambientColor = gripColor)
                    .testTag("dragon_struggle_panel"),
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    // Grip meter
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = if (grip < 0.30f) "SLIPPING! GRIP" else "WYRM GRIP",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Black,
                                letterSpacing = 1.1.sp,
                            ),
                            color = gripColor,
                        )
                        Text(
                            text = "${(grip * 100f).roundToInt()}%",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold),
                            color = ParchmentBright,
                        )
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(10.dp)
                            .clip(RoundedCornerShape(5.dp))
                            .background(Color(0xFF1A0F0E)),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(grip)
                                .height(10.dp)
                                .background(gripColor, RoundedCornerShape(5.dp)),
                        )
                    }

                    // Stab finisher progress meter
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = "PLUNGE STRIKE (-50% HP)",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.0.sp,
                            ),
                            color = ForgedGold,
                        )
                        Text(
                            text = "${(stab * 100f).roundToInt()}%",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold),
                            color = ForgedGold,
                        )
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(Color(0xFF1A140B)),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(stab)
                                .height(8.dp)
                                .background(
                                    Brush.horizontalGradient(listOf(BalanceAmber, ForgedGold, Color(0xFFFFF3C4))),
                                    RoundedCornerShape(4.dp),
                                ),
                        )
                    }

                    // Giant rapid-tap button (registers immediately on finger-down so fast spam never drops)
                    var holdPressed by remember { mutableStateOf(false) }
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = when {
                            holdPressed -> ForgedGold.copy(alpha = 0.92f)
                            grip < 0.30f -> ArterialCrimson
                            else -> Color(0xFF8B1E0D)
                        },
                        border = BorderStroke(2.dp, ForgedGold.copy(alpha = dangerPulse)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(60.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .pointerInput(Unit) {
                                detectTapGestures(
                                    onPress = {
                                        holdPressed = true
                                        viewModel.onDragonMountHoldTap()
                                        tryAwaitRelease()
                                        holdPressed = false
                                    },
                                )
                            }
                            .testTag("dragon_hold_on_button"),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxSize(),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Default.Bolt,
                                contentDescription = "Spam to hold on",
                                tint = if (holdPressed) IronObsidian else ForgedGold,
                                modifier = Modifier.size(24.dp),
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "SPAM! HOLD ON!",
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontWeight = FontWeight.Black,
                                    letterSpacing = 1.8.sp,
                                ),
                                color = if (holdPressed) IronObsidian else Color(0xFFFFF3C4),
                            )
                        }
                    }
                }
            }
        }
        return
    }

    if (hud.dragonCanMount && !hud.dragonMounted) {
        val pulseTransition = rememberInfiniteTransition(label = "dragon_mount_pulse")
        val pulseAlpha by pulseTransition.animateFloat(
            initialValue = 0.72f,
            targetValue = 1.0f,
            animationSpec = infiniteRepeatable(
                animation = tween(460),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "mount_alpha",
        )
        Box(
            modifier = modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(bottom = 112.dp),
            contentAlignment = Alignment.BottomCenter,
        ) {
            Button(
                onClick = { viewModel.triggerDragonMount() },
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0xFF8B1E0D).copy(alpha = 0.94f),
                    contentColor = Color(0xFFFFF3C4),
                ),
                border = BorderStroke(2.dp, ForgedGold.copy(alpha = pulseAlpha)),
                modifier = Modifier
                    .height(54.dp)
                    .shadow(14.dp, RoundedCornerShape(14.dp), ambientColor = ForgedGold)
                    .testTag("dragon_mount_button"),
            ) {
                Icon(
                    imageVector = Icons.Default.Bolt,
                    contentDescription = "Leap on Dragon",
                    tint = ForgedGold,
                    modifier = Modifier.size(22.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Column(horizontalAlignment = Alignment.Start) {
                    Text(
                        text = "LEAP ON WYRM",
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontWeight = FontWeight.Black,
                            letterSpacing = 1.4.sp,
                        ),
                        color = Color(0xFFFFF3C4),
                    )
                    Text(
                        text = "BACKSTAB  •  HOLD ON TO WIN",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 9.sp,
                            letterSpacing = 0.9.sp,
                        ),
                        color = ForgedGold,
                    )
                }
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
                playerCanGuard = hud.localCanGuard,
                playerWeaponArmSevered = hud.localWeaponArmSevered,
                kickReady = hud.localKickReady,
                playerGuard = hud.localGuard,
                enemyGrip = hud.enemyGrip,
                enemyCanHalfSword = hud.enemyCanHalfSword,
                enemyCanGuard = hud.enemyCanGuard,
                enemyWeaponArmSevered = hud.enemyWeaponArmSevered,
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
            playerCanGuard = true,
            playerWeaponArmSevered = false,
            kickReady = true,
            playerGuard = false,
            enemyGrip = GripMode.STANDARD,
            enemyCanHalfSword = true,
            enemyCanGuard = true,
            enemyWeaponArmSevered = false,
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
                        label = when {
                            ui.playerWeaponArmSevered -> "DISARMED"
                            ui.playerGrip == GripMode.HALF_SWORD -> stringResource(R.string.action_half_sword)
                            else -> "1H GRIP"
                        },
                        active = ui.playerGrip == GripMode.HALF_SWORD && !ui.playerWeaponArmSevered,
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
                    enabled = ui.playerCanGuard,
                    disabledLabel = if (ui.playerWeaponArmSevered) "ARMLESS" else "DISARMED",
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
                .background(IronObsidian.copy(alpha = 0.80f)),
            contentAlignment = Alignment.Center,
        ) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = IronCharcoal,
                border = BorderStroke(
                    width = 1.5.dp,
                    brush = Brush.verticalGradient(
                        colors = listOf(ForgedGold, IronBorder, ForgedGold.copy(alpha = 0.45f)),
                    ),
                ),
                modifier = Modifier
                    .padding(24.dp)
                    .widthIn(max = 380.dp)
                    .fillMaxWidth()
                    .shadow(18.dp, RoundedCornerShape(14.dp)),
            ) {
                Column(
                    modifier = Modifier
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(Color(0xFF231B18), IronCharcoal, IronObsidian),
                            ),
                        )
                        .verticalScroll(rememberScrollState())
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(54.dp)
                            .clip(CircleShape)
                            .background(Oxblood.copy(alpha = 0.85f))
                            .border(1.5.dp, ForgedGold, CircleShape),
                    ) {
                        Icon(
                            imageVector = Icons.Default.Pause,
                            contentDescription = null,
                            tint = ForgedGold,
                            modifier = Modifier.size(28.dp),
                        )
                    }
                    Text(
                        text = "PAUSED",
                        style = MaterialTheme.typography.headlineLarge.copy(
                            letterSpacing = 4.sp,
                            fontWeight = FontWeight.Black,
                        ),
                        color = ForgedGold,
                    )
                    Button(
                        onClick = { viewModel.togglePause() },
                        colors = ButtonDefaults.buttonColors(containerColor = Oxblood, contentColor = ParchmentBright),
                        border = BorderStroke(1.5.dp, ForgedGold),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.fillMaxWidth().height(50.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Default.PlayArrow,
                            contentDescription = null,
                            tint = ForgedGold,
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("RESUME DUEL", style = MaterialTheme.typography.labelLarge.copy(letterSpacing = 1.6.sp))
                    }
                    if (!hud.isMultiplayer) {
                        OutlinedButton(
                            onClick = { viewModel.rematch() },
                            border = BorderStroke(1.dp, ForgedGold.copy(alpha = 0.55f)),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.fillMaxWidth().height(48.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = null,
                                tint = ForgedGold,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("RESTART BOUT", style = MaterialTheme.typography.labelLarge.copy(letterSpacing = 1.2.sp), color = ParchmentBright)
                        }
                        if (!hud.isLocalPvp) {
                            OutlinedButton(
                                onClick = { onShowCheatsDialog(true) },
                                border = BorderStroke(1.dp, if (cheats.unlocked) ForgedGold else IronBorder),
                                shape = RoundedCornerShape(8.dp),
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
                                    style = MaterialTheme.typography.labelLarge.copy(letterSpacing = 1.2.sp),
                                    color = if (cheats.unlocked) ForgedGold else ParchmentBright,
                                )
                            }
                        }
                    }
                    OutlinedButton(
                        onClick = { onShowSettingsDialog(true) },
                        border = BorderStroke(1.dp, IronBorder),
                        shape = RoundedCornerShape(8.dp),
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
                            style = MaterialTheme.typography.labelLarge.copy(letterSpacing = 1.2.sp),
                            color = ParchmentBright,
                        )
                    }
                    OutlinedButton(
                        onClick = { viewModel.yieldBout() },
                        border = BorderStroke(1.dp, ArterialCrimson.copy(alpha = 0.55f)),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.fillMaxWidth().height(48.dp),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ExitToApp,
                            contentDescription = null,
                            tint = ArterialCrimson,
                            modifier = Modifier.size(17.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("YIELD", style = MaterialTheme.typography.labelLarge.copy(letterSpacing = 1.2.sp), color = ArterialCrimson)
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
    badgeLabel: String? = null,
    hp: Float,
    stamina: Float,
    balance: Float,
    bleeding: Boolean,
    isPlayer: Boolean,
    highlightLocal: Boolean = isPlayer,
    modifier: Modifier = Modifier,
) {
    val accent = if (isPlayer) ForgedGold else ArterialCrimson
    val lowHp = hp < 0.28f
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = IronObsidian.copy(alpha = 0.78f),
        border = BorderStroke(
            width = 1.dp,
            brush = Brush.horizontalGradient(
                colors = if (isPlayer) {
                    listOf(accent.copy(alpha = if (lowHp) 0.95f else 0.72f), IronBorder.copy(alpha = 0.55f))
                } else {
                    listOf(IronBorder.copy(alpha = 0.55f), accent.copy(alpha = if (lowHp) 0.95f else 0.72f))
                },
            ),
        ),
        modifier = modifier.shadow(6.dp, RoundedCornerShape(10.dp)),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
            horizontalAlignment = if (isPlayer) Alignment.Start else Alignment.End,
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                if (isPlayer) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        if (badgeLabel != null) {
                            Surface(
                                shape = RoundedCornerShape(4.dp),
                                color = accent.copy(alpha = 0.22f),
                                border = BorderStroke(1.dp, accent.copy(alpha = 0.8f)),
                            ) {
                                Text(
                                    text = badgeLabel,
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Black, fontSize = 9.sp),
                                    color = accent,
                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                                )
                            }
                        }
                        Text(
                            text = name,
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = 0.9.sp,
                            ),
                            color = if (highlightLocal) ForgedGold else ParchmentBright,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (bleeding) {
                            Icon(
                                imageVector = Icons.Default.WaterDrop,
                                contentDescription = "Bleeding",
                                tint = ArterialCrimson,
                                modifier = Modifier.size(13.dp),
                            )
                        }
                    }
                    Text(
                        text = "${(hp * 100f).roundToInt()}%",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = if (lowHp) ArterialCrimson else ParchmentBright,
                    )
                } else {
                    Text(
                        text = "${(hp * 100f).roundToInt()}%",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = if (lowHp) ArterialCrimson else ParchmentBright,
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.End,
                        modifier = Modifier.weight(1f),
                    ) {
                        if (bleeding) {
                            Icon(
                                imageVector = Icons.Default.WaterDrop,
                                contentDescription = "Bleeding",
                                tint = ArterialCrimson,
                                modifier = Modifier.size(13.dp),
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                        }
                        Text(
                            text = name,
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = 0.9.sp,
                            ),
                            color = if (highlightLocal) ForgedGold else ParchmentBright,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (badgeLabel != null) {
                            Spacer(modifier = Modifier.width(5.dp))
                            Surface(
                                shape = RoundedCornerShape(4.dp),
                                color = accent.copy(alpha = 0.22f),
                                border = BorderStroke(1.dp, accent.copy(alpha = 0.8f)),
                            ) {
                                Text(
                                    text = badgeLabel,
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Black, fontSize = 9.sp),
                                    color = accent,
                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                                )
                            }
                        }
                    }
                }
            }

            // Main sculpted HP meter
            MeterBar(
                value = hp,
                color = ArterialCrimson,
                endColor = Color(0xFFE84C3D),
                heightDp = 9,
                invert = !isPlayer,
            )

            // Dual micro-bars (Stamina + Balance) with subtle subtitle
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (isPlayer) {
                    MeterBar(
                        value = stamina,
                        color = StaminaOlive,
                        endColor = Color(0xFF9AC257),
                        heightDp = 4,
                        invert = false,
                        modifier = Modifier.weight(1f),
                    )
                    MeterBar(
                        value = balance,
                        color = BalanceAmber,
                        endColor = Color(0xFFFFD54F),
                        heightDp = 4,
                        invert = false,
                        modifier = Modifier.weight(1f),
                    )
                } else {
                    MeterBar(
                        value = balance,
                        color = BalanceAmber,
                        endColor = Color(0xFFFFD54F),
                        heightDp = 4,
                        invert = true,
                        modifier = Modifier.weight(1f),
                    )
                    MeterBar(
                        value = stamina,
                        color = StaminaOlive,
                        endColor = Color(0xFF9AC257),
                        heightDp = 4,
                        invert = true,
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, letterSpacing = 0.4.sp),
                color = ParchmentDim,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun MeterBar(
    value: Float,
    color: Color,
    endColor: Color = color,
    heightDp: Int,
    invert: Boolean,
    modifier: Modifier = Modifier,
) {
    val bgColor = Color(0xFF141110)
    val borderCol = Color(0xFF3E342D)
    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(heightDp.dp),
    ) {
        val r = CornerRadius(heightDp.dp.toPx() * 0.45f, heightDp.dp.toPx() * 0.45f)
        drawRoundRect(
            color = bgColor,
            topLeft = Offset.Zero,
            size = size,
            cornerRadius = r,
        )
        val frac = value.coerceIn(0f, 1f)
        val fillW = size.width * frac
        if (fillW > 1f) {
            val left = if (invert) size.width - fillW else 0f
            drawRoundRect(
                brush = Brush.horizontalGradient(
                    colors = if (invert) listOf(endColor, color) else listOf(color, endColor),
                    startX = left,
                    endX = left + fillW,
                ),
                topLeft = Offset(left, 0f),
                size = Size(fillW, size.height),
                cornerRadius = r,
            )
            // Crisp specular top sheen
            drawRoundRect(
                color = Color.White.copy(alpha = 0.22f),
                topLeft = Offset(left + 1f, 0.5f),
                size = Size((fillW - 2f).coerceAtLeast(0f), size.height * 0.34f),
                cornerRadius = r,
            )
        }
        drawRoundRect(
            color = borderCol.copy(alpha = 0.7f),
            topLeft = Offset.Zero,
            size = size,
            cornerRadius = r,
            style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1f),
        )
    }
}

@Composable
private fun FootworkSlider(onMoveChange: (Float) -> Unit) {
    var knobOffsetX by remember { mutableFloatStateOf(0f) }
    val maxDragPx = with(LocalDensity.current) { 48.dp.toPx() }
    val active = kotlin.math.abs(knobOffsetX) > 4f

    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = "FOOTWORK",
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 9.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.6.sp,
            ),
            color = if (active) ForgedGold else ParchmentMuted.copy(alpha = 0.80f),
            modifier = Modifier.padding(bottom = 5.dp),
        )
        Surface(
            shape = RoundedCornerShape(32.dp),
            color = IronObsidian.copy(alpha = 0.80f),
            border = BorderStroke(1.25.dp, if (active) ForgedGold else ForgedGold.copy(alpha = 0.45f)),
            modifier = Modifier
                .width(146.dp)
                .height(60.dp)
                .shadow(8.dp, RoundedCornerShape(32.dp))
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
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp)
                        .height(3.dp)
                        .background(ForgedGold.copy(alpha = 0.22f), RoundedCornerShape(2.dp)),
                )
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
                        tint = if (knobOffsetX < -6f) ForgedGold else ParchmentDim,
                        modifier = Modifier.size(20.dp),
                    )
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = null,
                        tint = if (knobOffsetX > 6f) ForgedGold else ParchmentDim,
                        modifier = Modifier.size(20.dp),
                    )
                }
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .offset { IntOffset(knobOffsetX.roundToInt(), 0) }
                        .size(46.dp)
                        .shadow(6.dp, CircleShape)
                        .clip(CircleShape)
                        .background(
                            Brush.radialGradient(
                                colors = listOf(Color(0xFFFFE082), ForgedGold, Color(0xFF8B651D)),
                            ),
                        )
                        .border(2.dp, IronObsidian, CircleShape),
                ) {
                    Box(
                        modifier = Modifier
                            .size(16.dp)
                            .clip(CircleShape)
                            .border(1.5.dp, IronObsidian.copy(alpha = 0.55f), CircleShape),
                    )
                }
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
        shape = RoundedCornerShape(8.dp),
        color = when {
            !enabled -> IronCharcoal.copy(alpha = 0.40f)
            active -> ForgedGold.copy(alpha = 0.94f)
            else -> IronObsidian.copy(alpha = 0.84f)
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
            .shadow(if (active) 6.dp else 2.dp, RoundedCornerShape(8.dp))
            .testTag(tag),
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 13.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp,
                ),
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
    accent: Color,
    icon: (@Composable () -> Unit)? = null,
    onClick: () -> Unit,
    tag: String,
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .height(48.dp)
            .shadow(if (enabled) 6.dp else 0.dp, RoundedCornerShape(8.dp))
            .clip(RoundedCornerShape(8.dp))
            .background(
                if (enabled) {
                    Brush.verticalGradient(listOf(Oxblood, Color(0xFF470D10)))
                } else {
                    Brush.verticalGradient(listOf(IronCharcoal.copy(alpha = 0.55f), IronObsidian.copy(alpha = 0.55f)))
                },
            )
            .border(1.25.dp, if (enabled) accent else IronBorder, RoundedCornerShape(8.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 14.dp)
            .testTag(tag),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(if (icon != null) 5.dp else 0.dp),
        ) {
            icon?.invoke()
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.1.sp,
                ),
                color = if (enabled) ParchmentBright else ParchmentDim,
            )
        }
    }
}

@Composable
private fun GuardHoldButton(
    active: Boolean,
    enabled: Boolean = true,
    disabledLabel: String = "ARMLESS",
    onGuardChange: (Boolean) -> Unit,
) {
    var pressed by remember { mutableStateOf(false) }
    val engaged = enabled && (active || pressed)
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .width(136.dp)
            .height(52.dp)
            .shadow(if (engaged) 10.dp else if (enabled) 4.dp else 0.dp, RoundedCornerShape(9.dp), ambientColor = ForgedGold)
            .clip(RoundedCornerShape(9.dp))
            .background(
                when {
                    !enabled -> Brush.verticalGradient(listOf(Color(0xFF281715).copy(alpha = 0.72f), IronObsidian.copy(alpha = 0.78f)))
                    engaged -> Brush.verticalGradient(listOf(ForgedGold.copy(alpha = 0.42f), Color(0xFF3E2D0D)))
                    else -> Brush.verticalGradient(listOf(IronCharcoal.copy(alpha = 0.90f), IronObsidian.copy(alpha = 0.92f)))
                },
            )
            .border(
                1.5.dp,
                when {
                    !enabled -> ArterialCrimson.copy(alpha = 0.38f)
                    engaged -> ForgedGold
                    else -> ForgedGold.copy(alpha = 0.45f)
                },
                RoundedCornerShape(9.dp),
            )
            .then(
                if (enabled) {
                    Modifier.pointerInput(enabled) {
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
                } else {
                    Modifier
                },
            )
            .testTag("guard_hold_button"),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            Icon(
                imageVector = if (enabled) Icons.Default.Shield else Icons.Default.Close,
                contentDescription = if (enabled) stringResource(R.string.action_guard) else disabledLabel,
                tint = when {
                    !enabled -> ArterialCrimson.copy(alpha = 0.78f)
                    engaged -> ForgedGold
                    else -> ParchmentMuted
                },
                modifier = Modifier.size(19.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = if (enabled) stringResource(R.string.action_guard) else disabledLabel,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = if (enabled) 1.6.sp else 1.1.sp,
                ),
                color = when {
                    !enabled -> ArterialCrimson.copy(alpha = 0.85f)
                    engaged -> ForgedGold
                    else -> ParchmentBright
                },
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
            .background(IronObsidian.copy(alpha = 0.80f)),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = IronCharcoal,
            border = BorderStroke(1.75.dp, if (isVictory || hud.isLocalPvp) ForgedGold else ArterialCrimson),
            modifier = Modifier
                .padding(24.dp)
                .widthIn(max = 410.dp)
                .fillMaxWidth()
                .shadow(20.dp, RoundedCornerShape(14.dp)),
        ) {
            Column(
                modifier = Modifier
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                (if (isVictory || hud.isLocalPvp) ForgedGold else ArterialCrimson).copy(alpha = 0.14f),
                                IronCharcoal,
                                IronObsidian,
                            ),
                        ),
                    )
                    .verticalScroll(rememberScrollState())
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(58.dp)
                        .clip(CircleShape)
                        .background(titleColor.copy(alpha = 0.18f))
                        .border(1.5.dp, titleColor, CircleShape),
                ) {
                    Icon(
                        imageVector = if (isVictory || hud.isLocalPvp) Icons.Default.EmojiEvents else Icons.Default.Close,
                        contentDescription = null,
                        tint = titleColor,
                        modifier = Modifier.size(30.dp),
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = titleText,
                    style = MaterialTheme.typography.displayMedium.copy(
                        fontWeight = FontWeight.Black,
                        letterSpacing = 3.sp,
                    ),
                    color = titleColor,
                    textAlign = TextAlign.Center,
                )
                Text(
                    text = when {
                        hud.isMultiplayer -> "ROUND ${hud.multiplayerRound}  •  ${hud.playerName} vs ${hud.enemyName}"
                        hud.isLocalPvp -> "1-PHONE DUEL  •  ${hud.playerName} vs ${hud.enemyName}"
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
                    brush = Brush.verticalGradient(
                        colors = listOf(Color.Transparent, ForgedGold.copy(alpha = 0.35f), Color.Transparent),
                    ),
                    start = Offset(midX, 0f),
                    end = Offset(midX, size.height),
                    strokeWidth = 2.5f,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(14f, 12f), 0f),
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
                    canGuard = ui.playerCanGuard,
                    weaponArmSevered = ui.playerWeaponArmSevered,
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
                    canGuard = ui.enemyCanGuard,
                    weaponArmSevered = ui.enemyWeaponArmSevered,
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
    canGuard: Boolean,
    weaponArmSevered: Boolean,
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
                    label = if (canGuard) "GRD" else "OUT",
                    active = guardActive,
                    enabled = canGuard,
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
                    label = when {
                        weaponArmSevered -> "NO ARM"
                        grip == GripMode.HALF_SWORD -> "HALF"
                        else -> "1H"
                    },
                    active = grip == GripMode.HALF_SWORD && !weaponArmSevered,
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
    enabled: Boolean = true,
    accent: androidx.compose.ui.graphics.Color,
    onHoldChange: (Boolean) -> Unit,
    tag: String,
) {
    var pressed by remember { mutableStateOf(false) }
    val engaged = enabled && (active || pressed)
    Surface(
        shape = RoundedCornerShape(6.dp),
        color = when {
            !enabled -> Color(0xFF281715).copy(alpha = 0.72f)
            engaged -> accent.copy(alpha = 0.32f)
            else -> IronCharcoal.copy(alpha = 0.82f)
        },
        border = BorderStroke(
            1.25.dp,
            when {
                !enabled -> ArterialCrimson.copy(alpha = 0.38f)
                engaged -> accent
                else -> IronBorder
            },
        ),
        modifier = Modifier
            .height(48.dp)
            .width(74.dp)
            .then(
                if (enabled) {
                    Modifier.pointerInput(enabled) {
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
                } else {
                    Modifier
                },
            )
            .testTag(tag),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier.padding(horizontal = 6.dp),
        ) {
            Icon(
                imageVector = if (enabled) Icons.Default.Shield else Icons.Default.Close,
                contentDescription = if (enabled) label else "Guard unavailable",
                tint = when {
                    !enabled -> ArterialCrimson.copy(alpha = 0.78f)
                    engaged -> accent
                    else -> ParchmentMuted
                },
                modifier = Modifier.size(14.dp),
            )
            Spacer(modifier = Modifier.width(3.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = when {
                    !enabled -> ArterialCrimson.copy(alpha = 0.85f)
                    engaged -> accent
                    else -> ParchmentBright
                },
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
