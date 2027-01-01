package com.example

import android.content.Context
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.AppPreferences
import com.example.data.local.DownloadEntity
import com.example.data.local.LocalCatalogSeeder
import com.example.data.local.MyListEntity
import com.example.data.local.OttDatabase
import com.example.data.local.RegisteredDeviceEntity
import com.example.data.local.WatchHistoryEntity
import com.example.data.remote.CatalogSyncPolicy
import com.example.data.remote.FirebaseSchemaAdapter
import com.example.data.remote.FirestoreOperationType
import com.example.data.remote.handleFirestoreError
import com.example.data.repository.LocalDeviceSessionRepository
import com.example.data.repository.UserDataRepository
import com.example.di.AppContainer
import com.example.domain.model.AuthUserSummary
import com.example.domain.model.ContentCategory
import com.example.domain.model.DeviceRegistrationSource
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class Phase0PreBackendCleanupTest {

    // ------------------------------------------------------------------
    // 1. AppContainer Catalog Sync wiring & disabled backend flags
    // ------------------------------------------------------------------

    @Test
    fun appContainer_wiresCatalogSyncDependencies_whileKeepingCloudDisabled() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val container = AppContainer(context)
        try {
            assertFalse(container.contentRepository.configStatus.firestoreSyncEnabled)
            assertFalse(container.notificationRepository.isRemotePushConfigured)
            assertEquals(12L * 60L * 60L * 1000L, CatalogSyncPolicy.DEFAULT_SYNC_TTL_MILLIS)

            // Verify private firebaseRepository field receives catalogDao, watermark callbacks, and 12h TTL
            val firebaseRepoField = AppContainer::class.java.getDeclaredField("firebaseRepository\$delegate").apply {
                isAccessible = true
            }
            val lazyRepo = firebaseRepoField.get(container) as Lazy<*>
            val firebaseRepo = lazyRepo.value!!

            val daoField = firebaseRepo.javaClass.getDeclaredField("catalogDao").apply { isAccessible = true }
            val ttlField = firebaseRepo.javaClass.getDeclaredField("syncTtlMillis").apply { isAccessible = true }
            val enabledField = firebaseRepo.javaClass.getDeclaredField("firestoreEnabled").apply { isAccessible = true }
            val getSyncField = firebaseRepo.javaClass.getDeclaredField("getLastSyncMillis").apply { isAccessible = true }
            val setSyncField = firebaseRepo.javaClass.getDeclaredField("setLastSyncMillis").apply { isAccessible = true }

            assertNotNull(daoField.get(firebaseRepo))
            assertEquals(CatalogSyncPolicy.DEFAULT_SYNC_TTL_MILLIS, ttlField.getLong(firebaseRepo))
            assertFalse(enabledField.getBoolean(firebaseRepo))

            val prefs = container.preferences
            runBlocking {
                prefs.setLastCatalogSyncMillis(1_760_000_000_000L)
                @Suppress("UNCHECKED_CAST")
                val getter = getSyncField.get(firebaseRepo) as (suspend () -> Long)
                @Suppress("UNCHECKED_CAST")
                val setter = setSyncField.get(firebaseRepo) as (suspend (Long) -> Unit)
                assertEquals(1_760_000_000_000L, getter())
                setter(1_760_050_000_000L)
                assertEquals(1_760_050_000_000L, prefs.getLastCatalogSyncMillis())
            }
        } finally {
            container.stop()
        }
    }

    // ------------------------------------------------------------------
    // 2. Strict Masih-only validation in FirebaseSchemaAdapter
    // ------------------------------------------------------------------

    @Test
    fun contentCategory_fromRawStrictOrNull_rejectsBlankAndUnknownIds() {
        assertNull(ContentCategory.fromRawStrictOrNull(null))
        assertNull(ContentCategory.fromRawStrictOrNull(""))
        assertNull(ContentCategory.fromRawStrictOrNull("   "))
        assertNull(ContentCategory.fromRawStrictOrNull("bollywood_movies"))
        assertNull(ContentCategory.fromRawStrictOrNull("movie"))
        assertNull(ContentCategory.fromRawStrictOrNull("general_entertainment"))

        assertEquals(ContentCategory.CHRISTIAN_MOVIES, ContentCategory.fromRawStrictOrNull("christian_movies"))
        assertEquals(ContentCategory.AI_BIBLE_SERIES, ContentCategory.fromRawStrictOrNull(" AI_BIBLE_SERIES "))
        assertEquals(ContentCategory.MASIH_MUSIC, ContentCategory.fromRawStrictOrNull("masih_music"))
        assertEquals(ContentCategory.ANIMATED_STORIES, ContentCategory.fromRawStrictOrNull("3d_animated_stories"))
    }

    @Test
    fun firebaseSchemaAdapter_rejectsInvalidCategoryMissingStatusOrUnapprovedReview() {
        val validBase = mapOf<String, Any?>(
            "title" to "Grace Rising",
            "category" to "christian_movies",
            "contentType" to "movie",
            "publishStatus" to "published",
            "contentReviewStatus" to "approved_christian",
        )
        val accepted = FirebaseSchemaAdapter.mapCatalogDataOrNull("doc_ok", validBase)
        assertNotNull(accepted)
        assertEquals(ContentCategory.CHRISTIAN_MOVIES, accepted!!.category)
        assertEquals("published", accepted.publishStatus)

        // Blank or unknown categories never default to CHRISTIAN_MOVIES
        assertNull(FirebaseSchemaAdapter.mapCatalogDataOrNull("doc_blank_cat", validBase + ("category" to "")))
        assertNull(FirebaseSchemaAdapter.mapCatalogDataOrNull("doc_bad_cat", validBase + ("category" to "comedy_film")))
        assertNull(FirebaseSchemaAdapter.mapCatalogDataOrNull("doc_no_cat", validBase - "category"))

        // Missing or non-published publishStatus is rejected
        assertNull(FirebaseSchemaAdapter.mapCatalogDataOrNull("doc_no_status", validBase - "publishStatus"))
        assertNull(FirebaseSchemaAdapter.mapCatalogDataOrNull("doc_draft", validBase + ("publishStatus" to "draft")))
        assertNull(FirebaseSchemaAdapter.mapCatalogDataOrNull("doc_live", validBase + ("publishStatus" to "live")))

        // Missing or unapproved Masih/Christian review status is rejected
        assertNull(FirebaseSchemaAdapter.mapCatalogDataOrNull("doc_no_review", validBase - "contentReviewStatus"))
        assertNull(FirebaseSchemaAdapter.mapCatalogDataOrNull("doc_pending", validBase + ("contentReviewStatus" to "pending")))
        assertNull(FirebaseSchemaAdapter.mapCatalogDataOrNull("doc_rejected", validBase + ("contentReviewStatus" to "rejected")))
    }

    @Test
    fun localCatalogSeeder_preservesValidLocalSeededContent() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, OttDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            LocalCatalogSeeder.seedIfEmpty(db.catalogDao())
            val seeded = db.catalogDao().getAll()
            assertTrue(seeded.isNotEmpty())
            assertTrue(seeded.all { ContentCategory.fromRawStrictOrNull(it.categoryId) != null })
        } finally {
            db.close()
        }
    }

    // ------------------------------------------------------------------
    // 3. Device sign-out safety & current-device registration reset
    // ------------------------------------------------------------------

    @Test
    fun clearRemoteSessionCache_resetsCurrentDeviceToLocalAndPreservesGuestData() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, OttDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val prefs = AppPreferences(context)
            val installId = prefs.getOrCreateInstallationId { "inst_phase0_keep" }
            val profileId = UserDataRepository.DEFAULT_PROFILE_ID

            // Seed Guest Mode records that must never be deleted on sign-out cache cleanup
            db.myListDao().upsert(
                MyListEntity(
                    profileId = profileId,
                    contentId = "keep_mylist",
                    title = "Saved Christian Movie",
                    categoryId = "christian_movies",
                    contentType = "movie",
                    posterUrl = "",
                    thumbnailUrl = "",
                    artistOrCreator = "MS Masih Productions",
                    durationSeconds = 3600L,
                    addedAt = 1000L,
                ),
            )
            db.watchHistoryDao().upsert(
                WatchHistoryEntity(
                    profileId = profileId,
                    contentId = "keep_history",
                    seriesId = null,
                    title = "Watched Story",
                    categoryId = "3d_animated_stories",
                    posterUrl = "",
                    thumbnailUrl = "",
                    positionMs = 120_000L,
                    durationMs = 600_000L,
                    lastWatchedAt = 2000L,
                    completed = false,
                ),
            )
            db.downloadDao().upsert(
                DownloadEntity(
                    profileId = profileId,
                    contentId = "keep_download",
                    title = "Offline Song",
                    categoryId = "masih_music",
                    posterUrl = "",
                    streamUrl = "https://media.example.com/song.mp3",
                    bytesDownloaded = 100L,
                    totalBytes = 100L,
                    status = "completed",
                    isRightsCleared = true,
                    updatedAt = 3000L,
                ),
            )

            // Simulate current device previously promoted to SERVER_VERIFIED + online, plus another remote device
            db.registeredDeviceDao().upsert(
                RegisteredDeviceEntity(
                    deviceId = installId,
                    deviceName = "My Phone",
                    platformId = "android_phone",
                    deviceModel = "Pixel",
                    osVersion = "16",
                    appVersion = "1.0",
                    isCurrentDevice = true,
                    registeredAtEpochMs = 1000L,
                    lastActiveEpochMs = 5000L,
                    registrationSourceId = DeviceRegistrationSource.SERVER_VERIFIED.id,
                    isOnlineVerified = true,
                ),
            )
            db.registeredDeviceDao().upsert(
                RegisteredDeviceEntity(
                    deviceId = "remote_tv_99",
                    deviceName = "Living Room TV",
                    platformId = "android_tv",
                    deviceModel = "TV",
                    osVersion = "14",
                    appVersion = "1.0",
                    isCurrentDevice = false,
                    registeredAtEpochMs = 1000L,
                    lastActiveEpochMs = 5000L,
                    registrationSourceId = DeviceRegistrationSource.SERVER_VERIFIED.id,
                    isOnlineVerified = true,
                ),
            )

            val scope = TestScope(UnconfinedTestDispatcher())
            val repo = LocalDeviceSessionRepository(
                dao = db.registeredDeviceDao(),
                installationIdProvider = { installId },
                scope = scope,
            )

            repo.clearRemoteSessionCache()

            val remaining = db.registeredDeviceDao().getAll()
            assertEquals(1, remaining.size)
            val current = remaining.single()
            assertEquals(installId, current.deviceId)
            assertTrue(current.isCurrentDevice)
            assertEquals(DeviceRegistrationSource.LOCAL_INSTALLATION.id, current.registrationSourceId)
            assertFalse(current.isOnlineVerified)

            // installation_id and all Guest Mode user tables remain untouched
            assertEquals(installId, prefs.getOrCreateInstallationId { "must-not-replace" })
            assertEquals(1, db.myListDao().observeMyListIds(profileId).first().size)
            assertEquals(1, db.watchHistoryDao().observeHistory(profileId).first().size)
            assertEquals(1, db.downloadDao().observeDownloadsForProfile(profileId).first().size)
        } finally {
            db.close()
        }
    }

    // ------------------------------------------------------------------
    // 4. Privacy-safe Firestore error logging
    // ------------------------------------------------------------------

    @Test
    fun handleFirestoreError_stripsEmailDisplayNameAndUserId() {
        val raw = handleFirestoreError(
            exception = IllegalStateException("PERMISSION_DENIED"),
            operationType = FirestoreOperationType.GET,
            path = "content/item_1",
            authUser = AuthUserSummary(
                uid = "secret_uid_abc123",
                displayName = "Hannah Masih",
                email = "hannah@example.com",
                photoUrl = "https://example.com/photo.png",
            ),
        )
        val json = JSONObject(raw)
        val authInfo = json.getJSONObject("authInfo")
        assertTrue(authInfo.getBoolean("isAuthenticated"))
        assertFalse(authInfo.has("userId"))
        assertFalse(authInfo.has("email"))
        assertFalse(authInfo.has("displayName"))
        assertFalse(raw.contains("secret_uid_abc123"))
        assertFalse(raw.contains("Hannah Masih"))
        assertFalse(raw.contains("hannah@example.com"))
    }

    // ------------------------------------------------------------------
    // 5. Room MIGRATION_15_16 preservation check
    // ------------------------------------------------------------------

    @Test
    fun migration15To16_preservesNotificationPreferencesAndAddsDefaults() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "migration_15_16_phase0_test.db"
        context.deleteDatabase(dbName)

        val helper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(dbName)
                .callback(object : SupportSQLiteOpenHelper.Callback(15) {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        db.execSQL(
                            """
                            CREATE TABLE IF NOT EXISTS `notification_preferences` (
                                `profileId` TEXT NOT NULL,
                                `masterEnabled` INTEGER NOT NULL,
                                `newMoviesEnabled` INTEGER NOT NULL,
                                `newSeriesEnabled` INTEGER NOT NULL,
                                `newEpisodesEnabled` INTEGER NOT NULL,
                                `comingSoonEnabled` INTEGER NOT NULL,
                                `myListUpdatesEnabled` INTEGER NOT NULL,
                                `continueWatchingEnabled` INTEGER NOT NULL,
                                `announcementsEnabled` INTEGER NOT NULL,
                                `updatedAtMillis` INTEGER NOT NULL,
                                PRIMARY KEY(`profileId`)
                            )
                            """.trimIndent(),
                        )
                        db.execSQL(
                            """
                            INSERT INTO `notification_preferences` VALUES (
                                'default_main_profile', 1, 1, 0, 1, 1, 0, 1, 1, 1760000000000
                            )
                            """.trimIndent(),
                        )
                    }

                    override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
                })
                .build(),
        )
        try {
            val db = helper.writableDatabase
            OttDatabase.MIGRATION_15_16.migrate(db)
            db.query("SELECT newSeriesEnabled, contentUpdatesEnabled, accountNotificationsEnabled FROM notification_preferences WHERE profileId = 'default_main_profile'").use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals(0, cursor.getInt(0))
                assertEquals(1, cursor.getInt(1))
                assertEquals(1, cursor.getInt(2))
            }
        } finally {
            helper.close()
            context.deleteDatabase(dbName)
        }
    }
}
