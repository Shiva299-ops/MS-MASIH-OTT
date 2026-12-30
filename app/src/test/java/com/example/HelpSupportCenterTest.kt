package com.example

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.OttDatabase
import com.example.data.repository.PlaybackReportRepository
import com.example.data.repository.SupportRepository
import com.example.domain.model.FaqCategory
import com.example.domain.model.HelpSupportContent
import com.example.domain.model.LocalOnlyPlaybackReportGateway
import com.example.domain.model.LocalOnlySupportGateway
import com.example.domain.model.PlaybackDiagnosticsSnapshot
import com.example.domain.model.PlaybackIssueCategory
import com.example.domain.model.SupportSubmissionStatus
import com.example.domain.model.SupportValidationResult
import com.example.ui.screens.readInstalledAboutInfo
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
class HelpSupportCenterTest {

    private lateinit var context: Context
    private lateinit var database: OttDatabase
    private var currentTime = 1_700_000_000_000L
    private lateinit var supportRepository: SupportRepository
    private lateinit var playbackReportRepository: PlaybackReportRepository

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        database = Room.inMemoryDatabaseBuilder(context, OttDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        currentTime = 1_700_000_000_000L
        supportRepository = SupportRepository(
            dao = database.supportMessageDao(),
            backendGateway = LocalOnlySupportGateway(),
            clock = { currentTime++ },
        )
        playbackReportRepository = PlaybackReportRepository(
            dao = database.playbackReportDao(),
            backendGateway = LocalOnlyPlaybackReportGateway(),
            clock = { currentTime++ },
        )
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun faqs_coverAllEightRequiredCategoriesWithSearchAndFallback() {
        assertEquals(8, FaqCategory.entries.size)
        val expectedLabels = listOf(
            "Getting Started",
            "Account & Profile",
            "Video Playback",
            "Downloads & Offline Viewing",
            "Search & Discovery",
            "Chromecast & TV Support",
            "Notifications",
            "General App Information",
        )
        expectedLabels.forEach { label ->
            assertTrue("Missing FAQ category $label", FaqCategory.entries.any { it.label == label })
        }

        FaqCategory.entries.forEach { cat ->
            val items = HelpSupportContent.faqsForCategory(cat)
            assertTrue("Category ${cat.label} should have at least 2 FAQs", items.size >= 2)
        }

        val castResults = HelpSupportContent.searchFaqs("Chromecast")
        assertTrue(castResults.isNotEmpty())
        assertTrue(castResults.all { it.category == FaqCategory.CHROMECAST_TV || it.answer.contains("Chromecast", ignoreCase = true) })

        val scopedResults = HelpSupportContent.searchFaqs("Photo Picker", FaqCategory.ACCOUNT_PROFILE)
        assertTrue(scopedResults.isNotEmpty())
        assertTrue(scopedResults.all { it.category == FaqCategory.ACCOUNT_PROFILE })

        assertEquals(FaqCategory.GETTING_STARTED, FaqCategory.fromId("unknown_id"))
        assertEquals(FaqCategory.NOTIFICATIONS, FaqCategory.fromId("notifications"))
    }

    @Test
    fun helpContent_containsNoInventedContactEmailPhoneOrFakeUrls() {
        val emailRegex = Regex("[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}")
        val phoneRegex = Regex("\\+?\\d[\\d\\s-]{7,}\\d")
        val urlRegex = Regex("https?://\\S+", RegexOption.IGNORE_CASE)

        val allText = buildString {
            HelpSupportContent.faqs.forEach { append(it.question).append(' ').append(it.answer).append('\n') }
            HelpSupportContent.helpTopics.forEach { topic ->
                append(topic.title).append(' ').append(topic.summary).append(' ')
                topic.steps.forEach { append(it).append(' ') }
            }
            val about = readInstalledAboutInfo(context)
            append(about.appName).append(' ').append(about.productionBrand).append(' ').append(about.description)
        }

        assertFalse("Must not invent an email address", emailRegex.containsMatchIn(allText))
        assertFalse("Must not invent a phone number", phoneRegex.containsMatchIn(allText))
        assertFalse("Must not invent an external URL", urlRegex.containsMatchIn(allText))
    }

    @Test
    fun helpTopics_includeAllNineRequiredGuidesWithSteps() {
        assertEquals(9, HelpSupportContent.helpTopics.size)
        val requiredIds = listOf(
            "find_movies_series",
            "use_search",
            "add_my_list",
            "resume_watching",
            "download_content",
            "manage_downloads",
            "use_chromecast",
            "change_playback_settings",
            "manage_profile_settings",
        )
        requiredIds.forEach { id ->
            val topic = HelpSupportContent.findTopicById(id)
            assertNotNull("Missing help topic: $id", topic)
            assertTrue("Topic $id should contain at least 3 steps", topic!!.steps.size >= 3)
        }
        assertNull(HelpSupportContent.findTopicById("non_existent_topic"))
    }

    @Test
    fun supportValidation_enforcesRequiredFieldsAndLengthBounds() {
        assertTrue(HelpSupportContent.validateSupportMessage("", "Valid message body text") is SupportValidationResult.Invalid)
        assertTrue(HelpSupportContent.validateSupportMessage("Hi", "Valid message body text") is SupportValidationResult.Invalid)
        assertTrue(
            HelpSupportContent.validateSupportMessage("a".repeat(HelpSupportContent.MAX_SUBJECT_LENGTH + 1), "Valid message body text")
                is SupportValidationResult.Invalid,
        )
        assertTrue(HelpSupportContent.validateSupportMessage("Playback help", "") is SupportValidationResult.Invalid)
        assertTrue(HelpSupportContent.validateSupportMessage("Playback help", "Too short") is SupportValidationResult.Invalid)
        assertTrue(
            HelpSupportContent.validateSupportMessage("Playback help", "m".repeat(HelpSupportContent.MAX_MESSAGE_LENGTH + 1))
                is SupportValidationResult.Invalid,
        )

        val valid = HelpSupportContent.validateSupportMessage(
            subject = "  Video question  ",
            message = "Need help with https://example.com/private token=secret123 password=abc",
        )
        assertTrue(valid is SupportValidationResult.Valid)
        val ok = valid as SupportValidationResult.Valid
        assertEquals("Video question", ok.sanitizedSubject)
        assertFalse(ok.sanitizedMessage.contains("example.com"))
        assertFalse(ok.sanitizedMessage.contains("secret123"))
        assertFalse(ok.sanitizedMessage.contains("password=abc"))
    }

    @Test
    fun supportRepository_persistsOrdersAndDeletesLocalMessages() = runTest {
        assertFalse(supportRepository.isBackendConfigured)

        val first = supportRepository.submitMessage(
            subject = "Question about downloads",
            message = "How do I pause multiple offline downloads on Wi-Fi?",
        ).getOrThrow()
        val second = supportRepository.submitMessage(
            subject = "Profile settings question",
            message = "Can I update my display name and profile avatar later in settings?",
        ).getOrThrow()

        assertEquals(SupportSubmissionStatus.SAVED_LOCALLY, first.status)
        assertTrue(first.isLocalOnly)
        assertEquals(2, supportRepository.messageCount.first())

        val stored = supportRepository.messages.first()
        assertEquals(second.messageId, stored[0].messageId)
        assertEquals(first.messageId, stored[1].messageId)

        supportRepository.deleteMessage(first.messageId)
        assertEquals(1, supportRepository.messageCount.first())
        assertEquals(second.messageId, supportRepository.messages.first().first().messageId)

        supportRepository.deleteAllMessages()
        assertEquals(0, supportRepository.messageCount.first())
        assertTrue(supportRepository.messages.first().isEmpty())
    }

    @Test
    fun localOnlySupportGateway_doesNotClaimRemoteDelivery() = runTest {
        val gateway = LocalOnlySupportGateway()
        assertFalse(gateway.isBackendConfigured)
        val msg = supportRepository.submitMessage("Feedback", "Testing local-only support storage behavior.").getOrThrow()
        val sendResult = gateway.sendMessage(msg)
        assertTrue(sendResult.isFailure)
        assertTrue(sendResult.exceptionOrNull()?.message?.contains("not connected", ignoreCase = true) == true)
    }

    @Test
    fun playbackReportingShortcut_reusesSharedPlaybackReportRepository() = runTest {
        val saved = playbackReportRepository.submitManualReport(
            diagnostics = PlaybackDiagnosticsSnapshot(
                contentId = "general_playback",
                contentTitle = "General Playback Issue",
                playbackSessionId = "HELP-TEST1234",
                playerState = "Reported from Help & Support",
                appVersion = "1.0",
                androidOsVersion = "Android 15 (API 35)",
            ),
            category = PlaybackIssueCategory.BUFFERING_LOADING,
            description = "Frequent buffering when switching quality.",
        ).getOrThrow()

        val allReports = playbackReportRepository.reports.first()
        assertEquals(1, allReports.size)
        assertEquals(saved.reportId, allReports.first().reportId)
        assertEquals("general_playback", allReports.first().contentId)
        assertTrue(allReports.first().isLocalOnly)
    }

    @Test
    fun aboutInfo_readsBrandingFounderAndAppVersion() {
        val info = readInstalledAboutInfo(context)
        assertEquals("MS MASIH PLAY", info.appName)
        assertEquals("MS Masih Productions", info.productionBrand)
        assertEquals("Jashan Masih", info.founderAndOwner)
        assertTrue(info.versionName.isNotBlank())
        assertTrue(info.versionCode >= 1L)
        assertTrue(info.description.isNotBlank())
    }

    @Test
    fun migration12To13_createsSupportMessagesTableAndPreservesPlaybackReports() {
        val dbFile = context.getDatabasePath("test_migration_12_13.db")
        if (dbFile.exists()) dbFile.delete()

        val helper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(dbFile.name)
                .callback(object : SupportSQLiteOpenHelper.Callback(12) {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        db.execSQL(
                            """
                            CREATE TABLE IF NOT EXISTS `playback_reports` (
                                `reportId` TEXT NOT NULL,
                                `contentTitle` TEXT NOT NULL,
                                PRIMARY KEY(`reportId`)
                            )
                            """.trimIndent(),
                        )
                        db.execSQL("INSERT INTO `playback_reports` (`reportId`, `contentTitle`) VALUES ('RPT-KEEP', 'Sample Movie')")
                    }

                    override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
                })
                .build(),
        )

        val writableDb = helper.writableDatabase
        try {
            OttDatabase.MIGRATION_12_13.migrate(writableDb)

            // Existing v12 playback report is preserved
            writableDb.query("SELECT `contentTitle` FROM `playback_reports` WHERE `reportId` = 'RPT-KEEP'").use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals("Sample Movie", cursor.getString(0))
            }

            // New support_messages table exists and accepts inserts
            writableDb.execSQL(
                """
                INSERT INTO `support_messages` (
                    `messageId`, `subject`, `message`, `timestampMillis`, `statusId`, `isLocalOnly`
                ) VALUES (
                    'SUP-1', 'Help', 'Need assistance with playback', 1700000000000, 'saved_locally', 1
                )
                """.trimIndent(),
            )
            writableDb.query("SELECT COUNT(*) FROM `support_messages`").use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals(1, cursor.getInt(0))
            }

            val indexNames = mutableSetOf<String>()
            writableDb.query("PRAGMA index_list(`support_messages`)").use { cursor ->
                val nameCol = cursor.getColumnIndexOrThrow("name")
                while (cursor.moveToNext()) {
                    indexNames.add(cursor.getString(nameCol))
                }
            }
            assertTrue(indexNames.contains("index_support_messages_timestampMillis"))
        } finally {
            helper.close()
            SQLiteDatabase.deleteDatabase(dbFile)
        }
    }
}
