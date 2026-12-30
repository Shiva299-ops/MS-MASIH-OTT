package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import com.example.domain.model.UserProfile
import com.example.ui.components.BuiltInAvatars
import com.example.ui.screens.ProfileEditorDialog
import com.example.ui.theme.MsMasihOttTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class EditProfileDialogTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun editProfilePopup_showsExpectedElementsAndNoPinOrCounterOrLabels() {
        val profile = UserProfile(
            profileId = "default_main_profile",
            name = "Main Viewer",
            avatarUri = BuiltInAvatars.CARTOON_ONE_KEY,
        )

        composeRule.setContent {
            MsMasihOttTheme {
                ProfileEditorDialog(
                    title = "Edit Profile",
                    initialProfile = profile,
                    onDismiss = {},
                    onSave = { _, _ -> },
                )
            }
        }

        // Photo picker button preserved
        composeRule.onNodeWithTag("profile_editor_photo_button").assertIsDisplayed()
        composeRule.onNodeWithText("Use Photo").assertIsDisplayed()

        // Display Name field present, no visible character counter ("11/24")
        composeRule.onNodeWithTag("profile_name_input").assertIsDisplayed()
        assertTrue(composeRule.onAllNodesWithText("11/24").fetchSemanticsNodes().isEmpty())

        // Exactly two cartoon avatar choices present
        assertEquals(2, BuiltInAvatars.editorChoices.size)
        composeRule.onNodeWithTag("avatar_choice_${BuiltInAvatars.CARTOON_ONE_KEY}").assertIsDisplayed()
        composeRule.onNodeWithTag("avatar_choice_${BuiltInAvatars.CARTOON_TWO_KEY}").assertIsDisplayed()

        // No PIN section inside Edit Profile popup
        assertTrue(composeRule.onAllNodesWithText("Set PIN", substring = true).fetchSemanticsNodes().isEmpty())
        assertTrue(composeRule.onAllNodesWithText("Change PIN", substring = true).fetchSemanticsNodes().isEmpty())
        assertTrue(composeRule.onAllNodesWithText("Profile PIN", substring = true).fetchSemanticsNodes().isEmpty())

        // No forbidden gender labels anywhere in popup
        assertTrue(composeRule.onAllNodesWithText("Male", ignoreCase = true).fetchSemanticsNodes().isEmpty())
        assertTrue(composeRule.onAllNodesWithText("Female", ignoreCase = true).fetchSemanticsNodes().isEmpty())
    }

    @Test
    fun displayNameValidation_blocksBlankAndOver24Characters() {
        var savedName: String? = null
        val profile = UserProfile(
            profileId = "default_main_profile",
            name = "Viewer",
            avatarUri = BuiltInAvatars.CARTOON_ONE_KEY,
        )

        composeRule.setContent {
            MsMasihOttTheme {
                ProfileEditorDialog(
                    title = "Edit Profile",
                    initialProfile = profile,
                    onDismiss = {},
                    onSave = { name, _ -> savedName = name },
                )
            }
        }

        val input = composeRule.onNodeWithTag("profile_name_input")
        val save = composeRule.onNodeWithTag("profile_editor_save_button")

        save.assertIsEnabled()

        // Empty name -> error & Save disabled
        input.performTextClearance()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("profile_name_error", useUnmergedTree = true).assertExists()
        composeRule.onNodeWithText("Display name cannot be empty.", useUnmergedTree = true).assertExists()
        save.assertIsNotEnabled()

        // > 24 chars -> error & Save disabled
        input.performTextInput("ABCDEFGHIJKLMNOPQRSTUVWXYZ")
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("profile_name_error", useUnmergedTree = true).assertExists()
        composeRule.onNodeWithText("Display name must be 24 characters or fewer.", useUnmergedTree = true).assertExists()
        save.assertIsNotEnabled()

        // Valid name -> Save enabled & persists trimmed name
        input.performTextClearance()
        input.performTextInput("Sarah Masih")
        composeRule.waitForIdle()
        save.assertIsEnabled()
        save.performClick()
        assertEquals("Sarah Masih", savedName)
    }

    @Test
    fun avatarSelectionsAndCancelWorkProperly() {
        var savedAvatar: String? = null
        var dismissed = false
        val profile = UserProfile(
            profileId = "default_main_profile",
            name = "Main Viewer",
            avatarUri = BuiltInAvatars.CARTOON_ONE_KEY,
        )

        composeRule.setContent {
            MsMasihOttTheme {
                ProfileEditorDialog(
                    title = "Edit Profile",
                    initialProfile = profile,
                    onDismiss = { dismissed = true },
                    onSave = { _, avatar -> savedAvatar = avatar },
                )
            }
        }

        // Switch to second cartoon avatar and save
        composeRule.onNodeWithTag("avatar_choice_${BuiltInAvatars.CARTOON_TWO_KEY}").performClick()
        composeRule.onNodeWithTag("profile_editor_save_button").performClick()
        assertEquals(BuiltInAvatars.CARTOON_TWO_KEY, savedAvatar)

        // Switch back to first cartoon avatar and save
        composeRule.onNodeWithTag("avatar_choice_${BuiltInAvatars.CARTOON_ONE_KEY}").performClick()
        composeRule.onNodeWithTag("profile_editor_save_button").performClick()
        assertEquals(BuiltInAvatars.CARTOON_ONE_KEY, savedAvatar)

        // Cancel dismisses without modifying saved values
        savedAvatar = null
        composeRule.onNodeWithTag("profile_editor_cancel_button").performClick()
        assertTrue(dismissed)
        assertNull(savedAvatar)
    }
}
