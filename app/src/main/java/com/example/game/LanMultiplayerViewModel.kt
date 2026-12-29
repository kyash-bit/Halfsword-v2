package com.example.game

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong

class LanMultiplayerViewModel(
    application: Application,
) : AndroidViewModel(application) {

    private val manager = LanMultiplayerManager(application)

    val localUid: String = manager.localUid
    val role: StateFlow<LanConnectionRole> = manager.role
    val localIpAddress: StateFlow<String> = manager.localIpAddress
    val hostPort: StateFlow<Int> = manager.hostPort
    val discoveredHosts: StateFlow<List<DiscoveredLanHost>> = manager.discoveredHosts
    val isDiscovering: StateFlow<Boolean> = manager.isDiscovering
    val activeRoom: StateFlow<DuelRoom?> = manager.activeRoom
    val opponentInput: StateFlow<DuelInputDoc?> = manager.opponentInput
    val liveState: StateFlow<DuelLiveStateDoc?> = manager.liveState
    val statusMessage: StateFlow<String?> = manager.statusMessage
    val errorMessage: StateFlow<String?> = manager.errorMessage

    private val _knightName = MutableStateFlow("Errant Knight")
    val knightName: StateFlow<String> = _knightName.asStateFlow()

    // Coalesced 30Hz LAN frame sender
    private var inputSenderJob: Job? = null
    private val inputSeq = AtomicLong(0L)
    @Volatile private var pendingInput: FighterControlInput? = null
    @Volatile private var pendingStandUpTaps: Long = 0L
    @Volatile private var pendingYielded: Boolean = false
    private val urgentInputFlag = AtomicBoolean(false)

    private var stateSenderJob: Job? = null
    @Volatile private var pendingLiveState: DuelLiveStateDoc? = null
    private val urgentStateFlag = AtomicBoolean(false)

    init {
        manager.setOnRemoteRematchRequested {
            val winner = activeRoom.value?.winnerId
            manager.advanceRematch(winner)
        }
    }

    fun updateKnightName(raw: String, progress: ProgressState? = null) {
        val cleaned = raw.replace(Regex("[^A-Za-z0-9 _\\-]"), "").take(24)
        _knightName.value = cleaned
        if (progress != null) {
            manager.updateLocalHostLoadout(cleaned.ifBlank { "Errant Knight" }, progress)
        }
    }

    fun refreshNetwork() {
        manager.refreshLocalIp()
        manager.startDiscovery()
    }

    fun stopDiscovery() {
        manager.stopDiscovery()
    }

    fun clearMessages() {
        manager.clearMessages()
    }

    fun startHosting(progress: ProgressState) {
        manager.startHosting(_knightName.value.ifBlank { "Errant Knight" }, progress)
    }

    fun joinDiscovered(host: DiscoveredLanHost, progress: ProgressState) {
        manager.joinHost("${host.host}:${host.port}", _knightName.value.ifBlank { "Errant Knight" }, progress)
    }

    fun joinManualIp(address: String, progress: ProgressState) {
        manager.joinHost(address, _knightName.value.ifBlank { "Errant Knight" }, progress)
    }

    fun toggleReady() {
        manager.toggleReady()
    }

    fun launchDuel() {
        manager.launchDuel()
    }

    fun advanceRematch(winnerId: String?) {
        manager.advanceRematch(winnerId)
    }

    fun returnToLobby() {
        stopCombatSync()
        manager.returnToLobbyFromArena()
    }

    fun leaveRoomOrDisconnect() {
        stopCombatSync()
        manager.disconnectAndReset()
    }

    fun stopCombatSync() {
        inputSenderJob?.cancel()
        inputSenderJob = null
        stateSenderJob?.cancel()
        stateSenderJob = null
        pendingInput = null
        pendingLiveState = null
        pendingStandUpTaps = 0L
        pendingYielded = false
    }

    @Suppress("UNUSED_PARAMETER")
    fun enqueueInput(
        roomId: String,
        memberUids: List<String>,
        input: FighterControlInput,
        standUpTaps: Long,
        yielded: Boolean,
        urgent: Boolean = false,
    ) {
        pendingInput = input.copy()
        pendingStandUpTaps = standUpTaps
        pendingYielded = yielded
        if (urgent) urgentInputFlag.set(true)

        if (inputSenderJob?.isActive != true) {
            inputSenderJob = viewModelScope.launch {
                while (isActive) {
                    val snap = pendingInput
                    if (snap != null) {
                        urgentInputFlag.set(false)
                        manager.sendGuestInput(
                            input = snap,
                            standUpTaps = pendingStandUpTaps,
                            yielded = pendingYielded,
                            seq = inputSeq.incrementAndGet(),
                        )
                    }
                    repeat(3) {
                        if (urgentInputFlag.get()) return@repeat
                        delay(11L)
                    }
                }
            }
        }
    }

    @Suppress("UNUSED_PARAMETER")
    fun enqueueLiveState(roomId: String, state: DuelLiveStateDoc, urgent: Boolean = false) {
        pendingLiveState = state
        if (urgent) urgentStateFlag.set(true)

        if (stateSenderJob?.isActive != true) {
            stateSenderJob = viewModelScope.launch {
                while (isActive) {
                    val snap = pendingLiveState
                    if (snap != null) {
                        urgentStateFlag.set(false)
                        manager.sendLiveState(snap)
                    }
                    repeat(3) {
                        if (urgentStateFlag.get()) return@repeat
                        delay(11L)
                    }
                }
            }
        }
    }

    override fun onCleared() {
        stopCombatSync()
        manager.close()
        super.onCleared()
    }
}
