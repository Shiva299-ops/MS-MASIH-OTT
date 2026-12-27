package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.LiveTv
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.domain.model.BackendState
import com.example.domain.model.CatalogItem
import com.example.domain.model.ContentCategory
import com.example.domain.model.UrlValidator
import com.example.ui.components.BackendStatusBanner
import com.example.ui.components.CategoryGatewayCard
import com.example.ui.components.EmptyCatalogPanel
import com.example.ui.components.GoldPrimaryButton
import com.example.ui.components.MediaPosterCard
import com.example.ui.components.NavyOutlinedButton
import com.example.ui.components.SectionHeader
import com.example.ui.components.SquareMusicCard
import com.example.ui.components.WideContinueCard
import com.example.ui.theme.ObsidianNavy
import com.example.ui.viewmodel.HomeUiState

@Composable
fun HomeScreen(
    uiState: HomeUiState,
    onWatchNow: (CatalogItem?) -> Unit,
    onMoreInfo: (CatalogItem?) -> Unit,
    onOpenItem: (String) -> Unit,
    onResumeItem: (String) -> Unit,
    onToggleMyList: (CatalogItem) -> Unit,
    onNavigateCategory: (ContentCategory) -> Unit,
    onOpenSetupStatus: () -> Unit,
    onRetryBackend: () -> Unit,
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
        // 1. Featured Content Banner
        item(key = "hero_banner") {
            FeaturedHeroBanner(
                featuredItem = uiState.featuredItem,
                onWatchNow = { onWatchNow(uiState.featuredItem) },
                onMoreInfo = { onMoreInfo(uiState.featuredItem) },
            )
        }

        // 2. Honest Backend Status Banner when Firebase config is missing or errored
        if (uiState.backendState is BackendState.NotConfigured || uiState.backendState is BackendState.Error) {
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
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 20.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator(
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(30.dp),
                    )
                }
            }
        }

        // 3. Explore Four Primary Categories Gateway
        item(key = "category_gateways") {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                SectionHeader(title = "Explore Categories")
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        CategoryGatewayCard(
                            title = ContentCategory.CHRISTIAN_MOVIES.displayName,
                            subtitle = "Feature Films",
                            backdropRes = R.drawable.img_cat_cinema,
                            onClick = { onNavigateCategory(ContentCategory.CHRISTIAN_MOVIES) },
                            modifier = Modifier.weight(1f),
                            testTag = "gateway_christian_movies",
                        )
                        CategoryGatewayCard(
                            title = ContentCategory.AI_BIBLE_SERIES.displayName,
                            subtitle = "Seasons & Episodes",
                            backdropRes = R.drawable.img_hero_sanctuary,
                            onClick = { onNavigateCategory(ContentCategory.AI_BIBLE_SERIES) },
                            modifier = Modifier.weight(1f),
                            testTag = "gateway_ai_bible_series",
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        CategoryGatewayCard(
                            title = ContentCategory.MASIH_MUSIC.displayName,
                            subtitle = "Songs & Videos",
                            backdropRes = R.drawable.img_cat_music,
                            onClick = { onNavigateCategory(ContentCategory.MASIH_MUSIC) },
                            modifier = Modifier.weight(1f),
                            testTag = "gateway_masih_music",
                        )
                        CategoryGatewayCard(
                            title = ContentCategory.ANIMATED_STORIES.displayName,
                            subtitle = "Family 3D Hub",
                            backdropRes = R.drawable.img_cat_animation,
                            onClick = { onNavigateCategory(ContentCategory.ANIMATED_STORIES) },
                            modifier = Modifier.weight(1f),
                            testTag = "gateway_animated_stories",
                        )
                    }
                }
            }
        }

        // 4. Continue Watching (Local Room Progress)
        if (uiState.continueWatching.isNotEmpty()) {
            item(key = "continue_watching") {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    SectionHeader(title = stringResource(R.string.section_continue_watching))
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        items(uiState.continueWatching, key = { it.contentId }) { entry ->
                            WideContinueCard(
                                entry = entry,
                                onClick = { onResumeItem(entry.contentId) },
                            )
                        }
                    }
                }
            }
        }

        // 5. Trending Content
        item(key = "trending_section") {
            PosterCarouselSection(
                title = stringResource(R.string.section_trending),
                items = uiState.trending,
                myListIds = uiState.myListIds,
                emptyTitle = "Trending Updates Live",
                emptyMessage = "Trending titles published in Firestore will appear automatically in this carousel.",
                emptyIcon = Icons.Rounded.PlayArrow,
                onOpenItem = onOpenItem,
                onToggleMyList = onToggleMyList,
            )
        }

        // 6. Latest Releases
        item(key = "latest_section") {
            PosterCarouselSection(
                title = stringResource(R.string.section_latest_releases),
                items = uiState.latestReleases,
                myListIds = uiState.myListIds,
                emptyTitle = "Latest Releases",
                emptyMessage = "Newest films, series episodes, songs, and stories sync directly from the website Admin Panel.",
                emptyIcon = Icons.Rounded.Movie,
                onOpenItem = onOpenItem,
                onToggleMyList = onToggleMyList,
            )
        }

        // 7. Christian Movies
        item(key = "movies_section") {
            PosterCarouselSection(
                title = stringResource(R.string.section_christian_movies),
                items = uiState.christianMovies,
                myListIds = uiState.myListIds,
                emptyTitle = "Christian Movies",
                emptyMessage = "Connect your Firestore catalog to load published Christian feature films.",
                emptyIcon = Icons.Rounded.Movie,
                actionLabel = stringResource(R.string.action_view_all),
                onActionClick = { onNavigateCategory(ContentCategory.CHRISTIAN_MOVIES) },
                onOpenItem = onOpenItem,
                onToggleMyList = onToggleMyList,
            )
        }

        // 8. AI Bible Series
        item(key = "series_section") {
            PosterCarouselSection(
                title = stringResource(R.string.section_ai_bible_series),
                items = uiState.aiBibleSeries,
                myListIds = uiState.myListIds,
                emptyTitle = "AI Bible Series",
                emptyMessage = "Seasons, episode thumbnails, and resume support load dynamically from Firestore.",
                emptyIcon = Icons.Rounded.LiveTv,
                actionLabel = stringResource(R.string.action_view_all),
                onActionClick = { onNavigateCategory(ContentCategory.AI_BIBLE_SERIES) },
                onOpenItem = onOpenItem,
                onToggleMyList = onToggleMyList,
            )
        }

        // 9. Masih Music
        item(key = "music_section") {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                SectionHeader(
                    title = stringResource(R.string.section_masih_music),
                    actionLabel = stringResource(R.string.action_view_all),
                    onActionClick = { onNavigateCategory(ContentCategory.MASIH_MUSIC) },
                )
                if (uiState.masihMusic.isNotEmpty()) {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        items(uiState.masihMusic, key = { it.contentId }) { track ->
                            SquareMusicCard(
                                item = track,
                                onClick = { onOpenItem(track.contentId) },
                            )
                        }
                    }
                } else {
                    EmptyCatalogPanel(
                        title = "Masih Music",
                        message = "Worship songs, audio streams, music videos, and playlists load from Firestore.",
                        icon = Icons.Rounded.MusicNote,
                        backdropRes = R.drawable.img_cat_music,
                    )
                }
            }
        }

        // 10. 3D Animated Stories
        item(key = "animated_stories_section") {
            PosterCarouselSection(
                title = stringResource(R.string.section_animated_stories),
                items = uiState.animatedStories,
                myListIds = uiState.myListIds,
                emptyTitle = "3D Animated Stories",
                emptyMessage = "Family animated stories and episodic series load dynamically from Firestore.",
                emptyIcon = Icons.Rounded.AutoStories,
                backdropRes = R.drawable.img_cat_animation,
                actionLabel = stringResource(R.string.action_view_all),
                onActionClick = { onNavigateCategory(ContentCategory.ANIMATED_STORIES) },
                onOpenItem = onOpenItem,
                onToggleMyList = onToggleMyList,
            )
        }
    }
}

@Composable
private fun FeaturedHeroBanner(
    featuredItem: CatalogItem?,
    onWatchNow: () -> Unit,
    onMoreInfo: () -> Unit,
) {
    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_hero_sanctuary)
    } else {
        null
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(16f / 12.5f)
            .background(MaterialTheme.colorScheme.background),
    ) {
        if (featuredItem != null && UrlValidator.isSafeImageUrl(featuredItem.wideImageUrl)) {
            AsyncImage(
                model = featuredItem.wideImageUrl,
                contentDescription = featuredItem.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            AsyncImage(
                model = R.drawable.img_hero_sanctuary,
                contentDescription = stringResource(R.string.hero_default_title),
                placeholder = previewPainter,
                error = previewPainter,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }

        // Cinema atmospheric vignette gradients for crisp readability
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0f to ObsidianNavy.copy(alpha = 0.62f),
                        0.32f to Color.Transparent,
                        0.68f to ObsidianNavy.copy(alpha = 0.72f),
                        1f to MaterialTheme.colorScheme.background,
                    ),
                ),
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.horizontalGradient(
                        0f to ObsidianNavy.copy(alpha = 0.76f),
                        0.6f to Color.Transparent,
                    ),
                ),
        )

        AnimatedVisibility(
            visible = true,
            enter = fadeIn(),
            modifier = Modifier
                .align(Alignment.BottomStart)
                .widthIn(max = 560.dp)
                .padding(horizontal = 20.dp, vertical = 18.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f),
                    border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)),
                ) {
                    Text(
                        text = featuredItem?.category?.displayName?.uppercase()
                            ?: stringResource(R.string.hero_default_kicker),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    )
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

                Spacer(Modifier.height(4.dp))

                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    GoldPrimaryButton(
                        label = stringResource(R.string.action_watch_now),
                        icon = Icons.Rounded.PlayArrow,
                        onClick = onWatchNow,
                        testTag = "hero_watch_now_button",
                    )
                    NavyOutlinedButton(
                        label = stringResource(R.string.action_more_info),
                        icon = Icons.Rounded.Info,
                        onClick = onMoreInfo,
                        testTag = "hero_more_info_button",
                    )
                }
            }
        }
    }
}

@Composable
private fun PosterCarouselSection(
    title: String,
    items: List<CatalogItem>,
    myListIds: Set<String>,
    emptyTitle: String,
    emptyMessage: String,
    emptyIcon: androidx.compose.ui.graphics.vector.ImageVector,
    backdropRes: Int? = null,
    actionLabel: String? = null,
    onActionClick: (() -> Unit)? = null,
    onOpenItem: (String) -> Unit,
    onToggleMyList: (CatalogItem) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SectionHeader(
            title = title,
            actionLabel = actionLabel,
            onActionClick = onActionClick,
        )
        if (items.isNotEmpty()) {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                items(items, key = { it.contentId }) { item ->
                    MediaPosterCard(
                        item = item,
                        isSaved = myListIds.contains(item.contentId),
                        onClick = { onOpenItem(item.contentId) },
                        onToggleSave = { onToggleMyList(item) },
                    )
                }
            }
        } else {
            EmptyCatalogPanel(
                title = emptyTitle,
                message = emptyMessage,
                icon = emptyIcon,
                backdropRes = backdropRes,
            )
        }
    }
}
