package com.example.game

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong
import java.util.concurrent.atomic.AtomicReference
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.max
import kotlin.math.sqrt

class GameViewModel(application: Application) : AndroidViewModel(application) {
    private val progressStore = ProgressStore(application.applicationContext)
    val audioEngine = AudioEngine(application.applicationContext.cacheDir, application.applicationContext)
    val physics = PhysicsEngine()

    private val _screen = MutableStateFlow(ScreenRoute.TITLE)
    val screen: StateFlow<ScreenRoute> = _screen.asStateFlow()

    private var isLobbyRevealed = false
    private var isAppForeground = true

    private val _progress = MutableStateFlow(ProgressState())
    val progress: StateFlow<ProgressState> = _progress.asStateFlow()

    private val _hudState = MutableStateFlow(CombatHudState())
    val hudState: StateFlow<CombatHudState> = _hudState.asStateFlow()

    private val _frameCounter = MutableStateFlow(0L)
    val frameCounter: StateFlow<Long> = _frameCounter.asStateFlow()

    private val _hapticEvent = MutableStateFlow(0f)
    val hapticEvent: StateFlow<Float> = _hapticEvent.asStateFlow()

    private val _cheats = MutableStateFlow(CheatState())
    val cheats: StateFlow<CheatState> = _cheats.asStateFlow()

    private val _multiplayerSession = MutableStateFlow<ActiveMultiplayerSession?>(null)
    val multiplayerSession: StateFlow<ActiveMultiplayerSession?> = _multiplayerSession.asStateFlow()

    data class LocalBoutSetup(
        val p1Name: String = "PLAYER 1",
        val p1Tier: ArmorTier = ArmorTier.PEASANT,
        val p1Weapon: WeaponType = WeaponType.LONGSWORD,
        val p2Name: String = "PLAYER 2",
        val p2Tier: ArmorTier = ArmorTier.SOLDIER,
        val p2Weapon: WeaponType = WeaponType.HALBERD,
        val twoPlayer: Boolean = true,
        val p1Loadout: ArmorLoadout = ArmorLoadout.fromTier(p1Tier),
        val p2Loadout: ArmorLoadout = ArmorLoadout.fromTier(p2Tier),
    )

    private val _savedLocalSetup = MutableStateFlow(LocalBoutSetup())
    val savedLocalSetup: StateFlow<LocalBoutSetup> = _savedLocalSetup.asStateFlow()
    private var localSetupDirty = false

    private var activeLocalSetup: LocalBoutSetup? = null

    // Player live control state mutated from multi-touch pointers in ArenaScreen
    private val playerInput = FighterControlInput()
    private val localP2Input = FighterControlInput()
    private var isPaused = false
    private var isTournamentMode = true
    private var currentTierIndex = 0
    private var currentLevel = 1
    private var winStreak = 0
    private var outcomeRecordedForBout = false
    private var lastBoutGoldReward = 0

    // Multiplayer sync state
    private var localStandUpTapCount = 0L
    private var remoteStandUpTapLast = 0L
    private var localYielded = false
    private var liveStateSeq = 0L
    private var mpMemberUids: List<String> = emptyList()
    private var mpInputCallback: ((String, List<String>, FighterControlInput, Long, Boolean, Boolean) -> Unit)? = null
    private var mpLiveStateCallback: ((String, DuelLiveStateDoc, Boolean) -> Unit)? = null
    private var lastPublishedMpOutcome = BoutOutcome.NONE

    // Thread-safe direct socket -> physics intake queues (bypasses Compose LaunchedEffect frame delay)
    private val pendingRemoteInputDoc = AtomicReference<DuelInputDoc?>(null)
    private val pendingRemoteKick = AtomicBoolean(false)
    private val pendingRemoteStandUpTaps = AtomicLong(0L)
    private val pendingRemoteYielded = AtomicBoolean(false)
    private val pendingRemoteLiveState = AtomicReference<DuelLiveStateDoc?>(null)

    // Touch-drag reference for smooth direct blade control
    private var dragLocalX = 0.34f
    private var dragLocalY = 1.24f
    private var dragAngle = 0.56f
    private var thrustPulse = 0f

    // Player 2 (Local 2P) touch-drag reference
    private var p2DragLocalX = 0.34f
    private var p2DragLocalY = 1.24f
    private var p2DragAngle = 0.56f
    private var p2ThrustPulse = 0f
    private var p2HoldingBladeDrag = false
    private var p2SlashFollowThroughTimer = 0f
    private var hudSyncTick = 0

    init {
        physics.startBout(
            playerTier = ArmorTier.COMMONER,
            playerWeapon = WeaponType.LONGSWORD,
            enemyTier = ArmorTier.PEASANT,
            enemyWeapon = WeaponType.FALCHION_BUCKLER,
        )
        viewModelScope.launch {
            progressStore.progressFlow.collect { state ->
                _progress.value = state
                audioEngine.muted = state.muted
                audioEngine.masterVolume = state.masterVolume
                audioEngine.vocalsEnabled = state.vocalsEnabled
                physics.screenShakeScale = state.screenShake
                physics.hitStopEnabled = state.hitStopEnabled
                physics.showCombatCallouts = state.showCombatCallouts
                physics.applyQualitySettings(
                    gore = state.goreQuality,
                    effects = state.effectsQuality,
                    details = state.detailsQuality,
                    enhancer = state.performanceEnhancer,
                )
            }
        }
        viewModelScope.launch {
            progressStore.localSetupFlow.collect { saved ->
                if (!localSetupDirty) {
                    _savedLocalSetup.value = saved
                }
            }
        }
    }

    fun saveLocalSetup(setup: LocalBoutSetup) {
        localSetupDirty = true
        _savedLocalSetup.value = setup
        viewModelScope.launch {
            progressStore.saveLocalSetup(setup)
        }
    }

    private fun setScreenRoute(route: ScreenRoute) {
        _screen.value = route
        updateLobbyMusic()
    }

    private fun updateLobbyMusic() {
        val inLobby = _screen.value != ScreenRoute.ARENA && isLobbyRevealed
        audioEngine.setLobbyMusicState(inLobby = inLobby, isForeground = isAppForeground)
    }

    fun onLobbyRevealed(revealed: Boolean) {
        if (isLobbyRevealed == revealed) return
        isLobbyRevealed = revealed
        updateLobbyMusic()
    }

    fun onAppForegroundChanged(isForeground: Boolean) {
        if (isAppForeground == isForeground) return
        isAppForeground = isForeground
        updateLobbyMusic()
    }

    fun playDemoSoundQueue(sounds: List<CombatSound>) {
        if (!isAppForeground || _screen.value != ScreenRoute.TITLE || sounds.isEmpty()) return
        dispatchSoundQueue(sounds, volumeMultiplier = 0.85f)
    }

    fun navigateTo(route: ScreenRoute) {
        if (route != ScreenRoute.ARENA) {
            _multiplayerSession.value = null
            mpInputCallback = null
            mpLiveStateCallback = null
        }
        if (route != ScreenRoute.ARENA && route != ScreenRoute.LOCAL && route != ScreenRoute.LOCAL_ARMORY) {
            activeLocalSetup = null
        }
        setScreenRoute(route)
        isPaused = false
    }

    fun startLocalBout(
        p1Name: String,
        p1Tier: ArmorTier,
        p1Weapon: WeaponType,
        p2Name: String,
        p2Tier: ArmorTier,
        p2Weapon: WeaponType,
        twoPlayer: Boolean,
        p1Loadout: ArmorLoadout = _savedLocalSetup.value.p1Loadout,
        p2Loadout: ArmorLoadout = _savedLocalSetup.value.p2Loadout,
    ) {
        _multiplayerSession.value = null
        mpInputCallback = null
        mpLiveStateCallback = null
        isTournamentMode = false
        val cleanP1 = p1Name.trim().ifEmpty { "PLAYER 1" }.take(18)
        val cleanP2 = p2Name.trim().ifEmpty { if (twoPlayer) "PLAYER 2" else p2Tier.opponentName }.take(18)
        val setup = LocalBoutSetup(
            p1Name = cleanP1,
            p1Tier = p1Tier,
            p1Weapon = p1Weapon,
            p2Name = cleanP2,
            p2Tier = p2Tier,
            p2Weapon = p2Weapon,
            twoPlayer = twoPlayer,
            p1Loadout = p1Loadout,
            p2Loadout = p2Loadout,
        )
        activeLocalSetup = setup
        saveLocalSetup(setup)
        resetInputs()
        physics.startLocalBout(
            p1Name = cleanP1,
            p1Tier = p1Tier,
            p1Weapon = p1Weapon,
            p1Loadout = p1Loadout,
            p2Name = cleanP2,
            p2Tier = p2Tier,
            p2Weapon = p2Weapon,
            p2Loadout = p2Loadout,
            twoPlayer = twoPlayer,
        )
        outcomeRecordedForBout = false
        lastBoutGoldReward = 0
        isPaused = false
        physics.cheats = if (twoPlayer) CheatState() else _cheats.value
        _hudState.value = physics.snapshotHud(false, false, currentTierIndex, winStreak, 0)
        setScreenRoute(ScreenRoute.ARENA)
    }

    fun isLocalSetupActive(): Boolean = activeLocalSetup != null

    fun startMultiplayerBout(
        room: DuelRoom,
        localUid: String,
        onSendInput: (String, List<String>, FighterControlInput, Long, Boolean, Boolean) -> Unit,
        onPublishLiveState: (String, DuelLiveStateDoc, Boolean) -> Unit,
    ) {
        val currentSession = _multiplayerSession.value
        if (_screen.value == ScreenRoute.ARENA &&
            currentSession != null &&
            currentSession.roomCode == room.roomCode &&
            currentSession.roundNumber == room.roundNumber
        ) {
            return
        }

        val isHost = room.hostId == localUid
        val opponentUid = room.memberUids.firstOrNull { it != localUid }.orEmpty()
        val guestName = room.guestName ?: "Challenger"
        val session = ActiveMultiplayerSession(
            roomCode = room.roomCode,
            isHost = isHost,
            localUid = localUid,
            opponentUid = opponentUid,
            localName = if (isHost) room.hostName else guestName,
            opponentName = if (isHost) guestName else room.hostName,
            roundNumber = room.roundNumber,
        )

        isTournamentMode = false
        _multiplayerSession.value = session
        mpMemberUids = room.memberUids
        mpInputCallback = onSendInput
        mpLiveStateCallback = onPublishLiveState
        localStandUpTapCount = 0L
        remoteStandUpTapLast = 0L
        localYielded = false
        liveStateSeq = 0L
        lastPublishedMpOutcome = BoutOutcome.NONE
        pendingRemoteInputDoc.set(null)
        pendingRemoteKick.set(false)
        pendingRemoteStandUpTaps.set(0L)
        pendingRemoteYielded.set(false)
        pendingRemoteLiveState.set(null)
        outcomeRecordedForBout = false
        lastBoutGoldReward = 0
        isPaused = false

        resetInputs()
        physics.startMultiplayerBout(
            hostName = room.hostName,
            hostTier = room.hostTierEnum(),
            hostWeapon = room.hostWeaponEnum(),
            hostLoadout = room.hostLoadout(),
            guestName = guestName,
            guestTier = room.guestTierEnum(),
            guestWeapon = room.guestWeaponEnum(),
            guestLoadout = room.guestLoadout(),
            isLocalHost = isHost,
            roundNumber = room.roundNumber,
        )
        _hudState.value = physics.snapshotHud(false, false, 0, winStreak, 0, session)
        setScreenRoute(ScreenRoute.ARENA)
    }

    /**
     * Thread-safe direct intake from LAN IO reader thread. Bypasses Compose snapshot/LaunchedEffect
     * so incoming opponent moves and Host snapshots apply at the very start of the next frame.
     */
    fun onRemoteEnemyInputDirect(doc: DuelInputDoc) {
        if (doc.triggerKick) pendingRemoteKick.set(true)
        if (doc.yielded) pendingRemoteYielded.set(true)
        var prev = pendingRemoteStandUpTaps.get()
        while (doc.standUpTaps > prev) {
            if (pendingRemoteStandUpTaps.compareAndSet(prev, doc.standUpTaps)) break
            prev = pendingRemoteStandUpTaps.get()
        }
        pendingRemoteInputDoc.set(doc)
    }

    fun onRemoteLiveStateDirect(doc: DuelLiveStateDoc) {
        val existing = pendingRemoteLiveState.get()
        val isNewer = existing == null ||
            doc.roundNumber > existing.roundNumber ||
            (doc.roundNumber == existing.roundNumber && doc.seq >= existing.seq) ||
            doc.outcome != "NONE"
        if (isNewer) {
            pendingRemoteLiveState.set(doc)
        }
    }

    fun onRemoteEnemyInputReceived(doc: DuelInputDoc?) {
        val session = _multiplayerSession.value ?: return
        if (!session.isHost || doc == null) return
        physics.remoteEnemyInput = doc.toControlInput()
        if (doc.standUpTaps > remoteStandUpTapLast) {
            val delta = (doc.standUpTaps - remoteStandUpTapLast).coerceAtMost(4L).toInt()
            repeat(delta) { physics.onEnemyStandUpTap() }
            remoteStandUpTapLast = doc.standUpTaps
        }
        if (doc.yielded && physics.outcome == BoutOutcome.NONE) {
            physics.outcome = BoutOutcome.VICTORY
            physics.multiplayerOutcomeCode = "GUEST_YIELD"
            physics.statusBanner = "${physics.enemy.displayName.uppercase()} YIELDED"
            physics.statusBannerTimer = 99f
        }
    }

    fun onRemoteLiveStateReceived(doc: DuelLiveStateDoc?) {
        val session = _multiplayerSession.value ?: return
        if (session.isHost || doc == null) return
        physics.applyLiveStateDoc(doc, localIsHost = false)
    }

    fun exitMultiplayerToLobby(returnRoute: ScreenRoute = ScreenRoute.MULTIPLAYER) {
        _multiplayerSession.value = null
        mpInputCallback = null
        mpLiveStateCallback = null
        pendingRemoteInputDoc.set(null)
        pendingRemoteKick.set(false)
        pendingRemoteStandUpTaps.set(0L)
        pendingRemoteYielded.set(false)
        pendingRemoteLiveState.set(null)
        isPaused = false
        setScreenRoute(returnRoute)
    }

    fun startTournamentBout(level: Int? = null) {
        _multiplayerSession.value = null
        mpInputCallback = null
        mpLiveStateCallback = null
        isTournamentMode = true
        val chosenLevel = (level ?: _progress.value.highestLevelReached).coerceAtLeast(1)
        currentLevel = chosenLevel
        val enemyProfile = EnemyGenerator.forLevel(chosenLevel)
        currentTierIndex = enemyProfile.baseTier.tierNumber - 1
        val playerTier = _progress.value.selectedPlayerTier
        val playerWeapon = _progress.value.selectedWeapon
        val playerLoadout = _progress.value.armorLoadout

        resetInputs()
        physics.startBout(
            playerTier = playerTier,
            playerWeapon = playerWeapon,
            enemyTier = enemyProfile.baseTier,
            enemyWeapon = enemyProfile.weapon,
            enemyProfile = enemyProfile,
            playerLoadout = playerLoadout,
            enemyLoadout = enemyProfile.armorLoadout,
        )
        outcomeRecordedForBout = false
        lastBoutGoldReward = 0
        isPaused = false
        physics.cheats = _cheats.value
        physics.rollDragonEventForBout()
        _hudState.value = physics.snapshotHud(false, true, currentTierIndex, winStreak, 0)
        setScreenRoute(ScreenRoute.ARENA)
    }

    fun startFreeBout(enemyTier: ArmorTier) {
        _multiplayerSession.value = null
        mpInputCallback = null
        mpLiveStateCallback = null
        isTournamentMode = false
        currentTierIndex = enemyTier.tierNumber - 1
        currentLevel = enemyTier.tierNumber
        val profile = EnemyGenerator.forLevel(enemyTier.tierNumber)
        resetInputs()
        physics.startBout(
            playerTier = _progress.value.selectedPlayerTier,
            playerWeapon = _progress.value.selectedWeapon,
            enemyTier = enemyTier,
            enemyWeapon = enemyTier.defaultEnemyWeapon,
            enemyProfile = profile,
            playerLoadout = _progress.value.armorLoadout,
            enemyLoadout = profile.armorLoadout,
        )
        outcomeRecordedForBout = false
        lastBoutGoldReward = 0
        isPaused = false
        physics.cheats = _cheats.value
        physics.rollDragonEventForBout()
        _hudState.value = physics.snapshotHud(false, false, currentTierIndex, winStreak, 0)
        setScreenRoute(ScreenRoute.ARENA)
    }

    fun rematch() {
        val local = activeLocalSetup
        if (local != null) {
            startLocalBout(
                p1Name = local.p1Name,
                p1Tier = local.p1Tier,
                p1Weapon = local.p1Weapon,
                p2Name = local.p2Name,
                p2Tier = local.p2Tier,
                p2Weapon = local.p2Weapon,
                twoPlayer = local.twoPlayer,
                p1Loadout = local.p1Loadout,
                p2Loadout = local.p2Loadout,
            )
            return
        }
        val eTier = physics.enemy.tier
        val eWeapon = physics.enemy.weapon
        val eProfile = physics.enemy.enemyProfile
        val eLoadout = physics.enemy.armorLoadout
        val pTier = _progress.value.selectedPlayerTier
        val pWeapon = _progress.value.selectedWeapon
        val pLoadout = _progress.value.armorLoadout
        resetInputs()
        physics.startBout(
            playerTier = pTier,
            playerWeapon = pWeapon,
            enemyTier = eTier,
            enemyWeapon = eWeapon,
            enemyProfile = eProfile,
            playerLoadout = pLoadout,
            enemyLoadout = eLoadout,
        )
        outcomeRecordedForBout = false
        lastBoutGoldReward = 0
        isPaused = false
        physics.cheats = _cheats.value
        physics.rollDragonEventForBout()
        _hudState.value = physics.snapshotHud(false, isTournamentMode, currentTierIndex, winStreak, 0)
    }

    fun nextChallenger() {
        val nextLevel = currentLevel + 1
        val unlockedTierIdx = (nextLevel - 1).coerceIn(0, ArmorTier.entries.lastIndex)
        val currentPlayerIdx = _progress.value.selectedPlayerTier.tierNumber - 1
        if (unlockedTierIdx > currentPlayerIdx && nextLevel <= ArmorTier.entries.size) {
            val upgradedPlayerTier = ArmorTier.entries[unlockedTierIdx]
            val upgradedLoadout = ArmorLoadout.fromTier(upgradedPlayerTier)
            _progress.update {
                it.copy(
                    selectedPlayerTier = upgradedPlayerTier,
                    selectedHelmet = upgradedLoadout.helmet,
                    selectedChestplate = upgradedLoadout.chestplate,
                    selectedLeggings = upgradedLoadout.leggings,
                    selectedFootings = upgradedLoadout.footings,
                )
            }
            viewModelScope.launch { progressStore.setSelectedPlayerTier(upgradedPlayerTier) }
        }
        startTournamentBout(nextLevel)
    }

    fun selectWeapon(weapon: WeaponType) {
        if (!_progress.value.isWeaponOwned(weapon)) return
        _progress.update { it.copy(selectedWeapon = weapon) }
        viewModelScope.launch { progressStore.setSelectedWeapon(weapon) }
    }

    fun buyWeapon(weapon: WeaponType): Boolean {
        val state = _progress.value
        if (state.isWeaponOwned(weapon)) {
            selectWeapon(weapon)
            return true
        }
        val effectiveCost = if (_cheats.value.mods.freeShop) 0 else weapon.priceGold
        if (state.gold < effectiveCost) return false
        _progress.update {
            it.copy(
                gold = it.gold - effectiveCost,
                ownedWeapons = it.ownedWeapons + weapon.name,
                selectedWeapon = weapon,
            )
        }
        audioEngine.play(CombatSound.CoinPurse)
        viewModelScope.launch {
            if (effectiveCost == 0) {
                progressStore.unlockWeapons(setOf(weapon.name))
                progressStore.setSelectedWeapon(weapon)
            } else {
                progressStore.purchaseWeapon(weapon)
            }
        }
        return true
    }

    fun upgradeSkill(keyName: String, cost: Int, maxLevel: Int): Boolean {
        val state = _progress.value
        if (state.gold < cost) return false
        audioEngine.play(CombatSound.CoinPurse)
        viewModelScope.launch {
            progressStore.upgradeSkill(keyName, cost, maxLevel)
        }
        return true
    }

    // ---- Password-protected Cheat Ledger (password: Kyuubi123) ----

    fun tryUnlockCheats(password: String): Boolean {
        return if (password == CheatState.PASSWORD) {
            _cheats.update { it.copy(unlocked = true) }
            audioEngine.play(CombatSound.GripShift)
            true
        } else {
            false
        }
    }

    fun lockCheats() {
        _cheats.value = CheatState()
        physics.cheats = CheatState()
    }

    fun toggleCheat(transform: (CheatState) -> CheatState) {
        if (!_cheats.value.unlocked) return
        val next = transform(_cheats.value)
        _cheats.value = next
        physics.cheats = next
        _hudState.update { it.copy(cheatsActive = next.anyCombatActive) }
    }

    fun activateCheat(entry: CheatEntry): String? {
        if (!_cheats.value.unlocked) return null
        if (entry.kind == CheatKind.TOGGLE) {
            val cur = _cheats.value.activeIds
            val nextIds = if (cur.contains(entry.id)) cur - entry.id else cur + entry.id
            val next = _cheats.value.withActiveIds(nextIds)
            _cheats.value = next
            physics.cheats = next
            _hudState.update { it.copy(cheatsActive = next.anyCombatActive) }
            audioEngine.play(CombatSound.GripShift)
            return if (nextIds.contains(entry.id)) "${entry.name.uppercase()} ON" else "${entry.name.uppercase()} OFF"
        }
        return executeCheatAction(entry)
    }

    fun clearAllCheats() {
        if (!_cheats.value.unlocked) return
        val next = _cheats.value.withActiveIds(emptySet())
        _cheats.value = next
        physics.cheats = next
        _hudState.update { it.copy(cheatsActive = false) }
    }

    private fun executeCheatAction(entry: CheatEntry): String {
        val inArena = _screen.value == ScreenRoute.ARENA
        return when (val e = entry.effect) {
            is CheatEffect.GrantGold -> {
                grantCheatGold(e.amount)
                "+${e.amount} GOLD ADDED"
            }
            CheatEffect.ResetGold -> {
                _progress.update { it.copy(gold = 0) }
                viewModelScope.launch { progressStore.setGold(0) }
                "PURSE SET TO 0 G"
            }
            CheatEffect.UnlockAllWeapons -> {
                cheatUnlockAllWeapons()
                "ALL 48 WEAPONS UNLOCKED"
            }
            is CheatEffect.UnlockWeapon -> {
                _progress.update { it.copy(ownedWeapons = it.ownedWeapons + e.weapon.name) }
                audioEngine.play(CombatSound.SteelClashHigh)
                viewModelScope.launch { progressStore.unlockWeapons(setOf(e.weapon.name)) }
                "OWNED ${e.weapon.displayName.uppercase()}"
            }
            is CheatEffect.EquipWeapon -> {
                _progress.update {
                    it.copy(
                        ownedWeapons = it.ownedWeapons + e.weapon.name,
                        selectedWeapon = e.weapon,
                    )
                }
                if (inArena) physics.player.weapon = e.weapon
                audioEngine.play(CombatSound.SteelClashHigh)
                viewModelScope.launch {
                    progressStore.unlockWeapons(setOf(e.weapon.name))
                    progressStore.setSelectedWeapon(e.weapon)
                }
                "EQUIPPED ${e.weapon.displayName.uppercase()}"
            }
            is CheatEffect.UnlockCategory -> {
                val names = WeaponType.entries.filter { it.category == e.category }.map { it.name }.toSet()
                _progress.update { it.copy(ownedWeapons = it.ownedWeapons + names) }
                audioEngine.play(CombatSound.SteelClashHigh)
                viewModelScope.launch { progressStore.unlockWeapons(names) }
                "UNLOCKED ${e.category.name}"
            }
            is CheatEffect.SkipLevels -> {
                cheatSkipLevels(e.delta)
                "ADVANCED +${e.delta} LEVELS"
            }
            is CheatEffect.JumpToLevel -> {
                _progress.update {
                    it.copy(
                        highestLevelReached = e.level,
                        bestLevelCleared = max(it.bestLevelCleared, e.level - 1),
                        highestUnlockedTier = max(it.highestUnlockedTier, (e.level - 1).coerceIn(0, ArmorTier.entries.lastIndex)),
                    )
                }
                viewModelScope.launch { progressStore.setLevel(e.level) }
                "JUMPED TO LEVEL ${e.level}"
            }
            CheatEffect.ResetLevel -> {
                _progress.update {
                    it.copy(highestLevelReached = 1, bestLevelCleared = 0, highestUnlockedTier = 0)
                }
                viewModelScope.launch { progressStore.resetToLevelOne() }
                "RESET TO LEVEL 1"
            }
            is CheatEffect.AddStreak -> {
                winStreak = (winStreak + e.delta).coerceAtLeast(0)
                _progress.update { it.copy(bestStreak = max(it.bestStreak, winStreak)) }
                if (inArena) {
                    _hudState.value = physics.snapshotHud(isPaused, isTournamentMode, currentTierIndex, winStreak, lastBoutGoldReward)
                }
                "STREAK +${e.delta} (NOW $winStreak)"
            }
            CheatEffect.HealPlayer -> if (inArena) {
                physics.healPlayerFull(); "PLAYER HEALED"
            } else "ENTER ARENA TO HEAL"
            CheatEffect.RestoreStamina -> if (inArena) {
                physics.restorePlayerStamina(); "STAMINA RESTORED"
            } else "ENTER ARENA FIRST"
            CheatEffect.StandUpNow -> if (inArena) {
                physics.standUpPlayerNow(); "STANDING UP"
            } else "ENTER ARENA FIRST"
            CheatEffect.SlayEnemy -> if (inArena) {
                cheatSlayEnemyNow(); "FOE SLAIN"
            } else "ENTER ARENA FIRST"
            CheatEffect.InstantWinBout -> if (inArena) {
                cheatSlayEnemyNow(); "INSTANT VICTORY EXECUTED"
            } else "ENTER ARENA FIRST"
            CheatEffect.StaggerEnemy -> if (inArena) {
                physics.staggerEnemyNow(); "FOE STAGGERED"
            } else "ENTER ARENA FIRST"
            CheatEffect.DisarmEnemy -> if (inArena) {
                physics.disarmEnemyNow(); "FOE DISARMED"
            } else "ENTER ARENA FIRST"
            CheatEffect.BleedEnemy -> if (inArena) {
                physics.bleedEnemyNow(); "FOE BLEEDING"
            } else "ENTER ARENA FIRST"
            CheatEffect.CrushEnemyHelm -> if (inArena) {
                physics.crushEnemyHelmNow(); "HELM SHATTERED"
            } else "ENTER ARENA FIRST"
            is CheatEffect.SetEnemyWeapon -> if (inArena) {
                physics.setEnemyWeaponNow(e.weapon); "FOE: ${e.weapon.displayName.uppercase()}"
            } else "ENTER ARENA FIRST"
            is CheatEffect.SetEnemyTier -> if (inArena) {
                physics.setEnemyTierNow(e.tier); "FOE: ${e.tier.title.uppercase()}"
            } else "ENTER ARENA FIRST"
            is CheatEffect.SetPlayerTier -> {
                selectPlayerTier(e.tier)
                if (inArena) physics.setPlayerTierNow(e.tier)
                "P1 ARMOR: ${e.tier.title.uppercase()}"
            }
            CheatEffect.SummonDragon -> if (inArena) {
                if (physics.triggerDragonEventNow()) "RED DRAGON DESCENDS!" else "DRAGON UNAVAILABLE"
            } else "ENTER ARENA FIRST"
            CheatEffect.HealBoth -> if (inArena) {
                physics.adminHealBoth(); "BOTH FIGHTERS HEALED"
            } else "ENTER ARENA FIRST"
            CheatEffect.FullRecover -> if (inArena) {
                physics.adminFullRecoverPlayer(); "P1 FULLY RESTORED"
            } else "ENTER ARENA FIRST"
            CheatEffect.RestorePlayerLimbs -> if (inArena) {
                physics.adminRestorePlayerLimbs(); "P1 LIMBS RESTORED"
            } else "ENTER ARENA FIRST"
            CheatEffect.SlayDragonNow -> if (inArena) {
                if (physics.adminSlayDragonNow()) "ACTIVE WYRM SLAIN! +500G" else "NO ACTIVE WYRM"
            } else "ENTER ARENA FIRST"
            CheatEffect.HealDragonNow -> if (inArena) {
                if (physics.adminHealDragonNow()) "WYRM HEALED TO 100%" else "NO ACTIVE WYRM"
            } else "ENTER ARENA FIRST"
            CheatEffect.ForceMountDragon -> if (inArena) {
                if (physics.adminForceMountDragon()) "LEAPING ON WYRM!" else "MOUNT UNAVAILABLE"
            } else "ENTER ARENA FIRST"
            CheatEffect.DragonForceRage -> if (inArena) {
                if (physics.adminRageDragon()) "WYRM ENRAGED!" else "WYRM UNAVAILABLE"
            } else "ENTER ARENA FIRST"
            CheatEffect.SmiteEnemy -> if (inArena) {
                physics.adminSmiteEnemy(); "FOE SMITED!"
            } else "ENTER ARENA FIRST"
            CheatEffect.LaunchEnemy -> if (inArena) {
                physics.adminLaunchEnemy(); "FOE LAUNCHED!"
            } else "ENTER ARENA FIRST"
            CheatEffect.SwapPositions -> if (inArena) {
                physics.adminSwapPositions(); "POSITIONS SWAPPED"
            } else "ENTER ARENA FIRST"
            CheatEffect.ClearGoreNow -> if (inArena) {
                physics.adminClearGore(); "GORE & DEBRIS PURGED"
            } else "ENTER ARENA FIRST"
            CheatEffect.SeverEnemyArm -> if (inArena) {
                physics.adminSeverEnemyArm(isWeaponArm = true); "FOE SWORD ARM SEVERED"
            } else "ENTER ARENA FIRST"
            CheatEffect.SeverEnemyOffArm -> if (inArena) {
                physics.adminSeverEnemyArm(isWeaponArm = false); "FOE OFF-ARM SEVERED"
            } else "ENTER ARENA FIRST"
            CheatEffect.BreakEnemyPoise -> if (inArena) {
                physics.adminBreakEnemyPoise(); "FOE POISE SHATTERED"
            } else "ENTER ARENA FIRST"
            CheatEffect.FirestormBurst -> if (inArena) {
                physics.adminFirestormBurst(); "FIRESTORM TRIGGERED!"
            } else "ENTER ARENA FIRST"
            CheatEffect.ResetBoutNow -> if (inArena) {
                physics.adminResetBoutState(); "BOUT RESET TO START"
            } else "ENTER ARENA FIRST"
            CheatEffect.MirrorEnemyToPlayer -> if (inArena) {
                physics.adminCloneFoeGearToPlayer(); "CLONED FOE LOADOUT"
            } else "ENTER ARENA FIRST"
            CheatEffect.MirrorPlayerToEnemy -> if (inArena) {
                physics.adminClonePlayerGearToFoe(); "MIRRORED GEAR TO FOE"
            } else "ENTER ARENA FIRST"
            CheatEffect.MaxAccount -> {
                grantCheatGold(999_999)
                cheatUnlockAllWeapons()
                val lvl = max(_progress.value.highestLevelReached, 100)
                _progress.update {
                    it.copy(
                        highestLevelReached = lvl,
                        bestLevelCleared = max(it.bestLevelCleared, lvl - 1),
                        highestUnlockedTier = ArmorTier.entries.lastIndex,
                    )
                }
                viewModelScope.launch { progressStore.setLevel(lvl) }
                "MAX ACCOUNT APPLIED"
            }
            else -> entry.name.uppercase()
        }
    }

    fun grantCheatGold(amount: Int = 5000) {
        if (!_cheats.value.unlocked) return
        _progress.update { it.copy(gold = (it.gold + amount).coerceIn(0, 999_999)) }
        audioEngine.play(CombatSound.CoinPurse)
        viewModelScope.launch { progressStore.addGold(amount) }
    }

    fun cheatUnlockAllWeapons() {
        if (!_cheats.value.unlocked) return
        _progress.update { it.copy(ownedWeapons = WeaponType.entries.map { w -> w.name }.toSet()) }
        audioEngine.play(CombatSound.SteelClashHigh)
        viewModelScope.launch { progressStore.unlockAllWeapons() }
    }

    fun cheatSkipLevels(delta: Int = 5) {
        if (!_cheats.value.unlocked) return
        _progress.update {
            val next = (it.highestLevelReached + delta).coerceAtLeast(1)
            it.copy(
                highestLevelReached = next,
                bestLevelCleared = max(it.bestLevelCleared, next - 1),
                highestUnlockedTier = max(it.highestUnlockedTier, (next - 1).coerceIn(0, ArmorTier.entries.lastIndex)),
            )
        }
        viewModelScope.launch { progressStore.skipLevels(delta) }
    }

    fun cheatSlayEnemyNow() {
        if (!_cheats.value.unlocked || _screen.value != ScreenRoute.ARENA) return
        physics.forceKillEnemy()
        isPaused = false
        _hudState.value = physics.snapshotHud(false, isTournamentMode, currentTierIndex, winStreak, lastBoutGoldReward)
    }

    fun selectPlayerTier(tier: ArmorTier) {
        val loadout = ArmorLoadout.fromTier(tier)
        _progress.update {
            it.copy(
                selectedPlayerTier = tier,
                selectedHelmet = loadout.helmet,
                selectedChestplate = loadout.chestplate,
                selectedLeggings = loadout.leggings,
                selectedFootings = loadout.footings,
            )
        }
        viewModelScope.launch { progressStore.setSelectedPlayerTier(tier) }
    }

    fun selectHelmet(piece: HelmetPiece) {
        _progress.update { it.copy(selectedHelmet = piece) }
        viewModelScope.launch { progressStore.setSelectedHelmet(piece) }
    }

    fun selectChestplate(piece: ChestplatePiece) {
        _progress.update { it.copy(selectedChestplate = piece) }
        viewModelScope.launch { progressStore.setSelectedChestplate(piece) }
    }

    fun selectLeggings(piece: LeggingsPiece) {
        _progress.update { it.copy(selectedLeggings = piece) }
        viewModelScope.launch { progressStore.setSelectedLeggings(piece) }
    }

    fun selectFootings(piece: FootingsPiece) {
        _progress.update { it.copy(selectedFootings = piece) }
        viewModelScope.launch { progressStore.setSelectedFootings(piece) }
    }

    fun toggleMute() {
        val newMuted = !_progress.value.muted
        audioEngine.muted = newMuted
        _progress.update { it.copy(muted = newMuted) }
        viewModelScope.launch { progressStore.setMuted(newMuted) }
    }

    fun setGoreQuality(level: QualityLevel) {
        _progress.update { it.copy(goreQuality = level) }
        physics.applyQualitySettings(
            gore = level,
            effects = _progress.value.effectsQuality,
            details = _progress.value.detailsQuality,
        )
        viewModelScope.launch { progressStore.setGoreQuality(level) }
    }

    fun setEffectsQuality(level: QualityLevel) {
        _progress.update { it.copy(effectsQuality = level) }
        physics.applyQualitySettings(
            gore = _progress.value.goreQuality,
            effects = level,
            details = _progress.value.detailsQuality,
        )
        viewModelScope.launch { progressStore.setEffectsQuality(level) }
    }

    fun setDetailsQuality(level: QualityLevel) {
        _progress.update { it.copy(detailsQuality = level) }
        physics.applyQualitySettings(
            gore = _progress.value.goreQuality,
            effects = _progress.value.effectsQuality,
            details = level,
        )
        viewModelScope.launch { progressStore.setDetailsQuality(level) }
    }

    fun applyQualityPreset(level: QualityLevel) {
        _progress.update {
            it.copy(
                goreQuality = level,
                effectsQuality = level,
                detailsQuality = level,
            )
        }
        physics.applyQualitySettings(gore = level, effects = level, details = level)
        viewModelScope.launch { progressStore.setAllQualityLevels(level, level, level) }
    }

    fun setPerformanceEnhancer(enabled: Boolean) {
        _progress.update { it.copy(performanceEnhancer = enabled) }
        physics.applyQualitySettings(
            gore = _progress.value.goreQuality,
            effects = _progress.value.effectsQuality,
            details = _progress.value.detailsQuality,
            enhancer = enabled,
        )
        viewModelScope.launch { progressStore.setPerformanceEnhancer(enabled) }
    }

    fun setUiScale(scale: Float) {
        val snapped = (kotlin.math.round(scale * 20f) / 20f).coerceIn(0.25f, 2.0f)
        _progress.update { it.copy(uiScale = snapped) }
        viewModelScope.launch { progressStore.setUiScale(snapped) }
    }

    fun setMasterVolume(volume: Float) {
        val snapped = (kotlin.math.round(volume * 20f) / 20f).coerceIn(0f, 1f)
        audioEngine.masterVolume = snapped
        _progress.update { it.copy(masterVolume = snapped) }
        viewModelScope.launch { progressStore.setMasterVolume(snapped) }
    }

    fun setVocalsEnabled(enabled: Boolean) {
        audioEngine.vocalsEnabled = enabled
        _progress.update { it.copy(vocalsEnabled = enabled) }
        viewModelScope.launch { progressStore.setVocalsEnabled(enabled) }
    }

    fun setHapticsEnabled(enabled: Boolean) {
        _progress.update { it.copy(hapticsEnabled = enabled) }
        viewModelScope.launch { progressStore.setHapticsEnabled(enabled) }
    }

    fun setScreenShake(shake: Float) {
        val snapped = (kotlin.math.round(shake * 20f) / 20f).coerceIn(0f, 1.5f)
        physics.screenShakeScale = snapped
        _progress.update { it.copy(screenShake = snapped) }
        viewModelScope.launch { progressStore.setScreenShake(snapped) }
    }

    fun setHitStopEnabled(enabled: Boolean) {
        physics.hitStopEnabled = enabled
        _progress.update { it.copy(hitStopEnabled = enabled) }
        viewModelScope.launch { progressStore.setHitStopEnabled(enabled) }
    }

    fun setBladeSensitivity(sensitivity: Float) {
        val snapped = (kotlin.math.round(sensitivity * 20f) / 20f).coerceIn(0.5f, 2.0f)
        _progress.update { it.copy(bladeSensitivity = snapped) }
        viewModelScope.launch { progressStore.setBladeSensitivity(snapped) }
    }

    fun setLeftHandedControls(enabled: Boolean) {
        _progress.update { it.copy(leftHandedControls = enabled) }
        viewModelScope.launch { progressStore.setLeftHandedControls(enabled) }
    }

    fun setShowControlHints(enabled: Boolean) {
        _progress.update { it.copy(showControlHints = enabled) }
        viewModelScope.launch { progressStore.setShowControlHints(enabled) }
    }

    fun setShowCombatCallouts(enabled: Boolean) {
        physics.showCombatCallouts = enabled
        _progress.update { it.copy(showCombatCallouts = enabled) }
        viewModelScope.launch { progressStore.setShowCombatCallouts(enabled) }
    }

    fun testClashSound() {
        audioEngine.play(CombatSound.SteelClashHigh)
    }

    fun resetAllSettings() {
        audioEngine.muted = false
        audioEngine.masterVolume = 1.0f
        audioEngine.vocalsEnabled = true
        physics.screenShakeScale = 1.0f
        physics.hitStopEnabled = true
        physics.showCombatCallouts = true
        physics.applyQualitySettings(
            gore = QualityLevel.HIGH,
            effects = QualityLevel.HIGH,
            details = QualityLevel.HIGH,
            enhancer = false,
        )
        _progress.update {
            it.copy(
                muted = false,
                goreQuality = QualityLevel.HIGH,
                effectsQuality = QualityLevel.HIGH,
                detailsQuality = QualityLevel.HIGH,
                uiScale = 0.75f,
                masterVolume = 1.0f,
                vocalsEnabled = true,
                hapticsEnabled = true,
                screenShake = 1.0f,
                hitStopEnabled = true,
                bladeSensitivity = 1.0f,
                leftHandedControls = false,
                showControlHints = true,
                showCombatCallouts = true,
                performanceEnhancer = false,
            )
        }
        viewModelScope.launch { progressStore.resetSettingsToDefaults() }
    }

    val settingsActions: com.example.ui.SettingsActions by lazy {
        com.example.ui.SettingsActions(
            onSetGoreQuality = ::setGoreQuality,
            onSetEffectsQuality = ::setEffectsQuality,
            onSetDetailsQuality = ::setDetailsQuality,
            onApplyPreset = ::applyQualityPreset,
            onSetPerformanceEnhancer = ::setPerformanceEnhancer,
            onSetUiScale = ::setUiScale,
            onToggleMute = ::toggleMute,
            onSetMasterVolume = ::setMasterVolume,
            onSetVocalsEnabled = ::setVocalsEnabled,
            onSetHapticsEnabled = ::setHapticsEnabled,
            onSetScreenShake = ::setScreenShake,
            onSetHitStopEnabled = ::setHitStopEnabled,
            onSetBladeSensitivity = ::setBladeSensitivity,
            onSetLeftHandedControls = ::setLeftHandedControls,
            onSetShowControlHints = ::setShowControlHints,
            onSetShowCombatCallouts = ::setShowCombatCallouts,
            onTestSound = ::testClashSound,
            onResetDefaults = ::resetAllSettings,
        )
    }

    fun togglePause() {
        if (physics.outcome != BoutOutcome.NONE) return
        if (_multiplayerSession.value != null) {
            // Online matches keep running live; opening pause toggles local menu only
            isPaused = !isPaused
            _hudState.update { it.copy(isPaused = isPaused) }
            return
        }
        isPaused = !isPaused
        _hudState.update { it.copy(isPaused = isPaused) }
    }

    fun yieldBout() {
        if (physics.outcome != BoutOutcome.NONE) return
        val session = _multiplayerSession.value
        if (session != null) {
            isPaused = false
            if (session.isHost) {
                physics.outcome = BoutOutcome.YIELD
                physics.multiplayerOutcomeCode = "HOST_YIELD"
                physics.statusBanner = "YIELDED"
                physics.statusBannerTimer = 99f
                val doc = physics.toLiveStateDoc(session.localUid, mpMemberUids, session.roundNumber, ++liveStateSeq)
                mpLiveStateCallback?.invoke(session.roomCode, doc, true)
            } else {
                localYielded = true
                mpInputCallback?.invoke(
                    session.roomCode,
                    mpMemberUids,
                    playerInput,
                    localStandUpTapCount,
                    true,
                    true,
                )
            }
            winStreak = 0
            outcomeRecordedForBout = true
            _hudState.value = physics.snapshotHud(false, false, currentTierIndex, winStreak, lastBoutGoldReward, session)
            return
        }
        physics.outcome = BoutOutcome.YIELD
        physics.statusBanner = "YIELDED"
        winStreak = 0
        outcomeRecordedForBout = true
        _hudState.value = physics.snapshotHud(false, isTournamentMode, currentTierIndex, winStreak, lastBoutGoldReward)
    }

    // ---- Player live input hooks ----

    private fun localFighter(): Fighter =
        if (_multiplayerSession.value?.isHost == false) physics.enemy else physics.player

    fun setMoveInput(moveX: Float) {
        playerInput.moveX = moveX.coerceIn(-1f, 1f)
    }

    fun toggleHalfSword() {
        if (!localFighter().weapon.canHalfSword) return
        playerInput.wantsHalfSword = !playerInput.wantsHalfSword
    }

    fun setGuardHold(active: Boolean) {
        playerInput.wantsGuard = active
    }

    fun triggerKick() {
        playerInput.triggerKick = true
    }

    fun triggerDragonMount() {
        if (physics.outcome != BoutOutcome.NONE || isPaused) return
        val session = _multiplayerSession.value
        if (session != null && !session.isHost) return
        physics.triggerDragonMount(forPlayer = true)
    }

    fun onDragonMountHoldTap() {
        if (physics.outcome != BoutOutcome.NONE || isPaused) return
        val session = _multiplayerSession.value
        if (session != null && !session.isHost) return
        physics.onDragonMountHoldTap()
    }

    fun onStandUpTap() {
        if (physics.outcome != BoutOutcome.NONE) return
        val session = _multiplayerSession.value
        if (session == null && isPaused) return
        val lf = localFighter()
        if (lf.isFallen && lf.hp > 0.015f) {
            if (session != null && !session.isHost) {
                localStandUpTapCount++
                mpInputCallback?.invoke(
                    session.roomCode,
                    mpMemberUids,
                    playerInput,
                    localStandUpTapCount,
                    localYielded,
                    true,
                )
            } else {
                physics.onPlayerStandUpTap()
            }
            _hapticEvent.value = 0.24f
        }
    }

    private var isHoldingBladeDrag = false
    private var slashFollowThroughTimer = 0f

    fun onBladeDragDelta(dxPx: Float, dyPx: Float, densityScale: Float) {
        // Scale gently by sqrt(density) so swings cover the same comfortable thumb distance on all phones
        val dpiNorm = sqrt(max(1.0f, densityScale))
        val sens = _progress.value.bladeSensitivity.coerceIn(0.5f, 2.0f)
        val posScale = ((0.0062f / dpiNorm) * sens).coerceIn(0.0014f, 0.014f)
        val facing = localFighter().facing

        val forwardDelta = dxPx * posScale * facing
        val upDelta = -dyPx * posScale

        dragLocalX = (dragLocalX + forwardDelta * 1.15f).coerceIn(-0.06f, 0.72f)
        dragLocalY = (dragLocalY + upDelta * 1.15f).coerceIn(0.62f, 1.88f)

        val dragSpeed = sqrt(dxPx * dxPx + dyPx * dyPx)
        if (dragSpeed > 1.8f) {
            val isFastForwardThrust = forwardDelta > 0.018f && kotlin.math.abs(upDelta) < forwardDelta * 0.65f
            if (isFastForwardThrust) {
                thrustPulse = (thrustPulse + forwardDelta * 4.5f).coerceAtMost(1.0f)
                val aimAngle = ((dragLocalY - 1.24f) * 0.50f).coerceIn(-0.55f, 0.65f)
                dragAngle = lerpAngle(dragAngle, aimAngle, 0.55f)
            } else {
                // Direct angular sweep driven primarily by thumb movement + hand elevation
                val verticalArc = upDelta * 3.8f
                val backWindup = if (forwardDelta < -0.01f && dragLocalY > 1.2f) -forwardDelta * 2.2f else 0f
                val rawTarget = (dragAngle + verticalArc + backWindup).coerceIn(-1.75f, 2.55f)
                // Gently steer toward the actual stroke direction when sweeping vertically/diagonally
                val strokeAngle = atan2(upDelta, forwardDelta * 0.8f + 0.15f)
                val blended = if (kotlin.math.abs(upDelta) > 0.015f && forwardDelta < 0.02f) {
                    lerpAngle(rawTarget, (dragLocalY - 1.18f) * 2.2f, 0.25f)
                } else {
                    lerpAngle(rawTarget, strokeAngle, 0.34f)
                }
                dragAngle = blended.coerceIn(-1.78f, 2.58f)
                if (dragSpeed > 16f && upDelta < -0.01f) {
                    slashFollowThroughTimer = 0.14f
                }
            }
        }

        isHoldingBladeDrag = true
        playerInput.isDraggingBlade = true
        playerInput.handTargetX = dragLocalX
        playerInput.handTargetY = dragLocalY
        playerInput.bladeLocalAngle = dragAngle
    }

    fun onBladeQuickThrust() {
        dragLocalX = 0.72f
        val lf = localFighter()
        dragLocalY = if (lf.gripMode == GripMode.HALF_SWORD) 1.48f else 1.28f
        thrustPulse = 1.0f
        dragAngle = if (lf.gripMode == GripMode.HALF_SWORD) 0.14f else 0.04f
        playerInput.handTargetX = dragLocalX
        playerInput.handTargetY = dragLocalY
        playerInput.bladeLocalAngle = dragAngle
        slashFollowThroughTimer = 0.22f
    }

    fun onBladeQuickSlash() {
        val lf = localFighter()
        // Alternate crisp overhead chop <-> rising diagonal cut for snappy one-tap fencing
        val startHigh = dragAngle < 0.85f
        if (startHigh) {
            dragLocalX = 0.62f
            dragLocalY = 0.92f
            dragAngle = -0.78f
            // Whip from overhead downward through opponent's torso/head
            lf.bladeAngle = if (lf.facing > 0) 2.15f else (PI.toFloat() - 2.15f)
            lf.bladeAngVel = -lf.facing * 12f
        } else {
            dragLocalX = 0.60f
            dragLocalY = 1.56f
            dragAngle = 1.15f
            lf.bladeAngle = if (lf.facing > 0) -0.95f else (PI.toFloat() + 0.95f)
            lf.bladeAngVel = lf.facing * 11f
        }
        playerInput.handTargetX = dragLocalX
        playerInput.handTargetY = dragLocalY
        playerInput.bladeLocalAngle = dragAngle
        slashFollowThroughTimer = 0.28f
    }

    fun onBladeRelease() {
        isHoldingBladeDrag = false
        playerInput.isDraggingBlade = false
    }

    // ---- Player 2 (Local 2P) live input hooks ----

    fun setLocalP2MoveInput(moveX: Float) {
        localP2Input.moveX = moveX.coerceIn(-1f, 1f)
    }

    fun toggleLocalP2HalfSword() {
        if (!physics.enemy.weapon.canHalfSword) return
        localP2Input.wantsHalfSword = !localP2Input.wantsHalfSword
    }

    fun setLocalP2GuardHold(active: Boolean) {
        localP2Input.wantsGuard = active
    }

    fun triggerLocalP2Kick() {
        localP2Input.triggerKick = true
    }

    fun onLocalP2StandUpTap() {
        if (physics.outcome != BoutOutcome.NONE || isPaused) return
        if (physics.isLocalPvpMode && physics.enemy.isFallen && physics.enemy.hp > 0.015f) {
            physics.onLocalP2StandUpTap()
            _hapticEvent.value = 0.24f
        }
    }

    fun onLocalP2BladeDragDelta(dxPx: Float, dyPx: Float, densityScale: Float) {
        val dpiNorm = sqrt(max(1.0f, densityScale))
        val sens = _progress.value.bladeSensitivity.coerceIn(0.5f, 2.0f)
        val posScale = ((0.0062f / dpiNorm) * sens).coerceIn(0.0014f, 0.014f)
        val facing = physics.enemy.facing

        val forwardDelta = dxPx * posScale * facing
        val upDelta = -dyPx * posScale

        p2DragLocalX = (p2DragLocalX + forwardDelta * 1.15f).coerceIn(-0.06f, 0.72f)
        p2DragLocalY = (p2DragLocalY + upDelta * 1.15f).coerceIn(0.62f, 1.88f)

        val dragSpeed = sqrt(dxPx * dxPx + dyPx * dyPx)
        if (dragSpeed > 1.8f) {
            val isFastForwardThrust = forwardDelta > 0.018f && kotlin.math.abs(upDelta) < forwardDelta * 0.65f
            if (isFastForwardThrust) {
                p2ThrustPulse = (p2ThrustPulse + forwardDelta * 4.5f).coerceAtMost(1.0f)
                val aimAngle = ((p2DragLocalY - 1.24f) * 0.50f).coerceIn(-0.55f, 0.65f)
                p2DragAngle = lerpAngle(p2DragAngle, aimAngle, 0.55f)
            } else {
                val verticalArc = upDelta * 3.8f
                val backWindup = if (forwardDelta < -0.01f && p2DragLocalY > 1.2f) -forwardDelta * 2.2f else 0f
                val rawTarget = (p2DragAngle + verticalArc + backWindup).coerceIn(-1.75f, 2.55f)
                val strokeAngle = atan2(upDelta, forwardDelta * 0.8f + 0.15f)
                val blended = if (kotlin.math.abs(upDelta) > 0.015f && forwardDelta < 0.02f) {
                    lerpAngle(rawTarget, (p2DragLocalY - 1.18f) * 2.2f, 0.25f)
                } else {
                    lerpAngle(rawTarget, strokeAngle, 0.34f)
                }
                p2DragAngle = blended.coerceIn(-1.78f, 2.58f)
                if (dragSpeed > 16f && upDelta < -0.01f) {
                    p2SlashFollowThroughTimer = 0.14f
                }
            }
        }

        p2HoldingBladeDrag = true
        localP2Input.isDraggingBlade = true
        localP2Input.handTargetX = p2DragLocalX
        localP2Input.handTargetY = p2DragLocalY
        localP2Input.bladeLocalAngle = p2DragAngle
    }

    fun onLocalP2BladeQuickThrust() {
        val ef = physics.enemy
        p2DragLocalX = 0.72f
        p2DragLocalY = if (ef.gripMode == GripMode.HALF_SWORD) 1.48f else 1.28f
        p2ThrustPulse = 1.0f
        p2DragAngle = if (ef.gripMode == GripMode.HALF_SWORD) 0.14f else 0.04f
        localP2Input.handTargetX = p2DragLocalX
        localP2Input.handTargetY = p2DragLocalY
        localP2Input.bladeLocalAngle = p2DragAngle
        p2SlashFollowThroughTimer = 0.22f
    }

    fun onLocalP2BladeQuickSlash() {
        val ef = physics.enemy
        val startHigh = p2DragAngle < 0.85f
        if (startHigh) {
            p2DragLocalX = 0.62f
            p2DragLocalY = 0.92f
            p2DragAngle = -0.78f
            ef.bladeAngle = if (ef.facing > 0) 2.15f else (PI.toFloat() - 2.15f)
            ef.bladeAngVel = -ef.facing * 12f
        } else {
            p2DragLocalX = 0.60f
            p2DragLocalY = 1.56f
            p2DragAngle = 1.15f
            ef.bladeAngle = if (ef.facing > 0) -0.95f else (PI.toFloat() + 0.95f)
            ef.bladeAngVel = ef.facing * 11f
        }
        localP2Input.handTargetX = p2DragLocalX
        localP2Input.handTargetY = p2DragLocalY
        localP2Input.bladeLocalAngle = p2DragAngle
        p2SlashFollowThroughTimer = 0.28f
    }

    fun onLocalP2BladeRelease() {
        p2HoldingBladeDrag = false
        localP2Input.isDraggingBlade = false
    }

    fun tickFrame(deltaSeconds: Float) {
        val session = _multiplayerSession.value
        if (_screen.value != ScreenRoute.ARENA || (isPaused && session == null)) return

        // Return thrust boost smoothly
        thrustPulse = (thrustPulse - deltaSeconds * 3.6f).coerceAtLeast(0f)
        playerInput.thrustBoost = thrustPulse
        if (slashFollowThroughTimer > 0f) {
            slashFollowThroughTimer = (slashFollowThroughTimer - deltaSeconds).coerceAtLeast(0f)
        }

        // If user released blade drag (and not finishing a quick slash/thrust), relax smoothly back to guard
        if (!isHoldingBladeDrag && slashFollowThroughTimer <= 0f && !playerInput.wantsGuard) {
            val restX = if (playerInput.wantsHalfSword) 0.42f else 0.36f
            val restY = if (playerInput.wantsHalfSword) 1.28f else 1.24f
            val restAngle = if (playerInput.wantsHalfSword) 0.16f else 0.62f
            dragLocalX += (restX - dragLocalX) * (deltaSeconds * 3.2f).coerceAtMost(1f)
            dragLocalY += (restY - dragLocalY) * (deltaSeconds * 3.2f).coerceAtMost(1f)
            dragAngle = lerpAngle(dragAngle, restAngle, (deltaSeconds * 2.8f).coerceAtMost(1f))
            playerInput.handTargetX = dragLocalX
            playerInput.handTargetY = dragLocalY
            playerInput.bladeLocalAngle = dragAngle
        }

        if (physics.isLocalPvpMode) {
            p2ThrustPulse = (p2ThrustPulse - deltaSeconds * 3.6f).coerceAtLeast(0f)
            localP2Input.thrustBoost = p2ThrustPulse
            if (p2SlashFollowThroughTimer > 0f) {
                p2SlashFollowThroughTimer = (p2SlashFollowThroughTimer - deltaSeconds).coerceAtLeast(0f)
            }
            if (!p2HoldingBladeDrag && p2SlashFollowThroughTimer <= 0f && !localP2Input.wantsGuard) {
                val restX = if (localP2Input.wantsHalfSword) 0.42f else 0.36f
                val restY = if (localP2Input.wantsHalfSword) 1.28f else 1.24f
                val restAngle = if (localP2Input.wantsHalfSword) 0.16f else 0.62f
                p2DragLocalX += (restX - p2DragLocalX) * (deltaSeconds * 3.2f).coerceAtMost(1f)
                p2DragLocalY += (restY - p2DragLocalY) * (deltaSeconds * 3.2f).coerceAtMost(1f)
                p2DragAngle = lerpAngle(p2DragAngle, restAngle, (deltaSeconds * 2.8f).coerceAtMost(1f))
                localP2Input.handTargetX = p2DragLocalX
                localP2Input.handTargetY = p2DragLocalY
                localP2Input.bladeLocalAngle = p2DragAngle
            }
            physics.localP2Input = localP2Input
        }

        val kickUrgent = playerInput.triggerKick
        if (session != null) {
            if (session.isHost) {
                val directDoc = pendingRemoteInputDoc.getAndSet(null)
                if (directDoc != null) {
                    val ctrl = directDoc.toControlInput()
                    if (pendingRemoteKick.getAndSet(false)) {
                        ctrl.triggerKick = true
                    }
                    physics.remoteEnemyInput = ctrl
                } else if (pendingRemoteKick.getAndSet(false)) {
                    physics.remoteEnemyInput = physics.remoteEnemyInput.copy(triggerKick = true)
                }
                val latestTaps = pendingRemoteStandUpTaps.get()
                if (latestTaps > remoteStandUpTapLast) {
                    val delta = (latestTaps - remoteStandUpTapLast).coerceAtMost(4L).toInt()
                    repeat(delta) { physics.onEnemyStandUpTap() }
                    remoteStandUpTapLast = latestTaps
                }
                if (pendingRemoteYielded.getAndSet(false) && physics.outcome == BoutOutcome.NONE) {
                    physics.outcome = BoutOutcome.VICTORY
                    physics.multiplayerOutcomeCode = "GUEST_YIELD"
                    physics.statusBanner = "${physics.enemy.displayName.uppercase()} YIELDED"
                    physics.statusBannerTimer = 99f
                }

                physics.stepFrame(deltaSeconds, playerInput)
                // Clear latched one-shot remote kick after Host stepped physics
                if (physics.remoteEnemyInput.triggerKick) {
                    physics.remoteEnemyInput = physics.remoteEnemyInput.copy(triggerKick = false)
                }
                val outcomeChanged = physics.outcome != BoutOutcome.NONE && lastPublishedMpOutcome == BoutOutcome.NONE
                if (outcomeChanged) lastPublishedMpOutcome = physics.outcome
                val liveDoc = physics.toLiveStateDoc(
                    hostId = session.localUid,
                    memberUids = mpMemberUids,
                    roundNumber = session.roundNumber,
                    seq = ++liveStateSeq,
                )
                mpLiveStateCallback?.invoke(session.roomCode, liveDoc, outcomeChanged)
            } else {
                val directState = pendingRemoteLiveState.getAndSet(null)
                if (directState != null) {
                    physics.applyLiveStateDoc(directState, localIsHost = false)
                }
                // Pass Guest's own input for instant local blade/hand prediction while reconciling with Host
                physics.stepFrame(deltaSeconds, playerInput)
                mpInputCallback?.invoke(
                    session.roomCode,
                    mpMemberUids,
                    playerInput,
                    localStandUpTapCount,
                    localYielded,
                    kickUrgent,
                )
            }
        } else {
            physics.stepFrame(deltaSeconds, playerInput)
        }
        playerInput.triggerKick = false
        localP2Input.triggerKick = false

        // Dispatch audio events (deduplicated per frame)
        dispatchSoundQueue(physics.drainSoundQueue(), volumeMultiplier = 1.0f)

        // Award bonus gold immediately when the player and enemy slay the dragon
        val dragonGold = physics.drainDragonBonusGold()
        if (dragonGold > 0) {
            _progress.update { it.copy(gold = it.gold + dragonGold) }
            viewModelScope.launch { progressStore.addGold(dragonGold) }
        }

        // Dispatch haptic pulse
        val haptic = physics.drainHaptic()
        if (haptic > 0.05f) {
            _hapticEvent.value = haptic
        }

        // Record outcome once
        if (physics.outcome != BoutOutcome.NONE && !outcomeRecordedForBout) {
            outcomeRecordedForBout = true
            if (physics.isLocalPvpMode || activeLocalSetup != null) {
                // Local duels & skirmishes don't award tournament progression/gold
                lastBoutGoldReward = 0
            } else if (session != null) {
                when (physics.outcome) {
                    BoutOutcome.VICTORY -> {
                        winStreak++
                        val goldEarned = 85 + physics.gapCrits * 15
                        lastBoutGoldReward = goldEarned
                        _progress.update { it.copy(gold = it.gold + goldEarned) }
                        audioEngine.play(CombatSound.CoinPurse)
                        viewModelScope.launch { progressStore.addGold(goldEarned) }
                    }
                    BoutOutcome.DEFEAT, BoutOutcome.YIELD -> {
                        winStreak = 0
                    }
                    BoutOutcome.NONE -> Unit
                }
            } else {
                when (physics.outcome) {
                    BoutOutcome.VICTORY -> {
                        winStreak++
                        val bossBonus = if (physics.enemy.isBoss) 150 else 0
                        val streakBonus = (winStreak * 12).coerceAtMost(120)
                        val baseGold = 55 + currentLevel * 22 + physics.gapCrits * 15 + bossBonus + streakBonus
                        val goldEarned = (baseGold * _cheats.value.mods.goldRewardMult).toInt().coerceAtLeast(baseGold)
                        lastBoutGoldReward = goldEarned
                        _progress.update { it.copy(gold = it.gold + goldEarned) }
                        audioEngine.play(CombatSound.CoinPurse)
                        viewModelScope.launch {
                            progressStore.recordVictory(
                                levelCleared = currentLevel,
                                streak = winStreak,
                                gapCritsEarned = physics.gapCrits,
                                goldEarned = goldEarned,
                            )
                        }
                    }
                    BoutOutcome.DEFEAT, BoutOutcome.YIELD -> {
                        winStreak = 0
                    }
                    BoutOutcome.NONE -> Unit
                }
            }
        }

        hudSyncTick++
        val prevHud = _hudState.value
        val p = physics.player
        val e = physics.enemy
        val discreteChanged = prevHud.boutOutcome != physics.outcome ||
            prevHud.isPaused != isPaused ||
            prevHud.statusBanner != physics.statusBanner ||
            prevHud.playerGuard != p.guardHold ||
            prevHud.playerGrip != p.gripMode ||
            prevHud.kickReady != (p.kickCooldown <= 0f) ||
            prevHud.playerFallen != p.isFallen ||
            prevHud.playerDead != (p.isDead || p.isDecapitated) ||
            prevHud.playerBleeding != (p.bleedRate > 0f) ||
            prevHud.enemyBleeding != (e.bleedRate > 0f) ||
            prevHud.enemyGuard != e.guardHold ||
            prevHud.enemyGrip != e.gripMode ||
            prevHud.enemyFallen != e.isFallen ||
            prevHud.enemyDead != (e.isDead || e.isDecapitated) ||
            prevHud.cheatsActive != physics.cheats.anyCombatActive ||
            prevHud.landedHits != physics.landedHits ||
            prevHud.parries != physics.parries ||
            prevHud.gapCrits != physics.gapCrits ||
            prevHud.goldReward != lastBoutGoldReward ||
            prevHud.dragonActive != physics.dragon.isActive ||
            prevHud.dragonPhase != physics.dragon.phase ||
            prevHud.dragonCanMount != physics.canFighterMountDragon(p) ||
            prevHud.dragonMounted != (physics.dragon.mountedByPlayer != null) ||
            prevHud.dragonMountStage != physics.dragon.mountStage ||
            physics.dragon.mountStage == 2 ||
            (prevHud.localRespawnTimer > 0f) != (p.respawnTimer > 0f) ||
            kotlin.math.abs(prevHud.dragonHp - physics.dragon.hpFraction) >= 0.01f ||
            kotlin.math.abs(prevHud.playerHp - p.hp) >= 0.012f ||
            kotlin.math.abs(prevHud.enemyHp - e.hp) >= 0.012f ||
            (prevHud.boutDurationSec < 6f) != (physics.boutTime < 6f)
        if (discreteChanged || hudSyncTick >= 5) {
            hudSyncTick = 0
            _hudState.value = physics.snapshotHud(isPaused, isTournamentMode, currentTierIndex, winStreak, lastBoutGoldReward, session)
        }
        _frameCounter.value = _frameCounter.value + 1L
    }

    private fun dispatchSoundQueue(sounds: List<CombatSound>, volumeMultiplier: Float = 1.0f) {
        if (sounds.isEmpty()) return
        var playedMask = 0
        for (i in sounds.indices) {
            val s = sounds[i]
            val bit = 1 shl when (s) {
                CombatSound.SteelClashHigh -> 0
                CombatSound.SteelClashLow -> 1
                CombatSound.PlateRicochet -> 2
                CombatSound.BluntCrunch -> 3
                CombatSound.FleshCut -> 4
                CombatSound.KickThud -> 5
                CombatSound.BodyFall -> 6
                CombatSound.ArmorClankHeavy -> 7
                CombatSound.CrowdCheer -> 8
                CombatSound.Whoosh -> 9
                CombatSound.GripShift -> 10
                CombatSound.PainGroanLight -> 11
                CombatSound.PainGroanHeavy -> 12
                CombatSound.PainGroanHelm -> 13
                CombatSound.DeathRattle -> 14
                CombatSound.EffortGrunt -> 15
                CombatSound.FleshGurgle -> 16
                CombatSound.BoneBreak -> 17
                CombatSound.CoinPurse -> 18
                CombatSound.DragonRoar -> 19
                CombatSound.DragonFire -> 20
            }
            if ((playedMask and bit) == 0) {
                playedMask = playedMask or bit
                audioEngine.play(s, volumeScaleMultiplier = volumeMultiplier)
            }
        }
    }

    fun clearHapticEvent() {
        _hapticEvent.value = 0f
    }

    private fun resetInputs() {
        playerInput.moveX = 0f
        playerInput.wantsGuard = false
        playerInput.wantsHalfSword = false
        playerInput.triggerKick = false
        playerInput.isDraggingBlade = false
        playerInput.thrustBoost = 0f
        dragLocalX = 0.34f
        dragLocalY = 1.24f
        dragAngle = 0.56f
        thrustPulse = 0f
        isHoldingBladeDrag = false
        slashFollowThroughTimer = 0f

        localP2Input.moveX = 0f
        localP2Input.wantsGuard = false
        localP2Input.wantsHalfSword = false
        localP2Input.triggerKick = false
        localP2Input.isDraggingBlade = false
        localP2Input.thrustBoost = 0f
        p2DragLocalX = 0.34f
        p2DragLocalY = 1.24f
        p2DragAngle = 0.56f
        p2ThrustPulse = 0f
        p2HoldingBladeDrag = false
        p2SlashFollowThroughTimer = 0f
    }

    private fun lerpAngle(a: Float, b: Float, t: Float): Float {
        var diff = b - a
        while (diff > PI) diff -= (PI * 2.0).toFloat()
        while (diff < -PI) diff += (PI * 2.0).toFloat()
        return a + diff * t
    }

    override fun onCleared() {
        audioEngine.release()
        super.onCleared()
    }
}
