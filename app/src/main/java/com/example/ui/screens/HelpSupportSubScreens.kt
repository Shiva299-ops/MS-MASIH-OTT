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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.HelpOutline
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.MailOutline
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.model.FaqCategory
import com.example.domain.model.HelpSupportContent
import com.example.domain.model.HelpTopic
import com.example.domain.model.SupportMessage
import com.example.ui.components.EmptyCatalogPanel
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

@Composable
fun HelpFaqScreen(
    initialCategory: FaqCategory? = null,
    onOpenContactSupport: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var selectedCategory by remember(initialCategory) { mutableStateOf(initialCategory) }
    var searchQuery by remember { mutableStateOf("") }
    var expandedFaqId by remember { mutableStateOf<String?>(null) }

    val matchingFaqs = remember(selectedCategory, searchQuery) {
        HelpSupportContent.searchFaqs(query = searchQuery, category = selectedCategory)
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MidnightNavy)
            .testTag("help_faq_screen"),
    ) {
        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            placeholder = { Text("Search frequently asked questions...") },
            leadingIcon = {
                Icon(Icons.Rounded.Search, contentDescription = null, tint = LogoBlueHighlight)
            },
            trailingIcon = {
                if (searchQuery.isNotEmpty()) {
                    IconButton(onClick = { searchQuery = "" }) {
                        Icon(Icons.Rounded.Close, contentDescription = "Clear FAQ search")
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = LogoBlue,
                unfocusedBorderColor = NavyDivider,
                focusedContainerColor = GraphiteNavy,
                unfocusedContainerColor = GraphiteNavy,
                focusedTextColor = MetallicSilver,
                unfocusedTextColor = MetallicSilver,
            ),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp)
                .testTag("faq_search_input"),
        )

        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item(key = "cat_all") {
                FilterChip(
                    selected = selectedCategory == null,
                    onClick = { selectedCategory = null },
                    label = { Text("All") },
                    modifier = Modifier.height(48.dp).testTag("faq_chip_all"),
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = LogoBlue,
                        selectedLabelColor = PureCrispWhite,
                        containerColor = GraphiteNavy,
                        labelColor = SoftSilver,
                    ),
                )
            }
            items(FaqCategory.entries, key = { it.id }) { category ->
                FilterChip(
                    selected = selectedCategory == category,
                    onClick = { selectedCategory = category },
                    label = { Text(category.label) },
                    modifier = Modifier.height(48.dp).testTag("faq_chip_${category.id}"),
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = LogoBlue,
                        selectedLabelColor = PureCrispWhite,
                        containerColor = GraphiteNavy,
                        labelColor = SoftSilver,
                    ),
                )
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (matchingFaqs.isEmpty()) {
                item(key = "faq_empty") {
                    EmptyCatalogPanel(
                        title = "No Matching Questions",
                        message = "Try another keyword or clear your category filter to see all FAQs.",
                        icon = Icons.AutoMirrored.Rounded.HelpOutline,
                    )
                }
            } else {
                items(matchingFaqs, key = { it.id }) { faq ->
                    val expanded = expandedFaqId == faq.id
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = GraphiteNavy,
                        border = BorderStroke(
                            width = if (expanded) 1.dp else 0.75.dp,
                            color = if (expanded) LogoBlue else NavyDivider,
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("faq_item_${faq.id}"),
                    ) {
                        Column {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { expandedFaqId = if (expanded) null else faq.id }
                                    .padding(horizontal = 16.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(3.dp),
                                ) {
                                    Text(
                                        text = faq.category.label,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = LogoBlueHighlight,
                                    )
                                    Text(
                                        text = faq.question,
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = MetallicSilver,
                                    )
                                }
                                Icon(
                                    imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                    contentDescription = stringResource(R.string.cd_help_expand_faq),
                                    tint = if (expanded) LogoBlueHighlight else SoftSilver,
                                )
                            }
                            AnimatedVisibility(visible = expanded) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp)
                                        .padding(bottom = 14.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    HorizontalDivider(color = NavyDivider)
                                    Text(
                                        text = faq.answer,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = SoftSilver,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            item(key = "faq_contact_cta") {
                Spacer(Modifier.height(6.dp))
                OutlinedButton(
                    onClick = onOpenContactSupport,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, LogoOrange.copy(alpha = 0.7f)),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = LogoOrange),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("faq_open_contact_button"),
                ) {
                    Icon(Icons.Rounded.MailOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Still need help? Contact Support")
                }
            }
        }
    }
}

@Composable
fun HelpTopicsScreen(
    onOpenTopic: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(MidnightNavy)
            .testTag("help_topics_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item(key = "topics_intro") {
            Text(
                text = "Step-by-step guides for watching, searching, downloading, casting, and managing your profile.",
                style = MaterialTheme.typography.bodyMedium,
                color = SoftSilver,
                modifier = Modifier.padding(bottom = 4.dp),
            )
        }
        items(HelpSupportContent.helpTopics, key = { it.id }) { topic ->
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = GraphiteNavy,
                border = BorderStroke(0.75.dp, NavyDivider),
                modifier = Modifier.fillMaxWidth(),
            ) {
                HelpRowItem(
                    title = topic.title,
                    subtitle = topic.summary,
                    icon = helpTopicIcon(topic.icon),
                    onClick = { onOpenTopic(topic.id) },
                    testTag = "topics_list_item_${topic.id}",
                )
            }
        }
    }
}

@Composable
fun HelpTopicDetailScreen(
    topic: HelpTopic?,
    onOpenReportProblem: () -> Unit,
    onOpenContactSupport: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (topic == null) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(MidnightNavy),
            contentAlignment = Alignment.Center,
        ) {
            EmptyCatalogPanel(
                title = "Guide Not Found",
                message = "Choose a topic from Help Topics to read step-by-step instructions.",
                icon = Icons.AutoMirrored.Rounded.HelpOutline,
            )
        }
        return
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(MidnightNavy)
            .testTag("help_topic_detail_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item(key = "topic_header") {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = GraphiteNavy,
                border = BorderStroke(1.dp, LogoBlue.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Icon(
                        imageVector = helpTopicIcon(topic.icon),
                        contentDescription = null,
                        tint = LogoBlueHighlight,
                        modifier = Modifier.size(28.dp),
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = topic.title,
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                            color = MetallicSilver,
                        )
                        Text(
                            text = topic.summary,
                            style = MaterialTheme.typography.bodyMedium,
                            color = SoftSilver,
                        )
                    }
                }
            }
        }

        item(key = "topic_steps") {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = GraphiteNavy,
                border = BorderStroke(0.75.dp, NavyDivider),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Text(
                        text = "Steps",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MetallicSilver,
                    )
                    topic.steps.forEachIndexed { idx, step ->
                        Row(
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = ActiveBlueContainer,
                                modifier = Modifier.size(26.dp),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = "${idx + 1}",
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                        color = LogoBlueHighlight,
                                    )
                                }
                            }
                            Text(
                                text = step,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MetallicSilver,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            }
        }

        item(key = "topic_actions") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedButton(
                    onClick = onOpenReportProblem,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, NavyDivider),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MetallicSilver),
                    modifier = Modifier.weight(1f).height(48.dp),
                ) {
                    Icon(Icons.Rounded.Flag, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Report Issue", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Button(
                    onClick = onOpenContactSupport,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = LogoBlue, contentColor = PureCrispWhite),
                    modifier = Modifier.weight(1f).height(48.dp),
                ) {
                    Text("Contact Support", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

@Composable
fun ContactSupportScreen(
    messages: List<SupportMessage>,
    onSubmitMessage: (subject: String, message: String, onDone: (Result<SupportMessage>) -> Unit) -> Unit,
    onDeleteMessage: (String) -> Unit,
    onDeleteAll: () -> Unit,
    onOpenReportProblem: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var subject by remember { mutableStateOf("") }
    var message by remember { mutableStateOf("") }
    var isSubmitting by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var submittedConfirmation by remember { mutableStateOf<SupportMessage?>(null) }
    var confirmClearAll by remember { mutableStateOf(false) }
    val dateFormatter = remember { SimpleDateFormat("dd MMM yyyy · hh:mm a", Locale.getDefault()) }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(MidnightNavy)
            .testTag("contact_support_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // Honest local-only storage notice (zero fabricated email/phone/URL)
        item(key = "local_support_notice") {
            Surface(
                color = ActiveBlueContainer.copy(alpha = 0.72f),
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
                            text = "Stored Locally Only",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = MetallicSilver,
                        )
                        Text(
                            text = stringResource(R.string.help_contact_local_banner),
                            style = MaterialTheme.typography.bodySmall,
                            color = SoftSilver,
                        )
                    }
                }
            }
        }

        // Confirmation card after submit
        submittedConfirmation?.let { saved ->
            item(key = "support_confirmation") {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = GraphiteNavy,
                    border = BorderStroke(1.dp, LogoBlue),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("support_confirmation_card"),
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.Top,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = null,
                            tint = LogoBlueHighlight,
                            modifier = Modifier.size(24.dp),
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.help_contact_saved_title),
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = MetallicSilver,
                            )
                            Text(
                                text = stringResource(R.string.help_contact_saved_body, saved.messageId),
                                style = MaterialTheme.typography.bodySmall,
                                color = SoftSilver,
                            )
                        }
                    }
                }
            }
        }

        // Contact Support form
        item(key = "support_form") {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = GraphiteNavy,
                border = BorderStroke(0.75.dp, NavyDivider),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        text = "Send a Support Note",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MetallicSilver,
                    )

                    OutlinedTextField(
                        value = subject,
                        onValueChange = {
                            if (it.length <= HelpSupportContent.MAX_SUBJECT_LENGTH) {
                                subject = it
                                errorMessage = null
                            }
                        },
                        label = { Text(stringResource(R.string.help_contact_subject_label)) },
                        singleLine = true,
                        supportingText = {
                            Text("${subject.length}/${HelpSupportContent.MAX_SUBJECT_LENGTH}", color = SoftSilver)
                        },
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
                            .testTag("support_subject_input"),
                    )

                    OutlinedTextField(
                        value = message,
                        onValueChange = {
                            if (it.length <= HelpSupportContent.MAX_MESSAGE_LENGTH) {
                                message = it
                                errorMessage = null
                            }
                        },
                        label = { Text(stringResource(R.string.help_contact_message_label)) },
                        minLines = 4,
                        maxLines = 6,
                        supportingText = {
                            Text("${message.length}/${HelpSupportContent.MAX_MESSAGE_LENGTH}", color = SoftSilver)
                        },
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
                            .testTag("support_message_input"),
                    )

                    if (!errorMessage.isNullOrBlank()) {
                        Text(
                            text = errorMessage.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = LogoRed,
                            modifier = Modifier.testTag("support_form_error"),
                        )
                    }

                    Button(
                        enabled = !isSubmitting,
                        onClick = {
                            isSubmitting = true
                            errorMessage = null
                            onSubmitMessage(subject, message) { result ->
                                isSubmitting = false
                                result.onSuccess { saved ->
                                    submittedConfirmation = saved
                                    subject = ""
                                    message = ""
                                }.onFailure { err ->
                                    errorMessage = err.message ?: "Unable to save message."
                                }
                            }
                        },
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = LogoOrange,
                            contentColor = MidnightNavy,
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("support_submit_button"),
                    ) {
                        Text(
                            text = stringResource(R.string.help_contact_submit_action),
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
        }

        // Shortcut to existing Playback Error Reporting System
        item(key = "playback_report_shortcut") {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = GraphiteNavy,
                border = BorderStroke(0.75.dp, NavyDivider),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onOpenReportProblem)
                    .testTag("contact_report_playback_shortcut"),
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Icon(Icons.Rounded.Flag, contentDescription = null, tint = LogoOrange, modifier = Modifier.size(22.dp))
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = stringResource(R.string.help_report_shortcut_title),
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = MetallicSilver,
                        )
                        Text(
                            text = stringResource(R.string.help_report_shortcut_body),
                            style = MaterialTheme.typography.bodySmall,
                            color = SoftSilver,
                        )
                    }
                }
            }
        }

        // Locally saved messages list
        if (messages.isNotEmpty()) {
            item(key = "saved_messages_header") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Saved Local Messages (${messages.size})",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = MetallicSilver,
                    )
                    TextButton(
                        onClick = { confirmClearAll = true },
                        modifier = Modifier.height(48.dp).testTag("clear_all_support_messages_button"),
                    ) {
                        Icon(Icons.Rounded.DeleteSweep, contentDescription = null, tint = LogoRed, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Clear All", color = LogoRed)
                    }
                }
            }

            items(messages, key = { it.messageId }) { entry ->
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = GraphiteNavy,
                    border = BorderStroke(0.75.dp, NavyDivider),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("support_message_card_${entry.messageId}"),
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = entry.subject,
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = MetallicSilver,
                                )
                                Text(
                                    text = "${entry.messageId} · ${dateFormatter.format(Date(entry.timestampMillis))}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = SoftSilver,
                                )
                            }
                            IconButton(
                                onClick = { onDeleteMessage(entry.messageId) },
                                modifier = Modifier.testTag("delete_support_${entry.messageId}"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteOutline,
                                    contentDescription = stringResource(R.string.cd_delete),
                                    tint = SoftSilver,
                                )
                            }
                        }
                        Text(
                            text = entry.message,
                            style = MaterialTheme.typography.bodySmall,
                            color = SoftSilver,
                        )
                        Surface(
                            color = ActiveBlueContainer,
                            shape = RoundedCornerShape(8.dp),
                        ) {
                            Text(
                                text = entry.status.label,
                                style = MaterialTheme.typography.labelSmall,
                                color = LogoBlueHighlight,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            )
                        }
                    }
                }
            }
        }
    }

    if (confirmClearAll) {
        AlertDialog(
            onDismissRequest = { confirmClearAll = false },
            containerColor = GraphiteNavy,
            titleContentColor = MetallicSilver,
            textContentColor = SoftSilver,
            title = { Text("Delete all local messages?") },
            text = { Text("This removes all locally saved support messages from this device.") },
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
