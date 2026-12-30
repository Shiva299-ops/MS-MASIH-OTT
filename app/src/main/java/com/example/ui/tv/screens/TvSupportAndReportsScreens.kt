package com.example.ui.tv.screens

import android.os.Build
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.domain.model.HelpSupportContent
import com.example.domain.model.PlaybackDiagnosticsSnapshot
import com.example.domain.model.PlaybackErrorReportPolicy
import com.example.domain.model.PlaybackIssueCategory
import com.example.domain.model.PlaybackReport
import com.example.domain.model.ReportValidationResult
import com.example.domain.model.SupportMessage
import com.example.domain.model.SupportValidationResult
import com.example.ui.theme.ElevatedGraphiteNavy
import com.example.ui.theme.GraphiteNavy
import com.example.ui.theme.LogoBlue
import com.example.ui.theme.LogoBlueHighlight
import com.example.ui.theme.LogoOrange
import com.example.ui.theme.MetallicSilver
import com.example.ui.theme.NavyDivider
import com.example.ui.theme.SoftSilver
import com.example.ui.tv.tvFocusHighlight
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

/**
 * Android TV / Google TV Playback Reports viewer & manual local issue reporter.
 * Stores reports strictly in local Room DB; never claims delivery to a support team.
 */
@Composable
fun TvPlaybackReportsScreen(
    reports: List<PlaybackReport>,
    appVersion: String,
    onBack: () -> Unit,
    onSubmitManualReport: (
        diagnostics: PlaybackDiagnosticsSnapshot,
        category: PlaybackIssueCategory,
        description: String,
        onResult: (Result<PlaybackReport>) -> Unit,
    ) -> Unit,
    onDeleteReport: (String) -> Unit,
    onDeleteAllReports: () -> Unit,
    modifier: Modifier = Modifier,
    initialShowManualForm: Boolean = false,
) {
    var showManualDialog by remember(initialShowManualForm) { mutableStateOf(initialShowManualForm) }
    var confirmClearAll by remember { mutableStateOf(false) }
    var feedbackBanner by remember { mutableStateOf<String?>(null) }
    val dateFormat = remember { SimpleDateFormat("MMM d, yyyy · h:mm a", Locale.getDefault()) }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("tv_playback_reports_screen"),
        contentPadding = PaddingValues(horizontal = 24.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            TvSubScreenHeader(
                title = "Playback Reports",
                subtitle = "${reports.size} locally saved report(s)",
                onBack = onBack,
                testTag = "tv_playback_reports",
            )
        }

        item {
            TvNoticeBanner(
                text = "Local-only storage: Playback reports saved on this TV are NOT delivered to a support team until backend integration.",
                testTag = "tv_reports_local_notice",
            )
        }

        feedbackBanner?.let { msg ->
            item {
                TvNoticeBanner(text = msg, testTag = "tv_reports_feedback")
            }
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                TvActionChip(
                    label = "Report Playback Issue",
                    icon = Icons.Rounded.Flag,
                    onClick = { showManualDialog = true },
                    testTag = "tv_reports_new_button",
                )
                if (reports.isNotEmpty()) {
                    TvActionChip(
                        label = "Clear All Reports",
                        icon = Icons.Rounded.DeleteSweep,
                        onClick = { confirmClearAll = true },
                        testTag = "tv_reports_clear_all_button",
                    )
                }
            }
        }

        if (reports.isEmpty()) {
            item {
                Surface(
                    color = GraphiteNavy,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, NavyDivider),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = "No playback reports saved on this TV yet. Select \"Report Playback Issue\" above to save a local diagnostic report.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = SoftSilver,
                        modifier = Modifier.padding(18.dp),
                    )
                }
            }
        } else {
            items(reports, key = { it.reportId }) { report ->
                Surface(
                    color = GraphiteNavy,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, NavyDivider),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("tv_report_card_${report.reportId}"),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = "${report.category.label} · ${report.contentTitle}",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = MetallicSilver,
                                )
                                Text(
                                    text = "${report.source.label} · Saved Locally · ${dateFormat.format(Date(report.timestampMillis))}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = LogoOrange,
                                )
                            }
                            TvActionChip(
                                label = "Delete",
                                icon = Icons.Rounded.Delete,
                                onClick = { onDeleteReport(report.reportId) },
                                testTag = "tv_report_delete_${report.reportId}",
                            )
                        }
                        if (report.description.isNotBlank()) {
                            Text(
                                text = report.description,
                                style = MaterialTheme.typography.bodySmall,
                                color = MetallicSilver,
                            )
                        }
                        Text(
                            text = buildString {
                                append("State: ${report.playerState} · Quality: ${report.selectedVideoQuality}")
                                if (report.errorName.isNotBlank()) append(" · Error: ${report.errorName}")
                                append(" · v${report.appVersion}")
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = SoftSilver,
                        )
                    }
                }
            }
        }
    }

    if (showManualDialog) {
        TvManualPlaybackReportDialog(
            appVersion = appVersion,
            onDismiss = { showManualDialog = false },
            onSubmit = { diagnostics, category, description, onResult ->
                onSubmitManualReport(diagnostics, category, description) { result ->
                    result.onSuccess {
                        feedbackBanner = "Report saved locally on this TV. It has not been sent to a support team."
                        showManualDialog = false
                    }
                    onResult(result)
                }
            },
        )
    }

    if (confirmClearAll) {
        TvConfirmDialog(
            title = "Clear All Reports?",
            message = "Delete all locally saved playback reports from this TV? This cannot be undone.",
            confirmLabel = "Clear All",
            onConfirm = {
                confirmClearAll = false
                onDeleteAllReports()
            },
            onDismiss = { confirmClearAll = false },
        )
    }
}

@Composable
private fun TvManualPlaybackReportDialog(
    appVersion: String,
    onDismiss: () -> Unit,
    onSubmit: (
        diagnostics: PlaybackDiagnosticsSnapshot,
        category: PlaybackIssueCategory,
        description: String,
        onResult: (Result<PlaybackReport>) -> Unit,
    ) -> Unit,
) {
    var titleDraft by remember { mutableStateOf("General Playback Issue") }
    var selectedCategory by remember { mutableStateOf(PlaybackIssueCategory.VIDEO_NOT_PLAYING) }
    var descriptionDraft by remember { mutableStateOf("") }
    var submitError by remember { mutableStateOf<String?>(null) }
    var isSubmitting by remember { mutableStateOf(false) }

    val validation = PlaybackErrorReportPolicy.validateManualReport(
        contentId = if (titleDraft.isBlank()) "" else "tv_manual_report",
        contentTitle = titleDraft,
        description = descriptionDraft,
    )
    val validationError = (validation as? ReportValidationResult.Invalid)?.message ?: submitError

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ElevatedGraphiteNavy,
        title = {
            Text("Report Playback Issue", color = MetallicSilver, fontWeight = FontWeight.Bold)
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Saved locally on this TV only — not delivered to a support team until backend integration.",
                    style = MaterialTheme.typography.bodySmall,
                    color = LogoOrange,
                )
                OutlinedTextField(
                    value = titleDraft,
                    onValueChange = {
                        titleDraft = it
                        submitError = null
                    },
                    label = { Text("Title or area affected") },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = LogoBlue,
                        unfocusedBorderColor = NavyDivider,
                        focusedTextColor = MetallicSilver,
                        unfocusedTextColor = MetallicSilver,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("tv_manual_report_title"),
                )
                Text(
                    text = "Issue category",
                    style = MaterialTheme.typography.labelSmall,
                    color = SoftSilver,
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(PlaybackIssueCategory.entries) { category ->
                        TvFilterPill(
                            label = category.label,
                            selected = selectedCategory == category,
                            onClick = { selectedCategory = category },
                            testTag = "tv_report_cat_${category.id}",
                        )
                    }
                }
                OutlinedTextField(
                    value = descriptionDraft,
                    onValueChange = {
                        descriptionDraft = it
                        submitError = null
                    },
                    label = { Text("Optional details (max ${PlaybackErrorReportPolicy.MAX_DESCRIPTION_LENGTH} chars)") },
                    minLines = 2,
                    maxLines = 4,
                    isError = validation is ReportValidationResult.Invalid,
                    supportingText = validationError?.let { errorText ->
                        {
                            Text(
                                text = errorText,
                                color = MaterialTheme.colorScheme.error,
                                modifier = Modifier.testTag("tv_manual_report_error"),
                            )
                        }
                    },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = LogoBlue,
                        unfocusedBorderColor = NavyDivider,
                        errorBorderColor = MaterialTheme.colorScheme.error,
                        focusedTextColor = MetallicSilver,
                        unfocusedTextColor = MetallicSilver,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("tv_manual_report_description"),
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    if (validation is ReportValidationResult.Valid && !isSubmitting) {
                        isSubmitting = true
                        val diagnostics = PlaybackDiagnosticsSnapshot(
                            contentId = "tv_manual_report",
                            contentTitle = titleDraft.trim(),
                            playbackSessionId = "TV-HELP-${UUID.randomUUID().toString().take(8).uppercase()}",
                            playerState = "Reported from TV Help & Support",
                            appVersion = appVersion,
                            androidOsVersion = "Android ${Build.VERSION.RELEASE ?: ""} (API ${Build.VERSION.SDK_INT})".trim(),
                        )
                        onSubmit(diagnostics, selectedCategory, validation.sanitizedDescription) { result ->
                            isSubmitting = false
                            result.onFailure { submitError = it.message ?: "Could not save report." }
                        }
                    }
                },
                enabled = validation is ReportValidationResult.Valid && !isSubmitting,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .height(48.dp)
                    .tvFocusHighlight(
                        shape = RoundedCornerShape(12.dp),
                        focusedScale = 1.04f,
                        customFocusedColor = LogoBlueHighlight,
                    )
                    .testTag("tv_manual_report_submit"),
            ) {
                Text(
                    "Save Local Report",
                    color = if (validation is ReportValidationResult.Valid) LogoBlueHighlight else SoftSilver.copy(alpha = 0.4f),
                    fontWeight = FontWeight.Bold,
                )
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
                    .testTag("tv_manual_report_cancel"),
            ) {
                Text("Cancel", color = SoftSilver)
            }
        },
    )
}

/**
 * Android TV / Google TV Contact Support local drafts screen.
 * Saves validated drafts locally in Room DB; never claims delivery to a support team.
 */
@Composable
fun TvContactSupportScreen(
    messages: List<SupportMessage>,
    onBack: () -> Unit,
    onSaveDraft: (
        subject: String,
        message: String,
        onResult: (Result<SupportMessage>) -> Unit,
    ) -> Unit,
    onDeleteMessage: (String) -> Unit,
    onDeleteAllMessages: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var subjectDraft by remember { mutableStateOf("") }
    var messageDraft by remember { mutableStateOf("") }
    var validationError by remember { mutableStateOf<String?>(null) }
    var feedbackBanner by remember { mutableStateOf<String?>(null) }
    var confirmClearAll by remember { mutableStateOf(false) }
    val dateFormat = remember { SimpleDateFormat("MMM d, yyyy · h:mm a", Locale.getDefault()) }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("tv_contact_support_screen"),
        contentPadding = PaddingValues(horizontal = 24.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            TvSubScreenHeader(
                title = "Contact Support Drafts",
                subtitle = "${messages.size} locally saved draft(s)",
                onBack = onBack,
                testTag = "tv_contact_support",
            )
        }

        item {
            TvNoticeBanner(
                text = "Local-only drafts: Messages saved here are stored on this TV only and are NOT delivered to a support team until backend integration.",
                testTag = "tv_support_local_notice",
            )
        }

        feedbackBanner?.let { msg ->
            item {
                TvNoticeBanner(text = msg, testTag = "tv_support_feedback")
            }
        }

        item {
            Surface(
                color = GraphiteNavy,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, NavyDivider),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = "New Local Support Draft",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = MetallicSilver,
                    )
                    OutlinedTextField(
                        value = subjectDraft,
                        onValueChange = {
                            subjectDraft = it
                            validationError = null
                        },
                        label = { Text("Subject (${HelpSupportContent.MIN_SUBJECT_LENGTH}-${HelpSupportContent.MAX_SUBJECT_LENGTH} chars)") },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = LogoBlue,
                            unfocusedBorderColor = NavyDivider,
                            focusedTextColor = MetallicSilver,
                            unfocusedTextColor = MetallicSilver,
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("tv_support_subject_input"),
                    )
                    OutlinedTextField(
                        value = messageDraft,
                        onValueChange = {
                            messageDraft = it
                            validationError = null
                        },
                        label = { Text("Message (${HelpSupportContent.MIN_MESSAGE_LENGTH}-${HelpSupportContent.MAX_MESSAGE_LENGTH} chars)") },
                        minLines = 3,
                        maxLines = 5,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = LogoBlue,
                            unfocusedBorderColor = NavyDivider,
                            focusedTextColor = MetallicSilver,
                            unfocusedTextColor = MetallicSilver,
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("tv_support_message_input"),
                    )
                    validationError?.let { errorText ->
                        Text(
                            text = errorText,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier.testTag("tv_support_form_error"),
                        )
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        TvActionChip(
                            label = "Save Local Draft",
                            icon = Icons.Rounded.Save,
                            onClick = {
                                when (val result = HelpSupportContent.validateSupportMessage(subjectDraft, messageDraft)) {
                                    is SupportValidationResult.Invalid -> {
                                        validationError = result.message
                                    }
                                    is SupportValidationResult.Valid -> {
                                        onSaveDraft(result.sanitizedSubject, result.sanitizedMessage) { saved ->
                                            saved.onSuccess {
                                                subjectDraft = ""
                                                messageDraft = ""
                                                validationError = null
                                                feedbackBanner = "Draft saved locally on this TV. It has not been sent to a support team."
                                            }.onFailure { err ->
                                                validationError = err.message ?: "Could not save draft."
                                            }
                                        }
                                    }
                                }
                            },
                            testTag = "tv_support_save_draft_button",
                        )
                    }
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "Saved Drafts",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = MetallicSilver,
                )
                if (messages.isNotEmpty()) {
                    TvActionChip(
                        label = "Clear All Drafts",
                        icon = Icons.Rounded.DeleteSweep,
                        onClick = { confirmClearAll = true },
                        testTag = "tv_support_clear_all_button",
                    )
                }
            }
        }

        if (messages.isEmpty()) {
            item {
                Surface(
                    color = GraphiteNavy,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, NavyDivider),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = "No support drafts saved on this TV yet.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = SoftSilver,
                        modifier = Modifier.padding(18.dp),
                    )
                }
            }
        } else {
            items(messages, key = { it.messageId }) { msg ->
                Surface(
                    color = GraphiteNavy,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, NavyDivider),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("tv_support_draft_card_${msg.messageId}"),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = msg.subject,
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = MetallicSilver,
                                )
                                Text(
                                    text = "Saved Locally — Not Sent · ${dateFormat.format(Date(msg.timestampMillis))}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = LogoOrange,
                                )
                            }
                            TvActionChip(
                                label = "Delete",
                                icon = Icons.Rounded.Delete,
                                onClick = { onDeleteMessage(msg.messageId) },
                                testTag = "tv_support_delete_${msg.messageId}",
                            )
                        }
                        Text(
                            text = msg.message,
                            style = MaterialTheme.typography.bodySmall,
                            color = SoftSilver,
                        )
                    }
                }
            }
        }
    }

    if (confirmClearAll) {
        TvConfirmDialog(
            title = "Clear All Drafts?",
            message = "Delete all locally saved Contact Support drafts from this TV? This cannot be undone.",
            confirmLabel = "Clear All",
            onConfirm = {
                confirmClearAll = false
                onDeleteAllMessages()
            },
            onDismiss = { confirmClearAll = false },
        )
    }
}
