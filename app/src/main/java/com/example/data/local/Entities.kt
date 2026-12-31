package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "user_profiles")
data class UserProfileEntity(
    @PrimaryKey val profileId: String,
    val name: String,
    val avatarUri: String,
    val isKids: Boolean,
    val isActive: Boolean,
    val createdAt: Long,
    val isPrimary: Boolean = false,
    val pinEnabled: Boolean = false,
    val pinHash: String = "",
    val pinSalt: String = "",
    val pinIterations: Int = 0,
    val updatedAt: Long = 0L,
)

@Entity(
    tableName = "my_list",
    primaryKeys = ["profileId", "contentId"],
    indices = [
        androidx.room.Index(value = ["profileId", "syncStatus"]),
    ],
)
data class MyListEntity(
    val profileId: String,
    val contentId: String,
    val title: String,
    val categoryId: String,
    val contentType: String,
    val posterUrl: String,
    val thumbnailUrl: String,
    val artistOrCreator: String,
    val durationSeconds: Long,
    val addedAt: Long,
    val updatedAtMillis: Long = addedAt,
    val syncStatus: String = "local_only",
    val isDeleted: Boolean = false,
    val lastSyncedAtMillis: Long? = null,
)

@Entity(
    tableName = "watch_history",
    primaryKeys = ["profileId", "contentId"],
    indices = [
        androidx.room.Index(value = ["profileId", "syncStatus"]),
    ],
)
data class WatchHistoryEntity(
    val profileId: String,
    val contentId: String,
    val seriesId: String?,
    val title: String,
    val categoryId: String,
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
    val syncStatus: String = "local_only",
    val isDeleted: Boolean = false,
    val lastSyncedAtMillis: Long? = null,
)

@Entity(
    tableName = "downloads",
    primaryKeys = ["profileId", "contentId"],
)
data class DownloadEntity(
    val profileId: String,
    val contentId: String,
    val title: String,
    val categoryId: String,
    val posterUrl: String,
    val streamUrl: String,
    val bytesDownloaded: Long,
    val totalBytes: Long,
    val status: String,
    val isRightsCleared: Boolean,
    val updatedAt: Long,
    val contentType: String = "movie",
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
)

@Entity(tableName = "local_catalog_cache")
data class LocalCatalogEntity(
    @PrimaryKey val contentId: String,
    val title: String,
    val description: String,
    val categoryId: String,
    val contentType: String,
    val language: String,
    val genre: String,
    val ageRating: String,
    val artistOrCreator: String,
    val releaseYear: Int,
    val durationSeconds: Long,
    val seasonNumber: Int?,
    val episodeNumber: Int?,
    val seriesId: String?,
    val collectionTagsCsv: String,
    val isFeatured: Boolean,
    val isTrending: Boolean,
    val isUpcoming: Boolean,
    val isDownloadable: Boolean,
    val isFamilyFriendly: Boolean,
    val localBackdropKey: String,
    val createdAtMillis: Long,
    val introStartMs: Long? = null,
    val introEndMs: Long? = null,
    val recapStartMs: Long? = null,
    val recapEndMs: Long? = null,
    val castCsv: String = "",
    val director: String = "",
    val ratingScore: Double? = null,
    val expectedReleaseDateMillis: Long? = null,
    val trailerUrl: String = "",
    val isKidsEligible: Boolean? = null,
)

@Entity(
    tableName = "recent_searches",
    primaryKeys = ["profileId", "normalizedQuery"],
)
data class RecentSearchEntity(
    val profileId: String,
    val normalizedQuery: String,
    val displayQuery: String,
    val searchedAtMillis: Long,
)

@Entity(
    tableName = "coming_soon_reminders",
    primaryKeys = ["profileId", "contentId"],
)
data class ComingSoonReminderEntity(
    val profileId: String,
    val contentId: String,
    val title: String,
    val expectedReleaseDateMillis: Long? = null,
    val createdAtMillis: Long,
)

@Entity(
    tableName = "notifications",
    indices = [
        androidx.room.Index(value = ["profileId", "dedupeKey"], unique = true),
        androidx.room.Index(value = ["profileId", "createdAtMillis"]),
    ],
)
data class AppNotificationEntity(
    @PrimaryKey val notificationId: String,
    val profileId: String,
    val dedupeKey: String,
    val type: String,
    val title: String,
    val message: String,
    val targetContentId: String? = null,
    val targetSeriesId: String? = null,
    val posterUrl: String = "",
    val isKidsEligible: Boolean = false,
    val isLocalPreview: Boolean = false,
    val isRead: Boolean = false,
    val createdAtMillis: Long,
)

@Entity(tableName = "notification_preferences")
data class NotificationPreferencesEntity(
    @PrimaryKey val profileId: String,
    val masterEnabled: Boolean = true,
    val newMoviesEnabled: Boolean = true,
    val newSeriesEnabled: Boolean = true,
    val newEpisodesEnabled: Boolean = true,
    val comingSoonEnabled: Boolean = true,
    val myListUpdatesEnabled: Boolean = true,
    val continueWatchingEnabled: Boolean = true,
    val announcementsEnabled: Boolean = true,
    val contentUpdatesEnabled: Boolean = true,
    val accountNotificationsEnabled: Boolean = true,
    val updatedAtMillis: Long = 0L,
)

@Entity(tableName = "catalog_seen_state")
data class CatalogSeenStateEntity(
    @PrimaryKey val contentId: String,
    val contentType: String,
    val seriesId: String? = null,
    val isUpcoming: Boolean = false,
    val expectedReleaseDateMillis: Long? = null,
    val lastSeenAtMillis: Long,
)

@Entity(
    tableName = "playback_reports",
    indices = [
        androidx.room.Index(value = ["timestampMillis"]),
        androidx.room.Index(value = ["dedupeKey"]),
    ],
)
data class PlaybackReportEntity(
    @PrimaryKey val reportId: String,
    val dedupeKey: String,
    val playbackSessionId: String,
    val contentId: String,
    val contentTitle: String,
    val categoryId: String,
    val description: String,
    val errorCode: Int?,
    val errorName: String,
    val playerState: String,
    val selectedVideoQuality: String,
    val selectedAudioLanguage: String,
    val selectedSubtitleLanguage: String,
    val appVersion: String,
    val androidOsVersion: String,
    val timestampMillis: Long,
    val statusId: String,
    val sourceId: String,
    val isLocalOnly: Boolean = true,
)

@Entity(
    tableName = "support_messages",
    indices = [
        androidx.room.Index(value = ["timestampMillis"]),
    ],
)
data class SupportMessageEntity(
    @PrimaryKey val messageId: String,
    val subject: String,
    val message: String,
    val timestampMillis: Long,
    val statusId: String,
    val isLocalOnly: Boolean = true,
)

@Entity(
    tableName = "registered_devices",
    indices = [
        androidx.room.Index(value = ["lastActiveEpochMs"]),
    ],
)
data class RegisteredDeviceEntity(
    @PrimaryKey val deviceId: String,
    val deviceName: String,
    val platformId: String,
    val deviceModel: String,
    val osVersion: String,
    val appVersion: String,
    val isCurrentDevice: Boolean,
    val registeredAtEpochMs: Long,
    val lastActiveEpochMs: Long,
    val registrationSourceId: String,
    val isOnlineVerified: Boolean = false,
)
