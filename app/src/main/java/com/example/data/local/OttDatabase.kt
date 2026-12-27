package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [MyListEntity::class, WatchHistoryEntity::class],
    version = 1,
    exportSchema = false,
)
abstract class OttDatabase : RoomDatabase() {
    abstract fun myListDao(): MyListDao
    abstract fun watchHistoryDao(): WatchHistoryDao

    companion object {
        @Volatile
        private var instance: OttDatabase? = null

        fun getInstance(context: Context): OttDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    OttDatabase::class.java,
                    "ms_masih_ott.db",
                ).fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { instance = it }
            }
        }
    }
}
