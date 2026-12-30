package com.example.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Construction
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Mail
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material.icons.outlined.SportsMartialArts
import androidx.compose.material3.AlertDialog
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
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.game.DuelRoom
import com.example.game.DuelistProfile
import com.example.game.GoogleSignInButton
import com.example.game.MultiplayerTab
import com.example.game.MultiplayerViewModel
import com.example.game.ProgressState
import com.example.game.RoomInviteDoc
import com.example.game.UiState
import com.example.game.attemptAutoSignIn
import com.example.game.signOutFromGoogle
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
fun MultiplayerAuthScreen(
    onAuthSuccess: () -> Unit,
    onOpenLan: () -> Unit = {},
    onOpenLocal: () -> Unit = {},
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    var attemptingSilentSignIn by remember { mutableStateOf(false) }
    var authError by remember { mutableStateOf<String?>(null) }
    var showWorkInProgressDialog by remember { mutableStateOf(false) }

    BackHandler { onBack() }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.radialGradient(
                    colors = listOf(Color(0xFF3A1415), IronCharcoal, IronObsidian),
                    radius = 1200f,
                ),
            )
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 20.dp, vertical = 14.dp),
    ) {
        // Sleek floating back button
        Surface(
            shape = CircleShape,
            color = IronObsidian.copy(alpha = 0.78f),
            border = BorderStroke(1.dp, ForgedGold.copy(alpha = 0.45f)),
            modifier = Modifier.align(Alignment.TopStart),
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("multiplayer_auth_back_button"),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = stringResource(R.string.cd_back),
                    tint = ForgedGold,
                )
            }
        }

        Surface(
            shape = RoundedCornerShape(16.dp),
            color = IronCharcoal.copy(alpha = 0.94f),
            border = BorderStroke(
                width = 1.5.dp,
                brush = Brush.verticalGradient(
                    colors = listOf(ForgedGold, IronBorder, ForgedGold.copy(alpha = 0.45f)),
                ),
            ),
            modifier = Modifier
                .align(Alignment.Center)
                .widthIn(max = 520.dp)
                .fillMaxWidth()
                .shadow(22.dp, RoundedCornerShape(16.dp), ambientColor = ArterialCrimson),
        ) {
            Column(
                modifier = Modifier
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color(0xFF281A18), IronCharcoal, IronObsidian),
                        ),
                    )
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 24.dp, vertical = 22.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(62.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.radialGradient(
                                colors = listOf(Color(0xFF8C1D22), Oxblood, Color(0xFF2E080A)),
                            ),
                        )
                        .border(1.75.dp, ForgedGold, CircleShape),
                ) {
                    Icon(
                        imageVector = Icons.Default.Groups,
                        contentDescription = null,
                        tint = ForgedGold,
                        modifier = Modifier.size(30.dp),
                    )
                }

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    Text(
                        text = "MULTIPLAYER ARENA",
                        style = MaterialTheme.typography.headlineMedium.copy(
                            fontWeight = FontWeight.Black,
                            letterSpacing = 2.6.sp,
                        ),
                        color = ForgedGold,
                    )
                    Text(
                        text = "Duel knights over Wi-Fi, share one phone, or join online lists.",
                        style = MaterialTheme.typography.bodySmall,
                        color = ParchmentMuted,
                        textAlign = TextAlign.Center,
                    )
                }

                // Primary Mode Card: Wi-Fi / Hotspot LAN Duel
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .shadow(10.dp, RoundedCornerShape(10.dp), ambientColor = ArterialCrimson)
                        .clip(RoundedCornerShape(10.dp))
                        .background(
                            Brush.horizontalGradient(
                                colors = listOf(Color(0xFF5A1014), Oxblood, Color(0xFF9A1D22)),
                            ),
                        )
                        .border(1.5.dp, ForgedGold, RoundedCornerShape(10.dp))
                        .clickable(onClick = onOpenLan)
                        .padding(horizontal = 16.dp, vertical = 14.dp)
                        .testTag("multiplayer_auth_lan_button"),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(IronObsidian.copy(alpha = 0.55f))
                                .border(1.dp, ForgedGold.copy(alpha = 0.7f), RoundedCornerShape(8.dp)),
                        ) {
                            Icon(
                                imageVector = Icons.Default.Wifi,
                                contentDescription = stringResource(R.string.cd_lan_multiplayer),
                                tint = ForgedGold,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.action_lan_multiplayer),
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontWeight = FontWeight.ExtraBold,
                                    letterSpacing = 1.2.sp,
                                ),
                                color = ParchmentBright,
                            )
                            Text(
                                text = "Low-latency UDP direct duel • 2 phones",
                                style = MaterialTheme.typography.labelSmall,
                                color = ForgedGold.copy(alpha = 0.9f),
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(4.dp),
                            color = VictoryEmerald.copy(alpha = 0.22f),
                            border = BorderStroke(1.dp, VictoryEmerald.copy(alpha = 0.7f)),
                        ) {
                            Text(
                                text = "FAST",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 1.sp,
                                ),
                                color = VictoryEmerald,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                            )
                        }
                    }
                }

                // Secondary Mode Card: 1-Phone Split Duel
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(IronObsidian.copy(alpha = 0.76f))
                        .border(1.25.dp, ForgedGold.copy(alpha = 0.55f), RoundedCornerShape(10.dp))
                        .clickable(onClick = onOpenLocal)
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                        .testTag("multiplayer_auth_local_button"),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(IronCharcoal)
                                .border(1.dp, ForgedGold.copy(alpha = 0.45f), RoundedCornerShape(8.dp)),
                        ) {
                            Icon(
                                imageVector = Icons.Default.People,
                                contentDescription = stringResource(R.string.cd_local),
                                tint = ForgedGold,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.action_play_local),
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 1.2.sp,
                                ),
                                color = ForgedGold,
                            )
                            Text(
                                text = "Same device • 2 players, split-screen",
                                style = MaterialTheme.typography.labelSmall,
                                color = ParchmentMuted,
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    HorizontalDivider(modifier = Modifier.weight(1f), color = IronBorder.copy(alpha = 0.7f))
                    Text(
                        text = "ONLINE LISTS",
                        style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.4.sp),
                        color = ParchmentDim,
                    )
                    HorizontalDivider(modifier = Modifier.weight(1f), color = IronBorder.copy(alpha = 0.7f))
                }

                if (attemptingSilentSignIn) {
                    CircularProgressIndicator(
                        color = ForgedGold,
                        modifier = Modifier.size(28.dp),
                    )
                } else {
                    GoogleSignInButton(
                        onAuthSuccess = {
                            authError = null
                            onAuthSuccess()
                        },
                        onAuthError = { msg -> authError = msg },
                        onAuthCancelled = { msg -> authError = msg },
                        onClickOverride = { showWorkInProgressDialog = true },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                if (!authError.isNullOrBlank()) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = ArterialCrimson.copy(alpha = 0.16f),
                        border = BorderStroke(1.dp, ArterialCrimson.copy(alpha = 0.65f)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.padding(10.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Default.ErrorOutline,
                                contentDescription = null,
                                tint = ArterialCrimson,
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                text = authError.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = ParchmentBright,
                            )
                        }
                    }
                }
            }
        }
    }

    if (showWorkInProgressDialog) {
        AlertDialog(
            onDismissRequest = { showWorkInProgressDialog = false },
            containerColor = IronCharcoal,
            titleContentColor = ForgedGold,
            textContentColor = ParchmentBright,
            icon = {
                Icon(
                    imageVector = Icons.Default.Construction,
                    contentDescription = null,
                    tint = ForgedGold,
                    modifier = Modifier.size(32.dp),
                )
            },
            title = {
                Text(
                    text = "WORK IN PROGRESS",
                    style = MaterialTheme.typography.titleLarge,
                    color = ForgedGold,
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Work in progress — wait for Kyash to update this.",
                        style = MaterialTheme.typography.bodyLarge,
                        color = ParchmentBright,
                    )
                    Text(
                        text = "You can play Wi-Fi / Hotspot Duel (2 Phones) or Local Duel right now without signing in.",
                        style = MaterialTheme.typography.bodySmall,
                        color = ParchmentMuted,
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showWorkInProgressDialog = false
                        onOpenLan()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Oxblood,
                        contentColor = ParchmentBright,
                    ),
                    border = BorderStroke(1.dp, ForgedGold),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("wip_open_lan_button"),
                ) {
                    Text("WI-FI / HOTSPOT DUEL", style = MaterialTheme.typography.labelLarge)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showWorkInProgressDialog = false },
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("wip_close_button"),
                ) {
                    Text("OK", color = ForgedGold, style = MaterialTheme.typography.labelLarge)
                }
            },
            modifier = Modifier.testTag("google_signin_wip_dialog"),
        )
    }
}

@Composable
fun MultiplayerLobbyScreen(
    mpViewModel: MultiplayerViewModel,
    progress: ProgressState,
    onOpenLan: () -> Unit = {},
    onBackToTitle: () -> Unit,
    onSignedOut: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val selectedTab by mpViewModel.selectedTab.collectAsStateWithLifecycle()
    val knightName by mpViewModel.knightName.collectAsStateWithLifecycle()
    val isBusy by mpViewModel.isBusy.collectAsStateWithLifecycle()
    val randomSearching by mpViewModel.randomSearching.collectAsStateWithLifecycle()
    val bannerMessage by mpViewModel.bannerMessage.collectAsStateWithLifecycle()
    val errorMessage by mpViewModel.errorMessage.collectAsStateWithLifecycle()

    val publicRoomsState by mpViewModel.publicRoomsState.collectAsStateWithLifecycle()
    val myRoomsState by mpViewModel.myRoomsState.collectAsStateWithLifecycle()
    val onlineDuelistsState by mpViewModel.onlineDuelistsState.collectAsStateWithLifecycle()
    val incomingInvitesState by mpViewModel.incomingInvitesState.collectAsStateWithLifecycle()
    val activeRoomState by mpViewModel.activeRoomState.collectAsStateWithLifecycle()

    val activeRoom = (activeRoomState as? UiState.Success)?.data
        ?: (myRoomsState as? UiState.Success)?.data?.firstOrNull()
    val pendingInviteCount = (incomingInvitesState as? UiState.Success)?.data?.size ?: 0

    BackHandler { onBackToTitle() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(IronObsidian, IronCharcoal.copy(alpha = 0.96f), IronObsidian),
                ),
            )
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        // Forged Top Bar
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = IronObsidian.copy(alpha = 0.82f),
            border = BorderStroke(1.dp, ForgedGold.copy(alpha = 0.42f)),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    IconButton(
                        onClick = onBackToTitle,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("multiplayer_back_button"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.cd_back),
                            tint = ForgedGold,
                        )
                    }
                    Column {
                        Text(
                            text = stringResource(R.string.action_multiplayer),
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontWeight = FontWeight.Black,
                                letterSpacing = 1.8.sp,
                            ),
                            color = ForgedGold,
                        )
                        Text(
                            text = "$knightName  •  ${progress.selectedPlayerTier.title}  •  ${progress.selectedWeapon.displayName}",
                            style = MaterialTheme.typography.labelSmall,
                            color = ParchmentMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Surface(
                        shape = RoundedCornerShape(9.dp),
                        color = IronCharcoal.copy(alpha = 0.85f),
                        border = BorderStroke(1.dp, IronBorder),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                            modifier = Modifier.padding(3.dp),
                        ) {
                            MultiplayerTabButton(
                                label = stringResource(R.string.action_rooms),
                                icon = Icons.Default.Groups,
                                selected = selectedTab == MultiplayerTab.ROOMS,
                                badgeCount = 0,
                                onClick = { mpViewModel.selectTab(MultiplayerTab.ROOMS) },
                                tag = "multiplayer_tab_rooms",
                            )
                            MultiplayerTabButton(
                                label = stringResource(R.string.action_invite),
                                icon = Icons.Default.Mail,
                                selected = selectedTab == MultiplayerTab.INVITE,
                                badgeCount = pendingInviteCount,
                                onClick = { mpViewModel.selectTab(MultiplayerTab.INVITE) },
                                tag = "multiplayer_tab_invite",
                            )
                            MultiplayerTabButton(
                                label = stringResource(R.string.action_random),
                                icon = Icons.Default.Shuffle,
                                selected = selectedTab == MultiplayerTab.RANDOM,
                                badgeCount = 0,
                                onClick = { mpViewModel.selectTab(MultiplayerTab.RANDOM) },
                                tag = "multiplayer_tab_random",
                            )
                        }
                    }

                Surface(
                    shape = CircleShape,
                    color = IronSlate,
                    border = BorderStroke(1.dp, ForgedGold.copy(alpha = 0.55f)),
                ) {
                    IconButton(
                        onClick = onOpenLan,
                        modifier = Modifier.testTag("multiplayer_open_lan_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Default.Wifi,
                            contentDescription = stringResource(R.string.cd_lan_multiplayer),
                            tint = ForgedGold,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }

                Surface(
                    shape = CircleShape,
                    color = IronSlate,
                    border = BorderStroke(1.dp, IronBorder),
                ) {
                    IconButton(
                        onClick = {
                            mpViewModel.stopCombatSync()
                            signOutFromGoogle(credentialManager, scope, onSignedOut)
                        },
                        modifier = Modifier.testTag("multiplayer_signout_button"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Logout,
                            contentDescription = stringResource(R.string.cd_sign_out),
                            tint = ParchmentMuted,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
                }
            }
        }

        // Transient status / error banners
        val activeFeedback = errorMessage ?: bannerMessage
        if (!activeFeedback.isNullOrBlank()) {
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
                    Text(
                        text = activeFeedback,
                        style = MaterialTheme.typography.bodySmall,
                        color = ParchmentBright,
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(onClick = { mpViewModel.clearMessages() }) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Dismiss",
                            tint = ParchmentMuted,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
            }
        }

        // Main landscape content area
        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            when (selectedTab) {
                MultiplayerTab.ROOMS -> RoomsTabContent(
                    currentUserId = mpViewModel.currentUserId,
                    knightName = knightName,
                    activeRoom = activeRoom,
                    publicRoomsState = publicRoomsState,
                    isBusy = isBusy,
                    onCreateRoom = { title, isPublic -> mpViewModel.createRoom(title, isPublic) },
                    onInviteRoom = { room -> mpViewModel.openInviteForRoom(room) },
                    onDuelRoom = { room -> mpViewModel.duelFromRoomCard(room) },
                    onToggleReady = { room -> mpViewModel.toggleReady(room) },
                    onLeaveRoom = { room -> mpViewModel.leaveCurrentRoom(room) },
                    onShareCode = { room -> shareRoomInviteIntent(context, room.roomCode) },
                )

                MultiplayerTab.INVITE -> InviteTabContent(
                    activeRoom = activeRoom,
                    incomingInvitesState = incomingInvitesState,
                    onlineDuelistsState = onlineDuelistsState,
                    isBusy = isBusy,
                    onJoinByCode = { code -> mpViewModel.joinRoomByCode(code, launchImmediatelyIfFull = false) },
                    onAcceptInvite = { invite -> mpViewModel.respondToInvite(invite, accept = true) },
                    onDeclineInvite = { invite -> mpViewModel.respondToInvite(invite, accept = false) },
                    onSendInvite = { room, target -> mpViewModel.sendInvite(room, target) },
                    onCreatePrivateRoom = { mpViewModel.createRoom("$knightName's Lists", openPublic = false) },
                    onCopyCode = { code -> copyRoomCodeToClipboard(context, code) },
                    onShareCode = { code -> shareRoomInviteIntent(context, code) },
                )

                MultiplayerTab.RANDOM -> RandomTabContent(
                    activeRoom = activeRoom,
                    randomSearching = randomSearching,
                    isBusy = isBusy,
                    onStartRandom = { mpViewModel.findRandomDuel() },
                    onInviteRoom = { room -> mpViewModel.openInviteForRoom(room) },
                    onDuelRoom = { room -> mpViewModel.duelFromRoomCard(room) },
                    onCancelRoom = { room -> mpViewModel.leaveCurrentRoom(room) },
                )
            }
        }
    }
}

@Composable
private fun MultiplayerTabButton(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    badgeCount: Int,
    onClick: () -> Unit,
    tag: String,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(6.dp),
        color = if (selected) Oxblood else IronSlate,
        border = BorderStroke(1.25.dp, if (selected) ForgedGold else IronBorder),
        modifier = Modifier
            .height(48.dp)
            .testTag(tag),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) ForgedGold else ParchmentMuted,
                modifier = Modifier.size(16.dp),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = if (selected) ForgedGold else ParchmentBright,
            )
            if (badgeCount > 0) {
                Surface(
                    shape = CircleShape,
                    color = ArterialCrimson,
                ) {
                    Text(
                        text = badgeCount.toString(),
                        style = MaterialTheme.typography.labelSmall,
                        color = ParchmentBright,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun RoomsTabContent(
    currentUserId: String,
    knightName: String,
    activeRoom: DuelRoom?,
    publicRoomsState: UiState<List<DuelRoom>>,
    isBusy: Boolean,
    onCreateRoom: (String, Boolean) -> Unit,
    onInviteRoom: (DuelRoom) -> Unit,
    onDuelRoom: (DuelRoom) -> Unit,
    onToggleReady: (DuelRoom) -> Unit,
    onLeaveRoom: (DuelRoom) -> Unit,
    onShareCode: (DuelRoom) -> Unit,
) {
    var roomTitle by remember { mutableStateOf("$knightName's Lists") }
    var openPublic by remember { mutableStateOf(true) }

    Row(
        modifier = Modifier.fillMaxSize(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Left column: Create Room + Your Active Room Card (with Invite & Duel buttons right on the room)
        Column(
            modifier = Modifier
                .weight(0.45f)
                .fillMaxHeight(),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = IronCharcoal,
                border = BorderStroke(1.dp, IronBorder),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = "HOST NEW ROOM",
                        style = MaterialTheme.typography.labelLarge,
                        color = ForgedGold,
                    )
                    OutlinedTextField(
                        value = roomTitle,
                        onValueChange = { if (it.length <= 40) roomTitle = it },
                        label = { Text("Room Name") },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = ForgedGold,
                            unfocusedBorderColor = IronBorder,
                            focusedTextColor = ParchmentBright,
                            unfocusedTextColor = ParchmentBright,
                            focusedLabelColor = ForgedGold,
                            unfocusedLabelColor = ParchmentDim,
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("multiplayer_room_title_input"),
                    )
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
                                imageVector = if (openPublic) Icons.Default.Public else Icons.Default.Lock,
                                contentDescription = null,
                                tint = ForgedGold,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = if (openPublic) "Public Room" else "Invite Only",
                                style = MaterialTheme.typography.bodySmall,
                                color = ParchmentBright,
                            )
                        }
                        Switch(
                            checked = openPublic,
                            onCheckedChange = { openPublic = it },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = IronObsidian,
                                checkedTrackColor = ForgedGold,
                            ),
                        )
                    }
                    Button(
                        onClick = { onCreateRoom(roomTitle, openPublic) },
                        enabled = !isBusy,
                        shape = RoundedCornerShape(6.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Oxblood, contentColor = ParchmentBright),
                        border = BorderStroke(1.25.dp, ForgedGold),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("multiplayer_create_room_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Default.Add,
                            contentDescription = null,
                            tint = ForgedGold,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("CREATE ROOM", style = MaterialTheme.typography.labelLarge)
                    }
                }
            }

            if (activeRoom != null && activeRoom.status != "finished") {
                ActiveRoomCard(
                    room = activeRoom,
                    currentUserId = currentUserId,
                    isBusy = isBusy,
                    onInvite = { onInviteRoom(activeRoom) },
                    onDuel = { onDuelRoom(activeRoom) },
                    onToggleReady = { onToggleReady(activeRoom) },
                    onLeave = { onLeaveRoom(activeRoom) },
                    onShareCode = { onShareCode(activeRoom) },
                )
            }
        }

        // Right column: Open Public Rooms List
        Surface(
            shape = RoundedCornerShape(8.dp),
            color = IronCharcoal,
            border = BorderStroke(1.dp, IronBorder),
            modifier = Modifier
                .weight(0.55f)
                .fillMaxHeight(),
        ) {
            Column(modifier = Modifier.fillMaxSize().padding(12.dp)) {
                Text(
                    text = "OPEN DUEL ROOMS",
                    style = MaterialTheme.typography.labelLarge,
                    color = ForgedGold,
                )
                Spacer(modifier = Modifier.height(8.dp))

                when (publicRoomsState) {
                    is UiState.Loading -> {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(color = ForgedGold)
                        }
                    }
                    is UiState.Error -> {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text(
                                text = publicRoomsState.message,
                                style = MaterialTheme.typography.bodySmall,
                                color = ArterialCrimson,
                            )
                        }
                    }
                    is UiState.Success -> {
                        val rooms = publicRoomsState.data
                        if (rooms.isEmpty()) {
                            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Text(
                                    text = "No open rooms right now. Create a room or tap RANDOM to duel!",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = ParchmentDim,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.padding(16.dp),
                                )
                            }
                        } else {
                            LazyColumn(
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                contentPadding = PaddingValues(bottom = 8.dp),
                            ) {
                                items(rooms, key = { it.roomCode }) { room ->
                                    PublicRoomRow(
                                        room = room,
                                        isBusy = isBusy,
                                        isOwnRoom = room.hostId == currentUserId,
                                        onInvite = { onInviteRoom(room) },
                                        onDuel = { onDuelRoom(room) },
                                    )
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
private fun ActiveRoomCard(
    room: DuelRoom,
    currentUserId: String,
    isBusy: Boolean,
    onInvite: () -> Unit,
    onDuel: () -> Unit,
    onToggleReady: () -> Unit,
    onLeave: () -> Unit,
    onShareCode: () -> Unit,
) {
    val isHost = room.hostId == currentUserId
    val hasChallenger = room.memberUids.size == 2 && !room.guestName.isNullOrBlank()
    val localReady = if (isHost) room.hostReady else room.guestReady

    Surface(
        shape = RoundedCornerShape(8.dp),
        color = IronObsidian.copy(alpha = 0.88f),
        border = BorderStroke(1.5.dp, ForgedGold.copy(alpha = 0.75f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = room.title.uppercase(),
                        style = MaterialTheme.typography.titleSmall,
                        color = ForgedGold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "CODE: ${room.roomCode}  •  ${room.memberUids.size}/2 KNIGHTS",
                        style = MaterialTheme.typography.labelSmall,
                        color = ParchmentMuted,
                    )
                }
                IconButton(onClick = onShareCode) {
                    Icon(
                        imageVector = Icons.Default.Share,
                        contentDescription = "Share room code",
                        tint = ForgedGold,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }

            HorizontalDivider(color = IronBorder)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("HOST: ${room.hostName}", style = MaterialTheme.typography.bodySmall, color = ParchmentBright)
                    Text(
                        "${room.hostTierEnum().title} • ${room.hostWeaponEnum().displayName}",
                        style = MaterialTheme.typography.labelSmall,
                        color = ParchmentDim,
                    )
                }
                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.End,
                ) {
                    Text(
                        text = if (hasChallenger) "FOE: ${room.guestName}" else "AWAITING CHALLENGER",
                        style = MaterialTheme.typography.bodySmall,
                        color = if (hasChallenger) VictoryEmerald else ParchmentDim,
                    )
                    if (hasChallenger) {
                        Text(
                            "${room.guestTierEnum().title} • ${room.guestWeaponEnum().displayName}",
                            style = MaterialTheme.typography.labelSmall,
                            color = ParchmentDim,
                        )
                    }
                }
            }

            // Room card primary action bar: INVITE + DUEL buttons right on the room
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedButton(
                    onClick = onInvite,
                    enabled = !isBusy,
                    shape = RoundedCornerShape(6.dp),
                    border = BorderStroke(1.dp, ForgedGold.copy(alpha = 0.7f)),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("multiplayer_room_invite_button"),
                ) {
                    Icon(
                        imageVector = Icons.Default.PersonAdd,
                        contentDescription = null,
                        tint = ForgedGold,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = stringResource(R.string.action_invite),
                        style = MaterialTheme.typography.labelMedium,
                        color = ForgedGold,
                    )
                }

                Button(
                    onClick = onDuel,
                    enabled = !isBusy && hasChallenger,
                    shape = RoundedCornerShape(6.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (hasChallenger) Oxblood else IronSlate,
                        contentColor = ParchmentBright,
                    ),
                    border = BorderStroke(1.25.dp, if (hasChallenger) ForgedGold else IronBorder),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("multiplayer_room_duel_button"),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.SportsMartialArts,
                        contentDescription = null,
                        tint = ForgedGold,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = stringResource(R.string.action_duel),
                        style = MaterialTheme.typography.labelMedium,
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedButton(
                    onClick = onToggleReady,
                    enabled = !isBusy,
                    shape = RoundedCornerShape(6.dp),
                    border = BorderStroke(1.dp, if (localReady) VictoryEmerald else IronBorder),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("multiplayer_room_ready_button"),
                ) {
                    Icon(
                        imageVector = Icons.Default.Check,
                        contentDescription = null,
                        tint = if (localReady) VictoryEmerald else ParchmentDim,
                        modifier = Modifier.size(15.dp),
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = if (localReady) "READY" else "MARK READY",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (localReady) VictoryEmerald else ParchmentMuted,
                    )
                }
                OutlinedButton(
                    onClick = onLeave,
                    enabled = !isBusy,
                    shape = RoundedCornerShape(6.dp),
                    border = BorderStroke(1.dp, ArterialCrimson.copy(alpha = 0.6f)),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("multiplayer_room_leave_button"),
                ) {
                    Text(
                        text = "LEAVE",
                        style = MaterialTheme.typography.labelSmall,
                        color = ArterialCrimson,
                    )
                }
            }
        }
    }
}

@Composable
private fun PublicRoomRow(
    room: DuelRoom,
    isBusy: Boolean,
    isOwnRoom: Boolean,
    onInvite: () -> Unit,
    onDuel: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(6.dp),
        color = IronObsidian.copy(alpha = 0.72f),
        border = BorderStroke(1.dp, if (isOwnRoom) ForgedGold.copy(alpha = 0.7f) else IronBorder),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = room.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = ParchmentBright,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "${room.hostName} • ${room.hostTierEnum().title} • ${room.hostWeaponEnum().displayName}",
                    style = MaterialTheme.typography.bodySmall,
                    color = ParchmentMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "CODE ${room.roomCode}  •  ${room.memberUids.size}/2",
                    style = MaterialTheme.typography.labelSmall,
                    color = ForgedGold,
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = onInvite,
                    enabled = !isBusy,
                    shape = RoundedCornerShape(6.dp),
                    border = BorderStroke(1.dp, ForgedGold.copy(alpha = 0.65f)),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("room_invite_${room.roomCode}"),
                ) {
                    Text(
                        text = stringResource(R.string.action_invite),
                        style = MaterialTheme.typography.labelSmall,
                        color = ForgedGold,
                    )
                }

                Button(
                    onClick = onDuel,
                    enabled = !isBusy && (!isOwnRoom || room.memberUids.size == 2),
                    shape = RoundedCornerShape(6.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Oxblood, contentColor = ParchmentBright),
                    border = BorderStroke(1.dp, ForgedGold),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("room_duel_${room.roomCode}"),
                ) {
                    Text(
                        text = stringResource(R.string.action_duel),
                        style = MaterialTheme.typography.labelMedium,
                    )
                }
            }
        }
    }
}

@Composable
private fun InviteTabContent(
    activeRoom: DuelRoom?,
    incomingInvitesState: UiState<List<RoomInviteDoc>>,
    onlineDuelistsState: UiState<List<DuelistProfile>>,
    isBusy: Boolean,
    onJoinByCode: (String) -> Unit,
    onAcceptInvite: (RoomInviteDoc) -> Unit,
    onDeclineInvite: (RoomInviteDoc) -> Unit,
    onSendInvite: (DuelRoom, DuelistProfile) -> Unit,
    onCreatePrivateRoom: () -> Unit,
    onCopyCode: (String) -> Unit,
    onShareCode: (String) -> Unit,
) {
    var codeInput by remember { mutableStateOf("") }

    Row(
        modifier = Modifier.fillMaxSize(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Left: Share Code / Join by Code / Incoming Invites
        Column(
            modifier = Modifier
                .weight(0.48f)
                .fillMaxHeight(),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = IronCharcoal,
                border = BorderStroke(1.dp, IronBorder),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text("ROOM INVITE CODE", style = MaterialTheme.typography.labelLarge, color = ForgedGold)
                    if (activeRoom != null) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = activeRoom.roomCode,
                                style = MaterialTheme.typography.headlineSmall.copy(
                                    letterSpacing = 3.sp,
                                    fontWeight = FontWeight.Bold,
                                ),
                                color = ParchmentBright,
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                IconButton(
                                    onClick = { onCopyCode(activeRoom.roomCode) },
                                    modifier = Modifier.testTag("multiplayer_copy_code_button"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.ContentCopy,
                                        contentDescription = "Copy room code",
                                        tint = ForgedGold,
                                    )
                                }
                                IconButton(
                                    onClick = { onShareCode(activeRoom.roomCode) },
                                    modifier = Modifier.testTag("multiplayer_share_code_button"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Share,
                                        contentDescription = "Share room invite",
                                        tint = ForgedGold,
                                    )
                                }
                            }
                        }
                    } else {
                        Button(
                            onClick = onCreatePrivateRoom,
                            enabled = !isBusy,
                            colors = ButtonDefaults.buttonColors(containerColor = Oxblood, contentColor = ParchmentBright),
                            border = BorderStroke(1.dp, ForgedGold),
                            shape = RoundedCornerShape(6.dp),
                            modifier = Modifier.fillMaxWidth().height(48.dp),
                        ) {
                            Text("OPEN INVITE ROOM", style = MaterialTheme.typography.labelMedium)
                        }
                    }

                    HorizontalDivider(color = IronBorder)

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedTextField(
                            value = codeInput,
                            onValueChange = { codeInput = it.uppercase().take(16) },
                            placeholder = { Text("Enter Room Code") },
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = ForgedGold,
                                unfocusedBorderColor = IronBorder,
                                focusedTextColor = ParchmentBright,
                                unfocusedTextColor = ParchmentBright,
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("multiplayer_join_code_input"),
                        )
                        Button(
                            onClick = { onJoinByCode(codeInput) },
                            enabled = !isBusy && codeInput.trim().length >= 4,
                            colors = ButtonDefaults.buttonColors(containerColor = Oxblood, contentColor = ParchmentBright),
                            border = BorderStroke(1.dp, ForgedGold),
                            shape = RoundedCornerShape(6.dp),
                            modifier = Modifier
                                .height(50.dp)
                                .testTag("multiplayer_join_code_button"),
                        ) {
                            Text("JOIN", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }

            Surface(
                shape = RoundedCornerShape(8.dp),
                color = IronCharcoal,
                border = BorderStroke(1.dp, IronBorder),
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
            ) {
                Column(modifier = Modifier.fillMaxSize().padding(12.dp)) {
                    Text("INCOMING CHALLENGES", style = MaterialTheme.typography.labelLarge, color = ForgedGold)
                    Spacer(modifier = Modifier.height(8.dp))
                    when (incomingInvitesState) {
                        is UiState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(color = ForgedGold)
                        }
                        is UiState.Error -> Text(incomingInvitesState.message, color = ArterialCrimson)
                        is UiState.Success -> {
                            if (incomingInvitesState.data.isEmpty()) {
                                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                    Text("No pending challenges.", color = ParchmentDim, style = MaterialTheme.typography.bodySmall)
                                }
                            } else {
                                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    items(incomingInvitesState.data, key = { it.id }) { invite ->
                                        Surface(
                                            shape = RoundedCornerShape(6.dp),
                                            color = IronObsidian.copy(alpha = 0.78f),
                                            border = BorderStroke(1.dp, ForgedGold.copy(alpha = 0.55f)),
                                            modifier = Modifier.fillMaxWidth(),
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(10.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                            ) {
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(invite.fromName, style = MaterialTheme.typography.titleSmall, color = ParchmentBright)
                                                    Text("${invite.roomTitle} (${invite.roomId})", style = MaterialTheme.typography.labelSmall, color = ForgedGold)
                                                }
                                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                    OutlinedButton(
                                                        onClick = { onDeclineInvite(invite) },
                                                        enabled = !isBusy,
                                                        modifier = Modifier.height(48.dp),
                                                    ) {
                                                        Text("DECLINE", style = MaterialTheme.typography.labelSmall, color = ParchmentMuted)
                                                    }
                                                    Button(
                                                        onClick = { onAcceptInvite(invite) },
                                                        enabled = !isBusy,
                                                        colors = ButtonDefaults.buttonColors(containerColor = Oxblood, contentColor = ParchmentBright),
                                                        border = BorderStroke(1.dp, ForgedGold),
                                                        modifier = Modifier.height(48.dp),
                                                    ) {
                                                        Text("ACCEPT", style = MaterialTheme.typography.labelSmall)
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
            }
        }

        // Right: Online Knights Roster with direct INVITE buttons
        Surface(
            shape = RoundedCornerShape(8.dp),
            color = IronCharcoal,
            border = BorderStroke(1.dp, IronBorder),
            modifier = Modifier
                .weight(0.52f)
                .fillMaxHeight(),
        ) {
            Column(modifier = Modifier.fillMaxSize().padding(12.dp)) {
                Text("ONLINE KNIGHTS", style = MaterialTheme.typography.labelLarge, color = ForgedGold)
                Spacer(modifier = Modifier.height(8.dp))
                when (onlineDuelistsState) {
                    is UiState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = ForgedGold)
                    }
                    is UiState.Error -> Text(onlineDuelistsState.message, color = ArterialCrimson)
                    is UiState.Success -> {
                        val knights = onlineDuelistsState.data
                        if (knights.isEmpty()) {
                            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Text(
                                    text = "No other knights online right now. Share your Room Code above!",
                                    color = ParchmentDim,
                                    style = MaterialTheme.typography.bodySmall,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.padding(16.dp),
                                )
                            }
                        } else {
                            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(knights, key = { it.userId }) { duelist ->
                                    Surface(
                                        shape = RoundedCornerShape(6.dp),
                                        color = IronObsidian.copy(alpha = 0.72f),
                                        border = BorderStroke(1.dp, IronBorder),
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(duelist.knightName, style = MaterialTheme.typography.titleSmall, color = ParchmentBright)
                                                Text(
                                                    "${duelist.toTier().title} • ${duelist.toWeapon().displayName} • ${duelist.wins}W/${duelist.losses}L",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = ParchmentMuted,
                                                )
                                            }
                                            Button(
                                                onClick = { if (activeRoom != null) onSendInvite(activeRoom, duelist) },
                                                enabled = !isBusy && activeRoom != null && activeRoom.status == "waiting",
                                                colors = ButtonDefaults.buttonColors(containerColor = Oxblood, contentColor = ParchmentBright),
                                                border = BorderStroke(1.dp, ForgedGold),
                                                shape = RoundedCornerShape(6.dp),
                                                modifier = Modifier
                                                    .height(48.dp)
                                                    .testTag("invite_knight_${duelist.userId}"),
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.PersonAdd,
                                                    contentDescription = null,
                                                    tint = ForgedGold,
                                                    modifier = Modifier.size(15.dp),
                                                )
                                                Spacer(modifier = Modifier.width(5.dp))
                                                Text(stringResource(R.string.action_invite), style = MaterialTheme.typography.labelSmall)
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
    }
}

@Composable
private fun RandomTabContent(
    activeRoom: DuelRoom?,
    randomSearching: Boolean,
    isBusy: Boolean,
    onStartRandom: () -> Unit,
    onInviteRoom: (DuelRoom) -> Unit,
    onDuelRoom: (DuelRoom) -> Unit,
    onCancelRoom: (DuelRoom) -> Unit,
) {
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = IronCharcoal,
            border = BorderStroke(1.5.dp, ForgedGold.copy(alpha = 0.7f)),
            modifier = Modifier
                .widthIn(max = 540.dp)
                .fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Surface(
                    shape = CircleShape,
                    color = Oxblood,
                    border = BorderStroke(1.5.dp, ForgedGold),
                    modifier = Modifier.size(62.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.Shuffle,
                            contentDescription = null,
                            tint = ForgedGold,
                            modifier = Modifier.size(30.dp),
                        )
                    }
                }

                Text(
                    text = "RANDOM DUEL",
                    style = MaterialTheme.typography.headlineSmall,
                    color = ForgedGold,
                )
                Text(
                    text = "Instantly finds an open room to duel a random knight, or opens a live matchmaking pit if none are waiting.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = ParchmentMuted,
                    textAlign = TextAlign.Center,
                )

                if (activeRoom != null && activeRoom.status == "waiting") {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = IronObsidian.copy(alpha = 0.8f),
                        border = BorderStroke(1.dp, ForgedGold.copy(alpha = 0.55f)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            if (randomSearching || activeRoom.memberUids.size < 2) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    CircularProgressIndicator(color = ForgedGold, modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                                    Text(
                                        text = "Waiting in Room ${activeRoom.roomCode} for random foe...",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = ParchmentBright,
                                    )
                                }
                            } else {
                                Text(
                                    text = "Challenger ${activeRoom.guestName} entered!",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = VictoryEmerald,
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                OutlinedButton(
                                    onClick = { onInviteRoom(activeRoom) },
                                    border = BorderStroke(1.dp, ForgedGold.copy(alpha = 0.65f)),
                                    modifier = Modifier.weight(1f).height(48.dp),
                                ) {
                                    Text(stringResource(R.string.action_invite), color = ForgedGold, style = MaterialTheme.typography.labelMedium)
                                }
                                Button(
                                    onClick = { onDuelRoom(activeRoom) },
                                    enabled = activeRoom.memberUids.size == 2 && !isBusy,
                                    colors = ButtonDefaults.buttonColors(containerColor = Oxblood, contentColor = ParchmentBright),
                                    border = BorderStroke(1.dp, ForgedGold),
                                    modifier = Modifier.weight(1f).height(48.dp),
                                ) {
                                    Text(stringResource(R.string.action_duel), style = MaterialTheme.typography.labelMedium)
                                }
                                OutlinedButton(
                                    onClick = { onCancelRoom(activeRoom) },
                                    border = BorderStroke(1.dp, ArterialCrimson.copy(alpha = 0.65f)),
                                    modifier = Modifier.weight(1f).height(48.dp),
                                ) {
                                    Text("CANCEL", color = ArterialCrimson, style = MaterialTheme.typography.labelMedium)
                                }
                            }
                        }
                    }
                } else {
                    Button(
                        onClick = onStartRandom,
                        enabled = !isBusy,
                        shape = RoundedCornerShape(8.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Oxblood, contentColor = ParchmentBright),
                        border = BorderStroke(1.75.dp, ForgedGold),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("multiplayer_random_button"),
                    ) {
                        if (isBusy) {
                            CircularProgressIndicator(color = ForgedGold, modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                        } else {
                            Icon(
                                imageVector = Icons.Default.Shuffle,
                                contentDescription = null,
                                tint = ForgedGold,
                                modifier = Modifier.size(20.dp),
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = stringResource(R.string.action_random),
                                style = MaterialTheme.typography.labelLarge.copy(letterSpacing = 2.sp),
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun copyRoomCodeToClipboard(context: Context, roomCode: String) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
    cm.setPrimaryClip(ClipData.newPlainText("Ironbound Room Code", roomCode))
}

private fun shareRoomInviteIntent(context: Context, roomCode: String) {
    val sendIntent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, "Ironbound Duel Challenge")
        putExtra(Intent.EXTRA_TEXT, "Join my Ironbound sword duel! Open Multiplayer > Invite and enter Room Code: $roomCode")
    }
    context.startActivity(Intent.createChooser(sendIntent, "Invite Knight to Duel"))
}
