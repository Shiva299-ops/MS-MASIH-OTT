package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.Forward10
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.media3.common.C
import androidx.media3.common.PlaybackException
import androidx.media3.common.TrackGroup
import androidx.media3.common.Tracks
import coil.compose.AsyncImage
import com.example.R
import com.example.domain.model.AdaptiveStreamingPolicy
import com.example.domain.model.CatalogItem
import com.example.ui.components.ElectricPrimaryButton
import com.example.ui.components.LocalPreviewMicroBadge
import com.example.ui.components.NavySecondaryButton
import com.example.ui.components.resolveCatalogBackdrop
import com.example.ui.components.resolveWideModel
import com.example.ui.theme.CardNavy
import com.example.ui.theme.DeepNavy
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.LightBlue
import com.example.ui.theme.MidnightBlack
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SlateDivider
import com.example.ui.theme.SoftBlueGray

internal data class TrackOption(
    val label: String,
    val group: TrackGroup? = null,
    val trackIndex: Int = 0,
    val selected: Boolean = false,
    val heightPx: Int = 0,
    val bitrateBps: Int = 0,
    val isAdaptiveAuto: Boolean = false,
    val subtitle: String? = null,
    val prefId: String = "auto",
)

@Composable
internal fun SkipSegmentPill(
    label: String,
    isPreviewSegment: Boolean = false,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier
            .height(48.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .testTag(testTag),
        shape = RoundedCornerShape(10.dp),
        color = DeepNavy.copy(alpha = 0.94f),
        border = BorderStroke(1.dp, LightBlue.copy(alpha = 0.85f)),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Column(verticalArrangement = Arrangement.Center) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = PureWhite,
                )
                if (isPreviewSegment) {
                    Text(
                        text = "PREVIEW TIMING",
                        style = MaterialTheme.typography.labelSmall,
                        color = LightBlue,
                    )
                }
            }
            Icon(
                imageVector = Icons.Rounded.FastForward,
                contentDescription = null,
                tint = LightBlue,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

@Composable
internal fun EpisodePreviewThumbnail(
    episode: CatalogItem,
    modifier: Modifier = Modifier,
) {
    val fallbackRes = resolveCatalogBackdrop(episode)
    val previewPainter = if (LocalInspectionMode.current) painterResource(fallbackRes) else null
    Box(
        modifier = modifier
            .aspectRatio(16f / 9f)
            .clip(RoundedCornerShape(10.dp))
            .background(DeepNavy),
    ) {
        AsyncImage(
            model = resolveWideModel(episode),
            contentDescription = episode.title,
            placeholder = previewPainter,
            error = previewPainter,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )
        Box(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(6.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(MidnightBlack.copy(alpha = 0.82f))
                .padding(horizontal = 6.dp, vertical = 2.dp),
        ) {
            Text(
                text = "S${episode.seasonNumber ?: 1} · E${episode.episodeNumber ?: 1}",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = LightBlue,
            )
        }
    }
}

@Composable
internal fun NextEpisodeCountdownOverlay(
    nextEpisode: CatalogItem,
    secondsRemaining: Int,
    totalCountdownSeconds: Int = 5,
    onPlayNow: () -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val progress = ((totalCountdownSeconds - secondsRemaining).toFloat() / totalCountdownSeconds.coerceAtLeast(1))
        .coerceIn(0f, 1f)

    Surface(
        modifier = modifier
            .widthIn(max = 380.dp)
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .testTag("next_episode_countdown"),
        shape = RoundedCornerShape(16.dp),
        color = CardNavy.copy(alpha = 0.96f),
        border = BorderStroke(1.dp, LightBlue.copy(alpha = 0.65f)),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Up Next in ${secondsRemaining}s",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = LightBlue,
                )
                IconButton(onClick = onCancel) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.action_cancel),
                        tint = SoftBlueGray,
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                EpisodePreviewThumbnail(
                    episode = nextEpisode,
                    modifier = Modifier.width(120.dp),
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = nextEpisode.title,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = PureWhite,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (nextEpisode.formattedDuration.isNotBlank()) {
                        Text(
                            text = nextEpisode.formattedDuration,
                            style = MaterialTheme.typography.bodySmall,
                            color = SoftBlueGray,
                        )
                    }
                    if (nextEpisode.isLocalPreview) {
                        LocalPreviewMicroBadge(label = "LOCAL PREVIEW")
                    }
                }
            }
            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .clip(RoundedCornerShape(2.dp)),
                color = ElectricBlue,
                trackColor = SlateDivider,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                NavySecondaryButton(
                    label = stringResource(R.string.action_cancel),
                    icon = Icons.Rounded.Close,
                    onClick = onCancel,
                    modifier = Modifier.weight(1f),
                    testTag = "next_ep_cancel_button",
                )
                ElectricPrimaryButton(
                    label = stringResource(R.string.action_play_now),
                    icon = Icons.Rounded.PlayArrow,
                    onClick = onPlayNow,
                    enableGlow = true,
                    modifier = Modifier.weight(1f),
                    testTag = "next_ep_play_button",
                )
            }
        }
    }
}

@Composable
internal fun PlaybackCompletedOverlay(
    nextEpisode: CatalogItem?,
    previousEpisode: CatalogItem? = null,
    onReplay: () -> Unit,
    onPlayNext: ((CatalogItem) -> Unit)?,
    onPlayPrevious: ((CatalogItem) -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier
            .widthIn(max = 350.dp)
            .fillMaxWidth()
            .padding(horizontal = 24.dp),
        shape = RoundedCornerShape(16.dp),
        color = CardNavy.copy(alpha = 0.95f),
        border = BorderStroke(1.dp, SlateDivider),
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = if (nextEpisode != null || previousEpisode != null) "Episode Finished" else "Playback Complete",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = PureWhite,
            )
            if (nextEpisode != null && onPlayNext != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    EpisodePreviewThumbnail(
                        episode = nextEpisode,
                        modifier = Modifier.width(96.dp),
                    )
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "NEXT EPISODE",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = LightBlue,
                        )
                        Text(
                            text = nextEpisode.title,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = PureWhite,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                ElectricPrimaryButton(
                    label = stringResource(R.string.action_next_episode),
                    icon = Icons.Rounded.SkipNext,
                    onClick = { onPlayNext(nextEpisode) },
                    enableGlow = true,
                    modifier = Modifier.fillMaxWidth(),
                    testTag = "completed_next_ep_button",
                )
            }
            if (previousEpisode != null && onPlayPrevious != null) {
                NavySecondaryButton(
                    label = stringResource(R.string.action_previous_episode),
                    icon = Icons.Rounded.SkipPrevious,
                    onClick = { onPlayPrevious(previousEpisode) },
                    modifier = Modifier.fillMaxWidth(),
                    testTag = "completed_prev_ep_button",
                )
            }
            NavySecondaryButton(
                label = stringResource(R.string.action_replay),
                icon = Icons.Rounded.Replay,
                onClick = onReplay,
                modifier = Modifier.fillMaxWidth(),
                testTag = "completed_replay_button",
            )
        }
    }
}

@Composable
internal fun OfflinePreviewPlayerCard(
    item: CatalogItem,
    isPlaying: Boolean,
    isCompleted: Boolean,
    playbackSpeed: Float,
    positionMs: Long,
    durationMs: Long,
    previousEpisode: CatalogItem?,
    nextEpisode: CatalogItem?,
    onTogglePlay: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onStartOver: () -> Unit,
    onPlayPrevious: (CatalogItem) -> Unit,
    onPlayNext: (CatalogItem) -> Unit,
    modifier: Modifier = Modifier,
) {
    val fallbackRes = resolveCatalogBackdrop(item)
    val previewPainter = if (LocalInspectionMode.current) painterResource(fallbackRes) else null

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MidnightBlack)
            .testTag("offline_preview_player"),
    ) {
        AsyncImage(
            model = resolveWideModel(item),
            contentDescription = item.title,
            placeholder = previewPainter,
            error = previewPainter,
            contentScale = ContentScale.Crop,
            alpha = 0.45f,
            modifier = Modifier.fillMaxSize(),
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0f to MidnightBlack.copy(alpha = 0.72f),
                        0.45f to MidnightBlack.copy(alpha = 0.35f),
                        1f to MidnightBlack.copy(alpha = 0.96f),
                    ),
                ),
        )

        if (!isCompleted) {
            Column(
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(horizontal = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                LocalPreviewMicroBadge(
                    label = if (playbackSpeed != 1f) {
                        "LOCAL PREVIEW · ${playbackSpeed}x".replace(".0x", "x")
                    } else {
                        "LOCAL PREVIEW · NO LIVE STREAM URL"
                    },
                )
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = DeepNavy.copy(alpha = 0.85f),
                    border = BorderStroke(0.75.dp, LightBlue.copy(alpha = 0.45f)),
                ) {
                    Text(
                        text = "This entry is stored locally in Room so you can test playback controls, speed, resume progress, and Continue Watching. Connect an authorized HTTPS/HLS/DASH URL via Firebase to play real video.",
                        style = MaterialTheme.typography.bodySmall,
                        color = SoftBlueGray,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                    )
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = { onSeekTo((positionMs - 10_000L).coerceAtLeast(0L)) }) {
                        Icon(
                            imageVector = Icons.Rounded.Replay10,
                            contentDescription = stringResource(R.string.cd_rewind_10),
                            tint = PureWhite,
                            modifier = Modifier.size(32.dp),
                        )
                    }
                    IconButton(
                        onClick = onTogglePlay,
                        modifier = Modifier.size(64.dp).testTag("preview_play_pause_button"),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(58.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                contentDescription = if (isPlaying) stringResource(R.string.cd_pause) else stringResource(R.string.cd_play),
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(34.dp),
                            )
                        }
                    }
                    IconButton(onClick = { onSeekTo((positionMs + 10_000L).coerceAtMost(durationMs.coerceAtLeast(1L))) }) {
                        Icon(
                            imageVector = Icons.Rounded.Forward10,
                            contentDescription = stringResource(R.string.cd_forward_10),
                            tint = PureWhite,
                            modifier = Modifier.size(32.dp),
                        )
                    }
                }
            }
        }

        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .background(Brush.verticalGradient(listOf(Color.Transparent, MidnightBlack.copy(alpha = 0.94f))))
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            val safeDur = durationMs.coerceAtLeast(1_000L)
            Slider(
                value = positionMs.coerceIn(0L, safeDur).toFloat(),
                onValueChange = { onSeekTo(it.toLong()) },
                valueRange = 0f..safeDur.toFloat(),
                colors = SliderDefaults.colors(
                    thumbColor = ElectricBlue,
                    activeTrackColor = ElectricBlue,
                    inactiveTrackColor = SlateDivider,
                ),
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(formatMs(positionMs), style = MaterialTheme.typography.labelSmall, color = PureWhite.copy(alpha = 0.9f))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (previousEpisode != null) {
                        TextButton(
                            onClick = { onPlayPrevious(previousEpisode) },
                            modifier = Modifier.height(48.dp).testTag("preview_prev_ep_button"),
                        ) {
                            Icon(Icons.Rounded.SkipPrevious, contentDescription = stringResource(R.string.cd_previous_episode), tint = LightBlue)
                            Spacer(Modifier.width(2.dp))
                            Text(
                                text = "S${previousEpisode.seasonNumber ?: 1}·E${previousEpisode.episodeNumber ?: 1}",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = LightBlue,
                            )
                        }
                    }
                    if (positionMs > 1_000L) {
                        IconButton(
                            onClick = onStartOver,
                            modifier = Modifier.testTag("preview_start_over_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Replay,
                                contentDescription = stringResource(R.string.cd_start_over),
                                tint = PureWhite,
                            )
                        }
                    }
                    if (nextEpisode != null) {
                        TextButton(
                            onClick = { onPlayNext(nextEpisode) },
                            modifier = Modifier.height(48.dp).testTag("preview_next_ep_button"),
                        ) {
                            Text(
                                text = "S${nextEpisode.seasonNumber ?: 1}·E${nextEpisode.episodeNumber ?: 1}",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = LightBlue,
                            )
                            Spacer(Modifier.width(2.dp))
                            Icon(Icons.Rounded.SkipNext, contentDescription = stringResource(R.string.cd_next_episode), tint = LightBlue)
                        }
                    }
                }
                Text(formatMs(safeDur), style = MaterialTheme.typography.labelSmall, color = SoftBlueGray)
            }
        }
    }
}

internal fun classifyPlaybackError(error: PlaybackException): Pair<String, String> = when (error.errorCode) {
    PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED,
    PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT,
    -> "Network Interrupted" to "Check your internet connection and tap Retry to resume playback."

    PlaybackException.ERROR_CODE_IO_FILE_NOT_FOUND,
    PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS,
    -> "Stream Unavailable" to "This media source could not be reached or returned an invalid status."

    PlaybackException.ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED,
    PlaybackException.ERROR_CODE_PARSING_MANIFEST_UNSUPPORTED,
    -> "Unsupported Format" to "This stream format is not supported on this device."

    PlaybackException.ERROR_CODE_DECODER_INIT_FAILED,
    PlaybackException.ERROR_CODE_DECODING_FAILED,
    -> "Playback Decoder Error" to "Your device could not decode this video track. Try another quality if available."

    else -> "Playback Error" to (error.localizedMessage ?: "An unexpected error occurred while playing this title.")
}

internal fun extractTrackOptions(tracks: Tracks, trackType: Int, includeOff: Boolean): List<TrackOption> {
    val result = mutableListOf<TrackOption>()
    if (includeOff) {
        result += TrackOption(
            label = "Off",
            group = null,
            selected = tracks.groups.none { it.type == trackType && it.isSelected },
        )
    }
    tracks.groups.filter { it.type == trackType }.forEach { group ->
        for (i in 0 until group.length) {
            val format = group.getTrackFormat(i)
            val label = format.label ?: format.language?.uppercase() ?: "Track ${result.size + 1}"
            result += TrackOption(
                label = label,
                group = group.mediaTrackGroup,
                trackIndex = i,
                selected = group.isTrackSelected(i),
            )
        }
    }
    return result
}

internal fun extractVideoQualityOptions(
    tracks: Tracks,
    hasExplicitOverride: Boolean = false,
    activeHeightPx: Int? = null,
    isOfflineDownload: Boolean = false,
): List<TrackOption> {
    val autoSelected = !isOfflineDownload &&
        com.example.domain.model.TvMultiDevicePolicy.isAutoVideoQualitySelected(hasExplicitOverride)

    val byHeight = linkedMapOf<Int, TrackOption>()
    tracks.groups.filter { it.type == C.TRACK_TYPE_VIDEO }.forEach { group ->
        for (i in 0 until group.length) {
            val format = group.getTrackFormat(i)
            if (format.height > 0 && group.isTrackSupported(i)) {
                val height = format.height
                val existing = byHeight[height]
                if (existing == null || format.bitrate > existing.bitrateBps) {
                    val label = AdaptiveStreamingPolicy.formatResolutionLabel(height)
                    val bitrateLabel = if (format.bitrate > 0) {
                        val mbps = format.bitrate / 1_000_000.0
                        if (mbps >= 1.0) String.format(java.util.Locale.US, "%.1f Mbps", mbps)
                        else "${format.bitrate / 1_000} kbps"
                    } else {
                        null
                    }
                    byHeight[height] = TrackOption(
                        label = label,
                        group = group.mediaTrackGroup,
                        trackIndex = i,
                        selected = isOfflineDownload || (hasExplicitOverride && group.isTrackSelected(i)),
                        heightPx = height,
                        bitrateBps = format.bitrate.coerceAtLeast(0),
                        isAdaptiveAuto = false,
                        subtitle = bitrateLabel,
                        prefId = "${height}p",
                    )
                }
            }
        }
    }

    val sortedRenditions = byHeight.values.sortedBy { it.heightPx }
    if (isOfflineDownload) {
        return sortedRenditions
    }

    val activeLabel = activeHeightPx?.takeIf { it > 0 }?.let {
        AdaptiveStreamingPolicy.formatResolutionLabel(it)
    }
    val autoSubtitle = when {
        autoSelected && activeLabel != null -> "Currently $activeLabel · Adapts to network"
        else -> "Adjusts automatically to available bandwidth"
    }
    return buildList {
        add(
            TrackOption(
                label = "Auto (Adaptive)",
                group = null,
                selected = autoSelected,
                isAdaptiveAuto = true,
                subtitle = autoSubtitle,
                prefId = "auto",
            ),
        )
        addAll(sortedRenditions)
    }
}

internal fun formatMs(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val hrs = totalSec / 3600
    val mins = (totalSec % 3600) / 60
    val secs = totalSec % 60
    return if (hrs > 0) "%d:%02d:%02d".format(hrs, mins, secs) else "%d:%02d".format(mins, secs)
}
