package com.example.data.remote

import com.example.domain.model.CatalogItem
import com.example.domain.model.ContentCategory
import com.example.domain.model.ContentType
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentSnapshot

/**
 * Single source of truth for adapting the existing MS Masih Productions website Firestore schema
 * to the MS Masih Play Android domain model.
 */
object FirebaseSchemaAdapter {
    const val DEFAULT_CONTENT_COLLECTION = "content"
    const val FIELD_PUBLISH_STATUS = "publishStatus"
    const val PUBLISHED_VALUE = "published"
    const val FIELD_CONTENT_REVIEW_STATUS = "contentReviewStatus"
    const val APPROVED_REVIEW_STATUS_VALUE = "approved_christian"

    fun DocumentSnapshot.toCatalogItemOrNull(): CatalogItem? {
        val rawData = data ?: return null
        return mapCatalogDataOrNull(documentId = id, data = rawData)
    }

    /**
     * Strictly maps a raw Firestore content document map into a [CatalogItem].
     * Returns null when any required Masih/Christian safety or publishing invariant fails:
     * - blank title
     * - missing or non-"published" `publishStatus`
     * - missing or non-"approved_christian" `contentReviewStatus`
     * - blank or unrecognized canonical `category` ID
     */
    fun mapCatalogDataOrNull(
        documentId: String,
        data: Map<String, Any?>,
    ): CatalogItem? {
        val rawTitle = data.readString("title")?.trim().orEmpty()
        if (rawTitle.isEmpty()) return null

        val status = data.readString(FIELD_PUBLISH_STATUS)?.trim()?.lowercase().orEmpty()
        if (status != PUBLISHED_VALUE) {
            return null
        }

        val reviewStatus = data.readString(FIELD_CONTENT_REVIEW_STATUS)?.trim()?.lowercase().orEmpty()
        if (reviewStatus != APPROVED_REVIEW_STATUS_VALUE) {
            return null
        }

        val category = ContentCategory.fromRawStrictOrNull(data.readString("category")) ?: return null
        val contentType = ContentType.fromRaw(
            data.readString("contentType") ?: data.readString("type"),
            category,
        )

        val rawTags = (data["collectionTags"] as? List<*>)
            ?.mapNotNull { (it as? String)?.trim()?.lowercase()?.takeIf { tag -> tag.isNotEmpty() } }
            ?.toSet()
            .orEmpty()
        val singleTag = data.readString("collectionTag")?.trim()?.lowercase()
        val tags = if (!singleTag.isNullOrBlank()) rawTags + singleTag else rawTags

        val resolvedId = data.readString("contentId")?.trim()?.takeIf { it.isNotEmpty() } ?: documentId
        val createdAtMillis = data.readMillis("createdAt")
        val updatedAtMillis = data.readMillis("updatedAt").takeIf { it > 0L } ?: createdAtMillis

        return CatalogItem(
            contentId = resolvedId,
            title = rawTitle,
            description = data.readString("description").orEmpty().trim(),
            category = category,
            contentType = contentType,
            posterUrl = (data.readString("posterUrl") ?: data.readString("imageUrl")).orEmpty().trim(),
            thumbnailUrl = (data.readString("thumbnailUrl") ?: data.readString("bannerUrl")).orEmpty().trim(),
            videoUrl = (data.readString("videoUrl") ?: data.readString("streamUrl")).orEmpty().trim(),
            audioUrl = data.readString("audioUrl").orEmpty().trim(),
            trailerUrl = data.readString("trailerUrl").orEmpty().trim(),
            subtitleUrl = (data.readString("subtitleUrl") ?: data.readString("captionsUrl")).orEmpty().trim(),
            artistOrCreator = (data.readString("artist") ?: data.readString("creator") ?: data.readString("director")).orEmpty().trim(),
            genre = data.readString("genre").orEmpty().trim(),
            language = data.readString("language").orEmpty().trim(),
            ageRating = (data.readString("ageRating") ?: data.readString("rating")).orEmpty().trim(),
            releaseYear = data.readInt("releaseYear") ?: data.readInt("year") ?: 0,
            durationSeconds = data.readLong("durationSeconds") ?: data.readLong("duration") ?: 0L,
            seasonNumber = data.readInt("seasonNumber"),
            episodeNumber = data.readInt("episodeNumber"),
            seriesId = data.readString("seriesId")?.takeIf { it.isNotBlank() },
            collectionTags = tags,
            isFeatured = data.readBoolean("featured") == true || data.readBoolean("isFeatured") == true,
            isTrending = data.readBoolean("trending") == true || data.readBoolean("isTrending") == true,
            isUpcoming = data.readBoolean("upcoming") == true || data.readBoolean("isUpcoming") == true,
            isDownloadable = data.readBoolean("downloadable") == true || data.readBoolean("isDownloadable") == true,
            isFamilyFriendly = data.readBoolean("familyFriendly") == true || data.readBoolean("isFamilyFriendly") == true ||
                category == ContentCategory.ANIMATED_STORIES,
            publishStatus = status,
            createdAtMillis = createdAtMillis,
            updatedAtMillis = updatedAtMillis,
            introStartMs = data.readLong("introStartMs") ?: data.readLong("introStart")?.times(1000L),
            introEndMs = data.readLong("introEndMs") ?: data.readLong("introEnd")?.times(1000L),
            recapStartMs = data.readLong("recapStartMs") ?: data.readLong("recapStart")?.times(1000L),
            recapEndMs = data.readLong("recapEndMs") ?: data.readLong("recapEnd")?.times(1000L),
            cast = data.readStringList("cast"),
            director = data.readString("director").orEmpty().trim(),
            ratingScore = data.readDouble("ratingScore") ?: data.readDouble("averageRating") ?: data.readDouble("imdbRating"),
            expectedReleaseDateMillis = data.readMillis("expectedReleaseDate").takeIf { it > 0L }
                ?: data.readMillis("releaseDate").takeIf { it > 0L },
            isKidsEligible = data.readBoolean("isKidsEligible")
                ?: data.readBoolean("kidsEligible")
                ?: data.readBoolean("kidsOnly"),
        )
    }

    private fun Map<String, Any?>.readString(field: String): String? =
        this[field] as? String

    private fun Map<String, Any?>.readBoolean(field: String): Boolean? =
        this[field] as? Boolean

    private fun Map<String, Any?>.readInt(field: String): Int? =
        (this[field] as? Number)?.toInt()

    private fun Map<String, Any?>.readLong(field: String): Long? =
        (this[field] as? Number)?.toLong()

    private fun Map<String, Any?>.readDouble(field: String): Double? =
        (this[field] as? Number)?.toDouble()?.takeIf { !it.isNaN() && !it.isInfinite() }

    private fun Map<String, Any?>.readStringList(field: String): List<String> {
        val raw = this[field] ?: return emptyList()
        return when (raw) {
            is List<*> -> raw.mapNotNull { (it as? String)?.trim()?.takeIf { s -> s.isNotEmpty() } }
            is String -> raw.split(",").map { it.trim() }.filter { it.isNotEmpty() }
            else -> emptyList()
        }
    }

    private fun Map<String, Any?>.readMillis(field: String): Long {
        val raw = this[field] ?: return 0L
        return when (raw) {
            is Timestamp -> raw.toDate().time
            is Number -> raw.toLong()
            else -> 0L
        }
    }
}
