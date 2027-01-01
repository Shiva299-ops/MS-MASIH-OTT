package com.example

import android.content.Context
import android.content.pm.ApplicationInfo
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.AppPreferences
import com.example.data.local.ComingSoonReminderEntity
import com.example.data.local.OttDatabase
import com.example.data.remote.ContentRepository
import com.example.data.repository.NotificationRepository
import com.example.data.repository.UserDataRepository
import com.example.domain.model.AppConfigStatus
import com.example.domain.model.BackendState
import com.example.domain.model.CatalogItem
import com.example.domain.model.ProfileNotificationPreferences
import com.example.domain.model.UrlValidator
import com.example.ui.viewmodel.ProfileViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.first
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
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.xmlpull.v1.XmlPullParser

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class PreBackendHardeningTest {

    private lateinit var context: Context
    private lateinit var db: OttDatabase
    private val testDispatcher = StandardTestDispatcher()
    private val fakeNow = 1_767_000_000_000L

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, OttDatabase::class.java)
            .allowMainThreadQueries()
            .build()
    }

    @After
    fun tearDown() {
        db.close()
        Dispatchers.resetMain()
    }

    // ------------------------------------------------------------------
    // 1. Release Notifications — Single Source of Truth (Room masterEnabled)
    // ------------------------------------------------------------------

    @Test
    fun profileReleaseNotificationsToggle_writesAndReadsRoomMasterEnabled() = kotlinx.coroutines.runBlocking {
        Dispatchers.setMain(kotlinx.coroutines.test.UnconfinedTestDispatcher())
        val cancelledReminders = mutableListOf<String>()
        val notificationRepo = NotificationRepository(
            notificationDao = db.notificationDao(),
            preferencesDao = db.notificationPreferencesDao(),
            catalogSeenStateDao = db.catalogSeenStateDao(),
            profileDao = db.profileDao(),
            myListDao = db.myListDao(),
            reminderDao = db.comingSoonReminderDao(),
            onCancelComingSoon = { _, contentId -> cancelledReminders += contentId },
            clock = { fakeNow },
        )
        val userDataRepo = UserDataRepository(
            profileDao = db.profileDao(),
            myListDao = db.myListDao(),
            watchHistoryDao = db.watchHistoryDao(),
            clock = { fakeNow },
        )
        userDataRepo.ensureDefaultProfile()
        db.comingSoonReminderDao().upsert(
            ComingSoonReminderEntity(
                profileId = UserDataRepository.DEFAULT_PROFILE_ID,
                contentId = "up_1",
                title = "Upcoming Feature",
                expectedReleaseDateMillis = fakeNow + 86_400_000L,
                createdAtMillis = fakeNow,
            ),
        )
        notificationRepo.updatePreferences(
            ProfileNotificationPreferences(
                profileId = UserDataRepository.DEFAULT_PROFILE_ID,
                masterEnabled = true,
                newMoviesEnabled = false,
                comingSoonEnabled = true,
            ),
        )

        val vm = ProfileViewModel(
            contentRepository = FakeContentRepository,
            userDataRepository = userDataRepo,
            notificationRepository = notificationRepo,
            preferences = AppPreferences(context),
        )
        val job = launch { vm.uiState.collect() }

        kotlinx.coroutines.withTimeout(5_000L) {
            vm.uiState.first { !it.isLoading && it.notificationsEnabled }
        }

        // Toggle off from Profile screen -> updates Room masterEnabled & preserves per-category flags
        vm.setNotificationsEnabled(false)
        kotlinx.coroutines.withTimeout(5_000L) {
            vm.uiState.first { !it.notificationsEnabled }
        }

        assertFalse(vm.uiState.value.notificationsEnabled)
        val stored = notificationRepo.getPreferences(UserDataRepository.DEFAULT_PROFILE_ID)
        assertFalse(stored.masterEnabled)
        assertFalse(stored.newMoviesEnabled) // category flag preserved
        assertTrue(stored.comingSoonEnabled) // category flag preserved
        assertTrue(cancelledReminders.contains("up_1"))

        // Updating via NotificationRepository (Notification Settings screen) reflects immediately in ProfileViewModel
        notificationRepo.updatePreferences(stored.copy(masterEnabled = true))
        kotlinx.coroutines.withTimeout(5_000L) {
            vm.uiState.first { it.notificationsEnabled }
        }
        assertTrue(vm.uiState.value.notificationsEnabled)

        // Turn off again and verify a fresh ProfileViewModel restores persisted Room state
        vm.setNotificationsEnabled(false)
        kotlinx.coroutines.withTimeout(5_000L) {
            vm.uiState.first { !it.notificationsEnabled }
        }
        val reopenedVm = ProfileViewModel(
            contentRepository = FakeContentRepository,
            userDataRepository = userDataRepo,
            notificationRepository = notificationRepo,
            preferences = AppPreferences(context),
        )
        val job2 = launch { reopenedVm.uiState.collect() }
        kotlinx.coroutines.withTimeout(5_000L) {
            reopenedVm.uiState.first { !it.isLoading && !it.notificationsEnabled }
        }
        assertFalse(reopenedVm.uiState.value.notificationsEnabled)

        job.cancel()
        job2.cancel()
    }

    // ------------------------------------------------------------------
    // 2. Safe Room Database Migrations (v3 -> v15, no destructive fallback)
    // ------------------------------------------------------------------

    @Test
    fun allMigrations_formContiguousChainFromVersion3To16() {
        val migrations = OttDatabase.ALL_MIGRATIONS.sortedBy { it.startVersion }
        assertEquals(13, migrations.size)
        var expectedStart = 3
        migrations.forEach { m ->
            assertEquals("Expected migration starting at v$expectedStart", expectedStart, m.startVersion)
            assertEquals("Expected single-step migration from v$expectedStart", expectedStart + 1, m.endVersion)
            expectedStart = m.endVersion
        }
        assertEquals(16, expectedStart)
        assertTrue(migrations.contains(OttDatabase.MIGRATION_15_16))
    }

    @Test
    fun fullMigration_3_to_15_validatesRoomSchemaAndPreservesAllUserData() = runTest {
        val dbName = "migration_3_15_test.db"
        context.deleteDatabase(dbName)

        val config = SupportSQLiteOpenHelper.Configuration.builder(context)
            .name(dbName)
            .callback(object : SupportSQLiteOpenHelper.Callback(3) {
                override fun onCreate(db: SupportSQLiteDatabase) {
                    db.execSQL(
                        """
                        CREATE TABLE `user_profiles` (
                            `profileId` TEXT NOT NULL PRIMARY KEY,
                            `name` TEXT NOT NULL,
                            `avatarUri` TEXT NOT NULL,
                            `isKids` INTEGER NOT NULL,
                            `isActive` INTEGER NOT NULL,
                            `createdAt` INTEGER NOT NULL
                        )
                        """.trimIndent(),
                    )
                    db.execSQL(
                        """
                        CREATE TABLE `my_list` (
                            `profileId` TEXT NOT NULL,
                            `contentId` TEXT NOT NULL,
                            `title` TEXT NOT NULL,
                            `categoryId` TEXT NOT NULL,
                            `contentType` TEXT NOT NULL,
                            `posterUrl` TEXT NOT NULL,
                            `thumbnailUrl` TEXT NOT NULL,
                            `artistOrCreator` TEXT NOT NULL,
                            `durationSeconds` INTEGER NOT NULL,
                            `addedAt` INTEGER NOT NULL,
                            PRIMARY KEY(`profileId`, `contentId`)
                        )
                        """.trimIndent(),
                    )
                    db.execSQL(
                        """
                        CREATE TABLE `watch_history` (
                            `profileId` TEXT NOT NULL,
                            `contentId` TEXT NOT NULL,
                            `seriesId` TEXT,
                            `title` TEXT NOT NULL,
                            `categoryId` TEXT NOT NULL,
                            `posterUrl` TEXT NOT NULL,
                            `thumbnailUrl` TEXT NOT NULL,
                            `positionMs` INTEGER NOT NULL,
                            `durationMs` INTEGER NOT NULL,
                            `lastWatchedAt` INTEGER NOT NULL,
                            `completed` INTEGER NOT NULL,
                            PRIMARY KEY(`profileId`, `contentId`)
                        )
                        """.trimIndent(),
                    )
                    db.execSQL(
                        """
                        CREATE TABLE `downloads` (
                            `contentId` TEXT NOT NULL PRIMARY KEY,
                            `title` TEXT NOT NULL,
                            `categoryId` TEXT NOT NULL,
                            `posterUrl` TEXT NOT NULL,
                            `streamUrl` TEXT NOT NULL,
                            `bytesDownloaded` INTEGER NOT NULL,
                            `totalBytes` INTEGER NOT NULL,
                            `status` TEXT NOT NULL,
                            `isRightsCleared` INTEGER NOT NULL,
                            `updatedAt` INTEGER NOT NULL
                        )
                        """.trimIndent(),
                    )
                    db.execSQL(
                        """
                        CREATE TABLE `local_catalog_cache` (
                            `contentId` TEXT NOT NULL PRIMARY KEY,
                            `title` TEXT NOT NULL,
                            `description` TEXT NOT NULL,
                            `categoryId` TEXT NOT NULL,
                            `contentType` TEXT NOT NULL,
                            `language` TEXT NOT NULL,
                            `genre` TEXT NOT NULL,
                            `ageRating` TEXT NOT NULL,
                            `artistOrCreator` TEXT NOT NULL,
                            `releaseYear` INTEGER NOT NULL,
                            `durationSeconds` INTEGER NOT NULL,
                            `seasonNumber` INTEGER,
                            `episodeNumber` INTEGER,
                            `seriesId` TEXT,
                            `collectionTagsCsv` TEXT NOT NULL,
                            `isFeatured` INTEGER NOT NULL,
                            `isTrending` INTEGER NOT NULL,
                            `isUpcoming` INTEGER NOT NULL,
                            `isDownloadable` INTEGER NOT NULL,
                            `isFamilyFriendly` INTEGER NOT NULL,
                            `localBackdropKey` TEXT NOT NULL,
                            `createdAtMillis` INTEGER NOT NULL
                        )
                        """.trimIndent(),
                    )

                    db.execSQL("INSERT INTO user_profiles VALUES ('default_main_profile', 'Jashan', 'avatar:ms_blue', 0, 1, 1000)")
                    db.execSQL("INSERT INTO user_profiles VALUES ('secondary_profile', 'Family Guest', 'avatar:ms_gold', 0, 0, 2000)")
                    db.execSQL("INSERT INTO my_list VALUES ('default_main_profile', 'm_1', 'Light of Dawn', 'christian_movies', 'movie', '', '', 'MS Masih', 6800, 1500)")
                    db.execSQL("INSERT INTO my_list VALUES ('secondary_profile', 'm_2', 'Grace Unbroken', 'christian_movies', 'movie', '', '', 'MS Masih', 5900, 2500)")
                    db.execSQL("INSERT INTO local_catalog_cache VALUES ('ep_1', 'Ep One', '', 'ai_bible_series', 'episode', 'Hindi', 'Biblical', 'U', 'MS Masih', 2026, 2100, 1, 2, 'series_1', '', 0, 0, 0, 1, 1, 'hero', 100)")
                    db.execSQL("INSERT INTO watch_history VALUES ('secondary_profile', 'ep_1', 'series_1', 'Ep One', 'ai_bible_series', '', '', 42000, 2100000, 3500, 0)")
                    db.execSQL("INSERT INTO downloads VALUES ('dl_1', 'Saved Film', 'christian_movies', '', 'https://cdn.example.com/film.mp4', 1000, 1000, 'completed', 1, 4500)")
                }

                override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
            })
            .build()

        val legacyHelper = FrameworkSQLiteOpenHelperFactory().create(config)
        legacyHelper.writableDatabase.close()
        legacyHelper.close()

        // Open directly through Room with ALL_MIGRATIONS (and NO destructive fallback)
        val migratedDb = Room.databaseBuilder(context, OttDatabase::class.java, dbName)
            .addMigrations(*OttDatabase.ALL_MIGRATIONS)
            .allowMainThreadQueries()
            .build()

        try {
            // Triggers Room schema validation + full migration chain 3 -> 15
            val profiles = migratedDb.profileDao().observeProfiles().first()
            assertEquals(1, profiles.size)
            assertEquals("default_main_profile", profiles.first().profileId)
            assertEquals("Jashan", profiles.first().name)
            assertTrue(profiles.first().isPrimary)

            val myList = migratedDb.myListDao().observeMyList(UserDataRepository.DEFAULT_PROFILE_ID).first()
            assertEquals(setOf("m_1", "m_2"), myList.map { it.contentId }.toSet())
            assertTrue(myList.all { it.syncStatus == "local_only" && !it.isDeleted && it.updatedAtMillis > 0L })

            val history = migratedDb.watchHistoryDao().getById(UserDataRepository.DEFAULT_PROFILE_ID, "ep_1")
            assertNotNull(history)
            assertEquals(42_000L, history!!.positionMs)
            assertEquals("episode", history.contentType)
            assertEquals("ep_1", history.episodeId)
            assertEquals(1, history.seasonNumber)
            assertEquals(2, history.episodeNumber)
            assertEquals("local_only", history.syncStatus)

            val downloads = migratedDb.downloadDao().observeDownloadsForProfile(UserDataRepository.DEFAULT_PROFILE_ID).first()
            assertEquals(1, downloads.size)
            assertEquals("dl_1", downloads.first().contentId)

            // Confirm newly added tables exist and are queryable
            assertEquals(0, migratedDb.playbackReportDao().observeCount().first())
            assertEquals(0, migratedDb.supportMessageDao().observeCount().first())
            assertEquals(0, migratedDb.registeredDeviceDao().getAll().size)
        } finally {
            migratedDb.close()
            context.deleteDatabase(dbName)
        }
    }

    @Test
    fun unmigratedDatabaseVersion_throwsInsteadOfSilentlyWipingUserData() {
        val dbName = "unmigrated_v2_test.db"
        context.deleteDatabase(dbName)

        val config = SupportSQLiteOpenHelper.Configuration.builder(context)
            .name(dbName)
            .callback(object : SupportSQLiteOpenHelper.Callback(2) {
                override fun onCreate(db: SupportSQLiteDatabase) {
                    db.execSQL("CREATE TABLE `user_profiles` (`profileId` TEXT NOT NULL PRIMARY KEY, `name` TEXT NOT NULL)")
                    db.execSQL("INSERT INTO `user_profiles` VALUES ('keep_me', 'Protected User')")
                }

                override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
            })
            .build()

        val v2Helper = FrameworkSQLiteOpenHelperFactory().create(config)
        v2Helper.writableDatabase.close()
        v2Helper.close()

        val roomDb = Room.databaseBuilder(context, OttDatabase::class.java, dbName)
            .addMigrations(*OttDatabase.ALL_MIGRATIONS)
            .allowMainThreadQueries()
            .build()

        try {
            try {
                roomDb.openHelper.writableDatabase
                fail("Expected IllegalStateException because no destructive fallback is enabled")
            } catch (_: IllegalStateException) {
                // Expected safe failure
            }
        } finally {
            roomDb.close()
        }

        // Verify original v2 user data is still intact on disk
        val checkHelper = FrameworkSQLiteOpenHelperFactory().create(config)
        try {
            checkHelper.readableDatabase.query("SELECT `name` FROM `user_profiles` WHERE `profileId` = 'keep_me'").use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals("Protected User", cursor.getString(0))
            }
        } finally {
            checkHelper.close()
            context.deleteDatabase(dbName)
        }
    }

    // ------------------------------------------------------------------
    // 3. HTTPS-Only Streaming URL Validation
    // ------------------------------------------------------------------

    @Test
    fun urlValidator_acceptsHttpsStreamsIncludingHlsAndDash_andRejectsHttpOrMalformed() {
        // Valid HTTPS URLs
        assertTrue(UrlValidator.isSafeMediaUrl("https://cdn.msmasihplay.org/movies/light_of_dawn.mp4"))
        assertTrue(UrlValidator.isSafeMediaUrl("https://stream.example.com/hls/master.m3u8?token=abc123"))
        assertTrue(UrlValidator.isSafeMediaUrl("https://stream.example.com:8443/dash/manifest.mpd"))
        assertTrue(UrlValidator.isSafeMediaUrl("  HTTPS://cdn.example.com/video.mp4  "))
        assertTrue(UrlValidator.isSafeImageUrl("https://cdn.example.com/posters/cover.jpg"))

        // Rejected insecure / invalid URLs
        assertFalse(UrlValidator.isSafeMediaUrl("http://cdn.example.com/video.mp4"))
        assertFalse(UrlValidator.isSafeMediaUrl("HTTP://cdn.example.com/hls/master.m3u8"))
        assertFalse(UrlValidator.isSafeMediaUrl("http://cdn.example.com/dash/manifest.mpd"))
        assertFalse(UrlValidator.isSafeImageUrl("http://cdn.example.com/posters/cover.jpg"))
        assertFalse(UrlValidator.isSafeMediaUrl(null))
        assertFalse(UrlValidator.isSafeMediaUrl(""))
        assertFalse(UrlValidator.isSafeMediaUrl("   "))
        assertFalse(UrlValidator.isSafeMediaUrl("https://"))
        assertFalse(UrlValidator.isSafeMediaUrl("https://bad host/video.m3u8"))
        assertFalse(UrlValidator.isSafeMediaUrl("https://example.com/[bad]"))
        assertFalse(UrlValidator.isSafeMediaUrl("file:///sdcard/movie.mp4"))
        assertFalse(UrlValidator.isSafeMediaUrl("content://media/external/video/1"))
        assertFalse(UrlValidator.isSafeMediaUrl("javascript:alert(1)"))
        assertFalse(UrlValidator.isSafeMediaUrl("ftp://cdn.example.com/movie.mp4"))
    }

    // ------------------------------------------------------------------
    // 4. Backup Rules, Data Extraction Rules & Network Security Config XML
    // ------------------------------------------------------------------

    @Test
    fun backupRulesXml_excludesDatabaseDatastoreAndDownloads() {
        val excludes = parseExcludePairs(R.xml.backup_rules)
        assertTrue(excludes.contains("database" to "."))
        assertTrue(excludes.contains("file" to "datastore"))
        assertTrue(excludes.contains("file" to "media_downloads"))
        assertTrue(excludes.contains("file" to "download_subtitles"))
        assertTrue(excludes.contains("sharedpref" to "."))
    }

    @Test
    fun dataExtractionRulesXml_excludesSensitiveDataFromCloudAndDeviceTransfer() {
        val sectionExcludes = parseSectionExcludes(R.xml.data_extraction_rules)
        val required = setOf(
            "database" to ".",
            "file" to "datastore",
            "file" to "media_downloads",
            "file" to "download_subtitles",
            "sharedpref" to ".",
        )
        assertTrue(sectionExcludes["cloud-backup"]?.containsAll(required) == true)
        assertTrue(sectionExcludes["device-transfer"]?.containsAll(required) == true)
    }

    @Test
    fun networkSecurityConfigAndManifest_blockCleartextTraffic() {
        val parser = context.resources.getXml(R.xml.network_security_config)
        var cleartextValue: String? = null
        while (parser.eventType != XmlPullParser.END_DOCUMENT) {
            if (parser.eventType == XmlPullParser.START_TAG && parser.name == "base-config") {
                cleartextValue = parser.getAttributeValue(null, "cleartextTrafficPermitted")
            }
            parser.next()
        }
        assertEquals("false", cleartextValue)
        assertEquals(0, context.applicationInfo.flags and ApplicationInfo.FLAG_USES_CLEARTEXT_TRAFFIC)
    }

    private fun parseExcludePairs(xmlResId: Int): Set<Pair<String, String>> {
        val parser = context.resources.getXml(xmlResId)
        val pairs = mutableSetOf<Pair<String, String>>()
        while (parser.eventType != XmlPullParser.END_DOCUMENT) {
            if (parser.eventType == XmlPullParser.START_TAG && parser.name == "exclude") {
                val domain = parser.getAttributeValue(null, "domain").orEmpty()
                val path = parser.getAttributeValue(null, "path").orEmpty()
                pairs += domain to path
            }
            parser.next()
        }
        return pairs
    }

    private fun parseSectionExcludes(xmlResId: Int): Map<String, Set<Pair<String, String>>> {
        val parser = context.resources.getXml(xmlResId)
        val map = mutableMapOf<String, MutableSet<Pair<String, String>>>()
        var currentSection: String? = null
        while (parser.eventType != XmlPullParser.END_DOCUMENT) {
            when (parser.eventType) {
                XmlPullParser.START_TAG -> when (parser.name) {
                    "cloud-backup", "device-transfer" -> {
                        currentSection = parser.name
                        map.getOrPut(currentSection) { mutableSetOf() }
                    }
                    "exclude" -> if (currentSection != null) {
                        val domain = parser.getAttributeValue(null, "domain").orEmpty()
                        val path = parser.getAttributeValue(null, "path").orEmpty()
                        map.getOrPut(currentSection) { mutableSetOf() } += domain to path
                    }
                }
                XmlPullParser.END_TAG -> if (parser.name == currentSection) {
                    currentSection = null
                }
            }
            parser.next()
        }
        return map
    }

    private object FakeContentRepository : ContentRepository {
        override val items: StateFlow<List<CatalogItem>> = MutableStateFlow(emptyList())
        override val backendState: StateFlow<BackendState> = MutableStateFlow(BackendState.LocalPreview(0, "Test"))
        override val configStatus: AppConfigStatus = AppConfigStatus(
            hasGoogleServicesApp = false,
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
