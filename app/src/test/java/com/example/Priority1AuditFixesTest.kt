package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.auth.AuthRepository
import com.example.data.auth.AuthSignInResult
import com.example.di.AppContainer
import com.example.domain.model.AuthUserSummary
import com.example.ui.navigation.resolveLogoutFeedbackMessage
import com.example.ui.viewmodel.AuthUiState
import com.example.ui.viewmodel.AuthViewModel
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class Priority1AuditFixesTest {

    private val testDispatcher = StandardTestDispatcher()
    private lateinit var context: Context

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        context = ApplicationProvider.getApplicationContext()
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun appContainer_remotePushConfigured_remainsFalseEvenWhenFirebaseAppInitialized() {
        if (FirebaseApp.getApps(context).isEmpty()) {
            FirebaseApp.initializeApp(
                context,
                FirebaseOptions.Builder()
                    .setApplicationId("1:1234567890:android:abcdef123456")
                    .setApiKey("test-api-key")
                    .setProjectId("ms-masih-play-test")
                    .build(),
            )
        }
        val container = AppContainer(context)
        try {
            assertFalse(
                "remotePushConfigured must stay false until FCM is integrated",
                container.notificationRepository.isRemotePushConfigured,
            )
        } finally {
            container.stop()
        }
    }

    @Test
    fun resolveLogoutFeedbackMessage_waitsForCompletionAndSurfacesErrors() {
        assertNull(
            resolveLogoutFeedbackMessage(
                pendingLogoutFeedback = false,
                authState = AuthUiState(statusMessage = "Signed out. Continuing in Guest Mode."),
            ),
        )
        assertNull(
            resolveLogoutFeedbackMessage(
                pendingLogoutFeedback = true,
                authState = AuthUiState(isLoading = true, statusMessage = "Signed out. Continuing in Guest Mode."),
            ),
        )
        assertEquals(
            "Signed out. Continuing in Guest Mode.",
            resolveLogoutFeedbackMessage(
                pendingLogoutFeedback = true,
                authState = AuthUiState(isLoading = false, statusMessage = "Signed out. Continuing in Guest Mode."),
            ),
        )
        assertEquals(
            "Network error during sign-out",
            resolveLogoutFeedbackMessage(
                pendingLogoutFeedback = true,
                authState = AuthUiState(
                    isLoading = false,
                    statusMessage = "Signed out. Continuing in Guest Mode.",
                    errorMessage = "Network error during sign-out",
                ),
            ),
        )
    }

    @Test
    fun authViewModel_signOutFailure_setsErrorMessageAndSkipsSuccessMessage() = runTest(testDispatcher) {
        val user = AuthUserSummary(
            uid = "uid_err",
            displayName = "Viewer",
            email = "viewer@example.com",
            photoUrl = "",
        )
        val failingRepo = object : AuthRepository {
            private val _user = MutableStateFlow<AuthUserSummary?>(user)
            override val currentUser: StateFlow<AuthUserSummary?> = _user
            override val isConfigured: Boolean = true
            override suspend fun signInWithGoogle(activityContext: Context): AuthSignInResult =
                AuthSignInResult.Cancelled
            override suspend fun signOut(): Result<Unit> =
                Result.failure(IllegalStateException("Unable to reach auth service"))
            override fun stop() = Unit
        }

        val vm = AuthViewModel(failingRepo)
        val job = launch { vm.uiState.collect() }
        advanceUntilIdle()

        vm.signOut()
        advanceUntilIdle()

        val state = vm.uiState.value
        assertFalse(state.isLoading)
        assertTrue(state.isSignedIn)
        assertNull(state.statusMessage)
        assertNotNull(state.errorMessage)
        assertEquals(
            "Unable to reach auth service",
            resolveLogoutFeedbackMessage(pendingLogoutFeedback = true, authState = state),
        )

        job.cancel()
    }
}
