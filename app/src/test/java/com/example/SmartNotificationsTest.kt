package com.example

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.ComingSoonReminderEntity
import com.example.data.local.MyListEntity
import com.example.data.local.OttDatabase
import com.example.data.local.UserProfileEntity
import com.example.data.notifications.MsMasihNotificationManager
import com.example.data.repository.NotificationRepository
import com.example.data.repository.UserDataRepository
import com.example.domain.model.AppNotification
import com.example.domain.model.BackendState
import com.example.domain.model.CatalogItem
import com.example.domain.model.ContentCategory
import com.example.domain.model.ContentType
import com.example.domain.model.NotificationNavigationTarget
import com.example.domain.model.NotificationPolicy
import com.example.domain.model.NotificationReadFilter
import com.example.domain.model.NotificationType
import com.example.domain.model.ProfileNotificationPreferences
import com.example.domain.model.PushNotificationPayload
import com.example.domain.model.PushRegistrationState
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SmartNotificationsTest {

    private lateinit var context: Context
    private lateinit var database: OttDatabase
    private lateinit var repository: NotificationRepository

    private val posted = mutableListOf<AppNotification>()
    private val scheduledCs = mutableListOf<Triple<String, String, Long>>()
    private val cancelledCs = mutableListOf<Pair<String, String>>()
    private val scheduledCw = mutableListOf<Triple<String, String, Long>>()
    private val cancelledCw = mutableListOf<Pair<String, String>>()
    private var fakeNow = 1_750_000_000_000L

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        database = Room.inMemoryDatabaseBuilder(context, OttDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        posted.clear()
        scheduledCs.clear()
        cancelledCs.clear()
        scheduledCw.clear()
        cancelledCw.clear()
        fakeNow = 1_750_000_000_000L

        repository = NotificationRepository(
            notificationDao = database.notificationDao(),
            preferencesDao = database.notificationPreferencesDao(),
            catalogSeenStateDao = database.catalogSeenStateDao(),
            profileDao = database.profileDao(),
            myListDao = database.myListDao(),
            reminderDao = database.comingSoonReminderDao(),
            onPostSystemNotification = { posted += it },
            onScheduleComingSoon = { profileId, contentId, _, _, at -> scheduledCs += Triple(profileId, contentId, at) },
            onCancelComingSoon = { profileId, contentId -> cancelledCs += (profileId to contentId) },
            onScheduleContinueWatching = { profileId, contentId, _, _, _, at -> scheduledCw += Triple(profileId, contentId, at) },
            onCancelContinueWatching = { profileId, contentId -> cancelledCw += (profileId to contentId) },
            clock = { fakeNow },
        )
    }

    @After
    fun tearDown() {
        database.close()
    }

    private val defaultProfileId = UserDataRepository.DEFAULT_PROFILE_ID

    private suspend fun seedProfiles() {
        database.profileDao().upsert(
            UserProfileEntity(defaultProfileId, "Main Viewer", "avatar_1", isKids = false, isActive = true, createdAt = fakeNow, isPrimary = true),
        )
    }

    @Test
    fun crud_readUnread_delete_clear_andDeduplication() = runTest {
        seedProfiles()
        val n1 = repository.recordNotification(
            profileId = defaultProfileId,
            dedupeKey = "movie:m1",
            type = NotificationType.NEW_MOVIE,
            title = "New Film",
            message = "Streaming now",
            targetContentId = "m1",
            isKidsEligible = false,
        )
        val duplicate = repository.recordNotification(
            profileId = defaultProfileId,
            dedupeKey = "movie:m1",
            type = NotificationType.NEW_MOVIE,
            title = "New Film Duplicate",
            message = "Should be ignored",
            targetContentId = "m1",
            isKidsEligible = false,
        )
        val n2 = repository.recordNotification(
            profileId = defaultProfileId,
            dedupeKey = "kids:k1",
            type = NotificationType.NEW_SERIES,
            title = "Bible Story Series",
            message = "Safe story",
            targetContentId = "k1",
            isKidsEligible = true,
        )
        assertNotNull(n1)
        assertNull(duplicate)
        assertNotNull(n2)
        assertEquals(2, posted.size)

        val all = repository.observeNotifications(defaultProfileId).first()
        assertEquals(2, all.size)
        assertEquals(2, NotificationPolicy.unreadCount(all))

        // Delete one notification individually while the other remains unread
        repository.deleteNotification(all.first { it.targetContentId == "k1" }.notificationId)
        val afterDelete = repository.observeNotifications(defaultProfileId).first()
        assertEquals(1, afterDelete.size)
        assertEquals("m1", afterDelete.first().targetContentId)
        assertEquals(1, NotificationPolicy.unreadCount(afterDelete))

        // Mark all read clears unread count without deleting rows
        repository.markAllRead(defaultProfileId)
        val afterRead = repository.observeNotifications(defaultProfileId).first()
        assertEquals(1, afterRead.size)
        assertEquals(0, NotificationPolicy.unreadCount(afterRead))

        // Clear all removes notifications cleanly
        repository.clearAll(defaultProfileId)
        assertTrue(repository.observeNotifications(defaultProfileId).first().isEmpty())
    }

    @Test
    fun preferences_persistForSingleProfile_andMasterOrCategoryOffCancelsComingSoon() = runTest {
        seedProfiles()
        val futureDate = fakeNow + 86_400_000L
        database.comingSoonReminderDao().upsert(
            ComingSoonReminderEntity(defaultProfileId, "up_1", "Upcoming Film", futureDate, fakeNow),
        )

        repository.updatePreferences(
            ProfileNotificationPreferences(
                profileId = defaultProfileId,
                masterEnabled = true,
                newMoviesEnabled = false,
                comingSoonEnabled = false,
            ),
        )
        assertEquals(listOf(defaultProfileId to "up_1"), cancelledCs)

        val blockedMovie = repository.recordNotification(
            profileId = defaultProfileId,
            dedupeKey = "m_blocked",
            type = NotificationType.NEW_MOVIE,
            title = "Blocked Movie",
            message = "Should not save",
        )
        assertNull(blockedMovie)

        // Re-enabling Coming Soon reschedules saved future reminder
        repository.updatePreferences(
            repository.getPreferences(defaultProfileId).copy(comingSoonEnabled = true),
        )
        assertEquals(1, scheduledCs.size)
        assertEquals("up_1", scheduledCs.first().second)
    }

    @Test
    fun productionCatalogEvaluator_ignoresLocalPreview_andAlertsOnlyNewLiveItems() = runTest {
        seedProfiles()
        val previewItem = CatalogItem(
            contentId = "prev_1",
            title = "Local Preview Movie",
            contentType = ContentType.MOVIE,
            isLocalPreview = true,
        )
        // LocalPreview backend must NEVER generate release notifications
        repository.evaluateProductionCatalogUpdate(
            backendState = BackendState.LocalPreview(1, "preview"),
            catalog = listOf(previewItem),
        )
        assertTrue(repository.observeNotifications(defaultProfileId).first().isEmpty())

        // Follow a series in My List for the single profile
        database.myListDao().upsert(
            MyListEntity(defaultProfileId, "series_1", "Grace Series", ContentCategory.AI_BIBLE_SERIES.id, "series", "", "", "", 0L, fakeNow),
        )
        // Initial LIVE baseline snapshot — must record silently without flooding
        val baselineSeries = CatalogItem(
            contentId = "series_1",
            title = "Grace Series",
            contentType = ContentType.SERIES,
            ageRating = "U",
            isKidsEligible = true,
            isLocalPreview = false,
        )
        repository.evaluateProductionCatalogUpdate(
            BackendState.Ready(1, "ms_masih_db", "content"),
            listOf(baselineSeries),
        )
        assertTrue(repository.observeNotifications(defaultProfileId).first().isEmpty())

        // Second live snapshot adds a new movie + new episode for followed series
        val newMovie = CatalogItem(
            contentId = "prod_movie_1",
            title = "Dawn Horizon",
            contentType = ContentType.MOVIE,
            ageRating = "U/A 13+",
            isKidsEligible = false,
            isLocalPreview = false,
        )
        val newEpisode = CatalogItem(
            contentId = "prod_ep_2",
            seriesId = "series_1",
            seasonNumber = 1,
            episodeNumber = 2,
            title = "Grace Episode 2",
            contentType = ContentType.EPISODE,
            ageRating = "U",
            isKidsEligible = true,
            isLocalPreview = false,
        )
        repository.evaluateProductionCatalogUpdate(
            BackendState.Ready(3, "ms_masih_db", "content"),
            listOf(baselineSeries, newMovie, newEpisode),
        )
        val notifs = repository.observeNotifications(defaultProfileId).first()
        assertEquals(2, notifs.size)
        assertEquals(setOf("prod_movie_1", "prod_ep_2"), notifs.mapNotNull { it.targetContentId }.toSet())

        // Re-running with the same catalog produces ZERO duplicates
        repository.evaluateProductionCatalogUpdate(
            BackendState.Ready(3, "ms_masih_db", "content"),
            listOf(baselineSeries, newMovie, newEpisode),
        )
        assertEquals(2, repository.observeNotifications(defaultProfileId).first().size)
    }

    @Test
    fun continueWatchingReminder_respectsProgressCompletionAndPrefs() = runTest {
        seedProfiles()
        val movie = CatalogItem(
            contentId = "cw_1",
            title = "Light of Faith",
            contentType = ContentType.MOVIE,
            ageRating = "U",
            isKidsEligible = true,
        )

        // Too little progress (< 15s) -> cancel, do not schedule
        repository.handlePlaybackProgressSaved(defaultProfileId, movie, positionMs = 5_000L, durationMs = 600_000L, completed = false)
        assertTrue(scheduledCw.isEmpty())
        assertEquals(1, cancelledCw.size)

        // Meaningful paused progress -> schedule single 24h reminder
        repository.handlePlaybackProgressSaved(defaultProfileId, movie, positionMs = 120_000L, durationMs = 600_000L, completed = false)
        assertEquals(1, scheduledCw.size)
        assertEquals(fakeNow + NotificationPolicy.CONTINUE_WATCHING_DELAY_MS, scheduledCw.first().third)

        // Completed -> cancel
        repository.handlePlaybackProgressSaved(defaultProfileId, movie, positionMs = 590_000L, durationMs = 600_000L, completed = true)
        assertEquals(2, cancelledCw.size)

        // Disabled preference -> cancel, do not schedule
        repository.updatePreferences(repository.getPreferences(defaultProfileId).copy(continueWatchingEnabled = false))
        repository.handlePlaybackProgressSaved(defaultProfileId, movie, positionMs = 120_000L, durationMs = 600_000L, completed = false)
        assertEquals(1, scheduledCw.size)
    }

    @Test
    fun migration_8_9_preservesExistingDataAndCreatesNotificationTables() {
        val dbFile = context.getDatabasePath("test_mig_8_9.db")
        dbFile.delete()
        val callback = object : SupportSQLiteOpenHelper.Callback(8) {
            override fun onCreate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE TABLE IF NOT EXISTS `user_profiles` (`profileId` TEXT NOT NULL, `name` TEXT NOT NULL, `avatarUri` TEXT NOT NULL, `isKids` INTEGER NOT NULL, `isActive` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL, `isPrimary` INTEGER NOT NULL DEFAULT 0, `pinEnabled` INTEGER NOT NULL DEFAULT 0, `pinHash` TEXT NOT NULL DEFAULT '', `pinSalt` TEXT NOT NULL DEFAULT '', `pinIterations` INTEGER NOT NULL DEFAULT 0, `updatedAt` INTEGER NOT NULL DEFAULT 0, PRIMARY KEY(`profileId`))")
                db.execSQL("CREATE TABLE IF NOT EXISTS `coming_soon_reminders` (`profileId` TEXT NOT NULL, `contentId` TEXT NOT NULL, `title` TEXT NOT NULL, `expectedReleaseDateMillis` INTEGER, `createdAtMillis` INTEGER NOT NULL, PRIMARY KEY(`profileId`, `contentId`))")
                db.execSQL("INSERT INTO `user_profiles` (`profileId`, `name`, `avatarUri`, `isKids`, `isActive`, `createdAt`, `isPrimary`) VALUES ('p1', 'Existing User', 'avatar_1', 0, 1, 1000, 1)")
                db.execSQL("INSERT INTO `coming_soon_reminders` (`profileId`, `contentId`, `title`, `expectedReleaseDateMillis`, `createdAtMillis`) VALUES ('p1', 'up_1', 'Saved Reminder', 999999, 1000)")
            }

            override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
        }
        val helper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(dbFile.name)
                .callback(callback)
                .build(),
        )
        val sqlDb = helper.writableDatabase
        OttDatabase.MIGRATION_8_9.migrate(sqlDb)

        sqlDb.query("SELECT name FROM user_profiles WHERE profileId = 'p1'").use { c ->
            assertTrue(c.moveToFirst())
            assertEquals("Existing User", c.getString(0))
        }
        sqlDb.query("SELECT title FROM coming_soon_reminders WHERE contentId = 'up_1'").use { c ->
            assertTrue(c.moveToFirst())
            assertEquals("Saved Reminder", c.getString(0))
        }
        sqlDb.query("SELECT name FROM sqlite_master WHERE type='table' AND name IN ('notifications', 'notification_preferences', 'catalog_seen_state')").use { c ->
            val tables = mutableSetOf<String>()
            while (c.moveToNext()) tables += c.getString(0)
            assertEquals(setOf("notifications", "notification_preferences", "catalog_seen_state"), tables)
        }
        helper.close()
        SQLiteDatabase.deleteDatabase(dbFile)
    }

    @Test
    fun androidChannels_andChannelMapping_workWithoutCrash() {
        MsMasihNotificationManager.ensureChannels(context)
        assertEquals(MsMasihNotificationManager.CHANNEL_RELEASES, MsMasihNotificationManager.channelFor(NotificationType.NEW_MOVIE))
        assertEquals(MsMasihNotificationManager.CHANNEL_RELEASES, MsMasihNotificationManager.channelFor(NotificationType.NEW_EPISODE))
        assertEquals(MsMasihNotificationManager.CHANNEL_COMING_SOON, MsMasihNotificationManager.channelFor(NotificationType.COMING_SOON))
        assertEquals(MsMasihNotificationManager.CHANNEL_CONTINUE_WATCHING, MsMasihNotificationManager.channelFor(NotificationType.CONTINUE_WATCHING))
        assertEquals(MsMasihNotificationManager.CHANNEL_ANNOUNCEMENTS, MsMasihNotificationManager.channelFor(NotificationType.ANNOUNCEMENT))
    }

    @Test
    fun updatePreferences_reschedulesComingSoonUsingResolvedKidsEligibility() = runTest {
        seedProfiles()
        val rescheduledFlags = mutableListOf<Pair<String, Boolean>>()
        val lookupRepo = NotificationRepository(
            notificationDao = database.notificationDao(),
            preferencesDao = database.notificationPreferencesDao(),
            catalogSeenStateDao = database.catalogSeenStateDao(),
            profileDao = database.profileDao(),
            myListDao = database.myListDao(),
            reminderDao = database.comingSoonReminderDao(),
            onScheduleComingSoon = { _, contentId, _, isKidsEligible, _ ->
                rescheduledFlags += (contentId to isKidsEligible)
            },
            clock = { fakeNow },
            resolveIsKidsEligible = { contentId -> contentId == "up_kids" },
        )

        val futureRelease = fakeNow + 86_400_000L
        database.comingSoonReminderDao().upsert(
            ComingSoonReminderEntity(
                profileId = defaultProfileId,
                contentId = "up_kids",
                title = "Family Release",
                expectedReleaseDateMillis = futureRelease,
                createdAtMillis = fakeNow,
            ),
        )
        database.comingSoonReminderDao().upsert(
            ComingSoonReminderEntity(
                profileId = defaultProfileId,
                contentId = "up_general",
                title = "General Release",
                expectedReleaseDateMillis = futureRelease,
                createdAtMillis = fakeNow,
            ),
        )

        lookupRepo.updatePreferences(
            ProfileNotificationPreferences(
                profileId = defaultProfileId,
                masterEnabled = true,
                comingSoonEnabled = true,
            ),
        )

        assertTrue(rescheduledFlags.contains("up_kids" to true))
        assertTrue(rescheduledFlags.contains("up_general" to false))
        assertEquals(2, rescheduledFlags.size)
    }

    @Test
    fun allSevenCategories_persist_andAccountAlertBypassesMasterOffWhenEnabled() = runTest {
        seedProfiles()
        val categories = listOf(
            NotificationType.NEW_MOVIE,
            NotificationType.NEW_SERIES,
            NotificationType.NEW_EPISODE,
            NotificationType.CONTINUE_WATCHING,
            NotificationType.ANNOUNCEMENT,
            NotificationType.CONTENT_UPDATE,
            NotificationType.ACCOUNT_IMPORTANT,
        )
        categories.forEachIndexed { idx, type ->
            val saved = repository.recordNotification(
                profileId = defaultProfileId,
                dedupeKey = "cat_${type.raw}_$idx",
                type = type,
                title = "Alert ${type.label}",
                message = type.description,
                targetContentId = "cid_$idx",
            )
            assertNotNull("Expected notification saved for $type", saved)
        }
        assertEquals(7, repository.observeNotifications(defaultProfileId).first().size)
        assertEquals(7, repository.observeUnreadCount(defaultProfileId).first())

        // Disable master toggle while keeping accountNotificationsEnabled = true
        repository.updatePreferences(
            repository.getPreferences(defaultProfileId).copy(
                masterEnabled = false,
                accountNotificationsEnabled = true,
            ),
        )
        val blockedUpdate = repository.recordNotification(
            profileId = defaultProfileId,
            dedupeKey = NotificationPolicy.contentUpdateDedupeKey("m1", "4k_audio"),
            type = NotificationType.CONTENT_UPDATE,
            title = "4K Update",
            message = "Should be blocked when master is off",
        )
        val allowedAccount = repository.recordNotification(
            profileId = defaultProfileId,
            dedupeKey = NotificationPolicy.accountAlertDedupeKey("sec_01"),
            type = NotificationType.ACCOUNT_IMPORTANT,
            title = "Security Notice",
            message = "Allowed while account alerts are enabled",
        )
        assertNull(blockedUpdate)
        assertNotNull(allowedAccount)

        // Explicitly turn off accountNotificationsEnabled -> blocked
        repository.updatePreferences(
            repository.getPreferences(defaultProfileId).copy(accountNotificationsEnabled = false),
        )
        val blockedAccount = repository.recordNotification(
            profileId = defaultProfileId,
            dedupeKey = NotificationPolicy.accountAlertDedupeKey("sec_02"),
            type = NotificationType.ACCOUNT_IMPORTANT,
            title = "Security Notice 2",
            message = "Should be blocked",
        )
        assertNull(blockedAccount)
    }

    @Test
    fun filtering_markUnread_unreadCountFlow_andBadgeFormatting() = runTest {
        seedProfiles()
        val n1 = repository.recordNotification(defaultProfileId, "f1", NotificationType.NEW_MOVIE, "Movie 1", "Desc 1", targetContentId = "m1")!!
        val n2 = repository.recordNotification(defaultProfileId, "f2", NotificationType.CONTENT_UPDATE, "Update 1", "Desc 2", targetContentId = "m2")!!
        repository.markAsRead(n1.notificationId)

        assertEquals(1, repository.observeUnreadCount(defaultProfileId).first())
        assertEquals(1, repository.observeByReadState(defaultProfileId, isRead = false).first().size)
        assertEquals(1, repository.observeByReadState(defaultProfileId, isRead = true).first().size)
        assertEquals(1, repository.observeByCategory(defaultProfileId, NotificationType.CONTENT_UPDATE).first().size)

        val all = repository.observeNotifications(defaultProfileId).first()
        assertEquals(2, NotificationPolicy.filterNotifications(all, NotificationReadFilter.ALL).size)
        assertEquals(listOf(n2.notificationId), NotificationPolicy.filterNotifications(all, NotificationReadFilter.UNREAD).map { it.notificationId })
        assertEquals(listOf(n1.notificationId), NotificationPolicy.filterNotifications(all, NotificationReadFilter.READ).map { it.notificationId })
        assertEquals(1, NotificationPolicy.filterNotifications(all, NotificationReadFilter.UNREAD, NotificationType.CONTENT_UPDATE).size)
        assertTrue(NotificationPolicy.filterNotifications(all, NotificationReadFilter.READ, NotificationType.CONTENT_UPDATE).isEmpty())

        // Mark n1 unread again -> unread count updates immediately to 2
        repository.markAsUnread(n1.notificationId)
        assertEquals(2, repository.observeUnreadCount(defaultProfileId).first())

        // Mark all read -> 0 unread, badge hidden
        repository.markAllRead(defaultProfileId)
        assertEquals(0, repository.observeUnreadCount(defaultProfileId).first())
        assertEquals("", NotificationPolicy.formatBadgeCount(0))
        assertEquals("", NotificationPolicy.formatBadgeCount(-3))
        assertEquals("7", NotificationPolicy.formatBadgeCount(7))
        assertEquals("99", NotificationPolicy.formatBadgeCount(99))
        assertEquals("99+", NotificationPolicy.formatBadgeCount(120))
    }

    @Test
    fun navigationTargetResolution_handlesResume_detail_fallback_missing_andInbox() {
        val available = setOf("movie_1", "series_1", "ep_1")
        val resumable = setOf("movie_1")

        val resumeNotif = AppNotification(
            notificationId = "n1", profileId = defaultProfileId, dedupeKey = "d1",
            type = NotificationType.CONTINUE_WATCHING, title = "Resume", message = "Keep watching",
            targetContentId = "movie_1",
        )
        assertEquals(
            NotificationNavigationTarget.ResumePlayback("movie_1"),
            NotificationPolicy.resolveNavigationTarget(resumeNotif, available, resumable),
        )

        val nonResumableContinue = resumeNotif.copy(targetContentId = "ep_1")
        assertEquals(
            NotificationNavigationTarget.OpenContentDetail("ep_1"),
            NotificationPolicy.resolveNavigationTarget(nonResumableContinue, available, resumable),
        )

        val missingEpisodeWithSeries = AppNotification(
            notificationId = "n2", profileId = defaultProfileId, dedupeKey = "d2",
            type = NotificationType.NEW_EPISODE, title = "Ep removed", message = "Fallback",
            targetContentId = "ep_deleted", targetSeriesId = "series_1",
        )
        assertEquals(
            NotificationNavigationTarget.OpenContentDetail("series_1"),
            NotificationPolicy.resolveNavigationTarget(missingEpisodeWithSeries, available, resumable),
        )

        val missingMovie = AppNotification(
            notificationId = "n3", profileId = defaultProfileId, dedupeKey = "d3",
            type = NotificationType.NEW_MOVIE, title = "Removed", message = "Gone",
            targetContentId = "missing_999",
        )
        assertTrue(
            NotificationPolicy.resolveNavigationTarget(missingMovie, available, resumable)
                is NotificationNavigationTarget.UnavailableContent,
        )

        val announcementOnly = AppNotification(
            notificationId = "n4", profileId = defaultProfileId, dedupeKey = "d4",
            type = NotificationType.ANNOUNCEMENT, title = "Platform News", message = "Info only",
        )
        assertEquals(
            NotificationNavigationTarget.StayInInbox,
            NotificationPolicy.resolveNavigationTarget(announcementOnly, available, resumable),
        )
    }

    @Test
    fun appRestartPersistence_fileBackedDatabaseRetainsNotificationsAndReadState() = runTest {
        val dbFile = context.getDatabasePath("test_notif_restart.db")
        SQLiteDatabase.deleteDatabase(dbFile)

        val firstDb = Room.databaseBuilder(context, OttDatabase::class.java, dbFile.name)
            .allowMainThreadQueries()
            .build()
        val firstRepo = NotificationRepository(
            notificationDao = firstDb.notificationDao(),
            preferencesDao = firstDb.notificationPreferencesDao(),
            catalogSeenStateDao = firstDb.catalogSeenStateDao(),
            profileDao = firstDb.profileDao(),
            myListDao = firstDb.myListDao(),
            reminderDao = firstDb.comingSoonReminderDao(),
            clock = { fakeNow },
        )
        firstDb.profileDao().upsert(
            UserProfileEntity(defaultProfileId, "Main Viewer", "avatar_1", isKids = false, isActive = true, createdAt = fakeNow, isPrimary = true),
        )
        val n1 = firstRepo.recordNotification(defaultProfileId, "r1", NotificationType.NEW_MOVIE, "Persisted Movie", "Saved across restart", targetContentId = "m1")!!
        firstRepo.recordNotification(defaultProfileId, "r2", NotificationType.ACCOUNT_IMPORTANT, "Persisted Alert", "Unread across restart")
        firstRepo.markAsRead(n1.notificationId)
        firstDb.close()

        val reopenedDb = Room.databaseBuilder(context, OttDatabase::class.java, dbFile.name)
            .allowMainThreadQueries()
            .build()
        val reopenedRepo = NotificationRepository(
            notificationDao = reopenedDb.notificationDao(),
            preferencesDao = reopenedDb.notificationPreferencesDao(),
            catalogSeenStateDao = reopenedDb.catalogSeenStateDao(),
            profileDao = reopenedDb.profileDao(),
            myListDao = reopenedDb.myListDao(),
            reminderDao = reopenedDb.comingSoonReminderDao(),
            clock = { fakeNow },
        )
        val items = reopenedRepo.observeNotifications(defaultProfileId).first()
        assertEquals(2, items.size)
        assertEquals(1, reopenedRepo.observeUnreadCount(defaultProfileId).first())
        assertTrue(items.first { it.dedupeKey == "r1" }.isRead)
        assertEquals(false, items.first { it.dedupeKey == "r2" }.isRead)
        reopenedDb.close()
        SQLiteDatabase.deleteDatabase(dbFile)
    }

    @Test
    fun migration_15_16_preservesPreferencesAndAddsNewCategoryColumns() {
        val dbFile = context.getDatabasePath("test_mig_15_16.db")
        SQLiteDatabase.deleteDatabase(dbFile)
        val callback = object : SupportSQLiteOpenHelper.Callback(15) {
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
                    "INSERT INTO `notification_preferences` VALUES ('p_main', 1, 0, 1, 1, 1, 0, 1, 1, 12345)",
                )
            }

            override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
        }
        val helper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(dbFile.name)
                .callback(callback)
                .build(),
        )
        val sqlDb = helper.writableDatabase
        OttDatabase.MIGRATION_15_16.migrate(sqlDb)

        sqlDb.query(
            "SELECT newMoviesEnabled, myListUpdatesEnabled, contentUpdatesEnabled, accountNotificationsEnabled FROM notification_preferences WHERE profileId = 'p_main'",
        ).use { c ->
            assertTrue(c.moveToFirst())
            assertEquals(0, c.getInt(0))
            assertEquals(0, c.getInt(1))
            assertEquals(1, c.getInt(2))
            assertEquals(1, c.getInt(3))
        }
        helper.close()
        SQLiteDatabase.deleteDatabase(dbFile)
    }

    @Test
    fun pushReadiness_keepsFcmDisabled_andDeduplicatesIncomingPayload() = runTest {
        seedProfiles()
        assertEquals(false, repository.isRemotePushConfigured)
        assertEquals(PushRegistrationState.NOT_CONFIGURED, repository.getPushRegistrationState(defaultProfileId))

        val payload = PushNotificationPayload(
            title = "Content Quality Upgraded",
            body = "Full HD stream now available.",
            typeRaw = NotificationType.CONTENT_UPDATE.raw,
            targetContentId = "movie_1",
            dedupeKey = NotificationPolicy.contentUpdateDedupeKey("movie_1", "hd_upgrade"),
        )
        repository.onRemotePushPayloadReceived(payload)
        repository.onRemotePushPayloadReceived(payload)

        val stored = repository.observeNotifications(defaultProfileId).first()
        assertEquals(1, stored.size)
        assertEquals(NotificationType.CONTENT_UPDATE, stored.first().type)
        assertEquals(MsMasihNotificationManager.CHANNEL_RELEASES, MsMasihNotificationManager.channelFor(NotificationType.CONTENT_UPDATE))
        assertEquals(MsMasihNotificationManager.CHANNEL_ANNOUNCEMENTS, MsMasihNotificationManager.channelFor(NotificationType.ACCOUNT_IMPORTANT))
    }

    @Test
    fun resolvePendingTap_handlesContinueWatchingResume_missingGuard_coldStart_andInboxFallback() {
        val available = setOf("movie_1", "movie_2", "series_1")
        val resumable = setOf("movie_1")

        // CONTINUE_WATCHING with saved progress resumes playback
        assertEquals(
            NotificationNavigationTarget.ResumePlayback("movie_1"),
            NotificationPolicy.resolvePendingTap(
                contentId = "movie_1",
                notificationType = NotificationType.CONTINUE_WATCHING,
                resumePlayback = false,
                availableContentIds = available,
                resumableContentIds = resumable,
            ),
        )

        // Explicit resumePlayback flag also resumes playback when progress exists
        assertEquals(
            NotificationNavigationTarget.ResumePlayback("movie_1"),
            NotificationPolicy.resolvePendingTap(
                contentId = "movie_1",
                notificationType = NotificationType.NEW_MOVIE,
                resumePlayback = true,
                availableContentIds = available,
                resumableContentIds = resumable,
            ),
        )

        // CONTINUE_WATCHING without saved progress falls back safely to detail screen
        assertEquals(
            NotificationNavigationTarget.OpenContentDetail("movie_2"),
            NotificationPolicy.resolvePendingTap(
                contentId = "movie_2",
                notificationType = NotificationType.CONTINUE_WATCHING,
                resumePlayback = true,
                availableContentIds = available,
                resumableContentIds = resumable,
            ),
        )

        // Removed/missing title triggers UnavailableContent guard
        assertTrue(
            NotificationPolicy.resolvePendingTap(
                contentId = "deleted_99",
                notificationType = NotificationType.CONTINUE_WATCHING,
                resumePlayback = true,
                availableContentIds = available,
                resumableContentIds = resumable,
            ) is NotificationNavigationTarget.UnavailableContent,
        )

        // Cold start (catalog not loaded yet) still honors intent safely
        assertEquals(
            NotificationNavigationTarget.ResumePlayback("movie_1"),
            NotificationPolicy.resolvePendingTap(
                contentId = "movie_1",
                notificationType = NotificationType.CONTINUE_WATCHING,
                resumePlayback = true,
                availableContentIds = emptySet(),
                resumableContentIds = resumable,
            ),
        )
        assertEquals(
            NotificationNavigationTarget.OpenContentDetail("movie_2"),
            NotificationPolicy.resolvePendingTap(
                contentId = "movie_2",
                notificationType = NotificationType.NEW_MOVIE,
                resumePlayback = false,
                availableContentIds = emptySet(),
                resumableContentIds = emptySet(),
            ),
        )

        // Null/blank contentId falls back to notification inbox
        assertEquals(
            NotificationNavigationTarget.StayInInbox,
            NotificationPolicy.resolvePendingTap(
                contentId = "   ",
                notificationType = NotificationType.ANNOUNCEMENT,
                resumePlayback = false,
                availableContentIds = available,
                resumableContentIds = resumable,
            ),
        )
        assertEquals(
            NotificationNavigationTarget.StayInInbox,
            NotificationPolicy.resolvePendingTap(
                contentId = null,
                notificationType = NotificationType.ACCOUNT_IMPORTANT,
                resumePlayback = false,
                availableContentIds = available,
                resumableContentIds = resumable,
            ),
        )

        // Verify Android intent extra constants are distinct and non-blank
        assertTrue(MsMasihNotificationManager.EXTRA_NOTIFICATION_TYPE.isNotBlank())
        assertTrue(MsMasihNotificationManager.EXTRA_RESUME_PLAYBACK.isNotBlank())
        assertTrue(
            MsMasihNotificationManager.EXTRA_NOTIFICATION_TYPE != MsMasihNotificationManager.EXTRA_RESUME_PLAYBACK,
        )
    }
}
