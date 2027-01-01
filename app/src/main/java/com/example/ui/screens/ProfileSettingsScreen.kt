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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.HelpOutline
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Devices
import androidx.compose.material.icons.rounded.DownloadForOffline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.PrivacyTip
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material.icons.rounded.WorkspacePremium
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.components.ProfileAvatarBadge
import com.example.ui.components.SectionHeader
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.LightBlue
import com.example.ui.theme.LogoRed
import com.example.ui.theme.PureCrispWhite
import com.example.ui.tv.tvFocusHighlight
import com.example.ui.viewmodel.ProfileUiState

@Composable
fun ProfileSettingsScreen(
    state: ProfileUiState,
    downloadCount: Int = 0,
    onUpdateActiveProfile: (String, String) -> Unit,
    onToggleAutoplay: (Boolean) -> Unit,
    onToggleWifiDownloads: (Boolean) -> Unit,
    onToggleSubtitles: (Boolean) -> Unit,
    onToggleHighQuality: (Boolean) -> Unit,
    onToggleNotifications: (Boolean) -> Unit,
    unreadNotificationCount: Int = 0,
    onOpenNotifications: () -> Unit = {},
    onOpenNotificationSettings: () -> Unit = {},
    onOpenWatchHistory: () -> Unit = {},
    onOpenMyList: () -> Unit,
    onOpenDownloads: () -> Unit = {},
    onOpenSubscription: () -> Unit,
    onOpenActivation: () -> Unit,
    onOpenManageDevices: () -> Unit = {},
    onOpenTvActivationPreview: () -> Unit = {},
    onOpenHelpCenter: () -> Unit,
    playbackReportCount: Int = 0,
    onOpenPlaybackReports: () -> Unit = {},
    onOpenPrivacyPolicy: () -> Unit,
    onOpenTerms: () -> Unit,
    onOpenSetupStatus: () -> Unit,
    onClearHistory: () -> Unit,
    onLogout: () -> Unit = {},
    onTogglePersonalization: (Boolean) -> Unit = {},
    onTogglePreferredGenre: (String) -> Unit = {},
    onTogglePreferredLanguage: (String) -> Unit = {},
    onSelectAudioLanguage: (String) -> Unit = {},
    onSelectSubtitleLanguage: (String) -> Unit = {},
    onSelectDefaultPlaybackSpeed: (Float) -> Unit = {},
    onClearRecentSearches: () -> Unit = {},
    onResetTastePreferences: () -> Unit = {},
    onResetAllPersonalization: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    var showEditDialog by remember { mutableStateOf(false) }
    var showClearHistoryConfirm by remember { mutableStateOf(false) }

    val openProfileEditor: () -> Unit = { showEditDialog = true }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .testTag("profile_screen"),
        contentPadding = PaddingValues(top = 12.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        // Unified Single Profile Header Card
        item {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
            ) {
                Row(
                    modifier = Modifier.padding(18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(18.dp))
                            .clickable(onClick = openProfileEditor)
                            .testTag("profile_avatar_picker"),
                    ) {
                        ProfileAvatarBadge(
                            avatarUri = state.activeProfile.avatarUri,
                            name = state.activeProfile.name,
                            size = 68.dp,
                            shape = RoundedCornerShape(18.dp),
                            borderStroke = BorderStroke(1.5.dp, ElectricBlue),
                        )
                    }
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = state.activeProfile.name,
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        val statusLabel = when {
                            state.ownerAuthAvailable && !state.currentUser?.email.isNullOrBlank() ->
                                "Signed In · ${state.currentUser.email}"
                            state.ownerAuthAvailable -> "Signed In with Google"
                            else -> "Guest Mode · Unified Profile"
                        }
                        Text(
                            text = statusLabel,
                            style = MaterialTheme.typography.bodySmall,
                            color = LightBlue,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    TextButton(
                        onClick = openProfileEditor,
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("edit_profile_button"),
                    ) {
                        Icon(
                            Icons.Rounded.Edit,
                            contentDescription = stringResource(R.string.cd_edit_profile),
                            tint = LightBlue,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(Modifier.width(4.dp))
                        Text("Edit", color = LightBlue, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }

        // Subscription Plans
        item {
            Surface(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outline),
            ) {
                ProfileMenuRow(
                    title = "Subscription Plans",
                    subtitle = "Free access · View plan details",
                    icon = Icons.Rounded.WorkspacePremium,
                    onClick = onOpenSubscription,
                    testTag = "menu_subscription",
                )
            }
        }

        // Library & Activity
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SectionHeader(title = "Library & Activity")
                Surface(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outline),
                ) {
                    Column {
                        ProfileMenuRow(
                            title = "Edit Profile",
                            subtitle = "Update display name and avatar",
                            icon = Icons.Rounded.Edit,
                            onClick = openProfileEditor,
                            testTag = "menu_edit_profile",
                        )
                        MenuRowDivider()
                        ProfileMenuRow(
                            title = "My List",
                            subtitle = "Your saved movies, series, and music",
                            icon = Icons.Rounded.Bookmark,
                            onClick = onOpenMyList,
                            testTag = "menu_my_list",
                        )
                        MenuRowDivider()
                        ProfileMenuRow(
                            title = "Watch History",
                            subtitle = if (state.watchHistory.isEmpty()) "No titles watched yet" else "${state.watchHistory.size} title${if (state.watchHistory.size == 1) "" else "s"} in your history",
                            icon = Icons.Rounded.History,
                            onClick = onOpenWatchHistory,
                            testTag = "menu_watch_history",
                        )
                        MenuRowDivider()
                        ProfileMenuRow(
                            title = "Downloads",
                            subtitle = if (downloadCount > 0) "$downloadCount offline title${if (downloadCount == 1) "" else "s"} ready" else "Manage offline movies & episodes",
                            icon = Icons.Rounded.DownloadForOffline,
                            onClick = onOpenDownloads,
                            testTag = "menu_downloads",
                        )
                        MenuRowDivider()
                        ProfileMenuRow(
                            title = "Notifications",
                            subtitle = if (unreadNotificationCount > 0) "$unreadNotificationCount unread alert${if (unreadNotificationCount == 1) "" else "s"} · Releases & updates" else "View releases, reminders & updates",
                            icon = Icons.Rounded.Notifications,
                            onClick = onOpenNotifications,
                            testTag = "menu_notifications",
                            badgeCount = unreadNotificationCount,
                        )
                        MenuRowDivider()
                        ProfileMenuRow(
                            title = "Notification Settings",
                            subtitle = "Choose which updates and reminders you receive",
                            icon = Icons.Rounded.Tune,
                            onClick = onOpenNotificationSettings,
                            testTag = "menu_notification_settings",
                        )
                    }
                }
            }
        }

        // Smart Personalization (Single Profile · DataStore persisted)
        item(key = "smart_personalization") {
            MobilePersonalizationSettingsSection(
                state = state,
                onTogglePersonalization = onTogglePersonalization,
                onTogglePreferredGenre = onTogglePreferredGenre,
                onTogglePreferredLanguage = onTogglePreferredLanguage,
                onSelectAudioLanguage = onSelectAudioLanguage,
                onSelectSubtitleLanguage = onSelectSubtitleLanguage,
                onSelectDefaultPlaybackSpeed = onSelectDefaultPlaybackSpeed,
                onClearRecentSearches = onClearRecentSearches,
                onResetTastePreferences = onResetTastePreferences,
                onResetAllPersonalization = onResetAllPersonalization,
            )
        }

        // Smart Personalization (Single Profile · DataStore persisted)
        item(key = "smart_personalization") {
            MobilePersonalizationSettingsSection(
                state = state,
                onTogglePersonalization = onTogglePersonalization,
                onTogglePreferredGenre = onTogglePreferredGenre,
                onTogglePreferredLanguage = onTogglePreferredLanguage,
                onSelectAudioLanguage = onSelectAudioLanguage,
                onSelectSubtitleLanguage = onSelectSubtitleLanguage,
                onSelectDefaultPlaybackSpeed = onSelectDefaultPlaybackSpeed,
                onClearRecentSearches = onClearRecentSearches,
                onResetTastePreferences = onResetTastePreferences,
                onResetAllPersonalization = onResetAllPersonalization,
            )
        }

        // App Settings (DataStore persisted)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SectionHeader(title = "App Settings")
                Surface(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outline),
                ) {
                    Column {
                        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
                            SwitchSettingRow("Autoplay Next Episode", "Continue automatically across series", state.settings.autoplayNextEpisode, onToggleAutoplay)
                            SwitchSettingRow("Prefer Subtitles", "Turn on captions when available", state.settings.preferSubtitlesWhenAvailable, onToggleSubtitles)
                            SwitchSettingRow("High Quality Video", "Select highest adaptive stream quality", state.settings.highQualityPlayback, onToggleHighQuality)
                            SwitchSettingRow("Wi-Fi Only Downloads", "Avoid mobile data for offline files", state.settings.wifiOnlyDownloads, onToggleWifiDownloads)
                            SwitchSettingRow("Release Notifications", "Alerts for new movies and episodes", state.notificationsEnabled, onToggleNotifications)
                        }
                        MenuRowDivider()
                        ProfileMenuRow(
                            title = "Clear Watch History",
                            subtitle = "Remove all watched entries from this device",
                            icon = Icons.Rounded.DeleteSweep,
                            onClick = { showClearHistoryConfirm = true },
                            testTag = "menu_clear_history",
                        )
                    }
                }
            }
        }

        // Account & Devices
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SectionHeader(title = "Account & Devices")
                Surface(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outline),
                ) {
                    Column {
                        ProfileMenuRow("Manage Devices", "View this device and manage registered sessions", Icons.Rounded.Devices, onOpenManageDevices, "menu_manage_devices")
                        MenuRowDivider()
                        ProfileMenuRow("TV Activation", "Pair an Android TV or Google TV device (preview)", Icons.Rounded.Tv, onOpenTvActivationPreview, "menu_tv_activation")
                        MenuRowDivider()
                        ProfileMenuRow(
                            title = "Account & Activation",
                            subtitle = if (state.ownerAuthAvailable) {
                                "Signed in with Google · Manage session"
                            } else {
                                "Guest Mode · Sign in with Google"
                            },
                            icon = Icons.Rounded.Key,
                            onClick = onOpenActivation,
                            testTag = "menu_activation",
                        )
                        MenuRowDivider()
                        ProfileMenuRow("Setup Status", "Inspect backend connection & permissions", Icons.Rounded.Settings, onOpenSetupStatus, "menu_setup_status")
                    }
                }
            }
        }

        // Support, Legal & Conditional Logout (only when authenticated)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SectionHeader(title = "Support & Legal")
                Surface(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outline),
                ) {
                    Column {
                        ProfileMenuRow("Help & Support", "FAQs, Help Topics, Contact Support & About", Icons.AutoMirrored.Rounded.HelpOutline, onOpenHelpCenter, "menu_help")
                        MenuRowDivider()
                        ProfileMenuRow(
                            title = stringResource(R.string.report_history_title),
                            subtitle = if (playbackReportCount > 0) {
                                "$playbackReportCount local report${if (playbackReportCount == 1) "" else "s"} saved on device"
                            } else {
                                "View locally saved playback error reports"
                            },
                            icon = Icons.Rounded.BugReport,
                            onClick = onOpenPlaybackReports,
                            testTag = "menu_playback_reports",
                        )
                        MenuRowDivider()
                        ProfileMenuRow("Privacy Policy", "How MS Masih Productions handles data", Icons.Rounded.PrivacyTip, onOpenPrivacyPolicy, "menu_privacy")
                        MenuRowDivider()
                        ProfileMenuRow("Terms & Conditions", "Usage & content rights terms", Icons.Rounded.Description, onOpenTerms, "menu_terms")
                        if (state.ownerAuthAvailable) {
                            MenuRowDivider()
                            ProfileMenuRow(
                                title = "Sign Out",
                                subtitle = "Sign out and return to Guest Mode",
                                icon = Icons.AutoMirrored.Rounded.Logout,
                                onClick = onLogout,
                                testTag = "menu_logout",
                            )
                        }
                    }
                }
            }
        }
    }

    if (showEditDialog) {
        ProfileEditorDialog(
            title = "Edit Profile",
            initialProfile = state.activeProfile,
            onDismiss = { showEditDialog = false },
            onSave = { name, avatarUri ->
                onUpdateActiveProfile(name, avatarUri)
                showEditDialog = false
            },
        )
    }

    if (showClearHistoryConfirm) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { showClearHistoryConfirm = false },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            title = {
                Text(
                    "Clear Watch History?",
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.Bold,
                )
            },
            text = {
                Text(
                    "Remove all watched titles and saved resume positions from this device? This action cannot be undone.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            },
            confirmButton = {
                androidx.compose.material3.TextButton(
                    onClick = {
                        showClearHistoryConfirm = false
                        onClearHistory()
                    },
                    modifier = Modifier.height(48.dp).testTag("profile_confirm_clear_history_button"),
                ) {
                    Text(
                        "Clear History",
                        color = MaterialTheme.colorScheme.error,
                        fontWeight = FontWeight.Bold,
                    )
                }
            },
            dismissButton = {
                androidx.compose.material3.TextButton(
                    onClick = { showClearHistoryConfirm = false },
                    modifier = Modifier.height(48.dp),
                ) {
                    Text("Cancel", color = MaterialTheme.colorScheme.primary)
                }
            },
        )
    }
}

@Composable
private fun MenuRowDivider() {
    HorizontalDivider(
        thickness = 0.75.dp,
        color = MaterialTheme.colorScheme.outline.copy(alpha = 0.65f),
        modifier = Modifier.padding(horizontal = 16.dp),
    )
}

@Composable
private fun ProfileMenuRow(
    title: String,
    subtitle: String,
    icon: ImageVector,
    onClick: () -> Unit,
    testTag: String,
    badgeCount: Int = 0,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .tvFocusHighlight(shape = RoundedCornerShape(10.dp), focusedScale = 1.015f)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (badgeCount > 0) {
            Surface(
                shape = CircleShape,
                color = LogoRed,
                modifier = Modifier.testTag("profile_notifications_unread_badge"),
            ) {
                Text(
                    text = if (badgeCount > 99) "99+" else badgeCount.toString(),
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = PureCrispWhite,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                )
            }
        }
        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun SwitchSettingRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp),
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
