package com.example.ui.components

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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.RadioButtonChecked
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.model.PlaybackDiagnosticsSnapshot
import com.example.domain.model.PlaybackErrorReportPolicy
import com.example.domain.model.PlaybackIssueCategory
import com.example.domain.model.PlaybackReport
import com.example.domain.model.PlaybackReportSource
import com.example.ui.theme.ActiveBlueContainer
import com.example.ui.theme.ElevatedGraphiteNavy
import com.example.ui.theme.GraphiteNavy
import com.example.ui.theme.LogoBlue
import com.example.ui.theme.LogoBlueHighlight
import com.example.ui.theme.LogoOrange
import com.example.ui.theme.LogoRed
import com.example.ui.theme.MetallicSilver
import com.example.ui.theme.MidnightNavy
import com.example.ui.theme.NavyDivider
import com.example.ui.theme.PureCrispWhite
import com.example.ui.theme.SoftSilver
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Clean, premium modal bottom sheet for reporting playback issues directly from VideoPlayerScreen.
 * Clearly indicates local-only storage until a live support backend is connected.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReportPlaybackProblemSheet(
    diagnostics: PlaybackDiagnosticsSnapshot,
    initialCategory: PlaybackIssueCategory = PlaybackIssueCategory.VIDEO_NOT_PLAYING,
    onSubmit: (category: PlaybackIssueCategory, description: String, onDone: (Result<PlaybackReport>) -> Unit) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var selectedCategory by remember(initialCategory) { mutableStateOf(initialCategory) }
    var description by remember { mutableStateOf("") }
    var showDiagnostics by remember { mutableStateOf(false) }
    var isSubmitting by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var submittedReport by remember { mutableStateOf<PlaybackReport?>(null) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = GraphiteNavy,
        contentColor = MetallicSilver,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
    ) {
        val confirmation = submittedReport
        if (confirmation != null) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 24.dp)
                    .padding(bottom = 28.dp)
                    .testTag("playback_report_confirmation"),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(58.dp)
                        .clip(CircleShape)
                        .background(ActiveBlueContainer),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = null,
                        tint = LogoBlueHighlight,
                        modifier = Modifier.size(34.dp),
                    )
                }
                Text(
                    text = stringResource(R.string.report_saved_title),
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = MetallicSilver,
                )
                Text(
                    text = stringResource(R.string.report_saved_local_body, confirmation.reportId),
                    style = MaterialTheme.typography.bodyMedium,
                    color = SoftSilver,
                    textAlign = TextAlign.Center,
                )
                Surface(
                    color = ElevatedGraphiteNavy,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, NavyDivider),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = confirmation.contentTitle,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = MetallicSilver,
                        )
                        Text(
                            text = "${confirmation.category.label} · ${confirmation.status.label}",
                            style = MaterialTheme.typography.bodySmall,
                            color = LogoBlueHighlight,
                        )
                    }
                }
                Spacer(Modifier.height(4.dp))
                Button(
                    onClick = onDismiss,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = LogoBlue,
                        contentColor = PureCrispWhite,
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("playback_report_done_button"),
                ) {
                    Text("Done", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold))
                }
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 24.dp)
                    .testTag("report_playback_problem_sheet"),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(LogoOrange.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.BugReport,
                            contentDescription = null,
                            tint = LogoOrange,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.report_problem_title),
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = MetallicSilver,
                        )
                        Text(
                            text = diagnostics.contentTitle.ifBlank { "Current Title" },
                            style = MaterialTheme.typography.bodySmall,
                            color = LogoBlueHighlight,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                // Local-only honesty banner
                Surface(
                    color = ActiveBlueContainer.copy(alpha = 0.7f),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, LogoBlue.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.Top,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Info,
                            contentDescription = null,
                            tint = LogoBlueHighlight,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = stringResource(R.string.report_local_storage_notice),
                            style = MaterialTheme.typography.bodySmall,
                            color = MetallicSilver,
                        )
                    }
                }

                Text(
                    text = "What went wrong?",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = MetallicSilver,
                )

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    PlaybackIssueCategory.entries.forEach { category ->
                        val isSelected = selectedCategory == category
                        Surface(
                            color = if (isSelected) ActiveBlueContainer else ElevatedGraphiteNavy,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, if (isSelected) LogoBlue else NavyDivider),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { selectedCategory = category }
                                .testTag("report_category_${category.id}"),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Icon(
                                    imageVector = if (isSelected) Icons.Rounded.RadioButtonChecked else Icons.Rounded.RadioButtonUnchecked,
                                    contentDescription = null,
                                    tint = if (isSelected) LogoBlueHighlight else SoftSilver,
                                    modifier = Modifier.size(20.dp),
                                )
                                Text(
                                    text = category.label,
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                    ),
                                    color = MetallicSilver,
                                )
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = description,
                    onValueChange = { if (it.length <= PlaybackErrorReportPolicy.MAX_DESCRIPTION_LENGTH) description = it },
                    label = { Text("Optional details", color = SoftSilver) },
                    placeholder = { Text("Describe when it happened or what you noticed…", color = SoftSilver.copy(alpha = 0.7f)) },
                    supportingText = {
                        Text(
                            text = "${description.length}/${PlaybackErrorReportPolicy.MAX_DESCRIPTION_LENGTH}",
                            color = SoftSilver,
                            modifier = Modifier.fillMaxWidth(),
                            textAlign = TextAlign.End,
                        )
                    },
                    minLines = 2,
                    maxLines = 4,
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = LogoBlue,
                        unfocusedBorderColor = NavyDivider,
                        focusedContainerColor = ElevatedGraphiteNavy,
                        unfocusedContainerColor = MidnightNavy,
                        focusedTextColor = MetallicSilver,
                        unfocusedTextColor = MetallicSilver,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("report_description_input"),
                )

                // Expandable preview of safe automatic diagnostics
                Surface(
                    color = MidnightNavy,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, NavyDivider),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .clickable { showDiagnostics = !showDiagnostics }
                                .padding(horizontal = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = "Automatic diagnostic info included",
                                style = MaterialTheme.typography.labelLarge,
                                color = SoftSilver,
                            )
                            Icon(
                                imageVector = if (showDiagnostics) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                contentDescription = "Toggle diagnostics",
                                tint = SoftSilver,
                            )
                        }
                        AnimatedVisibility(visible = showDiagnostics) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp)
                                    .padding(bottom = 12.dp),
                                verticalArrangement = Arrangement.spacedBy(3.dp),
                            ) {
                                DiagnosticLine("Content ID", diagnostics.contentId)
                                DiagnosticLine("Session ID", diagnostics.playbackSessionId)
                                DiagnosticLine("Player state", diagnostics.playerState)
                                DiagnosticLine("Quality", diagnostics.selectedVideoQuality)
                                DiagnosticLine("Audio", diagnostics.selectedAudioLanguage)
                                DiagnosticLine("Subtitles", diagnostics.selectedSubtitleLanguage)
                                if (diagnostics.errorCode != null) {
                                    DiagnosticLine("Error code", "${diagnostics.errorCode} (${diagnostics.errorName})")
                                }
                                DiagnosticLine("App version", diagnostics.appVersion)
                                DiagnosticLine("OS", diagnostics.androidOsVersion)
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = stringResource(R.string.report_privacy_note),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = SoftSilver.copy(alpha = 0.85f),
                                )
                            }
                        }
                    }
                }

                if (!errorMessage.isNullOrBlank()) {
                    Text(
                        text = errorMessage.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = LogoRed,
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, NavyDivider),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MetallicSilver),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp),
                    ) {
                        Text(stringResource(R.string.action_cancel))
                    }
                    Button(
                        enabled = !isSubmitting,
                        onClick = {
                            isSubmitting = true
                            errorMessage = null
                            onSubmit(selectedCategory, description) { result ->
                                isSubmitting = false
                                result.onSuccess { saved ->
                                    submittedReport = saved
                                }.onFailure { err ->
                                    errorMessage = err.message ?: "Unable to save report."
                                }
                            }
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = LogoOrange,
                            contentColor = MidnightNavy,
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1.4f)
                            .height(48.dp)
                            .testTag("submit_playback_report_button"),
                    ) {
                        Text(
                            text = if (isSubmitting) "Saving…" else stringResource(R.string.report_submit_action),
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DiagnosticLine(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(text = label, style = MaterialTheme.typography.labelSmall, color = SoftSilver)
        Spacer(Modifier.width(12.dp))
        Text(
            text = value.ifBlank { "—" },
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
            color = MetallicSilver,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * Profile -> Playback Reports history screen showing locally saved reports,
 * diagnostic details, honest local-only status badges, and delete controls.
 */
@Composable
fun PlaybackReportsScreen(
    reports: List<PlaybackReport>,
    onDeleteReport: (String) -> Unit,
    onDeleteAll: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var confirmClearAll by remember { mutableStateOf(false) }
    val dateFormatter = remember { SimpleDateFormat("dd MMM yyyy · hh:mm a", Locale.getDefault()) }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(MidnightNavy)
            .testTag("playback_reports_screen"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(key = "local_notice") {
            Surface(
                color = ActiveBlueContainer.copy(alpha = 0.7f),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, LogoBlue.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.Top,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Info,
                        contentDescription = null,
                        tint = LogoBlueHighlight,
                        modifier = Modifier.size(20.dp),
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "Local Submissions Only",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = MetallicSilver,
                        )
                        Text(
                            text = stringResource(R.string.report_history_local_banner),
                            style = MaterialTheme.typography.bodySmall,
                            color = SoftSilver,
                        )
                    }
                }
            }
        }

        if (reports.isNotEmpty()) {
            item(key = "clear_header") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "${reports.size} saved report${if (reports.size == 1) "" else "s"}",
                        style = MaterialTheme.typography.labelLarge,
                        color = SoftSilver,
                    )
                    TextButton(
                        onClick = { confirmClearAll = true },
                        modifier = Modifier.height(48.dp).testTag("clear_all_reports_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteSweep,
                            contentDescription = null,
                            tint = LogoRed,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(4.dp))
                        Text("Clear All", color = LogoRed)
                    }
                }
            }

            items(reports, key = { it.reportId }) { report ->
                var expanded by remember(report.reportId) { mutableStateOf(false) }
                Surface(
                    color = GraphiteNavy,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, NavyDivider),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("playback_report_card_${report.reportId}"),
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    text = report.contentTitle,
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = MetallicSilver,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = dateFormatter.format(Date(report.timestampMillis)),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = SoftSilver,
                                )
                            }
                            IconButton(
                                onClick = { onDeleteReport(report.reportId) },
                                modifier = Modifier.testTag("delete_report_${report.reportId}"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteOutline,
                                    contentDescription = stringResource(R.string.cd_delete),
                                    tint = SoftSilver,
                                )
                            }
                        }

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Surface(
                                color = ElevatedGraphiteNavy,
                                shape = RoundedCornerShape(8.dp),
                                border = BorderStroke(1.dp, NavyDivider),
                            ) {
                                Text(
                                    text = report.category.label,
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = LogoOrange,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                )
                            }
                            Surface(
                                color = ActiveBlueContainer,
                                shape = RoundedCornerShape(8.dp),
                            ) {
                                Text(
                                    text = report.status.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = LogoBlueHighlight,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                )
                            }
                            if (report.source == PlaybackReportSource.AUTOMATIC_PLAYER_ERROR) {
                                Text(
                                    text = "Auto",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = SoftSilver,
                                )
                            }
                        }

                        if (report.description.isNotBlank()) {
                            Text(
                                text = report.description,
                                style = MaterialTheme.typography.bodySmall,
                                color = MetallicSilver,
                            )
                        }

                        HorizontalDivider(color = NavyDivider)

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .clickable { expanded = !expanded },
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = if (expanded) "Hide report details" else "View report details",
                                style = MaterialTheme.typography.labelMedium,
                                color = LogoBlueHighlight,
                            )
                            Icon(
                                imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                contentDescription = null,
                                tint = LogoBlueHighlight,
                            )
                        }

                        AnimatedVisibility(visible = expanded) {
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                DiagnosticLine("Report ID", report.reportId)
                                DiagnosticLine("Content ID", report.contentId)
                                DiagnosticLine("Session ID", report.playbackSessionId)
                                DiagnosticLine("Source", report.source.label)
                                DiagnosticLine("Player state", report.playerState)
                                DiagnosticLine("Quality", report.selectedVideoQuality)
                                DiagnosticLine("Audio", report.selectedAudioLanguage)
                                DiagnosticLine("Subtitles", report.selectedSubtitleLanguage)
                                if (report.errorCode != null) {
                                    DiagnosticLine("Error code", "${report.errorCode} (${report.errorName})")
                                }
                                DiagnosticLine("App version", report.appVersion)
                                DiagnosticLine("Android OS", report.androidOsVersion)
                            }
                        }
                    }
                }
            }
        } else {
            item(key = "empty_reports") {
                EmptyCatalogPanel(
                    title = stringResource(R.string.report_empty_title),
                    message = stringResource(R.string.report_empty_body),
                    icon = Icons.Rounded.BugReport,
                )
            }
        }
    }

    if (confirmClearAll) {
        AlertDialog(
            onDismissRequest = { confirmClearAll = false },
            containerColor = GraphiteNavy,
            titleContentColor = MetallicSilver,
            textContentColor = SoftSilver,
            title = { Text("Delete all local reports?") },
            text = { Text("This removes all locally saved playback reports from this device.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmClearAll = false
                        onDeleteAll()
                    },
                ) {
                    Text("Delete All", color = LogoRed)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmClearAll = false }) {
                    Text("Cancel", color = MetallicSilver)
                }
            },
        )
    }
}
