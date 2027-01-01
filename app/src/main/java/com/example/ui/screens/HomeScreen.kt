package com.example.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsNone
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.SuggestionChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.domain.model.BackendState
import com.example.domain.model.CatalogItem
import com.example.domain.model.ContentCategory
import com.example.ui.components.BackendStatusBanner
import com.example.ui.components.EpisodeWideCard
import com.example.ui.components.ElectricPrimaryButton
import com.example.ui.components.LocalPreviewMicroBadge
import com.example.ui.components.MediaPosterCard
import com.example.ui.components.NavySecondaryButton
import com.example.ui.components.RankedPosterCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.SquareMusicCard
import com.example.ui.components.WideContinueCard
import com.example.ui.components.resolveCatalogBackdrop
import com.example.ui.components.resolveWideModel
import com.example.ui.components.resolvePosterModel
import com.example.ui.theme.CardNavy
import com.example.ui.theme.DeepNavy
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.LightBlue
import com.example.ui.theme.MidnightBlack
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SlateDivider
import com.example.ui.theme.SoftBlueGray
import com.example.ui.viewmodel.HomeUiState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun HomeScreen(
    uiState: HomeUiState,
    onSelectCategoryFilter: (ContentCategory?) -> Unit,
    onWatchNow: (CatalogItem?) -> Unit,
    onToggleHeroMyList: (CatalogItem?) -> Unit,
    onOpenItem: (String) -> Unit,
    onResumeItem: (String) -> Unit,
    onToggleMyList: (CatalogItem) -> Unit,
    onOpenSetupStatus: () -> Unit,
    onRetryBackend: () -> Unit,
    onBrowseGenre: (String) -> Unit = {},
    onBrowseLanguage: (String) -> Unit = {},
    onToggleReminder: (CatalogItem) -> Unit = {},
    onOpenWatchHistory: () -> Unit = {},
    onRemoveContinueWatching: (String) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .testTag("home_screen"),
        contentPadding = PaddingValues(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(22.dp),
    ) {
        // Category Navigation Chips
        item(key = "category_chips") {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                item {
                    FilterChip(
                        selected = uiState.selectedFilter == null,
                        onClick = { onSelectCategoryFilter(null) },
                        label = { Text("All") },
                        modifier = Modifier.height(48.dp),
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primary,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                            containerColor = MaterialTheme.colorScheme.surfaceContainer,
                            labelColor = MaterialTheme.colorScheme.onSurface,
                        ),
                    )
                }
                items(ContentCategory.entries) { category ->
                    FilterChip(
                        selected = uiState.selectedFilter == category,
                        onClick = { onSelectCategoryFilter(category) },
                        label = { Text(category.shortLabel) },
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("home_chip_${category.id}"),
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primary,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                            containerColor = MaterialTheme.colorScheme.surfaceContainer,
                            labelColor = MaterialTheme.colorScheme.onSurface,
                        ),
                    )
                }
            }
        }

        // Featured Cinematic HorizontalPager Banner
        item(key = "hero_banner") {
            FeaturedHeroPager(
                featuredItems = uiState.featuredItems,
                myListIds = uiState.myListIds,
                onWatchNow = onWatchNow,
                onToggleMyList = onToggleHeroMyList,
                onMoreInfo = onOpenItem,
            )
        }

        // Honest Local Preview / Firebase Configuration / Error Status Banner
        if (uiState.backendState is BackendState.LocalPreview ||
            uiState.backendState is BackendState.NotConfigured ||
            uiState.backendState is BackendState.Error
        ) {
            item(key = "backend_status") {
                BackendStatusBanner(
                    state = uiState.backendState,
                    onRetry = onRetryBackend,
                    onOpenSetup = onOpenSetupStatus,
                )
            }
        }

        if (uiState.backendState is BackendState.Loading) {
            item(key = "loading_state") {
                Box(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 18.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                }
            }
        }

        // 2. Continue Watching (Profile-scoped Room Progress)
        if (uiState.continueWatching.isNotEmpty()) {
            item(key = "continue_watching") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SectionHeader(
                        title = stringResource(R.string.section_continue_watching),
                        actionLabel = stringResource(R.string.action_view_all),
                        onActionClick = onOpenWatchHistory,
                    )
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        items(uiState.continueWatching, key = { it.contentId }) { entry ->
                            WideContinueCard(
                                entry = entry,
                                onClick = { onResumeItem(entry.contentId) },
                                onRemove = { onRemoveContinueWatching(entry.contentId) },
                            )
                        }
                    }
                }
            }
        }

        // 5b. Because You Watched (strictly derived from real history/continue-watching + catalog metadata)
        if (discovery.becauseYouWatched.isAvailable) {
            item(key = "because_you_watched") {
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.testTag("because_you_watched_section"),
                ) {
                    SectionHeader(
                        title = stringResource(
                            R.string.section_because_you_watched,
                            discovery.becauseYouWatched.anchorTitle,
                        ),
                    )
                    if (discovery.becauseYouWatched.basisSummary.isNotBlank()) {
                        Text(
                            text = discovery.becauseYouWatched.basisSummary,
                            style = MaterialTheme.typography.labelSmall,
                            color = SoftBlueGray,
                            modifier = Modifier.padding(horizontal = 16.dp),
                        )
                    }
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        items(discovery.becauseYouWatched.items, key = { "byw_${it.contentId}" }) { item ->
                            MediaPosterCard(
                                item = item,
                                isSaved = uiState.myListIds.contains(item.contentId),
                                onClick = { onOpenItem(item.contentId) },
                                onToggleSave = { onToggleMyList(item) },
                            )
                        }
                    }
                }
            }
        }

        // 5c. Personalized Movies & Series shelves
        if (discovery.recommended.isPersonalized && discovery.recommendedMovies.isNotEmpty()) {
            item(key = "recommended_movies") {
                Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.testTag("recommended_movies_section"),
                ) {
                    SectionHeader(title = stringResource(R.string.section_recommended_movies))
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        items(discovery.recommendedMovies, key = { "rec_mov_${it.contentId}" }) { item ->
                            MediaPosterCard(
                                item = item,
                                isSaved = uiState.myListIds.contains(item.contentId),
                                onClick = { onOpenItem(item.contentId) },
                                onToggleSave = { onToggleMyList(item) },
                            )
                        }
                    }
                }
            }
        }

        if (discovery.recommended.isPersonalized && discovery.recommendedSeries.isNotEmpty()) {
            item(key = "recommended_series") {
                Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.testTag("recommended_series_section"),
                ) {
                    SectionHeader(title = stringResource(R.string.section_recommended_series))
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        items(discovery.recommendedSeries, key = { "rec_ser_${it.contentId}" }) { item ->
                            MediaPosterCard(
                                item = item,
                                isSaved = uiState.myListIds.contains(item.contentId),
                                onClick = { onOpenItem(item.contentId) },
                                onToggleSave = { onToggleMyList(item) },
                            )
                        }
                    }
                }
            }
        }

        // 2b. Recently Watched (Profile-scoped Watch History distinct from Continue Watching)
        if (uiState.recentlyWatched.isNotEmpty()) {
            item(key = "recently_watched") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SectionHeader(
                        title = stringResource(R.string.section_recently_watched),
                        actionLabel = stringResource(R.string.action_view_all),
                        onActionClick = onOpenWatchHistory,
                    )
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        items(uiState.recentlyWatched, key = { "recent_${it.contentId}" }) { entry ->
                            WideContinueCard(
                                entry = entry,
                                onClick = { onOpenItem(entry.contentId) },
                            )
                        }
                    }
                }
            }
        }

        val discovery = uiState.discovery

        // 3. Trending (only explicitly flagged items — zero fabrication)
        if (discovery.trendingNow.isNotEmpty()) {
            item(key = "trending_now") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SectionHeader(title = stringResource(R.string.section_trending_now))
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        itemsIndexed(discovery.trendingNow, key = { _, item -> item.contentId }) { index, item ->
                            RankedPosterCard(
                                rank = index + 1,
                                item = item,
                                isSaved = uiState.myListIds.contains(item.contentId),
                                onClick = { onOpenItem(item.contentId) },
                                onToggleSave = { onToggleMyList(item) },
                            )
                        }
                    }
                }
            }
        }

        // 4. Recently Added
        if (discovery.recentlyAdded.isNotEmpty()) {
            item(key = "recently_added") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SectionHeader(title = stringResource(R.string.section_recently_added))
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        items(discovery.recentlyAdded, key = { it.contentId }) { item ->
                            MediaPosterCard(
                                item = item,
                                isSaved = uiState.myListIds.contains(item.contentId),
                                onClick = { onOpenItem(item.contentId) },
                                onToggleSave = { onToggleMyList(item) },
                            )
                        }
                    }
                }
            }
        }

        // 5. Recommended For You (profile-specific; honest label for new profiles with no history)
        if (discovery.recommended.items.isNotEmpty()) {
            item(key = "recommended_for_you") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SectionHeader(
                        title = if (discovery.recommended.isPersonalized) {
                            stringResource(R.string.section_recommended_for_you)
                        } else {
                            stringResource(R.string.section_available_picks)
                        },
                    )
                    if (discovery.recommended.basisSummary.isNotBlank()) {
                        Text(
                            text = discovery.recommended.basisSummary,
                            style = MaterialTheme.typography.labelSmall,
                            color = SoftBlueGray,
                            modifier = Modifier.padding(horizontal = 16.dp),
                        )
                    }
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        items(discovery.recommended.items, key = { it.contentId }) { item ->
                            MediaPosterCard(
                                item = item,
                                isSaved = uiState.myListIds.contains(item.contentId),
                                onClick = { onOpenItem(item.contentId) },
                                onToggleSave = { onToggleMyList(item) },
                            )
                        }
                    }
                }
            }
        }

        // 5b. Because You Watched (strictly derived from real history/continue-watching + catalog metadata)
        if (discovery.becauseYouWatched.isAvailable) {
            item(key = "because_you_watched") {
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.testTag("because_you_watched_section"),
                ) {
                    SectionHeader(
                        title = stringResource(
                            R.string.section_because_you_watched,
                            discovery.becauseYouWatched.anchorTitle,
                        ),
                    )
                    if (discovery.becauseYouWatched.basisSummary.isNotBlank()) {
                        Text(
                            text = discovery.becauseYouWatched.basisSummary,
                            style = MaterialTheme.typography.labelSmall,
                            color = SoftBlueGray,
                            modifier = Modifier.padding(horizontal = 16.dp),
                        )
                    }
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        items(discovery.becauseYouWatched.items, key = { "byw_${it.contentId}" }) { item ->
                            MediaPosterCard(
                                item = item,
                                isSaved = uiState.myListIds.contains(item.contentId),
                                onClick = { onOpenItem(item.contentId) },
                                onToggleSave = { onToggleMyList(item) },
                            )
                        }
                    }
                }
            }
        }

        // 5c. Personalized Movies & Series shelves
        if (discovery.recommended.isPersonalized && discovery.recommendedMovies.isNotEmpty()) {
            item(key = "recommended_movies") {
                Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.testTag("recommended_movies_section"),
                ) {
                    SectionHeader(title = stringResource(R.string.section_recommended_movies))
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        items(discovery.recommendedMovies, key = { "rec_mov_${it.contentId}" }) { item ->
                            MediaPosterCard(
                                item = item,
                                isSaved = uiState.myListIds.contains(item.contentId),
                                onClick = { onOpenItem(item.contentId) },
                                onToggleSave = { onToggleMyList(item) },
                            )
                        }
                    }
                }
            }
        }

        if (discovery.recommended.isPersonalized && discovery.recommendedSeries.isNotEmpty()) {
            item(key = "recommended_series") {
                Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.testTag("recommended_series_section"),
                ) {
                    SectionHeader(title = stringResource(R.string.section_recommended_series))
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        items(discovery.recommendedSeries, key = { "rec_ser_${it.contentId}" }) { item ->
                            MediaPosterCard(
                                item = item,
                                isSaved = uiState.myListIds.contains(item.contentId),
                                onClick = { onOpenItem(item.contentId) },
                                onToggleSave = { onToggleMyList(item) },
                            )
                        }
                    }
                }
            }
        }

        // 6. Popular Movies & Series (only explicitly flagged/featured/trending items)
        if (discovery.popularMoviesAndSeries.isNotEmpty()) {
            item(key = "popular_movies_series") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SectionHeader(title = stringResource(R.string.section_popular_movies_series))
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        items(discovery.popularMoviesAndSeries, key = { it.contentId }) { item ->
                            MediaPosterCard(
                                item = item,
                                isSaved = uiState.myListIds.contains(item.contentId),
                                onClick = { onOpenItem(item.contentId) },
                                onToggleSave = { onToggleMyList(item) },
                            )
                        }
                    }
                }
            }
        }

        // Top Rated (STRICTLY hidden until real numeric ratings exist in backend catalog)
        if (discovery.topRated.isNotEmpty()) {
            item(key = "top_rated") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SectionHeader(title = stringResource(R.string.section_top_rated))
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        items(discovery.topRated, key = { it.contentId }) { item ->
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                MediaPosterCard(
                                    item = item,
                                    isSaved = uiState.myListIds.contains(item.contentId),
                                    onClick = { onOpenItem(item.contentId) },
                                    onToggleSave = { onToggleMyList(item) },
                                )
                                item.ratingScore?.let { score ->
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                        modifier = Modifier.padding(horizontal = 2.dp),
                                    ) {
                                        Icon(Icons.Rounded.Star, contentDescription = null, tint = LightBlue, modifier = Modifier.size(13.dp))
                                        Text(
                                            text = String.format(Locale.US, "%.1f", score),
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                            color = LightBlue,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // 7. New Episodes
        if (discovery.newEpisodes.isNotEmpty()) {
            item(key = "new_episodes") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SectionHeader(title = stringResource(R.string.section_new_episodes))
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        items(discovery.newEpisodes, key = { it.contentId }) { episode ->
                            EpisodeWideCard(item = episode, onClick = { onOpenItem(episode.contentId) })
                        }
                    }
                }
            }
        }

        // 8. Christian Movies
        if (discovery.christianMovies.isNotEmpty()) {
            item(key = "christian_movies") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SectionHeader(title = stringResource(R.string.section_christian_movies))
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        items(discovery.christianMovies, key = { it.contentId }) { item ->
                            MediaPosterCard(
                                item = item,
                                isSaved = uiState.myListIds.contains(item.contentId),
                                onClick = { onOpenItem(item.contentId) },
                                onToggleSave = { onToggleMyList(item) },
                            )
                        }
                    }
                }
            }
        }

        // 9. Bible Stories
        if (discovery.bibleStories.isNotEmpty()) {
            item(key = "bible_stories") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SectionHeader(title = stringResource(R.string.section_bible_stories))
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        items(discovery.bibleStories, key = { it.contentId }) { item ->
                            MediaPosterCard(
                                item = item,
                                isSaved = uiState.myListIds.contains(item.contentId),
                                onClick = { onOpenItem(item.contentId) },
                                onToggleSave = { onToggleMyList(item) },
                            )
                        }
                    }
                }
            }
        }

        // 10. Christian Music
        if (discovery.christianMusic.isNotEmpty()) {
            item(key = "christian_music") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SectionHeader(title = stringResource(R.string.section_christian_music))
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        items(discovery.christianMusic, key = { it.contentId }) { item ->
                            SquareMusicCard(item = item, onClick = { onOpenItem(item.contentId) })
                        }
                    }
                }
            }
        }

        // 11. Coming Soon (no fabricated dates; optional Remind Me toggle)
        if (discovery.comingSoon.isNotEmpty()) {
            item(key = "coming_soon") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SectionHeader(title = stringResource(R.string.section_coming_soon))
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        items(discovery.comingSoon, key = { it.contentId }) { upcoming ->
                            ComingSoonCard(
                                item = upcoming,
                                isReminded = uiState.reminderIds.contains(upcoming.contentId),
                                onOpen = { onOpenItem(upcoming.contentId) },
                                onToggleReminder = { onToggleReminder(upcoming) },
                            )
                        }
                    }
                }
            }
        }

        // Browse By Genre (taps jump straight to Search pre-filtered by genre)
        if (discovery.availableGenres.isNotEmpty()) {
            item(key = "browse_by_genre") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SectionHeader(title = stringResource(R.string.section_browse_by_genre))
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        items(discovery.availableGenres, key = { "genre_$it" }) { genre ->
                            SuggestionChip(
                                onClick = { onBrowseGenre(genre) },
                                label = { Text(genre, maxLines = 1) },
                                modifier = Modifier.height(48.dp).testTag("browse_genre_$genre"),
                                colors = SuggestionChipDefaults.suggestionChipColors(
                                    containerColor = CardNavy,
                                    labelColor = PureWhite,
                                ),
                                border = BorderStroke(0.75.dp, SlateDivider),
                            )
                        }
                    }
                }
            }
        }

        // Browse By Language (taps jump straight to Search pre-filtered by language)
        if (discovery.availableLanguages.isNotEmpty()) {
            item(key = "browse_by_language") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SectionHeader(title = stringResource(R.string.section_browse_by_language))
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        items(discovery.availableLanguages, key = { "lang_$it" }) { lang ->
                            SuggestionChip(
                                onClick = { onBrowseLanguage(lang) },
                                label = { Text(lang, maxLines = 1) },
                                modifier = Modifier.height(48.dp).testTag("browse_language_$lang"),
                                colors = SuggestionChipDefaults.suggestionChipColors(
                                    containerColor = DeepNavy,
                                    labelColor = LightBlue,
                                ),
                                border = BorderStroke(0.75.dp, ElectricBlue.copy(alpha = 0.5f)),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ComingSoonCard(
    item: CatalogItem,
    isReminded: Boolean,
    onOpen: () -> Unit,
    onToggleReminder: () -> Unit,
) {
    val dateLabel = item.expectedReleaseDateMillis?.takeIf { it > 0L }?.let { millis ->
        SimpleDateFormat("dd MMM yyyy", Locale.US).format(Date(millis))
    }
    val fallbackRes = resolveCatalogBackdrop(item)
    val previewPainter = if (LocalInspectionMode.current) painterResource(fallbackRes) else null

    Surface(
        modifier = Modifier
            .width(172.dp)
            .clip(RoundedCornerShape(14.dp))
            .testTag("coming_soon_card_${item.contentId}"),
        onClick = onOpen,
        shape = RoundedCornerShape(14.dp),
        color = CardNavy,
        border = BorderStroke(0.75.dp, SlateDivider),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 10f)
                    .background(DeepNavy),
            ) {
                AsyncImage(
                    model = resolvePosterModel(item),
                    contentDescription = item.title,
                    placeholder = previewPainter,
                    error = previewPainter,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
                if (item.isLocalPreview) {
                    LocalPreviewMicroBadge(
                        modifier = Modifier.align(Alignment.TopStart).padding(6.dp),
                    )
                }
            }
            Column(
                modifier = Modifier.padding(horizontal = 10.dp).padding(bottom = 10.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = if (item.isSeriesLike) "SERIES" else "MOVIE",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = LightBlue,
                )
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = PureWhite,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (!dateLabel.isNullOrBlank()) {
                    Text(
                        text = "Expected: $dateLabel",
                        style = MaterialTheme.typography.labelSmall,
                        color = SoftBlueGray,
                    )
                }
                NavySecondaryButton(
                    label = if (isReminded) stringResource(R.string.action_reminder_set) else stringResource(R.string.action_remind_me),
                    icon = if (isReminded) Icons.Rounded.NotificationsActive else Icons.Rounded.NotificationsNone,
                    onClick = onToggleReminder,
                    modifier = Modifier.fillMaxWidth(),
                    testTag = "remind_me_${item.contentId}",
                )
            }
        }
    }
}

@Composable
private fun FeaturedHeroPager(
    featuredItems: List<CatalogItem>,
    myListIds: Set<String>,
    onWatchNow: (CatalogItem?) -> Unit,
    onToggleMyList: (CatalogItem?) -> Unit,
    onMoreInfo: (String) -> Unit,
) {
    if (featuredItems.isEmpty()) {
        FeaturedHeroCard(
            featuredItem = null,
            isSaved = false,
            onWatchNow = { onWatchNow(null) },
            onAddToList = { onToggleMyList(null) },
            onMoreInfo = null,
        )
        return
    }

    val pagerState = rememberPagerState(pageCount = { featuredItems.size })
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        HorizontalPager(
            state = pagerState,
            contentPadding = PaddingValues(horizontal = 16.dp),
            pageSpacing = 12.dp,
            modifier = Modifier.testTag("hero_pager"),
        ) { page ->
            val item = featuredItems[page]
            FeaturedHeroCard(
                featuredItem = item,
                isSaved = myListIds.contains(item.contentId),
                onWatchNow = { onWatchNow(item) },
                onAddToList = { onToggleMyList(item) },
                onMoreInfo = { onMoreInfo(item.contentId) },
            )
        }

        if (featuredItems.size > 1) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                repeat(featuredItems.size) { index ->
                    val active = pagerState.currentPage == index
                    val dotWidth by animateDpAsState(targetValue = if (active) 22.dp else 7.dp, label = "hero_dot_w")
                    val dotColor by animateColorAsState(
                        targetValue = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f),
                        label = "hero_dot_c",
                    )
                    Box(
                        modifier = Modifier
                            .padding(horizontal = 3.dp)
                            .width(dotWidth)
                            .height(6.dp)
                            .clip(CircleShape)
                            .background(dotColor),
                    )
                }
            }
        }
    }
}

@Composable
private fun FeaturedHeroCard(
    featuredItem: CatalogItem?,
    isSaved: Boolean,
    onWatchNow: () -> Unit,
    onAddToList: () -> Unit,
    onMoreInfo: (() -> Unit)?,
) {
    val fallbackRes = featuredItem?.let { resolveCatalogBackdrop(it) } ?: R.drawable.img_hero_sanctuary
    val previewPainter = if (LocalInspectionMode.current) painterResource(fallbackRes) else null

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(16f / 13.5f),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outline),
        color = MaterialTheme.colorScheme.surfaceContainer,
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            AsyncImage(
                model = featuredItem?.let { resolveWideModel(it) } ?: R.drawable.img_hero_sanctuary,
                contentDescription = featuredItem?.title ?: stringResource(R.string.hero_default_title),
                placeholder = previewPainter,
                error = previewPainter,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0f to Color.Transparent,
                            0.42f to MidnightBlack.copy(alpha = 0.28f),
                            0.74f to MidnightBlack.copy(alpha = 0.86f),
                            1f to MidnightBlack.copy(alpha = 0.98f),
                        ),
                    ),
            )

            if (featuredItem?.isLocalPreview == true) {
                LocalPreviewMicroBadge(
                    label = "LOCAL PREVIEW",
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(12.dp),
                )
            }

            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .widthIn(max = 520.dp)
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(7.dp),
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = DeepNavy.copy(alpha = 0.85f),
                        border = BorderStroke(0.75.dp, LightBlue.copy(alpha = 0.72f)),
                    ) {
                        Text(
                            text = featuredItem?.category?.displayName?.uppercase()
                                ?: stringResource(R.string.hero_default_kicker),
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = LightBlue,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp),
                        )
                    }
                    val metaText = featuredItem?.let {
                        listOfNotNull(
                            it.releaseYear.takeIf { y -> y > 0 }?.toString(),
                            it.language.takeIf { l -> l.isNotBlank() },
                            it.ageRating.takeIf { a -> a.isNotBlank() },
                        ).joinToString(" · ")
                    }.orEmpty()
                    if (metaText.isNotBlank()) {
                        Text(
                            text = metaText,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                        )
                    }
                }

                Text(
                    text = featuredItem?.title ?: stringResource(R.string.hero_default_title),
                    style = MaterialTheme.typography.displaySmall,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )

                Text(
                    text = featuredItem?.description?.takeIf { it.isNotBlank() }
                        ?: stringResource(R.string.hero_default_subtitle),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )

                Spacer(Modifier.height(2.dp))

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    ElectricPrimaryButton(
                        label = stringResource(R.string.action_watch_now),
                        icon = Icons.Rounded.PlayArrow,
                        onClick = onWatchNow,
                        enableGlow = true,
                        testTag = "hero_watch_now_button",
                    )
                    NavySecondaryButton(
                        label = if (isSaved) "Saved" else stringResource(R.string.action_my_list),
                        icon = if (isSaved) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                        onClick = onAddToList,
                        testTag = "hero_my_list_button",
                    )
                    if (onMoreInfo != null) {
                        IconButton(
                            onClick = onMoreInfo,
                            modifier = Modifier.testTag("hero_info_button"),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(DeepNavy.copy(alpha = 0.85f)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Info,
                                    contentDescription = stringResource(R.string.action_more_info),
                                    tint = LightBlue,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
