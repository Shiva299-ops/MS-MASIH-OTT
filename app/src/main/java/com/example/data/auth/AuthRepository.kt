package com.example.data.auth

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import com.example.R
import com.example.domain.model.AuthUserSummary
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

sealed interface AuthSignInResult {
    data class Success(val user: AuthUserSummary) : AuthSignInResult
    data object Cancelled : AuthSignInResult
    data class Error(val message: String) : AuthSignInResult
}

interface AuthRepository {
    val currentUser: StateFlow<AuthUserSummary?>
    val isConfigured: Boolean
    suspend fun signInWithGoogle(activityContext: Context): AuthSignInResult
    suspend fun signOut(): Result<Unit>
    fun stop()
}

/**
 * Recursively unwraps [ContextWrapper] instances (such as Compose dialogs/sheets)
 * to obtain the host [Activity] safely without unsafe casts.
 */
internal tailrec fun Context?.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

internal object AuthErrorMapper {
    fun map(error: Throwable): AuthSignInResult = when (error) {
        is GetCredentialCancellationException -> AuthSignInResult.Cancelled
        is NoCredentialException -> AuthSignInResult.Error(
            "No Google account is available on this device. Please add a Google account and try again.",
        )
        is FirebaseNetworkException -> AuthSignInResult.Error(
            "Network error while signing in. Check your internet connection and try again.",
        )
        is FirebaseAuthException -> AuthSignInResult.Error(
            error.localizedMessage?.takeIf { it.isNotBlank() }
                ?: "Authentication failed. Please try again.",
        )
        is GetCredentialException -> AuthSignInResult.Error(
            error.errorMessage?.toString()?.takeIf { it.isNotBlank() }
                ?: "Unable to complete Google Sign-In. Please try again.",
        )
        else -> AuthSignInResult.Error(
            error.localizedMessage?.takeIf { it.isNotBlank() }
                ?: "Google Sign-In failed. Please try again.",
        )
    }
}

/**
 * Firebase Authentication repository supporting Google Sign-In exclusively via
 * Jetpack Credential Manager ([GetSignInWithGoogleOption]).
 *
 * Sign-in is optional — when unauthenticated, the app remains in local Guest/Room mode.
 */
class FirebaseAuthRepository(
    context: Context,
) : AuthRepository {

    private val appContext = context.applicationContext
    private val lifecycleLock = Any()
    private var authStateListener: FirebaseAuth.AuthStateListener? = null
    private var stopped = false

    private val firebaseAuth: FirebaseAuth? = try {
        if (FirebaseApp.getApps(appContext).isNotEmpty()) {
            Firebase.auth
        } else {
            null
        }
    } catch (e: Exception) {
        Log.w(TAG, "FirebaseAuth unavailable: ${e.message}")
        null
    }

    private val credentialManager: CredentialManager by lazy {
        CredentialManager.create(appContext)
    }

    private val _currentUser = MutableStateFlow(firebaseAuth?.currentUser?.toSummary())
    override val currentUser: StateFlow<AuthUserSummary?> = _currentUser.asStateFlow()

    override val isConfigured: Boolean
        get() = firebaseAuth != null && resolveWebClientId() != null

    init {
        val auth = firebaseAuth
        if (auth != null) {
            val listener = FirebaseAuth.AuthStateListener { instance ->
                _currentUser.value = instance.currentUser?.toSummary()
            }
            synchronized(lifecycleLock) {
                if (!stopped) {
                    authStateListener = listener
                    auth.addAuthStateListener(listener)
                }
            }
        }
    }

    private fun resolveWebClientId(): String? = try {
        appContext.getString(R.string.default_web_client_id).trim().takeIf { it.isNotEmpty() }
    } catch (_: Exception) {
        null
    }

    override suspend fun signInWithGoogle(activityContext: Context): AuthSignInResult {
        val auth = firebaseAuth ?: return AuthSignInResult.Error(
            "Firebase Authentication is not configured in this build.",
        )
        val activity = activityContext.findActivity() ?: return AuthSignInResult.Error(
            "Unable to launch Google Sign-In without an Activity context.",
        )
        val clientId = resolveWebClientId() ?: return AuthSignInResult.Error(
            "Google Sign-In configuration missing: default_web_client_id not found.",
        )

        // One credential option per GetCredentialRequest for API 36 bottom-sheet responsiveness
        val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
        val request = GetCredentialRequest.Builder()
            .addCredentialOption(signInOption)
            .build()

        return try {
            val credential = credentialManager.getCredential(activity, request).credential
            if (credential is CustomCredential && credential.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val idToken = GoogleIdTokenCredential.createFrom(credential.data).idToken
                val authResult = auth.signInWithCredential(
                    GoogleAuthProvider.getCredential(idToken, null),
                ).await()
                val user = authResult.user ?: auth.currentUser
                if (user != null) {
                    val summary = user.toSummary()
                    _currentUser.value = summary
                    AuthSignInResult.Success(summary)
                } else {
                    AuthSignInResult.Error("Sign-in completed without an authenticated account.")
                }
            } else {
                AuthSignInResult.Error("Unexpected credential type returned by Google.")
            }
        } catch (e: GetCredentialCancellationException) {
            Log.w(TAG, "Google Sign-In flow cancelled or dismissed: ${e.message}", e)
            AuthSignInResult.Cancelled
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Google Sign-In failed", e)
            AuthErrorMapper.map(e)
        }
    }

    override suspend fun signOut(): Result<Unit> = withContext(NonCancellable) {
        var clearError: Exception? = null
        try {
            credentialManager.clearCredentialState(ClearCredentialStateRequest())
        } catch (e: Exception) {
            clearError = e
            Log.w(TAG, "Failed to clear credential state during sign-out: ${e.message}")
        } finally {
            firebaseAuth?.signOut()
            _currentUser.value = null
        }
        if (clearError != null && firebaseAuth?.currentUser != null) {
            Result.failure(clearError)
        } else {
            Result.success(Unit)
        }
    }

    override fun stop() {
        val listenerToRemove = synchronized(lifecycleLock) {
            if (stopped) return
            stopped = true
            val existing = authStateListener
            authStateListener = null
            existing
        }
        if (listenerToRemove != null) {
            firebaseAuth?.removeAuthStateListener(listenerToRemove)
        }
    }

    private fun FirebaseUser.toSummary(): AuthUserSummary = AuthUserSummary(
        uid = uid,
        displayName = displayName.orEmpty().trim(),
        email = email.orEmpty().trim(),
        photoUrl = photoUrl?.toString().orEmpty(),
    )

    companion object {
        private const val TAG = "Auth"
    }
}
