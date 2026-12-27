package com.example.ui.screens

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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.HelpOutline
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.Pending
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.domain.model.AppConfigStatus
import com.example.domain.model.BackendState
import com.example.domain.model.CatalogItem
import com.example.domain.model.ContentCategory
import com.example.domain.model.UrlValidator
import com.example.ui.components.BackendStatusBanner
import com.example.ui.components.EmptyCatalogPanel
import com.example.ui.components.SectionHeader
import com.example.ui.components.WideContinueCard
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.TealStatus
import com.example.ui.viewmodel.ProfileUiState
import com.example.ui.viewmodel.SearchUiState

@Composable
fun SearchScreen(
    state: SearchUiState,
    onQueryChange: (String) -> Unit,
    onSelectCategory: (ContentCategory?) -> Unit,
    onOpenItem: (String) -> Unit,
    onToggleMyList: (CatalogItem) -> Unit,
    onOpenSetupStatus: () -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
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
                .padding(horizontal = 16.dp, vertical = 12.dp)
                .testTag("search_input"),
            placeholder = { Text("Search movies, series, songs, 3D stories...") },
            leadingIcon = {
                Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                )
            },
            trailingIcon = {
                if (state.query.isNotEmpty()) {
                    IconButton(onClick = { onQueryChange("") }) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Clear search",
                        )
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = MaterialTheme.colorScheme.primary,
                unfocusedBorderColor = MaterialTheme.colorScheme.outline,
                focusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
            ),
        )

        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item {
                FilterChip(
                    selected = state.selectedCategory == null,
                    onClick = { onSelectCategory(null) },
                    label = { Text("All") },
                    modifier = Modifier.height(48.dp),
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                        selectedLabelColor = MaterialTheme.colorScheme.primary,
                    ),
                )
            }
            items(ContentCategory.entries) { category ->
                FilterChip(
                    selected = state.selectedCategory == category,
                    onClick = { onSelectCategory(category) },
                    label = { Text(category.shortLabel) },
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("search_filter_${category.id}"),
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                        selectedLabelColor = MaterialTheme.colorScheme.primary,
                    ),
                )
            }
        }

        Spacer(Modifier.height(12.dp))

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (state.backendState is BackendState.NotConfigured || state.backendState is BackendState.Error) {
                item {
                    BackendStatusBanner(
                        state = state.backendState,
                        onRetry = onRetry,
                        onOpenSetup = onOpenSetupStatus,
                    )
                }
            }

            if (state.results.isEmpty()) {
                item {
                    EmptyCatalogPanel(
                        title = if (state.query.isBlank()) "Ready to Search" else "No Matches Found",
                        message = if (state.backendState is BackendState.NotConfigured) {
                            "Search will scan live Movies, AI Bible Series, Masih Music, and 3D Animated Stories as soon as Firebase is connected."
                        } else {
                            "Try another title or switch the category filter above."
                        },
                        icon = Icons.Rounded.Search,
                    )
                }
            } else {
                items(state.results, key = { it.contentId }) { item ->
                    CompactMediaRow(
                        item = item,
                        onClick = { onOpenItem(item.contentId) },
                        trailingIcon = null,
                        onTrailingClick = null,
                    )
                }
            }
        }
    }
}

@Composable
fun MyListScreen(
    items: List<CatalogItem>,
    onOpenItem: (String) -> Unit,
    onRemoveItem: (String) -> Unit,
    onClearAll: () -> Unit,
    modifier: Modifier = Modifier,
) {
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
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column {
                    Text(
                        text = stringResource(R.string.nav_my_list),
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Text(
                        text = "Saved locally on this device · Sync-ready",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (items.isNotEmpty()) {
                    TextButton(
                        onClick = onClearAll,
                        modifier = Modifier.height(48.dp),
                    ) {
                        Text("Clear All", color = MaterialTheme.colorScheme.primary)
                    }
                }
            }
        }

        if (items.isEmpty()) {
            item {
                EmptyCatalogPanel(
                    title = "Your List is Empty",
                    message = "Tap the bookmark icon on any movie, series, song, or 3D animated story to keep it ready for quick viewing.",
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
                )
            }
        }
    }
}

@Composable
fun ProfileScreen(
    state: ProfileUiState,
    onResumeItem: (String) -> Unit,
    onToggleAutoplay: (Boolean) -> Unit,
    onToggleWifiHint: (Boolean) -> Unit,
    onToggleSubtitles: (Boolean) -> Unit,
    onToggleHighQuality: (Boolean) -> Unit,
    onClearHistory: () -> Unit,
    onOpenSetupStatus: () -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .testTag("profile_screen"),
        contentPadding = PaddingValues(top = 12.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        // Guest Profile Card
        item {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Person,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(30.dp),
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Guest Viewer",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = "Free streaming enabled without mandatory login. Optional Google Sign-In sync activates after Firebase setup.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }

        // Continue Watching
        if (state.continueWatching.isNotEmpty()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SectionHeader(title = stringResource(R.string.section_continue_watching))
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        items(state.continueWatching, key = { it.contentId }) { entry ->
                            WideContinueCard(entry = entry, onClick = { onResumeItem(entry.contentId) })
                        }
                    }
                }
            }
        }

        // Watch History
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SectionHeader(
                    title = "Watch History",
                    actionLabel = if (state.watchHistory.isNotEmpty()) "Clear" else null,
                    onActionClick = if (state.watchHistory.isNotEmpty()) onClearHistory else null,
                )
                if (state.watchHistory.isEmpty()) {
                    EmptyCatalogPanel(
                        title = "No Watch History Yet",
                        message = "Videos and songs you play will appear here so you can resume where you left off.",
                        icon = Icons.Rounded.History,
                    )
                } else {
                    state.watchHistory.take(10).forEach { entry ->
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 4.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { onResumeItem(entry.contentId) },
                            color = MaterialTheme.colorScheme.surfaceContainer,
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.History,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = entry.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = "${entry.category.displayName} · ${(entry.progressFraction * 100).toInt()}%",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // App Settings (DataStore backed)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SectionHeader(title = "App Settings")
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outline),
                ) {
                    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
                        SettingSwitchRow(
                            title = "Autoplay Next Episode",
                            subtitle = "Continue smoothly across series and animated stories",
                            checked = state.settings.autoplayNextEpisode,
                            onCheckedChange = onToggleAutoplay,
                        )
                        SettingSwitchRow(
                            title = "Prefer Subtitles",
                            subtitle = "Enable caption tracks automatically when a stream provides them",
                            checked = state.settings.preferSubtitlesWhenAvailable,
                            onCheckedChange = onToggleSubtitles,
                        )
                        SettingSwitchRow(
                            title = "High Quality Playback",
                            subtitle = "Select highest adaptive stream quality supported by device",
                            checked = state.settings.highQualityPlayback,
                            onCheckedChange = onToggleHighQuality,
                        )
                        SettingSwitchRow(
                            title = "Wi-Fi Streaming Reminder",
                            subtitle = "Alert before starting long streams over cellular data",
                            checked = state.settings.wifiOnlyDownloadsHint,
                            onCheckedChange = onToggleWifiHint,
                        )
                    }
                }
            }
        }

        // Help, Support & Setup Status
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SectionHeader(title = "Help & Backend Status")
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .clickable(onClick = onOpenSetupStatus)
                        .testTag("profile_setup_status_card"),
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outline),
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Settings,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Firebase & Build Setup Status",
                                style = MaterialTheme.typography.titleMedium,
                            )
                            Text(
                                text = if (state.configStatus.hasGoogleServicesApp) {
                                    "Firebase configured · Collection: ${state.configStatus.activeCollection}"
                                } else {
                                    "Pending google-services.json & project schema confirmation"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outline),
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.HelpOutline,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary,
                        )
                        Column {
                            Text(
                                text = "MS Masih Productions Support",
                                style = MaterialTheme.typography.titleMedium,
                            )
                            Text(
                                text = "Content management remains strictly in the owner-only website Admin Panel. This Android app is read-only for published titles.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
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
            Text(
                text = "Configuration Audit",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground,
            )
            Text(
                text = "Honest live status of required Android permissions, media libraries, and Firebase backend connections.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        item {
            StatusCheckCard("Android INTERNET Permission", "Declared in AndroidManifest.xml", config.hasInternetPermission)
        }
        item {
            StatusCheckCard("AndroidX Media3 ExoPlayer", "HLS, DASH, progressive HTTPS, subtitle & fullscreen ready", config.media3Ready)
        }
        item {
            StatusCheckCard("Room Local Persistence", "My List and Continue Watching active offline", config.roomReady)
        }
        item {
            StatusCheckCard(
                "Firebase google-services.json",
                if (config.hasGoogleServicesApp) "FirebaseApp initialized" else "Missing app/google-services.json — share your existing project ID or approve provisioning",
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
                "Firestore Content Collection",
                "Currently mapped to '${config.activeCollection}' (read-only where publishStatus == \"published\")",
                backendState is BackendState.Ready,
            )
        }
        item {
            StatusCheckCard(
                "Firebase Storage SDK",
                config.storageProvisionedNote,
                false,
                isWarning = true,
            )
        }
        item {
            TextButton(
                onClick = onRetry,
                modifier = Modifier
                    .height(48.dp)
                    .testTag("setup_recheck_button"),
            ) {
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
        isWarning -> AmberWarning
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
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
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
private fun SettingSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                checkedTrackColor = MaterialTheme.colorScheme.primary,
            ),
        )
    }
}

@Composable
private fun CompactMediaRow(
    item: CatalogItem,
    onClick: () -> Unit,
    trailingIcon: androidx.compose.ui.graphics.vector.ImageVector?,
    trailingContentDescription: String? = null,
    onTrailingClick: (() -> Unit)?,
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.7f)),
    ) {
        Row(
            modifier = Modifier.padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .width(64.dp)
                    .height(84.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                contentAlignment = Alignment.Center,
            ) {
                if (UrlValidator.isSafeImageUrl(item.primaryImageUrl)) {
                    AsyncImage(
                        model = item.primaryImageUrl,
                        contentDescription = item.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    Icon(Icons.Rounded.Movie, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = listOf(item.category.displayName, item.formattedDuration)
                        .filter { it.isNotBlank() }
                        .joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            if (trailingIcon != null && onTrailingClick != null) {
                IconButton(onClick = onTrailingClick) {
                    Icon(
                        imageVector = trailingIcon,
                        contentDescription = trailingContentDescription,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}
