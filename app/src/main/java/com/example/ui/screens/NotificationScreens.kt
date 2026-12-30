package com.example.ui.screens

import android.text.format.DateUtils
import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.LiveTv
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsNone
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.local.ComingSoonReminderEntity
import com.example.domain.model.AppNotification
import com.example.domain.model.NotificationType
import com.example.domain.model.ProfileNotificationPreferences
import com.example.domain.model.UrlValidator
import com.example.ui.components.EmptyCatalogPanel
import com.example.ui.components.SectionHeader
import com.example.ui.theme.WarningAmber
import com.example.ui.viewmodel.NotificationCenterUiState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun NotificationCenterScreen(
    state: NotificationCenterUiState,
    hasNotificationPermission: Boolean,
    onBack: () -> Unit,
    onRequestPermission: () -> Unit,
    onOpenChannelSettings: () -> Unit,
    onOpenSettings: () -> Unit,
    onNotificationClick: (AppNotification) -> Unit,
    onMarkRead: (String) -> Unit,
    onMarkAllRead: () -> Unit,
    onDeleteNotification: (String) -> Unit,
    onClearAll: () -> Unit,
    onOpenReminderContent: (String) -> Unit,
    onCancelReminder: (ComingSoonReminderEntity) -> Unit,
) {
    BackHandler(onBack = onBack)
    val accent = MaterialTheme.colorScheme.primary

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .testTag("notification_center_screen"),
        contentPadding = PaddingValues(top = 8.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Offline notice
        if (state.isOffline) {
            item {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .testTag("notifications_offline_banner"),
                    shape = RoundedCornerShape(12.dp),
                    color = WarningAmber.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, WarningAmber.copy(alpha = 0.5f)),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(Icons.Rounded.CloudOff, contentDescription = null, tint = WarningAmber, modifier = Modifier.size(18.dp))
                        Text(
                            text = stringResource(R.string.notif_offline_notice),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }
        }

        // Permission recovery banner
        if (!hasNotificationPermission) {
            item {
                PermissionDeniedCard(
                    onRequestPermission = onRequestPermission,
                    onOpenChannelSettings = onOpenChannelSettings,
                    modifier = Modifier.padding(horizontal = 16.dp),
                )
            }
        }

        // Action strip (Unread summary + Mark All Read + Clear All + Settings)
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "${state.unreadCount} unread · ${state.activeProfileName}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (state.unreadCount > 0) {
                        TextButton(
                            onClick = onMarkAllRead,
                            modifier = Modifier.height(48.dp).testTag("mark_all_read_button"),
                        ) {
                            Icon(Icons.Rounded.DoneAll, contentDescription = null, modifier = Modifier.size(16.dp), tint = accent)
                            Spacer(Modifier.width(4.dp))
                            Text(stringResource(R.string.notif_mark_all_read), color = accent, style = MaterialTheme.typography.labelMedium)
                        }
                    }
                    if (state.notifications.isNotEmpty()) {
                        TextButton(
                            onClick = onClearAll,
                            modifier = Modifier.height(48.dp).testTag("clear_all_notifications_button"),
                        ) {
                            Text(
                                stringResource(R.string.notif_clear_all),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                style = MaterialTheme.typography.labelMedium,
                            )
                        }
                    }
                    IconButton(
                        onClick = onOpenSettings,
                        modifier = Modifier.testTag("open_notification_settings_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Settings,
                            contentDescription = stringResource(R.string.cd_notification_settings),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }

        // Notification list or empty state
        if (state.notifications.isEmpty()) {
            item {
                EmptyCatalogPanel(
                    title = stringResource(R.string.notif_empty_title),
                    message = stringResource(R.string.notif_empty_normal_message),
                    icon = Icons.Rounded.NotificationsNone,
                )
            }
        } else {
            items(state.notifications, key = { it.notificationId }) { notif ->
                NotificationRowCard(
                    notification = notif,
                    accent = accent,
                    onClick = { onNotificationClick(notif) },
                    onMarkRead = { onMarkRead(notif.notificationId) },
                    onDelete = { onDeleteNotification(notif.notificationId) },
                    modifier = Modifier.padding(horizontal = 16.dp),
                )
            }
        }

        // Saved Coming Soon Reminders section
        if (state.savedReminders.isNotEmpty()) {
            item {
                Spacer(Modifier.height(4.dp))
                SectionHeader(title = "Saved Coming Soon Reminders")
            }
            items(state.savedReminders, key = { "${it.profileId}:${it.contentId}" }) { reminder ->
                ReminderSummaryCard(
                    reminder = reminder,
                    accent = accent,
                    onOpen = { onOpenReminderContent(reminder.contentId) },
                    onCancel = { onCancelReminder(reminder) },
                    modifier = Modifier.padding(horizontal = 16.dp),
                )
            }
        }

        // Honest FCM / push status footer
        item {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outline),
            ) {
                Text(
                    text = if (state.isRemotePushConfigured) {
                        "Firebase project detected. Remote push delivery requires Firebase Cloud Messaging server integration."
                    } else {
                        stringResource(R.string.notif_push_note)
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(14.dp),
                )
            }
        }
    }
}

@Composable
private fun PermissionDeniedCard(
    onRequestPermission: () -> Unit,
    onOpenChannelSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("notification_permission_banner"),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(1.dp, WarningAmber.copy(alpha = 0.65f)),
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Icon(Icons.Rounded.NotificationsOff, contentDescription = null, tint = WarningAmber, modifier = Modifier.size(20.dp))
                Text(
                    text = stringResource(R.string.notif_permission_title),
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
            Text(
                text = stringResource(R.string.notif_permission_body),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = onRequestPermission,
                    modifier = Modifier.height(48.dp).testTag("request_notification_permission_button"),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                ) {
                    Text(stringResource(R.string.notif_enable_action))
                }
                OutlinedButton(
                    onClick = onOpenChannelSettings,
                    modifier = Modifier.height(48.dp).testTag("open_channel_settings_button"),
                ) {
                    Text(stringResource(R.string.notif_system_settings_action))
                }
            }
        }
    }
}

@Composable
private fun NotificationRowCard(
    notification: AppNotification,
    accent: Color,
    onClick: () -> Unit,
    onMarkRead: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val icon = iconForType(notification.type)
    val bgColor = if (notification.isRead) {
        MaterialTheme.colorScheme.surfaceContainer
    } else {
        MaterialTheme.colorScheme.surfaceContainerHigh
    }
    val borderColor = if (notification.isRead) {
        MaterialTheme.colorScheme.outline
    } else {
        accent.copy(alpha = 0.65f)
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .testTag("notification_item_${notification.notificationId}"),
        shape = RoundedCornerShape(14.dp),
        color = bgColor,
        border = BorderStroke(if (notification.isRead) 0.75.dp else 1.dp, borderColor),
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (UrlValidator.isSafeImageUrl(notification.posterUrl)) {
                AsyncImage(
                    model = notification.posterUrl,
                    contentDescription = notification.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(width = 52.dp, height = 70.dp)
                        .clip(RoundedCornerShape(8.dp)),
                )
            } else {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(accent.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(22.dp))
                }
            }

            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (!notification.isRead) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(accent),
                        )
                    }
                    Text(
                        text = notification.type.label.uppercase(),
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = accent,
                        maxLines = 1,
                    )
                    Text(
                        text = "· ${formatRelativeTime(notification.createdAtMillis)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                    )
                }
                Text(
                    text = notification.title,
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontWeight = if (notification.isRead) FontWeight.Medium else FontWeight.Bold,
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = notification.message,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (!notification.isRead) {
                        TextButton(
                            onClick = onMarkRead,
                            modifier = Modifier.height(48.dp).testTag("mark_read_${notification.notificationId}"),
                        ) {
                            Icon(Icons.Rounded.CheckCircle, contentDescription = stringResource(R.string.cd_mark_read), modifier = Modifier.size(16.dp), tint = accent)
                            Spacer(Modifier.width(4.dp))
                            Text("Mark Read", style = MaterialTheme.typography.labelSmall, color = accent)
                        }
                    }
                    Spacer(Modifier.weight(1f))
                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier.testTag("delete_notification_${notification.notificationId}"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = stringResource(R.string.cd_delete_notification),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ReminderSummaryCard(
    reminder: ComingSoonReminderEntity,
    accent: Color,
    onOpen: () -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val dateText = reminder.expectedReleaseDateMillis?.let { millis ->
        val fmt = SimpleDateFormat("dd MMM yyyy", Locale.getDefault())
        "Scheduled for ${fmt.format(Date(millis))}"
    } ?: "Saved locally · Release date TBA"

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onOpen),
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outline),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(Icons.Rounded.Schedule, contentDescription = null, tint = accent, modifier = Modifier.size(20.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(reminder.title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(dateText, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            TextButton(onClick = onCancel, modifier = Modifier.height(48.dp)) {
                Text("Cancel", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
fun NotificationSettingsScreen(
    state: NotificationCenterUiState,
    hasNotificationPermission: Boolean,
    onBack: () -> Unit,
    onRequestPermission: () -> Unit,
    onOpenChannelSettings: () -> Unit,
    onUpdatePreferences: ((ProfileNotificationPreferences) -> ProfileNotificationPreferences) -> Unit,
) {
    BackHandler(onBack = onBack)
    val prefs = state.preferences

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .testTag("notification_settings_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        if (!hasNotificationPermission) {
            item {
                PermissionDeniedCard(
                    onRequestPermission = onRequestPermission,
                    onOpenChannelSettings = onOpenChannelSettings,
                )
            }
        }

        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)),
            ) {
                NotificationToggleRow(
                    title = "All Notifications",
                    subtitle = "Master control for all app notifications",
                    checked = prefs.masterEnabled,
                    enabled = true,
                    testTag = "toggle_notif_master",
                    onCheckedChange = { enabled ->
                        onUpdatePreferences { it.copy(masterEnabled = enabled) }
                    },
                )
            }
        }

        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outline),
            ) {
                Column {
                    NotificationToggleRow(
                        title = "New Movie Alerts",
                        subtitle = "When new production movies are published",
                        checked = prefs.newMoviesEnabled,
                        enabled = prefs.masterEnabled,
                        testTag = "toggle_notif_movies",
                        onCheckedChange = { onUpdatePreferences { p -> p.copy(newMoviesEnabled = it) } },
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
                    NotificationToggleRow(
                        title = "New Series Alerts",
                        subtitle = "When new series premiere in the catalog",
                        checked = prefs.newSeriesEnabled,
                        enabled = prefs.masterEnabled,
                        testTag = "toggle_notif_series",
                        onCheckedChange = { onUpdatePreferences { p -> p.copy(newSeriesEnabled = it) } },
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
                    NotificationToggleRow(
                        title = "New Episode Alerts",
                        subtitle = "New episodes for series saved in My List",
                        checked = prefs.newEpisodesEnabled,
                        enabled = prefs.masterEnabled,
                        testTag = "toggle_notif_episodes",
                        onCheckedChange = { onUpdatePreferences { p -> p.copy(newEpisodesEnabled = it) } },
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
                    NotificationToggleRow(
                        title = "Coming Soon Reminders",
                        subtitle = "Local alerts on verified release dates",
                        checked = prefs.comingSoonEnabled,
                        enabled = prefs.masterEnabled,
                        testTag = "toggle_notif_coming_soon",
                        onCheckedChange = { onUpdatePreferences { p -> p.copy(comingSoonEnabled = it) } },
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
                    NotificationToggleRow(
                        title = "My List Updates",
                        subtitle = "Availability updates for saved watchlist items",
                        checked = prefs.myListUpdatesEnabled,
                        enabled = prefs.masterEnabled,
                        testTag = "toggle_notif_my_list",
                        onCheckedChange = { onUpdatePreferences { p -> p.copy(myListUpdatesEnabled = it) } },
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
                    NotificationToggleRow(
                        title = "Continue Watching Reminders",
                        subtitle = "One reminder 24h after pausing an unfinished title",
                        checked = prefs.continueWatchingEnabled,
                        enabled = prefs.masterEnabled,
                        testTag = "toggle_notif_continue",
                        onCheckedChange = { onUpdatePreferences { p -> p.copy(continueWatchingEnabled = it) } },
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
                    NotificationToggleRow(
                        title = "Important App Announcements",
                        subtitle = "Service notices and official MS Masih Play updates",
                        checked = prefs.announcementsEnabled,
                        enabled = prefs.masterEnabled,
                        testTag = "toggle_notif_announcements",
                        onCheckedChange = { onUpdatePreferences { p -> p.copy(announcementsEnabled = it) } },
                    )
                }
            }
        }

        item {
            OutlinedButton(
                onClick = onOpenChannelSettings,
                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("settings_open_channels_button"),
            ) {
                Icon(Icons.Rounded.NotificationsActive, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.notif_system_settings_action))
            }
        }

        item {
            Text(
                text = "Preferences are saved locally on this device.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun NotificationToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    enabled: Boolean,
    testTag: String,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = enabled) { onCheckedChange(!checked) }
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Switch(
            checked = checked && enabled,
            onCheckedChange = onCheckedChange,
            enabled = enabled,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = MaterialTheme.colorScheme.primary,
            ),
        )
    }
}

private fun iconForType(type: NotificationType): ImageVector = when (type) {
    NotificationType.NEW_MOVIE -> Icons.Rounded.Movie
    NotificationType.NEW_SERIES -> Icons.Rounded.LiveTv
    NotificationType.NEW_EPISODE -> Icons.Rounded.LiveTv
    NotificationType.COMING_SOON -> Icons.Rounded.Schedule
    NotificationType.WATCHLIST_UPDATE -> Icons.Rounded.Bookmark
    NotificationType.CONTINUE_WATCHING -> Icons.Rounded.PlayCircle
    NotificationType.ANNOUNCEMENT -> Icons.Rounded.Campaign
}

private fun formatRelativeTime(timestampMillis: Long): String {
    if (timestampMillis <= 0L) return "Just now"
    return DateUtils.getRelativeTimeSpanString(
        timestampMillis,
        System.currentTimeMillis(),
        DateUtils.MINUTE_IN_MILLIS,
    ).toString()
}
