package com.example.domain.model

import androidx.compose.runtime.Immutable
import androidx.media3.common.StreamKey
import androidx.media3.common.util.UnstableApi

@UnstableApi
@Immutable
data class DownloadQualityOption(
    val id: String,
    val label: String,
    val description: String = "",
    val height: Int = 0,
    val bitrateBps: Int = 0,
    val isAdaptiveAuto: Boolean = false,
    val isSingleFormat: Boolean = false,
    val streamKeys: List<StreamKey> = emptyList(),
)

@Immutable
data class SeasonDownloadGroup(
    val seasonNumber: Int,
    val episodes: List<DownloadItem>,
)

@Immutable
data class SeriesDownloadGroup(
    val seriesId: String,
    val seriesTitle: String,
    val posterUrl: String,
    val seasons: List<SeasonDownloadGroup>,
) {
    val totalEpisodes: Int get() = seasons.sumOf { it.episodes.size }
    val totalBytes: Long get() = seasons.sumOf { s -> s.episodes.sumOf { it.displayBytes } }
    val episodeContentIds: List<String> get() = seasons.flatMap { s -> s.episodes.map { it.contentId } }
}

@Immutable
data class OfflineLibraryGroups(
    val movies: List<DownloadItem> = emptyList(),
    val seriesGroups: List<SeriesDownloadGroup> = emptyList(),
    val activeQueue: List<DownloadItem> = emptyList(),
    val expiredItems: List<DownloadItem> = emptyList(),
    val hiddenOfflinePendingCount: Int = 0,
) {
    val hasPlayableContent: Boolean get() = movies.isNotEmpty() || seriesGroups.isNotEmpty()
    val playableCount: Int get() = movies.size + seriesGroups.sumOf { it.totalEpisodes }
    val allPlayableItems: List<DownloadItem> get() = movies + seriesGroups.flatMap { g -> g.seasons.flatMap { it.episodes } }
}

/**
 * Pure policies for offline download eligibility, storage safety, licence expiry, and playback gating.
 */
object DownloadPolicy {
    const val MIN_FREE_STORAGE_BYTES = 100L * 1024L * 1024L

    fun hasEnoughStorage(availableBytes: Long, requiredBytes: Long = 0L): Boolean {
        val safeRequired = requiredBytes.coerceAtLeast(0L)
        return (availableBytes - safeRequired) >= MIN_FREE_STORAGE_BYTES
    }

    fun isWifiRequiredBlocked(wifiOnlyDownloads: Boolean, isWifiConnected: Boolean): Boolean =
        wifiOnlyDownloads && !isWifiConnected

    /**
     * Cleared non-DRM direct files have no expiry unless an explicit expiresAtMillis timestamp is set.
     */
    fun isExpired(expiresAtMillis: Long?, nowMillis: Long = System.currentTimeMillis()): Boolean {
        if (expiresAtMillis == null || expiresAtMillis <= 0L) return false
        return nowMillis >= expiresAtMillis
    }

    fun isPlayableOffline(item: DownloadItem, nowMillis: Long = System.currentTimeMillis()): Boolean {
        if (item.status != DownloadStatus.COMPLETED) return false
        if (!item.isRightsCleared || !item.isVerified) return false
        if (item.bytesDownloaded <= 0L) return false
        if (isExpired(item.expiresAtMillis, nowMillis)) return false
        return true
    }

    fun groupDownloads(
        items: List<DownloadItem>,
        nowMillis: Long = System.currentTimeMillis(),
        offlineMode: Boolean = false,
    ): OfflineLibraryGroups {
        val playable = mutableListOf<DownloadItem>()
        val expired = mutableListOf<DownloadItem>()
        val queue = mutableListOf<DownloadItem>()

        items.forEach { item ->
            when {
                item.status == DownloadStatus.COMPLETED && isExpired(item.expiresAtMillis, nowMillis) -> {
                    expired += item
                }
                isPlayableOffline(item, nowMillis) -> {
                    playable += item
                }
                item.status != DownloadStatus.COMPLETED -> {
                    queue += item
                }
                // Unverified or zero-byte completed rows are never surfaced as playable
                else -> {
                    queue += item.copy(
                        status = DownloadStatus.FAILED,
                        errorMessage = item.errorMessage ?: "Local file missing or unverified. Re-download required.",
                    )
                }
            }
        }

        val (episodeItems, standaloneItems) = playable.partition { item ->
            !item.seriesId.isNullOrBlank() || item.contentType == ContentType.EPISODE
        }

        val seriesGroups = episodeItems
            .groupBy { item -> item.seriesId?.takeIf { it.isNotBlank() } ?: item.title }
            .entries
            .map { (seriesKey, eps) ->
                val sample = eps.first()
                val seasons = eps
                    .groupBy { (it.seasonNumber ?: 1).coerceAtLeast(1) }
                    .toSortedMap()
                    .map { (seasonNum, seasonEps) ->
                        SeasonDownloadGroup(
                            seasonNumber = seasonNum,
                            episodes = seasonEps.sortedWith(
                                compareBy<DownloadItem> { it.episodeNumber ?: Int.MAX_VALUE }
                                    .thenBy { it.title.lowercase() },
                            ),
                        )
                    }
                SeriesDownloadGroup(
                    seriesId = seriesKey,
                    seriesTitle = sample.seriesTitle.ifBlank { sample.title },
                    posterUrl = sample.posterUrl,
                    seasons = seasons,
                )
            }
            .sortedBy { it.seriesTitle.lowercase() }

        val sortedMovies = standaloneItems.sortedByDescending { it.updatedAt }
        val sortedQueue = queue.sortedWith(
            compareBy<DownloadItem> {
                when (it.status) {
                    DownloadStatus.DOWNLOADING -> 0
                    DownloadStatus.QUEUED -> 1
                    DownloadStatus.PAUSED -> 2
                    DownloadStatus.FAILED -> 3
                    DownloadStatus.COMPLETED -> 4
                }
            }.thenBy { it.queueOrder }.thenByDescending { it.updatedAt },
        )
        val sortedExpired = expired.sortedByDescending { it.updatedAt }
        val hiddenCount = if (offlineMode) sortedQueue.size + sortedExpired.size else 0

        return OfflineLibraryGroups(
            movies = sortedMovies,
            seriesGroups = seriesGroups,
            activeQueue = if (offlineMode) emptyList() else sortedQueue,
            expiredItems = if (offlineMode) emptyList() else sortedExpired,
            hiddenOfflinePendingCount = hiddenCount,
        )
    }

    fun selectDefaultQualityId(
        options: List<DownloadQualityOption>,
        preferredQualityId: String,
    ): String {
        if (options.isEmpty()) return "auto"
        val match = options.firstOrNull { it.id.equals(preferredQualityId, ignoreCase = true) }
        return match?.id ?: options.first().id
    }

    fun toCatalogItem(download: DownloadItem): CatalogItem = CatalogItem(
        contentId = download.contentId,
        title = download.title,
        category = download.category,
        contentType = download.contentType,
        posterUrl = download.posterUrl,
        thumbnailUrl = download.posterUrl,
        videoUrl = download.streamUrl,
        subtitleUrl = download.subtitleLocalUri,
        durationSeconds = download.durationSeconds,
        seasonNumber = download.seasonNumber,
        episodeNumber = download.episodeNumber,
        seriesId = download.seriesId,
        isDownloadable = download.isRightsCleared,
        isFamilyFriendly = download.isKidsEligible,
        isKidsEligible = download.isKidsEligible,
        isLocalPreview = false,
    )
}
