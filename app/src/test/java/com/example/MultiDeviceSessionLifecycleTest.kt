package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.auth.AuthRepository
import com.example.data.auth.AuthSignInResult
import com.example.data.auth.SessionLifecycleCoordinator
import com.example.data.local.AppPreferences
import com.example.data.local.OttDatabase
import com.example.data.remote.FirestoreOperationType
import com.example.data.remote.handleFirestoreError
import com.example.data.repository.LocalDeviceSessionRepository
import com.example.domain.model.AccountSessionBinding
import com.example.domain.model.AuthUserSummary
import com.example.domain.model.DeviceLimitStatus
import com.example.domain.model.DeviceManagementSnapshot
import com.example.domain.model.DevicePlatform
import com.example.domain.model.DeviceRegistrationSource
import com.example.domain.model.DeviceSession
import com.example.domain.model.DeviceStatus
import com.example.domain.model.MultiDeviceSessionPolicy
import com.example.domain.model.RemoteDeviceRegistryGateway
import com.example.domain.model.SessionAccountTransition
import com.example.domain.model.SessionRevocationEvent
import com.example.domain.model.SessionRevocationReason
import com.example.domain.model.UnconnectedRemoteDeviceRegistryGateway
import com.example.ui.screens.ManageDevicesScreen
import com.example.ui.theme.MsMasihOttTheme
import com.example.ui.tv.screens.TvManageDevicesScreen
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w1280dp-h720dp-land")
class MultiDeviceSessionLifecycleTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var context: Context
    private lateinit var db: OttDatabase
    private lateinit var prefs: AppPreferences
    private var nowEpochMs: Long = 1_760_000_000_000L

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, OttDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        prefs = AppPreferences(context)
        nowEpochMs = 1_760_000_000_000L
    }

    @After
    fun tearDown() {
        db.close()
    }

    private class TestAuthRepository(
        initialUser: AuthUserSummary? = null,
    ) : AuthRepository {
        private val _currentUser = MutableStateFlow(initialUser)
        override val currentUser: StateFlow<AuthUserSummary?> = _currentUser.asStateFlow()
        override val isConfigured: Boolean = true
        var signOutCount: Int = 0

        fun emitUser(user: AuthUserSummary?) {
            _currentUser.value = user
        }

        override suspend fun signInWithGoogle(activityContext: Context): AuthSignInResult =
            AuthSignInResult.Cancelled

        override suspend fun signOut(): Result<Unit> {
            signOutCount++
            _currentUser.value = null
            return Result.success(Unit)
        }

        override fun stop() = Unit
    }

    private class TestRemoteDeviceGateway(
        override val isBackendConfigured: Boolean = true,
        override val isAuthenticated: Boolean = true,
        var remoteDevices: List<DeviceSession> = emptyList(),
        var deviceLimit: Int? = null,
    ) : RemoteDeviceRegistryGateway {
        private val _revocationEvents = MutableStateFlow<SessionRevocationEvent?>(null)
        override val revocationEvents: StateFlow<SessionRevocationEvent?> = _revocationEvents.asStateFlow()
        var refreshCalls: Int = 0
        var signOutAllCalls: Int = 0
        var lastCurrentIdSent: String? = null

        fun emitRevocation(event: SessionRevocationEvent?) {
            _revocationEvents.value = event
        }

        override suspend fun registerDevice(device: DeviceSession): Result<DeviceSession> =
            Result.success(device)

        override suspend fun fetchAccountDevices(): Result<List<DeviceSession>> {
            refreshCalls++
            return Result.success(remoteDevices)
        }

        override suspend fun renameRemoteDevice(deviceId: String, newName: String): Result<Unit> =
            Result.success(Unit)

        override suspend fun removeRemoteDevice(deviceId: String): Result<Unit> {
            remoteDevices = remoteDevices.filterNot { it.deviceId == deviceId }
            return Result.success(Unit)
        }

        override suspend fun signOutRemoteDevice(deviceId: String): Result<Unit> {
            remoteDevices = remoteDevices.filterNot { it.deviceId == deviceId }
            return Result.success(Unit)
        }

        override suspend fun signOutAllOtherDevices(currentDeviceId: String): Result<Int> {
            signOutAllCalls++
            lastCurrentIdSent = currentDeviceId
            val removed = remoteDevices.count { it.deviceId != currentDeviceId }
            remoteDevices = remoteDevices.filter { it.deviceId == currentDeviceId }
            return Result.success(removed)
        }

        override suspend fun fetchConcurrentDeviceLimit(): Int? = deviceLimit

        override fun clearRevocationEvent() {
            _revocationEvents.value = null
        }
    }

    @Test
    fun `policy classifies account transitions and throttles heartbeats accurately`() {
        assertEquals(
            SessionAccountTransition.None,
            MultiDeviceSessionPolicy.classifyAccountTransition(null, "   "),
        )
        assertEquals(
            SessionAccountTransition.GuestToAccount("uid_1"),
            MultiDeviceSessionPolicy.classifyAccountTransition(null, "uid_1"),
        )
        assertEquals(
            SessionAccountTransition.AccountToGuest("uid_1"),
            MultiDeviceSessionPolicy.classifyAccountTransition("uid_1", null),
        )
        assertEquals(
            SessionAccountTransition.AccountSwitch("uid_1", "uid_2"),
            MultiDeviceSessionPolicy.classifyAccountTransition("uid_1", "uid_2"),
        )
        assertEquals(
            SessionAccountTransition.None,
            MultiDeviceSessionPolicy.classifyAccountTransition("uid_1", "uid_1"),
        )

        val interval = MultiDeviceSessionPolicy.DEFAULT_HEARTBEAT_INTERVAL_MS
        assertTrue(MultiDeviceSessionPolicy.shouldSendHeartbeat(0L, nowEpochMs, interval))
        assertFalse(MultiDeviceSessionPolicy.shouldSendHeartbeat(nowEpochMs - interval + 1L, nowEpochMs, interval))
        assertTrue(MultiDeviceSessionPolicy.shouldSendHeartbeat(nowEpochMs - interval, nowEpochMs, interval))
        assertFalse(MultiDeviceSessionPolicy.shouldSendHeartbeat(nowEpochMs + 1_000L, nowEpochMs, interval))
    }

    @Test
    fun `policy merges local authority with remote devices and evaluates limits honestly`() {
        val localCurrent = DeviceSession(
            deviceId = "inst_local_phone",
            deviceName = "My Phone",
            platform = DevicePlatform.ANDROID_PHONE,
            isCurrentDevice = true,
            lastActiveEpochMs = nowEpochMs,
            isLocalGuestOnly = true,
            deviceModel = "Pixel 9",
            osVersion = "Android 15",
            appVersion = "1.0",
            registeredAtEpochMs = nowEpochMs - 10_000L,
            registrationSource = DeviceRegistrationSource.LOCAL_INSTALLATION,
            status = DeviceStatus.CURRENT_DEVICE,
        )
        val remoteTv = DeviceSession(
            deviceId = "inst_living_tv",
            deviceName = "Living Room TV",
            platform = DevicePlatform.ANDROID_TV,
            isCurrentDevice = true, // Remote must NEVER steal current-device flag
            lastActiveEpochMs = nowEpochMs - 5_000L,
            registrationSource = DeviceRegistrationSource.SERVER_VERIFIED,
            isOnlineVerified = true,
        )
        val merged = MultiDeviceSessionPolicy.mergeSessions(
            localCurrent = localCurrent,
            remoteSessions = listOf(remoteTv),
            currentInstallationId = "inst_local_phone",
            nowEpochMs = nowEpochMs,
        )
        assertEquals(2, merged.size)
        assertEquals("inst_local_phone", merged.first().deviceId)
        assertTrue(merged.first().isCurrentDevice)
        assertFalse(merged.last().isCurrentDevice)
        assertEquals(DeviceStatus.ACTIVE, merged.last().status)

        assertEquals(DeviceLimitStatus.NOT_SPECIFIED, MultiDeviceSessionPolicy.evaluateDeviceLimit(2, null))
        assertEquals(DeviceLimitStatus.WITHIN_LIMIT, MultiDeviceSessionPolicy.evaluateDeviceLimit(1, 3))
        assertEquals(DeviceLimitStatus.AT_LIMIT, MultiDeviceSessionPolicy.evaluateDeviceLimit(3, 3))
        assertEquals(DeviceLimitStatus.OVER_LIMIT, MultiDeviceSessionPolicy.evaluateDeviceLimit(4, 3))
    }

    @Test
    fun `sign out all other devices is blocked when backend is unconnected and works with verified gateway`() = runBlocking {
        val unconnectedRepo = LocalDeviceSessionRepository(
            dao = db.registeredDeviceDao(),
            installationIdProvider = { "inst_current" },
            remoteGateway = UnconnectedRemoteDeviceRegistryGateway(),
            clock = { nowEpochMs },
            scope = TestScope(UnconfinedTestDispatcher()),
        )
        unconnectedRepo.ensureCurrentDeviceRegistered()
        assertFalse(unconnectedRepo.snapshot.value.canSignOutOtherDevices)
        assertTrue(unconnectedRepo.signOutAllOtherDevices().isFailure)

        val gateway = TestRemoteDeviceGateway(
            remoteDevices = listOf(
                DeviceSession(
                    deviceId = "inst_current",
                    deviceName = "Current Phone",
                    platform = DevicePlatform.ANDROID_PHONE,
                    isCurrentDevice = true,
                    lastActiveEpochMs = nowEpochMs,
                    registrationSource = DeviceRegistrationSource.SERVER_VERIFIED,
                ),
                DeviceSession(
                    deviceId = "inst_tv_1",
                    deviceName = "Bedroom TV",
                    platform = DevicePlatform.ANDROID_TV,
                    isCurrentDevice = false,
                    lastActiveEpochMs = nowEpochMs - 2_000L,
                    registrationSource = DeviceRegistrationSource.SERVER_VERIFIED,
                ),
                DeviceSession(
                    deviceId = "inst_tab_1",
                    deviceName = "Tablet",
                    platform = DevicePlatform.ANDROID_TABLET,
                    isCurrentDevice = false,
                    lastActiveEpochMs = nowEpochMs - 4_000L,
                    registrationSource = DeviceRegistrationSource.SERVER_VERIFIED,
                ),
            ),
            deviceLimit = 4,
        )
        val connectedRepo = LocalDeviceSessionRepository(
            dao = db.registeredDeviceDao(),
            installationIdProvider = { "inst_current" },
            remoteGateway = gateway,
            clock = { nowEpochMs },
            scope = TestScope(UnconfinedTestDispatcher()),
        )
        connectedRepo.bindAccount("uid_owner")
        connectedRepo.refreshSessions()
        assertEquals(3, connectedRepo.snapshot.value.sessions.size)
        assertEquals(2, connectedRepo.snapshot.value.verifiedRemoteDeviceCount)
        assertTrue(connectedRepo.snapshot.value.canSignOutOtherDevices)
        assertEquals(DeviceLimitStatus.WITHIN_LIMIT, connectedRepo.snapshot.value.limitStatus)

        val result = connectedRepo.signOutAllOtherDevices()
        assertTrue(result.isSuccess)
        assertEquals(2, result.getOrNull())
        assertEquals(1, gateway.signOutAllCalls)
        assertEquals("inst_current", gateway.lastCurrentIdSent)
        assertEquals(1, connectedRepo.snapshot.value.sessions.size)
        assertTrue(connectedRepo.snapshot.value.sessions.first().isCurrentDevice)
        assertFalse(connectedRepo.snapshot.value.canSignOutOtherDevices)
    }

    @Test
    fun `coordinator clears remote cache on account switch and sign out while preserving local guest record`() = runBlocking {
        val gateway = TestRemoteDeviceGateway(
            remoteDevices = listOf(
                DeviceSession(
                    deviceId = "inst_remote_a",
                    deviceName = "Account A TV",
                    platform = DevicePlatform.ANDROID_TV,
                    isCurrentDevice = false,
                    lastActiveEpochMs = nowEpochMs - 1_000L,
                    registrationSource = DeviceRegistrationSource.SERVER_VERIFIED,
                ),
            ),
        )
        val repo = LocalDeviceSessionRepository(
            dao = db.registeredDeviceDao(),
            installationIdProvider = { "inst_local_current" },
            remoteGateway = gateway,
            clock = { nowEpochMs },
            scope = TestScope(UnconfinedTestDispatcher()),
        )
        val authRepo = TestAuthRepository()
        var storedUid: String? = null
        var lastSync = 0L
        val coordinator = SessionLifecycleCoordinator(
            authRepository = authRepo,
            deviceSessionRepository = repo,
            readLastBoundAccountUid = { storedUid },
            writeLastBoundAccountUid = { storedUid = it },
            readLastSessionSyncEpochMs = { lastSync },
            writeLastSessionSyncEpochMs = { lastSync = it },
            clearAccountSessionMetadata = {
                storedUid = null
                lastSync = 0L
            },
            clock = { nowEpochMs },
        )

        repo.ensureCurrentDeviceRegistered()
        val installId = prefs.getOrCreateInstallationId { "inst_local_current" }
        coordinator.handleAccountState("uid_a")
        assertEquals("uid_a", storedUid)
        assertEquals(1, gateway.refreshCalls)
        assertEquals(2, repo.snapshot.value.sessions.size)

        // Switching accounts clears Account A's remote device before binding Account B
        gateway.remoteDevices = emptyList()
        nowEpochMs += 60_000L
        coordinator.handleAccountState("uid_b")
        assertEquals("uid_b", storedUid)
        assertEquals(1, repo.snapshot.value.sessions.size)
        assertEquals("inst_local_current", repo.snapshot.value.sessions.first().deviceId)

        // Sign-out clears metadata & remote cache but preserves installation_id and current device
        coordinator.handleAccountState(null)
        assertNull(storedUid)
        assertEquals(0L, lastSync)
        assertEquals(AccountSessionBinding.Guest, repo.snapshot.value.accountBinding)
        assertEquals(1, repo.snapshot.value.sessions.size)
        assertEquals("inst_local_current", repo.snapshot.value.sessions.first().deviceId)
        assertEquals(installId, prefs.getOrCreateInstallationId { "should_not_replace" })
    }

    @Test
    fun `coordinator handles remote revocation matching current installation and ignores unrelated device`() = runBlocking {
        val gateway = TestRemoteDeviceGateway(
            remoteDevices = listOf(
                DeviceSession(
                    deviceId = "inst_other",
                    deviceName = "Other TV",
                    platform = DevicePlatform.ANDROID_TV,
                    isCurrentDevice = false,
                    lastActiveEpochMs = nowEpochMs - 5_000L,
                    registrationSource = DeviceRegistrationSource.SERVER_VERIFIED,
                ),
            ),
        )
        val repo = LocalDeviceSessionRepository(
            dao = db.registeredDeviceDao(),
            installationIdProvider = { "inst_this" },
            remoteGateway = gateway,
            clock = { nowEpochMs },
            scope = TestScope(UnconfinedTestDispatcher()),
        )
        val authRepo = TestAuthRepository(
            initialUser = AuthUserSummary(uid = "uid_1", displayName = "Viewer", email = "v@example.com", photoUrl = ""),
        )
        var cleared = false
        val coordinator = SessionLifecycleCoordinator(
            authRepository = authRepo,
            deviceSessionRepository = repo,
            readLastBoundAccountUid = { "uid_1" },
            writeLastBoundAccountUid = {},
            readLastSessionSyncEpochMs = { nowEpochMs },
            writeLastSessionSyncEpochMs = {},
            clearAccountSessionMetadata = { cleared = true },
            clock = { nowEpochMs },
        )
        repo.ensureCurrentDeviceRegistered()
        repo.bindAccount("uid_1")
        repo.refreshSessions()

        // Unrelated device revocation must not sign out this installation
        coordinator.handleRemoteRevocation(
            SessionRevocationEvent(
                targetDeviceId = "inst_other",
                accountUid = "uid_1",
                reason = SessionRevocationReason.REMOTE_SIGN_OUT,
            ),
        )
        assertEquals(0, authRepo.signOutCount)
        assertNull(coordinator.revocationNotice.value)

        // Matching revocation signs out, clears remote cache, and publishes one-shot notice
        coordinator.handleRemoteRevocation(
            SessionRevocationEvent(
                targetDeviceId = "inst_this",
                accountUid = "uid_1",
                reason = SessionRevocationReason.SIGN_OUT_OTHER_DEVICES,
            ),
        )
        assertEquals(1, authRepo.signOutCount)
        assertTrue(cleared)
        assertEquals(SessionRevocationReason.SIGN_OUT_OTHER_DEVICES.userMessage, coordinator.revocationNotice.value)
        assertEquals(1, repo.snapshot.value.sessions.size)
        assertEquals("inst_this", repo.snapshot.value.sessions.first().deviceId)
        coordinator.consumeRevocationNotice()
        assertNull(coordinator.revocationNotice.value)
    }

    @Test
    fun `handleFirestoreError redacts PII and account identifiers while recording auth state`() {
        val raw = handleFirestoreError(
            exception = IllegalStateException("Test failure"),
            operationType = FirestoreOperationType.LIST,
            path = "published_content",
            authUser = AuthUserSummary(uid = "uid_injected", displayName = "Test User", email = "t@example.com", photoUrl = ""),
        )
        val parsed = JSONObject(raw)
        val authInfo = parsed.getJSONObject("authInfo")
        assertTrue(authInfo.getBoolean("isAuthenticated"))
        assertFalse(authInfo.has("userId"))
        assertFalse(authInfo.has("email"))
        assertFalse(authInfo.has("displayName"))
        assertFalse(raw.contains("uid_injected"))
        assertFalse(raw.contains("t@example.com"))
        assertFalse(raw.contains("Test User"))
    }

    @Test
    fun `mobile and tv screens hide bulk sign out in guest mode and show confirmation when verified`() {
        val guestSnapshot = DeviceManagementSnapshot(
            sessions = listOf(
                DeviceSession(
                    deviceId = "inst_current",
                    deviceName = "My Phone",
                    platform = DevicePlatform.ANDROID_PHONE,
                    isCurrentDevice = true,
                    lastActiveEpochMs = nowEpochMs,
                    isLocalGuestOnly = true,
                    registrationSource = DeviceRegistrationSource.LOCAL_INSTALLATION,
                    status = DeviceStatus.CURRENT_DEVICE,
                ),
            ),
            isCloudSynced = false,
            statusNote = LocalDeviceSessionRepository.LOCAL_ONLY_STATUS_NOTE,
            isRemoteAuthAvailable = false,
            currentInstallationId = "inst_current",
            accountBinding = AccountSessionBinding.Guest,
        )

        var mobileSignOutOthers = 0
        composeRule.setContent {
            MsMasihOttTheme {
                ManageDevicesScreen(
                    snapshot = guestSnapshot,
                    onRefresh = {},
                    onRemoveDevice = {},
                    onSignOutOtherDevices = { mobileSignOutOthers++ },
                    onOpenTvActivationPreview = {},
                    onOpenSetupStatus = {},
                )
            }
        }
        composeRule.onNodeWithTag("manage_devices_scope_badge").assertIsDisplayed()
        composeRule.onNodeWithTag("manage_devices_signout_others_button").assertDoesNotExist()
        assertEquals(0, mobileSignOutOthers)
    }

    @Test
    fun `tv manage devices shows sign out other devices only when verified and triggers after confirm`() {
        val verifiedSnapshot = DeviceManagementSnapshot(
            sessions = listOf(
                DeviceSession(
                    deviceId = "inst_tv_main",
                    deviceName = "Living Room TV",
                    platform = DevicePlatform.ANDROID_TV,
                    isCurrentDevice = true,
                    lastActiveEpochMs = nowEpochMs,
                    registrationSource = DeviceRegistrationSource.SERVER_VERIFIED,
                    status = DeviceStatus.CURRENT_DEVICE,
                ),
                DeviceSession(
                    deviceId = "inst_phone_other",
                    deviceName = "Pixel Phone",
                    platform = DevicePlatform.ANDROID_PHONE,
                    isCurrentDevice = false,
                    lastActiveEpochMs = nowEpochMs - 10_000L,
                    registrationSource = DeviceRegistrationSource.SERVER_VERIFIED,
                    status = DeviceStatus.LAST_ACTIVE,
                ),
            ),
            isCloudSynced = true,
            statusNote = LocalDeviceSessionRepository.CLOUD_CONNECTED_STATUS_NOTE,
            isRemoteAuthAvailable = true,
            currentInstallationId = "inst_tv_main",
            accountBinding = AccountSessionBinding.Authenticated("uid_1", nowEpochMs),
        )

        var tvSignOutOthers = 0
        composeRule.setContent {
            MsMasihOttTheme {
                TvManageDevicesScreen(
                    snapshot = verifiedSnapshot,
                    onBack = {},
                    onRefresh = {},
                    onRenameDevice = { _, _ -> },
                    onSignOutOtherDevices = { tvSignOutOthers++ },
                )
            }
        }
        composeRule.onNodeWithTag("tv_devices_signout_others_button").performScrollTo().assertIsDisplayed().performClick()
        composeRule.onNodeWithTag("tv_confirm_signout_others_button").assertIsDisplayed().performClick()
        assertEquals(1, tvSignOutOthers)
    }

    @Test
    fun `mobile manage devices triggers sign out other devices after confirmation when verified`() {
        val verifiedSnapshot = DeviceManagementSnapshot(
            sessions = listOf(
                DeviceSession(
                    deviceId = "inst_phone_main",
                    deviceName = "Main Phone",
                    platform = DevicePlatform.ANDROID_PHONE,
                    isCurrentDevice = true,
                    lastActiveEpochMs = nowEpochMs,
                    registrationSource = DeviceRegistrationSource.SERVER_VERIFIED,
                    status = DeviceStatus.CURRENT_DEVICE,
                ),
                DeviceSession(
                    deviceId = "inst_tv_other",
                    deviceName = "Guest TV",
                    platform = DevicePlatform.ANDROID_TV,
                    isCurrentDevice = false,
                    lastActiveEpochMs = nowEpochMs - 15_000L,
                    registrationSource = DeviceRegistrationSource.SERVER_VERIFIED,
                    status = DeviceStatus.LAST_ACTIVE,
                ),
            ),
            isCloudSynced = true,
            statusNote = LocalDeviceSessionRepository.CLOUD_CONNECTED_STATUS_NOTE,
            isRemoteAuthAvailable = true,
            currentInstallationId = "inst_phone_main",
            accountBinding = AccountSessionBinding.Authenticated("uid_1", nowEpochMs),
        )

        var mobileSignOutOthers = 0
        composeRule.setContent {
            MsMasihOttTheme {
                ManageDevicesScreen(
                    snapshot = verifiedSnapshot,
                    onRefresh = {},
                    onRemoveDevice = {},
                    onSignOutOtherDevices = { mobileSignOutOthers++ },
                    onOpenTvActivationPreview = {},
                    onOpenSetupStatus = {},
                )
            }
        }
        composeRule.onNodeWithTag("manage_devices_signout_others_button").performScrollTo().assertIsDisplayed().performClick()
        composeRule.onNodeWithTag("confirm_signout_others_button").assertIsDisplayed().performClick()
        assertEquals(1, mobileSignOutOthers)
    }
}
