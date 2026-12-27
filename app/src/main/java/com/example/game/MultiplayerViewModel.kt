package com.example.game

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong

private fun Throwable.unwrapFirestoreCause(): Throwable? {
    val fsEx = generateSequence(this) { it.cause }
        .filterIsInstance<FirebaseFirestoreException>()
        .firstOrNull()
    if (fsEx != null) return fsEx
    val nonCancel = generateSequence(this) { it.cause }
        .firstOrNull { it !is CancellationException }
    return if (this is CancellationException && nonCancel == null) null else (nonCancel ?: this)
}

private fun <T> Flow<T>.asUiStateFlow(): Flow<UiState<T>> =
    map<T, UiState<T>> { UiState.Success(it) }
        .catch { err ->
            val real = err.unwrapFirestoreCause()
            if (real == null) throw err
            Log.e("MultiplayerVM", "Firestore stream failure", real)
            emit(UiState.Error(real.localizedMessage ?: "Connection error. Check network and retry."))
        }

@OptIn(ExperimentalCoroutinesApi::class)
class MultiplayerViewModel(
    private val repository: MultiplayerRepository,
    val currentUserId: String,
    initialDisplayName: String,
    private val getProgress: () -> ProgressState,
) : ViewModel() {

    private val _knightName = MutableStateFlow(sanitizeKnightName(initialDisplayName))
    val knightName: StateFlow<String> = _knightName.asStateFlow()

    private val _selectedTab = MutableStateFlow(MultiplayerTab.ROOMS)
    val selectedTab: StateFlow<MultiplayerTab> = _selectedTab.asStateFlow()

    private val _selectedRoomCode = MutableStateFlow<String?>(null)
    val selectedRoomCode: StateFlow<String?> = _selectedRoomCode.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _randomSearching = MutableStateFlow(false)
    val randomSearching: StateFlow<Boolean> = _randomSearching.asStateFlow()

    private val _bannerMessage = MutableStateFlow<String?>(null)
    val bannerMessage: StateFlow<String?> = _bannerMessage.asStateFlow()

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()

    val publicRoomsState: StateFlow<UiState<List<DuelRoom>>> =
        repository.observePublicWaitingRooms()
            .asUiStateFlow()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), UiState.Loading)

    val myRoomsState: StateFlow<UiState<List<DuelRoom>>> =
        repository.observeMyRooms(currentUserId)
            .asUiStateFlow()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), UiState.Loading)

    val onlineDuelistsState: StateFlow<UiState<List<DuelistProfile>>> =
        repository.observeOnlineDuelists()
            .asUiStateFlow()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), UiState.Loading)

    val incomingInvitesState: StateFlow<UiState<List<RoomInviteDoc>>> =
        repository.observeIncomingInvites(currentUserId)
            .asUiStateFlow()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), UiState.Loading)

    val activeRoomState: StateFlow<UiState<DuelRoom?>> =
        _selectedRoomCode
            .flatMapLatest { code ->
                if (code.isNullOrBlank()) flowOf(UiState.Success(null))
                else repository.observeRoom(code).asUiStateFlow()
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), UiState.Success(null))

    val opponentInputState: StateFlow<DuelInputDoc?> =
        activeRoomState
            .flatMapLatest { state ->
                val room = (state as? UiState.Success)?.data
                val opponentId = room?.memberUids?.firstOrNull { it != currentUserId }
                if (room != null && room.status == "dueling" && room.hostId == currentUserId && !opponentId.isNullOrBlank()) {
                    repository.observeOpponentInput(room.roomCode, opponentId)
                        .catch { err ->
                            val real = err.unwrapFirestoreCause()
                            if (real == null) throw err
                            Log.w("MultiplayerVM", "Opponent input stream interrupted", real)
                        }
                } else {
                    flowOf(null)
                }
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), null)

    val liveState: StateFlow<DuelLiveStateDoc?> =
        activeRoomState
            .flatMapLatest { state ->
                val room = (state as? UiState.Success)?.data
                if (room != null && room.status == "dueling" && room.hostId != currentUserId && currentUserId in room.memberUids) {
                    repository.observeLiveState(room.roomCode)
                        .catch { err ->
                            val real = err.unwrapFirestoreCause()
                            if (real == null) throw err
                            Log.w("MultiplayerVM", "Live state stream interrupted", real)
                        }
                } else {
                    flowOf(null)
                }
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), null)

    // Coalesced real-time network writers so combat frames stay 60fps
    private var inputSenderJob: Job? = null
    private val inputSeq = AtomicLong(0L)
    private var pendingInputRoomId: String = ""
    private var pendingInputMembers: List<String> = emptyList()
    @Volatile private var pendingInput: FighterControlInput? = null
    @Volatile private var pendingStandUpTaps: Long = 0L
    @Volatile private var pendingYielded: Boolean = false
    private val urgentInputFlag = AtomicBoolean(false)

    private var stateSenderJob: Job? = null
    @Volatile private var pendingStateRoomId: String = ""
    @Volatile private var pendingLiveState: DuelLiveStateDoc? = null
    private val urgentStateFlag = AtomicBoolean(false)

    init {
        syncDuelistPresence()
    }

    fun syncDuelistPresence(winsDelta: Long = 0L, lossesDelta: Long = 0L) {
        viewModelScope.launch {
            repository.upsertOnlineDuelist(
                knightName = _knightName.value,
                progress = getProgress(),
                winsDelta = winsDelta,
                lossesDelta = lossesDelta,
            )
        }
    }

    fun selectTab(tab: MultiplayerTab) {
        _selectedTab.value = tab
    }

    fun clearMessages() {
        _bannerMessage.value = null
        _errorMessage.value = null
    }

    fun selectRoom(roomCode: String?) {
        _selectedRoomCode.value = roomCode
    }

    fun createRoom(title: String, openPublic: Boolean) {
        if (_isBusy.value) return
        viewModelScope.launch {
            _isBusy.value = true
            _errorMessage.value = null
            repository.upsertOnlineDuelist(_knightName.value, getProgress())
            val res = repository.createRoom(
                title = title,
                openPublic = openPublic,
                knightName = _knightName.value,
                progress = getProgress(),
            )
            res.onSuccess { room ->
                _selectedRoomCode.value = room.roomCode
                _selectedTab.value = MultiplayerTab.ROOMS
                _bannerMessage.value = "Room ${room.roomCode} opened."
            }.onFailure { err ->
                _errorMessage.value = err.localizedMessage ?: "Failed to create room."
            }
            _isBusy.value = false
        }
    }

    fun joinRoomByCode(code: String, launchImmediatelyIfFull: Boolean = false) {
        if (_isBusy.value) return
        viewModelScope.launch {
            _isBusy.value = true
            _errorMessage.value = null
            repository.upsertOnlineDuelist(_knightName.value, getProgress())
            val res = repository.joinRoomByCode(
                rawCode = code,
                knightName = _knightName.value,
                progress = getProgress(),
            )
            res.onSuccess { room ->
                _selectedRoomCode.value = room.roomCode
                _selectedTab.value = MultiplayerTab.ROOMS
                if (launchImmediatelyIfFull && room.memberUids.size == 2 && room.status == "waiting") {
                    repository.launchDuel(room).onFailure { launchErr ->
                        _errorMessage.value = launchErr.localizedMessage ?: "Joined room, tap Duel to begin."
                    }
                } else {
                    _bannerMessage.value = "Entered room ${room.roomCode}."
                }
            }.onFailure { err ->
                _errorMessage.value = err.localizedMessage ?: "Could not join room."
            }
            _isBusy.value = false
        }
    }

    fun duelFromRoomCard(room: DuelRoom) {
        if (_isBusy.value) return
        viewModelScope.launch {
            _isBusy.value = true
            _errorMessage.value = null
            if (currentUserId in room.memberUids) {
                _selectedRoomCode.value = room.roomCode
                if (room.status == "waiting" && room.memberUids.size == 2) {
                    repository.launchDuel(room).onFailure { err ->
                        _errorMessage.value = err.localizedMessage ?: "Could not start duel."
                    }
                } else if (room.status == "waiting") {
                    _bannerMessage.value = "Share code ${room.roomCode} or invite a knight to duel."
                }
            } else {
                repository.upsertOnlineDuelist(_knightName.value, getProgress())
                val joined = repository.joinRoomByCode(room.roomCode, _knightName.value, getProgress())
                joined.onSuccess { updatedRoom ->
                    _selectedRoomCode.value = updatedRoom.roomCode
                    if (updatedRoom.memberUids.size == 2) {
                        repository.launchDuel(updatedRoom).onFailure { err ->
                            _errorMessage.value = err.localizedMessage ?: "Could not launch duel."
                        }
                    }
                }.onFailure { err ->
                    _errorMessage.value = err.localizedMessage ?: "Room is no longer open."
                }
            }
            _isBusy.value = false
        }
    }

    fun findRandomDuel() {
        if (_isBusy.value) return
        viewModelScope.launch {
            _isBusy.value = true
            _randomSearching.value = true
            _errorMessage.value = null
            repository.upsertOnlineDuelist(_knightName.value, getProgress())
            val res = repository.findAndJoinOrCreateRandomRoom(
                knightName = _knightName.value,
                progress = getProgress(),
            )
            res.onSuccess { match ->
                _selectedRoomCode.value = match.room.roomCode
                if (match.joinedExisting && match.room.memberUids.size == 2) {
                    repository.launchDuel(match.room).onSuccess {
                        _randomSearching.value = false
                    }.onFailure { err ->
                        _errorMessage.value = err.localizedMessage ?: "Found opponent, tap Duel to begin."
                    }
                } else {
                    _bannerMessage.value = "Random Pit ${match.room.roomCode} opened — awaiting challenger."
                }
            }.onFailure { err ->
                _randomSearching.value = false
                _errorMessage.value = err.localizedMessage ?: "Random matchmaking failed."
            }
            _isBusy.value = false
        }
    }

    fun openInviteForRoom(room: DuelRoom) {
        _selectedRoomCode.value = room.roomCode
        _selectedTab.value = MultiplayerTab.INVITE
    }

    fun toggleReady(room: DuelRoom) {
        if (_isBusy.value || room.status != "waiting") return
        val currentlyReady = if (room.hostId == currentUserId) room.hostReady else room.guestReady
        viewModelScope.launch {
            repository.toggleReady(room, !currentlyReady).onFailure { err ->
                _errorMessage.value = err.localizedMessage ?: "Failed to update ready state."
            }
        }
    }

    fun leaveCurrentRoom(room: DuelRoom) {
        if (_isBusy.value) return
        viewModelScope.launch {
            _isBusy.value = true
            _randomSearching.value = false
            stopCombatSync()
            repository.leaveWaitingRoom(room).onSuccess {
                _selectedRoomCode.value = null
                _bannerMessage.value = "Left room ${room.roomCode}."
            }.onFailure { err ->
                _errorMessage.value = err.localizedMessage ?: "Could not leave room."
            }
            _isBusy.value = false
        }
    }

    fun sendInvite(room: DuelRoom, target: DuelistProfile) {
        if (_isBusy.value) return
        viewModelScope.launch {
            _isBusy.value = true
            _errorMessage.value = null
            repository.sendInvite(room, target, _knightName.value).onSuccess {
                _bannerMessage.value = "Challenge sent to ${target.knightName}."
            }.onFailure { err ->
                _errorMessage.value = err.localizedMessage ?: "Could not send invite."
            }
            _isBusy.value = false
        }
    }

    fun respondToInvite(invite: RoomInviteDoc, accept: Boolean) {
        if (_isBusy.value) return
        viewModelScope.launch {
            _isBusy.value = true
            _errorMessage.value = null
            if (accept) {
                repository.upsertOnlineDuelist(_knightName.value, getProgress())
            }
            repository.respondToInvite(
                invite = invite,
                accept = accept,
                knightName = _knightName.value,
                progress = getProgress(),
            ).onSuccess { joinedRoom ->
                if (accept && joinedRoom != null) {
                    _selectedRoomCode.value = joinedRoom.roomCode
                    _selectedTab.value = MultiplayerTab.ROOMS
                    _bannerMessage.value = "Joined ${invite.fromName}'s room ${joinedRoom.roomCode}."
                } else if (!accept) {
                    _bannerMessage.value = "Invite declined."
                }
            }.onFailure { err ->
                _errorMessage.value = err.localizedMessage ?: "Failed to respond to invite."
            }
            _isBusy.value = false
        }
    }

    fun advanceRematch(room: DuelRoom, nextRound: Long, winnerId: String?) {
        viewModelScope.launch {
            repository.advanceRound(room, nextRound, winnerId)
        }
    }

    fun finishRoomAndExit(roomCode: String, winnerId: String?, localWon: Boolean?) {
        stopCombatSync()
        _randomSearching.value = false
        viewModelScope.launch {
            if (localWon != null) {
                repository.upsertOnlineDuelist(
                    knightName = _knightName.value,
                    progress = getProgress(),
                    winsDelta = if (localWon) 1L else 0L,
                    lossesDelta = if (!localWon) 1L else 0L,
                )
            }
            repository.finishRoom(roomCode, winnerId)
            _selectedRoomCode.value = null
        }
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

    fun enqueueInput(
        roomId: String,
        memberUids: List<String>,
        input: FighterControlInput,
        standUpTaps: Long,
        yielded: Boolean,
        urgent: Boolean = false,
    ) {
        pendingInputRoomId = roomId
        pendingInputMembers = memberUids
        pendingInput = input.copy()
        pendingStandUpTaps = standUpTaps
        pendingYielded = yielded
        if (urgent) urgentInputFlag.set(true)

        if (inputSenderJob?.isActive != true) {
            inputSenderJob = viewModelScope.launch {
                while (isActive) {
                    val snap = pendingInput
                    val rId = pendingInputRoomId
                    val members = pendingInputMembers
                    if (snap != null && rId.isNotBlank() && members.isNotEmpty()) {
                        urgentInputFlag.set(false)
                        repository.publishInput(
                            roomId = rId,
                            memberUids = members,
                            input = snap,
                            standUpTaps = pendingStandUpTaps,
                            yielded = pendingYielded,
                            seq = inputSeq.incrementAndGet(),
                        )
                    }
                    // Wait ~80ms between ticks unless an urgent event (kick / yield / tap) interrupts early
                    repeat(4) {
                        if (urgentInputFlag.get()) return@repeat
                        delay(20L)
                    }
                }
            }
        }
    }

    fun enqueueLiveState(roomId: String, state: DuelLiveStateDoc, urgent: Boolean = false) {
        pendingStateRoomId = roomId
        pendingLiveState = state
        if (urgent) urgentStateFlag.set(true)

        if (stateSenderJob?.isActive != true) {
            stateSenderJob = viewModelScope.launch {
                while (isActive) {
                    val snap = pendingLiveState
                    val rId = pendingStateRoomId
                    if (snap != null && rId.isNotBlank()) {
                        urgentStateFlag.set(false)
                        repository.publishLiveState(rId, snap)
                    }
                    repeat(4) {
                        if (urgentStateFlag.get()) return@repeat
                        delay(20L)
                    }
                }
            }
        }
    }

    override fun onCleared() {
        stopCombatSync()
        super.onCleared()
    }
}
