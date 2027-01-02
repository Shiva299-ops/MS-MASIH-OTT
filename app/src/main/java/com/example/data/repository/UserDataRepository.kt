package com.example.data.repository

import com.example.data.local.MyListDao
import com.example.data.local.MyListEntity
import com.example.data.local.ProfileDao
import com.example.data.local.UserProfileEntity
import com.example.data.local.WatchHistoryDao
import com.example.data.local.WatchHistoryEntity
import com.example.domain.model.CatalogItem
import com.example.domain.model.ContentCategory
import com.example.domain.model.ContentType
import com.example.domain.model.ContinueWatchingEntry
import com.example.domain.model.DataOwnerPolicy
import com.example.domain.model.MyListSyncRecord
import com.example.domain.model.PlaybackSyncGateway
import com.example.domain.model.PlaybackSyncPolicy
import com.example.domain.model.PlaybackSyncSummary
import com.example.domain.model.ProfileOperationResult
import com.example.domain.model.ProfilePolicy
import com.example.domain.model.SyncBatchResult
import com.example.domain.model.SyncRecordStatus
import com.example.domain.model.SyncResolutionWinner
import com.example.domain.model.UnconnectedPlaybackSyncGateway
import com.example.domain.model.UserProfile
import com.example.domain.model.WatchHistorySyncRecord
import com.example.ui.components.BuiltInAvatars
import com.example.ui.player.PlayerPlaybackLogic
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map

@OptIn(ExperimentalCoroutinesApi::class)
class UserDataRepository(
    private val profileDao: ProfileDao,
    private val myListDao: MyListDao,
    private val watchHistoryDao: WatchHistoryDao,
    private val playbackSyncGateway: PlaybackSyncGateway = UnconnectedPlaybackSyncGateway(),
    private val clock: () -> Long = { System.currentTimeMillis() },
    private val onProgressSaved: suspend (profileId: String, item: CatalogItem, positionMs: Long, durationMs: Long, completed: Boolean) -> Unit = { _, _, _, _, _ -> },
) {

    val activeProfile: Flow<UserProfile> = profileDao.observeActiveProfile().map { entity ->
        entity?.toDomain() ?: UserProfile(
            profileId = DEFAULT_PROFILE_ID,
            name = "Main Viewer",
            avatarUri = BuiltInAvatars.DEFAULT_KEY,
            isActive = true,
            isPrimary = true,
        )
    }

    val myListItems: Flow<List<CatalogItem>> = activeProfile.flatMapLatest { profile ->
        myListDao.observeMyList(profile.profileId).map { entities ->
            entities.map { entity ->
                val category = ContentCategory.fromRaw(entity.categoryId)
                CatalogItem(
                    contentId = entity.contentId,
                    title = entity.title,
                    category = category,
                    contentType = ContentType.fromRaw(entity.contentType, category),
                    posterUrl = entity.posterUrl,
                    thumbnailUrl = entity.thumbnailUrl,
                    artistOrCreator = entity.artistOrCreator,
                    durationSeconds = entity.durationSeconds,
                )
            }
        }
    }

    val myListIds: Flow<Set<String>> = activeProfile.flatMapLatest { profile ->
        myListDao.observeMyListIds(profile.profileId).map { it.toSet() }
    }

    val continueWatching: Flow<List<ContinueWatchingEntry>> = activeProfile.flatMapLatest { profile ->
        watchHistoryDao.observeContinueWatching(profile.profileId).map { list ->
            PlaybackSyncPolicy.deduplicateContinueWatchingBySeries(list.map { it.toDomain() })
        }
    }

    private val _lastSyncedAtMillis = MutableStateFlow<Long?>(null)

    val watchHistory: Flow<List<ContinueWatchingEntry>> = activeProfile.flatMapLatest { profile ->
        watchHistoryDao.observeHistory(profile.profileId).map { list -> list.map { it.toDomain() } }
    }

    val recentlyWatched: Flow<List<ContinueWatchingEntry>> = activeProfile.flatMapLatest { profile ->
        watchHistoryDao.observeRecentlyWatched(profile.profileId, RECENTLY_WATCHED_LIMIT)
            .map { list -> list.map { it.toDomain() } }
    }

    val watchHistoryMap: Flow<Map<String, ContinueWatchingEntry>> = watchHistory.map { list ->
        list.associateBy { it.contentId }
    }

    val syncSummary: Flow<PlaybackSyncSummary> = activeProfile.flatMapLatest { profile ->
        combine(
            watchHistoryDao.observePendingSyncCount(profile.profileId),
            myListDao.observePendingSyncCount(profile.profileId),
            _lastSyncedAtMillis,
        ) { pendingHistory, pendingMyList, lastSynced ->
            PlaybackSyncSummary(
                isBackendConfigured = playbackSyncGateway.isBackendConfigured,
                isCloudSyncActive = playbackSyncGateway.isBackendConfigured && playbackSyncGateway.isAuthenticated,
                pendingHistoryChanges = pendingHistory,
                pendingMyListChanges = pendingMyList,
                lastSyncedAtMillis = lastSynced,
            )
        }
    }

    suspend fun ensureDefaultProfile() {
        val now = clock()
        val existingAll = profileDao.getAll()
        if (existingAll.isEmpty()) {
            profileDao.upsert(
                UserProfileEntity(
                    profileId = DEFAULT_PROFILE_ID,
                    name = "Main Viewer",
                    avatarUri = BuiltInAvatars.DEFAULT_KEY,
                    isKids = false,
                    isActive = true,
                    createdAt = now,
                    isPrimary = true,
                    updatedAt = now,
                ),
            )
            return
        }

        val defaultEntity = existingAll.firstOrNull { it.profileId == DEFAULT_PROFILE_ID }
        if (defaultEntity == null) {
            val source = existingAll.firstOrNull { it.isActive } ?: existingAll.first()
            profileDao.upsert(
                source.copy(
                    profileId = DEFAULT_PROFILE_ID,
                    isKids = false,
                    isActive = true,
                    isPrimary = true,
                    avatarUri = source.avatarUri.ifBlank { BuiltInAvatars.DEFAULT_KEY },
                    updatedAt = now,
                ),
            )
        } else if (!defaultEntity.isPrimary || !defaultEntity.isActive || defaultEntity.isKids || defaultEntity.avatarUri.isBlank()) {
            profileDao.upsert(
                defaultEntity.copy(
                    isPrimary = true,
                    isActive = true,
                    isKids = false,
                    avatarUri = defaultEntity.avatarUri.ifBlank { BuiltInAvatars.DEFAULT_KEY },
                    updatedAt = now,
                ),
            )
        }

        profileDao.setActive(DEFAULT_PROFILE_ID)
    }

    suspend fun updateProfile(profile: UserProfile): ProfileOperationResult {
        val existing = profileDao.getById(DEFAULT_PROFILE_ID)
            ?: return ProfileOperationResult.Error("Profile could not be found.")
        val resolvedAvatar = profile.avatarUri.ifBlank { BuiltInAvatars.DEFAULT_KEY }
        profileDao.upsert(
            existing.copy(
                profileId = DEFAULT_PROFILE_ID,
                name = ProfilePolicy.sanitizeName(profile.name),
                avatarUri = resolvedAvatar,
                isKids = false,
                isActive = true,
                isPrimary = true,
                updatedAt = clock(),
            ),
        )
        return ProfileOperationResult.Success
    }

    suspend fun toggleMyList(item: CatalogItem, profileId: String = DEFAULT_PROFILE_ID): Boolean {
        val now = clock()
        val currentlySaved = myListDao.isSaved(profileId, item.contentId)
        return if (currentlySaved) {
            myListDao.markDeleted(
                profileId = profileId,
                contentId = item.contentId,
                syncStatus = SyncRecordStatus.PENDING_DELETE.id,
                updatedAtMillis = now,
            )
            false
        } else {
            val entity = MyListEntity(
                profileId = profileId,
                contentId = item.contentId,
                title = item.title,
                categoryId = item.category.id,
                contentType = item.contentType.raw,
                posterUrl = item.posterUrl,
                thumbnailUrl = item.thumbnailUrl,
                artistOrCreator = item.artistOrCreator,
                durationSeconds = item.durationSeconds,
                addedAt = now,
                updatedAtMillis = now,
                syncStatus = SyncRecordStatus.PENDING_UPLOAD.id,
                isDeleted = false,
            )
            myListDao.upsert(entity)
            true
        }
    }

    suspend fun removeFromMyList(contentId: String, profileId: String = DEFAULT_PROFILE_ID) {
        myListDao.markDeleted(
            profileId = profileId,
            contentId = contentId,
            syncStatus = SyncRecordStatus.PENDING_DELETE.id,
            updatedAtMillis = clock(),
        )
    }

    suspend fun clearMyList(profileId: String = DEFAULT_PROFILE_ID) {
        myListDao.markAllDeleted(
            profileId = profileId,
            syncStatus = SyncRecordStatus.PENDING_DELETE.id,
            updatedAtMillis = clock(),
        )
    }

    suspend fun saveWatchProgress(
        item: CatalogItem,
        positionMs: Long,
        durationMs: Long,
        profileId: String = DEFAULT_PROFILE_ID,
    ) {
        val now = clock()
        val safeDur = durationMs.coerceAtLeast(0L)
        val safePos = if (safeDur > 0L) positionMs.coerceIn(0L, safeDur) else positionMs.coerceAtLeast(0L)
        // Guard against clobbering existing saved progress with an uninitialized 0/0 snapshot.
        if (safeDur <= 0L && safePos == 0L) {
            val existing = watchHistoryDao.getById(profileId, item.contentId)
            if (existing != null && (existing.positionMs > 0L || existing.completed)) {
                return
            }
        }
        val completed = PlayerPlaybackLogic.isPlaybackCompleted(safePos, safeDur)
        val resolvedEpisodeId = if (item.contentType == ContentType.EPISODE) item.contentId else null
        val entry = WatchHistoryEntity(
            profileId = profileId,
            contentId = item.contentId,
            seriesId = item.seriesId,
            title = item.title,
            categoryId = item.category.id,
            posterUrl = item.posterUrl,
            thumbnailUrl = item.thumbnailUrl,
            positionMs = safePos,
            durationMs = safeDur,
            lastWatchedAt = now,
            completed = completed,
            contentType = item.contentType.raw,
            episodeId = resolvedEpisodeId,
            seasonNumber = item.seasonNumber,
            episodeNumber = item.episodeNumber,
            updatedAtMillis = now,
            syncStatus = SyncRecordStatus.PENDING_UPLOAD.id,
            isDeleted = false,
        )
        watchHistoryDao.upsert(entry)
        onProgressSaved(profileId, item, safePos, safeDur, completed)
    }

    /**
     * Resets an item's playback progress to 0ms cleanly (used by explicit Start Over / Watch Again).
     */
    suspend fun resetWatchProgress(
        item: CatalogItem,
        profileId: String = DEFAULT_PROFILE_ID,
    ) {
        val existing = watchHistoryDao.getById(profileId, item.contentId)
        val now = clock()
        val durationMs = existing?.durationMs?.takeIf { it > 0L }
            ?: (item.durationSeconds * 1000L).coerceAtLeast(0L)
        val resolvedEpisodeId = if (item.contentType == ContentType.EPISODE) item.contentId else existing?.episodeId
        watchHistoryDao.upsert(
            WatchHistoryEntity(
                profileId = profileId,
                contentId = item.contentId,
                seriesId = item.seriesId ?: existing?.seriesId,
                title = item.title,
                categoryId = item.category.id,
                posterUrl = item.posterUrl.ifBlank { existing?.posterUrl.orEmpty() },
                thumbnailUrl = item.thumbnailUrl.ifBlank { existing?.thumbnailUrl.orEmpty() },
                positionMs = 0L,
                durationMs = durationMs,
                lastWatchedAt = now,
                completed = false,
                contentType = item.contentType.raw,
                episodeId = resolvedEpisodeId,
                seasonNumber = item.seasonNumber ?: existing?.seasonNumber,
                episodeNumber = item.episodeNumber ?: existing?.episodeNumber,
                updatedAtMillis = now,
                syncStatus = SyncRecordStatus.PENDING_UPLOAD.id,
                isDeleted = false,
            ),
        )
        onProgressSaved(profileId, item, 0L, durationMs, false)
    }

    suspend fun getSavedPositionMs(contentId: String, profileId: String = DEFAULT_PROFILE_ID): Long {
        val entry = watchHistoryDao.getById(profileId, contentId) ?: return 0L
        return if (PlayerPlaybackLogic.shouldOfferResume(entry.positionMs, entry.durationMs, entry.completed)) {
            entry.positionMs
        } else {
            0L
        }
    }

    suspend fun removeFromHistory(contentId: String, profileId: String = DEFAULT_PROFILE_ID) {
        watchHistoryDao.markDeleted(
            profileId = profileId,
            contentId = contentId,
            syncStatus = SyncRecordStatus.PENDING_DELETE.id,
            updatedAtMillis = clock(),
        )
    }

    suspend fun clearHistory(profileId: String = DEFAULT_PROFILE_ID) {
        watchHistoryDao.markAllDeleted(
            profileId = profileId,
            syncStatus = SyncRecordStatus.PENDING_DELETE.id,
            updatedAtMillis = clock(),
        )
    }

    /**
     * Future backend-ready conflict merge for Watch History records.
     * Applies [PlaybackSyncPolicy.resolveWatchHistoryConflict] cleanly without losing newer progress.
     */
    suspend fun mergeRemoteWatchHistory(
        remoteRecords: List<WatchHistorySyncRecord>,
        profileId: String = DEFAULT_PROFILE_ID,
    ): Int {
        var appliedCount = 0
        for (remote in remoteRecords) {
            val localEntity = watchHistoryDao.getRawById(profileId, remote.contentId)
            val resolved = if (localEntity == null) {
                remote.copy(syncStatus = SyncRecordStatus.SYNCED)
            } else {
                val resolution = PlaybackSyncPolicy.resolveWatchHistoryConflict(localEntity.toSyncRecord(), remote)
                if (resolution.winner == SyncResolutionWinner.ACCEPT_REMOTE) {
                    resolution.resolved.copy(syncStatus = SyncRecordStatus.SYNCED)
                } else {
                    continue
                }
            }
            watchHistoryDao.upsert(resolved.toEntity(profileId))
            appliedCount++
        }
        return appliedCount
    }

    /**
     * Future backend-ready conflict merge for My List records.
     * Preserves saved IDs and respects newer soft-delete tombstones.
     */
    suspend fun mergeRemoteMyList(
        remoteRecords: List<MyListSyncRecord>,
        profileId: String = DEFAULT_PROFILE_ID,
    ): Int {
        var appliedCount = 0
        for (remote in remoteRecords) {
            val localEntity = myListDao.getById(profileId, remote.contentId)
            val resolved = if (localEntity == null) {
                remote.copy(syncStatus = SyncRecordStatus.SYNCED)
            } else {
                val resolution = PlaybackSyncPolicy.resolveMyListConflict(localEntity.toSyncRecord(), remote)
                if (resolution.winner == SyncResolutionWinner.ACCEPT_REMOTE) {
                    resolution.resolved.copy(syncStatus = SyncRecordStatus.SYNCED)
                } else {
                    continue
                }
            }
            myListDao.upsert(resolved.toEntity(profileId))
            appliedCount++
        }
        return appliedCount
    }

    /**
     * Future multi-device sync coordinator.
     * Safely reports [SyncBatchResult.BackendDisabled] while runtime cloud sync is disabled.
     * When a live authenticated [PlaybackSyncGateway] is supplied, pushes pending changes,
     * marks acknowledged items SYNCED, purges synced delete tombstones, and merges remote updates.
     */
    suspend fun syncPendingChanges(profileId: String = DEFAULT_PROFILE_ID): SyncBatchResult {
        if (!playbackSyncGateway.isBackendConfigured) {
            return SyncBatchResult.BackendDisabled("Cloud sync is disabled because no backend is connected.")
        }
        if (!playbackSyncGateway.isAuthenticated) {
            return SyncBatchResult.BackendDisabled("Sign in with an account to synchronize across devices.")
        }

        val now = clock()
        val sinceMs = _lastSyncedAtMillis.value ?: 0L

        val pendingHistory = watchHistoryDao.getPendingSync(profileId).map { it.toSyncRecord() }
        val pushedHistoryIds = if (pendingHistory.isNotEmpty()) {
            val pushResult = playbackSyncGateway.pushWatchHistoryChanges(pendingHistory)
            val ackIds = pushResult.getOrElse { err ->
                return SyncBatchResult.Failed(err.message ?: "Unable to push watch history changes.")
            }
            if (ackIds.isNotEmpty()) {
                watchHistoryDao.markSynced(profileId, ackIds, SyncRecordStatus.SYNCED.id, now)
                watchHistoryDao.purgeSyncedDeletes(profileId, SyncRecordStatus.SYNCED.id)
            }
            ackIds.size
        } else {
            0
        }

        val pendingMyList = myListDao.getPendingSync(profileId).map { it.toSyncRecord() }
        val pushedMyListIds = if (pendingMyList.isNotEmpty()) {
            val pushResult = playbackSyncGateway.pushMyListChanges(pendingMyList)
            val ackIds = pushResult.getOrElse { err ->
                return SyncBatchResult.Failed(err.message ?: "Unable to push My List changes.")
            }
            if (ackIds.isNotEmpty()) {
                myListDao.markSynced(profileId, ackIds, SyncRecordStatus.SYNCED.id, now)
                myListDao.purgeSyncedDeletes(profileId, SyncRecordStatus.SYNCED.id)
            }
            ackIds.size
        } else {
            0
        }

        val remoteHistory = playbackSyncGateway.pullWatchHistoryChanges(sinceMs).getOrElse { err ->
            return SyncBatchResult.Failed(err.message ?: "Unable to pull watch history updates.")
        }
        val mergedHistory = mergeRemoteWatchHistory(remoteHistory, profileId)

        val remoteMyList = playbackSyncGateway.pullMyListChanges(sinceMs).getOrElse { err ->
            return SyncBatchResult.Failed(err.message ?: "Unable to pull My List updates.")
        }
        val mergedMyList = mergeRemoteMyList(remoteMyList, profileId)

        _lastSyncedAtMillis.value = now
        return SyncBatchResult.Completed(
            pushedHistoryCount = pushedHistoryIds,
            mergedHistoryCount = mergedHistory,
            pushedMyListCount = pushedMyListIds,
            mergedMyListCount = mergedMyList,
            syncedAtMillis = now,
        )
    }

    private fun UserProfileEntity.toDomain(): UserProfile = UserProfile(
        profileId = profileId,
        name = name,
        avatarUri = avatarUri.ifBlank { BuiltInAvatars.defaultFor(isKids) },
        isKids = isKids,
        isActive = isActive,
        createdAt = createdAt,
        isPrimary = isPrimary || profileId == DEFAULT_PROFILE_ID,
        updatedAt = updatedAt,
    )

    private fun WatchHistoryEntity.toDomain(): ContinueWatchingEntry = ContinueWatchingEntry(
        contentId = contentId,
        profileId = profileId,
        seriesId = seriesId,
        title = title,
        category = ContentCategory.fromRaw(categoryId),
        posterUrl = posterUrl,
        thumbnailUrl = thumbnailUrl,
        positionMs = positionMs,
        durationMs = durationMs,
        lastWatchedAt = lastWatchedAt,
        completed = completed,
        contentType = contentType,
        episodeId = episodeId,
        seasonNumber = seasonNumber,
        episodeNumber = episodeNumber,
        updatedAtMillis = updatedAtMillis,
        syncStatus = SyncRecordStatus.fromId(syncStatus),
    )

    private fun WatchHistoryEntity.toSyncRecord(): WatchHistorySyncRecord = WatchHistorySyncRecord(
        contentId = contentId,
        contentType = contentType,
        episodeId = episodeId,
        seriesId = seriesId,
        seasonNumber = seasonNumber,
        episodeNumber = episodeNumber,
        title = title,
        categoryId = categoryId,
        posterUrl = posterUrl,
        thumbnailUrl = thumbnailUrl,
        positionMs = positionMs,
        durationMs = durationMs,
        lastWatchedAt = lastWatchedAt,
        completed = completed,
        updatedAtMillis = updatedAtMillis,
        syncStatus = SyncRecordStatus.fromId(syncStatus),
        isDeleted = isDeleted,
        lastSyncedAtMillis = lastSyncedAtMillis,
    )

    private fun WatchHistorySyncRecord.toEntity(profileId: String): WatchHistoryEntity = WatchHistoryEntity(
        profileId = profileId,
        contentId = contentId,
        seriesId = seriesId,
        title = title,
        categoryId = categoryId,
        posterUrl = posterUrl,
        thumbnailUrl = thumbnailUrl,
        positionMs = positionMs,
        durationMs = durationMs,
        lastWatchedAt = lastWatchedAt,
        completed = completed,
        contentType = contentType,
        episodeId = episodeId,
        seasonNumber = seasonNumber,
        episodeNumber = episodeNumber,
        updatedAtMillis = updatedAtMillis,
        syncStatus = syncStatus.id,
        isDeleted = isDeleted,
        lastSyncedAtMillis = lastSyncedAtMillis,
    )

    private fun MyListEntity.toSyncRecord(): MyListSyncRecord = MyListSyncRecord(
        contentId = contentId,
        title = title,
        categoryId = categoryId,
        contentType = contentType,
        posterUrl = posterUrl,
        thumbnailUrl = thumbnailUrl,
        artistOrCreator = artistOrCreator,
        durationSeconds = durationSeconds,
        addedAt = addedAt,
        updatedAtMillis = updatedAtMillis,
        syncStatus = SyncRecordStatus.fromId(syncStatus),
        isDeleted = isDeleted,
        lastSyncedAtMillis = lastSyncedAtMillis,
    )

    private fun MyListSyncRecord.toEntity(profileId: String): MyListEntity = MyListEntity(
        profileId = profileId,
        contentId = contentId,
        title = title,
        categoryId = categoryId,
        contentType = contentType,
        posterUrl = posterUrl,
        thumbnailUrl = thumbnailUrl,
        artistOrCreator = artistOrCreator,
        durationSeconds = durationSeconds,
        addedAt = addedAt,
        updatedAtMillis = updatedAtMillis,
        syncStatus = syncStatus.id,
        isDeleted = isDeleted,
        lastSyncedAtMillis = lastSyncedAtMillis,
    )

    companion object {
        const val DEFAULT_PROFILE_ID = DataOwnerPolicy.DEFAULT_PROFILE_ID
        const val RECENTLY_WATCHED_LIMIT = 20
    }
}
