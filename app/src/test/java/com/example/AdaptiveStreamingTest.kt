package com.example

import android.content.Context
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.PlaybackException
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.AppPreferences
import com.example.domain.model.AbrRuntimeSnapshot
import com.example.domain.model.AbrTrackSelectionConfig
import com.example.domain.model.AdaptiveStreamingPolicy
import com.example.domain.model.NetworkQualityProfile
import com.example.domain.model.PreferredStreamingQuality
import com.example.domain.model.StreamFormatKind
import com.example.domain.model.StreamingQualityMode
import com.example.ui.player.Media3AbrEngine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AdaptiveStreamingTest {

    @Test
    fun `detectStreamFormat identifies HLS, DASH, progressive, offline, and unknown accurately`() {
        assertEquals(
            StreamFormatKind.HLS,
            AdaptiveStreamingPolicy.detectStreamFormat("https://cdn.example.com/master.m3u8?token=abc"),
        )
        assertEquals(
            StreamFormatKind.HLS,
            AdaptiveStreamingPolicy.detectStreamFormat(
                url = "https://cdn.example.com/stream",
                mimeType = "application/x-mpegURL",
            ),
        )
        assertEquals(
            StreamFormatKind.DASH,
            AdaptiveStreamingPolicy.detectStreamFormat("https://cdn.example.com/manifest.mpd#t=10"),
        )
        assertEquals(
            StreamFormatKind.DASH,
            AdaptiveStreamingPolicy.detectStreamFormat(
                url = "https://cdn.example.com/stream",
                mimeType = "application/dash+xml",
            ),
        )
        assertEquals(
            StreamFormatKind.PROGRESSIVE,
            AdaptiveStreamingPolicy.detectStreamFormat("https://cdn.example.com/movie.mp4"),
        )
        assertEquals(
            StreamFormatKind.PROGRESSIVE,
            AdaptiveStreamingPolicy.detectStreamFormat(
                url = "https://cdn.example.com/clip",
                mimeType = "video/mp4",
            ),
        )
        assertEquals(
            StreamFormatKind.OFFLINE_DOWNLOAD,
            AdaptiveStreamingPolicy.detectStreamFormat(
                url = "file:///storage/emulated/0/offline/master.m3u8",
                isOfflineDownload = true,
            ),
        )
        assertEquals(
            StreamFormatKind.UNKNOWN,
            AdaptiveStreamingPolicy.detectStreamFormat("https://cdn.example.com/resource"),
        )
    }

    @Test
    fun `isAdaptiveStreamingEnabled is strictly false for offline downloads and progressive streams`() {
        assertTrue(AdaptiveStreamingPolicy.isAdaptiveStreamingEnabled(StreamFormatKind.HLS, isOfflineDownload = false))
        assertTrue(AdaptiveStreamingPolicy.isAdaptiveStreamingEnabled(StreamFormatKind.DASH, isOfflineDownload = false))
        assertFalse(AdaptiveStreamingPolicy.isAdaptiveStreamingEnabled(StreamFormatKind.HLS, isOfflineDownload = true))
        assertFalse(AdaptiveStreamingPolicy.isAdaptiveStreamingEnabled(StreamFormatKind.DASH, isOfflineDownload = true))
        assertFalse(AdaptiveStreamingPolicy.isAdaptiveStreamingEnabled(StreamFormatKind.PROGRESSIVE, isOfflineDownload = false))
        assertFalse(AdaptiveStreamingPolicy.isAdaptiveStreamingEnabled(StreamFormatKind.OFFLINE_DOWNLOAD, isOfflineDownload = true))
        assertFalse(AdaptiveStreamingPolicy.isAdaptiveStreamingEnabled(StreamFormatKind.UNKNOWN, isOfflineDownload = false))
    }

    @Test
    fun `formatResolutionLabel formats standard and higher resolutions honestly`() {
        assertEquals("Unknown", AdaptiveStreamingPolicy.formatResolutionLabel(0))
        assertEquals("Unknown", AdaptiveStreamingPolicy.formatResolutionLabel(-720))
        assertEquals("240p", AdaptiveStreamingPolicy.formatResolutionLabel(240))
        assertEquals("360p", AdaptiveStreamingPolicy.formatResolutionLabel(360))
        assertEquals("480p", AdaptiveStreamingPolicy.formatResolutionLabel(480))
        assertEquals("720p HD", AdaptiveStreamingPolicy.formatResolutionLabel(720))
        assertEquals("1080p Full HD", AdaptiveStreamingPolicy.formatResolutionLabel(1080))
        assertEquals("1440p QHD", AdaptiveStreamingPolicy.formatResolutionLabel(1440))
        assertEquals("4K UHD", AdaptiveStreamingPolicy.formatResolutionLabel(2160))
        assertEquals("8K UHD", AdaptiveStreamingPolicy.formatResolutionLabel(4320))
        assertEquals("540p", AdaptiveStreamingPolicy.formatResolutionLabel(540))
    }

    @Test
    fun `resolvePreferredHeightForTracks never returns an unavailable resolution`() {
        val available = listOf(1080, 360, 720, 360, 0, -1, 480)
        assertNull(AdaptiveStreamingPolicy.resolvePreferredHeightForTracks("auto", available))
        assertEquals(720, AdaptiveStreamingPolicy.resolvePreferredHeightForTracks("720p", available))
        // Fallback to closest lower genuine rendition when 1440p is not offered
        assertEquals(1080, AdaptiveStreamingPolicy.resolvePreferredHeightForTracks("1440p", available))
        // Fallback to lowest genuine rendition when 240p is below the minimum available track
        assertEquals(360, AdaptiveStreamingPolicy.resolvePreferredHeightForTracks("240p", available))
        assertNull(AdaptiveStreamingPolicy.resolvePreferredHeightForTracks("720p", emptyList()))
        assertNull(AdaptiveStreamingPolicy.resolvePreferredHeightForTracks("720p", listOf(0, -1)))
    }

    @Test
    fun `classifyNetworkProfile and computeDropRatio handle fast, normal, slow, unstable, offline, and local files`() {
        assertEquals(
            NetworkQualityProfile.LOCAL_FILE,
            AdaptiveStreamingPolicy.classifyNetworkProfile(
                isOnline = false,
                isOfflineDownload = true,
                bandwidthEstimateBps = 100_000L,
                recentRebufferCount = 5,
            ),
        )
        assertEquals(
            NetworkQualityProfile.OFFLINE,
            AdaptiveStreamingPolicy.classifyNetworkProfile(
                isOnline = false,
                isOfflineDownload = false,
                bandwidthEstimateBps = 10_000_000L,
            ),
        )
        assertEquals(
            NetworkQualityProfile.UNSTABLE,
            AdaptiveStreamingPolicy.classifyNetworkProfile(
                isOnline = true,
                isOfflineDownload = false,
                bandwidthEstimateBps = 8_000_000L,
                recentRebufferCount = 2,
            ),
        )
        assertEquals(
            NetworkQualityProfile.UNSTABLE,
            AdaptiveStreamingPolicy.classifyNetworkProfile(
                isOnline = true,
                isOfflineDownload = false,
                bandwidthEstimateBps = 4_000_000L,
                recentBandwidthDropRatio = 0.5,
            ),
        )
        assertEquals(
            NetworkQualityProfile.FAST,
            AdaptiveStreamingPolicy.classifyNetworkProfile(
                isOnline = true,
                isOfflineDownload = false,
                bandwidthEstimateBps = 8_500_000L,
            ),
        )
        assertEquals(
            NetworkQualityProfile.NORMAL,
            AdaptiveStreamingPolicy.classifyNetworkProfile(
                isOnline = true,
                isOfflineDownload = false,
                bandwidthEstimateBps = 2_500_000L,
            ),
        )
        assertEquals(
            NetworkQualityProfile.SLOW,
            AdaptiveStreamingPolicy.classifyNetworkProfile(
                isOnline = true,
                isOfflineDownload = false,
                bandwidthEstimateBps = 600_000L,
            ),
        )
        assertEquals(0.0, AdaptiveStreamingPolicy.computeDropRatio(0L, 1_000_000L), 0.0001)
        assertEquals(0.0, AdaptiveStreamingPolicy.computeDropRatio(1_000_000L, 2_000_000L), 0.0001)
        assertEquals(0.6, AdaptiveStreamingPolicy.computeDropRatio(5_000_000L, 2_000_000L), 0.0001)
    }

    @Test
    fun `shouldAttemptAutoRecovery allows bounded retries only for online transient network errors`() {
        assertTrue(
            AdaptiveStreamingPolicy.shouldAttemptAutoRecovery(
                errorCode = PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED,
                retryCount = 0,
                isOnline = true,
                isOfflineDownload = false,
            ),
        )
        assertTrue(
            AdaptiveStreamingPolicy.shouldAttemptAutoRecovery(
                errorCode = PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT,
                retryCount = 1,
                isOnline = true,
                isOfflineDownload = false,
            ),
        )
        assertFalse(
            AdaptiveStreamingPolicy.shouldAttemptAutoRecovery(
                errorCode = PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT,
                retryCount = AdaptiveStreamingPolicy.MAX_AUTO_RECOVERY_ATTEMPTS,
                isOnline = true,
                isOfflineDownload = false,
            ),
        )
        assertFalse(
            AdaptiveStreamingPolicy.shouldAttemptAutoRecovery(
                errorCode = PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED,
                retryCount = 0,
                isOnline = false,
                isOfflineDownload = false,
            ),
        )
        assertFalse(
            AdaptiveStreamingPolicy.shouldAttemptAutoRecovery(
                errorCode = PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED,
                retryCount = 0,
                isOnline = true,
                isOfflineDownload = true,
            ),
        )
        assertFalse(
            AdaptiveStreamingPolicy.shouldAttemptAutoRecovery(
                errorCode = PlaybackException.ERROR_CODE_PARSING_CONTAINER_MALFORMED,
                retryCount = 0,
                isOnline = true,
                isOfflineDownload = false,
            ),
        )
        assertEquals(1_500L, AdaptiveStreamingPolicy.recoveryBackoffMs(0))
        assertEquals(3_500L, AdaptiveStreamingPolicy.recoveryBackoffMs(1))
        assertEquals(5_000L, AdaptiveStreamingPolicy.recoveryBackoffMs(2))
    }

    @Test
    fun `AbrRuntimeSnapshot formats compact badge and bandwidth label clearly`() {
        val autoPlaying = AbrRuntimeSnapshot(
            mode = StreamingQualityMode.AUTO,
            activeHeightPx = 1080,
            estimatedBandwidthBps = 7_250_000L,
            networkProfile = NetworkQualityProfile.FAST,
        )
        assertEquals("Auto · 1080p Full HD", autoPlaying.compactStatusBadge)
        assertEquals("Fast Connection · Est. 7.3 Mbps", autoPlaying.bandwidthLabel)

        val slowManual = AbrRuntimeSnapshot(
            mode = StreamingQualityMode.MANUAL,
            preferredQualityId = PreferredStreamingQuality.P480.id,
            activeHeightPx = 480,
            estimatedBandwidthBps = 640_000L,
            networkProfile = NetworkQualityProfile.SLOW,
        )
        assertEquals("480p", slowManual.compactStatusBadge)
        assertEquals("Slow Connection · Est. 640 kbps", slowManual.bandwidthLabel)

        val offline = AbrRuntimeSnapshot(
            isOfflinePlayback = true,
            activeHeightPx = 720,
            estimatedBandwidthBps = 9_000_000L,
            networkProfile = NetworkQualityProfile.LOCAL_FILE,
        )
        assertEquals("720p HD", offline.compactStatusBadge)
        assertEquals("Local file · Network adaptation disabled", offline.bandwidthLabel)
    }

    @OptIn(UnstableApi::class)
    @Test
    fun `Media3AbrEngine configures bandwidth meter, load control, and track selector respecting offline and quality caps`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val config = AbrTrackSelectionConfig()

        val bandwidthMeter = Media3AbrEngine.createBandwidthMeter(context)
        assertNotNull(bandwidthMeter)

        val loadControl = Media3AbrEngine.createLoadControl()
        assertTrue(loadControl is DefaultLoadControl)

        val standardOnlineSelector = Media3AbrEngine.createTrackSelector(
            context = context,
            isOfflineDownload = false,
            highQualityPlayback = false,
            config = config,
        )
        assertEquals(config.maxWidthForStandardAutoPx, standardOnlineSelector.parameters.maxVideoWidth)
        assertEquals(config.maxHeightForStandardAutoPx, standardOnlineSelector.parameters.maxVideoHeight)

        val highQualityOnlineSelector = Media3AbrEngine.createTrackSelector(
            context = context,
            isOfflineDownload = false,
            highQualityPlayback = true,
            config = config,
        )
        assertEquals(Int.MAX_VALUE, highQualityOnlineSelector.parameters.maxVideoWidth)
        assertEquals(Int.MAX_VALUE, highQualityOnlineSelector.parameters.maxVideoHeight)

        val offlineSelector = Media3AbrEngine.createTrackSelector(
            context = context,
            isOfflineDownload = true,
            highQualityPlayback = false,
            config = config,
        )
        assertEquals(Int.MAX_VALUE, offlineSelector.parameters.maxVideoWidth)
        assertEquals(Int.MAX_VALUE, offlineSelector.parameters.maxVideoHeight)

        // Manual override blocks automatic ceiling changes
        Media3AbrEngine.updateAutoQualityCeiling(
            trackSelector = highQualityOnlineSelector,
            isOfflineDownload = false,
            highQualityPlayback = false,
            hasExplicitManualOverride = true,
            config = config,
        )
        assertEquals(Int.MAX_VALUE, highQualityOnlineSelector.parameters.maxVideoWidth)

        // Auto mode applies ceiling change
        Media3AbrEngine.updateAutoQualityCeiling(
            trackSelector = highQualityOnlineSelector,
            isOfflineDownload = false,
            highQualityPlayback = false,
            hasExplicitManualOverride = false,
            config = config,
        )
        assertEquals(config.maxWidthForStandardAutoPx, highQualityOnlineSelector.parameters.maxVideoWidth)
        assertEquals(config.maxHeightForStandardAutoPx, highQualityOnlineSelector.parameters.maxVideoHeight)

        // Offline playback ignores ceiling changes completely
        Media3AbrEngine.updateAutoQualityCeiling(
            trackSelector = offlineSelector,
            isOfflineDownload = true,
            highQualityPlayback = false,
            hasExplicitManualOverride = false,
            config = config,
        )
        assertEquals(Int.MAX_VALUE, offlineSelector.parameters.maxVideoWidth)
        assertEquals(C.TRACK_TYPE_VIDEO, C.TRACK_TYPE_VIDEO)
    }

    @Test
    fun `AppPreferences persists preferredStreamingQuality independently of defaultDownloadQuality`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = AppPreferences(context)

        prefs.setDefaultDownloadQuality("1080p")
        prefs.setPreferredStreamingQuality("480p")
        val afterUpdate = prefs.settings.first()
        assertEquals("1080p", afterUpdate.defaultDownloadQuality)
        assertEquals("480p", afterUpdate.preferredStreamingQuality)

        prefs.setPreferredStreamingQuality("   ")
        val afterBlankReset = prefs.settings.first()
        assertEquals("1080p", afterBlankReset.defaultDownloadQuality)
        assertEquals("auto", afterBlankReset.preferredStreamingQuality)
    }
}
