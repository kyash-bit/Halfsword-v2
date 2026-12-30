package com.example

import android.content.pm.ActivityInfo
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.game.BoutOutcome
import com.example.game.DuelRoom
import com.example.game.GameViewModel
import com.example.game.LanMultiplayerViewModel
import com.example.game.MultiplayerRepository
import com.example.game.MultiplayerViewModel
import com.example.game.ScreenRoute
import com.example.game.UiState
import com.example.game.authStateFlow
import com.example.game.safeAuthOrNull
import com.example.ui.ArenaScreen
import com.example.ui.ArmoryScreen
import com.example.ui.IntroSplashOverlay
import com.example.ui.LanMultiplayerScreen
import com.example.ui.LocalArmoryScreen
import com.example.ui.LocalModeScreen
import com.example.ui.MultiplayerAuthScreen
import com.example.ui.MultiplayerLobbyScreen
import com.example.ui.TitleScreen
import com.example.ui.theme.IronboundTheme
import com.example.ui.theme.LocalBaseDensity
import kotlinx.coroutines.flow.flowOf

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        enableEdgeToEdge()
        setContent {
            IronboundTheme {
                val vm: GameViewModel = viewModel()
                val lanVm: LanMultiplayerViewModel = viewModel()
                val screen by vm.screen.collectAsStateWithLifecycle()
                val progress by vm.progress.collectAsStateWithLifecycle()
                val savedLocalSetup by vm.savedLocalSetup.collectAsStateWithLifecycle()
                val cheats by vm.cheats.collectAsStateWithLifecycle()
                val mpSession by vm.multiplayerSession.collectAsStateWithLifecycle()
                val lanRoom by lanVm.activeRoom.collectAsStateWithLifecycle()
                val context = LocalContext.current
                val firebaseAuth = remember(context) { safeAuthOrNull(context) }
                val currentUser by remember(firebaseAuth) {
                    firebaseAuth?.authStateFlow() ?: flowOf(null)
                }.collectAsStateWithLifecycle(initialValue = firebaseAuth?.currentUser)

                var showIntroSplash by remember { mutableStateOf(true) }
                var revealMainUnderlay by remember { mutableStateOf(false) }

                val lifecycleOwner = LocalLifecycleOwner.current
                DisposableEffect(lifecycleOwner, vm) {
                    val observer = LifecycleEventObserver { _, event ->
                        when (event) {
                            Lifecycle.Event.ON_START,
                            Lifecycle.Event.ON_RESUME -> vm.onAppForegroundChanged(true)
                            Lifecycle.Event.ON_PAUSE,
                            Lifecycle.Event.ON_STOP -> vm.onAppForegroundChanged(false)
                            else -> Unit
                        }
                    }
                    lifecycleOwner.lifecycle.addObserver(observer)
                    onDispose {
                        lifecycleOwner.lifecycle.removeObserver(observer)
                    }
                }

                val lobbyVisible = revealMainUnderlay || !showIntroSplash || screen != ScreenRoute.TITLE
                LaunchedEffect(lobbyVisible) {
                    vm.onLobbyRevealed(lobbyVisible)
                }

                val mpUid = currentUser?.uid
                val mpActiveNeeded = mpUid != null && (screen == ScreenRoute.MULTIPLAYER || mpSession != null)

                var activeMpViewModel by remember { mutableStateOf<MultiplayerViewModel?>(null) }
                var activeMpRoom by remember { mutableStateOf<DuelRoom?>(null) }

                if (mpActiveNeeded && mpUid != null) {
                    key(mpUid) {
                        val mpVm: MultiplayerViewModel = viewModel(
                            key = mpUid,
                            factory = viewModelFactory {
                                initializer {
                                    val repo = MultiplayerRepository(context.applicationContext)
                                    val displayName = currentUser?.displayName
                                        ?: currentUser?.email
                                        ?: "Iron Knight"
                                    MultiplayerViewModel(
                                        repository = repo,
                                        currentUserId = mpUid,
                                        initialDisplayName = displayName,
                                        getProgress = { vm.progress.value },
                                    )
                                }
                            },
                        )
                        activeMpViewModel = mpVm

                        val roomState by mpVm.activeRoomState.collectAsStateWithLifecycle()
                        val observedRoom = (roomState as? UiState.Success)?.data
                        activeMpRoom = observedRoom

                        val opponentInput by mpVm.opponentInputState.collectAsStateWithLifecycle()
                        val liveState by mpVm.liveState.collectAsStateWithLifecycle()

                        LaunchedEffect(observedRoom?.roomCode, observedRoom?.status, observedRoom?.roundNumber, observedRoom?.memberUids?.size) {
                            val room = observedRoom ?: return@LaunchedEffect
                            if (room.status == "dueling" && room.memberUids.size == 2 && mpUid in room.memberUids) {
                                vm.startMultiplayerBout(
                                    room = room,
                                    localUid = mpUid,
                                    onSendInput = mpVm::enqueueInput,
                                    onPublishLiveState = mpVm::enqueueLiveState,
                                )
                            } else if (room.status == "finished" && vm.multiplayerSession.value != null) {
                                mpVm.stopCombatSync()
                                mpVm.selectRoom(null)
                                vm.exitMultiplayerToLobby()
                            }
                        }

                        LaunchedEffect(opponentInput) {
                            vm.onRemoteEnemyInputReceived(opponentInput)
                        }

                        LaunchedEffect(liveState) {
                            vm.onRemoteLiveStateReceived(liveState)
                        }
                    }
                } else {
                    activeMpViewModel = null
                    activeMpRoom = null
                }

                // LAN (Wi-Fi / Hotspot) real-time duel orchestration
                LaunchedEffect(lanRoom?.roomCode, lanRoom?.status, lanRoom?.roundNumber, lanRoom?.memberUids?.size) {
                    val room = lanRoom
                    val isLanSession = mpSession?.roomCode?.startsWith("LAN") == true
                    if (room != null && room.status == "dueling" && room.memberUids.size == 2 && lanVm.localUid in room.memberUids) {
                        vm.startMultiplayerBout(
                            room = room,
                            localUid = lanVm.localUid,
                            onSendInput = lanVm::enqueueInput,
                            onPublishLiveState = lanVm::enqueueLiveState,
                        )
                    } else if (isLanSession && (room == null || room.status != "dueling")) {
                        lanVm.stopCombatSync()
                        vm.exitMultiplayerToLobby(ScreenRoute.LAN_MULTIPLAYER)
                    }
                }

                DisposableEffect(lanVm, vm) {
                    lanVm.setRealtimeListeners(
                        onInput = { doc ->
                            if (vm.multiplayerSession.value?.roomCode?.startsWith("LAN") == true) {
                                vm.onRemoteEnemyInputDirect(doc)
                            }
                        },
                        onState = { doc ->
                            if (vm.multiplayerSession.value?.roomCode?.startsWith("LAN") == true) {
                                vm.onRemoteLiveStateDirect(doc)
                            }
                        },
                    )
                    onDispose {
                        lanVm.setRealtimeListeners(null, null)
                    }
                }

                val baseDensity = LocalDensity.current
                val scaledDensity = remember(baseDensity.density, baseDensity.fontScale, progress.uiScale) {
                    val factor = progress.uiScale.coerceIn(0.25f, 2.0f)
                    Density(
                        density = baseDensity.density * factor,
                        fontScale = baseDensity.fontScale,
                    )
                }

                CompositionLocalProvider(
                    LocalBaseDensity provides baseDensity,
                    LocalDensity provides scaledDensity,
                ) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        if (revealMainUnderlay || !showIntroSplash || screen != ScreenRoute.TITLE) {
                            when (screen) {
                                ScreenRoute.TITLE -> TitleScreen(
                                    progress = progress,
                                    cheats = cheats,
                                    onEnterLists = { vm.startTournamentBout() },
                                    onOpenArmory = { vm.navigateTo(ScreenRoute.ARMORY) },
                                    onOpenMultiplayer = { vm.navigateTo(ScreenRoute.MULTIPLAYER) },
                                    onToggleMute = { vm.toggleMute() },
                                    onUnlockCheats = { vm.tryUnlockCheats(it) },
                                    onLockCheats = { vm.lockCheats() },
                                    onActivateCheat = { vm.activateCheat(it) },
                                    onClearAllCheats = { vm.clearAllCheats() },
                                    settingsActions = vm.settingsActions,
                                    onDispatchDemoSounds = vm::playDemoSoundQueue,
                                )
                                ScreenRoute.LOCAL -> LocalModeScreen(
                                    savedSetup = savedLocalSetup,
                                    onSetupChanged = vm::saveLocalSetup,
                                    onStartLocalBout = { p1Name, p1Tier, p1Weapon, p2Name, p2Tier, p2Weapon, twoPlayer ->
                                        vm.startLocalBout(
                                            p1Name = p1Name,
                                            p1Tier = p1Tier,
                                            p1Weapon = p1Weapon,
                                            p2Name = p2Name,
                                            p2Tier = p2Tier,
                                            p2Weapon = p2Weapon,
                                            twoPlayer = twoPlayer,
                                            p1Loadout = savedLocalSetup.p1Loadout,
                                            p2Loadout = savedLocalSetup.p2Loadout,
                                        )
                                    },
                                    onOpenArmory = { vm.navigateTo(ScreenRoute.LOCAL_ARMORY) },
                                    onBack = { vm.navigateTo(ScreenRoute.TITLE) },
                                )
                                ScreenRoute.LOCAL_ARMORY -> LocalArmoryScreen(
                                    savedSetup = savedLocalSetup,
                                    onSetupChanged = vm::saveLocalSetup,
                                    onStartLocalBout = {
                                        vm.startLocalBout(
                                            p1Name = savedLocalSetup.p1Name,
                                            p1Tier = savedLocalSetup.p1Tier,
                                            p1Weapon = savedLocalSetup.p1Weapon,
                                            p2Name = savedLocalSetup.p2Name,
                                            p2Tier = savedLocalSetup.p2Tier,
                                            p2Weapon = savedLocalSetup.p2Weapon,
                                            twoPlayer = savedLocalSetup.twoPlayer,
                                            p1Loadout = savedLocalSetup.p1Loadout,
                                            p2Loadout = savedLocalSetup.p2Loadout,
                                        )
                                    },
                                    onBack = { vm.navigateTo(ScreenRoute.LOCAL) },
                                )
                            ScreenRoute.ARMORY -> ArmoryScreen(
                                progress = progress,
                                onSelectWeapon = { vm.selectWeapon(it) },
                                onBuyWeapon = { vm.buyWeapon(it) },
                                onSelectPlayerTier = { vm.selectPlayerTier(it) },
                                onSelectHelmet = { vm.selectHelmet(it) },
                                onSelectChestplate = { vm.selectChestplate(it) },
                                onSelectLeggings = { vm.selectLeggings(it) },
                                onSelectFootings = { vm.selectFootings(it) },
                                onStartTournament = { vm.startTournamentBout() },
                                onStartLevel = { level -> vm.startTournamentBout(level) },
                                onStartBout = { tier -> vm.startFreeBout(tier) },
                                onBack = { vm.navigateTo(ScreenRoute.TITLE) },
                            )
                            ScreenRoute.MULTIPLAYER -> {
                                val mpVm = activeMpViewModel
                                if (currentUser == null || mpVm == null) {
                                    MultiplayerAuthScreen(
                                        onAuthSuccess = { /* authStateFlow updates automatically */ },
                                        onOpenLan = { vm.navigateTo(ScreenRoute.LAN_MULTIPLAYER) },
                                        onOpenLocal = { vm.navigateTo(ScreenRoute.LOCAL) },
                                        onBack = { vm.navigateTo(ScreenRoute.TITLE) },
                                    )
                                } else {
                                    MultiplayerLobbyScreen(
                                        mpViewModel = mpVm,
                                        progress = progress,
                                        onOpenLan = { vm.navigateTo(ScreenRoute.LAN_MULTIPLAYER) },
                                        onBackToTitle = { vm.navigateTo(ScreenRoute.TITLE) },
                                        onSignedOut = { /* authStateFlow reverts to null, gating UI */ },
                                    )
                                }
                            }
                            ScreenRoute.LAN_MULTIPLAYER -> LanMultiplayerScreen(
                                lanViewModel = lanVm,
                                progress = progress,
                                onBack = { vm.navigateTo(ScreenRoute.MULTIPLAYER) },
                            )
                            ScreenRoute.ARENA -> ArenaScreen(
                                viewModel = vm,
                                onExitToTitle = { vm.navigateTo(ScreenRoute.TITLE) },
                                onOpenArmory = { vm.navigateTo(ScreenRoute.ARMORY) },
                                onLocalSetupExit = { vm.navigateTo(ScreenRoute.LOCAL) },
                                lanViewModel = if (mpSession?.roomCode?.startsWith("LAN") == true) lanVm else null,
                                onMultiplayerRematch = {
                                    val session = mpSession
                                    if (session != null && session.roomCode.startsWith("LAN")) {
                                        val winner = when (vm.hudState.value.boutOutcome) {
                                            BoutOutcome.VICTORY -> session.localUid
                                            BoutOutcome.DEFEAT -> session.opponentUid
                                            else -> null
                                        }
                                        lanVm.advanceRematch(winner)
                                    } else {
                                        val room = activeMpRoom
                                        val mpVm = activeMpViewModel
                                        if (room != null && mpVm != null && session != null) {
                                            val winner = when (vm.hudState.value.boutOutcome) {
                                                BoutOutcome.VICTORY -> session.localUid
                                                BoutOutcome.DEFEAT -> session.opponentUid
                                                else -> null
                                            }
                                            mpVm.advanceRematch(room, room.roundNumber + 1L, winner)
                                        }
                                    }
                                },
                                onMultiplayerExit = {
                                    val session = mpSession
                                    if (session != null && session.roomCode.startsWith("LAN")) {
                                        lanVm.returnToLobby()
                                        vm.exitMultiplayerToLobby(ScreenRoute.LAN_MULTIPLAYER)
                                    } else {
                                        val mpVm = activeMpViewModel
                                        if (mpVm != null && session != null) {
                                            val hudOutcome = vm.hudState.value.boutOutcome
                                            val localWon = when (hudOutcome) {
                                                BoutOutcome.VICTORY -> true
                                                BoutOutcome.DEFEAT -> false
                                                else -> null
                                            }
                                            val winner = when (hudOutcome) {
                                                BoutOutcome.VICTORY -> session.localUid
                                                BoutOutcome.DEFEAT -> session.opponentUid
                                                else -> null
                                            }
                                            mpVm.finishRoomAndExit(session.roomCode, winner, localWon)
                                        }
                                        vm.exitMultiplayerToLobby()
                                    }
                                },
                            )
                        }
                    }

                        if (showIntroSplash) {
                            IntroSplashOverlay(
                                onBeginFadeOut = { revealMainUnderlay = true },
                                onFinished = { showIntroSplash = false },
                            )
                        }
                    }
                }
            }
        }
    }
}
