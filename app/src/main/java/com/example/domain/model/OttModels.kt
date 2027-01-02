package com.example.domain.model

import androidx.compose.runtime.Immutable

/**
 * Primary OTT content categories dynamically backed by Firestore.
 */
enum class ContentCategory(val id: String, val displayName: String, val shortLabel: String) {
    CHRISTIAN_MOVIES("christian_movies", "Movies", "Movies"),
    AI_BIBLE_SERIES("ai_bible_series", "Series", "Series"),
    MASIH_MUSIC("masih_music", "Music", "Music"),
    ANIMATED_STORIES("3d_animated_stories", "3D Animated Stories", "3D Stories");

    companion object {
        fun fromRaw(raw: String?): ContentCategory {
            val normalized = raw?.trim()?.lowercase().orEmpty()
            return when {
                normalized.contains("movie") || normalized.contains("film") -> CHRISTIAN_MOVIES
                normalized.contains("bible") || normalized.contains("series") || normalized.contains("episode") -> AI_BIBLE_SERIES
                normalized.contains("music") || normalized.contains("song") || normalized.contains("worship") -> MASIH_MUSIC
                normalized.contains("3d") || normalized.contains("animat") || normalized.contains("stor") -> ANIMATED_STORIES
                else -> entries.firstOrNull { it.id == normalized } ?: CHRISTIAN_MOVIES
            }
        }

        /**
         * Strict parser for remote catalog ingestion. Accepts only canonical Masih/Christian
         * category IDs and returns null for blank or unknown values instead of defaulting.
         */
        fun fromRawStrictOrNull(raw: String?): ContentCategory? {
            val normalized = raw?.trim()?.lowercase().orEmpty()
            if (normalized.isEmpty()) return null
            return entries.firstOrNull { it.id == normalized }
        }
    }
}

enum class ContentType(val raw: String) {
    MOVIE("movie"),
    SERIES("series"),
    EPISODE("episode"),
    SONG("song"),
    MUSIC_VIDEO("music_video"),
    PLAYLIST("playlist"),
    ANIMATED_STORY("animated_story"),
    ANIMATED_SERIES("animated_series");

    companion object {
        fun fromRaw(raw: String?, category: ContentCategory): ContentType {
            val normalized = raw?.trim()?.lowercase().orEmpty()
            return entries.firstOrNull { it.raw == normalized } ?: when (category) {
                ContentCategory.CHRISTIAN_MOVIES -> MOVIE
                ContentCategory.AI_BIBLE_SERIES -> SERIES
                ContentCategory.MASIH_MUSIC -> SONG
                ContentCategory.ANIMATED_STORIES -> ANIMATED_STORY
            }
        }
    }
}

enum class DownloadStatus(val raw: String) {
    QUEUED("queued"),
    DOWNLOADING("downloading"),
    PAUSED("paused"),
    COMPLETED("completed"),
    FAILED("failed");

    companion object {
        fun fromRaw(raw: String?): DownloadStatus =
            entries.firstOrNull { it.raw == raw } ?: QUEUED
    }
}

@Immutable
data class CatalogItem(
    val contentId: String,
    val title: String,
    val description: String = "",
    val category: ContentCategory = ContentCategory.CHRISTIAN_MOVIES,
    val contentType: ContentType = ContentType.MOVIE,
    val posterUrl: String = "",
    val thumbnailUrl: String = "",
    val videoUrl: String = "",
    val audioUrl: String = "",
    val trailerUrl: String = "",
    val subtitleUrl: String = "",
    val artistOrCreator: String = "",
    val genre: String = "",
    val language: String = "",
    val ageRating: String = "",
    val releaseYear: Int = 0,
    val durationSeconds: Long = 0L,
    val seasonNumber: Int? = null,
    val episodeNumber: Int? = null,
    val seriesId: String? = null,
    val collectionTags: Set<String> = emptySet(),
    val isFeatured: Boolean = false,
    val isTrending: Boolean = false,
    val isUpcoming: Boolean = false,
    val isDownloadable: Boolean = false,
    val isFamilyFriendly: Boolean = false,
    val publishStatus: String = "published",
    val createdAtMillis: Long = 0L,
    val updatedAtMillis: Long = 0L,
    val localBackdropKey: String = "",
    val isLocalPreview: Boolean = false,
    val introStartMs: Long? = null,
    val introEndMs: Long? = null,
    val recapStartMs: Long? = null,
    val recapEndMs: Long? = null,
    val cast: List<String> = emptyList(),
    val director: String = "",
    val ratingScore: Double? = null,
    val expectedReleaseDateMillis: Long? = null,
    val isKidsEligible: Boolean? = null,
) {
    val primaryImageUrl: String
        get() = posterUrl.ifBlank { thumbnailUrl }

    val wideImageUrl: String
        get() = thumbnailUrl.ifBlank { posterUrl }

    val playableUrl: String
        get() = videoUrl.ifBlank { audioUrl }

    val hasValidStream: Boolean
        get() = UrlValidator.isSafeMediaUrl(playableUrl)

    val hasValidTrailer: Boolean
        get() = UrlValidator.isSafeMediaUrl(trailerUrl)

    val hasRealRating: Boolean
        get() = ratingScore != null && ratingScore > 0.0 && ratingScore <= 10.0

    val hasExpectedReleaseDate: Boolean
        get() = expectedReleaseDateMillis != null && expectedReleaseDateMillis > 0L

    val isMovieLike: Boolean
        get() = contentType == ContentType.MOVIE || contentType == ContentType.ANIMATED_STORY ||
            (category == ContentCategory.CHRISTIAN_MOVIES && contentType != ContentType.EPISODE && contentType != ContentType.SERIES)

    val isSeriesLike: Boolean
        get() = contentType == ContentType.SERIES || contentType == ContentType.ANIMATED_SERIES ||
            contentType == ContentType.EPISODE || category == ContentCategory.AI_BIBLE_SERIES

    val hasValidIntroRange: Boolean
        get() = introStartMs != null && introEndMs != null && introStartMs >= 0L && introEndMs > introStartMs

    val hasValidRecapRange: Boolean
        get() = recapStartMs != null && recapEndMs != null && recapStartMs >= 0L && recapEndMs > recapStartMs

    val formattedDuration: String
        get() {
            if (durationSeconds <= 0L) return ""
            val hours = durationSeconds / 3600
            val minutes = (durationSeconds % 3600) / 60
            val seconds = durationSeconds % 60
            return when {
                hours > 0 -> "${hours}h ${minutes}m"
                minutes > 0 -> "${minutes}m"
                else -> "${seconds}s"
            }
        }
}

@Immutable
data class UserProfile(
    val profileId: String,
    val name: String,
    val avatarUri: String = "",
    val isKids: Boolean = false,
    val isActive: Boolean = false,
    val createdAt: Long = 0L,
    val isPrimary: Boolean = false,
    val updatedAt: Long = 0L,
)

@Immutable
data class ContinueWatchingEntry(
    val contentId: String,
    val profileId: String,
    val seriesId: String?,
    val title: String,
    val category: ContentCategory,
    val posterUrl: String,
    val thumbnailUrl: String,
    val positionMs: Long,
    val durationMs: Long,
    val lastWatchedAt: Long,
    val completed: Boolean,
    val contentType: String = "movie",
    val episodeId: String? = null,
    val seasonNumber: Int? = null,
    val episodeNumber: Int? = null,
    val updatedAtMillis: Long = lastWatchedAt,
    val syncStatus: SyncRecordStatus = SyncRecordStatus.LOCAL_ONLY,
) {
    val progressFraction: Float
        get() = if (durationMs > 0L) {
            (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
        } else {
            0f
        }

    val episodeLabel: String
        get() = PlaybackSyncPolicy.formatEpisodeLabel(seasonNumber, episodeNumber)
}

@Immutable
data class DownloadItem(
    val contentId: String,
    val title: String,
    val category: ContentCategory,
    val posterUrl: String,
    val streamUrl: String,
    val bytesDownloaded: Long,
    val totalBytes: Long,
    val status: DownloadStatus,
    val isRightsCleared: Boolean,
    val updatedAt: Long,
    val profileId: String = DataOwnerPolicy.DEFAULT_PROFILE_ID,
    val contentType: ContentType = ContentType.MOVIE,
    val seriesId: String? = null,
    val seriesTitle: String = "",
    val seasonNumber: Int? = null,
    val episodeNumber: Int? = null,
    val durationSeconds: Long = 0L,
    val localPath: String = "",
    val mimeType: String = "",
    val expiresAtMillis: Long? = null,
    val isDrmProtected: Boolean = false,
    val isVerified: Boolean = false,
    val errorMessage: String? = null,
    val queueOrder: Int = 0,
    val isKidsEligible: Boolean = false,
    val percentDownloaded: Float = -1f,
    val qualityLabel: String = "",
    val subtitleLocalUri: String = "",
    val drmKeySetId: String = "",
    val drmLicenseUrl: String = "",
) {
    val hasDeterminateProgress: Boolean
        get() = percentDownloaded >= 0f || totalBytes > 0L

    val progressFraction: Float
        get() = when {
            percentDownloaded >= 0f -> (percentDownloaded / 100f).coerceIn(0f, 1f)
            totalBytes > 0L -> (bytesDownloaded.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f)
            else -> 0f
        }

    val progressPercentInt: Int?
        get() = if (hasDeterminateProgress) (progressFraction * 100f).toInt().coerceIn(0, 100) else null

    val isWaitingForWifi: Boolean
        get() = status == DownloadStatus.QUEUED &&
            errorMessage?.contains("Wi-Fi", ignoreCase = true) == true

    val displayBytes: Long
        get() = bytesDownloaded.coerceAtLeast(0L)

    val episodeBadge: String
        get() = buildString {
            if (seasonNumber != null) append("S$seasonNumber")
            if (seasonNumber != null && episodeNumber != null) append(" · ")
            if (episodeNumber != null) append("E$episodeNumber")
        }

    fun isExpired(nowMillis: Long = System.currentTimeMillis()): Boolean =
        DownloadPolicy.isExpired(expiresAtMillis, nowMillis)

    fun isPlayableOffline(nowMillis: Long = System.currentTimeMillis()): Boolean =
        DownloadPolicy.isPlayableOffline(this, nowMillis)
}

@Immutable
data class DeviceStorageSummary(
    val appDownloadsBytes: Long,
    val availableDeviceBytes: Long,
    val totalDeviceBytes: Long,
) {
    val otherUsedBytes: Long
        get() = (totalDeviceBytes - availableDeviceBytes - appDownloadsBytes).coerceAtLeast(0L)

    val appDownloadsFraction: Float
        get() = if (totalDeviceBytes > 0L) {
            (appDownloadsBytes.toFloat() / totalDeviceBytes.toFloat()).coerceIn(0f, 1f)
        } else {
            0f
        }

    val otherUsedFraction: Float
        get() = if (totalDeviceBytes > 0L) {
            (otherUsedBytes.toFloat() / totalDeviceBytes.toFloat()).coerceIn(0f, 1f)
        } else {
            0f
        }
}

@Immutable
data class AuthUserSummary(
    val uid: String,
    val displayName: String,
    val email: String,
    val photoUrl: String,
)

sealed interface BackendState {
    data object Loading : BackendState
    data class LocalPreview(val itemCount: Int, val note: String) : BackendState
    data class NotConfigured(val reason: String) : BackendState
    data class Ready(val itemCount: Int, val databaseId: String, val collectionName: String) : BackendState
    data class Error(val message: String) : BackendState
}

@Immutable
data class AppConfigStatus(
    val hasGoogleServicesApp: Boolean,
    val hasNamedDatabaseId: Boolean,
    val activeCollection: String,
    val hasInternetPermission: Boolean = true,
    val media3Ready: Boolean = true,
    val roomReady: Boolean = true,
    val firestoreSyncEnabled: Boolean = false,
    val storageProvisionedNote: String = "Media, artwork, and streaming playback are planned for external HTTPS/CDN delivery (HLS/DASH/HTTPS URLs). Firebase Storage is not provisioned or required in this build.",
    val existingProjectNote: String = "Provide your existing Firebase Project ID, Firestore Database ID, and collection schema to connect without modifying website data.",
)

object UrlValidator {
    fun isSafeMediaUrl(url: String?): Boolean {
        if (url.isNullOrBlank()) return false
        val trimmed = url.trim()
        if (trimmed.any { it.isWhitespace() || it.isISOControl() }) return false
        if (!trimmed.startsWith("https://", ignoreCase = true)) return false
        val parsed = try {
            java.net.URI(trimmed)
        } catch (_: java.net.URISyntaxException) {
            return false
        }
        val scheme = parsed.scheme?.lowercase() ?: return false
        if (scheme != "https") return false
        val host = parsed.host
        return !host.isNullOrBlank()
    }

    fun isSafeImageUrl(url: String?): Boolean = isSafeMediaUrl(url)
}
