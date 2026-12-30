package com.example.ui.player

import android.content.Context
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.TrackGroup
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.LoadControl
import androidx.media3.exoplayer.trackselection.AdaptiveTrackSelection
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import androidx.media3.exoplayer.upstream.DefaultBandwidthMeter
import com.example.domain.model.AbrLoadControlConfig
import com.example.domain.model.AbrTrackSelectionConfig
import com.example.domain.model.AdaptiveStreamingPolicy
import com.example.domain.model.PreferredStreamingQuality

/**
 * Configures real AndroidX Media3 Adaptive Bitrate Streaming (ABR) components:
 * - [DefaultBandwidthMeter] for live network throughput estimation
 * - [AdaptiveTrackSelection.Factory] + [DefaultTrackSelector] with hysteresis to prevent oscillation
 * - [DefaultLoadControl] tuned for responsive startup and resilient buffering
 *
 * Offline downloaded files bypass network-based adaptive switching and caps completely.
 */
@OptIn(UnstableApi::class)
object Media3AbrEngine {

    fun createBandwidthMeter(context: Context): DefaultBandwidthMeter =
        DefaultBandwidthMeter.Builder(context.applicationContext)
            .setResetOnNetworkTypeChange(true)
            .build()

    fun createLoadControl(
        config: AbrLoadControlConfig = AbrLoadControlConfig(),
    ): LoadControl =
        DefaultLoadControl.Builder()
            .setBufferDurationsMs(
                config.minBufferMs,
                config.maxBufferMs,
                config.bufferForPlaybackMs,
                config.bufferForPlaybackAfterRebufferMs,
            )
            .setBackBuffer(config.backBufferDurationMs, /* retainBackBufferFromKeyframe = */ false)
            .setPrioritizeTimeOverSizeThresholds(true)
            .build()

    fun createTrackSelector(
        context: Context,
        isOfflineDownload: Boolean,
        highQualityPlayback: Boolean,
        config: AbrTrackSelectionConfig = AbrTrackSelectionConfig(),
    ): DefaultTrackSelector {
        val adaptiveFactory = AdaptiveTrackSelection.Factory(
            config.minDurationForQualityIncreaseMs,
            config.maxDurationForQualityDecreaseMs,
            config.minDurationToRetainAfterDiscardMs,
            config.bandwidthFraction,
        )
        return DefaultTrackSelector(context.applicationContext, adaptiveFactory).apply {
            val builder = buildUponParameters()
                .setExceedVideoConstraintsIfNecessary(false)
                .setExceedRendererCapabilitiesIfNecessary(false)
            if (!isOfflineDownload && !highQualityPlayback) {
                builder.setMaxVideoSize(
                    config.maxWidthForStandardAutoPx,
                    config.maxHeightForStandardAutoPx,
                )
            }
            setParameters(builder)
        }
    }

    /**
     * Switches between Auto (Media3 adaptive bitrate) and Manual (exact user-selected rendition).
     * Strictly no-ops for offline downloaded media.
     */
    fun applyTrackSelection(
        trackSelector: DefaultTrackSelector,
        isOfflineDownload: Boolean,
        highQualityPlayback: Boolean,
        group: TrackGroup?,
        trackIndex: Int,
        config: AbrTrackSelectionConfig = AbrTrackSelectionConfig(),
    ) {
        if (isOfflineDownload) return
        val builder = trackSelector.buildUponParameters()
            .setTrackTypeDisabled(C.TRACK_TYPE_VIDEO, false)
        if (group == null) {
            builder.clearOverridesOfType(C.TRACK_TYPE_VIDEO)
            if (highQualityPlayback) {
                builder.clearVideoSizeConstraints()
            } else {
                builder.setMaxVideoSize(
                    config.maxWidthForStandardAutoPx,
                    config.maxHeightForStandardAutoPx,
                )
            }
        } else {
            // Manual selection overrides automatic size constraints so the user's choice is honored
            builder.clearVideoSizeConstraints()
            builder.setOverrideForType(TrackSelectionOverride(group, trackIndex))
        }
        trackSelector.setParameters(builder)
    }

    /**
     * Applies a persisted user quality preference against genuinely available Media3 video tracks.
     * Never invents or requests an unavailable resolution.
     */
    fun applyPreferredQualityToTracks(
        trackSelector: DefaultTrackSelector,
        tracks: Tracks,
        preferredQualityId: String,
        isOfflineDownload: Boolean,
        highQualityPlayback: Boolean,
    ): Boolean {
        if (isOfflineDownload) return false
        val pref = PreferredStreamingQuality.fromId(preferredQualityId)
        if (pref == PreferredStreamingQuality.AUTO) {
            applyTrackSelection(
                trackSelector = trackSelector,
                isOfflineDownload = false,
                highQualityPlayback = highQualityPlayback,
                group = null,
                trackIndex = 0,
            )
            return true
        }

        val candidates = mutableListOf<Triple<Int, Int, Pair<TrackGroup, Int>>>()
        tracks.groups.filter { it.type == C.TRACK_TYPE_VIDEO }.forEach { group ->
            for (i in 0 until group.length) {
                val format = group.getTrackFormat(i)
                if (format.height > 0 && group.isTrackSupported(i)) {
                    candidates += Triple(format.height, format.bitrate, group.mediaTrackGroup to i)
                }
            }
        }
        if (candidates.isEmpty()) return false

        val targetHeight = AdaptiveStreamingPolicy.resolvePreferredHeightForTracks(
            preferredQualityId = preferredQualityId,
            availableHeights = candidates.map { it.first },
        ) ?: return false

        val bestMatch = candidates
            .filter { it.first == targetHeight }
            .maxByOrNull { it.second }
            ?: return false

        applyTrackSelection(
            trackSelector = trackSelector,
            isOfflineDownload = false,
            highQualityPlayback = highQualityPlayback,
            group = bestMatch.third.first,
            trackIndex = bestMatch.third.second,
        )
        return true
    }

    /**
     * Updates auto ceiling when the user toggles "High Quality Video" in App Settings
     * without disrupting an active manual override or offline local file.
     */
    fun updateAutoQualityCeiling(
        trackSelector: DefaultTrackSelector,
        isOfflineDownload: Boolean,
        highQualityPlayback: Boolean,
        hasExplicitManualOverride: Boolean,
        config: AbrTrackSelectionConfig = AbrTrackSelectionConfig(),
    ) {
        if (isOfflineDownload || hasExplicitManualOverride) return
        val builder = trackSelector.buildUponParameters()
        if (highQualityPlayback) {
            builder.clearVideoSizeConstraints()
        } else {
            builder.setMaxVideoSize(
                config.maxWidthForStandardAutoPx,
                config.maxHeightForStandardAutoPx,
            )
        }
        trackSelector.setParameters(builder)
    }
}
