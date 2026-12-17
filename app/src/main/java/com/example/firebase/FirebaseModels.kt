package com.example.firebase

import android.util.Log
import androidx.annotation.Keep
import androidx.compose.runtime.Immutable
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import kotlinx.coroutines.CancellationException
import org.json.JSONArray
import org.json.JSONObject

@Immutable
sealed interface UserAuthState {
    data object Loading : UserAuthState
    data object SignedOut : UserAuthState
    data class SignedIn(
        val uid: String,
        val displayName: String,
        val email: String,
        val photoUrl: String? = null,
        val providerId: String = "google.com"
    ) : UserAuthState
    data class Error(val message: String) : UserAuthState
}

enum class AvatarType(val id: String) {
    GOOGLE("google"),
    PRESET("preset"),
    CUSTOM("custom"),
    DEFAULT("default");

    companion object {
        fun fromId(raw: String?): AvatarType {
            val normalized = raw?.trim()?.lowercase().orEmpty()
            return entries.firstOrNull { it.id == normalized } ?: GOOGLE
        }
    }
}

enum class PredefinedAvatar(
    val id: String,
    val displayName: String,
    val subtitle: String
) {
    AURORA("aurora", "Aurora", "Purple & blue atmospheric silhouette"),
    WAVE("wave", "Wave", "Cyan & teal musical waveform"),
    ECLIPSE("eclipse", "Eclipse", "Charcoal & silver geometric ring");

    companion object {
        val DEFAULT: PredefinedAvatar = AURORA

        fun fromId(raw: String?): PredefinedAvatar? {
            val normalized = raw?.trim()?.lowercase().orEmpty()
            return entries.firstOrNull { it.id == normalized }
        }

        fun fromIdOrDefault(raw: String?): PredefinedAvatar = fromId(raw) ?: DEFAULT
    }
}

sealed interface SyncStatus {
    data object Idle : SyncStatus
    data object Syncing : SyncStatus
    data class Synced(val lastSyncTimestamp: Long) : SyncStatus
    data class Error(val message: String) : SyncStatus
}

@Keep
@IgnoreExtraProperties
data class CloudUserData(
    val uid: String = "",
    val displayName: String = "",
    val tagline: String = "",
    val avatarSeed: String = "",
    val email: String = "",
    val photoURL: String = "",
    val avatarType: String = AvatarType.GOOGLE.id,
    val selectedAvatarId: String = PredefinedAvatar.DEFAULT.id,
    val startupAnimation: String = "",
    val favorites: List<Int> = emptyList(),
    val streakDays: Int = 0,
    val longestStreakDays: Int = 0,
    val totalListeningSeconds: Long = 0L,
    val liveSessionsCount: Int = 0,
    val eqKnobs: List<Int> = emptyList(),
    val lastSyncedAt: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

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
