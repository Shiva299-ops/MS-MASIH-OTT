package com.example.ui.tv.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.DownloadForOffline
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsNone
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.domain.model.CatalogItem
import com.example.domain.model.ContinueWatchingEntry
import com.example.domain.model.DownloadPolicy
import com.example.domain.model.DownloadQualityOption
import com.example.ui.components.resolvePosterModel
import com.example.ui.components.resolveWideModel
import com.example.ui.player.PlayerPlaybackLogic
import com.example.ui.theme.ElevatedGraphiteNavy
import com.example.ui.theme.GraphiteNavy
import com.example.ui.theme.LogoBlue
import com.example.ui.theme.LogoBlueHighlight
import com.example.ui.theme.LogoOrange
import com.example.ui.theme.MetallicSilver
import com.example.ui.theme.MidnightNavy
import com.example.ui.theme.NavyDivider
import com.example.ui.theme.SoftSilver
import com.example.ui.tv.tvFocusHighlight

/**
 * Dedicated Android TV / Google TV cinematic Content Details screen.
 * Reuses the exact same CatalogItem, episodes, Watch History, My List, and Reminders data.
 */
@Composable
fun TvContentDetailScreen(
    item: CatalogItem?,
    episodes: List<CatalogItem>,
    similarItems: List<CatalogItem>,
    watchHistoryMap: Map<String, ContinueWatchingEntry>,
    isSaved: Boolean,
    isReminded: Boolean,
    onBack: () -> Unit,
    onWatch: (target: CatalogItem, isTrailer: Boolean, startFromBeginning: Boolean) -> Unit,
    onToggleMyList: (CatalogItem) -> Unit,
    onToggleReminder: (CatalogItem) -> Unit,
    onOpenSimilar: (CatalogItem) -> Unit,
    modifier: Modifier = Modifier,
    onDownload: ((CatalogItem) -> Unit)? = null,
) {
    if (item == null) {
        Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Title Details Unavailable", style = MaterialTheme.typography.titleLarge, color = MetallicSilver)
                TvFilterPill(label = "Go Back", selected = false, onClick = onBack, testTag = "tv_detail_empty_back")
            }
        }
        return
    }

    val seasons = remember(episodes) { episodes.map { it.seasonNumber ?: 1 }.distinct().sorted() }
    var selectedSeason by remember(seasons) { mutableIntStateOf(seasons.firstOrNull() ?: 1) }
    val visibleEpisodes = remember(episodes, selectedSeason) {
        if (seasons.size <= 1) episodes else episodes.filter { (it.seasonNumber ?: 1) == selectedSeason }
    }
    val primaryTarget = remember(episodes, item) { PlayerPlaybackLogic.resolveInitialEpisode(episodes, item) }
    val resumeEntry = remember(watchHistoryMap, item, primaryTarget) {
        val direct = watchHistoryMap[item.contentId]?.takeIf { PlayerPlaybackLogic.shouldOfferResume(it) }
        val ep = watchHistoryMap[primaryTarget.contentId]?.takeIf { PlayerPlaybackLogic.shouldOfferResume(it) }
        listOfNotNull(direct, ep).maxByOrNull { it.lastWatchedAt }
    }
    val resumeTarget = remember(resumeEntry, episodes, primaryTarget) {
        if (resumeEntry == null) primaryTarget
        else episodes.firstOrNull { it.contentId == resumeEntry.contentId } ?: primaryTarget
    }

    val playFocusRequester = remember { FocusRequester() }
    LaunchedEffect(item.contentId) {
        runCatching { playFocusRequester.requestFocus() }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(MidnightNavy)
            .testTag("tv_detail_screen"),
        contentPadding = PaddingValues(bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(22.dp),
    ) {
        item(key = "tv_detail_hero") {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(340.dp),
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
                            Brush.horizontalGradient(
                                colors = listOf(MidnightNavy, MidnightNavy.copy(alpha = 0.84f), MidnightNavy.copy(alpha = 0.25f)),
                            ),
                        ),
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(Color.Transparent, MidnightNavy),
                            ),
                        ),
                )

                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 28.dp, vertical = 22.dp),
                    horizontalArrangement = Arrangement.spacedBy(24.dp),
                    verticalAlignment = Alignment.Bottom,
                ) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, NavyDivider),
                        modifier = Modifier
                            .width(156.dp)
                            .aspectRatio(2f / 3f),
                    ) {
                        AsyncImage(
                            model = resolvePosterModel(item),
                            contentDescription = item.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        OutlinedButton(
                            onClick = onBack,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, NavyDivider),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = SoftSilver),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                            modifier = Modifier
                                .height(48.dp)
                                .tvFocusHighlight(shape = RoundedCornerShape(10.dp))
                                .testTag("tv_detail_back_button"),
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Back", style = MaterialTheme.typography.labelLarge)
                        }

                        Text(
                            text = item.title,
                            style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                            color = MetallicSilver,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )

                        val metaChips = listOfNotNull(
                            item.category.displayName,
                            item.releaseYear.takeIf { it > 0 }?.toString(),
                            item.formattedDuration.takeIf { it.isNotBlank() },
                            item.language.takeIf { it.isNotBlank() },
                            item.ageRating.takeIf { it.isNotBlank() },
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            metaChips.forEach { label ->
                                Surface(
                                    color = ElevatedGraphiteNavy.copy(alpha = 0.85f),
                                    shape = RoundedCornerShape(6.dp),
                                    border = BorderStroke(1.dp, NavyDivider),
                                ) {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MetallicSilver,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    )
                                }
                            }
                        }

                        if (item.description.isNotBlank()) {
                            Text(
                                text = item.description,
                                style = MaterialTheme.typography.bodyMedium,
                                color = SoftSilver,
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Button(
                                onClick = { onWatch(resumeTarget, false, false) },
                                colors = ButtonDefaults.buttonColors(containerColor = LogoOrange, contentColor = MidnightNavy),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .height(48.dp)
                                    .focusRequester(playFocusRequester)
                                    .tvFocusHighlight(shape = RoundedCornerShape(12.dp), focusedScale = 1.05f, customFocusedColor = MetallicSilver)
                                    .testTag("tv_detail_watch_button"),
                            ) {
                                Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(20.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = if (resumeEntry != null) stringResource(R.string.tv_resume) else stringResource(R.string.tv_watch_now),
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                )
                            }

                            if (resumeEntry != null) {
                                OutlinedButton(
                                    onClick = { onWatch(resumeTarget, false, true) },
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(1.dp, MetallicSilver.copy(alpha = 0.55f)),
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MetallicSilver),
                                    modifier = Modifier
                                        .height(48.dp)
                                        .tvFocusHighlight(shape = RoundedCornerShape(12.dp))
                                        .testTag("tv_detail_start_over_button"),
                                ) {
                                    Icon(Icons.Rounded.Replay, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(stringResource(R.string.tv_start_over))
                                }
                            }

                            if (item.hasValidTrailer) {
                                OutlinedButton(
                                    onClick = { onWatch(item, true, true) },
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(1.dp, NavyDivider),
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MetallicSilver),
                                    modifier = Modifier
                                        .height(48.dp)
                                        .tvFocusHighlight(shape = RoundedCornerShape(12.dp))
                                        .testTag("tv_detail_trailer_button"),
                                ) {
                                    Text(stringResource(R.string.tv_trailer))
                                }
                            }

                            OutlinedButton(
                                onClick = { onToggleMyList(item) },
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, if (isSaved) LogoBlue else NavyDivider),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = if (isSaved) LogoBlueHighlight else MetallicSilver),
                                modifier = Modifier
                                    .height(48.dp)
                                    .tvFocusHighlight(shape = RoundedCornerShape(12.dp))
                                    .testTag("tv_detail_mylist_button"),
                            ) {
                                Icon(
                                    imageVector = if (isSaved) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(stringResource(R.string.action_my_list))
                            }

                            if (onDownload != null && primaryTarget.hasValidStream) {
                                OutlinedButton(
                                    onClick = { onDownload(primaryTarget) },
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(1.dp, NavyDivider),
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MetallicSilver),
                                    modifier = Modifier
                                        .height(48.dp)
                                        .tvFocusHighlight(shape = RoundedCornerShape(12.dp))
                                        .testTag("tv_detail_download_button"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.DownloadForOffline,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text("Download")
                                }
                            }

                            if (item.isUpcoming) {
                                OutlinedButton(
                                    onClick = { onToggleReminder(item) },
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(1.dp, if (isReminded) LogoOrange else NavyDivider),
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = if (isReminded) LogoOrange else MetallicSilver),
                                    modifier = Modifier
                                        .height(48.dp)
                                        .tvFocusHighlight(shape = RoundedCornerShape(12.dp))
                                        .testTag("tv_detail_reminder_button"),
                                ) {
                                    Icon(
                                        imageVector = if (isReminded) Icons.Rounded.NotificationsActive else Icons.Rounded.NotificationsNone,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(if (isReminded) stringResource(R.string.action_reminder_set) else stringResource(R.string.action_remind_me))
                                }
                            }
                        }
                    }
                }
            }
        }

        if (visibleEpisodes.isNotEmpty()) {
            item(key = "tv_detail_episodes_header") {
                Column(
                    modifier = Modifier.padding(horizontal = 28.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        text = "Episodes",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = MetallicSilver,
                    )
                    if (seasons.size > 1) {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            items(seasons) { season ->
                                TvFilterPill(
                                    label = "Season $season",
                                    selected = selectedSeason == season,
                                    onClick = { selectedSeason = season },
                                    testTag = "tv_detail_season_$season",
                                )
                            }
                        }
                    }
                }
            }

            items(visibleEpisodes, key = { "tv_ep_${it.contentId}" }) { ep ->
                val epProgress = watchHistoryMap[ep.contentId]?.progressFraction ?: 0f
                Surface(
                    color = GraphiteNavy,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, NavyDivider),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 28.dp)
                        .tvFocusHighlight(shape = RoundedCornerShape(14.dp), focusedScale = 1.015f, customFocusedColor = LogoBlueHighlight)
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { onWatch(ep, false, false) }
                        .testTag("tv_episode_${ep.contentId}"),
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .width(148.dp)
                                .aspectRatio(16f / 9f)
                                .clip(RoundedCornerShape(10.dp)),
                        ) {
                            AsyncImage(
                                model = resolveWideModel(ep),
                                contentDescription = ep.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize(),
                            )
                            if (epProgress > 0.01f) {
                                LinearProgressIndicator(
                                    progress = { epProgress.coerceIn(0f, 1f) },
                                    color = LogoBlue,
                                    trackColor = NavyDivider,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(4.dp)
                                        .align(Alignment.BottomCenter),
                                )
                            }
                        }
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = "E${ep.episodeNumber ?: 1} · ${ep.title}",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = MetallicSilver,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (ep.description.isNotBlank()) {
                                Text(
                                    text = ep.description,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = SoftSilver,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            if (ep.formattedDuration.isNotBlank()) {
                                Text(
                                    text = ep.formattedDuration,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = LogoBlueHighlight,
                                )
                            }
                        }
                        Icon(
                            imageVector = Icons.Rounded.PlayArrow,
                            contentDescription = "Play episode",
                            tint = LogoOrange,
                            modifier = Modifier.size(30.dp),
                        )
                    }
                }
            }
        }

        if (similarItems.isNotEmpty()) {
            item(key = "tv_detail_similar") {
                Column(
                    modifier = Modifier.padding(horizontal = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = stringResource(R.string.section_more_like_this),
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = MetallicSilver,
                        modifier = Modifier.padding(horizontal = 4.dp),
                    )
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 6.dp),
                    ) {
                        items(similarItems, key = { "sim_${it.contentId}" }) { sim ->
                            TvMediaCard(item = sim, onClick = { onOpenSimilar(sim) })
                        }
                    }
                }
            }
        }
    }
}

/**
 * TV-friendly adaptive download quality chooser reusing shared DownloadQualityOption & DownloadPolicy.
 */
@Composable
internal fun TvDownloadQualityDialog(
    title: String,
    options: List<DownloadQualityOption>,
    isLoading: Boolean,
    preferredQualityId: String,
    onConfirm: (DownloadQualityOption?) -> Unit,
    onDismiss: () -> Unit,
) {
    val defaultId = remember(options, preferredQualityId) {
        DownloadPolicy.selectDefaultQualityId(options, preferredQualityId)
    }
    var selectedId by remember(defaultId) { mutableStateOf(defaultId) }
    val selectedOption = remember(options, selectedId) {
        options.firstOrNull { it.id == selectedId } ?: options.firstOrNull()
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ElevatedGraphiteNavy,
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("Download Quality", color = MetallicSilver, fontWeight = FontWeight.Bold)
                Text(title, style = MaterialTheme.typography.bodySmall, color = SoftSilver, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        },
        text = {
            if (isLoading) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.padding(vertical = 8.dp),
                ) {
                    CircularProgressIndicator(color = LogoBlueHighlight, modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
                    Text("Checking available stream qualities...", color = SoftSilver, style = MaterialTheme.typography.bodySmall)
                }
            } else if (options.isEmpty()) {
                Text(
                    "No adaptive quality options were returned. Confirm to queue using default quality.",
                    color = SoftSilver,
                    style = MaterialTheme.typography.bodySmall,
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    options.forEach { option ->
                        val isSelected = selectedOption?.id == option.id
                        Surface(
                            color = if (isSelected) LogoBlue.copy(alpha = 0.25f) else GraphiteNavy,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, if (isSelected) LogoBlueHighlight else NavyDivider),
                            modifier = Modifier
                                .fillMaxWidth()
                                .tvFocusHighlight(
                                    shape = RoundedCornerShape(12.dp),
                                    focusedScale = 1.02f,
                                    customFocusedColor = LogoBlueHighlight,
                                )
                                .clickable { selectedId = option.id }
                                .testTag("tv_download_quality_${option.id}"),
                        ) {
                            Text(
                                text = option.label,
                                color = MetallicSilver,
                                style = MaterialTheme.typography.labelLarge,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(selectedOption) },
                enabled = !isLoading,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .height(48.dp)
                    .tvFocusHighlight(shape = RoundedCornerShape(12.dp), focusedScale = 1.04f, customFocusedColor = LogoBlueHighlight)
                    .testTag("tv_download_quality_confirm"),
            ) {
                Text(
                    "Start Download",
                    color = if (!isLoading) LogoBlueHighlight else SoftSilver.copy(alpha = 0.4f),
                    fontWeight = FontWeight.Bold,
                )
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .height(48.dp)
                    .tvFocusHighlight(shape = RoundedCornerShape(12.dp), focusedScale = 1.04f, customFocusedColor = LogoBlueHighlight)
                    .testTag("tv_download_quality_cancel"),
            ) {
                Text("Cancel", color = SoftSilver)
            }
        },
    )
}

