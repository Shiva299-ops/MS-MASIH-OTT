package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.test.core.app.ApplicationProvider
import com.example.data.remote.FirebaseContentRepository
import com.example.domain.model.AppConfigStatus
import com.example.domain.model.BackendState
import com.example.domain.model.LegalDocuments
import com.example.ui.screens.AccountActivationScreen
import com.example.ui.screens.SetupStatusScreen
import com.example.ui.theme.MsMasihOttTheme
import com.example.domain.model.AuthUserSummary
import com.example.ui.viewmodel.AuthUiState
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class Priority2CopyAndStatusTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun accountActivationScreen_removesInternalCopyAndPreservesActions() {
        var setupOpened = false
        var tvPreviewOpened = false
        var signInClicked = false

        composeRule.setContent {
            MsMasihOttTheme {
                AccountActivationScreen(
                    onOpenSetupStatus = { setupOpened = true },
                    onOpenTvActivationPreview = { tvPreviewOpened = true },
                    authState = AuthUiState(),
                    onSignInWithGoogle = { signInClicked = true },
                )
            }
        }

        composeRule.onNodeWithTag("account_activation_screen").assertIsDisplayed()
        composeRule.onNodeWithText("Guest Mode · Optional Google Sign-In").assertIsDisplayed()
        composeRule.onNodeWithText("Phase 1", substring = true, ignoreCase = true).assertDoesNotExist()
        composeRule.onNodeWithText("Firebase Authentication", substring = true, ignoreCase = true).assertDoesNotExist()
        composeRule.onNodeWithText("Credential Manager", substring = true, ignoreCase = true).assertDoesNotExist()

        composeRule.onNodeWithTag("account_activation_screen")
            .performScrollToNode(androidx.compose.ui.test.hasTestTag("google_signin_button"))
        composeRule.onNodeWithTag("google_signin_button").performClick()
        assertTrue(signInClicked)

        composeRule.onNodeWithTag("account_activation_screen")
            .performScrollToNode(androidx.compose.ui.test.hasTestTag("auth_setup_cta"))
        composeRule.onNodeWithTag("auth_setup_cta").performClick()
        assertTrue(setupOpened)

        composeRule.onNodeWithTag("account_activation_screen")
            .performScrollToNode(androidx.compose.ui.test.hasTestTag("auth_tv_activation_preview_cta"))
        composeRule.onNodeWithTag("auth_tv_activation_preview_cta").performClick()
        assertTrue(tvPreviewOpened)

        composeRule.onNodeWithTag("account_activation_screen")
            .performScrollToNode(hasText("Google Sign-In Only"))
        composeRule.onNodeWithText(
            "Sign in securely with your Google account. No separate password or phone number is required.",
        ).assertIsDisplayed()
    }

    @Test
    fun accountActivationScreen_signedInSubtitleOmitsInternalSdkName() {
        composeRule.setContent {
            MsMasihOttTheme {
                AccountActivationScreen(
                    onOpenSetupStatus = {},
                    authState = AuthUiState(
                        currentUser = AuthUserSummary(
                            uid = "uid-1",
                            displayName = "Test Viewer",
                            email = "viewer@example.com",
                            photoUrl = "",
                        ),
                    ),
                )
            }
        }

        composeRule.onNodeWithText("Signed in with Google").assertIsDisplayed()
        composeRule.onNodeWithText("Firebase Authentication", substring = true, ignoreCase = true).assertDoesNotExist()
    }

    @Test
    fun setupStatusScreen_showsFirestoreDisabledAndExternalCdnArchitecture() {
        val config = AppConfigStatus(
            hasGoogleServicesApp = true,
            hasNamedDatabaseId = true,
            activeCollection = "content",
        )

        composeRule.setContent {
            MsMasihOttTheme {
                SetupStatusScreen(
                    config = config,
                    backendState = BackendState.LocalPreview(
                        itemCount = 6,
                        note = "Local Room preview",
                    ),
                    onRetry = {},
                )
            }
        }

        composeRule.onNodeWithTag("setup_status_screen")
            .performScrollToNode(hasText("Cloud Firestore Runtime Sync"))
        composeRule.onNodeWithText("Cloud Firestore Runtime Sync").assertIsDisplayed()
        composeRule.onNodeWithText(
            "Intentionally disabled (not activated). Planned read-only collection: 'content'. Catalog currently uses local Room storage.",
        ).assertIsDisplayed()

        composeRule.onNodeWithTag("setup_status_screen")
            .performScrollToNode(hasText("Media Delivery & Storage Architecture"))
        composeRule.onNodeWithText("Media Delivery & Storage Architecture").assertIsDisplayed()
        composeRule.onNodeWithText(config.storageProvisionedNote).assertIsDisplayed()
        composeRule.onNodeWithText("Firebase Storage & Auth Notice").assertDoesNotExist()
    }

    @Test
    fun appConfigStatusAndRepository_defaultToDisabledSyncAndExternalCdnNote() {
        val defaultConfig = AppConfigStatus(
            hasGoogleServicesApp = false,
            hasNamedDatabaseId = false,
            activeCollection = "content",
        )
        assertFalse(defaultConfig.firestoreSyncEnabled)
        assertTrue(defaultConfig.storageProvisionedNote.contains("HTTPS/CDN"))
        assertTrue(defaultConfig.storageProvisionedNote.contains("Firebase Storage is not provisioned"))
        assertFalse(defaultConfig.storageProvisionedNote.contains("manual Console setup"))

        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val repo = FirebaseContentRepository(context)
        assertFalse(repo.configStatus.firestoreSyncEnabled)
    }

    @Test
    fun legalDocuments_reflectCurrentAuthAndDisabledFirestoreWhileKeepingPlaceholders() {
        val privacySections = LegalDocuments.privacyPolicy.sections.toMap()
        val accountInfo = privacySections.getValue("Account Information")
        assertTrue(accountInfo.contains("optional", ignoreCase = true))
        assertTrue(accountInfo.contains("Google"))
        assertTrue(accountInfo.contains("Firebase Authentication"))
        assertTrue(accountInfo.contains("Credential Manager"))
        assertTrue(accountInfo.contains("disabled", ignoreCase = true))
        assertTrue(accountInfo.contains("[OWNER TO CONFIRM:"))
        assertFalse(accountInfo.contains("Cloud sign-in and account registration are not connected"))

        val thirdParty = privacySections.getValue("Third-Party Services")
        assertTrue(thirdParty.contains("Firebase Authentication"))
        assertTrue(thirdParty.contains("Cloud Firestore SDK"))
        assertTrue(thirdParty.contains("intentionally disabled"))
        assertTrue(thirdParty.contains("FCM"))
        assertTrue(thirdParty.contains("Firebase Storage"))
        assertTrue(thirdParty.contains("[OWNER TO CONFIRM:"))
        assertFalse(thirdParty.contains("unconfigured and inactive in this build"))

        val termsSections = LegalDocuments.termsAndConditions.sections.toMap()
        val responsibilities = termsSections.getValue("Account Responsibilities")
        assertTrue(responsibilities.contains("Guest Mode"))
        assertTrue(responsibilities.contains("Google"))
        assertTrue(responsibilities.contains("Firebase Authentication"))
        assertTrue(responsibilities.contains("not enabled"))

        val contactPrivacy = privacySections.getValue("Policy Updates and Contact Information")
        val contactTerms = termsSections.getValue("Contact Information")
        assertTrue(contactPrivacy.contains("[OWNER TO CONFIRM:"))
        assertTrue(contactTerms.contains("[OWNER TO CONFIRM:"))
    }
}
