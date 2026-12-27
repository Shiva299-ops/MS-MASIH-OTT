package com.example.domain.model

import androidx.compose.runtime.Immutable

/**
 * The four primary MS MASIH OTT categories backed dynamically by Firestore.
 */
enum class ContentCategory(val id: String, val displayName: String, val shortLabel: String) {
    CHRISTIAN_MOVIES("christian_movies", "Christian Movies", "Movies"),
    AI_BIBLE_SERIES("ai_bible_series", "AI Bible Series", "Bible Series"),
    MASIH_MUSIC("masih_music", "Masih Music", "Music"),
    ANIMATED_STORIES("3d_animated_stories", "3D Animated Stories", "3D Stories");

    companion object {
        fun fromRaw(raw: String?): ContentCategory {
            val normalized = raw?.trim()?.lowercase().orEmpty()
            return when {
                normalized.contains("movie") || normalized.contains("film") -> CHRISTIAN_MOVIES
                normalized.contains("bible") || normalized.contains("series") -> AI_BIBLE_SERIES
                normalized.contains("music") || normalized.contains("song") || normalized.contains("worship") -> MASIH_MUSIC
                normalized.contains("3d") || normalized.contains("animat") || normalized.contains("stor") -> ANIMATED_STORIES
                else -> entries.firstOrNull { it.id == normalized } ?: CHRISTIAN_MOVIES
            }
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
    val isFeatured: Boolean = false,
    val isTrending: Boolean = false,
    val isFamilyFriendly: Boolean = false,
    val publishStatus: String = "published",
    val createdAtMillis: Long = 0L,
    val updatedAtMillis: Long = 0L,
) {
    val primaryImageUrl: String
        get() = posterUrl.ifBlank { thumbnailUrl }

    val wideImageUrl: String
        get() = thumbnailUrl.ifBlank { posterUrl }

    val playableUrl: String
        get() = videoUrl.ifBlank { audioUrl }

    val isAudioOnly: Boolean
        get() = contentType == ContentType.SONG && videoUrl.isBlank() && audioUrl.isNotBlank()

    val hasValidStream: Boolean
        get() = UrlValidator.isSafeMediaUrl(playableUrl)

    val hasValidTrailer: Boolean
        get() = UrlValidator.isSafeMediaUrl(trailerUrl)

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
data class ContinueWatchingEntry(
    val contentId: String,
    val seriesId: String?,
    val title: String,
    val category: ContentCategory,
    val posterUrl: String,
    val thumbnailUrl: String,
    val positionMs: Long,
    val durationMs: Long,
    val lastWatchedAt: Long,
    val completed: Boolean,
) {
    val progressFraction: Float
        get() = if (durationMs > 0L) {
            (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
        } else {
            0f
        }
}

sealed interface BackendState {
    data object Loading : BackendState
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
    val storageProvisionedNote: String = "Manual setup required in Firebase Console if using Storage SDK.",
    val existingProjectNote: String = "Provide your existing Firebase project ID and collection schema to connect without modifying website data.",
)

object UrlValidator {
    fun isSafeMediaUrl(url: String?): Boolean {
        if (url.isNullOrBlank()) return false
        val trimmed = url.trim().lowercase()
        return trimmed.startsWith("https://") || trimmed.startsWith("http://")
    }

    fun isSafeImageUrl(url: String?): Boolean = isSafeMediaUrl(url)
}
