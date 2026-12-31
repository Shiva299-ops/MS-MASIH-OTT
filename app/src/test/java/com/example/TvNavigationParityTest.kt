package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.requestFocus
import com.example.data.local.ComingSoonReminderEntity
import com.example.domain.model.AppNotification
import com.example.domain.model.CatalogItem
import com.example.domain.model.ContentCategory
import com.example.domain.model.ContentType
import com.example.domain.model.ContinueWatchingEntry
import com.example.domain.model.LegalDocuments
import com.example.domain.model.NotificationType
import com.example.domain.model.ProfileNotificationPreferences
import com.example.domain.model.UserProfile
import com.example.ui.theme.MsMasihOttTheme
import com.example.ui.tv.TvDestination
import com.example.ui.tv.TvNavigationStateHolder
import com.example.ui.tv.TvProfileSubScreen
import com.example.ui.tv.TvRoute
import com.example.ui.tv.screens.TvConfirmDialog
import com.example.ui.tv.screens.TvHomeScreen
import com.example.ui.tv.screens.TvNotificationSettingsScreen
import com.example.ui.tv.screens.TvNotificationsScreen
import com.example.ui.tv.screens.TvPrivacyPolicyScreen
import com.example.ui.tv.screens.TvProfileScreen
import com.example.ui.tv.screens.TvTermsConditionsScreen
import com.example.ui.tv.screens.TvWatchHistoryScreen
import com.example.ui.viewmodel.HomeUiState
import com.example.ui.viewmodel.NotificationCenterUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class TvNavigationParityTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun tvProfileScreen_exposesWatchHistoryPrivacyAndTermsTiles() {
        var historyOpened = false
        var privacyOpened = false
        var termsOpened = false

        composeRule.setContent {
            MsMasihOttTheme {
                TvProfileScreen(
                    activeProfile = UserProfile(
                        profileId = "default_main_profile",
                        name = "Main Viewer",
                        isActive = true,
                        isPrimary = true,
                    ),
                    myListCount = 2,
                    downloadsCount = 1,
                    watchHistoryCount = 3,
                    unreadNotificationsCount = 0,
                    onOpenMyList = {},
                    onOpenDownloads = {},
                    onOpenNotifications = {},
                    onOpenManageDevices = {},
                    onOpenHelpSupport = {},
                    onOpenProfileSettings = {},
                    onOpenWatchHistory = { historyOpened = true },
                    onOpenPrivacyPolicy = { privacyOpened = true },
                    onOpenTermsConditions = { termsOpened = true },
                )
            }
        }

        val list = composeRule.onNodeWithTag("tv_profile_screen")
        list.performScrollToNode(hasTestTag("tv_profile_watch_history_tile"))
        composeRule.onNodeWithTag("tv_profile_watch_history_tile").assertIsDisplayed().performClick()
        list.performScrollToNode(hasTestTag("tv_profile_privacy_policy_tile"))
        composeRule.onNodeWithTag("tv_profile_privacy_policy_tile").assertIsDisplayed().performClick()
        list.performScrollToNode(hasTestTag("tv_profile_terms_tile"))
        composeRule.onNodeWithTag("tv_profile_terms_tile").assertIsDisplayed().performClick()

        assertTrue(historyOpened)
        assertTrue(privacyOpened)
        assertTrue(termsOpened)
    }

    @Test
    fun tvWatchHistoryScreen_emptyStateAndBackWork() {
        var backClicked = false

        composeRule.setContent {
            MsMasihOttTheme {
                TvWatchHistoryScreen(
                    entries = emptyList(),
                    onBack = { backClicked = true },
                    onOpenItem = {},
                    onResumeItem = {},
                    onRemoveItem = {},
                    onClearAll = {},
                )
            }
        }

        composeRule.onNodeWithTag("tv_watch_history_empty").assertIsDisplayed()
        composeRule.onNodeWithTag("tv_history_local_sync_notice").assertIsDisplayed()
        composeRule.onNodeWithTag("tv_watch_history_back_button").performClick()
        assertTrue(backClicked)
    }

    @Test
    fun tvWatchHistoryScreen_supportsResumeDetailsRemoveAndClearAllConfirm() {
        var resumedId: String? = null
        var openedId: String? = null
        var removedId: String? = null
        var clearedAll = false

        val entry = ContinueWatchingEntry(
            profileId = "default_main_profile",
            contentId = "movie_hist_1",
            seriesId = null,
            title = "Hope Returns",
            category = ContentCategory.CHRISTIAN_MOVIES,
            posterUrl = "",
            thumbnailUrl = "",
            positionMs = 300_000L,
            durationMs = 1_200_000L,
            lastWatchedAt = 1_750_000_000_000L,
            completed = false,
            contentType = "movie",
        )

        composeRule.setContent {
            MsMasihOttTheme {
                TvWatchHistoryScreen(
                    entries = listOf(entry),
                    pendingSyncCount = 2,
                    onBack = {},
                    onOpenItem = { openedId = it },
                    onResumeItem = { resumedId = it },
                    onRemoveItem = { removedId = it },
                    onClearAll = { clearedAll = true },
                )
            }
        }

        composeRule.onNodeWithTag("tv_history_row_movie_hist_1").assertIsDisplayed()
        composeRule.onNodeWithText("Hope Returns").assertIsDisplayed()
        composeRule.onNodeWithTag("tv_history_resume_movie_hist_1").performClick()
        composeRule.onNodeWithTag("tv_history_details_movie_hist_1").performClick()
        composeRule.onNodeWithTag("tv_history_remove_movie_hist_1").performClick()

        assertEquals("movie_hist_1", resumedId)
        assertEquals("movie_hist_1", openedId)
        assertEquals("movie_hist_1", removedId)

        composeRule.onNodeWithTag("tv_history_clear_all_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Clear History").performClick()
        composeRule.waitForIdle()
        assertTrue(clearedAll)
    }

    @Test
    fun tvPrivacyPolicyScreen_rendersSharedDocumentAndBack() {
        var backClicked = false

        composeRule.setContent {
            MsMasihOttTheme {
                TvPrivacyPolicyScreen(onBack = { backClicked = true })
            }
        }

        composeRule.onNodeWithTag("tv_privacy_policy_screen").assertIsDisplayed()
        composeRule.onNodeWithText(LegalDocuments.privacyPolicy.title).assertIsDisplayed()
        composeRule.onNodeWithTag("tv_privacy_policy_screen_draft_notice").assertIsDisplayed()
        composeRule.onNodeWithText(LegalDocuments.privacyPolicy.sections.first().first).assertIsDisplayed()
        composeRule.onNodeWithTag("tv_privacy_policy_back_button").performClick()
        assertTrue(backClicked)
    }

    @Test
    fun tvTermsConditionsScreen_rendersSharedDocumentAndBack() {
        var backClicked = false

        composeRule.setContent {
            MsMasihOttTheme {
                TvTermsConditionsScreen(onBack = { backClicked = true })
            }
        }

        composeRule.onNodeWithTag("tv_terms_conditions_screen").assertIsDisplayed()
        composeRule.onNodeWithText(LegalDocuments.termsAndConditions.title).assertIsDisplayed()
        composeRule.onNodeWithTag("tv_terms_conditions_screen_draft_notice").assertIsDisplayed()
        composeRule.onNodeWithText(LegalDocuments.termsAndConditions.sections.first().first).assertIsDisplayed()
        composeRule.onNodeWithTag("tv_terms_conditions_back_button").performClick()
        assertTrue(backClicked)
    }

    @Test
    fun tvConfirmDialog_buttonsAcceptFocusAndTriggerActions() {
        var confirmed = false
        var dismissed = false

        composeRule.setContent {
            MsMasihOttTheme {
                TvConfirmDialog(
                    title = "Clear Watch History?",
                    message = "Confirm action?",
                    confirmLabel = "Clear History",
                    onConfirm = { confirmed = true },
                    onDismiss = { dismissed = true },
                )
            }
        }

        val confirmButton = composeRule.onNodeWithTag("tv_confirm_dialog_confirm_button")
        val cancelButton = composeRule.onNodeWithTag("tv_confirm_dialog_cancel_button")

        confirmButton.assertIsDisplayed().requestFocus().assertIsFocused()
        cancelButton.assertIsDisplayed().requestFocus().assertIsFocused()

        confirmButton.performClick()
        cancelButton.performClick()

        assertTrue(confirmed)
        assertTrue(dismissed)
    }

    @Test
    fun tvProfileScreen_displaysAccountTileWithSubtitleAndInvokesCallback() {
        var accountOpened = false

        composeRule.setContent {
            MsMasihOttTheme {
                TvProfileScreen(
                    activeProfile = UserProfile(
                        profileId = "default_main_profile",
                        name = "Main Viewer",
                        isActive = true,
                        isPrimary = true,
                    ),
                    myListCount = 0,
                    downloadsCount = 0,
                    watchHistoryCount = 0,
                    unreadNotificationsCount = 0,
                    accountSubtitle = "Guest Mode · Optional Google Sign-In",
                    onOpenMyList = {},
                    onOpenDownloads = {},
                    onOpenNotifications = {},
                    onOpenManageDevices = {},
                    onOpenHelpSupport = {},
                    onOpenProfileSettings = {},
                    onOpenAccount = { accountOpened = true },
                )
            }
        }

        val list = composeRule.onNodeWithTag("tv_profile_screen")
        list.performScrollToNode(hasTestTag("tv_profile_account_tile"))
        composeRule.onNodeWithTag("tv_profile_account_tile").assertIsDisplayed().performClick()
        composeRule.onNodeWithText("Guest Mode · Optional Google Sign-In").assertIsDisplayed()
        assertTrue(accountOpened)
    }

    @Test
    fun tvNotificationsScreen_supportsCategoryFiltersMarkUnreadSettingsAndReminders() {
        var selectedCategory: NotificationType? = null
        var markedUnreadId: String? = null
        var settingsOpened = false
        var openedReminderId: String? = null
        var cancelledReminderId: String? = null

        val readMovieNotif = AppNotification(
            notificationId = "n_read_1",
            profileId = "default_main_profile",
            dedupeKey = "movie:m1",
            type = NotificationType.NEW_MOVIE,
            title = "Hope Returns",
            message = "Now streaming in HD",
            targetContentId = "movie_1",
            isRead = true,
            createdAtMillis = System.currentTimeMillis() - 60_000L,
        )
        val reminder = ComingSoonReminderEntity(
            profileId = "default_main_profile",
            contentId = "up_1",
            title = "Morning Grace",
            expectedReleaseDateMillis = System.currentTimeMillis() + 86_400_000L,
            createdAtMillis = System.currentTimeMillis(),
        )

        composeRule.setContent {
            MsMasihOttTheme {
                TvNotificationsScreen(
                    state = NotificationCenterUiState(
                        notifications = listOf(readMovieNotif),
                        savedReminders = listOf(reminder),
                        isLoading = false,
                    ),
                    onBack = {},
                    onMarkAsRead = {},
                    onMarkAllRead = {},
                    onDelete = {},
                    onClearAll = {},
                    onOpenTarget = {},
                    onUpdatePreferences = {},
                    onMarkAsUnread = { markedUnreadId = it },
                    onSelectCategory = { selectedCategory = it },
                    onOpenSettings = { settingsOpened = true },
                    onOpenReminderContent = { openedReminderId = it },
                    onCancelReminder = { cancelledReminderId = it.contentId },
                )
            }
        }

        // Settings action chip
        composeRule.onNodeWithTag("tv_notif_open_settings").assertIsDisplayed().performClick()
        assertTrue(settingsOpened)

        // Category filter pills
        composeRule.onNodeWithTag("tv_notif_category_filter_row").assertIsDisplayed()
        composeRule.onNodeWithTag("tv_notif_category_all").assertIsDisplayed()
        composeRule.onNodeWithTag("tv_notif_category_${NotificationType.NEW_MOVIE.raw.lowercase()}")
            .assertIsDisplayed()
            .performClick()
        assertEquals(NotificationType.NEW_MOVIE, selectedCategory)

        // Mark Unread on read notification
        val list = composeRule.onNodeWithTag("tv_notifications_screen")
        list.performScrollToNode(hasTestTag("tv_notif_mark_unread_n_read_1"))
        composeRule.onNodeWithTag("tv_notif_mark_unread_n_read_1").assertIsDisplayed().performClick()
        assertEquals("n_read_1", markedUnreadId)

        // Saved Coming Soon Reminders section: open + cancel
        list.performScrollToNode(hasTestTag("tv_notif_reminders_header"))
        composeRule.onNodeWithTag("tv_notif_reminders_header").assertIsDisplayed()
        list.performScrollToNode(hasTestTag("tv_notif_cancel_reminder_up_1"))
        composeRule.onNodeWithTag("tv_notif_cancel_reminder_up_1").assertIsDisplayed().performClick()
        assertEquals("up_1", cancelledReminderId)

        composeRule.onNodeWithTag("tv_notif_reminder_up_1").performClick()
        assertEquals("up_1", openedReminderId)
    }

    @Test
    fun tvNotificationSettingsScreen_rendersAllNineTogglesAndRespectsMasterOff() {
        var latestPrefs = ProfileNotificationPreferences(
            profileId = "default_main_profile",
            masterEnabled = false,
            accountNotificationsEnabled = true,
        )

        composeRule.setContent {
            MsMasihOttTheme {
                TvNotificationSettingsScreen(
                    state = NotificationCenterUiState(preferences = latestPrefs),
                    onBack = {},
                    onUpdatePreferences = { transform ->
                        latestPrefs = transform(latestPrefs)
                    },
                )
            }
        }

        val list = composeRule.onNodeWithTag("tv_notification_settings_screen")
        composeRule.onNodeWithTag("tv_toggle_notif_master").assertIsDisplayed().assertIsEnabled()

        val contentToggleTags = listOf(
            "tv_toggle_notif_movies",
            "tv_toggle_notif_series",
            "tv_toggle_notif_episodes",
            "tv_toggle_notif_coming_soon",
            "tv_toggle_notif_my_list",
            "tv_toggle_notif_continue",
            "tv_toggle_notif_content_updates",
            "tv_toggle_notif_announcements",
        )
        contentToggleTags.forEach { tag ->
            list.performScrollToNode(hasTestTag(tag))
            composeRule.onNodeWithTag(tag).assertIsDisplayed().assertIsNotEnabled()
        }

        // Important Account Alerts remains enabled even when masterEnabled = false
        list.performScrollToNode(hasTestTag("tv_toggle_notif_account_important"))
        composeRule.onNodeWithTag("tv_toggle_notif_account_important")
            .assertIsDisplayed()
            .assertIsEnabled()
            .performClick()
        assertFalse(latestPrefs.accountNotificationsEnabled)

        // Turning master back on works via onUpdatePreferences
        list.performScrollToNode(hasTestTag("tv_toggle_notif_master"))
        composeRule.onNodeWithTag("tv_toggle_notif_master").performClick()
        assertTrue(latestPrefs.masterEnabled)
    }

    @Test
    @Config(sdk = [36], qualifiers = "w1280dp-h720dp-land")
    fun tvHomeScreen_continueWatchingCardShowsRemoveActionAndInvokesCallback() {
        var removedContentId: String? = null
        val navState = TvNavigationStateHolder()
        val cwItem = CatalogItem(
            contentId = "cw_movie_1",
            title = "Light of Faith",
            contentType = ContentType.MOVIE,
            category = ContentCategory.CHRISTIAN_MOVIES,
            durationSeconds = 3600L,
        )
        val cwEntry = ContinueWatchingEntry(
            profileId = "default_main_profile",
            contentId = "cw_movie_1",
            seriesId = null,
            title = "Light of Faith",
            category = ContentCategory.CHRISTIAN_MOVIES,
            posterUrl = "",
            thumbnailUrl = "",
            positionMs = 600_000L,
            durationMs = 3_600_000L,
            lastWatchedAt = 1_750_000_000_000L,
            completed = false,
            contentType = "movie",
        )

        composeRule.setContent {
            MsMasihOttTheme {
                TvHomeScreen(
                    uiState = HomeUiState(
                        featuredItem = cwItem,
                        continueWatching = listOf(cwEntry),
                    ),
                    allItems = listOf(cwItem),
                    navigationState = navState,
                    restoreFocusTrigger = 0,
                    onWatchNow = {},
                    onOpenDetail = { _, _, _ -> },
                    onToggleMyList = {},
                    onSelectGenre = {},
                    onRemoveContinueWatching = { removedContentId = it },
                )
            }
        }

        val homeList = composeRule.onNodeWithTag("tv_home_screen")
        homeList.performScrollToNode(hasTestTag("tv_card_cw_movie_1"))
        composeRule.onNodeWithTag("tv_remove_continue_cw_movie_1")
            .performScrollTo()
            .assertIsDisplayed()
            .requestFocus()
            .assertIsFocused()
            .performClick()

        assertEquals("cw_movie_1", removedContentId)
    }

    @Test
    fun tvNavigationStateHolder_navigatesBackFromNotificationSettingsAndAccount() {
        val nav = TvNavigationStateHolder(TvDestination.PROFILE)

        nav.openSubScreen(TvProfileSubScreen.NOTIFICATIONS)
        nav.openSubScreen(TvProfileSubScreen.NOTIFICATION_SETTINGS)
        assertEquals(
            TvRoute.SubScreen(TvProfileSubScreen.NOTIFICATION_SETTINGS, TvDestination.PROFILE),
            nav.currentRoute,
        )
        assertTrue(nav.navigateBack())
        assertEquals(
            TvRoute.SubScreen(TvProfileSubScreen.NOTIFICATIONS, TvDestination.PROFILE),
            nav.currentRoute,
        )
        assertTrue(nav.navigateBack())
        assertEquals(TvRoute.Tab(TvDestination.PROFILE), nav.currentRoute)

        nav.openSubScreen(TvProfileSubScreen.ACCOUNT)
        assertEquals(
            TvRoute.SubScreen(TvProfileSubScreen.ACCOUNT, TvDestination.PROFILE),
            nav.currentRoute,
        )
        assertTrue(nav.navigateBack())
        assertEquals(TvRoute.Tab(TvDestination.PROFILE), nav.currentRoute)
    }
}
