package com.example

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialUnknownException
import androidx.credentials.exceptions.NoCredentialException
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.auth.AuthErrorMapper
import com.example.data.auth.AuthRepository
import com.example.data.auth.AuthSignInResult
import com.example.data.auth.findActivity
import com.example.data.local.AppPreferences
import com.example.data.local.OttDatabase
import com.example.data.remote.ContentRepository
import com.example.data.repository.NotificationRepository
import com.example.data.repository.UserDataRepository
import com.example.di.AppContainer
import com.example.domain.model.AppConfigStatus
import com.example.domain.model.AuthUserSummary
import com.example.domain.model.BackendState
import com.example.domain.model.CatalogItem
import com.example.ui.viewmodel.AuthViewModel
import com.example.ui.viewmodel.ProfileViewModel
import com.google.firebase.FirebaseNetworkException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class FirebaseAuthPhase1Test {

    private val testDispatcher = StandardTestDispatcher()
    private lateinit var context: Context
    private lateinit var database: OttDatabase

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        context = ApplicationProvider.getApplicationContext()
        database = Room.inMemoryDatabaseBuilder(context, OttDatabase::class.java)
            .allowMainThreadQueries()
            .build()
    }

    @After
    fun tearDown() {
        database.close()
        Dispatchers.resetMain()
    }

    @Test
    fun guestMode_withoutAuthentication_staysAccessibleAndUnauthenticated() = runBlocking {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        val fakeRepo = FakeAuthRepository(initialUser = null)
        val authVm = AuthViewModel(fakeRepo)
        val collectJob = launch { authVm.uiState.collect() }

        val state = withTimeout(5_000L) { authVm.uiState.first { !it.isLoading } }
        assertFalse(state.isSignedIn)
        assertNull(state.currentUser)
        assertFalse(state.isLoading)
        assertNull(state.errorMessage)

        // Room guest data (default profile + My List + Watch History) works completely signed out
        val userDataRepo = UserDataRepository(
            profileDao = database.profileDao(),
            myListDao = database.myListDao(),
            watchHistoryDao = database.watchHistoryDao(),
        )
        userDataRepo.ensureDefaultProfile()
        val item = CatalogItem(contentId = "guest_movie_1", title = "Guest Watch")
        userDataRepo.toggleMyList(item, UserDataRepository.DEFAULT_PROFILE_ID)
        assertTrue(userDataRepo.myListIds.first().contains("guest_movie_1"))

        val profileVm = createProfileViewModel(userDataRepo, fakeRepo.currentUser)
        val profileJob = launch { profileVm.uiState.collect() }
        try {
            withTimeout(5_000L) { profileVm.uiState.first { !it.isLoading } }

            assertFalse(profileVm.uiState.value.ownerAuthAvailable)
            assertNull(profileVm.uiState.value.currentUser)
        } finally {
            collectJob.cancel()
            profileJob.cancel()
        }
    }

    @Test
    fun authStateChanges_signInUpdatesAuthAndProfileViewModelsReactively() = runBlocking {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        val signedInUser = AuthUserSummary(
            uid = "uid_123",
            displayName = "Jashan Masih",
            email = "viewer@example.com",
            photoUrl = "https://example.com/photo.png",
        )
        val fakeRepo = FakeAuthRepository(
            initialUser = null,
            nextSignInResult = AuthSignInResult.Success(signedInUser),
        )
        val userDataRepo = UserDataRepository(
            profileDao = database.profileDao(),
            myListDao = database.myListDao(),
            watchHistoryDao = database.watchHistoryDao(),
        )
        userDataRepo.ensureDefaultProfile()

        val authVm = AuthViewModel(fakeRepo)
        val profileVm = createProfileViewModel(userDataRepo, fakeRepo.currentUser)
        val authJob = launch { authVm.uiState.collect() }
        val profileJob = launch { profileVm.uiState.collect() }
        try {
            withTimeout(5_000L) { profileVm.uiState.first { !it.isLoading } }

            assertFalse(authVm.uiState.value.isSignedIn)
            assertFalse(profileVm.uiState.value.ownerAuthAvailable)

            authVm.signInWithGoogle(context)
            withTimeout(5_000L) { authVm.uiState.first { it.isSignedIn && !it.isLoading } }
            withTimeout(5_000L) { profileVm.uiState.first { it.ownerAuthAvailable } }

            assertTrue(authVm.uiState.value.isSignedIn)
            assertEquals(signedInUser, authVm.uiState.value.currentUser)
            assertFalse(authVm.uiState.value.isLoading)
            assertNull(authVm.uiState.value.errorMessage)
            assertNotNull(authVm.uiState.value.statusMessage)
            assertTrue(profileVm.uiState.value.ownerAuthAvailable)
            assertEquals("viewer@example.com", profileVm.uiState.value.currentUser?.email)
        } finally {
            authJob.cancel()
            profileJob.cancel()
        }
    }

    @Test
    fun googleSignIn_cancellation_resetsLoadingWithoutShowingError() = runTest(testDispatcher) {
        val fakeRepo = FakeAuthRepository(
            initialUser = null,
            nextSignInResult = AuthSignInResult.Cancelled,
        )
        val authVm = AuthViewModel(fakeRepo)
        val job = launch { authVm.uiState.collect() }
        advanceUntilIdle()

        authVm.signInWithGoogle(context)
        advanceUntilIdle()

        assertFalse(authVm.uiState.value.isLoading)
        assertFalse(authVm.uiState.value.isSignedIn)
        assertNull(authVm.uiState.value.errorMessage)
        assertNull(authVm.uiState.value.statusMessage)

        job.cancel()
    }

    @Test
    fun googleSignIn_errors_surfaceFriendlyMessageAndKeepGuestMode() = runTest(testDispatcher) {
        val fakeRepo = FakeAuthRepository(
            initialUser = null,
            nextSignInResult = AuthSignInResult.Error(
                "Network error while signing in. Check your internet connection and try again.",
            ),
        )
        val authVm = AuthViewModel(fakeRepo)
        val job = launch { authVm.uiState.collect() }
        advanceUntilIdle()

        authVm.signInWithGoogle(context)
        advanceUntilIdle()

        assertFalse(authVm.uiState.value.isLoading)
        assertFalse(authVm.uiState.value.isSignedIn)
        assertTrue(authVm.uiState.value.errorMessage.orEmpty().contains("Network error"))

        authVm.clearMessages()
        advanceUntilIdle()
        assertNull(authVm.uiState.value.errorMessage)

        job.cancel()
    }

    @Test
    fun signOut_returnsToGuestModeAndPreservesLocalRoomData() = runBlocking {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        val user = AuthUserSummary(
            uid = "uid_456",
            displayName = "Test Viewer",
            email = "test@example.com",
            photoUrl = "",
        )
        val fakeRepo = FakeAuthRepository(initialUser = user)
        val userDataRepo = UserDataRepository(
            profileDao = database.profileDao(),
            myListDao = database.myListDao(),
            watchHistoryDao = database.watchHistoryDao(),
        )
        userDataRepo.ensureDefaultProfile()
        userDataRepo.toggleMyList(
            CatalogItem(contentId = "keep_after_logout", title = "Keep Me"),
            UserDataRepository.DEFAULT_PROFILE_ID,
        )

        val authVm = AuthViewModel(fakeRepo)
        val profileVm = createProfileViewModel(userDataRepo, fakeRepo.currentUser)
        val authJob = launch { authVm.uiState.collect() }
        val profileJob = launch { profileVm.uiState.collect() }
        try {
            withTimeout(5_000L) {
                profileVm.uiState.first { !it.isLoading && it.ownerAuthAvailable }
            }

            assertTrue(authVm.uiState.value.isSignedIn)
            assertTrue(profileVm.uiState.value.ownerAuthAvailable)

            authVm.signOut()
            withTimeout(5_000L) { authVm.uiState.first { !it.isSignedIn && !it.isLoading } }
            withTimeout(5_000L) { profileVm.uiState.first { !it.ownerAuthAvailable } }

            assertEquals(1, fakeRepo.signOutCalls)
            assertFalse(authVm.uiState.value.isSignedIn)
            assertNull(authVm.uiState.value.currentUser)
            assertFalse(profileVm.uiState.value.ownerAuthAvailable)
            assertTrue(authVm.uiState.value.statusMessage.orEmpty().contains("Guest Mode"))
            // Local Room library must remain completely intact after logout
            assertTrue(userDataRepo.myListIds.first().contains("keep_after_logout"))
        } finally {
            authJob.cancel()
            profileJob.cancel()
        }
    }

    @Test
    fun sessionRestoration_persistedUserRestoredImmediatelyOnStartup() = runTest(testDispatcher) {
        val persistedUser = AuthUserSummary(
            uid = "restored_uid",
            displayName = "Restored Viewer",
            email = "restored@example.com",
            photoUrl = "",
        )
        val fakeRepo = FakeAuthRepository(initialUser = persistedUser)
        val userDataRepo = UserDataRepository(
            profileDao = database.profileDao(),
            myListDao = database.myListDao(),
            watchHistoryDao = database.watchHistoryDao(),
        )
        userDataRepo.ensureDefaultProfile()

        val authVm = AuthViewModel(fakeRepo)
        val profileVm = createProfileViewModel(userDataRepo, fakeRepo.currentUser)

        assertTrue(authVm.uiState.value.isSignedIn)
        assertEquals(persistedUser, authVm.uiState.value.currentUser)
        assertTrue(profileVm.uiState.value.ownerAuthAvailable)
        assertEquals(persistedUser, profileVm.uiState.value.currentUser)
    }

    @Test
    fun authErrorMapper_mapsCredentialAndNetworkErrorsSafely() {
        assertEquals(
            AuthSignInResult.Cancelled,
            AuthErrorMapper.map(GetCredentialCancellationException("dismissed")),
        )
        val noCred = AuthErrorMapper.map(NoCredentialException("none"))
        assertTrue(noCred is AuthSignInResult.Error && noCred.message.contains("Google account"))

        val network = AuthErrorMapper.map(FirebaseNetworkException("offline"))
        assertTrue(network is AuthSignInResult.Error && network.message.contains("Network error"))

        val credErr = AuthErrorMapper.map(GetCredentialUnknownException("provider error"))
        assertTrue(credErr is AuthSignInResult.Error && credErr.message.isNotBlank())
    }

    @Test
    fun findActivity_unwrapsNestedContextWrappersSafely() {
        val activity = Robolectric.buildActivity(Activity::class.java).create().get()
        val wrapped = ContextWrapper(ContextWrapper(activity))
        assertEquals(activity, wrapped.findActivity())
        assertNull((null as Context?).findActivity())
    }

    @Test
    fun appContainer_stopCleansUpInitializedAuthRepositoryWithoutCrash() {
        val container = AppContainer(context)
        try {
            // Force lazy initialization and verify teardown does not throw
            val repo = container.authRepository
            assertNotNull(repo)
        } finally {
            container.stop()
            container.stop()
        }
        assertFalse(container.isScopeActive)
    }

    @Test
    fun googleServicesConfig_matchesProjectAndPackageWithNoProhibitedAuthCalls() {
        val gsFile = File("google-services.json").takeIf { it.exists() }
            ?: File("app/google-services.json")
        assertTrue("app/google-services.json must exist", gsFile.exists())
        val json = gsFile.readText()
        assertTrue(json.contains("\"project_id\": \"ms-masih-play\""))
        assertTrue(json.contains("\"package_name\": \"com.aistudio.msmasihott.kqzmtp\""))
        assertTrue(json.contains("\"client_type\": 3"))
        assertFalse("Must never contain private keys", json.contains("private_key"))
    }

    private fun createProfileViewModel(
        userDataRepo: UserDataRepository,
        authUserFlow: StateFlow<AuthUserSummary?>,
    ): ProfileViewModel {
        val notificationRepo = NotificationRepository(
            notificationDao = database.notificationDao(),
            preferencesDao = database.notificationPreferencesDao(),
            catalogSeenStateDao = database.catalogSeenStateDao(),
            profileDao = database.profileDao(),
            myListDao = database.myListDao(),
            reminderDao = database.comingSoonReminderDao(),
        )
        return ProfileViewModel(
            contentRepository = FakeContentRepository,
            userDataRepository = userDataRepo,
            notificationRepository = notificationRepo,
            preferences = AppPreferences(context),
            authUserFlow = authUserFlow,
        )
    }

    private class FakeAuthRepository(
        initialUser: AuthUserSummary? = null,
        private val nextSignInResult: AuthSignInResult = AuthSignInResult.Cancelled,
    ) : AuthRepository {
        private val _currentUser = MutableStateFlow(initialUser)
        override val currentUser: StateFlow<AuthUserSummary?> = _currentUser
        override val isConfigured: Boolean = true
        var signOutCalls = 0
        var stopCalls = 0

        override suspend fun signInWithGoogle(activityContext: Context): AuthSignInResult {
            if (nextSignInResult is AuthSignInResult.Success) {
                _currentUser.value = nextSignInResult.user
            }
            return nextSignInResult
        }

        override suspend fun signOut(): Result<Unit> {
            signOutCalls++
            _currentUser.value = null
            return Result.success(Unit)
        }

        override fun stop() {
            stopCalls++
        }
    }

    private object FakeContentRepository : ContentRepository {
        override val items: StateFlow<List<CatalogItem>> = MutableStateFlow(emptyList())
        override val backendState: StateFlow<BackendState> = MutableStateFlow(BackendState.LocalPreview(0, "Test"))
        override val configStatus: AppConfigStatus = AppConfigStatus(
            hasGoogleServicesApp = true,
            hasNamedDatabaseId = false,
            activeCollection = "content",
        )
        override fun startListening() = Unit
        override fun refresh() = Unit
        override fun stopListening() = Unit
        override fun findById(contentId: String): CatalogItem? = null
        override fun episodesForSeries(seriesId: String): List<CatalogItem> = emptyList()
    }
}
