package com.example.game

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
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
    val pingMs: StateFlow<Int?> = manager.pingMs
    val usingUdp: StateFlow<Boolean> = manager.usingUdp

    private val _knightName = MutableStateFlow("Errant Knight")
    val knightName: StateFlow<String> = _knightName.asStateFlow()

    private val inputSeq = AtomicLong(0L)

    init {
        manager.setOnRemoteRematchRequested {
            val winner = activeRoom.value?.winnerId
            manager.advanceRematch(winner)
        }
    }

    fun setRealtimeListeners(
        onInput: ((DuelInputDoc) -> Unit)?,
        onState: ((DuelLiveStateDoc) -> Unit)?,
    ) {
        manager.setRealtimeListeners(onInput = onInput, onState = onState)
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
        inputSeq.set(0L)
        manager.launchDuel()
    }

    fun advanceRematch(winnerId: String?) {
        inputSeq.set(0L)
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
        inputSeq.set(0L)
    }

    /**
     * Immediate frame-rate LAN send (zero artificial sleep throttle).
     * Packet coalescing happens lock-free inside LanMultiplayerManager's UDP/TCP writers.
     */
    @Suppress("UNUSED_PARAMETER")
    fun enqueueInput(
        roomId: String,
        memberUids: List<String>,
        input: FighterControlInput,
        standUpTaps: Long,
        yielded: Boolean,
        urgent: Boolean = false,
    ) {
        manager.sendGuestInput(
            input = input,
            standUpTaps = standUpTaps,
            yielded = yielded,
            seq = inputSeq.incrementAndGet(),
        )
    }

    @Suppress("UNUSED_PARAMETER")
    fun enqueueLiveState(roomId: String, state: DuelLiveStateDoc, urgent: Boolean = false) {
        manager.sendLiveState(state)
    }

    override fun onCleared() {
        stopCombatSync()
        manager.setRealtimeListeners(null, null)
        manager.close()
        super.onCleared()
    }
}
