package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface ProfileDao {
    @Query("SELECT * FROM user_profiles ORDER BY createdAt ASC")
    fun observeProfiles(): Flow<List<UserProfileEntity>>

    @Query("SELECT * FROM user_profiles WHERE isActive = 1 LIMIT 1")
    fun observeActiveProfile(): Flow<UserProfileEntity?>

    @Query("SELECT * FROM user_profiles WHERE profileId = :profileId LIMIT 1")
    suspend fun getById(profileId: String): UserProfileEntity?

    @Query("SELECT * FROM user_profiles ORDER BY isPrimary DESC, createdAt ASC")
    suspend fun getAll(): List<UserProfileEntity>

    @Query("SELECT COUNT(*) FROM user_profiles")
    suspend fun count(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(profile: UserProfileEntity)

    @Query("UPDATE user_profiles SET isActive = CASE WHEN profileId = :profileId THEN 1 ELSE 0 END")
    suspend fun setActive(profileId: String)

    @Query("DELETE FROM user_profiles WHERE profileId = :profileId")
    suspend fun deleteById(profileId: String)
}

@Dao
interface MyListDao {
    @Query("SELECT * FROM my_list WHERE profileId = :profileId AND isDeleted = 0 ORDER BY addedAt DESC")
    fun observeMyList(profileId: String): Flow<List<MyListEntity>>

    @Query("SELECT contentId FROM my_list WHERE profileId = :profileId AND isDeleted = 0")
    fun observeMyListIds(profileId: String): Flow<List<String>>

    @Query("SELECT EXISTS(SELECT 1 FROM my_list WHERE profileId = :profileId AND contentId = :contentId AND isDeleted = 0)")
    suspend fun isSaved(profileId: String, contentId: String): Boolean

    @Query("SELECT * FROM my_list WHERE profileId = :profileId AND contentId = :contentId LIMIT 1")
    suspend fun getById(profileId: String, contentId: String): MyListEntity?

    @Query("SELECT * FROM my_list WHERE profileId = :profileId AND syncStatus IN ('pending_upload', 'pending_delete', 'conflict')")
    suspend fun getPendingSync(profileId: String): List<MyListEntity>

    @Query("SELECT COUNT(*) FROM my_list WHERE profileId = :profileId AND syncStatus IN ('pending_upload', 'pending_delete', 'conflict')")
    fun observePendingSyncCount(profileId: String): Flow<Int>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(item: MyListEntity)

    @Query("UPDATE my_list SET isDeleted = 1, syncStatus = :syncStatus, updatedAtMillis = :updatedAtMillis WHERE profileId = :profileId AND contentId = :contentId")
    suspend fun markDeleted(profileId: String, contentId: String, syncStatus: String, updatedAtMillis: Long)

    @Query("UPDATE my_list SET isDeleted = 1, syncStatus = :syncStatus, updatedAtMillis = :updatedAtMillis WHERE profileId = :profileId AND isDeleted = 0")
    suspend fun markAllDeleted(profileId: String, syncStatus: String, updatedAtMillis: Long)

    @Query("UPDATE my_list SET syncStatus = :syncStatus, lastSyncedAtMillis = :syncedAtMillis WHERE profileId = :profileId AND contentId IN (:contentIds)")
    suspend fun markSynced(profileId: String, contentIds: List<String>, syncStatus: String, syncedAtMillis: Long)

    @Query("DELETE FROM my_list WHERE profileId = :profileId AND isDeleted = 1 AND syncStatus = :syncedStatus")
    suspend fun purgeSyncedDeletes(profileId: String, syncedStatus: String)

    @Query("DELETE FROM my_list WHERE profileId = :profileId AND contentId = :contentId")
    suspend fun deleteById(profileId: String, contentId: String)

    @Query("DELETE FROM my_list WHERE profileId = :profileId")
    suspend fun clearForProfile(profileId: String)
}

@Dao
interface WatchHistoryDao {
    @Query("SELECT * FROM watch_history WHERE profileId = :profileId AND isDeleted = 0 ORDER BY lastWatchedAt DESC")
    fun observeHistory(profileId: String): Flow<List<WatchHistoryEntity>>

    @Query("SELECT * FROM watch_history WHERE profileId = :profileId AND isDeleted = 0 ORDER BY lastWatchedAt DESC LIMIT :limit")
    fun observeRecentlyWatched(profileId: String, limit: Int): Flow<List<WatchHistoryEntity>>

    @Query("SELECT * FROM watch_history WHERE profileId = :profileId AND isDeleted = 0 AND completed = 0 AND positionMs > 1000 ORDER BY lastWatchedAt DESC LIMIT 40")
    fun observeContinueWatching(profileId: String): Flow<List<WatchHistoryEntity>>

    @Query("SELECT * FROM watch_history WHERE profileId = :profileId AND contentId = :contentId AND isDeleted = 0 LIMIT 1")
    suspend fun getById(profileId: String, contentId: String): WatchHistoryEntity?

    @Query("SELECT * FROM watch_history WHERE profileId = :profileId AND contentId = :contentId LIMIT 1")
    suspend fun getRawById(profileId: String, contentId: String): WatchHistoryEntity?

    @Query("SELECT * FROM watch_history WHERE profileId = :profileId AND syncStatus IN ('pending_upload', 'pending_delete', 'conflict')")
    suspend fun getPendingSync(profileId: String): List<WatchHistoryEntity>

    @Query("SELECT COUNT(*) FROM watch_history WHERE profileId = :profileId AND syncStatus IN ('pending_upload', 'pending_delete', 'conflict')")
    fun observePendingSyncCount(profileId: String): Flow<Int>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entry: WatchHistoryEntity)

    @Query("UPDATE watch_history SET isDeleted = 1, syncStatus = :syncStatus, updatedAtMillis = :updatedAtMillis WHERE profileId = :profileId AND contentId = :contentId")
    suspend fun markDeleted(profileId: String, contentId: String, syncStatus: String, updatedAtMillis: Long)

    @Query("UPDATE watch_history SET isDeleted = 1, syncStatus = :syncStatus, updatedAtMillis = :updatedAtMillis WHERE profileId = :profileId AND isDeleted = 0")
    suspend fun markAllDeleted(profileId: String, syncStatus: String, updatedAtMillis: Long)

    @Query("UPDATE watch_history SET syncStatus = :syncStatus, lastSyncedAtMillis = :syncedAtMillis WHERE profileId = :profileId AND contentId IN (:contentIds)")
    suspend fun markSynced(profileId: String, contentIds: List<String>, syncStatus: String, syncedAtMillis: Long)

    @Query("DELETE FROM watch_history WHERE profileId = :profileId AND isDeleted = 1 AND syncStatus = :syncedStatus")
    suspend fun purgeSyncedDeletes(profileId: String, syncedStatus: String)

    @Query("DELETE FROM watch_history WHERE profileId = :profileId AND contentId = :contentId")
    suspend fun deleteById(profileId: String, contentId: String)

    @Query("DELETE FROM watch_history WHERE profileId = :profileId")
    suspend fun clearForProfile(profileId: String)
}

@Dao
interface DownloadDao {
    @Query("SELECT * FROM downloads WHERE profileId = :profileId ORDER BY updatedAt DESC")
    fun observeDownloadsForProfile(profileId: String): Flow<List<DownloadEntity>>

    @Query("SELECT * FROM downloads ORDER BY updatedAt DESC")
    fun observeAllDownloads(): Flow<List<DownloadEntity>>

    @Query("SELECT * FROM downloads")
    suspend fun getAll(): List<DownloadEntity>

    @Query("SELECT * FROM downloads WHERE profileId = :profileId AND contentId = :contentId LIMIT 1")
    suspend fun getForProfile(profileId: String, contentId: String): DownloadEntity?

    @Query("SELECT * FROM downloads WHERE contentId = :contentId")
    suspend fun getAllForContent(contentId: String): List<DownloadEntity>

    @Query("SELECT COUNT(*) FROM downloads WHERE contentId = :contentId")
    suspend fun countReferences(contentId: String): Int

    @Query("SELECT MAX(queueOrder) FROM downloads WHERE profileId = :profileId")
    suspend fun maxQueueOrder(profileId: String): Int?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: DownloadEntity)

    @Query("UPDATE downloads SET status = :status, errorMessage = :errorMessage, updatedAt = :updatedAt WHERE profileId = :profileId AND contentId = :contentId")
    suspend fun updateStatusForProfile(
        profileId: String,
        contentId: String,
        status: String,
        errorMessage: String?,
        updatedAt: Long,
    )

    @Query("UPDATE downloads SET status = :status, bytesDownloaded = :bytesDownloaded, totalBytes = :totalBytes, percentDownloaded = :percentDownloaded, isVerified = :isVerified, localPath = :localPath, errorMessage = :errorMessage, updatedAt = :updatedAt WHERE contentId = :contentId")
    suspend fun updateTransferForAllOwners(
        contentId: String,
        status: String,
        bytesDownloaded: Long,
        totalBytes: Long,
        isVerified: Boolean,
        localPath: String,
        errorMessage: String?,
        updatedAt: Long,
        percentDownloaded: Float = -1f,
    )

    @Query("UPDATE downloads SET subtitleLocalUri = :subtitleLocalUri, updatedAt = :updatedAt WHERE contentId = :contentId")
    suspend fun updateSubtitleLocalUriForAllOwners(
        contentId: String,
        subtitleLocalUri: String,
        updatedAt: Long,
    )

    @Query("DELETE FROM downloads WHERE profileId = :profileId AND contentId = :contentId")
    suspend fun deleteForProfile(profileId: String, contentId: String)

    @Query("DELETE FROM downloads WHERE profileId = :profileId AND seriesId = :seriesId")
    suspend fun deleteSeriesForProfile(profileId: String, seriesId: String)

    @Query("DELETE FROM downloads WHERE profileId = :profileId")
    suspend fun clearForProfile(profileId: String)
}

@Dao
interface CatalogDao {
    @Query("SELECT * FROM local_catalog_cache ORDER BY createdAtMillis DESC")
    fun observeAll(): Flow<List<LocalCatalogEntity>>

    @Query("SELECT * FROM local_catalog_cache")
    suspend fun getAll(): List<LocalCatalogEntity>

    @Query("SELECT COUNT(*) FROM local_catalog_cache")
    suspend fun count(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(items: List<LocalCatalogEntity>)

    @Query(
        """
        UPDATE local_catalog_cache
        SET introStartMs = :introStartMs,
            introEndMs = :introEndMs,
            recapStartMs = :recapStartMs,
            recapEndMs = :recapEndMs
        WHERE contentId = :contentId
          AND introStartMs IS NULL
          AND introEndMs IS NULL
          AND recapStartMs IS NULL
          AND recapEndMs IS NULL
        """,
    )
    suspend fun updateSegmentTimestampsIfMissing(
        contentId: String,
        introStartMs: Long?,
        introEndMs: Long?,
        recapStartMs: Long?,
        recapEndMs: Long?,
    )
}

@Dao
interface RecentSearchDao {
    @Query("SELECT * FROM recent_searches WHERE profileId = :profileId ORDER BY searchedAtMillis DESC LIMIT 12")
    fun observeForProfile(profileId: String): Flow<List<RecentSearchEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entry: RecentSearchEntity)

    @Query("DELETE FROM recent_searches WHERE profileId = :profileId AND normalizedQuery = :normalizedQuery")
    suspend fun deleteOne(profileId: String, normalizedQuery: String)

    @Query("DELETE FROM recent_searches WHERE profileId = :profileId")
    suspend fun clearForProfile(profileId: String)

    @Query(
        """
        DELETE FROM recent_searches
        WHERE profileId = :profileId
          AND normalizedQuery NOT IN (
              SELECT normalizedQuery FROM recent_searches
              WHERE profileId = :profileId
              ORDER BY searchedAtMillis DESC
              LIMIT :keepCount
          )
        """,
    )
    suspend fun trimForProfile(profileId: String, keepCount: Int = 12)
}

@Dao
interface ComingSoonReminderDao {
    @Query("SELECT * FROM coming_soon_reminders WHERE profileId = :profileId ORDER BY createdAtMillis DESC")
    fun observeForProfile(profileId: String): Flow<List<ComingSoonReminderEntity>>

    @Query("SELECT contentId FROM coming_soon_reminders WHERE profileId = :profileId")
    fun observeIdsForProfile(profileId: String): Flow<List<String>>

    @Query("SELECT EXISTS(SELECT 1 FROM coming_soon_reminders WHERE profileId = :profileId AND contentId = :contentId)")
    suspend fun isSet(profileId: String, contentId: String): Boolean

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: ComingSoonReminderEntity)

    @Query("DELETE FROM coming_soon_reminders WHERE profileId = :profileId AND contentId = :contentId")
    suspend fun deleteOne(profileId: String, contentId: String)

    @Query("SELECT * FROM coming_soon_reminders WHERE expectedReleaseDateMillis IS NOT NULL AND expectedReleaseDateMillis > :nowMillis")
    suspend fun getAllFutureReminders(nowMillis: Long): List<ComingSoonReminderEntity>

    @Query("DELETE FROM coming_soon_reminders WHERE profileId = :profileId")
    suspend fun clearForProfile(profileId: String)
}

@Dao
interface NotificationDao {
    @Query("SELECT * FROM notifications WHERE profileId = :profileId ORDER BY createdAtMillis DESC")
    fun observeForProfile(profileId: String): Flow<List<AppNotificationEntity>>

    @Query("SELECT * FROM notifications WHERE profileId = :profileId AND isRead = :isRead ORDER BY createdAtMillis DESC")
    fun observeByReadState(profileId: String, isRead: Boolean): Flow<List<AppNotificationEntity>>

    @Query("SELECT * FROM notifications WHERE profileId = :profileId AND type = :type ORDER BY createdAtMillis DESC")
    fun observeByCategory(profileId: String, type: String): Flow<List<AppNotificationEntity>>

    @Query("SELECT COUNT(*) FROM notifications WHERE profileId = :profileId AND isRead = 0")
    fun observeUnreadCount(profileId: String): Flow<Int>

    @Query("SELECT * FROM notifications WHERE notificationId = :notificationId LIMIT 1")
    suspend fun getById(notificationId: String): AppNotificationEntity?

    @Query("SELECT EXISTS(SELECT 1 FROM notifications WHERE profileId = :profileId AND dedupeKey = :dedupeKey)")
    suspend fun existsByDedupeKey(profileId: String, dedupeKey: String): Boolean

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIgnore(entity: AppNotificationEntity): Long

    @Query("UPDATE notifications SET isRead = 1 WHERE notificationId = :notificationId")
    suspend fun markAsRead(notificationId: String)

    @Query("UPDATE notifications SET isRead = 0 WHERE notificationId = :notificationId")
    suspend fun markAsUnread(notificationId: String)

    @Query("UPDATE notifications SET isRead = 1 WHERE profileId = :profileId")
    suspend fun markAllReadForProfile(profileId: String)

    @Query("UPDATE notifications SET isRead = 1 WHERE profileId = :profileId AND isKidsEligible = 1")
    suspend fun markAllKidsReadForProfile(profileId: String)

    @Query("DELETE FROM notifications WHERE notificationId = :notificationId")
    suspend fun deleteById(notificationId: String)

    @Query("DELETE FROM notifications WHERE profileId = :profileId")
    suspend fun clearAllForProfile(profileId: String)

    @Query("DELETE FROM notifications WHERE profileId = :profileId AND isKidsEligible = 1")
    suspend fun clearKidsForProfile(profileId: String)
}

@Dao
interface NotificationPreferencesDao {
    @Query("SELECT * FROM notification_preferences WHERE profileId = :profileId LIMIT 1")
    fun observeForProfile(profileId: String): Flow<NotificationPreferencesEntity?>

    @Query("SELECT * FROM notification_preferences WHERE profileId = :profileId LIMIT 1")
    suspend fun getForProfile(profileId: String): NotificationPreferencesEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: NotificationPreferencesEntity)

    @Query("DELETE FROM notification_preferences WHERE profileId = :profileId")
    suspend fun deleteForProfile(profileId: String)
}

@Dao
interface CatalogSeenStateDao {
    @Query("SELECT * FROM catalog_seen_state")
    suspend fun getAll(): List<CatalogSeenStateEntity>

    @Query("SELECT COUNT(*) FROM catalog_seen_state")
    suspend fun count(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(entries: List<CatalogSeenStateEntity>)
}

@Dao
interface PlaybackReportDao {
    @Query("SELECT * FROM playback_reports ORDER BY timestampMillis DESC")
    fun observeAll(): Flow<List<PlaybackReportEntity>>

    @Query("SELECT COUNT(*) FROM playback_reports")
    fun observeCount(): Flow<Int>

    @Query("SELECT * FROM playback_reports WHERE dedupeKey = :dedupeKey LIMIT 1")
    suspend fun findByDedupeKey(dedupeKey: String): PlaybackReportEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: PlaybackReportEntity)

    @Query("DELETE FROM playback_reports WHERE reportId = :reportId")
    suspend fun deleteById(reportId: String)

    @Query("DELETE FROM playback_reports")
    suspend fun deleteAll()
}

@Dao
interface SupportMessageDao {
    @Query("SELECT * FROM support_messages ORDER BY timestampMillis DESC")
    fun observeAll(): Flow<List<SupportMessageEntity>>

    @Query("SELECT COUNT(*) FROM support_messages")
    fun observeCount(): Flow<Int>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: SupportMessageEntity)

    @Query("DELETE FROM support_messages WHERE messageId = :messageId")
    suspend fun deleteById(messageId: String)

    @Query("DELETE FROM support_messages")
    suspend fun deleteAll()
}

@Dao
interface RegisteredDeviceDao {
    @Query("SELECT * FROM registered_devices ORDER BY isCurrentDevice DESC, lastActiveEpochMs DESC")
    fun observeAll(): Flow<List<RegisteredDeviceEntity>>

    @Query("SELECT * FROM registered_devices ORDER BY isCurrentDevice DESC, lastActiveEpochMs DESC")
    suspend fun getAll(): List<RegisteredDeviceEntity>

    @Query("SELECT * FROM registered_devices WHERE deviceId = :deviceId LIMIT 1")
    suspend fun getById(deviceId: String): RegisteredDeviceEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: RegisteredDeviceEntity)

    @Query("UPDATE registered_devices SET isCurrentDevice = 0 WHERE deviceId != :currentDeviceId")
    suspend fun clearCurrentFlagExcept(currentDeviceId: String)

    @Query("UPDATE registered_devices SET deviceName = :deviceName WHERE deviceId = :deviceId")
    suspend fun updateDeviceName(deviceId: String, deviceName: String)

    @Query(
        """
        UPDATE registered_devices
        SET lastActiveEpochMs = :lastActiveEpochMs,
            appVersion = :appVersion,
            osVersion = :osVersion,
            deviceModel = :deviceModel,
            platformId = :platformId,
            isCurrentDevice = 1
        WHERE deviceId = :deviceId
        """,
    )
    suspend fun refreshCurrentDevice(
        deviceId: String,
        lastActiveEpochMs: Long,
        appVersion: String,
        osVersion: String,
        deviceModel: String,
        platformId: String,
    )

    @Query("DELETE FROM registered_devices WHERE deviceId = :deviceId")
    suspend fun deleteById(deviceId: String)

    @Query("DELETE FROM registered_devices WHERE registrationSourceId = :sourceId AND isCurrentDevice = 0")
    suspend fun deleteNonCurrentBySource(sourceId: String)

    @Query(
        """
        UPDATE registered_devices
        SET registrationSourceId = :localSourceId,
            isOnlineVerified = 0
        WHERE isCurrentDevice = 1
        """,
    )
    suspend fun resetCurrentDeviceToLocal(localSourceId: String)
}
