package com.example.ui.viewmodel

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.auth.AuthRepository
import com.example.data.auth.AuthSignInResult
import com.example.domain.model.AuthUserSummary
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class AuthUiState(
    val currentUser: AuthUserSummary? = null,
    val isLoading: Boolean = false,
    val isConfigured: Boolean = false,
    val errorMessage: String? = null,
    val statusMessage: String? = null,
) {
    val isSignedIn: Boolean get() = currentUser != null
}

/**
 * Reactive ViewModel for optional Google Sign-In authentication.
 * When [AuthUiState.currentUser] is null, the app remains in local Guest/Room mode.
 */
class AuthViewModel(
    private val authRepository: AuthRepository,
) : ViewModel() {

    private val _isLoading = MutableStateFlow(false)
    private val _errorMessage = MutableStateFlow<String?>(null)
    private val _statusMessage = MutableStateFlow<String?>(null)

    val uiState: StateFlow<AuthUiState> = combine(
        authRepository.currentUser,
        _isLoading,
        _errorMessage,
        _statusMessage,
    ) { user, loading, error, status ->
        AuthUiState(
            currentUser = user,
            isLoading = loading,
            isConfigured = authRepository.isConfigured,
            errorMessage = error,
            statusMessage = status,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = AuthUiState(
            currentUser = authRepository.currentUser.value,
            isConfigured = authRepository.isConfigured,
        ),
    )

    fun signInWithGoogle(activityContext: Context) {
        if (_isLoading.value) return
        _isLoading.value = true
        _errorMessage.value = null
        _statusMessage.value = null
        viewModelScope.launch {
            try {
                when (val result = authRepository.signInWithGoogle(activityContext)) {
                    is AuthSignInResult.Success -> {
                        val label = result.user.displayName
                            .ifBlank { result.user.email }
                            .ifBlank { "Google Account" }
                        _statusMessage.value = "Signed in as $label."
                    }
                    AuthSignInResult.Cancelled -> {
                        _errorMessage.value = null
                    }
                    is AuthSignInResult.Error -> {
                        _errorMessage.value = result.message
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } finally {
                _isLoading.value = false
            }
        }
    }

    fun signOut() {
        if (_isLoading.value) return
        _isLoading.value = true
        _errorMessage.value = null
        _statusMessage.value = null
        viewModelScope.launch {
            try {
                val result = authRepository.signOut()
                if (result.isSuccess) {
                    _statusMessage.value = "Signed out. Continuing in Guest Mode."
                } else {
                    _errorMessage.value = result.exceptionOrNull()?.localizedMessage
                        ?: "Unable to complete sign-out. Please try again."
                }
            } catch (e: CancellationException) {
                throw e
            } finally {
                _isLoading.value = false
            }
        }
    }

    fun clearMessages() {
        _errorMessage.value = null
        _statusMessage.value = null
    }
}
