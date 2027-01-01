package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.AppPreferences
import com.example.data.remote.CatalogSyncPolicy
import com.example.data.remote.CatalogSyncPolicy.toLocalEntity
import com.example.data.remote.FirestoreOperationType
import com.example.data.remote.handleFirestoreError
import com.example.domain.model.CatalogItem
import com.example.domain.model.ContentCategory
import com.example.domain.model.ContentType
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class CatalogSyncPolicyTest {

    @Test
    fun shouldSync_respectsInitialFetchTtlForceAndClockRollback() {
        val ttl = CatalogSyncPolicy.DEFAULT_SYNC_TTL_MILLIS
        val start = 1_760_000_000_000L

        assertTrue(CatalogSyncPolicy.shouldSync(lastSyncMillis = 0L, nowMillis = start))
        assertFalse(CatalogSyncPolicy.shouldSync(lastSyncMillis = start, nowMillis = start + ttl - 1L))
        assertTrue(CatalogSyncPolicy.shouldSync(lastSyncMillis = start, nowMillis = start + ttl))
        assertTrue(CatalogSyncPolicy.shouldSync(lastSyncMillis = start, nowMillis = start + 10L, force = true))
        assertTrue(CatalogSyncPolicy.shouldSync(lastSyncMillis = start, nowMillis = start - 5_000L))
    }

    @Test
    fun computeNextWatermark_isMonotonicAndHandlesEmptyResults() {
        val items = listOf(
            CatalogItem(contentId = "a", title = "A", updatedAtMillis = 1_000L),
            CatalogItem(contentId = "b", title = "B", updatedAtMillis = 5_000L),
        )
        assertEquals(5_000L, CatalogSyncPolicy.computeNextWatermark(items, previousWatermarkMillis = 2_000L))
        assertEquals(9_000L, CatalogSyncPolicy.computeNextWatermark(items, previousWatermarkMillis = 9_000L))
        assertEquals(3_000L, CatalogSyncPolicy.computeNextWatermark(emptyList(), previousWatermarkMillis = 3_000L))
        assertEquals(0L, CatalogSyncPolicy.computeNextWatermark(emptyList(), previousWatermarkMillis = -10L))
    }

    @Test
    fun toLocalEntity_preservesEpisodeMetadataTagsCastAndKidsFlag() {
        val episode = CatalogItem(
            contentId = "ep_cof_s1e2",
            title = "Episode 2",
            description = "Synopsis",
            category = ContentCategory.AI_BIBLE_SERIES,
            contentType = ContentType.EPISODE,
            language = "Hindi",
            genre = "Series",
            ageRating = "U",
            artistOrCreator = "MS Masih Productions",
            releaseYear = 2026,
            durationSeconds = 1_800L,
            seasonNumber = 1,
            episodeNumber = 2,
            seriesId = "series_cof",
            collectionTags = setOf("home", "featured"),
            isFeatured = true,
            isTrending = true,
            isUpcoming = false,
            isDownloadable = true,
            isFamilyFriendly = true,
            createdAtMillis = 1_000L,
            updatedAtMillis = 4_000L,
            introStartMs = 5_000L,
            introEndMs = 35_000L,
            recapStartMs = 0L,
            recapEndMs = 5_000L,
            cast = listOf("Actor A", "Actor B"),
            director = "Director X",
            ratingScore = 9.0,
            expectedReleaseDateMillis = 9_999L,
            trailerUrl = "https://media.example.com/trailer.mp4",
            isKidsEligible = true,
        )

        val entity = episode.toLocalEntity()
        assertEquals("ep_cof_s1e2", entity.contentId)
        assertEquals("ai_bible_series", entity.categoryId)
        assertEquals("episode", entity.contentType)
        assertEquals("series_cof", entity.seriesId)
        assertEquals(1, entity.seasonNumber)
        assertEquals(2, entity.episodeNumber)
        assertEquals(4_000L, entity.createdAtMillis)
        assertEquals("ai_bible_series", entity.localBackdropKey)
        assertEquals("home,featured", entity.collectionTagsCsv)
        assertEquals("Actor A,Actor B", entity.castCsv)
        assertEquals(true, entity.isKidsEligible)
        assertEquals("https://media.example.com/trailer.mp4", entity.trailerUrl)
    }

    @Test
    fun appPreferences_persistsAndClampsLastCatalogSyncMillis() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = AppPreferences(context)
        assertEquals(0L, prefs.getLastCatalogSyncMillis())

        prefs.setLastCatalogSyncMillis(1_766_900_000_000L)
        assertEquals(1_766_900_000_000L, prefs.getLastCatalogSyncMillis())

        prefs.setLastCatalogSyncMillis(-50L)
        assertEquals(0L, prefs.getLastCatalogSyncMillis())
    }

    @Test
    fun handleFirestoreError_returnsStructuredJsonSafelyWhenUnauthenticated() {
        val raw = handleFirestoreError(
            exception = IllegalStateException("Simulated offline error"),
            operationType = FirestoreOperationType.LIST,
            path = "content",
        )
        val json = JSONObject(raw)
        assertEquals("Simulated offline error", json.getString("error"))
        assertEquals("list", json.getString("operationType"))
        assertEquals("content", json.getString("path"))
        assertTrue(json.has("authInfo"))
        val authInfo = json.getJSONObject("authInfo")
        assertFalse(authInfo.getBoolean("isAuthenticated"))
        assertFalse(authInfo.has("userId"))
        assertFalse(authInfo.has("email"))
        assertFalse(authInfo.has("displayName"))
    }
}
