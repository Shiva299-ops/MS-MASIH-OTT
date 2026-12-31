package com.example.ui.tv.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.domain.model.CatalogItem
import com.example.domain.model.ContinueWatchingEntry
import com.example.domain.model.LegalDocument
import com.example.domain.model.LegalDocuments
import com.example.domain.model.PlaybackSyncPolicy
import com.example.ui.components.resolveCatalogBackdrop
import com.example.ui.components.resolveWideModel
import com.example.ui.player.PlayerPlaybackLogic
import com.example.ui.theme.GraphiteNavy
import com.example.ui.theme.LogoBlue
import com.example.ui.theme.LogoBlueHighlight
import com.example.ui.theme.MetallicSilver
import com.example.ui.theme.MidnightNavy
import com.example.ui.theme.NavyDivider
import com.example.ui.theme.SoftSilver
import com.example.ui.screens.HistoryFilter
import com.example.ui.tv.tvFocusHighlight

/**
 * TV-friendly Watch History screen reusing shared Room-backed ContinueWatchingEntry records.
 */
@Composable
fun TvWatchHistoryScreen(
    entries: List<ContinueWatchingEntry>,
    pendingSyncCount: Int = 0,
    onBack: () -> Unit,
    onOpenItem: (String) -> Unit,
    onResumeItem: (String) -> Unit,
    onWatchAgain: (String) -> Unit = onResumeItem,
    onRemoveItem: (String) -> Unit,
    onClearAll: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var confirmClearAll by remember { mutableStateOf(false) }
    var selectedFilter by remember { mutableStateOf(HistoryFilter.ALL) }
    val inProgressCount = remember(entries) {
        entries.count { !it.completed && PlayerPlaybackLogic.shouldOfferResume(it) }
    }
    val completedCount = remember(entries) {
        entries.count { it.completed }
    }
    val filteredEntries = remember(entries, selectedFilter) {
        when (selectedFilter) {
            HistoryFilter.ALL -> entries
            HistoryFilter.IN_PROGRESS -> entries.filter { !it.completed && PlayerPlaybackLogic.shouldOfferResume(it) }
            HistoryFilter.COMPLETED -> entries.filter { it.completed }
        }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("tv_watch_history_screen"),
        contentPadding = PaddingValues(horizontal = 24.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            TvSubScreenHeader(
                title = "Watch History",
                subtitle = if (entries.isEmpty()) {
                    "Recently watched titles saved locally on this TV"
                } else {
                    "${entries.size} title${if (entries.size == 1) "" else "s"} · Saved locally on this TV"
                },
                onBack = onBack,
                testTag = "tv_watch_history",
            )
        }

        item {
            val syncNotice = if (pendingSyncCount > 0) {
                "Stored locally ($pendingSyncCount pending change${if (pendingSyncCount == 1) "" else "s"}). Cross-device sync activates once a backend is connected."
            } else {
                "Stored locally on this device. Cross-device sync activates once an account backend is connected."
            }
            TvNoticeBanner(
                text = syncNotice,
                testTag = "tv_history_local_sync_notice",
            )
        }

        if (entries.isNotEmpty()) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        HistoryFilter.entries.forEach { filter ->
                            val count = when (filter) {
                                HistoryFilter.ALL -> entries.size
                                HistoryFilter.IN_PROGRESS -> inProgressCount
                                HistoryFilter.COMPLETED -> completedCount
                            }
                            TvFilterPill(
                                label = "${filter.label} ($count)",
                                selected = selectedFilter == filter,
                                onClick = { selectedFilter = filter },
                                testTag = "tv_history_filter_${filter.name.lowercase()}",
                            )
                        }
                    }
                    TvActionChip(
                        label = "Clear All",
                        icon = Icons.Rounded.DeleteSweep,
                        onClick = { confirmClearAll = true },
                        testTag = "tv_history_clear_all_button",
                    )
                }
            }
        }

        if (entries.isEmpty()) {
            item {
                Surface(
                    color = GraphiteNavy,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, NavyDivider),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("tv_watch_history_empty"),
                ) {
                    Column(
                        modifier = Modifier.padding(28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.History,
                            contentDescription = null,
                            tint = LogoBlueHighlight,
                            modifier = Modifier.size(36.dp),
                        )
                        Text(
                            text = "No Watch History Yet",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = MetallicSilver,
                        )
                        Text(
                            text = "Titles you watch appear here with your playback progress, dates, and resume points.",
                            style = MaterialTheme.typography.bodySmall,
                            color = SoftSilver,
                        )
                    }
                }
            }
        } else if (filteredEntries.isEmpty()) {
            item {
                Surface(
                    color = GraphiteNavy,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, NavyDivider),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("tv_watch_history_filtered_empty"),
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = "No ${selectedFilter.label} Titles",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = MetallicSilver,
                        )
                        Text(
                            text = when (selectedFilter) {
                                HistoryFilter.IN_PROGRESS -> "Unfinished movies and episodes with resume positions appear here."
                                HistoryFilter.COMPLETED -> "Titles you finish watching will appear here so you can replay them anytime."
                                HistoryFilter.ALL -> "No watch history entries found."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = SoftSilver,
                        )
                    }
                }
            }
        } else {
            items(filteredEntries, key = { "${it.profileId}_${it.contentId}" }) { entry ->
                TvWatchHistoryRow(
                    entry = entry,
                    onOpen = { onOpenItem(entry.contentId) },
                    onResume = {
                        if (entry.completed) onWatchAgain(entry.contentId) else onResumeItem(entry.contentId)
                    },
                    onRemove = { onRemoveItem(entry.contentId) },
                )
            }
        }
    }

    if (confirmClearAll) {
        TvConfirmDialog(
            title = "Clear Watch History?",
            message = "Remove all watched titles and saved resume positions from this device? This action cannot be undone.",
            confirmLabel = "Clear History",
            onConfirm = {
                confirmClearAll = false
                onClearAll()
            },
            onDismiss = { confirmClearAll = false },
        )
    }
}

@Composable
private fun TvWatchHistoryRow(
    entry: ContinueWatchingEntry,
    onOpen: () -> Unit,
    onResume: () -> Unit,
    onRemove: () -> Unit,
) {
    val canResume = PlayerPlaybackLogic.shouldOfferResume(entry)
    val lastWatchedLabel = remember(entry.lastWatchedAt) {
        PlaybackSyncPolicy.formatLastWatchedDate(entry.lastWatchedAt)
    }
    val typeLabel = remember(entry.contentType, entry.episodeLabel, entry.category) {
        val base = when (entry.contentType.lowercase()) {
            "episode" -> "Episode"
            "series" -> "Series"
            "movie" -> "Movie"
            else -> entry.category.displayName
        }
        if (entry.episodeLabel.isNotBlank()) "$base · ${entry.episodeLabel}" else base
    }
    val artworkItem = remember(entry) {
        CatalogItem(
            contentId = entry.contentId,
            title = entry.title,
            category = entry.category,
            posterUrl = entry.posterUrl,
            thumbnailUrl = entry.thumbnailUrl,
        )
    }
    val fallbackRes = resolveCatalogBackdrop(artworkItem)
    val previewPainter = if (LocalInspectionMode.current) painterResource(fallbackRes) else null

    Surface(
        color = GraphiteNavy,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, NavyDivider),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("tv_history_row_${entry.contentId}"),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Box(
                    modifier = Modifier
                        .width(136.dp)
                        .aspectRatio(16f / 9f)
                        .clip(RoundedCornerShape(10.dp))
                        .background(MidnightNavy),
                ) {
                    AsyncImage(
                        model = resolveWideModel(artworkItem),
                        contentDescription = entry.title,
                        placeholder = previewPainter,
                        error = previewPainter,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Text(
                        text = entry.title,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = MetallicSilver,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = listOfNotNull(typeLabel, lastWatchedLabel.takeIf { it.isNotBlank() }).joinToString(" · "),
                        style = MaterialTheme.typography.bodySmall,
                        color = SoftSilver,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (entry.durationMs > 0L) {
                        val progress = (entry.positionMs.toFloat() / entry.durationMs.toFloat()).coerceIn(0f, 1f)
                        LinearProgressIndicator(
                            progress = { progress },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(5.dp)
                                .clip(RoundedCornerShape(4.dp)),
                            color = LogoBlue,
                            trackColor = NavyDivider,
                        )
                        val pct = (progress * 100f).toInt().coerceIn(0, 100)
                        val statusText = when {
                            entry.completed -> "Completed"
                            canResume -> "$pct% watched · Ready to resume"
                            else -> "$pct% watched"
                        }
                        Text(
                            text = statusText,
                            style = MaterialTheme.typography.labelSmall,
                            color = LogoBlueHighlight,
                        )
                    } else if (entry.completed) {
                        Text(
                            text = "Completed",
                            style = MaterialTheme.typography.labelSmall,
                            color = LogoBlueHighlight,
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TvActionChip(
                    label = when {
                        canResume -> "Resume"
                        entry.completed -> "Watch Again"
                        else -> "Play"
                    },
                    icon = Icons.Rounded.PlayArrow,
                    onClick = onResume,
                    testTag = "tv_history_resume_${entry.contentId}",
                )
                TvActionChip(
                    label = "Details",
                    icon = Icons.Rounded.Info,
                    onClick = onOpen,
                    testTag = "tv_history_details_${entry.contentId}",
                )
                TvActionChip(
                    label = "Remove",
                    icon = Icons.Rounded.Delete,
                    onClick = onRemove,
                    testTag = "tv_history_remove_${entry.contentId}",
                )
            }
        }
    }
}

/**
 * TV Privacy Policy screen reusing shared LegalDocuments draft content.
 */
@Composable
fun TvPrivacyPolicyScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    TvLegalDocumentScreen(
        document = LegalDocuments.privacyPolicy,
        testTag = "tv_privacy_policy_screen",
        backTestTag = "tv_privacy_policy",
        onBack = onBack,
        modifier = modifier,
    )
}

/**
 * TV Terms & Conditions screen reusing shared LegalDocuments draft content.
 */
@Composable
fun TvTermsConditionsScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    TvLegalDocumentScreen(
        document = LegalDocuments.termsAndConditions,
        testTag = "tv_terms_conditions_screen",
        backTestTag = "tv_terms_conditions",
        onBack = onBack,
        modifier = modifier,
    )
}

@Composable
private fun TvLegalDocumentScreen(
    document: LegalDocument,
    testTag: String,
    backTestTag: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag(testTag),
        contentPadding = PaddingValues(horizontal = 24.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            TvSubScreenHeader(
                title = document.title,
                subtitle = document.subtitle,
                onBack = onBack,
                testTag = backTestTag,
            )
        }

        item {
            TvNoticeBanner(
                text = document.noticeBanner,
                testTag = "${testTag}_draft_notice",
            )
        }

        items(document.sections.size) { index ->
            val (title, body) = document.sections[index]
            Surface(
                color = GraphiteNavy,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, NavyDivider),
                modifier = Modifier
                    .fillMaxWidth()
                    .tvFocusHighlight(shape = RoundedCornerShape(14.dp), focusedScale = 1.01f)
                    .focusable()
                    .testTag("${testTag}_section_$index"),
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = MetallicSilver,
                    )
                    Text(
                        text = body,
                        style = MaterialTheme.typography.bodyMedium,
                        color = SoftSilver,
                    )
                }
            }
        }
    }
}
