package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.FilterList
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Pending
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.SuggestionChipDefaults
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
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.domain.model.AppConfigStatus
import com.example.domain.model.BackendState
import com.example.domain.model.CatalogItem
import com.example.domain.model.ContentCategory
import com.example.domain.model.ContinueWatchingEntry
import com.example.domain.model.MediaTypeFilter
import com.example.domain.model.PlaybackSyncPolicy
import com.example.ui.player.PlayerPlaybackLogic
import com.example.ui.components.BackendStatusBanner
import com.example.ui.components.EmptyCatalogPanel
import com.example.ui.components.LocalPreviewMicroBadge
import com.example.ui.components.MediaPosterCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.resolveCatalogBackdrop
import com.example.ui.components.resolvePosterModel
import com.example.ui.theme.LightBlue
import com.example.ui.theme.TealStatus
import com.example.ui.theme.WarningAmber
import com.example.ui.viewmodel.SearchUiState
import java.util.Locale

@Composable
fun SearchScreen(
    state: SearchUiState,
    onQueryChange: (String) -> Unit,
    onSelectCategory: (ContentCategory?) -> Unit,
    onOpenItem: (String) -> Unit,
    onToggleMyList: (CatalogItem) -> Unit,
    onOpenSetupStatus: () -> Unit,
    onRetry: () -> Unit,
    onSubmitSearch: () -> Unit = {},
    onRemoveRecentSearch: (String) -> Unit = {},
    onClearRecentSearches: () -> Unit = {},
    onSelectMediaType: (MediaTypeFilter) -> Unit = {},
    onSelectLanguage: (String?) -> Unit = {},
    onSelectGenre: (String?) -> Unit = {},
    onSelectReleaseYear: (Int?) -> Unit = {},
    onSelectContentRating: (String?) -> Unit = {},
    onClearFilters: () -> Unit = {},
    onLoadMore: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val focusManager = LocalFocusManager.current
    var filtersExpanded by remember { mutableStateOf(state.filters.activeFilterCount > 0) }
    val activeFilterCount = state.filters.activeFilterCount

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .testTag("search_screen"),
    ) {
        OutlinedTextField(
            value = state.query,
            onValueChange = onQueryChange,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp)
                .testTag("search_input"),
            placeholder = { Text("Search title, actor, director, genre, language...") },
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
            trailingIcon = {
                if (state.query.isNotEmpty()) {
                    IconButton(onClick = { onQueryChange("") }) {
                        Icon(Icons.Rounded.Close, contentDescription = "Clear search")
                    }
                }
            },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(
                onSearch = {
                    focusManager.clearFocus()
                    onSubmitSearch()
                },
            ),
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = MaterialTheme.colorScheme.primary,
                unfocusedBorderColor = MaterialTheme.colorScheme.outline,
                focusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
            ),
        )

        // Category + Smart Filters Toggle Row
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            item {
                FilterChip(
                    selected = filtersExpanded || activeFilterCount > 0,
                    onClick = { filtersExpanded = !filtersExpanded },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.FilterList,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                    },
                    label = {
                        Text(if (activeFilterCount > 0) "Filters ($activeFilterCount)" else "Filters")
                    },
                    modifier = Modifier.height(48.dp).testTag("search_filters_toggle"),
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                        selectedLabelColor = LightBlue,
                        selectedLeadingIconColor = LightBlue,
                    ),
                )
            }
            item {
                FilterChip(
                    selected = state.selectedCategory == null && state.filters.mediaType == MediaTypeFilter.ALL,
                    onClick = {
                        onSelectCategory(null)
                        onSelectMediaType(MediaTypeFilter.ALL)
                    },
                    label = { Text("All") },
                    modifier = Modifier.height(48.dp),
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primary,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                    ),
                )
            }
            item {
                FilterChip(
                    selected = state.filters.mediaType == MediaTypeFilter.MOVIES,
                    onClick = {
                        val next = if (state.filters.mediaType == MediaTypeFilter.MOVIES) {
                            MediaTypeFilter.ALL
                        } else {
                            MediaTypeFilter.MOVIES
                        }
                        onSelectMediaType(next)
                    },
                    label = { Text("Movies") },
                    modifier = Modifier.height(48.dp).testTag("search_quick_movies"),
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primary,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                    ),
                )
            }
            item {
                FilterChip(
                    selected = state.filters.mediaType == MediaTypeFilter.SERIES,
                    onClick = {
                        val next = if (state.filters.mediaType == MediaTypeFilter.SERIES) {
                            MediaTypeFilter.ALL
                        } else {
                            MediaTypeFilter.SERIES
                        }
                        onSelectMediaType(next)
                    },
                    label = { Text("Series") },
                    modifier = Modifier.height(48.dp).testTag("search_quick_series"),
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primary,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                    ),
                )
            }
            items(ContentCategory.entries) { category ->
                FilterChip(
                    selected = state.selectedCategory == category,
                    onClick = { onSelectCategory(category) },
                    label = { Text(category.shortLabel) },
                    modifier = Modifier.height(48.dp).testTag("search_filter_${category.id}"),
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primary,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                    ),
                )
            }
        }

        // Collapsible Smart Filters derived from real catalog facets
        AnimatedVisibility(visible = filtersExpanded) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp)
                    .testTag("search_smart_filters_panel"),
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outline),
            ) {
                Column(
                    modifier = Modifier.padding(vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FilterRow(
                        label = "Type",
                        chips = {
                            items(MediaTypeFilter.entries) { typeFilter ->
                                CompactFacetChip(
                                    label = typeFilter.label,
                                    selected = state.filters.mediaType == typeFilter,
                                    testTag = "filter_type_${typeFilter.name.lowercase()}",
                                    onClick = { onSelectMediaType(typeFilter) },
                                )
                            }
                        },
                    )
                    if (state.facets.languages.isNotEmpty()) {
                        FilterRow(
                            label = "Language",
                            chips = {
                                items(state.facets.languages) { lang ->
                                    CompactFacetChip(
                                        label = lang,
                                        selected = state.filters.language.equals(lang, ignoreCase = true),
                                        testTag = "filter_lang_${lang.lowercase()}",
                                        onClick = { onSelectLanguage(lang) },
                                    )
                                }
                            },
                        )
                    }
                    if (state.facets.genres.isNotEmpty()) {
                        FilterRow(
                            label = "Genre",
                            chips = {
                                items(state.facets.genres) { genre ->
                                    CompactFacetChip(
                                        label = genre,
                                        selected = state.filters.genre.equals(genre, ignoreCase = true),
                                        testTag = "filter_genre_${genre.lowercase()}",
                                        onClick = { onSelectGenre(genre) },
                                    )
                                }
                            },
                        )
                    }
                    if (state.facets.releaseYears.isNotEmpty()) {
                        FilterRow(
                            label = "Year",
                            chips = {
                                items(state.facets.releaseYears) { year ->
                                    CompactFacetChip(
                                        label = year.toString(),
                                        selected = state.filters.releaseYear == year,
                                        testTag = "filter_year_$year",
                                        onClick = { onSelectReleaseYear(year) },
                                    )
                                }
                            },
                        )
                    }
                    if (state.facets.contentRatings.isNotEmpty()) {
                        FilterRow(
                            label = "Rating",
                            chips = {
                                items(state.facets.contentRatings) { rating ->
                                    CompactFacetChip(
                                        label = rating,
                                        selected = state.filters.contentRating.equals(rating, ignoreCase = true),
                                        testTag = "filter_rating_${rating.lowercase()}",
                                        onClick = { onSelectContentRating(rating) },
                                    )
                                }
                            },
                        )
                    }
                    if (state.filters.hasAnyFilterOrQuery) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
                            horizontalArrangement = Arrangement.End,
                        ) {
                            TextButton(
                                onClick = onClearFilters,
                                modifier = Modifier.height(48.dp).testTag("search_clear_filters_button"),
                            ) {
                                Text(stringResource(R.string.action_clear_filters), color = LightBlue)
                            }
                        }
                    }
                }
            }
        }

        // Per-profile Recent Searches when query is blank
        if (state.query.isBlank() && state.recentSearches.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 8.dp, top = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(Icons.Rounded.History, contentDescription = null, tint = LightBlue, modifier = Modifier.size(16.dp))
                    Text(
                        text = "Recent Searches",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                TextButton(
                    onClick = onClearRecentSearches,
                    modifier = Modifier.height(48.dp).testTag("clear_recent_searches_button"),
                ) {
                    Text("Clear All", color = MaterialTheme.colorScheme.primary)
                }
            }
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(state.recentSearches, key = { "recent_$it" }) { recent ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier.height(48.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(start = 12.dp),
                        ) {
                            Text(
                                text = recent,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier
                                    .clickable {
                                        onQueryChange(recent)
                                        onSubmitSearch()
                                    }
                                    .padding(vertical = 12.dp),
                            )
                            IconButton(
                                onClick = { onRemoveRecentSearch(recent) },
                                modifier = Modifier.testTag("remove_recent_$recent"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Remove $recent from recent searches",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        }
                    }
                }
            }
        }

        // Live Search Suggestions (both while typing and quick discovery chips when blank)
        if (state.suggestions.isNotEmpty()) {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(state.suggestions, key = { "sug_$it" }) { hint ->
                    SuggestionChip(
                        onClick = {
                            onQueryChange(hint)
                            focusManager.clearFocus()
                            onSubmitSearch()
                        },
                        label = { Text(hint, maxLines = 1) },
                        modifier = Modifier.height(48.dp),
                        colors = SuggestionChipDefaults.suggestionChipColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainer,
                            labelColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        ),
                    )
                }
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(top = 6.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (state.backendState is BackendState.LocalPreview ||
                state.backendState is BackendState.NotConfigured ||
                state.backendState is BackendState.Error
            ) {
                item {
                    BackendStatusBanner(state = state.backendState, onRetry = onRetry, onOpenSetup = onOpenSetupStatus)
                }
            }

            if (state.results.isNotEmpty()) {
                item(key = "results_count") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = if (state.totalMatches > state.results.size) {
                                "Showing ${state.results.size} of ${state.totalMatches} results"
                            } else {
                                "${state.totalMatches} ${if (state.totalMatches == 1) "result" else "results"}"
                            },
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        if (state.filters.hasAnyFilterOrQuery) {
                            TextButton(
                                onClick = onClearFilters,
                                modifier = Modifier.height(48.dp),
                            ) {
                                Text(stringResource(R.string.action_clear_filters), color = LightBlue)
                            }
                        }
                    }
                }
            }

            if (state.results.isEmpty()) {
                item {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        EmptyCatalogPanel(
                            title = if (state.query.isBlank() && activeFilterCount == 0) {
                                "Explore MS Masih Play"
                            } else {
                                "No Matching Titles Found"
                            },
                            message = when {
                                state.backendState is BackendState.NotConfigured ->
                                    "Connect your existing Firebase project to search live Movies, Series, Music, and seasonal collections."
                                state.query.isNotBlank() ->
                                    "No matches for \"${state.query}\" with the selected filters. Try another title, actor, director, genre, or language."
                                else ->
                                    "No titles match the current filters. Clear filters to browse all available content."
                            },
                            icon = Icons.Rounded.Search,
                        )
                        if (state.filters.hasAnyFilterOrQuery) {
                            Spacer(Modifier.height(12.dp))
                            OutlinedButton(
                                onClick = onClearFilters,
                                modifier = Modifier.height(48.dp).testTag("no_results_clear_filters_button"),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = LightBlue),
                            ) {
                                Text(stringResource(R.string.action_clear_filters))
                            }
                        }
                    }
                }
            } else {
                items(state.results, key = { it.contentId }) { item ->
                    val saved = state.myListIds.contains(item.contentId)
                    CompactMediaRow(
                        item = item,
                        onClick = { onOpenItem(item.contentId) },
                        trailingIcon = if (saved) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                        trailingContentDescription = stringResource(if (saved) R.string.cd_remove_list else R.string.cd_add_list),
                        onTrailingClick = { onToggleMyList(item) },
                    )
                }

                if (state.hasMoreResults) {
                    item(key = "load_more") {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 4.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            OutlinedButton(
                                onClick = onLoadMore,
                                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("search_load_more_button"),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.7f)),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = LightBlue),
                            ) {
                                Text(stringResource(R.string.action_load_more))
                            }
                        }
                    }
                }

                if (state.similarItems.isNotEmpty()) {
                    item(key = "search_similar_items") {
                        Column(
                            modifier = Modifier.padding(top = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            SectionHeader(title = stringResource(R.string.section_more_like_this))
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 16.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                items(state.similarItems, key = { "sim_${it.contentId}" }) { similar ->
                                    MediaPosterCard(
                                        item = similar,
                                        isSaved = state.myListIds.contains(similar.contentId),
                                        onClick = { onOpenItem(similar.contentId) },
                                        onToggleSave = { onToggleMyList(similar) },
                                    )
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
private fun FilterRow(
    label: String,
    chips: androidx.compose.foundation.lazy.LazyListScope.() -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 12.dp),
        )
        LazyRow(
            contentPadding = PaddingValues(horizontal = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            content = chips,
        )
    }
}

@Composable
private fun CompactFacetChip(
    label: String,
    selected: Boolean,
    testTag: String,
    onClick: () -> Unit,
) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(label, maxLines = 1) },
        modifier = Modifier.height(48.dp).testTag(testTag),
        colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = MaterialTheme.colorScheme.primary,
            selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            labelColor = MaterialTheme.colorScheme.onSurfaceVariant,
        ),
    )
}

@Composable
fun MyListScreen(
    items: List<CatalogItem>,
    onOpenItem: (String) -> Unit,
    onRemoveItem: (String) -> Unit,
    onClearAll: () -> Unit,
    pendingSyncCount: Int = 0,
    watchHistoryMap: Map<String, ContinueWatchingEntry> = emptyMap(),
    modifier: Modifier = Modifier,
) {
    var showClearConfirm by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .testTag("my_list_screen"),
        contentPadding = PaddingValues(top = 12.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("My List", style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.onBackground)
                    Text(
                        text = if (items.isEmpty()) {
                            "Profile-scoped local watchlist"
                        } else {
                            "${items.size} saved title${if (items.size == 1) "" else "s"} · Saved locally"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (items.isNotEmpty()) {
                    TextButton(
                        onClick = { showClearConfirm = true },
                        modifier = Modifier.height(48.dp).testTag("my_list_clear_all_button"),
                    ) {
                        Text("Clear All", color = MaterialTheme.colorScheme.primary)
                    }
                }
            }
        }

        item {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .testTag("my_list_local_sync_notice"),
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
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
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        if (items.isEmpty()) {
            item {
                EmptyCatalogPanel(
                    title = "Your List is Empty",
                    message = "Save movies, series, episodes, or songs to find them instantly here.",
                    icon = Icons.Rounded.BookmarkBorder,
                )
            }
        } else {
            items(items, key = { it.contentId }) { item ->
                CompactMediaRow(
                    item = item,
                    onClick = { onOpenItem(item.contentId) },
                    trailingIcon = Icons.Rounded.DeleteOutline,
                    trailingContentDescription = stringResource(R.string.cd_remove_list),
                    onTrailingClick = { onRemoveItem(item.contentId) },
                    watchEntry = watchHistoryMap[item.contentId],
                )
            }
        }
    }

    if (showClearConfirm) {
        AlertDialog(
            onDismissRequest = { showClearConfirm = false },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            title = { Text("Clear My List?", fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    "Remove all saved titles from My List on this device?",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showClearConfirm = false
                        onClearAll()
                    },
                    modifier = Modifier.height(48.dp).testTag("my_list_confirm_clear_all_button"),
                ) {
                    Text("Clear List", color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold)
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
fun SetupStatusScreen(
    config: AppConfigStatus,
    backendState: BackendState,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .testTag("setup_status_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Text("Configuration Audit", style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.onBackground)
            Text(
                text = "Live status of Android permissions, media player, Room database, and existing Firebase project integration.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        item { StatusCheckCard("Android INTERNET Permission", "Declared in AndroidManifest.xml", config.hasInternetPermission) }
        item { StatusCheckCard("AndroidX Media3 ExoPlayer", "HLS, DASH, HTTPS, subtitles, audio tracks, quality & volume ready", config.media3Ready) }
        item { StatusCheckCard("Room Multi-Profile & Downloads DB", "Local profiles, My List, History, and Download queue active", config.roomReady) }
        item {
            StatusCheckCard(
                "Firebase google-services.json",
                if (config.hasGoogleServicesApp) "FirebaseApp initialized" else "Missing app/google-services.json — share your existing Firebase Project ID to connect",
                config.hasGoogleServicesApp,
            )
        }
        item {
            StatusCheckCard(
                "Named Firestore Database ID",
                if (config.hasNamedDatabaseId) "Configured via firebase_applet_config.xml" else "Pending firestore_database_id resource",
                config.hasNamedDatabaseId,
            )
        }
        item {
            StatusCheckCard(
                "Offline Room Preview Catalog",
                when (backendState) {
                    is BackendState.LocalPreview -> "${backendState.itemCount} labeled preview entries active in local Room storage."
                    is BackendState.Ready -> "Bypassed — live Firestore catalog is active."
                    else -> "Local preview catalog idle."
                },
                ready = backendState is BackendState.LocalPreview || backendState is BackendState.Ready,
            )
        }
        item {
            StatusCheckCard(
                title = "Cloud Firestore Runtime Sync",
                detail = if (config.firestoreSyncEnabled) {
                    "Enabled for read-only collection '${config.activeCollection}'."
                } else {
                    "Intentionally disabled (not activated). Planned read-only collection: '${config.activeCollection}'. Catalog currently uses local Room storage."
                },
                ready = config.firestoreSyncEnabled && backendState is BackendState.Ready,
                isWarning = !config.firestoreSyncEnabled,
            )
        }
        item {
            StatusCheckCard(
                title = "Media Delivery & Storage Architecture",
                detail = config.storageProvisionedNote,
                ready = false,
                isWarning = true,
            )
        }
        item {
            TextButton(onClick = onRetry, modifier = Modifier.height(48.dp).testTag("setup_recheck_button")) {
                Icon(Icons.Rounded.Refresh, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(8.dp))
                Text("Recheck Connection", color = MaterialTheme.colorScheme.primary)
            }
        }
    }
}

@Composable
private fun StatusCheckCard(
    title: String,
    detail: String,
    ready: Boolean,
    isWarning: Boolean = false,
) {
    val tint = when {
        ready -> TealStatus
        isWarning -> WarningAmber
        else -> MaterialTheme.colorScheme.primary
    }
    val icon = when {
        ready -> Icons.Rounded.CheckCircle
        isWarning -> Icons.Rounded.WarningAmber
        else -> Icons.Rounded.Pending
    }
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(0.75.dp, tint.copy(alpha = 0.45f)),
    ) {
        Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Icon(icon, contentDescription = null, tint = tint)
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                Spacer(Modifier.height(2.dp))
                Text(detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun CompactMediaRow(
    item: CatalogItem,
    onClick: () -> Unit,
    trailingIcon: androidx.compose.ui.graphics.vector.ImageVector?,
    trailingContentDescription: String? = null,
    onTrailingClick: (() -> Unit)?,
    watchEntry: ContinueWatchingEntry? = null,
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outline),
    ) {
        Row(modifier = Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(
                modifier = Modifier
                    .width(62.dp)
                    .height(82.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                contentAlignment = Alignment.Center,
            ) {
                val fallbackRes = resolveCatalogBackdrop(item)
                val previewPainter = if (LocalInspectionMode.current) painterResource(fallbackRes) else null
                AsyncImage(
                    model = resolvePosterModel(item),
                    contentDescription = item.title,
                    placeholder = previewPainter,
                    error = previewPainter,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(item.title, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(
                    text = listOf(
                        item.category.shortLabel,
                        item.language,
                        item.releaseYear.takeIf { it > 0 }?.toString().orEmpty(),
                        item.genre,
                    )
                        .filter { it.isNotBlank() }
                        .joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall,
                    color = LightBlue,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (item.hasRealRating && item.ratingScore != null) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Star,
                                contentDescription = null,
                                tint = WarningAmber,
                                modifier = Modifier.size(13.dp),
                            )
                            Text(
                                text = String.format(Locale.US, "%.1f", item.ratingScore),
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                    if (item.ageRating.isNotBlank()) {
                        Text(
                            text = item.ageRating,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (item.isLocalPreview) {
                        LocalPreviewMicroBadge()
                    }
                }
                if (watchEntry != null) {
                    val canResume = PlayerPlaybackLogic.shouldOfferResume(watchEntry)
                    if (canResume) {
                        LinearProgressIndicator(
                            progress = { watchEntry.progressFraction },
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 4.dp)
                                .height(3.dp)
                                .clip(RoundedCornerShape(2.dp)),
                            color = MaterialTheme.colorScheme.primary,
                            trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                        )
                        val remaining = PlaybackSyncPolicy.formatRemainingLabel(watchEntry.positionMs, watchEntry.durationMs)
                        if (remaining.isNotBlank()) {
                            Text(
                                text = "In Progress · $remaining",
                                style = MaterialTheme.typography.labelSmall,
                                color = LightBlue,
                            )
                        }
                    } else if (watchEntry.completed) {
                        Text(
                            text = "Watched",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            if (trailingIcon != null && onTrailingClick != null) {
                IconButton(onClick = onTrailingClick) {
                    Icon(trailingIcon, contentDescription = trailingContentDescription, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}
