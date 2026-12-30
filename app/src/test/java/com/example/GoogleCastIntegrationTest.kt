package com.example

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import com.example.data.cast.GoogleCastController
import com.example.domain.model.CastAvailabilityState
import com.example.domain.model.CastEligibilityPolicy
import com.example.domain.model.CastEligibilityResult
import com.example.domain.model.CastSessionHandoffPolicy
import com.example.domain.model.CatalogItem
import com.example.domain.model.ContentCategory
import com.example.domain.model.ContentType
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class GoogleCastIntegrationTest {

    private fun sampleMovie(
        videoUrl: String = "https://cdn.example.com/movies/grace.m3u8",
        trailerUrl: String = "https://cdn.example.com/trailers/grace.mp4",
        isLocalPreview: Boolean = false,
        thumbnailUrl: String = "https://cdn.example.com/art/grace-wide.jpg",
    ) = CatalogItem(
        contentId = "movie_grace_1",
        title = "Grace Unbroken",
        description = "An inspiring drama.",
        category = ContentCategory.CHRISTIAN_MOVIES,
        contentType = ContentType.MOVIE,
        posterUrl = "https://cdn.example.com/art/grace-poster.jpg",
        thumbnailUrl = thumbnailUrl,
        videoUrl = videoUrl,
        trailerUrl = trailerUrl,
        genre = "Drama",
        durationSeconds = 5400L,
        isLocalPreview = isLocalPreview,
    )

    @Test
    fun eligibilityAllowsAuthorizedOnlineHttpsHlsStream() {
        val movie = sampleMovie()
        val result = CastEligibilityPolicy.evaluate(
            item = movie,
            activeMediaUrl = movie.playableUrl,
            isTrailer = false,
            isPreviewMode = false,
            offlineMode = false,
            isUsingVerifiedOffline = false,
            isDrmProtected = false,
            isDrmBlocked = false,
        )
        assertTrue(result is CastEligibilityResult.Eligible)
        assertEquals(movie.videoUrl, (result as CastEligibilityResult.Eligible).remoteStreamUrl)
    }

    @Test
    fun eligibilityBlocksLocalPreviewAndOfflineAndDrmAndPrivateUrls() {
        val preview = sampleMovie(videoUrl = "", isLocalPreview = true)
        assertFalse(
            CastEligibilityPolicy.evaluate(
                item = preview,
                activeMediaUrl = "",
                isTrailer = false,
                isPreviewMode = true,
                offlineMode = false,
                isUsingVerifiedOffline = false,
                isDrmProtected = false,
                isDrmBlocked = false,
            ).isEligible,
        )

        val movie = sampleMovie()
        assertFalse(
            CastEligibilityPolicy.evaluate(
                item = movie,
                activeMediaUrl = movie.playableUrl,
                isTrailer = false,
                isPreviewMode = false,
                offlineMode = true,
                isUsingVerifiedOffline = false,
                isDrmProtected = false,
                isDrmBlocked = false,
            ).isEligible,
        )

        assertFalse(
            CastEligibilityPolicy.evaluate(
                item = movie,
                activeMediaUrl = movie.playableUrl,
                isTrailer = false,
                isPreviewMode = false,
                offlineMode = false,
                isUsingVerifiedOffline = false,
                isDrmProtected = true,
                isDrmBlocked = false,
            ).isEligible,
        )

        val localOnlyMovie = sampleMovie(videoUrl = "file:///data/user/0/com.example/files/downloads/vid.mp4")
        assertFalse(
            CastEligibilityPolicy.evaluate(
                item = localOnlyMovie,
                activeMediaUrl = localOnlyMovie.videoUrl,
                isTrailer = false,
                isPreviewMode = false,
                offlineMode = false,
                isUsingVerifiedOffline = true,
                isDrmProtected = false,
                isDrmBlocked = false,
            ).isEligible,
        )

        val credentialUrlMovie = sampleMovie(videoUrl = "https://user:secret@cdn.example.com/private.m3u8")
        assertFalse(
            CastEligibilityPolicy.evaluate(
                item = credentialUrlMovie,
                activeMediaUrl = credentialUrlMovie.videoUrl,
                isTrailer = false,
                isPreviewMode = false,
                offlineMode = false,
                isUsingVerifiedOffline = false,
                isDrmProtected = false,
                isDrmBlocked = false,
            ).isEligible,
        )
    }

    @Test
    fun eligibilityUsesAuthorizedRemoteUrlWhenOnlineEvenIfDownloadedLocally() {
        val movie = sampleMovie(videoUrl = "https://cdn.example.com/movies/grace.mpd")
        val result = CastEligibilityPolicy.evaluate(
            item = movie,
            activeMediaUrl = "file:///data/private/offline.mp4",
            isTrailer = false,
            isPreviewMode = false,
            offlineMode = false,
            isUsingVerifiedOffline = true,
            isDrmProtected = false,
            isDrmBlocked = false,
        )
        assertTrue(result is CastEligibilityResult.Eligible)
        assertEquals(movie.videoUrl, (result as CastEligibilityResult.Eligible).remoteStreamUrl)
    }

    @Test
    fun handoffPolicyResolvesMimeTypesAndClampsPositionsAndSanitizesErrors() {
        assertEquals("application/x-mpegURL", CastSessionHandoffPolicy.resolveMimeType("https://cdn.example.com/live/master.m3u8?exp=123"))
        assertEquals("application/dash+xml", CastSessionHandoffPolicy.resolveMimeType("https://cdn.example.com/movie/manifest.mpd"))
        assertEquals("video/mp4", CastSessionHandoffPolicy.resolveMimeType("https://cdn.example.com/movie/file.mp4"))
        assertEquals("application/x-mpegURL", CastSessionHandoffPolicy.resolveMimeType("https://cdn.example.com/stream", "application/x-mpegURL"))

        assertEquals(0L, CastSessionHandoffPolicy.clampPositionMs(-5_000L, 120_000L))
        assertEquals(120_000L, CastSessionHandoffPolicy.clampPositionMs(250_000L, 120_000L))
        assertEquals(110_000L, CastSessionHandoffPolicy.seekBy(100_000L, CastSessionHandoffPolicy.SEEK_INCREMENT_MS, 120_000L))
        assertEquals(0L, CastSessionHandoffPolicy.seekBy(4_000L, -CastSessionHandoffPolicy.SEEK_INCREMENT_MS, 120_000L))

        val scrubbed = CastSessionHandoffPolicy.sanitizeErrorMessage(
            "Failed loading https://private.example.com/stream?token=supersecretvalue123",
        )
        assertFalse(scrubbed.contains("supersecretvalue123"))
        assertFalse(scrubbed.contains("private.example.com"))
    }

    @Test
    fun buildPayloadTransfersMetadataArtworkAndClampedStartPosition() {
        val episode = sampleMovie().copy(
            contentId = "ep_1_2",
            title = "The Calling",
            contentType = ContentType.EPISODE,
            seriesId = "series_bible_1",
            seasonNumber = 1,
            episodeNumber = 2,
            durationSeconds = 1800L,
        )
        val payload = CastSessionHandoffPolicy.buildPayload(
            item = episode,
            remoteStreamUrl = episode.videoUrl,
            isTrailer = false,
            durationMs = 1_800_000L,
            startPositionMs = 245_000L,
        )
        assertEquals("ep_1_2", payload.contentId)
        assertEquals("The Calling", payload.title)
        assertEquals("Season 1 · Episode 2", payload.subtitle)
        assertEquals("https://cdn.example.com/art/grace-wide.jpg", payload.artworkUrl)
        assertEquals("application/x-mpegURL", payload.mimeType)
        assertEquals(245_000L, payload.startPositionMs)
        assertEquals(1_800_000L, payload.durationMs)
        assertTrue(payload.isSeriesEpisode)
        assertFalse(payload.isDrmProtected)
    }

    @Test
    fun shouldShowPlayerCastButtonRespectsSdkEligibilityAndActiveSession() {
        val eligible = CastEligibilityResult.Eligible("https://cdn.example.com/video.m3u8")
        val ineligible = CastEligibilityResult.Ineligible("Preview only")

        assertFalse(CastSessionHandoffPolicy.shouldShowPlayerCastButton(false, CastAvailabilityState.NoDevicesFound, eligible))
        assertFalse(CastSessionHandoffPolicy.shouldShowPlayerCastButton(true, CastAvailabilityState.Unavailable, eligible))
        assertTrue(CastSessionHandoffPolicy.shouldShowPlayerCastButton(true, CastAvailabilityState.NoDevicesFound, eligible))
        assertTrue(CastSessionHandoffPolicy.shouldShowPlayerCastButton(true, CastAvailabilityState.Available(listOf("Living Room TV")), eligible))
        assertFalse(CastSessionHandoffPolicy.shouldShowPlayerCastButton(true, CastAvailabilityState.NoDevicesFound, ineligible))
        assertTrue(CastSessionHandoffPolicy.shouldShowPlayerCastButton(true, CastAvailabilityState.Connected("Living Room TV"), ineligible))
    }

    @Test
    fun googleCastControllerDegradesSafelyWithoutPlayServicesInRobolectric() = runTest {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val controller = GoogleCastController(app, scope)

        assertTrue(controller.isCastSdkIntegrated)
        controller.startDiscovery()
        assertTrue(controller.connectDevice("nonexistent_route").isFailure)
        controller.pause()
        controller.play()
        controller.seekBy(10_000L)
        controller.disconnect()
        controller.release()
    }
}
