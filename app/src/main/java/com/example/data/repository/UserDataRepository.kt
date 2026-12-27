package com.example.data.repository

import com.example.data.local.MyListDao
import com.example.data.local.MyListEntity
import com.example.data.local.WatchHistoryDao
import com.example.data.local.WatchHistoryEntity
import com.example.domain.model.CatalogItem
import com.example.domain.model.ContentCategory
import com.example.domain.model.ContentType
import com.example.domain.model.ContinueWatchingEntry
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/**
 * Extension point for future per-user cloud synchronization once optional Google Sign-In
 * and Firebase project configuration are connected.
 */
interface AccountSyncAdapter {
    suspend fun pushSavedItem(userId: String, item: MyListEntity) {}
    suspend fun removeSavedItem(userId: String, contentId: String) {}
    suspend fun pushWatchProgress(userId: String, entry: WatchHistoryEntity) {}
}

class NoOpSyncAdapter : AccountSyncAdapter

class UserDataRepository(
    private val myListDao: MyListDao,
    private val watchHistoryDao: WatchHistoryDao,
    private val syncAdapter: AccountSyncAdapter = NoOpSyncAdapter(),
) {
    val myListItems: Flow<List<CatalogItem>> = myListDao.observeMyList().map { entities ->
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

    val myListIds: Flow<Set<String>> = myListDao.observeMyListIds().map { it.toSet() }

    val continueWatching: Flow<List<ContinueWatchingEntry>> =
        watchHistoryDao.observeContinueWatching().map { list -> list.map { it.toDomain() } }

    val watchHistory: Flow<List<ContinueWatchingEntry>> =
        watchHistoryDao.observeHistory().map { list -> list.map { it.toDomain() } }

    suspend fun toggleMyList(item: CatalogItem, activeUserId: String? = null): Boolean {
        val currentlySaved = myListDao.isSaved(item.contentId)
        return if (currentlySaved) {
            myListDao.deleteById(item.contentId)
            if (!activeUserId.isNullOrBlank()) {
                syncAdapter.removeSavedItem(activeUserId, item.contentId)
            }
            false
        } else {
            val entity = MyListEntity(
                contentId = item.contentId,
                title = item.title,
                categoryId = item.category.id,
                contentType = item.contentType.raw,
                posterUrl = item.posterUrl,
                thumbnailUrl = item.thumbnailUrl,
                artistOrCreator = item.artistOrCreator,
                durationSeconds = item.durationSeconds,
                addedAt = System.currentTimeMillis(),
            )
            myListDao.upsert(entity)
            if (!activeUserId.isNullOrBlank()) {
                syncAdapter.pushSavedItem(activeUserId, entity)
            }
            true
        }
    }

    suspend fun removeFromMyList(contentId: String, activeUserId: String? = null) {
        myListDao.deleteById(contentId)
        if (!activeUserId.isNullOrBlank()) {
            syncAdapter.removeSavedItem(activeUserId, contentId)
        }
    }

    suspend fun saveWatchProgress(
        item: CatalogItem,
        positionMs: Long,
        durationMs: Long,
        activeUserId: String? = null,
    ) {
        val completed = durationMs > 0L && positionMs >= (durationMs * 0.92f)
        val entry = WatchHistoryEntity(
            contentId = item.contentId,
            seriesId = item.seriesId,
            title = item.title,
            categoryId = item.category.id,
            posterUrl = item.posterUrl,
            thumbnailUrl = item.thumbnailUrl,
            positionMs = positionMs.coerceAtLeast(0L),
            durationMs = durationMs.coerceAtLeast(0L),
            lastWatchedAt = System.currentTimeMillis(),
            completed = completed,
        )
        watchHistoryDao.upsert(entry)
        if (!activeUserId.isNullOrBlank()) {
            syncAdapter.pushWatchProgress(activeUserId, entry)
        }
    }

    suspend fun getSavedPositionMs(contentId: String): Long =
        watchHistoryDao.getById(contentId)?.takeIf { !it.completed }?.positionMs ?: 0L

    suspend fun clearHistory() {
        watchHistoryDao.clearAll()
    }

    suspend fun clearMyList() {
        myListDao.clearAll()
    }

    private fun WatchHistoryEntity.toDomain(): ContinueWatchingEntry = ContinueWatchingEntry(
        contentId = contentId,
        seriesId = seriesId,
        title = title,
        category = ContentCategory.fromRaw(categoryId),
        posterUrl = posterUrl,
        thumbnailUrl = thumbnailUrl,
        positionMs = positionMs,
        durationMs = durationMs,
        lastWatchedAt = lastWatchedAt,
        completed = completed,
    )
}
