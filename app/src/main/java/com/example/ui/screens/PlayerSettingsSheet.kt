package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Audiotrack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ClosedCaption
import androidx.compose.material.icons.rounded.HighQuality
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.domain.model.AbrRuntimeSnapshot
import com.example.ui.theme.CardNavy
import com.example.ui.theme.DeepNavy
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.LightBlue
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SlateDivider
import com.example.ui.theme.SoftBlueGray
import com.example.ui.tv.tvFocusHighlight

internal val PlaybackSpeedPresets = listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 2.0f)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun PlayerSettingsBottomSheet(
    currentSpeed: Float,
    qualityOptions: List<TrackOption>,
    audioOptions: List<TrackOption>,
    subtitleOptions: List<TrackOption>,
    subtitlesEnabled: Boolean,
    autoplayNextEpisode: Boolean,
    isSeriesContent: Boolean,
    isPreviewMode: Boolean,
    onSelectSpeed: (Float) -> Unit,
    onSelectQuality: (TrackOption) -> Unit,
    onSelectAudio: (TrackOption) -> Unit,
    onToggleSubtitles: (Boolean) -> Unit,
    onSelectSubtitle: (TrackOption) -> Unit,
    onToggleAutoplayNext: (Boolean) -> Unit,
    onDismiss: () -> Unit,
    abrSnapshot: AbrRuntimeSnapshot? = null,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = DeepNavy,
        contentColor = PureWhite,
        dragHandle = {
            Surface(
                modifier = Modifier
                    .padding(vertical = 12.dp)
                    .size(width = 40.dp, height = 4.dp),
                shape = RoundedCornerShape(2.dp),
                color = SlateDivider,
            ) {}
        },
        modifier = Modifier.testTag("player_settings_sheet"),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(
                text = "Playback Settings",
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                color = PureWhite,
            )

            // Playback Speed
            SheetSectionTitle(icon = Icons.Rounded.Speed, title = "Playback Speed")
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                PlaybackSpeedPresets.forEach { speed ->
                    val selected = kotlin.math.abs(currentSpeed - speed) < 0.01f
                    val label = if (speed == 1.0f) "1x" else "${speed}x".replace(".0x", "x")
                    FilterChip(
                        selected = selected,
                        onClick = { onSelectSpeed(speed) },
                        label = {
                            Text(
                                text = label,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            )
                        },
                        modifier = Modifier
                            .height(48.dp)
                            .tvFocusHighlight(shape = RoundedCornerShape(10.dp), focusedScale = 1.05f)
                            .testTag("speed_chip_${label}"),
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = ElectricBlue,
                            selectedLabelColor = PureWhite,
                            containerColor = CardNavy,
                            labelColor = SoftBlueGray,
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = selected,
                            borderColor = SlateDivider,
                            selectedBorderColor = LightBlue,
                        ),
                    )
                }
            }

            HorizontalDivider(color = SlateDivider)

            // Video Quality (Adaptive Bitrate Streaming)
            SheetSectionTitle(icon = Icons.Rounded.HighQuality, title = "Video Quality")
            if (abrSnapshot != null && !isPreviewMode) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = CardNavy,
                    border = BorderStroke(0.75.dp, SlateDivider),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("abr_status_card"),
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = abrSnapshot.streamFormat.label,
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = LightBlue,
                            )
                            Text(
                                text = abrSnapshot.compactStatusBadge,
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = PureWhite,
                            )
                        }
                        Text(
                            text = abrSnapshot.bandwidthLabel,
                            style = MaterialTheme.typography.bodySmall,
                            color = SoftBlueGray,
                        )
                    }
                }
            }
            when {
                isPreviewMode -> SheetInfoNote(
                    "Local preview mode has no live stream. Adaptive quality options appear automatically for real HLS/DASH streams.",
                )
                abrSnapshot?.isOfflinePlayback == true -> SheetInfoNote(
                    "Offline downloaded video plays its saved local quality without network-based switching.",
                )
                qualityOptions.size <= 1 -> SheetInfoNote(
                    "Fixed quality — this media source provides a single video rendition.",
                )
                else -> Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    qualityOptions.forEach { option ->
                        SheetSelectableRow(
                            label = option.label,
                            subtitle = option.subtitle,
                            selected = option.selected,
                            testTag = "quality_option_${option.prefId}",
                            onClick = { onSelectQuality(option) },
                        )
                    }
                }
            }

            HorizontalDivider(color = SlateDivider)

            // Audio Language
            SheetSectionTitle(icon = Icons.Rounded.Audiotrack, title = "Audio Language")
            if (isPreviewMode || audioOptions.size <= 1) {
                SheetInfoNote(
                    if (audioOptions.size == 1) {
                        "Active track: ${audioOptions.first().label} (no alternate audio tracks in source)."
                    } else {
                        "Multiple audio tracks appear automatically when supported by the media source."
                    },
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    audioOptions.forEach { option ->
                        SheetSelectableRow(
                            label = option.label,
                            selected = option.selected,
                            onClick = { onSelectAudio(option) },
                        )
                    }
                }
            }

            HorizontalDivider(color = SlateDivider)

            // Subtitles & Subtitle Sync Note
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                SheetSectionTitle(icon = Icons.Rounded.ClosedCaption, title = "Subtitles")
                Switch(
                    checked = subtitlesEnabled && subtitleOptions.size > 1,
                    onCheckedChange = onToggleSubtitles,
                    enabled = subtitleOptions.size > 1,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = PureWhite,
                        checkedTrackColor = ElectricBlue,
                        uncheckedTrackColor = CardNavy,
                    ),
                    modifier = Modifier.testTag("subtitles_toggle"),
                )
            }
            if (isPreviewMode || subtitleOptions.size <= 1) {
                SheetInfoNote("No embedded or external subtitle tracks are attached to this source.")
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    subtitleOptions.forEach { option ->
                        SheetSelectableRow(
                            label = option.label,
                            selected = option.selected,
                            onClick = { onSelectSubtitle(option) },
                        )
                    }
                }
            }
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = CardNavy,
                border = BorderStroke(0.75.dp, SlateDivider),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Sync,
                        contentDescription = null,
                        tint = LightBlue,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = "Subtitle Sync: Cue timing follows the source WebVTT/SRT timestamps. Manual offset requires a custom renderer extension.",
                        style = MaterialTheme.typography.bodySmall,
                        color = SoftBlueGray,
                    )
                }
            }

            if (isSeriesContent) {
                HorizontalDivider(color = SlateDivider)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.SkipNext,
                            contentDescription = null,
                            tint = LightBlue,
                            modifier = Modifier.size(20.dp),
                        )
                        Column {
                            Text(
                                text = "Auto Play Next Episode",
                                style = MaterialTheme.typography.titleSmall,
                                color = PureWhite,
                            )
                            Text(
                                text = "5-second countdown when an episode ends",
                                style = MaterialTheme.typography.bodySmall,
                                color = SoftBlueGray,
                            )
                        }
                    }
                    Switch(
                        checked = autoplayNextEpisode,
                        onCheckedChange = onToggleAutoplayNext,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = PureWhite,
                            checkedTrackColor = ElectricBlue,
                            uncheckedTrackColor = CardNavy,
                        ),
                        modifier = Modifier.testTag("autoplay_next_toggle"),
                    )
                }
            }

            Spacer(Modifier.height(4.dp))
        }
    }
}

@Composable
private fun SheetSectionTitle(icon: ImageVector, title: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(imageVector = icon, contentDescription = null, tint = LightBlue, modifier = Modifier.size(20.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
            color = PureWhite,
        )
    }
}

@Composable
private fun SheetInfoNote(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall,
        color = SoftBlueGray,
    )
}

@Composable
private fun SheetSelectableRow(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    subtitle: String? = null,
    testTag: String? = null,
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
            .tvFocusHighlight(shape = RoundedCornerShape(10.dp), focusedScale = 1.02f)
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(10.dp),
        color = if (selected) ElectricBlue.copy(alpha = 0.16f) else CardNavy,
        border = BorderStroke(0.75.dp, if (selected) LightBlue else SlateDivider),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                    ),
                    color = if (selected) PureWhite else SoftBlueGray,
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = SoftBlueGray,
                    )
                }
            }
            if (selected) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = "Selected",
                    tint = LightBlue,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}
