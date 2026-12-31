package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import com.example.domain.model.DeviceManagementSnapshot
import com.example.domain.model.DevicePlatform
import com.example.domain.model.DeviceRegistrationSource
import com.example.domain.model.DeviceSession
import com.example.domain.model.DeviceStatus
import com.example.domain.model.PreviewOnlyTvActivationGateway
import com.example.domain.model.TvActivationCodePolicy
import com.example.domain.model.TvActivationState
import com.example.domain.model.TvPairingInputState
import com.example.domain.model.TvPairingPreview
import com.example.ui.screens.MobilePairTvCodeCard
import com.example.ui.theme.MsMasihOttTheme
import com.example.ui.tv.screens.TvActivationScreen
import com.example.ui.tv.screens.TvManageDevicesScreen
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
@Config(sdk = [36], qualifiers = "w1280dp-h720dp-land")
class TvActivationSystemTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun codePolicyExcludesAmbiguousCharactersAndFormatsEightCharCode() {
        listOf('0', 'O', '1', 'I', 'L').forEach { forbidden ->
            assertFalse(
                "Forbidden char $forbidden must not be in SAFE_ALPHABET",
                TvActivationCodePolicy.SAFE_ALPHABET.contains(forbidden),
            )
        }
        assertEquals(31, TvActivationCodePolicy.SAFE_ALPHABET.length)
        assertEquals("ABCD2345", TvActivationCodePolicy.normalizeInput("ab-cd 2345"))
        assertEquals("ABCD-2345", TvActivationCodePolicy.formatForDisplay("abcd2345"))
        assertTrue(TvActivationCodePolicy.isValidCode("abcd-2345"))
        assertFalse(TvActivationCodePolicy.isValidCode("abcd-0123"))
        assertTrue(TvActivationCodePolicy.hasDisallowedCharacters("AB01-CDEF"))
        assertFalse(TvActivationCodePolicy.isValidCode("ABCD"))
    }

    @Test
    fun codePolicyValidatesHttpsUrlsTtlBackoffAndLockout() {
        assertTrue(TvActivationCodePolicy.isSafeVerificationUrl("https://msmasihplay.example/activate"))
        assertFalse(TvActivationCodePolicy.isSafeVerificationUrl("http://msmasihplay.example/activate"))
        assertFalse(TvActivationCodePolicy.isSafeVerificationUrl("https://user:pass@msmasihplay.example/activate"))
        assertFalse(TvActivationCodePolicy.isSafeVerificationUrl(""))

        assertEquals(125L, TvActivationCodePolicy.computeRemainingSeconds(expiresAtEpochMs = 125_000L, nowEpochMs = 500L))
        assertEquals("02:05", TvActivationCodePolicy.formatRemainingTime(125L))
        assertEquals(0L, TvActivationCodePolicy.computeRemainingSeconds(expiresAtEpochMs = 1_000L, nowEpochMs = 2_000L))

        assertEquals(5_000L, TvActivationCodePolicy.resolvePollIntervalMs(baseIntervalMs = 5_000L, attempt = 0))
        assertEquals(10_000L, TvActivationCodePolicy.resolvePollIntervalMs(baseIntervalMs = 5_000L, attempt = 1))
        assertEquals(30_000L, TvActivationCodePolicy.resolvePollIntervalMs(baseIntervalMs = 5_000L, attempt = 10))

        assertEquals(0L, TvActivationCodePolicy.remainingLockoutSeconds(failedAttempts = 4, lastFailureEpochMs = 10_000L, nowEpochMs = 11_000L))
        assertEquals(45L, TvActivationCodePolicy.remainingLockoutSeconds(failedAttempts = 5, lastFailureEpochMs = 10_000L, nowEpochMs = 25_000L))
        assertEquals(0L, TvActivationCodePolicy.remainingLockoutSeconds(failedAttempts = 5, lastFailureEpochMs = 10_000L, nowEpochMs = 70_000L))
    }

    @Test
    fun previewGatewayNeverGeneratesFakeCodesOrFakeApproval() = runTest {
        val gateway = PreviewOnlyTvActivationGateway()
        assertFalse(gateway.isBackendConfigured)

        gateway.requestActivationCode()
        assertTrue(gateway.state.value is TvActivationState.NotConfigured)

        val lookupResult = gateway.lookupCode("ABCD2345")
        assertTrue(lookupResult.isFailure)
        assertTrue(gateway.pairingInputState.value is TvPairingInputState.Unavailable)

        val approveResult = gateway.approveCode("ABCD2345", "Living Room TV")
        assertTrue(approveResult.isFailure)
        assertTrue(gateway.pairingInputState.value is TvPairingInputState.Unavailable)

        gateway.cancel()
        assertTrue(gateway.state.value is TvActivationState.NotConfigured)
        assertTrue(gateway.pairingInputState.value is TvPairingInputState.Idle)
    }

    @Test
    fun mobilePairCardStaysDisabledWhenBackendDisconnectedAndFlagsInvalidChars() {
        composeRule.setContent {
            MsMasihOttTheme {
                MobilePairTvCodeCard(
                    isBackendConfigured = false,
                    isSignedIn = false,
                    pairingInputState = TvPairingInputState.Idle,
                    onLookupCode = {},
                    onApproveCode = { _, _ -> },
                    onResetPairing = {},
                )
            }
        }

        composeRule.onNodeWithTag("tv_pair_gate_notice").assertIsDisplayed()
        composeRule.onNodeWithTag("tv_pair_verify_button").assertIsNotEnabled()
        composeRule.onNodeWithTag("tv_pair_code_input").performTextInput("AB01")
        composeRule.onNodeWithText("Only valid pairing letters and numbers are allowed (0, O, 1, I, L excluded).")
            .assertIsDisplayed()
        composeRule.onNodeWithTag("tv_pair_verify_button").assertIsNotEnabled()
    }

    @Test
    fun mobilePairCardRendersConfirmationPreviewAndInvokesApprove() {
        var approvedCode = ""
        composeRule.setContent {
            MsMasihOttTheme {
                MobilePairTvCodeCard(
                    isBackendConfigured = true,
                    isSignedIn = true,
                    pairingInputState = TvPairingInputState.AwaitingConfirmation(
                        TvPairingPreview(
                            normalizedCode = "ABCD2345",
                            displayCode = "ABCD-2345",
                            platform = DevicePlatform.ANDROID_TV,
                            deviceModel = "Sony Bravia",
                            expiresAtEpochMs = System.currentTimeMillis() + 300_000L,
                        ),
                    ),
                    onLookupCode = {},
                    onApproveCode = { code, _ -> approvedCode = code },
                    onResetPairing = {},
                )
            }
        }

        composeRule.onNodeWithTag("tv_pair_confirmation_card").assertIsDisplayed()
        composeRule.onNodeWithTag("tv_pair_approve_button").performClick()
        assertEquals("ABCD2345", approvedCode)
    }

    @Test
    fun tvActivationScreenShowsHonestUnavailableStateAndActions() {
        var checked = false
        var openedDevices = false
        composeRule.setContent {
            MsMasihOttTheme {
                TvActivationScreen(
                    activationState = TvActivationState.NotConfigured("Backend offline"),
                    isBackendConfigured = false,
                    onCheckStatus = { checked = true },
                    onOpenManageDevices = { openedDevices = true },
                    onBack = {},
                )
            }
        }

        composeRule.onNodeWithTag("tv_activation_screen").assertIsDisplayed()
        composeRule.onNodeWithTag("tv_activation_preview_banner").assertIsDisplayed()
        composeRule.onNodeWithText("Activation Code Unavailable").assertIsDisplayed()
        composeRule.onNodeWithTag("tv_activation_check_status_button").performScrollTo().performClick()
        composeRule.onNodeWithTag("tv_activation_manage_devices_button").performScrollTo().performClick()
        assertTrue(checked)
        assertTrue(openedDevices)
    }

    @Test
    fun tvManageDevicesScreenSupportsDetailsProtectedCurrentDeviceAndRemoteActions() {
        var removedId = ""
        var signedOutId = ""
        var openedActivation = false
        val current = DeviceSession(
            deviceId = "inst_current",
            deviceName = "Living Room TV",
            platform = DevicePlatform.ANDROID_TV,
            isCurrentDevice = true,
            lastActiveEpochMs = 1_700_000_000_000L,
            isLocalGuestOnly = true,
            deviceModel = "Sony TV",
            osVersion = "Android 14",
            appVersion = "1.0",
            registeredAtEpochMs = 1_699_000_000_000L,
            registrationSource = DeviceRegistrationSource.LOCAL_INSTALLATION,
            status = DeviceStatus.CURRENT_DEVICE,
        )
        val secondary = DeviceSession(
            deviceId = "inst_remote",
            deviceName = "Bedroom TV",
            platform = DevicePlatform.GOOGLE_TV,
            isCurrentDevice = false,
            lastActiveEpochMs = 1_700_000_000_000L,
            isLocalGuestOnly = false,
            deviceModel = "Chromecast",
            osVersion = "Android 14",
            appVersion = "1.0",
            registeredAtEpochMs = 1_699_000_000_000L,
            registrationSource = DeviceRegistrationSource.SERVER_VERIFIED,
            status = DeviceStatus.LAST_ACTIVE,
        )
        val snapshot = DeviceManagementSnapshot(
            sessions = listOf(current, secondary),
            isCloudSynced = true,
            maxDevicesLimit = 4,
            statusNote = "Connected",
            isRemoteAuthAvailable = true,
            currentInstallationId = current.deviceId,
        )

        composeRule.setContent {
            MsMasihOttTheme {
                TvManageDevicesScreen(
                    snapshot = snapshot,
                    onBack = {},
                    onRefresh = {},
                    onRenameDevice = { _, _ -> },
                    onRemoveDevice = { removedId = it },
                    onSignOutDevice = { signedOutId = it },
                    onOpenTvActivation = { openedActivation = true },
                )
            }
        }

        composeRule.onNodeWithTag("tv_devices_activation_button").performClick()
        assertTrue(openedActivation)

        composeRule.onNodeWithTag("tv_device_protected_badge_inst_current", useUnmergedTree = true)
            .performScrollTo()
            .assertIsDisplayed()
        composeRule.onNodeWithTag("tv_device_details_inst_current").performClick()
        composeRule.onNodeWithTag("device_details_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("device_details_close_button").performClick()

        composeRule.onNodeWithTag("tv_device_remove_inst_remote").performScrollTo().performClick()
        composeRule.onNodeWithTag("tv_confirm_remove_device_button").performClick()
        assertEquals("inst_remote", removedId)

        composeRule.onNodeWithTag("tv_device_signout_inst_remote").performScrollTo().performClick()
        composeRule.onNodeWithTag("tv_confirm_signout_device_button").performClick()
        assertEquals("inst_remote", signedOutId)
    }
}
