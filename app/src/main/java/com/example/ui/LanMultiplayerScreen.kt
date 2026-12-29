package com.example.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material.icons.filled.WifiTethering
import androidx.compose.material.icons.outlined.SportsMartialArts
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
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

    var manualIp by remember { mutableStateOf("") }
    var copiedFeedback by remember { mutableStateOf(false) }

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

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(IronObsidian, IronCharcoal, IronObsidian),
                ),
            )
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        // Top header bar
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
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
                Column {
                    Text(
                        text = stringResource(R.string.label_lan_title),
                        style = MaterialTheme.typography.titleLarge,
                        color = ForgedGold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "No account needed  •  ${progress.selectedPlayerTier.title}  •  ${progress.selectedWeapon.displayName}",
                        style = MaterialTheme.typography.labelSmall,
                        color = ParchmentMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            OutlinedButton(
                onClick = { lanViewModel.refreshNetwork() },
                shape = RoundedCornerShape(6.dp),
                border = BorderStroke(1.dp, ForgedGold.copy(alpha = 0.6f)),
                modifier = Modifier
                    .height(48.dp)
                    .testTag("lan_refresh_button"),
            ) {
                Icon(
                    imageVector = Icons.Default.Refresh,
                    contentDescription = "Scan for nearby duels",
                    tint = ForgedGold,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (isDiscovering) "SCANNING" else "SCAN",
                    style = MaterialTheme.typography.labelMedium,
                    color = ForgedGold,
                )
            }
        }

        // Feedback / error banner
        val feedback = errorMessage ?: statusMessage
        if (!feedback.isNullOrBlank()) {
            val isErr = errorMessage != null
            Surface(
                shape = RoundedCornerShape(6.dp),
                color = if (isErr) ArterialCrimson.copy(alpha = 0.22f) else ForgedGold.copy(alpha = 0.14f),
                border = BorderStroke(1.dp, if (isErr) ArterialCrimson else ForgedGold.copy(alpha = 0.65f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        if (isErr) {
                            Icon(
                                imageVector = Icons.Default.ErrorOutline,
                                contentDescription = null,
                                tint = ArterialCrimson,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                        Text(
                            text = feedback,
                            style = MaterialTheme.typography.bodySmall,
                            color = ParchmentBright,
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
            val wide = maxWidth >= 620.dp
            if (wide) {
                Row(
                    modifier = Modifier.fillMaxSize(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Column(
                        modifier = Modifier
                            .weight(0.48f)
                            .fillMaxHeight()
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        LanIdentityAndHostPanel(
                            knightName = knightName,
                            onNameChange = { lanViewModel.updateKnightName(it, progress) },
                            role = role,
                            localIp = localIp,
                            hostPort = hostPort,
                            activeRoom = activeRoom,
                            localUid = lanViewModel.localUid,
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
                            .weight(0.52f)
                            .fillMaxHeight(),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        LanJoinPanel(
                            role = role,
                            discoveredHosts = discoveredHosts,
                            isDiscovering = isDiscovering,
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
                    LanIdentityAndHostPanel(
                        knightName = knightName,
                        onNameChange = { lanViewModel.updateKnightName(it, progress) },
                        role = role,
                        localIp = localIp,
                        hostPort = hostPort,
                        activeRoom = activeRoom,
                        localUid = lanViewModel.localUid,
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
                    LanJoinPanel(
                        role = role,
                        discoveredHosts = discoveredHosts,
                        isDiscovering = isDiscovering,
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

@Composable
private fun LanIdentityAndHostPanel(
    knightName: String,
    onNameChange: (String) -> Unit,
    role: LanConnectionRole,
    localIp: String,
    hostPort: Int,
    activeRoom: DuelRoom?,
    localUid: String,
    copiedFeedback: Boolean,
    onCopyIp: () -> Unit,
    onStartHost: () -> Unit,
    onToggleReady: () -> Unit,
    onLaunchDuel: () -> Unit,
    onLeaveRoom: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = IronCharcoal,
        border = BorderStroke(1.dp, IronBorder),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = "KNIGHT IDENTITY",
                style = MaterialTheme.typography.titleSmall,
                color = ForgedGold,
            )
            OutlinedTextField(
                value = knightName,
                onValueChange = onNameChange,
                singleLine = true,
                enabled = activeRoom == null || activeRoom.status == "waiting",
                label = { Text("Knight Name", style = MaterialTheme.typography.labelSmall) },
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = ForgedGold,
                    unfocusedBorderColor = IronBorder,
                    focusedTextColor = ParchmentBright,
                    unfocusedTextColor = ParchmentBright,
                    focusedLabelColor = ForgedGold,
                    unfocusedLabelColor = ParchmentMuted,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("lan_knight_name_input"),
            )
        }
    }

    if (activeRoom == null) {
        Surface(
            shape = RoundedCornerShape(8.dp),
            color = IronCharcoal,
            border = BorderStroke(1.25.dp, ForgedGold.copy(alpha = 0.55f)),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Default.WifiTethering,
                        contentDescription = null,
                        tint = ForgedGold,
                        modifier = Modifier.size(20.dp),
                    )
                    Text(
                        text = "HOST A DUEL PIT",
                        style = MaterialTheme.typography.titleSmall,
                        color = ForgedGold,
                    )
                }
                Text(
                    text = "Connect both phones to the same Wi-Fi—or turn on Hotspot on one phone and connect the other—then tap Host Duel.",
                    style = MaterialTheme.typography.bodySmall,
                    color = ParchmentMuted,
                )
                Button(
                    onClick = onStartHost,
                    shape = RoundedCornerShape(6.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Oxblood,
                        contentColor = ParchmentBright,
                    ),
                    border = BorderStroke(1.25.dp, ForgedGold),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("lan_host_duel_button"),
                ) {
                    Icon(
                        imageVector = Icons.Default.WifiTethering,
                        contentDescription = null,
                        tint = ForgedGold,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("HOST DUEL", style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    } else {
        val isHost = role == LanConnectionRole.HOST
        val hasGuest = activeRoom.memberUids.size >= 2 && !activeRoom.guestName.isNullOrBlank()
        val displayAddr = if (hostPort == LanMultiplayerManager.DEFAULT_PORT) localIp else "$localIp:$hostPort"
        val isMyReady = if (isHost) activeRoom.hostReady else activeRoom.guestReady

        Surface(
            shape = RoundedCornerShape(8.dp),
            color = IronCharcoal,
            border = BorderStroke(1.5.dp, ForgedGold.copy(alpha = 0.7f)),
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
                    Text(
                        text = if (isHost) "YOUR HOST PIT" else "CONNECTED PIT",
                        style = MaterialTheme.typography.titleSmall,
                        color = ForgedGold,
                    )
                    Surface(
                        shape = RoundedCornerShape(4.dp),
                        color = if (hasGuest) VictoryEmerald.copy(alpha = 0.2f) else ForgedGold.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, if (hasGuest) VictoryEmerald else ForgedGold.copy(alpha = 0.5f)),
                    ) {
                        Text(
                            text = if (hasGuest) "2 / 2 JOINED" else "WAITING 1 / 2",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (hasGuest) VictoryEmerald else ForgedGold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        )
                    }
                }

                if (isHost) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = IronSlate,
                        border = BorderStroke(1.dp, IronBorder),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "HOST IP ADDRESS",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ParchmentDim,
                                )
                                Text(
                                    text = displayAddr,
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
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
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }
                }

                HorizontalDivider(color = IronBorder)

                LanFighterBadge(
                    label = if (activeRoom.hostId == localUid) "${activeRoom.hostName} (YOU)" else activeRoom.hostName,
                    gear = "${activeRoom.hostTierEnum().title} • ${activeRoom.hostWeaponEnum().displayName}",
                    ready = activeRoom.hostReady,
                )

                if (hasGuest) {
                    val guestLabel = if (activeRoom.guestId == localUid) {
                        "${activeRoom.guestName} (YOU)"
                    } else {
                        activeRoom.guestName.orEmpty()
                    }
                    LanFighterBadge(
                        label = guestLabel,
                        gear = "${activeRoom.guestTierEnum().title} • ${activeRoom.guestWeaponEnum().displayName}",
                        ready = activeRoom.guestReady,
                    )
                } else {
                    Text(
                        text = "On the other phone, join via Nearby Pits or type $displayAddr.",
                        style = MaterialTheme.typography.bodySmall,
                        color = ParchmentMuted,
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (isHost) {
                        Button(
                            onClick = onLaunchDuel,
                            enabled = hasGuest,
                            shape = RoundedCornerShape(6.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Oxblood,
                                contentColor = ParchmentBright,
                            ),
                            border = BorderStroke(1.25.dp, if (hasGuest) ForgedGold else IronBorder),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("lan_start_duel_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.SportsMartialArts,
                                contentDescription = null,
                                tint = ForgedGold,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(R.string.action_duel), style = MaterialTheme.typography.labelLarge)
                        }
                    } else {
                        Button(
                            onClick = onToggleReady,
                            shape = RoundedCornerShape(6.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (isMyReady) VictoryEmerald.copy(alpha = 0.28f) else IronSlate,
                                contentColor = ParchmentBright,
                            ),
                            border = BorderStroke(1.25.dp, if (isMyReady) VictoryEmerald else ForgedGold),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("lan_ready_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Default.Check,
                                contentDescription = null,
                                tint = if (isMyReady) VictoryEmerald else ForgedGold,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (isMyReady) "READY" else "TAP READY", style = MaterialTheme.typography.labelLarge)
                        }
                    }

                    OutlinedButton(
                        onClick = onLeaveRoom,
                        shape = RoundedCornerShape(6.dp),
                        border = BorderStroke(1.dp, ArterialCrimson.copy(alpha = 0.7f)),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("lan_leave_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Leave LAN pit",
                            tint = ArterialCrimson,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("LEAVE", style = MaterialTheme.typography.labelMedium, color = ArterialCrimson)
                    }
                }
            }
        }
    }
}

@Composable
private fun LanFighterBadge(
    label: String,
    gear: String,
    ready: Boolean,
) {
    Surface(
        shape = RoundedCornerShape(6.dp),
        color = IronSlate,
        border = BorderStroke(1.dp, if (ready) VictoryEmerald.copy(alpha = 0.6f) else IronBorder),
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
                Icon(
                    imageVector = Icons.Default.Shield,
                    contentDescription = null,
                    tint = ForgedGold,
                    modifier = Modifier.size(16.dp),
                )
                Column {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelLarge,
                        color = ParchmentBright,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = gear,
                        style = MaterialTheme.typography.bodySmall,
                        color = ParchmentMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            if (ready) {
                Icon(
                    imageVector = Icons.Default.Check,
                    contentDescription = "Ready",
                    tint = VictoryEmerald,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

@Composable
private fun LanJoinPanel(
    role: LanConnectionRole,
    discoveredHosts: List<DiscoveredLanHost>,
    isDiscovering: Boolean,
    manualIp: String,
    onManualIpChange: (String) -> Unit,
    onJoinDiscovered: (DiscoveredLanHost) -> Unit,
    onJoinManual: () -> Unit,
) {
    val canJoin = role == LanConnectionRole.NONE

    Surface(
        shape = RoundedCornerShape(8.dp),
        color = IronCharcoal,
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
                        text = "NEARBY PITS (AUTO-SCAN)",
                        style = MaterialTheme.typography.titleSmall,
                        color = ForgedGold,
                    )
                }
                if (isDiscovering) {
                    CircularProgressIndicator(
                        color = ForgedGold,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }

            if (discoveredHosts.isEmpty()) {
                Text(
                    text = "No nearby hosts detected yet. Make sure one phone tapped HOST DUEL on the same Wi-Fi, or enter its Host IP below.",
                    style = MaterialTheme.typography.bodySmall,
                    color = ParchmentMuted,
                )
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(140.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(vertical = 2.dp),
                ) {
                    items(discoveredHosts, key = { "${it.host}:${it.port}" }) { host ->
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = IronSlate,
                            border = BorderStroke(1.dp, IronBorder),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = host.displayName,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = ParchmentBright,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = "${host.host}:${host.port}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = ParchmentMuted,
                                    )
                                }
                                Button(
                                    onClick = { onJoinDiscovered(host) },
                                    enabled = canJoin,
                                    shape = RoundedCornerShape(6.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = Oxblood,
                                        contentColor = ParchmentBright,
                                    ),
                                    border = BorderStroke(1.dp, ForgedGold),
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("lan_join_discovered_button"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.PlayArrow,
                                        contentDescription = null,
                                        tint = ForgedGold,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("JOIN", style = MaterialTheme.typography.labelMedium)
                                }
                            }
                        }
                    }
                }
            }

            HorizontalDivider(color = IronBorder)

            Text(
                text = "JOIN BY HOST IP (HOTSPOT)",
                style = MaterialTheme.typography.labelLarge,
                color = ForgedGold,
            )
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
                    placeholder = { Text("192.168.43.1", style = MaterialTheme.typography.bodySmall) },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = ForgedGold,
                        unfocusedBorderColor = IronBorder,
                        focusedTextColor = ParchmentBright,
                        unfocusedTextColor = ParchmentBright,
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("lan_manual_ip_input"),
                )
                Button(
                    onClick = onJoinManual,
                    enabled = canJoin && manualIp.isNotBlank(),
                    shape = RoundedCornerShape(6.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Oxblood,
                        contentColor = ParchmentBright,
                    ),
                    border = BorderStroke(1.25.dp, ForgedGold),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("lan_join_manual_button"),
                ) {
                    Text("CONNECT", style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}

private fun copyLanIp(context: Context, value: String) {
    val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
    cb.setPrimaryClip(ClipData.newPlainText("Ironbound Host IP", value))
}
