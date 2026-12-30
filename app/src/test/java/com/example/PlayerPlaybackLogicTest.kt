package com.example

import com.example.domain.model.CatalogItem
import com.example.domain.model.ContentCategory
import com.example.domain.model.ContentType
import com.example.ui.player.EndPlaybackUiState
import com.example.ui.player.PlayerPlaybackLogic
import com.example.ui.player.SkipSegmentType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PlayerPlaybackLogicTest {

    private val seriesWrapper = CatalogItem(
        contentId = "series_wrapper",
        title = "Chronicles of Faith",
        category = ContentCategory.AI_BIBLE_SERIES,
        contentType = ContentType.SERIES,
        seriesId = "series_cof",
        seasonNumber = 1,
        episodeNumber = 1,
    )

    private val ep1 = CatalogItem(
        contentId = "ep_s1e1",
        title = "The Burning Lantern",
        category = ContentCategory.AI_BIBLE_SERIES,
        contentType = ContentType.EPISODE,
        seriesId = "series_cof",
        seasonNumber = 1,
        episodeNumber = 1,
        durationSeconds = 1800L,
        isLocalPreview = true,
        introStartMs = 5_000L,
        introEndMs = 45_000L,
    )

    private val ep2 = CatalogItem(
        contentId = "ep_s1e2",
        title = "Crossing the Valley",
        category = ContentCategory.AI_BIBLE_SERIES,
        contentType = ContentType.EPISODE,
        seriesId = "series_cof",
        seasonNumber = 1,
        episodeNumber = 2,
        durationSeconds = 1800L,
        isLocalPreview = false,
        recapStartMs = 0L,
        recapEndMs = 25_000L,
        introStartMs = 25_000L,
        introEndMs = 65_000L,
    )

    private val ep3 = CatalogItem(
        contentId = "ep_s2e1",
        title = "Promise at Sunrise",
        category = ContentCategory.AI_BIBLE_SERIES,
        contentType = ContentType.EPISODE,
        seriesId = "series_cof",
        seasonNumber = 2,
        episodeNumber = 1,
        durationSeconds = 1800L,
        recapStartMs = 0L,
        recapEndMs = 30_000L,
        introStartMs = 20_000L,
        introEndMs = 60_000L,
    )

    private val movie = CatalogItem(
        contentId = "movie_1",
        title = "Light of Dawn",
        category = ContentCategory.CHRISTIAN_MOVIES,
        contentType = ContentType.MOVIE,
        durationSeconds = 5400L,
        // Even if backend mistakenly sent timestamps on a movie, Skip UI must stay hidden
        introStartMs = 5_000L,
        introEndMs = 45_000L,
        recapStartMs = 0L,
        recapEndMs = 20_000L,
    )

    @Test
    fun skipIntro_showsOnlyInsideConfiguredHalfOpenRange() {
        assertNull(PlayerPlaybackLogic.resolveActiveSkipSegment(ep1, 4_999L, false, false, false))
        val active = PlayerPlaybackLogic.resolveActiveSkipSegment(ep1, 5_000L, false, false, false)
        assertNotNull(active)
        assertEquals(SkipSegmentType.INTRO, active!!.type)
        assertEquals(45_000L, active.targetEndMs)
        assertTrue(active.isPreviewSegment)
        assertNotNull(PlayerPlaybackLogic.resolveActiveSkipSegment(ep1, 44_999L, false, false, false))
        // Immediately hidden once targetEndMs is reached
        assertNull(PlayerPlaybackLogic.resolveActiveSkipSegment(ep1, 45_000L, false, false, false))
    }

    @Test
    fun skipRecap_transitionsToIntroAndPrioritizesRecapOnOverlap() {
        val recap = PlayerPlaybackLogic.resolveActiveSkipSegment(ep2, 10_000L, false, false, false)
        assertEquals(SkipSegmentType.RECAP, recap?.type)
        assertEquals(25_000L, recap?.targetEndMs)
        assertFalse(recap?.isPreviewSegment ?: true)

        val intro = PlayerPlaybackLogic.resolveActiveSkipSegment(ep2, 25_000L, false, false, false)
        assertEquals(SkipSegmentType.INTRO, intro?.type)
        assertEquals(65_000L, intro?.targetEndMs)

        // Overlapping range on ep3 (recap 0..30s, intro 20..60s) chooses Recap first
        val overlap = PlayerPlaybackLogic.resolveActiveSkipSegment(ep3, 25_000L, false, false, false)
        assertEquals(SkipSegmentType.RECAP, overlap?.type)
        assertEquals(30_000L, overlap?.targetEndMs)
    }

    @Test
    fun skipSegments_hiddenForMoviesTrailersCompletedAndPip() {
        assertNull(PlayerPlaybackLogic.resolveActiveSkipSegment(movie, 10_000L, false, false, false))
        assertNull(PlayerPlaybackLogic.resolveActiveSkipSegment(ep1, 10_000L, isTrailer = true, false, false))
        assertNull(PlayerPlaybackLogic.resolveActiveSkipSegment(ep1, 10_000L, false, isCompleted = true, false))
        assertNull(PlayerPlaybackLogic.resolveActiveSkipSegment(ep1, 10_000L, false, false, isInPipMode = true))

        val invalidEp = ep1.copy(introStartMs = 40_000L, introEndMs = 10_000L)
        assertNull(PlayerPlaybackLogic.resolveActiveSkipSegment(invalidEp, 20_000L, false, false, false))
    }

    @Test
    fun resumeAndCompletionGuards_workAccurately() {
        assertFalse(PlayerPlaybackLogic.shouldOfferResume(0L, 100_000L, completed = false))
        assertFalse(PlayerPlaybackLogic.shouldOfferResume(1_000L, 100_000L, completed = false))
        assertTrue(PlayerPlaybackLogic.shouldOfferResume(25_000L, 100_000L, completed = false))
        assertFalse(PlayerPlaybackLogic.shouldOfferResume(25_000L, 100_000L, completed = true))
        assertTrue(PlayerPlaybackLogic.isPlaybackCompleted(92_000L, 100_000L))
        assertFalse(PlayerPlaybackLogic.shouldOfferResume(92_000L, 100_000L, completed = false))
    }

    @Test
    fun episodeNavigation_ordersAcrossSeasonsDeduplicatesWrapperAndHidesEdges() {
        val unsorted = listOf(ep3, seriesWrapper, ep2, movie, ep1)
        val ordered = PlayerPlaybackLogic.orderSeriesEpisodes(unsorted, "series_cof")
        assertEquals(listOf("ep_s1e1", "ep_s1e2", "ep_s2e1"), ordered.map { it.contentId })
        assertEquals("ep_s1e1", PlayerPlaybackLogic.resolveInitialEpisode(unsorted, seriesWrapper).contentId)

        val navFirst = PlayerPlaybackLogic.resolveEpisodeNavigation(unsorted, ep1, isTrailer = false)
        assertNull(navFirst.previous)
        assertEquals("ep_s1e2", navFirst.next?.contentId)

        val navMiddle = PlayerPlaybackLogic.resolveEpisodeNavigation(unsorted, ep2, isTrailer = false)
        assertEquals("ep_s1e1", navMiddle.previous?.contentId)
        assertEquals("ep_s2e1", navMiddle.next?.contentId)

        val navLast = PlayerPlaybackLogic.resolveEpisodeNavigation(unsorted, ep3, isTrailer = false)
        assertEquals("ep_s1e2", navLast.previous?.contentId)
        assertNull(navLast.next)

        val navMovie = PlayerPlaybackLogic.resolveEpisodeNavigation(unsorted, movie, isTrailer = false)
        assertNull(navMovie.previous)
        assertNull(navMovie.next)

        val navTrailer = PlayerPlaybackLogic.resolveEpisodeNavigation(unsorted, ep2, isTrailer = true)
        assertNull(navTrailer.previous)
        assertNull(navTrailer.next)
    }

    @Test
    fun autoplayCountdownState_respectsToggleCancelAndBoundaries() {
        assertEquals(
            EndPlaybackUiState.COUNTDOWN,
            PlayerPlaybackLogic.resolveEndPlaybackState(true, ep2, autoplayEnabled = true, countdownCancelled = false, isInPipMode = false),
        )
        assertEquals(
            EndPlaybackUiState.COMPLETED,
            PlayerPlaybackLogic.resolveEndPlaybackState(true, ep2, autoplayEnabled = false, countdownCancelled = false, isInPipMode = false),
        )
        assertEquals(
            EndPlaybackUiState.COMPLETED,
            PlayerPlaybackLogic.resolveEndPlaybackState(true, ep2, autoplayEnabled = true, countdownCancelled = true, isInPipMode = false),
        )
        assertEquals(
            EndPlaybackUiState.COMPLETED,
            PlayerPlaybackLogic.resolveEndPlaybackState(true, nextEpisode = null, autoplayEnabled = true, countdownCancelled = false, isInPipMode = false),
        )
        assertEquals(
            EndPlaybackUiState.HIDDEN,
            PlayerPlaybackLogic.resolveEndPlaybackState(false, ep2, autoplayEnabled = true, countdownCancelled = false, isInPipMode = false),
        )
        assertEquals(
            EndPlaybackUiState.HIDDEN,
            PlayerPlaybackLogic.resolveEndPlaybackState(true, ep2, autoplayEnabled = true, countdownCancelled = false, isInPipMode = true),
        )
    }
}
