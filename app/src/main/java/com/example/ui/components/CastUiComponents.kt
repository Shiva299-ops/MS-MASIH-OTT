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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Cast
import androidx.compose.material.icons.rounded.CastConnected
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Forward10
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.domain.model.CastAvailabilityState
import com.example.domain.model.CastDeviceInfo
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
) {
    val displayTitle = playbackState.title.ifBlank { fallbackTitle }
    val displayArtwork = playbackState.artworkUrl.ifBlank { fallbackArtworkUrl }
    val duration = playbackState.durationMs.coerceAtLeast(0L)
    val position = CastSessionHandoffPolicy.clampPositionMs(playbackState.positionMs, duration)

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
                .padding(horizontal = 24.dp, vertical = 72.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(18.dp),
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
}
