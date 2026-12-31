package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        UserProfileEntity::class,
        MyListEntity::class,
        WatchHistoryEntity::class,
        DownloadEntity::class,
        LocalCatalogEntity::class,
        RecentSearchEntity::class,
        ComingSoonReminderEntity::class,
        AppNotificationEntity::class,
        NotificationPreferencesEntity::class,
        CatalogSeenStateEntity::class,
        PlaybackReportEntity::class,
        SupportMessageEntity::class,
        RegisteredDeviceEntity::class,
    ],
    version = 16,
    exportSchema = true,
)
abstract class OttDatabase : RoomDatabase() {
    abstract fun profileDao(): ProfileDao
    abstract fun myListDao(): MyListDao
    abstract fun watchHistoryDao(): WatchHistoryDao
    abstract fun downloadDao(): DownloadDao
    abstract fun catalogDao(): CatalogDao
    abstract fun recentSearchDao(): RecentSearchDao
    abstract fun comingSoonReminderDao(): ComingSoonReminderDao
    abstract fun notificationDao(): NotificationDao
    abstract fun notificationPreferencesDao(): NotificationPreferencesDao
    abstract fun catalogSeenStateDao(): CatalogSeenStateDao
    abstract fun playbackReportDao(): PlaybackReportDao
    abstract fun supportMessageDao(): SupportMessageDao
    abstract fun registeredDeviceDao(): RegisteredDeviceDao

    companion object {
        @Volatile
        private var instance: OttDatabase? = null

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE local_catalog_cache ADD COLUMN introStartMs INTEGER")
                db.execSQL("ALTER TABLE local_catalog_cache ADD COLUMN introEndMs INTEGER")
                db.execSQL("ALTER TABLE local_catalog_cache ADD COLUMN recapStartMs INTEGER")
                db.execSQL("ALTER TABLE local_catalog_cache ADD COLUMN recapEndMs INTEGER")
            }
        }

        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE user_profiles ADD COLUMN isPrimary INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE user_profiles ADD COLUMN pinEnabled INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE user_profiles ADD COLUMN pinHash TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE user_profiles ADD COLUMN pinSalt TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE user_profiles ADD COLUMN pinIterations INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE user_profiles ADD COLUMN updatedAt INTEGER NOT NULL DEFAULT 0")
                // Mark the original default profile as primary so it is protected from accidental deletion
                db.execSQL("UPDATE user_profiles SET isPrimary = 1 WHERE profileId = 'default_main_profile'")
            }
        }

        val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `downloads_new` (
                        `profileId` TEXT NOT NULL,
                        `contentId` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `categoryId` TEXT NOT NULL,
                        `posterUrl` TEXT NOT NULL,
                        `streamUrl` TEXT NOT NULL,
                        `bytesDownloaded` INTEGER NOT NULL,
                        `totalBytes` INTEGER NOT NULL,
                        `status` TEXT NOT NULL,
                        `isRightsCleared` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL,
                        `contentType` TEXT NOT NULL DEFAULT 'movie',
                        `seriesId` TEXT,
                        `seriesTitle` TEXT NOT NULL DEFAULT '',
                        `seasonNumber` INTEGER,
                        `episodeNumber` INTEGER,
                        `durationSeconds` INTEGER NOT NULL DEFAULT 0,
                        `localPath` TEXT NOT NULL DEFAULT '',
                        `mimeType` TEXT NOT NULL DEFAULT '',
                        `expiresAtMillis` INTEGER,
                        `isDrmProtected` INTEGER NOT NULL DEFAULT 0,
                        `isVerified` INTEGER NOT NULL DEFAULT 0,
                        `errorMessage` TEXT,
                        `queueOrder` INTEGER NOT NULL DEFAULT 0,
                        PRIMARY KEY(`profileId`, `contentId`)
                    )
                    """.trimIndent(),
                )
                db.execSQL(
                    """
                    INSERT OR IGNORE INTO `downloads_new` (
                        `profileId`, `contentId`, `title`, `categoryId`, `posterUrl`, `streamUrl`,
                        `bytesDownloaded`, `totalBytes`, `status`, `isRightsCleared`, `updatedAt`
                    )
                    SELECT
                        'default_main_profile', `contentId`, `title`, `categoryId`, `posterUrl`, `streamUrl`,
                        `bytesDownloaded`, `totalBytes`, `status`, `isRightsCleared`, `updatedAt`
                    FROM `downloads`
                    """.trimIndent(),
                )
                db.execSQL("DROP TABLE `downloads`")
                db.execSQL("ALTER TABLE `downloads_new` RENAME TO `downloads`")
            }
        }

        val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE local_catalog_cache ADD COLUMN castCsv TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE local_catalog_cache ADD COLUMN director TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE local_catalog_cache ADD COLUMN ratingScore REAL")
                db.execSQL("ALTER TABLE local_catalog_cache ADD COLUMN expectedReleaseDateMillis INTEGER")
                db.execSQL("ALTER TABLE local_catalog_cache ADD COLUMN trailerUrl TEXT NOT NULL DEFAULT ''")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `recent_searches` (
                        `profileId` TEXT NOT NULL,
                        `normalizedQuery` TEXT NOT NULL,
                        `displayQuery` TEXT NOT NULL,
                        `searchedAtMillis` INTEGER NOT NULL,
                        PRIMARY KEY(`profileId`, `normalizedQuery`)
                    )
                    """.trimIndent(),
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `coming_soon_reminders` (
                        `profileId` TEXT NOT NULL,
                        `contentId` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `expectedReleaseDateMillis` INTEGER,
                        `createdAtMillis` INTEGER NOT NULL,
                        PRIMARY KEY(`profileId`, `contentId`)
                    )
                    """.trimIndent(),
                )
            }
        }

        val MIGRATION_7_8 = object : Migration(7, 8) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE local_catalog_cache ADD COLUMN isKidsEligible INTEGER")
                db.execSQL("ALTER TABLE downloads ADD COLUMN isKidsEligible INTEGER NOT NULL DEFAULT 0")
                // Safely backfill existing downloads strictly where cached catalog metadata is kid-safe (never U/A 13+ or higher)
                db.execSQL(
                    """
                    UPDATE downloads
                    SET isKidsEligible = 1
                    WHERE contentId IN (
                        SELECT contentId FROM local_catalog_cache
                        WHERE isFamilyFriendly = 1
                          AND UPPER(TRIM(ageRating)) NOT IN (
                              'U/A 13+', 'UA 13+', 'U/A13+', 'UA13+', '13+',
                              'U/A 16+', 'UA 16+', 'U/A16+', 'UA16+', '16+',
                              'U/A 18+', 'UA 18+', '18+', 'A', 'ADULT',
                              'PG-13', 'PG13', 'R', 'NC-17', 'TV-14', 'TV-MA'
                          )
                    )
                    """.trimIndent(),
                )
            }
        }

        val MIGRATION_8_9 = object : Migration(8, 9) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `notifications` (
                        `notificationId` TEXT NOT NULL,
                        `profileId` TEXT NOT NULL,
                        `dedupeKey` TEXT NOT NULL,
                        `type` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `message` TEXT NOT NULL,
                        `targetContentId` TEXT,
                        `targetSeriesId` TEXT,
                        `posterUrl` TEXT NOT NULL,
                        `isKidsEligible` INTEGER NOT NULL,
                        `isLocalPreview` INTEGER NOT NULL,
                        `isRead` INTEGER NOT NULL,
                        `createdAtMillis` INTEGER NOT NULL,
                        PRIMARY KEY(`notificationId`)
                    )
                    """.trimIndent(),
                )
                db.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS `index_notifications_profileId_dedupeKey` ON `notifications` (`profileId`, `dedupeKey`)",
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_notifications_profileId_createdAtMillis` ON `notifications` (`profileId`, `createdAtMillis`)",
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `notification_preferences` (
                        `profileId` TEXT NOT NULL,
                        `masterEnabled` INTEGER NOT NULL,
                        `newMoviesEnabled` INTEGER NOT NULL,
                        `newSeriesEnabled` INTEGER NOT NULL,
                        `newEpisodesEnabled` INTEGER NOT NULL,
                        `comingSoonEnabled` INTEGER NOT NULL,
                        `myListUpdatesEnabled` INTEGER NOT NULL,
                        `continueWatchingEnabled` INTEGER NOT NULL,
                        `announcementsEnabled` INTEGER NOT NULL,
                        `updatedAtMillis` INTEGER NOT NULL,
                        PRIMARY KEY(`profileId`)
                    )
                    """.trimIndent(),
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `catalog_seen_state` (
                        `contentId` TEXT NOT NULL,
                        `contentType` TEXT NOT NULL,
                        `seriesId` TEXT,
                        `isUpcoming` INTEGER NOT NULL,
                        `expectedReleaseDateMillis` INTEGER,
                        `lastSeenAtMillis` INTEGER NOT NULL,
                        PRIMARY KEY(`contentId`)
                    )
                    """.trimIndent(),
                )
            }
        }

        val MIGRATION_9_10 = object : Migration(9, 10) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE downloads ADD COLUMN percentDownloaded REAL NOT NULL DEFAULT -1.0")
                db.execSQL("ALTER TABLE downloads ADD COLUMN qualityLabel TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE downloads ADD COLUMN subtitleLocalUri TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE downloads ADD COLUMN drmKeySetId TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE downloads ADD COLUMN drmLicenseUrl TEXT NOT NULL DEFAULT ''")
            }
        }

        val MIGRATION_10_11 = object : Migration(10, 11) {
            override fun migrate(db: SupportSQLiteDatabase) {
                val targetId = "default_main_profile"
                // Ensure the single primary profile exists (prefer existing active or primary profile metadata)
                db.execSQL(
                    """
                    INSERT OR IGNORE INTO `user_profiles` (
                        `profileId`, `name`, `avatarUri`, `isKids`, `isActive`, `createdAt`,
                        `isPrimary`, `pinEnabled`, `pinHash`, `pinSalt`, `pinIterations`, `updatedAt`
                    )
                    SELECT
                        '$targetId', `name`, `avatarUri`, 0, 1, `createdAt`,
                        1, `pinEnabled`, `pinHash`, `pinSalt`, `pinIterations`, `updatedAt`
                    FROM `user_profiles`
                    ORDER BY `isActive` DESC, `isPrimary` DESC, `createdAt` ASC
                    LIMIT 1
                    """.trimIndent(),
                )
                db.execSQL(
                    """
                    INSERT OR IGNORE INTO `user_profiles` (
                        `profileId`, `name`, `avatarUri`, `isKids`, `isActive`, `createdAt`,
                        `isPrimary`, `pinEnabled`, `pinHash`, `pinSalt`, `pinIterations`, `updatedAt`
                    ) VALUES ('$targetId', 'Main Viewer', 'avatar:ms_blue', 0, 1, 0, 1, 0, '', '', 0, 0)
                    """.trimIndent(),
                )
                db.execSQL("UPDATE `user_profiles` SET `isActive` = 1, `isPrimary` = 1, `isKids` = 0 WHERE `profileId` = '$targetId'")

                // Consolidate My List (newest kept on conflict)
                db.execSQL(
                    """
                    INSERT OR IGNORE INTO `my_list` (
                        `profileId`, `contentId`, `title`, `categoryId`, `contentType`,
                        `posterUrl`, `thumbnailUrl`, `artistOrCreator`, `durationSeconds`, `addedAt`
                    )
                    SELECT
                        '$targetId', `contentId`, `title`, `categoryId`, `contentType`,
                        `posterUrl`, `thumbnailUrl`, `artistOrCreator`, `durationSeconds`, `addedAt`
                    FROM `my_list`
                    WHERE `profileId` != '$targetId'
                    ORDER BY `addedAt` DESC
                    """.trimIndent(),
                )
                db.execSQL("DELETE FROM `my_list` WHERE `profileId` != '$targetId'")

                // Consolidate Watch History (most recently watched kept on conflict)
                db.execSQL(
                    """
                    INSERT OR IGNORE INTO `watch_history` (
                        `profileId`, `contentId`, `seriesId`, `title`, `categoryId`,
                        `posterUrl`, `thumbnailUrl`, `positionMs`, `durationMs`, `lastWatchedAt`, `completed`
                    )
                    SELECT
                        '$targetId', `contentId`, `seriesId`, `title`, `categoryId`,
                        `posterUrl`, `thumbnailUrl`, `positionMs`, `durationMs`, `lastWatchedAt`, `completed`
                    FROM `watch_history`
                    WHERE `profileId` != '$targetId'
                    ORDER BY `lastWatchedAt` DESC
                    """.trimIndent(),
                )
                db.execSQL("DELETE FROM `watch_history` WHERE `profileId` != '$targetId'")

                // Consolidate Downloads (verified/completed or newest kept on conflict)
                db.execSQL(
                    """
                    INSERT OR IGNORE INTO `downloads` (
                        `profileId`, `contentId`, `title`, `categoryId`, `posterUrl`, `streamUrl`,
                        `bytesDownloaded`, `totalBytes`, `status`, `isRightsCleared`, `updatedAt`,
                        `contentType`, `seriesId`, `seriesTitle`, `seasonNumber`, `episodeNumber`,
                        `durationSeconds`, `localPath`, `mimeType`, `expiresAtMillis`, `isDrmProtected`,
                        `isVerified`, `errorMessage`, `queueOrder`, `isKidsEligible`, `percentDownloaded`,
                        `qualityLabel`, `subtitleLocalUri`, `drmKeySetId`, `drmLicenseUrl`
                    )
                    SELECT
                        '$targetId', `contentId`, `title`, `categoryId`, `posterUrl`, `streamUrl`,
                        `bytesDownloaded`, `totalBytes`, `status`, `isRightsCleared`, `updatedAt`,
                        `contentType`, `seriesId`, `seriesTitle`, `seasonNumber`, `episodeNumber`,
                        `durationSeconds`, `localPath`, `mimeType`, `expiresAtMillis`, `isDrmProtected`,
                        `isVerified`, `errorMessage`, `queueOrder`, `isKidsEligible`, `percentDownloaded`,
                        `qualityLabel`, `subtitleLocalUri`, `drmKeySetId`, `drmLicenseUrl`
                    FROM `downloads`
                    WHERE `profileId` != '$targetId'
                    ORDER BY `isVerified` DESC, `bytesDownloaded` DESC, `updatedAt` DESC
                    """.trimIndent(),
                )
                db.execSQL("DELETE FROM `downloads` WHERE `profileId` != '$targetId'")

                // Consolidate Recent Searches
                db.execSQL(
                    """
                    INSERT OR IGNORE INTO `recent_searches` (
                        `profileId`, `normalizedQuery`, `displayQuery`, `searchedAtMillis`
                    )
                    SELECT '$targetId', `normalizedQuery`, `displayQuery`, `searchedAtMillis`
                    FROM `recent_searches`
                    WHERE `profileId` != '$targetId'
                    ORDER BY `searchedAtMillis` DESC
                    """.trimIndent(),
                )
                db.execSQL("DELETE FROM `recent_searches` WHERE `profileId` != '$targetId'")

                // Consolidate Coming Soon Reminders
                db.execSQL(
                    """
                    INSERT OR IGNORE INTO `coming_soon_reminders` (
                        `profileId`, `contentId`, `title`, `expectedReleaseDateMillis`, `createdAtMillis`
                    )
                    SELECT '$targetId', `contentId`, `title`, `expectedReleaseDateMillis`, `createdAtMillis`
                    FROM `coming_soon_reminders`
                    WHERE `profileId` != '$targetId'
                    ORDER BY `createdAtMillis` DESC
                    """.trimIndent(),
                )
                db.execSQL("DELETE FROM `coming_soon_reminders` WHERE `profileId` != '$targetId'")

                // Consolidate Notifications (dedupe index safely respected via UPDATE OR IGNORE)
                db.execSQL("UPDATE OR IGNORE `notifications` SET `profileId` = '$targetId' WHERE `profileId` != '$targetId'")
                db.execSQL("DELETE FROM `notifications` WHERE `profileId` != '$targetId'")

                // Consolidate Notification Preferences (keep default if present, otherwise most recently updated)
                db.execSQL(
                    """
                    INSERT OR IGNORE INTO `notification_preferences` (
                        `profileId`, `masterEnabled`, `newMoviesEnabled`, `newSeriesEnabled`,
                        `newEpisodesEnabled`, `comingSoonEnabled`, `myListUpdatesEnabled`,
                        `continueWatchingEnabled`, `announcementsEnabled`, `updatedAtMillis`
                    )
                    SELECT
                        '$targetId', `masterEnabled`, `newMoviesEnabled`, `newSeriesEnabled`,
                        `newEpisodesEnabled`, `comingSoonEnabled`, `myListUpdatesEnabled`,
                        `continueWatchingEnabled`, `announcementsEnabled`, `updatedAtMillis`
                    FROM `notification_preferences`
                    WHERE `profileId` != '$targetId'
                    ORDER BY `updatedAtMillis` DESC
                    LIMIT 1
                    """.trimIndent(),
                )
                db.execSQL("DELETE FROM `notification_preferences` WHERE `profileId` != '$targetId'")

                // Remove extra profile rows now that all records belong to default_main_profile
                db.execSQL("DELETE FROM `user_profiles` WHERE `profileId` != '$targetId'")
            }
        }

        val MIGRATION_11_12 = object : Migration(11, 12) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `playback_reports` (
                        `reportId` TEXT NOT NULL,
                        `dedupeKey` TEXT NOT NULL,
                        `playbackSessionId` TEXT NOT NULL,
                        `contentId` TEXT NOT NULL,
                        `contentTitle` TEXT NOT NULL,
                        `categoryId` TEXT NOT NULL,
                        `description` TEXT NOT NULL,
                        `errorCode` INTEGER,
                        `errorName` TEXT NOT NULL,
                        `playerState` TEXT NOT NULL,
                        `selectedVideoQuality` TEXT NOT NULL,
                        `selectedAudioLanguage` TEXT NOT NULL,
                        `selectedSubtitleLanguage` TEXT NOT NULL,
                        `appVersion` TEXT NOT NULL,
                        `androidOsVersion` TEXT NOT NULL,
                        `timestampMillis` INTEGER NOT NULL,
                        `statusId` TEXT NOT NULL,
                        `sourceId` TEXT NOT NULL,
                        `isLocalOnly` INTEGER NOT NULL DEFAULT 1,
                        PRIMARY KEY(`reportId`)
                    )
                    """.trimIndent(),
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_playback_reports_timestampMillis` ON `playback_reports` (`timestampMillis`)",
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_playback_reports_dedupeKey` ON `playback_reports` (`dedupeKey`)",
                )
            }
        }

        val MIGRATION_12_13 = object : Migration(12, 13) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `support_messages` (
                        `messageId` TEXT NOT NULL,
                        `subject` TEXT NOT NULL,
                        `message` TEXT NOT NULL,
                        `timestampMillis` INTEGER NOT NULL,
                        `statusId` TEXT NOT NULL,
                        `isLocalOnly` INTEGER NOT NULL DEFAULT 1,
                        PRIMARY KEY(`messageId`)
                    )
                    """.trimIndent(),
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_support_messages_timestampMillis` ON `support_messages` (`timestampMillis`)",
                )
            }
        }

        val MIGRATION_13_14 = object : Migration(13, 14) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `registered_devices` (
                        `deviceId` TEXT NOT NULL,
                        `deviceName` TEXT NOT NULL,
                        `platformId` TEXT NOT NULL,
                        `deviceModel` TEXT NOT NULL,
                        `osVersion` TEXT NOT NULL,
                        `appVersion` TEXT NOT NULL,
                        `isCurrentDevice` INTEGER NOT NULL DEFAULT 0,
                        `registeredAtEpochMs` INTEGER NOT NULL DEFAULT 0,
                        `lastActiveEpochMs` INTEGER NOT NULL DEFAULT 0,
                        `registrationSourceId` TEXT NOT NULL,
                        `isOnlineVerified` INTEGER NOT NULL DEFAULT 0,
                        PRIMARY KEY(`deviceId`)
                    )
                    """.trimIndent(),
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_registered_devices_lastActiveEpochMs` ON `registered_devices` (`lastActiveEpochMs`)",
                )
            }
        }

        val MIGRATION_14_15 = object : Migration(14, 15) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // Preserve existing My List records and add sync metadata columns
                db.execSQL("ALTER TABLE `my_list` ADD COLUMN `updatedAtMillis` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `my_list` ADD COLUMN `syncStatus` TEXT NOT NULL DEFAULT 'local_only'")
                db.execSQL("ALTER TABLE `my_list` ADD COLUMN `isDeleted` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `my_list` ADD COLUMN `lastSyncedAtMillis` INTEGER")
                db.execSQL("UPDATE `my_list` SET `updatedAtMillis` = `addedAt` WHERE `updatedAtMillis` = 0")
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_my_list_profileId_syncStatus` ON `my_list` (`profileId`, `syncStatus`)",
                )

                // Preserve existing Watch History records and add episode + sync metadata columns
                db.execSQL("ALTER TABLE `watch_history` ADD COLUMN `contentType` TEXT NOT NULL DEFAULT 'movie'")
                db.execSQL("ALTER TABLE `watch_history` ADD COLUMN `episodeId` TEXT")
                db.execSQL("ALTER TABLE `watch_history` ADD COLUMN `seasonNumber` INTEGER")
                db.execSQL("ALTER TABLE `watch_history` ADD COLUMN `episodeNumber` INTEGER")
                db.execSQL("ALTER TABLE `watch_history` ADD COLUMN `updatedAtMillis` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `watch_history` ADD COLUMN `syncStatus` TEXT NOT NULL DEFAULT 'local_only'")
                db.execSQL("ALTER TABLE `watch_history` ADD COLUMN `isDeleted` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `watch_history` ADD COLUMN `lastSyncedAtMillis` INTEGER")
                db.execSQL("UPDATE `watch_history` SET `updatedAtMillis` = `lastWatchedAt` WHERE `updatedAtMillis` = 0")
                db.execSQL(
                    """
                    UPDATE `watch_history`
                    SET `contentType` = COALESCE(
                        (SELECT `contentType` FROM `local_catalog_cache` WHERE `local_catalog_cache`.`contentId` = `watch_history`.`contentId`),
                        `contentType`
                    ),
                    `seasonNumber` = (SELECT `seasonNumber` FROM `local_catalog_cache` WHERE `local_catalog_cache`.`contentId` = `watch_history`.`contentId`),
                    `episodeNumber` = (SELECT `episodeNumber` FROM `local_catalog_cache` WHERE `local_catalog_cache`.`contentId` = `watch_history`.`contentId`),
                    `episodeId` = CASE
                        WHEN (SELECT `contentType` FROM `local_catalog_cache` WHERE `local_catalog_cache`.`contentId` = `watch_history`.`contentId`) = 'episode'
                        THEN `contentId`
                        ELSE NULL
                    END
                    """.trimIndent(),
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_watch_history_profileId_syncStatus` ON `watch_history` (`profileId`, `syncStatus`)",
                )
            }
        }

        val MIGRATION_15_16 = object : Migration(15, 16) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `notification_preferences` ADD COLUMN `contentUpdatesEnabled` INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE `notification_preferences` ADD COLUMN `accountNotificationsEnabled` INTEGER NOT NULL DEFAULT 1")
            }
        }

        val ALL_MIGRATIONS: Array<Migration> = arrayOf(
            MIGRATION_3_4,
            MIGRATION_4_5,
            MIGRATION_5_6,
            MIGRATION_6_7,
            MIGRATION_7_8,
            MIGRATION_8_9,
            MIGRATION_9_10,
            MIGRATION_10_11,
            MIGRATION_11_12,
            MIGRATION_12_13,
            MIGRATION_13_14,
            MIGRATION_14_15,
            MIGRATION_15_16,
        )

        /**
         * Opens the local Room database with explicit non-destructive migrations only.
         * Never calls fallbackToDestructiveMigration(), so existing user data cannot be
         * silently wiped on an unexpected schema version mismatch.
         */
        fun getInstance(context: Context): OttDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    OttDatabase::class.java,
                    "ms_masih_play.db",
                )
                    .addMigrations(*ALL_MIGRATIONS)
                    .build()
                    .also { instance = it }
            }
        }
    }
}
