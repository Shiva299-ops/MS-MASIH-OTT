package com.example.ui.screens

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.HelpOutline
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.Cast
import androidx.compose.material.icons.rounded.DownloadForOffline
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.FolderCopy
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.MailOutline
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayCircleOutline
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.RocketLaunch
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.R
import com.example.domain.model.AboutPlatformInfo
import com.example.domain.model.FaqCategory
import com.example.domain.model.HelpSupportContent
import com.example.domain.model.HelpTopic
import com.example.domain.model.HelpTopicIcon
import com.example.ui.components.SectionHeader
import com.example.ui.theme.ActiveBlueContainer
import com.example.ui.theme.ElevatedGraphiteNavy
import com.example.ui.theme.GraphiteNavy
import com.example.ui.theme.LogoBlue
import com.example.ui.theme.LogoBlueHighlight
import com.example.ui.theme.LogoOrange
import com.example.ui.theme.MetallicSilver
import com.example.ui.theme.MidnightNavy
import com.example.ui.theme.NavyDivider
import com.example.ui.theme.SoftSilver

@Composable
fun HelpSupportCenterScreen(
    playbackReportCount: Int,
    supportMessageCount: Int,
    onOpenFaq: (FaqCategory?) -> Unit,
    onOpenHelpTopics: () -> Unit,
    onOpenTopicDetail: (String) -> Unit,
    onOpenContactSupport: () -> Unit,
    onOpenReportProblem: () -> Unit,
    onOpenPlaybackReports: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val aboutInfo = remember(context) { readInstalledAboutInfo(context) }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(MidnightNavy)
            .testTag("help_support_screen"),
        contentPadding = PaddingValues(top = 12.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        // Branded Header Card (uses untouched official MS logo asset)
        item(key = "help_header") {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                shape = RoundedCornerShape(18.dp),
                color = GraphiteNavy,
                border = BorderStroke(1.dp, LogoBlue.copy(alpha = 0.45f)),
            ) {
                Row(
                    modifier = Modifier.padding(18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MidnightNavy,
                        border = BorderStroke(1.dp, NavyDivider),
                        modifier = Modifier.size(60.dp),
                    ) {
                        Image(
                            painter = painterResource(R.drawable.app_icon_fg),
                            contentDescription = stringResource(R.string.cd_official_logo),
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(6.dp),
                        )
                    }
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.help_support_title),
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                            color = MetallicSilver,
                        )
                        Text(
                            text = "MS Masih Productions · Guides, FAQs & local support tools",
                            style = MaterialTheme.typography.bodySmall,
                            color = SoftSilver,
                        )
                    }
                }
            }
        }

        // Quick Action Grid
        item(key = "quick_actions") {
            Column(
                modifier = Modifier.padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    HelpQuickActionTile(
                        title = stringResource(R.string.help_faq_title),
                        subtitle = "${HelpSupportContent.faqs.size} answers",
                        icon = Icons.AutoMirrored.Rounded.HelpOutline,
                        accent = LogoBlueHighlight,
                        testTag = "help_action_faqs",
                        onClick = { onOpenFaq(null) },
                        modifier = Modifier.weight(1f),
                    )
                    HelpQuickActionTile(
                        title = stringResource(R.string.help_topics_title),
                        subtitle = "${HelpSupportContent.helpTopics.size} guides",
                        icon = Icons.AutoMirrored.Rounded.MenuBook,
                        accent = LogoBlueHighlight,
                        testTag = "help_action_topics",
                        onClick = onOpenHelpTopics,
                        modifier = Modifier.weight(1f),
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    HelpQuickActionTile(
                        title = stringResource(R.string.help_contact_title),
                        subtitle = if (supportMessageCount > 0) "$supportMessageCount saved locally" else "Local form",
                        icon = Icons.Rounded.MailOutline,
                        accent = LogoOrange,
                        testTag = "help_action_contact",
                        onClick = onOpenContactSupport,
                        modifier = Modifier.weight(1f),
                    )
                    HelpQuickActionTile(
                        title = "Report a Problem",
                        subtitle = "Playback issues",
                        icon = Icons.Rounded.Flag,
                        accent = LogoOrange,
                        testTag = "help_action_report_problem",
                        onClick = onOpenReportProblem,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }

        // Reuse existing Playback Error Reporting System
        item(key = "playback_reporting_shortcut") {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .clickable(onClick = onOpenPlaybackReports)
                    .testTag("help_open_playback_reports"),
                shape = RoundedCornerShape(16.dp),
                color = ActiveBlueContainer.copy(alpha = 0.72f),
                border = BorderStroke(1.dp, LogoBlue.copy(alpha = 0.5f)),
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.BugReport,
                        contentDescription = null,
                        tint = LogoBlueHighlight,
                        modifier = Modifier.size(24.dp),
                    )
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = stringResource(R.string.report_history_title),
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = MetallicSilver,
                        )
                        Text(
                            text = if (playbackReportCount > 0) {
                                "$playbackReportCount saved local report${if (playbackReportCount == 1) "" else "s"} · View details & manage"
                            } else {
                                "View or manage playback error reports stored on this device"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = SoftSilver,
                        )
                    }
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                        contentDescription = null,
                        tint = LogoBlueHighlight,
                    )
                }
            }
        }

        // FAQ Categories (all 8)
        item(key = "faq_categories_header") {
            SectionHeader(
                title = "Frequently Asked Questions",
                actionLabel = "View All",
                onActionClick = { onOpenFaq(null) },
            )
        }
        item(key = "faq_categories_card") {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                shape = RoundedCornerShape(16.dp),
                color = GraphiteNavy,
                border = BorderStroke(0.75.dp, NavyDivider),
            ) {
                Column {
                    FaqCategory.entries.forEachIndexed { index, category ->
                        if (index > 0) {
                            HorizontalDivider(
                                thickness = 0.75.dp,
                                color = NavyDivider.copy(alpha = 0.65f),
                                modifier = Modifier.padding(horizontal = 16.dp),
                            )
                        }
                        val count = HelpSupportContent.faqsForCategory(category).size
                        HelpRowItem(
                            title = category.label,
                            subtitle = "${category.subtitle} ($count)",
                            icon = faqCategoryIcon(category),
                            onClick = { onOpenFaq(category) },
                            testTag = "faq_category_${category.id}",
                        )
                    }
                }
            }
        }

        // Help Topics (all 9 step-by-step guides)
        item(key = "help_topics_header") {
            SectionHeader(
                title = stringResource(R.string.help_topics_title),
                actionLabel = "View All",
                onActionClick = onOpenHelpTopics,
            )
        }
        item(key = "help_topics_card") {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                shape = RoundedCornerShape(16.dp),
                color = GraphiteNavy,
                border = BorderStroke(0.75.dp, NavyDivider),
            ) {
                Column {
                    HelpSupportContent.helpTopics.forEachIndexed { index, topic ->
                        if (index > 0) {
                            HorizontalDivider(
                                thickness = 0.75.dp,
                                color = NavyDivider.copy(alpha = 0.65f),
                                modifier = Modifier.padding(horizontal = 16.dp),
                            )
                        }
                        HelpRowItem(
                            title = topic.title,
                            subtitle = topic.summary,
                            icon = helpTopicIcon(topic.icon),
                            onClick = { onOpenTopicDetail(topic.id) },
                            testTag = "help_topic_${topic.id}",
                        )
                    }
                }
            }
        }

        // About MS MASIH PLAY
        item(key = "about_section") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SectionHeader(title = stringResource(R.string.help_about_title))
                AboutMsMasihPlayCard(
                    info = aboutInfo,
                    modifier = Modifier.padding(horizontal = 16.dp),
                )
            }
        }
    }
}

@Composable
private fun HelpQuickActionTile(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accent: Color,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .testTag(testTag),
        shape = RoundedCornerShape(16.dp),
        color = GraphiteNavy,
        border = BorderStroke(0.75.dp, NavyDivider),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = ElevatedGraphiteNavy,
                modifier = Modifier.size(38.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = MetallicSilver,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = SoftSilver,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
internal fun HelpRowItem(
    title: String,
    subtitle: String,
    icon: ImageVector,
    onClick: () -> Unit,
    testTag: String,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = LogoBlueHighlight,
            modifier = Modifier.size(22.dp),
        )
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = MetallicSilver,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = SoftSilver,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Icon(
            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
            contentDescription = null,
            tint = SoftSilver,
        )
    }
}

@Composable
fun AboutMsMasihPlayCard(
    info: AboutPlatformInfo,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("about_ms_masih_card"),
        shape = RoundedCornerShape(18.dp),
        color = GraphiteNavy,
        border = BorderStroke(1.dp, NavyDivider),
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MidnightNavy,
                    border = BorderStroke(1.dp, NavyDivider),
                    modifier = Modifier.size(56.dp),
                ) {
                    Image(
                        painter = painterResource(R.drawable.app_icon_fg),
                        contentDescription = stringResource(R.string.cd_official_logo),
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(5.dp),
                    )
                }
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = info.appName,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MetallicSilver,
                    )
                    Text(
                        text = info.productionBrand,
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                        color = LogoBlueHighlight,
                    )
                }
            }

            Text(
                text = info.description,
                style = MaterialTheme.typography.bodySmall,
                color = SoftSilver,
            )

            HorizontalDivider(color = NavyDivider)

            AboutMetaRow(
                label = "App Version",
                value = "v${info.versionName} (Build ${info.versionCode})",
            )
            AboutMetaRow(
                label = stringResource(R.string.help_founder_label),
                value = info.founderAndOwner,
            )
            AboutMetaRow(
                label = "Official Brand",
                value = info.productionBrand,
            )
        }
    }
}

@Composable
private fun AboutMetaRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = SoftSilver,
        )
        Spacer(Modifier.width(12.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
            color = MetallicSilver,
        )
    }
}

internal fun faqCategoryIcon(category: FaqCategory): ImageVector = when (category) {
    FaqCategory.GETTING_STARTED -> Icons.Rounded.RocketLaunch
    FaqCategory.ACCOUNT_PROFILE -> Icons.Rounded.AccountCircle
    FaqCategory.VIDEO_PLAYBACK -> Icons.Rounded.PlayCircleOutline
    FaqCategory.DOWNLOADS_OFFLINE -> Icons.Rounded.DownloadForOffline
    FaqCategory.SEARCH_DISCOVERY -> Icons.Rounded.Search
    FaqCategory.CHROMECAST_TV -> Icons.Rounded.Tv
    FaqCategory.NOTIFICATIONS -> Icons.Rounded.Notifications
    FaqCategory.GENERAL_APP_INFO -> Icons.Rounded.Info
}

internal fun helpTopicIcon(icon: HelpTopicIcon): ImageVector = when (icon) {
    HelpTopicIcon.MOVIES_SERIES -> Icons.Rounded.Movie
    HelpTopicIcon.SEARCH -> Icons.Rounded.Search
    HelpTopicIcon.MY_LIST -> Icons.Rounded.Bookmark
    HelpTopicIcon.RESUME -> Icons.Rounded.Replay
    HelpTopicIcon.DOWNLOAD -> Icons.Rounded.DownloadForOffline
    HelpTopicIcon.MANAGE_DOWNLOADS -> Icons.Rounded.FolderCopy
    HelpTopicIcon.CHROMECAST -> Icons.Rounded.Cast
    HelpTopicIcon.PLAYBACK_SETTINGS -> Icons.Rounded.Tune
    HelpTopicIcon.PROFILE_SETTINGS -> Icons.Rounded.Person
}

fun readInstalledAboutInfo(context: Context): AboutPlatformInfo {
    return try {
        val packageInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.packageManager.getPackageInfo(
                context.packageName,
                PackageManager.PackageInfoFlags.of(0),
            )
        } else {
            @Suppress("DEPRECATION")
            context.packageManager.getPackageInfo(context.packageName, 0)
        }
        val versionName = packageInfo.versionName?.takeIf { it.isNotBlank() } ?: BuildConfig.VERSION_NAME
        val versionCode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            packageInfo.longVersionCode
        } else {
            @Suppress("DEPRECATION")
            packageInfo.versionCode.toLong()
        }
        AboutPlatformInfo(
            versionName = versionName,
            versionCode = versionCode,
        )
    } catch (_: Exception) {
        AboutPlatformInfo(
            versionName = BuildConfig.VERSION_NAME,
            versionCode = BuildConfig.VERSION_CODE.toLong(),
        )
    }
}
