package com.example.firebase

import android.content.Context
import android.util.Log
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.FirebaseFirestoreSettings
import com.google.firebase.firestore.PersistentCacheSettings
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

class FirestoreSyncService(
    dbProvider: () -> FirebaseFirestore,
    private val scope: CoroutineScope,
    authProvider: () -> FirebaseAuth = { Firebase.auth }
) {
    constructor(
        db: FirebaseFirestore,
        scope: CoroutineScope,
        auth: FirebaseAuth = Firebase.auth
    ) : this(
        dbProvider = { db },
        scope = scope,
        authProvider = { auth }
    )

    constructor(context: Context, scope: CoroutineScope) : this(
        dbProvider = { buildAndroidFirestore(context.applicationContext) },
        scope = scope
    )

    private val db: FirebaseFirestore by lazy(dbProvider)
    private val auth: FirebaseAuth by lazy(authProvider)

    private val _syncStatus = MutableStateFlow<SyncStatus>(SyncStatus.Idle)
    val syncStatus: StateFlow<SyncStatus> = _syncStatus.asStateFlow()

    private var listenerJob: Job? = null
    private var activeUserId: String? = null

    @Volatile
    private var lastSyncedProfileSignature: String? = null

    private fun requireUserId(): String {
        val uid = auth.currentUser?.uid
        if (uid.isNullOrBlank()) {
            throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
        }
        return uid
    }

    suspend fun fetchUserData(uid: String): Result<CloudUserData?> {
        val path = "users/$uid"
        return try {
            val currentUid = requireUserId()
            check(currentUid == uid) { "Signed-in user mismatch; refusing cross-user read." }
            _syncStatus.value = SyncStatus.Syncing
            val snapshot = db.collection("users").document(uid).get().await()
            val data = if (snapshot.exists()) snapshot.toCloudUserData(uid) else null
            _syncStatus.value = SyncStatus.Synced(System.currentTimeMillis())
            Result.success(data)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, path)
            _syncStatus.value = SyncStatus.Error(e.localizedMessage ?: "Failed to fetch cloud profile")
            Result.failure(e)
        }
    }

    suspend fun saveUserData(data: CloudUserData): Result<Unit> {
        val docPath = "users/${data.uid}"
        var operation = OperationType.WRITE
        return try {
            val currentUid = requireUserId()
            check(currentUid == data.uid) { "Signed-in user changed; refusing cross-user write." }
            _syncStatus.value = SyncStatus.Syncing

            val sanitizedFavorites = data.favorites.take(500)
            val sanitizedEqKnobs = data.eqKnobs.take(16)
            val sanitizedDisplayName = data.displayName.take(100)
            val sanitizedTagline = data.tagline.take(120)
            val sanitizedAvatarSeed = data.avatarSeed.take(120)
            val sanitizedEmail = data.email.take(254)
            val sanitizedPhotoUrl = sanitizeHttpPhotoUrl(data.photoURL)
            val sanitizedAvatarType = AvatarType.fromId(data.avatarType).id
            val sanitizedSelectedAvatarId = PredefinedAvatar.fromId(data.selectedAvatarId)?.id ?: ""
            val sanitizedStartupAnimation = sanitizeStartupAnimationId(data.startupAnimation)
            val sanitizedStreak = data.streakDays.coerceIn(0, 100000)
            val sanitizedLongestStreak = data.longestStreakDays.coerceIn(0, 100000)
            val sanitizedTotalSec = data.totalListeningSeconds.coerceAtLeast(0L)
            val sanitizedSessions = data.liveSessionsCount.coerceAtLeast(0)
            val sanitizedLastSynced = data.lastSyncedAt.coerceAtLeast(0L)

            val payloadSignature = buildProfileSignature(
                uid = currentUid,
                displayName = sanitizedDisplayName,
                tagline = sanitizedTagline,
                avatarSeed = sanitizedAvatarSeed,
                email = sanitizedEmail,
                photoUrl = sanitizedPhotoUrl,
                avatarType = sanitizedAvatarType,
                selectedAvatarId = sanitizedSelectedAvatarId,
                startupAnimation = sanitizedStartupAnimation,
                favorites = sanitizedFavorites,
                streakDays = sanitizedStreak,
                longestStreakDays = sanitizedLongestStreak,
                totalSec = sanitizedTotalSec,
                sessions = sanitizedSessions,
                eqKnobs = sanitizedEqKnobs
            )
            if (payloadSignature == lastSyncedProfileSignature) {
                _syncStatus.value = SyncStatus.Synced(System.currentTimeMillis())
                return Result.success(Unit)
            }

            val docRef = db.collection("users").document(currentUid)
            val exists = docRef.get().await().exists()

            if (exists) {
                operation = OperationType.UPDATE
                val updatePayload = mapOf(
                    "displayName" to sanitizedDisplayName,
                    "tagline" to sanitizedTagline,
                    "avatarSeed" to sanitizedAvatarSeed,
                    "email" to sanitizedEmail,
                    "photoURL" to sanitizedPhotoUrl,
                    "avatarType" to sanitizedAvatarType,
                    "selectedAvatarId" to sanitizedSelectedAvatarId,
                    "startupAnimation" to sanitizedStartupAnimation,
                    "favorites" to sanitizedFavorites,
                    "streakDays" to sanitizedStreak,
                    "longestStreakDays" to sanitizedLongestStreak,
                    "totalListeningSeconds" to sanitizedTotalSec,
                    "liveSessionsCount" to sanitizedSessions,
                    "eqKnobs" to sanitizedEqKnobs,
                    "lastSyncedAt" to sanitizedLastSynced,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.update(updatePayload).await()
            } else {
                operation = OperationType.CREATE
                val createPayload = mapOf(
                    "uid" to currentUid,
                    "displayName" to sanitizedDisplayName,
                    "tagline" to sanitizedTagline,
                    "avatarSeed" to sanitizedAvatarSeed,
                    "email" to sanitizedEmail,
                    "photoURL" to sanitizedPhotoUrl,
                    "avatarType" to sanitizedAvatarType,
                    "selectedAvatarId" to sanitizedSelectedAvatarId,
                    "startupAnimation" to sanitizedStartupAnimation,
                    "favorites" to sanitizedFavorites,
                    "streakDays" to sanitizedStreak,
                    "longestStreakDays" to sanitizedLongestStreak,
                    "totalListeningSeconds" to sanitizedTotalSec,
                    "liveSessionsCount" to sanitizedSessions,
                    "eqKnobs" to sanitizedEqKnobs,
                    "lastSyncedAt" to sanitizedLastSynced,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(createPayload).await()
            }

            lastSyncedProfileSignature = payloadSignature
            _syncStatus.value = SyncStatus.Synced(System.currentTimeMillis())
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            lastSyncedProfileSignature = null
            handleFirestoreError(e, operation, docPath)
            _syncStatus.value = SyncStatus.Error(e.localizedMessage ?: "Failed to sync profile")
            Result.failure(e)
        }
    }

    /**
     * Targeted partial update for user avatar preference so changing avatars
     * avoids rewriting favorites, listening streaks, or equalizer settings.
     * Falls back to saveUserData if the user profile document does not exist yet.
     */
    suspend fun updateAvatarPreference(
        uid: String,
        photoURL: String,
        avatarType: AvatarType,
        selectedAvatarId: String,
        fallbackProfile: CloudUserData
    ): Result<Unit> {
        val docPath = "users/$uid"
        return try {
            val currentUid = requireUserId()
            check(currentUid == uid) { "Signed-in user changed; refusing cross-user avatar write." }
            _syncStatus.value = SyncStatus.Syncing

            val sanitizedPhotoUrl = sanitizeHttpPhotoUrl(photoURL)
            val sanitizedAvatarId = PredefinedAvatar.fromId(selectedAvatarId)?.id ?: ""
            val docRef = db.collection("users").document(currentUid)
            val existingSnapshot = docRef.get().await()

            if (existingSnapshot.exists()) {
                val existingPhoto = existingSnapshot.getString("photoURL").orEmpty()
                val existingType = existingSnapshot.getString("avatarType").orEmpty()
                val existingAvatarId = existingSnapshot.getString("selectedAvatarId").orEmpty()
                // Skip redundant Firestore write if values are already identical
                if (existingPhoto == sanitizedPhotoUrl &&
                    existingType == avatarType.id &&
                    existingAvatarId == sanitizedAvatarId
                ) {
                    _syncStatus.value = SyncStatus.Synced(System.currentTimeMillis())
                    return Result.success(Unit)
                }

                docRef.update(
                    mapOf(
                        "photoURL" to sanitizedPhotoUrl,
                        "avatarType" to avatarType.id,
                        "selectedAvatarId" to sanitizedAvatarId,
                        "lastSyncedAt" to System.currentTimeMillis(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                _syncStatus.value = SyncStatus.Synced(System.currentTimeMillis())
                Result.success(Unit)
            } else {
                saveUserData(
                    fallbackProfile.copy(
                        uid = currentUid,
                        photoURL = sanitizedPhotoUrl,
                        avatarType = avatarType.id,
                        selectedAvatarId = sanitizedAvatarId,
                        lastSyncedAt = System.currentTimeMillis()
                    )
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            _syncStatus.value = SyncStatus.Error(e.localizedMessage ?: "Failed to update avatar")
            Result.failure(e)
        }
    }

    /**
     * Targeted partial update for startup animation preference to avoid rewriting
     * favorites, streaks, or equalizer settings, skipping redundant writes when unchanged.
     */
    suspend fun updateStartupAnimationPreference(
        uid: String,
        startupAnimation: String,
        fallbackProfile: CloudUserData
    ): Result<Unit> {
        val docPath = "users/$uid"
        return try {
            val currentUid = requireUserId()
            check(currentUid == uid) { "Signed-in user changed; refusing cross-user startup preference write." }
            val sanitized = sanitizeStartupAnimationId(startupAnimation)
            if (sanitized.isBlank()) return Result.success(Unit)
            _syncStatus.value = SyncStatus.Syncing

            val docRef = db.collection("users").document(currentUid)
            val existingSnapshot = docRef.get().await()
            if (existingSnapshot.exists()) {
                val existingValue = existingSnapshot.getString("startupAnimation").orEmpty()
                if (existingValue == sanitized) {
                    _syncStatus.value = SyncStatus.Synced(System.currentTimeMillis())
                    return Result.success(Unit)
                }
                docRef.update(
                    mapOf(
                        "startupAnimation" to sanitized,
                        "lastSyncedAt" to System.currentTimeMillis(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                _syncStatus.value = SyncStatus.Synced(System.currentTimeMillis())
                Result.success(Unit)
            } else {
                saveUserData(
                    fallbackProfile.copy(
                        uid = currentUid,
                        startupAnimation = sanitized,
                        lastSyncedAt = System.currentTimeMillis()
                    )
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            _syncStatus.value = SyncStatus.Error(e.localizedMessage ?: "Failed to update startup animation")
            Result.failure(e)
        }
    }

    private fun sanitizeStartupAnimationId(raw: String): String {
        return when (raw.trim().lowercase()) {
            "classic", "wave_motion", "none" -> raw.trim().lowercase()
            else -> ""
        }
    }

    private fun sanitizeHttpPhotoUrl(raw: String): String {
        val trimmed = raw.trim()
        return if (trimmed.startsWith("https://", ignoreCase = true) ||
            trimmed.startsWith("http://", ignoreCase = true)
        ) {
            trimmed.take(1024)
        } else {
            ""
        }
    }

    fun startListeningToUserData(uid: String, onUpdate: (CloudUserData) -> Unit) {
        if (uid.isBlank() || auth.currentUser?.uid != uid) return
        if (activeUserId == uid && listenerJob?.isActive == true) return
        stopListening()
        activeUserId = uid
        val path = "users/$uid"

        listenerJob = scope.launch {
            db.collection("users").document(uid)
                .snapshots()
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val rootError = firestoreError ?: (error as? Exception)
                    if (rootError != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(rootError, OperationType.GET, path)
                        _syncStatus.value = SyncStatus.Error(rootError.localizedMessage ?: "Realtime sync error")
                    } else {
                        Log.d(TAG, "Ignoring post-signout snapshot error for $path")
                    }
                }
                .collect { snapshot ->
                    if (snapshot.exists()) {
                        val userData = snapshot.toCloudUserData(uid)
                        _syncStatus.value = SyncStatus.Synced(System.currentTimeMillis())
                        onUpdate(userData)
                    }
                }
        }
    }

    fun stopListening() {
        listenerJob?.cancel()
        listenerJob = null
        activeUserId = null
        lastSyncedProfileSignature = null
        _syncStatus.value = SyncStatus.Idle
    }

    private fun DocumentSnapshot.toCloudUserData(fallbackUid: String): CloudUserData {
        val raw = data ?: emptyMap<String, Any?>()
        val favoritesList = (raw["favorites"] as? List<*>)
            ?.mapNotNull { (it as? Number)?.toInt() }
            ?: emptyList()
        val eqKnobsList = (raw["eqKnobs"] as? List<*>)
            ?.mapNotNull { (it as? Number)?.toInt() }
            ?: emptyList()
        return CloudUserData(
            uid = (raw["uid"] as? String)?.takeIf { it.isNotBlank() } ?: fallbackUid,
            displayName = raw["displayName"] as? String ?: "",
            tagline = raw["tagline"] as? String ?: "",
            avatarSeed = raw["avatarSeed"] as? String ?: "",
            email = raw["email"] as? String ?: "",
            photoURL = raw["photoURL"] as? String ?: "",
            avatarType = raw["avatarType"] as? String ?: AvatarType.GOOGLE.id,
            selectedAvatarId = raw["selectedAvatarId"] as? String ?: PredefinedAvatar.DEFAULT.id,
            startupAnimation = raw["startupAnimation"] as? String ?: "",
            favorites = favoritesList,
            streakDays = (raw["streakDays"] as? Number)?.toInt() ?: 0,
            longestStreakDays = (raw["longestStreakDays"] as? Number)?.toInt() ?: 0,
            totalListeningSeconds = (raw["totalListeningSeconds"] as? Number)?.toLong() ?: 0L,
            liveSessionsCount = (raw["liveSessionsCount"] as? Number)?.toInt() ?: 0,
            eqKnobs = eqKnobsList,
            lastSyncedAt = (raw["lastSyncedAt"] as? Number)?.toLong() ?: 0L,
            createdAt = getTimestamp("createdAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE),
            updatedAt = getTimestamp("updatedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        )
    }

    private fun buildProfileSignature(
        uid: String,
        displayName: String,
        tagline: String,
        avatarSeed: String,
        email: String,
        photoUrl: String,
        avatarType: String,
        selectedAvatarId: String,
        startupAnimation: String,
        favorites: List<Int>,
        streakDays: Int,
        longestStreakDays: Int,
        totalSec: Long,
        sessions: Int,
        eqKnobs: List<Int>
    ): String {
        return "$uid|$displayName|$tagline|$avatarSeed|$email|$photoUrl|$avatarType|$selectedAvatarId|$startupAnimation|${favorites.joinToString(",")}|$streakDays|$longestStreakDays|$totalSec|$sessions|${eqKnobs.joinToString(",")}"
    }

    private companion object {
        const val TAG = "FirestoreSyncService"
    }
}

private fun buildAndroidFirestore(appContext: Context): FirebaseFirestore {
    val instance = FirebaseFirestore.getInstance(
        appContext.getString(R.string.firestore_database_id)
    )
    runCatching {
        val cacheSettings = PersistentCacheSettings.newBuilder()
            .setSizeBytes(10L * 1024L * 1024L)
            .build()
        instance.firestoreSettings = FirebaseFirestoreSettings.Builder()
            .setLocalCacheSettings(cacheSettings)
            .build()
    }
    return instance
}
