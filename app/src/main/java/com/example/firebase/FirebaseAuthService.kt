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
    private val credentialManager: CredentialManager = CredentialManager.create(appContext)

    private val _authState = MutableStateFlow<UserAuthState>(
        auth.currentUser?.toSignedInState() ?: UserAuthState.SignedOut
    )
    val authState: StateFlow<UserAuthState> = _authState.asStateFlow()

    private val authStateListener = FirebaseAuth.AuthStateListener { firebaseAuth ->
        val user = firebaseAuth.currentUser
        _authState.value = user?.toSignedInState() ?: UserAuthState.SignedOut
    }

    init {
        auth.addAuthStateListener(authStateListener)
    }

    private fun FirebaseUser.toSignedInState(): UserAuthState.SignedIn {
        return UserAuthState.SignedIn(
            uid = uid,
            displayName = displayName?.takeIf { it.isNotBlank() } ?: email?.substringBefore("@") ?: "Wave Listener",
            email = email ?: "",
            photoUrl = photoUrl?.toString()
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
    }
}
