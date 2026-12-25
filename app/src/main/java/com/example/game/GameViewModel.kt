package com.example.game

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.max
import kotlin.math.sqrt

class GameViewModel(application: Application) : AndroidViewModel(application) {
    private val progressStore = ProgressStore(application.applicationContext)
    val audioEngine = AudioEngine()
    val physics = PhysicsEngine()

    private val _screen = MutableStateFlow(ScreenRoute.TITLE)
    val screen: StateFlow<ScreenRoute> = _screen.asStateFlow()

    private val _progress = MutableStateFlow(ProgressState())
    val progress: StateFlow<ProgressState> = _progress.asStateFlow()

    private val _hudState = MutableStateFlow(CombatHudState())
    val hudState: StateFlow<CombatHudState> = _hudState.asStateFlow()

    private val _frameCounter = MutableStateFlow(0L)
    val frameCounter: StateFlow<Long> = _frameCounter.asStateFlow()

    private val _hapticEvent = MutableStateFlow(0f)
    val hapticEvent: StateFlow<Float> = _hapticEvent.asStateFlow()

    // Player live control state mutated from multi-touch pointers in ArenaScreen
    private val playerInput = FighterControlInput()
    private var isPaused = false
    private var isTournamentMode = true
    private var currentTierIndex = 0
    private var currentLevel = 1
    private var winStreak = 0
    private var outcomeRecordedForBout = false

    // Touch-drag reference for smooth direct blade control
    private var dragLocalX = 0.34f
    private var dragLocalY = 1.24f
    private var dragAngle = 0.56f
    private var thrustPulse = 0f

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
            }
        }
    }

    fun navigateTo(route: ScreenRoute) {
        _screen.value = route
        isPaused = false
    }

    fun startTournamentBout(level: Int? = null) {
        isTournamentMode = true
        val chosenLevel = (level ?: _progress.value.highestLevelReached).coerceAtLeast(1)
        currentLevel = chosenLevel
        val enemyProfile = EnemyGenerator.forLevel(chosenLevel)
        currentTierIndex = enemyProfile.baseTier.tierNumber - 1
        val playerTier = _progress.value.selectedPlayerTier
        val playerWeapon = _progress.value.selectedWeapon

        resetInputs()
        physics.startBout(
            playerTier = playerTier,
            playerWeapon = playerWeapon,
            enemyTier = enemyProfile.baseTier,
            enemyWeapon = enemyProfile.weapon,
            enemyProfile = enemyProfile,
        )
        outcomeRecordedForBout = false
        isPaused = false
        _hudState.value = physics.snapshotHud(false, true, currentTierIndex, winStreak)
        _screen.value = ScreenRoute.ARENA
    }

    fun startFreeBout(enemyTier: ArmorTier) {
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
        )
        outcomeRecordedForBout = false
        isPaused = false
        _hudState.value = physics.snapshotHud(false, false, currentTierIndex, winStreak)
        _screen.value = ScreenRoute.ARENA
    }

    fun rematch() {
        val eTier = physics.enemy.tier
        val eWeapon = physics.enemy.weapon
        val eProfile = physics.enemy.enemyProfile
        val pTier = _progress.value.selectedPlayerTier
        val pWeapon = _progress.value.selectedWeapon
        resetInputs()
        physics.startBout(pTier, pWeapon, eTier, eWeapon, eProfile)
        outcomeRecordedForBout = false
        isPaused = false
        _hudState.value = physics.snapshotHud(false, isTournamentMode, currentTierIndex, winStreak)
    }

    fun nextChallenger() {
        val nextLevel = currentLevel + 1
        val unlockedTierIdx = (nextLevel - 1).coerceIn(0, ArmorTier.entries.lastIndex)
        val currentPlayerIdx = _progress.value.selectedPlayerTier.tierNumber - 1
        if (unlockedTierIdx > currentPlayerIdx && nextLevel <= ArmorTier.entries.size) {
            val upgradedPlayerTier = ArmorTier.entries[unlockedTierIdx]
            _progress.update { it.copy(selectedPlayerTier = upgradedPlayerTier) }
            viewModelScope.launch { progressStore.setSelectedPlayerTier(upgradedPlayerTier) }
        }
        startTournamentBout(nextLevel)
    }

    fun selectWeapon(weapon: WeaponType) {
        _progress.update { it.copy(selectedWeapon = weapon) }
        viewModelScope.launch { progressStore.setSelectedWeapon(weapon) }
    }

    fun selectPlayerTier(tier: ArmorTier) {
        _progress.update { it.copy(selectedPlayerTier = tier) }
        viewModelScope.launch { progressStore.setSelectedPlayerTier(tier) }
    }

    fun toggleMute() {
        val newMuted = !_progress.value.muted
        audioEngine.muted = newMuted
        _progress.update { it.copy(muted = newMuted) }
        viewModelScope.launch { progressStore.setMuted(newMuted) }
    }

    fun togglePause() {
        if (physics.outcome != BoutOutcome.NONE) return
        isPaused = !isPaused
        _hudState.update { it.copy(isPaused = isPaused) }
    }

    fun yieldBout() {
        if (physics.outcome != BoutOutcome.NONE) return
        physics.outcome = BoutOutcome.YIELD
        physics.statusBanner = "YIELDED"
        winStreak = 0
        outcomeRecordedForBout = true
        _hudState.value = physics.snapshotHud(false, isTournamentMode, currentTierIndex, winStreak)
    }

    // ---- Player live input hooks ----

    fun setMoveInput(moveX: Float) {
        playerInput.moveX = moveX.coerceIn(-1f, 1f)
    }

    fun toggleHalfSword() {
        if (!physics.player.weapon.canHalfSword) return
        playerInput.wantsHalfSword = !playerInput.wantsHalfSword
    }

    fun setGuardHold(active: Boolean) {
        playerInput.wantsGuard = active
    }

    fun triggerKick() {
        playerInput.triggerKick = true
    }

    fun onStandUpTap() {
        if (isPaused || physics.outcome != BoutOutcome.NONE) return
        if (physics.player.isFallen && physics.player.hp > 0.015f) {
            physics.onPlayerStandUpTap()
            _hapticEvent.value = 0.24f
        }
    }

    private var isHoldingBladeDrag = false
    private var slashFollowThroughTimer = 0f

    fun onBladeDragDelta(dxPx: Float, dyPx: Float, densityScale: Float) {
        // Scale gently by sqrt(density) so swings cover the same comfortable thumb distance on all phones
        val dpiNorm = sqrt(max(1.0f, densityScale))
        val posScale = (0.0062f / dpiNorm).coerceIn(0.0022f, 0.0068f)
        val facing = physics.player.facing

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
        dragLocalY = if (physics.player.gripMode == GripMode.HALF_SWORD) 1.48f else 1.28f
        thrustPulse = 1.0f
        dragAngle = if (physics.player.gripMode == GripMode.HALF_SWORD) 0.14f else 0.04f
        playerInput.handTargetX = dragLocalX
        playerInput.handTargetY = dragLocalY
        playerInput.bladeLocalAngle = dragAngle
        slashFollowThroughTimer = 0.22f
    }

    fun onBladeQuickSlash() {
        // Alternate crisp overhead chop <-> rising diagonal cut for snappy one-tap fencing
        val startHigh = dragAngle < 0.85f
        if (startHigh) {
            dragLocalX = 0.62f
            dragLocalY = 0.92f
            dragAngle = -0.78f
            // Whip from overhead downward through opponent's torso/head
            physics.player.bladeAngle = if (physics.player.facing > 0) 2.15f else (PI.toFloat() - 2.15f)
            physics.player.bladeAngVel = -physics.player.facing * 12f
        } else {
            dragLocalX = 0.60f
            dragLocalY = 1.56f
            dragAngle = 1.15f
            physics.player.bladeAngle = if (physics.player.facing > 0) -0.95f else (PI.toFloat() + 0.95f)
            physics.player.bladeAngVel = physics.player.facing * 11f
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

    fun tickFrame(deltaSeconds: Float) {
        if (_screen.value != ScreenRoute.ARENA || isPaused) return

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

        physics.stepFrame(deltaSeconds, playerInput)
        playerInput.triggerKick = false

        // Dispatch audio events
        val sounds = physics.drainSoundQueue()
        for (s in sounds) {
            audioEngine.play(s)
        }

        // Dispatch haptic pulse
        val haptic = physics.drainHaptic()
        if (haptic > 0.05f) {
            _hapticEvent.value = haptic
        }

        // Record outcome once
        if (physics.outcome != BoutOutcome.NONE && !outcomeRecordedForBout) {
            outcomeRecordedForBout = true
            when (physics.outcome) {
                BoutOutcome.VICTORY -> {
                    winStreak++
                    viewModelScope.launch {
                        progressStore.recordVictory(
                            levelCleared = currentLevel,
                            streak = winStreak,
                            gapCritsEarned = physics.gapCrits,
                        )
                    }
                }
                BoutOutcome.DEFEAT, BoutOutcome.YIELD -> {
                    winStreak = 0
                }
                BoutOutcome.NONE -> Unit
            }
        }

        _hudState.value = physics.snapshotHud(isPaused, isTournamentMode, currentTierIndex, winStreak)
        _frameCounter.value = _frameCounter.value + 1L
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
