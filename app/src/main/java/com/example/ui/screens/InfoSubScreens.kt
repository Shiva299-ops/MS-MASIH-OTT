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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.PrivacyTip
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ui.components.ElectricPrimaryButton
import com.example.ui.components.MsMasihWordmark
import com.example.ui.components.NavySecondaryButton
import com.example.ui.theme.CardNavy
import com.example.ui.theme.DeepNavy
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.LightBlue
import com.example.ui.theme.LogoOrange
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SlateDivider
import com.example.ui.theme.SoftBlueGray
import com.example.ui.theme.TealStatus
import com.example.ui.viewmodel.AuthUiState

@Composable
fun SubscriptionStatusScreen(
    onOpenSetupStatus: () -> Unit,
    modifier: Modifier = Modifier,
) {
    InfoPageTemplate(
        heading = "MS Masih Play Membership",
        subtitle = "Current Tier: Free Guest Access",
        icon = Icons.Rounded.WorkspacePremium,
        sections = listOf(
            "Current Access" to "Free published movies, series, music, and seasonal specials are unlocked without mandatory login or payment.",
            "Billing Integration Notice" to "No payment gateway or Google Play Billing credentials are configured in this build. Subscription checkout will remain disabled until authorized billing is set up.",
            "Backend Sync" to "Subscription entitlements are read-only from Firestore and cannot be modified by the Android client.",
        ),
        actionLabel = "View Setup Status",
        onAction = onOpenSetupStatus,
        accentColor = LogoOrange,
        modifier = modifier,
    )
}

@Composable
fun AccountActivationScreen(
    onOpenSetupStatus: () -> Unit,
    onOpenTvActivationPreview: () -> Unit = {},
    authState: AuthUiState = AuthUiState(),
    onSignInWithGoogle: () -> Unit = {},
    onSignOut: () -> Unit = {},
    showSetupAction: Boolean = true,
    showTvActivationPreviewAction: Boolean = true,
    modifier: Modifier = Modifier,
) {
    val authNotes = listOf(
        "Optional Guest Mode" to "You can continue browsing MS Masih Play without signing in. Your My List, Watch History, and offline downloads stay saved on this device.",
        "Google Sign-In Only" to "Sign in securely with your Google account. No separate password or phone number is required.",
        "Local Data Preserved" to "Signing out returns you to Guest Mode without deleting your Watch History, My List, or offline downloads saved on this device.",
    )

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .testTag("account_activation_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "Account & Sign In",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Text(
                    text = if (authState.isSignedIn) {
                        "Signed in with Google"
                    } else {
                        "Guest Mode · Optional Google Sign-In"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = if (authState.isSignedIn) TealStatus else LightBlue,
                )
            }
        }

        // Midnight Navy & Logo Blue Google Sign-In / Account Session Card
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                color = CardNavy,
                border = BorderStroke(1.dp, LightBlue.copy(alpha = 0.35f)),
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    MsMasihWordmark()

                    val user = authState.currentUser
                    if (user != null) {
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("auth_signed_in_card"),
                            shape = RoundedCornerShape(14.dp),
                            color = DeepNavy,
                            border = BorderStroke(1.dp, TealStatus.copy(alpha = 0.55f)),
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = "Signed in",
                                    tint = TealStatus,
                                    modifier = Modifier.size(32.dp),
                                )
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(2.dp),
                                ) {
                                    Text(
                                        text = user.displayName.ifBlank { "Google Account" },
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                        color = PureWhite,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    if (user.email.isNotBlank()) {
                                        Text(
                                            text = user.email,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = SoftBlueGray,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    Text(
                                        text = "Authenticated via Google",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = TealStatus,
                                    )
                                }
                            }
                        }
                    } else {
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("auth_guest_mode_card"),
                            shape = RoundedCornerShape(14.dp),
                            color = DeepNavy,
                            border = BorderStroke(0.75.dp, SlateDivider),
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.AccountCircle,
                                    contentDescription = "Guest Mode",
                                    tint = LightBlue,
                                    modifier = Modifier.size(32.dp),
                                )
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(2.dp),
                                ) {
                                    Text(
                                        text = "Guest Mode",
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                        color = PureWhite,
                                    )
                                    Text(
                                        text = "Browsing locally with Room storage. Sign in anytime with Google.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = SoftBlueGray,
                                    )
                                }
                            }
                        }
                    }

                    if (authState.errorMessage != null) {
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("auth_error_banner"),
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.25f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.6f)),
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.ErrorOutline,
                                    contentDescription = "Authentication error",
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(18.dp),
                                )
                                Text(
                                    text = authState.errorMessage,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = PureWhite,
                                )
                            }
                        }
                    }

                    if (authState.statusMessage != null && authState.errorMessage == null) {
                        Text(
                            text = authState.statusMessage,
                            style = MaterialTheme.typography.bodySmall,
                            color = TealStatus,
                            modifier = Modifier.testTag("auth_status_message"),
                        )
                    }

                    if (authState.isLoading) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 8.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(22.dp),
                                color = ElectricBlue,
                                strokeWidth = 2.dp,
                            )
                            Spacer(Modifier.size(10.dp))
                            Text(
                                text = if (authState.isSignedIn) "Signing out..." else "Opening Google Sign-In...",
                                style = MaterialTheme.typography.bodySmall,
                                color = LightBlue,
                            )
                        }
                    }

                    if (user != null) {
                        ElectricPrimaryButton(
                            label = "Sign Out",
                            icon = Icons.AutoMirrored.Rounded.Logout,
                            onClick = { if (!authState.isLoading) onSignOut() },
                            enableGlow = false,
                            modifier = Modifier.fillMaxWidth(),
                            testTag = "auth_signout_button",
                        )
                    } else {
                        ElectricPrimaryButton(
                            label = "Sign in with Google",
                            icon = Icons.Rounded.AccountCircle,
                            onClick = { if (!authState.isLoading) onSignInWithGoogle() },
                            enableGlow = true,
                            modifier = Modifier.fillMaxWidth(),
                            testTag = "google_signin_button",
                        )
                    }

                    if (showSetupAction) {
                        NavySecondaryButton(
                            label = "Inspect Firebase Setup",
                            icon = Icons.Rounded.Settings,
                            onClick = onOpenSetupStatus,
                            modifier = Modifier.fillMaxWidth(),
                            testTag = "auth_setup_cta",
                        )
                    }

                    if (showTvActivationPreviewAction) {
                        NavySecondaryButton(
                            label = "Preview TV Activation Screen",
                            icon = Icons.Rounded.Tv,
                            onClick = onOpenTvActivationPreview,
                            modifier = Modifier.fillMaxWidth(),
                            testTag = "auth_tv_activation_preview_cta",
                        )
                    }

                    HorizontalDivider(color = SlateDivider)

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Key,
                            contentDescription = null,
                            tint = LightBlue,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = if (user != null) {
                                "Signing out returns you to local Guest Mode."
                            } else {
                                "Sign-in is optional — Guest Mode remains active in Room."
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = LightBlue,
                        )
                    }
                }
            }
        }

        items(authNotes.size) { idx ->
            val (title, body) = authNotes[idx]
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outline),
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                    Text(body, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
fun PrivacyPolicyScreen(modifier: Modifier = Modifier) {
    val doc = com.example.domain.model.LegalDocuments.privacyPolicy
    InfoPageTemplate(
        heading = doc.title,
        subtitle = doc.subtitle,
        icon = Icons.Rounded.PrivacyTip,
        noticeBanner = doc.noticeBanner,
        sections = doc.sections,
        testTag = "privacy_policy_screen",
        modifier = modifier,
    )
}

@Composable
fun TermsConditionsScreen(modifier: Modifier = Modifier) {
    val doc = com.example.domain.model.LegalDocuments.termsAndConditions
    InfoPageTemplate(
        heading = doc.title,
        subtitle = doc.subtitle,
        icon = Icons.Rounded.CheckCircle,
        noticeBanner = doc.noticeBanner,
        sections = doc.sections,
        testTag = "terms_conditions_screen",
        modifier = modifier,
    )
}

@Composable
private fun InfoPageTemplate(
    heading: String,
    subtitle: String,
    icon: ImageVector,
    sections: List<Pair<String, String>>,
    noticeBanner: String? = null,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    accentColor: Color = LightBlue,
    testTag: String = "info_page_screen",
    modifier: Modifier = Modifier,
) {
    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .testTag(testTag),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Icon(icon, contentDescription = null, tint = accentColor)
                Column {
                    Text(heading, style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.onBackground)
                    Text(subtitle, style = MaterialTheme.typography.bodySmall, color = accentColor)
                }
            }
        }
        if (!noticeBanner.isNullOrBlank()) {
            item {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("${testTag}_draft_notice"),
                    shape = RoundedCornerShape(14.dp),
                    color = LogoOrange.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, LogoOrange.copy(alpha = 0.55f)),
                ) {
                    Text(
                        text = noticeBanner,
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(14.dp),
                    )
                }
            }
        }
        items(sections.size) { idx ->
            val (title, body) = sections[idx]
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outline),
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                    Text(body, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        if (actionLabel != null && onAction != null) {
            item {
                Spacer(Modifier.height(4.dp))
                NavySecondaryButton(label = actionLabel, icon = icon, onClick = onAction, testTag = "info_page_action")
            }
        }
    }
}
