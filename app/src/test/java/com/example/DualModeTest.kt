package com.example

import android.content.Context
import androidx.annotation.OptIn
import androidx.media3.common.StreamKey
import androidx.media3.common.util.UnstableApi
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.OttDatabase
import com.example.data.repository.DiscoveryRepository
import com.example.data.repository.DownloadRepository
import com.example.data.repository.DownloadServiceBridge
import com.example.data.repository.UserDataRepository
import com.example.domain.model.CatalogItem
import com.example.domain.model.ContentCategory
import com.example.domain.model.ContentType
import com.example.domain.model.DownloadStatus
import com.example.domain.model.MediaTypeFilter
import com.example.domain.model.SearchFilterState
import com.example.domain.model.SmartDiscoveryEngine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class DualModeTest {

    private lateinit var context: Context
    private lateinit var database: OttDatabase
    private lateinit var downloadRepository: DownloadRepository
    private lateinit var userDataRepository: UserDataRepository
    private val fakeNow = 1_766_900_000_000L

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        database = Room.inMemoryDatabaseBuilder(context, OttDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        downloadRepository = DownloadRepository(
            context = context,
            downloadDao = database.downloadDao(),
            serviceBridge = NoOpBridge,
            mediaVerifier = { _, _ -> true },
            storageReader = { (2L * 1024 * 1024 * 1024) to (16L * 1024 * 1024 * 1024) },
            appBytesReader = { 0L },
            clock = { fakeNow },
        )
        userDataRepository = UserDataRepository(
            profileDao = database.profileDao(),
            myListDao = database.myListDao(),
            watchHistoryDao = database.watchHistoryDao(),
            clock = { fakeNow },
        )
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun unifiedHomeDiscovery_populatesSectionsFromRealMetadata_andKeepsTopRatedHonest() {
        val catalog = listOf(
            sampleItem(
                "mov_feat", "Light of Dawn",
                category = ContentCategory.CHRISTIAN_MOVIES,
                contentType = ContentType.MOVIE,
                ageRating = "U/A 13+",
                isFeatured = true,
                isTrending = true,
                createdAtMillis = 500L,
            ),
            sampleItem(
                "mov_family", "Star Over Bethlehem",
                category = ContentCategory.CHRISTIAN_MOVIES,
                contentType = ContentType.MOVIE,
                ageRating = "U",
                isFeatured = false,
                isTrending = false,
                createdAtMillis = 400L,
            ),
            sampleItem(
                "music_1", "Grace Worship",
                category = ContentCategory.MASIH_MUSIC,
                contentType = ContentType.MUSIC_VIDEO,
                ageRating = "U",
                createdAtMillis = 300L,
            ),
            sampleItem(
                "bible_series", "David & Goliath",
                category = ContentCategory.AI_BIBLE_SERIES,
                contentType = ContentType.SERIES,
                genre = "Biblical Series",
                ageRating = "U",
                isFeatured = true,
                createdAtMillis = 600L,
            ),
            sampleItem(
                "bible_ep", "David Episode 1",
                category = ContentCategory.AI_BIBLE_SERIES,
                contentType = ContentType.EPISODE,
                genre = "Biblical Series",
                ageRating = "U",
                createdAtMillis = 650L,
            ),
            sampleItem(
                "upcoming_1", "Noah's Horizon",
                category = ContentCategory.ANIMATED_STORIES,
                contentType = ContentType.ANIMATED_STORY,
                ageRating = "U",
                isUpcoming = true,
                createdAtMillis = 700L,
            ),
        )

        val sections = SmartDiscoveryEngine.buildHomeDiscovery(
            items = catalog,
            myListIds = emptySet(),
            watchHistory = emptyList(),
            continueWatching = emptyList(),
        )

        // Trending only contains explicitly flagged items
        assertEquals(listOf("mov_feat"), sections.trendingNow.map { it.contentId })
        // Top Rated MUST stay strictly empty when no real numeric rating exists
        assertTrue(sections.topRated.isEmpty())
        // Unified Home exposes both U/A 13+ and U items together
        assertEquals(setOf("mov_feat", "mov_family"), sections.christianMovies.map { it.contentId }.toSet())
        assertEquals(listOf("mov_feat", "bible_series"), sections.popularMoviesAndSeries.map { it.contentId })
        assertEquals(listOf("bible_ep"), sections.newEpisodes.map { it.contentId })
        assertEquals(setOf("bible_series", "bible_ep"), sections.bibleStories.map { it.contentId }.toSet())
        assertEquals(listOf("music_1"), sections.christianMusic.map { it.contentId })
        assertEquals(listOf("upcoming_1"), sections.comingSoon.map { it.contentId })
        assertFalse(sections.recommended.isPersonalized)

        // Once a real numeric rating exists, Top Rated populates strictly with rated items
        val withRating = catalog + sampleItem(
            "mov_rated", "Covenant Journey",
            category = ContentCategory.CHRISTIAN_MOVIES,
            contentType = ContentType.MOVIE,
            ratingScore = 8.4,
            createdAtMillis = 800L,
        )
        val ratedSections = SmartDiscoveryEngine.buildHomeDiscovery(withRating, emptySet(), emptyList(), emptyList())
        assertEquals(listOf("mov_rated"), ratedSections.topRated.map { it.contentId })
    }

    @Test
    fun searchFilters_moviesSeriesGenreLanguageAndQuery_workOnUnifiedCatalog() {
        val catalog = listOf(
            sampleItem("m1", "Faith Road", contentType = ContentType.MOVIE, genre = "Drama", language = "Hindi", ageRating = "U/A 13+"),
            sampleItem("m2", "Kindness Bridge", contentType = ContentType.MOVIE, genre = "Drama", language = "English", ageRating = "U"),
            sampleItem("s1", "Bible Journeys", category = ContentCategory.AI_BIBLE_SERIES, contentType = ContentType.SERIES, genre = "Biblical", language = "Hindi", ageRating = "U"),
        )

        val movies = SmartDiscoveryEngine.searchAndFilter(catalog, SearchFilterState(mediaType = MediaTypeFilter.MOVIES))
        assertEquals(setOf("m1", "m2"), movies.visibleItems.map { it.contentId }.toSet())

        val series = SmartDiscoveryEngine.searchAndFilter(catalog, SearchFilterState(mediaType = MediaTypeFilter.SERIES))
        assertEquals(listOf("s1"), series.visibleItems.map { it.contentId })

        val hindiDrama = SmartDiscoveryEngine.searchAndFilter(
            catalog,
            SearchFilterState(genre = "Drama", language = "Hindi"),
        )
        assertEquals(listOf("m1"), hindiDrama.visibleItems.map { it.contentId })

        val queryMatch = SmartDiscoveryEngine.searchAndFilter(catalog, SearchFilterState(query = "kindness"))
        assertEquals(listOf("m2"), queryMatch.visibleItems.map { it.contentId })
    }

    @Test
    fun suggestionsAndSimilar_useRealCatalogMetadataOnly() {
        val catalog = listOf(
            sampleItem("a", "Faith Road", genre = "Drama · Hope", language = "Hindi", cast = listOf("Aarav")),
            sampleItem("b", "Song of Hope", genre = "Hope", language = "Hindi", cast = listOf("Aarav")),
            sampleItem("c", "Worship Anthem", category = ContentCategory.MASIH_MUSIC, contentType = ContentType.MUSIC_VIDEO, genre = "Worship", language = "Tamil"),
        )

        val suggestions = SmartDiscoveryEngine.buildSuggestions("aar", catalog)
        assertTrue(suggestions.contains("Aarav"))

        val similar = SmartDiscoveryEngine.computeSimilar(catalog.first(), catalog)
        assertEquals(listOf("b"), similar.map { it.contentId })
        assertFalse(similar.any { it.contentId == "a" })
    }

    @Test
    fun recentSearches_persistPerProfile_andRemainIsolated() = runTest {
        val discoveryRepo = DiscoveryRepository(
            recentSearchDao = database.recentSearchDao(),
            reminderDao = database.comingSoonReminderDao(),
            clock = { fakeNow },
        )

        discoveryRepo.recordSearch("profile_1", "Bible Stories")
        discoveryRepo.recordSearch("profile_2", "Worship Songs")

        assertEquals(listOf("Bible Stories"), discoveryRepo.observeRecentSearches("profile_1").first())
        assertEquals(listOf("Worship Songs"), discoveryRepo.observeRecentSearches("profile_2").first())

        discoveryRepo.clearRecentSearches("profile_1")
        assertTrue(discoveryRepo.observeRecentSearches("profile_1").first().isEmpty())
        assertEquals(listOf("Worship Songs"), discoveryRepo.observeRecentSearches("profile_2").first())
    }

    @Test
    fun offlineDownloads_andProfileHistory_remainIntactWithoutModeFiltering() = runTest {
        userDataRepository.ensureDefaultProfile()
        val profileId = UserDataRepository.DEFAULT_PROFILE_ID

        val teenItem = sampleItem(
            id = "dl_teen",
            title = "Teen Feature",
            ageRating = "U/A 13+",
            isFamilyFriendly = true,
            isDownloadable = true,
            videoUrl = "https://cdn.example.com/teen.mp4",
        )
        val kidItem = sampleItem(
            id = "dl_kid",
            title = "Kids Cartoon",
            category = ContentCategory.ANIMATED_STORIES,
            contentType = ContentType.ANIMATED_STORY,
            ageRating = "U",
            isFamilyFriendly = true,
            isDownloadable = true,
            videoUrl = "https://cdn.example.com/kid.mp4",
        )

        downloadRepository.queueIfLicensed(teenItem, profileId).getOrThrow()
        downloadRepository.queueIfLicensed(kidItem, profileId).getOrThrow()

        database.downloadDao().updateTransferForAllOwners("dl_teen", DownloadStatus.COMPLETED.raw, 50_000L, 50_000L, true, "/cache/teen", null, fakeNow)
        database.downloadDao().updateTransferForAllOwners("dl_kid", DownloadStatus.COMPLETED.raw, 30_000L, 30_000L, true, "/cache/kid", null, fakeNow)

        val allStored = downloadRepository.observeDownloadsForProfile(profileId).first()
        assertEquals(setOf("dl_teen", "dl_kid"), allStored.map { it.contentId }.toSet())

        userDataRepository.toggleMyList(teenItem, profileId)
        userDataRepository.saveWatchProgress(teenItem, 5_000L, 10_000L, profileId)
        assertTrue(userDataRepository.myListIds.first().contains("dl_teen"))
        assertEquals(1, userDataRepository.watchHistory.first().size)
    }

    @Test
    fun migration_7_to_8_preservesRows_andBackfillsKidsFlagStrictly() {
        val dbName = "migration_7_8_test.db"
        context.deleteDatabase(dbName)
        val helperConfig = SupportSQLiteOpenHelper.Configuration.builder(context)
            .name(dbName)
            .callback(object : SupportSQLiteOpenHelper.Callback(7) {
                override fun onCreate(db: SupportSQLiteDatabase) {
                    db.execSQL(
                        """
                        CREATE TABLE `local_catalog_cache` (
                            `contentId` TEXT NOT NULL PRIMARY KEY,
                            `title` TEXT NOT NULL,
                            `description` TEXT NOT NULL,
                            `categoryId` TEXT NOT NULL,
                            `contentType` TEXT NOT NULL,
                            `language` TEXT NOT NULL,
                            `genre` TEXT NOT NULL,
                            `ageRating` TEXT NOT NULL,
                            `artistOrCreator` TEXT NOT NULL,
                            `releaseYear` INTEGER NOT NULL,
                            `durationSeconds` INTEGER NOT NULL,
                            `seasonNumber` INTEGER,
                            `episodeNumber` INTEGER,
                            `seriesId` TEXT,
                            `collectionTagsCsv` TEXT NOT NULL,
                            `isFeatured` INTEGER NOT NULL,
                            `isTrending` INTEGER NOT NULL,
                            `isUpcoming` INTEGER NOT NULL,
                            `isDownloadable` INTEGER NOT NULL,
                            `isFamilyFriendly` INTEGER NOT NULL,
                            `localBackdropKey` TEXT NOT NULL,
                            `createdAtMillis` INTEGER NOT NULL,
                            `introStartMs` INTEGER,
                            `introEndMs` INTEGER,
                            `recapStartMs` INTEGER,
                            `recapEndMs` INTEGER,
                            `castCsv` TEXT NOT NULL DEFAULT '',
                            `director` TEXT NOT NULL DEFAULT '',
                            `ratingScore` REAL,
                            `expectedReleaseDateMillis` INTEGER,
                            `trailerUrl` TEXT NOT NULL DEFAULT ''
                        )
                        """.trimIndent(),
                    )
                    db.execSQL(
                        """
                        CREATE TABLE `downloads` (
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
                    db.execSQL("INSERT INTO local_catalog_cache (contentId, title, description, categoryId, contentType, language, genre, ageRating, artistOrCreator, releaseYear, durationSeconds, collectionTagsCsv, isFeatured, isTrending, isUpcoming, isDownloadable, isFamilyFriendly, localBackdropKey, createdAtMillis) VALUES ('c_kid', 'Kid Film', '', '3d_animated_stories', 'animated_story', 'Hindi', 'Family', 'U', 'MS', 2026, 1000, '', 0, 0, 0, 1, 1, 'animation', 1)")
                    db.execSQL("INSERT INTO local_catalog_cache (contentId, title, description, categoryId, contentType, language, genre, ageRating, artistOrCreator, releaseYear, durationSeconds, collectionTagsCsv, isFeatured, isTrending, isUpcoming, isDownloadable, isFamilyFriendly, localBackdropKey, createdAtMillis) VALUES ('c_teen', 'Teen Film', '', 'christian_movies', 'movie', 'Hindi', 'Drama', 'U/A 13+', 'MS', 2026, 1000, '', 0, 0, 0, 1, 1, 'hero', 2)")
                    db.execSQL("INSERT INTO downloads (profileId, contentId, title, categoryId, posterUrl, streamUrl, bytesDownloaded, totalBytes, status, isRightsCleared, updatedAt) VALUES ('p1', 'c_kid', 'Kid Film', '3d_animated_stories', '', 'https://cdn.example.com/k.mp4', 100, 100, 'completed', 1, 1)")
                    db.execSQL("INSERT INTO downloads (profileId, contentId, title, categoryId, posterUrl, streamUrl, bytesDownloaded, totalBytes, status, isRightsCleared, updatedAt) VALUES ('p1', 'c_teen', 'Teen Film', 'christian_movies', '', 'https://cdn.example.com/t.mp4', 100, 100, 'completed', 1, 2)")
                }

                override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
            })
            .build()

        val v7Helper = FrameworkSQLiteOpenHelperFactory().create(helperConfig)
        val sqlDb = v7Helper.writableDatabase
        OttDatabase.MIGRATION_7_8.migrate(sqlDb)

        val c = sqlDb.query("SELECT contentId, isKidsEligible FROM downloads ORDER BY contentId ASC")
        val flags = mutableMapOf<String, Int>()
        while (c.moveToNext()) {
            flags[c.getString(0)] = c.getInt(1)
        }
        c.close()

        assertEquals(1, flags["c_kid"])
        assertEquals(0, flags["c_teen"])

        v7Helper.close()
        context.deleteDatabase(dbName)
    }

    private fun sampleItem(
        id: String,
        title: String,
        category: ContentCategory = ContentCategory.CHRISTIAN_MOVIES,
        contentType: ContentType = ContentType.MOVIE,
        genre: String = "Drama",
        language: String = "Hindi",
        ageRating: String = "U",
        isFamilyFriendly: Boolean = true,
        isKidsEligible: Boolean? = null,
        isFeatured: Boolean = false,
        isTrending: Boolean = false,
        isUpcoming: Boolean = false,
        isDownloadable: Boolean = false,
        videoUrl: String = "",
        ratingScore: Double? = null,
        cast: List<String> = emptyList(),
        createdAtMillis: Long = 0L,
    ) = CatalogItem(
        contentId = id,
        title = title,
        category = category,
        contentType = contentType,
        genre = genre,
        language = language,
        ageRating = ageRating,
        isFamilyFriendly = isFamilyFriendly,
        isKidsEligible = isKidsEligible,
        isFeatured = isFeatured,
        isTrending = isTrending,
        isUpcoming = isUpcoming,
        isDownloadable = isDownloadable,
        videoUrl = videoUrl,
        ratingScore = ratingScore,
        cast = cast,
        createdAtMillis = createdAtMillis,
    )

    @OptIn(UnstableApi::class)
    private object NoOpBridge : DownloadServiceBridge {
        override fun enqueue(
            contentId: String,
            streamUrl: String,
            mimeType: String?,
            streamKeys: List<StreamKey>,
            keySetId: ByteArray?,
        ) = Unit
        override fun pause(contentId: String) = Unit
        override fun resume(contentId: String) = Unit
        override fun remove(contentId: String) = Unit
        override fun updateWifiOnlyRequirement(wifiOnly: Boolean) = Unit
    }
}
