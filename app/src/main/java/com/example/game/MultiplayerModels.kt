package com.example.game

import android.util.Log
import androidx.annotation.Keep
import androidx.compose.runtime.Immutable
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import kotlinx.coroutines.CancellationException
import org.json.JSONArray
import org.json.JSONObject

enum class MultiplayerTab(val label: String) {
    ROOMS("ROOMS"),
    INVITE("INVITE"),
    RANDOM("RANDOM"),
}

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

enum class OperationType(val value: String) {
    CREATE("create"),
    UPDATE("update"),
    DELETE("delete"),
    LIST("list"),
    GET("get"),
    WRITE("write"),
}

fun handleFirestoreError(exception: Throwable, operationType: OperationType, path: String?): String {
    val causes = generateSequence(exception) { it.cause }
    val rootError = causes.firstOrNull { it is FirebaseFirestoreException }
        ?: causes.firstOrNull { it !is CancellationException }
        ?: exception

    val auth = FirebaseAuth.getInstance()
    val currentUser = auth.currentUser

    val providerInfoList = currentUser?.providerData?.map { provider ->
        JSONObject().apply {
            put("providerId", provider.providerId)
            put("email", provider.email)
        }
    } ?: emptyList()

    val authInfoJson = JSONObject().apply {
        put("userId", currentUser?.uid)
        put("email", currentUser?.email)
        put("emailVerified", currentUser?.isEmailVerified)
        put("tenantId", currentUser?.tenantId)
        put("providerInfo", JSONArray(providerInfoList))
    }

    val errorInfoJson = JSONObject().apply {
        put("error", rootError.message ?: rootError.toString())
        put("operationType", operationType.value)
        put("path", path)
        put("authInfo", authInfoJson)
    }

    val jsonString = errorInfoJson.toString()
    Log.e("FirestoreError", "Firestore Error: $jsonString")
    return jsonString
}

@Keep
@IgnoreExtraProperties
@Immutable
data class DuelistProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val knightName: String = "Errant Knight",
    val weaponName: String = WeaponType.LONGSWORD.name,
    val tierName: String = ArmorTier.PEASANT.name,
    val helmetName: String = HelmetPiece.BARE_COIF.name,
    val chestplateName: String = ChestplatePiece.LINEN_SHIRT.name,
    val leggingsName: String = LeggingsPiece.WOOL_HOSE.name,
    val footingsName: String = FootingsPiece.WRAPPED_BOOTS.name,
    val wins: Long = 0L,
    val losses: Long = 0L,
    val online: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    fun toWeapon(): WeaponType =
        WeaponType.entries.firstOrNull { it.name == weaponName } ?: WeaponType.LONGSWORD

    fun toTier(): ArmorTier =
        ArmorTier.entries.firstOrNull { it.name == tierName } ?: ArmorTier.PEASANT

    fun toArmorNames(): List<String> = listOf(helmetName, chestplateName, leggingsName, footingsName)
}

@Keep
@IgnoreExtraProperties
@Immutable
data class DuelRoom(
    @DocumentId val id: String = "",
    val roomCode: String = "",
    val title: String = "Lists Pit",
    val hostId: String = "",
    val hostName: String = "Host Knight",
    val hostWeapon: String = WeaponType.LONGSWORD.name,
    val hostTier: String = ArmorTier.PEASANT.name,
    val hostArmor: List<String> = defaultArmorNames(),
    val guestId: String? = null,
    val guestName: String? = null,
    val guestWeapon: String? = null,
    val guestTier: String? = null,
    val guestArmor: List<String>? = null,
    val memberUids: List<String> = emptyList(),
    val openPublic: Boolean = true,
    val publicWaiting: Boolean = true,
    val hostReady: Boolean = false,
    val guestReady: Boolean = false,
    val status: String = "waiting",
    val roundNumber: Long = 1L,
    val winnerId: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    fun hostWeaponEnum(): WeaponType =
        WeaponType.entries.firstOrNull { it.name == hostWeapon } ?: WeaponType.LONGSWORD

    fun hostTierEnum(): ArmorTier =
        ArmorTier.entries.firstOrNull { it.name == hostTier } ?: ArmorTier.PEASANT

    fun hostLoadout(): ArmorLoadout = armorListToLoadout(hostArmor, hostTierEnum())

    fun guestWeaponEnum(): WeaponType =
        WeaponType.entries.firstOrNull { it.name == guestWeapon } ?: WeaponType.LONGSWORD

    fun guestTierEnum(): ArmorTier =
        ArmorTier.entries.firstOrNull { it.name == guestTier } ?: ArmorTier.PEASANT

    fun guestLoadout(): ArmorLoadout = armorListToLoadout(guestArmor.orEmpty(), guestTierEnum())

    companion object {
        fun defaultArmorNames(): List<String> = listOf(
            HelmetPiece.BARE_COIF.name,
            ChestplatePiece.LINEN_SHIRT.name,
            LeggingsPiece.WOOL_HOSE.name,
            FootingsPiece.WRAPPED_BOOTS.name,
        )

        fun armorListToLoadout(names: List<String>, fallbackTier: ArmorTier): ArmorLoadout {
            val fallback = ArmorLoadout.fromTier(fallbackTier)
            return ArmorLoadout(
                helmet = names.getOrNull(0)?.let { n -> HelmetPiece.entries.firstOrNull { it.name == n } } ?: fallback.helmet,
                chestplate = names.getOrNull(1)?.let { n -> ChestplatePiece.entries.firstOrNull { it.name == n } } ?: fallback.chestplate,
                leggings = names.getOrNull(2)?.let { n -> LeggingsPiece.entries.firstOrNull { it.name == n } } ?: fallback.leggings,
                footings = names.getOrNull(3)?.let { n -> FootingsPiece.entries.firstOrNull { it.name == n } } ?: fallback.footings,
            )
        }
    }
}

@Keep
@IgnoreExtraProperties
@Immutable
data class DuelInputDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val memberUids: List<String> = emptyList(),
    val moveX: Double = 0.0,
    val handTargetX: Double = 0.36,
    val handTargetY: Double = 1.24,
    val bladeLocalAngle: Double = 0.56,
    val wantsGuard: Boolean = false,
    val wantsHalfSword: Boolean = false,
    val triggerKick: Boolean = false,
    val draggingBlade: Boolean = false,
    val thrustBoost: Double = 0.0,
    val standUpTaps: Long = 0L,
    val yielded: Boolean = false,
    val seq: Long = 0L,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    fun toControlInput(): FighterControlInput = FighterControlInput(
        moveX = moveX.toFloat().coerceIn(-1f, 1f),
        handTargetX = handTargetX.toFloat().coerceIn(-0.4f, 1.2f),
        handTargetY = handTargetY.toFloat().coerceIn(0.4f, 2.2f),
        bladeLocalAngle = bladeLocalAngle.toFloat().coerceIn(-3.2f, 3.2f),
        wantsGuard = wantsGuard,
        wantsHalfSword = wantsHalfSword,
        triggerKick = triggerKick,
        isDraggingBlade = draggingBlade,
        thrustBoost = thrustBoost.toFloat().coerceIn(0f, 1.2f),
    )
}

@Keep
@IgnoreExtraProperties
@Immutable
data class DuelLiveStateDoc(
    @DocumentId val id: String = "",
    val hostId: String = "",
    val memberUids: List<String> = emptyList(),
    val roundNumber: Long = 1L,
    val boutTime: Double = 0.0,
    val outcome: String = "NONE",
    val statusBanner: String = "",
    val landedHits: Long = 0L,
    val parries: Long = 0L,
    val gapCrits: Long = 0L,
    val p1X: Double = -1.35,
    val p1Vx: Double = 0.0,
    val p1Hp: Double = 1.0,
    val p1Stamina: Double = 1.0,
    val p1Balance: Double = 1.0,
    val p1Bleed: Double = 0.0,
    val p1HandX: Double = -0.99,
    val p1HandY: Double = 1.24,
    val p1BladeAngle: Double = 0.58,
    val p1Lean: Double = 0.0,
    val p1Grip: String = GripMode.STANDARD.name,
    val p1Guard: Boolean = false,
    val p1Fallen: Boolean = false,
    val p1Dead: Boolean = false,
    val p1Decap: Boolean = false,
    val p1HelmOff: Boolean = false,
    val p1StandUp: Double = 0.0,
    val p2X: Double = 1.35,
    val p2Vx: Double = 0.0,
    val p2Hp: Double = 1.0,
    val p2Stamina: Double = 1.0,
    val p2Balance: Double = 1.0,
    val p2Bleed: Double = 0.0,
    val p2HandX: Double = 0.99,
    val p2HandY: Double = 1.24,
    val p2BladeAngle: Double = 2.56,
    val p2Lean: Double = 0.0,
    val p2Grip: String = GripMode.STANDARD.name,
    val p2Guard: Boolean = false,
    val p2Fallen: Boolean = false,
    val p2Dead: Boolean = false,
    val p2Decap: Boolean = false,
    val p2HelmOff: Boolean = false,
    val p2StandUp: Double = 0.0,
    val seq: Long = 0L,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
@Immutable
data class RoomInviteDoc(
    @DocumentId val id: String = "",
    val roomId: String = "",
    val roomTitle: String = "",
    val fromUid: String = "",
    val fromName: String = "",
    val toUid: String = "",
    val toName: String = "",
    val status: String = "pending",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

data class RandomMatchResult(
    val room: DuelRoom,
    val joinedExisting: Boolean,
)

@Immutable
data class ActiveMultiplayerSession(
    val roomCode: String = "",
    val isHost: Boolean = true,
    val localUid: String = "",
    val opponentUid: String = "",
    val localName: String = "YOU",
    val opponentName: String = "CHALLENGER",
    val roundNumber: Long = 1L,
)
