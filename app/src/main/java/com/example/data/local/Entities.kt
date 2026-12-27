package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "my_list")
data class MyListEntity(
    @PrimaryKey val contentId: String,
    val title: String,
    val categoryId: String,
    val contentType: String,
    val posterUrl: String,
    val thumbnailUrl: String,
    val artistOrCreator: String,
    val durationSeconds: Long,
    val addedAt: Long,
)

@Entity(tableName = "watch_history")
data class WatchHistoryEntity(
    @PrimaryKey val contentId: String,
    val seriesId: String?,
    val title: String,
    val categoryId: String,
    val posterUrl: String,
    val thumbnailUrl: String,
    val positionMs: Long,
    val durationMs: Long,
    val lastWatchedAt: Long,
    val completed: Boolean,
)
