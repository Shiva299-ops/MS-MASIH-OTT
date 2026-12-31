package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.example.domain.model.CastMediaTrack
import com.example.domain.model.CastPlaybackState
import com.example.domain.model.CastTrackType
import com.example.ui.components.CastMiniControllerBar
import com.example.ui.components.CastRemoteControlPanel
import com.example.ui.theme.MsMasihOttTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class CastUiComponentsTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun castMiniControllerBar_displaysMetadataAndTriggersCallbacks() {
        var openedRemote = false
        var toggledPlayPause = false
        var disconnected = false

        composeRule.setContent {
            MsMasihOttTheme {
                CastMiniControllerBar(
                    playbackState = CastPlaybackState(
                        isConnected = true,
                        deviceName = "Living Room TV",
                        contentId = "movie_1",
                        title = "Grace Unbroken",
                        isPlaying = true,
                        positionMs = 30_000L,
                        durationMs = 120_000L,
                    ),
                    onOpenRemote = { openedRemote = true },
                    onTogglePlayPause = { toggledPlayPause = true },
                    onDisconnect = { disconnected = true },
                )
            }
        }

        composeRule.onNodeWithTag("cast_mini_controller_bar").assertIsDisplayed()
        composeRule.onNodeWithText("Grace Unbroken").assertIsDisplayed()
        composeRule.onNodeWithText("Casting to Living Room TV").assertIsDisplayed()

        composeRule.onNodeWithTag("cast_mini_play_pause_button").performClick()
        composeRule.onNodeWithTag("cast_mini_disconnect_button").performClick()
        composeRule.onNodeWithTag("cast_mini_controller_bar").performClick()

        assertTrue(toggledPlayPause)
        assertTrue(disconnected)
        assertTrue(openedRemote)
    }

    @Test
    fun castRemoteControlPanel_showsVolumeMuteAndDisablesTracksWhenNoneExist() {
        var muteToggled = false

        composeRule.setContent {
            MsMasihOttTheme {
                CastRemoteControlPanel(
                    playbackState = CastPlaybackState(
                        isConnected = true,
                        deviceName = "Family Room TV",
                        contentId = "movie_1",
                        title = "Light of Hope",
                        volume = 0.6f,
                        isMuted = false,
                        positionMs = 45_000L,
                        durationMs = 300_000L,
                    ),
                    fallbackTitle = "Light of Hope",
                    fallbackArtworkUrl = "",
                    onTogglePlayPause = {},
                    onSeekTo = {},
                    onSeekBy = {},
                    onDisconnect = {},
                    onOpenDevicePicker = {},
                    formatTimeMs = { "00:00" },
                    onToggleMute = { muteToggled = true },
                )
            }
        }

        composeRule.onNodeWithTag("cast_volume_row").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("cast_volume_slider").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("cast_mute_button").performScrollTo().assertIsDisplayed().performClick()
        assertTrue(muteToggled)

        composeRule.onNodeWithTag("cast_tracks_button")
            .performScrollTo()
            .assertIsDisplayed()
            .assertIsNotEnabled()
    }

    @Test
    fun castRemoteControlPanel_opensTracksPickerAndSelectsTextAndAudioTracks() {
        var selectedTextTrack: Long? = -999L
        var selectedAudioTrack: Long? = null

        val textTracks = listOf(
            CastMediaTrack(id = 1L, type = CastTrackType.TEXT, name = "English", language = "en", isSelected = true),
            CastMediaTrack(id = 2L, type = CastTrackType.TEXT, name = "Hindi", language = "hi", isSelected = false),
        )
        val audioTracks = listOf(
            CastMediaTrack(id = 10L, type = CastTrackType.AUDIO, name = "English Stereo", language = "en", isSelected = true),
            CastMediaTrack(id = 11L, type = CastTrackType.AUDIO, name = "Hindi 5.1", language = "hi", isSelected = false),
        )

        composeRule.setContent {
            MsMasihOttTheme {
                CastRemoteControlPanel(
                    playbackState = CastPlaybackState(
                        isConnected = true,
                        deviceName = "Living Room TV",
                        contentId = "ep_1",
                        title = "Faith Journey",
                        availableTextTracks = textTracks,
                        availableAudioTracks = audioTracks,
                        activeTextTrackId = 1L,
                        activeAudioTrackId = 10L,
                    ),
                    fallbackTitle = "Faith Journey",
                    fallbackArtworkUrl = "",
                    onTogglePlayPause = {},
                    onSeekTo = {},
                    onSeekBy = {},
                    onDisconnect = {},
                    onOpenDevicePicker = {},
                    formatTimeMs = { "00:00" },
                    onSelectTextTrack = { selectedTextTrack = it },
                    onSelectAudioTrack = { selectedAudioTrack = it },
                )
            }
        }

        val tracksButton = composeRule.onNodeWithTag("cast_tracks_button")
        tracksButton.performScrollTo().assertIsDisplayed().assertIsEnabled().performClick()
        composeRule.onNodeWithTag("cast_tracks_picker_sheet").assertIsDisplayed()
        composeRule.onNodeWithTag("cast_text_track_2").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertEquals(2L, selectedTextTrack)

        // Reopen and choose audio track
        tracksButton.performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("cast_audio_track_11").performScrollTo().performClick()
        assertEquals(11L, selectedAudioTrack)
    }
}
