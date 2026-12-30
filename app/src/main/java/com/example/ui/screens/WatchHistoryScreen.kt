package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import com.example.domain.model.ContinueWatchingEntry
import com.example.domain.model.PlaybackSyncPolicy
import com.example.ui.components.EmptyCatalogPanel
import com.example.ui.components.resolveCatalogBackdrop
import com.example.ui.player.PlayerPlaybackLogic
import com.example.ui.theme.CardNavy
import com.example.ui.theme.DeepNavy
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.LightBlue
import com.example.ui.theme.MidnightBlack
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SlateDivider
import com.example.ui.theme.SoftBlueGray
import com.example.ui.theme.WarningAmber

@Composable
fun WatchHistoryScreen(
    entries: List<ContinueWatchingEntry>,
    onOpenItem: (String) -> Unit,
    onResumeItem: (String) -> Unit = onOpenItem,
    onRemoveItem: (String) -> Unit,
    onClearAll: () -> Unit,
    pendingSyncCount: Int = 0,
    modifier: Modifier = Modifier,
) {
    var showClearConfirm by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(MidnightBlack)
            .testTag("watch_history_screen"),
        contentPadding = PaddingValues(top = 12.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Watch History", style = MaterialTheme.typography.headlineMedium, color = PureWhite)
                    Text(
                        text = if (entries.isEmpty()) {
                            "Recently watched titles saved locally"
                        } else {
                            "${entries.size} title${if (entries.size == 1) "" else "s"} · Saved locally"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = SoftBlueGray,
                    )
                }
                if (entries.isNotEmpty()) {
                    TextButton(
                        onClick = { showClearConfirm = true },
                        modifier = Modifier.height(48.dp).testTag("history_clear_all_button"),
                    ) {
                        Text("Clear All", color = LightBlue, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }

        item {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .testTag("history_local_sync_notice"),
                shape = RoundedCornerShape(12.dp),
                color = DeepNavy,
                border = BorderStroke(0.75.dp, WarningAmber.copy(alpha = 0.45f)),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(Icons.Rounded.CloudOff, contentDescription = null, tint = WarningAmber, modifier = Modifier.size(18.dp))
                    Text(
                        text = if (pendingSyncCount > 0) {
                            "Stored locally ($pendingSyncCount pending change${if (pendingSyncCount == 1) "" else "s"}). Cross-device sync activates once a backend is connected."
                        } else {
                            "Stored locally on this device. Cross-device sync activates once an account backend is connected."
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = SoftBlueGray,
                    )
                }
            }
        }

        if (entries.isEmpty()) {
            item {
                EmptyCatalogPanel(
                    title = "No Watch History Yet",
                    message = "Titles you watch appear here with your playback progress, dates, and resume points.",
                    icon = Icons.Rounded.History,
                )
            }
        } else {
            items(entries, key = { "${it.profileId}_${it.contentId}" }) { entry ->
                WatchHistoryRow(
                    entry = entry,
                    onOpen = { onOpenItem(entry.contentId) },
                    onResume = { onResumeItem(entry.contentId) },
                    onRemove = { onRemoveItem(entry.contentId) },
                )
            }
        }
    }

    if (showClearConfirm) {
        AlertDialog(
            onDismissRequest = { showClearConfirm = false },
            containerColor = DeepNavy,
            title = { Text("Clear Watch History?", color = PureWhite, fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    "Remove all watched titles and saved resume positions from this device? This action cannot be undone.",
                    color = SoftBlueGray,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showClearConfirm = false
                        onClearAll()
                    },
                    modifier = Modifier.height(48.dp).testTag("history_confirm_clear_all_button"),
                ) {
                    Text("Clear History", color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showClearConfirm = false },
                    modifier = Modifier.height(48.dp),
                ) {
                    Text("Cancel", color = LightBlue)
                }
            },
        )
    }
}

@Composable
private fun WatchHistoryRow(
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
    val fallbackRes = resolveCatalogBackdrop(
        com.example.domain.model.CatalogItem(
            contentId = entry.contentId,
            title = entry.title,
            category = entry.category,
            posterUrl = entry.posterUrl,
            thumbnailUrl = entry.thumbnailUrl,
        ),
    )
    val previewPainter = if (LocalInspectionMode.current) painterResource(fallbackRes) else null

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onOpen)
            .testTag("history_row_${entry.contentId}"),
        shape = RoundedCornerShape(14.dp),
        color = CardNavy,
        border = BorderStroke(0.75.dp, SlateDivider),
    ) {
        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    modifier = Modifier
                        .width(108.dp)
                        .aspectRatio(16f / 9f)
                        .clip(RoundedCornerShape(8.dp))
                        .background(MidnightBlack),
                ) {
                    AsyncImage(
                        model = entry.thumbnailUrl.ifBlank { entry.posterUrl }.ifBlank { fallbackRes },
                        contentDescription = entry.title,
                        placeholder = previewPainter,
                        error = previewPainter,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                    LinearProgressIndicator(
                        progress = { if (entry.completed) 1f else entry.progressFraction },
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .height(3.dp),
                        color = ElectricBlue,
                        trackColor = MidnightBlack.copy(alpha = 0.72f),
                    )
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(
                        text = entry.title,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = PureWhite,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "$typeLabel · $lastWatchedLabel",
                        style = MaterialTheme.typography.labelSmall,
                        color = SoftBlueGray,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = if (entry.completed) {
                            "Completed"
                        } else if (canResume) {
                            "Saved at ${formatMs(entry.positionMs)}" + if (entry.durationMs > 0L) " / ${formatMs(entry.durationMs)}" else ""
                        } else {
                            "Started"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = if (entry.completed) SoftBlueGray else LightBlue,
                    )
                }
                IconButton(
                    onClick = onRemove,
                    modifier = Modifier.testTag("history_remove_${entry.contentId}"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = "Remove ${entry.title} from Watch History",
                        tint = SoftBlueGray,
                    )
                }
            }

            if (canResume) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                ) {
                    TextButton(
                        onClick = onResume,
                        modifier = Modifier.height(48.dp).testTag("history_resume_${entry.contentId}"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PlayArrow,
                            contentDescription = null,
                            tint = LightBlue,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = " Resume Watching",
                            color = LightBlue,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }
        }
    }
}

