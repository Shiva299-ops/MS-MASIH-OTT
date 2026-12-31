package com.example.domain.model

import androidx.compose.runtime.Immutable

/**
 * Notification categories supported by the MS Masih Play Notification Center.
 */
enum class NotificationType(
    val raw: String,
    val label: String,
    val description: String,
) {
    NEW_MOVIE("NEW_MOVIE", "New Movie", "New movie releases available to stream"),
    NEW_SERIES("NEW_SERIES", "New Series", "New series premieres in the catalog"),
    NEW_EPISODE("NEW_EPISODE", "New Episode", "New episodes for your followed series"),
    CONTINUE_WATCHING("CONTINUE_WATCHING", "Continue Watching", "Reminders to finish paused titles"),
    ANNOUNCEMENT("ANNOUNCEMENT", "Announcement", "Official platform announcements"),
    CONTENT_UPDATE("CONTENT_UPDATE", "Content Update", "Updates to titles, audio, subtitles, or quality"),
    ACCOUNT_IMPORTANT("ACCOUNT_IMPORTANT", "Account Alert", "Important account and security notices"),
    COMING_SOON("COMING_SOON", "Coming Soon", "Reminders for upcoming releases"),
    WATCHLIST_UPDATE("WATCHLIST_UPDATE", "My List", "Availability updates for saved watchlist items");

    companion object {
        fun fromRaw(raw: String): NotificationType =
            entries.firstOrNull { it.raw.equals(raw.trim(), ignoreCase = true) } ?: ANNOUNCEMENT
    }
}

enum class NotificationReadFilter(val label: String) {
    ALL("All"),
    UNREAD("Unread"),
    READ("Read"),
}

sealed interface NotificationNavigationTarget {
    data class ResumePlayback(val contentId: String) : NotificationNavigationTarget
    data class OpenContentDetail(val contentId: String) : NotificationNavigationTarget
    data class UnavailableContent(val message: String) : NotificationNavigationTarget
    data object StayInInbox : NotificationNavigationTarget
}

enum class PushRegistrationState {
    NOT_CONFIGURED,
    DISABLED_BY_USER,
    READY_FOR_TOKEN_SYNC,
}

@Immutable
data class PushNotificationPayload(
    val title: String,
    val body: String,
    val typeRaw: String,
    val targetContentId: String? = null,
    val targetSeriesId: String? = null,
    val posterUrl: String = "",
    val isKidsEligible: Boolean = false,
    val dedupeKey: String? = null,
)

@Immutable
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

@Immutable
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
    val contentUpdatesEnabled: Boolean = true,
    val accountNotificationsEnabled: Boolean = true,
    val updatedAtMillis: Long = 0L,
) {
    fun isTypeEnabled(type: NotificationType): Boolean {
        if (!masterEnabled) {
            // Important account alerts bypass master toggle only if explicitly kept enabled
            return type == NotificationType.ACCOUNT_IMPORTANT && accountNotificationsEnabled
        }
        return when (type) {
            NotificationType.NEW_MOVIE -> newMoviesEnabled
            NotificationType.NEW_SERIES -> newSeriesEnabled
            NotificationType.NEW_EPISODE -> newEpisodesEnabled
            NotificationType.COMING_SOON -> comingSoonEnabled
            NotificationType.WATCHLIST_UPDATE -> myListUpdatesEnabled
            NotificationType.CONTINUE_WATCHING -> continueWatchingEnabled
            NotificationType.ANNOUNCEMENT -> announcementsEnabled
            NotificationType.CONTENT_UPDATE -> contentUpdatesEnabled
            NotificationType.ACCOUNT_IMPORTANT -> accountNotificationsEnabled
        }
    }
}

/**
 * Pure policy for notification filtering, deduplication, badge formatting,
 * Continue Watching eligibility, and safe tap-target navigation.
 */
object NotificationPolicy {
    const val CONTINUE_WATCHING_DELAY_MS: Long = 24L * 60L * 60L * 1000L // 24 hours
    const val MIN_MEANINGFUL_PROGRESS_MS: Long = 15_000L // 15 seconds

    fun unreadCount(notifications: List<AppNotification>): Int =
        notifications.count { !it.isRead }

    fun formatBadgeCount(unreadCount: Int): String = when {
        unreadCount <= 0 -> ""
        unreadCount > 99 -> "99+"
        else -> unreadCount.toString()
    }

    fun filterNotifications(
        notifications: List<AppNotification>,
        readFilter: NotificationReadFilter,
        categoryFilter: NotificationType? = null,
    ): List<AppNotification> = notifications.filter { item ->
        val matchesRead = when (readFilter) {
            NotificationReadFilter.ALL -> true
            NotificationReadFilter.UNREAD -> !item.isRead
            NotificationReadFilter.READ -> item.isRead
        }
        val matchesCategory = categoryFilter == null || item.type == categoryFilter
        matchesRead && matchesCategory
    }

    /**
     * Resolves a safe navigation action for a tapped notification so missing or removed
     * titles never lead to broken detail/player screens.
     */
    fun resolveNavigationTarget(
        notification: AppNotification,
        availableContentIds: Set<String>,
        resumableContentIds: Set<String> = emptySet(),
    ): NotificationNavigationTarget {
        val primaryId = notification.targetContentId?.takeIf { it.isNotBlank() }
        val seriesId = notification.targetSeriesId?.takeIf { it.isNotBlank() }

        if (primaryId == null && seriesId == null) {
            return NotificationNavigationTarget.StayInInbox
        }

        if (notification.type == NotificationType.CONTINUE_WATCHING && primaryId != null) {
            return when {
                primaryId in availableContentIds && primaryId in resumableContentIds ->
                    NotificationNavigationTarget.ResumePlayback(primaryId)
                primaryId in availableContentIds ->
                    NotificationNavigationTarget.OpenContentDetail(primaryId)
                seriesId != null && seriesId in availableContentIds ->
                    NotificationNavigationTarget.OpenContentDetail(seriesId)
                else ->
                    NotificationNavigationTarget.UnavailableContent(
                        "This title is currently unavailable in your catalog.",
                    )
            }
        }

        if (primaryId != null && primaryId in availableContentIds) {
            return NotificationNavigationTarget.OpenContentDetail(primaryId)
        }
        if (seriesId != null && seriesId in availableContentIds) {
            return NotificationNavigationTarget.OpenContentDetail(seriesId)
        }

        return NotificationNavigationTarget.UnavailableContent(
            "This title is currently unavailable in your catalog.",
        )
    }

    /**
     * Resolves a system notification tap consistently across Mobile and Android TV.
     * Supports CONTINUE_WATCHING resume playback when resumable progress exists,
     * guards against removed/unavailable titles, and falls back to the inbox otherwise.
     */
    fun resolvePendingTap(
        contentId: String?,
        notificationType: NotificationType?,
        resumePlayback: Boolean,
        availableContentIds: Set<String>,
        resumableContentIds: Set<String> = emptySet(),
    ): NotificationNavigationTarget {
        val targetId = contentId?.takeIf { it.isNotBlank() } ?: return NotificationNavigationTarget.StayInInbox
        val shouldAttemptResume = resumePlayback || notificationType == NotificationType.CONTINUE_WATCHING

        // If catalog hasn't finished loading yet, still honour direct intent safely
        if (availableContentIds.isEmpty()) {
            return if (shouldAttemptResume && targetId in resumableContentIds) {
                NotificationNavigationTarget.ResumePlayback(targetId)
            } else {
                NotificationNavigationTarget.OpenContentDetail(targetId)
            }
        }

        if (targetId !in availableContentIds) {
            return NotificationNavigationTarget.UnavailableContent(
                "This title is currently unavailable in your catalog.",
            )
        }

        return if (shouldAttemptResume && targetId in resumableContentIds) {
            NotificationNavigationTarget.ResumePlayback(targetId)
        } else {
            NotificationNavigationTarget.OpenContentDetail(targetId)
        }
    }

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

    fun contentUpdateDedupeKey(contentId: String, updateTag: String): String =
        "content_update:$contentId:$updateTag"

    fun announcementDedupeKey(announcementId: String): String =
        "announcement:$announcementId"

    fun accountAlertDedupeKey(alertId: String): String =
        "account:$alertId"
}
