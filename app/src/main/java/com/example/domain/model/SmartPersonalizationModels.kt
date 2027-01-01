package com.example.domain.model

import androidx.compose.runtime.Immutable

/**
 * Single-profile personalization and playback preference snapshot stored in DataStore.
 * Never alters Room schema (v16) and never introduces multiple profiles, PINs, or Kids mode.
 */
@Immutable
data class PersonalizationPreferences(
    val personalizationEnabled: Boolean = true,
    val preferredGenres: Set<String> = emptySet(),
    val preferredLanguages: Set<String> = emptySet(),
    val preferredAudioLanguage: String = "",
    val preferredSubtitleLanguage: String = "",
    val defaultPlaybackSpeed: Float = 1.0f,
) {
    val hasExplicitTasteSignals: Boolean
        get() = preferredGenres.isNotEmpty() || preferredLanguages.isNotEmpty()
}

/**
 * Dynamic "Because You Watched <Title>" recommendation shelf grounded strictly
 * in the active profile's real watch history / continue-watching records and real catalog similarity.
 */
@Immutable
data class BecauseYouWatchedSection(
    val anchorContentId: String = "",
    val anchorTitle: String = "",
    val items: List<CatalogItem> = emptyList(),
    val basisSummary: String = "",
) {
    val isAvailable: Boolean
        get() = anchorTitle.isNotBlank() && items.isNotEmpty()
}

/**
 * Factual display metrics for Continue Watching cards.
 * Never fabricates remaining duration when durationMs is absent or invalid.
 */
@Immutable
data class ContinueWatchingDisplayInfo(
    val progressPercent: Int = 0,
    val remainingLabel: String = "",
    val episodeBadge: String = "",
)

/**
 * Pure JVM policies powering single-profile Smart Personalization.
 */
object SmartPersonalizationPolicy {
    const val MAX_PREFERRED_GENRES = 8
    const val MAX_PREFERRED_LANGUAGES = 5
    const val MIN_PLAYBACK_SPEED = 0.75f
    const val MAX_PLAYBACK_SPEED = 2.0f

    val SUPPORTED_PLAYBACK_SPEEDS: List<Float> = listOf(0.75f, 1.0f, 1.25f, 1.5f, 2.0f)

    fun normalizePlaybackSpeed(speed: Float): Float {
        if (!speed.isFinite() || speed <= 0f) return 1.0f
        val clamped = speed.coerceIn(MIN_PLAYBACK_SPEED, MAX_PLAYBACK_SPEED)
        return SUPPORTED_PLAYBACK_SPEEDS.minByOrNull { kotlin.math.abs(it - clamped) } ?: 1.0f
    }

    fun formatPlaybackSpeed(speed: Float): String {
        val normalized = normalizePlaybackSpeed(speed)
        return if (normalized == 1.0f) "1.0x (Normal)"
        else "${if (normalized % 1f == 0f) normalized.toInt().toString() else normalized.toString()}x"
    }

    fun normalizeStringSet(values: Set<String>, maxCount: Int): Set<String> =
        values
            .map { it.trim() }
            .filter { it.length >= 2 }
            .distinctBy { it.lowercase() }
            .sortedBy { it.lowercase() }
            .take(maxCount)
            .toCollection(LinkedHashSet())

    fun normalizePreferences(prefs: PersonalizationPreferences): PersonalizationPreferences =
        prefs.copy(
            preferredGenres = normalizeStringSet(prefs.preferredGenres, MAX_PREFERRED_GENRES),
            preferredLanguages = normalizeStringSet(prefs.preferredLanguages, MAX_PREFERRED_LANGUAGES),
            preferredAudioLanguage = prefs.preferredAudioLanguage.trim(),
            preferredSubtitleLanguage = prefs.preferredSubtitleLanguage.trim(),
            defaultPlaybackSpeed = normalizePlaybackSpeed(prefs.defaultPlaybackSpeed),
        )

    fun togglePreferenceValue(
        current: Set<String>,
        value: String,
        maxCount: Int,
    ): Set<String> {
        val cleaned = value.trim()
        if (cleaned.length < 2) return normalizeStringSet(current, maxCount)
        val existingMatch = current.firstOrNull { it.equals(cleaned, ignoreCase = true) }
        val updated = if (existingMatch != null) {
            current.filterNot { it.equals(existingMatch, ignoreCase = true) }.toSet()
        } else {
            val normalized = normalizeStringSet(current, maxCount)
            if (normalized.size >= maxCount) normalized else normalized + cleaned
        }
        return normalizeStringSet(updated, maxCount)
    }

    /**
     * Produces a factual, transparent summary of what signals currently guide recommendations.
     */
    fun buildTasteSummary(
        prefs: PersonalizationPreferences,
        watchHistoryCount: Int,
        myListCount: Int,
    ): String {
        if (!prefs.personalizationEnabled) {
            return "Personalization is off · Showing general catalog picks"
        }
        val parts = buildList {
            if (prefs.preferredGenres.isNotEmpty()) {
                val n = prefs.preferredGenres.size
                add("$n genre${if (n == 1) "" else "s"}")
            }
            if (prefs.preferredLanguages.isNotEmpty()) {
                val n = prefs.preferredLanguages.size
                add("$n language${if (n == 1) "" else "s"}")
            }
            if (watchHistoryCount > 0) {
                add("$watchHistoryCount watched")
            }
            if (myListCount > 0) {
                add("$myListCount saved")
            }
        }
        return if (parts.isEmpty()) {
            "General picks · Watch, save titles, or pick genres and languages below"
        } else {
            "Personalized using ${parts.joinToString(" · ")}"
        }
    }

    /**
     * Selects the most recent real watch-history or continue-watching item present in [catalog]
     * and computes similar recommendations using real metadata overlap.
     * Returns an empty [BecauseYouWatchedSection] when no real anchor or matches exist.
     */
    fun buildBecauseYouWatched(
        catalog: List<CatalogItem>,
        watchHistory: List<ContinueWatchingEntry>,
        continueWatching: List<ContinueWatchingEntry>,
        excludeContentIds: Set<String> = emptySet(),
        limit: Int = 10,
    ): BecauseYouWatchedSection {
        if (catalog.isEmpty()) return BecauseYouWatchedSection()
        val byId = catalog.associateBy { it.contentId }

        val recentCandidates = (continueWatching + watchHistory)
            .sortedByDescending { it.lastWatchedAt }
            .distinctBy { it.contentId }

        for (entry in recentCandidates) {
            val anchor = byId[entry.contentId] ?: continue
            val pool = catalog.filter { it.contentId != anchor.contentId && it.contentId !in excludeContentIds }
            val similar = SmartDiscoveryEngine.computeSimilar(
                target = anchor,
                allItems = pool,
                limit = limit,
            )
            if (similar.isNotEmpty()) {
                val reasonParts = buildList {
                    val genres = SmartDiscoveryEngine.extractGenreTokens(anchor.genre).take(2)
                    if (genres.isNotEmpty()) add(genres.joinToString(" & "))
                    if (anchor.language.isNotBlank()) add(anchor.language)
                }
                val summary = if (reasonParts.isNotEmpty()) {
                    "Similar ${reasonParts.joinToString(" · ")} titles in the catalog"
                } else {
                    "Similar titles based on shared metadata"
                }
                return BecauseYouWatchedSection(
                    anchorContentId = anchor.contentId,
                    anchorTitle = anchor.title,
                    items = similar,
                    basisSummary = summary,
                )
            }
        }
        return BecauseYouWatchedSection()
    }

    /**
     * Formats honest Continue Watching progress and remaining time.
     * Returns empty [ContinueWatchingDisplayInfo.remainingLabel] when duration is unknown or complete.
     */
    fun formatContinueWatchingDisplay(entry: ContinueWatchingEntry): ContinueWatchingDisplayInfo {
        val percent = (entry.progressFraction * 100f).toInt().coerceIn(0, 100)
        val remainingMs = if (entry.durationMs > 0L && entry.positionMs < entry.durationMs && !entry.completed) {
            (entry.durationMs - entry.positionMs).coerceAtLeast(0L)
        } else {
            0L
        }
        val remainingLabel = when {
            remainingMs <= 0L -> ""
            remainingMs < 60_000L -> "< 1m left"
            else -> {
                val totalMinutes = (remainingMs / 60_000L).toInt()
                val hours = totalMinutes / 60
                val minutes = totalMinutes % 60
                if (hours > 0) "${hours}h ${minutes}m left" else "${minutes}m left"
            }
        }
        return ContinueWatchingDisplayInfo(
            progressPercent = percent,
            remainingLabel = remainingLabel,
            episodeBadge = entry.episodeLabel,
        )
    }
}
