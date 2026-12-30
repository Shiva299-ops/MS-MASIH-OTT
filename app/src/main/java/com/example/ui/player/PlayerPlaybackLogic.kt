package com.example.ui.player

import com.example.domain.model.CatalogItem
import com.example.domain.model.ContentCategory
import com.example.domain.model.ContentType
import com.example.domain.model.ContinueWatchingEntry

enum class SkipSegmentType {
    RECAP,
    INTRO,
}

data class ActiveSkipSegment(
    val type: SkipSegmentType,
    val startMs: Long,
    val targetEndMs: Long,
    val isPreviewSegment: Boolean,
)

data class EpisodeNavigation(
    val previous: CatalogItem? = null,
    val next: CatalogItem? = null,
)

enum class EndPlaybackUiState {
    HIDDEN,
    COUNTDOWN,
    COMPLETED,
}

/**
 * Shared, deterministic playback rules reused by repositories, Compose screens,
 * and local JVM/Robolectric unit tests so behavior never drifts across layers.
 */
object PlayerPlaybackLogic {
    const val MIN_RESUME_POSITION_MS = 1_000L
    const val COMPLETED_THRESHOLD_FRACTION = 0.92f
    const val DEFAULT_AUTOPLAY_COUNTDOWN_SECONDS = 5

    fun isPlaybackCompleted(positionMs: Long, durationMs: Long): Boolean =
        durationMs > 0L && positionMs >= (durationMs * COMPLETED_THRESHOLD_FRACTION)

    fun shouldOfferResume(positionMs: Long, durationMs: Long, completed: Boolean): Boolean =
        !completed &&
            positionMs > MIN_RESUME_POSITION_MS &&
            (durationMs <= 0L || !isPlaybackCompleted(positionMs, durationMs))

    fun shouldOfferResume(entry: ContinueWatchingEntry?): Boolean =
        entry != null && shouldOfferResume(entry.positionMs, entry.durationMs, entry.completed)

    fun isSeriesContent(item: CatalogItem?): Boolean {
        if (item == null || item.seriesId.isNullOrBlank()) return false
        return item.contentType == ContentType.EPISODE ||
            item.contentType == ContentType.SERIES ||
            item.category == ContentCategory.AI_BIBLE_SERIES
    }

    /**
     * Evaluates whether Skip Recap or Skip Intro should currently be visible.
     * - Strictly excludes movies, music, standalone stories, trailers, completed playback, and PiP.
     * - Uses half-open interval [startMs, endMs) so seeking to targetEndMs immediately hides the pill.
     * - Prioritizes Recap over Intro if configured ranges overlap.
     */
    fun resolveActiveSkipSegment(
        item: CatalogItem?,
        positionMs: Long,
        isTrailer: Boolean,
        isCompleted: Boolean,
        isInPipMode: Boolean,
    ): ActiveSkipSegment? {
        if (item == null || isTrailer || isCompleted || isInPipMode || positionMs < 0L) return null
        val isEpisodeOrSeries = item.contentType == ContentType.EPISODE ||
            item.contentType == ContentType.SERIES ||
            item.category == ContentCategory.AI_BIBLE_SERIES
        if (!isEpisodeOrSeries) return null

        val maxDurationMs = if (item.durationSeconds > 0L) item.durationSeconds * 1000L else Long.MAX_VALUE

        if (item.hasValidRecapRange) {
            val start = item.recapStartMs!!
            val end = item.recapEndMs!!.coerceAtMost(maxDurationMs)
            if (end > start && positionMs >= start && positionMs < end) {
                return ActiveSkipSegment(
                    type = SkipSegmentType.RECAP,
                    startMs = start,
                    targetEndMs = end,
                    isPreviewSegment = item.isLocalPreview,
                )
            }
        }

        if (item.hasValidIntroRange) {
            val start = item.introStartMs!!
            val end = item.introEndMs!!.coerceAtMost(maxDurationMs)
            if (end > start && positionMs >= start && positionMs < end) {
                return ActiveSkipSegment(
                    type = SkipSegmentType.INTRO,
                    startMs = start,
                    targetEndMs = end,
                    isPreviewSegment = item.isLocalPreview,
                )
            }
        }

        return null
    }

    /**
     * Orders episodes strictly by (seasonNumber, episodeNumber) within a series.
     * Prefers explicit EPISODE items so a parent SERIES wrapper row never duplicates S1E1.
     */
    fun orderSeriesEpisodes(items: List<CatalogItem>, seriesId: String): List<CatalogItem> {
        if (seriesId.isBlank()) return emptyList()
        val matching = items.filter { it.seriesId == seriesId }
        val episodeOnly = matching.filter { it.contentType == ContentType.EPISODE }
        return episodeOnly.ifEmpty { matching }
            .sortedWith(
                compareBy(
                    { it.seasonNumber ?: 1 },
                    { it.episodeNumber ?: 0 },
                    { it.contentId },
                ),
            )
    }

    /**
     * Resolves the canonical entry to play when a user taps Watch Now on a parent SERIES wrapper.
     */
    fun resolveInitialEpisode(items: List<CatalogItem>, item: CatalogItem): CatalogItem {
        if (item.contentType != ContentType.SERIES || item.seriesId.isNullOrBlank()) return item
        val episodes = orderSeriesEpisodes(items, item.seriesId)
        return episodes.firstOrNull { it.contentType == ContentType.EPISODE } ?: item
    }

    /**
     * Resolves valid Previous / Next neighbors for series playback.
     * Returns (null, null) for movies, trailers, and unrelated content, and null on boundaries.
     */
    fun resolveEpisodeNavigation(
        allItems: List<CatalogItem>,
        currentItem: CatalogItem?,
        isTrailer: Boolean,
    ): EpisodeNavigation {
        if (isTrailer || !isSeriesContent(currentItem)) return EpisodeNavigation()
        val seriesId = currentItem!!.seriesId!!
        val ordered = orderSeriesEpisodes(allItems, seriesId)
        if (ordered.isEmpty()) return EpisodeNavigation()

        val idx = ordered.indexOfFirst { it.contentId == currentItem.contentId }
        if (idx == -1) {
            val nextCandidate = ordered.firstOrNull { it.contentId != currentItem.contentId }
            return EpisodeNavigation(previous = null, next = nextCandidate)
        }
        return EpisodeNavigation(
            previous = ordered.getOrNull(idx - 1),
            next = ordered.getOrNull(idx + 1),
        )
    }

    fun resolveEndPlaybackState(
        isCompleted: Boolean,
        nextEpisode: CatalogItem?,
        autoplayEnabled: Boolean,
        countdownCancelled: Boolean,
        isInPipMode: Boolean,
    ): EndPlaybackUiState {
        if (!isCompleted || isInPipMode) return EndPlaybackUiState.HIDDEN
        return if (nextEpisode != null && autoplayEnabled && !countdownCancelled) {
            EndPlaybackUiState.COUNTDOWN
        } else {
            EndPlaybackUiState.COMPLETED
        }
    }
}
