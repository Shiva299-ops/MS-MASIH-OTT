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
import com.example.domain.model.NotificationPolicy
import com.example.domain.model.NotificationType
import com.example.domain.model.ProfileNotificationPreferences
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
}
