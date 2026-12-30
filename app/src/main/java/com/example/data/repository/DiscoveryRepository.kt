package com.example.data.repository

import com.example.data.local.ComingSoonReminderDao
import com.example.data.local.ComingSoonReminderEntity
import com.example.data.local.RecentSearchDao
import com.example.data.local.RecentSearchEntity
import com.example.domain.model.CatalogItem
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/**
 * Manages strictly profile-scoped Recent Searches and Coming Soon reminders in Room.
 */
class DiscoveryRepository(
    private val recentSearchDao: RecentSearchDao,
    private val reminderDao: ComingSoonReminderDao,
    private val onScheduleReminder: (contentId: String, title: String, triggerAtMillis: Long) -> Unit = { _, _, _ -> },
    private val onCancelReminder: (contentId: String) -> Unit = {},
    private val onScheduleProfileReminder: ((profileId: String, item: CatalogItem, triggerAtMillis: Long) -> Unit)? = null,
    private val onCancelProfileReminder: ((profileId: String, contentId: String) -> Unit)? = null,
    private val clock: () -> Long = { System.currentTimeMillis() },
) {
    fun observeRecentSearches(profileId: String): Flow<List<String>> =
        recentSearchDao.observeForProfile(profileId).map { list -> list.map { it.displayQuery } }

    fun observeReminderIds(profileId: String): Flow<Set<String>> =
        reminderDao.observeIdsForProfile(profileId).map { it.toSet() }

    fun observeReminders(profileId: String): Flow<List<ComingSoonReminderEntity>> =
        reminderDao.observeForProfile(profileId)

    suspend fun recordSearch(profileId: String, rawQuery: String) {
        val display = rawQuery.trim()
        if (display.length < 2) return
        val normalized = display.lowercase()
        recentSearchDao.upsert(
            RecentSearchEntity(
                profileId = profileId,
                normalizedQuery = normalized,
                displayQuery = display,
                searchedAtMillis = clock(),
            ),
        )
        recentSearchDao.trimForProfile(profileId, MAX_RECENT_SEARCHES)
    }

    suspend fun removeRecentSearch(profileId: String, rawQuery: String) {
        val normalized = rawQuery.trim().lowercase()
        if (normalized.isEmpty()) return
        recentSearchDao.deleteOne(profileId, normalized)
    }

    suspend fun clearRecentSearches(profileId: String) {
        recentSearchDao.clearForProfile(profileId)
    }

    /**
     * Toggles a Coming Soon reminder for the active profile.
     * Schedules a local notification ONLY when a real future expectedReleaseDateMillis exists.
     * Returns pair(isNowSaved, hasScheduledNotification).
     */
    suspend fun toggleComingSoonReminder(
        profileId: String,
        item: CatalogItem,
    ): Pair<Boolean, Boolean> {
        val currentlySaved = reminderDao.isSet(profileId, item.contentId)
        return if (currentlySaved) {
            reminderDao.deleteOne(profileId, item.contentId)
            onCancelProfileReminder?.invoke(profileId, item.contentId) ?: onCancelReminder(item.contentId)
            false to false
        } else {
            val releaseAt = item.expectedReleaseDateMillis?.takeIf { it > clock() }
            reminderDao.upsert(
                ComingSoonReminderEntity(
                    profileId = profileId,
                    contentId = item.contentId,
                    title = item.title,
                    expectedReleaseDateMillis = item.expectedReleaseDateMillis,
                    createdAtMillis = clock(),
                ),
            )
            if (releaseAt != null) {
                onScheduleProfileReminder?.invoke(profileId, item, releaseAt)
                    ?: onScheduleReminder(item.contentId, item.title, releaseAt)
                true to true
            } else {
                true to false
            }
        }
    }

    suspend fun clearProfileDiscoveryData(profileId: String) {
        recentSearchDao.clearForProfile(profileId)
        reminderDao.clearForProfile(profileId)
    }

    companion object {
        const val MAX_RECENT_SEARCHES = 12
    }
}
