package com.example.domain.model

/**
 * Notification categories supported by the Smart Notifications & Alert System.
 */
enum class NotificationType(
    val raw: String,
    val label: String,
) {
    NEW_MOVIE("NEW_MOVIE", "New Movie"),
    NEW_SERIES("NEW_SERIES", "New Series"),
    NEW_EPISODE("NEW_EPISODE", "New Episode"),
    COMING_SOON("COMING_SOON", "Coming Soon"),
    WATCHLIST_UPDATE("WATCHLIST_UPDATE", "My List"),
    CONTINUE_WATCHING("CONTINUE_WATCHING", "Continue Watching"),
    ANNOUNCEMENT("ANNOUNCEMENT", "Announcement");

    companion object {
        fun fromRaw(raw: String): NotificationType =
            entries.firstOrNull { it.raw.equals(raw.trim(), ignoreCase = true) } ?: ANNOUNCEMENT
    }
}

data class AppNotification(
    val notificationId: String,
    val profileId: String,
    val dedupeKey: String,
    val type: NotificationType,
    val title: String,
    val message: String,
    val targetContentId: String? = null,
    val targetSeriesId: String? = null,
    val posterUrl: String = "",
    val isKidsEligible: Boolean = false,
    val isLocalPreview: Boolean = false,
    val isRead: Boolean = false,
    val createdAtMillis: Long = System.currentTimeMillis(),
)

data class ProfileNotificationPreferences(
    val profileId: String,
    val masterEnabled: Boolean = true,
    val newMoviesEnabled: Boolean = true,
    val newSeriesEnabled: Boolean = true,
    val newEpisodesEnabled: Boolean = true,
    val comingSoonEnabled: Boolean = true,
    val myListUpdatesEnabled: Boolean = true,
    val continueWatchingEnabled: Boolean = true,
    val announcementsEnabled: Boolean = true,
    val updatedAtMillis: Long = 0L,
) {
    fun isTypeEnabled(type: NotificationType): Boolean {
        if (!masterEnabled) return false
        return when (type) {
            NotificationType.NEW_MOVIE -> newMoviesEnabled
            NotificationType.NEW_SERIES -> newSeriesEnabled
            NotificationType.NEW_EPISODE -> newEpisodesEnabled
            NotificationType.COMING_SOON -> comingSoonEnabled
            NotificationType.WATCHLIST_UPDATE -> myListUpdatesEnabled
            NotificationType.CONTINUE_WATCHING -> continueWatchingEnabled
            NotificationType.ANNOUNCEMENT -> announcementsEnabled
        }
    }
}

/**
 * Pure policy for notification scheduling, deduplication, and Continue Watching eligibility.
 */
object NotificationPolicy {
    const val CONTINUE_WATCHING_DELAY_MS: Long = 24L * 60L * 60L * 1000L // 24 hours
    const val MIN_MEANINGFUL_PROGRESS_MS: Long = 15_000L // 15 seconds

    fun unreadCount(notifications: List<AppNotification>): Int =
        notifications.count { !it.isRead }

    fun shouldScheduleContinueWatching(
        positionMs: Long,
        durationMs: Long,
        completed: Boolean,
        prefs: ProfileNotificationPreferences,
    ): Boolean {
        if (!prefs.masterEnabled || !prefs.continueWatchingEnabled) return false
        if (completed) return false
        if (positionMs < MIN_MEANINGFUL_PROGRESS_MS) return false
        if (durationMs > 0L && positionMs.toFloat() / durationMs.toFloat() >= 0.92f) return false
        return true
    }

    fun comingSoonDedupeKey(contentId: String, releaseDateMillis: Long?): String =
        "coming_soon:$contentId:${releaseDateMillis ?: "tba"}"

    fun continueWatchingDedupeKey(contentId: String): String =
        "continue_watching:$contentId"

    fun newReleaseDedupeKey(type: NotificationType, contentId: String): String =
        "release:${type.raw}:$contentId"

    fun watchlistUpdateDedupeKey(contentId: String, updateTag: String): String =
        "watchlist:$contentId:$updateTag"
}
