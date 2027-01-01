package com.example.ui.tv.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ClosedCaption
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.HistoryToggleOff
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.model.SmartPersonalizationPolicy
import com.example.ui.theme.GraphiteNavy
import com.example.ui.theme.LogoBlue
import com.example.ui.theme.LogoBlueHighlight
import com.example.ui.theme.MetallicSilver
import com.example.ui.theme.NavyDivider
import com.example.ui.theme.SoftSilver
import com.example.ui.tv.tvFocusHighlight
import com.example.ui.viewmodel.ProfileUiState

/**
 * D-pad focus-safe Smart Personalization section for Android TV Profile Settings.
 * Keeps strictly one unified profile (DEFAULT_PROFILE_ID) with zero PIN or Kids mode.
 */
@Composable
internal fun TvPersonalizationSettingsSection(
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
    var confirmResetAll by remember { mutableStateOf(false) }
    val prefs = state.personalization
    val systemDefaultLabel = stringResource(R.string.personalization_lang_system_default)
    val summaryText = state.tasteSummary.ifBlank {
        SmartPersonalizationPolicy.buildTasteSummary(
            prefs = prefs,
            watchHistoryCount = state.watchHistory.size,
            myListCount = state.myListCount,
        )
    }

    val languageOptions = remember(state.availableLanguages, systemDefaultLabel) {
        listOf("" to systemDefaultLabel) + state.availableLanguages.map { it to it }
    }

    Surface(
        color = GraphiteNavy,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, NavyDivider),
        modifier = modifier
            .fillMaxWidth()
            .testTag("tv_personalization_section"),
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = null,
                    tint = LogoBlueHighlight,
                    modifier = Modifier.size(22.dp),
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.personalization_section_title),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MetallicSilver,
                    )
                    Text(
                        text = summaryText,
                        style = MaterialTheme.typography.bodySmall,
                        color = LogoBlueHighlight,
                        modifier = Modifier.testTag("tv_personalization_taste_summary"),
                    )
                }
            }

            // Toggle
            Surface(
                color = GraphiteNavy,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, NavyDivider),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .tvFocusHighlight(
                        shape = RoundedCornerShape(14.dp),
                        focusedScale = 1.02f,
                        customFocusedColor = LogoBlueHighlight,
                    )
                    .clickable { onTogglePersonalization(!prefs.personalizationEnabled) }
                    .testTag("tv_personalization_enabled_toggle"),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                        Text(
                            text = stringResource(R.string.personalization_toggle_title),
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = MetallicSilver,
                        )
                        Text(
                            text = stringResource(R.string.personalization_toggle_subtitle),
                            style = MaterialTheme.typography.bodySmall,
                            color = SoftSilver,
                        )
                    }
                    Switch(
                        checked = prefs.personalizationEnabled,
                        onCheckedChange = null,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = MetallicSilver,
                            checkedTrackColor = LogoBlue,
                        ),
                    )
                }
            }

            // Genres
            Text(
                text = stringResource(R.string.personalization_genres_label),
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                color = MetallicSilver,
            )
            if (state.availableGenres.isEmpty()) {
                Text(
                    text = stringResource(R.string.personalization_empty_facets),
                    style = MaterialTheme.typography.bodySmall,
                    color = SoftSilver,
                )
            } else {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(vertical = 2.dp),
                ) {
                    items(state.availableGenres, key = { "tv_pref_genre_$it" }) { genre ->
                        val selected = prefs.preferredGenres.any { it.equals(genre, ignoreCase = true) }
                        val tagKey = genre.lowercase().replace(Regex("[^a-z0-9]+"), "_")
                        TvFilterPill(
                            label = genre,
                            selected = selected,
                            onClick = { if (prefs.personalizationEnabled) onTogglePreferredGenre(genre) },
                            testTag = "tv_personalization_genre_$tagKey",
                        )
                    }
                }
            }

            // Languages
            Text(
                text = stringResource(R.string.personalization_languages_label),
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                color = MetallicSilver,
            )
            if (state.availableLanguages.isEmpty()) {
                Text(
                    text = stringResource(R.string.personalization_empty_facets),
                    style = MaterialTheme.typography.bodySmall,
                    color = SoftSilver,
                )
            } else {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(vertical = 2.dp),
                ) {
                    items(state.availableLanguages, key = { "tv_pref_lang_$it" }) { lang ->
                        val selected = prefs.preferredLanguages.any { it.equals(lang, ignoreCase = true) }
                        val tagKey = lang.lowercase().replace(Regex("[^a-z0-9]+"), "_")
                        TvFilterPill(
                            label = lang,
                            selected = selected,
                            onClick = { if (prefs.personalizationEnabled) onTogglePreferredLanguage(lang) },
                            testTag = "tv_personalization_lang_$tagKey",
                        )
                    }
                }
            }

            // D-pad Cycler chips for Audio, Subtitle, Speed
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = PaddingValues(vertical = 2.dp),
                modifier = Modifier.testTag("tv_personalization_cyclers_row"),
            ) {
                item(key = "tv_audio_cycle") {
                    val audioLabel = languageOptions.firstOrNull {
                        it.first.equals(prefs.preferredAudioLanguage, ignoreCase = true)
                    }?.second ?: prefs.preferredAudioLanguage.ifBlank { systemDefaultLabel }
                    TvActionChip(
                        label = "Audio: $audioLabel",
                        icon = Icons.Rounded.GraphicEq,
                        onClick = {
                            val idx = languageOptions.indexOfFirst {
                                it.first.equals(prefs.preferredAudioLanguage, ignoreCase = true)
                            }.coerceAtLeast(0)
                            val next = languageOptions[(idx + 1) % languageOptions.size]
                            onSelectAudioLanguage(next.first)
                        },
                        testTag = "tv_personalization_audio_cycle",
                    )
                }

                item(key = "tv_subtitle_cycle") {
                    val subLabel = languageOptions.firstOrNull {
                        it.first.equals(prefs.preferredSubtitleLanguage, ignoreCase = true)
                    }?.second ?: prefs.preferredSubtitleLanguage.ifBlank { systemDefaultLabel }
                    TvActionChip(
                        label = "Subtitles: $subLabel",
                        icon = Icons.Rounded.ClosedCaption,
                        onClick = {
                            val idx = languageOptions.indexOfFirst {
                                it.first.equals(prefs.preferredSubtitleLanguage, ignoreCase = true)
                            }.coerceAtLeast(0)
                            val next = languageOptions[(idx + 1) % languageOptions.size]
                            onSelectSubtitleLanguage(next.first)
                        },
                        testTag = "tv_personalization_subtitle_cycle",
                    )
                }

                item(key = "tv_speed_cycle") {
                    val speeds = SmartPersonalizationPolicy.SUPPORTED_PLAYBACK_SPEEDS
                    val currentSpeed = SmartPersonalizationPolicy.normalizePlaybackSpeed(prefs.defaultPlaybackSpeed)
                    TvActionChip(
                        label = "Speed: ${SmartPersonalizationPolicy.formatPlaybackSpeed(currentSpeed)}",
                        icon = Icons.Rounded.Speed,
                        onClick = {
                            val idx = speeds.indexOf(currentSpeed).coerceAtLeast(0)
                            val next = speeds[(idx + 1) % speeds.size]
                            onSelectDefaultPlaybackSpeed(next)
                        },
                        testTag = "tv_personalization_speed_cycle",
                    )
                }
            }

            // Reset & Clear actions
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = PaddingValues(vertical = 2.dp),
                modifier = Modifier.testTag("tv_personalization_actions_row"),
            ) {
                item(key = "tv_clear_searches") {
                    TvActionChip(
                        label = stringResource(R.string.personalization_clear_searches),
                        icon = Icons.Rounded.SearchOff,
                        onClick = onClearRecentSearches,
                        testTag = "tv_personalization_clear_searches_button",
                    )
                }
                item(key = "tv_reset_taste") {
                    TvActionChip(
                        label = stringResource(R.string.personalization_reset_taste),
                        icon = Icons.Rounded.HistoryToggleOff,
                        onClick = onResetTastePreferences,
                        testTag = "tv_personalization_reset_taste_button",
                    )
                }
                item(key = "tv_reset_all") {
                    TvActionChip(
                        label = stringResource(R.string.personalization_reset_all),
                        icon = Icons.Rounded.RestartAlt,
                        onClick = { confirmResetAll = true },
                        testTag = "tv_personalization_reset_all_button",
                    )
                }
            }
        }
    }

    if (confirmResetAll) {
        TvConfirmDialog(
            title = stringResource(R.string.personalization_reset_all_confirm_title),
            message = stringResource(R.string.personalization_reset_all_confirm_body),
            confirmLabel = stringResource(R.string.personalization_reset_confirm_action),
            onConfirm = {
                confirmResetAll = false
                onResetAllPersonalization()
            },
            onDismiss = { confirmResetAll = false },
        )
    }
}
