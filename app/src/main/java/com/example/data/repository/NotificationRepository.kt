package com.example.data.repository

import com.example.data.local.AppNotificationEntity
import com.example.data.local.CatalogSeenStateDao
import com.example.data.local.CatalogSeenStateEntity
import com.example.data.local.ComingSoonReminderDao
import com.example.data.local.MyListDao
import com.example.data.local.NotificationDao
import com.example.data.local.NotificationPreferencesDao
import com.example.data.local.NotificationPreferencesEntity
import com.example.data.local.ProfileDao
import com.example.domain.model.AppNotification
import com.example.domain.model.BackendState
import com.example.domain.model.CatalogItem
import com.example.domain.model.ContentType
import com.example.domain.model.NotificationPolicy
import com.example.domain.model.NotificationType
import com.example.domain.model.ProfileNotificationPreferences
import com.example.domain.model.PushNotificationPayload
import com.example.domain.model.PushRegistrationState
import java.util.UUID
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

/**
 * Clean abstraction for future remote push payloads (e.g., Firebase Cloud Messaging).
 * Not activated until a valid Firebase project and google-services.json are configured.
 */
interface RemotePushHandler {
    val isRemotePushConfigured: Boolean
    suspend fun onRemotePushReceived(
        title: String,
        body: String,
        typeRaw: String,
        targetContentId: String?,
        targetSeriesId: String?,
        posterUrl: String,
        isKidsEligible: Boolean,
        dedupeKey: String?,
    )
}

/**
 * Central repository for profile-scoped notifications, preferences, deduplication,
 * production-only catalog alert evaluation, and reminder coordination.
 */
class NotificationRepository(
    private val notificationDao: NotificationDao,
    private val preferencesDao: NotificationPreferencesDao,
    private val catalogSeenStateDao: CatalogSeenStateDao,
    private val profileDao: ProfileDao,
    private val myListDao: MyListDao,
    private val reminderDao: ComingSoonReminderDao,
    private val onPostSystemNotification: (AppNotification) -> Unit = {},
    private val onScheduleComingSoon: (profileId: String, contentId: String, title: String, isKidsEligible: Boolean, triggerAtMillis: Long) -> Unit = { _, _, _, _, _ -> },
    private val onCancelComingSoon: (profileId: String, contentId: String) -> Unit = { _, _ -> },
    private val onScheduleContinueWatching: (profileId: String, contentId: String, title: String, posterUrl: String, isKidsEligible: Boolean, triggerAtMillis: Long) -> Unit = { _, _, _, _, _, _ -> },
    private val onCancelContinueWatching: (profileId: String, contentId: String) -> Unit = { _, _ -> },
    private val remotePushConfigured: Boolean = false,
    private val clock: () -> Long = { System.currentTimeMillis() },
    private val resolveIsKidsEligible: suspend (contentId: String) -> Boolean = { false },
) : RemotePushHandler {

    override val isRemotePushConfigured: Boolean
        get() = remotePushConfigured

    fun observeNotifications(profileId: String): Flow<List<AppNotification>> =
        notificationDao.observeForProfile(profileId).map { list -> list.map { it.toDomain() } }

    fun observeByReadState(profileId: String, isRead: Boolean): Flow<List<AppNotification>> =
        notificationDao.observeByReadState(profileId, isRead).map { list -> list.map { it.toDomain() } }

    fun observeByCategory(profileId: String, type: NotificationType): Flow<List<AppNotification>> =
        notificationDao.observeByCategory(profileId, type.raw).map { list -> list.map { it.toDomain() } }

    fun observeUnreadCount(profileId: String): Flow<Int> =
        notificationDao.observeUnreadCount(profileId)

    fun observePreferences(profileId: String): Flow<ProfileNotificationPreferences> =
        preferencesDao.observeForProfile(profileId).map { entity ->
            entity?.toDomain() ?: ProfileNotificationPreferences(profileId = profileId)
        }

    suspend fun getPushRegistrationState(profileId: String): PushRegistrationState {
        if (!remotePushConfigured) return PushRegistrationState.NOT_CONFIGURED
        val prefs = getPreferences(profileId)
        return if (prefs.masterEnabled || prefs.accountNotificationsEnabled) {
            PushRegistrationState.READY_FOR_TOKEN_SYNC
        } else {
            PushRegistrationState.DISABLED_BY_USER
        }
    }

    suspend fun getPreferences(profileId: String): ProfileNotificationPreferences =
        preferencesDao.getForProfile(profileId)?.toDomain()
            ?: ProfileNotificationPreferences(profileId = profileId)

    suspend fun updatePreferences(prefs: ProfileNotificationPreferences) {
        val updated = prefs.copy(updatedAtMillis = clock())
        preferencesDao.upsert(updated.toEntity())
        // Cancel scheduled alarms immediately when user disables reminder categories
        if (!updated.masterEnabled || !updated.comingSoonEnabled) {
            val reminders = reminderDao.observeForProfile(updated.profileId).first()
            reminders.forEach { onCancelComingSoon(updated.profileId, it.contentId) }
        } else {
            val now = clock()
            val reminders = reminderDao.observeForProfile(updated.profileId).first()
            reminders.forEach { reminder ->
                val releaseAt = reminder.expectedReleaseDateMillis
                if (releaseAt != null && releaseAt > now) {
                    val isKidsEligible = resolveIsKidsEligible(reminder.contentId)
                    onScheduleComingSoon(updated.profileId, reminder.contentId, reminder.title, isKidsEligible, releaseAt)
                }
            }
        }
    }

    suspend fun markAsRead(notificationId: String) {
        notificationDao.markAsRead(notificationId)
    }

    suspend fun markAsUnread(notificationId: String) {
        notificationDao.markAsUnread(notificationId)
    }

    suspend fun markAllRead(profileId: String) {
        notificationDao.markAllReadForProfile(profileId)
    }

    suspend fun deleteNotification(notificationId: String) {
        notificationDao.deleteById(notificationId)
    }

    suspend fun clearAll(profileId: String) {
        notificationDao.clearAllForProfile(profileId)
    }

    suspend fun getNotificationById(notificationId: String): AppNotification? =
        notificationDao.getById(notificationId)?.toDomain()

    suspend fun clearProfileNotifications(profileId: String) {
        notificationDao.clearAllForProfile(profileId)
        preferencesDao.deleteForProfile(profileId)
    }

    /**
     * Inserts a notification if (profileId, dedupeKey) has not already been recorded
     * and the target profile has the corresponding preference enabled.
     * Returns the stored AppNotification if newly created, or null if skipped/duplicate.
     */
    suspend fun recordNotification(
        profileId: String,
        dedupeKey: String,
        type: NotificationType,
        title: String,
        message: String,
        targetContentId: String? = null,
        targetSeriesId: String? = null,
        posterUrl: String = "",
        isKidsEligible: Boolean = false,
        isLocalPreview: Boolean = false,
        postSystemAlert: Boolean = true,
    ): AppNotification? {
        val prefs = getPreferences(profileId)
        if (!prefs.isTypeEnabled(type)) return null

        if (notificationDao.existsByDedupeKey(profileId, dedupeKey)) return null

        val entity = AppNotificationEntity(
            notificationId = UUID.randomUUID().toString(),
            profileId = profileId,
            dedupeKey = dedupeKey,
            type = type.raw,
            title = title,
            message = message,
            targetContentId = targetContentId,
            targetSeriesId = targetSeriesId,
            posterUrl = posterUrl,
            isKidsEligible = isKidsEligible,
            isLocalPreview = isLocalPreview,
            isRead = false,
            createdAtMillis = clock(),
        )
        val rowId = notificationDao.insertIgnore(entity)
        if (rowId == -1L) return null
        val domain = entity.toDomain()
        if (postSystemAlert) {
            onPostSystemNotification(domain)
        }
        return domain
    }

    /**
     * Evaluates newly published LIVE production catalog entries strictly when backendState is Ready
     * and items are NOT LOCAL PREVIEW. Never generates fake release notifications from seed content.
     * On first baseline scan, records current IDs silently so existing catalogs never flood users.
     */
    suspend fun evaluateProductionCatalogUpdate(
        backendState: BackendState,
        catalog: List<CatalogItem>,
    ) {
        if (backendState !is BackendState.Ready) return
        val productionItems = catalog.filter { !it.isLocalPreview }
        if (productionItems.isEmpty()) return

        val now = clock()
        val previousStates = catalogSeenStateDao.getAll().associateBy { it.contentId }
        val isInitialBaseline = previousStates.isEmpty()

        val targetProfileId = UserDataRepository.DEFAULT_PROFILE_ID
        val savedIds = myListDao.observeMyListIds(targetProfileId).first().toSet()
        if (!isInitialBaseline) {
            val newItems = productionItems.filter { it.contentId !in previousStates }
            for (item in newItems) {
                val isKidsSafe = isFamilySafeMetadata(item)
                when {
                    item.isUpcoming -> {
                        // Saved reminder or watchlist update for upcoming release date
                        if (savedIds.contains(item.contentId)) {
                            recordNotification(
                                profileId = targetProfileId,
                                    dedupeKey = NotificationPolicy.watchlistUpdateDedupeKey(item.contentId, "upcoming"),
                                    type = NotificationType.WATCHLIST_UPDATE,
                                    title = item.title,
                                    message = "Now listed as Coming Soon on MS Masih Play.",
                                    targetContentId = item.contentId,
                                    targetSeriesId = item.seriesId,
                                    posterUrl = item.posterUrl.ifBlank { item.thumbnailUrl },
                                    isKidsEligible = isKidsSafe,
                                    isLocalPreview = false,
                                )
                            }
                        }

                    item.contentType == ContentType.EPISODE -> {
                        val seriesId = item.seriesId
                        val followsSeries = !seriesId.isNullOrBlank() && savedIds.contains(seriesId)
                        if (followsSeries) {
                            val epLabel = listOfNotNull(
                                item.seasonNumber?.let { "S$it" },
                                item.episodeNumber?.let { "E$it" },
                            ).joinToString(" ").ifBlank { "New Episode" }
                            recordNotification(
                                profileId = targetProfileId,
                                dedupeKey = NotificationPolicy.newReleaseDedupeKey(NotificationType.NEW_EPISODE, item.contentId),
                                type = NotificationType.NEW_EPISODE,
                                title = "New Episode · ${item.title}",
                                message = "$epLabel is now streaming for your followed series.",
                                targetContentId = item.contentId,
                                targetSeriesId = seriesId,
                                posterUrl = item.posterUrl.ifBlank { item.thumbnailUrl },
                                isKidsEligible = isKidsSafe,
                                isLocalPreview = false,
                            )
                        }
                    }

                    item.contentType == ContentType.SERIES -> {
                        recordNotification(
                            profileId = targetProfileId,
                            dedupeKey = NotificationPolicy.newReleaseDedupeKey(NotificationType.NEW_SERIES, item.contentId),
                            type = NotificationType.NEW_SERIES,
                            title = "New Series: ${item.title}",
                            message = item.description.ifBlank { "Now streaming on MS Masih Play." }.take(110),
                            targetContentId = item.contentId,
                            targetSeriesId = item.contentId,
                            posterUrl = item.posterUrl.ifBlank { item.thumbnailUrl },
                            isKidsEligible = isKidsSafe,
                            isLocalPreview = false,
                        )
                    }

                    item.contentType == ContentType.MOVIE -> {
                        recordNotification(
                            profileId = targetProfileId,
                            dedupeKey = NotificationPolicy.newReleaseDedupeKey(NotificationType.NEW_MOVIE, item.contentId),
                            type = NotificationType.NEW_MOVIE,
                            title = "New Movie: ${item.title}",
                            message = item.description.ifBlank { "Now streaming on MS Masih Play." }.take(110),
                            targetContentId = item.contentId,
                            posterUrl = item.posterUrl.ifBlank { item.thumbnailUrl },
                            isKidsEligible = isKidsSafe,
                            isLocalPreview = false,
                        )
                    }
                }
            }

            // Detect genuine Upcoming -> Released transitions and release-date changes
            for (item in productionItems) {
                val prev = previousStates[item.contentId] ?: continue
                val isKidsSafe = isFamilySafeMetadata(item)

                if (prev.isUpcoming && !item.isUpcoming) {
                    val hasReminder = reminderDao.isSet(targetProfileId, item.contentId)
                    if (savedIds.contains(item.contentId) || hasReminder) {
                        recordNotification(
                            profileId = targetProfileId,
                            dedupeKey = NotificationPolicy.watchlistUpdateDedupeKey(item.contentId, "now_available"),
                            type = if (hasReminder) NotificationType.COMING_SOON else NotificationType.WATCHLIST_UPDATE,
                            title = "${item.title} Is Now Available",
                            message = "The title you saved is ready to watch on MS Masih Play.",
                            targetContentId = item.contentId,
                            targetSeriesId = item.seriesId,
                            posterUrl = item.posterUrl.ifBlank { item.thumbnailUrl },
                            isKidsEligible = isKidsSafe,
                            isLocalPreview = false,
                        )
                    }
                    if (hasReminder) {
                        onCancelComingSoon(targetProfileId, item.contentId)
                    }
                } else if (prev.expectedReleaseDateMillis != item.expectedReleaseDateMillis) {
                    // Reschedule or cancel Coming Soon reminders when verified release date changes
                    val hasReminder = reminderDao.isSet(targetProfileId, item.contentId)
                    if (hasReminder) {
                        val prefs = getPreferences(targetProfileId)
                        val newDate = item.expectedReleaseDateMillis
                        if (newDate != null && newDate > now && prefs.isTypeEnabled(NotificationType.COMING_SOON)) {
                            onScheduleComingSoon(targetProfileId, item.contentId, item.title, isKidsSafe, newDate)
                        } else {
                            onCancelComingSoon(targetProfileId, item.contentId)
                        }
                    }
                }
            }
        }

        catalogSeenStateDao.upsertAll(
            productionItems.map { item ->
                CatalogSeenStateEntity(
                    contentId = item.contentId,
                    contentType = item.contentType.raw,
                    seriesId = item.seriesId,
                    isUpcoming = item.isUpcoming,
                    expectedReleaseDateMillis = item.expectedReleaseDateMillis,
                    lastSeenAtMillis = now,
                )
            },
        )
    }

    /**
     * Schedules or cancels the single 24-hour Continue Watching reminder for unfinished content.
     */
    suspend fun handlePlaybackProgressSaved(
        profileId: String,
        item: CatalogItem,
        positionMs: Long,
        durationMs: Long,
        completed: Boolean,
    ) {
        val prefs = getPreferences(profileId)
        val isKidsSafe = isFamilySafeMetadata(item)
        if (NotificationPolicy.shouldScheduleContinueWatching(positionMs, durationMs, completed, prefs)) {
            val triggerAt = clock() + NotificationPolicy.CONTINUE_WATCHING_DELAY_MS
            onScheduleContinueWatching(
                profileId,
                item.contentId,
                item.title,
                item.posterUrl.ifBlank { item.thumbnailUrl },
                isKidsSafe,
                triggerAt,
            )
        } else {
            onCancelContinueWatching(profileId, item.contentId)
        }
    }

    suspend fun onRemotePushPayloadReceived(payload: PushNotificationPayload) {
        onRemotePushReceived(
            title = payload.title,
            body = payload.body,
            typeRaw = payload.typeRaw,
            targetContentId = payload.targetContentId,
            targetSeriesId = payload.targetSeriesId,
            posterUrl = payload.posterUrl,
            isKidsEligible = payload.isKidsEligible,
            dedupeKey = payload.dedupeKey,
        )
    }

    override suspend fun onRemotePushReceived(
        title: String,
        body: String,
        typeRaw: String,
        targetContentId: String?,
        targetSeriesId: String?,
        posterUrl: String,
        isKidsEligible: Boolean,
        dedupeKey: String?,
    ) {
        val type = NotificationType.fromRaw(typeRaw)
        val key = dedupeKey?.takeIf { it.isNotBlank() } ?: "fcm:${type.raw}:${targetContentId ?: title.hashCode()}"
        recordNotification(
            profileId = UserDataRepository.DEFAULT_PROFILE_ID,
            dedupeKey = key,
            type = type,
            title = title,
            message = body,
            targetContentId = targetContentId,
            targetSeriesId = targetSeriesId,
            posterUrl = posterUrl,
            isKidsEligible = isKidsEligible,
            isLocalPreview = false,
        )
    }

    private fun AppNotificationEntity.toDomain(): AppNotification = AppNotification(
        notificationId = notificationId,
        profileId = profileId,
        dedupeKey = dedupeKey,
        type = NotificationType.fromRaw(type),
        title = title,
        message = message,
        targetContentId = targetContentId,
        targetSeriesId = targetSeriesId,
        posterUrl = posterUrl,
        isKidsEligible = isKidsEligible,
        isLocalPreview = isLocalPreview,
        isRead = isRead,
        createdAtMillis = createdAtMillis,
    )

    private fun NotificationPreferencesEntity.toDomain(): ProfileNotificationPreferences = ProfileNotificationPreferences(
        profileId = profileId,
        masterEnabled = masterEnabled,
        newMoviesEnabled = newMoviesEnabled,
        newSeriesEnabled = newSeriesEnabled,
        newEpisodesEnabled = newEpisodesEnabled,
        comingSoonEnabled = comingSoonEnabled,
        myListUpdatesEnabled = myListUpdatesEnabled,
        continueWatchingEnabled = continueWatchingEnabled,
        announcementsEnabled = announcementsEnabled,
        contentUpdatesEnabled = contentUpdatesEnabled,
        accountNotificationsEnabled = accountNotificationsEnabled,
        updatedAtMillis = updatedAtMillis,
    )

    private fun ProfileNotificationPreferences.toEntity(): NotificationPreferencesEntity = NotificationPreferencesEntity(
        profileId = profileId,
        masterEnabled = masterEnabled,
        newMoviesEnabled = newMoviesEnabled,
        newSeriesEnabled = newSeriesEnabled,
        newEpisodesEnabled = newEpisodesEnabled,
        comingSoonEnabled = comingSoonEnabled,
        myListUpdatesEnabled = myListUpdatesEnabled,
        continueWatchingEnabled = continueWatchingEnabled,
        announcementsEnabled = announcementsEnabled,
        contentUpdatesEnabled = contentUpdatesEnabled,
        accountNotificationsEnabled = accountNotificationsEnabled,
        updatedAtMillis = updatedAtMillis,
    )

    private fun isFamilySafeMetadata(item: CatalogItem): Boolean {
        val rating = item.ageRating.trim().uppercase()
        val matureRating = rating.contains("13+") || rating.contains("16+") ||
            rating.contains("18+") || rating == "A" || rating == "R" ||
            rating.contains("TV-MA") || rating.contains("TV-14") || rating.contains("PG-13")
        if (matureRating) return false
        return item.isKidsEligible ?: item.isFamilyFriendly
    }
}

