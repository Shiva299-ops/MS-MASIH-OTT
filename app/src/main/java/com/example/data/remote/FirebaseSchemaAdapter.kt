package com.example.data.remote

import com.example.domain.model.CatalogItem
import com.example.domain.model.ContentCategory
import com.example.domain.model.ContentType
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentSnapshot

/**
 * Single source of truth for adapting existing MS Masih Productions website Firestore schema
 * to the Android domain model. Update these constants once the live collection schema is shared.
 */
object FirebaseSchemaAdapter {
    const val DEFAULT_CONTENT_COLLECTION = "content"
    const val FIELD_PUBLISH_STATUS = "publishStatus"
    const val PUBLISHED_VALUE = "published"

    fun DocumentSnapshot.toCatalogItemOrNull(): CatalogItem? {
        val rawTitle = getString("title")?.trim().orEmpty()
        if (rawTitle.isEmpty()) return null

        val status = getString("publishStatus")?.trim()?.lowercase()
            ?: getString("status")?.trim()?.lowercase()
            ?: PUBLISHED_VALUE

        // Defensive client check (actual authorization must always live in Firestore Security Rules)
        if (status != PUBLISHED_VALUE && status != "live" && status != "active") {
            return null
        }

        val category = ContentCategory.fromRaw(getString("category"))
        val contentType = ContentType.fromRaw(getString("contentType") ?: getString("type"), category)

        val resolvedId = getString("contentId")?.takeIf { it.isNotBlank() } ?: id
        val createdAtMillis = readMillis("createdAt")
        val updatedAtMillis = readMillis("updatedAt").takeIf { it > 0L } ?: createdAtMillis

        return CatalogItem(
            contentId = resolvedId,
            title = rawTitle,
            description = getString("description").orEmpty().trim(),
            category = category,
            contentType = contentType,
            posterUrl = (getString("posterUrl") ?: getString("imageUrl")).orEmpty().trim(),
            thumbnailUrl = (getString("thumbnailUrl") ?: getString("bannerUrl")).orEmpty().trim(),
            videoUrl = getString("videoUrl").orEmpty().trim(),
            audioUrl = getString("audioUrl").orEmpty().trim(),
            trailerUrl = getString("trailerUrl").orEmpty().trim(),
            subtitleUrl = (getString("subtitleUrl") ?: getString("captionsUrl")).orEmpty().trim(),
            artistOrCreator = (getString("artist") ?: getString("creator") ?: getString("director")).orEmpty().trim(),
            genre = getString("genre").orEmpty().trim(),
            language = getString("language").orEmpty().trim(),
            ageRating = (getString("ageRating") ?: getString("rating")).orEmpty().trim(),
            releaseYear = readInt("releaseYear") ?: readInt("year") ?: 0,
            durationSeconds = readLong("durationSeconds") ?: readLong("duration") ?: 0L,
            seasonNumber = readInt("seasonNumber"),
            episodeNumber = readInt("episodeNumber"),
            seriesId = getString("seriesId")?.takeIf { it.isNotBlank() },
            isFeatured = getBoolean("featured") == true || getBoolean("isFeatured") == true,
            isTrending = getBoolean("trending") == true || getBoolean("isTrending") == true,
            isFamilyFriendly = getBoolean("familyFriendly") == true || category == ContentCategory.ANIMATED_STORIES,
            publishStatus = status,
            createdAtMillis = createdAtMillis,
            updatedAtMillis = updatedAtMillis,
        )
    }

    private fun DocumentSnapshot.readInt(field: String): Int? =
        (data?.get(field) as? Number)?.toInt()

    private fun DocumentSnapshot.readLong(field: String): Long? =
        (data?.get(field) as? Number)?.toLong()

    private fun DocumentSnapshot.readMillis(field: String): Long {
        val raw = data?.get(field) ?: return 0L
        return when (raw) {
            is Timestamp -> raw.toDate().time
            is Number -> raw.toLong()
            else -> 0L
        }
    }
}
