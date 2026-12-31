package com.example.domain.model

import androidx.compose.runtime.Immutable

/**
 * Represents a compatible Chromecast / Google Cast-enabled device discovered on the local network.
 */
@Immutable
data class CastDeviceInfo(
    val id: String,
    val name: String,
    val description: String = "",
    val isConnected: Boolean = false,
)

/**
 * Authorized media payload sent to a connected Google Cast receiver.
 * Never includes private local file paths, offline DRM keys, or auth tokens.
 */
@Immutable
data class CastMediaPayload(
    val contentId: String,
    val title: String,
    val subtitle: String = "",
    val streamUrl: String,
    val artworkUrl: String = "",
    val mimeType: String = "",
    val durationMs: Long = 0L,
    val startPositionMs: Long = 0L,
    val isSeriesEpisode: Boolean = false,
    val seasonNumber: Int? = null,
    val episodeNumber: Int? = null,
    val isDrmProtected: Boolean = false,
)

enum class CastTrackType {
    TEXT,
    AUDIO,
}

/**
 * Subtitle / closed-caption or audio track reported by the active Google Cast receiver.
 */
@Immutable
data class CastMediaTrack(
    val id: Long,
    val type: CastTrackType,
    val name: String,
    val language: String = "",
    val isSelected: Boolean = false,
)

/**
 * Live synchronized playback state reported by the connected Cast receiver.
 */
@Immutable
data class CastPlaybackState(
    val isConnecting: Boolean = false,
    val isConnected: Boolean = false,
    val deviceId: String? = null,
    val deviceName: String? = null,
    val contentId: String? = null,
    val title: String = "",
    val subtitle: String = "",
    val artworkUrl: String = "",
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val errorMessage: String? = null,
    val isCompleted: Boolean = false,
    val volume: Float = 1f,
    val isMuted: Boolean = false,
    val availableTextTracks: List<CastMediaTrack> = emptyList(),
    val availableAudioTracks: List<CastMediaTrack> = emptyList(),
    val activeTextTrackId: Long? = null,
    val activeAudioTrackId: Long? = null,
) {
    val hasSelectableTracks: Boolean
        get() = availableTextTracks.isNotEmpty() || availableAudioTracks.isNotEmpty()

    fun matchesContent(targetContentId: String?): Boolean =
        isConnected && !targetContentId.isNullOrBlank() && contentId == targetContentId
}

enum class CastHandbackReason {
    USER_DISCONNECTED,
    CONNECTION_LOST,
    MEDIA_ENDED,
}

/**
 * Emitted once when an active Cast session hands playback back to mobile ExoPlayer.
 */
@Immutable
data class CastHandbackEvent(
    val eventId: Long,
    val contentId: String?,
    val positionMs: Long,
    val durationMs: Long,
    val reason: CastHandbackReason,
)

sealed interface CastEligibilityResult {
    data class Eligible(val remoteStreamUrl: String) : CastEligibilityResult
    data class Ineligible(val reason: String) : CastEligibilityResult

    val isEligible: Boolean
        get() = this is Eligible
}

/**
 * Pure policy enforcing authorized, safe, DRM-compliant Google Cast playback eligibility.
 */
object CastEligibilityPolicy {

    fun evaluate(
        item: CatalogItem?,
        activeMediaUrl: String,
        isTrailer: Boolean,
        isPreviewMode: Boolean,
        offlineMode: Boolean,
        isUsingVerifiedOffline: Boolean,
        isDrmProtected: Boolean,
        isDrmBlocked: Boolean,
    ): CastEligibilityResult {
        if (item == null) {
            return CastEligibilityResult.Ineligible("No playable title is currently selected.")
        }
        if (offlineMode) {
            return CastEligibilityResult.Ineligible(
                "Casting requires an active internet connection and the same Wi-Fi network as your Cast device.",
            )
        }
        if (isPreviewMode || item.isLocalPreview) {
            return CastEligibilityResult.Ineligible(
                "Local preview entries cannot be cast to a TV.",
            )
        }
        if (isDrmBlocked || isDrmProtected) {
            return CastEligibilityResult.Ineligible(
                "This DRM-protected title requires a compatible licensed Cast receiver.",
            )
        }

        // Never attempt to cast app-private local offline files; use only the authorized remote URL when online.
        val candidateUrl = when {
            isTrailer -> item.trailerUrl.trim()
            isUsingVerifiedOffline -> item.playableUrl.trim()
            else -> activeMediaUrl.trim().ifBlank { item.playableUrl.trim() }
        }

        if (candidateUrl.isBlank()) {
            return CastEligibilityResult.Ineligible(
                "No authorized streaming URL is available to cast for this title.",
            )
        }

        val lower = candidateUrl.lowercase()
        if (lower.startsWith("file://") || lower.startsWith("content://") || lower.startsWith("android.resource://")) {
            return CastEligibilityResult.Ineligible(
                "Offline-only local files cannot be sent to a Cast device.",
            )
        }
        if (!UrlValidator.isSafeMediaUrl(candidateUrl)) {
            return CastEligibilityResult.Ineligible(
                "Only authorized HTTPS streaming sources can be cast.",
            )
        }
        if (containsEmbeddedCredentials(candidateUrl)) {
            return CastEligibilityResult.Ineligible(
                "Streaming URL contains embedded credentials and cannot be cast safely.",
            )
        }

        return CastEligibilityResult.Eligible(remoteStreamUrl = candidateUrl)
    }

    internal fun containsEmbeddedCredentials(url: String): Boolean {
        val schemeEnd = url.indexOf("://")
        if (schemeEnd < 0) return false
        val afterScheme = url.substring(schemeEnd + 3)
        val authorityEnd = afterScheme.indexOfAny(charArrayOf('/', '?', '#')).let { if (it < 0) afterScheme.length else it }
        val authority = afterScheme.substring(0, authorityEnd)
        return authority.contains('@')
    }
}

/**
 * Pure helpers for Cast MIME resolution, position preservation, seeking, and safe UI error strings.
 */
object CastSessionHandoffPolicy {
    const val SEEK_INCREMENT_MS: Long = 10_000L

    fun resolveMimeType(streamUrl: String, explicitMimeType: String = ""): String {
        val explicit = explicitMimeType.trim()
        if (explicit.isNotBlank() && explicit.contains('/')) {
            return explicit
        }
        val cleanPath = streamUrl.substringBefore('?').substringBefore('#').lowercase()
        return when {
            cleanPath.endsWith(".m3u8") -> "application/x-mpegURL"
            cleanPath.endsWith(".mpd") -> "application/dash+xml"
            cleanPath.endsWith(".webm") -> "video/webm"
            cleanPath.endsWith(".mp3") -> "audio/mpeg"
            cleanPath.endsWith(".aac") -> "audio/aac"
            cleanPath.endsWith(".m4a") -> "audio/mp4"
            else -> "video/mp4"
        }
    }

    fun clampPositionMs(positionMs: Long, durationMs: Long): Long {
        val nonNegative = positionMs.coerceAtLeast(0L)
        return if (durationMs > 0L) nonNegative.coerceAtMost(durationMs) else nonNegative
    }

    fun seekBy(currentPositionMs: Long, deltaMs: Long, durationMs: Long): Long =
        clampPositionMs(currentPositionMs + deltaMs, durationMs)

    fun sanitizeArtworkUrl(artworkUrl: String?): String {
        val trimmed = artworkUrl?.trim().orEmpty()
        return if (UrlValidator.isSafeImageUrl(trimmed) && !CastEligibilityPolicy.containsEmbeddedCredentials(trimmed)) {
            trimmed
        } else {
            ""
        }
    }

    fun sanitizeErrorMessage(rawMessage: String?): String {
        val fallback = "Unable to connect to the Cast device. Continuing playback on your phone."
        if (rawMessage.isNullOrBlank()) return fallback
        // Strip URLs, query strings, or token-like values so private data is never exposed in UI errors.
        val scrubbed = rawMessage
            .replace(Regex("https?://\\S+", RegexOption.IGNORE_CASE), "[stream]")
            .replace(Regex("(token|key|auth|signature)=[^&\\s]+", RegexOption.IGNORE_CASE), "$1=[hidden]")
            .trim()
        return if (scrubbed.length > 140) fallback else scrubbed.ifBlank { fallback }
    }

    fun clampVolume(volume: Float): Float =
        if (volume.isNaN()) 0f else volume.coerceIn(0f, 1f)

    fun mergeActiveTrackIds(
        currentActiveIds: LongArray?,
        availableTracks: List<CastMediaTrack>,
        typeToUpdate: CastTrackType,
        selectedTrackId: Long?,
    ): LongArray {
        val idsOfUpdatedType = availableTracks
            .filter { it.type == typeToUpdate }
            .map { it.id }
            .toSet()
        val preserved = currentActiveIds
            ?.filter { it !in idsOfUpdatedType }
            ?.toMutableList()
            ?: mutableListOf()
        if (selectedTrackId != null && selectedTrackId in idsOfUpdatedType) {
            preserved.add(selectedTrackId)
        }
        return preserved.distinct().toLongArray()
    }

    fun resolveRemoteIdleMessage(isError: Boolean, isCanceled: Boolean): String? = when {
        isError -> "The Cast receiver encountered a playback error. Try again or continue on your phone."
        isCanceled -> "Cast playback was canceled on the receiving device."
        else -> null
    }

    fun shouldShowPlayerCastButton(
        castSdkIntegrated: Boolean,
        castState: CastAvailabilityState,
        eligibility: CastEligibilityResult,
        isTelevision: Boolean = false,
    ): Boolean {
        if (isTelevision) return false
        if (!castSdkIntegrated || castState is CastAvailabilityState.Unavailable) return false
        if (castState is CastAvailabilityState.Connected || castState is CastAvailabilityState.Connecting) return true
        return eligibility.isEligible
    }

    fun shouldShowTopBarCastButton(
        castSdkIntegrated: Boolean,
        castState: CastAvailabilityState,
        isTelevision: Boolean,
        isOffline: Boolean,
    ): Boolean {
        if (isTelevision || isOffline) return false
        if (!castSdkIntegrated || castState is CastAvailabilityState.Unavailable) return false
        return true
    }

    fun shouldShowMiniController(
        castPlayback: CastPlaybackState,
        isTelevision: Boolean,
        isOnPlayerRoute: Boolean,
    ): Boolean {
        if (isTelevision || isOnPlayerRoute) return false
        return (castPlayback.isConnected || castPlayback.isConnecting) &&
            (!castPlayback.contentId.isNullOrBlank() || castPlayback.title.isNotBlank())
    }

    fun buildPayload(
        item: CatalogItem,
        remoteStreamUrl: String,
        isTrailer: Boolean,
        durationMs: Long,
        startPositionMs: Long,
        explicitMimeType: String = "",
    ): CastMediaPayload {
        val isSeriesEpisode = !isTrailer &&
            (item.contentType == ContentType.EPISODE || (item.seriesId != null && item.episodeNumber != null))
        val subtitle = when {
            isTrailer -> "Trailer"
            isSeriesEpisode && item.episodeNumber != null ->
                "Season ${item.seasonNumber ?: 1} · Episode ${item.episodeNumber}"
            item.category == ContentCategory.MASIH_MUSIC && item.artistOrCreator.isNotBlank() ->
                item.artistOrCreator
            item.genre.isNotBlank() -> item.genre
            else -> ""
        }
        val effectiveDuration = if (durationMs > 0L) durationMs else (item.durationSeconds * 1000L).coerceAtLeast(0L)
        return CastMediaPayload(
            contentId = item.contentId,
            title = item.title,
            subtitle = subtitle,
            streamUrl = remoteStreamUrl,
            artworkUrl = sanitizeArtworkUrl(item.wideImageUrl.ifBlank { item.primaryImageUrl }),
            mimeType = resolveMimeType(remoteStreamUrl, explicitMimeType),
            durationMs = effectiveDuration,
            startPositionMs = clampPositionMs(startPositionMs, effectiveDuration),
            isSeriesEpisode = isSeriesEpisode,
            seasonNumber = item.seasonNumber,
            episodeNumber = item.episodeNumber,
            isDrmProtected = false,
        )
    }
}
