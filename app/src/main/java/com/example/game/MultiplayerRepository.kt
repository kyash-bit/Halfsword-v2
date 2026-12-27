package com.example.game

import android.content.Context
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlin.random.Random

class MultiplayerRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id),
        ),
    )

    private fun requireUserId(): String {
        val uid = auth.currentUser?.uid
        check(!uid.isNullOrBlank()) { "User must be signed in with Google before accessing Firestore." }
        return uid
    }

    // ---- Realtime Observation Streams ----

    fun observePublicWaitingRooms(): Flow<List<DuelRoom>> = flow {
        requireUserId()
        val path = "rooms"
        emitAll(
            db.collection(path)
                .whereEqualTo("publicWaiting", true)
                .limit(30)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(DuelRoom::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.updatedAt?.seconds ?: 0L }
                }
                .catch { error ->
                    logStreamErrorIfActive(error, OperationType.LIST, path)
                    throw error
                },
        )
    }

    fun observeMyRooms(userId: String): Flow<List<DuelRoom>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Refusing cross-user room query." }
        val path = "rooms"
        emitAll(
            db.collection(path)
                .whereArrayContains("memberUids", uid)
                .limit(20)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(DuelRoom::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .filter { it.status != "finished" }
                        .sortedByDescending { it.updatedAt?.seconds ?: 0L }
                }
                .catch { error ->
                    logStreamErrorIfActive(error, OperationType.LIST, path, uid)
                    throw error
                },
        )
    }

    fun observeRoom(roomId: String): Flow<DuelRoom?> = flow {
        val uid = requireUserId()
        require(roomId.isNotBlank()) { "roomId must not be blank" }
        val path = "rooms/$roomId"
        emitAll(
            db.collection("rooms").document(roomId)
                .snapshots()
                .map { snapshot ->
                    if (!snapshot.exists()) null
                    else snapshot.toObject(DuelRoom::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    logStreamErrorIfActive(error, OperationType.GET, path, uid)
                    throw error
                },
        )
    }

    fun observeOnlineDuelists(): Flow<List<DuelistProfile>> = flow {
        val uid = requireUserId()
        val path = "duelists"
        emitAll(
            db.collection(path)
                .whereEqualTo("online", true)
                .limit(30)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(DuelistProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .filter { it.userId != uid }
                        .sortedByDescending { it.wins }
                }
                .catch { error ->
                    logStreamErrorIfActive(error, OperationType.LIST, path, uid)
                    throw error
                },
        )
    }

    fun observeIncomingInvites(userId: String): Flow<List<RoomInviteDoc>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Refusing cross-user invite query." }
        val path = "invites"
        emitAll(
            db.collection(path)
                .whereEqualTo("toUid", uid)
                .limit(20)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(RoomInviteDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .filter { it.status == "pending" }
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error ->
                    logStreamErrorIfActive(error, OperationType.LIST, path, uid)
                    throw error
                },
        )
    }

    fun observeOpponentInput(roomId: String, opponentId: String): Flow<DuelInputDoc?> = flow {
        val uid = requireUserId()
        require(roomId.isNotBlank() && opponentId.isNotBlank())
        val path = "rooms/$roomId/inputs/$opponentId"
        emitAll(
            db.collection("rooms").document(roomId)
                .collection("inputs").document(opponentId)
                .snapshots()
                .map { snapshot ->
                    if (!snapshot.exists()) null
                    else snapshot.toObject(DuelInputDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    logStreamErrorIfActive(error, OperationType.GET, path, uid)
                    throw error
                },
        )
    }

    fun observeLiveState(roomId: String): Flow<DuelLiveStateDoc?> = flow {
        val uid = requireUserId()
        require(roomId.isNotBlank())
        val path = "rooms/$roomId/state/live"
        emitAll(
            db.collection("rooms").document(roomId)
                .collection("state").document("live")
                .snapshots()
                .map { snapshot ->
                    if (!snapshot.exists()) null
                    else snapshot.toObject(DuelLiveStateDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    logStreamErrorIfActive(error, OperationType.GET, path, uid)
                    throw error
                },
        )
    }

    private fun logStreamErrorIfActive(
        error: Throwable,
        op: OperationType,
        path: String,
        expectedUid: String? = null,
    ) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<com.google.firebase.firestore.FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) return
        val activeUid = auth.currentUser?.uid
        val canLog = if (expectedUid != null) activeUid == expectedUid else !activeUid.isNullOrBlank()
        val toLog = firestoreError ?: (error as? Exception)
        if (canLog && toLog != null) {
            handleFirestoreError(toLog, op, path)
        }
    }

    // ---- Duelist Profile Mutations ----

    suspend fun upsertOnlineDuelist(
        knightName: String,
        progress: ProgressState,
        winsDelta: Long = 0L,
        lossesDelta: Long = 0L,
    ): Result<Unit> {
        var path = "duelists/unauthenticated"
        return try {
            val uid = requireUserId()
            val cleanName = sanitizeKnightName(knightName)
            val docRef = db.collection("duelists").document(uid)
            path = docRef.path
            val existing = docRef.get().await()
            val armor = progress.armorLoadout
            if (!existing.exists()) {
                val payload = mapOf(
                    "userId" to uid,
                    "knightName" to cleanName,
                    "weaponName" to progress.selectedWeapon.name,
                    "tierName" to progress.selectedPlayerTier.name,
                    "helmetName" to armor.helmet.name,
                    "chestplateName" to armor.chestplate.name,
                    "leggingsName" to armor.leggings.name,
                    "footingsName" to armor.footings.name,
                    "wins" to winsDelta.coerceAtLeast(0L),
                    "losses" to lossesDelta.coerceAtLeast(0L),
                    "online" to true,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                docRef.set(payload).await()
            } else {
                val curWins = existing.getLong("wins") ?: 0L
                val curLosses = existing.getLong("losses") ?: 0L
                docRef.update(
                    mapOf(
                        "knightName" to cleanName,
                        "weaponName" to progress.selectedWeapon.name,
                        "tierName" to progress.selectedPlayerTier.name,
                        "helmetName" to armor.helmet.name,
                        "chestplateName" to armor.chestplate.name,
                        "leggingsName" to armor.leggings.name,
                        "footingsName" to armor.footings.name,
                        "wins" to (curWins + winsDelta).coerceAtLeast(0L),
                        "losses" to (curLosses + lossesDelta).coerceAtLeast(0L),
                        "online" to true,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun setDuelistOffline(): Result<Unit> {
        var path = "duelists/unauthenticated"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("duelists").document(uid)
            path = docRef.path
            val snap = docRef.get().await()
            if (snap.exists()) {
                docRef.update(
                    mapOf(
                        "online" to false,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // ---- Rooms & Random Matchmaking ----

    suspend fun createRoom(
        title: String,
        openPublic: Boolean,
        knightName: String,
        progress: ProgressState,
    ): Result<DuelRoom> {
        var path = "rooms"
        return try {
            val uid = requireUserId()
            val cleanName = sanitizeKnightName(knightName)
            val cleanTitle = title.trim().ifBlank { "$cleanName's Lists" }.take(40).padEnd(3, ' ')
            val armorList = listOf(
                progress.selectedHelmet.name,
                progress.selectedChestplate.name,
                progress.selectedLeggings.name,
                progress.selectedFootings.name,
            )
            var createdCode = ""
            repeat(6) {
                if (createdCode.isEmpty()) {
                    val candidate = generateRoomCode()
                    val candidateRef = db.collection("rooms").document(candidate)
                    path = candidateRef.path
                    val snap = candidateRef.get().await()
                    if (!snap.exists()) {
                        val payload = mapOf(
                            "roomCode" to candidate,
                            "title" to cleanTitle,
                            "hostId" to uid,
                            "hostName" to cleanName,
                            "hostWeapon" to progress.selectedWeapon.name,
                            "hostTier" to progress.selectedPlayerTier.name,
                            "hostArmor" to armorList,
                            "memberUids" to listOf(uid),
                            "openPublic" to openPublic,
                            "publicWaiting" to openPublic,
                            "hostReady" to false,
                            "guestReady" to false,
                            "status" to "waiting",
                            "roundNumber" to 1L,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp(),
                        )
                        candidateRef.set(payload).await()
                        createdCode = candidate
                    }
                }
            }
            check(createdCode.isNotEmpty()) { "Could not allocate a unique room code. Please try again." }
            val createdRoom = db.collection("rooms").document(createdCode).get().await()
                .toObject(DuelRoom::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                ?: DuelRoom(
                    id = createdCode,
                    roomCode = createdCode,
                    title = cleanTitle,
                    hostId = uid,
                    hostName = cleanName,
                    hostWeapon = progress.selectedWeapon.name,
                    hostTier = progress.selectedPlayerTier.name,
                    hostArmor = armorList,
                    memberUids = listOf(uid),
                    openPublic = openPublic,
                    publicWaiting = openPublic,
                )
            Result.success(createdRoom)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun joinRoomByCode(
        rawCode: String,
        knightName: String,
        progress: ProgressState,
    ): Result<DuelRoom> {
        val code = rawCode.trim().uppercase().replace(Regex("[^A-Z0-9_\\-]"), "")
        if (code.length < 4 || code.length > 16) {
            return Result.failure(IllegalArgumentException("Enter a valid 4–16 character room code."))
        }
        val path = "rooms/$code"
        return try {
            val uid = requireUserId()
            val cleanName = sanitizeKnightName(knightName)
            val armorList = listOf(
                progress.selectedHelmet.name,
                progress.selectedChestplate.name,
                progress.selectedLeggings.name,
                progress.selectedFootings.name,
            )
            val docRef = db.collection("rooms").document(code)
            val joined = db.runTransaction { tx ->
                val snap = tx.get(docRef)
                if (!snap.exists()) throw IllegalStateException("Room $code was not found.")
                val room = snap.toObject(DuelRoom::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    ?: throw IllegalStateException("Room $code data is invalid.")
                if (room.hostId == uid || room.guestId == uid) {
                    return@runTransaction room
                }
                if (room.status != "waiting" || room.guestId != null) {
                    throw IllegalStateException("Room $code is already full or dueling.")
                }
                tx.update(
                    docRef,
                    mapOf(
                        "guestId" to uid,
                        "guestName" to cleanName,
                        "guestWeapon" to progress.selectedWeapon.name,
                        "guestTier" to progress.selectedPlayerTier.name,
                        "guestArmor" to armorList,
                        "memberUids" to listOf(room.hostId, uid),
                        "publicWaiting" to false,
                        "guestReady" to false,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                )
                room.copy(
                    id = code,
                    guestId = uid,
                    guestName = cleanName,
                    guestWeapon = progress.selectedWeapon.name,
                    guestTier = progress.selectedPlayerTier.name,
                    guestArmor = armorList,
                    memberUids = listOf(room.hostId, uid),
                    publicWaiting = false,
                    guestReady = false,
                )
            }.await()
            Result.success(joined)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun findAndJoinOrCreateRandomRoom(
        knightName: String,
        progress: ProgressState,
    ): Result<RandomMatchResult> {
        val path = "rooms"
        return try {
            val uid = requireUserId()
            val snapshot = db.collection(path)
                .whereEqualTo("publicWaiting", true)
                .limit(20)
                .get()
                .await()
            val candidates = snapshot.toObjects(DuelRoom::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                .filter { it.hostId != uid && it.guestId == null && it.status == "waiting" }
                .shuffled()

            for (candidate in candidates) {
                val joined = joinRoomByCode(candidate.roomCode, knightName, progress)
                if (joined.isSuccess) {
                    return Result.success(RandomMatchResult(joined.getOrThrow(), joinedExisting = true))
                }
            }

            // No open opponent room right now — open a public waiting room for the next random challenger
            val created = createRoom(
                title = "${sanitizeKnightName(knightName)}'s Random Pit",
                openPublic = true,
                knightName = knightName,
                progress = progress,
            ).getOrThrow()
            Result.success(RandomMatchResult(created, joinedExisting = false))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, path)
            Result.failure(e)
        }
    }

    suspend fun leaveWaitingRoom(room: DuelRoom): Result<Unit> {
        val path = "rooms/${room.roomCode}"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("rooms").document(room.roomCode)
            if (room.hostId == uid) {
                if (room.status == "waiting" && room.guestId == null) {
                    docRef.delete().await()
                } else {
                    docRef.update(
                        mapOf(
                            "status" to "finished",
                            "publicWaiting" to false,
                            "updatedAt" to FieldValue.serverTimestamp(),
                        ),
                    ).await()
                }
            } else if (room.guestId == uid && room.status == "waiting") {
                docRef.update(
                    mapOf(
                        "guestId" to FieldValue.delete(),
                        "guestName" to FieldValue.delete(),
                        "guestWeapon" to FieldValue.delete(),
                        "guestTier" to FieldValue.delete(),
                        "guestArmor" to FieldValue.delete(),
                        "memberUids" to listOf(room.hostId),
                        "publicWaiting" to room.openPublic,
                        "guestReady" to false,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                ).await()
            } else if (uid in room.memberUids) {
                docRef.update(
                    mapOf(
                        "status" to "finished",
                        "publicWaiting" to false,
                        "winnerId" to room.memberUids.firstOrNull { it != uid },
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ).filterValues { it != null },
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleReady(room: DuelRoom, ready: Boolean): Result<Unit> {
        val path = "rooms/${room.roomCode}"
        return try {
            val uid = requireUserId()
            require(room.status == "waiting") { "Can only toggle readiness while waiting." }
            val key = if (room.hostId == uid) "hostReady" else "guestReady"
            db.collection("rooms").document(room.roomCode).update(
                mapOf(
                    key to ready,
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun launchDuel(room: DuelRoom): Result<Unit> {
        val path = "rooms/${room.roomCode}"
        return try {
            val uid = requireUserId()
            require(uid in room.memberUids) { "Only room members can launch the duel." }
            require(room.memberUids.size == 2) { "Wait for a challenger to join before starting the duel." }
            db.collection("rooms").document(room.roomCode).update(
                mapOf(
                    "status" to "dueling",
                    "publicWaiting" to false,
                    "hostReady" to true,
                    "guestReady" to true,
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun advanceRound(room: DuelRoom, nextRound: Long, winnerId: String?): Result<Unit> {
        val path = "rooms/${room.roomCode}"
        return try {
            requireUserId()
            val payload = mutableMapOf<String, Any>(
                "roundNumber" to nextRound.coerceIn(1L, 999L),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            if (!winnerId.isNullOrBlank()) {
                payload["winnerId"] = winnerId
            }
            db.collection("rooms").document(room.roomCode).update(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun finishRoom(roomCode: String, winnerId: String? = null): Result<Unit> {
        val path = "rooms/$roomCode"
        return try {
            requireUserId()
            val payload = mutableMapOf<String, Any>(
                "status" to "finished",
                "publicWaiting" to false,
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            if (!winnerId.isNullOrBlank()) {
                payload["winnerId"] = winnerId
            }
            db.collection("rooms").document(roomCode).update(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // ---- Direct Invites ----

    suspend fun sendInvite(room: DuelRoom, toDuelist: DuelistProfile, fromName: String): Result<Unit> {
        var path = "invites"
        return try {
            val uid = requireUserId()
            require(room.hostId == uid) { "Only the room host can send direct invites." }
            require(toDuelist.userId != uid) { "Cannot invite yourself." }
            val docRef = db.collection("invites").document()
            path = docRef.path
            val payload = mapOf(
                "roomId" to room.roomCode,
                "roomTitle" to room.title.take(40).padEnd(3, ' '),
                "fromUid" to uid,
                "fromName" to sanitizeKnightName(fromName),
                "toUid" to toDuelist.userId,
                "toName" to sanitizeKnightName(toDuelist.knightName),
                "status" to "pending",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun respondToInvite(
        invite: RoomInviteDoc,
        accept: Boolean,
        knightName: String,
        progress: ProgressState,
    ): Result<DuelRoom?> {
        val path = "invites/${invite.id}"
        return try {
            requireUserId()
            var joinedRoom: DuelRoom? = null
            if (accept) {
                joinedRoom = joinRoomByCode(invite.roomId, knightName, progress).getOrThrow()
            }
            db.collection("invites").document(invite.id).update(
                mapOf(
                    "status" to if (accept) "accepted" else "declined",
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            ).await()
            Result.success(joinedRoom)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // ---- Real-Time Combat Sync ----

    suspend fun publishInput(
        roomId: String,
        memberUids: List<String>,
        input: FighterControlInput,
        standUpTaps: Long,
        yielded: Boolean,
        seq: Long,
    ): Result<Unit> {
        var path = "rooms/$roomId/inputs"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("rooms").document(roomId).collection("inputs").document(uid)
            path = docRef.path
            val payload = mapOf(
                "userId" to uid,
                "memberUids" to memberUids,
                "moveX" to input.moveX.toDouble().coerceIn(-1.0, 1.0),
                "handTargetX" to input.handTargetX.toDouble().coerceIn(-0.9, 1.9),
                "handTargetY" to input.handTargetY.toDouble().coerceIn(0.1, 2.4),
                "bladeLocalAngle" to input.bladeLocalAngle.toDouble().coerceIn(-3.9, 3.9),
                "wantsGuard" to input.wantsGuard,
                "wantsHalfSword" to input.wantsHalfSword,
                "triggerKick" to input.triggerKick,
                "draggingBlade" to input.isDraggingBlade,
                "thrustBoost" to input.thrustBoost.toDouble().coerceIn(0.0, 1.4),
                "standUpTaps" to standUpTaps.coerceAtLeast(0L),
                "yielded" to yielded,
                "seq" to seq.coerceAtLeast(0L),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            docRef.set(payload, SetOptions.merge()).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun publishLiveState(
        roomId: String,
        state: DuelLiveStateDoc,
    ): Result<Unit> {
        val path = "rooms/$roomId/state/live"
        return try {
            val uid = requireUserId()
            check(state.hostId == uid) { "Only room host can publish live state." }
            val docRef = db.collection("rooms").document(roomId).collection("state").document("live")
            val payload = mapOf(
                "hostId" to uid,
                "memberUids" to state.memberUids,
                "roundNumber" to state.roundNumber.coerceIn(1L, 999L),
                "boutTime" to state.boutTime.coerceIn(0.0, 3599.0),
                "outcome" to state.outcome,
                "statusBanner" to state.statusBanner.take(40),
                "landedHits" to state.landedHits.coerceIn(0L, 10000L),
                "parries" to state.parries.coerceIn(0L, 10000L),
                "gapCrits" to state.gapCrits.coerceIn(0L, 10000L),
                "p1X" to state.p1X.coerceIn(-9.5, 9.5),
                "p1Vx" to state.p1Vx.coerceIn(-29.0, 29.0),
                "p1Hp" to state.p1Hp.coerceIn(0.0, 1.5),
                "p1Stamina" to state.p1Stamina.coerceIn(0.0, 1.5),
                "p1Balance" to state.p1Balance.coerceIn(0.0, 1.5),
                "p1Bleed" to state.p1Bleed.coerceIn(0.0, 5.0),
                "p1HandX" to state.p1HandX.coerceIn(-9.5, 9.5),
                "p1HandY" to state.p1HandY.coerceIn(-1.9, 4.9),
                "p1BladeAngle" to state.p1BladeAngle.coerceIn(-19.0, 19.0),
                "p1Lean" to state.p1Lean.coerceIn(-2.9, 2.9),
                "p1Grip" to state.p1Grip,
                "p1Guard" to state.p1Guard,
                "p1Fallen" to state.p1Fallen,
                "p1Dead" to state.p1Dead,
                "p1Decap" to state.p1Decap,
                "p1HelmOff" to state.p1HelmOff,
                "p1StandUp" to state.p1StandUp.coerceIn(0.0, 1.5),
                "p2X" to state.p2X.coerceIn(-9.5, 9.5),
                "p2Vx" to state.p2Vx.coerceIn(-29.0, 29.0),
                "p2Hp" to state.p2Hp.coerceIn(0.0, 1.5),
                "p2Stamina" to state.p2Stamina.coerceIn(0.0, 1.5),
                "p2Balance" to state.p2Balance.coerceIn(0.0, 1.5),
                "p2Bleed" to state.p2Bleed.coerceIn(0.0, 5.0),
                "p2HandX" to state.p2HandX.coerceIn(-9.5, 9.5),
                "p2HandY" to state.p2HandY.coerceIn(-1.9, 4.9),
                "p2BladeAngle" to state.p2BladeAngle.coerceIn(-19.0, 19.0),
                "p2Lean" to state.p2Lean.coerceIn(-2.9, 2.9),
                "p2Grip" to state.p2Grip,
                "p2Guard" to state.p2Guard,
                "p2Fallen" to state.p2Fallen,
                "p2Dead" to state.p2Dead,
                "p2Decap" to state.p2Decap,
                "p2HelmOff" to state.p2HelmOff,
                "p2StandUp" to state.p2StandUp.coerceIn(0.0, 1.5),
                "seq" to state.seq.coerceAtLeast(0L),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    private fun generateRoomCode(): String {
        val chars = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        return buildString(6) {
            repeat(6) { append(chars[Random.nextInt(chars.length)]) }
        }
    }
}
