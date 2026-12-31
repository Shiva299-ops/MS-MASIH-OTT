package com.example

import android.content.Context
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.OttDatabase
import com.example.data.repository.UserDataRepository
import com.example.domain.model.CatalogItem
import com.example.domain.model.ContentCategory
import com.example.domain.model.ContentType
import com.example.domain.model.MyListSyncRecord
import com.example.domain.model.PlaybackSyncPolicy
import com.example.domain.model.SyncRecordStatus
import com.example.domain.model.SyncResolutionWinner
import com.example.domain.model.UnconnectedPlaybackSyncGateway
import com.example.domain.model.WatchHistorySyncRecord
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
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
class WatchHistorySyncTest {

    private lateinit var context: Context
    private lateinit var db: OttDatabase
    private lateinit var repo: UserDataRepository
    private var fakeNowMs: Long = 1_760_000_000_000L

    private val movie = CatalogItem(
        contentId = "movie_grace",
        title = "Grace Journey",
        category = ContentCategory.CHRISTIAN_MOVIES,
        contentType = ContentType.MOVIE,
        durationSeconds = 3600L,
    )
    private val ep1 = CatalogItem(
        contentId = "ep_s1e1",
        title = "Beginning of Faith",
        category = ContentCategory.AI_BIBLE_SERIES,
        contentType = ContentType.EPISODE,
        seriesId = "series_faith",
        seasonNumber = 1,
        episodeNumber = 1,
        durationSeconds = 1200L,
    )
    private val ep2 = CatalogItem(
        contentId = "ep_s1e2",
        title = "Walking Forward",
        category = ContentCategory.AI_BIBLE_SERIES,
        contentType = ContentType.EPISODE,
        seriesId = "series_faith",
        seasonNumber = 1,
        episodeNumber = 2,
        durationSeconds = 1200L,
    )

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, OttDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        fakeNowMs = 1_760_000_000_000L
        repo = UserDataRepository(
            profileDao = db.profileDao(),
            myListDao = db.myListDao(),
            watchHistoryDao = db.watchHistoryDao(),
            playbackSyncGateway = UnconnectedPlaybackSyncGateway(),
            clock = { fakeNowMs },
        )
        runBlocking { repo.ensureDefaultProfile() }
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun `progress save, resume lookup, completion removal, and duplicate prevention`() = runBlocking {
        repo.saveWatchProgress(movie, positionMs = 120_000L, durationMs = 600_000L)
        fakeNowMs += 10_000L
        repo.saveWatchProgress(movie, positionMs = 240_000L, durationMs = 600_000L)

        val history = repo.watchHistory.first()
        assertEquals(1, history.size)
        val entry = history.first()
        assertEquals("movie_grace", entry.contentId)
        assertEquals("movie", entry.contentType)
        assertEquals(240_000L, entry.positionMs)
        assertEquals(600_000L, entry.durationMs)
        assertFalse(entry.completed)
        assertEquals(SyncRecordStatus.PENDING_UPLOAD, entry.syncStatus)
        assertEquals(240_000L, repo.getSavedPositionMs("movie_grace"))

        // Complete the movie (>= 92%): stays in Watch History, removed from Continue Watching, resume = 0
        fakeNowMs += 10_000L
        repo.saveWatchProgress(movie, positionMs = 580_000L, durationMs = 600_000L)
        assertEquals(1, repo.watchHistory.first().size)
        assertTrue(repo.watchHistory.first().first().completed)
        assertTrue(repo.continueWatching.first().isEmpty())
        assertEquals(0L, repo.getSavedPositionMs("movie_grace"))
    }

    @Test
    fun `episode-level progress preserved while continue watching deduplicates per series`() = runBlocking {
        repo.saveWatchProgress(ep1, positionMs = 150_000L, durationMs = 1_200_000L)
        fakeNowMs += 30_000L
        repo.saveWatchProgress(ep2, positionMs = 90_000L, durationMs = 1_200_000L)

        // Both episodes keep their individual progress in Watch History
        val history = repo.watchHistory.first()
        assertEquals(2, history.size)
        assertEquals(150_000L, repo.getSavedPositionMs("ep_s1e1"))
        assertEquals(90_000L, repo.getSavedPositionMs("ep_s1e2"))
        assertEquals("ep_s1e2", history.first().episodeId)
        assertEquals("S1 · E2", history.first().episodeLabel)

        // Continue Watching surfaces only the latest unfinished episode of series_faith
        val continueList = repo.continueWatching.first()
        assertEquals(1, continueList.size)
        assertEquals("ep_s1e2", continueList.first().contentId)
    }

    @Test
    fun `soft-delete tombstones hide removed history and clear all while tracking pending sync`() = runBlocking {
        repo.saveWatchProgress(movie, positionMs = 100_000L, durationMs = 500_000L)
        repo.saveWatchProgress(ep1, positionMs = 100_000L, durationMs = 500_000L)

        fakeNowMs += 5_000L
        repo.removeFromHistory("movie_grace")
        assertEquals(1, repo.watchHistory.first().size)
        assertEquals("ep_s1e1", repo.watchHistory.first().first().contentId)
        val rawMovie = db.watchHistoryDao().getRawById(UserDataRepository.DEFAULT_PROFILE_ID, "movie_grace")
        assertTrue(rawMovie?.isDeleted == true)
        assertEquals(SyncRecordStatus.PENDING_DELETE.id, rawMovie?.syncStatus)
        assertEquals(2, repo.syncSummary.first().pendingHistoryChanges)

        // Clear remaining history marks records deleted without resurrecting them in UI
        fakeNowMs += 5_000L
        repo.clearHistory()
        assertTrue(repo.watchHistory.first().isEmpty())
        assertTrue(repo.continueWatching.first().isEmpty())
        assertEquals(2, repo.syncSummary.first().pendingHistoryChanges)

        // Re-watching revives cleanly with PENDING_UPLOAD
        fakeNowMs += 5_000L
        repo.saveWatchProgress(movie, positionMs = 45_000L, durationMs = 500_000L)
        assertEquals(1, repo.watchHistory.first().size)
        assertEquals(SyncRecordStatus.PENDING_UPLOAD, repo.watchHistory.first().first().syncStatus)
    }

    @Test
    fun `my list preserves ids, avoids duplicates, tracks tombstones, and merges remote updates`() = runBlocking {
        assertTrue(repo.toggleMyList(movie))
        assertEquals(setOf("movie_grace"), repo.myListIds.first())
        assertEquals(1, repo.syncSummary.first().pendingMyListChanges)

        // Toggle off -> soft-deleted tombstone
        fakeNowMs += 5_000L
        assertFalse(repo.toggleMyList(movie))
        assertTrue(repo.myListIds.first().isEmpty())
        val raw = db.myListDao().getById(UserDataRepository.DEFAULT_PROFILE_ID, "movie_grace")
        assertTrue(raw?.isDeleted == true)
        assertEquals(SyncRecordStatus.PENDING_DELETE.id, raw?.syncStatus)

        // Remote newer save wins conflict merge
        val remoteSave = MyListSyncRecord(
            contentId = "movie_grace",
            title = movie.title,
            categoryId = movie.category.id,
            contentType = movie.contentType.raw,
            posterUrl = "",
            thumbnailUrl = "",
            artistOrCreator = "",
            durationSeconds = 3600L,
            addedAt = fakeNowMs + 10_000L,
            updatedAtMillis = fakeNowMs + 10_000L,
            syncStatus = SyncRecordStatus.SYNCED,
            isDeleted = false,
        )
        assertEquals(1, repo.mergeRemoteMyList(listOf(remoteSave)))
        assertEquals(setOf("movie_grace"), repo.myListIds.first())
    }

    @Test
    fun `checkpoint throttling saves efficiently and honors forced transitions`() {
        assertFalse(
            PlaybackSyncPolicy.shouldSaveCheckpoint(
                lastSavedPosMs = 10_000L,
                lastSavedAtMs = 1_000L,
                currentPosMs = 11_000L,
                currentDurMs = 600_000L,
                nowMs = 6_500L,
            ),
        )
        assertTrue(
            PlaybackSyncPolicy.shouldSaveCheckpoint(
                lastSavedPosMs = 10_000L,
                lastSavedAtMs = 1_000L,
                currentPosMs = 15_000L,
                currentDurMs = 600_000L,
                nowMs = 6_500L,
            ),
        )
        // Force save allows replay-from-start (0ms)
        assertTrue(
            PlaybackSyncPolicy.shouldSaveCheckpoint(
                lastSavedPosMs = 580_000L,
                lastSavedAtMs = 10_000L,
                currentPosMs = 0L,
                currentDurMs = 600_000L,
                nowMs = 10_500L,
                force = true,
            ),
        )
        // Newly crossed completion threshold triggers immediate save
        assertTrue(
            PlaybackSyncPolicy.shouldSaveCheckpoint(
                lastSavedPosMs = 500_000L,
                lastSavedAtMs = 10_000L,
                currentPosMs = 570_000L,
                currentDurMs = 600_000L,
                nowMs = 10_500L,
            ),
        )
    }

    @Test
    fun `watch history conflict resolution applies skew guard, completion safeguard, and last-write wins`() {
        val base = WatchHistorySyncRecord(
            contentId = "m1",
            contentType = "movie",
            episodeId = null,
            seriesId = null,
            seasonNumber = null,
            episodeNumber = null,
            title = "Movie",
            categoryId = ContentCategory.CHRISTIAN_MOVIES.id,
            posterUrl = "",
            thumbnailUrl = "",
            positionMs = 100_000L,
            durationMs = 500_000L,
            lastWatchedAt = 10_000L,
            completed = false,
            updatedAtMillis = 10_000L,
            syncStatus = SyncRecordStatus.PENDING_UPLOAD,
        )
        // Clock-skew tie: further remote progress wins
        val skewFurther = base.copy(positionMs = 150_000L, updatedAtMillis = 9_500L)
        val r1 = PlaybackSyncPolicy.resolveWatchHistoryConflict(base, skewFurther)
        assertEquals(SyncResolutionWinner.ACCEPT_REMOTE, r1.winner)
        assertEquals(150_000L, r1.resolved.positionMs)

        // Completed local record protected against older incomplete remote update
        val completedLocal = base.copy(positionMs = 490_000L, completed = true, lastWatchedAt = 20_000L, updatedAtMillis = 20_000L)
        val staleIncompleteRemote = base.copy(positionMs = 120_000L, completed = false, lastWatchedAt = 15_000L, updatedAtMillis = 25_000L)
        val r2 = PlaybackSyncPolicy.resolveWatchHistoryConflict(completedLocal, staleIncompleteRemote)
        assertEquals(SyncResolutionWinner.KEEP_LOCAL, r2.winner)

        // Genuinely newer remote completion wins
        val newerRemote = base.copy(positionMs = 495_000L, completed = true, lastWatchedAt = 40_000L, updatedAtMillis = 40_000L)
        val r3 = PlaybackSyncPolicy.resolveWatchHistoryConflict(base, newerRemote)
        assertEquals(SyncResolutionWinner.ACCEPT_REMOTE, r3.winner)
        assertTrue(r3.resolved.completed)
    }

    @Test
    fun `unconnected sync gateway stays honest about missing backend`() = runBlocking {
        val gateway = UnconnectedPlaybackSyncGateway()
        assertFalse(gateway.isBackendConfigured)
        assertFalse(gateway.isAuthenticated)
        assertTrue(gateway.pushWatchHistoryChanges(emptyList()).isFailure)
        assertTrue(gateway.pullWatchHistoryChanges(0L).isFailure)
        assertTrue(gateway.pushMyListChanges(emptyList()).isFailure)
        assertTrue(gateway.pullMyListChanges(0L).isFailure)
    }

    @Test
    fun `migration 14 to 15 preserves existing records and backfills sync and episode metadata`() {
        val dbName = "test_mig_14_15.db"
        val factory = FrameworkSQLiteOpenHelperFactory()
        val config = SupportSQLiteOpenHelper.Configuration.builder(context)
            .name(dbName)
            .callback(
                object : SupportSQLiteOpenHelper.Callback(14) {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        db.execSQL(
                            """
                            CREATE TABLE `local_catalog_cache` (
                                `contentId` TEXT NOT NULL PRIMARY KEY,
                                `contentType` TEXT NOT NULL,
                                `seasonNumber` INTEGER,
                                `episodeNumber` INTEGER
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
                    }

                    override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
                },
            )
            .build()
        val helper = factory.create(config)
        try {
            val sdb = helper.writableDatabase
            sdb.execSQL("INSERT INTO `local_catalog_cache` VALUES ('ep_legacy', 'episode', 2, 4)")
            sdb.execSQL("INSERT INTO `my_list` VALUES ('default_main_profile', 'mv_1', 'Legacy Movie', 'movies', 'movie', '', '', '', 3600, 12345)")
            sdb.execSQL("INSERT INTO `watch_history` VALUES ('default_main_profile', 'ep_legacy', 'ser_1', 'Legacy Ep', 'ai_bible_series', '', '', 55000, 600000, 67890, 0)")

            OttDatabase.MIGRATION_14_15.migrate(sdb)

            sdb.query("SELECT updatedAtMillis, syncStatus, isDeleted FROM `my_list` WHERE contentId = 'mv_1'").use { c ->
                assertTrue(c.moveToFirst())
                assertEquals(12345L, c.getLong(0))
                assertEquals("local_only", c.getString(1))
                assertEquals(0, c.getInt(2))
            }
            sdb.query("SELECT contentType, episodeId, seasonNumber, episodeNumber, updatedAtMillis, syncStatus, isDeleted, positionMs FROM `watch_history` WHERE contentId = 'ep_legacy'").use { c ->
                assertTrue(c.moveToFirst())
                assertEquals("episode", c.getString(0))
                assertEquals("ep_legacy", c.getString(1))
                assertEquals(2, c.getInt(2))
                assertEquals(4, c.getInt(3))
                assertEquals(67890L, c.getLong(4))
                assertEquals("local_only", c.getString(5))
                assertEquals(0, c.getInt(6))
                assertEquals(55000L, c.getLong(7))
            }
        } finally {
            helper.close()
            context.deleteDatabase(dbName)
        }
    }

    @Test
    fun `recently watched excludes active continue watching items and orders newest first`() = runBlocking {
        repo.saveWatchProgress(movie, positionMs = 590_000L, durationMs = 600_000L) // completed
        fakeNowMs += 5_000L
        repo.saveWatchProgress(ep1, positionMs = 180_000L, durationMs = 1_200_000L) // in progress
        fakeNowMs += 5_000L
        repo.saveWatchProgress(ep2, positionMs = 1_190_000L, durationMs = 1_200_000L) // completed

        val allRecent = repo.recentlyWatched.first()
        assertEquals(listOf("ep_s1e2", "ep_s1e1", "movie_grace"), allRecent.map { it.contentId })

        val continueIds = repo.continueWatching.first().map { it.contentId }.toSet()
        val distinctRecent = PlaybackSyncPolicy.buildRecentlyWatched(
            history = allRecent,
            excludeContentIds = continueIds,
            limit = 10,
        )
        assertEquals(listOf("ep_s1e2", "movie_grace"), distinctRecent.map { it.contentId })
    }

    @Test
    fun `zero position snapshot does not clobber saved progress and resetWatchProgress clears cleanly`() = runBlocking {
        repo.saveWatchProgress(movie, positionMs = 240_000L, durationMs = 600_000L)
        fakeNowMs += 5_000L

        // Uninitialized 0/0 snapshot must be ignored so user doesn't lose resume position
        repo.saveWatchProgress(movie, positionMs = 0L, durationMs = 0L)
        assertEquals(240_000L, repo.getSavedPositionMs("movie_grace"))

        // Explicit Start Over / Watch Again resets cleanly to 0ms and keeps duration
        fakeNowMs += 5_000L
        repo.resetWatchProgress(movie)
        val afterReset = repo.watchHistory.first().first { it.contentId == "movie_grace" }
        assertEquals(0L, afterReset.positionMs)
        assertEquals(600_000L, afterReset.durationMs)
        assertFalse(afterReset.completed)
        assertEquals(SyncRecordStatus.PENDING_UPLOAD, afterReset.syncStatus)
    }

    @Test
    fun `remaining duration label formats hours, minutes, seconds, and completed state`() {
        assertEquals("", PlaybackSyncPolicy.formatRemainingLabel(10_000L, 0L))
        assertEquals("Completed", PlaybackSyncPolicy.formatRemainingLabel(600_000L, 600_000L))
        assertEquals("1h 10m left", PlaybackSyncPolicy.formatRemainingLabel(0L, 4_200_000L))
        assertEquals("8m left", PlaybackSyncPolicy.formatRemainingLabel(120_000L, 600_000L))
        assertEquals("45s left", PlaybackSyncPolicy.formatRemainingLabel(15_000L, 60_000L))
    }

    @Test
    fun `syncPendingChanges stays disabled without backend and finalizes sync batches when connected`() = runBlocking {
        // Default unconnected repo must stay disabled and preserve pending local changes
        repo.saveWatchProgress(movie, positionMs = 150_000L, durationMs = 600_000L)
        val disabledResult = repo.syncPendingChanges()
        assertTrue(disabledResult is com.example.domain.model.SyncBatchResult.BackendDisabled)
        assertEquals(1, repo.syncSummary.first().pendingHistoryChanges)

        // With an in-memory test gateway, push marks SYNCED, purges synced tombstones, and merges pulls
        val pushedHistory = mutableListOf<WatchHistorySyncRecord>()
        val pushedMyList = mutableListOf<MyListSyncRecord>()
        val remoteOnlyHistory = WatchHistorySyncRecord(
            contentId = "ep_remote",
            contentType = "episode",
            episodeId = "ep_remote",
            seriesId = "series_remote",
            seasonNumber = 1,
            episodeNumber = 3,
            title = "Remote Episode",
            categoryId = ContentCategory.AI_BIBLE_SERIES.id,
            posterUrl = "",
            thumbnailUrl = "",
            positionMs = 200_000L,
            durationMs = 900_000L,
            lastWatchedAt = fakeNowMs + 50_000L,
            completed = false,
            updatedAtMillis = fakeNowMs + 50_000L,
            syncStatus = SyncRecordStatus.SYNCED,
        )
        val fakeGateway = object : com.example.domain.model.PlaybackSyncGateway {
            override val isBackendConfigured: Boolean = true
            override val isAuthenticated: Boolean = true
            override suspend fun pushWatchHistoryChanges(records: List<WatchHistorySyncRecord>): Result<List<String>> {
                pushedHistory.addAll(records)
                return Result.success(records.map { it.contentId })
            }
            override suspend fun pullWatchHistoryChanges(sinceEpochMs: Long): Result<List<WatchHistorySyncRecord>> =
                Result.success(listOf(remoteOnlyHistory))
            override suspend fun pushMyListChanges(records: List<MyListSyncRecord>): Result<List<String>> {
                pushedMyList.addAll(records)
                return Result.success(records.map { it.contentId })
            }
            override suspend fun pullMyListChanges(sinceEpochMs: Long): Result<List<MyListSyncRecord>> =
                Result.success(emptyList())
        }
        val syncedRepo = UserDataRepository(
            profileDao = db.profileDao(),
            myListDao = db.myListDao(),
            watchHistoryDao = db.watchHistoryDao(),
            playbackSyncGateway = fakeGateway,
            clock = { fakeNowMs + 60_000L },
        )
        syncedRepo.saveWatchProgress(ep1, positionMs = 90_000L, durationMs = 600_000L)
        syncedRepo.removeFromHistory("ep_s1e1")
        syncedRepo.toggleMyList(movie)
        syncedRepo.removeFromMyList("movie_grace")

        val result = syncedRepo.syncPendingChanges()
        assertTrue(result is com.example.domain.model.SyncBatchResult.Completed)
        val completed = result as com.example.domain.model.SyncBatchResult.Completed
        assertEquals(2, completed.pushedHistoryCount)
        assertEquals(1, completed.mergedHistoryCount)
        assertEquals(1, completed.pushedMyListCount)
        assertEquals(0, syncedRepo.syncSummary.first().totalPendingChanges)
        assertEquals(fakeNowMs + 60_000L, syncedRepo.syncSummary.first().lastSyncedAtMillis)
        // Tombstone purged after sync ack
        assertEquals(null, db.watchHistoryDao().getRawById(UserDataRepository.DEFAULT_PROFILE_ID, "ep_s1e1"))
        assertEquals(null, db.myListDao().getById(UserDataRepository.DEFAULT_PROFILE_ID, "movie_grace"))
        // Remote pull merged cleanly
        assertEquals(200_000L, syncedRepo.getSavedPositionMs("ep_remote"))
    }
}
