package com.example.ui.tv.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.Category
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Tv
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.domain.model.CatalogItem
import com.example.domain.model.ContinueWatchingEntry
import com.example.ui.components.resolveWideModel
import com.example.ui.theme.ActiveBlueContainer
import com.example.ui.theme.ElevatedGraphiteNavy
import com.example.ui.theme.GraphiteNavy
import com.example.ui.theme.LogoBlue
import com.example.ui.theme.LogoBlueHighlight
import com.example.ui.theme.LogoOrange
import com.example.ui.theme.LogoRed
import com.example.ui.theme.MetallicSilver
import com.example.ui.theme.MidnightNavy
import com.example.ui.theme.NavyDivider
import com.example.ui.theme.PureCrispWhite
import com.example.ui.theme.SoftSilver
import com.example.ui.tv.TvDestination
import com.example.ui.tv.tvFocusHighlight

private fun iconForDestination(dest: TvDestination, selected: Boolean): ImageVector = when (dest) {
    TvDestination.HOME -> if (selected) Icons.Rounded.Home else Icons.Outlined.Home
    TvDestination.SEARCH -> if (selected) Icons.Rounded.Search else Icons.Outlined.Search
    TvDestination.NEW_HOT -> if (selected) Icons.Rounded.LocalFireDepartment else Icons.Outlined.LocalFireDepartment
    TvDestination.MOVIES -> if (selected) Icons.Rounded.Movie else Icons.Outlined.Movie
    TvDestination.SERIES -> if (selected) Icons.Rounded.Tv else Icons.Outlined.Tv
    TvDestination.GENRES -> if (selected) Icons.Rounded.Category else Icons.Outlined.Category
    TvDestination.MY_LIST -> if (selected) Icons.Rounded.Bookmark else Icons.Outlined.BookmarkBorder
    TvDestination.PROFILE -> if (selected) Icons.Rounded.Person else Icons.Outlined.Person
}

@Composable
private fun labelForDestination(dest: TvDestination): String = when (dest) {
    TvDestination.HOME -> stringResource(R.string.tv_nav_home)
    TvDestination.SEARCH -> stringResource(R.string.tv_nav_search)
    TvDestination.NEW_HOT -> stringResource(R.string.tv_nav_new_hot)
    TvDestination.MOVIES -> stringResource(R.string.tv_nav_movies)
    TvDestination.SERIES -> stringResource(R.string.tv_nav_series)
    TvDestination.GENRES -> stringResource(R.string.tv_nav_genres)
    TvDestination.MY_LIST -> stringResource(R.string.tv_nav_my_list)
    TvDestination.PROFILE -> stringResource(R.string.tv_nav_profile)
}

/**
 * Sleek left-side TV Navigation Rail with official untouched MS Masih logo,
 * clear D-pad focus highlight, and smooth destination switching.
 */
@Composable
fun TvNavigationRail(
    selectedDestination: TvDestination,
    onSelectDestination: (TvDestination) -> Unit,
    modifier: Modifier = Modifier,
    unreadNotificationsCount: Int = 0,
) {
    Surface(
        color = GraphiteNavy,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, NavyDivider),
        modifier = modifier
            .width(196.dp)
            .fillMaxHeight()
            .padding(vertical = 8.dp)
            .focusGroup()
            .testTag("tv_navigation_rail"),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
            ) {
                Image(
                    painter = painterResource(R.drawable.app_icon_fg),
                    contentDescription = stringResource(R.string.app_name),
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.size(36.dp),
                )
                Column {
                    Text(
                        text = "MS MASIH",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = MetallicSilver,
                        maxLines = 1,
                    )
                    Text(
                        text = "TV",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = LogoBlueHighlight,
                    )
                }
            }

            Spacer(Modifier.height(10.dp))

            val badgeText = com.example.domain.model.NotificationPolicy.formatBadgeCount(unreadNotificationsCount)
            TvDestination.entries.forEach { destination ->
                val isSelected = selectedDestination == destination
                var isFocused by remember { mutableStateOf(false) }

                Surface(
                    color = when {
                        isFocused -> LogoBlue
                        isSelected -> ActiveBlueContainer
                        else -> Color.Transparent
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .onFocusChanged { isFocused = it.isFocused }
                        .tvFocusHighlight(
                            shape = RoundedCornerShape(12.dp),
                            focusedScale = 1.03f,
                            focusedBorderWidth = 2.dp,
                            customFocusedColor = LogoBlueHighlight,
                        )
                        .clickable { onSelectDestination(destination) }
                        .testTag(destination.testTag),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Icon(
                            imageVector = iconForDestination(destination, isSelected || isFocused),
                            contentDescription = labelForDestination(destination),
                            tint = when {
                                isFocused -> PureCrispWhite
                                isSelected -> LogoBlueHighlight
                                else -> SoftSilver
                            },
                            modifier = Modifier.size(22.dp),
                        )
                        Text(
                            text = labelForDestination(destination),
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontWeight = if (isSelected || isFocused) FontWeight.Bold else FontWeight.Medium,
                            ),
                            color = when {
                                isFocused -> PureCrispWhite
                                isSelected -> MetallicSilver
                                else -> SoftSilver
                            },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        if (destination == TvDestination.PROFILE && badgeText.isNotEmpty()) {
                            Surface(
                                shape = CircleShape,
                                color = if (isFocused) PureCrispWhite else LogoBlueHighlight,
                                modifier = Modifier.testTag("tv_rail_notif_badge"),
                            ) {
                                Text(
                                    text = badgeText,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = FontWeight.ExtraBold,
                                    ),
                                    color = if (isFocused) LogoBlue else GraphiteNavy,
                                    maxLines = 1,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * 10-foot cinematic Hero Banner optimized for TV screens with primary Logo Orange CTA.
 */
@Composable
fun TvHeroBanner(
    item: CatalogItem,
    isSaved: Boolean,
    hasResume: Boolean,
    onWatchNow: () -> Unit,
    onMoreInfo: () -> Unit,
    onToggleMyList: () -> Unit,
    primaryFocusRequester: FocusRequester? = null,
    modifier: Modifier = Modifier,
) {
    Surface(
        color = GraphiteNavy,
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, NavyDivider),
        modifier = modifier
            .fillMaxWidth()
            .height(290.dp)
            .testTag("tv_hero_banner"),
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            AsyncImage(
                model = resolveWideModel(item),
                contentDescription = item.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(
                                MidnightNavy.copy(alpha = 0.96f),
                                MidnightNavy.copy(alpha = 0.78f),
                                MidnightNavy.copy(alpha = 0.18f),
                            ),
                        ),
                    ),
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color.Transparent,
                                MidnightNavy.copy(alpha = 0.85f),
                            ),
                        ),
                    ),
            )

            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth(0.68f)
                    .padding(horizontal = 28.dp, vertical = 24.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Surface(
                        color = if (item.isTrending) LogoRed else ActiveBlueContainer,
                        shape = RoundedCornerShape(6.dp),
                    ) {
                        Text(
                            text = if (item.isTrending) "TRENDING" else item.category.displayName.uppercase(),
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = PureCrispWhite,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        )
                    }
                    if (item.releaseYear > 0) {
                        Text(
                            text = item.releaseYear.toString(),
                            style = MaterialTheme.typography.labelMedium,
                            color = SoftSilver,
                        )
                    }
                    if (item.formattedDuration.isNotBlank()) {
                        Text(
                            text = "· ${item.formattedDuration}",
                            style = MaterialTheme.typography.labelMedium,
                            color = SoftSilver,
                        )
                    }
                    if (item.isLocalPreview) {
                        Surface(
                            color = ElevatedGraphiteNavy,
                            shape = RoundedCornerShape(6.dp),
                            border = BorderStroke(1.dp, NavyDivider),
                        ) {
                            Text(
                                text = "LOCAL PREVIEW",
                                style = MaterialTheme.typography.labelSmall,
                                color = LogoOrange,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            )
                        }
                    }
                }

                Text(
                    text = item.title,
                    style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                    color = MetallicSilver,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )

                if (item.description.isNotBlank()) {
                    Text(
                        text = item.description,
                        style = MaterialTheme.typography.bodyMedium,
                        color = SoftSilver,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(top = 4.dp),
                ) {
                    val watchModifier = Modifier
                        .height(48.dp)
                        .let { mod -> if (primaryFocusRequester != null) mod.focusRequester(primaryFocusRequester) else mod }
                        .tvFocusHighlight(
                            shape = RoundedCornerShape(12.dp),
                            focusedScale = 1.05f,
                            customFocusedColor = MetallicSilver,
                        )
                        .testTag("tv_hero_watch_button")
                    Button(
                        onClick = onWatchNow,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = LogoOrange,
                            contentColor = MidnightNavy,
                        ),
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 0.dp),
                        modifier = watchModifier,
                    ) {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = if (hasResume) stringResource(R.string.tv_resume) else stringResource(R.string.tv_watch_now),
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        )
                    }

                    OutlinedButton(
                        onClick = onMoreInfo,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, MetallicSilver.copy(alpha = 0.55f)),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MetallicSilver),
                        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 0.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .tvFocusHighlight(shape = RoundedCornerShape(12.dp), focusedScale = 1.05f)
                            .testTag("tv_hero_info_button"),
                    ) {
                        Icon(Icons.Rounded.Info, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.tv_more_info),
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                        )
                    }

                    Surface(
                        color = ElevatedGraphiteNavy.copy(alpha = 0.85f),
                        shape = CircleShape,
                        border = BorderStroke(1.dp, NavyDivider),
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .tvFocusHighlight(shape = CircleShape, focusedScale = 1.08f)
                            .clickable(onClick = onToggleMyList)
                            .testTag("tv_hero_mylist_button"),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (isSaved) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                                contentDescription = stringResource(if (isSaved) R.string.cd_remove_list else R.string.cd_add_list),
                                tint = if (isSaved) LogoBlueHighlight else MetallicSilver,
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * D-pad focusable wide 16:9 media card for TV carousels and grids.
 */
@Composable
fun TvMediaCard(
    item: CatalogItem,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    progressFraction: Float? = null,
    subtitleOverride: String? = null,
    onFocused: (() -> Unit)? = null,
    focusRequester: FocusRequester? = null,
    onRemoveClick: (() -> Unit)? = null,
) {
    var isFocused by remember { mutableStateOf(false) }

    Surface(
        color = GraphiteNavy,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, NavyDivider),
        modifier = modifier
            .width(236.dp)
            .let { mod -> if (focusRequester != null) mod.focusRequester(focusRequester) else mod }
            .onFocusChanged { state ->
                isFocused = state.isFocused
                if (state.isFocused) onFocused?.invoke()
            }
            .tvFocusHighlight(
                shape = RoundedCornerShape(14.dp),
                focusedScale = 1.06f,
                focusedBorderWidth = 2.5.dp,
                customFocusedColor = LogoBlueHighlight,
            )
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .testTag("tv_card_${item.contentId}"),
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f),
            ) {
                AsyncImage(
                    model = resolveWideModel(item),
                    contentDescription = item.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(Color.Transparent, MidnightNavy.copy(alpha = 0.65f)),
                            ),
                        ),
                )
                if (item.isLocalPreview) {
                    Surface(
                        color = MidnightNavy.copy(alpha = 0.85f),
                        shape = RoundedCornerShape(5.dp),
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(8.dp),
                    ) {
                        Text(
                            text = "PREVIEW",
                            style = MaterialTheme.typography.labelSmall,
                            color = LogoOrange,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                        )
                    }
                }
                if (progressFraction != null && progressFraction > 0.01f) {
                    LinearProgressIndicator(
                        progress = { progressFraction.coerceIn(0f, 1f) },
                        color = LogoBlue,
                        trackColor = NavyDivider,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(4.dp)
                            .align(Alignment.BottomCenter),
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(
                        start = 12.dp,
                        end = if (onRemoveClick != null) 4.dp else 12.dp,
                        top = if (onRemoveClick != null) 4.dp else 10.dp,
                        bottom = if (onRemoveClick != null) 4.dp else 10.dp,
                    ),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = item.title,
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontWeight = if (isFocused) FontWeight.Bold else FontWeight.SemiBold,
                        ),
                        color = MetallicSilver,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    val meta = subtitleOverride ?: listOfNotNull(
                        item.releaseYear.takeIf { it > 0 }?.toString(),
                        item.formattedDuration.takeIf { it.isNotBlank() },
                        item.genre.substringBefore("·").trim().takeIf { it.isNotBlank() },
                    ).joinToString(" · ").ifBlank { item.category.displayName }
                    Text(
                        text = meta,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (isFocused) LogoBlueHighlight else SoftSilver,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (onRemoveClick != null) {
                    IconButton(
                        onClick = onRemoveClick,
                        modifier = Modifier
                            .tvFocusHighlight(
                                shape = CircleShape,
                                focusedScale = 1.08f,
                                focusedBorderWidth = 2.dp,
                                customFocusedColor = LogoBlueHighlight,
                            )
                            .testTag("tv_remove_continue_${item.contentId}"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = stringResource(R.string.cd_remove_continue_watching),
                            tint = SoftSilver,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
        }
    }
}

/**
 * Horizontal TV carousel shelf with per-row focus memory restoration.
 */
@Composable
fun TvHorizontalShelf(
    title: String,
    rowKey: String,
    items: List<CatalogItem>,
    restoredItemKey: String?,
    shouldRestoreRow: Boolean,
    onItemFocused: (rowKey: String, itemKey: String) -> Unit,
    onItemClick: (CatalogItem, String, String) -> Unit,
    progressMap: Map<String, ContinueWatchingEntry> = emptyMap(),
    onRemoveItem: ((CatalogItem) -> Unit)? = null,
    subtitle: String = "",
    showRemainingTime: Boolean = false,
    modifier: Modifier = Modifier,
) {
    if (items.isEmpty()) return
    val listState = rememberLazyListState()
    val restoreFocusRequester = remember(rowKey, restoredItemKey) { FocusRequester() }
    val targetIndex = remember(items, restoredItemKey) {
        if (restoredItemKey.isNullOrBlank()) 0
        else items.indexOfFirst { it.contentId == restoredItemKey }.coerceAtLeast(0)
    }

    LaunchedEffect(shouldRestoreRow, restoredItemKey, items.size) {
        if (shouldRestoreRow && items.isNotEmpty()) {
            listState.scrollToItem(targetIndex)
            runCatching { restoreFocusRequester.requestFocus() }
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .focusGroup(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 4.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = MetallicSilver,
            )
            if (subtitle.isNotBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = SoftSilver,
                )
            }
        }
        LazyRow(
            state = listState,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            contentPadding = PaddingValues(horizontal = 4.dp, vertical = 6.dp),
        ) {
            itemsIndexed(
                items = items,
                key = { _, item -> "${rowKey}_${item.contentId}" },
            ) { index, item ->
                val isRestoreTarget = shouldRestoreRow && index == targetIndex
                val entry = progressMap[item.contentId]
                val remainingSubtitle = if (showRemainingTime && entry != null) {
                    val info = com.example.domain.model.SmartPersonalizationPolicy.formatContinueWatchingDisplay(entry)
                    listOfNotNull(
                        info.episodeBadge.takeIf { it.isNotBlank() },
                        info.remainingLabel.takeIf { it.isNotBlank() },
                    ).joinToString(" · ").ifBlank { null }
                } else {
                    null
                }
                TvMediaCard(
                    item = item,
                    progressFraction = entry?.progressFraction,
                    subtitleOverride = remainingSubtitle,
                    onFocused = { onItemFocused(rowKey, item.contentId) },
                    onClick = { onItemClick(item, rowKey, item.contentId) },
                    focusRequester = if (isRestoreTarget) restoreFocusRequester else null,
                    onRemoveClick = onRemoveItem?.let { handler -> { handler(item) } },
                )
            }
        }
    }
}

@Composable
fun TvFilterPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier,
) {
    var isFocused by remember { mutableStateOf(false) }
    Surface(
        color = when {
            isFocused -> LogoBlue
            selected -> ActiveBlueContainer
            else -> ElevatedGraphiteNavy
        },
        shape = CircleShape,
        border = BorderStroke(
            width = 1.dp,
            color = when {
                isFocused -> LogoBlueHighlight
                selected -> LogoBlue
                else -> NavyDivider
            },
        ),
        modifier = modifier
            .height(48.dp)
            .clip(CircleShape)
            .onFocusChanged { isFocused = it.isFocused }
            .tvFocusHighlight(
                shape = CircleShape,
                focusedScale = 1.05f,
                focusedBorderWidth = 2.dp,
                customFocusedColor = LogoBlueHighlight,
            )
            .clickable(onClick = onClick)
            .testTag(testTag),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.padding(horizontal = 18.dp),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontWeight = if (selected || isFocused) FontWeight.Bold else FontWeight.Medium,
                ),
                color = if (isFocused) PureCrispWhite else MetallicSilver,
                maxLines = 1,
            )
        }
    }
}
