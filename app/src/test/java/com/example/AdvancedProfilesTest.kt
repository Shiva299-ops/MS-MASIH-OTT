package com.example

import android.content.Context
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.LocalCatalogSeeder
import com.example.data.local.LocalCatalogSeeder.toDomain
import com.example.data.local.OttDatabase
import com.example.data.repository.UserDataRepository
import com.example.domain.model.ProfileOperationResult
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AdvancedProfilesTest {

    private lateinit var database: OttDatabase
    private lateinit var repository: UserDataRepository
    private var fakeNowMillis = 1_700_000_000_000L

    @Before
    fun setUp() {
        fakeNowMillis = 1_700_000_000_000L
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, OttDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = UserDataRepository(
            profileDao = database.profileDao(),
            myListDao = database.myListDao(),
            watchHistoryDao = database.watchHistoryDao(),
            clock = { fakeNowMillis },
        )
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun singleProfile_ensureEditAndPreserveFlags() = runTest {
        repository.ensureDefaultProfile()
        val initial = repository.activeProfile.first()
        assertEquals(UserDataRepository.DEFAULT_PROFILE_ID, initial.profileId)
        assertTrue(initial.isPrimary)
        assertTrue(initial.isActive)
        assertFalse(initial.isKids)

        val updated = repository.updateProfile(
            initial.copy(
                name = "  Sarah M  ",
                avatarUri = "avatar:radiant_hope",
                isKids = true, // Must remain false in unified single-profile mode
            ),
        )
        assertEquals(ProfileOperationResult.Success, updated)

        val reloaded = repository.activeProfile.first()
        assertEquals(UserDataRepository.DEFAULT_PROFILE_ID, reloaded.profileId)
        assertEquals("Sarah M", reloaded.name)
        assertEquals("avatar:radiant_hope", reloaded.avatarUri)
        assertTrue(reloaded.isPrimary)
        assertTrue(reloaded.isActive)
        assertFalse(reloaded.isKids)
    }

    @Test
    fun unifiedUserData_myListWatchHistoryAndContinueWatchingUseSingleProfile() = runTest {
        LocalCatalogSeeder.seedIfEmpty(database.catalogDao())
        val items = database.catalogDao().observeAll().first().map { it.toDomain() }
        val movie = items.first { it.contentId == "prev_movie_light_of_dawn" }
        val song = items.first { it.contentId == "prev_music_golden_hymn" }

        repository.ensureDefaultProfile()

        repository.saveWatchProgress(movie, positionMs = 300_000L, durationMs = 1_000_000L)
        repository.saveWatchProgress(song, positionMs = 60_000L, durationMs = 240_000L)
        repository.toggleMyList(movie)
        repository.toggleMyList(song)

        assertEquals(setOf(movie.contentId, song.contentId), repository.myListIds.first())
        assertEquals(setOf(movie.contentId, song.contentId), repository.watchHistory.first().map { it.contentId }.toSet())
        assertEquals(setOf(movie.contentId, song.contentId), repository.continueWatching.first().map { it.contentId }.toSet())

        repository.removeFromHistory(song.contentId)
        assertEquals(listOf(movie.contentId), repository.watchHistory.first().map { it.contentId })
        assertEquals(300_000L, repository.getSavedPositionMs(movie.contentId))

        repository.clearHistory()
        assertTrue(repository.watchHistory.first().isEmpty())
    }

    @Test
    fun migration10To11_consolidatesAllLegacyProfilesIntoDefaultWithoutDataLoss() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "migration_10_11_test.db"
        context.deleteDatabase(dbName)

        val callback = object : SupportSQLiteOpenHelper.Callback(10) {
            override fun onCreate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `user_profiles` (
                        `profileId` TEXT NOT NULL, `name` TEXT NOT NULL, `avatarUri` TEXT NOT NULL,
                        `isKids` INTEGER NOT NULL, `isActive` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL,
                        `isPrimary` INTEGER NOT NULL, `pinEnabled` INTEGER NOT NULL, `pinHash` TEXT NOT NULL,
                        `pinSalt` TEXT NOT NULL, `pinIterations` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`profileId`)
                    )
                    """.trimIndent(),
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `my_list` (
                        `profileId` TEXT NOT NULL, `contentId` TEXT NOT NULL, `title` TEXT NOT NULL,
                        `categoryId` TEXT NOT NULL, `contentType` TEXT NOT NULL, `posterUrl` TEXT NOT NULL,
                        `thumbnailUrl` TEXT NOT NULL, `artistOrCreator` TEXT NOT NULL, `durationSeconds` INTEGER NOT NULL,
                        `addedAt` INTEGER NOT NULL, PRIMARY KEY(`profileId`, `contentId`)
                    )
                    """.trimIndent(),
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `watch_history` (
                        `profileId` TEXT NOT NULL, `contentId` TEXT NOT NULL, `seriesId` TEXT,
                        `title` TEXT NOT NULL, `categoryId` TEXT NOT NULL, `posterUrl` TEXT NOT NULL,
                        `thumbnailUrl` TEXT NOT NULL, `positionMs` INTEGER NOT NULL, `durationMs` INTEGER NOT NULL,
                        `lastWatchedAt` INTEGER NOT NULL, `completed` INTEGER NOT NULL,
                        PRIMARY KEY(`profileId`, `contentId`)
                    )
                    """.trimIndent(),
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `downloads` (
                        `profileId` TEXT NOT NULL, `contentId` TEXT NOT NULL, `title` TEXT NOT NULL,
                        `categoryId` TEXT NOT NULL, `posterUrl` TEXT NOT NULL, `streamUrl` TEXT NOT NULL,
                        `bytesDownloaded` INTEGER NOT NULL, `totalBytes` INTEGER NOT NULL, `status` TEXT NOT NULL,
                        `isRightsCleared` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL,
                        `contentType` TEXT NOT NULL, `seriesId` TEXT, `seriesTitle` TEXT NOT NULL,
                        `seasonNumber` INTEGER, `episodeNumber` INTEGER, `durationSeconds` INTEGER NOT NULL,
                        `localPath` TEXT NOT NULL, `mimeType` TEXT NOT NULL, `expiresAtMillis` INTEGER,
                        `isDrmProtected` INTEGER NOT NULL, `isVerified` INTEGER NOT NULL, `errorMessage` TEXT,
                        `queueOrder` INTEGER NOT NULL, `isKidsEligible` INTEGER NOT NULL,
                        `percentDownloaded` REAL NOT NULL, `qualityLabel` TEXT NOT NULL,
                        `subtitleLocalUri` TEXT NOT NULL, `drmKeySetId` TEXT NOT NULL, `drmLicenseUrl` TEXT NOT NULL,
                        PRIMARY KEY(`profileId`, `contentId`)
                    )
                    """.trimIndent(),
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `recent_searches` (
                        `profileId` TEXT NOT NULL, `normalizedQuery` TEXT NOT NULL,
                        `displayQuery` TEXT NOT NULL, `searchedAtMillis` INTEGER NOT NULL,
                        PRIMARY KEY(`profileId`, `normalizedQuery`)
                    )
                    """.trimIndent(),
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `coming_soon_reminders` (
                        `profileId` TEXT NOT NULL, `contentId` TEXT NOT NULL, `title` TEXT NOT NULL,
                        `expectedReleaseDateMillis` INTEGER, `createdAtMillis` INTEGER NOT NULL,
                        PRIMARY KEY(`profileId`, `contentId`)
                    )
                    """.trimIndent(),
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `notifications` (
                        `notificationId` TEXT NOT NULL PRIMARY KEY, `profileId` TEXT NOT NULL,
                        `dedupeKey` TEXT NOT NULL, `type` TEXT NOT NULL, `title` TEXT NOT NULL,
                        `message` TEXT NOT NULL, `targetContentId` TEXT, `targetSeriesId` TEXT,
                        `posterUrl` TEXT NOT NULL, `isKidsEligible` INTEGER NOT NULL,
                        `isLocalPreview` INTEGER NOT NULL, `isRead` INTEGER NOT NULL, `createdAtMillis` INTEGER NOT NULL
                    )
                    """.trimIndent(),
                )
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_notifications_profileId_dedupeKey` ON `notifications` (`profileId`, `dedupeKey`)")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `notification_preferences` (
                        `profileId` TEXT NOT NULL PRIMARY KEY, `masterEnabled` INTEGER NOT NULL,
                        `newMoviesEnabled` INTEGER NOT NULL, `newSeriesEnabled` INTEGER NOT NULL,
                        `newEpisodesEnabled` INTEGER NOT NULL, `comingSoonEnabled` INTEGER NOT NULL,
                        `myListUpdatesEnabled` INTEGER NOT NULL, `continueWatchingEnabled` INTEGER NOT NULL,
                        `announcementsEnabled` INTEGER NOT NULL, `updatedAtMillis` INTEGER NOT NULL
                    )
                    """.trimIndent(),
                )

                // Seed default + secondary profiles with overlapping & unique rows
                db.execSQL("INSERT INTO user_profiles VALUES ('default_main_profile', 'Main Viewer', 'avatar:starlight', 0, 0, 1000, 1, 1, 'hash', 'salt', 1000, 1000)")
                db.execSQL("INSERT INTO user_profiles VALUES ('legacy_second', 'Second', 'avatar:kids_joy', 1, 1, 2000, 0, 0, '', '', 0, 2000)")

                db.execSQL("INSERT INTO my_list VALUES ('default_main_profile', 'mov_1', 'Movie 1', 'christian_movies', 'movie', '', '', 'MS Masih', 100, 1000)")
                db.execSQL("INSERT INTO my_list VALUES ('legacy_second', 'mov_1', 'Movie 1', 'christian_movies', 'movie', '', '', 'MS Masih', 100, 2000)")
                db.execSQL("INSERT INTO my_list VALUES ('legacy_second', 'mov_2', 'Movie 2', 'christian_movies', 'movie', '', '', 'MS Masih', 200, 2500)")

                db.execSQL("INSERT INTO watch_history VALUES ('default_main_profile', 'mov_1', NULL, 'Movie 1', 'christian_movies', '', '', 5000, 10000, 1000, 0)")
                db.execSQL("INSERT INTO watch_history VALUES ('legacy_second', 'mov_3', NULL, 'Movie 3', 'christian_movies', '', '', 3000, 10000, 2000, 0)")

                db.execSQL("INSERT INTO downloads VALUES ('legacy_second', 'dl_1', 'DL 1', 'christian_movies', '', 'https://cdn.example.com/1.mp4', 100, 100, 'completed', 1, 2000, 'movie', NULL, '', NULL, NULL, 120, 'media3://dl_1', 'video/mp4', NULL, 0, 1, NULL, 1, 1, 100.0, '720p', '', '', '')")
                db.execSQL("INSERT INTO recent_searches VALUES ('legacy_second', 'grace', 'Grace', 2000)")
                db.execSQL("INSERT INTO coming_soon_reminders VALUES ('legacy_second', 'up_1', 'Soon', NULL, 2000)")

                db.execSQL("INSERT INTO notifications VALUES ('n1', 'default_main_profile', 'dup_key', 'new_movie', 'Title', 'Body', 'mov_1', NULL, '', 1, 0, 0, 1000)")
                db.execSQL("INSERT INTO notifications VALUES ('n2', 'legacy_second', 'dup_key', 'new_movie', 'Title', 'Body', 'mov_1', NULL, '', 1, 0, 0, 2000)")
                db.execSQL("INSERT INTO notifications VALUES ('n3', 'legacy_second', 'unique_key', 'new_episode', 'Ep 2', 'Body', 'ep_2', NULL, '', 1, 0, 0, 2500)")

                db.execSQL("INSERT INTO notification_preferences VALUES ('legacy_second', 1, 0, 1, 1, 1, 1, 1, 1, 2000)")
            }

            override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
        }

        val helper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(dbName)
                .callback(callback)
                .build(),
        )
        val db = helper.writableDatabase
        OttDatabase.MIGRATION_10_11.migrate(db)

        db.query("SELECT profileId, name, isKids, isActive, isPrimary, pinEnabled FROM user_profiles").use { c ->
            assertTrue(c.moveToFirst())
            assertEquals("default_main_profile", c.getString(0))
            assertEquals("Main Viewer", c.getString(1))
            assertEquals(0, c.getInt(2))
            assertEquals(1, c.getInt(3))
            assertEquals(1, c.getInt(4))
            assertEquals(1, c.getInt(5))
            assertFalse(c.moveToNext())
        }
        db.query("SELECT COUNT(*), COUNT(DISTINCT contentId) FROM my_list WHERE profileId = 'default_main_profile'").use { c ->
            assertTrue(c.moveToFirst())
            assertEquals(2, c.getInt(0))
            assertEquals(2, c.getInt(1))
        }
        db.query("SELECT COUNT(*) FROM my_list WHERE profileId != 'default_main_profile'").use { c ->
            assertTrue(c.moveToFirst())
            assertEquals(0, c.getInt(0))
        }
        db.query("SELECT COUNT(*) FROM watch_history WHERE profileId = 'default_main_profile'").use { c ->
            assertTrue(c.moveToFirst())
            assertEquals(2, c.getInt(0))
        }
        db.query("SELECT COUNT(*) FROM downloads WHERE profileId = 'default_main_profile'").use { c ->
            assertTrue(c.moveToFirst())
            assertEquals(1, c.getInt(0))
        }
        db.query("SELECT COUNT(*) FROM recent_searches WHERE profileId = 'default_main_profile'").use { c ->
            assertTrue(c.moveToFirst())
            assertEquals(1, c.getInt(0))
        }
        db.query("SELECT COUNT(*) FROM coming_soon_reminders WHERE profileId = 'default_main_profile'").use { c ->
            assertTrue(c.moveToFirst())
            assertEquals(1, c.getInt(0))
        }
        db.query("SELECT COUNT(*) FROM notifications WHERE profileId = 'default_main_profile'").use { c ->
            assertTrue(c.moveToFirst())
            assertEquals(2, c.getInt(0))
        }
        db.query("SELECT COUNT(*) FROM notifications WHERE profileId != 'default_main_profile'").use { c ->
            assertTrue(c.moveToFirst())
            assertEquals(0, c.getInt(0))
        }
        db.query("SELECT profileId, newMoviesEnabled FROM notification_preferences").use { c ->
            assertTrue(c.moveToFirst())
            assertEquals("default_main_profile", c.getString(0))
            assertEquals(0, c.getInt(1))
            assertFalse(c.moveToNext())
        }

        helper.close()
        context.deleteDatabase(dbName)
    }

    @Test
    fun migration4To5_preservesExistingProfilesAndMarksDefaultPrimary() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "migration_4_5_test.db"
        context.deleteDatabase(dbName)

        val callback = object : SupportSQLiteOpenHelper.Callback(4) {
            override fun onCreate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `user_profiles` (
                        `profileId` TEXT NOT NULL,
                        `name` TEXT NOT NULL,
                        `avatarUri` TEXT NOT NULL,
                        `isKids` INTEGER NOT NULL,
                        `isActive` INTEGER NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        PRIMARY KEY(`profileId`)
                    )
                    """.trimIndent(),
                )
                db.execSQL(
                    "INSERT INTO user_profiles VALUES ('default_main_profile', 'Main Viewer', '', 0, 1, 1000)",
                )
                db.execSQL(
                    "INSERT INTO user_profiles VALUES ('child_1', 'Kids', '', 1, 0, 2000)",
                )
            }

            override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
        }

        val helper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(dbName)
                .callback(callback)
                .build(),
        )
        val db = helper.writableDatabase
        OttDatabase.MIGRATION_4_5.migrate(db)

        db.query("SELECT profileId, isPrimary, pinEnabled FROM user_profiles ORDER BY createdAt ASC").use { cursor ->
            assertTrue(cursor.moveToFirst())
            assertEquals("default_main_profile", cursor.getString(0))
            assertEquals(1, cursor.getInt(1))
            assertEquals(0, cursor.getInt(2))
            assertTrue(cursor.moveToNext())
            assertEquals("child_1", cursor.getString(0))
            assertEquals(0, cursor.getInt(1))
            assertEquals(0, cursor.getInt(2))
        }
        helper.close()
        context.deleteDatabase(dbName)
    }
}
