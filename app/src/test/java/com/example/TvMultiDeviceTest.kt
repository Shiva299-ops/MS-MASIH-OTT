package com.example

import android.view.KeyEvent
import com.example.domain.model.CastAvailabilityState
import com.example.domain.model.DevicePlatform
import com.example.domain.model.DeviceSession
import com.example.domain.model.LocalGuestDeviceSessionRepository
import com.example.domain.model.PreviewOnlyTvActivationGateway
import com.example.domain.model.TvActivationState
import com.example.domain.model.TvMultiDevicePolicy
import com.example.domain.model.UnavailableCastController
import com.example.ui.tv.PlayerRemoteAction
import com.example.ui.tv.PlayerRemoteKeyPolicy
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TvMultiDeviceTest {

    @Test
    fun castControllerHidesButtonWhenUnavailable() {
        val controller = UnavailableCastController()
        assertFalse(controller.isCastSdkIntegrated)
        assertEquals(CastAvailabilityState.Unavailable, controller.state.value)
        assertFalse(controller.state.value.shouldShowCastButton)
        assertTrue(controller.connect("Living Room TV").isFailure)
    }

    @Test
    fun castAvailabilityShowsButtonOnlyWhenAvailableOrActive() {
        assertFalse(CastAvailabilityState.Unavailable.shouldShowCastButton)
        assertFalse(CastAvailabilityState.NoDevicesFound.shouldShowCastButton)
        assertFalse(CastAvailabilityState.Error("Failed").shouldShowCastButton)
        assertTrue(CastAvailabilityState.Available(listOf("Family Room TV")).shouldShowCastButton)
        assertTrue(CastAvailabilityState.Connecting("Family Room TV").shouldShowCastButton)
        assertTrue(CastAvailabilityState.Connected("Family Room TV").shouldShowCastButton)
    }

    @Test
    fun tvActivationPreviewNeverFakesCodeOrSuccess() = runTest {
        val gateway = PreviewOnlyTvActivationGateway()
        assertFalse(gateway.isBackendConfigured)
        gateway.requestActivationCode()
        assertTrue(gateway.state.value is TvActivationState.NotConfigured)
        gateway.pollApprovalStatus()
        assertTrue(gateway.state.value is TvActivationState.NotConfigured)
    }

    @Test
    fun tvActivationCodeEnforcesExpiryAndSingleUse() {
        val waiting = TvActivationState.WaitingForApproval(
            code = "ABCD-1234",
            verificationUrl = "https://example.com/activate",
            issuedAtEpochMs = 1_000L,
            expiresAtEpochMs = 60_000L,
            used = false,
        )
        assertTrue(TvMultiDevicePolicy.canActivateWithCode(waiting, nowEpochMs = 30_000L))
        assertFalse(TvMultiDevicePolicy.canActivateWithCode(waiting, nowEpochMs = 60_000L))
        assertFalse(TvMultiDevicePolicy.canActivateWithCode(waiting.copy(used = true), nowEpochMs = 30_000L))
    }

    @Test
    fun localGuestDeviceRepoReportsOnlyCurrentDeviceWithNoFakeLimit() = runTest {
        val repo = LocalGuestDeviceSessionRepository(
            currentDeviceName = "Pixel Test",
            currentPlatform = DevicePlatform.ANDROID_PHONE,
            clock = { 123_456L },
        )
        val snap = repo.snapshot.value
        assertFalse(snap.isCloudSynced)
        assertNull(snap.maxDevicesLimit)
        assertFalse(TvMultiDevicePolicy.shouldShowDeviceLimit(snap.maxDevicesLimit))
        assertEquals(1, snap.sessions.size)
        assertTrue(snap.sessions.first().isCurrentDevice)
        assertFalse(TvMultiDevicePolicy.canRemotelyRemove(snap.sessions.first(), snap.isCloudSynced))
        assertTrue(repo.removeDevice(snap.sessions.first().deviceId).isFailure)
    }

    @Test
    fun remoteRemovalAllowedOnlyForCloudSyncedSecondaryDevices() {
        val current = DeviceSession("d1", "Phone", DevicePlatform.ANDROID_PHONE, isCurrentDevice = true, lastActiveEpochMs = 1L)
        val remote = DeviceSession("d2", "Living Room TV", DevicePlatform.ANDROID_TV, isCurrentDevice = false, lastActiveEpochMs = 1L)
        assertFalse(TvMultiDevicePolicy.canRemotelyRemove(current, isCloudSynced = true))
        assertFalse(TvMultiDevicePolicy.canRemotelyRemove(remote, isCloudSynced = false))
        assertTrue(TvMultiDevicePolicy.canRemotelyRemove(remote, isCloudSynced = true))
    }

    @Test
    fun autoVideoQualityReflectsExplicitOverrideState() {
        assertTrue(TvMultiDevicePolicy.isAutoVideoQualitySelected(hasExplicitVideoOverride = false))
        assertFalse(TvMultiDevicePolicy.isAutoVideoQualitySelected(hasExplicitVideoOverride = true))
    }

    @Test
    fun playerRemoteKeyPolicyMapsDpadAndBackLayeredDismissal() {
        assertEquals(
            PlayerRemoteAction.DISMISS_SETTINGS,
            PlayerRemoteKeyPolicy.resolveKeyAction(KeyEvent.KEYCODE_BACK, KeyEvent.ACTION_DOWN, controlsVisible = true, settingsSheetOpen = true),
        )
        assertEquals(
            PlayerRemoteAction.HIDE_CONTROLS,
            PlayerRemoteKeyPolicy.resolveKeyAction(KeyEvent.KEYCODE_BACK, KeyEvent.ACTION_DOWN, controlsVisible = true, settingsSheetOpen = false),
        )
        assertEquals(
            PlayerRemoteAction.NAVIGATE_BACK,
            PlayerRemoteKeyPolicy.resolveKeyAction(KeyEvent.KEYCODE_BACK, KeyEvent.ACTION_DOWN, controlsVisible = false, settingsSheetOpen = false),
        )
        assertEquals(
            PlayerRemoteAction.TOGGLE_PLAY_PAUSE,
            PlayerRemoteKeyPolicy.resolveKeyAction(KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.ACTION_DOWN, controlsVisible = false, settingsSheetOpen = false),
        )
        assertEquals(
            PlayerRemoteAction.SEEK_BACKWARD,
            PlayerRemoteKeyPolicy.resolveKeyAction(KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.ACTION_DOWN, controlsVisible = false, settingsSheetOpen = false),
        )
        assertEquals(
            PlayerRemoteAction.SEEK_FORWARD,
            PlayerRemoteKeyPolicy.resolveKeyAction(KeyEvent.KEYCODE_DPAD_RIGHT, KeyEvent.ACTION_DOWN, controlsVisible = false, settingsSheetOpen = false),
        )
        assertEquals(
            PlayerRemoteAction.SHOW_CONTROLS,
            PlayerRemoteKeyPolicy.resolveKeyAction(KeyEvent.KEYCODE_DPAD_DOWN, KeyEvent.ACTION_DOWN, controlsVisible = false, settingsSheetOpen = false),
        )
        assertEquals(
            PlayerRemoteAction.NONE,
            PlayerRemoteKeyPolicy.resolveKeyAction(KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.ACTION_UP, controlsVisible = false, settingsSheetOpen = false),
        )
    }
}
