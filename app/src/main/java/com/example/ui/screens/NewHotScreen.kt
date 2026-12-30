package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.model.BackendState
import com.example.domain.model.CatalogItem
import com.example.ui.components.BackendStatusBanner
import com.example.ui.components.EmptyCatalogPanel
import com.example.ui.components.NewHotFeatureCard
import com.example.ui.viewmodel.NewHotTab
import com.example.ui.viewmodel.NewHotUiState

@Composable
fun NewHotScreen(
    state: NewHotUiState,
    onSelectTab: (NewHotTab) -> Unit,
    onWatchNow: (CatalogItem) -> Unit,
    onOpenInfo: (String) -> Unit,
    onToggleMyList: (CatalogItem) -> Unit,
    onOpenSetupStatus: () -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
    onToggleReminder: (CatalogItem) -> Unit = {},
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .testTag("new_hot_screen"),
    ) {
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(NewHotTab.entries) { tab ->
                FilterChip(
                    selected = state.selectedTab == tab,
                    onClick = { onSelectTab(tab) },
                    label = { Text(tab.label) },
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("newhot_tab_${tab.name.lowercase()}"),
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primary,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                        containerColor = MaterialTheme.colorScheme.surfaceContainer,
                        labelColor = MaterialTheme.colorScheme.onSurface,
                    ),
                )
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            if (state.backendState is BackendState.LocalPreview ||
                state.backendState is BackendState.NotConfigured ||
                state.backendState is BackendState.Error
            ) {
                item {
                    BackendStatusBanner(
                        state = state.backendState,
                        onRetry = onRetry,
                        onOpenSetup = onOpenSetupStatus,
                    )
                }
            }

            if (state.backendState is BackendState.Loading) {
                item {
                    Box(modifier = Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                    }
                }
            }

            if (state.items.isEmpty()) {
                item {
                    EmptyCatalogPanel(
                        title = "No ${state.selectedTab.label} Available",
                        message = "Published titles for ${state.selectedTab.label} load dynamically from your Firestore catalog with Watch Now, Info, and My List actions.",
                        icon = Icons.Rounded.LocalFireDepartment,
                        actionLabel = stringResource(R.string.action_open_setup),
                        onActionClick = onOpenSetupStatus,
                    )
                }
            } else {
                items(state.items, key = { it.contentId }) { item ->
                    NewHotFeatureCard(
                        item = item,
                        isSaved = state.myListIds.contains(item.contentId),
                        onWatch = { onWatchNow(item) },
                        onInfo = { onOpenInfo(item.contentId) },
                        onToggleSave = { onToggleMyList(item) },
                        isReminded = state.reminderIds.contains(item.contentId),
                        onToggleReminder = { onToggleReminder(item) },
                    )
                }
            }
        }
    }
}
