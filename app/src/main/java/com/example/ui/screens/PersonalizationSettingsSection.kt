package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ClosedCaption
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.HistoryToggleOff
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.model.SmartPersonalizationPolicy
import com.example.ui.components.SectionHeader
import com.example.ui.theme.LightBlue
import com.example.ui.tv.tvFocusHighlight
import com.example.ui.viewmodel.ProfileUiState

/**
 * Single-profile Smart Personalization card for Mobile ProfileSettingsScreen.
 * All selections stay local in DataStore; My List and Downloads are preserved on full reset.
 */
@Composable
fun MobilePersonalizationSettingsSection(
    state: ProfileUiState,
    onTogglePersonalization: (Boolean) -> Unit,
    onTogglePreferredGenre: (String) -> Unit,
    onTogglePreferredLanguage: (String) -> Unit,
    onSelectAudioLanguage: (String) -> Unit,
    onSelectSubtitleLanguage: (String) -> Unit,
    onSelectDefaultPlaybackSpeed: (Float) -> Unit,
    onClearRecentSearches: () -> Unit,
    onResetTastePreferences: () -> Unit,
    onResetAllPersonalization: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var showResetAllConfirm by remember { mutableStateOf(false) }
    val prefs = state.personalization
    val systemDefaultLabel = stringResource(R.string.personalization_lang_system_default)
    val summaryText = state.tasteSummary.ifBlank {
        SmartPersonalizationPolicy.buildTasteSummary(
            prefs = prefs,
            watchHistoryCount = state.watchHistory.size,
            myListCount = state.myListCount,
        )
    }

    Column(
        modifier = modifier.testTag("personalization_settings_section"),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        SectionHeader(title = stringResource(R.string.personalization_section_title))
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
            border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outline),
        ) {
            Column(modifier = Modifier.padding(vertical = 8.dp)) {
                // Enable / Disable Toggle
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(22.dp),
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.personalization_toggle_title),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = stringResource(R.string.personalization_toggle_subtitle),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(
                        checked = prefs.personalizationEnabled,
                        onCheckedChange = onTogglePersonalization,
                        modifier = Modifier.testTag("personalization_enabled_switch"),
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                            checkedTrackColor = MaterialTheme.colorScheme.primary,
                        ),
                    )
                }

                // Factual Taste Summary
                Text(
                    text = summaryText,
                    style = MaterialTheme.typography.labelSmall,
                    color = LightBlue,
                    modifier = Modifier
                        .padding(horizontal = 16.dp, vertical = 2.dp)
                        .testTag("personalization_taste_summary"),
                )

                SectionDivider()

                // Preferred Genres
                Text(
                    text = stringResource(R.string.personalization_genres_label),
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 4.dp),
                )
                if (state.availableGenres.isEmpty()) {
                    Text(
                        text = stringResource(R.string.personalization_empty_facets),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                    )
                } else {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 2.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.testTag("personalization_genres_row"),
                    ) {
                        items(state.availableGenres, key = { "pref_genre_$it" }) { genre ->
                            val selected = prefs.preferredGenres.any { it.equals(genre, ignoreCase = true) }
                            val tagKey = genre.lowercase().replace(Regex("[^a-z0-9]+"), "_")
                            FilterChip(
                                selected = selected,
                                onClick = { onTogglePreferredGenre(genre) },
                                enabled = prefs.personalizationEnabled,
                                label = { Text(genre) },
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("personalization_genre_$tagKey"),
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                ),
                            )
                        }
                    }
                }

                // Preferred Content Languages
                Text(
                    text = stringResource(R.string.personalization_languages_label),
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 4.dp),
                )
                if (state.availableLanguages.isEmpty()) {
                    Text(
                        text = stringResource(R.string.personalization_empty_facets),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                    )
                } else {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 2.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.testTag("personalization_languages_row"),
                    ) {
                        items(state.availableLanguages, key = { "pref_lang_$it" }) { lang ->
                            val selected = prefs.preferredLanguages.any { it.equals(lang, ignoreCase = true) }
                            val tagKey = lang.lowercase().replace(Regex("[^a-z0-9]+"), "_")
                            FilterChip(
                                selected = selected,
                                onClick = { onTogglePreferredLanguage(lang) },
                                enabled = prefs.personalizationEnabled,
                                label = { Text(lang) },
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("personalization_lang_$tagKey"),
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                ),
                            )
                        }
                    }
                }

                SectionDivider()

                // Personal Playback Preferences
                val audioOptions = listOf("" to systemDefaultLabel) + state.availableLanguages.map { it to it }
                PreferenceChipRow(
                    icon = Icons.Rounded.GraphicEq,
                    label = stringResource(R.string.personalization_audio_lang_label),
                    options = audioOptions,
                    selectedValue = prefs.preferredAudioLanguage,
                    onSelect = onSelectAudioLanguage,
                    tagPrefix = "personalization_audio_",
                )
                PreferenceChipRow(
                    icon = Icons.Rounded.ClosedCaption,
                    label = stringResource(R.string.personalization_subtitle_lang_label),
                    options = audioOptions,
                    selectedValue = prefs.preferredSubtitleLanguage,
                    onSelect = onSelectSubtitleLanguage,
                    tagPrefix = "personalization_subtitle_",
                )

                Row(
                    modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Speed,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = stringResource(R.string.personalization_playback_speed_label),
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.testTag("personalization_speed_row"),
                ) {
                    items(SmartPersonalizationPolicy.SUPPORTED_PLAYBACK_SPEEDS, key = { "speed_$it" }) { speed ->
                        val isSelected = SmartPersonalizationPolicy.normalizePlaybackSpeed(prefs.defaultPlaybackSpeed) == speed
                        val label = SmartPersonalizationPolicy.formatPlaybackSpeed(speed)
                        FilterChip(
                            selected = isSelected,
                            onClick = { onSelectDefaultPlaybackSpeed(speed) },
                            label = { Text(label) },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("personalization_speed_${speed.toString().replace(".", "_")}"),
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            ),
                        )
                    }
                }

                SectionDivider()

                // Reset & Clear Controls
                PersonalizationActionRow(
                    title = stringResource(R.string.personalization_clear_searches),
                    subtitle = if (state.recentSearchCount > 0) {
                        "${state.recentSearchCount} saved search${if (state.recentSearchCount == 1) "" else "es"} on this device"
                    } else {
                        "No recent searches saved"
                    },
                    icon = Icons.Rounded.SearchOff,
                    onClick = onClearRecentSearches,
                    testTag = "personalization_clear_searches_button",
                )
                SectionDivider()
                PersonalizationActionRow(
                    title = stringResource(R.string.personalization_reset_taste),
                    subtitle = "Clear preferred genres, languages, and playback defaults",
                    icon = Icons.Rounded.HistoryToggleOff,
                    onClick = onResetTastePreferences,
                    testTag = "personalization_reset_taste_button",
                )
                SectionDivider()
                PersonalizationActionRow(
                    title = stringResource(R.string.personalization_reset_all),
                    subtitle = "Keep My List & Downloads; clear history, searches, and preferences",
                    icon = Icons.Rounded.RestartAlt,
                    onClick = { showResetAllConfirm = true },
                    testTag = "personalization_reset_all_button",
                    isDestructive = true,
                )
            }
        }
    }

    if (showResetAllConfirm) {
        AlertDialog(
            onDismissRequest = { showResetAllConfirm = false },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            title = {
                Text(
                    text = stringResource(R.string.personalization_reset_all_confirm_title),
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.Bold,
                )
            },
            text = {
                Text(
                    text = stringResource(R.string.personalization_reset_all_confirm_body),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showResetAllConfirm = false
                        onResetAllPersonalization()
                    },
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("personalization_reset_all_confirm_button"),
                ) {
                    Text(
                        text = stringResource(R.string.personalization_reset_confirm_action),
                        color = MaterialTheme.colorScheme.error,
                        fontWeight = FontWeight.Bold,
                    )
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showResetAllConfirm = false },
                    modifier = Modifier.height(48.dp),
                ) {
                    Text("Cancel", color = MaterialTheme.colorScheme.primary)
                }
            },
        )
    }
}

@Composable
private fun PreferenceChipRow(
    icon: ImageVector,
    label: String,
    options: List<Pair<String, String>>,
    selectedValue: String,
    onSelect: (String) -> Unit,
    tagPrefix: String,
) {
    Row(
        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(18.dp),
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
    LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(options, key = { "${tagPrefix}_${it.first.ifBlank { "default" }}" }) { (value, title) ->
            val selected = selectedValue.equals(value, ignoreCase = true) ||
                (value.isBlank() && selectedValue.isBlank())
            val tagKey = value.ifBlank { "default" }.lowercase().replace(Regex("[^a-z0-9]+"), "_")
            FilterChip(
                selected = selected,
                onClick = { onSelect(value) },
                label = { Text(title) },
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("${tagPrefix}$tagKey"),
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                    selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                ),
            )
        }
    }
}

@Composable
private fun PersonalizationActionRow(
    title: String,
    subtitle: String,
    icon: ImageVector,
    onClick: () -> Unit,
    testTag: String,
    isDestructive: Boolean = false,
) {
    val accent = if (isDestructive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .tvFocusHighlight(shape = RoundedCornerShape(10.dp), focusedScale = 1.015f)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(22.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = if (isDestructive) accent else MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Icon(
            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun SectionDivider() {
    HorizontalDivider(
        thickness = 0.75.dp,
        color = MaterialTheme.colorScheme.outline.copy(alpha = 0.65f),
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
    )
}
