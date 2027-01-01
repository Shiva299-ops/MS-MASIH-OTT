package com.example.ui.tv.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.model.CatalogItem
import com.example.domain.model.ContentCategory
import com.example.domain.model.ContinueWatchingEntry
import com.example.ui.components.EmptyCatalogPanel
import com.example.ui.theme.ElevatedGraphiteNavy
import com.example.ui.theme.LogoBlueHighlight
import com.example.ui.theme.MetallicSilver
import com.example.ui.theme.NavyDivider
import com.example.ui.theme.SoftSilver
import com.example.ui.tv.TvDestination
import com.example.ui.tv.TvNavigationStateHolder
import com.example.ui.tv.tvFocusHighlight
import com.example.ui.viewmodel.HomeUiState
import com.example.ui.viewmodel.NewHotTab
import com.example.ui.viewmodel.NewHotUiState

/**
 * Dedicated Android TV / Google TV cinematic Home Screen.
 * Reuses HomeUiState and SmartDiscoveryEngine from the shared mobile/TV core.
 */
@Composable
fun TvHomeScreen(
    uiState: HomeUiState,
    allItems: List<CatalogItem>,
    navigationState: TvNavigationStateHolder,
    restoreFocusTrigger: Int,
    onWatchNow: (CatalogItem) -> Unit,
    onOpenDetail: (CatalogItem, String, String) -> Unit,
    onToggleMyList: (CatalogItem) -> Unit,
    onSelectGenre: (String) -> Unit,
    onRemoveContinueWatching: (String) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val heroFocusRequester = remember { FocusRequester() }
    val lastRow = remember(restoreFocusTrigger) {
        navigationState.getLastFocusedRow(TvDestination.HOME)
    }

    LaunchedEffect(restoreFocusTrigger, uiState.featuredItem?.contentId) {
        if (lastRow == null && uiState.featuredItem != null) {
            runCatching { heroFocusRequester.requestFocus() }
        }
    }

    val continueItems = remember(uiState.continueWatching, allItems) {
        val byId = allItems.associateBy { it.contentId }
        uiState.continueWatching.mapNotNull { entry ->
            byId[entry.contentId] ?: CatalogItem(
                contentId = entry.contentId,
                title = entry.title,
                category = entry.category,
                posterUrl = entry.posterUrl,
                thumbnailUrl = entry.thumbnailUrl,
                durationSeconds = (entry.durationMs / 1000L).coerceAtLeast(0L),
            )
        }
    }
    val progressMap = remember(uiState.continueWatching) {
        uiState.continueWatching.associateBy { it.contentId }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("tv_home_screen"),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(24.dp),
    ) {
        uiState.featuredItem?.let { hero ->
            item(key = "tv_hero") {
                val hasResume = progressMap[hero.contentId]?.let { it.positionMs > 10_000L && !it.completed } == true
                TvHeroBanner(
                    item = hero,
                    isSaved = uiState.myListIds.contains(hero.contentId),
                    hasResume = hasResume,
                    onWatchNow = { onWatchNow(hero) },
                    onMoreInfo = { onOpenDetail(hero, "hero", hero.contentId) },
                    onToggleMyList = { onToggleMyList(hero) },
                    primaryFocusRequester = heroFocusRequester,
                )
            }
        }

        if (continueItems.isNotEmpty()) {
            item(key = "tv_row_continue") {
                TvHorizontalShelf(
                    title = stringResource(R.string.section_continue_watching),
                    rowKey = "continue_watching",
                    items = continueItems,
                    restoredItemKey = navigationState.getRestoredItemKey(TvDestination.HOME, "continue_watching"),
                    shouldRestoreRow = lastRow == "continue_watching" && restoreFocusTrigger > 0,
                    onItemFocused = { row, itemKey -> navigationState.rememberFocus(TvDestination.HOME, row, itemKey) },
                    onItemClick = { item, row, itemKey -> onOpenDetail(item, row, itemKey) },
                    progressMap = progressMap,
                    onRemoveItem = { item -> onRemoveContinueWatching(item.contentId) },
                    showRemainingTime = true,
                )
            }
        }

        if (uiState.recentlyWatched.isNotEmpty()) {
            val byId = allItems.associateBy { it.contentId }
            val recentItems = uiState.recentlyWatched.map { entry ->
                byId[entry.contentId] ?: CatalogItem(
                    contentId = entry.contentId,
                    title = entry.title,
                    category = entry.category,
                    posterUrl = entry.posterUrl,
                    thumbnailUrl = entry.thumbnailUrl,
                    durationSeconds = (entry.durationMs / 1000L).coerceAtLeast(0L),
                )
            }
            val recentProgressMap = uiState.recentlyWatched.associateBy { it.contentId }
            item(key = "tv_row_recently_watched") {
                TvHorizontalShelf(
                    title = stringResource(R.string.section_recently_watched),
                    rowKey = "recently_watched",
                    items = recentItems,
                    restoredItemKey = navigationState.getRestoredItemKey(TvDestination.HOME, "recently_watched"),
                    shouldRestoreRow = lastRow == "recently_watched" && restoreFocusTrigger > 0,
                    onItemFocused = { row, itemKey -> navigationState.rememberFocus(TvDestination.HOME, row, itemKey) },
                    onItemClick = { item, row, itemKey -> onOpenDetail(item, row, itemKey) },
                    progressMap = recentProgressMap,
                )
            }
        }

        if (uiState.discovery.trendingNow.isNotEmpty()) {
            item(key = "tv_row_trending") {
                TvHorizontalShelf(
                    title = stringResource(R.string.section_trending_now),
                    rowKey = "trending",
                    items = uiState.discovery.trendingNow,
                    restoredItemKey = navigationState.getRestoredItemKey(TvDestination.HOME, "trending"),
                    shouldRestoreRow = lastRow == "trending" && restoreFocusTrigger > 0,
                    onItemFocused = { row, itemKey -> navigationState.rememberFocus(TvDestination.HOME, row, itemKey) },
                    onItemClick = { item, row, itemKey -> onOpenDetail(item, row, itemKey) },
                    subtitle = uiState.discovery.recommended.basisSummary,
                )
            }
        }

        if (uiState.discovery.becauseYouWatched.isAvailable) {
            item(key = "tv_row_because_you_watched") {
                TvHorizontalShelf(
                    title = stringResource(
                        R.string.section_because_you_watched,
                        uiState.discovery.becauseYouWatched.anchorTitle,
                    ),
                    subtitle = uiState.discovery.becauseYouWatched.basisSummary,
                    rowKey = "because_you_watched",
                    items = uiState.discovery.becauseYouWatched.items,
                    restoredItemKey = navigationState.getRestoredItemKey(TvDestination.HOME, "because_you_watched"),
                    shouldRestoreRow = lastRow == "because_you_watched" && restoreFocusTrigger > 0,
                    onItemFocused = { row, itemKey -> navigationState.rememberFocus(TvDestination.HOME, row, itemKey) },
                    onItemClick = { item, row, itemKey -> onOpenDetail(item, row, itemKey) },
                    modifier = Modifier.testTag("tv_because_you_watched_section"),
                )
            }
        }

        if (uiState.discovery.recommended.isPersonalized && uiState.discovery.recommendedMovies.isNotEmpty()) {
            item(key = "tv_row_recommended_movies") {
                TvHorizontalShelf(
                    title = stringResource(R.string.section_recommended_movies),
                    rowKey = "recommended_movies",
                    items = uiState.discovery.recommendedMovies,
                    restoredItemKey = navigationState.getRestoredItemKey(TvDestination.HOME, "recommended_movies"),
                    shouldRestoreRow = lastRow == "recommended_movies" && restoreFocusTrigger > 0,
                    onItemFocused = { row, itemKey -> navigationState.rememberFocus(TvDestination.HOME, row, itemKey) },
                    onItemClick = { item, row, itemKey -> onOpenDetail(item, row, itemKey) },
                    modifier = Modifier.testTag("tv_recommended_movies_section"),
                )
            }
        }

        if (uiState.discovery.recommended.isPersonalized && uiState.discovery.recommendedSeries.isNotEmpty()) {
            item(key = "tv_row_recommended_series") {
                TvHorizontalShelf(
                    title = stringResource(R.string.section_recommended_series),
                    rowKey = "recommended_series",
                    items = uiState.discovery.recommendedSeries,
                    restoredItemKey = navigationState.getRestoredItemKey(TvDestination.HOME, "recommended_series"),
                    shouldRestoreRow = lastRow == "recommended_series" && restoreFocusTrigger > 0,
                    onItemFocused = { row, itemKey -> navigationState.rememberFocus(TvDestination.HOME, row, itemKey) },
                    onItemClick = { item, row, itemKey -> onOpenDetail(item, row, itemKey) },
                    modifier = Modifier.testTag("tv_recommended_series_section"),
                )
            }
        }

        if (uiState.discovery.recentlyAdded.isNotEmpty()) {
            item(key = "tv_row_recent") {
                TvHorizontalShelf(
                    title = stringResource(R.string.section_recently_added),
                    rowKey = "recently_added",
                    items = uiState.discovery.recentlyAdded,
                    restoredItemKey = navigationState.getRestoredItemKey(TvDestination.HOME, "recently_added"),
                    shouldRestoreRow = lastRow == "recently_added" && restoreFocusTrigger > 0,
                    onItemFocused = { row, itemKey -> navigationState.rememberFocus(TvDestination.HOME, row, itemKey) },
                    onItemClick = { item, row, itemKey -> onOpenDetail(item, row, itemKey) },
                )
            }
        }

        if (uiState.discovery.christianMovies.isNotEmpty()) {
            item(key = "tv_row_movies") {
                TvHorizontalShelf(
                    title = stringResource(R.string.section_christian_movies),
                    rowKey = "movies",
                    items = uiState.discovery.christianMovies,
                    restoredItemKey = navigationState.getRestoredItemKey(TvDestination.HOME, "movies"),
                    shouldRestoreRow = lastRow == "movies" && restoreFocusTrigger > 0,
                    onItemFocused = { row, itemKey -> navigationState.rememberFocus(TvDestination.HOME, row, itemKey) },
                    onItemClick = { item, row, itemKey -> onOpenDetail(item, row, itemKey) },
                )
            }
        }

        if (uiState.discovery.bibleStories.isNotEmpty() || uiState.discovery.popularSeries.isNotEmpty()) {
            val seriesItems = (uiState.discovery.popularSeries + uiState.discovery.bibleStories).distinctBy { it.contentId }
            item(key = "tv_row_series") {
                TvHorizontalShelf(
                    title = stringResource(R.string.section_series),
                    rowKey = "series",
                    items = seriesItems,
                    restoredItemKey = navigationState.getRestoredItemKey(TvDestination.HOME, "series"),
                    shouldRestoreRow = lastRow == "series" && restoreFocusTrigger > 0,
                    onItemFocused = { row, itemKey -> navigationState.rememberFocus(TvDestination.HOME, row, itemKey) },
                    onItemClick = { item, row, itemKey -> onOpenDetail(item, row, itemKey) },
                )
            }
        }

        if (uiState.discovery.newEpisodes.isNotEmpty()) {
            item(key = "tv_row_episodes") {
                TvHorizontalShelf(
                    title = stringResource(R.string.section_new_episodes),
                    rowKey = "new_episodes",
                    items = uiState.discovery.newEpisodes,
                    restoredItemKey = navigationState.getRestoredItemKey(TvDestination.HOME, "new_episodes"),
                    shouldRestoreRow = lastRow == "new_episodes" && restoreFocusTrigger > 0,
                    onItemFocused = { row, itemKey -> navigationState.rememberFocus(TvDestination.HOME, row, itemKey) },
                    onItemClick = { item, row, itemKey -> onOpenDetail(item, row, itemKey) },
                )
            }
        }

        if (uiState.discovery.recommended.items.isNotEmpty()) {
            item(key = "tv_row_recommended") {
                TvHorizontalShelf(
                    title = stringResource(
                        if (uiState.discovery.recommended.isPersonalized) {
                            R.string.section_recommended_for_you
                        } else {
                            R.string.section_available_picks
                        },
                    ),
                    rowKey = "recommended",
                    items = uiState.discovery.recommended.items,
                    restoredItemKey = navigationState.getRestoredItemKey(TvDestination.HOME, "recommended"),
                    shouldRestoreRow = lastRow == "recommended" && restoreFocusTrigger > 0,
                    onItemFocused = { row, itemKey -> navigationState.rememberFocus(TvDestination.HOME, row, itemKey) },
                    onItemClick = { item, row, itemKey -> onOpenDetail(item, row, itemKey) },
                    subtitle = uiState.discovery.recommended.basisSummary,
                )
            }
        }

        if (uiState.discovery.becauseYouWatched.isAvailable) {
            item(key = "tv_row_because_you_watched") {
                TvHorizontalShelf(
                    title = stringResource(
                        R.string.section_because_you_watched,
                        uiState.discovery.becauseYouWatched.anchorTitle,
                    ),
                    subtitle = uiState.discovery.becauseYouWatched.basisSummary,
                    rowKey = "because_you_watched",
                    items = uiState.discovery.becauseYouWatched.items,
                    restoredItemKey = navigationState.getRestoredItemKey(TvDestination.HOME, "because_you_watched"),
                    shouldRestoreRow = lastRow == "because_you_watched" && restoreFocusTrigger > 0,
                    onItemFocused = { row, itemKey -> navigationState.rememberFocus(TvDestination.HOME, row, itemKey) },
                    onItemClick = { item, row, itemKey -> onOpenDetail(item, row, itemKey) },
                    modifier = Modifier.testTag("tv_because_you_watched_section"),
                )
            }
        }

        if (uiState.discovery.recommended.isPersonalized && uiState.discovery.recommendedMovies.isNotEmpty()) {
            item(key = "tv_row_recommended_movies") {
                TvHorizontalShelf(
                    title = stringResource(R.string.section_recommended_movies),
                    rowKey = "recommended_movies",
                    items = uiState.discovery.recommendedMovies,
                    restoredItemKey = navigationState.getRestoredItemKey(TvDestination.HOME, "recommended_movies"),
                    shouldRestoreRow = lastRow == "recommended_movies" && restoreFocusTrigger > 0,
                    onItemFocused = { row, itemKey -> navigationState.rememberFocus(TvDestination.HOME, row, itemKey) },
                    onItemClick = { item, row, itemKey -> onOpenDetail(item, row, itemKey) },
                    modifier = Modifier.testTag("tv_recommended_movies_section"),
                )
            }
        }

        if (uiState.discovery.recommended.isPersonalized && uiState.discovery.recommendedSeries.isNotEmpty()) {
            item(key = "tv_row_recommended_series") {
                TvHorizontalShelf(
                    title = stringResource(R.string.section_recommended_series),
                    rowKey = "recommended_series",
                    items = uiState.discovery.recommendedSeries,
                    restoredItemKey = navigationState.getRestoredItemKey(TvDestination.HOME, "recommended_series"),
                    shouldRestoreRow = lastRow == "recommended_series" && restoreFocusTrigger > 0,
                    onItemFocused = { row, itemKey -> navigationState.rememberFocus(TvDestination.HOME, row, itemKey) },
                    onItemClick = { item, row, itemKey -> onOpenDetail(item, row, itemKey) },
                    modifier = Modifier.testTag("tv_recommended_series_section"),
                )
            }
        }

        if (uiState.discovery.availableGenres.isNotEmpty()) {
            item(key = "tv_row_genres") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = stringResource(R.string.tv_browse_all_genres),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MetallicSilver,
                        modifier = Modifier.padding(horizontal = 4.dp),
                    )
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 4.dp),
                    ) {
                        items(uiState.discovery.availableGenres) { genre ->
                            TvFilterPill(
                                label = genre,
                                selected = false,
                                onClick = { onSelectGenre(genre) },
                                testTag = "tv_home_genre_${genre.lowercase().replace(" ", "_")}",
                            )
                        }
                    }
                }
            }
        }

        if (uiState.featuredItem == null && allItems.isEmpty()) {
            item(key = "tv_home_empty") {
                EmptyCatalogPanel(
                    title = "Catalogue Unavailable",
                    message = "Connect your MS Masih Play content source to load Movies, Series, and Worship Music.",
                    icon = Icons.Rounded.Movie,
                )
            }
        }
    }
}

/**
 * TV New & Hot screen with D-pad tab bar reusing shared NewHotUiState.
 */
@Composable
fun TvNewHotScreen(
    uiState: NewHotUiState,
    onSelectTab: (NewHotTab) -> Unit,
    onOpenDetail: (CatalogItem) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp, vertical = 14.dp)
            .testTag("tv_new_hot_screen"),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(
            text = stringResource(R.string.nav_new_hot),
            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
            color = MetallicSilver,
        )
        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            items(NewHotTab.entries) { tab ->
                TvFilterPill(
                    label = tab.label,
                    selected = uiState.selectedTab == tab,
                    onClick = { onSelectTab(tab) },
                    testTag = "tv_newhot_tab_${tab.name.lowercase()}",
                )
            }
        }
        TvContentGrid(
            items = uiState.items,
            emptyMessage = stringResource(R.string.tv_no_results),
            onOpenDetail = onOpenDetail,
        )
    }
}

/**
 * Reusable TV catalog grid screen for Movies, Series, and My List.
 */
@Composable
fun TvCatalogGridScreen(
    title: String,
    items: List<CatalogItem>,
    emptyMessage: String,
    onOpenDetail: (CatalogItem) -> Unit,
    testTag: String,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp, vertical = 14.dp)
            .testTag(testTag),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
            color = MetallicSilver,
        )
        TvContentGrid(
            items = items,
            emptyMessage = emptyMessage,
            onOpenDetail = onOpenDetail,
        )
    }
}

/**
 * Dedicated TV Genre Browsing screen with real genres extracted from catalogue metadata.
 */
@Composable
fun TvGenreBrowseScreen(
    genres: List<String>,
    selectedGenre: String?,
    matchingItems: List<CatalogItem>,
    onSelectGenre: (String?) -> Unit,
    onOpenDetail: (CatalogItem) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp, vertical = 14.dp)
            .testTag("tv_genre_screen"),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(
            text = stringResource(R.string.tv_browse_all_genres),
            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
            color = MetallicSilver,
        )
        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            item(key = "all_genres") {
                TvFilterPill(
                    label = "All",
                    selected = selectedGenre == null,
                    onClick = { onSelectGenre(null) },
                    testTag = "tv_genre_all",
                )
            }
            items(genres) { genre ->
                TvFilterPill(
                    label = genre,
                    selected = selectedGenre.equals(genre, ignoreCase = true),
                    onClick = { onSelectGenre(genre) },
                    testTag = "tv_genre_${genre.lowercase().replace(" ", "_")}",
                )
            }
        }
        TvContentGrid(
            items = matchingItems,
            emptyMessage = stringResource(R.string.tv_no_results),
            onOpenDetail = onOpenDetail,
        )
    }
}

@Composable
fun TvContentGrid(
    items: List<CatalogItem>,
    emptyMessage: String,
    onOpenDetail: (CatalogItem) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (items.isEmpty()) {
        Box(
            modifier = modifier.fillMaxSize(),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = emptyMessage,
                style = MaterialTheme.typography.bodyLarge,
                color = SoftSilver,
            )
        }
        return
    }
    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = 216.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        contentPadding = PaddingValues(vertical = 6.dp),
        modifier = modifier.fillMaxSize(),
    ) {
        items(items, key = { it.contentId }) { item ->
            TvMediaCard(
                item = item,
                onClick = { onOpenDetail(item) },
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
fun TvSimpleActionTile(
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier,
) {
    Surface(
        color = ElevatedGraphiteNavy,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, NavyDivider),
        modifier = modifier
            .fillMaxWidth()
            .tvFocusHighlight(
                shape = RoundedCornerShape(14.dp),
                focusedScale = 1.02f,
                customFocusedColor = LogoBlueHighlight,
            )
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .testTag(testTag),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = MetallicSilver,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = SoftSilver,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
