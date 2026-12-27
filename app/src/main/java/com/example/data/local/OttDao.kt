package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface MyListDao {
    @Query("SELECT * FROM my_list ORDER BY addedAt DESC")
    fun observeMyList(): Flow<List<MyListEntity>>

    @Query("SELECT contentId FROM my_list")
    fun observeMyListIds(): Flow<List<String>>

    @Query("SELECT EXISTS(SELECT 1 FROM my_list WHERE contentId = :contentId)")
    suspend fun isSaved(contentId: String): Boolean

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(item: MyListEntity)

    @Query("DELETE FROM my_list WHERE contentId = :contentId")
    suspend fun deleteById(contentId: String)

    @Query("DELETE FROM my_list")
    suspend fun clearAll()
}

@Dao
interface WatchHistoryDao {
    @Query("SELECT * FROM watch_history ORDER BY lastWatchedAt DESC")
    fun observeHistory(): Flow<List<WatchHistoryEntity>>

    @Query("SELECT * FROM watch_history WHERE completed = 0 AND positionMs > 1000 ORDER BY lastWatchedAt DESC LIMIT 20")
    fun observeContinueWatching(): Flow<List<WatchHistoryEntity>>

    @Query("SELECT * FROM watch_history WHERE contentId = :contentId LIMIT 1")
    suspend fun getById(contentId: String): WatchHistoryEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entry: WatchHistoryEntity)

    @Query("DELETE FROM watch_history WHERE contentId = :contentId")
    suspend fun deleteById(contentId: String)

    @Query("DELETE FROM watch_history")
    suspend fun clearAll()
}
