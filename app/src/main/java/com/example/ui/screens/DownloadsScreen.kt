package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ClosedCaption
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.DownloadForOffline
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material.icons.rounded.WifiOff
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
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
import com.example.domain.model.DownloadItem
import com.example.domain.model.DownloadPolicy
import com.example.domain.model.DownloadStatus
import com.example.domain.model.SeriesDownloadGroup
import com.example.domain.model.UrlValidator
import com.example.ui.components.EmptyCatalogPanel
import com.example.ui.theme.CardNavy
import com.example.ui.theme.DeepNavy
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.LightBlue
import com.example.ui.theme.MidnightBlack
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SlateDivider
import com.example.ui.theme.SoftBlueGray
import com.example.ui.theme.WarningAmber
import com.example.ui.viewmodel.DownloadsUiState
import java.util.Locale

private sealed interface ConfirmBulkAction {
    data object DeleteAll : ConfirmBulkAction
    data object DeleteWatched : ConfirmBulkAction
    data class DeleteSeries(val seriesId: String, val seriesTitle: String, val episodeCount: Int, val totalBytes: Long) : ConfirmBulkAction
}

@Composable
fun DownloadsScreen(
    state: DownloadsUiState,
    onPlayDownload: (DownloadItem) -> Unit,
    onPause: (String) -> Unit,
    onResume: (String) -> Unit,
    onDelete: (String) -> Unit,
    onPauseAll: () -> Unit = {},
    onResumeAll: () -> Unit = {},
    onDeleteSeries: (String, String) -> Unit = { _, _ -> },
    onDeleteWatched: () -> Unit = {},
    onDeleteAll: () -> Unit = {},
    onRefreshVerification: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val isOffline = state.networkSnapshot.isOffline
    val library = state.library
    val lowStorage = state.storage.availableDeviceBytes in 1L until DownloadPolicy.MIN_FREE_STORAGE_BYTES
    val expandedSeries = remember { mutableStateMapOf<String, Boolean>() }
    var pendingBulkConfirm by remember { mutableStateOf<ConfirmBulkAction?>(null) }

    val hasActiveTransfers = library.activeQueue.any {
        it.status == DownloadStatus.DOWNLOADING || it.status == DownloadStatus.QUEUED
    }
    val hasResumableTransfers = library.activeQueue.any {
        it.status == DownloadStatus.PAUSED || it.status == DownloadStatus.FAILED
    }

    pendingBulkConfirm?.let { action ->
        val (titleText, bodyText, confirmLabel) = when (action) {
            ConfirmBulkAction.DeleteAll -> Triple(
                "Delete All Downloads?",
                "Remove all ${state.downloads.size} download(s) from this device? This frees app-private offline storage.",
                stringResource(R.string.download_delete_all),
            )
            ConfirmBulkAction.DeleteWatched -> Triple(
                "Delete Watched Downloads?",
                "Remove ${state.watchedDownloadCount} completed download(s) (~${formatBytes(state.watchedDownloadBytes)}) from your downloads?",
                stringResource(R.string.download_delete_watched),
            )
            is ConfirmBulkAction.DeleteSeries -> Triple(
                "Delete Series?",
                "Remove ${action.episodeCount} downloaded episode(s) of ${action.seriesTitle} (~${formatBytes(action.totalBytes)}) from your downloads?",
                stringResource(R.string.download_delete_series),
            )
        }
        AlertDialog(
            onDismissRequest = { pendingBulkConfirm = null },
            containerColor = DeepNavy,
            titleContentColor = PureWhite,
            textContentColor = SoftBlueGray,
            title = { Text(titleText, fontWeight = FontWeight.Bold) },
            text = { Text(bodyText) },
            dismissButton = {
                TextButton(
                    onClick = { pendingBulkConfirm = null },
                    modifier = Modifier.height(48.dp),
                ) {
                    Text(stringResource(R.string.action_cancel), color = SoftBlueGray)
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        when (action) {
                            ConfirmBulkAction.DeleteAll -> onDeleteAll()
                            ConfirmBulkAction.DeleteWatched -> onDeleteWatched()
                            is ConfirmBulkAction.DeleteSeries -> onDeleteSeries(action.seriesId, action.seriesTitle)
                        }
                        pendingBulkConfirm = null
                    },
                    modifier = Modifier.height(48.dp).testTag("downloads_confirm_bulk_delete_button"),
                ) {
                    Text(confirmLabel, color = WarningAmber, fontWeight = FontWeight.Bold)
                }
            },
        )
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .testTag("downloads_screen"),
        contentPadding = PaddingValues(top = 12.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // Dedicated Offline Mode Banner
        item(key = "offline_banner") {
            AnimatedVisibility(
                visible = isOffline,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically(),
            ) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .testTag("offline_mode_banner"),
                    shape = RoundedCornerShape(16.dp),
                    color = DeepNavy,
                    border = BorderStroke(1.dp, WarningAmber.copy(alpha = 0.7f)),
                ) {
                    Row(
                        modifier = Modifier
                            .background(
                                Brush.horizontalGradient(
                                    listOf(DeepNavy, CardNavy),
                                ),
                            )
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(WarningAmber.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.WifiOff,
                                contentDescription = stringResource(R.string.cd_offline_status),
                                tint = WarningAmber,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = stringResource(R.string.offline_mode_title),
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = PureWhite,
                            )
                            Text(
                                text = stringResource(R.string.offline_mode_message),
                                style = MaterialTheme.typography.bodySmall,
                                color = SoftBlueGray,
                            )
                        }
                        IconButton(
                            onClick = onRefreshVerification,
                            modifier = Modifier.testTag("offline_retry_network_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = stringResource(R.string.action_retry),
                                tint = LightBlue,
                            )
                        }
                    }
                }
            }
        }

        // Device Storage Summary Card with Segmented App/Other/Free Bar & Bulk Cleanup
        item(key = "storage_card") {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .testTag("download_storage_card"),
                shape = RoundedCornerShape(16.dp),
                color = CardNavy,
                border = BorderStroke(0.75.dp, if (lowStorage) WarningAmber.copy(alpha = 0.65f) else SlateDivider),
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(Icons.Rounded.Storage, contentDescription = null, tint = ElectricBlue)
                            Column {
                                Text(
                                    text = "Downloads",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = PureWhite,
                                )
                                Text(
                                    text = if (isOffline) {
                                        "Offline Library · App-Private Storage"
                                    } else if (state.wifiOnlyDownloads) {
                                        "Wi-Fi Only Downloads Enabled"
                                    } else {
                                        "Wi-Fi & Mobile Data Downloads"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = SoftBlueGray,
                                )
                            }
                        }
                        Text(
                            text = "${library.playableCount} Ready",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = LightBlue,
                        )
                    }

                    // Segmented storage bar: App Downloads vs Other Used vs Free Space
                    val appFrac = state.storage.appDownloadsFraction
                    val otherFrac = state.storage.otherUsedFraction.coerceAtMost((1f - appFrac).coerceAtLeast(0f))
                    val freeFrac = (1f - appFrac - otherFrac).coerceAtLeast(0f)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(DeepNavy)
                            .testTag("download_storage_segmented_bar"),
                    ) {
                        if (appFrac > 0f) {
                            Box(
                                modifier = Modifier
                                    .fillMaxHeight()
                                    .weight(appFrac.coerceAtLeast(0.01f))
                                    .background(if (lowStorage) WarningAmber else ElectricBlue),
                            )
                        }
                        if (otherFrac > 0f) {
                            Box(
                                modifier = Modifier
                                    .fillMaxHeight()
                                    .weight(otherFrac)
                                    .background(SoftBlueGray.copy(alpha = 0.45f)),
                            )
                        }
                        if (freeFrac > 0f) {
                            Spacer(
                                modifier = Modifier
                                    .fillMaxHeight()
                                    .weight(freeFrac),
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        StorageLegendDot(
                            color = if (lowStorage) WarningAmber else ElectricBlue,
                            label = "App: ${formatBytes(state.storage.appDownloadsBytes)}",
                        )
                        StorageLegendDot(
                            color = SoftBlueGray.copy(alpha = 0.55f),
                            label = "Other: ${formatBytes(state.storage.otherUsedBytes)}",
                        )
                        StorageLegendDot(
                            color = DeepNavy,
                            label = "Free: ${formatBytes(state.storage.availableDeviceBytes)}",
                            border = true,
                        )
                    }

                    if (lowStorage) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(Icons.Rounded.WarningAmber, contentDescription = null, tint = WarningAmber, modifier = Modifier.size(16.dp))
                            Text(
                                text = "Low device storage. Delete watched downloads to free up space.",
                                style = MaterialTheme.typography.labelSmall,
                                color = WarningAmber,
                            )
                        }
                    }

                    if (state.watchedDownloadCount > 0 || state.downloads.isNotEmpty()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            if (state.watchedDownloadCount > 0) {
                                TextButton(
                                    onClick = { pendingBulkConfirm = ConfirmBulkAction.DeleteWatched },
                                    modifier = Modifier.height(48.dp).testTag("downloads_delete_watched_button"),
                                ) {
                                    Icon(Icons.Rounded.DeleteSweep, contentDescription = null, tint = LightBlue, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(
                                        text = stringResource(R.string.download_delete_watched) + " (${state.watchedDownloadCount})",
                                        color = LightBlue,
                                        style = MaterialTheme.typography.labelMedium,
                                    )
                                }
                            }
                            if (state.downloads.isNotEmpty()) {
                                TextButton(
                                    onClick = { pendingBulkConfirm = ConfirmBulkAction.DeleteAll },
                                    modifier = Modifier.height(48.dp).testTag("downloads_delete_all_button"),
                                ) {
                                    Icon(Icons.Rounded.DeleteOutline, contentDescription = null, tint = WarningAmber, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(
                                        text = stringResource(R.string.download_delete_all),
                                        color = WarningAmber,
                                        style = MaterialTheme.typography.labelMedium,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Empty State when no playable or queued downloads exist
        if (!library.hasPlayableContent && library.activeQueue.isEmpty() && library.expiredItems.isEmpty()) {
            item(key = "empty_downloads") {
                EmptyCatalogPanel(
                    title = if (isOffline) "No Downloads Saved Offline" else "No Offline Downloads",
                    message = if (isOffline) {
                        "Connect to Wi-Fi or mobile data to download authorized movies and series. Local preview titles do not carry downloadable media files."
                    } else {
                        "Titles cleared for offline viewing can be downloaded from their detail screen with background progress, pause, resume, and delete controls."
                    },
                    icon = if (isOffline) Icons.Rounded.WifiOff else Icons.Rounded.DownloadForOffline,
                )
            }
        }

        // Verified Playable Movies & Specials
        if (library.movies.isNotEmpty()) {
            item(key = "section_movies") {
                SectionHeaderLabel(
                    title = "Movies & Specials",
                    subtitle = "${library.movies.size} ready offline",
                    icon = Icons.Rounded.Movie,
                )
            }
            items(library.movies, key = { "movie_${it.profileId}_${it.contentId}" }) { item ->
                PlayableDownloadCard(
                    item = item,
                    onPlay = { onPlayDownload(item) },
                    onDelete = { onDelete(item.contentId) },
                )
            }
        }

        // Verified Playable Series grouped by Series -> Season -> Episode
        if (library.seriesGroups.isNotEmpty()) {
            item(key = "section_series") {
                SectionHeaderLabel(
                    title = "Series",
                    subtitle = "${library.seriesGroups.size} shows saved",
                    icon = Icons.Rounded.Tv,
                )
            }
            items(library.seriesGroups, key = { "series_${it.seriesId}" }) { group ->
                val expanded = expandedSeries[group.seriesId] ?: true
                SeriesDownloadGroupCard(
                    group = group,
                    expanded = expanded,
                    onToggleExpand = { expandedSeries[group.seriesId] = !expanded },
                    onPlayEpisode = onPlayDownload,
                    onDeleteEpisode = { onDelete(it.contentId) },
                    onDeleteSeries = {
                        pendingBulkConfirm = ConfirmBulkAction.DeleteSeries(
                            seriesId = group.seriesId,
                            seriesTitle = group.seriesTitle,
                            episodeCount = group.totalEpisodes,
                            totalBytes = group.totalBytes,
                        )
                    },
                )
            }
        }

        // Active, Paused, Queued & Failed Transfers (online only — hidden offline per approved plan)
        if (!isOffline && library.activeQueue.isNotEmpty()) {
            item(key = "section_queue") {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    SectionHeaderLabel(
                        title = "Queue & Transfers",
                        subtitle = "${library.activeQueue.size} not yet playable offline",
                        icon = Icons.Rounded.DownloadForOffline,
                    )
                    if (hasActiveTransfers || hasResumableTransfers) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                        ) {
                            if (hasActiveTransfers) {
                                TextButton(
                                    onClick = onPauseAll,
                                    modifier = Modifier.height(48.dp).testTag("downloads_pause_all_button"),
                                ) {
                                    Icon(Icons.Rounded.Pause, contentDescription = null, tint = LightBlue, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(stringResource(R.string.download_pause_all), color = LightBlue, style = MaterialTheme.typography.labelMedium)
                                }
                            }
                            if (hasResumableTransfers) {
                                TextButton(
                                    onClick = onResumeAll,
                                    modifier = Modifier.height(48.dp).testTag("downloads_resume_all_button"),
                                ) {
                                    Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = ElectricBlue, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(stringResource(R.string.download_resume_all), color = ElectricBlue, style = MaterialTheme.typography.labelMedium)
                                }
                            }
                        }
                    }
                }
            }
            items(library.activeQueue, key = { "queue_${it.profileId}_${it.contentId}" }) { item ->
                QueueTransferCard(
                    item = item,
                    onPause = { onPause(item.contentId) },
                    onResume = { onResume(item.contentId) },
                    onDelete = { onDelete(item.contentId) },
                )
            }
        }

        // Expired Licences (online only — hidden offline so offline view only shows playable items)
        if (!isOffline && library.expiredItems.isNotEmpty()) {
            item(key = "section_expired") {
                SectionHeaderLabel(
                    title = "Expired Licences",
                    subtitle = "Reconnect online to renew",
                    icon = Icons.Rounded.ErrorOutline,
                )
            }
            items(library.expiredItems, key = { "expired_${it.profileId}_${it.contentId}" }) { item ->
                ExpiredDownloadCard(
                    item = item,
                    onDelete = { onDelete(item.contentId) },
                )
            }
        }

        // Non-interactive note while offline if queued/failed/expired items are hidden
        if (isOffline && library.hiddenOfflinePendingCount > 0) {
            item(key = "offline_hidden_pending_note") {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .testTag("offline_hidden_queue_note"),
                    shape = RoundedCornerShape(12.dp),
                    color = DeepNavy,
                    border = BorderStroke(0.75.dp, SlateDivider),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(Icons.Rounded.Wifi, contentDescription = null, tint = SoftBlueGray, modifier = Modifier.size(16.dp))
                        Text(
                            text = stringResource(R.string.offline_hidden_queue_note, library.hiddenOfflinePendingCount),
                            style = MaterialTheme.typography.bodySmall,
                            color = SoftBlueGray,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StorageLegendDot(
    color: Color,
    label: String,
    border: Boolean = false,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Surface(
            modifier = Modifier.size(8.dp),
            shape = RoundedCornerShape(2.dp),
            color = color,
            border = if (border) BorderStroke(0.75.dp, SlateDivider) else null,
        ) {}
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = SoftBlueGray,
            maxLines = 1,
        )
    }
}

@Composable
private fun SectionHeaderLabel(
    title: String,
    subtitle: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(icon, contentDescription = null, tint = LightBlue, modifier = Modifier.size(18.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = PureWhite,
            )
        }
        Text(
            text = subtitle,
            style = MaterialTheme.typography.labelSmall,
            color = SoftBlueGray,
        )
    }
}

@Composable
private fun PlayableDownloadCard(
    item: DownloadItem,
    onPlay: () -> Unit,
    onDelete: () -> Unit,
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onPlay)
            .testTag("download_playable_${item.contentId}"),
        shape = RoundedCornerShape(14.dp),
        color = CardNavy,
        border = BorderStroke(0.75.dp, ElectricBlue.copy(alpha = 0.45f)),
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            DownloadPosterBox(posterUrl = item.posterUrl, title = item.title, completed = true)
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = PureWhite,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = LightBlue, modifier = Modifier.size(14.dp))
                    Text(
                        text = buildString {
                            append("Ready Offline · ")
                            append(formatBytes(item.displayBytes))
                            if (item.episodeBadge.isNotBlank()) append(" · ${item.episodeBadge}")
                            if (item.qualityLabel.isNotBlank()) append(" · ${item.qualityLabel}")
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = LightBlue,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (item.subtitleLocalUri.isNotBlank()) {
                        Icon(
                            imageVector = Icons.Rounded.ClosedCaption,
                            contentDescription = "Offline subtitles available",
                            tint = SoftBlueGray,
                            modifier = Modifier.size(14.dp),
                        )
                    }
                }
            }
            IconButton(onClick = onPlay, modifier = Modifier.testTag("download_play_${item.contentId}")) {
                Icon(Icons.Rounded.PlayArrow, contentDescription = stringResource(R.string.cd_play), tint = ElectricBlue)
            }
            IconButton(onClick = onDelete, modifier = Modifier.testTag("download_delete_${item.contentId}")) {
                Icon(Icons.Rounded.DeleteOutline, contentDescription = stringResource(R.string.cd_delete), tint = SoftBlueGray)
            }
        }
    }
}

@Composable
private fun SeriesDownloadGroupCard(
    group: SeriesDownloadGroup,
    expanded: Boolean,
    onToggleExpand: () -> Unit,
    onPlayEpisode: (DownloadItem) -> Unit,
    onDeleteEpisode: (DownloadItem) -> Unit,
    onDeleteSeries: () -> Unit,
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .testTag("download_series_${group.seriesId}"),
        shape = RoundedCornerShape(16.dp),
        color = CardNavy,
        border = BorderStroke(0.75.dp, SlateDivider),
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onToggleExpand)
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                DownloadPosterBox(posterUrl = group.posterUrl, title = group.seriesTitle, completed = true)
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(
                        text = group.seriesTitle,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = PureWhite,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "${group.totalEpisodes} episode${if (group.totalEpisodes == 1) "" else "s"} · ${formatBytes(group.totalBytes)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = LightBlue,
                    )
                }
                IconButton(
                    onClick = onDeleteSeries,
                    modifier = Modifier.testTag("download_delete_series_${group.seriesId}"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = stringResource(R.string.download_delete_series),
                        tint = SoftBlueGray,
                    )
                }
                Icon(
                    imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    contentDescription = if (expanded) "Collapse series" else "Expand series",
                    tint = SoftBlueGray,
                )
            }
            AnimatedVisibility(visible = expanded) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MidnightBlack.copy(alpha = 0.45f))
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    group.seasons.forEach { season ->
                        Text(
                            text = "Season ${season.seasonNumber}",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = LightBlue,
                            modifier = Modifier.padding(top = 4.dp, start = 4.dp),
                        )
                        season.episodes.forEach { ep ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(DeepNavy)
                                    .clickable { onPlayEpisode(ep) }
                                    .padding(horizontal = 12.dp, vertical = 8.dp)
                                    .testTag("download_episode_${ep.contentId}"),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = if (ep.episodeNumber != null) "E${ep.episodeNumber} · ${ep.title}" else ep.title,
                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                        color = PureWhite,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                                    ) {
                                        Text(
                                            text = buildString {
                                                append("Ready Offline · ")
                                                append(formatBytes(ep.displayBytes))
                                                if (ep.qualityLabel.isNotBlank()) append(" · ${ep.qualityLabel}")
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = SoftBlueGray,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        if (ep.subtitleLocalUri.isNotBlank()) {
                                            Icon(
                                                imageVector = Icons.Rounded.ClosedCaption,
                                                contentDescription = "Offline subtitles available",
                                                tint = SoftBlueGray,
                                                modifier = Modifier.size(13.dp),
                                            )
                                        }
                                    }
                                }
                                IconButton(onClick = { onPlayEpisode(ep) }) {
                                    Icon(Icons.Rounded.PlayArrow, contentDescription = stringResource(R.string.cd_play), tint = ElectricBlue)
                                }
                                IconButton(onClick = { onDeleteEpisode(ep) }) {
                                    Icon(Icons.Rounded.DeleteOutline, contentDescription = stringResource(R.string.cd_delete), tint = SoftBlueGray)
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
private fun QueueTransferCard(
    item: DownloadItem,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onDelete: () -> Unit,
) {
    val isFailed = item.status == DownloadStatus.FAILED
    val accent = when {
        isFailed -> WarningAmber
        item.isWaitingForWifi -> WarningAmber
        else -> LightBlue
    }
    val pct = item.progressPercentInt

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .testTag("download_item_${item.contentId}"),
        shape = RoundedCornerShape(14.dp),
        color = CardNavy,
        border = BorderStroke(0.75.dp, if (isFailed || item.isWaitingForWifi) WarningAmber.copy(alpha = 0.6f) else SlateDivider),
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            DownloadPosterBox(posterUrl = item.posterUrl, title = item.title, completed = false)
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(item.title, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold), color = PureWhite, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    text = buildString {
                        when {
                            item.isWaitingForWifi -> append("Waiting for Wi-Fi")
                            else -> append(item.status.name.lowercase().replaceFirstChar { it.uppercase() })
                        }
                        if (pct != null && (item.status == DownloadStatus.DOWNLOADING || item.status == DownloadStatus.QUEUED)) {
                            append(" · $pct%")
                        }
                        if (item.bytesDownloaded > 0L) append(" · ${formatBytes(item.bytesDownloaded)}")
                        if (item.totalBytes > 0L) append(" / ${formatBytes(item.totalBytes)}")
                        if (item.qualityLabel.isNotBlank()) append(" · ${item.qualityLabel}")
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = accent,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (!item.errorMessage.isNullOrBlank()) {
                    Text(
                        text = item.errorMessage,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isFailed || item.isWaitingForWifi) WarningAmber else SoftBlueGray,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (item.status == DownloadStatus.DOWNLOADING || item.status == DownloadStatus.QUEUED) {
                    if (item.hasDeterminateProgress) {
                        LinearProgressIndicator(
                            progress = { item.progressFraction },
                            modifier = Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(2.dp)),
                            color = ElectricBlue,
                            trackColor = DeepNavy,
                        )
                    } else if (!item.isWaitingForWifi) {
                        LinearProgressIndicator(
                            modifier = Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(2.dp)),
                            color = ElectricBlue,
                            trackColor = DeepNavy,
                        )
                    }
                }
            }
            Row {
                when (item.status) {
                    DownloadStatus.DOWNLOADING, DownloadStatus.QUEUED -> {
                        IconButton(onClick = onPause) {
                            Icon(Icons.Rounded.Pause, contentDescription = stringResource(R.string.cd_pause_download), tint = ElectricBlue)
                        }
                    }
                    DownloadStatus.PAUSED -> {
                        IconButton(onClick = onResume) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = stringResource(R.string.cd_resume_download), tint = ElectricBlue)
                        }
                    }
                    DownloadStatus.FAILED -> {
                        IconButton(onClick = onResume) {
                            Icon(Icons.Rounded.Refresh, contentDescription = stringResource(R.string.cd_retry_download), tint = WarningAmber)
                        }
                    }
                    DownloadStatus.COMPLETED -> Unit
                }
                IconButton(onClick = onDelete) {
                    Icon(Icons.Rounded.DeleteOutline, contentDescription = stringResource(R.string.cd_delete), tint = SoftBlueGray)
                }
            }
        }
    }
}

@Composable
private fun ExpiredDownloadCard(
    item: DownloadItem,
    onDelete: () -> Unit,
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .testTag("download_expired_${item.contentId}"),
        shape = RoundedCornerShape(14.dp),
        color = CardNavy,
        border = BorderStroke(0.75.dp, WarningAmber.copy(alpha = 0.6f)),
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            DownloadPosterBox(posterUrl = item.posterUrl, title = item.title, completed = false)
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(item.title, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold), color = PureWhite, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("Licence expired · Reconnect to renew", style = MaterialTheme.typography.bodySmall, color = WarningAmber)
            }
            IconButton(onClick = onDelete) {
                Icon(Icons.Rounded.DeleteOutline, contentDescription = stringResource(R.string.cd_delete), tint = SoftBlueGray)
            }
        }
    }
}

@Composable
private fun DownloadPosterBox(
    posterUrl: String,
    title: String,
    completed: Boolean,
) {
    Box(
        modifier = Modifier
            .width(56.dp)
            .height(74.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(DeepNavy),
        contentAlignment = Alignment.Center,
    ) {
        if (UrlValidator.isSafeImageUrl(posterUrl)) {
            AsyncImage(
                model = posterUrl,
                contentDescription = title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            Icon(
                imageVector = if (completed) Icons.Rounded.DownloadDone else Icons.Rounded.DownloadForOffline,
                contentDescription = null,
                tint = if (completed) ElectricBlue else SoftBlueGray,
            )
        }
    }
}

private fun formatBytes(bytes: Long): String {
    if (bytes <= 0L) return "0 MB"
    val gb = bytes / (1024.0 * 1024.0 * 1024.0)
    return if (gb >= 1.0) {
        String.format(Locale.US, "%.1f GB", gb)
    } else {
        val mb = bytes / (1024.0 * 1024.0)
        if (mb >= 1.0) String.format(Locale.US, "%.0f MB", mb) else "< 1 MB"
    }
}
