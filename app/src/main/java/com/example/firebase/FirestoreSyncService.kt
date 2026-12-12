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
    private val db: FirebaseFirestore,
    private val scope: CoroutineScope,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context, scope: CoroutineScope) : this(
        db = FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        ),
        scope = scope
    )

    private val _syncStatus = MutableStateFlow<SyncStatus>(SyncStatus.Idle)
    val syncStatus: StateFlow<SyncStatus> = _syncStatus.asStateFlow()

    private var listenerJob: Job? = null
    private var activeUserId: String? = null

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
            val sanitizedStreak = data.streakDays.coerceIn(0, 100000)
            val sanitizedLongestStreak = data.longestStreakDays.coerceIn(0, 100000)
            val sanitizedTotalSec = data.totalListeningSeconds.coerceAtLeast(0L)
            val sanitizedSessions = data.liveSessionsCount.coerceAtLeast(0)
            val sanitizedLastSynced = data.lastSyncedAt.coerceAtLeast(0L)

            val docRef = db.collection("users").document(currentUid)
            val exists = docRef.get().await().exists()

            if (exists) {
                operation = OperationType.UPDATE
                val updatePayload = mapOf(
                    "displayName" to sanitizedDisplayName,
                    "tagline" to sanitizedTagline,
                    "avatarSeed" to sanitizedAvatarSeed,
                    "email" to sanitizedEmail,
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

            _syncStatus.value = SyncStatus.Synced(System.currentTimeMillis())
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, operation, docPath)
            _syncStatus.value = SyncStatus.Error(e.localizedMessage ?: "Failed to sync profile")
            Result.failure(e)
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

    private companion object {
        const val TAG = "FirestoreSyncService"
    }
}
