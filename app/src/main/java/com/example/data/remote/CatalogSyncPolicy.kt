package com.example.data.remote

import com.example.data.local.LocalCatalogEntity
import com.example.domain.model.CatalogItem

/**
 * Pure policy helpers for Spark free-tier TTL-gated, incremental one-time Firestore catalog sync.
 */
object CatalogSyncPolicy {
    const val DEFAULT_SYNC_TTL_MILLIS: Long = 12L * 60L * 60L * 1000L
    const val DEFAULT_SYNC_PAGE_LIMIT: Long = 50L

    fun shouldSync(
        lastSyncMillis: Long,
        nowMillis: Long,
        force: Boolean = false,
        ttlMillis: Long = DEFAULT_SYNC_TTL_MILLIS,
    ): Boolean {
        if (force) return true
        if (lastSyncMillis <= 0L) return true
        if (nowMillis < lastSyncMillis) return true
        return (nowMillis - lastSyncMillis) >= ttlMillis
    }

    fun computeNextWatermark(
        fetchedItems: List<CatalogItem>,
        previousWatermarkMillis: Long,
    ): Long {
        val maxUpdated = fetchedItems.maxOfOrNull { it.updatedAtMillis } ?: 0L
        return maxOf(previousWatermarkMillis.coerceAtLeast(0L), maxUpdated)
    }

    fun CatalogItem.toLocalEntity(): LocalCatalogEntity = LocalCatalogEntity(
        contentId = contentId,
        title = title,
        description = description,
        categoryId = category.id,
        contentType = contentType.raw,
        language = language,
        genre = genre,
        ageRating = ageRating,
        artistOrCreator = artistOrCreator,
        releaseYear = releaseYear,
        durationSeconds = durationSeconds,
        seasonNumber = seasonNumber,
        episodeNumber = episodeNumber,
        seriesId = seriesId,
        collectionTagsCsv = collectionTags.joinToString(","),
        isFeatured = isFeatured,
        isTrending = isTrending,
        isUpcoming = isUpcoming,
        isDownloadable = isDownloadable,
        isFamilyFriendly = isFamilyFriendly,
        localBackdropKey = localBackdropKey.ifBlank { category.id },
        createdAtMillis = updatedAtMillis.takeIf { it > 0L } ?: createdAtMillis,
        introStartMs = introStartMs,
        introEndMs = introEndMs,
        recapStartMs = recapStartMs,
        recapEndMs = recapEndMs,
        castCsv = cast.joinToString(","),
        director = director,
        ratingScore = ratingScore,
        expectedReleaseDateMillis = expectedReleaseDateMillis,
        trailerUrl = trailerUrl,
        isKidsEligible = isKidsEligible,
    )
}
