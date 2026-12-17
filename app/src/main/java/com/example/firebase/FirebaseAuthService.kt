package com.example.firebase

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import com.example.R
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

private tailrec fun Context?.findHostActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findHostActivity()
    else -> null
}

class FirebaseAuthService(
    context: Context,
    private val scope: CoroutineScope
) {
    private val appContext = context.applicationContext
    private val auth: FirebaseAuth = Firebase.auth
    private val credentialManager: CredentialManager by lazy { CredentialManager.create(appContext) }

    @Volatile
    private var lastProfileRefreshAtMs: Long = 0L

    private val _authState = MutableStateFlow<UserAuthState>(
        auth.currentUser?.toSignedInState() ?: UserAuthState.SignedOut
    )
    val authState: StateFlow<UserAuthState> = _authState.asStateFlow()

    private val authStateListener = FirebaseAuth.AuthStateListener { firebaseAuth ->
        val user = firebaseAuth.currentUser
        _authState.value = user?.toSignedInState() ?: UserAuthState.SignedOut
    }

    init {
        // Read cached Firebase Auth user immediately (zero network); defer network reload until Home is interactive
        auth.addAuthStateListener(authStateListener)
    }

    /**
     * Refreshes the currently authenticated Firebase profile (displayName, email, photoUrl, providerId)
     * in the background without requesting any additional permissions.
     * Throttled by default so repeated foreground resumes do not spam network requests.
     * Gracefully signs out if the authentication session has expired or been revoked.
     */
    fun refreshCurrentUserProfile(force: Boolean = false) {
        val user = auth.currentUser ?: return
        val now = System.currentTimeMillis()
        if (!force && now - lastProfileRefreshAtMs < PROFILE_REFRESH_COOLDOWN_MS) return
        lastProfileRefreshAtMs = now
        scope.launch {
            try {
                user.reload().await()
                auth.currentUser?.let { refreshed ->
                    _authState.value = refreshed.toSignedInState()
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: com.google.firebase.auth.FirebaseAuthInvalidUserException) {
                Log.w(TAG, "Expired or revoked Firebase session detected; signing out cleanly", e)
                auth.signOut()
                _authState.value = UserAuthState.SignedOut
            } catch (e: Exception) {
                Log.d(TAG, "Profile refresh skipped: ${e.message}")
            }
        }
    }

    private fun FirebaseUser.toSignedInState(): UserAuthState.SignedIn {
        val primaryProvider = providerData.firstOrNull {
            it.providerId.isNotBlank() && it.providerId != "firebase"
        }
        val resolvedProviderId = primaryProvider?.providerId ?: providerId.ifBlank { "google.com" }
        val resolvedPhotoUrl = (photoUrl ?: primaryProvider?.photoUrl)?.toString()
            ?.takeIf { it.isNotBlank() }
        val resolvedEmail = (email?.takeIf { it.isNotBlank() } ?: primaryProvider?.email).orEmpty()
        val resolvedDisplayName = displayName?.takeIf { it.isNotBlank() }
            ?: primaryProvider?.displayName?.takeIf { it.isNotBlank() }
            ?: resolvedEmail.substringBefore("@").takeIf { it.isNotBlank() }
            ?: "Wave Listener"

        return UserAuthState.SignedIn(
            uid = uid,
            displayName = resolvedDisplayName,
            email = resolvedEmail,
            photoUrl = resolvedPhotoUrl,
            providerId = resolvedProviderId
        )
    }

    /**
     * Silent startup auto-sign-in using GetGoogleIdOption (one credential option per request).
     */
    fun attemptAutoSignIn(context: Context) {
        if (auth.currentUser != null) return
        val activity = context.findHostActivity() ?: return
        val clientId = try {
            appContext.getString(R.string.default_web_client_id)
        } catch (_: Exception) {
            return
        }
        val googleIdOption = GetGoogleIdOption.Builder()
            .setFilterByAuthorizedAccounts(true)
            .setServerClientId(clientId)
            .setAutoSelectEnabled(true)
            .build()
        val request = GetCredentialRequest.Builder()
            .addCredentialOption(googleIdOption)
            .build()

        scope.launch {
            try {
                val cred = credentialManager.getCredential(activity, request).credential
                if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                    val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                    auth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await()
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.d(TAG, "Silent auto sign-in unavailable: ${e.message}")
            }
        }
    }

    /**
     * Interactive Google Sign-In using GetSignInWithGoogleOption (one credential option per request).
     */
    suspend fun signInWithGoogle(context: Context) {
        val activity = context.findHostActivity() ?: run {
            _authState.value = UserAuthState.Error("Unable to launch Google Sign-In without an Activity context")
            return
        }
        val clientId = try {
            appContext.getString(R.string.default_web_client_id)
        } catch (_: Exception) {
            _authState.value = UserAuthState.Error("Google Sign-In configuration missing: default_web_client_id not found")
            return
        }

        if (auth.currentUser == null) {
            _authState.value = UserAuthState.Loading
        }

        val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
        val request = GetCredentialRequest.Builder()
            .addCredentialOption(signInOption)
            .build()

        try {
            val cred = credentialManager.getCredential(activity, request).credential
            if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                auth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await()
            } else {
                _authState.value = UserAuthState.Error("Unexpected credential type returned by Credential Manager")
            }
        } catch (e: GetCredentialCancellationException) {
            Log.w(TAG, "Google Sign-In flow cancelled or dismissed: ${e.message}", e)
            _authState.value = auth.currentUser?.toSignedInState() ?: UserAuthState.SignedOut
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Google Sign-In failed", e)
            _authState.value = UserAuthState.Error(e.localizedMessage ?: "Google Sign-In failed")
        }
    }

    /**
     * Detaches listeners before clearing Credential Manager state and signing out of Firebase Auth
     * inside NonCancellable to avoid race conditions or PERMISSION_DENIED errors on teardown.
     */
    fun signOut(beforeSignOut: () -> Unit = {}) {
        scope.launch {
            withContext(NonCancellable) {
                try {
                    beforeSignOut()
                    credentialManager.clearCredentialState(ClearCredentialStateRequest())
                } catch (e: Exception) {
                    Log.w(TAG, "Failed to clear credential state: ${e.message}")
                } finally {
                    auth.signOut()
                    _authState.value = UserAuthState.SignedOut
                }
            }
        }
    }

    fun clearError() {
        if (_authState.value is UserAuthState.Error) {
            _authState.value = auth.currentUser?.toSignedInState() ?: UserAuthState.SignedOut
        }
    }

    fun cleanup() {
        auth.removeAuthStateListener(authStateListener)
    }

    private companion object {
        const val TAG = "Auth"
        const val PROFILE_REFRESH_COOLDOWN_MS = 5 * 60 * 1000L
    }
}
