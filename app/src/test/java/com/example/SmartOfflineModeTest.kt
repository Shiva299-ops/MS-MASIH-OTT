package com.example

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.DownloadEntity
import com.example.data.local.OttDatabase
import com.example.data.network.ConnectivityStateMachine
import com.example.data.network.NetworkStatus
import com.example.data.repository.DownloadRepository
import com.example.data.repository.DownloadServiceBridge
import com.example.data.repository.UserDataRepository
import android.net.Uri
import androidx.media3.common.StreamKey
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSpec
import androidx.media3.exoplayer.offline.Download
import androidx.media3.exoplayer.offline.DownloadProgress
import androidx.media3.exoplayer.offline.DownloadRequest
import com.example.data.downloads.Media3DownloadEngine
import com.example.domain.model.CatalogItem
import java.io.File
import java.io.IOException
import com.example.domain.model.ContentCategory
import com.example.domain.model.ContentType
import com.example.domain.model.DeviceStorageSummary
import com.example.domain.model.DownloadItem
import com.example.domain.model.DownloadPolicy
import com.example.domain.model.DownloadQualityOption
import com.example.domain.model.DownloadStatus
import com.example.ui.navigation.MOBILE_ONLINE_ONLY_ROUTES
import com.example.ui.navigation.OttRoutes
import com.example.ui.navigation.shouldRedirectToDownloadsWhenOffline
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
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

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SmartOfflineModeTest {

    private lateinit var context: Context
    private lateinit var database: OttDatabase
    private lateinit var fakeBridge: FakeDownloadServiceBridge
    private val verifiedContentIds = mutableSetOf<String>()
    private var fakeAvailableBytes = 2L * 1024L * 1024L * 1024L // 2 GB free
    private var fakeTotalBytes = 16L * 1024L * 1024L * 1024L // 16 GB total
    private var fakeNow = 1_750_000_000_000L

    private lateinit var downloadRepository: DownloadRepository
    private lateinit var userDataRepository: UserDataRepository

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        database = Room.inMemoryDatabaseBuilder(context, OttDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        fakeBridge = FakeDownloadServiceBridge()
        verifiedContentIds.clear()
        fakeAvailableBytes = 2L * 1024L * 1024L * 1024L
        fakeNow = 1_750_000_000_000L

        downloadRepository = DownloadRepository(
            context = context,
            downloadDao = database.downloadDao(),
            serviceBridge = fakeBridge,
            mediaVerifier = { id, _ -> verifiedContentIds.contains(id) },
            storageReader = { fakeAvailableBytes to fakeTotalBytes },
            appBytesReader = { 0L },
            clock = { fakeNow },
        )
        userDataRepository = UserDataRepository(
            profileDao = database.profileDao(),
            myListDao = database.myListDao(),
            watchHistoryDao = database.watchHistoryDao(),
            clock = { fakeNow },
        )
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun connectivityStateMachine_supportsMobileData_debounce_andReconnect() {
        var now = 10_000L
        val machine = ConnectivityStateMachine(offlineDebounceMs = 1_500L, clock = { now })

        // Cellular validated internet must count as ONLINE
        val cell = machine.applyImmediate(hasInternet = true, isValidated = true, isWifi = false, isCellular = true, isMetered = true)
        assertEquals(NetworkStatus.ONLINE, cell.status)
        assertTrue(cell.isCellular)
        assertFalse(cell.isWifi)

        // Captive portal (unvalidated) requests debounce instead of instant flicker
        val needsDebounce = machine.onUpdate(hasInternet = true, isValidated = false, isWifi = true, isCellular = false, isMetered = false)
        assertTrue(needsDebounce)
        assertEquals(NetworkStatus.ONLINE, machine.snapshot.value.status)

        // Recover within debounce window -> stays ONLINE and clears pending offline
        now += 700L
        val recoverNeedsDebounce = machine.onUpdate(hasInternet = true, isValidated = true, isWifi = true, isCellular = false, isMetered = false)
        assertFalse(recoverNeedsDebounce)
        assertFalse(machine.hasPendingOffline())
        assertEquals(NetworkStatus.ONLINE, machine.snapshot.value.status)

        // Sustained disconnect -> transitions OFFLINE after debounce expires
        now += 1_000L
        assertTrue(machine.onUpdate(hasInternet = false, isValidated = false, isWifi = false, isCellular = false, isMetered = false))
        now += 1_000L
        assertFalse(machine.confirmOfflineIfDue())
        assertEquals(NetworkStatus.ONLINE, machine.snapshot.value.status)
        now += 600L
        assertTrue(machine.confirmOfflineIfDue())
        assertEquals(NetworkStatus.OFFLINE, machine.snapshot.value.status)

        // Reconnect returns to ONLINE immediately
        machine.onUpdate(hasInternet = true, isValidated = true, isWifi = false, isCellular = true, isMetered = true)
        assertEquals(NetworkStatus.ONLINE, machine.snapshot.value.status)
    }

    @Test
    fun grouping_handlesEmptyLibrary_seriesSeasons_andExcludesIncomplete() {
        val empty = DownloadPolicy.groupDownloads(emptyList(), nowMillis = fakeNow)
        assertFalse(empty.hasPlayableContent)
        assertTrue(empty.movies.isEmpty())
        assertTrue(empty.seriesGroups.isEmpty())
        assertTrue(empty.activeQueue.isEmpty())

        val items = listOf(
            DownloadItem(
                contentId = "mov_1", title = "Faith Feature", category = ContentCategory.CHRISTIAN_MOVIES,
                posterUrl = "", streamUrl = "https://cdn.example.com/mov1.mp4",
                bytesDownloaded = 50_000_000L, totalBytes = 50_000_000L,
                status = DownloadStatus.COMPLETED, isRightsCleared = true, isVerified = true, updatedAt = 50L,
            ),
            DownloadItem(
                contentId = "ep_s2e1", title = "Second Dawn", category = ContentCategory.AI_BIBLE_SERIES,
                posterUrl = "", streamUrl = "https://cdn.example.com/s2e1.mp4",
                bytesDownloaded = 20_000_000L, totalBytes = 20_000_000L,
                status = DownloadStatus.COMPLETED, isRightsCleared = true, isVerified = true, updatedAt = 40L,
                contentType = ContentType.EPISODE, seriesId = "ser_1", seriesTitle = "Chronicles",
                seasonNumber = 2, episodeNumber = 1,
            ),
            DownloadItem(
                contentId = "ep_s1e2", title = "Valley Crossing", category = ContentCategory.AI_BIBLE_SERIES,
                posterUrl = "", streamUrl = "https://cdn.example.com/s1e2.mp4",
                bytesDownloaded = 18_000_000L, totalBytes = 18_000_000L,
                status = DownloadStatus.COMPLETED, isRightsCleared = true, isVerified = true, updatedAt = 30L,
                contentType = ContentType.EPISODE, seriesId = "ser_1", seriesTitle = "Chronicles",
                seasonNumber = 1, episodeNumber = 2,
            ),
            DownloadItem(
                contentId = "ep_s1e1", title = "The Beginning", category = ContentCategory.AI_BIBLE_SERIES,
                posterUrl = "", streamUrl = "https://cdn.example.com/s1e1.mp4",
                bytesDownloaded = 19_000_000L, totalBytes = 19_000_000L,
                status = DownloadStatus.COMPLETED, isRightsCleared = true, isVerified = true, updatedAt = 20L,
                contentType = ContentType.EPISODE, seriesId = "ser_1", seriesTitle = "Chronicles",
                seasonNumber = 1, episodeNumber = 1,
            ),
            // Incomplete download must NOT be playable
            DownloadItem(
                contentId = "mov_downloading", title = "Halfway", category = ContentCategory.CHRISTIAN_MOVIES,
                posterUrl = "", streamUrl = "https://cdn.example.com/half.mp4",
                bytesDownloaded = 5_000_000L, totalBytes = 50_000_000L,
                status = DownloadStatus.DOWNLOADING, isRightsCleared = true, isVerified = false, updatedAt = 60L,
            ),
            // Completed but unverified/missing file must NOT be playable
            DownloadItem(
                contentId = "mov_unverified", title = "Corrupt", category = ContentCategory.CHRISTIAN_MOVIES,
                posterUrl = "", streamUrl = "https://cdn.example.com/corrupt.mp4",
                bytesDownloaded = 10_000_000L, totalBytes = 10_000_000L,
                status = DownloadStatus.COMPLETED, isRightsCleared = true, isVerified = false, updatedAt = 70L,
            ),
            // Expired licence goes into expiredItems, not playable
            DownloadItem(
                contentId = "mov_expired", title = "Expired DRM", category = ContentCategory.CHRISTIAN_MOVIES,
                posterUrl = "", streamUrl = "https://cdn.example.com/exp.mp4",
                bytesDownloaded = 10_000_000L, totalBytes = 10_000_000L,
                status = DownloadStatus.COMPLETED, isRightsCleared = true, isVerified = true,
                expiresAtMillis = fakeNow - 1_000L, isDrmProtected = true, updatedAt = 80L,
            ),
        )

        val grouped = DownloadPolicy.groupDownloads(items, nowMillis = fakeNow)
        assertEquals(listOf("mov_1"), grouped.movies.map { it.contentId })
        assertEquals(1, grouped.seriesGroups.size)
        val series = grouped.seriesGroups.first()
        assertEquals("Chronicles", series.seriesTitle)
        assertEquals(listOf(1, 2), series.seasons.map { it.seasonNumber })
        assertEquals(listOf("ep_s1e1", "ep_s1e2"), series.seasons[0].episodes.map { it.contentId })
        assertEquals(listOf("ep_s2e1"), series.seasons[1].episodes.map { it.contentId })
        assertEquals(setOf("mov_downloading", "mov_unverified"), grouped.activeQueue.map { it.contentId }.toSet())
        assertEquals(listOf("mov_expired"), grouped.expiredItems.map { it.contentId })
    }

    @Test
    fun singleProfileDownload_verifiesAndDeletesMedia3File() = runTest {
        userDataRepository.ensureDefaultProfile()
        val profileId = UserDataRepository.DEFAULT_PROFILE_ID

        val movie = CatalogItem(
            contentId = "mov_shared",
            title = "Grace Journey",
            category = ContentCategory.CHRISTIAN_MOVIES,
            videoUrl = "https://cdn.example.com/grace.mp4",
            isDownloadable = true,
        )

        // Queue on the single unified profile
        assertTrue(
            downloadRepository.queueIfLicensed(
                item = movie,
                profileId = profileId,
                wifiOnlyDownloads = true,
                isWifiConnected = true,
            ).isSuccess,
        )
        assertEquals(listOf("mov_shared"), fakeBridge.enqueuedIds)

        // Simulate Media3 completed & verified file on disk
        verifiedContentIds.add("mov_shared")
        database.downloadDao().updateTransferForAllOwners(
            contentId = "mov_shared",
            status = DownloadStatus.COMPLETED.raw,
            bytesDownloaded = 42_000_000L,
            totalBytes = 42_000_000L,
            isVerified = true,
            localPath = "media3://mov_shared",
            errorMessage = null,
            updatedAt = fakeNow,
        )
        assertNotNull(downloadRepository.findVerifiedOfflineDownload(profileId, "mov_shared"))

        // Re-requesting same title reuses verified entry without re-enqueueing
        assertTrue(downloadRepository.queueIfLicensed(movie, profileId = profileId).isSuccess)
        assertEquals(1, fakeBridge.enqueuedIds.size)

        // Deleting removes DB entry and purges unreferenced underlying Media3 file
        downloadRepository.deleteDownload(profileId, "mov_shared")
        assertNull(downloadRepository.getDownloadForProfile(profileId, "mov_shared"))
        assertEquals(listOf("mov_shared"), fakeBridge.removedIds)
    }

    @Test
    fun storageGuard_wifiOnly_localPreview_andMissingFileVerification() = runTest {
        userDataRepository.ensureDefaultProfile()

        // 1. LOCAL PREVIEW with no real URL is refused
        val previewItem = CatalogItem(
            contentId = "prev_1", title = "Preview Movie",
            isDownloadable = true, isLocalPreview = true, videoUrl = "",
        )
        assertTrue(downloadRepository.queueIfLicensed(previewItem).isFailure)
        assertTrue(fakeBridge.enqueuedIds.isEmpty())

        // 2. Insufficient storage refuses download
        val validItem = CatalogItem(
            contentId = "mov_big", title = "Big Feature",
            isDownloadable = true, videoUrl = "https://cdn.example.com/big.mp4",
        )
        fakeAvailableBytes = 50L * 1024L * 1024L
        val lowSpaceResult = downloadRepository.queueIfLicensed(validItem)
        assertTrue(lowSpaceResult.isFailure)

        // 3. Wi-Fi-only enabled while on mobile data keeps status QUEUED (not manual PAUSED) so Media3 auto-resumes on Wi-Fi
        fakeAvailableBytes = 2L * 1024L * 1024L * 1024L
        assertTrue(
            downloadRepository.queueIfLicensed(
                item = validItem,
                wifiOnlyDownloads = true,
                isWifiConnected = false,
            ).isSuccess,
        )
        val queued = downloadRepository.getDownloadForProfile(UserDataRepository.DEFAULT_PROFILE_ID, "mov_big")
        assertEquals(DownloadStatus.QUEUED, queued?.status)
        assertTrue(queued?.isWaitingForWifi == true)
        assertTrue(queued?.errorMessage?.contains("Wi-Fi", ignoreCase = true) == true)
        assertTrue(fakeBridge.pausedIds.isEmpty())

        // 4. Mark completed on DB without verified file on disk -> verifyCompletedDownloads demotes to FAILED
        database.downloadDao().updateTransferForAllOwners(
            contentId = "mov_big",
            status = DownloadStatus.COMPLETED.raw,
            bytesDownloaded = 12_000_000L,
            totalBytes = 12_000_000L,
            isVerified = true,
            localPath = "media3://mov_big",
            errorMessage = null,
            updatedAt = fakeNow,
        )
        downloadRepository.verifyCompletedDownloads()
        val afterVerify = downloadRepository.getDownloadForProfile(UserDataRepository.DEFAULT_PROFILE_ID, "mov_big")
        assertEquals(DownloadStatus.FAILED, afterVerify?.status)
        assertFalse(afterVerify?.isVerified ?: true)
    }

    @Test
    fun migration5To6_preservesExistingDownloadRowsUnderPrimaryProfile() {
        val dbName = "migration_5_6_test.db"
        context.deleteDatabase(dbName)
        val v5Db = SQLiteDatabase.openOrCreateDatabase(context.getDatabasePath(dbName), null)
        v5Db.execSQL(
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
        v5Db.execSQL(
            """
            INSERT INTO `downloads` VALUES (
                'legacy_mov_1', 'Legacy Movie', 'christian_movies', '',
                'https://cdn.example.com/legacy.mp4', 1000, 2000, 'paused', 1, 123456
            )
            """.trimIndent(),
        )
        v5Db.version = 5
        v5Db.close()

        val config = SupportSQLiteOpenHelper.Configuration.builder(context)
            .name(dbName)
            .callback(object : SupportSQLiteOpenHelper.Callback(6) {
                override fun onCreate(db: SupportSQLiteDatabase) {}
                override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) {
                    OttDatabase.MIGRATION_5_6.migrate(db)
                }
            })
            .build()
        val helper = FrameworkSQLiteOpenHelperFactory().create(config)
        val migrated = helper.writableDatabase
        migrated.query("SELECT profileId, contentId, title, status, isVerified, isDrmProtected FROM downloads").use { cursor ->
            assertTrue(cursor.moveToFirst())
            assertEquals("default_main_profile", cursor.getString(0))
            assertEquals("legacy_mov_1", cursor.getString(1))
            assertEquals("Legacy Movie", cursor.getString(2))
            assertEquals("paused", cursor.getString(3))
            assertEquals(0, cursor.getInt(4))
            assertEquals(0, cursor.getInt(5))
        }
        helper.close()
        context.deleteDatabase(dbName)
    }

    @Test
    fun offlineLibrary_directNonDrmDownload_doesNotExpire() {
        val item = DownloadItem(
            contentId = "direct_1",
            title = "Cleared Movie",
            category = ContentCategory.CHRISTIAN_MOVIES,
            posterUrl = "",
            streamUrl = "https://cdn.example.com/direct.mp4",
            bytesDownloaded = 25_000_000L,
            totalBytes = 25_000_000L,
            status = DownloadStatus.COMPLETED,
            isRightsCleared = true,
            isVerified = true,
            expiresAtMillis = null,
            isDrmProtected = false,
            updatedAt = fakeNow,
        )
        // Even 10 years later, cleared non-DRM direct download remains playable
        val tenYearsLater = fakeNow + 10L * 365L * 24L * 60L * 60L * 1_000L
        assertFalse(item.isExpired(tenYearsLater))
        assertTrue(item.isPlayableOffline(tenYearsLater))
    }

    @Test
    fun percentDownloaded_drivesAdaptiveProgressWhenContentLengthUnknown() {
        val hlsItem = DownloadItem(
            contentId = "hls_1",
            title = "Adaptive Series Ep",
            category = ContentCategory.AI_BIBLE_SERIES,
            posterUrl = "",
            streamUrl = "https://cdn.example.com/ep1.m3u8",
            bytesDownloaded = 15_000_000L,
            totalBytes = 0L, // Unknown content length typical for HLS/DASH
            status = DownloadStatus.DOWNLOADING,
            isRightsCleared = true,
            updatedAt = fakeNow,
            percentDownloaded = 42.5f,
        )
        assertTrue(hlsItem.hasDeterminateProgress)
        assertEquals(0.425f, hlsItem.progressFraction, 0.001f)
        assertEquals(42, hlsItem.progressPercentInt)

        val storage = DeviceStorageSummary(
            appDownloadsBytes = 2L * 1024L * 1024L * 1024L,
            availableDeviceBytes = 10L * 1024L * 1024L * 1024L,
            totalDeviceBytes = 16L * 1024L * 1024L * 1024L,
        )
        assertEquals(4L * 1024L * 1024L * 1024L, storage.otherUsedBytes)
        assertEquals(0.125f, storage.appDownloadsFraction, 0.001f)
        assertEquals(0.25f, storage.otherUsedFraction, 0.001f)
    }

    @Test
    fun offlineModeGrouping_hidesQueueAndExpired_andReportsHiddenCount() {
        val items = listOf(
            DownloadItem(
                contentId = "play_1", title = "Ready Movie", category = ContentCategory.CHRISTIAN_MOVIES,
                posterUrl = "", streamUrl = "https://cdn.example.com/m1.mp4",
                bytesDownloaded = 40_000_000L, totalBytes = 40_000_000L,
                status = DownloadStatus.COMPLETED, isRightsCleared = true, isVerified = true, updatedAt = 100L,
            ),
            DownloadItem(
                contentId = "queue_1", title = "Queued Ep", category = ContentCategory.AI_BIBLE_SERIES,
                posterUrl = "", streamUrl = "https://cdn.example.com/q1.m3u8",
                bytesDownloaded = 5_000_000L, totalBytes = 0L,
                status = DownloadStatus.QUEUED, isRightsCleared = true, isVerified = false, updatedAt = 90L,
            ),
            DownloadItem(
                contentId = "exp_1", title = "Expired", category = ContentCategory.CHRISTIAN_MOVIES,
                posterUrl = "", streamUrl = "https://cdn.example.com/e1.mp4",
                bytesDownloaded = 10_000_000L, totalBytes = 10_000_000L,
                status = DownloadStatus.COMPLETED, isRightsCleared = true, isVerified = true,
                expiresAtMillis = fakeNow - 1_000L, updatedAt = 80L,
            ),
        )
        val offlineGrouped = DownloadPolicy.groupDownloads(items, nowMillis = fakeNow, offlineMode = true)
        assertEquals(listOf("play_1"), offlineGrouped.movies.map { it.contentId })
        assertTrue(offlineGrouped.activeQueue.isEmpty())
        assertTrue(offlineGrouped.expiredItems.isEmpty())
        assertEquals(2, offlineGrouped.hiddenOfflinePendingCount)

        val onlineGrouped = DownloadPolicy.groupDownloads(items, nowMillis = fakeNow, offlineMode = false)
        assertEquals(1, onlineGrouped.activeQueue.size)
        assertEquals(1, onlineGrouped.expiredItems.size)
        assertEquals(0, onlineGrouped.hiddenOfflinePendingCount)
    }

    @Test
    fun bulkPauseResume_andBulkStorageDeletes_preserveRefCounting() = runTest {
        userDataRepository.ensureDefaultProfile()
        val profileId = UserDataRepository.DEFAULT_PROFILE_ID

        val ep1 = CatalogItem(
            contentId = "ser_ep1", title = "Episode 1", seriesId = "ser_bulk",
            contentType = ContentType.EPISODE, seasonNumber = 1, episodeNumber = 1,
            category = ContentCategory.AI_BIBLE_SERIES, isDownloadable = true,
            videoUrl = "https://cdn.example.com/s1e1.mp4",
        )
        val ep2 = CatalogItem(
            contentId = "ser_ep2", title = "Episode 2", seriesId = "ser_bulk",
            contentType = ContentType.EPISODE, seasonNumber = 1, episodeNumber = 2,
            category = ContentCategory.AI_BIBLE_SERIES, isDownloadable = true,
            videoUrl = "https://cdn.example.com/s1e2.mp4",
        )
        downloadRepository.queueIfLicensed(ep1, profileId)
        downloadRepository.queueIfLicensed(ep2, profileId)

        // Pause All pauses both queued items
        assertEquals(2, downloadRepository.pauseAll(profileId))
        assertEquals(setOf("ser_ep1", "ser_ep2"), fakeBridge.pausedIds.toSet())

        // Resume All resumes both paused items
        assertEquals(2, downloadRepository.resumeAll(profileId).getOrThrow())
        assertEquals(setOf("ser_ep1", "ser_ep2"), fakeBridge.resumedIds.toSet())

        // Complete both
        verifiedContentIds.addAll(listOf("ser_ep1", "ser_ep2"))
        listOf("ser_ep1", "ser_ep2").forEach { id ->
            database.downloadDao().updateTransferForAllOwners(
                contentId = id, status = DownloadStatus.COMPLETED.raw,
                bytesDownloaded = 20_000_000L, totalBytes = 20_000_000L,
                isVerified = true, localPath = "media3://$id", errorMessage = null,
                updatedAt = fakeNow, percentDownloaded = 100f,
            )
        }

        // Delete watched removes ep1 and frees its bytes
        val (deletedCount, freedBytes) = downloadRepository.deleteWatched(profileId, setOf("ser_ep1"))
        assertEquals(1, deletedCount)
        assertEquals(20_000_000L, freedBytes)
        assertEquals(listOf("ser_ep1"), fakeBridge.removedIds)

        // Delete series removes remaining ep2 and purges disk
        val seriesFreed = downloadRepository.deleteSeries(profileId, "ser_bulk")
        assertEquals(20_000_000L, seriesFreed)
        assertEquals(setOf("ser_ep1", "ser_ep2"), fakeBridge.removedIds.toSet())
    }

    @Test
    fun failedRetry_reEnqueuesOnceWithoutDoubleResumeCall() = runTest {
        userDataRepository.ensureDefaultProfile()
        val movie = CatalogItem(
            contentId = "mov_retry", title = "Retry Movie",
            isDownloadable = true, videoUrl = "https://cdn.example.com/retry.mp4",
        )
        downloadRepository.queueIfLicensed(movie)
        database.downloadDao().updateStatusForProfile(
            profileId = UserDataRepository.DEFAULT_PROFILE_ID,
            contentId = "mov_retry",
            status = DownloadStatus.FAILED.raw,
            errorMessage = "Network reset",
            updatedAt = fakeNow,
        )
        fakeBridge.enqueuedIds.clear()
        fakeBridge.resumedIds.clear()

        assertTrue(downloadRepository.resumeDownload(UserDataRepository.DEFAULT_PROFILE_ID, "mov_retry").isSuccess)
        assertEquals(listOf("mov_retry"), fakeBridge.enqueuedIds)
        assertTrue(fakeBridge.resumedIds.isEmpty())
    }

    @androidx.annotation.OptIn(UnstableApi::class)
    @Test
    fun qualitySelection_picksPreferredTrackOrFallsBackGracefully() {
        val options = listOf(
            DownloadQualityOption(id = "auto", label = "Auto (Recommended)", isAdaptiveAuto = true),
            DownloadQualityOption(id = "1080p", label = "1080p", height = 1080),
            DownloadQualityOption(id = "720p", label = "720p", height = 720),
        )
        assertEquals("720p", DownloadPolicy.selectDefaultQualityId(options, "720p"))
        assertEquals("auto", DownloadPolicy.selectDefaultQualityId(options, "4k"))
    }

    @Test
    fun migration9To10_addsDownloadMetadataColumnsAndPreservesExistingRows() {
        val dbName = "migration_9_10_test.db"
        context.deleteDatabase(dbName)
        val v9Db = SQLiteDatabase.openOrCreateDatabase(context.getDatabasePath(dbName), null)
        v9Db.execSQL(
            """
            CREATE TABLE `downloads` (
                `profileId` TEXT NOT NULL,
                `contentId` TEXT NOT NULL,
                `title` TEXT NOT NULL,
                `categoryId` TEXT NOT NULL,
                `posterUrl` TEXT NOT NULL,
                `streamUrl` TEXT NOT NULL,
                `bytesDownloaded` INTEGER NOT NULL,
                `totalBytes` INTEGER NOT NULL,
                `status` TEXT NOT NULL,
                `isRightsCleared` INTEGER NOT NULL,
                `updatedAt` INTEGER NOT NULL,
                `contentType` TEXT NOT NULL DEFAULT 'movie',
                `seriesId` TEXT,
                `seriesTitle` TEXT NOT NULL DEFAULT '',
                `seasonNumber` INTEGER,
                `episodeNumber` INTEGER,
                `durationSeconds` INTEGER NOT NULL DEFAULT 0,
                `localPath` TEXT NOT NULL DEFAULT '',
                `mimeType` TEXT NOT NULL DEFAULT '',
                `expiresAtMillis` INTEGER,
                `isDrmProtected` INTEGER NOT NULL DEFAULT 0,
                `isVerified` INTEGER NOT NULL DEFAULT 0,
                `errorMessage` TEXT,
                `queueOrder` INTEGER NOT NULL DEFAULT 0,
                `isKidsEligible` INTEGER NOT NULL DEFAULT 0,
                PRIMARY KEY(`profileId`, `contentId`)
            )
            """.trimIndent(),
        )
        v9Db.execSQL(
            """
            INSERT INTO `downloads` VALUES (
                'default_main_profile', 'existing_1', 'Saved Movie', 'christian_movies', '',
                'https://cdn.example.com/saved.mp4', 5000, 10000, 'completed', 1, 999,
                'movie', NULL, '', NULL, NULL, 120, 'media3://existing_1', 'video/mp4', NULL, 0, 1, NULL, 1, 1
            )
            """.trimIndent(),
        )
        v9Db.version = 9
        v9Db.close()

        val config = SupportSQLiteOpenHelper.Configuration.builder(context)
            .name(dbName)
            .callback(object : SupportSQLiteOpenHelper.Callback(10) {
                override fun onCreate(db: SupportSQLiteDatabase) {}
                override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) {
                    OttDatabase.MIGRATION_9_10.migrate(db)
                }
            })
            .build()
        val helper = FrameworkSQLiteOpenHelperFactory().create(config)
        val migrated = helper.writableDatabase
        migrated.query("SELECT contentId, title, percentDownloaded, qualityLabel, subtitleLocalUri, drmKeySetId, drmLicenseUrl FROM downloads").use { cursor ->
            assertTrue(cursor.moveToFirst())
            assertEquals("existing_1", cursor.getString(0))
            assertEquals("Saved Movie", cursor.getString(1))
            assertEquals(-1f, cursor.getFloat(2), 0.001f)
            assertEquals("", cursor.getString(3))
            assertEquals("", cursor.getString(4))
            assertEquals("", cursor.getString(5))
            assertEquals("", cursor.getString(6))
        }
        helper.close()
        context.deleteDatabase(dbName)
    }

    @Test
    @androidx.annotation.OptIn(UnstableApi::class)
    fun terminalNotificationKeys_clearedOnRetryAndDelete_soNextCompletionNotifiesAgain() = runTest {
        val notifications = mutableListOf<Pair<String, Boolean>>()
        val localRepo = DownloadRepository(
            context = context,
            downloadDao = database.downloadDao(),
            serviceBridge = fakeBridge,
            mediaVerifier = { _, _ -> true },
            storageReader = { 2_000_000_000L to 8_000_000_000L },
            terminalNotifier = { id, _, completed, _ -> notifications += id to completed },
            clock = { 1000L },
        )
        val item = CatalogItem(
            contentId = "notif_retry_1",
            title = "Grace Feature",
            category = ContentCategory.CHRISTIAN_MOVIES,
            isDownloadable = true,
            videoUrl = "https://cdn.example.com/v.mp4",
        )
        assertTrue(localRepo.queueIfLicensed(item, profileId = "p1").isSuccess)

        val request = DownloadRequest.Builder("notif_retry_1", Uri.parse(item.playableUrl)).build()
        val failedDl = Download(request, Download.STATE_FAILED, 1000L, 1000L, 100L, 0, Download.FAILURE_REASON_UNKNOWN, DownloadProgress().apply { bytesDownloaded = 100L; percentDownloaded = 10f })
        localRepo.syncDownloadState(failedDl, IOException("Network dropped"))
        assertEquals(listOf("notif_retry_1" to false), notifications)

        // Retry failed download and simulate completion -> MUST notify completion!
        assertTrue(localRepo.resumeDownload("p1", "notif_retry_1").isSuccess)
        val completedDl = Download(request, Download.STATE_COMPLETED, 1000L, 2000L, 5000L, 0, Download.FAILURE_REASON_NONE, DownloadProgress().apply { bytesDownloaded = 5000L; percentDownloaded = 100f })
        localRepo.syncDownloadState(completedDl, null)
        assertEquals(listOf("notif_retry_1" to false, "notif_retry_1" to true), notifications)
    }

    @Test
    @androidx.annotation.OptIn(UnstableApi::class)
    fun resumeFailed_preservesExistingMedia3StreamKeys() = runTest {
        val savedKeys = listOf(StreamKey(0, 1, 2))
        val localRepo = DownloadRepository(
            context = context,
            downloadDao = database.downloadDao(),
            serviceBridge = fakeBridge,
            mediaVerifier = { _, _ -> false },
            storageReader = { 2_000_000_000L to 8_000_000_000L },
            requestKeysReader = { id -> if (id == "hls_retry") savedKeys else emptyList() },
            clock = { 1000L },
        )
        database.downloadDao().upsert(
            DownloadEntity(
                profileId = "p1",
                contentId = "hls_retry",
                title = "HLS Film",
                categoryId = ContentCategory.CHRISTIAN_MOVIES.id,
                posterUrl = "",
                streamUrl = "https://cdn.example.com/master.m3u8",
                bytesDownloaded = 2000L,
                totalBytes = 10000L,
                status = DownloadStatus.FAILED.raw,
                isRightsCleared = true,
                updatedAt = 1000L,
                mimeType = "application/x-mpegURL",
                qualityLabel = "720p",
            ),
        )
        assertTrue(localRepo.resumeDownload("p1", "hls_retry").isSuccess)
        assertEquals(savedKeys, fakeBridge.lastEnqueuedStreamKeys["hls_retry"])
        assertTrue(fakeBridge.resumedIds.isEmpty())
    }

    @Test
    @androidx.annotation.OptIn(UnstableApi::class)
    fun reconcileMedia3Downloads_updatesRoomAfterAppRestart() = runTest {
        val localRepo = DownloadRepository(
            context = context,
            downloadDao = database.downloadDao(),
            serviceBridge = fakeBridge,
            mediaVerifier = { id, _ -> id == "ep_bg_done" },
            storageReader = { 2_000_000_000L to 8_000_000_000L },
            clock = { 5000L },
        )
        database.downloadDao().upsert(
            DownloadEntity(
                profileId = "p1",
                contentId = "ep_bg_done",
                title = "Background Episode",
                categoryId = ContentCategory.AI_BIBLE_SERIES.id,
                posterUrl = "",
                streamUrl = "https://cdn.example.com/ep.mp4",
                bytesDownloaded = 1000L,
                totalBytes = 5000L,
                status = DownloadStatus.DOWNLOADING.raw,
                isRightsCleared = true,
                updatedAt = 1000L,
            ),
        )
        val req = DownloadRequest.Builder("ep_bg_done", Uri.parse("https://cdn.example.com/ep.mp4")).build()
        val completed = Download(req, Download.STATE_COMPLETED, 1000L, 4000L, 5000L, 0, Download.FAILURE_REASON_NONE, DownloadProgress().apply { bytesDownloaded = 5000L; percentDownloaded = 100f })
        localRepo.reconcileMedia3Downloads(listOf(completed))

        val restored = database.downloadDao().getForProfile("p1", "ep_bg_done")!!
        assertEquals(DownloadStatus.COMPLETED.raw, restored.status)
        assertTrue(restored.isVerified)
        assertEquals(100f, restored.percentDownloaded, 0.01f)
        assertEquals(5000L, restored.bytesDownloaded)
    }

    @Test
    @androidx.annotation.OptIn(UnstableApi::class)
    fun deleteSeries_freedBytes_respectsSharedProfileRefCounting() = runTest {
        val epShared = DownloadEntity(
            profileId = "p1",
            contentId = "ser_ep_shared",
            title = "Ep 1",
            categoryId = ContentCategory.AI_BIBLE_SERIES.id,
            posterUrl = "",
            streamUrl = "https://cdn.example.com/ep1.mp4",
            bytesDownloaded = 1_000_000L,
            totalBytes = 1_000_000L,
            status = DownloadStatus.COMPLETED.raw,
            isRightsCleared = true,
            updatedAt = 100L,
            seriesId = "series_alpha",
            isVerified = true,
        )
        val epUnique = epShared.copy(profileId = "p1", contentId = "ser_ep_unique", bytesDownloaded = 2_000_000L, totalBytes = 2_000_000L)
        database.downloadDao().upsert(epShared)
        database.downloadDao().upsert(epShared.copy(profileId = "p2"))
        database.downloadDao().upsert(epUnique)

        val freed = downloadRepository.deleteSeries("p1", "series_alpha")
        assertEquals(2_000_000L, freed)
        assertEquals(listOf("ser_ep_unique"), fakeBridge.removedIds)
        assertNotNull(database.downloadDao().getForProfile("p2", "ser_ep_shared"))
    }

    @Test
    @androidx.annotation.OptIn(UnstableApi::class)
    fun offlineDataSource_allowsAppPrivateFile_andBlocksHttps() {
        val subDir = File(context.filesDir, "download_subtitles").apply { mkdirs() }
        val subFile = File(subDir, "test_sub.vtt").apply {
            writeText("WEBVTT\n\n00:00:00.000 --> 00:00:02.000\nGrace and Peace\n")
        }
        val factory = Media3DownloadEngine.AppPrivateFileOnlyDataSourceFactory(context.filesDir)
        val ds = factory.createDataSource()
        try {
            val len = ds.open(DataSpec(Uri.fromFile(subFile)))
            val buf = ByteArray(len.toInt())
            val read = ds.read(buf, 0, buf.size)
            assertTrue(read > 0)
            assertTrue(String(buf, 0, read).contains("Grace and Peace"))
        } finally {
            ds.close()
        }

        val netDs = factory.createDataSource()
        var blocked = false
        try {
            netDs.open(DataSpec(Uri.parse("https://cdn.example.com/blocked.mp4")))
        } catch (_: IOException) {
            blocked = true
        } finally {
            netDs.close()
        }
        assertTrue("Offline DataSource must reject HTTPS reads", blocked)
        subFile.delete()
    }

    @Test
    fun offlineMode_allowsLocalAndBundledRoutesWithoutRedirect() {
        val localAndBundledRoutes = listOf(
            OttRoutes.PROFILE,
            OttRoutes.WATCH_HISTORY,
            OttRoutes.MY_LIST,
            OttRoutes.NOTIFICATIONS,
            OttRoutes.NOTIFICATION_SETTINGS,
            OttRoutes.SUBSCRIPTION,
            OttRoutes.ACTIVATION,
            OttRoutes.MANAGE_DEVICES,
            OttRoutes.PRIVACY,
            OttRoutes.TERMS,
            OttRoutes.SETUP_STATUS,
            OttRoutes.DOWNLOADS,
            OttRoutes.HELP,
            OttRoutes.HELP_FAQ,
            OttRoutes.HELP_TOPICS,
            OttRoutes.HELP_TOPIC_DETAIL,
            OttRoutes.CONTACT_SUPPORT,
            OttRoutes.PLAYBACK_REPORTS,
            OttRoutes.DETAIL,
            OttRoutes.PLAYER,
        )

        localAndBundledRoutes.forEach { route ->
            assertFalse(
                "Route $route must not be in MOBILE_ONLINE_ONLY_ROUTES",
                route in MOBILE_ONLINE_ONLY_ROUTES,
            )
            assertFalse(
                "Route $route must remain accessible offline",
                shouldRedirectToDownloadsWhenOffline(isOffline = true, currentRoute = route),
            )
        }
    }

    @Test
    fun offlineMode_redirectsOnlyOnlineRequiringRoutes() {
        val expectedOnlineRoutes = setOf(
            OttRoutes.HOME,
            OttRoutes.SEARCH,
            OttRoutes.NEW_HOT,
            OttRoutes.TV_ACTIVATION,
        )

        assertEquals(expectedOnlineRoutes, MOBILE_ONLINE_ONLY_ROUTES)
        expectedOnlineRoutes.forEach { route ->
            assertTrue(
                "Route $route must redirect to Downloads when offline",
                shouldRedirectToDownloadsWhenOffline(isOffline = true, currentRoute = route),
            )
        }
    }

    @Test
    fun onlineMode_neverRedirectsAnyRoute() {
        val allCheckedRoutes = MOBILE_ONLINE_ONLY_ROUTES + setOf(
            OttRoutes.PROFILE,
            OttRoutes.WATCH_HISTORY,
            OttRoutes.MY_LIST,
            OttRoutes.PRIVACY,
            OttRoutes.TERMS,
            OttRoutes.SETUP_STATUS,
            OttRoutes.DOWNLOADS,
            OttRoutes.HELP,
            OttRoutes.CONTACT_SUPPORT,
            OttRoutes.PLAYBACK_REPORTS,
            OttRoutes.DETAIL,
            OttRoutes.PLAYER,
        )

        allCheckedRoutes.forEach { route ->
            assertFalse(
                "Route $route must not redirect when online",
                shouldRedirectToDownloadsWhenOffline(isOffline = false, currentRoute = route),
            )
        }
    }

    @androidx.annotation.OptIn(UnstableApi::class)
    private class FakeDownloadServiceBridge : DownloadServiceBridge {
        val enqueuedIds = mutableListOf<String>()
        val lastEnqueuedStreamKeys = mutableMapOf<String, List<StreamKey>>()
        val pausedIds = mutableListOf<String>()
        val resumedIds = mutableListOf<String>()
        val removedIds = mutableListOf<String>()
        var lastWifiOnly: Boolean? = null

        override fun enqueue(
            contentId: String,
            streamUrl: String,
            mimeType: String?,
            streamKeys: List<StreamKey>,
            keySetId: ByteArray?,
        ) {
            enqueuedIds += contentId
            lastEnqueuedStreamKeys[contentId] = streamKeys
        }

        override fun pause(contentId: String) {
            pausedIds += contentId
        }

        override fun resume(contentId: String) {
            resumedIds += contentId
        }

        override fun remove(contentId: String) {
            removedIds += contentId
        }

        override fun updateWifiOnlyRequirement(wifiOnly: Boolean) {
            lastWifiOnly = wifiOnly
        }
    }
}
