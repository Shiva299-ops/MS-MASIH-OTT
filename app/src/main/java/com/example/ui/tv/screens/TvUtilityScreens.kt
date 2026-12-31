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
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Devices
import androidx.compose.material.icons.rounded.DownloadForOffline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.MailOutline
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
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
import com.example.domain.model.DeviceManagementSnapshot
import com.example.domain.model.DownloadStatus
import com.example.domain.model.FaqCategory
import com.example.domain.model.HelpSupportContent
import com.example.domain.model.ProfileNotificationPreferences
import com.example.domain.model.ProfilePolicy
import com.example.domain.model.TvMultiDevicePolicy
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
    onSelectReadFilter: (com.example.domain.model.NotificationReadFilter) -> Unit = {},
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

        // Read state filter pills + Mark All Read / Clear All actions
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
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
                    state.selectedReadFilter == com.example.domain.model.NotificationReadFilter.UNREAD -> "No unread notifications"
                    else -> "No read notifications"
                }
                val emptyMessage = when {
                    state.notifications.isEmpty() ->
                        "Release alerts, reminders, and announcements appear here once recorded on this device or synced from the live backend."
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
    modifier: Modifier = Modifier,
) {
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
            TvSubScreenHeader(
                title = "Manage Devices",
                subtitle = "${snapshot.sessions.size} local device record(s)",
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
            TvActionChip(
                label = "Refresh Device Info",
                icon = Icons.Rounded.Refresh,
                onClick = onRefresh,
                testTag = "tv_devices_refresh_button",
            )
        }

        items(snapshot.sessions, key = { it.deviceId }) { device ->
            Surface(
                color = GraphiteNavy,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, if (device.isCurrentDevice) LogoBlue else NavyDivider),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("tv_device_card_${device.deviceId}"),
            ) {
                Row(
                    modifier = Modifier.padding(18.dp),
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
                                append("Local Only · Last active: ")
                                append(dateFormat.format(Date(device.lastActiveEpochMs)))
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = SoftSilver,
                        )
                    }
                    TvActionChip(
                        label = "Rename",
                        icon = Icons.Rounded.Edit,
                        onClick = {
                            renamingDeviceId = device.deviceId
                            renameDraft = device.deviceName
                        },
                        testTag = "tv_device_rename_${device.deviceId}",
                    )
                }
            }
        }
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
) {
    Surface(
        color = GraphiteNavy,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, NavyDivider),
        modifier = Modifier
            .fillMaxWidth()
            .tvFocusHighlight(shape = RoundedCornerShape(14.dp), focusedScale = 1.01f)
            .clickable { onCheckedChange(!checked) }
            .testTag(testTag),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold), color = MetallicSilver)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = SoftSilver)
            }
            Switch(
                checked = checked,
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
