package com.example.domain.model

import androidx.compose.runtime.Immutable
import androidx.media3.common.PlaybackException

enum class StreamingQualityMode(val id: String, val label: String) {
    AUTO("auto", "Auto"),
    MANUAL("manual", "Manual"),
}

enum class PreferredStreamingQuality(
    val id: String,
    val label: String,
    val targetHeightPx: Int?,
) {
    AUTO("auto", "Auto", null),
    P240("240p", "240p", 240),
    P360("360p", "360p", 360),
    P480("480p", "480p", 480),
    P720("720p", "720p HD", 720),
    P1080("1080p", "1080p Full HD", 1080),
    P1440("1440p", "1440p QHD", 1440),
    P2160("2160p", "4K UHD", 2160);

    companion object {
        fun fromId(raw: String?): PreferredStreamingQuality {
            val normalized = raw?.trim()?.lowercase().orEmpty()
            return entries.firstOrNull { it.id.equals(normalized, ignoreCase = true) } ?: AUTO
        }
    }
}

enum class StreamFormatKind(val label: String, val supportsAdaptiveTracks: Boolean) {
    HLS("HLS Adaptive", true),
    DASH("DASH Adaptive", true),
    PROGRESSIVE("Fixed / Progressive", false),
    OFFLINE_DOWNLOAD("Offline Download", false),
    UNKNOWN("Unknown Source", false),
}

enum class NetworkQualityProfile(val label: String) {
    FAST("Fast Connection"),
    NORMAL("Normal Connection"),
    SLOW("Slow Connection"),
    UNSTABLE("Unstable Connection"),
    OFFLINE("Offline"),
    LOCAL_FILE("Offline Local File"),
}

@Immutable
data class AbrLoadControlConfig(
    val minBufferMs: Int = 15_000,
    val maxBufferMs: Int = 50_000,
    val bufferForPlaybackMs: Int = 1_500,
    val bufferForPlaybackAfterRebufferMs: Int = 3_000,
    val backBufferDurationMs: Int = 10_000,
)

@Immutable
data class AbrTrackSelectionConfig(
    val minDurationForQualityIncreaseMs: Int = 12_000,
    val maxDurationForQualityDecreaseMs: Int = 20_000,
    val minDurationToRetainAfterDiscardMs: Int = 20_000,
    val bandwidthFraction: Float = 0.72f,
    val bufferedFractionToLiveEdgeForQualityIncrease: Float = 0.75f,
    val maxWidthForStandardAutoPx: Int = 1280,
    val maxHeightForStandardAutoPx: Int = 720,
)

@Immutable
data class AbrRuntimeSnapshot(
    val streamFormat: StreamFormatKind = StreamFormatKind.UNKNOWN,
    val isOfflinePlayback: Boolean = false,
    val mode: StreamingQualityMode = StreamingQualityMode.AUTO,
    val preferredQualityId: String = PreferredStreamingQuality.AUTO.id,
    val activeHeightPx: Int? = null,
    val activeBitrateBps: Int = 0,
    val estimatedBandwidthBps: Long = 0L,
    val networkProfile: NetworkQualityProfile = NetworkQualityProfile.NORMAL,
    val availableRenditionCount: Int = 0,
    val isAdaptiveSource: Boolean = false,
    val recoveryAttemptCount: Int = 0,
) {
    val activeQualityLabel: String
        get() = activeHeightPx?.takeIf { it > 0 }?.let {
            AdaptiveStreamingPolicy.formatResolutionLabel(it)
        }.orEmpty()

    val compactStatusBadge: String
        get() = when {
            isOfflinePlayback -> activeQualityLabel.ifBlank { "Offline" }
            mode == StreamingQualityMode.AUTO && activeQualityLabel.isNotBlank() -> "Auto · $activeQualityLabel"
            mode == StreamingQualityMode.AUTO -> "Auto"
            activeQualityLabel.isNotBlank() -> activeQualityLabel
            else -> PreferredStreamingQuality.fromId(preferredQualityId).label
        }

    val bandwidthLabel: String
        get() = when {
            isOfflinePlayback -> "Local file · Network adaptation disabled"
            estimatedBandwidthBps <= 0L -> networkProfile.label
            estimatedBandwidthBps >= 1_000_000L -> {
                val mbps = estimatedBandwidthBps / 1_000_000.0
                "${networkProfile.label} · Est. ${String.format(java.util.Locale.US, "%.1f", mbps)} Mbps"
            }
            else -> {
                val kbps = estimatedBandwidthBps / 1_000L
                "${networkProfile.label} · Est. $kbps kbps"
            }
        }
}

/**
 * Pure, deterministic adaptive-streaming policy shared by Media3 player wiring,
 * settings UI, and JVM/Robolectric tests. Never invents resolutions or fake speeds.
 */
object AdaptiveStreamingPolicy {
    const val MAX_AUTO_RECOVERY_ATTEMPTS = 2
    const val FAST_BANDWIDTH_THRESHOLD_BPS = 6_000_000L
    const val NORMAL_BANDWIDTH_THRESHOLD_BPS = 1_500_000L
    const val UNSTABLE_DROP_RATIO = 0.45

    fun formatResolutionLabel(heightPx: Int): String = when {
        heightPx <= 0 -> "Unknown"
        heightPx == 240 -> "240p"
        heightPx == 360 -> "360p"
        heightPx == 480 -> "480p"
        heightPx == 720 -> "720p HD"
        heightPx == 1080 -> "1080p Full HD"
        heightPx == 1440 -> "1440p QHD"
        heightPx == 2160 -> "4K UHD"
        heightPx >= 4320 -> "8K UHD"
        else -> "${heightPx}p"
    }

    fun detectStreamFormat(
        url: String,
        mimeType: String = "",
        isOfflineDownload: Boolean = false,
    ): StreamFormatKind {
        if (isOfflineDownload) return StreamFormatKind.OFFLINE_DOWNLOAD
        val cleanUrl = url.lowercase().substringBefore('?').substringBefore('#')
        val cleanMime = mimeType.lowercase()
        return when {
            cleanUrl.endsWith(".m3u8") ||
                cleanMime.contains("mpegurl") ||
                cleanMime.contains("x-mpegurl") -> StreamFormatKind.HLS

            cleanUrl.endsWith(".mpd") ||
                cleanMime.contains("dash+xml") -> StreamFormatKind.DASH

            cleanUrl.endsWith(".mp4") ||
                cleanUrl.endsWith(".mkv") ||
                cleanUrl.endsWith(".webm") ||
                cleanMime.startsWith("video/") -> StreamFormatKind.PROGRESSIVE

            else -> StreamFormatKind.UNKNOWN
        }
    }

    /**
     * Offline downloaded videos MUST NEVER apply network-based adaptive quality switching.
     */
    fun isAdaptiveStreamingEnabled(
        streamFormat: StreamFormatKind,
        isOfflineDownload: Boolean,
    ): Boolean = !isOfflineDownload && streamFormat.supportsAdaptiveTracks

    fun buildSortedUniqueHeights(rawHeights: List<Int>): List<Int> =
        rawHeights.filter { it > 0 }.distinct().sorted()

    /**
     * Resolves the user's persisted quality preference strictly against genuinely available
     * renditions from Media3 tracks.
     * - Returns `null` when Auto mode should be used.
     * - Returns exact height if present; otherwise closest LOWER available rendition.
     * - Never returns a resolution absent from [availableHeights].
     */
    fun resolvePreferredHeightForTracks(
        preferredQualityId: String,
        availableHeights: List<Int>,
    ): Int? {
        val pref = PreferredStreamingQuality.fromId(preferredQualityId)
        val target = pref.targetHeightPx ?: return null
        val sorted = buildSortedUniqueHeights(availableHeights)
        if (sorted.isEmpty()) return null
        if (sorted.contains(target)) return target
        return sorted.lastOrNull { it <= target } ?: sorted.first()
    }

    fun classifyNetworkProfile(
        isOnline: Boolean,
        isOfflineDownload: Boolean,
        bandwidthEstimateBps: Long,
        recentRebufferCount: Int = 0,
        recentBandwidthDropRatio: Double = 0.0,
    ): NetworkQualityProfile = when {
        isOfflineDownload -> NetworkQualityProfile.LOCAL_FILE
        !isOnline -> NetworkQualityProfile.OFFLINE
        recentRebufferCount >= 2 || recentBandwidthDropRatio >= UNSTABLE_DROP_RATIO ->
            NetworkQualityProfile.UNSTABLE
        bandwidthEstimateBps >= FAST_BANDWIDTH_THRESHOLD_BPS -> NetworkQualityProfile.FAST
        bandwidthEstimateBps >= NORMAL_BANDWIDTH_THRESHOLD_BPS -> NetworkQualityProfile.NORMAL
        bandwidthEstimateBps > 0L -> NetworkQualityProfile.SLOW
        else -> NetworkQualityProfile.NORMAL
    }

    fun computeDropRatio(previousBps: Long, currentBps: Long): Double {
        if (previousBps <= 0L || currentBps <= 0L || currentBps >= previousBps) return 0.0
        return (previousBps - currentBps).toDouble() / previousBps.toDouble()
    }

    /**
     * Allows bounded automatic recovery solely for transient network playback interruptions
     * while online and playing remote streams (never on offline local files or format errors).
     */
    fun shouldAttemptAutoRecovery(
        errorCode: Int,
        retryCount: Int,
        isOnline: Boolean,
        isOfflineDownload: Boolean,
    ): Boolean {
        if (isOfflineDownload || !isOnline || retryCount >= MAX_AUTO_RECOVERY_ATTEMPTS) return false
        return when (errorCode) {
            PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED,
            PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT,
            PlaybackException.ERROR_CODE_TIMEOUT,
            PlaybackException.ERROR_CODE_BEHIND_LIVE_WINDOW,
            -> true
            else -> false
        }
    }

    fun recoveryBackoffMs(attemptIndex: Int): Long = when (attemptIndex) {
        0 -> 1_500L
        1 -> 3_500L
        else -> 5_000L
    }
}
