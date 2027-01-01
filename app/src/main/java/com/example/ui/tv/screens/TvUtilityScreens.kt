package com.example.ui.tv.screens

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Assessment
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Devices
import androidx.compose.material.icons.rounded.DownloadForOffline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.MailOutline
import androidx.compose.material.icons.rounded.MarkEmailUnread
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Tv
import com.example.domain.model.DeviceManagementSnapshot
import com.example.domain.model.DeviceSession
import com.example.domain.model.DownloadStatus
import com.example.domain.model.FaqCategory
import com.example.domain.model.HelpSupportContent
import com.example.domain.model.ProfileNotificationPreferences
import com.example.domain.model.ProfilePolicy
import com.example.domain.model.TvMultiDevicePolicy
import com.example.ui.screens.DeviceDetailsDialog
import com.example.ui.components.BuiltInAvatars
import com.example.ui.components.ProfileAvatarBadge
import com.example.ui.theme.ElevatedGraphiteNavy
import com.example.ui.theme.GraphiteNavy
import com.example.ui.theme.LogoBlue
import com.example.ui.theme.LogoBlueHighlight
import com.example.ui.theme.LogoOrange
import com.example.ui.theme.LogoRed
import com.example.ui.theme.MetallicSilver
import com.example.ui.theme.NavyDivider
import com.example.ui.theme.PureCrispWhite
import com.example.ui.theme.SoftSilver
import com.example.ui.tv.tvFocusHighlight
import com.example.ui.viewmodel.DownloadsUiState
import com.example.ui.viewmodel.NotificationCenterUiState
import com.example.ui.viewmodel.ProfileUiState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
internal fun TvSubScreenHeader(
    title: String,
    subtitle: String,
    onBack: () -> Unit,
    testTag: String,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        IconButton(
            onClick = onBack,
            modifier = Modifier
                .size(48.dp)
                .clip(RoundedCornerShape(12.dp))
                .tvFocusHighlight(shape = RoundedCornerShape(12.dp), focusedScale = 1.06f)
                .testTag("${testTag}_back_button"),
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = "Back",
                tint = MetallicSilver,
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                color = MetallicSilver,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = SoftSilver,
            )
        }
    }
}

@Composable
internal fun TvNoticeBanner(
    text: String,
    testTag: String,
) {
    Surface(
        color = LogoOrange.copy(alpha = 0.14f),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, LogoOrange.copy(alpha = 0.55f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag(testTag),
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(Icons.Rounded.Info, contentDescription = null, tint = LogoOrange, modifier = Modifier.size(20.dp))
            Text(
                text = text,
                style = MaterialTheme.typography.bodySmall,
                color = MetallicSilver,
            )
        }
    }
}

/**
 * TV-friendly Offline Downloads screen reusing shared DownloadsUiState & DownloadRepository.
 */
@Composable
fun TvDownloadsScreen(
    state: DownloadsUiState,
    onBack: () -> Unit,
    onPlayDownload: (contentId: String) -> Unit,
    onPauseDownload: (contentId: String) -> Unit,
    onResumeDownload: (contentId: String) -> Unit,
    onDeleteDownload: (contentId: String) -> Unit,
    onPauseAll: () -> Unit,
    onResumeAll: () -> Unit,
    onDeleteAll: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var confirmDeleteAll by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("tv_downloads_screen"),
        contentPadding = PaddingValues(horizontal = 24.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            TvSubScreenHeader(
                title = "Downloads",
                subtitle = if (state.networkSnapshot.isOffline) {
                    "Offline Mode · Showing verified local downloads"
                } else {
                    "${state.downloads.size} item(s) · ${if (state.wifiOnlyDownloads) "Wi-Fi Only" else "Any Network"}"
                },
                onBack = onBack,
                testTag = "tv_downloads",
            )
        }

        if (state.downloads.isNotEmpty()) {
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    item {
                        TvFilterPill(
                            label = "Pause All",
                            selected = false,
                            onClick = onPauseAll,
                            testTag = "tv_downloads_pause_all",
                        )
                    }
                    item {
                        TvFilterPill(
                            label = "Resume All",
                            selected = false,
                            onClick = onResumeAll,
                            testTag = "tv_downloads_resume_all",
                        )
                    }
                    item {
                        TvFilterPill(
                            label = "Delete All",
                            selected = false,
                            onClick = { confirmDeleteAll = true },
                            testTag = "tv_downloads_delete_all",
                        )
                    }
                }
            }
        }

        if (state.downloads.isEmpty()) {
            item {
                Surface(
                    color = GraphiteNavy,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, NavyDivider),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(28.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            Icons.Rounded.DownloadForOffline,
                            contentDescription = null,
                            tint = LogoBlueHighlight,
                            modifier = Modifier.size(34.dp),
                        )
                        Text(
                            text = "No offline downloads on this device",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = MetallicSilver,
                        )
                        Text(
                            text = "Only rights-cleared titles with an authorized HTTPS stream URL can be downloaded for offline playback.",
                            style = MaterialTheme.typography.bodySmall,
                            color = SoftSilver,
                        )
                    }
                }
            }
        } else {
            items(state.downloads, key = { it.contentId }) { item ->
                val isCompleted = item.status == DownloadStatus.COMPLETED && item.isVerified
                val isActive = item.status == DownloadStatus.DOWNLOADING || item.status == DownloadStatus.QUEUED
                Surface(
                    color = GraphiteNavy,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, NavyDivider),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("tv_download_item_${item.contentId}"),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = item.title,
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = MetallicSilver,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = buildString {
                                        append(item.status.raw.replaceFirstChar { it.uppercase() })
                                        if (item.qualityLabel.isNotBlank()) append(" · ${item.qualityLabel}")
                                        if (!item.errorMessage.isNullOrBlank()) append(" · ${item.errorMessage}")
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = SoftSilver,
                                )
                            }
                            if (isCompleted) {
                                TvActionChip(
                                    label = "Play",
                                    icon = Icons.Rounded.PlayArrow,
                                    onClick = { onPlayDownload(item.contentId) },
                                    testTag = "tv_download_play_${item.contentId}",
                                )
                            } else if (isActive) {
                                TvActionChip(
                                    label = "Pause",
                                    icon = Icons.Rounded.Pause,
                                    onClick = { onPauseDownload(item.contentId) },
                                    testTag = "tv_download_pause_${item.contentId}",
                                )
                            } else {
                                TvActionChip(
                                    label = "Resume",
                                    icon = Icons.Rounded.PlayArrow,
                                    onClick = { onResumeDownload(item.contentId) },
                                    testTag = "tv_download_resume_${item.contentId}",
                                )
                            }
                            TvActionChip(
                                label = "Remove",
                                icon = Icons.Rounded.Delete,
                                onClick = { onDeleteDownload(item.contentId) },
                                testTag = "tv_download_delete_${item.contentId}",
                            )
                        }
                        if (!isCompleted && item.progressFraction > 0f) {
                            LinearProgressIndicator(
                                progress = { item.progressFraction.coerceIn(0f, 1f) },
                                color = LogoBlue,
                                trackColor = NavyDivider,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                }
            }
        }
    }

    if (confirmDeleteAll) {
        TvConfirmDialog(
            title = "Delete all downloads?",
            message = "Remove all downloaded files stored on this TV device? This cannot be undone.",
            confirmLabel = "Delete All",
            onConfirm = {
                confirmDeleteAll = false
                onDeleteAll()
            },
            onDismiss = { confirmDeleteAll = false },
        )
    }
}

/**
 * TV-friendly Notification Center reusing NotificationViewModel & Room notification_preferences.
 */
private val TvPrimaryNotificationCategories = listOf(
    com.example.domain.model.NotificationType.NEW_MOVIE,
    com.example.domain.model.NotificationType.NEW_SERIES,
    com.example.domain.model.NotificationType.NEW_EPISODE,
    com.example.domain.model.NotificationType.CONTINUE_WATCHING,
    com.example.domain.model.NotificationType.ANNOUNCEMENT,
    com.example.domain.model.NotificationType.CONTENT_UPDATE,
    com.example.domain.model.NotificationType.ACCOUNT_IMPORTANT,
)

@Composable
fun TvNotificationsScreen(
    state: NotificationCenterUiState,
    onBack: () -> Unit,
    onMarkAsRead: (String) -> Unit,
    onMarkAllRead: () -> Unit,
    onDelete: (String) -> Unit,
    onClearAll: () -> Unit,
    onOpenTarget: (String) -> Unit,
    onUpdatePreferences: ((ProfileNotificationPreferences) -> ProfileNotificationPreferences) -> Unit,
    modifier: Modifier = Modifier,
    onMarkAsUnread: (String) -> Unit = {},
    onSelectReadFilter: (com.example.domain.model.NotificationReadFilter) -> Unit = {},
    onSelectCategory: (com.example.domain.model.NotificationType?) -> Unit = {},
    onOpenSettings: () -> Unit = {},
    onOpenReminderContent: (String) -> Unit = onOpenTarget,
    onCancelReminder: (com.example.data.local.ComingSoonReminderEntity) -> Unit = {},
    onDismissError: () -> Unit = {},
    onNotificationSelected: ((com.example.domain.model.AppNotification) -> Unit)? = null,
) {
    var confirmClear by remember { mutableStateOf(false) }
    val visibleNotifications = if (
        state.selectedReadFilter == com.example.domain.model.NotificationReadFilter.ALL &&
        state.selectedCategory == null
    ) {
        state.notifications
    } else {
        state.filteredNotifications
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("tv_notifications_screen"),
        contentPadding = PaddingValues(horizontal = 24.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            TvSubScreenHeader(
                title = "Notifications",
                subtitle = "${state.unreadCount} unread alert(s) · Single unified profile",
                onBack = onBack,
                testTag = "tv_notifications",
            )
        }

        if (!state.errorMessage.isNullOrBlank()) {
            item {
                TvNoticeBanner(
                    text = state.errorMessage,
                    testTag = "tv_notifications_error_banner",
                )
            }
            item {
                TvFilterPill(
                    label = "Dismiss Error",
                    selected = false,
                    onClick = onDismissError,
                    testTag = "tv_notif_dismiss_error",
                )
            }
        }

        if (!state.isRemotePushConfigured) {
            item {
                TvNoticeBanner(
                    text = "Local notifications and saved alerts are active on this device. Remote push notifications (FCM) require connecting the live backend.",
                    testTag = "tv_notifications_local_notice",
                )
            }
        }

        item {
            TvSwitchRow(
                title = "Release & App Notifications",
                subtitle = "Master switch shared with Profile & Mobile Notification Settings",
                checked = state.preferences.masterEnabled,
                onCheckedChange = { enabled -> onUpdatePreferences { it.copy(masterEnabled = enabled) } },
                testTag = "tv_notif_master_toggle",
            )
        }

        // Read state filter pills + Mark All Read / Clear All / Notification Settings actions
        item {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.testTag("tv_notif_read_filter_row"),
            ) {
                items(com.example.domain.model.NotificationReadFilter.entries) { filter ->
                    val count = when (filter) {
                        com.example.domain.model.NotificationReadFilter.ALL -> state.notifications.size
                        com.example.domain.model.NotificationReadFilter.UNREAD -> state.unreadCount
                        com.example.domain.model.NotificationReadFilter.READ -> state.readCount
                    }
                    TvFilterPill(
                        label = "${filter.label} ($count)",
                        selected = state.selectedReadFilter == filter,
                        onClick = { onSelectReadFilter(filter) },
                        testTag = "tv_notif_filter_${filter.name.lowercase()}",
                    )
                }
                item {
                    TvActionChip(
                        label = "Settings",
                        icon = Icons.Rounded.Settings,
                        onClick = onOpenSettings,
                        testTag = "tv_notif_open_settings",
                    )
                }
                if (state.unreadCount > 0) {
                    item {
                        TvFilterPill(
                            label = "Mark All Read",
                            selected = false,
                            onClick = onMarkAllRead,
                            testTag = "tv_notif_mark_all_read",
                        )
                    }
                }
                if (state.notifications.isNotEmpty()) {
                    item {
                        TvFilterPill(
                            label = "Clear All",
                            selected = false,
                            onClick = { confirmClear = true },
                            testTag = "tv_notif_clear_all",
                        )
                    }
                }
            }
        }

        // Category filter pills
        item {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.testTag("tv_notif_category_filter_row"),
            ) {
                item {
                    TvFilterPill(
                        label = "All Categories",
                        selected = state.selectedCategory == null,
                        onClick = { onSelectCategory(null) },
                        testTag = "tv_notif_category_all",
                    )
                }
                items(TvPrimaryNotificationCategories) { category ->
                    TvFilterPill(
                        label = category.label,
                        selected = state.selectedCategory == category,
                        onClick = { onSelectCategory(category) },
                        testTag = "tv_notif_category_${category.raw.lowercase()}",
                    )
                }
            }
        }

        when {
            state.isLoading -> {
                item {
                    Surface(
                        color = GraphiteNavy,
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, NavyDivider),
                        modifier = Modifier.fillMaxWidth().testTag("tv_notifications_loading"),
                    ) {
                        Text(
                            text = "Loading notifications…",
                            style = MaterialTheme.typography.bodyMedium,
                            color = SoftSilver,
                            modifier = Modifier.padding(24.dp),
                        )
                    }
                }
            }

            visibleNotifications.isEmpty() -> {
                val emptyTitle = when {
                    state.notifications.isEmpty() -> "You're all caught up"
                    state.selectedCategory != null -> "No matching notifications"
                    state.selectedReadFilter == com.example.domain.model.NotificationReadFilter.UNREAD -> "No unread notifications"
                    else -> "No read notifications"
                }
                val emptyMessage = when {
                    state.notifications.isEmpty() ->
                        "Release alerts, reminders, and announcements appear here once recorded on this device or synced from the live backend."
                    state.selectedCategory != null ->
                        "No notifications match the selected category filter."
                    state.selectedReadFilter == com.example.domain.model.NotificationReadFilter.UNREAD ->
                        "All of your saved notifications have been read."
                    else ->
                        "Notifications you open or mark as read appear here."
                }
                item {
                    Surface(
                        color = GraphiteNavy,
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, NavyDivider),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(28.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                Icons.Rounded.Notifications,
                                contentDescription = null,
                                tint = LogoBlueHighlight,
                                modifier = Modifier.size(34.dp),
                            )
                            Text(
                                text = emptyTitle,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = MetallicSilver,
                            )
                            Text(
                                text = emptyMessage,
                                style = MaterialTheme.typography.bodySmall,
                                color = SoftSilver,
                            )
                        }
                    }
                }
            }

            else -> {
                items(visibleNotifications, key = { it.notificationId }) { notif ->
                    val timeLabel = android.text.format.DateUtils.getRelativeTimeSpanString(
                        notif.createdAtMillis.coerceAtLeast(1L),
                        System.currentTimeMillis(),
                        android.text.format.DateUtils.MINUTE_IN_MILLIS,
                    ).toString()

                    Surface(
                        color = if (notif.isRead) GraphiteNavy else ElevatedGraphiteNavy,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, if (notif.isRead) NavyDivider else LogoBlue),
                        modifier = Modifier
                            .fillMaxWidth()
                            .tvFocusHighlight(shape = RoundedCornerShape(14.dp), focusedScale = 1.01f)
                            .clickable {
                                if (onNotificationSelected != null) {
                                    onNotificationSelected(notif)
                                } else {
                                    onMarkAsRead(notif.notificationId)
                                    val target = notif.targetContentId ?: notif.targetSeriesId
                                    if (!target.isNullOrBlank()) {
                                        onOpenTarget(target)
                                    }
                                }
                            }
                            .testTag("tv_notif_item_${notif.notificationId}"),
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    if (!notif.isRead) {
                                        Box(
                                            modifier = Modifier
                                                .size(8.dp)
                                                .clip(androidx.compose.foundation.shape.CircleShape)
                                                .background(LogoBlueHighlight),
                                        )
                                    }
                                    Text(
                                        text = notif.type.label.uppercase(),
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = LogoBlueHighlight,
                                    )
                                    Text(
                                        text = "· $timeLabel",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = SoftSilver,
                                    )
                                }
                                Text(
                                    text = notif.title,
                                    style = MaterialTheme.typography.titleSmall.copy(
                                        fontWeight = if (notif.isRead) FontWeight.Medium else FontWeight.Bold,
                                    ),
                                    color = MetallicSilver,
                                )
                                Text(
                                    text = notif.message,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = SoftSilver,
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (!notif.isRead) {
                                    TvActionChip(
                                        label = "Read",
                                        icon = Icons.Rounded.CheckCircle,
                                        onClick = { onMarkAsRead(notif.notificationId) },
                                        testTag = "tv_notif_mark_read_${notif.notificationId}",
                                    )
                                } else {
                                    TvActionChip(
                                        label = "Unread",
                                        icon = Icons.Rounded.MarkEmailUnread,
                                        onClick = { onMarkAsUnread(notif.notificationId) },
                                        testTag = "tv_notif_mark_unread_${notif.notificationId}",
                                    )
                                }
                                TvActionChip(
                                    label = "Delete",
                                    icon = Icons.Rounded.Delete,
                                    onClick = { onDelete(notif.notificationId) },
                                    testTag = "tv_notif_delete_${notif.notificationId}",
                                )
                            }
                        }
                    }
                }
            }
        }

        // Saved Coming Soon Reminders section
        if (state.savedReminders.isNotEmpty()) {
            item {
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Saved Coming Soon Reminders",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = MetallicSilver,
                    modifier = Modifier.testTag("tv_notif_reminders_header"),
                )
            }
            items(state.savedReminders, key = { "tv_rem_${it.profileId}:${it.contentId}" }) { reminder ->
                val dateText = reminder.expectedReleaseDateMillis?.let { millis ->
                    val fmt = java.text.SimpleDateFormat("dd MMM yyyy", java.util.Locale.getDefault())
                    "Scheduled for ${fmt.format(java.util.Date(millis))}"
                } ?: "Saved locally · Release date TBA"
                Surface(
                    color = GraphiteNavy,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, NavyDivider),
                    modifier = Modifier
                        .fillMaxWidth()
                        .tvFocusHighlight(shape = RoundedCornerShape(14.dp), focusedScale = 1.01f)
                        .clickable { onOpenReminderContent(reminder.contentId) }
                        .testTag("tv_notif_reminder_${reminder.contentId}"),
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Schedule,
                            contentDescription = null,
                            tint = LogoBlueHighlight,
                            modifier = Modifier.size(22.dp),
                        )
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = reminder.title,
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = MetallicSilver,
                            )
                            Text(
                                text = dateText,
                                style = MaterialTheme.typography.bodySmall,
                                color = SoftSilver,
                            )
                        }
                        TvActionChip(
                            label = "Cancel",
                            icon = Icons.Rounded.Close,
                            onClick = { onCancelReminder(reminder) },
                            testTag = "tv_notif_cancel_reminder_${reminder.contentId}",
                        )
                    }
                }
            }
        }
    }

    if (confirmClear) {
        TvConfirmDialog(
            title = "Clear all notifications?",
            message = "Remove all notification entries stored on this device?",
            confirmLabel = "Clear All",
            onConfirm = {
                confirmClear = false
                onClearAll()
            },
            onDismiss = { confirmClear = false },
        )
    }
}

/**
 * Dedicated Android TV Notification Settings screen matching all 9 category toggles on mobile.
 * Reuses NotificationViewModel & shared Room notification_preferences.
 */
@Composable
fun TvNotificationSettingsScreen(
    state: NotificationCenterUiState,
    onBack: () -> Unit,
    onUpdatePreferences: ((ProfileNotificationPreferences) -> ProfileNotificationPreferences) -> Unit,
    modifier: Modifier = Modifier,
) {
    val prefs = state.preferences

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("tv_notification_settings_screen"),
        contentPadding = PaddingValues(horizontal = 24.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            TvSubScreenHeader(
                title = "Notification Settings",
                subtitle = "Shared with mobile preferences · Stored locally on this device",
                onBack = onBack,
                testTag = "tv_notification_settings",
            )
        }

        item {
            TvSwitchRow(
                title = "All Notifications",
                subtitle = "Master control for content and reminder notifications",
                checked = prefs.masterEnabled,
                onCheckedChange = { enabled -> onUpdatePreferences { it.copy(masterEnabled = enabled) } },
                testTag = "tv_toggle_notif_master",
            )
        }

        item {
            TvSwitchRow(
                title = "New Movie Alerts",
                subtitle = "When new production movies are published",
                checked = prefs.newMoviesEnabled && prefs.masterEnabled,
                enabled = prefs.masterEnabled,
                onCheckedChange = { onUpdatePreferences { p -> p.copy(newMoviesEnabled = it) } },
                testTag = "tv_toggle_notif_movies",
            )
        }
        item {
            TvSwitchRow(
                title = "New Series Alerts",
                subtitle = "When new series premiere in the catalog",
                checked = prefs.newSeriesEnabled && prefs.masterEnabled,
                enabled = prefs.masterEnabled,
                onCheckedChange = { onUpdatePreferences { p -> p.copy(newSeriesEnabled = it) } },
                testTag = "tv_toggle_notif_series",
            )
        }
        item {
            TvSwitchRow(
                title = "New Episode Alerts",
                subtitle = "New episodes for series saved in My List",
                checked = prefs.newEpisodesEnabled && prefs.masterEnabled,
                enabled = prefs.masterEnabled,
                onCheckedChange = { onUpdatePreferences { p -> p.copy(newEpisodesEnabled = it) } },
                testTag = "tv_toggle_notif_episodes",
            )
        }
        item {
            TvSwitchRow(
                title = "Coming Soon Reminders",
                subtitle = "Local alerts on verified release dates",
                checked = prefs.comingSoonEnabled && prefs.masterEnabled,
                enabled = prefs.masterEnabled,
                onCheckedChange = { onUpdatePreferences { p -> p.copy(comingSoonEnabled = it) } },
                testTag = "tv_toggle_notif_coming_soon",
            )
        }
        item {
            TvSwitchRow(
                title = "My List Updates",
                subtitle = "Availability updates for saved watchlist items",
                checked = prefs.myListUpdatesEnabled && prefs.masterEnabled,
                enabled = prefs.masterEnabled,
                onCheckedChange = { onUpdatePreferences { p -> p.copy(myListUpdatesEnabled = it) } },
                testTag = "tv_toggle_notif_my_list",
            )
        }
        item {
            TvSwitchRow(
                title = "Continue Watching Reminders",
                subtitle = "One reminder 24h after pausing an unfinished title",
                checked = prefs.continueWatchingEnabled && prefs.masterEnabled,
                enabled = prefs.masterEnabled,
                onCheckedChange = { onUpdatePreferences { p -> p.copy(continueWatchingEnabled = it) } },
                testTag = "tv_toggle_notif_continue",
            )
        }
        item {
            TvSwitchRow(
                title = "Content Updates",
                subtitle = "Audio, subtitle, video quality, and catalog updates",
                checked = prefs.contentUpdatesEnabled && prefs.masterEnabled,
                enabled = prefs.masterEnabled,
                onCheckedChange = { onUpdatePreferences { p -> p.copy(contentUpdatesEnabled = it) } },
                testTag = "tv_toggle_notif_content_updates",
            )
        }
        item {
            TvSwitchRow(
                title = "Platform Announcements",
                subtitle = "Service notices and official MS Masih Play updates",
                checked = prefs.announcementsEnabled && prefs.masterEnabled,
                enabled = prefs.masterEnabled,
                onCheckedChange = { onUpdatePreferences { p -> p.copy(announcementsEnabled = it) } },
                testTag = "tv_toggle_notif_announcements",
            )
        }
        item {
            TvSwitchRow(
                title = "Important Account Alerts",
                subtitle = "Critical account and security notices (active even if content alerts are muted)",
                checked = prefs.accountNotificationsEnabled,
                enabled = true,
                onCheckedChange = { onUpdatePreferences { p -> p.copy(accountNotificationsEnabled = it) } },
                testTag = "tv_toggle_notif_account_important",
            )
        }
    }
}

/**
 * TV-friendly Help & Support screen reusing HelpSupportContent FAQs, Help Topics, and About info.
 */
@Composable
fun TvHelpSupportScreen(
    playbackReportCount: Int,
    appVersion: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    supportMessageCount: Int = 0,
    onOpenPlaybackReports: () -> Unit = {},
    onOpenReportIssue: () -> Unit = {},
    onOpenContactSupport: () -> Unit = {},
) {
    var selectedCategory by remember { mutableStateOf<FaqCategory?>(null) }
    var expandedFaqId by remember { mutableStateOf<String?>(null) }
    var expandedTopicId by remember { mutableStateOf<String?>(null) }
    val filteredFaqs = remember(selectedCategory) { HelpSupportContent.faqsForCategory(selectedCategory) }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("tv_help_support_screen"),
        contentPadding = PaddingValues(horizontal = 24.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            TvSubScreenHeader(
                title = "Help & Support",
                subtitle = "${HelpSupportContent.PLATFORM_NAME} · ${HelpSupportContent.PRODUCTION_BRAND}",
                onBack = onBack,
                testTag = "tv_help_support",
            )
        }

        item {
            TvNoticeBanner(
                text = "Local-only support mode: $playbackReportCount playback report(s) and $supportMessageCount support draft(s) are saved on this TV only. Nothing is delivered to a support team until backend integration.",
                testTag = "tv_help_local_notice",
            )
        }

        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                item {
                    TvActionChip(
                        label = "Playback Reports ($playbackReportCount)",
                        icon = Icons.Rounded.Assessment,
                        onClick = onOpenPlaybackReports,
                        testTag = "tv_help_open_playback_reports",
                    )
                }
                item {
                    TvActionChip(
                        label = "Report Playback Issue",
                        icon = Icons.Rounded.Flag,
                        onClick = onOpenReportIssue,
                        testTag = "tv_help_open_report_issue",
                    )
                }
                item {
                    TvActionChip(
                        label = "Contact Support Drafts ($supportMessageCount)",
                        icon = Icons.Rounded.MailOutline,
                        onClick = onOpenContactSupport,
                        testTag = "tv_help_open_contact_support",
                    )
                }
            }
        }

        item {
            Text(
                text = "Frequently Asked Questions",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = MetallicSilver,
            )
        }

        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    TvFilterPill(
                        label = "All",
                        selected = selectedCategory == null,
                        onClick = { selectedCategory = null },
                        testTag = "tv_help_cat_all",
                    )
                }
                items(FaqCategory.entries) { category ->
                    TvFilterPill(
                        label = category.label,
                        selected = selectedCategory == category,
                        onClick = { selectedCategory = category },
                        testTag = "tv_help_cat_${category.id}",
                    )
                }
            }
        }

        items(filteredFaqs, key = { it.id }) { faq ->
            val isExpanded = expandedFaqId == faq.id
            Surface(
                color = GraphiteNavy,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, if (isExpanded) LogoBlue else NavyDivider),
                modifier = Modifier
                    .fillMaxWidth()
                    .tvFocusHighlight(shape = RoundedCornerShape(14.dp), focusedScale = 1.01f)
                    .clickable { expandedFaqId = if (isExpanded) null else faq.id }
                    .testTag("tv_faq_item_${faq.id}"),
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = faq.question,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = MetallicSilver,
                            modifier = Modifier.weight(1f),
                        )
                        Icon(
                            imageVector = if (isExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                            contentDescription = if (isExpanded) "Collapse answer" else "Expand answer",
                            tint = LogoBlueHighlight,
                        )
                    }
                    if (isExpanded) {
                        Text(
                            text = faq.answer,
                            style = MaterialTheme.typography.bodySmall,
                            color = SoftSilver,
                        )
                    }
                }
            }
        }

        item {
            Spacer(Modifier.height(6.dp))
            Text(
                text = "Help Guides",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = MetallicSilver,
            )
        }

        items(HelpSupportContent.helpTopics, key = { it.id }) { topic ->
            val isExpanded = expandedTopicId == topic.id
            Surface(
                color = GraphiteNavy,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, if (isExpanded) LogoBlue else NavyDivider),
                modifier = Modifier
                    .fillMaxWidth()
                    .tvFocusHighlight(shape = RoundedCornerShape(14.dp), focusedScale = 1.01f)
                    .clickable { expandedTopicId = if (isExpanded) null else topic.id }
                    .testTag("tv_help_topic_${topic.id}"),
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(topic.title, style = MaterialTheme.typography.titleSmall, color = MetallicSilver)
                            Text(topic.summary, style = MaterialTheme.typography.bodySmall, color = SoftSilver)
                        }
                        Icon(
                            imageVector = if (isExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                            contentDescription = if (isExpanded) "Collapse guide" else "Expand guide",
                            tint = LogoBlueHighlight,
                        )
                    }
                    if (isExpanded) {
                        topic.steps.forEachIndexed { idx, step ->
                            Text(
                                text = "${idx + 1}. $step",
                                style = MaterialTheme.typography.bodySmall,
                                color = MetallicSilver,
                            )
                        }
                    }
                }
            }
        }

        item {
            Surface(
                color = ElevatedGraphiteNavy,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, NavyDivider),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "About ${HelpSupportContent.PLATFORM_NAME}",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = MetallicSilver,
                    )
                    Text(
                        text = "${HelpSupportContent.PRODUCTION_BRAND} · Founder & Owner: ${HelpSupportContent.FOUNDER_NAME} · Version $appVersion",
                        style = MaterialTheme.typography.bodySmall,
                        color = SoftSilver,
                    )
                }
            }
        }
    }
}

/**
 * TV-friendly Manage Devices screen reusing DeviceManagementSnapshot.
 * Shows only real local device records — never fabricates remote devices or remote sign-out.
 */
@Composable
fun TvManageDevicesScreen(
    snapshot: DeviceManagementSnapshot,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
    onRenameDevice: (deviceId: String, newName: String) -> Unit,
    onRemoveDevice: (String) -> Unit = {},
    onSignOutDevice: (String) -> Unit = {},
    onSignOutOtherDevices: () -> Unit = {},
    onOpenTvActivation: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    var pendingDetails by remember { mutableStateOf<DeviceSession?>(null) }
    var pendingRemoval by remember { mutableStateOf<DeviceSession?>(null) }
    var pendingSignOut by remember { mutableStateOf<DeviceSession?>(null) }
    var pendingSignOutOthers by remember { mutableStateOf(false) }
    var renamingDeviceId by remember { mutableStateOf<String?>(null) }
    var renameDraft by remember { mutableStateOf("") }
    val dateFormat = remember { SimpleDateFormat("MMM d, yyyy · h:mm a", Locale.getDefault()) }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("tv_manage_devices_screen"),
        contentPadding = PaddingValues(horizontal = 24.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            val scopeTag = when {
                snapshot.isCloudSynced && snapshot.accountBinding is com.example.domain.model.AccountSessionBinding.Authenticated ->
                    "Account Session Registry"
                snapshot.accountBinding is com.example.domain.model.AccountSessionBinding.Authenticated ->
                    "Signed In · Local Only"
                else ->
                    "Guest Mode · Local"
            }
            val countText = if (TvMultiDevicePolicy.shouldShowDeviceLimit(snapshot.maxDevicesLimit)) {
                "${snapshot.sessions.size}/${snapshot.maxDevicesLimit} registered device(s)"
            } else if (snapshot.isCloudSynced) {
                "${snapshot.sessions.size} registered device(s)"
            } else {
                "${snapshot.sessions.size} local device record(s)"
            }
            TvSubScreenHeader(
                title = "Manage Devices",
                subtitle = "$countText · $scopeTag",
                onBack = onBack,
                testTag = "tv_manage_devices",
            )
        }

        item {
            TvNoticeBanner(
                text = snapshot.statusNote,
                testTag = "tv_devices_local_notice",
            )
        }

        item {
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TvActionChip(
                    label = "Refresh Device Info",
                    icon = Icons.Rounded.Refresh,
                    onClick = onRefresh,
                    testTag = "tv_devices_refresh_button",
                )
                TvActionChip(
                    label = "TV Activation",
                    icon = Icons.Rounded.Tv,
                    onClick = onOpenTvActivation,
                    testTag = "tv_devices_activation_button",
                )
                if (snapshot.canSignOutOtherDevices) {
                    TvActionChip(
                        label = "Sign Out Other Devices",
                        icon = Icons.Rounded.Close,
                        onClick = { pendingSignOutOthers = true },
                        testTag = "tv_devices_signout_others_button",
                    )
                }
            }
        }

        items(snapshot.sessions, key = { it.deviceId }) { device ->
            val canRemove = TvMultiDevicePolicy.canRemoveDevice(device, snapshot.isCloudSynced)
            val canSignOut = TvMultiDevicePolicy.canSignOutRemotely(device, snapshot.isRemoteAuthAvailable)
            Surface(
                color = GraphiteNavy,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, if (device.isCurrentDevice) LogoBlue else NavyDivider),
                modifier = Modifier
                    .fillMaxWidth()
                    .tvFocusHighlight(shape = RoundedCornerShape(16.dp), focusedScale = 1.01f)
                    .clickable { pendingDetails = device }
                    .testTag("tv_device_card_${device.deviceId}"),
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Devices,
                            contentDescription = null,
                            tint = if (device.isCurrentDevice) LogoBlueHighlight else SoftSilver,
                            modifier = Modifier.size(30.dp),
                        )
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = buildString {
                                    append(device.deviceName)
                                    if (device.isCurrentDevice) append(" · This Device")
                                },
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = MetallicSilver,
                            )
                            Text(
                                text = "${device.platform.label} · ${device.deviceModel.ifBlank { "Android TV" }} · ${device.osVersion}",
                                style = MaterialTheme.typography.bodySmall,
                                color = SoftSilver,
                            )
                            Text(
                                text = buildString {
                                    if (device.appVersion.isNotBlank()) append("App v${device.appVersion} · ")
                                    append(if (device.isLocalRecord) "Local Only" else device.status.label)
                                    if (device.hasLastActiveTimestamp) {
                                        append(" · Last active: ")
                                        append(dateFormat.format(Date(device.lastActiveEpochMs)))
                                    }
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = SoftSilver,
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        TvActionChip(
                            label = "Details",
                            icon = Icons.Rounded.Info,
                            onClick = { pendingDetails = device },
                            testTag = "tv_device_details_${device.deviceId}",
                        )
                        TvActionChip(
                            label = "Rename",
                            icon = Icons.Rounded.Edit,
                            onClick = {
                                renamingDeviceId = device.deviceId
                                renameDraft = device.deviceName
                            },
                            testTag = "tv_device_rename_${device.deviceId}",
                        )
                        if (canSignOut) {
                            TvActionChip(
                                label = "Sign Out",
                                icon = Icons.Rounded.Close,
                                onClick = { pendingSignOut = device },
                                testTag = "tv_device_signout_${device.deviceId}",
                            )
                        }
                        if (canRemove) {
                            TvActionChip(
                                label = "Remove",
                                icon = Icons.Rounded.Delete,
                                onClick = { pendingRemoval = device },
                                testTag = "tv_device_remove_${device.deviceId}",
                            )
                        } else if (device.isCurrentDevice) {
                            Spacer(modifier = Modifier.weight(1f))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                modifier = Modifier.testTag("tv_device_protected_badge_${device.deviceId}"),
                            ) {
                                Icon(Icons.Rounded.Lock, contentDescription = "Protected current device", tint = SoftSilver, modifier = Modifier.size(16.dp))
                                Text("Protected", style = MaterialTheme.typography.labelMedium, color = SoftSilver)
                            }
                        }
                    }
                }
            }
        }
    }

    pendingDetails?.let { device ->
        val fresh = snapshot.sessions.firstOrNull { it.deviceId == device.deviceId } ?: device
        DeviceDetailsDialog(
            session = fresh,
            canRemove = TvMultiDevicePolicy.canRemoveDevice(fresh, snapshot.isCloudSynced),
            canSignOut = TvMultiDevicePolicy.canSignOutRemotely(fresh, snapshot.isRemoteAuthAvailable),
            onDismiss = { pendingDetails = null },
            onRequestRename = {
                pendingDetails = null
                renamingDeviceId = fresh.deviceId
                renameDraft = fresh.deviceName
            },
            onRequestRemove = {
                pendingDetails = null
                pendingRemoval = fresh
            },
            onRequestSignOut = {
                pendingDetails = null
                pendingSignOut = fresh
            },
        )
    }

    pendingRemoval?.let { device ->
        AlertDialog(
            onDismissRequest = { pendingRemoval = null },
            containerColor = ElevatedGraphiteNavy,
            title = {
                Text(
                    if (device.isLocalRecord) "Remove Local Record?" else "Remove Device?",
                    color = MetallicSilver,
                    fontWeight = FontWeight.Bold,
                )
            },
            text = {
                Text(
                    if (device.isLocalRecord) {
                        "Remove the local device record for ${device.deviceName}? This only affects this installation."
                    } else {
                        "Are you sure you want to remove ${device.deviceName} from your account?"
                    },
                    color = SoftSilver,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onRemoveDevice(device.deviceId)
                        pendingRemoval = null
                    },
                    modifier = Modifier.height(48.dp).testTag("tv_confirm_remove_device_button"),
                ) {
                    Text("Remove Device", color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { pendingRemoval = null },
                    modifier = Modifier.height(48.dp),
                ) {
                    Text("Cancel", color = LogoBlueHighlight)
                }
            },
        )
    }

    pendingSignOut?.let { device ->
        AlertDialog(
            onDismissRequest = { pendingSignOut = null },
            containerColor = ElevatedGraphiteNavy,
            title = { Text("Sign Out from Device?", color = MetallicSilver, fontWeight = FontWeight.Bold) },
            text = {
                Text("End the account session on ${device.deviceName}?", color = SoftSilver)
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onSignOutDevice(device.deviceId)
                        pendingSignOut = null
                    },
                    modifier = Modifier.height(48.dp).testTag("tv_confirm_signout_device_button"),
                ) {
                    Text("Sign Out", color = LogoOrange, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { pendingSignOut = null },
                    modifier = Modifier.height(48.dp),
                ) {
                    Text("Cancel", color = LogoBlueHighlight)
                }
            },
        )
    }

    if (pendingSignOutOthers) {
        AlertDialog(
            onDismissRequest = { pendingSignOutOthers = false },
            containerColor = ElevatedGraphiteNavy,
            title = {
                Text("Sign Out Other Devices?", color = MetallicSilver, fontWeight = FontWeight.Bold)
            },
            text = {
                Text(
                    "End all ${snapshot.verifiedRemoteDeviceCount} other verified account sessions? This TV will stay signed in.",
                    color = SoftSilver,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onSignOutOtherDevices()
                        pendingSignOutOthers = false
                    },
                    modifier = Modifier.height(48.dp).testTag("tv_confirm_signout_others_button"),
                ) {
                    Text("Sign Out Others", color = LogoOrange, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { pendingSignOutOthers = false },
                    modifier = Modifier.height(48.dp),
                ) {
                    Text("Cancel", color = LogoBlueHighlight)
                }
            },
        )
    }

    val targetId = renamingDeviceId
    if (targetId != null) {
        val cleanedRename = renameDraft.trim().replace(Regex("\\s+"), " ")
        val renameError = when {
            cleanedRename.isBlank() ->
                "Device name cannot be empty."
            cleanedRename.length < TvMultiDevicePolicy.MIN_DEVICE_NAME_LENGTH ->
                "Device name must be at least ${TvMultiDevicePolicy.MIN_DEVICE_NAME_LENGTH} characters."
            cleanedRename.length > TvMultiDevicePolicy.MAX_DEVICE_NAME_LENGTH ->
                "Device name must be ${TvMultiDevicePolicy.MAX_DEVICE_NAME_LENGTH} characters or fewer."
            else -> null
        }
        val isRenameValid = renameError == null

        AlertDialog(
            onDismissRequest = { renamingDeviceId = null },
            containerColor = ElevatedGraphiteNavy,
            title = { Text("Rename Device", color = MetallicSilver, fontWeight = FontWeight.Bold) },
            text = {
                OutlinedTextField(
                    value = renameDraft,
                    onValueChange = { renameDraft = it },
                    label = { Text("Device name") },
                    singleLine = true,
                    isError = !isRenameValid,
                    supportingText = renameError?.let { errorText ->
                        {
                            Text(
                                text = errorText,
                                color = MaterialTheme.colorScheme.error,
                                modifier = Modifier.testTag("tv_rename_device_error"),
                            )
                        }
                    },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = LogoBlue,
                        unfocusedBorderColor = NavyDivider,
                        errorBorderColor = MaterialTheme.colorScheme.error,
                        errorLabelColor = MaterialTheme.colorScheme.error,
                        focusedTextColor = MetallicSilver,
                        unfocusedTextColor = MetallicSilver,
                    ),
                    modifier = Modifier.fillMaxWidth().testTag("tv_rename_device_input"),
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (isRenameValid) {
                            onRenameDevice(targetId, cleanedRename)
                            renamingDeviceId = null
                        }
                    },
                    enabled = isRenameValid,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .height(48.dp)
                        .tvFocusHighlight(
                            shape = RoundedCornerShape(12.dp),
                            focusedScale = 1.04f,
                            customFocusedColor = LogoBlueHighlight,
                        )
                        .testTag("tv_rename_device_save"),
                ) {
                    Text(
                        "Save",
                        color = if (isRenameValid) LogoBlueHighlight else SoftSilver.copy(alpha = 0.4f),
                        fontWeight = FontWeight.Bold,
                    )
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { renamingDeviceId = null },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .height(48.dp)
                        .tvFocusHighlight(
                            shape = RoundedCornerShape(12.dp),
                            focusedScale = 1.04f,
                            customFocusedColor = LogoBlueHighlight,
                        )
                        .testTag("tv_rename_device_cancel"),
                ) {
                    Text("Cancel", color = SoftSilver)
                }
            },
        )
    }
}

/**
 * TV-friendly Full Profile Settings screen reusing ProfileViewModel & single Room source of truth.
 */
@Composable
fun TvProfileSettingsScreen(
    state: ProfileUiState,
    onBack: () -> Unit,
    onUpdateProfileName: (String) -> Unit,
    onToggleAutoplay: (Boolean) -> Unit,
    onToggleSubtitles: (Boolean) -> Unit,
    onToggleHighQuality: (Boolean) -> Unit,
    onToggleWifiDownloads: (Boolean) -> Unit,
    onToggleNotifications: (Boolean) -> Unit,
    onClearHistory: () -> Unit,
    modifier: Modifier = Modifier,
    onUpdateProfileAvatar: (String) -> Unit = {},
    onTogglePersonalization: (Boolean) -> Unit = {},
    onTogglePreferredGenre: (String) -> Unit = {},
    onTogglePreferredLanguage: (String) -> Unit = {},
    onSelectAudioLanguage: (String) -> Unit = {},
    onSelectSubtitleLanguage: (String) -> Unit = {},
    onSelectDefaultPlaybackSpeed: (Float) -> Unit = {},
    onClearRecentSearches: () -> Unit = {},
    onResetTastePreferences: () -> Unit = {},
    onResetAllPersonalization: () -> Unit = {},
) {
    var showEditName by remember { mutableStateOf(false) }
    var nameDraft by remember(state.activeProfile.name) { mutableStateOf(state.activeProfile.name) }
    var confirmClearHistory by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("tv_profile_settings_screen"),
        contentPadding = PaddingValues(horizontal = 24.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            TvSubScreenHeader(
                title = "Profile Settings",
                subtitle = "Unified single profile · Synced with local device preferences",
                onBack = onBack,
                testTag = "tv_profile_settings",
            )
        }

        item {
            Surface(
                color = GraphiteNavy,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, LogoBlue.copy(alpha = 0.6f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    ProfileAvatarBadge(
                        avatarUri = state.activeProfile.avatarUri,
                        name = state.activeProfile.name,
                        size = 56.dp,
                        shape = RoundedCornerShape(14.dp),
                        borderStroke = BorderStroke(1.5.dp, LogoBlue),
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = state.activeProfile.name,
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                            color = MetallicSilver,
                        )
                        Text(
                            text = "${state.watchHistory.size} watched · Single unified profile",
                            style = MaterialTheme.typography.bodySmall,
                            color = SoftSilver,
                        )
                    }
                    TvActionChip(
                        label = "Edit Name",
                        icon = Icons.Rounded.Edit,
                        onClick = {
                            nameDraft = state.activeProfile.name
                            showEditName = true
                        },
                        testTag = "tv_edit_profile_name_button",
                    )
                }
            }
        }

        item {
            Surface(
                color = GraphiteNavy,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, NavyDivider),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("tv_profile_avatar_picker"),
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        text = "Profile Avatar",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MetallicSilver,
                    )
                    Text(
                        text = "Choose one of the built-in avatars for your single profile.",
                        style = MaterialTheme.typography.bodySmall,
                        color = SoftSilver,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        BuiltInAvatars.editorChoices.forEach { avatar ->
                            val isSelected = state.activeProfile.avatarUri == avatar.key
                            Surface(
                                color = if (isSelected) ElevatedGraphiteNavy else GraphiteNavy,
                                shape = RoundedCornerShape(16.dp),
                                border = BorderStroke(
                                    width = if (isSelected) 2.dp else 1.dp,
                                    color = if (isSelected) LogoBlueHighlight else NavyDivider,
                                ),
                                modifier = Modifier
                                    .size(76.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .tvFocusHighlight(
                                        shape = RoundedCornerShape(16.dp),
                                        focusedScale = 1.06f,
                                        customFocusedColor = LogoBlueHighlight,
                                    )
                                    .clickable { onUpdateProfileAvatar(avatar.key) }
                                    .testTag("tv_avatar_choice_${avatar.key}"),
                            ) {
                                Box(modifier = Modifier.fillMaxSize()) {
                                    ProfileAvatarBadge(
                                        avatarUri = avatar.key,
                                        name = avatar.label,
                                        size = 76.dp,
                                        shape = RoundedCornerShape(16.dp),
                                        borderStroke = BorderStroke(0.dp, androidx.compose.ui.graphics.Color.Transparent),
                                    )
                                    if (isSelected) {
                                        Icon(
                                            imageVector = Icons.Rounded.CheckCircle,
                                            contentDescription = "Selected avatar",
                                            tint = LogoBlueHighlight,
                                            modifier = Modifier
                                                .align(Alignment.TopEnd)
                                                .padding(4.dp)
                                                .size(20.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        item(key = "tv_smart_personalization") {
            TvPersonalizationSettingsSection(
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

        item(key = "tv_smart_personalization") {
            TvPersonalizationSettingsSection(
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

        item {
            TvSwitchRow("Autoplay Next Episode", "Continue automatically across series", state.settings.autoplayNextEpisode, onToggleAutoplay, "tv_setting_autoplay")
        }
        item {
            TvSwitchRow("Prefer Subtitles", "Turn on captions when available", state.settings.preferSubtitlesWhenAvailable, onToggleSubtitles, "tv_setting_subtitles")
        }
        item {
            TvSwitchRow("High Quality Video", "Allow highest adaptive stream quality", state.settings.highQualityPlayback, onToggleHighQuality, "tv_setting_high_quality")
        }
        item {
            TvSwitchRow("Wi-Fi Only Downloads", "Avoid metered data for offline files", state.settings.wifiOnlyDownloads, onToggleWifiDownloads, "tv_setting_wifi_only")
        }
        item {
            TvSwitchRow("Release Notifications", "Backed by Room notification preferences", state.notificationsEnabled, onToggleNotifications, "tv_setting_notifications")
        }

        item {
            TvActionChip(
                label = "Clear Watch History",
                icon = Icons.Rounded.DeleteSweep,
                onClick = { confirmClearHistory = true },
                testTag = "tv_clear_history_button",
            )
        }
    }

    if (showEditName) {
        val nameError = when {
            nameDraft.length > ProfilePolicy.MAX_NAME_LENGTH ->
                "Display name must be ${ProfilePolicy.MAX_NAME_LENGTH} characters or fewer."
            nameDraft.isBlank() ->
                "Display name cannot be empty."
            else -> null
        }
        val isNameValid = nameError == null

        AlertDialog(
            onDismissRequest = { showEditName = false },
            containerColor = ElevatedGraphiteNavy,
            title = { Text("Edit Profile Name", color = MetallicSilver, fontWeight = FontWeight.Bold) },
            text = {
                OutlinedTextField(
                    value = nameDraft,
                    onValueChange = { nameDraft = it },
                    label = { Text("Display name") },
                    singleLine = true,
                    isError = !isNameValid,
                    supportingText = nameError?.let { errorText ->
                        {
                            Text(
                                text = errorText,
                                color = MaterialTheme.colorScheme.error,
                                modifier = Modifier.testTag("tv_profile_name_error"),
                            )
                        }
                    },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = LogoBlue,
                        unfocusedBorderColor = NavyDivider,
                        errorBorderColor = MaterialTheme.colorScheme.error,
                        errorLabelColor = MaterialTheme.colorScheme.error,
                        focusedTextColor = MetallicSilver,
                        unfocusedTextColor = MetallicSilver,
                    ),
                    modifier = Modifier.fillMaxWidth().testTag("tv_edit_profile_name_input"),
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (isNameValid) {
                            onUpdateProfileName(nameDraft.trim())
                            showEditName = false
                        }
                    },
                    enabled = isNameValid,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .height(48.dp)
                        .tvFocusHighlight(
                            shape = RoundedCornerShape(12.dp),
                            focusedScale = 1.04f,
                            customFocusedColor = LogoBlueHighlight,
                        )
                        .testTag("tv_edit_profile_name_save"),
                ) {
                    Text(
                        "Save",
                        color = if (isNameValid) LogoBlueHighlight else SoftSilver.copy(alpha = 0.4f),
                        fontWeight = FontWeight.Bold,
                    )
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showEditName = false },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .height(48.dp)
                        .tvFocusHighlight(
                            shape = RoundedCornerShape(12.dp),
                            focusedScale = 1.04f,
                            customFocusedColor = LogoBlueHighlight,
                        )
                        .testTag("tv_edit_profile_name_cancel"),
                ) {
                    Text("Cancel", color = SoftSilver)
                }
            },
        )
    }

    if (confirmClearHistory) {
        TvConfirmDialog(
            title = "Clear Watch History?",
            message = "Remove all watched titles and saved resume positions from this device? This action cannot be undone.",
            confirmLabel = "Clear History",
            onConfirm = {
                confirmClearHistory = false
                onClearHistory()
            },
            onDismiss = { confirmClearHistory = false },
        )
    }
}

@Composable
private fun TvSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String,
    enabled: Boolean = true,
) {
    Surface(
        color = GraphiteNavy.copy(alpha = if (enabled) 1f else 0.65f),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, NavyDivider),
        modifier = Modifier
            .fillMaxWidth()
            .tvFocusHighlight(shape = RoundedCornerShape(14.dp), focusedScale = 1.01f)
            .clickable(enabled = enabled) { onCheckedChange(!checked) }
            .testTag(testTag),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = if (enabled) MetallicSilver else MetallicSilver.copy(alpha = 0.55f),
                )
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (enabled) SoftSilver else SoftSilver.copy(alpha = 0.5f),
                )
            }
            Switch(
                checked = checked,
                enabled = enabled,
                onCheckedChange = onCheckedChange,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = PureCrispWhite,
                    checkedTrackColor = LogoBlue,
                ),
            )
        }
    }
}

@Composable
internal fun TvActionChip(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit,
    testTag: String,
) {
    Surface(
        color = ElevatedGraphiteNavy,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, NavyDivider),
        modifier = Modifier
            .height(48.dp)
            .clip(RoundedCornerShape(12.dp))
            .tvFocusHighlight(shape = RoundedCornerShape(12.dp), focusedScale = 1.04f)
            .clickable(onClick = onClick)
            .testTag(testTag),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(icon, contentDescription = null, tint = LogoBlueHighlight, modifier = Modifier.size(18.dp))
            Text(label, style = MaterialTheme.typography.labelLarge, color = MetallicSilver, maxLines = 1)
        }
    }
}

@Composable
internal fun TvConfirmDialog(
    title: String,
    message: String,
    confirmLabel: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ElevatedGraphiteNavy,
        title = { Text(title, color = MetallicSilver, fontWeight = FontWeight.Bold) },
        text = { Text(message, color = SoftSilver) },
        confirmButton = {
            TextButton(
                onClick = onConfirm,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .height(48.dp)
                    .tvFocusHighlight(
                        shape = RoundedCornerShape(12.dp),
                        focusedScale = 1.04f,
                        customFocusedColor = LogoRed,
                    )
                    .testTag("tv_confirm_dialog_confirm_button"),
            ) {
                Text(confirmLabel, color = LogoRed, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .height(48.dp)
                    .tvFocusHighlight(
                        shape = RoundedCornerShape(12.dp),
                        focusedScale = 1.04f,
                        customFocusedColor = LogoBlueHighlight,
                    )
                    .testTag("tv_confirm_dialog_cancel_button"),
            ) {
                Text("Cancel", color = LogoBlueHighlight)
            }
        },
    )
}
