package com.example.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material.icons.filled.WifiTethering
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material.icons.outlined.SportsMartialArts
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.game.DiscoveredLanHost
import com.example.game.DuelRoom
import com.example.game.LanConnectionRole
import com.example.game.LanMultiplayerManager
import com.example.game.LanMultiplayerViewModel
import com.example.game.ProgressState
import com.example.ui.theme.ArterialCrimson
import com.example.ui.theme.ForgedGold
import com.example.ui.theme.IronBorder
import com.example.ui.theme.IronCharcoal
import com.example.ui.theme.IronObsidian
import com.example.ui.theme.IronSlate
import com.example.ui.theme.Oxblood
import com.example.ui.theme.ParchmentBright
import com.example.ui.theme.ParchmentDim
import com.example.ui.theme.ParchmentMuted
import com.example.ui.theme.VictoryEmerald
import kotlinx.coroutines.delay

@Composable
fun LanMultiplayerScreen(
    lanViewModel: LanMultiplayerViewModel,
    progress: ProgressState,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val knightName by lanViewModel.knightName.collectAsStateWithLifecycle()
    val role by lanViewModel.role.collectAsStateWithLifecycle()
    val localIp by lanViewModel.localIpAddress.collectAsStateWithLifecycle()
    val hostPort by lanViewModel.hostPort.collectAsStateWithLifecycle()
    val discoveredHosts by lanViewModel.discoveredHosts.collectAsStateWithLifecycle()
    val isDiscovering by lanViewModel.isDiscovering.collectAsStateWithLifecycle()
    val activeRoom by lanViewModel.activeRoom.collectAsStateWithLifecycle()
    val statusMessage by lanViewModel.statusMessage.collectAsStateWithLifecycle()
    val errorMessage by lanViewModel.errorMessage.collectAsStateWithLifecycle()
    val pingMs by lanViewModel.pingMs.collectAsStateWithLifecycle()
    val usingUdp by lanViewModel.usingUdp.collectAsStateWithLifecycle()

    var manualIp by remember { mutableStateOf("") }
    var copiedFeedback by remember { mutableStateOf(false) }

    LaunchedEffect(copiedFeedback) {
        if (copiedFeedback) {
            delay(1800)
            copiedFeedback = false
        }
    }

    LaunchedEffect(Unit) {
        lanViewModel.refreshNetwork()
    }

    DisposableEffect(Unit) {
        onDispose {
            lanViewModel.stopDiscovery()
        }
    }

    BackHandler {
        if (activeRoom != null) {
            lanViewModel.leaveRoomOrDisconnect()
        } else {
            lanViewModel.stopDiscovery()
            onBack()
        }
    }

    val infiniteTransition = rememberInfiniteTransition(label = "lan_fx")
    val radarSweep by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1900, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "radar_sweep",
    )
    val spinDeg by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1100, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "scan_spin",
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(IronObsidian, Color(0xFF1A1412), IronObsidian),
                ),
            ),
    ) {
        // Subtle atmospheric ember & forged-iron glow behind the lobby
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Oxblood.copy(alpha = 0.24f), Color.Transparent),
                    center = Offset(size.width * 0.18f, size.height * 0.22f),
                    radius = size.width * 0.45f,
                ),
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(ForgedGold.copy(alpha = 0.11f), Color.Transparent),
                    center = Offset(size.width * 0.85f, size.height * 0.78f),
                    radius = size.width * 0.42f,
                ),
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            // Forged top command bar
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = IronCharcoal.copy(alpha = 0.92f),
                border = BorderStroke(1.dp, ForgedGold.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        IconButton(
                            onClick = {
                                if (activeRoom != null) {
                                    lanViewModel.leaveRoomOrDisconnect()
                                } else {
                                    lanViewModel.stopDiscovery()
                                    onBack()
                                }
                            },
                            modifier = Modifier.testTag("lan_back_button"),
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = stringResource(R.string.cd_back),
                                tint = ForgedGold,
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = Oxblood.copy(alpha = 0.7f),
                            border = BorderStroke(1.dp, ForgedGold.copy(alpha = 0.55f)),
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.size(34.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Default.WifiTethering,
                                    contentDescription = null,
                                    tint = ForgedGold,
                                    modifier = Modifier.size(19.dp),
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(2.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(
                                    text = stringResource(R.string.label_lan_title),
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontWeight = FontWeight.Bold,
                                        letterSpacing = 1.2.sp,
                                    ),
                                    color = ForgedGold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                LanModeChip(
                                    role = role,
                                    hasGuest = (activeRoom?.memberUids?.size ?: 0) >= 2,
                                )
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Bolt,
                                    contentDescription = null,
                                    tint = VictoryEmerald,
                                    modifier = Modifier.size(12.dp),
                                )
                                Text(
                                    text = "Direct UDP Fast-Link  •  No Account  •  ${progress.selectedPlayerTier.title}  •  ${progress.selectedWeapon.displayName}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ParchmentMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(end = 4.dp),
                    ) {
                        if (activeRoom != null && pingMs != null) {
                            LanPingQualityBadge(
                                pingMs = pingMs!!,
                                usingUdp = usingUdp,
                                modifier = Modifier.testTag("lan_lobby_ping_badge"),
                            )
                        }
                        OutlinedButton(
                            onClick = { lanViewModel.refreshNetwork() },
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(
                                1.dp,
                                if (isDiscovering) VictoryEmerald.copy(alpha = 0.7f) else ForgedGold.copy(alpha = 0.65f),
                            ),
                            contentPadding = PaddingValues(horizontal = 12.dp),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("lan_refresh_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = "Scan for nearby duels",
                                tint = if (isDiscovering) VictoryEmerald else ForgedGold,
                                modifier = Modifier
                                    .size(18.dp)
                                    .rotate(if (isDiscovering) spinDeg else 0f),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (isDiscovering) "SCANNING" else "SCAN",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = if (isDiscovering) VictoryEmerald else ForgedGold,
                            )
                        }
                    }
                }
            }

            // Crisp feedback / error toast bar
            val feedback = errorMessage ?: statusMessage
            AnimatedVisibility(
                visible = !feedback.isNullOrBlank(),
                enter = fadeIn(tween(180)),
                exit = fadeOut(tween(180)),
            ) {
                val isErr = errorMessage != null
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = if (isErr) ArterialCrimson.copy(alpha = 0.2f) else ForgedGold.copy(alpha = 0.13f),
                    border = BorderStroke(1.dp, if (isErr) ArterialCrimson.copy(alpha = 0.85f) else ForgedGold.copy(alpha = 0.55f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(start = 12.dp, end = 4.dp, top = 2.dp, bottom = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(
                                imageVector = if (isErr) Icons.Default.ErrorOutline else Icons.Default.Wifi,
                                contentDescription = null,
                                tint = if (isErr) ArterialCrimson else ForgedGold,
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                text = feedback.orEmpty(),
                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                                color = ParchmentBright,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        IconButton(onClick = { lanViewModel.clearMessages() }) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Dismiss message",
                                tint = ParchmentMuted,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            }

            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
            ) {
                val wide = maxWidth >= 600.dp
                if (wide) {
                    Row(
                        modifier = Modifier.fillMaxSize(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Column(
                            modifier = Modifier
                                .weight(0.50f)
                                .fillMaxHeight()
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            LanKnightIdentityAndPitPanel(
                                knightName = knightName,
                                onNameChange = { lanViewModel.updateKnightName(it, progress) },
                                progress = progress,
                                role = role,
                                localIp = localIp,
                                hostPort = hostPort,
                                activeRoom = activeRoom,
                                localUid = lanViewModel.localUid,
                                pingMs = pingMs,
                                usingUdp = usingUdp,
                                copiedFeedback = copiedFeedback,
                                onCopyIp = {
                                    val textToCopy = if (hostPort == LanMultiplayerManager.DEFAULT_PORT) {
                                        localIp
                                    } else {
                                        "$localIp:$hostPort"
                                    }
                                    copyLanIp(context, textToCopy)
                                    copiedFeedback = true
                                },
                                onStartHost = { lanViewModel.startHosting(progress) },
                                onToggleReady = { lanViewModel.toggleReady() },
                                onLaunchDuel = { lanViewModel.launchDuel() },
                                onLeaveRoom = { lanViewModel.leaveRoomOrDisconnect() },
                            )
                        }

                        Column(
                            modifier = Modifier
                                .weight(0.50f)
                                .fillMaxHeight()
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            LanRadarAndJoinPanel(
                                role = role,
                                discoveredHosts = discoveredHosts,
                                isDiscovering = isDiscovering,
                                radarSweep = radarSweep,
                                manualIp = manualIp,
                                onManualIpChange = { manualIp = it },
                                onJoinDiscovered = { lanViewModel.joinDiscovered(it, progress) },
                                onJoinManual = { lanViewModel.joinManualIp(manualIp, progress) },
                            )
                        }
                    }
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        LanKnightIdentityAndPitPanel(
                            knightName = knightName,
                            onNameChange = { lanViewModel.updateKnightName(it, progress) },
                            progress = progress,
                            role = role,
                            localIp = localIp,
                            hostPort = hostPort,
                            activeRoom = activeRoom,
                            localUid = lanViewModel.localUid,
                            pingMs = pingMs,
                            usingUdp = usingUdp,
                            copiedFeedback = copiedFeedback,
                            onCopyIp = {
                                val textToCopy = if (hostPort == LanMultiplayerManager.DEFAULT_PORT) {
                                    localIp
                                } else {
                                    "$localIp:$hostPort"
                                }
                                copyLanIp(context, textToCopy)
                                copiedFeedback = true
                            },
                            onStartHost = { lanViewModel.startHosting(progress) },
                            onToggleReady = { lanViewModel.toggleReady() },
                            onLaunchDuel = { lanViewModel.launchDuel() },
                            onLeaveRoom = { lanViewModel.leaveRoomOrDisconnect() },
                        )
                        LanRadarAndJoinPanel(
                            role = role,
                            discoveredHosts = discoveredHosts,
                            isDiscovering = isDiscovering,
                            radarSweep = radarSweep,
                            manualIp = manualIp,
                            onManualIpChange = { manualIp = it },
                            onJoinDiscovered = { lanViewModel.joinDiscovered(it, progress) },
                            onJoinManual = { lanViewModel.joinManualIp(manualIp, progress) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LanModeChip(role: LanConnectionRole, hasGuest: Boolean) {
    val (label, tint) = when {
        role == LanConnectionRole.HOST && hasGuest -> "READY TO DUEL" to VictoryEmerald
        role == LanConnectionRole.HOST -> "HOSTING" to ForgedGold
        role == LanConnectionRole.GUEST -> "CONNECTED" to VictoryEmerald
        else -> "OFFLINE LAN" to ParchmentMuted
    }
    Surface(
        shape = RoundedCornerShape(4.dp),
        color = tint.copy(alpha = 0.16f),
        border = BorderStroke(1.dp, tint.copy(alpha = 0.55f)),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.7.sp,
                fontSize = 10.sp,
            ),
            color = tint,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
        )
    }
}

@Composable
private fun LanPingQualityBadge(
    pingMs: Int,
    usingUdp: Boolean,
    modifier: Modifier = Modifier,
) {
    val pingColor = when {
        pingMs < 45 -> VictoryEmerald
        pingMs < 110 -> ForgedGold
        else -> ArterialCrimson
    }
    val quality = when {
        pingMs < 45 -> "FAST"
        pingMs < 110 -> "GOOD"
        else -> "HIGH"
    }
    Surface(
        shape = RoundedCornerShape(6.dp),
        color = pingColor.copy(alpha = 0.14f),
        border = BorderStroke(1.dp, pingColor.copy(alpha = 0.65f)),
        modifier = modifier,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
        ) {
            Icon(
                imageVector = Icons.Default.Wifi,
                contentDescription = "LAN ping $pingMs ms",
                tint = pingColor,
                modifier = Modifier.size(14.dp),
            )
            Column {
                Text(
                    text = "${pingMs} ms • ${if (usingUdp) "UDP" else "TCP"}",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, fontSize = 10.sp),
                    color = pingColor,
                )
                Text(
                    text = quality,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp, letterSpacing = 0.6.sp),
                    color = pingColor.copy(alpha = 0.85f),
                )
            }
        }
    }
}

@Composable
private fun LanKnightIdentityAndPitPanel(
    knightName: String,
    onNameChange: (String) -> Unit,
    progress: ProgressState,
    role: LanConnectionRole,
    localIp: String,
    hostPort: Int,
    activeRoom: DuelRoom?,
    localUid: String,
    pingMs: Int?,
    usingUdp: Boolean,
    copiedFeedback: Boolean,
    onCopyIp: () -> Unit,
    onStartHost: () -> Unit,
    onToggleReady: () -> Unit,
    onLaunchDuel: () -> Unit,
    onLeaveRoom: () -> Unit,
) {
    // Compact Identity & Loadout strip
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = IronCharcoal.copy(alpha = 0.94f),
        border = BorderStroke(1.dp, IronBorder),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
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
                    Icon(
                        imageVector = Icons.Default.Person,
                        contentDescription = null,
                        tint = ForgedGold,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = "YOUR KNIGHT",
                        style = MaterialTheme.typography.labelLarge.copy(letterSpacing = 1.sp),
                        color = ForgedGold,
                    )
                }
                Surface(
                    shape = RoundedCornerShape(4.dp),
                    color = IronSlate,
                    border = BorderStroke(1.dp, IronBorder),
                ) {
                    Text(
                        text = "${progress.selectedPlayerTier.title} • ${progress.selectedWeapon.displayName}",
                        style = MaterialTheme.typography.labelSmall,
                        color = ParchmentMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                    )
                }
            }
            OutlinedTextField(
                value = knightName,
                onValueChange = onNameChange,
                singleLine = true,
                enabled = activeRoom == null || activeRoom.status == "waiting",
                label = { Text("Battle Name", style = MaterialTheme.typography.labelSmall) },
                shape = RoundedCornerShape(8.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = ForgedGold,
                    unfocusedBorderColor = IronBorder,
                    focusedTextColor = ParchmentBright,
                    unfocusedTextColor = ParchmentBright,
                    focusedLabelColor = ForgedGold,
                    unfocusedLabelColor = ParchmentMuted,
                    focusedContainerColor = IronSlate.copy(alpha = 0.5f),
                    unfocusedContainerColor = IronSlate.copy(alpha = 0.35f),
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("lan_knight_name_input"),
            )
        }
    }

    if (activeRoom == null) {
        // Dramatic Host Duel Pit card
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = Color.Transparent,
            border = BorderStroke(1.5.dp, ForgedGold.copy(alpha = 0.65f)),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color(0xFF2E1513), IronCharcoal),
                        ),
                    )
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = Oxblood.copy(alpha = 0.85f),
                        border = BorderStroke(1.dp, ForgedGold.copy(alpha = 0.7f)),
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.size(38.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Default.WifiTethering,
                                contentDescription = null,
                                tint = ForgedGold,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "HOST A DUEL PIT",
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.sp,
                            ),
                            color = ForgedGold,
                        )
                        Text(
                            text = "Create a local arena on your Wi-Fi or Hotspot",
                            style = MaterialTheme.typography.bodySmall,
                            color = ParchmentMuted,
                        )
                    }
                }

                // Compact IP preview row
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = IronObsidian.copy(alpha = 0.65f),
                    border = BorderStroke(1.dp, IronBorder),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = "THIS DEVICE IP",
                            style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.8.sp),
                            color = ParchmentDim,
                        )
                        Text(
                            text = localIp,
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                            ),
                            color = ParchmentBright,
                        )
                    }
                }

                Button(
                    onClick = onStartHost,
                    shape = RoundedCornerShape(8.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Oxblood,
                        contentColor = ParchmentBright,
                    ),
                    border = BorderStroke(1.5.dp, ForgedGold),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("lan_host_duel_button"),
                ) {
                    Icon(
                        imageVector = Icons.Default.WifiTethering,
                        contentDescription = null,
                        tint = ForgedGold,
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "HOST DUEL PIT",
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.sp,
                        ),
                    )
                }
            }
        }
    } else {
        // Active Connected / Hosting Arena Pit VS Card
        val isHost = role == LanConnectionRole.HOST
        val hasGuest = activeRoom.memberUids.size >= 2 && !activeRoom.guestName.isNullOrBlank()
        val displayAddr = if (hostPort == LanMultiplayerManager.DEFAULT_PORT) localIp else "$localIp:$hostPort"
        val isMyReady = if (isHost) activeRoom.hostReady else activeRoom.guestReady
        val bothReady = hasGuest && activeRoom.hostReady && activeRoom.guestReady

        Surface(
            shape = RoundedCornerShape(10.dp),
            color = IronCharcoal.copy(alpha = 0.96f),
            border = BorderStroke(
                1.5.dp,
                if (bothReady) VictoryEmerald.copy(alpha = 0.85f) else ForgedGold.copy(alpha = 0.75f),
            ),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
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
                        Icon(
                            imageVector = Icons.Outlined.SportsMartialArts,
                            contentDescription = null,
                            tint = ForgedGold,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = if (isHost) "YOUR HOST PIT" else "DUEL PIT LINKED",
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.9.sp,
                            ),
                            color = ForgedGold,
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(4.dp),
                        color = if (hasGuest) VictoryEmerald.copy(alpha = 0.2f) else ForgedGold.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, if (hasGuest) VictoryEmerald else ForgedGold.copy(alpha = 0.5f)),
                    ) {
                        Text(
                            text = when {
                                bothReady -> "BOTH READY"
                                hasGuest -> "2 / 2 JOINED"
                                else -> "WAITING 1 / 2"
                            },
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = if (hasGuest) VictoryEmerald else ForgedGold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        )
                    }
                }

                if (isHost) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = IronObsidian.copy(alpha = 0.75f),
                        border = BorderStroke(1.dp, ForgedGold.copy(alpha = 0.35f)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "SHARE THIS HOST IP",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        letterSpacing = 0.8.sp,
                                        fontSize = 10.sp,
                                    ),
                                    color = ParchmentDim,
                                )
                                Text(
                                    text = displayAddr,
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.Bold,
                                    ),
                                    color = ForgedGold,
                                )
                            }
                            IconButton(
                                onClick = onCopyIp,
                                modifier = Modifier.testTag("lan_copy_ip_button"),
                            ) {
                                Icon(
                                    imageVector = if (copiedFeedback) Icons.Default.Check else Icons.Default.ContentCopy,
                                    contentDescription = "Copy host IP",
                                    tint = if (copiedFeedback) VictoryEmerald else ForgedGold,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                    }
                }

                // Stylized VS match-up card
                LanMatchupFighterRow(
                    roleTag = "HOST",
                    name = if (activeRoom.hostId == localUid) "${activeRoom.hostName} (YOU)" else activeRoom.hostName,
                    gear = "${activeRoom.hostTierEnum().title} • ${activeRoom.hostWeaponEnum().displayName}",
                    ready = activeRoom.hostReady,
                    accent = ForgedGold,
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    HorizontalDivider(modifier = Modifier.weight(1f), color = IronBorder)
                    Surface(
                        shape = CircleShape,
                        color = Oxblood.copy(alpha = 0.7f),
                        border = BorderStroke(1.dp, ForgedGold.copy(alpha = 0.6f)),
                    ) {
                        Text(
                            text = "VS",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.sp,
                            ),
                            color = ForgedGold,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp),
                        )
                    }
                    HorizontalDivider(modifier = Modifier.weight(1f), color = IronBorder)
                }

                if (hasGuest) {
                    val guestLabel = if (activeRoom.guestId == localUid) {
                        "${activeRoom.guestName} (YOU)"
                    } else {
                        activeRoom.guestName.orEmpty()
                    }
                    LanMatchupFighterRow(
                        roleTag = "GUEST",
                        name = guestLabel,
                        gear = "${activeRoom.guestTierEnum().title} • ${activeRoom.guestWeaponEnum().displayName}",
                        ready = activeRoom.guestReady,
                        accent = VictoryEmerald,
                    )
                } else {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = IronSlate.copy(alpha = 0.45f),
                        border = BorderStroke(1.dp, IronBorder),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Default.Wifi,
                                contentDescription = null,
                                tint = ParchmentDim,
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                text = "Waiting for rival knight to join via Nearby Pits or enter $displayAddr",
                                style = MaterialTheme.typography.bodySmall,
                                color = ParchmentMuted,
                            )
                        }
                    }
                }

                if (hasGuest && pingMs != null) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Default.Bolt,
                            contentDescription = null,
                            tint = VictoryEmerald,
                            modifier = Modifier.size(13.dp),
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "Link Latency: $pingMs ms via ${if (usingUdp) "UDP Fast-Path" else "TCP Fallback"}",
                            style = MaterialTheme.typography.labelSmall,
                            color = ParchmentMuted,
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (isHost) {
                        Button(
                            onClick = onLaunchDuel,
                            enabled = hasGuest,
                            shape = RoundedCornerShape(8.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (bothReady) Color(0xFF1F6E42) else Oxblood,
                                contentColor = ParchmentBright,
                            ),
                            border = BorderStroke(
                                1.5.dp,
                                when {
                                    bothReady -> VictoryEmerald
                                    hasGuest -> ForgedGold
                                    else -> IronBorder
                                },
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .height(50.dp)
                                .testTag("lan_start_duel_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.SportsMartialArts,
                                contentDescription = null,
                                tint = if (bothReady) ParchmentBright else ForgedGold,
                                modifier = Modifier.size(19.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (bothReady) "START DUEL" else stringResource(R.string.action_duel),
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 0.8.sp,
                                ),
                            )
                        }
                    } else {
                        Button(
                            onClick = onToggleReady,
                            shape = RoundedCornerShape(8.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (isMyReady) VictoryEmerald.copy(alpha = 0.28f) else IronSlate,
                                contentColor = ParchmentBright,
                            ),
                            border = BorderStroke(1.5.dp, if (isMyReady) VictoryEmerald else ForgedGold),
                            modifier = Modifier
                                .weight(1f)
                                .height(50.dp)
                                .testTag("lan_ready_button"),
                        ) {
                            Icon(
                                imageVector = if (isMyReady) Icons.Default.CheckCircle else Icons.Outlined.RadioButtonUnchecked,
                                contentDescription = null,
                                tint = if (isMyReady) VictoryEmerald else ForgedGold,
                                modifier = Modifier.size(19.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (isMyReady) "READY!" else "TAP READY",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            )
                        }
                    }

                    OutlinedButton(
                        onClick = onLeaveRoom,
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, ArterialCrimson.copy(alpha = 0.75f)),
                        contentPadding = PaddingValues(horizontal = 14.dp),
                        modifier = Modifier
                            .height(50.dp)
                            .testTag("lan_leave_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Leave LAN pit",
                            tint = ArterialCrimson,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "LEAVE",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = ArterialCrimson,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LanMatchupFighterRow(
    roleTag: String,
    name: String,
    gear: String,
    ready: Boolean,
    accent: Color,
) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = IronSlate.copy(alpha = 0.85f),
        border = BorderStroke(1.dp, if (ready) VictoryEmerald.copy(alpha = 0.65f) else accent.copy(alpha = 0.35f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(9.dp),
                modifier = Modifier.weight(1f),
            ) {
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = accent.copy(alpha = 0.16f),
                    border = BorderStroke(1.dp, accent.copy(alpha = 0.5f)),
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.size(32.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Default.Shield,
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(17.dp),
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = name,
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = ParchmentBright,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        Surface(
                            shape = RoundedCornerShape(3.dp),
                            color = accent.copy(alpha = 0.18f),
                        ) {
                            Text(
                                text = roleTag,
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, letterSpacing = 0.6.sp),
                                color = accent,
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                            )
                        }
                    }
                    Text(
                        text = gear,
                        style = MaterialTheme.typography.bodySmall,
                        color = ParchmentMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Icon(
                imageVector = if (ready) Icons.Default.CheckCircle else Icons.Outlined.RadioButtonUnchecked,
                contentDescription = if (ready) "Ready" else "Not ready",
                tint = if (ready) VictoryEmerald else ParchmentDim,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@Composable
private fun LanRadarAndJoinPanel(
    role: LanConnectionRole,
    discoveredHosts: List<DiscoveredLanHost>,
    isDiscovering: Boolean,
    radarSweep: Float,
    manualIp: String,
    onManualIpChange: (String) -> Unit,
    onJoinDiscovered: (DiscoveredLanHost) -> Unit,
    onJoinManual: () -> Unit,
) {
    val canJoin = role == LanConnectionRole.NONE

    Surface(
        shape = RoundedCornerShape(10.dp),
        color = IronCharcoal.copy(alpha = 0.94f),
        border = BorderStroke(1.dp, IronBorder),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Default.Wifi,
                        contentDescription = null,
                        tint = ForgedGold,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = "NEARBY PITS",
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.9.sp,
                        ),
                        color = ForgedGold,
                    )
                }
                Surface(
                    shape = RoundedCornerShape(4.dp),
                    color = if (discoveredHosts.isNotEmpty()) VictoryEmerald.copy(alpha = 0.16f) else IronSlate,
                    border = BorderStroke(
                        1.dp,
                        if (discoveredHosts.isNotEmpty()) VictoryEmerald.copy(alpha = 0.55f) else IronBorder,
                    ),
                ) {
                    Text(
                        text = when {
                            discoveredHosts.isNotEmpty() -> "${discoveredHosts.size} FOUND"
                            isDiscovering -> "AUTO-SCANNING"
                            else -> "IDLE"
                        },
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, letterSpacing = 0.6.sp),
                        color = if (discoveredHosts.isNotEmpty()) VictoryEmerald else ParchmentMuted,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                    )
                }
            }

            if (discoveredHosts.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = IronObsidian.copy(alpha = 0.6f),
                    border = BorderStroke(1.dp, IronBorder.copy(alpha = 0.7f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.size(56.dp),
                        ) {
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                val r = size.minDimension * 0.46f
                                val center = Offset(size.width * 0.5f, size.height * 0.5f)
                                drawCircle(
                                    color = ForgedGold.copy(alpha = 0.22f),
                                    radius = r,
                                    center = center,
                                    style = Stroke(width = 1.5f),
                                )
                                drawCircle(
                                    color = ForgedGold.copy(alpha = 0.14f),
                                    radius = r * 0.62f,
                                    center = center,
                                    style = Stroke(width = 1.2f),
                                )
                                if (isDiscovering) {
                                    val pulseR = r * (0.25f + radarSweep * 0.75f)
                                    val pulseA = (1f - radarSweep).coerceIn(0f, 1f) * 0.65f
                                    drawCircle(
                                        color = VictoryEmerald.copy(alpha = pulseA),
                                        radius = pulseR,
                                        center = center,
                                        style = Stroke(width = 2.2f),
                                    )
                                }
                            }
                            Icon(
                                imageVector = Icons.Default.WifiTethering,
                                contentDescription = null,
                                tint = if (isDiscovering) VictoryEmerald else ForgedGold.copy(alpha = 0.75f),
                                modifier = Modifier.size(20.dp),
                            )
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            Text(
                                text = if (isDiscovering) "Listening on local Wi-Fi..." else "No nearby hosts detected",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = ParchmentBright,
                            )
                            Text(
                                text = "Have the host tap HOST DUEL PIT on the same Wi-Fi, or connect directly using their Host IP below.",
                                style = MaterialTheme.typography.bodySmall,
                                color = ParchmentMuted,
                            )
                        }
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(148.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(vertical = 2.dp),
                ) {
                    items(discoveredHosts, key = { "${it.host}:${it.port}" }) { host ->
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = IronSlate.copy(alpha = 0.9f),
                            border = BorderStroke(1.dp, ForgedGold.copy(alpha = 0.45f)),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(6.dp),
                                        color = VictoryEmerald.copy(alpha = 0.16f),
                                        border = BorderStroke(1.dp, VictoryEmerald.copy(alpha = 0.5f)),
                                    ) {
                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier = Modifier.size(32.dp),
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Wifi,
                                                contentDescription = null,
                                                tint = VictoryEmerald,
                                                modifier = Modifier.size(16.dp),
                                            )
                                        }
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = host.displayName,
                                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                            color = ParchmentBright,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            text = "${host.host}:${host.port}",
                                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                                            color = ParchmentMuted,
                                        )
                                    }
                                }
                                Button(
                                    onClick = { onJoinDiscovered(host) },
                                    enabled = canJoin,
                                    shape = RoundedCornerShape(8.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = Oxblood,
                                        contentColor = ParchmentBright,
                                    ),
                                    border = BorderStroke(1.dp, ForgedGold),
                                    contentPadding = PaddingValues(horizontal = 14.dp),
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("lan_join_discovered_button"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.PlayArrow,
                                        contentDescription = null,
                                        tint = ForgedGold,
                                        modifier = Modifier.size(17.dp),
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = "JOIN",
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    )
                                }
                            }
                        }
                    }
                }
            }

            HorizontalDivider(color = IronBorder)

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(
                    imageVector = Icons.Default.Link,
                    contentDescription = null,
                    tint = ForgedGold,
                    modifier = Modifier.size(16.dp),
                )
                Text(
                    text = "DIRECT IP CONNECT (HOTSPOT)",
                    style = MaterialTheme.typography.labelLarge.copy(letterSpacing = 0.7.sp),
                    color = ForgedGold,
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedTextField(
                    value = manualIp,
                    onValueChange = onManualIpChange,
                    singleLine = true,
                    enabled = canJoin,
                    shape = RoundedCornerShape(8.dp),
                    placeholder = {
                        Text(
                            text = "192.168.43.1",
                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                            color = ParchmentDim,
                        )
                    },
                    textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = ForgedGold,
                        unfocusedBorderColor = IronBorder,
                        focusedTextColor = ParchmentBright,
                        unfocusedTextColor = ParchmentBright,
                        focusedContainerColor = IronObsidian.copy(alpha = 0.55f),
                        unfocusedContainerColor = IronObsidian.copy(alpha = 0.4f),
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("lan_manual_ip_input"),
                )
                Button(
                    onClick = onJoinManual,
                    enabled = canJoin && manualIp.isNotBlank(),
                    shape = RoundedCornerShape(8.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Oxblood,
                        contentColor = ParchmentBright,
                    ),
                    border = BorderStroke(1.25.dp, if (canJoin && manualIp.isNotBlank()) ForgedGold else IronBorder),
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    modifier = Modifier
                        .height(50.dp)
                        .testTag("lan_join_manual_button"),
                ) {
                    Text(
                        text = "CONNECT",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    )
                }
            }

            // Compact 3-step micro-guide
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = IronObsidian.copy(alpha = 0.48f),
                border = BorderStroke(1.dp, IronBorder.copy(alpha = 0.55f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    LanStepPill(step = "1", label = "Same Wi-Fi\nor Hotspot", modifier = Modifier.weight(1f))
                    LanStepPill(step = "2", label = "Host taps\nHost Duel", modifier = Modifier.weight(1f))
                    LanStepPill(step = "3", label = "Guest joins\n& taps Ready", modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun LanStepPill(
    step: String,
    label: String,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.padding(horizontal = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Surface(
            shape = CircleShape,
            color = ForgedGold.copy(alpha = 0.16f),
            border = BorderStroke(1.dp, ForgedGold.copy(alpha = 0.5f)),
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.size(20.dp),
            ) {
                Text(
                    text = step,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.sp,
                    ),
                    color = ForgedGold,
                    textAlign = TextAlign.Center,
                )
            }
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, lineHeight = 12.sp),
            color = ParchmentMuted,
            maxLines = 2,
        )
    }
}

private fun copyLanIp(context: Context, value: String) {
    val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
    cb.setPrimaryClip(ClipData.newPlainText("Ironbound Host IP", value))
}
