package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.requestFocus
import com.example.domain.model.ContentCategory
import com.example.domain.model.ContinueWatchingEntry
import com.example.domain.model.LegalDocuments
import com.example.domain.model.UserProfile
import com.example.ui.theme.MsMasihOttTheme
import com.example.ui.tv.screens.TvConfirmDialog
import com.example.ui.tv.screens.TvPrivacyPolicyScreen
import com.example.ui.tv.screens.TvProfileScreen
import com.example.ui.tv.screens.TvTermsConditionsScreen
import com.example.ui.tv.screens.TvWatchHistoryScreen
import org.junit.Assert.assertEquals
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
}
