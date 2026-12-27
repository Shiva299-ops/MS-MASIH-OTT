package com.example.ui.screens

import androidx.annotation.DrawableRes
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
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
import com.example.domain.model.ContentType
import com.example.domain.model.UrlValidator
import com.example.ui.components.BackendStatusBanner
import com.example.ui.components.EmptyCatalogPanel
import com.example.ui.components.GoldPrimaryButton
import com.example.ui.components.MediaPosterCard
import com.example.ui.components.NavyOutlinedButton
import com.example.ui.components.SectionHeader
import com.example.ui.components.SquareMusicCard
import com.example.ui.theme.ObsidianNavy
import com.example.ui.viewmodel.CatalogScreenState

@Composable
fun CategoryBrowseScreen(
    category: ContentCategory,
    state: CatalogScreenState,
    onOpenItem: (String) -> Unit,
    onPlayItem: (CatalogItem) -> Unit,
    onToggleMyList: (CatalogItem) -> Unit,
    onOpenSetupStatus: () -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val backdropRes = categoryBackdrop(category)
    val categoryIcon = categoryIcon(category)

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .testTag("category_screen_${category.id}"),
        contentPadding = PaddingValues(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        item(key = "category_hero") {
            CategoryHeroHeader(
                category = category,
                featured = state.featured,
                backdropRes = backdropRes,
                onPlay = { state.featured?.let(onPlayItem) },
                onDetails = { state.featured?.let { onOpenItem(it.contentId) } },
            )
        }

        if (state.backendState is BackendState.NotConfigured || state.backendState is BackendState.Error) {
            item(key = "backend_status") {
                BackendStatusBanner(
                    state = state.backendState,
                    onRetry = onRetry,
                    onOpenSetup = onOpenSetupStatus,
                )
            }
        }

        if (state.backendState is BackendState.Loading) {
            item(key = "loading") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 24.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                }
            }
        }

        if (state.items.isEmpty()) {
            item(key = "empty_category") {
                EmptyCatalogPanel(
                    title = "No Published ${category.displayName} Yet",
                    message = "Published ${category.displayName.lowercase()} from your Firestore backend will populate here automatically with posters, details, and streaming links.",
                    icon = categoryIcon,
                    backdropRes = backdropRes,
                    actionLabel = stringResource(R.string.action_open_setup),
                    onActionClick = onOpenSetupStatus,
                )
            }
        } else {
            val primaryRowTitle = when (category) {
                ContentCategory.CHRISTIAN_MOVIES -> "Featured & Latest Movies"
                ContentCategory.AI_BIBLE_SERIES -> "All Bible Series"
                ContentCategory.MASIH_MUSIC -> "Latest Songs"
                ContentCategory.ANIMATED_STORIES -> "Latest Animated Stories"
            }

            item(key = "primary_row") {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    SectionHeader(title = primaryRowTitle)
                    if (category == ContentCategory.MASIH_MUSIC) {
                        val songs = state.items.filter { it.contentType == ContentType.SONG }.ifEmpty { state.items }
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            items(songs, key = { it.contentId }) { track ->
                                SquareMusicCard(item = track, onClick = { onOpenItem(track.contentId) })
                            }
                        }
                    } else {
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            items(state.items, key = { it.contentId }) { item ->
                                MediaPosterCard(
                                    item = item,
                                    isSaved = state.myListIds.contains(item.contentId),
                                    onClick = { onOpenItem(item.contentId) },
                                    onToggleSave = { onToggleMyList(item) },
                                )
                            }
                        }
                    }
                }
            }

            // Secondary section per OTT spec
            if (category == ContentCategory.MASIH_MUSIC) {
                val musicVideos = state.items.filter { it.contentType == ContentType.MUSIC_VIDEO }
                if (musicVideos.isNotEmpty()) {
                    item(key = "music_videos_row") {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            SectionHeader(title = "Music Videos")
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 16.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                items(musicVideos, key = { it.contentId }) { video ->
                                    MediaPosterCard(
                                        item = video,
                                        isSaved = state.myListIds.contains(video.contentId),
                                        onClick = { onOpenItem(video.contentId) },
                                        onToggleSave = { onToggleMyList(video) },
                                    )
                                }
                            }
                        }
                    }
                }
            } else if (category == ContentCategory.ANIMATED_STORIES) {
                val familyStories = state.items.filter { it.isFamilyFriendly }
                if (familyStories.isNotEmpty()) {
                    item(key = "family_stories_row") {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            SectionHeader(title = "Family Stories")
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 16.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                items(familyStories, key = { it.contentId }) { story ->
                                    MediaPosterCard(
                                        item = story,
                                        isSaved = state.myListIds.contains(story.contentId),
                                        onClick = { onOpenItem(story.contentId) },
                                        onToggleSave = { onToggleMyList(story) },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CategoryHeroHeader(
    category: ContentCategory,
    featured: CatalogItem?,
    @DrawableRes backdropRes: Int,
    onPlay: () -> Unit,
    onDetails: () -> Unit,
) {
    val previewPainter = if (LocalInspectionMode.current) painterResource(backdropRes) else null
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(16f / 10f)
            .background(MaterialTheme.colorScheme.background),
    ) {
        if (featured != null && UrlValidator.isSafeImageUrl(featured.wideImageUrl)) {
            AsyncImage(
                model = featured.wideImageUrl,
                contentDescription = featured.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            AsyncImage(
                model = backdropRes,
                contentDescription = category.displayName,
                placeholder = previewPainter,
                error = previewPainter,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0f to ObsidianNavy.copy(alpha = 0.55f),
                        0.45f to ObsidianNavy.copy(alpha = 0.3f),
                        1f to MaterialTheme.colorScheme.background,
                    ),
                ),
        )
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f),
                border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)),
            ) {
                Text(
                    text = category.displayName.uppercase(),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                )
            }
            Text(
                text = featured?.title ?: category.displayName,
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = featured?.description?.takeIf { it.isNotBlank() } ?: categorySubtitle(category),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (featured != null) {
                Spacer(Modifier.height(2.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    GoldPrimaryButton(
                        label = stringResource(R.string.action_watch_now),
                        icon = Icons.Rounded.PlayArrow,
                        onClick = onPlay,
                        testTag = "category_watch_button",
                    )
                    NavyOutlinedButton(
                        label = stringResource(R.string.action_more_info),
                        icon = Icons.Rounded.Info,
                        onClick = onDetails,
                        testTag = "category_info_button",
                    )
                }
            }
        }
    }
}

@DrawableRes
private fun categoryBackdrop(category: ContentCategory): Int = when (category) {
    ContentCategory.CHRISTIAN_MOVIES -> R.drawable.img_cat_cinema
    ContentCategory.AI_BIBLE_SERIES -> R.drawable.img_hero_sanctuary
    ContentCategory.MASIH_MUSIC -> R.drawable.img_cat_music
    ContentCategory.ANIMATED_STORIES -> R.drawable.img_cat_animation
}

private fun categoryIcon(category: ContentCategory): ImageVector = when (category) {
    ContentCategory.CHRISTIAN_MOVIES -> Icons.Rounded.Movie
    ContentCategory.AI_BIBLE_SERIES -> Icons.Rounded.LiveTv
    ContentCategory.MASIH_MUSIC -> Icons.Rounded.MusicNote
    ContentCategory.ANIMATED_STORIES -> Icons.Rounded.AutoStories
}

private fun categorySubtitle(category: ContentCategory): String = when (category) {
    ContentCategory.CHRISTIAN_MOVIES -> "Original faith-based films, trailers, and family cinema."
    ContentCategory.AI_BIBLE_SERIES -> "Biblical stories brought to life across seasons and episodes."
    ContentCategory.MASIH_MUSIC -> "Worship songs, audio streams, music videos, and curated playlists."
    ContentCategory.ANIMATED_STORIES -> "Heartwarming 3D animated stories and episodic family series."
}
