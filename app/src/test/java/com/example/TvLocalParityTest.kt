package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.requestFocus
import com.example.domain.model.AppConfigStatus
import com.example.domain.model.BackendState
import com.example.domain.model.CatalogItem
import com.example.domain.model.DeviceManagementSnapshot
import com.example.domain.model.DevicePlatform
import com.example.domain.model.DeviceSession
import com.example.domain.model.FilterFacets
import com.example.domain.model.PlaybackIssueCategory
import com.example.domain.model.PlaybackReport
import com.example.domain.model.PlaybackReportSource
import com.example.domain.model.PlaybackReportStatus
import com.example.domain.model.SupportMessage
import com.example.domain.model.UserProfile
import com.example.ui.components.BuiltInAvatars
import com.example.ui.theme.MsMasihOttTheme
import com.example.ui.tv.screens.TvContactSupportScreen
import com.example.ui.tv.screens.TvContentDetailScreen
import com.example.ui.tv.screens.TvHelpSupportScreen
import com.example.ui.tv.screens.TvManageDevicesScreen
import com.example.ui.tv.screens.TvPlaybackReportsScreen
import com.example.ui.tv.screens.TvProfileSettingsScreen
import com.example.ui.tv.screens.TvSearchScreen
import com.example.ui.viewmodel.ProfileUiState
import com.example.ui.viewmodel.SearchUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w1280dp-h720dp-land")
class TvLocalParityTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun sampleProfileUiState(avatarUri: String = BuiltInAvatars.CARTOON_ONE_KEY) = ProfileUiState(
        isLoading = false,
        activeProfile = UserProfile(
            profileId = "default_main_profile",
            name = "Main Viewer",
            avatarUri = avatarUri,
            isActive = true,
            isPrimary = true,
        ),
        configStatus = AppConfigStatus(
            hasGoogleServicesApp = false,
            hasNamedDatabaseId = false,
            activeCollection = "local_preview",
        ),
        backendState = BackendState.Ready(
            itemCount = 0,
            databaseId = "local",
            collectionName = "local_preview",
        ),
    )

    @Test
    fun tvRenameDeviceDialog_validatesInlineAndButtonsAcceptFocus() {
        var renamedValue: String? = null
        val snapshot = DeviceManagementSnapshot(
            sessions = listOf(
                DeviceSession(
                    deviceId = "dev_1",
                    deviceName = "Living Room TV",
                    platform = DevicePlatform.ANDROID_TV,
                    isCurrentDevice = true,
                    lastActiveEpochMs = 1_700_000_000_000L,
                    isLocalGuestOnly = true,
                ),
            ),
            isCloudSynced = false,
            statusNote = "Local device record only",
        )

        composeRule.setContent {
            MsMasihOttTheme {
                TvManageDevicesScreen(
                    snapshot = snapshot,
                    onBack = {},
                    onRefresh = {},
                    onRenameDevice = { _, newName -> renamedValue = newName },
                )
            }
        }

        composeRule.onNodeWithTag("tv_device_rename_dev_1").performClick()

        // Blank name keeps dialog open and disables Save
        composeRule.onNodeWithTag("tv_rename_device_input").performTextClearance()
        composeRule.onNodeWithTag("tv_rename_device_error", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("tv_rename_device_save").assertIsNotEnabled()

        // Too short (1 char)
        composeRule.onNodeWithTag("tv_rename_device_input").performTextInput("A")
        composeRule.onNodeWithTag("tv_rename_device_error", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("tv_rename_device_save").assertIsNotEnabled()

        // Too long (>40 chars) does not silently truncate
        composeRule.onNodeWithTag("tv_rename_device_input").performTextClearance()
        composeRule.onNodeWithTag("tv_rename_device_input").performTextInput("X".repeat(45))
        composeRule.onNodeWithTag("tv_rename_device_error", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("tv_rename_device_save").assertIsNotEnabled()
        assertNull(renamedValue)

        // Valid name enables Save, and both Save and Cancel accept D-pad focus
        composeRule.onNodeWithTag("tv_rename_device_input").performTextClearance()
        composeRule.onNodeWithTag("tv_rename_device_input").performTextInput("  Family   TV  ")
        composeRule.onNodeWithTag("tv_rename_device_save").assertIsEnabled()
        composeRule.onNodeWithTag("tv_rename_device_cancel").requestFocus().assertIsFocused()
        composeRule.onNodeWithTag("tv_rename_device_save").requestFocus().assertIsFocused()
        composeRule.onNodeWithTag("tv_rename_device_save").performClick()

        assertEquals("Family TV", renamedValue)
    }

    @Test
    fun tvProfileSettings_editNameDialogButtonsAcceptFocusAndCartoonAvatarsSwitch() {
        var selectedAvatar: String? = null

        composeRule.setContent {
            MsMasihOttTheme {
                TvProfileSettingsScreen(
                    state = sampleProfileUiState(avatarUri = BuiltInAvatars.CARTOON_ONE_KEY),
                    onBack = {},
                    onUpdateProfileName = {},
                    onUpdateProfileAvatar = { selectedAvatar = it },
                    onToggleAutoplay = {},
                    onToggleSubtitles = {},
                    onToggleHighQuality = {},
                    onToggleWifiDownloads = {},
                    onToggleNotifications = {},
                    onClearHistory = {},
                )
            }
        }

        // Verify cartoon avatar picker exists without Male/Female labels
        composeRule.onNodeWithTag("tv_profile_avatar_picker").assertIsDisplayed()
        composeRule.onNodeWithTag("tv_avatar_choice_${BuiltInAvatars.CARTOON_ONE_KEY}").assertIsDisplayed()
        composeRule.onNodeWithTag("tv_avatar_choice_${BuiltInAvatars.CARTOON_TWO_KEY}").performClick()
        assertEquals(BuiltInAvatars.CARTOON_TWO_KEY, selectedAvatar)
        composeRule.onNodeWithText("Male", ignoreCase = true).assertDoesNotExist()
        composeRule.onNodeWithText("Female", ignoreCase = true).assertDoesNotExist()

        // Verify Edit Profile Name dialog Save and Cancel accept focus
        composeRule.onNodeWithTag("tv_edit_profile_name_button").performClick()
        composeRule.onNodeWithTag("tv_edit_profile_name_cancel").requestFocus().assertIsFocused()
        composeRule.onNodeWithTag("tv_edit_profile_name_save").requestFocus().assertIsFocused()
    }

    @Test
    fun tvSearch_supportsRecentSearchRemovalClearFiltersAndLoadMore() {
        var removedRecent: String? = null
        var clearedHistory = false
        var pickedLanguage: String? = null
        var pickedGenre: String? = null
        var pickedYear: Int? = null
        var pickedRating: String? = null
        var loadedMore = false

        val uiState = SearchUiState(
            recentSearches = listOf("Grace", "Hope"),
            facets = FilterFacets(
                languages = listOf("English", "Hindi"),
                genres = listOf("Drama", "Worship"),
                releaseYears = listOf(2025, 2024),
                contentRatings = listOf("U", "PG"),
            ),
            results = listOf(CatalogItem(contentId = "c1", title = "Faith Story")),
            totalMatches = 25,
            hasMoreResults = true,
            backendState = BackendState.Ready(
                itemCount = 1,
                databaseId = "local",
                collectionName = "local_preview",
            ),
        )

        composeRule.setContent {
            MsMasihOttTheme {
                TvSearchScreen(
                    uiState = uiState,
                    onQueryChange = {},
                    onSubmitSearch = {},
                    onSelectMediaType = {},
                    onClearFilters = {},
                    onOpenDetail = {},
                    onRemoveRecentSearch = { removedRecent = it },
                    onClearRecentSearches = { clearedHistory = true },
                    onSelectLanguage = { pickedLanguage = it },
                    onSelectGenre = { pickedGenre = it },
                    onSelectReleaseYear = { pickedYear = it },
                    onSelectContentRating = { pickedRating = it },
                    onLoadMore = { loadedMore = true },
                )
            }
        }

        // Recent search removal & clear history
        composeRule.onNodeWithTag("tv_search_remove_grace").performClick()
        assertEquals("Grace", removedRecent)
        composeRule.onNodeWithTag("tv_search_clear_history").performClick()
        assertTrue(clearedHistory)

        // Expand Filters and click Language, Genre, Year, Content Rating
        composeRule.onNodeWithTag("tv_search_filters_toggle").performClick()
        composeRule.onNodeWithTag("tv_search_facets_panel").assertIsDisplayed()
        composeRule.onNodeWithTag("tv_search_lang_hindi").performClick()
        composeRule.onNodeWithTag("tv_search_genre_worship").performClick()
        composeRule.onNodeWithTag("tv_search_year_2025").performClick()
        composeRule.onNodeWithTag("tv_search_rating_pg").performClick()
        assertEquals("Hindi", pickedLanguage)
        assertEquals("Worship", pickedGenre)
        assertEquals(2025, pickedYear)
        assertEquals("PG", pickedRating)

        // Load More pagination
        composeRule.onNodeWithTag("tv_search_load_more").performClick()
        assertTrue(loadedMore)
    }

    @Test
    fun tvHelpSupport_exposesReportsReportIssueAndSupportDraftActions() {
        var openedReports = false
        var openedManualReport = false
        var openedSupport = false

        composeRule.setContent {
            MsMasihOttTheme {
                TvHelpSupportScreen(
                    playbackReportCount = 2,
                    supportMessageCount = 1,
                    appVersion = "1.0",
                    onBack = {},
                    onOpenPlaybackReports = { openedReports = true },
                    onOpenReportIssue = { openedManualReport = true },
                    onOpenContactSupport = { openedSupport = true },
                )
            }
        }

        composeRule.onNodeWithTag("tv_help_local_notice").assertIsDisplayed()
        composeRule.onNodeWithTag("tv_help_open_playback_reports").performClick()
        composeRule.onNodeWithTag("tv_help_open_report_issue").performClick()
        composeRule.onNodeWithTag("tv_help_open_contact_support").performClick()

        assertTrue(openedReports)
        assertTrue(openedManualReport)
        assertTrue(openedSupport)
    }

    @Test
    fun tvPlaybackReports_supportsLocalOnlyNoticeManualSubmitDeleteAndClear() {
        var submittedCategory: PlaybackIssueCategory? = null
        var deletedId: String? = null
        var clearedAll = false

        val report = PlaybackReport(
            reportId = "RPT-1001",
            dedupeKey = "manual::RPT-1001",
            playbackSessionId = "SES-1",
            contentId = "m1",
            contentTitle = "Hope Movie",
            category = PlaybackIssueCategory.BUFFERING_LOADING,
            description = "Paused briefly",
            errorCode = null,
            errorName = "",
            playerState = "Buffering",
            selectedVideoQuality = "Auto (Adaptive)",
            selectedAudioLanguage = "Default",
            selectedSubtitleLanguage = "Off",
            appVersion = "1.0",
            androidOsVersion = "Android 15",
            timestampMillis = 1_700_000_000_000L,
            status = PlaybackReportStatus.SAVED_LOCALLY,
            source = PlaybackReportSource.MANUAL_USER,
            isLocalOnly = true,
        )

        composeRule.setContent {
            MsMasihOttTheme {
                TvPlaybackReportsScreen(
                    reports = listOf(report),
                    appVersion = "1.0",
                    onBack = {},
                    onSubmitManualReport = { _, category, _, onResult ->
                        submittedCategory = category
                        onResult(Result.success(report))
                    },
                    onDeleteReport = { deletedId = it },
                    onDeleteAllReports = { clearedAll = true },
                )
            }
        }

        composeRule.onNodeWithTag("tv_reports_local_notice").assertIsDisplayed()
        composeRule.onNodeWithTag("tv_report_card_RPT-1001").assertIsDisplayed()
        composeRule.onNodeWithTag("tv_report_delete_RPT-1001").performClick()
        assertEquals("RPT-1001", deletedId)

        // Manual report dialog
        composeRule.onNodeWithTag("tv_reports_new_button").performClick()
        composeRule.onNodeWithTag("tv_report_cat_audio_problem").performClick()
        composeRule.onNodeWithTag("tv_manual_report_submit").performClick()
        assertEquals(PlaybackIssueCategory.AUDIO_PROBLEM, submittedCategory)

        // Clear all confirmation dialog
        composeRule.onNodeWithTag("tv_reports_clear_all_button").performClick()
        composeRule.onNodeWithTag("tv_confirm_dialog_confirm_button").performClick()
        assertTrue(clearedAll)
    }

    @Test
    fun tvContactSupport_validatesSavesDeletesAndClearsLocalDrafts() {
        var savedSubject: String? = null
        var deletedId: String? = null
        var clearedAll = false

        val existing = SupportMessage(
            messageId = "SUP-1001",
            subject = "Audio Question",
            message = "Testing local support draft persistence.",
            timestampMillis = 1_700_000_000_000L,
        )

        composeRule.setContent {
            MsMasihOttTheme {
                TvContactSupportScreen(
                    messages = listOf(existing),
                    onBack = {},
                    onSaveDraft = { subject, _, onResult ->
                        savedSubject = subject
                        onResult(Result.success(existing.copy(subject = subject)))
                    },
                    onDeleteMessage = { deletedId = it },
                    onDeleteAllMessages = { clearedAll = true },
                )
            }
        }

        composeRule.onNodeWithTag("tv_support_local_notice").assertIsDisplayed()

        // Invalid short message shows error and blocks save
        composeRule.onNodeWithTag("tv_support_subject_input").performTextInput("Help")
        composeRule.onNodeWithTag("tv_support_message_input").performTextInput("Short")
        composeRule.onNodeWithTag("tv_support_save_draft_button").performClick()
        composeRule.onNodeWithTag("tv_support_form_error").assertIsDisplayed()
        assertNull(savedSubject)

        // Valid message saves draft
        composeRule.onNodeWithTag("tv_support_message_input").performTextClearance()
        composeRule.onNodeWithTag("tv_support_message_input").performTextInput("Need help with subtitle settings on TV.")
        composeRule.onNodeWithTag("tv_support_save_draft_button").performClick()
        assertEquals("Help", savedSubject)

        // Delete single draft & clear all
        composeRule.onNodeWithTag("tv_support_delete_SUP-1001").performClick()
        assertEquals("SUP-1001", deletedId)

        composeRule.onNodeWithTag("tv_support_clear_all_button").performClick()
        composeRule.onNodeWithTag("tv_confirm_dialog_confirm_button").performClick()
        assertTrue(clearedAll)
    }

    @Test
    fun tvContentDetail_hidesDownloadWithoutValidStream_showsWithValidStream() {
        val noStreamItem = CatalogItem(
            contentId = "preview_1",
            title = "Local Preview Title",
            videoUrl = "",
            isLocalPreview = true,
        )

        composeRule.setContent {
            MsMasihOttTheme {
                TvContentDetailScreen(
                    item = noStreamItem,
                    episodes = emptyList(),
                    similarItems = emptyList(),
                    watchHistoryMap = emptyMap(),
                    isSaved = false,
                    isReminded = false,
                    onBack = {},
                    onWatch = { _, _, _ -> },
                    onToggleMyList = {},
                    onToggleReminder = {},
                    onOpenSimilar = {},
                    onDownload = {},
                )
            }
        }

        composeRule.onNodeWithTag("tv_detail_download_button").assertDoesNotExist()
    }

    @Test
    fun tvContentDetail_showsDownloadAndTriggersCallbackForValidStream() {
        var downloadedId: String? = null
        val licensedStreamItem = CatalogItem(
            contentId = "stream_1",
            title = "Licensed Stream Title",
            videoUrl = "https://cdn.example.com/movie.mp4",
            isDownloadable = true,
        )

        composeRule.setContent {
            MsMasihOttTheme {
                TvContentDetailScreen(
                    item = licensedStreamItem,
                    episodes = emptyList(),
                    similarItems = emptyList(),
                    watchHistoryMap = emptyMap(),
                    isSaved = false,
                    isReminded = false,
                    onBack = {},
                    onWatch = { _, _, _ -> },
                    onToggleMyList = {},
                    onToggleReminder = {},
                    onOpenSimilar = {},
                    onDownload = { downloadedId = it.contentId },
                )
            }
        }

        composeRule.onNodeWithTag("tv_detail_download_button").assertIsDisplayed().performClick()
        assertEquals("stream_1", downloadedId)
    }
}
