package com.example.ui.components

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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Cast
import androidx.compose.material.icons.rounded.CastConnected
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ClosedCaption
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Forward10
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.domain.model.CastAvailabilityState
import com.example.domain.model.CastDeviceInfo
import com.example.domain.model.CastMediaTrack
import com.example.domain.model.CastPlaybackState
import com.example.domain.model.CastSessionHandoffPolicy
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

/**
 * Bottom sheet displaying real compatible Chromecast / Google Cast-enabled devices
 * discovered on the local Wi-Fi network, plus active session controls and honest guidance.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CastDevicePickerSheet(
    castState: CastAvailabilityState,
    devices: List<CastDeviceInfo>,
    playbackState: CastPlaybackState,
    onSelectDevice: (CastDeviceInfo) -> Unit,
    onDisconnect: () -> Unit,
    onRefresh: () -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = GraphiteNavy,
        contentColor = MetallicSilver,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp)
                .testTag("cast_device_picker_sheet"),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(ActiveBlueContainer),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = if (playbackState.isConnected) Icons.Rounded.CastConnected else Icons.Rounded.Cast,
                            contentDescription = null,
                            tint = LogoBlueHighlight,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                    Column {
                        Text(
                            text = stringResource(R.string.cast_picker_title),
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = MetallicSilver,
                        )
                        val statusText = when {
                            playbackState.isConnected -> stringResource(
                                R.string.cast_connected_to,
                                playbackState.deviceName ?: "Cast Device",
                            )
                            playbackState.isConnecting -> stringResource(
                                R.string.cast_connecting_to,
                                playbackState.deviceName ?: "Cast Device",
                            )
                            castState is CastAvailabilityState.Available -> stringResource(R.string.cast_select_device)
                            castState is CastAvailabilityState.NoDevicesFound -> stringResource(R.string.cast_scanning)
                            castState is CastAvailabilityState.Unavailable -> stringResource(R.string.cast_services_unavailable)
                            else -> stringResource(R.string.cast_select_device)
                        }
                        Text(
                            text = statusText,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (playbackState.isConnected) LogoBlueHighlight else SoftSilver,
                        )
                    }
                }
                IconButton(
                    onClick = onRefresh,
                    modifier = Modifier.testTag("cast_refresh_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = stringResource(R.string.cd_cast_refresh),
                        tint = MetallicSilver,
                    )
                }
            }

            if (castState is CastAvailabilityState.Error || !playbackState.errorMessage.isNullOrBlank()) {
                val msg = playbackState.errorMessage
                    ?: (castState as? CastAvailabilityState.Error)?.message.orEmpty()
                Surface(
                    color = LogoRed.copy(alpha = 0.16f),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, LogoRed.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ErrorOutline,
                            contentDescription = null,
                            tint = LogoRed,
                            modifier = Modifier.size(20.dp),
                        )
                        Text(
                            text = msg,
                            style = MaterialTheme.typography.bodySmall,
                            color = MetallicSilver,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }

            HorizontalDivider(color = NavyDivider)

            if (devices.isEmpty()) {
                Surface(
                    color = ElevatedGraphiteNavy,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, NavyDivider),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        if (castState !is CastAvailabilityState.Unavailable) {
                            CircularProgressIndicator(
                                color = LogoBlue,
                                strokeWidth = 2.5.dp,
                                modifier = Modifier.size(28.dp),
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.Tv,
                                contentDescription = null,
                                tint = SoftSilver,
                                modifier = Modifier.size(32.dp),
                            )
                        }
                        Text(
                            text = if (castState is CastAvailabilityState.Unavailable) {
                                stringResource(R.string.cast_services_unavailable)
                            } else {
                                stringResource(R.string.cast_no_devices_title)
                            },
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = MetallicSilver,
                            textAlign = TextAlign.Center,
                        )
                        Text(
                            text = stringResource(R.string.cast_no_devices_body),
                            style = MaterialTheme.typography.bodySmall,
                            color = SoftSilver,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    devices.forEach { device ->
                        val isActive = device.isConnected ||
                            (playbackState.isConnected && playbackState.deviceName.equals(device.name, ignoreCase = true))
                        val isConnectingThis = playbackState.isConnecting &&
                            (playbackState.deviceId == device.id || playbackState.deviceName.equals(device.name, ignoreCase = true))

                        Surface(
                            color = if (isActive) ActiveBlueContainer else ElevatedGraphiteNavy,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(
                                width = 1.dp,
                                color = if (isActive) LogoBlue else NavyDivider,
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .clickable(enabled = !isActive) { onSelectDevice(device) }
                                .testTag("cast_device_item_${device.id}"),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Tv,
                                    contentDescription = null,
                                    tint = if (isActive) LogoBlueHighlight else MetallicSilver,
                                    modifier = Modifier.size(26.dp),
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = device.name,
                                        style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
                                        color = MetallicSilver,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    val sub = when {
                                        isActive -> stringResource(R.string.cast_status_connected)
                                        isConnectingThis -> stringResource(R.string.cast_status_connecting)
                                        device.description.isNotBlank() -> device.description
                                        else -> stringResource(R.string.cast_compatible_receiver)
                                    }
                                    Text(
                                        text = sub,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (isActive || isConnectingThis) LogoBlueHighlight else SoftSilver,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                if (isConnectingThis) {
                                    CircularProgressIndicator(
                                        color = LogoBlueHighlight,
                                        strokeWidth = 2.dp,
                                        modifier = Modifier.size(20.dp),
                                    )
                                } else if (isActive) {
                                    Icon(
                                        imageVector = Icons.Rounded.CheckCircle,
                                        contentDescription = stringResource(R.string.cast_status_connected),
                                        tint = LogoBlueHighlight,
                                        modifier = Modifier.size(22.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (playbackState.isConnected || playbackState.isConnecting) {
                Button(
                    onClick = {
                        onDisconnect()
                        onDismiss()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = LogoRed,
                        contentColor = PureCrispWhite,
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("cast_disconnect_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.cast_disconnect_action),
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    )
                }
            }

            Text(
                text = stringResource(R.string.cast_not_all_tvs_note),
                style = MaterialTheme.typography.labelSmall,
                color = SoftSilver,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

/**
 * Full-screen mobile remote control surface shown inside VideoPlayerScreen while casting
 * to a compatible Chromecast / Google Cast-enabled TV.
 */
@Composable
fun CastRemoteControlPanel(
    playbackState: CastPlaybackState,
    fallbackTitle: String,
    fallbackArtworkUrl: String,
    onTogglePlayPause: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onSeekBy: (Long) -> Unit,
    onDisconnect: () -> Unit,
    onOpenDevicePicker: () -> Unit,
    formatTimeMs: (Long) -> String,
    modifier: Modifier = Modifier,
    onVolumeChange: (Float) -> Unit = {},
    onToggleMute: () -> Unit = {},
    onSelectTextTrack: (Long?) -> Unit = {},
    onSelectAudioTrack: (Long) -> Unit = {},
) {
    val displayTitle = playbackState.title.ifBlank { fallbackTitle }
    val displayArtwork = playbackState.artworkUrl.ifBlank { fallbackArtworkUrl }
    val duration = playbackState.durationMs.coerceAtLeast(0L)
    val position = CastSessionHandoffPolicy.clampPositionMs(playbackState.positionMs, duration)
    var showTracksSheet by remember { mutableStateOf(false) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(MidnightNavy, GraphiteNavy, MidnightNavy),
                ),
            )
            .testTag("cast_remote_control_panel"),
    ) {
        Column(
            modifier = Modifier
                .align(Alignment.Center)
                .widthIn(max = 520.dp)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 72.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // Active Cast Status Pill
            Surface(
                color = ActiveBlueContainer,
                shape = CircleShape,
                border = BorderStroke(1.dp, LogoBlue.copy(alpha = 0.65f)),
                modifier = Modifier
                    .clip(CircleShape)
                    .clickable(onClick = onOpenDevicePicker)
                    .testTag("cast_status_pill"),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CastConnected,
                        contentDescription = null,
                        tint = LogoBlueHighlight,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = stringResource(
                            R.string.cast_connected_to,
                            playbackState.deviceName ?: "Cast Device",
                        ),
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = MetallicSilver,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            // Artwork Preview Card
            Surface(
                color = ElevatedGraphiteNavy,
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.dp, NavyDivider),
                shadowElevation = 6.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f),
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    if (displayArtwork.isNotBlank()) {
                        AsyncImage(
                            model = displayArtwork,
                            contentDescription = displayTitle,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                    } else {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Tv,
                                contentDescription = null,
                                tint = LogoBlueHighlight.copy(alpha = 0.65f),
                                modifier = Modifier.size(56.dp),
                            )
                        }
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(
                                        MidnightNavy.copy(alpha = 0.15f),
                                        MidnightNavy.copy(alpha = 0.62f),
                                    ),
                                ),
                            ),
                    )
                    if (playbackState.isBuffering) {
                        CircularProgressIndicator(
                            color = LogoBlue,
                            modifier = Modifier.align(Alignment.Center),
                        )
                    }
                }
            }

            // Title & Subtitle
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = displayTitle,
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = MetallicSilver,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (playbackState.subtitle.isNotBlank()) {
                    Text(
                        text = playbackState.subtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = LogoBlueHighlight,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (!playbackState.errorMessage.isNullOrBlank()) {
                    Text(
                        text = playbackState.errorMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = LogoRed,
                        textAlign = TextAlign.Center,
                    )
                }
            }

            // Progress Scrubber
            Column(modifier = Modifier.fillMaxWidth()) {
                val sliderRange = if (duration > 0L) 0f..duration.toFloat() else 0f..1f
                val sliderValue = if (duration > 0L) position.toFloat() else 0f
                Slider(
                    value = sliderValue,
                    onValueChange = { if (duration > 0L) onSeekTo(it.toLong()) },
                    valueRange = sliderRange,
                    enabled = duration > 0L,
                    colors = SliderDefaults.colors(
                        thumbColor = LogoBlue,
                        activeTrackColor = LogoBlue,
                        inactiveTrackColor = NavyDivider,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("cast_progress_slider"),
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = formatTimeMs(position),
                        style = MaterialTheme.typography.labelSmall,
                        color = MetallicSilver,
                    )
                    Text(
                        text = if (duration > 0L) formatTimeMs(duration) else "--:--",
                        style = MaterialTheme.typography.labelSmall,
                        color = SoftSilver,
                    )
                }
            }

            // Transport Controls
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(24.dp),
            ) {
                IconButton(
                    onClick = { onSeekBy(-CastSessionHandoffPolicy.SEEK_INCREMENT_MS) },
                    modifier = Modifier
                        .size(52.dp)
                        .testTag("cast_rewind_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Replay10,
                        contentDescription = stringResource(R.string.cd_rewind_10),
                        tint = MetallicSilver,
                        modifier = Modifier.size(32.dp),
                    )
                }

                IconButton(
                    onClick = onTogglePlayPause,
                    modifier = Modifier
                        .size(68.dp)
                        .testTag("cast_play_pause_button"),
                ) {
                    Box(
                        modifier = Modifier
                            .size(62.dp)
                            .clip(CircleShape)
                            .background(LogoBlue),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = if (playbackState.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = if (playbackState.isPlaying) {
                                stringResource(R.string.cd_pause)
                            } else {
                                stringResource(R.string.cd_play)
                            },
                            tint = PureCrispWhite,
                            modifier = Modifier.size(36.dp),
                        )
                    }
                }

                IconButton(
                    onClick = { onSeekBy(CastSessionHandoffPolicy.SEEK_INCREMENT_MS) },
                    modifier = Modifier
                        .size(52.dp)
                        .testTag("cast_forward_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Forward10,
                        contentDescription = stringResource(R.string.cd_forward_10),
                        tint = MetallicSilver,
                        modifier = Modifier.size(32.dp),
                    )
                }
            }

            // Volume & Mute Controls
            val volumeSliderDesc = stringResource(R.string.cd_cast_volume_slider)
            Surface(
                color = ElevatedGraphiteNavy,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, NavyDivider),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("cast_volume_row"),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    IconButton(
                        onClick = onToggleMute,
                        modifier = Modifier.testTag("cast_mute_button"),
                    ) {
                        Icon(
                            imageVector = if (playbackState.isMuted || playbackState.volume <= 0.001f) {
                                Icons.AutoMirrored.Rounded.VolumeOff
                            } else {
                                Icons.AutoMirrored.Rounded.VolumeUp
                            },
                            contentDescription = stringResource(
                                if (playbackState.isMuted) R.string.cd_cast_unmute else R.string.cd_cast_mute,
                            ),
                            tint = if (playbackState.isMuted) LogoOrange else MetallicSilver,
                        )
                    }
                    Slider(
                        value = if (playbackState.isMuted) 0f else CastSessionHandoffPolicy.clampVolume(playbackState.volume),
                        onValueChange = { onVolumeChange(it) },
                        valueRange = 0f..1f,
                        colors = SliderDefaults.colors(
                            thumbColor = LogoBlueHighlight,
                            activeTrackColor = LogoBlue,
                            inactiveTrackColor = NavyDivider,
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .semantics { contentDescription = volumeSliderDesc }
                            .testTag("cast_volume_slider"),
                    )
                    Text(
                        text = "${if (playbackState.isMuted) 0 else (CastSessionHandoffPolicy.clampVolume(playbackState.volume) * 100f).toInt()}%",
                        style = MaterialTheme.typography.labelSmall,
                        color = SoftSilver,
                        modifier = Modifier.padding(end = 8.dp),
                    )
                }
            }

            // Subtitles & Audio Tracks Button
            OutlinedButton(
                onClick = { showTracksSheet = true },
                enabled = playbackState.hasSelectableTracks,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(
                    1.dp,
                    if (playbackState.hasSelectableTracks) LogoBlue.copy(alpha = 0.65f) else NavyDivider,
                ),
                colors = ButtonDefaults.outlinedButtonColors(
                    contentColor = MetallicSilver,
                    disabledContentColor = SoftSilver.copy(alpha = 0.55f),
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("cast_tracks_button"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.ClosedCaption,
                    contentDescription = stringResource(R.string.cd_cast_tracks),
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = stringResource(
                        if (playbackState.hasSelectableTracks) R.string.cast_tracks_button else R.string.cast_no_tracks_available,
                    ),
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Medium),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            // Disconnect Action
            OutlinedButton(
                onClick = onDisconnect,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, LogoOrange.copy(alpha = 0.75f)),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = LogoOrange),
                modifier = Modifier
                    .height(48.dp)
                    .testTag("cast_remote_disconnect_button"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.cast_disconnect_action),
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                )
            }

            TextButton(
                onClick = onOpenDevicePicker,
                modifier = Modifier.height(48.dp),
            ) {
                Text(
                    text = stringResource(R.string.cast_switch_device),
                    style = MaterialTheme.typography.labelLarge,
                    color = LogoBlueHighlight,
                )
            }
        }
    }

    if (showTracksSheet) {
        CastTracksPickerSheet(
            textTracks = playbackState.availableTextTracks,
            audioTracks = playbackState.availableAudioTracks,
            activeTextTrackId = playbackState.activeTextTrackId,
            activeAudioTrackId = playbackState.activeAudioTrackId,
            onSelectTextTrack = { trackId ->
                onSelectTextTrack(trackId)
                showTracksSheet = false
            },
            onSelectAudioTrack = { trackId ->
                onSelectAudioTrack(trackId)
                showTracksSheet = false
            },
            onDismiss = { showTracksSheet = false },
        )
    }
}

/**
 * Bottom sheet for switching genuine subtitle/CC and audio tracks reported by the Cast receiver.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CastTracksPickerSheet(
    textTracks: List<CastMediaTrack>,
    audioTracks: List<CastMediaTrack>,
    activeTextTrackId: Long?,
    activeAudioTrackId: Long?,
    onSelectTextTrack: (Long?) -> Unit,
    onSelectAudioTrack: (Long) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = GraphiteNavy,
        contentColor = MetallicSilver,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp)
                .verticalScroll(rememberScrollState())
                .testTag("cast_tracks_picker_sheet"),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = stringResource(R.string.cast_tracks_sheet_title),
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = MetallicSilver,
            )
            HorizontalDivider(color = NavyDivider)

            if (textTracks.isEmpty() && audioTracks.isEmpty()) {
                Text(
                    text = stringResource(R.string.cast_no_tracks_available),
                    style = MaterialTheme.typography.bodySmall,
                    color = SoftSilver,
                    modifier = Modifier.padding(vertical = 12.dp),
                )
            }

            if (textTracks.isNotEmpty()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(Icons.Rounded.ClosedCaption, contentDescription = null, tint = LogoBlueHighlight, modifier = Modifier.size(18.dp))
                    Text(
                        text = stringResource(R.string.cast_subtitles_section),
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = LogoBlueHighlight,
                    )
                }
                CastTrackOptionRow(
                    label = stringResource(R.string.cast_subtitles_off),
                    detail = "",
                    selected = activeTextTrackId == null,
                    onClick = { onSelectTextTrack(null) },
                    testTag = "cast_text_track_off",
                )
                textTracks.forEach { track ->
                    CastTrackOptionRow(
                        label = track.name,
                        detail = track.language.uppercase(),
                        selected = activeTextTrackId == track.id || track.isSelected,
                        onClick = { onSelectTextTrack(track.id) },
                        testTag = "cast_text_track_${track.id}",
                    )
                }
            }

            if (audioTracks.isNotEmpty()) {
                Spacer(Modifier.height(4.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(Icons.Rounded.GraphicEq, contentDescription = null, tint = LogoBlueHighlight, modifier = Modifier.size(18.dp))
                    Text(
                        text = stringResource(R.string.cast_audio_section),
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = LogoBlueHighlight,
                    )
                }
                audioTracks.forEach { track ->
                    CastTrackOptionRow(
                        label = track.name,
                        detail = track.language.uppercase(),
                        selected = activeAudioTrackId == track.id || track.isSelected,
                        onClick = { onSelectAudioTrack(track.id) },
                        testTag = "cast_audio_track_${track.id}",
                    )
                }
            }
        }
    }
}

@Composable
private fun CastTrackOptionRow(
    label: String,
    detail: String,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String,
) {
    Surface(
        color = if (selected) ActiveBlueContainer else ElevatedGraphiteNavy,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, if (selected) LogoBlue else NavyDivider),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .testTag(testTag),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                    color = MetallicSilver,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (detail.isNotBlank() && !label.equals(detail, ignoreCase = true)) {
                    Text(
                        text = detail,
                        style = MaterialTheme.typography.labelSmall,
                        color = SoftSilver,
                    )
                }
            }
            if (selected) {
                Icon(
                    imageVector = Icons.Rounded.CheckCircle,
                    contentDescription = stringResource(R.string.cast_status_connected),
                    tint = LogoBlueHighlight,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}

/**
 * Persistent mobile Cast mini-controller bar displayed while browsing outside VideoPlayerScreen.
 */
@Composable
fun CastMiniControllerBar(
    playbackState: CastPlaybackState,
    onOpenRemote: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onDisconnect: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val openRemoteDesc = stringResource(R.string.cd_cast_mini_open)
    val duration = playbackState.durationMs.coerceAtLeast(0L)
    val progress = if (duration > 0L) {
        (playbackState.positionMs.coerceIn(0L, duration).toFloat() / duration.toFloat())
    } else {
        0f
    }

    Surface(
        color = ElevatedGraphiteNavy,
        shape = RoundedCornerShape(0.dp),
        border = BorderStroke(0.75.dp, NavyDivider),
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onOpenRemote)
            .semantics { contentDescription = openRemoteDesc }
            .testTag("cast_mini_controller_bar"),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            if (playbackState.isBuffering || playbackState.isConnecting) {
                LinearProgressIndicator(
                    color = LogoBlueHighlight,
                    trackColor = NavyDivider,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(2.5.dp),
                )
            } else {
                LinearProgressIndicator(
                    progress = { progress },
                    color = LogoBlue,
                    trackColor = NavyDivider,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(2.5.dp),
                )
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(width = 64.dp, height = 40.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(GraphiteNavy),
                    contentAlignment = Alignment.Center,
                ) {
                    if (playbackState.artworkUrl.isNotBlank()) {
                        AsyncImage(
                            model = playbackState.artworkUrl,
                            contentDescription = playbackState.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.CastConnected,
                            contentDescription = null,
                            tint = LogoBlueHighlight,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(1.dp),
                ) {
                    Text(
                        text = playbackState.title.ifBlank { stringResource(R.string.cast_picker_title) },
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MetallicSilver,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = if (playbackState.isConnecting) {
                            stringResource(R.string.cast_connecting_to, playbackState.deviceName ?: "Cast Device")
                        } else {
                            stringResource(R.string.cast_connected_to, playbackState.deviceName ?: "Cast Device")
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = LogoBlueHighlight,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                IconButton(
                    onClick = onTogglePlayPause,
                    modifier = Modifier.testTag("cast_mini_play_pause_button"),
                ) {
                    Icon(
                        imageVector = if (playbackState.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = stringResource(
                            if (playbackState.isPlaying) R.string.cd_pause else R.string.cd_play,
                        ),
                        tint = PureCrispWhite,
                    )
                }
                IconButton(
                    onClick = onDisconnect,
                    modifier = Modifier.testTag("cast_mini_disconnect_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.cd_cast_mini_disconnect),
                        tint = SoftSilver,
                    )
                }
            }
        }
    }
}
