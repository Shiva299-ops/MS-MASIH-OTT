package com.example.domain.model

import androidx.compose.runtime.Immutable

enum class MediaTypeFilter(val label: String) {
    ALL("All Types"),
    MOVIES("Movies"),
    SERIES("Series"),
}

@Immutable
data class SearchFilterState(
    val query: String = "",
    val selectedCategory: ContentCategory? = null,
    val mediaType: MediaTypeFilter = MediaTypeFilter.ALL,
    val language: String? = null,
    val genre: String? = null,
    val releaseYear: Int? = null,
    val contentRating: String? = null,
) {
    val activeFilterCount: Int
        get() = listOfNotNull(
            selectedCategory,
            mediaType.takeIf { it != MediaTypeFilter.ALL },
            language,
            genre,
            releaseYear,
            contentRating,
        ).size

    val hasAnyFilterOrQuery: Boolean
        get() = query.isNotBlank() || activeFilterCount > 0
}

@Immutable
data class FilterFacets(
    val languages: List<String> = emptyList(),
    val genres: List<String> = emptyList(),
    val releaseYears: List<Int> = emptyList(),
    val contentRatings: List<String> = emptyList(),
)

@Immutable
data class SearchResultPage(
    val visibleItems: List<CatalogItem> = emptyList(),
    val totalCount: Int = 0,
    val hasMore: Boolean = false,
)

@Immutable
data class RecommendationResult(
    val items: List<CatalogItem> = emptyList(),
    val isPersonalized: Boolean = false,
    val basisSummary: String = "",
)

@Immutable
data class HomeDiscoverySections(
    val trendingNow: List<CatalogItem> = emptyList(),
    val topRated: List<CatalogItem> = emptyList(),
    val recentlyAdded: List<CatalogItem> = emptyList(),
    val comingSoon: List<CatalogItem> = emptyList(),
    val recommended: RecommendationResult = RecommendationResult(),
    val recommendedMovies: List<CatalogItem> = emptyList(),
    val recommendedSeries: List<CatalogItem> = emptyList(),
    val becauseYouWatched: BecauseYouWatchedSection = BecauseYouWatchedSection(),
    val popularMovies: List<CatalogItem> = emptyList(),
    val popularSeries: List<CatalogItem> = emptyList(),
    val popularMoviesAndSeries: List<CatalogItem> = emptyList(),
    val newEpisodes: List<CatalogItem> = emptyList(),
    val christianMovies: List<CatalogItem> = emptyList(),
    val bibleStories: List<CatalogItem> = emptyList(),
    val christianMusic: List<CatalogItem> = emptyList(),
    val availableGenres: List<String> = emptyList(),
    val availableLanguages: List<String> = emptyList(),
    val featuredItems: List<CatalogItem> = emptyList(),
)

/**
 * Pure, zero-fabrication discovery engine driving Home carousels, profile-specific recommendations,
 * More Like This similarity matching, live search suggestions, and multi-facet filtering.
 */
object SmartDiscoveryEngine {
    const val DEFAULT_SEARCH_PAGE_SIZE = 12

    fun extractGenreTokens(rawGenre: String): List<String> {
        if (rawGenre.isBlank()) return emptyList()
        return rawGenre
            .split("·", ",", "/", "|")
            .map { it.trim() }
            .filter { it.length >= 2 }
            .distinctBy { it.lowercase() }
    }

    fun extractFilterFacets(items: List<CatalogItem>): FilterFacets {
        val languages = items
            .map { it.language.trim() }
            .filter { it.isNotEmpty() }
            .distinctBy { it.lowercase() }
            .sorted()

        val genres = items
            .flatMap { extractGenreTokens(it.genre) }
            .distinctBy { it.lowercase() }
            .sorted()

        val years = items
            .map { it.releaseYear }
            .filter { it > 1900 }
            .distinct()
            .sortedDescending()

        val ratings = items
            .map { it.ageRating.trim() }
            .filter { it.isNotEmpty() }
            .distinctBy { it.lowercase() }
            .sorted()

        return FilterFacets(
            languages = languages,
            genres = genres,
            releaseYears = years,
            contentRatings = ratings,
        )
    }

    fun buildHomeDiscovery(
        items: List<CatalogItem>,
        myListIds: Set<String>,
        watchHistory: List<ContinueWatchingEntry>,
        continueWatching: List<ContinueWatchingEntry>,
        limitPerSection: Int = 12,
        personalization: PersonalizationPreferences = PersonalizationPreferences(),
    ): HomeDiscoverySections {
        val published = items.filter { !it.isUpcoming }
        val upcoming = items
            .filter { it.isUpcoming }
            .sortedWith(
                compareBy<CatalogItem> { it.expectedReleaseDateMillis ?: Long.MAX_VALUE }
                    .thenByDescending { it.createdAtMillis },
            )
            .take(limitPerSection)

        // Only items explicitly flagged trending — never invent trending ranks
        val trendingNow = published
            .filter { it.isTrending || it.collectionTags.any { tag -> tag.contains("trending") } }
            .sortedByDescending { it.createdAtMillis }
            .take(limitPerSection)

        // Strict honesty rule: Top Rated stays EMPTY until backend provides real numeric ratings
        val topRated = published
            .filter { it.hasRealRating }
            .sortedByDescending { it.ratingScore ?: 0.0 }
            .take(limitPerSection)

        val recentlyAdded = published
            .sortedByDescending { it.createdAtMillis }
            .take(limitPerSection)

        val popularMovies = published
            .filter {
                it.isMovieLike && (
                    it.isTrending || it.isFeatured ||
                        it.collectionTags.any { tag -> tag.contains("popular") || tag.contains("trending") || tag.contains("featured") }
                    )
            }
            .sortedWith(compareByDescending<CatalogItem> { it.isTrending }.thenByDescending { it.createdAtMillis })
            .take(limitPerSection)

        val popularSeries = published
            .filter {
                it.isSeriesLike && (
                    it.isTrending || it.isFeatured ||
                        it.collectionTags.any { tag -> tag.contains("popular") || tag.contains("trending") || tag.contains("featured") }
                    )
            }
            .sortedWith(compareByDescending<CatalogItem> { it.isTrending }.thenByDescending { it.createdAtMillis })
            .take(limitPerSection)

        val popularMoviesAndSeries = (popularMovies + popularSeries)
            .distinctBy { it.contentId }
            .sortedWith(compareByDescending<CatalogItem> { it.isTrending }.thenByDescending { it.isFeatured }.thenByDescending { it.createdAtMillis })
            .take(limitPerSection)

        val newEpisodes = published
            .filter { it.contentType == ContentType.EPISODE }
            .sortedByDescending { it.createdAtMillis }
            .take(limitPerSection)

        val christianMovies = published
            .filter {
                it.category == ContentCategory.CHRISTIAN_MOVIES &&
                    it.contentType != ContentType.EPISODE &&
                    it.contentType != ContentType.SERIES
            }
            .sortedWith(compareByDescending<CatalogItem> { it.isFeatured }.thenByDescending { it.createdAtMillis })
            .take(limitPerSection)

        val bibleStories = published
            .filter {
                it.category == ContentCategory.AI_BIBLE_SERIES ||
                    it.genre.contains("bibl", ignoreCase = true) ||
                    it.collectionTags.any { tag -> tag.contains("bible") || tag.contains("parable") }
            }
            .sortedWith(compareByDescending<CatalogItem> { it.contentType == ContentType.SERIES }.thenByDescending { it.createdAtMillis })
            .take(limitPerSection)

        val christianMusic = published
            .filter {
                it.category == ContentCategory.MASIH_MUSIC ||
                    it.contentType == ContentType.MUSIC_VIDEO ||
                    it.contentType == ContentType.SONG ||
                    it.contentType == ContentType.PLAYLIST
            }
            .sortedWith(compareByDescending<CatalogItem> { it.isFeatured }.thenByDescending { it.createdAtMillis })
            .take(limitPerSection)

        val recommendationResult = buildRecommendations(
            items = published,
            myListIds = myListIds,
            watchHistory = watchHistory,
            continueWatching = continueWatching,
            limit = limitPerSection,
            personalization = personalization,
        )

        val recommendedMovies = if (recommendationResult.isPersonalized) {
            recommendationResult.items.filter { it.isMovieLike }.take(limitPerSection)
        } else {
            emptyList()
        }
        val recommendedSeries = if (recommendationResult.isPersonalized) {
            recommendationResult.items.filter { it.isSeriesLike }.take(limitPerSection)
        } else {
            emptyList()
        }
        val becauseYouWatched = if (personalization.personalizationEnabled) {
            val excludeIds = myListIds + continueWatching.map { it.contentId }.toSet()
            SmartPersonalizationPolicy.buildBecauseYouWatched(
                catalog = published,
                watchHistory = watchHistory,
                continueWatching = continueWatching,
                excludeContentIds = excludeIds,
                limit = limitPerSection,
            )
        } else {
            BecauseYouWatchedSection()
        }

        val facets = extractFilterFacets(items)
        val featuredList = published
            .filter { it.isFeatured }
            .ifEmpty { published.take(4) }
            .take(4)

        return HomeDiscoverySections(
            trendingNow = trendingNow,
            topRated = topRated,
            recentlyAdded = recentlyAdded,
            comingSoon = upcoming,
            recommended = recommendationResult,
            recommendedMovies = recommendedMovies,
            recommendedSeries = recommendedSeries,
            becauseYouWatched = becauseYouWatched,
            popularMovies = popularMovies,
            popularSeries = popularSeries,
            popularMoviesAndSeries = popularMoviesAndSeries,
            newEpisodes = newEpisodes,
            christianMovies = christianMovies,
            bibleStories = bibleStories,
            christianMusic = christianMusic,
            availableGenres = facets.genres,
            availableLanguages = facets.languages,
            featuredItems = featuredList,
        )
    }

    /**
     * Computes profile-specific recommendations strictly from the active profile's own activity.
     * Falls back to general available content (isPersonalized = false) when history is insufficient.
     */
    fun buildRecommendations(
        items: List<CatalogItem>,
        myListIds: Set<String>,
        watchHistory: List<ContinueWatchingEntry>,
        continueWatching: List<ContinueWatchingEntry>,
        limit: Int = 12,
        personalization: PersonalizationPreferences = PersonalizationPreferences(),
    ): RecommendationResult {
        if (items.isEmpty()) return RecommendationResult()

        if (!personalization.personalizationEnabled) {
            val fallback = items
                .sortedWith(compareByDescending<CatalogItem> { it.isFeatured }.thenByDescending { it.createdAtMillis })
                .take(limit)
            return RecommendationResult(
                items = fallback,
                isPersonalized = false,
                basisSummary = "Personalization is off · Showing general catalog picks",
            )
        }

        val normalizedPrefs = SmartPersonalizationPolicy.normalizePreferences(personalization)
        val byId = items.associateBy { it.contentId }
        val completedIds = watchHistory.filter { it.completed }.map { it.contentId }.toSet()
        val activeProgressIds = continueWatching.map { it.contentId }.toSet()
        val signalIds = myListIds + completedIds + watchHistory.map { it.contentId } + activeProgressIds

        if (signalIds.isEmpty() && !normalizedPrefs.hasExplicitTasteSignals) {
            val fallback = items
                .sortedWith(compareByDescending<CatalogItem> { it.isFeatured }.thenByDescending { it.createdAtMillis })
                .take(limit)
            return RecommendationResult(
                items = fallback,
                isPersonalized = false,
                basisSummary = "General picks until you watch or save titles",
            )
        }

        val genreAffinity = mutableMapOf<String, Int>()
        val languageAffinity = mutableMapOf<String, Int>()
        val categoryAffinity = mutableMapOf<ContentCategory, Int>()
        val preferredSeriesIds = mutableSetOf<String>()

        normalizedPrefs.preferredGenres.forEach { genre ->
            val key = genre.lowercase()
            genreAffinity[key] = (genreAffinity[key] ?: 0) + 4
        }
        normalizedPrefs.preferredLanguages.forEach { language ->
            val key = language.lowercase()
            languageAffinity[key] = (languageAffinity[key] ?: 0) + 3
        }

        signalIds.forEach { id ->
            val source = byId[id] ?: return@forEach
            val weight = when {
                id in myListIds -> 3
                id in activeProgressIds -> 3
                id in completedIds -> 2
                else -> 1
            }
            extractGenreTokens(source.genre).forEach { token ->
                val key = token.lowercase()
                genreAffinity[key] = (genreAffinity[key] ?: 0) + weight
            }
            if (source.language.isNotBlank()) {
                val langKey = source.language.trim().lowercase()
                languageAffinity[langKey] = (languageAffinity[langKey] ?: 0) + weight
            }
            categoryAffinity[source.category] = (categoryAffinity[source.category] ?: 0) + weight
            source.seriesId?.takeIf { it.isNotBlank() }?.let { preferredSeriesIds += it }
        }

        // Require at least one real affinity match inside catalog; otherwise return honest general picks
        if (genreAffinity.isEmpty() && languageAffinity.isEmpty() && categoryAffinity.isEmpty()) {
            val fallback = items
                .sortedWith(compareByDescending<CatalogItem> { it.isFeatured }.thenByDescending { it.createdAtMillis })
                .take(limit)
            return RecommendationResult(
                items = fallback,
                isPersonalized = false,
                basisSummary = "General picks until you watch or save titles",
            )
        }

        val candidates = items.filter {
            it.contentId !in completedIds && it.contentId !in myListIds && it.contentId !in activeProgressIds
        }
        val pool = candidates.ifEmpty { items }

        val scored = pool.mapNotNull { candidate ->
            var score = 0
            extractGenreTokens(candidate.genre).forEach { token ->
                score += (genreAffinity[token.lowercase()] ?: 0) * 3
            }
            if (candidate.language.isNotBlank()) {
                score += (languageAffinity[candidate.language.trim().lowercase()] ?: 0) * 2
            }
            score += (categoryAffinity[candidate.category] ?: 0)
            if (candidate.seriesId != null && candidate.seriesId in preferredSeriesIds && candidate.contentId !in completedIds) {
                score += 4
            }
            if (candidate.isTrending) score += 1
            if (score <= 0) null else candidate to score
        }.sortedWith(
            compareByDescending<Pair<CatalogItem, Int>> { it.second }
                .thenByDescending { it.first.createdAtMillis },
        ).map { it.first }.take(limit)

        if (scored.isEmpty()) {
            return RecommendationResult(
                items = items.sortedByDescending { it.createdAtMillis }.take(limit),
                isPersonalized = false,
                basisSummary = "General picks from the available catalog",
            )
        }

        val topGenre = genreAffinity.maxByOrNull { it.value }?.key
            ?.replaceFirstChar { it.uppercase() }
        val topLang = languageAffinity.maxByOrNull { it.value }?.key
            ?.replaceFirstChar { it.uppercase() }
        val reason = when {
            topGenre != null && topLang != null -> "Based on your $topGenre & $topLang activity"
            topGenre != null -> "Based on your interest in $topGenre"
            topLang != null -> "Based on your $topLang viewing activity"
            else -> "Based on your profile activity"
        }

        return RecommendationResult(
            items = scored,
            isPersonalized = true,
            basisSummary = reason,
        )
    }

    /**
     * Ranks similar content strictly by shared real metadata, excluding the current item.
     */
    fun computeSimilar(
        target: CatalogItem,
        allItems: List<CatalogItem>,
        limit: Int = 10,
    ): List<CatalogItem> {
        val targetGenres = extractGenreTokens(target.genre).map { it.lowercase() }.toSet()
        val targetLang = target.language.trim().lowercase()
        val targetCast = target.cast.map { it.trim().lowercase() }.filter { it.isNotEmpty() }.toSet()
        val targetDirector = target.director.ifBlank { target.artistOrCreator }.trim().lowercase()

        return allItems
            .asSequence()
            .filter { it.contentId != target.contentId }
            .mapNotNull { candidate ->
                var score = 0
                val candGenres = extractGenreTokens(candidate.genre).map { it.lowercase() }.toSet()
                val sharedGenres = targetGenres.intersect(candGenres)
                score += sharedGenres.size * 3

                if (targetLang.isNotEmpty() && candidate.language.trim().lowercase() == targetLang) {
                    score += 2
                }

                val candCast = candidate.cast.map { it.trim().lowercase() }.filter { it.isNotEmpty() }.toSet()
                score += targetCast.intersect(candCast).size * 4

                val candDirector = candidate.director.ifBlank { candidate.artistOrCreator }.trim().lowercase()
                if (targetDirector.isNotEmpty() && targetDirector == candDirector) {
                    score += 2
                }

                if (candidate.category == target.category) {
                    score += 1
                }

                if (score > 0) candidate to score else null
            }
            .sortedWith(
                compareByDescending<Pair<CatalogItem, Int>> { it.second }
                    .thenByDescending { it.first.createdAtMillis },
            )
            .map { it.first }
            .take(limit)
            .toList()
    }

    fun searchAndFilter(
        items: List<CatalogItem>,
        filters: SearchFilterState,
        page: Int = 1,
        pageSize: Int = DEFAULT_SEARCH_PAGE_SIZE,
    ): SearchResultPage {
        val cleanQuery = filters.query.trim().lowercase()
        val filtered = items.filter { item ->
            val categoryMatch = filters.selectedCategory == null || item.category == filters.selectedCategory
            val typeMatch = when (filters.mediaType) {
                MediaTypeFilter.ALL -> true
                MediaTypeFilter.MOVIES -> item.isMovieLike
                MediaTypeFilter.SERIES -> item.isSeriesLike
            }
            val langMatch = filters.language.isNullOrBlank() ||
                item.language.equals(filters.language.trim(), ignoreCase = true)
            val genreMatch = filters.genre.isNullOrBlank() ||
                extractGenreTokens(item.genre).any { it.equals(filters.genre.trim(), ignoreCase = true) }
            val yearMatch = filters.releaseYear == null || item.releaseYear == filters.releaseYear
            val ratingMatch = filters.contentRating.isNullOrBlank() ||
                item.ageRating.equals(filters.contentRating.trim(), ignoreCase = true)

            val queryMatch = cleanQuery.isEmpty() ||
                item.title.lowercase().contains(cleanQuery) ||
                item.description.lowercase().contains(cleanQuery) ||
                item.language.lowercase().contains(cleanQuery) ||
                item.genre.lowercase().contains(cleanQuery) ||
                item.director.lowercase().contains(cleanQuery) ||
                item.artistOrCreator.lowercase().contains(cleanQuery) ||
                item.cast.any { it.lowercase().contains(cleanQuery) } ||
                (item.releaseYear > 0 && item.releaseYear.toString() == cleanQuery)

            categoryMatch && typeMatch && langMatch && genreMatch && yearMatch && ratingMatch && queryMatch
        }.sortedWith(
            compareByDescending<CatalogItem> {
                if (cleanQuery.isNotEmpty() && it.title.lowercase().startsWith(cleanQuery)) 2
                else if (cleanQuery.isNotEmpty() && it.title.lowercase().contains(cleanQuery)) 1
                else 0
            }.thenByDescending { it.isTrending }.thenByDescending { it.createdAtMillis },
        )

        val safeLimit = (page.coerceAtLeast(1) * pageSize.coerceAtLeast(1))
        val visible = filtered.take(safeLimit)
        return SearchResultPage(
            visibleItems = visible,
            totalCount = filtered.size,
            hasMore = filtered.size > visible.size,
        )
    }

    fun buildSuggestions(
        query: String,
        items: List<CatalogItem>,
        limit: Int = 8,
    ): List<String> {
        val clean = query.trim().lowercase()
        if (clean.isEmpty()) {
            val facets = extractFilterFacets(items)
            return (facets.languages.take(3) + facets.genres.take(4) + items.take(2).map { it.title })
                .distinctBy { it.lowercase() }
                .take(limit)
        }
        val matches = linkedSetOf<String>()
        items.forEach { item ->
            if (item.title.lowercase().contains(clean)) matches += item.title
            if (item.director.isNotBlank() && item.director.lowercase().contains(clean)) matches += item.director
            item.cast.forEach { actor ->
                if (actor.lowercase().contains(clean)) matches += actor
            }
            extractGenreTokens(item.genre).forEach { g ->
                if (g.lowercase().contains(clean)) matches += g
            }
            if (item.language.isNotBlank() && item.language.lowercase().contains(clean)) matches += item.language
        }
        return matches.take(limit)
    }
}
