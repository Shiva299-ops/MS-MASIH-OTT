package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.AppPreferences
import com.example.data.local.OttDatabase
import com.example.data.local.RegisteredDeviceEntity
import com.example.data.repository.LocalDeviceSessionRepository
import com.example.domain.model.DevicePlatform
import com.example.domain.model.DeviceRegistrationSource
import com.example.domain.model.DeviceSession
import com.example.domain.model.DeviceStatus
import com.example.domain.model.TvMultiDevicePolicy
import com.example.domain.model.UnconnectedRemoteDeviceRegistryGateway
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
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
class MultiDeviceManagementTest {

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

    private fun createRepo(
        installId: String = "inst_test_current",
        platform: DevicePlatform = DevicePlatform.ANDROID_PHONE,
        model: String = "Pixel Test 9",
        osVersion: String = "Android 15 (API 35)",
        appVersion: String = "1.0",
    ): LocalDeviceSessionRepository {
        return LocalDeviceSessionRepository(
            dao = db.registeredDeviceDao(),
            installationIdProvider = { installId },
            currentPlatform = platform,
            currentDeviceModel = model,
            currentOsVersion = osVersion,
            appVersion = appVersion,
            remoteGateway = UnconnectedRemoteDeviceRegistryGateway(),
            clock = { nowEpochMs },
            scope = TestScope(UnconfinedTestDispatcher()),
        )
    }

    @Test
    fun `installation id generator creates unique non-hardware ids and persists across reads`() = runBlocking {
        val id1 = TvMultiDevicePolicy.generateInstallationId()
        val id2 = TvMultiDevicePolicy.generateInstallationId()
        assertTrue(id1.startsWith("inst_"))
        assertNotEquals(id1, id2)

        val storedFirst = prefs.getOrCreateInstallationId { id1 }
        val storedSecond = prefs.getOrCreateInstallationId { id2 }
        assertEquals(storedFirst, storedSecond)
    }

    @Test
    fun `local device registration stores metadata and identifies current device honestly`() = runBlocking {
        val repo = createRepo(
            installId = "inst_phone_01",
            platform = DevicePlatform.ANDROID_PHONE,
            model = "Galaxy S25",
            osVersion = "Android 15 (API 35)",
            appVersion = "1.0",
        )
        repo.ensureCurrentDeviceRegistered()

        val snap = repo.snapshot.value
        assertFalse(snap.isCloudSynced)
        assertFalse(snap.isRemoteAuthAvailable)
        assertNull(snap.maxDevicesLimit)
        assertEquals("inst_phone_01", snap.currentInstallationId)
        assertEquals(1, snap.sessions.size)

        val current = snap.sessions.first()
        assertEquals("inst_phone_01", current.deviceId)
        assertEquals("Galaxy S25", current.deviceName)
        assertEquals("Galaxy S25", current.deviceModel)
        assertEquals(DevicePlatform.ANDROID_PHONE, current.platform)
        assertEquals("Android 15 (API 35)", current.osVersion)
        assertEquals("1.0", current.appVersion)
        assertTrue(current.isCurrentDevice)
        assertTrue(current.isLocalRecord)
        assertEquals(DeviceRegistrationSource.LOCAL_INSTALLATION, current.registrationSource)
        assertEquals(DeviceStatus.CURRENT_DEVICE, current.status)
        assertEquals(nowEpochMs, current.registeredAtEpochMs)
        assertEquals(nowEpochMs, current.lastActiveEpochMs)
    }

    @Test
    fun `renaming current device validates input and survives refresh`() = runBlocking {
        val repo = createRepo(installId = "inst_phone_02", model = "Test Phone")
        repo.ensureCurrentDeviceRegistered()

        assertTrue(repo.renameDevice("inst_phone_02", " ").isFailure)
        assertTrue(repo.renameDevice("inst_phone_02", "A").isFailure)

        val renameResult = repo.renameDevice("inst_phone_02", "  My   Living   Room   Phone  ")
        assertTrue(renameResult.isSuccess)
        assertEquals("My Living Room Phone", repo.snapshot.value.sessions.first().deviceName)

        nowEpochMs += 60_000L
        repo.refreshSessions()
        val afterRefresh = repo.snapshot.value.sessions.first()
        assertEquals("My Living Room Phone", afterRefresh.deviceName)
        assertEquals(nowEpochMs, afterRefresh.lastActiveEpochMs)
    }

    @Test
    fun `current device is protected from removal while secondary local record can be safely removed`() = runBlocking {
        val repo = createRepo(installId = "inst_current_01")
        repo.ensureCurrentDeviceRegistered()

        // Insert a second local record directly via DAO to verify safe removal logic without seeding fake UI data
        db.registeredDeviceDao().upsert(
            RegisteredDeviceEntity(
                deviceId = "inst_old_tv_02",
                deviceName = "Bedroom Google TV",
                platformId = DevicePlatform.GOOGLE_TV.id,
                deviceModel = "Chromecast with Google TV",
                osVersion = "Android 14 (API 34)",
                appVersion = "1.0",
                isCurrentDevice = false,
                registeredAtEpochMs = nowEpochMs - 10_000_000L,
                lastActiveEpochMs = nowEpochMs - 5_000_000L,
                registrationSourceId = DeviceRegistrationSource.LOCAL_INSTALLATION.id,
                isOnlineVerified = false,
            ),
        )
        repo.refreshSessions()
        assertEquals(2, repo.snapshot.value.sessions.size)

        // Current device removal must fail
        val currentRemove = repo.removeDevice("inst_current_01")
        assertTrue(currentRemove.isFailure)
        assertEquals(2, repo.snapshot.value.sessions.size)

        // Secondary local record removal must succeed
        val secondaryRemove = repo.removeDevice("inst_old_tv_02")
        assertTrue(secondaryRemove.isSuccess)
        assertEquals(1, repo.snapshot.value.sessions.size)
        assertEquals("inst_current_01", repo.snapshot.value.sessions.first().deviceId)
    }

    @Test
    fun `verified remote device removal and sign out stay blocked when backend is unconnected`() = runBlocking {
        val repo = createRepo(installId = "inst_current_03")
        repo.ensureCurrentDeviceRegistered()

        db.registeredDeviceDao().upsert(
            RegisteredDeviceEntity(
                deviceId = "srv_tv_99",
                deviceName = "Family Android TV",
                platformId = DevicePlatform.ANDROID_TV.id,
                deviceModel = "Sony Bravia",
                osVersion = "Android 12 (API 31)",
                appVersion = "1.0",
                isCurrentDevice = false,
                registeredAtEpochMs = nowEpochMs - 1_000_000L,
                lastActiveEpochMs = 0L,
                registrationSourceId = DeviceRegistrationSource.SERVER_VERIFIED.id,
                isOnlineVerified = false,
            ),
        )
        repo.refreshSessions()

        val remote = repo.snapshot.value.sessions.first { it.deviceId == "srv_tv_99" }
        assertEquals(DeviceStatus.UNKNOWN, remote.status)
        assertFalse(remote.hasLastActiveTimestamp)
        assertFalse(TvMultiDevicePolicy.canSignOutRemotely(remote, isRemoteAuthAvailable = false))
        assertTrue(TvMultiDevicePolicy.canSignOutRemotely(remote, isRemoteAuthAvailable = true))

        assertTrue(repo.removeDevice("srv_tv_99").isFailure)
        assertTrue(repo.signOutDevice("srv_tv_99").isFailure)
        assertTrue(repo.signOutDevice("inst_current_03").isFailure)
    }

    @Test
    fun `resolveDeviceStatus distinguishes current, verified active, last active, inactive, and unknown`() {
        val now = 100L * 24L * 60L * 60L * 1000L
        val current = DeviceSession("d1", "Phone", DevicePlatform.ANDROID_PHONE, true, 0L, isLocalGuestOnly = true)
        val active = DeviceSession("d2", "TV", DevicePlatform.GOOGLE_TV, false, now - 1_000L, isOnlineVerified = true)
        val lastActive = DeviceSession("d3", "Tablet", DevicePlatform.ANDROID_TABLET, false, now - 60_000L)
        val inactive = DeviceSession("d4", "Old TV", DevicePlatform.ANDROID_TV, false, now - TvMultiDevicePolicy.INACTIVE_THRESHOLD_MS)
        val unknown = DeviceSession("d5", "Web", DevicePlatform.WEB, false, 0L)

        assertEquals(DeviceStatus.CURRENT_DEVICE, TvMultiDevicePolicy.resolveDeviceStatus(current, now))
        assertEquals(DeviceStatus.ACTIVE, TvMultiDevicePolicy.resolveDeviceStatus(active, now))
        assertEquals(DeviceStatus.LAST_ACTIVE, TvMultiDevicePolicy.resolveDeviceStatus(lastActive, now))
        assertEquals(DeviceStatus.INACTIVE, TvMultiDevicePolicy.resolveDeviceStatus(inactive, now))
        assertEquals(DeviceStatus.UNKNOWN, TvMultiDevicePolicy.resolveDeviceStatus(unknown, now))
    }

    @Test
    fun `sanitizeDeviceName and unconnected gateway enforce honest validation and defaults`() = runBlocking {
        assertNull(TvMultiDevicePolicy.sanitizeDeviceName(""))
        assertNull(TvMultiDevicePolicy.sanitizeDeviceName("x"))
        assertEquals("Studio TV", TvMultiDevicePolicy.sanitizeDeviceName("  Studio   TV "))
        val longName = "A".repeat(60)
        assertEquals(TvMultiDevicePolicy.MAX_DEVICE_NAME_LENGTH, TvMultiDevicePolicy.sanitizeDeviceName(longName)?.length)

        val gateway = UnconnectedRemoteDeviceRegistryGateway()
        assertFalse(gateway.isBackendConfigured)
        assertFalse(gateway.isAuthenticated)
        assertNull(gateway.fetchConcurrentDeviceLimit())
        assertTrue(gateway.fetchAccountDevices().isFailure)
        assertTrue(gateway.removeRemoteDevice("d1").isFailure)
        assertTrue(gateway.signOutRemoteDevice("d1").isFailure)
    }

    @Test
    fun `migration 13 to 14 creates registered_devices table cleanly`() {
        val dbName = "test_mig_13_14.db"
        val factory = androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory()
        val config = androidx.sqlite.db.SupportSQLiteOpenHelper.Configuration.builder(context)
            .name(dbName)
            .callback(
                object : androidx.sqlite.db.SupportSQLiteOpenHelper.Callback(13) {
                    override fun onCreate(db: androidx.sqlite.db.SupportSQLiteDatabase) = Unit
                    override fun onUpgrade(db: androidx.sqlite.db.SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
                },
            )
            .build()
        val helper = factory.create(config)
        try {
            val supportDb = helper.writableDatabase
            supportDb.execSQL("DROP TABLE IF EXISTS `registered_devices`")
            OttDatabase.MIGRATION_13_14.migrate(supportDb)
            supportDb.query("SELECT name FROM sqlite_master WHERE type='table' AND name='registered_devices'").use { c ->
                assertTrue(c.moveToFirst())
                assertEquals("registered_devices", c.getString(0))
            }
        } finally {
            helper.close()
            context.deleteDatabase(dbName)
        }
    }
}
