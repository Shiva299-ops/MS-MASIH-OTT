package com.example.ui.screens

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
import android.net.Uri
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Audiotrack
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.Cast
import androidx.compose.material.icons.rounded.CastConnected
import androidx.compose.material.icons.rounded.ClosedCaption
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.DownloadForOffline
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Forward10
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material.icons.rounded.HighQuality
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsNone
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PauseCircleOutline
import androidx.compose.material.icons.rounded.PictureInPictureAlt
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.VideocamOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.common.VideoSize
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.upstream.BandwidthMeter
import androidx.media3.ui.PlayerView
import coil.compose.AsyncImage
import com.example.R
import com.example.data.downloads.Media3DownloadEngine
import com.example.domain.model.AbrRuntimeSnapshot
import com.example.domain.model.AdaptiveStreamingPolicy
import com.example.domain.model.CastAvailabilityState
import com.example.domain.model.CastController
import com.example.domain.model.CastEligibilityPolicy
import com.example.domain.model.CastEligibilityResult
import com.example.domain.model.CastHandbackReason
import com.example.domain.model.CastPlaybackState
import com.example.domain.model.CastSessionHandoffPolicy
import com.example.domain.model.CatalogItem
import com.example.domain.model.ContentCategory
import com.example.domain.model.ContentType
import com.example.domain.model.ContinueWatchingEntry
import com.example.domain.model.DownloadItem
import com.example.domain.model.DownloadStatus
import com.example.domain.model.PlaybackDiagnosticsSnapshot
import com.example.domain.model.PlaybackErrorReportPolicy
import com.example.domain.model.PlaybackIssueCategory
import com.example.domain.model.PlaybackReport
import com.example.domain.model.PreferredStreamingQuality
import com.example.domain.model.StreamingQualityMode
import com.example.domain.model.UrlValidator
import com.example.ui.player.Media3AbrEngine
import com.example.ui.components.CastDevicePickerSheet
import com.example.ui.components.CastRemoteControlPanel
import com.example.ui.components.EmptyCatalogPanel
import com.example.ui.components.ElectricPrimaryButton
import com.example.ui.components.LocalPreviewMicroBadge
import com.example.ui.components.MediaPosterCard
import com.example.ui.components.NavySecondaryButton
import com.example.ui.components.ReportPlaybackProblemSheet
import com.example.ui.components.SectionHeader
import com.example.ui.components.resolveCatalogBackdrop
import com.example.ui.components.resolveWideModel
import com.example.ui.player.ActiveSkipSegment
import com.example.ui.player.EndPlaybackUiState
import com.example.ui.player.LocalPipController
import com.example.ui.player.PlayerPlaybackLogic
import com.example.ui.player.SkipSegmentType
import com.example.ui.theme.DeepNavy
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.LightBlue
import com.example.ui.theme.MidnightBlack
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SlateDivider
import com.example.ui.theme.SoftBlueGray
import com.example.ui.theme.WarningAmber
import com.example.ui.tv.LocalTvEnvironment
import com.example.ui.tv.PlayerRemoteAction
import com.example.ui.tv.PlayerRemoteKeyPolicy
import com.example.ui.tv.tvFocusHighlight
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

@kotlin.OptIn(ExperimentalLayoutApi::class)
@Composable
fun ContentDetailScreen(
    item: CatalogItem?,
    episodes: List<CatalogItem>,
    similarItems: List<CatalogItem>,
    isSaved: Boolean,
    myListIds: Set<String>,
    onBack: () -> Unit,
    onWatch: (CatalogItem, Boolean) -> Unit,
    onToggleSave: (CatalogItem) -> Unit,
    onDownload: (CatalogItem) -> Unit,
    onOpenItem: (String) -> Unit,
    modifier: Modifier = Modifier,
    watchHistoryMap: Map<String, ContinueWatchingEntry> = emptyMap(),
    downloadsMap: Map<String, DownloadItem> = emptyMap(),
    onWatchFromBeginning: ((CatalogItem) -> Unit)? = null,
    isReminded: Boolean = false,
    onToggleReminder: ((CatalogItem) -> Unit)? = null,
) {
    if (item == null) {
        Column(
            modifier = modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(top = 24.dp),
        ) {
            EmptyCatalogPanel(
                title = "Title Details Unavailable",
                message = "Connect your existing Firebase catalog to load synopsis, trailers, episodes, downloads, and streaming URLs.",
                icon = Icons.Rounded.Movie,
            )
            Spacer(Modifier.height(12.dp))
            Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                TextButton(onClick = onBack, modifier = Modifier.height(48.dp)) {
                    Text("Go Back", color = MaterialTheme.colorScheme.primary)
                }
            }
        }
        return
    }

    val seasons = remember(episodes) {
        episodes.map { it.seasonNumber ?: 1 }.distinct().sorted()
    }
    var selectedSeason by remember(seasons) { mutableIntStateOf(seasons.firstOrNull() ?: 1) }
    val visibleEpisodes = remember(episodes, selectedSeason) {
        if (seasons.size <= 1) episodes else episodes.filter { (it.seasonNumber ?: 1) == selectedSeason }
    }
    val primaryPlayableTarget = remember(episodes, item) {
        PlayerPlaybackLogic.resolveInitialEpisode(episodes, item)
    }
    val resumeEntry = remember(watchHistoryMap, item, primaryPlayableTarget) {
        val direct = watchHistoryMap[item.contentId]?.takeIf { PlayerPlaybackLogic.shouldOfferResume(it) }
        val ep = watchHistoryMap[primaryPlayableTarget.contentId]?.takeIf { PlayerPlaybackLogic.shouldOfferResume(it) }
        listOfNotNull(direct, ep).maxByOrNull { it.lastWatchedAt }
    }
    val resumeTarget = remember(resumeEntry, episodes, primaryPlayableTarget) {
        if (resumeEntry == null) primaryPlayableTarget
        else episodes.firstOrNull { it.contentId == resumeEntry.contentId } ?: primaryPlayableTarget
    }
    val primaryCompletedEntry = remember(watchHistoryMap, item, primaryPlayableTarget, resumeEntry) {
        if (resumeEntry != null) null
        else watchHistoryMap[primaryPlayableTarget.contentId]?.takeIf { it.completed }
            ?: watchHistoryMap[item.contentId]?.takeIf { it.completed }
    }

    val backdropRes = resolveCatalogBackdrop(item)
    val previewPainter = if (LocalInspectionMode.current) painterResource(backdropRes) else null

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .testTag("detail_screen"),
        contentPadding = PaddingValues(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 10.5f)
                    .background(MaterialTheme.colorScheme.surfaceContainer),
            ) {
                AsyncImage(
                    model = resolveWideModel(item),
                    contentDescription = item.title,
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
                                0f to MidnightBlack.copy(alpha = 0.62f),
                                0.45f to Color.Transparent,
                                1f to MaterialTheme.colorScheme.background,
                            ),
                        ),
                )
                IconButton(
                    onClick = onBack,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(8.dp)
                        .testTag("detail_back_button"),
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.65f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.cd_back), tint = Color.White)
                    }
                }
                if (item.isLocalPreview) {
                    LocalPreviewMicroBadge(
                        label = "LOCAL PREVIEW",
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(14.dp),
                    )
                }
            }
        }

        item {
            Column(modifier = Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(item.category.displayName.uppercase(), style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = MaterialTheme.colorScheme.primary)
                Text(item.title, style = MaterialTheme.typography.displaySmall, color = MaterialTheme.colorScheme.onBackground)

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    item.releaseYear.takeIf { it > 0 }?.let { DetailMetaPill(it.toString()) }
                    item.genre.takeIf { it.isNotBlank() }?.let { DetailMetaPill(it) }
                    if (episodes.isNotEmpty()) {
                        DetailMetaPill("${episodes.size} ${if (episodes.size == 1) "Episode" else "Episodes"}")
                    } else {
                        item.formattedDuration.takeIf { it.isNotBlank() }?.let { DetailMetaPill(it) }
                    }
                    item.language.takeIf { it.isNotBlank() }?.let { DetailMetaPill(it) }
                    item.ageRating.takeIf { it.isNotBlank() }?.let { DetailMetaPill(it, highlight = true) }
                    if (item.hasRealRating && item.ratingScore != null) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = WarningAmber.copy(alpha = 0.16f),
                            border = BorderStroke(0.75.dp, WarningAmber.copy(alpha = 0.65f)),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Icon(Icons.Rounded.Star, contentDescription = null, tint = WarningAmber, modifier = Modifier.size(13.dp))
                                Text(
                                    text = String.format(Locale.US, "%.1f", item.ratingScore),
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = WarningAmber,
                                )
                            }
                        }
                    }
                    if (item.isDownloadable) DetailMetaPill("Offline Ready")
                }

                if (item.isUpcoming && item.hasExpectedReleaseDate && item.expectedReleaseDateMillis != null) {
                    val releaseLabel = remember(item.expectedReleaseDateMillis) {
                        SimpleDateFormat("d MMM yyyy", Locale.getDefault()).format(Date(item.expectedReleaseDateMillis))
                    }
                    Text(
                        text = "Scheduled release: $releaseLabel",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = LightBlue,
                    )
                }

                if (resumeEntry != null) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        LinearProgressIndicator(
                            progress = { resumeEntry.progressFraction },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(4.dp)
                                .clip(RoundedCornerShape(2.dp)),
                            color = ElectricBlue,
                            trackColor = SlateDivider,
                        )
                        Text(
                            text = "Saved at ${formatMs(resumeEntry.positionMs)}" +
                                if (resumeEntry.durationMs > 0L) " of ${formatMs(resumeEntry.durationMs)}" else "",
                            style = MaterialTheme.typography.labelSmall,
                            color = LightBlue,
                        )
                    }
                } else if (primaryCompletedEntry != null) {
                    Text(
                        text = "Watched · Completed",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = SoftBlueGray,
                        modifier = Modifier.testTag("detail_watched_status"),
                    )
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (resumeEntry != null) {
                        ElectricPrimaryButton(
                            label = "${stringResource(R.string.action_resume)} ${formatMs(resumeEntry.positionMs)}",
                            icon = Icons.Rounded.PlayArrow,
                            onClick = { onWatch(resumeTarget, false) },
                            modifier = Modifier.weight(1f),
                            enableGlow = true,
                            testTag = "detail_resume_button",
                        )
                        NavySecondaryButton(
                            label = stringResource(R.string.action_start_from_beginning),
                            icon = Icons.Rounded.Replay,
                            onClick = {
                                if (onWatchFromBeginning != null) {
                                    onWatchFromBeginning(resumeTarget)
                                } else {
                                    onWatch(resumeTarget, false)
                                }
                            },
                            testTag = "detail_restart_button",
                        )
                    } else {
                        ElectricPrimaryButton(
                            label = if (primaryCompletedEntry != null) {
                                stringResource(R.string.action_replay)
                            } else {
                                stringResource(R.string.action_watch_now)
                            },
                            icon = if (primaryCompletedEntry != null) Icons.Rounded.Replay else Icons.Rounded.PlayArrow,
                            onClick = {
                                if (primaryCompletedEntry != null && onWatchFromBeginning != null) {
                                    onWatchFromBeginning(primaryPlayableTarget)
                                } else {
                                    onWatch(primaryPlayableTarget, false)
                                }
                            },
                            modifier = Modifier.weight(1f),
                            enableGlow = true,
                            testTag = "detail_watch_button",
                        )
                        if (item.hasValidTrailer) {
                            NavySecondaryButton(
                                label = stringResource(R.string.action_watch_trailer),
                                icon = Icons.Rounded.Movie,
                                onClick = { onWatch(item, true) },
                                testTag = "detail_trailer_button",
                            )
                        }
                    }
                    IconButton(onClick = { onToggleSave(item) }, modifier = Modifier.testTag("detail_save_button")) {
                        Icon(
                            imageVector = if (isSaved) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                            contentDescription = if (isSaved) stringResource(R.string.cd_remove_list) else stringResource(R.string.cd_add_list),
                            tint = MaterialTheme.colorScheme.primary,
                        )
                    }
                    val detailDownload = downloadsMap[item.contentId]
                    IconButton(onClick = { onDownload(item) }, modifier = Modifier.testTag("detail_download_button")) {
                        DownloadStateIcon(
                            download = detailDownload,
                            isDownloadable = item.isDownloadable,
                        )
                    }
                }
                if (resumeEntry != null && item.hasValidTrailer) {
                    NavySecondaryButton(
                        label = stringResource(R.string.action_watch_trailer),
                        icon = Icons.Rounded.Movie,
                        onClick = { onWatch(item, true) },
                        testTag = "detail_trailer_button",
                    )
                }

                if (item.isUpcoming && onToggleReminder != null) {
                    NavySecondaryButton(
                        label = stringResource(if (isReminded) R.string.action_reminder_set else R.string.action_remind_me),
                        icon = if (isReminded) Icons.Rounded.NotificationsActive else Icons.Rounded.NotificationsNone,
                        onClick = { onToggleReminder(item) },
                        modifier = Modifier.fillMaxWidth(),
                        testTag = "detail_remind_button",
                    )
                }

                if (item.description.isNotBlank()) {
                    Text(item.description, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }

                val directorCredit = item.director.ifBlank { item.artistOrCreator }
                if (directorCredit.isNotBlank() || item.cast.isNotEmpty()) {
                    Surface(
                        modifier = Modifier.fillMaxWidth().testTag("detail_cast_crew_card"),
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outline),
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                text = "Cast & Crew",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            if (directorCredit.isNotBlank()) {
                                Text(
                                    text = "Director / Creator: $directorCredit",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            if (item.cast.isNotEmpty()) {
                                Text(
                                    text = "Cast: ${item.cast.joinToString(", ")}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }

                // Trailer / Preview Card — strictly never substitutes full movie stream
                Surface(
                    modifier = Modifier.fillMaxWidth().testTag("detail_trailer_section_card"),
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outline),
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Icon(
                            imageVector = if (item.hasValidTrailer) Icons.Rounded.Movie else Icons.Rounded.VideocamOff,
                            contentDescription = null,
                            tint = if (item.hasValidTrailer) ElectricBlue else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(26.dp),
                        )
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "Trailer / Preview",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = if (item.hasValidTrailer) {
                                    "Authorized preview available to watch."
                                } else {
                                    "No authorized trailer is attached to this title yet."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        if (item.hasValidTrailer) {
                            TextButton(
                                onClick = { onWatch(item, true) },
                                modifier = Modifier.height(48.dp).testTag("detail_trailer_card_play_button"),
                            ) {
                                Text("Play", color = LightBlue, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }

        if (episodes.isNotEmpty()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SectionHeader(title = "Episodes")
                    if (seasons.size > 1) {
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            items(seasons) { season ->
                                FilterChip(
                                    selected = selectedSeason == season,
                                    onClick = { selectedSeason = season },
                                    label = { Text("Season $season") },
                                    modifier = Modifier.height(48.dp).testTag("season_chip_$season"),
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
                }
            }
            items(visibleEpisodes, key = { it.contentId }) { ep ->
                EpisodeListRow(
                    ep = ep,
                    watchEntry = watchHistoryMap[ep.contentId],
                    downloadItem = downloadsMap[ep.contentId],
                    onDownload = { onDownload(ep) },
                    onClick = { onWatch(ep, false) },
                )
            }
        }

        if (similarItems.isNotEmpty()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    SectionHeader(title = stringResource(R.string.section_more_like_this))
                    LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        items(similarItems, key = { it.contentId }) { sim ->
                            MediaPosterCard(
                                item = sim,
                                isSaved = myListIds.contains(sim.contentId),
                                onClick = { onOpenItem(sim.contentId) },
                                onToggleSave = { onToggleSave(sim) },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DetailMetaPill(text: String, highlight: Boolean = false) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = if (highlight) MaterialTheme.colorScheme.primary.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(
            0.75.dp,
            if (highlight) MaterialTheme.colorScheme.primary.copy(alpha = 0.65f) else MaterialTheme.colorScheme.outline,
        ),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
            color = if (highlight) LightBlue else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
        )
    }
}

@Composable
private fun DownloadStateIcon(
    download: DownloadItem?,
    isDownloadable: Boolean,
) {
    when (download?.status) {
        DownloadStatus.COMPLETED -> Icon(
            imageVector = Icons.Rounded.DownloadDone,
            contentDescription = "Downloaded",
            tint = LightBlue,
        )
        DownloadStatus.DOWNLOADING -> {
            Box(contentAlignment = Alignment.Center, modifier = Modifier.size(24.dp)) {
                val pct = download.progressFraction
                if (download.hasDeterminateProgress) {
                    CircularProgressIndicator(
                        progress = { pct },
                        color = ElectricBlue,
                        trackColor = SlateDivider,
                        strokeWidth = 2.5.dp,
                        modifier = Modifier.size(22.dp),
                    )
                } else {
                    CircularProgressIndicator(
                        color = ElectricBlue,
                        strokeWidth = 2.5.dp,
                        modifier = Modifier.size(22.dp),
                    )
                }
            }
        }
        DownloadStatus.QUEUED -> Icon(
            imageVector = Icons.Rounded.Schedule,
            contentDescription = if (download.isWaitingForWifi) "Waiting for Wi-Fi" else "Queued for download",
            tint = WarningAmber,
        )
        DownloadStatus.PAUSED -> Icon(
            imageVector = Icons.Rounded.PauseCircleOutline,
            contentDescription = "Download paused",
            tint = LightBlue,
        )
        DownloadStatus.FAILED -> Icon(
            imageVector = Icons.Rounded.ErrorOutline,
            contentDescription = "Download failed — tap to retry",
            tint = WarningAmber,
        )
        null -> Icon(
            imageVector = Icons.Rounded.DownloadForOffline,
            contentDescription = stringResource(R.string.cd_download),
            tint = if (isDownloadable) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun EpisodeListRow(
    ep: CatalogItem,
    watchEntry: ContinueWatchingEntry? = null,
    downloadItem: DownloadItem? = null,
    onDownload: () -> Unit = {},
    onClick: () -> Unit,
) {
    val epFallback = resolveCatalogBackdrop(ep)
    val epPainter = if (LocalInspectionMode.current) painterResource(epFallback) else null
    val hasResume = PlayerPlaybackLogic.shouldOfferResume(watchEntry)

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .testTag("detail_ep_${ep.contentId}"),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outline),
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .width(110.dp)
                    .aspectRatio(16f / 9f)
                    .clip(RoundedCornerShape(8.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                contentAlignment = Alignment.Center,
            ) {
                AsyncImage(
                    model = resolveWideModel(ep),
                    contentDescription = ep.title,
                    placeholder = epPainter,
                    error = epPainter,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.68f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                }
                if (hasResume && watchEntry != null) {
                    LinearProgressIndicator(
                        progress = { watchEntry.progressFraction },
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .height(3.dp),
                        color = ElectricBlue,
                        trackColor = MidnightBlack.copy(alpha = 0.7f),
                    )
                }
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = "S${ep.seasonNumber ?: 1} · E${ep.episodeNumber ?: 1}  ${ep.title}",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (ep.description.isNotBlank()) {
                    Text(
                        text = ep.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (ep.formattedDuration.isNotBlank()) {
                        Text(ep.formattedDuration, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                    }
                    when {
                        watchEntry?.completed == true -> {
                            Text("Watched", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold), color = SoftBlueGray)
                        }
                        hasResume && watchEntry != null -> {
                            Text(
                                text = "Resume ${formatMs(watchEntry.positionMs)}",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = LightBlue,
                            )
                        }
                    }
                }
            }
            IconButton(
                onClick = onDownload,
                modifier = Modifier.testTag("detail_ep_download_${ep.contentId}"),
            ) {
                DownloadStateIcon(
                    download = downloadItem,
                    isDownloadable = ep.isDownloadable,
                )
            }
        }
    }
}

@OptIn(UnstableApi::class)
@Composable
fun VideoPlayerScreen(
    item: CatalogItem?,
    isTrailer: Boolean,
    initialPositionMs: Long,
    nextEpisode: CatalogItem?,
    onSaveProgress: (Long, Long) -> Unit,
    onPlayNext: (CatalogItem) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    resumeLoaded: Boolean = true,
    startFromBeginning: Boolean = false,
    previousEpisode: CatalogItem? = null,
    onPlayPrevious: (CatalogItem) -> Unit = {},
    autoplayNextEpisode: Boolean = true,
    onToggleAutoplayNext: (Boolean) -> Unit = {},
    offlineDownload: DownloadItem? = null,
    offlineMode: Boolean = false,
    castState: CastAvailabilityState = CastAvailabilityState.Unavailable,
    onCastClick: () -> Unit = {},
    castController: CastController? = null,
    onSubmitPlaybackReport: ((PlaybackDiagnosticsSnapshot, PlaybackIssueCategory, String, (Result<PlaybackReport>) -> Unit) -> Unit)? = null,
    onAutoReportPlaybackError: ((PlaybackDiagnosticsSnapshot, Int, String, String?) -> Unit)? = null,
    preferredStreamingQuality: String = PreferredStreamingQuality.AUTO.id,
    onSelectPreferredStreamingQuality: (String) -> Unit = {},
    highQualityPlayback: Boolean = true,
    defaultPlaybackSpeed: Float = 1.0f,
    preferSubtitles: Boolean = true,
    preferredAudioLanguage: String = "",
    preferredSubtitleLanguage: String = "",
) {
    val context = LocalContext.current
    val view = LocalView.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val pipController = LocalPipController.current
    val isInPipMode by pipController.isInPipMode.collectAsStateWithLifecycle()
    val isTelevision = LocalTvEnvironment.current.isTelevision

    val isUsingVerifiedOffline = remember(offlineDownload, isTrailer) {
        !isTrailer && offlineDownload != null && offlineDownload.isPlayableOffline()
    }
    val isOfflineBlocked = remember(offlineMode, isUsingVerifiedOffline, isTrailer, item) {
        offlineMode && !isUsingVerifiedOffline && !isTrailer && item?.isLocalPreview != true
    }
    val mediaUrl = remember(item, isTrailer, offlineDownload, isUsingVerifiedOffline) {
        when {
            isUsingVerifiedOffline && offlineDownload != null -> offlineDownload.streamUrl
            isTrailer -> item?.trailerUrl.orEmpty()
            else -> item?.playableUrl.orEmpty()
        }
    }
    val isValidUrl = UrlValidator.isSafeMediaUrl(mediaUrl) && !isOfflineBlocked
    val isPreviewMode = !isValidUrl && !isOfflineBlocked && item?.isLocalPreview == true

    val isSeriesContent = remember(item) { PlayerPlaybackLogic.isSeriesContent(item) }
    val validPreviousEpisode = remember(isSeriesContent, isTrailer, previousEpisode, item) {
        if (isSeriesContent && !isTrailer && previousEpisode != null && previousEpisode.seriesId == item?.seriesId && previousEpisode.contentId != item?.contentId) {
            previousEpisode
        } else {
            null
        }
    }
    val validNextEpisode = remember(isSeriesContent, isTrailer, nextEpisode, item) {
        if (isSeriesContent && !isTrailer && nextEpisode != null && nextEpisode.seriesId == item?.seriesId && nextEpisode.contentId != item?.contentId) {
            nextEpisode
        } else {
            null
        }
    }

    var isFullscreen by remember { mutableStateOf(false) }
    var isPlaying by remember { mutableStateOf(true) }
    var isBuffering by remember { mutableStateOf(isValidUrl) }
    var isCompleted by remember { mutableStateOf(false) }
    val isDrmBlocked = remember(offlineDownload, isUsingVerifiedOffline, offlineMode) {
        isUsingVerifiedOffline && offlineDownload != null && offlineDownload.isDrmProtected && (
            offlineDownload.isExpired() || (offlineMode && offlineDownload.drmKeySetId.isBlank())
            )
    }
    var errorTitle by remember(isOfflineBlocked, isDrmBlocked) {
        mutableStateOf(
            when {
                isDrmBlocked && offlineDownload?.isExpired() == true -> "DRM Licence Expired"
                isDrmBlocked -> "DRM Licence Unavailable"
                isOfflineBlocked -> "Offline Playback Unavailable"
                else -> null
            },
        )
    }
    var errorDetail by remember(isOfflineBlocked, isDrmBlocked) {
        mutableStateOf(
            when {
                isDrmBlocked && offlineDownload?.isExpired() == true ->
                    "This protected download's offline licence has expired. Reconnect to the internet to renew it."
                isDrmBlocked ->
                    "No valid offline DRM licence is stored for this protected title. Reconnect to verify playback rights."
                isOfflineBlocked ->
                    "You are in Offline Mode. Download this title while connected to Wi-Fi or mobile data to watch without internet."
                else -> null
            },
        )
    }
    var positionMs by remember { mutableLongStateOf(0L) }
    var durationMs by remember(item) { mutableLongStateOf(((item?.durationSeconds ?: 0L) * 1000L).coerceAtLeast(180_000L)) }
    var volumeLevel by remember { mutableFloatStateOf(1f) }
    val normalizedDefaultSpeed = remember(defaultPlaybackSpeed) {
        com.example.domain.model.SmartPersonalizationPolicy.normalizePlaybackSpeed(defaultPlaybackSpeed)
    }
    var playbackSpeed by remember(item?.contentId, isTrailer, normalizedDefaultSpeed) { mutableFloatStateOf(normalizedDefaultSpeed) }
    var showVolumeSlider by remember { mutableStateOf(false) }
    var showSettingsSheet by remember { mutableStateOf(false) }
    var controlsVisible by remember { mutableStateOf(true) }
    var appliedResume by remember(item?.contentId, isTrailer) { mutableStateOf(false) }
    val playerContainerFocusRequester = remember { FocusRequester() }
    val playPauseFocusRequester = remember { FocusRequester() }

    var countdownCancelled by remember(item?.contentId) { mutableStateOf(false) }
    var countdownSeconds by remember(item?.contentId) { mutableIntStateOf(5) }

    var subtitleOptions by remember { mutableStateOf<List<TrackOption>>(emptyList()) }
    var audioOptions by remember { mutableStateOf<List<TrackOption>>(emptyList()) }
    var qualityOptions by remember { mutableStateOf<List<TrackOption>>(emptyList()) }
    var subtitlesEnabled by remember(item?.contentId, isTrailer, preferSubtitles) { mutableStateOf(preferSubtitles) }

    // Playback error reporting state (session-scoped ID, zero personal info collected)
    val playbackSessionId = remember(item?.contentId, isTrailer) {
        java.util.UUID.randomUUID().toString().take(8).uppercase()
    }
    var lastErrorCode by remember(item?.contentId, isTrailer) { mutableStateOf<Int?>(null) }
    var lastErrorName by remember(item?.contentId, isTrailer) { mutableStateOf("") }
    var showReportSheet by remember { mutableStateOf(false) }
    var reportInitialCategory by remember { mutableStateOf(PlaybackIssueCategory.VIDEO_NOT_PLAYING) }

    // Official Google Cast integration state
    val fallbackDevicesFlow = remember { kotlinx.coroutines.flow.MutableStateFlow(emptyList<com.example.domain.model.CastDeviceInfo>()) }
    val fallbackPlaybackFlow = remember { kotlinx.coroutines.flow.MutableStateFlow(CastPlaybackState()) }
    val fallbackHandbackFlow = remember { kotlinx.coroutines.flow.MutableStateFlow<com.example.domain.model.CastHandbackEvent?>(null) }
    val castDevices by (castController?.devices ?: fallbackDevicesFlow).collectAsStateWithLifecycle()
    val castPlayback by (castController?.playbackState ?: fallbackPlaybackFlow).collectAsStateWithLifecycle()
    val castHandback by (castController?.handbackEvent ?: fallbackHandbackFlow).collectAsStateWithLifecycle()
    val liveCastState by (castController?.state ?: remember(castState) { kotlinx.coroutines.flow.MutableStateFlow(castState) }).collectAsStateWithLifecycle()
    val activeCastState = if (castController != null) liveCastState else castState
    val isCastActive = castPlayback.isConnected
    var showCastPicker by remember { mutableStateOf(false) }
    var castNoticeMessage by remember { mutableStateOf<String?>(null) }
    var lastAutoCastContentId by remember { mutableStateOf<String?>(null) }

    val castEligibility = remember(
        item,
        mediaUrl,
        isTrailer,
        isPreviewMode,
        offlineMode,
        isUsingVerifiedOffline,
        offlineDownload?.isDrmProtected,
        isDrmBlocked,
    ) {
        CastEligibilityPolicy.evaluate(
            item = item,
            activeMediaUrl = mediaUrl,
            isTrailer = isTrailer,
            isPreviewMode = isPreviewMode,
            offlineMode = offlineMode,
            isUsingVerifiedOffline = isUsingVerifiedOffline,
            isDrmProtected = offlineDownload?.isDrmProtected == true,
            isDrmBlocked = isDrmBlocked,
        )
    }
    val shouldShowCastButton = remember(castController, activeCastState, castEligibility, errorDetail, isTelevision) {
        errorDetail == null && CastSessionHandoffPolicy.shouldShowPlayerCastButton(
            castSdkIntegrated = castController?.isCastSdkIntegrated == true,
            castState = activeCastState,
            eligibility = castEligibility,
            isTelevision = isTelevision,
        )
    }

    DisposableEffect(castController, isTelevision) {
        if (!isTelevision) {
            castController?.startDiscovery()
        }
        onDispose {
            if (!isTelevision) {
                castController?.stopDiscovery()
            }
        }
    }

    var lastCheckpointPosMs by remember(item?.contentId) { mutableLongStateOf(-1L) }
    var lastCheckpointAtMs by remember(item?.contentId) { mutableLongStateOf(0L) }

    fun saveProgressIfValid(pos: Long, dur: Long, force: Boolean = false) {
        if (isTrailer || errorDetail != null) return
        if (!isValidUrl && !isPreviewMode) return
        val now = System.currentTimeMillis()
        if (!com.example.domain.model.PlaybackSyncPolicy.shouldSaveCheckpoint(
                lastSavedPosMs = lastCheckpointPosMs,
                lastSavedAtMs = lastCheckpointAtMs,
                currentPosMs = pos,
                currentDurMs = dur,
                nowMs = now,
                force = force,
            )
        ) {
            return
        }
        val clamped = pos.coerceIn(0L, dur)
        lastCheckpointPosMs = clamped
        lastCheckpointAtMs = now
        onSaveProgress(clamped, dur)
    }

    val playerOfflineKey = if (isUsingVerifiedOffline) true else offlineMode
    val streamFormat = remember(mediaUrl, offlineDownload?.mimeType, isUsingVerifiedOffline) {
        AdaptiveStreamingPolicy.detectStreamFormat(
            url = mediaUrl,
            mimeType = offlineDownload?.mimeType.orEmpty(),
            isOfflineDownload = isUsingVerifiedOffline,
        )
    }
    var activeVideoHeightPx by remember(mediaUrl, isUsingVerifiedOffline) { mutableStateOf<Int?>(null) }
    var activeVideoBitrateBps by remember(mediaUrl, isUsingVerifiedOffline) { mutableIntStateOf(0) }
    var estimatedBandwidthBps by remember(mediaUrl, isUsingVerifiedOffline) { mutableLongStateOf(0L) }
    var lastBandwidthDropRatio by remember(mediaUrl, isUsingVerifiedOffline) { mutableStateOf(0.0) }
    var recentRebufferCount by remember(mediaUrl, isUsingVerifiedOffline) { mutableIntStateOf(0) }
    var appliedInitialQualityPref by remember(mediaUrl, isUsingVerifiedOffline) { mutableStateOf(false) }
    var selectedQualityMode by remember(mediaUrl, isUsingVerifiedOffline, preferredStreamingQuality) {
        mutableStateOf(
            if (isUsingVerifiedOffline || PreferredStreamingQuality.fromId(preferredStreamingQuality) == PreferredStreamingQuality.AUTO) {
                StreamingQualityMode.AUTO
            } else {
                StreamingQualityMode.MANUAL
            },
        )
    }
    var autoRecoveryAttempts by remember(mediaUrl, isUsingVerifiedOffline) { mutableIntStateOf(0) }
    var pendingRecovery by remember(mediaUrl, isUsingVerifiedOffline) { mutableStateOf(false) }

    val abrBandwidthMeter = remember(context) {
        Media3AbrEngine.createBandwidthMeter(context)
    }
    val abrTrackSelector = remember(mediaUrl, isValidUrl, isUsingVerifiedOffline, isDrmBlocked) {
        if (!isValidUrl || isDrmBlocked) {
            null
        } else {
            Media3AbrEngine.createTrackSelector(
                context = context,
                isOfflineDownload = isUsingVerifiedOffline,
                highQualityPlayback = highQualityPlayback,
            )
        }
    }
    val abrLoadControl = remember { Media3AbrEngine.createLoadControl() }

    val exoPlayer = remember(mediaUrl, isValidUrl, isUsingVerifiedOffline, isDrmBlocked, playerOfflineKey, abrTrackSelector) {
        if (!isValidUrl || isDrmBlocked || abrTrackSelector == null) {
            null
        } else {
            val dataSourceFactory = Media3DownloadEngine.buildPlaybackDataSourceFactory(
                context = context,
                offlineOnly = playerOfflineKey,
            )
            val mediaSourceFactory = DefaultMediaSourceFactory(dataSourceFactory)
            ExoPlayer.Builder(context)
                .setMediaSourceFactory(mediaSourceFactory)
                .setTrackSelector(abrTrackSelector)
                .setLoadControl(abrLoadControl)
                .setBandwidthMeter(abrBandwidthMeter)
                .build().apply {
                    val savedRequest = if (isUsingVerifiedOffline && offlineDownload != null) {
                        Media3DownloadEngine.getMedia3Download(context, offlineDownload.contentId)?.request
                    } else {
                        null
                    }
                    val builder = MediaItem.Builder().setUri(Uri.parse(mediaUrl))
                    val knownMime = savedRequest?.mimeType ?: offlineDownload?.mimeType.orEmpty()
                    if (isUsingVerifiedOffline && knownMime.isNotBlank()) {
                        builder.setMimeType(knownMime)
                    }
                    if (savedRequest != null && savedRequest.streamKeys.isNotEmpty()) {
                        builder.setStreamKeys(savedRequest.streamKeys)
                    }
                    if (offlineDownload != null && offlineDownload.isDrmProtected && UrlValidator.isSafeMediaUrl(offlineDownload.drmLicenseUrl)) {
                        builder.setDrmConfiguration(
                            MediaItem.DrmConfiguration.Builder(C.WIDEVINE_UUID)
                                .setLicenseUri(offlineDownload.drmLicenseUrl)
                                .build(),
                        )
                    }
                    val localSubUri = offlineDownload?.subtitleLocalUri.orEmpty()
                    val onlineSubUrl = item?.subtitleUrl.orEmpty()
                    val chosenSubtitle = when {
                        isTrailer -> ""
                        isUsingVerifiedOffline && localSubUri.startsWith("file://") -> localSubUri
                        !offlineMode && UrlValidator.isSafeMediaUrl(onlineSubUrl) -> onlineSubUrl
                        else -> ""
                    }
                    if (chosenSubtitle.isNotBlank()) {
                        val mime = if (chosenSubtitle.lowercase().endsWith(".vtt")) "text/vtt" else "application/x-subrip"
                        val subConfig = MediaItem.SubtitleConfiguration.Builder(Uri.parse(chosenSubtitle))
                            .setMimeType(mime)
                            .setLanguage(item?.language?.take(2)?.lowercase() ?: "en")
                            .build()
                        builder.setSubtitleConfigurations(listOf(subConfig))
                    }
                    setMediaItem(builder.build())
                    val trackBuilder = trackSelectionParameters.buildUpon()
                        .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, !preferSubtitles)
                    if (preferredAudioLanguage.isNotBlank()) {
                        trackBuilder.setPreferredAudioLanguage(preferredAudioLanguage.trim())
                    }
                    if (preferredSubtitleLanguage.isNotBlank()) {
                        trackBuilder.setPreferredTextLanguage(preferredSubtitleLanguage.trim())
                    }
                    trackSelectionParameters = trackBuilder.build()
                    volume = 1f
                    setPlaybackSpeed(normalizedDefaultSpeed)
                    playWhenReady = castController?.playbackState?.value?.isConnected != true
                    prepare()
                }
        }
    }

    fun buildDiagnosticsSnapshot(
        overrideErrorCode: Int? = lastErrorCode,
        overrideErrorName: String = lastErrorName,
    ): PlaybackDiagnosticsSnapshot {
        val selectedQuality = activeVideoHeightPx?.takeIf { it > 0 }?.let { height ->
            val modePrefix = if (selectedQualityMode == StreamingQualityMode.AUTO && !isUsingVerifiedOffline) "Auto · " else ""
            "$modePrefix${AdaptiveStreamingPolicy.formatResolutionLabel(height)}"
        } ?: qualityOptions.firstOrNull { it.selected }?.label ?: "Auto (Adaptive)"
        val selectedAudio = audioOptions.firstOrNull { it.selected }?.label ?: "Default"
        val selectedSubtitle = if (!subtitlesEnabled) {
            "Off"
        } else {
            subtitleOptions.firstOrNull { it.selected }?.label ?: "Off"
        }
        val stateLabel = PlaybackErrorReportPolicy.formatPlayerState(
            playbackState = exoPlayer?.playbackState ?: Player.STATE_IDLE,
            isPlaying = isPlaying,
            isBuffering = isBuffering,
            hasError = errorDetail != null || overrideErrorCode != null,
        )
        return PlaybackDiagnosticsSnapshot(
            contentId = item?.contentId.orEmpty(),
            contentTitle = item?.title.orEmpty(),
            playbackSessionId = playbackSessionId,
            playerState = stateLabel,
            selectedVideoQuality = selectedQuality,
            selectedAudioLanguage = selectedAudio,
            selectedSubtitleLanguage = selectedSubtitle,
            errorCode = overrideErrorCode,
            errorName = overrideErrorName,
            appVersion = com.example.BuildConfig.VERSION_NAME,
            androidOsVersion = "Android ${android.os.Build.VERSION.RELEASE} (API ${android.os.Build.VERSION.SDK_INT})",
        )
    }

    fun refreshVideoQualityOptions(tracks: Tracks?) {
        val player = exoPlayer ?: return
        val sourceTracks = tracks ?: player.currentTracks
        val hasExplicitVideoOverride = !isUsingVerifiedOffline &&
            player.trackSelectionParameters.overrides.values.any { override ->
                override.type == C.TRACK_TYPE_VIDEO
            }
        selectedQualityMode = if (hasExplicitVideoOverride) StreamingQualityMode.MANUAL else StreamingQualityMode.AUTO
        val fmt = player.videoFormat
        if (fmt != null && fmt.height > 0) {
            activeVideoHeightPx = fmt.height
            activeVideoBitrateBps = fmt.bitrate.coerceAtLeast(0)
        }
        qualityOptions = extractVideoQualityOptions(
            tracks = sourceTracks,
            hasExplicitOverride = hasExplicitVideoOverride,
            activeHeightPx = activeVideoHeightPx,
            isOfflineDownload = isUsingVerifiedOffline,
        )
    }

    // Update Auto quality ceiling when user toggles High Quality Video without touching manual picks or offline files
    LaunchedEffect(abrTrackSelector, highQualityPlayback, isUsingVerifiedOffline, selectedQualityMode) {
        val selector = abrTrackSelector ?: return@LaunchedEffect
        Media3AbrEngine.updateAutoQualityCeiling(
            trackSelector = selector,
            isOfflineDownload = isUsingVerifiedOffline,
            highQualityPlayback = highQualityPlayback,
            hasExplicitManualOverride = selectedQualityMode == StreamingQualityMode.MANUAL,
        )
    }

    // Live bandwidth estimation listener for honest network profile classification
    DisposableEffect(abrBandwidthMeter, isUsingVerifiedOffline) {
        val bwListener = BandwidthMeter.EventListener { _, _, bitrateEstimate ->
            if (!isUsingVerifiedOffline && bitrateEstimate > 0L) {
                val previous = estimatedBandwidthBps
                lastBandwidthDropRatio = AdaptiveStreamingPolicy.computeDropRatio(previous, bitrateEstimate)
                estimatedBandwidthBps = bitrateEstimate
            }
        }
        if (!isUsingVerifiedOffline) {
            abrBandwidthMeter.addEventListener(android.os.Handler(android.os.Looper.getMainLooper()), bwListener)
            val initialEstimate = abrBandwidthMeter.bitrateEstimate
            if (initialEstimate > 0L) estimatedBandwidthBps = initialEstimate
        }
        onDispose {
            abrBandwidthMeter.removeEventListener(bwListener)
        }
    }

    // Bounded automatic recovery after transient network interruptions or reconnection
    LaunchedEffect(pendingRecovery, offlineMode, exoPlayer, isUsingVerifiedOffline) {
        if (!pendingRecovery || isUsingVerifiedOffline || offlineMode || exoPlayer == null) return@LaunchedEffect
        val delayMs = AdaptiveStreamingPolicy.recoveryBackoffMs(autoRecoveryAttempts)
        autoRecoveryAttempts++
        pendingRecovery = false
        delay(delayMs)
        if (!offlineMode) {
            errorDetail = null
            errorTitle = null
            isBuffering = true
            exoPlayer.prepare()
            exoPlayer.play()
        }
    }

    val abrSnapshot = remember(
        streamFormat,
        isUsingVerifiedOffline,
        selectedQualityMode,
        preferredStreamingQuality,
        activeVideoHeightPx,
        activeVideoBitrateBps,
        estimatedBandwidthBps,
        offlineMode,
        recentRebufferCount,
        lastBandwidthDropRatio,
        qualityOptions,
        autoRecoveryAttempts,
    ) {
        val renditionCount = qualityOptions.count { !it.isAdaptiveAuto }
        val networkProfile = AdaptiveStreamingPolicy.classifyNetworkProfile(
            isOnline = !offlineMode,
            isOfflineDownload = isUsingVerifiedOffline,
            bandwidthEstimateBps = estimatedBandwidthBps,
            recentRebufferCount = recentRebufferCount,
            recentBandwidthDropRatio = lastBandwidthDropRatio,
        )
        AbrRuntimeSnapshot(
            streamFormat = streamFormat,
            isOfflinePlayback = isUsingVerifiedOffline,
            mode = selectedQualityMode,
            preferredQualityId = preferredStreamingQuality,
            activeHeightPx = activeVideoHeightPx,
            activeBitrateBps = activeVideoBitrateBps,
            estimatedBandwidthBps = estimatedBandwidthBps,
            networkProfile = networkProfile,
            availableRenditionCount = renditionCount,
            isAdaptiveSource = AdaptiveStreamingPolicy.isAdaptiveStreamingEnabled(streamFormat, isUsingVerifiedOffline) && renditionCount > 1,
            recoveryAttemptCount = autoRecoveryAttempts,
        )
    }

    // Apply async Room resume position exactly once once loaded (unless Start Over was chosen)
    LaunchedEffect(resumeLoaded, initialPositionMs, startFromBeginning, exoPlayer, isPreviewMode, isTrailer) {
        if (isTrailer || appliedResume || !resumeLoaded) return@LaunchedEffect
        if (startFromBeginning) {
            positionMs = 0L
            exoPlayer?.seekTo(0L)
        } else if (initialPositionMs > PlayerPlaybackLogic.MIN_RESUME_POSITION_MS) {
            positionMs = initialPositionMs
            exoPlayer?.seekTo(initialPositionMs)
        }
        appliedResume = true
    }

    // Layered remote Back dismissal on TV (settings sheet -> controls -> exit player)
    androidx.activity.compose.BackHandler(enabled = isTelevision && (showSettingsSheet || showCastPicker || (controlsVisible && isValidUrl && !isCastActive))) {
        when {
            showSettingsSheet -> showSettingsSheet = false
            showCastPicker -> showCastPicker = false
            controlsVisible -> controlsVisible = false
        }
    }

    // Keep auto-PiP flag aligned with active local playback state (disabled during TV casting)
    LaunchedEffect(isPlaying, isValidUrl, errorDetail, isCompleted, isCastActive) {
        pipController.setAutoPipEnabled(!isCastActive && isPlaying && isValidUrl && errorDetail == null && !isCompleted)
    }

    // Pause local ExoPlayer while casting to prevent dual audio and sync eligible item switches
    LaunchedEffect(isCastActive, item?.contentId, exoPlayer, castEligibility) {
        if (isCastActive) {
            val localPos = exoPlayer?.currentPosition?.coerceAtLeast(0L) ?: positionMs
            val localDur = exoPlayer?.duration?.coerceAtLeast(0L) ?: durationMs
            exoPlayer?.pause()
            isPlaying = false
            controlsVisible = true
            val currentItem = item
            if (currentItem != null &&
                castPlayback.contentId != currentItem.contentId &&
                lastAutoCastContentId != currentItem.contentId &&
                castEligibility is CastEligibilityResult.Eligible
            ) {
                lastAutoCastContentId = currentItem.contentId
                val payload = CastSessionHandoffPolicy.buildPayload(
                    item = currentItem,
                    remoteStreamUrl = castEligibility.remoteStreamUrl,
                    isTrailer = isTrailer,
                    durationMs = localDur,
                    startPositionMs = localPos,
                    explicitMimeType = offlineDownload?.mimeType.orEmpty(),
                )
                castController?.loadMedia(payload)
            }
        } else {
            lastAutoCastContentId = null
        }
    }

    // Sync Cast progress periodically back into Room Watch History / Continue Watching
    LaunchedEffect(isCastActive, castPlayback.isPlaying, castPlayback.isCompleted, castPlayback.contentId, item?.contentId) {
        if (!isCastActive || item == null) return@LaunchedEffect
        if (castPlayback.contentId == item.contentId && castPlayback.isCompleted && !isCompleted) {
            isCompleted = true
            isPlaying = false
            controlsVisible = true
            val endDur = if (castPlayback.durationMs > 0L) castPlayback.durationMs else durationMs
            positionMs = endDur
            if (endDur > 0L) durationMs = endDur
            saveProgressIfValid(endDur, endDur, force = true)
        }
        var tick = 0
        while (isActive && castPlayback.isConnected) {
            if (castPlayback.contentId == item.contentId) {
                positionMs = castPlayback.positionMs
                if (castPlayback.durationMs > 0L) durationMs = castPlayback.durationMs
                if (tick > 0 && tick % 5 == 0 && castPlayback.isPlaying) {
                    saveProgressIfValid(castPlayback.positionMs, castPlayback.durationMs)
                }
            }
            tick++
            delay(1_000L)
        }
    }

    // Handle Cast -> mobile handback cleanly, preserving TV playback position on disconnect or connection loss
    LaunchedEffect(castHandback?.eventId) {
        val event = castHandback ?: return@LaunchedEffect
        val matchesCurrent = item != null && (event.contentId == null || event.contentId == item.contentId)
        if (matchesCurrent) {
            val targetPos = CastSessionHandoffPolicy.clampPositionMs(
                event.positionMs,
                if (event.durationMs > 0L) event.durationMs else durationMs,
            )
            positionMs = targetPos
            if (event.durationMs > 0L) durationMs = event.durationMs
            exoPlayer?.seekTo(targetPos)
            if (event.reason != CastHandbackReason.MEDIA_ENDED) {
                exoPlayer?.play()
                isPlaying = exoPlayer != null
            }
            saveProgressIfValid(targetPos, durationMs, force = true)
            if (event.reason == CastHandbackReason.CONNECTION_LOST) {
                castNoticeMessage = context.getString(R.string.cast_connection_lost_resuming)
            }
        }
        castController?.clearHandbackEvent()
    }

    // Auto-clear transient Cast status notice
    LaunchedEffect(castNoticeMessage) {
        if (castNoticeMessage != null) {
            delay(4_500L)
            castNoticeMessage = null
        }
    }

    // Manage fullscreen immersive system bars
    LaunchedEffect(isFullscreen) {
        val window = context.findActivity()?.window ?: return@LaunchedEffect
        val controller = WindowCompat.getInsetsController(window, view)
        if (isFullscreen) {
            controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            controller.hide(WindowInsetsCompat.Type.systemBars())
        } else {
            controller.show(WindowInsetsCompat.Type.systemBars())
        }
    }

    // Auto-hide controls after 4s of active live playback (always keep visible while casting)
    LaunchedEffect(controlsVisible, isPlaying, isValidUrl, showVolumeSlider, showSettingsSheet, showCastPicker, isCompleted, isInPipMode, isCastActive) {
        if (!isCastActive && isValidUrl && !isInPipMode && controlsVisible && isPlaying && !isCompleted && !showVolumeSlider && !showSettingsSheet && !showCastPicker) {
            delay(4000L)
            controlsVisible = false
        }
    }

    // Honest local preview timer (scaled by playbackSpeed) for testing controls & Continue Watching
    LaunchedEffect(isPreviewMode, isPlaying, isCompleted, durationMs, playbackSpeed) {
        if (!isPreviewMode || isCompleted) return@LaunchedEffect
        var tick = 0
        while (isActive && isPlaying && !isCompleted) {
            val stepDelay = (1000L / playbackSpeed).toLong().coerceAtLeast(250L)
            delay(stepDelay)
            val nextPos = (positionMs + 1000L).coerceAtMost(durationMs)
            positionMs = nextPos
            if (nextPos >= durationMs) {
                isPlaying = false
                isCompleted = true
                saveProgressIfValid(durationMs, durationMs, force = true)
            } else if (++tick % 5 == 0) {
                saveProgressIfValid(positionMs, durationMs)
            }
        }
    }

    // 5-second Auto Play Next Episode countdown (series only)
    LaunchedEffect(isCompleted, validNextEpisode?.contentId, autoplayNextEpisode, countdownCancelled) {
        if (isCompleted && validNextEpisode != null && autoplayNextEpisode && !countdownCancelled) {
            countdownSeconds = 5
            while (countdownSeconds > 0 && isActive) {
                delay(1000L)
                countdownSeconds--
            }
            if (isActive && !countdownCancelled) {
                saveProgressIfValid(durationMs, durationMs, force = true)
                onPlayNext(validNextEpisode)
            }
        }
    }

    DisposableEffect(exoPlayer, lifecycleOwner, isPreviewMode) {
        val listener = object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                val nowBuffering = playbackState == Player.STATE_BUFFERING
                if (nowBuffering && !isBuffering && appliedResume && !isUsingVerifiedOffline) {
                    recentRebufferCount++
                }
                isBuffering = nowBuffering
                if (playbackState == Player.STATE_READY && exoPlayer != null) {
                    autoRecoveryAttempts = 0
                    durationMs = exoPlayer.duration.coerceAtLeast(0L)
                    exoPlayer.videoFormat?.let { fmt ->
                        if (fmt.height > 0) {
                            activeVideoHeightPx = fmt.height
                            activeVideoBitrateBps = fmt.bitrate.coerceAtLeast(0)
                        }
                    }
                    if (!isTrailer && !appliedResume && resumeLoaded) {
                        if (startFromBeginning) {
                            exoPlayer.seekTo(0L)
                            positionMs = 0L
                        } else if (initialPositionMs > PlayerPlaybackLogic.MIN_RESUME_POSITION_MS) {
                            exoPlayer.seekTo(initialPositionMs)
                            positionMs = initialPositionMs
                        }
                        appliedResume = true
                    }
                }
                if (playbackState == Player.STATE_ENDED && exoPlayer != null) {
                    isCompleted = true
                    isPlaying = false
                    controlsVisible = true
                    saveProgressIfValid(exoPlayer.duration.coerceAtLeast(0L), exoPlayer.duration.coerceAtLeast(0L), force = true)
                }
            }

            override fun onVideoSizeChanged(videoSize: VideoSize) {
                if (videoSize.height > 0) {
                    activeVideoHeightPx = videoSize.height
                    activeVideoBitrateBps = exoPlayer?.videoFormat?.bitrate?.coerceAtLeast(0) ?: activeVideoBitrateBps
                    refreshVideoQualityOptions(exoPlayer?.currentTracks)
                }
            }

            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
                if (playing) {
                    isCompleted = false
                } else if (!isCompleted && appliedResume && exoPlayer != null) {
                    val curPos = exoPlayer.currentPosition.coerceAtLeast(0L)
                    val curDur = exoPlayer.duration.coerceAtLeast(0L)
                    if (curDur > 0L) {
                        saveProgressIfValid(curPos, curDur, force = true)
                    }
                }
            }

            override fun onTracksChanged(tracks: Tracks) {
                subtitleOptions = extractTrackOptions(tracks, C.TRACK_TYPE_TEXT, includeOff = true)
                audioOptions = extractTrackOptions(tracks, C.TRACK_TYPE_AUDIO, includeOff = false)
                if (!appliedInitialQualityPref && abrTrackSelector != null && !isUsingVerifiedOffline) {
                    appliedInitialQualityPref = true
                    Media3AbrEngine.applyPreferredQualityToTracks(
                        trackSelector = abrTrackSelector,
                        tracks = tracks,
                        preferredQualityId = preferredStreamingQuality,
                        isOfflineDownload = false,
                        highQualityPlayback = highQualityPlayback,
                    )
                }
                refreshVideoQualityOptions(tracks)
            }

            override fun onPlayerError(error: PlaybackException) {
                isBuffering = false
                isPlaying = false
                lastErrorCode = error.errorCode
                lastErrorName = error.errorCodeName
                reportInitialCategory = PlaybackErrorReportPolicy.mapMedia3ErrorCodeToCategory(error.errorCode)
                onAutoReportPlaybackError?.invoke(
                    buildDiagnosticsSnapshot(
                        overrideErrorCode = error.errorCode,
                        overrideErrorName = error.errorCodeName,
                    ),
                    error.errorCode,
                    error.errorCodeName,
                    error.message,
                )
                if (AdaptiveStreamingPolicy.shouldAttemptAutoRecovery(
                        errorCode = error.errorCode,
                        retryCount = autoRecoveryAttempts,
                        isOnline = !offlineMode,
                        isOfflineDownload = isUsingVerifiedOffline,
                    )
                ) {
                    pendingRecovery = true
                    errorTitle = "Reconnecting Stream…"
                    errorDetail = "Temporary network interruption detected. Retrying playback automatically."
                    return
                }
                val (title, detail) = classifyPlaybackError(error)
                errorTitle = title
                errorDetail = detail
            }
        }
        exoPlayer?.addListener(listener)

        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE || event == Lifecycle.Event.ON_STOP) {
                // Keep playing while actively inside PiP window or casting to TV
                if (!pipController.isInPipMode.value && castController?.playbackState?.value?.isConnected != true) {
                    exoPlayer?.pause()
                }
                if (castController?.playbackState?.value?.isConnected != true && (exoPlayer != null || isPreviewMode)) {
                    val pos = exoPlayer?.currentPosition ?: positionMs
                    val dur = exoPlayer?.duration?.coerceAtLeast(0L) ?: durationMs
                    if (dur > 0L && (appliedResume || startFromBeginning || pos > PlayerPlaybackLogic.MIN_RESUME_POSITION_MS)) {
                        scope.launch { saveProgressIfValid(pos, dur, force = true) }
                    }
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)

        onDispose {
            pipController.setAutoPipEnabled(false)
            if (exoPlayer != null || isPreviewMode) {
                val pos = exoPlayer?.currentPosition ?: positionMs
                val dur = exoPlayer?.duration?.coerceAtLeast(0L) ?: durationMs
                if (dur > 0L && (appliedResume || startFromBeginning || pos > PlayerPlaybackLogic.MIN_RESUME_POSITION_MS)) {
                    saveProgressIfValid(pos, dur, force = true)
                }
            }
            lifecycleOwner.lifecycle.removeObserver(observer)
            exoPlayer?.removeListener(listener)
            exoPlayer?.release()
            context.findActivity()?.let { act ->
                act.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                WindowCompat.getInsetsController(act.window, view).show(WindowInsetsCompat.Type.systemBars())
            }
        }
    }

    LaunchedEffect(exoPlayer) {
        if (exoPlayer == null) return@LaunchedEffect
        var tick = 0
        while (isActive) {
            positionMs = exoPlayer.currentPosition.coerceAtLeast(0L)
            durationMs = exoPlayer.duration.coerceAtLeast(0L)
            if (tick > 0 && tick % 5 == 0 && exoPlayer.isPlaying) {
                saveProgressIfValid(positionMs, durationMs)
            }
            tick++
            delay(1000L)
        }
    }

    // Strict timestamp-gated Skip Intro / Skip Recap visibility via shared pure logic
    val activeSkipSegment = remember(item, positionMs, isTrailer, isCompleted, isInPipMode) {
        PlayerPlaybackLogic.resolveActiveSkipSegment(
            item = item,
            positionMs = positionMs,
            isTrailer = isTrailer,
            isCompleted = isCompleted,
            isInPipMode = isInPipMode,
        )
    }
    var lastSkipSegment by remember { mutableStateOf<ActiveSkipSegment?>(null) }
    LaunchedEffect(activeSkipSegment) {
        if (activeSkipSegment != null) lastSkipSegment = activeSkipSegment
    }

    val endPlaybackUiState = remember(isCompleted, validNextEpisode, autoplayNextEpisode, countdownCancelled, isInPipMode) {
        PlayerPlaybackLogic.resolveEndPlaybackState(
            isCompleted = isCompleted,
            nextEpisode = validNextEpisode,
            autoplayEnabled = autoplayNextEpisode,
            countdownCancelled = countdownCancelled,
            isInPipMode = isInPipMode,
        )
    }

    fun seekToMs(targetMs: Long, commitSave: Boolean = true) {
        val clamped = if (durationMs > 0L) targetMs.coerceIn(0L, durationMs) else targetMs.coerceAtLeast(0L)
        positionMs = clamped
        isCompleted = false
        countdownCancelled = false
        exoPlayer?.seekTo(clamped)
        if (commitSave) {
            saveProgressIfValid(clamped, durationMs, force = true)
        }
    }

    fun switchToEpisode(target: CatalogItem, isNext: Boolean) {
        val currentPos = exoPlayer?.currentPosition ?: positionMs
        val currentDur = exoPlayer?.duration?.coerceAtLeast(0L) ?: durationMs
        saveProgressIfValid(currentPos, currentDur, force = true)
        if (isNext) onPlayNext(target) else onPlayPrevious(target)
    }

    fun replayFromStart() {
        isCompleted = false
        countdownCancelled = false
        positionMs = 0L
        exoPlayer?.seekTo(0L)
        exoPlayer?.play()
        isPlaying = true
        saveProgressIfValid(0L, durationMs, force = true)
    }

    LaunchedEffect(Unit) {
        runCatching { playerContainerFocusRequester.requestFocus() }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MidnightBlack)
            .focusRequester(playerContainerFocusRequester)
            .focusable()
            .onPreviewKeyEvent { keyEvent ->
                val nativeEvent = keyEvent.nativeKeyEvent
                val action = PlayerRemoteKeyPolicy.resolveKeyAction(
                    keyCode = nativeEvent.keyCode,
                    action = nativeEvent.action,
                    controlsVisible = controlsVisible,
                    settingsSheetOpen = showSettingsSheet,
                )
                when (action) {
                    PlayerRemoteAction.NONE -> false
                    PlayerRemoteAction.TOGGLE_PLAY_PAUSE -> {
                        if (isCastActive) {
                            castController?.togglePlayPause()
                        } else if (isPreviewMode) {
                            if (isCompleted) replayFromStart() else isPlaying = !isPlaying
                            saveProgressIfValid(positionMs, durationMs)
                        } else if (exoPlayer?.isPlaying == true) {
                            exoPlayer.pause()
                        } else {
                            exoPlayer?.play()
                        }
                        controlsVisible = true
                        true
                    }
                    PlayerRemoteAction.PLAY -> {
                        if (isCastActive) castController?.play()
                        else if (isPreviewMode) isPlaying = true
                        else exoPlayer?.play()
                        true
                    }
                    PlayerRemoteAction.PAUSE -> {
                        if (isCastActive) castController?.pause()
                        else if (isPreviewMode) isPlaying = false
                        else exoPlayer?.pause()
                        controlsVisible = true
                        true
                    }
                    PlayerRemoteAction.SEEK_BACKWARD -> {
                        if (isCastActive) {
                            castController?.seekBy(-CastSessionHandoffPolicy.SEEK_INCREMENT_MS)
                        } else {
                            seekToMs((exoPlayer?.currentPosition ?: positionMs) - 10_000L)
                        }
                        controlsVisible = true
                        true
                    }
                    PlayerRemoteAction.SEEK_FORWARD -> {
                        if (isCastActive) {
                            castController?.seekBy(CastSessionHandoffPolicy.SEEK_INCREMENT_MS)
                        } else {
                            seekToMs((exoPlayer?.currentPosition ?: positionMs) + 10_000L)
                        }
                        controlsVisible = true
                        true
                    }
                    PlayerRemoteAction.SHOW_CONTROLS -> {
                        controlsVisible = true
                        runCatching { playPauseFocusRequester.requestFocus() }
                        true
                    }
                    PlayerRemoteAction.DISMISS_SETTINGS -> {
                        showSettingsSheet = false
                        true
                    }
                    PlayerRemoteAction.HIDE_CONTROLS -> {
                        controlsVisible = false
                        runCatching { playerContainerFocusRequester.requestFocus() }
                        true
                    }
                    PlayerRemoteAction.NAVIGATE_BACK -> {
                        onBack()
                        true
                    }
                }
            }
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
            ) {
                if (isValidUrl && !isInPipMode) controlsVisible = !controlsVisible
            }
            .testTag("video_player_screen"),
    ) {
        when {
            isCastActive && castController != null -> {
                CastRemoteControlPanel(
                    playbackState = castPlayback,
                    fallbackTitle = item?.title.orEmpty(),
                    fallbackArtworkUrl = item?.wideImageUrl.orEmpty(),
                    onTogglePlayPause = { castController.togglePlayPause() },
                    onSeekTo = { target -> castController.seekTo(target) },
                    onSeekBy = { delta -> castController.seekBy(delta) },
                    onDisconnect = { castController.disconnect() },
                    onOpenDevicePicker = {
                        if (!isTelevision) {
                            castController.refreshDevices()
                            showCastPicker = true
                        }
                    },
                    formatTimeMs = ::formatMs,
                    onVolumeChange = { level -> castController.setVolume(level) },
                    onToggleMute = { castController.toggleMute() },
                    onSelectTextTrack = { trackId -> castController.selectTextTrack(trackId) },
                    onSelectAudioTrack = { trackId -> castController.selectAudioTrack(trackId) },
                )
            }
            isPreviewMode -> {
                OfflinePreviewPlayerCard(
                    item = item,
                    isPlaying = isPlaying,
                    isCompleted = isCompleted,
                    playbackSpeed = playbackSpeed,
                    positionMs = positionMs,
                    durationMs = durationMs,
                    previousEpisode = validPreviousEpisode,
                    nextEpisode = validNextEpisode,
                    onTogglePlay = {
                        if (isCompleted) replayFromStart() else isPlaying = !isPlaying
                        saveProgressIfValid(positionMs, durationMs)
                    },
                    onSeekTo = { seekToMs(it) },
                    onStartOver = { replayFromStart() },
                    onPlayPrevious = { ep -> switchToEpisode(ep, isNext = false) },
                    onPlayNext = { ep -> switchToEpisode(ep, isNext = true) },
                    modifier = Modifier.padding(top = if (isInPipMode) 0.dp else 56.dp),
                )
            }
            !isValidUrl -> {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.align(Alignment.Center).padding(24.dp),
                ) {
                    Icon(Icons.Rounded.ErrorOutline, contentDescription = null, tint = LightBlue, modifier = Modifier.size(44.dp))
                    Spacer(Modifier.height(10.dp))
                    Text(
                        stringResource(R.string.stream_unavailable),
                        style = MaterialTheme.typography.titleMedium,
                        color = PureWhite,
                        textAlign = TextAlign.Center,
                    )
                }
            }
            errorDetail != null -> {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.align(Alignment.Center).padding(28.dp),
                ) {
                    Icon(Icons.Rounded.ErrorOutline, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(46.dp))
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = errorTitle ?: "Playback Error",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = PureWhite,
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = errorDetail.orEmpty(),
                        color = SoftBlueGray,
                        style = MaterialTheme.typography.bodyMedium,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(Modifier.height(16.dp))
                    ElectricPrimaryButton(
                        label = stringResource(R.string.action_retry),
                        icon = Icons.Rounded.Refresh,
                        onClick = {
                            errorTitle = null
                            errorDetail = null
                            lastErrorCode = null
                            lastErrorName = ""
                            isBuffering = true
                            exoPlayer?.prepare()
                            exoPlayer?.play()
                        },
                        enableGlow = true,
                        testTag = "player_retry_button",
                    )
                    if (onSubmitPlaybackReport != null && item != null) {
                        Spacer(Modifier.height(10.dp))
                        OutlinedButton(
                            onClick = {
                                reportInitialCategory = lastErrorCode?.let {
                                    PlaybackErrorReportPolicy.mapMedia3ErrorCodeToCategory(it)
                                } ?: PlaybackIssueCategory.VIDEO_NOT_PLAYING
                                showReportSheet = true
                            },
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, LightBlue.copy(alpha = 0.65f)),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("player_error_report_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Flag,
                                contentDescription = null,
                                tint = LightBlue,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = stringResource(R.string.report_problem_action),
                                color = LightBlue,
                            )
                        }
                    }
                }
            }
            exoPlayer != null -> {
                AndroidView(
                    factory = { ctx ->
                        PlayerView(ctx).apply {
                            useController = false
                            player = exoPlayer
                            layoutParams = FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
                        }
                    },
                    update = { it.player = exoPlayer },
                    modifier = Modifier.fillMaxSize(),
                )
                if (isBuffering) {
                    CircularProgressIndicator(
                        color = ElectricBlue,
                        modifier = Modifier.align(Alignment.Center).testTag("player_buffering"),
                    )
                }
            }
        }

        // Smoothly animated Skip Recap / Skip Intro Floating Pill (episodes only, hidden in PiP / Cast)
        AnimatedVisibility(
            visible = !isCastActive && activeSkipSegment != null,
            enter = fadeIn(animationSpec = tween(220)) + slideInVertically(animationSpec = tween(220)) { it / 2 },
            exit = fadeOut(animationSpec = tween(180)) + slideOutVertically(animationSpec = tween(180)) { it / 2 },
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 18.dp, bottom = if (controlsVisible || isPreviewMode) 118.dp else 28.dp),
        ) {
            val segment = activeSkipSegment ?: lastSkipSegment
            if (segment != null) {
                val isRecap = segment.type == SkipSegmentType.RECAP
                SkipSegmentPill(
                    label = stringResource(if (isRecap) R.string.action_skip_recap else R.string.action_skip_intro),
                    isPreviewSegment = segment.isPreviewSegment,
                    onClick = { seekToMs(segment.targetEndMs) },
                    testTag = if (isRecap) "skip_recap_button" else "skip_intro_button",
                )
            }
        }

        // End-of-Playback: 5-second Auto Play Countdown (series) or Replay / Next / Previous Prompt
        // Works for both local ExoPlayer and active Chromecast sessions.
        when (endPlaybackUiState) {
            EndPlaybackUiState.COUNTDOWN -> {
                if (validNextEpisode != null) {
                    NextEpisodeCountdownOverlay(
                        nextEpisode = validNextEpisode,
                        secondsRemaining = countdownSeconds,
                        onPlayNow = { switchToEpisode(validNextEpisode, isNext = true) },
                        onCancel = { countdownCancelled = true },
                        modifier = Modifier.align(Alignment.Center),
                    )
                }
            }
            EndPlaybackUiState.COMPLETED -> {
                PlaybackCompletedOverlay(
                    nextEpisode = validNextEpisode,
                    previousEpisode = validPreviousEpisode,
                    onReplay = {
                        if (isCastActive) {
                            isCompleted = false
                            countdownCancelled = false
                            castController?.seekTo(0L)
                            castController?.play()
                        } else {
                            replayFromStart()
                        }
                    },
                    onPlayNext = validNextEpisode?.let { { ep -> switchToEpisode(ep, isNext = true) } },
                    onPlayPrevious = validPreviousEpisode?.let { { ep -> switchToEpisode(ep, isNext = false) } },
                    modifier = Modifier.align(Alignment.Center),
                )
            }
            EndPlaybackUiState.HIDDEN -> Unit
        }

        // Transient non-blocking Cast handback notice (e.g. connection lost)
        AnimatedVisibility(
            visible = castNoticeMessage != null,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(horizontal = 20.dp, vertical = 92.dp),
        ) {
            Surface(
                color = DeepNavy.copy(alpha = 0.96f),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, LightBlue.copy(alpha = 0.55f)),
            ) {
                Text(
                    text = castNoticeMessage.orEmpty(),
                    style = MaterialTheme.typography.bodySmall,
                    color = PureWhite,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                )
            }
        }

        // Animated Top Overlay Bar (hidden in PiP; always visible while casting)
        AnimatedVisibility(
            visible = !isInPipMode && (controlsVisible || !isValidUrl || isPreviewMode || isCastActive),
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.TopCenter),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Brush.verticalGradient(listOf(MidnightBlack.copy(alpha = 0.92f), Color.Transparent))),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("player_back_button")) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.cd_back), tint = PureWhite)
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = item?.title ?: "Player",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = PureWhite,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        val subtitleParts = buildList {
                            when {
                                isTrailer -> add("Trailer")
                                isPreviewMode -> add("Local Preview · Progress saved to Room")
                                isSeriesContent && item?.episodeNumber != null ->
                                    add("Season ${item.seasonNumber ?: 1} · Episode ${item.episodeNumber}")
                            }
                            if (!isPreviewMode && isValidUrl) {
                                add(abrSnapshot.compactStatusBadge)
                            }
                        }
                        if (subtitleParts.isNotEmpty()) {
                            Text(
                                text = subtitleParts.joinToString(" · "),
                                style = MaterialTheme.typography.labelSmall,
                                color = LightBlue,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    if (shouldShowCastButton) {
                        IconButton(
                            onClick = {
                                if (castController != null) {
                                    castController.refreshDevices()
                                    showCastPicker = true
                                } else {
                                    onCastClick()
                                }
                            },
                            modifier = Modifier
                                .tvFocusHighlight(shape = CircleShape, focusedScale = 1.08f)
                                .testTag("player_cast_button"),
                        ) {
                            Icon(
                                imageVector = if (activeCastState is CastAvailabilityState.Connected) {
                                    Icons.Rounded.CastConnected
                                } else {
                                    Icons.Rounded.Cast
                                },
                                contentDescription = stringResource(R.string.cd_cast),
                                tint = when (activeCastState) {
                                    is CastAvailabilityState.Connected -> LightBlue
                                    is CastAvailabilityState.Connecting -> WarningAmber
                                    else -> PureWhite
                                },
                            )
                        }
                    }
                    if (!isTelevision && !isCastActive && pipController.isSupported && isValidUrl && errorDetail == null) {
                        IconButton(
                            onClick = { pipController.enterPip() },
                            modifier = Modifier
                                .tvFocusHighlight(shape = CircleShape, focusedScale = 1.08f)
                                .testTag("player_pip_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PictureInPictureAlt,
                                contentDescription = stringResource(R.string.cd_pip),
                                tint = PureWhite,
                            )
                        }
                    }
                    if (!isCastActive && exoPlayer != null) {
                        IconButton(
                            onClick = { showVolumeSlider = !showVolumeSlider },
                            modifier = Modifier.tvFocusHighlight(shape = CircleShape, focusedScale = 1.08f),
                        ) {
                            Icon(
                                imageVector = if (volumeLevel <= 0.01f) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp,
                                contentDescription = stringResource(R.string.cd_volume),
                                tint = if (showVolumeSlider) LightBlue else PureWhite,
                            )
                        }
                    }
                    if (onSubmitPlaybackReport != null && item != null) {
                        IconButton(
                            onClick = {
                                reportInitialCategory = lastErrorCode?.let {
                                    PlaybackErrorReportPolicy.mapMedia3ErrorCodeToCategory(it)
                                } ?: PlaybackIssueCategory.VIDEO_NOT_PLAYING
                                showReportSheet = true
                            },
                            modifier = Modifier
                                .tvFocusHighlight(shape = CircleShape, focusedScale = 1.08f)
                                .testTag("player_report_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Flag,
                                contentDescription = stringResource(R.string.cd_report_problem),
                                tint = PureWhite,
                            )
                        }
                    }
                    IconButton(
                        onClick = { showSettingsSheet = true },
                        modifier = Modifier
                            .tvFocusHighlight(shape = CircleShape, focusedScale = 1.08f)
                            .testTag("player_settings_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Settings,
                            contentDescription = stringResource(R.string.cd_player_settings),
                            tint = if (playbackSpeed != 1.0f) LightBlue else PureWhite,
                        )
                    }
                    if (!isTelevision) {
                        IconButton(
                            onClick = {
                                isFullscreen = !isFullscreen
                                context.findActivity()?.requestedOrientation = if (isFullscreen) {
                                    ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                                } else {
                                    ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                                }
                            },
                            modifier = Modifier
                                .tvFocusHighlight(shape = CircleShape, focusedScale = 1.08f)
                                .testTag("player_fullscreen_button"),
                        ) {
                            Icon(
                                imageVector = if (isFullscreen) Icons.Rounded.FullscreenExit else Icons.Rounded.Fullscreen,
                                contentDescription = stringResource(R.string.cd_fullscreen),
                                tint = PureWhite,
                            )
                        }
                    }
                }
                if (showVolumeSlider && exoPlayer != null) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.VolumeUp, contentDescription = null, tint = LightBlue, modifier = Modifier.size(18.dp))
                        Slider(
                            value = volumeLevel,
                            onValueChange = { volumeLevel = it; exoPlayer.volume = it },
                            modifier = Modifier.weight(1f),
                            colors = SliderDefaults.colors(
                                thumbColor = ElectricBlue,
                                activeTrackColor = ElectricBlue,
                                inactiveTrackColor = SlateDivider,
                            ),
                        )
                        Text("${(volumeLevel * 100).toInt()}%", style = MaterialTheme.typography.labelSmall, color = PureWhite)
                    }
                }
            }
        }

        // Centered Playback Controls for Live Video (hidden in PiP / completion / Cast)
        AnimatedVisibility(
            visible = !isCastActive && !isInPipMode && exoPlayer != null && isValidUrl && controlsVisible && !isBuffering && !isCompleted && errorDetail == null,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.Center),
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(22.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = { seekToMs((exoPlayer?.currentPosition ?: positionMs) - 10_000L) },
                    modifier = Modifier.tvFocusHighlight(shape = CircleShape, focusedScale = 1.08f),
                ) {
                    Icon(Icons.Rounded.Replay10, contentDescription = stringResource(R.string.cd_rewind_10), tint = PureWhite, modifier = Modifier.size(34.dp))
                }
                IconButton(
                    onClick = { if (exoPlayer?.isPlaying == true) exoPlayer.pause() else exoPlayer?.play() },
                    modifier = Modifier
                        .size(64.dp)
                        .focusRequester(playPauseFocusRequester)
                        .tvFocusHighlight(shape = CircleShape, focusedScale = 1.08f)
                        .testTag("player_play_pause_button"),
                ) {
                    Box(modifier = Modifier.size(58.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary), contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = if (isPlaying) stringResource(R.string.cd_pause) else stringResource(R.string.cd_play),
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(34.dp),
                        )
                    }
                }
                IconButton(
                    onClick = { seekToMs((exoPlayer?.currentPosition ?: positionMs) + 10_000L) },
                    modifier = Modifier.tvFocusHighlight(shape = CircleShape, focusedScale = 1.08f),
                ) {
                    Icon(Icons.Rounded.Forward10, contentDescription = stringResource(R.string.cd_forward_10), tint = PureWhite, modifier = Modifier.size(34.dp))
                }
            }
        }

        // Animated Bottom Scrubber for Live Video (hidden in PiP / Cast)
        AnimatedVisibility(
            visible = !isCastActive && !isInPipMode && exoPlayer != null && isValidUrl && controlsVisible && errorDetail == null,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.BottomCenter),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Brush.verticalGradient(listOf(Color.Transparent, MidnightBlack.copy(alpha = 0.94f))))
                    .padding(horizontal = 16.dp, vertical = 14.dp),
            ) {
                if (durationMs > 0L) {
                    Slider(
                        value = positionMs.coerceIn(0L, durationMs).toFloat(),
                        onValueChange = { seekToMs(it.toLong(), commitSave = false) },
                        onValueChangeFinished = { saveProgressIfValid(positionMs, durationMs, force = true) },
                        valueRange = 0f..durationMs.toFloat(),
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
                            if (validPreviousEpisode != null) {
                                TextButton(
                                    onClick = { switchToEpisode(validPreviousEpisode, isNext = false) },
                                    modifier = Modifier.height(48.dp).testTag("player_prev_ep_button"),
                                ) {
                                    Icon(Icons.Rounded.SkipPrevious, contentDescription = stringResource(R.string.cd_previous_episode), tint = LightBlue)
                                    Spacer(Modifier.width(2.dp))
                                    Text(
                                        text = "S${validPreviousEpisode.seasonNumber ?: 1}·E${validPreviousEpisode.episodeNumber ?: 1}",
                                        color = LightBlue,
                                    )
                                }
                            }
                            if (positionMs > 1_000L) {
                                IconButton(
                                    onClick = { replayFromStart() },
                                    modifier = Modifier.testTag("player_start_over_button"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Replay,
                                        contentDescription = stringResource(R.string.cd_start_over),
                                        tint = PureWhite,
                                    )
                                }
                            }
                            if (validNextEpisode != null) {
                                TextButton(
                                    onClick = { switchToEpisode(validNextEpisode, isNext = true) },
                                    modifier = Modifier.height(48.dp).testTag("player_next_ep_button"),
                                ) {
                                    Text(
                                        text = "S${validNextEpisode.seasonNumber ?: 1}·E${validNextEpisode.episodeNumber ?: 1}",
                                        color = LightBlue,
                                    )
                                    Spacer(Modifier.width(2.dp))
                                    Icon(Icons.Rounded.SkipNext, contentDescription = stringResource(R.string.cd_next_episode), tint = LightBlue)
                                }
                            }
                        }
                        Text(formatMs(durationMs), style = MaterialTheme.typography.labelSmall, color = SoftBlueGray)
                    }
                }
            }
        }
    }

    if (showSettingsSheet) {
        PlayerSettingsBottomSheet(
            currentSpeed = playbackSpeed,
            qualityOptions = qualityOptions,
            audioOptions = audioOptions,
            subtitleOptions = subtitleOptions,
            subtitlesEnabled = subtitlesEnabled,
            autoplayNextEpisode = autoplayNextEpisode,
            isSeriesContent = isSeriesContent && !isTrailer,
            isPreviewMode = isPreviewMode,
            onSelectSpeed = { speed ->
                playbackSpeed = speed
                exoPlayer?.setPlaybackSpeed(speed)
            },
            onSelectQuality = { opt ->
                val player = exoPlayer ?: return@PlayerSettingsBottomSheet
                val selector = abrTrackSelector ?: return@PlayerSettingsBottomSheet
                Media3AbrEngine.applyTrackSelection(
                    trackSelector = selector,
                    isOfflineDownload = isUsingVerifiedOffline,
                    highQualityPlayback = highQualityPlayback,
                    group = opt.group,
                    trackIndex = opt.trackIndex,
                )
                if (!isUsingVerifiedOffline) {
                    selectedQualityMode = if (opt.group == null) StreamingQualityMode.AUTO else StreamingQualityMode.MANUAL
                    onSelectPreferredStreamingQuality(opt.prefId)
                }
                refreshVideoQualityOptions(player.currentTracks)
            },
            abrSnapshot = abrSnapshot,
            onSelectAudio = { opt ->
                val player = exoPlayer ?: return@PlayerSettingsBottomSheet
                val builder = player.trackSelectionParameters.buildUpon()
                if (opt.group == null) {
                    builder.clearOverridesOfType(C.TRACK_TYPE_AUDIO)
                } else {
                    builder.setTrackTypeDisabled(C.TRACK_TYPE_AUDIO, false)
                    builder.setOverrideForType(TrackSelectionOverride(opt.group, opt.trackIndex))
                }
                player.trackSelectionParameters = builder.build()
            },
            onToggleSubtitles = { enabled ->
                subtitlesEnabled = enabled
                val player = exoPlayer ?: return@PlayerSettingsBottomSheet
                player.trackSelectionParameters = player.trackSelectionParameters
                    .buildUpon()
                    .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, !enabled)
                    .build()
            },
            onSelectSubtitle = { opt ->
                val player = exoPlayer ?: return@PlayerSettingsBottomSheet
                val builder = player.trackSelectionParameters.buildUpon()
                if (opt.group == null) {
                    subtitlesEnabled = false
                    builder.setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
                } else {
                    subtitlesEnabled = true
                    builder.setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
                    builder.setOverrideForType(TrackSelectionOverride(opt.group, opt.trackIndex))
                }
                player.trackSelectionParameters = builder.build()
            },
            onToggleAutoplayNext = onToggleAutoplayNext,
            onDismiss = { showSettingsSheet = false },
        )
    }

    if (showCastPicker && !isTelevision && castController != null) {
        CastDevicePickerSheet(
            castState = activeCastState,
            devices = castDevices,
            playbackState = castPlayback,
            onSelectDevice = { device ->
                val currentItem = item
                val pendingPayload = if (currentItem != null && castEligibility is CastEligibilityResult.Eligible) {
                    val localPos = exoPlayer?.currentPosition?.coerceAtLeast(0L) ?: positionMs
                    val localDur = exoPlayer?.duration?.coerceAtLeast(0L) ?: durationMs
                    exoPlayer?.pause()
                    isPlaying = false
                    lastAutoCastContentId = currentItem.contentId
                    CastSessionHandoffPolicy.buildPayload(
                        item = currentItem,
                        remoteStreamUrl = castEligibility.remoteStreamUrl,
                        isTrailer = isTrailer,
                        durationMs = localDur,
                        startPositionMs = localPos,
                        explicitMimeType = offlineDownload?.mimeType.orEmpty(),
                    )
                } else {
                    null
                }
                val result = castController.connectDevice(device.id, pendingPayload)
                if (result.isFailure) {
                    castNoticeMessage = CastSessionHandoffPolicy.sanitizeErrorMessage(result.exceptionOrNull()?.message)
                    exoPlayer?.play()
                }
                showCastPicker = false
            },
            onDisconnect = { castController.disconnect() },
            onRefresh = { castController.refreshDevices() },
            onDismiss = { showCastPicker = false },
        )
    }

    if (showReportSheet && onSubmitPlaybackReport != null && item != null) {
        ReportPlaybackProblemSheet(
            diagnostics = buildDiagnosticsSnapshot(),
            initialCategory = reportInitialCategory,
            onSubmit = { category, desc, onDone ->
                onSubmitPlaybackReport(buildDiagnosticsSnapshot(), category, desc, onDone)
            },
            onDismiss = { showReportSheet = false },
        )
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
