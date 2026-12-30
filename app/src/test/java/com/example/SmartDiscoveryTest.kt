package com.example

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.OttDatabase
import com.example.data.repository.DiscoveryRepository
import com.example.data.repository.UserDataRepository
import com.example.domain.model.CatalogItem
import com.example.domain.model.ContentCategory
import com.example.domain.model.ContentType
import com.example.domain.model.ContinueWatchingEntry
import com.example.domain.model.MediaTypeFilter
import com.example.domain.model.ProfileOperationResult
import com.example.domain.model.SearchFilterState
import com.example.domain.model.SmartDiscoveryEngine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SmartDiscoveryTest {

    private lateinit var context: Context
    private lateinit var database: OttDatabase
    private lateinit var discoveryRepository: DiscoveryRepository
    private lateinit var userDataRepository: UserDataRepository

    private val scheduledReminders = mutableListOf<Triple<String, String, Long>>()
    private val cancelledReminders = mutableListOf<String>()
    private var fakeNow = 1_760_000_000_000L

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        database = Room.inMemoryDatabaseBuilder(context, OttDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        scheduledReminders.clear()
        cancelledReminders.clear()
        fakeNow = 1_760_000_000_000L

        discoveryRepository = DiscoveryRepository(
            recentSearchDao = database.recentSearchDao(),
            reminderDao = database.comingSoonReminderDao(),
            onScheduleReminder = { id, title, at -> scheduledReminders += Triple(id, title, at) },
            onCancelReminder = { id -> cancelledReminders += id },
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
    fun homeDiscovery_hidesTopRatedWithoutRealRatings_andShowsWhenBackendProvidesScore() {
        val unratedCatalog = listOf(
            sampleItem("m1", "Grace Dawn", genre = "Drama", language = "Hindi", isTrending = true),
            sampleItem("m2", "Faith Road", genre = "Action", language = "Punjabi", isFeatured = true),
        )
        val unratedSections = SmartDiscoveryEngine.buildHomeDiscovery(
            items = unratedCatalog,
            myListIds = emptySet(),
            watchHistory = emptyList(),
            continueWatching = emptyList(),
        )
        assertTrue("Top Rated must remain empty without real ratings", unratedSections.topRated.isEmpty())
        assertEquals(listOf("m1"), unratedSections.trendingNow.map { it.contentId })

        val ratedCatalog = listOf(
            sampleItem("m1", "Grace Dawn", ratingScore = 7.4),
            sampleItem("m2", "Faith Road", ratingScore = 9.1),
            sampleItem("m3", "Unrated Film", ratingScore = null),
            sampleItem("m4", "Invalid Score", ratingScore = 0.0),
        )
        val ratedSections = SmartDiscoveryEngine.buildHomeDiscovery(
            items = ratedCatalog,
            myListIds = emptySet(),
            watchHistory = emptyList(),
            continueWatching = emptyList(),
        )
        assertEquals(listOf("m2", "m1"), ratedSections.topRated.map { it.contentId })
    }

    @Test
    fun homeDiscovery_hidesEmptySections_andOrdersUpcomingByRealReleaseDate() {
        val catalog = listOf(
            sampleItem("up_no_date", "TBA Special", isUpcoming = true, expectedReleaseDateMillis = null),
            sampleItem("up_later", "Later Release", isUpcoming = true, expectedReleaseDateMillis = fakeNow + 10_000_000L),
            sampleItem("up_sooner", "Sooner Release", isUpcoming = true, expectedReleaseDateMillis = fakeNow + 2_000_000L),
            sampleItem("mv1", "Only Movie", category = ContentCategory.CHRISTIAN_MOVIES, contentType = ContentType.MOVIE, isFeatured = true),
        )
        val sections = SmartDiscoveryEngine.buildHomeDiscovery(
            items = catalog,
            myListIds = emptySet(),
            watchHistory = emptyList(),
            continueWatching = emptyList(),
        )
        assertEquals(listOf("up_sooner", "up_later", "up_no_date"), sections.comingSoon.map { it.contentId })
        assertTrue(sections.popularSeries.isEmpty())
        assertTrue(sections.newEpisodes.isEmpty())
        assertTrue(sections.trendingNow.isEmpty())
        assertEquals(listOf("mv1"), sections.popularMovies.map { it.contentId })
    }

    @Test
    fun searchAndFilter_matchesTitleCastDirectorGenreLanguageYearAndRatings_withPagination() {
        val catalog = listOf(
            sampleItem(
                id = "c1",
                title = "Light Over Punjab",
                genre = "Drama · Family",
                language = "Punjabi",
                releaseYear = 2025,
                ageRating = "U/A 7+",
                director = "Arjun Gill",
                cast = listOf("Harpreet Kaur", "Rohan Verma"),
                category = ContentCategory.CHRISTIAN_MOVIES,
                contentType = ContentType.MOVIE,
            ),
            sampleItem(
                id = "c2",
                title = "Evening Psalms",
                genre = "Documentary",
                language = "Hindi",
                releaseYear = 2024,
                ageRating = "U",
                director = "Meera Joseph",
                cast = listOf("Daniel Thomas"),
                category = ContentCategory.AI_BIBLE_SERIES,
                contentType = ContentType.SERIES,
            ),
        ) + (1..15).map { idx ->
            sampleItem(
                id = "p$idx",
                title = "Hope Chapter $idx",
                genre = "Drama",
                language = "English",
                releaseYear = 2025,
                ageRating = "U",
                createdAtMillis = idx.toLong(),
            )
        }

        // Cast search
        val byActor = SmartDiscoveryEngine.searchAndFilter(catalog, SearchFilterState(query = "Harpreet"))
        assertEquals(listOf("c1"), byActor.visibleItems.map { it.contentId })

        // Director search
        val byDirector = SmartDiscoveryEngine.searchAndFilter(catalog, SearchFilterState(query = "Meera Joseph"))
        assertEquals(listOf("c2"), byDirector.visibleItems.map { it.contentId })

        // Multi-facet filter: Series + Hindi + 2024 + U
        val filtered = SmartDiscoveryEngine.searchAndFilter(
            catalog,
            SearchFilterState(
                mediaType = MediaTypeFilter.SERIES,
                language = "Hindi",
                genre = "Documentary",
                releaseYear = 2024,
                contentRating = "U",
            ),
        )
        assertEquals(listOf("c2"), filtered.visibleItems.map { it.contentId })

        // Pagination
        val page1 = SmartDiscoveryEngine.searchAndFilter(catalog, SearchFilterState(genre = "Drama"), page = 1, pageSize = 12)
        assertEquals(16, page1.totalCount)
        assertEquals(12, page1.visibleItems.size)
        assertTrue(page1.hasMore)

        val page2 = SmartDiscoveryEngine.searchAndFilter(catalog, SearchFilterState(genre = "Drama"), page = 2, pageSize = 12)
        assertEquals(16, page2.visibleItems.size)
        assertFalse(page2.hasMore)

        // No results
        val empty = SmartDiscoveryEngine.searchAndFilter(catalog, SearchFilterState(query = "NonexistentXYZ99"))
        assertTrue(empty.visibleItems.isEmpty())
        assertEquals(0, empty.totalCount)
    }

    @Test
    fun recommendations_areProfileIsolated_andFallbackHonestlyForNewProfile() {
        val catalog = listOf(
            sampleItem("punjabi_drama_1", "River of Peace", genre = "Drama", language = "Punjabi", isFeatured = true),
            sampleItem("punjabi_drama_2", "Harvest Song", genre = "Drama", language = "Punjabi"),
            sampleItem("hindi_action_1", "Courage Call", genre = "Action", language = "Hindi"),
            sampleItem("hindi_action_2", "Mountain Shield", genre = "Action", language = "Hindi"),
            sampleItem("eng_doc", "Old Scrolls", genre = "Documentary", language = "English"),
        )

        // New profile with zero activity -> honest general picks
        val newProfileRecs = SmartDiscoveryEngine.buildRecommendations(
            items = catalog,
            myListIds = emptySet(),
            watchHistory = emptyList(),
            continueWatching = emptyList(),
        )
        assertFalse(newProfileRecs.isPersonalized)
        assertTrue(newProfileRecs.basisSummary.contains("General", ignoreCase = true))

        // Profile A loves Punjabi Drama
        val recA = SmartDiscoveryEngine.buildRecommendations(
            items = catalog,
            myListIds = setOf("punjabi_drama_1"),
            watchHistory = listOf(
                ContinueWatchingEntry(
                    profileId = "profile_a",
                    contentId = "punjabi_drama_1",
                    seriesId = null,
                    title = "River of Peace",
                    category = ContentCategory.CHRISTIAN_MOVIES,
                    posterUrl = "",
                    thumbnailUrl = "",
                    positionMs = 1000L,
                    durationMs = 1000L,
                    lastWatchedAt = 1L,
                    completed = true,
                ),
            ),
            continueWatching = emptyList(),
        )
        assertTrue(recA.isPersonalized)
        assertEquals("punjabi_drama_2", recA.items.first().contentId)

        // Profile B watches Hindi Action — completely independent from Profile A
        val recB = SmartDiscoveryEngine.buildRecommendations(
            items = catalog,
            myListIds = emptySet(),
            watchHistory = emptyList(),
            continueWatching = listOf(
                ContinueWatchingEntry(
                    profileId = "profile_b",
                    contentId = "hindi_action_1",
                    seriesId = null,
                    title = "Courage Call",
                    category = ContentCategory.CHRISTIAN_MOVIES,
                    posterUrl = "",
                    thumbnailUrl = "",
                    positionMs = 400L,
                    durationMs = 1000L,
                    lastWatchedAt = 2L,
                    completed = false,
                ),
            ),
        )
        assertTrue(recB.isPersonalized)
        assertEquals("hindi_action_2", recB.items.first().contentId)
    }

    @Test
    fun computeSimilar_excludesSelf_andRanksSharedMetadataHigher() {
        val target = sampleItem(
            id = "target",
            title = "Hope in Action",
            genre = "Action · Drama",
            language = "Hindi",
            director = "Raj Kapoor",
            cast = listOf("Actor One", "Actor Two"),
        )
        val bestMatch = sampleItem(
            id = "best",
            title = "Second Dawn",
            genre = "Action · Drama",
            language = "Hindi",
            director = "Raj Kapoor",
            cast = listOf("Actor One"),
        )
        val partialMatch = sampleItem(
            id = "partial",
            title = "City Rain",
            genre = "Drama",
            language = "English",
        )
        val unrelated = sampleItem(
            id = "unrelated",
            title = "Deep Space Tunes",
            genre = "Music",
            language = "French",
            category = ContentCategory.MASIH_MUSIC,
            contentType = ContentType.SONG,
        )

        val similar = SmartDiscoveryEngine.computeSimilar(target, listOf(target, unrelated, partialMatch, bestMatch))
        assertFalse("Current item must never appear in More Like This", similar.any { it.contentId == "target" })
        assertEquals(listOf("best", "partial"), similar.map { it.contentId })
    }

    @Test
    fun trailerFlag_neverSubstitutesMainVideoUrl() {
        val movieOnly = sampleItem(
            id = "m_no_trailer",
            title = "Full Feature Only",
            videoUrl = "https://cdn.example.com/movies/full.mp4",
            trailerUrl = "",
        )
        assertTrue(movieOnly.hasValidStream)
        assertFalse("Missing trailerUrl must never fall back to videoUrl", movieOnly.hasValidTrailer)

        val withTrailer = movieOnly.copy(trailerUrl = "https://cdn.example.com/trailers/teaser.mp4")
        assertTrue(withTrailer.hasValidTrailer)
    }

    @Test
    fun recentSearches_areTrimmed_removable_andClearableForSingleProfile() = runTest {
        userDataRepository.ensureDefaultProfile()
        val profileId = UserDataRepository.DEFAULT_PROFILE_ID

        discoveryRepository.recordSearch(profileId, "Hindi Drama")
        fakeNow += 10
        discoveryRepository.recordSearch(profileId, "Bible Stories")
        fakeNow += 10

        assertEquals(listOf("Bible Stories", "Hindi Drama"), discoveryRepository.observeRecentSearches(profileId).first())

        // Trim check (> MAX_RECENT_SEARCHES)
        repeat(15) { i ->
            fakeNow += 10
            discoveryRepository.recordSearch(profileId, "Query $i")
        }
        val list = discoveryRepository.observeRecentSearches(profileId).first()
        assertEquals(DiscoveryRepository.MAX_RECENT_SEARCHES, list.size)
        assertEquals("Query 14", list.first())

        // Single remove
        discoveryRepository.removeRecentSearch(profileId, "Query 14")
        assertFalse(discoveryRepository.observeRecentSearches(profileId).first().contains("Query 14"))

        // Clear all
        discoveryRepository.clearRecentSearches(profileId)
        assertTrue(discoveryRepository.observeRecentSearches(profileId).first().isEmpty())
    }

    @Test
    fun comingSoonReminders_persistForSingleProfile_andScheduleOnlyWithFutureReleaseDate() = runTest {
        userDataRepository.ensureDefaultProfile()
        val profileId = UserDataRepository.DEFAULT_PROFILE_ID

        val undatedUpcoming = sampleItem("up_tba", "TBA Film", isUpcoming = true, expectedReleaseDateMillis = null)
        val futureReleaseAt = fakeNow + 86_400_000L
        val datedUpcoming = sampleItem("up_dated", "Christmas Premiere", isUpcoming = true, expectedReleaseDateMillis = futureReleaseAt)

        // Undated saves locally without scheduling notification
        val (saved1, scheduled1) = discoveryRepository.toggleComingSoonReminder(profileId, undatedUpcoming)
        assertTrue(saved1)
        assertFalse(scheduled1)
        assertTrue(scheduledReminders.isEmpty())

        // Dated future title schedules notification
        val (saved2, scheduled2) = discoveryRepository.toggleComingSoonReminder(profileId, datedUpcoming)
        assertTrue(saved2)
        assertTrue(scheduled2)
        assertEquals(1, scheduledReminders.size)
        assertEquals("up_dated", scheduledReminders.first().first)
        assertEquals(futureReleaseAt, scheduledReminders.first().third)

        assertEquals(setOf("up_tba", "up_dated"), discoveryRepository.observeReminderIds(profileId).first())

        // Toggling off removes reminder and cancels notification
        val (stillSaved, stillScheduled) = discoveryRepository.toggleComingSoonReminder(profileId, datedUpcoming)
        assertFalse(stillSaved)
        assertFalse(stillScheduled)
        assertEquals(listOf("up_dated"), cancelledReminders)
        assertEquals(setOf("up_tba"), discoveryRepository.observeReminderIds(profileId).first())
    }

    @Test
    fun migration_6_to_7_preservesCatalogRows_andCreatesDiscoveryTables() {
        val dbName = "migration_6_7_test.db"
        context.deleteDatabase(dbName)
        val helperConfig = SupportSQLiteOpenHelper.Configuration.builder(context)
            .name(dbName)
            .callback(object : SupportSQLiteOpenHelper.Callback(6) {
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
                            `recapEndMs` INTEGER
                        )
                        """.trimIndent(),
                    )
                    db.execSQL(
                        """
                        INSERT INTO `local_catalog_cache` VALUES (
                            'cat_1', 'Saved Movie', 'Desc', 'christian_movies', 'movie',
                            'Hindi', 'Drama', 'U', 'MS Masih', 2024, 3600,
                            NULL, NULL, NULL, 'featured', 1, 0, 0, 0, 1,
                            'backdrop_1', 1000, NULL, NULL, NULL, NULL
                        )
                        """.trimIndent(),
                    )
                }

                override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
            })
            .build()

        val v6Helper = FrameworkSQLiteOpenHelperFactory().create(helperConfig)
        val sqlDb = v6Helper.writableDatabase
        OttDatabase.MIGRATION_6_7.migrate(sqlDb)

        // Verify original row preserved with safe empty/null defaults for new columns
        val cursor = sqlDb.query("SELECT contentId, title, castCsv, director, ratingScore, expectedReleaseDateMillis, trailerUrl FROM local_catalog_cache WHERE contentId = 'cat_1'")
        assertTrue(cursor.moveToFirst())
        assertEquals("Saved Movie", cursor.getString(1))
        assertEquals("", cursor.getString(2))
        assertEquals("", cursor.getString(3))
        assertTrue(cursor.isNull(4))
        assertTrue(cursor.isNull(5))
        assertEquals("", cursor.getString(6))
        cursor.close()

        // Verify new discovery tables exist and accept writes
        sqlDb.execSQL("INSERT INTO recent_searches VALUES ('p1', 'hindi', 'Hindi', 1234)")
        sqlDb.execSQL("INSERT INTO coming_soon_reminders VALUES ('p1', 'up_1', 'Upcoming', NULL, 1234)")
        val rsCursor = sqlDb.query("SELECT displayQuery FROM recent_searches WHERE profileId = 'p1'")
        assertTrue(rsCursor.moveToFirst())
        assertEquals("Hindi", rsCursor.getString(0))
        rsCursor.close()

        val remCursor = sqlDb.query("SELECT title FROM coming_soon_reminders WHERE profileId = 'p1'")
        assertTrue(remCursor.moveToFirst())
        assertEquals("Upcoming", remCursor.getString(0))
        remCursor.close()

        v6Helper.close()
        context.deleteDatabase(dbName)
    }

    private fun sampleItem(
        id: String,
        title: String,
        category: ContentCategory = ContentCategory.CHRISTIAN_MOVIES,
        contentType: ContentType = ContentType.MOVIE,
        genre: String = "Drama",
        language: String = "Hindi",
        releaseYear: Int = 2025,
        ageRating: String = "U",
        director: String = "",
        cast: List<String> = emptyList(),
        ratingScore: Double? = null,
        expectedReleaseDateMillis: Long? = null,
        isFeatured: Boolean = false,
        isTrending: Boolean = false,
        isUpcoming: Boolean = false,
        videoUrl: String = "",
        trailerUrl: String = "",
        createdAtMillis: Long = 100L,
    ) = CatalogItem(
        contentId = id,
        title = title,
        category = category,
        contentType = contentType,
        genre = genre,
        language = language,
        releaseYear = releaseYear,
        ageRating = ageRating,
        director = director,
        cast = cast,
        ratingScore = ratingScore,
        expectedReleaseDateMillis = expectedReleaseDateMillis,
        isFeatured = isFeatured,
        isTrending = isTrending,
        isUpcoming = isUpcoming,
        videoUrl = videoUrl,
        trailerUrl = trailerUrl,
        createdAtMillis = createdAtMillis,
    )
}
