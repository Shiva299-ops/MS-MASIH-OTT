package com.example.ui.tv.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.model.CatalogItem
import com.example.domain.model.MediaTypeFilter
import com.example.domain.model.UserProfile
import com.example.ui.components.ProfileAvatarBadge
import com.example.ui.theme.ElevatedGraphiteNavy
import com.example.ui.theme.GraphiteNavy
import com.example.ui.theme.LogoBlue
import com.example.ui.theme.LogoBlueHighlight
import com.example.ui.theme.MetallicSilver
import com.example.ui.theme.NavyDivider
import com.example.ui.theme.SoftSilver
import com.example.ui.tv.tvFocusHighlight
import com.example.ui.viewmodel.SearchUiState

/**
 * Remote-friendly Android TV / Google TV Search Screen reusing shared SearchUiState.
 */
@Composable
fun TvSearchScreen(
    uiState: SearchUiState,
    onQueryChange: (String) -> Unit,
    onSubmitSearch: (String) -> Unit,
    onSelectMediaType: (MediaTypeFilter) -> Unit,
    onClearFilters: () -> Unit,
    onOpenDetail: (CatalogItem) -> Unit,
    modifier: Modifier = Modifier,
    onRemoveRecentSearch: (String) -> Unit = {},
    onClearRecentSearches: () -> Unit = {},
    onSelectLanguage: (String?) -> Unit = {},
    onSelectGenre: (String?) -> Unit = {},
    onSelectReleaseYear: (Int?) -> Unit = {},
    onSelectContentRating: (String?) -> Unit = {},
    onLoadMore: () -> Unit = {},
) {
    var filtersExpanded by remember { mutableStateOf(false) }
    val hasFacetOptions = uiState.facets.languages.isNotEmpty() ||
        uiState.facets.genres.isNotEmpty() ||
        uiState.facets.releaseYears.isNotEmpty() ||
        uiState.facets.contentRatings.isNotEmpty()
    val activeFacetCount = listOfNotNull(
        uiState.filters.language,
        uiState.filters.genre,
        uiState.filters.releaseYear,
        uiState.filters.contentRating,
    ).size

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp, vertical = 14.dp)
            .testTag("tv_search_screen"),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(
            text = stringResource(R.string.tv_nav_search),
            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
            color = MetallicSilver,
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OutlinedTextField(
                value = uiState.query,
                onValueChange = onQueryChange,
                placeholder = { Text(stringResource(R.string.tv_search_placeholder), color = SoftSilver) },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = LogoBlueHighlight) },
                trailingIcon = {
                    if (uiState.query.isNotBlank()) {
                        IconButton(onClick = { onQueryChange("") }) {
                            Icon(Icons.Rounded.Clear, contentDescription = "Clear search", tint = MetallicSilver)
                        }
                    }
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { onSubmitSearch(uiState.query) }),
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = ElevatedGraphiteNavy,
                    unfocusedContainerColor = GraphiteNavy,
                    focusedBorderColor = LogoBlue,
                    unfocusedBorderColor = NavyDivider,
                    focusedTextColor = MetallicSilver,
                    unfocusedTextColor = MetallicSilver,
                ),
                modifier = Modifier
                    .weight(1f)
                    .tvFocusHighlight(shape = RoundedCornerShape(14.dp), focusedScale = 1.01f)
                    .testTag("tv_search_input"),
            )
            if (uiState.filters.hasAnyFilterOrQuery) {
                TvFilterPill(
                    label = stringResource(R.string.action_clear_filters),
                    selected = false,
                    onClick = onClearFilters,
                    testTag = "tv_search_clear_filters",
                )
            }
        }

        // Media type filters + expandable facet filters toggle
        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            items(MediaTypeFilter.entries) { filter ->
                TvFilterPill(
                    label = filter.label,
                    selected = uiState.filters.mediaType == filter,
                    onClick = { onSelectMediaType(filter) },
                    testTag = "tv_search_filter_${filter.name.lowercase()}",
                )
            }
            if (hasFacetOptions) {
                item {
                    val toggleLabel = if (activeFacetCount > 0) "Filters ($activeFacetCount)" else "Filters"
                    TvFilterPill(
                        label = toggleLabel,
                        selected = filtersExpanded || activeFacetCount > 0,
                        onClick = { filtersExpanded = !filtersExpanded },
                        testTag = "tv_search_filters_toggle",
                    )
                }
            }
        }

        if (filtersExpanded && hasFacetOptions) {
            Surface(
                color = GraphiteNavy,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, NavyDivider),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("tv_search_facets_panel"),
            ) {
                Column(
                    modifier = Modifier.padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (uiState.facets.languages.isNotEmpty() || uiState.facets.genres.isNotEmpty()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            if (uiState.facets.languages.isNotEmpty()) {
                                TvFacetFilterRow(
                                    label = "Language",
                                    values = uiState.facets.languages,
                                    selectedValue = uiState.filters.language,
                                    onSelect = onSelectLanguage,
                                    tagPrefix = "tv_search_lang",
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            if (uiState.facets.genres.isNotEmpty()) {
                                TvFacetFilterRow(
                                    label = "Genre",
                                    values = uiState.facets.genres,
                                    selectedValue = uiState.filters.genre,
                                    onSelect = onSelectGenre,
                                    tagPrefix = "tv_search_genre",
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }
                    if (uiState.facets.releaseYears.isNotEmpty() || uiState.facets.contentRatings.isNotEmpty()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            if (uiState.facets.releaseYears.isNotEmpty()) {
                                val yearLabels = uiState.facets.releaseYears.map { it.toString() }
                                TvFacetFilterRow(
                                    label = "Year",
                                    values = yearLabels,
                                    selectedValue = uiState.filters.releaseYear?.toString(),
                                    onSelect = { chosen -> onSelectReleaseYear(chosen?.toIntOrNull()) },
                                    tagPrefix = "tv_search_year",
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            if (uiState.facets.contentRatings.isNotEmpty()) {
                                TvFacetFilterRow(
                                    label = "Rating",
                                    values = uiState.facets.contentRatings,
                                    selectedValue = uiState.filters.contentRating,
                                    onSelect = onSelectContentRating,
                                    tagPrefix = "tv_search_rating",
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }
                }
            }
        }

        // Recent searches (with individual remove & clear history) or live suggestions
        if (uiState.query.isBlank() && uiState.recentSearches.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "Recent Searches",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = SoftSilver,
                    )
                    TvFilterPill(
                        label = "Clear History",
                        selected = false,
                        onClick = onClearRecentSearches,
                        testTag = "tv_search_clear_history",
                    )
                }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(uiState.recentSearches.take(8), key = { "recent_$it" }) { chip ->
                        val safeKey = chip.lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_')
                        Surface(
                            color = ElevatedGraphiteNavy,
                            shape = CircleShape,
                            border = BorderStroke(1.dp, NavyDivider),
                            modifier = Modifier.height(48.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(start = 12.dp, end = 2.dp),
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .height(48.dp)
                                        .clip(CircleShape)
                                        .tvFocusHighlight(
                                            shape = CircleShape,
                                            focusedScale = 1.04f,
                                            customFocusedColor = LogoBlueHighlight,
                                        )
                                        .clickable { onSubmitSearch(chip) }
                                        .padding(horizontal = 6.dp)
                                        .testTag("tv_search_chip_$safeKey"),
                                ) {
                                    Text(
                                        text = chip,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MetallicSilver,
                                        maxLines = 1,
                                    )
                                }
                                IconButton(
                                    onClick = { onRemoveRecentSearch(chip) },
                                    modifier = Modifier
                                        .size(48.dp)
                                        .tvFocusHighlight(
                                            shape = CircleShape,
                                            focusedScale = 1.05f,
                                            customFocusedColor = LogoBlueHighlight,
                                        )
                                        .testTag("tv_search_remove_$safeKey"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = "Remove $chip from recent searches",
                                        tint = SoftSilver,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        } else if (uiState.query.isNotBlank() && uiState.suggestions.isNotEmpty()) {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(uiState.suggestions.take(8)) { chip ->
                    val safeKey = chip.lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_')
                    TvFilterPill(
                        label = chip,
                        selected = false,
                        onClick = { onSubmitSearch(chip) },
                        testTag = "tv_search_chip_$safeKey",
                    )
                }
            }
        }

        TvContentGrid(
            items = uiState.results,
            emptyMessage = stringResource(R.string.tv_no_results),
            onOpenDetail = onOpenDetail,
            modifier = Modifier.weight(1f),
        )

        if (uiState.results.isNotEmpty()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "Showing ${uiState.results.size} of ${uiState.totalMatches}",
                    style = MaterialTheme.typography.bodySmall,
                    color = SoftSilver,
                    modifier = Modifier.testTag("tv_search_results_count"),
                )
                if (uiState.hasMoreResults) {
                    TvFilterPill(
                        label = "Load More",
                        selected = false,
                        onClick = onLoadMore,
                        testTag = "tv_search_load_more",
                    )
                }
            }
        }
    }
}

@Composable
private fun TvFacetFilterRow(
    label: String,
    values: List<String>,
    selectedValue: String?,
    onSelect: (String?) -> Unit,
    tagPrefix: String,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
            color = SoftSilver,
        )
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            item {
                TvFilterPill(
                    label = "All",
                    selected = selectedValue == null,
                    onClick = { onSelect(null) },
                    testTag = "${tagPrefix}_all",
                )
            }
            items(values, key = { "${tagPrefix}_$it" }) { value ->
                val isSelected = selectedValue.equals(value, ignoreCase = true)
                val safeKey = value.lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_')
                TvFilterPill(
                    label = value,
                    selected = isSelected,
                    onClick = { onSelect(if (isSelected) null else value) },
                    testTag = "${tagPrefix}_$safeKey",
                )
            }
        }
    }
}

/**
 * Clean Single-Profile Android TV / Google TV Profile & Device Info screen.
 */
@Composable
fun TvProfileScreen(
    activeProfile: UserProfile,
    myListCount: Int,
    downloadsCount: Int,
    watchHistoryCount: Int,
    unreadNotificationsCount: Int,
    onOpenMyList: () -> Unit,
    onOpenDownloads: () -> Unit,
    onOpenNotifications: () -> Unit,
    onOpenManageDevices: () -> Unit,
    onOpenHelpSupport: () -> Unit,
    onOpenProfileSettings: () -> Unit,
    onOpenWatchHistory: () -> Unit = {},
    onOpenPrivacyPolicy: () -> Unit = {},
    onOpenTermsConditions: () -> Unit = {},
    accountSubtitle: String = "Guest Mode · Optional Google Sign-In",
    onOpenAccount: () -> Unit = {},
    onOpenTvActivation: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("tv_profile_screen"),
        contentPadding = PaddingValues(horizontal = 24.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Surface(
                color = GraphiteNavy,
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.dp, NavyDivider),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(22.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(18.dp),
                ) {
                    ProfileAvatarBadge(
                        avatarUri = activeProfile.avatarUri,
                        name = activeProfile.name,
                        size = 64.dp,
                        shape = RoundedCornerShape(16.dp),
                        borderStroke = BorderStroke(2.dp, LogoBlue),
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = activeProfile.name,
                            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                            color = MetallicSilver,
                        )
                        Text(
                            text = stringResource(R.string.tv_profile_shared_note),
                            style = MaterialTheme.typography.bodySmall,
                            color = SoftSilver,
                        )
                    }
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                TvSimpleActionTile(
                    title = "My List",
                    subtitle = "$myListCount saved title(s)",
                    onClick = onOpenMyList,
                    testTag = "tv_profile_mylist_tile",
                    modifier = Modifier.weight(1f),
                )
                TvSimpleActionTile(
                    title = "Downloads",
                    subtitle = if (downloadsCount == 0) "No offline files on this TV yet" else "$downloadsCount local item(s)",
                    onClick = onOpenDownloads,
                    testTag = "tv_profile_downloads_tile",
                    modifier = Modifier.weight(1f),
                )
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                TvSimpleActionTile(
                    title = "Notifications",
                    subtitle = "$unreadNotificationsCount unread alert(s) · Local preferences",
                    onClick = onOpenNotifications,
                    testTag = "tv_profile_notifications_tile",
                    modifier = Modifier.weight(1f),
                )
                TvSimpleActionTile(
                    title = "Manage Devices",
                    subtitle = "Local installation info & device rename",
                    onClick = onOpenManageDevices,
                    testTag = "tv_profile_manage_devices_tile",
                    modifier = Modifier.weight(1f),
                )
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                TvSimpleActionTile(
                    title = "Help & Support",
                    subtitle = "FAQs, guides & local playback reports",
                    onClick = onOpenHelpSupport,
                    testTag = "tv_profile_help_support_tile",
                    modifier = Modifier.weight(1f),
                )
                TvSimpleActionTile(
                    title = "Profile Settings",
                    subtitle = "$watchHistoryCount watched · Playback & preferences",
                    onClick = onOpenProfileSettings,
                    testTag = "tv_profile_settings_tile",
                    modifier = Modifier.weight(1f),
                )
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                TvSimpleActionTile(
                    title = "Watch History",
                    subtitle = if (watchHistoryCount == 0) "No watched titles saved yet" else "$watchHistoryCount watched · Resume or manage",
                    onClick = onOpenWatchHistory,
                    testTag = "tv_profile_watch_history_tile",
                    modifier = Modifier.weight(1f),
                )
                TvSimpleActionTile(
                    title = "Privacy Policy",
                    subtitle = "How MS Masih Play handles local data",
                    onClick = onOpenPrivacyPolicy,
                    testTag = "tv_profile_privacy_policy_tile",
                    modifier = Modifier.weight(1f),
                )
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                TvSimpleActionTile(
                    title = "Terms & Conditions",
                    subtitle = "Usage rules & legal draft notices",
                    onClick = onOpenTermsConditions,
                    testTag = "tv_profile_terms_tile",
                    modifier = Modifier.weight(1f),
                )
                TvSimpleActionTile(
                    title = "Account & Sign In",
                    subtitle = accountSubtitle,
                    onClick = onOpenAccount,
                    testTag = "tv_profile_account_tile",
                    modifier = Modifier.weight(1f),
                )
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                TvSimpleActionTile(
                    title = "TV Activation",
                    subtitle = "Pair this TV securely without entering a password",
                    onClick = onOpenTvActivation,
                    testTag = "tv_profile_tv_activation_tile",
                    modifier = Modifier.weight(1f),
                )
                Spacer(modifier = Modifier.weight(1f))
            }
        }
    }
}
