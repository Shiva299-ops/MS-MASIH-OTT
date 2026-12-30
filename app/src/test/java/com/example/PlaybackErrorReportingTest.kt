package com.example

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.OttDatabase
import com.example.data.repository.PlaybackReportRepository
import com.example.domain.model.LocalOnlyPlaybackReportGateway
import com.example.domain.model.PlaybackDiagnosticsSnapshot
import com.example.domain.model.PlaybackErrorReportPolicy
import com.example.domain.model.PlaybackIssueCategory
import com.example.domain.model.PlaybackReportSource
import com.example.domain.model.PlaybackReportStatus
import com.example.domain.model.ReportValidationResult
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
class PlaybackErrorReportingTest {

    private lateinit var context: Context
    private lateinit var database: OttDatabase
    private var currentTime = 1_700_000_000_000L
    private lateinit var repository: PlaybackReportRepository

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        database = Room.inMemoryDatabaseBuilder(context, OttDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        currentTime = 1_700_000_000_000L
        repository = PlaybackReportRepository(
            dao = database.playbackReportDao(),
            backendGateway = LocalOnlyPlaybackReportGateway(),
            clock = { currentTime++ },
        )
    }

    @After
    fun tearDown() {
        database.close()
    }

    private fun sampleDiagnostics(
        contentId: String = "prev_movie_grace",
        contentTitle: String = "Grace Beyond the Storm",
        sessionId: String = "SES-1001",
        errorCode: Int? = null,
        errorName: String = "",
    ) = PlaybackDiagnosticsSnapshot(
        contentId = contentId,
        contentTitle = contentTitle,
        playbackSessionId = sessionId,
        playerState = "Playing",
        selectedVideoQuality = "1080p",
        selectedAudioLanguage = "English",
        selectedSubtitleLanguage = "Hindi",
        errorCode = errorCode,
        errorName = errorName,
        appVersion = "1.0.0",
        androidOsVersion = "Android 15 (API 35)",
    )

    @Test
    fun categories_includeAllEightRequiredTypesAndFallback() {
        assertEquals(8, PlaybackIssueCategory.entries.size)
        val labels = PlaybackIssueCategory.entries.map { it.label }
        assertTrue(labels.contains("Video Not Playing"))
        assertTrue(labels.contains("Buffering or Loading Problem"))
        assertTrue(labels.contains("Audio Problem"))
        assertTrue(labels.contains("Subtitle Problem"))
        assertTrue(labels.contains("Video Quality Problem"))
        assertTrue(labels.contains("Playback Freezing"))
        assertTrue(labels.contains("Video Suddenly Stopping"))
        assertTrue(labels.contains("Other Problem"))

        assertEquals(PlaybackIssueCategory.AUDIO_PROBLEM, PlaybackIssueCategory.fromId("audio_problem"))
        assertEquals(PlaybackIssueCategory.OTHER, PlaybackIssueCategory.fromId("unknown_category"))
        assertEquals(PlaybackIssueCategory.OTHER, PlaybackIssueCategory.fromId(null))
    }

    @Test
    fun mapMedia3ErrorCodeToCategory_classifiesAccurately() {
        assertEquals(
            PlaybackIssueCategory.BUFFERING_LOADING,
            PlaybackErrorReportPolicy.mapMedia3ErrorCodeToCategory(PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT),
        )
        assertEquals(
            PlaybackIssueCategory.BUFFERING_LOADING,
            PlaybackErrorReportPolicy.mapMedia3ErrorCodeToCategory(PlaybackException.ERROR_CODE_TIMEOUT),
        )
        assertEquals(
            PlaybackIssueCategory.VIDEO_NOT_PLAYING,
            PlaybackErrorReportPolicy.mapMedia3ErrorCodeToCategory(PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS),
        )
        assertEquals(
            PlaybackIssueCategory.VIDEO_NOT_PLAYING,
            PlaybackErrorReportPolicy.mapMedia3ErrorCodeToCategory(PlaybackException.ERROR_CODE_PARSING_MANIFEST_MALFORMED),
        )
        assertEquals(
            PlaybackIssueCategory.AUDIO_PROBLEM,
            PlaybackErrorReportPolicy.mapMedia3ErrorCodeToCategory(PlaybackException.ERROR_CODE_AUDIO_TRACK_INIT_FAILED),
        )
        assertEquals(
            PlaybackIssueCategory.VIDEO_QUALITY_PROBLEM,
            PlaybackErrorReportPolicy.mapMedia3ErrorCodeToCategory(PlaybackException.ERROR_CODE_DECODER_INIT_FAILED),
        )
        assertEquals(
            PlaybackIssueCategory.VIDEO_STOPPING,
            PlaybackErrorReportPolicy.mapMedia3ErrorCodeToCategory(PlaybackException.ERROR_CODE_BEHIND_LIVE_WINDOW),
        )
        assertEquals(
            PlaybackIssueCategory.OTHER,
            PlaybackErrorReportPolicy.mapMedia3ErrorCodeToCategory(999_999),
        )
    }

    @Test
    fun formatPlayerState_handlesAllStates() {
        assertEquals("Error", PlaybackErrorReportPolicy.formatPlayerState(Player.STATE_READY, isPlaying = false, isBuffering = false, hasError = true))
        assertEquals("Buffering", PlaybackErrorReportPolicy.formatPlayerState(Player.STATE_BUFFERING, isPlaying = false, isBuffering = false))
        assertEquals("Ended", PlaybackErrorReportPolicy.formatPlayerState(Player.STATE_ENDED, isPlaying = false, isBuffering = false))
        assertEquals("Idle", PlaybackErrorReportPolicy.formatPlayerState(Player.STATE_IDLE, isPlaying = false, isBuffering = false))
        assertEquals("Playing", PlaybackErrorReportPolicy.formatPlayerState(Player.STATE_READY, isPlaying = true, isBuffering = false))
        assertEquals("Paused", PlaybackErrorReportPolicy.formatPlayerState(Player.STATE_READY, isPlaying = false, isBuffering = false))
    }

    @Test
    fun validation_rejectsBlankTitleAndOverlongDescription_andAcceptsOptionalBlank() {
        val missingTitle = PlaybackErrorReportPolicy.validateManualReport(
            contentId = "id_1",
            contentTitle = "   ",
            description = "Some issue",
        )
        assertTrue(missingTitle is ReportValidationResult.Invalid)

        val missingId = PlaybackErrorReportPolicy.validateManualReport(
            contentId = "",
            contentTitle = "Title",
            description = "",
        )
        assertTrue(missingId is ReportValidationResult.Invalid)

        val tooLong = PlaybackErrorReportPolicy.validateManualReport(
            contentId = "id_1",
            contentTitle = "Title",
            description = "a".repeat(PlaybackErrorReportPolicy.MAX_DESCRIPTION_LENGTH + 1),
        )
        assertTrue(tooLong is ReportValidationResult.Invalid)

        val validEmpty = PlaybackErrorReportPolicy.validateManualReport(
            contentId = "id_1",
            contentTitle = "Title",
            description = "   ",
        )
        assertTrue(validEmpty is ReportValidationResult.Valid)
        assertEquals("", (validEmpty as ReportValidationResult.Valid).sanitizedDescription)
    }

    @Test
    fun sanitizeDiagnosticText_scrubsUrlsTokensAndPasswords() {
        val raw = "Failed at https://cdn.example.com/private/video.m3u8?sig=abc token=XYZ123 password=mySecretValue Bearer eyJhbGciOiJIUzI1NiJ9"
        val cleaned = PlaybackErrorReportPolicy.sanitizeDiagnosticText(raw)

        assertFalse(cleaned.contains("https://cdn.example.com"))
        assertFalse(cleaned.contains("XYZ123"))
        assertFalse(cleaned.contains("mySecretValue"))
        assertFalse(cleaned.contains("eyJhbGciOiJIUzI1NiJ9"))
        assertTrue(cleaned.contains("[redacted-url]"))
        assertTrue(cleaned.contains("token=[redacted]"))
        assertTrue(cleaned.contains("password=[redacted]"))
        assertTrue(cleaned.contains("Bearer [redacted]"))
    }

    @Test
    fun submitManualReport_persistsLocallyWithFullDiagnosticsAndLocalOnlyStatus() = runTest {
        assertFalse(repository.isBackendConfigured)

        val result = repository.submitManualReport(
            diagnostics = sampleDiagnostics(),
            category = PlaybackIssueCategory.SUBTITLE_PROBLEM,
            description = "Hindi subtitles lag behind at 04:10. Seen on https://internal.example/stream token=secret99",
        )

        assertTrue(result.isSuccess)
        val saved = result.getOrThrow()
        assertEquals(PlaybackIssueCategory.SUBTITLE_PROBLEM, saved.category)
        assertEquals(PlaybackReportStatus.SAVED_LOCALLY, saved.status)
        assertEquals(PlaybackReportSource.MANUAL_USER, saved.source)
        assertTrue(saved.isLocalOnly)
        assertEquals("SES-1001", saved.playbackSessionId)
        assertEquals("1080p", saved.selectedVideoQuality)
        assertEquals("English", saved.selectedAudioLanguage)
        assertEquals("Hindi", saved.selectedSubtitleLanguage)
        assertEquals("1.0.0", saved.appVersion)
        assertEquals("Android 15 (API 35)", saved.androidOsVersion)
        assertFalse(saved.description.contains("internal.example"))
        assertFalse(saved.description.contains("secret99"))

        val stored = repository.reports.first()
        assertEquals(1, stored.size)
        assertEquals(saved.reportId, stored.first().reportId)
        assertEquals(1, repository.reportCount.first())
    }

    @Test
    fun recordAutomaticPlayerError_deduplicatesWithinSessionAndRecordsDistinctErrors() = runTest {
        val diag = sampleDiagnostics(sessionId = "SES-AUTO-1")

        // First timeout error is persisted
        val first = repository.recordAutomaticPlayerError(
            diagnostics = diag,
            errorCode = PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT,
            errorName = "ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT",
            rawErrorMessage = "Timed out fetching https://stream.example.com/a.m3u8",
        ).getOrThrow()
        assertNotNull(first)
        assertEquals(PlaybackIssueCategory.BUFFERING_LOADING, first!!.category)
        assertEquals(PlaybackReportSource.AUTOMATIC_PLAYER_ERROR, first.source)
        assertEquals(PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT, first.errorCode)
        assertEquals("Error", first.playerState)
        assertFalse(first.description.contains("stream.example.com"))

        // Duplicate error in same session + content + code is ignored
        val duplicate = repository.recordAutomaticPlayerError(
            diagnostics = diag,
            errorCode = PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT,
            errorName = "ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT",
            rawErrorMessage = "Retry timed out again",
        ).getOrThrow()
        assertNull(duplicate)

        // Different error code in same session IS recorded
        val differentCode = repository.recordAutomaticPlayerError(
            diagnostics = diag,
            errorCode = PlaybackException.ERROR_CODE_AUDIO_TRACK_INIT_FAILED,
            errorName = "ERROR_CODE_AUDIO_TRACK_INIT_FAILED",
            rawErrorMessage = "Audio init failed",
        ).getOrThrow()
        assertNotNull(differentCode)
        assertEquals(PlaybackIssueCategory.AUDIO_PROBLEM, differentCode!!.category)

        // Same error code in a NEW session IS recorded
        val newSession = repository.recordAutomaticPlayerError(
            diagnostics = sampleDiagnostics(sessionId = "SES-AUTO-2"),
            errorCode = PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT,
            errorName = "ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT",
            rawErrorMessage = "New session timeout",
        ).getOrThrow()
        assertNotNull(newSession)

        val all = repository.reports.first()
        assertEquals(3, all.size)
        // Ordered newest first
        assertTrue(all[0].timestampMillis > all[1].timestampMillis)
        assertTrue(all[1].timestampMillis > all[2].timestampMillis)
    }

    @Test
    fun deleteReportAndDeleteAll_removeExpectedLocalRecords() = runTest {
        val r1 = repository.submitManualReport(sampleDiagnostics(contentId = "c1", contentTitle = "Movie A"), PlaybackIssueCategory.AUDIO_PROBLEM, "No sound").getOrThrow()
        val r2 = repository.submitManualReport(sampleDiagnostics(contentId = "c2", contentTitle = "Movie B"), PlaybackIssueCategory.PLAYBACK_FREEZING, "Froze").getOrThrow()

        assertEquals(2, repository.reportCount.first())

        repository.deleteReport(r1.reportId)
        val remaining = repository.reports.first()
        assertEquals(1, remaining.size)
        assertEquals(r2.reportId, remaining.first().reportId)

        repository.deleteAllReports()
        assertEquals(0, repository.reportCount.first())
        assertTrue(repository.reports.first().isEmpty())
    }

    @Test
    fun localOnlyGateway_reportsUnconfiguredAndDoesNotClaimRemoteDelivery() = runTest {
        val gateway = LocalOnlyPlaybackReportGateway()
        assertFalse(gateway.isBackendConfigured)

        val report = repository.submitManualReport(
            diagnostics = sampleDiagnostics(),
            category = PlaybackIssueCategory.OTHER,
            description = "Test",
        ).getOrThrow()

        val sendResult = gateway.submitReport(report)
        assertTrue(sendResult.isFailure)
        assertTrue(sendResult.exceptionOrNull()?.message?.contains("not connected", ignoreCase = true) == true)
    }

    @Test
    fun migration11To12_createsPlaybackReportsTableAndIndexesWithoutDataLoss() {
        val dbFile = context.getDatabasePath("test_migration_11_12.db")
        if (dbFile.exists()) dbFile.delete()

        val helper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(dbFile.name)
                .callback(object : SupportSQLiteOpenHelper.Callback(11) {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        db.execSQL(
                            """
                            CREATE TABLE IF NOT EXISTS `user_profiles` (
                                `profileId` TEXT NOT NULL,
                                `name` TEXT NOT NULL,
                                PRIMARY KEY(`profileId`)
                            )
                            """.trimIndent(),
                        )
                        db.execSQL("INSERT INTO `user_profiles` (`profileId`, `name`) VALUES ('default_main_profile', 'Main Viewer')")
                    }

                    override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
                })
                .build(),
        )

        val writableDb = helper.writableDatabase
        try {
            OttDatabase.MIGRATION_11_12.migrate(writableDb)

            // Existing v11 profile row is preserved
            writableDb.query("SELECT `name` FROM `user_profiles` WHERE `profileId` = 'default_main_profile'").use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals("Main Viewer", cursor.getString(0))
            }

            // New playback_reports table exists and accepts inserts
            writableDb.execSQL(
                """
                INSERT INTO `playback_reports` (
                    `reportId`, `dedupeKey`, `playbackSessionId`, `contentId`, `contentTitle`,
                    `categoryId`, `description`, `errorCode`, `errorName`, `playerState`,
                    `selectedVideoQuality`, `selectedAudioLanguage`, `selectedSubtitleLanguage`,
                    `appVersion`, `androidOsVersion`, `timestampMillis`, `statusId`, `sourceId`, `isLocalOnly`
                ) VALUES (
                    'RPT-1', 'manual::RPT-1', 'SES-1', 'c1', 'Title',
                    'audio_problem', 'Muted', NULL, '', 'Playing',
                    '1080p', 'English', 'Off', '1.0', 'Android 15', 1700000000000, 'saved_locally', 'manual', 1
                )
                """.trimIndent(),
            )
            writableDb.query("SELECT COUNT(*) FROM `playback_reports`").use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals(1, cursor.getInt(0))
            }

            // Both indexes created
            val indexNames = mutableSetOf<String>()
            writableDb.query("PRAGMA index_list(`playback_reports`)").use { cursor ->
                val nameCol = cursor.getColumnIndexOrThrow("name")
                while (cursor.moveToNext()) {
                    indexNames.add(cursor.getString(nameCol))
                }
            }
            assertTrue(indexNames.contains("index_playback_reports_timestampMillis"))
            assertTrue(indexNames.contains("index_playback_reports_dedupeKey"))
        } finally {
            helper.close()
            SQLiteDatabase.deleteDatabase(dbFile)
        }
    }
}
