package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.OttDatabase
import com.example.data.local.UserProfileEntity
import com.example.data.repository.DiscoveryRepository
import com.example.data.repository.UserDataRepository
import com.example.domain.model.AppConfigStatus
import com.example.domain.model.BackendState
import com.example.domain.model.CatalogItem
import com.example.domain.model.ContentCategory
import com.example.domain.model.UserProfile
import com.example.ui.screens.NewHotScreen
import com.example.ui.theme.MsMasihOttTheme
import com.example.ui.tv.screens.TvProfileSettingsScreen
import com.example.ui.viewmodel.NewHotTab
import com.example.ui.viewmodel.NewHotUiState
import com.example.ui.viewmodel.ProfileUiState
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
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
class PreBackendAuditFixesTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun tvProfileEditName_preventsSilentTruncationAndBlankNames_andSavesTrimmedName() {
        var savedName: String? = null
        val state = ProfileUiState(
            activeProfile = UserProfile(
                profileId = UserDataRepository.DEFAULT_PROFILE_ID,
                name = "Viewer",
                isActive = true,
                isPrimary = true,
            ),
            configStatus = AppConfigStatus(
                hasGoogleServicesApp = false,
                hasNamedDatabaseId = false,
                activeCollection = "content",
            ),
        )

        composeRule.setContent {
            MsMasihOttTheme {
                TvProfileSettingsScreen(
                    state = state,
                    onBack = {},
                    onUpdateProfileName = { savedName = it },
                    onToggleAutoplay = {},
                    onToggleSubtitles = {},
                    onToggleHighQuality = {},
                    onToggleWifiDownloads = {},
                    onToggleNotifications = {},
                    onClearHistory = {},
                )
            }
        }

        composeRule.onNodeWithTag("tv_edit_profile_name_button").performClick()
        composeRule.waitForIdle()

        val input = composeRule.onNodeWithTag("tv_edit_profile_name_input")
        val save = composeRule.onNodeWithTag("tv_edit_profile_name_save")

        // Blank name -> shows red validation error and disables Save
        input.performTextClearance()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("tv_profile_name_error", useUnmergedTree = true).assertExists()
        composeRule.onNodeWithText("Display name cannot be empty.", useUnmergedTree = true).assertExists()
        save.assertIsNotEnabled()

        // > 24 chars -> NOT silently truncated; shows error and disables Save
        val tooLong = "ABCDEFGHIJKLMNOPQRSTUVWXYZ"
        input.performTextInput(tooLong)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("tv_profile_name_error", useUnmergedTree = true).assertExists()
        composeRule.onNodeWithText("Display name must be 24 characters or fewer.", useUnmergedTree = true).assertExists()
        save.assertIsNotEnabled()

        // Valid name with surrounding spaces -> Save enabled and trims before persisting
        input.performTextClearance()
        input.performTextInput("  Hannah Masih  ")
        composeRule.waitForIdle()
        save.assertIsEnabled()
        save.performClick()
        composeRule.waitForIdle()
        assertEquals("Hannah Masih", savedName)
    }

    @Test
    fun newHotScreen_showsRemindMeOnlyForUpcomingItemsAndToggles() {
        var toggledItemId: String? = null
        val upcoming = CatalogItem(
            contentId = "up_test_1",
            title = "Upcoming Feature",
            category = ContentCategory.CHRISTIAN_MOVIES,
            isUpcoming = true,
            expectedReleaseDateMillis = 1_900_000_000_000L,
        )
        val regular = CatalogItem(
            contentId = "reg_test_1",
            title = "Released Feature",
            category = ContentCategory.CHRISTIAN_MOVIES,
            isUpcoming = false,
        )

        composeRule.setContent {
            MsMasihOttTheme {
                NewHotScreen(
                    state = NewHotUiState(
                        backendState = BackendState.Ready(2, "default", "content"),
                        selectedTab = NewHotTab.UPCOMING,
                        items = listOf(upcoming, regular),
                        reminderIds = emptySet(),
                    ),
                    onSelectTab = {},
                    onWatchNow = {},
                    onOpenInfo = {},
                    onToggleMyList = {},
                    onOpenSetupStatus = {},
                    onRetry = {},
                    onToggleReminder = { toggledItemId = it.contentId },
                )
            }
        }

        composeRule.onNodeWithTag("newhot_remind_me_up_test_1").assertIsDisplayed()
        composeRule.onNodeWithText("Remind Me").assertIsDisplayed()
        composeRule.onNodeWithTag("newhot_remind_me_reg_test_1").assertDoesNotExist()

        composeRule.onNodeWithTag("newhot_remind_me_up_test_1").performClick()
        composeRule.waitForIdle()
        assertEquals("up_test_1", toggledItemId)
    }

    @Test
    fun newHotScreen_showsReminderSetWhenItemAlreadyReminded() {
        val upcoming = CatalogItem(
            contentId = "up_test_2",
            title = "Saved Reminder Title",
            category = ContentCategory.CHRISTIAN_MOVIES,
            isUpcoming = true,
            expectedReleaseDateMillis = 1_900_000_000_000L,
        )

        composeRule.setContent {
            MsMasihOttTheme {
                NewHotScreen(
                    state = NewHotUiState(
                        backendState = BackendState.Ready(1, "default", "content"),
                        selectedTab = NewHotTab.UPCOMING,
                        items = listOf(upcoming),
                        reminderIds = setOf("up_test_2"),
                    ),
                    onSelectTab = {},
                    onWatchNow = {},
                    onOpenInfo = {},
                    onToggleMyList = {},
                    onOpenSetupStatus = {},
                    onRetry = {},
                )
            }
        }

        composeRule.onNodeWithTag("newhot_remind_me_up_test_2").assertIsDisplayed()
        composeRule.onNodeWithText("Reminder Set").assertIsDisplayed()
    }

    @Test
    fun discoveryRepository_persistsComingSoonReminderLocally() = runTest {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val db = Room.inMemoryDatabaseBuilder(context, OttDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val profileId = UserDataRepository.DEFAULT_PROFILE_ID
            db.profileDao().upsert(
                UserProfileEntity(
                    profileId = profileId,
                    name = "Main Viewer",
                    avatarUri = "avatar:cartoon_1",
                    isKids = false,
                    isActive = true,
                    createdAt = 1_700_000_000_000L,
                    isPrimary = true,
                ),
            )
            val scheduled = mutableListOf<String>()
            val cancelled = mutableListOf<String>()
            val discoveryRepository = DiscoveryRepository(
                recentSearchDao = db.recentSearchDao(),
                reminderDao = db.comingSoonReminderDao(),
                onScheduleProfileReminder = { _, item, _ -> scheduled += item.contentId },
                onCancelProfileReminder = { _, contentId -> cancelled += contentId },
                clock = { 1_700_000_000_000L },
            )
            val upcoming = CatalogItem(
                contentId = "up_local_1",
                title = "Coming Soon Drama",
                category = ContentCategory.CHRISTIAN_MOVIES,
                isUpcoming = true,
                expectedReleaseDateMillis = 1_800_000_000_000L,
            )

            val (savedOn, scheduledOn) = discoveryRepository.toggleComingSoonReminder(profileId, upcoming)
            assertTrue(savedOn)
            assertTrue(scheduledOn)
            assertTrue(discoveryRepository.observeReminderIds(profileId).first().contains("up_local_1"))
            assertEquals(listOf("up_local_1"), scheduled)

            val (savedOff, _) = discoveryRepository.toggleComingSoonReminder(profileId, upcoming)
            assertFalse(savedOff)
            assertTrue(discoveryRepository.observeReminderIds(profileId).first().isEmpty())
            assertEquals(listOf("up_local_1"), cancelled)
        } finally {
            db.close()
        }
    }
}
